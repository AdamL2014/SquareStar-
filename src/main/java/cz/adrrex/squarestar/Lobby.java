package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.Player;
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
    public static final int LOBBY_VER = 47;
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
            b.set(x, topY, z, d <= 17 ? (d >= 15 ? Material.RED_NETHER_BRICKS : Material.SMOOTH_RED_SANDSTONE) : h > 14 ? (r.nextInt(3) == 0 ? Material.BROWN_TERRACOTTA : Material.RED_TERRACOTTA) : top[r.nextInt(top.length)]);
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
        // raketa
        int rx = 32, rz = 30;
        for (int y = 0; y < 16; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            if (x * x + z * z <= 5) b.set(rx + x, Y + 1 + y, rz + z, y % 5 == 4 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);
        for (int y = 0; y < 5; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (y < 3 || (x == 0 && z == 0)) b.set(rx + x, Y + 17 + y, rz + z, Material.RED_CONCRETE);
        for (int[] f : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) b.fill(rx + f[0], Y + 1, rz + f[1], rx + f[0], Y + 4, rz + f[1], Material.GRAY_CONCRETE);
        b.set(rx, Y + 9, rz - 2, Material.LIGHT_BLUE_STAINED_GLASS);
        decorate(b, r);
        castleIsland(b, r);
        clearIslands(b);   // ostrovy miniher zrušeny (4.6.102)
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
    /** smaže staré ostrovy miniher, mosty, brány a paprsky (lobby a hrad zůstanou) */
    private void clearIslands(U.BlockQueue.Builder b) {
        for (int i = 0; i < ISLES.length; i++) { double ang = Math.toRadians((int) ISLES[i][2]);
            for (double t = 56; t <= ISLE_D + ISLE_R + 2; t += 0.5) for (int w2 = -ISLE_R - 1; w2 <= ISLE_R + 1; w2++) {
                if (t < ISLE_D - ISLE_R - 1 && Math.abs(w2) > 3) continue;
                int x = (int) Math.round(Math.cos(ang) * t - Math.sin(ang) * w2), z = (int) Math.round(Math.sin(ang) * t + Math.cos(ang) * w2);
                if (Math.hypot(x, z) <= 56 || Math.hypot(x - 86, z) <= 25) continue;
                for (int y = -25; y <= 30; y++) b.set(x, Y + y, z, Material.AIR); } }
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
    private void castle(U.BlockQueue.Builder b, java.util.Random r, int cx, int cz) {
        int W = 12;
        Material brick = Material.RED_NETHER_BRICKS, dark = Material.POLISHED_BLACKSTONE_BRICKS, glow = Material.ORANGE_STAINED_GLASS;
        // srovnat terén a příkop
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
            int ax = Math.abs(x), az = Math.abs(z);
            for (int y = 1; y <= 45; y++) b.set(cx + x, Y + y, cz + z, Material.AIR);
            boolean moat = Math.max(ax, az) >= 15 && Math.max(ax, az) <= 17;
            if (Math.hypot(x, z) > 22.5) continue;
            for (int y = -4; y <= 0; y++) b.set(cx + x, Y + y, cz + z, y == 0 ? (moat ? Material.MAGMA_BLOCK : Math.max(ax, az) > 17 ? Material.RED_TERRACOTTA : (x + z) % 2 == 0 ? Material.POLISHED_BLACKSTONE : Material.POLISHED_BLACKSTONE_BRICKS) : Material.RED_SANDSTONE);
            if (moat) { b.set(cx + x, Y, cz + z, Material.LAVA); b.set(cx + x, Y - 1, cz + z, Material.MAGMA_BLOCK); }
        }
        // most přes příkop k bráně (brána směrem na západ, k náměstí)
        for (int x = -18; x <= -12; x++) for (int z = -2; z <= 2; z++) { b.set(cx + x, Y, cz + z, Math.abs(z) == 2 ? dark : Material.POLISHED_BLACKSTONE); if (Math.abs(z) == 2) b.set(cx + x, Y + 1, cz + z, Material.POLISHED_BLACKSTONE_WALL); }
        // hradby s cimbuřím a ochozem
        for (int x = -W; x <= W; x++) for (int z = -W; z <= W; z++) {
            if (Math.abs(x) != W && Math.abs(z) != W) continue;
            for (int y = 1; y <= 10; y++) b.set(cx + x, Y + y, cz + z, y == 5 && (x + z) % 4 == 0 ? glow : y % 4 == 0 ? dark : brick);
            if ((x + z) % 2 == 0) b.set(cx + x, Y + 11, cz + z, brick);
        }
        for (int x = -W + 1; x <= W - 1; x++) for (int z = -W + 1; z <= W - 1; z++) if (Math.abs(x) == W - 1 || Math.abs(z) == W - 1) b.set(cx + x, Y + 10, cz + z, Material.RED_NETHER_BRICK_SLAB);
        // brána
        for (int y = 1; y <= 6; y++) for (int z = -2; z <= 2; z++) if (y <= 5 || Math.abs(z) <= 1) b.set(cx - W, Y + y, cz + z, Material.AIR);
        for (int z = -2; z <= 2; z++) b.set(cx - W - 1, Y + 7, cz + z, dark);
        b.set(cx - W - 1, Y + 6, cz - 3, Material.SHROOMLIGHT); b.set(cx - W - 1, Y + 6, cz + 3, Material.SHROOMLIGHT);
        // 4 kulaté věže s kuželovou střechou
        for (int[] c : new int[][]{{-W, -W}, {W, -W}, {-W, W}, {W, W}}) {
            int tx = cx + c[0], tz = cz + c[1];
            for (int y = 1; y <= 22; y++) for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) { double d = Math.hypot(x, z);
                if (d > 4.2) continue;
                if (d > 3.2) b.set(tx + x, Y + y, tz + z, y % 6 == 3 && (x == 0 || z == 0) ? glow : y % 5 == 0 ? dark : brick);
                else if (y == 11 || y == 21) b.set(tx + x, Y + y, tz + z, Material.POLISHED_BLACKSTONE); }
            for (int y = 0; y <= 9; y++) { double rad = 5.2 - y * 0.55; for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) { double d = Math.hypot(x, z);
                if (d <= rad && d > rad - 1.3) b.set(tx + x, Y + 23 + y, tz + z, y % 3 == 0 ? Material.CRIMSON_HYPHAE : Material.RED_TERRACOTTA); } }
            b.set(tx, Y + 33, tz, Material.END_ROD);
        }
        // hlavní věž (donjon) uprostřed s trůnním sálem
        int K = 6;
        for (int y = 1; y <= 30; y++) for (int x = -K; x <= K; x++) for (int z = -K; z <= K; z++) {
            boolean wall = Math.abs(x) == K || Math.abs(z) == K;
            if (wall) b.set(cx + x, Y + y, cz + z, (y % 7 == 3 || y % 7 == 4) && (Math.abs(x) % 3 == 1 || Math.abs(z) % 3 == 1) && !(Math.abs(x) == K && Math.abs(z) == K) ? glow : y % 7 == 0 ? dark : brick);
            else if (y == 10 || y == 20) b.set(cx + x, Y + y, cz + z, Material.POLISHED_BLACKSTONE);
        }
        for (int x = -K; x <= K; x++) for (int z = -K; z <= K; z++) if ((Math.abs(x) == K || Math.abs(z) == K) && (x + z) % 2 == 0) b.set(cx + x, Y + 31, cz + z, brick);
        for (int y = 1; y <= 4; y++) for (int z = -1; z <= 1; z++) b.set(cx - K, Y + y, cz + z, Material.AIR);   // vchod do donjonu
        // věžička a maják na vrcholu
        for (int y = 31; y <= 44; y++) { int rr = Math.max(0, 3 - (y - 31) / 4); for (int x = -rr; x <= rr; x++) for (int z = -rr; z <= rr; z++) if (Math.abs(x) == rr || Math.abs(z) == rr || rr == 0) b.set(cx + x, Y + y, cz + z, y > 40 ? Material.CRIMSON_HYPHAE : brick); }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) b.set(cx + x, Y + 30, cz + z, Material.IRON_BLOCK);
        b.set(cx, Y + 31, cz, Material.BEACON); b.set(cx, Y + 32, cz, Material.RED_STAINED_GLASS);
        for (int y = 33; y <= 44; y++) b.set(cx, Y + y, cz, Material.AIR);
        // trůnní sál: červený koberec, zlatý trůn, lustry
        for (int x = -K + 1; x <= K - 2; x++) b.set(cx + x, Y + 1, cz, Material.RED_CARPET);
        b.set(cx + K - 1, Y + 1, cz, Material.GOLD_BLOCK); b.set(cx + K - 1, Y + 2, cz, Material.GOLD_BLOCK); b.set(cx + K - 2, Y + 1, cz, Material.POLISHED_BLACKSTONE_STAIRS);
        b.set(cx + K - 1, Y + 1, cz - 1, Material.GOLD_BLOCK); b.set(cx + K - 1, Y + 1, cz + 1, Material.GOLD_BLOCK); b.set(cx + K - 1, Y + 3, cz, Material.RED_STAINED_GLASS);
        for (int[] l : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) { b.set(cx + l[0], Y + 9, cz + l[1], Material.IRON_CHAIN); b.set(cx + l[0], Y + 8, cz + l[1], Material.SHROOMLIGHT); }
        for (int[] l : new int[][]{{-K + 1, -K + 1}, {-K + 1, K - 1}, {K - 1, -K + 1}, {K - 1, K - 1}}) { b.set(cx + l[0], Y + 1, cz + l[1], Material.POLISHED_BLACKSTONE_WALL); b.set(cx + l[0], Y + 2, cz + l[1], Material.SOUL_LANTERN); }
        // nádvoří: lucerny a krystaly
        for (int[] l : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}, {-9, 0}, {9, 0}, {0, -9}, {0, 9}}) { b.fill(cx + l[0], Y + 1, cz + l[1], cx + l[0], Y + 2, cz + l[1], Material.POLISHED_BLACKSTONE_WALL); b.set(cx + l[0], Y + 3, cz + l[1], Material.LANTERN); }
        for (int i = 0; i < 8; i++) { int x = cx + (r.nextBoolean() ? 1 : -1) * (7 + r.nextInt(4)), z = cz + (r.nextBoolean() ? 1 : -1) * (7 + r.nextInt(4)); b.set(x, Y + 1, z, Material.AMETHYST_CLUSTER); }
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
        Holo.dual(holo, "&c&l✦ SQUARESTAR ✦\n&6Minihry na Marsu\n&7Nízká gravitace všude!\n\n&eNPC za tebou &7nebo &eKompas &7= minihry\n&dBedny &7jsou přímo před tebou\n&bDvojskok: &7skoč 2x");
    }

    /** Uloží lobby inventář (klíče, odměny z beden) do dat hráče, než jde do hry. */
    public void saveInv(Player p) {
        byte[] data = org.bukkit.inventory.ItemStack.serializeItemsAsBytes(p.getInventory().getContents());
        p.getPersistentDataContainer().set(U.key("lobby_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY, data);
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
        // úklid zdvojených lobby itemů (mimo jejich sloty)
        for (int i = 9; i < 36; i++) if (U.tagOf(p.getInventory().getItem(i), "ss_lobby") != null) p.getInventory().setItem(i, null);
        place(p, 0, Gui.skin(p, U.tag(U.item(Material.COMPASS, 1, "&6&l✦ Minihry &7(pravý klik)", "&7Vyber si minihru na Marsu"), "ss_lobby", "games"), "icon_menu_games"));
        place(p, 1, Gui.skin(p, pl.coins.menuItem(), "icon_menu_shop"));
        if (pl.xmas.active()) place(p, 7, Gui.skin(p, U.tag(U.item(Material.RED_SHULKER_BOX, 1, "&c&l❄ Adventní kalendář &7(pravý klik)", "&7Každý den dárek a mince!"), "ss_lobby", "advent"), "gift_red"));
        else if (U.tagOf(p.getInventory().getItem(7), "ss_lobby") != null) p.getInventory().setItem(7, null);
        place(p, 2, Gui.skin(p, U.tag(U.item(Material.PLAYER_HEAD, 1, "&d&l♥ Přátelé &7(pravý klik)", "&7Kdo je online a co hraje"), "ss_lobby", "friends"), "icon_menu_friends"));
        place(p, 3, pl.progress.menuItem(p));
        place(p, 4, Gui.skin(p, pl.cosmetics.menuItem(), "icon_menu_cosmetics"));
        place(p, 5, U.tag(U.item(Material.JUKEBOX, 1, "&d&l♫ Hudba &7(pravý klik)", "&7Vyber skladbu a sestav playlist"), "ss_lobby", "music"));
        place(p, 6, Gui.skin(p, U.tag(U.item(Material.WRITABLE_BOOK, 1, "&e&l✦ Co je nové &7(pravý klik)", "&7Novinky na serveru"), "ss_lobby", "news"), "icon_menu_news"));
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
            p.showTitle(net.kyori.adventure.title.Title.title(U.c("&c&l✦ &6&lSQUARE&c&lSTAR &c&l✦"), U.c(Lang.t(p, "&7Vítej na Marsu, &e") + p.getName() + "&7!"),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(600), java.time.Duration.ofMillis(2500), java.time.Duration.ofMillis(800))));
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.3f);
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 40, 0.6, 1, 0.6, 0.08);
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
