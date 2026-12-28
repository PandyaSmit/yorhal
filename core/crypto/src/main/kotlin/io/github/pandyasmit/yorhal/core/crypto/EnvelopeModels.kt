package io.github.pandyasmit.yorhal.core.crypto

import java.time.Instant

data class KdfParams(
    val algorithm: String,
    val saltB64: String,
    val memoryKiB: Int = EnvelopeCrypto.DEFAULT_ARGON2_MEMORY_KIB,
    val iterations: Int = EnvelopeCrypto.DEFAULT_ARGON2_ITERATIONS,
    val parallelism: Int = EnvelopeCrypto.DEFAULT_ARGON2_PARALLELISM,
)

data class WrappedSlot(
    val ivB64: String,
    val wrappedDekB64: String,
    val keyAlias: String? = null,
)

data class EncryptedPayload(
    val ivB64: String,
    val ciphertextB64: String,
)

data class EncryptedEnvelope(
    val format: String = EnvelopeCrypto.ENVELOPE_FORMAT,
    val version: Int = EnvelopeCrypto.ENVELOPE_VERSION,
    val schema: String,
    val kdf: KdfParams,
    val passwordSlot: WrappedSlot,
    val biometricSlot: WrappedSlot? = null,
    val payload: EncryptedPayload,
    val updatedAt: String = Instant.now().toString(),
)

/**
 * Portable Argon2id digest descriptor for secondary secrets (such as an app's step-up PIN)
 * stored strictly inside an encrypted envelope payload.
 */
data class DomainHashRecord(
    val domain: String,
    val saltB64: String,
    val hashB64: String,
    val memoryKiB: Int = EnvelopeCrypto.DEFAULT_PIN_MEMORY_KIB,
    val iterations: Int = EnvelopeCrypto.DEFAULT_PIN_ITERATIONS,
    val parallelism: Int = EnvelopeCrypto.DEFAULT_PIN_PARALLELISM,
    val version: Int = 1,
)

data class UnlockedEnvelope(
    val dek: ByteArray,
    val plaintext: ByteArray,
)

class PayloadDecryptionException(cause: Throwable) :
    Exception("Envelope payload decryption failed", cause)
