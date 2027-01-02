// Pohyb na webu: kostkový přechod mezi stránkami, naklánění karet, útočící bossové, jiskry po zkopírování IP a spodní lišta na mobilu.
import { $ } from "./util.js";
import { calm } from "./voxel.js";
const BOSS = { kral: ["img/b-kral-klid.webp", "img/b-kral-utok.webp", "img/b-kral.webp", 1300], strazce: ["img/b-strazce-klid.webp", "img/b-strazce-utok.webp", "img/b-strazce.webp", 1100], obr: ["img/b-obr-klid.webp", "img/b-obr-utok.webp", "img/b-obr.webp", 1100], ledovak: ["img/b-ledovak-klid.webp", "img/b-ledovak-utok.webp", "img/b-ledovak.webp", 900] };

export function startMotion() {
  // bossové: stojí a dýchají, po kliknutí jednou zaútočí
  const see = new IntersectionObserver((es) => es.forEach((e) => { if (!e.isIntersecting) return; see.unobserve(e.target); e.target.src = BOSS[e.target.dataset.boss][calm ? 2 : 0]; }), { rootMargin: "300px" });
  document.querySelectorAll("img[data-boss]").forEach((i) => see.observe(i));
  document.addEventListener("click", (e) => { const b = e.target.closest(".bossc"); if (!b || calm || b.classList.contains("hit")) return; const i = b.querySelector("img[data-boss]"), q = BOSS[i.dataset.boss]; b.classList.add("hit"); i.src = q[1]; setTimeout(() => { b.classList.remove("hit"); i.src = q[0]; }, q[3]); });
  // spodní lišta: zvýrazní se skupina, do které stránka patří
  const tabs = [...document.querySelectorAll("#tabbar a")], mark = () => { const h = document.querySelector("#nlinks a.act")?.getAttribute("href"); tabs.forEach((a) => { const on = a.getAttribute("href") === h; a.classList.toggle("on", on); if (on) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current"); }); };
  new MutationObserver(mark).observe(document.body, { attributes: true, attributeFilter: ["data-page"] }); mark();
  if (calm) return;
  // přechod: nová stránka je hned vespod, kostky přes ni se rozpadnou
  const w = $("wipe"), N = innerWidth < 700 ? [6, 11] : [14, 8]; w.style.setProperty("--n", N[0]); w.innerHTML = "<i></i>".repeat(N[0] * N[1]); const cells = [...w.children]; let last = document.body.dataset.page;
  new MutationObserver(() => { const p = document.body.dataset.page; if (p === last) return; last = p; if (document.body.classList.contains("zoom") || document.body.classList.contains("film")) return; const ox = Math.random() * N[0], oy = Math.random() * N[1]; w.classList.add("on");
    let end = null; cells.forEach((c, i) => { const d = Math.hypot(i % N[0] - ox, Math.floor(i / N[0]) - oy) * 22 + Math.random() * 60; c.getAnimations().forEach((x) => x.cancel()); const an = c.animate([{ transform: "scale(1.02)", opacity: 1 }, { transform: "scale(.72)", opacity: 1, offset: .6 }, { transform: "scale(0)", opacity: 1 }], { duration: 240, delay: 40 + d, easing: "steps(5)", fill: "both" }); if (!end || d > end.d) end = { d, an }; }); const me = end.an; me.onfinish = () => { if (me.playState === "finished") w.classList.remove("on"); };
  }).observe(document.body, { attributes: true, attributeFilter: ["data-page"] });
  // naklánění karet za myší
  let T = null; const off = () => { if (T) { T.style.transform = ""; T = null; } };
  if (matchMedia("(hover:hover)").matches) { document.addEventListener("pointermove", (e) => { const c = e.target.closest?.(".tilt"); if (c !== T) off(); if (!c) return; T = c; const r = c.getBoundingClientRect(), x = (e.clientX - r.left) / r.width - .5, y = (e.clientY - r.top) / r.height - .5; c.style.transform = `perspective(700px) rotateX(${(-y * 9).toFixed(1)}deg) rotateY(${(x * 11).toFixed(1)}deg) translateY(-5px)`; }, { passive: true }); document.addEventListener("pointerleave", off); }
  // zkopírovaná IP: z tlačítka vyletí kostičky
  document.addEventListener("click", (e) => { const b = e.target.closest('[data-action="copy-ip"]'); if (!b) return; const r = b.getBoundingClientRect(), C = ["#ffe3a0", "#e0a845", "#86e07a", "#ff8a3a"]; b.classList.add("copied"); setTimeout(() => b.classList.remove("copied"), 900);
    for (let i = 0; i < 16; i++) { const p = document.createElement("i"), a = Math.random() * 6.28, d = 50 + Math.random() * 80, s = 5 + (Math.random() * 3 | 0) * 3; p.className = "bit"; p.style.cssText = `left:${r.left + r.width * Math.random()}px;top:${r.top + r.height / 2}px;width:${s}px;height:${s}px;background:${C[i % 4]}`; document.body.append(p); p.animate([{ transform: "none" }, { transform: `translate(${Math.cos(a) * d}px,${Math.sin(a) * d * .6 - 50}px)`, offset: .45 }, { transform: `translate(${Math.cos(a) * d * 1.3}px,${90 + Math.random() * 60}px)`, opacity: 0 }], { duration: 800 + Math.random() * 300, easing: "ease-out" }).finished.then(() => p.remove()); } });
}
