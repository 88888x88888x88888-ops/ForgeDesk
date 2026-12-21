package com.dimsotis.forgedesk.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimsotis.forgedesk.BuildConfig
import com.dimsotis.forgedesk.R
import com.dimsotis.forgedesk.data.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    config: LauncherConfig,
    badgePermissionGranted: Boolean,
    updateInfo: UpdateInfo?,
    updateChecking: Boolean,
    downloadProgress: Float?,
    updateStatus: String?,
    onUpdateConfig: (LauncherConfig) -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ru = config.lang == "ru"
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header + RU | EN switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (ru) "Настройки ForgeDesk" else "ForgeDesk Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(2.dp),
                ) {
                    listOf("ru" to "RU", "en" to "EN").forEach { (code, label) ->
                        val active = config.lang == code
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onUpdateConfig(config.copy(lang = code)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Default launcher button
            FilledTonalButton(
                onClick = onSetDefaultLauncher,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (ru) "Сделать лаунчером по умолчанию" else "Set as default launcher",
                    maxLines = 1,
                    softWrap = false,
                )
            }

            // Adaptive Dock settings (signature feature!)
            SettingsCard(title = if (ru) "Адаптивный док" else "Adaptive Dock") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DockMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.dockMode == mode,
                            onClick = { onUpdateConfig(config.copy(dockMode = mode)) },
                            label = {
                                Text(
                                    if (ru) mode.labelRu else mode.labelEn,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
                if (config.dockMode == DockMode.AUTO) {
                    Text(
                        text = if (ru) {
                            "Перенос во 2-ю строку от: ${config.dockAutoWrapThreshold} иконок"
                        } else {
                            "Wrap to 2nd row at: ${config.dockAutoWrapThreshold} icons"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = config.dockAutoWrapThreshold.toFloat(),
                        onValueChange = { onUpdateConfig(config.copy(dockAutoWrapThreshold = it.toInt())) },
                        valueRange = 4f..10f,
                        steps = 5,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Подписи в доке" else "Dock labels")
                    Switch(
                        checked = config.showLabelsDock,
                        onCheckedChange = { onUpdateConfig(config.copy(showLabelsDock = it)) },
                    )
                }
            }

            // Icons & Grid
            SettingsCard(title = if (ru) "Сетка и иконки" else "Grid & Icons") {
                Text(
                    if (ru) "Маска иконок" else "Icon mask",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconMask.entries.forEach { mask ->
                        FilterChip(
                            selected = config.mask == mask,
                            onClick = { onUpdateConfig(config.copy(mask = mask)) },
                            label = {
                                Text(
                                    if (ru) mask.labelRu else mask.labelEn,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Колонки: ${config.gridCols}" else "Columns: ${config.gridCols}")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 5, 6).forEach { cols ->
                            FilterChip(
                                selected = config.gridCols == cols,
                                onClick = { onUpdateConfig(config.copy(gridCols = cols)) },
                                label = { Text("$cols", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Подписи на экране" else "Home screen labels")
                    Switch(
                        checked = config.showLabelsHome,
                        onCheckedChange = { onUpdateConfig(config.copy(showLabelsHome = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Встроенные верхние часы" else "Top built-in clock")
                    Switch(
                        checked = config.showTopClock,
                        onCheckedChange = { onUpdateConfig(config.copy(showTopClock = it)) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Блокировка макета" else "Lock home layout")
                    Switch(
                        checked = config.lockLayout,
                        onCheckedChange = { onUpdateConfig(config.copy(lockLayout = it)) },
                    )
                }
            }

            // Notification badges card (works even on custom gallery icons!)
            SettingsCard(title = if (ru) "Уведомления на иконках" else "Notification badges") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Показывать индикаторы" else "Show notification badges")
                    Switch(
                        checked = config.showBadges,
                        onCheckedChange = { onUpdateConfig(config.copy(showBadges = it)) },
                    )
                }
                if (config.showBadges) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (ru) "Показывать число (иначе точка)" else "Show unread count (vs dot)")
                        Switch(
                            checked = config.showBadgeCounts,
                            onCheckedChange = { onUpdateConfig(config.copy(showBadgeCounts = it)) },
                        )
                    }
                    Text(
                        text = if (badgePermissionGranted) {
                            if (ru) "Доступ к уведомлениям включён — индикаторы работают и на своих иконках из галереи."
                            else "Notification access enabled — badges work even on custom gallery icons."
                        } else {
                            if (ru) "Чтобы показывать точки/счётчики на авторских иконках, разрешите доступ к уведомлениям."
                            else "Grant notification access to display dots/counts on custom icons."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (badgePermissionGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!badgePermissionGranted) {
                        OutlinedButton(
                            onClick = onOpenNotificationAccess,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (ru) "Включить доступ к уведомлениям" else "Enable notification access",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Gestures & Backup card
            SettingsCard(title = if (ru) "Жесты" else "Gestures") {
                GestureRow(
                    label = if (ru) "Свайп вверх" else "Swipe up",
                    selected = config.gestureSwipeUp,
                    ru = ru,
                    onSelect = { onUpdateConfig(config.copy(gestureSwipeUp = it)) },
                )
                GestureRow(
                    label = if (ru) "Свайп вниз" else "Swipe down",
                    selected = config.gestureSwipeDown,
                    ru = ru,
                    onSelect = { onUpdateConfig(config.copy(gestureSwipeDown = it)) },
                )
                GestureRow(
                    label = if (ru) "Двойной тап" else "Double tap",
                    selected = config.gestureDoubleTap,
                    ru = ru,
                    onSelect = { onUpdateConfig(config.copy(gestureDoubleTap = it)) },
                )
            }

            SettingsCard(title = if (ru) "Эргономика и приватность" else "Ergonomics & Privacy") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ru) "Режим одной руки (всё ниже)" else "One-handed reach mode")
                    Switch(
                        checked = config.oneHandedMode,
                        onCheckedChange = { onUpdateConfig(config.copy(oneHandedMode = it)) },
                    )
                }
                OutlinedTextField(
                    value = config.hiddenAppsPin,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        onUpdateConfig(config.copy(hiddenAppsPin = digits))
                    },
                    label = { Text(if (ru) "PIN на скрытые приложения (пусто = без PIN)" else "Hidden apps PIN (blank = off)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SettingsCard(title = if (ru) "Бэкап раскладки (JSON)" else "Layout backup (JSON)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (ru) "Экспорт" else "Export", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (ru) "Импорт" else "Import", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Accordee Theme
            SettingsCard(title = if (ru) "Оформление (Accordee)" else "Appearance (Accordee)") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccordeeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.themeMode == mode,
                            onClick = { onUpdateConfig(config.copy(themeMode = mode)) },
                            label = {
                                Text(
                                    if (ru) mode.labelRu else mode.labelEn,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccordeeAccent.entries.forEach { accent ->
                        val selected = config.accent == accent
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accent.dark)
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { onUpdateConfig(config.copy(accent = accent)) },
                        )
                    }
                }
            }

            // Built-in Updater
            SettingsCard(title = if (ru) "Обновления" else "Updates") {
                Text(
                    if (ru) "Текущая версия: v${BuildConfig.VERSION_NAME}" else "Current version: v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = config.githubToken,
                    onValueChange = { onUpdateConfig(config.copy(githubToken = it.trim())) },
                    label = { Text(if (ru) "GitHub Token (для приватного репо)" else "GitHub Token (private repo)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (downloadProgress != null) {
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    )
                    Text(
                        if (ru) "Загрузка: ${(downloadProgress * 100).toInt()}%" else "Downloading: ${(downloadProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!updateStatus.isNullOrBlank()) {
                    Text(
                        updateStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        enabled = !updateChecking && downloadProgress == null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (ru) "Проверить" else "Check",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (updateInfo?.available == true) {
                        Button(
                            onClick = onInstallUpdate,
                            enabled = downloadProgress == null,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "v${updateInfo.latestVersion}",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // About
            SettingsCard(title = "ForgeDesk • v${BuildConfig.VERSION_NAME}") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_winter),
                        contentDescription = "ForgeDesk",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Text(
                        if (ru) {
                            "Нативный Android-лаунчер на Kotlin + Jetpack Compose: адаптивный док (1–2 строки), многостраничный стол, папки, виджеты, меню по долгому тапу и прямая замена иконок без значков в углу."
                        } else {
                            "Native Kotlin + Jetpack Compose Android launcher: adaptive 1–2 row dock, multi-page desktop, folders, widgets, long-press desktop menu, and direct badge-free icon replacement."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GestureRow(
    label: String,
    selected: GestureAction,
    ru: Boolean,
    onSelect: (GestureAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GestureAction.entries.forEach { action ->
                FilterChip(
                    selected = selected == action,
                    onClick = { onSelect(action) },
                    label = {
                        Text(
                            if (ru) action.labelRu else action.labelEn,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 11.sp,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}
