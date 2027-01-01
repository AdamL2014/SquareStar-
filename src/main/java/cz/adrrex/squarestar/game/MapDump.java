package cz.adrrex.squarestar.game;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.block.data.BlockData;

import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Jen pro vývoj (-Dssdump=složka): vypíše bloky všech map do souborů, aby šly vykreslit mimo hru. */
public final class MapDump {
    private MapDump() {}
    private static Game make(GameType t, GameManager gm) { return t == GameType.DUELS ? new cz.adrrex.squarestar.game.games.Duels(gm, 300, cz.adrrex.squarestar.game.games.PvpMode.of(System.getProperty("ssmode", "KLASIK"))) : t.create(gm, 300); }
    /** výpis kusu světa (lobby) a entit v něm */
    public static void world(SquareStar pl, org.bukkit.World w, int R, int y0, int y1, String file) { world(pl, w, 0, 0, R, y0, y1, file); }
    /** výřez kolem bodu; vypisuje se jen horních 14 bloků pod povrchem (souřadnice relativně ke středu) */
    public static void world(SquareStar pl, org.bukkit.World w, int cx, int cz, int R, int y0, int y1, String file) {
        Map<String, Integer> pal = new LinkedHashMap<>(); StringBuilder s = new StringBuilder();
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) for (int y = y0; y <= y1; y++) { var bl = w.getBlockAt(cx + x, y, cz + z); if (bl.getType().isAir()) continue; String d = bl.getBlockData().getAsString(true).replace("minecraft:", ""); int i = pal.computeIfAbsent(d, k -> pal.size()); s.append(x).append(' ').append(y).append(' ').append(z).append(' ').append(i).append('\n'); }
        try (PrintWriter o = new PrintWriter(file, "UTF-8")) { o.println("Lobby"); o.println(String.join("\t", pal.keySet())); o.print(s); } catch (Exception ex) { ex.printStackTrace(); }
        try (PrintWriter o = new PrintWriter(file + ".ent", "UTF-8")) { for (var e : w.getEntities()) { var l = e.getLocation(); String t = e instanceof org.bukkit.entity.TextDisplay td && td.text() != null ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(td.text()).replace('\n', '|') : ""; o.printf(java.util.Locale.US, "%s %.1f %.1f %.1f %s %s%n", e.getType(), l.getX(), l.getY(), l.getZ(), e.getScoreboardTags(), t); } } catch (Exception ex) { ex.printStackTrace(); }
    }
    public static void run(SquareStar pl, GameManager gm, String dir) {
        if (System.getProperty("sskino") != null) { pl.cinema.build(); world(pl, pl.mars, cz.adrrex.squarestar.Cinema.X, cz.adrrex.squarestar.Cinema.Z + 20, 24, 90, 125, dir + "/KINO_0.txt"); return; }
        if (System.getProperty("sslobby") != null) { world(pl, pl.mars, 125, 80, 190, dir + "/LOBBY_0.txt"); return; }
        String only = System.getProperty("ssdumponly", "");
        for (GameType t : GameType.values()) {
            if (t == GameType.UHCRUN || !only.isEmpty() && !("," + only + ",").contains("," + t.name() + ",")) continue;
            try { int n = make(t, gm).allMaps().size();
                for (int m = 0; m < n; m++) { Game g = make(t, gm); U.BlockQueue.Builder b = pl.queue.builder(g.w); String name = g.allMaps().get(m); g.dump(m, b);
                    Map<String, Integer> pal = new LinkedHashMap<>(); StringBuilder s = new StringBuilder();
                    for (Object[] e : b.entries()) { String d = ((BlockData) e[3]).getAsString(true).replace("minecraft:", ""); int i = pal.computeIfAbsent(d, k -> pal.size());
                        s.append((int) e[0] - g.ox).append(' ').append((int) e[1] - g.oy).append(' ').append((int) e[2] - g.oz).append(' ').append(i).append('\n'); }
                    try (PrintWriter w = new PrintWriter(dir + "/" + t.name() + "_" + m + ".txt", "UTF-8")) { w.println(name); w.println(String.join("\t", pal.keySet())); w.print(s); }
                    pl.getLogger().info("DUMP " + t + " " + m + " " + name + " bloků " + b.entries().size() + " min/max " + t.max);
                }
            } catch (Throwable ex) { pl.getLogger().warning("DUMP " + t + ": " + ex); ex.printStackTrace(); }
        }
    }
}
