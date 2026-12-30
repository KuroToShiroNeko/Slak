package `in`.slak.feature.trips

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
 */
object GuestLinkCodec {
    fun encode(payload: GuestLinkPayload): String {
        val esc = { s: String -> s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") }
        val items = payload.balances.take(30).filter { it.amountPaise > 0L }.joinToString(",") {
            """{"f":"${esc(it.from.take(40))}","t":"${esc(it.to.take(40))}","a":${it.amountPaise}}"""
        }
        val json = """{"v":1,"l":"${esc(payload.vaultLabel.take(60))}","p":"${esc(payload.payeeName.take(40))}","u":"${esc(payload.payeeUpi.take(80))}","e":${payload.expiresAtMs},"b":[$items]}"""
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray(Charsets.UTF_8))
    }
}
