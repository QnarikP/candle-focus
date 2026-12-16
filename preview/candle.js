// Candle Focus: candle catalog, melt model and the realistic candle renderer.
// Mirrors core/src/main/kotlin/com/candlefocus/core/candle (same rules, same numbers).
'use strict';

const CANDLES = [
  { id: 'ivory', name: 'Ivory Pillar', desc: 'A plain, honest pillar. Good for any task.', shape: 'PILLAR', wax: '#F3EAD8', shadow: '#CBBEA3', melt: '#FFF4DC', price: 0, rarity: 'COMMON', amb: 'CRACKLE' },
  { id: 'beeswax', name: 'Honey Beeswax', desc: 'Warm golden wax with a soft honey glow.', shape: 'PILLAR', wax: '#E8B04A', shadow: '#B07A22', melt: '#F6C860', core: '#FFEBB0', price: 0, rarity: 'COMMON', amb: 'CRACKLE' },
  { id: 'lavender', name: 'Lavender Jar', desc: 'Calm purple soy wax in a clear glass jar.', shape: 'JAR', wax: '#C9B3E6', shadow: '#9A80C0', melt: '#D8C6F0', w: 1.25, h: 0.8, price: 150, rarity: 'COMMON', amb: 'RAIN' },
  { id: 'midnight', name: 'Midnight Taper', desc: 'Tall, deep blue taper for late study nights.', shape: 'TAPER', wax: '#2C3E73', shadow: '#18234A', melt: '#3A5196', w: 0.55, h: 1.35, price: 200, rarity: 'COMMON', amb: 'NIGHT' },
  { id: 'ember', name: 'Ember Red', desc: 'Bold red wax with long, dramatic drips.', shape: 'PILLAR', wax: '#B3262E', shadow: '#74131A', melt: '#D23A40', price: 250, rarity: 'COMMON', amb: 'CRACKLE' },
  { id: 'sage', name: 'Sage Garden', desc: 'Soft green wax that smells like a quiet garden.', shape: 'PILLAR', wax: '#A9BE96', shadow: '#778C66', melt: '#BCD0A8', w: 1.1, h: 0.9, price: 300, rarity: 'COMMON', amb: 'RAIN' },
  { id: 'rose', name: 'Rose Blush', desc: 'Pale pink taper, light and elegant.', shape: 'TAPER', wax: '#F0B9C2', shadow: '#C88894', melt: '#F8CCD3', w: 0.6, h: 1.25, price: 350, rarity: 'COMMON', amb: 'CRACKLE' },
  { id: 'ocean', name: 'Ocean Glass', desc: 'Sea-blue wax in a frosted teal jar.', shape: 'JAR', wax: '#7FC4D0', shadow: '#4D96A3', melt: '#9ADAE4', w: 1.25, h: 0.8, price: 400, rarity: 'COMMON', amb: 'RAIN', glass: 'rgba(119,200,200,0.33)' },
  { id: 'obsidian', name: 'Obsidian', desc: 'Black wax with a cool blue-tipped flame.', shape: 'PILLAR', wax: '#26242A', shadow: '#0E0D10', melt: '#3A3740', core: '#E9F4FF', outer: '#FF8A3D', price: 600, rarity: 'RARE', amb: 'NIGHT' },
  { id: 'scholar', name: 'Golden Scholar', desc: 'Shimmering gold pillar for true focus masters.', shape: 'PILLAR', wax: '#D9B45A', shadow: '#9C7A2A', melt: '#F0CF78', core: '#FFF4C8', w: 1.1, h: 1.1, price: 1200, rarity: 'EPIC', amb: 'CRACKLE' },
  { id: 'aurora', name: 'Aurora', desc: 'Layered violet and teal wax with a green-edged flame.', shape: 'TAPER', wax: '#6F5BC4', shadow: '#3E2F86', melt: '#59C2B4', core: '#F2FFE8', outer: '#7BE0A0', w: 0.65, h: 1.3, price: 2000, rarity: 'EPIC', amb: 'NIGHT' },
].map(c => Object.assign({ w: 1, h: 1, core: '#FFE7A3', outer: '#FF9A2E', glass: 'rgba(201,214,223,0.33)' }, c));

const candleById = id => CANDLES.find(c => c.id === id) || CANDLES[0];

// Small seeded random (mulberry32) so drips are stable during one session.
function rng(seed) {
  let a = (seed >>> 0) || 1;
  return () => {
    a |= 0; a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const smooth = t => { const x = Math.min(1, Math.max(0, t)); return x * x * (3 - 2 * x); };

class MeltModel {
  constructor(candle, seed) {
    this.c = candle;
    const r = rng(seed);
    const count = candle.shape === 'PILLAR' ? 7 : candle.shape === 'TAPER' ? 11 : 0;
    this.drips = Array.from({ length: count }, (_, i) => {
      const slot = (i + r() * 0.8) / count;
      return {
        x: r() * 1.7 - 0.85,
        bornAt: 0.06 + slot * 0.82,
        maxLength: candle.shape === 'TAPER' ? 0.08 + r() * 0.35 : 0.05 + r() * 0.3,
        width: 0.05 + r() * 0.06,
      };
    }).sort((a, b) => a.bornAt - b.bornAt);
    this.wobble = Array.from({ length: 9 }, () => r() * 2 - 1);
  }

  stateAt(pr) {
    const p = Math.min(1, Math.max(0, pr));
    const shape = this.c.shape;
    const stub = shape === 'JAR' ? 0.06 : 0.08;
    const height = 1 - (1 - stub) * p;
    const ramp = smooth(p / 0.15);
    const poolWidth = shape === 'PILLAR' ? 0.35 + 0.55 * ramp : shape === 'TAPER' ? 0.6 + 0.4 * ramp : 0.5 + 0.5 * ramp;
    const rim = shape === 'PILLAR' ? 0.035 * ramp : shape === 'TAPER' ? 0.01 * ramp : 0;
    const wick = 0.055 - 0.012 * p;
    const flame = p >= 1 ? 0 : p > 0.96 ? 1 - 0.55 * ((p - 0.96) / 0.04) : 1;
    const drips = [];
    let puddle = 0;
    for (const d of this.drips) {
      if (p < d.bornAt) continue;
      const age = (p - d.bornAt) / 0.07;
      const grown = smooth(Math.min(1, age));
      const emerge = smooth((p - d.bornAt) / 0.02);
      const topAtBirth = 1 - (1 - stub) * d.bornAt;
      const bottom = Math.max(0, topAtBirth - d.maxLength * grown);
      if (bottom <= 0.001) puddle += d.width * 2.5;
      const top = Math.min(topAtBirth, height + rim);
      const length = top - bottom;
      if (length <= 0.0005) continue;
      drips.push({ x: d.x, top, bottom, width: d.width * (0.35 + 0.65 * emerge), fresh: Math.min(1, Math.max(0, 1 - age / 4)), alpha: emerge * smooth(length / 0.03) });
    }
    if (shape !== 'JAR') puddle += 0.25 * Math.pow(p, 1.3);
    return {
      progress: p, height, poolWidth, rim, wick, flame, drips,
      basePuddle: Math.min(1, puddle), soot: shape === 'JAR' ? Math.min(0.75, 0.15 + 0.6 * p) : 0,
      ramp, shoulder: shape === 'JAR' ? 0 : smooth(p / 0.3),
    };
  }
}

// ---------- color helpers ----------
function hexToRgb(h) {
  if (h.startsWith('rgba')) { const m = h.match(/[\d.]+/g).map(Number); return { r: m[0], g: m[1], b: m[2], a: m[3] }; }
  const n = parseInt(h.slice(1), 16);
  return { r: (n >> 16) & 255, g: (n >> 8) & 255, b: n & 255, a: 1 };
}
function rgba(h, a) { const c = hexToRgb(h); return `rgba(${c.r},${c.g},${c.b},${a})`; }
function mix(h1, h2, t) {
  const a = hexToRgb(h1), b = hexToRgb(h2);
  const m = (x, y) => Math.round(x + (y - x) * t);
  return `rgb(${m(a.r, b.r)},${m(a.g, b.g)},${m(a.b, b.b)})`;
}
function mixHex(h1, h2, t) {
  const a = hexToRgb(h1), b = hexToRgb(h2);
  const m = (x, y) => Math.round(x + (y - x) * t).toString(16).padStart(2, '0');
  return '#' + m(a.r, b.r) + m(a.g, b.g) + m(a.b, b.b);
}

// Smooth pseudo noise in -1..1 (sum of sines at unrelated rates).
function noise(t, s = 0) {
  return (Math.sin(t * 1.0 + s) * 0.5 + Math.sin(t * 2.31 + s * 1.7) * 0.3 + Math.sin(t * 5.13 + s * 0.3) * 0.2);
}

/**
 * Draws one frame of the candle.
 * opts: { progress, lit, time (s), seed, model, gust (0..1), ignite (0..1), smoke:[], compact }
 */
function drawCandle(ctx, cw, ch, candle, model, opts) {
  const st = model.stateAt(opts.progress);
  const t = opts.time || 0;
  const lit = opts.lit && st.flame > 0;
  const ign = opts.ignite == null ? 1 : opts.ignite;
  const gust = opts.gust || 0;
  const flick = lit ? (1 + 0.05 * noise(t * 9, 1) + 0.03 * noise(t * 23, 2) - 0.12 * gust * Math.abs(noise(t * 13, 4))) * ign : 0;

  const cx = cw / 2;
  const baseY = ch * 0.86;
  const isJar = candle.shape === 'JAR';
  const isTaper = candle.shape === 'TAPER';
  const unitH = ch * 0.42;
  const W = cw * 0.3 * candle.w;
  const H = unitH * candle.h;
  const bodyW = isJar ? W * 0.86 : W;
  const glassBottom = isJar ? H * 0.06 : 0;
  const holderH = isTaper ? ch * 0.035 : 0;
  const footY = baseY - holderH;                    // where wax body stands
  const usableH = isJar ? H * 0.9 - glassBottom : H;
  const topY = footY - glassBottom - st.height * usableH;
  const rimPx = st.rim * H;
  const ry = bodyW * 0.11;

  // Flame anchor.
  const wickPx = Math.max(7, st.wick * unitH * 1.1);
  const poolY = topY;                                // pool surface
  const sway = lit ? (noise(t * 1.6, 3) * 0.08 + gust * noise(t * 7, 5) * 0.35) : 0;
  const flameH = ch * 0.14 * st.flame * flick * (isTaper ? 0.85 : 1);
  const fx = cx;
  const fy = poolY - wickPx * 0.9;

  // ---------- room ----------
  ctx.clearRect(0, 0, cw, ch);
  const bg = ctx.createLinearGradient(0, 0, 0, ch);
  bg.addColorStop(0, '#0d0907'); bg.addColorStop(1, '#17100b');
  ctx.fillStyle = bg; ctx.fillRect(0, 0, cw, ch);

  const glowI = lit ? 0.9 * flick * st.flame : 0;
  if (glowI > 0) {
    const g = ctx.createRadialGradient(fx, fy - flameH * 0.4, 0, fx, fy - flameH * 0.4, ch * 0.75);
    g.addColorStop(0, `rgba(255,170,80,${0.42 * glowI})`);
    g.addColorStop(0.35, `rgba(200,110,40,${0.16 * glowI})`);
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = g; ctx.fillRect(0, 0, cw, ch);
  }

  // Table surface.
  const tableY = baseY + 2;
  const tg = ctx.createLinearGradient(0, tableY - 30, 0, ch);
  tg.addColorStop(0, '#2a1c13'); tg.addColorStop(1, '#120c08');
  ctx.fillStyle = tg;
  ctx.beginPath(); ctx.moveTo(0, tableY - 14); ctx.lineTo(cw, tableY - 14); ctx.lineTo(cw, ch); ctx.lineTo(0, ch); ctx.closePath(); ctx.fill();
  if (glowI > 0) {
    const lg = ctx.createRadialGradient(cx, baseY, 0, cx, baseY, cw * 0.55);
    lg.addColorStop(0, `rgba(255,160,70,${0.3 * glowI})`); lg.addColorStop(1, 'rgba(255,160,70,0)');
    ctx.fillStyle = lg; ctx.fillRect(0, tableY - 14, cw, ch);
  }
  // Contact shadow.
  const sh = ctx.createRadialGradient(cx, baseY + 2, 0, cx, baseY + 2, W * 0.9);
  sh.addColorStop(0, 'rgba(0,0,0,0.55)'); sh.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.save(); ctx.translate(cx, baseY + 2); ctx.scale(1, 0.22); ctx.translate(-cx, -(baseY + 2));
  ctx.fillStyle = sh; ctx.beginPath(); ctx.arc(cx, baseY + 2, W * 0.9, 0, Math.PI * 2); ctx.fill(); ctx.restore();

  // Brass holder for tapers.
  if (isTaper) drawHolder(ctx, cx, baseY, W, holderH, glowI);

  // Wax puddle at the foot.
  if (!isJar && st.basePuddle > 0.01) {
    const prx = bodyW * 0.5 * (1.05 + 0.7 * st.basePuddle) * (isTaper ? 1.4 : 1);
    const pry = prx * 0.2;
    const py = footY + 1;
    const pg = ctx.createLinearGradient(0, py - pry, 0, py + pry);
    pg.addColorStop(0, mixHex(candle.melt, '#ffffff', 0.15)); pg.addColorStop(1, candle.shadow);
    ctx.fillStyle = pg;
    blobEllipse(ctx, cx, py, prx, pry, model.wobble, 0.08);
    ctx.fill();
  }

  if (isJar) drawGlassBack(ctx, cx, baseY, W, H, candle);

  // ---------- body ----------
  const x0 = cx - bodyW / 2, x1 = cx + bodyW / 2;
  const bodyTop = topY - rimPx;
  // As wax melts the sharp top edge softens into a rounded shoulder.
  const shl = bodyW * (isTaper ? 0.16 : 0.08) * st.shoulder;
  const topRx = bodyW / 2 - shl, topRy = ry * (topRx / (bodyW / 2));
  ctx.save();
  ctx.beginPath();
  ctx.moveTo(x0, bodyTop + shl);
  ctx.lineTo(x0, footY - glassBottom);
  ctx.ellipse(cx, footY - glassBottom, bodyW / 2, ry, 0, Math.PI, 0, true);
  ctx.lineTo(x1, bodyTop + shl);
  ctx.quadraticCurveTo(x1, bodyTop + topRy * 0.6, x1 - shl, bodyTop);
  ctx.ellipse(cx, bodyTop, topRx, topRy, 0, 0, Math.PI, false);
  ctx.quadraticCurveTo(x0, bodyTop + topRy * 0.6, x0, bodyTop + shl);
  ctx.closePath();
  ctx.clip();
  // Cylinder shading: dark edges, soft highlight just left of center.
  const bg2 = ctx.createLinearGradient(x0, 0, x1, 0);
  bg2.addColorStop(0, candle.shadow);
  bg2.addColorStop(0.18, mixHex(candle.wax, candle.shadow, 0.35));
  bg2.addColorStop(0.4, mixHex(candle.wax, '#ffffff', 0.12));
  bg2.addColorStop(0.62, candle.wax);
  bg2.addColorStop(0.88, mixHex(candle.wax, candle.shadow, 0.6));
  bg2.addColorStop(1, mixHex(candle.shadow, '#000000', 0.25));
  ctx.fillStyle = bg2;
  ctx.fillRect(x0 - 2, bodyTop - ry * 2, bodyW + 4, footY - bodyTop + ry * 3);
  // Light shining through the wax near the flame (translucency).
  if (glowI > 0) {
    const tr = ctx.createLinearGradient(0, bodyTop, 0, bodyTop + Math.min(usableH * 0.45, bodyW * 1.4));
    tr.addColorStop(0, `rgba(255,190,110,${0.55 * glowI})`);
    tr.addColorStop(0.5, `rgba(255,150,70,${0.18 * glowI})`);
    tr.addColorStop(1, 'rgba(255,150,70,0)');
    ctx.fillStyle = tr;
    ctx.fillRect(x0 - 2, bodyTop - ry * 2, bodyW + 4, footY - bodyTop + ry * 3);
  } else {
    const dk = ctx.createLinearGradient(0, bodyTop, 0, footY);
    dk.addColorStop(0, 'rgba(0,0,0,0)'); dk.addColorStop(1, 'rgba(0,0,0,0.25)');
    ctx.fillStyle = dk; ctx.fillRect(x0 - 2, bodyTop - ry * 2, bodyW + 4, footY - bodyTop + ry * 3);
  }
  // Fine vertical texture so it reads as wax, not plastic.
  ctx.globalAlpha = 0.022;
  for (let i = 0; i < 9; i++) {
    const xx = x0 + (i + 0.5) * bodyW / 9 + model.wobble[i % 9] * 2;
    ctx.fillStyle = i % 2 ? '#ffffff' : '#000000';
    ctx.fillRect(xx, bodyTop, 1.2, footY - bodyTop);
  }
  ctx.globalAlpha = 1;
  ctx.restore();

  // ---------- top: rim and melt pool ----------
  // Rim: the flame lights the inner wall at the back, the front lip stays wax colored.
  const rimG = ctx.createLinearGradient(0, bodyTop - ry, 0, bodyTop + ry);
  rimG.addColorStop(0, mixHex(candle.wax, glowI > 0 ? '#ffd9a0' : '#ffffff', glowI > 0 ? 0.45 : 0.12));
  rimG.addColorStop(0.55, mixHex(candle.wax, '#ffffff', 0.1));
  rimG.addColorStop(1, mixHex(candle.wax, candle.shadow, 0.25));
  ctx.fillStyle = rimG;
  blobEllipse(ctx, cx, bodyTop, topRx, topRy, model.wobble, 0.04 * st.ramp);
  ctx.fill();
  if (glowI > 0) {
    ctx.fillStyle = `rgba(255,190,120,${0.18 * glowI})`;
    blobEllipse(ctx, cx, bodyTop, topRx, topRy, model.wobble, 0.04 * st.ramp); ctx.fill();
  }
  const prx = topRx * st.poolWidth * 0.94, pry = topRy * st.poolWidth * 0.94;
  if (opts.progress > 0.002 || lit) {
    const pg = ctx.createRadialGradient(cx, poolY, 0, cx, poolY, prx);
    pg.addColorStop(0, mixHex(candle.melt, '#fff3d0', lit ? 0.45 : 0.1));
    pg.addColorStop(0.7, candle.melt);
    pg.addColorStop(1, mixHex(candle.melt, candle.shadow, 0.5));
    ctx.fillStyle = pg;
    ctx.beginPath(); ctx.ellipse(cx, poolY + rimPx * 0.2, prx, pry, 0, 0, Math.PI * 2); ctx.fill();
    // Inner shadow line where liquid meets solid rim.
    ctx.strokeStyle = rgba(candle.shadow, 0.35); ctx.lineWidth = 1;
    ctx.beginPath(); ctx.ellipse(cx, poolY + rimPx * 0.2, prx, pry, 0, Math.PI * 1.05, Math.PI * 1.95); ctx.stroke();
    // Flame reflection on the liquid.
    if (lit) {
      ctx.save(); ctx.globalCompositeOperation = 'lighter';
      const rg = ctx.createRadialGradient(fx + sway * flameH * 0.3, poolY + pry * 0.25, 0, fx, poolY + pry * 0.25, prx * 0.5);
      rg.addColorStop(0, `rgba(255,230,170,${0.55 * flick})`); rg.addColorStop(1, 'rgba(255,200,120,0)');
      ctx.fillStyle = rg;
      ctx.beginPath(); ctx.ellipse(cx, poolY + pry * 0.25, prx * 0.55, pry * 0.5, 0, 0, Math.PI * 2); ctx.fill();
      ctx.restore();
    }
  }

  // ---------- drips ----------
  for (const d of st.drips) drawDrip(ctx, d, cx, footY - glassBottom, usableH, bodyW, ry, candle, glowI);

  // ---------- wick ----------
  const wickTopX = fx + sway * flameH * 0.08;
  ctx.strokeStyle = '#1d140e'; ctx.lineWidth = Math.max(1.6, cw * 0.006); ctx.lineCap = 'round';
  ctx.beginPath(); ctx.moveTo(cx, poolY + pry * 0.1);
  ctx.quadraticCurveTo(cx - 1, poolY - wickPx * 0.6, wickTopX + (lit ? 1.5 : 0.5), fy); ctx.stroke();
  const ember = lit ? 1 : Math.max(0, opts.emberGlow || 0);
  if (ember > 0) {
    ctx.save(); ctx.globalCompositeOperation = 'lighter';
    const eg = ctx.createRadialGradient(wickTopX + 1.5, fy, 0, wickTopX + 1.5, fy, 4);
    eg.addColorStop(0, `rgba(255,120,40,${0.9 * ember})`); eg.addColorStop(1, 'rgba(255,60,20,0)');
    ctx.fillStyle = eg; ctx.beginPath(); ctx.arc(wickTopX + 1.5, fy, 4, 0, Math.PI * 2); ctx.fill(); ctx.restore();
  }

  // ---------- flame ----------
  if (lit && flameH > 1) drawFlame(ctx, fx, fy, flameH, sway, t, candle, flick);

  if (isJar) drawGlassFront(ctx, cx, baseY, W, H, candle, st.soot, glowI, lit ? fy - flameH : null);

  // ---------- smoke ----------
  if (opts.smoke && opts.smoke.length) drawSmoke(ctx, opts.smoke);

  return { fx, fy, flameH };
}

function blobEllipse(ctx, cx, cy, rx, ry, wob, amount) {
  ctx.beginPath();
  const n = 48;
  for (let i = 0; i <= n; i++) {
    const a = (i / n) * Math.PI * 2;
    const k = 1 + amount * (wob[i % wob.length] * 0.5 + Math.sin(a * 3 + wob[0] * 3) * 0.5);
    const x = cx + Math.cos(a) * rx * k, y = cy + Math.sin(a) * ry * k;
    i ? ctx.lineTo(x, y) : ctx.moveTo(x, y);
  }
  ctx.closePath();
}

function drawDrip(ctx, d, cx, footY, usableH, bodyW, ry, candle, glowI) {
  const nx = d.x * 0.92;
  const curve = Math.sqrt(Math.max(0, 1 - nx * nx));
  const x = cx + nx * bodyW / 2;
  const edge = ry * curve;                       // front edge of the top ellipse at this x
  const yTop = footY - d.top * usableH + edge;
  const yBot = footY - d.bottom * usableH + edge * 0.6;
  if (yBot <= yTop + 0.5) return;
  const w = Math.max(3, d.width * bodyW * (0.6 + 0.4 * curve) * (candle.shape === 'TAPER' ? 1.5 : 1.15));
  // The bead at the tip grows with the drip instead of appearing at full size.
  const bulb = w * 0.62 * Math.min(1, (yBot - yTop) / (w * 1.6));
  ctx.save();
  ctx.globalAlpha = d.alpha == null ? 1 : d.alpha;
  const g = ctx.createLinearGradient(x - w / 2, 0, x + w / 2, 0);
  const base = mixHex(candle.melt, candle.wax, 1 - d.fresh * 0.6);
  g.addColorStop(0, mixHex(base, candle.shadow, 0.55));
  g.addColorStop(0.35, mixHex(base, '#ffffff', 0.12 + 0.12 * d.fresh));
  g.addColorStop(0.7, base);
  g.addColorStop(1, mixHex(base, candle.shadow, 0.7));
  ctx.fillStyle = g;
  ctx.beginPath();
  // Lip spreading over the rim, then a column that narrows and ends in a round bead.
  ctx.moveTo(x - w * 0.7, yTop - 1);
  ctx.quadraticCurveTo(x - w * 0.55, yTop + w * 0.4, x - w * 0.48, yTop + w);
  ctx.lineTo(x - w * 0.46, yBot - bulb * 1.2);
  ctx.arc(x, yBot - bulb, bulb, Math.PI, 0, true);
  ctx.lineTo(x + w * 0.48, yTop + w);
  ctx.quadraticCurveTo(x + w * 0.55, yTop + w * 0.4, x + w * 0.7, yTop - 1);
  ctx.closePath();
  ctx.fill();
  // Glossy highlight.
  ctx.strokeStyle = `rgba(255,255,255,${0.18 + 0.25 * d.fresh})`;
  ctx.lineWidth = Math.max(0.8, w * 0.14);
  ctx.lineCap = 'round';
  ctx.beginPath(); ctx.moveTo(x - w * 0.12, yTop + w * 0.8); ctx.lineTo(x - w * 0.12, yBot - bulb * 1.1); ctx.stroke();
  if (glowI > 0) {
    ctx.globalAlpha = 0.25 * glowI * (d.alpha == null ? 1 : d.alpha);
    ctx.fillStyle = '#ffb36a';
    ctx.beginPath(); ctx.arc(x - bulb * 0.25, yBot - bulb * 0.6, bulb * 0.35, 0, Math.PI * 2); ctx.fill();
  }
  ctx.restore();
}

function flamePath(ctx, fx, fy, h, w, sway) {
  const tipX = fx + sway * h, tipY = fy - h;
  ctx.beginPath();
  ctx.moveTo(tipX, tipY);
  ctx.bezierCurveTo(fx + w * 0.25 + sway * h * 0.5, fy - h * 0.62, fx + w * 0.62, fy - h * 0.22, fx + w * 0.42, fy - h * 0.02);
  ctx.bezierCurveTo(fx + w * 0.28, fy + w * 0.36, fx - w * 0.28, fy + w * 0.36, fx - w * 0.42, fy - h * 0.02);
  ctx.bezierCurveTo(fx - w * 0.62, fy - h * 0.22, fx - w * 0.25 + sway * h * 0.5, fy - h * 0.62, tipX, tipY);
  ctx.closePath();
}

function drawFlame(ctx, fx, fy, h, sway, t, candle, flick) {
  const w = h * 0.36;
  ctx.save();
  ctx.globalCompositeOperation = 'lighter';
  // Wide halo.
  const halo = ctx.createRadialGradient(fx, fy - h * 0.45, 0, fx, fy - h * 0.45, h * 1.7);
  halo.addColorStop(0, rgba(candle.outer, 0.32 * flick));
  halo.addColorStop(0.4, rgba(candle.outer, 0.08 * flick));
  halo.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = halo; ctx.fillRect(fx - h * 2, fy - h * 2.4, h * 4, h * 3.6);

  // Outer flame.
  ctx.shadowColor = rgba(candle.outer, 0.9); ctx.shadowBlur = h * 0.35;
  const og = ctx.createLinearGradient(0, fy + w * 0.3, 0, fy - h);
  og.addColorStop(0, 'rgba(70,110,255,0.55)');
  og.addColorStop(0.1, rgba(candle.outer, 0.55));
  og.addColorStop(0.35, rgba(mixHex(candle.outer, candle.core, 0.5), 0.85));
  og.addColorStop(0.75, rgba(candle.outer, 0.6));
  og.addColorStop(1, rgba(candle.outer, 0));
  ctx.fillStyle = og;
  flamePath(ctx, fx, fy, h, w, sway); ctx.fill();
  ctx.shadowBlur = 0;

  // Bright core.
  const ch = h * 0.66, cw = w * 0.58, cy = fy - h * 0.06;
  const cg = ctx.createLinearGradient(0, cy, 0, cy - ch);
  cg.addColorStop(0, 'rgba(255,255,255,0.0)');
  cg.addColorStop(0.18, rgba(candle.core, 0.9));
  cg.addColorStop(0.6, rgba(candle.core, 0.75));
  cg.addColorStop(1, rgba(candle.core, 0));
  ctx.fillStyle = cg;
  flamePath(ctx, fx, cy, ch, cw, sway * 0.8); ctx.fill();

  // Blue base around the wick.
  const bg = ctx.createRadialGradient(fx, fy - w * 0.05, 0, fx, fy - w * 0.05, w * 0.55);
  bg.addColorStop(0, 'rgba(60,90,255,0.0)');
  bg.addColorStop(0.55, 'rgba(80,120,255,0.35)');
  bg.addColorStop(1, 'rgba(80,120,255,0)');
  ctx.fillStyle = bg;
  ctx.beginPath(); ctx.ellipse(fx, fy - w * 0.05, w * 0.5, w * 0.42, 0, 0, Math.PI * 2); ctx.fill();
  ctx.restore();

  // Dark zone right around the wick (unburnt vapour).
  ctx.save();
  ctx.globalCompositeOperation = 'source-over';
  const dz = ctx.createRadialGradient(fx + 1, fy - w * 0.15, 0, fx + 1, fy - w * 0.15, w * 0.22);
  dz.addColorStop(0, 'rgba(60,30,10,0.35)'); dz.addColorStop(1, 'rgba(60,30,10,0)');
  ctx.fillStyle = dz; ctx.beginPath(); ctx.arc(fx + 1, fy - w * 0.15, w * 0.22, 0, Math.PI * 2); ctx.fill();
  ctx.restore();
}

function drawHolder(ctx, cx, baseY, W, holderH, glowI) {
  const dishR = W * 1.25;
  const g = ctx.createLinearGradient(cx - dishR, 0, cx + dishR, 0);
  g.addColorStop(0, '#5a4220'); g.addColorStop(0.35, '#d9b56e'); g.addColorStop(0.55, '#a8823f'); g.addColorStop(1, '#4a3518');
  ctx.fillStyle = g;
  ctx.beginPath(); ctx.ellipse(cx, baseY, dishR, dishR * 0.2, 0, 0, Math.PI * 2); ctx.fill();
  ctx.fillStyle = 'rgba(255,230,170,0.25)';
  ctx.beginPath(); ctx.ellipse(cx, baseY - 2, dishR * 0.9, dishR * 0.16, 0, Math.PI, 0); ctx.fill();
  // Cup.
  const cupW = W * 0.75;
  ctx.fillStyle = g;
  ctx.beginPath();
  ctx.moveTo(cx - cupW, baseY - 2);
  ctx.lineTo(cx - cupW * 0.85, baseY - holderH);
  ctx.ellipse(cx, baseY - holderH, cupW * 0.85, cupW * 0.17, 0, Math.PI, 0, false);
  ctx.lineTo(cx + cupW, baseY - 2);
  ctx.ellipse(cx, baseY - 2, cupW, cupW * 0.2, 0, 0, Math.PI, false);
  ctx.fill();
  if (glowI > 0) {
    ctx.fillStyle = `rgba(255,190,100,${0.2 * glowI})`;
    ctx.beginPath(); ctx.ellipse(cx - cupW * 0.25, baseY - holderH * 0.6, cupW * 0.2, holderH * 0.35, 0, 0, Math.PI * 2); ctx.fill();
  }
}

function drawGlassBack(ctx, cx, baseY, W, H, candle) {
  const gry = W * 0.11;
  ctx.fillStyle = 'rgba(255,255,255,0.04)';
  ctx.beginPath(); ctx.ellipse(cx, baseY - H * 0.9, W / 2, gry, 0, Math.PI, 0); ctx.lineTo(cx + W / 2, baseY); ctx.ellipse(cx, baseY, W / 2, gry, 0, 0, Math.PI, true); ctx.closePath(); ctx.fill();
  // Thick glass bottom.
  ctx.fillStyle = candle.glass;
  ctx.beginPath(); ctx.ellipse(cx, baseY - H * 0.03, W / 2 * 0.97, gry, 0, 0, Math.PI * 2); ctx.fill();
}

function drawGlassFront(ctx, cx, baseY, W, H, candle, soot, glowI, flameTop) {
  const top = baseY - H * 0.9, gry = W * 0.11;
  const x0 = cx - W / 2, x1 = cx + W / 2;
  ctx.save();
  ctx.beginPath(); ctx.moveTo(x0, top); ctx.lineTo(x0, baseY); ctx.ellipse(cx, baseY, W / 2, gry, 0, Math.PI, 0, true); ctx.lineTo(x1, top); ctx.ellipse(cx, top, W / 2, gry, 0, 0, Math.PI, false); ctx.closePath();
  ctx.clip();
  const gg = ctx.createLinearGradient(x0, 0, x1, 0);
  gg.addColorStop(0, rgba('#ffffff', 0.22)); gg.addColorStop(0.08, candle.glass); gg.addColorStop(0.5, 'rgba(255,255,255,0.03)'); gg.addColorStop(0.92, candle.glass); gg.addColorStop(1, rgba('#ffffff', 0.18));
  ctx.fillStyle = gg; ctx.fillRect(x0, top - gry, W, H + gry * 2);
  // Soot near the rim.
  if (soot > 0) {
    const sg = ctx.createLinearGradient(0, top, 0, top + H * 0.35);
    sg.addColorStop(0, `rgba(20,14,10,${0.55 * soot})`); sg.addColorStop(1, 'rgba(20,14,10,0)');
    ctx.fillStyle = sg; ctx.fillRect(x0, top - gry, W, H * 0.4);
  }
  // Warm light caught by the glass.
  if (glowI > 0) {
    const lg = ctx.createRadialGradient(cx, flameTop ?? top, 0, cx, flameTop ?? top, W * 0.8);
    lg.addColorStop(0, `rgba(255,190,110,${0.28 * glowI})`); lg.addColorStop(1, 'rgba(255,190,110,0)');
    ctx.fillStyle = lg; ctx.fillRect(x0, top - gry, W, H + gry);
  }
  // Specular stripes.
  ctx.fillStyle = 'rgba(255,255,255,0.22)'; ctx.fillRect(x0 + W * 0.12, top + 6, W * 0.05, H * 0.8);
  ctx.fillStyle = 'rgba(255,255,255,0.10)'; ctx.fillRect(x0 + W * 0.2, top + 10, W * 0.02, H * 0.7);
  ctx.restore();
  // Rim.
  ctx.strokeStyle = 'rgba(255,255,255,0.35)'; ctx.lineWidth = 1.5;
  ctx.beginPath(); ctx.ellipse(cx, top, W / 2, gry, 0, 0, Math.PI * 2); ctx.stroke();
  ctx.strokeStyle = 'rgba(255,255,255,0.15)';
  ctx.beginPath(); ctx.ellipse(cx, baseY, W / 2, gry, 0, 0, Math.PI); ctx.stroke();
}

// ---------- smoke wisps after the flame goes out ----------
function spawnSmoke(list, x, y, n = 1) {
  for (let i = 0; i < n; i++) list.push({ x, y, vx: (Math.random() - 0.5) * 6, vy: -18 - Math.random() * 14, life: 0, max: 2.5 + Math.random() * 1.5, r: 2 + Math.random() * 2, ph: Math.random() * 6 });
}
function stepSmoke(list, dt) {
  for (const p of list) { p.life += dt; p.x += (p.vx + Math.sin(p.life * 2.2 + p.ph) * 10) * dt; p.y += p.vy * dt; p.r += dt * 5; }
  for (let i = list.length - 1; i >= 0; i--) if (list[i].life > list[i].max) list.splice(i, 1);
}
function drawSmoke(ctx, list) {
  for (const p of list) {
    const a = 0.22 * (1 - p.life / p.max);
    const g = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r);
    g.addColorStop(0, `rgba(190,185,180,${a})`); g.addColorStop(1, 'rgba(190,185,180,0)');
    ctx.fillStyle = g; ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2); ctx.fill();
  }
}
