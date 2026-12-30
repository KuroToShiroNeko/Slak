package `in`.slak.app

import `in`.slak.app.data.BudgetEnvelope
import `in`.slak.app.data.LedgerEntryRecord
import `in`.slak.app.data.PendingUpiAlertRecord
import `in`.slak.app.data.SlakDatabase
import `in`.slak.app.data.SinkingGoal
import `in`.slak.app.data.UserProfile
import `in`.slak.app.service.PendingAlertBus
import `in`.slak.core.budget.SafeToSpendCalculator
import `in`.slak.core.budget.SafeToSpendResult
import `in`.slak.core.ledger.AlertFingerprint
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.ledger.JournalEntry
import `in`.slak.core.ledger.JournalLine
import `in`.slak.core.ledger.MoneyCodec
import `in`.slak.core.ledger.NotificationDeduplicator
import `in`.slak.core.ledger.Paise
import `in`.slak.core.split.SettlementTransfer
import `in`.slak.core.split.SplitEngine
import `in`.slak.feature.capture.AutoRule
import `in`.slak.feature.capture.ExpenseNlpParser
import `in`.slak.feature.trips.GuestLinkCodec
import `in`.slak.feature.trips.GuestLinkPayload
import `in`.slak.feature.trips.GuestTransfer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

enum class SlakTab { PULSE, SPLIT, FORECAST, PRIVACY }

data class SlakUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile? = null,
    val activeTab: SlakTab = SlakTab.PULSE,
    val entries: List<LedgerEntryRecord> = emptyList(),
    val pendingAlerts: List<PendingUpiAlertRecord> = emptyList(),
    val goals: List<SinkingGoal> = emptyList(),
    val envelopes: List<BudgetEnvelope> = emptyList(),
    val rules: List<AutoRule> = emptyList(),
    val safeToSpend: SafeToSpendResult = SafeToSpendCalculator.calculate(Paise.ZERO, Paise.ZERO, Paise.ZERO, Paise.ZERO, 30),
    val cycleSpentPaise: Long = 0L,
    val cycleIncomePaise: Long = 0L,
    val owedToYouPaise: Long = 0L,
    val youOwePaise: Long = 0L,
    val simplifiedDebts: List<SettlementTransfer> = emptyList(),
    val categoryTotalsLower: Map<String, Long> = emptyMap(),
    val reversedEntryIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
)

class SlakStateHolder(
    private val db: SlakDatabase,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onDataChanged: (suspend () -> Unit)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val dbMutex = Mutex()
    private val _state = MutableStateFlow(SlakUiState())
    val state: StateFlow<SlakUiState> = _state.asStateFlow()

    init {
        PendingAlertBus.register { refresh() }
        refresh()
    }

    fun close() {
        PendingAlertBus.clear()
        scope.cancel()
        db.close()
    }

    fun selectTab(tab: SlakTab) {
        _state.value = _state.value.copy(activeTab = tab)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun notify(message: String) {
        _state.value = _state.value.copy(statusMessage = message)
    }

    fun spentForCategory(category: String): Long =
        _state.value.categoryTotalsLower[category.trim().lowercase()] ?: 0L

    fun refresh(message: String? = null, switchTab: SlakTab? = null) {
        scope.launch {
            dbMutex.withLock {
                _state.value = computeSnapshotLocked(message, switchTab)
                runCatching { onDataChanged?.invoke() }
            }
        }
    }

    private fun computeSnapshotLocked(message: String? = null, switchTab: SlakTab? = null): SlakUiState {
        val prev = _state.value
        val profile = db.loadProfile()
        val entries = db.loadEntries()
        val pendingAlerts = db.loadPendingAlerts()
        val goals = db.loadGoals()
        val envelopes = db.loadEnvelopes()
        val rules = db.loadRules()

        val cycleStart = profile?.cycleStartMs ?: 0L
        var spent = 0L
        var income = 0L
        val memberNet = mutableMapOf<String, Long>()
        val categoriesLower = mutableMapOf<String, Long>()
        val reversedIds = entries.mapNotNull { it.entry.reversesEntryId }.toSet()

        entries.forEach { rec ->
            val inCycle = rec.entry.occurredAtMs >= cycleStart
            rec.entry.lines.forEach { line ->
                when {
                    line.accountId.startsWith("exp:") && inCycle -> {
                        val net = line.debit.value - line.credit.value
                        spent += net
                        val catKey = line.accountId.removePrefix("exp:").trim().lowercase()
                        categoriesLower[catKey] = (categoriesLower[catKey] ?: 0L) + net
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

        return prev.copy(
            isLoading = false,
            profile = profile,
            activeTab = switchTab ?: prev.activeTab,
            entries = entries,
            pendingAlerts = pendingAlerts,
            goals = goals,
            envelopes = envelopes,
            rules = rules,
            safeToSpend = safe,
            cycleSpentPaise = maxOf(0L, spent),
            cycleIncomePaise = maxOf(0L, income),
            owedToYouPaise = owed,
            youOwePaise = owe,
            simplifiedDebts = simplified,
            categoryTotalsLower = categoriesLower,
            reversedEntryIds = reversedIds,
            statusMessage = message ?: prev.statusMessage,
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
        val cleanName = `in`.slak.feature.capture.ExpenseNlpParser.sanitizeUnicode(name).take(40)
        if (cleanName.isBlank()) return "Enter a display name."
        if (!age18) return "Confirm 18+ DPDP consent to continue."
        if (upiHandle.isNotBlank() && !Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$").matches(upiHandle.trim())) {
            return "Use a valid UPI handle like name@bank."
        }
        if (remainingDays !in 1..365) return "Remaining days must be between 1 and 365."
        if (incomePaise < 0L || fixedBillsPaise < 0L || savingsGoalPaise < 0L) {
            return "Amounts cannot be negative."
        }

        val cleanUpi = upiHandle.trim().lowercase().take(80)
        scope.launch {
            dbMutex.withLock {
                val existing = db.loadProfile()
                db.saveProfile(
                    UserProfile(
                        name = cleanName,
                        upiHandle = cleanUpi,
                        incomePaise = incomePaise,
                        fixedBillsPaise = fixedBillsPaise,
                        savingsGoalPaise = savingsGoalPaise,
                        remainingDays = remainingDays,
                        cycleStartMs = existing?.cycleStartMs ?: System.currentTimeMillis(),
                        age18Verified = true,
                        dedupEnabled = existing?.dedupEnabled ?: true,
                    )
                )
                db.recordConsent("AGE_18_PLUS", true)
                _state.value = computeSnapshotLocked("Local SQLite ledger ready.", SlakTab.PULSE)
                runCatching { onDataChanged?.invoke() }
            }
        }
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
                val distinctParticipants = parsed.participants.filterNot { it.equals(selfName, ignoreCase = true) }
                if (distinctParticipants.isEmpty()) {
                    JournalEntry(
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
                } else {
                    val shares = SplitEngine.splitEqual(parsed.amount, listOf(selfName) + distinctParticipants)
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

        scope.launch {
            dbMutex.withLock {
                val posted = db.postJournalEntry(entry, parsed.category)
                val msg = if (posted) "Posted immutable entry." else "Duplicate entry skipped."
                _state.value = computeSnapshotLocked(msg, if (posted) SlakTab.PULSE else null)
                if (posted) runCatching { onDataChanged?.invoke() }
            }
        }
        return null
    }

    fun approvePendingAlert(alert: PendingUpiAlertRecord) {
        scope.launch {
            dbMutex.withLock {
                val current = _state.value
                val parsed = ExpenseNlpParser.parse(
                    "${MoneyCodec.paiseToPlainInput(alert.amountPaise)} ${alert.merchant}",
                    current.rules,
                ).getOrNull()
                val category = parsed?.category ?: "Other"
                val entry = JournalEntry(
                    id = "je_${UUID.randomUUID()}",
                    idempotencyKey = "idem_upi_${alert.id}",
                    entryKind = EntryKind.EXPENSE,
                    merchantDisplay = alert.merchant.take(80),
                    occurredAtMs = alert.epochSeconds * 1000L,
                    lines = listOf(
                        JournalLine("exp:$category", debit = Paise(alert.amountPaise)),
                        JournalLine("asset:bank", credit = Paise(alert.amountPaise)),
                    ),
                )
                val posted = db.postJournalEntry(entry, category)
                db.deletePendingAlert(alert.id)
                _state.value = computeSnapshotLocked(
                    if (posted) "Logged UPI alert: ${alert.merchant}." else "Duplicate UPI alert cleared.",
                )
                if (posted) runCatching { onDataChanged?.invoke() }
            }
        }
    }

    fun dismissPendingAlert(id: String) {
        scope.launch {
            dbMutex.withLock {
                db.deletePendingAlert(id)
                _state.value = computeSnapshotLocked("Dismissed UPI alert.")
            }
        }
    }

    fun refundEntry(entry: JournalEntry, category: String) {
        scope.launch {
            dbMutex.withLock {
                val existing = db.loadEntries()
                val alreadyReversed = existing.any { it.entry.reversesEntryId == entry.id }
                if (alreadyReversed || entry.entryKind == EntryKind.COMPENSATING_REFUND) {
                    _state.value = computeSnapshotLocked("Entry already refunded.")
                    return@withLock
                }
                val refund = entry.toCompensatingRefund(
                    id = "je_${UUID.randomUUID()}",
                    idempotencyKey = "idem_ref_${entry.id}",
                    occurredAtMs = System.currentTimeMillis(),
                )
                val posted = db.postJournalEntry(refund, category)
                _state.value = computeSnapshotLocked(if (posted) "Posted compensating refund." else "Refund already recorded.")
                if (posted) runCatching { onDataChanged?.invoke() }
            }
        }
    }

    fun markSettled(transfer: SettlementTransfer) {
        val selfName = _state.value.profile?.name ?: "You"
        val lines = when {
            transfer.to == selfName -> listOf(
                JournalLine("asset:bank", debit = transfer.amount),
                JournalLine("recv:${transfer.from}", credit = transfer.amount),
            )
            transfer.from == selfName -> listOf(
                JournalLine("recv:${transfer.to}", debit = transfer.amount),
                JournalLine("asset:bank", credit = transfer.amount),
            )
            // Direct settlement between two friends: adjusts both receivables without touching bank
            else -> listOf(
                JournalLine("recv:${transfer.to}", debit = transfer.amount),
                JournalLine("recv:${transfer.from}", credit = transfer.amount),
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
        scope.launch {
            dbMutex.withLock {
                db.postJournalEntry(entry, "Settlement")
                _state.value = computeSnapshotLocked("Settlement recorded.")
                runCatching { onDataChanged?.invoke() }
            }
        }
    }

    fun addGoal(name: String, targetPaise: Long) {
        if (name.isBlank() || targetPaise <= 0L) return
        scope.launch {
            dbMutex.withLock {
                db.upsertGoal(SinkingGoal("goal_${UUID.randomUUID()}", name.trim().take(60), targetPaise, 0L))
                _state.value = computeSnapshotLocked("Created sinking fund.")
            }
        }
    }

    fun topUpGoal(goal: SinkingGoal, addPaise: Long) {
        if (addPaise <= 0L) return
        scope.launch {
            dbMutex.withLock {
                val updated = minOf(goal.targetPaise, goal.savedPaise + addPaise)
                db.upsertGoal(goal.copy(savedPaise = updated))
                _state.value = computeSnapshotLocked("Added funds to ${goal.name}.")
            }
        }
    }

    fun addEnvelope(category: String, capPaise: Long) {
        if (category.isBlank() || capPaise <= 0L) return
        scope.launch {
            dbMutex.withLock {
                db.upsertEnvelope(BudgetEnvelope("env_${UUID.randomUUID()}", category.trim().take(40), capPaise))
                _state.value = computeSnapshotLocked("Saved envelope for ${category.trim()}.")
            }
        }
    }

    fun removeEnvelope(id: String) {
        scope.launch {
            dbMutex.withLock {
                db.deleteEnvelope(id)
                _state.value = computeSnapshotLocked("Removed envelope.")
            }
        }
    }

    fun addRule(keyword: String, category: String) {
        if (keyword.isBlank() || category.isBlank()) return
        scope.launch {
            dbMutex.withLock {
                db.insertRule(AutoRule("rule_${UUID.randomUUID()}", keyword.trim().take(40), category.trim().take(40)))
                _state.value = computeSnapshotLocked("Saved merchant auto-rule.")
            }
        }
    }

    fun removeRule(id: String) {
        scope.launch {
            dbMutex.withLock {
                db.deleteRule(id)
                _state.value = computeSnapshotLocked("Removed rule.")
            }
        }
    }

    fun startFreshCycle() {
        scope.launch {
            dbMutex.withLock {
                val p = db.loadProfile() ?: return@withLock
                db.saveProfile(p.copy(cycleStartMs = System.currentTimeMillis()))
                _state.value = computeSnapshotLocked("Started fresh cycle. Ledger history preserved.")
                runCatching { onDataChanged?.invoke() }
            }
        }
    }

    fun toggleDedup(enabled: Boolean) {
        scope.launch {
            dbMutex.withLock {
                val p = db.loadProfile() ?: return@withLock
                db.saveProfile(p.copy(dedupEnabled = enabled))
                db.recordConsent("DEDUP_60S", enabled)
                _state.value = computeSnapshotLocked(null)
            }
        }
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

    /** Neutralizes spreadsheet formula injection (=, +, -, @, \t, \r) and escapes RFC 4180 quotes. */
    fun exportCsv(): String {
        val header = "id,date_ms,kind,merchant,category,total_paise,idempotency_key\n"
        return header + _state.value.entries.joinToString("\n") { rec ->
            val e = rec.entry
            "${csvCell(e.id)},${e.occurredAtMs},${e.entryKind.name},${csvCell(e.merchantDisplay)},${csvCell(rec.category)},${e.totalPaise},${csvCell(e.idempotencyKey)}"
        }
    }

    fun exportEncryptedBackupBytes(passphrase: CharArray, onResult: (Result<ByteArray>) -> Unit) {
        scope.launch {
            val res = try {
                dbMutex.withLock {
                    runCatching {
                        val json = db.exportSnapshotJson()
                        `in`.slak.core.ledger.BackupCrypto.encrypt(json, passphrase)
                    }
                }
            } finally {
                passphrase.fill('\u0000')
            }
            onResult(res)
        }
    }

    fun restoreEncryptedBackupBytes(blob: ByteArray, passphrase: CharArray, onResult: (Result<Unit>) -> Unit) {
        scope.launch {
            val res = try {
                dbMutex.withLock {
                    runCatching {
                        val json = `in`.slak.core.ledger.BackupCrypto.decrypt(blob, passphrase)
                        db.restoreFromSnapshotJson(json)
                        _state.value = computeSnapshotLocked("Encrypted backup restored.", SlakTab.PULSE)
                        runCatching { onDataChanged?.invoke() }
                        Unit
                    }
                }
            } finally {
                passphrase.fill('\u0000')
            }
            onResult(res)
        }
    }

    fun wipeAllData() {
        scope.launch {
            dbMutex.withLock {
                db.wipeAllData()
                _state.value = computeSnapshotLocked("All local data deleted.", SlakTab.PULSE)
                runCatching { onDataChanged?.invoke() }
            }
        }
    }

    companion object {
        internal fun csvCell(raw: String): String {
            val singleLine = raw.replace(Regex("[\\r\\n]+"), " ")
            val neutralized = if (singleLine.isNotEmpty() && singleLine[0] in charArrayOf('=', '+', '-', '@', '\t')) {
                "'$singleLine"
            } else {
                singleLine
            }
            return "\"${neutralized.replace("\"", "\"\"")}\""
        }
    }
}

fun formatPaiseInr(paise: Long, showPlus: Boolean = false): String =
    MoneyCodec.formatInr(paise, showPlus)
