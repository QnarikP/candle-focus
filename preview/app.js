// Candle Focus browser preview: same rules as the Android app (core module), saved in localStorage.
'use strict';

// Same switch as app/.../Features.kt: the real-candle shop is off for the first release.
const REAL_CANDLE_SHOP = false;

const $ = s => document.querySelector(s);
const MIN = 60000;
const KEY = 'candlefocus.v1';

// ---------- state ----------
const defaults = () => ({
  sessions: [], earned: 0, spent: 0, owned: ['ivory', 'beeswax'], candle: 'ivory',
  strict: false, grace: 15, sound: 'auto', weeklyGoal: 600, account: null, active: null,
});
let S = load();
function load() {
  try { return Object.assign(defaults(), JSON.parse(localStorage.getItem(KEY) || '{}')); } catch { return defaults(); }
}
function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch { /* private mode */ } }

// ---------- rules (mirror of core) ----------
const PRESETS = [
  ['15 min', { focus: 15, rounds: 1, brk: 0 }], ['25 min', { focus: 25, rounds: 1, brk: 0 }],
  ['45 min', { focus: 45, rounds: 1, brk: 0 }], ['60 min', { focus: 60, rounds: 1, brk: 0 }],
  ['90 min', { focus: 90, rounds: 1, brk: 0 }], ['Pomodoro 4×25', { focus: 25, rounds: 4, brk: 5 }],
];
const totalFocusMs = p => p.focus * p.rounds * MIN;
const totalMs = p => totalFocusMs(p) + p.brk * (p.rounds - 1) * MIN;

function phaseAt(a, now) {
  const elapsed = Math.max(0, now - a.startedAt);
  const f = a.plan.focus * MIN, b = a.plan.brk * MIN;
  let t = elapsed;
  for (let r = 0; r < a.plan.rounds; r++) {
    if (t < f) { const fo = r * f + t; return { kind: 'FOCUS', round: r, remaining: f - t, length: f, focused: fo, progress: fo / totalFocusMs(a.plan) }; }
    t -= f;
    if (r < a.plan.rounds - 1 && b > 0) {
      if (t < b) { const fo = (r + 1) * f; return { kind: 'BREAK', round: r, remaining: b - t, length: b, focused: fo, progress: fo / totalFocusMs(a.plan) }; }
      t -= b;
    }
  }
  return { kind: 'DONE', round: a.plan.rounds - 1, remaining: 0, length: 0, focused: totalFocusMs(a.plan), progress: 1 };
}

function award(minutes, outcome, interruptions, streak) {
  if (outcome !== 'COMPLETED' || minutes <= 0) return { base: 0, blocks: 0, calm: 0, streak: 0, total: 0 };
  const base = minutes, blocks = Math.floor(minutes / 25) * 10, sub = base + blocks;
  const calm = interruptions === 0 ? Math.round(sub * 0.2) : 0;
  const sb = Math.round(sub * Math.min(50, Math.max(0, streak) * 5) / 100);
  return { base, blocks, calm, streak: sb, total: base + blocks + calm + sb };
}
const level = e => Math.floor(Math.sqrt(Math.max(0, e) / 50)) + 1;
const pointsForLevel = l => 50 * (l - 1) * (l - 1);
const balance = () => S.earned - S.spent;

// ---------- dates ----------
const dayKey = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const dayOf = ms => { const d = new Date(ms); d.setHours(0, 0, 0, 0); return d; };
const addDays = (d, n) => { const x = new Date(d); x.setDate(x.getDate() + n); return x; };
const today = () => dayOf(Date.now());
function weekOf(d) { const x = dayOf(d.getTime()); const wd = (x.getDay() + 6) % 7; const s = addDays(x, -wd); return { kind: 'WEEK', start: s, end: addDays(s, 6) }; }
function monthOf(d) { return { kind: 'MONTH', start: new Date(d.getFullYear(), d.getMonth(), 1), end: new Date(d.getFullYear(), d.getMonth() + 1, 0) }; }
function yearOf(d) { return { kind: 'YEAR', start: new Date(d.getFullYear(), 0, 1), end: new Date(d.getFullYear(), 11, 31) }; }
const rangeDays = r => Math.round((r.end - r.start) / 864e5) + 1;
const inRange = (r, ms) => { const d = dayOf(ms); return d >= r.start && d <= r.end; };
function shiftRange(r, dir) {
  if (r.kind === 'WEEK') return weekOf(addDays(r.start, 7 * dir));
  if (r.kind === 'MONTH') return monthOf(new Date(r.start.getFullYear(), r.start.getMonth() + dir, 1));
  if (r.kind === 'YEAR') return yearOf(new Date(r.start.getFullYear() + dir, 0, 1));
  const n = rangeDays(r);
  return { kind: 'CUSTOM', start: addDays(r.start, n * dir), end: addDays(r.end, n * dir) };
}
function streakNow() {
  const days = new Set(S.sessions.filter(s => s.outcome === 'COMPLETED').map(s => dayKey(new Date(s.startedAt))));
  let d = today(); if (!days.has(dayKey(d))) d = addDays(d, -1);
  let n = 0; while (days.has(dayKey(d))) { n++; d = addDays(d, -1); }
  return n;
}
function longestStreak() {
  const days = [...new Set(S.sessions.filter(s => s.outcome === 'COMPLETED').map(s => dayOf(s.startedAt).getTime()))].sort((a, b) => a - b);
  let best = 0, run = 0, prev = null;
  for (const d of days) { run = prev !== null && Math.round((d - prev) / 864e5) === 1 ? run + 1 : 1; best = Math.max(best, run); prev = d; }
  return best;
}
const fmtMin = m => m >= 60 ? `${Math.floor(m / 60)}h ${String(Math.round(m % 60)).padStart(2, '0')}m` : `${Math.round(m)}m`;
const fmtClock = ms => { const s = Math.ceil(ms / 1000); const h = Math.floor(s / 3600), m = Math.floor(s % 3600 / 60), x = s % 60; return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(x).padStart(2, '0'); };
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// ---------- tabs ----------
let tab = 'focus';
function show(t) {
  tab = t;
  document.querySelectorAll('.tab').forEach(e => e.hidden = e.id !== 'tab-' + t);
  document.querySelectorAll('nav button').forEach(b => b.classList.toggle('on', b.dataset.t === t));
  if (t === 'insights') renderInsights();
  if (t === 'candles') renderCandles();
  if (t === 'shop') renderShop();
  if (t === 'profile') renderProfile();
  if (t === 'focus') renderFocus();
}
document.querySelectorAll('nav button').forEach(b => b.onclick = () => show(b.dataset.t));
if (!REAL_CANDLE_SHOP) document.querySelector('nav button[data-t=shop]').hidden = true;

function renderHeader() {
  $('#pts').textContent = balance().toLocaleString();
  $('#streak').textContent = streakNow();
}

// ---------- focus tab ----------
let plan = PRESETS[1][1];
let customOpen = false;
let speed = 1;          // preview only: makes the candle melt faster
const stage = { canvas: $('#candle'), model: null, seed: 1, smoke: [], ignite: 1, igniteStart: 0, gust: 0, ember: 0, lastFrame: 0, lastPhase: null };

function renderFocus() {
  renderHeader();
  const running = !!S.active;
  $('#setup').hidden = running;
  $('#running').hidden = !running;
  const c = candleById(running ? S.active.candleId : S.candle);
  if (!stage.model || stage.model.c.id !== c.id || stage.seed !== (running ? S.active.startedAt : 1)) {
    stage.seed = running ? S.active.startedAt : 1;
    stage.model = new MeltModel(c, stage.seed);
  }
  if (!running) {
    $('#candleName').textContent = c.name;
    const chips = $('#presets'); chips.innerHTML = '';
    PRESETS.forEach(([label, p]) => {
      const b = document.createElement('button'); b.className = 'chip' + (p === plan ? ' on' : ''); b.textContent = label;
      b.onclick = () => { plan = p; customOpen = false; renderFocus(); }; chips.appendChild(b);
    });
    // The length slider stays hidden until "Custom" is tapped.
    const cb = document.createElement('button'); cb.className = 'chip' + (customOpen ? ' on' : ''); cb.textContent = 'Custom';
    cb.onclick = () => { customOpen = true; plan = { focus: +$('#custom').value, rounds: 1, brk: 0 }; renderFocus(); };
    chips.appendChild(cb);
    $('#customBox2').hidden = !customOpen;
    const rec = $('#recent'); rec.innerHTML = '';
    const seen = new Set();
    S.sessions.slice().sort((a, b) => b.startedAt - a.startedAt).forEach(s => {
      const k = s.task.toLowerCase(); if (!s.task || seen.has(k) || seen.size >= 5) return; seen.add(k);
      const b = document.createElement('button'); b.className = 'chip small'; b.textContent = s.task + (s.tag ? ' · ' + s.tag : '');
      b.onclick = () => { $('#task').value = s.task; $('#tag').value = s.tag; }; rec.appendChild(b);
    });
    $('#strict').checked = S.strict;
    $('#planInfo').textContent = plan.rounds > 1
      ? `${plan.rounds} rounds of ${plan.focus} min with ${plan.brk} min breaks. The candle rests during breaks.`
      : `The candle burns for ${plan.focus} minutes, then it's gone.`;
  }
}

$('#strict').onchange = e => { S.strict = e.target.checked; save(); };
$('#custom').oninput = e => { plan = { focus: +e.target.value, rounds: 1, brk: 0 }; $('#customVal').textContent = e.target.value + ' min'; renderFocus(); };
$('#light').onclick = () => {
  const now = Date.now();
  S.active = {
    startedAt: now, plan, task: $('#task').value.trim().slice(0, 60), tag: $('#tag').value.trim().slice(0, 60),
    candleId: S.candle, strict: S.strict, grace: S.grace, awaySince: null, interruptions: 0, speedBase: now,
  };
  speed = 1; $('#speed').value = '1';
  stage.ignite = 0; stage.igniteStart = performance.now(); stage.smoke = [];
  save(); Sound.start(candleById(S.candle)); renderFocus();
};

// The preview's speed control rewinds the start time so the candle melts faster.
function virtualNow() {
  const a = S.active; if (!a) return Date.now();
  return a.startedAt + (Date.now() - a.speedBase) * speed + (a.speedOffset || 0);
}
$('#speed').onchange = e => {
  const a = S.active; if (!a) return;
  const vn = virtualNow();
  a.speedBase = Date.now(); a.speedOffset = vn - a.startedAt; speed = +e.target.value; a.speed = speed; save();
};

$('#endEarly').onclick = () => { $('#confirmEnd').hidden = false; };
$('#keepGoing').onclick = () => { $('#confirmEnd').hidden = true; };
$('#reallyEnd').onclick = () => { $('#confirmEnd').hidden = true; finish('ENDED_EARLY', virtualNow()); };
$('#simLeave').onclick = () => { leave(); setTimeout(() => comeBack(), 20000 / Math.max(1, speed)); toast('You left the app… (coming back in a moment)'); };

function leave() { if (S.active && !S.active.awaySince) { S.active.awaySince = virtualNow(); S.active.awayReal = Date.now(); save(); stage.gust = 1; } }
function comeBack() {
  const a = S.active; if (!a || !a.awaySince) return;
  const now = virtualNow();
  const away = phaseAt(a, now).focused - phaseAt(a, a.awaySince).focused;
  const since = a.awaySince; a.awaySince = null; stage.gust = 1;
  if (away < 3000) { save(); return; }
  a.interruptions++;
  if (a.strict ? away > a.grace * 1000 : away > 10 * MIN) finish('BLOWN_OUT', since); else save();
}
document.addEventListener('visibilitychange', () => document.hidden ? leave() : comeBack());

function finish(outcome, endTime) {
  const a = S.active; if (!a) return;
  const ph = phaseAt(a, endTime);
  const focusedMs = outcome === 'COMPLETED' ? totalFocusMs(a.plan) : ph.focused;
  const minutes = Math.round(focusedMs / MIN);
  const streakBefore = streakNow();
  const pts = award(minutes, outcome, a.interruptions, outcome === 'COMPLETED' ? streakBefore : 0);
  const s = {
    id: a.startedAt, startedAt: a.startedAt, endedAt: a.startedAt + (outcome === 'COMPLETED' ? totalMs(a.plan) : endTime - a.startedAt),
    plannedMinutes: a.plan.focus * a.plan.rounds, focusedMs, task: a.task, tag: a.tag, candleId: a.candleId,
    outcome, interruptions: a.interruptions, rating: 0, points: pts.total,
  };
  S.sessions.push(s); S.earned += pts.total; S.active = null; save();
  Sound.stop();
  stage.lastProgress = outcome === 'COMPLETED' ? 1 : ph.progress;
  stage.ember = 1; spawnSmoke(stage.smoke, stage.fx || 180, stage.fy || 200, 6);
  showResult(s, pts, outcome);
  renderFocus();
}

function showResult(s, pts, outcome) {
  const box = $('#result');
  const title = outcome === 'COMPLETED' ? 'Your candle burned down' : outcome === 'BLOWN_OUT' ? 'The candle blew out' : 'You put the candle out';
  const sub = outcome === 'COMPLETED'
    ? `${fmtMin(s.focusedMs / MIN)} of focus${s.task ? ' on ' + esc(s.task) : ''}. The job is done.`
    : outcome === 'BLOWN_OUT' ? 'You left the app for too long in strict mode. Focused time still counts in your insights, but no points this time.'
      : `${fmtMin(s.focusedMs / MIN)} focused. Only a candle that burns all the way down earns points.`;
  box.innerHTML = `<div class="card result">
    <h2>${title}</h2><p class="muted">${sub}</p>
    ${pts.total ? `<div class="award"><div class="big">+${pts.total}</div><div class="muted">points</div></div>
      <ul class="breakdown"><li><span>Focus minutes</span><b>${pts.base}</b></li>${pts.blocks ? `<li><span>Full 25-min blocks</span><b>+${pts.blocks}</b></li>` : ''}
      ${pts.calm ? `<li><span>Never left the app</span><b>+${pts.calm}</b></li>` : ''}${pts.streak ? `<li><span>Streak bonus</span><b>+${pts.streak}</b></li>` : ''}</ul>` : ''}
    <p>How focused were you?</p><div class="stars">${[1, 2, 3, 4, 5].map(i => `<button data-r="${i}" aria-label="${i} stars">★</button>`).join('')}</div>
    <button class="primary" id="resDone">Done</button></div>`;
  box.hidden = false;
  box.querySelectorAll('.stars button').forEach(b => b.onclick = () => {
    s.rating = +b.dataset.r; save();
    box.querySelectorAll('.stars button').forEach(x => x.classList.toggle('on', +x.dataset.r <= s.rating));
  });
  $('#resDone').onclick = () => { box.hidden = true; renderHeader(); };
  renderHeader();
}

// ---------- animation loop ----------
function frame(ts) {
  const cv = stage.canvas, dpr = window.devicePixelRatio || 1;
  const w = cv.clientWidth, h = cv.clientHeight;
  if (cv.width !== Math.round(w * dpr)) { cv.width = Math.round(w * dpr); cv.height = Math.round(h * dpr); }
  const ctx = cv.getContext('2d'); ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  const dt = Math.min(0.05, (ts - (stage.lastFrame || ts)) / 1000); stage.lastFrame = ts;
  const a = S.active;
  let progress = stage.lastProgress || 0, lit = false;
  if (a) {
    const now = virtualNow();
    const ph = phaseAt(a, now);
    if (ph.kind === 'DONE') { finish('COMPLETED', now); }
    else {
      progress = ph.progress; lit = ph.kind === 'FOCUS'; stage.lastProgress = progress;
      if (stage.lastPhase && stage.lastPhase !== ph.kind) {
        if (ph.kind === 'BREAK') { stage.ember = 1; spawnSmoke(stage.smoke, stage.fx, stage.fy, 5); toast('Break time. The candle rests.'); Sound.stop(); }
        else { stage.ignite = 0; stage.igniteStart = ts; toast('Back to focus. Candle relit.'); Sound.start(candleById(a.candleId)); }
      }
      stage.lastPhase = ph.kind;
      $('#timer').textContent = fmtClock(ph.remaining / 1); // remaining in virtual time
      $('#phase').textContent = ph.kind === 'BREAK' ? `Break · round ${ph.round + 1} of ${a.plan.rounds} done`
        : a.plan.rounds > 1 ? `Focus · round ${ph.round + 1} of ${a.plan.rounds}` : 'Focus';
      $('#runTask').textContent = a.task || 'Focus session';
      $('#runTag').textContent = a.tag || '';
      $('#bar').style.width = (progress * 100).toFixed(2) + '%';
      $('#interrupts').textContent = a.interruptions ? `${a.interruptions} interruption${a.interruptions > 1 ? 's' : ''}` : 'No interruptions';
    }
  } else stage.lastPhase = null;
  if (!a) progress = stage.lastProgress && stage.lastProgress < 1 ? stage.lastProgress : (stage.lastProgress === 1 && stage.smoke.length ? 1 : 0);
  if (stage.ignite < 1) stage.ignite = Math.min(1, (ts - stage.igniteStart) / 1200);
  stage.gust = Math.max(0, stage.gust - dt * 0.8);
  if (!lit) stage.ember = Math.max(0, stage.ember - dt * 0.35);
  if (!lit && stage.ember > 0.2 && Math.random() < 0.25) spawnSmoke(stage.smoke, stage.fx, stage.fy, 1);
  stepSmoke(stage.smoke, dt);
  const c = candleById(a ? a.candleId : S.candle);
  if (!stage.model || stage.model.c.id !== c.id) stage.model = new MeltModel(c, stage.seed);
  const igniteEase = 1 - Math.pow(1 - stage.ignite, 3);
  const r = drawCandle(ctx, w, h, c, stage.model, { progress, lit: lit, time: ts / 1000, gust: stage.gust, ignite: igniteEase, smoke: stage.smoke, emberGlow: stage.ember });
  stage.fx = r.fx; stage.fy = r.fy - 2;
  if (!stage.smoke.length && !a && stage.lastProgress === 1) stage.lastProgress = 0;
  requestAnimationFrame(frame);
}
// Moving the pointer near the flame makes it waver, like a real draft.
stage.canvas.addEventListener('pointermove', e => { stage.gust = Math.min(1, stage.gust + Math.min(0.15, Math.abs(e.movementX) / 80)); });

// ---------- insights ----------
let range = weekOf(new Date());
function report(r) {
  const list = S.sessions.filter(s => inRange(r, s.startedAt));
  const prev = shiftRange(r, -1);
  const prevTotal = S.sessions.filter(s => inRange(prev, s.startedAt)).reduce((a, s) => a + s.focusedMs / MIN, 0);
  const total = list.reduce((a, s) => a + s.focusedMs / MIN, 0);
  const heat = Array.from({ length: 7 }, () => new Array(24).fill(0));
  list.forEach(s => { const d = new Date(s.startedAt); heat[(d.getDay() + 6) % 7][d.getHours()] += s.focusedMs / MIN; });
  const hours = Array.from({ length: 24 }, (_, h) => heat.reduce((a, row) => a + row[h], 0));
  const bestHour = total > 0 ? hours.indexOf(Math.max(...hours)) : -1;
  const rated = list.filter(s => s.rating > 0);
  const subj = {};
  list.forEach(s => { const k = s.tag || s.task || 'Untitled'; subj[k] = subj[k] || { m: 0, n: 0 }; subj[k].m += s.focusedMs / MIN; subj[k].n++; });
  const monthly = r.kind === 'YEAR' || rangeDays(r) > 62;
  const buckets = [];
  if (monthly) {
    let d = new Date(r.start.getFullYear(), r.start.getMonth(), 1);
    while (d <= r.end) {
      const m = list.filter(s => { const x = new Date(s.startedAt); return x.getFullYear() === d.getFullYear() && x.getMonth() === d.getMonth(); }).reduce((a, s) => a + s.focusedMs / MIN, 0);
      buckets.push({ label: d.toLocaleString('en', { month: 'short' }), full: d.toLocaleString('en', { month: 'long', year: 'numeric' }), m });
      d = new Date(d.getFullYear(), d.getMonth() + 1, 1);
    }
  } else {
    for (let d = new Date(r.start); d <= r.end; d = addDays(d, 1)) {
      const k = dayKey(d);
      const m = list.filter(s => dayKey(new Date(s.startedAt)) === k).reduce((a, s) => a + s.focusedMs / MIN, 0);
      buckets.push({ label: r.kind === 'WEEK' ? d.toLocaleString('en', { weekday: 'narrow' }) : String(d.getDate()), full: d.toLocaleDateString('en', { weekday: 'short', month: 'short', day: 'numeric' }), m });
    }
  }
  return {
    total, sessions: list.length, completed: list.filter(s => s.outcome === 'COMPLETED').length,
    avg: list.length ? total / list.length : 0, longest: Math.max(0, ...list.map(s => s.focusedMs / MIN)),
    interruptions: list.length ? list.reduce((a, s) => a + s.interruptions, 0) / list.length : 0,
    rating: rated.length ? rated.reduce((a, s) => a + s.rating, 0) / rated.length : 0,
    points: list.reduce((a, s) => a + s.points, 0), heat, bestHour, buckets,
    subjects: Object.entries(subj).map(([k, v]) => ({ k, ...v })).sort((a, b) => b.m - a.m),
    change: prevTotal > 0 ? (total - prevTotal) / prevTotal * 100 : null,
    activeDays: new Set(list.map(s => dayKey(new Date(s.startedAt)))).size,
  };
}
function rangeLabel(r) {
  const o = { month: 'short', day: 'numeric' };
  if (r.kind === 'MONTH') return r.start.toLocaleString('en', { month: 'long', year: 'numeric' });
  if (r.kind === 'YEAR') return String(r.start.getFullYear());
  return `${r.start.toLocaleDateString('en', o)} – ${r.end.toLocaleDateString('en', o)}${r.end.getFullYear() !== new Date().getFullYear() ? ', ' + r.end.getFullYear() : ''}`;
}
function renderInsights() {
  renderHeader();
  document.querySelectorAll('#rangeKinds button').forEach(b => b.classList.toggle('on', b.dataset.k === range.kind));
  $('#customBox').hidden = range.kind !== 'CUSTOM';
  $('#rangeLabel').textContent = rangeLabel(range);
  const R = report(range);
  const empty = !S.sessions.length;
  $('#emptyInsights').hidden = !empty;
  $('#insightBody').hidden = empty;
  if (empty) return;
  const ch = R.change == null ? '' : `<span class="${R.change >= 0 ? 'up' : 'down'}">${R.change >= 0 ? '▲' : '▼'} ${Math.abs(R.change).toFixed(0)}% vs previous</span>`;
  $('#hero').innerHTML = `<div class="hero-num">${fmtMin(R.total)}</div><div class="muted">focused · ${ch || 'no earlier data to compare'}</div>`;
  const tiles = [
    ['Sessions', R.sessions], ['Finished', R.sessions ? Math.round(R.completed / R.sessions * 100) + '%' : '–'],
    ['Avg session', fmtMin(R.avg)], ['Longest', fmtMin(R.longest)],
    ['Best hour', R.bestHour < 0 ? '–' : `${String(R.bestHour).padStart(2, '0')}:00`], ['Focus rating', R.rating ? R.rating.toFixed(1) + ' / 5' : '–'],
    ['Interruptions', R.interruptions.toFixed(1) + ' / session'], ['Active days', R.activeDays],
  ];
  $('#tiles').innerHTML = tiles.map(([k, v]) => `<div class="tile"><div class="muted">${k}</div><b>${v}</b></div>`).join('');
  // Bars: one series, one color, value on hover.
  const max = Math.max(1, ...R.buckets.map(b => b.m));
  const thin = R.buckets.length > 14;
  $('#bars').innerHTML = R.buckets.map((b, i) => `<div class="bcol" data-tip="${esc(b.full)}: ${fmtMin(b.m)}">
     <div class="bar" style="height:${(b.m / max * 100).toFixed(1)}%"></div>
     <span class="blabel">${!thin || i % 5 === 0 || i === R.buckets.length - 1 ? esc(b.label) : ''}</span></div>`).join('');
  $('#barsMax').textContent = fmtMin(max);
  const smax = Math.max(1, ...R.subjects.map(s => s.m));
  $('#subjects').innerHTML = R.subjects.length ? R.subjects.slice(0, 8).map(s => `<div class="srow" data-tip="${esc(s.k)}: ${fmtMin(s.m)} in ${s.n} session${s.n > 1 ? 's' : ''}">
     <span class="sname">${esc(s.k)}</span><div class="strack"><div class="sfill" style="width:${(s.m / smax * 100).toFixed(1)}%"></div></div><span class="sval">${fmtMin(s.m)}</span></div>`).join('')
    : '<p class="muted">No sessions in this period.</p>';
  const hmax = Math.max(1, ...R.heat.flat());
  const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  $('#heat').innerHTML = R.heat.map((row, d) => `<div class="hrow"><span>${days[d]}</span>${row.map((m, h) =>
    `<i style="background:${m ? `rgba(255,170,70,${(0.15 + 0.85 * m / hmax).toFixed(2)})` : 'var(--cell)'}" data-tip="${days[d]} ${String(h).padStart(2, '0')}:00: ${fmtMin(m)}"></i>`).join('')}</div>`).join('')
    + `<div class="hrow axis"><span></span>${Array.from({ length: 24 }, (_, h) => `<em>${h % 6 === 0 ? h : ''}</em>`).join('')}</div>`;
  $('#bestNote').textContent = R.bestHour < 0 ? '' : `You focus most around ${String(R.bestHour).padStart(2, '0')}:00. Try to plan hard tasks then.`;
  const dayWord = n => n === 1 ? '1 day' : n + ' days';
  $('#streaks').innerHTML = `Current streak <b>${dayWord(streakNow())}</b> · Longest <b>${dayWord(longestStreak())}</b> · Points earned <b>${R.points}</b>`;
  // Table view (accessible alternative to the charts).
  $('#table').innerHTML = `<tr><th>Period</th><th>Focus</th></tr>` + R.buckets.map(b => `<tr><td>${esc(b.full)}</td><td>${fmtMin(b.m)}</td></tr>`).join('');
}
document.querySelectorAll('#rangeKinds button').forEach(b => b.onclick = () => {
  const k = b.dataset.k, now = new Date();
  range = k === 'WEEK' ? weekOf(now) : k === 'MONTH' ? monthOf(now) : k === 'YEAR' ? yearOf(now) : { kind: 'CUSTOM', start: addDays(today(), -13), end: today() };
  if (k === 'CUSTOM') { $('#from').value = dayKey(range.start); $('#to').value = dayKey(range.end); }
  renderInsights();
});
$('#prev').onclick = () => { range = shiftRange(range, -1); renderInsights(); };
$('#next').onclick = () => { range = shiftRange(range, 1); renderInsights(); };
const applyCustom = () => {
  const a = new Date($('#from').value + 'T00:00'), b = new Date($('#to').value + 'T00:00');
  if (isNaN(a) || isNaN(b)) return;
  range = a <= b ? { kind: 'CUSTOM', start: a, end: b } : { kind: 'CUSTOM', start: b, end: a }; renderInsights();
};
$('#from').onchange = applyCustom; $('#to').onchange = applyCustom;
$('#sample').onclick = () => { loadSample(); renderInsights(); };
$('#csv').onclick = () => {
  const cell = v => { const x = /^[=+\-@]/.test(v) ? "'" + v : v; return '"' + x.replace(/"/g, '""') + '"'; };
  const rows = ['date,task,subject,candle,planned_min,focused_min,outcome,interruptions,rating,points'].concat(
    S.sessions.slice().sort((a, b) => a.startedAt - b.startedAt).map(s => {
      const d = new Date(s.startedAt);
      return [dayKey(d) + ' ' + String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0'), cell(s.task), cell(s.tag), cell(s.candleId),
        s.plannedMinutes, (s.focusedMs / MIN).toFixed(1), s.outcome.toLowerCase(), s.interruptions, s.rating, s.points].join(',');
    }));
  // Downloads are blocked in the preview frame, so copy instead (the app shares a file).
  navigator.clipboard.writeText(rows.join('\n') + '\n').then(() => toast('CSV copied. Paste it into a spreadsheet.'), () => toast('Copy was blocked by the browser'));
};

function loadSample() {
  const tasks = [['Linear algebra homework', 'Math'], ['Read chapter 4', 'Biology'], ['Thesis draft', 'Thesis'], ['Python course', 'Coding'], ['Flashcards', 'Portuguese']];
  const r = rng(99); const now = today();
  for (let d = 120; d >= 0; d--) {
    const day = addDays(now, -d);
    const n = r() < 0.18 ? 0 : 1 + Math.floor(r() * 3);
    for (let i = 0; i < n; i++) {
      const [task, tag] = tasks[Math.floor(r() * tasks.length)];
      const hour = [9, 10, 14, 16, 20, 21][Math.floor(r() * 6)];
      const start = new Date(day); start.setHours(hour, Math.floor(r() * 50));
      if (start.getTime() > Date.now()) continue;
      const planned = [25, 25, 45, 60, 90][Math.floor(r() * 5)];
      const roll = r(); const outcome = roll < 0.8 ? 'COMPLETED' : roll < 0.93 ? 'ENDED_EARLY' : 'BLOWN_OUT';
      const focused = outcome === 'COMPLETED' ? planned : Math.round(planned * (0.2 + r() * 0.6));
      const inter = r() < 0.5 ? 0 : Math.floor(r() * 3);
      const pts = award(focused, outcome, inter, 2).total;
      S.sessions.push({ id: start.getTime(), startedAt: start.getTime(), endedAt: start.getTime() + focused * MIN, plannedMinutes: planned, focusedMs: focused * MIN, task, tag, candleId: 'ivory', outcome, interruptions: inter, rating: 2 + Math.floor(r() * 4), points: pts });
    }
  }
  // Sample sessions do not add spendable points.
  save(); toast('Loaded 4 months of sample sessions');
}

// Tooltip for charts.
const tip = $('#tip');
document.addEventListener('pointerover', e => {
  const el = e.target.closest('[data-tip]');
  if (!el) { tip.hidden = true; return; }
  tip.textContent = el.dataset.tip; tip.hidden = false;
  const r = el.getBoundingClientRect(); const app = $('#app').getBoundingClientRect();
  tip.style.left = Math.min(app.right - 170, Math.max(app.left + 4, r.left + r.width / 2 - 80)) + 'px';
  tip.style.top = (r.top - 34 + window.scrollY) + 'px';
});

// ---------- candles (collection) ----------
function renderCandles() {
  renderHeader();
  const grid = $('#candleGrid'); grid.innerHTML = '';
  CANDLES.forEach(c => {
    const owned = S.owned.includes(c.id), sel = S.candle === c.id;
    const card = document.createElement('div'); card.className = 'ccard' + (sel ? ' sel' : '');
    card.innerHTML = `<canvas width="300" height="330"></canvas><div class="cname">${esc(c.name)} ${c.rarity !== 'COMMON' ? `<span class="rar ${c.rarity.toLowerCase()}">${c.rarity.toLowerCase()}</span>` : ''}</div>
      <div class="muted small">${esc(c.desc)}</div>`;
    const btn = document.createElement('button');
    btn.className = owned ? (sel ? 'ghost' : 'secondary') : (balance() >= c.price ? 'primary' : 'ghost');
    btn.textContent = owned ? (sel ? 'Selected' : 'Use this candle') : `Unlock · ${c.price} pts`;
    btn.disabled = (owned && sel) || (!owned && balance() < c.price);
    btn.onclick = () => {
      if (!owned) { if (balance() < c.price) return; S.spent += c.price; S.owned.push(c.id); toast(`${c.name} unlocked`); }
      S.candle = c.id; save(); renderCandles();
    };
    card.appendChild(btn); grid.appendChild(card);
    const cv = card.querySelector('canvas'); const ctx = cv.getContext('2d'); ctx.scale(2, 2);
    drawCandle(ctx, 150, 165, c, new MeltModel(c, 7), { progress: 0.32, lit: owned, time: 2 });
    if (!owned) { ctx.fillStyle = 'rgba(10,7,5,0.45)'; ctx.fillRect(0, 0, 150, 165); }
  });
}

// ---------- shop (real candles) ----------
function renderShop() {
  renderHeader();
  const c = candleById(S.candle);
  const enc = encodeURIComponent;
  const links = [
    ['Candle shops near you', 'Opens Maps with stores close by', 'https://www.google.com/maps/search/?api=1&query=' + enc('candle shop')],
    ['Handmade candles', 'Small makers on Etsy', 'https://www.etsy.com/search?q=' + enc('handmade soy candle')],
    ['Everyday candles', 'Pillars, tapers and jars on Amazon', 'https://www.amazon.com/s?k=' + enc(c.name + ' candle')],
    ['Simple home candles', 'Unscented basics at IKEA', 'https://www.ikea.com/search/?q=candle'],
    [`Find a candle like “${c.name}”`, 'Web search for something similar', 'https://www.google.com/search?tbm=shop&q=' + enc(c.name + ' candle')],
  ];
  $('#shopList').innerHTML = links.map(([t, s, u]) => `<a class="link card" href="${u}" target="_blank" rel="noopener noreferrer"><div><b>${esc(t)}</b><div class="muted small">${esc(s)}</div></div><span>↗</span></a>`).join('');
}

// ---------- profile ----------
function renderProfile() {
  renderHeader();
  const lv = level(S.earned), lo = pointsForLevel(lv), hi = pointsForLevel(lv + 1);
  $('#level').textContent = lv;
  $('#levelBar').style.width = ((S.earned - lo) / (hi - lo) * 100).toFixed(1) + '%';
  $('#levelNote').textContent = `${S.earned - lo} / ${hi - lo} points to level ${lv + 1}`;
  $('#acct').innerHTML = S.account
    ? `<div><b>${esc(S.account)}</b><div class="muted small">Connected with Google</div></div><button class="ghost" id="signout">Sign out</button>`
    : `<div><b>Not connected</b><div class="muted small">Connect Google to back up your candles and insights.</div></div><button class="google" id="signin"><span>G</span> Sign in with Google</button>`;
  const si = $('#signin'); if (si) si.onclick = () => { S.account = 'Demo user (preview)'; save(); toast('In the Android app this opens the Google account picker'); renderProfile(); };
  const so = $('#signout'); if (so) so.onclick = () => { S.account = null; save(); renderProfile(); };
  const wk = weekOf(new Date());
  const done = S.sessions.filter(s => inRange(wk, s.startedAt)).reduce((a, s) => a + s.focusedMs / MIN, 0);
  $('#goal').value = S.weeklyGoal / 60; $('#goalVal').textContent = S.weeklyGoal / 60 + ' h';
  $('#goalBar').style.width = Math.min(100, done / S.weeklyGoal * 100).toFixed(1) + '%';
  $('#goalNote').textContent = `${fmtMin(done)} of ${S.weeklyGoal / 60} h this week`;
  $('#grace').value = S.grace; $('#graceVal').textContent = S.grace + ' s';
  $('#soundSel').value = S.sound;
}
$('#goal').oninput = e => { S.weeklyGoal = +e.target.value * 60; save(); renderProfile(); };
$('#grace').oninput = e => { S.grace = +e.target.value; save(); $('#graceVal').textContent = S.grace + ' s'; };
$('#soundSel').onchange = e => { S.sound = e.target.value; save(); };
$('#reset').onclick = () => { if ($('#reset').dataset.armed) { S = defaults(); save(); toast('All data deleted'); delete $('#reset').dataset.armed; $('#reset').textContent = 'Delete all my data'; show('focus'); } else { $('#reset').dataset.armed = 1; $('#reset').textContent = 'Tap again to delete everything'; } };

// ---------- ambient sound (WebAudio, made in code like the app) ----------
const Sound = {
  ctx: null, node: null,
  start(c) {
    const kind = S.sound === 'auto' ? c.amb : S.sound;
    this.stop(); if (kind === 'SILENT' || kind === 'off') return;
    try {
      this.ctx = this.ctx || new (window.AudioContext || window.webkitAudioContext)();
      const sr = this.ctx.sampleRate, n = sr * 6, buf = this.ctx.createBuffer(1, n, sr), d = buf.getChannelData(0);
      let b = 0, l1 = 0, l2 = 0;
      for (let i = 0; i < n; i++) {
        const w = Math.random() * 2 - 1;
        if (kind === 'CRACKLE') { b = (b + w * 0.02) * 0.995; d[i] = b * 0.6; }
        else if (kind === 'RAIN') { l1 += (w - l1) * 0.35; l2 += (l1 - l2) * 0.5; d[i] = l2 * 0.5; }
        else { b = (b + w * 0.03) * 0.997; d[i] = b * (0.55 + 0.3 * Math.sin(2 * Math.PI * i / sr / 3)); }
      }
      if (kind === 'CRACKLE') for (let i = 0; i < n; i += Math.floor(sr * (0.05 + Math.random() * 0.45))) {
        const amp = 0.15 + Math.random() * 0.85, len = Math.floor(sr * (0.004 + Math.random() * 0.02)); let lp = 0;
        for (let k = 0; k < len && i + k < n; k++) { lp += ((Math.random() * 2 - 1) - lp) * 0.55; d[i + k] += lp * amp * Math.exp(-6 * k / len); }
      }
      let peak = 0; for (let i = 0; i < n; i++) peak = Math.max(peak, Math.abs(d[i]));
      for (let i = 0; i < n; i++) d[i] *= 0.35 / peak;
      const src = this.ctx.createBufferSource(); src.buffer = buf; src.loop = true;
      const g = this.ctx.createGain(); g.gain.value = 0.6; src.connect(g).connect(this.ctx.destination); src.start();
      this.node = src;
    } catch { /* audio not allowed */ }
  },
  stop() { try { this.node && this.node.stop(); } catch { } this.node = null; },
};

// ---------- misc ----------
let toastTimer;
function toast(msg) { const t = $('#toast'); t.textContent = msg; t.hidden = false; clearTimeout(toastTimer); toastTimer = setTimeout(() => t.hidden = true, 2600); }

// Resume a session that was running when the page was closed.
if (S.active) {
  if (S.active.speedBase == null) S.active.speedBase = S.active.startedAt;
  // Keep the virtual clock and the chosen preview speed across a reload.
  speed = S.active.speed || 1;
  $('#speed').value = String(speed);
  if (S.active.awaySince) comeBack();
}
show('focus');
requestAnimationFrame(frame);
