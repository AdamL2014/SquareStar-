package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Bossové s opravdovou kostrou: skutečný mob je neviditelný (řeší pohyb, zásahy a životy) a nese díly vlastního 3D modelu.
 * Kosti, klouby i animace jsou v kostry.txt (dělá je tools/npc3d/bossove.py), takže náhled i hra počítají úplně stejně.
 */
public final class Kostra implements Listener {
    static Kostra I; static final String TAG = "ss_kostra";
    private static final class Kost { String name; int parent = -1; Vector3f pv; String item; }
    private static final class Anim { int n; boolean loop; final Map<String, float[][]> k = new HashMap<>(); }
    private static final class Druh { final List<Kost> b = new ArrayList<>(); final Map<String, Anim> a = new HashMap<>(); }
    private static final class Telo { String mob; Druh s; Mob m; Location at; ItemDisplay[] d; float scale, yaw, walk, amp, look, tilt; double x, z; Anim act; int from, dead = -1, red; float spin, turn; boolean tint; long age; }
    private final SquareStar pl; private final Map<String, Druh> druhy = new HashMap<>(); private final Map<UUID, Telo> live = new HashMap<>(); private final List<Telo> still = new ArrayList<>();
    /** jak daleko (v blocích při měřítku 1) postava dojde za jeden cyklus chůze */
    private static final Map<String, Float> KROK = Map.of("kral", 1.9f, "ledovak", 1.7f, "skret", 1.1f, "obr", 2f, "strazce", 2f);

    Kostra(SquareStar pl) {
        I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(Objects.requireNonNull(pl.getResource("kostry.txt")), StandardCharsets.UTF_8))) {
            Anim a = null; for (String l; (l = r.readLine()) != null; ) { String[] q = l.split(" "); switch (q[0]) {
                case "B" -> { Druh s = druhy.computeIfAbsent(q[1], x -> new Druh()); Kost b = new Kost(); b.name = q[2]; for (int i = 0; i < s.b.size(); i++) if (s.b.get(i).name.equals(q[3])) b.parent = i; b.pv = new Vector3f(Float.parseFloat(q[4]), Float.parseFloat(q[5]), Float.parseFloat(q[6])); if (q.length > 7) b.item = q[7]; s.b.add(b); }
                case "A" -> { a = new Anim(); a.n = Integer.parseInt(q[3]); a.loop = q[4].equals("1"); druhy.get(q[1]).a.put(q[2], a); }
                case "K" -> { float[][] k = new float[q.length - 2][]; for (int i = 2; i < q.length; i++) { String[] v = q[i].split(","); k[i - 2] = new float[]{Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2]), Float.parseFloat(v[3])}; } if (a != null) a.k.put(q[1], k); }
                default -> { } } }
        } catch (Exception e) { pl.getLogger().warning("kostry.txt: " + e); }
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20, 1);
    }
    static ItemStack model(String part, boolean red) {
        ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "b_" + part.toLowerCase(Locale.ROOT))); if (red) { var c = m.getCustomModelDataComponent(); c.setColors(List.of(Color.fromRGB(0xFF7070))); m.setCustomModelDataComponent(c); } it.setItemMeta(m); return it;
    }
    /** jeden samostatný díl (bomba v ruce, rampouch, balvan) */
    static ItemDisplay prop(Location l, String part, float scale, int lerp) {
        l = l.clone(); l.setYaw(0); l.setPitch(0); return l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_kostradil"); d.setItemStack(model(part, false)); d.setTeleportDuration(lerp); d.setInterpolationDuration(lerp); d.setViewRange(3); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf())); });
    }
    private void parts(Telo t, Location l, float shadow) {
        t.d = new ItemDisplay[t.s.b.size()]; for (int i = 0; i < t.d.length; i++) { t.d[i] = prop(l, t.mob + "_" + t.s.b.get(i).name, .01f, 3); if (t.s.b.get(i).item != null) t.d[i].setItemStack(SvArms.prop(t.s.b.get(i).item)); t.d[i].setShadowRadius(i == 0 ? shadow : 0); }
    }
    /** obleče moba do modelu */
    static void dress(Mob m, String mob, float scale) {
        if (I == null || !I.druhy.containsKey(mob) || I.live.containsKey(m.getUniqueId())) return; Telo t = new Telo(); t.mob = mob; t.s = I.druhy.get(mob); t.m = m; t.scale = scale; t.x = m.getX(); t.z = m.getZ(); t.yaw = m.getYaw();
        m.addScoreboardTag(TAG); if (m.getWorld().getPlayers().stream().noneMatch(Ranks::bedrock)) m.setInvisible(true); if (m.getEquipment() != null) m.getEquipment().clear();
        I.parts(t, m.getLocation(), scale * .7f); for (ItemDisplay d : t.d) m.addPassenger(d); I.live.put(m.getUniqueId(), t); I.pose(t);
    }
    /** nehybná věc s animací (bomba v chrámu); vrací klíč pro act/gone */
    static Object place(Location l, String mob, float scale) { if (I == null || !I.druhy.containsKey(mob)) return null; Telo t = new Telo(); t.mob = mob; t.s = I.druhy.get(mob); t.at = l.clone(); t.scale = scale; t.yaw = l.getYaw(); I.parts(t, l, 0); I.still.add(t); I.pose(t); return t; }
    static boolean stands(Object o) { return o instanceof Telo t && t.d != null && t.d[0].isValid(); }
    static void gone(Object o) { if (o instanceof Telo t) { I.still.remove(t); drop(t); } }
    static void act(Object o, String anim) { if (o instanceof Telo t) start(t, anim, 0); }
    static void act(Entity m, String anim) { act(m, anim, 0); }
    static void act(Entity m, String anim, int skip) { Telo t = I == null ? null : I.live.get(m.getUniqueId()); if (t != null) start(t, anim, skip); }
    /** točení celého těla (stupně za tick) */
    static void spin(Entity m, float v) { Telo t = I == null ? null : I.live.get(m.getUniqueId()); if (t != null) { t.spin = v; if (v == 0) t.turn = 0; } }
    private static void start(Telo t, String anim, int skip) { Anim a = t.s.a.get(anim); if (a == null || t.dead >= 0) return; t.act = a; t.from = Bukkit.getCurrentTick() - skip; }
    private static void drop(Telo t) { for (ItemDisplay d : t.d) d.remove(); }
    static boolean has(Entity m) { return I != null && I.live.containsKey(m.getUniqueId()); }
    public static void stopAll() { if (I == null) return; for (Telo t : I.live.values()) drop(t); for (Telo t : I.still) drop(t); I.live.clear(); I.still.clear(); }

    private void tick() {
        int now = Bukkit.getCurrentTick(); still.removeIf(t -> !t.d[0].isValid());
        for (Telo t : still) if ((now & 1) == 0 && seen(t.at)) pose(t);
        for (Telo t : new ArrayList<>(live.values())) {
            if (t.dead >= 0) { int q = now - t.dead, n = t.act == null ? 20 : t.act.n; if (q > n + 8) { crumble(t); live.values().remove(t); drop(t); } else if (q <= n + 2) pose(t); continue; }
            if (!t.m.isValid()) { if (t.m.isDead()) continue; live.remove(t.m.getUniqueId()); drop(t); continue; }
            t.turn = (t.turn + t.spin) % 360; if (t.red > 0 && --t.red == 0) paint(t, false);
            double go = Math.hypot(t.m.getX() - t.x, t.m.getZ() - t.z); if (go > 3) go = 0; t.x = t.m.getX(); t.z = t.m.getZ(); t.walk += (float) (go / (KROK.getOrDefault(t.mob, 1.8f) * t.scale)); t.amp += ((go > .02 ? 1 : 0) - t.amp) * .18f;
            float by = t.m.getBodyYaw(), dy = wrap(by - t.yaw); t.yaw += dy * .45f; t.look += (Math.max(-60, Math.min(60, wrap(t.m.getYaw() - t.yaw))) - t.look) * .3f; t.tilt += (Math.max(-35, Math.min(35, t.m.getPitch())) - t.tilt) * .3f;
            if (seen(t.m.getLocation())) pose(t);
        }
    }
    private static boolean seen(Location l) { for (Player p : l.getWorld().getPlayers()) if (p.getLocation().distanceSquared(l) < 72 * 72) return true; return false; }
    private static float wrap(float a) { a %= 360; return a > 180 ? a - 360 : a < -180 ? a + 360 : a; }
    private static void paint(Telo t, boolean red) { if (t.tint == red) return; t.tint = red; for (int i = 0; i < t.d.length; i++) if (t.s.b.get(i).item == null) t.d[i].setItemStack(model(t.mob + "_" + t.s.b.get(i).name, red)); }

    private static Vector3f at(Anim a, String b, float t) {
        float[][] k = a == null ? null : a.k.get(b); if (k == null) return null; if (t <= k[0][0]) return new Vector3f(k[0][1], k[0][2], k[0][3]);
        for (int i = 1; i < k.length; i++) if (t <= k[i][0]) { float q = (t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]); q = .5f - .5f * (float) Math.cos(Math.PI * q); return new Vector3f(k[i - 1][1], k[i - 1][2], k[i - 1][3]).lerp(new Vector3f(k[i][1], k[i][2], k[i][3]), q); }
        float[] e = k[k.length - 1]; return new Vector3f(e[1], e[2], e[3]);
    }
    /** klid + chůze podle rychlosti + přes ně útok (na začátku a na konci se plynule prolne) */
    private static Vector3f mix(Telo t, String b, int now) {
        Anim c = t.s.a.get("klid"), w = t.s.a.get("chuze"); Vector3f r = at(c, b, c == null ? 0 : now % c.n); if (r == null) r = new Vector3f();
        if (w != null && t.amp > .01f) { Vector3f q = at(w, b, (t.walk % 1) * w.n); r.lerp(q == null ? new Vector3f() : q, t.amp); }
        if (t.act != null) { int q = now - t.from; if (q > t.act.n && t.dead < 0 && !t.act.loop) t.act = null; else { Vector3f v = at(t.act, b, t.act.loop ? q % t.act.n : q); float u = Math.min(1, q / 4f); if (t.dead < 0 && !t.act.loop) u = Math.min(u, (t.act.n - q) / 4f); if (v != null) r.lerp(v, Math.max(0, u)); else if (t.dead >= 0) r.mul(1 - u); } }
        return r;
    }
    private void pose(Telo t) {
        int now = Bukkit.getCurrentTick(), n = t.s.b.size(); Quaternionf[] R = new Quaternionf[n]; Vector3f[] P = new Vector3f[n]; Location a = t.at != null ? t.at : t.m.getLocation(); float rad = (float) Math.PI / 180, s = t.scale; Quaternionf body = new Quaternionf().rotateY((180 - t.yaw - t.turn) * rad);
        for (int i = 0; i < n; i++) {
            Kost b = t.s.b.get(i); Vector3f r = mix(t, b.name, now).mul(rad), p = mix(t, b.name + "+", now); Quaternionf q = new Quaternionf(); if (b.name.equals("hlava") && t.dead < 0) q.rotateY(-t.look * rad).rotateX(-t.tilt * rad); q.rotateX(r.x).rotateY(r.y).rotateZ(r.z);
            if (b.parent < 0) { R[i] = q; P[i] = new Vector3f(b.pv).add(p); } else { Vector3f v = new Vector3f(b.pv).add(p).sub(t.s.b.get(b.parent).pv); R[b.parent].transform(v); P[i] = v.add(P[b.parent]); R[i] = new Quaternionf(R[b.parent]).mul(q); }
            ItemDisplay d = t.d[i]; if (!d.isValid()) continue; Location dl = d.getLocation(); Quaternionf turn = new Quaternionf(R[i]); Vector3f c = new Vector3f(P[i]); if (b.item != null) { turn.rotateX(-(float) Math.PI / 2).rotateY((float) Math.PI / 2); c.add(turn.transform(new Vector3f(0, 13, 0))); }   // zbraň: úchop v dlani, čepel dopředu
            Vector3f o = body.transform(c.mul(s / 32)).add((float) (a.getX() - dl.getX()), (float) (a.getY() - dl.getY()), (float) (a.getZ() - dl.getZ()));
            Quaternionf f = new Quaternionf(body).mul(turn).rotateY((float) Math.PI); Transformation was = d.getTransformation(); if (was.getTranslation().distanceSquared(o) < 2e-5f && Math.abs(was.getLeftRotation().dot(f)) > .99997f && Math.abs(was.getScale().x - s) < .001f) continue;
            d.setInterpolationDelay(0); d.setInterpolationDuration(t.at != null ? 3 : 2); d.setTransformation(new Transformation(o, f, new Vector3f(s), new Quaternionf()));
        }
    }
    private void crumble(Telo t) {
        Material m = switch (t.mob) { case "kral", "ledovak" -> Material.PACKED_ICE; case "strazce", "kamenak" -> Material.MOSSY_COBBLESTONE; case "skret", "obr", "ozareny" -> Material.SLIME_BLOCK; case "krystalak" -> Material.AMETHYST_BLOCK; case "stroj" -> Material.COPPER_BLOCK; case "lesni" -> Material.OAK_LEAVES; case "skritek" -> Material.RED_MUSHROOM_BLOCK; case "mumie" -> Material.SANDSTONE; case "duch", "posadka" -> Material.WHITE_WOOL; case "hvezdar" -> Material.BLUE_WOOL; case "samuraj", "gladiator" -> Material.RED_WOOL; case "potapec" -> Material.DRIED_KELP_BLOCK; default -> Material.BROWN_WOOL; }; World w = t.at.getWorld(); for (ItemDisplay d : t.d) { Vector3f o = d.getTransformation().getTranslation(); w.spawnParticle(Particle.BLOCK, d.getLocation().add(o.x, o.y, o.z), (int) (9 * t.scale), .25 * t.scale, .25 * t.scale, .25 * t.scale, 0, m.createBlockData()); }
        w.playSound(t.at, m == Material.SLIME_BLOCK ? Sound.ENTITY_SLIME_DEATH : m.createBlockData().getSoundGroup().getBreakSound(), 1.4f, .6f);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { Telo t = live.get(e.getEntity().getUniqueId()); if (t != null && t.dead < 0 && e.getFinalDamage() > 0) { t.red = 6; paint(t, true); } }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void swing(EntityDamageByEntityEvent e) { Telo t = live.get(e.getDamager().getUniqueId()); if (t != null && t.act == null && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) start(t, "sek", 5); }
    @EventHandler(priority = EventPriority.MONITOR) public void death(EntityDeathEvent e) {
        Telo t = live.get(e.getEntity().getUniqueId()); if (t == null || t.dead >= 0) return; t.at = e.getEntity().getLocation(); t.dead = t.from = Bukkit.getCurrentTick(); t.act = t.s.a.get("smrt"); t.red = 0; paint(t, false); Location l = t.at.clone(); l.setYaw(0); l.setPitch(0);
        for (ItemDisplay d : t.d) { Vector3f o = d.getTransformation().getTranslation(); Location dl = d.getLocation(); d.leaveVehicle(); d.setTeleportDuration(0); d.setInterpolationDelay(0); d.setInterpolationDuration(0); d.setTransformation(new Transformation(new Vector3f(o).add((float) (dl.getX() - l.getX()), (float) (dl.getY() - l.getY()), (float) (dl.getZ() - l.getZ())), d.getTransformation().getLeftRotation(), new Vector3f(t.scale), new Quaternionf())); d.teleport(l); }
    }
    @EventHandler public void unload(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { Telo t = live.get(e.getEntity().getUniqueId()); if (t != null && t.dead < 0) { live.remove(e.getEntity().getUniqueId()); drop(t); } }
}
