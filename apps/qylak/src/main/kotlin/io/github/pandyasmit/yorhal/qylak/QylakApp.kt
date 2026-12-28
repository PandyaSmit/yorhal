package io.github.pandyasmit.yorhal.qylak

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraCanvasBackdrop
import io.github.pandyasmit.yorhal.core.design.backdrop.AuroraMood
import io.github.pandyasmit.yorhal.core.design.components.YorhalFloatingNavBar
import io.github.pandyasmit.yorhal.core.design.components.YorhalNavDestination
import io.github.pandyasmit.yorhal.core.design.motion.ExpressiveMotion
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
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
import io.github.pandyasmit.yorhal.qylak.ui.backup.BackupScreen
import io.github.pandyasmit.yorhal.qylak.ui.editor.EditorBottomSheet
import io.github.pandyasmit.yorhal.qylak.ui.generator.GeneratorScreen
import io.github.pandyasmit.yorhal.qylak.ui.hub.HubScreen
import io.github.pandyasmit.yorhal.qylak.ui.sections.SectionScreen
import io.github.pandyasmit.yorhal.qylak.ui.security.ChangePassphraseDialog
import io.github.pandyasmit.yorhal.qylak.ui.security.SetStepUpPinDialog
import io.github.pandyasmit.yorhal.qylak.ui.security.SettingsScreen
import io.github.pandyasmit.yorhal.qylak.ui.security.StepUpDialog

private enum class RootTab { VAULT, GENERATOR, SECURITY, BACKUP }

private data class AddMenuItem(
    val type: ItemType,
    val label: String,
    val icon: ImageVector,
    val gradient: YorhalGradient,
)

@Composable
fun QylakApp(
    viewModel: VaultViewModel,
    activity: FragmentActivity,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var offerBioAfterCreate by remember { mutableStateOf(false) }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(state.undoAvailableLabel) {
        val label = state.undoAvailableLabel ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = label,
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (res == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.dismissUndo()
    }

    YorhalTheme(
        themeMode = state.prefs.themeMode,
        palette = state.prefs.palette,
        dynamicColor = state.prefs.dynamicColor,
    ) {
        Box(Modifier.fillMaxSize()) {
            when (val status = state.status) {
                VaultStatus.Loading -> AuroraCanvasBackdrop(AuroraMood.AUTH)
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
                    snackbarHostState = snackbarHostState,
                )
            }

            if (offerBioAfterCreate && state.status == VaultStatus.Unlocked) {
                AlertDialog(
                    onDismissRequest = { offerBioAfterCreate = false },
                    icon = { Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(32.dp)) },
                    title = { Text("Enable biometric unlock?") },
                    text = { Text("Bind your encrypted vault key to Android Keystore biometrics for quick 1-tap unlocks whenever you open Qylak.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                offerBioAfterCreate = false
                                viewModel.enableBiometric(activity)
                            },
                            shape = CircleShape,
                        ) { Text("Enable") }
                    },
                    dismissButton = {
                        TextButton(onClick = { offerBioAfterCreate = false }) { Text("Not now") }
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
    snackbarHostState: SnackbarHostState,
) {
    val cs = MaterialTheme.colorScheme
    val state by viewModel.state.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(RootTab.VAULT) }
    var activeSection by remember { mutableStateOf<VaultSection?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var auditFilterIds by remember { mutableStateOf<Set<String>?>(null) }
    var addMenuExpanded by remember { mutableStateOf(false) }

    var editingItem by remember { mutableStateOf<VaultItem?>(null) }
    var creatingType by remember { mutableStateOf<ItemType?>(null) }
    var prefilledPassword by remember { mutableStateOf<String?>(null) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showChangePassDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = addMenuExpanded || activeSection != null || activeTab != RootTab.VAULT) {
        when {
            addMenuExpanded -> addMenuExpanded = false
            activeSection != null -> activeSection = null
            else -> activeTab = RootTab.VAULT
        }
    }

    val mood = when {
        activeTab == RootTab.GENERATOR -> AuroraMood.IRIS
        activeTab == RootTab.SECURITY -> AuroraMood.MINT
        activeTab == RootTab.BACKUP -> AuroraMood.TEAL
        activeSection == VaultSection.CARDS -> AuroraMood.BLUE
        activeSection == VaultSection.PINS -> AuroraMood.INDIGO
        activeSection == VaultSection.LOGINS -> AuroraMood.BERRY
        activeSection == VaultSection.KEYS -> AuroraMood.AMBER
        activeSection == VaultSection.NOTES -> AuroraMood.MINT
        activeSection == VaultSection.PINNED -> AuroraMood.CORAL
        else -> AuroraMood.HOME
    }

    val addOptions = remember {
        listOf(
            AddMenuItem(ItemType.CARD, "Card", Icons.Rounded.CreditCard, YorhalGradient.COBALT),
            AddMenuItem(ItemType.PIN, "PIN", Icons.Rounded.Pin, YorhalGradient.SUNSET),
            AddMenuItem(ItemType.LOGIN, "Login", Icons.Rounded.VpnKey, YorhalGradient.BERRY),
            AddMenuItem(ItemType.KEY, "Key", Icons.Rounded.Key, YorhalGradient.MANGO),
            AddMenuItem(ItemType.NOTE, "Note", Icons.Rounded.NoteAlt, YorhalGradient.MINT),
        )
    }

    // Explicit theme-aware light/dark accents so tab text is ALWAYS readable in dark mode!
    val navDestinations = remember(state.audit.totalIssues) {
        listOf(
            YorhalNavDestination(RootTab.VAULT, "Home", Icons.Rounded.Shield, Color(0xFF006D87), Color(0xFF7CD4EC)),
            YorhalNavDestination(RootTab.GENERATOR, "Gen", Icons.Rounded.AutoFixHigh, Color(0xFF5339B8), Color(0xFFC4B5FD)),
            YorhalNavDestination(RootTab.SECURITY, "Sec", Icons.Rounded.Security, Color(0xFF0E765E), Color(0xFF7EDBA0), badgeCount = state.audit.totalIssues),
            YorhalNavDestination(RootTab.BACKUP, "Backup", Icons.Rounded.Backup, Color(0xFFB54122), Color(0xFFFFB59B)),
        )
    }

    Box(Modifier.fillMaxSize()) {
        AuroraCanvasBackdrop(mood = mood)

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = cs.onBackground,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 88.dp),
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
                    label = "sharedAxisNav",
                ) { (tab, section) ->
                    when (tab) {
                        RootTab.VAULT -> {
                            if (section != null) {
                                SectionScreen(
                                    section = section,
                                    allItems = state.items,
                                    audit = state.audit,
                                    revealedSecret = state.revealed,
                                    onBack = { activeSection = null },
                                    onAddOfType = { creatingType = it },
                                    onEditItem = { editingItem = it },
                                    onCopy = viewModel::copyText,
                                    onRevealSensitive = viewModel::revealAfterStepUp,
                                    onCopySensitive = viewModel::copySensitiveAfterStepUp,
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
                                    hasStepUpPin = state.hasStepUpPin,
                                    hasBiometric = state.hasBiometricSlot,
                                    onQueryChange = { searchQuery = it },
                                    onClearAuditFilter = { auditFilterIds = null },
                                    onClearClipboard = viewModel::clearClipboardNow,
                                    onOpenSection = { activeSection = it },
                                    onOpenItem = { editingItem = it },
                                    onAddFirstItem = { addMenuExpanded = true },
                                    onOpenBackup = { activeTab = RootTab.BACKUP },
                                    onOpenSecurity = { activeTab = RootTab.SECURITY },
                                    onLockNow = viewModel::lockVault,
                                    contentPadding = padding,
                                )
                            }
                        }
                        RootTab.GENERATOR -> GeneratorScreen(
                            onCopy = viewModel::copyText,
                            onUseInLogin = { pw -> prefilledPassword = pw; creatingType = ItemType.LOGIN },
                            contentPadding = padding,
                        )
                        RootTab.SECURITY -> SettingsScreen(
                            prefs = state.prefs,
                            audit = state.audit,
                            hasBiometric = state.hasBiometricSlot,
                            keySecurityLevel = state.keySecurityLevel,
                            biometricReady = state.biometricCapability.isReady(),
                            hasStepUpPin = state.hasStepUpPin,
                            onFilterVaultByIds = { ids ->
                                auditFilterIds = ids
                                activeSection = null
                                activeTab = RootTab.VAULT
                            },
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetPalette = viewModel::setPalette,
                            onToggleBiometric = { enable ->
                                if (enable) viewModel.enableBiometric(activity) else viewModel.disableBiometric()
                            },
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
                            onLoadSamples = viewModel::loadSampleItems,
                            onLockNow = viewModel::lockVault,
                            onWipeVault = viewModel::wipeVaultAndReset,
                            contentPadding = padding,
                        )
                        RootTab.BACKUP -> BackupScreen(
                            itemCount = state.items.size,
                            lastBackupEpochMs = state.prefs.lastBackupEpochMs,
                            pendingImport = state.pendingImport,
                            isEncryptedBackupText = viewModel::isEncryptedBackupText,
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
                            contentPadding = padding,
                        )
                    }
                }

                if (addMenuExpanded) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).clickable { addMenuExpanded = false },
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedVisibility(
                        visible = addMenuExpanded && activeTab == RootTab.VAULT,
                        enter = fadeIn(ExpressiveMotion.fastEffects()) + scaleIn(ExpressiveMotion.fastSpatial(), initialScale = 0.88f),
                        exit = fadeOut(ExpressiveMotion.fastEffects()) + scaleOut(targetScale = 0.88f),
                    ) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (opt in addOptions) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(opt.gradient.spec.brush())
                                        .clickable {
                                            addMenuExpanded = false
                                            creatingType = opt.type
                                        }
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(opt.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(opt.label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YorhalFloatingNavBar(
                            destinations = navDestinations,
                            selected = activeTab,
                            onSelect = { tab ->
                                if (tab == activeTab && tab == RootTab.VAULT && activeSection != null) {
                                    activeSection = null
                                }
                                activeTab = tab
                                addMenuExpanded = false
                                if (tab != RootTab.VAULT) activeSection = null
                            },
                        )
                        FloatingActionButton(
                            onClick = {
                                if (activeTab != RootTab.VAULT) {
                                    activeTab = RootTab.VAULT
                                }
                                addMenuExpanded = !addMenuExpanded
                            },
                            shape = if (addMenuExpanded) CircleShape else RoundedCornerShape(18.dp),
                            containerColor = if (addMenuExpanded) Color(0xFFC23B4B) else Color(0xFF006D87),
                            contentColor = Color.White,
                        ) {
                            Icon(
                                if (addMenuExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = if (addMenuExpanded) "Close menu" else "Add item",
                            )
                        }
                    }
                }
            }
        }
    }

    val openEditorType = creatingType ?: editingItem?.type
    if (openEditorType != null) {
        EditorBottomSheet(
            initialItem = editingItem,
            initialType = openEditorType,
            prefilledPassword = prefilledPassword,
            onDismiss = { editingItem = null; creatingType = null; prefilledPassword = null },
            onSave = { item -> viewModel.upsertItem(item); editingItem = null; creatingType = null; prefilledPassword = null },
            onDelete = { id -> viewModel.deleteItemWithUndo(id); editingItem = null; creatingType = null; prefilledPassword = null },
            onCopy = viewModel::copyText,
            onUnlockSensitiveEdit = { onUnlocked ->
                viewModel.requestStepUp("Unlock CVV / PIN", "Verify identity before viewing or editing", onVerified = onUnlocked)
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
}
