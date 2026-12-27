package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Nábor: přihlášky na ranky z webu (stránka #prihlaska). Posílá je jen přihlášený hráč, takže jméno je ověřené.
 * Ukládají se do squarestar-nabor.yml v hlavní složce serveru (přežijí update). Nikam ven (ani na Discord) se neposílají.
 * Hráč: /nabor = stav přihlášky. Vedení: /nabor = seznam, kniha s odpověďmi, přijmout / odmítnout. Rozhoduje jen majitel a spolumajitel.
 */
public final class Nabor implements CommandExecutor, TabCompleter, Listener {
    /** rank z webu -> nejmenší počet odběratelů / sledujících / členů (0 = nepočítá se); stejná čísla má web/src/js/nabor.js */
    static final Map<String, Integer> MIN = new LinkedHashMap<>();
    static {
        MIN.put("YOUTUBER", 250); MIN.put("TIKTOKER", 500); MIN.put("TWITCH", 50); MIN.put("KICK", 50); MIN.put("STREAMER", 50); MIN.put("INSTAGRAMER", 300); MIN.put("INSTAGRAMERKA", 300);
        MIN.put("WHATSAPPER", 100); MIN.put("VIDRIFTER", 3); MIN.put("HELPER", 0); MIN.put("MODERATOR", 0); MIN.put("BUILDER", 0); MIN.put("DEVELOPER", 0); MIN.put("PARTNER", 100);
    }
    /** od kolika je úroveň II a III (stejná čísla má web/src/js/nabor.js) */
    static final Map<String, int[]> UP = Map.ofEntries(Map.entry("YOUTUBER", new int[]{1000, 5000}), Map.entry("TIKTOKER", new int[]{2000, 10000}), Map.entry("TWITCH", new int[]{200, 1000}), Map.entry("KICK", new int[]{200, 1000}), Map.entry("STREAMER", new int[]{200, 1000}),
        Map.entry("INSTAGRAMER", new int[]{1000, 5000}), Map.entry("INSTAGRAMERKA", new int[]{1000, 5000}), Map.entry("WHATSAPPER", new int[]{500, 2000}), Map.entry("VIDRIFTER", new int[]{10, 25}), Map.entry("PARTNER", new int[]{500, 2000}));
    static int tierOf(String rank, int count) { int[] u = UP.get(rank); return u == null ? 1 : count >= u[1] ? 3 : count >= u[0] ? 2 : 1; }
    private static final long WAIT = 14L * 24 * 3600_000;                      // po odmítnutí se dá na stejný rank hlásit za 14 dní
    private final SquareStar pl; private final File file; private final YamlConfiguration y;
    private final Map<String, Long> last = new java.util.concurrent.ConcurrentHashMap<>();

    public Nabor(SquareStar pl) { this.pl = pl; file = new File(Bukkit.getWorldContainer(), "squarestar-nabor.yml"); y = YamlConfiguration.loadConfiguration(file); }
    private void save() { try { y.save(file); } catch (Exception e) { pl.getLogger().warning("squarestar-nabor.yml se nepodařilo uložit: " + e.getMessage()); } }

    // ---------------- web ----------------
    public void register(HttpServer http) {
        http.createContext("/api/nabor", ex -> {
            if (WebChat.pre(ex)) return;
            try {
                boolean post = ex.getRequestMethod().equals("POST"); byte[] raw = post ? ex.getRequestBody().readNBytes(16_385) : new byte[0];
                if (raw.length > 16_384) { WebChat.json(ex, 413, WebChat.err("Přihláška je moc dlouhá.")); return; }
                JsonObject b = post ? JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject() : null;
                String[] u = pl.webChat.auth(post ? "token=" + b.get("token").getAsString() : ex.getRequestURI().getQuery());
                if (u == null) { WebChat.json(ex, 401, WebChat.err("Přihlášení vypršelo, přihlas se znovu.")); return; }
                if (post) { long n = System.currentTimeMillis(); if (n - last.getOrDefault(u[0], 0L) < 5000) { WebChat.json(ex, 429, WebChat.err("Pomaleji, zkus to za chvilku.")); return; } last.put(u[0], n); }
                JsonObject o = Bukkit.getScheduler().callSyncMethod(pl, () -> { if (post) { String er = send(u[0], u[1], b); if (er != null) return WebChat.err(er); } return mine(u[0]); }).get(6, TimeUnit.SECONDS);
                WebChat.json(ex, o.has("error") ? 409 : 200, o);
            } catch (Exception e) { WebChat.json(ex, 400, WebChat.err("Špatný požadavek.")); }
        });
    }
    private static String clean(JsonElement e, int max) {
        String s = e == null || !e.isJsonPrimitive() ? "" : e.getAsString().replaceAll("[§\\p{Cntrl}&&[^\n]]", "").replaceAll("\n{3,}", "\n\n").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
    private String send(String uuid, String name, JsonObject b) {
        String rank = clean(b.get("rank"), 20); Integer min = MIN.get(rank); if (min == null) return "Na tenhle rank se hlásit nedá.";
        int count = 0; try { count = b.has("count") ? b.get("count").getAsInt() : 0; } catch (Exception ignored) { }
        if (count < min) return "Na tenhle rank potřebuješ aspoň " + min + ".";
        UUID me = UUID.fromString(uuid); if (pl.ranks.saved(me).name().equals(rank) && tierOf(rank, count) <= pl.ranks.tier(me)) return "Tenhle rank už máš. Zlepšit ho můžeš, až dosáhneš na další úroveň.";
        long now = System.currentTimeMillis();
        for (String id : y.getKeys(false)) if (uuid.equals(y.getString(id + ".uuid"))) {
            String st = y.getString(id + ".state", "");
            if (st.equals("new")) return "Jednu přihlášku už máš podanou. Počkej, až ji vedení projde.";
            if (st.equals("no") && rank.equals(y.getString(id + ".rank")) && now - y.getLong(id + ".done") < WAIT) return "Na tenhle rank se můžeš hlásit znovu až 14 dní po odmítnutí.";
        }
        List<String> f = new ArrayList<>(); JsonArray a = b.getAsJsonArray("fields"); if (a == null || a.isEmpty() || a.size() > 20) return "Přihláška není celá.";
        for (JsonElement e : a) { String k = clean(e.getAsJsonObject().get("k"), 90), v = clean(e.getAsJsonObject().get("v"), 900); if (!k.isEmpty() && !v.isEmpty()) f.add(k + "¦¦" + v); }
        if (f.size() < (pl.ranks.saved(me).name().equals(rank) ? 2 : 3)) return "Přihláška není celá.";
        int n = 1; while (y.contains("p" + n)) n++; String id = "p" + n;
        y.set(id + ".uuid", uuid); y.set(id + ".name", name); y.set(id + ".rank", rank); y.set(id + ".count", count); y.set(id + ".fem", b.has("fem") && b.get("fem").getAsBoolean()); y.set(id + ".time", now); y.set(id + ".state", "new"); y.set(id + ".fields", f); save();
        for (Player p : Bukkit.getOnlinePlayers()) if (lead(p)) { U.msg(p, "&6Nová přihláška: &f" + name + " &7na rank &e" + rank + "&7. Otevři ji: &e/nabor"); U.sound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 1.2f); }
        pl.getLogger().info("Nabor: nova prihlaska " + id + " od " + name + " na " + rank); return null;
    }
    private JsonObject mine(String uuid) {
        JsonArray a = new JsonArray(); for (String id : y.getKeys(false)) if (uuid.equals(y.getString(id + ".uuid"))) { JsonObject o = new JsonObject(); o.addProperty("rank", y.getString(id + ".rank")); o.addProperty("state", y.getString(id + ".state")); o.addProperty("time", y.getLong(id + ".time")); a.add(o); }
        JsonObject o = new JsonObject(); o.add("apps", a); o.addProperty("rank", pl.ranks.saved(UUID.fromString(uuid)).name()); o.addProperty("fem", pl.ranks.fem(UUID.fromString(uuid))); o.addProperty("tier", pl.ranks.tier(UUID.fromString(uuid))); o.addProperty("minutes", pl.stats == null ? 0 : pl.stats.raw().getLong(uuid + ".minutes")); return o;
    }

    // ---------------- hra ----------------
    private boolean boss(Player p) { Ranks.Rank r = pl.ranks.of(p); return p.isOp() || r == Ranks.Rank.OWNER || r == Ranks.Rank.COOWNER; }
    private boolean lead(Player p) { return boss(p) || pl.ranks.of(p) == Ranks.Rank.ADMIN; }
    private static String word(String st) { return st.equals("new") ? "&eČeká na posouzení" : st.equals("ok") ? "&aPřijatá" : "&cOdmítnutá"; }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        if (!(s instanceof Player p)) return true;
        if (a.length == 0) { if (lead(p)) list(p); mineChat(p); return true; }
        if (!lead(p)) { mineChat(p); return true; }
        String op = a[0].toLowerCase(Locale.ROOT), id = a.length > 1 ? a[1] : ""; if (!id.matches("p\\d+") || !y.contains(id)) { U.msg(p, "&cTakovou přihlášku nemám. &7Seznam: &e/nabor"); return true; }
        switch (op) {
            case "cist" -> read(p, id);
            case "prijmout", "odmitnout" -> {
                if (!boss(p)) { U.msg(p, "&cO přihláškách rozhoduje jen majitel."); return true; }
                if (!"new".equals(y.getString(id + ".state"))) { U.msg(p, "&7Tahle přihláška už je vyřízená."); return true; }
                boolean ok = op.equals("prijmout"); String rank = y.getString(id + ".rank", ""), who = y.getString(id + ".name");
                y.set(id + ".state", ok ? "ok" : "no"); y.set(id + ".done", System.currentTimeMillis()); y.set(id + ".by", p.getName()); y.set(id + ".told", false); y.set(id + ".fields", null); save();   // odpovědi už nejsou potřeba, smažou se
                U.msg(p, (ok ? "&aPřijato: &f" : "&cOdmítnuto: &f") + who + " &7(" + rank + ")" + (ok && admin(rank) ? " &eTenhle rank má práva správce, dej ho ručně: &f/ss rank " + who + " " + rank.toLowerCase(Locale.ROOT) : ""));
                Player t = Bukkit.getPlayer(UUID.fromString(y.getString(id + ".uuid", ""))); if (t != null) tell(t);
            }
            default -> U.msg(p, "&7Použij &e/nabor");
        }
        return true;
    }
    private static boolean admin(String rank) { try { return Ranks.Rank.valueOf(rank).admin; } catch (IllegalArgumentException e) { return true; } }
    private void list(Player p) {
        List<String> L = y.getKeys(false).stream().filter(i -> "new".equals(y.getString(i + ".state"))).toList();
        if (L.isEmpty()) { U.msg(p, "&7Žádná přihláška nečeká."); return; }
        U.msg(p, "&6&lPřihlášky &7(" + L.size() + ")");
        for (String i : L) ChatFree.send(p, U.c("&e▸ &f" + y.getString(i + ".name") + " &7→ &6" + y.getString(i + ".rank") + (y.getInt(i + ".count") > 0 ? " &8(" + y.getInt(i + ".count") + ", " + "I".repeat(tierOf(y.getString(i + ".rank"), y.getInt(i + ".count"))) + ")" : "") + " &b" + Lang.t(p, "[Přečíst]")).clickEvent(ClickEvent.runCommand("/nabor cist " + i)));
    }
    private void mineChat(Player p) {
        String u = p.getUniqueId().toString(); boolean any = false;
        for (String i : y.getKeys(false)) if (u.equals(y.getString(i + ".uuid"))) { any = true; U.msg(p, "&7Přihláška na rank &6" + y.getString(i + ".rank") + "&7: " + Lang.t(p, word(y.getString(i + ".state", "")))); }
        if (!any && !lead(p)) U.msg(p, "&7Přihlásit se na rank můžeš na webu v části &eNábor&7. Kód pro přihlášení: &e/web");
    }
    private void read(Player p, String id) {
        List<Component> pages = new ArrayList<>(); String uuid = y.getString(id + ".uuid", ""); long min = pl.stats == null ? 0 : pl.stats.raw().getLong(uuid + ".minutes");
        Component head = Component.text(y.getString(id + ".name", "") + "\n", NamedTextColor.DARK_RED, TextDecoration.BOLD).append(Component.text(y.getString(id + ".rank", "") + "\n\n", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true))
                .append(plain(Lang.t(p, "Odehráno") + ": " + min / 60 + " h " + min % 60 + " min\n" + Lang.t(p, "Podáno") + ": " + new java.text.SimpleDateFormat("d. M. yyyy").format(new Date(y.getLong(id + ".time"))) + (y.getInt(id + ".count") > 0 ? "\n" + Lang.t(p, "Sledujících") + ": " + y.getInt(id + ".count") : "") + "\n\n"));
        if (boss(p) && "new".equals(y.getString(id + ".state"))) head = head.append(btn(Lang.t(p, "[ Přijmout ]"), NamedTextColor.DARK_GREEN, "/nabor prijmout " + id)).append(plain("\n\n")).append(btn(Lang.t(p, "[ Odmítnout ]"), NamedTextColor.RED, "/nabor odmitnout " + id));
        pages.add(head);
        for (String f : y.getStringList(id + ".fields")) {
            String[] kv = f.split("¦¦", 2); if (kv.length < 2) continue; String v = kv[1]; int first = Math.max(60, 190 - kv[0].length()); boolean k = true;
            while (!v.isEmpty()) {
                int n = Math.min(v.length(), k ? first : 210); if (n < v.length()) { int sp = v.lastIndexOf(' ', n); if (sp > n / 2) n = sp; }
                String part = v.substring(0, n); v = v.substring(n).trim(); Component t = plain(part); if (kv[1].matches("https://\\S+")) t = Component.text(part, NamedTextColor.BLUE, TextDecoration.UNDERLINED).clickEvent(ClickEvent.openUrl(kv[1]));
                pages.add((k ? Component.text(kv[0] + "\n\n", NamedTextColor.DARK_RED, TextDecoration.BOLD) : Component.empty()).append(t)); k = false;
            }
        }
        p.openBook(Book.book(Component.text("Nabor"), Component.text("SquareStar"), pages.size() > 95 ? pages.subList(0, 95) : pages));
    }
    private static Component plain(String s) { return Component.text(s, NamedTextColor.BLACK).decoration(TextDecoration.BOLD, false); }
    private static Component btn(String s, NamedTextColor c, String cmd) { return Component.text(s, c, TextDecoration.BOLD).clickEvent(ClickEvent.runCommand(cmd)); }

    /** řekne hráči výsledek a přijatému dá rank (když byl zrovna pryč, tak při příštím připojení) */
    private void tell(Player p) {
        String u = p.getUniqueId().toString();
        for (String i : y.getKeys(false)) if (u.equals(y.getString(i + ".uuid")) && !"new".equals(y.getString(i + ".state")) && !y.getBoolean(i + ".told", true)) {
            y.set(i + ".told", true); save(); String rank = y.getString(i + ".rank", "");
            if ("ok".equals(y.getString(i + ".state"))) {
                int t = tierOf(rank, y.getInt(i + ".count")); if (!admin(rank) && !pl.ranks.of(p).admin) { pl.ranks.set(p, Ranks.Rank.valueOf(rank)); if (y.getBoolean(i + ".fem")) pl.ranks.fem(p, true); pl.ranks.tier(p, t); }
                U.title(p, "&a&lPŘIJATO!", "&7Vítej mezi &6" + rank + (t > 1 ? " " + "I".repeat(t) : "")); U.sound(p, org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f); U.msg(p, "&aTvoje přihláška na rank &6" + rank + " &aprošla. Díky!");
            } else U.msg(p, "&7Tvoje přihláška na rank &6" + rank + " &7tentokrát neprošla. Znovu to můžeš zkusit za 14 dní.");
        }
    }
    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer(); Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline()) return; tell(p); if (lead(p)) { long n = y.getKeys(false).stream().filter(i -> "new".equals(y.getString(i + ".state"))).count(); if (n > 0) U.msg(p, "&6Čekající přihlášky: &e" + n + "&7. Otevři je: &e/nabor"); } }, 200);
    }
    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) { return List.of(); }
}
