package io.github.pandyasmit.yorhal.core.crypto

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-JVM AES-256-GCM envelope encryption + BouncyCastle Argon2id KDF for Yorhal apps.
 *
 * Every envelope binds a `schema` identifier (e.g. `qylak-vault-v1`) into every GCM tag's AAD
 * so ciphertexts from one Yorhal app cannot be replayed into another.
 */
object EnvelopeCrypto {
    const val ENVELOPE_FORMAT = "yorhal-envelope-v1"
    const val ENVELOPE_VERSION = 1

    const val BIO_KEY_PREFIX = "yorhal_bio_kek_"
    private val SAFE_SCHEMA_REGEX = Regex("^[a-z0-9][a-z0-9-]{2,63}$")
    private val SAFE_BIO_ALIAS_REGEX = Regex("^yorhal_bio_kek_[a-zA-Z0-9_]{1,40}$")
    private val SAFE_DOMAIN_REGEX = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")

    // OWASP-aligned Argon2id defaults for mobile vault passphrases (~46 MiB, t=2, p=1)
    const val DEFAULT_ARGON2_MEMORY_KIB = 47_104
    const val DEFAULT_ARGON2_ITERATIONS = 2
    const val DEFAULT_ARGON2_PARALLELISM = 1

    // Lighter Argon2id defaults for step-up PIN verification (~16 MiB, t=2, p=1)
    const val DEFAULT_PIN_MEMORY_KIB = 16_384
    const val DEFAULT_PIN_ITERATIONS = 2
    const val DEFAULT_PIN_PARALLELISM = 1

    const val MIN_ARGON2_MEMORY_KIB = 8_192
    const val MAX_ARGON2_MEMORY_KIB = 98_304
    const val MIN_ARGON2_ITERATIONS = 1
    const val MAX_ARGON2_ITERATIONS = 10
    const val MIN_ARGON2_PARALLELISM = 1
    const val MAX_ARGON2_PARALLELISM = 4
    const val MAX_ARGON2_COST = 524_288L

    const val DEK_BYTES = 32
    const val SALT_BYTES = 32
    const val GCM_IV_BYTES = 12
    const val GCM_TAG_BYTES = 16
    const val GCM_TAG_BITS = 128

    private val rng = SecureRandom()

    fun randomBytes(length: Int): ByteArray = ByteArray(length).also(rng::nextBytes)
    fun encodeB64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun decodeB64(b64: String): ByteArray = Base64.getDecoder().decode(b64)

    fun isValidSchema(schema: String): Boolean = SAFE_SCHEMA_REGEX.matches(schema)
    fun isValidDomain(domain: String): Boolean = SAFE_DOMAIN_REGEX.matches(domain)
    fun isValidBioAlias(alias: String): Boolean = SAFE_BIO_ALIAS_REGEX.matches(alias)

    fun generateBioKeyAlias(): String {
        val bytes = randomBytes(8)
        return try {
            val hex = bytes.joinToString("") { "%02x".format(it) }
            "$BIO_KEY_PREFIX$hex"
        } finally {
            SecretZeroizer.wipe(bytes)
        }
    }

    fun passwordAad(version: Int, schema: String, kdf: KdfParams): ByteArray =
        "$ENVELOPE_FORMAT|v$version|$schema|pw|${kdf.algorithm}|${kdf.saltB64}|${kdf.memoryKiB}|${kdf.iterations}|${kdf.parallelism}"
            .toByteArray(StandardCharsets.UTF_8)

    fun biometricAad(version: Int, schema: String, keyAlias: String): ByteArray =
        "$ENVELOPE_FORMAT|v$version|$schema|bio|$keyAlias"
            .toByteArray(StandardCharsets.UTF_8)

    fun payloadAad(version: Int, schema: String, saltB64: String): ByteArray =
        "$ENVELOPE_FORMAT|v$version|$schema|payload|$saltB64"
            .toByteArray(StandardCharsets.UTF_8)

    fun defaultArgon2Kdf(): KdfParams = KdfParams(
        algorithm = "argon2id",
        saltB64 = encodeB64(randomBytes(SALT_BYTES)),
        memoryKiB = DEFAULT_ARGON2_MEMORY_KIB,
        iterations = DEFAULT_ARGON2_ITERATIONS,
        parallelism = DEFAULT_ARGON2_PARALLELISM,
    )

    fun validateKdfParams(kdf: KdfParams) {
        val salt = decodeB64(kdf.saltB64)
        try {
            require(salt.size in 16..64) { "Invalid salt length: ${salt.size}" }
            when (kdf.algorithm) {
                "argon2id" -> validateArgon2Cost(kdf.memoryKiB, kdf.iterations, kdf.parallelism)
                "pbkdf2-sha256" -> {
                    require(kdf.iterations in 100_000..1_200_000) {
                        "Unsafe PBKDF2 iterations: ${kdf.iterations}"
                    }
                }
                else -> throw IllegalArgumentException("Unsupported KDF algorithm: ${kdf.algorithm}")
            }
        } finally {
            SecretZeroizer.wipe(salt)
        }
    }

    private fun validateArgon2Cost(memoryKiB: Int, iterations: Int, parallelism: Int) {
        require(memoryKiB in MIN_ARGON2_MEMORY_KIB..MAX_ARGON2_MEMORY_KIB) {
            "Unsafe Argon2id memoryKiB: $memoryKiB"
        }
        require(iterations in MIN_ARGON2_ITERATIONS..MAX_ARGON2_ITERATIONS) {
            "Unsafe Argon2id iterations: $iterations"
        }
        require(parallelism in MIN_ARGON2_PARALLELISM..MAX_ARGON2_PARALLELISM) {
            "Unsafe Argon2id parallelism: $parallelism"
        }
        require(memoryKiB.toLong() * iterations.toLong() <= MAX_ARGON2_COST) {
            "Argon2id cost exceeds safe mobile limit."
        }
    }

    fun deriveKek(passphrase: CharArray, kdf: KdfParams): ByteArray {
        validateKdfParams(kdf)
        val salt = decodeB64(kdf.saltB64)
        return when (kdf.algorithm) {
            "argon2id" -> {
                val utf8 = SecretZeroizer.charsToUtf8(passphrase)
                try {
                    runArgon2id(
                        secret = utf8,
                        salt = salt,
                        memoryKiB = kdf.memoryKiB,
                        iterations = kdf.iterations,
                        parallelism = kdf.parallelism,
                    )
                } finally {
                    SecretZeroizer.wipe(utf8)
                    SecretZeroizer.wipe(salt)
                }
            }
            "pbkdf2-sha256" -> {
                val spec = PBEKeySpec(passphrase, salt, kdf.iterations, DEK_BYTES * 8)
                var encoded: ByteArray? = null
                try {
                    encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).encoded
                    encoded.copyOf()
                } finally {
                    SecretZeroizer.wipe(encoded)
                    spec.clearPassword()
                    SecretZeroizer.wipe(salt)
                }
            }
            else -> {
                SecretZeroizer.wipe(salt)
                throw IllegalArgumentException("Unsupported KDF algorithm: ${kdf.algorithm}")
            }
        }
    }

    private fun runArgon2id(
        secret: ByteArray,
        salt: ByteArray,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
        additional: ByteArray? = null,
    ): ByteArray {
        val builder = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withMemoryAsKB(memoryKiB)
            .withIterations(iterations)
            .withParallelism(parallelism)
            .withSalt(salt)
        if (additional != null && additional.isNotEmpty()) {
            builder.withAdditional(additional)
        }
        val generator = Argon2BytesGenerator()
        generator.init(builder.build())
        return ByteArray(DEK_BYTES).also { out -> generator.generateBytes(secret, out) }
    }

    fun aesGcmEncrypt(key: ByteArray, plaintext: ByteArray, aad: ByteArray): Pair<ByteArray, ByteArray> {
        require(key.size == DEK_BYTES) { "AES-256 key must be $DEK_BYTES bytes." }
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return iv to cipher.doFinal(plaintext)
    }

    fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
        require(key.size == DEK_BYTES) { "AES-256 key must be $DEK_BYTES bytes." }
        require(iv.size == GCM_IV_BYTES) { "Invalid GCM IV length: ${iv.size}" }
        require(ciphertext.size >= GCM_TAG_BYTES) { "Ciphertext shorter than GCM tag." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    fun createEnvelope(
        schema: String,
        passphrase: CharArray,
        plaintextPayload: ByteArray,
        kdf: KdfParams = defaultArgon2Kdf(),
    ): Pair<EncryptedEnvelope, ByteArray> {
        require(isValidSchema(schema)) { "Invalid envelope schema: $schema" }
        require(kdf.algorithm == "argon2id") { "New envelopes must use argon2id." }
        val dek = randomBytes(DEK_BYTES)
        val kek = deriveKek(passphrase, kdf)
        try {
            val (pwIv, wrappedDek) = aesGcmEncrypt(
                key = kek,
                plaintext = dek,
                aad = passwordAad(ENVELOPE_VERSION, schema, kdf),
            )
            val (payloadIv, ciphertext) = aesGcmEncrypt(
                key = dek,
                plaintext = plaintextPayload,
                aad = payloadAad(ENVELOPE_VERSION, schema, kdf.saltB64),
            )
            val envelope = EncryptedEnvelope(
                format = ENVELOPE_FORMAT,
                version = ENVELOPE_VERSION,
                schema = schema,
                kdf = kdf,
                passwordSlot = WrappedSlot(encodeB64(pwIv), encodeB64(wrappedDek)),
                biometricSlot = null,
                payload = EncryptedPayload(encodeB64(payloadIv), encodeB64(ciphertext)),
                updatedAt = Instant.now().toString(),
            )
            return envelope to dek
        } catch (t: Throwable) {
            SecretZeroizer.wipe(dek)
            throw t
        } finally {
            SecretZeroizer.wipe(kek)
        }
    }

    fun unlockWithPassphrase(
        envelope: EncryptedEnvelope,
        passphrase: CharArray,
        expectedSchema: String? = null,
    ): UnlockedEnvelope {
        if (expectedSchema != null) {
            require(envelope.schema == expectedSchema) {
                "Envelope schema mismatch: expected $expectedSchema, got ${envelope.schema}"
            }
        }
        val kek = deriveKek(passphrase, envelope.kdf)
        try {
            val dek = aesGcmDecrypt(
                key = kek,
                iv = decodeB64(envelope.passwordSlot.ivB64),
                ciphertext = decodeB64(envelope.passwordSlot.wrappedDekB64),
                aad = passwordAad(envelope.version, envelope.schema, envelope.kdf),
            )
            try {
                return UnlockedEnvelope(dek = dek, plaintext = decryptPayload(envelope, dek))
            } catch (t: Throwable) {
                SecretZeroizer.wipe(dek)
                throw PayloadDecryptionException(t)
            }
        } finally {
            SecretZeroizer.wipe(kek)
        }
    }

    fun verifyPassphrase(
        envelope: EncryptedEnvelope,
        passphrase: CharArray,
        expectedSchema: String? = null,
    ): Boolean {
        if (expectedSchema != null && envelope.schema != expectedSchema) return false
        val kek = deriveKek(passphrase, envelope.kdf)
        var dek: ByteArray? = null
        return try {
            dek = aesGcmDecrypt(
                key = kek,
                iv = decodeB64(envelope.passwordSlot.ivB64),
                ciphertext = decodeB64(envelope.passwordSlot.wrappedDekB64),
                aad = passwordAad(envelope.version, envelope.schema, envelope.kdf),
            )
            true
        } catch (_: Exception) {
            false
        } finally {
            SecretZeroizer.wipe(dek)
            SecretZeroizer.wipe(kek)
        }
    }

    fun decryptPayload(envelope: EncryptedEnvelope, dek: ByteArray): ByteArray = aesGcmDecrypt(
        key = dek,
        iv = decodeB64(envelope.payload.ivB64),
        ciphertext = decodeB64(envelope.payload.ciphertextB64),
        aad = payloadAad(envelope.version, envelope.schema, envelope.kdf.saltB64),
    )

    fun updatePayload(
        envelope: EncryptedEnvelope,
        dek: ByteArray,
        plaintextPayload: ByteArray,
    ): EncryptedEnvelope {
        val (iv, ciphertext) = aesGcmEncrypt(
            key = dek,
            plaintext = plaintextPayload,
            aad = payloadAad(envelope.version, envelope.schema, envelope.kdf.saltB64),
        )
        return envelope.copy(
            payload = EncryptedPayload(encodeB64(iv), encodeB64(ciphertext)),
            updatedAt = Instant.now().toString(),
        )
    }

    fun wrapDekWithCipher(
        dek: ByteArray,
        cipher: Cipher,
        schema: String,
        alias: String,
        version: Int = ENVELOPE_VERSION,
    ): WrappedSlot {
        require(isValidSchema(schema)) { "Invalid envelope schema: $schema" }
        require(isValidBioAlias(alias)) { "Invalid biometric key alias." }
        val iv = cipher.iv ?: throw IllegalStateException("Cipher missing IV.")
        require(iv.size == GCM_IV_BYTES) { "Invalid biometric GCM IV length." }
        cipher.updateAAD(biometricAad(version, schema, alias))
        val wrapped = cipher.doFinal(dek)
        return WrappedSlot(encodeB64(iv), encodeB64(wrapped), alias)
    }

    fun unwrapDekWithCipher(
        slot: WrappedSlot,
        cipher: Cipher,
        schema: String,
        version: Int = ENVELOPE_VERSION,
    ): ByteArray {
        val alias = slot.keyAlias ?: throw IllegalArgumentException("Biometric slot missing keyAlias.")
        require(isValidSchema(schema)) { "Invalid envelope schema: $schema" }
        require(isValidBioAlias(alias)) { "Invalid biometric key alias." }
        cipher.updateAAD(biometricAad(version, schema, alias))
        return cipher.doFinal(decodeB64(slot.wrappedDekB64))
    }

    fun rotatePassphraseAndDek(
        schema: String,
        newPassphrase: CharArray,
        plaintextPayload: ByteArray,
        kdf: KdfParams = defaultArgon2Kdf(),
    ): Pair<EncryptedEnvelope, ByteArray> = createEnvelope(schema, newPassphrase, plaintextPayload, kdf)

    fun createDomainHash(
        domain: String,
        secret: CharArray,
        memoryKiB: Int = DEFAULT_PIN_MEMORY_KIB,
        iterations: Int = DEFAULT_PIN_ITERATIONS,
        parallelism: Int = DEFAULT_PIN_PARALLELISM,
    ): DomainHashRecord {
        require(isValidDomain(domain)) { "Invalid hash domain: $domain" }
        validateArgon2Cost(memoryKiB, iterations, parallelism)
        val salt = randomBytes(SALT_BYTES)
        val utf8 = SecretZeroizer.charsToUtf8(secret)
        var hash: ByteArray? = null
        return try {
            hash = runArgon2id(
                secret = utf8,
                salt = salt,
                memoryKiB = memoryKiB,
                iterations = iterations,
                parallelism = parallelism,
                additional = domain.toByteArray(StandardCharsets.UTF_8),
            )
            DomainHashRecord(
                domain = domain,
                saltB64 = encodeB64(salt),
                hashB64 = encodeB64(hash),
                memoryKiB = memoryKiB,
                iterations = iterations,
                parallelism = parallelism,
                version = 1,
            )
        } finally {
            SecretZeroizer.wipe(salt)
            SecretZeroizer.wipe(utf8)
            SecretZeroizer.wipe(hash)
        }
    }

    fun verifyDomainSecret(
        secret: CharArray,
        record: DomainHashRecord,
        expectedDomain: String,
    ): Boolean {
        if (record.domain != expectedDomain || !isValidDomain(expectedDomain)) return false
        if (record.version != 1) return false
        val salt = runCatching { decodeB64(record.saltB64) }.getOrNull() ?: return false
        val expectedHash = runCatching { decodeB64(record.hashB64) }.getOrNull() ?: run {
            SecretZeroizer.wipe(salt)
            return false
        }
        val utf8 = SecretZeroizer.charsToUtf8(secret)
        var actualHash: ByteArray? = null
        return try {
            if (salt.size !in 16..64 || expectedHash.size != DEK_BYTES) return false
            validateArgon2Cost(record.memoryKiB, record.iterations, record.parallelism)
            actualHash = runArgon2id(
                secret = utf8,
                salt = salt,
                memoryKiB = record.memoryKiB,
                iterations = record.iterations,
                parallelism = record.parallelism,
                additional = expectedDomain.toByteArray(StandardCharsets.UTF_8),
            )
            SecretZeroizer.constantTimeEquals(actualHash, expectedHash)
        } catch (_: Exception) {
            false
        } finally {
            SecretZeroizer.wipe(salt)
            SecretZeroizer.wipe(expectedHash)
            SecretZeroizer.wipe(utf8)
            SecretZeroizer.wipe(actualHash)
        }
    }

    fun isEncryptedEnvelope(rawJson: String, expectedSchema: String? = null): Boolean = try {
        val trimmed = rawJson.trim()
        JsonDepthGuard.check(trimmed)
        val obj = JSONObject(trimmed)
        val formatMatch = obj.optString("format") == ENVELOPE_FORMAT &&
            obj.has("schema") &&
            obj.has("passwordSlot") &&
            obj.has("payload")
        if (!formatMatch) false
        else expectedSchema == null || obj.optString("schema") == expectedSchema
    } catch (_: Exception) {
        false
    }

    fun encodeEnvelope(envelope: EncryptedEnvelope): JSONObject {
        require(isValidSchema(envelope.schema)) { "Invalid envelope schema: ${envelope.schema}" }
        val root = JSONObject()
        root.put("format", envelope.format)
        root.put("version", envelope.version)
        root.put("schema", envelope.schema)

        val kdf = JSONObject()
        kdf.put("algorithm", envelope.kdf.algorithm)
        kdf.put("saltB64", envelope.kdf.saltB64)
        kdf.put("memoryKiB", envelope.kdf.memoryKiB)
        kdf.put("iterations", envelope.kdf.iterations)
        kdf.put("parallelism", envelope.kdf.parallelism)
        root.put("kdf", kdf)

        val pwSlot = JSONObject()
        pwSlot.put("ivB64", envelope.passwordSlot.ivB64)
        pwSlot.put("wrappedDekB64", envelope.passwordSlot.wrappedDekB64)
        root.put("passwordSlot", pwSlot)

        envelope.biometricSlot?.let { bio ->
            val alias = requireNotNull(bio.keyAlias) { "Biometric slot missing keyAlias." }
            require(isValidBioAlias(alias)) { "Invalid biometric key alias." }
            val bioObj = JSONObject()
            bioObj.put("keyAlias", alias)
            bioObj.put("ivB64", bio.ivB64)
            bioObj.put("wrappedDekB64", bio.wrappedDekB64)
            root.put("biometricSlot", bioObj)
        }

        val payload = JSONObject()
        payload.put("ivB64", envelope.payload.ivB64)
        payload.put("ciphertextB64", envelope.payload.ciphertextB64)
        root.put("payload", payload)

        root.put("updatedAt", envelope.updatedAt)
        return root
    }

    fun decodeEnvelope(rawJson: String, expectedSchema: String? = null): EncryptedEnvelope {
        val trimmed = rawJson.trim()
        JsonDepthGuard.check(trimmed)
        val root = JSONObject(trimmed)

        val format = root.getString("format")
        require(format == ENVELOPE_FORMAT) { "Unrecognized envelope format: $format" }

        val version = root.getInt("version")
        require(version == ENVELOPE_VERSION) { "Unsupported envelope version: $version" }

        val schema = root.getString("schema")
        require(isValidSchema(schema)) { "Invalid envelope schema: $schema" }
        if (expectedSchema != null) {
            require(schema == expectedSchema) {
                "Unexpected envelope schema: expected $expectedSchema, got $schema"
            }
        }

        val kObj = root.getJSONObject("kdf")
        val kdf = KdfParams(
            algorithm = kObj.getString("algorithm"),
            saltB64 = kObj.getString("saltB64"),
            memoryKiB = kObj.optInt("memoryKiB", DEFAULT_ARGON2_MEMORY_KIB),
            iterations = kObj.getInt("iterations"),
            parallelism = kObj.optInt("parallelism", DEFAULT_ARGON2_PARALLELISM),
        )
        validateKdfParams(kdf)

        val pwObj = root.getJSONObject("passwordSlot")
        val pwIvB64 = pwObj.getString("ivB64")
        val pwWrappedB64 = pwObj.getString("wrappedDekB64")
        require(decodeB64(pwIvB64).size == GCM_IV_BYTES) { "Invalid password slot IV size." }
        require(decodeB64(pwWrappedB64).size == DEK_BYTES + GCM_TAG_BYTES) {
            "Invalid wrapped DEK size."
        }

        val bioSlot = root.optJSONObject("biometricSlot")?.let { bObj ->
            val alias = bObj.getString("keyAlias")
            require(isValidBioAlias(alias)) { "Unexpected biometric key alias." }
            val bioIvB64 = bObj.getString("ivB64")
            val bioWrappedB64 = bObj.getString("wrappedDekB64")
            require(decodeB64(bioIvB64).size == GCM_IV_BYTES) { "Invalid biometric slot IV size." }
            require(decodeB64(bioWrappedB64).size == DEK_BYTES + GCM_TAG_BYTES) {
                "Invalid biometric wrapped DEK size."
            }
            WrappedSlot(bioIvB64, bioWrappedB64, alias)
        }

        val pObj = root.getJSONObject("payload")
        val pIvB64 = pObj.getString("ivB64")
        val pCtB64 = pObj.getString("ciphertextB64")
        require(decodeB64(pIvB64).size == GCM_IV_BYTES) { "Invalid payload IV size." }
        require(decodeB64(pCtB64).size >= GCM_TAG_BYTES) { "Invalid payload ciphertext size." }

        val updatedAt = if (root.isNull("updatedAt")) {
            Instant.now().toString()
        } else {
            root.optString("updatedAt", Instant.now().toString())
        }

        return EncryptedEnvelope(
            format = format,
            version = version,
            schema = schema,
            kdf = kdf,
            passwordSlot = WrappedSlot(pwIvB64, pwWrappedB64),
            biometricSlot = bioSlot,
            payload = EncryptedPayload(pIvB64, pCtB64),
            updatedAt = updatedAt,
        )
    }
}
