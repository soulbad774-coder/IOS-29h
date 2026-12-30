package com.glass.launcher

import android.content.Context
import android.graphics.*
import android.widget.FrameLayout

/** Shared blurred wallpaper and transparency level (0 = clear, 100 = frosted). */
object Backdrop {
    var blurred: Bitmap? = null
    var level = 40
}

class Glass(c: Context, private val radius: Float) : FrameLayout(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val pos = IntArray(2)
    private val base = IntArray(2)

    init { setWillNotDraw(false) }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val b = Backdrop.blurred
        if (b != null) {
            getLocationInWindow(pos)
            rootView.getLocationInWindow(base)
            val m = Matrix()
            // slight magnification gives the lens-like "liquid" look
            m.setScale(rootView.width * 1.06f / b.width, rootView.height * 1.06f / b.height)
            m.postTranslate(-(pos[0] - base[0]) - rootView.width * .03f, -(pos[1] - base[1]) - rootView.height * .03f)
            paint.shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
            paint.alpha = 80 + Backdrop.level * 175 / 100
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.alpha = 255
        paint.shader = LinearGradient(0f, 0f, w, h,
            Color.argb(50 + Backdrop.level, 255, 255, 255),
            Color.argb(10 + Backdrop.level, 255, 255, 255), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.shader = LinearGradient(0f, 0f, w, h,
            intArrayOf(0xE6FFFFFF.toInt(), 0x22FFFFFF, 0x99FFFFFF.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
    }
}
