package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.*;

import java.util.List;
import java.util.Random;

/** Mars lobby: postaví se samo při prvním spuštění. */
public final class Lobby implements Listener {
    private final SquareStar pl;
    /** zvyš, když se změní stavba lobby – server ji pak sám přestaví */
    public static final int LOBBY_VER = 79;
    public static final int Y = 99; // podlaha náměstí
    public Lobby(SquareStar pl) { this.pl = pl; }

    public Location spawn() { return new Location(pl.mars, 0.5, Y + 1, 0.5, 0, 0); }

    public void ensureBuilt() {
        pl.mars.setSpawnLocation(0, Y + 1, 0);
        // lobby drž pořád načtenou, jinak by 3D nápis, raketa a NPC zmizely
        for (int cx = -8; cx <= 8; cx++) for (int cz = -8; cz <= 8; cz++) pl.mars.addPluginChunkTicket(cx, cz, pl);
        // nová verze lobby -> postavit znovu (přes starou), aby se objevily novinky na mapě
        var verKey = new org.bukkit.NamespacedKey("squarestar", "lobby_ver");
        int prevVer = pl.mars.getPersistentDataContainer().getOrDefault(verKey, org.bukkit.persistence.PersistentDataType.INTEGER, 0);
        boolean old = prevVer < LOBBY_VER;
        cleanBig = prevVer == 42 || prevVer == 43;
        if (old) pl.mars.getPersistentDataContainer().set(verKey, org.bukkit.persistence.PersistentDataType.INTEGER, LOBBY_VER);
        var domeKey = new org.bukkit.NamespacedKey("squarestar", "dome_ver");
        int dv = pl.mars.getPersistentDataContainer().getOrDefault(domeKey, org.bukkit.persistence.PersistentDataType.INTEGER, 0);
        if (!old && pl.mars.getBlockAt(0, Y, 0).getType() != Material.AIR && dv < 6) {
            pl.mars.getPersistentDataContainer().set(domeKey, org.bukkit.persistence.PersistentDataType.INTEGER, 6);
            pl.getLogger().info("Upravuji kopuli lobby...");
            if (dv < 2) upgradeDome(() -> pl.getLogger().info("Kopule hotova!")); else openDoors(() -> pl.getLogger().info("Vchody vraceny na puvodni velikost."));
        }
        if (old) pl.mars.getPersistentDataContainer().set(domeKey, org.bukkit.persistence.PersistentDataType.INTEGER, 6);
        if (!old && pl.mars.getBlockAt(0, Y, 0).getType() != Material.AIR) groundPass();
        if (!old && pl.mars.getBlockAt(0, Y, 0).getType() != Material.AIR) { spawnHolo(); pl.crates.placeBlocks(); pl.fx.spawnAll(); return; }
        pl.getLogger().info("Stavim Mars lobby...");
        build(() -> { pl.getLogger().info("Mars lobby hotova!"); spawnHolo(); pl.crates.placeBlocks(); pl.fx.spawnAll(); });
    }

    /** jednorázová oprava: lampy a věci, které visely ve vzduchu bez bloku pod sebou, dostanou základ; zmizí podstavce starých žebříčků */
    private void groundPass() {
        var key = new org.bukkit.NamespacedKey("squarestar", "ground_ver");
        var pdc = pl.mars.getPersistentDataContainer();
        if (pdc.getOrDefault(key, org.bukkit.persistence.PersistentDataType.INTEGER, 0) >= 1) return;
        pdc.set(key, org.bukkit.persistence.PersistentDataType.INTEGER, 1);
        World w = pl.mars; int fixed = 0;
        // podstavce starých žebříčků pryč (zůstane jen plochá podlaha)
        for (int[] p : new int[][]{{-14, 5}, {-9, 12}, {8, 12}, {13, 5}}) {
            w.getBlockAt(p[0], Y + 1, p[1]).setType(Material.AIR, false);
            w.getBlockAt(p[0], Y + 2, p[1]).setType(Material.AIR, false);
        }
        for (int x = -56; x <= 56; x++) for (int z = -56; z <= 56; z++) {
            if (x * x + z * z <= 19 * 19 || x * x + z * z > 56 * 56) continue;            // kopuli nechat
            for (int y = Y + 12; y >= Y + 1; y--) {
                Material m = w.getBlockAt(x, y, z).getType();
                boolean lamp = m == Material.SEA_LANTERN || m == Material.END_ROD || m == Material.POLISHED_BLACKSTONE_WALL || m == Material.IRON_BARS;
                if (!lamp || !w.getBlockAt(x, y - 1, z).getType().isAir()) continue;
                for (int yy = y - 1; yy >= Y - 14 && w.getBlockAt(x, yy, z).getType().isAir(); yy--) { w.getBlockAt(x, yy, z).setType(yy >= Y + 1 ? Material.POLISHED_BLACKSTONE_WALL : Material.POLISHED_BLACKSTONE, false); fixed++; }
                break;
            }
        }
        pl.getLogger().info("Lobby: doplneno " + fixed + " bloku pod visici lampy/stozary.");
    }

    private boolean cleanBig;
    static final int D = 18, DH = 28;
    /** vchod do kopule: 3 bloky široký, 5 vysoký (původní velikost) */
    static boolean door(int x, int y, int z) { return y <= 4 && (Math.abs(x) <= 1 || Math.abs(z) <= 1); }
    /** jednorázově: vchody 3x5 (původní velikost) a zacelení všech děr ve skle kopule (i po starém stromu) */
    private void openDoors(Runnable done) {
        U.BlockQueue.Builder b = pl.queue.builder(pl.mars);
        for (int x = -D; x <= D; x++) for (int y = 0; y <= DH; y++) for (int z = -D; z <= D; z++) {
            if (!inDomeShell(x, y, z, D, DH)) continue;
            Material m = pl.mars.getBlockAt(x, Y + 1 + y, z).getType();
            if (door(x, y, z)) { if (m == Material.LIGHT_BLUE_STAINED_GLASS) b.set(x, Y + 1 + y, z, Material.AIR); }
            else if (m.isAir()) b.set(x, Y + 1 + y, z, y > DH - 3 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_STAINED_GLASS);
        }
        b.submit(done);
    }
    /** skořápka půlelipsoidu o vodorovném poloměru d a výšce h (tloušťka 1 blok) */
    static boolean inDomeShell(int x, int y, int z, int d, int h) {
        double r2 = x * x + z * z;
        double out = r2 / (d * (double) d) + y * (double) y / (h * (double) h);
        double in = r2 / ((d - 1.0) * (d - 1.0)) + y * (double) y / ((h - 1.0) * (h - 1.0));
        return out <= 1 && in > 1;
    }
    /** jednorázově: stará nízká kopule (koule poloměr 18) -> vyšší kopule; smaže i díru po starém stromě */
    private void upgradeDome(Runnable done) {
        U.BlockQueue.Builder b = pl.queue.builder(pl.mars);
        for (int x = -D; x <= D; x++) for (int y = 0; y <= D; y++) for (int z = -D; z <= D; z++) {
            double dd = Math.sqrt(x * x + y * y + z * z);
            if (dd > D || dd <= D - 1 || inDomeShell(x, y, z, D, DH)) continue;
            Material m = pl.mars.getBlockAt(x, Y + 1 + y, z).getType();
            if (m == Material.LIGHT_BLUE_STAINED_GLASS || m == Material.SEA_LANTERN) b.set(x, Y + 1 + y, z, Material.AIR);
        }
        for (int x = -D; x <= D; x++) for (int y = 0; y <= DH; y++) for (int z = -D; z <= D; z++) {
            if (!inDomeShell(x, y, z, D, DH) || (door(x, y, z))) continue;
            b.set(x, Y + 1 + y, z, y > DH - 3 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_STAINED_GLASS);
        }
        b.submit(done);
    }

    public void build(Runnable done) {
        World w = pl.mars; Random r = new Random(42);
        U.BlockQueue.Builder b = pl.queue.builder(w);
        Material[] top = {Material.RED_SAND, Material.RED_SAND, Material.RED_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.TERRACOTTA, Material.BROWN_TERRACOTTA, Material.RED_SAND};
        int R = 55;
        if (cleanBig) {   // úklid velkého lobby (výtah, sopka, hangár, hory…) – vrací se původní lobby
            for (int x = -112; x <= 112; x++) for (int z = -112; z <= 112; z++) { double d = Math.sqrt(x * x + z * z); if (d <= R || d > 112) continue;
                for (int y = Y - 30; y <= Y + 152; y++) b.set(x, y, z, Material.AIR); }
        }
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > R) continue;
            int h;
            if (d <= 17) h = 0;
            else {
                double n = 1.6 * Math.sin(x / 6.0) + 1.4 * Math.cos(z / 8.0) + Math.sin((x + z) / 11.0);
                h = (int) Math.round(Math.max(-1, n) * Math.min(1, (d - 17) / 8.0));
            }
            int topY = Y + h;
            int bottom = Y - 5 - (int) ((R - d) / 6);
            for (int y = Math.min(bottom, topY - 4); y < topY; y++) b.set(x, y, z, y < topY - 2 ? (h > 8 && r.nextInt(5) == 0 ? Material.TERRACOTTA : Material.RED_SANDSTONE) : Material.RED_TERRACOTTA);
            b.set(x, topY, z, d <= 17 ? (d >= 15 ? Material.RED_NETHER_BRICKS : Material.SMOOTH_RED_SANDSTONE) : h > 14 ? (r.nextInt(3) == 0 ? Material.BROWN_TERRACOTTA : Material.RED_TERRACOTTA) : topMat(x, z));
            for (int y = topY + 1; y <= Y + 40; y++) b.set(x, y, z, Material.AIR);
        }
        // světla na náměstí
        for (int a = 0; a < 8; a++) {
            double ang = a * Math.PI / 4;
            b.set((int) Math.round(Math.cos(ang) * 11), Y, (int) Math.round(Math.sin(ang) * 11), Material.SEA_LANTERN);
        }
        // skleněná kopule s 4 vchody (vyšší: poloměr 18, výška 28 – vejde se vánoční strom)
        for (int x = -D; x <= D; x++) for (int y = 0; y <= DH; y++) for (int z = -D; z <= D; z++) {
            if (!inDomeShell(x, y, z, D, DH)) continue;
            if (door(x, y, z)) continue;
            b.set(x, Y + 1 + y, z, y > DH - 3 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_STAINED_GLASS);
        }
        // kameny
        for (int i = 0; i < 16; i++) {
            double ang = r.nextDouble() * Math.PI * 2, dist = 22 + r.nextInt(28);
            int cx = (int) (Math.cos(ang) * dist), cz = (int) (Math.sin(ang) * dist), rr = 1 + r.nextInt(2);
            b.sphere(cx, Y + 1, cz, rr, p -> b.set(p[0], p[1], p[2], r.nextBoolean() ? Material.BLACKSTONE : Material.BASALT));
        }
        // stará raketa u spawnu pryč (od 4.6.105 je na vlastním ostrově na jihu)
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (x * x + z * z <= 26) { for (int y = 1; y <= 34; y++) b.set(32 + x, Y + y, 30 + z, Material.AIR); b.set(32 + x, Y, 30 + z, Material.RED_SAND); }
        decorate(b, r);
        castleIsland(b, r);
        clearIslands(b);   // ostrovy miniher zrušeny (4.6.102)
        megaIsland(b, r);     // jeden obří ostrov kolem celého lobby
        mountains(b, r);      // marsovské hory s rudami
        rocketIsland(b, r);   // až po úklidu ostrovů
        mineIsland(b, r);     // Doly (sever) s velkou bránou a golemy
        labIsland(b, r);      // Laboratoře (severozápad)
        bridgeTo(b, 86, 0, 23);    // cesta k hradu (východ)
        bridgeTo(b, RKX, RKZ, 21); // cesta k raketovému ostrovu (jih)
        earth(b);
        b.submit(done);
    }

    /** Vylepšení lobby: mozaika náměstí, cesty s lampami, krystalové věže, moduly základny, radar, solární pole. */
    private void decorate(U.BlockQueue.Builder b, java.util.Random r) {
        // mozaika náměstí: soustředné kruhy, 8 paprsků a hvězda uprostřed
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 14.5) continue;
            double ang = Math.toDegrees(Math.atan2(z, x)); if (ang < 0) ang += 360;
            boolean spoke = d > 3 && d < 14 && (Math.abs(ang % 45) < 3 || Math.abs(ang % 45) > 42);
            Material m = null;
            if (Math.abs(d - 6) < 0.5 || Math.abs(d - 13) < 0.5) m = Material.POLISHED_BLACKSTONE_BRICKS;
            else if (spoke) m = ((int) d % 3 == 0) ? Material.OCHRE_FROGLIGHT : Material.CUT_RED_SANDSTONE;
            else if (d < 3) { double a5 = Math.abs(Math.cos(Math.atan2(z, x) * 2.5)); m = d < 1.2 + a5 * 1.8 ? Material.GOLD_BLOCK : Material.ORANGE_GLAZED_TERRACOTTA; }
            if (m != null) b.set(x, Y, z, m);
        }
        // 4 cesty od vchodů ven, lampy po stranách
        for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int t = 18; t <= 44; t++) for (int w2 = -1; w2 <= 1; w2++) {
                int x = dir[0] * t + dir[1] * w2, z = dir[1] * t + dir[0] * w2;
                b.set(x, Y, z, w2 == 0 ? Material.POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
                for (int y = 1; y <= 3; y++) b.set(x, Y + y, z, Material.AIR);
            }
            for (int t = 20; t <= 44; t += 6) for (int side : new int[]{-2, 2}) {
                int x = dir[0] * t + dir[1] * side, z = dir[1] * t + dir[0] * side;
                b.fill(x, Y - 8, z, x, Y, z, Material.POLISHED_BLACKSTONE);   // pevný základ, ať lampa nevisí ve vzduchu
                b.fill(x, Y + 1, z, x, Y + 3, z, Material.POLISHED_BLACKSTONE_WALL);
                b.set(x, Y + 4, z, Material.SEA_LANTERN);
            }
        }
        // krystalové věže (6 kolem kopule)
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + Math.toRadians(15);
            int cx = (int) Math.round(Math.cos(a) * 30), cz = (int) Math.round(Math.sin(a) * 30);
            int hgt = 7 + r.nextInt(6);
            for (int y = 0; y < hgt; y++) {
                int rad = Math.max(0, 2 - y * 3 / hgt);
                for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++)
                    if (dx * dx + dz * dz <= rad * rad + 1) b.set(cx + dx, Y + 1 + y, cz + dz, y % 3 == 0 ? Material.AMETHYST_BLOCK : Material.PURPLE_STAINED_GLASS);
            }
            b.set(cx, Y + 1 + hgt, cz, Material.END_ROD);
            for (int k = 0; k < 4; k++) b.set(cx + r.nextInt(5) - 2, Y + 1, cz + r.nextInt(5) - 2, Material.AMETHYST_CLUSTER);
        }
        // moduly základny (malé kopule s okny)
        for (int[] m : new int[][]{{-14, -40}, {-30, -26}, {36, -14}}) {
            for (int x = -4; x <= 4; x++) for (int y = 0; y <= 4; y++) for (int z = -4; z <= 4; z++) {
                double d = Math.sqrt(x * x + y * y + z * z);
                if (d > 4.3 || d <= 3.3) continue;
                b.set(m[0] + x, Y + 1 + y, m[1] + z, y == 2 && (x == 0 || z == 0) ? Material.LIGHT_BLUE_STAINED_GLASS : y == 4 ? Material.SEA_LANTERN : Material.WHITE_CONCRETE);
            }
            b.fill(m[0] - 1, Y + 1, m[1] - 4, m[0] + 1, Y + 2, m[1] - 4, Material.AIR);
        }
        // radar (talíř na stožáru)
        int dx0 = 26, dz0 = -34;
        b.fill(dx0, Y + 1, dz0, dx0, Y + 8, dz0, Material.IRON_BARS);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (x * x + z * z <= 10) b.set(dx0 + x, Y + 9 + (x * x + z * z) / 5, dz0 + z, Material.WHITE_CONCRETE);
        b.set(dx0, Y + 10, dz0, Material.REDSTONE_LAMP); b.set(dx0, Y + 11, dz0, Material.REDSTONE_BLOCK);
        // solární pole
        for (int row = 0; row < 3; row++) for (int col = 0; col < 5; col++) {
            int x = -44 + col * 3, z = 8 + row * 4;
            b.set(x, Y + 1, z, Material.IRON_BARS);
            b.fill(x - 1, Y + 2, z - 1, x + 1, Y + 2, z + 1, Material.DAYLIGHT_DETECTOR);
        }
        // ---- v4.1: krátery, skleník, vlajky, balvany, žhnoucí praskliny, podstavce žebříčků ----
        for (int[] c : new int[][]{{-26, 36, 6}, {40, 24, 5}, {-42, -12, 5}, {14, -46, 4}, {40, -30, 4}}) {
            int cx = c[0], cz = c[1], rc = c[2];
            for (int x = -rc - 2; x <= rc + 2; x++) for (int z = -rc - 2; z <= rc + 2; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= rc) {
                    int depth = (int) Math.round((1 - (d / rc) * (d / rc)) * 3) + 1;
                    for (int y = Y - depth + 1; y <= Y + 4; y++) b.set(cx + x, y, cz + z, Material.AIR);
                    b.set(cx + x, Y - depth, cz + z, d < 1.5 ? Material.MAGMA_BLOCK : d < rc * 0.5 ? Material.BLACKSTONE : Material.BROWN_TERRACOTTA);
                    if (d < 1) b.set(cx + x, Y - depth + 1, cz + z, Material.AMETHYST_CLUSTER);
                } else if (d <= rc + 1.6) { b.set(cx + x, Y + 1, cz + z, Material.RED_TERRACOTTA); if (r.nextInt(4) == 0) b.set(cx + x, Y + 2, cz + z, Material.RED_SAND); }
            }
        }
        // skleník (zelená kopule – „první zahrada na Marsu")
        int gx = 26, gz = 36;
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 6.5) continue;
            b.set(gx + x, Y, gz + z, d > 5.5 ? Material.POLISHED_BLACKSTONE : (x + z) % 4 == 0 ? Material.MOSS_BLOCK : Material.GRASS_BLOCK);
            for (int y = 1; y <= 6; y++) b.set(gx + x, Y + y, gz + z, Material.AIR);
        }
        for (int x = -6; x <= 6; x++) for (int y = 0; y <= 6; y++) for (int z = -6; z <= 6; z++) {
            double d = Math.sqrt(x * x + y * y + z * z);
            if (d <= 6.5 && d > 5.6) b.set(gx + x, Y + 1 + y, gz + z, y % 3 == 0 ? Material.WHITE_CONCRETE : Material.LIGHT_GRAY_STAINED_GLASS);
        }
        b.fill(gx - 1, Y + 1, gz - 6, gx + 1, Y + 3, gz - 6, Material.AIR);   // vchod směrem k náměstí
        b.fill(gx, Y + 1, gz, gx, Y + 3, gz, Material.OAK_LOG);
        for (int x = -2; x <= 2; x++) for (int y = 3; y <= 5; y++) for (int z = -2; z <= 2; z++) if (Math.abs(x) + Math.abs(z) + (y - 3) <= 3 && !(x == 0 && z == 0 && y == 3)) b.set(gx + x, Y + y, gz + z, Material.AZALEA_LEAVES);
        Material[] fl = {Material.POPPY, Material.DANDELION, Material.CORNFLOWER, Material.ALLIUM, Material.FERN, Material.SHORT_GRASS};
        for (int i = 0; i < 18; i++) { int x = r.nextInt(9) - 4, z = r.nextInt(9) - 4; if (Math.abs(x) + Math.abs(z) > 1) b.set(gx + x, Y + 1, gz + z, fl[r.nextInt(fl.length)]); }
        b.set(gx, Y + 6, gz, Material.SEA_LANTERN);
        // vlajky SquareStar u každého východu
        for (int[] f : new int[][]{{3, 18, 1, 0}, {-3, -18, -1, 0}, {18, -3, 0, -1}, {-18, 3, 0, 1}}) {
            b.fill(f[0], Y + 1, f[1], f[0], Y + 6, f[1], Material.IRON_BARS);
            b.set(f[0], Y + 7, f[1], Material.END_ROD);
            for (int k = 1; k <= 3; k++) for (int y = 4; y <= 6; y++)
                b.set(f[0] + f[2] * k, Y + y, f[1] + f[3] * k, y == 5 && k == 2 ? Material.GOLD_BLOCK : (y + k) % 2 == 0 ? Material.RED_CONCRETE : Material.ORANGE_CONCRETE);
        }
        // balvany v krajině
        Material[] rock = {Material.TUFF, Material.BLACKSTONE, Material.RED_TERRACOTTA, Material.BROWN_TERRACOTTA, Material.BASALT};
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 22 + r.nextDouble() * 26;
            int cx = (int) (Math.cos(a) * d), cz = (int) (Math.sin(a) * d);
            if (Math.abs(cx) <= 4 || Math.abs(cz) <= 4) continue;   // ne na cestách
            int rr = 1 + r.nextInt(2);
            for (int x = -rr; x <= rr; x++) for (int y = 0; y <= rr; y++) for (int z = -rr; z <= rr; z++)
                if (x * x + y * y * 2 + z * z <= rr * rr + 1) b.set(cx + x, Y + 1 + y, cz + z, rock[r.nextInt(rock.length)]);
        }
        // žhnoucí praskliny v zemi
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + i * 90 + r.nextInt(20) - 10);
            double x = Math.cos(a) * 20, z = Math.sin(a) * 20;
            for (int k = 0; k < 22; k++) {
                a += (r.nextDouble() - 0.5) * 0.5;
                x += Math.cos(a); z += Math.sin(a);
                b.set((int) x, Y, (int) z, k % 5 == 0 ? Material.SHROOMLIGHT : Material.MAGMA_BLOCK);
            }
        }
    }

    // ================= v5: „VAU“ lobby =================
    private void grand(U.BlockQueue.Builder b, java.util.Random r) {
        // --- cesty prodloužené až k atrakcím + obří prstencové brány ---
        for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int t = 44; t <= 78; t++) for (int w2 = -1; w2 <= 1; w2++) { int x = dir[0] * t + dir[1] * w2, z = dir[1] * t + dir[0] * w2;
                b.set(x, Y, z, w2 == 0 ? Material.POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS); for (int y = 1; y <= 4; y++) b.set(x, Y + y, z, Material.AIR); }
            for (int t = 50; t <= 78; t += 7) for (int side : new int[]{-2, 2}) { int x = dir[0] * t + dir[1] * side, z = dir[1] * t + dir[0] * side;
                b.fill(x, Y - 6, z, x, Y, z, Material.POLISHED_BLACKSTONE); b.fill(x, Y + 1, z, x, Y + 3, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 4, z, Material.SEA_LANTERN); }
            // brána: kruh o poloměru 7 kolmo na cestu
            int gt = 47; Material[] ring = {Material.LIGHT_BLUE_STAINED_GLASS, Material.CYAN_STAINED_GLASS, Material.PURPLE_STAINED_GLASS, Material.MAGENTA_STAINED_GLASS};
            for (int a = 0; a < 360; a += 2) { double rad = Math.toRadians(a);
                for (double rr = 6.2; rr <= 7.6; rr += 0.7) { int u = (int) Math.round(Math.cos(rad) * rr), v = (int) Math.round(Math.sin(rad) * rr) + 7;
                    if (v < 0) continue; int x = dir[0] * gt + dir[1] * u, z = dir[1] * gt + dir[0] * u;
                    b.set(x, Y + 1 + v, z, a % 30 == 0 ? Material.SEA_LANTERN : rr > 7 ? Material.POLISHED_BLACKSTONE : ring[(a / 90) % 4]); } }
        }
        // --- východ: vesmírný výtah (věž do nebe) ---
        int ex = 72, ez = 0;
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) { double d = Math.hypot(x, z); if (d > 6.5) continue;
            b.set(ex + x, Y, ez + z, d > 5.5 ? Material.YELLOW_CONCRETE : (x + z) % 2 == 0 ? Material.WHITE_CONCRETE : Material.LIGHT_GRAY_CONCRETE); for (int y = 1; y <= 4; y++) b.set(ex + x, Y + y, ez + z, Material.AIR); }
        for (int y = 1; y <= 150; y++) {
            for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) b.set(ex + c[0], Y + y, ez + c[1], y % 10 == 0 ? Material.SEA_LANTERN : Material.IRON_BLOCK);
            if (y % 5 == 0) for (int k = -1; k <= 1; k++) { b.set(ex + k, Y + y, ez - 2, Material.IRON_BARS); b.set(ex + k, Y + y, ez + 2, Material.IRON_BARS); b.set(ex - 2, Y + y, ez + k, Material.IRON_BARS); b.set(ex + 2, Y + y, ez + k, Material.IRON_BARS); }
            if (y % 30 == 0) for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) { double d = Math.hypot(x, z); if (d > 6.5 || d < 3) continue;
                b.set(ex + x, Y + y, ez + z, d > 5.6 ? Material.CYAN_STAINED_GLASS : Material.WHITE_CONCRETE); if (d > 5.6 && (x + z) % 3 == 0) b.set(ex + x, Y + y + 1, ez + z, Material.END_ROD); }
        }
        b.set(ex, Y + 151, ez, Material.BEACON); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) b.set(ex + x, Y + 150, ez + z, Material.IRON_BLOCK);
        // --- západ: hangár s přistálou vesmírnou lodí ---
        int hx = -70, hz = 0;
        for (int x = -12; x <= 12; x++) for (int z = -10; z <= 10; z++) { b.set(hx + x, Y, hz + z, (x + z) % 2 == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE); for (int y = 1; y <= 13; y++) b.set(hx + x, Y + y, hz + z, Material.AIR); }
        for (int x = -12; x <= 12; x++) for (int y = 0; y <= 12; y++) { double arch = Math.sqrt(Math.max(0, 1 - (x / 12.5) * (x / 12.5))) * 12; if (y > arch || y < arch - 1.2) continue;
            for (int z = -10; z <= 10; z++) if (z != 10 || y > 7 || Math.abs(x) > 6) b.set(hx + x, Y + 1 + y, hz + z, z % 4 == 0 ? Material.LIGHT_GRAY_CONCRETE : (y > 9 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE)); }
        for (int x = -6; x <= 6; x++) for (int y = 0; y <= 7; y++) b.set(hx + x, Y + 1 + y, hz + 10, Material.AIR);   // vrata k cestě
        // loď: trup, kokpit, křídla, motory
        for (int z = -7; z <= 6; z++) { int rr = z > 3 ? 7 - z : 2; for (int x = -rr; x <= rr; x++) for (int y = 0; y <= rr; y++) if (x * x + y * y <= rr * rr + 1)
            b.set(hx + x, Y + 2 + y, hz + z, y == rr && z > 2 ? Material.LIGHT_BLUE_STAINED_GLASS : (z % 3 == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE)); }
        for (int x = -8; x <= 8; x++) for (int z = -5; z <= -1; z++) if (Math.abs(x) > 2 && Math.abs(x) - 2 <= z + 6) b.set(hx + x, Y + 3, hz + z, Material.LIGHT_GRAY_CONCRETE);
        for (int s2 : new int[]{-1, 1}) { b.set(hx + s2, Y + 3, hz - 8, Material.SHROOMLIGHT); b.set(hx + s2 * 6, Y + 3, hz - 5, Material.SEA_LANTERN); b.fill(hx + s2 * 2, Y + 1, hz - 3, hx + s2 * 2, Y + 1, hz - 3, Material.IRON_BLOCK); }
        // --- jih: sopka Olympus s lávou ---
        int vx = 0, vz = 86, VR = 26, VH = 48;
        for (int x = -VR; x <= VR; x++) for (int z = -VR; z <= VR; z++) { double d = Math.hypot(x, z); if (d > VR) continue;
            int hh = (int) Math.round(VH * Math.pow(1 - d / VR, 1.15)); if (d < 4) hh = VH - 6;
            for (int y = 0; y <= hh; y++) b.set(vx + x, Y + 1 + y, vz + z, y == hh ? (d < 5 ? Material.LAVA : r.nextInt(6) == 0 ? Material.MAGMA_BLOCK : Material.RED_TERRACOTTA) : y > hh - 3 ? Material.BLACKSTONE : Material.BASALT);
            if (d < 4) b.set(vx + x, Y + 1 + hh - 1, vz + z, Material.MAGMA_BLOCK); }
        // lávový proud dolů po svahu (k náměstí) – za sklem, aby nic nezapálil
        for (int t = 5; t <= VR; t++) { int z = vz - t; int hh = (int) Math.round(VH * Math.pow(1 - t / (double) VR, 1.15)); b.set(vx + 6, Y + 1 + hh, z, Material.MAGMA_BLOCK); b.set(vx + 6, Y + 2 + hh, z, Material.ORANGE_STAINED_GLASS); }
        // --- sever: krystalový kaňon a plovoucí ostrovy s ledopády ---
        for (int i = 0; i < 14; i++) { int cx = -18 + r.nextInt(36), cz = -60 - r.nextInt(22), hgt = 8 + r.nextInt(16);
            if (Math.abs(cx) <= 4) cx += cx < 0 ? -5 : 5;
            Material cm = i % 3 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS : i % 3 == 1 ? Material.PURPLE_STAINED_GLASS : Material.AMETHYST_BLOCK;
            for (int y = 0; y < hgt; y++) { int rad = Math.max(0, 2 - y * 3 / hgt); for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) if (dx * dx + dz * dz <= rad * rad + 1) b.set(cx + dx, Y + 1 + y, cz + dz, cm); }
            b.set(cx, Y + 1 + hgt, cz, Material.END_ROD); }
        int[][] isl = {{-20, -60, 34, 7}, {18, -66, 44, 6}, {0, -84, 56, 9}, {-34, -40, 26, 5}};
        for (int[] is : isl) {
            for (int x = -is[3]; x <= is[3]; x++) for (int z = -is[3]; z <= is[3]; z++) { double d = Math.hypot(x, z) / is[3]; if (d > 1) continue;
                int dep = (int) Math.round((1 - d) * is[3] * 0.9) + 1;
                for (int y = 0; y < dep; y++) b.set(is[0] + x, Y + is[2] - y, is[1] + z, y == 0 ? (d < 0.6 ? Material.MOSS_BLOCK : Material.RED_SAND) : y == dep - 1 ? Material.AMETHYST_BLOCK : Material.RED_TERRACOTTA);
                if (y0(d) && r.nextInt(5) == 0) b.set(is[0] + x, Y + is[2] + 1, is[1] + z, r.nextBoolean() ? Material.AMETHYST_CLUSTER : Material.SHORT_GRASS); }
            // ledopád z okraje ostrova až na zem
            int fx = is[0] + is[3] - 1, fz = is[1];
            for (int y = Y + 1; y <= Y + is[2]; y++) { b.set(fx, y, fz, Material.LIGHT_BLUE_STAINED_GLASS); if (y % 3 == 0) b.set(fx + 1, y, fz, Material.BLUE_ICE); }
            b.set(is[0], Y + is[2] + 1, is[1], Material.SEA_LANTERN);
        }
        // --- neonová jednokolejka kolem lobby (poloměr 40, výška +9) ---
        for (int a = 0; a < 3600; a += 3) { double rad = Math.toRadians(a / 10.0); int x = (int) Math.round(Math.cos(rad) * 40), z = (int) Math.round(Math.sin(rad) * 40);
            b.set(x, Y + 9, z, Material.SMOOTH_QUARTZ_SLAB); }
        for (int a = 0; a < 360; a += 6) { double rad = Math.toRadians(a); int x = (int) Math.round(Math.cos(rad) * 41), z = (int) Math.round(Math.sin(rad) * 41);
            b.set(x, Y + 9, z, a % 12 == 0 ? Material.MAGENTA_STAINED_GLASS : Material.CYAN_STAINED_GLASS); }
        for (int a = 7; a < 360; a += 30) { double rad = Math.toRadians(a); int x = (int) Math.round(Math.cos(rad) * 40), z = (int) Math.round(Math.sin(rad) * 40);
            boolean hit = false; for (int[] o : new int[][]{{-14, -40}, {-30, -26}, {36, -14}, {26, -34}, {26, 36}, {32, 30}, {40, 24}}) if (Math.hypot(x - o[0], z - o[1]) < 8) hit = true;
            if (hit) continue;
            b.fill(x, Y - 4, z, x, Y + 8, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 8, z, Material.POLISHED_BLACKSTONE); }
    }
    private static boolean y0(double d) { return d < 0.85; }

    /** marsovský hrad (severovýchod): hradby, 4 kulaté věže, hlavní věž s majákem, lávový příkop, trůnní sál */
    /** ostrovy miniher kolem lobby: most z lobby, na ostrově stavba podle hry a portál (vlezeš = jdeš hrát) */
    public static final Object[][] ISLES = {
            {"BEDWARS", "&c&l🛏 BEDWARS", 45, Material.RED_STAINED_GLASS, Material.RED_CONCRETE},
            {"SKYWARS", "&e&l🏹 SKYWARS", 90, Material.YELLOW_STAINED_GLASS, Material.GRASS_BLOCK},
            {"SPLEEF", "&b&l❄ SPLEEF", 135, Material.LIGHT_BLUE_STAINED_GLASS, Material.SNOW_BLOCK},
            {"PARKOUR", "&a&l🏃 PARKOUR", 180, Material.LIME_STAINED_GLASS, Material.LIME_CONCRETE},
            {"MARSCITY", "&d&l🚀 MARS CITY", 225, Material.MAGENTA_STAINED_GLASS, Material.WHITE_CONCRETE},
            {"SKI", "&f&l⛷ LYŽE", 270, Material.WHITE_STAINED_GLASS, Material.SNOW_BLOCK},
            {"UHCRUN", "&6&l⚔ UHC RUN", 315, Material.ORANGE_STAINED_GLASS, Material.GRASS_BLOCK}};
    public static final int ISLE_D = 84, ISLE_R = 13;
    public static int[] isleCenter(int i) { double a = Math.toRadians((int) ISLES[i][2]); return new int[]{(int) Math.round(Math.cos(a) * ISLE_D), (int) Math.round(Math.sin(a) * ISLE_D)}; }
    public static final int RKX = 0, RKZ = -92, MNX = 0, MNZ = 96, LBX = -74, LBZ = 74;
    /** plovoucí ostrov: skalní spodek s magmatem, rovný vršek, vyčištěný prostor nad ním */
    private void island(U.BlockQueue.Builder b, java.util.Random r, int cx, int cz, int R, Material top, Material edge) {
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z) / R; if (d > 1) continue;
            int dep = (int) Math.round((1 - d) * 24 + r.nextInt(3));
            for (int y = 1; y <= dep; y++) b.set(cx + x, Y - y, cz + z, y > dep - 2 ? Material.MAGMA_BLOCK : r.nextInt(5) == 0 ? Material.BLACKSTONE : Material.RED_SANDSTONE);
            b.set(cx + x, Y, cz + z, d > 0.88 ? edge : top);
            for (int y = 1; y <= 40; y++) b.set(cx + x, Y + y, cz + z, Material.AIR); }
    }
    /** most z okraje lobby (r=54) k ostrovu, libovolný směr, bez děr */
    private void bridgeTo(U.BlockQueue.Builder b, int tx, int tz, int stopR) {
        double len = Math.hypot(tx, tz), ux = tx / len, uz = tz / len, px = -uz, pz = ux;
        for (double t = 40; t <= len - stopR + 1; t += 0.3) for (double w2 = -6.0; w2 <= 6.0; w2 += 0.3) {   // široký koridor: srovná terén kolem cesty, žádné příkopy ani jámy kolem lamp
            if (Math.abs(w2) <= 2.4) continue;
            int x = (int) Math.round(ux * t + px * w2), z = (int) Math.round(uz * t + pz * w2);
            for (int y = 1; y <= 45; y++) b.set(x, Y + y, z, Material.AIR);
            for (int y = 1; y <= 4; y++) b.set(x, Y - y, z, Material.RED_SANDSTONE);
            b.set(x, Y, z, topMat(x, z)); }
        for (double t = 40; t <= len - stopR + 1; t += 0.3) for (double w2 = -2.4; w2 <= 2.4; w2 += 0.3) {
            int x = (int) Math.round(ux * t + px * w2), z = (int) Math.round(uz * t + pz * w2); boolean side = Math.abs(w2) > 1.8;
            b.set(x, Y, z, side ? Material.POLISHED_BLACKSTONE_BRICKS : Math.abs(w2) < 0.4 ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE);
            for (int y = 1; y <= 45; y++) b.set(x, Y + y, z, Material.AIR);
            for (int y = 1; y <= 4; y++) b.set(x, Y - y, z, Material.RED_SANDSTONE);   // podloží, ať cesta nevisí
            if (side && Math.abs(w2) > 2.1 && Math.abs(t % 8) < 0.3) { b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.LANTERN); } }   // jen sloupky s lucernou, bez souvislého plotu
    }
    /** DOLY: hora s rudami, obří brána (padací mříž se zvedne, když přijdeš), chodba s kolejemi do jeskyně s lávou a ametysty */
    private void mineIsland(U.BlockQueue.Builder b, java.util.Random r) {
        int cx = MNX, cz = MNZ, R = 24;
        island(b, r, cx, cz, R, Material.RED_SAND, Material.RED_TERRACOTTA);
        bridgeTo(b, cx, cz, R);
        Material[] ores = {Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.GOLD_ORE, Material.REDSTONE_ORE, Material.LAPIS_ORE, Material.DIAMOND_ORE, Material.EMERALD_ORE};
        int hx = cx, hz = cz + 6;   // hora za bránou (brána na jižní straně, k lobby)
        for (int x = -19; x <= 19; x++) for (int z = -16; z <= 16; z++) { double d = Math.hypot(x, z * 1.15) / 19; if (d > 1) continue;
            int h = (int) Math.round((1 - d * d) * 24);
            for (int y = 1; y <= h; y++) { Material m = y == h && r.nextInt(3) == 0 ? Material.RED_TERRACOTTA : r.nextInt(14) == 0 ? ores[r.nextInt(ores.length)] : r.nextInt(5) == 0 ? Material.ORANGE_TERRACOTTA : r.nextInt(6) == 0 ? Material.BROWN_TERRACOTTA : r.nextInt(4) == 0 ? Material.RED_SANDSTONE : Material.TERRACOTTA;
                b.set(hx + x, Y + y, hz + z, m); } }
        // chodba (5 široká, 6 vysoká) od brány na jih dovnitř hory
        int gz = hz - 15;   // čelo hory
        for (int z = gz - 1; z <= hz - 2; z++) for (int x = -3; x <= 3; x++) for (int y = 1; y <= 7; y++) {
            boolean wall = Math.abs(x) == 3 || y == 7;
            b.set(hx + x, Y + y, z, wall ? (r.nextInt(9) == 0 ? ores[r.nextInt(ores.length)] : r.nextInt(3) == 0 ? Material.RED_SANDSTONE : Material.TERRACOTTA) : Material.AIR); }
        for (int z = gz; z <= hz + 7; z++) { b.set(hx, Y, z, Material.SMOOTH_RED_SANDSTONE); b.set(hx, Y + 1, z, Material.RAIL); if ((z - gz) % 5 == 0) { for (int y = 1; y <= 6; y++) { b.set(hx - 2, Y + y, z, Material.STRIPPED_SPRUCE_LOG); b.set(hx + 2, Y + y, z, Material.STRIPPED_SPRUCE_LOG); }
            for (int x = -2; x <= 2; x++) b.set(hx + x, Y + 6, z, Material.STRIPPED_SPRUCE_LOG); b.set(hx, Y + 5, z, Material.LANTERN); } }
        // jeskyně na konci
        int jz = hz - 2;
        for (int x = -8; x <= 8; x++) for (int z = -1; z <= 10; z++) for (int y = 0; y <= 9; y++) { double d = Math.hypot(x / 8.0, Math.hypot((z - 5) / 6.0, (y - 3) / 6.0)); if (d > 1) continue;
            b.set(hx + x, Y + y, jz + z, y == 0 ? Material.RED_SANDSTONE : Material.AIR); }
        for (int x = -3; x <= 0; x++) for (int z = 5; z <= 8; z++) b.set(hx + x + 4, Y, jz + z, Material.LAVA);
        for (int[] a : new int[][]{{-6, 4, 1}, {-5, 7, 1}, {6, 2, 2}, {-4, 9, 3}}) { b.set(hx + a[0], Y + a[2], jz + a[1], Material.AMETHYST_BLOCK); b.set(hx + a[0], Y + a[2] + 1, jz + a[1], Material.AMETHYST_CLUSTER); }
        b.set(hx - 5, Y + 1, jz + 2, Material.CHEST); b.set(hx + 5, Y + 1, jz + 8, Material.GLOW_LICHEN.isBlock() ? Material.SHROOMLIGHT : Material.SHROOMLIGHT); b.set(hx, Y + 6, jz + 5, Material.SHROOMLIGHT);
        // obří brána: rám z hlubinné břidlice, padací mříž (otevírá se za běhu)
        for (int x = -5; x <= 5; x++) for (int y = 0; y <= 10; y++) { boolean frame = Math.abs(x) >= 4 || y >= 9;
            if (frame) b.set(hx + x, Y + y, gz - 1, (y == 10 || Math.abs(x) == 5) ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_BRICKS); }
        for (int x = -3; x <= 3; x++) for (int y = 1; y <= 8; y++) b.set(hx + x, Y + y, gz - 1, Material.IRON_BARS);
        b.set(hx - 4, Y + 11, gz - 1, Material.LANTERN); b.set(hx + 4, Y + 11, gz - 1, Material.LANTERN);
        for (int x = -2; x <= 2; x++) b.set(hx + x, Y + 10, gz - 2, Material.CHISELED_DEEPSLATE);
        // kolejnice s vozíkem před branou + vytěžené rudy
        for (int[] o : new int[][]{{-9, -4}, {9, -4}, {-12, 0}, {12, 1}}) { b.set(hx + o[0], Y + 1, gz + o[1] - 6, ores[r.nextInt(ores.length)]); b.set(hx + o[0], Y + 2, gz + o[1] - 6, Material.LANTERN); }
    }
    public static final int[] MINE_GATE = {MNX, MNZ + 6 - 15 - 1};
    /** povrch Marsu: velké plynulé skvrny (písek / terakota) místo náhodné šachovnice */
    private static Material topMat(int x, int z) {
        double n = Math.sin(x / 9.0) + Math.cos(z / 11.0) + Math.sin((x + z) / 17.0) + 0.5 * Math.sin(x / 3.7 + z / 5.3);
        return n > 1.5 ? Material.RED_TERRACOTTA : n < -1.5 ? Material.ORANGE_TERRACOTTA : n > 0.9 ? Material.TERRACOTTA : Material.RED_SAND;
    }
    /** jeden obří ostrov: terén navazuje na kruhové náměstí, hrad, kosmodrom, doly i laboratoř */
    private static double islandR(double a) { return 124 + 5 * Math.sin(3 * a) + 4 * Math.cos(5 * a + 1); }
    private void megaIsland(U.BlockQueue.Builder b, java.util.Random r) {
        Material[] top = {Material.RED_SAND, Material.RED_SAND, Material.RED_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.TERRACOTTA, Material.BROWN_TERRACOTTA, Material.RED_SAND};
        double[][] sites = {{86, 0, 25}, {RKX, RKZ, 23}, {MNX, MNZ, 26}, {LBX, LBZ, 28}};
        int M = 131;
        for (int x = -M; x <= M; x++) for (int z = -M; z <= M; z++) {
            double d = Math.hypot(x, z); if (d <= 55) continue;
            double rr = islandR(Math.atan2(z, x)); if (d > rr) continue;
            if (Math.hypot(x - 86, z) <= 23.5) continue;   // hrad má vlastní základ
            double f = 1; for (double[] st : sites) f = Math.min(f, Math.max(0, Math.min(1, (Math.hypot(x - st[0], z - st[1]) - st[2]) / 6.0)));
            double nd = 1.6 * Math.sin(x / 6.0) + 1.4 * Math.cos(z / 8.0) + Math.sin((x + z) / 11.0);
            double t = Math.min(1, (d - 55) / 10.0);
            double dune = Math.max(0, 0.9 * Math.sin(x / 7.0) + 0.8 * Math.cos(z / 9.0) + 0.6 * Math.sin((x + z) / 13.0)) * f;
            int h = (int) Math.round(Math.max(-1, nd) * (1 - t) + dune * t);
            int topY = Y + h, dep = Math.min(46, (int) (6 + (rr - d) * 0.42) + r.nextInt(2));
            for (int y = topY - dep; y < topY; y++) b.set(x, y, z, y <= topY - dep + 1 ? Material.MAGMA_BLOCK : y < topY - 2 ? (r.nextInt(6) == 0 ? Material.BLACKSTONE : Material.RED_SANDSTONE) : Material.RED_TERRACOTTA);
            b.set(x, topY, z, topMat(x, z));
            for (int y = topY + 1; y <= Y + 26; y++) b.set(x, y, z, Material.AIR);
        }
    }
    /** marsovská hora s rudami (dá se těžit); vrací nic, jen staví */
    private void mountain(U.BlockQueue.Builder b, java.util.Random r, int cx, int cz, int R, int H, double oreChance) {
        Material[] ores = {Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.GOLD_ORE, Material.REDSTONE_ORE, Material.LAPIS_ORE, Material.DIAMOND_ORE, Material.EMERALD_ORE};
        double ph = r.nextDouble() * 6;
        for (int x = -R - 3; x <= R + 3; x++) for (int z = -R - 3; z <= R + 3; z++) {
            double a = Math.atan2(z, x), wob = 1 + 0.18 * Math.sin(3 * a + ph) + 0.1 * Math.cos(5 * a), d = Math.hypot(x, z) / (R * wob); if (d > 1) continue;
            int h = (int) Math.round((1 - d * d) * H * (0.9 + 0.2 * r.nextDouble()));
            for (int y = 1; y <= h; y++) { Material m = r.nextDouble() < oreChance ? ores[r.nextInt(ores.length)] : r.nextInt(5) == 0 ? Material.ORANGE_TERRACOTTA : r.nextInt(4) == 0 ? Material.RED_SANDSTONE : r.nextInt(9) == 0 ? Material.TUFF : Material.TERRACOTTA;
                b.set(cx + x, Y + y, cz + z, y == h && r.nextInt(3) > 0 ? Material.RED_TERRACOTTA : m); }
        }
    }
    private void mountains(U.BlockQueue.Builder b, java.util.Random r) {
        int[][] ms = {{-92, -40, 16, 26}, {70, -66, 15, 22}, {-58, -82, 13, 20}, {-38, 108, 12, 18}, {85, 70, 13, 20}, {-105, 0, 14, 22}};
        for (int[] m : ms) mountain(b, r, m[0], m[1], m[2], m[3], 0.07);
        // další hory dokola: dva prstence, nikam, kde je hrad, kosmodrom, doly, laboratoř nebo jiná hora
        double[][] sites = {{86, 0, 25}, {RKX, RKZ, 23}, {MNX, MNZ, 26}, {LBX, LBZ, 28}};
        java.util.List<int[]> placed = new java.util.ArrayList<>(java.util.Arrays.asList(ms));
        java.util.Random rr = new java.util.Random(2026);
        for (int ring = 0; ring < 2; ring++) for (int k = 0; k < (ring == 0 ? 36 : 22); k++) {
            double a = (k + rr.nextDouble() * 0.6) * 2 * Math.PI / (ring == 0 ? 24 : 14), d = ring == 0 ? 96 + rr.nextInt(12) : 66 + rr.nextInt(10);
            int R = ring == 0 ? 11 + rr.nextInt(6) : 8 + rr.nextInt(5), H = R + 8 + rr.nextInt(14);
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d); boolean ok = Math.hypot(x, z) + R < islandR(a) - 4 && Math.hypot(x, z) - R > 58;
            for (double[] st : sites) if (Math.hypot(x - st[0], z - st[1]) < st[2] + R + 3) ok = false;
            for (int[] m : placed) if (Math.hypot(x - m[0], z - m[1]) < m[2] + R + 2) ok = false;
            if (!ok) continue;
            placed.add(new int[]{x, z, R, H}); mountain(b, r, x, z, R, H, 0.07);
        }
    }
    /** LABORATOŘ v hoře: tunel dovnitř, velký sál s koulí z diamantu, vybavení a zamčené dveře do trezoru hlídané golemy */
    public static final int LAB_DOOR_Z = LBZ + 18;
    private void labIsland(U.BlockQueue.Builder b, java.util.Random r) {
        int cx = LBX, cz = LBZ;
        mountain(b, r, cx, cz, 28, 34, 0.04);
        {   // maskování event haly: obří hora okolo (stavět PŘED vyhloubením sálu a haly)
            int hmz = (LAB_DOOR_Z + 1 + LAB_DOOR_Z + 70) / 2; java.util.Random mr = new java.util.Random(5);
            mountain(b, mr, cx, hmz, 54, 58, 0.05);
            for (int[] cn : new int[][]{{-33, -35}, {33, -35}, {-33, 35}, {33, 35}, {0, 38}}) mountain(b, mr, cx + cn[0], hmz + cn[1], 22, 46, 0.05); }
        // údolí před vchodem: hory po stranách, rovná cesta přímo k bráně
        int[][] flank = {{-17, -44, 13, 24}, {17, -44, 13, 24}, {-20, -62, 14, 28}, {20, -62, 14, 28}, {-15, -76, 12, 22}, {15, -76, 12, 22}};
        for (int[] f : flank) mountain(b, r, cx + f[0], cz + f[1], f[2], f[3], 0.05);
        // cesta ve tvaru L: od kopule rovně na západ (z = cz-62), v ústí údolí zatáčka a rovně k bráně
        int rz = 0, gx0 = -26, gz1 = cz - 31;   // rz = 0: cesta míří přesně do západního vchodu kopule (|z| <= 1), konec před kopulí, aby ji koridor nerozbil
        for (int x = cx - 8; x <= gx0; x++) for (int z = rz - 8; z <= gz1; z++) {
            double dv = Math.hypot(Math.abs(x - cx), z < rz ? rz - z : 0);                       // vzdálenost od svislého úseku (x = cx, z od rz do gz1)
            double dh = Math.hypot(z - rz, x > gx0 ? x - gx0 : (x < cx ? cx - x : 0));           // vzdálenost od vodorovného úseku (z = rz, x od cx do gx0)
            double d = Math.min(dv, dh); if (d > 6.5) continue;
            for (int y = 1; y <= 45; y++) b.set(x, Y + y, z, Material.AIR);
            for (int y = 1; y <= 4; y++) b.set(x, Y - y, z, Material.RED_SANDSTONE);
            if (d >= 2.5) { b.set(x, Y, z, topMat(x, z)); continue; }
            if (d < 1.5) { boolean mid = Math.min(Math.abs(x - cx), Math.abs(z - rz)) == 0 && ((dv < 1.5 && x == cx) || (dh < 1.5 && z == rz)); b.set(x, Y, z, mid ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE); continue; }
            b.set(x, Y, z, Material.POLISHED_BLACKSTONE_BRICKS); b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL);
            if ((x + z) % 6 == 0) { b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.SEA_LANTERN); } }
        // napojení na kopuli: rovná cesta od konce koridoru až k západnímu vchodu (nic se nemaže, kopule zůstane celá)
        for (int x = gx0 - 2; x <= -17; x++) for (int z = -2; z <= 2; z++) { boolean side = Math.abs(z) == 2;
            if (x < -19) for (int y = 1; y <= 8; y++) b.set(x, Y + y, z, Material.AIR);   // průchod volný (za kopulí; kopule se nedotkne)
            b.set(x, Y, z, side ? Material.POLISHED_BLACKSTONE_BRICKS : z == 0 ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE);
            if (side && x < -19) { b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL); if (x % 6 == 0) { b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.SEA_LANTERN); } } }
        int hz = cz + 2;   // střed sálu
        // sál: elipsoid 15 x 13
        for (int x = -15; x <= 15; x++) for (int z = -15; z <= 15; z++) for (int y = 1; y <= 13; y++) { if ((x * x + z * z) / 225.0 + (y * y) / 169.0 > 1) continue;
            b.set(cx + x, Y + y, hz + z, Material.AIR); }
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) if (x * x + z * z <= 200) { double dd = Math.sqrt(x * x + z * z); b.set(cx + x, Y, hz + z, dd > 8.2 && dd < 9.4 ? Material.CYAN_TERRACOTTA : (((x >> 1) + (z >> 1)) & 1) == 0 ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_TILES); }
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) if (x * x + z * z > 200 && x * x + z * z <= 235) b.set(cx + x, Y, hz + z, Material.SMOOTH_BASALT);
        // obložení stěn sálu: tmavé panely a žebra (laboratoř, ne obchoďák)
        for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) for (int y = 1; y <= 15; y++) { double e = (x * x + z * z) / 225.0 + (y * y) / 169.0; if (e <= 1 || e > 1.16) continue;
            if (hz + z >= LAB_DOOR_Z - 1 && Math.abs(x) <= 5) continue;
            b.set(cx + x, Y + y, hz + z, ((x + z) % 4 == 0) ? Material.POLISHED_BLACKSTONE_BRICKS : (y % 5 == 0 ? Material.CYAN_TERRACOTTA : Material.DEEPSLATE_TILES)); }
        // vstupní tunel ze severu (k lobby)
        for (int z = cz - 30; z <= hz - 11; z++) for (int x = -3; x <= 3; x++) for (int y = 0; y <= 6; y++) {
            boolean wall = Math.abs(x) == 3 || y == 6;
            b.set(cx + x, Y + y, z, y == 0 ? Material.POLISHED_ANDESITE : wall ? Material.POLISHED_DEEPSLATE : Material.AIR);
            if (!wall && y == 5 && (z - cz) % 5 == 0) b.set(cx + x, Y + y, z, Material.AIR); }
        for (int z = cz - 29; z <= hz - 12; z += 5) { b.set(cx, Y + 5, z, Material.SEA_LANTERN); }
        for (int x = -5; x <= 5; x++) for (int y = 0; y <= 8; y++) if (Math.abs(x) >= 4 || y >= 7) b.set(cx + x, Y + y, cz - 30, y == 8 || Math.abs(x) == 5 ? Material.CHISELED_POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS);
        // diamantová koule (poloměr 3,5) nad podstavcem + prstenec světel
        int sy = Y + 7;
        b.sphere(cx, sy, hz, 4, q -> { double dd = Math.hypot(Math.hypot(q[0] - cx, q[1] - sy), q[2] - hz); if (dd <= 3.6) b.set(q[0], q[1], q[2], dd > 3.0 ? Material.DIAMOND_BLOCK : Material.LIGHT_BLUE_STAINED_GLASS); });
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (x * x + z * z <= 9) b.set(cx + x, Y + 1, hz + z, x * x + z * z <= 4 ? Material.POLISHED_DEEPSLATE : Material.QUARTZ_BLOCK);
        for (int y = 2; y <= 3; y++) b.set(cx, Y + y, hz, Material.END_ROD);
        for (int a = 0; a < 8; a++) { int lx = (int) Math.round(Math.cos(a * Math.PI / 4) * 6), lz = (int) Math.round(Math.sin(a * Math.PI / 4) * 6);
            b.set(cx + lx, Y, hz + lz, Material.SEA_LANTERN); b.set(cx + lx, Y + 1, hz + lz, a % 2 == 0 ? Material.AMETHYST_CLUSTER : Material.END_ROD); }
        // vybavení u stěn
        for (int k = -3; k <= 3; k++) b.set(cx - 11, Y + 1, hz + k, Material.QUARTZ_SLAB);
        b.set(cx - 11, Y + 2, hz - 2, Material.BREWING_STAND); b.set(cx - 11, Y + 2, hz, Material.CAULDRON); b.set(cx - 11, Y + 2, hz + 2, Material.BREWING_STAND);
        b.set(cx - 10, Y + 1, hz - 3, Material.GLASS); b.set(cx - 10, Y + 1, hz + 3, Material.LIME_STAINED_GLASS);
        for (int k = -3; k <= 3; k++) b.set(cx + 11, Y + 1, hz + k, Material.MOSS_BLOCK);
        b.set(cx + 11, Y + 2, hz - 2, Material.FLOWERING_AZALEA); b.set(cx + 11, Y + 2, hz, Material.FERN); b.set(cx + 11, Y + 2, hz + 2, Material.BROWN_MUSHROOM); b.set(cx + 10, Y + 1, hz, Material.SCULK_SENSOR);
        b.set(cx - 7, Y + 1, hz - 9, Material.BEACON); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) b.set(cx - 7 + x, Y, hz - 9 + z, Material.IRON_BLOCK);
        b.set(cx + 7, Y + 1, hz - 9, Material.RESPAWN_ANCHOR); b.set(cx + 5, Y + 1, hz - 10, Material.LIGHTNING_ROD); b.set(cx + 9, Y + 1, hz - 10, Material.LIGHTNING_ROD);
        for (int[] o : new int[][]{{-9, 7}, {9, 7}, {-4, 10}, {4, 10}}) { b.set(cx + o[0], Y + 1, hz + o[1], Material.CRAFTING_TABLE); b.set(cx + o[0], Y + 2, hz + o[1], Material.LANTERN); }
        // neonové prstence: skutečná světla (vedle zářících displejů z labDeco)
        var light = org.bukkit.Bukkit.createBlockData("minecraft:light[level=10]");
        for (int k = 0; k < 20; k++) { double th = k * Math.PI / 10; b.set(cx + (int) Math.round(Math.cos(th) * 11.5), Y + 6, hz + (int) Math.round(Math.sin(th) * 11.5), light); }
        for (int k = 0; k < 12; k++) { double th = k * Math.PI / 6; b.set(cx + (int) Math.round(Math.cos(th) * 7), Y + 10, hz + (int) Math.round(Math.sin(th) * 7), light); }
        // zamčené dveře do trezoru v zadní stěně (alkov + vrata z železa) – vedle stojí dva golemové
        int dz = LAB_DOOR_Z;
        for (int x = -4; x <= 4; x++) for (int z = dz - 2; z <= dz; z++) for (int y = 1; y <= 6; y++) b.set(cx + x, Y + y, z, Material.AIR);
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 7; y++) { boolean frame = Math.abs(x) >= 3 || y >= 6; if (frame) b.set(cx + x, Y + y, dz, y == 7 || Math.abs(x) == 4 ? Material.CHISELED_DEEPSLATE : Material.DEEPSLATE_BRICKS); }
        for (int x = -2; x <= 2; x++) for (int y = 1; y <= 5; y++) b.set(cx + x, Y + y, dz, Material.BARRIER);   // neviditelná výplň, vzhled dělá vlastní model (labDeco)
        b.set(cx, Y + 7, dz - 1, Material.SEA_LANTERN); b.set(cx - 3, Y + 7, dz - 1, Material.LANTERN); b.set(cx + 3, Y + 7, dz - 1, Material.LANTERN);
        for (int x = -4; x <= 4; x++) b.set(cx + x, Y, dz - 1, Material.POLISHED_BLACKSTONE_BRICKS);
        eventHall(b, cx, dz);
    }
    /** OBŘÍ HALA za dveřmi laboratoře (zatím zapečetěná, připravená na budoucí event): 69 x 70 bloků, strop 26 bloků, pódium, sloupy, světla */
    private void eventHall(U.BlockQueue.Builder b, int cx, int dz) {
        int x0 = cx - 34, x1 = cx + 34, z0 = dz + 1, z1 = dz + 70, H = 26, mz = (z0 + z1) / 2;
        var light = org.bukkit.Bukkit.createBlockData("minecraft:light[level=13]");
        for (int x = x0 - 2; x <= x1 + 2; x++) for (int z = z0; z <= z1 + 2; z++) {
            boolean wall = x <= x0 || x >= x1 || z >= z1;
            for (int y = -8; y <= H + 2; y++) {
                if (y < 0) { b.set(x, Y + y, z, ((x * 7 + z * 13) & 3) == 0 ? Material.TERRACOTTA : Material.RED_SANDSTONE); continue; }
                if (y == 0) { b.set(x, Y, z, wall ? Material.POLISHED_BLACKSTONE_BRICKS : (((x >> 2) + (z >> 2)) & 1) == 0 ? Material.POLISHED_DEEPSLATE : Material.DEEPSLATE_TILES); continue; }
                if (y > H) { b.set(x, Y + y, z, Material.DEEPSLATE_TILES); continue; }
                if (wall) { b.set(x, Y + y, z, (x + z) % 6 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS : y % 7 == 0 ? Material.CYAN_TERRACOTTA : Material.DEEPSLATE_TILES); continue; }
                b.set(x, Y + y, z, Material.AIR); } }
        for (int x = x0 - 2; x <= x1 + 2; x++) { if (Math.abs(x - cx) <= 4) continue; for (int y = 0; y <= H + 2; y++) b.set(x, Y + y, dz, y % 7 == 0 && y > 0 ? Material.CYAN_TERRACOTTA : Material.DEEPSLATE_TILES); }   // přední stěna haly
        // světla v kazetovém stropu
        for (int x = x0 + 6; x <= x1 - 6; x += 12) for (int z = z0 + 6; z <= z1 - 6; z += 12) { for (int dx = -1; dx <= 1; dx++) for (int dzz = -1; dzz <= 1; dzz++) b.set(x + dx, Y + H, z + dzz, Material.SEA_LANTERN); b.set(x, Y + H - 1, z, light); b.set(x, Y + 13, z, light); b.set(x, Y + 3, z, light); }
        // pódium uprostřed + světelný prstenec
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) { double d = Math.hypot(x, z); if (d > 11) continue;
            b.set(cx + x, Y, mz + z, d > 9.6 ? Material.SEA_LANTERN : d > 8.4 ? Material.CYAN_TERRACOTTA : Material.POLISHED_BLACKSTONE);
            if (d <= 8.4) b.set(cx + x, Y + 1, mz + z, Material.POLISHED_BLACKSTONE_SLAB); }
        // sloupy kolem
        for (int k = 0; k < 10; k++) { double a = k * Math.PI / 5; int px = cx + (int) Math.round(Math.cos(a) * 26), pz = mz + (int) Math.round(Math.sin(a) * 26);
            if (px < x0 + 3 || px > x1 - 3 || pz < z0 + 3 || pz > z1 - 3) continue;
            for (int y = 1; y <= H; y++) for (int dx = 0; dx <= 1; dx++) for (int dzz = 0; dzz <= 1; dzz++) b.set(px + dx, Y + y, pz + dzz, y % 6 == 0 ? Material.CYAN_TERRACOTTA : Material.POLISHED_BLACKSTONE_BRICKS);
            b.set(px - 1, Y + 8, pz, Material.END_ROD); }
        // ZAVŘENÁ HOUBA: obří houby s tyrkysovými klobouky, sculk a svítivé houbové bloky (spí do eventu)
        java.util.Random fr = new java.util.Random(77);
        for (int k = 0; k < 14; k++) { double a = k * 2 * Math.PI / 14 + fr.nextDouble() * 0.4, rad = 16 + fr.nextInt(14); int fx = cx + (int) Math.round(Math.cos(a) * rad), fz = mz + (int) Math.round(Math.sin(a) * rad * 0.9);
            if (fx < x0 + 6 || fx > x1 - 6 || fz < z0 + 6 || fz > z1 - 6) continue; int sh = 5 + fr.nextInt(8), cr = 3 + fr.nextInt(3);
            for (int y = 1; y <= sh; y++) { b.set(fx, Y + y, fz, Material.MUSHROOM_STEM); b.set(fx + 1, Y + y, fz, y < sh / 2 ? Material.MUSHROOM_STEM : Material.AIR); }
            for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) for (int y = 0; y <= 2; y++) { double dd = Math.hypot(x, z) + y * 1.4; if (dd > cr + 0.3 || (y == 0 && dd < 1.2)) continue; b.set(fx + x, Y + sh + y, fz + z, (x + z + y) % 5 == 0 ? Material.SHROOMLIGHT : Material.WARPED_WART_BLOCK); }
            for (int x = -cr - 2; x <= cr + 2; x++) for (int z = -cr - 2; z <= cr + 2; z++) if (Math.hypot(x, z) <= cr + 2 && fr.nextInt(3) > 0) b.set(fx + x, Y, fz + z, fr.nextInt(4) == 0 ? Material.MOSS_BLOCK : Material.SCULK); }
        // ústřední „matka“ houba na pódiu
        for (int y = 2; y <= 16; y++) for (int dx = -1; dx <= 1; dx++) for (int dzz = -1; dzz <= 1; dzz++) b.set(cx + dx, Y + y, mz + dzz, Material.MUSHROOM_STEM);
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = 0; y <= 4; y++) { double dd = Math.hypot(x, z) + y * 1.5; if (dd > 8.3 || (y == 0 && dd < 2.2)) continue; b.set(cx + x, Y + 17 + y, mz + z, (x * 3 + z + y) % 6 == 0 ? Material.SHROOMLIGHT : Material.WARPED_WART_BLOCK); }
        // vstupní portál z laboratoře
        for (int x = -4; x <= 4; x++) for (int y = 1; y <= 6; y++) b.set(cx + x, Y + y, dz + 1, Material.AIR);
    }
    /** ostrov kosmodromu na jihu: most z lobby, velká raketa s interiérem, malá rampa pro zkušební starty */
    private void rocketIsland(U.BlockQueue.Builder b, java.util.Random r) {
        int cx = RKX, cz = RKZ, R = 21;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z) / R; if (d > 1) continue;
            int dep = (int) Math.round((1 - d) * 26 + r.nextInt(3));
            for (int y = 1; y <= dep; y++) b.set(cx + x, Y - y, cz + z, y > dep - 2 ? Material.MAGMA_BLOCK : r.nextInt(5) == 0 ? Material.BLACKSTONE : Material.RED_SANDSTONE);
            b.set(cx + x, Y, cz + z, d > 0.85 ? Material.RED_TERRACOTTA : (Math.abs(x) <= 2 && z > 0) ? Material.POLISHED_BLACKSTONE : r.nextInt(6) == 0 ? Material.GRAY_CONCRETE_POWDER : Material.SMOOTH_STONE);
            for (int y = 1; y <= 60; y++) b.set(cx + x, Y + y, cz + z, Material.AIR); }
        for (int z = cz + R - 1; z <= -55; z++) for (int x = -2; x <= 2; x++) {
            b.set(x, Y, z, Math.abs(x) == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : x == 0 ? Material.YELLOW_CONCRETE : Material.SMOOTH_STONE);
            for (int y = 1; y <= 5; y++) b.set(x, Y + y, z, Material.AIR);
            if (Math.abs(x) == 2 && z % 8 == 0) { b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.LANTERN); }
            if (x == 0 && z % 7 == 0) b.fill(x, Y - 12, z, x, Y - 1, z, Material.POLISHED_BLACKSTONE_BRICKS); }
        bigRocket(b, cx, cz - 3);
        int px = cx + 12, pz = cz - 6;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (x * x + z * z <= 10) b.set(px + x, Y, pz + z, (x * x + z * z) <= 2 ? Material.MAGMA_BLOCK : Material.YELLOW_CONCRETE);
        int tx = cx - 13, tz = cz - 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= 12; y++) { boolean w = Math.abs(x) == 2 || Math.abs(z) == 2;
            b.set(tx + x, Y + y, tz + z, !w ? Material.AIR : y >= 9 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE); }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) b.set(tx + x, Y + 13, tz + z, Material.GRAY_CONCRETE);
        b.set(tx, Y + 14, tz, Material.LIGHTNING_ROD); b.set(tx + 2, Y + 1, tz, Material.AIR); b.set(tx + 2, Y + 2, tz, Material.AIR);
    }
    /** velká raketa (r=4, 44 bloků) s interiérem: vstup, lešení nahoru, kokpit s okny */
    private void bigRocket(U.BlockQueue.Builder b, int rx, int rz) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) { double d = Math.hypot(x, z); if (d > 7.3) continue;
            b.set(rx + x, Y, rz + z, d > 6.4 ? Material.YELLOW_CONCRETE : d < 2.5 ? Material.MAGMA_BLOCK : (x + z & 1) == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE); }
        int tx = rx + 8, tz = rz - 2;   // servisní věž vedle rakety
        for (int y = 1; y <= 36; y++) { b.set(tx, Y + y, tz, Material.IRON_BARS); b.set(tx + 1, Y + y, tz, y % 4 == 0 ? Material.ORANGE_CONCRETE : Material.IRON_BARS);
            b.set(tx, Y + y, tz + 1, Material.IRON_BARS); b.set(tx + 1, Y + y, tz + 1, Material.IRON_BARS); if (y % 6 == 0) b.set(tx, Y + y, tz, Material.SEA_LANTERN); }
        b.set(tx, Y + 37, tz, Material.REDSTONE_BLOCK);
    }
    /** bloková raketa na startovací rampě: kulatý trup s pruhy, okénka, kužel špičky, 4 velké křidélka, motory, servisní věž s lávkou */
    private void rocketPad(U.BlockQueue.Builder b, int rx, int rz) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (x * x + z * z <= 26) for (int y = 1; y <= 34; y++) b.set(rx + x, Y + y, rz + z, Material.AIR);
        // rampa
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) { double d = Math.hypot(x, z); if (d > 5.2) continue;
            b.set(rx + x, Y, rz + z, d > 4.4 ? Material.YELLOW_CONCRETE : d < 1.6 ? Material.MAGMA_BLOCK : (x + z & 1) == 0 ? Material.GRAY_CONCRETE : Material.LIGHT_GRAY_CONCRETE); }
        // motory
        for (int[] e : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) { b.set(rx + e[0], Y + 1, rz + e[1], Material.HEAVY_CORE.isBlock() ? Material.HEAVY_CORE : Material.ANVIL); b.set(rx + e[0], Y + 2, rz + e[1], Material.BLAST_FURNACE); }
        // trup (r = 2.6), výška 3..24
        for (int y = 3; y <= 24; y++) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { double d = Math.hypot(x, z); if (d > 2.6) continue;
            boolean shell = d > 1.6; Material m = !shell ? Material.AIR : (y == 8 || y == 18) ? Material.BLACK_CONCRETE : (y >= 10 && y <= 12) ? Material.RED_CONCRETE : Material.WHITE_CONCRETE;
            if (shell && (y == 15 || y == 21) && (x == 0 || z == 0)) m = Material.LIGHT_BLUE_STAINED_GLASS;
            b.set(rx + x, Y + y, rz + z, m); }
        // špička (kužel)
        for (int y = 25; y <= 31; y++) { double rr = 2.6 * (31 - y) / 7.0 + 0.4;
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (Math.hypot(x, z) <= rr) b.set(rx + x, Y + y, rz + z, y >= 29 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE); }
        b.set(rx, Y + 32, rz, Material.LIGHTNING_ROD);
        // křidélka
        for (int[] f : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int k = 3; k <= 5; k++) for (int y = 3; y <= 3 + (6 - k) * 2; y++)
            b.set(rx + f[0] * k, Y + y, rz + f[1] * k, Material.RED_CONCRETE);
        // servisní věž s lávkou a světly
        int tx = rx + 4, tz = rz - 4;
        for (int y = 1; y <= 26; y++) { b.set(tx, Y + y, tz, Material.IRON_BARS); b.set(tx + 1, Y + y, tz, (y % 4 == 0) ? Material.ORANGE_CONCRETE : Material.IRON_BARS);
            b.set(tx, Y + y, tz - 1, Material.IRON_BARS); b.set(tx + 1, Y + y, tz - 1, Material.IRON_BARS); if (y % 6 == 0) b.set(tx, Y + y, tz, Material.SEA_LANTERN); }
        for (int k = 1; k <= 2; k++) { b.set(tx - k, Y + 20, tz + k, Material.IRON_TRAPDOOR.isBlock() ? Material.SMOOTH_STONE_SLAB : Material.SMOOTH_STONE_SLAB); }
        b.set(tx, Y + 27, tz, Material.SEA_LANTERN); b.set(tx + 1, Y + 27, tz - 1, Material.REDSTONE_BLOCK);
    }
    /** smaže staré ostrovy miniher, mosty, brány a paprsky (lobby a hrad zůstanou) */
    private void clearIslands(U.BlockQueue.Builder b) {
        for (int x = -110; x <= 110; x++) for (int z = -110; z <= 110; z++) { double h = Math.hypot(x, z); if (h < 55.5 || h > 106 || Math.hypot(x - 86, z) <= 25 || Math.hypot(x - RKX, z - RKZ) <= 24 || (Math.abs(x + 70) <= 13 && Math.abs(z) <= 11) || (Math.abs(x) <= 3 && z < -50)) continue;
            double a = Math.toDegrees(Math.atan2(z, x)); if (a < 0) a += 360; boolean near = false;
            for (Object[] o : ISLES) { double da = Math.abs(((a - (int) o[2]) + 540) % 360 - 180); if (Math.toRadians(da) * h < ISLE_R + 4 || da < 6) near = true; }
            if (near) for (int y = -32; y <= 30; y++) b.set(x, Y + y, z, Material.AIR); }
        for (int i = 0; i < ISLES.length; i++) { double ang = Math.toRadians((int) ISLES[i][2]);
            for (double t = 56; t <= ISLE_D + ISLE_R + 2; t += 0.5) for (int w2 = -ISLE_R - 1; w2 <= ISLE_R + 1; w2++) {
                if (t < ISLE_D - ISLE_R - 1 && Math.abs(w2) > 3) continue;
                int x = (int) Math.round(Math.cos(ang) * t - Math.sin(ang) * w2), z = (int) Math.round(Math.sin(ang) * t + Math.cos(ang) * w2);
                if (Math.hypot(x, z) <= 56 || Math.hypot(x - 86, z) <= 25 || Math.hypot(x - RKX, z - RKZ) <= 24 || (Math.abs(x + 70) <= 13 && Math.abs(z) <= 11) || (Math.abs(x) <= 3 && z < -50)) continue;
                for (int y = -25; y <= 30; y++) b.set(x, Y + y, z, Material.AIR); }
            // zbytky na okraji lobby: brána (r=51) a začátek mostu nad podlahou, kus mostu za okrajem
            for (double t = 49; t <= 57; t += 0.5) for (int w2 = -4; w2 <= 4; w2++) {
                int x = (int) Math.round(Math.cos(ang) * t - Math.sin(ang) * w2), z = (int) Math.round(Math.sin(ang) * t + Math.cos(ang) * w2);
                if (Math.abs(x) <= 3 && z < -50) continue;
                for (int y = 1; y <= 9; y++) b.set(x, Y + y, z, Material.AIR);
                if (Math.hypot(x, z) > 55.5) for (int y = -12; y <= 0; y++) b.set(x, Y + y, z, Material.AIR); } }
    }
    private void gameIslands(U.BlockQueue.Builder b, java.util.Random r) {
        for (int i = 0; i < ISLES.length; i++) {
            int[] c = isleCenter(i); int cx = c[0], cz = c[1]; Material top = (Material) ISLES[i][4], glass = (Material) ISLES[i][3];
            double ang = Math.toRadians((int) ISLES[i][2]);
            // skalní ostrov
            for (int x = -ISLE_R; x <= ISLE_R; x++) for (int z = -ISLE_R; z <= ISLE_R; z++) { double d = Math.hypot(x, z) / ISLE_R; if (d > 1) continue;
                int dep = (int) Math.round((1 - d) * 22 + r.nextInt(3));
                for (int y = 1; y <= dep; y++) b.set(cx + x, Y - y, cz + z, y > dep - 2 ? Material.MAGMA_BLOCK : r.nextInt(5) == 0 ? Material.BLACKSTONE : y < 4 ? Material.RED_TERRACOTTA : Material.RED_SANDSTONE);
                b.set(cx + x, Y, cz + z, d > 0.85 ? Material.RED_TERRACOTTA : top);
                for (int y = 1; y <= 22; y++) b.set(cx + x, Y + y, cz + z, Material.AIR);
                if (Math.abs(d - 0.92) < 0.05 && ((x + z) & 3) == 0) { b.set(cx + x, Y + 1, cz + z, Material.POLISHED_BLACKSTONE_WALL); b.set(cx + x, Y + 2, cz + z, Material.LANTERN); } }
            // most z okraje lobby (50) k ostrovu, s lucernami a pilíři
            for (double t = 50; t <= ISLE_D - ISLE_R + 1; t += 0.5) for (int w2 = -2; w2 <= 2; w2++) {
                int x = (int) Math.round(Math.cos(ang) * t - Math.sin(ang) * w2), z = (int) Math.round(Math.sin(ang) * t + Math.cos(ang) * w2);
                b.set(x, Y, z, Math.abs(w2) == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : w2 == 0 ? glass : Material.SMOOTH_STONE);
                for (int y = 1; y <= 4; y++) b.set(x, Y + y, z, Material.AIR);
                if (Math.abs(w2) == 2) { b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL); if (((int) t) % 6 == 0) { b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.SEA_LANTERN); } }
                if (w2 == 0 && ((int) t) % 8 == 0) b.fill(x, Y - 10, z, x, Y - 1, z, Material.POLISHED_BLACKSTONE_BRICKS);
            }
            // starý portál pryč (od 4.6.100 je tu NPC), místo něj podstavec s kruhem světel
            int px = (int) Math.round(Math.cos(ang) * (ISLE_D + 5)), pz = (int) Math.round(Math.sin(ang) * (ISLE_D + 5));
            for (int k = -3; k <= 3; k++) for (int y = 1; y <= 7; y++) { b.set(px + k, Y + y, pz, Material.AIR); b.set(px, Y + y, pz + k, Material.AIR); }
            int nx = (int) Math.round(Math.cos(ang) * (ISLE_D - 7)), nz = (int) Math.round(Math.sin(ang) * (ISLE_D - 7));
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { if (Math.abs(x) + Math.abs(z) > 3) continue;
                b.set(nx + x, Y, nz + z, Math.abs(x) + Math.abs(z) == 3 ? Material.SEA_LANTERN : Material.POLISHED_BLACKSTONE); }
            b.set(nx, Y, nz, glass);
            // vstupní brána mostu u lobby (oblouk s barvou hry)
            for (int w2 = -3; w2 <= 3; w2++) for (int y = 1; y <= 6; y++) {
                int x = (int) Math.round(Math.cos(ang) * 51 - Math.sin(ang) * w2), z = (int) Math.round(Math.sin(ang) * 51 + Math.cos(ang) * w2);
                if (Math.abs(w2) == 3 || y == 6) b.set(x, Y + y, z, y == 6 ? glass : Material.POLISHED_BLACKSTONE_BRICKS);
                if (Math.abs(w2) == 3 && y == 6) b.set(x, Y + 7, z, Material.SEA_LANTERN); }
            // filmový paprsek do nebe za portálem
            int bx = (int) Math.round(Math.cos(ang) * (ISLE_D + 9)), bz = (int) Math.round(Math.sin(ang) * (ISLE_D + 9));
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) b.set(bx + x, Y, bz + z, Material.IRON_BLOCK);
            b.set(bx, Y + 1, bz, Material.BEACON); b.set(bx, Y + 2, bz, glass);
            // stavba podle hry
            switch ((String) ISLES[i][0]) {
                case "BEDWARS" -> { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.abs(x) == 2 || Math.abs(z) == 2) b.set(cx + x, Y + 1, cz + z, Material.RED_WOOL);
                    { var ft = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); ft.setPart(org.bukkit.block.data.type.Bed.Part.FOOT); ft.setFacing(org.bukkit.block.BlockFace.SOUTH);
                        var hd = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); hd.setPart(org.bukkit.block.data.type.Bed.Part.HEAD); hd.setFacing(org.bukkit.block.BlockFace.SOUTH);
                        b.set(cx, Y + 1, cz, ft); b.set(cx, Y + 1, cz + 1, hd); } b.set(cx - 6, Y + 1, cz + 4, Material.IRON_BLOCK); b.set(cx - 6, Y + 2, cz + 4, Material.GOLD_BLOCK); b.set(cx - 6, Y + 3, cz + 4, Material.DIAMOND_BLOCK); }
                case "SKYWARS" -> { for (int k = 0; k < 3; k++) { int x = cx - 6 + k * 6, z = cz - 5;
                    for (int a = -1; a <= 1; a++) for (int cc = -1; cc <= 1; cc++) for (int h = 1; h <= 3; h++) if (Math.abs(a) == 1 || Math.abs(cc) == 1 || h == 3) b.set(x + a, Y + h, z + cc, Material.GLASS);
                    b.set(x, Y + 1, z + 3, Material.CHEST); } b.set(cx, Y + 1, cz + 3, Material.ENCHANTING_TABLE); }
                case "SPLEEF" -> { for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) if (Math.abs(x) == 7 || Math.abs(z) == 7) { b.set(cx + x, Y + 1, cz + z, Material.PACKED_ICE); b.set(cx + x, Y + 2, cz + z, Material.LIGHT_BLUE_STAINED_GLASS); }
                    b.set(cx, Y + 1, cz, Material.DIAMOND_BLOCK); }
                case "PARKOUR" -> { for (int k = 0; k < 26; k++) { double an = k * 0.55; b.set(cx + (int) Math.round(Math.cos(an) * 5), Y + 1 + k, cz + (int) Math.round(Math.sin(an) * 5), k % 5 == 4 ? Material.GOLD_BLOCK : (k & 1) == 0 ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE); }
                    b.set(cx, Y + 27, cz, Material.SEA_LANTERN); }
                case "MARSCITY" -> { for (int x = -5; x <= 5; x++) for (int h = 0; h <= 5; h++) for (int z = -5; z <= 5; z++) { double d = Math.sqrt(x * x + h * h + z * z);
                    if (d <= 5.4 && d > 4.5) b.set(cx + x, Y + 1 + h, cz + z, h > 2 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE); }
                    for (int h = 1; h <= 12; h++) b.set(cx + 7, Y + h, cz - 5, h % 4 == 0 ? Material.SEA_LANTERN : Material.LIGHT_GRAY_CONCRETE); }
                case "SKI" -> { for (int k = 0; k < 12; k++) for (int x = -2; x <= 2; x++) b.set(cx + x, Y + 12 - k, cz + k - 6, Material.SNOW_BLOCK);
                    for (int k = 0; k < 4; k++) { int x = cx + (k % 2 == 0 ? 6 : -6), z = cz - 5 + k * 3; b.fill(x, Y + 1, z, x, Y + 3, z, Material.SPRUCE_LOG); b.set(x, Y + 4, z, Material.SPRUCE_LEAVES); } }
                default -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (Math.abs(x) + Math.abs(z) <= 3) b.set(cx + x, Y + 1, cz + z, Material.OAK_LEAVES);
                    b.fill(cx, Y + 1, cz, cx, Y + 6, cz, Material.OAK_LOG); b.set(cx + 5, Y + 1, cz, Material.GOLDEN_APPLE.isBlock() ? Material.GOLD_BLOCK : Material.GOLD_BLOCK); }
            }
        }
    }
    private final java.util.Map<java.util.UUID, Long> portalCd = new java.util.HashMap<>();
    private org.bukkit.scheduler.BukkitTask portalTask;
    /** portály hlídá časovač (funguje i po teleportu, ne jen při chůzi) */
    private void portalTick() {
        if (true) return;   // portály nahradila NPC
        for (Player p : pl.mars.getPlayers()) {
            Location l = p.getLocation();
            if (l.getY() < Y + 0.5 || l.getY() > Y + 7 || Math.hypot(l.getX(), l.getZ()) < ISLE_D || pl.games.of(p) != null) continue;
            for (int i = 0; i < ISLES.length; i++) {
                double ang = Math.toRadians((int) ISLES[i][2]);
                double px = Math.round(Math.cos(ang) * (ISLE_D + 5)) + 0.5, pz = Math.round(Math.sin(ang) * (ISLE_D + 5)) + 0.5;
                if (Math.hypot(l.getX() - px, l.getZ() - pz) > 2.2) continue;
                if (System.currentTimeMillis() - portalCd.getOrDefault(p.getUniqueId(), 0L) < 4000) break;
                portalCd.put(p.getUniqueId(), System.currentTimeMillis());
                p.playSound(p, org.bukkit.Sound.BLOCK_PORTAL_TRAVEL, 0.4f, 1.6f);
                p.performCommand("ss join " + ISLES[i][0].toString().toLowerCase());
                break;
            }
        }
    }
    /** nápisy nad portály */
    private void isleLabels() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_isle_label")) e.remove();
        if (true) return;   // ostrovy zrušeny
        for (int i = 0; i < ISLES.length; i++) { double ang = Math.toRadians((int) ISLES[i][2]); String t = (String) ISLES[i][1]; String game = (String) ISLES[i][0];
            int nx = (int) Math.round(Math.cos(ang) * (ISLE_D - 7)), nz = (int) Math.round(Math.sin(ang) * (ISLE_D - 7));
            Location l = new Location(pl.mars, nx + 0.5, Y + 1, nz + 0.5); l.setDirection(new org.bukkit.util.Vector(-Math.cos(ang), 0, -Math.sin(ang)));
            Material gl = (Material) ISLES[i][3];
            pl.mars.spawn(l, org.bukkit.entity.Mannequin.class, m -> { LobbyFx.npc(m, t, "&eklikni a hraj", "game");
                LobbyFx.suit(m, ISLE_COL[i2(game)], Material.NETHER_STAR); m.addScoreboardTag("ss_isle_label"); m.addScoreboardTag("ss_isle_npc:" + game); });
            // velký nápis nad ostrovem
            Location tl = new Location(pl.mars, Math.cos(ang) * ISLE_D + 0.5, Y + 14, Math.sin(ang) * ISLE_D + 0.5);
            pl.mars.spawn(tl, TextDisplay.class, d -> { d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); d.setPersistent(false); d.addScoreboardTag("ss_isle_label");
                d.text(U.c(t)); d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0)); d.setShadowed(true);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(4f, 4f, 4f), new org.joml.Quaternionf())); });
            // nápis na bráně mostu
            Location gt = new Location(pl.mars, Math.cos(ang) * 51 + 0.5, Y + 8.2, Math.sin(ang) * 51 + 0.5);
            pl.mars.spawn(gt, TextDisplay.class, d -> { d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); d.setPersistent(false); d.addScoreboardTag("ss_isle_label");
                d.text(U.c(t + "\n&7➜ po mostě")); d.setBackgroundColor(org.bukkit.Color.fromARGB(150, 10, 10, 20));
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(1.6f, 1.6f, 1.6f), new org.joml.Quaternionf())); });
            final Material g2 = gl; }
    }
    /** menu ostrovů: klikneš a jsi na ostrově u NPC */
    public void islesMenu(Player p) {
        U.msg(p, "&7Ostrovy miniher už nejsou – hry najdeš u NPC na spawnu."); if (true) return;
        var inv = org.bukkit.Bukkit.createInventory(new IsleHolder(), 9, U.c("&8🏝 Ostrovy miniher"));
        Material[] ic = {Material.RED_BED, Material.BOW, Material.SNOWBALL, Material.FEATHER, Material.FIREWORK_ROCKET, Material.POWDER_SNOW_BUCKET, Material.GOLDEN_APPLE};
        for (int i = 0; i < ISLES.length; i++) inv.setItem(i + 1, U.item(ic[i], 1, (String) ISLES[i][1], "&7Klikni = teleport na ostrov"));
        p.openInventory(inv);
    }
    static final class IsleHolder implements org.bukkit.inventory.InventoryHolder { public org.bukkit.inventory.Inventory getInventory() { return null; } }
    @org.bukkit.event.EventHandler public void isleMenuClick(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof IsleHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); int i = e.getRawSlot() - 1; if (i < 0 || i >= ISLES.length) return;
        double ang = Math.toRadians((int) ISLES[i][2]);
        Location l = new Location(pl.mars, Math.cos(ang) * (ISLE_D - 11) + 0.5, Y + 1, Math.sin(ang) * (ISLE_D - 11) + 0.5);
        l.setDirection(new org.bukkit.util.Vector(Math.cos(ang), 0, Math.sin(ang)));
        p.closeInventory(); p.teleport(l); p.playSound(p, org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.4f);
    }
    private org.bukkit.scheduler.BukkitTask gateTask; private int gateOpen = 0;
    /** dva železní golemové u brány dolů: vesmírná helma (sklo) a batoh (sud) na zádech */
    private final java.util.Map<java.util.UUID, double[]> golemBase = new java.util.HashMap<>(); private int golemT = 0;
    private org.bukkit.scheduler.BukkitTask golemTask;
    private org.bukkit.entity.BlockDisplay bd(Location l, Material m, float x, float y, float z, float sx, float sy, float sz) {
        return pl.mars.spawn(l, org.bukkit.entity.BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setPersistent(false); d.addScoreboardTag("ss_mn");
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(x, y, z), new org.joml.Quaternionf(), new org.joml.Vector3f(sx, sy, sz), new org.joml.Quaternionf())); });
    }
    /** golem s vesmírnou helmou a batohem; hlídkuje podél dveří (golemTick) */
    private void guard(Location l, int side) {
        l.setYaw(180); l.setPitch(0);
        var g = pl.mars.spawn(l, org.bukkit.entity.IronGolem.class, m -> { m.setAI(false); m.setInvulnerable(true); m.setSilent(true); m.setPersistent(false); m.setPlayerCreated(true);
            m.addScoreboardTag("ss_mn"); m.setRemoveWhenFarAway(false); m.setCollidable(false); });
        Location jl = l.clone(); jl.setYaw(0);   // sako: displeje na pevných souřadnicích (golem stojí, čelem k jihu)
        jackets.add(bd(jl, Material.BLACK_CONCRETE, -0.6f, 1.05f, -0.42f, 1.2f, 0.95f, 0.84f));
        bd(jl, Material.WHITE_CONCRETE, -0.2f, 1.12f, -0.44f, 0.4f, 0.82f, 0.04f); bd(jl, Material.RED_CONCRETE, -0.05f, 1.14f, -0.46f, 0.1f, 0.7f, 0.03f);
        bd(jl, Material.GOLD_BLOCK, 0.3f, 1.55f, -0.47f, 0.08f, 0.08f, 0.05f); bd(jl, Material.GOLD_BLOCK, 0.3f, 1.3f, -0.47f, 0.08f, 0.08f, 0.05f);
        bd(jl, Material.BLACK_CONCRETE, -0.62f, 1.95f, -0.3f, 0.3f, 0.12f, 0.6f); bd(jl, Material.BLACK_CONCRETE, 0.32f, 1.95f, -0.3f, 0.3f, 0.12f, 0.6f);   // ramena
        guards.add(g);   // stojí klidně na stráži, animuje se jen rukama (guardAnim)
    }
    /** 3D dekorace laboratoře z resource packu (monitory, počítače, židle, dort) + zářící neonové prstence (jas 15) */
    private org.bukkit.entity.ItemDisplay deco(Location l, String model, float sc, float yawFront, double dy) {
        var it = new org.bukkit.inventory.ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new org.bukkit.NamespacedKey("squarestar", model)); it.setItemMeta(m);
        return pl.mars.spawn(l.clone().add(0, dy * sc, 0), org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag("ss_deco");
            d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setViewRange(0.3f);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateY((float) Math.toRadians(-yawFront)), new org.joml.Vector3f(sc, sc, sc), new org.joml.Quaternionf())); });
    }
    private final java.util.List<org.bukkit.entity.ItemDisplay> neons = new java.util.ArrayList<>(); private org.bukkit.scheduler.BukkitTask ambTask; private int ambT; private double[] devil; private int devilT;
    /** ambient animace: běžící světlo v neonových prstencích, jiskry kolem diamantové koule, prach v dolech, občas prachový vír na planině */
    private void ambience() {
        ambT++; boolean lab = false, mine = false, any = false; Location pl0 = null;
        for (Player p : pl.mars.getPlayers()) { any = true; var q = p.getLocation(); if (Math.hypot(q.getX() - LBX, q.getZ() - (LBZ + 2)) < 40) lab = true; if (Math.abs(q.getX() - MNX) < 30 && q.getZ() > 80 && q.getZ() < 135) mine = true; if (pl0 == null) pl0 = q; }
        if (!any) return;
        if (lab) {
            pl.mars.spawnParticle(Particle.SPORE_BLOSSOM_AIR, new Location(pl.mars, LBX + 0.5, Y + 3.5, LAB_DOOR_Z - 1.5), 6, 2.5, 1.8, 0.6, 0);
            neons.removeIf(n -> !n.isValid());
            for (int i = 0; i < neons.size(); i++) { int ph = (i + ambT) % 10; neons.get(i).setBrightness(new org.bukkit.entity.Display.Brightness(ph < 3 ? 15 : 9, ph < 3 ? 15 : 9)); }
            Location c = new Location(pl.mars, LBX + 0.5, Y + 7.5, LBZ + 2.5);
            double a = ambT * 0.35; pl.mars.spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a) * 3.8, Math.sin(a * 0.7) * 2.5, Math.sin(a) * 3.8), 1, 0, 0, 0, 0);
            pl.mars.spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a + Math.PI) * 3.8, Math.sin(a * 0.7 + 2) * 2.5, Math.sin(a + Math.PI) * 3.8), 1, 0, 0, 0, 0);
        }
        if (mine && ambT % 2 == 0) { pl.mars.spawnParticle(Particle.FALLING_DUST, new Location(pl.mars, MNX + 0.5, Y + 6, MNZ + 12.5), 6, 3, 0.3, 8, Material.RED_SAND.createBlockData());
            pl.mars.spawnParticle(Particle.LAVA, new Location(pl.mars, MNX + 4.5, Y + 1.2, MNZ + 20.5), 1, 1.2, 0, 1.2, 0); }
        // prachový vír (dust devil): 10 s spirála na nahodilém místě poblíž hráče
        if (devil == null && ambT % 120 == 0 && pl0 != null && pl0.getY() < Y + 12) { double an = Math.random() * 6.28, d = 20 + Math.random() * 25; devil = new double[]{pl0.getX() + Math.cos(an) * d, pl0.getZ() + Math.sin(an) * d}; devilT = 0; }
        if (devil != null) { devilT++; int gy = pl.mars.getHighestBlockYAt((int) devil[0], (int) devil[1]);
            for (int k = 0; k < 8; k++) { double h = k * 1.0, rad = 0.4 + h * 0.18, ang = devilT * 0.6 + k * 0.7; pl.mars.spawnParticle(Particle.DUST, devil[0] + Math.cos(ang) * rad, gy + 1 + h, devil[1] + Math.sin(ang) * rad, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(0xB5532E), 1.6f)); }
            devil[0] += 0.12; if (devilT > 90) devil = null; }
    }
    private void labDeco() {
        neons.clear(); if (ambTask != null) ambTask.cancel(); ambTask = Bukkit.getScheduler().runTaskTimer(pl, this::ambience, 60, 10);
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_deco")) e.remove();
        int cx = LBX, hz = LBZ + 2;
        // neonové prstence
        for (int ring = 0; ring < 2; ring++) { int n = ring == 0 ? 20 : 12; double rad = ring == 0 ? 11.5 : 7, yy = Y + (ring == 0 ? 6.0 : 10.0), ch = 2 * Math.PI * rad / n;
            for (int k = 0; k < n; k++) { double th = k * 2 * Math.PI / n; Location l = new Location(pl.mars, cx + 0.5 + Math.cos(th) * rad, yy + 0.5, hz + 0.5 + Math.sin(th) * rad);
                float phi = (float) -(th + Math.PI / 2);
                neons.add(pl.mars.spawn(l, org.bukkit.entity.ItemDisplay.class, d -> { var it = new org.bukkit.inventory.ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new org.bukkit.NamespacedKey("squarestar", "deco_neon")); it.setItemMeta(m);
                    d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag("ss_deco"); d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setViewRange(0.5f);
                    d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateY(phi), new org.joml.Vector3f((float) (ch * 1.02), 1f, 1f), new org.joml.Quaternionf())); })); } }
        // vlastní model dveří do trezoru (5 x 5 bloků, tloušťka 1)
        var vit = new org.bukkit.inventory.ItemStack(Material.PAPER); var vm = vit.getItemMeta(); vm.setItemModel(new org.bukkit.NamespacedKey("squarestar", "deco_vault")); vit.setItemMeta(vm);
        pl.mars.spawn(new Location(pl.mars, cx + 0.5, Y + 3.5, LAB_DOOR_Z + 0.5), org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(vit); d.setPersistent(false); d.addScoreboardTag("ss_deco");
            d.setBrightness(new org.bukkit.entity.Display.Brightness(13, 13)); d.setViewRange(0.45f);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateY((float) Math.PI), new org.joml.Vector3f(5f, 5f, 1.25f), new org.joml.Quaternionf())); });
        // pracovní stanice u stolů (crafting table + monitor + počítač + židle)
        int[][] desks = {{-9, 7}, {9, 7}, {-4, 10}, {4, 10}};
        for (int i = 0; i < desks.length; i++) { int tx = cx + desks[i][0], tz = hz + desks[i][1];
            double fx = cx - tx, fz = hz - tz, len = Math.hypot(fx, fz); fx /= len; fz /= len;   // směr ke středu sálu
            float yawF = (float) Math.toDegrees(Math.atan2(-fx, fz)) - 180f;
            deco(new Location(pl.mars, tx + 0.5 - fz * 0.2, Y + 2.0, tz + 0.5 + fx * 0.2), "deco_monitor", 0.8f, yawF, 0.5);
            deco(new Location(pl.mars, tx + 0.5 + fz * 1.0, Y + 1.0, tz + 0.5 - fx * 1.0), "deco_pc", 0.9f, yawF, 0.5);
            deco(new Location(pl.mars, tx + 0.5 + fx * 1.6, Y + 1.0, tz + 0.5 + fz * 1.6), "deco_chair", 0.85f, yawF + 180f, 0.5);
            if (i == 2) deco(new Location(pl.mars, tx + 0.5 - fz * 0.28, Y + 2.0, tz + 0.5 + fx * 0.28), "deco_cake", 0.45f, yawF, 0.5); }
    }
    /** vesničané-horníci: v tunelu a jeskyni dolů mlátí krumpáčem do stěny (odlétají kousky kamene) */
    private org.bukkit.scheduler.BukkitTask minerTask; private int minerT;
    private final java.util.List<Object[]> miners = new java.util.ArrayList<>();
    private void miners() {
        miners.clear();
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_miner")) e.remove();
        int hx = MNX, hz = MNZ + 6, jz = hz - 2;
        double[][] spots = {{hx - 2.2, hz + 2, 90}, {hx + 2.2, hz + 5, 270}, {hx - 6.8, jz + 4, 90}, {hx + 6.8, jz + 7, 270}, {hx - 5.5, jz + 8, 0}};
        Villager.Profession[] pr = {Villager.Profession.TOOLSMITH, Villager.Profession.MASON, Villager.Profession.ARMORER, Villager.Profession.WEAPONSMITH, Villager.Profession.MASON};
        for (int i = 0; i < spots.length; i++) { double[] sp = spots[i]; Location l = new Location(pl.mars, sp[0] + 0.5, Y + 1, sp[1] + 0.5, (float) sp[2], 0); int k = i;
            var v = pl.mars.spawn(l, Villager.class, m -> { m.setAI(false); m.setInvulnerable(true); m.setSilent(true); m.setPersistent(false); m.setCollidable(false); m.setProfession(pr[k]); m.addScoreboardTag("ss_miner"); m.setRemoveWhenFarAway(false); });
            double yr = Math.toRadians(sp[2]); double fx = -Math.sin(yr), fz = Math.cos(yr);   // směr pohledu
            var pick = pl.mars.spawn(l.clone().add(fx * 0.55, 1.0, fz * 0.55), org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(new org.bukkit.inventory.ItemStack(Material.IRON_PICKAXE)); d.setPersistent(false); d.addScoreboardTag("ss_miner");
                d.setInterpolationDuration(4); d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateY((float) -yr), new org.joml.Vector3f(0.9f, 0.9f, 0.9f), new org.joml.Quaternionf())); });
            for (int yy = 1; yy <= 2; yy++) { var rb = pl.mars.getBlockAt((int) Math.floor(l.getX() + fx * 1.0), Y + yy, (int) Math.floor(l.getZ() + fz * 1.0)); rb.setType(yy == 1 ? Material.IRON_ORE : Material.COAL_ORE, false); }
            miners.add(new Object[]{v, pick, yr, fx, fz, l});
        }
        // vozík s rudou: skládaný z blokových částí, jede po kolejích tam a zpět (všechny části se teleportují naráz s interpolací)
        cartParts.clear();
        Location c0 = new Location(pl.mars, hx + 0.5, Y + 1.0, hz - 8 + 0.5);
        Object[][] cp = {
            {Material.DEEPSLATE_TILES, -0.45f, 0.18f, -0.7f, 0.9f, 0.1f, 1.4f},
            {Material.IRON_BLOCK, -0.5f, 0.2f, -0.7f, 0.08f, 0.5f, 1.4f}, {Material.IRON_BLOCK, 0.42f, 0.2f, -0.7f, 0.08f, 0.5f, 1.4f},
            {Material.IRON_BLOCK, -0.5f, 0.2f, -0.7f, 1.0f, 0.5f, 0.08f}, {Material.IRON_BLOCK, -0.5f, 0.2f, 0.62f, 1.0f, 0.5f, 0.08f},
            {Material.RAW_IRON_BLOCK, -0.38f, 0.28f, -0.55f, 0.55f, 0.4f, 0.55f}, {Material.COPPER_ORE, 0.0f, 0.28f, 0.05f, 0.45f, 0.45f, 0.45f}, {Material.REDSTONE_ORE, -0.4f, 0.28f, 0.1f, 0.4f, 0.35f, 0.45f},
            {Material.BLACKSTONE, -0.5f, 0.0f, -0.55f, 0.12f, 0.22f, 0.22f}, {Material.BLACKSTONE, 0.38f, 0.0f, -0.55f, 0.12f, 0.22f, 0.22f},
            {Material.BLACKSTONE, -0.5f, 0.0f, 0.35f, 0.12f, 0.22f, 0.22f}, {Material.BLACKSTONE, 0.38f, 0.0f, 0.35f, 0.12f, 0.22f, 0.22f}};
        for (Object[] o : cp) { var d0 = pl.mars.spawn(c0, org.bukkit.entity.BlockDisplay.class, d -> { d.setTeleportDuration(59); d.setBlock(((Material) o[0]).createBlockData()); d.setPersistent(false); d.addScoreboardTag("ss_miner"); d.setTeleportDuration(59); d.setViewRange(0.5f);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f((float) o[1], (float) o[2], (float) o[3]), new org.joml.Quaternionf(), new org.joml.Vector3f((float) o[4], (float) o[5], (float) o[6]), new org.joml.Quaternionf())); });
            cartParts.add(d0); }
        if (minerTask != null) minerTask.cancel();
        minerTask = Bukkit.getScheduler().runTaskTimer(pl, this::minerTick, 40, 4);
    }
    private final java.util.List<org.bukkit.entity.BlockDisplay> cartParts = new java.util.ArrayList<>();
    private void minerTick() {
        minerT++;
        if (!cartParts.isEmpty() && cartParts.get(0).isValid() && minerT % 15 == 0) {   // každé 3 s nový cíl, klient jede plynule
            boolean fwd = (minerT / 15) % 2 == 0; double z = MNZ + 6 + (fwd ? 6 : -6) + 0.5;
            Location t = new Location(pl.mars, MNX + 0.5, Y + 1.0, z, 0, 0); for (var d : cartParts) if (d.isValid()) d.teleport(t);
            if (minerT % 30 == 0) pl.mars.playSound(t, Sound.ENTITY_MINECART_RIDING, 0.4f, 0.8f); } boolean any = false;
        for (Player p : pl.mars.getPlayers()) if (p.getLocation().getZ() > 60 && p.getLocation().getZ() < 150 && Math.abs(p.getLocation().getX() - MNX) < 40) { any = true; break; }
        if (!any) return;
        for (int i = 0; i < miners.size(); i++) { Object[] m = miners.get(i); var pick = (org.bukkit.entity.ItemDisplay) m[1]; if (!pick.isValid()) continue;
            double yr = (double) m[2]; int step = (minerT + i) % 4;   // 0 zvedá, 1 drží, 2 úder, 3 návrat
            float ang = step == 0 || step == 1 ? -1.3f : step == 2 ? 0.9f : 0.1f; boolean down = step == 2;
            pick.setInterpolationDelay(0); pick.setInterpolationDuration(step == 0 ? 6 : step == 2 ? 2 : 4);
            var q = new org.joml.Quaternionf().rotateY((float) -yr).rotateX(ang);
            var hv = new org.joml.Vector3f(0, -0.35f, 0); var rv = new org.joml.Vector3f(hv); q.transform(rv);   // otáčí se kolem rukojeti (ruky), ne kolem středu
            pick.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(hv).sub(rv), q, new org.joml.Vector3f(1.1f, 1.1f, 1.1f), new org.joml.Quaternionf()));
            if (m[0] instanceof Villager vv && vv.isValid()) vv.setRotation(vv.getLocation().getYaw(), down ? 28f : step == 3 ? 8f : -6f);
            if (down) { Location h = pick.getLocation().add((double) m[3] * 0.7, -0.2, (double) m[4] * 0.7);
                pl.mars.spawnParticle(Particle.BLOCK, h, 10, 0.12, 0.12, 0.12, Material.RED_SANDSTONE.createBlockData());
                pl.mars.spawnParticle(Particle.CRIT, h, 3, 0.08, 0.08, 0.08, 0.1);
                pl.mars.playSound(h, Sound.BLOCK_STONE_HIT, 0.6f, 0.7f + 0.1f * i); }
        }
    }
    private void mineGuards() {
        golemBase.clear(); guards.clear(); jackets.clear();
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_mn")) e.remove();
        int gx = MINE_GATE[0], gz = MINE_GATE[1];
        for (int side : new int[]{-1, 1}) guard(new Location(pl.mars, LBX + side * 5.0 + 0.5, Y + 1, LAB_DOOR_Z - 2.5), side);   // u dveří v laboratoři
        Location t = new Location(pl.mars, gx + 0.5, Y + 12.5, gz - 1.5);
        pl.mars.spawn(t, TextDisplay.class, d -> { d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); d.setPersistent(false); d.addScoreboardTag("ss_mn");
            d.text(U.c("&6&l⛏ DOLY\n&7přijď k bráně a otevře se")); d.setBackgroundColor(Color.fromARGB(150, 10, 10, 20));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(2f, 2f, 2f), new org.joml.Quaternionf())); });
        Location lt = new Location(pl.mars, LBX + 0.5, Y + 11, LBZ - 31.5);
        pl.mars.spawn(lt, TextDisplay.class, d -> { d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); d.setPersistent(false); d.addScoreboardTag("ss_mn");
            d.text(U.c("&b&l🧪 LABORATOŘ\n&7vstup do hory")); d.setBackgroundColor(Color.fromARGB(150, 10, 10, 20));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(2f, 2f, 2f), new org.joml.Quaternionf())); });
    }

    /** hlídka golemů: chodí podél brány tam a zpět, otáčí se za hráčem a občas mávne rukou (jako v Minecraft eventu) */
    private final java.util.List<org.bukkit.entity.IronGolem> guards = new java.util.ArrayList<>(); private final java.util.List<org.bukkit.entity.BlockDisplay> jackets = new java.util.ArrayList<>();
    /** pomalá hlídka: golemové se střídavě rozmáchnou, každých ~12 s oba společně zasalutují (jiskry + kovový zvuk) */
    private void guardAnim() {
        guards.removeIf(g -> !g.isValid()); if (guards.size() < 2) return;
        boolean near = false; for (Player p : pl.mars.getPlayers()) if (p.getLocation().distanceSquared(guards.get(0).getLocation()) < 30 * 30) { near = true; break; }
        if (!near) return;
        int t = golemT;
        if (t % 10 == 0) { boolean up = (t / 10) % 2 == 0; for (var j : jackets) if (j.isValid()) { j.setInterpolationDelay(0); j.setInterpolationDuration(20);   // dýchání saka
            j.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-0.6f - (up ? 0.02f : 0), 1.05f, -0.42f - (up ? 0.02f : 0)), new org.joml.Quaternionf(), new org.joml.Vector3f(up ? 1.24f : 1.2f, 0.95f, up ? 0.88f : 0.84f), new org.joml.Quaternionf())); } }
        if (t % 60 == 0) guards.get((t / 60) % 2).swingMainHand();
        if (t % 240 == 120) { for (var g : guards) { g.swingMainHand(); g.swingOffHand(); pl.mars.spawnParticle(Particle.ELECTRIC_SPARK, g.getLocation().add(0, 2.2, 0), 14, 0.35, 0.3, 0.35, 0.05);
            pl.mars.playSound(g.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 0.8f, 0.7f); } }
    }
    private void golemTick() {
        golemT++; guardAnim(); if (golemBase.isEmpty()) return;
        boolean any = false; for (Player p : pl.mars.getPlayers()) if (p.getLocation().getZ() > 40 && p.getLocation().getZ() < 150 && p.getLocation().getX() > -110 && p.getLocation().getX() < 40) { any = true; break; }
        if (!any) return;
        double t = golemT / 20.0;
        for (var en : golemBase.entrySet()) {
            var g = Bukkit.getEntity(en.getKey()); if (!(g instanceof org.bukkit.entity.IronGolem) || !g.isValid()) continue;
            double[] b = en.getValue(); int side = (int) b[2];
            double off = Math.sin(t * 0.9 + side * Math.PI) * 1.5;                      // chodí 3 bloky tam a zpět, golemové proti sobě
            Location to = new Location(pl.mars, b[0] + off, g.getLocation().getY(), b[1], 180, 0);
            Player near = null; double nd = 144;
            for (Player p : pl.mars.getPlayers()) { double d = p.getLocation().distanceSquared(to); if (d < nd) { nd = d; near = p; } }
            if (near != null) {                                                          // otočí se za hráčem (jen mírně, aby seděla helma a zavazadlo)
                Location eye = near.getEyeLocation(); double dx = eye.getX() - to.getX(), dz = eye.getZ() - to.getZ(), dy = eye.getY() - (to.getY() + 2.4);
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)); float dyaw = ((yaw - 180 + 540) % 360) - 180;
                to.setYaw(180 + Math.max(-40, Math.min(40, dyaw))); to.setPitch((float) Math.max(-25, Math.min(25, -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))))));
                if (nd < 49 && golemT % 140 == (side < 0 ? 0 : 70)) ((org.bukkit.entity.IronGolem) g).swingMainHand();   // pozdrav
            }
            g.teleport(to, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
    }
    /** malé 3D detaily: kamínky rozhozené po zemi lobby (každý má jinou velikost, barvu a natočení) */
    private void pebbles() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_pb")) e.remove();
        java.util.Random r = new java.util.Random(77); Material[] mats = {Material.STONE, Material.ANDESITE, Material.COBBLESTONE, Material.TUFF, Material.DEEPSLATE, Material.GRANITE, Material.RED_SAND};
        int n = 0, tries = 0;
        while (n < 140 && tries++ < 2500) {
            int x = r.nextInt(221) - 110, z = r.nextInt(221) - 110; if (Math.hypot(x, z) < 8) continue;
            if (!pl.mars.isChunkLoaded(x >> 4, z >> 4)) continue;
            int y = pl.mars.getHighestBlockYAt(x, z); if (y < Y - 1 || y > Y + 1) continue;
            Material g = pl.mars.getBlockAt(x, y, z).getType(); if (!g.isSolid() || g.name().contains("GLASS") || g.name().contains("SLAB") || g.name().contains("STAIRS") || g.name().contains("CARPET") || g.name().contains("FENCE") || g.name().contains("WALL")) continue;
            float s = 0.12f + r.nextFloat() * 0.18f; Material m = mats[r.nextInt(mats.length)];
            var rot = new org.joml.Quaternionf().rotateY(r.nextFloat() * 6.28f).rotateX((r.nextFloat() - 0.5f) * 0.5f).rotateZ((r.nextFloat() - 0.5f) * 0.5f);
            pl.mars.spawn(new Location(pl.mars, x + 0.2 + r.nextDouble() * 0.6, y + 1, z + 0.2 + r.nextDouble() * 0.6), org.bukkit.entity.BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setPersistent(false); d.addScoreboardTag("ss_pb");
                d.setViewRange(0.35f); d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-s / 2, -s * 0.15f, -s / 2), rot, new org.joml.Vector3f(s, s * (0.6f + r.nextFloat() * 0.4f), s * (0.8f + r.nextFloat() * 0.4f)), new org.joml.Quaternionf())); });
            n++;
        }
    }
    /** padací mříž dolů: hráč do 8 bloků -> zvedá se řada po řadě (zvuk), jinak se spustí */
    private void gateTick() {
        int gx = MINE_GATE[0], gz = MINE_GATE[1]; Location c = new Location(pl.mars, gx + 0.5, Y + 1, gz + 0.5);
        boolean near = false; for (Player p : pl.mars.getPlayers()) if (p.getLocation().distanceSquared(c) < 64) near = true;
        int target = near ? 8 : 0; if (gateOpen == target) return;
        if (gateOpen < target) { gateOpen++; for (int x = -3; x <= 3; x++) for (int y = 1; y <= 8; y++) pl.mars.getBlockAt(gx + x, Y + y, gz).setType(y <= gateOpen ? Material.AIR : Material.IRON_BARS, false);
            // mříž "jede" nahoru: spodní řady mizí
            for (int x = -3; x <= 3; x++) for (int y = 1; y <= 8; y++) pl.mars.getBlockAt(gx + x, Y + y, gz).setType(y <= gateOpen ? Material.AIR : Material.IRON_BARS, false); }
        else { gateOpen--; for (int x = -3; x <= 3; x++) for (int y = 1; y <= 8; y++) pl.mars.getBlockAt(gx + x, Y + y, gz).setType(y <= gateOpen ? Material.AIR : Material.IRON_BARS, false); }
        pl.mars.playSound(c, Sound.BLOCK_CHAIN_PLACE, 1f, 0.6f);
    }
    private org.bukkit.scheduler.BukkitTask launchTask;
    private void rocketNpc() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_rk")) e.remove();
        Location l = new Location(pl.mars, RKX + 3.5, Y + 1, RKZ + 9.5); l.setDirection(new org.bukkit.util.Vector(0, 0, 1));
        pl.mars.spawn(l, org.bukkit.entity.Mannequin.class, m -> { LobbyFx.npc(m, "&b&l🚀 Kosmodrom", "&eklikni a leť", "game");
            LobbyFx.suit(m, Color.fromRGB(0xF0F0F0), Material.FIREWORK_ROCKET); m.addScoreboardTag("ss_rk"); m.addScoreboardTag("ss_rk_npc"); });
        standRocket();
    }
    @EventHandler public void rocketNpcClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !e.getRightClicked().getScoreboardTags().contains("ss_rk_npc")) return;
        e.setCancelled(true); rocketDialog(e.getPlayer());
    }
    @EventHandler public void rocketNpcHit(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        if (e.getAttacked().getScoreboardTags().contains("ss_rk_npc")) { e.setCancelled(true); rocketDialog(e.getPlayer()); }
    }
    private void rocketDialog(Player p) {
        Runnable sv = () -> p.performCommand("survival"), mc = () -> p.performCommand("ss join marscity");
        if (Ranks.bedrock(p)) { sv.run(); return; }
        try {
            var once = net.kyori.adventure.text.event.ClickCallback.Options.builder().uses(1).lifetime(java.time.Duration.ofMinutes(5)).build();
            var b1 = io.papermc.paper.registry.data.dialog.ActionButton.create(U.c(Lang.t(p, "&a&l🌍 Survival")), U.c(Lang.t(p, "&7Rakety, stroje, planety")), 170,
                    io.papermc.paper.registry.data.dialog.action.DialogAction.customClick((v, a) -> Bukkit.getScheduler().runTask(pl, sv), once));
            var b2 = io.papermc.paper.registry.data.dialog.ActionButton.create(U.c(Lang.t(p, "&d&l🚀 Mars City")), U.c(Lang.t(p, "&7Vesmírné město")), 170,
                    io.papermc.paper.registry.data.dialog.action.DialogAction.customClick((v, a) -> Bukkit.getScheduler().runTask(pl, mc), once));
            var d = io.papermc.paper.dialog.Dialog.create(f -> f.empty()
                    .base(io.papermc.paper.registry.data.dialog.DialogBase.builder(U.c(Lang.t(p, "&b&l🚀 Kosmodrom"))).canCloseWithEscape(true)
                            .body(java.util.List.of(io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(U.c("&7" + Lang.t(p, "Kam poletíš?")), 300))).build())
                    .type(io.papermc.paper.registry.data.dialog.type.DialogType.multiAction(java.util.List.of(b1, b2),
                            io.papermc.paper.registry.data.dialog.ActionButton.create(U.c("&7" + Lang.t(p, "Zavřít")), null, 120, null), 2)));
            p.showDialog(d);
        } catch (Throwable t) { sv.run(); }
    }
    // ---------------- velká raketa: nastup, odpočet, odlet do nebe a portál do survivalu ----------------
    private org.bukkit.entity.ItemDisplay rocketD; private org.bukkit.entity.Interaction rocketHit;
    private final java.util.List<org.bukkit.entity.ArmorStand> seats = new java.util.ArrayList<>();
    private boolean flying; private int boardCd = -1;
    private static final float RK_S = 15.4f;
    private Location rocketBase() { return new Location(pl.mars, RKX + 0.5, Y + 1, RKZ - 2.5); }
    private void standRocket() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_rkd")) e.remove();
        Location base = rocketBase();
        var it = new org.bukkit.inventory.ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new org.bukkit.NamespacedKey("squarestar", "rocket_big")); it.setItemMeta(m);
        rocketD = pl.mars.spawn(base, org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag("ss_rkd");
            d.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.NONE); d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setTeleportDuration(1);
            d.setViewRange(4f);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0, 0.5f * RK_S, 0), new org.joml.Quaternionf(), new org.joml.Vector3f(RK_S, RK_S, RK_S), new org.joml.Quaternionf())); });
        rocketHit = pl.mars.spawn(base, org.bukkit.entity.Interaction.class, i -> { i.setInteractionWidth(7f); i.setInteractionHeight(22f); i.setPersistent(false); i.addScoreboardTag("ss_rkd"); i.addScoreboardTag("ss_rkd_board"); });
        pl.mars.spawn(base.clone().add(0, 31, 0), TextDisplay.class, d -> { d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); d.setPersistent(false); d.addScoreboardTag("ss_rkd");
            d.text(U.c("&b&l🚀 VELKÁ RAKETA\n&7Klikni a nastup &8→ &aSurvival")); d.setBackgroundColor(Color.fromARGB(140, 10, 10, 20)); d.setViewRange(2f); });
        flying = false; boardCd = -1;
        for (Player q : pl.mars.getPlayers()) if (Ranks.bedrock(q)) hideRocketFromBedrock(q);
    }
    /** Bedrock nemá vlastní modely – místo obřího „papíru“ se raketa skryje (zbyde plošina a věž). */
    private void hideRocketFromBedrock(Player q) { if (rocketD != null && rocketD.isValid()) q.hideEntity(pl, rocketD); }
    @EventHandler public void rocketBedrockJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (e.getPlayer().isOnline() && Ranks.bedrock(e.getPlayer())) hideRocketFromBedrock(e.getPlayer()); }, 40);
    }
    // interiér rakety: kabina postavená daleko od lobby, hráč v ní vidí odpočet; start se točí jako filmová scéna zvenku
    private static final int CKX = -420, CKZ = 420;
    private final java.util.Map<java.util.UUID, GameMode> riders = new java.util.HashMap<>(); private boolean cockpitBuilt;
    private Location cockpitLoc() { return new Location(pl.mars, CKX + 0.5, Y + 1, CKZ + 0.5, 180f, 8f); }
    private void buildCockpit() {
        if (cockpitBuilt) return; cockpitBuilt = true;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 0; y <= 6; y++) {
            boolean wall = Math.abs(x) == 5 || Math.abs(z) == 5, floor = y == 0, roof = y == 6; Material m = Material.AIR;
            if (floor) m = ((x + z) & 1) == 0 ? Material.SMOOTH_STONE : Material.POLISHED_DEEPSLATE;
            else if (roof) m = (Math.abs(x) <= 1 || Math.abs(z) <= 1) ? Material.SEA_LANTERN : Material.IRON_BLOCK;
            else if (wall) m = z == -5 && y >= 2 && y <= 5 && Math.abs(x) <= 4 ? Material.LIGHT_BLUE_STAINED_GLASS : (y == 1 || y == 5 ? Material.BLACKSTONE : Material.WHITE_CONCRETE);
            pl.mars.getBlockAt(CKX + x, Y + y, CKZ + z).setType(m, false); }
        for (int x = -3; x <= 3; x++) { pl.mars.getBlockAt(CKX + x, Y + 1, CKZ - 4).setType(Material.DEEPSLATE_TILES, false);
            pl.mars.getBlockAt(CKX + x, Y + 2, CKZ - 4).setType(x % 2 == 0 ? Material.REDSTONE_LAMP : Material.COMPARATOR, false);
            if (x % 2 == 0) { var bd = (org.bukkit.block.data.Lightable) Material.REDSTONE_LAMP.createBlockData(); bd.setLit(true); pl.mars.getBlockAt(CKX + x, Y + 2, CKZ - 4).setBlockData(bd, false); } }
        for (int x : new int[]{-2, 0, 2}) { var st = (org.bukkit.block.data.type.Stairs) Material.QUARTZ_STAIRS.createBlockData(); st.setFacing(org.bukkit.block.BlockFace.NORTH);
            pl.mars.getBlockAt(CKX + x, Y + 1, CKZ + 1).setBlockData(st, false); }
        for (int x : new int[]{-4, 4}) for (int z : new int[]{-3, 0, 3}) pl.mars.getBlockAt(CKX + x, Y + 3, CKZ + z).setType(Material.SEA_LANTERN, false);
    }
    private void board(Player p) {
        if (flying) { U.bar(p, Lang.en(p) ? "&cThe rocket is already flying." : "&cRaketa už letí."); return; }
        if (riders.containsKey(p.getUniqueId())) return;
        buildCockpit();
        riders.put(p.getUniqueId(), p.getGameMode() == GameMode.SPECTATOR ? GameMode.ADVENTURE : p.getGameMode());
        p.setGameMode(GameMode.ADVENTURE); p.teleport(cockpitLoc());
        p.playSound(p, Sound.BLOCK_IRON_DOOR_CLOSE, 1, 1);
        if (boardCd < 0) { boardCd = 10;
            Bukkit.getScheduler().runTaskTimer(pl, t -> {
                riders.keySet().removeIf(u -> { Player q = Bukkit.getPlayer(u); return q == null || !q.isOnline(); });
                if (riders.isEmpty()) { t.cancel(); boardCd = -1; return; }
                if (boardCd > 0) { for (var u : riders.keySet()) { Player q = Bukkit.getPlayer(u); if (q == null) continue; Location c = cockpitLoc(); c.setYaw(q.getLocation().getYaw()); c.setPitch(q.getLocation().getPitch()); q.teleport(c);
                        U.title(q, "&c&l" + boardCd, Lang.en(q) ? "&7Hold on – liftoff soon" : "&7Drž se – start za chvíli"); q.playSound(q, Sound.BLOCK_NOTE_BLOCK_BIT, 1, 0.6f + (10 - boardCd) * 0.12f);
                        if (boardCd <= 4) q.playSound(q, Sound.ENTITY_WARDEN_HEARTBEAT, 1, 1f); }
                    pl.mars.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, rocketBase(), 14, 3, 0.2, 3, 0.02); boardCd--; return; }
                t.cancel(); launch(); }, 20, 20); }
    }
    @EventHandler public void rocketBoard(PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !e.getRightClicked().getScoreboardTags().contains("ss_rkd_board")) return;
        e.setCancelled(true); board(e.getPlayer());
    }
    @EventHandler public void rocketHitBoard(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (e.getEntity().getScoreboardTags().contains("ss_rkd_board")) { e.setCancelled(true); if (e.getDamager() instanceof Player p) board(p); }
    }
    @EventHandler public void rocketSeatLeave(org.bukkit.event.entity.EntityDismountEvent e) {
        if (flying && e.getDismounted().getScoreboardTags().contains("ss_rkd")) e.setCancelled(true);   // za letu se nevystupuje
    }
    @EventHandler public void rocketQuit(org.bukkit.event.player.PlayerQuitEvent e) {
        GameMode gm = riders.remove(e.getPlayer().getUniqueId());
        if (gm != null) { e.getPlayer().setGameMode(gm); e.getPlayer().teleport(rocketBase().add(0, 0.5, 6)); }
    }
    private void launch() {
        flying = true; Location base = rocketBase();
        for (var u : riders.keySet()) { Player q = Bukkit.getPlayer(u); if (q != null) { q.setGameMode(GameMode.SPECTATOR); q.teleport(base.clone().add(14, 3, 14)); } }
        pl.mars.playSound(base, Sound.ENTITY_GENERIC_EXPLODE, 3, 0.5f); pl.mars.playSound(base, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 4, 0.4f);
        final int[] k = {0};
        Bukkit.getScheduler().runTaskTimer(pl, task -> {
            k[0]++; double up = k[0] * k[0] * 0.045;
            Location to = base.clone().add(0, up, 0);
            if (rocketD != null && rocketD.isValid()) rocketD.teleport(to);
            Location fl = to.clone().add(0, -0.3, 0);
            pl.mars.spawnParticle(Particle.FLAME, fl, 30, 1.2, 0.3, 1.2, 0.08); pl.mars.spawnParticle(Particle.LARGE_SMOKE, fl, 14, 1.6, 0.4, 1.6, 0.04);
            if (k[0] % 6 == 0) pl.mars.playSound(fl, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2, 0.6f);
            // filmová kamera: 1) od země vzhůru, 2) z boku za raketou, 3) zespodu při odletu
            double ang = Math.toRadians(40 + k[0] * 0.9); double r = k[0] < 40 ? 26 : k[0] < 80 ? 22 : 30;
            double cy = k[0] < 40 ? 3 : to.getY() + 8 - (k[0] < 80 ? 0 : 12);
            Location cam = new Location(pl.mars, base.getX() + Math.cos(ang) * r, cy, base.getZ() + Math.sin(ang) * r);
            Location aim = to.clone().add(0, 12, 0);
            cam.setDirection(aim.toVector().subtract(cam.toVector()));
            for (var u : riders.keySet()) { Player q = Bukkit.getPlayer(u); if (q == null) continue; q.teleport(cam);
                if (k[0] == 70) { q.playSound(q, Sound.BLOCK_PORTAL_TRAVEL, 0.7f, 1.2f); U.title(q, "&d&l🌀 PORTÁL", Lang.en(q) ? "&7Flying over Mars…" : "&7Letíš nad Marsem…"); } }
            if (k[0] > 92) { task.cancel();
                pl.mars.spawnParticle(Particle.FIREWORK, fl, 120, 3, 3, 3, 0.25);
                if (rocketD != null) rocketD.remove();
                for (var en : new java.util.HashMap<>(riders).entrySet()) { Player q = Bukkit.getPlayer(en.getKey()); if (q == null) continue;
                    q.setGameMode(en.getValue()); q.teleport(base.clone().add(0.5, 70, 8)); q.setFallDistance(0);   // zpět do lobby: seskok s padákem
                    q.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 20 * 25, 0, false, false, false));
                    U.title(q, "&b&l🪂 PADÁK", Lang.en(q) ? "&7Safe landing in the lobby" : "&7Bezpečné přistání v lobby"); q.playSound(q, Sound.ITEM_ELYTRA_FLYING, 1, 1);
                    Bukkit.getScheduler().runTaskTimer(pl, tk -> { if (!q.isOnline() || q.isOnGround() || q.getWorld() != pl.mars) { tk.cancel(); q.removePotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING); return; }
                        Location c = q.getLocation().add(0, 3.2, 0); for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; q.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * 1.6, 0.4 * Math.sin(i * 0.8), Math.sin(a) * 1.6), 1, 0, 0, 0, 0, new Particle.DustOptions(i % 2 == 0 ? Color.WHITE : Color.fromRGB(0xE63946), 1.6f)); }
                        q.getWorld().spawnParticle(Particle.CLOUD, q.getLocation().add(0, 1.8, 0), 1, 0.05, 0.05, 0.05, 0); }, 1, 1);  }
                riders.clear();
                Bukkit.getScheduler().runTaskLater(pl, this::standRocket, 200); }
        }, 1, 1);
    }
    /** hlídá, ať velká raketa po restartu nebo úklidu zase stojí na rampě */
    private void launchTick() { if (!flying && (rocketD == null || !rocketD.isValid())) standRocket(); }
    private static final org.bukkit.Color[] ISLE_COL = {org.bukkit.Color.fromRGB(0xE63946), org.bukkit.Color.fromRGB(0xF4C430), org.bukkit.Color.fromRGB(0x5BC0EB),
            org.bukkit.Color.fromRGB(0x7AE582), org.bukkit.Color.fromRGB(0xC77DFF), org.bukkit.Color.WHITE, org.bukkit.Color.fromRGB(0xFF8C42)};
    private static int i2(String g) { for (int i = 0; i < ISLES.length; i++) if (ISLES[i][0].equals(g)) return i; return 0; }
    @org.bukkit.event.EventHandler public void isleNpc(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        for (String tag : e.getRightClicked().getScoreboardTags()) if (tag.startsWith("ss_isle_npc:")) { e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
            e.getPlayer().performCommand("ss join " + tag.substring(12).toLowerCase()); return; }
    }
    @org.bukkit.event.EventHandler public void isleNpcPreHit(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        for (String tag : e.getAttacked().getScoreboardTags()) if (tag.startsWith("ss_isle_npc:")) { e.setCancelled(true);
            e.getPlayer().performCommand("ss join " + tag.substring(12).toLowerCase()); return; }
    }
    @org.bukkit.event.EventHandler public void isleNpcHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        for (String tag : e.getEntity().getScoreboardTags()) if (tag.startsWith("ss_isle_npc:")) { e.setCancelled(true);
            if (e.getDamager() instanceof Player p) p.performCommand("ss join " + tag.substring(12).toLowerCase()); return; }
    }

    /** hrad kousek vedle lobby: na vlastním skalním ostrově na východě, most z východní cesty */
    private void castleIsland(U.BlockQueue.Builder b, java.util.Random r) {
        int cx = 86, cz = 0;
        for (int x = -23; x <= 23; x++) for (int z = -23; z <= 23; z++) { double d = Math.hypot(x, z) / 23.0; if (d > 1) continue;
            int dep = (int) Math.round((1 - d) * 30 + r.nextInt(3));
            for (int y = 1; y <= dep; y++) b.set(cx + x, Y - y, cz + z, y > dep - 2 ? Material.MAGMA_BLOCK : r.nextInt(5) == 0 ? Material.BLACKSTONE : y < 4 ? Material.RED_TERRACOTTA : Material.RED_SANDSTONE);
            b.set(cx + x, Y, cz + z, d > 0.82 ? Material.RED_TERRACOTTA : Material.RED_SAND); }
        // most z konce východní cesty (x = 44) k hradní bráně
        for (int x = 45; x <= cx - 18; x++) for (int z = -2; z <= 2; z++) {
            b.set(x, Y, z, Math.abs(z) == 2 ? Material.POLISHED_BLACKSTONE_BRICKS : z == 0 ? Material.POLISHED_BLACKSTONE : Material.RED_NETHER_BRICKS);
            for (int y = 1; y <= 5; y++) b.set(x, Y + y, z, Material.AIR);
            if (Math.abs(z) == 2) b.set(x, Y + 1, z, Material.POLISHED_BLACKSTONE_WALL);
            if (Math.abs(z) == 2 && x % 6 == 0) { b.set(x, Y + 2, z, Material.POLISHED_BLACKSTONE_WALL); b.set(x, Y + 3, z, Material.LANTERN); }
            if (z == 0 && x % 8 == 0) b.fill(x, Y - 12, z, x, Y - 1, z, Material.POLISHED_BLACKSTONE_BRICKS);   // pilíře mostu
        }
        castle(b, r, cx, cz);
    }
    /** středověký hrad podle Adamovy předlohy: kamenné hradby s cimbuřím, kulaté věže s oranžovými kuželovými střechami,
     *  hlavní síň se sedlovou střechou a vikýři, vysoký donjon s věžičkami, brána s obloukem, nádvoří se stromy */
    private void castle(U.BlockQueue.Builder b, java.util.Random r, int cx, int cz) {
        for (int x = -22; x <= 22; x++) for (int z = -22; z <= 22; z++) if (Math.hypot(x, z) <= 22.5) for (int y = 1; y <= 70; y++) b.set(cx + x, Y + y, cz + z, Material.AIR);
        // nádvoří
        for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) if (Math.hypot(x, z) <= 17.5)
            b.set(cx + x, Y, cz + z, r.nextInt(4) == 0 ? Material.GRASS_BLOCK : Math.abs(z) <= 1 ? Material.DIRT_PATH : r.nextInt(3) == 0 ? Material.COBBLESTONE : Material.STONE_BRICKS);
        // hradby (osmiúhelník r=18) s cimbuřím a ochozem
        int R = 18;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.max(Math.abs(x), Math.abs(z)) * 0.72 + (Math.abs(x) + Math.abs(z)) * 0.28 * 0.72 / 0.72 * 0.5;
            boolean ring = Math.abs(Math.hypot(x, z) - R) < 0.8;
            if (!ring) continue;
            for (int y = 1; y <= 8; y++) b.set(cx + x, Y + y, cz + z, stone(r, y));
            if (((x + z) & 1) == 0) b.set(cx + x, Y + 9, cz + z, Material.STONE_BRICK_WALL);
            if (y0(0) && r.nextInt(14) == 0) b.set(cx + x, Y + 5, cz + z, Material.IRON_BARS);
        }
        // ochoz na vnitřní straně
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double h = Math.hypot(x, z); if (h > R - 2.2 && h < R - 0.6) b.set(cx + x, Y + 8, cz + z, Material.SPRUCE_SLAB); }
        // brána na západě (k mostu) s obloukem a dvěma věžičkami
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= (Math.abs(z) == 2 ? 4 : 5); y++) for (int x = -R - 1; x <= -R + 2; x++) b.set(cx + x, Y + y, cz + z, Material.AIR);
        for (int z = -2; z <= 2; z++) b.set(cx - R - 1, Y + 6, cz + z, Material.CHISELED_STONE_BRICKS);
        for (int s2 : new int[]{-4, 4}) tower(b, r, cx - R, cz + s2, 2, 12, 6);
        // kulaté věže na hradbách
        for (int a = 30; a < 360; a += 60) { double rad = Math.toRadians(a); tower(b, r, cx + (int) Math.round(Math.cos(rad) * R), cz + (int) Math.round(Math.sin(rad) * R), 3, 14 + (a % 120 == 30 ? 3 : 0), 9); }
        // hlavní síň (sever): 18×9, sedlová střecha, okna, vikýře
        int hx0 = cx - 9, hx1 = cx + 8, hz0 = cz - 15, hz1 = cz - 7, hh = 9;
        for (int x = hx0; x <= hx1; x++) for (int z = hz0; z <= hz1; z++) for (int y = 1; y <= hh; y++) {
            boolean wall = x == hx0 || x == hx1 || z == hz0 || z == hz1;
            b.set(x, Y + y, z, !wall ? Material.AIR : (y == 4 || y == 7) && (x % 3 == 0 || z % 3 == 0) && x != hx0 && x != hx1 ? Material.GLASS_PANE : stone(r, y));
        }
        for (int x = hx0; x <= hx1; x++) for (int z = hz0; z <= hz1; z++) b.set(x, Y, z, Material.SPRUCE_PLANKS);
        gable(b, hx0 - 1, hx1 + 1, hz0 - 1, hz1 + 1, Y + hh + 1);
        for (int x = hx0 + 3; x <= hx1 - 3; x += 5) dormer(b, x, Y + hh + 2, hz1 + 1);
        for (int z = hz0 + 2; z <= hz1 - 2; z += 2) b.set(cx, Y + 1, z, Material.RED_CARPET);
        // trůnní sál: pódium, zlatý trůn s diamantem, sloupy, lustry, prapory, hodovní stoly
        for (int x = cx - 3; x <= cx + 3; x++) { b.set(x, Y + 1, hz0 + 1, Material.POLISHED_BLACKSTONE_BRICKS); b.set(x, Y + 1, hz0 + 2, Material.POLISHED_BLACKSTONE_BRICK_SLAB); }
        for (int x = cx - 2; x <= cx + 2; x++) b.set(x, Y + 2, hz0 + 1, Material.RED_CARPET);
        for (int y = 2; y <= 4; y++) b.set(cx, Y + y, hz0 + 1, Material.GOLD_BLOCK);
        b.set(cx - 1, Y + 2, hz0 + 1, Material.GOLD_BLOCK); b.set(cx + 1, Y + 2, hz0 + 1, Material.GOLD_BLOCK); b.set(cx, Y + 5, hz0 + 1, Material.DIAMOND_BLOCK);
        { var st = (org.bukkit.block.data.type.Stairs) Material.RED_NETHER_BRICK_STAIRS.createBlockData(); st.setFacing(org.bukkit.block.BlockFace.NORTH); b.set(cx, Y + 2, hz0 + 2, st); }
        b.set(cx - 2, Y + 2, hz0 + 1, Material.SOUL_LANTERN); b.set(cx + 2, Y + 2, hz0 + 1, Material.SOUL_LANTERN);
        for (int x = hx0 + 2; x <= hx1 - 2; x += 4) for (int zz : new int[]{hz0 + 2, hz1 - 2}) { if (Math.abs(x - cx) <= 3 && zz == hz0 + 2) continue;
            for (int y = 1; y <= hh; y++) b.set(x, Y + y, zz, Material.QUARTZ_PILLAR); }
        for (int x = hx0 + 2; x <= hx1 - 2; x += 5) { b.set(x, Y + hh, cz - 11, Material.IRON_CHAIN); b.set(x, Y + hh - 1, cz - 11, Material.IRON_CHAIN);
            b.set(x, Y + hh - 2, cz - 11, Material.LANTERN); b.set(x - 1, Y + hh - 2, cz - 11, Material.LANTERN); b.set(x + 1, Y + hh - 2, cz - 11, Material.LANTERN); }
        for (int x = hx0 + 3; x <= hx1 - 3; x += 3) { if (Math.abs(x - cx) <= 3) continue; b.set(x, Y + 5, hz0 + 1, Material.RED_WOOL); b.set(x, Y + 6, hz0 + 1, Material.RED_WOOL); b.set(x, Y + 7, hz0 + 1, Material.GOLD_BLOCK); }
        for (int x = hx0 + 2; x <= hx1 - 2; x++) if (Math.abs(x - cx) > 3) b.set(x, Y + 1, cz - 10, Material.DARK_OAK_PLANKS);
        b.set(hx0 + 3, Y + 2, cz - 10, Material.CAKE); b.set(hx1 - 3, Y + 2, cz - 10, Material.CANDLE_CAKE);
        for (int x = hx0 + 2; x <= hx1 - 2; x += 4) { b.set(x, Y + 6, hz0 + 1, Material.LANTERN); b.set(x, Y + 6, hz1 - 1, Material.LANTERN); }
        for (int y = 1; y <= 3; y++) for (int x = cx - 1; x <= cx + 1; x++) b.set(x, Y + y, hz1, Material.AIR);   // vchod
        // menší dům (jih) se střechou
        int sx0 = cx - 6, sx1 = cx + 4, sz0 = cz + 8, sz1 = cz + 13;
        for (int x = sx0; x <= sx1; x++) for (int z = sz0; z <= sz1; z++) for (int y = 1; y <= 6; y++) {
            boolean wall = x == sx0 || x == sx1 || z == sz0 || z == sz1;
            b.set(x, Y + y, z, !wall ? Material.AIR : y == 3 && (x & 1) == 0 && z == sz0 ? Material.GLASS_PANE : y <= 2 ? Material.STONE_BRICKS : Material.WHITE_TERRACOTTA);
        }
        gable(b, sx0 - 1, sx1 + 1, sz0 - 1, sz1 + 1, Y + 7);
        for (int y = 1; y <= 2; y++) b.set(cx - 1, Y + y, sz0, Material.AIR);
        // donjon (východ): 9×9, 34 vysoký, rohové věžičky, kuželová střecha
        int kx = cx + 8, kz = cz + 1, kh = 34;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = 1; y <= kh; y++) {
            boolean wall = Math.abs(x) == 4 || Math.abs(z) == 4;
            b.set(kx + x, Y + y, kz + z, !wall ? (y % 8 == 0 ? Material.SPRUCE_PLANKS : Material.AIR)
                    : (y % 7 == 4 && (x == 0 || z == 0)) ? Material.GLASS_PANE : stone(r, y));
        }
        for (int y = 1; y <= 3; y++) b.set(kx - 4, Y + y, kz, Material.AIR);
        for (int y = 1; y < kh; y++) { int k = y % 16; int sx = k < 4 ? -3 + k : k < 8 ? 3 : k < 12 ? 3 - (k - 8) : -3, sz = k < 4 ? -3 : k < 8 ? -3 + (k - 4) : k < 12 ? 3 : 3 - (k - 12);
            if (y % 8 != 0) b.set(kx + sx, Y + y, kz + sz, Material.SPRUCE_SLAB); }   // točité schodiště (pro oko)
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (Math.abs(x) == 5 || Math.abs(z) == 5) { b.set(kx + x, Y + kh, kz + z, Material.STONE_BRICKS); if (((x + z) & 1) == 0) b.set(kx + x, Y + kh + 1, kz + z, Material.STONE_BRICK_WALL); }
        for (int x = -3; x <= 3; x++) { b.set(kx + x, Y + 9, kz - 3, Material.BOOKSHELF); b.set(kx + x, Y + 10, kz - 3, Material.BOOKSHELF); b.set(kx + x, Y + 9, kz + 3, Material.BOOKSHELF); }
        b.set(kx, Y + 9, kz, Material.ENCHANTING_TABLE); b.set(kx + 2, Y + 9, kz + 1, Material.LECTERN);
        b.set(kx - 3, Y + 17, kz - 2, Material.ANVIL); b.set(kx - 3, Y + 17, kz, Material.SMITHING_TABLE); b.set(kx - 3, Y + 17, kz + 2, Material.GRINDSTONE);
        for (int z = -2; z <= 2; z++) b.set(kx + 3, Y + 17, kz + z, Material.BARREL);
        { var bf = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); bf.setPart(org.bukkit.block.data.type.Bed.Part.FOOT); bf.setFacing(org.bukkit.block.BlockFace.SOUTH);
          var bh = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); bh.setPart(org.bukkit.block.data.type.Bed.Part.HEAD); bh.setFacing(org.bukkit.block.BlockFace.SOUTH);
          b.set(kx + 2, Y + 25, kz - 1, bf); b.set(kx + 2, Y + 25, kz, bh); }
        b.set(kx - 2, Y + 25, kz + 2, Material.CHEST);
        cone(b, kx, kz, Y + kh + 1, 4, 12);
        for (int[] c : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) tower(b, r, kx + c[0], kz + c[1], 1, kh - 6 + 9, 0) ;
        b.set(kx, Y + kh + 14, kz, Material.LIGHTNING_ROD);
        // stromy a lucerny na nádvoří
        for (int[] t : new int[][]{{-10, 5}, {-6, -4}, {2, 6}, {-12, -2}}) { b.fill(cx + t[0], Y + 1, cz + t[1], cx + t[0], Y + 4, cz + t[1], Material.OAK_LOG);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 4; y <= 6; y++) if (Math.abs(x) + Math.abs(z) + (y - 4) <= 3 && !(x == 0 && z == 0 && y < 6)) b.set(cx + t[0] + x, Y + y, cz + t[1] + z, Material.OAK_LEAVES); }
        for (int x = -14; x <= -4; x += 5) for (int zz : new int[]{-3, 3}) { b.set(cx + x, Y + 1, cz + zz, Material.STONE_BRICK_WALL); b.set(cx + x, Y + 2, cz + zz, Material.STONE_BRICK_WALL); b.set(cx + x, Y + 3, cz + zz, Material.LANTERN); }
        // prapory
        for (int a = 30; a < 360; a += 120) { double rad = Math.toRadians(a); int x = cx + (int) Math.round(Math.cos(rad) * R), z = cz + (int) Math.round(Math.sin(rad) * R);
            b.fill(x, Y + 27, z, x, Y + 30, z, Material.SPRUCE_FENCE); b.set(x + 1, Y + 30, z, Material.YELLOW_WOOL); b.set(x + 2, Y + 30, z, Material.YELLOW_WOOL); b.set(x + 1, Y + 29, z, Material.YELLOW_WOOL); }
    }
    private static Material stone(java.util.Random r, int y) {
        int k = r.nextInt(10); return y == 1 ? Material.COBBLESTONE : k == 0 ? Material.MOSSY_STONE_BRICKS : k == 1 ? Material.CRACKED_STONE_BRICKS : k == 2 ? Material.ANDESITE : Material.STONE_BRICKS;
    }
    /** kulatá věž s kuželovou střechou (oranžová taška) */
    private void tower(U.BlockQueue.Builder b, java.util.Random r, int x0, int z0, int rad, int h, int roof) {
        for (int x = -rad - 1; x <= rad + 1; x++) for (int z = -rad - 1; z <= rad + 1; z++) { double d = Math.hypot(x, z); if (d > rad + 0.5) continue;
            for (int y = 1; y <= h; y++) b.set(x0 + x, Y + y, z0 + z, d > rad - 0.5 ? ((y % 6 == 3 && (x == 0 || z == 0)) ? Material.GLASS_PANE : stone(r, y)) : Material.AIR); }
        for (int x = -rad - 1; x <= rad + 1; x++) for (int z = -rad - 1; z <= rad + 1; z++) if (Math.hypot(x, z) <= rad + 1.5) b.set(x0 + x, Y + h, z0 + z, Material.STONE_BRICKS);
        cone(b, x0, z0, Y + h + 1, rad + 1, roof <= 0 ? (rad + 1) * 3 : roof);
    }
    /** kuželová střecha z oranžových/cihlových bloků se špičkou */
    private void cone(U.BlockQueue.Builder b, int x0, int z0, int y0, int rad, int h) {
        for (int y = 0; y < h; y++) { double rr = rad + 0.5 - (rad + 0.5) * y / h; if (rr < 0.3) rr = 0.3;
            for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) { double d = Math.hypot(x, z);
                if (d <= rr && d > rr - 1.3) b.set(x0 + x, y0 + y, z0 + z, (y + x + z) % 5 == 0 ? Material.BRICKS : Material.ORANGE_TERRACOTTA); } }
        b.set(x0, y0 + h, z0, Material.DARK_OAK_FENCE); b.set(x0, y0 + h + 1, z0, Material.DARK_OAK_FENCE);
    }
    /** sedlová střecha podél osy X */
    private void gable(U.BlockQueue.Builder b, int x0, int x1, int z0, int z1, int y0) {
        int half = (z1 - z0) / 2;
        for (int k = 0; k <= half; k++) for (int x = x0; x <= x1; x++) {
            Material m = (x + k) % 6 == 0 ? Material.BRICKS : Material.ORANGE_TERRACOTTA;
            b.set(x, y0 + k, z0 + k, m); b.set(x, y0 + k, z1 - k, m);
            if (x == x0 || x == x1) for (int z = z0 + k + 1; z < z1 - k; z++) b.set(x, y0 + k, z, Material.WHITE_TERRACOTTA);
        }
    }
    private void dormer(U.BlockQueue.Builder b, int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) b.set(x + dx, y + dy, z, dx == 0 && dy == 1 ? Material.GLASS_PANE : Material.WHITE_TERRACOTTA);
        b.set(x - 1, y + 3, z, Material.ORANGE_TERRACOTTA); b.set(x, y + 3, z, Material.ORANGE_TERRACOTTA); b.set(x + 1, y + 3, z, Material.ORANGE_TERRACOTTA); b.set(x, y + 4, z, Material.ORANGE_TERRACOTTA);
    }

    /** Úklid staré blokové Země (od verze 2.2 je Země 3D model, který se točí). */
    private void earth(U.BlockQueue.Builder b) {
        b.fill(-34 - 16, Y + 50 - 16, 66 - 16, -34 + 16, Y + 50 + 16, 66 + 16, Material.AIR);
    }

    /** tramvaj na neonové jednokolejce (jezdí dokola) */
    private org.bukkit.scheduler.BukkitTask tram;
    private void spawnTram() {
        if (tram != null) tram.cancel();
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_tram")) e.remove();
        java.util.List<org.bukkit.entity.BlockDisplay> parts = new java.util.ArrayList<>();
        float[][] pp = {{-0.9f, 0f, -3f, 1.8f, 1.6f, 6f}, {-0.95f, 0.8f, -2.8f, 1.9f, 0.5f, 5.6f}, {-0.6f, 1.6f, -2.6f, 1.2f, 0.15f, 5.2f}, {-0.5f, 0.3f, 2.95f, 1.0f, 0.4f, 0.1f}};
        Material[] mm = {Material.WHITE_CONCRETE, Material.CYAN_STAINED_GLASS, Material.MAGENTA_CONCRETE, Material.SEA_LANTERN};
        Location l0 = new Location(pl.mars, 40, Y + 9.5, 0);
        for (int i = 0; i < pp.length; i++) { float[] q = pp[i]; Material m = mm[i];
            parts.add(pl.mars.spawn(l0, org.bukkit.entity.BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setTeleportDuration(2); d.setPersistent(false); d.addScoreboardTag("ss_tram");
                d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(q[0], q[1], q[2]), new org.joml.Quaternionf(), new org.joml.Vector3f(q[3], q[4], q[5]), new org.joml.Quaternionf())); })); }
        double[] ang = {0};
        tram = org.bukkit.Bukkit.getScheduler().runTaskTimer(pl, () -> {
            ang[0] += 0.006;
            Location l = new Location(pl.mars, Math.cos(ang[0]) * 40 + 0.5, Y + 9.5, Math.sin(ang[0]) * 40 + 0.5);
            l.setYaw((float) Math.toDegrees(ang[0]));
            for (var d : parts) if (d.isValid()) d.teleport(l);
        }, 2, 2);
    }

    public void spawnHolo() {
        isleLabels();
        rocketNpc();
        if (pl.rpg != null) pl.rpg.spawnNpc(new Location(pl.mars, 86 + 1.5, Y + 1, -15 + 4.5));
        mineGuards(); miners(); labDeco();
        pebbles();
        if (golemTask != null) golemTask.cancel();
        golemTask = Bukkit.getScheduler().runTaskTimer(pl, this::golemTick, 60, 1);
        if (gateTask != null) gateTask.cancel();
        gateTask = Bukkit.getScheduler().runTaskTimer(pl, this::gateTick, 40, 4);
        if (launchTask != null) launchTask.cancel();
        launchTask = Bukkit.getScheduler().runTaskTimer(pl, this::launchTick, 20 * 60, 20);
        if (portalTask != null) portalTask.cancel();
        portalTask = org.bukkit.Bukkit.getScheduler().runTaskTimer(pl, this::portalTick, 20, 5);
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_tram")) e.remove();
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_holo_lobby")) e.remove();
        Location l = new Location(pl.mars, 0.5, Y + 4.2, 6.5);
        TextDisplay holo = pl.mars.spawn(l, TextDisplay.class, t -> {
            t.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
            t.addScoreboardTag("ss_holo_lobby");
            t.setPersistent(false);
        });
        Holo.dual(holo, "&c&l♂ SQUARESTAR ♂\n&6Minihry na Marsu\n&7Nízká gravitace všude!\n\n&eNPC za tebou &7nebo &eKompas &7= minihry\n&dBedny &7jsou přímo před tebou\n&bDvojskok: &7skoč 2x");
    }

    /** Uloží lobby inventář (klíče, odměny z beden) do dat hráče, než jde do hry. */
    public void saveInv(Player p) {
        byte[] data = org.bukkit.inventory.ItemStack.serializeItemsAsBytes(p.getInventory().getContents());
        p.getPersistentDataContainer().set(U.key("lobby_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY, data);
    }

    /** vrátí lobby inventář uložený před odchodem (survival, hra), pokud nějaký je */
    public void restoreInv(Player p) {
        var pdc = p.getPersistentDataContainer();
        byte[] saved = pdc.get(U.key("lobby_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY);
        if (saved == null) return;
        pdc.remove(U.key("lobby_inv"));
        try { p.getInventory().setContents(org.bukkit.inventory.ItemStack.deserializeItemsFromBytes(saved)); }
        catch (IllegalArgumentException ex) { pl.getLogger().warning("Inventar " + p.getName() + " nelze obnovit: " + ex.getMessage()); }
    }

    public void send(Player p) {
        var pdc = p.getPersistentDataContainer();
        byte[] saved = pdc.get(U.key("lobby_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY);
        // bez uloženého inventáře: z minihry nic nepřenášet (žádná zlatá jablka do lobby), jinak nechat co má
        boolean fromGame = pl.isArena(p.getWorld()) || (pl.redstone != null && p.getWorld() == pl.redstone.world);
        org.bukkit.inventory.ItemStack[] contents = saved != null
                ? org.bukkit.inventory.ItemStack.deserializeItemsFromBytes(saved)
                : fromGame ? new org.bukkit.inventory.ItemStack[0] : p.getInventory().getContents().clone();
        pdc.remove(U.key("lobby_inv"));
        pdc.remove(U.key("rs_inv"));   // inventář z redstonu je tímhle nahrazený
        U.reset(p, GameMode.ADVENTURE);
        try { p.getInventory().setContents(contents); } catch (IllegalArgumentException ex) { pl.getLogger().warning("Inventar " + p.getName() + " nelze obnovit: " + ex.getMessage()); }
        p.teleport(spawn());
        giveItems(p);
        pl.applyGravity(p);
        pl.games.deliverRewards(p);
    }

    public void giveItems(Player p) {
        if (cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld())) return;   // v survivalu žádné lobby věci
        // úklid zdvojených lobby itemů (mimo jejich sloty)
        for (int i = 9; i < 36; i++) if (U.tagOf(p.getInventory().getItem(i), "ss_lobby") != null) p.getInventory().setItem(i, null);
        place(p, 0, Gui.skin(p, U.tag(U.item(Material.COMPASS, 1, "&6&l♂ Minihry &7(pravý klik)", "&7Vyber si minihru na Marsu"), "ss_lobby", "games"), "icon_menu_games"));
        place(p, 1, Gui.skin(p, pl.coins.menuItem(), "icon_menu_shop"));
        if (pl.xmas.active()) place(p, 7, Gui.skin(p, U.tag(U.item(Material.RED_SHULKER_BOX, 1, "&c&l❄ Adventní kalendář &7(pravý klik)", "&7Každý den dárek a mince!"), "ss_lobby", "advent"), "gift_red"));
        else if (U.tagOf(p.getInventory().getItem(7), "ss_lobby") != null) p.getInventory().setItem(7, null);
        place(p, 2, Gui.skin(p, U.tag(U.item(Material.PLAYER_HEAD, 1, "&d&l♥ Přátelé &7(pravý klik)", "&7Kdo je online a co hraje"), "ss_lobby", "friends"), "icon_menu_friends"));
        place(p, 3, pl.progress.menuItem(p));
        place(p, 4, Gui.skin(p, pl.cosmetics.menuItem(), "icon_menu_cosmetics"));
        place(p, 5, U.tag(U.item(Material.JUKEBOX, 1, "&d&l♫ Hudba &7(pravý klik)", "&7Vyber skladbu a sestav playlist"), "ss_lobby", "music"));
        place(p, 6, Gui.skin(p, U.tag(U.item(Material.WRITABLE_BOOK, 1, "&e&l♂ Co je nové &7(pravý klik)", "&7Novinky na serveru"), "ss_lobby", "news"), "icon_menu_news"));
        place(p, 8, Gui.skin(p, U.tag(U.item(Material.ENDER_EYE, 1, "&b&lZpět na spawn", "&7Teleport na náměstí"), "ss_lobby", "spawn"), "icon_menu_spawn"));
        pl.cosmetics.apply(p);
        pl.levels.showBar(p);
        pl.fly.restore(p);
    }

    /** dá lobby item do slotu; co tam bylo (klíče, odměny), se jen přesune jinam */
    private void place(Player p, int slot, org.bukkit.inventory.ItemStack it) {
        var cur = p.getInventory().getItem(slot);
        p.getInventory().setItem(slot, Lang.item(p, it));
        if (cur != null && !cur.getType().isAir() && U.tagOf(cur, "ss_lobby") == null)
            for (var left : p.getInventory().addItem(cur).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
    }

    boolean inLobby(Player p) { return p.getWorld() == pl.mars; }
    /** předmět bez značek pluginu (obyčejný vanilla předmět) */
    static boolean tagless(org.bukkit.inventory.ItemStack it) { return it == null || !it.hasItemMeta() || it.getItemMeta().getPersistentDataContainer().getKeys().isEmpty(); }

    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (pl.getConfig().getBoolean("lobby.force-on-join", true)) Bukkit.getScheduler().runTask(pl, () -> send(p));
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline()) return;
            p.showTitle(net.kyori.adventure.title.Title.title(U.c("&c&l♂ &6&lSQUARE&c&lSTAR &c&l♂"), U.c(Lang.t(p, "&7Vítej na Marsu, &e") + p.getName() + "&7!"),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(600), java.time.Duration.ofMillis(2500), java.time.Duration.ofMillis(800))));
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.3f);
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 20, 0.6, 1, 0.6, 0.05);
        }, 20);
    }

    @EventHandler public void respawn(PlayerRespawnEvent e) {
        if (e.getPlayer().getWorld() == pl.mars) e.setRespawnLocation(spawn());
    }

    @EventHandler(priority = EventPriority.HIGH) public void interact(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL) return;
        String t = U.tagOf(e.getItem(), "ss_lobby");
        if (t == null) return;
        e.setCancelled(true);
        if (t.equals("games")) pl.games.openMenu(e.getPlayer());
        else if (t.equals("spawn")) e.getPlayer().teleport(spawn());
        else if (t.equals("cosmetics")) pl.cosmetics.open(e.getPlayer());
        else if (t.equals("friends")) pl.friends.open(e.getPlayer());
        else if (t.equals("news")) pl.news.open(e.getPlayer());
        else if (t.equals("shop")) pl.coins.open(e.getPlayer());
        else if (t.equals("music")) e.getPlayer().performCommand("hudba");
        else if (t.equals("profile")) pl.progress.open(e.getPlayer());
        else if (t.equals("advent")) pl.xmas.openCalendar(e.getPlayer());
    }

    private boolean admin(Player p) { return p.hasPermission("squarestar.admin") && p.getGameMode() == GameMode.CREATIVE; }

    @EventHandler public void brk(BlockBreakEvent e) { if (inLobby(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void place(BlockPlaceEvent e) { if (inLobby(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void drop(PlayerDropItemEvent e) { if (inLobby(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void dmg(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && inLobby(p)) e.setCancelled(true); }
    @EventHandler public void food(FoodLevelChangeEvent e) { if (e.getEntity() instanceof Player p && inLobby(p)) e.setCancelled(true); }
    @EventHandler public void move(PlayerMoveEvent e) {
        if (e.getTo().getY() < Y - 40 && inLobby(e.getPlayer())) e.getPlayer().teleport(spawn());
    }
    @EventHandler public void swap(PlayerSwapHandItemsEvent e) { if (inLobby(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }

    public static List<String> help() {
        return List.of("&6/ss hry &7- menu miniher", "&6/ss join <hra> &7- připojit se", "&6/ss leave &7- opustit hru", "&6/ss lobby &7- zpět na Mars", "&6/ss top &7- tvoje statistiky", "&6/ss novinky &7- co je nové",
                "&6/pritel &7- přátelé", "&6/fly &7- létání (VIP+, YouTuber...)", "&6/ss redstone pridat <hráč> &7- spoluhráč na pozemku", "&6/ss lag &7- výkon serveru");
    }
}
