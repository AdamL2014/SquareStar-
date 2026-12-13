package cz.adrrex.squarestar;

import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** Vlajka země hráče v tabu (podle IP adresy, když nejde, tak podle jazyka hry). */
public final class Country implements Listener {
    /** pořadí musí odpovídat obrázku flags.png v resource packu (znaky \\uE910…) */
    static final List<String> CODES = List.of("CZ", "SK", "RU", "DE", "PL", "AT", "UA", "HU", "NL", "FR", "IT", "BE", "IE", "ES", "SE", "DK", "FI", "NO", "CH", "US", "GB", "CA", "BR", "XX");
    static final NamespacedKey KEY = new NamespacedKey("squarestar", "country");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final SquareStar pl;
    public Country(SquareStar pl) { this.pl = pl; }

    public static String code(Player p) { String c = p.getPersistentDataContainer().get(KEY, PersistentDataType.STRING); return c == null ? "XX" : c; }
    /** vlajka jako znak z resource packu (pro Bedrock text) */
    public static Component flag(Player p, boolean glyph) {
        String c = code(p); int i = CODES.indexOf(c); if (i < 0) i = CODES.indexOf("XX");
        if (glyph) return Component.text(String.valueOf((char) (0xE910 + i)) + " ", NamedTextColor.WHITE);
        return Component.text("[" + (c.equals("XX") ? "🌍" : c) + "] ", NamedTextColor.GRAY);
    }

    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        String ip = p.getAddress() == null ? null : p.getAddress().getAddress().getHostAddress();
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> {
            String c = null;
            if (ip != null && !ip.startsWith("127.") && !ip.startsWith("10.") && !ip.startsWith("192.168.") && !ip.startsWith("172.")) {
                try {
                    HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create("http://ip-api.com/json/" + ip + "?fields=countryCode")).timeout(Duration.ofSeconds(4)).build(), HttpResponse.BodyHandlers.ofString());
                    if (r.statusCode() == 200) c = JsonParser.parseString(r.body()).getAsJsonObject().get("countryCode").getAsString();
                } catch (Exception ignored) { }
            }
            if (c == null || c.isBlank()) { String lc = p.locale().getCountry(); if (!lc.isBlank() && !p.locale().getLanguage().equals("en")) c = lc; }   // angličtina nic neříká o zemi
            String fc = c == null ? "XX" : c.toUpperCase();
            Bukkit.getScheduler().runTask(pl, () -> { if (!p.isOnline()) return;
                p.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, fc);
                pl.ranks.apply(p); });
        });
    }
}
