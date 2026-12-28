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
import io.github.pandyasmit.yorhal.core.design.theme.SeedPalette
import io.github.pandyasmit.yorhal.core.design.theme.ThemeMode
import io.github.pandyasmit.yorhal.core.storage.EnvelopeLoadResult
import io.github.pandyasmit.yorhal.core.storage.LockoutPolicy
import io.github.pandyasmit.yorhal.qylak.clipboard.SensitiveClipboardManager
import io.github.pandyasmit.yorhal.qylak.data.VaultRepository
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.AutoLockOption
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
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
    val onVerified: () -> Unit,
)

data class VaultUiState(
    val status: VaultStatus = VaultStatus.Loading,
    val prefs: AppPrefs = AppPrefs(),
    val items: List<VaultItem> = emptyList(),
    val hasBiometricSlot: Boolean = false,
    val biometricCapability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val hasStepUpPin: Boolean = false,
    val busy: Boolean = false,
    val authError: String? = null,
    val bannerMessage: String? = null,
    val privacyVeilVisible: Boolean = false,
    val vaultLockoutSec: Int = 0,
    val stepUpLockoutSec: Int = 0,
    val revealed: RevealedSecret? = null,
    val pendingStepUp: PendingStepUp? = null,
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
    private var revealTimerJob: Job? = null
    private var lockoutTimerJob: Job? = null

    init {
        refreshFromDisk()
    }

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(getApplication<Application>().contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun refreshFromDisk() {
        viewModelScope.launch {
            val prefs = withContext(Dispatchers.IO) { repository.loadPrefs() }
            val result = withContext(Dispatchers.IO) { repository.loadEnvelope() }
            val bioCap = BiometricKeystoreHelper.capability(getApplication())

            when (result) {
                EnvelopeLoadResult.Missing -> {
                    envelope = null
                    _state.update {
                        it.copy(
                            status = VaultStatus.NeedsSetup,
                            prefs = prefs,
                            biometricCapability = bioCap,
                            hasBiometricSlot = false,
                            authError = null,
                        )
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
                            authError = null,
                        )
                    }
                    startLockoutTicker()
                }
                is EnvelopeLoadResult.Corrupt -> {
                    envelope = null
                    _state.update {
                        it.copy(
                            status = VaultStatus.Corrupt(result.reason),
                            prefs = prefs,
                            biometricCapability = bioCap,
                            hasBiometricSlot = false,
                        )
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
    fun clearAuthError() = _state.update { it.copy(authError = null) }

    fun createVault(passphrase: CharArray, includeSamples: Boolean) {
        if (passphrase.size < 8) {
            SecretZeroizer.wipe(passphrase)
            _state.update { it.copy(authError = "Use at least 8 characters for your master passphrase.") }
            return
        }
        val gen = sessionGeneration
        _state.update { it.copy(busy = true, authError = null) }
        viewModelScope.launch {
            val seedItems = if (includeSamples) VaultRepository.sampleItems() else emptyList()
            val result = withContext(Dispatchers.IO) {
                val plain = VaultRepository.encodePayloadBytes(seedItems, stepUpPin = null)
                try {
                    val (env, dek) = EnvelopeCrypto.createEnvelope(QYLAK_SCHEMA, passphrase, plain)
                    repository.envelopeStore.save(env)
                    Triple(env, dek, seedItems)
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
                    items = result.third,
                    hasBiometricSlot = false,
                    hasStepUpPin = false,
                    busy = false,
                    authError = null,
                    bannerMessage = if (includeSamples) "Vault created with sample items" else "Vault created",
                )
            }
        }
    }

    fun unlockWithPassphrase(passphrase: CharArray) {
        val env = envelope ?: run {
            SecretZeroizer.wipe(passphrase)
            return
        }
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val boot = currentBootCount()
        val remMs = LockoutPolicy.remainingLockoutMs(_state.value.prefs.vaultLockout, nowEpoch, nowElapsed, boot)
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
                        hasStepUpPin = payload.stepUpPin != null,
                        hasBiometricSlot = env.biometricSlot != null,
                        busy = false,
                        authError = null,
                    )
                }
            }.onFailure {
                val updatedLockout = LockoutPolicy.recordFailure(
                    _state.value.prefs.vaultLockout,
                    System.currentTimeMillis(),
                    SystemClock.elapsedRealtime(),
                    currentBootCount(),
                )
                updatePrefs { it.copy(vaultLockout = updatedLockout) }
                startLockoutTicker()
                _state.update {
                    it.copy(
                        busy = false,
                        authError = "Incorrect passphrase. Attempt ${updatedLockout.failedAttempts}.",
                    )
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
                                        hasStepUpPin = payload.stepUpPin != null,
                                        authError = null,
                                    )
                                }
                            }.onFailure {
                                SecretZeroizer.wipe(res.dek)
                                _state.update { it.copy(authError = "Biometric unlock failed. Use your passphrase.") }
                            }
                        }
                    }
                    BiometricResult.KeyInvalidated -> {
                        clearBiometricSlot()
                        _state.update { it.copy(authError = "Device biometrics changed. Use your passphrase and re-enable.") }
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
        val currentEnv = envelope ?: run {
            SecretZeroizer.wipe(dekCopy)
            return
        }
        val oldAlias = currentEnv.biometricSlot?.keyAlias
        BiometricKeystoreHelper.enroll(
            activity = activity,
            schema = QYLAK_SCHEMA,
            dekCopy = dekCopy,
            title = "Enable biometric unlock",
            subtitle = "Bind Qylak vault key to strong biometric",
            onResult = { res ->
                when (res) {
                    is BiometricResult.Enrolled -> {
                        val updated = currentEnv.copy(
                            biometricSlot = res.slot,
                            updatedAt = Instant.now().toString(),
                        )
                        viewModelScope.launch {
                            saveMutex.withLock {
                                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
                            }
                            if (oldAlias != null && oldAlias != res.slot.keyAlias) {
                                BiometricKeystoreHelper.deleteKey(oldAlias)
                            }
                            envelope = updated
                            _state.update {
                                it.copy(
                                    hasBiometricSlot = true,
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
        val currentEnv = envelope ?: return
        val oldAlias = currentEnv.biometricSlot?.keyAlias
        val updated = currentEnv.copy(biometricSlot = null, updatedAt = Instant.now().toString())
        viewModelScope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
            }
            if (oldAlias != null) BiometricKeystoreHelper.deleteKey(oldAlias)
            envelope = updated
            _state.update { it.copy(hasBiometricSlot = false, bannerMessage = "Biometric unlock disabled") }
        }
    }

    private fun clearBiometricSlot() {
        val currentEnv = envelope ?: return
        val updated = currentEnv.copy(biometricSlot = null, updatedAt = Instant.now().toString())
        viewModelScope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) { repository.envelopeStore.save(updated) }
            }
            envelope = updated
            _state.update { it.copy(hasBiometricSlot = false) }
        }
    }

    fun lockVault() {
        sessionGeneration += 1L
        hideRevealedSecret()
        SecretZeroizer.wipe(activeDek)
        activeDek = null
        stepUpPinRecord = null
        _state.update {
            it.copy(
                status = if (envelope != null) VaultStatus.Locked else VaultStatus.NeedsSetup,
                items = emptyList(),
                hasStepUpPin = false,
                pendingStepUp = null,
                privacyVeilVisible = false,
                authError = null,
            )
        }
    }

    fun onAppPaused() {
        if (_state.value.status == VaultStatus.Unlocked) {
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
        val updatedItem = item.copy(updatedAt = now)
        val current = _state.value.items
        val idx = current.indexOfFirst { it.id == updatedItem.id }
        val nextList = if (idx >= 0) {
            current.toMutableList().apply { set(idx, updatedItem) }
        } else {
            current + updatedItem
        }
        persistPayload(nextList, stepUpPinRecord, message = if (idx >= 0) "Saved changes" else "Added ${item.type.singular}")
    }

    fun toggleFavorite(itemId: String) {
        val nextList = _state.value.items.map {
            if (it.id == itemId) it.copy(isFavorite = !it.isFavorite, updatedAt = Instant.now().toString()) else it
        }
        persistPayload(nextList, stepUpPinRecord)
    }

    fun deleteItem(itemId: String) {
        if (_state.value.revealed?.itemId == itemId) hideRevealedSecret()
        val nextList = _state.value.items.filterNot { it.id == itemId }
        persistPayload(nextList, stepUpPinRecord, message = "Item deleted")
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
        val currentEnv = envelope ?: return
        val dekCopy = activeDek?.copyOf() ?: return
        _state.update { it.copy(items = items) }
        viewModelScope.launch {
            try {
                saveMutex.withLock {
                    if (gen != sessionGeneration) return@withLock
                    val savedEnv = withContext(Dispatchers.IO) {
                        val plain = VaultRepository.encodePayloadBytes(items, pinRecord)
                        try {
                            val updated = EnvelopeCrypto.updatePayload(currentEnv, dekCopy, plain)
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

    // --- Reveal Lock (Step-Up Verification) ---

    fun requestStepUp(title: String, subtitle: String, onVerified: () -> Unit) {
        _state.update {
            it.copy(pendingStepUp = PendingStepUp(title = title, subtitle = subtitle, onVerified = onVerified))
        }
    }

    fun dismissStepUp() {
        _state.update { it.copy(pendingStepUp = null) }
    }

    fun revealAfterStepUp(itemId: String, field: SensitiveField) {
        val fieldLabel = if (field == SensitiveField.CVV) "CVV" else "PIN"
        requestStepUp(
            title = "Reveal $fieldLabel",
            subtitle = "Confirm identity to show this $fieldLabel for 20s",
        ) {
            startRevealCountdown(itemId, field)
        }
    }

    fun copySensitiveAfterStepUp(itemId: String, field: SensitiveField, value: String) {
        val fieldLabel = if (field == SensitiveField.CVV) "CVV" else "PIN"
        requestStepUp(
            title = "Copy $fieldLabel",
            subtitle = "Confirm identity to copy this $fieldLabel",
        ) {
            val prefs = _state.value.prefs
            SensitiveClipboardManager.copy(
                context = getApplication(),
                label = fieldLabel,
                value = value,
                sensitive = true,
                autoClear = prefs.clipboardClear,
                timeoutSec = prefs.clipboardTimeoutSec,
            )
            _state.update { it.copy(bannerMessage = "$fieldLabel copied (auto-clears)") }
            startRevealCountdown(itemId, field)
        }
    }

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
        _state.update {
            it.copy(bannerMessage = if (sensitive) "$label copied (auto-clears)" else "$label copied")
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
            for (remaining in 20 downTo 1) {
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
    fun setBlockScreenshots(enabled: Boolean) = updatePrefs { it.copy(blockScreenshots = enabled) }
    fun setClipboardClear(enabled: Boolean) = updatePrefs { it.copy(clipboardClear = enabled) }
    fun setClipboardTimeout(seconds: Int) = updatePrefs { it.copy(clipboardTimeoutSec = seconds.coerceIn(15, 120)) }
    fun setAutoLock(option: AutoLockOption) = updatePrefs { it.copy(autoLock = option) }
    fun setSortOrder(order: VaultSortOrder) = updatePrefs { it.copy(sortOrder = order) }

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
        SecretZeroizer.wipe(activeDek)
        activeDek = null
        super.onCleared()
    }
}
