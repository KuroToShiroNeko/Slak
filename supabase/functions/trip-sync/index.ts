// Slak Append-Only Trip Vault Sync Edge Function (Supabase / Deno)
// Strictly enforces JWT auth (Supabase RLS) + spec/api-contracts.json validation.
// Zero personal financial ledgers ever accepted or stored in Postgres.

import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';

const ALLOWED_EVENTS = new Set(['SPLIT_CREATED', 'SETTLEMENT_RECORDED', 'REFUND_RECORDED']);
const HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'X-Content-Type-Options': 'nosniff',
};

function isValidSafePositiveInt(v: unknown, max = 10_000_000_000): v is number {
  return typeof v === 'number' && Number.isSafeInteger(v) && v >= 1 && v <= max;
}

Deno.serve(async (req: Request): Promise<Response> => {
  const correlationId = crypto.randomUUID();
  if (req.method !== 'POST') {
    return new Response(
      JSON.stringify({ code: 'METHOD_NOT_ALLOWED', message: 'Use POST', correlationId, retryable: false }),
      { status: 405, headers: HEADERS },
    );
  }

  const authHeader = req.headers.get('Authorization');
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return new Response(
      JSON.stringify({ code: 'UNAUTHORIZED', message: 'Bearer JWT required', correlationId, retryable: false }),
      { status: 401, headers: HEADERS },
    );
  }

  const supabaseUrl = Deno.env.get('SUPABASE_URL');
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY');
  if (!supabaseUrl || !anonKey) {
    return new Response(
      JSON.stringify({ code: 'SERVER_MISCONFIGURED', message: 'Missing runtime env', correlationId, retryable: false }),
      { status: 500, headers: HEADERS },
    );
  }

  let body: Record<string, unknown>;
  try {
    body = await req.json();
  } catch {
    return new Response(
      JSON.stringify({ code: 'INVALID_JSON', message: 'Malformed JSON body', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }

  const idempotencyKey = typeof body.idempotency_key === 'string' ? body.idempotency_key.trim() : '';
  const tripVaultId = typeof body.trip_vault_id === 'string' ? body.trip_vault_id.trim() : '';
  const eventType = typeof body.event_type === 'string' ? body.event_type : '';
  const shares = Array.isArray(body.shares) ? body.shares : [];

  if (idempotencyKey.length < 8 || idempotencyKey.length > 128) {
    return new Response(
      JSON.stringify({ code: 'INVALID_IDEMPOTENCY_KEY', message: 'idempotency_key must be 8..128 chars', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }
  if (!tripVaultId || !ALLOWED_EVENTS.has(eventType)) {
    return new Response(
      JSON.stringify({ code: 'INVALID_EVENT', message: 'Invalid trip_vault_id or event_type', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }
  if (!isValidSafePositiveInt(body.amount_paise) || !isValidSafePositiveInt(body.occurred_at_ms, Number.MAX_SAFE_INTEGER)) {
    return new Response(
      JSON.stringify({ code: 'INVALID_AMOUNT', message: 'amount_paise and occurred_at_ms must be safe positive integers', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }
  if (shares.length < 1 || shares.length > 50) {
    return new Response(
      JSON.stringify({ code: 'SPLIT_SUM_MISMATCH', message: 'shares must contain 1..50 items', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }
  let shareSum = 0;
  for (const s of shares) {
    const rec = s as Record<string, unknown>;
    const memberRef = typeof rec?.member_ref === 'string' ? rec.member_ref.trim() : '';
    const val = rec?.share_paise;
    if (!memberRef || memberRef.length > 64 || typeof val !== 'number' || !Number.isSafeInteger(val) || val < 0) {
      return new Response(
        JSON.stringify({ code: 'SPLIT_SUM_MISMATCH', message: 'Each share requires valid member_ref (1..64) and non-negative integer share_paise', correlationId, retryable: false }),
        { status: 400, headers: HEADERS },
      );
    }
    shareSum += val;
    if (!Number.isSafeInteger(shareSum)) {
      return new Response(
        JSON.stringify({ code: 'INVALID_AMOUNT', message: 'Share sum overflow', correlationId, retryable: false }),
        { status: 400, headers: HEADERS },
      );
    }
  }
  if (shareSum !== body.amount_paise) {
    return new Response(
      JSON.stringify({ code: 'SPLIT_SUM_MISMATCH', message: 'SUM(shares) must equal amount_paise', correlationId, retryable: false }),
      { status: 400, headers: HEADERS },
    );
  }

  // Forward user JWT so PostgreSQL RLS policies strictly enforce vault membership
  const supabase = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authHeader } },
    auth: { persistSession: false },
  });

  const { data: userData, error: authErr } = await supabase.auth.getUser();
  if (authErr || !userData?.user) {
    return new Response(
      JSON.stringify({ code: 'UNAUTHORIZED', message: 'Invalid or expired JWT', correlationId, retryable: false }),
      { status: 401, headers: HEADERS },
    );
  }

  const { error: insertErr } = await supabase.from('trip_events').insert({
    idempotency_key: idempotencyKey,
    trip_vault_id: tripVaultId,
    actor_user_id: userData.user.id,
    event_type: eventType,
    amount_paise: body.amount_paise,
    currency: typeof body.currency === 'string' && /^[A-Z]{3}$/.test(body.currency) ? body.currency : 'INR',
    occurred_at_ms: body.occurred_at_ms,
    shares_json: shares,
  });

  if (insertErr) {
    if (insertErr.code === '23505') {
      return new Response(
        JSON.stringify({ code: 'DUPLICATE_IDEMPOTENCY_KEY', message: 'Already recorded', correlationId, retryable: false }),
        { status: 409, headers: HEADERS },
      );
    }
    return new Response(
      JSON.stringify({ code: 'FORBIDDEN_OR_REJECTED', message: insertErr.message, correlationId, retryable: false }),
      { status: 403, headers: HEADERS },
    );
  }

  return new Response(JSON.stringify({ status: 'SYNCED', correlationId }), { status: 201, headers: HEADERS });
});
