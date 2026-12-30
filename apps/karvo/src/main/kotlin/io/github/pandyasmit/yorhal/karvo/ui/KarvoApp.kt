package io.github.pandyasmit.yorhal.karvo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pandyasmit.yorhal.core.design.components.TacticalBackdrop
import io.github.pandyasmit.yorhal.core.design.components.TacticalBadge
import io.github.pandyasmit.yorhal.core.design.components.TacticalBottomNav
import io.github.pandyasmit.yorhal.core.design.components.TacticalHeaderIconButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalNavItem
import io.github.pandyasmit.yorhal.core.design.components.TacticalToast
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.YorhalTheme
import io.github.pandyasmit.yorhal.karvo.model.KarvoTab
import io.github.pandyasmit.yorhal.karvo.model.SessionStatus
import io.github.pandyasmit.yorhal.karvo.state.KarvoViewModel
import kotlinx.coroutines.delay

@Composable
fun KarvoApp(viewModel: KarvoViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prefs = state.prefs
    var pendingHotspotStart by remember { mutableStateOf(false) }

    val hotspotPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (pendingHotspotStart) {
            pendingHotspotStart = false
            viewModel.startLocalOnlyHotspot()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.startWifiMode()
    }

    val requestWifiStart = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startWifiMode()
        }
    }

    val requestHotspotStart = {
        pendingHotspotStart = true
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        hotspotPermLauncher.launch(perms.toTypedArray())
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addPickedFiles(uris)
    }

    val sharedFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.setSharedFolder(uri)
    }

    val receivedFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.setReceivedFolder(uri)
    }

    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    var permCheckTick by remember { mutableStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                permCheckTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permCheckTick++
    }

    val requestAllPerms = {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        permSettingsLauncher.launch(perms.toTypedArray())
    }

    YorhalTheme(
        tacticalTheme = prefs.tacticalTheme,
        cornerStyle = prefs.cornerStyle,
        semanticSignals = prefs.semanticSignals,
        scanlines = prefs.scanlines,
    ) {
        val t = LocalYorhalTactical.current
        val pendingCount = state.sessions.count { it.status == SessionStatus.PENDING }

        Box(modifier = Modifier.fillMaxSize()) {
            TacticalBackdrop()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "KARVO",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.4.sp,
                                color = t.text,
                            )
                            val badge = if (state.serverRunning) {
                                "${state.networkMode.label} LIVE" to TacticalTone.OK
                            } else {
                                "IDLE" to TacticalTone.DEFAULT
                            }
                            TacticalBadge(badge.first, tone = badge.second)
                        }
                        Text(
                            text = if (state.serverRunning && state.activeUrl.isNotBlank()) {
                                state.activeUrl
                            } else {
                                "LOCAL FILE TRANSFER"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.8.sp,
                            color = t.textDim,
                        )
                    }
                    TacticalHeaderIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Refresh network interfaces",
                        onClick = { viewModel.refreshInterfaces(forceReselect = false) },
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))

                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects())
                        },
                        label = "karvoTabs",
                    ) { tab ->
                        when (tab) {
                            KarvoTab.HOME -> HomeScreen(
                                state = state,
                                onSelectMode = viewModel::setNetworkMode,
                                onStartWifi = requestWifiStart,
                                onStartLocalHotspot = requestHotspotStart,
                                onStartExistingHotspot = viewModel::startWithExistingHotspot,
                                onStop = viewModel::stopAll,
                                onSelectIp = viewModel::selectIp,
                                onRefreshIps = { viewModel.refreshInterfaces(forceReselect = true) },
                                onCopy = viewModel::copyToClipboard,
                                onRotatePair = viewModel::rotatePairingLink,
                                onApproveSession = viewModel::approveSession,
                                onRevokeSession = viewModel::revokeSession,
                                onAbortTransfer = viewModel::abortTransfer,
                            )
                            KarvoTab.FILES -> FilesScreen(
                                state = state,
                                onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                                onPickSharedFolder = { sharedFolderPicker.launch(null) },
                                onClearSharedFolder = { viewModel.setSharedFolder(null) },
                                onPickReceivedFolder = { receivedFolderPicker.launch(null) },
                                onClearReceivedFolder = { viewModel.setReceivedFolder(null) },
                                onRemovePickedFile = viewModel::removePickedFile,
                                onClearPickedFiles = viewModel::clearPickedFiles,
                                onRefresh = viewModel::refreshSharedFiles,
                            )
                            KarvoTab.HISTORY -> HistoryScreen(
                                records = state.history,
                                onClear = viewModel::clearHistory,
                            )
                            KarvoTab.SETTINGS -> SettingsScreen(
                                prefs = prefs,
                                permCheckTick = permCheckTick,
                                onRequestPermissions = requestAllPerms,
                                onSetDeviceName = viewModel::setDeviceName,
                                onSetPort = viewModel::setPort,
                                onSetAutoApprove = viewModel::setAutoApprove,
                                onSetTheme = viewModel::setTacticalTheme,
                                onSetCorner = viewModel::setCornerStyle,
                                onSetSemantic = viewModel::setSemanticSignals,
                                onSetScanlines = viewModel::setScanlines,
                                onClearHistory = viewModel::clearHistory,
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.toast != null,
                        enter = fadeIn(ExpressiveMotion.fastEffects()),
                        exit = fadeOut(ExpressiveMotion.fastEffects()),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        state.toast?.let { msg -> TacticalToast(message = msg) }
                    }
                }

                TacticalBottomNav(
                    items = listOf(
                        TacticalNavItem(KarvoTab.HOME, "HOME", Icons.Outlined.Home, showAlertDot = pendingCount > 0),
                        TacticalNavItem(KarvoTab.FILES, "FILES", Icons.Outlined.Folder),
                        TacticalNavItem(KarvoTab.HISTORY, "LOG", Icons.Outlined.History),
                        TacticalNavItem(KarvoTab.SETTINGS, "SET", Icons.Outlined.Tune),
                    ),
                    selected = state.activeTab,
                    onSelect = viewModel::selectTab,
                    modifier = Modifier.background(t.bgSurface),
                )
            }
        }
    }
}
