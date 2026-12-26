package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameManager;
import cz.adrrex.squarestar.game.GameType;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/**
 * Parkour na Marsu – při každé hře se vygeneruje JINÁ trať z náhodných úseků:
 * skoky, schody, úzké trámy, vlny a jízda na vznášedle (nastoupíš a ve správnou chvíli vyskočíš na plošinu).
 * Plošiny před tebou se postupně vynořují z propasti.
 */
public final class Parkour extends Game {
    /** jedna vrstva bloků: x1..x2, z1..z2 (relativně k aréně), výška y */
    private record Plat(int x1, int y, int z1, int x2, int z2, Material m) {}
    /** vznášedlo: jede po ose z mezi z0 a z1, zastavuje u nástupní plošiny */
    private static final class Ride {
        double x, y, z0, z1, s = 0; int state = 0, wait = 0, side;   // 0 čeká, 1 jede tam, 2 pauza, 3 zpět
        ArmorStand seat; BlockDisplay body, glow; Player rider; boolean spawned;
    }

    private final List<Plat> plats = new ArrayList<>();
    private final Set<Integer> shown = new HashSet<>();
    private final List<Ride> rides = new ArrayList<>();
    private final List<int[]> checkpoints = new ArrayList<>();
    private final Map<Long, Integer> cpIndex = new HashMap<>();
    private final Map<Player, Integer> progress = new HashMap<>();
    private final Map<Player, Ride> riding = new HashMap<>();
    private int minY = 0;
    private long finish;
    private BukkitTask ticker2;
    private int tick2;

    private static final double CARPET_V = 0.2;

    public Parkour(GameManager gm, int slot) { super(gm, GameType.PARKOUR, slot); }

    @Override protected Object[][] themes() {
        return new Object[][]{
                new Object[]{"Zlatá dráha", 0, Material.RED_NETHER_BRICKS, Material.GOLD_BLOCK, Material.RED_SANDSTONE, Material.YELLOW_CONCRETE, Material.RED_TERRACOTTA, Material.YELLOW_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.HONEYCOMB_BLOCK, Material.BLACKSTONE, Material.SMOOTH_SANDSTONE},
                new Object[]{"Lávová dráha", 0, Material.RED_SANDSTONE, Material.MAGMA_BLOCK, Material.RED_TERRACOTTA, Material.BLACKSTONE, Material.ORANGE_TERRACOTTA, Material.NETHERRACK, Material.RED_NETHER_BRICKS, Material.POLISHED_BLACKSTONE_BRICKS, Material.BLACKSTONE, Material.BASALT}};
    }

    @Override public List<String> maps() { return List.of("Rudé kaňony", "Ledová kometa", "Neonová dráha"); }

    // ---------------- generátor trati ----------------
    private Material[] mats() {
        return map == 2
                ? new Material[]{Material.CYAN_CONCRETE, Material.MAGENTA_CONCRETE, Material.LIME_CONCRETE, Material.YELLOW_CONCRETE, Material.PURPLE_STAINED_GLASS}
                : map == 1
                ? new Material[]{Material.PACKED_ICE, Material.BLUE_ICE, Material.SNOW_BLOCK, Material.LIGHT_BLUE_CONCRETE, Material.CALCITE}
                : new Material[]{Material.RED_TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.WHITE_CONCRETE, Material.RED_SANDSTONE, Material.BLACKSTONE};
    }
    private int cx, cy, cz;   // kurzor generátoru = střed poslední plošiny (světové souřadnice relativně k aréně)
    /** směr trati: 0 = +z, 1 = +x, 3 = -x (nikdy zpět, takže se trať nekříží) */
    private int head = 0, sideOff = 0, nextTurn = 1;
    private int fx() { return head == 1 ? 1 : head == 3 ? -1 : 0; }
    private int fz() { return head == 0 ? 1 : 0; }
    private int sx() { return head == 0 ? 1 : 0; }
    private int sz() { return head == 1 ? -1 : head == 3 ? 1 : 0; }
    private void fwd(int n) { cx += fx() * n; cz += fz() * n; }
    private void side(int n) { int t = Math.max(-9, Math.min(9, sideOff + n)); n = t - sideOff; sideOff = t; cx += sx() * n; cz += sz() * n; }
    private void up(int n) { cy = Math.max(-14, Math.min(60, cy + n)); }
    private void plat(int x, int y, int z, int wd, int dp, Material m) {
        if (artPath == null) artPath = new ArrayList<>(); artPath.add(new double[]{x, z});   // kudy vede trať (pro krajinu kolem)
        if (head != 0) { int t = wd; wd = dp; dp = t; }
        int x1 = x - (wd - 1) / 2, z1 = z - (dp - 1) / 2;
        plats.add(new Plat(x1, y, z1, x1 + wd - 1, z1 + dp - 1, m));
        minY = Math.min(minY, y);
    }
    /** zatáčka: střídá doprava/doleva, mezi tím vždy kus rovně v +z */
    private void turn() {
        head = head == 0 ? (nextTurn > 0 ? 1 : 3) : 0;
        if (head == 0) nextTurn = -nextTurn;
        sideOff = 0;
    }

    /** pohyblivá plošina z pravých bloků (jako v Create): jezdí tam a zpět a veze hráče */
    private static final class Mover { int x, y, z, dx, dz, len, pos, dir = 1, wait; Material m; }
    private final List<Mover> movers = new ArrayList<>();
    /** hák na laně: jezdí nahoru a dolů, chytíš se Shiftem jen když je přesně u hlavy */
    private static final class Hook { double x, z; int yb, yt, tx, tz, ty; double y; int dir = 1, wait; BlockDisplay rope; org.bukkit.entity.ItemDisplay hook; Player held; }
    private final List<Hook> hooks = new ArrayList<>();
    private final Map<Player, Hook> holding = new HashMap<>();

    @Override protected void buildMap(U.BlockQueue.Builder b) {
        mapName = allMaps().get(Math.min(map, allMaps().size() - 1)) + " #" + (1000 + rnd.nextInt(9000));
        Material[] mats = mats();
        b.fill(ox - 2, oy, oz - 2, ox + 2, oy, oz + 2, map == 1 ? Material.PACKED_ICE : map == 2 ? Material.BLACK_CONCRETE : Material.RED_NETHER_BRICKS);
        checkpoints.add(new int[]{0, 0, 0, 0});
        cx = 0; cy = 0; cz = 0;
        int units = 0, lastCp = 0, lastKind = -1, sinceTurn = 0;
        final int TOTAL = 52 + rnd.nextInt(10);
        while (units < TOTAL) {
            int kind;
            do { kind = pickKind(); } while (kind == lastKind || (kind == 4 && (head != 0 || units < 4 || TOTAL - units < 8)) || (kind == 6 && units < 3));
            lastKind = kind;
            switch (kind) {
                case 0 -> { int n = 3 + rnd.nextInt(3); for (int i = 0; i < n; i++) jump(mats); units += n; }
                case 1 -> { // schody nahoru/dolů, cik-cak
                    boolean upw = rnd.nextInt(4) != 0; int n = 4 + rnd.nextInt(4), zig = rnd.nextBoolean() ? 1 : -1;
                    for (int i = 0; i < n; i++) { fwd(1 + rnd.nextInt(2)); side(zig * 2); if (i % 2 == 1) zig = -zig; up(upw ? 1 : -1); plat(cx, cy, cz, 1, 1, mats[rnd.nextInt(mats.length)]); }
                    units += n; }
                case 2 -> { // úzký trám s uhýbáním
                    int len = 5 + rnd.nextInt(4); Material m = mats[rnd.nextInt(mats.length)];
                    for (int i = 0; i < len; i++) { fwd(1); if (i % 2 == 1) side(rnd.nextBoolean() ? 1 : -1); plat(cx, cy, cz, 1, 1, m); }
                    up(1); fwd(2); plat(cx, cy, cz, 1, 1, m); units += 4; }
                case 3 -> { // věž: sloupky do výšky kolem dokola
                    int n = 5 + rnd.nextInt(3); int[][] ring = {{2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}, {-2, -2}, {0, -2}, {2, -2}};
                    int k = rnd.nextInt(8), dirr = rnd.nextBoolean() ? 1 : -1, bx = cx, bz = cz; fwd(3); bx = cx; bz = cz;
                    for (int i = 0; i < n; i++) { k = (k + dirr * 2 + 8) % 8; up(1); cx = bx + ring[k][0]; cz = bz + ring[k][1]; plat(cx, cy, cz, 1, 1, mats[rnd.nextInt(mats.length)]); }
                    cx = bx; cz = bz; sideOff = 0; units += n; }
                case 4 -> units += ride();
                case 5 -> units += mover(mats);
                default -> units += hook();
            }
            sinceTurn++;
            if (units - lastCp >= 9 && units < TOTAL) { checkpoint(); lastCp = units; if (sinceTurn >= 2 && rnd.nextInt(3) != 0) { turn(); sinceTurn = 0; } }
        }
        // cíl
        fwd(4);
        plat(cx, cy, cz, 5, 5, Material.EMERALD_BLOCK);
        finish = U.pack(ox + cx, oy + cy, oz + cz);
        b.set(ox + cx, oy + cy + 1, oz + cz, Material.BEACON);
    }
    private int pickKind() { int r = rnd.nextInt(15); return r < 3 ? 0 : r < 5 ? 1 : r < 7 ? 2 : r < 9 ? 3 : r < 10 ? 4 : r < 12 ? 5 : 6; }

    private void jump(Material[] mats) {
        fwd(2 + rnd.nextInt(3));
        side(rnd.nextInt(5) - 2);
        int r = rnd.nextInt(10); up(r < 3 ? 1 : r < 4 ? 2 : r < 6 ? -1 : 0);
        Material m = mats[rnd.nextInt(mats.length)];
        plat(cx, cy, cz, 1, 1, m);
    }

    private void checkpoint() {
        fwd(3);
        plat(cx, cy, cz, 3, 3, Material.GOLD_BLOCK);
        int idx = checkpoints.size();
        checkpoints.add(new int[]{cx, cy, cz, head});
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) cpIndex.put(U.pack(ox + cx + a, oy + cy, oz + cz + c), idx);
        fwd(1);
    }

    /** pohyblivá plošina přes mezeru */
    private int mover(Material[] mats) {
        fwd(3); plat(cx, cy, cz, 3, 3, Material.LIGHT_BLUE_CONCRETE);
        int gap = 6 + rnd.nextInt(4);
        Mover m = new Mover(); m.dx = fx(); m.dz = fz(); m.len = gap - 4; m.y = cy;
        m.x = cx + fx() * 2; m.z = cz + fz() * 2; m.m = map == 2 ? Material.MAGENTA_CONCRETE : Material.CYAN_CONCRETE;
        // šikmo nahoru: někdy cílová plošina výš
        movers.add(m);
        fwd(gap + 1); plat(cx, cy, cz, 3, 3, Material.LIGHT_BLUE_CONCRETE);
        fwd(1);
        return 6;
    }

    /** hák na laně: nástupní plošina, hák nad mezerou, horní plošina výš */
    private int hook() {
        fwd(3); plat(cx, cy, cz, 3, 3, Material.YELLOW_CONCRETE);
        Hook h = new Hook(); int H = 7 + rnd.nextInt(4);
        h.x = cx + fx() * 2.5 + 0.5 - fx() * 0.0; h.z = cz + fz() * 2.5 + 0.5;
        if (fx() < 0) h.x = cx - 2.5 + 0.5;
        h.yb = cy + 2; h.yt = cy + H + 2; h.y = h.yb;
        fwd(5); up(H); plat(cx, cy, cz, 3, 3, Material.YELLOW_CONCRETE);
        h.tx = cx; h.ty = cy; h.tz = cz;
        hooks.add(h);
        fwd(1);
        return 7;
    }

    /** vznášedlo: nástupní plošina, vznášedlo jezdí v ose z, přistávací plošina je vedle trasy */
    private int ride() {
        int L = 18 + rnd.nextInt(8);
        fwd(4);
        plat(cx, cy, cz, 3, 3, Material.CYAN_CONCRETE);       // nástupní plošina
        Ride r = new Ride();
        r.x = cx; r.y = cy; r.z0 = cz + 3.2; r.z1 = cz + 3.2 + L;
        r.side = sideOff > 3 ? -1 : sideOff < -3 ? 1 : rnd.nextBoolean() ? 1 : -1;
        rides.add(r);
        int lz = (int) (r.z0 + L * (0.45 + rnd.nextDouble() * 0.2));
        cz = lz; side(r.side * 5);
        r.side = cx > r.x ? 1 : -1;
        up(rnd.nextInt(3) - 1);
        plat(cx, cy, cz, 5, 5, Material.LIME_CONCRETE);       // přistávací plošina (široká, ať je okno na skok)
        r.z1 = lz + 4;
        fwd(1);
        return 9;
    }

    @Override protected int voidY() { return oy + minY - 14; }
    @Override protected int timeLimit() { return 420; }

    // ---------------- hra ----------------
    @Override protected void start() {
        for (Player p : players) { progress.put(p, 0); p.teleport(cp(0)); }
        broadcast("&eDoskákej na &asmaragdovou plošinu&e! Zlaté bloky jsou &6checkpointy&e. &bVznášedlo&e: nastup a vyskoč u zelené plošiny!");
        broadcast("&b⇄ Modré plošiny &ejezdí – postav se na ně. &e⚓ Žlutý hák&e: když je přesně u tvé hlavy, zmáčkni &6Shift &ea vyveze tě nahoru!");
        for (Mover m : movers) placeMover(m, true);
        for (Hook h : hooks) spawnHook(h);
        ticker2 = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 2, 2);
    }

    private Location cp(int i) { int[] c = checkpoints.get(i); int hd = c[3]; return U.center(w, ox + c[0], oy + c[1] + 1, oz + c[2]).setDirection(new Vector(hd == 1 ? 1 : hd == 3 ? -1 : 0, 0, hd == 0 ? 1 : 0)); }

    @Override protected void onDestroy() { dead = true; if (ticker2 != null) ticker2.cancel(); }

    private void tick() {
        if (state != State.RUNNING && state != State.ENDING) return;
        tick2++;
        // plošiny před hráči se vynoří z propasti
        if (state == State.RUNNING) {
            int n = 0;
            for (int i = 0; i < plats.size() && n < 8; i++) {
                if (shown.contains(i)) continue;
                Plat pt = plats.get(i);
                double px = ox + (pt.x1 + pt.x2) / 2.0, py = oy + pt.y, pz = oz + (pt.z1 + pt.z2) / 2.0;
                boolean near = false; double minD = 1e9;
                for (Player p : alive) {
                    Location l = p.getLocation();
                    if (Math.abs(l.getZ() - pz) < 40 && Math.abs(l.getX() - px) < 40 && Math.abs(l.getY() - py) < 40) { near = true; minD = Math.min(minD, Math.hypot(l.getX() - px, l.getZ() - pz)); }
                }
                // blízko hráče je plošina rovnou pevná (jinak by hráč proběhl animací a propadl se); daleko se hezky vynoří
                if (near) { shown.add(i); reveal(pt, minD < 20); n++; }
            }
        }
        for (Ride r : rides) tickRide(r);
        if (state == State.RUNNING) { if (tick2 % 4 == 0) for (Mover m : movers) tickMover(m); for (Hook h : hooks) tickHook(h); }
    }

    // ---------------- pohyblivé plošiny ----------------
    private void placeMover(Mover m, boolean on) {
        int bx = m.x + m.dx * m.pos, bz = m.z + m.dz * m.pos;
        for (int a = -1; a <= 1; a++) for (int c = 0; c <= 1; c++) {
            int x = bx + (m.dx != 0 ? c * m.dx : a), z = bz + (m.dz != 0 ? c * m.dz : a);
            Block bl = w.getBlockAt(ox + x, oy + m.y, oz + z);
            if (on) { if (bl.getType().isAir()) { bl.setType(m.m, false); markPlaced(bl); } } else if (bl.getType() == m.m) bl.setType(Material.AIR, false);
        }
    }
    private void tickMover(Mover m) {
        if (m.wait > 0) { m.wait--; return; }
        int nx = m.pos + m.dir;
        if (nx < 0 || nx > m.len) { m.dir = -m.dir; m.wait = 5; return; }
        // hráči stojící na plošině jedou s ní
        int bx = m.x + m.dx * m.pos, bz = m.z + m.dz * m.pos;
        List<Player> on = new ArrayList<>();
        for (Player p : alive) {
            Location l = p.getLocation(); double rx = l.getX() - ox, rz = l.getZ() - oz;
            double minx = Math.min(bx, bx + m.dx) - (m.dx == 0 ? 1 : 0), maxx = Math.max(bx, bx + m.dx) + (m.dx == 0 ? 1 : 0) + 1;
            double minz = Math.min(bz, bz + m.dz) - (m.dz == 0 ? 1 : 0), maxz = Math.max(bz, bz + m.dz) + (m.dz == 0 ? 1 : 0) + 1;
            if (rx >= minx - 0.3 && rx <= maxx + 0.3 && rz >= minz - 0.3 && rz <= maxz + 0.3 && l.getY() - (oy + m.y + 1) > -0.1 && l.getY() - (oy + m.y + 1) < 0.6) on.add(p);
        }
        placeMover(m, false); m.pos = nx; placeMover(m, true);
        for (Player p : on) { Location l = p.getLocation().add(m.dx * m.dir, 0, m.dz * m.dir); l.setY(oy + m.y + 1); p.teleport(l); }
        w.playSound(new Location(w, ox + bx, oy + m.y, oz + bz), Sound.BLOCK_PISTON_CONTRACT, SoundCategory.BLOCKS, 0.25f, 1.6f);
    }

    // ---------------- hák na laně ----------------
    private void spawnHook(Hook h) {
        Location l = new Location(w, ox + h.x, oy + h.y, oz + h.z);
        h.rope = spawn(l, BlockDisplay.class, e -> { e.setBlock(Material.IRON_CHAIN.createBlockData()); e.setBrightness(new Display.Brightness(15, 15)); e.setTeleportDuration(2); });
        h.hook = spawn(l, org.bukkit.entity.ItemDisplay.class, e -> { e.setItemStack(new org.bukkit.inventory.ItemStack(Material.LANTERN)); e.setBrightness(new Display.Brightness(15, 15)); e.setTeleportDuration(2);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.9f, 0.9f, 0.9f), new AxisAngle4f())); e.setGlowing(true); e.setGlowColorOverride(Color.YELLOW); });
        // kladka nahoře
        Block top = w.getBlockAt((int) Math.floor(ox + h.x), oy + h.yt + 2, (int) Math.floor(oz + h.z)); top.setType(Material.IRON_BLOCK, false); markPlaced(top);
    }
    private void tickHook(Hook h) {
        if (h.hook == null || !h.hook.isValid()) return;
        if (h.wait > 0) h.wait -= 2;
        else {
            h.y += h.dir * (h.dir > 0 ? 0.32 : 0.45);
            if (h.y >= h.yt) { h.y = h.yt; h.dir = -1; h.wait = 16; if (h.held != null) release(h, true); }
            if (h.y <= h.yb) { h.y = h.yb; h.dir = 1; h.wait = 24; }
        }
        Location hl = new Location(w, ox + h.x, oy + h.y, oz + h.z);
        h.hook.teleport(hl);
        double ropeLen = h.yt + 2 - h.y;
        h.rope.teleport(hl.clone().add(-0.5, 0.4, -0.5));
        h.rope.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(), new Vector3f(1, (float) Math.max(0.1, ropeLen - 0.4), 1), new AxisAngle4f()));
        // chycení: Shift, hák musí být přesně u hlavy (± 0.55 bloku)
        if (h.held == null && h.dir > 0 && h.wait <= 0) for (Player p : alive) {
            if (holding.containsKey(p) || !p.getCurrentInput().isSneak()) continue;
            Location l = p.getLocation(); double head = l.getY() + 1.7;
            if (Math.hypot(l.getX() - hl.getX(), l.getZ() - hl.getZ()) < 1.35 && Math.abs(head - hl.getY()) < 0.55) {
                h.held = p; holding.put(p, h);
                U.title(p, "&e⚓ Chycen!", "&7Drž se, jede to nahoru");
                U.sound(p, Sound.ITEM_ARMOR_EQUIP_CHAIN, 1.2f);
                break;
            }
        }
        if (h.held != null) {
            Player p = h.held;
            if (!p.isOnline() || !alive.contains(p)) { release(h, false); return; }
            Location t = hl.clone().add(0, -2.1, 0); t.setYaw(p.getLocation().getYaw()); t.setPitch(p.getLocation().getPitch());
            p.teleport(t); p.setVelocity(new Vector()); p.setFallDistance(0);
            if (p.getCurrentInput().isJump() && h.y > h.yb + 1.5) release(h, false);   // pustit se
        }
    }
    private void release(Hook h, boolean atTop) {
        Player p = h.held; h.held = null; if (p == null) return; holding.remove(p);
        if (atTop) {
            Location t = U.center(w, ox + h.tx, oy + h.ty + 1, oz + h.tz); t.setYaw(p.getLocation().getYaw());
            p.teleport(t); U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.8f);
        }
    }

    /** neviditelné světlo nad plošinou – ve tmě (i se shadery) je vidět, kam skočit */
    private void glow(Plat pt) {
        Block l = w.getBlockAt(ox + (pt.x1 + pt.x2) / 2, oy + pt.y + 2, oz + (pt.z1 + pt.z2) / 2);
        if (!l.getType().isAir()) return;
        l.setBlockData(org.bukkit.Bukkit.createBlockData("minecraft:light[level=12]"), false); markPlaced(l);
    }
    /** animace: plošina vyjede z propasti, pak se z ní stanou skutečné bloky */
    private void reveal(Plat pt, boolean instant) {
        int wd = pt.x2 - pt.x1 + 1, dp = pt.z2 - pt.z1 + 1;
        Location base = new Location(w, ox + pt.x1, oy + pt.y, oz + pt.z1);
        if (instant) {
            for (int x = pt.x1; x <= pt.x2; x++) for (int z = pt.z1; z <= pt.z2; z++) {
                Block bl = w.getBlockAt(ox + x, oy + pt.y, oz + z);
                if (bl.getType().isAir()) { bl.setType(pt.m, false); markPlaced(bl); }
            }
            glow(pt);
            for (Ride r : rides) if (!r.spawned && Math.abs(r.x - (pt.x1 + pt.x2) / 2.0) < 1.5 && Math.abs(r.y - pt.y) < 1 && r.z0 - (pt.z2) < 4.5 && r.z0 > pt.z2) spawnRide(r);
            return;
        }
        BlockDisplay d = spawn(base, BlockDisplay.class, e -> {
            e.setBlock(pt.m.createBlockData());
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformation(new Transformation(new Vector3f(0, -9, 0), new AxisAngle4f(), new Vector3f(wd, 1, dp), new AxisAngle4f()));
        });
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0); d.setInterpolationDuration(16);
            d.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(), new Vector3f(wd, 1, dp), new AxisAngle4f()));
            w.playSound(base, Sound.BLOCK_PISTON_EXTEND, SoundCategory.BLOCKS, 0.5f, 0.7f + rnd.nextFloat() * 0.5f);
            w.spawnParticle(Particle.CLOUD, base.clone().add(wd / 2.0, -2, dp / 2.0), 6, wd / 2.0, 1.5, dp / 2.0, 0.02);
        }, 3);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (dead) return;
            for (int x = pt.x1; x <= pt.x2; x++) for (int z = pt.z1; z <= pt.z2; z++) {
                Block bl = w.getBlockAt(ox + x, oy + pt.y, oz + z);
                if (bl.getType().isAir()) { bl.setType(pt.m, false); markPlaced(bl); }
            }
            glow(pt);
            if (d.isValid()) d.remove();
        }, 21);
        // vznášedlo patřící k této plošině se objeví spolu s ní
        for (Ride r : rides) if (!r.spawned && Math.abs(r.x - (pt.x1 + pt.x2) / 2.0) < 1.5 && Math.abs(r.y - pt.y) < 1 && r.z0 - (pt.z2) < 4.5 && r.z0 > pt.z2) spawnRide(r);
    }
    private boolean dead;

    private void spawnRide(Ride r) {
        r.spawned = true;
        Location l = new Location(w, ox + r.x + 0.5, oy + r.y + 1, oz + r.z0);
        r.seat = spawn(l, ArmorStand.class, e -> { e.setInvisible(true); e.setSmall(true); e.setGravity(false); e.setInvulnerable(true); e.setSilent(true); e.setBasePlate(false); });
        r.body = spawn(l.clone().add(-1.5, -0.45, -1.5), BlockDisplay.class, e -> {
            e.setBlock(Material.CYAN_CONCRETE.createBlockData()); e.setBrightness(new Display.Brightness(15, 15)); e.setTeleportDuration(2);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(3, 0.45f, 3), new AxisAngle4f()));
        });
        r.glow = spawn(l.clone().add(-1.2, -0.02, -1.2), BlockDisplay.class, e -> {
            e.setBlock(Material.SEA_LANTERN.createBlockData()); e.setBrightness(new Display.Brightness(15, 15)); e.setTeleportDuration(2);
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(2.4f, 0.1f, 2.4f), new AxisAngle4f()));
        });
        w.spawnParticle(Particle.END_ROD, l, 20, 1.2, 0.3, 1.2, 0.05);
    }

    private void moveRide(Ride r) {
        double z = r.z0 + r.s;
        Location l = new Location(w, ox + r.x + 0.5, oy + r.y + 1, oz + z);
        r.seat.teleport(l);
        r.body.teleport(l.clone().add(-1.5, -0.45, -1.5));
        r.glow.teleport(l.clone().add(-1.2, -0.02, -1.2));
    }

    private void tickRide(Ride r) {
        if (!r.spawned || r.seat == null || !r.seat.isValid()) return;
        if (r.rider != null && (!r.rider.isOnline() || !r.seat.getPassengers().contains(r.rider))) { riding.remove(r.rider); r.rider = null; }
        // nástup: hráč přijde k vznášedlu, když čeká na startu
        if (r.rider == null && r.state == 0) {
            for (Player p : alive) {
                if (riding.containsKey(p)) continue;
                Location pl2 = p.getLocation(), c = r.seat.getLocation();
                if (Math.abs(pl2.getX() - c.getX()) < 1.7 && Math.abs(pl2.getZ() - c.getZ()) < 1.7 && Math.abs(pl2.getY() - c.getY()) < 1.6) {
                    r.rider = p; riding.put(p, r); r.seat.addPassenger(p); r.wait = 0;
                    U.title(p, "&b◆ Vznášedlo", "&7Vyskoč (mezerník / Shift) u zelené plošiny!");
                    U.sound(p, Sound.BLOCK_BEACON_ACTIVATE, 1.6f);
                    break;
                }
            }
        }
        // vyskočení (mezerník)
        if (r.rider != null && r.rider.getCurrentInput().isJump()) jumpOff(r.rider, r);
        switch (r.state) {
            case 0 -> { r.wait += 2; if ((r.rider != null && r.wait >= 30) || r.wait >= 140) r.state = 1; }
            case 1 -> { r.s += CARPET_V * 2; if (r.s >= r.z1 - r.z0) { r.s = r.z1 - r.z0; r.state = 2; r.wait = 0; } }
            case 2 -> { r.wait += 2; if (r.wait >= 30) r.state = 3; }
            case 3 -> { r.s -= CARPET_V * 2; if (r.s <= 0) { r.s = 0; r.state = 0; r.wait = 0; } }
        }
        moveRide(r);
        if (tick2 % 4 == 0) w.spawnParticle(Particle.END_ROD, r.seat.getLocation().add(0, -0.4, 0), 1, 1.0, 0.05, 1.0, 0.01);
    }

    private void jumpOff(Player p, Ride r) {
        if (r.rider != p) return;
        double vz = r.state == 1 ? CARPET_V : r.state == 3 ? -CARPET_V : 0;
        r.seat.removePassenger(p);
        r.rider = null; riding.remove(p);
        Bukkit.getScheduler().runTask(pl, () -> p.setVelocity(new Vector(r.side * 0.2, 0.46, vz)));
        U.sound(p, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f);
    }

    /** Shift = sesednutí z vznášedla -> také skok */
    @Override public boolean canExitVehicle(Player p) {
        Ride r = riding.get(p);
        if (r != null) {
            double vz = r.state == 1 ? CARPET_V : r.state == 3 ? -CARPET_V : 0;
            riding.remove(p); if (r.rider == p) r.rider = null;
            Bukkit.getScheduler().runTask(pl, () -> p.setVelocity(new Vector(r.side * 0.2, 0.46, vz)));
        }
        return true;
    }

    @Override public void onMove(Player p, Location to) {
        Block below = to.clone().subtract(0, 0.2, 0).getBlock();
        Material m = below.getType();
        if (m == Material.GOLD_BLOCK) {
            Integer idx = cpIndex.get(U.pack(below.getX(), below.getY(), below.getZ()));
            if (idx != null && idx > progress.getOrDefault(p, 0)) {
                progress.put(p, idx);
                U.title(p, "&6Checkpoint " + idx, "&7Super, jen tak dál!");
                U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
            }
        } else if (m == Material.EMERALD_BLOCK || m == Material.BEACON) {
            broadcast("&a&l" + p.getName() + " &adoskákal do cíle za &e" + fmt(time) + "&a!");
            end(List.of(p));
        }
    }

    @Override public void onVoid(Player p) {
        Hook hk = holding.remove(p); if (hk != null) hk.held = null;
        Ride r = riding.remove(p);
        if (r != null && r.rider == p) r.rider = null;
        p.teleport(cp(progress.getOrDefault(p, 0))); p.setFallDistance(0); U.sound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1f);
    }

    @Override protected void checkWin() { if (state == State.RUNNING && alive.isEmpty()) end(List.of()); }

    @Override protected void timeUp() {
        Player best = null; int bp = -1;
        for (Player p : alive) { int v = progress.getOrDefault(p, 0); if (v > bp) { bp = v; best = p; } }
        end(best == null ? List.of() : List.of(best));
    }

    @Override protected String status() {
        return "&7Čas: &e" + fmt(time) + " &8| &7Checkpointy: &6" + (checkpoints.size() - 1) + " &8| &7Cíl: &asmaragdy";
    }
}
