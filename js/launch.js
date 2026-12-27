// Start rakety řízený scrollováním: silo -> odpočet -> obloha -> Měsíc, stanice a přistání na Marsu.
import { $ } from "./util.js";
import { createView, loop, merge, qAxis, qMul, calm } from "./voxel.js";
import { clamp } from "./film.js";

const B = 16, rnd = (a, b = 0, c = 0) => { const s = Math.sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453; return s - Math.floor(s); }, lerp = (a, b, k) => a + (b - a) * k, sm = (k) => k * k * (3 - 2 * k);
/** koule z kostek, jen viditelné stěny */
function ball(R, pick) {
  const L = [], inn = (x, y, z) => x * x + y * y + z * z <= R * R - 3;
  for (let x = -R; x <= R; x++) for (let y = -R; y <= R; y++) for (let z = -R; z <= R; z++) { if (!inn(x, y, z)) continue;
    const f = (inn(x, y, z - 1) ? 0 : 1) | (inn(x, y, z + 1) ? 0 : 2) | (inn(x - 1, y, z) ? 0 : 4) | (inn(x + 1, y, z) ? 0 : 8) | (inn(x, y + 1, z) ? 0 : 16) | (inn(x, y - 1, z) ? 0 : 32); if (f) L.push({ m: pick(x, y, z), p: [x * B, y * B, z * B], f }); }
  return merge(L);
}
/** silo v zemi a krajina kolem (survival je normální svět s trávou) */
function ground() {
  const L = [], R = 5, D = 15;
  for (let x = -30; x <= 30; x++) for (let z = -7; z <= 26; z++) { const d = Math.hypot(x, z); if (d < R || z < -2) continue;
    const hill = Math.round(Math.max(0, z - 9) * .22 * (.6 + rnd(Math.floor(x / 5), Math.floor(z / 5)))); for (let k = 0; k <= Math.min(hill, 2); k++) L.push({ m: k === 0 ? "b_grass" : "b_dirt", p: [x * B, (hill - k) * B, z * B] }); }
  for (let y = 1; y <= D; y++) for (let x = -R - 1; x <= R + 1; x++) for (let z = -R - 1; z <= R + 1; z++) { const d = Math.hypot(x, z); if (d < R || d > R + 1.45 || z < -2) continue; L.push({ m: y < 3 ? "b_dirt" : y % 5 === 0 ? "b_plate" : rnd(x, y, z) > .86 ? "b_deep" : "b_rock", p: [x * B, -y * B, z * B] }); }
  /* řez zemí po stranách sila, ať není vidět díra do oblohy */
  for (let y = 1; y <= D + 16; y++) for (let x = -30; x <= 30; x++) { if (Math.abs(x) <= R + 1 && y <= D) continue; const r = rnd(x, y, 5); L.push({ m: y < 3 ? "b_dirt" : r > .94 ? "b_copper" : r > .8 ? "b_deep" : "b_rock", p: [x * B, -y * B, -2 * B], f: 1 }); }
  for (let y = 3; y < D; y += 5) for (const x of [-4, 4]) L.push({ m: "g_lamp", p: [x * B, -y * B, 3 * B], s: [.6, .3, .3] });
  for (let x = -5; x <= 5; x++) for (let z = -3; z <= 5; z++) if (Math.hypot(x, z) < 6) L.push({ m: (x + z) % 2 ? "b_plate" : "b_iron", p: [x * B, -D * B, z * B] });
  for (const [x, z] of [[-11, 5], [-16, 12], [10, 7], [15, 13], [-7, 15], [19, 6], [-20, 6]]) { const h = 3 + Math.floor(rnd(x, z) * 3), g = Math.round(Math.max(0, z - 9) * .22 * (.6 + rnd(Math.floor(x / 5), Math.floor(z / 5)))); for (let y = 1; y <= h; y++) L.push({ m: "b_log", p: [x * B, (g + y) * B, z * B] }); for (let a = -2; a <= 2; a++) for (let c = -2; c <= 2; c++) for (let y = 0; y < 3; y++) if (Math.abs(a) + Math.abs(c) + y < 4) L.push({ m: "b_leaf", p: [(x + a) * B, (g + h + y) * B, (z + c) * B] }); }
  return merge(L);
}
/** přistávací plocha na Marsu: kráter, skály a kopule lobby */
function marsLand() {
  const L = [], h = (x, z) => { const d = Math.hypot(x, z); if (d < 9) return 0; return Math.max(0, Math.round((rnd(Math.floor(x / 4), Math.floor(z / 4), 2) * 5 + rnd(Math.floor(x / 9), Math.floor(z / 9), 4) * 8 - 3) * Math.min(1, (d - 9) / 14))); };
  for (let x = -40; x <= 40; x++) for (let z = -21; z <= 40; z++) { const y = z < -9 ? 0 : h(x, z), lo = Math.min(h(x, z - 1), h(x - 1, z), h(x + 1, z)); for (let k = y; k >= Math.max(lo, y - 9); k--) L.push({ m: k === y ? (rnd(x, z) > .85 ? "b_terra" : "b_sand") : (y - k) % 3 ? "b_terra" : "b_rock", p: [x * B, k * B, z * B], f: k === y ? 29 : 13 }); }
  for (let i = 0; i < 28; i++) { const a = i / 28 * 6.283; L.push({ m: i % 4 ? "b_plate" : "g_lamp", p: [Math.cos(a) * 88, 9, Math.sin(a) * 88], q: qAxis(0, 1, 0, -a), s: [.9, .3, 1.1] }); } for (let x = -4; x <= 4; x++) for (let z = -4; z <= 4; z++) if (Math.hypot(x, z) < 5) L.push({ m: (x + z) % 2 ? "b_plate" : "b_basalt", p: [x * B, 8.5, z * B], s: [1, .1, 1] });
  const cx = -250, cz = 270, R = 90, cy = h(-16, 17) * B; for (let i = 0; i < 12; i++) for (let k = 0; k < 6; k++) { const a = i / 12 * 6.283, e = (k + .5) / 6 * 1.571; L.push({ m: "b_white", p: [cx + Math.cos(a) * Math.cos(e) * R, cy + Math.sin(e) * R, cz + Math.sin(a) * Math.cos(e) * R], q: qMul(qAxis(0, 1, 0, -a), qAxis(0, 0, 1, e)), s: [.2, 1.6, .2] }); } L.push({ m: "g_cyan", p: [cx, cy + 8, cz], s: [4, .6, 4] }, { m: "g_lamp", p: [cx, cy + 26, cz], s: [1, 2.6, 1] });
  return merge(L);
}
function station() {
  const L = [], add = (m, x, y, z, sx, sy, sz) => L.push({ m, p: [x, y, z], s: [sx, sy, sz] });
  add("b_white", 0, 0, 0, 2.6, 2.6, 7); add("b_plate", 0, 0, 0, 2.8, 2.8, 1); add("b_plate", 0, 0, -58, 2, 2, .6); add("b_copper", 0, 0, 58, 2, 2, .6); add("b_iron", 0, 0, 0, 14, .5, .5);
  for (const s of [-1, 1]) { for (let i = 0; i < 3; i++) for (const k of [-1, 1]) { add("b_blue", s * (58 + i * 30), k * 30, 0, 1.7, 2.8, .18); add("b_iron", s * (58 + i * 30), k * 30, 1.6, 1.8, .14, .1); } add("b_white", s * 26, 0, 24, 1.6, 1.6, 2.2); }
  for (let i = -2; i <= 2; i++) add(i % 2 ? "g_cyan" : "g_lamp", i * 1, 4, i * 18 - 6, 2.7, .5, .5);
  for (let i = 0; i < 20; i++) { const a = i / 20 * Math.PI * 2; L.push({ m: i % 5 ? "b_white" : "g_cyan", p: [Math.cos(a) * 62, Math.sin(a) * 62, 30], q: qAxis(0, 0, 1, a), s: [.7, 1.28, .9] }); }
  return merge(L);
}
export function startLaunch() {
  const sec = $("let"), cv = $("let3d"), cnt = $("letCount"), stops = [...sec.querySelectorAll(".lstop")]; if (calm) { sec.classList.add("still"); return; }
  let V; try { V = createView(cv, { env: { sunDir: [-.55, .55, -.63], sun: [.95, .86, .72], sky: [.5, .56, .66], ground: [.26, .24, .28], fogC: [0, 0, 0], fog: [1e4, 2e4] }, onReady: () => cv.classList.add("on") }); } catch (e) { console.warn("Raketa:", e); }
  if (!V) { sec.classList.add("still"); return; }
  let built = false; const build = () => { built = true; V.add("ground", ground()); V.add("moon", ball(8, (x, y, z) => { const c = [[4, 4, -6, 3], [-4, -1, -7, 2.4], [2, -5, -6, 2.2], [-3, 6, -5, 1.8], [7, 0, -4, 2]]; return c.some(([a, b, d, r]) => Math.hypot(x - a, y - b, z - d) < r) ? "b_plate" : "b_white"; }));
    V.add("mars", ball(9, (x, y, z) => { const k = Math.sin(y * .8 + Math.sin(x * .45 + z * .35) * 1.3); return y > 7 || y < -8 ? "b_white" : k > .55 ? "b_sand" : k < -.45 ? "b_rock" : "b_terra"; })); V.add("land", marsLand()); V.add("station", station());
    const s = []; for (let i = 0; i < 260; i++) s.push({ m: "g_lamp", p: [(rnd(i, 1) - .5) * 2600, (rnd(i, 2) - .5) * 1700, 900 + rnd(i, 3) * 700], s: .12 + rnd(i, 4) * .22 }); V.add("stars", merge(s)); };
  let q = 0, tilt = 0, mars = 0; const puff = Array.from({ length: 34 }, (_, i) => ({ a: rnd(i, 7) * 6.28, r: .5 + rnd(i, 8), s: .7 + rnd(i, 9) * 1.1, h: rnd(i, 10) }));
  loop(cv, V, (t, dt) => {
    if (!built) build();
    const r = sec.getBoundingClientRect(), vh = innerHeight, target = clamp(-r.top / Math.max(1, r.height - vh)); q += (target - q) * Math.min(1, dt * 7);
    const asp = V.size(1.6), go = clamp((q - .24) / .2), up = go * go * (3 - 2 * go), travel = up * 2300, space = clamp((q - .34) / .14), idle = q < .24;
    // obloha: den -> tma
    sec.style.setProperty("--sp", space.toFixed(3)); sec.style.setProperty("--sun", (1 - space).toFixed(3));
    const nar = asp < 1, shake = go > 0 && go < 1 ? (1 - space) * 1.8 : 0, sx = nar ? 0 : lerp(26, -34, space), cam = [sx + Math.sin(t * 41) * shake, 26 + Math.sin(t * 37) * shake, nar ? -560 : -330];
    V.camera(cam, [sx, nar ? -34 : lerp(20, 0, space), 0], .62); const E = V.env; E.sky = [lerp(.62, .34, space), lerp(.66, .37, space), lerp(.72, .5, space)]; E.ground = [lerp(.4, .2, space), lerp(.38, .17, space), lerp(.36, .24, space)];
    const burn = clamp((q - .2) / .05) * clamp((.975 - q) / .015), fl = burn * (.85 + .15 * Math.sin(t * 60)); if (mars > 0) { E.sky = [.58, .44, .5].map((v, i) => lerp([.34, .37, .5][i], v, mars)); E.ground = [.2, .17, .24].map((v, i) => lerp(v, [.42, .25, .22][i], mars)); } E.fogC = [.9, .5, .32]; E.fog = mars > .5 ? [420, 1300] : [1e4, 2e4]; E.lights = burn ? [{ p: [0, -62, -34], r: 280, c: [1.5 * fl, .8 * fl, .3 * fl] }] : [];
    V.begin();
    if (space > .55 && mars < .5) V.draw("stars", [0, -((q - .34) * 900), 0], undefined, 1);
    if (travel < 1500) V.draw("ground", [0, 190 - travel, 60]);
    // planety proletí shora dolů, každá má svůj úsek
    const pass = (name, a, b, x, z, s, spin) => { const k = (q - a) / (b - a); if (k < -.15 || k > 1.15) return; const m = k - .5, y = -Math.sign(m) * Math.pow(Math.abs(m) * 2, 1.9) * 330 - m * 60; V.draw(name, [nar ? x * .35 : x, y + (nar ? 70 : 20), z], spin, s); };
    pass("moon", .46, .66, -215, 190, 1, qAxis(0, 1, 0, t * .08)); pass("station", .63, .8, -190, 60, 1.05, qMul(qAxis(1, 0, 0, .35), qAxis(0, 1, 0, .7 + t * .12))); 
    // Mars: planeta se blíží, pak se pod raketou otevře povrch a měkce dosedne
    const near = clamp((q - .735) / .115), down = clamp((q - .87) / .1), soft = 1 - (1 - down) ** 3; mars = clamp((q - .855) / .035); sec.style.setProperty("--mars", mars.toFixed(3)); if (near > 0 && mars < 1) V.draw("mars", [nar ? -40 : -120, lerp(470, 0, sm(near)), lerp(420, 210, near)], qAxis(0, 1, 0, -t * .07), 1.1 + near * .5); if (mars > 0) V.draw("land", [0, lerp(-900, -52, soft), 0]);
    tilt += ((space > .5 && q < .85 ? .34 + Math.sin(t * .6) * .05 : 0) - tilt) * Math.min(1, dt * 1.6); const rq = qMul(qAxis(0, 0, 1, tilt), qAxis(0, 1, 0, .6 + (space ? t * .25 : 0)));
    V.draw("rocket_big", [0, idle ? 0 : Math.sin(t * 1.3) * 2 * space, 0], rq, 3.4);
    if (burn) { const dir = [Math.sin(tilt), -Math.cos(tilt)]; for (let i = 0; i < 9; i++) { const k = (i / 9 + t * 3.1) % 1, d = 37 + k * (nar ? 44 : 50 + 50 * go) * (1 - mars * .55), w = (1 - k * .82) * 1.45 * fl; V.draw(k < .16 ? "g_lamp" : "g_fire", [dir[0] * d + (rnd(i, Math.floor(t * 20)) - .5) * 5, dir[1] * d, (rnd(i, 3) - .5) * 5], qAxis(0, 1, 0, i), [w, .9, w]); } }
    const dust = mars > 0 ? clamp((down - .6) / .3) * clamp((1.0 - q) / .03) : 0; if (dust > 0) for (const p of puff) { const k = (p.h + t * .5) % 1, d = 30 + k * 170 * p.r; V.draw("b_sand", [Math.cos(p.a) * d, lerp(-900, -52, soft) + 14 + k * 26 * p.r, Math.sin(p.a) * d * .8], qAxis(0, 1, 0, p.a + t), p.s * (1 - k) * dust * .9); }
    if (burn && space < 1) for (const p of puff) { const k = (p.h + t * .55) % 1, d = 26 + k * 120 * p.r, f = (1 - k) * burn * (1 - space); V.draw("b_white", [Math.cos(p.a) * d, -44 + k * 34 * p.r - travel * .25 * k, 20 + Math.sin(p.a) * d * .5], qAxis(0, 1, 0, p.a + t), p.s * f * 1.7, [.72, .7, .72]); }
    V.end();
    // texty
    const n = q > .1 && q < .235 ? 3 - Math.floor((q - .1) / .045) : 0, txt = n > 0 ? String(n) : q >= .235 && q < .3 ? "START" : ""; if (cnt.textContent !== txt) { cnt.textContent = txt; cnt.classList.toggle("go", txt === "START"); cnt.classList.remove("hit"); void cnt.offsetWidth; if (txt) cnt.classList.add("hit"); }
    const on = q < .09 ? 0 : q > .5 && q < .635 ? 1 : q > .675 && q < .78 ? 2 : q > .9 ? 3 : -1; stops.forEach((e, i) => e.classList.toggle("on", i === on));
  });
}
