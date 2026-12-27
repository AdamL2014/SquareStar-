// Pohon webu: hřídel na okraji stránky, ozubená kola u sekcí, tlačítko do strojovny a vypínač.
import { $ } from "./util.js";
import { power, startMachine } from "./machine.js";
import { calm } from "./voxel.js";

export function startDrive() {
  const btn = $("leverBtn"), lab = btn.querySelector("span"), out = $("ePower"), corner = $("toMachine"), cog = corner.querySelector("img"), shafts = [...document.querySelectorAll(".driveshaft i")];
  const cogs = [...document.querySelectorAll("main > .panel:not(.page)")].map((s) => { const i = document.createElement("i"); i.className = "scog"; i.setAttribute("aria-hidden", "true"); i.innerHTML = '<img src="img/gear_l.webp" alt="" loading="lazy">'; s.append(i); return { el: i.firstChild, on: false, box: s }; });
  const io = new IntersectionObserver((es) => es.forEach((e) => { const c = cogs.find((q) => q.box === e.target); if (c) c.on = e.isIntersecting; })); cogs.forEach((c) => io.observe(c.box));
  let tps = null, seen = false;
  const text = () => {
    lab.textContent = power.on ? "Vypnout stroje" : "Zapnout stroje"; btn.setAttribute("aria-pressed", power.on);
    out.textContent = !power.on ? "Stroje stojí a web je potmě." : tps == null ? "Živá data ze serveru teď nejdou, stroje jedou na baterku." : `Server jede na ${String(Math.round(tps * 10) / 10).replace(".", ",")} z 20 TPS.`;
    document.body.classList.toggle("blackout", !power.on); corner.querySelector("span").textContent = power.on ? "Strojovna" : "Zapnout stroje";
  };
  const toggle = () => { power.on = !power.on; text(); };
  btn.addEventListener("click", toggle);
  corner.addEventListener("click", (e) => { if (!power.on) { e.preventDefault(); toggle(); return; } if (document.body.dataset.page === "home") { e.preventDefault(); $("strojovna").scrollIntoView({ behavior: calm ? "instant" : "smooth", block: "end" }); } });
  // 3D strojovna se připraví, až když se k ní člověk blíží
  new IntersectionObserver((e, o) => { if (e[0].isIntersecting && !seen) { seen = true; o.disconnect(); startMachine($("machine3d"), { toggle }); } }, { rootMargin: "900px" }).observe($("strojovna"));
  new IntersectionObserver((e) => corner.classList.toggle("here", e[0].isIntersecting && power.on), { threshold: .35 }).observe($("machine3d"));
  text();
  if (calm) return { tps(v) { tps = v ?? null; power.tps = tps; text(); } };
  let last = performance.now(), y0 = scrollY, push = 0;
  (function f(n) {
    const dt = Math.min(.05, (n - last) / 1000); last = n; const dy = scrollY - y0; y0 = scrollY; push += (Math.min(14, Math.abs(dy) * .25) - push) * Math.min(1, dt * 6);
    power.k += ((power.on ? 1 : 0) - power.k) * Math.min(1, dt * (power.on ? 1.6 : 1.1)); if (Math.abs(power.k - (power.on ? 1 : 0)) < .002) power.k = +power.on;
    if (!document.hidden && power.k > 0) { power.spin += dt * (.75 + push) * power.k; const d = power.spin * 57.3; cog.style.transform = `rotate(${d}deg)`; for (const c of cogs) if (c.on) c.el.style.transform = `rotate(${-d * .6}deg)`; for (const s of shafts) if (s.offsetParent) s.style.backgroundPositionX = Math.floor(power.spin * 16) * 4 + "px"; }
    requestAnimationFrame(f);
  })(last);
  return { tps(v) { tps = v ?? null; power.tps = tps; text(); } };
}
