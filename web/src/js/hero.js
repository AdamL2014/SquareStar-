// Úvodní scéna: povrch Marsu, raketa, kopule a všechny postavy z lobby v pózách. Klik na postavu = sekce webu.
import { createView, loop, merge, qAxis } from "./voxel.js";
import { film, shot, clamp, ease } from "./film.js";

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
  let h = noise(x * .16 + 7, z * .16) * 2.2; if (Math.abs(-x * B - 168) < 45 && Math.abs(z * B - 250) < 45) return 2; if (Math.hypot(-x * B + 205, z * B - 250) < 92) return 1; const m = noise(x * .085 + 31, z * .1 + 5); if (m > .5) h += Math.min(1, (m - .5) * 9) * (4 + noise(x * .21 + 3, z * .21) * 7) * Math.min(1, far + side * .8);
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
  // raketa na odpalovací rampě
  L.push({ m: "launchpadx", p: [0, 0, 0] });
  return L.filter((l) => l.m !== "launchpadx");
}
const mulq = (a, b) => [a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0], a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]];

export function startHero(canvas, tip) {
  /* stíny jen na počítači, telefon šetříme */
  const pc = innerWidth > 900 && !matchMedia("(pointer:coarse)").matches, light = pc ? { shadow: { r: 330, c: [0, 40, 90] } } : {};
  let V; try { V = createView(canvas, { ...light, env: { sunDir: [-.72, .46, -.42], sun: [.98, .60, .32], sky: [.60, .48, .62], ground: [.44, .27, .27], rim: [.85, .42, .24], fogC: [.93, .60, .38], fog: [300, 900] }, onReady: () => canvas.classList.add("on") }); } catch (e) { console.warn("3D scéna:", e); }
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
  canvas.addEventListener("click", (e) => { const n = pick(...at(e)); if (n && moved < 8) location.hash = n.href; });
  /* občas spadne meteorit: ohnivá stopa, záblesk za skálou */
  let met = null, next = 9; const meteor = (t) => {
    if (!met && t > next && !film.on) { const x = (Math.random() - .5) * 420, z = 300 + Math.random() * 120; met = { t0: t, a: [x + 190, 420, z], b: [x, 46, z] }; }
    if (!met) return; const k = (t - met.t0) / 1.15, pos = (q) => met.a.map((v, i) => v + (met.b[i] - v) * q);
    if (k < 1) for (let i = 0; i < 9; i++) { const q = k - i * .028; if (q > 0) V.draw(i < 2 ? "b_rock" : i < 5 ? "g_fire" : "g_lamp", pos(q), qAxis(.6, .7, .4, t * 6 + i), (i ? .9 - i * .085 : 1.05)); }
    else { const f = 1 - (k - 1) / .7; V.env.lights = [{ p: [met.b[0], met.b[1] + 30, met.b[2] - 40], r: 260, c: [2.2 * f, 1.1 * f, .4 * f] }]; for (let i = 0; i < 10; i++) { const a = i / 10 * 6.28, d = (1 - f) * 70; V.draw("b_terra", [met.b[0] + Math.cos(a) * d, met.b[1] + Math.sin((1 - f) * 3.14) * 44 * (.6 + i % 3 * .3), met.b[2] + Math.sin(a) * d], qAxis(1, .4, 0, t * 4 + i), .4 * f); } if (f <= 0) { met = null; next = t + 5 + Math.random() * 7; } }
  };
  loop(canvas, V, (t) => {
    const asp = V.size(), wide = Math.min(1, asp / 1.75), maxPan = Math.max(0, (1 - wide) * 112), auto = maxPan && !drag ? Math.sin(t * .13) * .0 : 0; pan = Math.max(-maxPan, Math.min(maxPan, pan)) + auto;
    cam[0] += ((drag ? 0 : mx) * 9 - cam[0]) * .05; cam[1] += (my * 3 - cam[1]) * .05;
    const fov = asp > 1.75 ? .60 * Math.max(.62, 1.75 / asp) : .60 * Math.min(1.2, 1 + (1.75 - asp) * .1), px = -(pan + cam[0]);
    const end = [[px, 60 - cam[1], -270], [-pan, 60 + Math.tan(fov / 2 - .305) * 300, 30], fov], cut = shot(t, end), dive = film.p; let [eye, at, fv] = cut || end;
    if (!cut && dive > 0) { // scroll: kamera projede mezi postavami a zanoří se pod zem
      const k = ease(clamp(dive / .72)), d = ease(clamp((dive - .5) / .5)), m = (u, v, q) => u + (v - u) * q; eye = [m(eye[0], 16, k), m(m(eye[1], 27, k), 5, d), m(-270, -46, k)]; at = [m(at[0], 14, k), m(m(at[1], 25, k), -40, d), m(30, 40, k)]; fv = m(fv, .74, k); }
    if (cut?.[3]) { eye = [eye[0] + Math.sin(t * 71) * cut[3], eye[1] + Math.sin(t * 83) * cut[3], eye[2]]; }
    V.env.lights = []; V.camera(eye, at, fv); V.begin(); V.draw("land");
    V.draw("rocket_big", [168, 80, 250], qAxis(0, 1, 0, .6), 2.9); meteor(t);
    const T = t / 18; for (const n of NP) V.npc(n.id, T + n.ph, [-n.x, n.y, n.z], -n.yaw * 1.4 + (hover === n ? 0 : 0), hover === n ? 1.07 : 1, hover === n ? [1.16, 1.14, 1.1] : null);
    V.draw("b_glass", [-205, 30, 250], qAxis(0, 1, 0, .4), [7, 5, 7]);
    NP.forEach((n, i) => { const p = V.project([-n.x, n.y ? n.y + 2.5 : -3, n.z - 15]); tags[i].style.transform = `translate(${p[0].toFixed(1)}px,${p[1].toFixed(1)}px) translate(-50%,0)`; tags[i].classList.toggle("on", hover === n); }); V.end(); tip.classList.add("on");
  });
}
