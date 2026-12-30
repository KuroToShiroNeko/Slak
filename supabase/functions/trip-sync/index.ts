// Slak Append-Only Trip Vault Sync Edge Function (Supabase / Deno)
// Hardened invariants:
//   - Pinned @supabase/supabase-js via supabase/functions/deno.json.
//   - Strict JWT auth forwarded to PostgreSQL RLS.
//   - Bounded request body (16 KB), duplicate member_ref rejection, 24h future skew cap.
//   - Full security headers, scrubbed DB errors, defense-in-depth rate limit, structured audit logs.

import { createClient } from '@supabase/supabase-js';

const ALLOWED_EVENTS = new Set(['SPLIT_CREATED', 'SETTLEMENT_RECORDED', 'REFUND_RECORDED']);
const VAULT_ID_RE = /^[A-Za-z0-9._:-]{1,64}$/;
const MAX_BODY_BYTES = 16_384;
const MAX_FUTURE_SKEW_MS = 86_400_000;
const RATE_WINDOW_MS = 60_000;
const RATE_MAX_REQ = 120;
const RATE_BUCKET = new Map<string, { count: number; resetAt: number }>();

const HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'Content-Security-Policy': "default-src 'none'; frame-ancestors 'none'",
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
  'X-Frame-Options': 'DENY',
};

function logSecurityEvent(event: string, correlationId: string, status: number, extra: Record<string, string> = {}): void {
  console.warn(JSON.stringify({ event, correlationId, status, ts: new Date().toISOString(), ...extra }));
}

function isRateLimited(req: Request, userKey = ''): boolean {
  const ip = (req.headers.get('cf-connecting-ip') ?? req.headers.get('x-real-ip') ?? 'global').slice(0, 64);
  const key = userKey ? `u:${userKey}` : `ip:${ip}`;
  const now = Date.now();
  const entry = RATE_BUCKET.get(key);
  if (!entry || entry.resetAt <= now) {
    if (RATE_BUCKET.size > 10_000) RATE_BUCKET.clear();
    RATE_BUCKET.set(key, { count: 1, resetAt: now + RATE_WINDOW_MS });
    return false;
  }
  entry.count += 1;
  return entry.count > RATE_MAX_REQ;
}

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), { status, headers: HEADERS });
}

async function readBoundedText(req: Request, maxBytes: number): Promise<string | null> {
  const declared = Number(req.headers.get('content-length') ?? '0');
  if (Number.isFinite(declared) && declared > maxBytes) return null;
  const reader = req.body?.getReader();
  if (!reader) return '';
  const chunks: Uint8Array[] = [];
  let total = 0;
  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.byteLength;
    if (total > maxBytes) {
      await reader.cancel();
      return null;
    }
    chunks.push(value);
  }
  const merged = new Uint8Array(total);
  let offset = 0;
  for (const c of chunks) {
    merged.set(c, offset);
    offset += c.byteLength;
  }
  return new TextDecoder().decode(merged);
}

function isValidSafePositiveInt(v: unknown, max = 10_000_000_000): v is number {
  return typeof v === 'number' && Number.isSafeInteger(v) && v >= 1 && v <= max;
}

Deno.serve(async (req: Request): Promise<Response> => {
  const correlationId = crypto.randomUUID();
  if (req.method !== 'POST') {
    return jsonResponse({ code: 'METHOD_NOT_ALLOWED', message: 'Use POST', correlationId, retryable: false }, 405);
  }
  if (isRateLimited(req)) {
    logSecurityEvent('trip_sync.rate_limited_ip', correlationId, 429);
    return jsonResponse({ code: 'RATE_LIMITED', message: 'Too many requests', correlationId, retryable: true }, 429);
  }

  const authHeader = req.headers.get('Authorization');
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    logSecurityEvent('trip_sync.missing_auth', correlationId, 401);
    return jsonResponse({ code: 'UNAUTHORIZED', message: 'Bearer JWT required', correlationId, retryable: false }, 401);
  }

  const supabaseUrl = Deno.env.get('SUPABASE_URL');
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY');
  if (!supabaseUrl || !anonKey) {
    logSecurityEvent('trip_sync.misconfigured', correlationId, 500);
    return jsonResponse({ code: 'SERVER_MISCONFIGURED', message: 'Missing runtime env', correlationId, retryable: false }, 500);
  }

  const rawBody = await readBoundedText(req, MAX_BODY_BYTES);
  if (rawBody === null) {
    return jsonResponse({ code: 'PAYLOAD_TOO_LARGE', message: 'Request body exceeds 16 KB limit', correlationId, retryable: false }, 413);
  }

  let body: Record<string, unknown>;
  try {
    const parsed = JSON.parse(rawBody);
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error('not_object');
    body = parsed as Record<string, unknown>;
  } catch {
    return jsonResponse({ code: 'INVALID_JSON', message: 'Malformed JSON body', correlationId, retryable: false }, 400);
  }

  const idempotencyKey = typeof body.idempotency_key === 'string' ? body.idempotency_key.trim() : '';
  const tripVaultId = typeof body.trip_vault_id === 'string' ? body.trip_vault_id.trim() : '';
  const eventType = typeof body.event_type === 'string' ? body.event_type : '';
  const shares = Array.isArray(body.shares) ? body.shares : [];

  if (idempotencyKey.length < 8 || idempotencyKey.length > 128) {
    return jsonResponse({ code: 'INVALID_IDEMPOTENCY_KEY', message: 'idempotency_key must be 8..128 chars', correlationId, retryable: false }, 400);
  }
  if (!VAULT_ID_RE.test(tripVaultId) || !ALLOWED_EVENTS.has(eventType)) {
    return jsonResponse({ code: 'INVALID_EVENT', message: 'Invalid trip_vault_id or event_type', correlationId, retryable: false }, 400);
  }
  if (
    !isValidSafePositiveInt(body.amount_paise) ||
    !isValidSafePositiveInt(body.occurred_at_ms, Date.now() + MAX_FUTURE_SKEW_MS)
  ) {
    return jsonResponse({ code: 'INVALID_AMOUNT', message: 'amount_paise and occurred_at_ms must be valid positive integers within bounds', correlationId, retryable: false }, 400);
  }
  if (shares.length < 1 || shares.length > 50) {
    return jsonResponse({ code: 'SPLIT_SUM_MISMATCH', message: 'shares must contain 1..50 items', correlationId, retryable: false }, 400);
  }

  let shareSum = 0;
  const seenMembers = new Set<string>();
  const sanitizedShares: Array<{ member_ref: string; share_paise: number }> = [];
  for (const s of shares) {
    const rec = s as Record<string, unknown>;
    const memberRef = typeof rec?.member_ref === 'string' ? rec.member_ref.trim() : '';
    const val = rec?.share_paise;
    if (!memberRef || memberRef.length > 64 || seenMembers.has(memberRef) || typeof val !== 'number' || !Number.isSafeInteger(val) || val < 0) {
      return jsonResponse({ code: 'SPLIT_SUM_MISMATCH', message: 'Each share requires a unique member_ref (1..64) and non-negative integer share_paise', correlationId, retryable: false }, 400);
    }
    seenMembers.add(memberRef);
    shareSum += val;
    if (!Number.isSafeInteger(shareSum)) {
      return jsonResponse({ code: 'INVALID_AMOUNT', message: 'Share sum overflow', correlationId, retryable: false }, 400);
    }
    sanitizedShares.push({ member_ref: memberRef, share_paise: val });
  }
  if (shareSum !== body.amount_paise) {
    return jsonResponse({ code: 'SPLIT_SUM_MISMATCH', message: 'SUM(shares) must equal amount_paise', correlationId, retryable: false }, 400);
  }

  // Forward user JWT so PostgreSQL RLS policies strictly enforce vault membership
  const supabase = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authHeader } },
    auth: { persistSession: false },
  });

  const { data: userData, error: authErr } = await supabase.auth.getUser();
  if (authErr || !userData?.user) {
    logSecurityEvent('trip_sync.invalid_jwt', correlationId, 401);
    return jsonResponse({ code: 'UNAUTHORIZED', message: 'Invalid or expired JWT', correlationId, retryable: false }, 401);
  }
  if (isRateLimited(req, userData.user.id)) {
    logSecurityEvent('trip_sync.rate_limited_user', correlationId, 429);
    return jsonResponse({ code: 'RATE_LIMITED', message: 'Too many requests', correlationId, retryable: true }, 429);
  }

  const { error: insertErr } = await supabase.from('trip_events').insert({
    idempotency_key: idempotencyKey,
    trip_vault_id: tripVaultId,
    actor_user_id: userData.user.id,
    event_type: eventType,
    amount_paise: body.amount_paise,
    currency: typeof body.currency === 'string' && /^[A-Z]{3}$/.test(body.currency) ? body.currency : 'INR',
    occurred_at_ms: body.occurred_at_ms,
    shares_json: sanitizedShares,
  });

  if (insertErr) {
    if (insertErr.code === '23505') {
      return jsonResponse({ code: 'DUPLICATE_IDEMPOTENCY_KEY', message: 'Already recorded', correlationId, retryable: false }, 409);
    }
    logSecurityEvent('trip_sync.insert_rejected', correlationId, 403, { pgCode: String(insertErr.code ?? 'UNKNOWN') });
    return jsonResponse({ code: 'FORBIDDEN_OR_REJECTED', message: 'Event rejected by vault policy', correlationId, retryable: false }, 403);
  }

  return jsonResponse({ status: 'SYNCED', correlationId }, 201);
});
