package cz.adrrex.squarestar;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.*;

/** Informační lišta nad sloty. Survival: rám kolem srdíček, jídla a XP. Lobby: Mars Coiny, level v planetě, postup levelu a hráči online. Kreslí se písmem hud.json v akčním řádku. */
public final class Hud {
    private static final int W = 214;   // šířka obrázku lista.png
    private static final Map<UUID, Long> busy = new HashMap<>();
    private final SquareStar pl; private final Set<UUID> on = new HashSet<>();
    public Hud(SquareStar pl) { this.pl = pl; Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 10); }

    /** zpráva v akčním řádku; v lobby a survivalu se vytiskne nad lištu, aby lišta (a rám kolem srdíček) nezmizela */
    public static void send(Player p, Component c) {
        UUID id = p.getUniqueId(); busy.put(id, System.currentTimeMillis() + 2200); msg.put(id, c); p.sendActionBar(all(p, line(p), true));
    }
    /** obrázky po stranách lišty (zpívající ghasti u písničky Tears); lišta i zprávy zůstávají vidět */
    public static void sides(Player p, Component c, int width) {
        UUID id = p.getUniqueId(); side.put(id, new Side(c, width, System.currentTimeMillis() + 900)); p.sendActionBar(all(p, line(p), busy.getOrDefault(id, 0L) > System.currentTimeMillis()));
    }
    private record Side(Component c, int w, long until) { }
    private static final Map<UUID, Side> side = new HashMap<>();
    /** všechno na jeden řádek: lišta, strany a zpráva */
    private static Component all(Player p, Component bar, boolean say) {
        UUID id = p.getUniqueId(); Side sd = side.get(id); Component m = say && msg.get(id) != null ? I18n.fix(msg.get(id), p) : null;   // přeložit hned, nepřeložený text nejde změřit a lišta by zmizela
        if (sd != null && sd.until < System.currentTimeMillis()) { side.remove(id); sd = null; }
        if (sd != null) bar = bar == null ? m == null ? sd.c : null : over(bar, sd.c, sd.w);
        return bar == null ? m == null ? Component.empty() : m : m == null ? bar : over(bar, m, width(m, false, false));
    }
    private static final Map<UUID, Component> msg = new HashMap<>();

    /** lišta pro místo, kde hráč zrovna je (null = žádná) */
    private static Component line(Player p) {
        SquareStar pl = SquareStar.getPlugin(SquareStar.class); GameMode g = p.getGameMode();
        if (g == GameMode.SPECTATOR || g == GameMode.CREATIVE || Ranks.bedrock(p)) return null;
        if (p.getWorld() == pl.mars) return pl.games.of(p) != null ? null : bar(pl.coins == null ? 0 : pl.coins.get(p), p.getLevel(), p.getExp(), Bukkit.getOnlinePlayers().size());
        return cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld()) ? surv(p.getLevel(), cz.adrrex.squarestar.survival.Zizen.show(p), cz.adrrex.squarestar.survival.Magie.show(p)) : null;
    }
    private void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId(); Component l = line(p); boolean b = busy.getOrDefault(id, 0L) > now;
            if (l == null) { if (on.remove(id) && !b) p.sendActionBar(Component.empty()); continue; }
            on.add(id); p.sendActionBar(all(p, l, b));
        }
        busy.keySet().removeIf(u -> Bukkit.getPlayer(u) == null); msg.keySet().removeIf(u -> !busy.containsKey(u)); side.keySet().removeIf(u -> Bukkit.getPlayer(u) == null); on.removeIf(u -> Bukkit.getPlayer(u) == null);
    }

    // ---------- zpráva nad lištou ----------
    private static final Map<Integer, Integer> SIZE = new HashMap<>();
    static {
        try (var in = Hud.class.getResourceAsStream("/sirky.txt")) {
            for (String r : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) { int t = r.indexOf('\t'); int w = Integer.parseInt(r.substring(0, t)); r.substring(t + 1).codePoints().forEach(c -> SIZE.put(c, w)); }
        } catch (Exception ignored) { }
    }
    /** šířka textu v pixelech; co nejde změřit přesně (vlastní písmo, názvy z Minecraftu), se odhadne, aby lišta nikdy nezmizela */
    private static int width(Component c, boolean bold, boolean own) {
        var d = c.decoration(net.kyori.adventure.text.format.TextDecoration.BOLD); boolean b = d == net.kyori.adventure.text.format.TextDecoration.State.NOT_SET ? bold : d == net.kyori.adventure.text.format.TextDecoration.State.TRUE;
        boolean f = c.font() == null ? own : !c.font().equals(net.kyori.adventure.text.format.Style.DEFAULT_FONT); int w = 0;
        String t = c instanceof net.kyori.adventure.text.TextComponent x ? x.content() : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(net.kyori.adventure.translation.GlobalTranslator.render(c.children(List.of()), Locale.ENGLISH));
        for (int ch : t.codePoints().toArray()) w += (f ? 9 : SIZE.getOrDefault(ch, 9)) + (b ? 1 : 0);   // neznámé symboly (⚡, 🎵) jsou široké kolem 9
        for (Component k : c.children()) w += width(k, b, f);
        return w;
    }
    static int width(Component c) { return width(c, false, false); }
    static Component shift(int n) { StringBuilder b = new StringBuilder(); move(b, n); return Component.text(b.toString()).font(Key.key("squarestar", "hud")); }
    /** lišta + zpráva na jednom řádku: kurzor se vrátí doprostřed, vytiskne text a skončí zase na konci lišty */
    static Component over(Component bar, Component m, int w) {
        int back = (W + w) / 2; return Component.text().append(bar).append(shift(-back)).append(m).append(shift(back - w)).build();
    }

    // ---------- skládání ----------
    /** posun o n pixelů (mocniny dvou: E000+ doleva, E010+ doprava) */
    private static void move(StringBuilder b, int n) { int a = Math.abs(n), base = n < 0 ? 0xE000 : 0xE010; for (int i = 8; i >= 0; i--) while (a >= 1 << i) { b.append((char) (base + i)); a -= 1 << i; } }
    /** rám do survivalu; srdíčka, jídlo a XP kreslí pod ním sám Minecraft, takže ukazují vždycky pravdu */
    static Component surv(int level, int water, int mana) {
        StringBuilder b = new StringBuilder(); int x = 0; b.append('\uE104'); x += W + 1;
        String l = String.valueOf(level); StringBuilder g = new StringBuilder(); for (char c : l.toCharArray()) g.append((char) (0xE110 + c - '0'));
        x = put(b, x, 107 - l.length() * 3, g.toString(), 7);
        if (water >= 0) for (int i = 0; i < 10; i++) {   // kapky žízně přesně nad jídlem, zprava doleva; při velké žízni se třesou
            int c = (water >= i * 2 + 2 ? 0xE120 : water == i * 2 + 1 ? 0xE121 : 0xE122) + (water <= 6 && (Bukkit.getCurrentTick() / 10 + i) % 3 == 0 ? 3 : 0); x = put(b, x, 189 - i * 8, String.valueOf((char) c), 10); }
        if (mana >= 0) for (int i = 0; i < 10; i++) x = put(b, x, 16 + i * 8, String.valueOf((char) (mana >= i * 2 + 2 ? 0xE130 : mana == i * 2 + 1 ? 0xE131 : 0xE132)), 10);   // mana nad brněním
        move(b, W - x);
        return Component.text(b.toString(), NamedTextColor.WHITE).font(Key.key("squarestar", "hud")).shadowColor(ShadowColor.none());
    }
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
