package com.dimsotis.forgedesk.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dimsotis.forgedesk.core.apps.AppCategorizer
import com.dimsotis.forgedesk.core.apps.AppSearchIndex
import com.dimsotis.forgedesk.core.widgets.NativeMiniWidgetCard
import com.dimsotis.forgedesk.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LauncherScreen(
    config: LauncherConfig,
    allApps: List<InstalledApp>,
    badgeCounts: Map<String, Int>,
    badgePermissionGranted: Boolean,
    iconLoader: (InstalledApp) -> ImageBitmap?,
    widgetViewBuilder: (PlacedWidget) -> AppWidgetHostView?,
    availableWidgets: List<AppWidgetProviderInfo>,
    drawerOpen: Boolean,
    settingsOpen: Boolean,
    onSetDrawerOpen: (Boolean) -> Unit,
    onSetSettingsOpen: (Boolean) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onExpandNotifications: () -> Unit,
    onUpdateConfig: (LauncherConfig) -> Unit,
    onPickIconForApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSearchWeb: (String) -> Unit,
    onBindSystemWidget: (AppWidgetProviderInfo, Int) -> Unit,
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
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    var editingApp by remember { mutableStateOf<InstalledApp?>(null) }
    var editingFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var openFolder by remember { mutableStateOf<HomeFolder?>(null) }
    var homeMenuOpen by remember { mutableStateOf(false) }
    var widgetPickerOpen by remember { mutableStateOf(false) }
    var hiddenAppsOpen by remember { mutableStateOf(false) }
    var hiddenPinPromptOpen by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AppCategory.ALL) }

    fun toggleSelection(pkg: String) {
        selectedPkgs = if (pkg in selectedPkgs) selectedPkgs - pkg else selectedPkgs + pkg
    }

    val safePages = remember(config.pages) {
        if (config.pages.isEmpty()) listOf(emptyList()) else config.pages
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { safePages.size })

    // Classic drag-and-drop state
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }
    val dockAppBounds = remember { mutableStateMapOf<String, Rect>() }
    val appBounds = remember { mutableStateMapOf<String, Rect>() }
    val folderBounds = remember { mutableStateMapOf<String, Rect>() }

    var draggedApp by remember { mutableStateOf<InstalledApp?>(null) }
    var dragFromDock by remember { mutableStateOf(false) }
    var dragStartInRoot by remember { mutableStateOf(Offset.Zero) }
    var dragPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var dragMoved by remember { mutableStateOf(false) }
    var edgeFlipToken by remember { mutableIntStateOf(0) }

    val isDragging = draggedApp != null
    val hoverDock = isDragging && dockBounds.contains(dragPosInRoot)
    val hoverFolderId = remember(isDragging, dragPosInRoot, folderBounds.size) {
        if (!isDragging) null
        else folderBounds.entries.firstOrNull { (_, r) -> r.contains(dragPosInRoot) }?.key
    }
    val hoverAppPkg = remember(isDragging, dragPosInRoot, draggedApp, appBounds.size) {
        if (!isDragging) null
        else appBounds.entries.firstOrNull { (pkg, r) ->
            pkg != draggedApp?.packageName && r.contains(dragPosInRoot)
        }?.key
    }

    // Auto-flip page when holding dragged icon at left/right edge (~550ms)
    val edgeWidthPx = with(density) { 44.dp.toPx() }
    LaunchedEffect(isDragging, dragPosInRoot.x, rootWidthPx, edgeFlipToken) {
        if (!isDragging || rootWidthPx <= 0f) return@LaunchedEffect
        val x = dragPosInRoot.x
        when {
            x < edgeWidthPx && pagerState.currentPage > 0 -> {
                delay(520L)
                if (draggedApp != null && dragPosInRoot.x < edgeWidthPx && pagerState.currentPage > 0) {
                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                    edgeFlipToken++
                }
            }
            x > rootWidthPx - edgeWidthPx -> {
                delay(520L)
                if (draggedApp != null && dragPosInRoot.x > rootWidthPx - edgeWidthPx) {
                    if (pagerState.currentPage < safePages.lastIndex) {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        edgeFlipToken++
                    } else if (safePages.size < 8) {
                        val nextPages = safePages + listOf(emptyList())
                        onUpdateConfig(config.copy(pages = nextPages))
                        delay(80L)
                        pagerState.animateScrollToPage(nextPages.lastIndex)
                        edgeFlipToken++
                    }
                }
            }
        }
    }

    // Clear stale bounds when switching pages so drag targets stay accurate
    LaunchedEffect(pagerState.currentPage) {
        appBounds.clear()
        folderBounds.clear()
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

    fun finishDrag() {
        val app = draggedApp ?: return
        val pkg = app.packageName
        val moved = dragMoved
        val droppedInDock = dockBounds.contains(dragPosInRoot)
        val droppedFolder = folderBounds.entries.firstOrNull { (_, r) -> r.contains(dragPosInRoot) }?.key
        val droppedOnApp = appBounds.entries.firstOrNull { (other, r) -> other != pkg && r.contains(dragPosInRoot) }?.key
        val curPage = pagerState.currentPage.coerceIn(0, safePages.lastIndex)

        draggedApp = null
        dragMoved = false

        if (!moved) {
            // Short long-press without moving -> standard context edit sheet!
            editingApp = app
            return
        }

        val nextPages = safePages.map { it.toMutableList() }.toMutableList()
        // Drop into Dock (supports reordering LEFT/RIGHT inside dock AND pinning from desktop!)
        if (droppedInDock) {
            val cleanedPages = nextPages.map { list -> list.filterNot { it == pkg } }
            val nextDock = config.dockApps.filterNot { it == pkg }.toMutableList()
            val targetDockPkg = dockAppBounds.entries.firstOrNull { (other, r) ->
                other != pkg && r.contains(dragPosInRoot)
            }?.key
            if (targetDockPkg != null) {
                val targetIdx = nextDock.indexOf(targetDockPkg)
                if (targetIdx >= 0) nextDock.add(targetIdx, pkg) else nextDock.add(pkg)
            } else {
                // Insert by horizontal position relative to existing dock items
                val insertIdx = nextDock.count { other ->
                    val rect = dockAppBounds[other]
                    rect != null && rect.center.x < dragPosInRoot.x
                }
                nextDock.add(insertIdx.coerceIn(0, nextDock.size), pkg)
            }
            onUpdateConfig(config.copy(pages = cleanedPages, dockApps = nextDock))
            return
        }

        // Drop into Folder
        if (droppedFolder != null) {
            val cleanedPages = nextPages.map { list -> list.filterNot { it == pkg } }
            val nextDock = config.dockApps.filterNot { it == pkg }
            val nextFolders = config.folders.map { f ->
                if (f.id == droppedFolder) f.copy(apps = (f.apps + pkg).distinct()) else f
            }
            onUpdateConfig(config.copy(pages = cleanedPages, dockApps = nextDock, folders = nextFolders))
            return
        }

        // Drop onto Home Page:
        //   - Center of another icon (middle 60%) -> merge BOTH icons into a brand-new folder!
        //   - Outer edge of another icon -> reorder right next to it.
        //   - Empty area -> move onto current page.
        val droppedEntry = appBounds.entries.firstOrNull { (other, r) ->
            other != pkg && r.contains(dragPosInRoot)
        }
        if (droppedEntry != null) {
            val (otherPkg, rect) = droppedEntry
            val relX = (dragPosInRoot.x - rect.left) / rect.width.coerceAtLeast(1f)
            if (relX in 0.20f..0.80f) {
                val cleanedPages = nextPages.map { list -> list.filterNot { it == pkg || it == otherPkg } }
                val nextDock = config.dockApps.filterNot { it == pkg || it == otherPkg }
                val newFolder = HomeFolder(
                    id = "fld_${System.currentTimeMillis()}",
                    name = if (ru) "Папка" else "Folder",
                    page = curPage,
                    apps = listOf(otherPkg, pkg),
                )
                onUpdateConfig(
                    config.copy(
                        pages = cleanedPages,
                        dockApps = nextDock,
                        folders = config.folders + newFolder,
                    )
                )
                return
            }
        }

        for (p in nextPages) p.remove(pkg)
        val nextDock = config.dockApps.filterNot { it == pkg }
        val targetList = nextPages[curPage]
        if (droppedOnApp != null) {
            val insertIdx = targetList.indexOf(droppedOnApp)
            if (insertIdx >= 0) targetList.add(insertIdx, pkg) else targetList.add(pkg)
        } else {
            targetList.add(pkg)
        }
        onUpdateConfig(config.copy(pages = nextPages, dockApps = nextDock))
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

    fun performGesture(action: GestureAction) {
        when (action) {
            GestureAction.DRAWER, GestureAction.SEARCH -> onSetDrawerOpen(true)
            GestureAction.NOTIFICATIONS -> onExpandNotifications()
            GestureAction.HOME_MENU -> homeMenuOpen = true
            GestureAction.SETTINGS -> onSetSettingsOpen(true)
            GestureAction.NONE -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootWidthPx = it.size.width.toFloat() }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.24f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.44f),
                    )
                )
            )
            // Long-press ANY empty space -> Home Menu; Double-tap -> configured gesture!
            .pointerInput(drawerOpen, settingsOpen, homeMenuOpen, isDragging, config.gestureDoubleTap) {
                detectTapGestures(
                    onLongPress = {
                        if (!drawerOpen && !settingsOpen && !isDragging) homeMenuOpen = true
                    },
                    onDoubleTap = {
                        if (!drawerOpen && !settingsOpen && !isDragging) performGesture(config.gestureDoubleTap)
                    },
                )
            }
            .pointerInput(drawerOpen, settingsOpen, homeMenuOpen, isDragging, config.gestureSwipeUp, config.gestureSwipeDown) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (!drawerOpen && !settingsOpen && !homeMenuOpen && !isDragging) {
                            if (totalDrag < -75f) performGesture(config.gestureSwipeUp)
                            else if (totalDrag > 95f) performGesture(config.gestureSwipeDown)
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
            // Top bar: removable clock + quick actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                if (config.showTopClock) {
                    Column(
                        modifier = Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { homeMenuOpen = true }
                            )
                        }
                    ) {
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
                } else {
                    Spacer(Modifier.width(1.dp))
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

            // Multi-page Home Screen (HorizontalPager, lazy: current + 1 neighbor)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = !isDragging,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = if (config.oneHandedMode) 150.dp else 0.dp),
            ) { pageIndex ->
                val pageWidgets = config.widgets.filter { it.page == pageIndex }
                val pageNativeWidgets = config.nativeWidgets.filter { it.page == pageIndex }
                val pageFolders = config.folders.filter { it.page == pageIndex }
                val pageApps = safePages.getOrElse(pageIndex) { emptyList() }
                    .filter { it !in config.hiddenApps }
                    .mapNotNull { appByPkg[it] }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isDragging) {
                            detectTapGestures(onLongPress = { if (!isDragging) homeMenuOpen = true })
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
                        // Built-in zero-IPC Native Mini-Widgets (Clock, Calendar, Quick Notes)
                        items(
                            items = pageNativeWidgets,
                            key = { "nw_${it.id}" },
                            span = { GridItemSpan(config.gridCols) },
                        ) { nw ->
                            NativeMiniWidgetCard(
                                item = nw,
                                ru = ru,
                                quickNote = config.quickNote,
                                onUpdateNote = { text -> onUpdateConfig(config.copy(quickNote = text)) },
                                onResizeHeight = { newH ->
                                    onUpdateConfig(
                                        config.copy(
                                            nativeWidgets = config.nativeWidgets.map {
                                                if (it.id == nw.id) it.copy(heightDp = newH) else it
                                            }
                                        )
                                    )
                                },
                                onRemove = {
                                    onUpdateConfig(
                                        config.copy(
                                            nativeWidgets = config.nativeWidgets.filterNot { it.id == nw.id }
                                        )
                                    )
                                },
                            )
                        }

                        // System widgets placed on this page (with live height resize − / +)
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
                                            update = { v ->
                                                val wDp = (v.resources.displayMetrics.widthPixels / v.resources.displayMetrics.density - 24f).toInt().coerceAtLeast(120)
                                                runCatching {
                                                    @Suppress("DEPRECATION")
                                                    v.updateAppWidgetSize(null, wDp, placed.heightDp, wDp, placed.heightDp)
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(placed.label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val nextH = (placed.heightDp - 24).coerceAtLeast(76)
                                                onUpdateConfig(config.copy(widgets = config.widgets.map {
                                                    if (it.appWidgetId == placed.appWidgetId) it.copy(heightDp = nextH) else it
                                                }))
                                            },
                                            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                                        ) {
                                            Icon(Icons.Rounded.Remove, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                val nextH = (placed.heightDp + 24).coerceAtMost(360)
                                                onUpdateConfig(config.copy(widgets = config.widgets.map {
                                                    if (it.appWidgetId == placed.appWidgetId) it.copy(heightDp = nextH) else it
                                                }))
                                            },
                                            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                                        ) {
                                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                        IconButton(
                                            onClick = { onRemoveWidget(placed) },
                                            modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                                        ) {
                                            Icon(Icons.Rounded.Close, if (ru) "Убрать виджет" else "Remove widget", tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Folders placed on this page
                        items(items = pageFolders, key = { "fld_${it.id}" }) { folder ->
                            val previewIcons = folder.apps.take(4).mapNotNull { pkg ->
                                appByPkg[pkg]?.let { iconLoader(it) }
                            }
                            val highlighted = hoverFolderId == folder.id
                            val folderUnread = if (config.showBadges) {
                                folder.apps.sumOf { badgeCounts[it] ?: 0 }
                            } else 0
                            Box(
                                modifier = Modifier.onGloballyPositioned {
                                    if (pageIndex == pagerState.currentPage) {
                                        folderBounds[folder.id] = it.boundsInRoot()
                                    }
                                }
                            ) {
                                FolderTile(
                                    folder = folder,
                                    previewIcons = previewIcons,
                                    showLabel = config.showLabelsHome,
                                    highlighted = highlighted,
                                    badgeCount = folderUnread,
                                    showBadgeCounts = config.showBadgeCounts,
                                    onClick = { openFolder = folder },
                                    onLongClick = { editingFolder = folder },
                                )
                            }
                        }

                        // Draggable Apps placed on this page
                        items(items = pageApps, key = { "app_${pageIndex}_${it.packageName}" }) { app ->
                            val beingDragged = draggedApp?.packageName == app.packageName
                            val isDropTarget = hoverAppPkg == app.packageName
                            var tileOrigin by remember { mutableStateOf(Offset.Zero) }

                            Box(
                                modifier = Modifier
                                    .onGloballyPositioned {
                                        tileOrigin = it.positionInRoot()
                                        if (pageIndex == pagerState.currentPage) {
                                            appBounds[app.packageName] = it.boundsInRoot()
                                        }
                                    }
                                    .graphicsLayer { alpha = if (beingDragged) 0.22f else 1f }
                                    .pointerInput(app.packageName, pageIndex, config.lockLayout) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                if (config.lockLayout) {
                                                    editingApp = app
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val startRoot = tileOrigin + localOffset
                                                draggedApp = app
                                                dragFromDock = false
                                                dragStartInRoot = startRoot
                                                dragPosInRoot = startRoot
                                                dragMoved = false
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragPosInRoot += dragAmount
                                                if (!dragMoved && (dragPosInRoot - dragStartInRoot).getDistance() > 20f) {
                                                    dragMoved = true
                                                }
                                            },
                                            onDragEnd = { finishDrag() },
                                            onDragCancel = {
                                                // Treat cancel after moving as drop (prevents HyperOS snap-back!)
                                                if (dragMoved) finishDrag()
                                                else {
                                                    draggedApp = null
                                                    dragMoved = false
                                                }
                                            },
                                        )
                                    }
                            ) {
                                AppTile(
                                    app = app,
                                    icon = iconLoader(app),
                                    iconSize = 54.dp,
                                    mask = config.mask,
                                    showLabel = config.showLabelsHome,
                                    labelColor = Color.White,
                                    highlighted = isDropTarget || (multiSelectMode && app.packageName in selectedPkgs),
                                    badgeCount = if (config.showBadges) (badgeCounts[app.packageName] ?: 0) else 0,
                                    showBadgeCounts = config.showBadgeCounts,
                                    handleLongClickInternally = false,
                                    onClick = {
                                        if (multiSelectMode) toggleSelection(app.packageName)
                                        else if (!isDragging) onLaunchApp(app)
                                    },
                                    onLongClick = {},
                                )
                            }
                        }
                    }

                    if (pageWidgets.isEmpty() && pageNativeWidgets.isEmpty() && pageFolders.isEmpty() && pageApps.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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

            // Compact multi-select action bar (only shown when activated from Home Menu -> Select icons)
            AnimatedVisibility(visible = multiSelectMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (ru) "Выбрано: ${selectedPkgs.size}" else "Selected: ${selectedPkgs.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                        )
                        TextButton(
                            enabled = selectedPkgs.isNotEmpty(),
                            onClick = {
                                val moving = selectedPkgs
                                val newFolder = HomeFolder(
                                    id = "fld_${System.currentTimeMillis()}",
                                    name = if (ru) "Папка" else "Folder",
                                    page = pagerState.currentPage,
                                    apps = moving.toList(),
                                )
                                val nextPages = safePages.map { list -> list.filterNot { it in moving } }
                                val nextDock = config.dockApps.filterNot { it in moving }
                                onUpdateConfig(config.copy(pages = nextPages, dockApps = nextDock, folders = config.folders + newFolder))
                                selectedPkgs = emptySet()
                                multiSelectMode = false
                            },
                        ) {
                            Text(if (ru) "В папку" else "Folder", maxLines = 1, softWrap = false, fontSize = 12.sp)
                        }
                        TextButton(
                            enabled = selectedPkgs.isNotEmpty(),
                            onClick = {
                                val moving = selectedPkgs
                                val mutable = safePages.map { list -> list.filterNot { it in moving }.toMutableList() }.toMutableList()
                                val cur = pagerState.currentPage.coerceIn(0, mutable.lastIndex)
                                for (p in moving) mutable[cur].add(p)
                                onUpdateConfig(config.copy(pages = mutable, dockApps = config.dockApps.filterNot { it in moving }))
                                selectedPkgs = emptySet()
                                multiSelectMode = false
                            },
                        ) {
                            Text(if (ru) "Сюда" else "Here", maxLines = 1, softWrap = false, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = {
                                selectedPkgs = emptySet()
                                multiSelectMode = false
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Page indicator dots + drawer handle pill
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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { dockBounds = it.boundsInRoot() }
            ) {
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
                    color = if (hoverDock) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    } else {
                        Color.Black.copy(alpha = 0.40f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp, max = metrics.dockHeightDp.dp + 8.dp)
                        .border(
                            width = if (hoverDock) 2.dp else 0.dp,
                            color = if (hoverDock) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(24.dp),
                        ),
                ) {
                    if (dockList.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (ru) "Перетащите иконку сюда" else "Drag any icon here",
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
                                        val beingDragged = draggedApp?.packageName == app.packageName
                                        val isDockDropTarget = hoverDock && dockAppBounds[app.packageName]?.contains(dragPosInRoot) == true && !beingDragged
                                        var tileOrigin by remember { mutableStateOf(Offset.Zero) }
                                        Box(
                                            modifier = Modifier
                                                .onGloballyPositioned {
                                                    tileOrigin = it.positionInRoot()
                                                    dockAppBounds[app.packageName] = it.boundsInRoot()
                                                }
                                                .graphicsLayer { alpha = if (beingDragged) 0.22f else 1f }
                                                .pointerInput(app.packageName, config.lockLayout) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { localOffset ->
                                                            if (config.lockLayout) {
                                                                editingApp = app
                                                                return@detectDragGesturesAfterLongPress
                                                            }
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            val startRoot = tileOrigin + localOffset
                                                            draggedApp = app
                                                            dragFromDock = true
                                                            dragStartInRoot = startRoot
                                                            dragPosInRoot = startRoot
                                                            dragMoved = false
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragPosInRoot += dragAmount
                                                            if (!dragMoved && (dragPosInRoot - dragStartInRoot).getDistance() > 20f) {
                                                                dragMoved = true
                                                            }
                                                        },
                                                        onDragEnd = { finishDrag() },
                                                        onDragCancel = {
                                                            if (dragMoved) finishDrag()
                                                            else {
                                                                draggedApp = null
                                                                dragMoved = false
                                                            }
                                                        },
                                                    )
                                                }
                                        ) {
                                            AppTile(
                                                app = app,
                                                icon = iconLoader(app),
                                                iconSize = metrics.iconSizeDp.dp,
                                                mask = config.mask,
                                                showLabel = config.showLabelsDock,
                                                labelColor = Color.White,
                                                labelSizeSp = if (metrics.rows == 2) 9.5f else 11f,
                                                highlighted = isDockDropTarget,
                                                badgeCount = if (config.showBadges) (badgeCounts[app.packageName] ?: 0) else 0,
                                                showBadgeCounts = config.showBadgeCounts,
                                                handleLongClickInternally = false,
                                                onClick = { if (!isDragging) onLaunchApp(app) },
                                                onLongClick = {},
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle left/right edge glow cues while dragging an icon (classic page-flip hint!)
        if (isDragging && dragMoved) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .fillMaxHeight(0.55f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (dragPosInRoot.x < edgeWidthPx && pagerState.currentPage > 0) 0.55f else 0.14f),
                                Color.Transparent,
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(24.dp)
                    .fillMaxHeight(0.55f)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.primary.copy(alpha = if (dragPosInRoot.x > rootWidthPx - edgeWidthPx) 0.55f else 0.14f),
                            )
                        )
                    )
            )
        }

        // Floating dragged ghost icon following the finger!
        draggedApp?.let { app ->
            val icon = iconLoader(app)
            val ghostSizePx = with(density) { 60.dp.toPx() }
            val shape = when (config.mask) {
                IconMask.CIRCLE -> CircleShape
                IconMask.NONE -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(60.dp * config.mask.radiusFraction)
            }
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = dragPosInRoot.x - ghostSizePx / 2f
                        translationY = dragPosInRoot.y - ghostSizePx / 2f
                        scaleX = 1.12f
                        scaleY = 1.12f
                        alpha = 0.92f
                    }
                    .size(60.dp)
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(app.displayLabel.take(1).uppercase(), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Swipe-up App Drawer (Grid / Vertical List + Category Tabs + Web Search!)
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            val catApps = remember(visibleApps, selectedCategory) {
                if (selectedCategory == AppCategory.ALL) visibleApps
                else visibleApps.filter { AppCategorizer.categorize(it) == selectedCategory }
            }
            val filtered = remember(catApps, searchQuery) {
                AppSearchIndex.search(catApps, searchQuery)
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        IconButton(
                            onClick = {
                                val next = if (config.drawerViewMode == DrawerViewMode.GRID) DrawerViewMode.LIST else DrawerViewMode.GRID
                                onUpdateConfig(config.copy(drawerViewMode = next))
                            }
                        ) {
                            Icon(
                                if (config.drawerViewMode == DrawerViewMode.GRID) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (ru) "Вид списка" else "Toggle view",
                            )
                        }
                        IconButton(onClick = { onSetDrawerOpen(false) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Category filter tabs
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = {
                                    Text(
                                        if (ru) cat.labelRu else cat.labelEn,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontSize = 11.5.sp,
                                    )
                                },
                            )
                        }
                    }
                    if (searchQuery.trim().isNotEmpty()) {
                        TextButton(
                            onClick = { onSearchWeb(searchQuery) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (ru) "Искать в вебе: «${searchQuery.trim()}»" else "Search web: \"${searchQuery.trim()}\"",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (config.drawerViewMode == DrawerViewMode.GRID) {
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
                                    badgeCount = if (config.showBadges) (badgeCounts[app.packageName] ?: 0) else 0,
                                    showBadgeCounts = config.showBadgeCounts,
                                    onClick = {
                                        onSetDrawerOpen(false)
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { editingApp = app },
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listItems(filtered, key = { it.packageName }) { app ->
                                val icon = iconLoader(app)
                                val unread = if (config.showBadges) (badgeCounts[app.packageName] ?: 0) else 0
                                val shape = when (config.mask) {
                                    IconMask.CIRCLE -> CircleShape
                                    IconMask.NONE -> RoundedCornerShape(0.dp)
                                    else -> RoundedCornerShape(10.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                onSetDrawerOpen(false)
                                                onLaunchApp(app)
                                            },
                                            onLongClick = { editingApp = app },
                                        )
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (icon != null) {
                                        Image(
                                            bitmap = icon,
                                            contentDescription = app.displayLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(40.dp).clip(shape),
                                        )
                                    }
                                    Text(
                                        text = app.displayLabel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (unread > 0) {
                                        NotificationBadge(count = unread, showCount = config.showBadgeCounts)
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
                                "Перетащите иконку на папку, чтобы добавить её сюда."
                            } else {
                                "Drag any icon onto this folder to add it here."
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
                                    badgeCount = if (config.showBadges) (badgeCounts[app.packageName] ?: 0) else 0,
                                    showBadgeCounts = config.showBadgeCounts,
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
                onAddWidget = { widgetPickerOpen = true },
                onAddNativeWidget = { kind ->
                    val nw = NativeWidgetItem(
                        id = "nw_${System.currentTimeMillis()}",
                        page = pagerState.currentPage,
                        kind = kind,
                        spanX = config.gridCols,
                        heightDp = if (kind == NativeWidgetKind.NOTES) 118 else 104,
                    )
                    onUpdateConfig(config.copy(nativeWidgets = config.nativeWidgets + nw))
                },
                onAddPage = {
                    val nextPages = safePages + listOf(emptyList())
                    onUpdateConfig(config.copy(pages = nextPages))
                    scope.launch { pagerState.animateScrollToPage(nextPages.size - 1) }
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
                        onUpdateConfig(config.copy(pages = nextPages, folders = nextFolders, widgets = nextWidgets))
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
                onStartMultiSelect = {
                    selectedPkgs = emptySet()
                    multiSelectMode = true
                },
                onOpenHiddenApps = {
                    if (config.hiddenAppsPin.isNotBlank()) hiddenPinPromptOpen = true
                    else hiddenAppsOpen = true
                },
                onOpenSettings = { onSetSettingsOpen(true) },
            )
        }

        if (widgetPickerOpen) {
            SystemWidgetPickerSheet(
                ru = ru,
                providers = availableWidgets,
                gridCols = config.gridCols,
                onPick = { info -> onBindSystemWidget(info, pagerState.currentPage) },
                onDismiss = { widgetPickerOpen = false },
            )
        }

        if (hiddenPinPromptOpen) {
            var pinInput by remember { mutableStateOf("") }
            var pinError by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { hiddenPinPromptOpen = false },
                title = { Text(if (ru) "Введите PIN" else "Enter PIN") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(6); pinError = false },
                            label = { Text(if (ru) "PIN-код" else "PIN code") },
                            singleLine = true,
                            isError = pinError,
                        )
                        if (pinError) {
                            Text(
                                if (ru) "Неверный PIN" else "Wrong PIN",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (pinInput == config.hiddenAppsPin) {
                                hiddenPinPromptOpen = false
                                hiddenAppsOpen = true
                            } else {
                                pinError = true
                            }
                        }
                    ) {
                        Text(if (ru) "Открыть" else "Unlock", maxLines = 1, softWrap = false)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { hiddenPinPromptOpen = false }) {
                        Text(if (ru) "Отмена" else "Cancel", maxLines = 1, softWrap = false)
                    }
                },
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

        // Standard app customization sheet (custom icon, label, dock, folder, hide, app info)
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
                    if (currentApp.packageName in list) list.remove(currentApp.packageName)
                    else list.add(currentApp.packageName)
                    onUpdateConfig(config.copy(pages = mutablePages))
                },
                onToggleFolder = { folderId ->
                    val nextFolders = config.folders.map { f ->
                        if (f.id == folderId) {
                            val nextApps = if (currentApp.packageName in f.apps) f.apps - currentApp.packageName
                            else f.apps + currentApp.packageName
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
                onUninstall = {
                    editingApp = null
                    onUninstallApp(currentApp.packageName)
                },
            )
        }

        if (settingsOpen) {
            SettingsSheet(
                config = config,
                badgePermissionGranted = badgePermissionGranted,
                updateInfo = updateInfo,
                updateChecking = updateChecking,
                downloadProgress = downloadProgress,
                updateStatus = updateStatus,
                onUpdateConfig = onUpdateConfig,
                onSetDefaultLauncher = onSetDefaultLauncher,
                onOpenNotificationAccess = onOpenNotificationAccess,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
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
    highlighted: Boolean = false,
    badgeCount: Int = 0,
    showBadgeCounts: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (highlighted) 2.dp else 0.dp,
                color = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(2.dp),
    ) {
        Box {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = Color.White.copy(alpha = if (highlighted) 0.36f else 0.20f),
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
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxSize()) {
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
            if (badgeCount > 0) {
                NotificationBadge(
                    count = badgeCount,
                    showCount = showBadgeCounts,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp),
                )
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
    highlighted: Boolean = false,
    badgeCount: Int = 0,
    showBadgeCounts: Boolean = true,
    handleLongClickInternally: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = when (mask) {
        IconMask.CIRCLE -> CircleShape
        IconMask.NONE -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(iconSize * mask.radiusFraction)
    }

    val clickMod = if (handleLongClickInternally) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.pointerInput(app.packageName) {
            detectTapGestures(onTap = { onClick() })
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (highlighted) 2.dp else 0.dp,
                color = if (highlighted) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .then(clickMod)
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
            if (badgeCount > 0) {
                NotificationBadge(
                    count = badgeCount,
                    showCount = showBadgeCounts,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp),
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

@Composable
private fun NotificationBadge(
    count: Int,
    showCount: Boolean,
    modifier: Modifier = Modifier,
) {
    if (showCount) {
        val label = if (count > 99) "99+" else count.toString()
        Box(
            modifier = modifier
                .heightIn(min = 17.dp)
                .widthIn(min = 17.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color(0xFFEF4444))
                .border(1.5.dp, Color.White, RoundedCornerShape(99.dp))
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFFEF4444))
                .border(1.5.dp, Color.White, CircleShape)
        )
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
    onUninstall: () -> Unit,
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
                    Text(if (ru) "Инфо" else "Info", maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = onHideApp, modifier = Modifier.weight(1f)) {
                    Text(if (ru) "Скрыть" else "Hide", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onUninstall,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (ru) "Удалить" else "Delete", maxLines = 1, softWrap = false)
                }
            }

            Button(onClick = { onSaveLabel(labelText) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (ru) "Сохранить" else "Save", maxLines = 1, softWrap = false)
            }
        }
    }
}
