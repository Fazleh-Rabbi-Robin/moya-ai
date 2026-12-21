package com.robin.moya.services.bubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.robin.moya.MainActivity
import com.robin.moya.R
import com.robin.moya.core.MoyaRuntime
import com.robin.moya.data.preferences.BubblePrefs
import com.robin.moya.features.bubble.bubbleCaption
import com.robin.moya.features.bubble.bubbleMode
import com.robin.moya.features.voice.VoiceUiState
import com.robin.moya.features.voice.VoiceViewModel
import com.robin.moya.domain.models.VoiceState
import com.robin.moya.services.wake.WakeMatcher
import com.robin.moya.services.wake.WakeWordListener
import android.media.AudioManager
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlin.math.abs

/** Floating mic bubble over other apps. Tap = talk to Moya, drag = move, long-press = open Moya. */
class BubbleService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var vm: VoiceViewModel
    private lateinit var orb: OrbView
    private lateinit var orbParams: WindowManager.LayoutParams
    private lateinit var panel: LinearLayout
    private lateinit var panelParams: WindowManager.LayoutParams
    private lateinit var caption: TextView
    private lateinit var runBtn: TextView
    private lateinit var closeBtn: TextView
    private var orbAdded = false
    private var panelAdded = false
    private var last = VoiceUiState()
    private val hidePanel = Runnable { removePanel() }
    private var wake: WakeWordListener? = null
    private val wakeStart = Runnable {
        val idle = last.voice == VoiceState.Idle || last.voice == VoiceState.Error
        if (BubblePrefs(this).wakeEnabled && idle) wake?.start()
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        startAsForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        vm = MoyaRuntime.voice(this)
        buildViews()
        wake = WakeWordListener(
            context = this,
            words = { WakeMatcher.parseWords(BubblePrefs(this).wakeWords) },
            onWake = { onWakeHeard() },
            onStatus = { wakeStatus = it },
        )
        vm.ui.onEach {
            last = it
            render(it)
        }.launchIn(scope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            BubblePrefs(this).enabled = false
            stopSelf()
        } else if (intent?.action == ACTION_REFRESH && ::vm.isInitialized) {
            wake?.stop()
            render(last)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(hidePanel)
        handler.removeCallbacks(wakeStart)
        wake?.release()
        wakeStatus = ""
        scope.cancel()
        if (::wm.isInitialized) {
            if (panelAdded) runCatching { wm.removeView(panel) }
            if (orbAdded) runCatching { wm.removeView(orb) }
        }
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Moya bubble", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_moya)
            .setContentTitle("Moya চালু আছে")
            .setContentText(if (BubblePrefs(this).wakeEnabled) "\"Raya\" বললে বা mic চাপলে Moya শুনবে" else "ভাসমান mic চাপলেই Moya শুনবে")
            .setContentIntent(open)
            .addAction(0, "Bubble বন্ধ করো", stop)
            .setOngoing(true)
            .build()
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (e: Exception) {
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun baseParams(): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun buildViews() {
        val size = dp(60f).toInt()
        orb = OrbView(this).apply { layoutParams = LinearLayout.LayoutParams(size, size) }
        orbParams = baseParams().apply {
            width = size
            height = size
            x = resources.displayMetrics.widthPixels - size - dp(8f).toInt()
            y = (resources.displayMetrics.heightPixels * 0.35f).toInt()
        }
        setupTouch()
        wm.addView(orb, orbParams)
        orbAdded = true

        caption = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            maxWidth = dp(240f).toInt()
        }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        runBtn = pill("খোলো", "#7C5CFF").apply { setOnClickListener { vm.runAction(0) } }
        closeBtn = pill("✕", "#33FFFFFF").apply {
            setOnClickListener {
                vm.dismissAllActions()
                removePanel()
            }
        }
        bar.addView(runBtn)
        bar.addView(closeBtn)
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f).toInt(), dp(10f).toInt(), dp(12f).toInt(), dp(10f).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F01C1C26"))
                cornerRadius = dp(16f)
            }
            addView(caption)
            addView(bar)
        }
        panelParams = baseParams()
    }

    private fun pill(label: String, color: String) = TextView(this).apply {
        text = label
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(dp(14f).toInt(), dp(6f).toInt(), dp(14f).toInt(), dp(6f).toInt())
        background = GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(20f)
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(8f).toInt(); marginStart = dp(8f).toInt() }
    }

    private fun setupTouch() {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var downAt = 0L
        orb.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = orbParams.x; startY = orbParams.y
                    moved = false
                    downAt = e.eventTime
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (moved || abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                        orbParams.x = (startX + dx).toInt()
                        orbParams.y = (startY + dy).toInt()
                        wm.updateViewLayout(orb, orbParams)
                        if (panelAdded) placePanel()
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    if (e.eventTime - downAt > 600) openMoya() else vm.onMicTapped()
                }
            }
            true
        }
    }

    private fun openMoya() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun onWakeHeard() {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 70).startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        } catch (e: Exception) {
            // no beep is fine
        }
        handler.postDelayed({ if (last.voice == VoiceState.Idle || last.voice == VoiceState.Error) vm.onMicTapped() }, 250)
    }

    private fun syncWake(ui: VoiceUiState) {
        handler.removeCallbacks(wakeStart)
        if (!BubblePrefs(this).wakeEnabled) {
            wake?.stop()
            wakeStatus = "বন্ধ"
            return
        }
        val idle = ui.voice == VoiceState.Idle || ui.voice == VoiceState.Error
        if (idle) {
            handler.postDelayed(wakeStart, 700)
        } else {
            wake?.stop()
            wakeStatus = "বিরতি (Moya কাজ করছে)"
        }
    }

    private fun render(ui: VoiceUiState) {
        syncWake(ui)
        orb.mode = bubbleMode(ui.voice)
        val text = bubbleCaption(ui)
        handler.removeCallbacks(hidePanel)
        if (text == null) {
            removePanel()
            return
        }
        caption.text = text
        val pending = ui.pendingActions.firstOrNull()
        val busy = bubbleMode(ui.voice) == 1 || bubbleMode(ui.voice) == 3
        val showButtons = pending != null && !busy
        runBtn.visibility = if (showButtons) View.VISIBLE else View.GONE
        closeBtn.visibility = if (showButtons) View.VISIBLE else View.GONE
        if (pending != null) runBtn.text = pending.runLabel
        (runBtn.parent as View).visibility = if (showButtons) View.VISIBLE else View.GONE
        if (!panelAdded) {
            wm.addView(panel, panelParams)
            panelAdded = true
        }
        placePanel()
        if (!showButtons && bubbleMode(ui.voice) == 0) handler.postDelayed(hidePanel, 8000)
    }

    private fun placePanel() {
        val maxW = dp(264f).toInt()
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val pw = panel.measuredWidth
        val screenW = resources.displayMetrics.widthPixels
        val margin = dp(8f).toInt()
        val center = orbParams.x + orbParams.width / 2
        panelParams.x = (center - pw / 2).coerceIn(margin, (screenW - pw - margin).coerceAtLeast(margin))
        panelParams.y = orbParams.y + orbParams.height + dp(4f).toInt()
        wm.updateViewLayout(panel, panelParams)
    }

    private fun removePanel() {
        if (panelAdded) {
            runCatching { wm.removeView(panel) }
            panelAdded = false
        }
    }

    companion object {
        private const val CHANNEL = "moya_bubble"
        private const val NOTIF_ID = 41
        private const val ACTION_STOP = "com.robin.moya.BUBBLE_STOP"
        private const val ACTION_REFRESH = "com.robin.moya.BUBBLE_REFRESH"

        @Volatile
        var wakeStatus: String = ""

        /** Re-read wake word settings in a running bubble. */
        fun refresh(context: Context) {
            if (running) {
                context.startService(Intent(context, BubbleService::class.java).setAction(ACTION_REFRESH))
            }
        }

        @Volatile
        var running = false
            private set

        fun start(context: Context) {
            BubblePrefs(context).enabled = true
            try {
                ContextCompat.startForegroundService(context, Intent(context, BubbleService::class.java))
            } catch (e: Exception) {
                // Not allowed right now; the person can try again from Settings.
            }
        }

        fun stop(context: Context) {
            BubblePrefs(context).enabled = false
            context.stopService(Intent(context, BubbleService::class.java))
        }
    }
}
