package `in`.slak.feature.trips

import kotlin.math.min
import kotlin.random.Random

enum class OutboxState { QUEUED, IN_FLIGHT, SYNCED, DEAD_LETTER }

data class OutboxEvent(
    val id: String,
    val idempotencyKey: String,
    val tripVaultId: String,
    val eventType: String,
    val payloadJson: String,
    val state: OutboxState = OutboxState.QUEUED,
    val retryCount: Int = 0,
    val nextAttemptMs: Long = 0L,
) {
    /**
     * Exponential backoff with full jitter (base 1s, max 60s, max 5 retries).
     */
    fun scheduleRetry(nowMs: Long, maxRetries: Int = 5): OutboxEvent {
        val nextRetry = retryCount + 1
        if (nextRetry > maxRetries) {
            return copy(state = OutboxState.DEAD_LETTER, retryCount = nextRetry)
        }
        val shift = min(nextRetry - 1, 10)
        val capMs = min(60_000L, 1_000L shl shift)
        val jitterMs = Random.nextLong(0L, capMs + 1L)
        return copy(
            state = OutboxState.QUEUED,
            retryCount = nextRetry,
            nextAttemptMs = nowMs + jitterMs,
        )
    }
}
