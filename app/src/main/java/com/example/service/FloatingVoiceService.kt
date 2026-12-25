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
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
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
import com.example.audio.FormatUtils
import com.example.data.local.VoiceCategoryEntity
import com.example.data.local.VoiceItemEntity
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
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var selectedCategoryId: Long? = null
    private var observeJob: Job? = null

    private var currentPrefs = AppPreferences()
    private var currentVoices: List<VoiceItemEntity> = emptyList()
    private var currentCategories: List<VoiceCategoryEntity> = emptyList()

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
                    currentPrefs = prefs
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
                        rebuildOverlayContent()
                    }
                }
            }
            launch {
                app.container.audioPlayer.state.collectLatest { pb ->
                    val label = pb.currentVoice?.title ?: "Ready to play"
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(label, pb.isPlaying))
                    if (isExpanded && overlayView != null) {
                        rebuildOverlayContent()
                    }
                }
            }
            subscribeProfileData(currentPrefs.activeProfileId)
        }
    }

    private var dataJob: Job? = null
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
        removeOverlay()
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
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
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun makeDragListener(target: View, onClick: (() -> Unit)? = null): View.OnTouchListener {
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
                        lp.x = (startX + dx).coerceAtLeast(0)
                        lp.y = (startY + dy).coerceAtLeast(0)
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

    private fun rebuildOverlayContent() {
        val root = overlayView as? LinearLayout ?: return
        root.removeAllViews()
        root.alpha = currentPrefs.popupAlpha.coerceIn(0.45f, 1.0f)

        val accentColor = when (currentPrefs.accentTheme) {
            com.example.data.prefs.AccentTheme.ELECTRIC_CYAN -> Color.parseColor("#00E5FF")
            com.example.data.prefs.AccentTheme.NEON_VIOLET -> Color.parseColor("#B388FF")
            com.example.data.prefs.AccentTheme.CYBER_BLUE -> Color.parseColor("#448AFF")
            com.example.data.prefs.AccentTheme.EMERALD_PULSE -> Color.parseColor("#00E676")
        }
        val bgBase = when (currentPrefs.popupTheme) {
            PopupThemeStyle.GLASS_DARK -> Color.parseColor("#E60B0F1A")
            PopupThemeStyle.CYBER_BORDER -> Color.parseColor("#F005070E")
            PopupThemeStyle.MINIMAL_SOFT -> Color.parseColor("#F2141720")
        }

        if (!isExpanded) {
            val bubble = ImageView(this).apply {
                setImageResource(R.drawable.ic_brand_logo)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.BLACK)
                    setStroke(dp(2), accentColor)
                }
                clipToOutline = true
                setPadding(dp(2), dp(2), dp(2), dp(2))
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
                contentDescription = "Open Mojib Voice floating panel"
                setOnTouchListener(makeDragListener(this) {
                    isExpanded = true
                    rebuildOverlayContent()
                })
            }
            root.addView(bubble)
            return
        }

        val panelWidth = dp(currentPrefs.popupSizeDp.toInt().coerceIn(210, 340))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(bgBase)
                setStroke(dp(1), if (currentPrefs.popupTheme == PopupThemeStyle.CYBER_BORDER) accentColor else Color.parseColor("#44FFFFFF"))
            }
            setPadding(dp(12), dp(10), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(panelWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Draggable header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
            setOnTouchListener(makeDragListener(this))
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
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            minWidth = dp(36)
            minHeight = dp(36)
            setOnClickListener {
                isExpanded = false
                rebuildOverlayContent()
            }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CCFFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            minWidth = dp(36)
            minHeight = dp(36)
            setOnClickListener { stopSelf() }
        }
        header.addView(logo)
        header.addView(title)
        header.addView(collapseBtn)
        header.addView(closeBtn)
        panel.addView(header)

        // Category strip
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
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (active) accentColor else Color.parseColor("#26FFFFFF"))
                    }
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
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

        // Scrollable voice list
        val filtered = if (selectedCategoryId == null) currentVoices else currentVoices.filter { it.categoryId == selectedCategoryId }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190))
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val pb = app.container.audioPlayer.state.value

        if (filtered.isEmpty()) {
            list.addView(
                TextView(this).apply {
                    text = "No voices in this category yet.\nImport audio or a ZIP pack in the app."
                    setTextColor(Color.parseColor("#99FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(24), dp(8), dp(24))
                }
            )
        } else {
            filtered.forEach { voice ->
                val isPlayingThis = pb.currentVoice?.id == voice.id && pb.isPlaying
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(if (isPlayingThis) Color.parseColor("#3300E5FF") else Color.parseColor("#18FFFFFF"))
                        if (isPlayingThis) setStroke(dp(1), accentColor)
                    }
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        app.container.audioPlayer.playVoice(voice, filtered, filtered.indexOf(voice))
                        if (currentPrefs.popupAutoHideAfterPlay) {
                            isExpanded = false
                            rebuildOverlayContent()
                        }
                    }
                }

                if (currentPrefs.popupShowThumbnails) {
                    val thumb = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        val bmp = voice.thumbnailPath?.let { path ->
                            val f = File(path)
                            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
                        }
                        if (bmp != null) {
                            setImageBitmap(bmp)
                        } else {
                            setImageResource(android.R.drawable.ic_lock_silent_mode_off)
                            setColorFilter(accentColor)
                            setPadding(dp(6), dp(6), dp(6), dp(6))
                        }
                        background = GradientDrawable().apply {
                            cornerRadius = dp(8).toFloat()
                            setColor(Color.parseColor("#2A2F42"))
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) }
                    }
                    row.addView(thumb)
                }

                val meta = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                meta.addView(
                    TextView(this).apply {
                        text = voice.title
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                )
                meta.addView(
                    TextView(this).apply {
                        text = "${voice.format} • ${FormatUtils.formatDuration(voice.durationMs)}"
                        setTextColor(Color.parseColor("#99FFFFFF"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    }
                )
                row.addView(meta)
                row.addView(
                    TextView(this).apply {
                        text = if (isPlayingThis) "❚❚" else "▶"
                        setTextColor(accentColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setPadding(dp(6), 0, dp(2), 0)
                    }
                )
                list.addView(row)
            }
        }
        scroll.addView(list)
        panel.addView(scroll)

        // Playback controls & volume
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val playPauseBtn = TextView(this).apply {
            text = if (pb.isPlaying) "Pause" else "Play"
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(accentColor)
            }
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { app.container.audioPlayer.togglePlayPause() }
        }
        val stopBtn = TextView(this).apply {
            text = "Stop"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#33FFFFFF"))
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener { app.container.audioPlayer.stop() }
        }
        val volumeBar = SeekBar(this).apply {
            max = 100
            progress = (pb.globalVolume * 100).toInt()
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) app.container.audioPlayer.setGlobalVolume(progress / 100f)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val v = (seekBar?.progress ?: 100) / 100f
                    serviceScope.launch { app.container.preferences.setGlobalVolume(v) }
                }
            })
        }
        controls.addView(playPauseBtn)
        controls.addView(stopBtn)
        controls.addView(volumeBar)
        panel.addView(controls)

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            context.startService(Intent(context, FloatingVoiceService::class.java).setAction(ACTION_STOP))
        }
    }
}
