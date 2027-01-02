import { $ } from "./util.js";
import { loadConfig } from "./config.js";
import { startLive } from "./live.js";
import { startDemo } from "./demo.js";
import { startAccount, setLink, open } from "./account.js";
import { startWardrobe } from "./wardrobe.js";
import { startShop } from "./shop.js";
import { startTutor } from "./tutor.js";
import { startNabor } from "./nabor.js";
import { startKino } from "./kino.js";
import { startErrors } from "./errors.js";
import { startGlass } from "./glass.js";
import { startLang } from "./i18n.js";
import { startHero } from "./hero.js";
import { startDrive } from "./drive.js";
import { startFilm } from "./film.js";
import { startLaunch } from "./launch.js";
import { startSky } from "./sky.js";
import { startPanel } from "./panel.js";
import { setSkinSource } from "./player3d.js";
import { startLobbyMap } from "./lobbymap.js";
import { state, renderPlayers, renderTop, renderStats, renderPill, showModal, closeModal, watchTop } from "./render.js";
import { startReveal, toast } from "./fx.js";
import { startGames } from "./games.js";
import { startPvp } from "./pvp.js";
import { startMusic } from "./music.js";
import { startJoin } from "./join.js";
import { startMotion } from "./motion.js";

const cfg = await loadConfig();
$("y").textContent = new Date().getFullYear();
if (cfg.serverIp) $("ip").textContent = cfg.serverIp;
if (cfg.discord) { const a = $("discord"); a.href = cfg.discord; a.hidden = false; }
startGames(); startPvp(); startMusic(); startJoin(); startKino(); startReveal(); setSkinSource(cfg); watchTop(); startHero($("hero3d"), $("heroTip")); startLaunch();
const drive = startDrive();

let mode = "offline";
const lmap = startLobbyMap(cfg);
const live = {
  onData(d) { setLink(!cfg.demo && !d.basic && !!d.players); lmap.update(d); drive.tps(d?.tps); state.data = d; renderStats(); renderPlayers(); renderTop(); renderPill(mode); },
  onState(m) {
    if (m === "offline") state.data = null;
    const changed = m !== mode; mode = m;
    if (changed || !state.data) { renderPill(m); if (m === "offline") { drive.tps(null); setLink(false); } if (!state.data) { renderStats(); renderPlayers(); renderTop(); } }
  },
};
// web na GitHubu: adresu serveru (Cloudflare tunel …trycloudflare.com) zveřejňuje plugin přes ntfy.sh
async function ok(base, ms = 4000) {
  try { const c = new AbortController(); const t = setTimeout(() => c.abort(), ms);
    const r = await fetch(base + "/api/status", { cache: "no-store", signal: c.signal }); clearTimeout(t); return r.ok; } catch { return false; }
}
/** najde server: 1) stálá adresa MineKeep (port 2053), 2) nejnovější fungující tunel z ntfy */
async function findTunnel() {
  if (location.port === "2053" || location.port === "8123" || /trycloudflare\.com$/.test(location.hostname)) return;
  if (cfg.stableApi && await ok(cfg.stableApi)) { cfg.apiBase = cfg.stableApi; document.querySelector(".livebar")?.remove(); return; }
  if (!cfg.tunnelTopic) return;
  try {
    const txt = await (await fetch(`https://ntfy.sh/${cfg.tunnelTopic}/json?poll=1&since=12h`, { cache: "no-store" })).text();
    const urls = txt.trim().split("\n").filter(Boolean).map((l) => { try { return JSON.parse(l).message; } catch { return null; } }).filter((u) => u && /trycloudflare/.test(u)).reverse();
    for (const u of urls.slice(0, 4)) if (await ok(u, 3500)) { cfg.apiBase = u; document.querySelector(".livebar")?.remove(); return; }
  } catch {}
}
if (cfg.demo) { mode = "live"; startDemo((d) => live.onData(d)); } else findTunnel().then(() => startLive(cfg, live));
startErrors(open); startAccount(cfg); startSky($("sky")); startPanel(); startWardrobe(); startShop(); startTutor(); startNabor(); startLang(); startGlass(); startFilm(); startMotion();

document.addEventListener("click", (e) => {
  const a = e.target.closest("[data-action]")?.dataset.action;
  if (a === "menu") return $("nav").classList.toggle("open");
  if (e.target.closest("#nlinks a")) $("nav").classList.remove("open");
  if (a === "copy-ip") { const done = () => toast(); try { navigator.clipboard.writeText($("ip").textContent).then(done, done); } catch { done(); } return; }
  if (a === "close" || e.target === $("modal")) return closeModal();
  const pl = e.target.closest(".pl[data-name]");
  if (pl) return showModal(state.data?.players.find((p) => p.name === pl.dataset.name));
  const top = e.target.closest("[data-top]");
  if (top) return showModal(state.data?.top?.[state.tab]?.[+top.dataset.top]);
});
$("tabs").addEventListener("click", (e) => {
  const b = e.target.closest("button"); if (!b) return;
  state.tab = b.dataset.k;
  document.querySelectorAll("#tabs button").forEach((x) => x.classList.toggle("act", x === b));
  renderTop();
});
document.addEventListener("keydown", (e) => { if (e.key === "Escape") closeModal(); });
