package cz.adrrex.squarestar;

import org.bukkit.Axis;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;

import java.util.Random;

/**
 * Vnitřek kopule: marsovské náměstí podle Adamovy předlohy – kamenný medailon s hvězdou, vrstvená mozaika,
 * svítící plošinky pod postavami, vyvýšené pódium miniher, dřevěné brány s květy, ohniště, domky a skalní zahrady.
 */
final class LobbyDesign {
    private static final int Y = Lobby.Y, D = Lobby.D, DH = Lobby.DH;
    /** kde stojí postavy a bedny (úhel od +x proti +z); pódium vepředu je o blok výš */
    static final double RAD = 17;
    static final double[] FRONT = {139.5, 122, 104.5, 75.5, 58, 40.5};   // PvP, bitvy, schovávané, závody, zábava, herna
    static final double VIDRIFT = 166, AI = 194, REDSTONE = 226;
    static double x(double deg) { return Math.cos(Math.toRadians(deg)) * RAD; }
    static double z(double deg) { return Math.sin(Math.toRadians(deg)) * RAD; }

    private final U.BlockQueue.Builder b; private final Random r = new Random(2087);
    LobbyDesign(U.BlockQueue.Builder b) { this.b = b; }

    static void build(U.BlockQueue.Builder b) { LobbyDesign l = new LobbyDesign(b); l.floor(); l.gardens(); l.stage(); l.pads(); l.gates(); l.truss(); l.fires(); l.hut(19, 15, false); l.hut(-19, 15, true); l.trees(); l.details(); }

    // ---------------- pomůcky ----------------
    private static double noise(int x, int z) { long h = x * 734287L ^ z * 912931L; h = (h ^ (h >>> 13)) * 1274126177L; return ((h ^ (h >>> 16)) & 1023) / 1023.0 - 0.5; }
    private static double tri(double a, int n) { double t = a * n / (2 * Math.PI); t -= Math.floor(t); return Math.abs(t * 2 - 1); }
    /** je bod uvnitř skla? (stromy a trámy nesmí kopuli prorazit) */
    private static boolean in(int x, int y, int z) { double rr = x * x + z * z; return rr / ((D - 1.7) * (D - 1.7)) + y * y / ((DH - 1.7) * (DH - 1.7)) < 1; }
    private void put(int x, int y, int z, Material m) { if (in(x, y, z)) b.set(x, Y + y, z, m); }
    private void put(int x, int y, int z, BlockData m) { if (in(x, y, z)) b.set(x, Y + y, z, m); }
    private static BlockData axis(Material m, Axis a) { Orientable o = (Orientable) m.createBlockData(); o.setAxis(a); return o; }
    private static BlockData stair(Material m, BlockFace f, boolean top) { Stairs s = (Stairs) m.createBlockData(); s.setFacing(f); s.setHalf(top ? Bisected.Half.TOP : Bisected.Half.BOTTOM); return s; }
    private static BlockData slabTop(Material m) { Slab s = (Slab) m.createBlockData(); s.setType(Slab.Type.TOP); return s; }
    private static BlockData leaf(Material m) { Leaves l = (Leaves) m.createBlockData(); l.setPersistent(true); return l; }
    private static BlockData hang(Material m) { var l = (org.bukkit.block.data.type.Lantern) m.createBlockData(); l.setHanging(true); return l; }
    private Material mix(Material... m) { return m[r.nextInt(m.length)]; }
    private static double off(double a, double deg) { return Math.abs((a - deg + 540) % 360 - 180); }
    private static double deg(int x, int z) { return Math.toDegrees(Math.atan2(z, x)); }
    private static boolean stage(int x, int z) { double d = Math.hypot(x, z); return d >= 14.4 && d <= 21.6 && Math.abs(x) >= 3 && off(deg(x, z), 90) <= 57; }
    private static boolean garden(int x, int z) {
        double d = Math.hypot(x, z); if (d < 20.8 || d > D - 1.2) return false; int ax = Math.abs(x), az = Math.abs(z);
        if (Math.min(ax, az) <= 3) return false;                                            // cesty ke dveřím
        if (z > 0 && ax <= 13 && z >= 20 && z <= 25 || (z < 0 || ax > az) && Math.min(ax, az) <= 9 && Math.max(ax, az) >= 22 && Math.max(ax, az) <= 26) return Math.max(ax, az) > 26;   // brány
        return Math.hypot(x - 14, z + 15) > 5.6;                                                // vánoční strom
    }

    // ---------------- podlaha ----------------
    private void floor() {
        for (int x = -D; x <= D; x++) for (int z = -D; z <= D; z++) {
            double d = Math.hypot(x, z); int side = Math.min(Math.abs(x), Math.abs(z)), far = Math.max(Math.abs(x), Math.abs(z));
            if (d > D - 1 && !(side <= 2 && far <= D)) continue;
            double a = Math.atan2(z, x), n = noise(x, z), star = Math.abs(Math.cos((a - Math.PI / 2) * 2.5)); Material m;
            double g = d - 1.9 * tri(a, 8), e = d - 1.7 * tri(a + 0.2, 12) + n * 0.9;
            if (d < 0.9 + star * 2.1) m = Material.SHROOMLIGHT;                                    // svítící hvězda
            else if (d < 0.9 + star * 2.1 + 1.0) m = Material.WAXED_CUT_COPPER;
            else if (g < 5.6) m = (int) Math.floor((a + Math.PI) / (Math.PI / 8)) % 2 == 0 ? (n > 0.28 ? Material.STONE : Material.POLISHED_ANDESITE) : n > 0.25 ? Material.POLISHED_DEEPSLATE : Material.STONE;
            else if (g < 6.7) m = Material.POLISHED_BLACKSTONE_BRICKS;
            else if (side <= 2 && far > 17) m = side == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : n > 0.2 ? Material.PACKED_MUD : Material.MUD_BRICKS;
            else if (e < 8.6) m = Material.SMOOTH_RED_SANDSTONE;
            else if (e < 10.4) m = n > 0.15 ? Material.CUT_RED_SANDSTONE : Material.RED_SANDSTONE;
            else if (e < 12) m = n > 0 ? Material.TERRACOTTA : Material.ORANGE_TERRACOTTA;
            else if (e < 13.6) m = n > 0.1 ? Material.POLISHED_GRANITE : Material.GRANITE;
            else if (e < 15.4) m = n > 0.2 ? Material.STRIPPED_MANGROVE_WOOD : Material.MANGROVE_PLANKS;
            else if (e < 17.2) m = n > 0.1 ? Material.BROWN_TERRACOTTA : Material.PACKED_MUD;
            else if (e < 19) m = n > 0 ? Material.MUD_BRICKS : Material.PACKED_MUD;
            else if (e < 21) m = n > 0.1 ? Material.TERRACOTTA : Material.GRANITE;
            else m = n > 0.2 ? Material.COARSE_DIRT : n > -0.1 ? Material.RED_SAND : Material.RED_SANDSTONE;
            if (m == Material.RED_SAND) b.set(x, Y - 1, z, Material.RED_SANDSTONE);
            b.set(x, Y, z, m);
        }
    }

    // ---------------- vyvýšené pódium miniher ----------------
    private void stage() {
        for (int x = -22; x <= 22; x++) for (int z = 4; z <= 22; z++) {
            if (stage(x, z)) { double d = Math.hypot(x, z); boolean edge = !stage(x - 1, z) || !stage(x + 1, z) || !stage(x, z - 1) || !stage(x, z + 1);
                b.set(x, Y + 1, z, edge ? axis(Material.STRIPPED_MANGROVE_LOG, Axis.Y) : (d < 19.4 ? Material.MANGROVE_PLANKS : noise(x, z) > 0 ? Material.PACKED_MUD : Material.MUD_BRICKS).createBlockData()); continue; }
            // schůdek kolem pódia
            if (Math.abs(x) <= 2 || Math.hypot(x, z) > 20) continue;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (stage(x + o[0], z + o[1])) { b.set(x, Y + 1, z, Material.MANGROVE_SLAB); break; }
        }
    }

    // ---------------- svítící plošinky ----------------
    private void pad(double deg, int h) { pad((int) Math.floor(x(deg) + .5), (int) Math.floor(z(deg) + .5), h); }
    private void pad(int cx, int cz, int h) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { int m = Math.max(Math.abs(x), Math.abs(z)); boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
            b.set(cx + x, Y + h, cz + z, corner ? Material.CHISELED_POLISHED_BLACKSTONE : m == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : m == 1 ? Material.SHROOMLIGHT : Material.POLISHED_BLACKSTONE); }
    }
    private void pads() {
        for (double d : FRONT) pad(d, 1);
        pad(VIDRIFT, 0); pad(AI, 0); pad(REDSTONE, 0); pad(0, -17, 0);
        pad(17, 0, 0); pad(16, 6, 0); pad(16, -6, 0);
        for (int k = 0; k < 8; k++) { double a = Math.toRadians(22.5 + k * 45); int x = (int) Math.round(Math.cos(a) * 9.6), z = (int) Math.round(Math.sin(a) * 9.6);   // malé lampičky v podlaze
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + o[0], Y, z + o[1], Material.POLISHED_BLACKSTONE); b.set(x, Y, z, Material.SHROOMLIGHT); }
    }

    // ---------------- brány ----------------
    private int ux, uz;
    private int gx(int t, int k) { return ux * t + uz * k; } private int gz(int t, int k) { return uz * t + ux * k; }
    private void g(int t, int k, int y, Material m) { put(gx(t, k), y, gz(t, k), m); } private void g(int t, int k, int y, BlockData m) { put(gx(t, k), y, gz(t, k), m); }
    private Axis along() { return ux == 0 ? Axis.X : Axis.Z; } private Axis across() { return ux == 0 ? Axis.Z : Axis.X; }
    private void pillar(int t, int k, int h) {
        for (int dt = -1; dt <= 1; dt++) for (int dk = -1; dk <= 1; dk++) { boolean c = dt != 0 && dk != 0, mid = dt == 0 && dk == 0;
            g(t + dt, k + dk, 1, Material.POLISHED_BLACKSTONE_BRICKS); if (!c) g(t + dt, k + dk, 2, mid ? Material.POLISHED_BLACKSTONE_BRICKS : Material.POLISHED_BLACKSTONE_BRICK_SLAB);
            if (!c && !mid) g(t + dt, k + dk, h - 1, stair(Material.MANGROVE_STAIRS, face(-dt, -dk), true)); }
        for (int y = 3; y <= h; y++) g(t, k, y, y == 3 || y == h - 2 ? Material.WAXED_CUT_COPPER.createBlockData() : axis(Material.STRIPPED_MANGROVE_LOG, Axis.Y));
    }
    /** směr v souřadnicích brány -> světová strana */
    private BlockFace face(int dt, int dk) { int x = ux * dt + uz * dk, z = uz * dt + ux * dk; return x > 0 ? BlockFace.EAST : x < 0 ? BlockFace.WEST : z > 0 ? BlockFace.SOUTH : BlockFace.NORTH; }
    /** květy a lucerny visící z trámu */
    private void flora(int t, int k0, int k1, int y) {
        for (int k = k0; k <= k1; k++) { double q = r.nextDouble();
            if (q < 0.62) { int len = 1 + r.nextInt(3); for (int i = 0; i < len; i++) g(t, k, y - i, leaf(Material.CHERRY_LEAVES)); }
            else if (q < 0.76) g(t, k, y, leaf(Material.FLOWERING_AZALEA_LEAVES));
            else if (q < 0.86) { g(t, k, y, Material.IRON_CHAIN); g(t, k, y - 1, hang(Material.LANTERN)); } }
    }
    private void gates() {
        for (Lobby.Zone q : Lobby.ZONES) { ux = (int) Math.round(Math.cos(Math.toRadians(q.deg()))); uz = (int) Math.round(Math.sin(Math.toRadians(q.deg()))); if (uz == 1) continue;   // vepředu je velký krov
            int top = q.board() ? 14 : 10, t = 24;
            for (int s : new int[]{-6, 6}) pillar(t, s, top);
            for (int k = -8; k <= 8; k++) { g(t, k, top + 1, axis(Material.STRIPPED_MANGROVE_LOG, along())); if (Math.abs(k) < 6) g(t, k, top, k % 2 == 0 ? Material.MANGROVE_PLANKS : Material.STRIPPED_MANGROVE_WOOD); }
            for (int k = -7; k <= 7; k += 2) for (int dt = -3; dt <= 2; dt++) g(t + dt, k, top + 2, dt == -3 || dt == 2 ? stair(Material.MANGROVE_STAIRS, face(dt < 0 ? 1 : -1, 0), true) : axis(Material.STRIPPED_MANGROVE_LOG, across()));
            for (int k = -8; k <= 8; k++) { g(t - 2, k, top + 3, Material.WAXED_CUT_COPPER_SLAB); if (r.nextInt(3) > 0) g(t, k, top + 3, leaf(r.nextInt(4) == 0 ? Material.FLOWERING_AZALEA_LEAVES : Material.CHERRY_LEAVES)); }
            board(t, q.board() ? 6 : 6, q.board() ? 12 : 7, q.board() ? 13 : 9);
            flora(t - 1, -5, -5, top - 1); flora(t - 1, 5, 5, top - 1); flora(t, -8, -7, top); flora(t, 7, 8, top); flora(t + 1, -5, 5, top);
        }
    }
    /** cedule zavěšená mezi sloupky (na ní je nápis nebo žebříček) */
    private void board(int t, int y0, int y1, int hangTo) {
        for (int k = -5; k <= 5; k++) for (int y = y0 - 1; y <= y1 + 1; y++) { boolean fr = Math.abs(k) == 5 || y == y0 - 1 || y == y1 + 1;
            g(t, k, y, fr ? (Math.abs(k) == 5 ? axis(Material.STRIPPED_MANGROVE_LOG, Axis.Y) : slabOr(y == y0 - 1)) : Material.POLISHED_BLACKSTONE.createBlockData()); }
        for (int k : new int[]{-4, 4}) for (int y = y1 + 2; y <= hangTo; y++) g(t, k, y, Material.IRON_CHAIN);
    }
    private static BlockData slabOr(boolean bottom) { return bottom ? slabTop(Material.WAXED_CUT_COPPER_SLAB) : Material.WAXED_CUT_COPPER.createBlockData(); }

    // ---------------- krov nad pódiem s velkým nápisem SQUARESTAR ----------------
    private void truss() {
        ux = 0; uz = 1; int t = 22;
        for (int k : new int[]{-12, -6, 6, 12}) pillar(t, k, 9);
        for (int k = -14; k <= 14; k++) { g(t, k, 10, axis(Material.STRIPPED_MANGROVE_LOG, along())); g(t - 1, k, 10, k % 2 == 0 ? Material.MANGROVE_PLANKS : Material.STRIPPED_MANGROVE_WOOD); g(t + 1, k, 10, Material.MANGROVE_PLANKS);
            g(t - 2, k, 10, stair(Material.WAXED_CUT_COPPER_STAIRS, face(1, 0), true)); }
        for (int k = -13; k <= 13; k += 2) for (int dt = -1; dt <= 1; dt++) g(t + dt, k, 9, axis(Material.STRIPPED_MANGROVE_LOG, across()));
        board(t, 6, 7, 9);
        flora(t - 1, -11, -7, 8); flora(t - 1, 7, 11, 8); flora(t + 1, -14, -5, 8); flora(t + 1, 5, 14, 8); flora(t - 2, -14, -13, 9); flora(t - 2, 13, 14, 9);
    }

    // ---------------- ohniště ----------------
    private void fires() {
        for (int[] c : new int[][]{{10, 6}, {-10, 6}, {10, -6}, {-10, -6}}) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { boolean cor = x != 0 && z != 0; b.set(c[0] + x, Y, c[1] + z, Material.POLISHED_BLACKSTONE_BRICKS);
                b.set(c[0] + x, Y + 1, c[1] + z, x == 0 && z == 0 ? Material.MAGMA_BLOCK.createBlockData() : cor ? Material.POLISHED_BLACKSTONE_BRICK_SLAB.createBlockData() : stair(Material.POLISHED_BLACKSTONE_BRICK_STAIRS, x > 0 ? BlockFace.WEST : x < 0 ? BlockFace.EAST : z > 0 ? BlockFace.NORTH : BlockFace.SOUTH, false)); }
            b.set(c[0], Y + 2, c[1], Material.CAMPFIRE);
        }
    }

    // ---------------- domky po stranách pódia ----------------
    private void hut(int cx, int cz, boolean armory) {
        int s = cx > 0 ? -1 : 1;   // kterým směrem je náměstí
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 1; y <= 10; y++) if (Math.max(Math.abs(x), Math.abs(z)) <= 2 || y > 4) put(cx + x, y, cz + z, y == 1 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.AIR);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { boolean c = Math.abs(x) == 2 && Math.abs(z) == 2, wall = Math.max(Math.abs(x), Math.abs(z)) == 2; put(cx + x, 1, cz + z, wall ? Material.POLISHED_BLACKSTONE_BRICKS : Material.MANGROVE_PLANKS); if (!wall) continue;
            for (int y = 2; y <= 5; y++) { boolean door = x == 2 * s && z == 0 && y <= 3, win = !c && (x == 0 || z == 0) && y == 3 || !c && z == -2 && Math.abs(x) <= 1 && (y == 3 || y == 4);
                put(cx + x, y, cz + z, door ? Material.AIR.createBlockData() : c ? axis(Material.STRIPPED_MANGROVE_LOG, Axis.Y) : win ? Material.ORANGE_STAINED_GLASS.createBlockData() : y == 5 ? axis(Material.STRIPPED_MANGROVE_LOG, Math.abs(z) == 2 ? Axis.X : Axis.Z) : (noise(cx + x + y * 7, cz + z) > 0 ? Material.MUD_BRICKS : Material.PACKED_MUD).createBlockData()); } }
        put(cx, 5, cz, Material.SHROOMLIGHT); put(cx - s, 2, cz + 1, armory ? Material.ANVIL : Material.JUKEBOX); put(cx - s, 2, cz - 1, armory ? Material.SMITHING_TABLE : Material.NOTE_BLOCK);
        // stupňovitá měděná střecha
        for (int k = 0; k <= 3; k++) for (int x = -3 + k; x <= 3 - k; x++) for (int z = -3 + k; z <= 3 - k; z++) { if (Math.max(Math.abs(x), Math.abs(z)) != 3 - k) continue; Material st = r.nextInt(4) == 0 ? Material.WAXED_EXPOSED_CUT_COPPER_STAIRS : Material.WAXED_CUT_COPPER_STAIRS;
            if (k == 3) { put(cx, 9, cz, Material.WAXED_CUT_COPPER); put(cx, 10, cz, Material.SHROOMLIGHT); continue; }
            put(cx + x, 6 + k, cz + z, Math.abs(x) >= Math.abs(z) ? stair(st, x > 0 ? BlockFace.WEST : BlockFace.EAST, false) : stair(st, z > 0 ? BlockFace.NORTH : BlockFace.SOUTH, false)); }
    }

    // ---------------- skalní zahrady u skla ----------------
    private static int rock(int x, int z) { double d = Math.hypot(x, z); return Math.max(1, (int) Math.round((d - 20) / 2.9 + 1.1 * Math.sin(x / 2.7 + z / 4.1) + noise(x, z) * 0.7)); }
    private void gardens() {
        for (int x = -D; x <= D; x++) for (int z = -D; z <= D; z++) { if (!garden(x, z)) continue; int h = rock(x, z);
            for (int y = 0; y <= h; y++) { double n = noise(x + y * 31, z - y * 17); put(x, y, z, y == h ? (n > -0.28 ? Material.MOSS_BLOCK : Material.ROOTED_DIRT) : n > 0.2 ? Material.RED_SANDSTONE : n > -0.2 ? Material.TERRACOTTA : Material.PACKED_MUD); }
            int q = r.nextInt(20); if (q < 2) put(x, h + 1, z, leaf(Material.FLOWERING_AZALEA_LEAVES)); else if (q == 2) put(x, h + 1, z, leaf(Material.CHERRY_LEAVES)); else if (q < 7) put(x, h + 1, z, Material.SHORT_GRASS); else if (q == 7) put(x, h + 1, z, Material.ALLIUM); else if (q == 8) put(x, h + 1, z, Material.ORANGE_TULIP); else if (q == 9) put(x, h + 1, z, Material.PINK_TULIP); else if (q == 10) put(x, h + 1, z, Material.FERN); }
    }
    private void trees() {
        tree(-19, -18, 8, 4.3); tree(25, 9, 5, 2.8); tree(-25, 10, 5, 2.8); tree(24, -11, 6, 3.0); tree(-25, -10, 5, 2.8); tree(11, -26, 5, 2.6); tree(-12, -25, 5, 2.6);
    }
    private void tree(int cx, int cz, int h, double rad) {
        int g = garden(cx, cz) ? rock(cx, cz) : 0, R = (int) Math.ceil(rad);
        for (int x = -R; x <= R; x++) for (int y = -2; y <= 3; y++) for (int z = -R; z <= R; z++) { double e = (x * x + z * z) / (rad * rad) + (y - .4) * (y - .4) / (rad * rad * .42); if (e <= 1 - r.nextDouble() * 0.25) put(cx + x, g + h + y, cz + z, leaf(r.nextInt(7) == 0 ? Material.FLOWERING_AZALEA_LEAVES : Material.CHERRY_LEAVES)); }
        for (int y = 1; y <= h; y++) put(cx, g + y, cz, axis(Material.CHERRY_LOG, Axis.Y));
        if (rad > 4) for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { for (int y = 0; y <= 2 + r.nextInt(2); y++) put(cx + o[0], g + y, cz + o[1], axis(Material.CHERRY_LOG, Axis.Y)); put(cx + o[0] * 3, g + h - 3, cz + o[1] * 3, hang(Material.LANTERN)); put(cx + o[0] * 3, g + h - 2, cz + o[1] * 3, leaf(Material.CHERRY_LEAVES)); }
    }
    /** lavičky a truhlíky u promenády */
    private void details() {
        for (int[] c : new int[][]{{8, -14}, {-7, -15}}) { b.set(c[0], Y + 1, c[1], stair(Material.MANGROVE_STAIRS, BlockFace.NORTH, false)); b.set(c[0] + 1, Y + 1, c[1], stair(Material.MANGROVE_STAIRS, BlockFace.NORTH, false)); b.set(c[0] - 1, Y + 1, c[1], Material.POTTED_FLOWERING_AZALEA_BUSH); b.set(c[0] + 2, Y + 1, c[1], Material.LANTERN); }
        for (int s : new int[]{-3, 3}) { b.set(s, Y + 2, 15, Material.MANGROVE_FENCE); b.set(s, Y + 3, 15, Material.LANTERN); }
    }
}
