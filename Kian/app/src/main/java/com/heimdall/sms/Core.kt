package com.heimdall.sms

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.*
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Resources
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.LinearGradient
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import androidx.core.view.WindowCompat
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.*

const val M = -1
const val W = -2

class Theme(val name: String, val bg: String, val surf: String, val line: String, val accent: String,
            val text: String, val sub: String, val on: String, val light: Boolean = false)

object Themes {
    // Restrained palettes keep the interface calm while preserving accent choices.
    val list = listOf(
        Theme("کهربایی", "#F7F8F5", "#FFFFFF", "#E5E8E2", "#527B76", "#20312F", "#687774", "#FFFFFF", true),
        Theme("اقیانوس", "#F5F8F8", "#FFFFFF", "#E1E9E8", "#537B89", "#20312F", "#687774", "#FFFFFF", true),
        Theme("زمرد", "#F5F8F5", "#FFFFFF", "#E1E9E2", "#5F806D", "#20312F", "#687774", "#FFFFFF", true),
        Theme("یاقوت", "#F9F6F6", "#FFFFFF", "#ECE3E4", "#9A6972", "#332A2C", "#76696B", "#FFFFFF", true),
        Theme("بنفش", "#F7F6F9", "#FFFFFF", "#E7E3EB", "#796C89", "#2E2A33", "#716C78", "#FFFFFF", true),
        Theme("روشن", "#F6F7F8", "#FFFFFF", "#E4E7EA", "#60758D", "#232C35", "#6B747D", "#FFFFFF", true),
        Theme("نعنا", "#F4F8F7", "#FFFFFF", "#DFE9E5", "#4F8076", "#20312F", "#687774", "#FFFFFF", true),
        Theme("مرجان", "#F9F7F5", "#FFFFFF", "#EBE4DE", "#A87862", "#332C28", "#766C65", "#FFFFFF", true),
        Theme("لاجورد", "#F6F7F9", "#FFFFFF", "#E2E5EA", "#64748B", "#232B35", "#6B747D", "#FFFFFF", true),
        Theme("فیروزه", "#F4F8F8", "#FFFFFF", "#DEE9E8", "#4D7C80", "#20312F", "#687774", "#FFFFFF", true),
        Theme("سفید", "#F7F8F5", "#FFFFFF", "#E5E8E2", "#2F6F68", "#20312F", "#687774", "#FFFFFF", true)
    )
}


object C {
    var BG = Color.parseColor("#F7F8F5")
    var SURF = Color.parseColor("#FFFFFF")
    var LINE = Color.parseColor("#E5E8E2")
    var AMBER = Color.parseColor("#2F6F68")
    var TEXT = Color.parseColor("#20312F")
    var SUB = Color.parseColor("#687774")
    var ON = Color.parseColor("#FFFFFF")
    var LIGHT = true
    var DARK = false
    val RED = Color.parseColor("#B85F58")
    val GREEN = Color.parseColor("#527B6A")
    private fun mix(a: Int, b: Int, f: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt().coerceIn(0, 255),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt().coerceIn(0, 255),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt().coerceIn(0, 255))

    fun use(i: Int, dark: Boolean = false) {
        val t = Themes.list[i.coerceIn(0, Themes.list.size - 1)]
        DARK = dark
        val accent = Color.parseColor(t.accent)
        if (dark) {
            // Night palette: deep ink background faintly tinted with the chosen accent colour.
            val base = Color.parseColor("#0E1218")
            BG = mix(base, accent, 0.05f); SURF = mix(Color.parseColor("#181D27"), accent, 0.05f)
            LINE = mix(Color.parseColor("#2A3140"), accent, 0.10f)
            AMBER = mix(accent, Color.WHITE, 0.16f)
            TEXT = Color.parseColor("#EAEEF5"); SUB = Color.parseColor("#8F9AAE")
            ON = Color.WHITE; LIGHT = false
        } else {
            BG = Color.parseColor(t.bg); SURF = Color.parseColor(t.surf); LINE = Color.parseColor(t.line)
            AMBER = accent; TEXT = Color.parseColor(t.text); SUB = Color.parseColor(t.sub)
            ON = Color.parseColor(t.on); LIGHT = t.light
        }
    }
}

object Fonts {
    var reg: Typeface = Typeface.DEFAULT
    var bold: Typeface = Typeface.DEFAULT_BOLD
    private var done = false
    fun load(c: Context) {
        if (done) return
        done = true
        try { reg = Typeface.createFromAsset(c.assets, "fonts/Vazirmatn-Regular.ttf") } catch (e: Exception) {}
        bold = try { Typeface.createFromAsset(c.assets, "fonts/Vazirmatn-Bold.ttf") } catch (e: Exception) { Typeface.create(reg, Typeface.BOLD) }
    }
}

/** Darker (f < 1) or lighter shade of a colour. */
fun shade(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))
fun tint(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
fun ltr(a: String) = if (a.isNotEmpty() && (a[0] == '+' || a[0].isDigit() || a[0] in 'A'..'Z' || a[0] in 'a'..'z')) "\u202A$a\u202C" else a
fun Activity.themed() {
    Fonts.load(this)
    C.use(Prefs(this).theme, Prefs(this).dark)
    window.setBackgroundDrawable(ColorDrawable(C.BG))
    window.statusBarColor = C.BG; window.navigationBarColor = C.BG
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = C.LIGHT; isAppearanceLightNavigationBars = C.LIGHT
    }
}

fun dp(v: Int) = (v * Resources.getSystem().displayMetrics.density).toInt()
fun bg(color: Int, r: Int = 16, stroke: Int = 0) = GradientDrawable().apply {
    setColor(color); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
}
fun oval(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
fun tv(c: Context, t: String, size: Float, color: Int, bold: Boolean = false) = TextView(c).apply {
    text = t; textSize = size; setTextColor(color); typeface = if (bold) Fonts.bold else Fonts.reg
    textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL
    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
}
fun btn(c: Context, t: String, filled: Boolean = true, cb: () -> Unit) =
    tv(c, t, 14f, if (filled) C.ON else C.AMBER, true).apply {
        gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            if (filled) intArrayOf(tint(C.AMBER, 255), tint(C.AMBER, 205)) else intArrayOf(tint(C.SURF, 250), tint(C.BG, 245))).apply {
            cornerRadius = dp(18).toFloat(); setStroke(dp(1), if (filled) tint(C.ON, 100) else tint(C.AMBER, 110))
        }
        elevation = dp(if (filled) 5 else 2).toFloat()
        setPadding(dp(20), dp(13), dp(20), dp(13)); isAllCaps = false
        setOnClickListener { animate().scaleX(.97f).scaleY(.97f).setDuration(75).withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(110).start(); cb() }.start() }
    }
fun card(c: Context) = LinearLayout(c).apply {
    orientation = LinearLayout.VERTICAL
    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(C.SURF, tint(C.BG, 245))).apply { cornerRadius = dp(22).toFloat(); setStroke(dp(1), C.LINE) }
    elevation = dp(3).toFloat(); setPadding(dp(16), dp(16), dp(16), dp(16))
    layoutParams = LinearLayout.LayoutParams(M, W).apply { bottomMargin = dp(12) }
}
fun switchRow(c: Context, title: String, desc: String, on: Boolean, cb: (Boolean) -> Unit): LinearLayout {
    val r = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
    val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, W, 1f) }
    col.addView(tv(c, title, 16f, C.TEXT, true)); col.addView(tv(c, desc, 12f, C.SUB))
    val s = MaterialSwitch(c).apply {
        isChecked = on; setOnCheckedChangeListener { _, v -> cb(v) }
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(st, intArrayOf(C.ON, C.SUB))
        trackTintList = ColorStateList(st, intArrayOf(C.AMBER, C.LINE))
    }
    r.addView(col); r.addView(s); return r
}
fun EditText.onText(cb: (String) -> Unit) = addTextChangedListener(object : TextWatcher {
    override fun afterTextChanged(s: Editable?) { cb(s.toString()) }
    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
})
fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()

fun norm(s: String) = s.replace('ي', 'ی').replace('ك', 'ک').replace("\u200c", "").lowercase()
fun fmtTime(t: Long): String {
    val n = Calendar.getInstance(); val d = Calendar.getInstance().apply { timeInMillis = t }
    val same = n.get(Calendar.YEAR) == d.get(Calendar.YEAR) && n.get(Calendar.DAY_OF_YEAR) == d.get(Calendar.DAY_OF_YEAR)
    return SimpleDateFormat(if (same) "HH:mm" else "MM/dd", Locale.getDefault()).format(Date(t))
}


/** Converts ASCII digits to Persian digits. */
fun faDigits(s: String): String = buildString { s.forEach { append(if (it in '0'..'9') ('۰' + (it - '0')) else it) } }

/** Gregorian → Jalali (Solar Hijri). Returns [year, month, day]. */
fun toJalali(gy: Int, gm: Int, gd: Int): IntArray {
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
    var jy = -1595 + (33 * (days / 12053)); days %= 12053
    jy += 4 * (days / 1461); days %= 1461
    if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
    val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
    val jd = 1 + (if (days < 186) days % 31 else (days - 186) % 30)
    return intArrayOf(jy, jm, jd)
}

/** Jalali date such as ۱۴۰۵/۰۹/۰۶ */
fun fmtJalaliDate(t: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = t }
    val j = toJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    return faDigits("%04d/%02d/%02d".format(j[0], j[1], j[2]))
}

/** Clock time such as ۱۴:۳۰ */
fun fmtClock(t: Long): String = faDigits(SimpleDateFormat("HH:mm", Locale.US).format(Date(t)))

private val J_MONTHS = arrayOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")

private fun weekdayName(day: Int) = when (day) {
    Calendar.SATURDAY -> "شنبه"; Calendar.SUNDAY -> "یکشنبه"; Calendar.MONDAY -> "دوشنبه"
    Calendar.TUESDAY -> "سه‌شنبه"; Calendar.WEDNESDAY -> "چهارشنبه"; Calendar.THURSDAY -> "پنجشنبه"
    else -> "جمعه"
}

private fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** ۶ آذر ۱۴۰۵ */
fun fmtJalaliLong(t: Long): String {
    val d = Calendar.getInstance().apply { timeInMillis = t }
    val j = toJalali(d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH))
    return faDigits("${j[2]}") + " " + J_MONTHS[j[1] - 1] + " " + faDigits("${j[0]}")
}

/** امروز • ۶ آذر   |   دیروز • ۵ آذر   |   چهارشنبه • ۳ آذر   (year added for older years) */
fun fmtJalaliPretty(t: Long): String {
    val d = Calendar.getInstance().apply { timeInMillis = t }
    val n = Calendar.getInstance()
    val j = toJalali(d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH))
    val jn = toJalali(n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1, n.get(Calendar.DAY_OF_MONTH))
    val dateStr = faDigits("${j[2]}") + " " + J_MONTHS[j[1] - 1] + (if (j[0] != jn[0]) " " + faDigits("${j[0]}") else "")
    val diff = Math.round((startOfDay(System.currentTimeMillis()) - startOfDay(t)) / 86_400_000.0).toInt()
    return when (diff) {
        0 -> "امروز  •  $dateStr"
        1 -> "دیروز  •  $dateStr"
        else -> "${weekdayName(d.get(Calendar.DAY_OF_WEEK))}  •  $dateStr"
    }
}

/** ۶ آذر ۱۴۰۵  •  ۱۴:۳۰ */
fun fmtJalaliFull(t: Long): String = fmtJalaliLong(t) + "  •  " + fmtClock(t)

data class Msg(val id: Long, val addr: String, val body: String, val date: Long, val type: Int,
               val thread: Long, val spam: Boolean = false, val unread: Boolean = false, val count: Int = 1)

private const val OTP_KW = "code|otp|pin|passcode|password|verification|one[- ]?time|کد|رمز|پسورد|گذرواژه|یکبار\\s*مصرف|احراز|تایید|تأیید|تاييد"
private val OTP_LABELLED = Regex("(?i)(?:$OTP_KW)[^\\n\\d]{0,40}?[:：=＝]\\s*([A-Za-z0-9]{4,10})(?![A-Za-z0-9])")
private val OTP_AFTER_KW = Regex("(?i)(?:$OTP_KW)[^\\n\\d]{0,40}?(?<![0-9])([0-9]{4,8})(?![0-9])")
private val OTP_BEFORE_KW = Regex("(?i)(?<![0-9])([0-9]{4,8})(?![0-9])[^\\n\\d]{0,30}?(?:$OTP_KW)")
private val OTP_ANY_KW = Regex("(?i)(?:$OTP_KW)")
private val OTP_NUMBER = Regex("(?<![0-9])([0-9]{4,8})(?![0-9])")
private val OTP_BANK = Regex("مبلغ|موجودی|مانده|واریز|برداشت|تراکنش|خرید")
private val OTP_MONEY_AFTER = Regex("^\\s*(?:تومان|ریال|rial|irr|usd|\\$)", RegexOption.IGNORE_CASE)

private fun okOtp(code: String): Boolean {
    if (code.all { it in '0'..'9' }) return code.length in 4..8
    return code.length in 4..10 && (code.any { it in '0'..'9' } || code.all { it in 'A'..'Z' })
}

/**
 * Finds one-time / verification / discount codes in many SMS styles, e.g.
 * "code: 242057", "کد احراز هویت شما: 313192", "کد: UEKPJN", "123456 کد تایید شماست".
 */
fun extractOtpCode(message: String): String? {
    val text = buildString {
        message.forEach { ch ->
            val d = Character.digit(ch, 10)
            append(if (ch !in '0'..'9' && d >= 0) ('0' + d) else ch)
        }
    }
    OTP_LABELLED.findAll(text).forEach { m -> m.groupValues[1].let { if (okOtp(it)) return it } }
    OTP_AFTER_KW.findAll(text).forEach { m -> m.groupValues[1].let { if (okOtp(it)) return it } }
    OTP_BEFORE_KW.findAll(text).forEach { m -> m.groupValues[1].let { if (okOtp(it)) return it } }
    // Fallback: short message with an OTP-like word and exactly one standalone number.
    if (text.length <= 220 && OTP_ANY_KW.containsMatchIn(text) && !OTP_BANK.containsMatchIn(text)) {
        val nums = OTP_NUMBER.findAll(text).filter { m ->
            val before = text.getOrNull(m.range.first - 1)
            val after = text.substring(m.range.last + 1)
            before != '/' && before != ':' && before != '.' && before != '-' &&
                !after.startsWith("/") && !after.startsWith(".") && !OTP_MONEY_AFTER.containsMatchIn(after)
        }.toList()
        if (nums.size == 1) return nums[0].groupValues[1]
    }
    return null
}


private val SUM_TYPES = listOf("خرید", "برداشت", "واریز", "پرداخت", "انتقال", "دریافت", "شارژ", "قسط")
private val SUM_AMOUNT = Regex("^([+\\-−–]?)\\s*([0-9]{1,3}(?:[,٬][0-9]{3})+|[0-9]{4,})\\s*(ریال|تومان)?$")
private val SUM_BALANCE = Regex("مانده|موجودی")
private val SUM_NUMBER = Regex("[0-9][0-9,٬]{2,}")
private val SUM_URL = Regex("(https?://\\S+|\\b[\\w-]+\\.(?:ir|com|net|org|me)(?:/\\S*)?)", RegexOption.IGNORE_CASE)

/**
 * On-device "smart" shortening used only for the on-screen card.
 * Bank messages become: bank name / type + amount / balance. Long promos lose links and opt-out lines.
 * Returns null when the message does not need shortening.
 */
fun summarizeSms(message: String): String? {
    val orig = message.replace("\r", "")
    val norm = buildString {
        orig.forEach { ch ->
            val d = Character.digit(ch, 10)
            append(if (ch !in '0'..'9' && d >= 0) ('0' + d) else ch)
        }
    }
    val oLines = orig.split("\n"); val nLines = norm.split("\n")
    var bank: String? = null; var type: String? = null; var amount: String? = null; var balance: String? = null
    var firstDone = false
    for (i in nLines.indices) {
        val n = nLines[i].trim(); val o = oLines[i].trim()
        if (n.isEmpty()) continue
        val isFirst = !firstDone; firstDone = true
        if (SUM_BALANCE.containsMatchIn(n)) {
            val m = SUM_NUMBER.find(n)
            if (m != null && balance == null) balance = "مانده " + o.substring(m.range.first, m.range.last + 1)
            continue
        }
        val a = SUM_AMOUNT.find(n)
        if (a != null) {
            if (amount == null) {
                val num = o.substring(a.groups[2]!!.range.first, a.groups[2]!!.range.last + 1)
                val sign = a.groupValues[1].replace('−', '-').replace('–', '-')
                amount = sign + num + (if (a.groupValues[3].isNotEmpty()) " " + a.groupValues[3] else "")
            }
            continue
        }
        if (type == null) type = SUM_TYPES.firstOrNull { n.contains(it) }
        if (isFirst && bank == null && n.none { it in '0'..'9' } && n.length <= 32) bank = o
    }
    if (amount != null && (type != null || balance != null)) {
        return listOfNotNull(bank, if (type != null) "$type $amount" else amount, balance).joinToString("\n")
    }
    if (orig.length > 140) {
        var t = orig.lines().map { it.trim() }
            .filter { it.isNotEmpty() && !(it.contains("لغو") && it.any { ch -> Character.digit(ch, 10) >= 0 }) }
            .joinToString(" ")
        t = SUM_URL.replace(t, "").replace(Regex("\\s+"), " ").trim()
        if (t.length > 120) t = t.substring(0, 110).substringBeforeLast(' ', t.substring(0, 110)).trimEnd() + "…"
        return if (t.length + 20 < orig.length) t else null
    }
    return null
}

/** Digits only, with Persian/Arabic-Indic digits converted to ASCII. */
fun normNum(s: String): String = buildString { s.forEach { val d = Character.digit(it, 10); if (d >= 0) append(d) } }

/** True when two sender addresses are the same number (or the same alphanumeric sender ID). */
fun sameAddr(a: String, b: String): Boolean {
    if (a.any { it.isLetter() } || b.any { it.isLetter() }) return a.trim().equals(b.trim(), true)
    val da = normNum(a); val db = normNum(b)
    if (da.isEmpty() || db.isEmpty()) return false
    return if (minOf(da.length, db.length) < 7) da == db else (da.endsWith(db) || db.endsWith(da))
}

class Prefs(c: Context) {
    private val p = c.getSharedPreferences("p", 0)
    var showSpam: Boolean get() = p.getBoolean("show", false); set(v) { p.edit().putBoolean("show", v).apply() }
    var theme: Int
        get() {
            // One-time switch to the new white theme (index 6); the user can still pick another one later.
            if (!p.contains("theme_white")) p.edit().putInt("theme", Themes.list.size - 1).putBoolean("theme_white", true).apply()
            return p.getInt("theme", Themes.list.size - 1)
        }
        set(v) { p.edit().putInt("theme", v).putBoolean("theme_white", true).apply() }
    var chatWallpaper: Int get() = p.getInt("chat_wallpaper", -1).coerceIn(-1, ChatWallpapers.list.size - 1); set(v) { p.edit().putInt("chat_wallpaper", v.coerceIn(-1, ChatWallpapers.list.size - 1)).apply() }
    var dark: Boolean get() = p.getBoolean("dark_mode", false); set(v) { p.edit().putBoolean("dark_mode", v).apply() }
    var showWelcome: Boolean get() = p.getBoolean("welcome", true); set(v) { p.edit().putBoolean("welcome", v).apply() }
    var blinkNew: Boolean get() = p.getBoolean("blink_new", true); set(v) { p.edit().putBoolean("blink_new", v).apply() }
    var remindUnread: Boolean get() = p.getBoolean("remind_unread", true); set(v) { p.edit().putBoolean("remind_unread", v).apply() }
    var smartSummary: Boolean get() = p.getBoolean("smart_sum", true); set(v) { p.edit().putBoolean("smart_sum", v).apply() }
    var showPopup: Boolean get() = p.getBoolean("popup", true); set(v) { p.edit().putBoolean("popup", v).apply() }
    var notifAddr: String get() = p.getString("notif_addr", "") ?: ""; set(v) { p.edit().putString("notif_addr", v).apply() }
    var showNeon: Boolean get() = p.getBoolean("neon", true); set(v) { p.edit().putBoolean("neon", v).apply() }
    var autoCopyOtp: Boolean get() = p.getBoolean("auto_copy_otp", false); set(v) { p.edit().putBoolean("auto_copy_otp", v).apply() }
    var notificationSound: String get() = p.getString("notification_sound", "") ?: ""; set(v) { p.edit().putString("notification_sound", v).apply() }
    var blockedNumbers: Set<String>
        get() = p.getStringSet("blocked_numbers", emptySet())?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("blocked_numbers", v.toSet()).apply() }
    var quarantineNumbers: Set<String>
        get() = p.getStringSet("quarantine_numbers", emptySet())?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("quarantine_numbers", v.toSet()).apply() }
    fun isQuarantined(addr: String) = quarantineNumbers.any { sameAddr(addr, it) }
    fun isBlocked(addr: String) = blockedNumbers.any { sameAddr(addr, it) }
}

class SpamDb(c: Context) : SQLiteOpenHelper(c, "spam.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE spam(id INTEGER PRIMARY KEY AUTOINCREMENT, addr TEXT, body TEXT, date INTEGER, added INTEGER DEFAULT 0)")
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) {
            db.execSQL("ALTER TABLE spam ADD COLUMN added INTEGER DEFAULT 0")
            db.execSQL("UPDATE spam SET added=" + System.currentTimeMillis())
        }
    }
    /** [added] = the moment the message entered quarantine. The 5-hour countdown starts from it (NOT from the SMS date,
     *  otherwise old messages moved from the inbox were deleted instantly and the quarantine looked empty). */
    fun add(a: String, b: String, d: Long): Long {
        return writableDatabase.insert("spam", null, ContentValues().apply {
            put("addr", a); put("body", b); put("date", d); put("added", System.currentTimeMillis())
        })
    }
    fun all(): List<Msg> {
        purgeExpired()
        val o = ArrayList<Msg>()
        readableDatabase.rawQuery("SELECT id,addr,body,date FROM spam ORDER BY date DESC", null).use {
            while (it.moveToNext()) o.add(Msg(it.getLong(0), it.getString(1) ?: "", it.getString(2) ?: "", it.getLong(3), 1, -it.getLong(0), true))
        }
        return o
    }
    fun count(): Int { purgeExpired(); return DatabaseUtils.queryNumEntries(readableDatabase, "spam").toInt() }
    fun purgeExpired() { writableDatabase.delete("spam", "added > 0 AND added <= ?", arrayOf((System.currentTimeMillis() - 5L * 60L * 60L * 1000L).toString())) }
    fun delete(id: Long) { writableDatabase.delete("spam", "id=?", arrayOf(id.toString())) }
    fun clear() { writableDatabase.delete("spam", null, null) }
    /** Deletes every quarantined message from [addr]; returns how many were removed. */
    fun deleteByAddr(addr: String): Int {
        var n = 0
        val ids = ArrayList<Long>()
        readableDatabase.rawQuery("SELECT id,addr FROM spam", null).use {
            while (it.moveToNext()) if (sameAddr(addr, it.getString(1) ?: "")) ids.add(it.getLong(0))
        }
        ids.forEach { n += writableDatabase.delete("spam", "id=?", arrayOf(it.toString())) }
        return n
    }
}

fun readSms(c: Context, sel: String?, args: Array<String>?, order: String): List<Msg> {
    val out = ArrayList<Msg>()
    try {
        c.contentResolver.query(Telephony.Sms.CONTENT_URI,
            arrayOf("_id", "address", "body", "date", "type", "thread_id", "read"), sel, args, order)?.use {
            while (it.moveToNext()) out.add(Msg(it.getLong(0), it.getString(1) ?: "", it.getString(2) ?: "",
                it.getLong(3), it.getInt(4), it.getLong(5), false, it.getInt(6) == 0))
        }
    } catch (e: Exception) {}
    return out
}

object Names {
    private val m = HashMap<String, String>()
    private val photos = HashMap<String, Uri?>()
    fun clear() { m.clear(); photos.clear() }
    /** True when the number already belongs to a saved contact. */
    fun saved(c: Context, a: String): Boolean = try {
        val u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(a))
        c.contentResolver.query(u, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { it.moveToFirst() } ?: false
    } catch (e: Exception) { false }
    fun get(c: Context, a: String): String = m.getOrPut(a) {
        try {
            val u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(a))
            c.contentResolver.query(u, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: ltr(a)
        } catch (e: Exception) { ltr(a) }
    }
    fun photoUri(c: Context, a: String): Uri? {
        if (photos.containsKey(a)) return photos[a]
        val uri = try {
            val u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(a))
            c.contentResolver.query(u, arrayOf(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0)?.takeIf { s -> s.isNotEmpty() }?.let { Uri.parse(it) } else null
            }
        } catch (_: Exception) { null }
        photos[a] = uri
        return uri
    }
}

fun isDefault(c: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 29) try {
        if (c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_SMS)) return true
    } catch (e: Exception) {}
    return Telephony.Sms.getDefaultSmsPackage(c) == c.packageName
}
fun requestDefault(a: Activity) {
    if (isDefault(a)) { toast(a, "کیان هم‌اکنون پیام‌رسان پیش‌فرض است"); return }
    try {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = a.getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_SMS))
                a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_SMS), 2)
            else toast(a, "امکان انتخاب پیام‌رسان پیش‌فرض در این دستگاه در دسترس نیست")
        } else a.startActivityForResult(Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
            .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, a.packageName), 2)
    } catch (e: Exception) { toast(a, "باز کردن تنظیمات پیام‌رسان پیش‌فرض ممکن نشد") }
}
fun ensurePerms(a: Activity) {
    val l = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE)
    if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
    val miss = l.filter { a.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
    if (miss.isNotEmpty()) a.requestPermissions(miss.toTypedArray(), 1)
}
fun restoreToInbox(c: Context, m: Msg): Boolean = try {
    c.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, ContentValues().apply {
        put(Telephony.Sms.ADDRESS, m.addr); put(Telephony.Sms.BODY, m.body)
        put(Telephony.Sms.DATE, m.date); put(Telephony.Sms.READ, 0)
    }) != null
} catch (e: Exception) { false }

/** "مسدود کلی": block the number, delete all its messages now and drop every future message. */
fun blockEverywhere(c: Context, addr: String): Int {
    val p = Prefs(c)
    if (p.blockedNumbers.none { sameAddr(addr, it) }) p.blockedNumbers = p.blockedNumbers + addr
    p.quarantineNumbers = p.quarantineNumbers.filterNot { sameAddr(addr, it) }.toSet()
    var removed = SpamDb(c).deleteByAddr(addr)
    readSms(c, "type=1", null, "date DESC").filter { sameAddr(addr, it.addr) }.forEach {
        try { if (c.contentResolver.delete(Uri.parse("content://sms/${it.id}"), null, null) > 0) removed++ } catch (_: Exception) {}
    }
    return removed
}
