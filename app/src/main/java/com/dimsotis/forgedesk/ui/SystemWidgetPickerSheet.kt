package com.dimsotis.forgedesk.ui

import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.max

private data class WidgetEntry(
    val info: AppWidgetProviderInfo,
    val title: String,
    val appName: String,
    val sizeLabel: String,
)

/**
 * Full-coverage in-app system widget picker showing:
 * - ALL installed providers across ALL user profiles (personal + work + dual apps)
 * - Real preview images (or app icon fallback)
 * - Estimated grid size (WxH)
 * - Instant search & alphabetical app grouping.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemWidgetPickerSheet(
    ru: Boolean,
    providers: List<AppWidgetProviderInfo>,
    gridCols: Int = 4,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val densityDpi = context.resources.displayMetrics.densityDpi
    var query by remember { mutableStateOf("") }

    val entries = remember(providers, gridCols) {
        val seen = mutableSetOf<String>()
        providers.mapNotNull { info ->
            val key = info.provider.flattenToString()
            if (!seen.add(key)) return@mapNotNull null
            val widgetLabel = runCatching { info.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
            val appLabel = runCatching {
                val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrNull().orEmpty()
            val title = widgetLabel.ifBlank { info.provider.shortClassName }
            val cols = max(1, ceil((info.minWidth / density + 30f) / 70f).toInt()).coerceAtMost(gridCols)
            val rows = max(1, ceil((info.minHeight / density + 30f) / 70f).toInt()).coerceAtMost(6)
            WidgetEntry(
                info = info,
                title = title,
                appName = appLabel.ifBlank { info.provider.packageName },
                sizeLabel = "${cols}×${rows}",
            )
        }.sortedWith(compareBy({ it.appName.lowercase() }, { it.title.lowercase() }))
    }

    val filtered = remember(entries, query) {
        if (query.isBlank()) entries
        else {
            val q = query.trim().lowercase()
            entries.filter {
                it.title.lowercase().contains(q) ||
                    it.appName.lowercase().contains(q) ||
                    it.info.provider.packageName.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (ru) "Системные виджеты (${filtered.size})" else "System widgets (${filtered.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (ru) "Поиск виджета или приложения..." else "Search widget or app...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.info.provider.flattenToString() }) { entry ->
                    val preview = remember(entry.info.provider) {
                        loadWidgetPreviewBitmap(context, entry.info, densityDpi)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onPick(entry.info)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (preview != null) {
                                    Image(
                                        bitmap = preview,
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(3.dp),
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Widgets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.title,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    entry.appName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    entry.sizeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadWidgetPreviewBitmap(
    context: android.content.Context,
    info: AppWidgetProviderInfo,
    densityDpi: Int,
): ImageBitmap? {
    return try {
        val drawable = info.loadPreviewImage(context, densityDpi)
            ?: info.loadIcon(context, densityDpi)
            ?: context.packageManager.getApplicationIcon(info.provider.packageName)
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(256) ?: 96
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(192) ?: 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        bmp.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
