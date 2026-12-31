package com.glass.launcher

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.max

/** Charging dashboard. All electrical/thermal values are read from Android; unavailable values are labelled. */
class ChargingActivity : Activity() {
    private val dp by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * dp).toInt()
    private lateinit var percent: TextView
    private lateinit var status: TextView
    private lateinit var estimate: TextView
    private lateinit var power: TextView
    private lateinit var temperature: TextView
    private var receiverRegistered = false

    private val batteryReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) { updateStats(intent) }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        val root = FrameLayout(this)
        root.setBackgroundColor(0xFF101827.toInt())
        val glow = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF233E62.toInt(), 0xFF101827.toInt(), 0xFF271D3A.toInt()))
        }
        root.addView(glow, -1, -1)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(px(24), px(52), px(24), px(24))
        }
        root.addView(page, -1, -1)
        val header = TextView(this).apply {
            text = "LIQUID CHARGING"
            textSize = 13f; letterSpacing = .22f; setTextColor(0xFFBFD9F5.toInt()); gravity = Gravity.CENTER
        }
        page.addView(header, -1, -2)
        page.addView(OrbView(), LinearLayout.LayoutParams(px(230), px(230)).apply {
            topMargin = px(26); bottomMargin = px(8)
        })
        percent = TextView(this).apply {
            textSize = 48f; typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setShadowLayer(18f, 0f, 4f, 0xAA75BFFF.toInt())
        }
        page.addView(percent, -1, -2)
        status = TextView(this).apply {
            textSize = 15f; setTextColor(0xFFD8E8F8.toInt()); gravity = Gravity.CENTER
        }
        page.addView(status, -1, -2)
        val details = Glass(this, 24 * dp).apply { setPadding(px(18), px(16), px(18), px(16)) }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        estimate = detailRow(rows, "TIME TO FULL", "Calculating…")
        power = detailRow(rows, "CHARGING POWER", "Checking…")
        temperature = detailRow(rows, "BATTERY TEMP", "Checking…")
        details.addView(rows, -1, -2)
        page.addView(details, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(24) })
        val boost = TextView(this).apply {
            text = "BOOST  ↗"
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setTextColor(0xFF172033.toInt())
            background = GradientDrawable().apply {
                setColor(0xFFFFD56A.toInt()); cornerRadius = 28 * dp
                setStroke(px(1), 0xFFFFF0B8.toInt())
            }
            setPadding(px(30), px(15), px(30), px(15))
            setOnClickListener {
                android.app.AlertDialog.Builder(this@ChargingActivity)
                    .setTitle("Charging boost")
                    .setMessage("Charging speed is controlled by your phone's charging hardware and charger. This launcher cannot safely increase it. Keep the phone cool and use a compatible certified charger.")
                    .setPositiveButton("OK", null).show()
            }
        }
        page.addView(boost, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(20) })
        val close = TextView(this).apply {
            text = "Close"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(0xFFB9C9DA.toInt())
            setPadding(0, px(18), 0, px(8)); setOnClickListener { finish() }
        }
        page.addView(close, -1, -2)
        setContentView(root)
        val initial = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (initial != null) updateStats(initial)
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(batteryReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(batteryReceiver, filter)
        receiverRegistered = true
    }

    private fun detailRow(parent: LinearLayout, label: String, value: String): TextView {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, px(8), 0, px(8))
        }
        val key = TextView(this).apply {
            text = label; textSize = 10f; letterSpacing = .08f; setTextColor(0xFF9CB1C8.toInt())
        }
        val result = TextView(this).apply {
            text = value; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.END
        }
        line.addView(key, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(result, LinearLayout.LayoutParams(-2, -2))
        parent.addView(line, -1, -2)
        return result
    }

    private fun updateStats(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100 / scale).coerceIn(0, 100) else -1
        val statusCode = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        percent.text = if (pct >= 0) "$pct%" else "—"
        status.text = when (statusCode) {
            BatteryManager.BATTERY_STATUS_FULL -> "Fully charged"
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging • liquid energy flow"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Not charging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Power connected • not charging"
            else -> if (plugged) "Power connected" else "Connect charger"
        }
        val manager = getSystemService(BATTERY_SERVICE) as BatteryManager
        val currentUa = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val watts = if (currentUa != Int.MIN_VALUE && voltageMv > 0)
            kotlin.math.abs(currentUa.toLong()) * voltageMv / 1_000_000_000.0 else Double.NaN
        power.text = if (watts.isFinite() && watts > 0.05) String.format(java.util.Locale.getDefault(), "%.1f W", watts) else "Unavailable"
        val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        temperature.text = if (temp != Int.MIN_VALUE) String.format(java.util.Locale.getDefault(), "%.1f °C", temp / 10f) else "Unavailable"
        val chargeUaH = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val currentAbs = kotlin.math.abs(currentUa.toLong())
        val remainingPct = 100 - pct
        val minutes = if (statusCode == BatteryManager.BATTERY_STATUS_FULL) 0L
            else if (statusCode == BatteryManager.BATTERY_STATUS_CHARGING && pct in 1..99 &&
                chargeUaH > 0 && currentAbs > 100) {
                val estimatedFullUaH = chargeUaH.toDouble() * 100.0 / pct
                ((estimatedFullUaH - chargeUaH).coerceAtLeast(0.0) / currentAbs * 60.0).toLong()
            } else -1L
        estimate.text = when {
            statusCode == BatteryManager.BATTERY_STATUS_FULL -> "Full"
            minutes >= 0 -> "≈ ${minutes / 60}h ${minutes % 60}m"
            else -> "Unavailable"
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(batteryReceiver)
        super.onDestroy()
    }

    private inner class OrbView : View(this@ChargingActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bubbles = Array(12) { (Math.random() * 1.0).toFloat() }
        private var phase = 0f
        private val animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2400; repeatCount = android.animation.ValueAnimator.INFINITE
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
        }
        override fun onAttachedToWindow() { super.onAttachedToWindow(); animator.start() }
        override fun onDetachedFromWindow() { animator.cancel(); super.onDetachedFromWindow() }
        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val cx = width / 2f; val cy = height / 2f; val r = width * .39f
            paint.shader = RadialGradient(cx - r * .28f, cy - r * .34f, r * 1.5f,
                intArrayOf(0xFFFFF6C9.toInt(), 0xFF66C8FF.toInt(), 0xFF2462B7.toInt(), 0x552050A0),
                floatArrayOf(0f, .25f, .72f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE; paint.strokeWidth = px(2).toFloat()
            paint.color = 0x99E9F7FF.toInt(); c.drawCircle(cx, cy, r + px(5), paint)
            paint.style = Paint.Style.FILL
            for (n in bubbles.indices) {
                val t = (bubbles[n] + phase) % 1f
                val x = cx + kotlin.math.sin(n * 2.1 + phase * 5) * r * .68f
                val y = cy + r * .72f - t * r * 1.44f
                paint.color = 0xBFFFFFFF.toInt()
                c.drawCircle(x.toFloat(), y, px(2 + n % 3).toFloat(), paint)
            }
            paint.color = 0x55FFFFFF
            c.drawOval(cx - r * .62f, cy - r * .72f, cx + r * .12f, cy - r * .52f, paint)
        }
    }
}
