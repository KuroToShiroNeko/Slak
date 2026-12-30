package `in`.slak.feature.trips

/**
 * Outcome of attempting to push one append-only trip event to a remote edge endpoint.
 */
sealed class SyncPushResult {
    data object Synced : SyncPushResult()
    data object DuplicateAccepted : SyncPushResult()
    data class TransientFailure(val errorCode: String) : SyncPushResult()
    data class PermanentFailure(val errorCode: String) : SyncPushResult()
}

data class PulledTripEvent(
    val id: String,
    val occurredAtMs: Long,
    val payloadJson: String,
)

data class SyncPullPage(
    val events: List<PulledTripEvent>,
    val nextCursorOccurredAtMs: Long?,
    val nextCursorId: String?,
)

/**
 * Transport interface keeping :feature:trips strictly pure Kotlin & testable.
 * Default offline-first Android build uses zero INTERNET permission.
 */
interface TripSyncTransport {
    fun pushEvent(event: OutboxEvent, correlationId: String): SyncPushResult
    fun pullEvents(tripVaultId: String, cursorOccurredAtMs: Long, cursorId: String, limit: Int): SyncPullPage
}

data class SyncCycleReport(
    val syncedCount: Int,
    val retriedCount: Int,
    val deadLetterCount: Int,
    val updatedOutbox: List<OutboxEvent>,
)

/**
 * Deterministic outbox dispatcher implementing Slak's append-only Trip Vault sync contract:
 * - Processes only QUEUED events whose nextAttemptMs <= nowMs.
 * - Marks duplicates (HTTP 409 / DUPLICATE_IDEMPOTENCY_KEY) as SYNCED idempotently.
 * - Applies exponential backoff with full jitter on transient failures; DEAD_LETTER after maxRetries.
 */
object TripSyncEngine {
    fun flushOutbox(
        pendingEvents: List<OutboxEvent>,
        transport: TripSyncTransport,
        nowMs: Long,
        correlationId: String,
        maxRetries: Int = 5,
    ): SyncCycleReport {
        var synced = 0
        var retried = 0
        var deadLetter = 0
        val updated = mutableListOf<OutboxEvent>()

        for (evt in pendingEvents) {
            if (evt.state != OutboxState.QUEUED || evt.nextAttemptMs > nowMs) {
                updated += evt
                continue
            }
            when (val res = transport.pushEvent(evt, correlationId)) {
                SyncPushResult.Synced, SyncPushResult.DuplicateAccepted -> {
                    synced++
                    updated += evt.copy(state = OutboxState.SYNCED)
                }
                is SyncPushResult.TransientFailure -> {
                    val next = evt.scheduleRetry(nowMs, maxRetries)
                    if (next.state == OutboxState.DEAD_LETTER) deadLetter++ else retried++
                    updated += next
                }
                is SyncPushResult.PermanentFailure -> {
                    deadLetter++
                    updated += evt.copy(state = OutboxState.DEAD_LETTER, retryCount = evt.retryCount + 1)
                }
            }
        }

        return SyncCycleReport(synced, retried, deadLetter, updated)
    }
}
