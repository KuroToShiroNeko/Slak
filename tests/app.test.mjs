import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { parseExpenseInput, formatInr, getInitials } from '../app/parser.mjs';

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
  });

  it('formats INR and computes initials cleanly', () => {
    assert.equal(formatInr(120000), '₹1,200');
    assert.equal(formatInr(30050, { showPlus: true }), '+₹300.50');
    assert.equal(formatInr(-85000), '−₹850');
    assert.equal(getInitials('Rohan Mehta'), 'RM');
    assert.equal(getInitials('Arav'), 'AR');
  });
});

describe('app:production — zero stock data & CSP hygiene', () => {
  it('ships strict CSP, no runtime CDNs, and zero stock sample fixtures', () => {
    const html = fs.readFileSync('app/index.html', 'utf8');
    const js = fs.readFileSync('app/main.mjs', 'utf8');
    assert.match(html, /Content-Security-Policy/);
    assert.match(html, /name="referrer"\s+content="no-referrer"/);
    assert.doesNotMatch(html, /cdn\.tailwindcss\.com|iconify|dicebear|placehold\.co/i);
    assert.doesNotMatch(js, /innerHTML/);
    assert.doesNotMatch(js, /Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh/i);
    assert.doesNotMatch(html, /Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh/i);
  });
});
