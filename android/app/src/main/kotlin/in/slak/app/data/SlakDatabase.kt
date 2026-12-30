package `in`.slak.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import `in`.slak.core.ledger.EntryKind
import `in`.slak.core.ledger.JournalEntry
import `in`.slak.core.ledger.JournalLine
import `in`.slak.core.ledger.Paise
import `in`.slak.feature.capture.AutoRule

data class UserProfile(
    val name: String,
    val upiHandle: String,
    val incomePaise: Long,
    val fixedBillsPaise: Long,
    val savingsGoalPaise: Long,
    val remainingDays: Int,
    val cycleStartMs: Long,
    val age18Verified: Boolean,
    val dedupEnabled: Boolean,
)

data class SinkingGoal(
    val id: String,
    val name: String,
    val targetPaise: Long,
    val savedPaise: Long,
)

data class BudgetEnvelope(
    val id: String,
    val category: String,
    val capPaise: Long,
)

data class LedgerEntryRecord(
    val entry: JournalEntry,
    val category: String,
)

data class PendingUpiAlertRecord(
    val id: String,
    val amountPaise: Long,
    val merchant: String,
    val sourcePackage: String,
    val epochSeconds: Long,
)

/**
 * Native Android SQLite double-entry database aligned with spec/schema.sql.
 * - Zero stock/sample data seeded.
 * - Integer Long paise arithmetic ONLY.
 * - Enforces SUM(debits) == SUM(credits), immutability (no UPDATE/DELETE on posted entries/lines),
 *   and schema_migrations tracking via SQLite triggers.
 * - Atomic transactional wipeAllData() prevents losing triggers on crash.
 * - Bulk loadEntries() avoids N+1 SQL queries.
 */
class SlakDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS schema_migrations (
              version INTEGER PRIMARY KEY,
              name TEXT NOT NULL,
              applied_at_ms INTEGER NOT NULL CHECK (applied_at_ms > 0)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS user_profile (
              id INTEGER PRIMARY KEY CHECK (id = 1),
              name TEXT NOT NULL,
              upi_handle TEXT NOT NULL DEFAULT '',
              income_paise INTEGER NOT NULL CHECK (income_paise >= 0),
              fixed_bills_paise INTEGER NOT NULL CHECK (fixed_bills_paise >= 0),
              savings_goal_paise INTEGER NOT NULL CHECK (savings_goal_paise >= 0),
              remaining_days INTEGER NOT NULL CHECK (remaining_days >= 1 AND remaining_days <= 365),
              cycle_start_ms INTEGER NOT NULL,
              age_18_verified INTEGER NOT NULL CHECK (age_18_verified IN (0, 1)),
              dedup_enabled INTEGER NOT NULL DEFAULT 1 CHECK (dedup_enabled IN (0, 1))
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS journal_entries (
              id TEXT PRIMARY KEY,
              idempotency_key TEXT NOT NULL UNIQUE CHECK (length(trim(idempotency_key)) >= 8),
              entry_kind TEXT NOT NULL CHECK (entry_kind IN ('EXPENSE', 'INCOME', 'INTERNAL_TRANSFER', 'SPLIT_EXPENSE', 'SETTLEMENT', 'COMPENSATING_REFUND')),
              category TEXT NOT NULL,
              reverses_entry_id TEXT REFERENCES journal_entries(id),
              merchant_display TEXT NOT NULL,
              occurred_at_ms INTEGER NOT NULL CHECK (occurred_at_ms > 0),
              status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'POSTED'))
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS journal_lines (
              id TEXT PRIMARY KEY,
              entry_id TEXT NOT NULL REFERENCES journal_entries(id) ON DELETE RESTRICT,
              account_id TEXT NOT NULL,
              debit_paise INTEGER NOT NULL DEFAULT 0 CHECK (debit_paise >= 0),
              credit_paise INTEGER NOT NULL DEFAULT 0 CHECK (credit_paise >= 0),
              CHECK ((debit_paise > 0 AND credit_paise = 0) OR (credit_paise > 0 AND debit_paise = 0))
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_time ON journal_entries(occurred_at_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_lines_entry ON journal_lines(entry_id)")

        createLedgerTriggers(db)

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sinking_goals (
              id TEXT PRIMARY KEY,
              name TEXT NOT NULL,
              target_paise INTEGER NOT NULL CHECK (target_paise > 0),
              saved_paise INTEGER NOT NULL DEFAULT 0 CHECK (saved_paise >= 0 AND saved_paise <= target_paise)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budget_envelopes (
              id TEXT PRIMARY KEY,
              category TEXT NOT NULL UNIQUE COLLATE NOCASE,
              cap_paise INTEGER NOT NULL CHECK (cap_paise > 0)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS auto_rules (
              id TEXT PRIMARY KEY,
              keyword TEXT NOT NULL,
              category TEXT NOT NULL
            )
            """.trimIndent()
        )
        createPendingAlertsTable(db)

        recordMigration(db, 1, "0001_initial_double_entry_ledger")
        recordMigration(db, 2, "0002_immutability_triggers_and_pending_upi_alerts")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS schema_migrations (
                  version INTEGER PRIMARY KEY,
                  name TEXT NOT NULL,
                  applied_at_ms INTEGER NOT NULL CHECK (applied_at_ms > 0)
                )
                """.trimIndent()
            )
            createLedgerTriggers(db)
            createPendingAlertsTable(db)
            recordMigration(db, 1, "0001_initial_double_entry_ledger")
            recordMigration(db, 2, "0002_immutability_triggers_and_pending_upi_alerts")
        }
    }

    private fun recordMigration(db: SQLiteDatabase, version: Int, name: String) {
        val cv = ContentValues().apply {
            put("version", version)
            put("name", name)
            put("applied_at_ms", System.currentTimeMillis().coerceAtLeast(1L))
        }
        db.insertWithOnConflict("schema_migrations", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    private fun createPendingAlertsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_upi_alerts (
              id TEXT PRIMARY KEY,
              amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
              merchant TEXT NOT NULL,
              source_package TEXT NOT NULL,
              epoch_seconds INTEGER NOT NULL CHECK (epoch_seconds > 0)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pending_alerts_time ON pending_upi_alerts(epoch_seconds DESC)")
    }

    private fun createLedgerTriggers(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_journal_balance_check
            BEFORE UPDATE OF status ON journal_entries
            WHEN NEW.status = 'POSTED'
            BEGIN
              SELECT CASE
                WHEN (SELECT COUNT(*) FROM journal_lines WHERE entry_id = NEW.id) < 2
                THEN RAISE(ABORT, 'LEDGER_IMBALANCE: Entry requires at least 2 lines')
                WHEN (SELECT COALESCE(SUM(debit_paise), 0) - COALESCE(SUM(credit_paise), 0) FROM journal_lines WHERE entry_id = NEW.id) != 0
                THEN RAISE(ABORT, 'LEDGER_IMBALANCE: SUM(debits) must equal SUM(credits)')
              END;
            END
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_journal_entries_immutable
            BEFORE UPDATE ON journal_entries
            WHEN OLD.status = 'POSTED'
            BEGIN
              SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Posted entries cannot be mutated');
            END
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_journal_entries_no_delete
            BEFORE DELETE ON journal_entries
            WHEN OLD.status = 'POSTED'
            BEGIN
              SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Posted entries cannot be deleted');
            END
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_journal_lines_no_update
            BEFORE UPDATE ON journal_lines
            WHEN (SELECT status FROM journal_entries WHERE id = OLD.entry_id) = 'POSTED'
            BEGIN
              SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Lines of posted entries cannot be updated');
            END
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_journal_lines_no_delete
            BEFORE DELETE ON journal_lines
            WHEN (SELECT status FROM journal_entries WHERE id = OLD.entry_id) = 'POSTED'
            BEGIN
              SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Lines of posted entries cannot be deleted');
            END
            """.trimIndent()
        )
    }

    private fun dropImmutabilityTriggers(db: SQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_journal_lines_no_delete")
        db.execSQL("DROP TRIGGER IF EXISTS trg_journal_lines_no_update")
        db.execSQL("DROP TRIGGER IF EXISTS trg_journal_entries_no_delete")
        db.execSQL("DROP TRIGGER IF EXISTS trg_journal_entries_immutable")
    }

    fun loadProfile(): UserProfile? {
        readableDatabase.rawQuery("SELECT * FROM user_profile WHERE id = 1", null).use { c ->
            if (!c.moveToFirst()) return null
            return UserProfile(
                name = c.getString(c.getColumnIndexOrThrow("name")),
                upiHandle = c.getString(c.getColumnIndexOrThrow("upi_handle")),
                incomePaise = c.getLong(c.getColumnIndexOrThrow("income_paise")),
                fixedBillsPaise = c.getLong(c.getColumnIndexOrThrow("fixed_bills_paise")),
                savingsGoalPaise = c.getLong(c.getColumnIndexOrThrow("savings_goal_paise")),
                remainingDays = c.getInt(c.getColumnIndexOrThrow("remaining_days")),
                cycleStartMs = c.getLong(c.getColumnIndexOrThrow("cycle_start_ms")),
                age18Verified = c.getInt(c.getColumnIndexOrThrow("age_18_verified")) == 1,
                dedupEnabled = c.getInt(c.getColumnIndexOrThrow("dedup_enabled")) == 1,
            )
        }
    }

    fun saveProfile(p: UserProfile) {
        val cv = ContentValues().apply {
            put("id", 1)
            put("name", p.name)
            put("upi_handle", p.upiHandle)
            put("income_paise", p.incomePaise)
            put("fixed_bills_paise", p.fixedBillsPaise)
            put("savings_goal_paise", p.savingsGoalPaise)
            put("remaining_days", p.remainingDays)
            put("cycle_start_ms", p.cycleStartMs)
            put("age_18_verified", if (p.age18Verified) 1 else 0)
            put("dedup_enabled", if (p.dedupEnabled) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("user_profile", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Atomically posts a balanced journal entry.
     * Returns true if posted, false if rejected as duplicate idempotency_key.
     */
    fun postJournalEntry(entry: JournalEntry, category: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val head = ContentValues().apply {
                put("id", entry.id)
                put("idempotency_key", entry.idempotencyKey)
                put("entry_kind", entry.entryKind.name)
                put("category", category)
                put("reverses_entry_id", entry.reversesEntryId)
                put("merchant_display", entry.merchantDisplay)
                put("occurred_at_ms", entry.occurredAtMs)
                put("status", "PENDING")
            }
            db.insertOrThrow("journal_entries", null, head)
            entry.lines.forEachIndexed { idx, line ->
                val lcv = ContentValues().apply {
                    put("id", "${entry.id}_l$idx")
                    put("entry_id", entry.id)
                    put("account_id", line.accountId)
                    put("debit_paise", line.debit.value)
                    put("credit_paise", line.credit.value)
                }
                db.insertOrThrow("journal_lines", null, lcv)
            }
            val finalize = ContentValues().apply { put("status", "POSTED") }
            db.update("journal_entries", finalize, "id = ?", arrayOf(entry.id))
            db.setTransactionSuccessful()
            true
        } catch (_: SQLiteConstraintException) {
            false
        } finally {
            db.endTransaction()
        }
    }

    /** Bulk loads posted entries and their lines in 2 queries total (zero N+1). */
    fun loadEntries(): List<LedgerEntryRecord> {
        val db = readableDatabase
        val linesByEntry = mutableMapOf<String, MutableList<JournalLine>>()
        db.rawQuery(
            """
            SELECT jl.entry_id, jl.account_id, jl.debit_paise, jl.credit_paise
            FROM journal_lines jl
            INNER JOIN journal_entries je ON je.id = jl.entry_id
            WHERE je.status = 'POSTED'
            ORDER BY jl.id ASC
            """.trimIndent(),
            null,
        ).use { lc ->
            while (lc.moveToNext()) {
                val entryId = lc.getString(0)
                val list = linesByEntry.getOrPut(entryId) { mutableListOf() }
                list += JournalLine(
                    accountId = lc.getString(1),
                    debit = Paise(lc.getLong(2)),
                    credit = Paise(lc.getLong(3)),
                )
            }
        }

        val entries = mutableListOf<LedgerEntryRecord>()
        db.rawQuery("SELECT * FROM journal_entries WHERE status = 'POSTED' ORDER BY occurred_at_ms DESC", null).use { c ->
            val idIdx = c.getColumnIndexOrThrow("id")
            val idemIdx = c.getColumnIndexOrThrow("idempotency_key")
            val kindIdx = c.getColumnIndexOrThrow("entry_kind")
            val merchIdx = c.getColumnIndexOrThrow("merchant_display")
            val timeIdx = c.getColumnIndexOrThrow("occurred_at_ms")
            val revIdx = c.getColumnIndexOrThrow("reverses_entry_id")
            val catIdx = c.getColumnIndexOrThrow("category")

            while (c.moveToNext()) {
                val id = c.getString(idIdx)
                val lines = linesByEntry[id] ?: continue
                if (lines.size < 2) continue
                entries += LedgerEntryRecord(
                    entry = JournalEntry(
                        id = id,
                        idempotencyKey = c.getString(idemIdx),
                        entryKind = EntryKind.valueOf(c.getString(kindIdx)),
                        merchantDisplay = c.getString(merchIdx),
                        occurredAtMs = c.getLong(timeIdx),
                        lines = lines,
                        reversesEntryId = if (c.isNull(revIdx)) null else c.getString(revIdx),
                    ),
                    category = c.getString(catIdx),
                )
            }
        }
        return entries
    }

    fun insertPendingAlert(alert: PendingUpiAlertRecord) {
        val cv = ContentValues().apply {
            put("id", alert.id)
            put("amount_paise", alert.amountPaise)
            put("merchant", alert.merchant.take(48))
            put("source_package", alert.sourcePackage.take(64))
            put("epoch_seconds", alert.epochSeconds)
        }
        writableDatabase.insertWithOnConflict("pending_upi_alerts", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun loadPendingAlerts(): List<PendingUpiAlertRecord> {
        val list = mutableListOf<PendingUpiAlertRecord>()
        readableDatabase.rawQuery("SELECT * FROM pending_upi_alerts ORDER BY epoch_seconds DESC LIMIT 50", null).use { c ->
            while (c.moveToNext()) {
                list += PendingUpiAlertRecord(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    amountPaise = c.getLong(c.getColumnIndexOrThrow("amount_paise")),
                    merchant = c.getString(c.getColumnIndexOrThrow("merchant")),
                    sourcePackage = c.getString(c.getColumnIndexOrThrow("source_package")),
                    epochSeconds = c.getLong(c.getColumnIndexOrThrow("epoch_seconds")),
                )
            }
        }
        return list
    }

    fun deletePendingAlert(id: String) {
        writableDatabase.delete("pending_upi_alerts", "id = ?", arrayOf(id))
    }

    fun upsertGoal(goal: SinkingGoal) {
        val clampedSaved = goal.savedPaise.coerceIn(0L, goal.targetPaise)
        val cv = ContentValues().apply {
            put("id", goal.id)
            put("name", goal.name)
            put("target_paise", goal.targetPaise)
            put("saved_paise", clampedSaved)
        }
        writableDatabase.insertWithOnConflict("sinking_goals", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadGoals(): List<SinkingGoal> {
        val list = mutableListOf<SinkingGoal>()
        readableDatabase.rawQuery("SELECT * FROM sinking_goals ORDER BY name ASC", null).use { c ->
            while (c.moveToNext()) {
                list += SinkingGoal(
                    c.getString(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("name")),
                    c.getLong(c.getColumnIndexOrThrow("target_paise")),
                    c.getLong(c.getColumnIndexOrThrow("saved_paise")),
                )
            }
        }
        return list
    }

    fun upsertEnvelope(env: BudgetEnvelope) {
        val cv = ContentValues().apply {
            put("id", env.id)
            put("category", env.category)
            put("cap_paise", env.capPaise)
        }
        writableDatabase.insertWithOnConflict("budget_envelopes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadEnvelopes(): List<BudgetEnvelope> {
        val list = mutableListOf<BudgetEnvelope>()
        readableDatabase.rawQuery("SELECT * FROM budget_envelopes ORDER BY category ASC", null).use { c ->
            while (c.moveToNext()) {
                list += BudgetEnvelope(
                    c.getString(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("category")),
                    c.getLong(c.getColumnIndexOrThrow("cap_paise")),
                )
            }
        }
        return list
    }

    fun deleteEnvelope(id: String) {
        writableDatabase.delete("budget_envelopes", "id = ?", arrayOf(id))
    }

    fun insertRule(rule: AutoRule) {
        val cv = ContentValues().apply {
            put("id", rule.id)
            put("keyword", rule.keyword)
            put("category", rule.category)
        }
        writableDatabase.insertWithOnConflict("auto_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadRules(): List<AutoRule> {
        val list = mutableListOf<AutoRule>()
        readableDatabase.rawQuery("SELECT * FROM auto_rules ORDER BY keyword ASC", null).use { c ->
            while (c.moveToNext()) {
                list += AutoRule(
                    c.getString(c.getColumnIndexOrThrow("id")),
                    c.getString(c.getColumnIndexOrThrow("keyword")),
                    c.getString(c.getColumnIndexOrThrow("category")),
                )
            }
        }
        return list
    }

    fun deleteRule(id: String) {
        writableDatabase.delete("auto_rules", "id = ?", arrayOf(id))
    }

    /**
     * Atomically wipes all local user data and guarantees immutability triggers
     * are restored even if an error occurs mid-operation.
     */
    fun wipeAllData() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            dropImmutabilityTriggers(db)
            db.execSQL("DELETE FROM pending_upi_alerts")
            db.execSQL("DELETE FROM auto_rules")
            db.execSQL("DELETE FROM budget_envelopes")
            db.execSQL("DELETE FROM sinking_goals")
            db.execSQL("DELETE FROM journal_lines")
            db.execSQL("DELETE FROM journal_entries")
            db.execSQL("DELETE FROM user_profile")
            createLedgerTriggers(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        const val DB_NAME = "slak_ledger.db"
        const val DB_VERSION = 2
    }
}
