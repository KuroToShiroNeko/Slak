package `in`.slak.feature.capture

import `in`.slak.core.ledger.Paise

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
 */
object ExpenseNlpParser {
    private val amountRegex = Regex("(?:₹|rs\\.?|inr)?\\s*(\\d+(?:,\\d+)*(?:\\.\\d{1,2})?)", RegexOption.IGNORE_CASE)
    private val splitWordRegex = Regex("\\bsplit\\b", RegexOption.IGNORE_CASE)
    private val stopWords = setOf("split", "with", "between", "for", "at", "by", "and", "paid", "on", "rs", "inr")

    private val defaultKeywords = listOf(
        "Food & dining" to listOf("dinner", "lunch", "breakfast", "chai", "coffee", "food", "pizza", "swiggy", "zomato", "cafe", "meal", "snacks", "burger", "biryani"),
        "Transport" to listOf("uber", "ola", "rapido", "cab", "auto", "metro", "bus", "train", "fuel", "petrol", "flight", "toll"),
        "Groceries" to listOf("grocery", "groceries", "milk", "blinkit", "zepto", "instamart", "mart", "veggies", "fruit"),
        "Bills & rent" to listOf("rent", "wifi", "electricity", "bill", "water", "gas", "recharge", "broadband", "maid"),
        "Entertainment" to listOf("movie", "concert", "game", "netflix", "spotify", "trip", "ticket", "club"),
        "Shopping" to listOf("shirt", "shoes", "amazon", "flipkart", "myntra", "shopping", "laptop", "book"),
    )

    fun parse(rawText: String, customRules: List<AutoRule> = emptyList()): Result<ParsedExpense> {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an amount and description, e.g. 450 lunch split friend1 friend2."))
        }
        val match = amountRegex.find(cleaned)
            ?: return Result.failure(IllegalArgumentException("Include a positive amount (for example 450)."))

        val numeric = match.groupValues[1].replace(",", "")
        val parts = numeric.split(".")
        val rupees = parts[0].toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Amount is too large."))
        val paisePart = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: 0L else 0L
        val totalPaise = Math.addExact(Math.multiplyExact(rupees, 100L), paisePart)
        if (totalPaise <= 0L) {
            return Result.failure(IllegalArgumentException("Amount must be greater than ₹0."))
        }

        val afterAmount = cleaned.removeRange(match.range).trim()
        val splitMatch = splitWordRegex.find(afterAmount)
        var description: String
        val participants = mutableListOf<String>()

        if (splitMatch != null) {
            description = afterAmount.substring(0, splitMatch.range.first).trim()
            val tail = afterAmount.substring(splitMatch.range.last + 1)
            val seen = mutableSetOf<String>()
            for (token in tail.split(Regex("[\\s,]+"))) {
                val trimmed = token.trim().take(24)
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
        val category = matchedRule?.category?.take(40)
            ?: defaultKeywords.firstOrNull { (_, words) ->
                words.any { w -> Regex("\\b$w\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) }
            }?.first
            ?: "Other"

        return Result.success(ParsedExpense(Paise(totalPaise), description, category, participants.take(20)))
    }
}
