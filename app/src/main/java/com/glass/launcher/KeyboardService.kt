package com.glass.launcher

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.*
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlin.math.*

class KeyboardService : InputMethodService() {
    private var shift = false
    private var symbols = false
    private val liquid = Liquid()
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager }
    private lateinit var board: LinearLayout
    private val dp by lazy { resources.displayMetrics.density }

    override fun onCreateInputView(): View {
        board = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = liquid
            setPadding((4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt(), (12 * dp).toInt())
        }
        build()
        return board
    }

    override fun onWindowShown() {
        super.onWindowShown()
        sensors.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(liquid, it, android.hardware.SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onWindowHidden() {
        sensors.unregisterListener(liquid)
        super.onWindowHidden()
    }

    override fun onDestroy() {
        sensors.unregisterListener(liquid)
        super.onDestroy()
    }

    private fun build() {
        board.removeAllViews()
        val rows = if (symbols) listOf("1234567890", "@#₹_&-+()/", "*\"':;!?=%")
            else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        rows.forEachIndexed { n, keys ->
            val row = row()
            if (n == 2 && !symbols) key(row, "⇧", 1.5f) { shift = !shift; build() }
            keys.forEach { ch ->
                val s = if (shift) ch.uppercase() else ch.toString()
                key(row, s, 1f) {
                    currentInputConnection?.commitText(s, 1)
                    if (shift) { shift = false; build() }
                }
            }
            if (n == 2) key(row, "⌫", 1.5f) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
        }
        val last = row()
        key(last, if (symbols) "ABC" else "123", 1.5f) { symbols = !symbols; build() }
        key(last, ",", 1f) { currentInputConnection?.commitText(",", 1) }
        key(last, "space", 5f) { currentInputConnection?.commitText(" ", 1) }
        key(last, ".", 1f) { currentInputConnection?.commitText(".", 1) }
        key(last, "⏎", 1.5f) { if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
    }

    private fun row() = LinearLayout(this).also {
        it.gravity = Gravity.CENTER
        board.addView(it, -1, (52 * dp).toInt())
    }

    private fun key(row: LinearLayout, label: String, weight: Float, action: () -> Unit) {
        val view = TextView(this).apply {
            text = label; textSize = 20f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x66FFFFFF, 0x1AFFFFFF)).apply { cornerRadius = 12 * dp; setStroke(2, 0x99FFFFFF.toInt()) }
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                it.scaleX = 1.25f; it.scaleY = .8f
                it.animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(OvershootInterpolator(4f)).start()
                liquid.splash()
                action()
            }
        }
        row.addView(view, LinearLayout.LayoutParams(0, -1, weight).apply { setMargins((2 * dp).toInt(), (4 * dp).toInt(), (2 * dp).toInt(), (4 * dp).toInt()) })
    }
}
