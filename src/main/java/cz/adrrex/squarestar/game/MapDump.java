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
    public static void run(SquareStar pl, GameManager gm, String dir) {
        String only = System.getProperty("ssdumponly", "");
        for (GameType t : GameType.values()) {
            if (t == GameType.UHCRUN || !only.isEmpty() && !("," + only + ",").contains("," + t.name() + ",")) continue;
            try { int n = t.create(gm, 300).allMaps().size();
                for (int m = 0; m < n; m++) { Game g = t.create(gm, 300); U.BlockQueue.Builder b = pl.queue.builder(g.w); String name = g.allMaps().get(m); g.dump(m, b);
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
