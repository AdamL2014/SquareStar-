// Živá mapa lobby: obrázek lobby shora (plugin ho vykreslí z bloků: /api/lobbymap.png) a na něm hlavy hráčů,
// kteří jsou právě v lobby. Pozice chodí v /api/status (players[].lobby = {x, z, yaw}); mezi aktualizacemi se plynule posouvají.
import { pixelHead } from "./util.js";
import { startMap3D } from "./map3d.js";
import { demo3d } from "./map3d_demo.js";
import { startChat } from "./webchat.js";

export function startLobbyMap(cfg) {
  const cv = document.getElementById("lobbyMap"), tip = document.getElementById("lmapTip"), cnt = document.getElementById("lmapCount");
  if (!cv) return { update() {} };
  const ctx = cv.getContext("2d");
  let R = 80, bg = null, hover = null, lastT = performance.now(), gap = 1500;
  const P = new Map();                                   // name -> {x, z, tx, tz, yaw, rank}
  const heads = new Map();

  // pozadí: skutečná mapa z pluginu, v náhledu (demo) vlastní vykreslená podle lobby
  function loadBg() {
    if (cfg.demo) { bg = demoMap(); return; }
    const img = new Image(); img.crossOrigin = "anonymous";
    img.onload = () => { bg = img; };
    img.onerror = () => { bg = demoMap(); };
    img.src = (cfg.apiBase || "") + "/api/lobbymap.png?t=" + Math.floor(Date.now() / 600000);
  }
  loadBg(); setInterval(loadBg, 600000);

  function head(name) {
    if (heads.has(name)) return heads.get(name);
    const i = new Image(); i.crossOrigin = "anonymous"; i.src = pixelHead(name); heads.set(name, i); return i;
  }

  let update = function (d) {
    if (!d) return;
    if (d.lobbyMapR) R = d.lobbyMapR;
    if (!update._bg && !cfg.demo) { update._bg = 1; loadBg(); }   // adresa serveru (tunel) je známá až teď
    const now = performance.now(); gap = Math.max(400, Math.min(5000, now - lastT)); lastT = now;
    const seen = new Set();
    for (const p of d.players || []) {
      if (!p.lobby) continue;
      seen.add(p.name);
      const o = P.get(p.name);
      if (o) { o.fx = o.x; o.fz = o.z; o.tx = p.lobby.x; o.tz = p.lobby.z; o.yaw = p.lobby.yaw; o.t0 = now; o.rank = p.rankColor; }
      else P.set(p.name, { x: p.lobby.x, z: p.lobby.z, fx: p.lobby.x, fz: p.lobby.z, tx: p.lobby.x, tz: p.lobby.z, yaw: p.lobby.yaw, t0: now, rank: p.rankColor, born: now });
    }
    for (const n of [...P.keys()]) if (!seen.has(n)) P.delete(n);
    if (cnt) cnt.textContent = P.size === 1 ? "1 hráč v lobby" : P.size + (P.size >= 2 && P.size <= 4 ? " hráči v lobby" : " hráčů v lobby");
  }

  function frame(now) {
    const W = cv.clientWidth, H = cv.clientHeight, dpr = Math.min(2, devicePixelRatio || 1);
    if (W && H) {
      if (cv.width !== W * dpr || cv.height !== H * dpr) { cv.width = W * dpr; cv.height = H * dpr; }
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0); ctx.clearRect(0, 0, W, H);
      const V = Math.min(R, 62), S = Math.min(W, H), k = S / (V * 2 + 1), ox = (W - S) / 2 - (R - V) * k, oy = (H - S) / 2 - (R - V) * k, full = (R * 2 + 1) * k;
      const toPx = (x, z) => [ox + (x + R) * k, oy + (z + R) * k];
      ctx.imageSmoothingEnabled = false;
      if (bg) ctx.drawImage(bg, ox, oy, full, full);
      // mřížka radaru
      ctx.strokeStyle = "rgba(255,255,255,.07)"; ctx.lineWidth = 1;
      const mx = ox + full / 2, my = oy + full / 2;
      for (let r = 20; r <= V; r += 20) { ctx.beginPath(); ctx.arc(mx, my, r * k, 0, 6.283); ctx.stroke(); }
      const sweep = (now / 2400) % 1 * 6.283;
      const g = ctx.createConicGradient ? ctx.createConicGradient(sweep, mx, my) : null;
      if (g) { g.addColorStop(0, "rgba(255,160,60,.18)"); g.addColorStop(.08, "rgba(255,160,60,0)"); g.addColorStop(1, "rgba(255,160,60,0)"); ctx.fillStyle = g; ctx.beginPath(); ctx.arc(mx, my, V * k, 0, 6.283); ctx.fill(); }
      hover = null;
      const hs = Math.max(14, Math.min(24, S / 22));
      for (const [name, p] of P) {
        const t = Math.min(1, (now - p.t0) / gap), e = t * t * (3 - 2 * t);
        p.x = p.fx + (p.tx - p.fx) * e; p.z = p.fz + (p.tz - p.fz) * e;
        const [x, y] = toPx(p.x, p.z), pop = Math.min(1, (now - p.born) / 300);
        // směr pohledu
        const a = (p.yaw + 90) * Math.PI / 180;
        ctx.fillStyle = "rgba(255,255,255,.75)";
        ctx.beginPath(); ctx.moveTo(x + Math.cos(a) * hs * .95, y + Math.sin(a) * hs * .95); ctx.lineTo(x + Math.cos(a + 2.5) * hs * .55, y + Math.sin(a + 2.5) * hs * .55); ctx.lineTo(x + Math.cos(a - 2.5) * hs * .55, y + Math.sin(a - 2.5) * hs * .55); ctx.fill();
        // pulz
        ctx.strokeStyle = p.rank || "#ffb347"; ctx.globalAlpha = .5 * (1 - (now / 1400 + name.length * .1) % 1); ctx.lineWidth = 2;
        ctx.beginPath(); ctx.arc(x, y, hs * (.6 + ((now / 1400 + name.length * .1) % 1) * .8), 0, 6.283); ctx.stroke(); ctx.globalAlpha = 1;
        const s = hs * pop, im = head(name);
        ctx.fillStyle = p.rank || "#ffb347"; ctx.fillRect(x - s / 2 - 2, y - s / 2 - 2, s + 4, s + 4);
        if (im.complete && im.width) ctx.drawImage(im, x - s / 2, y - s / 2, s, s);
        if (mouse && Math.hypot(mouse[0] - x, mouse[1] - y) < hs * .8) hover = { name, x, y };
      }
      if (hover && tip) { tip.textContent = hover.name; tip.style.transform = `translate(${hover.x}px, ${hover.y - hs - 8}px) translate(-50%, -100%)`; tip.style.opacity = 1; }
      else if (tip) tip.style.opacity = 0;
    }
    requestAnimationFrame(frame);
  }
  let mouse = null;
  cv.addEventListener("pointermove", (e) => { const r = cv.getBoundingClientRect(); mouse = [e.clientX - r.left, e.clientY - r.top]; });
  cv.addEventListener("pointerleave", () => { mouse = null; });
  requestAnimationFrame(frame);
  // 3D mapa = vlastní WebGL prohlížeč (map3d.js), data z pluginu
  const box = cv.parentElement, b3 = document.getElementById("lmap3d");
  let v3 = null, lastPlayers = [];
  document.querySelectorAll("[data-lmap]").forEach((btn) => btn.addEventListener("click", async () => {
    const three = btn.dataset.lmap === "3d";
    document.querySelectorAll("[data-lmap]").forEach((o) => o.classList.toggle("on", o === btn));
    box.hidden = three; b3.hidden = !three;
    if (three && !b3.dataset.on) {
      b3.dataset.on = 1;
      b3.innerHTML = `<div class="m3d-bar"><span class="m3d-logo">SQUARE<b>STAR</b></span><span class="m3d-sub">Živá 3D mapa lobby</span><span class="m3d-btns"><button data-m3d="top" class="on" title="Pohled shora">🛰 Shora</button><button data-m3d="walk" title="Procházka po lobby">🚶 Procházka</button><button data-m3d="chat" title="Chat">💬 Chat</button><button data-m3d="reset" title="Výchozí pohled">⟲</button><button data-m3d="full" title="Celá obrazovka">⛶</button></span></div><div class="m3d-host"><div class="m3d-load">Načítám 3D mapu…</div></div><div class="m3d-chat" hidden></div><div class="m3d-help" data-top="Táhni = otáčení · kolečko / dva prsty = přiblížení · pravé tlačítko = posun · dvojklik = přiblížit" data-walk="WASD / šipky = chůze · táhni myší = rozhlížení · mezerník = skok · Shift = běh">Táhni = otáčení · kolečko / dva prsty = přiblížení · pravé tlačítko = posun · dvojklik = přiblížit</div>`;
      const host = b3.querySelector(".m3d-host");
      v3 = await startMap3D(host, { ...cfg, demo3d }, cfg.demo ? demo3d : null);
      host.querySelector(".m3d-load")?.remove();
      if (v3) { v3.setPlayers(lastPlayers); window.__m3d = v3; }
      const help = b3.querySelector(".m3d-help"), chatBox = b3.querySelector(".m3d-chat");
      const mode = (w) => { v3?.setWalk(w); b3.querySelector('[data-m3d="top"]').classList.toggle("on", !w); b3.querySelector('[data-m3d="walk"]').classList.toggle("on", w); help.textContent = w ? help.dataset.walk : help.dataset.top; };
      b3.addEventListener("click", (e) => {
        const a = e.target.closest("[data-m3d]")?.dataset.m3d;
        if (a === "reset") { v3?.reset(); mode(false); }
        if (a === "top") mode(false);
        if (a === "walk") mode(true);
        if (a === "chat") { chatBox.hidden = !chatBox.hidden; e.target.closest("button").classList.toggle("on", !chatBox.hidden); if (!chatBox.hidden) startChat(chatBox, cfg); }
        if (a === "full") (document.fullscreenElement ? document.exitFullscreen() : b3.requestFullscreen?.());
      });
    }
  }));
  const upd2 = update;
  update = (d) => { upd2(d); lastPlayers = d?.players || []; v3?.setPlayers(lastPlayers); };
  return { update };
}

/** náhled bez serveru: kulaté marsovské náměstí s cestami a skleněnou kopulí (stejné rozvržení jako lobby) */
function demoMap() {
  const N = 161, c = document.createElement("canvas"); c.width = c.height = N; const x = c.getContext("2d");
  const img = x.createImageData(N, N), r = (a) => { let s = Math.sin(a * 12.9898) * 43758.5453; return s - Math.floor(s); };
  for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) {
    const dx = i - 80, dz = j - 80, d = Math.hypot(dx, dz), o = (j * N + i) * 4;
    let col = null;
    if (d < 56) {
      const n = r(i * 31 + j * 17);
      col = n < .5 ? [216, 127, 51] : n < .8 ? [190, 105, 40] : [150, 80, 35];
      if ((Math.abs(dx) < 2 || Math.abs(dz) < 2) && d > 16 && d < 46) col = Math.abs(dx) < 1 || Math.abs(dz) < 1 ? [235, 235, 235] : [25, 25, 25];
      if (d < 16) { const t = d / 16; col = [Math.round(120 - 40 * t), Math.round(170 - 30 * t), 255]; if (d < 4.5) col = [245, 245, 245]; }
      for (const [px, pz, cc] of [[-40, 30, [60, 40, 40]], [36, -30, [60, 40, 40]], [-28, -36, [240, 240, 245]], [30, 30, [180, 180, 185]], [-34, 8, [140, 110, 70]], [12, -40, [140, 70, 200]], [-22, 22, [140, 70, 200]]])
        if (Math.hypot(dx - px, dz - pz) < 4.5) col = cc;
    }
    if (col) { img.data[o] = col[0]; img.data[o + 1] = col[1]; img.data[o + 2] = col[2]; img.data[o + 3] = 255; }
  }
  x.putImageData(img, 0, 0);
  return c;
}
