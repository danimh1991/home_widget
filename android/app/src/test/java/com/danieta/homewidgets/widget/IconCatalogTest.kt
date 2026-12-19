package com.danieta.homewidgets.widget

import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import com.danieta.homewidgets.R
import com.danieta.homewidgets.model.CollectionItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconCatalogTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun resolvesAliasesAndRendersDistinctGlyphs() {
        fun icon(id: String, size: Int = 48, color: Int = Color.RED) =
            IconCatalog.bitmap(context, "mdi:$id", size, color)
        val awning = icon("awning")
        assertSame(awning, icon("sun-shade"))
        assertSame(icon("help-circle-outline"), icon("definitely-unknown-widget-icon"))
        assertNotSame(awning, icon("awning", 32))
        assertNotSame(awning, icon("awning", color = Color.BLUE))
        assertFalse(awning.sameAs(icon("storefront")))
        assertFalse(icon("robot-vacuum").sameAs(icon("remote-tv")))
        val pixels = IntArray(48 * 48)
        awning.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        assertTrue(Color.RED in pixels && Color.TRANSPARENT in pixels)
    }

    @Test fun rendersEveryCatalogGlyph() {
        val codes = mutableSetOf<String>()
        val pixels = IntArray(32 * 32)
        context.assets.open("mdi/index.txt").bufferedReader().forEachLine { line ->
            if (codes.add(line.substringAfter(' '))) {
                val name = line.substringBefore(' ')
                val bitmap = IconCatalog.bitmap(context, "mdi:$name", 32, Color.WHITE)
                bitmap.getPixels(pixels, 0, 32, 0, 0, 32, 32)
                assertTrue(name, pixels.any { it != Color.TRANSPARENT })
            }
        }
        assertTrue(codes.size >= 7447)
    }

    @Test fun thermostatDrawsTheConfiguredIconOnBothCardTypes() {
        val empty = JsonObject(emptyMap())
        val config = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"rows":[["icon"]],"styles":{"icon":{"icon":"mdi:heat-wave","size":32,"color":"#FF0000"}}}"""
        ) as JsonObject
        val model = WidgetPresentation.item(CollectionItem("climate.test", 0), "Test", "heat", empty, WidgetAppearance())
        for (composite in listOf(false, true)) {
            val remote = thermostatView(context, model, WidgetAppearance(), Thermostat(config, "heat", empty, false), composite) { _, _ -> }
            val image = remote.apply(context, FrameLayout(context)).findViewById<ImageView>(R.id.thermo_part)
            val actual = (image.drawable as BitmapDrawable).bitmap
            assertTrue(actual.sameAs(IconCatalog.bitmap(context, "mdi:heat-wave", 32, Color.RED)))
        }
    }

    @Test fun appliesJsonToWidgetLayouts() {
        val item = CollectionItem("switch.test", 0, overrides = buildJsonObject {
            put("activeIcon", "mdi:rocket-launch")
            put("inactiveIcon", "mdi:rocket-outline")
            put("iconColor", "#FF0000")
            put("iconBackground", "#0000FF")
            put("iconSizeDp", 32)
        })
        fun model(state: String) = WidgetPresentation.item(item, "Test", state, JsonObject(emptyMap()), WidgetAppearance())
        assertEquals("mdi:rocket-outline", model("off").icon)
        val on = model("on")
        assertEquals("mdi:rocket-launch", on.icon)
        for (layout in listOf(R.layout.widget_item_compact_static, R.layout.widget_item_cover,
            R.layout.widget_item, R.layout.widget_item_compact, R.layout.widget_item_detailed, R.layout.widget_item_list)) {
            val remote = RemoteViews(context.packageName, layout)
            remote.bindIcon(context, on, layout)
            val root = remote.apply(context, FrameLayout(context))
            val image = root.findViewById<ImageView>(R.id.item_icon)
            val bitmap = (image.drawable as BitmapDrawable).bitmap
            assertEquals(32, bitmap.width)
            assertTrue(bitmap.sameAs(IconCatalog.bitmap(context, on.icon, 32, Color.RED)))
            assertEquals(Color.BLUE, (image.background as ColorDrawable).color)
            val hidden = RemoteViews(context.packageName, layout)
            hidden.bindIcon(context, on.copy(showIcon = false), layout)
            hidden.reapply(context, root)
            assertEquals(View.GONE, image.visibility)
        }
    }
}
