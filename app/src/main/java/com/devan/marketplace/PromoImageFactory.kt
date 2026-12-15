package com.devan.marketplace

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max

object PromoImageFactory {

    private val themes = listOf(
        intArrayOf(Color.parseColor("#111827"), Color.parseColor("#2563EB")),
        intArrayOf(Color.parseColor("#7C2D12"), Color.parseColor("#F97316")),
        intArrayOf(Color.parseColor("#022C22"), Color.parseColor("#059669")),
        intArrayOf(Color.parseColor("#1E1B4B"), Color.parseColor("#7C3AED"))
    )

    fun createSet(
        headlines: List<String>,
        productName: String,
        priceLine: String,
        locationLine: String,
        photo: Bitmap?,
        size: Int = 640
    ): List<Bitmap> {
        return themes.mapIndexed { index, colors ->
            render(
                colors = colors,
                headline = headlines.getOrElse(index) { "PROMO SPESIAL" },
                productName = productName,
                priceLine = priceLine,
                locationLine = locationLine,
                photo = photo,
                size = size
            )
        }
    }

    private fun render(
        colors: IntArray,
        headline: String,
        productName: String,
        priceLine: String,
        locationLine: String,
        photo: Bitmap?,
        size: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val background = Paint(Paint.ANTI_ALIAS_FLAG)
        background.shader = LinearGradient(
            0f,
            0f,
            size.toFloat(),
            size.toFloat(),
            colors[0],
            colors[1],
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), background)

        if (photo != null) {
            drawCover(canvas, photo, size)
            val overlay = Paint()
            overlay.color = Color.argb(150, 17, 24, 39)
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), overlay)
        }

        val side = size * 0.085f
        val maxWidth = size - side * 2f

        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
            textSize = size * 0.052f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawFitted(canvas, headline.uppercase(), side, size * 0.17f, maxWidth, headlinePaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.093f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var baseline = size * 0.34f
        wrap(productName, titlePaint, maxWidth, 3).forEach { line ->
            drawFitted(canvas, line, side, baseline, maxWidth, titlePaint)
            baseline += titlePaint.textSize * 1.16f
        }

        if (priceLine.isNotBlank()) {
            val pricePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = size * 0.115f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawFitted(canvas, priceLine, side, size * 0.76f, maxWidth, pricePaint)
        }

        val locationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = size * 0.043f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        drawFitted(canvas, locationLine, side, size * 0.845f, maxWidth, locationPaint)

        val callToActionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * 0.05f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawFitted(canvas, "PESAN SEKARANG", side, size * 0.93f, maxWidth, callToActionPaint)

        return bitmap
    }

    private fun drawFitted(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        maxWidth: Float,
        paint: TextPaint
    ) {
        val value = TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(value, x, baseline, paint)
    }

    private fun drawCover(canvas: Canvas, bitmap: Bitmap, size: Int) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return

        val scale = max(size.toFloat() / bitmap.width, size.toFloat() / bitmap.height)
        val dx = (size - bitmap.width * scale) / 2f
        val dy = (size - bitmap.height * scale) / 2f

        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        canvas.restore()
    }

    private fun wrap(text: String, paint: TextPaint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()

        val lines = mutableListOf<String>()
        var current = ""

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                if (lines.size >= maxLines) return lines
                current = word
            }
        }

        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current)
        }

        return lines
    }
}
