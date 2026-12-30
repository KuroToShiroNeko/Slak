/**
 * Slak Safe-to-Spend Calculator (integer paise arithmetic).
 * Formula: (Income - FixedBills - SavingsGoal - SpentToDate) / RemainingDays
 */

export function calculateSafeToSpendPaise({
  incomePaise,
  fixedBillsPaise,
  savingsGoalPaise,
  spentToDatePaise,
  remainingDays,
}) {
  const fields = { incomePaise, fixedBillsPaise, savingsGoalPaise, spentToDatePaise };
  for (const [k, v] of Object.entries(fields)) {
    if (!Number.isSafeInteger(v) || v < 0) {
      throw new RangeError(`INVALID_AMOUNT: ${k} must be a non-negative safe integer`);
    }
  }
  if (!Number.isSafeInteger(remainingDays) || remainingDays < 0) {
    throw new RangeError('INVALID_DAYS: remainingDays must be a non-negative safe integer');
  }

  const poolPaise = incomePaise - fixedBillsPaise - savingsGoalPaise - spentToDatePaise;
  const effectiveDays = Math.max(1, remainingDays);
  const dailySafePaise = poolPaise <= 0 ? 0 : Math.floor(poolPaise / effectiveDays);

  let status = 'STEADY';
  if (poolPaise < 0) status = 'OVER_BUDGET';
  else if (poolPaise === 0) status = 'EXACT_ZERO';

  return {
    poolPaise,
    dailySafePaise,
    effectiveDays,
    status,
  };
}
