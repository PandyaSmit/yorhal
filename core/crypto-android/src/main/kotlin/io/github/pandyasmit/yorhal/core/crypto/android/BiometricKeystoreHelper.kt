package io.github.pandyasmit.yorhal.core.crypto.android

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import io.github.pandyasmit.yorhal.core.crypto.SecretZeroizer
import io.github.pandyasmit.yorhal.core.crypto.WrappedSlot
import android.os.SystemClock
import java.security.KeyStore
import java.security.ProviderException
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

enum class BiometricCapability { READY, NOT_ENROLLED, UNAVAILABLE }

enum class KeySecurityLevel(val label: String) {
    STRONGBOX("StrongBox secure element"),
    TEE("Hardware TEE Keystore"),
    HARDWARE("Hardware-backed Keystore"),
    SOFTWARE("Software Keystore"),
    UNKNOWN("Active Keystore key"),
}

sealed interface BiometricResult {
    data class Enrolled(val slot: WrappedSlot) : BiometricResult
    data class Unlocked(val dek: ByteArray) : BiometricResult
    data object StepUpVerified : BiometricResult
    data object NegativeButton : BiometricResult
    data object KeyInvalidated : BiometricResult
    data object Cancelled : BiometricResult
    data class Error(val message: String) : BiometricResult
}

/**
 * General-purpose Class 3 biometric + Android Keystore wrapper for Yorhal apps.
 *
 * Uses a staging alias on enrollment so cancelling never destroys an existing slot,
 * binds the caller's envelope `schema` into the GCM AAD, and wipes key copies in `finally`.
 */
object BiometricKeystoreHelper {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PROMPT_LOCK_STALE_MS = 25_000L

    private data class PromptLock(val ownerId: Int, val acquiredAtElapsedMs: Long)
    private val activeLock = AtomicReference<PromptLock?>(null)

    fun isPromptActive(): Boolean {
        val lock = activeLock.get() ?: return false
        return (SystemClock.elapsedRealtime() - lock.acquiredAtElapsedMs) < PROMPT_LOCK_STALE_MS
    }

    private fun ownerToken(activity: FragmentActivity): Int =
        System.identityHashCode(activity).let { if (it == 0) 1 else it }

    private fun acquirePromptLock(activity: FragmentActivity): PromptLock? {
        val now = SystemClock.elapsedRealtime()
        val token = ownerToken(activity)
        val next = PromptLock(token, now)
        while (true) {
            val current = activeLock.get()
            val expired = current == null || (now - current.acquiredAtElapsedMs) >= PROMPT_LOCK_STALE_MS
            // Allow acquisition if idle, expired (dropped OEM callback), or handed off to a new Activity instance.
            if (expired || current!!.ownerId != token) {
                if (activeLock.compareAndSet(current, next)) return next
            } else {
                return null
            }
        }
    }

    private fun releasePromptLock(lock: PromptLock) {
        activeLock.compareAndSet(lock, null)
    }

    private fun canShowPrompt(activity: FragmentActivity): Boolean =
        !activity.isFinishing && !activity.isDestroyed && !activity.supportFragmentManager.isStateSaved

    fun capability(context: Context): BiometricCapability =
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NOT_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }

    fun keySecurityLevel(alias: String): KeySecurityLevel {
        if (!EnvelopeCrypto.isValidBioAlias(alias)) return KeySecurityLevel.UNKNOWN
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(alias, null) as? SecretKey ?: return KeySecurityLevel.UNKNOWN
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeySecurityLevel.STRONGBOX
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeySecurityLevel.TEE
                    KeyProperties.SECURITY_LEVEL_SOFTWARE -> KeySecurityLevel.SOFTWARE
                    else -> KeySecurityLevel.UNKNOWN
                }
            } else {
                @Suppress("DEPRECATION")
                if (info.isInsideSecureHardware) KeySecurityLevel.HARDWARE else KeySecurityLevel.SOFTWARE
            }
        } catch (_: Exception) {
            KeySecurityLevel.UNKNOWN
        }
    }

    fun deleteKey(alias: String) {
        if (!EnvelopeCrypto.isValidBioAlias(alias)) return
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    fun deleteAllYorhalBioKeys() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val aliases = ks.aliases()?.toList().orEmpty()
            for (alias in aliases) {
                if (alias.startsWith(EnvelopeCrypto.BIO_KEY_PREFIX)) {
                    runCatching { ks.deleteEntry(alias) }
                }
            }
        }
    }

    private fun generateKey(alias: String, useStrongBox: Boolean): SecretKey {
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        // Do NOT set setUnlockedDeviceRequired(true): per-use AUTH_BIOMETRIC_STRONG already
        // enforces fresh strong verification on every op, while unlockedDeviceRequired causes
        // intermittent Keystore denials right after waking from lockscreen on several OEM ROMs.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && useStrongBox) {
            builder.setIsStrongBoxBacked(true)
        }
        keyGen.init(builder.build())
        return keyGen.generateKey()
    }

    private fun createFreshKey(alias: String, preferStrongBox: Boolean): SecretKey {
        deleteKey(alias)
        return if (preferStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                generateKey(alias, useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                generateKey(alias, useStrongBox = false)
            } catch (_: ProviderException) {
                generateKey(alias, useStrongBox = false)
            }
        } else {
            // Prefer hardware TEE by default for reliable AES-GCM + AAD decrypt across all OEMs.
            generateKey(alias, useStrongBox = false)
        }
    }

    fun enroll(
        activity: FragmentActivity,
        schema: String,
        dekCopy: ByteArray,
        title: String,
        subtitle: String,
        negativeText: String = "Cancel",
        preferStrongBox: Boolean = false,
        onResult: (BiometricResult) -> Unit,
    ) {
        if (capability(activity) != BiometricCapability.READY) {
            SecretZeroizer.wipe(dekCopy)
            onResult(BiometricResult.Error("No strong biometric enrolled on this device."))
            return
        }
        if (!canShowPrompt(activity)) {
            SecretZeroizer.wipe(dekCopy)
            return
        }
        val lock = acquirePromptLock(activity) ?: run {
            SecretZeroizer.wipe(dekCopy)
            return
        }

        val stagingAlias = EnvelopeCrypto.generateBioKeyAlias()
        val cipher = try {
            val key = createFreshKey(stagingAlias, preferStrongBox)
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        } catch (e: Exception) {
            deleteKey(stagingAlias)
            releasePromptLock(lock)
            SecretZeroizer.wipe(dekCopy)
            onResult(BiometricResult.Error("Could not initialize hardware Keystore key (${e.javaClass.simpleName})."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    releasePromptLock(lock)
                    var enrolled = false
                    try {
                        val authedCipher = result.cryptoObject?.cipher ?: run {
                            onResult(BiometricResult.Error("Biometric cipher unavailable."))
                            return
                        }
                        val slot = EnvelopeCrypto.wrapDekWithCipher(
                            dek = dekCopy,
                            cipher = authedCipher,
                            schema = schema,
                            alias = stagingAlias,
                        )
                        enrolled = true
                        onResult(BiometricResult.Enrolled(slot))
                    } catch (e: Exception) {
                        onResult(BiometricResult.Error("Failed to bind biometric key (${e.javaClass.simpleName})."))
                    } finally {
                        if (!enrolled) deleteKey(stagingAlias)
                        SecretZeroizer.wipe(dekCopy)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    releasePromptLock(lock)
                    deleteKey(stagingAlias)
                    SecretZeroizer.wipe(dekCopy)
                    onResult(mapError(errorCode, errString))
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeText)
            .build()

        try {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Exception) {
            releasePromptLock(lock)
            deleteKey(stagingAlias)
            SecretZeroizer.wipe(dekCopy)
            onResult(BiometricResult.Error("Could not display biometric prompt."))
        }
    }

    fun unlock(
        activity: FragmentActivity,
        schema: String,
        slot: WrappedSlot,
        title: String,
        subtitle: String,
        negativeText: String = "Use passphrase",
        onResult: (BiometricResult) -> Unit,
    ) {
        authenticateDecrypt(
            activity = activity,
            slot = slot,
            title = title,
            subtitle = subtitle,
            negativeText = negativeText,
            distinguishNegative = false,
            onCipherReady = { authedCipher ->
                try {
                    val dek = EnvelopeCrypto.unwrapDekWithCipher(slot, authedCipher, schema)
                    onResult(BiometricResult.Unlocked(dek))
                } catch (e: Exception) {
                    onResult(
                        BiometricResult.Error(
                            "Could not decrypt key (${e.javaClass.simpleName}). Unlock with passphrase and re-enable biometric.",
                        ),
                    )
                }
            },
            onResult = onResult,
        )
    }

    fun verifyStepUp(
        activity: FragmentActivity,
        schema: String,
        slot: WrappedSlot,
        expectedDekCopy: ByteArray,
        title: String,
        subtitle: String,
        negativeText: String = "Use PIN / passphrase",
        onResult: (BiometricResult) -> Unit,
    ) {
        authenticateDecrypt(
            activity = activity,
            slot = slot,
            title = title,
            subtitle = subtitle,
            negativeText = negativeText,
            distinguishNegative = true,
            onCancelledCleanup = { SecretZeroizer.wipe(expectedDekCopy) },
            onCipherReady = { authedCipher ->
                var unwrapped: ByteArray? = null
                try {
                    unwrapped = EnvelopeCrypto.unwrapDekWithCipher(slot, authedCipher, schema)
                    if (SecretZeroizer.constantTimeEquals(unwrapped, expectedDekCopy)) {
                        onResult(BiometricResult.StepUpVerified)
                    } else {
                        onResult(BiometricResult.Error("Biometric key does not match this session."))
                    }
                } catch (_: Exception) {
                    onResult(BiometricResult.Error("Verification failed. Use PIN or passphrase."))
                } finally {
                    SecretZeroizer.wipe(unwrapped)
                    SecretZeroizer.wipe(expectedDekCopy)
                }
            },
            onResult = onResult,
        )
    }

    private fun authenticateDecrypt(
        activity: FragmentActivity,
        slot: WrappedSlot,
        title: String,
        subtitle: String,
        negativeText: String,
        distinguishNegative: Boolean,
        onCancelledCleanup: () -> Unit = {},
        onCipherReady: (Cipher) -> Unit,
        onResult: (BiometricResult) -> Unit,
    ) {
        if (capability(activity) != BiometricCapability.READY) {
            onCancelledCleanup()
            onResult(BiometricResult.Error("Biometric unavailable. Use your passphrase."))
            return
        }
        val alias = slot.keyAlias
        if (alias == null || !EnvelopeCrypto.isValidBioAlias(alias)) {
            onCancelledCleanup()
            onResult(BiometricResult.Error("Invalid biometric key reference."))
            return
        }
        if (!canShowPrompt(activity)) {
            onCancelledCleanup()
            return
        }
        val lock = acquirePromptLock(activity) ?: run {
            onCancelledCleanup()
            return
        }

        val cipher = try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = ks.getKey(alias, null) as? SecretKey
            if (key == null) {
                releasePromptLock(lock)
                onCancelledCleanup()
                onResult(BiometricResult.KeyInvalidated)
                return
            }
            val iv = EnvelopeCrypto.decodeB64(slot.ivB64)
            require(iv.size == EnvelopeCrypto.GCM_IV_BYTES) { "Invalid IV length." }
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(EnvelopeCrypto.GCM_TAG_BITS, iv))
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            releasePromptLock(lock)
            deleteKey(alias)
            onCancelledCleanup()
            onResult(BiometricResult.KeyInvalidated)
            return
        } catch (_: Exception) {
            releasePromptLock(lock)
            onCancelledCleanup()
            onResult(BiometricResult.Error("Keystore error. Use your passphrase."))
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    releasePromptLock(lock)
                    val authedCipher = result.cryptoObject?.cipher
                    if (authedCipher == null) {
                        onCancelledCleanup()
                        onResult(BiometricResult.Error("Missing authenticated cipher."))
                        return
                    }
                    onCipherReady(authedCipher)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    releasePromptLock(lock)
                    onCancelledCleanup()
                    onResult(mapError(errorCode, errString, distinguishNegative))
                }
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeText)
            .build()

        try {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        } catch (_: Exception) {
            releasePromptLock(lock)
            onCancelledCleanup()
            onResult(BiometricResult.Error("Could not display biometric prompt."))
        }
    }

    private fun mapError(
        errorCode: Int,
        errString: CharSequence,
        distinguishNegative: Boolean = false,
    ): BiometricResult = when (errorCode) {
        BiometricPrompt.ERROR_NEGATIVE_BUTTON ->
            if (distinguishNegative) BiometricResult.NegativeButton else BiometricResult.Cancelled
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_CANCELED -> BiometricResult.Cancelled
        BiometricPrompt.ERROR_LOCKOUT ->
            BiometricResult.Error("Too many biometric attempts. Try again shortly or use passphrase.")
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
            BiometricResult.Error("Biometrics locked. Use your passphrase.")
        BiometricPrompt.ERROR_NO_BIOMETRICS ->
            BiometricResult.Error("No strong biometric enrolled on this device.")
        else -> BiometricResult.Error(errString.toString())
    }
}
