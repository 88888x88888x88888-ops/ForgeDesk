package com.dimsotis.forgedesk.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dimsotis.forgedesk.data.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LauncherScreen(
    config: LauncherConfig,
    allApps: List<InstalledApp>,
    iconLoader: (InstalledApp) -> ImageBitmap?,
    drawerOpen: Boolean,
    settingsOpen: Boolean,
    onSetDrawerOpen: (Boolean) -> Unit,
    onSetSettingsOpen: (Boolean) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onExpandNotifications: () -> Unit,
    onUpdateConfig: (LauncherConfig) -> Unit,
    onPickIconForApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    updateInfo: UpdateInfo?,
    updateChecking: Boolean,
    downloadProgress: Float?,
    updateStatus: String?,
    onSetDefaultLauncher: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val ru = config.lang == "ru"
    var editingApp by remember { mutableStateOf<InstalledApp?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val visibleApps = remember(allApps, config.hiddenApps) {
        allApps.filter { it.packageName !in config.hiddenApps }
    }
    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }

    // Seed dock/home on first launch so the user sees a working home screen immediately
    val dockList = remember(config.dockApps, appByPkg) {
        config.dockApps.mapNotNull { appByPkg[it] }
    }
    val homeList = remember(config.homeApps, appByPkg, config.hiddenApps) {
        config.homeApps
            .filter { it !in config.hiddenApps }
            .mapNotNull { appByPkg[it] }
    }

    // Live clock for top of home screen
    var nowText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(config.lang) {
        val locale = if (config.lang == "ru") Locale("ru") else Locale.ENGLISH
        val timeFmt = SimpleDateFormat("HH:mm", locale)
        val dateFmt = SimpleDateFormat("EEEE, d MMMM", locale)
        while (true) {
            val now = Date()
            nowText = timeFmt.format(now)
            dateText = dateFmt.format(now).replaceFirstChar { it.uppercase(locale) }
            delay(15_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.25f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.42f),
                    )
                )
            )
            .pointerInput(drawerOpen, settingsOpen) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (!drawerOpen && !settingsOpen) {
                            if (totalDrag < -75f) onSetDrawerOpen(true)
                            else if (totalDrag > 95f) onExpandNotifications()
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: minimal clock + quick settings icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = nowText,
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Light,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 2f), 8f)),
                    )
                    Text(
                        text = dateText,
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 14.sp,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 1f), 6f)),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { onSetDrawerOpen(true) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.30f)),
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = if (ru) "Поиск" else "Search",
                            tint = Color.White,
                        )
                    }
                    IconButton(
                        onClick = { onSetSettingsOpen(true) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.30f)),
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = if (ru) "Настройки" else "Settings",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Home screen grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(config.gridCols),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(homeList, key = { it.packageName }) { app ->
                    AppTile(
                        app = app,
                        icon = iconLoader(app),
                        iconSize = 54.dp,
                        mask = config.mask,
                        showLabel = config.showLabelsHome,
                        labelColor = Color.White,
                        onClick = { onLaunchApp(app) },
                        onLongClick = { editingApp = app },
                    )
                }
            }

            // Hint pill to pull up all apps
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }

            // Signature ADAPTIVE DOCK (1 row auto-scale OR compact 2 rows!)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val metrics = AdaptiveDockLayout.compute(
                    itemCount = dockList.size,
                    availableWidthDp = maxWidth.value,
                    mode = config.dockMode,
                    autoWrapThreshold = config.dockAutoWrapThreshold,
                    showLabels = config.showLabelsDock,
                )
                val rows = AdaptiveDockLayout.splitRows(dockList, metrics)

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.40f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp, max = metrics.dockHeightDp.dp + 8.dp),
                ) {
                    if (dockList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (ru) {
                                    "Удерживайте приложение, чтобы добавить в док"
                                } else {
                                    "Long-press any app to pin it to the dock"
                                },
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 12.dp,
                                    vertical = if (metrics.rows == 2) 8.dp else 10.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(metrics.verticalGapDp.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            rows.forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    rowApps.forEach { app ->
                                        AppTile(
                                            app = app,
                                            icon = iconLoader(app),
                                            iconSize = metrics.iconSizeDp.dp,
                                            mask = config.mask,
                                            showLabel = config.showLabelsDock,
                                            labelColor = Color.White,
                                            labelSizeSp = if (metrics.rows == 2) 9.5f else 11f,
                                            onClick = { onLaunchApp(app) },
                                            onLongClick = { editingApp = app },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Swipe-up App Drawer overlay
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            val filtered = remember(visibleApps, searchQuery) {
                if (searchQuery.isBlank()) visibleApps
                else {
                    val q = searchQuery.trim().lowercase()
                    visibleApps.filter {
                        it.displayLabel.lowercase().contains(q) ||
                            it.systemLabel.lowercase().contains(q) ||
                            it.packageName.lowercase().contains(q)
                    }
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(if (ru) "Поиск приложений..." else "Search apps...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = null)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onSetDrawerOpen(false) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(config.gridCols),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            AppTile(
                                app = app,
                                icon = iconLoader(app),
                                iconSize = 52.dp,
                                mask = config.mask,
                                showLabel = true,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                onClick = {
                                    onSetDrawerOpen(false)
                                    onLaunchApp(app)
                                },
                                onLongClick = { editingApp = app },
                            )
                        }
                    }
                }
            }
        }

        // Long-press customization sheet (direct badge-free icon & label editor!)
        editingApp?.let { target ->
            val currentApp = appByPkg[target.packageName] ?: target
            AppEditSheet(
                app = currentApp,
                icon = iconLoader(currentApp),
                mask = config.mask,
                inDock = currentApp.packageName in config.dockApps,
                onHome = currentApp.packageName in config.homeApps,
                ru = ru,
                onDismiss = { editingApp = null },
                onPickIcon = { onPickIconForApp(currentApp.packageName) },
                onResetIcon = {
                    val old = config.overrides[currentApp.packageName]
                    val updated = if (old?.customLabel.isNullOrBlank()) {
                        config.overrides - currentApp.packageName
                    } else {
                        config.overrides + (currentApp.packageName to old!!.copy(customIconPath = null))
                    }
                    onUpdateConfig(config.copy(overrides = updated))
                },
                onSaveLabel = { newLabel ->
                    val clean = newLabel.trim().ifBlank { null }
                    val old = config.overrides[currentApp.packageName]
                    val updated = if (clean == null && old?.customIconPath.isNullOrBlank()) {
                        config.overrides - currentApp.packageName
                    } else {
                        config.overrides + (currentApp.packageName to AppOverride(
                            packageName = currentApp.packageName,
                            customLabel = clean,
                            customIconPath = old?.customIconPath,
                        ))
                    }
                    onUpdateConfig(config.copy(overrides = updated))
                    editingApp = null
                },
                onToggleDock = {
                    val next = if (currentApp.packageName in config.dockApps) {
                        config.dockApps - currentApp.packageName
                    } else {
                        config.dockApps + currentApp.packageName
                    }
                    onUpdateConfig(config.copy(dockApps = next))
                },
                onToggleHome = {
                    val next = if (currentApp.packageName in config.homeApps) {
                        config.homeApps - currentApp.packageName
                    } else {
                        config.homeApps + currentApp.packageName
                    }
                    onUpdateConfig(config.copy(homeApps = next))
                },
                onHideApp = {
                    onUpdateConfig(
                        config.copy(
                            hiddenApps = config.hiddenApps + currentApp.packageName,
                            homeApps = config.homeApps - currentApp.packageName,
                            dockApps = config.dockApps - currentApp.packageName,
                        )
                    )
                    editingApp = null
                },
                onAppInfo = {
                    editingApp = null
                    onOpenAppInfo(currentApp.packageName)
                },
            )
        }

        if (settingsOpen) {
            SettingsSheet(
                config = config,
                updateInfo = updateInfo,
                updateChecking = updateChecking,
                downloadProgress = downloadProgress,
                updateStatus = updateStatus,
                onUpdateConfig = onUpdateConfig,
                onSetDefaultLauncher = onSetDefaultLauncher,
                onCheckUpdates = onCheckUpdates,
                onInstallUpdate = onInstallUpdate,
                onDismiss = { onSetSettingsOpen(false) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: InstalledApp,
    icon: ImageBitmap?,
    iconSize: Dp,
    mask: IconMask,
    showLabel: Boolean,
    labelColor: Color,
    labelSizeSp: Float = 11.5f,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = when (mask) {
        IconMask.CIRCLE -> CircleShape
        IconMask.NONE -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(iconSize * mask.radiusFraction)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(iconSize)
                    .clip(shape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = app.displayLabel.take(1).uppercase(),
                    color = labelColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = (iconSize.value * 0.4f).sp,
                )
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = app.displayLabel,
                color = labelColor,
                fontSize = labelSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = if (labelColor == Color.White) {
                    TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 1f), 4f))
                } else {
                    TextStyle.Default
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppEditSheet(
    app: InstalledApp,
    icon: ImageBitmap?,
    mask: IconMask,
    inDock: Boolean,
    onHome: Boolean,
    ru: Boolean,
    onDismiss: () -> Unit,
    onPickIcon: () -> Unit,
    onResetIcon: () -> Unit,
    onSaveLabel: (String) -> Unit,
    onToggleDock: () -> Unit,
    onToggleHome: () -> Unit,
    onHideApp: () -> Unit,
    onAppInfo: () -> Unit,
) {
    var labelText by remember(app.packageName, app.customLabel) {
        mutableStateOf(app.displayLabel)
    }
    val shape = when (mask) {
        IconMask.CIRCLE -> CircleShape
        IconMask.NONE -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(56.dp * mask.radiusFraction)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(shape),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        app.displayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onPickIcon,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (ru) "Своя иконка" else "Custom icon",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (!app.customIconPath.isNullOrBlank()) {
                    OutlinedButton(onClick = onResetIcon) {
                        Text(if (ru) "Сброс" else "Reset", maxLines = 1, softWrap = false)
                    }
                }
            }

            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it },
                label = { Text(if (ru) "Подпись (можно оставить пустой)" else "Label (can be blank)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onToggleDock,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (inDock) {
                            if (ru) "Убрать из дока" else "Remove dock"
                        } else {
                            if (ru) "В док" else "Add to dock"
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                FilledTonalButton(
                    onClick = onToggleHome,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (onHome) {
                            if (ru) "Убрать с экрана" else "Remove home"
                        } else {
                            if (ru) "На экран" else "Add to home"
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAppInfo,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (ru) "О приложении" else "App info", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onHideApp,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (ru) "Скрыть" else "Hide", maxLines = 1, softWrap = false)
                }
            }

            Button(
                onClick = { onSaveLabel(labelText) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (ru) "Сохранить" else "Save", maxLines = 1, softWrap = false)
            }
        }
    }
}
