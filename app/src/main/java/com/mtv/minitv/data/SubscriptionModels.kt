package com.mtv.minitv.data

data class UserSubscription(
    val userId: String = "",
    val customUserId: String = "",
    val displayName: String = "",
    val deviceId: String = "",
    val ipAddress: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val appVersionCode: Long = 1L,
    val appVersionName: String = "1.0",
    val planStatus: String = "free", // "free", "pending", "active", "expired"
    val planName: String = "1 Month Premium",
    val planPriceInr: Long = 100L,
    val utrReference: String = "",
    val planStartedAtMillis: Long? = null,
    val planExpiresAtMillis: Long? = null,
    val lastActiveAtMillis: Long? = null
) {
    fun hasActivePremium(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (planStatus != "active") return false
        val expiresMs = planExpiresAtMillis ?: 0L
        return expiresMs > nowMillis
    }

    fun remainingDays(nowMillis: Long = System.currentTimeMillis()): Long {
        val expiresMs = planExpiresAtMillis ?: return 0L
        if (expiresMs <= nowMillis) return 0L
        return ((expiresMs - nowMillis) / 86_400_000L) + 1L
    }
}

data class AppSettings(
    val planName: String = "1 Month Premium",
    val planPriceInr: Long = 100L,
    val planDurationDays: Long = 30L,
    val upiId: String = "",
    val upiMerchantName: String = "MiniTV Premium",
    val lockEnabled: Boolean = false,
    val noticeEnabled: Boolean = false,
    val noticeText: String = "",
    val channelFeedUrl: String = "",
    val includeDefaultFeed: Boolean = false,
    val playerAutoRetry: Boolean = true,
    val playerDefaultQuality: String = "Auto",
    val playerUserAgent: String = "",
    val updateEnabled: Boolean = false,
    val updateVersionCode: Long = 1L,
    val updateVersionName: String = "1.0",
    val updateForce: Boolean = false,
    val updateTitle: String = "Update Available",
    val updateWhatsNew: String = "",
    val updateMessage: String = "",
    val updateUrl: String = "",
    val updateButtonText: String = "UPDATE NOW"
)

data class Playlist(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val enabled: Boolean = true
)

data class BlockedDevice(
    val id: String = "",
    val targetValue: String = "",
    val targetType: String = "device",
    val reason: String = "",
    val durationDays: Long = 0L,
    val expiresAtMillis: Long? = null
) {
    fun isCurrentlyBlocked(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (durationDays <= 0L || expiresAtMillis == null) return true
        return expiresAtMillis > nowMillis
    }
}

data class AppSession(
    val sessionToken: String,
    val userId: String,
    val customUserId: String,
    val displayName: String
)

data class AppSyncPayload(
    val sessionToken: String,
    val user: UserSubscription,
    val settings: AppSettings,
    val playlists: List<Playlist>,
    val blocked: BlockedDevice?
)
