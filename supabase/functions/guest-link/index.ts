// Slak Read-Only Guest Settlement Link Edge Function (Supabase / Deno)
// Hardened invariants:
//   - Zero hardcoded secrets (runtime env only).
//   - Pinned @supabase/supabase-js via supabase/functions/deno.json.
//   - Rejects query-string tokens (?token=...) so bearer secrets stay out of CDN/proxy logs.
//   - Accepts POST JSON { token } or GET with X-Guest-Token / Authorization: Bearer.
//   - Bounded request body, strict response headers, payload validation, defense-in-depth rate limit.

import { createClient } from '@supabase/supabase-js';

const MAX_BODY_BYTES = 2048;
const RATE_WINDOW_MS = 60_000;
const RATE_MAX_REQ = 60;
const RATE_BUCKET = new Map<string, { count: number; resetAt: number }>();

const SECURITY_HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'Content-Security-Policy': "default-src 'none'; frame-ancestors 'none'",
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
  'X-Frame-Options': 'DENY',
};

function logSecurityEvent(event: string, correlationId: string, status: number): void {
  console.warn(JSON.stringify({ event, correlationId, status, ts: new Date().toISOString() }));
}

function isRateLimited(req: Request): boolean {
  // Defense-in-depth per-isolate limit (pair with Edge/WAF rate limits in production).
  const key = (req.headers.get('cf-connecting-ip') ?? req.headers.get('x-real-ip') ?? 'global').slice(0, 64);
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
  return new Response(JSON.stringify(body), { status, headers: SECURITY_HEADERS });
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

async function sha256Hex(raw: string): Promise<string> {
  const bytes = new TextEncoder().encode(raw);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function isSafeGuestPayload(v: unknown): v is Record<string, unknown> {
  if (!v || typeof v !== 'object' || Array.isArray(v)) return false;
  const obj = v as Record<string, unknown>;
  return obj.v === 1 && Array.isArray(obj.b) && obj.b.length <= 30;
}

Deno.serve(async (req: Request): Promise<Response> => {
  const correlationId = crypto.randomUUID();
  if (req.method !== 'GET' && req.method !== 'POST') {
    return jsonResponse({ code: 'METHOD_NOT_ALLOWED', message: 'Use POST or GET with header token', correlationId, retryable: false }, 405);
  }
  if (isRateLimited(req)) {
    logSecurityEvent('guest_link.rate_limited', correlationId, 429);
    return jsonResponse({ code: 'RATE_LIMITED', message: 'Too many requests', correlationId, retryable: true }, 429);
  }

  const url = new URL(req.url);
  if (url.searchParams.has('token')) {
    logSecurityEvent('guest_link.query_token_rejected', correlationId, 400);
    return jsonResponse({ code: 'INVALID_TOKEN_TRANSPORT', message: 'Send token in request body (POST) or X-Guest-Token header', correlationId, retryable: false }, 400);
  }

  let token = '';
  if (req.method === 'POST') {
    const rawBody = await readBoundedText(req, MAX_BODY_BYTES);
    if (rawBody === null) {
      return jsonResponse({ code: 'PAYLOAD_TOO_LARGE', message: 'Request body too large', correlationId, retryable: false }, 413);
    }
    try {
      const parsed = JSON.parse(rawBody) as Record<string, unknown>;
      token = typeof parsed?.token === 'string' ? parsed.token.trim() : '';
    } catch {
      return jsonResponse({ code: 'INVALID_JSON', message: 'Malformed JSON body', correlationId, retryable: false }, 400);
    }
  } else {
    const headerToken = req.headers.get('X-Guest-Token');
    const authHeader = req.headers.get('Authorization');
    if (headerToken) token = headerToken.trim();
    else if (authHeader?.startsWith('Bearer ')) token = authHeader.slice(7).trim();
  }

  if (token.length < 16 || token.length > 256) {
    return jsonResponse({ code: 'INVALID_TOKEN', message: 'Malformed guest token', correlationId, retryable: false }, 400);
  }

  const supabaseUrl = Deno.env.get('SUPABASE_URL');
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  if (!supabaseUrl || !serviceKey) {
    logSecurityEvent('guest_link.misconfigured', correlationId, 500);
    return jsonResponse({ code: 'SERVER_MISCONFIGURED', message: 'Missing runtime env', correlationId, retryable: false }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } });
  const tokenHash = await sha256Hex(token);

  const { data: link, error } = await supabase
    .from('guest_links')
    .select('expires_at_ms, revoked, payload_json')
    .eq('token_sha256', tokenHash)
    .maybeSingle();

  if (error || !link) {
    logSecurityEvent('guest_link.not_found', correlationId, 404);
    return jsonResponse({ code: 'GUEST_LINK_NOT_FOUND', message: 'Link not found', correlationId, retryable: false }, 404);
  }
  if (link.revoked) {
    logSecurityEvent('guest_link.revoked', correlationId, 410);
    return jsonResponse({ code: 'GUEST_LINK_REVOKED', message: 'Link was revoked', correlationId, retryable: false }, 410);
  }
  if (typeof link.expires_at_ms !== 'number' || link.expires_at_ms < Date.now()) {
    logSecurityEvent('guest_link.expired', correlationId, 410);
    return jsonResponse({ code: 'GUEST_LINK_EXPIRED', message: 'Link expired', correlationId, retryable: false }, 410);
  }
  if (!isSafeGuestPayload(link.payload_json)) {
    logSecurityEvent('guest_link.invalid_payload', correlationId, 500);
    return jsonResponse({ code: 'INVALID_PAYLOAD', message: 'Stored guest payload is invalid', correlationId, retryable: false }, 500);
  }

  // Returns ONLY minimal settlement balances (zero personal ledger data)
  return jsonResponse(link.payload_json, 200);
});
