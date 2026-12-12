package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.MiniMap;
import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameManager;
import cz.adrrex.squarestar.game.GameType;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.map.MapCursor;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Mars City – otevřené město na Marsu ve stylu Wobbly Life / GTA (bez zbraní: jen laser, co omráčí).
 * Joby: kurýr (rozvoz balíků), taxi (v létajícím autě), těžař (marsit v kráteru).
 * Létající auta: pravým klikem nastoupíš, W/S plyn, A/D zatáčení, mezerník nahoru, Ctrl (sprint) dolů, Shift vystoupíš.
 * Minimapa v levé ruce ukazuje cíl jobu. Za 10 minut vyhrává ten, kdo vydělá nejvíc kreditů.
 */
public final class MarsCity extends Game {
    private static final int R = 140, CELL = 24, ROAD = 5;

    private static final class Car {
        double x, y, z, yaw, v, vy; boolean rocket; ArmorStand seat; final List<BlockDisplay> body = new ArrayList<>(); Interaction hit; Player driver;
    }
    private static final class D {
        int money, job, stage, ore, deliveries, wanted, wantedT, flyT, home = -1; ItemDisplay drone; double fx, fy, fz; double tx, tz, ty = 1; org.bukkit.boss.BossBar hud; long started; Entity passenger; int laserCd; Car car;
    }
    private final List<Car> cars = new ArrayList<>();
    private final Map<Player, D> data = new HashMap<>();
    private final List<int[]> addresses = new ArrayList<>();     // místa u silnice (x, z) pro doručení a taxi
    private final Set<Long> ores = new HashSet<>();
    private int depotX, depotZ, mineX, mineZ, groundY = 0;
    private final int[][] pads = new int[4][2];                  // 0 kurýr, 1 taxi, 2 těžař, 3 výkup
    private static final String[] JOBS = {"&b📦 Kurýr", "&e🚕 Taxi", "&7⛏ Těžař"};
    private BukkitTask ticker;
    /** plovoucí ostrovy: x, z, y (výška horní plochy nad oy), poloměr, typ (0 kosmodrom, 1 skleník, 2 trampolíny, 3 vyhlídka, 4 skládka, 5 kasino) */
    private final List<int[]> islands = new ArrayList<>();
    private static final String[] ISLE = {"&b🏨 Hotel Olympus", "&7📦 Sklad", "&d🤸 Trampolíny", "&e🚇 Stanice metra", "&b🚀 Kosmodrom", "&6🎰 Kasino", "&f🏛 Muzeum Marsu", "&a🏠 Byty Nebula"};
    /** létající metro: jezdí po okruhu mezi ostrovy a na každém chvíli stojí */
    private final List<ArmorStand> metroSeats = new ArrayList<>();
    private final List<BlockDisplay> metroBody = new ArrayList<>();
    private Interaction metroHit;
    private double metroT; private int metroWait;
    /** artefakty k vykopání: název, předmět */
    private static final String[][] ART = {{"&b💎 Diamantová koule", "DIAMOND_BLOCK"}, {"&f🦴 Kostra obráceného prasete &7(prototyp Creepera)", "BONE_BLOCK"}, {"&5🥚 Mimozemské vejce", "DRAGON_EGG"},
            {"&6☄ Zlatý meteorit", "RAW_GOLD_BLOCK"}, {"&7🤖 Lebka prvního robota", "SKELETON_SKULL"}, {"&a🟢 Zamrzlý slimák", "SLIME_BLOCK"}, {"&d🔮 Krystal z jádra Marsu", "AMETHYST_CLUSTER"}, {"&e📀 Ztracená disketa NASA", "MUSIC_DISC_CAT"}};
    private final Map<Long, Integer> artBlocks = new HashMap<>();
    private final boolean[] artDone = new boolean[ART.length];
    private final List<double[]> pedestals = new ArrayList<>();     // x, y, z
    private final List<double[]> npcSpots = new ArrayList<>();      // x, y, z, role (0 občan, 1 kurátor, 2 realitka, 3 prodejce raket, 4 barman)
    private final List<double[]> flats = new ArrayList<>();         // x, y, z byt
    private final Map<Integer, Player> flatOwner = new HashMap<>();
    private final List<Mannequin> npcs = new ArrayList<>();
    private final Map<Mannequin, double[]> walk = new HashMap<>();
    private static final String[] TALK = {"Prý tu někde zakopali kostru obráceného prasete…", "Kosmo Burger má nejlepší hranolky v galaxii!", "Metro zase jede pozdě. Typický Mars.", "Viděl jsi ten meteorit nad kasinem?",
            "Nekupuj byt bez výhledu na měsíc!", "Policejní drony nemají smysl pro humor.", "Moje auto umí 0–100 za 2 vteřiny. Asi.", "Kurátor v muzeu platí za každý artefakt!", "Dneska je krásně. Teda… jako vždycky. Je tu vakuum."};
    /** tryskové pady: x, y, z odkud → x, y, z kam */
    private final List<double[]> jets = new ArrayList<>();
    private final List<double[]> cash = new ArrayList<>();       // x, y, z
    private final List<ItemDisplay> cashEnt = new ArrayList<>();
    private int ticks;

    public MarsCity(GameManager gm, int slot) { super(gm, GameType.MARSCITY, slot); }

    @Override public List<String> maps() { return List.of("Mars City"); }   // jedno velké město, nevybírá se
    @Override protected int timeLimit() { return 600; }
    @Override protected GameMode mode() { return GameMode.SURVIVAL; }
    @Override protected Dmg damage() { return Dmg.NORMAL; }
    @Override protected int waitY() { return oy + 125; }
    @Override protected int voidY() { return oy - 42; }
    @Override public boolean canBreak(Player p, Block b) { long k = U.pack(b.getX(), b.getY(), b.getZ()); return ores.contains(k) || artBlocks.containsKey(k); }

    // ---------------- mapa ----------------
    private boolean road(int x, int z) { int mx = Math.floorMod(x + R, CELL), mz = Math.floorMod(z + R, CELL); return mx < ROAD || mz < ROAD; }

    @Override protected void buildMap(U.BlockQueue.Builder b) {
        boolean neon = rnd.nextInt(3) == 0;
        Material glass = neon ? Material.MAGENTA_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS;
        Material accent = neon ? Material.MAGENTA_STAINED_GLASS : Material.CYAN_STAINED_GLASS;
        // ---- hlavní stanice: velký asteroid s kovovou palubou (jako Wobbly Life ve vesmíru) ----
        int HR = 30, DR = 24;
        for (int x = -HR; x <= HR; x++) for (int z = -HR; z <= HR; z++) {
            double d = Math.sqrt(x * x + z * z) / HR; if (d > 1) continue;
            int depth = (int) Math.round((1 - d * d) * 16 + rnd.nextInt(2));
            for (int y = 1; y <= depth; y++) b.set(ox + x, oy - y, oz + z, rock(y, depth));
            double dd = Math.sqrt(x * x + z * z);
            if (dd <= DR) b.set(ox + x, oy, oz + z, dd > DR - 1.2 ? Material.LIGHT_GRAY_CONCRETE : ((int) dd % 6 == 0 ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE));
            else b.set(ox + x, oy, oz + z, rock(0, 3));
            if (dd > DR - 0.6 && dd <= DR + 0.4) { b.set(ox + x, oy + 1, oz + z, accent); if (((x * 7 + z * 3) & 7) == 0) b.set(ox + x, oy, oz + z, Material.SEA_LANTERN); }
        }
        plaza(b, -9, -9, 19, glass);
        // moduly stanice kolem paluby
        for (int k = 0; k < 7; k++) {
            double an = k * Math.PI * 2 / 7 + 0.3; int mx = (int) Math.round(Math.cos(an) * 19), mz = (int) Math.round(Math.sin(an) * 19);
            module(b, mx, mz, 4 + rnd.nextInt(2), 5 + rnd.nextInt(k % 3 == 0 ? 14 : 5), glass, accent);
            addresses.add(new int[]{(int) Math.round(Math.cos(an) * 13), (int) Math.round(Math.sin(an) * 13), 0});
        }
        // výkup marsitu na palubě
        pads[3][0] = 15; pads[3][1] = -2; depotX = 15; depotZ = -2;
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b.set(ox + 15 + a, oy, oz - 2 + c, Material.LIME_CONCRETE);
        // ---- plovoucí ostrovy kolem stanice ----
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + 0.4; int rr = 62 + (k % 2) * 26;
            int ix = (int) Math.round(Math.cos(a) * rr), iz = (int) Math.round(Math.sin(a) * rr), iy = -6 + (k * 11) % 40, rad = k >= 6 ? 15 : 10 + rnd.nextInt(4);
            islands.add(new int[]{ix, iz, iy, rad, k});
            island(b, ix, iz, iy, rad, k, neon);
            addresses.add(new int[]{ix + rad - 2, iz, iy + 1});
        }
        // tryskové pady: z okraje paluby na každý ostrov a z ostrova zpátky
        for (int[] is : islands) {
            double an = Math.atan2(is[1], is[0]); int px = (int) Math.round(Math.cos(an) * 21), pz = (int) Math.round(Math.sin(an) * 21);
            for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b.set(ox + px + a, oy, oz + pz + c, Material.CYAN_CONCRETE);
            jets.add(new double[]{px, 1, pz, is[0] + 0.5, is[2] + 1, is[1] + 0.5});
            jets.add(new double[]{is[0], is[2] + 1, is[1], px - Math.cos(an) * 6 + 0.5, 1, pz - Math.sin(an) * 6 + 0.5});
        }
        // ---- těžební asteroid s marsitem ----
        mineX = -38; mineZ = 58; int my = 14;
        for (int x = -11; x <= 11; x++) for (int y = -11; y <= 5; y++) for (int z = -11; z <= 11; z++) {
            double d = Math.sqrt(x * x + y * y * 1.6 + z * z) + rnd.nextDouble() * 1.5; if (d > 11) continue;
            boolean surf = d > 9.3;
            Material m = surf && rnd.nextInt(5) == 0 ? (rnd.nextInt(4) == 0 ? Material.EMERALD_ORE : Material.REDSTONE_ORE) : rock(5 - y, 16);
            b.set(ox + mineX + x, oy + my + y, oz + mineZ + z, m);
            if (m == Material.EMERALD_ORE || m == Material.REDSTONE_ORE) ores.add(U.pack(ox + mineX + x, oy + my + y, oz + mineZ + z));
        }
        // ---- poletující asteroidy (dekorace) ----
        for (int k = 0; k < 220; k++) {
            int x = -R + rnd.nextInt(2 * R), z = -R + rnd.nextInt(2 * R), y = -32 + rnd.nextInt(120);
            if (Math.hypot(x, z) < HR + 6 && y < 30) continue;
            boolean near = false; for (int[] is : islands) if (Math.hypot(is[0] - x, is[1] - z) < is[3] + 6) { near = true; break; }
            if (near || Math.hypot(x - mineX, z - mineZ) < 16) continue;
            int r = 1 + rnd.nextInt(3);
            for (int a = -r; a <= r; a++) for (int c = -r; c <= r; c++) for (int e = -r; e <= r; e++) if (a * a + c * c + e * e <= r * r + rnd.nextInt(2)) b.set(ox + x + a, oy + y + c, oz + z + e, rock(c + r, 2 * r));
        }
        // ---- artefakty: zakopané na ostrovech, na stanici i na těžebním asteroidu ----
        for (int k = 0; k < ART.length; k++) {
            int x, y, z;
            if (k % 3 == 0) { double an = rnd.nextDouble() * Math.PI * 2, r = 8 + rnd.nextInt(14); x = (int) (Math.cos(an) * r); z = (int) (Math.sin(an) * r); y = 0; }
            else if (k % 3 == 1 && !islands.isEmpty()) { int[] is = islands.get(rnd.nextInt(islands.size())); double an = rnd.nextDouble() * Math.PI * 2; x = is[0] + (int) (Math.cos(an) * (is[3] - 3)); z = is[1] + (int) (Math.sin(an) * (is[3] - 3)); y = is[2]; }
            else { int dx = -4 + rnd.nextInt(9), dz = -4 + rnd.nextInt(9); x = mineX + dx; z = mineZ + dz; y = my + Math.min(5, (int) Math.floor(Math.sqrt(Math.max(0, (8.5 * 8.5 - dx * dx - dz * dz) / 1.6)))); }
            b.set(ox + x, oy + y, oz + z, rnd.nextBoolean() ? Material.SUSPICIOUS_GRAVEL : Material.SUSPICIOUS_SAND);
            artBlocks.put(U.pack(ox + x, oy + y, oz + z), k);
            if (System.getProperty("ssdebug") != null) pl.getLogger().info("MC art " + k + " at " + (ox + x) + " " + (oy + y) + " " + (oz + z));
        }
        // ---- velký měsíc v dálce ----
        int MX = 190, MY = 75, MZ = -170, MR = 30;
        for (int x = -MR; x <= MR; x++) for (int y = -MR; y <= MR; y++) for (int z = -MR; z <= MR; z++) {
            double d = Math.sqrt(x * x + y * y + z * z); if (d > MR || d < MR - 2) continue;
            double cr = Math.sin(x * 0.31) * Math.cos(z * 0.27) + Math.sin(y * 0.4 + x * 0.1);
            b.set(ox + MX + x, oy + MY + y, oz + MZ + z, cr > 1.2 ? Material.GRAY_CONCRETE : cr > 0.6 ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE);
        }
        // hranice: neviditelné stěny a strop, ať nikdo neuletí
        for (int x = -R - 4; x <= R + 4; x++) for (int y = -40; y <= 118; y++) {
            b.set(ox + x, oy + y, oz - R - 4, Material.BARRIER); b.set(ox + x, oy + y, oz + R + 4, Material.BARRIER); b.set(ox - R - 4, oy + y, oz + x, Material.BARRIER); b.set(ox + R + 4, oy + y, oz + x, Material.BARRIER);
        }
        for (int x = -R - 4; x <= R + 4; x++) for (int z = -R - 4; z <= R + 4; z++) b.set(ox + x, oy + 119, oz + z, Material.BARRIER);
    }
    private Material rock(int y, int depth) {
        if (y <= 1) return rnd.nextInt(4) == 0 ? Material.PACKED_MUD : Material.BROWN_TERRACOTTA;
        if (y >= depth - 1) return rnd.nextBoolean() ? Material.TUFF : Material.DEEPSLATE;
        int r = rnd.nextInt(6);
        return r == 0 ? Material.GRANITE : r == 1 ? Material.MUD_BRICKS : r == 2 ? Material.TERRACOTTA : Material.BROWN_TERRACOTTA;
    }
    /** vnitřek: podlaha, světla, nábytek a NPC (kavárna, obchod, kancelář) */
    private void interior(U.BlockQueue.Builder b, int cx, int unusedOz, int cz, int r, int h) { interiorAt(b, cx, 0, cz, r, h, rnd.nextInt(3)); }
    private void interiorAt(U.BlockQueue.Builder b, int cx, int by, int cz, int r, int h, int kind) {
        int y0 = oy + by;
        for (int x = -r + 1; x <= r - 1; x++) for (int z = -r + 1; z <= r - 1; z++) { b.set(ox + cx + x, y0, oz + cz + z, (x + z) % 2 == 0 ? Material.POLISHED_DIORITE : Material.SMOOTH_QUARTZ); b.set(ox + cx + x, y0 + h + 1, oz + cz + z, (x % 3 == 0 && z % 3 == 0) ? Material.SEA_LANTERN : Material.WHITE_CONCRETE); }
        switch (kind) {
            case 0 -> { // kavárna: stolky, židle, pult
                for (int k = -r + 2; k <= r - 2; k += 3) { b.set(ox + cx + k, y0 + 1, oz + cz + 1, Material.SMOOTH_QUARTZ_SLAB); b.set(ox + cx + k, y0 + 1, oz + cz + 2, Material.QUARTZ_STAIRS); }
                for (int k = -r + 1; k <= r - 1; k++) b.set(ox + cx + k, y0 + 1, oz + cz - r + 1, Material.CYAN_TERRACOTTA);
                b.set(ox + cx, y0 + 2, oz + cz - r + 1, Material.BREWING_STAND);
                npcSpots.add(new double[]{cx + 0.5, by + 1, cz - r + 2.5, 4}); }
            case 1 -> { // obchod: regály s věcmi
                for (int k = -r + 1; k <= r - 1; k += 2) { b.set(ox + cx + k, y0 + 1, oz + cz + r - 1, Material.BARREL); b.set(ox + cx + k, y0 + 2, oz + cz + r - 1, Material.CHISELED_BOOKSHELF); }
                b.set(ox + cx, y0 + 1, oz + cz, Material.SMOOTH_STONE); b.set(ox + cx + 1, y0 + 1, oz + cz, Material.SMOOTH_STONE);
                npcSpots.add(new double[]{cx + 0.5, by + 1, cz - 1.5, 0}); }
            default -> { // kancelář: stoly s počítači
                for (int k = -r + 2; k <= r - 2; k += 2) { b.set(ox + cx + k, y0 + 1, oz + cz, Material.POLISHED_BLACKSTONE_SLAB); b.set(ox + cx + k, y0 + 2, oz + cz, Material.BLACK_STAINED_GLASS_PANE); }
                npcSpots.add(new double[]{cx + 0.5, by + 1, cz + 1.5, 0}); }
        }
    }
    /** sci-fi modul: šedé panely, bílá střecha, azurová okna a svítící pruh */
    private void module(U.BlockQueue.Builder b, int cx, int cz, int r, int h, Material glass, Material accent) {
        for (int y = 1; y <= h; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            boolean edge = Math.abs(x) == r || Math.abs(z) == r; if (!edge) continue;
            boolean corner = Math.abs(x) == r && Math.abs(z) == r;
            Material m = corner ? Material.GRAY_CONCRETE : y % 4 == 2 && (x + z) % 2 == 0 ? glass : y % 4 == 0 ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE;
            b.set(ox + cx + x, oy + y, oz + cz + z, m);
        }
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { b.set(ox + cx + x, oy + h + 1, oz + cz + z, Math.abs(x) == r || Math.abs(z) == r ? Material.GRAY_CONCRETE : Material.WHITE_CONCRETE); }
        for (int x = -r + 1; x <= r - 1; x++) { b.set(ox + cx + x, oy + h, oz + cz - r, accent); b.set(ox + cx + x, oy + h, oz + cz + r, accent); }
        b.set(ox + cx, oy + h + 2, oz + cz, Material.LIGHTNING_ROD);
        interior(b, cx, oz, cz, r, Math.min(h, 4));
        int dx = (int) -Math.signum(cx), dz = (int) -Math.signum(cz);   // dveře směrem do středu
        if (Math.abs(cx) >= Math.abs(cz)) { b.set(ox + cx + dx * r, oy + 1, oz + cz, Material.AIR); b.set(ox + cx + dx * r, oy + 2, oz + cz, Material.AIR); }
        else { b.set(ox + cx, oy + 1, oz + cz + dz * r, Material.AIR); b.set(ox + cx, oy + 2, oz + cz + dz * r, Material.AIR); }
    }

    private void island(U.BlockQueue.Builder b, int cx, int cz, int top, int rad, int type, boolean neon) {
        Material grass = type == 5 ? Material.GOLD_BLOCK : Material.WHITE_CONCRETE;
        for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
            double d = Math.sqrt(x * x + z * z) / rad; if (d > 1) continue;
            int depth = (int) Math.round((1 - d) * rad * 0.9 + rnd.nextInt(2));
            for (int y = 0; y <= depth; y++) b.set(ox + cx + x, oy + top - y, oz + cz + z, y == 0 ? (d > 0.86 ? rock(0, 3) : (int) (d * 10) % 3 == 0 ? Material.LIGHT_GRAY_CONCRETE : grass) : rock(y, depth));
            if (d > 0.8 && d <= 0.87) { b.set(ox + cx + x, oy + top + 1, oz + cz + z, neon ? Material.MAGENTA_STAINED_GLASS_PANE : Material.CYAN_STAINED_GLASS_PANE); if (((x + z) & 3) == 0) b.set(ox + cx + x, oy + top, oz + cz + z, Material.SEA_LANTERN); }
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) b.set(ox + cx + x, oy + top, oz + cz + z, Material.CYAN_CONCRETE);
        int t = oy + top + 1;
        switch (type) {
            case 0 -> { // hotel: věž se zlatou střechou
                for (int y = 0; y < 16; y++) for (int a = 2; a <= 6; a++) for (int c = -2; c <= 2; c++) if (a == 2 || a == 6 || c == -2 || c == 2) b.set(ox + cx + a, t + y, oz + cz + c, y % 3 == 0 ? Material.WHITE_CONCRETE : Material.LIGHT_BLUE_STAINED_GLASS);
                for (int a = 2; a <= 6; a++) for (int c = -2; c <= 2; c++) b.set(ox + cx + a, t + 16, oz + cz + c, Material.GOLD_BLOCK);
                b.set(ox + cx + 2, t, oz + cz, Material.AIR); b.set(ox + cx + 2, t + 1, oz + cz, Material.AIR); }
            case 1 -> { // sklad: bedny a kontejnery
                for (int k2 = 0; k2 < 10; k2++) { int a = 3 + rnd.nextInt(4), c = -3 + rnd.nextInt(7), hh = 1 + rnd.nextInt(3); for (int y = 0; y < hh; y++) b.set(ox + cx + a, t + y, oz + cz + c, rnd.nextBoolean() ? Material.BARREL : Material.ORANGE_CONCRETE); } }
            case 6 -> { // muzeum: velký sál se sloupy a prázdnými podstavci
                int r = 7;
                for (int y = 1; y <= 7; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.abs(x) == r || Math.abs(z) == r)
                    b.set(ox + cx + x, oy + top + y, oz + cz + z, (Math.abs(x) == r && Math.abs(z) == r) || (x % 4 == 0 && Math.abs(z) == r) || (z % 4 == 0 && Math.abs(x) == r) ? Material.QUARTZ_PILLAR : y == 7 ? Material.SMOOTH_QUARTZ : y % 3 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE);
                for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { b.set(ox + cx + x, oy + top + 8, oz + cz + z, Material.SMOOTH_QUARTZ); b.set(ox + cx + x, oy + top, oz + cz + z, (x + z) % 2 == 0 ? Material.POLISHED_BLACKSTONE : Material.POLISHED_DIORITE); if (x % 3 == 0 && z % 3 == 0) b.set(ox + cx + x, oy + top + 7, oz + cz + z, Material.SEA_LANTERN); }
                for (int y = 1; y <= 3; y++) for (int z = -1; z <= 1; z++) b.set(ox + cx - r, oy + top + y, oz + cz + z, Material.AIR);
                for (int k = 0; k < ART.length; k++) { int px = -4 + (k % 4) * 3 - 0, pz = k < 4 ? -4 : 4;
                    b.set(ox + cx + px, oy + top + 1, oz + cz + pz, Material.POLISHED_BLACKSTONE_WALL); b.set(ox + cx + px, oy + top + 2, oz + cz + pz, Material.SMOOTH_QUARTZ_SLAB);
                    pedestals.add(new double[]{cx + px + 0.5, top + 2.6, cz + pz + 0.5}); }
                npcSpots.add(new double[]{cx + 4.5, top + 1, cz + 0.5, 1});
                for (int y = 0; y < 3; y++) b.set(ox + cx - r + 1, oy + top + 1 + y, oz + cz + 3, y == 2 ? Material.LANTERN : Material.IRON_BARS); }
            case 7 -> { // byty: 4 malé apartmány s nábytkem
                for (int k = 0; k < 4; k++) { int ax = k % 2 == 0 ? -6 : 1, az = k < 2 ? -6 : 1;
                    for (int y = 1; y <= 4; y++) for (int x = 0; x <= 5; x++) for (int z = 0; z <= 5; z++) if (x == 0 || x == 5 || z == 0 || z == 5) b.set(ox + cx + ax + x, oy + top + y, oz + cz + az + z, y == 3 && (x + z) % 2 == 1 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE);
                    for (int x = 0; x <= 5; x++) for (int z = 0; z <= 5; z++) { b.set(ox + cx + ax + x, oy + top + 5, oz + cz + az + z, Material.LIGHT_GRAY_CONCRETE); b.set(ox + cx + ax + x, oy + top, oz + cz + az + z, Material.SPRUCE_PLANKS); }
                    b.set(ox + cx + ax + 2, oy + top + 1, oz + cz + az + (az < 0 ? 5 : 0), Material.AIR); b.set(ox + cx + ax + 2, oy + top + 2, oz + cz + az + (az < 0 ? 5 : 0), Material.AIR);
                    b.set(ox + cx + ax + 1, oy + top + 1, oz + cz + az + 2, Material.RED_BED); b.set(ox + cx + ax + 4, oy + top + 1, oz + cz + az + 1, Material.CRAFTING_TABLE); b.set(ox + cx + ax + 4, oy + top + 1, oz + cz + az + 4, Material.BOOKSHELF); b.set(ox + cx + ax + 3, oy + top + 4, oz + cz + az + 3, Material.SEA_LANTERN);
                    flats.add(new double[]{cx + ax + 2.5, top + 1, cz + az + 2.5}); }
                npcSpots.add(new double[]{cx + 0.5, top + 1, cz + 0.5, 2}); }
            case 2 -> { for (int x = 3; x <= 6; x++) for (int z = -3; z <= 3; z += 3) b.set(ox + cx + x, t - 1, oz + cz + z, Material.SLIME_BLOCK); }
            case 3 -> { for (int a = 2; a <= 7; a++) { b.set(ox + cx + a, t + 3, oz + cz - 1, Material.SMOOTH_QUARTZ_SLAB); b.set(ox + cx + a, t + 3, oz + cz + 1, Material.SMOOTH_QUARTZ_SLAB); } b.set(ox + cx + 2, t, oz + cz + 1, Material.SEA_LANTERN); }
            case 4 -> { npcSpots.add(new double[]{cx + 2.5, top + 1, cz - 2.5, 3}); for (int y = 0; y < 12; y++) b.set(ox + cx + 4, t + y, oz + cz + 3, y > 9 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE); b.set(ox + cx + 4, t + 12, oz + cz + 3, Material.LIGHTNING_ROD); }
            default -> { for (int x = 3; x <= 5; x++) b.set(ox + cx + x, t, oz + cz, Material.GOLD_BLOCK); b.set(ox + cx + 4, t + 1, oz + cz, Material.BELL); }
        }
    }

    private void building(U.BlockQueue.Builder b, int x0, int z0, int s, int h, Material wall, Material glass, boolean neon) {
        for (int y = 1; y <= h; y++) for (int i = 0; i < s; i++) {
            boolean win = y % 4 != 1 && i % 3 != 0 && y < h;
            Material m = win ? glass : wall;
            b.set(ox + x0 + i, oy + y, oz + z0, m); b.set(ox + x0 + i, oy + y, oz + z0 + s - 1, m);
            b.set(ox + x0, oy + y, oz + z0 + i, m); b.set(ox + x0 + s - 1, oy + y, oz + z0 + i, m);
        }
        for (int a = 0; a < s; a++) for (int c = 0; c < s; c++) { b.set(ox + x0 + a, oy + h + 1, oz + z0 + c, wall); if (h > 10) b.set(ox + x0 + a, oy + 1 + h / 2, oz + z0 + c, Material.SMOOTH_STONE); }
        // neonový pruh / anténa
        Material accent = neon ? (rnd.nextBoolean() ? Material.MAGENTA_CONCRETE : Material.CYAN_CONCRETE) : Material.SEA_LANTERN;
        for (int i = 0; i < s; i++) { b.set(ox + x0 + i, oy + h + 2, oz + z0, accent); b.set(ox + x0 + i, oy + h + 2, oz + z0 + s - 1, accent); }
        if (h > 18) for (int y = h + 2; y < h + 7; y++) b.set(ox + x0 + s / 2, oy + y, oz + z0 + s / 2, Material.IRON_BARS);
        // dveře
        b.set(ox + x0 + s / 2, oy + 1, oz + z0, Material.AIR); b.set(ox + x0 + s / 2, oy + 2, oz + z0, Material.AIR);
    }

    private void plaza(U.BlockQueue.Builder b, int x0, int z0, int s, Material glass) {
        int cx = x0 + s / 2, cz = z0 + s / 2;
        for (int a = 0; a < s; a++) for (int c = 0; c < s; c++) b.set(ox + x0 + a, oy, oz + z0 + c, (a + c) % 2 == 0 ? Material.POLISHED_DIORITE : Material.WHITE_CONCRETE);
        // kopule nad náměstím
        int r = 9;
        for (int x = -r; x <= r; x++) for (int y = 0; y <= r; y++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + y * y + z * z);
            if (d > r - 0.5 && d <= r + 0.5 && !(y < 4 && (Math.abs(x) < 2 || Math.abs(z) < 2))) b.set(ox + cx + x, oy + y + 1, oz + cz + z, glass);
        }
        // pady jobů: kurýr, taxi, těžař
        Material[] pm = {Material.LIGHT_BLUE_CONCRETE, Material.YELLOW_CONCRETE, Material.GRAY_CONCRETE};
        int[][] off = {{-4, -4}, {4, -4}, {-4, 4}};
        for (int i = 0; i < 3; i++) { pads[i][0] = cx + off[i][0]; pads[i][1] = cz + off[i][1];
            for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b.set(ox + pads[i][0] + a, oy, oz + pads[i][1] + c, pm[i]); }
        b.set(ox + cx, oy, oz + cz, Material.BEACON);
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b.set(ox + cx + a, oy - 1, oz + cz + c, Material.IRON_BLOCK);
    }
    private void mine(U.BlockQueue.Builder b, int x0, int z0, int s) {
        mineX = x0 + s / 2; mineZ = z0 + s / 2;
        for (int a = 0; a < s; a++) for (int c = 0; c < s; c++) {
            double d = Math.hypot(a - s / 2.0, c - s / 2.0); int depth = (int) Math.max(0, 6 - d * 0.6);
            for (int y = -depth; y <= 0; y++) b.set(ox + x0 + a, oy + y, oz + z0 + c, Material.AIR);
            b.set(ox + x0 + a, oy - depth - 1, oz + z0 + c, Material.RED_TERRACOTTA);
            b.set(ox + x0 + a, oy - depth - 2, oz + z0 + c, Material.RED_TERRACOTTA);
            if (rnd.nextInt(5) == 0 && d < s / 2.0 - 1) {
                int oyy = oy - depth; Material ore = rnd.nextInt(4) == 0 ? Material.EMERALD_ORE : Material.REDSTONE_ORE;
                b.set(ox + x0 + a, oyy, oz + z0 + c, ore); ores.add(U.pack(ox + x0 + a, oyy, oz + z0 + c));
            }
        }
    }
    private void depot(U.BlockQueue.Builder b, int x0, int z0, int s) {
        depotX = x0 + s / 2; depotZ = z0 + s / 2;
        pads[3][0] = depotX; pads[3][1] = depotZ;
        for (int a = 0; a < s; a++) for (int c = 0; c < s; c++) b.set(ox + x0 + a, oy, oz + z0 + c, Material.ORANGE_TERRACOTTA);
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) b.set(ox + depotX + a, oy, oz + depotZ + c, Material.LIME_CONCRETE);
        for (int y = 1; y <= 3; y++) for (int i = 0; i < s; i += 2) b.set(ox + x0 + i, oy + y, oz + z0, Material.BARREL);
    }
    private void park(U.BlockQueue.Builder b, int x0, int z0, int s) {
        for (int a = 0; a < s; a++) for (int c = 0; c < s; c++) b.set(ox + x0 + a, oy, oz + z0 + c, Material.MOSS_BLOCK);
        for (int i = 0; i < 3; i++) { int x = x0 + 3 + rnd.nextInt(s - 6), z = z0 + 3 + rnd.nextInt(s - 6);
            for (int y = 1; y <= 4; y++) b.set(ox + x, oy + y, oz + z, Material.WARPED_STEM);
            for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) if (Math.abs(a) + Math.abs(c) < 4) b.set(ox + x + a, oy + 5, oz + z + c, Material.WARPED_WART_BLOCK); }
        // parkoviště aut
        cars.add(newCar(x0 + s / 2, z0 + s / 2));
    }
    private Car newCar(double x, double z) { Car c = new Car(); c.x = x + 0.5; c.z = z + 0.5; c.y = 1.2; c.yaw = rnd.nextInt(4) * Math.PI / 2; return c; }

    // ---------------- hra ----------------
    @Override protected void start() {
        broadcast("&c&l🚀 MARS CITY! &7Vydělej nejvíc kreditů. &bModrý pad &7= kurýr, &ežlutý &7= taxi, &7šedý = těžař, &azelený &7(sklad) = výkup marsitu.");
        broadcast("&7Auto: &fpravý klik &7nastoupíš, &fW/S&7 plyn, &fA/D&7 zatáčíš, &fmezerník&7 nahoru, &fCtrl&7 dolů, &fShift&7 vystoupíš. &cLaser &7omráčí (mimo kopuli).");
        // auta: u náměstí + v parcích
        int cx = pads[0][0] + 4, cz = pads[0][1] + 4;
        // auta stojí na silnici kolem náměstí (lot má 19 bloků, silnice je 10–14 bloků od středu)
        int need = Math.max(4, players.size() + 1);
        for (int i = 0; i < need; i++) { int side = i % 4, k = (i / 4) * 4 - 6; double px = side == 0 ? 12 : side == 1 ? -12 : k, pz = side == 2 ? 12 : side == 3 ? -12 : k;
            Car c = newCar(cx + px - 0.5, cz + pz - 0.5); c.yaw = side < 2 ? 0 : Math.PI / 2; cars.add(c); }
        for (int[] is : islands) if (is[4] == 4) for (int k = 0; k < 2; k++) { Car c = newCar(is[0] - 4 + k * 3, is[1] + 3); c.y = is[2] + 1.2; c.rocket = true; cars.add(c); }   // rakety na kosmodromu
        for (int[] is : islands) if (is[4] != 4 && is[4] != 6) { Car c = newCar(is[0] + 2, is[1] - is[3] + 4); c.y = is[2] + 1.2; cars.add(c); }                          // auto na každém ostrově
        for (Car c : cars) spawnCar(c);
        spawnNpcs();
        if (System.getProperty("ssdebug") != null) { long k0 = artBlocks.keySet().iterator().next(); Block ab = null; for (int x = -R; x <= R && ab == null; x++) {} 
            for (Mannequin m : npcs) if (m.getScoreboardTags().contains("mc_role_1")) pl.getLogger().info("MC curator " + m.getLocation().toVector());
            pl.getLogger().info("MC npcs=" + npcs.size() + " arts=" + artBlocks.size() + " flats=" + flats.size() + " peds=" + pedestals.size() + " cars=" + cars.size()); }
        String[] ads = {"&b&lKOSMO BURGER\n&f🍔 2 za 1", "&d&lVICE MARS\n&fnoční život", "&e&lNEBULA BYTY\n&fvýhled na měsíc", "&a&lMARSIT & SYN\n&fvýkup rudy", "&c&lROCKET RENT\n&fna kosmodromu"};
        for (int k = 0; k < ads.length; k++) { double an = k * Math.PI * 2 / ads.length + 0.7; String t = ads[k];
            Location bl = new Location(w, ox + Math.cos(an) * 27, oy + 14 + k % 3 * 3, oz + Math.sin(an) * 27); bl.setYaw((float) Math.toDegrees(Math.atan2(Math.cos(an), -Math.sin(an))) + 90);
            spawn(bl, TextDisplay.class, e -> { e.text(U.c(t)); e.setBillboard(Display.Billboard.CENTER); e.setBackgroundColor(Color.fromARGB(170, 10, 10, 30));
                e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(4, 4, 4), new Quaternionf())); e.setBrightness(new Display.Brightness(15, 15)); e.setViewRange(4f); }); }
        for (int k = 0; k < pedestals.size(); k++) { double[] pd = pedestals.get(k); String nm = ART[k][0];
            spawn(new Location(w, ox + pd[0], oy + pd[1] + 1.2, oz + pd[2]), TextDisplay.class, e -> { e.text(U.c("&8???\n&7" + plain(nm))); e.setBillboard(Display.Billboard.CENTER); e.setViewRange(0.4f);
                e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf())); }); }
        int i = 0;
        for (Player p : players) {
            D d = new D(); data.put(p, d);
            double a = i++ * 0.7;
            p.teleport(new Location(w, ox + cx + Math.cos(a) * 5, oy + 1, oz + cz + Math.sin(a) * 5));
            p.setPlayerTime(18000, false);   // vesmír: černá obloha s hvězdami
            p.getInventory().clear();
            p.getInventory().setItem(0, laser());
            d.hud = Bukkit.createBossBar("", org.bukkit.boss.BarColor.RED, org.bukkit.boss.BarStyle.SOLID); d.hud.addPlayer(p);
        }
        for (int j = 0; j < 4; j++) {
            int[] pd = pads[j]; String t = j == 3 ? "&a💰 Výkup marsitu" : JOBS[j];
            spawn(new Location(w, ox + pd[0] + 0.5, oy + 3, oz + pd[1] + 0.5), TextDisplay.class, e -> { e.text(U.c(t + "\n&7stoupni si sem")); e.setBillboard(Display.Billboard.CENTER); e.setBackgroundColor(Color.fromARGB(120, 0, 0, 0)); });
        }
        if (System.getProperty("ssdebug") != null) pl.getLogger().info("MC pads courier=" + (ox + pads[0][0]) + "," + (oy + 1) + "," + (oz + pads[0][1]) + " cars=" + cars.size() + " addr=" + addresses.size() + " ores=" + ores.size() + " isle0=" + (ox + islands.get(0)[0]) + "," + (oy + islands.get(0)[2]) + "," + (oz + islands.get(0)[1]) + " car0=" + (ox + cars.get(cars.size() - 1).x) + "," + (oz + cars.get(cars.size() - 1).z));
        for (int[] is : islands) spawn(new Location(w, ox + is[0] + 0.5, oy + is[2] + 4, oz + is[1] + 0.5), TextDisplay.class, e -> { e.text(U.c(ISLE[is[4]])); e.setBillboard(Display.Billboard.CENTER); e.setBackgroundColor(Color.fromARGB(120, 0, 0, 0)); e.setViewRange(3f); });
        spawnMetro();
        broadcast("&6🏛 V muzeu jsou &fprázdné podstavce&6! Po celé mapě jsou zakopané &fartefakty &6(podezřelý štěrk/písek) – vykopej je a odnes &fkurátorovi&6. 🏠 Byty koupíš u realitky na ostrově Nebula.");
        broadcast("&d☁ Nad městem plují &fostrovy&d! Dostaneš se tam &fautem&d, &bmetrem &dnebo &btryskovým padem &d(azurový čtverec na okraji stanice). Sbírej &6💰 pytle s penězi&d!");
        ticker = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1);
    }
    private ItemStack laser() {
        ItemStack it = U.item(Material.BLAZE_ROD, 1, "&c✦ Omračovací laser", "&7Pravý klik: vystřelí laser", "&7Nezabíjí – jen omráčí a vezme kousek kreditů");
        ItemMeta m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); it.setItemMeta(m); return it;
    }
    private List<MiniMap.Mark> marks(Player p) {
        List<MiniMap.Mark> l = new ArrayList<>();
        D d = data.get(p);
        if (d != null && d.job > 0) l.add(new MiniMap.Mark(ox + d.tx, oz + d.tz, MapCursor.Type.RED_X));
        for (int j = 0; j < 4; j++) l.add(new MiniMap.Mark(ox + pads[j][0], oz + pads[j][1], j == 3 ? MapCursor.Type.BANNER_LIME : MapCursor.Type.BANNER_WHITE));
        return l;
    }

    private void part(Car c, Location l, Material m, float x, float y, float z, float sx, float sy, float sz) {
        c.body.add(spawn(l, BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setTeleportDuration(1); d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(sx, sy, sz), new Quaternionf())); }));
    }
    private void spawnCar(Car c) {
        Location l = new Location(w, ox + c.x, oy + c.y, oz + c.z);
        c.seat = w.spawn(l, ArmorStand.class, e -> { e.setInvisible(true); e.setSmall(true); e.setGravity(false); e.setInvulnerable(true); e.setPersistent(false); e.setSilent(true); });
        spawned.add(c.seat);
        // létající auto z bloků (žádný rover): karoserie, kabina, světla a tryska
        if (c.rocket) {   // raketa: bílý trup, červená špička a křidélka, svítící motor
            part(c, l, Material.WHITE_CONCRETE, -0.5f, 0.3f, -2.2f, 1.0f, 1.0f, 3.6f);
            part(c, l, Material.RED_CONCRETE, -0.35f, 0.45f, 1.4f, 0.7f, 0.7f, 0.8f);
            part(c, l, Material.RED_CONCRETE, -0.25f, 0.55f, 2.2f, 0.5f, 0.5f, 0.4f);
            part(c, l, Material.LIGHT_BLUE_STAINED_GLASS, -0.3f, 1.2f, 0.2f, 0.6f, 0.25f, 0.9f);
            part(c, l, Material.RED_CONCRETE, -1.1f, 0.3f, -2.2f, 2.2f, 0.12f, 0.8f);
            part(c, l, Material.RED_CONCRETE, -0.06f, 1.2f, -2.2f, 0.12f, 0.8f, 0.8f);
            part(c, l, Material.SHROOMLIGHT, -0.35f, 0.45f, -2.4f, 0.7f, 0.7f, 0.2f);
            c.hit = spawn(l, Interaction.class, e -> { e.setInteractionWidth(2.2f); e.setInteractionHeight(1.8f); e.setResponsive(true); });
            spawn(l.clone().add(0, 3, 0), TextDisplay.class, e -> { e.text(U.c("&c🚀 Raketa &7(60 kreditů)")); e.setBillboard(Display.Billboard.CENTER); });
            return;
        }
        Material[] paint = {Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.LIME_CONCRETE, Material.WHITE_CONCRETE, Material.PURPLE_CONCRETE};
        Material col = paint[rnd.nextInt(paint.length)];
        part(c, l, col, -0.65f, 0.25f, -1.25f, 1.3f, 0.45f, 2.5f);
        part(c, l, Material.BLACK_STAINED_GLASS, -0.5f, 0.7f, -0.55f, 1.0f, 0.4f, 1.2f);
        part(c, l, col, -0.75f, 0.35f, -0.9f, 0.1f, 0.15f, 1.6f);
        part(c, l, col, 0.65f, 0.35f, -0.9f, 0.1f, 0.15f, 1.6f);
        part(c, l, Material.SEA_LANTERN, -0.55f, 0.4f, 1.22f, 0.3f, 0.15f, 0.06f);
        part(c, l, Material.SEA_LANTERN, 0.25f, 0.4f, 1.22f, 0.3f, 0.15f, 0.06f);
        part(c, l, Material.REDSTONE_BLOCK, -0.55f, 0.4f, -1.28f, 1.1f, 0.12f, 0.06f);
        part(c, l, Material.SHROOMLIGHT, -0.4f, 0.12f, -1.1f, 0.8f, 0.14f, 1.6f);
        c.hit = spawn(l, Interaction.class, e -> { e.setInteractionWidth(2.2f); e.setInteractionHeight(1.6f); e.setResponsive(true); });
    }

    @Override public void onInteractEntity(PlayerInteractEntityEvent e) {
        Player p = e.getPlayer(); if (!alive.contains(p)) return;
        if (e.getRightClicked() instanceof Mannequin m && npcs.contains(m)) { e.setCancelled(true); talk(p, data.get(p), m); return; }
        if (metroHit != null && e.getRightClicked() == metroHit) { e.setCancelled(true);
            for (ArmorStand a : metroSeats) if (a.getPassengers().isEmpty()) { a.addPassenger(p); U.title(p, "&b🚇 Metro", "&7Vystoupíš Shiftem na stanici"); return; }
            U.bar(p, "&cMetro je plné."); return; }
        for (Car c : cars) if (e.getRightClicked() == c.hit || e.getRightClicked() == c.seat) {
            e.setCancelled(true);
            if (c.driver != null) { U.bar(p, "&cTohle auto už někdo řídí."); return; }
            if (c.rocket && data.get(p).money < 60) { U.bar(p, "&cPronájem rakety stojí &e60 kreditů&c."); return; }
            if (c.rocket) { data.get(p).money -= 60; U.bar(p, "&a🚀 Raketa pronajata (-60 kreditů)"); }
            c.driver = p; data.get(p).car = c; c.seat.addPassenger(p);
            U.title(p, c.rocket ? "&c🚀 Raketa" : "&b🚗 Létající auto", "&7mezerník nahoru · Ctrl dolů · Shift vystoupit");
            U.sound(p, Sound.BLOCK_BEACON_ACTIVATE, 1.8f);
            return;
        }
    }
    @Override public boolean canExitVehicle(Player p) {
        D d = data.get(p); if (d != null && d.car != null) { d.car.driver = null; d.car.v = 0; d.car = null; }
        return true;
    }

    @Override public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem(); if (it == null || it.getType() != Material.BLAZE_ROD) return;
        e.setCancelled(true);
        D d = data.get(p); if (d == null || d.laserCd > 0) return;
        d.laserCd = 14;
        Location eye = p.getEyeLocation(); Vector dir = eye.getDirection();
        RayTraceResult r = w.rayTrace(eye, dir, 40, FluidCollisionMode.NEVER, true, 0.35, en -> en instanceof Player o && o != p && alive.contains(o));
        double len = r == null ? 40 : r.getHitPosition().distance(eye.toVector());
        Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(255, 40, 60), 0.9f);
        for (double t = 0.8; t < len; t += 0.35) w.spawnParticle(Particle.DUST, eye.clone().add(dir.clone().multiply(t)), 1, 0, 0, 0, 0, red);
        w.playSound(eye, Sound.BLOCK_BEACON_DEACTIVATE, 0.7f, 2f);
        if (r != null && r.getHitEntity() instanceof Player o) {
            if (safe(o.getLocation()) || safe(p.getLocation())) { U.bar(p, "&7Pod kopulí na náměstí se nestřílí."); return; }
            D od = data.get(o);
            if (od != null && od.wanted > 0) { int bounty = 20 * od.wanted; d.money += bounty; U.bar(p, "&a+" + bounty + " kreditů &7(odměna za hledaného)"); od.wanted = 0; }
            else crime(p, d, "útok laserem");
            o.damage(4.0, p);
            w.spawnParticle(Particle.ELECTRIC_SPARK, o.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.1);
        }
    }
    private boolean safe(Location l) { int cx = pads[0][0] + 4, cz = pads[0][1] + 4; return Math.hypot(l.getX() - ox - cx, l.getZ() - oz - cz) < 10; }

    @Override public boolean onPvp(Player victim, Player attacker, EntityDamageByEntityEvent e) { return !safe(victim.getLocation()); }

    /** omráčení místo smrti: přijdeš o čtvrtinu kreditů (dostane je střelec) a probudíš se na náměstí */
    @Override public void onDeath(Player p, Player killer) {
        D d = data.get(p); if (d == null) return;
        if (System.getProperty("ssdebug") != null) pl.getLogger().info("MC death " + p.getName() + " cause=" + (p.getLastDamageCause() == null ? null : p.getLastDamageCause().getCause()) + " at " + p.getLocation().toVector() + " block=" + p.getLocation().getBlock().getType() + " head=" + p.getEyeLocation().getBlock().getType());
        int lost = d.money / 4; d.money -= lost;
        if (killer != null && data.containsKey(killer)) { data.get(killer).money += lost; U.bar(killer, "&a+" + lost + " kreditů &7(omráčil jsi " + p.getName() + ")"); }
        if (p.getVehicle() != null) p.leaveVehicle();
        p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        if (d.home >= 0) { double[] f = flats.get(d.home); p.teleport(new Location(w, ox + f[0], oy + f[1], oz + f[2])); }
        else p.teleport(new Location(w, ox + pads[0][0] + 4.5, oy + 1, oz + pads[0][1] + 4.5));
        U.title(p, "&c⚡ Omráčen!", "&7Přišel jsi o &c" + lost + " &7kreditů");
    }
    @Override public void onVoid(Player p) { onDeath(p, lastHit.get(p)); }

    // ---------------- každý tick ----------------
    private void tick() {
        if (state != State.RUNNING) return;
        ticks++;
        for (Car c : cars) drive(c);
        metro();
        walkNpcs();
        if (ticks % 300 == 1 && cash.size() < 8) spawnCash();
        if (ticks % 3 == 0) for (int i = 0; i < cashEnt.size(); i++) { ItemDisplay e = cashEnt.get(i); if (e.isValid()) e.setRotation(ticks * 6f, 0); }
        for (Player p : new ArrayList<>(alive)) {
            D d = data.get(p); if (d == null) continue;
            if (d.laserCd > 0) d.laserCd--;
            if (ticks % 4 == 0) job(p, d);
            lift(p);
            if (ticks % 2 == 0) pickCash(p, d);
            if (d.wanted > 0 && ++d.wantedT > 600) { d.wanted--; d.wantedT = 0; }
            if (ticks % 5 == 0) hud(p, d);
            police(p, d);
            if (ticks % 10 == 0) U.bar(p, "&a💰 " + d.money + " kreditů &8| " + (d.job == 0 ? "&7Bez práce – stoupni si na pad" : JOBS[d.job - 1] + " &8| &f" + jobText(d)) + (d.job > 0 ? " &8| &7" + (int) dist(p, d.tx, d.tz) + " m" : ""));
            if (d.job > 0 && ticks % 10 == 0) w.spawnParticle(Particle.END_ROD, new Location(w, ox + d.tx + 0.5, oy + d.ty + (ticks / 10 % 20), oz + d.tz + 0.5), 1, 0, 0, 0, 0);
        }
    }
    private double dist(Player p, double x, double z) { return Math.hypot(p.getLocation().getX() - ox - x, p.getLocation().getZ() - oz - z); }
    private String jobText(D d) {
        return switch (d.job) {
            case 1 -> "doruč balík k &c✖";
            case 2 -> d.stage == 0 ? "vyzvedni pasažéra u &c✖" : "odvez pasažéra k &c✖";
            default -> d.ore > 0 ? "marsit: " + d.ore + " &7– prodej na zeleném padu" : "těž marsit v kráteru";
        };
    }

    private void job(Player p, D d) {
        Location l = p.getLocation(); int bx = l.getBlockX() - ox, bz = l.getBlockZ() - oz;
        // stoupnutí na pad
        for (int j = 0; j < 4; j++) if (Math.abs(bx - pads[j][0]) <= 1 && Math.abs(bz - pads[j][1]) <= 1 && l.getY() < oy + 2.5) {
            if (j == 3) { if (d.ore > 0) { int pay = d.ore * 18; d.money += pay; U.title(p, "&a+" + pay + " kreditů", "&7Prodal jsi " + d.ore + " marsitu"); d.ore = 0; p.getInventory().remove(Material.REDSTONE); U.sound(p, Sound.ENTITY_VILLAGER_YES, 1.2f); } return; }
            if (d.job != j + 1) startJob(p, d, j + 1);
            return;
        }
        if (d.job == 1 && dist(p, d.tx, d.tz) < 3.5 && Math.abs(l.getY() - oy - d.ty) < 4) {
            int pay = 45 + (int) (Math.hypot(d.tx - pads[0][0], d.tz - pads[0][1]) / 2.5) + (d.ty > 5 ? 40 : 0);
            long secs = (System.currentTimeMillis() - d.started) / 1000; if (secs < 45) pay += 25;
            d.money += pay; d.deliveries++;
            U.title(p, "&a+" + pay + " kreditů", secs < 45 ? "&eRychlé doručení +25!" : "&7Balík doručen");
            U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
            nextTarget(d);
        } else if (d.job == 2) {
            if (d.car == null) return;
            if (d.stage == 0 && dist(p, d.tx, d.tz) < 5 && Math.abs(l.getY() - oy - d.ty) < 6) {
                if (d.passenger != null) d.passenger.remove();
                d.passenger = null; d.stage = 1; int[] a0 = new int[]{(int) d.tx, (int) d.tz}; nextTarget(d);
                d.started = System.currentTimeMillis();
                U.title(p, "&e🧍 Pasažér nastoupil", "&7Odvez ho k červenému ✖");
            } else if (d.stage == 1 && dist(p, d.tx, d.tz) < 5 && Math.abs(l.getY() - oy - d.ty) < 6) {
                int pay = 70 + (int) Math.max(0, 60 - (System.currentTimeMillis() - d.started) / 1000);
                d.money += pay; U.title(p, "&a+" + pay + " kreditů", "&7Spokojený pasažér!"); U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
                d.stage = 0; nextTarget(d); spawnPassenger(d);
            }
        }
    }
    private void startJob(Player p, D d, int j) {
        if (d.passenger != null) { d.passenger.remove(); d.passenger = null; }
        d.job = j; d.stage = 0;
        if (j == 3) { d.tx = mineX; d.tz = mineZ; d.ty = 20; U.title(p, JOBS[2], "&7Leť na těžební asteroid a vytěž marsit (červená ruda)"); }
        else { nextTarget(d); if (j == 2) { spawnPassenger(d); U.title(p, JOBS[1], "&7Vezmi si auto a vyzvedni pasažéra"); } else { U.title(p, JOBS[0], "&7Doruč balík k červenému ✖ na mapě"); p.getInventory().setItem(1, U.item(Material.BUNDLE, 1, "&b📦 Balík")); } }
        U.sound(p, Sound.UI_BUTTON_CLICK, 1.2f);
    }
    private void nextTarget(D d) {
        int[] a = addresses.get(rnd.nextInt(addresses.size()));
        d.tx = a[0]; d.tz = a[1]; d.ty = (a.length > 2 ? a[2] : 0) + 1; d.started = System.currentTimeMillis();
    }

    // ---------------- NPC ----------------
    private void spawnNpcs() {
        String[] names = {"Bob", "Zorg", "Pepa Kosmonaut", "Lady Nova", "Robo-Karel", "Máňa", "Kapitán Krab", "Slečna Kometa", "Dědek Meteor", "Jirka Laser", "Fíla", "Zuza"};
        Color[] cols = {Color.ORANGE, Color.AQUA, Color.LIME, Color.FUCHSIA, Color.YELLOW, Color.WHITE, Color.RED, Color.PURPLE};
        String[] role = {"&7občan", "&6Kurátor muzea", "&aRealitní agentka", "&cProdejce raket", "&eBarman"};
        for (double[] sp : npcSpots) { int r = (int) sp[3]; String nm = r == 0 ? names[rnd.nextInt(names.length)] : r == 1 ? "Profesor Kráter" : r == 2 ? "Ing. Hvězdová" : r == 3 ? "Raketový Rudla" : "Barman Ufo";
            npcs.add(spawn(new Location(w, ox + sp[0], oy + sp[1], oz + sp[2]), Mannequin.class, m -> { cz.adrrex.squarestar.LobbyFx.npc(m, "&f" + nm, role[r] + " &8· &7pravý klik", "npc"); cz.adrrex.squarestar.LobbyFx.suit(m, cols[rnd.nextInt(cols.length)], null); m.addScoreboardTag("mc_role_" + r); })); }
        for (int k = 0; k < 14; k++) { double an = rnd.nextDouble() * Math.PI * 2, r = 10 + rnd.nextDouble() * 10; String nm = names[k % names.length];
            Mannequin m = spawn(new Location(w, ox + Math.cos(an) * r, oy + 1, oz + Math.sin(an) * r), Mannequin.class, q -> { cz.adrrex.squarestar.LobbyFx.npc(q, "&f" + nm, "&7občan Marsu", "npc"); cz.adrrex.squarestar.LobbyFx.suit(q, cols[rnd.nextInt(cols.length)], null); q.addScoreboardTag("mc_role_0"); });
            npcs.add(m); walk.put(m, new double[]{0, 0, 0}); }
    }
    /** občané se procházejí po palubě (mimo budovy) */
    private void walkNpcs() {
        if (ticks % 2 != 0) return;
        for (Map.Entry<Mannequin, double[]> en : walk.entrySet()) { Mannequin m = en.getKey(); double[] t = en.getValue(); if (!m.isValid()) continue;
            Location l = m.getLocation(); double dx = ox + t[0] - l.getX(), dz = oz + t[1] - l.getZ(), dd = Math.hypot(dx, dz);
            if (t[2] > 0) { t[2]--; continue; }
            if (dd < 0.4) { double an = rnd.nextDouble() * Math.PI * 2, r = 10 + rnd.nextDouble() * 11; t[0] = Math.cos(an) * r; t[1] = Math.sin(an) * r; t[2] = 20 + rnd.nextInt(60); continue; }
            Location n = l.clone().add(dx / dd * 0.16, 0, dz / dd * 0.16); n.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
            if (n.getBlock().getType().isSolid() || n.clone().add(0, 1, 0).getBlock().getType().isSolid()) { t[0] = l.getX() - ox; t[1] = l.getZ() - oz; continue; }
            m.teleport(n); }
    }
    private void talk(Player p, D d, Mannequin m) {
        if (d == null) return;
        int role = m.getScoreboardTags().contains("mc_role_1") ? 1 : m.getScoreboardTags().contains("mc_role_2") ? 2 : m.getScoreboardTags().contains("mc_role_3") ? 3 : m.getScoreboardTags().contains("mc_role_4") ? 4 : 0;
        U.sound(p, Sound.ENTITY_VILLAGER_AMBIENT, 1.3f);
        switch (role) {
            case 1 -> { int n = 0;   // kurátor: vybere artefakty a vystaví je
                for (ItemStack it : p.getInventory().getContents()) { if (it == null) continue; String t = U.tagOf(it, "mc_art"); if (t == null) continue; int a = Integer.parseInt(t);
                    p.getInventory().remove(it); if (artDone[a]) continue; artDone[a] = true; n++; d.money += 150; exhibit(a, p); }
                if (n == 0) p.sendMessage(U.c("&6Profesor Kráter: &f„Nemáš nic pro muzeum. Hledej podezřelý štěrk a písek – je tam zakopaná historie!“ &7(" + done() + "/" + ART.length + ")"));
                else { U.title(p, "&a+" + n * 150 + " kreditů", "&7Muzeum: " + done() + "/" + ART.length + " artefaktů"); if (done() == ART.length) broadcast("&6&l🏛 MUZEUM JE KOMPLETNÍ! &eVšechny artefakty vystaveny!"); } }
            case 2 -> {   // realitka: koupě bytu
                if (d.home >= 0) { p.sendMessage(U.c("&aIng. Hvězdová: &f„Tvůj byt č. " + (d.home + 1) + " na tebe čeká!“")); return; }
                int free = -1; for (int k = 0; k < flats.size(); k++) if (!flatOwner.containsKey(k)) { free = k; break; }
                if (free < 0) { p.sendMessage(U.c("&aIng. Hvězdová: &f„Bohužel, všechny byty jsou prodané.“")); return; }
                if (d.money < 250) { p.sendMessage(U.c("&aIng. Hvězdová: &f„Byt stojí &e250 kreditů&f. Vrať se, až si vyděláš!“")); return; }
                d.money -= 250; d.home = free; flatOwner.put(free, p);
                U.title(p, "&a🏠 Koupil jsi byt!", "&7Byt č. " + (free + 1) + " – po omráčení se probudíš doma"); U.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
                broadcast("&a🏠 " + p.getName() + " si koupil byt v Nebule!"); }
            case 3 -> p.sendMessage(U.c("&cRaketový Rudla: &f„Rakety jsou támhle! Pravý klik a za &e60 kreditů&f je tvoje. Je 2× rychlejší než auto!“"));
            case 4 -> { if (d.money >= 10) { d.money -= 10; p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 600, 1)); p.sendMessage(U.c("&eBarman Ufo: &f„Jeden kosmo-koktejl! &7(-10 kreditů, rychlost na 30 s)“")); }
                else p.sendMessage(U.c("&eBarman Ufo: &f„Koktejl za 10 kreditů. Nejdřív si něco vydělej!“")); }
            default -> p.sendMessage(U.c("&f" + plain(m.getName()) + ": &7„" + TALK[rnd.nextInt(TALK.length)] + "“"));
        }
    }
    private static String plain(String t) { return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(U.c(t)); }
    private int done() { int n = 0; for (boolean b : artDone) if (b) n++; return n; }
    private void exhibit(int a, Player p) {
        double[] pd = pedestals.get(a);
        spawn(new Location(w, ox + pd[0], oy + pd[1], oz + pd[2]), ItemDisplay.class, e -> { e.setItemStack(new ItemStack(Material.valueOf(ART[a][1]))); e.setBrightness(new Display.Brightness(15, 15)); e.setGlowing(true);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7f, 0.7f, 0.7f), new Quaternionf())); e.setBillboard(Display.Billboard.VERTICAL); });
        spawn(new Location(w, ox + pd[0], oy + pd[1] + 1.1, oz + pd[2]), TextDisplay.class, e -> { e.text(U.c(ART[a][0] + "\n&7našel " + p.getName())); e.setBillboard(Display.Billboard.CENTER); e.setViewRange(0.5f);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf())); });
        broadcast("&6🏛 " + ART[a][0] + " &eje vystaven v muzeu!");
    }
    /** policejní dron: od 2 hvězd létá za hráčem a občas ho zasáhne paralyzérem */
    private void police(Player p, D d) {
        if (d.wanted < 2) { if (d.drone != null) { d.drone.remove(); d.drone = null; } return; }
        Location l = p.getLocation().add(Math.cos(ticks * 0.05) * 2.5, 3.2, Math.sin(ticks * 0.05) * 2.5);
        if (d.drone == null || !d.drone.isValid()) { d.drone = spawn(l, ItemDisplay.class, e -> { e.setItemStack(new ItemStack(Material.OBSERVER)); e.setTeleportDuration(2); e.setGlowing(true); e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7f, 0.35f, 0.7f), new Quaternionf())); }); U.title(p, "", "&c🚨 Policejní dron tě pronásleduje!"); }
        if (ticks % 2 == 0) d.drone.teleport(l);
        d.drone.setGlowColorOverride(ticks / 6 % 2 == 0 ? Color.RED : Color.BLUE);
        if (ticks % (70 - d.wanted * 8) == 0 && !safe(p.getLocation())) {
            Location from = d.drone.getLocation(); Vector dir = p.getEyeLocation().toVector().subtract(from.toVector());
            for (double t = 0; t < dir.length(); t += 0.3) w.spawnParticle(Particle.DUST, from.clone().add(dir.clone().normalize().multiply(t)), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.AQUA, 0.8f));
            p.damage(1.5 + d.wanted * 0.5); U.sound(p, Sound.ENTITY_GUARDIAN_ATTACK, 1.6f);
        }
    }

    // ---------------- metro ----------------
    /** bod na trati: t od 0 do počtu ostrovů, zastávky jsou na celých číslech (u okraje ostrova) */
    private double[] track(double t) {
        int n = islands.size(); int i = (int) Math.floor(t) % n, j = (i + 1) % n; double f = t - Math.floor(t);
        double[] a = stop(islands.get(i)), b = stop(islands.get(j));
        double e = f * f * (3 - 2 * f);      // plynulý rozjezd i brzda
        return new double[]{a[0] + (b[0] - a[0]) * e, a[1] + (b[1] - a[1]) * e + Math.sin(f * Math.PI) * 6, a[2] + (b[2] - a[2]) * e, Math.atan2(-(b[0] - a[0]), b[2] - a[2])};
    }
    private double[] stop(int[] is) { double ang = Math.atan2(is[1], is[0]); return new double[]{is[0] - Math.cos(ang) * (is[3] - 3), is[2] + 1.05, is[1] - Math.sin(ang) * (is[3] - 3)}; }
    private void spawnMetro() {
        if (islands.isEmpty()) return;
        double[] p0 = track(0); Location l = new Location(w, ox + p0[0], oy + p0[1], oz + p0[2]);
        for (int k = 0; k < 4; k++) { ArmorStand a = w.spawn(l, ArmorStand.class, e -> { e.setInvisible(true); e.setSmall(true); e.setGravity(false); e.setInvulnerable(true); e.setPersistent(false); e.setSilent(true); }); spawned.add(a); metroSeats.add(a); }
        float[][] parts = {{-1.1f, 0f, -3f, 2.2f, 0.2f, 6f}, {-1.1f, 0.2f, -3f, 0.12f, 1.6f, 6f}, {0.98f, 0.2f, -3f, 0.12f, 1.6f, 6f}, {-1.1f, 1.8f, -3f, 2.2f, 0.25f, 6f}, {-1.1f, 0.2f, 2.9f, 2.2f, 1.6f, 0.12f}, {-1.1f, 0.2f, -3f, 2.2f, 1.6f, 0.12f}, {-1.15f, 1.0f, -3f, 0.08f, 0.1f, 6f}, {1.07f, 1.0f, -3f, 0.08f, 0.1f, 6f}};
        Material[] mats = {Material.WHITE_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS, Material.WHITE_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS, Material.CYAN_CONCRETE, Material.CYAN_CONCRETE};
        for (int k = 0; k < parts.length; k++) { float[] q = parts[k]; Material m = mats[k];
            metroBody.add(spawn(l, BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setTeleportDuration(2); d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(new Transformation(new Vector3f(q[0], q[1], q[2]), new Quaternionf(), new Vector3f(q[3], q[4], q[5]), new Quaternionf())); })); }
        metroHit = spawn(l, Interaction.class, e -> { e.setInteractionWidth(2.4f); e.setInteractionHeight(2f); e.setResponsive(true); });
        spawn(l, TextDisplay.class, e -> { e.text(U.c("&b🚇 METRO")); e.setBillboard(Display.Billboard.CENTER); });
    }
    private void metro() {
        if (metroHit == null || ticks % 2 != 0) return;
        if (metroWait > 0) { if (--metroWait == 40) for (Player p : alive) if (p.getLocation().distance(metroHit.getLocation()) < 30) U.bar(p, "&b🚇 Metro odjíždí! &7(pravý klik = nastoupit)"); }
        else { metroT += 0.006; if (Math.abs(metroT - Math.round(metroT)) < 0.004) { metroT = Math.round(metroT); metroWait = 100;
            int[] is = islands.get((int) metroT % islands.size()); for (Player p : alive) if (p.getVehicle() != null && metroSeats.contains(p.getVehicle())) U.title(p, "", "&b🚇 Stanice: " + ISLE[is[4]]); } }
        double[] q = track(metroT); Location l = new Location(w, ox + q[0], oy + q[1], oz + q[2]); l.setYaw((float) Math.toDegrees(q[3]));
        for (BlockDisplay d : metroBody) d.teleport(l);
        metroHit.teleport(l);
        for (int k = 0; k < metroSeats.size(); k++) { Vector off = new Vector(k % 2 == 0 ? -0.5 : 0.5, 0, k < 2 ? -1.2 : 1.2).rotateAroundY(-q[3]); metroSeats.get(k).teleport(l.clone().add(off), TeleportFlag.EntityState.RETAIN_PASSENGERS); }
        for (Entity e : w.getNearbyEntities(l, 6, 6, 6)) if (e.getCustomName() == null && e instanceof TextDisplay td && td.getLocation().distance(l) < 6) td.teleport(l.clone().add(0, 3, 0));
    }

    // ---------------- Wobbly Life věci ----------------
    /** světelný výtah: paprsek z majáku tě vynese na ostrov a na konci postrčí na trávu */
    private void lift(Player p) {
        Location l = p.getLocation(); if (p.getVehicle() != null) return;
        D d = data.get(p); if (d == null) return;
        if (d.flyT > 0) {   // let tryskou: plynule k cíli, oblouk nahoru
            d.flyT--;
            Vector to = new Vector(ox + d.fx - l.getX(), oy + d.fy - l.getY(), oz + d.fz - l.getZ());
            double dist = to.length();
            if (dist < 1.8 || d.flyT == 0) { d.flyT = 0; p.setVelocity(new Vector(0, 0.1, 0)); p.setFallDistance(0); return; }
            Vector v = to.normalize().multiply(Math.min(1.4, 0.35 + dist * 0.06)); v.setY(v.getY() + Math.min(0.5, dist * 0.012));
            p.setVelocity(v); p.setFallDistance(0);
            if (ticks % 2 == 0) w.spawnParticle(Particle.SOUL_FIRE_FLAME, l, 2, 0.2, 0.1, 0.2, 0.01);
            return;
        }
        for (double[] j : jets) if (Math.abs(l.getX() - ox - j[0] - 0.5) < 1.6 && Math.abs(l.getZ() - oz - j[2] - 0.5) < 1.6 && Math.abs(l.getY() - oy - j[1]) < 1.2) {
            d.fx = j[3]; d.fy = j[4] + 1; d.fz = j[5]; d.flyT = 160;
            if (System.getProperty("ssdebug") != null) pl.getLogger().info("MC jet -> " + j[3] + "," + j[4] + "," + j[5]);
            p.setVelocity(new Vector(0, 1.0, 0)); U.sound(p, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.2f); U.bar(p, "&b🚀 Tryskový skok!");
            return;
        }
        // trampolíny na ostrově
        if (l.clone().add(0, -0.2, 0).getBlock().getType() == Material.SLIME_BLOCK && p.getVelocity().getY() < 0.1) { p.setVelocity(p.getVelocity().setY(1.25)); U.sound(p, Sound.BLOCK_SLIME_BLOCK_FALL, 1.4f); }
    }
    private void crime(Player p, D d, String what) {
        d.wanted = Math.min(5, d.wanted + 1); d.wantedT = 0;
        U.title(p, "", "&e" + "★".repeat(d.wanted) + " &c" + what + "!"); U.sound(p, Sound.BLOCK_NOTE_BLOCK_BELL, 0.6f);
        if (d.wanted >= 3) for (Player o : alive) if (o != p) U.bar(o, "&c🚨 " + p.getName() + " je hledaný (" + d.wanted + "★) – omrač ho laserem za odměnu!");
    }
    private void spawnCash() {
        double x, y, z;
        if (rnd.nextInt(3) == 0) { int[] is = islands.get(rnd.nextInt(islands.size())); x = is[0] - 4 + rnd.nextInt(3); z = is[1] + 3 + rnd.nextInt(3); y = is[2] + 1.6; }
        else { int[] a = addresses.get(rnd.nextInt(addresses.size())); x = a[0]; z = a[1]; y = a.length > 2 ? a[2] + 1.6 : 1.6; }
        double[] c = {x + 0.5, y, z + 0.5}; cash.add(c);
        cashEnt.add(spawn(new Location(w, ox + c[0], oy + c[1], oz + c[2]), ItemDisplay.class, e -> { e.setItemStack(new ItemStack(Material.GOLD_BLOCK)); e.setGlowing(true); e.setGlowColorOverride(Color.YELLOW);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf())); e.setBrightness(new Display.Brightness(15, 15)); }));
    }
    private void pickCash(Player p, D d) {
        Location l = p.getLocation();
        for (int i = 0; i < cash.size(); i++) { double[] c = cash.get(i);
            if (Math.abs(l.getX() - ox - c[0]) < 1.6 && Math.abs(l.getZ() - oz - c[2]) < 1.6 && Math.abs(l.getY() - oy - c[1] + 1) < 2.2) {
                int v = 25 + rnd.nextInt(40); d.money += v; U.title(p, "", "&6💰 +" + v + " kreditů"); U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 2f);
                cash.remove(i); ItemDisplay e = cashEnt.remove(i); if (e.isValid()) e.remove(); return; } }
    }
    /** HUD nahoře místo mapy v ruce: šipka k cíli, vzdálenost, peníze a hvězdy hledanosti (GTA) */
    private void hud(Player p, D d) {
        if (d.hud == null) return;
        double tx, tz; String what;
        if (d.job > 0) { tx = d.tx; tz = d.tz; what = d.ty > 5 ? "&d☁ cíl na ostrově" : "&c✖ cíl"; }
        else { int best = 0; double bd = 1e9; for (int j = 0; j < 3; j++) { double q = dist(p, pads[j][0], pads[j][1]); if (q < bd) { bd = q; best = j; } } tx = pads[best][0]; tz = pads[best][1]; what = "&7práce: " + JOBS[best]; }
        Location l = p.getLocation();
        double bearing = Math.toDegrees(Math.atan2(-(ox + tx + 0.5 - l.getX()), oz + tz + 0.5 - l.getZ()));
        double rel = ((bearing - l.getYaw()) % 360 + 540) % 360 - 180;
        String[] ar = {"⬆", "⬈", "➡", "⬊", "⬇", "⬋", "⬅", "⬉"};
        String arrow = ar[(int) Math.round(((rel + 360) % 360) / 45.0) % 8];
        String stars = d.wanted > 0 ? " &8| &e" + "★".repeat(d.wanted) + "&8" + "★".repeat(5 - d.wanted) : "";
        d.hud.setTitle(net.md_5.bungee.api.ChatColor.translateAlternateColorCodes('&', "&f&l" + arrow + " " + what + " &f" + (int) dist(p, tx, tz) + " m &8| &a💰 " + d.money + stars));
        d.hud.setColor(d.wanted > 0 ? org.bukkit.boss.BarColor.RED : org.bukkit.boss.BarColor.BLUE);
        d.hud.setProgress(Math.max(0, Math.min(1, 1 - (double) time / timeLimit())));
    }
    private void spawnPassenger(D d) {
        d.passenger = spawn(new Location(w, ox + d.tx + 0.5, oy + d.ty, oz + d.tz + 0.5), ArmorStand.class, e -> {
            e.setArms(true); e.setBasePlate(false); e.setInvulnerable(true); e.setGravity(false);
            e.getEquipment().setHelmet(new ItemStack(Material.GLASS)); e.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
            e.customName(U.c("&e🙋 Pasažér")); e.setCustomNameVisible(true);
        });
    }

    @Override public void onBlockDamage(org.bukkit.event.block.BlockDamageEvent e) {
        Block b = e.getBlock();
        Integer art = artBlocks.remove(U.pack(b.getX(), b.getY(), b.getZ()));
        if (art != null) { e.setCancelled(true); Player p = e.getPlayer();
            b.setType(Material.GRAVEL, false);
            ItemStack it = U.item(Material.valueOf(ART[art][1]), 1, ART[art][0], "&7Vzácný artefakt z Marsu", "&eOdnes ho kurátorovi do muzea!");
            p.getInventory().addItem(U.tag(it, "mc_art", String.valueOf(art)));
            U.title(p, "&6⛏ Artefakt!", ART[art][0]); U.sound(p, Sound.BLOCK_SUSPICIOUS_GRAVEL_BREAK, 1f); U.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f);
            broadcast("&6⛏ " + p.getName() + " &evykopal artefakt: " + ART[art][0]);
            return; }
        if (!ores.contains(U.pack(b.getX(), b.getY(), b.getZ()))) return;
        e.setCancelled(true);
        Player p = e.getPlayer(); D d = data.get(p); if (d == null) return;
        ores.remove(U.pack(b.getX(), b.getY(), b.getZ()));
        int n = b.getType() == Material.EMERALD_ORE ? 3 : 1;
        b.setType(Material.RED_TERRACOTTA, false);
        d.ore += n; p.getInventory().addItem(U.item(Material.REDSTONE, n, "&c✦ Marsit"));
        U.sound(p, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f);
        w.spawnParticle(Particle.DUST, b.getLocation().add(0.5, 0.8, 0.5), 10, 0.3, 0.3, 0.3, 0, new Particle.DustOptions(Color.RED, 1.2f));
        // ruda se po čase obnoví
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (state == State.RUNNING) { b.setType(n == 3 ? Material.EMERALD_ORE : Material.REDSTONE_ORE, false); ores.add(U.pack(b.getX(), b.getY(), b.getZ())); } }, 600);
    }

    /** létající auto */
    private void drive(Car c) {
        if (c.seat == null || !c.seat.isValid()) return;
        Player p = c.driver;
        if (p == null) for (Entity e : c.seat.getPassengers()) if (e instanceof Player q && data.containsKey(q)) { c.driver = p = q; data.get(q).car = c; }
        if (p != null && (!p.isOnline() || !c.seat.getPassengers().contains(p))) { if (data.containsKey(p)) data.get(p).car = null; c.driver = null; p = null; }
        if (p != null) {
            org.bukkit.Input in = p.getCurrentInput();
            if (System.getProperty("ssdebug") != null && ticks % 20 == 0) pl.getLogger().info("MC car " + in + " v=" + c.v + " y=" + c.y);
            if (in.isForward()) c.v += c.rocket ? 0.06 : 0.035; else if (in.isBackward()) c.v -= 0.04; else c.v *= 0.96;
            c.v = Math.max(-0.4, Math.min(c.rocket ? 2.4 : 1.25, c.v));
            if (in.isLeft()) c.yaw -= Math.toRadians(4); if (in.isRight()) c.yaw += Math.toRadians(4);
            c.vy = in.isJump() ? Math.min(0.45, c.vy + 0.05) : in.isSprint() ? Math.max(-0.45, c.vy - 0.05) : c.vy * 0.8;
            if (ticks % 3 == 0) w.spawnParticle(Particle.FLAME, c.seat.getLocation().add(Math.sin(c.yaw) * 1.2, 0.3, -Math.cos(c.yaw) * 1.2), 1, 0.1, 0.05, 0.1, 0.01);
        } else { c.v *= 0.9; c.vy *= 0.8; }
        double nx = c.x - Math.sin(c.yaw) * c.v, nz = c.z + Math.cos(c.yaw) * c.v, ny = Math.max(-34, Math.min(112, c.y + c.vy));
        if (solid(nx, ny, nz) || solid(nx, ny + 1, nz)) { if (Math.abs(c.v) > 0.6 && p != null) U.sound(p, Sound.ENTITY_IRON_GOLEM_HURT, 1.4f); c.v *= -0.2; nx = c.x; nz = c.z; if (solid(c.x, ny, c.z)) ny = c.y; }
        c.x = nx; c.z = nz; c.y = ny;
        // přestupky (hvězdičky jako v GTA): rychlá jízda nízko nad ulicí a srážka s chodcem
        if (p != null) { D dd = data.get(p);
            if (dd != null && c.y < 6 && c.y > -1 && Math.hypot(c.x, c.z) < 26 && Math.abs(c.v) > 1.05 && ticks % 40 == 0) crime(p, dd, "překročení rychlosti na palubě");
            if (dd != null && Math.abs(c.v) > 0.5) for (Player o : alive) if (o != p && o.getVehicle() == null && o.getLocation().distance(new Location(w, ox + c.x, oy + c.y, oz + c.z)) < 1.6) {
                o.setVelocity(new Vector(-Math.sin(c.yaw), 0.6, Math.cos(c.yaw)).multiply(0.9)); o.damage(3.0, p); crime(p, dd, "srazil jsi chodce"); } }
        Location l = new Location(w, ox + c.x, oy + c.y, oz + c.z); l.setYaw((float) Math.toDegrees(c.yaw));
        c.seat.teleport(l, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        for (BlockDisplay d : c.body) d.teleport(l);
        c.hit.teleport(l.clone().add(0, -0.2, 0));
    }
    private boolean solid(double x, double y, double z) { Block b = w.getBlockAt((int) Math.floor(ox + x), (int) Math.floor(oy + y), (int) Math.floor(oz + z)); return b.getType().isSolid(); }

    @Override protected void onDestroy() { if (ticker != null) ticker.cancel(); for (D d : data.values()) { if (d.hud != null) d.hud.removeAll(); if (d.drone != null) d.drone.remove(); } for (Player p : players) p.resetPlayerTime(); }
    @Override protected void timeUp() {
        Player best = null; int bm = -1;
        for (Player p : alive) { D d = data.get(p); if (d != null && d.money > bm) { bm = d.money; best = p; } }
        if (best != null) broadcast("&6&l🏆 " + best.getName() + " &6je nejbohatší na Marsu s &a" + bm + " kredity&6!");
        end(best == null ? List.of() : List.of(best));
    }
    @Override protected void checkWin() { if (state == State.RUNNING && alive.isEmpty()) end(List.of()); }
    @Override protected void onLeave(Player p) { D d = data.remove(p); if (d != null) { if (d.hud != null) d.hud.removeAll(); p.resetPlayerTime(); if (d.car != null) d.car.driver = null; if (d.passenger != null) d.passenger.remove(); } }
    @Override protected String status(Player p) { D d = data.get(p); return "&a💰 " + (d == null ? 0 : d.money) + " kreditů &8| &7Čas: &e" + fmt(Math.max(0, timeLimit() - time)); }
}
