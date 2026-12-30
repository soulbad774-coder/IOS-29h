package com.glass.launcher

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.*
import android.text.InputType
import android.view.*
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlin.math.*

class KeyboardService : InputMethodService() {
    private var shift = false
    private var symbols = false
    private var secret = false
    private var note = 0
    private val liquid = Liquid()
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager }
    private lateinit var board: LinearLayout
    private val dp by lazy { resources.displayMetrics.density }

    // C major, C4 to C5, synthesised so no audio files are needed
    private val piano by lazy {
        listOf(261.6, 293.7, 329.6, 349.2, 392.0, 440.0, 493.9, 523.3).map { f ->
            val rate = 22050
            val pcm = ShortArray(rate / 3) { i ->
                val t = i.toDouble() / rate
                val x = 2 * PI * f * t
                ((sin(x) + .4 * sin(2 * x) + .2 * sin(3 * x)) * exp(-9 * t) * minOf(1.0, t * 200) * 9000).toInt().toShort()
            }
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                .apply { write(pcm, 0, pcm.size) }
        }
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

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        // silent on password fields so notes can't hint at what is typed
        secret = v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            info.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER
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
        piano.forEach { it.release() }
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
                if (!secret) piano[note++ % piano.size].apply { stop(); reloadStaticData(); play() }
                it.scaleX = 1.25f; it.scaleY = .8f
                it.animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(OvershootInterpolator(4f)).start()
                liquid.splash()
                action()
            }
        }
        row.addView(view, LinearLayout.LayoutParams(0, -1, weight).apply { setMargins((2 * dp).toInt(), (4 * dp).toInt(), (2 * dp).toInt(), (4 * dp).toInt()) })
    }
}
