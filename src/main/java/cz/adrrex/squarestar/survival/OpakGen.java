package cz.adrrex.squarestar.survival;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.generator.*;
import org.bukkit.util.noise.SimplexNoiseGenerator;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Dva opačné světy. Obrov: obyčejná zahrada, ale všechno je v ní obrovské. Mrňov: celá země s horami a městy, ale miniaturní.
 * Každá ozdoba patří buňce mřížky a kreslí se po kouscích do každého chunku zvlášť, takže nezáleží na pořadí generování.
 */
final class OpakGen extends ChunkGenerator {
    /** sídla bossů: mřížka po 240 blocích, první je asi 170 bloků od příchodu */
    static final int SITE = 240, BASE = 66, MIN = 0;
    final boolean big; private volatile SimplexNoiseGenerator n1, n2;
    OpakGen(boolean big) { this.big = big; }
    void init(long seed) { if (n2 == null) synchronized (this) { if (n2 == null) { n1 = new SimplexNoiseGenerator(seed); n2 = new SimplexNoiseGenerator(seed ^ 0x5DEECE66DL); } } }

    static int site(int v) { return Math.floorDiv(v, SITE) * SITE + SITE / 2; }
    private static double smooth(double a, double b, double v) { double t = Math.max(0, Math.min(1, (v - a) / (b - a))); return t * t * (3 - 2 * t); }
    /** výška povrchu; u příchodu a u sídla bosse je rovina */
    int h(int x, int z) {
        double v; if (big) v = n1.noise(x * .012, z * .012) * 6 + n2.noise(x * .045, z * .045) * 1.6;
        else { double m = Math.max(0, n1.noise(x * .016, z * .016) - .12); v = m * m * 52 + n2.noise(x * .035, z * .035) * 3.2 - Math.max(0, -n1.noise(x * .016, z * .016) - .35) * 22; }
        double k = smooth(14, 30, Math.hypot(x, z)) * smooth(big ? 22 : 26, big ? 40 : 46, Math.hypot(x - site(x), z - site(z))); return BASE + (int) Math.round(v * k);
    }

    // ---------------- kreslení do jednoho chunku ----------------
    private static final class Pen {
        final ChunkData d; final int ox, oz; Pen(ChunkData d, int ox, int oz) { this.d = d; this.ox = ox; this.oz = oz; }
        boolean in(int x, int z) { return x >= ox && z >= oz && x < ox + 16 && z < oz + 16; }
        void set(int x, int y, int z, Material m) { if (in(x, z) && y > MIN && y < 250) d.setBlock(x - ox, y, z - oz, m); }
        void set(int x, int y, int z, BlockData m) { if (in(x, z) && y > MIN && y < 250) d.setBlock(x - ox, y, z - oz, m); }
        void air(int x, int y, int z, Material m) { if (in(x, z) && y > MIN && y < 250 && d.getType(x - ox, y, z - oz).isAir()) d.setBlock(x - ox, y, z - oz, m); }
        void ball(double cx, double cy, double cz, double rx, double ry, double rz, Mat3 f) {
            for (int x = Math.max(ox, (int) Math.floor(cx - rx)); x <= Math.min(ox + 15, (int) Math.ceil(cx + rx)); x++) for (int z = Math.max(oz, (int) Math.floor(cz - rz)); z <= Math.min(oz + 15, (int) Math.ceil(cz + rz)); z++)
                for (int y = (int) Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) { double a = (x - cx) / rx, b = (y - cy) / ry, c = (z - cz) / rz, q = a * a + b * b + c * c; if (q <= 1) { Material m = f.at(x, y, z, q); if (m != null) set(x, y, z, m); } } }
        void box(int x1, int y1, int z1, int x2, int y2, int z2, Material m) { for (int x = Math.max(ox, Math.min(x1, x2)); x <= Math.min(ox + 15, Math.max(x1, x2)); x++) for (int z = Math.max(oz, Math.min(z1, z2)); z <= Math.min(oz + 15, Math.max(z1, z2)); z++) for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) set(x, y, z, m); }
        /** tlustá čára (stonek, tužka) */
        void tube(double x1, double y1, double z1, double x2, double y2, double z2, double r1, double r2, Material m) { int n = (int) Math.ceil(Math.max(Math.abs(y2 - y1), Math.hypot(x2 - x1, z2 - z1)) * 1.6) + 1; for (int i = 0; i <= n; i++) { double t = i / (double) n, r = r1 + (r2 - r1) * t; double x = x1 + (x2 - x1) * t, y = y1 + (y2 - y1) * t, z = z1 + (z2 - z1) * t; if (r < .8) set((int) Math.round(x), (int) Math.round(y), (int) Math.round(z), m); else ball(x, y, z, r, r, r, (a, b, c, q) -> m); } }
    }
    private interface Mat3 { Material at(int x, int y, int z, double q); }
    private static Material pick(Random r, Material... m) { return m[r.nextInt(m.length)]; }
    private static BlockData leaf(Material m) { Leaves l = (Leaves) m.createBlockData(); l.setPersistent(true); return l; }
    private Random rnd(long seed, int a, int b, int salt) { long k = seed ^ (a * 341873128712L + b * 132897987541L + salt * 42317861L); Random r = new Random(k); r.nextInt(); return new Random(r.nextLong()); }

    @Override public void generateNoise(@NotNull WorldInfo w, @NotNull Random random, int cx, int cz, @NotNull ChunkData d) {
        init(w.getSeed()); int ox = cx << 4, oz = cz << 4; Pen p = new Pen(d, ox, oz); Random r = rnd(w.getSeed(), cx, cz, 1);
        BlockData ore = SvItems.note(big ? "medovec_ruda" : "drobit_ruda");
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) { int X = ox + x, Z = oz + z, h = h(X, Z); ground(d, x, z, X, Z, h); }
        for (int i = 0; i < 9; i++) { int x = r.nextInt(16), z = r.nextInt(16), y = 8 + r.nextInt(big ? 50 : 48); for (int k = 0; k < 3; k++) { int a = Math.min(15, x + r.nextInt(2)), b = Math.min(15, z + r.nextInt(2)), c = y + r.nextInt(2); if (d.getType(a, c, b) == (big ? Material.COARSE_DIRT : Material.STONE)) d.setBlock(a, c, b, ore); } }
        // jeskyňky, ať se pod zemí dá něco najít
        int C = big ? 20 : 24, R = big ? 30 : 20;
        for (int a = Math.floorDiv(ox - R, C); a <= Math.floorDiv(ox + 15 + R, C); a++) for (int b = Math.floorDiv(oz - R, C); b <= Math.floorDiv(oz + 15 + R, C); b++) {
            Random q = rnd(w.getSeed(), a, b, 7); int x = a * C + C / 2 + q.nextInt(7) - 3, z = b * C + C / 2 + q.nextInt(7) - 3;
            p.ball(x, 20 + q.nextInt(26), z, 5 + q.nextInt(5), 3 + q.nextInt(2), 5 + q.nextInt(5), (X, Y, Z, k) -> Material.AIR);
            if (Math.hypot(x, z) < 26 || Math.hypot(x - site(x), z - site(z)) < 40) continue;
            if (big) garden(p, q, x, z); else land(p, q, x, z);
        }
        if (Math.abs(ox + 8) < 32 && Math.abs(oz + 8) < 32) arrival(p);
        int sx = site(ox + 8), sz = site(oz + 8); if (Math.abs(ox + 8 - sx) < 48 && Math.abs(oz + 8 - sz) < 48) { if (big) nest(p, sx, sz); else castle(p, sx, sz); }
    }
    private void ground(ChunkData d, int x, int z, int X, int Z, int h) {
        d.setBlock(x, MIN, z, Material.BEDROCK);
        if (big) {
            d.setRegion(x, 1, z, x + 1, h - 3, z + 1, Material.COARSE_DIRT); d.setRegion(x, h - 3, z, x + 1, h, z + 1, Material.DIRT); double k = n2.noise(X * .08, Z * .08);
            d.setBlock(x, h, z, k > .5 ? Material.MOSS_BLOCK : k < -.62 ? Material.PODZOL : k < -.52 ? Material.ROOTED_DIRT : Material.GRASS_BLOCK);
            int q = Math.floorMod(X * 734287 + Z * 912271 + X * Z * 31, 100); if (q < 5) d.setBlock(x, h + 1, z, Material.SHORT_GRASS); else if (q < 7) d.setBlock(x, h + 1, z, Material.MOSS_CARPET); return;
        }
        d.setRegion(x, 1, z, x + 1, Math.max(2, h - 2), z + 1, Material.STONE); int SEA = BASE - 3;
        Material top = h <= SEA ? Material.SAND : h > BASE + 15 ? Material.SNOW_BLOCK : h > BASE + 8 ? Material.STONE : h > BASE + 7 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
        d.setRegion(x, Math.max(2, h - 2), z, x + 1, h, z + 1, top == Material.GRASS_BLOCK ? Material.DIRT : top == Material.SAND ? Material.SANDSTONE : Material.STONE); d.setBlock(x, h, z, top);
        for (int y = h + 1; y <= SEA; y++) d.setBlock(x, y, z, Material.WATER);
    }
    /** kruh hub, kterým se chodí tam i zpátky */
    private void arrival(Pen p) {
        int y = BASE; for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) if (x * x + z * z <= 38) p.set(x, y, z, x * x + z * z > 27 ? (big ? Material.MOSSY_COBBLESTONE : Material.STONE_BRICKS) : big ? Material.MOSS_BLOCK : Material.SMOOTH_STONE);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) p.set(x, y + 1, z, big ? Material.POTTED_RED_MUSHROOM : Material.POTTED_BROWN_MUSHROOM); p.set(0, y, 0, Material.PEARLESCENT_FROGLIGHT);
    }

    // ================= OBROV =================
    private void blade(Pen p, Random r, double x, double z, int H) {
        int y = h((int) x, (int) z); double a = r.nextDouble() * 6.283, bend = H * (.25 + r.nextDouble() * .3); boolean light = r.nextInt(3) == 0;
        for (int i = -1; i <= H; i++) { double t = i / (double) H, o = bend * t * t * t, w = (1 - t) * 1.5; double cx = x + Math.cos(a) * o, cz = z + Math.sin(a) * o; int yy = y + i - (int) (t > .8 ? (t - .8) * H * .5 : 0);
            for (double k = -w; k <= w; k += .7) p.set((int) Math.round(cx - Math.sin(a) * k), yy, (int) Math.round(cz + Math.cos(a) * k), Math.abs(k) < .4 && i < H * .8 ? Material.LIME_TERRACOTTA : light ? Material.LIME_WOOL : Material.GREEN_WOOL); }
    }
    private void garden(Pen p, Random r, int x, int z) {
        int y = h(x, z), t = r.nextInt(100);
        for (int i = 0; i < 4; i++) blade(p, r, x + r.nextInt(20) - 10, z + r.nextInt(20) - 10, 9 + r.nextInt(12));
        if (t < 24) for (int i = 0; i < 6; i++) blade(p, r, x + r.nextInt(9) - 4, z + r.nextInt(9) - 4, 16 + r.nextInt(16));
        else if (t < 42) flower(p, r, x, y, z);
        else if (t < 56) shroom(p, r, x, y, z);
        else if (t < 65) { double a = 4 + r.nextInt(4), b = a * .7; Material m = pick(r, Material.STONE, Material.ANDESITE, Material.DIORITE, Material.TUFF); p.ball(x, y + b * .4, z, a, b, a * (.7 + r.nextDouble() * .4), (X, Y, Z, q) -> Y > y + b * .9 && (X * 7 + Z * 3 + Y) % 3 != 0 ? Material.MOSS_BLOCK : m); }
        else if (t < 75) { for (int k = 0; k < 2; k++) { int X = x + k * 7 - 3, Z = z + r.nextInt(7) - 3, H = 6 + r.nextInt(6), yy = h(X, Z); p.tube(X, yy, Z, X, yy + H, Z, .5, .5, Material.LIME_TERRACOTTA); int lf = r.nextInt(6) == 0 ? 4 : 3; for (int i = 0; i < lf; i++) { double a = i * 6.283 / lf + k; p.ball(X + Math.cos(a) * 3.3, yy + H + .4, Z + Math.sin(a) * 3.3, 3, .8, 3, (A, B, C, q) -> q > .35 && q < .6 ? Material.LIME_WOOL : Material.GREEN_WOOL); } } }
        else if (t < 83) for (int k = 0; k < 3; k++) { int X = x + r.nextInt(13) - 6, Z = z + r.nextInt(13) - 6, yy = h(X, Z); double R = 2.2 + r.nextDouble() * 1.4; p.ball(X, yy + R * .8, Z, R, R, R, (A, B, C, q) -> B <= yy ? null : q > .5 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WATER); }
        else if (t < 94) relic(p, r, x, y, z); else hill(p, r, x, y, z);
    }
    private void flower(Pen p, Random r, int x, int y, int z) {
        int H = 15 + r.nextInt(12), kind = r.nextInt(4); double lx = r.nextInt(7) - 3, lz = r.nextInt(7) - 3; double X = x + lx, Z = z + lz; int Y = y + H; p.tube(x, y - 1, z, X, Y, Z, .9, .6, Material.GREEN_CONCRETE);
        for (int s = -1; s <= 1; s += 2) p.ball(x + s * 3.2, y + H * .35 + s, z + s, 3.4, .8, 1.5, (a, b, c, q) -> Material.GREEN_WOOL);
        if (kind == 3) { Material m = pick(r, Material.RED_WOOL, Material.YELLOW_WOOL, Material.MAGENTA_WOOL); p.ball(X, Y + 4, Z, 4, 5, 4, (a, b, c, q) -> q < .55 || b > Y + 6 && (Math.abs(a - X) < 1.2 || Math.abs(c - Z) < 1.2) ? b > Y + 1 ? Material.AIR : m : m); p.ball(X, Y + 2, Z, 1.2, 2.4, 1.2, (a, b, c, q) -> Material.SHROOMLIGHT); return; }   // tulipán
        Material pt = kind == 0 ? Material.WHITE_WOOL : kind == 1 ? pick(r, Material.PINK_WOOL, Material.LIGHT_BLUE_WOOL, Material.PURPLE_WOOL) : Material.YELLOW_WOOL; int n = kind == 1 ? 6 : 9; double L = kind == 2 ? 5.2 : 4.6;
        for (int i = 0; i < n; i++) { double a = i * 6.283 / n; for (int k = 1; k <= 3; k++) p.ball(X + Math.cos(a) * (1.8 + k * L / 3), Y + 1 + (k == 3 ? .6 : 0), Z + Math.sin(a) * (1.8 + k * L / 3), kind == 1 ? 2 : 1.3, .8, kind == 1 ? 2 : 1.3, (A, B, C, q) -> pt); }
        p.ball(X, Y + 1.4, Z, 2.7, 1.5, 2.7, (A, B, C, q) -> kind == 2 ? Material.BROWN_WOOL : B > Y + 1 && (A + C) % 3 == 0 ? Material.OCHRE_FROGLIGHT : Material.ORANGE_WOOL);
    }
    private void shroom(Pen p, Random r, int x, int y, int z) {
        int H = 9 + r.nextInt(9), R = 6 + r.nextInt(4); boolean red = r.nextBoolean(); p.tube(x, y - 1, z, x, y + H, z, 1.9, 1.5, Material.MUSHROOM_STEM); int c = y + H - 1;
        p.ball(x, c, z, R, R * .62, R, (X, Y, Z, q) -> Y < c ? null : Y == c && q < .8 ? (X + Z) % 2 == 0 ? Material.BONE_BLOCK : Material.MUSHROOM_STEM : q < .62 ? null : red && Math.floorMod(X * 5 + Z * 9 + Y * 4, 17) < 3 ? Material.WHITE_WOOL : red ? Material.RED_MUSHROOM_BLOCK : Material.BROWN_MUSHROOM_BLOCK);
        for (int i = 0; i < 4; i++) p.air(x + r.nextInt(7) - 3, c - 1, z + r.nextInt(7) - 3, Material.SHROOMLIGHT);
    }
    /** věci, které tu zapomněl obr */
    private void relic(Pen p, Random r, int x, int y, int z) {
        int k = r.nextInt(7); boolean t = r.nextBoolean();
        switch (k) {
            case 0 -> { double dx = t ? 1 : 0, dz = t ? 0 : 1; Material c = pick(r, Material.YELLOW_CONCRETE, Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.LIME_CONCRETE); double Y = y + 2; p.tube(x - 13 * dx, Y, z - 13 * dz, x + 9 * dx, Y, z + 9 * dz, 2.1, 2.1, c); p.tube(x - 17 * dx, Y, z - 17 * dz, x - 15 * dx, Y, z - 15 * dz, 2.1, 2.1, Material.PINK_WOOL); p.tube(x - 14 * dx, Y, z - 14 * dz, x - 13 * dx, Y, z - 13 * dz, 2.2, 2.2, Material.LIGHT_GRAY_CONCRETE); p.tube(x + 10 * dx, Y, z + 10 * dz, x + 13 * dx, Y, z + 13 * dz, 2, .9, Material.BIRCH_PLANKS); p.tube(x + 14 * dx, Y, z + 14 * dz, x + 16 * dx, Y, z + 16 * dz, .9, .4, Material.BLACK_CONCRETE); }   // tužka
            case 1 -> { for (int a = -7; a <= 7; a++) for (int b = 0; b <= 14; b++) { double q = Math.hypot(a, b - 7); if (q > 7.3) continue; Material m = q > 6.1 || Math.abs(a) <= 1 && Math.abs(b - 7) <= 4 || b == 3 && Math.abs(a) <= 2 ? Material.WAXED_CUT_COPPER : Material.WAXED_COPPER_BLOCK; for (int o = 0; o < 2; o++) p.set(x + (t ? a : o + (b > 9 ? 1 : 0)), y - 2 + b, z + (t ? o + (b > 9 ? 1 : 0) : a), m); } }   // mince zabodnutá v zemi
            case 2 -> { p.box(x - 7, y + 1, z - 4, x + 7, y + 4, z + 4, Material.BLUE_CONCRETE); p.box(x - 7, y + 2, z - 3, x + 8, y + 3, z + 3, Material.WHITE_CONCRETE); p.box(x - 5, y + 5, z - 3, x + 5, y + 5, z + 3, Material.YELLOW_CONCRETE); p.box(x - 2, y + 5, z - 1, x + 2, y + 5, z + 1, Material.RED_CONCRETE); for (int i = 0; i < 3; i++) { int q = z - 2 + i * 2; p.box(x + 9, y + 2, q, x + 13 + i, y + 2, q, Material.BIRCH_PLANKS); p.ball(x + 14 + i, y + 2, q, 1.3, 1.3, 1.1, (a, b, c, v) -> Material.RED_CONCRETE); } }   // krabička sirek
            case 3 -> { Material m = pick(r, Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.BLUE_CONCRETE, Material.LIME_CONCRETE); p.box(x - 7, y, z - 3, x + 8, y + 5, z + 4, m); for (int a = 0; a < 4; a++) for (int b = 0; b < 2; b++) p.ball(x - 5 + a * 4, y + 6, z - 1 + b * 4, 1.5, 1, 1.5, (q, w, e, v) -> m); }   // stavebnice
            case 4 -> { p.ball(x, y + 1, z, 7, 1.4, 7, (a, b, c, q) -> { double e = Math.hypot(Math.abs(a - x) - 2.2, Math.abs(c - z) - 2.2); return e < 1.2 ? Material.AIR : Material.LIGHT_BLUE_CONCRETE; }); for (int i = 0; i < 40; i++) { double a = i * 6.283 / 40; p.set((int) Math.round(x + Math.cos(a) * 6.5), y + 2, (int) Math.round(z + Math.sin(a) * 6.5), Material.CYAN_CONCRETE); } }   // knoflík
            case 5 -> { for (int yy = 0; yy <= 8; yy++) { double R = 4.4 + yy * .32; for (int a = -8; a <= 8; a++) for (int b = -8; b <= 8; b++) { double q = Math.hypot(a, b); if (q <= R) p.set(x + a, y + 1 + yy, z + b, yy == 0 || q > R - 1.1 ? (yy == 5 ? Material.BLUE_CONCRETE : Material.WHITE_CONCRETE) : yy < 6 ? Material.WATER : Material.AIR); } } for (int i = -6; i <= 6; i++) { double a = i * .25; p.ball(x + 7 + Math.cos(a) * 3.2, y + 5 + Math.sin(a) * 3, z, .9, .9, .9, (q, w, e, v) -> Material.WHITE_CONCRETE); } }   // hrnek
            default -> { p.tube(x - 9, y + 2, z, x + 6, y + 2, z, 2.6, 2.6, Material.BLACK_CONCRETE); p.tube(x + 3, y + 2, z, x + 8, y + 2, z, 2.6, 2.6, Material.WAXED_COPPER_BLOCK); p.box(x + 11, y + 1, z - 1, x + 11, y + 3, z + 1, Material.LIGHT_GRAY_CONCRETE); }   // baterka
        }
        if (t) { p.set(x + 3, h(x + 3, z + 9) + 1, z + 9, chest()); }
    }
    private static BlockData chest() { return Material.BARREL.createBlockData(); }
    private void hill(Pen p, Random r, int x, int y, int z) {
        int H = 11; for (int i = 0; i <= H; i++) { double R = 11 * Math.pow(1 - i / (H + 2.0), .8); int yy = y + i; for (int a = -12; a <= 12; a++) for (int b = -12; b <= 12; b++) { double q = Math.hypot(a, b) + n2.noise((x + a) * .2, (z + b) * .2); if (q <= R && !(Math.abs(b) <= 1 && a > 0 && i > 0 && i < 4)) p.set(x + a, yy, z + b, q < R - 3 && i > 0 && i < 8 ? Material.AIR : (a * 3 + b * 5 + i) % 4 == 0 ? Material.PACKED_MUD : Material.COARSE_DIRT); } }
        p.set(x, y + 1, z, chest()); p.set(x - 2, y + 1, z + 1, SvItems.note("medovec_ruda")); p.set(x + 1, y + 1, z - 3, SvItems.note("medovec_ruda")); p.set(x - 1, y + 7, z, Material.SHROOMLIGHT); p.set(x, y, z, Material.SHROOMLIGHT);
    }
    private void nest(Pen p, int x, int z) {
        int y = BASE; for (int i = 0; i < 5; i++) { int yy = y + 1 + i; double R = 15 + i * .8; for (int a = -20; a <= 20; a++) for (int b = -20; b <= 20; b++) { double q = Math.hypot(a, b) + Math.sin(a * 1.7 + b * 2.3 + i) * .7; if (Math.abs(b) <= 2 && i < 4) continue; if (q > R - 1.8 && q < R + 1.6) p.set(x + a, yy, z + b, (a * 7 + b * 3 + i * 5) % 5 == 0 ? Material.STRIPPED_OAK_WOOD : (a + b + i) % 3 == 0 ? Material.BROWN_WOOL : Material.HAY_BLOCK); } }
        for (int a = -14; a <= 14; a++) for (int b = -14; b <= 14; b++) if (Math.hypot(a, b) < 14) p.set(x + a, y, z + b, (a * 5 + b * 11) % 4 == 0 ? Material.COARSE_DIRT : Material.HAY_BLOCK);
        p.ball(x, y + 4, z, 3, 4.2, 3, (A, B, C, q) -> Math.floorMod(A * 3 + B * 7 + C * 5, 13) == 0 ? Material.BROWN_TERRACOTTA : Material.WHITE_TERRACOTTA);
    }

    // ================= MRŇOV =================
    private void land(Pen p, Random r, int x, int z) {
        int y = h(x, z), t = r.nextInt(100), SEA = BASE - 3;
        if (y <= SEA) { if (t < 45) ship(p, r, x, SEA, z); else if (t < 60) { p.box(x - 1, y, z - 1, x + 1, SEA + 1, z + 1, Material.STONE); for (int i = 2; i < 9; i++) p.set(x, SEA + i, z, i % 2 == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE); p.set(x, SEA + 9, z, Material.PEARLESCENT_FROGLIGHT); p.set(x, SEA + 10, z, Material.RED_CARPET); } return; }
        if (y > BASE + 6) { for (int i = 0; i < 12; i++) pine(p, r, x + r.nextInt(22) - 11, z + r.nextInt(22) - 11); return; }
        int lo = y, hi = y; for (int a = -11; a <= 11; a += 11) for (int b = -11; b <= 11; b += 11) { int q = h(x + a, z + b); lo = Math.min(lo, q); hi = Math.max(hi, q); } if (hi - lo > 5 && t < 38) t = 50;   // ve svahu se nestaví
        if (t < 38) town(p, r, x, z); else if (t < 62) { boolean mix = r.nextBoolean(); for (int i = 0; i < 26; i++) { int X = x + r.nextInt(23) - 11, Z = z + r.nextInt(23) - 11; if (mix || r.nextInt(4) == 0) tree(p, r, X, Z); else pine(p, r, X, Z); } }
        else if (t < 80) farm(p, r, x, z); else if (t < 86) volcano(p, x, y, z); else for (int i = 0; i < 6; i++) tree(p, r, x + r.nextInt(21) - 10, z + r.nextInt(21) - 10);
    }
    private boolean dry(int x, int z) { return h(x, z) > BASE - 3; }
    private void tree(Pen p, Random r, int x, int z) { Material l = pick(r, Material.OAK_LEAVES, Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES, Material.CHERRY_LEAVES, Material.OAK_LEAVES); int y = h(x, z), n = 1 + r.nextInt(2); if (!dry(x, z)) return; for (int i = 1; i <= n; i++) p.set(x, y + i, z, Material.OAK_FENCE); p.set(x, y + n + 1, z, leaf(l)); if (r.nextInt(3) == 0) p.set(x, y + n + 2, z, leaf(l)); }
    private void pine(Pen p, Random r, int x, int z) { int y = h(x, z); if (!dry(x, z) || y > BASE + 15 && r.nextBoolean()) return; p.set(x, y + 1, z, Material.SPRUCE_FENCE); int n = 1 + r.nextInt(3); for (int i = 2; i <= n + 1; i++) p.set(x, y + i, z, leaf(Material.SPRUCE_LEAVES)); p.set(x, y + n + 2, z, Material.SPRUCE_FENCE); }
    private static BlockData stair(Material m, BlockFace f) { var s = (org.bukkit.block.data.type.Stairs) m.createBlockData(); s.setFacing(f); return s; }
    private void town(Pen p, Random r, int x, int z) {
        int S = 5; for (int a = -11; a <= 11; a++) for (int b = -11; b <= 11; b++) { int X = x + a, Z = z + b; if (!dry(X, Z)) continue; boolean ra = Math.floorMod(a + 1, S) == 0, rb = Math.floorMod(b + 1, S) == 0; if (ra || rb) p.set(X, h(X, Z), Z, ra && Math.floorMod(b, 3) == 0 && !rb || rb && Math.floorMod(a, 3) == 0 && !ra ? Material.WHITE_CONCRETE : Material.GRAY_CONCRETE); }
        for (int i = -2; i < 2; i++) for (int j = -2; j < 2; j++) { int X = x + i * S, Z = z + j * S, y = h(X + 1, Z + 1); if (!dry(X, Z) || !dry(X + 3, Z + 3)) continue; int k = r.nextInt(12);
            p.box(X, y - 3, Z, X + 3, y, Z + 3, Material.STONE_BRICKS);
            if (k < 7) { Material w = pick(r, Material.WHITE_CONCRETE, Material.YELLOW_TERRACOTTA, Material.BRICKS, Material.LIGHT_BLUE_TERRACOTTA, Material.PINK_TERRACOTTA, Material.SMOOTH_SANDSTONE), f = pick(r, Material.BRICK_STAIRS, Material.DARK_OAK_STAIRS, Material.DEEPSLATE_TILE_STAIRS, Material.RED_NETHER_BRICK_STAIRS); int H = 1 + r.nextInt(2);
                p.box(X, y + 1, Z, X + 2, y + H, Z + 2, w); for (int q = 1; q <= H; q++) { p.set(X + 1, y + q, Z, Material.GLASS); p.set(X, y + q, Z + 1, Material.YELLOW_STAINED_GLASS); p.set(X + 2, y + q, Z + 1, Material.GLASS); } p.set(X + 1, y + 1, Z + 1, Material.GLOWSTONE);
                for (int q = 0; q < 3; q++) { p.set(X, y + H + 1, Z + q, stair(f, BlockFace.EAST)); p.set(X + 2, y + H + 1, Z + q, stair(f, BlockFace.WEST)); p.set(X + 1, y + H + 1, Z + q, w); p.set(X + 1, y + H + 2, Z + q, Material.valueOf(f.name().replace("_STAIRS", "_SLAB"))); }
                if (r.nextBoolean()) tree(p, r, X + 3, Z + 3); }
            else if (k < 9) { int H = 6 + r.nextInt(8); Material g = pick(r, Material.LIGHT_BLUE_STAINED_GLASS, Material.CYAN_STAINED_GLASS, Material.GRAY_STAINED_GLASS), c = pick(r, Material.WHITE_CONCRETE, Material.LIGHT_GRAY_CONCRETE, Material.QUARTZ_BLOCK); for (int q = 1; q <= H; q++) for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) p.set(X + a, y + q, Z + b, a == 1 && b == 1 ? (q % 2 == 0 ? Material.SEA_LANTERN : c) : a != 1 && b != 1 || q % 3 == 0 ? c : g); p.set(X + 1, y + H + 1, Z + 1, Material.LIGHTNING_ROD); }
            else if (k == 9) { p.box(X, y + 1, Z, X + 2, y + 2, Z + 3, Material.WHITE_CONCRETE); for (int q = 0; q < 4; q++) p.set(X + 1, y + 3, Z + q, Material.DARK_OAK_SLAB); p.box(X + 1, y + 1, Z, X + 1, y + 5, Z, Material.WHITE_CONCRETE); p.set(X + 1, y + 6, Z, Material.WAXED_OXIDIZED_COPPER); p.set(X + 1, y + 7, Z, Material.LIGHTNING_ROD); }   // kostelík
            else if (k == 10) { for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) p.set(X + a, y, Z + b, Material.GRASS_BLOCK); tree(p, r, X, Z + 3); tree(p, r, X + 3, Z); p.set(X + 1, y, Z + 1, Material.WATER); p.set(X + 2, y + 1, Z + 2, Material.POPPY); }   // park
            else { p.box(X, y + 1, Z, X + 3, y + 1, Z + 2, Material.BRICKS); p.box(X, y + 2, Z, X, y + 4, Z, Material.BRICKS); p.set(X, y + 5, Z, Material.CAMPFIRE); p.set(X + 2, y + 2, Z + 1, Material.STONE_BRICK_SLAB); p.set(X + 3, y + 1, Z + 1, chest()); }   // továrna s komínem
        }
    }
    private void farm(Pen p, Random r, int x, int z) {
        for (int f = 0; f < 4; f++) { int X = x + (f % 2) * 9 - 9, Z = z + (f / 2) * 9 - 9; boolean t = r.nextBoolean(); Material c = pick(r, Material.YELLOW_CARPET, Material.LIME_CARPET, Material.ORANGE_CARPET, Material.PURPLE_CARPET); for (int a = 0; a < 8; a++) for (int b = 0; b < 8; b++) if (dry(X + a, Z + b)) { int y = h(X + a, Z + b); p.set(X + a, y, Z + b, Material.COARSE_DIRT); if ((t ? a : b) % 2 == 0) p.set(X + a, y + 1, Z + b, c); } }
        int y = h(x, z); if (!dry(x, z)) return; p.box(x, y - 2, z, x, y + 5, z, Material.WHITE_CONCRETE); p.set(x, y + 6, z, Material.DARK_OAK_SLAB); int Z = z + 1; p.set(x, y + 4, Z, Material.DARK_OAK_PLANKS); for (int i = 1; i <= 3; i++) { p.set(x + i, y + 4 + i, Z, Material.WHITE_WOOL); p.set(x - i, y + 4 - i, Z, Material.WHITE_WOOL); p.set(x - i, y + 4 + i, Z, Material.WHITE_WOOL); p.set(x + i, y + 4 - i, Z, Material.WHITE_WOOL); }   // větrný mlýn
    }
    private void volcano(Pen p, int x, int y, int z) { for (int i = 0; i <= 10; i++) { double R = 10 - i * .82; for (int a = -10; a <= 10; a++) for (int b = -10; b <= 10; b++) { double q = Math.hypot(a, b); if (q <= R) p.set(x + a, y + i - (i == 0 ? 1 : 0), z + b, q < 1.3 && i > 2 ? i < 9 ? Material.LAVA : Material.AIR : i > 7 ? Material.MAGMA_BLOCK : (a * 3 + b * 7 + i) % 3 == 0 ? Material.BLACKSTONE : Material.BASALT); } } }
    private void ship(Pen p, Random r, int x, int y, int z) { Material c = pick(r, Material.RED_WOOL, Material.WHITE_WOOL, Material.LIGHT_BLUE_WOOL); p.box(x - 2, y, z, x + 2, y, z, Material.DARK_OAK_PLANKS); p.set(x + 3, y + 1, z, Material.DARK_OAK_SLAB); p.set(x - 2, y + 1, z, Material.DARK_OAK_PLANKS); p.set(x, y + 1, z, Material.OAK_FENCE); p.set(x, y + 2, z, c); p.set(x, y + 3, z, c); p.set(x, y + 4, z, Material.OAK_FENCE); }
    private void castle(Pen p, int x, int z) {
        int y = BASE; for (int a = -22; a <= 22; a++) for (int b = -22; b <= 22; b++) { double q = Math.hypot(a, b); if (q > 17 && q < 21) { p.set(x + a, y, z + b, Math.abs(a) <= 1 ? Material.OAK_PLANKS : Material.WATER); if (Math.abs(a) > 1) p.set(x + a, y - 1, z + b, Material.STONE); } }   // příkop
        for (int a = -12; a <= 12; a++) for (int b = -12; b <= 12; b++) { p.set(x + a, y, z + b, (a + b) % 2 == 0 ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS); boolean e = Math.abs(a) == 12 || Math.abs(b) == 12; if (!e || Math.abs(a) <= 2) continue; for (int i = 1; i <= 3; i++) p.set(x + a, y + i, z + b, (a * 3 + b + i) % 5 == 0 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS); if ((a + b) % 2 == 0) p.set(x + a, y + 4, z + b, Material.STONE_BRICK_WALL); }
        for (int a = -12; a <= 12; a += 24) for (int b = -12; b <= 12; b += 24) { p.box(x + a - 1, y, z + b - 1, x + a + 1, y + 6, z + b + 1, Material.STONE_BRICKS); p.box(x + a - 1, y + 7, z + b - 1, x + a + 1, y + 7, z + b + 1, Material.BLUE_CONCRETE); p.box(x + a, y + 8, z + b, x + a, y + 9, z + b, Material.BLUE_CONCRETE); p.set(x + a, y + 10, z + b, Material.LIGHTNING_ROD); }
        p.box(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, Material.CHISELED_STONE_BRICKS); p.set(x, y + 2, z, Material.BELL);
        for (int a = -8; a <= 8; a += 16) for (int b = -6; b <= 6; b += 4) { p.box(x + a - 1, y + 1, z + b, x + a + 1, y + 1, z + b + 1, Material.WHITE_CONCRETE); p.box(x + a - 1, y + 2, z + b, x + a + 1, y + 2, z + b + 1, Material.BRICK_SLAB); }
    }

    @Override public int getBaseHeight(@NotNull WorldInfo w, @NotNull Random r, int x, int z, @NotNull HeightMap m) { init(w.getSeed()); return h(x, z) + 1; }
    @Override public Location getFixedSpawnLocation(@NotNull World w, @NotNull Random r) { return new Location(w, .5, BASE + 1, 3.5); }
    @Override public BiomeProvider getDefaultBiomeProvider(@NotNull WorldInfo w) { List<Biome> l = List.of(big ? Biome.LUSH_CAVES : Biome.MEADOW); return new BiomeProvider() { @Override public @NotNull Biome getBiome(@NotNull WorldInfo i, int x, int y, int z) { return l.get(0); } @Override public @NotNull List<Biome> getBiomes(@NotNull WorldInfo i) { return l; } }; }
}
