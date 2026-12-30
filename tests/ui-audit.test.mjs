import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const DRAFTS = [
  'designs/pulse-home.html',
  'designs/smart-input.html',
  'designs/flow-forecast.html',
  'designs/profile.html',
  'designs/nav-perf-update.html',
  'designs/ledger.html',
  'designs/budget-hub.html',
  'designs/trip-vaults.html',
  'designs/guest-link.html',
  'designs/onboarding.html',
  'designs/sunday-pulse.html',
];

const COMPONENTS = [
  'designs/components/page-header.html',
  'designs/components/nlp-quick-bar.html',
  'designs/components/bottom-navigation.html',
];

const TW_OPACITY = new Set(['0','5','10','15','20','25','30','35','40','45','50','55','60','65','70','75','80','85','90','95','100']);

describe('ui-audit — drafts security, privacy, a11y & craft invariants', () => {
  for (const file of DRAFTS) {
    it(`${file} passes all strict UI, privacy, a11y & Tailwind gates`, () => {
      const s = fs.readFileSync(file, 'utf8');

      // Security & privacy gates
      assert.match(s, /name="referrer"\s+content="no-referrer"/, 'missing referrer=no-referrer');
      assert.doesNotMatch(s, /dicebear\.com|placehold\.co/i, 'third-party/placeholder avatar leak');
      assert.doesNotMatch(s, /<img[^>]+src="data:image\/svg\+xml/i, 'prefer pure HTML/CSS monogram over data-URI img (Superdesign sanitizer)');
      assert.doesNotMatch(s, /<body[^>]+class=/i, 'body must have no class per Superdesign contract');

      // Layout, motion & contrast bans
      assert.doesNotMatch(s, /transition-all|transition:\s*all/, 'transition-all banned');
      assert.doesNotMatch(s, /outline-none|outline:\s*none/, 'naked outline-none banned');
      assert.doesNotMatch(s, /100vh|h-screen|min-h-screen/, '100vh banned (use dvh/svh)');
      assert.doesNotMatch(s, /100vw/, '100vw banned');
      assert.doesNotMatch(s, /\bease-in\b(?!-out)/, 'ease-in banned');
      assert.doesNotMatch(s, /#64748B|#EF4444|#FF5C5C|#A8B8A8|#22C55E/i, 'legacy low-contrast color found');
      assert.doesNotMatch(s, /\bopacity-(?:40|50|60|85)\b/, 'contrast-degrading opacity class found');
      assert.doesNotMatch(s, /user-scalable\s*=\s*no/i, 'user-scalable=no banned');

      // Required modern standards
      assert.match(s, /viewport-fit=cover/);
      assert.match(s, /color-scheme:\s*dark/);
      assert.match(s, /prefers-reduced-motion:\s*reduce/);
      assert.match(s, /:focus-visible/);
      assert.match(s, /@media\s*\(hover:\s*hover\)/);
      assert.match(s, /in oklab/);

      // Tailwind v3 default opacity scale validity
      for (const m of s.matchAll(/(?:bg|text|border|ring)-\[[^\]]+\]\/(\d+)(?!\])/g)) {
        assert.ok(TW_OPACITY.has(m[1]), `invalid Tailwind v3 opacity ${m[0]}`);
      }

      // Unique descriptive <a> IDs + rel=noopener noreferrer on external links
      const ids = new Set();
      for (const [tag] of s.matchAll(/<a\b[^>]*>/gi)) {
        const idm = tag.match(/id="([^"]+)"/);
        assert.ok(idm, `<a> missing id: ${tag}`);
        assert.equal(ids.has(idm[1]), false, `duplicate <a> id: ${idm[1]}`);
        ids.add(idm[1]);
        if (/href="https:\/\//.test(tag)) {
          assert.match(tag, /rel="noopener noreferrer"/, `external <a> missing rel: ${tag}`);
        }
      }

      // <img> width/height/alt + offline data URI avatars
      for (const [tag] of s.matchAll(/<img\b[^>]*>/gi)) {
        assert.match(tag, /width=/, `<img> missing width: ${tag}`);
        assert.match(tag, /height=/, `<img> missing height: ${tag}`);
        assert.match(tag, /alt=/, `<img> missing alt: ${tag}`);
      }

      // <sd-component> JSON props valid & canonical https://p.superdesign.dev URLs
      for (const [, raw] of s.matchAll(/<sd-component[^>]*props="([^"]*)"/g)) {
        const decoded = raw.replace(/&quot;/g, '"');
        assert.doesNotThrow(() => JSON.parse(decoded), `invalid sd-component JSON: ${decoded}`);
        assert.doesNotMatch(decoded, /preview\.superdesign\.dev/, 'stale preview subdomain in props');
      }

      // No dangling aria-labelledby / label for
      const allIds = new Set([...s.matchAll(/\bid="([^"]+)"/g)].map((m) => m[1]));
      for (const m of s.matchAll(/aria-(?:labelledby|describedby)="([^"]+)"/g)) {
        for (const ref of m[1].split(/\s+/)) {
          assert.ok(allIds.has(ref), `dangling aria ref "${ref}"`);
        }
      }
      for (const m of s.matchAll(/\bfor="([^"]+)"/g)) {
        assert.ok(allIds.has(m[1]), `dangling label for="${m[1]}"`);
      }

      // Every <iconify-icon> carries aria-hidden="true" or aria-label
      for (const [tag] of s.matchAll(/<iconify-icon\b[^>]*>/g)) {
        assert.match(tag, /aria-hidden="true"|aria-label=/, `unlabeled icon: ${tag}`);
      }
    });
  }
});

describe('ui-audit — reusable components 48dp & privacy gates', () => {
  for (const file of COMPONENTS) {
    it(`${file} meets 48dp Android touch targets & zero PII leaks`, () => {
      const s = fs.readFileSync(file, 'utf8');
      assert.doesNotMatch(s, /dicebear\.com/i, 'third-party avatar leak in component');
      assert.doesNotMatch(s, /opacity-50/, 'low-contrast opacity-50 in component');
      assert.doesNotMatch(s, /cursor-pointer/, 'prefer semantic <button>/<a> over div cursor-pointer');
      assert.doesNotMatch(s, /min-h-\[44px\]|w-11 h-11/, 'upgrade touch targets to 48dp (48px / w-12 h-12)');
      for (const [tag] of s.matchAll(/<iconify-icon\b[^>]*>/g)) {
        assert.match(tag, /aria-hidden="true"|aria-label=/, `unlabeled icon: ${tag}`);
      }
    });
  }
});
