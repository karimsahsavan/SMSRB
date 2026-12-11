package com.heimdall.sms

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import java.util.Random

/** One chat background. [kind] selects the artwork drawn by [ChatBgDrawable]. */
data class ChatWallpaper(val name: String, val kind: Int)

/** Chat backgrounds are painted in code (no bitmaps): crisp on every screen, tiny APK, and each has a light + night version. */
object ChatWallpapers {
    val list = listOf(
        ChatWallpaper("آسمان صبحگاهی", 0),
        ChatWallpaper("غروب رویایی", 1),
        ChatWallpaper("شب ستاره‌ای", 2),
        ChatWallpaper("اقیانوس آرام", 3),
        ChatWallpaper("کوهستان مه‌آلود", 4),
        ChatWallpaper("کریستال", 5),
        ChatWallpaper("اسلیمی", 6),
        ChatWallpaper("گل‌های بهاری", 7),
        ChatWallpaper("حباب‌های رنگی", 8),
        ChatWallpaper("کهکشان", 9),
        ChatWallpaper("شفق قطبی", 10),
        ChatWallpaper("نقطه‌های نرم", 11)
    )
}

class ChatBgDrawable(
    private val kind: Int,
    private val dark: Boolean,
    private val accent: Int,
    /** true = thumbnail: artwork is fitted to the bounds. false = full screen: rendered once, never re-rendered when the keyboard resizes the view. */
    private val fit: Boolean = false
) : Drawable() {

    private var bmp: Bitmap? = null
    private val bp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var u = 1f
    private var W = 1f
    private var H = 1f
    private lateinit var cv: Canvas

    override fun onBoundsChange(b: Rect) {
        super.onBoundsChange(b)
        val w = b.width(); if (w <= 0 || b.height() <= 0) return
        val h = if (fit) b.height() else maxOf(b.height(), Resources.getSystem().displayMetrics.heightPixels)
        val old = bmp
        if (old != null && old.width == w && old.height == h) return
        old?.recycle()
        bmp = try { render(w, h) } catch (e: Throwable) { null }
    }

    override fun draw(c: Canvas) {
        val b = bmp ?: run { c.drawColor(C.BG); return }
        if (fit) c.drawBitmap(b, null, bounds, bp)
        else { c.save(); c.clipRect(bounds); c.drawBitmap(b, bounds.left.toFloat(), bounds.top.toFloat(), bp); c.restore() }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE

    // ───────────── helpers ─────────────

    private fun col(s: String) = Color.parseColor(s)
    private fun pick(l: String, d: String) = Color.parseColor(if (dark) d else l)
    private fun withA(c: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
    private fun mixc(a: Int, b: Int, f: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt().coerceIn(0, 255),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt().coerceIn(0, 255),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt().coerceIn(0, 255))
    private fun sin(x: Float) = Math.sin(x.toDouble()).toFloat()
    private fun cos(x: Float) = Math.cos(x.toDouble()).toFloat()

    private fun vgrad(colors: IntArray, y0: Float = 0f, y1: Float = H) {
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, y0, 0f, y1, colors, null, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, H, p); p.shader = null
    }

    private fun dgrad(c0: Int, c1: Int) {
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, 0f, W, H, c0, c1, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, H, p); p.shader = null
    }

    /** Soft glowing disc that fades to nothing at its edge. */
    private fun glow(cx: Float, cy: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(cx, cy, r, color, withA(color, 0), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, p); p.shader = null
    }

    private fun disc(cx: Float, cy: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color
        cv.drawCircle(cx, cy, r, p)
    }

    private fun ridge(base: Float, amp: Float, freq: Float, ph: Float, color: Int, pointy: Boolean) {
        val path = Path(); path.moveTo(0f, H)
        var x = 0f; val step = 4f * u
        while (x <= W + step) {
            val a = sin(x * freq + ph); val b = sin(x * freq * 2.3f + ph * 1.7f)
            val y = if (pointy) base - amp * (1f - Math.abs(a)) - amp * 0.35f * (1f - Math.abs(b)) + amp
                    else base + amp * a + amp * 0.5f * b
            path.lineTo(x, y); x += step
        }
        path.lineTo(W, H); path.close()
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color
        cv.drawPath(path, p)
    }

    private fun stars(rnd: Random, n: Int, maxY: Float, maxR: Float, baseA: Int) {
        for (i in 0 until n) {
            val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * maxY
            val r = (0.35f + rnd.nextFloat() * maxR) * u
            val a = (baseA * (0.35f + rnd.nextFloat() * 0.65f)).toInt()
            disc(x, y, r, Color.argb(a, 255, 250, 235))
        }
    }

    private fun sparkle(x: Float, y: Float, r: Float, color: Int) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 0.9f * u; p.color = color
        cv.drawLine(x - r, y, x + r, y, p); cv.drawLine(x, y - r, x, y + r, p)
        p.strokeWidth = 0.6f * u
        cv.drawLine(x - r * 0.5f, y - r * 0.5f, x + r * 0.5f, y + r * 0.5f, p)
        cv.drawLine(x - r * 0.5f, y + r * 0.5f, x + r * 0.5f, y - r * 0.5f, p)
    }

    private fun render(w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        cv = Canvas(b); W = w.toFloat(); H = h.toFloat(); u = W / 360f
        val rnd = Random(kind * 7919L + 13L)
        when (kind) {
            0 -> sky(rnd); 1 -> sunset(rnd); 2 -> night(rnd); 3 -> ocean(rnd)
            4 -> mountains(rnd); 5 -> crystal(rnd); 6 -> islamic(); 7 -> floral(rnd)
            8 -> bokeh(rnd); 9 -> galaxy(rnd); 10 -> aurora(rnd); else -> dots()
        }
        return b
    }

    // ───────────── designs ─────────────

    /** 0 · soft pastel morning sky with fluffy clouds */
    private fun sky(rnd: Random) {
        vgrad(intArrayOf(pick("#FFE9F4", "#151A37"), pick("#E8EFFF", "#222A55"), pick("#D3F0FF", "#31386B")))
        glow(W * 0.82f, H * 0.12f, 150f * u, pick("#FFF0C2", "#6A74C8").let { withA(it, if (dark) 90 else 200) })
        for (i in 0 until 9) {
            val cx = rnd.nextFloat() * W; val cy = H * (0.06f + rnd.nextFloat() * 0.8f)
            val r = (16f + rnd.nextFloat() * 20f) * u
            val c = if (dark) Color.argb(34, 150, 165, 255) else Color.argb(170, 255, 255, 255)
            p.reset(); p.isAntiAlias = true; p.color = c
            for (k in 0 until 5) cv.drawCircle(cx + (k - 2) * r * 0.85f, cy + (if (k % 2 == 0) 0f else -r * 0.45f), r * (if (k == 2) 1.25f else 0.9f), p)
            val base = RectF(cx - r * 2.3f, cy - r * 0.1f, cx + r * 2.3f, cy + r * 0.8f)
            cv.drawRoundRect(base, r * 0.4f, r * 0.4f, p)
        }
    }

    /** 1 · dreamy sunset over dunes */
    private fun sunset(rnd: Random) {
        vgrad(intArrayOf(pick("#B7A2F3", "#1C1340"), pick("#FFB3A5", "#5A2D70"), pick("#FFE2A6", "#C4586B")))
        glow(W * 0.5f, H * 0.62f, 230f * u, withA(pick("#FFF1B8", "#FFB06B"), if (dark) 150 else 210))
        disc(W * 0.5f, H * 0.62f, 52f * u, pick("#FFF6CF", "#FFC27D"))
        ridge(H * 0.74f, 14f * u, 0.011f / u * 3f, 1.0f, pick("#F6A29E", "#4A2260"), false)
        ridge(H * 0.82f, 16f * u, 0.009f / u * 3f, 3.1f, pick("#E5798D", "#341A4F"), false)
        ridge(H * 0.91f, 14f * u, 0.013f / u * 3f, 5.2f, pick("#B85A8C", "#201238"), false)
        stars(rnd, if (dark) 50 else 0, H * 0.45f, 1.1f, 200)
    }

    /** 2 · starry night with a crescent moon */
    private fun night(rnd: Random) {
        vgrad(intArrayOf(col("#080D2B"), col("#14205A"), pick("#2B2F7C", "#1B2260")))
        glow(W * 0.78f, H * 0.14f, 120f * u, withA(col("#FFF1B8"), 90))
        stars(rnd, 150, H * 0.8f, 1.3f, 230)
        for (i in 0 until 7) sparkle(rnd.nextFloat() * W, rnd.nextFloat() * H * 0.6f, (3f + rnd.nextFloat() * 3f) * u, Color.argb(220, 255, 244, 205))
        val moon = Path().apply { addCircle(W * 0.78f, H * 0.14f, 26f * u, Path.Direction.CW) }
        val cut = Path().apply { addCircle(W * 0.78f + 12f * u, H * 0.14f - 7f * u, 23f * u, Path.Direction.CW) }
        moon.op(cut, Path.Op.DIFFERENCE)
        p.reset(); p.isAntiAlias = true; p.color = col("#FFF4C9"); cv.drawPath(moon, p)
        ridge(H * 0.9f, 16f * u, 0.012f / u * 3f, 0.7f, col("#0C1340"), false)
        ridge(H * 0.96f, 12f * u, 0.016f / u * 3f, 2.4f, col("#070B2A"), false)
    }

    /** 3 · calm ocean waves */
    private fun ocean(rnd: Random) {
        vgrad(intArrayOf(pick("#E8F8FF", "#0A1B36"), pick("#C2EAFB", "#0E3560"), pick("#86D0F0", "#127096")))
        glow(W * 0.25f, H * 0.12f, 130f * u, withA(pick("#FFFFFF", "#7FB8FF"), if (dark) 60 else 220))
        val ls = if (dark) arrayOf("#14507A", "#0F4468", "#0C3856", "#092D47", "#062237")
                 else arrayOf("#A6E0F6", "#7BCDEF", "#4FB5E3", "#3399D2", "#2381BE")
        for (i in 0 until 5) {
            val base = H * (0.36f + i * 0.13f)
            ridge(base, (9f + i * 2.5f) * u, (0.016f - i * 0.0008f) / u * 3f, i * 1.9f, withA(col(ls[i]), if (dark) 215 else 185), false)
        }
        for (i in 0 until 18) {   // sun glints
            val x = rnd.nextFloat() * W; val y = H * (0.4f + rnd.nextFloat() * 0.5f)
            p.reset(); p.isAntiAlias = true; p.color = Color.argb(if (dark) 40 else 120, 255, 255, 255)
            cv.drawRoundRect(RectF(x, y, x + (10f + rnd.nextFloat() * 18f) * u, y + 1.4f * u), u, u, p)
        }
    }

    /** 4 · layered misty mountains */
    private fun mountains(rnd: Random) {
        vgrad(intArrayOf(pick("#FFF1E2", "#121A35"), pick("#E1EEF8", "#27345E")))
        glow(W * 0.3f, H * 0.2f, 120f * u, withA(pick("#FFE2B0", "#7C8CFF"), if (dark) 60 else 170))
        val cs = if (dark) arrayOf("#34447A", "#2A396A", "#202C58", "#161F42") else arrayOf("#CFDCEA", "#AFC4DA", "#8BA8C4", "#657F9E")
        for (i in 0 until 4) {
            val base = H * (0.42f + i * 0.14f)
            ridge(base, (34f - i * 5f) * u, (0.011f + i * 0.003f) / u * 3f, rnd.nextFloat() * 6f, col(cs[i]), true)
            // mist between ridges
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(0f, base, 0f, base + 90f * u,
                withA(pick("#FFFFFF", "#8FA2E0"), if (dark) 38 else 120), withA(pick("#FFFFFF", "#8FA2E0"), 0), Shader.TileMode.CLAMP)
            cv.drawRect(0f, base, W, base + 90f * u, p); p.shader = null
        }
    }

    /** 5 · faceted crystal, tinted with the chosen theme colour */
    private fun crystal(rnd: Random) {
        val base = if (dark) mixc(accent, col("#0E1218"), 0.72f) else mixc(accent, Color.WHITE, 0.80f)
        cv.drawColor(base)
        val cell = 48f * u
        val cols = (W / cell).toInt() + 2; val rows = (H / cell).toInt() + 2
        val px = Array(rows + 1) { FloatArray(cols + 1) }; val py = Array(rows + 1) { FloatArray(cols + 1) }
        for (r in 0..rows) for (c in 0..cols) {
            px[r][c] = c * cell + (if (c == 0 || c == cols) 0f else (rnd.nextFloat() - 0.5f) * cell * 0.7f) - cell * 0.5f
            py[r][c] = r * cell + (if (r == 0 || r == rows) 0f else (rnd.nextFloat() - 0.5f) * cell * 0.7f) - cell * 0.5f
        }
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
        val path = Path()
        for (r in 0 until rows) for (c in 0 until cols) {
            for (t in 0..1) {
                path.reset()
                if (t == 0) { path.moveTo(px[r][c], py[r][c]); path.lineTo(px[r][c + 1], py[r][c + 1]); path.lineTo(px[r + 1][c], py[r + 1][c]) }
                else { path.moveTo(px[r][c + 1], py[r][c + 1]); path.lineTo(px[r + 1][c + 1], py[r + 1][c + 1]); path.lineTo(px[r + 1][c], py[r + 1][c]) }
                path.close()
                val f = 0.93f + rnd.nextFloat() * 0.14f
                p.color = withA(if (f >= 1f) mixc(base, Color.WHITE, (f - 1f) * (if (dark) 0.9f else 1.6f)) else shade(base, f), 255)
                cv.drawPath(path, p)
            }
        }
        p.shader = LinearGradient(0f, 0f, W, H, withA(Color.WHITE, if (dark) 10 else 70), withA(accent, if (dark) 40 else 26), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, H, p); p.shader = null
    }

    /** 6 · Persian eight-pointed star lattice */
    private fun islamic() {
        val bg = if (dark) mixc(accent, col("#0E1218"), 0.86f) else mixc(accent, Color.WHITE, 0.90f)
        cv.drawColor(bg)
        val line = if (dark) mixc(accent, Color.WHITE, 0.25f) else mixc(accent, col("#101828"), 0.10f)
        val t = 64f * u
        val rr = t * 0.44f
        val star = Path().apply {
            for (k in 0 until 16) {
                val a = k * Math.PI.toFloat() / 8f - Math.PI.toFloat() / 2f
                val r = if (k % 2 == 0) rr else rr * 0.62f
                val x = r * cos(a); val y = r * sin(a)
                if (k == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        val diamond = Path().apply { moveTo(0f, -t * 0.17f); lineTo(t * 0.17f, 0f); lineTo(0f, t * 0.17f); lineTo(-t * 0.17f, 0f); close() }
        var j = -1
        while (j * t < H + t) {
            var i = -1
            while (i * t < W + t) {
                val cx = i * t; val cy = j * t
                cv.save(); cv.translate(cx, cy)
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = withA(line, if (dark) 22 else 30); cv.drawPath(star, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * u; p.strokeJoin = Paint.Join.ROUND; p.color = withA(line, if (dark) 120 else 110); cv.drawPath(star, p)
                p.strokeWidth = 0.9f * u; p.color = withA(line, if (dark) 80 else 80); cv.drawCircle(0f, 0f, rr * 0.33f, p)
                cv.restore()
                cv.save(); cv.translate(cx + t / 2f, cy + t / 2f)
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = withA(line, if (dark) 50 else 55); cv.drawPath(diamond, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 0.9f * u; p.color = withA(line, if (dark) 110 else 95); cv.drawPath(diamond, p)
                cv.restore()
                // thin connecting lattice
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 0.7f * u; p.color = withA(line, if (dark) 55 else 55)
                cv.drawLine(cx + rr, cy, cx + t - rr, cy, p); cv.drawLine(cx, cy + rr, cx, cy + t - rr, p)
                i++
            }
            j++
        }
        // soft vignette so the pattern fades gently toward the middle where messages sit
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(W / 2f, H / 2f, H * 0.62f, withA(bg, if (dark) 120 else 150), withA(bg, 0), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, W, H, p); p.shader = null
    }

    /** 7 · scattered spring flowers and leaves */
    private fun floral(rnd: Random) {
        vgrad(intArrayOf(pick("#FFF7F2", "#16131F"), pick("#F8EEFA", "#1E1A2B")))
        val leaf = if (dark) col("#2F6B57") else col("#9FDDB8")
        for (i in 0 until 70) {
            val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * H
            cv.save(); cv.translate(x, y); cv.rotate(rnd.nextFloat() * 360f)
            p.reset(); p.isAntiAlias = true; p.color = withA(leaf, if (dark) 90 else 150)
            cv.drawOval(RectF(-9f * u, -3.4f * u, 9f * u, 3.4f * u), p)
            cv.restore()
        }
        val pet = arrayOf("#FFB5C8", "#FFD6A3", "#C8B6FF", "#A8E6D2", "#FFEFA6", "#9FD0FF")
        for (i in 0 until 40) {
            val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * H
            val r = (6f + rnd.nextFloat() * 7f) * u
            val pc = col(pet[rnd.nextInt(pet.size)])
            cv.save(); cv.translate(x, y); cv.rotate(rnd.nextFloat() * 72f)
            p.reset(); p.isAntiAlias = true; p.color = withA(pc, if (dark) 110 else 200)
            for (k in 0 until 5) { cv.save(); cv.rotate(k * 72f); cv.drawCircle(0f, -r * 0.95f, r * 0.72f, p); cv.restore() }
            p.color = if (dark) col("#E6C66B") else col("#F5B81C"); cv.drawCircle(0f, 0f, r * 0.5f, p)
            cv.restore()
        }
    }

    /** 8 · colourful bokeh bubbles */
    private fun bokeh(rnd: Random) {
        dgrad(pick("#FFE0EC", "#1B1034"), pick("#CFF4EE", "#0E3A44"))
        val cs = arrayOf("#FF8FB1", "#8FB4FF", "#7FE3CF", "#FFD27A", "#C6A2FF", "#8FE0FF")
        for (i in 0 until 26) {
            val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * H
            val r = (14f + rnd.nextFloat() * 52f) * u
            val c = col(cs[rnd.nextInt(cs.size)])
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = withA(c, if (dark) 40 else 70); cv.drawCircle(x, y, r, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * u; p.color = withA(c, if (dark) 110 else 130); cv.drawCircle(x, y, r, p)
            p.style = Paint.Style.FILL; p.color = withA(Color.WHITE, if (dark) 22 else 70); cv.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.28f, p)
        }
    }

    /** 9 · galaxy with nebula clouds */
    private fun galaxy(rnd: Random) {
        cv.drawColor(col("#060813"))
        glow(W * 0.18f, H * 0.22f, W * 0.95f, Color.argb(120, 190, 55, 215))
        glow(W * 0.88f, H * 0.46f, W * 1.0f, Color.argb(110, 47, 107, 255))
        glow(W * 0.3f, H * 0.82f, W * 0.9f, Color.argb(80, 23, 195, 178))
        glow(W * 0.75f, H * 0.08f, W * 0.6f, Color.argb(70, 255, 120, 170))
        stars(rnd, 260, H, 1.5f, 235)
        for (i in 0 until 10) sparkle(rnd.nextFloat() * W, rnd.nextFloat() * H, (3f + rnd.nextFloat() * 4f) * u, Color.argb(210, 255, 255, 255))
    }

    /** 10 · northern lights over dark hills */
    private fun aurora(rnd: Random) {
        vgrad(intArrayOf(col("#040A1C"), col("#0A1B38"), col("#0F3048")))
        stars(rnd, 100, H * 0.7f, 1.1f, 220)
        val cs = arrayOf("#3DFFA8", "#29D3FF", "#9B6BFF", "#59FFC7")
        for (k in 0 until 4) {
            val c = col(cs[k]); val top = H * (0.16f + k * 0.07f); val band = H * 0.32f
            val path = Path()
            var x = 0f; val step = 6f * u
            path.moveTo(0f, top + band)
            val pts = ArrayList<Float>()
            while (x <= W + step) { pts.add(top + 26f * u * sin(x * 0.012f / u * 3f + k * 1.7f) + 14f * u * sin(x * 0.027f / u * 3f + k)); x += step }
            x = 0f; for (y in pts) { path.lineTo(x, y); x += step }
            x -= step; path.lineTo(x, top + band + 30f * u)
            for (n in pts.indices.reversed()) { path.lineTo(n * step, pts[n] + band) }
            path.close()
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(0f, top - 20f * u, 0f, top + band, intArrayOf(withA(c, 0), withA(c, 120), withA(c, 0)), floatArrayOf(0f, 0.28f, 1f), Shader.TileMode.CLAMP)
            cv.drawPath(path, p); p.shader = null
        }
        ridge(H * 0.9f, 18f * u, 0.011f / u * 3f, 0.4f, col("#060D1D"), false)
        ridge(H * 0.96f, 12f * u, 0.017f / u * 3f, 2.0f, col("#030813"), false)
    }

    /** 11 · quiet dotted paper in the theme colour */
    private fun dots() {
        val c0 = if (dark) mixc(accent, col("#0E1218"), 0.90f) else mixc(accent, Color.WHITE, 0.93f)
        val c1 = if (dark) mixc(accent, col("#0E1218"), 0.78f) else mixc(accent, Color.WHITE, 0.82f)
        vgrad(intArrayOf(c0, c1))
        glow(W * 0.85f, H * 0.1f, 170f * u, withA(accent, if (dark) 50 else 46))
        glow(W * 0.1f, H * 0.9f, 190f * u, withA(accent, if (dark) 40 else 36))
        val s = 24f * u
        var j = 0; var y = s / 2f
        while (y < H + s) {
            var x = if (j % 2 == 0) s / 2f else s
            while (x < W + s) { disc(x, y, 1.6f * u, withA(accent, if (dark) 95 else 85)); x += s }
            y += s * 0.86f; j++
        }
    }
}
