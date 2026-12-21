package com.dimsotis.forgedesk.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.dimsotis.forgedesk.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val available: Boolean,
    val currentVersion: String,
    val latestVersion: String,
    val downloadUrl: String? = null,
    val assetApiUrl: String? = null,
    val error: String? = null,
)

class UpdateManager(private val context: Context) {
    private val repo = "88888x88888x88888-ops/ForgeDesk"

    // No-redirect client so we can strip Authorization before objects.githubusercontent.com
    private val noRedirectClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatest(githubToken: String = ""): UpdateInfo = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        val reqBuilder = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ForgeDesk/$current")
        val cleanToken = githubToken.trim()
        if (cleanToken.isNotEmpty()) {
            reqBuilder.header("Authorization", "Bearer $cleanToken")
        }
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext UpdateInfo(
                        available = false,
                        currentVersion = current,
                        latestVersion = current,
                        error = "Приватный релиз: укажите GitHub Token в Настройках.",
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext UpdateInfo(
                        available = false,
                        currentVersion = current,
                        latestVersion = current,
                        error = "HTTP ${resp.code}",
                    )
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name", current).removePrefix("v").removePrefix("V")
                val assets = json.optJSONArray("assets")
                var dlUrl: String? = null
                var apiUrl: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name", "").lowercase()
                        if (name.endsWith(".apk")) {
                            dlUrl = a.optString("browser_download_url", "").ifBlank { null }
                            apiUrl = a.optString("url", "").ifBlank { null }
                            break
                        }
                    }
                }
                UpdateInfo(
                    available = isNewer(tag, current) && dlUrl != null,
                    currentVersion = current,
                    latestVersion = tag,
                    downloadUrl = dlUrl,
                    assetApiUrl = apiUrl,
                )
            }
        } catch (e: Exception) {
            UpdateInfo(
                available = false,
                currentVersion = current,
                latestVersion = current,
                error = e.message ?: e.toString(),
            )
        }
    }

    suspend fun downloadAndInstall(
        info: UpdateInfo,
        githubToken: String = "",
        onProgress: (Float) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val cleanToken = githubToken.trim()
        val target = if (cleanToken.isNotEmpty() && !info.assetApiUrl.isNullOrBlank()) {
            info.assetApiUrl
        } else {
            info.downloadUrl
        } ?: error("No APK download URL")

        val reqBuilder = Request.Builder()
            .url(target)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ForgeDesk/${BuildConfig.VERSION_NAME}")
        if (cleanToken.isNotEmpty() && target.contains("api.github.com")) {
            reqBuilder.header("Authorization", "Bearer $cleanToken")
        }

        val initialResp = noRedirectClient.newCall(reqBuilder.build()).execute()
        val streamResp = if (initialResp.code in 300..399) {
            val location = initialResp.header("Location") ?: error("Redirect missing Location")
            initialResp.close()
            // Drop Authorization header before hitting objects.githubusercontent.com
            val redirReq = Request.Builder()
                .url(location)
                .header("User-Agent", "ForgeDesk/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(redirReq).execute()
        } else {
            initialResp
        }

        val outFile = File(context.cacheDir, "ForgeDesk-v${info.latestVersion}.apk")
        streamResp.use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("Empty response body")
            val total = body.contentLength()
            var received = 0L
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    var lastReport = -1f
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        received += read
                        if (total > 0) {
                            val frac = (received.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            if (frac - lastReport >= 0.02f || frac >= 1f) {
                                lastReport = frac
                                withContext(Dispatchers.Main) { onProgress(frac) }
                            }
                        }
                    }
                    output.flush()
                }
            }
        }

        withContext(Dispatchers.Main) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return@withContext "needs_permission"
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            "started"
        }
    }

    companion object {
        fun isNewer(candidate: String, current: String): Boolean {
            val cParts = candidate.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
            val curParts = current.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
            val len = maxOf(cParts.size, curParts.size)
            for (i in 0 until len) {
                val a = cParts.getOrElse(i) { 0 }
                val b = curParts.getOrElse(i) { 0 }
                if (a != b) return a > b
            }
            return false
        }
    }
}
