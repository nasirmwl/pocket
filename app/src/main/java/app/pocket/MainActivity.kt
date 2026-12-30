package app.pocket

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private val bg = Executors.newSingleThreadExecutor()
    private lateinit var store: AppStore

    private lateinit var root: FrameLayout
    private lateinit var clock: TextView
    private lateinit var day: TextView
    private lateinit var date: TextView
    private lateinit var batt: TextView
    private lateinit var tasks: TextView
    private lateinit var playing: TextView
    private lateinit var vpn: TextView
    private lateinit var vpnIcon: SwitchIcon
    private val vpnNets = mutableSetOf<android.net.Network>()
    private val vpnCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: android.net.Network) { synchronized(vpnNets) { vpnNets += n }; main.post { showVpn() } }
        override fun onLost(n: android.net.Network) { synchronized(vpnNets) { vpnNets -= n }; main.post { showVpn() } }
    }
    private var playingRule: View? = null
    private val musicListener: () -> Unit = { showPlaying() }
    private lateinit var panel: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var results: LinearLayout
    private lateinit var input: EditText
    private lateinit var line: View
    private var imeVisible = false
    private var shown: List<Item> = emptyList()
    private var searchOpen = false
    private var battery = ""
    private lateinit var battIcon: BatteryIcon
    private val tasksUri = Uri.parse("content://app.taskpocket.counts")
    private val tasksObserver = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = loadTasks()
    }

    private val clockFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val dayFmt = SimpleDateFormat("EEEE", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("d MMMM", Locale.getDefault())
    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            clock.text = clockFmt.format(now)
            day.text = dayFmt.format(now).lowercase()
            date.text = dateFmt.format(now).lowercase()
            batt.text = battery
            main.postDelayed(this, 1000 - System.currentTimeMillis() % 1000)
        }
    }
    private val batteryRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = readBattery(i)
    }
    private val packagesRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = reloadApps()
    }

    // ---------- lifecycle ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AppStore(this)
        buildUi()
        reloadApps()
        // live VPN status (any app's VPN: strongSwan, Proton…)
        getSystemService(android.net.ConnectivityManager::class.java).registerNetworkCallback(
            android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN)
                .removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), vpnCallback)
        registerReceiver(packagesRx, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED); addDataScheme("package")
        })
    }

    override fun onResume() {
        super.onResume()
        Music.listen(musicListener); showPlaying()
        loadTasks()
        pokeTaskPocket()
        hideStatusBar()
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { readBattery(it) }
        registerReceiver(batteryRx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        main.removeCallbacks(tick); main.post(tick)
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(tick)
        unregisterReceiver(batteryRx)
        Music.unlisten(musicListener)
    }

    override fun onDestroy() {
        unregisterReceiver(packagesRx)
        runCatching { getSystemService(android.net.ConnectivityManager::class.java).unregisterNetworkCallback(vpnCallback) }
        super.onDestroy()
    }

    /** Home pressed while we're in front: back to the calm empty screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        closeSearch()
    }

    @Deprecated("Back closes search; otherwise does nothing on the home screen.")
    override fun onBackPressed() { if (searchOpen) closeSearch() }

    // ---------- UI ----------

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun buildUi() {
        window.setDecorFitsSystemWindowsCompat()
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), 0)
            gravity = Gravity.CENTER_HORIZONTAL   // clock block centered on the screen
        }
        clock = TextView(this).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 60f); setTextColor(Color.WHITE); typeface = Typeface.MONOSPACE; includeFontPadding = false }
        fun infoRow() = TextView(this).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f); setTextColor(GREY); typeface = Typeface.MONOSPACE; setPadding(0, dp(6), 0, dp(6)) }
        day = infoRow(); date = infoRow()
        // battery, tasks and VPN switch: icon + number on one line
        fun iconItem() = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f); setTextColor(GREY); typeface = Typeface.MONOSPACE
            setPadding(dp(9), dp(10), dp(9), dp(6)); compoundDrawablePadding = dp(9)
        }
        batt = iconItem(); tasks = iconItem().apply { visibility = View.GONE; setOnClickListener { openTaskPocket() } }
        battIcon = BatteryIcon(GREY, dp(1).toFloat() * 1.6f)
        // every icon is exactly as tall as the digits
        val h = digitHeight(batt)
        setIcon(batt, battIcon, h * 4 / 7, h)
        setIcon(tasks, TaskIcon(GREY, dp(1).toFloat() * 1.6f), h * 4 / 5, h)
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { readBattery(it) }
        // VPN switch: status from Android, tap connects/disconnects strongSwan, long press opens it
        vpnIcon = SwitchIcon(GREY, Color.WHITE, dp(1).toFloat() * 1.6f, "vpn")
        vpn = iconItem().apply {
            contentDescription = "vpn"; compoundDrawablePadding = 0
            setIcon(this, vpnIcon, h * 9 / 4, h)
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); toggleVpn() }
            setOnLongClickListener { openVpnApp(); true }
            visibility = if (packageManager.getLaunchIntentForPackage(STRONGSWAN) != null) View.VISIBLE else View.GONE
        }
        // edge to edge like the day/date line: battery at the left edge, switch at the right edge, equal gaps between
        batt.setPadding(0, batt.paddingTop, batt.paddingRight, batt.paddingBottom)
        vpn.setPadding(vpn.paddingLeft, vpn.paddingTop, 0, vpn.paddingBottom)
        fun LinearLayout.gap() = addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val icons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; addView(batt); gap(); addView(tasks); gap(); addView(vpn) }
        // equal-width digits + fixed width, so the clock (and everything centered under it) doesn't move each second
        clock.fontFeatureSettings = "tnum"
        clock.minWidth = (0..9).maxOf { d -> clock.paint.measureText("$d$d:$d$d:$d$d").toInt() } + 1
        clock.setOnClickListener { store.gestureApp("clock")?.let { launch(it) } }
        // clock / icons / day / date with very thin lines between; lines are as wide as the clock
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        // now playing: tap = play/pause, long-press = next song; hidden when no music
        playing = infoRow().apply {
            isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = clock.minWidth
            setOnClickListener { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); Music.toggle(this@MainActivity) }
            setOnLongClickListener { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); Music.next(this@MainActivity); true }
        }
        // clock / day / date / now playing / battery + tasks, all centered, thin lines between
        // "tuesday ........ 29 december" on one line
        val dayLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            day.gravity = Gravity.START; date.gravity = Gravity.END
            addView(day, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(date, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        listOf(clock, dayLine, playing, icons).forEachIndexed { n, v ->
            if (n > 0) column.addView(View(this).apply { setBackgroundColor(RULE); if (v === playing) playingRule = this }, LinearLayout.LayoutParams(MATCH_PARENT, 1))
            if (v is TextView && v !== clock) v.gravity = Gravity.CENTER_HORIZONTAL   // now playing
            column.addView(v, LinearLayout.LayoutParams(if (v === clock) WRAP_CONTENT else MATCH_PARENT, WRAP_CONTENT))
        }
        clock.gravity = Gravity.CENTER_HORIZONTAL
        showPlaying()
        clock.setPadding(0, 0, 0, dp(6))
        status.addView(column, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        root.addView(status, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP))

        panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL or Gravity.END }
        scroll = ScrollView(this).apply {
            isFillViewport = true; isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            addView(results, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        input = EditText(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f); setTextColor(Color.WHITE); setHintTextColor(DIM)
            hint = "search"; typeface = Typeface.MONOSPACE; gravity = Gravity.END or Gravity.CENTER_VERTICAL
            isSingleLine = true; background = null; setPadding(dp(24), dp(14), dp(24), dp(14))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) = refresh()
            })
            setOnEditorActionListener { v, id, ev ->
                if (id == EditorInfo.IME_ACTION_GO || ev?.keyCode == KeyEvent.KEYCODE_ENTER) { shown.firstOrNull()?.let { run(it, v) }; true } else false
            }
        }
        input.visibility = View.GONE
        line = View(this).apply { setBackgroundColor(LINE); visibility = View.GONE }
        panel.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        panel.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, 1))
        panel.addView(input, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(panel, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { topMargin = dp(110) })
        // the list always starts right under the clock + date, whatever their size
        status.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val lp = panel.layoutParams as FrameLayout.LayoutParams
            if (lp.topMargin != bottom - top) {
                lp.topMargin = bottom - top; panel.layoutParams = lp
            }
        }

        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
                v.setPadding(i.left, cameraBottom(insets, i.top), i.right, i.bottom)
                val ime = insets.isVisible(WindowInsets.Type.ime())
                if (imeVisible && !ime && searchOpen) main.post { closeSearch() }
                imeVisible = ime
            } else {
                @Suppress("DEPRECATION") v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(root)
    }

    /** Bottom edge of the punch-hole camera (its safe area is taller than the hole), so the clock sits right under it. */
    private fun cameraBottom(insets: WindowInsets, fallback: Int): Int {
        val r = insets.displayCutout?.boundingRectTop ?: return fallback
        if (r.isEmpty || r.width() > r.height()) return fallback   // wide notch: keep the safe area
        return r.centerY() + r.width() / 2 + dp(2)
    }

    /** Hide Android's status bar on our screen (our clock/battery replace it); it peeks in with a swipe from the top edge. */
    @Suppress("DEPRECATION")
    private fun hideStatusBar() {
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.let {
            it.hide(WindowInsets.Type.statusBars())
            it.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()   // e.g. after the notification shade closes
    }

    @Suppress("DEPRECATION")
    private fun android.view.Window.setDecorFitsSystemWindowsCompat() {
        if (Build.VERSION.SDK_INT >= 30) setDecorFitsSystemWindows(false)
        else decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    // ---------- gestures: swipe up = search, swipe down = notifications ----------

    private val gestures by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                val dy = e2.y - (e1?.y ?: e2.y)
                val dx = e2.x - (e1?.x ?: e2.x)
                if (!searchOpen && abs(vx) > 600 && abs(dx) > dp(80) && abs(vx) > abs(vy) * 1.5) {
                    store.gestureApp(if (dx < 0) "left" else "right")?.let { launch(it) }
                    return true
                }
                if (abs(vy) < 600 || abs(dy) < dp(60) || abs(vy) < abs(vx)) return false
                when {
                    !searchOpen && dy < 0 -> openSearch()
                    !searchOpen && dy > 0 -> expandNotifications()
                    searchOpen && dy > 0 -> closeSearch()
                    else -> return false
                }
                return true
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestures.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun openSearch() {
        searchOpen = true
        results.gravity = Gravity.BOTTOM or Gravity.END
        input.visibility = View.VISIBLE; line.visibility = View.VISIBLE
        input.setText("")
        refresh()
        input.requestFocus()
        imm().showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
    }

    fun closeSearch() {
        if (!searchOpen) return
        searchOpen = false
        imm().hideSoftInputFromWindow(input.windowToken, 0)
        input.setText("")
        input.clearFocus()
        input.visibility = View.GONE; line.visibility = View.GONE
        results.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        refresh()   // back to the favorites, which always stay on screen
    }

    private fun imm() = getSystemService(InputMethodManager::class.java)

    @Suppress("WrongConstant")
    private fun expandNotifications() {
        try {
            val sb = getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
        } catch (_: Throwable) {}
    }

    // ---------- results ----------

    private fun refresh() {
        val q = input.text.toString().trim().lowercase()
        shown = if (q.isEmpty()) store.favorites().map { Item.AppItem(it) }
        else {
            val cmds = Search.commands(input.text.toString(), store)
            val apps = if (q.startsWith(">")) emptyList() else Search.apps(q, store)
            // Only one app left (and no command): open it right away, like Olauncher.
            if (cmds.isEmpty() && apps.size == 1) { launch((apps[0] as Item.AppItem).app); return }
            (cmds + apps).ifEmpty { listOf(Search.webFallback(input.text.toString().trim())) }
        }
        render()
    }

    /** Best match goes at the bottom, right next to the keyboard. */
    private fun render() {
        results.removeAllViews()
        for (item in shown.asReversed()) results.addView(row(item))
        scroll.post { scroll.scrollTo(0, results.height) }   // scroll only; fullScroll() would move focus off the search box
    }

    private fun row(item: Item): TextView = TextView(this).apply {
        text = item.text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
        setTextColor(if (item is Item.Action) ACCENT else Color.WHITE)
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        setPadding(dp(24), dp(11), dp(24), dp(11))
        isSingleLine = true
        ellipsize = android.text.TextUtils.TruncateAt.END   // long rows ("⏰ 07:30 · a long message") keep their start
        isFocusable = false   // the search box keeps focus while typing
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        setOnClickListener { run(item, it) }
        if (item is Item.AppItem) {
            setOnLongClickListener { menu(item.app, it); true }
            // very thin dash to the right of each app name
            // placed at the middle of the lower-case letters, not the middle of the line box
            val fm = paint.fontMetrics
            val xh = android.graphics.Rect().also { paint.getTextBounds("x", 0, 1, it) }.height()
            val dy = ((-fm.top - xh / 2f) - (fm.bottom - fm.top) / 2f).toInt()
            val dash = android.graphics.drawable.GradientDrawable().apply { setColor(GREY); setBounds(0, dy, dp(14), dy + 1) }
            setCompoundDrawablesRelative(null, null, dash, null)
            compoundDrawablePadding = dp(10)
        }
    }

    private fun run(item: Item, v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        when (item) {
            is Item.AppItem -> launch(item.app)
            is Item.Action -> item.run(this)
        }
    }

    private fun launch(a: App) {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.pkg, a.cls)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        safeStart(i) { toast("Can't open ${a.name}") }
        bg.execute { store.launched(a) }
        main.postDelayed({ closeSearch() }, 300)
    }

    private fun menu(a: App, anchor: View) {
        PopupMenu(this, anchor, Gravity.END).apply {
            menu.add(if (store.isFavorite(a)) "Remove from favorites" else "Add to favorites").setOnMenuItemClickListener { store.toggleFavorite(a); refresh(); true }
            menu.add("Rename").setOnMenuItemClickListener { rename(a); true }
            menu.add("App info").setOnMenuItemClickListener { safeStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))) {}; true }
            menu.add("Uninstall").setOnMenuItemClickListener { safeStart(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}"))) {}; true }
            menu.add("Hide").setOnMenuItemClickListener { store.hide(a); refresh(); toast("Hidden — type \">hidden\" to unhide"); true }
        }.show()
    }

    private fun showVpn() {
        val on = synchronized(vpnNets) { vpnNets.isNotEmpty() }
        vpnIcon.on = on
    }

    /** One tap on/off. The switch itself only moves when Android reports the VPN up or down. */
    private fun toggleVpn() {
        val profile = getString(R.string.vpn_profile)
        if (profile.isEmpty()) return openVpnApp()
        val on = synchronized(vpnNets) { vpnNets.isNotEmpty() }
        safeStart(Intent("$STRONGSWAN.action." + if (on) "DISCONNECT" else "START_PROFILE")
            .setClassName(STRONGSWAN, "$STRONGSWAN.ui.VpnProfileControlActivity")
            .putExtra("$STRONGSWAN.VPN_PROFILE_UUID", profile)) { openVpnApp() }
    }

    private fun openVpnApp() {
        val i = packageManager.getLaunchIntentForPackage(STRONGSWAN) ?: return
        safeStart(i) { toast("Can't open strongSwan") }
    }

    private fun showPlaying() {
        val t = Music.nowPlaying
        val vis = if (t == null) View.GONE else View.VISIBLE
        playing.visibility = vis; playingRule?.visibility = vis
        playing.text = if (t == null) "" else "${if (Music.playing) "♪" else "❚❚"} ${t.lowercase()}"
    }

    /** "☐ 5 tasks · 2 due" from the TaskPocket app; the row is hidden when TaskPocket isn't installed. */
    private fun loadTasks(): Unit = bg.execute {
        val installed = packageManager.getLaunchIntentForPackage(TASKPOCKET) != null
        var text: String? = null
        if (installed) {
            text = "–"
            try {
                contentResolver.query(tasksUri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val open = c.getInt(0); val due = c.getInt(1)
                        text = "$open" + if (due > 0) " · $due" else ""
                    }
                }
                if (!tasksWatched) { contentResolver.registerContentObserver(tasksUri, false, tasksObserver); tasksWatched = true }
            } catch (_: Exception) {}   // no permission yet, or TaskPocket not opened yet
        }
        main.post {
            val vis = if (text != null) View.VISIBLE else View.GONE
            tasks.visibility = vis
            tasks.text = text ?: ""
        }
    }
    private var tasksWatched = false

    /** Hand an alarm / timer / reminder / task to the optional companion tasks app (signature-protected, like SYNC). */
    fun addToPocket(type: String, at: Long = 0, msg: String = "", text: String = "", done: String) {
        if (packageManager.getLaunchIntentForPackage(TASKPOCKET) == null) { toast("Install the companion tasks app first"); return }
        val i = Intent("app.taskpocket.ADD").setComponent(android.content.ComponentName(TASKPOCKET, "$TASKPOCKET.CommandReceiver"))
            .putExtra("type", type).putExtra("at", at).putExtra("msg", msg).putExtra("text", text)
        if (runCatching { sendBroadcast(i) }.isSuccess) { toast(done); closeSearch() } else toast("Couldn't reach the companion tasks app")
    }

    /** Optional companion app: ask it to sync in the background (at most once a minute). Does nothing if it is not installed. */
    private var lastPoke = 0L
    private fun pokeTaskPocket() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastPoke < 60_000) return
        lastPoke = now
        runCatching { sendBroadcast(Intent("app.taskpocket.SYNC").setComponent(android.content.ComponentName(TASKPOCKET, "$TASKPOCKET.SyncReceiver"))) }
    }

    private fun digitBounds(t: TextView) = android.graphics.Rect().also { t.paint.getTextBounds("0", 0, 1, it) }
    private fun digitHeight(t: TextView) = digitBounds(t).height()

    /** Icon left of the number, vertically centered on the digits (not on the taller line box). */
    private fun setIcon(t: TextView, icon: android.graphics.drawable.Drawable, w: Int, h: Int) {
        icon.setBounds(0, 0, w, h)
        t.setCompoundDrawablesRelative(icon, null, null, null)
        // TextView centers the icon in its box; shift it to the digits' real position once that is known
        t.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val box = (t.paddingTop + t.height - t.paddingBottom) / 2f
            val shift = Math.round(t.baseline + digitBounds(t).exactCenterY() - box)
            if (icon.bounds.top != shift) { icon.setBounds(0, shift, w, shift + h); t.invalidate() }
        }
    }

    private fun openTaskPocket() {
        val i = packageManager.getLaunchIntentForPackage(TASKPOCKET) ?: return
        tasks.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        safeStart(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) { toast("Can't open TaskPocket") }
    }

    private fun rename(a: App) {
        val field = EditText(this).apply { setText(a.name); setSelection(text.length); isSingleLine = true; hint = a.label }
        android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Rename ${a.label}").setView(field)
            .setPositiveButton("Save") { _, _ -> bg.execute { store.setAlias(a, field.text.toString()); main.post { refresh() } } }
            .setNeutralButton("Real name") { _, _ -> bg.execute { store.setAlias(a, ""); main.post { refresh() } } }
            .setNegativeButton("Cancel", null).show()
    }

    private fun reloadApps() = bg.execute { store.load(); main.post { refresh() } }

    private fun readBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        battery = if (level >= 0) "${level * 100 / scale}%" else ""
        if (level >= 0 && ::battIcon.isInitialized) {
            battIcon.percent = level * 100 / scale
            // full or paused by the phone (plugged but not charging): no animation
            battIcon.charging = plugged && i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
        }
    }

    // ---------- helpers used by commands ----------

    fun safeStart(i: Intent, orElse: () -> Unit) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { orElse() }
    }
    fun open(url: String) = safeStart(Intent(Intent.ACTION_VIEW, Uri.parse(url))) { toast("No app for $url") }
    fun copy(s: String) { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("pocket", s)); toast("Copied $s") }
    fun unhide(a: App) { store.unhide(a); refresh() }
    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private var torchOn = false
    fun toggleTorch() {
        val cm = getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } ?: return toast("No flashlight")
        torchOn = !torchOn
        try { cm.setTorchMode(id, torchOn) } catch (_: Exception) { toast("Flashlight busy") }
    }

    companion object {
        val GREY = Color.rgb(0x8a, 0x8a, 0x8a)
        val DIM = Color.rgb(0x4a, 0x4a, 0x4a)
        val LINE = Color.rgb(0x22, 0x22, 0x22)
        const val TASKPOCKET = "app.taskpocket"
        const val STRONGSWAN = "org.strongswan.android"
        val RULE = Color.rgb(0x3a, 0x3a, 0x3a)   // thin lines under the clock
        val ACCENT = Color.rgb(0x9a, 0xa5, 0xb1)
    }
}
