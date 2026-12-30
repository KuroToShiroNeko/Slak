import { buildUpiPayUri } from './core/split-graph.mjs';
import { decodeGuestPayload, formatInr, getInitials } from './parser.mjs';

const heading = document.getElementById('guest-heading');
const subtitle = document.getElementById('guest-subtitle');
const list = document.getElementById('guest-balances');
const toast = document.getElementById('toast');
let timer = null;

function showToast(msg) {
  toast.textContent = msg;
  toast.classList.add('is-visible');
  clearTimeout(timer);
  timer = setTimeout(() => toast.classList.remove('is-visible'), 2500);
}

function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v === null || v === undefined) continue;
    if (k === 'class') node.className = v;
    else if (k === 'text') node.textContent = v;
    else node.setAttribute(k, String(v));
  }
  for (const child of children) {
    if (child !== null && child !== undefined) node.append(child);
  }
  return node;
}

function renderFromHash() {
  list.replaceChildren();
  const hash = location.hash || '';
  if (!hash.startsWith('#guest=')) {
    return;
  }

  const payload = decodeGuestPayload(hash.slice(7));
  if (!payload) {
    heading.textContent = 'Invalid guest link';
    subtitle.textContent = 'This settlement link appears malformed or truncated.';
    return;
  }
  if (payload.expired) {
    heading.textContent = payload.vaultLabel;
    subtitle.textContent = 'This read-only settlement link has expired.';
    return;
  }

  heading.textContent = payload.vaultLabel;
  subtitle.textContent = `Expires ${new Date(payload.expiresAtMs).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}. Read-only view — zero personal ledger data included.`;

  for (const b of payload.balances) {
    const actions = el('div', { class: 'row-wrap' });
    if (payload.payeeUpi && b.to === payload.payeeName) {
      try {
        const uri = buildUpiPayUri({
          vpa: payload.payeeUpi,
          payeeName: payload.payeeName,
          amountPaise: b.amountPaise,
          note: `Slak settlement: ${payload.vaultLabel}`,
        });
        actions.append(el('a', { href: uri, class: 'btn btn-primary btn-sm', text: `Pay ${formatInr(b.amountPaise)} via UPI` }));
        const copyBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', text: 'Copy UPI link' });
        let copyResetTimer = null;
        copyBtn.addEventListener('click', async () => {
          try {
            await navigator.clipboard.writeText(uri);
            showToast('Copied upi://pay link.');
            const checkSvg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            checkSvg.setAttribute('width', '14');
            checkSvg.setAttribute('height', '14');
            checkSvg.setAttribute('viewBox', '0 0 24 24');
            checkSvg.setAttribute('aria-hidden', 'true');
            checkSvg.setAttribute('class', 'check-draw');
            const tick = document.createElementNS('http://www.w3.org/2000/svg', 'path');
            tick.setAttribute('pathLength', '1');
            tick.setAttribute('d', 'M5 13l4 4L19 7');
            checkSvg.appendChild(tick);
            copyBtn.replaceChildren(checkSvg, document.createTextNode('Copied'));
            clearTimeout(copyResetTimer);
            copyResetTimer = setTimeout(() => {
              copyBtn.replaceChildren(document.createTextNode('Copy UPI link'));
            }, 1800);
          } catch {
            showToast(uri);
          }
        });
        actions.append(copyBtn);
      } catch {
        // Ignore malformed optional VPA safely
      }
    }

    list.append(
      el('div', { class: 'entry-item', style: 'flex-direction:column; gap:10px;' }, [
        el('div', { class: 'row-between', style: 'width:100%;' }, [
          el('div', { style: 'display:flex; align-items:center; gap:10px; min-width:0;' }, [
            el('span', { class: 'avatar-mono', role: 'img', 'aria-label': b.from, text: getInitials(b.from) }),
            el('span', { class: 'text-sm font-semibold truncate', text: `${b.from} → ${b.to}` }),
          ]),
          el('span', { class: 'stat-value text-accent', style: 'font-size:1.1rem;', text: formatInr(b.amountPaise) }),
        ]),
        actions,
      ])
    );
  }
}

window.addEventListener('hashchange', renderFromHash);
renderFromHash();
