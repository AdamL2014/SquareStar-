// Pixelové nebe nad Marsem: soumrak, Mléčná dráha, měsíce Phobos a Deimos, Země a prach u obzoru. Kreslí se malé a zvětší se.
import { calm } from "./voxel.js";
const hx = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16)), mix = (a, b, k) => a.map((v, i) => v + (b[i] - v) * k), rnd = (a, b = 0) => { const s = Math.sin(a * 127.1 + b * 311.7) * 43758.5453; return s - Math.floor(s); };
const BAY = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5].map((v) => (v + .5) / 16 - .5);
const RAMP = [[0, "#070716"], [.2, "#140f33"], [.38, "#35184f"], [.52, "#6d2a55"], [.63, "#b0464a"], [.72, "#e6793f"], [.8, "#ffb35c"], [.87, "#ffd48a"], [1, "#ffd48a"]].map(([p, c]) => [p, hx(c)]);
const noise = (x, y) => { const i = Math.floor(x), j = Math.floor(y), f = x - i, g = y - j, u = f * f * (3 - 2 * f), v = g * g * (3 - 2 * g); return (rnd(i, j) * (1 - u) + rnd(i + 1, j) * u) * (1 - v) + (rnd(i, j + 1) * (1 - u) + rnd(i + 1, j + 1) * u) * v; };
export function startSky(cv) {
  const c = cv.getContext("2d"); let W = 0, H = 0, base = null, stars = [];
  const moon = (d, cx, cy, R, dark, lit, seed, lumpy) => { for (let y = -R - 2; y <= R + 2; y++) for (let x = -R - 2; x <= R + 2; x++) {
    const a = Math.atan2(y, x), r = R * (1 + (lumpy ? Math.sin(a * 3 + seed) * .07 + Math.sin(a * 5 + seed * 2) * .04 : 0)); if (Math.hypot(x, y) > r) continue; const px = cx + x, py = cy + y; if (px < 0 || py < 0 || px >= W || py >= H) continue;
    let l = (x * .72 + y * .5) / R * .9 + .15; for (let i = 0; i < 7; i++) { const q = rnd(seed, i) * 6.28, s = rnd(seed, i + 9) * R * .75, k = R * (.1 + rnd(seed, i + 20) * .2), dd = Math.hypot(x - Math.cos(q) * s, y - Math.sin(q) * s); if (dd < k) l += dd > k * .7 ? .16 : -.24; }
    const q = Math.max(0, Math.min(1, Math.round((l + BAY[(x & 3) + (y & 3) * 4] * .16) * 5) / 5)), col = mix(dark, lit, q), i = (py * W + px) * 4; d[i] = col[0]; d[i + 1] = col[1]; d[i + 2] = col[2]; } };
  function make() {
    const w = cv.clientWidth, h = cv.clientHeight; if (!w || !h) return; const s = Math.max(3, Math.round(Math.max(w, h) / 420)); W = Math.ceil(w / s); H = Math.ceil(h / s); cv.width = W; cv.height = H; base = c.createImageData(W, H); const d = base.data, sx = W * .79, sy = H * .5;
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const n = BAY[(x & 3) + (y & 3) * 4], q = Math.round((y / H / .72 + n * .035) * 46) / 46; let i = 1; while (i < RAMP.length - 1 && RAMP[i][0] < q) i++; const [p0, a] = RAMP[i - 1], [p1, b] = RAMP[i]; let col = mix(a, b, Math.max(0, Math.min(1, (q - p0) / (p1 - p0))));
      const k = Math.max(0, 1 - y / (H * .5)), band = Math.abs((y - H * .06) - (x - W * .2) * .34) / (H * .2), mw = Math.max(0, 1 - band) * k * noise(x * .06, y * .06) * (.6 + noise(x * .22 + 9, y * .22)); if (mw + n * .12 > .2) col = mix(col, [150, 120, 214], Math.min(.42, mw * .8));
      const g = Math.hypot(x - sx, (y - sy) * 1.2) / (H * .62); if (g < 1) col = mix(col, [255, 206, 128], Math.round((1 - g) ** 2.2 * 9 + n) / 9 * .8);
      const e = (y * W + x) * 4; d[e] = col[0]; d[e + 1] = col[1]; d[e + 2] = col[2]; d[e + 3] = 255; }
    const R = Math.round(H * .03) + 4; for (let y = -R; y <= R; y++) for (let x = -R; x <= R; x++) { if (Math.abs(x) + Math.abs(y) > R * 1.5) continue; const e = ((Math.round(sy) + y) * W + Math.round(sx) + x) * 4; d[e] = 255; d[e + 1] = 246; d[e + 2] = 216; }
    const small = W < 200; moon(d, Math.round(W * (small ? .2 : .14)), Math.round(H * (small ? .47 : .24)), Math.round(H * (small ? .038 : .085)), hx("#2c1c38"), hx("#f0c8a8"), 4, true); moon(d, Math.round(W * .9), Math.round(H * .17), Math.round(H * .022) + 2, hx("#241a38"), hx("#dcc4c8"), 11, true);
    const ex = Math.round(W * (small ? .82 : .3)), ey = Math.round(H * (small ? .44 : .13)); for (const [x, y, k] of [[0, 0, "#dff2ff"], [1, 0, "#7cc0ff"], [0, 1, "#7cc0ff"], [1, 1, "#4a8fe0"], [-1, 0, "#5a7fd0"], [0, -1, "#5a7fd0"], [2, 0, "#38509a"], [0, 2, "#38509a"], [4, -2, "#cfcfe8"]]) { const e = ((ey + y) * W + ex + x) * 4, q = hx(k); d[e] = q[0]; d[e + 1] = q[1]; d[e + 2] = q[2]; }
    stars = Array.from({ length: Math.round(W * .5) }, (_, i) => ({ x: Math.floor(rnd(i, 1) * W), y: Math.floor(rnd(i, 2) ** 1.6 * H * .5), b: rnd(i, 3), t: rnd(i, 4) * 6.28 })); draw(0);
  }
  function draw(t) {
    if (!base) return; c.putImageData(base, 0, 0);
    for (const s of stars) { const f = 1 - s.y / (H * .52), a = (.35 + s.b * .65) * f * (s.b > .7 ? .6 + .4 * Math.sin(t * 1.7 + s.t) : 1); if (a < .08) continue; c.fillStyle = `rgba(${s.b > .85 ? "255,226,190" : "226,232,255"},${a.toFixed(2)})`; c.fillRect(s.x, s.y, 1, 1); if (s.b > .95) { c.fillRect(s.x - 1, s.y, 3, 1); c.fillRect(s.x, s.y - 1, 1, 3); } }
    for (let i = 0; i < 9; i++) { const w = W * (.16 + rnd(i, 30) * .3), x = Math.round(((rnd(i, 31) * (W + w) + t * (1.2 + i * .25)) % (W + w)) - w), y = Math.round(H * (.4 + i * .022)); c.fillStyle = i % 2 ? "rgba(255,190,120,.20)" : "rgba(120,44,70,.24)"; c.fillRect(x, y, w, 1); c.fillRect(x + w * .15, y + 1, w * .6, 1); }
  }
  make(); addEventListener("resize", () => { if (document.body.dataset.page === "home") make(); }); addEventListener("hashchange", () => setTimeout(() => { if (!base) make(); }, 60));
  if (!calm) setInterval(() => { if (!document.hidden && document.body.dataset.page === "home") draw(performance.now() / 1000); }, 220);
}
