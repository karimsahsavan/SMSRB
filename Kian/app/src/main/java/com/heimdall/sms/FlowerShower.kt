package com.heimdall.sms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import java.util.Calendar
import java.util.Random

/**
 * A full-screen, touch-transparent flower shower for joyful days.
 *
 *  • big flowers drift down slowly from the top of the phone, tumbling and fluttering like real petals;
 *  • a wind that changes direction every few seconds carries them (with faint wind streaks and loose petals);
 *  • a flower that meets a contact's avatar lands on the head, rests there like a little crown, then slips off
 *    and hops down to the next contact;
 *  • whatever reaches the bottom builds a natural heap on top of the navigation bar (kept for the whole day).
 */
class FlowerShowerView(c: Context) : View(c) {
    private val u = dp(1).toFloat()
    private val rnd = Random()
    private val pile = FlowerPile()
    private val flying = ArrayList<FlowerPile.F>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val fx = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val oval = android.graphics.RectF()

    /** The message list whose avatars ("heads") catch the flowers. */
    var rv: RecyclerView? = null
    /** The floating bottom bar: the heap grows on its top edge. */
    var nav: View? = null

    private var shown = false
    private var configured = false
    private var lastT = 0L
    private var clock = rnd.nextFloat() * 200f
    private var windN = 0f                  // -1 (blowing left) … +1 (blowing right)
    private var spawnAcc = 0f
    private var groundNow = 0f
    private var pileDay = ""
    private var lastSaved = 0
    private var dayCheckAt = 0L

    // avatars currently on screen (the "heads")
    private val maxHeads = 24
    private val hView = arrayOfNulls<View>(maxHeads)
    private val hX = FloatArray(maxHeads)
    private val hY = FloatArray(maxHeads)
    private val hR = FloatArray(maxHeads)
    private val hCount = IntArray(maxHeads)
    private var nHeads = 0
    private val loc = IntArray(2)
    private val oloc = IntArray(2)
    private val rloc = IntArray(2)

    private class Spark(var x: Float, var y: Float, var t: Float, val s: Float)
    private class Streak(var x: Float, val y: Float, val len: Float, val k: Float, val ph: Float)
    private class Petal(var x: Float, var y: Float, var ph: Float, val sz: Float, val col: Int, val k: Float)

    private val sparks = ArrayList<Spark>()
    private val streaks = ArrayList<Streak>()
    private val petals = ArrayList<Petal>()
    private val petalCols = intArrayOf(0xFFFFB3CF.toInt(), 0xFFFF8FB3.toInt(), 0xFFFFD0E0.toInt(), 0xFFFFC2A8.toInt(), 0xFFFFE08A.toInt())

    init { visibility = GONE }

    private fun sinF(x: Float) = Math.sin(x.toDouble()).toFloat()
    private fun cosF(x: Float) = Math.cos(x.toDouble()).toFloat()

    fun setShown(on: Boolean) {
        if (on == shown) return
        shown = on
        visibility = if (on) VISIBLE else GONE
        if (!on) {
            for (i in 0 until maxHeads) hView[i] = null
            for (f in flying) { f.perch = null; f.skip = null }
            flying.clear(); sparks.clear(); nHeads = 0
        }
        lastT = 0L
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        streaks.clear(); petals.clear()
        if (w <= 0 || h <= 0) return
        for (i in 0 until 9) {
            streaks.add(Streak(rnd.nextFloat() * w, h * (.08f + rnd.nextFloat() * .8f),
                (60f + rnd.nextFloat() * 90f) * u, .6f + rnd.nextFloat() * .8f, rnd.nextFloat() * 6.28f))
        }
        for (i in 0 until 16) {
            petals.add(Petal(rnd.nextFloat() * w, rnd.nextFloat() * h, rnd.nextFloat() * 6.28f,
                (4.5f + rnd.nextFloat() * 4f) * u, petalCols[rnd.nextInt(petalCols.size)], rnd.nextFloat()))
        }
    }

    /** A flower tossed up from the stickman's basket (coordinates are inside [from], the banner). */
    fun toss(from: View, lx: Float, ly: Float, side: Float, rng: Random) {
        if (!shown || !configured || flying.size >= 60) return
        from.getLocationInWindow(loc); getLocationInWindow(oloc)
        val f = pile.newFlower(rng, loc[0] - oloc[0] + lx, loc[1] - oloc[1] + ly)
        initFlight(f)
        f.vx = side * (50f + rng.nextFloat() * 70f) * u
        f.vy = -(150f + rng.nextFloat() * 70f) * u
        flying.add(f)
    }

    private fun initFlight(f: FlowerPile.F) {
        val leaf = f.kind == FlowerArt.LEAF
        f.phase = rnd.nextFloat() * 6.28f
        f.freq = (if (leaf) 1.5f else .9f) + rnd.nextFloat() * .7f
        f.sway = (7f + rnd.nextFloat() * 9f) * u
        f.windK = (if (leaf) 1.1f else .72f) + rnd.nextFloat() * .3f
        f.term = (26f + rnd.nextFloat() * 18f) * u * (if (leaf) .85f else 1f)
    }

    private fun spawn() {
        if (flying.size >= 46) return
        val w = width.toFloat()
        val f = pile.newFlower(rnd, 0f, 0f)
        initFlight(f)
        // the upwind side gets more flowers, so the wind carries them across the whole screen
        f.x = (rnd.nextFloat() * w - windN * w * .3f).coerceIn(-w * .25f, w * 1.25f)
        f.y = -f.size
        f.vy = f.term * .4f
        f.vx = windN * 62f * u * f.windK
        flying.add(f)
    }

    /** Wind strength in [-1, 1]: slow swells that change direction now and then, with short gusts on top. */
    private fun windAt(t: Float): Float {
        val a = .62f * sinF(t * .16f + .4f) + .3f * sinF(t * .47f + 1.9f)
        val gust = .5f + .5f * sinF(t * .09f + 2f)
        val b = .22f * sinF(t * 1.13f + 4.1f) * gust
        return (a + b).coerceIn(-1f, 1f)
    }

    private fun groundY(): Float {
        val n = nav
        return if (n != null && n.top > 0) n.top.toFloat() + 3f * u else height - 96f * u
    }

    private fun dayKey(): String {
        val c = Calendar.getInstance()
        return (c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)).toString()
    }

    /** New day → empty heap; same day after a restart → the heap that had built up is rebuilt instantly. */
    private fun syncPile(now: Long) {
        if (!pile.needsRestore && now - dayCheckAt < 1000L) return
        dayCheckAt = now
        val day = dayKey()
        if (day == pileDay && !pile.needsRestore) return
        val sp = context.getSharedPreferences("celebration", 0)
        val n = if (sp.getString("day", "") == day) sp.getInt("n", 0) else 0
        if (sp.getString("day", "") != day) sp.edit().putString("day", day).putInt("n", 0).apply()
        pileDay = day
        pile.restore(n, day.hashCode().toLong())
        lastSaved = pile.landedTotal
    }

    private fun indexOfHead(v: View?): Int {
        if (v == null) return -1
        for (i in 0 until nHeads) if (hView[i] === v) return i
        return -1
    }

    /** Reads where every visible contact avatar is right now. */
    private fun collectHeads() {
        nHeads = 0
        val list = rv ?: return
        getLocationInWindow(oloc); list.getLocationInWindow(rloc)
        val top = (rloc[1] - oloc[1]).toFloat()
        for (i in 0 until list.childCount) {
            if (nHeads >= maxHeads) break
            val vh = list.getChildViewHolder(list.getChildAt(i)) as? RowAdapter.VH ?: continue
            val av = vh.av
            if (!av.isShown || av.width == 0) continue
            av.getLocationInWindow(loc)
            val r = av.width * .5f
            val cx = loc[0] - oloc[0] + r
            val cy = loc[1] - oloc[1] + av.height * .5f
            if (cy - r < top + 2f * u) continue                 // scrolled under the banner
            if (cy - r > groundNow - 6f * u) continue           // hidden behind the bottom bar
            hView[nHeads] = av; hX[nHeads] = cx; hY[nHeads] = cy; hR[nHeads] = r; hCount[nHeads] = 0
            nHeads++
        }
        for (f in flying) {
            val i = indexOfHead(f.perch)
            if (i >= 0) hCount[i]++
        }
    }

    private fun addSparkles(x: Float, y: Float, n: Int) {
        for (k in 0 until n) {
            if (sparks.size >= 30) return
            sparks.add(Spark(x + (rnd.nextFloat() - .5f) * 30f * u, y + (rnd.nextFloat() - .5f) * 22f * u - 6f * u,
                -rnd.nextFloat() * .2f, (3f + rnd.nextFloat() * 3.5f) * u))
        }
    }

    private fun perchOn(f: FlowerPile.F, i: Int, s: Float) {
        f.perch = hView[i]
        f.pAng = Math.asin(s.coerceIn(-.95f, .95f).toDouble()).toFloat()
        f.pDir = if (Math.abs(f.pAng) < .1f) (if (rnd.nextBoolean()) 1f else -1f) else Math.signum(f.pAng)
        f.pLife = 3.5f + rnd.nextFloat() * 4.5f
        f.pW = 0f; f.vx = 0f; f.vy = 0f
        hCount[i]++
        addSparkles(f.x, f.y, 3)
    }

    /** The flower rests on the head (follows it while the list scrolls), then slips off and falls on. */
    private fun stepPerched(f: FlowerPile.F, dt: Float) {
        val i = indexOfHead(f.perch)
        if (i < 0) { f.skip = f.perch; f.perch = null; f.vx = 0f; f.vy = f.term * .6f; return }
        val r = hR[i]
        val ws = Math.abs(windN)
        f.pLife -= dt * (1f + ws * 2.5f)
        var dir = f.pDir
        if (ws > .55f) dir = Math.signum(windN)       // a strong gust blows it off to its own side
        if (f.pLife <= 0f) {
            f.pW += dir * 1.5f * dt
            f.pAng += f.pW * dt
        } else {
            f.pAng += cosF(f.phase * 1.4f) * (.05f + .12f * ws) * dt      // gentle rocking in the breeze
        }
        if (Math.abs(f.pAng) > 1.2f) {
            val sp = Math.abs(f.pW) * r
            f.skip = f.perch; f.perch = null
            f.vx = Math.signum(f.pAng) * (14f * u + sp * .5f)
            f.vy = 10f * u + sp * .3f
            return
        }
        val rr = r * .98f
        f.x = hX[i] + rr * sinF(f.pAng)
        f.y = hY[i] - rr * cosF(f.pAng)
        f.rot = Math.toDegrees(f.pAng.toDouble()).toFloat() + sinF(f.phase) * 4f
    }

    private fun stepWorld(dt: Float) {
        clock += dt
        windN = windAt(clock)
        val wv = windN * 62f * u
        val w = width.toFloat()
        collectHeads()

        spawnAcc += dt * (1.1f + Math.abs(windN) * .6f)
        while (spawnAcc >= 1f) { spawnAcc -= 1f; spawn() }

        val it = flying.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.phase += dt * f.freq
            if (f.perch != null) { stepPerched(f, dt); continue }
            val oldY = f.y
            val glide = 1f + .22f * sinF(f.phase * 1.7f)
            f.vy += (f.term * glide - f.vy) * Math.min(1f, 1.7f * dt)
            f.vx += (wv * f.windK + cosF(f.phase) * f.sway - f.vx) * Math.min(1f, 1.3f * dt)
            f.y += f.vy * dt
            f.x += f.vx * dt
            f.rot += f.spin * dt * .25f
            if (f.x < -w * .6f || f.x > w * 1.6f || f.y > height + f.size) { it.remove(); continue }
            if (f.vy > 0f) {
                // landing on a contact's head?
                val hs = f.size * .26f
                for (i in 0 until nHeads) {
                    if (hView[i] === f.skip || hCount[i] >= 2) continue
                    val r = hR[i]
                    val dx = f.x - hX[i]
                    if (Math.abs(dx) > r * .86f) continue
                    val top = hY[i] - Math.sqrt((r * r - dx * dx).toDouble()).toFloat()
                    if (oldY + hs <= top + 2f * u && f.y + hs >= top) { perchOn(f, i, dx / r); break }
                }
                if (f.perch != null) continue
                // reached the heap at the bottom?
                val surface = pile.surfaceY(f.x)
                if (f.y + f.size * .12f >= surface) {
                    it.remove(); pile.accept(f); addSparkles(f.x, surface - f.size * .3f, 1); continue
                }
            }
        }
        pile.step(dt)
        if (pile.landedTotal - lastSaved >= 6) {
            lastSaved = pile.landedTotal
            context.getSharedPreferences("celebration", 0).edit().putString("day", pileDay).putInt("n", lastSaved).apply()
        }

        // sparkles
        val si = sparks.iterator()
        while (si.hasNext()) { val s = si.next(); s.t += dt / .8f; if (s.t >= 1f) si.remove() }
        // wind streaks and loose petals
        val h = height.toFloat()
        for (s in streaks) {
            s.x += windN * 260f * u * s.k * dt
            if (s.x > w + s.len) s.x = -s.len else if (s.x < -s.len) s.x = w + s.len
        }
        for (p in petals) {
            p.ph += dt * (1.8f + p.k)
            p.y += (16f + 14f * p.k) * u * dt
            p.x += (windN * 70f * u * (.8f + .5f * p.k) + cosF(p.ph) * 12f * u) * dt
            if (p.y > h + 10f * u || p.x < -40f * u || p.x > w + 40f * u) {
                p.y = -8f * u; p.x = (rnd.nextFloat() * w - windN * w * .3f).coerceIn(-20f * u, w + 20f * u)
            }
        }
    }

    private fun drawStreaks(cv: Canvas) {
        val a = ((Math.abs(windN) - .18f) / .82f).coerceIn(0f, 1f)
        if (a <= 0f) return
        val dir = if (windN >= 0f) 1f else -1f
        fx.style = Paint.Style.STROKE; fx.strokeWidth = 1.4f * u; fx.strokeCap = Paint.Cap.ROUND
        fx.color = tint(if (C.DARK) 0xFFBFD6FF.toInt() else 0xFF8FA5BA.toInt(), (a * 85f).toInt())
        for (s in streaks) {
            val x0 = s.x; val x1 = s.x - dir * s.len
            val w1 = 5f * u * sinF(s.ph + clock * 1.2f); val w2 = 5f * u * sinF(s.ph + clock * 1.2f + 2f)
            path.reset()
            path.moveTo(x1, s.y)
            path.cubicTo(x1 + dir * s.len * .3f, s.y - w1, x0 - dir * s.len * .3f, s.y + w2, x0, s.y + 2f * u * cosF(s.ph))
            cv.drawPath(path, fx)
        }
    }

    private fun drawPetals(cv: Canvas) {
        fx.style = Paint.Style.FILL
        for (p in petals) {
            fx.color = tint(p.col, 200)
            cv.save()
            cv.translate(p.x, p.y)
            cv.rotate(Math.toDegrees(p.ph.toDouble()).toFloat() * .6f + windN * 25f)
            cv.scale(1f, .25f + .75f * Math.abs(cosF(p.ph * 1.3f)))
            oval.set(-p.sz, -p.sz * .55f, p.sz, p.sz * .55f)
            cv.drawOval(oval, fx)
            cv.restore()
        }
    }

    private fun drawFlower(cv: Canvas, f: FlowerPile.F) {
        val bmp = FlowerArt.get(f.kind, f.color)
        val s = f.size / bmp.width
        var sx = 1f
        var rot = f.rot
        if (f.perch == null) {
            sx = .72f + .28f * cosF(f.phase * 1.35f + 1f)       // tumbling in the air
            rot += sinF(f.phase) * 24f
        }
        cv.save()
        cv.translate(f.x, f.y); cv.rotate(rot); cv.scale(s * sx, s)
        cv.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        cv.restore()
    }

    private fun drawSparks(cv: Canvas) {
        fx.style = Paint.Style.STROKE; fx.strokeWidth = 1.3f * u; fx.strokeCap = Paint.Cap.ROUND
        for (s in sparks) {
            if (s.t < 0f) continue
            val a = sinF(s.t * 3.1416f)
            fx.color = tint(0xFFFFC94D.toInt(), (235f * a).toInt())
            val r = s.s * (.5f + a * .6f)
            cv.drawLine(s.x - r, s.y, s.x + r, s.y, fx)
            cv.drawLine(s.x, s.y - r, s.x, s.y + r, fx)
            fx.color = tint(0xFFFFFFFF.toInt(), (200f * a).toInt())
            cv.drawLine(s.x - r * .5f, s.y - r * .5f, s.x + r * .5f, s.y + r * .5f, fx)
            cv.drawLine(s.x - r * .5f, s.y + r * .5f, s.x + r * .5f, s.y - r * .5f, fx)
        }
    }

    override fun onDraw(cv: Canvas) {
        if (!shown || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        val dt = if (lastT == 0L) .016f else Math.min(.05f, (now - lastT) / 1000f)
        lastT = now
        groundNow = groundY()
        pile.configure(width.toFloat(), groundNow, u, -1f, -1f)
        configured = true
        syncPile(now)
        stepWorld(dt)

        drawStreaks(cv)
        drawPetals(cv)
        pile.draw(cv, paint)
        paint.alpha = 255
        for (f in flying) drawFlower(cv, f)
        drawSparks(cv)
        postInvalidateOnAnimation()
    }
}
