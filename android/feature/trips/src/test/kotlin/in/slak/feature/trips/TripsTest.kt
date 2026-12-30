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
}
