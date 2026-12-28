package io.github.pandyasmit.yorhal.core.storage

import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import io.github.pandyasmit.yorhal.core.crypto.KdfParams
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StorageTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fastKdf = KdfParams(
        algorithm = "argon2id",
        saltB64 = EnvelopeCrypto.encodeB64(EnvelopeCrypto.randomBytes(32)),
        memoryKiB = 8_192,
        iterations = 1,
        parallelism = 1,
    )

    @Test
    fun atomicWriteCleanupAndOverwriteDelete() {
        val dir = tempFolder.newFolder("atomic")
        val target = File(dir, "sample.json")
        val orphan = File(dir, "sample.json.12345.tmp").apply { writeText("stale") }

        AtomicFileStore.writeUtf8(target, """{"ok":true}""")
        assertEquals("""{"ok":true}""", AtomicFileStore.readUtf8Bounded(target))

        AtomicFileStore.cleanupTempFiles(target)
        assertFalse(orphan.exists())

        AtomicFileStore.overwriteAndDelete(target)
        assertFalse(target.exists())
    }

    @Test
    fun envelopeFileStoreDetectsMissingCorruptAndSchemaMismatch() {
        val dir = tempFolder.newFolder("env")
        val file = File(dir, "vault.enc.json")
        val store = EnvelopeFileStore(file, schema = "qylak-vault-v1")

        assertEquals(EnvelopeLoadResult.Missing, store.load())

        val (env, dek) = EnvelopeCrypto.createEnvelope(
            schema = "qylak-vault-v1",
            passphrase = "pass".toCharArray(),
            plaintextPayload = """{"items":[]}""".toByteArray(),
            kdf = fastKdf,
        )
        store.save(env)
        val loaded = store.load()
        assertTrue(loaded is EnvelopeLoadResult.Loaded)
        val loadedEnv = (loaded as EnvelopeLoadResult.Loaded).envelope
        assertEquals("""{"items":[]}""", String(EnvelopeCrypto.decryptPayload(loadedEnv, dek)))

        val wrongSchemaStore = EnvelopeFileStore(file, schema = "other-app-v1")
        assertTrue(wrongSchemaStore.load() is EnvelopeLoadResult.Corrupt)

        file.writeText("{not valid json")
        assertTrue(store.load() is EnvelopeLoadResult.Corrupt)
    }

    @Test
    fun jsonPrefsStoreHandlesNullFieldsAndCorruption() {
        val dir = tempFolder.newFolder("prefs")
        val file = File(dir, "app_prefs.json")
        val store = JsonPrefsStore(file)

        val obj = JSONObject()
            .put("theme", "dark")
            .put("nullableField", JSONObject.NULL)
        store.save(obj)

        val loaded = store.load()
        assertEquals("dark", loaded.optCleanString("theme"))
        assertEquals("", loaded.optCleanString("nullableField"))

        file.writeText("corrupted")
        assertEquals(0, store.load().length())
    }

    @Test
    fun lockoutPolicyResistsWallClockRollback() {
        var state = LockoutState()
        repeat(5) {
            state = LockoutPolicy.recordFailure(
                state = state,
                nowEpochMs = 1_000_000L,
                nowElapsedMs = 10_000L,
                currentBootCount = 7,
            )
        }
        assertEquals(5, state.failedAttempts)
        // User rolls wall clock backward by 1 hour — monotonic elapsed clock still locks!
        val remaining = LockoutPolicy.remainingLockoutMs(
            state = state,
            nowEpochMs = 1_000_000L - 3_600_000L,
            nowElapsedMs = 11_000L,
            currentBootCount = 7,
        )
        assertTrue("Expected monotonic lockout to remain active, got $remaining", remaining >= 4_000L)

        // After device reboot (bootCount changed), wall-clock fallback applies.
        val afterReboot = LockoutPolicy.remainingLockoutMs(
            state = state,
            nowEpochMs = 1_002_000L,
            nowElapsedMs = 500L,
            currentBootCount = 8,
        )
        assertEquals(3_000L, afterReboot)
    }
}
