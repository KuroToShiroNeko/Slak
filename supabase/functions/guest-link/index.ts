// Slak Read-Only Guest Settlement Link Edge Function (Supabase / Deno)
// Zero hardcoded secrets — reads SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY from runtime env.
// Verifies SHA-256(token) against guest_links (expires_at_ms > now && revoked == false).

import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';

const SECURITY_HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
  'X-Frame-Options': 'DENY',
};

async function sha256Hex(raw: string): Promise<string> {
  const bytes = new TextEncoder().encode(raw);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

Deno.serve(async (req: Request): Promise<Response> => {
  const correlationId = crypto.randomUUID();
  if (req.method !== 'GET') {
    return new Response(
      JSON.stringify({ code: 'METHOD_NOT_ALLOWED', message: 'Use GET', correlationId, retryable: false }),
      { status: 405, headers: SECURITY_HEADERS },
    );
  }

  const url = new URL(req.url);
  const token = (url.searchParams.get('token') ?? '').trim();
  if (token.length < 16 || token.length > 256) {
    return new Response(
      JSON.stringify({ code: 'INVALID_TOKEN', message: 'Malformed guest token', correlationId, retryable: false }),
      { status: 400, headers: SECURITY_HEADERS },
    );
  }

  const supabaseUrl = Deno.env.get('SUPABASE_URL');
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  if (!supabaseUrl || !serviceKey) {
    return new Response(
      JSON.stringify({ code: 'SERVER_MISCONFIGURED', message: 'Missing runtime env', correlationId, retryable: false }),
      { status: 500, headers: SECURITY_HEADERS },
    );
  }

  const supabase = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } });
  const tokenHash = await sha256Hex(token);

  const { data: link, error } = await supabase
    .from('guest_links')
    .select('trip_vault_id, expires_at_ms, revoked, payload_json')
    .eq('token_sha256', tokenHash)
    .maybeSingle();

  if (error || !link) {
    return new Response(
      JSON.stringify({ code: 'GUEST_LINK_NOT_FOUND', message: 'Link not found', correlationId, retryable: false }),
      { status: 404, headers: SECURITY_HEADERS },
    );
  }
  if (link.revoked) {
    return new Response(
      JSON.stringify({ code: 'GUEST_LINK_REVOKED', message: 'Link was revoked', correlationId, retryable: false }),
      { status: 410, headers: SECURITY_HEADERS },
    );
  }
  if (typeof link.expires_at_ms !== 'number' || link.expires_at_ms < Date.now()) {
    return new Response(
      JSON.stringify({ code: 'GUEST_LINK_EXPIRED', message: 'Link expired', correlationId, retryable: false }),
      { status: 410, headers: SECURITY_HEADERS },
    );
  }

  // Returns ONLY minimal settlement balances (zero personal ledger data)
  return new Response(JSON.stringify(link.payload_json), { status: 200, headers: SECURITY_HEADERS });
});
