package com.dimsotis.forgedesk

import android.app.ActivityManager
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
import com.dimsotis.forgedesk.data.*
import com.dimsotis.forgedesk.ui.ForgeDeskTheme
import com.dimsotis.forgedesk.ui.LauncherScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var store: LauncherStore
    private lateinit var repo: AppRepository
    private lateinit var updater: UpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyRecentsTaskDescription()

        store = LauncherStore(applicationContext)
        repo = AppRepository(applicationContext)
        updater = UpdateManager(applicationContext)

        setContent {
            var config by remember { mutableStateOf(store.load()) }
            var allApps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
            var drawerOpen by remember { mutableStateOf(false) }
            var settingsOpen by remember { mutableStateOf(false) }
            var pendingIconPkg by remember { mutableStateOf<String?>(null) }

            var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
            var updateChecking by remember { mutableStateOf(false) }
            var downloadProgress by remember { mutableStateOf<Float?>(null) }
            var updateStatus by remember { mutableStateOf<String?>(null) }

            fun persistConfig(next: LauncherConfig) {
                config = next
                store.save(next)
                allApps = repo.loadInstalledApps(next.overrides)
            }

            // Load installed apps & seed default dock/home once on first launch
            LaunchedEffect(Unit) {
                val loaded = withContext(Dispatchers.IO) { repo.loadInstalledApps(config.overrides) }
                allApps = loaded
                if (config.dockApps.isEmpty() && config.homeApps.isEmpty() && loaded.isNotEmpty()) {
                    val seeded = config.copy(
                        dockApps = loaded.take(5).map { it.packageName },
                        homeApps = loaded.drop(5).take(config.gridCols * 3).map { it.packageName },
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

            ForgeDeskTheme(mode = config.themeMode, accent = config.accent) {
                LauncherScreen(
                    config = config,
                    allApps = allApps,
                    iconLoader = { app -> repo.getAppIcon(app.packageName, app.customIconPath) },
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
