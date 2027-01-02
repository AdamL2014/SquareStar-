// Hudba ze serveru: čtyři naše skladby, kostkový ekvalizér reaguje na zvuk.
import { $ } from "./util.js";
import { calm } from "./voxel.js";
const near = /(^|\.)github\.io$|^localhost$/.test(location.hostname), base = (near ? "" : "https://adaml2014.github.io/SquareStar-/") + "audio/";
const T = [["Tlupa z Marsu", "Hraje v lobby", "tlupa"], ["Ledový král", "První část souboje", "led1"], ["Vánice", "Když má král málo životů", "led2"], ["Souboj", "Kolos, chrám a měděný boss", "souboj"]];
export function startMusic() {
  const ul = $("muList"), cv = $("muEq"), g = cv.getContext("2d"), a = new Audio(); a.preload = "none"; a.crossOrigin = "anonymous"; let cur = -1, an = null, data = null, ctx = null, raf = 0; const H = new Float32Array(24), P = new Float32Array(24);
  ul.innerHTML = T.map(([n, d], i) => `<li><button type="button" data-tr="${i}" aria-pressed="false"><i aria-hidden="true"></i><b>${n}</b><span>${d}</span></button></li>`).join("");
  const mark = () => ul.querySelectorAll("button").forEach((b, i) => { const on = i === cur && !a.paused; b.classList.toggle("on", on); b.setAttribute("aria-pressed", on); });
  const draw = () => {
    const W = cv.width, h = cv.height, n = 24, bw = W / n; g.clearRect(0, 0, W, h); if (an && !a.paused) an.getByteFrequencyData(data); let live = false;
    for (let i = 0; i < n; i++) { const v = an && !a.paused ? data[Math.floor(1.5 + i ** 1.45 * .9)] / 255 : 0; H[i] += (v - H[i]) * (v > H[i] ? .6 : .14); P[i] = Math.max(H[i], P[i] - .012); if (P[i] > .01) live = true; const q = Math.max(1, Math.round(H[i] * 11)); for (let k = 0; k < q; k++) { g.fillStyle = k > 8 ? "#ff5a2f" : k > 5 ? "#f0a23a" : "#5fc04a"; g.fillRect(i * bw + 2, h - (k + 1) * (h / 12) + 2, bw - 4, h / 12 - 4); } g.fillStyle = "#ffe3a0"; g.fillRect(i * bw + 2, h - Math.round(P[i] * 11 + 1) * (h / 12) + 2, bw - 4, 4); }
    raf = live || !a.paused ? requestAnimationFrame(draw) : 0;
  };
  const play = (i) => { if (i === cur && !a.paused) { a.pause(); return; } if (i !== cur) { cur = i; a.src = base + T[i][2] + ".mp3"; }
    try { if (!ctx) { ctx = new (window.AudioContext || window.webkitAudioContext)(); an = ctx.createAnalyser(); an.fftSize = 512; an.smoothingTimeConstant = .7; data = new Uint8Array(an.frequencyBinCount); ctx.createMediaElementSource(a).connect(an); an.connect(ctx.destination); } ctx.resume(); } catch { an = null; }
    a.volume = .7; $("muErr").hidden = true; a.play().catch((e) => { if (e.name !== "AbortError") $("muErr").hidden = false; }); };
  ul.addEventListener("click", (e) => { const b = e.target.closest("button"); if (b) play(+b.dataset.tr); });
  for (const e of ["play", "pause", "ended"]) a.addEventListener(e, () => { mark(); if (!raf) raf = requestAnimationFrame(draw); }); a.addEventListener("ended", () => play((cur + 1) % T.length)); draw();
  addEventListener("hashchange", () => { if (document.body.dataset.page !== "minihry") a.pause(); });
}
