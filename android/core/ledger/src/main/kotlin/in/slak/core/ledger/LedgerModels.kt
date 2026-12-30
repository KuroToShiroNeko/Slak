package `in`.slak.core.ledger

import kotlin.math.abs

/**
 * Value class wrapping integer minor units (paise/cents).
 * Guarantees zero floating-point drift across the entire Slak ledger.
 */
@JvmInline
value class Paise(val value: Long) {
    init {
        require(value >= 0L) { "INVALID_AMOUNT: Paise must be non-negative (got $value)" }
    }

    operator fun plus(other: Paise): Paise = Paise(Math.addExact(value, other.value))
    operator fun minus(other: Paise): Paise {
        require(value >= other.value) { "INVALID_AMOUNT: negative subtraction result" }
        return Paise(value - other.value)
    }

    companion object {
        val ZERO = Paise(0L)
    }
}

enum class EntryKind {
    EXPENSE,
    INCOME,
    INTERNAL_TRANSFER,
    SPLIT_EXPENSE,
    SETTLEMENT,
    COMPENSATING_REFUND,
}

data class JournalLine(
    val accountId: String,
    val debit: Paise = Paise.ZERO,
    val credit: Paise = Paise.ZERO,
) {
    init {
        require(accountId.isNotBlank()) { "accountId must not be blank" }
        require((debit.value > 0L) xor (credit.value > 0L)) {
            "LEDGER_IMBALANCE: line must carry strictly one of debit or credit > 0"
        }
    }
}

data class JournalEntry(
    val id: String,
    val idempotencyKey: String,
    val entryKind: EntryKind,
    val merchantDisplay: String,
    val occurredAtMs: Long,
    val lines: List<JournalLine>,
    val reversesEntryId: String? = null,
) {
    init {
        require(idempotencyKey.trim().length >= 8) {
            "INVALID_IDEMPOTENCY_KEY: must be >= 8 chars"
        }
        require(lines.size >= 2) { "LEDGER_IMBALANCE: requires at least 2 lines" }
        val totalDebit = lines.fold(0L) { acc, l -> Math.addExact(acc, l.debit.value) }
        val totalCredit = lines.fold(0L) { acc, l -> Math.addExact(acc, l.credit.value) }
        require(totalDebit == totalCredit && totalDebit > 0L) {
            "LEDGER_IMBALANCE: SUM(debits)=$totalDebit != SUM(credits)=$totalCredit"
        }
    }

    val totalPaise: Long get() = lines.sumOf { it.debit.value }

    fun toCompensatingRefund(id: String, idempotencyKey: String, occurredAtMs: Long): JournalEntry =
        JournalEntry(
            id = id,
            idempotencyKey = idempotencyKey,
            entryKind = EntryKind.COMPENSATING_REFUND,
            merchantDisplay = "Refund: $merchantDisplay",
            occurredAtMs = occurredAtMs,
            reversesEntryId = this.id,
            lines = lines.map { JournalLine(it.accountId, debit = it.credit, credit = it.debit) },
        )
}

data class AlertFingerprint(val amountPaise: Long, val eventEpochSeconds: Long)

/**
 * 60-second UPI/Bank double-alert deduplication engine.
 */
object NotificationDeduplicator {
    fun isDuplicate(
        existing: List<AlertFingerprint>,
        candidate: AlertFingerprint,
        windowSeconds: Long = 60L,
    ): Boolean {
        require(candidate.amountPaise > 0L) { "INVALID_AMOUNT" }
        return existing.any {
            it.amountPaise == candidate.amountPaise &&
                abs(it.eventEpochSeconds - candidate.eventEpochSeconds) <= windowSeconds
        }
    }
}
