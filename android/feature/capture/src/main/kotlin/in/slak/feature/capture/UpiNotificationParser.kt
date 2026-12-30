package `in`.slak.feature.capture

import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.ledger.Paise

data class ParsedUpiAlert(
    val amount: Paise,
    val merchant: String,
    val sourcePackage: String,
)

/**
 * Pure on-device regex parser for opt-in NotificationListenerService alerts.
 * Strictly zero READ_SMS permission and zero raw notification text logging.
 * Caps input length upfront before regex evaluation (RES-01).
 */
object UpiNotificationParser {
    private const val MAX_ALERT_CHARS = 1024
    private const val MAX_PACKAGE_CHARS = 128

    private val debitAmountRegex = Regex(
        "(?:debited|paid|sent|spent)\\s+(?:by\\s+|for\\s+)?(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
        RegexOption.IGNORE_CASE,
    )
    private val merchantRegex = Regex(
        "(?:to|at)\\s+([A-Za-z0-9][A-Za-z0-9 .&'_-]{1,40}?)(?=\\s+(?:via|on|using|from|ref|txn|utr)\\b|[.,;]|$)",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, sourcePackage: String): ParsedUpiAlert? {
        val bounded = ExpenseNlpParser.sanitizeUnicode(text.take(MAX_ALERT_CHARS))
        val safePkg = sourcePackage.take(MAX_PACKAGE_CHARS)
        val amountMatch = debitAmountRegex.find(bounded) ?: return null
        val total = MoneyCodec.parseRupeesToPaise(amountMatch.groupValues[1], allowZero = false) ?: return null

        val merchant = merchantRegex.find(bounded)
            ?.groupValues?.getOrNull(1)
            ?.let { ExpenseNlpParser.sanitizeUnicode(it) }
            ?.take(48)
            ?.ifBlank { "UPI payment" }
            ?: "UPI payment"
        return ParsedUpiAlert(Paise(total), merchant, safePkg)
    }
}
