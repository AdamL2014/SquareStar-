package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opravdové přihlášení na webu přes Minecraft a chat z webu do hry.
 * 1) Ve hře napíšeš /ss web -> dostaneš 6místný kód (platí 5 minut).
 * 2) Na webu zadáš nick + kód -> POST /api/login vrátí token (platí 30 dní, uloží se do squarestar-data/web-tokens.yml).
 * 3) POST /api/chat {token, msg} pošle zprávu do hry jako [WEB] Nick: zpráva. GET /api/chat?since=N vrátí poslední zprávy (hra i web).
 */
public final class WebChat implements Listener {
    private final SquareStar pl;
    private final SecureRandom rnd = new SecureRandom();
    private record Code(String code, UUID id, String name, long until) {}
    private final Map<String, Code> codes = new ConcurrentHashMap<>();        // jméno (malými) -> kód
    private final Map<String, String[]> tokens = new ConcurrentHashMap<>();    // token -> {uuid, jméno, platnost}
    private final Map<String, Long> lastMsg = new ConcurrentHashMap<>(), lastLogin = new ConcurrentHashMap<>();
    private final Deque<JsonObject> log = new ArrayDeque<>();
    private long seq = 0;
    private final File file;

    public WebChat(SquareStar pl) {
        this.pl = pl;
        file = pl.dataFile("web-tokens.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String t : y.getKeys(false)) if (y.getLong(t + ".until") > System.currentTimeMillis()) tokens.put(t, new String[]{y.getString(t + ".id"), y.getString(t + ".name"), String.valueOf(y.getLong(t + ".until"))});
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : tokens.entrySet()) { y.set(e.getKey() + ".id", e.getValue()[0]); y.set(e.getKey() + ".name", e.getValue()[1]); y.set(e.getKey() + ".until", Long.parseLong(e.getValue()[2])); }
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("web-tokens.yml se nepodařilo uložit: " + ex.getMessage()); }
    }

    /** /ss web – kód pro přihlášení na webu */
    public void code(Player p) {
        String c = String.format("%06d", rnd.nextInt(1_000_000));
        codes.put(p.getName().toLowerCase(Locale.ROOT), new Code(c, p.getUniqueId(), p.getName(), System.currentTimeMillis() + 5 * 60_000));
        p.sendMessage(U.c(Lang.t(p, "&6🌐 Kód pro přihlášení na webu: &e&l" + c + " &7(platí 5 minut, nikomu ho neukazuj)")));
    }

    public void register(HttpServer http) {
        http.createContext("/api/login", ex -> {
            if (pre(ex)) return;
            try {
                JsonObject b = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                String name = b.get("name").getAsString().trim(), code = b.get("code").getAsString().trim();
                String ip = ex.getRemoteAddress().getAddress().getHostAddress();
                if (System.currentTimeMillis() - lastLogin.getOrDefault(ip, 0L) < 2000) { json(ex, 429, err("Moc pokusů, zkus to za chvilku.")); return; }
                lastLogin.put(ip, System.currentTimeMillis());
                Code c = codes.get(name.toLowerCase(Locale.ROOT));
                if (c == null || c.until < System.currentTimeMillis() || !c.code.equals(code)) { json(ex, 401, err("Špatný nebo prošlý kód. Ve hře napiš /ss web.")); return; }
                codes.remove(name.toLowerCase(Locale.ROOT));
                byte[] t = new byte[24]; rnd.nextBytes(t);
                String tok = HexFormat.of().formatHex(t);
                tokens.put(tok, new String[]{c.id.toString(), c.name, String.valueOf(System.currentTimeMillis() + 30L * 24 * 3600_000)});
                save();
                JsonObject o = me(c.name); o.addProperty("token", tok);
                json(ex, 200, o);
            } catch (Exception e) { json(ex, 400, err("Špatný požadavek.")); }
        });
        http.createContext("/api/me", ex -> {
            if (pre(ex)) return;
            String[] u = auth(ex.getRequestURI().getQuery());
            if (u == null) json(ex, 401, err("Nepřihlášen.")); else json(ex, 200, me(u[1]));
        });
        http.createContext("/api/chat", ex -> {
            if (pre(ex)) return;
            if (ex.getRequestMethod().equals("POST")) {
                try {
                    JsonObject b = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                    String[] u = auth("token=" + b.get("token").getAsString());
                    if (u == null) { json(ex, 401, err("Nepřihlášen.")); return; }
                    String msg = b.get("msg").getAsString().replaceAll("[§&][0-9a-fk-orA-FK-OR]", "").replaceAll("\\p{Cntrl}", "").trim();
                    if (msg.isEmpty() || msg.length() > 200) { json(ex, 400, err("Zpráva musí mít 1–200 znaků.")); return; }
                    if (pl.mod != null && pl.mod.muted(UUID.fromString(u[0]))) { json(ex, 403, err("Máš ztlumený chat.")); return; }
                    if (System.currentTimeMillis() - lastMsg.getOrDefault(u[0], 0L) < 2500) { json(ex, 429, err("Pomaleji :) jedna zpráva za 2,5 s.")); return; }
                    lastMsg.put(u[0], System.currentTimeMillis());
                    String name = u[1];
                    Bukkit.getScheduler().runTask(pl, () -> {
                        net.kyori.adventure.text.Component line = U.c("&8[&b🌐 WEB&8] &7" + name + "&8: &f").append(net.kyori.adventure.text.Component.text(msg));
                        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(line);
                        Bukkit.getConsoleSender().sendMessage(line);
                        add(name, msg, true);
                    });
                    JsonObject ok = new JsonObject(); ok.addProperty("ok", true); json(ex, 200, ok);
                } catch (Exception e) { json(ex, 400, err("Špatný požadavek.")); }
                return;
            }
            long since = 0;
            String q = ex.getRequestURI().getQuery();
            if (q != null && q.startsWith("since=")) try { since = Long.parseLong(q.substring(6)); } catch (NumberFormatException ignored) { }
            JsonArray a = new JsonArray();
            synchronized (log) { for (JsonObject o : log) if (o.get("id").getAsLong() > since) a.add(o); }
            JsonObject o = new JsonObject(); o.add("messages", a); json(ex, 200, o);
        });
    }

    private JsonObject me(String name) {
        JsonObject o = new JsonObject(); o.addProperty("name", name);
        Player p = Bukkit.getPlayerExact(name);
        o.addProperty("online", p != null);
        if (p != null) { o.addProperty("coins", pl.coins.get(p)); o.addProperty("rank", pl.ranks.of(p).name()); }
        return o;
    }
    private String[] auth(String q) {
        if (q == null) return null;
        for (String part : q.split("&")) if (part.startsWith("token=")) {
            String[] u = tokens.get(part.substring(6));
            if (u != null && Long.parseLong(u[2]) > System.currentTimeMillis()) return u;
        }
        return null;
    }
    private void add(String name, String msg, boolean web) {
        JsonObject o = new JsonObject();
        synchronized (log) {
            o.addProperty("id", ++seq); o.addProperty("name", name); o.addProperty("msg", msg); o.addProperty("web", web); o.addProperty("time", System.currentTimeMillis());
            log.addLast(o); while (log.size() > 60) log.pollFirst();
        }
    }

    /** zprávy ze hry se ukazují i na webu */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void chat(AsyncChatEvent e) {
        add(e.getPlayer().getName(), PlainTextComponentSerializer.plainText().serialize(e.message()), false);
    }

    private static JsonObject err(String m) { JsonObject o = new JsonObject(); o.addProperty("error", m); return o; }
    /** CORS: web může běžet na jiné adrese (GitHub Pages) */
    private static boolean pre(HttpExchange ex) throws java.io.IOException {
        var h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "*"); h.set("Access-Control-Allow-Headers", "Content-Type"); h.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        if (ex.getRequestMethod().equals("OPTIONS")) { ex.sendResponseHeaders(204, -1); ex.close(); return true; }
        return false;
    }
    private static void json(HttpExchange ex, int code, JsonObject o) throws java.io.IOException {
        byte[] b = o.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream out = ex.getResponseBody()) { out.write(b); }
    }
}
