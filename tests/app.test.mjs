import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  parseExpenseInput,
  formatInr,
  getInitials,
  encodeGuestPayload,
  decodeGuestPayload,
} from '../app/parser.mjs';

describe('app:parser — NLP quick expense parsing', () => {
  it('parses amount, description, category, and unique participants', () => {
    const res = parseExpenseInput('1200 dinner split alice bob alice');
    assert.equal(res.ok, true);
    assert.equal(res.amountPaise, 120000);
    assert.equal(res.description, 'dinner');
    assert.equal(res.category, 'Food & dining');
    assert.deepEqual(res.participants, ['Alice', 'Bob']);
  });

  it('handles decimal rupees, currency symbols, and invalid inputs cleanly', () => {
    const res = parseExpenseInput('₹1,250.50 uber ride');
    assert.equal(res.ok, true);
    assert.equal(res.amountPaise, 125050);
    assert.equal(res.category, 'Transport');
    assert.deepEqual(res.participants, []);
    assert.equal(parseExpenseInput('').ok, false);
    assert.equal(parseExpenseInput('coffee with no amount').ok, false);
    assert.equal(parseExpenseInput('0 free').ok, false);
    assert.equal(parseExpenseInput('-500 dinner').ok, false);
  });

  it('formats INR and computes initials cleanly', () => {
    assert.equal(formatInr(120000), '₹1,200');
    assert.equal(formatInr(30050, { showPlus: true }), '+₹300.50');
    assert.equal(formatInr(-85000), '−₹850');
    assert.equal(getInitials('Rohan Mehta'), 'RM');
    assert.equal(getInitials('Arav'), 'AR');
  });

  it('applies user-defined IF-THEN merchant auto-rules with priority', () => {
    const res = parseExpenseInput('120 canteen snacks', [{ keyword: 'canteen', category: 'Campus Meals' }]);
    assert.equal(res.category, 'Campus Meals');
  });

  it('round-trips zero-account guest links and rejects expired/tampered tokens', () => {
    const token = encodeGuestPayload({
      vaultLabel: 'Weekend Trip',
      payeeName: 'Alice',
      payeeUpi: 'alice@okaxis',
      balances: [{ from: 'Bob', to: 'Alice', amountPaise: 50000 }],
      expiresAtMs: Date.now() + 60000,
    });
    const decoded = decodeGuestPayload(token);
    assert.equal(decoded.expired, false);
    assert.equal(decoded.vaultLabel, 'Weekend Trip');
    assert.equal(decoded.balances[0].amountPaise, 50000);

    const expired = encodeGuestPayload({
      vaultLabel: 'Old Trip',
      payeeName: 'Alice',
      balances: [{ from: 'Bob', to: 'Alice', amountPaise: 100 }],
      expiresAtMs: Date.now() - 1000,
    });
    assert.equal(decodeGuestPayload(expired).expired, true);
    assert.equal(decodeGuestPayload('not-valid-base64!!!'), null);
    assert.equal(decodeGuestPayload(Buffer.from(JSON.stringify({ v: 1, l: 'Bad', e: 0, b: [] })).toString('base64url')), null);

    // Strips invisible/bidi chars, NFKC-normalizes duplicates, and caps guest balance array at 30 items
    const unicodeRes = parseExpenseInput('500 lunch split Alice \uFF21lice\u200B Bob\u202E');
    assert.equal(unicodeRes.ok, true);
    assert.deepEqual(unicodeRes.participants, ['Alice', 'Bob']);
    assert.equal(parseExpenseInput(`${'x'.repeat(600)} 500 lunch`).ok, false);

    const many = Array.from({ length: 45 }, (_, i) => ({ f: `U${i}`, t: 'Host', a: 100 }));
    const bigToken = Buffer.from(JSON.stringify({ v: 1, l: 'Big\u200B', p: 'Host', e: Date.now() + 60000, b: many })).toString('base64url');
    const decodedBig = decodeGuestPayload(bigToken);
    assert.equal(decodedBig.balances.length, 30);
    assert.equal(decodedBig.vaultLabel, 'Big');
  });

  it('keeps Supabase schema, RLS, Edge Functions, and CI security gates intact', () => {
    const supaSchema = fs.readFileSync('spec/supabase_schema.sql', 'utf8');
    const rls = fs.readFileSync('spec/supabase_rls.sql', 'utf8');
    const guestFn = fs.readFileSync('supabase/functions/guest-link/index.ts', 'utf8');
    const syncFn = fs.readFileSync('supabase/functions/trip-sync/index.ts', 'utf8');
    const androidCi = fs.readFileSync('.github/workflows/android-ci.yml', 'utf8');
    const webCi = fs.readFileSync('.github/workflows/ci.yml', 'utf8');
    const pagesCi = fs.readFileSync('.github/workflows/deploy-pages.yml', 'utf8');

    assert.match(supaSchema, /payload_json\s+JSONB/);
    assert.match(supaSchema, /REVOKE ALL ON TABLE guest_links FROM anon, authenticated/i);
    assert.match(rls, /ALTER TABLE trip_events ENABLE ROW LEVEL SECURITY/);
    assert.doesNotMatch(guestFn, /esm\.sh/);
    assert.doesNotMatch(syncFn, /esm\.sh|insertErr\.message/);
    assert.match(syncFn, /Referrer-Policy/);
    assert.match(syncFn, /X-Frame-Options/);
    assert.doesNotMatch(androidCi + webCi + pagesCi, /uses:\s+[^\s@]+@v\d+/);
  });
});

describe('guest-link:production — zero stock data & CSP hygiene', () => {
  it('ships strict CSP, no runtime CDNs, no Google Fonts, no innerHTML, and zero stock sample fixtures', () => {
    const html = fs.readFileSync('app/index.html', 'utf8');
    const js = fs.readFileSync('app/guest.mjs', 'utf8');
    assert.match(html, /Content-Security-Policy/);
    assert.match(html, /name="referrer"\s+content="no-referrer"/);
    assert.doesNotMatch(html, /cdn\.tailwindcss\.com|fonts\.googleapis\.com|fonts\.gstatic\.com|iconify|dicebear|placehold\.co/i);
    assert.doesNotMatch(js, /innerHTML|localStorage/);
    assert.doesNotMatch(js, /Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh/i);
    assert.doesNotMatch(html, /Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh/i);
    const css = fs.readFileSync('app/styles.css', 'utf8');
    assert.doesNotMatch(css, /transition\s*:\s*all/i);
    assert.doesNotMatch(css, /scale\(0\)/i);
    assert.match(css, /prefers-reduced-motion:\s*reduce/);
    assert.match(css, /pointer:\s*fine/);
  });
});
