// Strojovna úplně dole: opravdové 3D bloky strojů ze survivalu, které „pohánějí“ web. Páka je vypne a zapne.
import { createView, loop, merge, qAxis, qMul, Q0, calm } from "./voxel.js";

const TAU = Math.PI * 2, Z = (a) => qAxis(0, 0, 1, a), Y = (a) => qAxis(0, 1, 0, a), X = (a) => qAxis(1, 0, 0, a);
const PITCH = { l: 28.2, m: 18.8, s: 9.4 }, TEETH = { l: 24, m: 16, s: 8 };
export const power = { on: true, k: calm ? 0 : 1, spin: 0, tps: null, boost: 0 };

// x = na obrazovce doprava (svět má osu opačně, proto -x při kreslení)
const W = (x, y, z) => [-x, y, z];
/** soukolí na zdi: každé další kolo zabírá do předchozího pod úhlem (stupně, 0 = doprava) */
function train(x, y, list) {
  const G = []; let p = null;
  for (const [t, dir, from] of list) {
    const o = from != null ? G[from] : p, a = dir * Math.PI / 180;
    const g = o ? { t, x: o.x + Math.cos(a) * (PITCH[o.t] + PITCH[t]), y: o.y + Math.sin(a) * (PITCH[o.t] + PITCH[t]), from: o, th: a } : { t, x, y };
    G.push(g); p = g;
  }
  return G;
}
const angles = (G, a0) => { for (const g of G) { if (!g.from) { g.a = a0; continue; } const NA = TEETH[g.from.t], NB = TEETH[g.t]; g.a = g.th + Math.PI - Math.PI / NB + (g.th - g.from.a) * NA / NB; } };

function build(H) {
  const L = [], HW = 26;
  for (let x = -HW; x <= HW; x++) {
    for (let z = -4; z <= 3; z++) L.push({ m: z === -4 || z === 1 ? "b_brass" : (x * 3 + z * 5) % 23 === 0 ? "b_grate" : "b_plate", p: W(x * 16, -8, z * 16), f: 17, s: z === -4 || z === 1 ? [1, 1, 1] : 1 });
    for (let y = 0; y < H; y++) { const n = Math.abs(Math.sin(x * 12.9 + y * 78.2) * 43758.5) % 1; L.push({ m: x % 7 === 0 ? "b_iron" : y === 0 || y === 5 ? "b_copper" : (y === 1 || y === 6) ? "b_basalt" : "b_deep", p: W(x * 16, y * 16 + 8, 64 + (x % 7 === 0 ? -4 : 0)), f: x % 7 === 0 ? 13 : 1 }); }
  }
  // trubky podél zdi a sloupy
  for (let x = -24; x <= 24; x++) { L.push({ m: "pipe", p: W(x * 16, 104, 44), q: Z(Math.PI / 2), s: .8 }); if (x % 3 === 0) L.push({ m: "pipe", p: W(x * 16, 118, 48), q: Z(Math.PI / 2), s: [.5, 3, .5] }); }
  for (const x of [150, 236, -300, -90]) for (let y = 0; y < 7; y++) L.push({ m: "pipe", p: W(x, y * 16 + 8, 46), s: .8 });
  return L;
}
export function startMachine(canvas, ui) {
  let V; try { V = createView(canvas, { env: { sunDir: [-.3, .7, -.65], fogC: [.10, .07, .08], fog: [420, 900] }, onReady: () => canvas.classList.add("on") }); } catch (e) { console.warn("Strojovna:", e); }
  if (!V) return;
  const LINE = [["crate", -262], ["belt", -238, 3], ["crusher", -188], ["belt", -168, 4], ["press", -102], ["belt", -82, 4], ["mixer", -16], ["belt", 4, 3], ["assembler", 54]];
  const S = build(9), floor = 0;
  for (const [m, x, n] of LINE) {
    if (m === "belt") { for (let i = 0; i < n; i++) S.push({ m: "conveyor", p: W(x + i * 16 + 2, 8, 0), q: Y(Math.PI / 2) }); continue; }
    if (m === "crate") S.push({ m: "crate", p: W(x, 13, 0), s: 1.5 });
    else if (m === "crusher" || m === "press") S.push({ m: "b_plate", p: W(x, 2, 0), s: [1.7, .25, 1.7] });
    else S.push({ m, p: W(x, 13, 0), s: 1.6 });
  }
  // pravý roh: kotel, motor, baterie, solár
  S.push({ m: "b_plate", p: W(196, 3, 4), s: [6.4, .4, 2.6] }, { m: "boiler", p: W(228, 26, 6), s: 2.5 }, { m: "motor", p: W(166, 22, 6), s: 2 });
  for (const [x, z, y] of [[112, 26, 0], [112, 8, 0], [112, 17, 16]]) S.push({ m: "battery", p: W(x, y + 8, z), q: Y(.0) });
  S.push({ m: "leverb", p: W(92, 5, -38), s: 1.5 }, { m: "b_iron", p: W(92, 1, -38), s: [1.6, .3, 1.4] });
  for (const [m, x, z, q, s] of [["titan_ingot", 74, -34, .5, .8], ["hammer", 128, -40, 1.1, .9], ["wrench", 140, -34, 2, .8], ["wheel", -44, -46, .35, 1.1], ["wheel", -62, -40, 1.2, 1.1], ["rocket_engine", -300, 12, .4, 1.5], ["uran_cell", 28, -42, .2, .9], ["crate", -330, -20, .3, 1.3]]) S.push({ m, p: W(x, m === "wrench" || m === "hammer" ? 2 : 8 * s, z), q: m === "wrench" || m === "hammer" ? qMul(Y(q), X(Math.PI / 2)) : Y(q), s });
  // věšáky ložisek
  const G = train(186, 104, [["l", 0], ["m", 205], ["l", 160], ["m", 200], ["s", 150], ["m", 185], ["l", 170], ["m", 160], ["s", 210], ["l", 165], ["m", 15, 0], ["l", 20], ["s", -40]]);
  for (const g of G) S.push({ m: "shaft", p: W(g.x, g.y, 46), s: [1, 1, 1.5] }, { m: "shaftb", p: W(g.x, g.y, 54), s: 1.4 });
  V.add("room", merge(S));
  const lamps = [[-210, 122, -14], [-60, 122, -14], [92, 122, -14]], parts = [], items = []; let clock = 0, puff = 0, press = 0, spawn = 0;
  const END = 54, START = -262, STG = [[-262, "titan_raw", .8], [-188, "titan_dust", .8], [-102, "titan_plate", .85], [-16, "titan_ingot", .8]];
  const part = (m, p, v, life, s, tint, grav = 0) => { if (parts.length < 90) parts.push({ m, p, v, life, max: life, s, tint, grav }); };
  for (let i = 0; i < 6; i++) items.push(START + 20 + i * 52);
  let view = [0, 0];
  canvas.addEventListener("pointermove", (e) => { const r = canvas.getBoundingClientRect(); view = [(e.clientX - r.left) / r.width * 2 - 1, (e.clientY - r.top) / r.height * 2 - 1]; const p = V.project(W(92, 18, -38)), x = e.clientX - r.left, y = e.clientY - r.top; canvas.style.cursor = Math.hypot(p[0] - x, p[1] - y) < 46 ? "pointer" : ""; });
  canvas.addEventListener("click", (e) => { const r = canvas.getBoundingClientRect(), p = V.project(W(92, 18, -38)); if (Math.hypot(p[0] - e.clientX + r.left, p[1] - e.clientY + r.top) < 56) ui.toggle(); });
  let cx = 0, lev = 1;
  loop(canvas, V, (t, dt) => {
    const k = power.k, asp = V.size(), E = V.env; clock += dt * k; lev += ((power.on ? 1 : 0) - lev) * Math.min(1, dt * 9);
    const fl = .88 + .12 * Math.sin(t * 13) * Math.sin(t * 7.3), em = 1 - k;
    E.glow = .25 + .75 * k; E.sun = [.30 * k + .05, .27 * k + .05, .26 * k + .08]; E.sky = [.26 * k + .13, .24 * k + .12, .27 * k + .17]; E.ground = [.20 * k + .08, .14 * k + .07, .13 * k + .1];
    E.lights = [...lamps.map(([x, y, z]) => ({ p: W(x, y - 14, z), r: 190, c: [1.25 * k, .86 * k, .5 * k] })), { p: W(228, 20, -26), r: 130, c: [2.1 * fl * k, .95 * fl * k, .3 * fl * k] }, { p: W(92, 60, -60), r: 240, c: [em * (.7 + .5 * Math.sin(t * 4)), .08 * em, .06 * em] }];
    const narrow = Math.max(0, Math.min(1, (2.35 - asp) / 1.6)); cx += (view[0] * 10 - cx) * .05;
    const tx = 52 + narrow * 78, dist = 330 - narrow * 40; V.camera(W(tx + cx, 92, -dist), W(tx, 58, 20), 2 * Math.atan(Math.max(.225, (narrow > .9 ? .225 : .225 + narrow * .02)))); V.begin(); V.draw("room");
    // soukolí
    angles(G, power.spin * .5); for (const g of G) { V.draw("gear_" + g.t, W(g.x, g.y, 38 + (g.t === "s" ? -.6 : 0)), Z(-g.a - Math.PI / 2 + Math.PI / 2), 1); }
    V.draw("shaft", W(166, 40, 30), qMul(Z(-power.spin * .5), Q0), [.8, .8, 1.6]);
    // drtič se třese, lis buší
    const j = k * .35; V.draw("crusher", W(-188 + Math.sin(clock * 47) * j, 17.5 + Math.sin(clock * 61) * j, 0), Q0, 1.7);
    press = (clock * .9) % 1; const dn = press < .55 ? 0 : press < .64 ? (press - .55) / .09 : 1 - (press - .64) / .36; V.draw("press", W(-102, 17.5, 0), Q0, 1.7); V.draw("b_iron", W(-102, 26 - dn * 9, 0), Q0, [1.25, .38, 1.25]); V.draw("b_iron", W(-102, 40 - dn * 9, 0), Q0, [.42, 1.6, .42]);
    if (press >= .64 && press < .64 + dt * k * .9 + .001 && k > .3) for (let i = 0; i < 7; i++) part("g_fire", W(-102, 14, -14), [(Math.random() - .5) * 60, 20 + Math.random() * 40, -Math.random() * 40], .5, .06, null, 160);
    // výrobky na pásu
    for (let i = 0; i < items.length; i++) { items[i] += dt * k * 15; if (items[i] > END) items[i] = START + (items[i] - END); const x = items[i]; let q = STG[0]; for (const s of STG) if (x >= s[0]) q = s; const hid = STG.some((s) => Math.abs(x - s[0]) < 15) || x > END - 14; if (!hid) V.draw(q[1], W(x, 14 + 8 * q[2], 0), Y(x * .01 + i), q[2]); }
    // kotel, budík, páka, lampy
    V.draw("gauge", W(228, 112 - 74, -18), Q0, 1.0); const tps = power.tps == null ? 0 : Math.min(20, power.tps) / 20; V.draw("needle", W(228, 38, -21), Z(-2.1 + tps * k * 3.4 + Math.sin(t * 21) * .02 * k), 1.0);
    V.draw("lever", W(92, 9, -38), Z((lev - .5) * 1.5), 1.5);
    for (const [x, y, z] of lamps) V.draw("lamp", W(x, y - 6, z), Z(Math.sin(t * .9 + x) * .03), 1.25);
    V.draw(power.on ? "g_green" : "g_red", W(112, 34, -5), Q0, .16);
    // pára a kouř
    puff += dt * k; if (puff > .11) { puff = 0; part("b_white", W(209 + Math.random() * 4, 58, 8), [(Math.random() - .5) * 8 + 6, 26 + Math.random() * 14, 0], 1.9, .13 + Math.random() * .14, [1.15, 1.12, 1.12]); if (Math.random() < .5) part("g_fire", W(222 + Math.random() * 12, 14, -16), [(Math.random() - .5) * 16, 18 + Math.random() * 14, -10], .7, .05); if (Math.random() < .5) part("b_sand", W(-188 + (Math.random() - .5) * 18, 32, -4), [(Math.random() - .5) * 24, 26 + Math.random() * 18, -8], .7, .07, null, 110); }
    for (let i = parts.length - 1; i >= 0; i--) { const p = parts[i]; p.life -= dt; if (p.life <= 0) { parts.splice(i, 1); continue; } p.v[1] -= p.grav * dt; p.p = [p.p[0] + p.v[0] * dt, p.p[1] + p.v[1] * dt, p.p[2] + p.v[2] * dt]; V.draw(p.m, p.p, qMul(Y(p.life * 2), X(p.life)), p.s * Math.min(1, p.life / p.max * 1.6) * (p.grav ? 1 : 1.6 - p.life / p.max * .6), p.tint); }
  });
}
