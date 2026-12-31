package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Scoreboard;

import java.util.*;

/** Sidebar vpravo v lobby: rank, level, mince, denní úkoly, odměna, parta, kolik lidí hraje. */
public final class LobbyBoard implements Listener {
    private final SquareStar pl;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private int tick;

    public LobbyBoard(SquareStar pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, () -> update(false), 5, 10);
        Bukkit.getScheduler().runTaskTimer(pl, () -> update(true), 2, 2);   // nový hráč / konec cutscény: tabule hned, ne až za chvíli   // hned po připojení (dřív až po 2 s)
    }

    private void update(boolean onlyFresh) {
        if (!onlyFresh) tick++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean lobby = p.getWorld() == pl.mars && pl.games.of(p) == null   // tabule hned po připojení
                    || pl.games.of(p) == null && cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld());   // i v survivalu (s biomem a rezidencí)
            lobby |= pl.games.of(p) == null && cz.adrrex.squarestar.survival.Studio.is(p.getWorld());
            Scoreboard sb = boards.get(p.getUniqueId());
            if (onlyFresh && (sb != null || !lobby)) continue;
            if (!lobby) {
                if (sb != null) { boards.remove(p.getUniqueId()); if (p.getScoreboard() == sb) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard()); }
                continue;
            }
            // jiná část pluginu (hra) má vlastní tabuli -> nesahat
            if (sb != null && p.getScoreboard() != sb && p.getScoreboard() != Bukkit.getScoreboardManager().getMainScoreboard()) continue;
            boolean fresh = sb == null;
            if (fresh) { sb = Bukkit.getScoreboardManager().getNewScoreboard(); boards.put(p.getUniqueId(), sb); }
            cz.adrrex.squarestar.game.Game.copyRankTeams(sb);   // ranky v tabu a nad hlavou musí sedět i s vlastní tabulí
            if (p.getScoreboard() != sb) p.setScoreboard(sb);
            draw(p, sb);
        }
    }

    /** Mars logo nahoře na tabuli (stejné v lobby, survivalu i minihrách) */
    public static net.kyori.adventure.text.Component title(SquareStar pl, Player p) {
        net.kyori.adventure.text.Component title;
        if (pl.ranks.hasPack(p)) {   // Mars ikonka + logo SquareStar z resource packu
            var f = net.kyori.adventure.key.Key.key("squarestar", "ranks");
            title = net.kyori.adventure.text.Component.text("\ue400").font(f).color(net.kyori.adventure.text.format.NamedTextColor.WHITE)
                    .append(net.kyori.adventure.text.Component.text(" ").font(net.kyori.adventure.key.Key.key("minecraft","default"))).append(net.kyori.adventure.text.Component.text("\ue100").font(f).color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                    .append(net.kyori.adventure.text.Component.text(" ").font(net.kyori.adventure.key.Key.key("minecraft","default"))).append(net.kyori.adventure.text.Component.text("\ue400").font(f).color(net.kyori.adventure.text.format.NamedTextColor.WHITE));
        } else title = U.c(Lang.t(p, "&c♂ &6&lSQUARE&e&lSTAR &c♂"));
        return title;
    }
    static final String SEP = "&4&m  &c&m  &6&m  &e&m    &6&m  &c&m  &4&m  ";
    /** první řádky každé tabule: datum a počet hráčů online, pod tím čára */
    public static List<net.kyori.adventure.text.Component> head() {
        List<net.kyori.adventure.text.Component> l = new ArrayList<>();
        l.add(U.c("&6" + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) + " &8• &a● &f" + Bukkit.getOnlinePlayers().size() + " &7online"));
        l.add(U.c(SEP)); return l;
    }
    /** poslední řádky každé tabule */
    public static void foot(List<net.kyori.adventure.text.Component> l, boolean en) { l.add(U.c(SEP + "&r")); l.add(U.c("&c♂ &6&lSQUARESTAR &c" + (en ? "on Mars" : "na Marsu"))); }
    /** vykreslí tabuli bez blikání: objektiv se nemaže, přepíšou se jen řádky, které se změnily */
    public static void render(Scoreboard sb, String name, net.kyori.adventure.text.Component title, List<net.kyori.adventure.text.Component> l) { render(sb, name, title, l, null); }
    public static void render(Scoreboard sb, String name, net.kyori.adventure.text.Component title, List<net.kyori.adventure.text.Component> l, org.bukkit.entity.Player p) {
        if (p != null) { title = I18n.fix(title, p); l.replaceAll(c -> I18n.fix(c, p)); }
        var o = sb.getObjective(name);
        if (o == null) { o = sb.registerNewObjective(name, org.bukkit.scoreboard.Criteria.DUMMY, title);
            o.setDisplaySlot(org.bukkit.scoreboard.DisplaySlot.SIDEBAR); o.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank()); }
        else if (!title.equals(o.displayName())) o.displayName(title);
        int sc = l.size(), i = 0;
        for (var c : l) { var sc2 = o.getScore("§" + Integer.toHexString(i / 16) + "§" + Integer.toHexString(i % 16) + "§r");
            if (!c.equals(sc2.customName())) sc2.customName(c); if (!sc2.isScoreSet() || sc2.getScore() != sc) sc2.setScore(sc); sc--; i++; }
        for (; i < 32; i++) { String k = "§" + Integer.toHexString(i / 16) + "§" + Integer.toHexString(i % 16) + "§r"; if (o.getScore(k).isScoreSet()) sb.resetScores(k); }
    }

    private void draw(Player p, Scoreboard sb) {
        boolean en = Lang.en(p);
        int lvl = pl.levels.level(p);
        List<net.kyori.adventure.text.Component> l = head();
        l.add(U.c("&7" + (en ? "Rank" : "Hodnost") + " &8» ").append(pl.ranks.badge(p)));
        if (cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld()) && pl.survival != null && pl.survival.life != null) {   // survival: kde jsem a čí je to tu
            l.add(U.c("&6" + Coins.ICON + " &f" + (en ? "Coins " : "Mince ") + "&6" + pl.coins.get(p)));
            l.add(U.c(" "));
            for (String s2 : pl.survival.life.boardLines(p)) l.add(U.c(s2));
            l.add(U.c("  "));
            l.add(U.c("&a🌍 &f" + (en ? "In survival " : "V survivalu ") + "&a" + p.getWorld().getPlayers().size()));
            foot(l, en); render(sb, "ssl", title(pl, p), l, p); return;
        }
        int xp = pl.levels.xp(p), spent = 0; for (int i = 1; i < lvl; i++) spent += Levels.need(i);
        int need = Math.max(1, Levels.need(lvl)), cur = Math.max(0, Math.min(need, xp - spent)), f = cur * 10 / need;
        l.add(U.c("&b◆ &f" + (en ? "Level " : "Úroveň ") + "&b" + lvl + " &8[&a" + "▮".repeat(f) + "&7" + "▯".repeat(10 - f) + "&8]"));
        l.add(U.c("&6" + Coins.ICON + " &f" + (en ? "Coins " : "Mince ") + "&6" + pl.coins.get(p)));
        l.add(U.c(" "));
        if (pl.progress != null) {
            l.add(U.c("&e☑ &f" + (en ? "Daily quests " : "Denní úkoly ") + "&a" + pl.progress.questsDone(p) + "&7/3"));
            l.add(U.c("&d🎁 &f" + (en ? "Reward " : "Odměna ") + (pl.progress.dailyReady(p) ? (en ? "&a&lready! &7/reward" : "&a&lpřipravená! &7/odmena") : (en ? "&7tomorrow" : "&7zítra"))));
            l.add(U.c("&6★ &f" + (en ? "Achievements " : "Úspěchy ") + "&e" + pl.progress.achCount(p)));
        }
        l.add(U.c("  "));
        if (pl.party != null && pl.party.of(p) != null && pl.party.of(p).members.size() > 1) l.add(U.c("&9👥 &f" + (en ? "Party " : "Parta ") + "&9" + pl.party.of(p).members.size()));
        l.add(U.c("&a▶ &f" + (en ? "In games " : "Ve hrách ") + "&e" + pl.games.activePlayers()));
        foot(l, en);
        render(sb, "ssl", title(pl, p), l, p);
    }

    private static String cap(String s) { return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT); }

    @EventHandler public void quit(PlayerQuitEvent e) { boards.remove(e.getPlayer().getUniqueId()); }
}
