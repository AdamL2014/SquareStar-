package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameType;
import cz.adrrex.squarestar.game.games.*;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** PvP menu: souboje v 10 módech (fronta, bot, kamarád), velké bitvy, přerovnání kitu a žebříčky. Příkaz /duel. */
public final class Duel implements CommandExecutor, TabCompleter {
    private record Call(UUID from, PvpMode mode, boolean earth, long until) { }
    private enum Why { FRONTA, BOT, KAMARAD, KIT, TOP }
    private final SquareStar pl; private final KitEdit kits; private final Map<UUID, Map<UUID, Call>> calls = new HashMap<>();
    private final Set<UUID> mars = new HashSet<>(); private final Map<UUID, PvpMode> last = new HashMap<>(); private final Map<UUID, BotDuel.Level> lastBot = new HashMap<>(); private final Map<UUID, Long> shout = new HashMap<>();
    public Duel(SquareStar pl) { this.pl = pl; kits = new KitEdit(pl); }

    private static String style(PvpMode m, boolean earth) { return "&e" + m.title + (earth ? "" : " &cna Marsu"); }
    private boolean earth(Player p) { return !mars.contains(p.getUniqueId()); }
    private boolean free(Player p) { return p.isOnline() && p.getWorld() == pl.mars && pl.games.of(p) == null && !Basic.vanished.contains(p.getUniqueId()); }
    /** hráč, který dohrál, může z konce hry rovnou dál */
    private boolean done(Player p) { Game g = pl.games.of(p); return g != null && (g.state == Game.State.ENDING || g.practice); }
    private void out(Player p) { if (done(p)) pl.games.leave(p); }

    // ---------------- menu ----------------
    /** 1. krok; false = klient karty neumí (Bedrock) */
    public boolean menu(Player p) {
        return Karty.open(pl, p, "&c&l⚔ PvP", "&7Co chceš hrát?", List.of(
                new Karty.Card("v_hraci", "Souboj 1v1", null, "&710 módů, body a divize\n&7Najde ti soupeře", () -> pick(p, Why.FRONTA)),
                new Karty.Card("v_bot", "Trénink s botem", null, "&7Hraješ hned, nikoho nepotřebuješ\n&7Umí všech 10 módů, 4 obtížnosti", () -> pick(p, Why.BOT)),
                new Karty.Card("v_kamos", "Vyzvi kamaráda", null, "&7Vyber mód a soupeře\n&7Nikdo cizí se nepřipojí", () -> pick(p, Why.KAMARAD)),
                new Karty.Card("pvp10v10", "Velké bitvy", null, "&7Každý sám, 5v5, 10v10 a sumo", () -> battles(p)),
                new Karty.Card("v_kit", "Uspořádat kit", null, "&7Přeskládej si věci v liště,\n&7jak jsi zvyklý", () -> pick(p, Why.KIT)),
                new Karty.Card("v_poradi", "Body a žebříčky", null, "&7Tvoje divize a nejlepší hráči", () -> pick(p, Why.TOP))), List.of(), new Karty.Btn("&f◀ Zpět", () -> pl.games.openMenu(p)));
    }
    public boolean modes(Player p) { return pick(p, Why.FRONTA); }
    private boolean pick(Player p, Why y) {
        List<Karty.Card> k = new ArrayList<>(); boolean e = earth(p);
        for (PvpMode m : PvpMode.values()) { if (y == Why.KIT && !m.layout()) continue; int n = pl.games.waitingFor(m.name()), b = PvpRank.get(pl, p, m, "bot"), pts = PvpRank.points(pl, p, m);
            String badge = switch (y) { case FRONTA -> n > 0 ? "&e● &f" + n : null; case BOT -> b > 0 ? "&a✔ &f" + b + "/4" : null; case TOP -> "&f" + pts; default -> null; };
            String tip = "&7" + m.l1 + "\n&7" + m.l2 + switch (y) { case FRONTA -> "\n&7Čeká: &a" + n + " &8| &7Hraje: &e" + pl.games.playingIn(m.name()) + "\n&7Ty: " + PvpRank.div(pts) + " &7" + pts + " bodů"; case BOT -> "\n&7Poražené obtížnosti: &a" + b + "&7/4"; case TOP -> "\n" + PvpRank.div(pts) + " &7" + pts + " bodů"; default -> ""; };
            k.add(new Karty.Card("v_" + m.id(), m.title, badge, tip, () -> { switch (y) { case FRONTA -> queue(p, m); case BOT -> bots(p, m); case KAMARAD -> friends(p, m); case KIT -> kits.open(p, m); case TOP -> top(p, m); } })); }
        if (y == Why.FRONTA || y == Why.BOT) k.add(new Karty.Card("v_nahoda", "Náhodný mód", null, "&7Nech se překvapit", () -> { PvpMode m = PvpMode.values()[new Random().nextInt(PvpMode.values().length)]; if (y == Why.BOT) bots(p, m); else queue(p, m); }));
        if (y != Why.KIT && y != Why.TOP) k.add(new Karty.Card(e ? "v_zeme" : "v_mars", e ? "Země" : "Mars", null, e ? "&7Normální gravitace\n&eKlikni a budeš hrát na Marsu" : "&7Nízká gravitace, vysoké skoky\n&eKlikni a budeš hrát na Zemi", () -> { if (!mars.remove(p.getUniqueId())) mars.add(p.getUniqueId()); pick(p, y); }));
        return Karty.open(pl, p, "&c&l⚔ " + switch (y) { case FRONTA -> "Souboj 1v1"; case BOT -> "Trénink s botem"; case KAMARAD -> "Vyzvi kamaráda"; case KIT -> "Uspořádat kit"; case TOP -> "Body a žebříčky"; }, null, k, List.of(), new Karty.Btn("&f◀ Zpět", () -> menu(p)));
    }
    private void battles(Player p) {
        List<Karty.Card> k = new ArrayList<>(); boolean e = earth(p);
        for (GameType g : List.of(GameType.PVP, GameType.PVP5V5, GameType.PVP10V10, GameType.SUMO)) { int n = pl.games.waitingFor(g, e);
            k.add(new Karty.Card(g.name().toLowerCase(Locale.ROOT), switch (g) { case PVP -> "Každý sám"; case PVP5V5 -> "5v5"; case PVP10V10 -> "10v10"; default -> "Sumo pro víc"; }, n > 0 ? "&e● &f" + n : null, "&7" + g.desc + "\n&7Čeká: &a" + n, () -> pl.games.join(p, g, e))); }
        k.add(new Karty.Card(e ? "v_zeme" : "v_mars", e ? "Země" : "Mars", null, e ? "&7Normální gravitace\n&eKlikni a budeš hrát na Marsu" : "&7Nízká gravitace, jetpack a laser\n&eKlikni a budeš hrát na Zemi", () -> { if (!mars.remove(p.getUniqueId())) mars.add(p.getUniqueId()); battles(p); }));
        Karty.open(pl, p, "&c&l⚔ Velké bitvy", null, k, List.of(), new Karty.Btn("&f◀ Zpět", () -> menu(p)));
    }
    private void bots(Player p, PvpMode m) {
        int b = PvpRank.get(pl, p, m, "bot"); List<Karty.Card> k = new ArrayList<>(); for (BotDuel.Level l : BotDuel.Level.values()) k.add(new Karty.Card("v_" + l.name().toLowerCase(Locale.ROOT), l.title, b > l.ordinal() ? "&a✔" : null, "&7" + l.info, () -> bot(p, m, l)));
        Karty.open(pl, p, "&b&l🤖 " + m.title, "&7Jak těžký má být?", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> pick(p, Why.BOT)));
    }
    private void friends(Player p, PvpMode m) {
        List<Player> l = new ArrayList<>(); for (Player o : Bukkit.getOnlinePlayers()) if (o != p && free(o)) l.add(o);
        l.sort(Comparator.comparing((Player o) -> pl.friends == null || !pl.friends.are(p, o)).thenComparing(Player::getName));   // přátelé první
        if (l.isEmpty()) { U.msg(p, "&eV lobby teď nikdo další není. &7Zkus zatím bota!"); bots(p, m); return; }
        List<Karty.Card> k = new ArrayList<>(); for (Player o : l.subList(0, Math.min(12, l.size()))) { boolean f = pl.friends != null && pl.friends.are(p, o); k.add(new Karty.Card("v_kamos", o.getName(), f ? "&d♥" : null, f ? "&dTvůj kamarád\n&7Klikni a pošleš výzvu" : "&7Klikni a pošleš výzvu", () -> call(p, o, m, earth(p)))); }
        Karty.open(pl, p, "&d&l⚔ Koho vyzveš?", l.size() > 12 ? "&7Další hráče vyzveš přes &e/duel <jméno>" : "&7Vyber si soupeře.", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> pick(p, Why.KAMARAD)));
    }
    private void top(Player p, PvpMode m) {
        int pts = PvpRank.points(pl, p, m), n = PvpRank.next(pts), w = PvpRank.get(pl, p, m, "w"), l = PvpRank.get(pl, p, m, "l"); List<String> t = new ArrayList<>();
        t.add("&f" + p.getName() + ": " + PvpRank.div(pts) + " &7– &e" + pts + " bodů" + (n > 0 ? " &8(další divize za " + n + ")" : "")); t.add("&7Výhry: &a" + w + " &8| &7Prohry: &c" + l + " &8| &7Série: &6" + PvpRank.get(pl, p, m, "s") + " &7(nejlepší " + PvpRank.get(pl, p, m, "sb") + ")"); t.add(" ");
        var top = PvpRank.top(pl, m, 10); if (top.isEmpty()) t.add("&7Zatím nikdo nehrál. Buď první!"); for (int i = 0; i < top.size(); i++) t.add((i == 0 ? "&6&l" : i == 1 ? "&f&l" : i == 2 ? "&c&l" : "&7") + (i + 1) + ". &f" + top.get(i).getKey() + " &8– &e" + top.get(i).getValue() + " " + PvpRank.div(top.get(i).getValue()));
        if (!Karty.open(pl, p, "&e&l" + m.title, null, List.of(new Karty.Card("v_hraci", "Hrát o body", null, "&7Najde ti soupeře", () -> queue(p, m)), new Karty.Card("v_bot", "Trénovat", null, "&7Souboj s botem", () -> bots(p, m))), t, new Karty.Btn("&f◀ Zpět", () -> pick(p, Why.TOP)))) for (String s : t) U.msg(p, s);
    }

    // ---------------- fronta ----------------
    private void queue(Player p, PvpMode m) { out(p); last.put(p.getUniqueId(), m); lastBot.remove(p.getUniqueId()); pl.games.join(p, GameType.DUELS, earth(p), m.name()); }
    /** hráč čeká sám: dá vědět ostatním v lobby a těm, co trénují s botem */
    public void seek(Player p, String mode, boolean earth) {
        PvpMode m = PvpMode.of(mode); if (m == null) return; last.put(p.getUniqueId(), m); long now = System.currentTimeMillis(); if (now - shout.getOrDefault(p.getUniqueId(), 0L) < 60_000) return; shout.put(p.getUniqueId(), now);
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p && (free(o) || pl.games.of(o) != null && pl.games.of(o).practice)) ChatFree.send(o, U.c(Lang.t(o, U.PREFIX + "&e" + p.getName() + " &7hledá soupeře: " + style(m, earth) + " ")).append(U.c(Lang.t(o, "&a&l[⚔ PŘIDAT SE]")).clickEvent(ClickEvent.runCommand("/duel hraj " + m.id() + (earth ? "" : " mars")))));
    }
    /** ještě jednou totéž (i s botem) */
    public void again(Player p) { PvpMode m = last.get(p.getUniqueId()); BotDuel.Level l = lastBot.get(p.getUniqueId()); out(p); if (m == null) menu(p); else if (l != null) bot(p, m, l); else queue(p, m); }

    // ---------------- bot ----------------
    private void bot(Player p, PvpMode m, BotDuel.Level lv) {
        out(p); Game now = pl.games.of(p); if (now != null) { if (now.state != Game.State.WAITING) { U.msg(p, "&cUž jsi ve hře. &7Napiš &e/ss leave"); return; } pl.games.leave(p); }
        if (!free(p)) { U.msg(p, "&cS botem se hraje z lobby."); return; }
        Game g = pl.games.openPrivate(GameType.DUELS, earth(p), slot -> new BotDuel(pl.games, slot, m, lv)); if (g == null) { U.msg(p, "&cVšechny arény jsou plné, zkus to za chvíli."); return; }
        last.put(p.getUniqueId(), m); lastBot.put(p.getUniqueId(), lv); pl.games.joinEvent(p, g);
    }

    // ---------------- výzvy ----------------
    private void call(Player p, Player t, PvpMode m, boolean earth) {
        if (t == p) { U.msg(p, "&7Sám sebe nevyzveš. Zkus &e/duel bot"); return; }
        if (!free(p) && !done(p)) { U.msg(p, "&cVyzývat můžeš jen z lobby."); return; }
        if (!free(t) && !done(t)) { U.msg(p, "&e" + t.getName() + " &7teď není v lobby."); return; }
        Call back = calls.getOrDefault(p.getUniqueId(), Map.of()).get(t.getUniqueId()); if (back != null && back.until > System.currentTimeMillis()) { accept(p, t); return; }      // vyzval mě první
        Call old = calls.getOrDefault(t.getUniqueId(), Map.of()).get(p.getUniqueId()); if (old != null && old.until > System.currentTimeMillis() + 45_000) { U.msg(p, "&7Výzva už je poslaná, počkej na odpověď."); return; }
        calls.computeIfAbsent(t.getUniqueId(), u -> new HashMap<>()).put(p.getUniqueId(), new Call(p.getUniqueId(), m, earth, System.currentTimeMillis() + 60_000)); last.put(p.getUniqueId(), m);
        U.msg(p, "&aVýzva poslána hráči &e" + t.getName() + "&a. Má minutu na odpověď.");
        U.title(t, "&c&l⚔ VÝZVA NA SOUBOJ", "&e" + p.getName() + " &8| " + style(m, earth)); t.playSound(t, Sound.EVENT_RAID_HORN, 3, 1.3f);
        U.msg(t, "&e" + p.getName() + " &7tě vyzývá na souboj: " + style(m, earth));
        ChatFree.send(t, U.c(Lang.t(t, "  &a&l[ ⚔ PŘIJMOUT ]")).clickEvent(ClickEvent.runCommand("/duel prijmout " + p.getName())).append(U.c("   ")).append(U.c(Lang.t(t, "&c&l[ ODMÍTNOUT ]")).clickEvent(ClickEvent.runCommand("/duel odmitnout " + p.getName()))));
    }
    private void accept(Player t, Player p) {
        Call c = calls.getOrDefault(t.getUniqueId(), new HashMap<>()).remove(p.getUniqueId());
        if (c == null || c.until < System.currentTimeMillis()) { U.msg(t, "&cTahle výzva už neplatí."); return; }
        out(t); out(p); if (!free(t) || !free(p)) { U.msg(t, "&cOba musíte být v lobby."); return; }
        Game g = pl.games.openPrivate(GameType.DUELS, c.earth, slot -> new Duels(pl.games, slot, c.mode)); if (g == null) { U.msg(t, "&cVšechny arény jsou plné, zkus to za chvíli."); U.msg(p, "&cVšechny arény jsou plné, zkus to za chvíli."); return; }
        for (Player x : List.of(p, t)) { last.put(x.getUniqueId(), c.mode); lastBot.remove(x.getUniqueId()); } pl.games.joinEvent(p, g); pl.games.joinEvent(t, g); for (Player x : List.of(p, t)) U.title(x, "&c&l⚔ " + c.mode.title, "&e" + p.getName() + " &7proti &e" + t.getName());
    }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        if (!(s instanceof Player p)) return true;
        if (a.length == 0) { if (!menu(p)) { pl.games.openPvp(p); U.msg(p, "&e/duel bot <mód> <obtížnost> &7nebo &e/duel <hráč> <mód>"); } return true; }
        PvpMode m = null; BotDuel.Level lv = null; boolean mars = false; for (String q : a) { if (PvpMode.of(q) != null) m = PvpMode.of(q); if (q.equalsIgnoreCase("mars")) mars = true; for (BotDuel.Level x : BotDuel.Level.values()) if (x.name().equalsIgnoreCase(q)) lv = x; } Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        PvpMode mode = m != null ? m : last.getOrDefault(p.getUniqueId(), PvpMode.KLASIK); boolean bed = Ranks.bedrock(p);
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "bot" -> { if (mars) this.mars.add(p.getUniqueId()); if (lv != null || bed) bot(p, mode, lv == null ? BotDuel.Level.STREDNI : lv); else if (m != null) bots(p, m); else pick(p, Why.BOT); }
            case "hraj" -> { if (m == null) pick(p, Why.FRONTA); else { if (mars) this.mars.add(p.getUniqueId()); else this.mars.remove(p.getUniqueId()); queue(p, m); } }
            case "znovu" -> again(p);
            case "souboje" -> { out(p); if (!pick(p, Why.FRONTA)) pl.games.openPvp(p); }
            case "odveta" -> { if (t == null) U.msg(p, "&cHráč už není online."); else call(p, t, mode, earth(p)); }
            case "kit" -> { if (!free(p)) U.msg(p, "&cKit si přerovnáš jen v lobby."); else if (m != null && m.layout()) kits.open(p, m); else if (!pick(p, Why.KIT)) kits.open(p, PvpMode.KLASIK); }
            case "body", "top" -> { if (m != null || bed) top(p, mode); else pick(p, Why.TOP); }
            case "prijmout", "accept" -> { if (t == null) U.msg(p, "&cHráč už není online."); else accept(p, t); }
            case "odmitnout", "deny" -> { if (t != null && calls.getOrDefault(p.getUniqueId(), new HashMap<>()).remove(t.getUniqueId()) != null) { U.msg(p, "&7Výzva odmítnuta."); U.msg(t, "&e" + p.getName() + " &7tvoji výzvu odmítl."); } }
            default -> { Player o = Bukkit.getPlayerExact(a[0]); if (o == null || Basic.vanished.contains(o.getUniqueId())) U.msg(p, "&cHráč &e" + a[0] + " &cnení online."); else call(p, o, m != null ? m : PvpMode.KLASIK, !mars && earth(p)); }
        }
        return true;
    }
    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        List<String> o = new ArrayList<>(); if (a.length == 1) { o.addAll(List.of("bot", "hraj", "kit", "body", "znovu")); for (Player p : Bukkit.getOnlinePlayers()) if (p != s && !Basic.vanished.contains(p.getUniqueId())) o.add(p.getName()); }
        else { if (a.length == 2) for (PvpMode m : PvpMode.values()) o.add(m.id()); else o.add("mars"); if (a[0].equalsIgnoreCase("bot") && a.length == 3) o.addAll(List.of("lehky", "stredni", "tezky", "expert")); }
        String q = a[a.length - 1].toLowerCase(Locale.ROOT); o.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(q)); return o;
    }
}
