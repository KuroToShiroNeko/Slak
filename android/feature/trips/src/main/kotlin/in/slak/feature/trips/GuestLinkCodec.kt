package `in`.slak.feature.trips

import java.text.Normalizer
import java.util.Base64

data class GuestTransfer(val from: String, val to: String, val amountPaise: Long)

data class GuestLinkPayload(
    val vaultLabel: String,
    val payeeName: String,
    val payeeUpi: String,
    val expiresAtMs: Long,
    val balances: List<GuestTransfer>,
)

/**
 * Encodes ONLY minimal settlement balances into a zero-server read-only guest link hash.
 * Zero personal income, budget, savings goals, or unrelated ledger rows are ever included.
 * Strict NFKC normalization + control/invisible-char scrubbing (AUTH-05) + JSON escaping.
 */
object GuestLinkCodec {
    private val invisibleCharsRegex = Regex("[\\p{Cf}\\p{Cc}]")

    private fun jsonEscape(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace(invisibleCharsRegex, "")
            .trim()
        val sb = StringBuilder(normalized.length + 8)
        for (ch in normalized) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b', '\n', '\r', '\t' -> sb.append(' ')
                else -> if (ch.code < 0x20) sb.append(' ') else sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun encode(payload: GuestLinkPayload): String {
        val items = payload.balances
            .filter { it.from.isNotBlank() && it.to.isNotBlank() && it.amountPaise > 0L }
            .take(30)
            .joinToString(",") {
                """{"f":"${jsonEscape(it.from.trim().take(40))}","t":"${jsonEscape(it.to.trim().take(40))}","a":${it.amountPaise}}"""
            }
        val json = """{"v":1,"l":"${jsonEscape(payload.vaultLabel.trim().take(60))}","p":"${jsonEscape(payload.payeeName.trim().take(40))}","u":"${jsonEscape(payload.payeeUpi.trim().take(80))}","e":${payload.expiresAtMs},"b":[$items]}"""
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
    }
}
