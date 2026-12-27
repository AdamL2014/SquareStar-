// Návody: krátké ukázky krok za krokem. Postava dělá přesně to, co máš udělat ty.
import { $ } from "./util.js";
import { scene, drawScene, fitCanvas, onFrame, live } from "./wear3d.js";
import { calm } from "./voxel.js";

const m = (d) => `<canvas class="m3" ${d.m ? `data-m="${d.m}"` : d.emo ? `data-emo="${d.emo}"` : `data-fx="${d.fx}"`} aria-hidden="true"></canvas>`;
const bar = (n, ic, name) => `<div class="hbar">${Array.from({ length: 9 }, (_, i) => `<i class="${i === n ? "on" : ""}">${i === n ? m(ic) : ""}</i>`).join("")}</div><div class="hname">${name}</div><div class="mouse r" aria-hidden="true"></div>`;
const chat = (t) => `<div class="chat"><span style="--n:${t.length}">${t}</span></div>`;
const menu = (tab, hit) => `<div class="gmenu"><div class="gtabs">${[{ fx: "trail:FLAME" }, { m: "hat_crown" }, { m: "balloon_red" }, { fx: "aura:ORBIT" }].map((d, i) => `<i class="${i === tab ? "on" : ""}">${m(d)}</i>`).join("")}</div><div class="ggr">${["hat_rocket", "hat_crown", "pet_cat", "hat_ufo", "pet_fox", "hat_witch", "pet_slime", "hat_saturn", "pet_endy", "hat_halo"].map((x, i) => `<i class="${i === hit ? "on" : ""}">${m({ m: x })}</i>`).join("")}</div><b class="ptr${hit != null ? " grid" : ""}"></b></div>`;
const get = (...L) => `<div class="gain">${L.map(([n, t], i) => `<p style="--i:${i}"><b>+${n}</b><i class="coin"></i><span>${t}</span></p>`).join("")}</div>`;
/* každý návod: [id, název, obrázek, kroky [text, obrazovka, postava, pozadí]] – všechno ověřené podle pluginu */
const T = [
  ["obleceni", "Obleč si kosmetiku", { m: "hat_crown" }, [
    ["V lobby vezmi do ruky pátou věc na liště a klikni pravým. Funguje i <code>/kosmetika</code>.", bar(4, { m: "star_shard" }, "Kosmetika"), {}, "satna"],
    ["Vlevo vyber, co chceš: stopy, čepice, balónky nebo aury.", menu(1), {}, "satna"],
    ["Klikni na věc. Zaplatíš mincemi a hned ji máš na sobě.", menu(1, 4), { hat: "pet_fox", emote: "cheer" }, "satna"],
    ["Když na ni klikneš znovu, zase ji sundáš. Pořád je ale tvoje.", menu(1, 4), {}, "satna"]]],
  ["emoty", "Zahraj emote", { emo: "dance" }, [
    ["Otevři chat a napiš <code>/emote</code>. Ukáže se menu se všemi.", chat("/emote"), {}, "louka"],
    ["Nebo rovnou napiš, který chceš.", chat("/emote dance"), { emote: "dance" }, "louka"],
    ["Jde to v lobby a v čekárně na hru, vždycky po třech vteřinách.", chat("/emote fly"), { emote: "fly" }, "louka"]]],
  ["mince", "Vydělej Mars Coiny", { m: "hat_ufo" }, [
    ["Hraj minihry. Mince dostaneš i za prohru.", get([25, "za výhru"], [5, "za dohranou hru"], [2, "za každého vyřazeného, nejvýš 10krát"]), { emote: "cheer" }, "mars"],
    ["Napiš <code>/ukoly</code> a splň denní úkoly. Když je dáš všechny, je tu bonus.", get([100, "za všechny denní úkoly"]), { emote: "gg" }, "mars"],
    ["Každý den si vezmi odměnu přes <code>/odmena</code>. Mince jsou i za nový level.", get([20, "za nový level"]), { emote: "love" }, "mars"]]],
  ["bedna", "Otevři bednu", { m: "crate" }, [
    ["Kup klíč v <code>/obchod</code> nebo tady na webu.", chat("/obchod"), {}, "satna"],
    ["Bedny stojí v lobby vlevo od spawnu. Levým klikem se podíváš, co v nich je.", `<div class="big3">${m({ m: "crate_common" })}${m({ m: "crate_rare" })}${m({ m: "crate" })}</div>`, { trail: "HAPPY" }, "satna"],
    ["Vezmi klíč do ruky a klikni na bednu pravým.", `<div class="big3 one">${m({ m: "crate" })}</div><div class="mouse r" aria-hidden="true"></div>`, { emote: "clap" }, "satna"]]],
  ["web", "Nakupuj z webu", { m: "hat_satellite" }, [
    ["Připoj se na server a napiš <code>/web</code>.", chat("/web"), {}, "louka"],
    ["Dostaneš šestimístný kód. Platí 5 minut a nikomu ho neukazuj.", '<div class="code6"><span>Kód pro přihlášení na webu</span><b>4 8 2 9 1 7</b></div>', {}, "louka"],
    ["Nahoře na webu klikni na Přihlásit a opiš jméno a kód.", '<div class="code6"><span>Jméno v Minecraftu</span><b>Steve</b><span>Kód ze hry</span><b>482917</b></div>', { emote: "hi" }, "louka"],
    ["Teď můžeš kupovat a oblékat se odsud. Musíš být zrovna ve hře.", "", { hat: "hat_crown", balloon: "balloon_gold", emote: "cheer" }, "louka"]]],
  ["holub", "Získej holuba", { m: "pet_pigeon" }, [
    ["Najdi v lobby vesmírného bezdomovce. Sedí u sudu s ohněm.", "", { npc: "beggar" }, "mars"],
    ["Klikni na něj. Dáš mu 5 mincí.", '<div class="gain"><p><b>−5</b><i class="coin"></i><span>pro bezdomovce</span></p></div><div class="mouse r" aria-hidden="true"></div>', { npc: "beggar" }, "mars"],
    ["Holub ti sedne na hlavu a zůstane tvůj napořád.", "", { hat: "pet_pigeon", emote: "love" }, "mars"]]],
];
const LEN = 5.2; let t = 0, k = 0, t0 = 0, hold = false, s = scene();
function step(n, user) { k = n; t0 = performance.now() / 1000; s = scene(); if (user) hold = false; const [text, hud, , bg] = T[t][3][k]; void text; $("tuSt").dataset.bg = bg; $("tuHud").innerHTML = hud; live($("tuHud")); document.querySelectorAll("#tuSteps li").forEach((l, i) => { l.classList.toggle("on", i === k); l.classList.toggle("done", i < k); }); }
function pick(n) { t = n; $("tuTitle").textContent = T[n][1]; $("tuSteps").innerHTML = T[n][3].map(([x], i) => `<li><button data-step="${i}"><b>${i + 1}</b><span>${x}</span></button></li>`).join(""); document.querySelectorAll("#tuList button").forEach((b, i) => b.classList.toggle("on", i === n)); step(0); }
export const tutorCards = (ids) => T.map((x, i) => [x, i]).filter(([x]) => !ids || ids.includes(x[0])).map(([x, i]) => `<a class="tcard" href="#navody" data-tut="${i}">${m(x[2])}<span><b>${x[1]}</b><small>${x[3].length} kroky</small></span></a>`).join("");
export function startTutor() {
  $("tuList").innerHTML = T.map((x, i) => `<button data-t="${i}">${m(x[2])}<span>${x[1]}</span></button>`).join(""); live($("tuList")); pick(0);
  $("wdTut").innerHTML = tutorCards(["obleceni", "emoty", "holub"]); live($("wdTut"));
  $("navody").addEventListener("click", (e) => { const a = e.target.closest("[data-t]"), b = e.target.closest("[data-step]"); if (a) { pick(+a.dataset.t); if (innerWidth < 860) $("tuSt").scrollIntoView({ behavior: calm ? "instant" : "smooth", block: "center" }); } else if (b) step(+b.dataset.step, true); });
  document.addEventListener("click", (e) => { const a = e.target.closest("[data-tut]"); if (a) pick(+a.dataset.tut); });
  const cv = $("tuCv"); onFrame(cv, (now) => {
    const z = fitCanvas(cv, 2); if (!z) return; const p = Math.min(1, (now - t0) / LEN), st = T[t][3][k][2]; $("tuSteps").style.setProperty("--p", p);
    if (p >= 1 && !hold && !calm) { if (k + 1 < T[t][3].length) step(k + 1); else if (now - t0 > LEN + 1.6) step(0); return; }
    const delay = k && st.emote ? .9 : .5, wide = z[0] / z[1] > 1.3;
    if (drawScene(cv.getContext("2d"), z[0], z[1], z[2], { ...st, hat: st.hat && now - t0 > 1.3 ? st.hat : st.npc ? null : T[t][3][k - 1]?.[2].hat && T[t][0] === "obleceni" && now - t0 < 1.3 ? T[t][3][k - 1][2].hat : null, emote: now - t0 > delay ? st.emote : null, loop: true, yaw: 26, pitch: 8, fit: wide ? 58 : 66, base: .86, shift: st.npc ? 0 : -.34 }, s, now)) cv.classList.add("on");
  });
}
