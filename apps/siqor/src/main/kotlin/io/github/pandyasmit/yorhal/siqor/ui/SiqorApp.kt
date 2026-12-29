package io.github.pandyasmit.yorhal.siqor.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import io.github.pandyasmit.yorhal.siqor.model.SiqorTab
import io.github.pandyasmit.yorhal.siqor.state.SiqorViewModel
import kotlinx.coroutines.delay

@Composable
fun SiqorApp(viewModel: SiqorViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prefs = state.prefs

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.onPermissionsChanged()
    }

    val requestPerms = {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(2800L)
            viewModel.clearToast()
        }
    }

    YorhalTheme(
        tacticalTheme = prefs.tacticalTheme,
        cornerStyle = prefs.cornerStyle,
        semanticSignals = prefs.semanticSignals,
        scanlines = prefs.scanlines,
    ) {
        val t = LocalYorhalTactical.current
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "SIQOR",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.4.sp,
                                color = t.text,
                            )
                            val pill = when {
                                state.watchdogRunning -> "WATCHDOG" to TacticalTone.OK
                                state.hotspot.isActive -> "AP LIVE" to TacticalTone.OK
                                state.connected.isConnected -> "LINKED" to TacticalTone.INFO
                                else -> "OFFLINE" to TacticalTone.DEFAULT
                            }
                            TacticalBadge(pill.first, pill.second)
                        }
                        Text(
                            text = when (state.selectedTab) {
                                SiqorTab.HOME -> "WI-FI HEALTH & LINK"
                                SiqorTab.SCAN -> "CHANNEL SPECTRUM & AUDIT"
                                SiqorTab.NET -> "LAN, PING, SPEED, DNS & WOL"
                                SiqorTab.HOTSPOT -> "HOTSPOT WORKBENCH"
                                SiqorTab.SETTINGS -> "THEME & THRESHOLDS"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.sp,
                            color = t.textDim,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalHeaderIconButton(
                            icon = Icons.Outlined.Speed,
                            contentDescription = "Speed Test",
                            primary = state.isRunningSpeedTest,
                            onClick = { viewModel.openSpeedTest(autoStart = false) },
                        )
                        TacticalHeaderIconButton(
                            icon = Icons.Outlined.Radar,
                            contentDescription = "Scan Wi-Fi",
                            primary = state.isScanning,
                            onClick = { viewModel.triggerScan() },
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.border))

                // Active screen
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = {
                            fadeIn(ExpressiveMotion.fastEffects()) togetherWith fadeOut(ExpressiveMotion.fastEffects())
                        },
                        label = "siqorTab",
                    ) { tab ->
                        when (tab) {
                            SiqorTab.HOME -> HomeScreen(
                                state = state,
                                onRequestPermissions = requestPerms,
                                onScanNow = viewModel::triggerScan,
                                onOpenTab = viewModel::selectTab,
                                onRunSpeedTest = { viewModel.openSpeedTest(autoStart = true) },
                                onOpenSpeedTab = { viewModel.openSpeedTest(autoStart = false) },
                                onPingGateway = viewModel::openPingForHost,
                                onSaveWifiCredential = viewModel::saveWifiCredential,
                                onDeleteWifiCredential = viewModel::deleteWifiCredential,
                                onToggleTechDetails = { v -> viewModel.updatePrefs { it.copy(showTechnicalDetails = v) } },
                                onToast = viewModel::showToast,
                            )
                            SiqorTab.SCAN -> ScanScreen(
                                state = state,
                                onSelectFilter = viewModel::setScanFilter,
                                onSelectGraphBand = viewModel::setGraphBand,
                                onToggleHideWeak = { v -> viewModel.updatePrefs { it.copy(hideWeakOnGraph = v) } },
                                onScanNow = viewModel::triggerScan,
                                onSaveSnapshot = viewModel::saveChannelSnapshot,
                                onClearSnapshots = viewModel::clearChannelSnapshots,
                                onClearRoamingLog = viewModel::clearRoamingLog,
                                onRequestPermissions = requestPerms,
                                onSelectNetwork = viewModel::selectNetwork,
                                onToast = viewModel::showToast,
                            )
                            SiqorTab.NET -> NetScreen(
                                state = state,
                                onSelectTool = viewModel::selectNetTool,
                                onScanLan = viewModel::scanLanSubnet,
                                onSelectHost = viewModel::selectLanHost,
                                onPingHost = viewModel::openPingForHost,
                                onSetPingTarget = viewModel::setPingTarget,
                                onStartPing = { viewModel.startPing() },
                                onStopPing = viewModel::stopPing,
                                onStartTrace = { viewModel.startTraceroute() },
                                onStopTrace = viewModel::stopTraceroute,
                                onRunSpeedTest = viewModel::runSpeedTest,
                                onCancelSpeedTest = viewModel::cancelSpeedTest,
                                onClearSpeedHistory = viewModel::clearSpeedHistory,
                                onQueryDns = viewModel::queryDns,
                                onAddWol = viewModel::addWolDevice,
                                onDeleteWol = viewModel::deleteWolDevice,
                                onSendWol = viewModel::sendWolPacket,
                                onSaveDeviceLabel = viewModel::saveDeviceLabel,
                                onDeleteDeviceLabel = viewModel::deleteDeviceLabel,
                                onToast = viewModel::showToast,
                            )
                            SiqorTab.HOTSPOT -> HotspotScreen(
                                state = state,
                                onSelectTag = viewModel::setHotspotTag,
                                onStartWatchdog = viewModel::startWatchdog,
                                onStopWatchdog = viewModel::stopWatchdog,
                                onStartLocalHotspot = viewModel::startLocalOnlyHotspot,
                                onStopLocalHotspot = viewModel::stopLocalOnlyHotspot,
                                onProbeClients = viewModel::probeHotspotClients,
                                onSaveCredentials = viewModel::saveHotspotCredentials,
                                onRevealPassword = viewModel::revealSavedPassword,
                                onHidePassword = viewModel::hideSavedPassword,
                                onClearCredentials = viewModel::clearSavedHotspotCredentials,
                                onExportCsv = viewModel::exportSessionsCsv,
                                onClearSessions = viewModel::clearSessions,
                                onSaveDeviceLabel = viewModel::saveDeviceLabel,
                                onDeleteDeviceLabel = viewModel::deleteDeviceLabel,
                                onToast = viewModel::showToast,
                            )
                            SiqorTab.SETTINGS -> SettingsScreen(
                                prefs = prefs,
                                onUpdatePrefs = viewModel::updatePrefs,
                                onExportReport = viewModel::buildDiagnosticsReport,
                                onClearHistory = viewModel::clearSessions,
                                onToast = viewModel::showToast,
                            )
                        }
                    }

                    state.toast?.let { msg ->
                        TacticalToast(
                            message = msg,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                // Docked Tactical bottom nav
                TacticalBottomNav(
                    items = listOf(
                        TacticalNavItem(SiqorTab.HOME, SiqorTab.HOME.label, Icons.Outlined.Home),
                        TacticalNavItem(SiqorTab.SCAN, SiqorTab.SCAN.label, Icons.Outlined.Radar),
                        TacticalNavItem(SiqorTab.NET, SiqorTab.NET.label, Icons.Outlined.Lan),
                        TacticalNavItem(
                            SiqorTab.HOTSPOT,
                            SiqorTab.HOTSPOT.label,
                            Icons.Outlined.Router,
                            showAlertDot = state.hotspot.alertActive.isNotBlank(),
                        ),
                        TacticalNavItem(SiqorTab.SETTINGS, SiqorTab.SETTINGS.label, Icons.Outlined.Tune),
                    ),
                    selected = state.selectedTab,
                    onSelect = viewModel::selectTab,
                )
            }
        }
    }
}
