package com.glass.launcher

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View

/** Small, preference-controlled tactile/audio feedback shared by launcher surfaces. */
object GlassFeedback {
    @Suppress("DEPRECATION")\n    fun tap(context: Context, view: View? = null) {
        val prefs = context.getSharedPreferences("glass", Context.MODE_PRIVATE)
        if (prefs.getBoolean("tapTune", false)) {
            try {
                val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 35)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
                view?.postDelayed({ tone.release() }, 100)
            } catch (_: Exception) {}
        }
        val level = prefs.getInt("vibration", 1)
        if (level > 0) {
            try {
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                val duration = when (level) { 1 -> 12L; 2 -> 24L; else -> 38L }
                if (Build.VERSION.SDK_INT >= 26)
                    vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                else vibrator.vibrate(duration)
            } catch (_: Exception) {}
        }
    }
}
