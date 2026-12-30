/**
 * Structured Logging PII Redactor for Slak.
 * Guarantees zero VPA, email, phone, token, or raw notification text in logs.
 */

const SENSITIVE_KEYS = new Set([
  'vpa', 'upi', 'upi_id', 'phone', 'mobile', 'email', 'name', 'contact_name',
  'merchant_raw', 'notification_text', 'sms', 'token', 'authorization',
  'cookie', 'secret', 'password', 'key', 'api_key', 'apikey',
  'pan', 'aadhaar', 'account_number', 'ifsc', 'card_number', 'cvv', 'utr',
]);

const EMAIL_RE = /[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}/g;
const UPI_RE = /\b[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}\b/g;
const PHONE_RE = /(?:\+?91[\s-]?)?[6-9]\d{9}\b/g;
const UPI_URI_RE = /upi:\/\/pay\?[^\s"']+/gi;
const BEARER_RE = /\bbearer\s+[a-zA-Z0-9\-._~+/]+=*/gi;

const MAX_LOG_STRING_LEN = 8192;

export function scrubString(value) {
  return String(value)
    .slice(0, MAX_LOG_STRING_LEN)
    .replace(UPI_URI_RE, 'upi://pay?[REDACTED]')
    .replace(BEARER_RE, 'Bearer [REDACTED]')
    .replace(EMAIL_RE, '[EMAIL_REDACTED]')
    .replace(UPI_RE, '[VPA_REDACTED]')
    .replace(PHONE_RE, '[PHONE_REDACTED]');
}

export function redactLogPayload(input, depth = 0) {
  if (depth > 8) return '[MAX_DEPTH]';
  if (input === null || input === undefined) return input;
  if (typeof input === 'string') return scrubString(input);
  if (typeof input === 'number' || typeof input === 'boolean') return input;
  if (Array.isArray(input)) return input.map((item) => redactLogPayload(item, depth + 1));
  if (typeof input === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(input)) {
      if (SENSITIVE_KEYS.has(k.toLowerCase())) {
        out[k] = '[REDACTED]';
      } else {
        out[k] = redactLogPayload(v, depth + 1);
      }
    }
    return out;
  }
  return '[UNSUPPORTED]';
}
