package `in`.slak.core.budget

import `in`.slak.core.ledger.Paise
import java.math.BigInteger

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
        val poolBig = BigInteger.valueOf(income.value)
            .subtract(BigInteger.valueOf(fixedBills.value))
            .subtract(BigInteger.valueOf(savingsGoal.value))
            .subtract(BigInteger.valueOf(spentToDate.value))
        val minLong = BigInteger.valueOf(Long.MIN_VALUE)
        val maxLong = BigInteger.valueOf(Long.MAX_VALUE)
        val pool = poolBig.coerceIn(minLong, maxLong).toLong()
        val days = maxOf(1, remainingDays)
        val daily = if (poolBig <= BigInteger.ZERO) {
            Paise.ZERO
        } else {
            Paise(poolBig.divide(BigInteger.valueOf(days.toLong())).coerceAtMost(maxLong).toLong())
        }
        val status = when {
            poolBig < BigInteger.ZERO -> BudgetStatus.OVER_BUDGET
            poolBig == BigInteger.ZERO -> BudgetStatus.EXACT_ZERO
            else -> BudgetStatus.STEADY
        }
        return SafeToSpendResult(pool, daily, days, status)
    }
}
