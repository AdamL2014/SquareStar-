// Nábor: přihláška na rank ve čtyřech krocích. Vpravo se podle ní rovnou vyplňuje průkazka.
// Podmínky a otázky se mění jen tady; nejmenší počty (min) musí sedět s Nabor.java v pluginu, server je kontroluje znovu.
import { $, esc } from "./util.js";
import { S, can, onAccount, open, request } from "./account.js";
import { RANK_IMG } from "./ranks.js";
import { toast } from "./fx.js";
import { showError } from "./errors.js";
import { scene, drawScene, fitCanvas, onFrame } from "./wear3d.js";
import { calm } from "./voxel.js";

const T = (k, l, o = {}) => ({ k, l, t: "text", max: 120, ...o }), A = (k, l, min = 40, h = "") => ({ k, l, t: "area", min, max: 700, h }), P = (k, l, o, x = {}) => ({ k, l, t: "pick", o, ...x }), M = (k, l, o) => ({ k, l, t: "multi", o });
const U = (k, l, hosts, ph, x = {}) => ({ k, l, t: "url", hosts, ph, max: 200, ...x });
const WEEK = ["Pondělí", "Úterý", "Středa", "Čtvrtek", "Pátek", "Sobota", "Neděle"];
const FAN = ["Odznak u jména", "Létání v lobby přes /fly", "10 zpráv pro AdrrexAI týdně místo 3, na úrovni II 20 a na III 30"];
const about = (what) => [P("cetnost", `Jak často ${what}?`, ["Skoro každý den", "Několikrát týdně", "Jednou týdně", "Méně často"]), M("temata", "O čem tvoje tvorba je?", ["Minecraft", "Jiné hry", "Shorts a vtipy", "Stavění", "Povídání", "Něco jiného"])];
const idea = (what) => A("napad", `Jaké první ${what} o SquareStaru bys udělal nebo udělala?`, 60, "Stačí pár vět. Co by v něm bylo a proč by na to lidi koukali?");
const own = "Účet je opravdu můj a dám do jeho popisu ověřovací kód", nice = "Tvorba je v pohodě i pro mladší hráče (bez nadávek a urážení)", num = "Sledující jsou skuteční, žádní koupení", keep = "O serveru udělám aspoň jednu věc měsíčně";
/* sk = skupina, c = barva, min = nejmenší počet, cond = podmínky, get = co za to, q = otázky, w = jak se chová postava */
export const RANKS = {
  YOUTUBER: { sk: "tvurci", n: "YouTuber", c: "#c4302b", min: 250, unit: "odběratelů", cond: ["Aspoň 5 videí na kanálu a poslední není starší než měsíc", nice, num, keep, own], get: FAN, w: { emote: "hi", bg: "satna" },
    q: [U("kanal", "Odkaz na kanál", "youtube\\.com|youtu\\.be", "https://youtube.com/@tvujkanal"), ...about("vydáváš videa"), U("ukazka", "Tvoje nejlepší video", "youtube\\.com|youtu\\.be", "https://youtu.be/…"), idea("video")] },
  TIKTOKER: { sk: "tvurci", n: "TikToker", c: "#1f8f95", min: 500, unit: "sledujících", cond: ["Aspoň 10 videí a poslední není starší než měsíc", nice, num, keep, own], get: FAN, w: { emote: "dance", bg: "mars" },
    q: [U("kanal", "Odkaz na profil", "tiktok\\.com", "https://tiktok.com/@tvujprofil"), ...about("přidáváš videa"), U("ukazka", "Tvoje nejlepší video", "tiktok\\.com", "https://tiktok.com/@…/video/…"), idea("video")] },
  TWITCH: { sk: "tvurci", n: "Twitch", c: "#7b3fc9", min: 50, unit: "sledujících", cond: ["Streamuju aspoň dvakrát za měsíc", "Na streamu hlídám chat, ať se tam nenadává", num, "Na SquareStaru budu streamovat aspoň jednou měsíčně", own], get: FAN, w: { emote: "cheer", bg: "satna" },
    q: [U("kanal", "Odkaz na kanál", "twitch\\.tv", "https://twitch.tv/tvujkanal"), M("dny", "Kdy obvykle streamuješ?", WEEK), P("divaci", "Kolik lidí průměrně kouká?", ["1 až 5", "6 až 15", "16 až 50", "Víc než 50"]), idea("vysílání")] },
  KICK: { sk: "tvurci", n: "Kick", c: "#3b9a2c", min: 50, unit: "sledujících", cond: ["Streamuju aspoň dvakrát za měsíc", "Na streamu hlídám chat, ať se tam nenadává", num, "Na SquareStaru budu streamovat aspoň jednou měsíčně", own], get: FAN, w: { emote: "rocket", bg: "louka" },
    q: [U("kanal", "Odkaz na kanál", "kick\\.com", "https://kick.com/tvujkanal"), M("dny", "Kdy obvykle streamuješ?", WEEK), P("divaci", "Kolik lidí průměrně kouká?", ["1 až 5", "6 až 15", "16 až 50", "Víc než 50"]), idea("vysílání")] },
  STREAMER: { sk: "tvurci", n: "Streamer", c: "#8a3a9c", min: 50, unit: "sledujících", hint: "Pro toho, kdo streamuje na víc místech nebo jinde než na Twitchi a Kicku.", cond: ["Streamuju aspoň dvakrát za měsíc", "Na streamu hlídám chat, ať se tam nenadává", num, "Na SquareStaru budu streamovat aspoň jednou měsíčně", own], get: FAN, w: { emote: "clap", bg: "mars" },
    q: [U("kanal", "Odkaz na hlavní kanál", "", "https://…"), M("kde", "Kde všude streamuješ?", ["YouTube", "Twitch", "Kick", "TikTok", "VidRift", "Jinde"]), M("dny", "Kdy obvykle streamuješ?", WEEK), idea("vysílání")] },
  INSTAGRAMER: { sk: "tvurci", n: "Instagram", c: "#b83a7a", min: 300, unit: "sledujících", img: "instagram", cond: ["Profil je veřejný", "Aspoň 9 příspěvků a poslední není starší než měsíc", nice, num, own], get: FAN, w: { emote: "love", bg: "louka" },
    q: [U("kanal", "Odkaz na profil", "instagram\\.com", "https://instagram.com/tvujprofil"), ...about("přidáváš příspěvky"), idea("reels")] },
  WHATSAPPER: { sk: "tvurci", n: "WhatsApp", c: "#2c8a4e", min: 100, unit: "sledujících kanálu", cond: ["Mám veřejný kanál, ne soukromou skupinu", "Nikomu neposílám nevyžádané zprávy ani reklamu", nice, num, own], get: FAN, w: { emote: "hi", bg: "louka" },
    q: [U("kanal", "Odkaz na kanál", "whatsapp\\.com", "https://whatsapp.com/channel/…"), P("cetnost", "Jak často tam něco píšeš?", ["Skoro každý den", "Několikrát týdně", "Jednou týdně", "Méně často"]), A("napad", "Co bys o SquareStaru psal nebo psala?", 60)] },
  VIDRIFTER: { sk: "tvurci", n: "VidRifter", c: "#2473a8", min: 3, unit: "vlastních videí", cond: ["Videa jsou moje, ne stažená odjinud", nice, "Aspoň jedno video bude ze SquareStaru", own], get: [...FAN, "Tvoje video se může hrát v lobby kině"], w: { emote: "fly", bg: "mars" },
    q: [U("kanal", "Odkaz na profil na VidRiftu", "", "https://…"), ...about("vydáváš videa"), idea("video")] },
  HELPER: { sk: "tym", n: "Helper", c: "#2f8a45", min: 0, hours: 10, cond: ["Mám na serveru odehráno aspoň 10 hodin", "Za poslední měsíc jsem nedostal ban ani ztlumení", "Umím zůstat v klidu, i když na mě někdo křičí", "Nebudu si o rank říkat pořád dokola"], get: ["Zelený odznak u jména", "AdrrexAI bez limitu zpráv", "Pomáháš nováčkům a patříš do týmu", "Z Helpera se dá postoupit na Moderátora"], w: { hat: "oxygen_helmet", emote: "hi", bg: "satna" },
    q: [M("dny", "Kdy míváš čas?", WEEK), P("cas", "Kolik času denně na serveru trávíš?", ["Do půl hodiny", "Kolem hodiny", "Dvě hodiny a víc"]), A("novacek", "Nový hráč píše do chatu: „Nevím, co tu mám dělat.“ Co mu odpovíš?", 50), A("nadavky", "Dva hráči si v chatu nadávají. Co uděláš jako první a co potom?", 60), A("proc", "Proč zrovna ty?", 50)] },
  MODERATOR: { sk: "tym", n: "Moderátor", c: "#a8791c", min: 0, hours: 40, cond: ["Teď jsem na SquareStaru Helper, nebo jsem moderoval jinde", "Mám odehráno aspoň 40 hodin", "Znám pravidla serveru (/pravidla)", "Kamarádům neměřím jinak než ostatním", "Trest vždycky umím vysvětlit"], get: ["Žlutý odznak u jména", "Létání v lobby a AdrrexAI bez limitu", "Řešíš nahlášení a trestáš podvodníky", "Máš slovo v tom, jak se server vede"], w: { emote: "bow", bg: "satna" },
    q: [M("dny", "Kdy míváš čas?", WEEK), A("hacky", "Hráč skáče podezřele vysoko, ale důkaz nemáš. Co uděláš?", 70), A("kamarad", "Tvůj kamarád poruší pravidla a prosí tě, ať to necháš být. Co mu řekneš?", 60), A("omyl", "Zabanoval jsi někoho omylem. Jak to napravíš?", 50), A("zkusenosti", "Kde a jak dlouho už jsi moderoval?", 30)] },
  BUILDER: { sk: "tym", n: "Stavitel", c: "#b0641f", min: 0, cond: ["Ukážu aspoň 3 vlastní stavby", "Stavby jsou moje, ne stažené ani zkopírované", "Umím se držet zadání a stylu mapy", "Rozdělanou věc dodělám, nebo řeknu, že nestíhám"], get: ["Oranžový odznak u jména", "AdrrexAI bez limitu zpráv", "Tvoje mapa se může dostat do miniher nebo lobby"], w: { hat: "hat_propeller", emote: "clap", bg: "louka" },
    q: [U("stavba1", "Odkaz na první stavbu", "", "https://… (obrázek nebo video)"), U("stavba2", "Odkaz na druhou stavbu", "", "https://…"), U("stavba3", "Odkaz na třetí stavbu", "", "https://…"), M("styl", "Co ti jde nejlíp?", ["Příroda a terén", "Domy a města", "Interiéry", "Vesmír a sci-fi", "Hrady a středověk", "Redstone"]), M("nastroje", "S čím umíš?", ["Jen ručně", "WorldEdit", "Axiom", "Blockbench"]), A("mapa", "Popiš mapu, kterou bys pro SquareStar postavil nebo postavila.", 70)] },
  DEVELOPER: { sk: "tym", n: "Vývojář", c: "#2d7a5a", min: 0, hint: "Tenhle rank má práva správce, takže ho majitel dává ručně a až po zkoušce.", cond: ["Udělal jsem aspoň jeden vlastní plugin, mod nebo web", "Svůj kód umím vysvětlit řádek po řádku", "Nic nepustím na server bez vyzkoušení", "Hesla a klíče nikdy nikomu neposílám"], get: ["Odznak vývojáře", "Tvoje věci poběží na opravdovém serveru"], w: { hat: "hat_satellite", emote: "sit", bg: "satna" },
    q: [M("jazyky", "V čem programuješ?", ["Java", "Kotlin", "JavaScript", "Python", "Skript", "Něco jiného"]), U("projekt", "Odkaz na tvůj projekt", "", "https://github.com/…"), A("popis", "Co na něm bylo nejtěžší a jak jsi to vyřešil nebo vyřešila?", 80), A("zmena", "Co bys na SquareStaru opravil nebo přidal jako první?", 60)] },
  PARTNER: { sk: "partner", n: "Partner", c: "#a9862a", min: 100, unit: "členů", hint: "Pro jiný server, Discord nebo projekt, ne pro jednoho hráče.", cond: ["Projekt vedu já, nebo za něj můžu mluvit", "Projekt běží aspoň 3 měsíce", "Je v pohodě i pro mladší hráče", "Zmíníme SquareStar u sebe stejně, jako vy nás tady"], get: ["Zlatý odznak u jména", "Létání v lobby přes /fly", "10 zpráv pro AdrrexAI týdně místo 3, na úrovni II 20 a na III 30", "Domluvíme si společnou akci"], w: { hat: "hat_crown", emote: "gg", bg: "mars" },
    q: [T("projekt", "Jak se projekt jmenuje?", { max: 60 }), U("odkaz", "Odkaz na něj", "", "https://…"), P("druh", "Co to je?", ["Minecraft server", "Discord", "Jiná hra", "Web nebo aplikace"]), A("nabidka", "Co můžeme udělat společně?", 70)] },
};
/* od kolika je úroveň II a III */
const UP = { YOUTUBER: [1000, 5000], TIKTOKER: [2000, 10000], TWITCH: [200, 1000], KICK: [200, 1000], STREAMER: [200, 1000], INSTAGRAMER: [1000, 5000], INSTAGRAMERKA: [1000, 5000], WHATSAPPER: [500, 2000], VIDRIFTER: [10, 25], PARTNER: [500, 2000] };
const ROM = ["", "I", "II", "III"], tierOf = (k, n) => { const u = UP[k]; return u ? n >= u[1] ? 3 : n >= u[0] ? 2 : 1 : 1; }, base = (k) => k === "INSTAGRAMERKA" ? "INSTAGRAMER" : k, chip = (t) => t > 1 ? `<img src="${RANK_IMG["tier" + t]}" alt="${ROM[t]}">` : "";
const NEW = A("novinky", "Co jsi od minula pro SquareStar udělal nebo udělala?", 40, "Videa, vysílání, akce, cokoliv.");
/* tvar odznaku: mužský a ženský */
const TVAR = { YOUTUBER: ["YouTuber", "YouTuberka"], TIKTOKER: ["TikToker", "TikTokerka"], TWITCH: ["Twitch", "Twitcherka"], KICK: ["Kick", "Kickerka"], STREAMER: ["Streamer", "Streamerka"], INSTAGRAMER: ["Instagramer", "Instagramerka"], WHATSAPPER: ["WhatsApper", "WhatsApperka"], VIDRIFTER: ["VidRifter", "VidRifterka"], PARTNER: ["Partner", "Partnerka"], HELPER: ["Helper", "Helperka"], MODERATOR: ["Moderátor", "Moderátorka"], BUILDER: ["Builder", "Builderka"], DEVELOPER: ["Developer", "Developerka"], ADMIN: ["Admin", "Adminka"] };
for (const k in RANKS) if (TVAR[k]) RANKS[k].q.unshift(P("tvar", "Jaký odznak chceš?", TVAR[k]));
const badgeImg = (k, f) => f && (k === "INSTAGRAMER" ? RANK_IMG.instagramerka : RANK_IMG[k.toLowerCase() + "_f"]) || RANK_IMG[k === "INSTAGRAMER" ? "instagram" : k.toLowerCase()];
const GROUPS = [["tvurci", "Tvůrci", "Natáčíš nebo streamuješ? Ukaž SquareStar svým lidem."], ["tym", "Tým serveru", "Pomáháš, stavíš nebo programuješ."], ["partner", "Partneři", "Spojíme síly."]];
const STEPS = ["Rank", "Podmínky", "O tobě", "Kontrola"], KEY = "ss_nabor";
let D = { r: null, step: 0, ok: {}, n: {}, a: {}, nick: "", dc: "", swear: false }, mine = null, sent = false, busy = false, s = scene(), show = 0, asked = null;
const keep_ = () => { try { localStorage.setItem(KEY, JSON.stringify(D)); } catch { /* bez úložiště */ } }, R = () => RANKS[D.r], ans = () => D.a[D.r] ??= {}, img = (k) => RANK_IMG[RANKS[k].img || k.toLowerCase()], nick = () => S.user || D.nick;
/** ověřovací kód do popisu kanálu: stejný pro stejné jméno a rank, takže si ho vedení umí spočítat z přihlášky */
const code = () => { let h = 2166136261; for (const c of (nick() + D.r).toLowerCase()) h = Math.imul(h ^ c.charCodeAt(0), 16777619) >>> 0; return "SS-" + h.toString(36).toUpperCase().padStart(6, "0").slice(-5); };
/** zlepšení: rank už mám, stačí odkaz a co je nového */
const up = () => mine && base(mine.rank) === D.r, qs = () => up() ? [...R().q.filter((q) => q.t === "url").slice(0, 1), NEW] : R().q;
const fem = () => !!TVAR[D.r] && ans().tvar === TVAR[D.r][1];
const hasCh = () => R().sk === "tvurci";

/* ---------- pole ---------- */
function field(q) {
  const v = ans()[q.k] ?? (q.t === "multi" ? [] : ""), id = "nq-" + q.k, lab = `<label ${q.t === "pick" || q.t === "multi" ? `id="${id}-l"` : `for="${id}"`}>${q.l}</label>${q.h ? `<p class="nh">${q.h}</p>` : ""}`, err = `<p class="nerr" id="${id}-e" role="alert"></p>`;
  if (q.t === "area") return `<div class="nf" data-q="${q.k}">${lab}<textarea id="${id}" rows="4" maxlength="${q.max}" aria-describedby="${id}-e">${esc(v)}</textarea><div class="ncount"><i></i><span></span></div>${err}</div>`;
  if (q.t === "pick" || q.t === "multi") return `<div class="nf" data-q="${q.k}">${lab}${q.t === "multi" ? '<p class="nh">Klidně víc věcí.</p>' : ""}<div class="nchips" role="group" aria-labelledby="${id}-l">${q.o.map((o) => `<button type="button" data-chip="${esc(o)}" aria-pressed="${q.t === "multi" ? v.includes(o) : v === o}">${o}</button>`).join("")}</div>${err}</div>`;
  return `<div class="nf" data-q="${q.k}">${lab}<input id="${id}" ${q.t === "url" ? 'type="url" inputmode="url" autocapitalize="off" spellcheck="false"' : ""} maxlength="${q.max}" placeholder="${q.ph || ""}" value="${esc(v)}" autocomplete="off" aria-describedby="${id}-e">${err}</div>`;
}
function bad(q) {
  const v = ans()[q.k]; if (q.t === "multi") return v?.length ? "" : "Vyber aspoň jednu věc."; if (q.t === "pick") return v ? "" : "Vyber jednu možnost."; const x = (v || "").trim(); if (!x) return "Tohle ještě chybí.";
  if (q.t === "area" && x.length < q.min) return `Zkus to trochu rozepsat, chybí ještě ${q.min - x.length} znaků.`;
  if (q.t === "url") { let u; try { u = new URL(x); } catch { return "Odkaz musí začínat https://"; } if (u.protocol !== "https:" || !u.hostname.includes(".")) return "Odkaz musí začínat https://"; if (q.hosts && !new RegExp(`(^|\\.)(${q.hosts})$`).test(u.hostname)) return `Tohle není odkaz na ${R().n}.`; }
  return "";
}
const need = () => up() && UP[D.r] ? UP[D.r][Math.min(1, mine.tier - 1)] : R().min, count = () => +D.n[D.r] || 0, condOk = () => { const c = D.ok[D.r] || []; return R().cond.every((_, i) => c[i]) && count() >= need(); };

/* ---------- kroky ---------- */
/** můj rank: co mám, co chybí na další úroveň; bez přihlášení jen výzva */
function me() {
  const st = can();
  if (st === "off") return `<div class="nme"><div><h3>Přihlášení teď nejde</h3><p>Web není spojený se serverem, takže neověří, kdo jsi. Podmínky si můžeš projít, přihláška se otevře, až se web spojí.</p></div></div>`;
  if (!S.user) return `<div class="nme"><div><h3>Nejdřív se přihlas</h3><p>Pak uvidíš svůj rank, co ti chybí na lepší, a můžeš poslat přihlášku.</p></div><button type="button" class="gbtn" data-n="login">Přihlásit se</button></div>`;
  const k = mine?.rank || "HRAC", b = base(k), r = RANKS[b], t = mine?.tier || 1, wait = mine?.find((x) => x.state === "new"), u = UP[b], h = mine?.min ?? 0, badge = `<span class="nbadge"><img src="${badgeImg(k, mine?.fem)}" alt="${k}">${chip(t)}</span>`;
  let g = "", txt = "", btn = "";
  if (wait) txt = "Přihlášku už posuzujeme. Výsledek ti napíše server, jakmile se připojíš.";
  else if (k === "HELPER") { txt = h >= 2400 ? "Máš odehráno dost na Moderátora." : `Na Moderátora ti chybí ${Math.ceil((2400 - h) / 60)} hodin hraní.`; g = Math.min(1, h / 2400); btn = `<button type="button" class="gbtn" data-rank="MODERATOR">Zlepšit na Moderátora</button>`; }
  else if (u && t < 3) { txt = `Úroveň ${ROM[t + 1]} je od ${u[t - 1].toLocaleString("cs-CZ")} ${r.unit}. Dostaneš novou značku a ${(t + 1) * 10} zpráv pro AdrrexAI týdně.`; btn = `<button type="button" class="gbtn" data-rank="${b}">Zlepšit rank</button>`; }
  else if (u) txt = "Máš nejvyšší úroveň. Lepší už to být nemůže."; else if (r || !["HRAC", "VIP", "MVP", "LEGENDA"].includes(k)) txt = "Patříš do týmu. O dalším postupu rozhoduje majitel."; else { txt = "Vyber si dole rank, na který se chceš přihlásit."; }
  return `<div class="nme on">${badge}<div><h3>Tvůj rank</h3><p>${txt}</p>${u ? `<ol class="ntiers">${[r.min, ...u].map((n, i) => `<li class="${i + 1 <= t ? "ok" : ""}"><b>${ROM[i + 1]}</b><span>od ${n.toLocaleString("cs-CZ")}</span></li>`).join("")}</ol>` : g !== "" ? `<div class="ngauge" style="--g:${g}"><i></i></div>` : ""}</div>${btn}</div>`;
}
function pick() {
  return me() + GROUPS.map(([g, n, t]) => `<section class="ngr"><h3>${n}</h3><p>${t}</p><div class="nranks">${Object.entries(RANKS).filter(([, r]) => r.sk === g).map(([k, r]) => { const m = mine?.find((x) => x.state === "new" && (x.rank === k || (k === "INSTAGRAMER" && x.rank === "INSTAGRAMERKA"))); return `<button type="button" class="nrank" data-rank="${k}" style="--c:${r.c}" aria-pressed="${D.r === k}"><img src="${img(k)}" alt="${r.n}">${mine && base(mine.rank) === k ? "<em>Tvůj rank</em>" : ""}<b>${r.min ? `Od ${r.min} ${r.unit}` : r.hours ? `Od ${r.hours} odehraných hodin` : k === "BUILDER" ? "3 vlastní stavby" : "Vlastní projekt"}</b><span>${m ? "Přihláška čeká" : `${r.cond.length + (r.min ? 1 : 0)} podmínek`}</span></button>`; }).join("")}</div></section>`).join("");
}
function conds() {
  const r = R(), c = D.ok[D.r] || [], hrs = mine_min();
  return `${up() ? `<p class="nhint">Tenhle rank už máš. Tohle je žádost o vyšší úroveň, takže se ptáme jen na to nové.</p>` : ""}${r.hint ? `<p class="nhint">${r.hint}</p>` : ""}${r.min ? `<div class="nmin"><label for="nCount">Kolik máš ${r.unit}?</label><div class="nminr"><input id="nCount" type="number" inputmode="numeric" min="0" max="99999999" value="${count() || ""}" placeholder="${need()}"><div class="ngauge" aria-hidden="true"><i></i><b>${need()}</b></div></div><p id="nMinT" role="status"></p></div>` : ""}
   ${r.hours && hrs != null ? `<p class="nhint">Server ti počítá ${Math.floor(hrs / 60)} h ${hrs % 60} min. ${hrs >= r.hours * 60 ? "To stačí." : `Potřebuješ ${r.hours} hodin.`}</p>` : ""}
   <p class="nlead">Odškrtni jen to, co opravdu platí. Vedení si to ověří.</p><div class="nconds">${r.cond.map((t, i) => `<label class="ncond"><input type="checkbox" data-cond="${i}" ${c[i] ? "checked" : ""}><i aria-hidden="true"></i><span>${t}</span></label>`).join("")}</div>
   <div class="nget"><h4>Co za to dostaneš</h4><ul>${r.get.map((x) => `<li>${x}</li>`).join("")}</ul></div>`;
}
function form() {
  return `<div class="nf" data-q="_nick"><label for="nq-nick">Jméno v Minecraftu</label><input id="nq-nick" maxlength="16" placeholder="Třeba Steve" value="${esc(nick())}" ${S.user ? "readonly" : ""} autocomplete="off" spellcheck="false" aria-describedby="nq-nick-e"><p class="nerr" id="nq-nick-e" role="alert"></p></div>
   <div class="nf"><label for="nq-dc">Jméno na Discordu <small>nepovinné</small></label><input id="nq-dc" maxlength="40" value="${esc(D.dc)}" autocomplete="off" spellcheck="false"></div>${qs().map(field).join("")}
   ${hasCh() ? `<div class="ncode"><div><b>Ověření, že je účet tvůj</b><p>Dej tenhle kód do popisu kanálu nebo profilu. Až přihlášku projdeme, můžeš ho smazat.</p></div><button type="button" data-n="code"><code id="nCode">${code()}</code><span>Kopírovat</span></button></div>` : ""}
   <p class="nsafe">Nepiš sem svoje skutečné jméno, adresu, telefon, školu ani heslo. Nepotřebujeme je.</p>`;
}
const rows = () => [["Rank", ans().tvar || R().n], ...(R().min ? [[`Kolik ${R().unit}`, String(count())]] : []), ...(D.dc.trim() ? [["Discord", D.dc.trim()]] : []), ...(up() ? [["Zlepšení", `z ${ROM[mine.tier]} na ${ROM[tierOf(D.r, count())]}`]] : []), ...qs().filter((q) => q.k !== "tvar").map((q) => [q.l, q.t === "multi" ? (ans()[q.k] || []).join(", ") : String(ans()[q.k] || "").trim()]), ...(hasCh() ? [["Ověřovací kód v popisu", code()]] : [])];
function check() {
  const st = can(), off = st === "off", log = st === "login";
  return `<dl class="nsum">${rows().slice(1).map(([k, v]) => `<div><dt>${k}</dt><dd>${esc(v)}</dd></div>`).join("")}</dl><button type="button" class="nedit" data-n="go" data-v="2">Upravit odpovědi</button>
   <label class="ncond"><input type="checkbox" id="nSwear" ${D.swear ? "checked" : ""}><i aria-hidden="true"></i><span>Všechno je pravda. Jestli mi ještě není 15, rodiče o přihlášce vědí.</span></label>
   ${off ? `<div class="nway"><b>Web teď není spojený se serverem</b><p>Odeslat to teď nejde. Přihláška zůstane uložená v tomhle prohlížeči, stačí se sem vrátit později.</p></div>` : log ? `<div class="nway"><b>Ještě se přihlas</b><p>Podle kódu ze hry poznáme, že je to opravdu tvoje jméno. Vyplněné odpovědi ti zůstanou.</p></div>` : ""}`;
}
function done() { return `<div class="ndone"><h3>Přihláška je u nás</h3><p>Vedení ji uvidí ve hře. Až rozhodne, napíše ti to server, jakmile se připojíš.</p><p>Jak na tom je, zjistíš ve hře příkazem <code>/nabor</code>.</p>${hasCh() ? `<p>Nezapomeň mít v popisu kód <code>${code()}</code>.</p>` : ""}<button type="button" class="gbtn" data-n="new">Zpátky na ranky</button></div>`; }

function draw(jump) {
  if (!D.r || !R()) { D.r = null; D.step = 0; } const box = $("nBody"), t = [null, "Splňuješ podmínky?", "Něco o tobě", "Poslední kontrola"][D.step];
  $("prihlaska").dataset.step = sent ? "done" : D.step; $("prihlaska").style.setProperty("--c", D.r ? R().c : "#e0a845");
  $("nSteps").innerHTML = STEPS.map((x, i) => `<li class="${i === D.step && !sent ? "on" : i < D.step || sent ? "done" : ""}"><button type="button" data-n="go" data-v="${i}" ${i < D.step && !sent ? "" : "disabled"} ${i === D.step ? 'aria-current="step"' : ""}><b>${i + 1}</b><span>${x}</span></button></li>`).join("");
  box.innerHTML = sent ? done() : (t ? `<h3 class="nt">${t}</h3>` : "") + [pick, conds, form, check][D.step]();
  const st = can(); $("nNav").innerHTML = sent || !D.step ? "" : `<button type="button" class="gbtn ghost" data-n="go" data-v="${D.step - 1}">Zpátky</button>` + (D.step < 3 && (S.user || D.step > 1) ? '<button type="button" class="gbtn" data-n="next">Pokračovat</button>' : D.step < 3 ? '<button type="button" class="gbtn" data-n="next">Přihlásit se a pokračovat</button>' : st === "off" ? '<button type="button" class="gbtn" data-n="send">Odeslat přihlášku</button>' : st === "login" ? '<button type="button" class="gbtn" data-n="login">Přihlásit se</button>' : `<button type="button" class="gbtn" data-n="send" ${busy ? "disabled" : ""}>${busy ? "Posílám…" : "Odeslat přihlášku"}</button>`);
  meters(); pass(); if (jump) { const y = $("prihlaska").getBoundingClientRect().top + scrollY; scrollTo({ top: Math.max(0, y), behavior: calm ? "instant" : "smooth" }); }
}
function meters() {
  const c = $("nCount"); if (c) { const m = need(), n = count(); $("prihlaska").style.setProperty("--g", Math.min(1, n / m)); c.classList.toggle("okk", n >= m); $("nMinT").textContent = !n ? "" : n >= m ? (UP[D.r] ? `Super, to je úroveň ${ROM[tierOf(D.r, n)]}.` : "Super, to stačí.") : `Chybí ti ještě ${m - n}. Zkus to znovu, až je budeš mít.`; }
  document.querySelectorAll("#nBody .nf textarea").forEach((a) => { const q = qs().find((x) => x.k === a.closest(".nf").dataset.q), l = a.value.trim().length, b = a.parentElement.querySelector(".ncount"); b.style.setProperty("--g", Math.min(1, l / q.min)); b.classList.toggle("okk", l >= q.min); b.querySelector("span").textContent = l < q.min ? `${l} z ${q.min}` : `${l} z ${q.max}`; });
  const co = $("nCode"); if (co) co.textContent = code();
}
/** průkazka vpravo */
function pass() {
  const r = D.r && R(), tot = r ? r.cond.length + (r.min ? 1 : 0) + qs().length : 0, hit = r ? (D.ok[D.r] || []).filter(Boolean).length + (r.min && count() >= r.min ? 1 : 0) + qs().filter((q) => !bad(q)).length : 0;
  $("nPassN").textContent = nick() || "Tvoje jméno"; $("nPassR").innerHTML = r ? `<img src="${badgeImg(D.r, fem() || up() && mine.fem)}" alt="${r.n}">${chip(tierOf(D.r, count()))}` : "<span>Vyber si rank</span>";
  $("nPassI").innerHTML = r ? [r.min ? [r.unit, count() ? count().toLocaleString("cs-CZ") : "?"] : null, ["podmínky", `${(D.ok[D.r] || []).filter(Boolean).length} z ${r.cond.length}`], ["odpovědi", `${qs().filter((q) => !bad(q)).length} z ${qs().length}`]].filter(Boolean).map(([k, v]) => `<div><b>${v}</b><span>${k}</span></div>`).join("") : "";
  $("nPass").style.setProperty("--p", tot ? hit / tot : 0); $("nPass").classList.toggle("sent", sent); $("nSt").dataset.bg = r ? r.w.bg : "satna";
}
const keepMine = (j) => { mine = j.apps; mine.min = j.minutes; mine.rank = j.rank; mine.tier = j.tier || 1; mine.fem = !!j.fem; };
const mine_min = () => S.user && asked === S.user ? mine?.min ?? null : null;
async function load() { if (!S.user || can() === "off" || asked === S.user) return; if (S.demo) { asked = S.user; keepMine({ apps: [], minutes: 1980, rank: "YOUTUBER", tier: 1 }); draw(); return; } asked = S.user; try { const j = await request("/api/nabor"); keepMine(j); if (D.step < 2) draw(); } catch { asked = null; } }

function next() {
  if (D.step === 1 && can() === "off") { showError("server"); return; }
  if (D.step === 1 && !S.user) { asked = null; open(); return; }
  if (D.step === 1) {
    if (!condOk()) { const c = D.ok[D.r] || [], m = $("nCount"); if (m && count() < need()) { m.focus(); $("nMinT").textContent ||= `Napiš počet. Potřebuješ aspoň ${need()}.`; m.classList.add("bad"); return; } const i = R().cond.findIndex((_, x) => !c[x]), e = document.querySelector(`[data-cond="${i}"]`); e.focus(); e.closest(".ncond").classList.add("miss"); toast("Musí platit všechny podmínky"); return; }
  } else if (D.step === 2) {
    let first = null; const okN = /^[A-Za-z0-9_.]{3,17}$/.test(nick()); $("nq-nick-e").textContent = okN ? "" : "Napiš jméno, jaké máš v Minecraftu."; if (!okN) first = $("nq-nick");
    for (const q of qs()) { const e = bad(q); $(`nq-${q.k}-e`).textContent = e; const f = document.querySelector(`.nf[data-q="${q.k}"]`); f.classList.toggle("miss", !!e); if (e && !first) first = f.querySelector("input,textarea,button"); } if (first) { first.focus({ preventScroll: true }); first.closest(".nf").scrollIntoView({ block: "center", behavior: calm ? "instant" : "smooth" }); return; }
  }
  D.step++; s.bump = 1; keep_(); draw(true);
}
const clip = async (t, msg) => { try { await navigator.clipboard.writeText(t); toast(msg); } catch { const a = document.createElement("textarea"); a.value = t; document.body.append(a); a.select(); document.execCommand("copy"); a.remove(); toast(msg); } };
async function send() {
  if (can() === "off") { showError("server"); return; }
  if (!D.swear) { const e = $("nSwear"); e.focus(); e.closest(".ncond").classList.add("miss"); toast("Potvrď, že je všechno pravda"); return; } if (busy) return; busy = true; draw();
  try {
    if (!S.demo) { const j = await request("/api/nabor", { rank: up() ? mine.rank : D.r, fem: fem() || !!(up() && mine.fem), count: count(), fields: rows().slice(1).map(([k, v]) => ({ k, v })) }); keepMine(j); }
    sent = true; busy = false; s.emote = null; s.play = true; try { localStorage.removeItem(KEY); } catch { /* nic */ } draw(true);
  } catch (e) { busy = false; draw(); if (e.status !== 401) showError("nabor", { msg: e.status ? e.message : null }); }
}

export function startNabor() {
  try { const o = JSON.parse(localStorage.getItem(KEY) || "null"); if (o && RANKS[o.r]) D = { ...D, ...o, swear: false }; } catch { /* poškozený koncept */ }
  const el = $("prihlaska"), reset = () => { sent = false; D = { ...D, r: null, step: 0, swear: false }; };
  el.addEventListener("click", (e) => {
    const r = e.target.closest("[data-rank]"), b = e.target.closest("[data-n]"), c = e.target.closest("[data-chip]");
    if (r) { if (mine?.some?.((x) => x.state === "new")) { toast("Jednu přihlášku už máš podanou"); return; } D.r = r.dataset.rank; D.step = 1; s = scene(); s.bump = 1; keep_(); draw(true); return; }
    if (c) { const q = qs().find((x) => x.k === c.closest(".nf").dataset.q), v = c.dataset.chip; if (q.t === "multi") { const a = ans()[q.k] ||= []; a.includes(v) ? a.splice(a.indexOf(v), 1) : a.push(v); } else ans()[q.k] = v; c.parentElement.querySelectorAll("button").forEach((x) => x.setAttribute("aria-pressed", q.t === "multi" ? ans()[q.k].includes(x.dataset.chip) : x === c)); $(`nq-${q.k}-e`).textContent = ""; c.closest(".nf").classList.remove("miss"); keep_(); pass(); return; }
    if (!b) return; const a = b.dataset.n; if (a === "go") { D.step = +b.dataset.v; keep_(); draw(true); } else if (a === "next") next(); else if (a === "code") clip(code(), "Kód zkopírován"); else if (a === "login") open(); else if (a === "send") send(); else if (a === "new") { reset(); draw(true); }
  });
  el.addEventListener("input", (e) => {
    const t = e.target, f = t.closest(".nf"); if (t.id === "nCount") { D.n[D.r] = Math.max(0, Math.min(99999999, parseInt(t.value) || 0)); t.classList.remove("bad"); } else if (t.dataset.cond) { (D.ok[D.r] ||= [])[+t.dataset.cond] = t.checked; t.closest(".ncond").classList.remove("miss"); if (t.checked) s.bump = 1; } else if (t.id === "nSwear") { D.swear = t.checked; t.closest(".ncond").classList.remove("miss"); }
    else if (t.id === "nq-nick") { D.nick = t.value.trim(); $("nq-nick-e").textContent = ""; } else if (t.id === "nq-dc") D.dc = t.value; else if (f?.dataset.q) { ans()[f.dataset.q] = t.value; $(`nq-${f.dataset.q}-e`).textContent = ""; f.classList.remove("miss"); } keep_(); meters(); pass();
  });
  el.addEventListener("change", (e) => { const f = e.target.closest(".nf"), q = f?.dataset.q && D.r && qs().find((x) => x.k === f.dataset.q); if (q?.t === "url" && e.target.value) { if (!/^https?:\/\//i.test(e.target.value)) { e.target.value = "https://" + e.target.value.trim(); ans()[q.k] = e.target.value; keep_(); } const m = bad(q); $(`nq-${q.k}-e`).textContent = m; f.classList.toggle("miss", !!m); pass(); } });
  document.addEventListener("click", (e) => { const a = e.target.closest("[data-apply]"); if (!a) return; if (sent) reset(); const v = a.dataset.apply; if (RANKS[v]) { D.r = v; D.step = 1; } else D.step = 0; keep_(); draw(); if (!RANKS[v]) setTimeout(() => document.querySelectorAll("#nBody .ngr")[GROUPS.findIndex((g) => g[0] === v)]?.scrollIntoView({ block: "start", behavior: "instant" }), 80); });
  let was = ""; onAccount.push(() => { const k = S.user + can(); if (k === was) { pass(); return; } was = k; if (!S.user) { mine = null; asked = null; if (D.step > 1 && !sent) D.step = 1; } load(); const typing = D.step === 2 && document.activeElement?.closest?.("#nBody"); if (!typing) draw(); });
  draw(); const cv = $("nCv"); onFrame(cv, (now) => { const z = fitCanvas(cv, 2); if (!z) return; const w = D.r ? R().w : {}; if (drawScene(cv.getContext("2d"), z[0], z[1], z[2], { hat: w.hat || null, emote: sent ? "cheer" : w.emote, loop: true, yaw: 20 + Math.sin(now * .5) * 10, pitch: 7, fit: 50, base: .9 }, s, now)) cv.classList.add("on"); });
}
