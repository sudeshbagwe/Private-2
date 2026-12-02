package com.internal.appprivacy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * Finds out which app is in front (from Android's app-usage events), and draws a
 * blur layer over it if it is on the protected list. Touches pass through the
 * layer. Hold the eye button on the right edge to peek.
 *
 * Needs only two special accesses: "Usage access" and "Display over other apps".
 */
class WatchService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var usm: UsageStatsManager
    private lateinit var wm: WindowManager

    private var running = false
    private var lastQuery = 0L
    private var current: String? = null

    private var veil: View? = null
    private var veilParams: WindowManager.LayoutParams? = null
    private var peek: View? = null
    private var peeking = false

    private val tick = object : Runnable {
        override fun run() {
            poll()
            if (running) handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        if (!running) {
            running = true
            lastQuery = System.currentTimeMillis() - 24L * 60 * 60 * 1000
            handler.post(tick)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        removeOverlay()
        super.onDestroy()
    }

    // ------------------------------------------------------------- foreground

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("watch", "App Privacy", NotificationManager.IMPORTANCE_MIN)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "watch")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("App Privacy is on")
            .setContentText("Blurring ${Prefs.protectedApps(this).size} app(s)")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    // --------------------------------------------------------------- watching

    @Suppress("DEPRECATION")
    private fun poll() {
        if (!Guard.shouldRun(this)) {
            running = false
            stopSelf()
            return
        }
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(lastQuery, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            // MOVE_TO_FOREGROUND = an app screen came to the front
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) current = e.packageName
        }
        lastQuery = now - 1000

        val pkg = current
        if (pkg != null && pkg in Prefs.protectedApps(this)) showOverlay() else removeOverlay()
    }

    // ---------------------------------------------------------------- overlay

    private fun blurSupported(): Boolean =
        Build.VERSION.SDK_INT >= 31 && wm.isCrossWindowBlurEnabled

    private fun showOverlay() {
        if (veil != null) {
            styleVeil(!peeking)
            return
        }
        val v = View(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        veil = v
        veilParams = lp
        styleVeil(true)
        wm.addView(v, lp)
        addPeekButton()
    }

    /** Android 12+ blurs what is behind the window. Older versions get a dark cover instead. */
    private fun styleVeil(visible: Boolean) {
        val v = veil ?: return
        val lp = veilParams ?: return
        val blur = blurSupported()
        v.setBackgroundColor(
            if (blur) Color.argb(48, 10, 14, 20) else Color.argb(244, 16, 20, 24)
        )
        if (Build.VERSION.SDK_INT >= 31) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            lp.blurBehindRadius = if (blur && visible) Prefs.blur(this) else 0
        }
        v.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        if (v.isAttachedToWindow) wm.updateViewLayout(v, lp)
    }

    private fun addPeekButton() {
        if (peek != null) return
        val dp = resources.displayMetrics.density
        val size = (56 * dp).toInt()

        val button = TextView(this).apply {
            text = "\uD83D\uDC41\uFE0F"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(235, 30, 41, 59))
            }
            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        peeking = true
                        styleVeil(false)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        peeking = false
                        styleVeil(true)
                    }
                }
                true
            }
        }
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = (6 * dp).toInt()
        }
        peek = button
        wm.addView(button, lp)
    }

    private fun removeOverlay() {
        peeking = false
        veil?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        peek?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        veil = null
        veilParams = null
        peek = null
    }
}
