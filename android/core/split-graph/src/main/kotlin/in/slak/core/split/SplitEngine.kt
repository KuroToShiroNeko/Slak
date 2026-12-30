package `in`.slak.core.split

import `in`.slak.core.ledger.Paise
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class MemberShare(val participantId: String, val share: Paise)
data class SettlementTransfer(val from: String, val to: String, val amount: Paise)

object SplitEngine {
    private val upiVpaRegex = Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$")

    fun splitEqual(total: Paise, participantIds: List<String>): List<MemberShare> {
        require(total.value > 0L) { "INVALID_AMOUNT: total must be > 0" }
        require(participantIds.isNotEmpty()) { "SPLIT_SUM_MISMATCH: empty participants" }
        require(participantIds.toSet().size == participantIds.size) { "DUPLICATE_PARTICIPANT" }

        val n = participantIds.size.toLong()
        val base = total.value / n
        val rem = total.value % n
        return participantIds.mapIndexed { idx, id ->
            MemberShare(id, Paise(base + if (idx.toLong() < rem) 1L else 0L))
        }
    }

    fun simplifyDebts(netBalancesPaise: Map<String, Long>): List<SettlementTransfer> {
        val sum = netBalancesPaise.values.fold(0L) { acc, v -> Math.addExact(acc, v) }
        require(sum == 0L) { "SPLIT_SUM_MISMATCH: net balances must sum to 0 (got $sum)" }

        val debtors = netBalancesPaise.filterValues { it < 0L }
            .map { (id, bal) -> id to -bal }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()

        val creditors = netBalancesPaise.filterValues { it > 0L }
            .map { (id, bal) -> id to bal }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
            .toMutableList()

        val transfers = mutableListOf<SettlementTransfer>()
        var i = 0
        var j = 0
        while (i < debtors.size && j < creditors.size) {
            val (dId, dAmt) = debtors[i]
            val (cId, cAmt) = creditors[j]
            val settled = minOf(dAmt, cAmt)
            if (settled > 0L) {
                transfers += SettlementTransfer(dId, cId, Paise(settled))
            }
            debtors[i] = dId to (dAmt - settled)
            creditors[j] = cId to (cAmt - settled)
            if (debtors[i].second == 0L) i++
            if (creditors[j].second == 0L) j++
        }
        return transfers
    }

    fun buildUpiPayUri(vpa: String, payeeName: String, amount: Paise, note: String = "Slak settlement"): String {
        val cleanVpa = vpa.trim().lowercase()
        require(upiVpaRegex.matches(cleanVpa)) { "INVALID_UPI_VPA" }
        require(amount.value > 0L) { "INVALID_AMOUNT" }

        val rupees = amount.value / 100L
        val paise = (amount.value % 100L).toString().padStart(2, '0')
        val safeName = payeeName.replace(Regex("[\\r\\n&=?#]"), " ").trim().take(60)
        val safeNote = note.replace(Regex("[\\r\\n&=?#]"), " ").trim().take(80)
        val enc = { s: String -> URLEncoder.encode(s, StandardCharsets.UTF_8.name()) }
        return "upi://pay?pa=${enc(cleanVpa)}&pn=${enc(safeName)}&am=$rupees.$paise&cu=INR&tn=${enc(safeNote)}"
    }
}
