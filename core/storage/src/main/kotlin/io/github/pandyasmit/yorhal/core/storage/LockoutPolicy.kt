package io.github.pandyasmit.yorhal.core.storage

/**
 * Persistent monotonic lockout state resisting wall-clock rollback.
 */
data class LockoutState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val lockoutUntilElapsedMs: Long = 0L,
    val lockoutBootCount: Int = -1,
)

/**
 * Computes exponential backoff deadlines using both monotonic elapsed uptime and wall-clock time.
 */
object LockoutPolicy {
    val DEFAULT_SCHEDULE: (Int) -> Long = { attempts ->
        when {
            attempts < 5 -> 0L
            attempts == 5 -> 5_000L
            attempts == 6 -> 15_000L
            attempts == 7 -> 30_000L
            attempts == 8 -> 60_000L
            else -> 300_000L
        }
    }

    fun remainingLockoutMs(
        state: LockoutState,
        nowEpochMs: Long,
        nowElapsedMs: Long,
        currentBootCount: Int,
    ): Long {
        val elapsedRemaining = if (
            state.lockoutUntilElapsedMs > 0L &&
            currentBootCount >= 0 &&
            state.lockoutBootCount == currentBootCount
        ) {
            (state.lockoutUntilElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val wallRemaining = if (state.lockoutUntilEpochMs > 0L) {
            (state.lockoutUntilEpochMs - nowEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return maxOf(elapsedRemaining, wallRemaining)
    }

    fun recordFailure(
        state: LockoutState,
        nowEpochMs: Long,
        nowElapsedMs: Long,
        currentBootCount: Int,
        scheduleMs: (Int) -> Long = DEFAULT_SCHEDULE,
    ): LockoutState {
        val nextAttempts = state.failedAttempts + 1
        val delayMs = scheduleMs(nextAttempts).coerceAtLeast(0L)
        return if (delayMs == 0L) {
            state.copy(failedAttempts = nextAttempts)
        } else {
            LockoutState(
                failedAttempts = nextAttempts,
                lockoutUntilEpochMs = nowEpochMs + delayMs,
                lockoutUntilElapsedMs = nowElapsedMs + delayMs,
                lockoutBootCount = currentBootCount,
            )
        }
    }

    fun reset(): LockoutState = LockoutState()
}
