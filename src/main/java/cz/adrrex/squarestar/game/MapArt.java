package cz.adrrex.squarestar.game;

import cz.adrrex.squarestar.U;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;

import java.util.*;

import static org.bukkit.Material.*;

/**
 * Krajina a výzdoba kolem map miniher. Hra postaví herní část, tahle třída kolem ní přidá kaňon, hory nebo město,
 * pod ostrovy skalní věže (aby nevisely ve vzduchu), kolem arén tribuny. Nikdy nepřepisuje bloky, které položila hra.
 */
public final class MapArt {
    /** barvy a bloky jednoho světa */
    private static final class Pal {
        final Material[] ground, rock, plant, crystal; final Material peak, fluid, light, brick, brick2, pillar, seatA, seatB, glass; final boolean city;
        Pal(Material[] ground, Material[] rock, Material peak, Material fluid, Material light, Material brick, Material brick2, Material pillar, Material seatA, Material seatB, Material glass, Material[] plant, Material[] crystal, boolean city) {
            this.ground = ground; this.rock = rock; this.peak = peak; this.fluid = fluid; this.light = light; this.brick = brick; this.brick2 = brick2; this.pillar = pillar; this.seatA = seatA; this.seatB = seatB; this.glass = glass; this.plant = plant; this.crystal = crystal; this.city = city; }
    }
    private static Material[] m(Material... a) { return a; }
    private static final Pal MARS = new Pal(m(RED_TERRACOTTA, TERRACOTTA, RED_TERRACOTTA, ORANGE_TERRACOTTA), m(TERRACOTTA, TERRACOTTA, RED_TERRACOTTA, ORANGE_TERRACOTTA, ORANGE_TERRACOTTA, BROWN_TERRACOTTA, TERRACOTTA, RED_TERRACOTTA, WHITE_TERRACOTTA, ORANGE_TERRACOTTA, RED_TERRACOTTA), SMOOTH_RED_SANDSTONE, LAVA, SHROOMLIGHT, CUT_RED_SANDSTONE, SMOOTH_RED_SANDSTONE, CHISELED_RED_SANDSTONE, RED_NETHER_BRICKS, CUT_SANDSTONE, ORANGE_STAINED_GLASS, m(DEAD_BUSH), m(ORANGE_STAINED_GLASS, HONEYCOMB_BLOCK), false);
    private static final Pal MOON = new Pal(m(LIGHT_GRAY_TERRACOTTA, SMOOTH_STONE, ANDESITE, STONE), m(STONE, ANDESITE, TUFF, STONE, COBBLED_DEEPSLATE, TUFF), SMOOTH_STONE, SMOOTH_BASALT, SEA_LANTERN, STONE_BRICKS, POLISHED_ANDESITE, CHISELED_STONE_BRICKS, LIGHT_GRAY_CONCRETE, CYAN_TERRACOTTA, LIGHT_BLUE_STAINED_GLASS, m(), m(LIGHT_BLUE_STAINED_GLASS, DIAMOND_BLOCK), false);
    private static final Pal ICE = new Pal(m(SNOW_BLOCK, SNOW_BLOCK, SNOW_BLOCK, PACKED_ICE), m(PACKED_ICE, CALCITE, PACKED_ICE, BLUE_ICE, STONE, CALCITE, PACKED_ICE), SNOW_BLOCK, BLUE_ICE, SEA_LANTERN, POLISHED_DIORITE, SNOW_BLOCK, QUARTZ_PILLAR, LIGHT_BLUE_CONCRETE, WHITE_CONCRETE, LIGHT_BLUE_STAINED_GLASS, m(), m(BLUE_ICE, PACKED_ICE, LIGHT_BLUE_STAINED_GLASS), false);
    private static final Pal LAVA_ = new Pal(m(BLACKSTONE, BASALT, SMOOTH_BASALT, BLACKSTONE), m(BLACKSTONE, SMOOTH_BASALT, BASALT, BLACKSTONE, DEEPSLATE, MAGMA_BLOCK), SMOOTH_BASALT, LAVA, SHROOMLIGHT, POLISHED_BLACKSTONE_BRICKS, NETHER_BRICKS, CHISELED_POLISHED_BLACKSTONE, RED_NETHER_BRICKS, POLISHED_BLACKSTONE, RED_STAINED_GLASS, m(CRIMSON_ROOTS), m(MAGMA_BLOCK, OBSIDIAN), false);
    private static final Pal CRYSTAL = new Pal(m(PURPLE_TERRACOTTA, CALCITE, PURPLE_TERRACOTTA, SMOOTH_BASALT), m(CALCITE, SMOOTH_BASALT, PURPLE_TERRACOTTA, AMETHYST_BLOCK, SMOOTH_BASALT, MAGENTA_TERRACOTTA), CALCITE, CRYING_OBSIDIAN, PEARLESCENT_FROGLIGHT, PURPUR_BLOCK, CALCITE, PURPUR_PILLAR, MAGENTA_TERRACOTTA, PURPLE_CONCRETE, MAGENTA_STAINED_GLASS, m(AMETHYST_CLUSTER), m(AMETHYST_BLOCK, AMETHYST_BLOCK, PURPLE_STAINED_GLASS), false);
    private static final Pal GREEN = new Pal(m(GRASS_BLOCK, GRASS_BLOCK, MOSS_BLOCK, GRASS_BLOCK), m(STONE, MOSSY_COBBLESTONE, STONE, ANDESITE, COBBLESTONE, STONE), MOSS_BLOCK, WATER, OCHRE_FROGLIGHT, MOSSY_STONE_BRICKS, STONE_BRICKS, CHISELED_STONE_BRICKS, OAK_PLANKS, SPRUCE_PLANKS, GREEN_STAINED_GLASS, m(SHORT_GRASS, FERN, SHORT_GRASS, POPPY, CORNFLOWER, OXEYE_DAISY), m(MOSSY_COBBLESTONE), false);
    private static final Pal GOLD = new Pal(m(SMOOTH_SANDSTONE, SANDSTONE, YELLOW_TERRACOTTA, SMOOTH_SANDSTONE), m(SANDSTONE, CUT_SANDSTONE, YELLOW_TERRACOTTA, SANDSTONE, ORANGE_TERRACOTTA, SMOOTH_SANDSTONE), GOLD_BLOCK, LAVA, OCHRE_FROGLIGHT, CUT_SANDSTONE, SMOOTH_SANDSTONE, CHISELED_SANDSTONE, YELLOW_CONCRETE, WHITE_CONCRETE, YELLOW_STAINED_GLASS, m(DEAD_BUSH), m(GOLD_BLOCK, YELLOW_STAINED_GLASS), false);
    private static final Pal NEON = new Pal(m(BLACK_CONCRETE, GRAY_CONCRETE, BLACK_CONCRETE, BLACK_CONCRETE), m(POLISHED_BLACKSTONE, BLACK_CONCRETE, GRAY_CONCRETE), BLACK_CONCRETE, BLACK_CONCRETE, SEA_LANTERN, POLISHED_BLACKSTONE_BRICKS, BLACK_CONCRETE, CYAN_CONCRETE, MAGENTA_CONCRETE, CYAN_CONCRETE, CYAN_STAINED_GLASS, m(), m(MAGENTA_STAINED_GLASS, CYAN_STAINED_GLASS), true);

    private static Pal pal(String n, GameType t) {
        String s = n.toLowerCase(Locale.ROOT);
        if (s.contains("neon") || s.contains("orbit")) return NEON;
        if (s.contains("led") || s.contains("sněž") || s.contains("prsten")) return ICE;
        if (s.contains("láv") || s.contains("sope") || s.contains("obsid") || s.contains("temn") || s.contains("diamantov")) return LAVA_;
        if (s.contains("kryst") || s.contains("křišť") || s.contains("hvězd") || s.contains("čtver")) return CRYSTAL;
        if (s.contains("zelen") || s.contains("sklen") || s.contains("lesn") || s.contains("rudn")) return GREEN;
        if (s.contains("zlat") || s.contains("píseč") || s.contains("kříž")) return GOLD;
        if (s.contains("měsí") || s.contains("tycho") || s.contains("základna") || s.contains("labor") || s.contains("diamant") || s.contains("lo")) return t == GameType.PVP || t == GameType.PVP1V1 || t == GameType.PVP5V5 || t == GameType.PVP10V10 ? MARS : MOON;
        return MARS;
    }

    // ---------------- stav jedné stavby ----------------
    private final U.BlockQueue.Builder b; private final int ox, oy, oz; private final Pal p; private final long seed; private final Random r;
    private final Set<Long> own = new HashSet<>();            // bloky hry – na ty se nesahá
    private int E; private float[] dist; private boolean[] occ;
    private MapArt(Game g, U.BlockQueue.Builder b, Pal p) { this.b = b; ox = g.ox; oy = g.oy; oz = g.oz; this.p = p; r = new Random(); seed = r.nextInt(1 << 20); for (Object[] e : b.entries()) own.add(U.pack((int) e[0], (int) e[1], (int) e[2])); }

    static void apply(Game g, U.BlockQueue.Builder b, String name) {
        try {
            b.remap = null; MapArt a = new MapArt(g, b, pal(name, g.type));
            int v = g.voidY() - g.oy;
            switch (g.type) {
                case SKYWARS -> { a.scan(34); a.under(1.5f); a.plants(0.16f); a.land(15, v - 6, 6, 16); }
                case BEDWARS, EGGWARS -> { a.scan(36); a.under(1.25f); a.plants(0.10f); a.land(17, v - 7, 5, 15); }
                case LUCKYTOWER -> { a.scan(38); a.needles(v - 6); a.land(13, v - 6, 4, 14); }
                case ANNIRUN, BRIDGE -> { a.scan(36); a.under(1.1f); a.keeps(g.type == GameType.BRIDGE ? 26 : 0); a.land(12, v - 12, 5, 14); }
                case SPLEEF, TNTRUN -> { a.scan(40); a.shaft(21, v - 6, 1); a.stands(22, 2, 6, 6, -5); a.scan(26); a.land(1, -5, 3, 13); }
                case SUMO -> { a.scan(40); a.pedestal(7, v - 8); a.shaft(15, v - 8, -2); a.stands(16, -1, 6, 5, -8); a.scan(26); a.land(1, -8, 0, 12); }
                case DUELS -> { if (g instanceof cz.adrrex.squarestar.game.games.Duels d && d.plate()) { a.scan(40); a.pedestal(6, v - 8); a.shaft(14, v - 8, -2); a.stands(15, -1, 6, 6, -8); a.scan(26); a.land(1, -8, 0, 12); } else { a.stands(20, 6, 6, 7, -5); a.scan(26); a.land(1, -5, 2, 13); } }
                case PVP, PVP1V1, PVP5V5, PVP10V10 -> { if (g.map == 1) { a.scan(34); a.spikes(); a.land(0, 6, 10, 18); }
                    else { a.arena(g.map == 2); a.stands(27, 8, 7, g.map == 2 ? 6 : 8, -3); a.scan(28); a.land(1, -3, 1, 14); } }
                case ZOMBIES -> { a.base(); a.scan(34); a.land(1, 0, 3, 15); }
                case MURDER, HIDESEEK -> { a.scan(26); a.land(1, -1, 2, 12); }
                case ONLYUP -> { a.scan(40); a.land(16, v - 8, v + 26, 22); }
                case ROVER -> a.valley(g);
                case PARKOUR -> { if (g.artPath != null) { a.path(g.artPath, 38); a.land(15, v - 5, v + 22, 16); } }
                case SKI -> { if (g.artPath != null) a.slope(g.artPath); }
                default -> {}
            }
        } catch (RuntimeException ex) { g.pl.getLogger().warning("Výzdoba mapy " + name + ": " + ex); ex.printStackTrace(); }
    }

    // ---------------- pomůcky ----------------
    private void put(int x, int y, int z, Material m) { int X = ox + x, Y = oy + y, Z = oz + z; if (!own.contains(U.pack(X, Y, Z))) b.set(X, Y, Z, m); }
    private void put(int x, int y, int z, BlockData d) { int X = ox + x, Y = oy + y, Z = oz + z; if (!own.contains(U.pack(X, Y, Z))) b.set(X, Y, Z, d); }
    private static float hash(int x, int z, long s) { long n = x * 374761393L + z * 668265263L + s * 1274126177L; n = (n ^ (n >>> 13)) * 1274126177L; return ((n ^ (n >>> 16)) & 0xffff) / 65535f; }
    private float noise(float x, float z, int s) { int xi = (int) Math.floor(x), zi = (int) Math.floor(z); float fx = x - xi, fz = z - zi; fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz); long q = seed + s;
        float a = hash(xi, zi, q), c = hash(xi + 1, zi, q), d = hash(xi, zi + 1, q), e = hash(xi + 1, zi + 1, q); return (a + (c - a) * fx) * (1 - fz) + (d + (e - d) * fx) * fz; }
    private static float smooth(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    private static Material pick(Material[] a, float h) { return a[Math.min(a.length - 1, (int) (h * a.length))]; }
    /** skála ve vrstvách jako v opravdovém kaňonu */
    private Material rock(int x, int y, int z) { if (p == MARS || p == GOLD || p == NEON) return p.rock[Math.floorMod((int) Math.floor(y + noise(x * .06f, z * .06f, 5) * 5), p.rock.length)];
        return pick(p.rock, hash(x + y * 31, z - y * 17, seed) * .5f + noise(x * .16f + y * .1f, z * .16f, 6) * .5f); }

    /** mřížka obsazených sloupců a vzdálenost k nejbližšímu */
    private void path(List<double[]> pts, int pad) { int e = 8; for (double[] q : pts) e = (int) Math.max(e, Math.max(Math.abs(q[0]), Math.abs(q[1]))); E = Math.min(300, e + pad); int n = 2 * E + 1; occ = new boolean[n * n]; dist = new float[n * n]; Arrays.fill(dist, 1e6f); dist[E * n + E] = 0;
        double[] pr = null; for (double[] q : pts) { if (pr != null) for (int k = 0; k <= 8; k++) { int x = (int) Math.round(pr[0] + (q[0] - pr[0]) * k / 8) + E, z = (int) Math.round(pr[1] + (q[1] - pr[1]) * k / 8) + E; if (x >= 0 && z >= 0 && x < n && z < n) dist[x * n + z] = 0; } pr = q; } spread(n); }
    private void scan(int pad) {
        int e = 8; for (Object[] q : b.entries()) e = Math.max(e, Math.max(Math.abs((int) q[0] - ox), Math.abs((int) q[2] - oz)));
        E = Math.min(150, e + pad); int n = 2 * E + 1; occ = new boolean[n * n]; dist = new float[n * n]; Arrays.fill(dist, 1e6f);
        for (Object[] q : b.entries()) { int x = (int) q[0] - ox + E, z = (int) q[2] - oz + E; if (x >= 0 && z >= 0 && x < n && z < n) { occ[x * n + z] = true; dist[x * n + z] = 0; } }
        spread(n);
    }
    private void spread(int n) {
        float d2 = 1.41f;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) { int i = x * n + z; float d = dist[i]; if (x > 0) { d = Math.min(d, dist[i - n] + 1); if (z > 0) d = Math.min(d, dist[i - n - 1] + d2); if (z < n - 1) d = Math.min(d, dist[i - n + 1] + d2); } if (z > 0) d = Math.min(d, dist[i - 1] + 1); dist[i] = d; }
        for (int x = n - 1; x >= 0; x--) for (int z = n - 1; z >= 0; z--) { int i = x * n + z; float d = dist[i]; if (x < n - 1) { d = Math.min(d, dist[i + n] + 1); if (z > 0) d = Math.min(d, dist[i + n - 1] + d2); if (z < n - 1) d = Math.min(d, dist[i + n + 1] + d2); } if (z < n - 1) d = Math.min(d, dist[i + 1] + 1); dist[i] = d; }
    }
    private float D(int x, int z) { return Math.abs(x) > E || Math.abs(z) > E ? E : dist[(x + E) * (2 * E + 1) + z + E]; }

    // ---------------- krajina ----------------
    /** gap = šířka propasti kolem mapy, floor/rim = výška dna a okraje, hill = výška hor */
    private void land(int gap, int floor, int rim, int hill) {
        int n = 2 * E + 1; int[] h = new int[n * n]; int none = -9999; float end = 0;
        for (int x = -E; x <= E; x++) end = Math.max(end, Math.min(D(x, -E), D(x, E)));
        int width = E; { int minD = Integer.MAX_VALUE; for (int x = -E; x <= E; x++) { minD = Math.min(minD, (int) Math.min(D(x, -E), D(x, E))); minD = Math.min(minD, (int) Math.min(D(-E, x), D(E, x))); } width = minD; }   // kam až krajina sahá
        for (int x = -E; x <= E; x++) for (int z = -E; z <= E; z++) { int i = (x + E) * n + z + E; float d = D(x, z); h[i] = none;
            if (d > width - 2 - 5 * noise(x * .11f, z * .11f, 1)) continue;
            float w = d + (noise(x * .09f, z * .09f, 2) - .5f) * (gap > 4 ? 7 : 1.5f), y;
            float ridge = 1 - Math.abs(2 * noise(x * .045f, z * .045f, 3) - 1), small = noise(x * .17f, z * .17f, 4);
            if (gap > 4) { float c = smooth((w - gap) / 5f), c2 = smooth((w - gap - 6) / 5f); y = floor + small * 2.4f + (rim - floor) * (c * .55f + c2 * .45f) + (p.city ? 0 : smooth((w - gap - 5) / 13f) * (ridge * ridge * hill + small * 3)); }
            else { if (occ[i]) continue; y = floor + (rim - floor) * smooth(d / 9f) + (p.city ? 0 : smooth((d - 3) / 16f) * (ridge * ridge * hill + small * 3)); }
            h[i] = Math.round(y); }
        for (int x = -E; x <= E; x++) for (int z = -E; z <= E; z++) { int i = (x + E) * n + z + E; if (h[i] == none) continue; int lo = h[i];
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int X = x + q[0], Z = z + q[1]; if (Math.abs(X) > E || Math.abs(Z) > E) continue; int k = h[(X + E) * n + Z + E]; lo = Math.min(lo, k == none ? h[i] - 5 : k + 1); }
            float d = D(x, z); boolean deep = gap > 4 && h[i] <= floor + 2;
            for (int y = lo; y < h[i]; y++) put(x, y, z, rock(x, y, z));
            if (deep && noise(x * .08f, z * .08f, 7) > .52f) { put(x, h[i], z, p.fluid); if (p.fluid == LAVA || p.fluid == WATER) { put(x, h[i] - 1, z, p.rock[0]); // koryto, ať nic neteče
                    for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int X = x + q[0], Z = z + q[1]; if (Math.abs(X) <= E && Math.abs(Z) <= E && h[(X + E) * n + Z + E] != none && h[(X + E) * n + Z + E] < h[i]) put(X, h[i], Z, p.rock[1]); } } continue; }
            boolean steep = h[i] - lo >= 3; Material top = h[i] > rim + hill * .62f ? p.peak : steep ? rock(x, h[i], z) : pick(p.ground, noise(x * .13f, z * .13f, 8) * .7f + hash(x, z, seed) * .3f);
            if (p.city) { top = Math.floorMod(x, 9) == 0 || Math.floorMod(z, 9) == 0 ? (Math.floorMod(x + z, 2) == 0 ? CYAN_CONCRETE : MAGENTA_CONCRETE) : top; if (Math.floorMod(x, 9) == 0 && Math.floorMod(z, 9) == 0) top = SEA_LANTERN; }
            put(x, h[i], z, top);
            if (!steep && !deep && p.plant.length > 0 && p != CRYSTAL && hash(x, z, seed + 9) < .09f && (p != GREEN || top == GRASS_BLOCK || top == MOSS_BLOCK) && top != p.peak) put(x, h[i] + 1, z, pick(p.plant, hash(x, z, seed + 10)));
        }
        // věci v krajině: krystaly, stromy, kameny, ve městě mrakodrapy
        int tries = p.city ? 60 : 34; List<int[]> done = new ArrayList<>();
        for (int k = 0; k < tries * 6 && done.size() < tries; k++) { int x = r.nextInt(2 * E - 8) - E + 4, z = r.nextInt(2 * E - 8) - E + 4, i = (x + E) * n + z + E; float d = D(x, z);
            if (h[i] == none || d < (gap > 4 ? gap + 7 : p.city ? 9 : 5) || d > width - 6) continue; boolean near = false; for (int[] q : done) if (Math.hypot(q[0] - x, q[1] - z) < (p.city ? 11 : 7)) near = true; if (near) continue;
            done.add(new int[]{x, z}); int y = h[i] + 1;
            if (p.city) tower(x, y, z, 3 + r.nextInt(2), 10 + (int) (d * .5f) + r.nextInt(18));
            else if (p == GREEN) tree(x, y, z); else if (p == CRYSTAL || p == ICE) crystal(x, y - 1, z, 4 + r.nextInt(8)); else if (p == LAVA_) spike(x, y - 1, z, 4 + r.nextInt(6)); else if (k % 3 == 0) crystal(x, y - 1, z, 3 + r.nextInt(4)); else boulder(x, y, z, 1 + r.nextInt(2));
        }
    }
    private void boulder(int x, int y, int z, int R) { for (int a = -R; a <= R; a++) for (int c = -1; c <= R; c++) for (int e = -R; e <= R; e++) if (a * a + c * c + e * e <= R * R + 1 + r.nextInt(2)) put(x + a, y + c, z + e, pick(p.rock, r.nextFloat())); }
    private void crystal(int x, int y, int z, int H) { for (int k = 0; k < 3; k++) { double a = r.nextDouble() * 6.28, t = k == 0 ? .12 : .5; int L = k == 0 ? H : H / 2 + 1; for (int i = 0; i <= L; i++) { double R = (k == 0 ? 1.5 : 1) * (1 - i / (double) (L + 1)); for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) if (Math.hypot(u, v) <= R)
        put(x + u + (int) Math.round(Math.cos(a) * i * t), y + i, z + v + (int) Math.round(Math.sin(a) * i * t), pick(p.crystal, r.nextFloat())); } } }
    private void spike(int x, int y, int z, int H) { for (int i = 0; i <= H; i++) { double R = 1.8 * (1 - i / (double) (H + 1)); for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) if (Math.hypot(u, v) <= R) put(x + u, y + i, z + v, i == H ? MAGMA_BLOCK : pick(p.rock, r.nextFloat())); } }
    private void tree(int x, int y, int z) { int H = 4 + r.nextInt(4); boolean spr = r.nextBoolean(); BlockData leaf = (spr ? SPRUCE_LEAVES : OAK_LEAVES).createBlockData("[persistent=true]");
        if (spr) for (int i = 2; i <= H + 2; i++) { double R = (H + 3 - i) * .55 * (i % 2 == 0 ? 1.15 : .75); for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) if (Math.hypot(u, v) <= R) put(x + u, y + i, z + v, leaf); }
        else for (int u = -3; u <= 3; u++) for (int c = -2; c <= 2; c++) for (int v = -3; v <= 3; v++) if (u * u + c * c * 1.7 + v * v <= 8 + r.nextInt(2)) put(x + u, y + H + c, z + v, leaf);
        for (int i = 0; i < H; i++) put(x, y + i, z, spr ? SPRUCE_LOG : OAK_LOG); if (spr) put(x, y + H + 2, z, leaf); }
    /** neonový mrakodrap */
    private void tower(int x, int y, int z, int R, int H) {
        Material neon = r.nextBoolean() ? CYAN_CONCRETE : MAGENTA_CONCRETE, win = r.nextBoolean() ? LIGHT_BLUE_STAINED_GLASS : YELLOW_CONCRETE, body = pick(m(BLACK_CONCRETE, GRAY_CONCRETE, POLISHED_BLACKSTONE), r.nextFloat()); int cut = H * 2 / 3; boolean step = r.nextBoolean();
        for (int c = -4; c <= H; c++) { int q = step && c > cut ? R - 1 : R; for (int u = -q; u <= q; u++) for (int v = -q; v <= q; v++) { boolean ed = Math.abs(u) == q || Math.abs(v) == q; if (!ed && c != H && c != cut) continue; boolean cor = Math.abs(u) == q && Math.abs(v) == q;
            put(x + u, y + c, z + v, cor ? neon : c == H || c == cut && step ? body : c > 0 && c % 4 != 0 && (u + v + 20) % 2 == 0 && hash(x + u + c * 7, z + v, seed) > .35f ? win : body); } }
        for (int c = 1; c <= 3 + H / 8; c++) put(x, y + H + c, z, c == 3 + H / 8 ? REDSTONE_BLOCK : IRON_BARS);
    }

    // ---------------- pod mapou ----------------
    /** létající ostrovy: spodek se zužuje do špičky a visí z něj kameny, hrací plocha se nemění */
    private void under(float k) {
        int n = 2 * E + 1; int[] low = new int[n * n]; Arrays.fill(low, 999);
        for (Object[] q : b.entries()) { int x = (int) q[0] - ox + E, z = (int) q[2] - oz + E, y = (int) q[1] - oy; if (y < 6 && x >= 0 && z >= 0 && x < n && z < n) low[x * n + z] = Math.min(low[x * n + z], y); }
        int[] in = new int[n * n]; Deque<Integer> f = new ArrayDeque<>();
        for (int i = 0; i < n * n; i++) { if (low[i] == 999) continue; for (int c : new int[]{i - n, i + n, i - 1, i + 1}) if (c < 0 || c >= n * n || low[c] == 999) { in[i] = 1; f.add(i); break; } }
        while (!f.isEmpty()) { int i = f.poll(); for (int c : new int[]{i - n, i + n, i - 1, i + 1}) if (c >= 0 && c < n * n && low[c] != 999 && in[c] == 0) { in[c] = in[i] + 1; f.add(c); } }
        for (int i = 0; i < n * n; i++) { if (low[i] == 999 || in[i] < 2 || low[i] > 3) continue; int x = i / n - E, z = i % n - E; float d = in[i] - 1; int len = Math.round(d * k * (.55f + .9f * noise(x * .33f, z * .33f, 11)) + (hash(x, z, seed + 5) < .12f ? 2 : 0)); len = Math.min(len, 13);
            for (int c = 1; c <= len; c++) put(x, low[i] - c, z, c == len && hash(x, z, seed + 6) < .05f ? p.light : rock(x, low[i] - c, z)); }
    }
    /** jednotlivé sloupy (Šťastná věž) dostanou dole širší patu */
    private void needles(int floor) { int n = 2 * E + 1; Set<Long> done = new HashSet<>();
        for (Object[] q : new ArrayList<>(b.entries())) { int x = (int) q[0] - ox, z = (int) q[2] - oz, y = (int) q[1] - oy; if (y != -5 || !done.add(U.pack(x, 0, z))) continue;
            for (int c = floor; c <= -8; c++) { double R = c < floor + 5 ? 3.4 - (c - floor) * .3 : 1.5 * (1 - (c - floor) / 32.0) + .25; for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) if (Math.hypot(u, v) <= R + noise(x + u + c * .3f, z + v, 12) * .5) put(x + u, c, z + v, rock(x + u, c, z + v)); }
            put(x + 1, -9, z, p.light); put(x - 1, -9, z, p.light); put(x, -9, z + 1, p.light); put(x, -9, z - 1, p.light); } }
    /** drobné rostliny / krystaly na ostrovech (nemají kolizi, nikoho nezablokují) */
    private void plants(float ch) { if (p.plant.length == 0) return; for (Object[] q : new ArrayList<>(b.entries())) { int x = (int) q[0], y = (int) q[1], z = (int) q[2]; if (!((BlockData) q[3]).getMaterial().isOccluding() || y < oy - 6 || y > oy + 3 || own.contains(U.pack(x, y + 1, z)) || r.nextFloat() > ch) continue; Material on = ((BlockData) q[3]).getMaterial();
        String nm = on.name(); if (nm.contains("CONCRETE") || nm.contains("WOOL") || nm.endsWith("_BLOCK") && !nm.equals("MOSS_BLOCK") && !nm.equals("GRASS_BLOCK") && !nm.equals("SNOW_BLOCK") && !nm.equals("AMETHYST_BLOCK") || nm.contains("LANTERN")) continue;
        boolean chest = false; for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) for (int c = 0; c <= 2; c++) if (own.contains(U.pack(x + u, y + 1 + c, z + v))) chest = true; if (chest) continue; b.set(x, y + 1, z, pick(p.plant, r.nextFloat())); } }

    // ---------------- arény ----------------
    /** tribuny: kruh od poloměru R, první řada ve výšce y0, rows řad po 2 blocích, vnější fasáda s oblouky */
    private void stands(int R, int y0, int rows, int crowd, int ground) {
        int out = R + rows * 2 + 1, topY = y0 + rows + 5, base = ground + 1; int arc = Math.max(12, (int) Math.round(out * 2 * Math.PI / 7));
        BlockData[] golem = new BlockData[4];
        for (int x = -out - 2; x <= out + 2; x++) for (int z = -out - 2; z <= out + 2; z++) { double d = Math.hypot(x, z); if (d < R - .5 || d > out + 1.5) continue; double an = Math.atan2(z, x); int sec = (int) Math.floor((an + Math.PI) / (2 * Math.PI) * 24); double f = ((an + Math.PI) / (2 * Math.PI) * 24) % 1;
            boolean aisle = Math.min(f, 1 - f) * 2 * Math.PI * d / 24 < 1.0;
            put(x, ground, z, p.brick2); put(x, ground - 1, z, p.brick);
            if (d < out - .5) { int row = (int) ((d - R + .5) / 2), y = y0 + row; boolean front = ((d - R + .5) % 2) < 1;
                for (int c = Math.min(base, y - 1); c < y; c++) if (c >= y - 2 || d < R + .5) put(x, c, z, p.brick);
                put(x, y, z, aisle ? p.brick2 : front ? p.brick : (sec % 2 == 0 ? p.seatA : p.seatB));
                if (d < R + .5) { put(x, y + 1, z, p.brick2); if (aisle) put(x, y + 1, z, p.light); }
                else if (!front && !aisle && r.nextInt(100) < crowd * 3) put(x, y + 1, z, fan(-an)); }
            else { double u = ((an + Math.PI) / (2 * Math.PI) * arc) % 1, k = Math.abs(u - .5) * 2; boolean col = k > .72;
                if (d > out + .5 && !col) continue;                                                        // sloupy vystupují ven
                for (int c = base - 1; c <= topY; c++) { int hh = c - base; boolean band = hh == 7 || c == topY || c == topY - 5 && topY - 5 > base + 8; int lv = hh < 7 ? hh : hh - 8; double open = lv < 4 ? .62 : lv == 4 ? .5 : lv == 5 ? .25 : 0;
                    if (!band && !col && k < open && lv >= 0) { if (hh >= 7 && d <= out + .5 && (lv == 0)) put(x, c, z, p.brick); continue; }
                    put(x, c, z, band ? p.brick2 : col ? (c == topY - 1 || lv == 5 ? p.light : p.pillar) : p.brick); }
                if (col && d > out + .5) { put(x, topY + 1, z, p.brick2); if (k > .9) { put(x, topY + 2, z, p.brick2); put(x, topY + 3, z, p.light); } } }
        }
        // vlajky nad tribunou
        for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; int x = (int) Math.round(Math.cos(a) * out), z = (int) Math.round(Math.sin(a) * out); for (int c = 1; c <= 6; c++) put(x, topY + c, z, c == 6 ? p.light : p.brick2 == SNOW_BLOCK ? QUARTZ_PILLAR : IRON_BARS); int sx = Math.abs(Math.sin(a)) > .7 ? 1 : 0, sz = 1 - sx; Material fl = i % 2 == 0 ? p.seatA : p.seatB; for (int q = 1; q <= 3; q++) for (int c = 4; c <= 5; c++) if (q < 3 || c == 5) put(x + sx * q, topY + c, z + sz * q, fl); }
    }
    /** divák: sedící měděný robůtek otočený do arény */
    private BlockData fan(double an) { Material[] g = {WAXED_COPPER_GOLEM_STATUE, WAXED_EXPOSED_COPPER_GOLEM_STATUE, WAXED_WEATHERED_COPPER_GOLEM_STATUE, WAXED_OXIDIZED_COPPER_GOLEM_STATUE}; an = -an; BlockFace f = Math.abs(Math.cos(an)) > Math.abs(Math.sin(an)) ? (Math.cos(an) > 0 ? BlockFace.WEST : BlockFace.EAST) : (Math.sin(an) > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
        String pose = r.nextInt(4) == 0 ? "star" : r.nextInt(3) == 0 ? "standing" : "sitting"; BlockData d = g[r.nextInt(4)].createBlockData("[copper_golem_pose=" + pose + "]"); if (d instanceof Directional q) q.setFacing(f); return d; }
    /** šachta: kruhová stěna od dna nahoru s pilíři a světly, dole láva/led */
    private void shaft(int R, int floor, int top) {
        for (int x = -R - 2; x <= R + 2; x++) for (int z = -R - 2; z <= R + 2; z++) { double d = Math.hypot(x, z); if (d > R + 1.5) continue; double an = (Math.atan2(z, x) + Math.PI) / (2 * Math.PI) * 16; double k = Math.abs(an % 1 - .5) * 2;
            if (d <= R + .5) { put(x, floor - 1, z, p.rock[0]); put(x, floor, z, d > R - 2 ? rock(x, floor, z) : noise(x * .2f, z * .2f, 20) > .35f ? p.fluid : pick(p.rock, hash(x, z, seed))); }
            if (d > R - .5) for (int y = floor; y <= top; y++) { boolean rib = k > .8; if (d > R + .5 && !rib) { put(x, y, z, rock(x, y, z)); continue; } if (d <= R + .5) put(x, y, z, rib ? (Math.floorMod(y, 10) == 0 ? p.light : p.pillar) : Math.floorMod(y, 10) == 0 ? p.brick2 : Math.floorMod(y, 10) == 5 && k < .3 ? p.light : hash(x * 3 + y, z * 5 - y, seed) < .25f ? p.brick : rock(x, y, z)); } }
        // římsa mezi stěnou a tribunou
        for (int x = -R - 3; x <= R + 3; x++) for (int z = -R - 3; z <= R + 3; z++) { double d = Math.hypot(x, z); if (d > R - .5 && d < R + 1.6) put(x, top, z, p.brick2); }
    }
    private void pedestal(int R, int floor) { for (int y = -2; y >= floor; y--) { double t = (-2 - y) / (double) (-2 - floor), q = t < .15 ? R - .5 - t * 14 : t > .8 ? 3 + (t - .8) * 14 : 3.4; for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z); if (d > q + .3 || d < q - 1.6) continue; put(x, y, z, t < .15 ? p.brick : (Math.floorMod((int) Math.round((Math.atan2(z, x) + Math.PI) * 4 / Math.PI), 2) == 0 && t <= .8) ? p.pillar : Math.floorMod(y, 5) == 0 ? p.light : p.brick2); } } }
    /** dlažba mezi čtvercovou arénou a kruhovou tribunou */
    private void plaza(int R, int sq) { for (int x = -R - 1; x <= R + 1; x++) for (int z = -R - 1; z <= R + 1; z++) { double d = Math.hypot(x, z); if (d > R + 1.5 || Math.max(Math.abs(x), Math.abs(z)) <= sq) continue; put(x, 0, z, (int) d % 4 == 0 ? p.light : (x + z & 1) == 0 ? p.brick : p.brick2); put(x, -1, z, p.brick); put(x, -2, z, p.brick); } }
    private void towers(int q) { for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) for (int y = 1; y <= 11; y++) for (int u = 0; u <= 1; u++) for (int v = 0; v <= 1; v++) put(sx * (q + 1 - u), y, sz * (q + 1 - v), y == 8 ? p.light : y > 8 && (u == 1 || v == 1) && !(u == 0 || v == 0) ? AIR : y >= 10 && u + v > 0 ? AIR : p.pillar); }
    /** koloseum zevnitř: brány, polosloupy a pochodně na stěně, hlavice sloupů, ozdobná podlaha zůstává */
    private void arena(boolean neon) { int R = 24;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z); if (d < R - 1.4 || d > R - .5) continue; double a = (Math.atan2(z, x) + Math.PI) / (2 * Math.PI) * 24, k = Math.abs(a % 1 - .5) * 2; if (k > .72) for (int y = 1; y <= 8; y++) put(x, y, z, y == 5 ? p.light : y == 8 || y == 1 ? p.brick2 : p.pillar); else if (k < .5) { put(x, 8, z, neon ? p.glass : (int) a % 2 == 0 ? p.seatA : p.seatB); if (k < .3) put(x, 7, z, neon ? p.glass : (int) a % 2 == 0 ? p.seatA : p.seatB); } }
        for (int[] g : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int s = -3; s <= 3; s++) for (int y = 1; y <= 7; y++) { int x = g[0] != 0 ? g[0] * (R - 1) : s, z = g[1] != 0 ? g[1] * (R - 1) : s; boolean open = Math.abs(s) <= 1 && y <= 5 || Math.abs(s) == 0 && y <= 6; put(x, y, z, open ? IRON_BARS : y == 7 ? p.light : p.brick2); }
        if (!neon) for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; int cx = (int) Math.round(Math.cos(a) * 13), cz = (int) Math.round(Math.sin(a) * 13); for (int u = -1; u <= 2; u++) for (int v = -1; v <= 2; v++) { boolean cor = (u == -1 || u == 2) && (v == -1 || v == 2); if (!cor) put(cx + u, 7, cz + v, p.brick2); if (u >= 0 && u <= 1 && v >= 0 && v <= 1) put(cx + u, 8, cz + v, p.light); } } }
    /** kráter: ostny ze země jako kryt (mimo místa, kde se hráči objevují) */
    private void spikes() { for (int i = 0; i < 7; i++) { double a = i * 2 * Math.PI / 7 + .3; int x = (int) Math.round(Math.cos(a) * 10), z = (int) Math.round(Math.sin(a) * 10); if (p == LAVA_) spike(x, 0, z, 5 + r.nextInt(3)); else crystal(x, 0, z, 5 + r.nextInt(3)); } }
    /** hradní věže a brány za týmovými ostrovy (Bridge / AnniRun) */
    private void keeps(int IX) { int cx = IX == 0 ? 0 : IX; if (IX == 0) for (Object[] q : b.entries()) cx = Math.max(cx, (int) q[0] - ox); else cx = IX + 8;
        for (int s = -1; s <= 1; s += 2) { Material c = s < 0 ? RED_CONCRETE : BLUE_CONCRETE, gl = s < 0 ? RED_STAINED_GLASS : BLUE_STAINED_GLASS;
            for (int z0 : new int[]{-9, 9}) for (int y = -3; y <= 15; y++) for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) { double d = Math.hypot(u, v); if (d > 2.4) continue; int x = s * (cx + 1) + u, z = z0 + (z0 > 0 ? 1 : -1) + v; if (y >= 12) { if (d <= (16 - y) * .62) put(x, y, z, y % 2 == 0 ? c : p.brick2); } else if (d > 1.4 || y == 11) put(x, y, z, y == 11 || y == 5 ? p.brick2 : y == 8 && (u == 0 || v == 0) ? gl : (u + v + 8) % 4 == 0 ? p.pillar : p.brick); else if (y == 8) put(x, y, z, p.light); } } }
    /** základna Zombíků: zdi podél nástupních ramp, strážní věže s reflektory */
    private void base() { int R = 22; scan(8); List<int[]> w = new ArrayList<>(); for (int x = -E; x <= E; x++) for (int z = -E; z <= E; z++) { double d = Math.hypot(x, z); if (D(x, z) > 0 && D(x, z) < 1.5f) w.add(new int[]{x, z, d < R + 2 ? 0 : 1}); }
        for (int[] q : w) { boolean post = Math.floorMod(q[0] + q[1], 4) == 0; for (int y = -1; y <= (q[2] == 0 ? 5 : 4); y++) put(q[0], y, q[1], y == 4 && post ? p.light : post ? p.pillar : y == 2 ? p.glass : p.brick); if (q[2] == 1 && post) put(q[0], 5, q[1], p.brick2); }
        for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4 + Math.PI / 8; int cx = (int) Math.round(Math.cos(a) * (R + 3)), cz = (int) Math.round(Math.sin(a) * (R + 3)); for (int y = -1; y <= 10; y++) for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) { boolean ed = Math.abs(u) == 2 || Math.abs(v) == 2, co = Math.abs(u) == 2 && Math.abs(v) == 2; if (y == 7 || y == 10 || ed && (y < 7 || co)) put(cx + u, y, cz + v, co ? p.pillar : y == 10 || y == 7 ? p.brick2 : y == 4 ? p.glass : p.brick); } put(cx, 9, cz, p.light); put(cx, 11, cz, i % 2 == 0 ? LIGHTNING_ROD : p.light); } }
    /** lyže: po obou stranách svahu stoupají hory s lesem, svah už není prkno ve vzduchu */
    private void slope(List<double[]> e) { int X0 = (int) e.get(0)[0] + 1, W = 21, z0 = (int) e.get(0)[2], N = e.size(); Material[] g = p == ICE ? m(SNOW_BLOCK) : p.ground;
        for (int s = -1; s <= 1; s += 2) { int[][] h = new int[N][W]; for (int i = 0; i < N; i++) for (int k = 0; k < W; k++) { float rg = 1 - Math.abs(2 * noise((k + s * 90) * .06f, (z0 + i) * .045f, 3) - 1), sm = noise(k * .2f + s * 50, (z0 + i) * .18f, 4), end = Math.min(1, Math.min(i, N - 1 - i) / 10f + .35f); h[i][k] = (int) Math.round(e.get(i)[1] + (smooth(k / 9f) * 5 + smooth((k - 4) / 14f) * (rg * rg * 20 + sm * 4)) * end - (k > W - 6 ? (k - W + 6) * 1.5 : 0)); }
            for (int i = 0; i < N; i++) for (int k = 0; k < W; k++) { int x = s * (X0 + k), z = z0 + i, H = h[i][k], lo = H; for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int a = i + q[0], c = k + q[1]; lo = a < 0 || c < 0 || a >= N || c >= W ? Math.min(lo, H - 5) : Math.min(lo, h[a][c] + 1); }
                for (int y = lo; y < H; y++) put(x, y, z, rock(x, y, z)); put(x, H, z, H - lo >= 4 ? rock(x, H, z) : pick(g, hash(x, z, seed))); if (k > 2 && k < W - 3 && H - lo < 4 && hash(x, z, seed + 3) < .013f) tree2(x, H + 1, z); } } }
    private void tree2(int x, int y, int z) { int H = 5 + r.nextInt(4); BlockData leaf = SPRUCE_LEAVES.createBlockData("[persistent=true]"); for (int i = 2; i <= H + 2; i++) { double R = (H + 3 - i) * .55 * (i % 2 == 0 ? 1.15 : .7); for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) if (Math.hypot(u, v) <= R) { put(x + u, y + i, z + v, leaf); if (i % 2 == 0 && p == ICE && r.nextInt(3) != 0) put(x + u, y + i + 1, z + v, SNOW); } } for (int i = 0; i < H; i++) put(x, y + i, z, SPRUCE_LOG); put(x, y + H + 2, z, leaf); }
    /** závod roverů: kopce a stolové hory kolem trati, okraj uzavřený horami, skalní oblouky nad tratí */
    private void valley(Game g) { if (g.artKeep == null) return; int X = 78, Z = 64; own.removeIf(k -> false); E = X + 2; int n = 2 * E + 1; dist = new float[n * n]; Arrays.fill(dist, 1e6f); occ = new boolean[n * n];
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) if (g.artKeep.contains(((long) x << 32) ^ (z & 0xffffffffL))) dist[(x + E) * n + z + E] = 0;
        for (int pass = 0; pass < 2; pass++) for (int a = 0; a < n * n; a++) { int i = pass == 0 ? a : n * n - 1 - a, x = i / n, z = i % n; float d = dist[i]; for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) { int U_ = x + dx, V = z + dz; if (U_ >= 0 && V >= 0 && U_ < n && V < n) d = Math.min(d, dist[U_ * n + V] + (dx != 0 && dz != 0 ? 1.41f : 1)); } dist[i] = d; }
        int[] h = new int[n * n];
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) { float d = dist[(x + E) * n + z + E], edge = Math.min(X - Math.abs(x), Z - Math.abs(z)), rg = 1 - Math.abs(2 * noise(x * .05f, z * .05f, 3) - 1), sm = noise(x * .16f, z * .16f, 4); float y = smooth((d - 6) / 7f) * (rg * rg * 9 + sm * 2.5f + (rg > .72f && d > 11 ? 5 : 0)) + smooth((14 - edge) / 11f) * smooth((d - 4) / 5f) * (11 + sm * 9); h[(x + E) * n + z + E] = Math.round(y); }
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) { int i = (x + E) * n + z + E, H = h[i]; if (H <= 0) continue; int lo = H; for (int k : new int[]{i - n, i + n, i - 1, i + 1}) lo = Math.min(lo, h[k] + 1); for (int y = Math.max(1, lo); y < H; y++) put(x, y, z, rock(x, y, z)); put(x, H, z, H - lo >= 3 ? rock(x, H, z) : H > 15 ? p.peak : pick(p.ground, noise(x * .13f, z * .13f, 8))); if (H - lo < 2 && p.plant.length > 0 && p != CRYSTAL && r.nextInt(22) == 0) put(x, H + 1, z, pick(p.plant, r.nextFloat())); }
        // oblouky přes trať + světelné sloupky + tribuna u startu
        if (g.artPath != null && g.artPath.size() > 100) { int N = g.artPath.size(); for (int q = 0; q < 4; q++) { int i = N / 8 + q * N / 4; double[] c = g.artPath.get(i % N), c2 = g.artPath.get((i + 4) % N); double nx = -(c2[1] - c[1]), nz = c2[0] - c[0], L = Math.hypot(nx, nz); nx /= L; nz /= L; int W = 10;
                for (double t = 0; t <= Math.PI; t += .035) { double R = 1.6 + Math.abs(Math.cos(t)) * 1.3; int ax = (int) Math.round(c[0] + nx * Math.cos(t) * W), ay = (int) Math.round(Math.sin(t) * 11), az = (int) Math.round(c[1] + nz * Math.cos(t) * W); for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) for (int w = -3; w <= 3; w++) if (u * u + v * v + w * w <= R * R && ay + v >= 1 && (dist[Math.max(0, Math.min(n * n - 1, (ax + u + E) * n + az + w + E))] > 1.5f || ay + v >= 7)) put(ax + u, ay + v, az + w, rock(ax + u, ay + v, az + w)); }
                for (int o = -1; o <= 1; o++) put((int) Math.round(c[0] + nx * o * 3), 9, (int) Math.round(c[1] + nz * o * 3), p.light); } }
        for (int k = 0; k < 26; k++) { int x = r.nextInt(2 * X - 20) - X + 10, z = r.nextInt(2 * Z - 20) - Z + 10, i = (x + E) * n + z + E; if (dist[i] < 9) continue; if (p == GREEN) tree(x, h[i] + 1, z); else if (p == ICE || p == CRYSTAL || k % 3 == 0) crystal(x, h[i], z, 4 + r.nextInt(5)); else boulder(x, h[i] + 1, z, 1 + r.nextInt(2)); } }
}
