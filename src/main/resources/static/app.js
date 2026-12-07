/* TANROADS Revenue Billing System – browser client for the Spring Boot REST API. */
'use strict';

/* ---------- helpers ---------- */
const $ = id => document.getElementById(id);
const num = n => Math.round(Number(n) || 0).toLocaleString('en-US');
const fmt = n => 'TZS ' + num(n);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const dmy = d => { if (!d) return '—'; const [y, m, dd] = d.split('-'); return dd + ' ' + MONTHS[+m - 1] + ' ' + y; };
const LABEL = { ISSUED: 'Issued', PART_PAID: 'Part-paid', PAID: 'Paid', OVERDUE: 'Overdue', CANCELLED: 'Cancelled', ACTIVE: 'Active', PENDING_APPROVAL: 'Pending approval', SUSPENDED: 'Suspended', RETIRED: 'Retired', APPROVED: 'Approved', REJECTED: 'Rejected', DRAFT: 'Draft', UNMATCHED: 'Unmatched', RECONCILED: 'Reconciled', OWN_SOURCE: 'Own-source', ROADS_FUND: 'Roads Fund', DELIVERED: 'Delivered', FAILED: 'Failed', PENDING: 'Pending' };
const TONE = { PAID: 'good', ACTIVE: 'good', APPROVED: 'good', RECONCILED: 'good', ISSUED: 'info', DRAFT: 'info', OVERDUE: 'bad', RETIRED: 'bad', REJECTED: 'bad', CANCELLED: 'bad', PART_PAID: 'warn', PENDING_APPROVAL: 'warn', SUSPENDED: 'warn', UNMATCHED: 'warn', DELIVERED: 'good', FAILED: 'bad', PENDING: 'warn' };
const pill = s => `<span class="pill p-${TONE[s] || 'info'}">${LABEL[s] || esc(s)}</span>`;
const code = c => `<span class="code">${esc(c)}</span>`;

function toast(msg, isError) {
  const t = $('toast'); t.textContent = msg; t.style.borderLeftColor = isError ? 'var(--red)' : 'var(--green)';
  t.classList.add('show'); clearTimeout(t._h); t._h = setTimeout(() => t.classList.remove('show'), isError ? 6000 : 3500);
}
function csrfToken() { const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/); return m ? decodeURIComponent(m[1]) : ''; }

async function api(path, options = {}) {
  const res = await fetch(path, {
    credentials: 'same-origin', ...options,
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken(), ...(options.headers || {}) },
  });
  if (res.status === 401) { location.href = '/login'; throw new Error('Session expired'); }
  const isJson = (res.headers.get('content-type') || '').includes('json');
  const body = isJson ? await res.json() : null;
  if (!res.ok) throw new Error(body && body.error ? body.error : 'Request failed (' + res.status + ')');
  return body;
}
const post = (path, data) => api(path, { method: 'POST', body: JSON.stringify(data ?? {}) });

/** Runs an action, shows success or the server's error, then re-renders. */
async function act(fn, success) {
  try { const r = await fn(); if (success) toast(typeof success === 'function' ? success(r) : success); await render(); return r; }
  catch (e) { toast(e.message, true); }
}

/* ---------- state ---------- */
const st = {
  view: 'dashboard', me: null, today: null, sources: [], customers: [],
  src: 'RR', sub: null, showNewSub: false, showNewTariff: false,
  bill: null, filter: '', expand: {}, showNewCustomer: false,
  draft: { customerId: null, billDate: null, itemRef: '', src: 'RR', sub: null, cls: null, lines: [] },
};
const isMaker = () => st.me && st.me.roles.includes('MAKER');
const isChecker = () => st.me && st.me.roles.includes('CHECKER');
const allSubs = () => st.sources.flatMap(s => s.subSources);
const subBy = c => allSubs().find(x => x.code === c);
const tariffOn = (sub, date) => sub.tariffs.filter(t => t.status === 'APPROVED' && t.effectiveFrom <= date && (!t.effectiveTo || t.effectiveTo >= date)).at(-1);
const pendingCount = () => allSubs().reduce((a, s) => a + (s.status === 'PENDING_APPROVAL' ? 1 : 0) + s.tariffs.filter(t => t.status === 'PENDING_APPROVAL' && s.status !== 'PENDING_APPROVAL').length, 0);
async function loadCatalogue() { st.sources = await api('/api/sources'); }
async function loadCustomers() { st.customers = await api('/api/customers'); }

function go(view, extra = {}) { Object.assign(st, { view }, extra); render(); window.scrollTo(0, 0); }
function logout() { $('logoutCsrf').value = csrfToken(); $('logoutForm').submit(); }

/* ---------- chrome ---------- */
function chrome() {
  const items = [['dashboard', '▦', 'Dashboard'], ['sources', '☰', 'Revenue sources'], ['newbill', '＋', 'Create bill'], ['bills', '▤', 'Bills'], ['payments', '₸', 'Payments'], ['customers', '☺', 'Customers'], ['systems', '⇄', 'Connected systems'], ['reports', '▥', 'Reports']];
  const p = pendingCount();
  $('nav').innerHTML = '<div class="grp">Billing</div>' + items.map(([v, i, t]) =>
    `<a class="${st.view === v || (v === 'bills' && st.view === 'bill') ? 'on' : ''}" onclick="go('${v}')"><span class="ico">${i}</span><span class="t">${t}</span>${v === 'sources' && p ? `<span class="badge" title="Waiting for approval">${p}</span>` : ''}</a>`).join('');
  $('sysdate').textContent = st.today ? 'System date: ' + dmy(st.today) : '';
  $('user').innerHTML = st.me ? `<div class="who">${esc(st.me.username)}<span>${esc(st.me.displayName)}</span></div><button class="btn sm" onclick="logout()">Sign out</button>` : '';
}

/* ---------- views ---------- */
function billTable(list) {
  if (!list.length) return '<div class="empty">No bills.</div>';
  return `<table><tr><th>Bill no.</th><th>Control no.</th><th>Customer</th><th>Sub-sources</th><th>Bill date</th><th>Due</th><th class="n">Amount</th><th class="n">Balance</th><th>Status</th></tr>
  ${list.map(b => `<tr class="click" onclick="go('bill',{bill:'${esc(b.billNo)}'})"><td><b>${esc(b.billNo)}</b>${b.sourceSystem ? `<div class="hint">via ${esc(b.sourceSystem)}</div>` : ''}</td><td>${code(b.controlNumber)}</td><td>${esc(b.customerName)}</td><td>${b.subSourceCodes.map(code).join(' ')}</td><td>${dmy(b.billDate)}</td><td>${dmy(b.dueDate)}</td><td class="n">${num(b.total)}</td><td class="n">${num(b.balance)}</td><td>${pill(b.status)}</td></tr>`).join('')}</table>`;
}

async function vDashboard() {
  const d = await api('/api/dashboard'); st.today = d.today;
  const max = Math.max(...d.bySource.map(x => Number(x.billed)), 1);
  const rate = Number(d.billed) ? Math.round(d.collected / d.billed * 100) : 0;
  const fyLabel = d.fyStart.slice(0, 4) + '/' + String(+d.fyStart.slice(2, 4) + 1).padStart(2, '0');
  return `<h1>Revenue dashboard</h1><p class="lead">Financial year ${fyLabel} to date (${dmy(d.fyStart)} – ${dmy(d.today)}), all regions.</p>
  <div class="kpis">
   <div class="kpi g"><div class="l">Collected</div><div class="v">${fmt(d.collected)}</div><div class="s">${d.paymentCount} GePG payments</div></div>
   <div class="kpi"><div class="l">Billed</div><div class="v">${fmt(d.billed)}</div><div class="s">${d.billCount} bills issued</div></div>
   <div class="kpi a"><div class="l">Outstanding</div><div class="v">${fmt(d.outstanding)}</div><div class="s">${rate}% of billed collected</div></div>
   <div class="kpi r"><div class="l">Overdue bills</div><div class="v">${d.overdueCount}</div><div class="s">${fmt(d.overdueAmount)}</div></div>
  </div>
  <div class="row"><div class="card" style="flex:1.4;min-width:420px"><h2>Billed and collected by revenue source</h2>
   <div class="legend"><span><i style="background:#B9D7EC"></i>Billed</span><span><i style="background:var(--green)"></i>Collected</span></div>
   ${d.bySource.map(x => `<div class="bar"><div>${code(x.code)} ${esc(x.name)}</div><div class="t"><div class="b1" style="width:${x.billed / max * 100}%"></div><div class="b2" style="width:${x.collected / max * 100}%"></div></div><div style="text-align:right;font-size:12.5px">${num(x.collected)}<br><span style="color:var(--muted)">of ${num(x.billed)}</span></div></div>`).join('')}
  </div>
  <div class="card" style="flex:1;min-width:320px"><h2>Latest GePG payments</h2>${d.latestPayments.length ? `<table><tr><th>Receipt</th><th>Bill</th><th class="n">Amount</th></tr>
   ${d.latestPayments.map(p => `<tr class="click" onclick="go('bill',{bill:'${esc(p.billNo)}'})"><td>${esc(p.receiptNo)}<div class="hint">${dmy(p.paidOn)} · ${esc(p.channel)}</div></td><td>${esc(p.billNo)}</td><td class="n">${num(p.amount)}</td></tr>`).join('')}</table>` : '<div class="empty">No payments yet.</div>'}</div></div>
  <div class="card"><h2>Overdue bills needing action</h2>${billTable(d.overdueBills)}</div>`;
}

async function vSources() {
  await loadCatalogue();
  const s = st.sources.find(x => x.code === st.src) || st.sources[0];
  const sub = st.sub && subBy(st.sub);
  const p = pendingCount();
  return `<h1>Revenue sources and sub-sources</h1><p class="lead">Every bill line uses an active sub-source with a tariff in force. Revenue officers propose changes; Finance approves them.</p>
  ${p ? `<div class="note warn">${p} item(s) waiting for approval. ${isChecker() ? 'Open the sub-source to approve.' : 'A checker (Finance) must approve them.'}</div>` : ''}
  <div class="split"><div class="card srclist"><h2>Sources</h2>
   ${st.sources.map(x => `<a class="${x.code === s.code ? 'on' : ''}" onclick="st.src='${x.code}';st.sub=null;st.showNewSub=false;render()"><span class="c">${x.code}</span>${esc(x.name)}<span class="k">${x.subSources.length}</span></a>`).join('')}
  </div><div>
  <div class="card"><div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px"><h2 style="margin:0">${code(s.code)} ${esc(s.name)}</h2>${isMaker() ? `<button class="btn sm" onclick="st.showNewSub=!st.showNewSub;render()">${st.showNewSub ? 'Close' : '＋ New sub-source'}</button>` : ''}</div>
   ${st.showNewSub && isMaker() ? newSubForm(s) : ''}
   <table><tr><th>Code</th><th>Sub-source</th><th>Billing unit</th><th>Frequency</th><th>GFS code</th><th>GePG code</th><th>Fund</th><th>Status</th></tr>
   ${s.subSources.map(x => `<tr class="click" onclick="st.sub='${x.code}';st.showNewTariff=false;render()" ${x.code === st.sub ? 'style="background:#F5F9FD"' : ''}><td>${code(x.code)}</td><td>${esc(x.name)}${x.systemGenerated ? '<div class="hint">System-generated</div>' : ''}</td><td>${esc(x.billingUnit)}</td><td>${esc(x.frequency)}</td><td>${esc(x.gfsCode)}</td><td>${esc(x.gepgCode)}</td><td>${LABEL[x.fund]}</td><td>${pill(x.status)}</td></tr>`).join('')}</table>
  </div>
  ${sub ? subDetail(sub) : '<div class="card empty">Select a sub-source to see its tariff versions.</div>'}
  </div></div>`;
}

function newSubForm(s) {
  return `<div class="drawer" style="margin:0 0 14px"><h2>New sub-source under ${code(s.code)}</h2><div class="fg">
   <div class="w2"><label for="ns-name">Name</label><input id="ns-name" placeholder="e.g. Digital billboard"></div>
   <div><label for="ns-unit">Billing unit</label><input id="ns-unit" placeholder="e.g. m² per year"></div>
   <div><label for="ns-freq">Frequency</label><select id="ns-freq"><option>Annual</option><option>One-off</option><option>Monthly</option><option>Per request</option><option>Per case</option></select></div>
   <div class="w2"><label for="ns-gn">Legal basis (Act, Regulation or GN)</label><input id="ns-gn" placeholder="e.g. GN No. 123 of 2026"></div>
   <div><label for="ns-cls">Rate class</label><input id="ns-cls" placeholder="e.g. Urban"></div>
   <div><label for="ns-rate">Unit rate (TZS)</label><input id="ns-rate" type="number" min="0" placeholder="0"></div>
   <div><label for="ns-due">Due days</label><input id="ns-due" type="number" min="0" value="30"></div>
   <div><label for="ns-fund">Fund</label><select id="ns-fund"><option value="OWN_SOURCE">TANROADS own-source</option><option value="ROADS_FUND">Roads Fund</option></select></div>
   <div class="w2" style="align-self:end"><button class="btn" onclick="createSub('${s.code}')">Submit for approval</button></div></div>
   <div class="hint">The system assigns the next code. Finance sets the GFS code on approval.</div></div>`;
}
function createSub(src) {
  const v = id => $(id).value.trim();
  return act(() => post(`/api/sources/${src}/sub-sources`, {
    name: v('ns-name'), billingUnit: v('ns-unit'), frequency: v('ns-freq'), dueDays: +v('ns-due') || 0, fund: v('ns-fund'),
    legalBasis: v('ns-gn'), refundable: false, rates: [{ rateClass: v('ns-cls'), unitRate: +v('ns-rate') }],
  }).then(r => { st.showNewSub = false; st.sub = r.code; return r; }), r => `${r.code} submitted. It cannot be billed until Finance approves it.`);
}

function subDetail(x) {
  const ratesFmt = (r) => x.billingUnit.includes('%') ? r.unitRate + '%' : num(r.unitRate);
  return `<div class="card"><div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px"><div><h2 style="margin:0 0 4px">${code(x.code)} ${esc(x.name)} ${pill(x.status)}</h2>
   <div class="hint">Unit: ${esc(x.billingUnit)} · ${esc(x.frequency)} · due in ${x.dueDays} days · ${LABEL[x.fund]}${x.refundable ? ' · refundable deposit' : ''} · created by ${esc(x.createdBy)}${x.approvedBy ? ', approved by ' + esc(x.approvedBy) : ''}</div></div>
   <div class="actions">
    ${isChecker() && x.status === 'PENDING_APPROVAL' ? `<button class="btn g sm" onclick="act(()=>post('/api/sub-sources/${x.code}/approve'),'${x.code} approved and active.')">Approve sub-source</button>` : ''}
    ${isChecker() && x.status === 'ACTIVE' ? `<button class="btn o sm" onclick="setStatus('${x.code}','SUSPENDED')">Suspend</button>` : ''}
    ${isChecker() && x.status === 'SUSPENDED' ? `<button class="btn o sm" onclick="setStatus('${x.code}','ACTIVE')">Reactivate</button>` : ''}
    ${isChecker() && (x.status === 'ACTIVE' || x.status === 'SUSPENDED') ? `<button class="btn o sm" onclick="setStatus('${x.code}','RETIRED')">Retire</button>` : ''}
    ${isMaker() && x.status !== 'RETIRED' ? `<button class="btn sm" onclick="st.showNewTariff=!st.showNewTariff;render()">＋ New tariff version</button>` : ''}</div></div>
   ${st.showNewTariff && isMaker() ? newTariffForm(x) : ''}
   <h2 style="margin-top:16px">Tariff versions</h2>
   <table><tr><th>Version</th><th>Legal basis</th><th>Effective from</th><th>Effective to</th><th>Rates (TZS per ${esc(x.billingUnit)})</th><th>Status</th><th></th></tr>
   ${[...x.tariffs].reverse().map(t => `<tr><td>v${t.versionNo}</td><td>${esc(t.legalBasis)}</td><td>${dmy(t.effectiveFrom)}</td><td>${dmy(t.effectiveTo)}</td><td>${t.rates.map(r => `${esc(r.rateClass)}: <b>${ratesFmt(r)}</b>`).join('<br>')}</td><td>${pill(t.status)}<div class="hint">by ${esc(t.createdBy)}${t.approvedBy ? ' · approved ' + esc(t.approvedBy) : ''}</div></td><td>${isChecker() && t.status === 'PENDING_APPROVAL' && x.status !== 'PENDING_APPROVAL' ? `<button class="btn g sm" onclick="act(()=>post('/api/sub-sources/${x.code}/tariffs/${t.versionNo}/approve'),'Tariff v${t.versionNo} approved; the previous version now ends the day before it starts.')">Approve</button>` : ''}</td></tr>`).join('')}</table>
   <div class="hint" style="margin-top:8px">Rates are never edited in place. A new version closes the previous one the day before it starts, so old bills keep the rate they were charged.</div></div>`;
}
function setStatus(c, s) { return act(() => post(`/api/sub-sources/${c}/status`, { status: s }), `${c} is now ${LABEL[s]}.`); }
function newTariffForm(x) {
  const cur = tariffOn(x, st.today) || x.tariffs.at(-1);
  const tomorrow = new Date(Date.parse(st.today) + 864e5).toISOString().slice(0, 10);
  return `<div class="drawer"><h2>New tariff version for ${code(x.code)}</h2><div class="fg">
   <div class="w2"><label for="nt-gn">Legal basis (GN reference)</label><input id="nt-gn" placeholder="e.g. GN No. 456 of 2027"></div>
   <div><label for="nt-from">Effective from</label><input id="nt-from" type="date" value="${tomorrow}" min="${st.today}"></div><div></div>
   ${cur.rates.map((r, i) => `<div><label for="nt-r${i}">${esc(r.rateClass)} (now ${num(r.unitRate)})</label><input id="nt-r${i}" data-cls="${esc(r.rateClass)}" type="number" min="0" step="any" value="${r.unitRate}"></div>`).join('')}
   <div class="w4"><button class="btn" onclick="createTariff('${x.code}',${cur.rates.length})">Submit for approval</button></div></div></div>`;
}
function createTariff(c, n) {
  const rates = Array.from({ length: n }, (_, i) => ({ rateClass: $('nt-r' + i).dataset.cls, unitRate: +$('nt-r' + i).value }));
  return act(() => post(`/api/sub-sources/${c}/tariffs`, { legalBasis: $('nt-gn').value.trim(), effectiveFrom: $('nt-from').value, rates })
    .then(r => { st.showNewTariff = false; return r; }), 'Tariff version submitted for approval.');
}

async function vNewBill() {
  await Promise.all([loadCatalogue(), loadCustomers()]);
  const d = st.draft;
  d.billDate = d.billDate || st.today;
  d.customerId = d.customerId || st.customers[0]?.id;
  const subs = st.sources.find(s => s.code === d.src).subSources.filter(x => x.status === 'ACTIVE' && !x.systemGenerated);
  const sub = subs.find(x => x.code === d.sub) || subs[0];
  const t = sub && tariffOn(sub, d.billDate);
  const rate = t && (t.rates.find(r => r.rateClass === d.cls) || t.rates[0]);
  const tot = d.lines.reduce((a, l) => a + l.amount, 0);
  st._line = { sub: sub?.code, cls: rate?.rateClass, unitRate: rate ? Number(rate.unitRate) : 0, version: t?.versionNo };
  return `<h1>Create bill</h1><p class="lead">Pick the sub-source and enter the measured quantity. The server prices each line from the tariff in force on the bill date; nobody types an amount.</p>
  ${isMaker() ? '' : '<div class="note warn">Only revenue officers (makers) can issue bills. You can view the form.</div>'}
  <div class="card"><h2>1. Payer and chargeable item</h2><div class="fg">
   <div class="w2"><label for="b-cust">Customer</label><select id="b-cust" onchange="st.draft.customerId=+this.value">${st.customers.map(c => `<option value="${c.id}" ${c.id === d.customerId ? 'selected' : ''}>${esc(c.name)} · TIN ${esc(c.tin)}</option>`).join('')}</select></div>
   <div><label for="b-date">Bill date</label><input id="b-date" type="date" value="${d.billDate}" max="${st.today}" onchange="st.draft.billDate=this.value;render()"></div>
   <div><label for="b-item">Item reference</label><input id="b-item" value="${esc(d.itemRef)}" placeholder="Permit, ticket or lab request no." oninput="st.draft.itemRef=this.value"></div></div></div>
  <div class="card"><h2>2. Bill lines</h2><div class="fg">
   <div><label for="b-src">Revenue source</label><select id="b-src" onchange="st.draft.src=this.value;st.draft.sub=null;st.draft.cls=null;render()">${st.sources.map(s => `<option value="${s.code}" ${s.code === d.src ? 'selected' : ''}>${s.code} · ${esc(s.name)}</option>`).join('')}</select></div>
   <div><label for="b-sub">Sub-source</label><select id="b-sub" onchange="st.draft.sub=this.value;st.draft.cls=null;render()">${subs.map(x => `<option value="${x.code}" ${x.code === sub?.code ? 'selected' : ''}>${x.code} · ${esc(x.name)}</option>`).join('') || '<option>None active</option>'}</select></div>
   <div><label for="b-cls">Rate class</label><select id="b-cls" onchange="st.draft.cls=this.value;render()" ${t ? '' : 'disabled'}>${t ? t.rates.map(r => `<option ${r.rateClass === rate.rateClass ? 'selected' : ''}>${esc(r.rateClass)}</option>`).join('') : ''}</select></div>
   <div><label for="qty">Quantity (${sub ? esc(sub.billingUnit) : '—'})</label><input id="qty" type="number" min="0" step="any" placeholder="0" oninput="$('prev').textContent=this.value>0?'= '+fmt(this.value*st._line.unitRate):''"></div>
   <div class="w2"><label for="desc">Description / location (road, chainage, side)</label><input id="desc" placeholder="e.g. Morogoro Rd km 4+200 LHS"></div>
   <div class="w2" style="align-self:end;display:flex;gap:12px;align-items:center"><button class="btn o" onclick="addLine()" ${t ? '' : 'disabled'}>Add line</button><span id="prev" style="font-weight:700"></span></div>
  </div>
  ${t ? `<div class="hint" style="margin-top:8px">Rate: <b>${num(rate.unitRate)}</b> TZS per ${esc(sub.billingUnit)} · tariff v${t.versionNo} (${esc(t.legalBasis)}) in force on ${dmy(d.billDate)}</div>` : sub ? `<div class="note warn" style="margin-top:10px">No approved tariff for ${sub.code} on ${dmy(d.billDate)}.</div>` : ''}
  <div style="margin-top:14px">${d.lines.length ? `<table><tr><th>Sub-source</th><th>Rate class</th><th>Description</th><th class="n">Qty</th><th class="n">Rate</th><th class="n">Amount (preview)</th><th></th></tr>
   ${d.lines.map((l, i) => `<tr><td>${code(l.subSourceCode)}</td><td>${esc(l.rateClass)}</td><td>${esc(l.description)}</td><td class="n">${num(l.quantity)}</td><td class="n">${num(l.unitRate)}</td><td class="n">${num(l.amount)}</td><td><button class="btn o sm" onclick="st.draft.lines.splice(${i},1);render()">Remove</button></td></tr>`).join('')}
   <tr class="tot"><td colspan="5">Total</td><td class="n">${num(tot)}</td><td></td></tr></table>` : '<div class="empty">No lines yet.</div>'}</div></div>
  <div class="actions"><button class="btn g" ${d.lines.length && isMaker() ? '' : 'disabled'} onclick="issueBill()">Issue bill and request GePG control number</button><button class="btn o" onclick="st.draft.lines=[];render()">Clear</button></div>`;
}
function addLine() {
  const qty = +$('qty').value, desc = $('desc').value.trim(), L = st._line;
  if (!(qty > 0)) { toast('Enter a quantity above zero.', true); return; }
  st.draft.lines.push({ subSourceCode: L.sub, rateClass: L.cls, quantity: qty, description: desc, unitRate: L.unitRate, amount: L.unitRate * qty });
  st.draft.sub = L.sub; st.draft.cls = L.cls; render();
}
async function issueBill() {
  const d = st.draft;
  try {
    const b = await post('/api/bills', { customerId: d.customerId, billDate: d.billDate, itemRef: d.itemRef,
      lines: d.lines.map(l => ({ subSourceCode: l.subSourceCode, rateClass: l.rateClass, quantity: l.quantity, description: l.description })) });
    st.draft = { customerId: d.customerId, billDate: null, itemRef: '', src: d.src, sub: null, cls: null, lines: [] };
    toast(`Bill ${b.billNo} issued. GePG control number ${b.controlNumber}.`);
    go('bill', { bill: b.billNo });
  } catch (e) { toast(e.message, true); }
}

async function vBills() {
  const tabs = [['', 'All'], ['ISSUED', 'Issued'], ['PART_PAID', 'Part-paid'], ['OVERDUE', 'Overdue'], ['PAID', 'Paid'], ['CANCELLED', 'Cancelled']];
  const list = await api('/api/bills' + (st.filter ? '?status=' + st.filter : ''));
  return `<h1>Bills</h1><p class="lead">Click a bill to see its control number, lines and payments.</p>
  <div class="tabs">${tabs.map(([v, t]) => `<button class="${st.filter === v ? 'on' : ''}" onclick="st.filter='${v}';render()">${t}</button>`).join('')}</div>
  <div class="card">${billTable(list)}</div>`;
}

async function vBill() {
  const b = await api('/api/bills/' + encodeURIComponent(st.bill));
  const c = b.customer, s = b.status;
  const hasAL = b.lines.some(l => l.subSourceCode.startsWith('AL-') && l.subSourceCode !== 'AL-03');
  const hasPen = b.lines.some(l => l.subSourceCode === 'AL-03');
  const open = s !== 'PAID' && s !== 'CANCELLED';
  return `<div class="noprint" style="margin-bottom:10px"><a style="color:var(--blue);cursor:pointer" onclick="go('bills')">← All bills</a></div>
  <div class="card"><div class="billhead"><div><div class="hint">Bill no.</div><h1>${esc(b.billNo)} ${pill(s)}</h1><div class="hint" style="margin-top:8px">GePG control number</div><div class="cn">${esc(b.controlNumber).replace(/(\d{4})(?=\d)/g, '$1 ')}</div></div>
   <div style="text-align:right"><div class="hint">Balance due</div><div style="font-size:26px;font-weight:700;color:${s === 'PAID' ? 'var(--green-dark)' : s === 'OVERDUE' ? 'var(--red)' : 'var(--ink)'}">${fmt(b.balance)}</div><div class="hint">of ${fmt(b.total)}${b.daysOverdue ? ' · ' + b.daysOverdue + ' days overdue' : ''}</div></div></div>
   <div class="meta"><div><span>Customer</span>${esc(c.name)}</div><div><span>TIN</span>${esc(c.tin)}</div><div><span>Bill date</span>${dmy(b.billDate)}</div><div><span>Due date</span>${dmy(b.dueDate)}</div><div><span>Chargeable item</span>${esc(b.itemRef || '—')}</div><div><span>Region</span>${esc(c.region || '—')}</div><div><span>Phone</span>${esc(c.phone || '—')}</div><div><span>Reminders sent</span>${b.reminderCount ? b.reminderCount + ' (last ' + dmy(b.lastReminderOn) + ')' : 'None'}</div><div><span>Issued by</span>${esc(b.createdBy)}</div>${b.sourceSystem ? `<div><span>Source system</span>${esc(b.sourceSystem)}</div><div><span>Source reference</span>${esc(b.externalRef)}</div>` : ''}${b.cancelReason ? `<div class="w2"><span>Cancel reason</span>${esc(b.cancelReason)}</div>` : ''}</div></div>
  <div class="card"><h2>Bill lines</h2><table><tr><th>Sub-source</th><th>Description</th><th>Rate class</th><th class="n">Qty</th><th class="n">Rate (TZS)</th><th class="n">Amount (TZS)</th><th>Tariff</th></tr>
   ${b.lines.map(l => `<tr><td>${code(l.subSourceCode)}<div class="hint">${esc(l.subSourceName)}<br>GFS ${esc(l.gfsCode)} · ${LABEL[l.fund]}</div></td><td>${esc(l.description)}</td><td>${esc(l.rateClass)}</td><td class="n">${num(l.quantity)}<div class="hint">${esc(l.billingUnit)}</div></td><td class="n">${l.billingUnit.includes('%') ? Number(l.unitRate) + '%' : num(l.unitRate)}</td><td class="n">${num(l.amount)}</td><td>v${l.tariffVersion}<div class="hint">${esc(l.legalBasis)}</div></td></tr>`).join('')}
   <tr class="tot"><td colspan="5">Total</td><td class="n">${num(b.total)}</td><td></td></tr></table></div>
  <div class="card"><h2>Payments (from GePG)</h2>${b.payments.length ? `<table><tr><th>GePG receipt</th><th>Date</th><th>Channel</th><th class="n">Amount</th><th>Bank reconciliation</th></tr>${b.payments.map(p => `<tr><td>${esc(p.receiptNo)}</td><td>${dmy(p.paidOn)}</td><td>${esc(p.channel)}</td><td class="n">${num(p.amount)}</td><td>${pill(p.reconStatus)}</td></tr>`).join('')}</table>` : '<div class="empty">No payment received yet.</div>'}</div>
  <div class="actions">
   ${open ? `<button class="btn g" onclick="simPay(false)">Simulate GePG payment (full)</button><button class="btn o" onclick="simPay(true)">Simulate part payment (50%)</button>` : ''}
   ${open ? `<button class="btn o" onclick="act(()=>post('/api/bills/${b.billNo}/reminders'),'SMS reminder logged for ${esc(c.phone || 'the payer')}.')">Send reminder</button>` : ''}
   ${isMaker() && s === 'OVERDUE' && hasAL && !hasPen ? `<button class="btn o" onclick="act(()=>post('/api/bills/${b.billNo}/late-penalty'),'AL-03 late penalty added; GePG bill amount updated.')">Apply AL-03 late penalty</button>` : ''}
   ${isChecker() && s !== 'CANCELLED' && !b.payments.length ? `<span class="inline"><input id="cancel-reason" placeholder="Reason for cancelling"><button class="btn o" onclick="cancelBill()">Cancel bill</button></span>` : ''}
   <button class="btn o" onclick="window.print()">Print bill</button></div>`;
}
function simPay(half) {
  return act(async () => {
    const b = await api('/api/bills/' + encodeURIComponent(st.bill));
    return post(`/api/bills/${st.bill}/simulate-payment`, half ? { amount: Math.round(b.balance / 2) } : {});
  }, p => `GePG payment ${p.receiptNo} received: ${fmt(p.amount)}.`);
}
function cancelBill() {
  const reason = $('cancel-reason').value.trim();
  if (!reason) { toast('Give a reason for cancelling.', true); return; }
  return act(() => post(`/api/bills/${st.bill}/cancel`, { reason }), 'Bill cancelled; GePG control number withdrawn.');
}

async function vPayments() {
  const list = await api('/api/payments');
  const un = list.filter(p => p.reconStatus === 'UNMATCHED');
  return `<h1>Payments and reconciliation</h1><p class="lead">Payments arrive as GePG notifications against control numbers. Each day they are matched to the bank statement.</p>
  ${un.length ? `<div class="note warn">${un.length} payment(s) not yet matched to the bank statement. ${isChecker() ? `<button class="btn sm g" style="margin-left:8px" onclick="act(()=>post('/api/payments/reconcile'),r=>r.reconciled+' payment(s) reconciled.')">Mark as reconciled</button>` : 'Finance (checker) reconciles them.'}</div>` : ''}
  <div class="card">${list.length ? `<table><tr><th>GePG receipt</th><th>Control no.</th><th>Bill</th><th>Customer</th><th>Date</th><th>Channel</th><th class="n">Amount (TZS)</th><th>Bank</th></tr>
  ${list.map(p => `<tr class="click" onclick="go('bill',{bill:'${esc(p.billNo)}'})"><td>${esc(p.receiptNo)}</td><td>${code(p.controlNumber)}</td><td>${esc(p.billNo)}</td><td>${esc(p.customerName)}</td><td>${dmy(p.paidOn)}</td><td>${esc(p.channel)}</td><td class="n">${num(p.amount)}</td><td>${pill(p.reconStatus)}</td></tr>`).join('')}
  <tr class="tot"><td colspan="6">Total</td><td class="n">${num(list.reduce((a, p) => a + Number(p.amount), 0))}</td><td></td></tr></table>` : '<div class="empty">No payments yet.</div>'}</div>`;
}

async function vCustomers() {
  await loadCustomers();
  return `<h1>Customers</h1><p class="lead">Payers billed by TANROADS, identified by TIN.</p>
  ${isMaker() ? `<div class="actions" style="margin-bottom:12px"><button class="btn sm" onclick="st.showNewCustomer=!st.showNewCustomer;render()">${st.showNewCustomer ? 'Close' : '＋ New customer'}</button></div>` : ''}
  ${st.showNewCustomer && isMaker() ? `<div class="card"><h2>New customer</h2><div class="fg">
   <div><label for="c-tin">TIN</label><input id="c-tin" placeholder="e.g. 123-456-789"></div>
   <div class="w2"><label for="c-name">Name</label><input id="c-name"></div>
   <div><label for="c-type">Type</label><select id="c-type"><option>Company</option><option>Individual</option><option>Government</option></select></div>
   <div><label for="c-region">Region</label><input id="c-region"></div>
   <div><label for="c-phone">Phone</label><input id="c-phone" placeholder="+255 …"></div>
   <div><label for="c-email">Email</label><input id="c-email" type="email"></div>
   <div style="align-self:end"><button class="btn" onclick="createCustomer()">Save customer</button></div></div></div>` : ''}
  <div class="card"><table><tr><th>Name</th><th>TIN</th><th>Type</th><th>Region</th><th>Phone</th><th>Email</th></tr>
  ${st.customers.map(c => `<tr><td><b>${esc(c.name)}</b></td><td>${esc(c.tin)}</td><td>${esc(c.customerType)}</td><td>${esc(c.region || '—')}</td><td>${esc(c.phone || '—')}</td><td>${esc(c.email || '—')}</td></tr>`).join('')}</table></div>`;
}
function createCustomer() {
  const v = id => $(id).value.trim() || null;
  return act(() => post('/api/customers', { tin: v('c-tin'), name: v('c-name'), customerType: v('c-type'), region: v('c-region'), phone: v('c-phone'), email: v('c-email') })
    .then(r => { st.showNewCustomer = false; return r; }), r => `${r.name} added.`);
}

async function vReports() {
  const r = await api('/api/reports/revenue');
  const cells = a => `<td class="n">${num(a.billed)}</td><td class="n">${num(a.collected)}</td><td class="n">${Number(a.billed) ? Math.round(a.collected / a.billed * 100) : 0}%</td><td class="n">${num(a.current)}</td><td class="n">${num(a.days31to90)}</td><td class="n">${num(a.days91to180)}</td><td class="n">${num(a.over180)}</td>`;
  return `<h1>Revenue by source and sub-source</h1><p class="lead">Billed, collected and unpaid amounts by age, all bills. Click a source to expand its sub-sources.</p>
  <div class="card"><table><tr><th>Source / sub-source</th><th class="n">Billed</th><th class="n">Collected</th><th class="n">Rate</th><th class="n">Current / 0–30 d</th><th class="n">31–90 d</th><th class="n">91–180 d</th><th class="n">180+ d</th></tr>
  ${r.sources.map(s => `<tr class="click" onclick="st.expand['${s.code}']=!st.expand['${s.code}'];render()" style="background:#F7F9FB"><td><b>${st.expand[s.code] ? '▾' : '▸'} ${code(s.code)} ${esc(s.name)}</b></td>${cells(s)}</tr>
   ${st.expand[s.code] ? (s.children.map(x => `<tr><td style="padding-left:34px">${code(x.code)} ${esc(x.name)}</td>${cells(x)}</tr>`).join('') || '<tr><td colspan="8" class="hint" style="padding-left:34px">No bills yet</td></tr>') : ''}`).join('')}
  <tr class="tot"><td>All sources</td>${cells(r.total)}</tr></table><div class="hint" style="margin-top:8px">Amounts in TZS. Part payments are spread across a bill's lines in proportion to their amounts.</div></div>
  <div class="card"><h2>Roads Fund remittance</h2><p class="hint" style="margin-top:-6px">Collections on sub-sources flagged to the Roads Fund.</p>
  ${r.roadsFund.length ? `<table><tr><th>Sub-source</th><th class="n">Collected (TZS)</th></tr>${r.roadsFund.map(x => `<tr><td>${code(x.code)} ${esc(x.name)}</td><td class="n">${num(x.collected)}</td></tr>`).join('')}</table>` : '<div class="empty">Nothing collected for the Roads Fund yet.</div>'}</div>`;
}

async function vSystems() {
  const [systems, events] = await Promise.all([api('/api/source-systems'), api('/api/source-systems/events')]);
  const created = st.createdSystem; st.createdSystem = null;
  return `<h1>Connected systems</h1><p class="lead">External systems, such as the weighbridge, that send charges here. This system prices them, issues the bill and GePG control number, and notifies the source system when the bill is paid.</p>
  ${created ? `<div class="note"><b>${esc(created.system.code)} registered.</b> Give these to the ${esc(created.system.name)} team now; they will not be shown again.<br>API key: <span class="code">${esc(created.apiKey)}</span><br>Webhook secret: <span class="code">${esc(created.webhookSecret)}</span></div>` : ''}
  ${isChecker() ? `<div class="actions" style="margin-bottom:12px"><button class="btn sm" onclick="st.showNewSystem=!st.showNewSystem;render()">${st.showNewSystem ? 'Close' : '＋ Register system'}</button></div>` : ''}
  ${st.showNewSystem && isChecker() ? `<div class="card"><h2>Register a source system</h2><div class="fg">
   <div><label for="ss-code">Code</label><input id="ss-code" placeholder="e.g. WBMS" style="text-transform:uppercase"></div>
   <div class="w2"><label for="ss-name">Name</label><input id="ss-name" placeholder="e.g. Weighbridge Management System"></div>
   <div><label for="ss-subs">Allowed sub-sources</label><input id="ss-subs" value="AL-01,AL-02"></div>
   <div class="w4"><label for="ss-url">Payment callback URL (https)</label><input id="ss-url" placeholder="https://weighbridge.example.go.tz/api/billing-events"></div>
   <div><button class="btn" onclick="registerSystem()">Register and create API key</button></div></div></div>` : ''}
  <div class="card"><h2>Systems</h2>${systems.length ? `<table><tr><th>Code</th><th>Name</th><th>Allowed sub-sources</th><th>Callback URL</th><th class="n">Pending</th><th class="n">Failed</th><th>Status</th><th></th></tr>
   ${systems.map(x => `<tr><td>${code(x.code)}</td><td>${esc(x.name)}<div class="hint">added by ${esc(x.createdBy)}</div></td><td>${x.allowedSubSources.map(code).join(' ')}</td><td>${x.callbackUrl ? esc(x.callbackUrl) : '<span class="hint">None: system polls for status</span>'}</td><td class="n">${x.pendingEvents}</td><td class="n">${x.failedEvents}</td><td>${pill(x.active ? 'ACTIVE' : 'SUSPENDED')}</td><td>${isChecker() ? `<button class="btn o sm" onclick="act(()=>post('/api/source-systems/${x.code}/active',{active:${!x.active}}),'${x.code} ${x.active ? 'disabled' : 'enabled'}.')">${x.active ? 'Disable' : 'Enable'}</button>` : ''}</td></tr>`).join('')}</table>` : '<div class="empty">No systems registered.</div>'}</div>
  <div class="card"><h2>Notifications sent to systems</h2>${events.length ? `<table><tr><th>#</th><th>System</th><th>Bill</th><th>Source ref</th><th>Event</th><th>Status</th><th class="n">Attempts</th><th>Last error</th><th></th></tr>
   ${events.map(e => `<tr><td>${e.id}</td><td>${code(e.systemCode)}</td><td><a style="color:var(--blue);cursor:pointer" onclick="go('bill',{bill:'${esc(e.billNo)}'})">${esc(e.billNo)}</a></td><td>${esc(e.externalRef)}</td><td>${esc(e.eventType)}</td><td>${pill(e.status)}</td><td class="n">${e.attempts}</td><td class="hint">${esc(e.lastError || '')}</td><td>${isChecker() && e.status !== 'DELIVERED' ? `<button class="btn o sm" onclick="act(()=>post('/api/source-systems/events/${e.id}/retry'),'Event ${e.id} queued for retry.')">Retry now</button>` : ''}</td></tr>`).join('')}</table>` : '<div class="empty">No notifications yet. They are created when a bill from a connected system is paid, updated or cancelled, if the system has a callback URL.</div>'}</div>`;
}
function registerSystem() {
  const v = id => $(id).value.trim();
  return act(() => post('/api/source-systems', { code: v('ss-code').toUpperCase(), name: v('ss-name'), callbackUrl: v('ss-url') || null,
    allowedSubSources: v('ss-subs').split(',').map(x => x.trim()).filter(Boolean) })
    .then(r => { st.showNewSystem = false; st.createdSystem = r; return r; }), r => `${r.system.code} registered. Copy its API key now.`);
}

/* ---------- render ---------- */
const VIEWS = { dashboard: vDashboard, sources: vSources, newbill: vNewBill, bills: vBills, bill: vBill, payments: vPayments, customers: vCustomers, systems: vSystems, reports: vReports };
let renderSeq = 0;
async function render() {
  const seq = ++renderSeq;
  chrome();
  try {
    const html = await VIEWS[st.view]();
    if (seq === renderSeq) { $('app').innerHTML = html; chrome(); }
  } catch (e) {
    if (seq === renderSeq) $('app').innerHTML = `<div class="card"><h2>Could not load this page</h2><p>${esc(e.message)}</p></div>`;
  }
}

(async function init() {
  try {
    const [me, d] = await Promise.all([api('/api/me'), api('/api/dashboard'), loadCatalogue()]);
    st.me = me; st.today = d.today;
  } catch (e) { $('app').innerHTML = `<div class="card"><h2>Could not start</h2><p>${esc(e.message)}</p></div>`; return; }
  render();
})();
