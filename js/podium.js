// Stupně vítězů: tři nejlepší hráči se svými skiny v brnění, pohled zespodu proti obloze.
import { $, esc } from "./util.js";
import { createView, loop, merge, qAxis, qMul, calm } from "./voxel.js";
import { drawPlayer, skinOf, steve } from "./player3d.js";

const D = Math.PI / 180, B = 20, W = (x, y, z) => [-x, y, z];                    // B = velikost kostky, W = kladné x je na obrazovce vpravo
const armor = (k) => [["h_ph_head", "head"], ["pc_chest", "chest"], ["pw_waist", "waist"], ["phip_hip", "hip"], ["pra_right_arm", "armr"], ["pla_left_arm", "arml"], ["prfa_right_forearm", "forer"], ["plfa_left_forearm", "forel"], ["prl_right_leg", "legr"], ["pll_left_leg", "legl"], ["prfl_right_foreleg", "shinr"], ["plfl_left_foreleg", "shinl"]].map(([b, n]) => [b, `ar${k}_${n}`]);
const RH = [5.6, 11.6, -.4], LH = [-5.6, 11.4, -2.2], tilt = (x, y, z) => qMul(qMul(qAxis(0, 1, 0, y * D), qAxis(1, 0, 0, x * D)), qAxis(0, 0, 1, z * D));
/* místo, výstroj a postoj: [x, y, z] ve stupních pro každou kost */
const SPOT = [
  { x: 0, y: 42, z: -4, yaw: 0, gear: [...armor(1), ["prfa_right_forearm", "w_mace", RH, tilt(-14, 0, -30), 1], ["plfa_left_forearm", "cup1", LH, tilt(-4, 0, 8), .9]],
    pose: { pra_right_arm: [-6, 0, 52], prfa_right_forearm: [-58, 0, 22], pla_left_arm: [-4, 0, -46], plfa_left_forearm: [-62, 0, -10], h_ph_head: [9, 0, 0], prl_right_leg: [0, 0, 4], pll_left_leg: [0, 0, -4] } },
  { x: -38, y: 23, z: -14, yaw: -22, gear: [...armor(2), ["prfa_right_forearm", "w_plasma", RH, tilt(-16, 30, -26), 1], ["plfa_left_forearm", "cup2", LH, tilt(-4, 10, 8), .85]],
    pose: { pra_right_arm: [-4, 0, 42], prfa_right_forearm: [-62, 0, 14], pla_left_arm: [6, 0, -34], plfa_left_forearm: [-66, 0, -6], h_ph_head: [4, -10, 0], prl_right_leg: [7, 0, 2], pll_left_leg: [-7, 0, -2] } },
  { x: 38, y: 15, z: -14, yaw: 22, gear: [...armor(3), ["prfa_right_forearm", "w_sword", RH, tilt(-16, -20, -24), 1.05], ["plfa_left_forearm", "cup3", LH, tilt(-4, -10, 8), .85]],
    pose: { pra_right_arm: [-2, 0, 48], prfa_right_forearm: [-58, 0, 18], pla_left_arm: [6, 0, -38], plfa_left_forearm: [-64, 0, -6], h_ph_head: [4, 12, 0], prl_right_leg: [-7, 0, 2], pll_left_leg: [7, 0, -2] } },
];
/* zeď a tři sloupy z tmavých cihel */
const rnd = (x, y) => Math.abs(Math.sin(x * 12.9 + y * 78.2) * 43758.5) % 1, cube = (x, y, z, m) => ({ m: m || (rnd(x + z, y) > .6 ? "d_brick2" : "d_brick"), p: W(x, y, z), s: B / 16 });
function wall() { const L = []; for (let i = -5; i <= 5; i++) { for (let j = 0; j < 7; j++) L.push(cube(i * B, 32 - B / 2 - j * B, 24)); L.push(cube(i * B, 32 - B / 2, 24 + B)); } return L; }
const column = (i) => [0, 1, 2, 3, 4, 5].map((j) => cube(0, SPOT[i].y - B / 2 - j * B, i, i === 0 && j === 1 ? "d_band" : null));
export function startPodium(open) {
  const cv = $("podium3d"), lab = $("podLabels"), box = $("podium"); let V;
  try { V = createView(cv, { shadow: { r: 105, c: [0, 38, 0] }, env: { sunDir: [.62, .5, -.6], sun: [1.02, .84, .66], sky: [.56, .62, .78], ground: [.34, .3, .33], rim: [.62, .7, .95] }, onReady: () => cv.classList.add("on") }); } catch (e) { console.warn("Stupně vítězů:", e); }
  if (!V) { box.hidden = true; return null; }
  V.add("wall", merge(wall())); SPOT.forEach((_, i) => V.add("col" + i, merge(column(i)))); let sx = 1;
  let list = [], key = null, t0 = 0, shot = false, hover = -1, mx = 0, my = 0, cx = 0, cy = 0; const lift = [0, 0, 0];
  const el = [0, 1, 2].map((i) => { const b = document.createElement("button"); b.className = "plab p" + (i + 1); b.addEventListener("click", () => list[i] && open(list[i])); lab.append(b); return b; });
  const at = (e) => { const r = cv.getBoundingClientRect(), x = e.clientX - r.left, y = e.clientY - r.top; let k = -1; if (V.vp) for (const i of [0, 1, 2]) { const s = SPOT[i], a = V.project(W(s.x * sx, s.y, s.z)), b = V.project(W(s.x * sx, s.y + 33, s.z)); if (Math.abs(x - (a[0] + b[0]) / 2) < (a[1] - b[1]) * .34 && y < a[1] + 90 && y > b[1]) k = i; } return k; };
  cv.addEventListener("pointermove", (e) => { hover = at(e); cv.style.cursor = hover >= 0 && list[hover] ? "pointer" : ""; if (e.pointerType === "mouse") { const r = cv.getBoundingClientRect(); mx = (e.clientX - r.left) / r.width - .5; my = (e.clientY - r.top) / r.height - .5; } });
  cv.addEventListener("pointerleave", () => { hover = -1; mx = my = 0; }); cv.addEventListener("click", (e) => { const i = at(e); if (list[i]) open(list[i]); });
  loop(cv, V, (now, dt) => {
    if (!shot) { shot = true; t0 = now; } const asp = V.size(), T = calm ? 9 : now - t0;
    cx += (mx - cx) * Math.min(1, dt * 4); cy += (my - cy) * Math.min(1, dt * 4);
    sx = asp < 1.2 ? .72 : 1; const q = Math.max(0, 1 - T / 2.2) ** 3, fov = 2 * Math.atan(Math.max(.56, .72 / Math.max(.4, asp)));
    V.camera([-cx * 14 + q * 26, 7 + cy * -6 - q * 4, -80 - q * 16], [0, 42, 0], fov); V.begin(); V.shine = .12; V.draw("wall"); SPOT.forEach((s, i) => V.draw("col" + i, W(s.x * sx, 0, s.z)));
    SPOT.forEach((s, i) => {
      const p = list[i]; if (!p && list.length) return; const st = .25 + (2 - i) * .3, f = Math.max(0, 1 - Math.max(0, T - st) / .38), land = Math.max(0, 1 - Math.abs(T - st - .5) / .16) * (calm ? 0 : 1);
      lift[i] += ((hover === i ? 1 : 0) - lift[i]) * Math.min(1, dt * 7); const k = lift[i], br = Math.sin(now * 1.7 + i * 1.4), o = {};
      for (const b in s.pose) o[b] = [...s.pose[b]]; o.pra_right_arm[0] -= br * 1.6 + k * 26; o.prfa_right_forearm[0] += k * 14 - br * 1.2; o.pla_left_arm[0] += br * 1.4 - k * 12; o.h_ph_head[1] += Math.sin(now * .6 + i * 2) * 4; o.pc_chest = [br * .8 - land * 10, 0, 0]; o.prl_right_leg[0] += land * -14; o.pll_left_leg[0] += land * 14;
      V.shine = .9; if (T > st || calm) drawPlayer(V, p ? "p" + i : "steve", W(s.x * sx, s.y + f * f * 70 - land * 1.2, s.z), -s.yaw * D, null, 0, null, { pose: o, gear: s.gear });
    });
    V.end();
    SPOT.forEach((s, i) => { const a = V.project(W(s.x * sx, s.y - 1.5, s.z - B / 2)); el[i].style.transform = `translate(${a[0]}px,${Math.min(a[1], cv.clientHeight - el[i].offsetHeight - 10)}px) translate(-50%,0)`; });
  });
  return {
    /** L = tři nejlepší, val = funkce na hodnotu, unit = popisek */
    set(L, tab, val, unit, rank) {
      const nk = tab + "|" + L.map((p) => p.name).join(); list = L;
      SPOT.forEach((_, i) => { const p = L[i]; el[i].hidden = !p && L.length > 0; el[i].disabled = !p; const h = `<i>${i + 1}</i>` + (p ? `<b>${esc(p.name)}</b><span>${val(p)} ${unit}</span>${rank(p)}` : ""); if (el[i]._h !== h) { el[i].innerHTML = h; el[i]._h = h; } });
      if (nk === key) return; key = nk; shot = false; if (!L.length) { const go = () => V.ready ? V.texture("steve", steve()) : setTimeout(go, 60); go(); }
      L.forEach((p, i) => skinOf(p.name, (c) => { const go = () => V.ready ? list[i]?.name === p.name && V.texture("p" + i, c) : setTimeout(go, 60); go(); }));
    },
  };
}
