package com.mtv.minitv

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.android.volley.DefaultRetryPolicy
import com.android.volley.NetworkResponse
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.Response
import com.android.volley.toolbox.HttpHeaderParser
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.mtv.minitv.data.AppBackendRepository
import com.mtv.minitv.data.AppSession
import com.mtv.minitv.data.AppSettings
import com.mtv.minitv.data.AppSyncPayload
import com.mtv.minitv.data.BackendAuthException
import com.mtv.minitv.data.BackendConnectionException
import com.mtv.minitv.data.BlockedDevice
import com.mtv.minitv.data.Playlist
import com.mtv.minitv.data.UserSubscription
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt


class MainActivity : AppCompatActivity() {

    private lateinit var rvChannels: RecyclerView
    private lateinit var swipeRefreshLayout: SwipeRefreshLayout
    private lateinit var adapter: ChannelAdapter
    private lateinit var etSearch: EditText
    private lateinit var btnSearch: ImageView
    private lateinit var btnAccount: TextView
    private lateinit var tvAdminNotice: TextView
    private lateinit var ivHeaderLogo: ImageView
    private var isSearchOpen = false

    private lateinit var backendRepository: AppBackendRepository
    private var currentSession: AppSession? = null
    private var currentUserSubscription: UserSubscription? = null
    private var activeBlockEntryState: BlockedDevice? = null
    private var currentPlaylists: List<Playlist> = emptyList()
    private var lastActiveFeedSourceSignature: String = ""
    private var currentSettings: AppSettings = AppSettings()
    private var premiumDialog: AlertDialog? = null
    private var refreshPremiumDialogUi: (() -> Unit)? = null
    private var isSyncInFlight = false

    // Custom Sign-In Overlay Elements
    private lateinit var overlayCustomSignIn: ScrollView
    private lateinit var cardCustomSignIn: LinearLayout
    private lateinit var etSignInName: EditText
    private lateinit var etSignInUserId: EditText
    private lateinit var etSignInPassword: EditText
    private lateinit var btnKbName: ImageButton
    private lateinit var btnKbUserId: ImageButton
    private lateinit var btnKbPassword: ImageButton
    private lateinit var btnToggleSignInPassword: ImageButton
    private lateinit var tvSignInError: TextView
    private lateinit var btnSignInConfigureServer: Button
    private lateinit var btnCustomSignIn: Button
    private lateinit var tvSignInServerInfo: TextView
    private var isSignInPasswordVisible = false

    // Player Elements
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private lateinit var rootLayout: LinearLayout
    private lateinit var playerContainer: RelativeLayout
    private lateinit var playerView: PlayerView
    private lateinit var playerTopOverlay: RelativeLayout
    private lateinit var playerBottomOverlay: RelativeLayout
    private lateinit var btnQuality: TextView
    private lateinit var btnClosePlayer: ImageView
    private lateinit var btnLock: ImageView
    private lateinit var btnPlayPause: ImageView
    private lateinit var btnFullscreen: ImageView
    private lateinit var btnAspectRatio: ImageView
    private lateinit var headerLayout: RelativeLayout
    private lateinit var categoryScrollView: HorizontalScrollView
    private lateinit var categoryContainer: LinearLayout
    private lateinit var splashOverlay: RelativeLayout
    private lateinit var ivSplashLogo: ImageView
    private lateinit var splashFooter: LinearLayout
    private lateinit var tvSplashBrand: TextView
    private lateinit var gestureIndicator: LinearLayout
    private lateinit var ivGestureIcon: ImageView
    private lateinit var tvGestureValue: TextView
    private lateinit var pbGestureLevel: ProgressBar
    private val syncHandler = Handler(Looper.getMainLooper())
    private var syncRunnable: Runnable? = null

    private var isFullscreen = false
    private var isScreenLocked = false
    private var areControlsVisible = true
    private var isUserPaused = false
    private var currentResizeModeIndex = 0
    private var selectedCategory = "All"

    private var currentSelectedChannel: Channel? = null
    private var currentServerIndex: Int = 0
    private var selectedQualityLabel: String = "Auto"

    private val hideHandler = Handler(Looper.getMainLooper())
    private val hideControlsRunnable = Runnable {
        if (!isScreenLocked && areControlsVisible && playerContainer.visibility == View.VISIBLE) {
            fadeOutControls()
        }
    }

    private val hideLockRunnable = Runnable {
        if (isScreenLocked) {
            btnLock.animate().cancel()
            btnLock.animate().alpha(0f).setDuration(250).withEndAction {
                if (isScreenLocked) {
                    btnLock.visibility = View.GONE
                }
            }.start()
        }
    }

    private val hideGestureRunnable = Runnable {
        if (::gestureIndicator.isInitialized && gestureIndicator.visibility == View.VISIBLE) {
            gestureIndicator.animate()
                .alpha(0f)
                .setDuration(200)
                .withEndAction {
                    gestureIndicator.visibility = View.GONE
                    gestureIndicator.alpha = 1f
                }
                .start()
        }
    }

    private val allChannels = ArrayList<Channel>()
    private val displayedList = ArrayList<Channel>()
    private val drawableIdCache = HashMap<String, Int>()
    private val parseExecutor = Executors.newSingleThreadExecutor()
    private var requestQueue: RequestQueue? = null
    @Volatile
    private var lastAppliedFeedSignature: String = ""
    private var updateDialog: AlertDialog? = null
    private var isShowingAdminPushUpdateDialog: Boolean = false
    private var activeAdminUpdateSignature: String = ""
    private var dismissedAdminUpdateVersionCode: Long = -1L
    private var isSplashFinished = false
    private var pendingShowUpdateAfterSplash: (() -> Unit)? = null
    private var splashRunnable: Runnable? = null
    private val expiryHandler = Handler(Looper.getMainLooper())
    private var expiryRunnable: Runnable? = null
    private var scheduledExpireAtMillis: Long? = null
    private var pendingExpiredShowAction: (() -> Unit)? = null
    private var retriedCurrentChannelOnAuthError: Boolean = false
    private val triedUasForCurrentServer = HashSet<String>()
    private val triedMimesForCurrentServer = HashSet<String>()
    private var lastFocusedChannelPosition: Int = RecyclerView.NO_POSITION
    private var lastFocusedChannelId: String = ""
    private var lastFocusedChannelName: String = ""
    private var hasCachedChannelsOnLaunch: Boolean = false
    private var isInitialFeedFetchRunning: Boolean = false

    private fun isRunningOnTV(): Boolean {
        return try {
            val uiModeManager =
                getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
            uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        } catch (e: Exception) {
            false
        }
    }

    private fun View.applyTvFocusEffect(scaleFactor: Float = 1.1f) {
        this.isFocusable = true
        this.isFocusableInTouchMode = false
        this.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                v.animate().scaleX(scaleFactor).scaleY(scaleFactor).setDuration(150).start()
            } else {
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        super.onCreate(savedInstanceState)

        // Edge-to-Edge enable karein
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Status bar & Navigation bar ko fully transparent karein
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        // Android 10+ (Q) par system ka grey/white contrast shade hatayein
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        // Android TV detection
        if (isRunningOnTV()) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        setContentView(R.layout.activity_main)

        backendRepository = AppBackendRepository(applicationContext)
        currentSession = backendRepository.getSavedSession()

        initViews()
        setupCustomSignInViews()
        setupSystemWindowInsets()
        setupSplashScreen()
        setupCategories()
        setupTopBarActions()
        setupRecyclerView()
        initializePlayer()
        setupPlayerActions()
        setupCustomAuthAndSync()

        // Cached channels / active playlists load karein & update popup check karein
        fetchChannelsGist()
        checkAppUpdate()
    }

    private fun initViews() {
        rootLayout = findViewById(R.id.rootLayout)
        overlayCustomSignIn = findViewById(R.id.overlayCustomSignIn)
        cardCustomSignIn = findViewById(R.id.cardCustomSignIn)
        etSignInName = findViewById(R.id.etSignInName)
        etSignInUserId = findViewById(R.id.etSignInUserId)
        etSignInPassword = findViewById(R.id.etSignInPassword)
        btnKbName = findViewById(R.id.btnKbName)
        btnKbUserId = findViewById(R.id.btnKbUserId)
        btnKbPassword = findViewById(R.id.btnKbPassword)
        btnToggleSignInPassword = findViewById(R.id.btnToggleSignInPassword)
        tvSignInError = findViewById(R.id.tvSignInError)
        btnSignInConfigureServer = findViewById(R.id.btnSignInConfigureServer)
        btnCustomSignIn = findViewById(R.id.btnCustomSignIn)
        tvSignInServerInfo = findViewById(R.id.tvSignInServerInfo)
        splashOverlay = findViewById(R.id.splashOverlay)
        ivSplashLogo = findViewById(R.id.ivSplashLogo)
        splashFooter = findViewById(R.id.splashFooter)
        tvSplashBrand = findViewById(R.id.tvSplashBrand)
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout)
        rvChannels = findViewById(R.id.rvChannels)
        ivHeaderLogo = findViewById(R.id.ivHeaderLogo)
        etSearch = findViewById(R.id.etSearch)
        btnSearch = findViewById(R.id.btnSearch)
        btnAccount = findViewById(R.id.btnAccount)
        tvAdminNotice = findViewById(R.id.tvAdminNotice)
        headerLayout = findViewById(R.id.headerLayout)
        categoryScrollView = findViewById(R.id.categoryScrollView)
        categoryContainer = findViewById(R.id.categoryContainer)

        swipeRefreshLayout.setProgressBackgroundColorSchemeColor(Color.parseColor("#1A2432"))
        swipeRefreshLayout.setColorSchemeColors(
            Color.parseColor("#38BDF8"),
            Color.parseColor("#00B4FF")
        )
        swipeRefreshLayout.setOnRefreshListener {
            refreshHomeFeed(isManual = true)
        }

        playerContainer = findViewById(R.id.playerContainer)
        playerView = findViewById(R.id.playerView)
        playerTopOverlay = findViewById(R.id.playerTopOverlay)
        playerBottomOverlay = findViewById(R.id.playerBottomOverlay)
        btnQuality = findViewById(R.id.btnQuality)
        btnClosePlayer = findViewById(R.id.btnClosePlayer)
        btnLock = findViewById(R.id.btnLock)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        btnAspectRatio = findViewById(R.id.btnAspectRatio)
        gestureIndicator = findViewById(R.id.gestureIndicator)
        ivGestureIcon = findViewById(R.id.ivGestureIcon)
        tvGestureValue = findViewById(R.id.tvGestureValue)
        pbGestureLevel = findViewById(R.id.pbGestureLevel)

        btnSearch.applyTvFocusEffect(1.15f)
        btnAccount.applyTvFocusEffect(1.08f)
        btnQuality.applyTvFocusEffect(1.08f)
        btnClosePlayer.applyTvFocusEffect(1.15f)
        btnLock.applyTvFocusEffect(1.15f)
        btnPlayPause.applyTvFocusEffect(1.15f)
        btnAspectRatio.applyTvFocusEffect(1.15f)
        btnFullscreen.applyTvFocusEffect(1.15f)
    }

    private fun setupCategories() {
        val dynamicCategories = LinkedHashSet<String>()
        for (channel in allChannels) {
            val cat = channel.category.trim()
            if (cat.isNotEmpty() && !cat.equals("All", ignoreCase = true)) {
                dynamicCategories.add(cat)
            }
        }

        categoryContainer.removeAllViews()
        if (dynamicCategories.isEmpty()) {
            selectedCategory = "All"
            categoryScrollView.visibility = View.GONE
            return
        }

        if (!isFullscreen) {
            categoryScrollView.visibility = View.VISIBLE
        }

        val categories = ArrayList<String>(dynamicCategories.size + 1)
        categories.add("All")
        categories.addAll(dynamicCategories)

        if (categories.none { it.equals(selectedCategory, ignoreCase = true) }) {
            selectedCategory = "All"
        }

        for (cat in categories) {
            val tvCategory = TextView(this).apply {
                text = cat
                textSize = 13f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.tv_pill_focus_bg)
                setPadding(36, 14, 36, 14)
                applyTvFocusEffect(1.08f)

                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(10, 0, 10, 0)
                }
                layoutParams = params

                setOnClickListener {
                    selectedCategory = cat
                    filterChannels(etSearch.text.toString())
                }
            }
            categoryContainer.addView(tvCategory)
        }
    }

    private fun getChannelServers(channel: Channel): List<StreamServer> {
        return if (channel.servers.isNotEmpty()) {
            channel.servers
        } else {
            channel.serverList.map { StreamServer(url = it) }
        }
    }

    private fun playServerAtIndex(index: Int) {
        val channel = currentSelectedChannel ?: return
        val servers = getChannelServers(channel)
        if (index < 0 || index >= servers.size) return

        currentServerIndex = index
        triedUasForCurrentServer.clear()
        triedMimesForCurrentServer.clear()
        playStream(servers[currentServerIndex], channel)
    }

    @OptIn(UnstableApi::class)
    private fun resetQualityToAuto() {
        selectedQualityLabel = "Auto"
        btnQuality.text = "Quality: Auto"
        trackSelector?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .clearVideoSizeConstraints()
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyDefaultQualityFromAdmin() {
        val raw = currentSettings.playerDefaultQuality.trim()
        val height = raw.removeSuffix("p").removeSuffix("P").toIntOrNull()
        if (height == null || raw.equals("Auto", ignoreCase = true) || height <= 0) {
            resetQualityToAuto()
            return
        }
        selectedQualityLabel = "${height}p"
        btnQuality.text = "Quality: $selectedQualityLabel"
        trackSelector?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, height)
            )
        }
    }

    private data class QualityOption(
        val label: String,
        val height: Int,
        val override: TrackSelectionOverride? = null,
        val maxHeightCap: Int? = null
    )

    @OptIn(UnstableApi::class)
    private fun showQualityDialog() {
        val selector = trackSelector ?: return
        val exo = player ?: return

        hideHandler.removeCallbacks(hideControlsRunnable)

        val options = ArrayList<QualityOption>()
        options.add(QualityOption(label = "Auto (Adaptive)", height = Int.MAX_VALUE))

        val seenHeights = HashMap<Int, Pair<Int, QualityOption>>()
        val trackGroups = exo.currentTracks.groups
        for (group in trackGroups) {
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    val h = format.height
                    if (h > 0) {
                        val bitrate = format.bitrate
                        val existing = seenHeights[h]
                        if (existing == null || bitrate > existing.first) {
                            val tag = when {
                                h >= 2160 -> "4K"
                                h >= 1080 -> "FHD"
                                h >= 720 -> "HD"
                                else -> "SD"
                            }
                            val option = QualityOption(
                                label = "${h}p ($tag)",
                                height = h,
                                override = TrackSelectionOverride(group.mediaTrackGroup, i)
                            )
                            seenHeights[h] = bitrate to option
                        }
                    }
                }
            }
        }

        if (seenHeights.size > 1) {
            options.addAll(seenHeights.values.map { it.second }.sortedByDescending { it.height })
        } else {
            for (presetHeight in listOf(1080, 720, 480, 360, 240)) {
                val tag = when {
                    presetHeight >= 1080 -> "FHD"
                    presetHeight >= 720 -> "HD"
                    else -> "SD"
                }
                options.add(
                    QualityOption(
                        label = "${presetHeight}p ($tag)",
                        height = presetHeight,
                        maxHeightCap = presetHeight
                    )
                )
            }
        }

        val labels = options.map { it.label }.toTypedArray()
        val checkedIndex = options.indexOfFirst {
            if (selectedQualityLabel == "Auto") {
                it.override == null && it.maxHeightCap == null
            } else {
                "${it.height}p" == selectedQualityLabel
            }
        }.coerceAtLeast(0)

        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("Video Quality")
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options[which]
                if (chosen.override != null) {
                    selector.setParameters(
                        selector.buildUponParameters()
                            .clearVideoSizeConstraints()
                            .setOverrideForType(chosen.override)
                    )
                    selectedQualityLabel = "${chosen.height}p"
                } else if (chosen.maxHeightCap != null) {
                    selector.setParameters(
                        selector.buildUponParameters()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setMaxVideoSize(Int.MAX_VALUE, chosen.maxHeightCap)
                    )
                    selectedQualityLabel = "${chosen.maxHeightCap}p"
                } else {
                    resetQualityToAuto()
                }
                btnQuality.text = "Quality: $selectedQualityLabel"
                Toast.makeText(this, "Quality: $selectedQualityLabel", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                restartAutoHideTimer()
            }
            .setOnCancelListener {
                restartAutoHideTimer()
            }
            .show()
    }

    private fun setupSystemWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            // Sirf top padding dein (taaki header status bar me na ghuse), bottom hamesha 0 rakhein
            if (!isFullscreen) {
                rootLayout.setPadding(0, statusBarInsets.top, 0, 0)
            } else {
                rootLayout.setPadding(0, 0, 0, 0)
            }
            splashOverlay.setPadding(0, 0, 0, navBarInsets.bottom)
            insets
        }
    }

    private fun setupSplashScreen() {
        tvSplashBrand.post {
            val width = tvSplashBrand.paint.measureText(tvSplashBrand.text.toString()).coerceAtLeast(1f)
            tvSplashBrand.paint.shader = LinearGradient(
                0f, 0f, width, 0f,
                intArrayOf(0xFFFF8A00.toInt(), 0xFFFF2E63.toInt(), 0xFF00B4FF.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
            tvSplashBrand.invalidate()
        }

        ivSplashLogo.scaleX = 0.92f
        ivSplashLogo.scaleY = 0.92f
        ivSplashLogo.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setDuration(350L)
            .start()

        val runnable = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            splashOverlay.animate()
                .alpha(0f)
                .setDuration(260L)
                .withEndAction {
                    splashOverlay.visibility = View.GONE
                    isSplashFinished = true
                    val pendingUpdate = pendingShowUpdateAfterSplash
                    pendingShowUpdateAfterSplash = null
                    if (pendingUpdate != null) {
                        pendingUpdate.invoke()
                    } else if (overlayCustomSignIn.visibility == View.VISIBLE) {
                        etSignInName.requestFocus()
                    } else if (isRunningOnTV()) {
                        restoreChannelFocusOrFirst()
                    }
                    triggerHomeAutoRefreshAfterSplash()
                }
                .start()
        }
        splashRunnable = runnable
        hideHandler.postDelayed(runnable, 1200L)
    }

    private fun setupTopBarActions() {
        btnSearch.setOnClickListener {
            setSearchOpen(!isSearchOpen)
        }

        btnAccount.setOnClickListener {
            showPremiumPlanDialog()
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterChannels(s.toString())
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard(etSearch)
                true
            } else {
                false
            }
        }
    }

    private fun setSearchOpen(open: Boolean) {
        isSearchOpen = open
        if (open) {
            ivHeaderLogo.visibility = View.GONE
            btnAccount.visibility = View.GONE
            etSearch.visibility = View.VISIBLE
            btnSearch.setImageResource(R.drawable.ic_close_search)
            btnSearch.contentDescription = "Close search"
            etSearch.requestFocus()
            showKeyboard(etSearch)
        } else {
            hideKeyboard(etSearch)
            etSearch.visibility = View.GONE
            etSearch.text.clear()
            ivHeaderLogo.visibility = View.VISIBLE
            btnAccount.visibility = View.VISIBLE
            btnSearch.setImageResource(android.R.drawable.ic_menu_search)
            btnSearch.contentDescription = "Search"
            filterChannels("")
            if (isRunningOnTV()) {
                restoreChannelFocusOrFirst()
            }
        }
    }

    private fun parseHeaderString(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        if (raw.isBlank()) return map
        val boundaryRegex = Regex(
            """&(?=(?:User-Agent|user-agent|useragent|user_agent|ua|Referer|referer|referrer|Origin|origin|Cookie|cookie|cookies|Authorization|authorization|auth|X-Forwarded-For|x-forwarded-for|Accept|accept|Host|host)\s*[=:])""",
            RegexOption.IGNORE_CASE
        )
        for (line in raw.split('|', '\n')) {
            val parts = line.split(boundaryRegex)
            for (pair in parts) {
                val trimmedPair = pair.trim()
                if (trimmedPair.isEmpty()) continue
                val eqIdx = trimmedPair.indexOf('=')
                val colonIdx = trimmedPair.indexOf(':')
                val splitIdx = when {
                    colonIdx > 0 && (eqIdx == -1 || colonIdx < eqIdx) &&
                        !trimmedPair.substring(0, colonIdx).contains("http", ignoreCase = true) -> colonIdx
                    eqIdx > 0 -> eqIdx
                    else -> -1
                }
                if (splitIdx > 0) {
                    val key = trimmedPair.substring(0, splitIdx).trim()
                    val rawVal = trimmedPair.substring(splitIdx + 1).trim().trim('"', '\'')
                    val value = decodeHeaderValueSafe(key, rawVal)
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        map[key] = value
                    }
                }
            }
        }
        return map
    }

    private fun decodeHeaderValueSafe(key: String, value: String): String {
        if (!value.contains('%')) return value
        val isCookie = key.equals("Cookie", ignoreCase = true) || key.equals("Cookies", ignoreCase = true)
        if (isCookie) {
            val lower = value.lowercase()
            if (!lower.contains("%3d") && !lower.contains("%26") && !lower.contains("%3b")) {
                return value
            }
        }
        return try {
            java.net.URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        view.postDelayed({
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }, 100)
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun filterChannels(query: String) {
        displayedList.clear()
        val filterPattern = query.lowercase().trim()

        for (channel in allChannels) {
            val matchesCategory = (selectedCategory == "All" || channel.category.equals(
                selectedCategory,
                ignoreCase = true
            ))
            val matchesSearch =
                filterPattern.isEmpty() || channel.name.lowercase().contains(filterPattern)

            if (matchesCategory && matchesSearch) {
                displayedList.add(channel)
            }
        }

        adapter.notifyDataSetChanged()
    }

    private fun setupRecyclerView() {
        val spanCount = if (isRunningOnTV()) 4 else 3
        rvChannels.layoutManager = GridLayoutManager(this, spanCount)
        rvChannels.setHasFixedSize(true)
        rvChannels.setItemViewCacheSize(24)

        adapter = ChannelAdapter(displayedList) { position, selectedChannel ->
            if (!isAccessAllowed()) {
                showPremiumPlanDialog(selectedChannel.name)
            } else {
                onChannelSelected(selectedChannel, position)
            }
        }
        adapter.setChannelsLocked(!isAccessAllowed())
        rvChannels.adapter = adapter
    }

    private fun onChannelSelected(channel: Channel, position: Int = RecyclerView.NO_POSITION) {
        if (!isAccessAllowed()) {
            showPremiumPlanDialog(channel.name)
            return
        }
        if (position != RecyclerView.NO_POSITION) {
            lastFocusedChannelPosition = position
        }
        lastFocusedChannelId = channel.id
        lastFocusedChannelName = channel.name
        currentSelectedChannel = channel
        currentServerIndex = 0
        retriedCurrentChannelOnAuthError = false
        triedUasForCurrentServer.clear()
        triedMimesForCurrentServer.clear()
        val servers = getChannelServers(channel)
        playerContainer.visibility = View.VISIBLE
        applyDefaultQualityFromAdmin()
        if (isRunningOnTV()) {
            toggleFullscreen(true)
        }
        if (servers.isNotEmpty()) {
            playServerAtIndex(0)
        }
        fadeInControls()
        restartAutoHideTimer()
    }

    @OptIn(UnstableApi::class)
    private fun initializePlayer() {
        val selector = DefaultTrackSelector(this)
        trackSelector = selector
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                50_000,
                2_500,
                5_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        player = ExoPlayer.Builder(this)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .build()
            .also { exoPlayer ->
                playerView.player = exoPlayer

                // Full normal audio on karein
                exoPlayer.volume = 1.0f
                exoPlayer.setWakeMode(C.WAKE_MODE_NETWORK)
                exoPlayer.setHandleAudioBecomingNoisy(true)

                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                            return
                        }

                        val httpCause = findHttpErrorCause(error)
                        val channel = currentSelectedChannel
                        val servers = channel?.let { getChannelServers(it) }.orEmpty()

                        if (currentSettings.playerAutoRetry) {
                            if (channel != null &&
                                currentServerIndex in servers.indices &&
                                httpCause != null &&
                                (httpCause.responseCode == 401 || httpCause.responseCode == 403)
                            ) {
                                val activeServer = servers[currentServerIndex]
                                val resolved = StreamSourceFactory.resolveServer(activeServer, channel)
                                val explicitUa = resolved.headers.entries
                                    .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                                    ?.value
                                    ?.takeIf { it.isNotBlank() }
                                val currentUa = explicitUa ?: StreamSourceFactory.selectDefaultUserAgent(
                                    resolved.url,
                                    resolved.mimeType,
                                    currentSettings.playerUserAgent
                                )
                                triedUasForCurrentServer.add(currentUa)
                                val candidateUas = listOf(
                                    StreamSourceFactory.DEFAULT_USER_AGENT,
                                    StreamSourceFactory.JIO_MOBILE_USER_AGENT,
                                    "okhttp/4.12.0"
                                )
                                val nextUa = candidateUas.firstOrNull { it !in triedUasForCurrentServer }
                                if (nextUa != null) {
                                    triedUasForCurrentServer.add(nextUa)
                                    playStream(activeServer.copy(overrideUserAgent = nextUa), channel)
                                    return
                                }
                            }

                            if (channel != null &&
                                currentServerIndex in servers.indices &&
                                (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED)
                            ) {
                                val activeServer = servers[currentServerIndex]
                                val currentMime = StreamSourceFactory.resolveServer(activeServer, channel).mimeType
                                if (currentMime != null) {
                                    triedMimesForCurrentServer.add(currentMime)
                                }
                                val candidateMimes = listOf(
                                    androidx.media3.common.MimeTypes.APPLICATION_M3U8,
                                    androidx.media3.common.MimeTypes.APPLICATION_MPD
                                )
                                val nextMime = candidateMimes.firstOrNull { it !in triedMimesForCurrentServer }
                                if (nextMime != null) {
                                    triedMimesForCurrentServer.add(nextMime)
                                    playStream(activeServer.copy(mimeType = nextMime), channel)
                                    return
                                }
                            }

                            if (channel != null && currentServerIndex + 1 < servers.size) {
                                val nextServerIndex = currentServerIndex + 1
                                playServerAtIndex(nextServerIndex)
                                return
                            }

                            if (channel != null &&
                                !retriedCurrentChannelOnAuthError &&
                                httpCause != null &&
                                (httpCause.responseCode == 401 || httpCause.responseCode == 403)
                            ) {
                                retriedCurrentChannelOnAuthError = true
                                Toast.makeText(
                                    this@MainActivity,
                                    "Refreshing stream token...",
                                    Toast.LENGTH_SHORT
                                ).show()
                                refreshFeedAndRetryChannel(channel)
                                return
                            }
                        }

                        val codeLabel = httpCause?.let { "HTTP ${it.responseCode} (${error.errorCodeName})" }
                            ?: error.errorCodeName
                        Toast.makeText(
                            this@MainActivity,
                            "Stream error: $codeLabel",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            btnPlayPause.setImageResource(android.R.drawable.ic_media_pause)
                        } else if (playbackState == Player.STATE_ENDED && exoPlayer.isCurrentMediaItemLive) {
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }
                })
            }
    }

    @OptIn(UnstableApi::class)
    private fun playStream(server: StreamServer, channel: Channel? = currentSelectedChannel) {
        isUserPaused = false
        player?.let { exo ->
            exo.stop()
            exo.clearMediaItems()
            exo.volume = 1.0f
            val mediaSource = StreamSourceFactory.createMediaSource(
                server = server,
                channel = channel,
                customDefaultUserAgent = currentSettings.playerUserAgent
            )
            exo.setMediaSource(mediaSource)
            exo.prepare()
            exo.playWhenReady = true
        }
    }

    private fun setupPlayerActions() {
        btnQuality.setOnClickListener {
            if (!isScreenLocked) {
                showQualityDialog()
            }
        }

        btnClosePlayer.setOnClickListener {
            if (isFullscreen) {
                toggleFullscreen(false)
            } else {
                player?.stop()
                player?.clearMediaItems()
                playerContainer.visibility = View.GONE
                swipeRefreshLayout.visibility = View.VISIBLE
                swipeRefreshLayout.isEnabled = true
                rvChannels.visibility = View.VISIBLE
                hideGestureIndicatorImmediately()
                resetPlayerBrightness()
                adapter.setSelected(-1)
                restoreChannelFocus()
            }
        }

        btnPlayPause.setOnClickListener {
            player?.let { exo ->
                if (exo.isPlaying) {
                    isUserPaused = true
                    exo.pause()
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_play)
                } else {
                    isUserPaused = false
                    exo.play()
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_pause)
                }
            }
            restartAutoHideTimer()
        }

        val resizeModes = intArrayOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
        )
        val modeNames = arrayOf(
            "Fit to Screen",
            "Fill / Stretch",
            "Zoom / Crop",
            "Center / Original"
        )

        btnAspectRatio.setOnClickListener {
            if (!isScreenLocked) {
                currentResizeModeIndex = (currentResizeModeIndex + 1) % resizeModes.size
                playerView.resizeMode = resizeModes[currentResizeModeIndex]
                Toast.makeText(this, modeNames[currentResizeModeIndex], Toast.LENGTH_SHORT).show()
                restartAutoHideTimer()
            }
        }

        btnFullscreen.setOnClickListener {
            toggleFullscreen(!isFullscreen)
        }

        setupPlayerSwipeGestures()

        playerView.setOnClickListener {
            if (isScreenLocked) {
                btnLock.animate().cancel()
                btnLock.visibility = View.VISIBLE
                btnLock.alpha = 1f
                btnLock.bringToFront()
                hideHandler.removeCallbacks(hideLockRunnable)
                hideHandler.postDelayed(hideLockRunnable, 3000)
                return@setOnClickListener
            }

            if (areControlsVisible) {
                fadeOutControls()
            } else {
                fadeInControls()
                restartAutoHideTimer()
            }
        }

        btnLock.setOnClickListener {
            isScreenLocked = !isScreenLocked
            if (isScreenLocked) {
                hideHandler.removeCallbacks(hideControlsRunnable)
                fadeOutControls()
                hideGestureIndicatorImmediately()
                btnLock.animate().cancel()
                btnLock.visibility = View.VISIBLE
                btnLock.alpha = 1f
                btnLock.bringToFront()
                btnLock.setImageResource(android.R.drawable.ic_lock_lock)
                btnLock.setColorFilter(Color.RED)
                Toast.makeText(this, "Screen Locked. Tap screen to unlock", Toast.LENGTH_SHORT)
                    .show()
                hideHandler.removeCallbacks(hideLockRunnable)
                hideHandler.postDelayed(hideLockRunnable, 2500)
            } else {
                hideHandler.removeCallbacks(hideLockRunnable)
                btnLock.animate().cancel()
                fadeInControls()
                btnLock.setImageResource(android.R.drawable.ic_lock_idle_lock)
                btnLock.setColorFilter(Color.WHITE)
                Toast.makeText(this, "Screen Unlocked", Toast.LENGTH_SHORT).show()
                restartAutoHideTimer()
            }
        }
    }

    private fun setupPlayerSwipeGestures() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val minSwipeSlop = maxOf(
            ViewConfiguration.get(this).scaledTouchSlop,
            (14 * resources.displayMetrics.density).toInt()
        )

        var startX = 0f
        var startY = 0f
        var gestureMode = 0 // 0 = none, 1 = volume (left), 2 = brightness (right)
        var initialVolume = 0f
        var initialBrightness = 0.5f

        playerView.setOnTouchListener { view, event ->
            val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (!isLandscape || isScreenLocked || playerContainer.visibility != View.VISIBLE) {
                gestureMode = 0
                return@setOnTouchListener false
            }

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    gestureMode = 0
                    initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    initialBrightness = readCurrentBrightness()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - startX
                    val dy = startY - event.y // Swipe up = positive, down = negative

                    if (gestureMode == 0 && abs(dy) > minSwipeSlop && abs(dy) > abs(dx) * 1.15f) {
                        gestureMode = if (startX < view.width / 2f) 1 else 2
                    }

                    if (gestureMode == 1) {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val sensitivityHeight = (view.height * 0.60f).coerceAtLeast(180f)
                        val deltaRatio = dy / sensitivityHeight
                        val targetVolFloat = (initialVolume + deltaRatio * maxVol).coerceIn(0f, maxVol.toFloat())
                        val targetVolInt = targetVolFloat.roundToInt().coerceIn(0, maxVol)
                        if (targetVolInt != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolInt, 0)
                        }
                        val percent = ((targetVolFloat / maxVol) * 100f).roundToInt().coerceIn(0, 100)
                        showGestureLevel(isVolume = true, percent = percent)
                    } else if (gestureMode == 2) {
                        val sensitivityHeight = (view.height * 0.60f).coerceAtLeast(180f)
                        val deltaBrightness = dy / sensitivityHeight
                        val targetBrightness = (initialBrightness + deltaBrightness).coerceIn(0.01f, 1.0f)
                        val lp = window.attributes
                        lp.screenBrightness = targetBrightness
                        window.attributes = lp
                        val percent = (targetBrightness * 100f).roundToInt().coerceIn(1, 100)
                        showGestureLevel(isVolume = false, percent = percent)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (gestureMode == 0) {
                        view.performClick()
                    } else {
                        scheduleHideGestureIndicator()
                    }
                    gestureMode = 0
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (gestureMode != 0) {
                        scheduleHideGestureIndicator()
                    }
                    gestureMode = 0
                    true
                }

                else -> false
            }
        }
    }

    private fun readCurrentBrightness(): Float {
        val windowBrightness = window.attributes.screenBrightness
        if (windowBrightness in 0.0f..1.0f) {
            return windowBrightness.coerceIn(0.01f, 1.0f)
        }
        return try {
            val sysBrightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (sysBrightness / 255f).coerceIn(0.01f, 1.0f)
        } catch (_: Exception) {
            0.5f
        }
    }

    private fun showGestureLevel(isVolume: Boolean, percent: Int) {
        hideHandler.removeCallbacks(hideGestureRunnable)
        gestureIndicator.animate().cancel()
        gestureIndicator.alpha = 1f
        gestureIndicator.visibility = View.VISIBLE

        if (isVolume) {
            ivGestureIcon.setImageResource(
                if (percent <= 0) R.drawable.ic_volume_mute_gesture else R.drawable.ic_volume_gesture
            )
        } else {
            ivGestureIcon.setImageResource(R.drawable.ic_brightness_gesture)
        }
        tvGestureValue.text = "$percent%"
        pbGestureLevel.progress = percent
    }

    private fun scheduleHideGestureIndicator() {
        hideHandler.removeCallbacks(hideGestureRunnable)
        hideHandler.postDelayed(hideGestureRunnable, 700L)
    }

    private fun hideGestureIndicatorImmediately() {
        hideHandler.removeCallbacks(hideGestureRunnable)
        if (::gestureIndicator.isInitialized) {
            gestureIndicator.animate().cancel()
            gestureIndicator.visibility = View.GONE
            gestureIndicator.alpha = 1f
        }
    }

    private fun resetPlayerBrightness() {
        val lp = window.attributes
        if (lp.screenBrightness >= 0f) {
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }

    private fun toggleFullscreen(enable: Boolean) {
        isFullscreen = enable
        val isTv = isRunningOnTV()

        if (enable) {
            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            hideSystemUI(true)
            rootLayout.setPadding(0, 0, 0, 0)
            headerLayout.visibility = View.GONE
            categoryScrollView.visibility = View.GONE
            tvAdminNotice.visibility = View.GONE
            swipeRefreshLayout.isEnabled = false
            swipeRefreshLayout.isRefreshing = false
            swipeRefreshLayout.visibility = View.GONE
            rvChannels.visibility = View.GONE

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            playerContainer.layoutParams = params
            playerContainer.requestLayout()

            currentResizeModeIndex = 1
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL

        } else {
            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            hideSystemUI(false)
            headerLayout.visibility = View.VISIBLE
            categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
            updateNoticeBannerVisibility()
            swipeRefreshLayout.visibility = View.VISIBLE
            swipeRefreshLayout.isEnabled = true
            rvChannels.visibility = View.VISIBLE

            val density = resources.displayMetrics.density
            val heightInPx = if (isTv) (320 * density).toInt() else (230 * density).toInt()

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightInPx
            )
            playerContainer.layoutParams = params
            playerContainer.requestLayout()

            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT

            setupSystemWindowInsets()
        }

        fadeInControls()
        restartAutoHideTimer()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            playerContainer.visibility == View.VISIBLE
        ) {
            currentResizeModeIndex = 1
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
        } else if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT && !isFullscreen) {
            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            hideGestureIndicatorImmediately()
        }
    }

    private fun restartAutoHideTimer() {
        hideHandler.removeCallbacks(hideControlsRunnable)
        if (!isScreenLocked) {
            hideHandler.postDelayed(hideControlsRunnable, 2000)
        }
    }

    private fun fadeOutControls() {
        areControlsVisible = false
        val duration = 300L

        playerTopOverlay.animate().cancel()
        playerTopOverlay.animate().alpha(0f).setDuration(duration).withEndAction {
            if (!areControlsVisible) {
                playerTopOverlay.visibility = View.GONE
            }
        }.start()

        playerBottomOverlay.animate().cancel()
        playerBottomOverlay.animate().alpha(0f).setDuration(duration).withEndAction {
            if (!areControlsVisible) {
                playerBottomOverlay.visibility = View.GONE
            }
        }.start()

        if (!isScreenLocked) {
            btnLock.animate().cancel()
            btnLock.animate().alpha(0f).setDuration(duration).withEndAction {
                if (!areControlsVisible && !isScreenLocked) {
                    btnLock.visibility = View.GONE
                }
            }.start()
        }
    }

    private fun fadeInControls() {
        areControlsVisible = true
        val duration = 250L

        if (!isScreenLocked) {
            playerTopOverlay.animate().cancel()
            playerTopOverlay.visibility = View.VISIBLE
            playerTopOverlay.animate().alpha(1f).setDuration(duration).start()

            playerBottomOverlay.animate().cancel()
            playerBottomOverlay.visibility = View.VISIBLE
            playerBottomOverlay.animate().alpha(1f).setDuration(duration).start()

            btnLock.animate().cancel()
            btnLock.visibility = View.VISIBLE
            btnLock.animate().alpha(1f).setDuration(duration).start()

            btnPlayPause.post {
                btnPlayPause.requestFocus()
            }
        }
    }

    private fun hideSystemUI(hide: Boolean) {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onBackPressed() {
        val isTv = isRunningOnTV()

        if (isSearchOpen) {
            setSearchOpen(false)
            return
        }

        if (isFullscreen && !isTv) {
            toggleFullscreen(false)
            return
        }

        if (playerContainer.visibility == View.VISIBLE) {
            player?.stop()
            player?.clearMediaItems()
            playerContainer.visibility = View.GONE
            isFullscreen = false

            headerLayout.visibility = View.VISIBLE
            categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
            swipeRefreshLayout.visibility = View.VISIBLE
            swipeRefreshLayout.isEnabled = true
            rvChannels.visibility = View.VISIBLE

            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            adapter.setSelected(-1)
            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            hideGestureIndicatorImmediately()
            resetPlayerBrightness()
            hideSystemUI(false)
            restoreChannelFocus()
            return
        }

        if (::overlayCustomSignIn.isInitialized && overlayCustomSignIn.visibility == View.VISIBLE) {
            super.onBackPressed()
            return
        }

        super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        if (playerContainer.visibility == View.VISIBLE && !isUserPaused && updateDialog?.isShowing != true) {
            player?.play()
        }
        startPeriodicSync()
        updateSubscriptionUiState()
    }

    override fun onPause() {
        super.onPause()
        stopPeriodicSync()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPeriodicSync()
        refreshPremiumDialogUi = null
        premiumDialog?.dismiss()
        premiumDialog = null
        requestQueue?.cancelAll(TAG_CHANNEL_FETCH)
        requestQueue?.cancelAll(TAG_APP_UPDATE)
        expiryRunnable?.let { expiryHandler.removeCallbacks(it) }
        expiryRunnable = null
        splashRunnable?.let { hideHandler.removeCallbacks(it) }
        splashRunnable = null
        pendingShowUpdateAfterSplash = null
        pendingExpiredShowAction = null
        updateDialog?.dismiss()
        updateDialog = null
        isShowingAdminPushUpdateDialog = false
        activeAdminUpdateSignature = ""
        parseExecutor.shutdownNow()
        syncRunnable?.let { syncHandler.removeCallbacks(it) }
        hideHandler.removeCallbacks(hideControlsRunnable)
        hideHandler.removeCallbacks(hideLockRunnable)
        hideHandler.removeCallbacks(hideGestureRunnable)
        player?.release()
        player = null
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> {
                if (playerContainer.visibility == View.VISIBLE) {
                    if (isScreenLocked) {
                        btnLock.visibility = View.VISIBLE
                        btnLock.alpha = 1f
                        btnLock.requestFocus()
                        hideHandler.removeCallbacks(hideLockRunnable)
                        hideHandler.postDelayed(hideLockRunnable, 3000)
                        return true
                    }

                    if (!areControlsVisible) {
                        fadeInControls()
                        btnPlayPause.requestFocus()
                        restartAutoHideTimer()
                        return true
                    }
                }

                currentFocus?.performClick()
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (playerContainer.visibility == View.VISIBLE && !areControlsVisible && !isScreenLocked) {
                    fadeInControls()
                    btnPlayPause.requestFocus()
                    restartAutoHideTimer()
                    return true
                }
            }

            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                btnPlayPause.performClick()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    @OptIn(UnstableApi::class)
    private fun findHttpErrorCause(error: Throwable?): HttpDataSource.InvalidResponseCodeException? {
        var current = error
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current
            }
            current = current.cause
        }
        return null
    }

    companion object {
        private const val TAG_CHANNEL_FETCH = "channel_fetch"
        private const val TAG_APP_UPDATE = "app_update"
    }

    private fun resolveChannelFeedUrl(): String {
        return currentSettings.channelFeedUrl.trim()
    }

    private fun resolveActiveFeedUrls(): List<String> {
        val urls = LinkedHashSet<String>()
        val primaryUrl = resolveChannelFeedUrl()
        if (currentSettings.includeDefaultFeed && primaryUrl.startsWith("http", ignoreCase = true)) {
            urls.add(primaryUrl)
        }
        currentPlaylists
            .filter { it.enabled && it.url.trim().startsWith("http", ignoreCase = true) }
            .forEach { urls.add(it.url.trim()) }
        return urls.toList()
    }

    private fun buildFeedSourceSignature(): String {
        return resolveActiveFeedUrls().joinToString("|")
    }

    private fun evaluateAdminPushUpdate(): Boolean {
        if (isFinishing || isDestroyed) return false
        val settings = currentSettings
        if (!settings.updateEnabled) {
            if (isShowingAdminPushUpdateDialog) {
                updateDialog?.dismiss()
                updateDialog = null
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
            }
            return false
        }

        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        val currentVersionName = packageInfo.versionName ?: "1.0"
        val targetVersionCode = settings.updateVersionCode

        if (targetVersionCode <= 0L || currentVersionCode >= targetVersionCode) {
            if (isShowingAdminPushUpdateDialog) {
                updateDialog?.dismiss()
                updateDialog = null
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
            }
            return true
        }

        if (!settings.updateForce && dismissedAdminUpdateVersionCode == targetVersionCode) {
            return true
        }

        val signature = listOf(
            settings.updateVersionCode,
            settings.updateVersionName,
            settings.updateForce,
            settings.updateTitle,
            settings.updateWhatsNew,
            settings.updateMessage,
            settings.updateUrl,
            settings.updateButtonText
        ).joinToString("|")

        if (isShowingAdminPushUpdateDialog && activeAdminUpdateSignature == signature && updateDialog?.isShowing == true) {
            return true
        }

        val title = settings.updateTitle.trim().ifBlank {
            if (settings.updateForce) "Update Required" else "Update Available"
        }
        val newVersion = settings.updateVersionName.trim().ifBlank { "v$targetVersionCode" }
        val whatsNew = settings.updateWhatsNew.trim().replace("\\n", "\n")
            .ifBlank { "Bug Fixes & Better Stability" }
        val message = settings.updateMessage.trim().replace("\\n", "\n")
            .ifBlank { "A new version of MiniTV is ready. Please update to continue." }
        val updateUrl = settings.updateUrl.trim()
        val buttonText = settings.updateButtonText.trim().ifBlank { "UPDATE NOW" }

        val showAction: () -> Unit = {
            if (!isFinishing && !isDestroyed) {
                if (updateDialog?.isShowing == true) {
                    updateDialog?.dismiss()
                    updateDialog = null
                }
                isShowingAdminPushUpdateDialog = true
                activeAdminUpdateSignature = signature
                showUpdateDialog(
                    title = title,
                    currentVersion = currentVersionName,
                    newVersion = newVersion,
                    whatsNew = whatsNew,
                    message = message,
                    updateUrl = updateUrl,
                    buttonText = buttonText,
                    forceUpdate = settings.updateForce,
                    isAdminPush = true,
                    versionCodeForDismiss = targetVersionCode
                )
            }
        }

        if (!isSplashFinished) {
            pendingShowUpdateAfterSplash = { window.decorView.post(showAction) }
        } else {
            window.decorView.post(showAction)
        }
        return true
    }

    private fun checkAppUpdate() {
        evaluateAdminPushUpdate()
    }

    private fun showUpdateDialog(
        title: String,
        currentVersion: String,
        newVersion: String,
        whatsNew: String,
        message: String,
        updateUrl: String,
        buttonText: String,
        forceUpdate: Boolean,
        isAdminPush: Boolean = false,
        versionCodeForDismiss: Long = -1L
    ) {
        if (isFinishing || isDestroyed) return
        if (updateDialog?.isShowing == true) return

        player?.pause()

        val dialogView = layoutInflater.inflate(R.layout.dialog_app_update, null)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tvUpdateTitle)
        val tvAppName = dialogView.findViewById<TextView>(R.id.tvUpdateAppName)
        val tvCurrent = dialogView.findViewById<TextView>(R.id.tvCurrentVersion)
        val tvNew = dialogView.findViewById<TextView>(R.id.tvNewVersion)
        val tvWhatsNew = dialogView.findViewById<TextView>(R.id.tvWhatsNew)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tvUpdateMessage)
        val btnUpdateNow = dialogView.findViewById<TextView>(R.id.btnUpdateNow)
        val btnUpdateLater = dialogView.findViewById<TextView>(R.id.btnUpdateLater)

        tvTitle.text = title
        tvAppName.text = "MiniTV"
        tvCurrent.text = "Current $currentVersion"
        tvNew.text = "New Version $newVersion"
        tvWhatsNew.text = whatsNew
        tvMessage.text = message
        btnUpdateNow.text = buttonText

        btnUpdateNow.applyTvFocusEffect(1.04f)
        btnUpdateLater.visibility = if (forceUpdate) View.GONE else View.VISIBLE
        btnUpdateLater.applyTvFocusEffect(1.04f)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(!forceUpdate)
            .create()

        dialog.setCancelable(!forceUpdate)
        dialog.setCanceledOnTouchOutside(!forceUpdate)
        dialog.setOnKeyListener { _, keyCode, _ ->
            if (keyCode == KeyEvent.KEYCODE_BACK) forceUpdate else false
        }
        dialog.setOnDismissListener {
            if (updateDialog === dialog) {
                updateDialog = null
            }
            if (isAdminPush) {
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
                if (!forceUpdate && versionCodeForDismiss > 0L) {
                    dismissedAdminUpdateVersionCode = versionCodeForDismiss
                }
            }
        }

        btnUpdateNow.setOnClickListener {
            if (updateUrl.isBlank()) {
                Toast.makeText(this, "Update link unavailable", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl))
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "Unable to open update link", Toast.LENGTH_SHORT).show()
            }
        }

        btnUpdateLater.setOnClickListener {
            if (!forceUpdate) {
                if (isAdminPush && versionCodeForDismiss > 0L) {
                    dismissedAdminUpdateVersionCode = versionCodeForDismiss
                }
                dialog.dismiss()
            }
        }

        updateDialog = dialog
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val maxDialogWidth = (360 * resources.displayMetrics.density).toInt()
            val screenMarginWidth = (resources.displayMetrics.widthPixels * 0.90f).toInt()
            setLayout(minOf(maxDialogWidth, screenMarginWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.75f)
        }

        btnUpdateNow.post {
            btnUpdateNow.requestFocus()
        }
    }

    private fun refreshFeedAndRetryChannel(targetChannel: Channel) {
        val urls = resolveActiveFeedUrls()
        if (urls.isEmpty()) return
        val onRefreshed: () -> Unit = {
            val refreshed = allChannels.firstOrNull {
                (targetChannel.id.isNotEmpty() && it.id == targetChannel.id) ||
                    it.name.equals(targetChannel.name, ignoreCase = true)
            }
            if (refreshed != null) {
                currentSelectedChannel = refreshed
                currentServerIndex = 0
                val servers = getChannelServers(refreshed)
                if (servers.isNotEmpty()) {
                    playServerAtIndex(0)
                }
            }
        }
        if (urls.size == 1) {
            fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = false, onSuccess = onRefreshed)
        } else {
            fetchMultipleChannelFeeds(urls, showLoadedToast = false, onSuccess = onRefreshed)
        }
    }

    private fun fetchChannelsGist() {
        if (currentSession == null) return
        val urls = resolveActiveFeedUrls()
        val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)

        // 1. Instant cache-first load (<10ms) off the main thread so channels appear immediately
        parseExecutor.execute {
            val cachedRaw = prefs.getString("cached_raw_feed", null)
            var loadedFromCache = false
            if (!cachedRaw.isNullOrBlank()) {
                try {
                    val cachedResult = parseFeedPayload(cachedRaw)
                    if (cachedResult.channels.isNotEmpty()) {
                        val sig = "${cachedRaw.length}:${cachedRaw.hashCode()}"
                        lastAppliedFeedSignature = sig
                        loadedFromCache = true
                        hasCachedChannelsOnLaunch = true
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                applyFetchedChannels(cachedResult.channels, showToast = false)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
            if (!loadedFromCache) {
                // No cache yet: fetch immediately from network
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        if (urls.isEmpty()) {
                            isInitialFeedFetchRunning = false
                            swipeRefreshLayout.isRefreshing = false
                            applyFetchedChannels(emptyList(), showToast = false)
                        } else {
                            isInitialFeedFetchRunning = true
                            if (urls.size == 1) {
                                fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = true)
                            } else {
                                fetchMultipleChannelFeeds(urls, showLoadedToast = true)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun triggerHomeAutoRefreshAfterSplash() {
        if (playerContainer.visibility == View.VISIBLE) return
        if (hasCachedChannelsOnLaunch) {
            swipeRefreshLayout.post {
                if (!isFinishing && !isDestroyed && playerContainer.visibility != View.VISIBLE) {
                    swipeRefreshLayout.isRefreshing = true
                    refreshHomeFeed(isManual = false)
                }
            }
        } else if (isInitialFeedFetchRunning) {
            swipeRefreshLayout.post {
                if (!isFinishing && !isDestroyed && isInitialFeedFetchRunning && playerContainer.visibility != View.VISIBLE) {
                    swipeRefreshLayout.isRefreshing = true
                }
            }
        }
    }

    private fun refreshHomeFeed(isManual: Boolean) {
        if (currentSession == null) {
            swipeRefreshLayout.isRefreshing = false
            isInitialFeedFetchRunning = false
            if (isManual) {
                Toast.makeText(
                    this,
                    "Please sign in with your User ID & Password first.",
                    Toast.LENGTH_SHORT
                ).show()
                showCustomSignInOverlay()
            }
            return
        }
        val urls = resolveActiveFeedUrls()
        requestQueue?.cancelAll(TAG_CHANNEL_FETCH)
        if (urls.isEmpty()) {
            val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
            prefs.edit().remove("cached_raw_feed").apply()
            lastAppliedFeedSignature = ""
            isInitialFeedFetchRunning = false
            swipeRefreshLayout.isRefreshing = false
            applyFetchedChannels(emptyList(), showToast = false)
            if (isManual) {
                Toast.makeText(
                    this,
                    "No active playlists enabled in Web Admin Panel.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        isInitialFeedFetchRunning = true
        if (urls.size == 1) {
            fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = isManual)
        } else {
            fetchMultipleChannelFeeds(urls, showLoadedToast = isManual)
        }
        if (isManual) {
            checkAppUpdate()
        }
    }

    private fun resolveLastChannelIndex(): Int {
        if (displayedList.isEmpty()) return RecyclerView.NO_POSITION
        if (lastFocusedChannelPosition in displayedList.indices) {
            val itemAtPos = displayedList[lastFocusedChannelPosition]
            if ((lastFocusedChannelId.isNotEmpty() && itemAtPos.id == lastFocusedChannelId) ||
                (lastFocusedChannelName.isNotEmpty() && itemAtPos.name == lastFocusedChannelName)
            ) {
                return lastFocusedChannelPosition
            }
        }
        if (lastFocusedChannelId.isNotEmpty()) {
            val byId = displayedList.indexOfFirst { it.id == lastFocusedChannelId }
            if (byId != -1) return byId
        }
        if (lastFocusedChannelName.isNotEmpty()) {
            val byName = displayedList.indexOfFirst { it.name == lastFocusedChannelName }
            if (byName != -1) return byName
        }
        return if (lastFocusedChannelPosition in displayedList.indices) {
            lastFocusedChannelPosition
        } else {
            RecyclerView.NO_POSITION
        }
    }

    private fun restoreChannelFocus() {
        if (displayedList.isEmpty()) return
        val targetIndex = resolveLastChannelIndex()
        if (targetIndex !in displayedList.indices) {
            if (isRunningOnTV()) restoreChannelFocusOrFirst()
            return
        }
        focusChannelAtIndex(targetIndex)
    }

    private fun restoreChannelFocusOrFirst() {
        if (displayedList.isEmpty()) return
        val targetIndex = resolveLastChannelIndex().let {
            if (it in displayedList.indices) it else 0
        }
        focusChannelAtIndex(targetIndex)
    }

    private fun focusChannelAtIndex(targetIndex: Int) {
        if (targetIndex !in displayedList.indices) return
        rvChannels.post {
            if (isFinishing || isDestroyed || rvChannels.visibility != View.VISIBLE) return@post
            val existingHolder = rvChannels.findViewHolderForAdapterPosition(targetIndex)
            if (existingHolder != null) {
                existingHolder.itemView.requestFocus()
            } else {
                (rvChannels.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(targetIndex, 0)
                rvChannels.post {
                    if (isFinishing || isDestroyed || rvChannels.visibility != View.VISIBLE) return@post
                    rvChannels.findViewHolderForAdapterPosition(targetIndex)?.itemView?.requestFocus()
                }
            }
        }
    }

    private data class ParsedFeedResult(
        val channels: List<Channel>,
        val fallbackUrl: String?
    )

    private fun fetchChannelsFromUrl(
        url: String,
        depth: Int,
        showLoadedToast: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
        val queue = requestQueue ?: Volley.newRequestQueue(applicationContext).also { requestQueue = it }
        val request = object : StringRequest(
            Request.Method.GET,
            url,
            Response.Listener { response ->
                if (!isFinishing && !isDestroyed) {
                    parseExecutor.execute {
                        try {
                            val trimmed = response.trim()
                            val parsed = parseFeedPayload(trimmed)

                            if (parsed.channels.isEmpty() && parsed.fallbackUrl != null && depth < 2) {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        fetchChannelsFromUrl(parsed.fallbackUrl, depth + 1, showLoadedToast, onSuccess)
                                    }
                                }
                            } else if (parsed.channels.isNotEmpty()) {
                                val newSig = "${trimmed.length}:${trimmed.hashCode()}"
                                val hadChannelsBefore = lastAppliedFeedSignature.isNotEmpty()
                                val changed = newSig != lastAppliedFeedSignature
                                if (changed) {
                                    prefs.edit().putString("cached_raw_feed", trimmed).apply()
                                    lastAppliedFeedSignature = newSig
                                }
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                        if (changed) {
                                            applyFetchedChannels(
                                                parsed.channels,
                                                showToast = showLoadedToast && !hadChannelsBefore
                                            )
                                        } else if (showLoadedToast && hadChannelsBefore) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Refreshed ${allChannels.size} channels",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        onSuccess?.invoke()
                                    }
                                }
                            } else if (depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                        Toast.makeText(
                                            this@MainActivity,
                                            "No channels found in feed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            } else {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    isInitialFeedFetchRunning = false
                                    swipeRefreshLayout.isRefreshing = false
                                    if (depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Failed to load channels: ${e.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    }
                }
            },
            Response.ErrorListener { error ->
                error.printStackTrace()
                if (!isFinishing && !isDestroyed) {
                    isInitialFeedFetchRunning = false
                    swipeRefreshLayout.isRefreshing = false
                }
                if (!isFinishing && !isDestroyed && depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                    val statusCode = error.networkResponse?.statusCode
                    val msg = if (statusCode != null) {
                        "Failed to load channels (Code: $statusCode)"
                    } else {
                        "Failed to load channels: ${error.message ?: "Network error"}"
                    }
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            override fun parseNetworkResponse(response: NetworkResponse?): Response<String> {
                val parsed = response?.data?.let { String(it, Charsets.UTF_8) } ?: ""
                return Response.success(parsed, HttpHeaderParser.parseCacheHeaders(response))
            }

            override fun getHeaders(): MutableMap<String, String> {
                return hashMapOf(
                    "User-Agent" to "Mozilla/5.0 (Android; Mobile)",
                    "Accept" to "application/json, text/plain, */*"
                )
            }
        }.apply {
            setShouldCache(false)
            retryPolicy = DefaultRetryPolicy(10_000, 1, 1.0f)
            tag = TAG_CHANNEL_FETCH
        }
        queue.add(request)
    }

    private fun fetchMultipleChannelFeeds(
        urls: List<String>,
        showLoadedToast: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        val queue = requestQueue ?: Volley.newRequestQueue(applicationContext).also { requestQueue = it }
        val resultsLock = Any()
        val orderedResults = arrayOfNulls<List<Channel>>(urls.size)
        var completedCount = 0

        fun onSingleFeedSettled() {
            val allLists: List<List<Channel>>? = synchronized(resultsLock) {
                completedCount++
                if (completedCount < urls.size) null
                else orderedResults.map { it ?: emptyList() }
            }
            if (allLists == null) return

            parseExecutor.execute {
                val merged = ArrayList<Channel>()
                val seen = HashSet<String>()
                for (list in allLists) {
                    for (ch in list) {
                        val key = "${ch.name.trim().lowercase()}|${ch.servers.firstOrNull()?.url.orEmpty().trim()}"
                        if (seen.add(key)) {
                            merged.add(ch)
                        }
                    }
                }
                val sig = "multi:${urls.joinToString(",")}:${merged.size}:${merged.hashCode()}"
                val changed = sig != lastAppliedFeedSignature
                lastAppliedFeedSignature = sig

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        isInitialFeedFetchRunning = false
                        swipeRefreshLayout.isRefreshing = false
                        if (changed || allChannels.isEmpty()) {
                            applyFetchedChannels(merged, showToast = showLoadedToast)
                        } else if (showLoadedToast) {
                            Toast.makeText(
                                this@MainActivity,
                                "Refreshed ${allChannels.size} channels",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        onSuccess?.invoke()
                    }
                }
            }
        }

        urls.forEachIndexed { index, feedUrl ->
            fun fetchOne(targetUrl: String, depth: Int) {
                val req = object : StringRequest(
                    Request.Method.GET,
                    targetUrl,
                    Response.Listener { response ->
                        if (isFinishing || isDestroyed) return@Listener
                        parseExecutor.execute {
                            try {
                                val parsed = parseFeedPayload(response.trim())
                                if (parsed.channels.isEmpty() && parsed.fallbackUrl != null && depth < 1) {
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) {
                                            fetchOne(parsed.fallbackUrl, depth + 1)
                                        }
                                    }
                                    return@execute
                                }
                                synchronized(resultsLock) {
                                    orderedResults[index] = parsed.channels
                                }
                            } catch (_: Exception) {
                                synchronized(resultsLock) {
                                    orderedResults[index] = emptyList()
                                }
                            }
                            onSingleFeedSettled()
                        }
                    },
                    Response.ErrorListener {
                        synchronized(resultsLock) {
                            orderedResults[index] = emptyList()
                        }
                        onSingleFeedSettled()
                    }
                ) {
                    override fun parseNetworkResponse(response: NetworkResponse?): Response<String> {
                        val parsed = response?.data?.let { String(it, Charsets.UTF_8) } ?: ""
                        return Response.success(parsed, HttpHeaderParser.parseCacheHeaders(response))
                    }

                    override fun getHeaders(): MutableMap<String, String> {
                        return hashMapOf(
                            "User-Agent" to "Mozilla/5.0 (Android; Mobile)",
                            "Accept" to "application/json, text/plain, */*"
                        )
                    }
                }.apply {
                    setShouldCache(false)
                    retryPolicy = DefaultRetryPolicy(10_000, 1, 1.0f)
                    tag = TAG_CHANNEL_FETCH
                }
                queue.add(req)
            }
            fetchOne(feedUrl, 0)
        }
    }

    private fun applyFetchedChannels(channels: List<Channel>, showToast: Boolean) {
        allChannels.clear()
        allChannels.addAll(channels)
        setupCategories()
        filterChannels(etSearch.text.toString())

        if (isRunningOnTV() && displayedList.isNotEmpty() && playerContainer.visibility != View.VISIBLE && overlayCustomSignIn.visibility != View.VISIBLE) {
            if (lastFocusedChannelPosition != RecyclerView.NO_POSITION) {
                restoreChannelFocus()
            } else if (currentFocus == null || currentFocus === rvChannels) {
                restoreChannelFocusOrFirst()
            }
        }

        if (showToast) {
            Toast.makeText(
                this@MainActivity,
                "Loaded ${allChannels.size} channels",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun parseFeedPayload(trimmed: String): ParsedFeedResult {
        val fetchedList = ArrayList<Channel>()
        var firstFallbackUrl: String? = null
        var baseStreamUrl = ""

        when {
            trimmed.startsWith("[") -> {
                val jsonArray = JSONArray(trimmed)
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.opt(i)
                    when (item) {
                        is JSONObject -> {
                            parseChannelObject(item, baseStreamUrl)?.let { fetchedList.add(it) }
                        }
                        is String -> {
                            val str = item.trim()
                            if (str.startsWith("http", ignoreCase = true)) {
                                if (firstFallbackUrl == null) firstFallbackUrl = str
                                if (baseStreamUrl.isEmpty()) baseStreamUrl = str
                            }
                        }
                    }
                }
            }

            trimmed.startsWith("{") -> {
                val rootObj = JSONObject(trimmed)
                val nestedArray = rootObj.optJSONArray("channels")
                    ?: rootObj.optJSONArray("Channel")
                    ?: rootObj.optJSONArray("data")
                val nestedObj = if (nestedArray == null) {
                    rootObj.optJSONObject("channels")
                        ?: rootObj.optJSONObject("Channel")
                        ?: rootObj.optJSONObject("data")
                } else {
                    null
                }

                if (nestedArray != null) {
                    for (i in 0 until nestedArray.length()) {
                        val item = nestedArray.opt(i)
                        if (item is JSONObject) {
                            parseChannelObject(item, baseStreamUrl)?.let { fetchedList.add(it) }
                        } else if (item is String && item.startsWith("http", ignoreCase = true)) {
                            if (firstFallbackUrl == null) firstFallbackUrl = item.trim()
                            if (baseStreamUrl.isEmpty()) baseStreamUrl = item.trim()
                        }
                    }
                } else if (nestedObj != null) {
                    val keys = nestedObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = nestedObj.opt(key)
                        if (value is JSONObject) {
                            parseChannelObject(value, baseStreamUrl)?.let { fetchedList.add(it) }
                        } else if (value is String && value.startsWith("http", ignoreCase = true)) {
                            if (firstFallbackUrl == null) firstFallbackUrl = value.trim()
                            if (baseStreamUrl.isEmpty()) baseStreamUrl = value.trim()
                        }
                    }
                } else if (rootObj.has("name") && (rootObj.has("serverList") || rootObj.has("servers") || rootObj.has("url"))) {
                    parseChannelObject(rootObj, baseStreamUrl)?.let { fetchedList.add(it) }
                } else {
                    val keys = rootObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = rootObj.opt(key)
                        when (value) {
                            is JSONObject -> {
                                parseChannelObject(value, baseStreamUrl)?.let { fetchedList.add(it) }
                            }
                            is String -> {
                                val str = value.trim()
                                if (str.startsWith("http", ignoreCase = true)) {
                                    if (firstFallbackUrl == null) firstFallbackUrl = str
                                    if (baseStreamUrl.isEmpty()) baseStreamUrl = str
                                }
                            }
                        }
                    }
                }
            }

            trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.contains("#EXTINF", ignoreCase = true) -> {
                fetchedList.addAll(parseM3uChannels(trimmed))
            }

            trimmed.startsWith("http", ignoreCase = true) -> {
                firstFallbackUrl = trimmed.lines().first().trim()
            }
        }

        return ParsedFeedResult(fetchedList, firstFallbackUrl)
    }

    private fun resolveChannelUrl(rawUrl: String, baseStreamUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (baseStreamUrl.isEmpty()) return trimmed
        val cleanBase = baseStreamUrl.trimEnd('/')
        val cleanPath = trimmed.trimStart('/')
        return "$cleanBase/$cleanPath"
    }

    private fun parseChannelObject(obj: JSONObject, baseStreamUrl: String): Channel? {
        val id = obj.optString("id", "")
        val name = obj.optString("name", obj.optString("title", "")).trim()
        val logo = obj.optString("logo", obj.optString("tvgLogo", ""))
        val logoUrl = obj.optString("logoUrl", logo)
        val category = obj.optString("category", obj.optString("group", "All")).ifBlank { "All" }

        val channelHeaders = extractHeaders(obj)
        val channelDrmScheme = extractDrmScheme(obj)
        val channelDrmLicense = extractDrmLicense(obj)
        val channelKeyId = obj.optString("keyId", obj.optString("kid", ""))
        val channelKey = obj.optString("key", "")
        val channelMime = StreamSourceFactory.normalizeMimeType(
            obj.optString("mimeType", obj.optString("type", ""))
        )

        val serversUrlList = ArrayList<String>()
        val parsedServers = ArrayList<StreamServer>()
        val serverItems = ArrayList<Any>()
        val serverArray = obj.optJSONArray("serverList") ?: obj.optJSONArray("servers")
        if (serverArray != null) {
            for (j in 0 until serverArray.length()) {
                serverArray.opt(j)?.let { serverItems.add(it) }
            }
        } else {
            val serverObj = obj.optJSONObject("serverList") ?: obj.optJSONObject("servers")
            if (serverObj != null) {
                val keys = serverObj.keys()
                while (keys.hasNext()) {
                    serverObj.opt(keys.next())?.let { serverItems.add(it) }
                }
            }
        }

        for (rawItem in serverItems) {
            if (rawItem is JSONObject) {
                val rawUrl = extractFirstNonBlank(
                    rawItem,
                    "url", "streamUrl", "mpd", "link", "stream", "src", "hls", "m3u8", "dash"
                )
                val sUrl = resolveChannelUrl(rawUrl, baseStreamUrl)
                if (sUrl.isNotEmpty()) {
                    val sHeaders = LinkedHashMap(channelHeaders).apply {
                        putAll(extractHeaders(rawItem))
                    }
                    val sScheme = extractDrmScheme(rawItem).ifBlank { channelDrmScheme }
                    val sLicense = extractDrmLicense(rawItem).ifBlank { channelDrmLicense }
                    val sKeyId = rawItem.optString("keyId", rawItem.optString("kid", channelKeyId))
                    val sKey = rawItem.optString("key", channelKey)
                    val sMime = StreamSourceFactory.normalizeMimeType(
                        rawItem.optString("mimeType", rawItem.optString("type", ""))
                    ) ?: channelMime
                    val sLabel = rawItem.optString("label", rawItem.optString("name", ""))

                    serversUrlList.add(sUrl)
                    parsedServers.add(
                        StreamServer(
                            url = sUrl,
                            label = sLabel,
                            mimeType = sMime,
                            drmScheme = sScheme,
                            drmLicense = sLicense,
                            keyId = sKeyId,
                            key = sKey,
                            headers = sHeaders
                        )
                    )
                }
            } else if (rawItem is String) {
                val sUrl = resolveChannelUrl(rawItem, baseStreamUrl)
                if (sUrl.isNotEmpty() && sUrl != "null") {
                    serversUrlList.add(sUrl)
                    parsedServers.add(
                        StreamServer(
                            url = sUrl,
                            mimeType = channelMime,
                            drmScheme = channelDrmScheme,
                            drmLicense = channelDrmLicense,
                            keyId = channelKeyId,
                            key = channelKey,
                            headers = channelHeaders
                        )
                    )
                }
            }
        }

        // Also support single-URL channel object ("url" / "streamUrl" / "mpd" / "server" / ...)
        if (parsedServers.isEmpty()) {
            val singleRaw = extractFirstNonBlank(
                obj,
                "url", "streamUrl", "mpd", "server", "link", "stream", "src", "hls", "m3u8", "dash"
            )
            val singleUrl = resolveChannelUrl(singleRaw, baseStreamUrl)
            if (singleUrl.isNotEmpty()) {
                serversUrlList.add(singleUrl)
                parsedServers.add(
                    StreamServer(
                        url = singleUrl,
                        mimeType = channelMime,
                        drmScheme = channelDrmScheme,
                        drmLicense = channelDrmLicense,
                        keyId = channelKeyId,
                        key = channelKey,
                        headers = channelHeaders
                    )
                )
            }
        }

        if (name.isEmpty() && parsedServers.isEmpty()) return null

        val resId = if (logo.isNotEmpty() && !logo.startsWith("http")) {
            drawableIdCache.getOrPut(logo) {
                resources.getIdentifier(logo, "drawable", packageName)
            }
        } else {
            0
        }

        return Channel(
            id = id,
            name = name.ifEmpty { "Channel" },
            logo = logo,
            logoUrl = logoUrl,
            logoResId = resId,
            category = category,
            serverList = serversUrlList,
            servers = parsedServers,
            drmScheme = channelDrmScheme,
            drmLicense = channelDrmLicense,
            keyId = channelKeyId,
            key = channelKey,
            headers = channelHeaders,
            mimeType = channelMime
        )
    }

    private fun parseM3uChannels(playlist: String): List<Channel> {
        val result = ArrayList<Channel>()
        var currentName = ""
        var currentLogo = ""
        var currentCategory = "All"
        var currentDrmScheme = ""
        var currentDrmLicense = ""
        val currentHeaders = LinkedHashMap<String, String>()

        for (rawLine in playlist.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    currentDrmScheme = ""
                    currentDrmLicense = ""
                    currentHeaders.clear()
                    currentName = line.substringAfterLast(',', "").trim()
                    currentLogo = extractM3uAttr(line, "tvg-logo")
                    currentCategory = extractM3uAttr(line, "group-title").ifBlank { "All" }
                    val infUa = extractM3uAttr(line, "http-user-agent").ifBlank { extractM3uAttr(line, "user-agent") }
                    if (infUa.isNotEmpty()) currentHeaders["User-Agent"] = infUa
                    val infRef = extractM3uAttr(line, "http-referrer").ifBlank { extractM3uAttr(line, "referer") }
                    if (infRef.isNotEmpty()) currentHeaders["Referer"] = infRef
                    val infCookie = extractM3uAttr(line, "http-cookie").ifBlank { extractM3uAttr(line, "cookie") }
                    if (infCookie.isNotEmpty()) currentHeaders["Cookie"] = infCookie
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter("#KODIPROP:", "").trim()
                    val key = prop.substringBefore('=', "").trim().lowercase()
                    val value = prop.substringAfter('=', "").trim()
                    when (key) {
                        "inputstream.adaptive.license_type" -> {
                            currentDrmScheme = when {
                                value.contains("clearkey", ignoreCase = true) -> "clearkey"
                                value.contains("widevine", ignoreCase = true) -> "widevine"
                                value.contains("playready", ignoreCase = true) -> "playready"
                                else -> value
                            }
                        }
                        "inputstream.adaptive.license_key" -> {
                            currentDrmLicense = value
                        }
                        "inputstream.adaptive.stream_headers",
                        "inputstream.adaptive.manifest_headers",
                        "inputstream.adaptive.play_headers" -> {
                            currentHeaders.putAll(parseHeaderString(value))
                        }
                    }
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter("#EXTVLCOPT:", "").trim()
                    val key = opt.substringBefore('=', "").trim().lowercase()
                    val value = opt.substringAfter('=', "").trim().trim('"', '\'')
                    when (key) {
                        "http-user-agent" -> if (value.isNotEmpty()) currentHeaders["User-Agent"] = value
                        "http-referrer", "http-referer" -> if (value.isNotEmpty()) currentHeaders["Referer"] = value
                        "http-origin" -> if (value.isNotEmpty()) currentHeaders["Origin"] = value
                        "http-cookie" -> if (value.isNotEmpty()) currentHeaders["Cookie"] = value
                    }
                }

                line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    val jsonStr = line.substringAfter("#EXTHTTP:", "").trim()
                    try {
                        val obj = JSONObject(jsonStr)
                        val iter = obj.keys()
                        while (iter.hasNext()) {
                            val k = iter.next()
                            val v = obj.optString(k, "")
                            if (k.isNotBlank() && v.isNotBlank()) currentHeaders[k] = v
                        }
                    } catch (_: Exception) {
                    }
                }

                !line.startsWith("#") -> {
                    val server = StreamServer(
                        url = line,
                        drmScheme = currentDrmScheme,
                        drmLicense = currentDrmLicense,
                        headers = LinkedHashMap(currentHeaders)
                    )
                    result.add(
                        Channel(
                            id = "${result.size + 1}",
                            name = currentName.ifBlank { "Channel ${result.size + 1}" },
                            logo = currentLogo,
                            logoUrl = currentLogo,
                            category = currentCategory,
                            serverList = listOf(line),
                            servers = listOf(server),
                            drmScheme = currentDrmScheme,
                            drmLicense = currentDrmLicense,
                            headers = LinkedHashMap(currentHeaders)
                        )
                    )
                    currentName = ""
                    currentLogo = ""
                    currentCategory = "All"
                    currentDrmScheme = ""
                    currentDrmLicense = ""
                    currentHeaders.clear()
                }
            }
        }
        return result
    }

    private fun extractM3uAttr(line: String, attrName: String): String {
        val regex = Regex("""$attrName\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun extractDrmScheme(obj: JSONObject): String {
        val direct = obj.optString(
            "drmScheme",
            obj.optString("drm_scheme", obj.optString("drmType", ""))
        ).trim()
        if (direct.isNotEmpty()) return direct
        val drmObj = obj.optJSONObject("drm")
        if (drmObj != null) {
            val nested = drmObj.optString("scheme", drmObj.optString("type", "")).trim()
            if (nested.isNotEmpty()) return nested
            if (drmObj.has("clearkey") || drmObj.has("clearKey")) return "clearkey"
            if (drmObj.has("widevine")) return "widevine"
            if (drmObj.has("playready")) return "playready"
        }
        return ""
    }

    private fun extractDrmLicense(obj: JSONObject): String {
        val direct = obj.optString(
            "drmLicense",
            obj.optString(
                "drm_license",
                obj.optString(
                    "licenseUrl",
                    obj.optString("license", obj.optString("clearKey", obj.optString("clearkey", "")))
                )
            )
        ).trim()
        if (direct.isNotEmpty() && !direct.startsWith("{")) return direct
        if (direct.startsWith("{")) return direct

        val drmObj = obj.optJSONObject("drm")
        if (drmObj != null) {
            val nested = extractDrmLicense(drmObj)
            if (nested.isNotEmpty()) return nested
            val wv = drmObj.optString("widevine", "").trim()
            if (wv.isNotEmpty()) return wv
            val pr = drmObj.optString("playready", "").trim()
            if (pr.isNotEmpty()) return pr
            val ckObj = drmObj.optJSONObject("clearkey") ?: drmObj.optJSONObject("clearKey")
            if (ckObj != null) {
                val ckNested = extractDrmLicense(ckObj)
                if (ckNested.isNotEmpty()) return ckNested
                val pairs = ArrayList<String>()
                val iter = ckObj.keys()
                while (iter.hasNext()) {
                    val kid = iter.next()
                    val k = ckObj.optString(kid, "")
                    if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
                }
                if (pairs.isNotEmpty()) return pairs.joinToString(",")
            }
        }

        // Also support "keys": {"kid": "key"} or "keys": [{"keyId": "...", "key": "..."}]
        val keysObj = obj.optJSONObject("keys")
        if (keysObj != null) {
            val pairs = ArrayList<String>()
            val iter = keysObj.keys()
            while (iter.hasNext()) {
                val kid = iter.next()
                val k = keysObj.optString(kid, "")
                if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
            }
            if (pairs.isNotEmpty()) return pairs.joinToString(",")
        }

        val keysArr = obj.optJSONArray("keys")
        if (keysArr != null) {
            val pairs = ArrayList<String>()
            for (i in 0 until keysArr.length()) {
                val item = keysArr.optJSONObject(i) ?: continue
                val kid = item.optString("keyId", item.optString("kid", ""))
                val k = item.optString("key", item.optString("k", ""))
                if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
            }
            if (pairs.isNotEmpty()) return pairs.joinToString(",")
        }

        return ""
    }

    private fun extractHeaders(obj: JSONObject): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        for (fieldName in listOf("headers", "httpHeaders", "header")) {
            val raw = obj.opt(fieldName)
            when (raw) {
                is JSONObject -> {
                    val keys = raw.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = raw.optString(k, "")
                        if (k.isNotBlank() && v.isNotBlank()) {
                            headers[k] = v
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until raw.length()) {
                        val entry = raw.optString(i, "")
                        if (entry.isNotBlank()) {
                            headers.putAll(parseHeaderString(entry))
                        }
                    }
                }
                is String -> {
                    if (raw.isNotBlank()) {
                        headers.putAll(parseHeaderString(raw))
                    }
                }
            }
        }
        val ua = extractFirstNonBlank(obj, "userAgent", "user-agent", "User-Agent", "user_agent", "ua")
        if (ua.isNotBlank()) headers["User-Agent"] = ua
        val referer = extractFirstNonBlank(obj, "referer", "Referer", "referrer", "Referrer")
        if (referer.isNotBlank()) headers["Referer"] = referer
        val origin = extractFirstNonBlank(obj, "origin", "Origin")
        if (origin.isNotBlank()) headers["Origin"] = origin
        val cookie = extractFirstNonBlank(obj, "cookie", "Cookie", "cookies")
        if (cookie.isNotBlank()) headers["Cookie"] = cookie
        val auth = extractFirstNonBlank(obj, "authorization", "Authorization", "auth")
        if (auth.isNotBlank()) headers["Authorization"] = auth
        return headers
    }

    private fun extractFirstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun setupCustomSignInViews() {
        cardCustomSignIn.post {
            val density = resources.displayMetrics.density
            val maxCardWidth = (380 * density).toInt()
            val available = (resources.displayMetrics.widthPixels - (40 * density).toInt()).coerceAtLeast(260)
            val targetWidth = minOf(maxCardWidth, available)
            val lp = cardCustomSignIn.layoutParams
            if (lp != null && lp.width != targetWidth) {
                lp.width = targetWidth
                cardCustomSignIn.layoutParams = lp
            }
        }

        fun focusAndOpenKeyboard(target: EditText) {
            target.requestFocus()
            target.setSelection(target.text?.length ?: 0)
            target.post {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(target, InputMethodManager.SHOW_FORCED)
            }
        }

        btnKbName.setOnClickListener { focusAndOpenKeyboard(etSignInName) }
        btnKbUserId.setOnClickListener { focusAndOpenKeyboard(etSignInUserId) }
        btnKbPassword.setOnClickListener { focusAndOpenKeyboard(etSignInPassword) }

        btnToggleSignInPassword.setOnClickListener {
            isSignInPasswordVisible = !isSignInPasswordVisible
            val sel = etSignInPassword.selectionEnd.coerceAtLeast(0)
            etSignInPassword.inputType = if (isSignInPasswordVisible) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            etSignInPassword.setSelection(sel.coerceAtMost(etSignInPassword.text?.length ?: 0))
            btnToggleSignInPassword.setImageResource(
                if (isSignInPasswordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility
            )
        }

        etSignInPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard(etSignInPassword)
                submitCustomSignIn()
                true
            } else {
                false
            }
        }

        btnCustomSignIn.setOnClickListener {
            hideKeyboard(etSignInPassword)
            submitCustomSignIn()
        }

        updateServerInfoLabel()
        tvSignInServerInfo.setOnClickListener {
            showServerConfigDialog()
        }
        btnSignInConfigureServer.setOnClickListener {
            showServerConfigDialog()
        }
    }

    private fun updateServerInfoLabel() {
        if (!::tvSignInServerInfo.isInitialized) return
        val hostLabel = backendRepository.getServerUrl()
            .removePrefix("https://")
            .removePrefix("http://")
        tvSignInServerInfo.text = "Server: $hostLabel • Tap to configure"
    }

    private fun showServerConfigDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 16, 44, 8)
        }
        val input = EditText(this).apply {
            setText(backendRepository.getServerUrl())
            hint = "https://your-admin-url.com or http://192.168.1.5:8080"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            setPadding(24, 24, 24, 24)
            isSingleLine = true
        }
        val tvTestStatus = TextView(this).apply {
            textSize = 12f
            setPadding(4, 14, 4, 0)
            visibility = View.GONE
        }
        container.addView(input)
        container.addView(tvTestStatus)

        val dialog = AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("Web Admin Server URL")
            .setMessage(
                "Enter the URL where MiniTV Web Admin (server.js) is running.\n\n" +
                    "• Real Phone (anywhere): https://your-hosted-admin-url\n" +
                    "• Real Phone (same Wi-Fi): http://YOUR-PC-IP:8080\n" +
                    "• Android Emulator only: http://10.0.2.2:8080"
            )
            .setView(container)
            .setPositiveButton("Test & Save", null)
            .setNeutralButton("Save Only") { _, _ ->
                val raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    backendRepository.setServerUrl(raw)
                    updateServerInfoLabel()
                    tvSignInError.visibility = View.GONE
                    btnSignInConfigureServer.visibility = View.GONE
                    Toast.makeText(this, "Saved: ${backendRepository.getServerUrl()}", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            val testSaveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            testSaveBtn.setOnClickListener {
                val raw = input.text.toString().trim()
                if (raw.isEmpty()) {
                    tvTestStatus.text = "Please enter a server URL."
                    tvTestStatus.setTextColor(Color.parseColor("#FCA5A5"))
                    tvTestStatus.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                testSaveBtn.isEnabled = false
                testSaveBtn.text = "Testing..."
                tvTestStatus.text = "Checking connection..."
                tvTestStatus.setTextColor(Color.parseColor("#94A3B8"))
                tvTestStatus.visibility = View.VISIBLE

                lifecycleScope.launch {
                    val res = backendRepository.testServerConnection(raw)
                    if (isFinishing || isDestroyed) return@launch
                    testSaveBtn.isEnabled = true
                    testSaveBtn.text = "Test & Save"
                    res.onSuccess { cleanUrl ->
                        backendRepository.setServerUrl(cleanUrl)
                        updateServerInfoLabel()
                        tvSignInError.visibility = View.GONE
                        btnSignInConfigureServer.visibility = View.GONE
                        Toast.makeText(this@MainActivity, "Connected to $cleanUrl", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }.onFailure { err ->
                        tvTestStatus.text = err.localizedMessage ?: "Connection failed"
                        tvTestStatus.setTextColor(Color.parseColor("#FCA5A5"))
                        tvTestStatus.visibility = View.VISIBLE
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showCustomSignInOverlay(errorMessage: String? = null) {
        if (isFinishing || isDestroyed) return
        stopAndClosePlayer()
        overlayCustomSignIn.visibility = View.VISIBLE
        overlayCustomSignIn.bringToFront()
        if (::splashOverlay.isInitialized && splashOverlay.visibility == View.VISIBLE) {
            splashOverlay.bringToFront()
        }
        btnSignInConfigureServer.visibility = View.GONE
        if (!errorMessage.isNullOrBlank()) {
            tvSignInError.text = errorMessage
            tvSignInError.visibility = View.VISIBLE
        } else {
            tvSignInError.visibility = View.GONE
        }
        updateServerInfoLabel()
        etSignInName.post {
            if (overlayCustomSignIn.visibility == View.VISIBLE) {
                etSignInName.requestFocus()
            }
        }
    }

    private fun hideCustomSignInOverlay() {
        if (!::overlayCustomSignIn.isInitialized) return
        overlayCustomSignIn.visibility = View.GONE
        tvSignInError.visibility = View.GONE
        btnSignInConfigureServer.visibility = View.GONE
        if (isRunningOnTV() && displayedList.isNotEmpty()) {
            restoreChannelFocusOrFirst()
        }
    }

    private fun submitCustomSignIn() {
        val name = etSignInName.text.toString().trim()
        val userId = etSignInUserId.text.toString().trim()
        val password = etSignInPassword.text.toString()

        btnSignInConfigureServer.visibility = View.GONE
        if (name.length < 2) {
            tvSignInError.text = "Please enter your name (at least 2 characters)."
            tvSignInError.visibility = View.VISIBLE
            etSignInName.requestFocus()
            return
        }
        if (userId.isEmpty() || password.isEmpty()) {
            tvSignInError.text = "Please enter both User ID and Password."
            tvSignInError.visibility = View.VISIBLE
            if (userId.isEmpty()) etSignInUserId.requestFocus() else etSignInPassword.requestFocus()
            return
        }

        tvSignInError.visibility = View.GONE
        btnCustomSignIn.isEnabled = false
        btnCustomSignIn.text = "Signing in..."

        lifecycleScope.launch {
            val result = backendRepository.loginWithCredentials(name, userId, password)
            btnCustomSignIn.isEnabled = true
            btnCustomSignIn.text = getString(R.string.signin_button)

            result.onSuccess { sync ->
                currentSession = backendRepository.getSavedSession()
                applySyncPayload(sync)
                hideCustomSignInOverlay()
                startPeriodicSync()
                Toast.makeText(
                    this@MainActivity,
                    "Welcome, ${sync.user.displayName}!",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                tvSignInError.text = err.localizedMessage ?: "Sign in failed. Please check your User ID & Password."
                tvSignInError.visibility = View.VISIBLE
                if (err is BackendConnectionException) {
                    btnSignInConfigureServer.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun setupCustomAuthAndSync() {
        currentSession = backendRepository.getSavedSession()
        if (currentSession == null) {
            showCustomSignInOverlay()
            updateSubscriptionUiState()
        } else {
            hideCustomSignInOverlay()
            performBackendSync()
            startPeriodicSync()
        }
    }

    private fun startPeriodicSync() {
        stopPeriodicSync()
        if (currentSession == null) return
        val runnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed || currentSession == null) return
                performBackendSync()
                syncHandler.postDelayed(this, 10_000L)
            }
        }
        syncRunnable = runnable
        syncHandler.postDelayed(runnable, 10_000L)
    }

    private fun stopPeriodicSync() {
        syncRunnable?.let { syncHandler.removeCallbacks(it) }
        syncRunnable = null
    }

    private fun performBackendSync() {
        if (currentSession == null || isSyncInFlight) return
        isSyncInFlight = true
        lifecycleScope.launch {
            val res = backendRepository.syncSession()
            isSyncInFlight = false
            res.onSuccess { sync ->
                applySyncPayload(sync)
            }.onFailure { err ->
                if (err is BackendAuthException && (err.httpCode == 401 || err.httpCode == 403)) {
                    handleSignedOutState(err.message)
                }
            }
        }
    }

    private fun applySyncPayload(sync: AppSyncPayload) {
        currentUserSubscription = sync.user
        currentSettings = sync.settings
        currentPlaylists = sync.playlists
        activeBlockEntryState = sync.blocked
        schedulePlanExpiryCheck(sync.user)
        updateSubscriptionUiState()
        evaluateAdminPushUpdate()
        checkAndRefreshFeedsIfChanged()
    }

    private fun handleSignedOutState(reasonMessage: String? = null) {
        stopPeriodicSync()
        backendRepository.clearSession()
        currentSession = null
        currentUserSubscription = null
        activeBlockEntryState = null
        currentPlaylists = emptyList()
        currentSettings = AppSettings()
        lastActiveFeedSourceSignature = ""
        lastAppliedFeedSignature = ""
        getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
            .edit()
            .remove("cached_raw_feed")
            .apply()
        applyFetchedChannels(emptyList(), showToast = false)
        schedulePlanExpiryCheck(null)
        updateSubscriptionUiState()
        premiumDialog?.dismiss()
        showCustomSignInOverlay(reasonMessage)
    }

    private fun checkAndRefreshFeedsIfChanged() {
        val previousSources = lastActiveFeedSourceSignature
        val newSources = buildFeedSourceSignature()
        if (newSources != previousSources) {
            lastActiveFeedSourceSignature = newSources
            refreshHomeFeed(isManual = false)
        } else if (lastActiveFeedSourceSignature.isEmpty()) {
            lastActiveFeedSourceSignature = newSources
        }
    }

    private fun schedulePlanExpiryCheck(sub: UserSubscription?) {
        expiryRunnable?.let { expiryHandler.removeCallbacks(it) }
        expiryRunnable = null
        scheduledExpireAtMillis = null
        if (sub == null || !sub.hasActivePremium()) return
        val expiresMs = sub.planExpiresAtMillis ?: return
        val delayMs = (expiresMs - System.currentTimeMillis()).coerceAtLeast(1000L)
        if (delayMs > 86_400_000L * 30L) return
        scheduledExpireAtMillis = expiresMs
        val runnable = Runnable {
            if (!isFinishing && !isDestroyed) {
                updateSubscriptionUiState()
            }
        }
        expiryRunnable = runnable
        expiryHandler.postDelayed(runnable, delayMs)
    }

    private fun activeBlockEntry(): BlockedDevice? {
        val entry = activeBlockEntryState ?: return null
        return if (entry.isCurrentlyBlocked()) entry else null
    }

    private fun isDeviceBanned(): Boolean {
        return activeBlockEntry() != null
    }

    private fun isAccessAllowed(): Boolean {
        if (currentSession == null) return false
        if (isDeviceBanned()) return false
        if (!currentSettings.lockEnabled) return true
        return currentUserSubscription?.hasActivePremium() == true
    }

    private fun updateNoticeBannerVisibility() {
        if (!::tvAdminNotice.isInitialized) return
        val shouldShow = !isFullscreen &&
            currentSession != null &&
            currentSettings.noticeEnabled &&
            currentSettings.noticeText.isNotBlank()
        if (shouldShow) {
            tvAdminNotice.text = currentSettings.noticeText
            tvAdminNotice.isSelected = true
            tvAdminNotice.visibility = View.VISIBLE
        } else {
            tvAdminNotice.visibility = View.GONE
        }
    }

    private fun stopAndClosePlayer() {
        if (!::playerContainer.isInitialized) return
        player?.stop()
        player?.clearMediaItems()
        playerContainer.visibility = View.GONE
        isFullscreen = false

        headerLayout.visibility = View.VISIBLE
        categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
        updateNoticeBannerVisibility()
        swipeRefreshLayout.visibility = View.VISIBLE
        swipeRefreshLayout.isEnabled = true
        rvChannels.visibility = View.VISIBLE

        requestedOrientation = if (isRunningOnTV()) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        if (::adapter.isInitialized) {
            adapter.setSelected(-1)
        }
        currentResizeModeIndex = 0
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        hideGestureIndicatorImmediately()
        resetPlayerBrightness()
        hideSystemUI(false)
        setupSystemWindowInsets()
    }

    private fun updateSubscriptionUiState() {
        if (isFinishing || isDestroyed) return
        val accessAllowed = isAccessAllowed()

        if (::adapter.isInitialized) {
            adapter.setChannelsLocked(!accessAllowed)
        }

        updateNoticeBannerVisibility()

        if (::btnAccount.isInitialized) {
            btnAccount.visibility = if (isSearchOpen) View.GONE else View.VISIBLE
            when {
                currentSession == null -> {
                    btnAccount.text = "Sign In"
                    btnAccount.setTextColor(Color.parseColor("#38BDF8"))
                }
                isDeviceBanned() -> {
                    btnAccount.text = "Blocked"
                    btnAccount.setTextColor(Color.parseColor("#F87171"))
                }
                !currentSettings.lockEnabled -> {
                    val label = currentSession?.displayName?.take(12).orEmpty().ifBlank { "Free" }
                    btnAccount.text = label
                    btnAccount.setTextColor(Color.parseColor("#34D399"))
                }
                currentUserSubscription?.hasActivePremium() == true -> {
                    val days = currentUserSubscription?.remainingDays() ?: 0L
                    btnAccount.text = "PRO ${days}d"
                    btnAccount.setTextColor(Color.parseColor("#34D399"))
                }
                currentUserSubscription?.planStatus == "pending" -> {
                    btnAccount.text = "Pending"
                    btnAccount.setTextColor(Color.parseColor("#FBBF24"))
                }
                else -> {
                    btnAccount.text = "₹${currentSettings.planPriceInr} Plan"
                    btnAccount.setTextColor(Color.parseColor("#38BDF8"))
                }
            }
        }

        if (!accessAllowed && ::playerContainer.isInitialized && playerContainer.visibility == View.VISIBLE) {
            stopAndClosePlayer()
            if (currentSession != null) {
                showPremiumPlanDialog(currentSelectedChannel?.name)
            }
        }

        refreshPremiumDialogUi?.invoke()
    }

    private fun showPremiumPlanDialog(lockedChannelName: String? = null) {
        if (isFinishing || isDestroyed) return
        if (premiumDialog?.isShowing == true) {
            refreshPremiumDialogUi?.invoke()
            return
        }

        val view = layoutInflater.inflate(R.layout.dialog_premium_plan, null)
        val btnClose = view.findViewById<ImageView>(R.id.btnClosePremium)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvPremiumSubtitle)
        val layoutSignedOutPrompt = view.findViewById<LinearLayout>(R.id.layoutSignedOutPrompt)
        val btnOpenSignInScreen = view.findViewById<Button>(R.id.btnOpenSignInScreen)
        val layoutAccountInfo = view.findViewById<LinearLayout>(R.id.layoutAccountInfo)
        val tvAccountUserSummary = view.findViewById<TextView>(R.id.tvAccountUserSummary)
        val tvAccountDeviceModel = view.findViewById<TextView>(R.id.tvAccountDeviceModel)
        val btnSignOut = view.findViewById<TextView>(R.id.btnSignOut)
        val tvDeviceIdValue = view.findViewById<TextView>(R.id.tvDeviceIdValue)
        val btnCopyDeviceId = view.findViewById<TextView>(R.id.btnCopyDeviceId)
        val tvPlanName = view.findViewById<TextView>(R.id.tvPlanName)
        val tvPlanPrice = view.findViewById<TextView>(R.id.tvPlanPrice)
        val tvPlanStatusBadge = view.findViewById<TextView>(R.id.tvPlanStatusBadge)
        val layoutPurchasePlan = view.findViewById<LinearLayout>(R.id.layoutPurchasePlan)
        val tvUpiInstructions = view.findViewById<TextView>(R.id.tvUpiInstructions)
        val btnPayUpi = view.findViewById<Button>(R.id.btnPayUpi)
        val etUtrReference = view.findViewById<EditText>(R.id.etUtrReference)
        val btnSubmitUtr = view.findViewById<Button>(R.id.btnSubmitUtr)

        btnClose.applyTvFocusEffect(1.1f)
        btnOpenSignInScreen.applyTvFocusEffect(1.03f)
        btnSignOut.applyTvFocusEffect(1.06f)
        btnCopyDeviceId.applyTvFocusEffect(1.06f)
        btnPayUpi.applyTvFocusEffect(1.03f)
        btnSubmitUtr.applyTvFocusEffect(1.03f)

        val myDeviceId = backendRepository.resolveDeviceId()
        tvDeviceIdValue.text = myDeviceId

        val renderUi = {
            val session = currentSession
            val account = currentUserSubscription
            val blockEntry = activeBlockEntry()

            if (session == null) {
                layoutSignedOutPrompt.visibility = View.VISIBLE
                layoutAccountInfo.visibility = View.GONE
                tvSubtitle.text = "Please sign in with your Name, User ID, and Password."
            } else {
                layoutSignedOutPrompt.visibility = View.GONE
                layoutAccountInfo.visibility = View.VISIBLE
                val uName = account?.displayName?.ifBlank { session.displayName } ?: session.displayName
                val uId = account?.customUserId?.ifBlank { session.customUserId } ?: session.customUserId
                val phoneName = account?.deviceModel?.ifBlank { backendRepository.resolvePhoneName() }
                    ?: backendRepository.resolvePhoneName()
                val ipAddr = account?.ipAddress?.ifBlank { backendRepository.getLastKnownIp() }
                    ?: backendRepository.getLastKnownIp()
                tvAccountUserSummary.text = "$uName • ID: $uId"
                tvAccountDeviceModel.text = if (ipAddr.isNotBlank()) "$phoneName • IP: $ipAddr" else phoneName

                if (blockEntry != null) {
                    val reason = blockEntry.reason.ifBlank { "Blocked by Admin" }
                    tvSubtitle.text = "Access suspended by Security Shield: $reason"
                } else if (!lockedChannelName.isNullOrBlank() && !isAccessAllowed()) {
                    tvSubtitle.text = "\"$lockedChannelName\" is locked. Pay via UPI and submit your UTR ID for activation."
                } else {
                    tvSubtitle.text = "Synced with MiniTV Web Admin Panel."
                }
            }

            tvPlanName.text = currentSettings.planName
            tvPlanPrice.text = "₹${currentSettings.planPriceInr} / ${currentSettings.planDurationDays} Days"
            btnPayUpi.text = "Pay ₹${currentSettings.planPriceInr} via UPI"

            when {
                session == null -> {
                    tvPlanStatusBadge.text = "Status: Sign In Required"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#38BDF8"))
                    layoutPurchasePlan.visibility = View.GONE
                }
                blockEntry != null -> {
                    val reason = blockEntry.reason.ifBlank { "Blocked by Admin" }
                    tvPlanStatusBadge.text = "Status: ACCOUNT / DEVICE BLOCKED ($reason)"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#F87171"))
                    layoutPurchasePlan.visibility = View.GONE
                }
                !currentSettings.lockEnabled -> {
                    tvPlanStatusBadge.text = "Status: UNLOCKED (Free Access Enabled by Admin)"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#34D399"))
                    layoutPurchasePlan.visibility = View.GONE
                }
                account?.hasActivePremium() == true -> {
                    val days = account.remainingDays()
                    tvPlanStatusBadge.text = "Status: ACTIVE ($days days remaining)"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#34D399"))
                    layoutPurchasePlan.visibility = View.GONE
                }
                account?.planStatus == "pending" -> {
                    tvPlanStatusBadge.text = "Status: PENDING VERIFICATION (UTR: ${account.utrReference})"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#38BDF8"))
                    layoutPurchasePlan.visibility = View.VISIBLE
                    btnSubmitUtr.text = "Update UTR Request"
                }
                account?.planStatus == "expired" || account?.planStatus == "active" -> {
                    tvPlanStatusBadge.text = "Status: PLAN EXPIRED (Renew ₹${currentSettings.planPriceInr}/month)"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#FB923C"))
                    layoutPurchasePlan.visibility = View.VISIBLE
                    btnSubmitUtr.text = "Request Plan Activation"
                }
                else -> {
                    tvPlanStatusBadge.text = "Status: Channels Locked (No Active Plan)"
                    tvPlanStatusBadge.setTextColor(Color.parseColor("#FBBF24"))
                    layoutPurchasePlan.visibility = View.VISIBLE
                    btnSubmitUtr.text = "Request Plan Activation"
                }
            }

            tvUpiInstructions.text = if (currentSettings.upiId.isNotBlank()) {
                "Pay ₹${currentSettings.planPriceInr} to ${currentSettings.upiId} via UPI and submit your Transaction / UTR ID for activation."
            } else {
                "Pay ₹${currentSettings.planPriceInr} via UPI and submit your Transaction / UTR ID for activation."
            }
        }

        refreshPremiumDialogUi = renderUi
        renderUi()

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(true)
            .create()

        dialog.setOnDismissListener {
            refreshPremiumDialogUi = null
            if (premiumDialog === dialog) {
                premiumDialog = null
            }
        }

        btnClose.setOnClickListener { dialog.dismiss() }

        btnOpenSignInScreen.setOnClickListener {
            dialog.dismiss()
            showCustomSignInOverlay()
        }

        btnSignOut.setOnClickListener {
            dialog.dismiss()
            handleSignedOutState()
            Toast.makeText(this@MainActivity, "Signed out", Toast.LENGTH_SHORT).show()
        }

        btnCopyDeviceId.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Device ID", myDeviceId))
            Toast.makeText(this, "Device ID copied", Toast.LENGTH_SHORT).show()
        }

        btnPayUpi.setOnClickListener {
            val upiId = currentSettings.upiId.trim()
            if (upiId.isEmpty()) {
                Toast.makeText(
                    this,
                    "Admin has not set a UPI ID yet. Enter your UTR ID directly after payment.",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            val upiUri = Uri.Builder()
                .scheme("upi")
                .authority("pay")
                .appendQueryParameter("pa", upiId)
                .appendQueryParameter("pn", currentSettings.upiMerchantName.ifBlank { "MiniTV Premium" })
                .appendQueryParameter("tn", currentSettings.planName)
                .appendQueryParameter("am", currentSettings.planPriceInr.toString())
                .appendQueryParameter("cu", "INR")
                .build()
            try {
                startActivity(Intent(Intent.ACTION_VIEW, upiUri))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "No UPI app found on this device. Pay manually and enter UTR.", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to launch UPI app.", Toast.LENGTH_SHORT).show()
            }
        }

        btnSubmitUtr.setOnClickListener {
            val cleanUtr = etUtrReference.text.toString().trim()
            if (cleanUtr.length < 6) {
                Toast.makeText(this, "Please enter a valid 6+ character UTR / Ref ID.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnSubmitUtr.isEnabled = false
            lifecycleScope.launch {
                val result = backendRepository.submitUtrRequest(
                    utrReference = cleanUtr,
                    planName = currentSettings.planName,
                    planPriceInr = currentSettings.planPriceInr
                )
                btnSubmitUtr.isEnabled = true
                result.onSuccess { updatedUser ->
                    currentUserSubscription = updatedUser
                    etUtrReference.text.clear()
                    updateSubscriptionUiState()
                    Toast.makeText(
                        this@MainActivity,
                        "UTR submitted! Admin will activate your plan shortly.",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        this@MainActivity,
                        err.localizedMessage ?: "Failed to submit UTR request.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        premiumDialog = dialog
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val maxDialogWidth = (390 * resources.displayMetrics.density).toInt()
            val screenWidth = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            setLayout(minOf(maxDialogWidth, screenWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.75f)
        }
    }
}