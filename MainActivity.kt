package com.bilahakses.bolaasisten

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad * 2, pad, pad)
        }

        val title = TextView(this).apply {
            text = "Bola Asisten Android"
            textSize = 24f
        }
        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(0, 16, 0, 32)
        }

        val btnOverlay = Button(this).apply {
            text = "1. Izinkan Tampil di Atas Aplikasi"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val btnAccessibility = Button(this).apply {
            text = "2. Aktifkan Layanan Aksesibilitas"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "3. Jalankan Bola Asisten"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Izinkan overlay terlebih dahulu", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val svc = Intent(this@MainActivity, FloatingBallService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc)
                } else {
                    startService(svc)
                }
            }
        }

        val btnStop = Button(this).apply {
            text = "Hentikan Bola Asisten"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingBallService::class.java))
            }
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(btnOverlay)
        root.addView(btnAccessibility)
        root.addView(btnStart)
        root.addView(btnStop)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val overlayOk = Settings.canDrawOverlays(this)
        val accOk = BolaAccessibilityService.instance != null
        statusText.text = "Izin Overlay: ${if (overlayOk) "Aktif" else "Belum"} · Aksesibilitas: ${if (accOk) "Aktif" else "Belum"}"
    }
}
