// Minihry: karty s obrázky ze serveru, filtr podle druhu, detail hry a losování náhodné hry.
import { $ } from "./util.js";
import { calm } from "./voxel.js";

// id, název, druh, hráči, popis, obrázek
const G = [
  ["DUELS", "Souboje 1v1", "pvp", "2", "Deset módů od Boxingu po UHC. Oba hráči mají stejnou výbavu a hraje se o body a divize.", "img/g-duels.webp"],
  ["PVP", "Každý sám", "pvp", "2–16", "Boj všichni proti všem. Máš 3 životy a vybavení.", "img/g-pvp.webp"],
  ["PVP5V5", "5v5", "pvp", "2–10", "Dva týmy po pěti. Spoluhráče nezraníš.", "img/g-pvp5v5.webp"],
  ["PVP10V10", "10v10", "pvp", "2–20", "Velká bitva dvou týmů po deseti.", "img/g-pvp10v10.webp"],
  ["SUMO", "Sumo", "pvp", "2–10", "Vystrč soupeře z talíře. Nikdo tu nepřijde o život.", "img/g-sumo.webp"],
  ["BEDWARS", "BedWars", "battle", "2–16", "Braň svou postel a znič cizí. Hraje se v týmech.", "img/g-bedwars.webp"],
  ["EGGWARS", "EggWars", "battle", "2–16", "Srdce tvého týmu je dračí vejce. Cizí rozbij, svoje braň.", "img/g-eggwars.webp"],
  ["SKYWARS", "SkyWars", "battle", "2–8", "Každý má svůj asteroid s truhlou. Poslední přeživší vyhrává.", "img/g-skywars.webp"],
  ["BRIDGE", "The Bridge", "battle", "2–8", "Dva týmy a jeden most. Skoč do cizí brány, hraje se na 5 bodů.", "img/g-bridge.webp"],
  ["ANNIRUN", "AnniRun", "battle", "2–16", "Každý tým má maják. Po třech minutách se útočí na ten cizí.", "img/g-annirun.webp"],
  ["UHCRUN", "UHC Run", "battle", "2–16", "Rychle natěž, co můžeš. Potom začne boj a mapa se zmenšuje.", "img/g-uhcrun.webp"],
  ["ZOMBIES", "Zombies", "battle", "1–8", "Společně bráníte reaktor před vlnami zombíků z vesmíru.", "img/g-zombies.webp"],
  ["HIDESEEK", "Schovka", "hide", "2–16", "Proměň se v blok a schovej se před hledačem.", "img/g-hideseek.webp"],
  ["MURDER", "Vrah mezi námi", "hide", "3–12", "Jeden z vás je vrah. Detektiv ho musí najít včas.", "img/g-murder.webp"],
  ["BUILDBATTLE", "Stavitelská bitva", "hide", "2–12", "Postav zadané téma za 5 minut. Pak všichni hlasují.", "img/g-buildbattle.webp"],
  ["PARKOUR", "Parkour", "race", "1–12", "Skáčeš po plošinách nad propastí. Kdo dřív doběhne, vyhrává.", "img/g-parkour.webp"],
  ["ONLYUP", "Only Up", "race", "1–12", "Věž plná překážek. Když spadneš, vrátíš se na checkpoint.", "img/g-onlyup.webp"],
  ["DROPPER", "Dropper", "race", "1–12", "Padáš šachtou, do ničeho nenaraz a dopadni do vody. Osm levelů.", "img/g-dropper.webp"],
  ["ROVER", "Závod roverů", "race", "1–9", "Závodní auta na Marsu s itemy, driftem a turbem. Tři kola.", "img/g-rover.webp"],
  ["SKI", "Lyže na Marsu", "race", "1–12", "Sjeď ledový svah, vyhni se stromům a z ramp dělej triky.", "img/g-ski.webp"],
  ["SPEEDRUN", "Speedrun", "race", "1–8", "Levný vlněný svět. Posbírej díly a odleť raketou.", "img/g-speedrun.webp"],
  ["BEAT", "Neon Beat", "race", "1", "Kostky letí do rytmu hudby, sekej je světelným mečem.", "img/g-beat.webp"],
  ["SPLEEF", "Spleef", "fun", "2–16", "Kopej bloky pod soupeři. Poslední nahoře vyhrává.", "img/g-spleef.webp"],
  ["TNTRUN", "Útěk před TNT", "fun", "2–16", "Bloky pod tebou mizí. Nezastavuj se!", "img/g-tntrun.webp"],
  ["LUCKYTOWER", "Lucky Tower", "fun", "2–12", "Stojíš na věži a dostáváš náhodné věci. Shoď ostatní.", "img/g-luckytower.webp"],
  ["MARSCITY", "Mars City", "fun", "1–16", "Město s létajícími auty a prací. Za 10 minut vyhrává nejbohatší.", "img/g-marscity.webp"],
];
const C = [["all", "Všechny", "img/npc-arcade.webp", "#8a5a17"], ["pvp", "PvP", "img/npc-pvp.webp", "#c8321f"], ["battle", "Bojové", "img/npc-battle.webp", "#c96a14"], ["hide", "Schovávací", "img/npc-hide.webp", "#7a35bf"], ["race", "Závodní", "img/npc-race.webp", "#22874c"], ["fun", "Zábavné", "img/npc-fun.webp", "#1f76ad"]];
const col = Object.fromEntries(C.map((c) => [c[0], c[3]])), host = Object.fromEntries(C.map((c) => [c[0], c[2]])), name = Object.fromEntries(C.map((c) => [c[0], c[1]]));
let cat = "all", rolling = false;

const card = (g, i) => `<li style="--i:${i};--c:${col[g[2]]}"><button type="button" class="gc tilt" data-game="${g[0]}"><img src="${g[5]}" alt="" width="200" height="92" loading="lazy"><b>${g[1]}</b><span>${g[3] === "1" ? "1 hráč" : g[3] + " hráčů"}</span></button></li>`;
const list = () => G.filter((g) => cat === "all" || g[2] === cat);
function draw() { const l = list(); $("gGrid").innerHTML = l.map(card).join(""); document.querySelectorAll("#gTabs button").forEach((b) => { const on = b.dataset.cat === cat; b.classList.toggle("on", on); b.setAttribute("aria-pressed", on); }); }

export function openGame(id) {
  const g = G.find((x) => x[0] === id); if (!g) return; const solo = g[3].startsWith("1");
  $("mbox").innerHTML = `<button class="x" data-action="close" aria-label="Zavřít">×</button><div class="gd" style="--c:${col[g[2]]}"><div class="gd-art"><img src="${g[5]}" alt="" width="200" height="92"><img class="gd-npc" src="${host[g[2]]}" alt=""></div><h3>${g[1]}</h3><p>${g[4]}</p>
   <ul><li><b>${g[3]}</b><span>hráčů</span></li><li><b>${name[g[2]]}</b><span>druh hry</span></li><li><b>${solo ? "Ano" : "Ne"}</b><span>jde hrát sám</span></li></ul>
   <ol><li>Připoj se na server.</li><li>V lobby vezmi do ruky kompas a klikni pravým tlačítkem.</li><li>Vyber tuhle hru a počkej, až se naplní.</li></ol>
   <div class="gd-b"><button class="gbtn" data-action="copy-ip">Kopírovat IP</button>${g[0] === "DUELS" ? '<a class="gbtn ghost" href="#pvp" data-action="close">Všech 10 módů</a>' : ""}</div></div>`;
  $("modal").classList.add("on"); $("mbox").querySelector(".x").focus();
}

/** losování: obrázky se protočí jako v automatu a zastaví na hře */
function roll() {
  if (rolling) return; const l = list(), win = l[Math.random() * l.length | 0]; if (calm) { openGame(win[0]); return; } rolling = true;
  const r = $("gReel"), strip = r.firstElementChild, N = 22, seq = Array.from({ length: N }, () => l[Math.random() * l.length | 0]); seq.push(win);
  strip.innerHTML = seq.map((g) => `<figure><img src="${g[5]}" alt=""><figcaption>${g[1]}</figcaption></figure>`).join(""); r.hidden = false; const h = strip.lastElementChild.offsetTop;
  strip.animate([{ transform: "translateY(0)" }, { transform: `translateY(-${h}px)` }], { duration: 2300, easing: "cubic-bezier(.12,.7,.12,1)", fill: "forwards" }).finished.then(() => { r.classList.add("won"); setTimeout(() => { r.classList.remove("won"); r.hidden = true; rolling = false; if (document.body.dataset.page === "minihry") openGame(win[0]); }, 650); });
}

export function startGames() {
  $("gTabs").innerHTML = C.map(([k, n, im, c]) => `<button type="button" data-cat="${k}" style="--c:${c}"><i><img src="${im}" alt=""></i><b>${n}</b><span>${k === "all" ? G.length : G.filter((g) => g[2] === k).length}</span></button>`).join("");
  $("gTabs").addEventListener("click", (e) => { const b = e.target.closest("button"); if (!b || b.dataset.cat === cat) return; cat = b.dataset.cat; draw(); });
  document.addEventListener("click", (e) => { const b = e.target.closest("[data-game]"); if (b) openGame(b.dataset.game); });
  $("gRoll").addEventListener("click", roll); draw();
}
