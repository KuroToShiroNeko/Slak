/**
 * Slak Split Graph, Debt Simplification & UPI Deep-Link Builder.
 * Zero floating-point math. Deterministic paise remainder distribution.
 */

const UPI_VPA_REGEX = /^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$/;

/**
 * Equal split with deterministic remainder assignment (first R participants get +1 paise).
 * Guarantees SUM(shares) === totalPaise strictly.
 */
export function splitEqualPaise(totalPaise, participantIds) {
  if (!Number.isSafeInteger(totalPaise) || totalPaise <= 0) {
    throw new RangeError('INVALID_AMOUNT: totalPaise must be a positive safe integer');
  }
  if (!Array.isArray(participantIds) || participantIds.length === 0) {
    throw new RangeError('SPLIT_SUM_MISMATCH: at least 1 participant required');
  }
  const unique = new Set(participantIds);
  if (unique.size !== participantIds.length) {
    throw new RangeError('DUPLICATE_PARTICIPANT: participantIds must be unique');
  }

  const n = participantIds.length;
  const base = Math.floor(totalPaise / n);
  const remainder = totalPaise % n;
  return participantIds.map((id, idx) => ({
    participantId: id,
    sharePaise: base + (idx < remainder ? 1 : 0),
  }));
}

/**
 * Shares-based split (e.g. [1, 2, 1]) preserving exact totalPaise sum.
 */
export function splitBySharesPaise(totalPaise, weights) {
  if (!Number.isSafeInteger(totalPaise) || totalPaise <= 0) {
    throw new RangeError('INVALID_AMOUNT: totalPaise must be a positive safe integer');
  }
  if (!Array.isArray(weights) || weights.length === 0) {
    throw new RangeError('SPLIT_SUM_MISMATCH: weights array required');
  }
  const totalWeight = weights.reduce((acc, w) => {
    if (!Number.isSafeInteger(w.shares) || w.shares <= 0) {
      throw new RangeError('INVALID_AMOUNT: shares must be positive integers');
    }
    return acc + w.shares;
  }, 0);

  let allocated = 0n;
  const totalBig = BigInt(totalPaise);
  const weightBig = BigInt(totalWeight);
  const result = weights.map((w) => {
    const exact = (totalBig * BigInt(w.shares)) / weightBig;
    allocated += exact;
    return { participantId: w.participantId, sharePaise: Number(exact) };
  });

  const rem = Number(totalBig - allocated);
  for (let i = 0; i < rem; i++) {
    result[i % result.length].sharePaise += 1;
  }
  return result;
}

/**
 * Greedy min-cash-flow debt simplification.
 * Input: Map/object of { memberId: netBalancePaise } where SUM === 0.
 * Output: Minimal settlement transfers [{ from, to, amountPaise }].
 */
export function simplifyDebts(netBalances) {
  const entries = Object.entries(netBalances);
  const total = entries.reduce((sum, [, bal]) => {
    if (!Number.isSafeInteger(bal)) {
      throw new RangeError('INVALID_AMOUNT: net balance must be a safe integer');
    }
    return sum + bal;
  }, 0);
  if (total !== 0) {
    throw new RangeError(`SPLIT_SUM_MISMATCH: net balances must sum to 0 (got ${total})`);
  }

  const debtors = entries
    .filter(([, b]) => b < 0)
    .map(([id, b]) => ({ id, amount: -b }))
    .sort((a, b) => b.amount - a.amount || a.id.localeCompare(b.id));
  const creditors = entries
    .filter(([, b]) => b > 0)
    .map(([id, b]) => ({ id, amount: b }))
    .sort((a, b) => b.amount - a.amount || a.id.localeCompare(b.id));

  const transfers = [];
  let i = 0;
  let j = 0;
  while (i < debtors.length && j < creditors.length) {
    const settled = Math.min(debtors[i].amount, creditors[j].amount);
    if (settled > 0) {
      transfers.push({ from: debtors[i].id, to: creditors[j].id, amountPaise: settled });
      debtors[i].amount -= settled;
      creditors[j].amount -= settled;
    }
    if (debtors[i].amount === 0) i++;
    if (creditors[j].amount === 0) j++;
  }
  return transfers;
}

/**
 * Formats integer paise into exact INR decimal string without float errors.
 */
export function formatPaiseToDecimal(paise) {
  if (!Number.isSafeInteger(paise) || paise <= 0) {
    throw new RangeError('INVALID_AMOUNT: paise must be a positive safe integer');
  }
  const rupees = Math.floor(paise / 100);
  const rem = String(paise % 100).padStart(2, '0');
  return `${rupees}.${rem}`;
}

/**
 * Builds a strictly validated upi://pay deep link preventing parameter injection.
 */
export function buildUpiPayUri({ vpa, payeeName, amountPaise, note = 'Slak settlement' }) {
  if (typeof vpa !== 'string' || !UPI_VPA_REGEX.test(vpa.trim())) {
    throw new RangeError('INVALID_UPI_VPA: malformed UPI VPA');
  }
  const amountStr = formatPaiseToDecimal(amountPaise);
  const safeName = String(payeeName || 'Payee').replace(/[\r\n&=?#]/g, ' ').trim().slice(0, 60);
  const safeNote = String(note).replace(/[\r\n&=?#]/g, ' ').trim().slice(0, 80);

  const params = new URLSearchParams({
    pa: vpa.trim().toLowerCase(),
    pn: safeName,
    am: amountStr,
    cu: 'INR',
    tn: safeNote,
  });
  return `upi://pay?${params.toString()}`;
}
