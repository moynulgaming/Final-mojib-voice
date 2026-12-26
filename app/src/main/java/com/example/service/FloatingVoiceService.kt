package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.MojibVoiceApp
import com.example.R
import com.example.audio.AudioOutputMode
import com.example.audio.TransmissionState
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
import com.example.data.prefs.AccentTheme
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.PopupThemeStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

class FloatingVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var selectedCategoryId: Long? = null
    private var observeJob: Job? = null
    private var dataJob: Job? = null

    private var currentPrefs = AppPreferences()
    private var currentVoices: List<VoiceItemEntity> = emptyList()
    private var currentCategories: List<VoiceCategoryEntity> = emptyList()

    // In-place view references so playback ticks NEVER tear down ScrollView or SeekBar!
    private var gridScrollView: ScrollView? = null
    private var lastScrollY: Int = 0
    private var tileViewsById = mutableMapOf<Long, View>()
    private var tileBadgeById = mutableMapOf<Long, TextView>()
    private var playPauseBtnRef: TextView? = null
    private var muteBtnRef: TextView? = null
    private var volumeSeekRef: SeekBar? = null
    private var volumeLabelRef: TextView? = null
    private var modeStatusRef: TextView? = null
    private var isDraggingVolume = false

    private var lastNotifKey: String = ""
    private var lastHighlightedVoiceId: Long? = null
    private var lastHighlightedPlaying: Boolean = false
    private var lastStructuralKey: String = ""

    // Bounded LRU thumbnail cache (resized dynamically for Low RAM Mode)
    private var thumbnailCache: LruCache<String, Bitmap> = createThumbCache(lowRam = false)

    private fun createThumbCache(lowRam: Boolean): LruCache<String, Bitmap> {
        val maxKb = if (lowRam) 1536 else 4096
        return object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val app: MojibVoiceApp
        get() = application as MojibVoiceApp

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundCompat(buildNotification("Ready to play", isPlaying = false))

        observeJob = serviceScope.launch {
            launch {
                app.container.preferences.preferences.collectLatest { prefs ->
                    val prevProfile = currentPrefs.activeProfileId
                    val prevCollapsed = currentPrefs.popupCollapsedByDefault
                    val prevLowRam = currentPrefs.lowRamMode
                    val prevStyleKey = structuralPrefsKey(prefs)
                    currentPrefs = prefs

                    if (prevLowRam != prefs.lowRamMode) {
                        thumbnailCache.evictAll()
                        thumbnailCache = createThumbCache(prefs.lowRamMode)
                    }

                    if (overlayView == null && Settings.canDrawOverlays(this@FloatingVoiceService)) {
                        isExpanded = !prefs.popupCollapsedByDefault
                        showOverlay()
                    } else if (overlayView != null) {
                        if (prevCollapsed != prefs.popupCollapsedByDefault) {
                            isExpanded = !prefs.popupCollapsedByDefault
                        }
                        if (prevProfile != prefs.activeProfileId) {
                            selectedCategoryId = null
                            subscribeProfileData(prefs.activeProfileId)
                        }
                        // Only rebuild if layout/theme/profile/alpha actually changed
                        if (prevStyleKey != lastStructuralKey) {
                            overlayView?.alpha = prefs.popupAlpha.coerceIn(0.45f, 1.0f)
                            rebuildOverlayContent()
                        } else {
                            // Keep volume bar synced only when user isn't dragging it
                            if (!isDraggingVolume) {
                                updateControlsInPlace()
                            }
                        }
                    }
                }
            }
            launch {
                // CRITICAL: Update notification & tile highlight IN-PLACE instead of
                // rebuilding the ScrollView/SeekBar every 250ms playback progress tick!
                app.container.audioPlayer.state.collectLatest { pb ->
                    val title = pb.currentVoice?.title ?: "Ready to play"
                    val notifKey = "$title|${pb.isPlaying}"
                    if (notifKey != lastNotifKey) {
                        lastNotifKey = notifKey
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(NOTIFICATION_ID, buildNotification(title, pb.isPlaying))
                    }
                    if (isExpanded && overlayView != null) {
                        updateControlsInPlace()
                        val newVoiceId = pb.currentVoice?.id
                        if (newVoiceId != lastHighlightedVoiceId || pb.isPlaying != lastHighlightedPlaying) {
                            updateTileHighlightsInPlace(newVoiceId, pb.isPlaying)
                        }
                    }
                }
            }
            subscribeProfileData(currentPrefs.activeProfileId)
        }
    }

    private fun structuralPrefsKey(prefs: AppPreferences): String =
        "${prefs.activeProfileId}|${prefs.accentTheme}|${prefs.popupTheme}|${prefs.popupSizeDp.toInt()}|${prefs.popupShowThumbnails}|${prefs.popupCollapsedByDefault}|$isExpanded|$selectedCategoryId"

    private fun subscribeProfileData(profileId: Long) {
        dataJob?.cancel()
        dataJob = serviceScope.launch {
            combine(
                app.container.repository.observeVoices(profileId),
                app.container.repository.observeCategories(profileId)
            ) { voices, categories -> voices to categories }
                .collectLatest { (voices, categories) ->
                    currentVoices = voices
                    currentCategories = categories
                    if (isExpanded && overlayView != null) {
                        rebuildOverlayContent()
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                app.container.audioPlayer.stop()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY_PAUSE -> app.container.audioPlayer.togglePlayPause()
            ACTION_STOP_AUDIO -> app.container.audioPlayer.stop()
            ACTION_TOGGLE_POPUP -> {
                if (Settings.canDrawOverlays(this)) {
                    if (overlayView == null) {
                        isExpanded = true
                        showOverlay()
                    } else {
                        isExpanded = !isExpanded
                        rebuildOverlayContent()
                    }
                }
            }
            ACTION_SHOW_OVERLAY -> {
                if (Settings.canDrawOverlays(this)) {
                    if (overlayView == null) {
                        isExpanded = !currentPrefs.popupCollapsedByDefault
                        showOverlay()
                    } else {
                        rebuildOverlayContent()
                    }
                }
            }
            ACTION_HIDE_OVERLAY -> removeOverlay()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        app.container.audioPlayer.stop()
        removeOverlay()
        thumbnailCache.evictAll()
        observeJob?.cancel()
        dataJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_playback_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, isPlaying: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playPauseIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopAudioIntent = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_STOP_AUDIO),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val togglePopupIntent = PendingIntent.getService(
            this, 3,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_TOGGLE_POPUP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val closeIntent = PendingIntent.getService(
            this, 4,
            Intent(this, FloatingVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Mojib Voice")
            .setContentText(if (isPlaying) "Playing: $title" else title)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPauseIntent
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopAudioIntent)
            .addAction(android.R.drawable.ic_menu_view, "Popup", togglePopupIntent)
            .addAction(android.R.drawable.ic_delete, "Exit", closeIntent)
            .build()
    }

    private fun showOverlay() {
        if (!Settings.canDrawOverlays(this) || overlayView != null) return

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentPrefs.popupPosX
            y = currentPrefs.popupPosY
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        layoutParams = lp
        overlayView = container
        rebuildOverlayContent()
        runCatching { windowManager?.addView(container, lp) }
    }

    private fun removeOverlay() {
        overlayView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        overlayView = null
        layoutParams = null
        gridScrollView = null
        tileViewsById.clear()
        tileBadgeById.clear()
        playPauseBtnRef = null
        muteBtnRef = null
        volumeSeekRef = null
        volumeLabelRef = null
        modeStatusRef = null
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun accentColor(): Int = when (currentPrefs.accentTheme) {
        AccentTheme.ELECTRIC_CYAN -> Color.parseColor("#00E5FF")
        AccentTheme.NEON_VIOLET -> Color.parseColor("#B388FF")
        AccentTheme.CYBER_BLUE -> Color.parseColor("#448AFF")
        AccentTheme.EMERALD_PULSE -> Color.parseColor("#00E676")
    }

    private fun decodeThumbSmall(path: String): Bitmap? {
        thumbnailCache.get(path)?.let { return it }
        val f = File(path)
        if (!f.exists()) return null
        val maxDim = if (currentPrefs.lowRamMode) 96 else 144
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = if (currentPrefs.lowRamMode) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.also { thumbnailCache.put(path, it) }
        }.getOrNull()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeDragListener(onClick: (() -> Unit)? = null): View.OnTouchListener {
        return object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                val lp = layoutParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x
                        startY = lp.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 8 || abs(dy) > 8) moved = true
                        val maxX = (resources.displayMetrics.widthPixels - dp(56)).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - dp(56)).coerceAtLeast(0)
                        lp.x = (startX + dx).coerceIn(0, maxX)
                        lp.y = (startY + dy).coerceIn(0, maxY)
                        runCatching { windowManager?.updateViewLayout(overlayView ?: return true, lp) }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            onClick?.invoke()
                        } else {
                            val savedX = lp.x
                            val savedY = lp.y
                            serviceScope.launch {
                                app.container.preferences.setPopupPosition(savedX, savedY)
                            }
                        }
                        return true
                    }
                }
                return false
            }
        }
    }

    private fun updateControlsInPlace() {
        val pb = app.container.audioPlayer.state.value
        val accent = accentColor()
        playPauseBtnRef?.text = if (pb.isPlaying) "Pause" else "Play"
        muteBtnRef?.apply {
            text = if (pb.isMuted) "Muted" else "Mute"
            setTextColor(if (pb.isMuted) Color.BLACK else Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (pb.isMuted) accent else Color.parseColor("#2BFFFFFF"))
            }
        }
        val pct = if (pb.isMuted) 0 else (pb.globalVolume * 100).toInt()
        volumeLabelRef?.text = "$pct%"
        if (!isDraggingVolume) {
            volumeSeekRef?.progress = (pb.globalVolume * 100).toInt()
        }
        modeStatusRef?.apply {
            val (label, color) = when {
                pb.transmissionState == TransmissionState.UNAVAILABLE ->
                    "Game Chat: Routing Unsupported (Speaker Blocked)" to Color.parseColor("#FFB74D")
                pb.transmissionState == TransmissionState.PAUSED_FOR_CALL ->
                    "Paused • Active Phone Call" to Color.parseColor("#FF8A80")
                pb.outputMode == AudioOutputMode.GAME_VOICE_CHAT ->
                    "Mode: Game Voice Chat • ${pb.transmissionState.label}" to accent
                pb.isPlaying -> "Local Preview • Playing" to Color.parseColor("#00E676")
                else -> "Local Preview • Tap tile to play" to Color.parseColor("#B0BEC5")
            }
            text = label
            setTextColor(color)
        }
    }

    private fun updateTileHighlightsInPlace(activeVoiceId: Long?, isPlaying: Boolean) {
        val accent = accentColor()
        val prevId = lastHighlightedVoiceId
        lastHighlightedVoiceId = activeVoiceId
        lastHighlightedPlaying = isPlaying

        fun styleTile(id: Long) {
            val active = id == activeVoiceId && isPlaying
            tileViewsById[id]?.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(if (active) Color.parseColor("#3300E5FF") else Color.parseColor("#18FFFFFF"))
                setStroke(dp(if (active) 2 else 1), if (active) accent else Color.parseColor("#22FFFFFF"))
            }
            tileBadgeById[id]?.apply {
                text = if (active) "■" else "▶"
                setTextColor(if (active) Color.BLACK else Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (active) accent else Color.parseColor("#99000000"))
                }
            }
        }

        prevId?.let { styleTile(it) }
        activeVoiceId?.let { styleTile(it) }
    }

    private fun rebuildOverlayContent() {
        val root = overlayView ?: return
        gridScrollView?.let { lastScrollY = it.scrollY }
        lastStructuralKey = structuralPrefsKey(currentPrefs)

        root.removeAllViews()
        tileViewsById.clear()
        tileBadgeById.clear()
        root.alpha = currentPrefs.popupAlpha.coerceIn(0.45f, 1.0f)

        val accent = accentColor()
        val bgBase = when (currentPrefs.popupTheme) {
            PopupThemeStyle.GLASS_DARK -> Color.parseColor("#EB0B0F1A")
            PopupThemeStyle.CYBER_BORDER -> Color.parseColor("#F505070E")
            PopupThemeStyle.MINIMAL_SOFT -> Color.parseColor("#F5141720")
        }

        if (!isExpanded) {
            playPauseBtnRef = null
            muteBtnRef = null
            volumeSeekRef = null
            volumeLabelRef = null
            modeStatusRef = null
            gridScrollView = null

            val bubble = ImageView(this).apply {
                setImageResource(R.drawable.ic_brand_logo)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.BLACK)
                    setStroke(dp(2), accent)
                }
                clipToOutline = true
                setPadding(dp(2), dp(2), dp(2), dp(2))
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
                contentDescription = "Open Mojib Voice floating panel"
                setOnTouchListener(makeDragListener {
                    isExpanded = true
                    rebuildOverlayContent()
                })
            }
            root.addView(bubble)
            return
        }

        val panelWidthDp = currentPrefs.popupSizeDp.toInt().coerceIn(240, 360)
        val panelWidth = dp(panelWidthDp)
        val columns = if (panelWidthDp >= 300) 4 else 3
        val innerWidth = panelWidth - dp(24)
        val tileGap = dp(6)
        val tileWidth = ((innerWidth - tileGap * (columns - 1)) / columns).coerceAtLeast(dp(58))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(bgBase)
                setStroke(
                    dp(1),
                    if (currentPrefs.popupTheme == PopupThemeStyle.CYBER_BORDER) accent
                    else Color.parseColor("#44FFFFFF")
                )
            }
            setPadding(dp(12), dp(10), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(panelWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Draggable header ONLY (so ScrollView and SeekBar never fight with drag gestures)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
            setOnTouchListener(makeDragListener())
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_brand_logo)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(8) }
        }
        val title = TextView(this).apply {
            text = "Mojib Voice"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val collapseBtn = TextView(this).apply {
            text = "–"
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            minWidth = dp(40)
            minHeight = dp(36)
            setOnClickListener {
                isExpanded = false
                rebuildOverlayContent()
            }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#DDFFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            minWidth = dp(40)
            minHeight = dp(36)
            setOnClickListener {
                app.container.audioPlayer.stop()
                stopSelf()
            }
        }
        header.addView(logo)
        header.addView(title)
        header.addView(collapseBtn)
        header.addView(closeBtn)
        panel.addView(header)

        // Compact honest audio mode / transmission status strip
        val statusStrip = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#18FFFFFF"))
            }
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(7) }
        }
        modeStatusRef = statusStrip
        panel.addView(statusStrip)
        updateControlsInPlace()

        // Category filter chips
        if (currentCategories.isNotEmpty()) {
            val catScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(0, 0, 0, dp(8))
            }
            val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun addChip(label: String, catId: Long?) {
                val active = selectedCategoryId == catId
                val chip = TextView(this).apply {
                    text = label
                    setTextColor(if (active) Color.BLACK else Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(if (active) accent else Color.parseColor("#24FFFFFF"))
                    }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        lastScrollY = 0
                        selectedCategoryId = catId
                        rebuildOverlayContent()
                    }
                }
                catRow.addView(chip)
            }
            addChip("All", null)
            currentCategories.forEach { addChip(it.name, it.id) }
            catScroll.addView(catRow)
            panel.addView(catScroll)
        }

        // Scrollable COMPACT ROUNDED-SQUARE GRID (3–4 voices per row!)
        val filtered = if (selectedCategoryId == null) {
            currentVoices
        } else {
            currentVoices.filter { it.categoryId == selectedCategoryId }
        }
        val pb = app.container.audioPlayer.state.value
        lastHighlightedVoiceId = pb.currentVoice?.id
        lastHighlightedPlaying = pb.isPlaying

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
            isSmoothScrollingEnabled = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(216)
            )
        }
        gridScrollView = scroll

        val gridContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(4))
        }

        if (filtered.isEmpty()) {
            gridContainer.addView(
                TextView(this).apply {
                    text = "No voices in this category yet.\nImport audio or a ZIP pack in the app."
                    setTextColor(Color.parseColor("#99FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(28), dp(8), dp(28))
                }
            )
        } else {
            val rows = filtered.chunked(columns)
            rows.forEach { rowItems ->
                val rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = tileGap }
                }
                rowItems.forEachIndexed { colIdx, voice ->
                    val isPlayingThis = pb.currentVoice?.id == voice.id && pb.isPlaying
                    val tile = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = GradientDrawable().apply {
                            cornerRadius = dp(14).toFloat()
                            setColor(if (isPlayingThis) Color.parseColor("#3300E5FF") else Color.parseColor("#18FFFFFF"))
                            setStroke(dp(if (isPlayingThis) 2 else 1), if (isPlayingThis) accent else Color.parseColor("#22FFFFFF"))
                        }
                        setPadding(dp(5), dp(5), dp(5), dp(6))
                        layoutParams = LinearLayout.LayoutParams(
                            tileWidth,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            if (colIdx < columns - 1) marginEnd = tileGap
                        }
                        setOnClickListener {
                            // One-tap toggle: playing tile stops immediately; idle tile plays
                            app.container.audioPlayer.toggleOrPlayVoice(voice, filtered)
                            if (currentPrefs.popupAutoHideAfterPlay &&
                                app.container.audioPlayer.state.value.currentVoice?.id == voice.id
                            ) {
                                isExpanded = false
                                rebuildOverlayContent()
                            }
                        }
                    }

                    val thumbSize = (tileWidth - dp(10)).coerceAtLeast(dp(44))
                    val thumbFrame = android.widget.FrameLayout(this).apply {
                        layoutParams = LinearLayout.LayoutParams(thumbSize, thumbSize)
                    }
                    val thumb = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        val bmp = if (currentPrefs.popupShowThumbnails) {
                            voice.thumbnailPath?.let { decodeThumbSmall(it) }
                        } else null
                        if (bmp != null) {
                            setImageBitmap(bmp)
                        } else {
                            setImageResource(android.R.drawable.ic_lock_silent_mode_off)
                            setColorFilter(accent)
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                        }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor("#252B3E"))
                        }
                        clipToOutline = true
                        layoutParams = android.widget.FrameLayout.LayoutParams(
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    }
                    val badge = TextView(this).apply {
                        text = if (isPlayingThis) "■" else "▶"
                        setTextColor(if (isPlayingThis) Color.BLACK else Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(if (isPlayingThis) accent else Color.parseColor("#99000000"))
                        }
                        layoutParams = android.widget.FrameLayout.LayoutParams(dp(18), dp(18)).apply {
                            gravity = Gravity.BOTTOM or Gravity.END
                            bottomMargin = dp(3)
                            marginEnd = dp(3)
                        }
                    }
                    thumbFrame.addView(thumb)
                    thumbFrame.addView(badge)
                    tile.addView(thumbFrame)

                    val label = TextView(this).apply {
                        text = voice.title
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        gravity = Gravity.CENTER
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(4), 0, 0)
                    }
                    tile.addView(label)

                    tileViewsById[voice.id] = tile
                    tileBadgeById[voice.id] = badge
                    rowLayout.addView(tile)
                }
                gridContainer.addView(rowLayout)
            }
        }

        scroll.addView(gridContainer)
        scroll.post { scroll.scrollTo(0, lastScrollY) }
        panel.addView(scroll)

        // Playback transport row
        val transportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(6))
        }
        val playPauseBtn = TextView(this).apply {
            text = if (pb.isPlaying) "Pause" else "Play"
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(accent)
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { app.container.audioPlayer.togglePlayPause() }
        }
        val stopBtn = TextView(this).apply {
            text = "Stop"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#CCFF5252"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { app.container.audioPlayer.stop() }
        }
        val muteBtn = TextView(this).apply {
            text = if (pb.isMuted) "Muted" else "Mute"
            setTextColor(if (pb.isMuted) Color.BLACK else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (pb.isMuted) accent else Color.parseColor("#2BFFFFFF"))
            }
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f)
            setOnClickListener { app.container.audioPlayer.toggleMute() }
        }
        playPauseBtnRef = playPauseBtn
        muteBtnRef = muteBtn
        transportRow.addView(playPauseBtn)
        transportRow.addView(stopBtn)
        transportRow.addView(muteBtn)
        panel.addView(transportRow)

        // Volume slider row with - / + step buttons & live %
        val volRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val volDown = TextView(this).apply {
            text = "−"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#26FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(30))
            setOnClickListener {
                val next = (app.container.audioPlayer.state.value.globalVolume - 0.1f).coerceIn(0f, 1f)
                app.container.audioPlayer.setGlobalVolume(next)
                updateControlsInPlace()
                serviceScope.launch { app.container.preferences.setGlobalVolume(next) }
            }
        }
        val volumeBar = SeekBar(this).apply {
            max = 100
            progress = (pb.globalVolume * 100).toInt()
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val v = progress / 100f
                        app.container.audioPlayer.setGlobalVolume(v)
                        volumeLabelRef?.text = "$progress%"
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    isDraggingVolume = true
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    isDraggingVolume = false
                    val v = (seekBar?.progress ?: 100) / 100f
                    serviceScope.launch { app.container.preferences.setGlobalVolume(v) }
                }
            })
        }
        val volUp = TextView(this).apply {
            text = "+"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#26FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(30)).apply { marginEnd = dp(6) }
            setOnClickListener {
                val next = (app.container.audioPlayer.state.value.globalVolume + 0.1f).coerceIn(0f, 1f)
                app.container.audioPlayer.setGlobalVolume(next)
                updateControlsInPlace()
                serviceScope.launch { app.container.preferences.setGlobalVolume(next) }
            }
        }
        val volLabel = TextView(this).apply {
            text = "${if (pb.isMuted) 0 else (pb.globalVolume * 100).toInt()}%"
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            minWidth = dp(34)
            gravity = Gravity.END
        }
        volumeSeekRef = volumeBar
        volumeLabelRef = volLabel

        volRow.addView(volDown)
        volRow.addView(volumeBar)
        volRow.addView(volUp)
        volRow.addView(volLabel)
        panel.addView(volRow)

        root.addView(panel)
    }

    companion object {
        const val CHANNEL_ID = "mojib_voice_playback"
        const val NOTIFICATION_ID = 4201
        const val ACTION_SHOW_OVERLAY = "com.example.action.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.example.action.HIDE_OVERLAY"
        const val ACTION_TOGGLE_POPUP = "com.example.action.TOGGLE_POPUP"
        const val ACTION_PLAY_PAUSE = "com.example.action.PLAY_PAUSE"
        const val ACTION_STOP_AUDIO = "com.example.action.STOP_AUDIO"
        const val ACTION_STOP = "com.example.action.STOP_SERVICE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startOverlay(context: Context) {
            val intent = Intent(context, FloatingVoiceService::class.java).setAction(ACTION_SHOW_OVERLAY)
            if (_isRunning.value) {
                // Service already active — send standard command without spawning duplicate foreground startup
                runCatching { context.startService(intent) }
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            if (!_isRunning.value) return
            runCatching {
                context.startService(Intent(context, FloatingVoiceService::class.java).setAction(ACTION_STOP))
            }
        }
    }
}
