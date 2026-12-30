package `in`.slak.app

import `in`.slak.app.data.BudgetEnvelope
import `in`.slak.app.data.LedgerEntryRecord
import `in`.slak.app.data.SlakDatabase
import `in`.slak.app.data.SinkingGoal
import `in`.slak.app.data.UserProfile
import `in`.slak.core.budget.SafeToSpendCalculator
import `in`.slak.core.budget.SafeToSpendResult
import `in`.slak.core.ledger.AlertFingerprint
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.ledger.JournalEntry
import `in`.slak.core.ledger.JournalLine
import `in`.slak.core.ledger.NotificationDeduplicator
import `in`.slak.core.ledger.Paise
import `in`.slak.core.split.SettlementTransfer
import `in`.slak.core.split.SplitEngine
import `in`.slak.feature.capture.AutoRule
import `in`.slak.feature.capture.ExpenseNlpParser
import `in`.slak.feature.trips.GuestLinkCodec
import `in`.slak.feature.trips.GuestLinkPayload
import `in`.slak.feature.trips.GuestTransfer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class SlakTab { PULSE, SPLIT, FORECAST, PRIVACY }

data class SlakUiState(
    val profile: UserProfile? = null,
    val activeTab: SlakTab = SlakTab.PULSE,
    val entries: List<LedgerEntryRecord> = emptyList(),
    val goals: List<SinkingGoal> = emptyList(),
    val envelopes: List<BudgetEnvelope> = emptyList(),
    val rules: List<AutoRule> = emptyList(),
    val safeToSpend: SafeToSpendResult = SafeToSpendCalculator.calculate(Paise.ZERO, Paise.ZERO, Paise.ZERO, Paise.ZERO, 30),
    val cycleSpentPaise: Long = 0L,
    val cycleIncomePaise: Long = 0L,
    val owedToYouPaise: Long = 0L,
    val youOwePaise: Long = 0L,
    val simplifiedDebts: List<SettlementTransfer> = emptyList(),
    val categoryTotals: Map<String, Long> = emptyMap(),
    val reversedEntryIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
)

class SlakStateHolder(private val db: SlakDatabase) {
    private val _state = MutableStateFlow(SlakUiState())
    val state: StateFlow<SlakUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun selectTab(tab: SlakTab) {
        _state.value = _state.value.copy(activeTab = tab)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun refresh(message: String? = null) {
        val profile = db.loadProfile()
        val entries = db.loadEntries()
        val goals = db.loadGoals()
        val envelopes = db.loadEnvelopes()
        val rules = db.loadRules()

        val cycleStart = profile?.cycleStartMs ?: 0L
        var spent = 0L
        var income = 0L
        val memberNet = mutableMapOf<String, Long>()
        val categories = mutableMapOf<String, Long>()
        val reversedIds = entries.mapNotNull { it.entry.reversesEntryId }.toSet()

        entries.forEach { rec ->
            val inCycle = rec.entry.occurredAtMs >= cycleStart
            rec.entry.lines.forEach { line ->
                when {
                    line.accountId.startsWith("exp:") && inCycle -> {
                        val net = line.debit.value - line.credit.value
                        spent += net
                        val cat = line.accountId.removePrefix("exp:")
                        categories[cat] = (categories[cat] ?: 0L) + net
                    }
                    line.accountId.startsWith("inc:") && inCycle -> {
                        income += line.credit.value - line.debit.value
                    }
                    line.accountId.startsWith("recv:") -> {
                        val friend = line.accountId.removePrefix("recv:")
                        memberNet[friend] = (memberNet[friend] ?: 0L) + (line.debit.value - line.credit.value)
                    }
                }
            }
        }

        var owed = 0L
        var owe = 0L
        val debtMap = mutableMapOf<String, Long>()
        var selfNet = 0L
        memberNet.forEach { (friend, bal) ->
            if (bal != 0L) {
                debtMap[friend] = -bal
                selfNet += bal
                if (bal > 0L) owed += bal else owe += -bal
            }
        }
        val selfName = profile?.name ?: "You"
        val simplified = if (debtMap.isNotEmpty()) {
            debtMap[selfName] = (debtMap[selfName] ?: 0L) + selfNet
            SplitEngine.simplifyDebts(debtMap)
        } else emptyList()

        val safe = SafeToSpendCalculator.calculate(
            income = Paise(profile?.incomePaise ?: 0L),
            fixedBills = Paise(profile?.fixedBillsPaise ?: 0L),
            savingsGoal = Paise(profile?.savingsGoalPaise ?: 0L),
            spentToDate = Paise(maxOf(0L, spent)),
            remainingDays = profile?.remainingDays ?: 30,
        )

        _state.value = _state.value.copy(
            profile = profile,
            entries = entries,
            goals = goals,
            envelopes = envelopes,
            rules = rules,
            safeToSpend = safe,
            cycleSpentPaise = maxOf(0L, spent),
            cycleIncomePaise = maxOf(0L, income),
            owedToYouPaise = owed,
            youOwePaise = owe,
            simplifiedDebts = simplified,
            categoryTotals = categories,
            reversedEntryIds = reversedIds,
            statusMessage = message,
        )
    }

    fun saveOnboarding(
        name: String,
        upiHandle: String,
        incomePaise: Long,
        fixedBillsPaise: Long,
        savingsGoalPaise: Long,
        remainingDays: Int,
        age18: Boolean,
    ): String? {
        if (name.isBlank()) return "Enter a display name."
        if (!age18) return "Confirm 18+ DPDP consent to continue."
        if (upiHandle.isNotBlank() && !Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$").matches(upiHandle.trim())) {
            return "Use a valid UPI handle like name@bank."
        }
        if (remainingDays !in 1..365) return "Remaining days must be between 1 and 365."

        val existing = db.loadProfile()
        db.saveProfile(
            UserProfile(
                name = name.trim(),
                upiHandle = upiHandle.trim().lowercase(),
                incomePaise = maxOf(0L, incomePaise),
                fixedBillsPaise = maxOf(0L, fixedBillsPaise),
                savingsGoalPaise = maxOf(0L, savingsGoalPaise),
                remainingDays = remainingDays,
                cycleStartMs = existing?.cycleStartMs ?: System.currentTimeMillis(),
                age18Verified = true,
                dedupEnabled = existing?.dedupEnabled ?: true,
            )
        )
        refresh("Local SQLite ledger ready.")
        selectTab(SlakTab.PULSE)
        return null
    }

    fun postFromNlp(rawText: String, kind: EntryKind, forceDuplicate: Boolean = false): String? {
        val current = _state.value
        val parsed = ExpenseNlpParser.parse(rawText, current.rules).getOrElse { return it.message }
        val nowMs = System.currentTimeMillis()

        if (!forceDuplicate && current.profile?.dedupEnabled == true) {
            val existing = current.entries.map { AlertFingerprint(it.entry.totalPaise, it.entry.occurredAtMs / 1000L) }
            if (NotificationDeduplicator.isDuplicate(existing, AlertFingerprint(parsed.amount.value, nowMs / 1000L))) {
                return "DUPLICATE_60S"
            }
        }

        val entry = when {
            kind == EntryKind.INCOME -> JournalEntry(
                id = "je_${UUID.randomUUID()}",
                idempotencyKey = "idem_${UUID.randomUUID()}",
                entryKind = EntryKind.INCOME,
                merchantDisplay = parsed.description,
                occurredAtMs = nowMs,
                lines = listOf(
                    JournalLine("asset:bank", debit = parsed.amount),
                    JournalLine("inc:general", credit = parsed.amount),
                ),
            )
            kind == EntryKind.INTERNAL_TRANSFER -> JournalEntry(
                id = "je_${UUID.randomUUID()}",
                idempotencyKey = "idem_${UUID.randomUUID()}",
                entryKind = EntryKind.INTERNAL_TRANSFER,
                merchantDisplay = parsed.description,
                occurredAtMs = nowMs,
                lines = listOf(
                    JournalLine("liab:card", debit = parsed.amount),
                    JournalLine("asset:bank", credit = parsed.amount),
                ),
            )
            parsed.participants.isNotEmpty() -> {
                val selfName = current.profile?.name ?: "You"
                val shares = SplitEngine.splitEqual(parsed.amount, listOf(selfName) + parsed.participants)
                val lines = mutableListOf<JournalLine>()
                if (shares[0].share.value > 0L) {
                    lines += JournalLine("exp:${parsed.category}", debit = shares[0].share)
                }
                shares.drop(1).forEach { s ->
                    if (s.share.value > 0L) lines += JournalLine("recv:${s.participantId}", debit = s.share)
                }
                lines += JournalLine("asset:bank", credit = parsed.amount)
                JournalEntry(
                    id = "je_${UUID.randomUUID()}",
                    idempotencyKey = "idem_${UUID.randomUUID()}",
                    entryKind = EntryKind.SPLIT_EXPENSE,
                    merchantDisplay = parsed.description,
                    occurredAtMs = nowMs,
                    lines = lines,
                )
            }
            else -> JournalEntry(
                id = "je_${UUID.randomUUID()}",
                idempotencyKey = "idem_${UUID.randomUUID()}",
                entryKind = EntryKind.EXPENSE,
                merchantDisplay = parsed.description,
                occurredAtMs = nowMs,
                lines = listOf(
                    JournalLine("exp:${parsed.category}", debit = parsed.amount),
                    JournalLine("asset:bank", credit = parsed.amount),
                ),
            )
        }

        db.postJournalEntry(entry, parsed.category)
        refresh("Posted immutable entry.")
        selectTab(SlakTab.PULSE)
        return null
    }

    fun refundEntry(entry: JournalEntry, category: String) {
        val refund = entry.toCompensatingRefund(
            id = "je_${UUID.randomUUID()}",
            idempotencyKey = "idem_${UUID.randomUUID()}",
            occurredAtMs = System.currentTimeMillis(),
        )
        db.postJournalEntry(refund, category)
        refresh("Posted compensating refund.")
    }

    fun markSettled(transfer: SettlementTransfer) {
        val selfName = _state.value.profile?.name ?: "You"
        val lines = if (transfer.to == selfName) {
            listOf(
                JournalLine("asset:bank", debit = transfer.amount),
                JournalLine("recv:${transfer.from}", credit = transfer.amount),
            )
        } else {
            listOf(
                JournalLine("recv:${transfer.to}", debit = transfer.amount),
                JournalLine("asset:bank", credit = transfer.amount),
            )
        }
        val entry = JournalEntry(
            id = "je_${UUID.randomUUID()}",
            idempotencyKey = "idem_${UUID.randomUUID()}",
            entryKind = EntryKind.SETTLEMENT,
            merchantDisplay = "Settlement: ${transfer.from} → ${transfer.to}",
            occurredAtMs = System.currentTimeMillis(),
            lines = lines,
        )
        db.postJournalEntry(entry, "Settlement")
        refresh("Settlement recorded.")
    }

    fun addGoal(name: String, targetPaise: Long) {
        if (name.isBlank() || targetPaise <= 0L) return
        db.upsertGoal(SinkingGoal("goal_${UUID.randomUUID()}", name.trim().take(60), targetPaise, 0L))
        refresh("Created sinking fund.")
    }

    fun topUpGoal(goal: SinkingGoal, addPaise: Long) {
        db.upsertGoal(goal.copy(savedPaise = minOf(goal.targetPaise, goal.savedPaise + addPaise)))
        refresh("Added funds to ${goal.name}.")
    }

    fun addEnvelope(category: String, capPaise: Long) {
        if (category.isBlank() || capPaise <= 0L) return
        db.upsertEnvelope(BudgetEnvelope("env_${UUID.randomUUID()}", category.trim().take(40), capPaise))
        refresh("Saved envelope for $category.")
    }

    fun removeEnvelope(id: String) {
        db.deleteEnvelope(id)
        refresh()
    }

    fun addRule(keyword: String, category: String) {
        if (keyword.isBlank() || category.isBlank()) return
        db.insertRule(AutoRule("rule_${UUID.randomUUID()}", keyword.trim().take(40), category.trim().take(40)))
        refresh("Saved merchant auto-rule.")
    }

    fun removeRule(id: String) {
        db.deleteRule(id)
        refresh()
    }

    fun startFreshCycle() {
        val p = _state.value.profile ?: return
        db.saveProfile(p.copy(cycleStartMs = System.currentTimeMillis()))
        refresh("Started fresh cycle. Ledger history preserved.")
    }

    fun toggleDedup(enabled: Boolean) {
        val p = _state.value.profile ?: return
        db.saveProfile(p.copy(dedupEnabled = enabled))
        refresh()
    }

    fun buildGuestShareUrl(): String? {
        val s = _state.value
        if (s.simplifiedDebts.isEmpty()) return null
        val token = GuestLinkCodec.encode(
            GuestLinkPayload(
                vaultLabel = "${s.profile?.name ?: "Slak"} shared balances",
                payeeName = s.profile?.name ?: "You",
                payeeUpi = s.profile?.upiHandle.orEmpty(),
                expiresAtMs = System.currentTimeMillis() + 14L * 86_400_000L,
                balances = s.simplifiedDebts.map { GuestTransfer(it.from, it.to, it.amount.value) },
            )
        )
        return "https://kurotoshironeko.github.io/Slak/#guest=$token"
    }

    fun exportCsv(): String {
        val header = "id,date_ms,kind,merchant,category,total_paise,idempotency_key\n"
        return header + _state.value.entries.joinToString("\n") { rec ->
            val e = rec.entry
            "${e.id},${e.occurredAtMs},${e.entryKind.name},\"${e.merchantDisplay.replace("\"", "\"\"")}\",\"${rec.category}\",${e.totalPaise},${e.idempotencyKey}"
        }
    }

    fun wipeAllData() {
        db.wipeAllData()
        refresh("All local data deleted.")
    }
}

fun formatPaiseInr(paise: Long, showPlus: Boolean = false): String {
    val neg = paise < 0L
    val absVal = kotlin.math.abs(paise)
    val rupees = absVal / 100L
    val rem = absVal % 100L
    val formatted = if (rem == 0L) "$rupees" else "$rupees.${rem.toString().padStart(2, '0')}"
    return when {
        neg -> "−₹$formatted"
        showPlus && paise > 0L -> "+₹$formatted"
        else -> "₹$formatted"
    }
}
