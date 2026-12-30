package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameType;
import cz.adrrex.squarestar.game.games.BotDuel;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** PvP menu: Mars nebo Minecraft → hráči, bot, nebo kamarád. A výzvy na duel (/duel jméno). */
public final class Duel implements CommandExecutor, TabCompleter {
    private record Call(UUID from, boolean earth, long until) { }
    private final SquareStar pl; private final Map<UUID, Map<UUID, Call>> calls = new HashMap<>();
    public Duel(SquareStar pl) { this.pl = pl; }

    private static String style(boolean earth) { return earth ? "&aMinecraft PvP" : "&cMars PvP"; }
    private boolean free(Player p) { return p.isOnline() && p.getWorld() == pl.mars && pl.games.of(p) == null && !Basic.vanished.contains(p.getUniqueId()); }

    // ---------------- menu ----------------
    /** 1. krok; false = klient karty neumí (Bedrock) */
    public boolean menu(Player p) {
        return Karty.open(pl, p, "&c&l⚔ PvP", "&7Jak chceš bojovat?", List.of(
                new Karty.Card("v_mars", "Mars PvP", null, "&7Nízká gravitace, vysoké skoky\n&7Navíc jetpack, laser a granáty", () -> who(p, false)),
                new Karty.Card("v_zeme", "Minecraft PvP", null, "&7Normální gravitace\n&7Klasické meče, luky a štíty", () -> who(p, true)),
                new Karty.Card("sumo", "Sumo", null, "&7Vystrč soupeře z talíře\n&7Jen odhazování, žádné poškození", () -> pl.games.join(p, GameType.SUMO))), List.of(), new Karty.Btn("&f◀ Zpět", () -> pl.games.openMenu(p)));
    }
    private void who(Player p, boolean e) {
        Karty.open(pl, p, style(e), "&7Proti komu?", List.of(
                new Karty.Card("v_hraci", "Hráči", null, "&71v1, všichni proti všem, 5v5 i 10v10\n&7Počkáš na ostatní v čekárně", () -> modes(p, e)),
                new Karty.Card("v_bot", "Bot", null, "&7Hraješ hned, nikoho nepotřebuješ\n&74 obtížnosti, na 3 vyhraná kola", () -> bots(p, e)),
                new Karty.Card("v_kamos", "Kamarád", null, "&7Vyzvi konkrétního hráče na duel\n&7Nikdo cizí se nepřipojí", () -> pick(p, e))), List.of(), new Karty.Btn("&f◀ Zpět", () -> menu(p)));
    }
    private void modes(Player p, boolean e) {
        List<Karty.Card> k = new ArrayList<>();
        for (GameType g : List.of(GameType.PVP1V1, GameType.DUELS, GameType.PVP, GameType.PVP5V5, GameType.PVP10V10)) { int n = pl.games.waitingFor(g, e);
            k.add(new Karty.Card(g.name().toLowerCase(Locale.ROOT), switch (g) { case PVP1V1 -> "1v1"; case PVP -> "Každý sám"; case PVP5V5 -> "5v5"; case PVP10V10 -> "10v10"; default -> "Duel na kola"; }, n > 0 ? "&e● &f" + n : null, "&7" + g.desc + "\n&7Čeká: &a" + n, () -> pl.games.join(p, g, e))); }
        Karty.open(pl, p, style(e), "&7Vyber si režim.", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> who(p, e)));
    }
    private void bots(Player p, boolean e) {
        List<Karty.Card> k = new ArrayList<>(); for (BotDuel.Level l : BotDuel.Level.values()) k.add(new Karty.Card("v_" + l.name().toLowerCase(Locale.ROOT), l.title, null, "&7" + l.info, () -> bot(p, e, l)));
        Karty.open(pl, p, "&b&l🤖 Bot", "&7Jak těžký má být?", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> who(p, e)));
    }
    private void pick(Player p, boolean e) {
        List<Player> l = new ArrayList<>(); for (Player o : Bukkit.getOnlinePlayers()) if (o != p && free(o)) l.add(o);
        l.sort(Comparator.comparing((Player o) -> pl.friends == null || !pl.friends.are(p, o)).thenComparing(Player::getName));   // přátelé první
        if (l.isEmpty()) { U.msg(p, "&eV lobby teď nikdo další není. &7Zkus zatím bota!"); bots(p, e); return; }
        List<Karty.Card> k = new ArrayList<>(); for (Player o : l.subList(0, Math.min(12, l.size()))) { boolean f = pl.friends != null && pl.friends.are(p, o); k.add(new Karty.Card("v_kamos", o.getName(), f ? "&d♥" : null, f ? "&dTvůj kamarád\n&7Klikni a pošleš výzvu" : "&7Klikni a pošleš výzvu", () -> call(p, o, e))); }
        Karty.open(pl, p, "&d&l⚔ Koho vyzveš?", l.size() > 12 ? "&7Další hráče vyzveš přes &e/duel <jméno>" : "&7Vyber si soupeře.", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> who(p, e)));
    }

    // ---------------- bot ----------------
    private void bot(Player p, boolean earth, BotDuel.Level lv) {
        Game now = pl.games.of(p); if (now != null) { if (now.state != Game.State.WAITING) { U.msg(p, "&cUž jsi ve hře. &7Napiš &e/ss leave"); return; } pl.games.leave(p); }
        if (!free(p)) { U.msg(p, "&cS botem se hraje z lobby."); return; }
        Game g = pl.games.openPrivate(GameType.DUELS, earth, slot -> new BotDuel(pl.games, slot, lv)); if (g == null) { U.msg(p, "&cVšechny arény jsou plné, zkus to za chvíli."); return; }
        pl.games.joinEvent(p, g); U.msg(p, "&7Vyber si kit a za chvilku to začne!");
    }

    // ---------------- výzvy ----------------
    private void call(Player p, Player t, boolean earth) {
        if (t == p) { U.msg(p, "&7Sám sebe nevyzveš. Zkus &e/duel bot"); return; }
        if (!free(p)) { U.msg(p, "&cVyzývat můžeš jen z lobby."); return; }
        if (!free(t)) { U.msg(p, "&e" + t.getName() + " &7teď není v lobby."); return; }
        Call back = calls.getOrDefault(p.getUniqueId(), Map.of()).get(t.getUniqueId()); if (back != null && back.until > System.currentTimeMillis()) { accept(p, t); return; }      // vyzval mě první
        Call old = calls.getOrDefault(t.getUniqueId(), Map.of()).get(p.getUniqueId()); if (old != null && old.until > System.currentTimeMillis() + 45_000) { U.msg(p, "&7Výzva už je poslaná, počkej na odpověď."); return; }
        calls.computeIfAbsent(t.getUniqueId(), u -> new HashMap<>()).put(p.getUniqueId(), new Call(p.getUniqueId(), earth, System.currentTimeMillis() + 60_000));
        U.msg(p, "&aVýzva poslána hráči &e" + t.getName() + "&a. Má minutu na odpověď.");
        U.title(t, "&c&l⚔ VÝZVA NA DUEL", "&e" + p.getName() + " &8| " + style(earth)); t.playSound(t, Sound.EVENT_RAID_HORN, 3, 1.3f);
        U.msg(t, "&e" + p.getName() + " &7tě vyzývá na duel: " + style(earth));
        ChatFree.send(t, U.c(Lang.t(t, "  &a&l[ ⚔ PŘIJMOUT ]")).clickEvent(ClickEvent.runCommand("/duel prijmout " + p.getName())).append(U.c("   ")).append(U.c(Lang.t(t, "&c&l[ ODMÍTNOUT ]")).clickEvent(ClickEvent.runCommand("/duel odmitnout " + p.getName()))));
    }
    private void accept(Player t, Player p) {
        Call c = calls.getOrDefault(t.getUniqueId(), new HashMap<>()).remove(p.getUniqueId());
        if (c == null || c.until < System.currentTimeMillis()) { U.msg(t, "&cTahle výzva už neplatí."); return; }
        if (!free(t) || !free(p)) { U.msg(t, "&cOba musíte být v lobby."); return; }
        Game g = pl.games.openPrivate(GameType.DUELS, c.earth, null); if (g == null) { U.msg(t, "&cVšechny arény jsou plné, zkus to za chvíli."); U.msg(p, "&cVšechny arény jsou plné, zkus to za chvíli."); return; }
        pl.games.joinEvent(p, g); pl.games.joinEvent(t, g); for (Player x : List.of(p, t)) U.title(x, "&c&l⚔ DUEL", "&e" + p.getName() + " &7proti &e" + t.getName());
    }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        if (!(s instanceof Player p)) return true;
        if (a.length == 0) { if (!menu(p)) U.msg(p, "&e/duel <hráč> [mars|minecraft] &7nebo &e/duel bot [lehky|stredni|tezky|expert]"); return true; }
        boolean earth = !a[a.length - 1].equalsIgnoreCase("mars"); Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "bot" -> { BotDuel.Level lv = null; if (a.length > 1) try { lv = BotDuel.Level.valueOf(a[1].toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ignored) { }
                if (lv != null) bot(p, earth, lv); else if (Ranks.bedrock(p)) bot(p, earth, BotDuel.Level.STREDNI); else bots(p, earth); }
            case "prijmout", "accept" -> { if (t == null) U.msg(p, "&cHráč už není online."); else accept(p, t); }
            case "odmitnout", "deny" -> { if (t != null && calls.getOrDefault(p.getUniqueId(), new HashMap<>()).remove(t.getUniqueId()) != null) { U.msg(p, "&7Výzva odmítnuta."); U.msg(t, "&e" + p.getName() + " &7tvoji výzvu odmítl."); } }
            default -> { Player o = Bukkit.getPlayerExact(a[0]); if (o == null || Basic.vanished.contains(o.getUniqueId())) U.msg(p, "&cHráč &e" + a[0] + " &cnení online."); else call(p, o, earth); }
        }
        return true;
    }
    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        List<String> o = new ArrayList<>(); if (a.length == 1) { o.add("bot"); for (Player p : Bukkit.getOnlinePlayers()) if (p != s && !Basic.vanished.contains(p.getUniqueId())) o.add(p.getName()); }
        else if (a[0].equalsIgnoreCase("bot") && a.length == 2) o.addAll(List.of("lehky", "stredni", "tezky", "expert")); else o.addAll(List.of("minecraft", "mars"));
        String q = a[a.length - 1].toLowerCase(Locale.ROOT); o.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(q)); return o;
    }
}
