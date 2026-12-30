package `in`.slak.feature.capture

import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.ledger.Paise
import java.text.Normalizer

data class AutoRule(val id: String, val keyword: String, val category: String)

data class ParsedExpense(
    val amount: Paise,
    val description: String,
    val category: String,
    val participants: List<String>,
)

/**
 * Pure Kotlin NLP quick-entry parser.
 * Example: "1200 dinner split friend1 friend2"
 * Respects user-defined IF-THEN merchant auto-rules with highest priority.
 * Enforces an upfront length cap (RES-01) and NFKC/control-char scrubbing (AUTH-05).
 */
object ExpenseNlpParser {
    private const val MAX_INPUT_CHARS = 500
    private val amountRegex = Regex("(?:₹|rs\\.?|inr)?\\s*(\\d+(?:,\\d+)*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
    private val splitWordRegex = Regex("\\bsplit\\b", RegexOption.IGNORE_CASE)
    private val invisibleCharsRegex = Regex("[\\p{Cf}\\p{Cc}]")
    private val stopWords = setOf("split", "with", "between", "for", "at", "by", "and", "paid", "on", "rs", "inr")

    private val defaultKeywordRules: List<Pair<String, List<Regex>>> = listOf(
        "Food & dining" to listOf("dinner", "lunch", "breakfast", "chai", "coffee", "food", "pizza", "swiggy", "zomato", "cafe", "meal", "snacks", "burger", "biryani"),
        "Transport" to listOf("uber", "ola", "rapido", "cab", "auto", "metro", "bus", "train", "fuel", "petrol", "flight", "toll"),
        "Groceries" to listOf("grocery", "groceries", "milk", "blinkit", "zepto", "instamart", "mart", "veggies", "fruit"),
        "Bills & rent" to listOf("rent", "wifi", "electricity", "bill", "water", "gas", "recharge", "broadband", "maid"),
        "Entertainment" to listOf("movie", "concert", "game", "netflix", "spotify", "trip", "ticket", "club"),
        "Shopping" to listOf("shirt", "shoes", "amazon", "flipkart", "myntra", "shopping", "laptop", "book"),
    ).map { (cat, words) -> cat to words.map { w -> Regex("\\b$w\\b", RegexOption.IGNORE_CASE) } }

    fun sanitizeUnicode(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace(invisibleCharsRegex, "")
            .trim()

    fun parse(rawText: String, customRules: List<AutoRule> = emptyList()): Result<ParsedExpense> {
        val cleaned = sanitizeUnicode(rawText.take(MAX_INPUT_CHARS))
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an amount and description, e.g. 450 lunch split friend1 friend2."))
        }
        val match = amountRegex.find(cleaned)
            ?: return Result.failure(IllegalArgumentException("Include a positive amount (for example 450)."))
        if (match.range.first > 0 && cleaned[match.range.first - 1] == '-') {
            return Result.failure(IllegalArgumentException("Enter a positive amount (use Refund to reverse an entry)."))
        }

        val totalPaise = MoneyCodec.parseRupeesToPaise(match.groupValues[1], allowZero = false)
            ?: return Result.failure(IllegalArgumentException("Enter a valid positive amount (up to 2 decimal places)."))

        val afterAmount = cleaned.removeRange(match.range).trim()
        val splitMatch = splitWordRegex.find(afterAmount)
        var description: String
        val participants = mutableListOf<String>()

        if (splitMatch != null) {
            description = afterAmount.substring(0, splitMatch.range.first).trim()
            val tail = afterAmount.substring(splitMatch.range.last + 1)
            val seen = mutableSetOf<String>()
            for (token in tail.split(Regex("[\\s,]+"))) {
                val trimmed = sanitizeUnicode(token).take(24)
                val key = trimmed.lowercase()
                if (trimmed.isNotEmpty() && key !in stopWords && seen.add(key)) {
                    participants += trimmed.replaceFirstChar { it.uppercaseChar() }
                }
            }
        } else {
            description = afterAmount
        }

        description = description.replace(Regex("\\s+"), " ").trim().ifEmpty {
            if (participants.isNotEmpty()) "Shared expense" else "Personal expense"
        }.take(80)

        val lower = "$description $cleaned".lowercase()
        val matchedRule = customRules.firstOrNull { it.keyword.isNotBlank() && lower.contains(it.keyword.lowercase()) }
        val category = matchedRule?.category?.let { sanitizeUnicode(it).take(40) }
            ?: defaultKeywordRules.firstOrNull { (_, regexes) ->
                regexes.any { rx -> rx.containsMatchIn(lower) }
            }?.first
            ?: "Other"

        return Result.success(ParsedExpense(Paise(totalPaise), description, category, participants.take(20)))
    }
}
