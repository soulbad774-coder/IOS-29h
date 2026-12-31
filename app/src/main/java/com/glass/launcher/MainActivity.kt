package com.glass.launcher

import android.animation.ValueAnimator
import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.view.*
import android.view.animation.*
import android.app.ActivityOptions
import android.widget.*

class MainActivity : Activity() {
    private val dp by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * dp).toInt()

    private val prefs by lazy { getSharedPreferences("glass", MODE_PRIVATE) }
    private lateinit var root: FrameLayout
    private lateinit var wall: ImageView
    private lateinit var clock: TextClock
    private lateinit var minuteClock: TextClock
    private lateinit var clockStack: LinearLayout
    private lateinit var date: TextClock
    private lateinit var battery: TextView
    private lateinit var island: TextView
    private lateinit var grid: GridView
    private var apps = listOf<android.content.pm.ResolveInfo>()
    private var allApps = listOf<android.content.pm.ResolveInfo>()
    private var batteryText = ""

    private val colors = listOf(
        intArrayOf(Color.WHITE, 0xFF9AA4B2.toInt(), Color.WHITE),        // silver
        intArrayOf(0xFFFFF1B8.toInt(), 0xFFC9962C.toInt(), 0xFFFFF1B8.toInt()), // gold
        intArrayOf(0xFFCDE9FF.toInt(), 0xFF3D8BFF.toInt(), 0xFFE5F4FF.toInt()), // blue
        intArrayOf(0xFFFFD6E3.toInt(), 0xFFE0567F.toInt(), 0xFFFFE8EF.toInt())) // rose

    private val mediaEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val show = intent.getBooleanExtra("show", false)
            if (show) alert(intent.getStringExtra("text") ?: "♫ Playing", null)
            else if (island.visibility == View.VISIBLE) collapse.run()
        }
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val pct = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    batteryText = (if (charging) "⚡ " else "") + "$pct%"
                    updateBatteryDisplay(pct, charging)
                }
                Intent.ACTION_POWER_CONNECTED -> alert("⚡ Charging $batteryText", if (ControlService.running) null else ToneGenerator.TONE_PROP_ACK)
                Intent.ACTION_POWER_DISCONNECTED -> alert("Unplugged", if (ControlService.running) null else ToneGenerator.TONE_PROP_NACK)
            }
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        Backdrop.level = prefs.getInt("level", 40)

        root = FrameLayout(this)
        wall = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wall, -1, -1)

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), px(48), px(12), px(10)) }
        root.addView(page, -1, -1)

        date = TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"; format24Hour = "EEEE, d MMMM"
            textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        clock = TextClock(this).apply {
            format12Hour = "h"; format24Hour = "HH"
            gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif", Typeface.BOLD); includeFontPadding = false
            setShadowLayer(12f, 0f, 4f, 0x66000000)
            setOnClickListener { GlassFeedback.tap(this@MainActivity, it); save("color", (prefs.getInt("color", 0) + 1) % colors.size); styleClock() }
            setOnLongClickListener { cycleHomeStyle(); true }
        }
        minuteClock = TextClock(this).apply {
            format12Hour = "mm"; format24Hour = "mm"
            gravity = Gravity.CENTER
            includeFontPadding = false
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setTextColor(0xEFFFFFFF.toInt())
            setShadowLayer(12f, 0f, 4f, 0x66000000)
            letterSpacing = -0.035f
        }
        battery = TextView(this).apply {
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            textSize = 13f
            setShadowLayer(5f, 0f, 1f, 0x99000000.toInt())
            setPadding(0, px(2), 0, 0)
            setOnClickListener { startActivity(Intent(this@MainActivity, ChargingActivity::class.java)) }
        }
        // Two-line transparent 3D glass clock: date above, oversized time below.
        val clockPanel = FrameLayout(this).apply { setPadding(px(8), px(2), px(8), px(2)) }
        clockStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        date.apply {
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setShadowLayer(8f, 0f, 2f, 0x99000000.toInt())
        }
        clock.apply {
            textSize = 88f
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setTextColor(0xEFFFFFFF.toInt())
            setShadowLayer(14f, 0f, 4f, 0x77000000)
            letterSpacing = -0.035f
        }
        clockStack.addView(date, LinearLayout.LayoutParams(-1, -2))
        clockStack.addView(clock, LinearLayout.LayoutParams(-1, px(92)))
        clockStack.addView(minuteClock, LinearLayout.LayoutParams(-1, px(92)).apply {
            topMargin = px(-15)
        })
        clockPanel.addView(clockStack, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        page.addView(clockPanel, LinearLayout.LayoutParams(-1, px(214)).apply {
            bottomMargin = px(0)
        })
        page.addView(battery, -1, -2)

        val defaultLauncher = Glass(this, 18 * dp)
        val defaultAction = TextView(this).apply {
            text = "Set as default launcher"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(px(16), px(12), px(16), px(12))
            setOnClickListener {
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Press Home, select Glass Launcher, then tap Always", Toast.LENGTH_LONG).show()
                }
            }
        }
        defaultLauncher.addView(defaultAction, -1, -2)
        defaultLauncher.visibility = View.GONE
        page.addView(defaultLauncher, LinearLayout.LayoutParams(-1, -2))

        grid = GridView(this).apply {
            numColumns = 4; verticalSpacing = px(16); selector = GradientDrawable()
            isVerticalScrollBarEnabled = false
            setOnScrollListener(object : AbsListView.OnScrollListener {
                override fun onScrollStateChanged(v: AbsListView, state: Int) {}
                override fun onScroll(v: AbsListView, a: Int, b: Int, c: Int) = redraw(v)
            })
        }
        // Minimal home: two rows of apps, with a compact icon dock below.
        grid.numColumns = 4
        grid.verticalSpacing = px(14)
        val homeApps = FrameLayout(this).apply {
            setPadding(px(2), px(8), px(2), px(8))
        }
        homeApps.addView(grid, FrameLayout.LayoutParams(-1, -1))
        page.addView(homeApps, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = px(8); bottomMargin = px(8)
        })

        val dock = Glass(this, 28 * dp, 112).apply {
            setPadding(px(7), px(5), px(7), px(5))
        }
        val dockRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun dockItem(title: String, symbol: String, target: Intent?, action: () -> Unit = {}) {
            val resolved = target?.let { packageManager.resolveActivity(it, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY) }
            val icon = try { resolved?.loadIcon(packageManager) } catch (_: Exception) { null }
            val tile = Glass(this, 17 * dp, 118).apply {
                isClickable = true
                isFocusable = true
                setPadding(px(4), px(4), px(4), px(4))
                setOnClickListener {
                    GlassFeedback.tap(this@MainActivity, it)
                    if (target != null && resolved != null) {
                        try { startActivity(target) } catch (_: Exception) { action() }
                    } else action()
                }
            }
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            content.contentDescription = title
            content.addView(ImageView(this).apply {
                if (icon != null) setImageDrawable(icon)
                else {
                    setImageDrawable(android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(0x55FFFFFF)
                        setStroke(px(1), 0xCCFFFFFF.toInt())
                    })
                    contentDescription = symbol
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, px(34), px(34))
            tile.contentDescription = title
            tile.addView(content, FrameLayout.LayoutParams(-1, -1))
            dockRow.addView(tile, LinearLayout.LayoutParams(0, px(48), 1f).apply {
                setMargins(px(3), 0, px(3), 0)
            })
        }
        dockItem("Phone", "☎", Intent(Intent.ACTION_DIAL))
        dockItem("Messages", "✉", Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
        dockItem("Camera", "◎", Intent("android.media.action.IMAGE_CAPTURE"))
        dockItem("Browser", "◎", Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")))
        dockItem("Apps", "▦", null) { openAppDrawer() }
        dock.addView(dockRow, FrameLayout.LayoutParams(-1, -2))
        page.addView(dock, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = px(4)
        })

        island = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER; maxLines = 1
            background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = 40 * dp; setStroke(2, 0x44FFFFFF) }
            setOnClickListener { alert("Battery $batteryText", null) }
        }
        root.addView(island, FrameLayout.LayoutParams(px(120), px(34), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = px(30) })
        island.visibility = View.GONE

        setContentView(root)
        styleClock()
        root.post { loadWallpaper() }

        val f = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        f.addAction(Intent.ACTION_POWER_CONNECTED); f.addAction(Intent.ACTION_POWER_DISCONNECTED)
        registerReceiver(power, f)
        val mediaFilter = IntentFilter("com.glass.launcher.MEDIA_ISLAND")
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(mediaEvents, mediaFilter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(mediaEvents, mediaFilter)
    }

    /** Asks for one missing permission per tap, then starts the service. */
    private fun enableControls() {
        val me = Uri.parse("package:$packageName")
        val s = android.provider.Settings.System.canWrite(this)
        when {
            !android.provider.Settings.canDrawOverlays(this) ->
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me))
            !s -> startActivity(Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, me))
            else -> {
                startForegroundService(Intent(this, ControlService::class.java))
                island.visibility = View.GONE
                Toast.makeText(this, "Controls on", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Opens Android's explicit accessibility consent screen for physical volume-key filtering. */
    private fun enableVolumeKeys() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Enable Glass Volume Controls")
            .setMessage("To show the liquid-glass slider when you press the physical volume buttons, enable Glass Volume Controls in Accessibility settings. Android will ask you to approve this service.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Open settings") { _, _ ->
                startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .show()
    }

    override fun onDestroy() { unregisterReceiver(power); unregisterReceiver(mediaEvents); super.onDestroy() }

    override fun onResume() {
        super.onResume()
        island.visibility = View.GONE
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        allApps = packageManager.queryIntentActivities(q, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        apps = allApps.take(8)
        grid.adapter = Apps()
        // Staggered spring-like entrance for the app drawer grid.
        val entrance = AnimationSet(true).apply {
            addAnimation(AlphaAnimation(0f, 1f).apply { duration = 260 })
            addAnimation(ScaleAnimation(.88f, 1f, .88f, 1f,
                Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f).apply { duration = 360 })
            interpolator = OvershootInterpolator(0.7f)
        }
        grid.layoutAnimation = GridLayoutAnimationController(entrance, .055f, .9f)
        grid.scheduleLayoutAnimation()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}

    /** Full-screen app drawer; the home page remains a small curated grid. */
    private fun openAppDrawer(initialQuery: String = "") {
        val dialog = android.app.Dialog(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(38), px(16), px(18))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xE9162031.toInt())
                cornerRadius = px(30).toFloat()
                setStroke(px(1), 0x88FFFFFF.toInt())
            }
        }
        val heading = TextView(this).apply {
            text = "Applications"
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            setPadding(px(4), 0, 0, px(12))
        }
        val field = EditText(this).apply {
            hint = "Search apps"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(0x99FFFFFF.toInt())
            setPadding(px(14), px(10), px(14), px(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0x33FFFFFF); cornerRadius = px(18).toFloat()
                setStroke(px(1), 0x55FFFFFF)
            }
        }
        val list = GridView(this).apply {
            numColumns = 4
            verticalSpacing = px(16)
            horizontalSpacing = px(4)
            isVerticalScrollBarEnabled = false
            selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        }
        val close = TextView(this).apply {
            text = "Swipe down or tap here to close"
            textSize = 12f; gravity = Gravity.CENTER
            setTextColor(0xCCFFFFFF.toInt())
            setPadding(0, px(10), 0, px(4))
            setOnClickListener { dialog.dismiss() }
        }
        page.addView(heading, -1, -2)
        page.addView(field, -1, px(48))
        page.addView(list, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = px(12) })
        page.addView(close, -1, -2)
        dialog.setContentView(page)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        dialog.window?.setLayout(-1, -1)
        apps = allApps
        list.adapter = Apps()
        fun filter(query: String) {
            val q = query.trim().lowercase()
            apps = if (q.isEmpty()) allApps else allApps.filter {
                it.loadLabel(packageManager).toString().lowercase().contains(q)
            }
            list.adapter = Apps()
        }
        field.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = filter(s?.toString().orEmpty())
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        field.setText(initialQuery)
        dialog.setOnDismissListener {
            apps = allApps.take(8)
            grid.adapter = Apps()
        }
    }

    /** Search opens the app drawer directly, not a tiny home-screen grid. */
    private fun openAppSearch() {
        openAppDrawer()
    }

    private fun save(k: String, v: Int) = prefs.edit().putInt(k, v).apply()

    private fun redraw(v: View) {
        v.invalidate()
        if (v is ViewGroup) for (i in 0 until v.childCount) redraw(v.getChildAt(i))
    }

    private val homeStyles = arrayOf("Classic", "Minimal", "Big Clock", "Glass Widgets", "Compact", "Spacious", "Focus", "Neon")

    /** Long-press the clock to cycle through eight saved home-screen layouts. */
    private fun cycleHomeStyle() {
        val next = (prefs.getInt("homeStyle", 0) + 1) % homeStyles.size
        prefs.edit().putInt("homeStyle", next).apply()
        applyHomeStyle()
        Toast.makeText(this, "Home style: " + homeStyles[next], Toast.LENGTH_SHORT).show()
    }

    private fun applyHomeStyle() {
        val style = prefs.getInt("homeStyle", 0).coerceIn(0, homeStyles.lastIndex)
        val columns = intArrayOf(4, 5, 3, 4, 5, 3, 4, 4)[style]
        val sizes = floatArrayOf(106f, 82f, 132f, 96f, 88f, 112f, 94f, 108f)
        grid.numColumns = columns
        grid.verticalSpacing = px(intArrayOf(16, 8, 22, 18, 6, 26, 14, 18)[style])
        val twoLines = prefs.getBoolean("twoLines", true)
        date.visibility = if (twoLines && style != 1 && style != 6) View.VISIBLE else View.GONE
        battery.visibility = if (style == 1 || style == 4) View.GONE else View.VISIBLE
        val clockSize = (sizes[style] + intArrayOf(0, -12, 0, 12)[prefs.getInt("clockSize", 0).coerceIn(0, 3)]).coerceIn(48f, 150f)
        clock.textSize = clockSize
        val fonts = arrayOf("sans-serif-thin", "sans-serif", "serif", "monospace")
        clock.typeface = Typeface.create(fonts[prefs.getInt("clockFont", 0).coerceIn(0, fonts.lastIndex)], Typeface.NORMAL)
        val align = when (prefs.getInt("clockAlign", 0).mod(3)) { 1 -> Gravity.START; 2 -> Gravity.END; else -> Gravity.CENTER }
        clock.gravity = align; date.gravity = align; clockStack.gravity = align
        clock.format12Hour = if (prefs.getBoolean("twentyFour", false)) "HH" else "h"
        clock.format24Hour = "HH"
        minuteClock.textSize = clockSize
        minuteClock.typeface = clock.typeface
        minuteClock.gravity = align
        val clockGradient = LinearGradient(0f, 0f, 0f, clockSize * resources.displayMetrics.scaledDensity,
            colors[(prefs.getInt("color", 0) + style) % colors.size], null, Shader.TileMode.MIRROR)
        clock.paint.shader = clockGradient
        minuteClock.paint.shader = clockGradient
        clock.invalidate()
        minuteClock.invalidate()
        grid.requestLayout()
    }

    private fun styleClock() { applyHomeStyle() }

    private fun openClockSettings() = openReferenceSettings("Clock")

    private fun openGlassSettings() = openReferenceSettings("Glass")

    /** Full-screen translucent settings sheet inspired by the supplied reference video. */
    private fun openReferenceSettings(initial: String) {
        val dialog = android.app.Dialog(this)
        val root = FrameLayout(this).apply { setBackgroundColor(0x88040A14.toInt()) }
        val panel = Glass(this, 34 * dp).apply {
            setPadding(px(16), px(18), px(16), px(14))
            background = GradientDrawable().apply {
                setColor(0xD91B2A40.toInt())
                cornerRadius = 34 * dp
                setStroke(px(1), 0x99FFFFFF.toInt())
            }
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Settings"
            setTextColor(Color.WHITE); textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "×"; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setOnClickListener { dialog.dismiss() }
        }, px(44), px(44))
        layout.addView(header)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, px(12), 0, px(12))
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var selected = initial
        fun renderTab(tab: String) {
            selected = tab
            tabs.removeAllViews()
            listOf("Clock", "Glass", "Sound").forEach { name ->
                val chip = TextView(this).apply {
                    text = name; textSize = 13f; gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    background = GradientDrawable().apply {
                        setColor(if (selected == name) 0xAAE5B74A.toInt() else 0x335FFFFF.toInt())
                        cornerRadius = 24 * dp
                        setStroke(px(1), 0x66FFFFFF)
                    }
                    setPadding(px(10), px(10), px(10), px(10))
                    setOnClickListener { renderTab(name) }
                }
                tabs.addView(chip, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(px(4), 0, px(4), 0)
                })
            }
            content.removeAllViews()
            fun action(title: String, value: String, click: () -> Unit) {
                val card = Glass(this, 18 * dp).apply {
                    setPadding(px(14), px(10), px(14), px(10))
                    isClickable = true
                    setOnClickListener { click() }
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(TextView(this).apply {
                    text = title; textSize = 14f; setTextColor(Color.WHITE)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextView(this).apply {
                    text = value; textSize = 12f; setTextColor(0xFFFFE6A1.toInt())
                    gravity = Gravity.END
                })
                card.addView(row, FrameLayout.LayoutParams(-1, -1))
                content.addView(card, LinearLayout.LayoutParams(-1, px(58)).apply {
                    bottomMargin = px(8)
                })
            }
            when (tab) {
                "Clock" -> {
                    val fonts = arrayOf("Bold", "Thin", "Serif", "Mono")
                    val colours = arrayOf("Silver", "Gold", "Blue", "Rose")
                    val sizes = arrayOf("Compact", "Default", "Large", "Extra large")
                    val aligns = arrayOf("Center", "Left", "Right")
                    action("Time and date", "Style") { prefs.edit().putBoolean("twoLines", !prefs.getBoolean("twoLines", true)).apply(); applyHomeStyle(); renderTab(tab) }
                    action("Colour", colours[prefs.getInt("color", 0).coerceIn(0, 3)]) { save("color", (prefs.getInt("color", 0) + 1) % 4); applyHomeStyle(); renderTab(tab) }
                    action("Font", fonts[prefs.getInt("clockFont", 0).coerceIn(0, 3)]) { prefs.edit().putInt("clockFont", (prefs.getInt("clockFont", 0) + 1) % 4).apply(); applyHomeStyle(); renderTab(tab) }
                    action("Clock size", sizes[prefs.getInt("clockSize", 0).coerceIn(0, 3)]) { prefs.edit().putInt("clockSize", (prefs.getInt("clockSize", 0) + 1) % 4).apply(); applyHomeStyle(); renderTab(tab) }
                    action("Alignment", aligns[prefs.getInt("clockAlign", 0).mod(3)]) { prefs.edit().putInt("clockAlign", (prefs.getInt("clockAlign", 0) + 1) % 3).apply(); applyHomeStyle(); renderTab(tab) }
                    action("24-hour time", if (prefs.getBoolean("twentyFour", false)) "On" else "Off") { prefs.edit().putBoolean("twentyFour", !prefs.getBoolean("twentyFour", false)).apply(); applyHomeStyle(); renderTab(tab) }
                    action("Battery beside the date", if (prefs.getBoolean("batteryFill", true)) "On" else "Off") { prefs.edit().putBoolean("batteryFill", !prefs.getBoolean("batteryFill", true)).apply(); renderTab(tab) }
                }
                "Glass" -> {
                    val levels = intArrayOf(0, 25, 50, 75, 100)
                    val names = arrayOf("Crystal clear", "Clear", "Balanced", "Frosted", "Heavy frosted")
                    val selectedLevel = levels.indices.minByOrNull { kotlin.math.abs(levels[it] - prefs.getInt("level", 40)) } ?: 2
                    action("Glass opacity", names[selectedLevel]) {
                        val next = (selectedLevel + 1) % levels.size
                        Backdrop.level = levels[next]; save("level", levels[next]); redraw(this@MainActivity.root); renderTab(tab)
                    }
                    action("Home wallpaper", "Choose image") {
                        dialog.dismiss()
                        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1)
                    }
                    action("Lock screen wallpaper", "Choose image") {
                        dialog.dismiss()
                        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 2)
                    }
                    action("Eight home styles", homeStyles[prefs.getInt("homeStyle", 0).coerceIn(0, homeStyles.lastIndex)]) {
                        cycleHomeStyle(); renderTab(tab)
                    }
                }
                else -> {
                    action("Tap tune", if (prefs.getBoolean("tapTune", false)) "On" else "Off") {
                        prefs.edit().putBoolean("tapTune", !prefs.getBoolean("tapTune", false)).apply(); renderTab(tab)
                    }
                    action("Vibration", arrayOf("Off", "Light", "Medium", "Strong")[prefs.getInt("vibration", 1).coerceIn(0, 3)]) {
                        prefs.edit().putInt("vibration", (prefs.getInt("vibration", 1) + 1) % 4).apply(); renderTab(tab)
                    }
                    action("Glass volume controls", "Accessibility") { dialog.dismiss(); enableVolumeKeys() }
                    action("Control Center", if (ControlService.running) "Running" else "Enable") { dialog.dismiss(); enableControls() }
                }
            }
        }
        layout.addView(tabs)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(-1, -2))
        }
        layout.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(layout, FrameLayout.LayoutParams(-1, -1))
        root.addView(panel, FrameLayout.LayoutParams(-1, -1).apply {
            setMargins(px(10), px(34), px(10), px(24))
        })
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setLayout(-1, -1)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = .35f }
        }
        renderTab(initial)
        dialog.show()
        dialog.window?.setLayout(-1, -1)
    }

    private fun updateBatteryDisplay(pct: Int, charging: Boolean) {
        val fill = if (prefs.getBoolean("batteryFill", true)) {
            val blocks = (pct.coerceIn(0, 100) / 10).coerceIn(0, 10)
            "  " + "━".repeat(blocks) + "╌".repeat(10 - blocks) + "  "
        } else "  "
        battery.text = (if (charging) "⚡ " else "") + fill + "$pct%"
    }

    private fun alert(msg: String, tone: Int?) {
        island.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (tone != null) {
            val t = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            t.startTone(tone, 250)
            island.postDelayed({ t.release() }, 500)
        }
        island.text = msg
        island.visibility = View.VISIBLE
        island.alpha = 0f
        island.scaleY = 0.82f
        island.animate().alpha(1f).scaleY(1f).setDuration(220).start()
        resize(px(280))
        island.removeCallbacks(collapse)
        island.postDelayed(collapse, 2500)
    }

    private val collapse = Runnable {
        island.animate().alpha(0f).scaleY(0.82f).setDuration(180).withEndAction {
            island.visibility = View.GONE
            island.text = ""
            island.alpha = 1f
            island.scaleY = 1f
            resize(px(120))
        }.start()
    }

    private fun resize(to: Int) = ValueAnimator.ofInt(island.width, to).apply {
        duration = 350
        interpolator = android.view.animation.OvershootInterpolator()
        addUpdateListener { island.layoutParams = island.layoutParams.apply { width = it.animatedValue as Int } }
        start()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (res != RESULT_OK) return
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        when (req) {
            1 -> {
                prefs.edit().putString("wall", uri.toString()).apply()
                root.post { loadWallpaper() }
            }
            2 -> {
                prefs.edit().putString("lockWall", uri.toString()).apply()
                Toast.makeText(this, "Lock wallpaper saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadWallpaper() {
        val w = root.width
        val h = root.height
        if (w == 0 || h == 0) return
        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(full)
        val src = try {
            prefs.getString("wall", null)?.let { s ->
                val o = BitmapFactory.Options().apply { inSampleSize = 2 }
                contentResolver.openInputStream(Uri.parse(s))?.use { BitmapFactory.decodeStream(it, null, o) }
            }
        } catch (e: Exception) { null }
        if (src != null) {
            val k = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
            val dx = (w - src.width * k) / 2
            val dy = (h - src.height * k) / 2
            c.drawBitmap(src, null, RectF(dx, dy, dx + src.width * k, dy + src.height * k), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawPaint(Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(0xFF1B2A4A.toInt(), 0xFFB4532A.toInt(), 0xFFF2A93B.toInt()), null, Shader.TileMode.CLAMP)
            })
        }
        wall.setImageBitmap(full)
        val half = Bitmap.createScaledBitmap(full, w / 8, h / 8, true)
        val tiny = Bitmap.createScaledBitmap(half, w / 28, h / 28, true)
        Backdrop.blurred = Bitmap.createScaledBitmap(tiny, w / 6, h / 6, true)
        redraw(root)
    }

    private inner class Apps : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(i: Int) = apps[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val app = apps[i]
            val cell = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            val tile = Glass(this@MainActivity, 19 * dp, 142).apply {
                setPadding(px(4), px(4), px(4), px(4))
            }
            tile.addView(ImageView(this@MainActivity).apply {
                setImageDrawable(app.loadIcon(packageManager))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(px(50), px(50), Gravity.CENTER))
            cell.addView(tile, px(68), px(68))
            cell.addView(TextView(this@MainActivity).apply {
                text = app.loadLabel(packageManager); textSize = 11f; maxLines = 1
                setTextColor(Color.WHITE); gravity = Gravity.CENTER; setShadowLayer(6f, 0f, 1f, Color.BLACK)
            }, -1, -2)
            cell.setOnClickListener { tapped ->
                tapped.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                tapped.animate().scaleX(.91f).scaleY(.91f).setDuration(75).withEndAction {
                    tapped.animate().scaleX(1f).scaleY(1f)
                        .setInterpolator(OvershootInterpolator(2.2f)).setDuration(190).start()
                }.start()
                val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(app.activityInfo.packageName, app.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    val options = ActivityOptions.makeScaleUpAnimation(
                        tapped, 0, 0, tapped.width.coerceAtLeast(1), tapped.height.coerceAtLeast(1))
                    startActivity(launch, options.toBundle())
                } catch (_: Exception) {
                    startActivity(launch)
                }
            }
            return cell
        }
    }
}
