package com.dimsotis.forgedesk.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dimsotis.forgedesk.data.NativeWidgetKind
import com.dimsotis.forgedesk.data.InstalledApp

/**
 * Long-press empty home-screen space menu:
 * Wallpapers, Widgets, Add/Remove Page, Create Folder, Hidden Apps, Grid & Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeMenuSheet(
    ru: Boolean,
    currentPage: Int,
    pageCount: Int,
    hiddenCount: Int,
    onDismiss: () -> Unit,
    onOpenWallpaper: () -> Unit,
    onAddWidget: () -> Unit,
    onAddNativeWidget: (NativeWidgetKind) -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onStartMultiSelect: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var showFolderDialog by remember { mutableStateOf(false) }
    var showMiniWidgetDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (ru) "Рабочий стол • Экран ${currentPage + 1} из $pageCount" else "Home Screen • Page ${currentPage + 1} of $pageCount",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            // Primary 2x2 action grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeActionTile(
                    icon = Icons.Rounded.Wallpaper,
                    label = if (ru) "Обои" else "Wallpaper",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenWallpaper() },
                )
                HomeActionTile(
                    icon = Icons.Rounded.Widgets,
                    label = if (ru) "Виджеты" else "Widgets",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onAddWidget() },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeActionTile(
                    icon = Icons.Rounded.AddToPhotos,
                    label = if (ru) "Новый экран" else "Add page",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onAddPage() },
                )
                HomeActionTile(
                    icon = Icons.Rounded.CreateNewFolder,
                    label = if (ru) "Папка" else "New folder",
                    modifier = Modifier.weight(1f),
                    onClick = { showFolderDialog = true },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeActionTile(
                    icon = Icons.Rounded.AutoAwesomeMosaic,
                    label = if (ru) "Мини-виджет" else "Mini widget",
                    modifier = Modifier.weight(1f),
                    onClick = { showMiniWidgetDialog = true },
                )
                HomeActionTile(
                    icon = Icons.Rounded.GridView,
                    label = if (ru) "Сетка и док" else "Grid & Dock",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenSettings() },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeActionTile(
                    icon = Icons.Rounded.Checklist,
                    label = if (ru) "Выбрать иконки" else "Select icons",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onStartMultiSelect() },
                )
                HomeActionTile(
                    icon = Icons.Rounded.VisibilityOff,
                    label = if (ru) "Скрытые ($hiddenCount)" else "Hidden ($hiddenCount)",
                    modifier = Modifier.weight(1f),
                    onClick = { onDismiss(); onOpenHiddenApps() },
                )
            }
            if (pageCount > 1) {
                TextButton(
                    onClick = { onDismiss(); onRemoveCurrentPage() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (ru) "Удалить экран ${currentPage + 1}" else "Remove page ${currentPage + 1}",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }

    if (showMiniWidgetDialog) {
        AlertDialog(
            onDismissRequest = { showMiniWidgetDialog = false },
            title = { Text(if (ru) "Встроенный мини-виджет" else "Built-in mini widget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NativeWidgetKind.entries.forEach { kind ->
                        FilledTonalButton(
                            onClick = {
                                showMiniWidgetDialog = false
                                onDismiss()
                                onAddNativeWidget(kind)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (ru) kind.labelRu else kind.labelEn, maxLines = 1, softWrap = false)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMiniWidgetDialog = false }) {
                    Text(if (ru) "Отмена" else "Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }

    if (showFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text(if (ru) "Новая папка" else "New folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(if (ru) "Название папки" else "Folder name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = folderName.trim().ifBlank { if (ru) "Папка" else "Folder" }
                        showFolderDialog = false
                        onDismiss()
                        onCreateFolder(name)
                    }
                ) {
                    Text(if (ru) "Создать" else "Create", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) {
                    Text(if (ru) "Отмена" else "Cancel", maxLines = 1, softWrap = false)
                }
            },
        )
    }
}

@Composable
private fun HomeActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenAppsSheet(
    ru: Boolean,
    hiddenApps: List<InstalledApp>,
    onRestoreApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (ru) "Скрытые приложения (${hiddenApps.size})" else "Hidden apps (${hiddenApps.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (hiddenApps.isEmpty()) {
                Text(
                    if (ru) "Скрытых приложений пока нет." else "No hidden apps yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(hiddenApps, key = { it.packageName }) { app ->
                        ListTileRow(
                            title = app.displayLabel,
                            subtitle = app.packageName,
                            actionLabel = if (ru) "Вернуть" else "Restore",
                            onAction = { onRestoreApp(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListTileRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onAction) {
            Text(actionLabel, maxLines = 1, softWrap = false)
        }
    }
}
