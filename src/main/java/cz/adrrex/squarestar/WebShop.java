package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Obchod, šatník a přátelé z webu – doopravdy na serveru. Přihlášení = token z {@link WebChat} (kód ze hry /web).
 * Mince i vlastněné věci má hráč uložené u sebe, takže nakupovat a oblékat jde jen když je zrovna připojený.
 * GET /api/account?token=…  -> mince, věci, co má na sobě, přátelé; POST /api/account {token, op, …} -> totéž po změně, nebo {error}.
 */
public final class WebShop {
    private final SquareStar pl;
    private final Map<String, Long> last = new ConcurrentHashMap<>();
    public WebShop(SquareStar pl) { this.pl = pl; }

    public void register(HttpServer http) {
        http.createContext("/api/account", ex -> {
            if (WebChat.pre(ex)) return;
            try {
                boolean post = ex.getRequestMethod().equals("POST");
                byte[] raw = post ? ex.getRequestBody().readNBytes(4096) : new byte[0];
                JsonObject b = post ? JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject();
                String[] u = pl.webChat.auth(post ? "token=" + str(b, "token") : ex.getRequestURI().getQuery());
                if (u == null) { WebChat.json(ex, 401, WebChat.err("Přihlášení vypršelo, přihlas se znovu.")); return; }
                if (post) { long now = System.currentTimeMillis(); if (now - last.getOrDefault(u[0], 0L) < 350) { WebChat.json(ex, 429, WebChat.err("Pomaleji, zkus to za chvilku.")); return; } last.put(u[0], now); }
                // všechno, co sahá na hráče, musí běžet v hlavním vlákně
                JsonObject out = Bukkit.getScheduler().callSyncMethod(pl, () -> handle(UUID.fromString(u[0]), u[1], b, post)).get(6, TimeUnit.SECONDS);
                WebChat.json(ex, out.has("error") ? 409 : 200, out);
            } catch (Exception e) { WebChat.json(ex, 400, WebChat.err("Špatný požadavek.")); }
        });
    }
    private static String str(JsonObject b, String k) { return b.has(k) && b.get(k).isJsonPrimitive() ? b.get(k).getAsString().trim() : ""; }

    private JsonObject handle(UUID id, String name, JsonObject b, boolean post) {
        Player p = Bukkit.getPlayer(id);
        if (post) {
            if (p == null) return WebChat.err("Nejdřív se připoj na server, pak to půjde.");
            String op = str(b, "op"), v = str(b, "id"), er = switch (op) {
                case "key" -> !v.matches("common|rare|legendary") ? "Takový klíč neexistuje." : pl.coins.buyKey(p, v) ? null : "Nemáš dost Mars Coinů.";
                case "wear", "buy" -> pl.cosmetics.web(p, v, op.equals("buy"));
                case "friend-add", "friend-accept", "friend-deny", "friend-remove" -> v.matches("[A-Za-z0-9_.]{2,20}") ? pl.friends.web(p, op.substring(7), v) : "Takové jméno neexistuje.";
                case "daily" -> { if (!pl.progress.dailyReady(p)) yield "Dnešní odměnu už máš."; pl.progress.claimDaily(p); yield null; }
                default -> "Neznámá akce.";
            };
            if (er != null) return WebChat.err(er);
        }
        JsonObject o = new JsonObject();
        o.addProperty("name", name); o.addProperty("online", p != null);
        o.addProperty("coins", p != null ? pl.coins.get(p) : pl.stats == null ? 0 : pl.stats.raw().getInt(id + ".coins"));
        if (p != null) pl.cosmetics.web(p, o);
        if (pl.web != null && pl.stats != null) o.add("me", pl.web.profile(id, name));
        JsonArray f = new JsonArray(), r = new JsonArray();
        pl.friends.web(id, f, r); o.add("friends", f); o.add("requests", r);
        return o;
    }
}
