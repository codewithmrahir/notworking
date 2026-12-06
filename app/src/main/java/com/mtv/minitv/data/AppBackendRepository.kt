package com.mtv.minitv.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import com.mtv.minitv.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.util.UUID

class AppBackendRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("MiniTvBackendPrefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_CUSTOM_USER_ID = "custom_user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_LAST_IP = "last_ip_address"
    }

    fun getServerUrl(): String {
        val saved = prefs.getString(KEY_SERVER_URL, null)?.trim().orEmpty()
        val raw = if (saved.isNotEmpty()) saved else appContext.getString(R.string.admin_server_url).trim()
        return raw.trimEnd('/')
    }

    fun normalizeServerUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isEmpty()) return appContext.getString(R.string.admin_server_url).trim().trimEnd('/')
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return trimmed
        }
        val lower = trimmed.lowercase()
        val isLocalOrIp = lower.startsWith("localhost") ||
            lower.startsWith("10.") ||
            lower.startsWith("127.") ||
            lower.startsWith("192.168.") ||
            lower.startsWith("172.") ||
            lower.contains(":")
        return if (isLocalOrIp) "http://$trimmed" else "https://$trimmed"
    }

    fun setServerUrl(url: String): String {
        val normalized = normalizeServerUrl(url)
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        return normalized
    }

    fun isLikelyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
        val model = Build.MODEL.orEmpty().lowercase()
        val product = Build.PRODUCT.orEmpty().lowercase()
        val hardware = Build.HARDWARE.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    fun isEmulatorOnlyUrl(url: String): Boolean {
        return try {
            val host = (URL(url).host ?: "").lowercase()
            host == "10.0.2.2" || host == "10.0.3.2" || host == "localhost" || host == "127.0.0.1"
        } catch (_: Exception) {
            false
        }
    }

    suspend fun testServerConnection(candidateUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(candidateUrl)
        if (!isLikelyEmulator() && isEmulatorOnlyUrl(baseUrl)) {
            return@withContext Result.failure(
                BackendConnectionException(
                    "\"$baseUrl\" only works on an Android Emulator. On a real phone, enter your hosted https:// URL or your PC's Wi-Fi IP (e.g. http://192.168.1.x:8080)."
                )
            )
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$baseUrl/api/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299 && body.contains("minitv-web-admin")) {
                Result.success(baseUrl)
            } else if (code in 200..299) {
                Result.failure(BackendConnectionException("Server responded at $baseUrl, but it is not MiniTV Web Admin."))
            } else {
                Result.failure(BackendConnectionException("Server returned HTTP $code at $baseUrl"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                BackendConnectionException("Cannot reach $baseUrl (${e.message ?: "connection failed"})", e)
            )
        } finally {
            conn?.disconnect()
        }
    }

    fun getSavedSession(): AppSession? {
        val token = prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty()
        val userId = prefs.getString(KEY_USER_ID, null)?.trim().orEmpty()
        val customUserId = prefs.getString(KEY_CUSTOM_USER_ID, null)?.trim().orEmpty()
        val displayName = prefs.getString(KEY_DISPLAY_NAME, null)?.trim().orEmpty()
        if (token.isEmpty() || userId.isEmpty()) return null
        return AppSession(
            sessionToken = token,
            userId = userId,
            customUserId = customUserId,
            displayName = displayName
        )
    }

    fun getLastKnownIp(): String = prefs.getString(KEY_LAST_IP, "").orEmpty()

    private fun saveSession(session: AppSession) {
        prefs.edit()
            .putString(KEY_SESSION_TOKEN, session.sessionToken)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_CUSTOM_USER_ID, session.customUserId)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_CUSTOM_USER_ID)
            .remove(KEY_DISPLAY_NAME)
            .apply()
    }

    @SuppressLint("HardwareIds")
    fun resolveDeviceId(): String {
        val androidId = try {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) {
            null
        }.orEmpty().trim()
        val raw = if (androidId.isNotEmpty() && androidId != "9774d56d682e549c") {
            androidId
        } else {
            val devPrefs = appContext.getSharedPreferences("MiniTvDevicePrefs", Context.MODE_PRIVATE)
            val existing = devPrefs.getString("install_device_id", null)
            if (!existing.isNullOrBlank()) {
                existing
            } else {
                val generated = "mtv_" + UUID.randomUUID().toString().replace("-", "").take(16)
                devPrefs.edit().putString("install_device_id", generated).apply()
                generated
            }
        }
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    }

    fun resolvePhoneName(): String {
        val manufacturer = (Build.MANUFACTURER ?: "").trim()
        val model = (Build.MODEL ?: "").trim()
        val combined = when {
            manufacturer.isEmpty() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }.trim()
        return combined.ifBlank { "Android Device" }.take(100)
    }

    suspend fun resolveDeviceIpAddress(): String = withContext(Dispatchers.IO) {
        val ipEndpoints = listOf(
            "https://api.ipify.org",
            "https://ipv4.icanhazip.com"
        )
        for (endpoint in ipEndpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    requestMethod = "GET"
                }
                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }.trim()
                    if (text.isNotEmpty() &&
                        text.length <= 64 &&
                        !text.contains('<') &&
                        !text.any { it.isWhitespace() } &&
                        (text.contains('.') || text.contains(':'))
                    ) {
                        prefs.edit().putString(KEY_LAST_IP, text).apply()
                        return@withContext text
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.disconnect()
            }
        }

        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress?.trim().orEmpty()
                        if (host.isNotEmpty() && host.length <= 64) {
                            prefs.edit().putString(KEY_LAST_IP, host).apply()
                            return@withContext host
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        getLastKnownIp()
    }

    private fun buildTelemetryJson(ipAddress: String): JSONObject {
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo).coerceAtLeast(1L)
        val versionName = (packageInfo.versionName ?: "1.0").take(32)
        return JSONObject().apply {
            put("deviceId", resolveDeviceId())
            put("ipAddress", ipAddress)
            put("deviceModel", resolvePhoneName())
            put("androidVersion", (Build.VERSION.RELEASE ?: "Unknown").take(32))
            put("appVersionCode", versionCode)
            put("appVersionName", versionName)
        }
    }

    suspend fun loginWithCredentials(
        name: String,
        userId: String,
        password: String
    ): Result<AppSyncPayload> = withContext(Dispatchers.IO) {
        try {
            val ip = resolveDeviceIpAddress()
            val payload = buildTelemetryJson(ip).apply {
                put("name", name.trim())
                put("userId", userId.trim())
                put("password", password)
            }
            val resp = postJson("/api/app/login", payload, bearerToken = null)
            val sync = parseSyncPayload(resp, fallbackToken = "")
            saveSession(
                AppSession(
                    sessionToken = sync.sessionToken,
                    userId = sync.user.userId,
                    customUserId = sync.user.customUserId,
                    displayName = sync.user.displayName
                )
            )
            if (sync.user.ipAddress.isNotBlank()) {
                prefs.edit().putString(KEY_LAST_IP, sync.user.ipAddress).apply()
            }
            Result.success(sync)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncSession(): Result<AppSyncPayload> = withContext(Dispatchers.IO) {
        val session = getSavedSession()
            ?: return@withContext Result.failure(BackendAuthException(401, "Not signed in"))
        try {
            val ip = resolveDeviceIpAddress()
            val payload = buildTelemetryJson(ip)
            val resp = postJson("/api/app/sync", payload, bearerToken = session.sessionToken)
            val sync = parseSyncPayload(resp, fallbackToken = session.sessionToken)
            saveSession(
                AppSession(
                    sessionToken = session.sessionToken,
                    userId = sync.user.userId,
                    customUserId = sync.user.customUserId,
                    displayName = sync.user.displayName
                )
            )
            if (sync.user.ipAddress.isNotBlank()) {
                prefs.edit().putString(KEY_LAST_IP, sync.user.ipAddress).apply()
            }
            Result.success(sync)
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackendAuthException) {
            if (e.httpCode == 401 || e.httpCode == 403) {
                clearSession()
            }
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitUtrRequest(
        utrReference: String,
        planName: String,
        planPriceInr: Long
    ): Result<UserSubscription> = withContext(Dispatchers.IO) {
        val session = getSavedSession()
            ?: return@withContext Result.failure(BackendAuthException(401, "Please sign in first."))
        val cleanUtr = utrReference.trim().take(64)
        if (cleanUtr.length < 6) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter a valid 6+ character UTR / Ref ID.")
            )
        }
        try {
            val payload = JSONObject().apply {
                put("utrReference", cleanUtr)
                put("planName", planName.ifBlank { "1 Month Premium" }.take(64))
                put("planPriceInr", planPriceInr.coerceIn(0L, 100000L))
            }
            val resp = postJson("/api/app/utr", payload, bearerToken = session.sessionToken)
            val userObj = resp.optJSONObject("user")
                ?: throw IOException("Malformed server response")
            Result.success(parseUserSubscription(userObj))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun postJson(path: String, body: JSONObject, bearerToken: String?): JSONObject {
        val baseUrl = getServerUrl()
        if (!isLikelyEmulator() && isEmulatorOnlyUrl(baseUrl)) {
            throw BackendConnectionException(
                "Web Admin Server URL is set to $baseUrl, which only works inside an Emulator. Tap \"Set Web Admin Server URL\" below and enter your hosted server URL (https://...) or PC Wi-Fi URL (http://192.168.x.x:8080)."
            )
        }
        val target = "$baseUrl$path"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            conn.outputStream.use { os ->
                os.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (text.isNotBlank()) JSONObject(text) else JSONObject()
            if (code !in 200..299) {
                val msg = json.optString("error", "Server returned HTTP $code")
                if (code == 401 || code == 403) {
                    throw BackendAuthException(code, msg)
                }
                throw IOException(msg)
            }
            return json
        } catch (e: BackendAuthException) {
            throw e
        } catch (e: BackendConnectionException) {
            throw e
        } catch (e: IOException) {
            throw BackendConnectionException(
                "Cannot reach Web Admin Server ($baseUrl). Make sure node web-admin/server.js is running and enter its reachable URL below.",
                e
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseSyncPayload(json: JSONObject, fallbackToken: String): AppSyncPayload {
        val token = json.optString("sessionToken", fallbackToken).ifBlank { fallbackToken }
        val user = parseUserSubscription(json.optJSONObject("user") ?: JSONObject())
        val settings = parseAppSettings(json.optJSONObject("settings") ?: JSONObject())
        val playlists = parsePlaylists(json.optJSONArray("playlists"))
        val blocked = json.optJSONObject("blocked")?.let { parseBlockedDevice(it) }
        return AppSyncPayload(
            sessionToken = token,
            user = user,
            settings = settings,
            playlists = playlists,
            blocked = blocked
        )
    }

    private fun parseUserSubscription(obj: JSONObject): UserSubscription {
        return UserSubscription(
            userId = obj.optString("userId", ""),
            customUserId = obj.optString("customUserId", ""),
            displayName = obj.optString("displayName", ""),
            deviceId = obj.optString("deviceId", ""),
            ipAddress = obj.optString("ipAddress", ""),
            deviceModel = obj.optString("deviceModel", ""),
            androidVersion = obj.optString("androidVersion", ""),
            appVersionCode = obj.optLong("appVersionCode", 1L),
            appVersionName = obj.optString("appVersionName", "1.0"),
            planStatus = obj.optString("planStatus", "free"),
            planName = obj.optString("planName", "1 Month Premium"),
            planPriceInr = obj.optLong("planPriceInr", 100L),
            utrReference = obj.optString("utrReference", ""),
            planStartedAtMillis = obj.optLong("planStartedAt", 0L).takeIf { it > 0L },
            planExpiresAtMillis = obj.optLong("planExpiresAt", 0L).takeIf { it > 0L },
            lastActiveAtMillis = obj.optLong("lastActiveAt", 0L).takeIf { it > 0L }
        )
    }

    private fun parseAppSettings(obj: JSONObject): AppSettings {
        return AppSettings(
            planName = obj.optString("planName", "1 Month Premium"),
            planPriceInr = obj.optLong("planPriceInr", 100L),
            planDurationDays = obj.optLong("planDurationDays", 30L),
            upiId = obj.optString("upiId", ""),
            upiMerchantName = obj.optString("upiMerchantName", "MiniTV Premium"),
            lockEnabled = obj.optBoolean("lockEnabled", false),
            noticeEnabled = obj.optBoolean("noticeEnabled", false),
            noticeText = obj.optString("noticeText", ""),
            channelFeedUrl = obj.optString("channelFeedUrl", ""),
            includeDefaultFeed = obj.optBoolean("includeDefaultFeed", false),
            playerAutoRetry = obj.optBoolean("playerAutoRetry", true),
            playerDefaultQuality = obj.optString("playerDefaultQuality", "Auto"),
            playerUserAgent = obj.optString("playerUserAgent", ""),
            updateEnabled = obj.optBoolean("updateEnabled", false),
            updateVersionCode = obj.optLong("updateVersionCode", 1L),
            updateVersionName = obj.optString("updateVersionName", "1.0"),
            updateForce = obj.optBoolean("updateForce", false),
            updateTitle = obj.optString("updateTitle", "Update Available"),
            updateWhatsNew = obj.optString("updateWhatsNew", ""),
            updateMessage = obj.optString("updateMessage", ""),
            updateUrl = obj.optString("updateUrl", ""),
            updateButtonText = obj.optString("updateButtonText", "UPDATE NOW")
        )
    }

    private fun parsePlaylists(arr: JSONArray?): List<Playlist> {
        if (arr == null) return emptyList()
        val list = ArrayList<Playlist>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            list.add(
                Playlist(
                    id = item.optString("id", ""),
                    name = item.optString("name", ""),
                    url = item.optString("url", ""),
                    enabled = item.optBoolean("enabled", true)
                )
            )
        }
        return list
    }

    private fun parseBlockedDevice(obj: JSONObject): BlockedDevice {
        return BlockedDevice(
            id = obj.optString("id", ""),
            targetValue = obj.optString("targetValue", ""),
            targetType = obj.optString("targetType", "device"),
            reason = obj.optString("reason", ""),
            durationDays = obj.optLong("durationDays", 0L),
            expiresAtMillis = obj.optLong("expiresAt", 0L).takeIf { it > 0L }
        )
    }
}

class BackendAuthException(
    val httpCode: Int,
    override val message: String
) : IOException(message)

class BackendConnectionException(
    override val message: String,
    cause: Throwable? = null
) : IOException(message, cause)
