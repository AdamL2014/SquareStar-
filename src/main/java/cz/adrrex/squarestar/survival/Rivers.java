package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.block.Block;

import java.util.*;

/**
 * Řeky z hor až k moři: když se vygeneruje pramen, najde se údolími cesta k nejbližší vodě níž (moře, jezero, nebo jiná řeka – přítok se do ní vlije)
 * a vyhloubí se souvislé koryto, které nikdy neteče do kopce. Místa, kde už někdo byl nebo bydlí, se nikdy nemění.
 */
public final class Rivers {
    private static final int STEP = 4, RADIUS = 288, MAX_CELLS = 5000, SEA = 63, MAX_CUT = 14, GAP = 130;
    private static final long PLAYED = 1200;   // tiky, které ve chunku někdo strávil: pak už je to „obydlené“ místo
    private final SquareStar pl; private final SvSurvival sv;
    private boolean busy; private final List<int[]> done = new ArrayList<>(); private final java.io.File file;
    private record Cell(int x, int z, int h, int spill) {}

    Rivers(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; file = new java.io.File(pl.getDataFolder(), "rivers.txt");
        try { if (file.exists()) for (String l : java.nio.file.Files.readAllLines(file.toPath())) { String[] a = l.split(","); done.add(new int[]{Integer.parseInt(a[0]), Integer.parseInt(a[1])}); } } catch (Exception ex) { pl.getLogger().warning("rivers.txt: " + ex.getMessage()); }
    }
    void clear() { done.clear(); file.delete(); }

    /** nový pramen; běží vždy jen jedna řeka naráz a další nejblíž GAP bloků od předchozí */
    void spring(World w, int x, int y, int z) {
        if (busy) return;
        for (int[] d : done) if (Math.hypot(d[0] - x, d[1] - z) < GAP) return;
        busy = true; new Search(w, x, y, z).next();
    }
    private void run(Runnable r) { if (pl.isEnabled()) Bukkit.getScheduler().runTask(pl, r); }
    private void end(String why, int x, int z) {
        pl.getLogger().info("Reka z " + x + "," + z + ": " + why);
        Bukkit.getScheduler().runTaskLater(pl, () -> busy = false, 20L * 60);   // minuta klid, ať generování neběží pořád
    }

    /** hledání údolím: vždy pokračuje tudy, kde by voda přetekla nejníž */
    private final class Search {
        final World w; final int sx, sy, sz; final Map<Long, Long> from = new HashMap<>(); final Set<Long> closed = new HashSet<>();
        final PriorityQueue<Cell> open = new PriorityQueue<>(Comparator.<Cell>comparingInt(Cell::spill).thenComparingInt(Cell::h));
        Search(World w, int x, int y, int z) { this.w = w; sx = x; sy = y; sz = z; open.add(new Cell(x, z, y, y)); from.put(key(x, z), key(x, z)); }

        void next() {
            for (int budget = 0; budget < 60; budget++) {
                Cell c = open.poll();
                if (c == null || closed.size() > MAX_CELLS) { end("nenasla cestu k mori", sx, sz); return; }
                if (!w.isChunkLoaded(c.x >> 4, c.z >> 4)) { open.add(c); load(c); return; }
                if (!closed.add(key(c.x, c.z))) continue;
                int[] g = ground(w, c.x, c.z);
                if (g[1] == 1 && g[0] < sy - 3 && Math.hypot(c.x - sx, c.z - sz) > 24) { path(c, g[0]); return; }   // moře, jezero i jiná řeka: přítok se vlije
                for (int[] d : new int[][]{{STEP, 0}, {-STEP, 0}, {0, STEP}, {0, -STEP}}) {
                    int nx = c.x + d[0], nz = c.z + d[1]; long k = key(nx, nz);
                    if (from.containsKey(k) || Math.hypot(nx - sx, nz - sz) > RADIUS) continue;
                    from.put(k, key(c.x, c.z));
                    // výška se zná až po načtení chunku; do té doby se bere výška souseda
                    int h = w.isChunkLoaded(nx >> 4, nz >> 4) ? ground(w, nx, nz)[0] : c.h;
                    open.add(new Cell(nx, nz, h, Math.max(c.spill == sy ? Integer.MIN_VALUE : c.spill, h)));
                }
            }
            run(this::next);
        }
        void load(Cell c) { w.getChunkAtAsync(c.x >> 4, c.z >> 4, true).whenComplete((ch, ex) -> run(() -> { if (ex != null || ch == null) { end("chunk se nenacetl", sx, sz); return; } next(); })); }

        void path(Cell last, int mouth) {
            List<int[]> p = new ArrayList<>(); long k = key(last.x, last.z);
            while (true) { p.add(new int[]{(int) (k >> 32), (int) k}); long f = from.get(k); if (f == k) break; k = f; }
            Collections.reverse(p);
            // vyhlazení zákrut a doplnění na souvislou čáru po jednom bloku
            List<double[]> s = new ArrayList<>(); for (int[] a : p) s.add(new double[]{a[0], a[1]});
            for (int it = 0; it < 3; it++) for (int i = 1; i < s.size() - 1; i++) for (int j = 0; j < 2; j++) s.get(i)[j] = (s.get(i - 1)[j] + 2 * s.get(i)[j] + s.get(i + 1)[j]) / 4;
            List<int[]> line = new ArrayList<>();
            for (int i = 0; i < s.size() - 1; i++) for (int q = 0; q < STEP * 2; q++) { double f = q / (STEP * 2.0);
                int x = (int) Math.round(s.get(i)[0] + (s.get(i + 1)[0] - s.get(i)[0]) * f), z = (int) Math.round(s.get(i)[1] + (s.get(i + 1)[1] - s.get(i)[1]) * f);
                if (line.isEmpty() || line.get(line.size() - 1)[0] != x || line.get(line.size() - 1)[1] != z) line.add(new int[]{x, z}); }
            line.add(new int[]{last.x, last.z});
            hold(line, mouth);
        }
        /** načte celé okolí koryta, ověří, že tam nikdo nebyl, a pak teprve kope */
        void hold(List<int[]> line, int mouth) {
            Set<Long> ch = new LinkedHashSet<>();
            for (int[] a : line) for (int dx = -8; dx <= 8; dx += 8) for (int dz = -8; dz <= 8; dz += 8) ch.add(key((a[0] + dx) >> 4, (a[1] + dz) >> 4));
            var all = ch.stream().map(c -> w.getChunkAtAsync((int) (c >> 32), (int) (long) c, true)).toArray(java.util.concurrent.CompletableFuture[]::new);
            java.util.concurrent.CompletableFuture.allOf(all).whenComplete((v, ex) -> run(() -> {
                if (ex != null) { end("chunk se nenacetl", sx, sz); return; }
                for (long c : ch) w.addPluginChunkTicket((int) (c >> 32), (int) c, pl);
                String no = null;
                for (long c : ch) { int cx = (int) (c >> 32), cz = (int) c;
                    if (w.getChunkAt(cx, cz).getInhabitedTime() > PLAYED) no = "zrusena, uz tam nekdo byl"; if (sv.life.isPlot(cx, cz)) no = "zrusena, je tam rezidence"; }
                int[] lv = new int[line.size()]; int cur = sy;
                if (no == null) for (int i = 0; i < lv.length; i++) { int g = ground(w, line.get(i)[0], line.get(i)[1])[0]; cur = Math.max(mouth, Math.min(cur, g - 1)); lv[i] = cur; if (g - cur > MAX_CUT) no = "zrusena, zarez by byl moc hluboky (" + (g - cur) + ")"; }
                Runnable free = () -> { for (long c : ch) w.removePluginChunkTicket((int) (c >> 32), (int) c, pl); };
                if (no != null) { free.run(); end(no, sx, sz); return; }
                carve(line, lv, 0, free);
            }));
        }
        void carve(List<int[]> line, int[] lv, int i0, Runnable free) {
            int end = Math.min(line.size(), i0 + 12);
            for (int i = i0; i < end; i++) {
                int x = line.get(i)[0], z = line.get(i)[1], y = lv[i]; double r = 1.3 + 1.5 * i / line.size();   // u pramene úzká, k moři širší
                int R = (int) Math.ceil(r) + 2;
                for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) { double d = Math.hypot(dx, dz); if (d > r + 2) continue;
                    int bx = x + dx, bz = z + dz; Block b = w.getBlockAt(bx, y, bz);
                    if (d <= r) {
                        int top = Math.max(y + 4, ground(w, bx, bz)[0]);
                        for (int yy = y + 1; yy <= Math.min(top + 1, y + MAX_CUT + 6); yy++) { Block a = w.getBlockAt(bx, yy, bz); if (!a.getType().isAir() && a.getType() != Material.WATER) a.setType(Material.AIR, false); }
                        b.setType(Material.WATER, false);
                        if (d <= r - 1) w.getBlockAt(bx, y - 1, bz).setType(Material.WATER, false);
                        Block bed = w.getBlockAt(bx, d <= r - 1 ? y - 2 : y - 1, bz); if (bed.getType() != Material.WATER) bed.setType(((bx * 31 + bz * 17) & 3) == 0 ? Material.SAND : Material.GRAVEL, false);
                    } else if (b.getType() != Material.WATER) {   // břeh: drží vodu v korytě a kopec se k ní svažuje
                        if (!b.getType().isSolid() || Tag.LEAVES.isTagged(b.getType())) b.setType(Material.GRASS_BLOCK, false);
                        for (int yy = y + 1 + (int) Math.ceil((d - r) * 2); yy <= y + MAX_CUT + 6; yy++) { Block a = w.getBlockAt(bx, yy, bz); if (a.getType().isAir()) continue; if (a.getType() != Material.WATER) a.setType(Material.AIR, false); }
                        Block t = w.getBlockAt(bx, y + (int) Math.ceil((d - r) * 2), bz); if (t.getType() == Material.DIRT || t.getType() == Material.STONE && y < 95) t.setType(Material.GRASS_BLOCK, false);
                    } }
            }
            // peřeje a vodopády: kde hladina klesne, voda se rozteče sama (vanilla fyzika)
            for (int i = Math.max(1, i0); i < end; i++) if (lv[i] < lv[i - 1]) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                Block b = w.getBlockAt(line.get(i - 1)[0] + dx, lv[i - 1], line.get(i - 1)[1] + dz); if (b.getType() == Material.WATER) { b.setType(Material.AIR, false); b.setType(Material.WATER, true); } }
            if (end < line.size()) { run(() -> carve(line, lv, end, free)); return; }
            free.run(); done.add(new int[]{sx, sz});
            try { java.nio.file.Files.writeString(file.toPath(), sx + "," + sz + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (java.io.IOException ex) { pl.getLogger().warning("rivers.txt: " + ex.getMessage()); }
            end((lv[lv.length - 1] > SEA ? "pritok, vlila se do vody ve vysce " + lv[lv.length - 1] + ", " : "hotova, ") + line.size() + " bloku, z vysky " + lv[0] + " do " + lv[lv.length - 1] + ", usti " + line.get(line.size() - 1)[0] + "," + line.get(line.size() - 1)[1], sx, sz);
        }
    }
    private static long key(int a, int b) { return ((long) a << 32) | (b & 0xffffffffL); }
    /** {výška země bez stromů a sněhu, 1 = na povrchu je voda} */
    private static int[] ground(World w, int x, int z) {
        for (int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES); y > 40; y--) { Material m = w.getBlockAt(x, y, z).getType();
            if (m == Material.WATER || m == Material.ICE) return new int[]{y, 1};
            if (!m.isSolid() || Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || m == Material.MUSHROOM_STEM || m == Material.BROWN_MUSHROOM_BLOCK || m == Material.RED_MUSHROOM_BLOCK) continue;
            return new int[]{y, 0}; }
        return new int[]{40, 0};
    }
}
