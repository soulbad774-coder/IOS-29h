package com.glass.launcher

import android.app.*
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.os.BatteryManager
import android.provider.Settings
import android.view.*
import android.widget.*

/** Works over all apps: control center handle (top right) and charger sound. */
class ControlService : Service() {
    companion object { var running = false }
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val dp by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * dp).toInt()
    private var handle: View? = null
    private var panel: View? = null
    private var island: TextView? = null
    private val main = Handler(Looper.getMainLooper())
    private val collapse = Runnable { setIsland("", 110) }

    private fun setIsland(msg: String, width: Int) {
        val v = island ?: return
        v.text = msg
        wm.updateViewLayout(v, (v.layoutParams as WindowManager.LayoutParams).apply { this.width = px(width) })
    }

    private fun show(msg: String) {
        setIsland(msg, 260)
        main.removeCallbacks(collapse)
        main.postDelayed(collapse, 2500)
    }

    private fun battery() =
        "" + registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) + "%"

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val on = i.action == Intent.ACTION_POWER_CONNECTED
            show(if (on) "⚡ Charging " + battery() else "Unplugged " + battery())
            val t = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            t.startTone(if (on) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 300)
            Handler(Looper.getMainLooper()).postDelayed({ t.release() }, 600)
            (getSystemService(VIBRATOR_SERVICE) as Vibrator).vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (getSharedPreferences("glass", MODE_PRIVATE).getBoolean("lock", true) && Settings.canDrawOverlays(c))
                startActivity(Intent(c, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        running = true
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("glass", "Glass controls", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "glass")
            .setSmallIcon(android.R.drawable.ic_menu_manage).setContentTitle("Glass controls on").build())
        registerReceiver(power, IntentFilter(Intent.ACTION_POWER_CONNECTED).apply { addAction(Intent.ACTION_POWER_DISCONNECTED) })
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF))
        if (Settings.canDrawOverlays(this)) {
            handle = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(0x55FFFFFF.toInt()); cornerRadius = 18 * dp
                    setStroke(px(1), 0x55FFFFFF)
                }
                var downY = 0f
                setOnTouchListener { v, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> { downY = event.rawY; true }
                        MotionEvent.ACTION_UP -> {
                            val distance = event.rawY - downY
                            if (distance > px(18) || kotlin.math.abs(distance) <= px(18)) open()
                            true
                        }
                        else -> true
                    }
                }
            }
            island = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER; maxLines = 1
                background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = 40 * dp; setStroke(2, 0x44FFFFFF) }
                setOnClickListener { show("Battery " + battery()) }
            }
            wm.addView(island, params(px(110), px(28)).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL })
            wm.addView(handle, params(px(76), px(30)).apply { gravity = Gravity.TOP or Gravity.END; x = px(8); y = px(8) })
        }
    }

    override fun onDestroy() {
        running = false
        unregisterReceiver(power)
        unregisterReceiver(screen)
        close()
        handle?.let { wm.removeView(it) }
        main.removeCallbacks(collapse)
        island?.let { wm.removeView(it) }
        super.onDestroy()
    }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)

    private fun close() { panel?.let { wm.removeView(it) }; panel = null }

    private fun label(s: String) = TextView(this).apply {
        text = s; setTextColor(Color.WHITE); textSize = 15f; setPadding(px(8), px(10), px(8), px(4))
    }

    private fun slider(top: Int, value: Int, change: (Int) -> Unit) = SeekBar(this).apply {
        max = top; progress = value
        setPadding(px(16), px(12), px(16), px(12))
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { if (user) change(v) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }

    private fun open() {
        if (panel != null) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(16), px(16), px(16))
        }
        box.addView(TextView(this).apply {
            text = "◉  Control Center"
            setTextColor(Color.WHITE); textSize = 21f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(px(4), px(2), 0, px(14))
        })

        val tiles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun tile(name: String, subtitle: String, action: String) {
            val surface = Glass(this, 20 * dp)
            surface.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(px(4), px(10), px(4), px(10))
                addView(TextView(this@ControlService).apply {
                    text = name; setTextColor(Color.WHITE); textSize = 15f; gravity = Gravity.CENTER
                })
                addView(TextView(this@ControlService).apply {
                    text = subtitle; setTextColor(0xFFCBD5E1.toInt()); textSize = 10f; gravity = Gravity.CENTER
                })
            }, -1, -1)
            surface.setOnClickListener {
                close()
                try { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { Toast.makeText(this, "Setting unavailable", Toast.LENGTH_SHORT).show() }
            }
            tiles.addView(surface, LinearLayout.LayoutParams(0, px(82), 1f).apply {
                setMargins(px(4), 0, px(4), px(8))
            })
        }
        val modern = Build.VERSION.SDK_INT >= 29
        tile("◉  Wi-Fi", "Network settings", if (modern) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)
        tile("⇅  Mobile data", "Internet settings", if (modern) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_DATA_ROAMING_SETTINGS)
        box.addView(tiles)

        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, px(8), 0, px(4))
        }
        fun verticalControl(title: String, maxValue: Int, current: Int, change: (Int) -> Unit) {
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            column.addView(TextView(this).apply {
                text = title; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            })
            val amount = TextView(this).apply {
                text = (current.coerceIn(0, maxValue.coerceAtLeast(1)) * 100 / maxValue.coerceAtLeast(1)).toString() + "%"
                setTextColor(0xFFDCEBFF.toInt()); textSize = 11f; gravity = Gravity.CENTER
            }
            column.addView(amount)
            val holder = FrameLayout(this).apply { setPadding(0, px(4), 0, px(4)) }
            val seek = SeekBar(this).apply {
                max = maxValue.coerceAtLeast(1)
                progress = current.coerceIn(0, max)
                rotation = -90f
                progressTintList = ColorStateList.valueOf(0xFFFFD54A.toInt())
                progressBackgroundTintList = ColorStateList.valueOf(0x66FFFFFF)
                thumbTintList = ColorStateList.valueOf(0xFFFFE58A.toInt())
                splitTrack = false
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, value: Int, user: Boolean) {
                        amount.text = (value.coerceIn(0, maxValue.coerceAtLeast(1)) * 100 / maxValue.coerceAtLeast(1)).toString() + "%"
                        if (user) change(value)
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {}
                })
            }
            holder.addView(seek, FrameLayout.LayoutParams(px(172), px(48), Gravity.CENTER))
            column.addView(holder, LinearLayout.LayoutParams(px(76), px(190)))
            controls.addView(column, LinearLayout.LayoutParams(0, -2, 1f))
        }
        val brightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        verticalControl("Brightness", 255, brightness) {
            if (Settings.System.canWrite(this))
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, it.coerceAtLeast(5))
        }
        verticalControl("Volume", audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            audio.getStreamVolume(AudioManager.STREAM_MUSIC)) {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0)
        }
        box.addView(controls)

        box.addView(TextView(this).apply {
            text = "Done"; setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
            setPadding(0, px(12), 0, px(4))
            setOnClickListener { close() }
        }, -1, -2)

        val glass = Glass(this, 32 * dp)
        val base = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF2243B56.toInt(), 0xE60B1426.toInt(), 0xF22B3D55.toInt())
            ).apply {
                cornerRadius = 32 * dp
                setStroke(px(1), 0x99FFFFFF.toInt())
            }
            elevation = px(18).toFloat()
        }
        glass.addView(box)
        base.addView(glass)
        base.alpha = 0f
        base.scaleY = 0.88f
        panel = base
        wm.addView(base, params(px(320), -2).apply { gravity = Gravity.TOP or Gravity.END; x = px(10); y = px(48) })
        base.animate().alpha(1f).scaleY(1f).setDuration(260)
            .setInterpolator(android.view.animation.OvershootInterpolator(0.8f)).start()
    }
}
