package com.dimsotis.forgedesk.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LauncherStore(context: Context) {
    private val prefs = context.getSharedPreferences("forgedesk_prefs_v1", Context.MODE_PRIVATE)

    fun load(): LauncherConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return LauncherConfig()
        return try {
            val obj = JSONObject(raw)
            val dockArr = obj.optJSONArray("dockApps") ?: JSONArray()
            val hiddenArr = obj.optJSONArray("hiddenApps") ?: JSONArray()
            val ovObj = obj.optJSONObject("overrides") ?: JSONObject()

            val pages: List<List<String>> = if (obj.has("pages")) {
                val pArr = obj.optJSONArray("pages") ?: JSONArray()
                val parsed = mutableListOf<List<String>>()
                for (i in 0 until pArr.length()) {
                    val sub = pArr.optJSONArray(i) ?: continue
                    parsed.add(jsonArrayToList(sub))
                }
                if (parsed.isEmpty()) listOf(emptyList()) else parsed
            } else {
                // Migrate legacy single-page v0.1.0 homeApps
                val homeArr = obj.optJSONArray("homeApps") ?: JSONArray()
                listOf(jsonArrayToList(homeArr))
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

            val widgets = mutableListOf<PlacedWidget>()
            val wArr = obj.optJSONArray("widgets") ?: JSONArray()
            for (i in 0 until wArr.length()) {
                val w = wArr.optJSONObject(i) ?: continue
                val wid = w.optInt("id", -1)
                if (wid >= 0) {
                    widgets.add(
                        PlacedWidget(
                            appWidgetId = wid,
                            page = w.optInt("page", 0).coerceAtLeast(0),
                            label = w.optString("label", "Widget"),
                            heightDp = w.optInt("heightDp", 140).coerceIn(72, 360),
                        )
                    )
                }
            }

            val overrides = mutableMapOf<String, AppOverride>()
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

            LauncherConfig(
                lang = obj.optString("lang", "ru"),
                themeMode = enumOrDefault(obj.optString("themeMode"), AccordeeMode.DARK),
                accent = enumOrDefault(obj.optString("accent"), AccordeeAccent.TEAL),
                mask = enumOrDefault(obj.optString("mask"), IconMask.SQUIRCLE),
                gridCols = obj.optInt("gridCols", 4).coerceIn(3, 6),
                gridRows = obj.optInt("gridRows", 5).coerceIn(4, 7),
                showLabelsHome = obj.optBoolean("showLabelsHome", true),
                showLabelsDock = obj.optBoolean("showLabelsDock", false),
                showBadges = obj.optBoolean("showBadges", true),
                showBadgeCounts = obj.optBoolean("showBadgeCounts", true),
                dockMode = enumOrDefault(obj.optString("dockMode"), DockMode.AUTO),
                dockAutoWrapThreshold = obj.optInt("dockAutoWrapThreshold", 6).coerceIn(4, 10),
                dockApps = jsonArrayToList(dockArr),
                pages = pages,
                folders = folders,
                widgets = widgets,
                hiddenApps = jsonArrayToList(hiddenArr).toSet(),
                overrides = overrides,
                githubToken = obj.optString("githubToken", ""),
            )
        } catch (_: Exception) {
            LauncherConfig()
        }
    }

    fun save(config: LauncherConfig) {
        val obj = JSONObject()
        obj.put("lang", config.lang)
        obj.put("themeMode", config.themeMode.name)
        obj.put("accent", config.accent.name)
        obj.put("mask", config.mask.name)
        obj.put("gridCols", config.gridCols)
        obj.put("gridRows", config.gridRows)
        obj.put("showLabelsHome", config.showLabelsHome)
        obj.put("showLabelsDock", config.showLabelsDock)
        obj.put("showBadges", config.showBadges)
        obj.put("showBadgeCounts", config.showBadgeCounts)
        obj.put("dockMode", config.dockMode.name)
        obj.put("dockAutoWrapThreshold", config.dockAutoWrapThreshold)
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

        val wArr = JSONArray()
        for (w in config.widgets) {
            wArr.put(
                JSONObject()
                    .put("id", w.appWidgetId)
                    .put("page", w.page)
                    .put("label", w.label)
                    .put("heightDp", w.heightDp)
            )
        }
        obj.put("widgets", wArr)

        obj.put("hiddenApps", JSONArray(config.hiddenApps.toList()))
        obj.put("githubToken", config.githubToken)

        val ovObj = JSONObject()
        for ((pkg, ov) in config.overrides) {
            val item = JSONObject()
            if (!ov.customLabel.isNullOrBlank()) item.put("label", ov.customLabel)
            if (!ov.customIconPath.isNullOrBlank()) item.put("icon", ov.customIconPath)
            ovObj.put(pkg, item)
        }
        obj.put("overrides", ovObj)
        prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
    }

    fun loadCachedApps(overrides: Map<String, AppOverride>): List<InstalledApp> {
        val raw = prefs.getString(KEY_CACHED_APPS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<InstalledApp>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pkg = o.optString("pkg", "")
                if (pkg.isBlank()) continue
                val ov = overrides[pkg]
                out.add(
                    InstalledApp(
                        packageName = pkg,
                        activityName = o.optString("act", ""),
                        systemLabel = o.optString("lbl", pkg),
                        customLabel = ov?.customLabel,
                        customIconPath = ov?.customIconPath,
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedApps(apps: List<InstalledApp>) {
        val arr = JSONArray()
        for (a in apps) {
            arr.put(
                JSONObject()
                    .put("pkg", a.packageName)
                    .put("act", a.activityName)
                    .put("lbl", a.systemLabel)
            )
        }
        prefs.edit().putString(KEY_CACHED_APPS, arr.toString()).apply()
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

    companion object {
        private const val KEY_CONFIG = "config_json"
        private const val KEY_CACHED_APPS = "cached_apps_json"
    }
}
