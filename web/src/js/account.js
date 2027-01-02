// Účet, obchod za Mars Coiny a přátelé. Na živém webu jde všechno přes plugin (/api/login, /api/account), v ukázce (cfg.demo) jen v prohlížeči.
import { $, esc, pixelHead } from "./util.js";
import { toast } from "./fx.js";
import { RANK_IMG } from "./ranks.js";
import { showError } from "./errors.js";

// Stejné jako na serveru: klíče z /obchod (Coins.java), obsah beden a šance z config.yml, ranky se za Mars Coiny nekupují.
export const KEYS = [
  { id: "common", name: "Obyčejná bedna", price: 300, c: "#2b93a8", loot: [["space_ration", "8× Vesmírná porce", 30], ["moon_rock", "4× Měsíční kámen", 25], ["meteor_grenade", "3× Meteoritový granát", 20], ["", "16× Lahvička zkušeností", 15], ["star_shard", "Hvězdný úlomek", 8], ["", "Klíč ke vzácné bedně", 2]] },
  { id: "rare", name: "Vzácná bedna", price: 800, c: "#8a3fc4", loot: [["jetpack", "Jetpack", 25], ["gravity_boots", "Gravitační boty", 20], ["oxygen_helmet", "Kyslíková helma", 20], ["star_shard", "3× Hvězdný úlomek", 20], ["", "3× Diamant", 10], ["", "Klíč k legendární bedně", 5]] },
  { id: "legendary", name: "Legendární bedna", price: 2000, c: "#c98a1e", loot: [["laser_pistol", "Laserová pistole", 30], ["plasma_sword", "Plazmový meč", 30], ["star_shard", "10× Hvězdný úlomek", 25], ["", "Netheritový ingot", 10], ["", "Elytra", 5]] },
];
const RANKS = [
  { id: "vip", c: "#2f8a45", npc: "rocket", t: ["Zelený odznak VIP u jména", "Létání v lobby přes /fly", "10 zpráv pro AdrrexAI týdně místo 3"] },
  { id: "mvp", c: "#a83a86", npc: "knight", t: ["Odznak MVP u jména", "Létání v lobby přes /fly", "10 zpráv pro AdrrexAI týdně místo 3", "V seznamu hráčů stojíš nad VIP"] },
];
export const coin = (n) => `${Number(n).toLocaleString("cs-CZ")}<i class="coin" title="Mars Coin"></i>`;

export const S = { user: null, me: null, coins: 0, on: true, link: false, demo: false, owned: new Set(), wearing: {}, friends: [], requests: [] };
let CFG = {}, token = null, nick = "";
const store = (k, v) => { try { if (v === undefined) return localStorage.getItem(k); v == null ? localStorage.removeItem(k) : localStorage.setItem(k, v); } catch { /* bez úložiště */ } return null; };
const NICK = /^[A-Za-z0-9_]{3,16}$/;

/* ---------- spojení s pluginem ---------- */
/** co jde právě dělat: "ok", "off" (web není spojený se serverem), "login", "join" (hráč není ve hře) */
export const can = () => S.demo ? (S.user ? "ok" : "login") : !S.link ? "off" : !S.user ? "login" : !S.on ? "join" : "ok";
async function call(path, body) {
  let r; try { r = await fetch((CFG.apiBase || "") + path, body ? { method: "POST", body: JSON.stringify(body) } : { cache: "no-store" }); } catch { throw new Error("Server teď neodpovídá. Zkus to za chvíli."); }
  let j = null; try { j = await r.json(); } catch { throw new Error("Server teď neodpovídá. Zkus to za chvíli."); }
  if (r.status === 401 && token && path !== "/api/login") { setTimeout(() => showError("relace"), 0); token = null; store("ss_web_token", null); S.user = null; all(); }
  if (!r.ok) throw Object.assign(new Error(j.error || "Tohle se nepovedlo."), { status: r.status }); return j;
}
/** volání pluginu za přihlášeného hráče (další části webu, třeba nábor) */
export const request = (path, body) => body ? call(path, { token, ...body }) : call(path + "?token=" + encodeURIComponent(token));
function take(j) { S.user = j.name; S.me = j.me || S.me; S.coins = j.coins ?? 0; S.on = j.online; S.friends = j.friends || []; S.requests = j.requests || []; if (j.owned) S.owned = new Set(j.owned); if (j.wearing) S.wearing = j.wearing; all(); }
/** pošle akci na server; vrátí true, když vyšla (chybu ukáže sama) */
export async function act(op, id, it) {
  const pay = op === "key" || op === "buy";
  const st = can(); if (st === "login") { open(); return false; }
  if (st === "off") { showError("server"); return false; } if (st === "join") { showError("hra"); return false; }
  if (pay && it && S.coins < it.price) { showError("platba", { msg: `Stojí ${it.price}, máš ${S.coins}. Chybí ti ${it.price - S.coins}.`, coins: true }); return false; }
  if (S.demo) return demoAct(op, id, it);
  try { take(await call("/api/account", { token, op, id })); return true; } catch (e) { if (e.status === 401) return false; if (pay) showError("platba", { msg: e.message, unsure: !e.status }); else toast(e.message); return false; }
}
function demoAct(op, id, it) {
  if (op === "daily") { S.coins += 115; S.me = { ...S.me, dailyReady: false, streak: S.me.streak + 1 }; }
  else if (op === "key") S.coins -= it.price;
  else if (op === "buy") { S.coins -= it.price; S.owned.add(id); S.wearing[id.split(":")[0]] = id; }
  else if (op === "friend-add") S.requests.includes(id) || S.friends.push({ name: id, on: false, play: "", wait: true });
  else if (op === "friend-accept") { S.requests = S.requests.filter((x) => x !== id); S.friends.push({ name: id, on: true, play: "Lobby" }); }
  else if (op === "friend-deny") S.requests = S.requests.filter((x) => x !== id);
  else if (op === "friend-remove") S.friends = S.friends.filter((x) => x.name !== id);
  all(); return true;
}
let linkT = null;
export function setLink(v) { if (S.demo || S.link === v) return; S.link = CFG.linked = v; all(); if (v && token) refresh(); clearInterval(linkT); if (v) linkT = setInterval(() => { if (token && !document.hidden && document.body.dataset.page !== "home") refresh(); }, 10000); }
async function refresh() { try { take(await call("/api/account?token=" + encodeURIComponent(token))); } catch { /* chvíli bez spojení */ } }

/* ---------- přihlášení ---------- */
export const open = () => { const off = !S.demo && !S.link; $("lgOff").hidden = !off; $("lgOn").hidden = off; $("lgHint").textContent = ""; $("login").classList.add("on"); if (!off) setTimeout(() => $("lgN").focus(), 50); };
const close = () => $("login").classList.remove("on");

function note() {
  const s = can(), T = { off: ["Web teď není spojený se serverem", "Prohlížet a zkoušet můžeš všechno. Koupit to jde přímo ve hře:"], login: ["Přihlas se a kupuj rovnou odsud", "Věci přijdou tvojí postavě ve hře."], join: ["Připoj se na server", "Nakupovat a oblékat se jde, jen když jsi zrovna ve hře."] }[s];
  document.querySelectorAll("[data-note]").forEach((n) => { n.hidden = !T || (s === "login" && n.dataset.note === "/pritel"); if (n.hidden) return; n.innerHTML = `<img src="img/npc-redstone.webp" alt=""><div><b>${T[0]}</b><p>${T[1]}${s === "off" ? ` <code>${n.dataset.note}</code>` : ""}</p></div>${s === "login" ? '<button class="gbtn" data-action="account">Přihlásit se</button>' : s === "off" ? '<button class="gbtn" data-action="copy-ip">Kopírovat IP</button>' : ""}`; });
}
function renderAcc() {
  const b = $("accBtn"), c = $("coins");
  if (S.user) { b.innerHTML = `<img class="av head" src="${pixelHead(S.user)}" alt=""><span>${esc(S.user)}</span>`; b.setAttribute("aria-label", S.user); c.hidden = false; c.innerHTML = coin(S.coins); }
  else { b.textContent = "Přihlásit"; b.removeAttribute("aria-label"); c.hidden = true; }
  $("navPanel").hidden = !S.user; $("shopBal").hidden = !S.user; $("balance").innerHTML = coin(S.coins);
  $("frLocked").hidden = !!S.user; $("frBox").hidden = !S.user;
}

const ranks = () => RANKS.map((r) => `<article class="rankp" style="--c:${r.c}"><img class="npc" src="img/npc-${r.npc}.webp" alt=""><div><img class="rkbig" src="${RANK_IMG[r.id]}" alt="${r.id.toUpperCase()}"><ul>${r.t.map((x) => `<li>${x}</li>`).join("")}</ul></div></article>`).join("");

function renderFriends() {
  $("frReq").innerHTML = S.requests.map((n) => `<div class="req"><img class="head" src="${pixelHead(n)}" alt=""><span><b>${esc(n)}</b> si tě chce přidat</span>
    <button class="gbtn sm" data-action="friend-accept" data-id="${esc(n)}">Přijmout</button><button class="gbtn ghost sm" data-action="friend-deny" data-id="${esc(n)}">Odmítnout</button></div>`).join("");
  const l = [...S.friends].sort((a, b) => b.on - a.on || a.name.localeCompare(b.name));
  $("frList").innerHTML = l.length ? l.map((f) => `<div class="fr${f.on ? " on" : ""}"><img class="head" src="${pixelHead(f.name)}" alt=""><div class="fi2"><b>${esc(f.name)}</b><span>${f.wait ? "Žádost odeslána" : f.on ? esc(f.play || "Online") : "Offline"}</span></div>
    <button class="rm" data-action="friend-remove" data-id="${esc(f.name)}" aria-label="Odebrat ${esc(f.name)}">×</button></div>`).join("")
    : '<div class="frnone"><img src="img/npc-fun.webp" alt=""><div><b>Zatím tu nikdo není</b><p>Napiš nahoru jméno kamaráda, který je zrovna na serveru.</p></div></div>';
}

export const onAccount = [];
export const all = () => { note(); renderAcc(); renderFriends(); onAccount.forEach((f) => f()); };

/* záložky: každá adresa (#minihry, #obchod…) = jedna stránka; některé části patří k sobě */
const WITH = { let: "survival", funkce: "minihry", onas: "home", novinky: "home", kategorie: "home", strojovna: "home" }, NAMES = { prihlaska: "Přihláška" };
// hlavní záložka = první stránka skupiny, ostatní se přepínají nahoře na stránce
const GROUPS = [[["minihry", "Minihry"], ["pvp", "PvP"], ["survival", "Survival"], ["kino", "Kino"]], [["obchod", "Obchod"], ["kosmetika", "Kosmetika"]], [["online", "Online"], ["zebricky", "Žebříčky"], ["pratele", "Přátelé"]], [["pripojit", "Jak hrát"], ["navody", "Návody"], ["nabor", "Nábor"], ["prihlaska", null]]];
let ran = false;
function route() {
  let p = decodeURIComponent(location.hash.slice(1)); const b = document.body, first = !ran; ran = true;
  if (!p && first && S.user) { history.replaceState(null, "", "#panel"); p = "panel"; }        // přihlášený začíná na svém panelu
  let el = p && p !== "top" ? document.getElementById(p) : null;
  if (p && p !== "top" && !el) { showError(p.startsWith("chyba-") ? p.slice(6) : "404"); if (b.dataset.page) return; }
  const sec = el?.closest(".panel,.engine"), page = sec ? WITH[sec.id] || sec.id : "home"; b.dataset.page = page;
  document.querySelectorAll(".panel,.engine").forEach((s) => s.classList.toggle("show", (WITH[s.id] || s.id) === page));
  const G = GROUPS.find((g) => g.some(([k]) => k === page)), tab = G ? G[0][0] : page === "home" ? "top" : page, sub = $("subnav"), cur = page === "prihlaska" ? "nabor" : page;
  document.querySelectorAll("#nlinks a").forEach((a) => { const on = a.getAttribute("href") === "#" + tab; a.classList.toggle("act", on); if (on) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current"); });
  sub.hidden = !G; b.classList.toggle("hassub", !!G); if (G) sub.innerHTML = G.filter(([, n]) => n).map(([k, n]) => `<a href="#${k}"${k === cur ? ' class="on" aria-current="page"' : ""}>${n}</a>`).join("");
  $("here").textContent = page === "home" ? "" : NAMES[page] || G?.find(([k]) => k === page)?.[1] || "Můj panel";
  scrollTo({ top: 0, behavior: "instant" }); if (el && el !== sec || el && WITH[sec?.id]) setTimeout(() => el.scrollIntoView({ behavior: "instant", block: "start" }), 60);
}

export function startAccount(cfg) {
  CFG = cfg; S.demo = !!cfg.demo;
  if (S.demo) { S.friends = [{ name: "Kuba123", on: true, play: "BedWars" }, { name: "Terka_CZ", on: true, play: "Lobby" }, { name: "MarsKing", on: false, play: "" }]; S.requests = ["PixelPavel"]; }
  else { token = store("ss_web_token"); S.user = token ? store("ss_web_name") : null; S.on = false; }
  $("shopRanks").innerHTML = ranks();
  all(); route(); addEventListener("hashchange", route);
  $("lgForm").addEventListener("submit", async (e) => {
    e.preventDefault(); const n = $("lgN"), c = $("lgC"), code = c.value.trim(); nick = n.value.trim();
    n.classList.toggle("bad", !NICK.test(nick)); c.classList.toggle("bad", !/^\d{6}$/.test(code)); if (!NICK.test(nick) || !/^\d{6}$/.test(code)) return;
    try {
      if (S.demo) take({ name: nick, coins: 2500, online: true, me: { rank: "VIP", rankColor: "#55ff55", rankTier: 1, level: 14, xp: 430, xpNeed: 750, minutes: 1840, wins: 37, kills: 212, gamesPlayed: 146, place: 6, playing: "Lobby", dailyReady: true, streak: 4, ach: 6, achAll: 13, quests: [{ name: "Odehraj 3 hry", need: 3, have: 2 }, { name: "Vyhraj 1 hru", need: 1, have: 1, done: true }, { name: "Vyřaď 5 hráčů", need: 5, have: 1 }] }, friends: S.friends, requests: S.requests });
      else { const j = await call("/api/login", { name: nick, code }); token = j.token; store("ss_web_token", token); store("ss_web_name", j.name); S.user = j.name; await refresh(); }
      c.value = ""; close(); toast("Vítej, " + S.user + "!"); location.hash = "#panel";
    } catch (er) { c.classList.add("bad"); close(); showError("prihlaseni", { msg: er.status && er.status !== 401 ? er.message : null, net: !er.status }); }
  });
  $("addFr").addEventListener("submit", async (e) => {
    e.preventDefault(); const f = $("frName"), n = f.value.trim(), bad = !NICK.test(n) || n === S.user; f.classList.toggle("bad", bad); if (bad) return;
    if (await act("friend-add", n)) { f.value = ""; toast("Žádost odeslána hráči " + n); }
  });
  document.addEventListener("click", async (e) => {
    const el = e.target.closest("[data-action]"); if (!el) return; const a = el.dataset.action, id = el.dataset.id;
    if (a === "account") { if (S.user) location.hash = "#panel"; else open(); }
    else if (a === "close-login") close();
    else if (a.startsWith("friend-")) act(a, id);
  });
  document.addEventListener("ss-logout", () => { S.user = S.me = null; token = null; store("ss_web_token", null); S.owned = new Set(); S.wearing = {}; all(); toast("Odhlášeno"); location.hash = "#top"; });
  $("login").addEventListener("click", (e) => { if (e.target === $("login")) close(); });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") close(); });
}
