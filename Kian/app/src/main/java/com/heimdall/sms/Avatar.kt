package com.heimdall.sms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

class Avatar(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var initial = "؟"
    private var color = C.AMBER

    private val palette = listOf(
        0xFFE6EFEC.toInt(), 0xFFE8EDF1.toInt(), 0xFFF0EAE2.toInt(),
        0xFFEDE9F1.toInt(), 0xFFE9EEE4.toInt(), 0xFFF1E8E6.toInt()
    )

    fun set(addr: String, isSpam: Boolean) {
        val name = Names.get(context, addr).trim()
        initial = name.firstOrNull()?.toString() ?: "؟"
        color = if (isSpam) 0xFFF3E6E4.toInt() else palette[(addr.hashCode() and Int.MAX_VALUE) % palette.size]
        contentDescription = name
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val side = minOf(width, height).toFloat()
        if (side <= 0f) return
        val left = (width - side) / 2f
        val top = (height - side) / 2f
        val bounds = RectF(left, top, left + side, top + side)

        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), side / 2f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1).toFloat()
        paint.color = C.LINE
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), side / 2f - paint.strokeWidth / 2f, paint)

        paint.style = Paint.Style.FILL
        paint.typeface = Fonts.bold
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = side * if (initial.length > 1) 0.39f else 0.48f
        paint.color = C.AMBER
        val baseline = bounds.centerY() - (paint.ascent() + paint.descent()) / 2f
        canvas.drawText(initial, bounds.centerX(), baseline, paint)
    }
}
