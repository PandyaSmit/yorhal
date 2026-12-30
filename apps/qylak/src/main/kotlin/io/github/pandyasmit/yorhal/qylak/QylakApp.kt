package io.github.pandyasmit.yorhal.qylak

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pandyasmit.yorhal.core.design.components.TacticalBackdrop
import io.github.pandyasmit.yorhal.core.design.components.TacticalBottomNav
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalNavItem
import io.github.pandyasmit.yorhal.core.design.components.TacticalToast
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.YorhalTheme
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSection
import io.github.pandyasmit.yorhal.qylak.state.VaultStatus
import io.github.pandyasmit.yorhal.qylak.state.VaultViewModel
import io.github.pandyasmit.yorhal.qylak.ui.auth.CorruptVaultScreen
import io.github.pandyasmit.yorhal.qylak.ui.auth.CreateVaultScreen
import io.github.pandyasmit.yorhal.qylak.ui.auth.PrivacyVeilOverlay
import io.github.pandyasmit.yorhal.qylak.ui.auth.UnlockVaultScreen
import io.github.pandyasmit.yorhal.qylak.ui.auth.isReady
import io.github.pandyasmit.yorhal.qylak.ui.editor.EditorBottomSheet
import io.github.pandyasmit.yorhal.qylak.ui.generator.GeneratorScreen
import io.github.pandyasmit.yorhal.qylak.ui.hub.HubScreen
import io.github.pandyasmit.yorhal.qylak.ui.sections.SectionScreen
import io.github.pandyasmit.yorhal.qylak.ui.security.ChangePassphraseDialog
import io.github.pandyasmit.yorhal.qylak.ui.security.SetStepUpPinDialog
import io.github.pandyasmit.yorhal.qylak.ui.security.SettingsScreen
import io.github.pandyasmit.yorhal.qylak.ui.security.StepUpDialog
import kotlinx.coroutines.delay

private enum class RootTab { VAULT, CARDS, GEN, SEC }

private data class AddTypeOption(
    val type: ItemType,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
)

@Composable
fun QylakApp(
    viewModel: VaultViewModel,
    activity: FragmentActivity,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var offerBioAfterCreate by remember { mutableStateOf(false) }

    LaunchedEffect(state.bannerMessage) {
        if (state.bannerMessage != null) {
            delay(2600L)
            viewModel.clearBanner()
        }
    }

    YorhalTheme(
        tacticalTheme = state.prefs.tacticalTheme,
        cornerStyle = state.prefs.cornerStyle,
        semanticSignals = state.prefs.semanticSignals,
        scanlines = state.prefs.scanlines,
    ) {
        val t = LocalYorhalTactical.current
        Box(Modifier.fillMaxSize()) {
            when (val status = state.status) {
                VaultStatus.Loading -> TacticalBackdrop()
                VaultStatus.NeedsSetup -> CreateVaultScreen(
                    busy = state.busy,
                    error = state.authError,
                    onCreate = { pass ->
                        viewModel.createVault(pass) {
                            if (state.biometricCapability.isReady()) {
                                offerBioAfterCreate = true
                            }
                        }
                    },
                    onClearError = viewModel::clearAuthError,
                )
                VaultStatus.Locked -> UnlockVaultScreen(
                    busy = state.busy,
                    error = state.authError,
                    lockoutSec = state.vaultLockoutSec,
                    hasBiometric = state.hasBiometricSlot,
                    biometricReady = state.biometricCapability.isReady(),
                    onUnlockPassphrase = viewModel::unlockWithPassphrase,
                    onUnlockBiometric = { viewModel.unlockWithBiometric(activity) },
                    onClearError = viewModel::clearAuthError,
                )
                is VaultStatus.Corrupt -> CorruptVaultScreen(
                    reason = status.reason,
                    onWipe = viewModel::wipeVaultAndReset,
                )
                VaultStatus.Unlocked -> UnlockedVaultShell(
                    viewModel = viewModel,
                    activity = activity,
                )
            }

            if (offerBioAfterCreate && state.status == VaultStatus.Unlocked) {
                AlertDialog(
                    onDismissRequest = { offerBioAfterCreate = false },
                    containerColor = t.bgSurface,
                    titleContentColor = t.text,
                    textContentColor = t.textMuted,
                    shape = t.cardShape,
                    icon = { Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = t.accent, modifier = Modifier.size(30.dp)) },
                    title = {
                        Text(
                            "ENABLE BIOMETRIC UNLOCK?",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Text(
                            "Use your fingerprint or face for quick unlocks whenever you open Qylak.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                        )
                    },
                    confirmButton = {
                        TacticalButton(
                            text = "ENABLE",
                            tone = TacticalTone.PRIMARY,
                            onClick = {
                                offerBioAfterCreate = false
                                viewModel.enableBiometric(activity)
                            },
                        )
                    },
                    dismissButton = {
                        TextButton(onClick = { offerBioAfterCreate = false }) {
                            Text("NOT NOW", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted)
                        }
                    },
                )
            }

            if (state.privacyVeilVisible && state.status == VaultStatus.Unlocked) {
                PrivacyVeilOverlay()
            }
        }
    }
}

@Composable
private fun UnlockedVaultShell(
    viewModel: VaultViewModel,
    activity: FragmentActivity,
) {
    val t = LocalYorhalTactical.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(RootTab.VAULT) }
    var activeSection by remember { mutableStateOf<VaultSection?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var auditFilterIds by remember { mutableStateOf<Set<String>?>(null) }
    var showAddPicker by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<VaultItem?>(null) }
    var creatingType by remember { mutableStateOf<ItemType?>(null) }
    var prefilledPassword by remember { mutableStateOf<String?>(null) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showChangePassDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = showAddPicker || activeSection != null || activeTab != RootTab.VAULT) {
        when {
            showAddPicker -> showAddPicker = false
            activeSection != null -> activeSection = null
            else -> activeTab = RootTab.VAULT
        }
    }

    val navItems = remember(state.audit.totalIssues) {
        listOf(
            TacticalNavItem(RootTab.VAULT, "VAULT", Icons.Rounded.Shield),
            TacticalNavItem(RootTab.CARDS, "CARDS", Icons.Rounded.CreditCard),
            TacticalNavItem(RootTab.GEN, "GEN", Icons.Rounded.AutoFixHigh),
            TacticalNavItem(RootTab.SEC, "SEC", Icons.Rounded.Security, showAlertDot = state.audit.totalIssues > 0),
        )
    }

    val addOptions = remember {
        listOf(
            AddTypeOption(ItemType.CARD, "CARD", "Card number, expiry, CVV & PIN", Icons.Rounded.CreditCard),
            AddTypeOption(ItemType.LOGIN, "LOGIN", "Username, password & 2FA code", Icons.Rounded.VpnKey),
            AddTypeOption(ItemType.PIN, "PIN", "UPI, ATM or app PIN", Icons.Rounded.Pin),
            AddTypeOption(ItemType.KEY, "KEY", "API token, SSH or recovery key", Icons.Rounded.Key),
            AddTypeOption(ItemType.NOTE, "NOTE", "Private text note", Icons.Rounded.NoteAlt),
        )
    }

    Box(Modifier.fillMaxSize()) {
        TacticalBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = t.text,
            bottomBar = {
                TacticalBottomNav(
                    items = navItems,
                    selected = activeTab,
                    onSelect = { tab ->
                        if (tab == activeTab && tab == RootTab.VAULT && activeSection != null) {
                            activeSection = null
                        }
                        activeTab = tab
                        if (tab != RootTab.VAULT) activeSection = null
                    },
                    modifier = Modifier.background(t.bgSurface).navigationBarsPadding(),
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = activeTab to activeSection,
                    transitionSpec = {
                        val fromScore = initialState.first.ordinal * 10 + (initialState.second?.ordinal ?: -1)
                        val toScore = targetState.first.ordinal * 10 + (targetState.second?.ordinal ?: -1)
                        val dir = if (toScore >= fromScore) 1 else -1
                        ExpressiveMotion.screenTransition(dir)
                    },
                    label = "tacticalNav",
                ) { (tab, section) ->
                    when (tab) {
                        RootTab.VAULT -> {
                            if (section != null) {
                                SectionScreen(
                                    section = section,
                                    allItems = state.items,
                                    audit = state.audit,
                                    revealedSecret = state.revealed,
                                    clipboardTimeoutSec = state.prefs.clipboardTimeoutSec,
                                    onBack = { activeSection = null },
                                    onAddOfType = { creatingType = it },
                                    onEditItem = { editingItem = it },
                                    onCopy = viewModel::copyText,
                                    onRevealSensitive = viewModel::revealAfterStepUp,
                                    onCopySensitive = { id, field, value -> viewModel.copySensitiveAfterStepUp(id, field, value) },
                                    onHideSecret = viewModel::hideRevealedSecret,
                                    contentPadding = padding,
                                )
                            } else {
                                HubScreen(
                                    items = state.items,
                                    audit = state.audit,
                                    query = searchQuery,
                                    auditFilterIds = auditFilterIds,
                                    clipboardCountdown = state.clipboardCountdown,
                                    homeSectionsLayout = state.prefs.homeSectionsLayout,
                                    hasStepUpPin = state.hasStepUpPin,
                                    hasBiometric = state.hasBiometricSlot,
                                    onQueryChange = { searchQuery = it },
                                    onClearAuditFilter = { auditFilterIds = null },
                                    onClearClipboard = viewModel::clearClipboardNow,
                                    onCopy = viewModel::copyText,
                                    onCopySensitive = { id, field, value, reveal -> viewModel.copySensitiveAfterStepUp(id, field, value, reveal) },
                                    onOpenSection = { activeSection = it },
                                    onOpenItem = { editingItem = it },
                                    onAddFirstItem = { showAddPicker = true },
                                    onOpenBackup = { activeTab = RootTab.SEC },
                                    onOpenSecurity = { activeTab = RootTab.SEC },
                                    onLockNow = viewModel::lockVault,
                                    contentPadding = padding,
                                )
                            }
                        }
                        RootTab.CARDS -> SectionScreen(
                            section = VaultSection.CARDS,
                            allItems = state.items,
                            audit = state.audit,
                            revealedSecret = state.revealed,
                            clipboardTimeoutSec = state.prefs.clipboardTimeoutSec,
                            onBack = null,
                            onAddOfType = { creatingType = it },
                            onEditItem = { editingItem = it },
                            onCopy = viewModel::copyText,
                            onRevealSensitive = viewModel::revealAfterStepUp,
                            onCopySensitive = { id, field, value -> viewModel.copySensitiveAfterStepUp(id, field, value) },
                            onHideSecret = viewModel::hideRevealedSecret,
                            contentPadding = padding,
                        )
                        RootTab.GEN -> GeneratorScreen(
                            onCopy = viewModel::copyText,
                            onUseInLogin = { pw -> prefilledPassword = pw; creatingType = ItemType.LOGIN },
                            contentPadding = padding,
                        )
                        RootTab.SEC -> SettingsScreen(
                            prefs = state.prefs,
                            audit = state.audit,
                            itemCount = state.items.size,
                            hasBiometric = state.hasBiometricSlot,
                            keySecurityLevel = state.keySecurityLevel,
                            biometricReady = state.biometricCapability.isReady(),
                            hasStepUpPin = state.hasStepUpPin,
                            pendingImport = state.pendingImport,
                            isEncryptedBackupText = viewModel::isEncryptedBackupText,
                            onFilterVaultByIds = { ids ->
                                auditFilterIds = ids
                                activeSection = null
                                activeTab = RootTab.VAULT
                            },
                            onSetTacticalTheme = viewModel::setTacticalTheme,
                            onSetCornerStyle = viewModel::setCornerStyle,
                            onSetSemanticSignals = viewModel::setSemanticSignals,
                            onSetScanlines = viewModel::setScanlines,
                            onSetHomeSectionsLayout = viewModel::setHomeSectionsLayout,
                            onToggleBiometric = { enable ->
                                if (enable) viewModel.enableBiometric(activity) else viewModel.disableBiometric()
                            },
                            onSetSkipStepUpWhenUnlocked = viewModel::setSkipStepUpWhenUnlocked,
                            onSetScreenshotBlock = viewModel::setBlockScreenshots,
                            onSetClipboardClear = viewModel::setClipboardClear,
                            onSetClipboardTimeout = viewModel::setClipboardTimeout,
                            onSetAutoLock = viewModel::setAutoLock,
                            onRequestSetStepUpPin = {
                                viewModel.requestStepUp(
                                    title = "Manage Reveal Lock PIN",
                                    subtitle = "Verify identity before changing your 6-digit PIN",
                                ) { showSetPinDialog = true }
                            },
                            onRequestRemoveStepUpPin = {
                                viewModel.requestStepUp(
                                    title = "Remove Reveal Lock PIN",
                                    subtitle = "Verify identity to remove your 6-digit PIN",
                                ) { viewModel.removeStepUpPin() }
                            },
                            onRequestChangePassphrase = {
                                viewModel.requestStepUp(
                                    title = "Verify Master Passphrase",
                                    subtitle = "Confirm current passphrase before rotating your vault key",
                                    requirePassphraseOnly = true,
                                ) { showChangePassDialog = true }
                            },
                            onRequestPassphraseGate = { title, subtitle, onVerified ->
                                viewModel.requestStepUp(title, subtitle, requirePassphraseOnly = true, onVerified = onVerified)
                            },
                            onBuildExport = viewModel::buildExportContent,
                            onMarkExported = viewModel::markBackupCompleted,
                            onPreviewPlainImport = viewModel::previewPlainImport,
                            onDecryptEncryptedImport = viewModel::decryptAndPreviewEncryptedImport,
                            onCommitImport = viewModel::commitImport,
                            onDismissImportPreview = viewModel::dismissImportPreview,
                            onShowError = viewModel::showBanner,
                            onLoadSamples = viewModel::loadSampleItems,
                            onLockNow = viewModel::lockVault,
                            onWipeVault = viewModel::wipeVaultAndReset,
                            contentPadding = padding,
                        )
                    }
                }

                // Floating Tactical Toast / Undo banner
                val undoMsg = state.undoAvailableLabel
                val bannerMsg = state.bannerMessage
                AnimatedVisibility(
                    visible = undoMsg != null || bannerMsg != null,
                    enter = fadeIn(ExpressiveMotion.fastEffects()),
                    exit = fadeOut(ExpressiveMotion.fastEffects()),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 14.dp, end = 14.dp, bottom = padding.calculateBottomPadding() + 10.dp),
                ) {
                    if (undoMsg != null) {
                        TacticalToast(
                            message = undoMsg,
                            actionLabel = "UNDO",
                            onAction = viewModel::undoDelete,
                        )
                    } else if (bannerMsg != null) {
                        TacticalToast(message = bannerMsg)
                    }
                }
            }
        }
    }

    if (showAddPicker) {
        AlertDialog(
            onDismissRequest = { showAddPicker = false },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = {
                Text(
                    "NEW VAULT RECORD",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    addOptions.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(t.bgInset, t.chipShape)
                                .border(1.dp, t.border, t.chipShape)
                                .clickable {
                                    showAddPicker = false
                                    creatingType = opt.type
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(opt.icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f)) {
                                Text(opt.label, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = t.text)
                                Text(opt.subtitle, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, color = t.textDim)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddPicker = false }) {
                    Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = t.textMuted)
                }
            },
        )
    }

    val openEditorType = creatingType ?: editingItem?.type
    if (openEditorType != null) {
        EditorBottomSheet(
            initialItem = editingItem,
            initialType = openEditorType,
            prefilledPassword = prefilledPassword,
            skipStepUpWhenUnlocked = state.prefs.skipStepUpWhenUnlocked,
            onDismiss = { editingItem = null; creatingType = null; prefilledPassword = null },
            onSave = { item -> viewModel.upsertItem(item); editingItem = null; creatingType = null; prefilledPassword = null },
            onDelete = { id -> viewModel.deleteItemWithUndo(id); editingItem = null; creatingType = null; prefilledPassword = null },
            onCopy = viewModel::copyText,
            onUnlockSensitiveEdit = { onUnlocked ->
                if (state.prefs.skipStepUpWhenUnlocked) {
                    onUnlocked()
                } else {
                    viewModel.requestStepUp("Unlock CVV / PIN", "Verify identity before viewing or editing", onVerified = onUnlocked)
                }
            },
        )
    }

    state.pendingStepUp?.let { pending ->
        StepUpDialog(
            title = pending.title,
            subtitle = pending.subtitle,
            hasBiometric = state.hasBiometricSlot && state.biometricCapability.isReady(),
            hasStepUpPin = state.hasStepUpPin,
            requirePassphraseOnly = pending.requirePassphraseOnly,
            stepUpLockoutSec = state.stepUpLockoutSec,
            onBiometric = { onError -> viewModel.verifyStepUpWithBiometric(activity, onError) },
            onVerifyPin = viewModel::verifyStepUpWithPin,
            onVerifyPassphrase = viewModel::verifyStepUpWithPassphrase,
            onDismiss = viewModel::dismissStepUp,
        )
    }

    if (showSetPinDialog) SetStepUpPinDialog(onSave = viewModel::setStepUpPin, onDismiss = { showSetPinDialog = false })
    if (showChangePassDialog) ChangePassphraseDialog(onSave = viewModel::changeMasterPassphrase, onDismiss = { showChangePassDialog = false })

    if (state.prefs.lastSeenVersion != io.github.pandyasmit.yorhal.qylak.ui.security.CURRENT_QYLAK_VERSION) {
        io.github.pandyasmit.yorhal.qylak.ui.security.ReleaseNotesDialog(
            isUpgradePrompt = true,
            onDismiss = {
                viewModel.markReleaseNotesSeen(io.github.pandyasmit.yorhal.qylak.ui.security.CURRENT_QYLAK_VERSION)
            },
        )
    }
}
