package io.github.pandyasmit.yorhal.core.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import javax.crypto.AEADBadTagException

class EnvelopeCryptoTest {
    private val testKdf = KdfParams(
        algorithm = "argon2id",
        saltB64 = EnvelopeCrypto.encodeB64(EnvelopeCrypto.randomBytes(32)),
        memoryKiB = 8_192,
        iterations = 1,
        parallelism = 1,
    )

    @Test
    fun roundTripCreateEncodeDecodeUnlock() {
        val secret = "hello yorhal".toByteArray(StandardCharsets.UTF_8)
        val pass = "correct horse battery staple".toCharArray()

        val (env, dek) = EnvelopeCrypto.createEnvelope("qylak-vault-v1", pass, secret, testKdf)
        val json = EnvelopeCrypto.encodeEnvelope(env).toString()

        assertTrue(EnvelopeCrypto.isEncryptedEnvelope(json, "qylak-vault-v1"))
        assertFalse(EnvelopeCrypto.isEncryptedEnvelope(json, "other-app-v1"))

        val decoded = EnvelopeCrypto.decodeEnvelope(json, expectedSchema = "qylak-vault-v1")
        assertTrue(EnvelopeCrypto.verifyPassphrase(decoded, pass, expectedSchema = "qylak-vault-v1"))

        val unlocked = EnvelopeCrypto.unlockWithPassphrase(decoded, pass, expectedSchema = "qylak-vault-v1")
        assertArrayEquals(dek, unlocked.dek)
        assertArrayEquals(secret, unlocked.plaintext)
    }

    @Test(expected = AEADBadTagException::class)
    fun wrongPassphraseFailsGcmAuthentication() {
        val (env, _) = EnvelopeCrypto.createEnvelope(
            schema = "qylak-vault-v1",
            passphrase = "right-password".toCharArray(),
            plaintextPayload = "top secret".toByteArray(),
            kdf = testKdf,
        )
        EnvelopeCrypto.unlockWithPassphrase(env, "wrong-password".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun schemaMismatchIsRejectedOnDecode() {
        val (env, _) = EnvelopeCrypto.createEnvelope(
            schema = "qylak-vault-v1",
            passphrase = "pw".toCharArray(),
            plaintextPayload = "data".toByteArray(),
            kdf = testKdf,
        )
        val json = EnvelopeCrypto.encodeEnvelope(env).toString()
        EnvelopeCrypto.decodeEnvelope(json, expectedSchema = "other-app-v1")
    }

    @Test(expected = AEADBadTagException::class)
    fun tamperedSchemaFailsAadVerification() {
        val (env, _) = EnvelopeCrypto.createEnvelope(
            schema = "qylak-vault-v1",
            passphrase = "pw".toCharArray(),
            plaintextPayload = "data".toByteArray(),
            kdf = testKdf,
        )
        val tampered = env.copy(schema = "other-app-v1")
        EnvelopeCrypto.unlockWithPassphrase(tampered, "pw".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun hostileArgon2CostIsRejected() {
        val hostile = testKdf.copy(memoryKiB = 98_304, iterations = 10)
        EnvelopeCrypto.validateKdfParams(hostile)
    }

    @Test
    fun updatePayloadAndRotatePassphrase() {
        val (env1, dek1) = EnvelopeCrypto.createEnvelope(
            schema = "qylak-vault-v1",
            passphrase = "old-passphrase".toCharArray(),
            plaintextPayload = "v1".toByteArray(),
            kdf = testKdf,
        )
        val env2 = EnvelopeCrypto.updatePayload(env1, dek1, "v2".toByteArray())
        assertEquals("v2", String(EnvelopeCrypto.decryptPayload(env2, dek1)))

        val newKdf = testKdf.copy(saltB64 = EnvelopeCrypto.encodeB64(EnvelopeCrypto.randomBytes(32)))
        val (rotated, _) = EnvelopeCrypto.rotatePassphraseAndDek(
            schema = "qylak-vault-v1",
            newPassphrase = "new-passphrase".toCharArray(),
            plaintextPayload = "v2".toByteArray(),
            kdf = newKdf,
        )
        assertFalse(EnvelopeCrypto.verifyPassphrase(rotated, "old-passphrase".toCharArray()))
        assertTrue(EnvelopeCrypto.verifyPassphrase(rotated, "new-passphrase".toCharArray()))
    }

    @Test
    fun domainSeparatedSecretHashIsolatesDomains() {
        val record = EnvelopeCrypto.createDomainHash(
            domain = "qylak-stepup-pin-v1",
            secret = "482916".toCharArray(),
            memoryKiB = 8_192,
            iterations = 1,
            parallelism = 1,
        )
        assertTrue(EnvelopeCrypto.verifyDomainSecret("482916".toCharArray(), record, "qylak-stepup-pin-v1"))
        assertFalse(EnvelopeCrypto.verifyDomainSecret("482917".toCharArray(), record, "qylak-stepup-pin-v1"))
        assertFalse(EnvelopeCrypto.verifyDomainSecret("482916".toCharArray(), record, "other-app-pin-v1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun jsonDepthGuardRejectsDeeplyNestedPayload() {
        val nested = "[".repeat(40) + "]".repeat(40)
        JsonDepthGuard.check(nested)
    }

    @Test
    fun jsonDepthGuardIgnoresBracketsInsideStrings() {
        val json = """{"note":"${"[".repeat(50)}"}"""
        JsonDepthGuard.check(json)
    }

    @Test
    fun bioKeyAliasFormatIsValidated() {
        val alias = EnvelopeCrypto.generateBioKeyAlias()
        assertTrue(EnvelopeCrypto.isValidBioAlias(alias))
        assertFalse(EnvelopeCrypto.isValidBioAlias("legacy_alias"))
        assertFalse(EnvelopeCrypto.isValidBioAlias("../evil"))
    }
}
