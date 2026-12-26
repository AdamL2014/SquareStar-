package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.MiniMap;
import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameManager;
import cz.adrrex.squarestar.game.GameType;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.data.type.Snow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapCursor;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Lyže na Marsu: sjezd dolů po svahu, vyhýbáš se stromům a kamenům, skáčeš z ramp a ve vzduchu děláš triky
 * kombinacemi kláves (W W = salto vpřed, S S = salto vzad, A A / D D = vrut 360°, mezerník mezerník = grab, W S = superman).
 * Body za triky se násobí kombem, za pád o ně přijdeš. Kdo má v cíli nejvíc bodů, vyhrává.
 */
public final class Ski extends Game {
    private static final int L = 430, HW = 14;          // délka svahu, polovina šířky
    private static final double GRAV = 0.045;           // nízká gravitace (Mars)

    private record Ramp(double x, double z, double len, double h, double hw) {}
    private record Obst(double x, double z, double r, double top) {}
    private final List<Ramp> ramps = new ArrayList<>();
    private final List<Obst> obst = new ArrayList<>();
    private final List<double[]> stars = new ArrayList<>();   // x, y, z, sebráno(0/1)
    private final List<ItemDisplay> starEnt = new ArrayList<>();

    private static final class S {
        double x, z, y, vy, yaw, v, last; boolean air, done; int ghost, crash, trickT, trickLen, combo = 1, groundT, uSpd, uTurn, uJump, points, pending, finishT;
        String trick; char axis; int dirSign; ArmorStand st; BlockDisplay skiL, skiR;
        boolean pf, pb, pl, pr, pj; final Deque<long[]> keys = new ArrayDeque<>(); String lastTricks = "";
    }
    private final Map<Player, S> st = new HashMap<>();
    private BukkitTask ticker;
    private int ticks, go;

    public Ski(GameManager gm, int slot) { super(gm, GameType.SKI, slot); }

    @Override public List<String> maps() { return List.of("Ledový svah Olympu", "Prachová sjezdovka"); }

    // ---------------- terén ----------------
    /** výška povrchu (relativně k oy) – hladká funkce, fyzika jede po ní, bloky ji jen kreslí */
    private double base(double z) { return 150 - z * 0.36 + Math.sin(z / 23.0) * 1.6 + Math.sin(z / 7.3) * 0.25; }
    private double ground(double x, double z) {
        double g = base(z);
        if (z > L) g = base(L);
        for (Ramp r : ramps) {
            double t = (z - r.z) / r.len;
            if (t >= 0 && t <= 1 && Math.abs(x - r.x) <= r.hw) g += r.h * t * t * 0.4 + r.h * t * 0.6;
        }
        return g;
    }
    private boolean isRamp(double x, double z) {
        for (Ramp r : ramps) if (z >= r.z && z <= r.z + r.len && Math.abs(x - r.x) <= r.hw) return true;
        return false;
    }

    @Override protected void buildMap(U.BlockQueue.Builder b) {
        boolean dust = map == 1;
        Material snow = dust ? Material.WHITE_CONCRETE_POWDER : Material.SNOW_BLOCK;
        // rampy každých ~30 bloků, pokaždé jinde
        for (double z = 40; z < L - 30; z += 26 + rnd.nextInt(14)) {
            double x = -8 + rnd.nextInt(17);
            ramps.add(new Ramp(x, z, 7 + rnd.nextInt(3), 2.4 + rnd.nextDouble() * 1.4, 2.5 + rnd.nextInt(2)));
            if (rnd.nextInt(3) == 0) { double x2 = x > 0 ? x - 10 : x + 10; ramps.add(new Ramp(x2, z + 6, 6, 2 + rnd.nextDouble(), 2)); }
        }
        // překážky: stromy a kameny, ne na rampách a ne těsně za nimi (dopad)
        for (int i = 0; i < 95; i++) {
            double x = -HW + 1.5 + rnd.nextDouble() * (HW * 2 - 3), z = 25 + rnd.nextDouble() * (L - 40);
            boolean bad = false;
            for (Ramp r : ramps) if (Math.abs(x - r.x) < r.hw + 2.5 && z > r.z - 4 && z < r.z + r.len + 16) { bad = true; break; }
            for (Obst o : obst) if (Math.hypot(o.x - x, o.z - z) < 4) { bad = true; break; }
            if (bad) continue;
            boolean tree = rnd.nextInt(3) != 0;
            obst.add(new Obst(x, z, tree ? 0.75 : 0.9, ground(x, z) + (tree ? 6 : 1.6)));
        }
        // povrch
        for (int x = -HW - 3; x <= HW + 3; x++) for (int z = -6; z <= L + 14; z++) {
            double g = ground(x + 0.5, z + 0.5);
            int gy = (int) Math.floor(g);
            boolean ramp = isRamp(x + 0.5, z + 0.5), edge = Math.abs(x) > HW;
            Material fill = edge ? (dust ? Material.RED_SANDSTONE : Material.PACKED_ICE) : ramp ? Material.BLUE_ICE : snow;
            for (int y = gy - 3; y < gy; y++) b.set(ox + x, oy + y, oz + z, y == gy - 3 ? Material.RED_TERRACOTTA : fill);
            int layers = (int) Math.round((g - gy) * 8);
            if (layers >= 8) b.set(ox + x, oy + gy, oz + z, fill);
            else if (layers > 0 && !edge) {
                Snow sd = (Snow) Material.SNOW.createBlockData(); sd.setLayers(layers);
                b.set(ox + x, oy + gy, oz + z, sd);
            }
            if (edge && Math.abs(x) == HW + 3 && z % 2 == 0) for (int y = gy; y < gy + 2; y++) b.set(ox + x, oy + y, oz + z, Material.SPRUCE_FENCE);
        }
        // stromy a kameny
        for (Obst o : obst) {
            int x = (int) Math.floor(o.x), z = (int) Math.floor(o.z), gy = (int) Math.floor(ground(o.x, o.z));
            if (o.top - ground(o.x, o.z) > 3) {
                for (int y = 0; y < 5; y++) b.set(ox + x, oy + gy + y, oz + z, Material.SPRUCE_LOG);
                for (int y = 2; y <= 6; y++) { int r = y >= 5 ? 1 : 2; for (int a = -r; a <= r; a++) for (int c = -r; c <= r; c++) if ((a != 0 || c != 0 || y > 4) && Math.abs(a) + Math.abs(c) <= r + 1) b.set(ox + x + a, oy + gy + y, oz + z + c, dust ? Material.CRIMSON_HYPHAE : Material.SPRUCE_LEAVES); }
            } else { b.set(ox + x, oy + gy, oz + z, Material.COBBLESTONE); b.set(ox + x, oy + gy + 1, oz + z, Material.MOSSY_COBBLESTONE); }
        }
        // start a cíl
        double gs = ground(0, 0), gf = ground(0, L);
        for (int x = -HW; x <= HW; x++) { b.set(ox + x, oy + (int) Math.floor(gs), oz + 2, Material.LIME_CONCRETE); b.set(ox + x, oy + (int) Math.floor(gf), oz + L, x % 2 == 0 ? Material.BLACK_CONCRETE : Material.WHITE_CONCRETE); }
        for (int y = 0; y < 7; y++) { b.set(ox - HW - 1, oy + (int) gf + y, oz + L, Material.RED_CONCRETE); b.set(ox + HW + 1, oy + (int) gf + y, oz + L, Material.RED_CONCRETE); }
        for (int x = -HW - 1; x <= HW + 1; x++) b.set(ox + x, oy + (int) gf + 7, oz + L, Material.RED_CONCRETE);
        artPath = new ArrayList<>(); for (int z = -6; z <= L + 14; z++) artPath.add(new double[]{HW + 3, Math.floor(ground(HW + 3.5, z + 0.5)), z});   // výška svahu pro hory po stranách
        // hvězdy nad rampami (sebereš ve skoku)
        for (Ramp r : ramps) stars.add(new double[]{r.x, ground(r.x, r.z + r.len) + 3.2, r.z + r.len + 5, 0});
    }

    @Override protected int waitY() { return oy + (int) Math.floor(ground(0, 0)) + 25; }   // čekárna nad startem (hráč je v ní, ne nad ní)
    @Override protected int voidY() { return oy + (int) base(L) - 30; }
    @Override protected int timeLimit() { return 240; }
    @Override public boolean canExitVehicle(Player p) { return state != State.RUNNING; }

    // ---------------- hra ----------------
    @Override protected void start() {
        broadcast("&7Lyže si vylepšíš za mince příkazem &e/lyze&7.");
        broadcast("&b&l⛷ LYŽE! &7Jeď dolů, &fA/D &7zatáčíš, &fS &7brzdíš. Ve vzduchu triky: &eW W &7salto vpřed, &eS S &7salto vzad, &eA A&7/&eD D &7vrut, &eMezerník Mezerník &7grab, &eW S &7superman. &cDopadni až po triku!");
        MiniMap mm = new MiniMap(w, ox - HW - 4, oz - 8, ox + HW + 4, oz + L + 14, 1, true, oy + (int) base(L) - 10, oy + 175, () -> new ArrayList<>(alive), v -> {
            List<MiniMap.Mark> m = new ArrayList<>(); for (Ramp r : ramps) m.add(new MiniMap.Mark(ox + r.x, oz + r.z, MapCursor.Type.TARGET_POINT));
            m.add(new MiniMap.Mark(ox, oz + L, MapCursor.Type.TARGET_X)); return m; });
        int i = 0;
        for (Player p : players) {
            S s = new S();
            s.x = (i % 6 - 2.5) * 3.5; s.z = -1 - (i / 6) * 3; s.y = ground(s.x, s.z); s.yaw = 0;
            Location l = loc(s);
            s.st = w.spawn(l, ArmorStand.class, e -> { e.setInvisible(true); e.setSmall(true); e.setGravity(false); e.setInvulnerable(true); e.setPersistent(false); e.setSilent(true); e.setBasePlate(false); });
            spawned.add(s.st);
            p.teleport(l);
            boolean ok = s.st.addPassenger(p);
            if (System.getProperty("ssdebug") != null) pl.getLogger().info("SKI mount " + ok + " " + p.getLocation().toVector() + " -> " + l.toVector());
            s.skiL = ski(l); s.skiR = ski(l);
            p.getInventory().clear();
            p.getInventory().setItemInOffHand(mm.item("&b🗺 Minimapa svahu"));
            s.uSpd = cz.adrrex.squarestar.SkiShop.lvl(p, 0); s.uTurn = cz.adrrex.squarestar.SkiShop.lvl(p, 1); s.uJump = cz.adrrex.squarestar.SkiShop.lvl(p, 2);
            st.put(p, s); i++;
        }
        for (double[] sp : stars) starEnt.add(spawn(new Location(w, ox + sp[0], oy + sp[1], oz + sp[2]), ItemDisplay.class, d -> {
            d.setItemStack(new ItemStack(Material.NETHER_STAR)); d.setBillboard(Display.Billboard.VERTICAL); d.setGlowing(true); d.setBrightness(new Display.Brightness(15, 15)); }));
        go = 60;
        ticker = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1);
    }
    private BlockDisplay ski(Location l) {
        return spawn(l, BlockDisplay.class, d -> { d.setBlock(Material.RED_CONCRETE.createBlockData()); d.setTeleportDuration(1); d.setInterpolationDuration(1); d.setBrightness(new Display.Brightness(15, 15)); });
    }
    private Location loc(S s) { Location l = new Location(w, ox + s.x, oy + s.y, oz + s.z); l.setYaw((float) Math.toDegrees(s.yaw)); return l; }

    @Override protected void onDestroy() { if (ticker != null) ticker.cancel(); }

    private void tick() {
        if (state != State.RUNNING) return;
        ticks++;
        if (go > 0) { go--; if (go % 20 == 0 && go > 0) for (Player p : alive) { U.title(p, "&e" + go / 20, "&7Připrav se…"); U.sound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1f); }
            if (go == 0) for (Player p : alive) { U.title(p, "&a&lJEĎ!", ""); U.sound(p, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.2f); } }
        for (Player p : new ArrayList<>(alive)) { S s = st.get(p); if (s != null && !s.done) ride(p, s);
            if (s != null && System.getProperty("ssdebug") != null && ticks % 40 == 0) pl.getLogger().info("SKI " + p.getName() + " x=" + (int) s.x + " z=" + (int) s.z + " y=" + String.format("%.1f", s.y) + " v=" + String.format("%.2f", s.v) + " air=" + s.air + " crash=" + s.crash + " veh=" + (p.getVehicle() != null) + " pts=" + s.points); }
        if (ticks % 3 == 0) for (int i = 0; i < starEnt.size(); i++) { ItemDisplay d = starEnt.get(i); if (d.isValid()) { d.setInterpolationDelay(0); d.setInterpolationDuration(3); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(ticks * 0.1f), new Vector3f(1.2f, 1.2f, 1.2f), new Quaternionf())); } }
        if (!alive.isEmpty() && alive.stream().allMatch(p -> st.containsKey(p) && st.get(p).done)) finishAll();
    }

    private void ride(Player p, S s) {
        org.bukkit.Input in = p.getCurrentInput();
        boolean f = in.isForward(), bk = in.isBackward(), lf = in.isLeft(), rt = in.isRight(), jp = in.isJump();
        boolean frozen = go > 0;
        if (s.crash > 0) {
            s.crash--; s.v *= 0.85;
            if (s.crash == 0) U.bar(p, "&7Zase jedeš…");
        } else if (!frozen) {
            if (!s.air) {
                double dx = -Math.sin(s.yaw), dz = Math.cos(s.yaw);
                double grade = ground(s.x + dx * 0.6, s.z + dz * 0.6) - ground(s.x - dx * 0.6, s.z - dz * 0.6);
                s.v += -grade * 0.05;
                s.v *= bk ? 0.94 : 0.996;
                if (f) s.v += 0.008 + s.uSpd * 0.002;
                double steer = Math.toRadians(3.6) * (bk ? 1.3 : 1) * (1 + s.uTurn * 0.1);
                if (lf) s.yaw -= steer;
                if (rt) s.yaw += steer;
                if (lf || rt) s.v *= 0.997;
                s.yaw = Math.max(Math.toRadians(-80), Math.min(Math.toRadians(80), s.yaw));
                s.groundT++;
                if (s.groundT > 120 && s.combo > 1) { s.combo = 1; U.bar(p, "&7Kombo skončilo"); }
                if (s.v > 0.5 && ticks % 2 == 0) w.spawnParticle(Particle.SNOWFLAKE, loc(s).add(0, 0.1, 0), 2, 0.3, 0.05, 0.3, 0.01);
            } else tricks(p, s, f, bk, lf, rt, jp);
        }
        s.v = Math.max(0, Math.min(1.35 + s.uSpd * 0.07, s.v));
        double nx = s.x - Math.sin(s.yaw) * s.v, nz = s.z + Math.cos(s.yaw) * s.v;
        if (Math.abs(nx) > HW - 0.6) { nx = Math.signum(nx) * (HW - 0.6); s.v *= 0.85; s.yaw *= 0.7; }
        double gn = ground(nx, nz);
        if (!s.air) {
            double dy = gn - s.y;
            if (dy < s.last - 0.12 && s.last > 0.04) { s.air = true; s.vy = s.last * (1 + s.uJump * 0.12); s.groundT = 0; }   // vylétl z rampy
            else { s.y = gn; s.last = dy; }
        }
        if (s.air) {
            s.vy -= GRAV; s.y += s.vy;
            if (s.y <= gn) { s.y = gn; s.air = false; s.last = 0; land(p, s); }
        }
        s.x = nx; s.z = nz;
        // náraz do překážky
        if (s.ghost > 0) s.ghost--;
        if (s.crash == 0 && s.ghost == 0) for (Obst o : obst) {
            if (Math.abs(o.z - s.z) > 1.6) continue;
            if (Math.hypot(o.x - s.x, o.z - s.z) < o.r + 0.45 && s.y < o.top) { crash(p, s, "&c💥 Narazil jsi!"); s.x += (s.x >= o.x ? 1 : -1) * (o.r + 1.2); s.x = Math.max(-HW + 1, Math.min(HW - 1, s.x)); s.y = ground(s.x, s.z); break; }
        }
        // hvězdy
        for (int i = 0; i < stars.size(); i++) { double[] sp = stars.get(i); if (sp[3] == 0 && Math.abs(sp[0] - s.x) < 1.6 && Math.abs(sp[2] - s.z) < 1.6 && Math.abs(sp[1] - (s.y + 1)) < 1.8) {
            sp[3] = 1; s.points += 150; U.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.6f); U.bar(p, "&e⭐ Hvězda +150"); if (starEnt.get(i).isValid()) starEnt.get(i).remove(); } }
        // pohyb entit
        Location l = loc(s);
        s.st.teleport(l, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        skis(s, l);
        if (s.z >= L) finish(p, s);
        else if (ticks % 5 == 0) U.bar(p, "&b⛷ &f" + (int) Math.round(s.v * 72) + " km/h &8| &e" + s.points + " b &8| &dkombo x" + s.combo + (s.pending > 0 ? " &8| &a+" + s.pending : "") + " &8| &7" + (int) Math.max(0, L - s.z) + " m");
    }

    /** triky: dvojice stisků do 8 ticků */
    private void tricks(Player p, S s, boolean f, boolean bk, boolean lf, boolean rt, boolean jp) {
        char k = 0;
        if (f && !s.pf) k = 'W'; else if (bk && !s.pb) k = 'S'; else if (lf && !s.pl) k = 'A'; else if (rt && !s.pr) k = 'D'; else if (jp && !s.pj) k = 'J';
        s.pf = f; s.pb = bk; s.pl = lf; s.pr = rt; s.pj = jp;
        if (s.trickT > 0) {
            s.trickT--;
            if (s.trickT == 0) { s.pending += pts(s.trick); s.lastTricks += (s.lastTricks.isEmpty() ? "" : " + ") + s.trick; U.sound(p, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f); }
            return;
        }
        if (k == 0) return;
        while (!s.keys.isEmpty() && ticks - s.keys.peekFirst()[1] > 8) s.keys.pollFirst();
        String trick = null;
        if (!s.keys.isEmpty()) {
            char a = (char) s.keys.peekLast()[0];
            String c = "" + a + k;
            trick = switch (c) { case "WW" -> "Salto vpřed"; case "SS" -> "Salto vzad"; case "AA" -> "Vrut 360° vlevo"; case "DD" -> "Vrut 360° vpravo"; case "JJ" -> "Grab"; case "WS", "SW" -> "Superman"; default -> null; };
        }
        if (trick == null) { s.keys.addLast(new long[]{k, ticks}); return; }
        s.keys.clear();
        s.trick = trick; s.trickLen = s.trickT = trick.startsWith("Vrut") ? 12 : trick.equals("Grab") ? 8 : 14;
        s.axis = trick.startsWith("Salto") ? 'x' : trick.startsWith("Vrut") ? 'y' : trick.equals("Superman") ? 'z' : 'g';
        s.dirSign = trick.equals("Salto vzad") || trick.endsWith("vlevo") ? -1 : 1;
        U.title(p, "", "&d&l" + trick + "!");
        w.spawnParticle(Particle.END_ROD, loc(s).add(0, 1, 0), 10, 0.4, 0.4, 0.4, 0.05);
    }
    private int pts(String t) { return switch (t) { case "Superman" -> 400; case "Salto vpřed", "Salto vzad" -> 300; case "Grab" -> 150; default -> 200; }; }

    private void land(Player p, S s) {
        if (s.trickT > 0) { crash(p, s, "&c💥 Dopad uprostřed triku!"); return; }
        if (s.pending > 0) {
            int got = s.pending * s.combo;
            s.points += got;
            U.title(p, "&a+" + got, "&f" + s.lastTricks + " &dx" + s.combo);
            U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.5f);
            s.combo = Math.min(5, s.combo + 1);
        }
        s.pending = 0; s.lastTricks = ""; s.groundT = 0;
        w.spawnParticle(Particle.SNOWFLAKE, loc(s), 14, 0.6, 0.1, 0.6, 0.05);
    }
    private void crash(Player p, S s, String msg) {
        s.crash = 30; s.ghost = 60; s.v = 0; s.pending = 0; s.lastTricks = ""; s.trickT = 0; s.combo = 1; s.air = false; s.y = ground(s.x, s.z);
        U.title(p, msg, "&7Přišel jsi o rozjeté body");
        U.sound(p, Sound.ENTITY_PLAYER_HURT, 0.8f);
        w.spawnParticle(Particle.SNOWFLAKE, loc(s).add(0, 0.5, 0), 30, 0.6, 0.5, 0.6, 0.1);
    }

    /** lyže pod hráčem: při triku se točí / převrací */
    private void skis(S s, Location l) {
        float t = s.trickT > 0 ? 1f - (float) s.trickT / s.trickLen : 0f, ang = (float) (Math.PI * 2 * t) * s.dirSign;
        Quaternionf q = new Quaternionf().rotateY((float) -s.yaw);
        if (s.trickT > 0) switch (s.axis) { case 'x' -> q.rotateX(ang); case 'y' -> q.rotateY(ang); case 'z' -> q.rotateZ(ang); default -> {} }
        boolean grab = s.trickT > 0 && s.axis == 'g';
        Location b = l.clone(); b.setYaw(0); b.setPitch(0);
        for (int side = -1; side <= 1; side += 2) {
            BlockDisplay d = side < 0 ? s.skiL : s.skiR;
            if (d == null || !d.isValid()) continue;
            float off = grab ? side * 0.05f : side * 0.18f;
            Quaternionf qq = new Quaternionf(q); if (grab) qq.rotateY(side * 0.5f);
            d.teleport(b);
            d.setInterpolationDelay(0);
            Vector3f tr = new Vector3f(off - 0.06f, 0.02f, -0.85f); qq.transform(tr);
            d.setTransformation(new Transformation(tr, qq, new Vector3f(0.12f, 0.05f, 1.7f), new Quaternionf()));
        }
    }

    private int finishedCount;
    private void finish(Player p, S s) {
        s.done = true; s.finishT = ticks; finishedCount++;
        int bonus = Math.max(0, 2400 - (ticks - 60) / 20 * 12) + (finishedCount == 1 ? 500 : finishedCount == 2 ? 250 : 0);
        s.points += bonus;
        broadcast("&b⛷ &f" + p.getName() + " &7dojel do cíle &8(" + fmt((ticks - 60) / 20) + ") &7– &e" + s.points + " bodů &8(čas +" + bonus + ")");
        U.title(p, "&a&lCÍL!", "&e" + s.points + " bodů");
        U.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        s.v = 0;
    }
    private void finishAll() {
        Player best = null; int bp = -1;
        for (Player p : alive) { S s = st.get(p); if (s != null && s.points > bp) { bp = s.points; best = p; } }
        if (best != null) broadcast("&6&l🏆 " + best.getName() + " &6vyhrává s &e" + bp + " body&6!");
        end(best == null ? List.of() : List.of(best));
    }
    @Override protected void timeUp() { finishAll(); }
    @Override public void onVoid(Player p) { S s = st.get(p); if (s != null) { s.y = ground(s.x, s.z); s.air = false; crash(p, s, "&c💥 Spadl jsi"); } }
    @Override protected void checkWin() { if (state == State.RUNNING && alive.isEmpty()) end(List.of()); }
    @Override protected void onLeave(Player p) { S s = st.remove(p); if (s != null) { if (s.skiL != null) s.skiL.remove(); if (s.skiR != null) s.skiR.remove(); if (s.st != null) s.st.remove(); } }
    @Override protected String status(Player p) { S s = st.get(p); return "&7Body: &e" + (s == null ? 0 : s.points) + " &8| &7Čas: &e" + fmt(time); }
}
