package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * Web serveru přímo v pluginu: na http://<ip>:<web.port>/ je stránka SquareStar a na /api/status živá data
 * (kdo je online, level, odehraný čas, rank, skin, co hraje, žebříčky). Data se skládají v hlavním vlákně
 * každých 5 s, web server je jen vrací – hru to nezpomalí.
 */
public final class Web {
    private final SquareStar pl;
    private HttpServer http;
    private volatile byte[] json = "{}".getBytes(StandardCharsets.UTF_8);
    private byte[] page;

    public Web(SquareStar pl) {
        this.pl = pl;
        if (!pl.getConfig().getBoolean("web.enabled", true)) return;
        // MineKeep pouští ven jen porty 2053/2083/2087/2096 – starý port 8123 přepneme
        if (pl.getConfig().getInt("web.port", 2053) == 8123) { pl.getConfig().set("web.port", 2053); pl.saveConfig(); }
        int port = pl.getConfig().getInt("web.port", 2053);
        try (InputStream in = pl.getResource("web/index.html")) { page = in == null ? "<h1>SquareStar</h1>".getBytes(StandardCharsets.UTF_8) : in.readAllBytes(); }
        catch (Exception e) { page = "<h1>SquareStar</h1>".getBytes(StandardCharsets.UTF_8); }
        try {
            http = HttpServer.create(new InetSocketAddress(port), 0);
            http.createContext("/api/status", ex -> send(ex, 200, "application/json; charset=utf-8", json));
            // živá mapa lobby: obrázek shora (vykreslí se jednou) + pozice hráčů v /api/status
            // vlastní 3D mapa lobby: bloky + modely (/api/lobby3d.json) a textury bloků z Minecraftu (/api/blocks.png + .json)
            http.createContext("/api/lobby3d.json", ex -> { byte[] m = lobby3d; if (m == null) send(ex, 404, "text/plain", "not ready".getBytes(StandardCharsets.UTF_8)); else send(ex, 200, "application/json; charset=utf-8", m); });
            // skin hráče přes plugin (textures.minecraft.net nepovolí WebGL na cizím webu) – postavy na 3D mapě
            http.createContext("/api/skin", ex -> {
                String q = ex.getRequestURI().getQuery(), name = q != null && q.startsWith("name=") ? java.net.URLDecoder.decode(q.substring(5), StandardCharsets.UTF_8) : "";
                if (!name.matches("[A-Za-z0-9_.]{1,20}")) { send(ex, 400, "text/plain", "bad name".getBytes(StandardCharsets.UTF_8)); return; }
                byte[] png = skinCache.get(name.toLowerCase(Locale.ROOT));
                if (png == null) try {
                    String url = pl.skins == null ? null : pl.skins.skinUrl(name);
                    if (url != null && url.startsWith("http")) {
                        try (InputStream in = java.net.URI.create(url.replace("http://", "https://")).toURL().openStream()) { png = in.readAllBytes(); }
                        if (skinCache.size() > 300) skinCache.clear();
                        skinCache.put(name.toLowerCase(Locale.ROOT), png);
                    }
                } catch (Exception ignored) { }
                if (png == null) send(ex, 404, "text/plain", "no skin".getBytes(StandardCharsets.UTF_8)); else send(ex, 200, "image/png", png);
            });
            http.createContext("/api/blocks.png", ex -> send(ex, 200, "image/png", res("web3d/blocks.png")));
            http.createContext("/api/blocks.json", ex -> send(ex, 200, "application/json; charset=utf-8", res("web3d/blocks.json")));
            http.createContext("/api/lobbymap.png", ex -> { byte[] m = lobbyMap; if (m == null) send(ex, 404, "text/plain", "not ready".getBytes(StandardCharsets.UTF_8)); else send(ex, 200, "image/png", m); });
            http.createContext("/", ex -> {
                String path = ex.getRequestURI().getPath();
                String host = String.valueOf(ex.getRequestHeaders().getFirst("Host"));
                String pub = pl.getConfig().getString("web.public-url", "https://squarestar.netlify.app");
                // adresa tunelu se po každém restartu mění -> prohlížeč by zapomněl přihlášení; posíláme na stálou adresu webu
                if ((path.equals("/") || path.equals("/index.html")) && (host.contains("trycloudflare") || host.contains("minekeep.dev")) && pub != null && pub.startsWith("http")) {
                    ex.getResponseHeaders().add("Location", pub); ex.sendResponseHeaders(302, -1); ex.close(); return; }
                if (path.equals("/") || path.equals("/index.html")) send(ex, 200, "text/html; charset=utf-8", page);
                else send(ex, 404, "text/plain; charset=utf-8", "404".getBytes(StandardCharsets.UTF_8));
            });
            http.setExecutor(Executors.newFixedThreadPool(8, r -> { Thread t = new Thread(r, "SquareStar-Web"); t.setDaemon(true); return t; }));
            if (pl.webChat != null) { pl.webChat.register(http); new WebShop(pl).register(http); if (pl.nabor != null) pl.nabor.register(http); }
            if (pl.voice != null) pl.voice.register(http);
            http.start();
            pl.getLogger().info("Web bezi na portu " + port + " (http://<ip-serveru>:" + port + "/)");
        } catch (Exception e) {
            pl.getLogger().warning("Web se nepodarilo spustit na portu " + port + ": " + e.getMessage() + " - zmen web.port v config.yml");
            http = null;
        }
        Bukkit.getScheduler().runTaskTimer(pl, this::snapshot, 40, 20);   // každou sekundu (živá mapa lobby)
        Bukkit.getScheduler().runTaskTimer(pl, this::renderLobbyMap, 400, 20 * 60 * 10);
        // odehraný čas do statistik (aby byl vidět i u hráčů, kteří zrovna nejsou online)
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) saveProfile(p); }, 200, 1200);
    }

    public void stop() { if (http != null) http.stop(0); }

    private static void send(HttpExchange ex, int code, String type, byte[] body) throws java.io.IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");      // web může běžet i na jiné adrese
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        if (ex.getRequestMethod().equalsIgnoreCase("HEAD")) { ex.sendResponseHeaders(code, -1); ex.close(); return; }
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(body); }
    }

    private void saveProfile(Player p) {
        if (pl.stats == null) return;
        pl.stats.setInt(p, "minutes", p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200);
        pl.stats.setInt(p, "xp", pl.levels.xp(p));
        Ranks.Rank r = pl.ranks.of(p);
        pl.stats.setStr(p, "rank", r.name());
        pl.stats.setStr(p, "uuid", p.getUniqueId().toString());
    }

    private static String color(String legacy) {
        // první barva z kódu ranku (&4&l -> #AA0000) pro web
        String[] hex = {"#AAAAAA", "#5555FF", "#55FF55", "#55FFFF", "#FF5555", "#FF55FF", "#FFAA00", "#AAAAAA", "#555555", "#5555FF", "#55FF55", "#55FFFF", "#FF5555", "#FF55FF", "#FFFF55", "#FFFFFF"};
        for (int i = 0; i + 1 < legacy.length(); i++) if (legacy.charAt(i) == '&') { int d = Character.digit(legacy.charAt(i + 1), 16); if (d >= 0) return hex[d]; }
        return "#AAAAAA";
    }

    private JsonObject player(String name, String rank, int level, int xpRest, int xpNeed, long minutes) {
        JsonObject o = new JsonObject();
        o.addProperty("name", name);
        Ranks.Rank r;
        try { r = Ranks.Rank.valueOf(rank); } catch (Exception e) { r = Ranks.Rank.HRAC; }
        o.addProperty("rank", r == Ranks.Rank.HRAC ? "Hráč" : r.name().charAt(0) + r.name().substring(1).toLowerCase(Locale.ROOT));
        o.addProperty("rankColor", color(r.color));
        o.addProperty("level", level);
        o.addProperty("xp", xpRest);
        o.addProperty("xpNeed", xpNeed);
        o.addProperty("minutes", minutes); Player rp = Bukkit.getPlayerExact(name); o.addProperty("rankTier", rp == null ? 1 : pl.ranks.tier(rp.getUniqueId())); if (rp != null && pl.ranks.fem(rp.getUniqueId())) o.addProperty("rankFem", true);
        String skin = pl.skins == null ? null : pl.skins.skinUrl(name);
        if (skin != null) o.addProperty("skin", skin);
        return o;
    }

    /** mapa lobby shora: ±MAP_R bloků kolem spawnu, 1 pixel = 1 blok (barvy jako na mapě v Minecraftu) */
    static final int MAP_R = 80;
    private volatile byte[] lobbyMap;
    private volatile byte[] lobby3d;
    private final Map<String, byte[]> skinCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, byte[]> resCache = new HashMap<>();
    private byte[] res(String path) {
        return resCache.computeIfAbsent(path, k -> { try (InputStream in = pl.getResource(k)) { return in == null ? new byte[0] : in.readAllBytes(); } catch (Exception e) { return new byte[0]; } });
    }
    private void renderLobbyMap() {
        try { if (pl.mars != null) lobby3d = Map3D.export(pl.mars, Lobby.Y); } catch (Exception e) { pl.getLogger().warning("Web: 3D mapa lobby se nevyexportovala: " + e.getMessage()); }
        try {
            if (pl.mars == null) return;
            int n = MAP_R * 2 + 1;
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(n, n, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int[] prev = new int[n];
            for (int z = -MAP_R; z <= MAP_R; z++) for (int x = -MAP_R; x <= MAP_R; x++) {
                int y = pl.mars.getHighestBlockYAt(x, z);
                org.bukkit.block.Block b = pl.mars.getBlockAt(x, y, z);
                int argb = 0;
                if (!b.getType().isAir() && y > pl.mars.getMinHeight()) {
                    org.bukkit.Color c = b.getBlockData().getMapColor();
                    int i = x + MAP_R;
                    double k = z == -MAP_R ? 1 : y > prev[i] ? 1.15 : y < prev[i] ? 0.8 : 1;
                    argb = 0xff000000 | (cl(c.getRed() * k) << 16) | (cl(c.getGreen() * k) << 8) | cl(c.getBlue() * k);
                    prev[i] = y;
                }
                img.setRGB(x + MAP_R, z + MAP_R, argb);
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(img, "png", out);
            lobbyMap = out.toByteArray();
        } catch (Exception e) { pl.getLogger().warning("Web: mapa lobby se nevykreslila: " + e.getMessage()); }
    }
    private static int cl(double v) { return (int) Math.max(0, Math.min(255, v)); }

    private static int[] lvl(int xp) { int l = 1; while (xp >= Levels.need(l)) { xp -= Levels.need(l); l++; } return new int[]{l, xp, Levels.need(l)}; }

    /** profil jednoho hráče pro jeho panel (hlavní vlákno); funguje i když zrovna není ve hře */
    JsonObject profile(UUID id, String name) {
        YamlConfiguration y = pl.stats.raw(); Player p = Bukkit.getPlayer(id); String k = id.toString(); int xp = p != null ? pl.levels.xp(p) : y.getInt(k + ".xp"); int[] l = lvl(xp);
        JsonObject o = player(name, p != null ? pl.ranks.of(p).name() : y.getString(k + ".rank", "HRAC"), l[0], l[1], l[2], p != null ? p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200 : y.getLong(k + ".minutes"));
        o.addProperty("wins", y.getInt(k + ".wins")); o.addProperty("kills", y.getInt(k + ".kills")); o.addProperty("gamesPlayed", y.getInt(k + ".games")); o.addProperty("xpTotal", xp);
        int better = 0; for (String i : y.getKeys(false)) if (!i.equals(k) && y.getString(i + ".name") != null && y.getInt(i + ".xp") > xp) better++;
        o.addProperty("place", better + 1); if (p != null && pl.progress != null) pl.progress.web(p, o); return o;
    }

    /** složí JSON s živými daty (hlavní vlákno) */
    private void snapshot() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("name", "SquareStar");
            root.addProperty("version", pl.getPluginMeta().getVersion());
            root.addProperty("mc", "1.21.11");
            root.addProperty("max", Bukkit.getMaxPlayers());
            root.addProperty("tps", Math.round(Math.min(20.0, Bukkit.getTPS()[0]) * 10) / 10.0);
            root.addProperty("games", pl.games.activeGames());
            root.addProperty("time", System.currentTimeMillis());
            root.addProperty("lobbyMapR", MAP_R);
            JsonArray on = new JsonArray();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (Basic.vanished.contains(p.getUniqueId())) continue;   // neviditelný tým na webu není
                int[] l = lvl(pl.levels.xp(p));
                JsonObject o = player(p.getName(), pl.ranks.of(p).name(), l[0], l[1], l[2], p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200);
                var g = pl.games.of(p);
                o.addProperty("playing", g != null ? g.type.display : p.getWorld() == pl.mars ? "Lobby" : "Jinde na serveru");
                o.addProperty("coins", pl.coins.get(p));
                if (g == null && p.getWorld() == pl.mars && Math.abs(p.getLocation().getX()) <= MAP_R && Math.abs(p.getLocation().getZ()) <= MAP_R) {
                    JsonObject pos = new JsonObject();
                    pos.addProperty("x", Math.round(p.getLocation().getX() * 10) / 10.0);
                    pos.addProperty("z", Math.round(p.getLocation().getZ() * 10) / 10.0);
                    pos.addProperty("yaw", Math.round(p.getLocation().getYaw()));
                    o.add("lobby", pos);
                }
                if (pl.stats != null) { o.addProperty("wins", pl.stats.get(p, "wins")); o.addProperty("kills", pl.stats.get(p, "kills")); o.addProperty("gamesPlayed", pl.stats.get(p, "games")); }
                on.add(o);
            }
            root.addProperty("online", on.size());
            root.add("players", on);
            // žebříčky ze statistik (i offline hráči)
            if (pl.stats != null) {
                YamlConfiguration y = pl.stats.raw();
                List<JsonObject> all = new ArrayList<>();
                for (String id : y.getKeys(false)) {
                    String name = y.getString(id + ".name");
                    if (name == null) continue;
                    int[] l = lvl(y.getInt(id + ".xp"));
                    JsonObject o = player(name, y.getString(id + ".rank", "HRAC"), l[0], l[1], l[2], y.getLong(id + ".minutes"));
                    o.addProperty("wins", y.getInt(id + ".wins"));
                    o.addProperty("kills", y.getInt(id + ".kills"));
                    o.addProperty("gamesPlayed", y.getInt(id + ".games"));
                    o.addProperty("xpTotal", y.getInt(id + ".xp"));
                    all.add(o);
                }
                JsonObject top = new JsonObject();
                for (String f : new String[]{"xpTotal", "wins", "kills", "minutes", "gamesPlayed"}) {
                    List<JsonObject> s = new ArrayList<>(all);
                    s.removeIf(o -> o.get(f).getAsLong() <= 0);
                    s.sort((a, b) -> Long.compare(b.get(f).getAsLong(), a.get(f).getAsLong()));
                    JsonArray arr = new JsonArray();
                    for (int i = 0; i < Math.min(10, s.size()); i++) arr.add(s.get(i));
                    top.add(f, arr);
                }
                root.add("top", top);
                root.addProperty("registered", all.size());
            }
            json = root.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) { pl.getLogger().warning("Web: data se nepodarilo slozit: " + e.getMessage()); }
    }
}
