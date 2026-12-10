package com.danieta.homewidgets.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.util.Log

data class WidgetActionIdentity(
    val appWidgetId: Int,
    val collectionId: String,
    val sectionId: String,
    val itemId: String,
    val entityId: String,
    val operation: PrimaryAction,
) {
    val key: String = listOf(
        appWidgetId.toString(), collectionId, sectionId, itemId, entityId, operation.name,
    ).joinToString(separator = "") { "${it.length}:$it" }

    fun stableId(): Long = key.fold(FNV_OFFSET_BASIS) { hash, char -> (hash xor char.code.toLong()) * FNV_PRIME }

    fun applyTo(intent: Intent): Intent = intent.apply {
        Log.d(TAG, "Asignada widget=$appWidgetId collection=$collectionId section=$sectionId item=$itemId entity=$entityId requested=$operation")
        data = Uri.Builder()
            .scheme(SCHEME)
            .authority(AUTHORITY)
            .appendPath(VERSION)
            .appendPath("widgets").appendPath(appWidgetId.toString())
            .appendPath("collections").appendPath(collectionId)
            .appendPath("sections").appendPath(sectionId)
            .appendPath("items").appendPath(itemId)
            .appendPath("entities").appendPath(entityId)
            .appendPath("operations").appendPath(operation.name)
            .build()
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        putExtra(EXTRA_COLLECTION_ID, collectionId)
        putExtra(EXTRA_SECTION_ID, sectionId)
        putExtra(EXTRA_ITEM_ID, itemId)
        putExtra(WidgetActionReceiver.EXTRA_ENTITY_ID, entityId)
        putExtra(WidgetActionReceiver.EXTRA_ACTION, operation.name)
    }

    companion object {
        const val ROOT_SECTION = "root"
        const val EXTRA_COLLECTION_ID = "collection_id"
        const val EXTRA_SECTION_ID = "section_id"
        const val EXTRA_ITEM_ID = "item_id"
        private const val SCHEME = "danieta-widgets"
        private const val AUTHORITY = "action"
        private const val VERSION = "v1"
        private const val TAG = "WidgetAction"
        private const val FNV_OFFSET_BASIS = -3750763034362895579L
        private const val FNV_PRIME = 1099511628211L

        fun from(intent: Intent): WidgetActionIdentity? {
            val segments = intent.data?.takeIf { it.scheme == SCHEME && it.authority == AUTHORITY }?.pathSegments
            if (segments != null && segments.size == 13 &&
                segments[0] == VERSION && segments[1] == "widgets" && segments[3] == "collections" &&
                segments[5] == "sections" && segments[7] == "items" && segments[9] == "entities" &&
                segments[11] == "operations"
            ) {
                val widgetId = segments[2].toIntOrNull()
                val operation = runCatching { PrimaryAction.valueOf(segments[12]) }.getOrNull()
                if (widgetId != null && operation != null) return WidgetActionIdentity(
                    widgetId, segments[4], segments[6], segments[8], segments[10], operation,
                )
            }

            // Compatibilidad durante la primera actualización de widgets creados por versiones anteriores.
            val entityId = intent.getStringExtra(WidgetActionReceiver.EXTRA_ENTITY_ID) ?: return null
            val operation = intent.getStringExtra(WidgetActionReceiver.EXTRA_ACTION)
                ?.let { runCatching { PrimaryAction.valueOf(it) }.getOrNull() } ?: PrimaryAction.AUTO
            return WidgetActionIdentity(
                intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID),
                intent.getStringExtra(EXTRA_COLLECTION_ID) ?: "legacy",
                intent.getStringExtra(EXTRA_SECTION_ID) ?: ROOT_SECTION,
                intent.getStringExtra(EXTRA_ITEM_ID) ?: entityId,
                entityId,
                operation,
            )
        }
    }
}
