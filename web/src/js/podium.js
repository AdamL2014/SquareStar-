// Stupně vítězů: tři nejlepší hráči se svými skiny stojí v jeskyni na zlatě, železe a mědi.
import { $, esc } from "./util.js";
import { createView, loop, merge, qAxis, qMul, calm } from "./voxel.js";
import { drawPlayer, skinOf } from "./player3d.js";

const SPOT = [{ x: 0, h: 38, m: "b_brass", emo: "cheer", c: [1.9, 1.35, .55] }, { x: -52, h: 25, m: "b_white", emo: "clap", c: [1.1, 1.2, 1.45] }, { x: 52, h: 15, m: "b_copper", emo: "hi", c: [1.6, .8, .45] }];
const W = (x, y, z) => [-x, y, z];
function room() {
  const L = [], n = (x, y) => Math.abs(Math.sin(x * 12.9 + y * 78.2) * 43758.5) % 1;
  for (let x = -16; x <= 16; x++) {
    for (let z = -11; z <= 4; z++) L.push({ m: Math.abs(x) <= 6 && z <= 2 ? (Math.abs(x) === 6 || z === 2 ? "b_brass" : "b_red") : n(x, z) > .6 ? "b_basalt" : "b_deep", p: W(x * 16, -8, z * 16), f: 17 });
    for (let y = 0; y < 15; y++) { const d = Math.abs(x) > 9 ? -Math.round((Math.abs(x) - 9) * .7 + n(x, y) * 1.2) : -Math.round(n(x, y + 3) * .8); L.push({ m: n(x, y) > .7 ? "b_basalt" : n(y, x) > .82 ? "b_rock" : "b_deep", p: W(x * 16, y * 16 + 8, 80 + d * 16), f: 13 }); }
  }
  for (const x of [-7, 7]) { for (let y = 0; y < 8; y++) L.push({ m: "b_iron", p: W(x * 16, y * 16 + 8, 44) }); L.push({ m: "b_brass", p: W(x * 16, 3, 44), s: [1.3, .4, 1.3] }); }
  for (let x = -7; x <= 7; x++) L.push({ m: "b_wood", p: W(x * 16, 136, 44) });
  for (const s of [-1, 1]) for (let i = 0; i < 3; i++) L.push({ m: "crate", p: W(s * (142 + i * 4), i === 2 ? 25 : 8, 6 + i * 13 - (i === 2 ? 18 : 0)), q: qAxis(0, 1, 0, i * .5) });
  return L;
}
export function startPodium(open) {
  const cv = $("podium3d"), lab = $("podLabels"); let V; try { V = createView(cv, { env: { sunDir: [-.35, .6, -.72], sun: [.34, .3, .28], sky: [.36, .31, .35], ground: [.24, .18, .18], fogC: [.12, .07, .08], fog: [300, 520] }, onReady: () => cv.classList.add("on") }); } catch (e) { console.warn("Stupně vítězů:", e); }
  if (!V) { $("podium").hidden = true; return null; }
  V.add("cave", merge(room()));
  let list = [], key = "", t0 = 0, conf = [], shot = false, hover = -1;
  const el = [0, 1, 2].map((i) => { const b = document.createElement("button"); b.className = "plab p" + (i + 1); b.addEventListener("click", () => list[i] && open(list[i])); lab.append(b); return b; });
  const at = (e) => { const r = cv.getBoundingClientRect(), x = e.clientX - r.left, y = e.clientY - r.top; let k = -1; SPOT.forEach((s, i) => { const a = V.vp && V.project(W(s.x, 0, 0)), b = V.vp && V.project(W(s.x, s.h + 34, 0)); if (a && Math.abs(x - a[0]) < (a[1] - b[1]) * .3 && y < a[1] && y > b[1]) k = i; }); return k; };
  cv.addEventListener("pointermove", (e) => { hover = at(e); cv.style.cursor = hover >= 0 && list[hover] ? "pointer" : ""; }); cv.addEventListener("pointerleave", () => { hover = -1; }); cv.addEventListener("click", (e) => { const i = at(e); if (list[i]) open(list[i]); });
  loop(cv, V, (now, dt) => {
    if (!shot) { shot = true; t0 = now; } const asp = V.size(), T = now - t0, up = SPOT.map((_, i) => { const x = calm ? 1 : Math.max(0, Math.min(1, (T - (2 - i) * .28) / .6)); return 1 - (1 - x) ** 3 * Math.cos(x * 5); });
    V.env.lights = [...SPOT.map((s, i) => ({ p: W(s.x * 1.05, 112, -34), r: 135, c: s.c.map((v) => v * (hover === i ? 1.4 : 1)) })), { p: W(-120, 40, -10), r: 110, c: [.9, .45, .2] }, { p: W(120, 40, -10), r: 110, c: [.9, .45, .2] }];
    const k = Math.min(1, asp / 2), fov = 2 * Math.atan(Math.max(.232, .335 / Math.max(.5, asp))); V.camera([0, 74, -258], [0, 36 + (1 - k) * 4, 0], fov); V.begin(); V.draw("cave");
    V.draw("gear_l", W(0, 98, 58), qAxis(0, 0, 1, calm ? 0 : now * .25), 1.5);
    SPOT.forEach((s, i) => {
      const h = Math.max(.5, s.h * up[i]), y = h; V.draw(s.m, W(s.x, h - 8 * 1, 0), qAxis(0, 0, 0, 0), [2.5, 1, 2]); V.draw("b_iron", W(s.x, (h - 16) / 2, 0), qAxis(0, 0, 0, 0), [2.3, Math.max(.02, (h - 16) / 16), 1.8]);
      const p = list[i], jump = calm ? 0 : Math.max(0, 1 - T / (.9 + (2 - i) * .28)); if (p) { const hd = drawPlayer(V, "p" + i, W(s.x, y + jump * jump * 60, 0), s.x * .004, T > 1.2 ? s.emo : null, now + i * .7);
        if (i === 0) { const u = [0, 30.6, 0], q = hd.q, o = rot(q, u); V.draw("hat_crown", [hd.p[0] + o[0], hd.p[1] + o[1] + 4.2, hd.p[2] + o[2]], q, .82); } }
      else if (!list.length) { V.draw("b_basalt", W(s.x, y + 17, 0), qAxis(0, 1, 0, now * .5 + i), [1, 1, 1], [.75, .6, .55]); }
    });
    if (list.length && !calm && T > 1 && T < 1 + dt * 2.5) for (let i = 0; i < 70; i++) conf.push({ m: ["g_fire", "g_cyan", "g_lamp", "g_green", "g_red"][i % 5], p: W((Math.random() - .5) * 60, 96, 0), v: [(Math.random() - .5) * 130, 30 + Math.random() * 60, (Math.random() - .7) * 70], r: Math.random() * 6 });
    for (const c of conf) { c.v[1] -= 70 * dt; c.v[1] = Math.max(-34, c.v[1]); for (let a = 0; a < 3; a++) c.p[a] += c.v[a] * dt; c.r += dt * 5; V.draw(c.m, c.p, qMul(qAxis(0, 1, 0, c.r), qAxis(1, 0, 0, c.r * .7)), [.14, .03, .1]); } conf = conf.filter((c) => c.p[1] > 0);
    SPOT.forEach((s, i) => { const a = V.project(W(s.x, 0, -17)), t = V.project(W(s.x, Math.max(6, s.h * up[i] - 8), -17)); el[i].style.transform = `translate(${a[0]}px,${a[1] + 8}px) translate(-50%,0)`; el[i].style.setProperty("--n", `${t[1] - a[1] - 8 - (i ? i === 1 ? 17 : 14 : 22)}px`); });
  });
  const rot = (q, v) => { const [x, y, z, w] = q, tx = 2 * (y * v[2] - z * v[1]), ty = 2 * (z * v[0] - x * v[2]), tz = 2 * (x * v[1] - y * v[0]); return [v[0] + w * tx + y * tz - z * ty, v[1] + w * ty + z * tx - x * tz, v[2] + w * tz + x * ty - y * tx]; };
  return {
    /** L = tři nejlepší, val = funkce na hodnotu, unit = popisek */
    set(L, tab, val, unit, rank) {
      const nk = tab + "|" + L.map((p) => p.name).join(); list = L;
      SPOT.forEach((_, i) => { const p = L[i]; el[i].hidden = !p && L.length > 0; el[i].disabled = !p; const h = `<i>${i + 1}</i>` + (p ? `<b>${esc(p.name)}</b><span>${val(p)} ${unit}</span>${rank(p)}` : ""); if (el[i]._h !== h) { el[i].innerHTML = h; el[i]._h = h; } });
      if (nk === key) return; key = nk; shot = false; conf = [];
      L.forEach((p, i) => skinOf(p.name, (c) => { const go = () => V.ready ? list[i]?.name === p.name && V.texture("p" + i, c) : setTimeout(go, 60); go(); }));
    },
  };
}
