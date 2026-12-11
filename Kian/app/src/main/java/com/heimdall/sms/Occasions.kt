package com.heimdall.sms

import java.util.Calendar

/**
 * Single source of truth for Iranian occasions (joyful birthdays/eids and mourning days).
 * Both the home banner and the Settings list read from here, so they can never disagree.
 *
 * Lunar dates in Iran follow moon sighting. The first day of every lunar month below was taken from the
 * official 1405 calendar (verified against: Nowruz = Eid al-Fitr, Qurban, Ghadir, Tasua/Ashura, Arbaeen,
 * 28 Safar, 17 Rabi I, Mother's Day 9 Azar, Mab'ath 16 Dey, Nime-Shaban 4 Bahman, 21 Ramadan 9 Esfand).
 * After the last known month the start is estimated (±1 day) — add the new official month starts to
 * [MONTH_STARTS] when the official 1406 calendar is published.
 */
object Occasions {
    enum class Kind { JOY, MOURN }

    /** [title] shown to the user; [start] epoch-day of the first day; [days] length (Muharram nights etc.). */
    class Item(val title: String, val kind: Kind, val start: Long, val days: Int = 1) {
        val end: Long get() = start + days - 1
    }

    // ───── calendar maths (timezone-free, epoch days since 1970-01-01) ─────

    fun epochDay(y: Int, m: Int, d: Int): Long {           // m = 1..12
        val yy = if (m <= 2) y - 1 else y
        val era = Math.floorDiv(yy, 400)
        val yoe = yy - era * 400
        val mp = (m + 9) % 12
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    fun todayEpoch(): Long = epochOf(System.currentTimeMillis())

    fun epochOf(t: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return epochDay(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Epoch day → local midnight millis (for the existing date formatters). */
    fun toMillis(epoch: Long): Long {
        val z = epoch + 719468L
        val era = Math.floorDiv(z, 146097L)
        val doe = (z - era * 146097L).toInt()
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val yr = (if (m <= 2) y + 1 else y).toInt()
        return Calendar.getInstance().apply { set(yr, m - 1, d.toInt(), 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    }

    // ───── lunar month starts (hijri year*12 + month-1  →  Gregorian y,m,d of the 1st) ─────

    private fun hm(year: Int, month: Int) = year * 12 + (month - 1)

    private val MONTH_STARTS: List<Pair<Int, Long>> = listOf(
        hm(1447, 10) to epochDay(2026, 3, 21),   // شوال ۱۴۴۷  = ۱ فروردین ۱۴۰۵
        hm(1447, 12) to epochDay(2026, 5, 18),   // ذی‌حجه     (قربان ۶ خرداد)
        hm(1448, 1) to epochDay(2026, 6, 16),    // محرم       (عاشورا ۴ تیر)
        hm(1448, 2) to epochDay(2026, 7, 16),    // صفر        (اربعین ۱۳ مرداد)
        hm(1448, 3) to epochDay(2026, 8, 14),    // ربیع‌الاول (۱۷ = ۸ شهریور)
        hm(1448, 6) to epochDay(2026, 11, 11),   // جمادی‌الثانی (۲۰ = ۹ آذر)
        hm(1448, 7) to epochDay(2026, 12, 11),   // رجب        (مبعث ۱۶ دی)
        hm(1448, 8) to epochDay(2027, 1, 10),    // شعبان      (نیمه ۴ بهمن)
        hm(1448, 9) to epochDay(2027, 2, 8),     // رمضان      (۲۱ = ۹ اسفند)
        hm(1448, 10) to epochDay(2027, 3, 10)    // شوال ۱۴۴۸  (فطر ۱۹ اسفند)
    )

    private const val SYNODIC = 29.530589

    /** First day (epoch) of lunar month index [n]; known months are exact, the rest are interpolated/estimated. */
    private fun monthStart(n: Int): Long {
        for ((k, v) in MONTH_STARTS) if (k == n) return v
        val first = MONTH_STARTS.first(); val last = MONTH_STARTS.last()
        if (n > last.first) return last.second + Math.round((n - last.first) * SYNODIC)
        if (n < first.first) return first.second - Math.round((first.first - n) * SYNODIC)
        var a = first
        for (e in MONTH_STARTS) { if (e.first < n) a = e else break }
        val b = MONTH_STARTS.first { it.first > n }
        val frac = (n - a.first).toDouble() / (b.first - a.first)
        return a.second + Math.round((b.second - a.second) * frac)
    }

    // ───── the occasions ─────

    private class H(val m: Int, val d: Int, val title: String, val kind: Kind, val days: Int = 1)   // d = -1 → last day of month

    private val LUNAR = listOf(
        // محرم
        H(1, 1, "آغاز ماه محرم؛ ایام عزاداری سالار شهیدان (ع)", Kind.MOURN, 8),
        H(1, 9, "تاسوعای حسینی", Kind.MOURN),
        H(1, 10, "عاشورای حسینی", Kind.MOURN),
        H(1, 25, "شهادت امام سجاد (ع)", Kind.MOURN),
        // صفر
        H(2, 20, "اربعین حسینی", Kind.MOURN),
        H(2, 28, "رحلت پیامبر اکرم (ص) و شهادت امام حسن مجتبی (ع)", Kind.MOURN),
        H(2, -1, "شهادت امام رضا (ع)", Kind.MOURN),
        // ربیع
        H(3, 8, "شهادت امام حسن عسکری (ع)", Kind.MOURN),
        H(3, 17, "ولادت پیامبر اکرم (ص) و امام جعفر صادق (ع)", Kind.JOY),
        H(4, 8, "ولادت امام حسن عسکری (ع)", Kind.JOY),
        // جمادی
        H(5, 5, "ولادت حضرت زینب (س) و روز پرستار", Kind.JOY),
        H(6, 3, "شهادت حضرت فاطمه زهرا (س)", Kind.MOURN),
        H(6, 20, "ولادت حضرت فاطمه زهرا (س)؛ روز مادر و روز زن", Kind.JOY),
        // رجب
        H(7, 1, "ولادت امام محمد باقر (ع)", Kind.JOY),
        H(7, 3, "شهادت امام علی‌النقی (ع)", Kind.MOURN),
        H(7, 10, "ولادت امام محمدتقی (ع)", Kind.JOY),
        H(7, 13, "ولادت امام علی (ع) و روز پدر", Kind.JOY),
        H(7, 15, "وفات حضرت زینب (س)", Kind.MOURN),
        H(7, 25, "شهادت امام موسی کاظم (ع)", Kind.MOURN),
        H(7, 27, "مبعث پیامبر اکرم (ص)", Kind.JOY),
        // شعبان
        H(8, 3, "ولادت امام حسین (ع) و روز پاسدار", Kind.JOY),
        H(8, 4, "ولادت حضرت ابوالفضل (ع) و روز جانباز", Kind.JOY),
        H(8, 5, "ولادت امام سجاد (ع)", Kind.JOY),
        H(8, 11, "ولادت حضرت علی‌اکبر (ع) و روز جوان", Kind.JOY),
        H(8, 15, "ولادت امام زمان (عج)؛ نیمه شعبان", Kind.JOY),
        // رمضان
        H(9, 10, "وفات حضرت خدیجه (س)", Kind.MOURN),
        H(9, 15, "ولادت امام حسن مجتبی (ع)", Kind.JOY),
        H(9, 19, "ضربت خوردن امام علی (ع)", Kind.MOURN),
        H(9, 21, "شهادت امام علی (ع)", Kind.MOURN),
        // شوال و ذی‌قعده و ذی‌حجه
        H(10, 1, "عید سعید فطر", Kind.JOY),
        H(10, 25, "شهادت امام جعفر صادق (ع)", Kind.MOURN),
        H(11, 1, "ولادت حضرت معصومه (س) و روز دختر", Kind.JOY),
        H(11, 11, "ولادت امام رضا (ع)", Kind.JOY),
        H(11, -1, "شهادت امام محمدتقی (ع)", Kind.MOURN),
        H(12, 1, "سالروز ازدواج امام علی (ع) و حضرت فاطمه (س)", Kind.JOY),
        H(12, 7, "شهادت امام محمد باقر (ع)", Kind.MOURN),
        H(12, 10, "عید سعید قربان", Kind.JOY),
        H(12, 18, "عید سعید غدیر خم", Kind.JOY),
        H(12, 24, "عید مباهله", Kind.JOY)
    )

    private class J(val m: Int, val d: Int, val title: String, val kind: Kind)

    private val SOLAR = listOf(
        J(1, 1, "نوروز؛ سال نو مبارک", Kind.JOY),
        J(3, 14, "رحلت امام خمینی (ره)", Kind.MOURN),
        J(9, 30, "شب یلدا مبارک", Kind.JOY)
    )

    /** Jalali (y,m,d) → epoch day: a close estimate, then a ±3-day check with the app's own converter. */
    private fun jalaliEpoch(jy: Int, jm: Int, jd: Int): Long {
        val before = if (jm <= 7) (jm - 1) * 31 else 186 + (jm - 7) * 30
        val approx = epochDay(jy + 621, 3, 21) + before + (jd - 1)
        for (e in (approx - 3)..(approx + 3)) {
            val c = Calendar.getInstance().apply { timeInMillis = toMillis(e) }
            val j = toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            if (j[0] == jy && j[1] == jm && j[2] == jd) return e
        }
        return -1L
    }

    /** All occasions that END on or after [from] and START on or before [to], sorted by start. */
    fun between(from: Long, to: Long): List<Item> {
        val out = ArrayList<Item>()
        // lunar: scan every lunar month that could touch the window
        val c = Calendar.getInstance().apply { timeInMillis = toMillis(from) }
        val approx = Math.round((from - epochDay(2026, 6, 16)) / SYNODIC).toInt()
        for (n in (hm(1448, 1) + approx - 2)..(hm(1448, 1) + approx + 15)) {
            val s = monthStart(n); val next = monthStart(n + 1)
            if (s > to + 40 || next < from - 40) continue
            val month = (n % 12) + 1
            for (h in LUNAR) if (h.m == month) {
                val day = if (h.d == -1) next - 1 else s + h.d - 1
                val item = Item(h.title, h.kind, day, h.days)
                if (item.end >= from && item.start <= to) out.add(item)
            }
        }
        // solar fixed dates
        val jToday = toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        for (jy in (jToday[0] - 1)..(jToday[0] + 2)) for (s in SOLAR) {
            val e = jalaliEpoch(jy, s.m, s.d)
            if (e >= from && e <= to) out.add(Item(s.title, s.kind, e))
        }
        return out.sortedBy { it.start }
    }

    /** Next [count] occasions starting from [from] (an ongoing one counts), same-day entries are merged. */
    fun upcoming(from: Long, count: Int): List<Item> {
        val list = merge(between(from, from + 200))
        return list.take(count)
    }

    /** The occasion that is happening on [day], or null. Mourning wins if both fall on the same day. */
    fun on(day: Long): Item? {
        val list = between(day, day).filter { it.start <= day && it.end >= day }
        if (list.isEmpty()) return null
        val mourn = list.filter { it.kind == Kind.MOURN }
        val pick = if (mourn.isNotEmpty()) mourn else list
        return if (pick.size == 1) pick[0] else Item(pick.joinToString(" و ") { it.title }, pick[0].kind, day)
    }

    /** Two events on the same day (e.g. Tasua + Arbaeen) are shown as a single row. */
    private fun merge(items: List<Item>): List<Item> {
        val out = ArrayList<Item>()
        for (x in items) {
            val last = out.lastOrNull()
            if (last != null && last.start == x.start && last.days == x.days && last.kind == x.kind)
                out[out.size - 1] = Item(last.title + " و " + x.title, x.kind, x.start, x.days)
            else out.add(x)
        }
        return out
    }
}
