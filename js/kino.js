/* Kino VidRift: sál je vyrenderovaný ze skutečných bloků na serveru, na plátně běží trailer. */
import { $ } from "./util.js";

export function startKino() {
  const box = $("kinoBox"), v = $("kinoV"), btn = $("kinoPlay"); if (!box) return;
  const L = $("kinoL"), R = $("kinoR"); for (const e of [L, R]) for (let i = 0; i < 6; i++) e.append(document.createElement("i"));
  const near = /(^|\.)github\.io$|^localhost$/.test(location.hostname), src = (near ? "" : "https://adaml2014.github.io/SquareStar-/") + "video/drevenka.mp4";
  let t = 0;
  const stop = () => { clearTimeout(t); v.pause(); box.classList.remove("on", "film"); btn.hidden = false; };
  const play = () => {
    if (!v.src) v.src = src;
    btn.hidden = true; box.classList.add("on");
    v.play().then(() => { v.pause(); v.currentTime = 0; t = setTimeout(() => { box.classList.add("film"); v.play(); }, matchMedia("(prefers-reduced-motion:reduce)").matches ? 0 : 1500); }).catch(() => { stop(); $("kinoErr").hidden = false; });
  };
  btn.addEventListener("click", play); $("kinoStop").addEventListener("click", stop); v.addEventListener("ended", stop);
  $("kinoFull").addEventListener("click", () => (v.requestFullscreen || v.webkitEnterFullscreen)?.call(v));
  new IntersectionObserver((e) => { if (!e[0].isIntersecting && box.classList.contains("on") && !document.fullscreenElement) stop(); }).observe(box);
}
