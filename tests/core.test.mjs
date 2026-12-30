import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { DatabaseSync } from 'node:sqlite';

import {
  buildSplitExpenseEntry,
  buildCompensatingRefund,
  isDuplicateNotification,
  validateJournalEntry,
} from '../src/core/ledger.mjs';
import {
  splitEqualPaise,
  splitBySharesPaise,
  simplifyDebts,
  formatPaiseToDecimal,
  buildUpiPayUri,
} from '../src/core/split-graph.mjs';
import { calculateSafeToSpendPaise } from '../src/core/safe-to-spend.mjs';
import { redactLogPayload, scrubString } from '../src/core/redaction.mjs';

describe('core:ledger — double-entry invariants', () => {
  it('splits ₹3,000 4-way dinner into ₹750 personal Food + ₹2,250 Receivable', () => {
    const entry = buildSplitExpenseEntry({
      id: 'je_1',
      idempotencyKey: 'idem_0001',
      paidFromAccount: 'acc_bank_hdfc',
      expenseAccount: 'acc_exp_food',
      receivableAccount: 'acc_recv_friends',
      totalPaidPaise: 300000,
      personalSharePaise: 75000,
      merchantDisplay: 'Toit Dinner',
      occurredAtMs: 1767110400000,
    });
    assert.equal(entry.totalPaise, 300000);
    assert.equal(entry.lines.length, 3);
    assert.equal(Object.isFrozen(entry), true);
  });

  it('rejects imbalanced entries and floating-point amounts', () => {
    assert.throws(
      () => validateJournalEntry({
        id: 'je_bad',
        idempotencyKey: 'idem_0002',
        lines: [
          { accountId: 'a', debitPaise: 1000, creditPaise: 0 },
          { accountId: 'b', debitPaise: 0, creditPaise: 999 },
        ],
      }),
      /LEDGER_IMBALANCE/
    );
    assert.throws(
      () => validateJournalEntry({
        id: 'je_float',
        idempotencyKey: 'idem_0003',
        lines: [
          { accountId: 'a', debitPaise: 10.5, creditPaise: 0 },
          { accountId: 'b', debitPaise: 0, creditPaise: 10.5 },
        ],
      }),
      /INVALID_AMOUNT/
    );
  });

  it('creates compensating refund that exactly zeroes out net lines', () => {
    const orig = buildSplitExpenseEntry({
      id: 'je_orig',
      idempotencyKey: 'idem_orig_1',
      paidFromAccount: 'acc_upi',
      expenseAccount: 'acc_food',
      receivableAccount: 'acc_recv',
      totalPaidPaise: 120000,
      personalSharePaise: 30000,
      merchantDisplay: 'Swiggy',
      occurredAtMs: 1767110400000,
    });
    const refund = buildCompensatingRefund(orig, {
      id: 'je_ref',
      idempotencyKey: 'idem_ref_1',
      occurredAtMs: 1767110500000,
    });
    assert.equal(refund.reversesEntryId, 'je_orig');
    const netByAccount = {};
    for (const l of [...orig.lines, ...refund.lines]) {
      netByAccount[l.accountId] = (netByAccount[l.accountId] || 0) + l.debitPaise - l.creditPaise;
    }
    for (const val of Object.values(netByAccount)) assert.equal(val, 0);
  });

  it('collapses duplicate UPI + bank notifications inside 60s window only', () => {
    const existing = [{ amountPaise: 18000, eventEpochS: 1000 }];
    assert.equal(isDuplicateNotification(existing, { amountPaise: 18000, eventEpochS: 1059 }), true);
    assert.equal(isDuplicateNotification(existing, { amountPaise: 18000, eventEpochS: 1060 }), true);
    assert.equal(isDuplicateNotification(existing, { amountPaise: 18000, eventEpochS: 1061 }), false);
    assert.equal(isDuplicateNotification(existing, { amountPaise: 18100, eventEpochS: 1005 }), false);
  });
});

describe('core:split-graph — paise-exact splits, simplification & UPI URI', () => {
  it('distributes odd remainder paise deterministically without losing ₹0.01', () => {
    const shares = splitEqualPaise(10000, ['u1', 'u2', 'u3']);
    assert.deepEqual(shares.map((s) => s.sharePaise), [3334, 3333, 3333]);
    assert.equal(shares.reduce((a, b) => a + b.sharePaise, 0), 10000);
  });

  it('splits by shares using BigInt math without overflow and preserves exact total sum', () => {
    const shares = splitBySharesPaise(10001, [
      { participantId: 'a', shares: 1 },
      { participantId: 'b', shares: 2 },
    ]);
    assert.equal(shares.reduce((a, b) => a + b.sharePaise, 0), 10001);

    const bigTotal = 900_000_000_000_000;
    const bigShares = splitBySharesPaise(bigTotal, [
      { participantId: 'a', shares: 3 },
      { participantId: 'b', shares: 7 },
    ]);
    assert.equal(bigShares.reduce((a, b) => a + b.sharePaise, 0), bigTotal);
  });

  it('simplifies multi-person debts with min-cash-flow invariant', () => {
    const transfers = simplifyDebts({
      rohan: 90000,
      arav: -30000,
      yash: -30000,
      dhruv: -30000,
    });
    assert.equal(transfers.length, 3);
    assert.equal(transfers.reduce((a, t) => a + t.amountPaise, 0), 90000);
    assert.throws(() => simplifyDebts({ a: 100, b: -99 }), /SPLIT_SUM_MISMATCH/);
  });

  it('builds safe upi://pay URIs and rejects invalid VPAs or amounts', () => {
    const uri = buildUpiPayUri({
      vpa: 'rohanmehta@okaxis',
      payeeName: 'Rohan&injected=1',
      amountPaise: 30050,
      note: 'Dinner split\nfake',
    });
    assert.ok(uri.startsWith('upi://pay?'));
    const parsed = new URL(uri);
    assert.equal(parsed.searchParams.get('pa'), 'rohanmehta@okaxis');
    assert.equal(parsed.searchParams.get('am'), '300.50');
    assert.equal(parsed.searchParams.get('cu'), 'INR');
    assert.equal(parsed.searchParams.has('injected'), false);
    assert.equal(formatPaiseToDecimal(5), '0.05');
    assert.throws(() => buildUpiPayUri({ vpa: 'not-a-vpa', payeeName: 'X', amountPaise: 100 }), /INVALID_UPI_VPA/);
    assert.throws(() => buildUpiPayUri({ vpa: 'rohan@okaxis', payeeName: 'X', amountPaise: 0 }), /INVALID_AMOUNT/);
  });
});

describe('core:budget-engine — Safe-to-Spend edge cases', () => {
  it('computes daily safe allowance and guards remainingDays=0 & overspend', () => {
    const steady = calculateSafeToSpendPaise({
      incomePaise: 5000000,
      fixedBillsPaise: 2000000,
      savingsGoalPaise: 1000000,
      spentToDatePaise: 160000,
      remainingDays: 14,
    });
    assert.equal(steady.status, 'STEADY');
    assert.equal(steady.dailySafePaise, Math.floor(1840000 / 14));

    const zeroDays = calculateSafeToSpendPaise({
      incomePaise: 100000,
      fixedBillsPaise: 0,
      savingsGoalPaise: 0,
      spentToDatePaise: 50000,
      remainingDays: 0,
    });
    assert.equal(zeroDays.dailySafePaise, 50000);

    const over = calculateSafeToSpendPaise({
      incomePaise: 100000,
      fixedBillsPaise: 80000,
      savingsGoalPaise: 20000,
      spentToDatePaise: 10000,
      remainingDays: 5,
    });
    assert.equal(over.status, 'OVER_BUDGET');
    assert.equal(over.dailySafePaise, 0);
  });
});

describe('observability:redaction — zero PII in structured logs', () => {
  it('scrubs sensitive keys and inline VPAs, emails, phones, and UPI URIs', () => {
    const safe = redactLogPayload({
      event: 'split.failed',
      email: 'rohan@example.in',
      vpa: 'rohanmehta@okaxis',
      pan: 'ABCDE1234F',
      aadhaar: '123456789012',
      utr: '432198765432',
      ifsc: 'HDFC0001234',
      account_number: '50100123456789',
      card_number: '4111111111111111',
      cvv: '123',
      nested: {
        msg: 'Pay rohanmehta@okaxis or call +91 9876543210 via upi://pay?pa=rohanmehta@okaxis&am=300 Bearer secretToken123',
        phone: '9876543210',
      },
      amountPaise: 30000,
    });
    assert.equal(safe.email, '[REDACTED]');
    assert.equal(safe.vpa, '[REDACTED]');
    assert.equal(safe.pan, '[REDACTED]');
    assert.equal(safe.aadhaar, '[REDACTED]');
    assert.equal(safe.utr, '[REDACTED]');
    assert.equal(safe.ifsc, '[REDACTED]');
    assert.equal(safe.account_number, '[REDACTED]');
    assert.equal(safe.card_number, '[REDACTED]');
    assert.equal(safe.cvv, '[REDACTED]');
    assert.equal(safe.nested.phone, '[REDACTED]');
    assert.equal(safe.amountPaise, 30000);
    assert.equal(safe.nested.msg.includes('rohanmehta@okaxis'), false);
    assert.equal(safe.nested.msg.includes('9876543210'), false);
    assert.equal(safe.nested.msg.includes('secretToken123'), false);
    assert.equal(scrubString('contact user@test.in').includes('user@test.in'), false);
  });
});

describe('spec:sqlite — schema triggers, immutability & reversible migrations', () => {
  it('enforces balanced posting, immutability, unique idempotency, and clean down/up rollback', () => {
    const schemaSql = fs.readFileSync('spec/schema.sql', 'utf8');
    const upSql = fs.readFileSync('spec/migrations/0001_initial.sql', 'utf8');
    const downSql = fs.readFileSync('spec/migrations/0001_initial.down.sql', 'utf8');

    const db = new DatabaseSync(':memory:');
    db.exec(schemaSql);
    db.exec(upSql);

    // Seed accounts
    db.prepare('INSERT INTO accounts VALUES (?, ?, ?, ?, 0, ?)').run('acc_bank', 'HDFC', 'ASSET', 'INR', 1000);
    db.prepare('INSERT INTO accounts VALUES (?, ?, ?, ?, 0, ?)').run('acc_food', 'Food', 'EXPENSE', 'INR', 1000);
    db.prepare('INSERT INTO accounts VALUES (?, ?, ?, ?, 0, ?)').run('acc_recv', 'Friends', 'RECEIVABLE', 'INR', 1000);

    // Imbalanced posting must abort
    db.prepare('INSERT INTO journal_entries VALUES (?, ?, ?, NULL, ?, ?, ?, ?, NULL)')
      .run('je_1', 'idem_sqlite_1', 'SPLIT_EXPENSE', 'Dinner', 1000, 1000, 'PENDING');
    db.prepare('INSERT INTO journal_lines VALUES (?, ?, ?, ?, ?)')
      .run('jl_1', 'je_1', 'acc_food', 30000, 0);
    db.prepare('INSERT INTO journal_lines VALUES (?, ?, ?, ?, ?)')
      .run('jl_2', 'je_1', 'acc_bank', 0, 120000);
    assert.throws(
      () => db.prepare("UPDATE journal_entries SET status = 'POSTED' WHERE id = 'je_1'").run(),
      /LEDGER_IMBALANCE/
    );

    // Add missing receivable line -> posting succeeds
    db.prepare('INSERT INTO journal_lines VALUES (?, ?, ?, ?, ?)')
      .run('jl_3', 'je_1', 'acc_recv', 90000, 0);
    db.prepare("UPDATE journal_entries SET status = 'POSTED' WHERE id = 'je_1'").run();

    // Posted entry & lines are immutable
    assert.throws(
      () => db.prepare("UPDATE journal_entries SET merchant_display = 'Tampered' WHERE id = 'je_1'").run(),
      /LEDGER_IMMUTABLE/
    );
    assert.throws(
      () => db.prepare("DELETE FROM journal_entries WHERE id = 'je_1'").run(),
      /LEDGER_IMMUTABLE/
    );
    assert.throws(
      () => db.prepare("DELETE FROM journal_lines WHERE id = 'jl_1'").run(),
      /LEDGER_IMMUTABLE/
    );

    // Duplicate idempotency key rejected
    assert.throws(
      () => db.prepare('INSERT INTO journal_entries VALUES (?, ?, ?, NULL, ?, ?, ?, ?, NULL)')
        .run('je_dup', 'idem_sqlite_1', 'EXPENSE', 'Dup', 1000, 1000, 'PENDING'),
      /UNIQUE constraint failed/
    );

    // Check migration record exists
    const mig = db.prepare('SELECT version FROM schema_migrations WHERE version = 1').get();
    assert.equal(mig.version, 1);

    // Reversible DOWN -> clean re-UP
    db.exec(downSql);
    const tablesAfterDown = db.prepare("SELECT name FROM sqlite_master WHERE type='table'").all();
    assert.equal(tablesAfterDown.length, 0);
    db.exec(schemaSql);
    db.exec(upSql);
    const migAfterReUp = db.prepare('SELECT version FROM schema_migrations WHERE version = 1').get();
    assert.equal(migAfterReUp.version, 1);

    // Validate API contract JSON parses cleanly
    const contract = JSON.parse(fs.readFileSync('spec/api-contracts.json', 'utf8'));
    assert.ok(contract.contracts.TripEventSyncRequest);
    assert.ok(contract.contracts.GuestLinkPayload);
    db.close();
  });
});
