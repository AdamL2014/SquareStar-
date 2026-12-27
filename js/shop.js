// Obchod: tři bedny na podstavcích ve 3D. Vybraná se otevře a ukáže, co v ní opravdu je.
import { $ } from "./util.js";
import { S, KEYS, act, can, onAccount, coin } from "./account.js";
import { toast } from "./fx.js";
import { ITEMS, pic } from "./wardrobe.js";
import { paint, fitCanvas, onFrame, live, drawItem } from "./wear3d.js";
import { qAxis, qMul, calm } from "./voxel.js";

const MODEL = { common: ["crate_common", "crate_lid_common"], rare: ["crate_rare", "crate_lid_rare"], legendary: ["crate", "crate_lid"] };
let k = 0, ang = 0, open = [0, 0, 0], sure = 0, sureT = 0, hop = 0, spin = 0, imgs = {}, drag = null;
const loot = (id) => imgs[id] ??= (() => { const i = new Image(); i.src = document.querySelector(`#shLoot [data-l="${id}"]`)?.src || `img/loot-${id}.webp`; return i; })();

function info() {
  const c = KEYS[k]; $("shopSt").style.setProperty("--c", c.c);
  $("shInfo").innerHTML = `<h3>${c.name}</h3><ul id="shLoot">${c.loot.map(([i, n, w]) => `<li style="--w:${w / 30 * 100}%">${i ? `<img src="img/loot-${i}.webp" data-l="${i}" alt="">` : "<i></i>"}<span>${n}</span><b>${w} %</b></li>`).join("")}</ul><button class="gbtn" id="shBuy"></button><small>Klíč ti přijde do inventáře. Bednu otevřeš v lobby vlevo od spawnu.</small>`; buy();
  document.querySelectorAll("#shTabs button").forEach((b, i) => { b.classList.toggle("on", i === k); b.setAttribute("aria-pressed", i === k); });
}
function buy() { const b = $("shBuy"); if (!b) return; b.classList.toggle("sure", !!sure); b.innerHTML = sure ? "Opravdu koupit?" : `Koupit klíč za ${coin(KEYS[k].price)}`; }
function pick(n) { n = (n + 3) % 3; if (n === k) return; k = n; sure = 0; info(); }

function frame(now) {
  const cv = $("shopCv"), z = fitCanvas(cv, 2); if (!z) return; const [w, h, dpr] = z, dt = Math.min(.05, now - (frame.l || now)); frame.l = now;
  let d = k * 120 - ang; d = ((d + 180) % 360 + 360) % 360 - 180; ang += d * Math.min(1, dt * 5.5); hop *= Math.exp(-dt * 5); open = open.map((o, i) => o + ((i === k && Math.abs(d) < 26 ? 1 : 0) - o) * Math.min(1, dt * 4.5));
  const wide = w > 760, at = [wide ? -17 : 0, wide ? 10 : 11, 0], F = wide ? .58 : .7, eye = [at[0] * .55, 34, -112], pr = [];
  const ok = paint(cv.getContext("2d"), w, h, dpr, eye, at, F, { sun: [.75, .66, .55], sky: [.62, .56, .62], ground: [.5, .34, .28], sunDir: [-.42, .7, -.58] }, (V) => {
    for (let i = 0; i < 3; i++) {
      const a = (i * 120 - ang) * Math.PI / 180, x = -Math.sin(a) * 47, zz = 34 - Math.cos(a) * 44, o = open[i], y = 5 + Math.sin(now * 1.5 + i * 2) * .5 * (1 - o) + (i === k ? Math.sin(Math.min(1, hop) * Math.PI) * 9 : 0), q = qAxis(0, 1, 0, .42 * (1 - o * .5) + a * .5 + (i === k ? Math.sin(now * .6) * .16 : 0));
      V.draw("b_basalt", [x, -7, zz], q, [1.75, .9, 1.75]); V.draw(i === 0 ? "b_white" : i === 1 ? "b_iron" : "b_brass", [x, 1, zz], q, [1.5, .22, 1.5]);
      const [m, lid] = MODEL[KEYS[i].id], s = 1.12, py = y + 6.4; V.draw(m, [x, py, zz], q, s);
      drawItem(V, lid, [x, py + o * 7 + Math.sin(now * 2) * .5 * o, zz + o * 3], qMul(q, qAxis(1, 0, 0, -o * .34)), s, now);
      if (o > .02) { V.draw(["g_cyan", "g_cyan", "g_lamp"][i], [x, py + 1.6, zz], q, [.66, .06 + .02 * Math.sin(now * 4), .66]); if (i === k) pr.push([x, py, zz, o]); }
    }
  }, (ctx, P, sc) => {
    const c = KEYS[k]; for (const [x, y, zz, o] of pr) { const b = P([x, y + 6, zz]), L = c.loot.filter((l) => l[0]), g = ctx.createRadialGradient(b[0], b[1], 4, b[0], b[1], 150 * sc); g.addColorStop(0, "#fff3c866"); g.addColorStop(1, "#fff3c800"); ctx.globalCompositeOperation = "lighter"; ctx.fillStyle = g; ctx.globalAlpha = o; ctx.fillRect(b[0] - 170 * sc, b[1] - 170 * sc, 340 * sc, 340 * sc); ctx.globalCompositeOperation = "source-over";
      L.map((l, i) => { const a = now * .55 + i / L.length * 6.283; return { l, a, z: Math.sin(a) }; }).sort((p, q) => p.z - q.z).forEach(({ l, a, z: zd }) => { const im = loot(l[0]); if (!im.complete || !im.width) return; const p = P([x + Math.cos(a) * 15 * o, y + 13 + o * 9 + Math.sin(now * 1.6 + a) * 1.4, zz - zd * 9]), s = (44 + zd * 9) * sc * o; ctx.globalAlpha = o * (.82 + zd * .18); ctx.drawImage(im, p[0] - s / 2, p[1] - s / 2 * im.height / im.width, s, s * im.height / im.width); }); ctx.globalAlpha = 1; }
  });
  if (ok) cv.classList.add("on");
}
export function startShop() {
  $("shTabs").innerHTML = KEYS.map((c, i) => `<button data-i="${i}" style="--c:${c.c}"><canvas class="m3" data-m="${MODEL[c.id][0]}" aria-hidden="true"></canvas><span>${c.name.replace(" bedna", "")}</span></button>`).join("");
  const top = ["hat:PET_FOX", "hat:CROWN", "aura:GALAXY", "hat:PET_CTHULHU", "balloon:PURPLE", "trail:RAINBOW", "hat:ROCKET", "hat:PET_CAT"].map((id) => ITEMS.find((i) => i.id === id));
  $("shopCos").innerHTML = top.map((it) => `<a class="wc" href="#kosmetika" data-try="${it.id}" style="--rc:${{ e: "#8a4fd0", l: "#d3941f", v: "#3f9a4a", b: "#8d8178" }[it.r]}"><span class="wc-art">${pic(it)}</span><b>${it.n}</b><span class="wc-foot">${coin(it.price)}</span></a>`).join("");
  info(); live($("obchod")); onFrame($("shopCv"), frame); onAccount.push(buy);
  $("shopCos").addEventListener("click", (e) => { const a = e.target.closest("[data-try]"); if (a) setTimeout(() => document.querySelector(`#wdGrid [data-v="${a.dataset.try}"]`)?.click(), 60); });
  const cv = $("shopCv"); cv.addEventListener("pointerdown", (e) => { drag = e.clientX; }); cv.addEventListener("pointerup", (e) => { if (drag == null) return; const d = e.clientX - drag, r = cv.getBoundingClientRect(), x = (e.clientX - r.left) / r.width; drag = null; if (Math.abs(d) > 30) pick(k + (d < 0 ? 1 : -1)); else if (x < (r.width > 760 ? .22 : .3)) pick(k + 2); else if (x > (r.width > 760 ? .56 : .7)) pick(k + 1); else hop = 1; });
  $("obchod").addEventListener("click", async (e) => {
    const t = e.target.closest("#shTabs button"); if (t) return pick(+t.dataset.i); if (!e.target.closest("#shBuy")) return; const c = KEYS[k];
    if (can() !== "ok") { act("key", c.id, c); return; } clearTimeout(sureT); if (!sure) { sure = 1; buy(); sureT = setTimeout(() => { sure = 0; buy(); }, 3500); return; }
    sure = 0; if (await act("key", c.id, c)) { hop = 1; toast("Koupeno! Klíč máš ve hře v inventáři"); } buy();
  });
  document.addEventListener("keydown", (e) => { if (document.body.dataset.page === "obchod" && !e.target.closest("input")) { if (e.key === "ArrowRight") pick(k + 1); if (e.key === "ArrowLeft") pick(k + 2); } });
}
