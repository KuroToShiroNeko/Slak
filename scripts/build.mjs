import fs from 'node:fs';
import path from 'node:path';

const distDir = path.resolve('dist');
fs.rmSync(distDir, { recursive: true, force: true });
fs.mkdirSync(path.join(distDir, 'core'), { recursive: true });

// Copy lean read-only Guest Web Link companion assets
for (const file of ['index.html', 'styles.css', 'parser.mjs', 'guest.mjs', 'manifest.webmanifest']) {
  fs.copyFileSync(path.join('app', file), path.join(distDir, file));
}

// Copy single-source-of-truth tested core modules
for (const file of ['ledger.mjs', 'split-graph.mjs', 'safe-to-spend.mjs', 'redaction.mjs']) {
  fs.copyFileSync(path.join('src', 'core', file), path.join(distDir, 'core', file));
}

const indexHtml = fs.readFileSync(path.join(distDir, 'index.html'), 'utf8');
if (/cdn\.tailwindcss\.com|fonts\.googleapis\.com|fonts\.gstatic\.com|iconify|dicebear|placehold\.co/i.test(indexHtml)) {
  throw new Error('BUILD_FAIL: Prohibited external CDN or font origin found in dist/index.html');
}

const guestJs = fs.readFileSync(path.join(distDir, 'guest.mjs'), 'utf8');
if (/Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh|innerHTML/i.test(guestJs)) {
  throw new Error('BUILD_FAIL: Stock sample data or innerHTML found in dist/guest.mjs');
}

fs.writeFileSync(path.join(distDir, '.nojekyll'), '');

const files = fs.readdirSync(distDir, { recursive: true });
let totalBytes = 0;
for (const f of files) {
  const full = path.join(distDir, f);
  if (fs.statSync(full).isFile()) totalBytes += fs.statSync(full).size;
}
console.log(`Built Guest Web Link dist/ (${files.length} entries, ${(totalBytes / 1024).toFixed(1)} KB total).`);
