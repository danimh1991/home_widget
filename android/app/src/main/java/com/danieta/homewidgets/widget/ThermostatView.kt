package com.danieta.homewidgets.widget

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.SpannableString
import android.text.style.StyleSpan
import android.util.TypedValue
import android.widget.RemoteViews
import com.danieta.homewidgets.R
import kotlin.math.roundToInt

internal fun thermostatView(
    context: Context, model: ItemPresentation, appearance: WidgetAppearance,
    device: Thermostat, composite: Boolean, click: (RemoteViews, PrimaryAction) -> Unit,
): RemoteViews {
    val metrics = context.resources.displayMetrics
    fun px(dp: Int) = (dp * metrics.density).roundToInt()
    fun bitmap(w: Int, h: Int) = Bitmap.createBitmap(metrics, px(w), px(h), Bitmap.Config.ARGB_8888)
    fun view(layout: Int) = RemoteViews(context.packageName, layout)
    val config = device.config
    val card = view(if (composite) R.layout.thermo_static else R.layout.thermo_grid)
    val margin = px(config.number("marginDp", 0))
    val side = margin + if (composite) px(appearance.horizontalGapDp) / 2 else 0
    card.setViewPadding(R.id.item_card, side, margin, side, margin)
    val padding = px(config.number("paddingDp", appearance.itemPaddingDp))
    card.setViewPadding(R.id.thermo_rows, padding, padding, padding, padding)
    val width = config.number("widthDp", 0)
    if (width > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        card.setViewLayoutWidth(R.id.thermo_body, width.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
    val height = model.cardHeightDp.takeIf { it > 0 } ?: 96
    val background = bitmap(width.takeIf { it > 0 } ?: 144, height)
    val canvas = Canvas(background)
    val stroke = px(config.number("borderDp", 0)).toFloat()
    val radius = px(config.number("radiusDp", 12)).toFloat()
    val bounds = RectF(0f, 0f, background.width.toFloat(), background.height.toFloat())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = model.backgroundColor
    canvas.drawRoundRect(bounds, radius, radius, paint)
    if (stroke > 0) {
        bounds.inset(stroke / 2, stroke / 2)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = config.str("borderColor")?.let(::parseColor) ?: appearance.secondaryText
        canvas.drawRoundRect(bounds, radius, radius, paint)
    }
    card.setImageViewBitmap(R.id.item_background, background)
    card.removeAllViews(R.id.thermo_rows)
    val gap = px(config.number("columnGapDp", 0))
    val actions = mapOf("minus" to PrimaryAction.COLDER, "plus" to PrimaryAction.WARMER,
        "power" to PrimaryAction.POWER, "selector" to PrimaryAction.NEXT_MODE)
    device.rows.forEachIndexed { index, parts ->
        val row = view(R.layout.thermo_row)
        row.setViewPadding(R.id.thermo_row, 0, if (index == 0) 0 else px(config.number("rowGapDp", 0)), 0, 0)
        parts.filterNot { it == "icon" && !model.showIcon }.forEachIndexed { i, part ->
            val style = device.style(part)
            val op = actions[part]
            val enabled = op != null && device.command(op) != null
            val icon = style.str("icon") ?: model.icon.takeIf { part == "icon" }
            val value = when (part) {
                "name" -> model.name
                "ambient", "target", "humidity" -> device.value(part)
                "mode" -> device.mode.takeIf { device.available } ?: "—"
                "state" -> if (device.available) device.attributes.str("hvac_action") ?: model.stateText else model.stateText
                "minus" -> "−"
                "plus" -> "+"
                "power" -> if (device.mode == "off") "ON" else "OFF"
                "selector" -> "↻"
                else -> ""
            }
            val text = style.str("label").orEmpty() + (style.str("glyph") ?: value)
            val key = when {
                !device.available || (op != null && !enabled) -> "unavailableColor"
                model.state == VisualState.ON -> "activeColor"
                else -> "inactiveColor"
            }
            val color = if (part == "icon" && model.dynamicRuleId != null) model.iconColor else
                (style.str(key) ?: style.str("color"))?.let(::parseColor) ?: when {
                    icon != null -> model.iconColor
                    part == "target" || key == "unavailableColor" -> appearance.secondaryText
                    else -> appearance.primaryText
                }
            val bg = style.str("background")?.let(::parseColor) ?: if (part == "icon") model.iconBackgroundColor else Color.TRANSPARENT
            val size = style.number("size", when {
                icon != null -> model.iconSizeDp.takeIf { it > 0 } ?: 22
                part == "ambient" -> appearance.valueTextSizeSp.takeIf { it > 0 } ?: 20
                else -> model.textSizeSp.takeIf { it > 0 } ?: 14
            })
            val bold = style.str("bold") == "true"
            val align = style.str("align")
            val fixed = icon != null || op != null || "widthDp" in style
            val cell = view(when {
                fixed -> R.layout.thermo_fixed
                align == "start" -> R.layout.thermo_start
                align == "end" -> R.layout.thermo_end
                else -> R.layout.thermo_center
            })
            val id = R.id.thermo_part
            if (fixed) {
                val dim = if (icon != null && op == null) size else appearance.secondaryButtonSizeDp
                val image = bitmap(style.number("widthDp", dim), style.number("heightDp", dim))
                val c = Canvas(image)
                val x = image.width / 2f
                val y = image.height / 2f
                if (icon != null) {
                    val side = minOf(px(size), image.width, image.height)
                    val bitmap = IconCatalog.bitmap(context, icon, side, color)
                    val left = (image.width - side) / 2
                    val top = (image.height - side) / 2
                    c.drawBitmap(bitmap, null, Rect(left, top, left + side, top + side), null)
                } else {
                    val font = Paint(Paint.ANTI_ALIAS_FLAG)
                    font.color = color
                    font.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.toFloat(), metrics)
                    font.isFakeBoldText = bold
                    val offset = when (align) {
                        "start" -> 0f
                        "end" -> image.width - font.measureText(text)
                        else -> x - font.measureText(text) / 2
                    }
                    c.drawText(text, offset, y - (font.ascent() + font.descent()) / 2, font)
                }
                cell.setImageViewBitmap(id, image)
                cell.setContentDescription(id, model.name + " " + (text.ifEmpty { part }))
            } else {
                cell.setTextViewText(id, SpannableString(text).apply {
                    if (bold) setSpan(StyleSpan(Typeface.BOLD), 0, length, 0)
                })
                cell.setTextColor(id, color)
                cell.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size.toFloat())
            }
            cell.setViewPadding(id, if (i == 0) 0 else gap, 0, 0, 0)
            cell.setInt(id, "setBackgroundColor", bg)
            if (enabled) click(cell, op)
            row.addView(R.id.thermo_row, cell)
        }
        card.addView(R.id.thermo_rows, row)
    }
    return card
}
