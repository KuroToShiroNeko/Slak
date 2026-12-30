package `in`.slak.core.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    @Test
    fun `split expense entry balances debits and credits exactly`() {
        val entry = JournalEntry(
            id = "je_1",
            idempotencyKey = "idem_0001",
            entryKind = EntryKind.SPLIT_EXPENSE,
            merchantDisplay = "Dinner",
            occurredAtMs = 1_767_110_400_000L,
            lines = listOf(
                JournalLine("exp:Food", debit = Paise(75_000L)),
                JournalLine("recv:Friends", debit = Paise(225_000L)),
                JournalLine("asset:Bank", credit = Paise(300_000L)),
            ),
        )
        assertEquals(300_000L, entry.totalPaise)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `imbalanced journal entry throws`() {
        JournalEntry(
            id = "je_bad",
            idempotencyKey = "idem_0002",
            entryKind = EntryKind.EXPENSE,
            merchantDisplay = "Bad",
            occurredAtMs = 1_000L,
            lines = listOf(
                JournalLine("exp:Food", debit = Paise(1_000L)),
                JournalLine("asset:Bank", credit = Paise(999L)),
            ),
        )
    }

    @Test
    fun `compensating refund reverses original lines cleanly`() {
        val orig = JournalEntry(
            id = "je_orig",
            idempotencyKey = "idem_orig_1",
            entryKind = EntryKind.EXPENSE,
            merchantDisplay = "Cafe",
            occurredAtMs = 1_000L,
            lines = listOf(
                JournalLine("exp:Food", debit = Paise(50_000L)),
                JournalLine("asset:Bank", credit = Paise(50_000L)),
            ),
        )
        val refund = orig.toCompensatingRefund("je_ref", "idem_ref_1", 2_000L)
        assertEquals("je_orig", refund.reversesEntryId)
        val net = mutableMapOf<String, Long>()
        (orig.lines + refund.lines).forEach { l ->
            net[l.accountId] = (net[l.accountId] ?: 0L) + l.debit.value - l.credit.value
        }
        net.values.forEach { assertEquals(0L, it) }
    }

    @Test
    fun `60-second deduplication enforces boundary accurately`() {
        val existing = listOf(AlertFingerprint(18_000L, 1_000L))
        assertTrue(NotificationDeduplicator.isDuplicate(existing, AlertFingerprint(18_000L, 1_060L)))
        assertFalse(NotificationDeduplicator.isDuplicate(existing, AlertFingerprint(18_000L, 1_061L)))
        assertFalse(NotificationDeduplicator.isDuplicate(existing, AlertFingerprint(18_500L, 1_010L)))
    }
}
