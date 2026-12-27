// Kosmetika tak, jak je na serveru: opravdové modely s texturami a pózami z resource packu, stopy, aury a emoty. Celý web na to má jedno WebGL.
import { VOX } from "./voxdata.js";
import { createView, quads, qAxis, qMul, qRot, calm } from "./voxel.js";
import { drawPlayer, steve } from "./player3d.js";
import { emitAura, TRAILP, drawParticle, EMOTE_LEN } from "./render3d.js";

const D = Math.PI / 180, B = 16, M = Math.random;
let V = null, cvs = null, tried = false;
function gl() {
  if (tried) return V; tried = true; cvs = document.createElement("canvas"); cvs.width = cvs.height = 16;
  V = createView(cvs, { env: { sun: [.62, .57, .5], sky: [.72, .7, .74], ground: [.46, .41, .4] }, onReady: () => V.texture("me", steve()) }); return V;
}
export const setSkin = (c) => { const go = () => { if (!gl()) return; V.ready ? V.texture("me", c || steve()) : setTimeout(go, 60); }; go(); };

/* ---------- jeden kus kosmetiky: díly, které jsou právě vidět (stejné pořadí póz jako ve hře) ---------- */
export function drawItem(V, name, p, q, s, now) {
  const L = VOX.cos[name]; if (!L) { V.draw(name, p, q, s); return; }
  const tk = Math.floor(now * 20); for (const [k, ft, on] of L) if (!on || on[Math.floor(tk / ft) % on.length] === "1") V.draw(k, p, q, s);
}
const BOX = new Map();
function bounds(name) {
  if (BOX.has(name)) return BOX.get(name); const a = [1e9, 1e9, 1e9], b = [-1e9, -1e9, -1e9], bal = name.startsWith("balloon");
  for (const k of VOX.cos[name] ? VOX.cos[name].map((x) => x[0]) : [name]) { const v = quads(k); for (let i = 0; i < v.length; i += 36) {
    if (bal) { let x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9; for (let j = 0; j < 36; j += 9) { x0 = Math.min(x0, v[i + j]); x1 = Math.max(x1, v[i + j]); z0 = Math.min(z0, v[i + j + 2]); z1 = Math.max(z1, v[i + j + 2]); } if (x1 - x0 < 1.3 && z1 - z0 < 1.3) continue; }
    for (let j = 0; j < 36; j += 9) for (let c = 0; c < 3; c++) { a[c] = Math.min(a[c], v[i + j + c]); b[c] = Math.max(b[c], v[i + j + c]); } } }
  const r = { c: a.map((v, i) => (v + b[i]) / 2), r: Math.max(Math.hypot(b[0] - a[0], b[2] - a[2]) * .96, (b[1] - a[1]) * 1.12) }; BOX.set(name, r); return r;
}

/* ---------- částice ---------- */
const LIFE = { flame: [8, 20, 0, -.04], soul: [8, 20, 0, -.04], heart: [16, 16, .1, 0], note: [6, 6, 0, 0], rod: [60, 72, -.0003, .02], leaf: [100, 140, -.006, 0], witch: [8, 16, .02, 0], rainbow: [10, 20, 0, 0], snow: [80, 120, -.002, 0], spark: [7, 11, 0, 0], cloud: [8, 20, .004, 0], sculk: [40, 40, .002, 0], sga: [30, 40, -.02, 0], glowp: [12, 40, 0, 0], portal: [40, 50, .005, 0], totem: [60, 72, .01, 0], happy: [20, 30, 0, 0] };
const g4 = () => (M() + M() + M() + M() - 2) * .5;
function emitTrail(id, P, now, out) {                                             // Cosmetics.tickTrails: 2 částice u nohou každé 2 ticky
  const ty = TRAILP[id] || "rod", L = LIFE[ty] || [20, 20, 0, 0], hue = now * 66 % 360 | 0;
  for (let k = 0; k < 2; k++) { const life = L[0] + M() * (L[1] - L[0]), col = ty === "note" ? `hsl(${M() * 360 | 0},90%,55%)` : ty === "totem" ? (M() < .5 ? "#8ee84a" : "#ffe05a") : `hsl(${hue},100%,55%)`;
    out.push({ type: ty, p: [P[0] + g4() * .4 * B, 2.4 + g4() * .1 * B, P[2] + g4() * .4 * B], l: 1, d: 1 / life, sz: ty === "rod" || ty === "totem" ? 1 - M() * .3 : 1, col, v: [g4() * .01, (L[3] ? 0 : g4() * .01) + Math.abs(L[3]) * .25, g4() * .01], gy: L[2], floor: 1, fire: ty === "flame" || ty === "soul" }); }
}
const add = (out, type, x, y, z, o = {}) => out.push({ type, p: [x * B, y * B, z * B], v: o.v || [0, 0, 0], l: 1, d: 1 / (o.life || 18), col: o.col, sz: o.sz || 1 });
const dust = (out, x, y, z, col, sz = 1.2, life = 18) => add(out, "dust", x, y, z, { col, sz, life: life * (.6 + M() * .8) }), rb = (h) => `hsl(${h * 360 % 360 | 0},85%,58%)`;
/** efekty emotů = Emotes.extra v pluginu (t = ticky od začátku) */
function emitEmote(id, t, out, say) {
  const ring = (r, n, col, y) => { for (let i = 0; i < n; i++) { const a = i / n * 6.283; dust(out, Math.cos(a) * r, y, Math.sin(a) * r, col, 1.2, 10); } }, conf = (n, w, y, h) => { for (let k = 0; k < n; k++) dust(out, (M() - .5) * w, y + M() * h, (M() - .5) * w, rb(M()), 1.4); };
  if (id === "love") { for (let k = 0; k < 2; k++) { const a = t * .45 + k * Math.PI; dust(out, Math.cos(a) * .8, .2 + t * .06 % 2, Math.sin(a) * .8, k ? "#ff9ec4" : "#ff4d8d", 1.3); } if (t % 10 === 0) say("❤", "#ff5a6e"); }
  else if (id === "cheer") { if (t % 6 === 0) conf(6, 1.4, 1, 1.8); }
  else if (id === "dance" || id === "twerk") { for (let k = 0; k < 2; k++) { const a = t * .35 + k * Math.PI; dust(out, Math.cos(a), .1 + .9 * Math.abs(Math.sin(t * .2 + k)), Math.sin(a), rb(t * .02 + k * .5), 1.3); } if (t % 14 === 0) say(id === "twerk" ? "♫" : "♪", id === "twerk" ? "#ff8af0" : "#7fd8ff"); }
  else if (id === "hi") { if (t % 6 === 0 && t < 40) add(out, "rod", .5 + (M() - .5) * .4, 1.9 + M() * .3, -.3, { life: 24 }); if (t === 4) say("✌", "#ffe05a"); }
  else if (id === "spin") for (let k = 0; k < 4; k++) { const y = (t * .15 + k * .5) % 2.2, a = t * .9 + k * Math.PI / 2, r = .3 + y * .45; dust(out, Math.cos(a) * r, y, Math.sin(a) * r, k % 2 ? "#ffffff" : "#9fe8ff", 1.3, 14); }
  else if (id === "rocket") { if (t > 7 && t < 34) for (let k = 0; k < 3; k++) add(out, "flame", (M() - .5) * .4, .15, (M() - .5) * .4, { life: 12, v: [0, -.02, 0] }); if (t === 22) conf(26, 1.8, 1.2, 1.4); }
  else if (id === "gg") { if (t % 4 === 0 && t < 34) conf(4, 1.6, 1.2, 1.4); if (t === 2) say("GG", "#7df06a", 1.4); }
  else if (id === "clap") { if (t % 10 === 0) for (let k = 0; k < 5; k++) add(out, "spark", (M() - .5) * .5, 1.25 + M() * .3, -.6, { life: 8, v: [(M() - .5) * .05, M() * .04, -.02] }); }
  else if (id === "sleep") { if (t > 30 && t % 20 === 0) say("z", "#9fb6ff"); }
  else if (id === "rage") { if (t % 8 === 0) ring(.6 + t % 16 * .05, 16, "#ff2a2a", .15); if (t % 12 === 0) say("⚡", "#ff5a3a"); }
  else if (id === "bow") { if (t === 10) for (let k = 0; k < 3; k++) ring(.8 + k * .5, 16 + k * 6, k === 1 ? "#ffd60a" : "#ffffff", .1); }
  else if (id === "fly") { if (t % 2 === 0) add(out, "cloud", (M() - .5) * 1.2, .9 + (M() - .5) * .3, .9, { life: 14, v: [0, 0, .06] }); }
  else if (id === "swim") { if (t % 3 === 0) add(out, "glowp", (M() - .5) * 1.2, .8, (M() - .5) * 1.6, { life: 14, v: [0, .02, 0] }); if (t % 18 === 0) say("≈", "#7fe0ea"); }
  else if (id === "dead") { if (t === 16) for (let k = 0; k < 9; k++) add(out, "soul", (M() - .5) * 1.4, .2 + M() * .3, (M() - .5) * .5, { life: 26, v: [0, .025, 0] }); if (t === 18) say("☠", "#cfd6e4"); }
}

/* ---------- jedna scéna (hlavní náhled i malé karty) ---------- */
export function scene() { return { fx: [], sym: [], tk: null, t0: 0, walk: 0, emote: null, bump: 0 }; }
const vh = (st) => st.fit || (st.trail ? 62 : st.balloon ? 60 : 52);
/** st = {hat, balloon, trail, aura (názvy), yaw, pitch, fit, base, loop}; s = scene(); kreslí do ctx o velikosti W×H */
export function drawScene(ctx, W, H, dpr, st, s, now, bg = null) {
  if (!gl() || !V.ready) return false;
  if (st.emote && !s.emote && (st.loop || s.play)) { s.emote = st.emote; s.t0 = now; s.play = false; }
  let t = s.emote ? now - s.t0 : 0; if (s.emote && t > EMOTE_LEN[s.emote] + (st.loop ? .7 : 0)) { s.emote = null; t = 0; }
  const em = s.emote && t <= EMOTE_LEN[s.emote] ? s.emote : null;
  s.walk += ((st.trail && !em ? 1 : 0) - s.walk) * .07; const k = s.walk > .01 ? s.walk : 0, r = st.round || 1, an = now * .55, P = [Math.sin(an) * 10 * r * k, 0, Math.cos(an) * 7 * r * k], face = Math.atan2(-Math.cos(an) * 10, Math.sin(an) * 7) * k, sw = Math.sin(now * 7) * 32 * k, y = Math.abs(Math.cos(now * 7)) * .6 * k;
  s.bump *= .86; P[1] = y + Math.sin(Math.min(1, s.bump) * Math.PI) * 2.2;
  /* částice žijí po 2 ticích jako na serveru */
  if (s.tk == null || now - s.tk > .6) s.tk = now; const prev = s.last ?? now, dk = Math.min(4, (now - prev) * 20); s.last = now;
  while (s.tk + .1 <= now) { s.tk += .1; const n = Math.round(s.tk * 10); if (st.trail && k > .5) emitTrail(st.trail, P, now, s.fx); if (st.aura && !em) emitAura(st.aura, n * 2, P, s.fx);
    if (em) { const e = Math.round((s.tk - s.t0) * 10) * 2; if (e >= 0) emitEmote(em, e, s.fx, (c, col, z = 1) => s.sym.push({ c, col, z, l: 1, x: (M() - .5) * 8, y: 34 })); } }
  s.fx = s.fx.filter((a) => (a.l -= a.d * dk) > 0); for (const a of s.fx) { if (a.gy) a.v[1] -= a.gy * .05 * dk; if (a.type === "leaf") a.v[0] += Math.sin(now * 3 + a.p[2]) * .0004; for (let i = 0; i < 3; i++) a.p[i] += a.v[i] * B * dk; if (a.floor && a.p[1] < .3) { a.p[1] = .3; a.v[0] *= .5; a.v[2] *= .5; } if (a.fire) a.sz = 1 - (1 - a.l) ** 2 * .5; }
  /* kamera obíhá kolem postavy, světlo jde s ní */
  const h = vh(st), base = st.base ?? .86, cy = h * (base - .5), F = .32, d = h / 2 / Math.tan(F / 2), yw = (st.yaw || 0) * D, pt = (st.pitch ?? 9) * D, R = qAxis(0, 1, 0, yw), eye = qRot(R, [0, Math.sin(pt) * d, -Math.cos(pt) * d]); eye[1] += cy;
  const pw = Math.max(1, Math.round(W * dpr)), ph = Math.max(1, Math.round(H * dpr)); if (cvs.width < pw || cvs.height < ph) { cvs.width = Math.max(cvs.width, pw); cvs.height = Math.max(cvs.height, ph); }
  V.rect = [pw, ph]; V.env.sunDir = qRot(R, [-.42, .62, -.66]); V.camera(eye, [0, cy, 0], F, st.shift || 0); V.begin();
  if (st.npc) { V.npc(st.npc, now / 18, [0, 0, 0], 0, 1.25); ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.clearRect(0, 0, pw, ph); ctx.drawImage(cvs, 0, cvs.height - ph, pw, ph, 0, 0, pw, ph); return true; }
  const gear = []; if (st.hat) { const [tr, sc] = VOX.head[st.hat]; gear.push([st.hat, [0, 26.25 + tr[1] * .586, 0], .586 * sc]); }
  const pose = { pra_right_arm: [-sw * .8, 0, 2.5], pla_left_arm: [sw * .8, 0, -2.5], prl_right_leg: [sw, 0, 0], pll_left_leg: [-sw, 0, 0], prfl_right_foreleg: [Math.min(0, sw) * .7, 0, 0], plfl_left_foreleg: [Math.min(0, -sw) * .7, 0, 0], h_ph_head: [Math.sin(now * 2.2) * 2, Math.sin(now * .7) * 7, 0], pc_chest: [Math.sin(now * 2.2) * 1.2, 0, 0], prfa_right_forearm: [6 * k, 0, 0], plfa_left_forearm: [6 * k, 0, 0] };
  let hand = null;
  drawPlayer(V, "me", P, face, em, now, null, { pose: em ? null : pose, at: em ? t : null, on: (bone, pos, q) => { if (bone === "h_ph_head") for (const [m, o, sc] of gear) { const v = qRot(q, o); drawItem(V, m, [pos[0] + v[0], pos[1] + v[1], pos[2] + v[2]], q, sc, now); } if (bone === "plfa_left_forearm") { const v = qRot(q, [-5.6, 11.5, 0]); hand = [pos[0] + v[0], pos[1] + v[1], pos[2] + v[2]]; } } });
  if (st.balloon) { const Rf = qAxis(0, 1, 0, face), o = qRot(Rf, [-13, 0, 3]), bp = [P[0] + o[0], 37.6 + Math.sin(now * 1.67) * 1.9, P[2] + o[2]], sq = qMul(Rf, qAxis(0, 0, 1, Math.sin(now * 1.2) * .07)); drawItem(V, st.balloon, bp, sq, .5, now);
    if (hand) { const a = [bp[0], bp[1] - 7.6, bp[2]], v = [a[0] - hand[0], a[1] - hand[1], a[2] - hand[2]], L = Math.hypot(...v), n = [v[0] / L, v[1] / L, v[2] / L], ax = [n[2], 0, -n[0]], al = Math.hypot(ax[0], ax[2]) || 1; V.draw("b_white", [(a[0] + hand[0]) / 2, (a[1] + hand[1]) / 2, (a[2] + hand[2]) / 2], qAxis(ax[0] / al, 0, ax[2] / al, Math.acos(Math.max(-1, Math.min(1, n[1])))), [.018, L / 16, .018]); } }
  /* složení: částice za postavou, postava, částice před ní */
  const mid = Math.hypot(eye[0] - P[0], eye[2] - P[2]), sc = H / h, Lp = s.fx.map((a) => ({ a, z: Math.hypot(eye[0] - a.p[0], eye[2] - a.p[2]), s: V.project(a.p) })).sort((a, b) => b.z - a.z);
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0); ctx.clearRect(0, 0, W, H); if (bg) bg(ctx, W, H);
  const part = (x) => drawParticle(ctx, x.s[0] / dpr, x.s[1] / dpr, sc, x.a), I = () => { ctx.save(); ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.drawImage(cvs, 0, cvs.height - ph, pw, ph, 0, 0, pw, ph); ctx.restore(); };
  for (const x of Lp) if (x.z > mid) part(x); I(); for (const x of Lp) if (x.z <= mid) part(x);
  s.sym = s.sym.filter((q) => (q.l -= dk / 26) > 0); for (const q of s.sym) { const z = V.project([q.x, q.y + (1 - q.l) * 8, 0]); ctx.globalAlpha = Math.min(1, q.l * 2.4); ctx.font = `700 ${4.6 * sc * q.z}px "MC Ten X", sans-serif`; ctx.textAlign = "center"; ctx.lineWidth = Math.max(2, sc * .8); ctx.strokeStyle = "#1a1012"; ctx.strokeText(q.c, z[0] / dpr, z[1] / dpr); ctx.fillStyle = q.col; ctx.fillText(q.c, z[0] / dpr, z[1] / dpr); } ctx.globalAlpha = 1;
  return true;
}
/** samotný model uprostřed (karty, menu, bedny) */
export function drawModel(ctx, W, H, dpr, name, now, o = {}) {
  if (!gl() || !V.ready) return false; const b = bounds(name), F = .4, d = b.r * (o.zoom || .62) / Math.tan(F / 2), pt = (o.pitch ?? 20) * D, pet = name.startsWith("pet_"), yw = o.yaw != null ? o.yaw * D : pet ? .45 + Math.sin(now * .9) * .38 : name.startsWith("balloon") ? Math.sin(now * .8) * .5 : now * .7 + .6;
  const pw = Math.round(W * dpr), ph = Math.round(H * dpr); if (cvs.width < pw || cvs.height < ph) { cvs.width = Math.max(cvs.width, pw); cvs.height = Math.max(cvs.height, ph); }
  const q = qAxis(0, 1, 0, yw), c = qRot(q, b.c); V.rect = [pw, ph]; V.env.sunDir = [-.42, .62, -.66]; V.camera([0, Math.sin(pt) * d, -Math.cos(pt) * d], [0, 0, 0], F); V.begin();
  drawItem(V, name, [-c[0], -c[1] + (o.still ? 0 : Math.sin(now * 1.8) * b.r * .025), -c[2]], q, 1, now); if (o.also) o.also(V, [-c[0], -c[1], -c[2]], q);
  ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.clearRect(0, 0, pw, ph); ctx.drawImage(cvs, 0, cvs.height - ph, pw, ph, 0, 0, pw, ph); return true;
}

/** vlastní 3D záběr: draw3(V) kreslí modely, over(ctx, P, měřítko) obrázky přes ně */
export function paint(ctx, W, H, dpr, eye, at, F, env, draw3, over) {
  if (!gl() || !V.ready) return false; const pw = Math.round(W * dpr), ph = Math.round(H * dpr); if (cvs.width < pw || cvs.height < ph) { cvs.width = Math.max(cvs.width, pw); cvs.height = Math.max(cvs.height, ph); }
  const old = {}; for (const k in env) { old[k] = V.env[k]; V.env[k] = env[k]; } V.rect = [pw, ph]; V.camera(eye, at, F); V.begin(); draw3(V); Object.assign(V.env, old);
  ctx.setTransform(1, 0, 0, 1, 0, 0); ctx.clearRect(0, 0, pw, ph); ctx.drawImage(cvs, 0, cvs.height - ph, pw, ph, 0, 0, pw, ph); ctx.setTransform(dpr, 0, 0, dpr, 0, 0); over?.(ctx, (p) => { const q = V.project(p); return [q[0] / dpr, q[1] / dpr]; }, H / 620); return true;
}

/* ---------- živé obrázky: <canvas class="m3" data-m="model"> nebo data-fx="aura:LOVE" / "trail:FLAME" / data-emo="dance" ---------- */
const ST = new WeakMap(), jobs = new Set(); let near = new Set(), io = null, turn = 0, run = false;
export function live(root = document) {
  if (!io) io = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) near.add(e.target); else near.delete(e.target); }), { rootMargin: "60px" });
  for (const c of near) if (!c.isConnected) { near.delete(c); io.unobserve(c); }
  root.querySelectorAll("canvas.m3").forEach((c) => { if (!ST.has(c)) { ST.set(c, scene()); io.observe(c); } }); start();
}
/** přidá vlastní kreslení (velký náhled, obchod, návody); f(now) se volá, jen když je plátno vidět */
export function onFrame(canvas, f) { const j = { on: false, f }; jobs.add(j); new IntersectionObserver((e) => { j.on = e[0].isIntersecting; }).observe(canvas); start(); }
export function fitCanvas(c, max = 1.75) { const w = c.clientWidth, h = c.clientHeight, dpr = Math.min(max, devicePixelRatio || 1); if (!w || !h) return null; const W = Math.round(w * dpr), H = Math.round(h * dpr); if (c.width !== W || c.height !== H) { c.width = W; c.height = H; } return [w, h, dpr]; }
function card(c, now) {
  const z = fitCanvas(c, 1.5); if (!z) return; const x = c.getContext("2d"), d = c.dataset, s = ST.get(c); let ok;
  if (d.m) ok = drawModel(x, z[0], z[1], z[2], d.m, now + (c._o ??= M() * 3), d.zoom ? { zoom: +d.zoom } : {});
  else { const [a, id] = (d.fx || "").split(":"); ok = drawScene(x, z[0], z[1], z[2], { fit: d.emo ? (d.emo === "rocket" ? 58 : 47) : a === "trail" ? 41 : 46, base: d.emo ? .87 : a === "trail" ? .9 : .87, yaw: d.emo === "clap" || d.emo === "bow" || d.emo === "gg" || d.emo === "sit" || d.emo === "twerk" ? 48 : d.emo === "swim" || d.emo === "fly" || d.emo === "sleep" ? 68 : 24, pitch: 12, round: .8, [a]: id, emote: d.emo, loop: true }, s, now); }
  if (ok && !c._r) { c._r = true; c.classList.add("on"); }
}
function start() {
  if (run) return; run = true;
  const go = (n) => { requestAnimationFrame(go); if (document.hidden) return; const now = n / 1000; for (const j of jobs) if (j.on) j.f(now);
    const L = [...near].filter((c) => c.isConnected && c.offsetParent && !(calm && c._r)); if (!L.length) return; const m = Math.min(L.length, Math.max(5, Math.ceil(L.length / 2))); for (let i = 0; i < m; i++) card(L[turn++ % L.length], now); };
  requestAnimationFrame(go);
}
