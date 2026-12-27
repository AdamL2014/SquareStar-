// Úvodní scéna: povrch Marsu, raketa, kopule a všechny postavy z lobby v pózách. Klik na postavu = sekce webu.
import { createView, loop, merge, qAxis } from "./voxel.js";
import { film, shot, flyTo, clamp, ease } from "./film.js";

const B = 16;
// přední řada a zadní řada na skalním stupni; x roste na obrazovce doprava
const FRONT = [["survival", "#survival", "Survival"], ["race", "#minihry", "Závodní minihry"], ["pvp", "#minihry", "PvP"], ["battle", "#minihry", "Bojové minihry"], ["fun", "#minihry", "Zábavné minihry"], ["hide", "#minihry", "Schovávací minihry"], ["beggar", "#obchod", "Obchod"]];
const BACK = [["redstone", "#strojovna", "Strojovna"], ["rocket", "#pripojit", "Jak hrát"], ["knight", "#adrian", "Sir Adrian"], ["ai", "#funkce", "Funkce"], ["arcade", "#online", "Kdo právě hraje"], ["vidrift", "#kino", "Kino"]];

const hash = (x, z) => { const s = Math.sin(x * 127.1 + z * 311.7) * 43758.5453; return s - Math.floor(s); };
const noise = (x, z) => { const i = Math.floor(x), j = Math.floor(z), f = x - i, g = z - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g); return (hash(i, j) * (1 - u) + hash(i + 1, j) * u) * (1 - v) + (hash(i, j + 1) * (1 - u) + hash(i + 1, j + 1) * u) * v; };
/** výška terénu v blocích (0 = přední plošina) */
function height(x, z) {
  if (z < 2) return 0; if (z < 5) return Math.abs(x) < 9 ? 2 : Math.abs(x) < 12 ? 1 : 0;
  const far = Math.max(0, (z - 9) / 16), side = Math.max(0, (Math.abs(x) - 9) / 12);
  let h = noise(x * .16 + 7, z * .16) * 2.2; if (Math.abs(-x * B - 168) < 45 && Math.abs(z * B - 250) < 45) return 2; if (Math.hypot(-x * B + 205, z * B - 250) < 92) return 1; const m = noise(x * .085 + 31, z * .1 + 5); if (m > .5) h += Math.min(1, (m - .5) * 9) * (3 + noise(x * .21 + 3, z * .21) * 6) * (Math.abs(x) < 13 ? .55 : 1) * Math.min(1, far + side * .8);
  return Math.max(0, Math.round(h));
}
const LAYERS = ["b_terra", "b_rock", "b_terra", "b_sand", "b_rock", "b_rock", "b_terra", "b_sand", "b_rock"];
function terrain() {
  const L = [], X = 46, Z0 = -5, Z1 = 32;
  for (let z = Z0; z <= Z1; z++) for (let x = -X; x <= X; x++) {
    const h = height(x, z), hn = z === Z0 ? -4 : height(x, z - 1), hw = height(x - 1, z), he = height(x + 1, z);
    const top = h >= 5 ? "b_sand" : hash(x, z) > .86 ? "b_terra" : "b_sand"; L.push({ m: top, p: [-x * B, h * B - 8, z * B], f: 16 });
    for (let y = h; y > Math.min(hn, hw, he); y--) { const f = (y > hn ? 1 : 0) | (y > he ? 4 : 0) | (y > hw ? 8 : 0); if (f) L.push({ m: y === h ? "b_sand" : LAYERS[(h - y + (h > 3 ? 1 : 0)) % LAYERS.length], p: [-x * B, y * B - 8, z * B], f }); }
  }
  // kopule lobby v dálce
  const cx = -205, cz = 250, cy = B, R = 74;
  for (let i = 0; i < 12; i++) for (let k = 0; k < 6; k++) {
    const a = i / 12 * Math.PI * 2, e = (k + .5) / 6 * Math.PI / 2, q = [Math.cos(a) * Math.cos(e), Math.sin(e), Math.sin(a) * Math.cos(e)], rot = mulq(qAxis(0, 1, 0, -a), qAxis(0, 0, 1, e)), len = R * Math.PI / 2 / 6 / 16;
    L.push({ m: "b_white", p: [cx + q[0] * R, cy + q[1] * R, cz + q[2] * R], q: rot, s: [.16, len * 1.05, .16] });
  }
  for (const e of [0, .5, 1]) { const n = 24, r = R * Math.cos(e), y = R * Math.sin(e); for (let i = 0; i < n; i++) { const a = (i + .5) / n * Math.PI * 2; L.push({ m: e ? "b_white" : "b_plate", p: [cx + Math.cos(a) * r, cy + y, cz + Math.sin(a) * r], q: qAxis(0, 1, 0, -a), s: [e ? .14 : .5, e ? .14 : .7, r * Math.PI * 2 / n / 16 * 1.04] }); } }
  L.push({ m: "g_cyan", p: [cx, cy + 6, cz], s: [3.2, .6, 3.2] }, { m: "g_lamp", p: [cx, cy + 16, cz], s: [.8, 1.6, .8] });
  const add = (m, x, y, z, sx = 1, sy = sx, sz = sx, q = null) => L.push({ m, p: [-x, y, z], s: [sx, sy, sz], q });
  // jeviště pro postavy: ocelová hrana se světly, dole dlažba
  for (let x = -8; x <= 8; x++) { add("b_plate", x * B, 1.5 * B - .4, 2 * B - 8.6, 1, 1, .12); add(x % 4 === 0 ? "g_lamp" : "b_brass", x * B, 2 * B - 1, 2 * B - 9, x % 4 === 0 ? .6 : 1, .2, .2); add("b_deep", x * B, .5 * B - .4, 2 * B - 8.5, 1, 1, .1); for (let z = 2; z < 5; z++) add((x + z) % 2 ? "b_plate" : "b_iron", x * B, B + 8.3, z * B, 1, .06, 1); }
  for (let x = -9; x <= 9; x++) for (let z = -2; z <= 1; z++) if (hash(x + 40, z) > .12) add(hash(x, z + 9) > .7 ? "b_basalt" : "b_plate", x * B, .3, z * B, .97, .05, .97);
  // stožáry s lampami, krystaly, solární pole, obytné moduly, anténa a rover
  for (const x of [-150, 150]) { for (let y = 0; y < 5; y++) add("b_iron", x, 8 + y * 14, 26, .22, .9, .22); add("b_iron", x * .93, 74, 26, 1.4, .18, .18); add("g_lamp", x * .87, 70, 26, .7, .3, .5); }
  for (const [x, z, k, c] of [[-222, 40, 1.4, "g_cyan"], [-238, 56, 1, "g_cyan"], [206, 36, 1.2, "g_red"], [224, 52, 1.7, "g_red"], [-128, 118, 1, "g_cyan"], [60, 150, 1.3, "g_red"]]) for (let i = 0; i < 4; i++) add(c, x + (hash(x, i) - .5) * 16 * k, height(x / B, z / B) * B + 10 * k - 4, z + (hash(z, i) - .5) * 14 * k, .28 * k, (1 + hash(i, x) * .9) * k, .28 * k, mulq(qAxis(0, 0, 1, (hash(x + i, z) - .5) * 1.1), qAxis(1, 0, 0, (hash(i, z) - .5) * .9)));
  for (let i = 0; i < 4; i++) { const x = -330 + i * 30, z = 170 - i * 6, g = height(x / B, z / B) * B; add("b_iron", x, g + 4, z, .2, 1.4, .2); add("b_blue", x, g + 18, z, 1.6, .12, 1.3, qAxis(1, 0, 0, -.6)); add("b_white", x, g + 17.3, z, 1.7, .06, 1.4, qAxis(1, 0, 0, -.6)); }
  for (const [x, z, r] of [[78, 236, 0], [112, 262, 1]]) { const g = height(x / B, z / B) * B - 8; add("b_white", x, g + 16, z, 2.6, 2, 2); add("b_red", x, g + 27, z, 2.7, .3, 2.1); add("b_iron", x, g + 2, z, 2.8, .4, 2.2); for (const k of [-1, 0, 1]) add("g_lamp", x + k * 11, g + 17, z - 16.4, .36, .5, .1); add("b_plate", x + (r ? -26 : 26), g + 10, z + 4, 1.2, 1, 1); }
  { const x = 150, z = 262, g = height(x / B, z / B) * B; for (let y = 0; y < 5; y++) add("b_iron", x, g + y * 14, z, .3, .9, .3); for (const y of [30, 46, 60]) add("b_white", x, g + y, z, 1.3 - y * .012, .16, .16); add("g_red", x, g + 76, z, .34); }
  { const x = -236, z = 92, g = height(x / B, z / B) * B - 8; add("b_white", x, g + 15, z, 2.6, .7, 1.5); add("b_copper", x - 6, g + 23, z, 1.1, .6, 1.2); add("g_cyan", x + 8, g + 23, z - 5, .7, .5, .2); add("g_lamp", x + 20, g + 15, z - 9, .15, .3, .3); for (const a of [-15, 0, 15]) for (const c of [-13, 13]) L.push({ m: "wheel", p: [-(x + a), g + 6, z + c], s: .8 }); }
  // vzdálené stolové hory ve třech vrstvách mizí v prachu
  for (let k = 0; k < 3; k++) for (let i = -11; i <= 11; i++) { const h = 24 + hash(i, k + 3) * 74 + k * 30, w = 3 + hash(k, i) * 4, x = i * 74 + hash(i, k) * 40, z = 560 + k * 150; add("b_rock", x, h / 2 - 20, z, w * 1.5, h / 16, 3); if (hash(i, k + 8) > .4) add("b_terra", x + 18, h * .42, z - 20, w, h / 20, 2); }
  return L;
}
const mulq = (a, b) => [a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0], a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]];

export function startHero(canvas, tip) {
  /* stíny jen na počítači, telefon šetříme */
  const pc = innerWidth > 900 && !matchMedia("(pointer:coarse)").matches, light = pc ? { shadow: { r: 330, c: [0, 40, 90] } } : {};
  let V; try { V = createView(canvas, { ...light, env: { sunDir: [-.72, .46, -.42], sun: [.98, .58, .34], sky: [.54, .45, .66], ground: [.42, .26, .30], rim: [.95, .46, .28], fogC: [.93, .52, .33], fog: [280, 1150] }, onReady: () => canvas.classList.add("on") }); } catch (e) { console.warn("3D scéna:", e); }
  if (!V) return;
  V.add("land", merge(terrain()));
  const S = 33, S2 = 34, NP = [];
  FRONT.forEach(([id, href, name], i) => { const x = (i - (FRONT.length - 1) / 2) * S; NP.push({ id, href, name, x, y: 0, z: 2 + Math.abs(i - 3) * -2.2, yaw: x * .0016, ph: i * .37 }); });
  BACK.forEach(([id, href, name], i) => { const x = (i - (BACK.length - 1) / 2) * S2; NP.push({ id, href, name, x, y: B * 2, z: 46, yaw: x * .0012, ph: i * .23 + .5 }); });
  /* jmenovky jsou vidět pořád (na mobilu se nedá najet myší), pod nohama, ať je nic nezakryje */
  const tags = NP.map((n) => { const e = document.createElement("span"); e.className = "htag" + (n.y ? " back" : ""); e.textContent = n.name; tip.append(e); return e; });
  let hover = null, pan = 0, drag = null, moved = 0, mx = 0, my = 0, cam = [0, 0];
  const pick = (px, py) => { if (!V.vp) return null; let best = null, bd = 1e9; for (const n of NP) { const a = V.project([-n.x, n.y + 2, n.z]), b = V.project([-n.x, n.y + 38, n.z]), h = a[1] - b[1]; if (py < b[1] - 4 || py > a[1] + 6 || Math.abs(px - (a[0] + b[0]) / 2) > h * .42) continue; const d = Math.abs(px - a[0]) + (n.y ? 12 : 0); if (d < bd) { bd = d; best = n; } } return best; };
  const at = (e) => { const r = canvas.getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
  canvas.addEventListener("pointermove", (e) => { const [x, y] = at(e); if (drag) { const d = x - drag[0]; moved = Math.max(moved, Math.abs(d)); pan = drag[1] - d * drag[2]; } else if (e.pointerType === "mouse") { mx = x / canvas.clientWidth * 2 - 1; my = y / canvas.clientHeight * 2 - 1; hover = pick(x, y); canvas.style.cursor = hover ? "pointer" : ""; } });
  canvas.addEventListener("pointerdown", (e) => { const [x, y] = at(e); moved = 0; const a = V.project([0, 0, 0]), b = V.project([-100, 0, 0]); drag = [x, pan, 100 / Math.max(1, Math.abs(b[0] - a[0]))]; if (e.pointerType !== "mouse") hover = pick(x, y); });
  addEventListener("pointerup", () => { drag = null; }); canvas.addEventListener("pointercancel", () => { drag = null; }); canvas.addEventListener("pointerleave", () => { hover = null; });
  canvas.addEventListener("click", (e) => { const n = pick(...at(e)); if (n && moved < 8) flyTo([-n.x, n.y, n.z], n.href); });
  /* občas spadne meteorit: ohnivá stopa, záblesk za skálou */
  const LAMPS = [{ p: [130, 66, 16], r: 150, c: [1.1, .72, .36] }, { p: [-130, 66, 16], r: 150, c: [1.1, .72, .36] }, { p: [-205, 30, 230], r: 130, c: [.2, .9, 1.1] }, { p: [0, 30, 20], r: 130, c: [.34, .22, .12] }];
  const MOTES = Array.from({ length: 34 }, (_, i) => ({ x: hash(i, 1) * 620, y: 6 + hash(i, 2) * 120, z: -60 + hash(i, 3) * 190, v: 6 + hash(i, 4) * 16, s: .03 + hash(i, 5) * .06, k: i % 5 ? "b_sand" : "g_lamp" }));
  let met = null, next = 9; const meteor = (t) => {
    if (!met && t > next && !film.on) { const x = (Math.random() - .5) * 420, z = 300 + Math.random() * 120; met = { t0: t, a: [x + 190, 420, z], b: [x, 46, z] }; }
    if (!met) return; const k = (t - met.t0) / 1.15, pos = (q) => met.a.map((v, i) => v + (met.b[i] - v) * q);
    if (k < 1) for (let i = 0; i < 9; i++) { const q = k - i * .028; if (q > 0) V.draw(i < 2 ? "b_rock" : i < 5 ? "g_fire" : "g_lamp", pos(q), qAxis(.6, .7, .4, t * 6 + i), (i ? .9 - i * .085 : 1.05)); }
    else { const f = 1 - (k - 1) / .7; V.env.lights = [...LAMPS, { p: [met.b[0], met.b[1] + 30, met.b[2] - 40], r: 260, c: [2.2 * f, 1.1 * f, .4 * f] }]; for (let i = 0; i < 10; i++) { const a = i / 10 * 6.28, d = (1 - f) * 70; V.draw("b_terra", [met.b[0] + Math.cos(a) * d, met.b[1] + Math.sin((1 - f) * 3.14) * 44 * (.6 + i % 3 * .3), met.b[2] + Math.sin(a) * d], qAxis(1, .4, 0, t * 4 + i), .4 * f); } if (f <= 0) { met = null; next = t + 5 + Math.random() * 7; } }
  };
  loop(canvas, V, (t) => {
    const asp = V.size(), wide = Math.min(1, asp / 1.75), maxPan = Math.max(0, (1 - wide) * 112), auto = maxPan && !drag ? Math.sin(t * .13) * .0 : 0; pan = Math.max(-maxPan, Math.min(maxPan, pan)) + auto;
    cam[0] += ((drag ? 0 : mx) * 9 - cam[0]) * .05; cam[1] += (my * 3 - cam[1]) * .05;
    const fov = asp > 1.75 ? .60 * Math.max(.62, 1.75 / asp) : .60 * Math.min(1.2, 1 + (1.75 - asp) * .1), px = -(pan + cam[0]);
    const end = [[px, 60 - cam[1], -270], [-pan, 60 + Math.tan(fov / 2 - .305) * 300, 30], fov], cut = shot(t, end); let [eye, at, fv] = cut || end;
    if (!cut && film.zoom) { const k = ease(clamp((performance.now() / 1000 - film.zoom.t0) / .78)), q = film.zoom.pos, m = (u, v) => u.map((c, i) => c + (v[i] - c) * k); eye = m(eye, [q[0] + 5, q[1] + 27, q[2] - 46]); at = m(at, [q[0], q[1] + 25, q[2]]); fv += (.66 - fv) * k; }
    if (cut?.[3]) { eye = [eye[0] + Math.sin(t * 71) * cut[3], eye[1] + Math.sin(t * 83) * cut[3], eye[2]]; }
    V.env.lights = LAMPS; V.camera(eye, at, fv); V.begin(); V.draw("land");
    V.draw("rocket_big", [168, 80, 250], qAxis(0, 1, 0, .6), 2.9); meteor(t);
    const T = t / 18; for (const n of NP) V.npc(n.id, T + n.ph, [-n.x, n.y, n.z], -n.yaw * 1.4 + (hover === n ? 0 : 0), hover === n ? 1.07 : 1, hover === n ? [1.16, 1.14, 1.1] : null);
    V.draw("b_glass", [-205, 30, 250], qAxis(0, 1, 0, .4), [7, 5, 7]);
    NP.forEach((n, i) => { const p = V.project([-n.x, n.y ? n.y + 2.5 : -3, n.z - 15]); tags[i].style.transform = `translate(${p[0].toFixed(1)}px,${p[1].toFixed(1)}px) translate(-50%,0)`; tags[i].classList.toggle("on", hover === n); }); V.end(); tip.classList.add("on");
  });
}
