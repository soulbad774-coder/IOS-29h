package com.glass.launcher

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*

/** Glass cover shown before the real system lock. Swipe up to continue. */
class LockActivity : Activity() {
    private var downY = 0f
    private lateinit var ripple: Ripple

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        val dp = resources.displayMetrics.density
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF14203A.toInt()) }
        val wall = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wall, -1, -1)
        try {
            getSharedPreferences("glass", MODE_PRIVATE).getString("wall", null)?.let { wall.setImageURI(Uri.parse(it)) }
        } catch (e: Exception) { }

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, (90 * dp).toInt(), 0, (40 * dp).toInt()) }
        fun text(v: TextView, size: Float) = v.apply {
            textSize = size; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setShadowLayer(10f, 0f, 3f, 0x99000000.toInt())
        }
        page.addView(text(TextClock(this).apply { format12Hour = "EEEE, d MMMM"; format24Hour = "EEEE, d MMMM" }, 20f), -1, -2)
        page.addView(text(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"; typeface = Typeface.DEFAULT_BOLD
        }, 110f), -1, -2)
        val pct = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        page.addView(text(TextView(this).apply { this.text = "$pct%" }, 16f), -1, -2)
        page.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        val hint = Glass(this, 30 * dp)
        hint.addView(text(TextView(this).apply { this.text = "Swipe up to unlock"; setPadding(0, (16 * dp).toInt(), 0, (16 * dp).toInt()) }, 16f), -1, -2)
        page.addView(hint, LinearLayout.LayoutParams(-1, -2).apply { setMargins((40 * dp).toInt(), 0, (40 * dp).toInt(), 0) })
        root.addView(page, -1, -1)
        setContentView(root)
        ripple = Ripple.on(this)
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) {
            downY = e.rawY
            ripple.drop(e.x, e.y)
            window.decorView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        if (e.action == MotionEvent.ACTION_UP && downY - e.rawY > 150 * resources.displayMetrics.density) {
            if (Build.VERSION.SDK_INT >= 26) getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)
            finish()
        }
        return true
    }
}
