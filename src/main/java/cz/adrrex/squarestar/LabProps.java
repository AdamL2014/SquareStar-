package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Laboratoř (Minecraft Dungeons styl): vlastní modely vybavení (počítače, židle, serverové skříně, stoly s baňkami, teslovy cívky),
 * diamantová koule v kapsli s tekutinou a bublinkami, obří posuvné dveře (pára, jiskry, zvuk), kontrola s detektorem a sekuriťák.
 */
public class LabProps {
    static final Map<String, float[]> PROPS = new HashMap<>();   // id -> {měřítko modelu, střed x, y, z (v blocích při velikosti 1)}
    static {
        PROPS.put("pc", new float[]{1.0272f, 0.1875f, 0.7906f, -0.0063f});
        PROPS.put("chair", new float[]{1.0000f, 0.0000f, 0.7812f, 0.0000f});
        PROPS.put("rack", new float[]{1.2085f, -0.0063f, 1.1875f, -0.0250f});
        PROPS.put("bench", new float[]{1.0000f, 0.0000f, 0.6813f, -0.0187f});
        PROPS.put("coil", new float[]{1.0574f, 0.0000f, 1.0938f, 0.0250f});
        PROPS.put("capsule", new float[]{1.3898f, 0.0875f, 1.4375f, 0.0000f});
        PROPS.put("sphere", new float[]{1.0000f, 0.0000f, 0.0000f, 0.0000f});
        PROPS.put("fluid", new float[]{1.0000f, 0.0000f, 1.1875f, 0.0000f});
        PROPS.put("detector", new float[]{1.0000f, 0.0000f, 0.7812f, 0.0000f});
        PROPS.put("doorl", new float[]{1.0000f, 0.7500f, 0.9688f, 0.0625f});
        PROPS.put("doorr", new float[]{1.0000f, 0.7500f, 0.9688f, 0.0625f});
        PROPS.put("globe", new float[]{1.0000f, -0.0437f, 0.6843f, 0.0000f});
        PROPS.put("shelf", new float[]{1.0000f, 0.0000f, 1.0149f, 0.1875f});
        PROPS.put("bookstack", new float[]{1.0000f, 0.0149f, 0.2795f, 0.0000f});
        PROPS.put("openbook", new float[]{1.0000f, 0.0000f, 0.0672f, 0.0000f});
        PROPS.put("microscope", new float[]{1.0000f, 0.0000f, 0.6562f, 0.0000f});
        PROPS.put("clipboard", new float[]{1.0000f, 0.0000f, 0.0500f, -0.0406f});
    }
    private final SquareStar pl;
    private final List<Entity> spawned = new ArrayList<>();
    private ItemDisplay sphere, doorL, doorR, globe;
    private org.bukkit.scheduler.BukkitTask task;
    private double open; private boolean wasOpen;
    private final Map<UUID, Double> lastZ = new HashMap<>();
    private int t;
    static final String TAG = "ss_labprop";

    public LabProps(SquareStar pl) { this.pl = pl; }

    private static int Y() { return Lobby.Y; }
    private static int CX() { return Lobby.LBX; }
    private static int CZ() { return Lobby.LBZ; }
    private static int HZ() { return Lobby.LBZ + 2; }
    private static int DOORZ() { return Lobby.LBZ - 30; }
    private static int DETZ() { return Lobby.LBZ - 24; }

    /** postaví vybavení (volá se z labDeco) */
    public void build() {
        World w = pl.mars; if (w == null) return;
        for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        spawned.clear(); if (task != null) task.cancel();
        int cx = CX(), hz = HZ(), y = Y();
        // koule v kapsli uprostřed sálu
        float K = 3.5f; Location cap = new Location(w, cx + 0.5, y + 1, hz + 0.5);
        prop("capsule", cap, 0, K, K, K, 14);
        prop("fluid", cap, 0, K, K, K, 15);
        sphere = prop("sphere", cap.clone().add(0, 19 * K / 16f, 0), 0, K, K, K, 15);
        // pracovní stanice: stůl s počítačem + židle (otočené ke středu)
        int[][] desks = {{-9, 7}, {9, 7}, {-4, 10}, {4, 10}};
        for (int[] d : desks) { double fx = -d[0], fz = -d[1], len = Math.hypot(fx, fz); fx /= len; fz /= len;
            float yaw = (float) Math.toDegrees(Math.atan2(-fx, fz));
            Location at = new Location(w, cx + d[0] + 0.5, y + 1, hz + d[1] + 0.5);
            prop("pc", at, yaw, 1.6f, 1.6f, 1.6f, 0);
            prop("chair", at.clone().add(fx * 1.4, 0, fz * 1.4), yaw + 180, 1.35f, 1.35f, 1.35f, 0);
            int i = java.util.Arrays.asList(desks).indexOf(d);   // věci na stole (deska je ve výšce 1,2 bloku)
            local(i < 2 ? "openbook" : "clipboard", at, yaw, 1.0, 1.2, 0.05, 1.0f);
            if (i == 0 || i == 3) local("bookstack", at, yaw, -1.05, 1.2, 0.15, 0.9f); }
        // knihovny u vstupu do sálu
        prop("shelf", new Location(w, cx - 3.5 + 0.5, y + 1, hz - 9.6), 0, 1.3f, 1.3f, 1.3f, 0);
        prop("shelf", new Location(w, cx + 3.5 + 0.5, y + 1, hz - 9.6), 0, 1.3f, 1.3f, 1.3f, 0);
        // točící se globus
        globe = prop("globe", new Location(w, cx + 5.5, y + 1, hz - 5.5), 0, 1.3f, 1.3f, 1.3f, 0);
        // serverové skříně podél stěny, stoly s baňkami, teslovy cívky
        for (int k = -2; k <= 2; k++) prop("rack", new Location(w, cx - 12.5, y + 1, hz + k * 1.6 + 0.5), 90, 1.15f, 1.15f, 1.15f, 0);
        prop("bench", new Location(w, cx + 11.5, y + 1, hz - 2.5), -90, 1.6f, 1.6f, 1.6f, 0);
        prop("bench", new Location(w, cx + 11.5, y + 1, hz + 3.5), -90, 1.6f, 1.6f, 1.6f, 0);
        local("microscope", new Location(w, cx + 11.5, y + 1, hz - 2.5), -90, -1.15, 1.2, 0, 1.0f);
        local("bookstack", new Location(w, cx + 11.5, y + 1, hz + 3.5), -90, -1.2, 1.2, 0, 0.9f);
        prop("coil", new Location(w, cx - 7 + 0.5, y + 1, hz - 9 + 0.5), 0, 1.7f, 1.7f, 1.7f, 0);
        prop("coil", new Location(w, cx + 7 + 0.5, y + 1, hz - 9 + 0.5), 0, 1.7f, 1.7f, 1.7f, 0);
        // vstup: obří dveře (2 křídla, každé 2,5 x 5 bloků) + detektor kovů + sekuriťák
        double dz = DOORZ() + 0.5;
        doorL = prop("doorl", new Location(w, cx + 0.5 - 1.25, y + 1, dz), 180, 2.5f / 1.5f, 5f / 1.9375f, 0.8f, 0);
        doorR = prop("doorr", new Location(w, cx + 0.5 + 1.25, y + 1, dz), 180, 2.5f / 1.5f, 5f / 1.9375f, 0.8f, 0);
        prop("detector", new Location(w, cx + 0.5, y + 1, DETZ() + 0.5), 180, 2.9f, 3.0f, 2.0f, 0);
        setBarrier(true);
        w.getNearbyEntities(new Location(w, cx + 2.2, y + 1, DETZ() + 3.5), 3, 3, 3, e -> e.getScoreboardTags().contains("ss_guard2")).forEach(Entity::remove);
        Mannequin g = w.spawn(new Location(w, cx + 0.5 + 1.6, y + 1, DETZ() + 3.5, 180, 0), Mannequin.class, m -> {
            m.setAI(false); m.setInvulnerable(true); m.setPersistent(false); m.setGravity(false); m.setSilent(true);
            m.addScoreboardTag(TAG); m.addScoreboardTag("ss_guard2"); m.addScoreboardTag("ss_skin:guard");
            m.customName(U.c("&9&lSECURITY")); m.setCustomNameVisible(true); });
        spawned.add(g);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (g.isValid() && cz.adrrex.squarestar.survival.MobSkins.INSTANCE != null) cz.adrrex.squarestar.survival.MobSkins.INSTANCE.attach(g); }, 60);
        task = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 2, 1);
    }

    private ItemDisplay prop(String id, Location base, float yaw, float kx, float ky, float kz, int bright) {
        float[] P = PROPS.get(id); if (P == null) return null;
        double yr = Math.toRadians(-yaw);
        double ox = P[1] * kx, oy = P[2] * ky, oz = P[3] * kz;
        double rx = ox * Math.cos(yr) + oz * Math.sin(yr), rz = -ox * Math.sin(yr) + oz * Math.cos(yr);
        Location at = base.clone().add(rx, oy, rz); at.setYaw(0); at.setPitch(0);
        ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "prop_" + id)); it.setItemMeta(m);
        ItemDisplay d = base.getWorld().spawn(at, ItemDisplay.class, e -> { e.setItemStack(it); e.setPersistent(false); e.addScoreboardTag(TAG); e.addScoreboardTag("ss_deco");
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setViewRange(1.0f); e.setTeleportDuration(2); e.setInterpolationDuration(3);
            if (bright > 0) e.setBrightness(new Display.Brightness(bright, 15));
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) yr), new Vector3f(P[0] * kx, P[0] * ky, P[0] * kz), new Quaternionf())); });
        spawned.add(d); return d;
    }

    /** věc posunutá v místních souřadnicích jiné věci (lx doprava, ly nahoru, lz dozadu) */
    private ItemDisplay local(String id, Location base, float yaw, double lx, double ly, double lz, float k) {
        double yr = Math.toRadians(-yaw);
        double rx = lx * Math.cos(yr) + lz * Math.sin(yr), rz = -lx * Math.sin(yr) + lz * Math.cos(yr);
        return prop(id, base.clone().add(rx, ly, rz), yaw, k, k, k, 0);
    }

    private void setBarrier(boolean on) {
        World w = pl.mars; int cx = CX(), y = Y(), z = DOORZ();
        for (int x = -2; x <= 2; x++) for (int yy = 1; yy <= 5; yy++) { var b = w.getBlockAt(cx + x, y + yy, z);
            if (on && b.getType().isAir()) b.setType(Material.BARRIER, false); else if (!on && b.getType() == Material.BARRIER) b.setType(Material.AIR, false); }
    }

    private void tick() {
        World w = pl.mars; if (w == null) return; t++;
        int cx = CX(), y = Y(); double dz = DOORZ() + 0.5;
        Location dc = new Location(w, cx + 0.5, y + 2.5, dz);
        // dveře: otevřou se, když je někdo blízko
        boolean near = false; for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(dc) < 30) { near = true; break; }
        double target = near ? 1 : 0, prev = open;
        open += Math.max(-0.05, Math.min(0.05, target - open));
        if (near && !wasOpen) {   // začíná otevírání: zámek, pára, jiskry, hydraulika
            w.playSound(dc, Sound.BLOCK_NOTE_BLOCK_BIT, 0.8f, 1.8f);
            w.playSound(dc, Sound.BLOCK_PISTON_EXTEND, 0.9f, 0.6f);
            w.playSound(dc, Sound.BLOCK_FIRE_EXTINGUISH, 0.8f, 0.7f);
            w.spawnParticle(Particle.ELECTRIC_SPARK, dc.clone().add(0, 0.5, -0.3), 40, 0.15, 2.2, 0.15, 0.25);
            w.spawnParticle(Particle.LAVA, dc.clone().add(0, 2.2, -0.3), 6, 0.2, 0.2, 0.2, 0);
        }
        if (!near && wasOpen) { w.playSound(dc, Sound.BLOCK_PISTON_CONTRACT, 0.9f, 0.6f); w.playSound(dc, Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 0.9f); }
        wasOpen = near;
        if (open > 0.02 && open < 0.98) {   // pára ze spár během pohybu
            for (int s : new int[]{-1, 1}) {
                w.spawnParticle(Particle.CLOUD, dc.clone().add(s * open * 2.4, -2.1, -0.6), 3, 0.15, 0.05, 0.2, 0.02);
                w.spawnParticle(Particle.WHITE_SMOKE, dc.clone().add(s * open * 2.4, 2.4, -0.6), 2, 0.1, 0.05, 0.2, 0.01); }
            if (t % 3 == 0) w.spawnParticle(Particle.ELECTRIC_SPARK, dc.clone().add((Math.random() - 0.5) * 5 * open, (Math.random() - 0.5) * 4, -0.4), 4, 0.05, 0.05, 0.05, 0.2);
        }
        if (prev != open || t % 20 == 0 || t == 1) {
            double e = open * open * (3 - 2 * open); float[] P = PROPS.get("doorl");
            double cy = y + 1 + P[2] * (5f / 1.9375f), cz = dz - P[3] * 0.8f;   // střed křídla (model otočený o 180°)
            if (doorL != null && doorL.isValid()) doorL.teleport(new Location(w, cx + 0.5 - 1.25 - e * 2.45, cy, cz));
            if (doorR != null && doorR.isValid()) doorR.teleport(new Location(w, cx + 0.5 + 1.25 + e * 2.45, cy, cz));
            setBarrier(open < 0.6);
        }
        // koule v kapsli: točí se a vznáší, bublinky stoupají
        if (sphere != null && sphere.isValid() && t % 2 == 0) {
            var tr = sphere.getTransformation(); sphere.setInterpolationDelay(0);
            sphere.setTransformation(new Transformation(new Vector3f(0, (float) Math.sin(t * 0.03) * 0.35f, 0), new Quaternionf().rotateY(t * 0.02f), tr.getScale(), new Quaternionf()));
        }
        if (globe != null && globe.isValid() && t % 2 == 0) { var tr = globe.getTransformation(); globe.setInterpolationDelay(0);
            globe.setTransformation(new Transformation(tr.getTranslation(), new Quaternionf().rotateY(t * 0.015f), tr.getScale(), new Quaternionf())); }
        Location cap = new Location(w, cx + 0.5, y + 1, HZ() + 0.5);
        if (t % 3 == 0) for (int i = 0; i < 3; i++)
            w.spawnParticle(Particle.DUST, cap.clone().add((Math.random() - 0.5) * 3.6, 0.6 + Math.random() * 7.5, (Math.random() - 0.5) * 3.6), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(0xCFF6FF), 0.7f));
        if (t % 40 == 0) w.playSound(cap, Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.5f, 1.2f);
        // teslovy cívky: jiskry + praskání
        if (t % 15 == 0) for (int sx : new int[]{-7, 7}) { Location c = new Location(w, cx + sx + 0.5, y + 1 + 2.25, HZ() - 9 + 0.5);
            w.spawnParticle(Particle.ELECTRIC_SPARK, c, 12, 0.5, 0.3, 0.5, 0.15); if (Math.random() < 0.4) w.playSound(c, Sound.BLOCK_FIRE_EXTINGUISH, 0.25f, 2f); }
        // serverové skříně: tiché bzučení
        if (t % 80 == 0) w.playSound(new Location(w, cx - 12.5, y + 2, HZ() + 0.5), Sound.BLOCK_BEACON_AMBIENT, 0.3f, 1.6f);
        // detektor kovů: laserové paprsky + pípnutí při průchodu
        double detz = DETZ() + 0.5;
        if (t % 4 == 0) for (double h : new double[]{0.9, 2.0, 3.1}) for (double x = -1.3; x <= 1.3; x += 0.25)
            w.spawnParticle(Particle.DUST, new Location(w, cx + 0.5 + x, y + 1 + h, detz), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(0xFF2020), 0.5f));
        for (Player p : w.getPlayers()) { if (Math.abs(p.getLocation().getX() - (cx + 0.5)) > 2.5) { lastZ.remove(p.getUniqueId()); continue; }
            Double lz = lastZ.put(p.getUniqueId(), p.getLocation().getZ());
            if (lz != null && (lz - detz) * (p.getLocation().getZ() - detz) < 0 && Math.abs(p.getLocation().getY() - (y + 1)) < 3) {
                p.playSound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 2f);
                p.sendActionBar(U.c("&9[SECURITY] &aKontrola OK, můžete projít.")); if (System.getProperty("ssdebug") != null) pl.getLogger().info("LABDBG detektor " + p.getName());
                w.spawnParticle(Particle.HAPPY_VILLAGER, new Location(w, cx + 0.5, y + 4.2, detz), 6, 0.6, 0.1, 0.1, 0); } }
    }
}
