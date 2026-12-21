package com.dimsotis.forgedesk

import android.app.ActivityManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.dimsotis.forgedesk.core.data.BackupManager
import com.dimsotis.forgedesk.core.data.WorkspaceDatabase
import com.dimsotis.forgedesk.data.*
import com.dimsotis.forgedesk.ui.ForgeDeskTheme
import com.dimsotis.forgedesk.ui.LauncherScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var store: LauncherStore
    private lateinit var workspaceDb: WorkspaceDatabase
    private lateinit var repo: AppRepository
    private lateinit var updater: UpdateManager
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private val widgetHostId = 2048

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyRecentsTaskDescription()

        store = LauncherStore(applicationContext)
        workspaceDb = WorkspaceDatabase(applicationContext)
        repo = AppRepository(applicationContext)
        updater = UpdateManager(applicationContext)
        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, widgetHostId)
        appWidgetHost.startListening()

        setContent {
            var config by remember { mutableStateOf(store.load()) }
            // Instant cold-start render from cache before refreshing PackageManager
            var allApps by remember { mutableStateOf(store.loadCachedApps(config.overrides)) }
            val badgeCounts by NotificationBadgeService.counts.collectAsState()
            var badgePermissionGranted by remember {
                mutableStateOf(NotificationBadgeService.isEnabled(applicationContext))
            }
            var drawerOpen by remember { mutableStateOf(false) }
            var settingsOpen by remember { mutableStateOf(false) }
            var pendingIconPkg by remember { mutableStateOf<String?>(null) }
            var pendingWidgetPage by remember { mutableStateOf(0) }
            var pendingWidgetId by remember { mutableStateOf(-1) }

            var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
            var updateChecking by remember { mutableStateOf(false) }
            var downloadProgress by remember { mutableStateOf<Float?>(null) }
            var updateStatus by remember { mutableStateOf<String?>(null) }

            fun persistConfig(next: LauncherConfig) {
                config = next
                store.save(next)
                allApps = repo.loadInstalledApps(next.overrides)
                lifecycleScope.launch(Dispatchers.IO) {
                    workspaceDb.replacePages(next.pages.size, next.gridCols, next.gridRows)
                }
            }

            // Backup export/import via Android Storage Access Framework
            val exportBackup = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        runCatching {
                            contentResolver.openOutputStream(uri)?.use { os ->
                                os.write(BackupManager.exportJson(config).toByteArray(Charsets.UTF_8))
                            }
                        }
                    }
                }
            }
            val importBackup = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch {
                        val raw = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            }.getOrNull()
                        }
                        val restored = raw?.let { BackupManager.importJson(it, config) }
                        if (restored != null) persistConfig(restored)
                    }
                }
            }

            fun addWidgetToConfig(widgetId: Int, page: Int) {
                val info = appWidgetManager.getAppWidgetInfo(widgetId)
                val label = info?.loadLabel(packageManager)?.toString() ?: "Widget"
                val minH = ((info?.minHeight ?: 110) / resources.displayMetrics.density).toInt().coerceIn(88, 280)
                val placed = PlacedWidget(
                    appWidgetId = widgetId,
                    page = page,
                    label = label,
                    heightDp = minH,
                )
                persistConfig(config.copy(widgets = config.widgets + placed))
            }

            // Load ALL system widgets across ALL user profiles (personal + work + dual apps)
            val availableWidgets = remember {
                val collected = linkedMapOf<String, AppWidgetProviderInfo>()
                runCatching {
                    val userMgr = getSystemService(android.os.UserManager::class.java)
                    val profiles = userMgr?.userProfiles ?: emptyList()
                    for (profile in profiles) {
                        val list = runCatching {
                            appWidgetManager.getInstalledProvidersForProfile(profile)
                        }.getOrDefault(emptyList())
                        for (info in list) collected.putIfAbsent(info.provider.flattenToString(), info)
                    }
                }
                runCatching {
                    for (info in appWidgetManager.installedProviders) {
                        collected.putIfAbsent(info.provider.flattenToString(), info)
                    }
                }
                collected.values.toList()
            }
            LaunchedEffect(Unit) {
                val loaded = withContext(Dispatchers.IO) { repo.loadInstalledApps(config.overrides) }
                allApps = loaded
                withContext(Dispatchers.IO) {
                    store.saveCachedApps(loaded)
                    workspaceDb.replaceAppCache(loaded)
                    workspaceDb.replacePages(config.pages.size, config.gridCols, config.gridRows)
                }
                val homeEmpty = config.pages.all { it.isEmpty() } && config.folders.isEmpty() && config.widgets.isEmpty()
                if (config.dockApps.isEmpty() && homeEmpty && loaded.isNotEmpty()) {
                    val seeded = config.copy(
                        dockApps = loaded.take(5).map { it.packageName },
                        pages = listOf(loaded.drop(5).take(config.gridCols * 3).map { it.packageName }),
                    )
                    config = seeded
                    store.save(seeded)
                }
            }

            // Gallery picker for direct badge-free icon replacement
            val iconPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                val pkg = pendingIconPkg ?: return@rememberLauncherForActivityResult
                pendingIconPkg = null
                if (uri != null) {
                    lifecycleScope.launch {
                        val savedPath = withContext(Dispatchers.IO) { repo.importCustomIcon(pkg, uri) }
                        if (savedPath != null) {
                            val old = config.overrides[pkg]
                            val nextOverrides = config.overrides + (pkg to AppOverride(
                                packageName = pkg,
                                customLabel = old?.customLabel,
                                customIconPath = savedPath,
                            ))
                            persistConfig(config.copy(overrides = nextOverrides))
                        }
                    }
                }
            }

            // System widget configure launcher
            val widgetConfigure = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { res ->
                val wid = pendingWidgetId
                pendingWidgetId = -1
                if (res.resultCode == RESULT_OK && wid >= 0) {
                    addWidgetToConfig(wid, pendingWidgetPage)
                } else if (wid >= 0) {
                    appWidgetHost.deleteAppWidgetId(wid)
                }
            }

            // System widget bind launcher (replaces broken ACTION_APPWIDGET_PICK on HyperOS/MIUI)
            val widgetBind = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { res ->
                val wid = res.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId) ?: pendingWidgetId
                pendingWidgetId = -1
                if (res.resultCode == RESULT_OK && wid >= 0) {
                    val info = appWidgetManager.getAppWidgetInfo(wid)
                    if (info?.configure != null) {
                        pendingWidgetId = wid
                        val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                            component = info.configure
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
                        }
                        widgetConfigure.launch(cfgIntent)
                    } else {
                        addWidgetToConfig(wid, pendingWidgetPage)
                    }
                } else if (wid >= 0) {
                    runCatching { appWidgetHost.deleteAppWidgetId(wid) }
                }
            }

            // Back button closes Drawer/Settings instead of leaving the launcher
            DisposableEffect(Unit) {
                val cb = object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        when {
                            settingsOpen -> settingsOpen = false
                            drawerOpen -> drawerOpen = false
                        }
                    }
                }
                onBackPressedDispatcher.addCallback(this@MainActivity, cb)
                onDispose { cb.remove() }
            }

            // Refresh notification-listener permission + installed apps when returning from Settings/Uninstall
            DisposableEffect(this@MainActivity) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        badgePermissionGranted = NotificationBadgeService.isEnabled(applicationContext)
                        lifecycleScope.launch {
                            val loaded = withContext(Dispatchers.IO) { repo.loadInstalledApps(config.overrides) }
                            allApps = loaded
                            withContext(Dispatchers.IO) {
                                store.saveCachedApps(loaded)
                                workspaceDb.replaceAppCache(loaded)
                            }
                        }
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            ForgeDeskTheme(mode = config.themeMode, accent = config.accent) {
                LauncherScreen(
                    config = config,
                    allApps = allApps,
                    badgeCounts = badgeCounts,
                    badgePermissionGranted = badgePermissionGranted,
                    iconLoader = { app -> repo.getAppIcon(app.packageName, app.customIconPath) },
                    widgetViewBuilder = { placed ->
                        val info = appWidgetManager.getAppWidgetInfo(placed.appWidgetId) ?: return@LauncherScreen null
                        appWidgetHost.createView(applicationContext, placed.appWidgetId, info).apply {
                            setAppWidget(placed.appWidgetId, info)
                            val widthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density - 24f).toInt().coerceAtLeast(120)
                            val hDp = placed.heightDp.coerceAtLeast(60)
                            runCatching {
                                @Suppress("DEPRECATION")
                                updateAppWidgetSize(null, widthDp, hDp, widthDp, hDp)
                            }
                        }
                    },
                    availableWidgets = availableWidgets,
                    drawerOpen = drawerOpen,
                    settingsOpen = settingsOpen,
                    onSetDrawerOpen = { drawerOpen = it },
                    onSetSettingsOpen = { settingsOpen = it },
                    onLaunchApp = { repo.launchApp(it.packageName) },
                    onExpandNotifications = { repo.expandNotifications() },
                    onUpdateConfig = ::persistConfig,
                    onPickIconForApp = { pkg ->
                        pendingIconPkg = pkg
                        iconPicker.launch("image/*")
                    },
                    onOpenAppInfo = { repo.openAppInfo(it) },
                    onUninstallApp = { repo.uninstallApp(it) },
                    onOpenWallpaperPicker = { repo.openWallpaperPicker() },
                    onOpenNotificationAccess = { NotificationBadgeService.openSettings(applicationContext) },
                    onExportBackup = { exportBackup.launch("ForgeDesk-backup.json") },
                    onImportBackup = { importBackup.launch(arrayOf("application/json", "text/plain")) },
                    onSearchWeb = { repo.searchWeb(it) },
                    onBindSystemWidget = { info, page ->
                        pendingWidgetPage = page
                        val id = appWidgetHost.allocateAppWidgetId()
                        val allowed = runCatching {
                            appWidgetManager.bindAppWidgetIdIfAllowed(id, info.provider)
                        }.getOrDefault(false)
                        if (allowed) {
                            if (info.configure != null) {
                                pendingWidgetId = id
                                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                                    component = info.configure
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                }
                                widgetConfigure.launch(cfgIntent)
                            } else {
                                addWidgetToConfig(id, page)
                            }
                        } else {
                            pendingWidgetId = id
                            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                            }
                            widgetBind.launch(bindIntent)
                        }
                    },
                    onRemoveWidget = { placed ->
                        try {
                            appWidgetHost.deleteAppWidgetId(placed.appWidgetId)
                        } catch (_: Exception) {}
                        persistConfig(
                            config.copy(widgets = config.widgets.filterNot { it.appWidgetId == placed.appWidgetId })
                        )
                    },
                    updateInfo = updateInfo,
                    updateChecking = updateChecking,
                    downloadProgress = downloadProgress,
                    updateStatus = updateStatus,
                    onSetDefaultLauncher = { repo.openHomeRoleSettings() },
                    onCheckUpdates = {
                        lifecycleScope.launch {
                            updateChecking = true
                            updateStatus = if (config.lang == "ru") "Проверяю обновления..." else "Checking..."
                            val res = updater.checkLatest(config.githubToken)
                            updateInfo = res
                            updateStatus = when {
                                res.error != null -> res.error
                                res.available -> if (config.lang == "ru") "Доступна v${res.latestVersion}!" else "v${res.latestVersion} available!"
                                else -> if (config.lang == "ru") "У вас последняя версия (v${res.currentVersion})" else "Up to date (v${res.currentVersion})"
                            }
                            updateChecking = false
                        }
                    },
                    onInstallUpdate = {
                        val info = updateInfo ?: return@LauncherScreen
                        lifecycleScope.launch {
                            downloadProgress = 0f
                            updateStatus = null
                            try {
                                val st = updater.downloadAndInstall(info, config.githubToken) { frac ->
                                    downloadProgress = frac
                                }
                                updateStatus = if (st == "needs_permission") {
                                    if (config.lang == "ru") "Разрешите установку и нажмите снова" else "Allow installs and tap again"
                                } else {
                                    if (config.lang == "ru") "Установщик запущен" else "Installer launched"
                                }
                            } catch (e: Exception) {
                                updateStatus = e.message ?: e.toString()
                            } finally {
                                downloadProgress = null
                            }
                        }
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        try { appWidgetHost.startListening() } catch (_: Exception) {}
    }

    override fun onStop() {
        super.onStop()
        try { appWidgetHost.stopListening() } catch (_: Exception) {}
    }

    private fun applyRecentsTaskDescription() {
        try {
            val label = "ForgeDesk"
            val iconRes = R.mipmap.ic_launcher
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setTaskDescription(
                    ActivityManager.TaskDescription.Builder()
                        .setLabel(label)
                        .setIcon(iconRes)
                        .build()
                )
            } else {
                val bmp = BitmapFactory.decodeResource(resources, iconRes)
                @Suppress("DEPRECATION")
                setTaskDescription(ActivityManager.TaskDescription(label, bmp))
            }
        } catch (_: Exception) {}
    }
}
