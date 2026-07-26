package com.shamim.dataoverlay

import android.app.*
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: TextView
    private val handler = Handler(Looper.getMainLooper())

    // Tracks which app we're currently measuring, and the byte count when we started
    private var currentPackage: String? = null
    private var baselineBytes: Long = 0L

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
            textSize = 14f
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
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val begin = end - 10_000 // last 10 seconds
        val events = usm.queryEvents(begin, end)
        var lastPkg: String? = null
        val event = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    private fun getUidBytesForPackage(pkg: String): Long {
        return try {
            val uid = packageManager.getApplicationInfo(pkg, 0).uid
            val nsm = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
            var total = 0L
            // empty subscriberId works for wifi; some OEMs need it for mobile too - caught below if it throws
            val subscriberId = ""

            // Per-UID accurate query (mobile + wifi)
            for (type in listOf(android.net.ConnectivityManager.TYPE_MOBILE, android.net.ConnectivityManager.TYPE_WIFI)) {
                try {
                    val stats = nsm.queryDetailsForUid(type, subscriberId, 0, System.currentTimeMillis(), uid)
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        total += bucket.rxBytes + bucket.txBytes
                    }
                    stats.close()
                } catch (e: Exception) { /* permission or no data for this type */ }
            }
            total
        } catch (e: Exception) {
            0L
        }
    }

    private fun updateOverlay() {
        val pkg = getForegroundPackage() ?: return

        if (pkg != currentPackage && pkg != packageName) {
            // Switched to a new app - reset baseline
            currentPackage = pkg
            baselineBytes = getUidBytesForPackage(pkg)
        }

        val pkgToShow = currentPackage
        if (pkgToShow != null && pkgToShow != packageName) {
            val currentBytes = getUidBytesForPackage(pkgToShow)
            val used = (currentBytes - baselineBytes).coerceAtLeast(0)
            overlayView.text = formatBytes(used)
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
