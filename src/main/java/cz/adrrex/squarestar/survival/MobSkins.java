package cz.adrrex.squarestar.survival;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** Vlastní 3D modely elitních mobů a bosse: mob je neviditelný, místo něj se ukazují díly z resource packu, nohy a ruce se při chůzi hýbou. */
public class MobSkins implements org.bukkit.event.Listener {
    record Part(String mob, String name, Vector3f c, Vector3f pivot, int swing) {}
    private static final Map<String, List<Part>> SKINS = new HashMap<>();
    private static void P(String mob, String n, float cx, float cy, float cz, float px, float py, float pz, int sw) {
        SKINS.computeIfAbsent(mob, k -> new ArrayList<>()).add(new Part(mob, n, new Vector3f(cx, cy, cz), new Vector3f(px, py, pz), sw));
    }
    static {
        P("knight","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("knight","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("knight","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("knight","armL",-6.00f,18.00f,0.00f,-6.00f,24.00f,0.00f,3);
        P("knight","armR",6.00f,18.00f,0.00f,6.00f,24.00f,0.00f,4);
        P("knight","head",0.00f,28.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("knight","plume",0.00f,33.50f,0.50f,0.00f,24.00f,0.00f,5);
        P("knight","cape",0.00f,14.00f,2.50f,0.00f,14.00f,2.50f,0);
        P("knight","blade",6.00f,10.50f,-8.00f,6.00f,24.00f,0.00f,4);
        P("knight","guard",6.00f,10.50f,-2.50f,6.00f,24.00f,0.00f,4);
        P("knight","hilt",6.00f,10.50f,-0.50f,6.00f,24.00f,0.00f,4);
        P("hunter","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("hunter","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("hunter","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("hunter","armL",-5.00f,18.00f,0.00f,-5.00f,24.00f,0.00f,3);
        P("hunter","armR",5.00f,18.00f,0.00f,5.00f,24.00f,0.00f,4);
        P("hunter","head",0.00f,29.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("hunter","cape",0.00f,15.00f,2.50f,0.00f,15.00f,2.50f,0);
        P("hunter","quiver",0.50f,21.00f,4.50f,0.50f,21.00f,4.50f,0);
        P("hunter","arr",0.50f,27.50f,4.50f,0.50f,27.50f,4.50f,0);
        P("weaver","head",0.00f,8.00f,-8.00f,0.00f,4.00f,-8.00f,5);
        P("weaver","thorax",0.00f,9.00f,-1.00f,0.00f,9.00f,-1.00f,0);
        P("weaver","abdomen",0.00f,9.00f,10.00f,0.00f,9.00f,10.00f,0);
        P("weaver","l0",-13.00f,5.00f,-8.00f,-6.00f,5.00f,-8.00f,6);
        P("weaver","l0d",-21.00f,3.00f,-8.00f,-6.00f,5.00f,-8.00f,6);
        P("weaver","r0",13.00f,5.00f,-8.00f,6.00f,5.00f,-8.00f,7);
        P("weaver","r0d",21.00f,3.00f,-8.00f,6.00f,5.00f,-8.00f,7);
        P("weaver","l1",-13.00f,5.00f,-4.00f,-6.00f,5.00f,-4.00f,7);
        P("weaver","l1d",-21.00f,3.00f,-4.00f,-6.00f,5.00f,-4.00f,7);
        P("weaver","r1",13.00f,5.00f,-4.00f,6.00f,5.00f,-4.00f,6);
        P("weaver","r1d",21.00f,3.00f,-4.00f,6.00f,5.00f,-4.00f,6);
        P("weaver","l2",-13.00f,5.00f,0.00f,-6.00f,5.00f,0.00f,6);
        P("weaver","l2d",-21.00f,3.00f,0.00f,-6.00f,5.00f,0.00f,6);
        P("weaver","r2",13.00f,5.00f,0.00f,6.00f,5.00f,0.00f,7);
        P("weaver","r2d",21.00f,3.00f,0.00f,6.00f,5.00f,0.00f,7);
        P("weaver","l3",-13.00f,5.00f,4.00f,-6.00f,5.00f,4.00f,7);
        P("weaver","l3d",-21.00f,3.00f,4.00f,-6.00f,5.00f,4.00f,7);
        P("weaver","r3",13.00f,5.00f,4.00f,6.00f,5.00f,4.00f,6);
        P("weaver","r3d",21.00f,3.00f,4.00f,6.00f,5.00f,4.00f,6);
        P("weaver","web",0.00f,9.00f,20.00f,0.00f,9.00f,20.00f,0);
        P("storm","legFL",-2.00f,3.00f,-4.00f,-2.00f,6.00f,-4.00f,1);
        P("storm","legFR",2.00f,3.00f,-4.00f,2.00f,6.00f,-4.00f,2);
        P("storm","legBL",-2.00f,3.00f,4.00f,-2.00f,6.00f,4.00f,2);
        P("storm","legBR",2.00f,3.00f,4.00f,2.00f,6.00f,4.00f,1);
        P("storm","body",0.00f,12.00f,0.00f,0.00f,12.00f,0.00f,0);
        P("storm","head",0.00f,22.00f,0.00f,0.00f,18.00f,0.00f,5);
        P("storm","s1",-2.50f,27.50f,-0.50f,0.00f,18.00f,0.00f,5);
        P("storm","s2",2.50f,28.00f,1.50f,0.00f,18.00f,0.00f,5);
        P("storm","s3",0.50f,28.00f,-2.50f,0.00f,18.00f,0.00f,5);
        P("guardian","legL",-2.00f,8.00f,0.00f,-2.00f,16.00f,0.00f,1);
        P("guardian","legR",2.00f,8.00f,0.00f,2.00f,16.00f,0.00f,2);
        P("guardian","skirt",0.00f,15.00f,0.00f,0.00f,15.00f,0.00f,0);
        P("guardian","body",0.00f,24.00f,0.00f,0.00f,24.00f,0.00f,0);
        P("guardian","armL",-6.50f,24.00f,0.00f,-6.50f,31.00f,0.00f,3);
        P("guardian","armR",6.50f,24.00f,0.00f,6.50f,31.00f,0.00f,4);
        P("guardian","head",0.00f,34.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesL",-5.00f,31.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesR",5.00f,31.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesT",0.00f,37.50f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","staff",9.25f,20.00f,-4.25f,6.50f,31.00f,0.00f,4);
        P("guardian","gem",9.25f,42.00f,-4.25f,6.50f,31.00f,0.00f,4);
        P("questc","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("questc","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("questc","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("questc","coatL",0.00f,9.00f,0.00f,0.00f,9.00f,0.00f,0);
        P("questc","armL",-6.00f,18.00f,0.00f,-6.00f,24.00f,0.00f,3);
        P("questc","armR",6.00f,18.00f,0.00f,6.00f,24.00f,0.00f,4);
        P("questc","head",0.00f,28.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","brim",0.00f,31.50f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","crown",0.00f,34.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","pack",0.00f,18.00f,4.50f,0.00f,18.00f,4.50f,0);
        P("questc","roll",0.00f,24.25f,4.50f,0.00f,24.25f,4.50f,0);
        P("questc","scroll",6.00f,11.50f,-4.00f,6.00f,24.00f,0.00f,4);
        P("questc","mark",0.00f,42.00f,0.00f,0.00f,44.00f,0.00f,8);
        P("questc","markdot",0.00f,38.25f,0.00f,0.00f,39.00f,0.00f,8);
    }
    private static final class Live { final LivingEntity mob; final List<ItemDisplay> d = new ArrayList<>(); final List<Part> parts; float phase; Live(LivingEntity m, List<Part> p) { mob = m; parts = p; } }
    private final Map<UUID, Live> live = new HashMap<>();
    private final Plugin pl;
    public MobSkins(Plugin pl) { this.pl = pl; Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1); Bukkit.getPluginManager().registerEvents(this, pl); }

    /** který model k mobovi patří (null = žádný) */
    public static String skinOf(LivingEntity m) {
        Set<String> t = m.getScoreboardTags();
        if (t.contains("sv_boss")) return "guardian";
        if (t.contains("sv_qc")) return "questc";
        if (!t.contains("sv_elite")) return null;
        return switch (m.getType()) { case ZOMBIE -> "knight"; case SKELETON -> "hunter"; case SPIDER -> "weaver"; case CREEPER -> "storm"; default -> null; };
    }
    public void attach(LivingEntity m) {
        String s = skinOf(m); if (s == null || live.containsKey(m.getUniqueId())) return;
        List<Part> ps = SKINS.get(s); if (ps == null) return;
        m.setInvisible(true);
        var eq = m.getEquipment();   // brnění a zbraně by visely ve vzduchu – vzhled dělá model
        if (eq != null) { eq.setArmorContents(new ItemStack[4]); if (m.getType() != EntityType.SKELETON) eq.setItemInMainHand(null); }
        Live l = new Live(m, ps);
        for (Part p : ps) {
            ItemStack it = new ItemStack(org.bukkit.Material.PAPER); var meta = it.getItemMeta(); meta.setItemModel(new NamespacedKey("squarestar", "mob_" + p.mob() + "_" + p.name().toLowerCase(java.util.Locale.ROOT))); it.setItemMeta(meta);
            ItemDisplay d = m.getWorld().spawn(m.getLocation(), ItemDisplay.class, e -> { e.setItemStack(it); e.setPersistent(false); e.setTeleportDuration(2); e.setInterpolationDuration(2);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setViewRange(1.2f); e.addScoreboardTag("sv_skinpart"); });
            l.d.add(d);
        }
        live.put(m.getUniqueId(), l);
        pose(l, true);
    }
    private void tick() {
        for (var it = live.values().iterator(); it.hasNext(); ) { Live l = it.next();
            if (!l.mob.isValid() || l.mob.isDead()) { for (var d : l.d) d.remove(); it.remove(); continue; }
            pose(l, false); }
    }
    private final Map<UUID, Long> attack = new HashMap<>();
    /** mob se načetl do světa (spawn, načtení chunku, restart) -> nasadit model */
    @org.bukkit.event.EventHandler public void added(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) {
        if (e.getEntity() instanceof LivingEntity m && skinOf(m) != null) Bukkit.getScheduler().runTask(pl, () -> { if (m.isValid()) attach(m); });
    }
    /** mob zaútočil -> máchnutí rukou */
    @org.bukkit.event.EventHandler public void hit(org.bukkit.event.entity.EntityDamageByEntityEvent e) { if (live.containsKey(e.getDamager().getUniqueId())) attack.put(e.getDamager().getUniqueId(), (long) Bukkit.getCurrentTick()); }
    private void pose(Live l, boolean first) {
        var v = l.mob.getVelocity(); double sp = Math.min(1, Math.hypot(v.getX(), v.getZ()) * 8);
        l.phase += (float) (0.12 + sp * 0.6);
        float amp = (float) (sp * 1.05), sw = (float) Math.sin(l.phase) * amp;   // výrazný švih jako v trailerech
        float body = (float) Math.toRadians(l.mob.getBodyYaw()), th = -body;   // model zobrazený jako předmět je otočený o 180°
        var loc = l.mob.getLocation(); float headYaw = (float) Math.toRadians(loc.getYaw()) - body, headPitch = (float) Math.toRadians(loc.getPitch());
        while (headYaw > Math.PI) headYaw -= (float) (2 * Math.PI); while (headYaw < -Math.PI) headYaw += (float) (2 * Math.PI);
        headYaw = Math.max(-1.2f, Math.min(1.2f, headYaw));
        loc.setYaw(0); loc.setPitch(0);
        float t = Bukkit.getCurrentTick();
        float breath = (float) Math.sin(t * 0.08) * 0.35f + (float) Math.abs(Math.sin(l.phase)) * amp * 0.9f;   // dýchání + poskakování při chůzi
        if (sp < 0.1) headYaw += (float) Math.sin(t * 0.025 + l.mob.getEntityId()) * 0.45f;           // když stojí, rozhlíží se
        boolean wave = false;   // QuestChallenger zamává, když přijde hráč
        if (l.mob instanceof org.bukkit.entity.WanderingTrader && sp < 0.1) for (var e : l.mob.getNearbyEntities(5, 3, 5)) if (e instanceof org.bukkit.entity.Player) { wave = true; break; }
        Long at = attack.get(l.mob.getUniqueId()); float atk = at == null ? 0 : Math.max(0, 1 - (t - at) / 7f);   // máchnutí po útoku
        float scale = 2f;
        if (l.mob instanceof org.bukkit.entity.Creeper c && c.getFuseTicks() > 0) { float f = c.getFuseTicks() / (float) Math.max(1, c.getMaxFuseTicks()); scale = 2f * (1 + 0.18f * f) + (float) Math.sin(t * 1.3) * 0.04f * f; }
        for (int i = 0; i < l.parts.size(); i++) { Part p = l.parts.get(i); ItemDisplay d = l.d.get(i); if (!d.isValid()) continue;
            Quaternionf local = new Quaternionf();
            switch (p.swing()) {
                case 1 -> local.rotateX(sw);
                case 2 -> local.rotateX(-sw);
                case 3 -> local.rotateX(-sw * 0.7f + (float) Math.sin(t * 0.08) * 0.04f);
                case 4 -> { if (wave) local.rotateX(-2.7f).rotateZ((float) Math.sin(t * 0.45) * 0.45f); else local.rotateX(sw * 0.7f - atk * 1.6f + (float) Math.sin(t * 0.08) * 0.04f); }
                case 8 -> local.rotateY(t * 0.06f);
                case 5 -> local.rotateY(-headYaw).rotateX(-headPitch);
                case 6 -> local.rotateY(sw * 0.5f).rotateZ((float) Math.max(0, Math.sin(l.phase)) * amp * 0.3f);
                case 7 -> local.rotateY(-sw * 0.5f).rotateZ((float) Math.max(0, -Math.sin(l.phase)) * amp * 0.3f);
                default -> { }
            }
            Vector3f off = new Vector3f(p.c()).sub(p.pivot()); local.transform(off); off.add(p.pivot());
            if (p.swing() != 1 && p.swing() != 2 && p.swing() != 6 && p.swing() != 7) off.y += breath;
            if (p.swing() == 8) off.y += (float) Math.sin(t * 0.1) * 1.2f;   // vykřičník se vznáší   // nohy stojí, tělo dýchá
            off.mul(scale / 2f / 16f);
            Quaternionf q = new Quaternionf().rotateY(th).mul(local);
            new Quaternionf().rotateY(th).transform(off);
            if (!first) d.teleport(loc);
            d.setInterpolationDelay(0); d.setInterpolationDuration(2);
            d.setTransformation(new org.bukkit.util.Transformation(off, q, new Vector3f(scale, scale, scale), new Quaternionf()));
        }
    }
    public void clearAll() { for (Live l : live.values()) for (var d : l.d) d.remove(); live.clear(); }
}
