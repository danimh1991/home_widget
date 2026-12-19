package com.danieta.homewidgets.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.util.LruCache
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.danieta.homewidgets.R
import kotlin.math.roundToInt

object IconCatalog {
    private class Catalog(context: Context) {
        val font = Typeface.createFromAsset(context.assets, "mdi/mdi.ttf")
        private val codes = context.assets.open("mdi/index.txt").bufferedReader().useLines { lines ->
            lines.associate { line -> line.substringBefore(' ') to line.substringAfter(' ').toInt(16) }
        }

        fun resolve(id: String): Int {
            val name = id.trim().lowercase().removePrefix("mdi:")
            return codes[name] ?: codes.getValue("help-circle-outline")
        }
    }

    private data class Key(val code: Int, val pixels: Int, val color: Int)
    private var catalog: Catalog? = null
    private val cache = object : LruCache<Key, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Bitmap) = value.allocationByteCount
    }

    // Shared by Compose, RemoteViews and cards drawn on a Canvas. Never recycle
    // evicted bitmaps: a pending RemoteViews update may still reference them.
    @Synchronized
    fun bitmap(context: Context, id: String, pixels: Int, color: Int): Bitmap {
        val data = catalog ?: Catalog(context).also { catalog = it }
        val key = Key(data.resolve(id), pixels.coerceIn(1, 256), color)
        cache.get(key)?.let { return it }
        val size = key.pixels.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = data.font
            textSize = size
            textAlign = Paint.Align.CENTER
            this.color = color
        }
        val image = Bitmap.createBitmap(key.pixels, key.pixels, Bitmap.Config.ARGB_8888)
        image.density = Bitmap.DENSITY_NONE
        val baseline = (size - paint.ascent() - paint.descent()) / 2f
        Canvas(image).drawText(String(Character.toChars(key.code)), size / 2f, baseline, paint)
        cache.put(key, image)
        return image
    }
}

internal fun RemoteViews.bindIcon(context: Context, model: ItemPresentation, layout: Int) {
    val visible = model.showIcon && (model.components.isEmpty() || "icon" in model.components)
    setViewVisibility(R.id.item_icon, if (visible) View.VISIBLE else View.GONE)
    if (!visible) return
    val dp = model.iconSizeDp.takeIf { it > 0 } ?: when (layout) {
        R.layout.widget_item_compact, R.layout.widget_item_compact_static -> 26
        R.layout.widget_item_cover -> 28
        R.layout.widget_item_list -> 34
        R.layout.widget_item_detailed -> 42
        else -> 38
    }
    val pixels = (dp * context.resources.displayMetrics.density).roundToInt()
    setImageViewBitmap(R.id.item_icon, IconCatalog.bitmap(context, model.icon, pixels, model.iconColor))
    setInt(R.id.item_icon, "setBackgroundColor", model.iconBackgroundColor)
    setInt(R.id.item_icon, "setAlpha", if (model.state == VisualState.STALE) 160 else 255)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setViewLayoutWidth(R.id.item_icon, dp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        setViewLayoutHeight(R.id.item_icon, dp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
    }
}
