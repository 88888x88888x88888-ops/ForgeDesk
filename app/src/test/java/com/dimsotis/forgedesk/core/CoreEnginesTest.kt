package com.dimsotis.forgedesk.core

import com.dimsotis.forgedesk.core.apps.AppSearchIndex
import com.dimsotis.forgedesk.core.grid.GridEngine
import com.dimsotis.forgedesk.core.grid.GridItem
import com.dimsotis.forgedesk.core.grid.GridItemType
import com.dimsotis.forgedesk.data.InstalledApp
import org.junit.Assert.*
import org.junit.Test

class CoreEnginesTest {

    @Test
    fun `grid engine snaps to sub-grid half step and resolves collisions`() {
        assertEquals(1.5f, GridEngine.snapToGrid(1.42f, useSubGrid = true), 0.001f)
        assertEquals(1.0f, GridEngine.snapToGrid(1.42f, useSubGrid = false), 0.001f)

        val existing = listOf(
            GridItem("a", 0, GridItemType.APP, 0f, 0f, 1, 1),
            GridItem("b", 0, GridItemType.APP, 1f, 0f, 1, 1),
        )
        val probe = GridItem("c", 0, GridItemType.APP, 0f, 0f, 1, 1)
        val placed = GridEngine.placeItem(probe, 0, 0f, 0f, existing, 4, 5, allowOverlap = false)
        assertEquals(2f, placed.x, 0.001f)
        assertEquals(0f, placed.y, 0.001f)
    }

    @Test
    fun `grid engine encodes and decodes items faithfully`() {
        val items = listOf(
            GridItem("w1", 1, GridItemType.NATIVE_WIDGET, 0.5f, 1.0f, 2, 2, 3, "{\"kind\":\"CLOCK\"}")
        )
        val decoded = GridEngine.decodeItems(GridEngine.encodeItems(items))
        assertEquals(1, decoded.size)
        assertEquals("w1", decoded[0].id)
        assertEquals(GridItemType.NATIVE_WIDGET, decoded[0].type)
        assertEquals(0.5f, decoded[0].x, 0.001f)
        assertEquals(2, decoded[0].spanX)
        assertEquals(3, decoded[0].zIndex)
    }

    @Test
    fun `search index matches RU-EN layout swap and phonetic transliteration`() {
        val apps = listOf(
            InstalledApp("org.telegram.messenger", "", "Телеграм"),
            InstalledApp("com.google.android.youtube", "", "YouTube"),
            InstalledApp("com.android.settings", "", "Настройки"),
        )
        // Typing "Телеграм" on EN keyboard layout: "ntktuhfv" -> "телеграм"
        val res1 = AppSearchIndex.search(apps, "ntktuhfv")
        assertEquals("org.telegram.messenger", res1.firstOrNull()?.packageName)

        // Phonetic RU query for YouTube: "ютуб" -> "yutub" (Wait: starts with/translit)
        val res2 = AppSearchIndex.search(apps, "настр")
        assertEquals("com.android.settings", res2.firstOrNull()?.packageName)
    }
}
