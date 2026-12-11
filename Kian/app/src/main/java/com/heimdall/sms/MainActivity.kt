package com.heimdall.sms

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.PopupMenu
import android.widget.EditText
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class HeaderAdapter(val v: View) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    override fun onCreateViewHolder(p: ViewGroup, t: Int) = object : RecyclerView.ViewHolder(v) {}
    override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {}
    override fun getItemCount() = 1
}

class RowAdapter(val onClick: (Msg) -> Unit, val onLong: (Msg) -> Unit, val onSelection: (Msg, Boolean) -> Unit, val onMenu: (View, Msg) -> Unit) : RecyclerView.Adapter<RowAdapter.VH>() {
    var items: List<Msg> = emptyList()
    var mode = 0
    var selectedIds: Set<Long> = emptySet()
    var selectionMode: Boolean = false
    private fun key(m: Msg) = if (mode == 0 || mode == 1) m.thread else m.id
    class VH(val v: LinearLayout, val av: Avatar, val name: TextView, val body: TextView,
             val time: TextView, val date: TextView, val badge: TextView, val check: CheckBox, val menu: TextView,
             val dot: View) : RecyclerView.ViewHolder(v) {
        var blinkOn = false
        fun setBlink(on: Boolean) { blinkOn = on; restart() }
        private var dotAnim: android.animation.ObjectAnimator? = null
        fun restart() {
            dotAnim?.cancel(); dotAnim = null; dot.scaleX = 1f; dot.scaleY = 1f
            if (blinkOn) {
                dotAnim = android.animation.ObjectAnimator.ofPropertyValuesHolder(dot,
                    android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, 1.1f),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, 1.1f)).apply {
                    duration = 1500; repeatMode = android.animation.ValueAnimator.REVERSE
                    repeatCount = android.animation.ValueAnimator.INFINITE; start()
                }
            }
        }
        fun stop() { dotAnim?.cancel(); dotAnim = null; dot.scaleX = 1f; dot.scaleY = 1f }
    }

    override fun onViewAttachedToWindow(h: VH) { super.onViewAttachedToWindow(h); h.restart() }
    override fun onViewDetachedFromWindow(h: VH) { super.onViewDetachedFromWindow(h); h.stop() }

    private fun pill(c: android.content.Context, size: Float, color: Int, bold: Boolean, fill: Int, stroke: Int) =
        tv(c, "", size, color, bold).apply {
            background = bg(fill, 12, stroke); setPadding(dp(10), dp(3), dp(10), dp(3)); gravity = Gravity.CENTER
        }

    override fun onCreateViewHolder(p: ViewGroup, t: Int): VH {
        val c = p.context
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(M, W)
            background = android.graphics.drawable.ColorDrawable(C.SURF)
            foreground = android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(tint(C.AMBER, 28)), null,
                android.graphics.drawable.ColorDrawable(C.SURF))
        }
        val row = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(10), dp(12), dp(10)) }
        val av = Avatar(c).apply { layoutParams = FrameLayout.LayoutParams(dp(48), dp(48)) }
        val dot = View(c).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(C.GREEN); setStroke(dp(2), C.SURF) }
            layoutParams = FrameLayout.LayoutParams(dp(10), dp(10), Gravity.BOTTOM or Gravity.END)
            visibility = View.GONE
        }
        val avBox = FrameLayout(c).apply { layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)); addView(av); addView(dot) }

        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, W, 1f).apply { marginStart = dp(12); marginEnd = dp(8) }
        }
        val top = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        val name = tv(c, "", 15f, C.TEXT, true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(8) }
        }
        val time = tv(c, "", 11.5f, C.SUB)
        top.addView(name); top.addView(time)
        val bottom = LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(M, W).apply { topMargin = dp(4) }
        }
        val body = tv(c, "", 13f, C.SUB).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(8) }
        }
        val badge = tv(c, "", 10.5f, C.AMBER, true).apply {
            gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
            background = bg(tint(C.AMBER, 18), 9); setPadding(dp(7), dp(2), dp(7), dp(2))
        }
        bottom.addView(body); bottom.addView(badge)
        col.addView(top); col.addView(bottom)

        val right = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val menu = tv(c, "⋮", 20f, C.SUB, true).apply {
            gravity = Gravity.CENTER; minWidth = dp(40); minHeight = dp(44)
            contentDescription = "گزینه‌های پیام"
        }
        val check = CheckBox(c).apply { buttonTintList = ColorStateList.valueOf(C.AMBER) }
        right.addView(menu); right.addView(check)
        row.addView(avBox); row.addView(col); row.addView(right)

        val divider = View(c).apply { setBackgroundColor(C.LINE) }
        root.addView(row)
        root.addView(divider, LinearLayout.LayoutParams(M, dp(1)).apply { marginStart = dp(76) })
        return VH(root, av, name, body, time, TextView(c), badge, check, menu, dot)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, i: Int) {
        val m = items[i]; val n = Names.get(h.v.context, m.addr)
        val unread = m.unread && !m.spam && mode == 0
        h.av.set(m.addr, m.spam)
        h.name.text = ltr(n)
        h.body.text = (if (m.type == 2 && mode == 0) "شما: " else "") + m.body.replace("\n", " ")
        h.body.setTextColor(if (unread) C.TEXT else C.SUB)
        h.body.typeface = if (unread) Fonts.bold else Fonts.reg
        val full = fmtJalaliPretty(m.date)
        h.time.text = when {
            full.startsWith("امروز") -> fmtClock(m.date)
            full.startsWith("دیروز") -> "دیروز"
            else -> full.substringAfter("•").trim()
        }
        h.time.setTextColor(if (unread) C.GREEN else C.SUB)
        h.v.background = if (unread) android.graphics.drawable.ColorDrawable(tint(C.AMBER, 12)) else android.graphics.drawable.ColorDrawable(C.SURF)
        h.dot.visibility = if (unread) View.VISIBLE else View.GONE
        h.setBlink(unread && Prefs(h.v.context).blinkNew)
        val sentGroup = mode == 1 && m.count > 1
        h.badge.visibility = if (m.spam || unread || sentGroup) View.VISIBLE else View.GONE
        when {
            m.spam -> {
                h.badge.text = if (m.count > 1) "مزاحم ${faDigits(m.count.toString())}" else "مزاحم"
                h.badge.setTextColor(C.RED); h.badge.background = bg(tint(C.RED, 24), 10)
            }
            unread -> {
                h.badge.text = if (m.count > 1) "جدید ${faDigits(m.count.toString())}" else "جدید"
                h.badge.setTextColor(C.AMBER); h.badge.background = bg(tint(C.AMBER, 22), 9)
            }
            else -> {
                h.badge.text = faDigits(m.count.toString())
                h.badge.setTextColor(C.SUB); h.badge.background = bg(tint(C.LINE, 120), 10)
            }
        }
        h.check.setOnCheckedChangeListener(null)
        h.check.visibility = if (selectionMode) View.VISIBLE else View.GONE
        h.check.isChecked = key(m) in selectedIds
        h.check.setOnCheckedChangeListener { _, checked -> onSelection(m, checked) }
        h.menu.visibility = if (selectionMode) View.GONE else View.VISIBLE
        h.menu.setOnClickListener { onMenu(it, m) }
        h.v.setOnClickListener { if (selectionMode) onSelection(m, key(m) !in selectedIds) else onClick(m) }
        h.v.setOnLongClickListener { onLong(m); true }
    }
}

open class MainActivity : AppCompatActivity() {
    /** True for the spam screen opened from Settings. */
    open val spamMode: Boolean get() = false
    lateinit var prefs: Prefs
    lateinit var db: SpamDb
    lateinit var ad: RowAdapter
    lateinit var tabs: List<TextView>
    lateinit var banner: TextView
    lateinit var occasionCard: LinearLayout
    lateinit var occasionLabel: TextView
    var occasionDismissed = false
    var unreadCount = 0
    lateinit var navBoxes: List<LinearLayout>
    lateinit var tabIcons: List<NavIcon>
    lateinit var quarantineBadge: TextView
    lateinit var inboxBadge: TextView
    lateinit var spamTitle: TextView
    lateinit var empty: TextView
    var tab = 0
    var applied = -1
    var appliedDark = false
    var all: List<Msg> = emptyList()
    var query = ""
    val selectedIds = linkedSetOf<Long>()
    lateinit var selectionAction: TextView
    val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { refresh() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); themed()
        window.enterTransition = android.transition.Fade().apply { duration = 220 }
        window.exitTransition = android.transition.Fade().apply { duration = 180 }
        prefs = Prefs(this); db = SpamDb(this); applied = prefs.theme; appliedDark = prefs.dark
        ad = RowAdapter({ m ->
            if (m.spam) spamDialog(m) else startActivity(Intent(this, ConversationActivity::class.java)
                .putExtra("addr", m.addr).putExtra("thread", m.thread))
        }, { m -> if (m.spam) spamActions(m) else toggleSelection(m, true) }, { m, checked -> toggleSelection(m, checked) }, { v, m -> messageMenu(v, m) })

        val root = FrameLayout(this).apply {
            setBackgroundColor(C.BG)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(4), 0, 0) }
        selectionAction = tv(this, "حذف انتخاب‌شده‌ها", 13f, C.RED, true).apply {
            background = bg(C.BG, 20, tint(C.RED, 120)); elevation = dp(8).toFloat()
            setPadding(dp(18), dp(11), dp(18), dp(11)); visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(W, W, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(88) }
            setOnClickListener { confirmDeleteSelected() }
        }
        banner = tv(this, "برای فعال‌سازی کامل پیامک، اینجا بزنید", 13f, C.ON, true).apply {
            setTextColor(C.TEXT)
            background = bg(tint(C.AMBER, 18), 12, tint(C.AMBER, 70))
            setPadding(dp(14), dp(10), dp(14), dp(10)); visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(M, W).apply { setMargins(dp(18), dp(2), dp(18), dp(8)) }
            setOnClickListener { requestDefault(this@MainActivity) }
        }
        val search = EditText(this).apply { typeface = Fonts.reg; textAlignment = View.TEXT_ALIGNMENT_VIEW_START;
            hint = "جستجو در پیامک‌ها…"; setHintTextColor(C.SUB); setTextColor(C.TEXT); textSize = 14f
            background = bg(C.SURF, 14, C.LINE)
            setPadding(dp(16), dp(11), dp(16), dp(11)); isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(M, W).apply { setMargins(dp(18), 0, dp(18), dp(8)) }
            onText { query = it; show() }
        }
        occasionLabel = tv(this, "", 12.5f, C.TEXT)
        occasionCard = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = bg(tint(C.AMBER, 12), 12, tint(C.AMBER, 45))
            setPadding(dp(12), dp(7), dp(8), dp(7))
            layoutParams = LinearLayout.LayoutParams(M, W).apply {
                setMargins(dp(18), 0, dp(18), dp(8))
            }
            addView(View(this@MainActivity).apply {
                background = bg(C.AMBER, 2)
                layoutParams = LinearLayout.LayoutParams(dp(3), dp(22)).apply { marginEnd = dp(10) }
            })
            addView(occasionLabel, LinearLayout.LayoutParams(0, W, 1f))
            addView(tv(this@MainActivity, "×", 20f, C.SUB).apply {
                gravity = Gravity.CENTER
                minWidth = dp(36); minHeight = dp(36)
                contentDescription = "بستن مناسبت"
                setOnClickListener { occasionDismissed = true; occasionCard.visibility = View.GONE }
            })
        }
        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity); adapter = ad
            itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply { addDuration = 220; removeDuration = 280; moveDuration = 220; changeDuration = 180 }
            clipToPadding = true; clipChildren = true
            setPadding(0, dp(4), 0, dp(if (spamMode) 24 else 90))
            layoutParams = LinearLayout.LayoutParams(M, 0, 1f)
        }
        empty = tv(this, "پیامی وجود ندارد", 15f, C.SUB).apply {
            layoutParams = FrameLayout.LayoutParams(W, W, Gravity.CENTER)
        }
        if (spamMode) {
            tab = 2
            val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(6), dp(14), dp(10)) }
            bar.addView(tv(this, "→", 26f, C.TEXT, true).apply {
                setPadding(dp(8), dp(2), dp(14), dp(2)); contentDescription = "بازگشت"
                setOnClickListener { finish() }
            })
            spamTitle = tv(this, "پیامک‌های مزاحم", 19f, C.TEXT, true)
            bar.addView(spamTitle)
            col.addView(bar); col.addView(search); col.addView(rv)
            root.addView(col, FrameLayout.LayoutParams(M, M)); root.addView(empty); root.addView(selectionAction)
        } else {
            val titleBar = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), dp(10), dp(20), dp(12))
            }
            titleBar.addView(tv(this, "پیام‌ها", 25f, C.TEXT, true))
            col.addView(titleBar)
            col.addView(search)
            col.addView(occasionCard)
            col.addView(banner)
            col.addView(rv)
            applyOccasion()

            val nav = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(4), dp(8), dp(4))
                setBackgroundColor(C.SURF)
                elevation = dp(8).toFloat()
                layoutParams = FrameLayout.LayoutParams(M, dp(72), Gravity.BOTTOM)
            }
            val boxes = ArrayList<LinearLayout>(); val icons = ArrayList<NavIcon>(); val labels = ArrayList<TextView>()
            listOf(Triple(0, "ورودی", 0), Triple(1, "ارسالی", 1), Triple(2, "قرنطینه", -2), Triple(3, "تنظیمات", -1)).forEach { (kind, name, idx) ->
                val ic = NavIcon(this, kind).apply { layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)) }
                val lb = tv(this, name, 11f, C.SUB, true).apply {
                    gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(M, W).apply { topMargin = dp(3) }
                }
                val iconBox = FrameLayout(this).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(28), dp(26))
                    addView(ic, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
                }
                if (idx == 0) {
                    inboxBadge = tv(this, "", 9f, C.ON, true).apply {
                        gravity = Gravity.CENTER
                        minWidth = dp(17); minHeight = dp(17)
                        background = oval(C.RED)
                        visibility = View.GONE
                    }
                    iconBox.addView(inboxBadge, FrameLayout.LayoutParams(W, W, Gravity.TOP or Gravity.END))
                }
                if (idx == -2) {
                    quarantineBadge = tv(this, "", 9f, C.ON, true).apply {
                        gravity = Gravity.CENTER
                        minWidth = dp(17); minHeight = dp(17)
                        background = oval(C.RED)
                        visibility = View.GONE
                    }
                    iconBox.addView(quarantineBadge, FrameLayout.LayoutParams(W, W, Gravity.TOP or Gravity.END))
                }
                val box = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    setPadding(dp(2), dp(5), dp(2), dp(5))
                    layoutParams = LinearLayout.LayoutParams(0, M, 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
                    setOnClickListener {
                        if (idx == -1) startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                        else if (idx == -2) startActivity(Intent(this@MainActivity, SpamActivity::class.java))
                        else { tab = idx; selectedIds.clear(); updateSelectionUi(); refresh() }
                    }
                }
                box.addView(iconBox); box.addView(lb); nav.addView(box)
                boxes.add(box); icons.add(ic); labels.add(lb)
            }
            navBoxes = boxes; tabIcons = icons; tabs = labels

            val fab = TextView(this).apply {
                text = "+"; textSize = 28f; setTextColor(C.ON); gravity = Gravity.CENTER; includeFontPadding = false
                background = oval(C.AMBER)
                elevation = dp(6).toFloat(); contentDescription = "پیام جدید"
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) { outline.setOval(0, 0, view.width, view.height) }
                }
                clipToOutline = true
                layoutParams = FrameLayout.LayoutParams(dp(52), dp(52), Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(20), dp(16), dp(20), dp(88)) }
                setOnClickListener {
                    animate().scaleX(.9f).scaleY(.9f).setDuration(70).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                        startActivity(Intent(this@MainActivity, ConversationActivity::class.java))
                    }.start()
                }
                setOnLongClickListener {
                    openSearchDialog()
                    true
                }
            }
            root.addView(col, FrameLayout.LayoutParams(M, M))
            root.addView(empty); root.addView(nav); root.addView(fab); root.addView(selectionAction)
        }
        setContentView(root)
        if (!spamMode) { ensurePerms(this); askOverlayPermission() }
    }

    /** Called by the stickman after he pressed the wall switch: fade the screen, then apply the new theme. */
    private fun toggleDark(toDark: Boolean) {
        val host = findViewById<ViewGroup>(android.R.id.content)
        val veil = View(this).apply {
            setBackgroundColor(if (toDark) Color.BLACK else Color.WHITE); alpha = 0f; isClickable = true
        }
        host.addView(veil, FrameLayout.LayoutParams(M, M))
        veil.animate().alpha(if (toDark) 0.55f else 0.4f).setDuration(240).withEndAction {
            prefs.dark = toDark
            AppCompatDelegate.setDefaultNightMode(if (toDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
            // AppCompat recreates the screen by itself when the mode changes; this is only a safety net.
            Handler(Looper.getMainLooper()).postDelayed({ if (!isFinishing && !isDestroyed && prefs.dark != appliedDark) recreate() }, 350)
        }.start()
    }

    private fun askOverlayPermission() {
        if (!prefs.showPopup || OverlayPopup.canDraw(this)) return
        AlertDialog.Builder(this).setTitle("نمایش کارت پیام روی صفحه")
            .setMessage("برای اینکه کارت زیبای پیام روی صفحه نشان داده شود، مجوز «نمایش روی برنامه‌های دیگر» را فعال کن. بدون آن فقط اعلان معمولی می‌آید.")
            .setPositiveButton("فعال‌سازی") { _, _ ->
                try { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
            }
            .setNegativeButton("بعداً", null).show()
    }

    override fun onStart() {
        super.onStart(); contentResolver.registerContentObserver(Uri.parse("content://sms"), true, obs)
        if (!spamMode) { Reminder.foreground++; Reminder.onAppOpen(this) }
        if (!spamMode && ::occasionCard.isInitialized) applyOccasion()
    }

    private fun applyOccasion() {
        if (!::occasionCard.isInitialized) return
        val occasion = Occasions.on(Occasions.todayEpoch())
        if (occasion == null || !prefs.showWelcome || occasionDismissed) {
            occasionCard.visibility = View.GONE
            return
        }
        val prefix = if (occasion.kind == Occasions.Kind.MOURN) "یادبود" else "امروز"
        occasionLabel.text = "$prefix · ${occasion.title}"
        occasionCard.visibility = View.VISIBLE
    }
    override fun onStop() {
        super.onStop(); contentResolver.unregisterContentObserver(obs)
        if (!spamMode && Reminder.foreground > 0) { Reminder.foreground--; Reminder.schedule(this) }
    }
    override fun onResume() {
        super.onResume()
        SpamDb(this).purgeExpired(); Names.clear()
        if (Prefs(this).theme != applied || Prefs(this).dark != appliedDark) { recreate(); return }
        checkDefault(); applyDisplayOptions(); refresh()
    }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r); refresh()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (selectedIds.isNotEmpty()) {
            selectedIds.clear(); updateSelectionUi(); refresh()
        } else super.onBackPressed()
    }

    fun applyDisplayOptions() {
        if (!spamMode) applyOccasion()
    }

    fun checkDefault() { banner.visibility = if (isDefault(this)) View.GONE else View.VISIBLE }
    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        Handler(Looper.getMainLooper()).postDelayed({ checkDefault(); refresh() }, 250)
    }

    fun refresh() {
        Thread {
            val list: List<Msg> = when (tab) {
                0 -> {
                    val m = readSms(this, null, null, "date DESC")
                    val unreadT = m.filter { it.unread }.map { it.thread }.toSet()
                    val unreadCounts = m.filter { it.unread }.groupingBy { it.thread }.eachCount()
                    val seen = HashSet<Long>()
                    val l = m.filter { seen.add(it.thread) }
                        .map { it.copy(unread = it.thread in unreadT, count = unreadCounts[it.thread] ?: 1) }
                        .sortedWith(compareByDescending<Msg> { it.unread }.thenByDescending { it.date })
                    if (prefs.showSpam) (l + db.all()).sortedWith(compareByDescending<Msg> { it.unread }.thenByDescending { it.date }) else l
                }
                1 -> readSms(this, "type=2", null, "date DESC")
                    .groupBy { it.thread }.values.map { g -> g.first().copy(count = g.size) }   // one row per chat
                else -> db.all().groupBy { it.addr }.values.map { g -> g.first().copy(count = g.size) }
            }
            list.map { it.addr }.distinct().forEach { Names.get(this, it) }
            val sc = db.count()
            runOnUiThread {
                if (!spamMode && tab == 0) {
                    unreadCount = list.count { it.unread && !it.spam }
                }
                all = list; if (spamMode && ::spamTitle.isInitialized) spamTitle.text = "پیامک‌های مزاحم ($sc)"
                if (!spamMode && ::tabs.isInitialized) {
                    tabs[2].text = "قرنطینه"
                    quarantineBadge.text = faDigits(if (sc > 99) "99+" else sc.toString())
                    quarantineBadge.visibility = if (sc > 0) View.VISIBLE else View.GONE
                    inboxBadge.text = faDigits(if (unreadCount > 99) "99+" else unreadCount.toString())
                    inboxBadge.visibility = if (unreadCount > 0) View.VISIBLE else View.GONE
                }
                show()
            }
        }.start()
    }

    /** Search is intentionally hidden from the main screen; hold the new-message button to open it. */
    private fun openSearchDialog() {
        val field = EditText(this).apply {
            typeface = Fonts.reg
            textSize = 16f
            setSingleLine(true)
            hint = "جستجو در پیام‌ها…"
            setTextColor(C.TEXT)
            setHintTextColor(C.SUB)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = bg(C.SURF, 16, C.LINE)
            setText(query)
            setSelection(text.length)
            onText { query = it; show() }
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("جستجو در پیام‌ها")
            .setView(field)
            .setNegativeButton("بستن", null)
            .create()
        dialog.setOnDismissListener {
            query = ""
            show()
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        field.requestFocus()
        field.post {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.showSoftInput(field, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }

    fun show() {
        val q = norm(query)
        val l = if (q.isEmpty()) all else all.filter {
            norm(it.body).contains(q) || norm(Names.get(this, it.addr)).contains(q) || it.addr.contains(q)
        }
        ad.items = l; ad.mode = tab; ad.selectedIds = selectedIds; ad.selectionMode = selectedIds.isNotEmpty(); ad.notifyDataSetChanged()
        empty.text = when {
            l.isNotEmpty() -> ""
            q.isNotEmpty() -> "نتیجه‌ای برای جستجو پیدا نشد"
            tab == 2 -> "قرنطینه خالی است"
            tab == 1 -> "پیام ارسالی وجود ندارد"
            else -> "پیامی وجود ندارد"
        }
        empty.visibility = if (l.isEmpty()) View.VISIBLE else View.GONE
        if (!spamMode) navBoxes.forEachIndexed { i, box ->
            val on = i == tab
            box.background = if (on) bg(tint(C.AMBER, 30), 22, tint(C.AMBER, 90)) else bg(Color.TRANSPARENT, 22)
            val colr = if (on) C.AMBER else C.SUB
            tabIcons[i].active = on; tabs[i].setTextColor(colr)
        }
    }


    private fun selectionKey(m: Msg) = if (tab == 0 || tab == 1) m.thread else m.id

    fun toggleSelection(m: Msg, checked: Boolean) {
        val key = selectionKey(m)
        if (checked) selectedIds.add(key) else selectedIds.remove(key)
        ad.selectionMode = selectedIds.isNotEmpty()
        updateSelectionUi()
        ad.selectedIds = selectedIds
        ad.notifyDataSetChanged()
    }

    fun updateSelectionUi() {
        selectionAction.visibility = if (selectedIds.isEmpty()) View.GONE else View.VISIBLE
        selectionAction.text = "حذف ${selectedIds.size} مورد انتخاب‌شده"
        if (::ad.isInitialized) { ad.selectionMode = selectedIds.isNotEmpty(); ad.selectedIds = selectedIds; ad.notifyDataSetChanged() }
    }

    fun confirmDeleteSelected() {
        if (selectedIds.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("حذف چندتایی")
            .setMessage("${selectedIds.size} مورد انتخاب شده است. همه حذف شوند؟")
            .setPositiveButton("حذف همه") { _, _ ->
                val chosen = all.filter { selectionKey(it) in selectedIds }
                try {
                    if (tab == 2) {
                        chosen.forEach { db.deleteByAddr(it.addr) }
                    } else if (tab == 0) {
                        chosen.forEach { m ->
                            if (m.spam) db.deleteByAddr(m.addr)
                            else contentResolver.delete(Uri.parse("content://sms/conversations/${m.thread}"), null, null)
                        }
                    } else {
                        chosen.forEach { m -> contentResolver.delete(Uri.parse("content://sms"), "thread_id=? AND type=2", arrayOf(m.thread.toString())) }
                    }
                    selectedIds.clear(); updateSelectionUi(); refresh()
                } catch (e: Exception) {
                    toast(this, "برای حذف پیامک‌ها، کیان باید برنامه پیامک پیش‌فرض باشد")
                }
            }
            .setNegativeButton("انصراف", null).show()
    }

    private fun messageMenu(anchor: View, m: Msg) {
        val popup = PopupMenu(this, anchor)
        if (m.spam) {
            popup.menu.add(0, 1, 0, "مسدود کلی")
            popup.menu.add(0, 2, 1, "بازگردانی به ورودی")
            popup.menu.add(0, 3, 2, "حذف پیام‌ها")
        } else {
            popup.menu.add(0, 4, 0, "انتقال به مزاحم‌ها")
            popup.menu.add(0, 1, 1, "مسدود کلی")
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> if (m.spam) blockAllNow(m.addr) else confirmBlock(m)
                2 -> restoreGroup(m.addr)
                3 -> { db.deleteByAddr(m.addr); refresh() }
                4 -> confirmQuarantine(m)
            }
            true
        }
        popup.show()
    }

    /** Long-press on a spam message: smart actions for that sender. */
    fun spamActions(m: Msg) {
        val items = arrayOf("🚫  مسدود کلی (حذف همه و رد پیام‌های بعدی)", "↩  بازگردانی به ورودی", "🗑  حذف پیام‌ها", "👁  مشاهده‌ی پیام‌ها")
        AlertDialog.Builder(this).setTitle(Names.get(this, m.addr))
            .setItems(items) { _, w ->
                when (w) {
                    0 -> blockAllNow(m.addr)
                    1 -> restoreGroup(m.addr)
                    2 -> { db.deleteByAddr(m.addr); refresh(); toast(this, "پیام‌ها حذف شدند") }
                    else -> spamDialog(m)
                }
            }.show()
    }

    private fun blockAllNow(addr: String) {
        val n = blockEverywhere(this, addr)
        selectedIds.clear(); updateSelectionUi(); refresh()
        toast(this, if (isDefault(this)) "شماره مسدود شد؛ $n پیام حذف شد" else "شماره مسدود شد؛ برای حذف پیام‌های ورودی، کیان را پیش‌فرض کن")
    }

    private fun restoreGroup(addr: String) {
        val msgs = db.all().filter { it.addr == addr }
        var ok = 0
        msgs.forEach { if (restoreToInbox(this, it)) { db.delete(it.id); ok++ } }
        if (ok > 0) prefs.quarantineNumbers = prefs.quarantineNumbers.filterNot { sameAddr(addr, it) }.toSet()
        if (ok == 0 && msgs.isNotEmpty()) toast(this, "ابتدا برنامه را پیش‌فرض کنید") else toast(this, "$ok پیام به ورودی برگشت")
        refresh()
    }

    private fun confirmQuarantine(m: Msg) {
        AlertDialog.Builder(this)
            .setTitle("قرنطینه شماره؟")
            .setMessage("پیام‌های دریافتی از ${m.addr} به قرنطینه منتقل شوند؟\nپیامک‌های بعدی این شماره نیز خودکار وارد قرنطینه می‌شوند.")
            .setPositiveButton("بله، قرنطینه کن") { _, _ -> quarantineNumber(m.addr) }
            .setNegativeButton("خیر، انصراف", null)
            .show()
    }

    private fun confirmBlock(m: Msg) {
        AlertDialog.Builder(this).setTitle("مسدود کلی؟")
            .setMessage("شماره ${m.addr} مسدود شود؟\nهمه‌ی پیام‌های آن همین حالا حذف می‌شود و پیامک‌های بعدی هم بلافاصله حذف خواهند شد.")
            .setPositiveButton("بله، مسدود کن") { _, _ -> blockAllNow(m.addr) }
            .setNegativeButton("انصراف", null).show()
    }

    private fun quarantineNumber(address: String) {
        prefs.quarantineNumbers = prefs.quarantineNumbers + address
        val incoming = readSms(this, "address=? AND type=1", arrayOf(address), "date DESC")
        var moved = 0
        incoming.forEach { msg ->
            val id = db.add(msg.addr, msg.body, msg.date)
            if (id > 0) {
                moved++
                scheduleQuarantineExpiry(this, id, System.currentTimeMillis() + 5L * 60L * 60L * 1000L)
                try { contentResolver.delete(Uri.parse("content://sms/${msg.id}"), null, null) } catch (_: Exception) {}
            }
        }
        toast(this, if (isDefault(this)) "شماره به قرنطینه منتقل شد" else "شماره قرنطینه شد؛ برای حذف پیام‌ها از ورودی، کیان را پیام‌رسان پیش‌فرض کن")
        selectedIds.clear(); updateSelectionUi(); refresh()
    }

    fun spamDialog(m: Msg) {
        val msgs = db.all().filter { it.addr == m.addr }.take(10)
        val text = msgs.joinToString("\n\n— — —\n\n") { "${fmtJalaliFull(it.date)}\n${it.body}" }.ifEmpty { m.body }
        AlertDialog.Builder(this).setTitle(Names.get(this, m.addr)).setMessage(text)
            .setPositiveButton("مسدود کلی") { _, _ -> blockAllNow(m.addr) }
            .setNegativeButton("بازگردانی") { _, _ -> restoreGroup(m.addr) }
            .setNeutralButton("بستن", null).show()
    }

    fun confirmDelete(m: Msg) {
        AlertDialog.Builder(this).setTitle(if (tab == 0) "حذف گفتگو؟" else "حذف پیام‌های ارسالی این گفتگو؟")
            .setPositiveButton("حذف") { _, _ ->
                try {
                    if (tab == 0) contentResolver.delete(Uri.parse("content://sms/conversations/${m.thread}"), null, null)
                    else contentResolver.delete(Uri.parse("content://sms"), "thread_id=? AND type=2", arrayOf(m.thread.toString()))
                } catch (e: Exception) { toast(this, "ابتدا برنامه را پیش‌فرض کنید") }
                refresh()
            }.setNegativeButton("لغو", null).show()
    }
}
