package `in`.slak.core.ledger

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Exact decimal-string to integer paise parser and INR formatter.
 * Zero IEEE-754 Double arithmetic anywhere in the money path.
 */
object MoneyCodec {
    private val decimalPattern = Regex("^\\d+(?:\\.\\d{1,2})?$")

    /**
     * Parses a user-entered rupee string (e.g. "1,250.50", "₹19.99", "500") into exact Long paise.
     * Rejects negatives, > 2 decimal places, non-numeric text, and Long overflow.
     */
    fun parseRupeesToPaise(raw: String, allowZero: Boolean = false): Long? {
        val cleaned = raw.trim()
            .replace("₹", "")
            .replace(Regex("^(?:rs\\.?|inr)\\s*", RegexOption.IGNORE_CASE), "")
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty() || !decimalPattern.matches(cleaned)) return null
        return runCatching {
            val scaled = BigDecimal(cleaned)
                .movePointRight(2)
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact()
            if (allowZero) {
                if (scaled < 0L) null else scaled
            } else {
                if (scaled <= 0L) null else scaled
            }
        }.getOrNull()
    }

    /** Formats paise to an exact plain decimal string for text-field editing (e.g. 5000050 -> "50000.50"). */
    fun paiseToPlainInput(paise: Long): String {
        val absVal = if (paise == Long.MIN_VALUE) return "0" else abs(paise)
        val rupees = absVal / 100L
        val rem = absVal % 100L
        return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
    }

    /** Formats paise using Indian digit grouping (e.g. 12345678 -> "₹1,23,456.78"). */
    fun formatInr(paise: Long, showPlus: Boolean = false): String {
        val neg = paise < 0L
        val absVal = if (paise == Long.MIN_VALUE) BigDecimal.valueOf(Long.MAX_VALUE).add(BigDecimal.ONE) else BigDecimal.valueOf(abs(paise))
        val rupees = absVal.divideToIntegralValue(BigDecimal.valueOf(100)).toPlainString()
        val rem = absVal.remainder(BigDecimal.valueOf(100)).toLong()
        val grouped = groupIndian(rupees)
        val formatted = if (rem == 0L) grouped else "$grouped.${rem.toString().padStart(2, '0')}"
        return when {
            neg -> "−₹$formatted"
            showPlus && paise > 0L -> "+₹$formatted"
            else -> "₹$formatted"
        }
    }

    private fun groupIndian(digits: String): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        val head = digits.dropLast(3)
        val sb = StringBuilder()
        for (i in head.indices) {
            sb.append(head[i])
            val remaining = head.length - 1 - i
            if (remaining > 0 && remaining % 2 == 0) sb.append(',')
        }
        return "$sb,$last3"
    }
}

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
