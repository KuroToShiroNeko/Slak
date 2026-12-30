package `in`.slak.core.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `MoneyCodec parses decimals without IEEE-754 drift and rejects invalid input`() {
        assertEquals(1999L, MoneyCodec.parseRupeesToPaise("19.99"))
        assertEquals(1015L, MoneyCodec.parseRupeesToPaise("10.15"))
        assertEquals(125_050L, MoneyCodec.parseRupeesToPaise("₹1,250.50"))
        assertEquals(0L, MoneyCodec.parseRupeesToPaise("0", allowZero = true))
        assertNull(MoneyCodec.parseRupeesToPaise("0", allowZero = false))
        assertNull(MoneyCodec.parseRupeesToPaise("-100"))
        assertNull(MoneyCodec.parseRupeesToPaise("10.123"))
        assertNull(MoneyCodec.parseRupeesToPaise("99999999999999999999"))
        assertEquals("50000.50", MoneyCodec.paiseToPlainInput(5_000_050L))
        assertEquals("500", MoneyCodec.paiseToPlainInput(50_000L))
        assertEquals("₹1,23,456.78", MoneyCodec.formatInr(12_345_678L))
        assertEquals("−₹1,200", MoneyCodec.formatInr(-120_000L))
        assertEquals("+₹300.50", MoneyCodec.formatInr(30_050L, showPlus = true))
    }

    @Test
    fun `BackupCrypto defaults to 600k iterations, supports legacy 120k, blocks downgrade, and zeroes CharArray`() {
        assertEquals(600_000, BackupCrypto.DEFAULT_ITERATIONS)
        val pass = "CorrectHorseBattery9!".toCharArray()
        val blob = BackupCrypto.encrypt("{\"ok\":true}", pass, iterations = 120_000)
        assertTrue(pass.all { it == '\u0000' })

        val readPass = "CorrectHorseBattery9!".toCharArray()
        assertEquals("{\"ok\":true}", BackupCrypto.decrypt(blob, readPass))
        assertTrue(readPass.all { it == '\u0000' })

        var rejectedDowngrade = false
        try {
            BackupCrypto.encrypt("{\"ok\":true}", "ValidPass123!".toCharArray(), iterations = 10_000)
        } catch (_: IllegalArgumentException) {
            rejectedDowngrade = true
        }
        assertTrue(rejectedDowngrade)
    }
}
