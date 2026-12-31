package com.glass.launcher

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.widget.FrameLayout
import kotlin.math.abs
import java.util.WeakHashMap

/** Shared device tilt for one coherent moving specular highlight across every glass surface. */
object GlassMotion : SensorEventListener {
    @Volatile var tiltX = 0f
        private set
    @Volatile var tiltY = 0f
        private set
    private var manager: SensorManager? = null
    private var users = 0
    private val surfaces = WeakHashMap<Glass, Boolean>()

    @Synchronized fun attach(context: Context, surface: Glass) {
        surfaces[surface] = true
        users++
        if (users != 1) return
        manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            manager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    @Synchronized fun detach(surface: Glass) {
        surfaces.remove(surface)
        users = (users - 1).coerceAtLeast(0)
        if (users == 0) {
            manager?.unregisterListener(this)
            manager = null
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
        val y = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
        tiltX = tiltX * .82f + x * .18f
        tiltY = tiltY * .82f + y * .18f
        synchronized(this) { surfaces.keys.toList().forEach { it.invalidate() } }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

/**
 * Shared liquid-glass surface. Android 13+ uses AGSL for lens refraction,
 * chromatic edge separation and tilt-driven specular light. Android 12 and
 * older use the pre-blurred wallpaper plus layered glass highlights.
 */
/** Shared blurred wallpaper and transparency level used by the launcher and glass surfaces. */
object Backdrop {
    @Volatile var blurred: Bitmap? = null
    @Volatile var level: Int = 40
}

class Glass(c: Context, private val radius: Float, private val surfaceAlpha: Int = 205) : FrameLayout(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val pos = IntArray(2)
    private val base = IntArray(2)
    private var lens: RuntimeShader? = null

    private val lensSource = """
        uniform shader content;
        uniform float2 resolution;
        uniform float2 tilt;
        half4 main(float2 p) {
            float2 uv = p / max(resolution, float2(1.0));
            float2 center = uv - float2(0.5);
            float edge = clamp(length(center) * 1.65, 0.0, 1.0);
            float2 direction = normalize(center + float2(0.0001));
            float2 bend = direction * edge * (2.0 + abs(tilt.x) * 4.0 + abs(tilt.y) * 2.0);
            half4 baseColor = content.eval(p + bend);
            half red = content.eval(p + bend + float2(1.35, 0.0)).r;
            half blue = content.eval(p + bend - float2(1.35, 0.0)).b;
            float2 lightDirection = normalize(float2(-0.45 + tilt.x * 0.8, 0.72 + tilt.y * 0.8));
            float specular = pow(max(0.0, 1.0 - abs(dot(direction, lightDirection))), 20.0);
            float rim = smoothstep(0.30, 0.49, length(center));
            float pearl = smoothstep(0.40, 0.50, length(center));
            half3 rgb = half3(red, baseColor.g, blue);
            rgb += half3(0.34, 0.39, 0.48) * half(specular * 0.42 + rim * 0.16);
            rgb += half3(0.92, 0.96, 1.0) * half(pearl * 0.22);
            return half4(rgb, baseColor.a);
        }
    """.trimIndent()

    init {
        setWillNotDraw(false)
        if (Build.VERSION.SDK_INT >= 33) {
            try { lens = RuntimeShader(lensSource) } catch (_: Exception) { lens = null }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        GlassMotion.attach(context, this)
    }

    override fun onDetachedFromWindow() {
        GlassMotion.detach(this)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        rect.set(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val backdrop = Backdrop.blurred
        val contentShader: Shader = if (backdrop != null) {
            getLocationInWindow(pos)
            rootView.getLocationInWindow(base)
            val matrix = Matrix()
            matrix.setScale(rootView.width * 1.06f / backdrop.width, rootView.height * 1.06f / backdrop.height)
            matrix.postTranslate(-(pos[0] - base[0]) - rootView.width * .03f,
                -(pos[1] - base[1]) - rootView.height * .03f)
            BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        } else {
            LinearGradient(0f, 0f, w, h, 0xAA9BB7D5.toInt(), 0x55738AA8, Shader.TileMode.CLAMP)
        }

        val runtime = lens
        if (runtime != null) {
            runtime.setInputShader("content", contentShader)
            runtime.setFloatUniform("resolution", w, h)
            runtime.setFloatUniform("tilt", GlassMotion.tiltX, GlassMotion.tiltY)
            paint.shader = runtime
            paint.alpha = surfaceAlpha.coerceIn(70, 255)
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, radius, radius, paint)
        } else {
            // Android 12 and below: blurred wallpaper fallback with a soft translucent wash.
            paint.style = Paint.Style.FILL
            paint.shader = contentShader
            paint.alpha = (surfaceAlpha * (if (backdrop != null) 0.78f else 0.88f)).toInt().coerceIn(55, 220)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.shader = LinearGradient(0f, 0f, w, h,
                Color.argb(65 + Backdrop.level / 2, 255, 255, 255),
                Color.argb(12 + Backdrop.level / 3, 255, 255, 255), Shader.TileMode.CLAMP)
            paint.alpha = 255
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.shader = LinearGradient(0f, 0f, w, h,
            intArrayOf(0xF2FFFFFF.toInt(), 0x33FFFFFF, 0xA8FFFFFF.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
    }
}
