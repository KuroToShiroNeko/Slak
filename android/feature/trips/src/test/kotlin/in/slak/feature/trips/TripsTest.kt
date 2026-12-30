package `in`.slak.feature.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TripsTest {
    @Test
    fun `outbox moves to DEAD_LETTER after max retries without shift overflow`() {
        var evt = OutboxEvent("e1", "idem_trip_1", "vault1", "SPLIT_CREATED", "{}")
        repeat(5) { evt = evt.scheduleRetry(1_000L, maxRetries = 5) }
        assertEquals(OutboxState.QUEUED, evt.state)
        evt = evt.scheduleRetry(1_000L, maxRetries = 5)
        assertEquals(OutboxState.DEAD_LETTER, evt.state)

        var highRetry = OutboxEvent("e2", "idem_trip_2", "vault1", "SPLIT_CREATED", "{}")
        repeat(70) { highRetry = highRetry.scheduleRetry(1_000L, maxRetries = 100) }
        assertEquals(OutboxState.QUEUED, highRetry.state)
        assertTrue(highRetry.nextAttemptMs in 1_000L..61_000L)
    }

    @Test
    fun `guest link escapes control characters and produces valid base64url JSON`() {
        val token = GuestLinkCodec.encode(
            GuestLinkPayload(
                vaultLabel = "Weekend\r\n\tTrip \"Goa\"\\2026",
                payeeName = "Alice\u0007",
                payeeUpi = "alice@okaxis",
                expiresAtMs = 9_999_999_999_999L,
                balances = listOf(GuestTransfer("Bob\nTest", "Alice", 50_000L)),
            )
        )
        assertTrue(token.isNotBlank())
        assertFalse(token.contains("="))
        val decodedJson = String(Base64.getUrlDecoder().decode(token), Charsets.UTF_8)
        assertTrue(decodedJson.startsWith("""{"v":1,"""))
        assertTrue(decodedJson.contains(""""a":50000"""))
        assertFalse(decodedJson.contains('\r'))
        assertFalse(decodedJson.contains('\n'))
        assertFalse(decodedJson.contains('\t'))
        assertFalse(decodedJson.contains('\u0007'))
    }

    @Test
    fun `TripSyncEngine handles synced, duplicate, transient retry, future skip, and permanent failure`() {
        val fakeTransport = object : TripSyncTransport {
            override fun pushEvent(event: OutboxEvent, correlationId: String): SyncPushResult = when (event.id) {
                "ok" -> SyncPushResult.Synced
                "dup" -> SyncPushResult.DuplicateAccepted
                "temp" -> SyncPushResult.TransientFailure("NETWORK_TIMEOUT")
                "perm" -> SyncPushResult.PermanentFailure("INVALID_EVENT")
                else -> SyncPushResult.Synced
            }

            override fun pullEvents(tripVaultId: String, cursorOccurredAtMs: Long, cursorId: String, limit: Int): SyncPullPage =
                SyncPullPage(emptyList(), null, null)
        }

        val events = listOf(
            OutboxEvent("ok", "idem_ok_001", "v1", "SPLIT_CREATED", "{}", nextAttemptMs = 0L),
            OutboxEvent("dup", "idem_dup_001", "v1", "SPLIT_CREATED", "{}", nextAttemptMs = 0L),
            OutboxEvent("temp", "idem_tmp_001", "v1", "SPLIT_CREATED", "{}", nextAttemptMs = 0L),
            OutboxEvent("perm", "idem_prm_001", "v1", "SPLIT_CREATED", "{}", nextAttemptMs = 0L),
            OutboxEvent("future", "idem_fut_001", "v1", "SPLIT_CREATED", "{}", nextAttemptMs = 99_999L),
        )
        val report = TripSyncEngine.flushOutbox(events, fakeTransport, nowMs = 1_000L, correlationId = "corr-1")
        assertEquals(2, report.syncedCount)
        assertEquals(1, report.retriedCount)
        assertEquals(1, report.deadLetterCount)
        val byId = report.updatedOutbox.associateBy { it.id }
        assertEquals(OutboxState.SYNCED, byId["ok"]?.state)
        assertEquals(OutboxState.SYNCED, byId["dup"]?.state)
        assertEquals(OutboxState.QUEUED, byId["temp"]?.state)
        assertEquals(1, byId["temp"]?.retryCount)
        assertEquals(OutboxState.DEAD_LETTER, byId["perm"]?.state)
        assertEquals(OutboxState.QUEUED, byId["future"]?.state)
        assertEquals(0, byId["future"]?.retryCount)
    }
}
