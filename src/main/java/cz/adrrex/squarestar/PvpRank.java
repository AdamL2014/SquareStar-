package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.games.PvpMode;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.*;

/** Body, divize a série výher v soubojích. Každý mód má vlastní body (začíná se na 1000), silnější soupeř = víc bodů. */
public final class PvpRank {
    private PvpRank() { }
    private static final String[][] DIV = {{"0", "&6Dřevo"}, {"950", "&7Kámen"}, {"1050", "&fŽelezo"}, {"1125", "&eZlato"}, {"1225", "&bDiamant"}, {"1350", "&aSmaragd"}, {"1500", "&5Netherit"}, {"1700", "&c&lLegenda Marsu"}};
    private static final Map<String, Integer> TODAY = new HashMap<>(); private static int day;
    private static String k(PvpMode m, String f) { return "pvp." + m.id() + "." + f; }
    public static int get(SquareStar pl, Player p, PvpMode m, String f) { return pl.stats == null ? 0 : pl.stats.get(p, k(m, f)); }
    public static int points(SquareStar pl, Player p, PvpMode m) { int b = get(pl, p, m, "b"); return b == 0 ? 1000 : b; }
    public static String div(int pts) { String d = DIV[0][1]; for (String[] q : DIV) if (pts >= Integer.parseInt(q[0])) d = q[1]; return d; }
    /** kolik bodů chybí do další divize, 0 = nejvyšší */
    public static int next(int pts) { for (String[] q : DIV) if (pts < Integer.parseInt(q[0])) return Integer.parseInt(q[0]) - pts; return 0; }
    public static List<Map.Entry<String, Integer>> top(SquareStar pl, PvpMode m, int n) { return pl.stats.top(k(m, "b"), n); }
    public static void bot(SquareStar pl, Player p, PvpMode m, int level) { if (pl.stats != null && level > get(pl, p, m, "bot")) pl.stats.setInt(p, k(m, "bot"), level); }

    /** výsledek veřejného souboje; vrátí {body vítěze, body poraženého} (změna) */
    public static int[] result(SquareStar pl, Player win, Player lose, PvpMode m) {
        if (pl.stats == null) return new int[2];
        int a = points(pl, win, m), b = points(pl, lose, m), d = java.time.LocalDate.now().getDayOfYear(); if (d != day) { day = d; TODAY.clear(); }
        int same = TODAY.merge(win.getUniqueId() + ">" + lose.getUniqueId(), 1, Integer::sum);                     // pořád stejný soupeř = čím dál míň bodů
        int up = Math.max(1, (int) Math.round(32 / (1 + Math.max(0, same - 3) * .5) * (1 - 1 / (1 + Math.pow(10, (b - a) / 400.0))))), down = Math.min(up, b - 800);
        pl.stats.setInt(win, k(m, "b"), a + up); pl.stats.setInt(lose, k(m, "b"), b - Math.max(0, down));
        pl.stats.add(win, k(m, "w"), 1); pl.stats.add(lose, k(m, "l"), 1); pl.stats.add(win, k(m, "s"), 1); pl.stats.setInt(lose, k(m, "s"), 0); int s = get(pl, win, m, "s"); if (s > get(pl, win, m, "sb")) pl.stats.setInt(win, k(m, "sb"), s);
        if (!div(a).equals(div(a + up))) { U.title(win, div(a + up), "&7Postoupil jsi do vyšší divize!"); win.playSound(win, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1.1f); }
        if (s == 3 || s > 0 && s % 5 == 0) for (Player q : Bukkit.getOnlinePlayers()) if (q.getWorld() == pl.mars || q == win || q == lose) U.msg(q, "&6🔥 " + win.getName() + " &7má sérii &e" + s + " &7výher v řadě! &8(" + m.title + ")");
        return new int[]{up, -Math.max(0, down)};
    }
}
