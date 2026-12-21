package com.dimsotis.forgedesk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDockLayoutTest {

    @Test
    fun `single row shrinks icons gracefully when count increases`() {
        val four = AdaptiveDockLayout.compute(4, 390f, DockMode.SINGLE_ROW)
        val seven = AdaptiveDockLayout.compute(7, 390f, DockMode.SINGLE_ROW)
        val nine = AdaptiveDockLayout.compute(9, 390f, DockMode.SINGLE_ROW)

        assertEquals(1, four.rows)
        assertEquals(1, seven.rows)
        assertEquals(1, nine.rows)
        assertTrue(seven.iconSizeDp < four.iconSizeDp)
        assertTrue(nine.iconSizeDp <= seven.iconSizeDp)
    }

    @Test
    fun `auto mode wraps into compact two rows at threshold`() {
        val five = AdaptiveDockLayout.compute(5, 390f, DockMode.AUTO, autoWrapThreshold = 6)
        val eight = AdaptiveDockLayout.compute(8, 390f, DockMode.AUTO, autoWrapThreshold = 6)

        assertEquals(1, five.rows)
        assertEquals(2, eight.rows)
        assertEquals(4, eight.columnsPerRow)
        // Compact 2-row dock height stays under 105dp (barely taller than 1-row ~78dp)
        assertTrue("2-row dock too tall: ${eight.dockHeightDp}", eight.dockHeightDp <= 105f)
        val rows = AdaptiveDockLayout.splitRows((1..8).toList(), eight)
        assertEquals(2, rows.size)
        assertEquals(listOf(1, 2, 3, 4), rows[0])
        assertEquals(listOf(5, 6, 7, 8), rows[1])
    }

    @Test
    fun `update version comparator handles semver properly`() {
        assertTrue(UpdateManager.isNewer("0.1.1", "0.1.0"))
        assertTrue(UpdateManager.isNewer("v1.0.0", "0.9.9"))
        assertEquals(false, UpdateManager.isNewer("0.1.0", "0.1.0"))
    }
}
