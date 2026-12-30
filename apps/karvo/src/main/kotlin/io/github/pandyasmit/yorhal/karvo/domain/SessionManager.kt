package io.github.pandyasmit.yorhal.karvo.domain

import io.github.pandyasmit.yorhal.karvo.model.DeviceSession
import io.github.pandyasmit.yorhal.karvo.model.SessionStatus
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory pairing and session manager for local LAN browsers.
 *
 * - Pairing secret travels only in the URL fragment (`/#pair=<secret>`) and is exchanged via `POST /api/pair`.
 * - New browser sessions stay `PENDING` with a 4-digit verify code until explicitly approved on Android.
 * - Idle sessions expire after [IDLE_TIMEOUT_MS] (default 2 hours), and all sessions clear on server stop.
 */
class SessionManager(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idleTimeoutMs: Long = IDLE_TIMEOUT_MS,
) {
    private val rng = SecureRandom()
    private val tokenToSession = ConcurrentHashMap<String, DeviceSession>()
    private val idToToken = ConcurrentHashMap<String, String>()

    @Volatile
    var pairingSecret: String = generateSecret()
        private set

    fun rotatePairingSecret(): String {
        pairingSecret = generateSecret()
        return pairingSecret
    }

    fun isValidPairingSecret(candidate: String?): Boolean {
        if (candidate.isNullOrBlank()) return false
        val expected = pairingSecret.toByteArray(StandardCharsets.UTF_8)
        val actual = candidate.trim().toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(expected, actual)
    }

    /** Exchanges a valid pairing secret for a new PENDING session and returns `(cookieToken, session)`. */
    fun createPendingSession(
        deviceName: String,
        userAgent: String,
        remoteIp: String,
        autoApprove: Boolean = false,
    ): Pair<String, DeviceSession> {
        pruneExpired()
        val now = clock()
        val token = generateSecret()
        val id = randomHex(8)
        val code = String.format("%04d", rng.nextInt(10_000))
        val cleanName = deviceName.trim().take(48).ifBlank { SafePath.summarizeDeviceLabel(userAgent) }
        val session = DeviceSession(
            id = id,
            deviceName = cleanName,
            userAgent = userAgent.take(180),
            remoteIp = remoteIp.take(64),
            verifyCode = code,
            status = if (autoApprove) SessionStatus.APPROVED else SessionStatus.PENDING,
            createdAtMs = now,
            lastSeenAtMs = now,
        )
        tokenToSession[token] = session
        idToToken[id] = token
        return token to session
    }

    fun findByToken(token: String?): DeviceSession? {
        if (token.isNullOrBlank()) return null
        val existing = tokenToSession[token] ?: return null
        val now = clock()
        if (now - existing.lastSeenAtMs > idleTimeoutMs || existing.status == SessionStatus.REVOKED) {
            removeByToken(token)
            return null
        }
        val touched = existing.copy(lastSeenAtMs = now)
        tokenToSession[token] = touched
        return touched
    }

    fun approve(sessionId: String): DeviceSession? {
        val token = idToToken[sessionId] ?: return null
        val current = tokenToSession[token] ?: return null
        val updated = current.copy(status = SessionStatus.APPROVED, lastSeenAtMs = clock())
        tokenToSession[token] = updated
        return updated
    }

    fun revoke(sessionId: String) {
        val token = idToToken.remove(sessionId) ?: return
        tokenToSession.remove(token)
    }

    fun logout(token: String?) {
        if (token.isNullOrBlank()) return
        removeByToken(token)
    }

    fun listSessions(): List<DeviceSession> {
        pruneExpired()
        return tokenToSession.values.sortedWith(
            compareBy<DeviceSession> {
                when (it.status) {
                    SessionStatus.PENDING -> 0
                    SessionStatus.APPROVED -> 1
                    SessionStatus.REVOKED -> 2
                }
            }.thenByDescending { it.lastSeenAtMs },
        )
    }

    fun clearAll() {
        tokenToSession.clear()
        idToToken.clear()
        rotatePairingSecret()
    }

    fun buildSessionCookie(token: String): String =
        "$COOKIE_NAME=$token; HttpOnly; SameSite=Strict; Path=/; Max-Age=${idleTimeoutMs / 1000L}"

    fun buildExpiredCookie(): String =
        "$COOKIE_NAME=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0"

    fun parseSessionCookie(cookieHeader: String?): String? {
        if (cookieHeader.isNullOrBlank()) return null
        val parts = cookieHeader.split(';')
        for (part in parts) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val key = part.substring(0, eq).trim()
                if (key == COOKIE_NAME) {
                    return part.substring(eq + 1).trim().takeIf { it.isNotEmpty() }
                }
            }
        }
        return null
    }

    private fun pruneExpired() {
        val now = clock()
        val iter = tokenToSession.entries.iterator()
        while (iter.hasNext()) {
            val (tok, s) = iter.next()
            if (now - s.lastSeenAtMs > idleTimeoutMs || s.status == SessionStatus.REVOKED) {
                iter.remove()
                idToToken.remove(s.id)
            }
        }
    }

    private fun removeByToken(token: String) {
        val s = tokenToSession.remove(token)
        if (s != null) idToToken.remove(s.id)
    }

    private fun generateSecret(): String {
        val bytes = ByteArray(18)
        rng.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        rng.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val COOKIE_NAME = "karvo_sid"
        const val IDLE_TIMEOUT_MS = 2L * 60L * 60L * 1000L // 2 hours
    }
}
