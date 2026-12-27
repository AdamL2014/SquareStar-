// Filmový úvod (tři záběry), pruhy jako v kině, čelovka v podzemí a hloubkoměr.
import { $ } from "./util.js";
import { calm } from "./voxel.js";

export const film = { on: false, t0: 0, done: false, p: 0 };
const LEN = 6.2, CUT = [2.1, 4.1], LAND = 4.75;
export const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v)), ease = (k) => k * k * (3 - 2 * k), out = (k) => 1 - (1 - k) ** 3;
const mix = (a, b, k) => a.map((v, i) => v + (b[i] - v) * k);

/** kamera úvodu v čase (s): [oko, cíl, zorné pole, otřes] nebo null, když film neběží */
export function shot(now, end) {
  if (!film.on) return null;
  const t = now - film.t0; if (t >= LEN) { stop(); return null; }
  if (t < CUT[0]) { const k = t / CUT[0]; return [mix([64, 46, -66], [88, 52, -30], k), mix([176, 176, 250], [158, 84, 250], ease(k)), .52, 0]; }
  if (t < CUT[1]) { const k = (t - CUT[0]) / (CUT[1] - CUT[0]); return [mix([112, 25, -58], [-46, 29, -66], k), mix([78, 23, 6], [-74, 25, 6], k), .56, 0]; }
  const k = out((t - CUT[1]) / (LEN - CUT[1])), h = t - LAND; return [mix([0, 190, -470], end[0], k), mix([0, 92, 120], end[1], k), .6 + (end[2] - .6) * k, h > 0 ? Math.exp(-h * 5) * 3.2 : 0];
}
function stop() { if (!film.on) return; film.on = false; film.done = true; clearTimeout(film.tm); document.body.classList.remove("film", "cut2", "cut3"); document.body.classList.add("landed"); }
function play() {
  film.on = true; film.t0 = performance.now() / 1000; const b = document.body; b.classList.add("film"); b.classList.remove("landed");
  const later = (s, f) => setTimeout(() => film.on && f(), s * 1000); later(CUT[0], () => b.classList.add("cut2")); later(CUT[1], () => b.classList.add("cut3")); later(LAND, () => b.classList.add("landed")); film.tm = setTimeout(stop, (LEN + .4) * 1000);
}

export function startFilm() {
  const b = document.body, wrap = $("herowrap"), seen = (() => { try { return sessionStorage.getItem("ss_film"); } catch { return 1; } })();
  if (calm || seen || location.hash.length > 1 || scrollY > 40) b.classList.add("landed");
  else {
    b.classList.add("waitfilm");
    const go = () => { b.classList.remove("waitfilm"); if (scrollY > 40) return b.classList.add("landed"); try { sessionStorage.setItem("ss_film", 1); } catch {} play(); };
    /* počká na výběr jazyka a na to, až je scéna nakreslená; když 3D nejede, film se přeskočí */
    const t0 = Date.now(), w = setInterval(() => { if ($("langPick")) return; if ($("hero3d").classList.contains("on")) { clearInterval(w); go(); } else if (Date.now() - t0 > 9000) { clearInterval(w); b.classList.remove("waitfilm"); b.classList.add("landed"); } }, 60);
    for (const e of ["wheel", "touchmove", "keydown", "pointerdown"]) addEventListener(e, (x) => { if (film.on && !(e === "keydown" && x.key === "Tab")) stop(); }, { passive: true });
  }
  if (calm) return;
  /* průběh ponoru: 0 = povrch, 1 = pod zemí */
  const lamp = $("lamp"), gauge = $("depth"), num = gauge.querySelector("b"), unit = gauge.querySelector("span"), let_ = $("let"); let x = innerWidth * .6, y = innerHeight * .4, tx = x, ty = y, mouse = false, shown = "";
  addEventListener("pointermove", (e) => { if (e.pointerType === "mouse") { mouse = true; tx = e.clientX; ty = e.clientY; } }, { passive: true });
  (function f(n) {
    requestAnimationFrame(f); if (document.hidden) return;
    const vh = innerHeight, r = wrap.offsetHeight - vh; film.p = r > 0 ? clamp(scrollY / r) : 0;
    b.style.setProperty("--dive", clamp((film.p - .55) / .4).toFixed(3)); b.style.setProperty("--ui", clamp(1 - film.p * 3.2).toFixed(3));
    const under = b.dataset.page === "home" && scrollY > wrap.offsetHeight - vh * .75; lamp.classList.toggle("on", under); gauge.classList.toggle("on", under);
    if (!under) { b.classList.remove("bars"); return; }
    if (!mouse) { tx = innerWidth * (.5 + Math.sin(n / 2600) * .22); ty = vh * (.46 + Math.sin(n / 1900) * .1); }
    x += (tx - x) * .13; y += (ty - y) * .13; lamp.style.transform = `translate3d(${x.toFixed(1)}px,${y.toFixed(1)}px,0)`;
    const L = let_.getBoundingClientRect(), fly = L.top < vh * .4 && L.bottom > vh * .6, k = clamp(-L.top / Math.max(1, L.height - vh)), alt = Math.round(Math.max(0, k - .3) ** 2 * 2400);
    const s = fly ? alt + " km" : Math.max(0, Math.round((scrollY - wrap.offsetHeight + vh) / 12)) + " m"; if (s !== shown) { shown = s; num.textContent = s; unit.textContent = fly ? "nad zemí" : "pod povrchem"; gauge.classList.toggle("up", fly); }
    b.classList.toggle("bars", fly);
  })(0);
}
