package com.dimsotis.forgedesk.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

class AppRepository(private val context: Context) {
    private val pm = context.packageManager
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val customDir = File(context.filesDir, "custom_icons").apply { mkdirs() }

    fun loadInstalledApps(overrides: Map<String, AppOverride>): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val selfPkg = context.packageName
        val seen = mutableSetOf<String>()
        return resolved
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg || !seen.add(pkg)) return@mapNotNull null
                val act = ri.activityInfo?.name.orEmpty()
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val ov = overrides[pkg]
                InstalledApp(
                    packageName = pkg,
                    activityName = act,
                    systemLabel = label,
                    customLabel = ov?.customLabel,
                    customIconPath = ov?.customIconPath,
                )
            }
            .sortedBy { it.displayLabel.lowercase() }
    }

    fun getAppIcon(pkg: String, customIconPath: String?): ImageBitmap? {
        val cacheKey = if (!customIconPath.isNullOrBlank()) "$pkg|$customIconPath" else pkg
        iconCache[cacheKey]?.let { return it }

        val bmp: Bitmap? = try {
            if (!customIconPath.isNullOrBlank()) {
                val f = File(customIconPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            } else null
        } catch (_: Exception) {
            null
        } ?: try {
            val drawable = pm.getApplicationIcon(pkg)
            val size = 192
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            out
        } catch (_: Exception) {
            null
        }

        val img = bmp?.asImageBitmap()
        if (img != null) iconCache[cacheKey] = img
        return img
    }

    fun invalidateIcon(pkg: String) {
        iconCache.keys.filter { it == pkg || it.startsWith("$pkg|") }.forEach { iconCache.remove(it) }
    }

    /** Copies and scales a gallery image into internal storage as a clean 256×256 PNG. */
    fun importCustomIcon(pkg: String, sourceUri: Uri): String? {
        return try {
            val raw = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return null
            val targetSize = 256
            val minSide = minOf(raw.width, raw.height)
            val x = (raw.width - minSide) / 2
            val y = (raw.height - minSide) / 2
            val square = Bitmap.createBitmap(raw, x, y, minSide, minSide)
            val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
            val outFile = File(customDir, "${pkg.replace('.', '_')}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (square !== raw) square.recycle()
            if (scaled !== square) scaled.recycle()
            raw.recycle()
            invalidateIcon(pkg)
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun launchApp(pkg: String): Boolean {
        return try {
            val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            } ?: return false
            context.startActivity(launch)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(pkg: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkg")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun uninstallApp(pkg: String) {
        try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$pkg")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openHomeRoleSettings() {
        try {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openWallpaperPicker() {
        try {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SET_WALLPAPER),
                "Выбрать обои / Choose wallpaper",
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {}
    }

    fun searchWeb(query: String) {
        try {
            val url = "https://www.google.com/search?q=" + Uri.encode(query.trim())
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    @SuppressLint("WrongConstant")
    fun expandNotifications() {
        try {
            val sbService = context.getSystemService("statusbar") ?: return
            val sbManager = Class.forName("android.app.StatusBarManager")
            sbManager.getMethod("expandNotificationsPanel").invoke(sbService)
        } catch (_: Exception) {}
    }
}
