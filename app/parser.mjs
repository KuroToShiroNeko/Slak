/**
 * Natural-language quick expense parser, INR formatter, auto-rules matcher,
 * and zero-PII hash-based Guest Settlement Link encoder/decoder for Slak Web App.
 */

const CATEGORY_KEYWORDS = [
  ['Food & dining', ['dinner', 'lunch', 'breakfast', 'chai', 'coffee', 'food', 'pizza', 'swiggy', 'zomato', 'cafe', 'meal', 'snacks', 'burger', 'biryani']],
  ['Transport', ['uber', 'ola', 'rapido', 'cab', 'auto', 'metro', 'bus', 'train', 'fuel', 'petrol', 'flight', 'toll']],
  ['Groceries', ['grocery', 'groceries', 'milk', 'blinkit', 'zepto', 'instamart', 'mart', 'veggies', 'fruit']],
  ['Bills & rent', ['rent', 'wifi', 'electricity', 'bill', 'water', 'gas', 'recharge', 'broadband', 'maid']],
  ['Entertainment', ['movie', 'concert', 'game', 'netflix', 'spotify', 'trip', 'ticket', 'club']],
  ['Shopping', ['shirt', 'shoes', 'amazon', 'flipkart', 'myntra', 'shopping', 'laptop', 'book']],
];

const STOP_WORDS = new Set(['split', 'with', 'between', 'for', 'at', 'by', 'and', 'paid', 'on', 'rs', 'inr']);

const MAX_INPUT_CHARS = 500;
const INVISIBLE_CHARS_RE = /[\u0000-\u001F\u007F-\u009F\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF]/g;

export function sanitizeUnicodeText(raw, maxLen = 120) {
  return String(raw || '')
    .slice(0, maxLen * 2)
    .normalize('NFKC')
    .replace(INVISIBLE_CHARS_RE, '')
    .trim()
    .slice(0, maxLen);
}

export function parseExpenseInput(rawText, customRules = []) {
  const cleaned = sanitizeUnicodeText(rawText, MAX_INPUT_CHARS);
  if (!cleaned) return { ok: false, error: 'Enter an amount and description, e.g. 450 lunch split friend1 friend2.' };

  const amountMatch = cleaned.match(/(?:₹|rs\.?|inr)?\s*(\d+(?:,\d+)*(?:\.\d{1,2})?)/i);
  if (!amountMatch) return { ok: false, error: 'Include a positive amount (for example 450).' };
  if (amountMatch.index > 0 && cleaned[amountMatch.index - 1] === '-') {
    return { ok: false, error: 'Enter a positive amount (use Refund to reverse an entry).' };
  }

  const numericStr = amountMatch[1].replaceAll(',', '');
  const parts = numericStr.split('.');
  const rupees = Number(parts[0]);
  const paisePart = parts[1] ? Number(parts[1].padEnd(2, '0')) : 0;
  const amountPaise = rupees * 100 + paisePart;
  if (!Number.isSafeInteger(amountPaise) || amountPaise <= 0) {
    return { ok: false, error: 'Amount must be greater than ₹0.' };
  }

  const afterAmount = cleaned.replace(amountMatch[0], ' ').trim();
  const splitIdx = afterAmount.toLowerCase().search(/\bsplit\b/);

  let description = '';
  const participants = [];
  if (splitIdx !== -1) {
    description = afterAmount.slice(0, splitIdx).trim();
    const rawNames = afterAmount
      .slice(splitIdx + 5)
      .split(/[\s,]+/)
      .map((t) => t.trim())
      .filter((t) => t.length > 0 && !STOP_WORDS.has(t.toLowerCase()));
    const seen = new Set();
    for (const name of rawNames) {
      const normalized = sanitizeUnicodeText(name, 24);
      const key = normalized.toLowerCase();
      if (normalized && !seen.has(key)) {
        seen.add(key);
        participants.push(normalized.charAt(0).toUpperCase() + normalized.slice(1));
      }
    }
  } else {
    description = afterAmount;
  }

  description = description.replace(/\s+/g, ' ').trim();
  if (!description) description = participants.length > 0 ? 'Shared expense' : 'Personal expense';

  const lower = `${description} ${cleaned}`.toLowerCase();
  let category = 'Other';

  // User-defined IF-THEN merchant auto-rules run with highest priority
  const matchedRule = Array.isArray(customRules)
    ? customRules.find((r) => r && r.keyword && lower.includes(String(r.keyword).toLowerCase()))
    : null;

  if (matchedRule) {
    category = String(matchedRule.category).slice(0, 40);
  } else {
    for (const [cat, words] of CATEGORY_KEYWORDS) {
      if (words.some((w) => new RegExp(`\\b${w}\\b`, 'i').test(lower))) {
        category = cat;
        break;
      }
    }
  }

  return {
    ok: true,
    amountPaise,
    description: description.slice(0, 80),
    category,
    participants: participants.slice(0, 20),
  };
}

export function formatInr(paise, { showPlus = false } = {}) {
  const safe = Number.isSafeInteger(paise) ? paise : 0;
  const neg = safe < 0;
  const abs = Math.abs(safe);
  const rupees = Math.floor(abs / 100);
  const rem = abs % 100;
  const formatted = new Intl.NumberFormat('en-IN', {
    minimumFractionDigits: rem === 0 ? 0 : 2,
    maximumFractionDigits: rem === 0 ? 0 : 2,
  }).format(rupees + rem / 100);
  if (neg) return `−₹${formatted}`;
  if (showPlus && safe > 0) return `+₹${formatted}`;
  return `₹${formatted}`;
}

export function getInitials(name) {
  const parts = String(name || '?').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function toBase64Url(str) {
  const bytes = new TextEncoder().encode(str);
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
}

function fromBase64Url(token) {
  const padded = token.replaceAll('-', '+').replaceAll('_', '/') + '==='.slice((token.length + 3) % 4);
  const bin = atob(padded);
  const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}

/**
 * Encodes ONLY minimal settlement balances into a zero-server read-only guest link hash.
 * Never includes personal income, budget, savings goals, or unrelated ledger rows.
 */
export function encodeGuestPayload({ vaultLabel, payeeName, payeeUpi = '', balances, expiresAtMs }) {
  const safePayload = {
    v: 1,
    l: String(vaultLabel || 'Shared balances').slice(0, 60),
    p: String(payeeName || 'Payee').slice(0, 40),
    u: String(payeeUpi || '').slice(0, 80),
    e: Number(expiresAtMs) || Date.now() + 14 * 86400 * 1000,
    b: (Array.isArray(balances) ? balances : []).slice(0, 30).map((t) => ({
      f: String(t.from || '').slice(0, 40),
      t: String(t.to || '').slice(0, 40),
      a: Number(t.amountPaise) || 0,
    })).filter((t) => t.f && t.t && Number.isSafeInteger(t.a) && t.a > 0),
  };
  return toBase64Url(JSON.stringify(safePayload));
}

export function decodeGuestPayload(token) {
  try {
    if (typeof token !== 'string' || token.length < 4 || token.length > 4096) return null;
    const raw = JSON.parse(fromBase64Url(token));
    if (!raw || raw.v !== 1 || !Array.isArray(raw.b)) return null;
    if (typeof raw.e !== 'number' || !Number.isFinite(raw.e) || raw.e <= 0) return null;
    if (raw.e < Date.now()) {
      return { expired: true, vaultLabel: sanitizeUnicodeText(raw.l || 'Shared balances', 60) };
    }
    return {
      expired: false,
      vaultLabel: sanitizeUnicodeText(raw.l || 'Shared balances', 60),
      payeeName: sanitizeUnicodeText(raw.p || 'Payee', 40),
      payeeUpi: sanitizeUnicodeText(raw.u || '', 80),
      expiresAtMs: raw.e,
      balances: raw.b
        .filter((x) => x && typeof x.f === 'string' && typeof x.t === 'string' && Number.isSafeInteger(x.a) && x.a > 0)
        .slice(0, 30)
        .map((x) => ({
          from: sanitizeUnicodeText(x.f, 40),
          to: sanitizeUnicodeText(x.t, 40),
          amountPaise: x.a,
        }))
        .filter((x) => x.from && x.to),
    };
  } catch {
    return null;
  }
}
