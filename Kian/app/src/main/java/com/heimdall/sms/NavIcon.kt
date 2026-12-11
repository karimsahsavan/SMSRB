package com.heimdall.sms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

class NavIcon(c: Context, private val kind: Int) : View(c) {
    var active: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width, height) / 24f
        if (scale <= 0f) return
        canvas.save()
        canvas.translate((width - 24f * scale) / 2f, (height - 24f * scale) / 2f)
        canvas.scale(scale, scale)
        paint.color = if (active) C.AMBER else C.SUB
        paint.strokeWidth = 1.8f

        when (kind) {
            0 -> {
                canvas.drawRoundRect(RectF(3f, 5f, 21f, 19f), 3f, 3f, paint)
                canvas.drawPath(Path().apply {
                    moveTo(4.5f, 7f); lineTo(12f, 13f); lineTo(19.5f, 7f)
                }, paint)
            }
            1 -> {
                canvas.drawPath(Path().apply {
                    moveTo(20.5f, 4f); lineTo(4f, 11f); lineTo(10.5f, 13.5f)
                    lineTo(13f, 20f); close()
                    moveTo(10.5f, 13.5f); lineTo(20.5f, 4f)
                }, paint)
            }
            2 -> {
                canvas.drawPath(Path().apply {
                    moveTo(12f, 2.8f); lineTo(19.5f, 5.7f); lineTo(19.5f, 11.5f)
                    quadTo(19.5f, 17.5f, 12f, 21f); quadTo(4.5f, 17.5f, 4.5f, 11.5f)
                    lineTo(4.5f, 5.7f); close()
                }, paint)
                canvas.drawLine(12f, 8f, 12f, 13f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(12f, 16f, 1f, paint)
                paint.style = Paint.Style.STROKE
            }
            else -> {
                canvas.drawCircle(12f, 12f, 3f, paint)
                canvas.drawRoundRect(RectF(10.5f, 2.5f, 13.5f, 5.5f), 1f, 1f, paint)
                canvas.drawRoundRect(RectF(10.5f, 18.5f, 13.5f, 21.5f), 1f, 1f, paint)
                canvas.drawRoundRect(RectF(2.5f, 10.5f, 5.5f, 13.5f), 1f, 1f, paint)
                canvas.drawRoundRect(RectF(18.5f, 10.5f, 21.5f, 13.5f), 1f, 1f, paint)
                canvas.drawLine(5f, 5f, 7.2f, 7.2f, paint)
                canvas.drawLine(16.8f, 16.8f, 19f, 19f, paint)
                canvas.drawLine(19f, 5f, 16.8f, 7.2f, paint)
                canvas.drawLine(7.2f, 16.8f, 5f, 19f, paint)
            }
        }
        canvas.restore()
    }
}
