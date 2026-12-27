package cz.adrrex.squarestar;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;

import java.util.List;

/** Vlajka u jména v chatu a tabu: podle jazyka, který má hráč nastavený (/jazyk, jinak jazyk hry). */
public final class Country implements Listener {
    /** pořadí musí odpovídat obrázku flags.png v resource packu (znaky E910…) */
    static final List<String> CODES = List.of("CZ", "SK", "RU", "DE", "PL", "AT", "UA", "HU", "NL", "FR", "IT", "BE", "IE", "ES", "SE", "DK", "FI", "NO", "CH", "US", "GB", "CA", "BR", "XX");
    private final SquareStar pl;
    public Country(SquareStar pl) { this.pl = pl; }

    public static String code(Player p) { return switch (Lang.code(p)) { case "cs" -> "CZ"; case "sk" -> "SK"; default -> "GB"; }; }
    /** vlajka jako znak z resource packu (pro Bedrock text) */
    public static Component flag(Player p, boolean glyph) {
        String c = code(p);
        if (glyph) return Component.text((char) (0xE910 + CODES.indexOf(c)) + " ", NamedTextColor.WHITE);
        return Component.text("[" + c + "] ", NamedTextColor.GRAY);
    }

    /** dřív se země hledala podle IP adresy; uložený údaj se smaže */
    @EventHandler public void join(PlayerJoinEvent e) { e.getPlayer().getPersistentDataContainer().remove(new NamespacedKey("squarestar", "country")); }
    @EventHandler public void locale(PlayerLocaleChangeEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> { if (e.getPlayer().isOnline()) pl.ranks.apply(e.getPlayer()); }, 5); }
}
