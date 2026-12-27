package cz.adrrex.squarestar;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.*;

/** Informační lišta nad sloty v lobby: Mars Coiny, level v planetě, postup levelu a hráči online. Kreslí se písmem hud.json v akčním řádku. */
public final class Hud {
    private static final int W = 214;   // šířka obrázku lista.png
    private static final Map<UUID, Long> busy = new HashMap<>();
    private final SquareStar pl; private final Set<UUID> on = new HashSet<>();
    public Hud(SquareStar pl) { this.pl = pl; Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 10); }

    /** jiná zpráva v akčním řádku má přednost; lišta se vrátí, až si ji hráč přečte */
    public static void send(Player p, Component c) { busy.put(p.getUniqueId(), System.currentTimeMillis() + 2200); p.sendActionBar(c); }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            boolean show = p.getWorld() == pl.mars && pl.games.of(p) == null && !Ranks.bedrock(p) && p.getGameMode() != GameMode.SPECTATOR && p.getGameMode() != GameMode.CREATIVE;
            if (!show) { if (on.remove(id) && busy.getOrDefault(id, 0L) < now) p.sendActionBar(Component.empty()); continue; }
            if (busy.getOrDefault(id, 0L) > now) continue;
            on.add(id); p.sendActionBar(bar(pl.coins == null ? 0 : pl.coins.get(p), p.getLevel(), p.getExp(), Bukkit.getOnlinePlayers().size()));
        }
        busy.keySet().removeIf(u -> Bukkit.getPlayer(u) == null); on.removeIf(u -> Bukkit.getPlayer(u) == null);
    }

    // ---------- skládání ----------
    /** posun o n pixelů (mocniny dvou: E000+ doleva, E010+ doprava) */
    private static void move(StringBuilder b, int n) { int a = Math.abs(n), base = n < 0 ? 0xE000 : 0xE010; for (int i = 8; i >= 0; i--) while (a >= 1 << i) { b.append((char) (base + i)); a -= 1 << i; } }
    static Component bar(int coins, int level, float xp, int online) {
        StringBuilder b = new StringBuilder(); int x = 0;
        b.append('\uE100'); x += W + 1;
        x = put(b, x, 20, "\uE101", 9); x = put(b, x, 31, String.valueOf(Math.max(0, coins)), 7);
        x = put(b, x, 123, "\uE102", 9); x = put(b, x, 134, String.valueOf(online), 7);
        String l = String.valueOf(level); StringBuilder g = new StringBuilder(); for (char c : l.toCharArray()) g.append((char) (0xE110 + c - '0'));
        x = put(b, x, 107 - l.length() * 3, g.toString(), 7);
        int n = Math.round(Math.max(0, Math.min(1, xp)) * 36);   // 18 dílků vlevo a 18 vpravo od planety
        for (int i = 0; i < n; i++) x = put(b, x, (i < 18 ? 19 : 122 - 72) + i * 4, "\uE103", 5);
        move(b, W - x);   // celková šířka = šířka obrázku, takže je lišta přesně uprostřed
        return Component.text(b.toString(), NamedTextColor.WHITE).font(Key.key("squarestar", "hud")).shadowColor(ShadowColor.none());
    }
    /** vytiskne znaky od pixelu at; adv = posun kurzoru za znakem, číslice se sází po 6 pixelech */
    private static int put(StringBuilder b, int x, int at, String s, int adv) {
        move(b, at - x); x = at;
        for (int i = 0; i < s.length(); i++) { b.append(s.charAt(i)); x += adv; if (adv == 7) { move(b, -1); x--; } }
        return x;
    }
}
