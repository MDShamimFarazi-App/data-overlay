package com.shamim.dataoverlay

import android.app.AppOpsManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Simple programmatic UI - no XML layout needed for this single screen
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        val status = TextView(this).apply {
            textSize = 16f
        }

        val btnOverlay = Button(this).apply {
            text = "১. Overlay Permission দিন"
            setOnClickListener {
                if (!android.provider.Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                }
            }
        }

        val btnUsage = Button(this).apply {
            text = "২. Usage Access দিন"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "৩. Overlay চালু করুন"
            setOnClickListener {
                if (hasAllPermissions()) {
                    startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
                    status.text = "চালু হয়েছে। এখন যেকোনো app এ যান।"
                } else {
                    status.text = "আগে দুইটা permission দিন (উপরের বাটন)।"
                }
            }
        }

        val btnStop = Button(this).apply {
            text = "৪. Overlay বন্ধ করুন"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                status.text = "বন্ধ হয়েছে।"
            }
        }

        layout.addView(TextView(this).apply {
            text = "Data Overlay Setup"
            textSize = 22f
        })
        layout.addView(btnOverlay)
        layout.addView(btnUsage)
        layout.addView(btnStart)
        layout.addView(btnStop)
        layout.addView(status)

        setContentView(layout)
    }

    private fun hasAllPermissions(): Boolean {
        val overlayOk = Settings.canDrawOverlays(this)
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName
            )
        }
        val usageOk = mode == AppOpsManager.MODE_ALLOWED
        return overlayOk && usageOk
    }
}
