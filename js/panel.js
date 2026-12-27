// Panel hráče: hned po přihlášení vidí svou postavu, level, denní odměnu, úkoly, kamarády a co má na sobě.
import { $, esc, time, pixelHead } from "./util.js";
import { S, act, coin, onAccount } from "./account.js";
import { rank, state } from "./render.js";
import { playerView } from "./player3d.js";
import { toast } from "./fx.js";

let last = "";
/** živá data ze serveru mají přednost, jinak to, co poslal účet */
const mine = () => ({ ...(S.me || {}), ...(state.data?.players?.find((p) => p.name === S.user) || {}) });
const quest = (q) => `<li class="${q.done ? "ok" : ""}"><b>${esc(q.name)}</b><em>${q.done ? "Hotovo" : `${q.have} z ${q.need}`}</em><i><u style="width:${Math.min(100, q.have / q.need * 100)}%"></u></i></li>`;
function html() {
  const m = mine(), pct = Math.min(100, (m.xp || 0) / (m.xpNeed || 1) * 100), on = S.friends.filter((f) => f.on);
  const today = m.quests ? `<div class="pday${m.dailyReady ? " ready" : ""}"><img src="img/crate_legendary.webp" alt=""><div><h3>${m.dailyReady ? "Denní odměna čeká" : "Dnešní odměnu už máš"}</h3><p>${m.streak ? `Dní v řadě: ${m.streak}` : "Vyzvedni si první."}</p></div>${m.dailyReady ? '<button class="gbtn" data-panel="daily">Vyzvednout</button>' : ""}</div><h3 class="psub">Dnešní úkoly</h3><ul class="pq">${m.quests.map(quest).join("")}</ul>`
    : '<div class="pday"><img src="img/crate_legendary.webp" alt=""><div><h3>Denní odměna a úkoly</h3><p>Ukážou se tu, když budeš připojený na serveru.</p></div><button class="gbtn" data-action="copy-ip">Kopírovat IP</button></div>';
  const tile = (href, c, art, h, p, x = "") => `<a class="bt${x}" style="--c:${c}" href="${href}"><i class="ba a-${art}" aria-hidden="true"></i><b>${h}</b><span>${p}</span></a>`;
  const nr = S.requests.length, req = nr ? `<em class="pbadge">${nr} žádost${nr > 4 ? "í" : nr > 1 ? "i" : ""}</em>` : "";
  return `<div class="phead"><div class="pfig" id="pFig"></div><div class="pid"><p class="phi">${S.on ? `Právě hraješ: ${esc(m.playing || "Online")}` : "Teď nejsi ve hře"}</p><h2>${esc(S.user)}</h2><div class="prk">${m.rank ? rank(m) : ""}</div>
    <div class="plv"><b>Level ${m.level ?? 1}</b><span>${m.xp ?? 0} z ${m.xpNeed ?? 100} XP</span><i><u style="width:${pct}%"></u></i></div>
    <button class="gbtn ghost pout" data-panel="out">Odhlásit</button></div></div>
   <nav class="bts" aria-label="Rychlé odkazy">${tile("#obchod", "#c98512", "beggar", "Obchod", `<strong>${coin(S.coins)}</strong>`, " big")}${tile("#kosmetika", "#c22f5c", "hide", "Kosmetika", "Obleč svou postavu")}${tile("#pratele", "#4a50c4", "fun", "Přátelé", req || (on.length ? "Právě hrají: " + on.length : "Přidej si kamarády"))}${tile("#minihry", "#7a35bf", "pvp", "Minihry", "Vyber si, co budeš hrát")}${tile("#survival", "#c9561d", "survival", "Survival", "Továrna, vozidla a raketa")}${tile("#zebricky", "#a8281f", "battle", "Žebříčky", m.place ? `Jsi na ${m.place}. místě` : "Kdo je nejlepší")}${tile("#online", "#1c7cbd", "arcade", "Online", "Kdo zrovna hraje")}</nav>
   <div class="pcols"><section>${today}</section><section><h3 class="psub">Kamarádi</h3>${on.length ? `<ul class="pfr">${on.slice(0, 5).map((f) => `<li><img class="head" src="${pixelHead(f.name)}" alt=""><b>${esc(f.name)}</b><span>${esc(f.play || "Online")}</span></li>`).join("")}</ul>` : "<p>Zrovna nikdo z kamarádů nehraje.</p>"}</section></div>
   <dl class="gauges pstat"><div><dt>výher</dt><dd>${m.wins ?? 0}</dd></div><div><dt>zabití</dt><dd>${m.kills ?? 0}</dd></div><div><dt>odehraných her</dt><dd>${m.gamesPlayed ?? 0}</dd></div><div><dt>ve hře</dt><dd>${time(m.minutes)}</dd></div>${m.achAll ? `<div><dt>úspěchů z ${m.achAll}</dt><dd>${m.ach}</dd></div>` : ""}</dl>`;
}
export function renderPanel() {
  if (document.body.dataset.page !== "panel") return; const box = $("pBox"), gate = $("pGate"); gate.hidden = !!S.user; box.hidden = !S.user; if (!S.user) { last = ""; return; }
  const h = html(); if (h !== last) { last = h; const v = box.querySelector("canvas"); v?.remove(); box.innerHTML = h; }
  const f = $("pFig"); if (f && !f.firstChild && !$("modal").classList.contains("on")) { const v = playerView(S.user); if (v) f.append(v); else f.innerHTML = `<img class="head" src="${pixelHead(S.user)}" alt="">`; }
}
export function startPanel() {
  onAccount.push(renderPanel); addEventListener("hashchange", () => setTimeout(renderPanel, 0)); setInterval(renderPanel, 1500); renderPanel();
  $("panel").addEventListener("click", async (e) => { const a = e.target.closest("[data-panel]")?.dataset.panel; if (a === "daily" && await act("daily")) toast("Denní odměna vyzvednuta"); if (a === "out") document.dispatchEvent(new CustomEvent("ss-logout")); });
}
