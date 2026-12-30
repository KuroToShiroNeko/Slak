package `in`.slak.feature.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureTest {
    @Test
    fun `parses natural language split and honors custom auto-rules`() {
        val res = ExpenseNlpParser.parse(
            "1200 canteen dinner split alice bob alice",
            listOf(AutoRule("r1", "canteen", "Campus Meals")),
        ).getOrThrow()
        assertEquals(120_000L, res.amount.value)
        assertEquals("Campus Meals", res.category)
        assertEquals(listOf("Alice", "Bob"), res.participants)
    }

    @Test
    fun `rejects missing or zero amount`() {
        assertTrue(ExpenseNlpParser.parse("coffee no amount").isFailure)
        assertTrue(ExpenseNlpParser.parse("0 free").isFailure)
    }

    @Test
    fun `parses UPI debit notification alert`() {
        val alert = UpiNotificationParser.parse("Paid Rs.180.50 to Chai Point via UPI", "com.phonepe.app")
        assertEquals(18_050L, alert?.amount?.value)
        assertEquals("Chai Point", alert?.merchant)
    }
}
