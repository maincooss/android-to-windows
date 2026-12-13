package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CustomPageEntity
import com.example.data.ThemeMode
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.components.TopConsoleBar
import com.example.ui.components.deckIconFor
import com.example.ui.screens.ConnectionSettingsScreen
import com.example.ui.screens.CustomDeckScreen
import com.example.ui.screens.PageEditorDialog
import com.example.ui.screens.PageManagerDialog
import com.example.ui.screens.QuickActionsScreen
import com.example.ui.screens.ScriptViewerScreen
import com.example.ui.screens.TrackpadScreen
import com.example.ui.theme.LanPadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            val useDark = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            DisposableEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LanPadTheme(darkTheme = useDark) {
                LanPadApp(vm)
            }
        }
    }
}

@Composable
private fun LanPadApp(vm: MainViewModel) {
    val hosts by vm.hosts.collectAsStateWithLifecycle()
    val activeHost by vm.activeHost.collectAsStateWithLifecycle()
    val customPages by vm.customPages.collectAsStateWithLifecycle()
    val buttons by vm.customButtons.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val status by vm.connectionStatus.collectAsStateWithLifecycle()
    val rttMs by vm.rttMs.collectAsStateWithLifecycle()
    val txPulse by vm.txPulse.collectAsStateWithLifecycle()
    val destination by vm.destination.collectAsStateWithLifecycle()
    val showPageManager by vm.showPageManager.collectAsStateWithLifecycle()
    val showConnection by vm.showConnectionScreen.collectAsStateWithLifecycle()
    val showScript by vm.showScriptScreen.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val discoveredHosts by vm.discoveredHosts.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isTrackpadFullscreen by vm.isTrackpadFullscreen.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var editingActivePage by remember { mutableStateOf<CustomPageEntity?>(null) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeToast()
    }

    if (isTrackpadFullscreen && destination == AppDestination.Trackpad && !showConnection && !showScript) {
        BackHandler { vm.setTrackpadFullscreen(false) }
    }

    // Determine which custom page slot to surface directly in phone bottom bar (<=5 M3 tabs total)
    val pinnedCustomPage = remember(customPages, destination) {
        val curDest = destination
        when {
            customPages.isEmpty() -> null
            curDest is AppDestination.CustomPage -> {
                customPages.firstOrNull { it.id == curDest.pageId } ?: customPages.first()
            }
            else -> customPages.first()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            showScript -> {
                ScriptViewerScreen(
                    onBack = vm::closeScriptViewer,
                    onShowToast = vm::showToast
                )
            }

            showConnection -> {
                ConnectionSettingsScreen(
                    hosts = hosts,
                    activeHost = activeHost,
                    discoveredHosts = discoveredHosts,
                    isScanning = isScanning,
                    settings = settings,
                    onBack = vm::closeConnection,
                    onScanLan = vm::scanLan,
                    onSelectHost = vm::selectHost,
                    onAddDiscovered = vm::addDiscoveredHost,
                    onSaveHost = vm::saveHost,
                    onDeleteHost = vm::deleteHost,
                    onSendWol = vm::sendWol,
                    onSetProtocol = vm::setProtocol,
                    onUpdateSettings = vm::updateSettings,
                    onOpenScriptViewer = vm::openScriptViewer
                )
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    val hideChrome = isTrackpadFullscreen && destination == AppDestination.Trackpad

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail && !hideChrome) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    NavigationBarItem(
                                        selected = destination == AppDestination.Quick,
                                        onClick = { vm.selectDestination(AppDestination.Quick) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Quick) Icons.Rounded.Tune else Icons.Outlined.Tune,
                                                contentDescription = stringResource(R.string.nav_quick)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_quick), maxLines = 1) },
                                        modifier = Modifier.testTag("nav_quick")
                                    )
                                    NavigationBarItem(
                                        selected = destination == AppDestination.Trackpad,
                                        onClick = { vm.selectDestination(AppDestination.Trackpad) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Trackpad) Icons.Rounded.TouchApp else Icons.Outlined.TouchApp,
                                                contentDescription = stringResource(R.string.nav_trackpad)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_trackpad), maxLines = 1) },
                                        modifier = Modifier.testTag("nav_trackpad")
                                    )
                                    NavigationBarItem(
                                        selected = destination == AppDestination.Deck,
                                        onClick = { vm.selectDestination(AppDestination.Deck) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Deck) Icons.Rounded.DashboardCustomize else Icons.Outlined.DashboardCustomize,
                                                contentDescription = stringResource(R.string.nav_deck)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_deck), maxLines = 1) },
                                        modifier = Modifier.testTag("nav_deck")
                                    )
                                    if (pinnedCustomPage != null) {
                                        val isPinnedSelected = destination is AppDestination.CustomPage &&
                                            (destination as AppDestination.CustomPage).pageId == pinnedCustomPage.id
                                        NavigationBarItem(
                                            selected = isPinnedSelected,
                                            onClick = { vm.selectDestination(AppDestination.CustomPage(pinnedCustomPage.id)) },
                                            icon = {
                                                Icon(
                                                    deckIconFor(pinnedCustomPage.iconKey),
                                                    contentDescription = pinnedCustomPage.title
                                                )
                                            },
                                            label = {
                                                Text(
                                                    pinnedCustomPage.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_custom_pinned")
                                        )
                                    }
                                    NavigationBarItem(
                                        selected = false,
                                        onClick = vm::openPageManager,
                                        icon = {
                                            Icon(
                                                if (customPages.isEmpty()) Icons.Rounded.Add else Icons.Rounded.Layers,
                                                contentDescription = "新增或管理页面"
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (customPages.isEmpty()) "新页面" else "页面",
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_page_manager")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail && !hideChrome) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    NavigationRailItem(
                                        selected = destination == AppDestination.Quick,
                                        onClick = { vm.selectDestination(AppDestination.Quick) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Quick) Icons.Rounded.Tune else Icons.Outlined.Tune,
                                                contentDescription = stringResource(R.string.nav_quick)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_quick)) }
                                    )
                                    NavigationRailItem(
                                        selected = destination == AppDestination.Trackpad,
                                        onClick = { vm.selectDestination(AppDestination.Trackpad) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Trackpad) Icons.Rounded.TouchApp else Icons.Outlined.TouchApp,
                                                contentDescription = stringResource(R.string.nav_trackpad)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_trackpad)) }
                                    )
                                    NavigationRailItem(
                                        selected = destination == AppDestination.Deck,
                                        onClick = { vm.selectDestination(AppDestination.Deck) },
                                        icon = {
                                            Icon(
                                                if (destination == AppDestination.Deck) Icons.Rounded.DashboardCustomize else Icons.Outlined.DashboardCustomize,
                                                contentDescription = stringResource(R.string.nav_deck)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_deck)) }
                                    )
                                    customPages.forEach { page ->
                                        val selected = destination is AppDestination.CustomPage &&
                                            (destination as AppDestination.CustomPage).pageId == page.id
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { vm.selectDestination(AppDestination.CustomPage(page.id)) },
                                            icon = { Icon(deckIconFor(page.iconKey), contentDescription = page.title) },
                                            label = { Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                    NavigationRailItem(
                                        selected = false,
                                        onClick = vm::openPageManager,
                                        icon = { Icon(Icons.Rounded.Add, contentDescription = "新增页面") },
                                        label = { Text("新页面") }
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                if (!hideChrome) {
                                    TopConsoleBar(
                                        activeHost = activeHost,
                                        status = status,
                                        protocolMode = settings.protocolMode,
                                        rttMs = rttMs,
                                        txPulse = txPulse,
                                        onOpenConnection = vm::openConnection,
                                        onCycleProtocol = vm::cycleProtocol,
                                        onPingNow = vm::pingNow
                                    )
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (val cur = destination) {
                                        AppDestination.Quick -> QuickActionsScreen(
                                            activeHost = activeHost,
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onSendCommand = vm::sendCommand,
                                            onSendWol = { vm.sendWol() },
                                            onOpenConnection = vm::openConnection,
                                            onShowToast = vm::showToast
                                        )

                                        AppDestination.Trackpad -> TrackpadScreen(
                                            settings = settings,
                                            isFullscreen = isTrackpadFullscreen,
                                            onToggleFullscreen = {
                                                vm.setTrackpadFullscreen(!isTrackpadFullscreen)
                                            },
                                            onUpdateSettings = vm::updateSettings,
                                            onSendCommand = vm::sendCommand,
                                            onShowToast = vm::showToast
                                        )

                                        AppDestination.Deck -> CustomDeckScreen(
                                            pageId = 0L,
                                            pageTitle = "自定义",
                                            pageIconKey = null,
                                            pageAccentKey = null,
                                            buttons = buttons.filter { it.pageId == 0L },
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onExecuteButton = vm::executeCustomButton,
                                            onSaveButton = vm::saveButton,
                                            onDeleteButton = vm::deleteButton,
                                            onReorderButtons = vm::reorderButtons,
                                            onAddFromTemplate = { tpl, grp -> vm.addButtonFromTemplate(tpl, 0L, grp) },
                                            onExportJson = { vm.exportButtonsJson(0L) },
                                            onImportJson = { raw -> vm.importButtonsJson(raw, 0L) },
                                            onOpenPageManager = vm::openPageManager,
                                            onEditCurrentPage = null,
                                            onShowToast = vm::showToast
                                        )

                                        is AppDestination.CustomPage -> {
                                            val page = customPages.firstOrNull { it.id == cur.pageId }
                                            if (page == null) {
                                                LaunchedEffect(cur.pageId) {
                                                    vm.selectDestination(AppDestination.Deck)
                                                }
                                            } else {
                                                CustomDeckScreen(
                                                    pageId = page.id,
                                                    pageTitle = page.title,
                                                    pageIconKey = page.iconKey,
                                                    pageAccentKey = page.accentKey,
                                                    buttons = buttons.filter { it.pageId == page.id },
                                                    hapticsEnabled = settings.hapticsEnabled,
                                                    onExecuteButton = vm::executeCustomButton,
                                                    onSaveButton = vm::saveButton,
                                                    onDeleteButton = vm::deleteButton,
                                                    onReorderButtons = vm::reorderButtons,
                                                    onAddFromTemplate = { tpl, grp ->
                                                        vm.addButtonFromTemplate(tpl, page.id, grp)
                                                    },
                                                    onExportJson = { vm.exportButtonsJson(page.id) },
                                                    onImportJson = { raw -> vm.importButtonsJson(raw, page.id) },
                                                    onOpenPageManager = vm::openPageManager,
                                                    onEditCurrentPage = { editingActivePage = page },
                                                    onShowToast = vm::showToast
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
        }

        if (showPageManager) {
            PageManagerDialog(
                currentDestination = destination,
                customPages = customPages,
                allButtons = buttons,
                onSelectDestination = vm::selectDestination,
                onCreateFromPreset = vm::createPageFromPreset,
                onSavePage = { page -> vm.createOrUpdatePage(page) },
                onDeletePage = vm::deletePage,
                onDismiss = vm::closePageManager
            )
        }

        val editPage = editingActivePage
        if (editPage != null) {
            PageEditorDialog(
                initialPage = editPage,
                onSave = { updated ->
                    vm.createOrUpdatePage(updated, jumpToPage = false)
                    editingActivePage = null
                },
                onDelete = { target ->
                    vm.deletePage(target)
                    editingActivePage = null
                },
                onDismiss = { editingActivePage = null }
            )
        }

        if (showConnection || showScript) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 16.dp)
            )
        }
    }
}
