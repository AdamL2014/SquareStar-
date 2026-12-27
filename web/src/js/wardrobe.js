// Šatník: každá sekce je jeden druh kosmetiky a postava si ji při scrollování sama vyzkouší.
// Katalog, názvy a ceny jsou stejné jako v pluginu (Cosmetics.java), modely i pózy jsou přímo z resource packu.
import { $, esc } from "./util.js";
import { S, act, can, onAccount, coin } from "./account.js";
import { toast } from "./fx.js";
import { scene, drawScene, fitCanvas, onFrame, live, setSkin } from "./wear3d.js";
import { calm } from "./voxel.js";
import { skinOf } from "./player3d.js";

const HATS = [["HELMET", "Kyslíková helma"],["ROCKET", "Mini raketa"],["UFO", "UFO"],["EARTH", "Planeta Země"],["STAR", "Hvězda"],["CROWN", "Koruna"],["HALO", "Svatozář"],["ALIEN", "Mimozemská tykadla"],["SATURN", "Saturn"],["PROPELLER", "Čepice s vrtulkou"],["SATELLITE", "Satelit"],["MARS", "Planeta Mars"],["WITCH", "Čarodějný klobouk"],["SANTA", "Čepice Santy"]];
const PETS = [["PET_SPIDER", "Malý pavouk"],["PET_CHICKEN", "Kuřátko"],["PET_SLIME", "Slime"],["PET_FOX", "Liška"],["PET_ENDY", "Little Endy"],["PET_CAT", "Kočka"],["PET_RACCOON", "Mýval"],["PET_CTHULHU", "Mini Cthulhu"],["PET_PIGEON", "Holub"]];
const BALLOONS = [["RED", "Červený balónek"],["BLUE", "Modrý balónek"],["PURPLE", "Fialový balónek"],["GOLD", "Zlatý balónek"],["GREEN", "Zelený balónek"],["WHITE", "Bílý balónek"]];
const TRAILS = [["FLAME", "Ohnivá stopa"],["HEARTS", "Srdíčka"],["NOTES", "Noty"],["STARS", "Hvězdný prach"],["SOUL", "Duše"],["CHERRY", "Sakura"],["COSMIC", "Vesmírná magie"],["RAINBOW", "Duha"],["SNOW", "Sněžení"],["ELECTRIC", "Elektřina"],["CLOUD", "Obláček"],["SCULK", "Sculk duše"],["ENCHANT", "Kouzla"],["GLOW", "Záře"],["PORTAL", "Portál"],["TOTEM", "Totem"],["HAPPY", "Jiskřičky"]];
const AURAS = [["ORBIT", "Kroužící orby"],["HALO", "Zářivý prstenec"],["FLAMES", "Ohnivá aura"],["STORM", "Bouřková aura"],["GALAXY", "Galaktická aura"],["LOVE", "Aura lásky"],["SAKURA", "Sakurová aura"],["FROST", "Ledová aura"]];
export const EMOTES = [["cheer", "Jásání"], ["hi", "Mávání"], ["dance", "Tanec"], ["twerk", "Twerk"], ["spin", "Tornádo"], ["sleep", "Spaní"], ["swim", "Plavání vzduchem"], ["fly", "Letadlo"], ["sit", "Sednout"], ["dead", "Mrtvý (naoko)"], ["bow", "Poklona"], ["gg", "GG"], ["love", "Láska"], ["clap", "Tleskání"], ["rage", "Vztek"], ["rocket", "Odlet na Mars"]];
const MODEL = { HELMET: "oxygen_helmet", EARTH: "earth", STAR: "star_shard" };
/* stejné ceny jako Cosmetics.price(); -1 = nedá se koupit */
function price(id) {
  if (id === "hat:HELMET") return 0; if (id === "hat:SANTA" || id === "hat:PET_PIGEON") return -1;
  if (["hat:CROWN", "hat:HALO"].includes(id) || id.startsWith("hat:PET_")) return 300; if (["hat:EARTH", "hat:SATURN", "hat:MARS"].includes(id)) return 200;
  if (["trail:RAINBOW", "trail:TOTEM", "trail:COSMIC"].includes(id)) return 150;
  return id.startsWith("hat:") ? 150 : id.startsWith("balloon:") ? 100 : id.startsWith("aura:") ? 150 : 80;
}
const mk = (L, sec, type, model) => L.map(([k, n]) => { const id = type + ":" + k, p = price(id); return { id, n, sec, type, model: model?.(k), price: p, r: p < 0 ? "a" : p >= 300 ? "l" : p >= 150 ? "e" : p >= 100 ? "v" : "b" }; });
export const ITEMS = [...mk(HATS, "cepice", "hat", (k) => MODEL[k] || "hat_" + k.toLowerCase()), ...mk(PETS, "pety", "hat", (k) => k.toLowerCase()), ...mk(BALLOONS, "balonky", "balloon", (k) => "balloon_" + k.toLowerCase()), ...mk(TRAILS, "stopy", "trail"), ...mk(AURAS, "aury", "aura")];
const RAR = { b: ["Běžné", "#8d8178"], v: ["Vzácné", "#3f9a4a"], e: ["Epické", "#8a4fd0"], l: ["Legendární", "#d3941f"], a: ["Speciální", "#2c93ad"] };
/* id, název, popis, co si postava vezme na ukázku, pozadí, obrázek na záložce */
const SEC = [
  ["cepice", "Čepice", "Nosíš je na hlavě v celém lobby.", null, "satna", { m: "hat_crown" }],
  ["pety", "Pety", "Sedí ti na hlavě, mrkají a hýbou se.", "hat:PET_FOX", "louka", { m: "pet_fox" }],
  ["balonky", "Balónky", "Vznáší se ti za ramenem na provázku.", "balloon:RED", "louka", { m: "balloon_red" }],
  ["stopy", "Stopy", "Zůstávají za tebou, když běžíš.", "trail:FLAME", "mars", { fx: "trail:FLAME" }],
  ["aury", "Aury", "Krouží kolem tebe, i když stojíš.", "aura:ORBIT", "satna", { fx: "aura:ORBIT" }],
  ["emoty", "Emoty", "Jsou zdarma. Zahraješ je v lobby a v čekárně.", null, "mars", { emo: "cheer" }],
];
const SLOTS = [["hat", "Hlava"], ["balloon", "Balónek"], ["trail", "Stopa"], ["aura", "Aura"]];
const W = { q: "", rar: "", sel: "hat:HELMET", eq: { hat: "hat:HELMET" }, emo: null, cur: "cepice", yaw: 22, vy: 0, pitch: 9, bg: null, touched: false };
const item = (id) => ITEMS.find((i) => i.id === id), owns = (it) => it.price === 0 || S.owned.has(it.id), worn = (it) => S.wearing[it.type] === it.id;
const cv = (d) => `<canvas class="m3" ${d.m ? `data-m="${d.m}"` : d.fx ? `data-fx="${d.fx}"` : `data-emo="${d.emo}"`} aria-hidden="true"></canvas>`;
export const pic = (it) => cv(it.model ? { m: it.model } : { fx: it.id });

/* ---------- karty ---------- */
const foot = (it) => worn(it) ? '<em class="ok">Máš na sobě</em>' : owns(it) ? "<em>Tvoje</em>" : it.id === "hat:PET_PIGEON" ? "<em>Od bezdomovce</em>" : it.price < 0 ? "<em>Z adventního kalendáře</em>" : coin(it.price);
const card = (it) => `<button class="wc" style="--rc:${RAR[it.r][1]}" data-wd="item" data-v="${it.id}"><span class="wc-r">${RAR[it.r][0]}</span><span class="wc-art">${pic(it)}</span><b>${esc(it.n)}</b><span class="wc-foot">${foot(it)}</span></button>`;
const ecard = ([id, n]) => `<button class="wc emote" style="--rc:#9c4a2c" data-wd="emote" data-v="${id}"><span class="wc-art">${cv({ emo: id })}</span><b>${esc(n)}</b><span class="wc-foot"><code>/emote ${id}</code></span></button>`;
function renderGrid() {
  const q = W.q.toLowerCase(); let any = 0;
  $("wdGrid").innerHTML = SEC.map(([id, n, t]) => {
    const L = id === "emoty" ? (W.rar ? [] : EMOTES.filter((e) => !q || e[1].toLowerCase().includes(q) || e[0].includes(q)).map(ecard)) : ITEMS.filter((i) => i.sec === id && (!q || i.n.toLowerCase().includes(q)) && (!W.rar || (W.rar === "m" ? owns(i) : i.r === W.rar))).sort((a, b) => (a.price < 0) - (b.price < 0) || a.price - b.price).map(card);
    any += L.length; return L.length ? `<section class="wsec" id="w-${id}" data-sec="${id}"><header><h3>${n}</h3><p>${t}</p></header><div class="wd-grid">${L.join("")}</div></section>` : "";
  }).join("") + (any ? "" : `<div class="empty">${W.rar === "m" ? "Zatím tu nic nemáš." : "Tohle v šatníku není. Zkus jiné slovo."}</div>`);
  live($("wdGrid")); sync(); spy();
}
/** jen přepíše stav karet (co mám, co zkouším), obrázky běží dál */
function sync() {
  document.querySelectorAll("#wdGrid .wc").forEach((c) => { const v = c.dataset.v; if (c.dataset.wd === "emote") { c.classList.toggle("sel", W.emo === v); return; } const it = item(v), f = foot(it), e = c.querySelector(".wc-foot"); c.classList.toggle("sel", W.eq[it.type] === v && (W.sel === v || it.type !== "hat")); if (e._h !== f) { e.innerHTML = f; e._h = f; } });
  const n = ITEMS.filter(owns).length; $("wdOwn").textContent = S.user ? `Máš ${n} z ${ITEMS.length} věcí` : `${ITEMS.length} věcí a ${EMOTES.length} emotů`; $("wdOwnBar").style.width = (S.user ? n / ITEMS.length * 100 : 0) + "%"; $("wdOwnBar").parentElement.hidden = !S.user;
  const mine = document.querySelector('#wdRar [data-v="m"]'); if (mine) mine.hidden = !S.user;
}
function renderPanel() {
  const it = item(W.sel), st = can(); $("wdOutfit").textContent = S.user || "Zkoušíš na Steveovi"; let a = "";
  if (W.emo) { const e = EMOTES.find((x) => x[0] === W.emo); a = `<div class="wd-sel"><b>${esc(e[1])}</b><small>Ve hře napiš <code>/emote ${W.emo}</code></small></div><button class="gbtn" data-wd="again">Zahrát</button>`; }
  else if (it) {
    const own = owns(it), on = worn(it), r = RAR[it.r];
    a = `<div class="wd-sel"><b>${esc(it.n)}</b><small style="--rc:${r[1]}">${r[0]}</small></div>` + (own && st === "ok" ? `<button class="gbtn${on ? " ghost" : ""}" data-wd="wear">${on ? "Sundat ve hře" : "Nasadit ve hře"}</button>` : own ? "<small>Tuhle věc má každý zdarma.</small>"
      : it.price < 0 ? `<small>${it.id === "hat:PET_PIGEON" ? "Dá ti ho bezdomovec v lobby za 5 mincí." : "Jen z adventního kalendáře."}</small>` : `<button class="gbtn${W.sure === it.id ? " sure" : ""}" data-wd="buy">${W.sure === it.id ? "Opravdu koupit?" : `Koupit za ${coin(it.price)}`}</button>`);
  }
  $("wdAct").innerHTML = a;
  $("wdEq").innerHTML = SLOTS.map(([t, n]) => { const x = W.eq[t] && item(W.eq[t]); return `<button class="slot${x ? " full" : ""}" data-wd="off" data-v="${t}" ${x ? "" : "disabled"} title="${x ? "Sundat z náhledu" : ""}">${x ? pic(x) : ""}<span>${n}</span></button>`; }).join("");
  live($("wdEq"));
}

/* ---------- velký náhled ---------- */
const main = scene(); let drag = null, goal = null, faceName = null;
const hint = () => SEC.find((s) => s[0] === W.cur)?.[3];
function look() {
  const h = !W.q && hint(), t = h && item(h).type, e = W.eq, get = (k) => { const id = e[k] && !(k === "hat" && t === "hat" && e.hat === "hat:HELMET") ? e[k] : k === t ? h : e[k]; return id && item(id); };
  const hat = get("hat"), b = get("balloon"), tr = e.trail || (t === "trail" ? h : null), au = e.aura || (t === "aura" ? h : null);
  return { hat: hat?.model, balloon: b?.model, trail: W.cur === "aury" || W.cur === "emoty" ? null : tr?.slice(6), aura: W.cur === "stopy" || W.cur === "emoty" ? null : au?.slice(5) };
}
function frame(now) {
  const c = $("stageCv"), z = fitCanvas(c, 2); if (!z) return; const dt = Math.min(.05, now - (frame.l || now)); frame.l = now;
  if (goal != null && !drag) { W.yaw += (goal - W.yaw) * Math.min(1, dt * 6); if (Math.abs(goal - W.yaw) < .3) goal = null; } else if (!drag) { W.yaw += W.vy * dt; W.vy *= Math.exp(-dt * 3); }
  const L = look(); if (drawScene(c.getContext("2d"), z[0], z[1], z[2], { ...L, yaw: W.yaw, pitch: W.pitch, emote: W.emo || (W.cur === "emoty" ? "cheer" : null), loop: W.cur === "emoty" && !W.emo, fit: W.emo || W.cur === "emoty" ? 56 : innerWidth < 860 && !L.balloon ? 46 : 0, round: z[0] / z[1] > 1.2 ? 1.3 : 1 }, main, now)) c.classList.add("on");
}
function section(id) {
  if (W.cur === id) return; W.cur = id; main.bump = 1; W.touched || turn(id === "stopy" ? 40 : id === "balonky" ? -14 : 22); if (id !== "emoty" && W.emo) { W.emo = null; main.emote = null; renderPanel(); sync(); }
  document.querySelectorAll("#wdSide .wt").forEach((b) => { const on = b.dataset.v === id; b.classList.toggle("on", on); if (on) { const p = b.parentElement; p.scrollTo({ left: b.offsetLeft - p.clientWidth / 2 + b.offsetWidth / 2, behavior: calm ? "instant" : "smooth" }); } });
  if (!W.bg) $("stage").dataset.bg = SEC.find((s) => s[0] === id)[4];
}
const turn = (a) => { goal = a; };
const under = () => parseFloat(getComputedStyle($("wdSide")).top) + $("wdSide").offsetHeight;
/** která sekce je zrovna na obrazovce */
function spy() {
  if (document.body.dataset.page !== "kosmetika") return; const line = Math.max(under() + 70, innerWidth < 860 ? 0 : innerHeight * .4); let cur = null;
  for (const s of document.querySelectorAll("#wdGrid .wsec")) if (!cur || s.getBoundingClientRect().top < line) cur = s; if (cur) section(cur.dataset.sec);
}

export function startWardrobe() {
  $("wdSide").innerHTML = SEC.map(([id, n, , , , ic]) => `<button class="wt${id === W.cur ? " on" : ""}" data-wd="tab" data-v="${id}">${cv(ic)}<span>${n}</span></button>`).join(""); live($("wdSide"));
  $("wdRar").innerHTML = [["", "Vše"], ["m", "Moje", "#e0a845"], ...Object.entries(RAR).map(([k, v]) => [k, ...v])].map(([k, n, c]) => `<button class="${k ? "" : "on"}" data-wd="rar" data-v="${k}">${c ? `<i style="background:${c}"></i>` : ""}${n}</button>`).join("");
  let sent = "";
  onAccount.push(() => {
    if (faceName !== S.user) { faceName = S.user; const n = S.user; if (n) skinOf(n, (c) => { if (S.user === n) setSkin(c); }); else setSkin(null); }
    const k = JSON.stringify([S.user, S.wearing]); if (k !== sent) { sent = k; if (S.user && !S.demo) W.eq = Object.fromEntries(Object.entries(S.wearing).filter(([, v]) => item(v))); }
    renderPanel(); sync();
  });
  renderGrid(); renderPanel(); onFrame($("stageCv"), frame);
  addEventListener("scroll", spy, { passive: true }); addEventListener("hashchange", () => setTimeout(spy, 60));
  $("wdSearch").addEventListener("input", (e) => { W.q = e.target.value.trim(); renderGrid(); });
  const st = $("stage"), end = () => { if (drag) W.vy = Math.max(-500, Math.min(500, drag.v)); drag = null; st.classList.remove("drag"); };
  st.addEventListener("pointerdown", (e) => { if (e.target.closest("button")) return; drag = { x: e.clientX, y: e.clientY, a: W.yaw, p: W.pitch, v: 0, t: performance.now(), lx: e.clientX }; goal = null; W.touched = true; st.setPointerCapture(e.pointerId); st.classList.add("drag"); });
  st.addEventListener("pointermove", (e) => { if (!drag) return; const n = performance.now(), dt = Math.max(8, n - drag.t); drag.v = drag.v * .6 + (e.clientX - drag.lx) * .7 / dt * 1000 * .4; drag.lx = e.clientX; drag.t = n; W.yaw = drag.a + (e.clientX - drag.x) * .7; if (e.pointerType === "mouse") W.pitch = Math.max(-12, Math.min(55, drag.p + (e.clientY - drag.y) * .3)); });
  st.addEventListener("pointerup", end); st.addEventListener("pointercancel", end);
  let sureT = 0;
  $("kosmetika").addEventListener("click", async (e) => {
    const b = e.target.closest("[data-wd]"); if (!b) return; const a = b.dataset.wd, v = b.dataset.v, it = item(W.sel);
    if (a === "tab") { const s = $("w-" + v); if (s) scrollTo({ top: s.getBoundingClientRect().top + scrollY - under() + 10, behavior: calm ? "instant" : "smooth" }); }
    else if (a === "rar") { W.rar = v; b.parentElement.querySelectorAll("button").forEach((x) => x.classList.toggle("on", x === b)); renderGrid(); }
    else if (a === "item") { const x = item(v); if (W.sel === v && !W.emo && W.eq[x.type] === v) delete W.eq[x.type]; else { W.eq[x.type] = v; main.bump = 1; } W.sel = v; W.sure = null; W.emo = null; main.emote = null; renderPanel(); sync(); }
    else if (a === "off") { delete W.eq[v]; renderPanel(); sync(); }
    else if (a === "wear") { if (S.demo) { if (worn(it)) delete S.wearing[it.type]; else S.wearing[it.type] = it.id; } else if (!await act("wear", it.id)) return; toast(worn(it) ? "Máš to na sobě i ve hře" : "Sundáno"); renderPanel(); sync(); }
    else if (a === "buy") {
      if (can() !== "ok") { act("buy", it.id, it); return; }
      clearTimeout(sureT); if (W.sure !== it.id) { W.sure = it.id; renderPanel(); sureT = setTimeout(() => { W.sure = null; renderPanel(); }, 3500); return; }
      W.sure = null; if (await act("buy", it.id, it)) { toast("Koupeno: " + it.n); main.emote = null; W.emo = null; main.bump = 1; } renderPanel(); sync();
    }
    else if (a === "emote" || a === "again") { W.emo = a === "again" ? W.emo : v; main.emote = null; main.play = true; main.fx = []; renderPanel(); sync(); }
    else if (a === "front" || a === "back") { W.touched = true; turn(a === "front" ? 22 : 202); }
    else if (a === "spin") { W.touched = true; W.vy = 0; turn(W.yaw + 360); }
    else if (a === "bg") { W.bg = v; st.dataset.bg = v; document.querySelectorAll(".wd-bgs button").forEach((x) => x.classList.toggle("on", x === b)); }
  });
}
