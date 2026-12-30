package com.glass.launcher

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup

/** Glass ripple drawn over a screen; it never consumes touches. */
class Ripple(c: Context) : View(c) {
    private val drops = mutableListOf<Triple<Float, Float, Long>>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun drop(x: Float, y: Float) { drops.add(Triple(x, y, SystemClock.uptimeMillis())); invalidate() }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        drops.removeAll { now - it.third > 600 }
        val dp = resources.displayMetrics.density
        for ((x, y, start) in drops) {
            val t = (now - start) / 600f
            paint.color = Color.argb((160 * (1 - t)).toInt(), 255, 255, 255)
            paint.strokeWidth = (2 + 10 * (1 - t)) * dp
            canvas.drawCircle(x, y, 90 * dp * t, paint)
        }
        if (drops.isNotEmpty()) postInvalidateOnAnimation()
    }

    companion object {
        fun on(a: Activity) = Ripple(a).also { (a.window.decorView as ViewGroup).addView(it, -1, -1) }
    }
}
