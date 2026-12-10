package com.danieta.homewidgets.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import java.util.concurrent.ConcurrentHashMap

object WidgetBackgrounds {
    private val cache = ConcurrentHashMap<Int, Bitmap>()

    fun rounded(color: Int): Bitmap = cache.getOrPut(color) {
        val size = 96
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            Canvas(bitmap).drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            })
        }
    }
}
