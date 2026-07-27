package com.shamim.dataoverlay

import android.app.*
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: TextView
    private val handler = Handler(Looper.getMainLooper())

    private var currentPackage: String? = null
    private var baselineBytes: Long = 0L

    private var lastEventQueryTime: Long = System.currentTimeMillis() - 5000
    private var lastKnownForeground: String? = null

    private val POLL_INTERVAL_MS = 1000L

    private val updateRunnable = object : Runnable {
        override fun run() {
            updateOverlay()
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        overlayView = TextView(this).apply {
            text = "0 KB"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(160, 0, 0, 0))
            setPadding(20, 10, 20, 10)
            textSize = 12f
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.END
        params.x = 16
        params.y = 100

        windowManager.addView(overlayView, params)
        handler.post(updateRunnable)
    }

    private fun getForegroundPackage(): String? {
        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(lastEventQueryTime, now)
            val event = android.app.usage.UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    lastKnownForeground = event.packageName
                }
            }
            lastEventQueryTime = now
            lastKnownForeground
        } catch (e: Exception) {
            overlayView.text = "FGERR:" + (e.message ?: e.toString()).take(40)
            null
        }
    }

    private fun getUidBytesForPackage(pkg: String): Pair<Long, String?> {
        return try {
            val uid = packageManager.getApplicationInfo(pkg, 0).uid
            val nsm = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
            val start = 0L
            val end = System.currentTimeMillis()
            var total = 0L
            var lastErr: String? = null

            try {
                val stats = nsm.queryDetailsForUid(ConnectivityManager.TYPE_WIFI, "", start, end, uid)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    total += bucket.rxBytes + bucket.txBytes
                }
                stats.close()
            } catch (e: Exception) {
                lastErr = "WIFIERR:" + (e.message ?: e.toString()).take(30)
            }

            try {
                val stats = nsm.queryDetailsForUid(ConnectivityManager.TYPE_MOBILE, "", start, end, uid)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    total += bucket.rxBytes + bucket.txBytes
                }
                stats.close()
            } catch (e: Exception) {
                lastErr = (lastErr?.plus(" ") ?: "") + "MOBERR:" + (e.message ?: e.toString()).take(30)
            }

            Pair(total, if (total == 0L) lastErr else null)
        } catch (e: Exception) {
            Pair(0L, "UIDERR:" + (e.message ?: e.toString()).take(40))
        }
    }

    private fun updateOverlay() {
        val pkg = getForegroundPackage() ?: run {
            overlayView.text = "no fg pkg"
            return
        }

        if (pkg != currentPackage && pkg != packageName) {
            currentPackage = pkg
            val (bytes, err) = getUidBytesForPackage(pkg)
            baselineBytes = bytes
            if (err != null) {
                overlayView.text = err
            }
        }

        val pkgToShow = currentPackage
        if (pkgToShow != null && pkgToShow != packageName) {
            val (currentBytes, err) = getUidBytesForPackage(pkgToShow)
            if (err != null && currentBytes == 0L) {
                overlayView.text = err
                return
            }
            val used = (currentBytes - baselineBytes).coerceAtLeast(0)
            overlayView.text = formatBytes(used)
        } else {
            overlayView.text = "own app"
        }
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) String.format("%.2f MB", mb) else String.format("%.0f KB", kb)
    }

    private fun buildNotification(): Notification {
        val channelId = "data_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Data Overlay", NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Data Overlay চলছে")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateRunnable)
        if (::overlayView.isInitialized) {
            windowManager.removeView(overlayView)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
