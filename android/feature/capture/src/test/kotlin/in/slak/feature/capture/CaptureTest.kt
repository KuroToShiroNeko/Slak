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
    fun `rejects missing, zero, negative, or overflow amounts`() {
        assertTrue(ExpenseNlpParser.parse("coffee no amount").isFailure)
        assertTrue(ExpenseNlpParser.parse("0 free").isFailure)
        assertTrue(ExpenseNlpParser.parse("-500 dinner").isFailure)
        assertTrue(ExpenseNlpParser.parse("999999999999999999999 coffee").isFailure)
    }

    @Test
    fun `parses UPI debit notification alert and handles overflow safely`() {
        val alert = UpiNotificationParser.parse("Paid Rs.180.50 to Chai Point via UPI", "com.phonepe.app")
        assertEquals(18_050L, alert?.amount?.value)
        assertEquals("Chai Point", alert?.merchant)
        assertEquals(null, UpiNotificationParser.parse("Paid Rs.99999999999999999999 to Test", "com.phonepe.app"))
    }

    @Test
    fun `strips invisible Unicode chars, NFKC-normalizes duplicates, and caps oversized inputs`() {
        val res = ExpenseNlpParser.parse("500 lunch split Alice \uFF21lice\u200B Bob\u202E").getOrThrow()
        assertEquals(listOf("Alice", "Bob"), res.participants)
        val oversized = "x".repeat(600) + " 500 lunch"
        assertTrue(ExpenseNlpParser.parse(oversized).isFailure)
    }
}
