// Jak se připojit: malá ukázka hry, která krok za krokem předvede, kam kliknout.
import { $ } from "./util.js";
import { calm } from "./voxel.js";
const LEN = [3600, 5200, 3600, 4600];
export function startJoin() {
  const box = $("jn"), st = [...document.querySelectorAll("#jnSteps button")], cur = $("jnCur"), ip = $("jnIp"), bar = $("jnBar"); let s = -1, tm = [], on = false, auto = !calm, prog = null;
  const at = (ms, f) => tm.push(setTimeout(f, calm ? 0 : ms)), to = (sel, ms, hit) => { at(ms, () => { const e = box.querySelector(sel).getBoundingClientRect(), b = box.getBoundingClientRect(); cur.style.transform = `translate(${e.left - b.left + e.width * .6}px,${e.top - b.top + e.height * .55}px)`; }); if (hit) at(ms + 900, () => { const e = box.querySelector(sel); e.classList.add("hit"); cur.classList.add("hit"); at(260, () => { cur.classList.remove("hit"); }); }); };
  const go = (i) => {
    tm.forEach(clearTimeout); tm = []; prog?.cancel(); s = i; box.dataset.s = i; box.querySelectorAll(".hit").forEach((e) => e.classList.remove("hit")); st.forEach((b, k) => { b.classList.toggle("on", k === i); b.setAttribute("aria-pressed", k === i); });
    const full = $("ip").textContent.trim(); ip.textContent = i === 1 && !calm ? "" : full;
    if (i === 0) to(".jn-multi", 500, true); if (i === 1) { to(".jn-field", 200, true); if (!calm) [...full].forEach((_, k) => at(1300 + k * 75, () => { ip.textContent = full.slice(0, k + 1); })); to(".jn-done", 3500, true); } if (i === 2) to(".jn-yes", 600, true); if (i === 3) to(".jn-mid", 300);
    if (!auto) { bar.style.transform = "scaleX(1)"; return; } prog = bar.animate([{ transform: "scaleX(0)" }, { transform: "scaleX(1)" }], { duration: LEN[i], fill: "both" }); at(LEN[i], () => go((i + 1) % 4));
  };
  st.forEach((b, i) => b.addEventListener("click", () => { auto = false; go(i); }));
  new IntersectionObserver((e) => { const v = e[0].isIntersecting; if (v === on) return; on = v; if (v) go(Math.max(0, s)); else { tm.forEach(clearTimeout); prog?.cancel(); } }, { threshold: .25 }).observe(box); box.dataset.s = 0;
}
