package io.github.pandyasmit.yorhal.qylak.state

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pandyasmit.yorhal.core.crypto.DomainHashRecord
import io.github.pandyasmit.yorhal.core.crypto.EncryptedEnvelope
import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import io.github.pandyasmit.yorhal.core.crypto.SecretZeroizer
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricCapability
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricKeystoreHelper
import io.github.pandyasmit.yorhal.core.crypto.android.BiometricResult
import io.github.pandyasmit.yorhal.core.crypto.android.KeySecurityLevel
import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.HomeSectionsLayout
import io.github.pandyasmit.yorhal.core.design.theme.SeedPalette
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.core.design.theme.ThemeMode
import io.github.pandyasmit.yorhal.core.storage.EnvelopeLoadResult
import io.github.pandyasmit.yorhal.core.storage.LockoutPolicy
import io.github.pandyasmit.yorhal.qylak.clipboard.SensitiveClipboardManager
import io.github.pandyasmit.yorhal.qylak.crypto.SecurityAudit
import io.github.pandyasmit.yorhal.qylak.crypto.VaultAuditReport
import io.github.pandyasmit.yorhal.qylak.data.InteropCodecs
import io.github.pandyasmit.yorhal.qylak.data.VaultRepository
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.AutoLockOption
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ConflictMode
import io.github.pandyasmit.yorhal.qylak.model.ExportFormat
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.MergePreview
import io.github.pandyasmit.yorhal.qylak.model.PIN_REVEAL_SECONDS
import io.github.pandyasmit.yorhal.qylak.model.QYLAK_SCHEMA
import io.github.pandyasmit.yorhal.qylak.model.QYLAK_STEP_UP_PIN_DOMAIN
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.model.VaultSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant

sealed interface VaultStatus {
    data object Loading : VaultStatus
    data object NeedsSetup : VaultStatus
    data object Locked : VaultStatus
    data object Unlocked : VaultStatus
    data class Corrupt(val reason: String) : VaultStatus
}

data class RevealedSecret(
    val itemId: String,
    val field: SensitiveField,
    val secondsLeft: Int,
)

data class PendingStepUp(
    val title: String,
    val subtitle: String,
    val requirePassphraseOnly: Boolean = false,
    val onVerified: () -> Unit,
)

data class ClipboardCountdown(
    val label: String,
    val remainingSec: Int,
)

data class VaultUiState(
    val status: VaultStatus = VaultStatus.Loading,
    val prefs: AppPrefs = AppPrefs(),
    val items: List<VaultItem> = emptyList(),
    val audit: VaultAuditReport = VaultAuditReport(score = 100),
    val hasBiometricSlot: Boolean = false,
    val keySecurityLevel: KeySecurityLevel = KeySecurityLevel.UNKNOWN,
    val biometricCapability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val hasStepUpPin: Boolean = false,
    val busy: Boolean = false,
    val authError: String? = null,
    val bannerMessage: String? = null,
    val undoAvailableLabel: String? = null,
    val privacyVeilVisible: Boolean = false,
    val vaultLockoutSec: Int = 0,
    val stepUpLockoutSec: Int = 0,
    val revealed: RevealedSecret? = null,
    val clipboardCountdown: ClipboardCountdown? = null,
    val pendingStepUp: PendingStepUp? = null,
    val pendingImport: MergePreview? = null,
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VaultRepository(application)
    private val saveMutex = Mutex()

    private val _state = MutableStateFlow(VaultUiState())
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    private var envelope: EncryptedEnvelope? = null
    private var activeDek: ByteArray? = null
    private var stepUpPinRecord: DomainHashRecord? = null
    private var sessionGeneration: Long = 0L
    private var pausedAtElapsedMs: Long? = null
    private var lastDeletedItem: VaultItem? = null

    private var revealTimerJob: Job? = null
    private var lockoutTimerJob: Job? = null
    private var undoTimerJob: Job? = null
    private var clipboardTimerJob: Job? = null

    init {
        refreshFromDisk()
    }

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(getApplication<Application>().contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun keyLevelFor(env: EncryptedEnvelope?): KeySecurityLevel {
        val alias = env?.biometricSlot?.keyAlias ?: return KeySecurityLevel.UNKNOWN
        return BiometricKeystoreHelper.keySecurityLevel(alias)
    }

    private fun refreshFromDisk() {
        viewModelScope.launch {
            val prefs = withContext(Dispatchers.IO) { repository.loadPrefs() }
            val result = withContext(Dispatchers.IO) { repository.loadEnvelope() }
            val bioCap = BiometricKeystoreHelper.capability(getApplication())

            when (result) {
                EnvelopeLoadResult.Missing -> {
                    envelope = null
                    _state.update {
                        it.copy(status = VaultStatus.NeedsSetup, prefs = prefs, biometricCapability = bioCap, hasBiometricSlot = false)
                    }
                }
                is EnvelopeLoadResult.Loaded -> {
                    envelope = result.envelope
                    _state.update {
                        it.copy(
                            status = VaultStatus.Locked,
                            prefs = prefs,
                            biometricCapability = bioCap,
                            hasBiometricSlot = result.envelope.biometricSlot != null,
                            keySecurityLevel = keyLevelFor(result.envelope),
                        )
                    }
                    startLockoutTicker()
                }
                is EnvelopeLoadResult.Corrupt -> {
                    envelope = null
                    _state.update {
                        it.copy(status = VaultStatus.Corrupt(result.reason), prefs = prefs, biometricCapability = bioCap, hasBiometricSlot = false)
                    }
                }
            }
        }
    }

    private fun startLockoutTicker() {
        lockoutTimerJob?.cancel()
        lockoutTimerJob = viewModelScope.launch {
            while (true) {
                val nowEpoch = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                val boot = currentBootCount()
                val p = _state.value.prefs
                val vSec = ((LockoutPolicy.remainingLockoutMs(p.vaultLockout, nowEpoch, nowElapsed, boot) + 999) / 1000).toInt()
                val sSec = ((LockoutPolicy.remainingLockoutMs(p.stepUpLockout, nowEpoch, nowElapsed, boot) + 999) / 1000).toInt()
                _state.update { it.copy(vaultLockoutSec = vSec, stepUpLockoutSec = sSec) }
                if (vSec == 0 && sSec == 0) break
                delay(500L)
            }
        }
    }

    fun clearBanner() = _state.update { it.copy(bannerMessage = null) }
    fun showBanner(message: String) = _state.update { it.copy(bannerMessage = message) }
    fun clearAuthError() = _state.update { it.copy(authError = null) }

    fun createVault(passphrase: CharArray, onCreated: () -> Unit = {}) {
        if (passphrase.size < 8) {
            SecretZeroizer.wipe(passphrase)
            _state.update { it.copy(authError = "Use at least 8 characters for your master passphrase.") }
            return
        }
        val gen = sessionGeneration
        _state.update { it.copy(busy = true, authError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val plain = VaultRepository.encodePayloadBytes(emptyList(), stepUpPin = null)
                try {
                    val (env, dek) = EnvelopeCrypto.createEnvelope(QYLAK_SCHEMA, passphrase, plain)
                    repository.envelopeStore.save(env)
                    env to dek
                } finally {
                    SecretZeroizer.wipe(plain)
                    SecretZeroizer.wipe(passphrase)
                }
            }
            if (gen != sessionGeneration) {
                SecretZeroizer.wipe(result.second)
                return@launch
            }
            envelope = result.first
            SecretZeroizer.wipe(activeDek)
            activeDek = result.second
            stepUpPinRecord = null
            _state.update {
                it.copy(
                    status = VaultStatus.Unlocked,
                    items = emptyList(),
                    audit = SecurityAudit.analyze(emptyList()),
                    hasBiometricSlot = false,
                    hasStepUpPin = false,
                    busy = false,
                    bannerMessage = "Encrypted vault created",
                )
            }
            onCreated()
        }
    }

    fun unlockWithPassphrase(passphrase: CharArray) {
        val env = envelope ?: run {
            SecretZeroizer.wipe(passphrase)
            return
        }
        val remMs = LockoutPolicy.remainingLockoutMs(
            _state.value.prefs.vaultLockout,
            System.currentTimeMillis(),
            SystemClock.elapsedRealtime(),
            currentBootCount(),
        )
        if (remMs > 0L) {
            SecretZeroizer.wipe(passphrase)
            startLockoutTicker()
            _state.update { it.copy(authError = "Too many attempts. Wait ${(remMs + 999) / 1000}s.") }
            return
        }
        val gen = sessionGeneration
        _state.update { it.copy(busy = true, authError = null) }
        viewModelScope.launch {
            val unlocked = withContext(Dispatchers.IO) {
                try {
                    val res = EnvelopeCrypto.unlockWithPassphrase(env, passphrase, expectedSchema = QYLAK_SCHEMA)
                    val payload = try {
                        VaultRepository.decodePayloadBytes(res.plaintext)
                    } finally {
                        SecretZeroizer.wipe(res.plaintext)
                    }
                    Result.success(res.dek to payload)
                } catch (t: Throwable) {
                    Result.failure(t)
                } finally {
                    SecretZeroizer.wipe(passphrase)
                }
            }
            if (gen != sessionGeneration) {
                unlocked.getOrNull()?.first?.let { SecretZeroizer.wipe(it) }
                return@launch
            }
            unlocked.onSuccess { (dek, payload) ->
                SecretZeroizer.wipe(activeDek)
                activeDek = dek
                stepUpPinRecord = payload.stepUpPin
                updatePrefs { it.copy(vaultLockout = LockoutPolicy.reset()) }
                _state.update {
                    it.copy(
                        status = VaultStatus.Unlocked,
                        items = payload.items,
                        audit = SecurityAudit.analyze(payload.items),
                        hasStepUpPin = payload.stepUpPin != null,
                        hasBiometricSlot = env.biometricSlot != null,
                        keySecurityLevel = keyLevelFor(env),
                        busy = false,
                        authError = null,
                    )
                }
            }.onFailure {
                val updated = LockoutPolicy.recordFailure(
                    _state.value.prefs.vaultLockout,
                    System.currentTimeMillis(),
                    SystemClock.elapsedRealtime(),
                    currentBootCount(),
                )
                updatePrefs { it.copy(vaultLockout = updated) }
                startLockoutTicker()
                _state.update {
                    it.copy(busy = false, authError = "Incorrect passphrase. Attempt ${updated.failedAttempts}.")
                }
            }
        }
    }

    fun unlockWithBiometric(activity: FragmentActivity) {
        val env = envelope ?: return
        val slot = env.biometricSlot ?: return
        val gen = sessionGeneration
        BiometricKeystoreHelper.unlock(
            activity = activity,
            schema = QYLAK_SCHEMA,
            slot = slot,
            title = "Unlock Qylak",
            subtitle = "Verify to decrypt your vault",
            onResult = { res ->
                when (res) {
                    is BiometricResult.Unlocked -> {
                        viewModelScope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                try {
                                    val plain = EnvelopeCrypto.decryptPayload(env, res.dek)
                                    val payload = try {
                                        VaultRepository.decodePayloadBytes(plain)
                                    } finally {
                                        SecretZeroizer.wipe(plain)
                                    }
                                    Result.success(payload)
                                } catch (t: Throwable) {
                                    Result.failure(t)
                                }
                            }
                            if (gen != sessionGeneration) {
                                SecretZeroizer.wipe(res.dek)
                                return@launch
                            }
                            decoded.onSuccess { payload ->
                                SecretZeroizer.wipe(activeDek)
                                activeDek = res.dek
                                stepUpPinRecord = payload.stepUpPin
                                updatePrefs { it.copy(vaultLockout = LockoutPolicy.reset()) }
                                _state.update {
                                    it.copy(
                                        status = VaultStatus.Unlocked,
                                        items = payload.items,
                                        audit = SecurityAudit.analyze(payload.items),
                                        hasStepUpPin = payload.stepUpPin != null,
                                        keySecurityLevel = keyLevelFor(env),
                                        authError = null,
                                    )
                                }
                            }.onFailure { err ->
                                SecretZeroizer.wipe(res.dek)
                                _state.update { it.copy(authError = "Biometric unlock failed (${err.javaClass.simpleName}). Use your passphrase.") }
                            }
                        }
                    }
                    BiometricResult.KeyInvalidated -> {
                        clearBiometricSlot()
                        _state.update { it.copy(authError = "Biometrics changed. Unlock with passphrase and re-enable.") }
                    }
                    is BiometricResult.Error -> _state.update { it.copy(authError = res.message) }
                    BiometricResult.Cancelled,
                    BiometricResult.NegativeButton,
                    BiometricResult.StepUpVerified,
                    is BiometricResult.Enrolled -> Unit
                }
            },
        )
    }

    fun enableBiometric(activity: FragmentActivity) {
        val dekCopy = activeDek?.copyOf() ?: return
        if (envelope == null) {
            SecretZeroizer.wipe(dekCopy)
            return
        }
        BiometricKeystoreHelper.enroll(
            activity = activity,
            schema = QYLAK_SCHEMA,
            dekCopy = dekCopy,
            title = "Enable biometric unlock",
            subtitle = "Bind Qylak vault key to strong biometric",
            onResult = { res ->
                when (res) {
                    is BiometricResult.Enrolled -> {
                        viewModelScope.launch {
                            var oldAlias: String? = null
                            var updatedEnv: EncryptedEnvelope? = null
                            saveMutex.withLock {
                                val latest = envelope ?: return@withLock
                                oldAlias = latest.biometricSlot?.keyAlias
                                val updated = latest.copy(biometricSlot = res.slot, updatedAt = Instant.now().toString())
                                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
                                envelope = updated
                                updatedEnv = updated
                            }
                            val saved = updatedEnv ?: run {
                                BiometricKeystoreHelper.deleteKey(res.slot.keyAlias ?: return@launch)
                                return@launch
                            }
                            if (oldAlias != null && oldAlias != res.slot.keyAlias) {
                                BiometricKeystoreHelper.deleteKey(oldAlias!!)
                            }
                            _state.update {
                                it.copy(
                                    hasBiometricSlot = true,
                                    keySecurityLevel = keyLevelFor(saved),
                                    authError = null,
                                    bannerMessage = "Biometric unlock enabled",
                                )
                            }
                        }
                    }
                    is BiometricResult.Error -> _state.update { it.copy(bannerMessage = res.message) }
                    else -> Unit
                }
            },
        )
    }

    fun disableBiometric() {
        viewModelScope.launch {
            var oldAlias: String? = null
            saveMutex.withLock {
                val latest = envelope ?: return@withLock
                oldAlias = latest.biometricSlot?.keyAlias
                val updated = latest.copy(biometricSlot = null, updatedAt = Instant.now().toString())
                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
                envelope = updated
            }
            if (oldAlias != null) BiometricKeystoreHelper.deleteKey(oldAlias!!)
            _state.update {
                it.copy(
                    hasBiometricSlot = false,
                    keySecurityLevel = KeySecurityLevel.UNKNOWN,
                    bannerMessage = "Biometric unlock disabled",
                )
            }
        }
    }

    private fun clearBiometricSlot() {
        viewModelScope.launch {
            var oldAlias: String? = null
            saveMutex.withLock {
                val latest = envelope ?: return@withLock
                oldAlias = latest.biometricSlot?.keyAlias
                val updated = latest.copy(biometricSlot = null, updatedAt = Instant.now().toString())
                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
                envelope = updated
            }
            if (oldAlias != null) BiometricKeystoreHelper.deleteKey(oldAlias!!)
            _state.update { it.copy(hasBiometricSlot = false, keySecurityLevel = KeySecurityLevel.UNKNOWN) }
        }
    }

    fun changeMasterPassphrase(newPassphrase: CharArray, onDone: (String?) -> Unit) {
        if (newPassphrase.size < 8) {
            SecretZeroizer.wipe(newPassphrase)
            onDone("Use at least 8 characters.")
            return
        }
        val itemsSnapshot = _state.value.items
        val pinSnapshot = stepUpPinRecord
        val oldAlias = envelope?.biometricSlot?.keyAlias
        val gen = sessionGeneration
        viewModelScope.launch {
            val rotated = withContext(Dispatchers.IO) {
                val plain = VaultRepository.encodePayloadBytes(itemsSnapshot, pinSnapshot)
                try {
                    EnvelopeCrypto.rotatePassphraseAndDek(QYLAK_SCHEMA, newPassphrase, plain)
                } finally {
                    SecretZeroizer.wipe(plain)
                    SecretZeroizer.wipe(newPassphrase)
                }
            }
            saveMutex.withLock {
                if (gen != sessionGeneration) {
                    SecretZeroizer.wipe(rotated.second)
                    return@withLock
                }
                withContext(Dispatchers.IO) { repository.envelopeStore.save(rotated.first) }
                if (oldAlias != null) BiometricKeystoreHelper.deleteKey(oldAlias)
                envelope = rotated.first
                SecretZeroizer.wipe(activeDek)
                activeDek = rotated.second
                _state.update {
                    it.copy(
                        hasBiometricSlot = false,
                        keySecurityLevel = KeySecurityLevel.UNKNOWN,
                        bannerMessage = "Passphrase rotated (re-enable biometric if used)",
                    )
                }
                onDone(null)
            }
        }
    }

    fun lockVault() {
        sessionGeneration += 1L
        hideRevealedSecret()
        undoTimerJob?.cancel()
        lastDeletedItem = null
        SecretZeroizer.wipe(activeDek)
        activeDek = null
        stepUpPinRecord = null
        _state.update {
            it.copy(
                status = if (envelope != null) VaultStatus.Locked else VaultStatus.NeedsSetup,
                items = emptyList(),
                audit = VaultAuditReport(score = 100),
                hasStepUpPin = false,
                pendingStepUp = null,
                pendingImport = null,
                undoAvailableLabel = null,
                privacyVeilVisible = false,
                authError = null,
            )
        }
    }

    fun onAppPaused() {
        if (_state.value.status == VaultStatus.Unlocked && !BiometricKeystoreHelper.isPromptActive()) {
            pausedAtElapsedMs = SystemClock.elapsedRealtime()
            hideRevealedSecret()
            _state.update { it.copy(privacyVeilVisible = true) }
        }
    }

    fun onAppStopped() {
        hideRevealedSecret()
    }

    fun onAppResumed() {
        val paused = pausedAtElapsedMs
        pausedAtElapsedMs = null
        if (_state.value.status == VaultStatus.Unlocked) {
            val timeoutMs = _state.value.prefs.autoLock.timeoutMs
            if (paused != null && (SystemClock.elapsedRealtime() - paused) >= timeoutMs) {
                lockVault()
            } else {
                _state.update { it.copy(privacyVeilVisible = false) }
            }
        }
        _state.update { it.copy(biometricCapability = BiometricKeystoreHelper.capability(getApplication())) }
    }

    fun upsertItem(item: VaultItem) {
        val now = Instant.now().toString()
        val current = _state.value.items
        val idx = current.indexOfFirst { it.id == item.id }
        val existing = if (idx >= 0) current[idx] else null

        // Track last 5 previous passwords automatically when a LOGIN password changes.
        val updatedHistory = if (
            item.type == ItemType.LOGIN &&
            existing != null &&
            existing.password.isNotBlank() &&
            existing.password != item.password
        ) {
            (listOf(existing.password) + existing.passwordHistory.filter { it != existing.password }).take(5)
        } else {
            item.passwordHistory.take(5)
        }

        val updatedItem = item.copy(updatedAt = now, passwordHistory = updatedHistory)
        val nextList = if (idx >= 0) current.toMutableList().apply { set(idx, updatedItem) } else current + updatedItem
        persistPayload(nextList, stepUpPinRecord, message = if (idx >= 0) "Saved changes" else "Added ${item.type.singular}")
    }

    fun toggleFavorite(itemId: String) {
        val nextList = _state.value.items.map {
            if (it.id == itemId) it.copy(isFavorite = !it.isFavorite, updatedAt = Instant.now().toString()) else it
        }
        persistPayload(nextList, stepUpPinRecord)
    }

    fun deleteItemWithUndo(itemId: String) {
        val target = _state.value.items.firstOrNull { it.id == itemId } ?: return
        if (_state.value.revealed?.itemId == itemId) hideRevealedSecret()
        lastDeletedItem = target
        val nextList = _state.value.items.filterNot { it.id == itemId }
        persistPayload(nextList, stepUpPinRecord)
        undoTimerJob?.cancel()
        _state.update { it.copy(undoAvailableLabel = "Deleted ${target.displayTitle()}") }
        undoTimerJob = viewModelScope.launch {
            delay(5_000L)
            lastDeletedItem = null
            _state.update { it.copy(undoAvailableLabel = null) }
        }
    }

    fun undoDelete() {
        val item = lastDeletedItem ?: return
        lastDeletedItem = null
        undoTimerJob?.cancel()
        val nextList = _state.value.items + item
        persistPayload(nextList, stepUpPinRecord, message = "Restored ${item.displayTitle()}")
        _state.update { it.copy(undoAvailableLabel = null) }
    }

    fun dismissUndo() {
        lastDeletedItem = null
        undoTimerJob?.cancel()
        _state.update { it.copy(undoAvailableLabel = null) }
    }

    fun loadSampleItems() {
        val existingIds = _state.value.items.mapTo(HashSet()) { it.id }
        val additions = VaultRepository.sampleItems().filter { it.id !in existingIds }
        if (additions.isEmpty()) {
            _state.update { it.copy(bannerMessage = "Sample items already loaded") }
            return
        }
        persistPayload(_state.value.items + additions, stepUpPinRecord, message = "Added ${additions.size} sample items")
    }

    private fun persistPayload(
        items: List<VaultItem>,
        pinRecord: DomainHashRecord?,
        message: String? = null,
    ) {
        val gen = sessionGeneration
        if (envelope == null) return
        val dekCopy = activeDek?.copyOf() ?: return
        _state.update { it.copy(items = items, audit = SecurityAudit.analyze(items)) }
        viewModelScope.launch {
            try {
                saveMutex.withLock {
                    if (gen != sessionGeneration) return@withLock
                    val latestEnv = envelope ?: return@withLock
                    val savedEnv = withContext(Dispatchers.IO) {
                        val plain = VaultRepository.encodePayloadBytes(items, pinRecord)
                        try {
                            val updated = EnvelopeCrypto.updatePayload(latestEnv, dekCopy, plain)
                            repository.envelopeStore.save(updated)
                            updated
                        } finally {
                            SecretZeroizer.wipe(plain)
                        }
                    }
                    if (gen == sessionGeneration) {
                        envelope = savedEnv
                        stepUpPinRecord = pinRecord
                        _state.update {
                            it.copy(
                                hasStepUpPin = pinRecord != null,
                                bannerMessage = message ?: it.bannerMessage,
                            )
                        }
                    }
                }
            } finally {
                SecretZeroizer.wipe(dekCopy)
            }
        }
    }

    // --- Backup & Interoperability ---

    fun buildExportContent(
        format: ExportFormat,
        passphraseForEncrypted: CharArray? = null,
        onReady: (Result<String>) -> Unit,
    ) {
        val itemsSnapshot = _state.value.items
        val pinSnapshot = stepUpPinRecord
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    when (format) {
                        ExportFormat.QYLAK_ENCRYPTED -> {
                            val pw = requireNotNull(passphraseForEncrypted) { "Backup passphrase required." }
                            try {
                                VaultRepository.exportEncryptedBackup(itemsSnapshot, pw, pinSnapshot)
                            } finally {
                                SecretZeroizer.wipe(pw)
                            }
                        }
                        ExportFormat.BITWARDEN_JSON -> InteropCodecs.exportBitwardenJson(itemsSnapshot)
                        ExportFormat.CHROME_LOGIN_CSV -> InteropCodecs.exportChromeLoginCsv(itemsSnapshot)
                    }
                }
            }
            onReady(result)
        }
    }

    fun markBackupCompleted(formatLabel: String) {
        updatePrefs { it.copy(lastBackupEpochMs = System.currentTimeMillis()) }
        _state.update { it.copy(bannerMessage = "Exported $formatLabel") }
    }

    fun isEncryptedBackupText(rawText: String): Boolean =
        EnvelopeCrypto.isEncryptedEnvelope(rawText, expectedSchema = QYLAK_SCHEMA)

    fun previewPlainImport(fileName: String, rawText: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    VaultRepository.parseAnyImportPreview(fileName, rawText, _state.value.items, sourceEncrypted = false)
                }
            }
            result.onSuccess { preview ->
                _state.update { it.copy(pendingImport = preview) }
            }.onFailure { err ->
                onError(err.message ?: "Could not parse import file.")
            }
        }
    }

    fun decryptAndPreviewEncryptedImport(
        fileName: String,
        rawJson: String,
        passphrase: CharArray,
        onResult: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val plain = VaultRepository.decryptEncryptedBackup(rawJson, passphrase)
                    try {
                        VaultRepository.parseAnyImportPreview(
                            fileName = fileName,
                            rawText = String(plain, Charsets.UTF_8),
                            existingItems = _state.value.items,
                            sourceEncrypted = true,
                        )
                    } finally {
                        SecretZeroizer.wipe(plain)
                    }
                }.also {
                    SecretZeroizer.wipe(passphrase)
                }
            }
            res.onSuccess { preview ->
                _state.update { it.copy(pendingImport = preview) }
                onResult(null)
            }.onFailure { err ->
                val message = when (err) {
                    is javax.crypto.AEADBadTagException,
                    is javax.crypto.BadPaddingException,
                    -> "Wrong backup passphrase."
                    is io.github.pandyasmit.yorhal.core.crypto.PayloadDecryptionException ->
                        "Backup payload is corrupted or tampered with."
                    is IllegalArgumentException ->
                        err.message ?: "Backup file could not be read."
                    else -> "Wrong backup passphrase or damaged file."
                }
                onResult(message)
            }
        }
    }

    fun dismissImportPreview() = _state.update { it.copy(pendingImport = null) }

    fun commitImport(mode: ConflictMode) {
        val preview = _state.value.pendingImport ?: return
        val merged = VaultRepository.mergeById(_state.value.items, preview.incomingItems, mode)
        _state.update { it.copy(pendingImport = null) }
        persistPayload(merged, stepUpPinRecord, message = "Imported ${preview.incomingItems.size} item(s)")
    }

    // --- Clipboard & Countdown ---

    fun copyText(label: String, value: String, sensitive: Boolean) {
        val prefs = _state.value.prefs
        SensitiveClipboardManager.copy(
            context = getApplication(),
            label = label,
            value = value,
            sensitive = sensitive,
            autoClear = prefs.clipboardClear,
            timeoutSec = prefs.clipboardTimeoutSec,
        )
        if (sensitive && prefs.clipboardClear) {
            startClipboardCountdown(label, prefs.clipboardTimeoutSec)
        } else {
            _state.update { it.copy(bannerMessage = "$label copied") }
        }
    }

    fun clearClipboardNow() {
        SensitiveClipboardManager.clearNowIfOwned(getApplication())
        clipboardTimerJob?.cancel()
        _state.update { it.copy(clipboardCountdown = null, bannerMessage = "Clipboard cleared") }
    }

    private fun startClipboardCountdown(label: String, seconds: Int) {
        clipboardTimerJob?.cancel()
        clipboardTimerJob = viewModelScope.launch {
            for (rem in seconds downTo 1) {
                _state.update { it.copy(clipboardCountdown = ClipboardCountdown(label, rem)) }
                delay(1000L)
            }
            _state.update { it.copy(clipboardCountdown = null) }
        }
    }

    // --- Reveal Lock (Step-Up Verification) ---

    fun requestStepUp(
        title: String,
        subtitle: String,
        requirePassphraseOnly: Boolean = false,
        onVerified: () -> Unit,
    ) {
        _state.update {
            it.copy(pendingStepUp = PendingStepUp(title, subtitle, requirePassphraseOnly, onVerified))
        }
    }

    fun dismissStepUp() = _state.update { it.copy(pendingStepUp = null) }

    fun revealAfterStepUp(itemId: String, field: SensitiveField) {
        if (_state.value.prefs.skipStepUpWhenUnlocked) {
            startRevealCountdown(itemId, field)
            return
        }
        val fieldLabel = if (field == SensitiveField.CVV) "CVV" else "PIN"
        requestStepUp("Reveal $fieldLabel", "Confirm identity to show this $fieldLabel for ${PIN_REVEAL_SECONDS}s") {
            startRevealCountdown(itemId, field)
        }
    }

    fun copySensitiveAfterStepUp(
        itemId: String,
        field: SensitiveField,
        value: String,
        revealAfterCopy: Boolean = true,
    ) {
        val fieldLabel = if (field == SensitiveField.CVV) "CVV" else "PIN"
        if (_state.value.prefs.skipStepUpWhenUnlocked) {
            copyText(fieldLabel, value, sensitive = true)
            if (revealAfterCopy) startRevealCountdown(itemId, field)
            return
        }
        requestStepUp("Copy $fieldLabel", "Confirm identity to copy this $fieldLabel") {
            copyText(fieldLabel, value, sensitive = true)
            if (revealAfterCopy) startRevealCountdown(itemId, field)
        }
    }

    fun hideRevealedSecret() {
        revealTimerJob?.cancel()
        revealTimerJob = null
        _state.update { it.copy(revealed = null) }
    }

    private fun startRevealCountdown(itemId: String, field: SensitiveField) {
        revealTimerJob?.cancel()
        revealTimerJob = viewModelScope.launch {
            for (remaining in PIN_REVEAL_SECONDS downTo 1) {
                _state.update { it.copy(revealed = RevealedSecret(itemId, field, remaining)) }
                delay(1000L)
            }
            _state.update { it.copy(revealed = null) }
        }
    }

    fun verifyStepUpWithBiometric(activity: FragmentActivity, onError: (String) -> Unit) {
        val currentEnv = envelope ?: return
        val slot = currentEnv.biometricSlot ?: return
        val dekCopy = activeDek?.copyOf() ?: return
        BiometricKeystoreHelper.verifyStepUp(
            activity = activity,
            schema = QYLAK_SCHEMA,
            slot = slot,
            expectedDekCopy = dekCopy,
            title = _state.value.pendingStepUp?.title ?: "Verify identity",
            subtitle = _state.value.pendingStepUp?.subtitle ?: "Confirm to continue",
            onResult = { res ->
                when (res) {
                    BiometricResult.StepUpVerified -> completeStepUp()
                    BiometricResult.KeyInvalidated -> {
                        clearBiometricSlot()
                        onError("Biometrics changed. Use your PIN or master passphrase.")
                    }
                    is BiometricResult.Error -> onError(res.message)
                    else -> Unit
                }
            },
        )
    }

    fun verifyStepUpWithPin(pin: CharArray, onResult: (Boolean, String?) -> Unit) {
        val record = stepUpPinRecord ?: run {
            SecretZeroizer.wipe(pin)
            onResult(false, "No Security PIN configured.")
            return
        }
        val remMs = LockoutPolicy.remainingLockoutMs(
            _state.value.prefs.stepUpLockout,
            System.currentTimeMillis(),
            SystemClock.elapsedRealtime(),
            currentBootCount(),
        )
        if (remMs > 0L) {
            SecretZeroizer.wipe(pin)
            startLockoutTicker()
            onResult(false, "PIN locked. Wait ${(remMs + 999) / 1000}s.")
            return
        }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    EnvelopeCrypto.verifyDomainSecret(pin, record, QYLAK_STEP_UP_PIN_DOMAIN)
                } finally {
                    SecretZeroizer.wipe(pin)
                }
            }
            if (ok) {
                updatePrefs { it.copy(stepUpLockout = LockoutPolicy.reset()) }
                completeStepUp()
                onResult(true, null)
            } else {
                val nextLockout = LockoutPolicy.recordFailure(
                    _state.value.prefs.stepUpLockout,
                    System.currentTimeMillis(),
                    SystemClock.elapsedRealtime(),
                    currentBootCount(),
                ) { attempts ->
                    when {
                        attempts < 5 -> 0L
                        attempts == 5 -> 30_000L
                        attempts == 6 -> 60_000L
                        else -> 300_000L
                    }
                }
                updatePrefs { it.copy(stepUpLockout = nextLockout) }
                startLockoutTicker()
                onResult(false, "Wrong PIN. Attempt ${nextLockout.failedAttempts}.")
            }
        }
    }

    fun verifyStepUpWithPassphrase(passphrase: CharArray, onResult: (Boolean, String?) -> Unit) {
        val currentEnv = envelope ?: run {
            SecretZeroizer.wipe(passphrase)
            onResult(false, "Vault unavailable.")
            return
        }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    EnvelopeCrypto.verifyPassphrase(currentEnv, passphrase, expectedSchema = QYLAK_SCHEMA)
                } finally {
                    SecretZeroizer.wipe(passphrase)
                }
            }
            if (ok) {
                completeStepUp()
                onResult(true, null)
            } else {
                onResult(false, "Incorrect master passphrase.")
            }
        }
    }

    private fun completeStepUp() {
        val action = _state.value.pendingStepUp?.onVerified
        _state.update { it.copy(pendingStepUp = null) }
        action?.invoke()
    }

    fun setStepUpPin(pin: CharArray, onDone: (String?) -> Unit) {
        if (!CardHelpers.isSixDigitPin(pin)) {
            SecretZeroizer.wipe(pin)
            onDone("Security PIN must be exactly 6 digits.")
            return
        }
        if (!CardHelpers.isStrongSixDigitPin(pin)) {
            SecretZeroizer.wipe(pin)
            onDone("Avoid repeating, sequential, or common 6-digit PINs.")
            return
        }
        viewModelScope.launch {
            val record = withContext(Dispatchers.IO) {
                try {
                    EnvelopeCrypto.createDomainHash(QYLAK_STEP_UP_PIN_DOMAIN, pin)
                } finally {
                    SecretZeroizer.wipe(pin)
                }
            }
            persistPayload(_state.value.items, record, message = "Reveal Lock PIN updated")
            onDone(null)
        }
    }

    fun removeStepUpPin() {
        persistPayload(_state.value.items, null, message = "Reveal Lock PIN removed")
    }

    // --- Preferences ---

    fun setThemeMode(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }
    fun setPalette(palette: SeedPalette) = updatePrefs { it.copy(palette = palette) }
    fun setTacticalTheme(theme: TacticalTheme) = updatePrefs { it.copy(tacticalTheme = theme) }
    fun setCornerStyle(style: CornerStyle) = updatePrefs { it.copy(cornerStyle = style) }
    fun setSemanticSignals(enabled: Boolean) = updatePrefs { it.copy(semanticSignals = enabled) }
    fun setScanlines(enabled: Boolean) = updatePrefs { it.copy(scanlines = enabled) }
    fun setHomeSectionsLayout(layout: HomeSectionsLayout) = updatePrefs { it.copy(homeSectionsLayout = layout) }
    fun setBlockScreenshots(enabled: Boolean) = updatePrefs { it.copy(blockScreenshots = enabled) }
    fun setSkipStepUpWhenUnlocked(enabled: Boolean) = updatePrefs { it.copy(skipStepUpWhenUnlocked = enabled) }
    fun setClipboardClear(enabled: Boolean) = updatePrefs { it.copy(clipboardClear = enabled) }
    fun setClipboardTimeout(seconds: Int) = updatePrefs { it.copy(clipboardTimeoutSec = seconds.coerceIn(15, 120)) }
    fun setAutoLock(option: AutoLockOption) = updatePrefs { it.copy(autoLock = option) }
    fun setSortOrder(order: VaultSortOrder) = updatePrefs { it.copy(sortOrder = order) }
    fun markReleaseNotesSeen(version: String) = updatePrefs { it.copy(lastSeenVersion = version) }

    private fun updatePrefs(transform: (AppPrefs) -> AppPrefs) {
        val next = transform(_state.value.prefs)
        _state.update { it.copy(prefs = next) }
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePrefs(next)
        }
    }

    fun wipeVaultAndReset() {
        sessionGeneration += 1L
        hideRevealedSecret()
        undoTimerJob?.cancel()
        clipboardTimerJob?.cancel()
        SensitiveClipboardManager.clearNowIfOwned(getApplication())
        SecretZeroizer.wipe(activeDek)
        activeDek = null
        stepUpPinRecord = null
        envelope = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.wipeAllVaultData()
            val resetPrefs = _state.value.prefs.copy(
                vaultLockout = LockoutPolicy.reset(),
                stepUpLockout = LockoutPolicy.reset(),
                lastBackupEpochMs = 0L,
            )
            repository.savePrefs(resetPrefs)
            _state.update {
                VaultUiState(
                    status = VaultStatus.NeedsSetup,
                    prefs = resetPrefs,
                    biometricCapability = BiometricKeystoreHelper.capability(getApplication()),
                )
            }
        }
    }

    override fun onCleared() {
        hideRevealedSecret()
        undoTimerJob?.cancel()
        clipboardTimerJob?.cancel()
        SecretZeroizer.wipe(activeDek)
        activeDek = null
        super.onCleared()
    }
}
