/**
 * Slak Core Ledger Reference Implementation (integer minor units ONLY).
 * Zero floating-point arithmetic. Enforces SUM(debits) === SUM(credits).
 */

export function assertPositiveSafeInt(value, label) {
  if (!Number.isSafeInteger(value) || value <= 0) {
    throw new RangeError(`INVALID_AMOUNT: ${label} must be a positive safe integer in paise`);
  }
}

export function validateJournalEntry(entry) {
  if (!entry || typeof entry !== 'object') {
    throw new TypeError('INVALID_ENTRY: entry object required');
  }
  if (typeof entry.idempotencyKey !== 'string' || entry.idempotencyKey.trim().length < 8) {
    throw new RangeError('INVALID_IDEMPOTENCY_KEY: idempotencyKey must be >= 8 characters');
  }
  if (!Array.isArray(entry.lines) || entry.lines.length < 2) {
    throw new RangeError('LEDGER_IMBALANCE: journal entry requires at least 2 lines');
  }

  let totalDebit = 0n;
  let totalCredit = 0n;

  for (const line of entry.lines) {
    const debit = line.debitPaise ?? 0;
    const credit = line.creditPaise ?? 0;
    if (!Number.isSafeInteger(debit) || debit < 0 || !Number.isSafeInteger(credit) || credit < 0) {
      throw new RangeError('INVALID_AMOUNT: debitPaise/creditPaise must be non-negative safe integers');
    }
    const hasDebit = debit > 0;
    const hasCredit = credit > 0;
    if (hasDebit === hasCredit) {
      throw new RangeError('LEDGER_IMBALANCE: each line must have strictly one of debitPaise or creditPaise > 0');
    }
    totalDebit += BigInt(debit);
    totalCredit += BigInt(credit);
  }

  if (totalDebit !== totalCredit || totalDebit === 0n) {
    throw new RangeError(
      `LEDGER_IMBALANCE: SUM(debits)=${totalDebit.toString()} != SUM(credits)=${totalCredit.toString()}`
    );
  }

  return Object.freeze({
    ...entry,
    totalPaise: Number(totalDebit),
    lines: Object.freeze(entry.lines.map((l) => Object.freeze({ ...l }))),
  });
}

/**
 * Builds an immutable double-entry split transaction.
 * Example: paid 300000 paise (₹3,000) for 4 people -> ₹750 personal Expense + ₹2,250 Receivable.
 */
export function buildSplitExpenseEntry({
  id,
  idempotencyKey,
  paidFromAccount,
  expenseAccount,
  receivableAccount,
  totalPaidPaise,
  personalSharePaise,
  merchantDisplay,
  occurredAtMs,
}) {
  assertPositiveSafeInt(totalPaidPaise, 'totalPaidPaise');
  if (!Number.isSafeInteger(personalSharePaise) || personalSharePaise < 0 || personalSharePaise > totalPaidPaise) {
    throw new RangeError('SPLIT_SUM_MISMATCH: personalSharePaise out of bounds');
  }
  const receivablePaise = totalPaidPaise - personalSharePaise;
  const lines = [];
  if (personalSharePaise > 0) {
    lines.push({ accountId: expenseAccount, debitPaise: personalSharePaise, creditPaise: 0 });
  }
  if (receivablePaise > 0) {
    lines.push({ accountId: receivableAccount, debitPaise: receivablePaise, creditPaise: 0 });
  }
  lines.push({ accountId: paidFromAccount, debitPaise: 0, creditPaise: totalPaidPaise });

  return validateJournalEntry({
    id,
    idempotencyKey,
    entryKind: 'SPLIT_EXPENSE',
    merchantDisplay,
    occurredAtMs,
    lines,
  });
}

/**
 * Creates a compensating refund entry that strictly reverses the given posted entry.
 */
export function buildCompensatingRefund(originalEntry, { id, idempotencyKey, occurredAtMs }) {
  const validated = validateJournalEntry(originalEntry);
  const reversedLines = validated.lines.map((l) => ({
    accountId: l.accountId,
    debitPaise: l.creditPaise ?? 0,
    creditPaise: l.debitPaise ?? 0,
  }));

  return validateJournalEntry({
    id,
    idempotencyKey,
    entryKind: 'COMPENSATING_REFUND',
    reversesEntryId: validated.id,
    merchantDisplay: `Refund: ${validated.merchantDisplay}`,
    occurredAtMs,
    lines: reversedLines,
  });
}

/**
 * 60-second UPI/Bank notification deduplication matcher.
 * Collapses alerts matching exact (amountPaise, |Δtimestamp| <= 60s).
 */
export function isDuplicateNotification(existingAlerts, candidate, windowSeconds = 60) {
  assertPositiveSafeInt(candidate.amountPaise, 'candidate.amountPaise');
  if (!Number.isFinite(candidate.eventEpochS) || candidate.eventEpochS <= 0) {
    throw new RangeError('INVALID_TIMESTAMP: eventEpochS must be positive');
  }
  return existingAlerts.some(
    (a) =>
      a.amountPaise === candidate.amountPaise &&
      Math.abs(a.eventEpochS - candidate.eventEpochS) <= windowSeconds
  );
}
