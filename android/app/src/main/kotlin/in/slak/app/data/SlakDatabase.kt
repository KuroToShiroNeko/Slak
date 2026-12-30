package `in`.slak.app.data

import android.content.ContentValues
import android.content.Context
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

/**
 * Native Android SQLite double-entry database implementing spec/schema.sql 1:1.
 * - Zero stock/sample data seeded.
 * - Integer Long paise arithmetic ONLY.
 * - Enforces SUM(debits) == SUM(credits) and immutability via SQLite triggers.
 * - WAL mode + foreign keys enabled on every connection.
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
              idempotency_key TEXT NOT NULL UNIQUE,
              entry_kind TEXT NOT NULL,
              category TEXT NOT NULL,
              reverses_entry_id TEXT REFERENCES journal_entries(id),
              merchant_display TEXT NOT NULL,
              occurred_at_ms INTEGER NOT NULL,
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
            CREATE TABLE IF NOT EXISTS sinking_goals (
              id TEXT PRIMARY KEY,
              name TEXT NOT NULL,
              target_paise INTEGER NOT NULL CHECK (target_paise > 0),
              saved_paise INTEGER NOT NULL DEFAULT 0 CHECK (saved_paise >= 0)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budget_envelopes (
              id TEXT PRIMARY KEY,
              category TEXT NOT NULL UNIQUE,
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Explicit versioned migrations go here for future schema upgrades.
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

    fun postJournalEntry(entry: JournalEntry, category: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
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
        } finally {
            db.endTransaction()
        }
    }

    fun loadEntries(): List<LedgerEntryRecord> {
        val db = readableDatabase
        val entries = mutableListOf<LedgerEntryRecord>()
        db.rawQuery("SELECT * FROM journal_entries WHERE status = 'POSTED' ORDER BY occurred_at_ms DESC", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(c.getColumnIndexOrThrow("id"))
                val lines = mutableListOf<JournalLine>()
                db.rawQuery("SELECT * FROM journal_lines WHERE entry_id = ?", arrayOf(id)).use { lc ->
                    while (lc.moveToNext()) {
                        lines += JournalLine(
                            accountId = lc.getString(lc.getColumnIndexOrThrow("account_id")),
                            debit = Paise(lc.getLong(lc.getColumnIndexOrThrow("debit_paise"))),
                            credit = Paise(lc.getLong(lc.getColumnIndexOrThrow("credit_paise"))),
                        )
                    }
                }
                val revIdx = c.getColumnIndexOrThrow("reverses_entry_id")
                entries += LedgerEntryRecord(
                    entry = JournalEntry(
                        id = id,
                        idempotencyKey = c.getString(c.getColumnIndexOrThrow("idempotency_key")),
                        entryKind = EntryKind.valueOf(c.getString(c.getColumnIndexOrThrow("entry_kind"))),
                        merchantDisplay = c.getString(c.getColumnIndexOrThrow("merchant_display")),
                        occurredAtMs = c.getLong(c.getColumnIndexOrThrow("occurred_at_ms")),
                        lines = lines,
                        reversesEntryId = if (c.isNull(revIdx)) null else c.getString(revIdx),
                    ),
                    category = c.getString(c.getColumnIndexOrThrow("category")),
                )
            }
        }
        return entries
    }

    fun upsertGoal(goal: SinkingGoal) {
        val cv = ContentValues().apply {
            put("id", goal.id)
            put("name", goal.name)
            put("target_paise", goal.targetPaise)
            put("saved_paise", goal.savedPaise)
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

    fun wipeAllData() {
        val db = writableDatabase
        db.execSQL("DELETE FROM auto_rules")
        db.execSQL("DELETE FROM budget_envelopes")
        db.execSQL("DELETE FROM sinking_goals")
        db.execSQL("DROP TRIGGER IF EXISTS trg_journal_entries_immutable")
        db.execSQL("DELETE FROM journal_lines")
        db.execSQL("DELETE FROM journal_entries")
        db.execSQL("DELETE FROM user_profile")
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
    }

    companion object {
        const val DB_NAME = "slak_ledger.db"
        const val DB_VERSION = 1
    }
}
