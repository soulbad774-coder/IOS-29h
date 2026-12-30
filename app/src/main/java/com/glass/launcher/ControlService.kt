package com.glass.launcher

import android.app.*
import android.content.*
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
                background = GradientDrawable().apply { setColor(0x99FFFFFF.toInt()); cornerRadius = 10 * dp }
                setOnClickListener { open() }
            }
            island = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER; maxLines = 1
                background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = 40 * dp; setStroke(2, 0x44FFFFFF) }
                setOnClickListener { show("Battery " + battery()) }
            }
            wm.addView(island, params(px(110), px(28)).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL })
            wm.addView(handle, params(px(60), px(14)).apply { gravity = Gravity.TOP or Gravity.END; x = px(8) })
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
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(16), px(16), px(16)) }
        val row = LinearLayout(this)
        fun button(name: String, action: String) = row.addView(label(name).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(0x553D8BFF); cornerRadius = 20 * dp }
            setOnClickListener { close(); startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }, LinearLayout.LayoutParams(0, px(56), 1f).apply { setMargins(px(4), 0, px(4), 0) })
        val q = Build.VERSION.SDK_INT >= 29
        button("Wi-Fi", if (q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)
        button("Data", if (q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_DATA_ROAMING_SETTINGS)
        box.addView(row)

        box.addView(label("Brightness"))
        val bright = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        box.addView(slider(255, bright) {
            if (Settings.System.canWrite(this)) Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, maxOf(it, 5))
        })
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        box.addView(label("Volume"))
        box.addView(slider(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), audio.getStreamVolume(AudioManager.STREAM_MUSIC)) {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0)
        })
        box.addView(label("Close").apply { gravity = Gravity.CENTER; setOnClickListener { close() } }, -1, -2)

        val glass = Glass(this, 32 * dp)
        // dark base keeps text readable over other apps
        val base = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(0xCC14203A.toInt()); cornerRadius = 32 * dp }
        }
        glass.addView(box)
        base.addView(glass)
        panel = base
        wm.addView(base, params(px(320), -2).apply { gravity = Gravity.CENTER })
    }
}
