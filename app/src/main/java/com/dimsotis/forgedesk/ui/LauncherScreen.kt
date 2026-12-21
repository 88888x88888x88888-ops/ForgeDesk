package com.dimsotis.forgedesk.ui

import android.appwidget.AppWidgetHostView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dimsotis.forgedesk.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LauncherScreen(
    config: LauncherConfig,
    allApps: List<InstalledApp>,
    iconLoader: (InstalledApp) -> ImageBitmap?,
    widgetViewBuilder: (PlacedWidget) -> AppWidgetHostView?,
    drawerOpen: Boolean,
    settingsOpen: Boolean,
    onSetDrawerOpen: (Boolean) -> Unit,
    onSetSettingsOpen: (Boolean) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onExpandNotifications: () -> Unit,
    onUpdateConfig: (LauncherConfig) -> Unit,
    onPickIconForApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onRequestAddWidget: (Int) -> Unit,
    onRemoveWidget: (PlacedWidget) -> Unit,
    updateInfo: UpdateInfo?,
    updateChecking: Boolean,
    downloadProgress: Float?,
    updateStatus: String?,
    onSetDefaultLauncher: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val ru = config.lang == "ru"
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var editingApp by remember { mutableStateOf<InstalledApp?>(null) }
    var editingFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var openFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var homeMenuOpen by remember { mutableStateOf(false) }
    var hiddenAppsOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // Multi-select & bulk move state across pages, dock, and folders
    var selectedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var moveToFolderDialog by remember { mutableStateOf(false) }
    val selectionMode = selectedPkgs.isNotEmpty()

    fun toggleSelection(pkg: String) {
        selectedPkgs = if (pkg in selectedPkgs) selectedPkgs - pkg else selectedPkgs + pkg
    }

    val safePages = remember(config.pages) {
        if (config.pages.isEmpty()) listOf(emptyList()) else config.pages
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { safePages.size })

    fun moveSelectedToPage(targetPage: Int, createNewPage: Boolean = false) {
        val moving = selectedPkgs
        if (moving.isEmpty()) return
        val basePages = if (config.pages.isEmpty()) listOf(emptyList()) else config.pages
        val mutable = basePages.map { list -> list.filterNot { it in moving }.toMutableList() }.toMutableList()
        val destIdx = if (createNewPage) {
            mutable.add(mutableListOf())
            mutable.lastIndex
        } else {
            targetPage.coerceIn(0, mutable.lastIndex)
        }
        for (pkg in moving) {
            if (pkg !in mutable[destIdx]) mutable[destIdx].add(pkg)
        }
        // Also remove from dock if user explicitly moves them onto a desktop page
        onUpdateConfig(config.copy(pages = mutable, dockApps = config.dockApps.filterNot { it in moving }))
        selectedPkgs = emptySet()
        if (createNewPage) {
            scope.launch { pagerState.animateScrollToPage(destIdx) }
        }
    }

    fun moveSelectedToDock() {
        val moving = selectedPkgs
        if (moving.isEmpty()) return
        val nextDock = config.dockApps + moving.filterNot { it in config.dockApps }
        val nextPages = (if (config.pages.isEmpty()) listOf(emptyList()) else config.pages)
            .map { list -> list.filterNot { it in moving } }
        onUpdateConfig(config.copy(pages = nextPages, dockApps = nextDock))
        selectedPkgs = emptySet()
    }

    fun removeSelectedFromHome() {
        val moving = selectedPkgs
        if (moving.isEmpty()) return
        val nextPages = (if (config.pages.isEmpty()) listOf(emptyList()) else config.pages)
            .map { list -> list.filterNot { it in moving } }
        val nextDock = config.dockApps.filterNot { it in moving }
        onUpdateConfig(config.copy(pages = nextPages, dockApps = nextDock))
        selectedPkgs = emptySet()
    }

    // Keep pager inside bounds if a page was deleted
    LaunchedEffect(safePages.size) {
        if (pagerState.currentPage >= safePages.size) {
            pagerState.scrollToPage((safePages.size - 1).coerceAtLeast(0))
        }
    }

    val visibleApps = remember(allApps, config.hiddenApps) {
        allApps.filter { it.packageName !in config.hiddenApps }
    }
    val hiddenAppsList = remember(allApps, config.hiddenApps) {
        allApps.filter { it.packageName in config.hiddenApps }
    }
    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }
    val dockList = remember(config.dockApps, appByPkg) {
        config.dockApps.mapNotNull { appByPkg[it] }
    }

    // Live clock
    var nowText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(config.lang) {
        val locale = if (config.lang == "ru") Locale.forLanguageTag("ru") else Locale.ENGLISH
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
                        Color.Black.copy(alpha = 0.24f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.44f),
                    )
                )
            )
            // Long-press ANY empty space on the desktop -> opens Home Menu!
            .pointerInput(drawerOpen, settingsOpen, homeMenuOpen) {
                detectTapGestures(
                    onLongPress = {
                        if (!drawerOpen && !settingsOpen) {
                            homeMenuOpen = true
                        }
                    }
                )
            }
            .pointerInput(drawerOpen, settingsOpen, homeMenuOpen) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (!drawerOpen && !settingsOpen && !homeMenuOpen) {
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
            // Top bar: selection action bar OR minimal clock + quick actions
            if (selectionMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = { selectedPkgs = emptySet() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = if (ru) "Отмена" else "Cancel", modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (ru) "Выбрано: ${selectedPkgs.size}" else "Selected: ${selectedPkgs.size}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedPkgs.size == 1) {
                            val onlyApp = appByPkg[selectedPkgs.first()]
                            if (onlyApp != null) {
                                IconButton(
                                    onClick = {
                                        selectedPkgs = emptySet()
                                        editingApp = onlyApp
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = if (ru) "Изменить" else "Edit", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        IconButton(
                            onClick = { moveToFolderDialog = true },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = if (ru) "В папку" else "To folder", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { moveSelectedToDock() },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.Dock, contentDescription = if (ru) "В док" else "To dock", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { removeSelectedFromHome() },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = if (ru) "Убрать" else "Remove", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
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
                            onClick = { homeMenuOpen = true },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.30f)),
                        ) {
                            Icon(
                                Icons.Rounded.DashboardCustomize,
                                contentDescription = if (ru) "Меню стола" else "Desktop menu",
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
            }

            // Multi-page Home Screen (HorizontalPager)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                val pageWidgets = config.widgets.filter { it.page == pageIndex }
                val pageFolders = config.folders.filter { it.page == pageIndex }
                val pageApps = safePages.getOrElse(pageIndex) { emptyList() }
                    .filter { it !in config.hiddenApps }
                    .mapNotNull { appByPkg[it] }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onLongPress = { homeMenuOpen = true })
                        },
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(config.gridCols),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Widgets placed on this page
                        items(
                            items = pageWidgets,
                            key = { "wid_${it.appWidgetId}" },
                            span = { GridItemSpan(config.gridCols) },
                        ) { placed ->
                            val view = remember(placed.appWidgetId) { widgetViewBuilder(placed) }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Black.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(placed.heightDp.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (view != null) {
                                        AndroidView(
                                            factory = { view },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                placed.label,
                                                color = Color.White.copy(alpha = 0.8f),
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveWidget(placed) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = if (ru) "Убрать виджет" else "Remove widget",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Folders placed on this page
                        items(
                            items = pageFolders,
                            key = { "fld_${it.id}" },
                        ) { folder ->
                            val previewIcons = folder.apps.take(4).mapNotNull { pkg ->
                                appByPkg[pkg]?.let { iconLoader(it) }
                            }
                            FolderTile(
                                folder = folder,
                                previewIcons = previewIcons,
                                showLabel = config.showLabelsHome,
                                onClick = { openFolder = folder },
                                onLongClick = { editingFolder = folder },
                            )
                        }

                        // Apps placed on this page
                        items(
                            items = pageApps,
                            key = { "app_${pageIndex}_${it.packageName}" },
                        ) { app ->
                            val isSelected = app.packageName in selectedPkgs
                            AppTile(
                                app = app,
                                icon = iconLoader(app),
                                iconSize = 54.dp,
                                mask = config.mask,
                                showLabel = config.showLabelsHome,
                                labelColor = Color.White,
                                selected = isSelected,
                                onClick = {
                                    if (selectionMode) toggleSelection(app.packageName)
                                    else onLaunchApp(app)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleSelection(app.packageName)
                                },
                            )
                        }
                    }

                    if (pageWidgets.isEmpty() && pageFolders.isEmpty() && pageApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (ru) {
                                    "Удерживайте пустое место для меню стола"
                                } else {
                                    "Long-press empty space for desktop menu"
                                },
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 4f)),
                            )
                        }
                    }
                }
            }

            // Floating Move bar when icons are selected (drop onto current page OR new page!)
            AnimatedVisibility(visible = selectionMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { moveSelectedToPage(pagerState.currentPage, createNewPage = false) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.MoveToInbox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (ru) "На экран ${pagerState.currentPage + 1} (${selectedPkgs.size})" else "Move to p.${pagerState.currentPage + 1} (${selectedPkgs.size})",
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        TextButton(
                            onClick = { moveSelectedToPage(0, createNewPage = true) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                        ) {
                            Icon(Icons.Rounded.AddToPhotos, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (ru) "+ Экран" else "+ Page",
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Page indicator dots (when > 1 page) + drawer handle pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (safePages.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(safePages.size) { idx ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .size(if (active) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (active) 0.95f else 0.42f))
                            )
                        }
                    }
                }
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
                                        val isSelected = app.packageName in selectedPkgs
                                        AppTile(
                                            app = app,
                                            icon = iconLoader(app),
                                            iconSize = metrics.iconSizeDp.dp,
                                            mask = config.mask,
                                            showLabel = config.showLabelsDock,
                                            labelColor = Color.White,
                                            labelSizeSp = if (metrics.rows == 2) 9.5f else 11f,
                                            selected = isSelected,
                                            onClick = {
                                                if (selectionMode) toggleSelection(app.packageName)
                                                else onLaunchApp(app)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                toggleSelection(app.packageName)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Swipe-up App Drawer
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

        // Move selected icons into existing or brand-new folder
        if (moveToFolderDialog && selectionMode) {
            var newFolderName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { moveToFolderDialog = false },
                title = { Text(if (ru) "Перенести в папку (${selectedPkgs.size})" else "Move to folder (${selectedPkgs.size})") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (config.folders.isNotEmpty()) {
                            config.folders.forEach { fld ->
                                FilledTonalButton(
                                    onClick = {
                                        val moving = selectedPkgs
                                        val nextFolders = config.folders.map {
                                            if (it.id == fld.id) it.copy(apps = (it.apps + moving).distinct()) else it
                                        }
                                        val nextPages = safePages.map { list -> list.filterNot { it in moving } }
                                        onUpdateConfig(config.copy(folders = nextFolders, pages = nextPages))
                                        selectedPkgs = emptySet()
                                        moveToFolderDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(fld.name, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            label = { Text(if (ru) "Или новая папка" else "Or new folder name") },
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val moving = selectedPkgs
                            val name = newFolderName.trim().ifBlank { if (ru) "Папка" else "Folder" }
                            val fld = HomeFolder(
                                id = "fld_${System.currentTimeMillis()}",
                                name = name,
                                page = pagerState.currentPage,
                                apps = moving.toList(),
                            )
                            val nextPages = safePages.map { list -> list.filterNot { it in moving } }
                            onUpdateConfig(config.copy(folders = config.folders + fld, pages = nextPages))
                            selectedPkgs = emptySet()
                            moveToFolderDialog = false
                        }
                    ) {
                        Text(if (ru) "Создать папку" else "Create folder", maxLines = 1, softWrap = false)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { moveToFolderDialog = false }) {
                        Text(if (ru) "Отмена" else "Cancel", maxLines = 1, softWrap = false)
                    }
                },
            )
        }

        // Open Folder overlay
        openFolder?.let { fld ->
            val liveFolder = config.folders.firstOrNull { it.id == fld.id } ?: fld
            val folderApps = liveFolder.apps.mapNotNull { appByPkg[it] }
            AlertDialog(
                onDismissRequest = { openFolder = null },
                title = { Text(liveFolder.name, fontWeight = FontWeight.Bold) },
                text = {
                    if (folderApps.isEmpty()) {
                        Text(
                            if (ru) {
                                "Папка пуста. Удерживайте любое приложение → «В папку»."
                            } else {
                                "Folder is empty. Long-press any app → \"Add to folder\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(folderApps, key = { it.packageName }) { app ->
                                AppTile(
                                    app = app,
                                    icon = iconLoader(app),
                                    iconSize = 48.dp,
                                    mask = config.mask,
                                    showLabel = true,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        openFolder = null
                                        onLaunchApp(app)
                                    },
                                    onLongClick = {
                                        openFolder = null
                                        editingApp = app
                                    },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { openFolder = null }) {
                        Text(if (ru) "Закрыть" else "Close", maxLines = 1, softWrap = false)
                    }
                },
            )
        }

        // Folder edit dialog (rename / delete)
        editingFolder?.let { fld ->
            var nameText by remember(fld.id) { mutableStateOf(fld.name) }
            AlertDialog(
                onDismissRequest = { editingFolder = null },
                title = { Text(if (ru) "Папка" else "Folder") },
                text = {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        label = { Text(if (ru) "Название" else "Name") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val clean = nameText.trim().ifBlank { fld.name }
                            val updated = config.folders.map {
                                if (it.id == fld.id) it.copy(name = clean) else it
                            }
                            onUpdateConfig(config.copy(folders = updated))
                            editingFolder = null
                        }
                    ) {
                        Text(if (ru) "Сохранить" else "Save", maxLines = 1, softWrap = false)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onUpdateConfig(config.copy(folders = config.folders.filterNot { it.id == fld.id }))
                            editingFolder = null
                        }
                    ) {
                        Text(if (ru) "Удалить" else "Delete", maxLines = 1, softWrap = false)
                    }
                },
            )
        }

        // Long-press empty space Home Menu
        if (homeMenuOpen) {
            HomeMenuSheet(
                ru = ru,
                currentPage = pagerState.currentPage,
                pageCount = safePages.size,
                hiddenCount = hiddenAppsList.size,
                onDismiss = { homeMenuOpen = false },
                onOpenWallpaper = onOpenWallpaperPicker,
                onAddWidget = { onRequestAddWidget(pagerState.currentPage) },
                onAddPage = {
                    val nextPages = safePages + listOf(emptyList())
                    onUpdateConfig(config.copy(pages = nextPages))
                    scope.launch {
                        pagerState.animateScrollToPage(nextPages.size - 1)
                    }
                },
                onRemoveCurrentPage = {
                    val idx = pagerState.currentPage
                    if (safePages.size > 1) {
                        val nextPages = safePages.toMutableList().also { it.removeAt(idx) }
                        val nextFolders = config.folders
                            .filterNot { it.page == idx }
                            .map { if (it.page > idx) it.copy(page = it.page - 1) else it }
                        val nextWidgets = config.widgets
                            .filterNot { it.page == idx }
                            .map { if (it.page > idx) it.copy(page = it.page - 1) else it }
                        onUpdateConfig(
                            config.copy(
                                pages = nextPages,
                                folders = nextFolders,
                                widgets = nextWidgets,
                            )
                        )
                    }
                },
                onCreateFolder = { name ->
                    val folder = HomeFolder(
                        id = "fld_${System.currentTimeMillis()}",
                        name = name,
                        page = pagerState.currentPage,
                        apps = emptyList(),
                    )
                    onUpdateConfig(config.copy(folders = config.folders + folder))
                },
                onOpenHiddenApps = { hiddenAppsOpen = true },
                onOpenSettings = { onSetSettingsOpen(true) },
            )
        }

        if (hiddenAppsOpen) {
            HiddenAppsSheet(
                ru = ru,
                hiddenApps = hiddenAppsList,
                onRestoreApp = { pkg ->
                    onUpdateConfig(config.copy(hiddenApps = config.hiddenApps - pkg))
                },
                onDismiss = { hiddenAppsOpen = false },
            )
        }

        // Long-press app customization sheet
        editingApp?.let { target ->
            val currentApp = appByPkg[target.packageName] ?: target
            val curPageIdx = pagerState.currentPage.coerceIn(0, safePages.size - 1)
            val onCurrentPage = currentApp.packageName in safePages[curPageIdx]
            AppEditSheet(
                app = currentApp,
                icon = iconLoader(currentApp),
                mask = config.mask,
                inDock = currentApp.packageName in config.dockApps,
                onHome = onCurrentPage,
                folders = config.folders,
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
                    val mutablePages = safePages.map { it.toMutableList() }.toMutableList()
                    val list = mutablePages[curPageIdx]
                    if (currentApp.packageName in list) {
                        list.remove(currentApp.packageName)
                    } else {
                        list.add(currentApp.packageName)
                    }
                    onUpdateConfig(config.copy(pages = mutablePages))
                },
                onToggleFolder = { folderId ->
                    val nextFolders = config.folders.map { f ->
                        if (f.id == folderId) {
                            val nextApps = if (currentApp.packageName in f.apps) {
                                f.apps - currentApp.packageName
                            } else {
                                f.apps + currentApp.packageName
                            }
                            f.copy(apps = nextApps)
                        } else f
                    }
                    onUpdateConfig(config.copy(folders = nextFolders))
                },
                onHideApp = {
                    val nextPages = safePages.map { it - currentApp.packageName }
                    val nextFolders = config.folders.map { it.copy(apps = it.apps - currentApp.packageName) }
                    onUpdateConfig(
                        config.copy(
                            hiddenApps = config.hiddenApps + currentApp.packageName,
                            pages = nextPages,
                            folders = nextFolders,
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
private fun FolderTile(
    folder: HomeFolder,
    previewIcons: List<ImageBitmap>,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(2.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = Color.White.copy(alpha = 0.20f),
            modifier = Modifier.size(54.dp),
        ) {
            Box(modifier = Modifier.padding(6.dp)) {
                if (previewIcons.isEmpty()) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = folder.name,
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.Center).size(26.dp),
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                            previewIcons.getOrNull(0)?.let {
                                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)))
                            }
                            previewIcons.getOrNull(1)?.let {
                                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                            previewIcons.getOrNull(2)?.let {
                                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)))
                            }
                            previewIcons.getOrNull(3)?.let {
                                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)))
                            }
                        }
                    }
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = folder.name,
                color = Color.White,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 1f), 4f)),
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
    selected: Boolean = false,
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
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        Box {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = app.displayLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(iconSize).clip(shape),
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
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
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
    folders: List<HomeFolder>,
    ru: Boolean,
    onDismiss: () -> Unit,
    onPickIcon: () -> Unit,
    onResetIcon: () -> Unit,
    onSaveLabel: (String) -> Unit,
    onToggleDock: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleFolder: (String) -> Unit,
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

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickIcon, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (ru) "Своя иконка" else "Custom icon", maxLines = 1, softWrap = false)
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

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onToggleDock, modifier = Modifier.weight(1f)) {
                    Text(
                        if (inDock) { if (ru) "Убрать из дока" else "Remove dock" }
                        else { if (ru) "В док" else "Add to dock" },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                FilledTonalButton(onClick = onToggleHome, modifier = Modifier.weight(1f)) {
                    Text(
                        if (onHome) { if (ru) "Убрать с экрана" else "Remove home" }
                        else { if (ru) "На экран" else "Add to home" },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (folders.isNotEmpty()) {
                Text(
                    if (ru) "Папки" else "Folders",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.take(4).forEach { fld ->
                        val inside = app.packageName in fld.apps
                        FilterChip(
                            selected = inside,
                            onClick = { onToggleFolder(fld.id) },
                            label = { Text(fld.name, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAppInfo, modifier = Modifier.weight(1f)) {
                    Text(if (ru) "О приложении" else "App info", maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = onHideApp, modifier = Modifier.weight(1f)) {
                    Text(if (ru) "Скрыть" else "Hide", maxLines = 1, softWrap = false)
                }
            }

            Button(onClick = { onSaveLabel(labelText) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (ru) "Сохранить" else "Save", maxLines = 1, softWrap = false)
            }
        }
    }
}
