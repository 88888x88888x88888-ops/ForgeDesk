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
            val homeArr = obj.optJSONArray("homeApps") ?: JSONArray()
            val hiddenArr = obj.optJSONArray("hiddenApps") ?: JSONArray()
            val ovObj = obj.optJSONObject("overrides") ?: JSONObject()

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
                accent = enumOrDefault(obj.optString("accent"), AccordeeAccent.MOSS),
                mask = enumOrDefault(obj.optString("mask"), IconMask.SQUIRCLE),
                gridCols = obj.optInt("gridCols", 4).coerceIn(3, 6),
                gridRows = obj.optInt("gridRows", 5).coerceIn(4, 7),
                showLabelsHome = obj.optBoolean("showLabelsHome", true),
                showLabelsDock = obj.optBoolean("showLabelsDock", false),
                dockMode = enumOrDefault(obj.optString("dockMode"), DockMode.AUTO),
                dockAutoWrapThreshold = obj.optInt("dockAutoWrapThreshold", 6).coerceIn(4, 10),
                dockApps = jsonArrayToList(dockArr),
                homeApps = jsonArrayToList(homeArr),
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
        obj.put("dockMode", config.dockMode.name)
        obj.put("dockAutoWrapThreshold", config.dockAutoWrapThreshold)
        obj.put("dockApps", JSONArray(config.dockApps))
        obj.put("homeApps", JSONArray(config.homeApps))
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
    }
}
