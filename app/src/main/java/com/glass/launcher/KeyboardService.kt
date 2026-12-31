package com.glass.launcher

import android.graphics.Color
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
    private var enterLabel = "↵"
    private val dp by lazy { resources.displayMetrics.density }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        enterLabel = when (attribute?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_SEARCH -> "⌕"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
            else -> "↵"
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (::board.isInitialized) build()
    }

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
        key(last, enterLabel, 1.5f) { if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
    }

    private fun row() = LinearLayout(this).also {
        it.gravity = Gravity.CENTER
        board.addView(it, -1, (58 * dp).toInt())
    }

    private fun key(row: LinearLayout, label: String, weight: Float, action: () -> Unit) {
        val glass = Glass(this, 17 * dp)
        val view = TextView(this).apply {
            text = label; textSize = if (label.length > 3) 14f else 20f
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            val rowIndex = board.indexOfChild(row)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                if (rowIndex < 2) intArrayOf(0xCC647C9B.toInt(), 0xAA243A58.toInt())
                else intArrayOf(0xDDF7D77A.toInt(), 0xCCB77916.toInt())
            ).apply {
                cornerRadius = 17 * dp
                setStroke((1 * dp).coerceAtLeast(1f).toInt(), if (rowIndex < 2) 0x99E5F3FF.toInt() else 0xCCFFF0B2.toInt())
            }
            contentDescription = when (label) { "⌫" -> "Delete"; "⇧" -> "Shift"; "space" -> "Space"; "⏎", "↵" -> "Enter"; else -> label }
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                it.scaleX = 1.12f; it.scaleY = .9f
                it.animate().scaleX(1f).scaleY(1f).setDuration(300)
                    .setInterpolator(OvershootInterpolator(2.5f)).start()
                val keyPos = IntArray(2)
                val boardPos = IntArray(2)
                it.getLocationInWindow(keyPos)
                board.getLocationInWindow(boardPos)
                val splashX = (keyPos[0] + it.width / 2f - boardPos[0]) / board.width.coerceAtLeast(1)
                liquid.splash(splashX)
                action()
            }
            isFocusable = true
            isClickable = true
        }
        glass.addView(view, FrameLayout.LayoutParams(-1, -1))
        row.addView(glass, LinearLayout.LayoutParams(0, -1, weight).apply {
            setMargins((2 * dp).toInt(), (4 * dp).toInt(), (2 * dp).toInt(), (4 * dp).toInt())
        })
    }
}
