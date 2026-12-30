package `in`.slak.core.split

import `in`.slak.core.ledger.Paise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitEngineTest {
    @Test
    fun `equal split distributes remainder paise deterministically`() {
        val shares = SplitEngine.splitEqual(Paise(10_000L), listOf("u1", "u2", "u3"))
        assertEquals(listOf(3334L, 3333L, 3333L), shares.map { it.share.value })
        assertEquals(10_000L, shares.sumOf { it.share.value })
    }

    @Test
    fun `simplifyDebts minimizes cash flow accurately`() {
        val transfers = SplitEngine.simplifyDebts(
            mapOf("rohan" to 90_000L, "a" to -30_000L, "b" to -30_000L, "c" to -30_000L)
        )
        assertEquals(3, transfers.size)
        assertEquals(90_000L, transfers.sumOf { it.amount.value })
    }

    @Test
    fun `buildUpiPayUri sanitizes parameters and formats paise`() {
        val uri = SplitEngine.buildUpiPayUri("rohan@okaxis", "Rohan&bad=1", Paise(30_050L), "Dinner")
        assertTrue(uri.startsWith("upi://pay?"))
        assertTrue(uri.contains("am=300.50"))
        assertTrue(uri.contains("cu=INR"))
        assertTrue(!uri.contains("&bad="))
    }
}
