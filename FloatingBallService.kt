package com.bilahakses.bolaasisten

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatingBallService : Service() {

    private lateinit var windowManager: WindowManager
    private var ballView: FrameLayout? = null
    private var menuOverlay: FrameLayout? = null
    private var ballParams: WindowManager.LayoutParams? = null
    private var torchEnabled = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundServiceNotification()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createFloatingBall()
    }

    private fun startForegroundServiceNotification() {
        val channelId = "bola_asisten_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Layanan Bola Asisten",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setContentTitle("Bola Asisten Aktif")
            .setContentText("Ketuk bola melayang untuk membuka menu akses cepat")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(1001, notification)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createFloatingBall() {
        val sizePx = dp(ConfigDefaults.BALL_SIZE_DP)
        val container = FrameLayout(this).apply {
            alpha = ConfigDefaults.BALL_IDLE_ALPHA
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(210, 15, 23, 42))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
        }

        val innerRing = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(70, 255, 255, 255))
                setStroke(dp(2), Color.argb(130, 255, 255, 255))
            }
        }
        val ringLp = FrameLayout.LayoutParams((sizePx * 0.62f).toInt(), (sizePx * 0.62f).toInt(), Gravity.CENTER)
        container.addView(innerRing, ringLp)

        val coreDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
        }
        val dotLp = FrameLayout.LayoutParams((sizePx * 0.34f).toInt(), (sizePx * 0.34f).toInt(), Gravity.CENTER)
        container.addView(coreDot, dotLp)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - dp(12)
            y = resources.displayMetrics.heightPixels / 2
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var lastTapTime = 0L

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    container.alpha = 1f
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val screenWidth = resources.displayMetrics.widthPixels
                    params.x = if (params.x + sizePx / 2 < screenWidth / 2) {
                        dp(8)
                    } else {
                        screenWidth - sizePx - dp(8)
                    }
                    windowManager.updateViewLayout(container, params)
                    container.alpha = ConfigDefaults.BALL_IDLE_ALPHA

                    if (!moved) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 260) {
                            lastTapTime = 0L
                            executeAction(ConfigDefaults.DOUBLE_TAP_ACTION)
                        } else {
                            lastTapTime = now
                            toggleQuickMenu()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        ballParams = params
        ballView = container
        windowManager.addView(container, params)
    }

    private fun toggleQuickMenu() {
        if (menuOverlay != null) {
            windowManager.removeView(menuOverlay)
            menuOverlay = null
            return
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(110, 0, 0, 0))
            setOnClickListener { toggleQuickMenu() }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(235, 15, 23, 42))
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
        }

        val header = TextView(this).apply {
            text = "Bola Asisten"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(dp(4), 0, 0, dp(12))
        }
        card.addView(header)

        val grid = GridLayout(this).apply {
            columnCount = 3
        }

        val actions = listOf(
            "Beranda" to "HOME",
            "Kembali" to "BACK",
            "Aplikasi" to "RECENTS",
            "Pusat Kontrol" to "QUICK_SETTINGS",
            "Notifikasi" to "NOTIFICATIONS",
            "Tangkapan" to "SCREENSHOT",
            "Senter" to "FLASHLIGHT",
            "Volume +" to "VOL_UP",
            "Kunci Layar" to "LOCK_SCREEN"
        )

        actions.forEach { (label, code) ->
            val btn = TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(14), dp(8), dp(14))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(40, 255, 255, 255))
                }
                setOnClickListener {
                    toggleQuickMenu()
                    executeAction(code)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = dp(82)
                height = dp(64)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(btn, lp)
        }

        card.addView(grid)
        val cardLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        backdrop.addView(card, cardLp)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        menuOverlay = backdrop
        windowManager.addView(backdrop, params)
    }

    private fun executeAction(action: String) {
        val acc = BolaAccessibilityService.instance
        when (action) {
            "HOME" -> acc?.goHome() ?: warnAccessibility()
            "BACK" -> acc?.goBack() ?: warnAccessibility()
            "RECENTS" -> acc?.openRecents() ?: warnAccessibility()
            "QUICK_SETTINGS" -> acc?.openQuickSettings() ?: warnAccessibility()
            "NOTIFICATIONS" -> acc?.openNotifications() ?: warnAccessibility()
            "LOCK_SCREEN" -> acc?.lockScreenNow() ?: warnAccessibility()
            "SCREENSHOT" -> acc?.takeScreenshotNow() ?: warnAccessibility()
            "FLASHLIGHT" -> toggleTorch()
            "VOL_UP" -> {
                val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
        }
    }

    private fun toggleTorch() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull() ?: return
            torchEnabled = !torchEnabled
            cm.setTorchMode(cameraId, torchEnabled)
        } catch (e: Exception) {
            Toast.makeText(this, "Senter tidak tersedia", Toast.LENGTH_SHORT).show()
        }
    }

    private fun warnAccessibility() {
        Toast.makeText(this, "Aktifkan Layanan Aksesibilitas Bola Asisten di Pengaturan", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        ballView?.let { windowManager.removeView(it) }
        menuOverlay?.let { windowManager.removeView(it) }
    }
}
