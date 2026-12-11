package com.heimdall.sms

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.Random

/**
 * Pre-rendered, lifelike flowers (drawn once into bitmaps, so a few hundred of them cost almost nothing per frame).
 * Every petal is shaded from a dark base to a light rim, casts a soft shadow on the layer below it, and the whole
 * flower sits on a gentle drop shadow, so the flowers look rounded and three-dimensional instead of flat.
 */
object FlowerArt {
    const val ROSE = 0
    const val DAISY = 1
    const val SAKURA = 2
    const val PEONY = 3
    const val FORGET = 4
    const val LEAF = 5

    /** The flower itself fills this share of its bitmap; the rest is room for the soft drop shadow. */
    const val FILL = .9f

    private val cache = HashMap<String, Bitmap>()

    // Natural, warm colours (the way real roses, peonies and blossoms look): no neon, no violet.
    private val roseCols = intArrayOf(0xFFC62835.toInt(), 0xFFD8434F.toInt(), 0xFFE8768A.toInt(),
        0xFFF2A28C.toInt(), 0xFFF7E2D2.toInt(), 0xFFE9893F.toInt(), 0xFFF0BE4E.toInt())
    private val peonyCols = intArrayOf(0xFFF2A0B8.toInt(), 0xFFE5789B.toInt(), 0xFFF8C6D2.toInt(), 0xFFD9607F.toInt())
    private val sakuraCols = intArrayOf(0xFFF8C8D4.toInt(), 0xFFFBDDE4.toInt(), 0xFFF2AFC0.toInt())
    private val daisyCols = intArrayOf(0xFFFFFDF7.toInt(), 0xFFFFF0C4.toInt())
    private val forgetCols = intArrayOf(0xFF7FA8DC.toInt(), 0xFF9CAEE2.toInt(), 0xFF8CC4D6.toInt())
    private val leafCols = intArrayOf(0xFF4F8F47.toInt(), 0xFF6BA04D.toInt(), 0xFF3B7040.toInt())

    fun palette(kind: Int): IntArray = when (kind) {
        ROSE -> roseCols
        DAISY -> daisyCols
        SAKURA -> sakuraCols
        PEONY -> peonyCols
        FORGET -> forgetCols
        else -> leafCols
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = Color.red(a) + (Color.red(b) - Color.red(a)) * t
        val g = Color.green(a) + (Color.green(b) - Color.green(a)) * t
        val bl = Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t
        return Color.rgb(r.toInt().coerceIn(0, 255), g.toInt().coerceIn(0, 255), bl.toInt().coerceIn(0, 255))
    }

    private fun light(c: Int, t: Float) = mix(c, 0xFFFFF4EA.toInt(), t)          // warm white, not cold white
    private fun dark(c: Int, t: Float) = mix(c, 0xFF3A0A14.toInt(), t)           // warm deep shade, not black

    @Synchronized
    fun get(kind: Int, color: Int): Bitmap {
        val key = "$kind/$color"
        val hit = cache[key]
        if (hit != null) return hit
        val px = Math.max(160, dp(56))
        val flower = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(flower)
        val c = px / 2f
        val r = px / 2f * FILL
        when (kind) {
            ROSE -> rose(cv, c, r, color)
            PEONY -> peony(cv, c, r, color)
            DAISY -> daisy(cv, c, r, color)
            SAKURA -> sakura(cv, c, r, color)
            FORGET -> forgetMeNot(cv, c, r, color)
            else -> leaf(cv, c, r, color)
        }
        // soft drop shadow under the whole flower, then the flower on top
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val oc = Canvas(out)
        val off = IntArray(2)
        val sh = flower.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(px * .028f, BlurMaskFilter.Blur.NORMAL) }, off)
        oc.drawBitmap(sh, off[0].toFloat(), off[1] + px * .02f, Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = Color.argb(95, 50, 12, 18) })
        oc.drawBitmap(flower, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        flower.recycle(); sh.recycle()
        cache[key] = out
        return out
    }

    /** One cup-shaped petal pointing up from (0,0), length l, width factor wf (a rounded fan, wider at the rim). */
    private fun petalPath(l: Float, wf: Float, tipDip: Float = 0f): Path = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-l * wf * 1.0f, -l * .12f, -l * wf * 1.15f, -l * .92f, -l * .12f, -l * (1f - tipDip))
        quadTo(0f, -l * (1.02f - tipDip), l * .12f, -l * (1f - tipDip))
        cubicTo(l * wf * 1.15f, -l * .92f, l * wf * 1.0f, -l * .12f, 0f, 0f)
        close()
    }

    /**
     * Draws one ring of petals around (c, c). Each petal: soft shadow on the layer beneath, a base-to-rim gradient
     * (dark where it joins the flower, light at the curled rim), a glossy highlight and a thin bright rim line.
     */
    private fun petalRing(cv: Canvas, c: Float, col: Int, n: Int, l: Float, wf: Float, off: Float,
                          shade: Float, tipDip: Float, ruffle: Boolean) {
        val base = if (shade >= 0f) light(col, shade) else dark(col, -shade)
        val path = petalPath(l, wf, tipDip)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 60, 10, 20); maskFilter = BlurMaskFilter(Math.max(1f, l * .07f), BlurMaskFilter.Blur.NORMAL)
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = Math.max(1f, l * .02f) }
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            cv.save()
            cv.translate(c, c)
            cv.rotate(off + i * 360f / n + (if (ruffle) ((i * 37) % 11 - 5).toFloat() else 0f))
            cv.save(); cv.translate(0f, l * .035f); cv.drawPath(path, shadow); cv.restore()
            fill.shader = LinearGradient(0f, 0f, 0f, -l,
                intArrayOf(dark(base, .55f), dark(base, .22f), base, light(base, .34f)),
                floatArrayOf(0f, .32f, .72f, 1f), Shader.TileMode.CLAMP)
            cv.drawPath(path, fill)
            // satin sheen across the upper half of the petal
            gloss.shader = RadialGradient(-l * .12f, -l * .74f, l * .42f,
                intArrayOf(Color.argb(105, 255, 244, 236), Color.argb(0, 255, 244, 236)), null, Shader.TileMode.CLAMP)
            cv.drawPath(path, gloss)
            rim.color = Color.argb(150, Color.red(light(base, .55f)), Color.green(light(base, .55f)), Color.blue(light(base, .55f)))
            cv.save(); cv.clipRect(-l * 1.3f, -l * 1.1f, l * 1.3f, -l * .55f); cv.drawPath(path, rim); cv.restore()
            cv.restore()
        }
    }

    /** Roses: wide, softly curled outer petals, tighter cupped middle layers and a rolled bud in the heart. */
    private fun rose(cv: Canvas, c: Float, r: Float, col: Int) {
        petalRing(cv, c, col, 6, r * .98f, .52f, 8f, -.10f, 0f, true)
        petalRing(cv, c, col, 5, r * .78f, .50f, 38f, -.02f, 0f, true)
        petalRing(cv, c, col, 5, r * .58f, .46f, 14f, .08f, .02f, false)
        petalRing(cv, c, col, 4, r * .40f, .42f, 50f, .16f, .04f, false)
        // rolled bud: dark hollow, then two overlapping curled petals
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = RadialGradient(c, c, r * .22f,
            intArrayOf(dark(col, .65f), dark(col, .35f), col), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(c, c, r * .2f, fill)
        fill.shader = RadialGradient(c - r * .05f, c - r * .07f, r * .17f,
            intArrayOf(light(col, .22f), col, dark(col, .3f)), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(c + r * .03f, c + r * .02f, r * .13f, fill)
        val curl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            strokeWidth = r * .028f; color = Color.argb(170, Color.red(dark(col, .6f)), Color.green(dark(col, .6f)), Color.blue(dark(col, .6f)))
        }
        cv.drawArc(RectF(c - r * .14f, c - r * .14f, c + r * .14f, c + r * .14f), 205f, 230f, false, curl)
        cv.drawArc(RectF(c - r * .07f, c - r * .06f, c + r * .08f, c + r * .09f), 25f, 235f, false, curl)
        curl.color = Color.argb(120, 255, 240, 232); curl.strokeWidth = r * .02f
        cv.drawArc(RectF(c - r * .17f, c - r * .17f, c + r * .11f, c + r * .11f), 215f, 70f, false, curl)
    }

    /** Peonies: many soft, ruffled, overlapping layers and a golden heart of stamens. */
    private fun peony(cv: Canvas, c: Float, r: Float, col: Int) {
        petalRing(cv, c, col, 8, r * .98f, .50f, 0f, .12f, .03f, true)
        petalRing(cv, c, col, 8, r * .80f, .48f, 22f, .04f, .03f, true)
        petalRing(cv, c, col, 7, r * .62f, .46f, 9f, -.04f, .04f, true)
        petalRing(cv, c, col, 6, r * .46f, .44f, 31f, -.10f, .04f, true)
        petalRing(cv, c, col, 5, r * .30f, .42f, 14f, -.16f, .05f, false)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = RadialGradient(c, c, r * .13f,
            intArrayOf(0xFFF6C24A.toInt(), 0xFFE39A1E.toInt(), 0x00E39A1E), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(c, c, r * .13f, fill)
        fill.shader = null; fill.color = Color.argb(230, 255, 224, 130)
        for (i in 0 until 9) {
            val a = i * 2.0 * Math.PI / 9.0
            cv.drawCircle(c + (r * .075f * Math.cos(a)).toFloat(), c + (r * .075f * Math.sin(a)).toFloat(), r * .022f, fill)
        }
    }

    private fun daisy(cv: Canvas, c: Float, r: Float, col: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val tip = mix(col, 0xFFE9E2D0.toInt(), .5f)
        val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .012f; color = Color.argb(60, 120, 100, 70) }
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 90, 70, 40); maskFilter = BlurMaskFilter(r * .03f, BlurMaskFilter.Blur.NORMAL) }
        for (layer in 0 until 2) {
            val n = 15; val len = if (layer == 0) .98f else .86f; val rotOff = if (layer == 0) 0f else 12f
            for (i in 0 until n) {
                cv.save(); cv.rotate(rotOff + i * 360f / n, c, c)
                val oval = RectF(c - r * .115f, c - r * len, c + r * .115f, c - r * .26f)
                cv.save(); cv.translate(0f, r * .02f); cv.drawOval(oval, sh); cv.restore()
                fill.shader = LinearGradient(c, c - r * len, c, c - r * .26f, intArrayOf(tip, col, mix(col, 0xFFE9D9A8.toInt(), .5f)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
                cv.drawOval(oval, fill)
                cv.drawLine(c, c - r * .3f, c, c - r * len * .9f, vein)
                cv.restore()
            }
        }
        fill.shader = RadialGradient(c - r * .06f, c - r * .07f, r * .34f,
            intArrayOf(0xFFF9D75A.toInt(), 0xFFEBA91C.toInt(), 0xFFB86C0A.toInt()), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(c, c, r * .29f, fill)
        fill.shader = null; fill.color = Color.argb(150, 150, 80, 6)
        for (i in 0 until 12) {
            val a = i * 2.0 * Math.PI / 12.0
            cv.drawCircle(c + (r * .17f * Math.cos(a)).toFloat(), c + (r * .17f * Math.sin(a)).toFloat(), r * .025f, fill)
        }
        fill.color = Color.argb(110, 255, 246, 200); cv.drawCircle(c - r * .09f, c - r * .1f, r * .06f, fill)
    }

    private fun sakura(cv: Canvas, c: Float, r: Float, col: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 120, 40, 60); maskFilter = BlurMaskFilter(r * .04f, BlurMaskFilter.Blur.NORMAL) }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .018f; color = Color.argb(120, 255, 240, 244) }
        val petal = Path().apply {
            moveTo(c, c)
            cubicTo(c - r * .66f, c - r * .2f, c - r * .56f, c - r * .98f, c - r * .13f, c - r * .94f)
            lineTo(c, c - r * .8f)
            lineTo(c + r * .13f, c - r * .94f)
            cubicTo(c + r * .56f, c - r * .98f, c + r * .66f, c - r * .2f, c, c)
            close()
        }
        for (i in 0 until 5) {
            cv.save(); cv.rotate(i * 72f, c, c)
            cv.save(); cv.translate(0f, r * .02f); cv.drawPath(petal, sh); cv.restore()
            fill.shader = LinearGradient(c, c, c, c - r,
                intArrayOf(mix(col, 0xFFD2476C.toInt(), .55f), dark(col, .06f), col, light(col, .5f)),
                floatArrayOf(0f, .3f, .65f, 1f), Shader.TileMode.CLAMP)
            cv.drawPath(petal, fill)
            cv.drawPath(petal, rim)
            cv.restore()
        }
        fill.shader = null
        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .022f; color = mix(col, 0xFFB03A5C.toInt(), .6f) }
        fill.color = 0xFFF3C969.toInt()
        for (i in 0 until 10) {
            val a = i * 2.0 * Math.PI / 10.0 + .2
            val ex = c + (r * .34f * Math.cos(a)).toFloat(); val ey = c + (r * .34f * Math.sin(a)).toFloat()
            cv.drawLine(c, c, ex, ey, st); cv.drawCircle(ex, ey, r * .04f, fill)
        }
        fill.color = mix(col, 0xFFB03A5C.toInt(), .7f)
        cv.drawCircle(c, c, r * .08f, fill)
    }

    private fun forgetMeNot(cv: Canvas, c: Float, r: Float, col: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 30, 40, 90); maskFilter = BlurMaskFilter(r * .04f, BlurMaskFilter.Blur.NORMAL) }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .018f; color = Color.argb(110, 255, 255, 255) }
        for (i in 0 until 5) {
            cv.save(); cv.rotate(i * 72f, c, c)
            cv.save(); cv.translate(0f, r * .02f); cv.drawCircle(c, c - r * .52f, r * .36f, sh); cv.restore()
            fill.shader = RadialGradient(c, c - r * .6f, r * .45f, intArrayOf(light(col, .4f), col, dark(col, .25f)),
                floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP)
            cv.drawCircle(c, c - r * .52f, r * .36f, fill); cv.drawCircle(c, c - r * .52f, r * .36f, rim)
            cv.restore()
        }
        fill.shader = RadialGradient(c, c, r * .18f, intArrayOf(0xFFFFE680.toInt(), 0xFFF2B01E.toInt()), null, Shader.TileMode.CLAMP)
        cv.drawCircle(c, c, r * .17f, fill)
        fill.shader = null; fill.color = Color.argb(160, 255, 255, 255); cv.drawCircle(c - r * .05f, c - r * .05f, r * .04f, fill)
    }

    private fun leaf(cv: Canvas, c: Float, r: Float, col: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .022f; strokeCap = Paint.Cap.ROUND; color = light(col, .45f) }
        val side = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * .012f; color = Color.argb(110, 210, 235, 190) }
        val angles = floatArrayOf(-38f, 0f, 38f)
        for (k in angles.indices) {
            val len = if (k == 1) r * 1.25f else r * 1.05f
            val wd = r * .42f
            cv.save(); cv.translate(c, c + r * .6f); cv.rotate(angles[k])
            val p = Path().apply {
                moveTo(0f, 0f); cubicTo(wd * 1.1f, -len * .25f, wd * .8f, -len * .75f, 0f, -len)
                cubicTo(-wd * .8f, -len * .75f, -wd * 1.1f, -len * .25f, 0f, 0f); close()
            }
            val shd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 10, 40, 10); maskFilter = BlurMaskFilter(r * .05f, BlurMaskFilter.Blur.NORMAL) }
            cv.save(); cv.translate(r * .02f, r * .03f); cv.drawPath(p, shd); cv.restore()
            fill.shader = LinearGradient(-wd, 0f, wd, -len * .4f, intArrayOf(dark(col, .3f), col, light(col, .22f)),
                floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            cv.drawPath(p, fill)
            cv.drawLine(0f, -len * .04f, 0f, -len * .88f, vein)
            for (j in 1..3) {
                val yy = -len * (.15f + j * .2f)
                cv.drawLine(0f, yy, wd * .55f * (1f - j * .15f), yy - len * .1f, side)
                cv.drawLine(0f, yy, -wd * .55f * (1f - j * .15f), yy - len * .1f, side)
            }
            cv.restore()
        }
    }
}

/**
 * The shower of flowers: they fall, land on the first message row ("on the heads of the contacts"), roll down the
 * slope and build natural heaps with an angle of repose. The heap is cheap to rebuild, so it can last the whole day.
 */
class FlowerPile {
    class F(var x: Float, var y: Float, val kind: Int, val color: Int, val size: Float, var rot: Float, val spin: Float) {
        var vx = 0f; var vy = 0f; var g = 0f
        var state = 0            // 0 falling, 1 rolling into place, 2 settled, 3 fading (heap is full)
        var rel = 0f             // settled: height of its centre above the ground
        var sx = 0f; var sy = 0f; var tx = 0f; var tr = 0f; var t = 0f; var dur = .2f
        var alpha = 1f
        var phase = 0f; var sway = 0f
        // shower (FlowerShowerView): flutter, wind and perching on a contact's head
        var freq = 1.2f; var windK = 1f; var term = 40f
        var perch: android.view.View? = null      // the avatar this flower is resting on
        var skip: android.view.View? = null       // the last head it left: do not land on it again
        var pAng = 0f; var pW = 0f; var pDir = 1f; var pLife = 0f
    }

    private val falling = ArrayList<F>()
    private val settled = ArrayList<F>()
    private var heights = FloatArray(0)
    private var colW = 1f
    private var cols = 0
    private var width = 0f
    private var u = 1f
    private var blockLo = 0f
    private var blockHi = 0f
    var ground = 0f
        private set
    var needsRestore = true
        private set
    var landedTotal = 0
        private set

    private val slope: Float get() = 5.2f * u
    private val maxPile: Float get() = 52f * u

    fun configure(w: Float, groundY: Float, unit: Float, lo: Float, hi: Float) {
        ground = groundY; blockLo = lo; blockHi = hi
        if (w != width || unit != u || heights.isEmpty()) {
            width = w; u = unit
            cols = Math.max(8, (w / (6f * u)).toInt())
            colW = w / cols
            heights = FloatArray(cols)
            falling.clear(); settled.clear(); landedTotal = 0
            needsRestore = true
        }
    }

    private fun hAt(i: Int): Float = heights[i.coerceIn(0, cols - 1)]
    private fun colOf(x: Float): Int = (x / colW).toInt().coerceIn(0, cols - 1)
    private fun blocked(c: Int): Boolean { val x = (c + .5f) * colW; return x > blockLo && x < blockHi }

    private fun pickX(rng: Random): Float {
        val r = rng.nextFloat()
        val x = if (r < .8f) rng.nextFloat() * width else width * .5f + rng.nextGaussian().toFloat() * width * .3f
        return x.coerceIn(8f * u, width - 8f * u)
    }

    private fun make(rng: Random, x: Float, y: Float): F {
        val r = rng.nextFloat()
        val kind = when {
            r < .32f -> FlowerArt.ROSE
            r < .46f -> FlowerArt.PEONY
            r < .62f -> FlowerArt.SAKURA
            r < .74f -> FlowerArt.DAISY
            r < .84f -> FlowerArt.FORGET
            else -> FlowerArt.LEAF
        }
        val pal = FlowerArt.palette(kind)
        val size = when (kind) {
            FlowerArt.LEAF -> 19f + rng.nextFloat() * 8f
            FlowerArt.FORGET -> 21f + rng.nextFloat() * 8f
            else -> 27f + rng.nextFloat() * 13f
        } * u * 1.12f
        return F(x, y, kind, pal[rng.nextInt(pal.size)], size, rng.nextFloat() * 360f, (rng.nextFloat() - .5f) * 140f)
    }

    /** The y of the top of the heap at this x (used by the shower to know when a flower reaches the pile). */
    fun surfaceY(x: Float): Float {
        if (cols == 0) return ground
        val c = colOf(x)
        return ground - Math.max(hAt(c - 1), Math.max(hAt(c), hAt(c + 1)))
    }

    /** A new random flower (size already scaled by the screen density). */
    fun newFlower(rng: Random, x: Float, y: Float): F = make(rng, x, y)

    /** A flower that has reached the heap: it rolls down the slope and settles. */
    fun accept(f: F) { if (cols > 0) land(f, colOf(f.x)) }

    fun spawnRain(rng: Random) {
        if (falling.size > 70 || cols == 0) return
        val f = make(rng, pickX(rng), 0f)
        f.y = -f.size
        f.vy = (55f + rng.nextFloat() * 40f) * u
        f.phase = rng.nextFloat() * 6.28f; f.sway = (6f + rng.nextFloat() * 10f) * u
        falling.add(f)
    }

    /** A flower tossed from the stickman's basket towards one of the two heaps. */
    fun spawnThrow(rng: Random, x: Float, y: Float, side: Float) {
        if (falling.size > 70 || cols == 0) return
        val f = make(rng, x, y)
        f.vx = side * (55f + rng.nextFloat() * 95f) * u
        f.vy = -(170f + rng.nextFloat() * 80f) * u
        f.g = 430f * u
        falling.add(f)
    }

    fun step(dt: Float) {
        if (cols == 0) return
        val iter = falling.iterator()
        while (iter.hasNext()) {
            val f = iter.next()
            f.vy += f.g * dt
            f.y += f.vy * dt
            f.x += f.vx * dt
            if (f.g == 0f) f.x += Math.sin((f.phase + f.y / (26f * u)).toDouble()).toFloat() * f.sway * dt
            f.rot += f.spin * dt
            if (f.x < 4f * u) { f.x = 4f * u; f.vx = -f.vx * .5f }
            if (f.x > width - 4f * u) { f.x = width - 4f * u; f.vx = -f.vx * .5f }
            if (f.vy > 0f) {
                val c = colOf(f.x)
                val surface = ground - Math.max(hAt(c - 1), Math.max(hAt(c), hAt(c + 1)))
                if (f.y + f.size * .12f >= surface) { iter.remove(); land(f, c) }
            }
        }
        var removeSome = false
        for (f in settled) {
            if (f.state == 1) {
                f.t += dt / f.dur
                val p = if (f.t >= 1f) 1f else f.t * f.t * (3f - 2f * f.t)
                f.x = f.sx + (f.tx - f.sx) * p
                f.y = f.sy + ((ground - f.tr) - f.sy) * p
                f.rot += f.spin * dt * .5f
                if (f.t >= 1f) { f.state = 2; f.x = f.tx; f.rel = f.tr }
            } else if (f.state == 3) {
                f.alpha -= dt * 3f
                if (f.alpha <= 0f) removeSome = true
            }
        }
        if (removeSome) settled.removeAll { it.state == 3 && it.alpha <= 0f }
    }

    /** Rolls the flower down the heap until the slope is gentle enough, then lets it rest there. */
    private fun land(f: F, c0: Int) {
        var c = c0
        var guard = 0
        while (guard++ < 60) {
            var dir = 0
            if (blocked(c)) {
                dir = if ((c + .5f) * colW < (blockLo + blockHi) / 2f) -1 else 1
            } else {
                val h = hAt(c); val l = hAt(c - 1); val r = hAt(c + 1)
                if (h - l > slope && (h - r <= slope || l <= r)) dir = -1
                else if (h - r > slope) dir = 1
            }
            if (dir == 0) break
            val nc = c + dir
            if (nc < 0 || nc >= cols) break
            c = nc
        }
        f.sx = f.x; f.sy = f.y; f.t = 0f
        if (hAt(c) >= maxPile) {          // the heap is full: this one just melts away
            f.state = 3; f.alpha = 1f; settled.add(f); return
        }
        val base = Math.max(hAt(c - 1), Math.max(hAt(c), hAt(c + 1)))
        val jitter = ((f.rot % 7f) / 7f - .5f) * colW * .7f
        f.tx = (c + .5f) * colW + jitter
        f.tr = base + f.size * .24f
        f.dur = (.16f + .07f * Math.abs(c - c0)).coerceAtMost(.7f)
        f.state = 1
        val inc = f.size * .17f
        heights[c] += inc
        if (c > 0) heights[c - 1] += inc * .5f
        if (c < cols - 1) heights[c + 1] += inc * .5f
        landedTotal++
        settled.add(f)
    }

    /** Rebuilds today's heap instantly (after the app was closed) from the number of flowers that had landed. */
    fun restore(count: Int, seed: Long) {
        falling.clear(); settled.clear(); heights = FloatArray(Math.max(cols, 1)); landedTotal = 0
        if (cols > 0) {
            val rng = Random(seed)
            for (i in 0 until count.coerceAtMost(360)) {
                val f = make(rng, pickX(rng), 0f)
                f.y = ground - (hAt(colOf(f.x)) + f.size)
                land(f, colOf(f.x))
                if (f.state == 1) { f.state = 2; f.x = f.tx; f.rel = f.tr }
            }
            settled.removeAll { it.state == 3 }
        }
        needsRestore = false
    }

    fun draw(cv: Canvas, paint: Paint) {
        for (f in settled) drawOne(cv, paint, f)
        for (f in falling) drawOne(cv, paint, f)
        paint.alpha = 255
    }

    private fun drawOne(cv: Canvas, paint: Paint, f: F) {
        val bmp = FlowerArt.get(f.kind, f.color)
        val s = f.size / bmp.width
        val yy = if (f.state == 2) ground - f.rel else f.y
        cv.save()
        cv.translate(f.x, yy); cv.rotate(f.rot); cv.scale(s, s)
        paint.alpha = (255f * f.alpha).toInt().coerceIn(0, 255)
        cv.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        cv.restore()
    }
}
