import fs from 'node:fs';
import path from 'node:path';

const distDir = path.resolve('dist');
fs.rmSync(distDir, { recursive: true, force: true });
fs.mkdirSync(path.join(distDir, 'core'), { recursive: true });

// Copy production web app assets
for (const file of ['index.html', 'styles.css', 'parser.mjs', 'main.mjs']) {
  fs.copyFileSync(path.join('app', file), path.join(distDir, file));
}

// Copy single-source-of-truth tested core engine modules
for (const file of ['ledger.mjs', 'split-graph.mjs', 'safe-to-spend.mjs', 'redaction.mjs']) {
  fs.copyFileSync(path.join('src', 'core', file), path.join(distDir, 'core', file));
}

// Re-check zero external JS CDNs & zero stock data identifiers in dist/
const indexHtml = fs.readFileSync(path.join(distDir, 'index.html'), 'utf8');
if (/cdn\.tailwindcss\.com|iconify|dicebear|placehold\.co/i.test(indexHtml)) {
  throw new Error('BUILD_FAIL: Prohibited runtime CDN or placeholder found in dist/index.html');
}

const mainJs = fs.readFileSync(path.join(distDir, 'main.mjs'), 'utf8');
if (/Swiggy|Uber|Chai Point|Rohan Mehta|Ladakh/i.test(mainJs)) {
  throw new Error('BUILD_FAIL: Stock sample data found in dist/main.mjs');
}

// Disable Jekyll on GitHub Pages
fs.writeFileSync(path.join(distDir, '.nojekyll'), '');

const files = fs.readdirSync(distDir, { recursive: true });
let totalBytes = 0;
for (const f of files) {
  const full = path.join(distDir, f);
  if (fs.statSync(full).isFile()) totalBytes += fs.statSync(full).size;
}
console.log(`Built dist/ (${files.length} entries, ${(totalBytes / 1024).toFixed(1)} KB total) — ready for GitHub Pages.`);
