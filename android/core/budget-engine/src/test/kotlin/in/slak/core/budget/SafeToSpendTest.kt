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
    }
}
