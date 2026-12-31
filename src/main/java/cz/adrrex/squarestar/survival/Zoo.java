package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Ranks;
import cz.adrrex.squarestar.SquareStar;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.*;

/**
 * Živé animace obyčejných mobů v survivalu (bez modů u hráče): mob v dosahu hráče se zneviditelní
 * a místo něj se hýbou kosti z resource packu (viz Rig). Daleko od hráčů zůstává obyčejný mob.
 * Hráči z Bedrocku modely nevidí – kde jsou poblízku, zůstanou mobi normální.
 */
public final class Zoo implements Listener {
    private static final String TAG = "ss_zoo";
    private static final double NEAR = 30, FAR = 38;
    private final SquareStar pl; private final Map<String, List<Rig.Bone>> rigs;
    private final Map<UUID, Live> live = new LinkedHashMap<>();
    private final Map<String, ItemStack> cache = new HashMap<>();
    private final int max;

    private static final class Live {
        final LivingEntity m; final String sp; final List<Set1> sets = new ArrayList<>(); ItemDisplay hand; String handKey = "";
        final Rig.In in = new Rig.In(); double x, y, z; float yaw, sp2; int last, atk = -99, hurt = -99, death = -1, graze = -9999, airT;
        Live(LivingEntity m, String sp) { this.m = m; this.sp = sp; }
    }
    /** jedna sada kostí (ovce má druhou = vlna) */
    private static final class Set1 { String sp; List<Rig.Bone> bones; Rig.Out[] out; ItemDisplay[] d; String[] look; int blink = -1, head = -1; }

    Zoo(SquareStar pl) {
        this.pl = pl; Map<String, List<Rig.Bone>> r = Map.of();
        try (InputStream in = pl.getResource("zoo.txt"); InputStream in2 = pl.getResource("dino.txt")) { r = new HashMap<>(Rig.load(in)); r.putAll(Rig.load(in2)); } catch (Exception e) { pl.getLogger().warning("zoo.txt: " + e); }
        rigs = r; max = pl.getConfig().getInt("animace.max-mobu", 18);
        Bukkit.getPluginManager().registerEvents(this, pl);
        if (!pl.getConfig().getBoolean("animace.mobi", true)) return;
        Bukkit.getScheduler().runTaskTimer(pl, this::scan, 40, 10);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 1);
    }

    // ---------------- kdo má dostat animace ----------------
    private String species(LivingEntity m) {
        String dn = Dino.kind(m); if (dn != null) return rigs.containsKey(dn) ? dn : null;
        String s = switch (m.getType()) {
            case ZOMBIE -> "zombie"; case HUSK -> "husk"; case SKELETON -> "skeleton"; case CREEPER -> ((Creeper) m).isPowered() ? null : "creeper"; case SPIDER -> "spider"; case CAVE_SPIDER -> "cave_spider"; case SHEEP -> "sheep";
            case COW -> ((Cow) m).getVariant() == Cow.Variant.WARM ? "cow_warm" : ((Cow) m).getVariant() == Cow.Variant.COLD ? "cow_cold" : "cow";
            case PIG -> ((Pig) m).hasSaddle() ? null : ((Pig) m).getVariant() == Pig.Variant.WARM ? "pig_warm" : ((Pig) m).getVariant() == Pig.Variant.COLD ? "pig_cold" : "pig";
            case CHICKEN -> ((Chicken) m).getVariant() == Chicken.Variant.WARM ? "chicken_warm" : ((Chicken) m).getVariant() == Chicken.Variant.COLD ? "chicken_cold" : "chicken";
            default -> null; };
        return s != null && rigs.containsKey(s) ? s : null;
    }
    private boolean fits(LivingEntity m) {
        if (!m.isValid() || m.getVehicle() != null || m.hasPotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY)) return false;
        boolean ours = live.containsKey(m.getUniqueId()); if (Dino.kind(m) != null) return true;
        for (String t : m.getScoreboardTags()) if ((t.startsWith("ss_") || t.startsWith("sv_")) && !t.equals(TAG)) return false;   // bossové, elity a NPC mají vlastní vzhled
        if (!ours && (m.isInvisible() || !m.getPassengers().isEmpty())) return false;
        if (ours) for (Entity e : m.getPassengers()) if (!e.getScoreboardTags().contains("ss_zoopart")) return false;
        var eq = m.getEquipment(); if (eq != null) for (ItemStack a : eq.getArmorContents()) if (a != null && !a.getType().isAir()) return false;   // brnění kreslí hra sama
        if (m instanceof Monster) for (Entity e : m.getNearbyEntities(16, 6, 16)) if (e instanceof IronGolem || e instanceof Wolf) return false;   // golem a vlk na neviditelného moba neútočí
        return true;
    }
    private void scan() {
        Map<LivingEntity, Double> want = new HashMap<>();
        for (World w : Bukkit.getWorlds()) { if (!SvSurvival.is(w) || w.getPlayers().isEmpty()) continue;
            List<Location> bed = new ArrayList<>(); for (Player p : w.getPlayers()) if (Ranks.bedrock(p)) bed.add(p.getLocation());
            for (Player p : w.getPlayers()) { if (Ranks.bedrock(p)) continue; Location l = p.getLocation();
                for (Entity e : p.getNearbyEntities(64, 40, 64)) {
                    if (!(e instanceof LivingEntity m) || species(m) == null) continue;
                    double d = e.getLocation().distance(l); if (d > (Dino.kind(m) != null ? 72 : live.containsKey(e.getUniqueId()) ? FAR : NEAR)) continue;
                    if (bed.stream().anyMatch(b -> b.distanceSquared(e.getLocation()) < 60 * 60) || !fits(m)) continue;
                    want.merge(m, Dino.kind(m) != null ? d / 3 : live.containsKey(e.getUniqueId()) ? d - 4 : d, Math::min); } } }
        List<LivingEntity> best = want.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(max).map(Map.Entry::getKey).toList();
        Set<UUID> keep = new HashSet<>(); for (LivingEntity m : best) keep.add(m.getUniqueId());
        for (Live l : new ArrayList<>(live.values())) if (l.death < 0 && (!keep.contains(l.m.getUniqueId()) || !l.sp.equals(species(l.m)))) detach(l);
        for (LivingEntity m : best) if (!live.containsKey(m.getUniqueId())) attach(m, species(m));
    }

    // ---------------- nasazení a sundání ----------------
    private ItemStack part(String sp, String bone, int color) {
        return cache.computeIfAbsent(sp + "_" + bone + color, k -> { ItemStack it = SvBlocks.model("zoo_" + sp + "_" + bone.toLowerCase(Locale.ROOT));
            it.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColor(Color.fromRGB(color)).build()); return it; });
    }
    private ItemDisplay display(LivingEntity m, ItemStack it) {
        Location l = m.getLocation(); l.setYaw(0); l.setPitch(0);
        return m.getWorld().spawn(l, ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_zoopart"); d.setItemStack(it); d.setInterpolationDuration(2); d.setViewRange(1.2f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0, 0, 0), new Quaternionf())); });
    }
    private void attach(LivingEntity m, String sp) {
        Live l = new Live(m, sp); l.in.seed = m.getEntityId() & 63;
        for (String s : sp.equals("sheep") ? new String[]{"sheep", "sheep_wool"} : new String[]{sp}) {
            Set1 q = new Set1(); q.sp = s; q.bones = rigs.get(s); int n = q.bones.size(); q.out = new Rig.Out[n]; q.d = new ItemDisplay[n]; q.look = new String[n];
            for (int i = 0; i < n; i++) { q.out[i] = new Rig.Out(); String b = q.bones.get(i).name; if (b.equals("headb")) { q.blink = i; continue; } if (b.equals("head")) q.head = i;
                q.d[i] = display(m, part(s, b, 0xFFFFFF)); q.look[i] = b + 0xFFFFFF; m.addPassenger(q.d[i]); }
            q.d[0].setShadowRadius(sp.startsWith("d_") ? (sp.equals("d_ptero") ? 0.6f : sp.equals("d_brachio") ? 3 : sp.startsWith("d_raptor") ? 0.6f : 1.6f) : sp.startsWith("chicken") ? 0.3f : sp.equals("spider") ? 0.8f : 0.5f); q.d[0].setShadowStrength(1);
            l.sets.add(q); }
        Location a = m.getLocation(); l.x = a.getX(); l.y = a.getY(); l.z = a.getZ(); l.yaw = m.getBodyYaw(); l.last = Bukkit.getCurrentTick() - 1;
        m.addScoreboardTag(TAG); m.setInvisible(true); live.put(m.getUniqueId(), l);
        for (Player p : m.getTrackedBy()) bare(p, m, true);
        pose(l, Bukkit.getCurrentTick(), 1);
    }
    private void detach(Live l) {
        live.remove(l.m.getUniqueId());
        for (Set1 q : l.sets) for (ItemDisplay d : q.d) if (d != null) d.remove();
        if (l.hand != null) l.hand.remove();
        if (l.m.isValid()) { restore(l.m); for (Player p : l.m.getTrackedBy()) bare(p, l.m, false); }
    }
    private static void restore(LivingEntity m) { m.removeScoreboardTag(TAG); m.setInvisible(Dino.kind(m) != null); }
    /** věc v ruce by u neviditelného moba visela ve vzduchu – kreslí ji model (jen vzhled u hráče, mob ji má dál) */
    private static void bare(Player p, LivingEntity m, boolean hide) {
        var eq = m.getEquipment(); if (eq == null || !(m instanceof Monster)) return;
        p.sendEquipmentChange(m, EquipmentSlot.HAND, hide ? null : eq.getItemInMainHand()); p.sendEquipmentChange(m, EquipmentSlot.OFF_HAND, hide ? null : eq.getItemInOffHand());
    }
    @EventHandler public void track(io.papermc.paper.event.player.PlayerTrackEntityEvent e) {
        if (e.getEntity() instanceof LivingEntity m && live.containsKey(m.getUniqueId())) Bukkit.getScheduler().runTaskLater(pl, () -> { if (live.containsKey(m.getUniqueId()) && e.getPlayer().isOnline()) bare(e.getPlayer(), m, true); }, 1);
    }
    /** po pádu serveru mohl mob zůstat uložený jako neviditelný */
    @EventHandler public void added(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) {
        if (e.getEntity() instanceof LivingEntity m && m.getScoreboardTags().contains(TAG) && !live.containsKey(m.getUniqueId())) restore(m);
    }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) {
        Live l = live.remove(e.getEntity().getUniqueId()); if (l == null) return;
        for (Set1 q : l.sets) for (ItemDisplay d : q.d) if (d != null) d.remove(); if (l.hand != null) l.hand.remove();
    }
    public void shutdown() { for (Live l : new ArrayList<>(live.values())) detach(l); }

    // ---------------- co se s mobem děje ----------------
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { Live l = live.get(e.getEntity().getUniqueId()); if (l != null && e.getFinalDamage() > 0) { l.hurt = Bukkit.getCurrentTick(); if (l.sp.startsWith("d_") && e.getFinalDamage() < l.m.getHealth()) Dino.say(l.m, "hurt", 1); } }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hit(EntityDamageByEntityEvent e) { Live l = live.get(e.getDamager().getUniqueId()); if (l != null) { l.atk = Bukkit.getCurrentTick(); if (l.sp.startsWith("d_")) Dino.say(l.m, "bite", 1); } }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void died(EntityDeathEvent e) { Live l = live.get(e.getEntity().getUniqueId()); if (l != null) l.death = Bukkit.getCurrentTick(); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void eat(EntityChangeBlockEvent e) { Live l = live.get(e.getEntity().getUniqueId()); if (l != null) l.graze = Bukkit.getCurrentTick(); }

    /** útok, který nevolá hra sama (kousnutí ochočeného dinosaura) */
    void attack(Entity e) { Live l = live.get(e.getUniqueId()); if (l != null) { l.atk = Bukkit.getCurrentTick(); if (l.sp.startsWith("d_")) Dino.say(l.m, "bite", 1); } }
    private void tick() {
        int now = Bukkit.getCurrentTick();
        for (Live l : new ArrayList<>(live.values())) {
            if (l.death >= 0 ? now - l.death > 20 : !l.m.isValid()) { detach(l); continue; }
            double near = 1e9; Location a = l.m.getLocation(); for (Player p : a.getWorld().getPlayers()) near = Math.min(near, p.getLocation().distanceSquared(a));
            boolean big = l.sp.startsWith("d_");                                       // dinosauři jsou velcí a kouká se na ně zdálky: potřebují víc snímků
            int step = big ? near < 18 * 18 ? 2 : near < 34 * 34 ? 3 : near < 52 * 52 ? 5 : 8 : near < 14 * 14 ? 3 : near < 22 * 22 ? 4 : 7;                    // dál od hráče stačí méně snímků
            if (now - l.last >= step || now - l.hurt <= 1) pose(l, now, step);
        }
    }
    private void pose(Live l, int now, int step) {
        LivingEntity m = l.m; Rig.In in = l.in; Location a = m.getLocation(); int dt = Math.max(1, now - l.last); l.last = now;
        double dist = Math.hypot(a.getX() - l.x, a.getZ() - l.z), dy = (a.getY() - l.y) / dt; if (dist > 3) dist = 0; l.x = a.getX(); l.y = a.getY(); l.z = a.getZ();
        double scale = m.getAttribute(Attribute.SCALE) == null ? 1 : m.getAttribute(Attribute.SCALE).getValue();
        boolean dino = l.sp.startsWith("d_"); if (dino) scale = Dino.size(m);
        boolean baby = m instanceof Ageable g && !g.isAdult(); float body = l.sp.equals("d_ptero") ? a.getYaw() : m.getBodyYaw();
        if (l.sp.equals("cave_spider")) scale *= 0.7; else if (l.sp.equals("husk")) scale *= 1.0625; if (baby) scale *= 0.5;
        float speed = (float) (dist / dt / (l.sp.startsWith("chicken") || baby ? 0.09 : l.sp.equals("d_brachio") ? 0.11 : dino ? 0.24 : 0.13)); l.sp2 += (Math.min(1.2f, speed) - l.sp2) * Math.min(1, 0.3f * dt);
        in.amp = l.death >= 0 ? 0 : Rig.cl(l.sp2, 0, 1); if (in.amp < 0.03f) in.amp = 0;
        double was = in.phase + Math.PI / 2, go = dist * Rig.stride(l.sp) / scale;            // noha dopadne dvakrát za krok: v tu chvíli dupne
        if (dino && l.death < 0) { if (l.sp.equals("d_ptero")) { double f = in.seed * 9; if (Math.floor((now + f) * .34 / Math.PI / 2) != Math.floor((now - dt + f) * .34 / Math.PI / 2)) Dino.say(m, "step", .7f); } else if (in.amp > .15 && m.isOnGround() && Math.floor((was + go) / Math.PI) != Math.floor(was / Math.PI)) Dino.say(m, "step", .35f + .5f * in.amp); }
        in.phase = (float) ((in.phase + go) % (Math.PI * 2)); in.t = now;
        in.headYaw = Rig.cl((float) Math.toRadians(wrap(a.getYaw() - body)), -1.3f, 1.3f); in.headPitch = (float) Math.toRadians(a.getPitch());
        in.turn += (Rig.cl(wrap(body - l.yaw) / dt / 9f, -1, 1) - in.turn) * 0.4f; l.yaw = body;
        boolean fly = !l.sp.equals("d_ptero") && !m.isOnGround() && !m.isInWater() && Math.abs(dy) > 0.06 && !(m instanceof Spider); l.airT = fly ? l.airT + dt : 0; in.air = l.airT > 3;
        in.hurt = Math.max(0, 1 - (now - l.hurt) / 9f); in.atk = now - l.atk < 12 ? (now - l.atk) / 12f : -1; float nap = l.death < 0 ? Park.nap(m, now) : 0; in.death = l.death < 0 ? nap * .97f : Math.min(1, (now - l.death) / 13f);
        in.vy = (float) dy; in.aggro = m instanceof Mob b && b.getTarget() != null; in.fuse = dino ? Dino.roar(m, now) : m instanceof Creeper c && c.getFuseTicks() > 0 ? Math.min(1, c.getFuseTicks() / (float) Math.max(1, c.getMaxFuseTicks())) : 0;
        ItemStack held = m instanceof Monster && m.getEquipment() != null ? m.getEquipment().getItemInMainHand() : null;
        in.bow = in.aggro && held != null && held.getType() == Material.BOW;
        if (!(m instanceof Monster) && !baby) { int c = (now + in.seed * 97) % 700;       // když nic nedělá a stojí na trávě, pase se
            boolean grass = l.sp.startsWith("chicken") || a.getBlock().getRelative(0, -1, 0).getType() == Material.GRASS_BLOCK;
            float g = now - l.graze < 40 ? Rig.bump(now - l.graze, 0, 6, 32, 40) : grass ? Rig.bump(c, 60, 72, 190, 204) : 0; in.graze += (g * (1 - Math.min(1, in.amp * 4)) * (in.hurt > 0 ? 0 : 1) - in.graze) * Math.min(1, 0.35f * dt); }
        else in.graze = 0;
        boolean blink = nap > .4f || l.death >= 0 && now - l.death > 8 || (now + in.seed * 31) % 83 < 4 || in.hurt > 0.5f, red = in.hurt > 0 || l.death >= 0;
        Quaternionf yaw = new Quaternionf().rotateY((float) (Math.PI - Math.toRadians(body))), flip = new Quaternionf().rotateY((float) Math.PI); float k = (float) scale;
        for (Set1 q : l.sets) {
            int col = 0xFFFFFF; boolean show = true;
            if (q.sp.equals("sheep_wool")) { Sheep s = (Sheep) m; show = !s.isSheared(); DyeColor dc = s.getColor() == null ? DyeColor.WHITE : s.getColor(); Color c = dc.getColor(); col = dc == DyeColor.WHITE ? 0xE6E6E6 : rgb(c.getRed() * 0.8, c.getGreen() * 0.8, c.getBlue() * 0.8); }
            if (red) col = rgb((col >> 16 & 255), (col >> 8 & 255) * 0.45, (col & 255) * 0.45);
            Rig.pose(q.sp, q.bones, in, q.out);
            for (int i = 0; i < q.d.length; i++) { ItemDisplay d = q.d[i]; if (d == null || !d.isValid()) continue; Rig.Out o = q.out[i];
                String look = (i == q.head && blink && q.blink >= 0 ? "headb" : q.bones.get(i).name) + col;
                if (!look.equals(q.look[i])) { q.look[i] = look; d.setItemStack(part(q.sp, look.substring(0, look.length() - String.valueOf(col).length()), col)); }
                float hs = baby && isHead(q, i) ? 1.5f : 1;
                put(d, m, a, yaw, o.pos, o.rot, show ? new Vector3f(o.scale).mul(k * hs) : new Vector3f(), flip, k, step);
                // věc v ruce: stejné místo a natočení jako u obyčejného moba
                if (q.bones.get(i).name.equals("foreR")) hand(l, held, a, yaw, o, k, step);
            }
        }
    }
    private static boolean isHead(Set1 q, int i) { for (int j = i; j >= 0; j = q.bones.get(j).par) if (q.bones.get(j).name.equals("head")) return true; return false; }
    private void hand(Live l, ItemStack held, Location a, Quaternionf yaw, Rig.Out o, float k, int step) {
        boolean none = held == null || held.getType().isAir(); String key = none ? "" : held.getType() + "" + held.hashCode();
        if (!key.equals(l.handKey)) { l.handKey = key; if (l.hand != null) { l.hand.remove(); l.hand = null; }
            if (!none) { l.hand = display(l.m, held.clone()); l.hand.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.THIRDPERSON_RIGHTHAND); l.m.addPassenger(l.hand); for (Player p : l.m.getTrackedBy()) bare(p, l.m, true); } }
        if (l.hand == null || !l.hand.isValid()) return;
        Vector3f pos = o.rot.transform(new Vector3f(1, -6, -2)).add(o.pos);
        put(l.hand, l.m, a, yaw, pos, new Quaternionf(o.rot).rotateZ((float) Math.PI).rotateX(-(float) Math.PI / 2), new Vector3f(k), new Quaternionf(), k, step);
    }
    private static void put(ItemDisplay d, LivingEntity m, Location a, Quaternionf yaw, Vector3f pos, Quaternionf rot, Vector3f scale, Quaternionf right, float k, int step) {
        Vector3f t = yaw.transform(new Vector3f(pos).mul(k / 16f)); Location dl = d.getLocation();
        t.add((float) (a.getX() - dl.getX()), (float) (a.getY() - dl.getY()), (float) (a.getZ() - dl.getZ()));   // díly „sedí“ na mobovi, takže s ním jedou plynule samy
        Quaternionf q = new Quaternionf(yaw).mul(rot); Transformation o = d.getTransformation();
        // nepatrné změny neposílat (šetří síť i slabší počítače)
        if (o.getTranslation().distanceSquared(t) < 0.0045f * 0.0045f && Math.abs(o.getLeftRotation().dot(q)) > 0.99994f && o.getScale().distanceSquared(scale) < 0.004f * 0.004f) return;
        d.setInterpolationDelay(0); if (d.getInterpolationDuration() != step + 1) d.setInterpolationDuration(step + 1); d.setTransformation(new Transformation(t, q, scale, right));
    }
    private static int rgb(double r, double g, double b) { return (int) r << 16 | (int) g << 8 | (int) b; }
    private static float wrap(float d) { d %= 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }
}
