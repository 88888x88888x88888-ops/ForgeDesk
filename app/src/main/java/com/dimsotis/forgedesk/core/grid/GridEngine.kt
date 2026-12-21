package com.dimsotis.forgedesk.core.grid

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class GridItemType {
    APP,
    FOLDER,
    SYS_WIDGET,
    NATIVE_WIDGET,
    STACK,
}

data class GridItem(
    val id: String,
    val pageIndex: Int,
    val type: GridItemType,
    val x: Float,
    val y: Float,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val zIndex: Int = 0,
    val payloadJson: String = "{}",
)

/**
 * Pure coordinate-based layout engine with:
 * - Virtual matrix (gridCols × gridRows)
 * - Optional sub-grid snapping (0.5 cell step)
 * - Z-index layering
 * - Collision detection, free-slot search, and safe resize clamping.
 */
object GridEngine {
    const val SUB_GRID_STEP = 0.5f

    fun snapToGrid(value: Float, useSubGrid: Boolean): Float {
        return if (useSubGrid) {
            round(value / SUB_GRID_STEP) * SUB_GRID_STEP
        } else {
            round(value)
        }
    }

    fun clampItem(item: GridItem, gridCols: Int, gridRows: Int, useSubGrid: Boolean = true): GridItem {
        val sx = item.spanX.coerceIn(1, max(1, gridCols))
        val sy = item.spanY.coerceIn(1, max(1, gridRows))
        val maxX = max(0f, (gridCols - sx).toFloat())
        val maxY = max(0f, (gridRows - sy).toFloat())
        val x = snapToGrid(item.x, useSubGrid).coerceIn(0f, maxX)
        val y = snapToGrid(item.y, useSubGrid).coerceIn(0f, maxY)
        return item.copy(x = x, y = y, spanX = sx, spanY = sy)
    }

    fun overlaps(a: GridItem, b: GridItem): Boolean {
        if (a.id == b.id || a.pageIndex != b.pageIndex) return false
        val eps = 0.01f
        return a.x < b.x + b.spanX - eps &&
            a.x + a.spanX > b.x + eps &&
            a.y < b.y + b.spanY - eps &&
            a.y + a.spanY > b.y + eps
    }

    fun findCollisions(candidate: GridItem, others: List<GridItem>): List<GridItem> =
        others.filter { overlaps(candidate, it) }

    fun findFirstFreeSlot(
        existing: List<GridItem>,
        pageIndex: Int,
        spanX: Int,
        spanY: Int,
        gridCols: Int,
        gridRows: Int,
    ): Pair<Float, Float> {
        val sx = spanX.coerceIn(1, max(1, gridCols))
        val sy = spanY.coerceIn(1, max(1, gridRows))
        for (row in 0..(gridRows - sy)) {
            for (col in 0..(gridCols - sx)) {
                val probe = GridItem(
                    id = "__probe__",
                    pageIndex = pageIndex,
                    type = GridItemType.APP,
                    x = col.toFloat(),
                    y = row.toFloat(),
                    spanX = sx,
                    spanY = sy,
                )
                if (findCollisions(probe, existing).isEmpty()) {
                    return col.toFloat() to row.toFloat()
                }
            }
        }
        // Fallback: bottom-right clamped (allow z-index stacking when page is completely full)
        return max(0, gridCols - sx).toFloat() to max(0, gridRows - sy).toFloat()
    }

    /**
     * Moves an item to target grid coordinates; if `allowOverlap` is false, snaps to the
     * nearest non-colliding free slot on the same page.
     */
    fun placeItem(
        item: GridItem,
        targetPage: Int,
        targetX: Float,
        targetY: Float,
        others: List<GridItem>,
        gridCols: Int,
        gridRows: Int,
        useSubGrid: Boolean = true,
        allowOverlap: Boolean = false,
    ): GridItem {
        val clamped = clampItem(
            item.copy(pageIndex = targetPage, x = targetX, y = targetY),
            gridCols,
            gridRows,
            useSubGrid,
        )
        if (allowOverlap || findCollisions(clamped, others).isEmpty()) {
            return clamped
        }
        val free = findFirstFreeSlot(others, targetPage, clamped.spanX, clamped.spanY, gridCols, gridRows)
        return clamped.copy(x = free.first, y = free.second)
    }

    fun resizeItem(
        item: GridItem,
        newSpanX: Int,
        newSpanY: Int,
        others: List<GridItem>,
        gridCols: Int,
        gridRows: Int,
        allowOverlap: Boolean = true,
    ): GridItem {
        val resized = clampItem(
            item.copy(spanX = newSpanX, spanY = newSpanY),
            gridCols,
            gridRows,
            useSubGrid = true,
        )
        return if (allowOverlap || findCollisions(resized, others).isEmpty()) {
            resized
        } else {
            item
        }
    }

    fun cellFromPixel(
        px: Float,
        py: Float,
        cellWidthPx: Float,
        cellHeightPx: Float,
        useSubGrid: Boolean = true,
    ): Pair<Float, Float> {
        val rawX = if (cellWidthPx > 0f) px / cellWidthPx else 0f
        val rawY = if (cellHeightPx > 0f) py / cellHeightPx else 0f
        return if (useSubGrid) {
            snapToGrid(rawX, true) to snapToGrid(rawY, true)
        } else {
            floor(max(0f, rawX)) to floor(max(0f, rawY))
        }
    }

    fun encodeItems(items: List<GridItem>): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("page", item.pageIndex)
                    .put("type", item.type.name)
                    .put("x", item.x.toDouble())
                    .put("y", item.y.toDouble())
                    .put("spanX", item.spanX)
                    .put("spanY", item.spanY)
                    .put("z", item.zIndex)
                    .put("payload", item.payloadJson)
            )
        }
        return arr.toString()
    }

    fun decodeItems(raw: String?): List<GridItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<GridItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val type = runCatching { GridItemType.valueOf(o.optString("type", "APP")) }
                    .getOrDefault(GridItemType.APP)
                out.add(
                    GridItem(
                        id = o.optString("id", "gi_$i"),
                        pageIndex = max(0, o.optInt("page", 0)),
                        type = type,
                        x = o.optDouble("x", 0.0).toFloat(),
                        y = o.optDouble("y", 0.0).toFloat(),
                        spanX = max(1, o.optInt("spanX", 1)),
                        spanY = max(1, o.optInt("spanY", 1)),
                        zIndex = o.optInt("z", 0),
                        payloadJson = o.optString("payload", "{}"),
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }
}
