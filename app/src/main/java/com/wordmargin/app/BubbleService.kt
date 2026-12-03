package com.wordmargin.app

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs

/** Keeps a small round bubble over other apps. Tap it to open the pop-up dictionary. */
class BubbleService : Service() {

    companion object {
        @Volatile
        var running = false
        private const val ACTION_STOP = "com.wordmargin.app.STOP_BUBBLE"
        private const val CHANNEL = "bubble"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BubbleService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
        }
    }

    private var windowManager: WindowManager? = null
    private var bubble: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        goForeground()
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (bubble == null) addBubble()
        running = true
        return START_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Dictionary bubble", NotificationManager.IMPORTANCE_MIN)
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bubble)
            .setContentTitle("Dictionary bubble is on")
            .setContentText("Copy a word in any app, then tap the bubble.")
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, "Turn off", stop)
            .build()
        ServiceCompat.startForeground(
            this, 7, notification,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        val wm = getSystemService(WindowManager::class.java)
        windowManager = wm
        val dm = resources.displayMetrics
        val size = (58 * dm.density).toInt()
        val margin = (6 * dm.density).toInt()

        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher_foreground)
            background = ContextCompat.getDrawable(this@BubbleService, R.drawable.bubble_bg)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 10f
            contentDescription = "Word Margin dictionary"
        }

        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - size - margin
            y = dm.heightPixels / 3
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    v.alpha = 0.85f
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                    if (moved) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1f
                    val h = resources.displayMetrics.heightPixels
                    val w = resources.displayMetrics.widthPixels
                    if (!moved) {
                        if (e.action == MotionEvent.ACTION_UP) openPopup()
                    } else if (e.rawY > h * 0.9f) {
                        Toast.makeText(this, "Bubble turned off", Toast.LENGTH_SHORT).show()
                        stopSelf()
                    } else {
                        params.x = if (params.x + size / 2 < w / 2) margin else w - size - margin
                        params.y = params.y.coerceIn(0, h - size)
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                    true
                }

                else -> false
            }
        }

        wm.addView(view, params)
        bubble = view
    }

    private fun openPopup() {
        startActivity(
            Intent(this, PopupActivity::class.java)
                .putExtra("bubble", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun onDestroy() {
        running = false
        bubble?.let { v -> runCatching { windowManager?.removeView(v) } }
        bubble = null
        super.onDestroy()
    }
}
