package com.heimdall.sms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * A beautiful twisted rope hanging from the very top of the screen down to the bottom, along the right edge.
 * It sits behind the message list; the stickman grabs it (and only it) to climb down.
 */
class RopeView(c: Context) : View(c) {
    companion object {
        /** Distance of the rope's centre line from the right edge of the screen, in dp. */
        const val EDGE_DP = 9f
    }

    private val u = dp(1).toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init { isClickable = false; isFocusable = false }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val x = w - EDGE_DP * u
        val rw = 6.4f * u                       // rope thickness
        val top = 15f * u                       // where the rope leaves the ceiling mount
        val bottom = h - 24f * u                // where the knot / tassel starts
        val dark = C.DARK

        // soft shadow on the "wall"
        p.reset(); p.isAntiAlias = true
        p.color = if (dark) 0x33000000 else 0x1F3A2A10
        cv.drawRoundRect(RectF(x - rw / 2f + 1.6f * u, top, x + rw / 2f + 2.6f * u, bottom + 4f * u), rw, rw, p)

        // twisted strands: short slanted dashes, alternating light / dark, make the rope look braided
        val light = if (dark) 0xFFC9A66B.toInt() else 0xFFD9B77C.toInt()
        val mid = if (dark) 0xFFA37E48.toInt() else 0xFFBF9556.toInt()
        val deep = if (dark) 0xFF6E5230.toInt() else 0xFF8A6633.toInt()
        // body
        p.shader = LinearGradient(x - rw / 2f, 0f, x + rw / 2f, 0f, intArrayOf(deep, mid, light, mid, deep), null, Shader.TileMode.CLAMP)
        cv.drawRoundRect(RectF(x - rw / 2f, top, x + rw / 2f, bottom), rw / 2f, rw / 2f, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        val step = 4.2f * u
        var y = top + 2f * u; var k = 0
        while (y < bottom - 2f * u) {
            p.strokeWidth = 1.5f * u
            p.color = deep
            cv.drawLine(x - rw / 2f + 0.4f * u, y + step * 0.8f, x + rw / 2f - 0.4f * u, y - step * 0.15f, p)
            p.strokeWidth = 1.0f * u
            p.color = if (k % 2 == 0) light else mid
            cv.drawLine(x - rw / 2f + 0.8f * u, y + step * 0.45f, x + rw / 2f - 0.8f * u, y - step * 0.5f, p)
            y += step; k++
        }
        // gloss line on the left side
        p.strokeWidth = 0.9f * u; p.color = 0x55FFFFFF
        cv.drawLine(x - rw * 0.22f, top + 3f * u, x - rw * 0.22f, bottom - 3f * u, p)

        // ceiling mount: brass plate with two screws and a ring the rope is tied to
        p.style = Paint.Style.FILL
        val plate = RectF(x - 12f * u, -4f * u, x + 12f * u, 9f * u)
        p.shader = LinearGradient(0f, plate.top, 0f, plate.bottom, intArrayOf(0xFFF3D98B.toInt(), 0xFFC9A04A.toInt(), 0xFF8E6B24.toInt()), null, Shader.TileMode.CLAMP)
        cv.drawRoundRect(plate, 5f * u, 5f * u, p); p.shader = null
        p.color = 0xFF6F521B.toInt(); cv.drawCircle(x - 7f * u, 3f * u, 1.5f * u, p); cv.drawCircle(x + 7f * u, 3f * u, 1.5f * u, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * u; p.color = 0xFFD9B35A.toInt()
        cv.drawCircle(x, 11.5f * u, 4.2f * u, p)
        p.style = Paint.Style.FILL; p.color = 0xFF8E6B24.toInt()
        cv.drawRoundRect(RectF(x - rw * 0.8f, 12f * u, x + rw * 0.8f, 19f * u), 2f * u, 2f * u, p)   // whipping around the rope

        // knot + tassel at the bottom
        val ky = bottom
        p.shader = RadialGradient(x - 1.5f * u, ky + 4f * u, 8f * u, intArrayOf(light, mid, deep), null, Shader.TileMode.CLAMP)
        cv.drawCircle(x, ky + 5f * u, 6.8f * u, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * u; p.color = deep
        cv.drawArc(RectF(x - 5f * u, ky + 1f * u, x + 5f * u, ky + 10f * u), 20f, 140f, false, p)
        p.strokeWidth = 1.3f * u; p.strokeCap = Paint.Cap.ROUND
        for (i in -3..3) {   // fringe
            p.color = if (i % 2 == 0) mid else light
            cv.drawLine(x + i * 1.5f * u, ky + 10f * u, x + i * 2.1f * u, ky + 22f * u, p)
        }
        p.style = Paint.Style.FILL
    }
}
