package io.github.pandyasmit.yorhal.qylak

import io.github.pandyasmit.yorhal.core.design.theme.CornerStyle
import io.github.pandyasmit.yorhal.core.design.theme.HomeSectionsLayout
import io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme
import io.github.pandyasmit.yorhal.qylak.crypto.GeneratorConfig
import io.github.pandyasmit.yorhal.qylak.crypto.GeneratorMode
import io.github.pandyasmit.yorhal.qylak.crypto.PasswordGenerator
import io.github.pandyasmit.yorhal.qylak.crypto.SecurityAudit
import io.github.pandyasmit.yorhal.qylak.crypto.TotpGenerator
import io.github.pandyasmit.yorhal.qylak.data.InteropCodecs
import io.github.pandyasmit.yorhal.qylak.data.VaultRepository
import io.github.pandyasmit.yorhal.qylak.model.AppPrefs
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ConflictMode
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.QuickCopyAction
import io.github.pandyasmit.yorhal.qylak.model.SensitiveField
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class QylakV1Test {
    @Test
    fun passwordGeneratorModesAndEmptyPoolGuard() {
        val random = PasswordGenerator.generate(
            GeneratorConfig(
                mode = GeneratorMode.RANDOM,
                length = 24,
                includeUpper = false,
                includeLower = false,
                includeDigits = false,
                includeSymbols = false,
            ),
        )
        assertEquals(24, random.value.length)
        assertTrue(random.entropyBits > 80)

        val phrase = PasswordGenerator.generate(
            GeneratorConfig(mode = GeneratorMode.PASSPHRASE, wordCount = 5, separator = "-", includeWordNumber = true),
        )
        assertEquals(6, phrase.value.split("-").size)

        val pin = PasswordGenerator.generate(GeneratorConfig(mode = GeneratorMode.PIN, pinLength = 6))
        assertEquals(6, pin.value.length)
        assertTrue(pin.value.all { it in '0'..'9' })
    }

    @Test
    fun totpGeneratorMatchesRfc6238Vector() {
        // RFC 6238 test secret "12345678901234567890" base32 = GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ
        val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val codeAt59 = TotpGenerator.generate(secret, epochSeconds = 59L)
        assertNotNull(codeAt59)
        assertEquals("287082", codeAt59!!.code)
        assertEquals("287 082", codeAt59.formatted)

        val uri = "otpauth://totp/Example:user@example.com?secret=$secret&digits=6&period=30"
        assertEquals("287082", TotpGenerator.generate(uri, epochSeconds = 59L)?.code)
    }

    @Test
    fun securityAuditDetectsWeakReusedExpiredAndHttpIssues() {
        val now = YearMonth.of(2026, 12)
        val items = listOf(
            VaultItem(id = "l1", type = ItemType.LOGIN, site = "A", url = "http://insecure.test", username = "u", password = "abc"),
            VaultItem(id = "l2", type = ItemType.LOGIN, site = "B", url = "https://safe.test", username = "u", password = "abc"),
            VaultItem(id = "c1", type = ItemType.CARD, nickname = "Old", expiry = "01/25", pin = "123456"),
        )
        val report = SecurityAudit.analyze(items, today = now)
        assertTrue(report.score < 70)
        assertEquals(listOf("l1"), report.insecureHttpIds)
        assertTrue(report.reusedPasswordIds.containsAll(listOf("l1", "l2")))
        assertTrue(report.weakPasswordIds.containsAll(listOf("l1", "l2")))
        assertEquals(listOf("c1"), report.expiredCardIds)
        assertTrue(report.weakOrReusedPinIds.contains("c1"))
    }

    @Test
    fun bitwardenJsonRoundTripAndFormulaInjectionGuard() {
        val items = listOf(
            VaultItem(id = "l1", type = ItemType.LOGIN, site = "=SUM(A1)", url = "https://example.com", username = "user", password = "Strong!Password1", totpSecret = "JBSWY3DPEHPK3PXP"),
            VaultItem(id = "c1", type = ItemType.CARD, nickname = "Visa", number = "4532 0151 1283 0366", last4 = "0366", expiry = "08/29", cvv = "123", network = "Visa"),
        )
        val bw = InteropCodecs.exportBitwardenJson(items)
        assertTrue(InteropCodecs.isBitwardenJson(bw))
        val parsed = InteropCodecs.parseBitwardenJson(bw)
        assertEquals(2, parsed.items.size)
        val login = parsed.items.first { it.type == ItemType.LOGIN }
        assertEquals("JBSWY3DPEHPK3PXP", login.totpSecret)

        val csv = InteropCodecs.exportChromeLoginCsv(items)
        assertTrue(csv.contains("'=SUM(A1)"))
    }

    @Test
    fun chromeCsvSmartDedupMatchesExistingHostAndUsername() {
        val existing = listOf(
            VaultItem(
                id = "existing-gh",
                type = ItemType.LOGIN,
                site = "GitHub",
                url = "https://github.com/login",
                username = "user@example.com",
                password = "old",
                updatedAt = "2026-01-01T00:00:00Z",
            ),
        )
        val csv = """
            name,url,username,password,note
            GitHub,https://github.com,user@example.com,newPass123!,updated
            Reddit,android://hash@com.reddit.frontpage/,user,redditPass,mobile
        """.trimIndent()

        val preview = VaultRepository.parseAnyImportPreview("Passwords.csv", csv, existing)
        assertEquals(1, preview.addCount)
        assertEquals(1, preview.updateCount)
        val merged = VaultRepository.mergeById(existing, preview.incomingItems, ConflictMode.KEEP_NEWER)
        assertEquals(2, merged.size)
        assertEquals("newPass123!", merged.first { it.id == "existing-gh" }.password)
        assertTrue(merged.any { it.url.startsWith("android://") })
    }

    @Test
    fun payloadRoundTripPreservesTotpAndPasswordHistory() {
        val login = VaultItem(
            id = "login-1",
            type = ItemType.LOGIN,
            site = "Demo",
            password = "current-password",
            totpSecret = "JBSWY3DPEHPK3PXP",
            passwordHistory = listOf("prev-1", "prev-2"),
        )
        val bytes = VaultRepository.encodePayloadBytes(listOf(login))
        val decoded = VaultRepository.decodePayloadBytes(bytes).items.single()
        assertEquals("JBSWY3DPEHPK3PXP", decoded.totpSecret)
        assertEquals(listOf("prev-1", "prev-2"), decoded.passwordHistory)
        assertFalse(decoded.matchesQuery("prev-1"))
    }

    @Test
    fun appPrefsDefaultsStayHardened() {
        val defaults = AppPrefs()
        assertFalse(defaults.skipStepUpWhenUnlocked)
        assertTrue(defaults.blockScreenshots)
        assertTrue(defaults.clipboardClear)
        assertTrue(defaults.semanticSignals)
        assertFalse(defaults.scanlines)
        assertEquals(TacticalTheme.MONO, defaults.tacticalTheme)
        assertEquals(CornerStyle.CHAMFER, defaults.cornerStyle)
        assertEquals(HomeSectionsLayout.COMPACT, defaults.homeSectionsLayout)
    }

    @Test
    fun layoutCornerAndThemeKeysParseBackwardsCompatibly() {
        assertEquals(HomeSectionsLayout.COMPACT, HomeSectionsLayout.fromKey("compact"))
        assertEquals(HomeSectionsLayout.COMPACT, HomeSectionsLayout.fromKey("chips"))
        assertEquals(HomeSectionsLayout.GRID, HomeSectionsLayout.fromKey("grid"))
        assertEquals(HomeSectionsLayout.GRID, HomeSectionsLayout.fromKey("bento"))
        assertEquals(TacticalTheme.OCEAN, TacticalTheme.fromKey("ocean"))
        assertEquals(CornerStyle.CRISP, CornerStyle.fromKey("crisp"))
        assertEquals("SHARP", CornerStyle.CRISP.label)
        assertEquals("ROUNDED", CornerStyle.TECH.label)
    }

    @Test
    fun cardExpiryHelperFlagsExpiredAndSoonCards() {
        val today = YearMonth.of(2026, 12)
        assertTrue(CardHelpers.isExpiringSoonOrExpired("11/26", today))
        assertTrue(CardHelpers.isExpiringSoonOrExpired("02/27", today))
        assertFalse(CardHelpers.isExpiringSoonOrExpired("03/27", today))
        assertFalse(CardHelpers.isExpiringSoonOrExpired("bad", today))
    }

    @Test
    fun isLikelyCsvRejectsJsonPayloadsContainingLoginFields() {
        val jsonPayload = """{"version":1,"items":[{"type":"login","url":"https://example.com","username":"u","password":"p"}]}"""
        assertFalse(InteropCodecs.isLikelyCsv("qylak-backup.qylak.json", jsonPayload))
        assertFalse(InteropCodecs.isLikelyCsv("items.json", "  \n[$jsonPayload]"))
    }

    @Test
    fun encryptedBackupRoundTripWithLoginAndCardSucceeds() {
        val items = listOf(
            VaultItem(id = "l1", type = ItemType.LOGIN, site = "GitHub", url = "https://github.com", username = "user@example.com", password = "Strong!Password1", totpSecret = "JBSWY3DPEHPK3PXP"),
            VaultItem(id = "c1", type = ItemType.CARD, nickname = "Demo Card", number = "4532 0151 1283 0366", last4 = "0366", expiry = "08/29", cvv = "412", pin = "7391", network = "Visa"),
            VaultItem(id = "p1", type = ItemType.PIN, label = "UPI PIN", pin = "482916"),
            VaultItem(id = "k1", type = ItemType.KEY, label = "API Token", value = "tok_demo_123"),
            VaultItem(id = "n1", type = ItemType.NOTE, text = "Backup recovery note"),
        )
        val exportPass = "BackupPass!2026".toCharArray()
        val exportedJson = VaultRepository.exportEncryptedBackup(items, exportPass)
        val decrypted = VaultRepository.decryptEncryptedBackup(exportedJson, "BackupPass!2026".toCharArray())
        val preview = VaultRepository.parseAnyImportPreview(
            fileName = "qylak-backup.qylak.json",
            rawText = String(decrypted, Charsets.UTF_8),
            existingItems = emptyList(),
            sourceEncrypted = true,
        )
        assertEquals("Qylak encrypted backup", preview.formatLabel)
        assertEquals(5, preview.addCount)
        assertEquals(0, preview.skippedCount)
        assertEquals("Strong!Password1", preview.incomingItems.first { it.id == "l1" }.password)
        assertEquals("7391", preview.incomingItems.first { it.id == "c1" }.pin)
    }

    @Test
    fun resolveQuickCopyCoversAllTypesAndFallbacks() {
        val pinItem = VaultItem(id = "p1", type = ItemType.PIN, label = "UPI", pin = "482916")
        assertEquals(QuickCopyAction.Sensitive(SensitiveField.PIN, "482916"), pinItem.resolveQuickCopy())
        assertNull(pinItem.copy(pin = "").resolveQuickCopy())

        val card = VaultItem(id = "c1", type = ItemType.CARD, number = "4532 0151 1283 0366", pin = "7391")
        assertEquals(
            QuickCopyAction.Copy("Card number", "4532015112830366", sensitive = true),
            card.resolveQuickCopy(inPinsFilter = false),
        )
        assertEquals(
            QuickCopyAction.Sensitive(SensitiveField.PIN, "7391"),
            card.resolveQuickCopy(inPinsFilter = true),
        )
        assertEquals(
            QuickCopyAction.Copy("Card number", "4532015112830366", sensitive = true),
            card.copy(pin = "").resolveQuickCopy(inPinsFilter = true),
        )
        assertNull(card.copy(number = "", pin = "").resolveQuickCopy())

        val login = VaultItem(id = "l1", type = ItemType.LOGIN, username = "user@example.com", password = "pw!")
        assertEquals(QuickCopyAction.Copy("Password", "pw!", sensitive = true), login.resolveQuickCopy())
        assertEquals(
            QuickCopyAction.Copy("Username", "user@example.com", sensitive = false),
            login.copy(password = "").resolveQuickCopy(),
        )
        assertNull(login.copy(username = "", password = "").resolveQuickCopy())

        val key = VaultItem(id = "k1", type = ItemType.KEY, label = "Token", value = "tok_123")
        assertEquals(QuickCopyAction.Copy("Key", "tok_123", sensitive = true), key.resolveQuickCopy())
        assertNull(key.copy(value = " ").resolveQuickCopy())

        val note = VaultItem(id = "n1", type = ItemType.NOTE, text = "Backup codes")
        assertEquals(QuickCopyAction.Copy("Note", "Backup codes", sensitive = true), note.resolveQuickCopy())
        assertNull(note.copy(text = "").resolveQuickCopy())
    }
}
