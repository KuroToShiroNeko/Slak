package `in`.slak.feature.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripsTest {
    @Test
    fun `outbox moves to DEAD_LETTER after max retries`() {
        var evt = OutboxEvent("e1", "idem_trip_1", "vault1", "SPLIT_CREATED", "{}")
        repeat(5) { evt = evt.scheduleRetry(1_000L, maxRetries = 5) }
        assertEquals(OutboxState.QUEUED, evt.state)
        evt = evt.scheduleRetry(1_000L, maxRetries = 5)
        assertEquals(OutboxState.DEAD_LETTER, evt.state)
    }

    @Test
    fun `guest link encodes without throwing`() {
        val token = GuestLinkCodec.encode(
            GuestLinkPayload(
                vaultLabel = "Weekend Trip",
                payeeName = "Alice",
                payeeUpi = "alice@okaxis",
                expiresAtMs = 9_999_999_999_999L,
                balances = listOf(GuestTransfer("Bob", "Alice", 50_000L)),
            )
        )
        assertTrue(token.isNotBlank())
    }
}
