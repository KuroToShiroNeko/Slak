package `in`.slak.feature.capture

import `in`.slak.core.ledger.Paise

data class ParsedUpiAlert(
    val amount: Paise,
    val merchant: String,
    val sourcePackage: String,
)

/**
 * Pure on-device regex parser for opt-in NotificationListenerService alerts.
 * Strictly zero READ_SMS permission and zero raw notification text logging.
 */
object UpiNotificationParser {
    private val debitAmountRegex = Regex(
        "(?:debited|paid|sent|spent)\\s+(?:by\\s+|for\\s+)?(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE,
    )
    private val merchantRegex = Regex(
        "(?:to|at)\\s+([A-Za-z0-9][A-Za-z0-9 .&'_-]{1,40}?)(?=\\s+(?:via|on|using|from|ref|txn|utr)\\b|[.,;]|$)",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, sourcePackage: String): ParsedUpiAlert? {
        val amountMatch = debitAmountRegex.find(text) ?: return null
        val cleaned = amountMatch.groupValues[1].replace(",", "")
        val parts = cleaned.split(".")
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: return null else 0L
        val total = rupees * 100L + paise
        if (total <= 0L) return null

        val merchant = merchantRegex.find(text)
            ?.groupValues?.getOrNull(1)
            ?.trim()
            ?.take(48)
            ?: "UPI payment"
        return ParsedUpiAlert(Paise(total), merchant, sourcePackage)
    }
}
