package com.dimsotis.forgedesk.core.data

import com.dimsotis.forgedesk.data.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full local JSON export/import for ForgeDesk workspace, dock, folders,
 * custom labels, grid settings, native mini-widgets, and gesture bindings.
 */
object BackupManager {
    fun exportJson(config: LauncherConfig): String {
        val obj = JSONObject()
        obj.put("schema", "forgedesk-backup-v1")
        obj.put("lang", config.lang)
        obj.put("themeMode", config.themeMode.name)
        obj.put("accent", config.accent.name)
        obj.put("mask", config.mask.name)
        obj.put("gridCols", config.gridCols)
        obj.put("gridRows", config.gridRows)
        obj.put("useSubGrid", config.useSubGrid)
        obj.put("showLabelsHome", config.showLabelsHome)
        obj.put("showLabelsDock", config.showLabelsDock)
        obj.put("showTopClock", config.showTopClock)
        obj.put("lockLayout", config.lockLayout)
        obj.put("showBadges", config.showBadges)
        obj.put("showBadgeCounts", config.showBadgeCounts)
        obj.put("oneHandedMode", config.oneHandedMode)
        obj.put("drawerViewMode", config.drawerViewMode.name)
        obj.put("hiddenAppsPin", config.hiddenAppsPin)
        obj.put("dockMode", config.dockMode.name)
        obj.put("dockAutoWrapThreshold", config.dockAutoWrapThreshold)
        obj.put("gestureSwipeUp", config.gestureSwipeUp.name)
        obj.put("gestureSwipeDown", config.gestureSwipeDown.name)
        obj.put("gestureDoubleTap", config.gestureDoubleTap.name)
        obj.put("quickNote", config.quickNote)
        obj.put("dockApps", JSONArray(config.dockApps))

        val pArr = JSONArray()
        for (page in config.pages) pArr.put(JSONArray(page))
        obj.put("pages", pArr)

        val fArr = JSONArray()
        for (f in config.folders) {
            fArr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("page", f.page)
                    .put("apps", JSONArray(f.apps))
            )
        }
        obj.put("folders", fArr)

        val nwArr = JSONArray()
        for (nw in config.nativeWidgets) {
            nwArr.put(
                JSONObject()
                    .put("id", nw.id)
                    .put("page", nw.page)
                    .put("kind", nw.kind.name)
                    .put("spanX", nw.spanX)
                    .put("heightDp", nw.heightDp)
            )
        }
        obj.put("nativeWidgets", nwArr)

        obj.put("hiddenApps", JSONArray(config.hiddenApps.toList()))
        val ovObj = JSONObject()
        for ((pkg, ov) in config.overrides) {
            val item = JSONObject()
            if (!ov.customLabel.isNullOrBlank()) item.put("label", ov.customLabel)
            if (!ov.customIconPath.isNullOrBlank()) item.put("icon", ov.customIconPath)
            ovObj.put(pkg, item)
        }
        obj.put("overrides", ovObj)
        return obj.toString(2)
    }

    fun importJson(raw: String, existing: LauncherConfig): LauncherConfig? {
        return try {
            val obj = JSONObject(raw)
            if (!obj.has("pages") && !obj.has("dockApps")) return null

            val pages = mutableListOf<List<String>>()
            val pArr = obj.optJSONArray("pages") ?: JSONArray()
            for (i in 0 until pArr.length()) {
                val sub = pArr.optJSONArray(i) ?: continue
                pages.add(jsonArrayToList(sub))
            }

            val folders = mutableListOf<HomeFolder>()
            val fArr = obj.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until fArr.length()) {
                val f = fArr.optJSONObject(i) ?: continue
                folders.add(
                    HomeFolder(
                        id = f.optString("id", "fld_$i"),
                        name = f.optString("name", "Папка"),
                        page = f.optInt("page", 0).coerceAtLeast(0),
                        apps = jsonArrayToList(f.optJSONArray("apps") ?: JSONArray()),
                    )
                )
            }

            val nativeWidgets = mutableListOf<NativeWidgetItem>()
            val nwArr = obj.optJSONArray("nativeWidgets") ?: JSONArray()
            for (i in 0 until nwArr.length()) {
                val w = nwArr.optJSONObject(i) ?: continue
                val kind = runCatching { NativeWidgetKind.valueOf(w.optString("kind", "CLOCK")) }
                    .getOrDefault(NativeWidgetKind.CLOCK)
                nativeWidgets.add(
                    NativeWidgetItem(
                        id = w.optString("id", "nw_$i"),
                        page = w.optInt("page", 0).coerceAtLeast(0),
                        kind = kind,
                        spanX = w.optInt("spanX", 2).coerceIn(1, 6),
                        heightDp = w.optInt("heightDp", 110).coerceIn(68, 280),
                    )
                )
            }

            val overrides = mutableMapOf<String, AppOverride>()
            val ovObj = obj.optJSONObject("overrides") ?: JSONObject()
            val keys = ovObj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val item = ovObj.optJSONObject(pkg) ?: continue
                overrides[pkg] = AppOverride(
                    packageName = pkg,
                    customLabel = item.optString("label", "").ifBlank { null },
                    customIconPath = item.optString("icon", "").ifBlank { null },
                )
            }

            existing.copy(
                lang = obj.optString("lang", existing.lang),
                themeMode = enumOrDefault(obj.optString("themeMode"), existing.themeMode),
                accent = enumOrDefault(obj.optString("accent"), existing.accent),
                mask = enumOrDefault(obj.optString("mask"), existing.mask),
                gridCols = obj.optInt("gridCols", existing.gridCols).coerceIn(3, 6),
                gridRows = obj.optInt("gridRows", existing.gridRows).coerceIn(4, 7),
                useSubGrid = obj.optBoolean("useSubGrid", existing.useSubGrid),
                showLabelsHome = obj.optBoolean("showLabelsHome", existing.showLabelsHome),
                showLabelsDock = obj.optBoolean("showLabelsDock", existing.showLabelsDock),
                showTopClock = obj.optBoolean("showTopClock", existing.showTopClock),
                lockLayout = obj.optBoolean("lockLayout", existing.lockLayout),
                showBadges = obj.optBoolean("showBadges", existing.showBadges),
                showBadgeCounts = obj.optBoolean("showBadgeCounts", existing.showBadgeCounts),
                oneHandedMode = obj.optBoolean("oneHandedMode", existing.oneHandedMode),
                drawerViewMode = enumOrDefault(obj.optString("drawerViewMode"), existing.drawerViewMode),
                hiddenAppsPin = obj.optString("hiddenAppsPin", existing.hiddenAppsPin),
                dockMode = enumOrDefault(obj.optString("dockMode"), existing.dockMode),
                dockAutoWrapThreshold = obj.optInt("dockAutoWrapThreshold", existing.dockAutoWrapThreshold).coerceIn(4, 10),
                gestureSwipeUp = enumOrDefault(obj.optString("gestureSwipeUp"), existing.gestureSwipeUp),
                gestureSwipeDown = enumOrDefault(obj.optString("gestureSwipeDown"), existing.gestureSwipeDown),
                gestureDoubleTap = enumOrDefault(obj.optString("gestureDoubleTap"), existing.gestureDoubleTap),
                quickNote = obj.optString("quickNote", existing.quickNote),
                dockApps = jsonArrayToList(obj.optJSONArray("dockApps") ?: JSONArray()),
                pages = if (pages.isEmpty()) listOf(emptyList()) else pages,
                folders = folders,
                nativeWidgets = nativeWidgets,
                hiddenApps = jsonArrayToList(obj.optJSONArray("hiddenApps") ?: JSONArray()).toSet(),
                overrides = overrides,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun jsonArrayToList(arr: JSONArray): List<String> {
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
