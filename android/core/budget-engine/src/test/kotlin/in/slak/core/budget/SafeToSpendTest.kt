package `in`.slak.core.budget

import `in`.slak.core.ledger.Paise
import org.junit.Assert.assertEquals
import org.junit.Test

class SafeToSpendTest {
    @Test
    fun `calculates steady, zero-day, and overspend states`() {
        val steady = SafeToSpendCalculator.calculate(
            income = Paise(5_000_000L),
            fixedBills = Paise(2_000_000L),
            savingsGoal = Paise(1_000_000L),
            spentToDate = Paise(160_000L),
            remainingDays = 14,
        )
        assertEquals(BudgetStatus.STEADY, steady.status)
        assertEquals(1_840_000L / 14L, steady.dailySafe.value)

        val over = SafeToSpendCalculator.calculate(
            income = Paise(100_000L),
            fixedBills = Paise(80_000L),
            savingsGoal = Paise(20_000L),
            spentToDate = Paise(10_000L),
            remainingDays = 5,
        )
        assertEquals(BudgetStatus.OVER_BUDGET, over.status)
        assertEquals(0L, over.dailySafe.value)

        val zeroDays = SafeToSpendCalculator.calculate(
            income = Paise(100_000L),
            fixedBills = Paise.ZERO,
            savingsGoal = Paise.ZERO,
            spentToDate = Paise(50_000L),
            remainingDays = 0,
        )
        assertEquals(1, zeroDays.effectiveDays)
        assertEquals(50_000L, zeroDays.dailySafe.value)

        val exactZero = SafeToSpendCalculator.calculate(
            income = Paise(50_000L),
            fixedBills = Paise(30_000L),
            savingsGoal = Paise(20_000L),
            spentToDate = Paise.ZERO,
            remainingDays = 10,
        )
        assertEquals(BudgetStatus.EXACT_ZERO, exactZero.status)

        val extreme = SafeToSpendCalculator.calculate(
            income = Paise(Long.MAX_VALUE),
            fixedBills = Paise.ZERO,
            savingsGoal = Paise.ZERO,
            spentToDate = Paise.ZERO,
            remainingDays = 1,
        )
        assertEquals(BudgetStatus.STEADY, extreme.status)
        assertEquals(Long.MAX_VALUE, extreme.dailySafe.value)

        val extremeUnderflow = SafeToSpendCalculator.calculate(
            income = Paise.ZERO,
            fixedBills = Paise(Long.MAX_VALUE),
            savingsGoal = Paise(Long.MAX_VALUE),
            spentToDate = Paise(100L),
            remainingDays = 10,
        )
        assertEquals(BudgetStatus.OVER_BUDGET, extremeUnderflow.status)
        assertEquals(0L, extremeUnderflow.dailySafe.value)
    }
}
