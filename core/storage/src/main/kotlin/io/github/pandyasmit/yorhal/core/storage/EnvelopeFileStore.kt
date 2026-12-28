package io.github.pandyasmit.yorhal.core.storage

import io.github.pandyasmit.yorhal.core.crypto.EncryptedEnvelope
import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import org.json.JSONException
import java.io.File

sealed interface EnvelopeLoadResult {
    data object Missing : EnvelopeLoadResult
    data class Loaded(val envelope: EncryptedEnvelope) : EnvelopeLoadResult
    data class Corrupt(val reason: String) : EnvelopeLoadResult
}

/**
 * Schema-scoped atomic storage for `yorhal-envelope-v1` files.
 */
class EnvelopeFileStore(
    private val envelopeFile: File,
    private val schema: String,
    private val maxBytes: Long = DEFAULT_MAX_ENVELOPE_BYTES,
) {
    init {
        require(EnvelopeCrypto.isValidSchema(schema)) { "Invalid envelope schema: $schema" }
    }

    companion object {
        const val DEFAULT_MAX_ENVELOPE_BYTES = 32L * 1024L * 1024L
    }

    fun exists(): Boolean = envelopeFile.exists()

    fun load(): EnvelopeLoadResult {
        AtomicFileStore.cleanupTempFiles(envelopeFile)
        if (!envelopeFile.exists()) return EnvelopeLoadResult.Missing
        if (envelopeFile.length() > maxBytes) {
            return EnvelopeLoadResult.Corrupt("Encrypted file exceeds safe size limit.")
        }
        return try {
            val raw = AtomicFileStore.readUtf8Bounded(envelopeFile, maxBytes)
            EnvelopeLoadResult.Loaded(EnvelopeCrypto.decodeEnvelope(raw, expectedSchema = schema))
        } catch (_: JSONException) {
            EnvelopeLoadResult.Corrupt("Encrypted file JSON format is corrupted.")
        } catch (e: IllegalArgumentException) {
            EnvelopeLoadResult.Corrupt(e.message ?: "Invalid encrypted file.")
        } catch (_: Exception) {
            EnvelopeLoadResult.Corrupt("Unreadable or damaged encrypted file.")
        }
    }

    fun save(envelope: EncryptedEnvelope) {
        require(envelope.schema == schema) {
            "Envelope schema mismatch: expected $schema, got ${envelope.schema}"
        }
        AtomicFileStore.writeUtf8(envelopeFile, EnvelopeCrypto.encodeEnvelope(envelope).toString(2))
    }

    fun wipe() {
        AtomicFileStore.overwriteAndDelete(envelopeFile, maxBytes)
        AtomicFileStore.cleanupTempFiles(envelopeFile)
    }
}
