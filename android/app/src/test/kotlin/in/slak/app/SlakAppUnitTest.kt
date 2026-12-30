package `in`.slak.app

import `in`.slak.core.ledger.BackupCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import javax.crypto.AEADBadTagException

class SlakAppUnitTest {
    @Test
    fun `csvCell neutralizes spreadsheet formula injection and escapes quotes`() {
        assertEquals("\"'=SUM(A1:A2)\"", SlakStateHolder.csvCell("=SUM(A1:A2)"))
        assertEquals("\"'+1234\"", SlakStateHolder.csvCell("+1234"))
        assertEquals("\"'-cmd\"", SlakStateHolder.csvCell("-cmd"))
        assertEquals("\"'@HYPERLINK()\"", SlakStateHolder.csvCell("@HYPERLINK()"))
        assertEquals("\"'\tcalc\"", SlakStateHolder.csvCell("\tcalc"))
        assertEquals("\"Café \"\"Goa\"\"\"", SlakStateHolder.csvCell("Café \"Goa\""))
        assertEquals("\"Line1 Line2\"", SlakStateHolder.csvCell("Line1\r\nLine2"))
        assertEquals("\"Swiggy Dinner\"", SlakStateHolder.csvCell("Swiggy Dinner"))
    }

    @Test
    fun `BackupCrypto encrypts and decrypts snapshots with AES-256-GCM integrity`() {
        val sample = """{"schemaVersion":3,"profile":{"name":"Test"},"entries":[{"id":"je_1","amount":120050}]}"""
        val pass = "CorrectHorseBatteryStaple!"
        val blob1 = BackupCrypto.encrypt(sample, pass, iterations = BackupCrypto.MIN_ALLOWED_ITERATIONS)
        val blob2 = BackupCrypto.encrypt(sample, pass, iterations = BackupCrypto.MIN_ALLOWED_ITERATIONS)

        // Fresh random salt + nonce guarantees distinct ciphertext each export
        assertFalse(blob1.contentEquals(blob2))
        assertEquals(sample, BackupCrypto.decrypt(blob1, pass))
        assertEquals(64, BackupCrypto.sha256Hex(blob1).length)
        assertNotEquals(BackupCrypto.sha256Hex(blob1), BackupCrypto.sha256Hex(blob2))
    }

    @Test(expected = AEADBadTagException::class)
    fun `BackupCrypto rejects wrong passphrase`() {
        val blob = BackupCrypto.encrypt("""{"schemaVersion":3}""", "right-pass-123", iterations = BackupCrypto.MIN_ALLOWED_ITERATIONS)
        BackupCrypto.decrypt(blob, "wrong-pass-456")
    }

    @Test(expected = AEADBadTagException::class)
    fun `BackupCrypto rejects tampered ciphertext byte`() {
        val blob = BackupCrypto.encrypt("""{"schemaVersion":3}""", "right-pass-123", iterations = BackupCrypto.MIN_ALLOWED_ITERATIONS)
        blob[blob.lastIndex] = (blob[blob.lastIndex].toInt() xor 0xFF).toByte()
        BackupCrypto.decrypt(blob, "right-pass-123")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `BackupCrypto rejects short passphrase`() {
        BackupCrypto.encrypt("{}", "short")
    }
}
