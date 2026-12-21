package com.dimsotis.forgedesk.data

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Pure layout calculator for ForgeDesk's signature adaptive dock:
 * - Scales icon sizes automatically to fit any number of icons smoothly.
 * - Supports compact 2-row mode where total dock height stays close to a standard 1-row dock.
 */
object AdaptiveDockLayout {
    fun compute(
        itemCount: Int,
        availableWidthDp: Float,
        mode: DockMode,
        autoWrapThreshold: Int = 6,
        showLabels: Boolean = false,
    ): DockMetrics {
        if (itemCount <= 0) {
            return DockMetrics(
                rows = 1,
                columnsPerRow = 1,
                iconSizeDp = 48f,
                horizontalGapDp = 8f,
                verticalGapDp = 0f,
                dockHeightDp = 72f,
            )
        }

        val horizontalPaddingDp = 16f
        val usableWidth = max(180f, availableWidthDp - horizontalPaddingDp * 2f)

        val useTwoRows = when (mode) {
            DockMode.SINGLE_ROW -> false
            DockMode.TWO_ROWS -> itemCount >= 2
            DockMode.AUTO -> itemCount >= max(2, autoWrapThreshold)
        }

        val rows = if (useTwoRows) 2 else 1
        val cols = if (useTwoRows) ceil(itemCount / 2.0).toInt() else itemCount

        // Target horizontal gap shrinks gently as density rises
        val gapDp = when {
            cols <= 4 -> 12f
            cols <= 6 -> 8f
            cols <= 8 -> 6f
            else -> 4f
        }

        val maxWidthPerIcon = floor((usableWidth - gapDp * max(0, cols - 1)) / max(1, cols))

        val labelAllowance = if (showLabels) (if (useTwoRows) 11f else 15f) else 0f

        val iconSize = if (useTwoRows) {
            // Compact 2-row dock: keep total height barely taller than a 1-row dock (~86-94dp)
            val maxByHeight = if (showLabels) 28f else 36f
            min(maxByHeight, max(24f, maxWidthPerIcon))
        } else {
            // 1-row adaptive dock: shrinks gracefully from 54dp down to 28dp as count grows
            val preferred = when {
                cols <= 4 -> 54f
                cols == 5 -> 50f
                cols == 6 -> 44f
                cols == 7 -> 38f
                else -> 34f
            }
            min(preferred, max(26f, maxWidthPerIcon))
        }

        val verticalGap = if (useTwoRows) 6f else 0f
        val verticalPadding = if (useTwoRows) 10f else 12f
        val dockHeight = verticalPadding * 2f +
            rows * (iconSize + labelAllowance) +
            (rows - 1) * verticalGap

        return DockMetrics(
            rows = rows,
            columnsPerRow = cols,
            iconSizeDp = iconSize,
            horizontalGapDp = gapDp,
            verticalGapDp = verticalGap,
            dockHeightDp = dockHeight,
        )
    }

    /** Splits items evenly into 1 or 2 rows for rendering. */
    fun <T> splitRows(items: List<T>, metrics: DockMetrics): List<List<T>> {
        if (items.isEmpty()) return emptyList()
        if (metrics.rows == 1) return listOf(items)
        val perRow = metrics.columnsPerRow.coerceAtLeast(1)
        val first = items.take(perRow)
        val second = items.drop(perRow)
        return if (second.isEmpty()) listOf(first) else listOf(first, second)
    }
}
