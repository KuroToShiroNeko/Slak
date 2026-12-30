package `in`.slak.core.budget

import `in`.slak.core.ledger.Paise

enum class BudgetStatus { STEADY, EXACT_ZERO, OVER_BUDGET }

data class SafeToSpendResult(
    val poolPaise: Long,
    val dailySafe: Paise,
    val effectiveDays: Int,
    val status: BudgetStatus,
)

object SafeToSpendCalculator {
    fun calculate(
        income: Paise,
        fixedBills: Paise,
        savingsGoal: Paise,
        spentToDate: Paise,
        remainingDays: Int,
    ): SafeToSpendResult {
        require(remainingDays >= 0) { "INVALID_DAYS: must be >= 0" }
        val pool = income.value - fixedBills.value - savingsGoal.value - spentToDate.value
        val days = maxOf(1, remainingDays)
        val daily = if (pool <= 0L) Paise.ZERO else Paise(pool / days)
        val status = when {
            pool < 0L -> BudgetStatus.OVER_BUDGET
            pool == 0L -> BudgetStatus.EXACT_ZERO
            else -> BudgetStatus.STEADY
        }
        return SafeToSpendResult(pool, daily, days, status)
    }
}
