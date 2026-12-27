// Hráč se svým skinem ve WebGL scéně (stupně vítězů, okno hráče). Kostra a emoty jsou stejné jako v šatníku.
import { boneMats, BONES, SKINMAP, EMOTE_LEN, makeSkin } from "./render3d.js";
import { SKIN } from "./skin.js";
import { qAxis, qMul, qRot, createView, loop } from "./voxel.js";

/* druhá vrstva skinu (klobouk, bunda…): o kolik se posune u/v v textuře */
const OUTER = { h_ph_head: [32, 0], pc_chest: [0, 16], pw_waist: [0, 16], phip_hip: [0, 16], pra_right_arm: [0, 16], prfa_right_forearm: [0, 16], pla_left_arm: [16, 0], plfa_left_forearm: [16, 0], prl_right_leg: [0, 16], prfl_right_foreleg: [0, 16], pll_left_leg: [-16, 0], plfl_left_foreleg: [-16, 0] };
let MESH = null;
function meshes() {
  if (MESH) return MESH; MESH = {};
  for (const [n, b] of Object.entries(BONES)) {
    const M = SKINMAP[n]; if (!M) continue; const out = [], [f, t] = b.b[0], [u0, v0, w, h, d, r0, r1] = M;
    for (const [ou, ov, g] of [[0, 0, 0], [...OUTER[n], .42]]) { const e = g ? .1 : .02;
      const u = u0 + ou, v = v0 + ov, [x0, y0, z0] = f.map((q) => q - g), [x1, y1, z1] = t.map((q) => q + g), lo = r0 === 0 ? 0 : g, yT = y1 - (r0 === 0 ? 0 : g), yB = y0 + (r1 === h ? 0 : g); void lo;
      const F = [[[x1, yT, z0], [x0 - x1, 0, 0], [0, yB - yT, 0], [0, 0, -1], u + d, v + d + r0, w, r1 - r0], [[x0, yT, z1], [x1 - x0, 0, 0], [0, yB - yT, 0], [0, 0, 1], u + d + w + d, v + d + r0, w, r1 - r0],
        [[x1, yT, z1], [0, 0, z0 - z1], [0, yB - yT, 0], [1, 0, 0], u, v + d + r0, d, r1 - r0], [[x0, yT, z0], [0, 0, z1 - z0], [0, yB - yT, 0], [-1, 0, 0], u + d + w, v + d + r0, d, r1 - r0]];
      if (r0 === 0) F.push([[x1, y1, z1], [x0 - x1, 0, 0], [0, 0, z0 - z1], [0, 1, 0], u + d, v, w, d]);
      if (r1 === h) F.push([[x1, y0, z0], [x0 - x1, 0, 0], [0, 0, z1 - z0], [0, -1, 0], u + d + w, v, w, d]);
      for (const [p, U, V, N, tu, tv, tw, th] of F) for (const [a, c] of [[0, 0], [1, 0], [1, 1], [0, 1]]) out.push(p[0] + U[0] * a + V[0] * c, p[1] + U[1] * a + V[1] * c, p[2] + U[2] * a + V[2] * c, (tu + e + (tw - 2 * e) * a) / 64, (tv + e + (th - 2 * e) * c) / 64, ...N, 0);
    }
    MESH[n] = new Float32Array(out);
  }
  return MESH;
}
/** kresba skinu z pole barev (vymyšlený skin podle jména, než dorazí skutečný) */
function drawn(name) { const px = name ? makeSkin(name) : SKIN, c = document.createElement("canvas"); c.width = c.height = 64; const x = c.getContext("2d"), im = x.createImageData(64, 64); for (let i = 0; i < 4096; i++) if (px[i] != null) { im.data[i * 4] = px[i] >> 16; im.data[i * 4 + 1] = px[i] >> 8 & 255; im.data[i * 4 + 2] = px[i] & 255; im.data[i * 4 + 3] = 255; } x.putImageData(im, 0, 0); return c; }
/** Steve: stojí na stupních vítězů, dokud web nemá výsledky */
export const steve = () => drawn(null);
/** starý skin 64×32 -> 64×64 (levá ruka a noha = zrcadlo pravé) */
function modern(im) {
  const c = document.createElement("canvas"); c.width = c.height = 64; const x = c.getContext("2d", { willReadFrequently: true }); x.drawImage(im, 0, 0);
  if (im.height < 64) for (const [sx, sy, dx, dy] of [[0, 16, 16, 48], [40, 16, 32, 48]]) x.drawImage(im, sx, sy, 16, 16, dx, dy, 16, 16);
  x.getImageData(0, 0, 1, 1); return c;                          // když by prohlížeč obrázek z cizí adresy nepovolil, vyhodí chybu tady
}
let CFG = {};
export const setSkinSource = (cfg) => { CFG = cfg; };
const SK = new Map();
export function skinOf(name, cb) {
  let s = SK.get(name); if (!s) { s = { c: drawn(name), w: [], done: false }; SK.set(name, s);
    const src = CFG.demo || !/^[A-Za-z0-9_]{3,16}$/.test(name) ? [] : [CFG.linked ? `${CFG.apiBase || ""}/api/skin?name=${encodeURIComponent(name)}` : null, `https://mc-heads.net/skin/${encodeURIComponent(name)}`].filter(Boolean);
    const next = () => { const u = src.shift(); if (!u) { s.done = true; return; } const i = new Image(); i.crossOrigin = "anonymous"; i.onload = () => { try { s.c = modern(i); s.done = true; s.w.forEach((f) => f(s.c)); } catch { next(); } }; i.onerror = next; i.src = u; }; next(); }
  if (!s.done) s.w.push(cb); cb(s.c);
}
/** skin jako pole barev pro plátno v šatníku */
export function skinPixels(c) { const d = c.getContext("2d").getImageData(0, 0, 64, 64).data, o = new Array(4096); for (let i = 0; i < 4096; i++) o[i] = d[i * 4 + 3] > 127 ? d[i * 4] << 16 | d[i * 4 + 1] << 8 | d[i * 4 + 2] : null; return o; }

const m2q = (m) => { const t = m[0] + m[5] + m[10]; let s; if (t > 0) { s = Math.sqrt(t + 1) * 2; return [(m[6] - m[9]) / s, (m[8] - m[2]) / s, (m[1] - m[4]) / s, s / 4]; }
  if (m[0] > m[5] && m[0] > m[10]) { s = Math.sqrt(1 + m[0] - m[5] - m[10]) * 2; return [s / 4, (m[1] + m[4]) / s, (m[8] + m[2]) / s, (m[6] - m[9]) / s]; }
  if (m[5] > m[10]) { s = Math.sqrt(1 + m[5] - m[0] - m[10]) * 2; return [(m[1] + m[4]) / s, s / 4, (m[6] + m[9]) / s, (m[8] - m[2]) / s]; }
  s = Math.sqrt(1 + m[10] - m[0] - m[5]) * 2; return [(m[8] + m[2]) / s, (m[6] + m[9]) / s, s / 4, (m[1] - m[4]) / s]; };
/** postava: tex = jméno textury ve V, emote + čas v sekundách, vrací místo a natočení hlavy (kvůli čepici) */
export function drawPlayer(V, tex, pos, yaw, emote, t, tint = null, opt = null) {
  const M = meshes(), br = Math.sin(t * 2.2), len = EMOTE_LEN[emote] || 1, tt = emote ? opt?.at ?? t % (len + 1.1) : 0, w = emote ? Math.max(0, Math.min(1, tt / .22, (len - tt) / .22)) : 0;
  const idle = { pra_right_arm: [0, 0, 3 + br * 2], pla_left_arm: [0, 0, -3 - br * 2], h_ph_head: [br * 2, Math.sin(t * .7) * 7, 0], pc_chest: [br * 1.2, 0, 0], ...opt?.pose }, ex = {}; for (const k in idle) ex[k] = idle[k].map((v) => v * (1 - w));
  const mats = boneMats(emote || null, Math.min(tt, len), ex, emote ? w : 1), R = qAxis(0, 1, 0, yaw); let head = null;
  for (const n in M) { if (!V.has("pl." + n)) V.add("pl." + n, M[n]); const m = mats[n], q = qMul(R, m2q(m)), o = qRot(R, [m[12], m[13], m[14]]), p = [pos[0] + o[0], pos[1] + o[1], pos[2] + o[2]]; V.draw("pl." + n, p, q, 1, tint, tex); if (n === "h_ph_head") head = { p, q }; opt?.on?.(n, p, q); }
  if (opt?.gear) for (const [bone, model, at, tilt, s] of opt.gear) {   // výstroj přidělaná ke kostem; tilt = vlastní natočení vůči postavě (zbraň v ruce)
    const m = mats[bone], q0 = qMul(R, m2q(m)), a = at || [0, 0, 0], l = [m[0] * a[0] + m[4] * a[1] + m[8] * a[2] + m[12], m[1] * a[0] + m[5] * a[1] + m[9] * a[2] + m[13], m[2] * a[0] + m[6] * a[1] + m[10] * a[2] + m[14]], o = qRot(R, l);
    V.draw(model, [pos[0] + o[0], pos[1] + o[1], pos[2] + o[2]], tilt ? qMul(R, tilt) : q0, s || 1, tint);
  }
  return head;
}
/** jedna otáčecí postava v okně hráče; plátno je jedno pro celý web */
let one = null;
export function playerView(name) {
  if (!one) { const cv = document.createElement("canvas"); cv.className = "pl3d"; const V = createView(cv, { env: { sunDir: [-.45, .6, -.65], sun: [.6, .55, .5], sky: [.62, .6, .62], ground: [.42, .36, .34] } }); if (!V) return null;
    one = { cv, V, yaw: .45, drag: null }; cv.addEventListener("pointerdown", (e) => { one.drag = [e.clientX, one.yaw]; cv.setPointerCapture(e.pointerId); }); cv.addEventListener("pointermove", (e) => { if (one.drag) one.yaw = one.drag[1] - (e.clientX - one.drag[0]) * .012; }); cv.addEventListener("pointerup", () => { one.drag = null; });
    loop(cv, V, (t) => { V.size(); V.camera([0, 24, -92], [0, 15.5, 0], .43); V.begin(); V.draw("b_brass", [0, -4, 0], qAxis(0, 1, 0, one.yaw), [1.5, .5, 1.5]); drawPlayer(V, "one", [0, 0, 0], one.yaw, "hi", t - one.t0); }); }
  one.t0 = performance.now() / 1000 - .2; one.yaw = .45; one.name = name; const put = (c) => { if (one.name !== name) return; const go = () => one.V.ready ? one.V.texture("one", c) : setTimeout(go, 60); go(); }; skinOf(name, put); return one.cv;
}
