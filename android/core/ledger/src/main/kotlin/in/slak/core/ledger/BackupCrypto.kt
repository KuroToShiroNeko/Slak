package `in`.slak.core.ledger

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge encrypted backup codec (AES-256-GCM + PBKDF2-HMAC-SHA256).
 *
 * Wire format (version 1, binary):
 *   [4 bytes magic "SLKB"]
 *   [1 byte  version = 0x01]
 *   [4 bytes PBKDF2 iterations big-endian]
 *   [16 bytes random salt]
 *   [12 bytes random GCM nonce]
 *   [N bytes AES-256-GCM ciphertext + 16-byte authentication tag]
 *
 * Also computes a SHA-256 hex manifest hash for integrity verification prior to restore.
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'L'.code.toByte(), 'K'.code.toByte(), 'B'.code.toByte())
    private const val VERSION: Byte = 0x01
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val HEADER_BYTES = 4 + 1 + 4 + SALT_BYTES + NONCE_BYTES
    const val DEFAULT_ITERATIONS = 120_000
    const val MIN_PASSPHRASE_LENGTH = 8

    private val secureRandom = SecureRandom()

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encrypt(plaintextUtf8: String, passphrase: String, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters."
        }
        require(iterations in 10_000..1_000_000) { "Invalid PBKDF2 iteration count." }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val nonce = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase.toCharArray(), salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(headerBytes(iterations, salt, nonce))
        val ciphertext = cipher.doFinal(plaintextUtf8.toByteArray(Charsets.UTF_8))

        val out = ByteBuffer.allocate(HEADER_BYTES + ciphertext.size)
        out.put(headerBytes(iterations, salt, nonce))
        out.put(ciphertext)
        return out.array()
    }

    fun decrypt(blob: ByteArray, passphrase: String): String {
        require(blob.size > HEADER_BYTES + 16) { "Backup file is truncated or corrupted." }
        val buf = ByteBuffer.wrap(blob)
        val magic = ByteArray(4).also { buf.get(it) }
        require(magic.contentEquals(MAGIC)) { "Not a valid Slak encrypted backup file." }
        val version = buf.get()
        require(version == VERSION) { "Unsupported backup format version: $version." }
        val iterations = buf.int
        require(iterations in 10_000..1_000_000) { "Backup metadata corrupted (invalid KDF iterations)." }

        val salt = ByteArray(SALT_BYTES).also { buf.get(it) }
        val nonce = ByteArray(NONCE_BYTES).also { buf.get(it) }
        val ciphertext = ByteArray(buf.remaining()).also { buf.get(it) }
        val key = deriveKey(passphrase.toCharArray(), salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(headerBytes(iterations, salt, nonce))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    fun encryptToBase64(plaintextUtf8: String, passphrase: String): String =
        Base64.getEncoder().encodeToString(encrypt(plaintextUtf8, passphrase))

    fun decryptFromBase64(encoded: String, passphrase: String): String =
        decrypt(Base64.getDecoder().decode(encoded.trim()), passphrase)

    private fun headerBytes(iterations: Int, salt: ByteArray, nonce: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_BYTES)
        buf.put(MAGIC)
        buf.put(VERSION)
        buf.putInt(iterations)
        buf.put(salt)
        buf.put(nonce)
        return buf.array()
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
            passphrase.fill('\u0000')
        }
    }
}
