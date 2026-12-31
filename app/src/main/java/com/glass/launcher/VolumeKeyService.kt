package com.glass.launcher

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Intercepts physical volume keys only after the user explicitly enables this accessibility service. */
class VolumeKeyService : AccessibilityService() {
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val handler = Handler(Looper.getMainLooper())
    private var overlay: FrameLayout? = null
    private val hide = Runnable { dismiss() }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit
    override fun onInterrupt() { dismiss() }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val volumeKey = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!volumeKey) return false
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0) return true
        val direction = if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
            AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        showVolume()
        return true
    }

    private fun showVolume() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(8))
            addView(TextView(this@VolumeKeyService).apply {
                text = "Volume"; setTextColor(Color.WHITE); textSize = 14f
            }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(SeekBar(this@VolumeKeyService).apply {
                this.max = max
                progress = current
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seek: SeekBar, value: Int, fromUser: Boolean) {
                        if (fromUser) audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
                    }
                    override fun onStartTrackingTouch(seek: SeekBar) {}
                    override fun onStopTrackingTouch(seek: SeekBar) {}
                })
            }, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        val glass = Glass(this, dp(26).toFloat())
        glass.addView(content, FrameLayout.LayoutParams(-1, -1))
        val base = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xE6162238.toInt())
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), 0x66FFFFFF)
            }
            addView(glass, FrameLayout.LayoutParams(-1, -1))
            alpha = 0f; scaleX = .88f; scaleY = .88f
        }
        dismiss()
        overlay = base
        val params = WindowManager.LayoutParams(
            dp(260), dp(92), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        try {
            wm.addView(base, params)
            base.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
            handler.postDelayed(hide, 1800)
        } catch (_: Exception) { overlay = null }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun dismiss() {
        handler.removeCallbacks(hide)
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null
    }

    override fun onDestroy() {
        dismiss()
        super.onDestroy()
    }
}
