package io.github.pandyasmit.yorhal.qylak

import io.github.pandyasmit.yorhal.core.crypto.EnvelopeCrypto
import io.github.pandyasmit.yorhal.qylak.data.VaultRepository
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.QYLAK_STEP_UP_PIN_DOMAIN
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QylakCoreLogicTest {
    @Test
    fun payloadRoundTripPreservesItemsGradientsAndStepUpPin() {
        val pinRecord = EnvelopeCrypto.createDomainHash(
            domain = QYLAK_STEP_UP_PIN_DOMAIN,
            secret = "482916".toCharArray(),
            memoryKiB = 8_192,
            iterations = 1,
            parallelism = 1,
        )
        val items = VaultRepository.sampleItems()
        val bytes = VaultRepository.encodePayloadBytes(items, pinRecord)
        val decoded = VaultRepository.decodePayloadBytes(bytes)

        assertEquals(items.size, decoded.items.size)
        assertNotNull(decoded.stepUpPin)
        assertEquals(QYLAK_STEP_UP_PIN_DOMAIN, decoded.stepUpPin?.domain)
        assertTrue(
            EnvelopeCrypto.verifyDomainSecret(
                "482916".toCharArray(),
                decoded.stepUpPin!!,
                QYLAK_STEP_UP_PIN_DOMAIN,
            ),
        )
        val card = decoded.items.first { it.type == ItemType.CARD }
        assertEquals("hdfc", card.bankKey)
        assertEquals("cobalt", card.colorKey)
        assertEquals("7391", card.pin)
    }

    @Test
    fun duplicateIdsAreReassignedSafelyOnDecode() {
        val a = VaultItem(id = "dup-1", type = ItemType.NOTE, text = "First")
        val b = VaultItem(id = "dup-1", type = ItemType.LOGIN, site = "Second")
        val bytes = VaultRepository.encodePayloadBytes(listOf(a, b))
        val decoded = VaultRepository.decodePayloadBytes(bytes)
        assertEquals(2, decoded.items.map { it.id }.toSet().size)
    }

    @Test
    fun cardHelpersHandleLuhnNetworkAndExpiry() {
        assertTrue(CardHelpers.isValidLuhn("4532 0151 1283 0366"))
        assertFalse(CardHelpers.isValidLuhn("4532 0151 1283 0367"))
        assertEquals("Visa", CardHelpers.detectNetwork("4532015112830366"))
        assertEquals("RuPay", CardHelpers.detectNetwork("6070931145208847"))
        assertEquals("Mastercard", CardHelpers.detectNetwork("5123456789012345"))
        assertEquals("Amex", CardHelpers.detectNetwork("378282246310005"))
        assertEquals("08/2", CardHelpers.normalizeExpiry("082"))
        assertEquals("08/29", CardHelpers.normalizeExpiry("0829"))
        assertEquals("08/29", CardHelpers.normalizeExpiry("08/2029"))
    }

    @Test
    fun strongSixDigitPinValidatorRejectsWeakPatterns() {
        assertFalse(CardHelpers.isStrongSixDigitPin("111111".toCharArray()))
        assertFalse(CardHelpers.isStrongSixDigitPin("123456".toCharArray()))
        assertFalse(CardHelpers.isStrongSixDigitPin("654321".toCharArray()))
        assertFalse(CardHelpers.isStrongSixDigitPin("121212".toCharArray()))
        assertFalse(CardHelpers.isStrongSixDigitPin("123123".toCharArray()))
        assertFalse(CardHelpers.isStrongSixDigitPin("112233".toCharArray()))
        assertTrue(CardHelpers.isStrongSixDigitPin("482916".toCharArray()))
    }

    @Test
    fun searchNeverExposesRawSecretFields() {
        val card = VaultItem(type = ItemType.CARD, nickname = "Travel", cvv = "987", pin = "5544")
        assertTrue(card.matchesQuery("travel"))
        assertFalse(card.matchesQuery("987"))
        assertFalse(card.matchesQuery("5544"))

        val login = VaultItem(type = ItemType.LOGIN, site = "GitHub", username = "smit", password = "UltraSecretPassword!")
        assertTrue(login.matchesQuery("github"))
        assertFalse(login.matchesQuery("UltraSecret"))
    }
}
