package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hlasový chat v prohlížeči bez modů a bez UDP portu.
 * Hráč napíše /hlas, klikne na odkaz (přes HTTPS tunel), povolí mikrofon. Zvuk jde přímo mezi prohlížeči (WebRTC),
 * server jen předává domluvu spojení a každých pár tiků posílá, kdo je blízko a jak hlasitě ho slyšet.
 */
public final class Voice implements Listener {
    private static final double RANGE = 48;
    private static final long STALE = 8000;   // prohlížeč, který se 8 s neozval, je pryč
    private final SquareStar pl;
    private final SecureRandom rnd = new SecureRandom();
    /** token z odkazu -> hráč */
    private final Map<String, UUID> tokens = new ConcurrentHashMap<>();
    private final Map<UUID, Client> clients = new ConcurrentHashMap<>();
    /** pozice hráčů, obnovuje hlavní vlákno (webové vlákno nesmí sahat do světa) */
    private volatile Map<UUID, double[]> pos = Map.of();
    private volatile Map<UUID, String> names = Map.of();

    private static final class Client {
        final UUID id; final String token; volatile long seen; volatile boolean muted;
        final Queue<JsonObject> inbox = new java.util.concurrent.ConcurrentLinkedQueue<>();
        Client(UUID id, String token) { this.id = id; this.token = token; }
    }

    public Voice(SquareStar pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::snapshot, 20, 4);
    }

    /** /hlas – pošle hráči jeho osobní odkaz */
    public void link(Player p) {
        String base = pl.getConfig().getString("voice.url", "");   // vlastní stálá HTTPS adresa, jinak Cloudflare tunel
        if (base == null || base.isBlank()) base = pl.tunnel != null ? pl.tunnel.url : null;
        if (base != null && base.endsWith("/")) base = base.substring(0, base.length() - 1);
        boolean en = Lang.en(p);
        if (base == null) { U.msg(p, en ? "&cVoice chat is starting, try again in a minute." : "&cHlasový chat se ještě spouští, zkus to za minutu."); return; }
        String tok = tokens.entrySet().stream().filter(e -> e.getValue().equals(p.getUniqueId())).map(Map.Entry::getKey).findFirst().orElse(null);
        if (tok == null) { byte[] b = new byte[18]; rnd.nextBytes(b); tok = Base64.getUrlEncoder().withoutPadding().encodeToString(b); tokens.put(tok, p.getUniqueId()); }
        String url = base + "/hlas?t=" + tok;
        var msg = U.c(en ? "&a&l🎤 VOICE CHAT &7» " : "&a&l🎤 HLASOVÝ CHAT &7» ")
                .append(U.c(en ? "&e&n[ CLICK TO OPEN ]" : "&e&n[ KLIKNI A OTEVŘI ]").clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(url))
                        .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c(en ? "&7Opens in your browser, allow the microphone" : "&7Otevře se v prohlížeči, povol mikrofon"))));
        p.sendMessage(msg);
        U.msg(p, en ? "&7Works on PC and phone. Nearby players hear you, the further the quieter." : "&7Funguje na PC i na mobilu. Slyší tě hráči poblíž – čím dál, tím tišeji.");
    }

    private void snapshot() {
        Map<UUID, double[]> m = new HashMap<>(); Map<UUID, String> n = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) { Location l = p.getLocation();
            m.put(p.getUniqueId(), new double[]{l.getX(), l.getY(), l.getZ(), l.getWorld().getUID().getMostSignificantBits(), Math.toRadians(l.getYaw())});
            n.put(p.getUniqueId(), p.getName()); }
        pos = m; names = n;
        long now = System.currentTimeMillis();
        for (Client c : clients.values()) if (now - c.seen > STALE) clients.remove(c.id);
        // ikonka nad hotbarem: kdo je připojený a jestli ho někdo slyší
        if (Bukkit.getCurrentTick() % 40 == 0) for (Client c : clients.values()) { Player p = Bukkit.getPlayer(c.id); if (p == null) continue;
            int near = near(c.id).size(); boolean en = Lang.en(p);
            p.sendActionBar(U.c(c.muted ? (en ? "&c🎤 muted" : "&c🎤 ztlumeno") : "&a🎤 " + (en ? "voice on" : "hlas zapnutý") + " &8| &7" + near + (en ? " nearby" : " poblíž"))); }
    }

    /** připojení hráči v dosahu a hlasitost 0–1 */
    private Map<UUID, Double> near(UUID me) {
        Map<UUID, Double> out = new HashMap<>(); double[] a = pos.get(me); if (a == null) return out;
        for (Client c : clients.values()) { if (c.id.equals(me)) continue; double[] b = pos.get(c.id); if (b == null || b[3] != a[3]) continue;
            double d = Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
            if (d <= RANGE + 8) out.put(c.id, c.muted ? 0 : Math.max(0, Math.min(1, 1 - (d - 4) / (RANGE - 4)))); }
        return out;
    }

    public void register(HttpServer http) {
        http.createContext("/hlas", ex -> {
            if (!"GET".equals(ex.getRequestMethod())) { send(ex, 405, "text/plain", new byte[0]); return; }
            byte[] page; try (var in = pl.getResource("web/voice.html")) { page = in.readAllBytes(); }
            send(ex, 200, "text/html; charset=utf-8", page);
        });
        http.createContext("/hlas/api", ex -> {
            try {
                JsonObject req = JsonParser.parseString(new String(ex.getRequestBody().readNBytes(64 * 1024), StandardCharsets.UTF_8)).getAsJsonObject();
                UUID me = tokens.get(req.get("t").getAsString());
                if (me == null || !"POST".equals(ex.getRequestMethod())) { send(ex, 403, "application/json", "{\"error\":\"link\"}".getBytes(StandardCharsets.UTF_8)); return; }
                Client c = clients.computeIfAbsent(me, u -> new Client(u, req.get("t").getAsString()));
                c.seen = System.currentTimeMillis();
                if (req.has("muted")) c.muted = req.get("muted").getAsBoolean();
                // domluva spojení (offer/answer/ice) jen mezi hráči, kteří jsou blízko u sebe
                if (req.has("send")) for (var el : req.getAsJsonArray("send")) { JsonObject s = el.getAsJsonObject();
                    UUID to; try { to = UUID.fromString(s.get("to").getAsString()); } catch (Exception e) { continue; }
                    Client tc = clients.get(to); if (tc == null || tc.inbox.size() > 200) continue;
                    s.addProperty("from", me.toString()); s.remove("to"); tc.inbox.add(s); }
                JsonObject res = new JsonObject();
                res.addProperty("me", me.toString()); res.addProperty("name", names.getOrDefault(me, "?"));
                res.addProperty("online", Bukkit.getPlayer(me) != null);
                JsonArray peers = new JsonArray(); double[] mp = pos.get(me);
                for (var e : near(me).entrySet()) { JsonObject o = new JsonObject(); o.addProperty("id", e.getKey().toString()); o.addProperty("name", names.getOrDefault(e.getKey(), "?"));
                    o.addProperty("vol", Math.round(e.getValue() * 100) / 100.0);
                    double[] op = pos.get(e.getKey());   // směr zvuku: vlevo/vpravo podle toho, kam se hráč dívá
                    if (mp != null && op != null) { double dx = op[0] - mp[0], dz = op[2] - mp[2], len = Math.max(1e-6, Math.hypot(dx, dz));   // pravá ruka hráče míří na (-cos yaw, -sin yaw)
                        o.addProperty("pan", Math.round((-dx * Math.cos(mp[4]) - dz * Math.sin(mp[4])) / len * 100) / 100.0); }
                    peers.add(o); }
                res.add("peers", peers);
                JsonArray in = new JsonArray(); JsonObject m; int k = 0; while (k++ < 100 && (m = c.inbox.poll()) != null) in.add(m);
                res.add("signals", in);
                send(ex, 200, "application/json; charset=utf-8", res.toString().getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) { send(ex, 400, "application/json", "{\"error\":\"bad\"}".getBytes(StandardCharsets.UTF_8)); }
        });
    }

    @EventHandler public void quit(PlayerQuitEvent e) { clients.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) U.msg(p, Lang.en(p) ? "&7🎤 Voice chat without mods: &e/hlas" : "&7🎤 Hlasový chat bez modů: &e/hlas"); }, 20 * 25);
    }

    private static void send(HttpExchange ex, int code, String type, byte[] body) {
        try (ex) { ex.getResponseHeaders().add("Content-Type", type); ex.getResponseHeaders().add("Cache-Control", "no-store");
            ex.sendResponseHeaders(code, body.length == 0 ? -1 : body.length); if (body.length > 0) ex.getResponseBody().write(body); } catch (Exception ignored) { }
    }
}
