// Opravdový chat z webu do hry: přihlášení kódem z /ss web (plugin vydá token), zprávy přes /api/chat.
const esc = (t) => String(t ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const store = { get(k) { try { return localStorage.getItem(k); } catch { return null; } }, set(k, v) { try { v == null ? localStorage.removeItem(k) : localStorage.setItem(k, v); } catch { /* bez úložiště */ } } };

export function startChat(box, cfg) {
  if (box.dataset.on) return; box.dataset.on = 1;
  const base = cfg.apiBase || "";
  if (cfg.demo) { box.innerHTML = `<div class="wc-head">💬 Chat se serverem</div><p class="wc-note">V tomhle náhledu není připojený server. Na živém webu se přihlásíš kódem ze hry (<b>/ss web</b>) a píšeš rovnou do chatu na serveru.</p>`; return; }
  let token = store.get("ss_web_token"), me = store.get("ss_web_name"), since = 0, timer = null;
  const login = (err) => {
    box.innerHTML = `<div class="wc-head">💬 Chat se serverem</div>
      <form class="wc-login"><p class="wc-note">1) Ve hře napiš <b>/ss web</b><br>2) Zadej svůj nick a kód</p>
      <input name="n" placeholder="Nick" maxlength="16" autocomplete="username" required>
      <input name="c" placeholder="Kód (6 číslic)" inputmode="numeric" maxlength="6" required>
      <button>Přihlásit</button>${err ? `<p class="wc-err">${esc(err)}</p>` : ""}</form>`;
    box.querySelector("form").addEventListener("submit", async (e) => {
      e.preventDefault(); const f = e.target;
      try {
        const r = await fetch(base + "/api/login", { method: "POST", body: JSON.stringify({ name: f.n.value.trim(), code: f.c.value.trim() }) });
        const j = await r.json();
        if (!r.ok) return login(j.error || "Přihlášení se nepovedlo.");
        token = j.token; me = j.name; store.set("ss_web_token", token); store.set("ss_web_name", me); chat();
      } catch { login("Server je teď nedostupný."); }
    });
  };
  const chat = () => {
    box.innerHTML = `<div class="wc-head">💬 Chat <span>přihlášen jako <b>${esc(me)}</b> · <a href="#" class="wc-out">odhlásit</a></span></div><div class="wc-list"></div>
      <form class="wc-send"><input name="m" placeholder="Napiš zprávu do hry…" maxlength="200" autocomplete="off"><button>➤</button></form><p class="wc-err" hidden></p>`;
    const list = box.querySelector(".wc-list"), errEl = box.querySelector(".wc-err");
    box.querySelector(".wc-out").addEventListener("click", (e) => { e.preventDefault(); store.set("ss_web_token", null); token = null; clearInterval(timer); box.dataset.on = ""; login(); box.dataset.on = 1; });
    box.querySelector("form").addEventListener("submit", async (e) => {
      e.preventDefault(); const inp = e.target.m, msg = inp.value.trim(); if (!msg) return;
      try {
        const r = await fetch(base + "/api/chat", { method: "POST", body: JSON.stringify({ token, msg }) }); const j = await r.json();
        if (r.status === 401) { store.set("ss_web_token", null); return login("Přihlášení vypršelo, přihlas se znovu."); }
        if (!r.ok) { errEl.hidden = false; errEl.textContent = j.error; return; }
        errEl.hidden = true; inp.value = ""; poll();
      } catch { errEl.hidden = false; errEl.textContent = "Zprávu se nepodařilo odeslat."; }
    });
    const poll = async () => {
      try {
        const j = await (await fetch(base + "/api/chat?since=" + since, { cache: "no-store" })).json();
        for (const m of j.messages || []) {
          since = Math.max(since, m.id);
          const d = document.createElement("div"); d.className = "wc-msg" + (m.web ? " web" : "");
          d.innerHTML = `${m.web ? '<i>🌐</i>' : ""}<b>${esc(m.name)}</b> ${esc(m.msg)}`;
          list.appendChild(d);
        }
        while (list.children.length > 80) list.firstChild.remove();
        list.scrollTop = list.scrollHeight;
      } catch { /* server chvíli nedostupný */ }
    };
    poll(); clearInterval(timer); timer = setInterval(poll, 2000);
  };
  if (token) chat(); else login();
}
