// Stránka PvP: módy soubojů, žebřík divizí a galerie arén.
import { $ } from "./util.js";
import { calm } from "./voxel.js";
const M = [
  ["Klasika", "Meč, luk a prut", "Železné brnění a zlatá jablka. Vyhrává, kdo vezme dvě kola.", "img/m-klasik.webp"],
  ["Boxing", "Kdo dá dřív 100 zásahů", "Nikdo neumírá, počítají se jen údery. Nejlepší na trénování komb.", "img/m-boxing.webp"],
  ["Sumo", "Vystrč soupeře z talíře", "Bez zranění a bez zbraní, hraje se na tři kola.", "img/m-sumo.webp"],
  ["Kombo", "Údery jdou hned po sobě", "Diamantové brnění, jablka a skoro žádná pauza mezi údery.", "img/m-kombo.webp"],
  ["Lektvary", "Léčíš se házením lektvarů", "Perly, rychlost a plný batoh léčivých lektvarů.", "img/m-lektvary.webp"],
  ["UHC", "Stavíš, liješ lávu a vodu", "Životy se samy neléčí, tak šetři jablka.", "img/m-uhc.webp"],
  ["OP", "Nejsilnější vybavení", "Silné kouzlo na meči, regenerace a rychlost.", "img/m-op.webp"],
  ["Lukostřelba", "Jen luk a šípy", "Drž si odstup, uhýbej a miř.", "img/m-luk.webp"],
  ["Sekera a štít", "Nový způsob boje", "Sekera na chvíli vyřadí soupeřův štít.", "img/m-sekera.webp"],
  ["Palcát", "Vyskoč a dopadni soupeři na hlavu", "Větrné koule tě vystřelí vysoko do vzduchu.", "img/m-palcat.webp"],
];
const D = [["Dřevo", 0, "#8a5a2c"], ["Kámen", 950, "#8b8f96"], ["Železo", 1050, "#d8dde2"], ["Zlato", 1125, "#f0b81f"], ["Diamant", 1225, "#4fd8dc"], ["Smaragd", 1350, "#3fc46a"], ["Netherit", 1500, "#6a5c68"], ["Legenda Marsu", 1700, "#ff5a2f"]];
const A = [["Písečná aréna", "img/ar-0.webp"], ["Lesní aréna", "img/ar-1.webp"], ["Ledová aréna", "img/ar-2.webp"], ["Lávová aréna", "img/ar-3.webp"], ["Křišťálová aréna", "img/ar-4.webp"], ["Zlatý talíř (Sumo)", "img/ar-5.webp"]];

export function startPvp() {
  $("pvModes").innerHTML = M.map((m, i) => `<li style="--i:${i}"><button type="button" class="gc tilt" data-pv="${i}" aria-pressed="false"><img src="${m[3]}" alt="" width="200" height="92" loading="lazy"><b>${m[0]}</b><span>${m[1]}</span></button></li>`).join("");
  const info = $("pvInfo"), pick = (i) => { document.querySelectorAll("[data-pv]").forEach((b) => { const on = +b.dataset.pv === i; b.classList.toggle("on", on); b.setAttribute("aria-pressed", on); }); info.innerHTML = `<b>${M[i][0]}</b><p>${M[i][2]}</p>`; if (!calm) info.animate([{ opacity: 0, transform: "translateX(-14px)" }, { opacity: 1, transform: "none" }], { duration: 260, easing: "cubic-bezier(.2,.8,.2,1)" }); };
  $("pvModes").addEventListener("click", (e) => { const b = e.target.closest("[data-pv]"); if (b) pick(+b.dataset.pv); }); pick(1);
  // divize: posuvník bodů, sloupce se postupně rozsvítí
  $("pvDiv").innerHTML = D.map(([n, p, c], i) => `<li style="--c:${c};--i:${i};--h:${(i + 2) / (D.length + 1)}"><i></i><b>${n}</b><span>${i ? p : "do 950"}</span></li>`).join("");
  const r = $("pvPts"), out = $("pvOut"), set = (v) => { const k = D.reduce((a, d, i) => (v >= d[1] ? i : a), 0); document.querySelectorAll("#pvDiv li").forEach((l, i) => { l.classList.toggle("lit", i <= k); l.classList.toggle("now", i === k); }); out.innerHTML = `<b>${v}</b><span>${D[k][0]}</span>`; out.style.setProperty("--c", D[k][2]); };
  let auto = null; r.addEventListener("input", () => { cancelAnimationFrame(auto); set(+r.value); }); set(1000);
  if (!calm) new IntersectionObserver((e, o) => { if (!e[0].isIntersecting) return; o.disconnect(); const t0 = performance.now(); (function f(n) { const k = Math.min(1, Math.max(0, n - t0) / 2200), v = Math.round(900 + 400 * (1 - (1 - k) ** 3)); r.value = v; set(v); if (k < 1) auto = requestAnimationFrame(f); })(t0); }, { threshold: .5 }).observe($("pvDiv"));
  // arény se samy střídají, dokud na ně člověk neklikne
  const box = $("pvArena"), tabs = $("pvAt"); let a = 0, hold = false; box.innerHTML = A.map(([n, s], i) => `<img src="${s}" alt="${n}" width="624" height="468"${i ? ' loading="lazy"' : ""}>`).join(""); tabs.innerHTML = A.map(([n], i) => `<button type="button" data-ar="${i}">${n}</button>`).join("");
  const show = (i) => { a = i; [...box.children].forEach((x, k) => x.classList.toggle("on", k === i)); [...tabs.children].forEach((x, k) => { x.classList.toggle("on", k === i); x.setAttribute("aria-pressed", k === i); }); }; show(0);
  tabs.addEventListener("click", (e) => { const b = e.target.closest("button"); if (b) { hold = true; show(+b.dataset.ar); } });
  if (!calm) setInterval(() => { if (!hold && !document.hidden && document.body.dataset.page === "pvp") show((a + 1) % A.length); }, 3600);
}
