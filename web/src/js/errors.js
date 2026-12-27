// Chybové obrazovky: řeknou, co se stalo, jestli jsi o něco přišel a co s tím.
import { $, esc } from "./util.js";
import { scene, drawScene, fitCanvas, onFrame } from "./wear3d.js";

/* druh: [kód, nadpis, text, co dělat, tlačítka [popis, akce], postava] */
const E = {
  platba: ["Platba", "Platba neprošla", "Nic se ti neodečetlo a nic jsi nedostal.", ["Mince získáš za každou odehranou hru, nejvíc za výhru.", "Každý den tě čeká odměna a tři úkoly."], [["Jak vydělat mince", "#navody"], ["Zpátky", ""]], { hat: "pet_raccoon", emote: "dead" }],
  prihlaseni: ["Přihlášení", "Přihlášení neprošlo", "Kód je špatný, nebo už vypršel. Platí jen 5 minut.", ["Ve hře napiš znovu <code>/web</code> a dostaneš nový.", "Jméno piš přesně jako v Minecraftu."], [["Zkusit znovu", "login"], ["Zpátky", ""]], { hat: "oxygen_helmet", emote: "rage" }],
  relace: ["Přihlášení", "Přihlášení vypršelo", "Web už tě nepoznává. O věci ani mince nepřijdeš, všechno je uložené na serveru.", ["Ve hře napiš <code>/web</code> a přihlas se novým kódem."], [["Přihlásit se", "login"], ["Zpátky", ""]], { hat: "hat_halo", emote: "hi" }],
  server: ["Server", "Server neodpovídá", "Web se teď nedovolá na server. Prohlížet a zkoušet můžeš všechno, nakupovat ne.", ["Ve hře koupíš klíče přes <code>/obchod</code> a oblečení přes <code>/kosmetika</code>.", "Web to zkouší znovu sám."], [["Kopírovat IP", "ip"], ["Zpátky", ""]], { hat: "hat_satellite", emote: "sleep" }],
  hra: ["Minecraft", "Nejsi na serveru", "Kupovat a oblékat se jde, jen když jsi zrovna ve hře. Věci ti pak přijdou rovnou k postavě.", ["Připoj se na server a zkus to znovu."], [["Kopírovat IP", "ip"], ["Zpátky", ""]], { hat: "hat_rocket", emote: "rocket" }],
  nabor: ["Nábor", "Přihláška neodešla", "Nic jsi neztratil. Všechno, co jsi vyplnil, máš pořád uložené v prohlížeči.", [], [["Zpátky k přihlášce", ""]], { hat: "hat_alien", emote: "sleep" }],
  404: ["404", "Tady nic není", "Tahle stránka neexistuje, nebo ji odnesl meteorit.", [], [["Na hlavní stránku", "#top"], ["Do obchodu", "#obchod"]], { hat: "hat_ufo", emote: "spin" }],
};
let cur = null, back = null, s = scene();
export function showError(kind, o = {}) {
  const e = E[kind] || E[404], box = $("err"); cur = e; back = document.activeElement; s = scene();
  const text = o.unsure ? "Server neodpověděl včas, takže nevíme, jestli nákup prošel." : o.net ? "Web se nedovolal na server, takže kód nešlo ověřit." : e[2], tips = o.unsure ? ["Než to zkusíš znovu, mrkni ve hře na <code>/mince</code>, jestli ti něco neubylo."] : o.net ? ["Zkus to za chvíli znovu. Kód platí 5 minut."] : e[3];
  $("errIn").innerHTML = `<b class="ecode">${e[0]}</b><h2 id="errT">${e[1]}</h2>${o.msg ? `<p class="ewhy">${esc(o.msg)}</p>` : ""}<p>${text}</p>${tips.length ? `<ul>${tips.map((t) => `<li>${t}</li>`).join("")}</ul>` : ""}<div class="ebtn">${e[4].map(([n, a], i) => `<button class="gbtn${i ? " ghost" : ""}" data-err="${a}">${n}</button>`).join("")}</div>`;
  box.classList.add("on"); document.body.classList.add("noscroll"); box.querySelector(".gbtn").focus({ preventScroll: true });
}
function hide() { $("err").classList.remove("on"); document.body.classList.remove("noscroll"); cur = null; if (/^#chyba-/.test(location.hash) || (location.hash && !document.getElementById(location.hash.slice(1)))) history.replaceState(null, "", location.pathname + location.search); back?.focus?.({ preventScroll: true }); }
export function startErrors(login) {
  const cv = $("errCv"); onFrame(cv, (now) => { if (!cur) return; const z = fitCanvas(cv, 2); if (z && drawScene(cv.getContext("2d"), z[0], z[1], z[2], { hat: cur[5].hat, emote: cur[5].emote, loop: true, yaw: cur[5].emote === "sleep" ? 62 : 24 + Math.sin(now * .5) * 14, pitch: 10, fit: 56, base: .84 }, s, now)) cv.classList.add("on"); });
  $("err").addEventListener("click", (e) => {
    const b = e.target.closest("[data-err]"); if (!b && e.target !== $("err")) return; const a = b?.dataset.err; hide();
    if (a === "login") login(); else if (a === "ip") document.querySelector('[data-action="copy-ip"]').click(); else if (a) location.hash = a;
  });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape" && cur) hide(); });
  addEventListener("hashchange", () => { if (cur && document.getElementById(location.hash.slice(1))) hide(); });
}
