package com.glass.launcher

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*

/** Decorative glass lock-screen cover. Android's own keyguard remains the security boundary. */
class LockActivity : Activity() {
    private var downY = 0f
    private lateinit var notificationText: TextView
    private var torchOn = false
    private var cameraId: String? = null
    private var pinVisible = false
    private lateinit var pinLayer: FrameLayout

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        val dp = resources.displayMetrics.density
        fun d(v: Int) = (v * dp).toInt()
        fun label(value: String, size: Float) = TextView(this).apply {
            text = value; textSize = size; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setShadowLayer(9f, 0f, 2f, 0xAA000000.toInt())
        }
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF14203A.toInt()) }
        val wall = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wall, -1, -1)
        try { (getSharedPreferences("glass", MODE_PRIVATE).getString("lockWall", null) ?: getSharedPreferences("glass", MODE_PRIVATE).getString("wall", null))?.let { wall.setImageURI(Uri.parse(it)) } } catch (_: Exception) {}

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(d(22), d(72), d(22), d(22))
        }
        val date = TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"; format24Hour = "EEEE, d MMMM"
            textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            setShadowLayer(9f, 0f, 2f, 0xAA000000.toInt())
        }
        page.addView(date, -1, d(30))
        val clock = TextClock(this).apply {
            format12Hour = "h\nmm"; format24Hour = "HH\nmm"; textSize = 112f
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            gravity = Gravity.CENTER; setTextColor(Color.WHITE); setShadowLayer(20f, 0f, 5f, 0xDD000000.toInt())
            letterSpacing = -0.055f
        }
        page.addView(clock, -1, d(238))
        val pct = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        page.addView(label("◉  $pct% battery", 13f).apply { alpha = .86f }, -1, d(24))

        val notice = Glass(this, d(24).toFloat()).apply { setPadding(d(16), d(12), d(16), d(12)) }
        val noticeColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        noticeColumn.addView(label("NOTIFICATIONS", 11f).apply { gravity = Gravity.START; alpha = .8f })
        notificationText = label("Your notifications will appear here", 14f).apply {
            gravity = Gravity.START; maxLines = 2; setPadding(0, d(8), 0, 0)
        }
        noticeColumn.addView(notificationText, -1, -2)
        notice.addView(noticeColumn)
        page.addView(notice, LinearLayout.LayoutParams(-1, d(68)).apply { topMargin = d(12) })

        page.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        val shortcuts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun shortcut(icon: String, title: String, action: () -> Unit) {
            val card = Glass(this, d(28).toFloat()).apply {
                isClickable = true; isFocusable = true; setPadding(d(22), d(12), d(22), d(10))
                setOnClickListener { action() }
            }
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            c.addView(label(icon, 25f), d(54), d(34))
            c.addView(label(title, 11f), -1, d(20))
            card.addView(c)
            shortcuts.addView(card, LinearLayout.LayoutParams(0, d(76), 1f).apply { marginStart = d(8); marginEnd = d(8) })
        }
        shortcut("●", "Torch") { toggleTorch() }
        shortcut("◉", "Camera") {
            try { startActivity(Intent("android.media.action.STILL_IMAGE_CAMERA").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        }
        page.addView(shortcuts, LinearLayout.LayoutParams(-1, d(72)).apply { bottomMargin = d(10) })

        // Visual keypad only: these keys do not read, store, or submit a PIN.
        val keypad = Glass(this, d(26).toFloat()).apply { setPadding(d(10), d(8), d(10), d(8)) }
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 4 }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "●", "0", "⌫")
        keys.forEach { key ->
            val cell = TextView(this).apply {
                text = key; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0x22FFFFFF); cornerRadius = d(18).toFloat()
                    setStroke(d(1), 0x66FFFFFF)
                }
                isClickable = false
            }
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = d(42); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(d(4), d(3), d(4), d(3))
            })
        }
        keypad.addView(grid, -1, -2)
        keypad.visibility = View.GONE
        page.addView(keypad, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10) })
        val unlockHint = label("Swipe up to unlock  •  Tap for passcode", 13f).apply { alpha = .9f }
        page.addView(unlockHint, -1, d(34))
        root.addView(page, -1, -1)

        // Dedicated translucent passcode presentation, matching the reference video.
        pinLayer = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(0x66050A14)
        }
        val pinContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(d(24), d(36), d(24), d(28))
        }
        pinContent.addView(label("◉", 30f), -1, d(48))
        pinContent.addView(label("Enter password", 15f), -1, d(34))
        val pinGrid = GridLayout(this).apply { columnCount = 3; rowCount = 4 }
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "●", "0", "⌫").forEach { key ->
            val keyView = label(key, 23f).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0x22FFFFFF); cornerRadius = d(28).toFloat()
                    setStroke(d(1), 0x88FFFFFF.toInt())
                }
            }
            pinGrid.addView(keyView, GridLayout.LayoutParams().apply {
                width = 0; height = d(58)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(d(5), d(5), d(5), d(5))
            })
        }
        val pinCard = Glass(this, d(30).toFloat()).apply {
            setPadding(d(12), d(14), d(12), d(14))
            addView(pinGrid, FrameLayout.LayoutParams(-1, -2))
        }
        pinContent.addView(pinCard, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = d(20); bottomMargin = d(20)
        })
        pinContent.addView(label("Use your device's secure lock to unlock", 11f).apply { alpha = .8f }, -1, d(30))
        pinLayer.addView(pinContent, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        root.addView(pinLayer, FrameLayout.LayoutParams(-1, -1))
        root.setOnClickListener { showPin() }
        setContentView(root)
        try {
            val cm = getSystemService(CAMERA_SERVICE) as CameraManager
            cameraId = cm.cameraIdList.firstOrNull { id -> cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        } catch (_: Exception) {}
    }

    private fun showPin() {
        if (pinVisible) return
        pinVisible = true
        if (Build.VERSION.SDK_INT >= 31) {
            (pinLayer.parent as? ViewGroup)?.getChildAt(0)?.setRenderEffect(
                android.graphics.RenderEffect.createBlurEffect(18f, 18f, android.graphics.Shader.TileMode.CLAMP))
        }
        pinLayer.visibility = View.VISIBLE
        pinLayer.alpha = 0f
        pinLayer.animate().alpha(1f).setDuration(220).start()
    }

    private fun toggleTorch() {
        val id = cameraId ?: run { Toast.makeText(this, "Torch unavailable", Toast.LENGTH_SHORT).show(); return }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 41); return
        }
        try {
            torchOn = !torchOn
            (getSystemService(CAMERA_SERVICE) as CameraManager).setTorchMode(id, torchOn)
        } catch (_: Exception) {
            torchOn = false
            Toast.makeText(this, "Could not switch torch", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == 41 && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) toggleTorch()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) { downY = e.rawY; GlassFeedback.tap(this, window.decorView) }
        if (e.action == MotionEvent.ACTION_UP && downY - e.rawY > 150 * resources.displayMetrics.density) {
            if (!pinVisible) {
                showPin()
                return true
            }
            if (Build.VERSION.SDK_INT >= 26) getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
            finish()
            return true
        }
        if (e.action == MotionEvent.ACTION_UP && !pinVisible &&
            kotlin.math.abs(downY - e.rawY) < 24 * resources.displayMetrics.density &&
            e.rawY < resources.displayMetrics.heightPixels * .72f) showPin()
        return super.dispatchTouchEvent(e)
    }

    override fun onDestroy() {
        if (torchOn) try { cameraId?.let { (getSystemService(CAMERA_SERVICE) as CameraManager).setTorchMode(it, false) } } catch (_: Exception) {}
        super.onDestroy()
    }
}
