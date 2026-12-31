package com.glass.launcher

import android.graphics.*
import android.graphics.drawable.Drawable
import android.hardware.*
import kotlin.math.*

/** Yellow liquid behind the keys; it follows the phone's tilt and sloshes. */
class Liquid : Drawable(), SensorEventListener {
    private var target = 0f
    private var slope = 0f
    private var speed = 0f
    private var energy = 0f
    private var phase = 0f
    private var dropletX = .5f
    private var dropletLife = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]
        val next = (x / max(3f, hypot(e.values[1], e.values[2]))).coerceIn(-.6f, .6f)
        energy = min(1f, energy + abs(next - target) * 2)
        target = next
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    /** A key press also makes a small splash. */
    fun splash(x: Float = .5f) { energy = min(1f, energy + .55f); dropletX = x.coerceIn(.08f, .92f); dropletLife = 1f }

    override fun draw(canvas: Canvas) {
        speed = (speed + (target - slope) * .05f) * .93f
        slope += speed
        energy *= .965f
        dropletLife *= .91f
        phase += .12f
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val dp = h / 230
        paint.shader = LinearGradient(0f, 0f, w, h * .72f,
            intArrayOf(0xFF101C32.toInt(), 0xFF273A56.toInt(), 0xFF151923.toInt()),
            floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        for (layer in 0..1) {
            path.reset()
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + 12) {
                val wave = sin(x / w * 9 + phase * (if (layer == 0) -1f else 1f) + layer * 2) * (3 + 18 * energy) * dp
                path.lineTo(x, h * .50f + slope * (x - w / 2) + wave + layer * 7 * dp)
                x += 12
            }
            path.lineTo(w, h)
            path.close()
            paint.shader = if (layer == 0)
                LinearGradient(0f, h * .46f, 0f, h, 0xCCFFF0A0.toInt(), 0x88D99100.toInt(), Shader.TileMode.CLAMP)
            else LinearGradient(0f, h * .49f, 0f, h, 0xFFF6D34E.toInt(), 0xFFD18B00.toInt(), Shader.TileMode.CLAMP)
            canvas.drawPath(path, paint)
            paint.shader = null
        }
        if (dropletLife > .025f) {
            val cx = w * dropletX
            val surface = h * .50f + slope * (cx - w / 2)
            val lift = (8f + 20f * dropletLife) * dp
            val radius = (4f + 4f * dropletLife) * dp
            paint.shader = RadialGradient(cx - radius * .3f, surface - lift - radius * .4f,
                radius * 1.8f, intArrayOf(0xFFFFFFB5.toInt(), 0xFFFFE34D.toInt(), 0xFFE8A900.toInt()),
                null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, surface - lift, radius, paint)
            paint.shader = null
            paint.color = 0xCCFFFFFF.toInt()
            canvas.drawCircle(cx - radius * .32f, surface - lift - radius * .35f, radius * .20f, paint)
        }
        invalidateSelf()
    }

    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
