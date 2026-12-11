package com.heimdall.sms

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

class Avatar(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var initial = "؟"
    private var color = C.AMBER
    private var photo: Bitmap? = null
    private var loadedKey = ""

    private val palette = listOf(
        0xFFDFECE8.toInt(), 0xFFE1EBF1.toInt(), 0xFFF1E8D9.toInt(),
        0xFFECE5F2.toInt(), 0xFFE5EEDF.toInt(), 0xFFF2E4E1.toInt()
    )

    fun set(addr: String, isSpam: Boolean) {
        val name = Names.get(context, addr).trim()
        initial = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .mapNotNull { it.trim().firstOrNull()?.toString() }.joinToString("").ifEmpty { "؟" }
        color = if (isSpam) 0xFFF3E6E4.toInt() else palette[((addr.hashCode() and Int.MAX_VALUE) % palette.size)]
        contentDescription = name
        val key = "$addr|$name"
        if (loadedKey != key) {
            loadedKey = key
            photo = null
            val uri = Names.photoUri(context, addr)
            if (uri != null) {
                Thread {
                    val bitmap = try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            BitmapFactory.decodeStream(input)?.let { decoded ->
                                val size = decoded.width.coerceAtMost(decoded.height)
                                val x = (decoded.width - size) / 2
                                val y = (decoded.height - size) / 2
                                Bitmap.createBitmap(decoded, x, y, size, size).also {
                                    if (it !== decoded) decoded.recycle()
                                }
                            }
                        }
                    } catch (_: Exception) { null }
                    if (bitmap != null) post {
                        if (loadedKey == key) {
                            photo = bitmap
                            invalidate()
                        } else {
                            bitmap.recycle()
                        }
                    }
                }.start()
            }
        }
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

        photo?.let { bitmap ->
            val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix()
            val scale = side / bitmap.width.toFloat()
            matrix.setScale(scale, scale)
            matrix.postTranslate(left, top)
            shader.setLocalMatrix(matrix)
            paint.shader = shader
            canvas.drawCircle(bounds.centerX(), bounds.centerY(), side / 2f - dp(1).toFloat(), paint)
            paint.shader = null
        } ?: run {
            paint.style = Paint.Style.FILL
            paint.typeface = Fonts.bold
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = side * if (initial.length > 1) 0.34f else 0.48f
            paint.color = C.AMBER
            val baseline = bounds.centerY() - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(initial, bounds.centerX(), baseline, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1).toFloat()
        paint.color = C.LINE
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), side / 2f - paint.strokeWidth / 2f, paint)
    }
}
