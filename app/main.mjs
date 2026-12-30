import {
  buildSplitExpenseEntry,
  buildCompensatingRefund,
  isDuplicateNotification,
  validateJournalEntry,
} from './core/ledger.mjs';
import {
  splitEqualPaise,
  splitBySharesPaise,
  simplifyDebts,
  buildUpiPayUri,
} from './core/split-graph.mjs';
import { calculateSafeToSpendPaise } from './core/safe-to-spend.mjs';
import {
  parseExpenseInput,
  formatInr,
  getInitials,
  encodeGuestPayload,
  decodeGuestPayload,
} from './parser.mjs';

const STORAGE_KEY = 'slak.ledger.v1';
const SCHEMA_VERSION = 1;

function createEmptyState() {
  return {
    schemaVersion: SCHEMA_VERSION,
    profile: null,
    budget: {
      incomePaise: 0,
      fixedBillsPaise: 0,
      savingsGoalPaise: 0,
      remainingDays: 30,
      cycleStartMs: Date.now(),
    },
    consents: {
      age18Plus: false,
      dedupGuard: true,
    },
    entries: [],
    goals: [],
    envelopes: [],
    autoRules: [],
  };
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createEmptyState();
    const parsed = JSON.parse(raw);
    if (!parsed || parsed.schemaVersion !== SCHEMA_VERSION || !Array.isArray(parsed.entries)) {
      return createEmptyState();
    }
    return {
      ...createEmptyState(),
      ...parsed,
      budget: { ...createEmptyState().budget, ...(parsed.budget || {}) },
      consents: { ...createEmptyState().consents, ...(parsed.consents || {}) },
      goals: Array.isArray(parsed.goals) ? parsed.goals : [],
      envelopes: Array.isArray(parsed.envelopes) ? parsed.envelopes : [],
      autoRules: Array.isArray(parsed.autoRules) ? parsed.autoRules : [],
    };
  } catch {
    return createEmptyState();
  }
}

function saveState() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

function uid(prefix) {
  if (crypto && typeof crypto.randomUUID === 'function') {
    return `${prefix}_${crypto.randomUUID()}`;
  }
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
}

function rupeesToPaise(val) {
  const num = Number(val);
  if (!Number.isFinite(num) || num < 0) return null;
  return Math.round(num * 100);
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

let state = loadState();
let activeView = state.profile ? 'pulse' : 'setup';
let activeFilter = 'ALL';
let splitMode = 'equal';
let customSplitValues = {};
let lastDedupKey = null;
let deleteArmedUntil = 0;
let toastTimer = null;

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

function showToast(msg) {
  const toast = $('#toast');
  const live = $('#live-region');
  if (live) live.textContent = msg;
  if (!toast) return;
  toast.textContent = msg;
  toast.classList.add('is-visible');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove('is-visible'), 2600);
}

function switchView(view) {
  activeView = view;
  for (const panel of $$('.view-panel')) {
    panel.classList.toggle('is-active', panel.id === `view-${view}`);
  }
  for (const tab of $$('.nav-tab')) {
    if (tab.dataset.nav === view) tab.setAttribute('aria-current', 'page');
    else tab.removeAttribute('aria-current');
  }
  if (view === 'pulse') renderPulse();
  if (view === 'split') renderSplitPreview();
  if (view === 'forecast') renderForecast();
  if (view === 'privacy') renderPrivacy();
  const main = $('#main-content');
  if (main) main.focus({ preventScroll: true });
}

function computeBalances() {
  const cycleStart = state.budget.cycleStartMs || 0;
  let cycleSpentPaise = 0;
  let cycleIncomePaise = 0;
  const memberNetPaise = {};
  const categoryTotals = {};
  const reversedIds = new Set(
    state.entries.filter((e) => e.reversesEntryId).map((e) => e.reversesEntryId)
  );

  for (const entry of state.entries) {
    const inCycle = entry.occurredAtMs >= cycleStart;
    for (const line of entry.lines) {
      if (line.accountId.startsWith('exp:')) {
        const net = line.debitPaise - line.creditPaise;
        if (inCycle) {
          cycleSpentPaise += net;
          const cat = line.accountId.slice(4);
          categoryTotals[cat] = (categoryTotals[cat] || 0) + net;
        }
      } else if (line.accountId.startsWith('inc:') && inCycle) {
        cycleIncomePaise += line.creditPaise - line.debitPaise;
      } else if (line.accountId.startsWith('recv:')) {
        const friend = line.accountId.slice(5);
        memberNetPaise[friend] = (memberNetPaise[friend] || 0) + (line.debitPaise - line.creditPaise);
      }
    }
  }

  let owedToYouPaise = 0;
  let youOwePaise = 0;
  const debtMap = {};
  let selfNet = 0;
  for (const [friend, bal] of Object.entries(memberNetPaise)) {
    if (bal === 0) continue;
    debtMap[friend] = -bal;
    selfNet += bal;
    if (bal > 0) owedToYouPaise += bal;
    else youOwePaise += -bal;
  }

  const selfName = state.profile?.name || 'You';
  let simplified = [];
  if (selfNet !== 0 || Object.keys(debtMap).length > 0) {
    debtMap[selfName] = (debtMap[selfName] || 0) + selfNet;
    simplified = simplifyDebts(debtMap);
  }

  const safe = calculateSafeToSpendPaise({
    incomePaise: state.budget.incomePaise,
    fixedBillsPaise: state.budget.fixedBillsPaise,
    savingsGoalPaise: state.budget.savingsGoalPaise,
    spentToDatePaise: Math.max(0, cycleSpentPaise),
    remainingDays: state.budget.remainingDays,
  });

  return {
    cycleSpentPaise,
    cycleIncomePaise,
    owedToYouPaise,
    youOwePaise,
    memberNetPaise,
    simplified,
    categoryTotals,
    reversedIds,
    safe,
  };
}

function renderHeader() {
  const cycleEl = $('#topbar-cycle');
  if (!cycleEl) return;
  if (!state.profile) {
    cycleEl.textContent = 'First-time setup';
    return;
  }
  cycleEl.textContent = `${state.budget.remainingDays}d left in cycle`;
}

function renderPulse() {
  renderHeader();
  const data = computeBalances();
  const safeEl = $('#pulse-daily-safe');
  const badgeEl = $('#pulse-status-badge');
  const poolEl = $('#pulse-pool-summary');

  safeEl.textContent = formatInr(data.safe.dailySafePaise);
  safeEl.classList.toggle('is-over', data.safe.status === 'OVER_BUDGET');

  if (!state.profile) {
    badgeEl.className = 'badge badge-neutral';
    badgeEl.textContent = 'Setup required';
    poolEl.textContent = 'Complete setup to compute Safe-to-Spend.';
  } else if (data.safe.status === 'OVER_BUDGET') {
    badgeEl.className = 'badge badge-negative';
    badgeEl.textContent = 'Over budget';
    poolEl.textContent = `${formatInr(data.safe.poolPaise)} remaining across ${data.safe.effectiveDays} days`;
  } else if (data.safe.status === 'EXACT_ZERO') {
    badgeEl.className = 'badge badge-neutral';
    badgeEl.textContent = 'At zero';
    poolEl.textContent = `₹0 discretionary buffer left for ${data.safe.effectiveDays} days`;
  } else {
    badgeEl.className = 'badge badge-positive';
    badgeEl.textContent = 'Steady pace';
    poolEl.textContent = `${formatInr(data.safe.poolPaise)} safe over ${data.safe.effectiveDays} days`;
  }

  $('#pulse-owed-you').textContent = formatInr(data.owedToYouPaise, { showPlus: true });
  $('#pulse-you-owe').textContent = data.youOwePaise > 0 ? formatInr(-data.youOwePaise) : '₹0';

  // Simplified debts list
  const debtsList = $('#debts-list');
  debtsList.replaceChildren();
  if (data.simplified.length === 0) {
    debtsList.append(el('p', { class: 'text-xs text-dim', text: 'No open IOUs. Split a bill in the Split tab to see simplified settlements.' }));
  } else {
    for (const t of data.simplified) {
      const actions = el('div', { class: 'row-wrap' });
      const settleBtn = el('button', { type: 'button', class: 'btn btn-secondary btn-sm', text: 'Mark settled' });
      settleBtn.addEventListener('click', () => recordSettlement(t));
      actions.append(settleBtn);

      if (state.profile?.upiHandle && t.to === (state.profile?.name || 'You')) {
        try {
          const uri = buildUpiPayUri({
            vpa: state.profile.upiHandle,
            payeeName: state.profile.name,
            amountPaise: t.amountPaise,
            note: `Slak settlement from ${t.from}`,
          });
          const copyBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', text: 'Copy UPI link' });
          copyBtn.addEventListener('click', async () => {
            try {
              await navigator.clipboard.writeText(uri);
              showToast('Copied upi://pay link.');
            } catch {
              showToast(uri);
            }
          });
          actions.append(copyBtn);
        } catch {
          // Invalid optional UPI handle already blocked on save
        }
      }

      debtsList.append(
        el('div', { class: 'entry-item', style: 'flex-direction: column; gap: 10px;' }, [
          el('div', { class: 'row-between', style: 'width: 100%;' }, [
            el('div', { style: 'display:flex; align-items:center; gap:10px; min-width:0;' }, [
              el('span', { class: 'avatar-mono', role: 'img', 'aria-label': t.from, text: getInitials(t.from) }),
              el('div', { class: 'min-w-0' }, [
                el('p', { class: 'text-sm font-semibold truncate', text: `${t.from} → ${t.to}` }),
                el('p', { class: 'text-xs text-dim', text: 'Simplified settlement' }),
              ]),
            ]),
            el('span', { class: 'stat-value text-positive', style: 'font-size:1rem;', text: formatInr(t.amountPaise) }),
          ]),
          actions,
        ])
      );
    }
  }

  // Activity feed (with filter tabs + expandable double-entry journal inspector)
  const actList = $('#activity-list');
  actList.replaceChildren();
  const visible = [...state.entries]
    .sort((a, b) => b.occurredAtMs - a.occurredAtMs)
    .filter((e) => activeFilter === 'ALL' || e.entryKind === activeFilter);
  $('#activity-count').textContent = `${visible.length} ${visible.length === 1 ? 'entry' : 'entries'}`;

  if (visible.length === 0) {
    const emptyBtn = el('button', { type: 'button', class: 'btn btn-primary btn-sm', text: 'Log your first entry' });
    emptyBtn.addEventListener('click', () => switchView('split'));
    actList.append(
      el('div', { class: 'card-dashed stack-sm', style: 'align-items:flex-start;' }, [
        el('p', { class: 'text-sm font-semibold', text: activeFilter === 'ALL' ? 'Your ledger is empty' : 'No entries match this filter' }),
        el('p', { class: 'text-xs text-muted', text: activeFilter === 'ALL' ? 'Zero stock entries are pre-loaded. Add a real expense, split, or income inflow to start tracking.' : 'Switch filter to All or log a new transaction.' }),
        emptyBtn,
      ])
    );
  } else {
    for (const entry of visible.slice(0, 40)) {
      const isReversed = data.reversedIds.has(entry.id);
      const isSplit = entry.entryKind === 'SPLIT_EXPENSE';
      const isTransfer = entry.entryKind === 'INTERNAL_TRANSFER';
      const isIncome = entry.entryKind === 'INCOME';
      const isRefund = entry.entryKind === 'COMPENSATING_REFUND';
      const personalNet = entry.lines
        .filter((l) => l.accountId.startsWith('exp:'))
        .reduce((acc, l) => acc + l.debitPaise - l.creditPaise, 0);

      let displayAmt = formatInr(entry.totalPaise);
      let amtClass = 'stat-value';
      if (isIncome) {
        displayAmt = formatInr(entry.totalPaise, { showPlus: true });
        amtClass += ' text-positive';
      } else if (isRefund) {
        displayAmt = formatInr(entry.totalPaise, { showPlus: true });
        amtClass += ' text-positive';
      } else if (isTransfer) {
        displayAmt = formatInr(entry.totalPaise);
        amtClass += ' text-muted';
      } else {
        displayAmt = formatInr(-(isSplit ? personalNet : entry.totalPaise));
        amtClass += ' text-negative';
      }

      const tagLabel = isRefund
        ? 'Refund'
        : isTransfer
        ? 'Transfer'
        : isIncome
        ? 'Income'
        : entry.entryKind === 'SETTLEMENT'
        ? 'Settlement'
        : isSplit
        ? `Split · Paid ${formatInr(entry.totalPaise)}`
        : entry.category || 'Expense';

      const rightCol = el('div', { style: 'display:flex; flex-direction:column; align-items:flex-end; gap:6px; flex-shrink:0;' }, [
        el('span', { class: amtClass, style: 'font-size:1rem;', text: displayAmt }),
      ]);

      if (!isReversed && !isRefund && entry.entryKind !== 'SETTLEMENT') {
        const refBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', style: 'min-height:48px; padding:0 10px;', text: 'Refund' });
        refBtn.addEventListener('click', () => {
          const refund = buildCompensatingRefund(entry, {
            id: uid('je'),
            idempotencyKey: uid('idem'),
            occurredAtMs: Date.now(),
          });
          state.entries.push({ ...refund, category: entry.category || 'Refund' });
          saveState();
          showToast('Posted immutable compensating refund.');
          renderPulse();
        });
        rightCol.append(refBtn);
      } else if (isReversed) {
        rightCol.append(el('span', { class: 'badge badge-neutral', text: 'Refunded' }));
      }

      const journalBox = el('div', { class: 'code-block stack-sm', style: 'display:none; gap:4px; margin-top:6px;' }, [
        el('div', { class: 'text-dim', text: `ID: ${entry.id} · Key: ${entry.idempotencyKey.slice(0, 18)}…` }),
        ...entry.lines.map((l) => el('div', { class: 'row-between' }, [
          el('span', { text: `${l.debitPaise > 0 ? 'DR' : 'CR'} ${l.accountId}` }),
          el('span', { text: formatInr(l.debitPaise > 0 ? l.debitPaise : l.creditPaise) }),
        ])),
      ]);
      const inspectBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', style: 'min-height:48px; padding:0 10px;', text: 'Journal' });
      inspectBtn.addEventListener('click', () => {
        journalBox.style.display = journalBox.style.display === 'none' ? 'flex' : 'none';
      });

      actList.append(
        el('article', { class: 'entry-item', style: 'flex-direction:column; gap:8px;' }, [
          el('div', { style: 'display:flex; align-items:flex-start; gap:12px; width:100%;' }, [
            el('span', {
              class: `accent-stripe ${isIncome || isRefund ? 'stripe-positive' : isTransfer ? 'stripe-accent' : 'stripe-negative'}`,
              'aria-hidden': 'true',
            }),
            el('div', { class: 'flex-1 min-w-0 stack-sm', style: 'gap:4px;' }, [
              el('p', { class: 'text-sm font-semibold truncate', text: entry.merchantDisplay }),
              el('div', { class: 'row-wrap' }, [
                el('span', { class: 'badge badge-neutral', text: tagLabel }),
                el('span', { class: 'text-xs text-dim mono', text: new Date(entry.occurredAtMs).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) }),
                inspectBtn,
              ]),
            ]),
            rightCol,
          ]),
          journalBox,
        ])
      );
    }
  }

  // Sinking funds
  const goalsList = $('#goals-list');
  goalsList.replaceChildren();
  if (state.goals.length === 0) {
    goalsList.append(el('p', { class: 'text-xs text-dim', text: 'No sinking fund goals yet. Create one above to track trip or emergency savings.' }));
  } else {
    for (const goal of state.goals) {
      const pct = Math.min(100, Math.round((goal.savedPaise / goal.targetPaise) * 100));
      const addBtn = el('button', { type: 'button', class: 'btn btn-secondary btn-sm', text: '+₹500' });
      addBtn.addEventListener('click', () => {
        goal.savedPaise = Math.min(goal.targetPaise, goal.savedPaise + 50000);
        saveState();
        showToast(`Added ₹500 to ${goal.name}.`);
        renderPulse();
      });
      goalsList.append(
        el('div', { class: 'card stack-sm' }, [
          el('div', { class: 'row-between' }, [
            el('div', { class: 'min-w-0' }, [
              el('p', { class: 'text-sm font-semibold truncate', text: goal.name }),
              el('p', { class: 'text-xs text-dim mono', text: `${formatInr(goal.savedPaise)} of ${formatInr(goal.targetPaise)} (${pct}%)` }),
            ]),
            addBtn,
          ]),
          el('div', { class: 'progress-track', role: 'progressbar', 'aria-valuenow': String(pct), 'aria-valuemin': '0', 'aria-valuemax': '100', 'aria-label': `${goal.name} progress` }, [
            el('div', { class: 'progress-fill', style: `width:${pct}%;` }),
          ]),
        ])
      );
    }
  }
}

function recordSettlement(transfer) {
  const selfName = state.profile?.name || 'You';
  const entry = validateJournalEntry({
    id: uid('je'),
    idempotencyKey: uid('idem'),
    entryKind: 'SETTLEMENT',
    merchantDisplay: `Settlement: ${transfer.from} → ${transfer.to}`,
    occurredAtMs: Date.now(),
    lines: transfer.to === selfName
      ? [
          { accountId: 'asset:bank', debitPaise: transfer.amountPaise, creditPaise: 0 },
          { accountId: `recv:${transfer.from}`, debitPaise: 0, creditPaise: transfer.amountPaise },
        ]
      : [
          { accountId: `recv:${transfer.to}`, debitPaise: transfer.amountPaise, creditPaise: 0 },
          { accountId: 'asset:bank', debitPaise: 0, creditPaise: transfer.amountPaise },
        ],
  });
  state.entries.push({ ...entry, category: 'Settlement' });
  saveState();
  showToast(`Settled ${formatInr(transfer.amountPaise)}.`);
  renderPulse();
}

function getSplitShares(parsed) {
  const allMembers = [state.profile?.name || 'You', ...parsed.participants];
  if (splitMode === 'equal') {
    return splitEqualPaise(parsed.amountPaise, allMembers);
  }
  if (splitMode === 'shares') {
    const weights = allMembers.map((id) => ({
      participantId: id,
      shares: Math.max(1, Math.round(Number(customSplitValues[id]) || 1)),
    }));
    return splitBySharesPaise(parsed.amountPaise, weights);
  }
  // Exact mode
  return allMembers.map((id) => ({
    participantId: id,
    sharePaise: Math.max(0, rupeesToPaise(customSplitValues[id] ?? 0) ?? 0),
  }));
}

function renderSplitPreview() {
  const kind = $('#entry-kind').value;
  const raw = $('#nlp-input').value;
  const preview = $('#parsed-preview');
  const splitBox = $('#split-controls');
  const customFields = $('#custom-split-fields');
  const dedupBox = $('#dedup-warning');
  preview.replaceChildren();
  customFields.replaceChildren();
  dedupBox.style.display = 'none';

  const parsed = parseExpenseInput(raw, state.autoRules);
  if (!raw.trim()) {
    splitBox.style.display = 'none';
    return;
  }
  if (!parsed.ok) {
    splitBox.style.display = 'none';
    preview.append(el('p', { class: 'text-xs text-negative', text: parsed.error }));
    return;
  }

  preview.append(
    el('div', { class: 'row-wrap' }, [
      el('span', { class: 'badge badge-positive mono', text: formatInr(parsed.amountPaise) }),
      el('span', { class: 'badge badge-neutral', text: parsed.description }),
      el('span', { class: 'badge badge-neutral', text: kind === 'EXPENSE' ? parsed.category : kind.replace('_', ' ') }),
    ])
  );

  // 60-second duplicate notification check
  if (state.consents.dedupGuard) {
    const alerts = state.entries.map((e) => ({ amountPaise: e.totalPaise, eventEpochS: Math.floor(e.occurredAtMs / 1000) }));
    const dup = isDuplicateNotification(alerts, { amountPaise: parsed.amountPaise, eventEpochS: Math.floor(Date.now() / 1000) });
    if (dup) {
      dedupBox.style.display = 'flex';
      $('#dedup-text').textContent = `Duplicate alert guard: an entry of ${formatInr(parsed.amountPaise)} was logged within the last 60s. Click submit again only if intentional.`;
    }
  }

  if (kind === 'EXPENSE' && parsed.participants.length > 0) {
    splitBox.style.display = 'flex';
    const allMembers = [state.profile?.name || 'You', ...parsed.participants];
    if (splitMode !== 'equal') {
      for (const m of allMembers) {
        const input = el('input', {
          class: 'input mono',
          type: 'number',
          inputmode: 'decimal',
          min: splitMode === 'shares' ? '1' : '0',
          step: splitMode === 'shares' ? '1' : '0.01',
          value: customSplitValues[m] !== undefined ? String(customSplitValues[m]) : (splitMode === 'shares' ? '1' : ''),
          placeholder: splitMode === 'shares' ? '1' : '0.00',
        });
        input.addEventListener('input', () => {
          customSplitValues[m] = input.value;
          updateSplitSummaryOnly(parsed);
        });
        customFields.append(
          el('div', { class: 'row-between' }, [
            el('span', { class: 'text-sm font-semibold', text: m }),
            el('div', { style: 'width: 140px;' }, [input]),
          ])
        );
      }
    }
    updateSplitSummaryOnly(parsed);
  } else {
    splitBox.style.display = 'none';
  }
}

function updateSplitSummaryOnly(parsed) {
  const shares = getSplitShares(parsed);
  const myShare = shares[0]?.sharePaise || 0;
  const recv = parsed.amountPaise - myShare;
  $('#preview-net-spend').textContent = formatInr(myShare);
  $('#preview-receivable').textContent = formatInr(recv, { showPlus: true });
}

function renderForecast() {
  const data = computeBalances();
  $('#forecast-net-spend').textContent = formatInr(Math.max(0, data.cycleSpentPaise));
  $('#forecast-income').textContent = formatInr(Math.max(0, data.cycleIncomePaise));

  const box = $('#category-breakdown');
  box.replaceChildren();
  const rows = Object.entries(data.categoryTotals).filter(([, v]) => v > 0).sort((a, b) => b[1] - a[1]);
  if (rows.length === 0) {
    box.append(el('p', { class: 'text-xs text-dim', text: 'No personal expenses in this cycle yet. Log an expense to see live category shares.' }));
  } else {
    const total = rows.reduce((s, [, v]) => s + v, 0);
    for (const [cat, val] of rows) {
      const pct = Math.round((val / total) * 100);
      box.append(
        el('div', { class: 'stack-sm', style: 'gap:6px;' }, [
          el('div', { class: 'row-between' }, [
            el('span', { class: 'text-sm font-semibold', text: cat }),
            el('span', { class: 'text-xs text-muted mono', text: `${formatInr(val)} · ${pct}%` }),
          ]),
          el('div', { class: 'progress-track', role: 'progressbar', 'aria-valuenow': String(pct), 'aria-valuemin': '0', 'aria-valuemax': '100', 'aria-label': `${cat} share` }, [
            el('div', { class: 'progress-fill is-positive', style: `width:${pct}%;` }),
          ]),
        ])
      );
    }
  }

  // Category envelopes
  const envBox = $('#envelopes-list');
  envBox.replaceChildren();
  if (state.envelopes.length === 0) {
    envBox.append(el('p', { class: 'text-xs text-dim', text: 'No category caps configured yet.' }));
  } else {
    for (const env of state.envelopes) {
      const spent = Math.max(0, data.categoryTotals[env.category] || 0);
      const pct = Math.min(100, Math.round((spent / env.capPaise) * 100));
      const over = spent > env.capPaise;
      const delBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', text: 'Remove' });
      delBtn.addEventListener('click', () => {
        state.envelopes = state.envelopes.filter((x) => x.id !== env.id);
        saveState();
        renderForecast();
      });
      envBox.append(
        el('div', { class: 'stack-sm', style: 'gap:6px;' }, [
          el('div', { class: 'row-between' }, [
            el('div', { class: 'min-w-0' }, [
              el('span', { class: 'text-sm font-semibold', text: env.category }),
              el('p', { class: `text-xs mono ${over ? 'text-negative' : 'text-muted'}`, text: `${formatInr(spent)} / ${formatInr(env.capPaise)}${over ? ' · Over cap' : ''}` }),
            ]),
            delBtn,
          ]),
          el('div', { class: 'progress-track', role: 'progressbar', 'aria-valuenow': String(pct), 'aria-valuemin': '0', 'aria-valuemax': '100', 'aria-label': `${env.category} envelope` }, [
            el('div', { class: `progress-fill ${over ? 'is-negative' : 'is-positive'}`, style: `width:${pct}%;` }),
          ]),
        ])
      );
    }
  }

  // Custom merchant auto-rules
  const ruleBox = $('#rules-list');
  ruleBox.replaceChildren();
  if (state.autoRules.length === 0) {
    ruleBox.append(el('p', { class: 'text-xs text-dim', text: 'No custom rules yet. Add one to override default keyword categorization.' }));
  } else {
    for (const r of state.autoRules) {
      const delBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', text: 'Remove' });
      delBtn.addEventListener('click', () => {
        state.autoRules = state.autoRules.filter((x) => x.id !== r.id);
        saveState();
        renderForecast();
      });
      ruleBox.append(
        el('div', { class: 'row-between entry-item', style: 'padding:10px 14px; align-items:center;' }, [
          el('span', { class: 'text-xs', text: `If contains "${r.keyword}" → ${r.category}` }),
          delBtn,
        ])
      );
    }
  }
}

function renderGuestView(token) {
  const payload = decodeGuestPayload(token);
  const box = $('#guest-balances');
  box.replaceChildren();
  if (!payload) {
    $('#guest-heading').textContent = 'Invalid guest link';
    $('#guest-subtitle').textContent = 'This settlement link appears malformed or truncated.';
  } else if (payload.expired) {
    $('#guest-heading').textContent = payload.vaultLabel;
    $('#guest-subtitle').textContent = 'This read-only settlement link has expired.';
  } else {
    $('#guest-heading').textContent = payload.vaultLabel;
    $('#guest-subtitle').textContent = `Read-only balance snapshot · Expires ${new Date(payload.expiresAtMs).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}. Zero personal budget data shared.`;
    for (const b of payload.balances) {
      const rowActions = el('div', { class: 'row-wrap' });
      if (payload.payeeUpi && b.to === payload.payeeName) {
        try {
          const uri = buildUpiPayUri({
            vpa: payload.payeeUpi,
            payeeName: payload.payeeName,
            amountPaise: b.amountPaise,
            note: `Slak settlement: ${payload.vaultLabel}`,
          });
          rowActions.append(el('a', { href: uri, class: 'btn btn-primary btn-sm', text: `Pay ${formatInr(b.amountPaise)} via UPI` }));
          const copyBtn = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', text: 'Copy UPI URI' });
          copyBtn.addEventListener('click', async () => {
            try { await navigator.clipboard.writeText(uri); showToast('Copied upi://pay link.'); } catch { showToast(uri); }
          });
          rowActions.append(copyBtn);
        } catch {
          // Skip invalid VPA safely
        }
      }
      box.append(
        el('div', { class: 'entry-item', style: 'flex-direction:column; gap:10px;' }, [
          el('div', { class: 'row-between', style: 'width:100%;' }, [
            el('div', { style: 'display:flex; align-items:center; gap:10px; min-width:0;' }, [
              el('span', { class: 'avatar-mono', role: 'img', 'aria-label': b.from, text: getInitials(b.from) }),
              el('span', { class: 'text-sm font-semibold truncate', text: `${b.from} → ${b.to}` }),
            ]),
            el('span', { class: 'stat-value text-accent', style: 'font-size:1.1rem;', text: formatInr(b.amountPaise) }),
          ]),
          rowActions,
        ])
      );
    }
  }
  switchView('guest');
}

function renderPrivacy() {
  const name = state.profile?.name || 'Local User';
  $('#profile-name').textContent = name;
  $('#profile-upi').textContent = state.profile?.upiHandle || 'No UPI handle set';
  $('#profile-avatar').textContent = getInitials(name);
  $('#profile-avatar').setAttribute('aria-label', `${name} avatar`);
  for (const btn of $$('.switch[data-consent]')) {
    btn.setAttribute('aria-checked', String(Boolean(state.consents[btn.dataset.consent])));
  }
}

function downloadFile(filename, content, mime) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

// ---------- Event Listeners ----------

$('#setup-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  for (const id of ['name', 'upi', 'income', 'bills', 'savings', 'days', 'age']) {
    $(`#err-setup-${id}`).textContent = '';
    const inp = $(`#setup-${id}`);
    if (inp) inp.removeAttribute('aria-invalid');
  }

  const name = $('#setup-name').value.trim();
  const upi = $('#setup-upi').value.trim();
  const incomePaise = rupeesToPaise($('#setup-income').value);
  const billsPaise = rupeesToPaise($('#setup-bills').value || 0);
  const savingsPaise = rupeesToPaise($('#setup-savings').value || 0);
  const days = Math.round(Number($('#setup-days').value));
  const ageOk = $('#setup-age').checked;

  let firstInvalid = null;
  const fail = (id, msg) => {
    $(`#err-setup-${id}`).textContent = msg;
    const inp = $(`#setup-${id}`);
    if (inp) {
      inp.setAttribute('aria-invalid', 'true');
      if (!firstInvalid) firstInvalid = inp;
    }
  };

  if (!name) fail('name', 'Enter a display name.');
  if (upi && !/^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,32}$/.test(upi)) fail('upi', 'Use a valid UPI handle like name@bank.');
  if (incomePaise === null) fail('income', 'Enter a valid non-negative amount.');
  if (billsPaise === null) fail('bills', 'Enter a valid non-negative amount.');
  if (savingsPaise === null) fail('savings', 'Enter a valid non-negative amount.');
  if (!Number.isSafeInteger(days) || days < 1 || days > 365) fail('days', 'Enter 1 to 365 days.');
  if (!ageOk) fail('age', 'Confirm the 18+ DPDP consent to continue.');

  if (firstInvalid) {
    firstInvalid.focus();
    return;
  }

  state.profile = { name, upiHandle: upi.toLowerCase(), createdAtMs: state.profile?.createdAtMs || Date.now() };
  state.budget = {
    incomePaise,
    fixedBillsPaise: billsPaise,
    savingsGoalPaise: savingsPaise,
    remainingDays: days,
    cycleStartMs: state.budget.cycleStartMs || Date.now(),
  };
  state.consents.age18Plus = true;
  saveState();
  showToast('Local ledger ready.');
  switchView('pulse');
});

for (const btn of ['#btn-edit-budget', '#btn-open-budget-settings']) {
  $(btn).addEventListener('click', () => {
    if (state.profile) {
      $('#setup-name').value = state.profile.name;
      $('#setup-upi').value = state.profile.upiHandle || '';
      $('#setup-income').value = (state.budget.incomePaise / 100).toString();
      $('#setup-bills').value = (state.budget.fixedBillsPaise / 100).toString();
      $('#setup-savings').value = (state.budget.savingsGoalPaise / 100).toString();
      $('#setup-days').value = String(state.budget.remainingDays);
      $('#setup-age').checked = Boolean(state.consents.age18Plus);
    }
    switchView('setup');
  });
}

$('#entry-kind').addEventListener('change', renderSplitPreview);
$('#nlp-input').addEventListener('input', () => {
  lastDedupKey = null;
  $('#err-entry').textContent = '';
  $('#nlp-input').removeAttribute('aria-invalid');
  renderSplitPreview();
});

for (const btn of $$('.seg-btn')) {
  btn.addEventListener('click', () => {
    splitMode = btn.dataset.mode;
    for (const b of $$('.seg-btn')) b.setAttribute('aria-selected', String(b === btn));
    renderSplitPreview();
  });
}

$('#entry-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const kind = $('#entry-kind').value;
  const parsed = parseExpenseInput($('#nlp-input').value, state.autoRules);
  if (!parsed.ok) {
    $('#err-entry').textContent = parsed.error;
    $('#nlp-input').setAttribute('aria-invalid', 'true');
    $('#nlp-input').focus();
    return;
  }

  // 60-second duplicate warning confirmation gate
  if (state.consents.dedupGuard) {
    const alerts = state.entries.map((e) => ({ amountPaise: e.totalPaise, eventEpochS: Math.floor(e.occurredAtMs / 1000) }));
    const dup = isDuplicateNotification(alerts, { amountPaise: parsed.amountPaise, eventEpochS: Math.floor(Date.now() / 1000) });
    const sig = `${parsed.amountPaise}:${parsed.description}`;
    if (dup && lastDedupKey !== sig) {
      lastDedupKey = sig;
      renderSplitPreview();
      showToast('Duplicate detected within 60s. Submit again to confirm.');
      return;
    }
  }
  lastDedupKey = null;

  const now = Date.now();
  let entry;
  if (kind === 'INCOME') {
    entry = validateJournalEntry({
      id: uid('je'),
      idempotencyKey: uid('idem'),
      entryKind: 'INCOME',
      merchantDisplay: parsed.description,
      occurredAtMs: now,
      lines: [
        { accountId: 'asset:bank', debitPaise: parsed.amountPaise, creditPaise: 0 },
        { accountId: 'inc:general', debitPaise: 0, creditPaise: parsed.amountPaise },
      ],
    });
  } else if (kind === 'INTERNAL_TRANSFER') {
    entry = validateJournalEntry({
      id: uid('je'),
      idempotencyKey: uid('idem'),
      entryKind: 'INTERNAL_TRANSFER',
      merchantDisplay: parsed.description,
      occurredAtMs: now,
      lines: [
        { accountId: 'liab:card', debitPaise: parsed.amountPaise, creditPaise: 0 },
        { accountId: 'asset:bank', debitPaise: 0, creditPaise: parsed.amountPaise },
      ],
    });
  } else if (parsed.participants.length > 0) {
    const shares = getSplitShares(parsed);
    const sum = shares.reduce((a, b) => a + b.sharePaise, 0);
    if (sum !== parsed.amountPaise) {
      $('#err-entry').textContent = `Exact split must sum to ${formatInr(parsed.amountPaise)} (currently ${formatInr(sum)}).`;
      return;
    }
    const personalShare = shares[0].sharePaise;
    const lines = [];
    if (personalShare > 0) lines.push({ accountId: `exp:${parsed.category}`, debitPaise: personalShare, creditPaise: 0 });
    for (let i = 1; i < shares.length; i++) {
      if (shares[i].sharePaise > 0) {
        lines.push({ accountId: `recv:${shares[i].participantId}`, debitPaise: shares[i].sharePaise, creditPaise: 0 });
      }
    }
    lines.push({ accountId: 'asset:bank', debitPaise: 0, creditPaise: parsed.amountPaise });
    entry = validateJournalEntry({
      id: uid('je'),
      idempotencyKey: uid('idem'),
      entryKind: 'SPLIT_EXPENSE',
      merchantDisplay: parsed.description,
      occurredAtMs: now,
      lines,
    });
  } else {
    entry = buildSplitExpenseEntry({
      id: uid('je'),
      idempotencyKey: uid('idem'),
      paidFromAccount: 'asset:bank',
      expenseAccount: `exp:${parsed.category}`,
      receivableAccount: 'recv:none',
      totalPaidPaise: parsed.amountPaise,
      personalSharePaise: parsed.amountPaise,
      merchantDisplay: parsed.description,
      occurredAtMs: now,
    });
    entry = { ...entry, entryKind: 'EXPENSE' };
  }

  state.entries.push({ ...entry, category: parsed.category });
  customSplitValues = {};
  $('#nlp-input').value = '';
  saveState();
  showToast(`Posted ${formatInr(parsed.amountPaise)}.`);
  switchView('pulse');
});

$('#btn-toggle-goal-form').addEventListener('click', () => {
  const f = $('#goal-form');
  f.style.display = f.style.display === 'none' ? 'flex' : 'none';
});

$('#goal-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const name = $('#goal-name').value.trim();
  const targetPaise = rupeesToPaise($('#goal-target').value);
  if (!name || !targetPaise || targetPaise <= 0) {
    showToast('Enter a goal name and positive target.');
    return;
  }
  state.goals.push({ id: uid('goal'), name: name.slice(0, 60), targetPaise, savedPaise: 0 });
  $('#goal-name').value = '';
  $('#goal-target').value = '';
  $('#goal-form').style.display = 'none';
  saveState();
  showToast(`Created goal "${name}".`);
  renderPulse();
});

$('#btn-start-fresh').addEventListener('click', () => {
  state.budget.cycleStartMs = Date.now();
  saveState();
  showToast('Started a fresh budget cycle. Ledger history preserved.');
  renderForecast();
});

for (const btn of $$('.switch[data-consent]')) {
  btn.addEventListener('click', () => {
    const key = btn.dataset.consent;
    state.consents[key] = !state.consents[key];
    btn.setAttribute('aria-checked', String(state.consents[key]));
    saveState();
    showToast('Consent preference saved locally.');
  });
}

$('#btn-export-csv').addEventListener('click', () => {
  const header = 'id,date,kind,merchant,category,total_inr,idempotency_key\n';
  const rows = state.entries.map((e) => [
    e.id,
    new Date(e.occurredAtMs).toISOString(),
    e.entryKind,
    `"${String(e.merchantDisplay).replaceAll('"', '""')}"`,
    `"${String(e.category || '').replaceAll('"', '""')}"`,
    (e.totalPaise / 100).toFixed(2),
    e.idempotencyKey,
  ].join(','));
  downloadFile('slak-ledger.csv', header + rows.join('\n'), 'text/csv;charset=utf-8');
  showToast('Exported CSV.');
});

$('#btn-export-json').addEventListener('click', () => {
  downloadFile('slak-backup.json', JSON.stringify(state, null, 2), 'application/json');
  showToast('Downloaded JSON backup.');
});

$('#restore-file').addEventListener('change', async (ev) => {
  const file = ev.target.files?.[0];
  if (!file) return;
  try {
    const parsed = JSON.parse(await file.text());
    if (!parsed || parsed.schemaVersion !== SCHEMA_VERSION || !Array.isArray(parsed.entries)) {
      throw new Error('Schema mismatch');
    }
    for (const e of parsed.entries) validateJournalEntry(e);
    state = parsed;
    saveState();
    showToast('Backup restored and verified.');
    switchView(state.profile ? 'pulse' : 'setup');
  } catch {
    showToast('Invalid backup file. Existing data untouched.');
  } finally {
    ev.target.value = '';
  }
});

$('#btn-delete-all').addEventListener('click', () => {
  const now = Date.now();
  if (now > deleteArmedUntil) {
    deleteArmedUntil = now + 5000;
    $('#btn-delete-all').textContent = 'Tap again within 5s to confirm permanent wipe';
    setTimeout(() => {
      if (Date.now() > deleteArmedUntil) $('#btn-delete-all').textContent = 'Delete local ledger & keys';
    }, 5100);
    return;
  }
  localStorage.removeItem(STORAGE_KEY);
  state = createEmptyState();
  deleteArmedUntil = 0;
  $('#btn-delete-all').textContent = 'Delete local ledger & keys';
  showToast('All local data permanently deleted.');
  switchView('setup');
});

for (const tab of $$('.nav-tab')) {
  tab.addEventListener('click', () => {
    if (!state.profile && tab.dataset.nav !== 'privacy') {
      showToast('Complete quick setup first.');
      switchView('setup');
      return;
    }
    switchView(tab.dataset.nav);
  });
}

$('#btn-fab-add').addEventListener('click', () => {
  if (!state.profile) {
    showToast('Complete quick setup first.');
    switchView('setup');
    return;
  }
  switchView('split');
  $('#nlp-input').focus();
});

$('#btn-guest-exit').addEventListener('click', () => {
  history.replaceState(null, '', location.pathname);
  switchView(state.profile ? 'pulse' : 'setup');
});

$('#btn-share-guest').addEventListener('click', async () => {
  const data = computeBalances();
  if (data.simplified.length === 0) {
    showToast('No open balances to share yet.');
    return;
  }
  const token = encodeGuestPayload({
    vaultLabel: `${state.profile?.name || 'Slak'} shared balances`,
    payeeName: state.profile?.name || 'You',
    payeeUpi: state.profile?.upiHandle || '',
    balances: data.simplified,
    expiresAtMs: Date.now() + 14 * 86400 * 1000,
  });
  const url = `${location.origin}${location.pathname}#guest=${token}`;
  try {
    await navigator.clipboard.writeText(url);
    showToast('Copied zero-account guest link (expires in 14d).');
  } catch {
    showToast('Guest link generated in address bar.');
    location.hash = `guest=${token}`;
  }
});

for (const fbtn of $$('[data-filter]')) {
  fbtn.addEventListener('click', () => {
    activeFilter = fbtn.dataset.filter;
    for (const b of $$('[data-filter]')) {
      const active = b === fbtn;
      b.setAttribute('aria-selected', String(active));
      b.className = active ? 'badge badge-accent' : 'badge badge-neutral';
    }
    renderPulse();
  });
}

$('#btn-toggle-env-form').addEventListener('click', () => {
  const f = $('#envelope-form');
  f.style.display = f.style.display === 'none' ? 'flex' : 'none';
});

$('#envelope-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const category = $('#env-category').value.trim();
  const capPaise = rupeesToPaise($('#env-cap').value);
  if (!category || !capPaise || capPaise <= 0) {
    showToast('Enter a category and positive monthly cap.');
    return;
  }
  state.envelopes = state.envelopes.filter((x) => x.category.toLowerCase() !== category.toLowerCase());
  state.envelopes.push({ id: uid('env'), category: category.slice(0, 40), capPaise });
  $('#env-category').value = '';
  $('#env-cap').value = '';
  $('#envelope-form').style.display = 'none';
  saveState();
  showToast(`Saved envelope for ${category}.`);
  renderForecast();
});

$('#btn-toggle-rule-form').addEventListener('click', () => {
  const f = $('#rule-form');
  f.style.display = f.style.display === 'none' ? 'flex' : 'none';
});

$('#rule-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const keyword = $('#rule-keyword').value.trim();
  const category = $('#rule-category').value.trim();
  if (!keyword || !category) {
    showToast('Enter both keyword and target category.');
    return;
  }
  state.autoRules.push({ id: uid('rule'), keyword: keyword.slice(0, 40), category: category.slice(0, 40) });
  $('#rule-keyword').value = '';
  $('#rule-category').value = '';
  $('#rule-form').style.display = 'none';
  saveState();
  showToast(`Added rule: "${keyword}" → ${category}.`);
  renderForecast();
});

if (location.hash.startsWith('#guest=')) {
  renderGuestView(location.hash.slice(7));
} else {
  switchView(activeView);
}
