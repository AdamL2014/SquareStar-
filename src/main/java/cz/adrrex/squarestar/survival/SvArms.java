package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Consumer;

/** Zbraně ze staveb: každá stavba má svou, s vlastním 3D modelem a schopností na pravý klik. Získají se jen v truhlách stavby nebo od jejích strážců. */
public final class SvArms implements Listener {
    /** stavba, poškození, rychlost, dobíjení (s) */
    record Arm(String id, String site, double dmg, double speed, int cd) { }
    static final Map<String, Arm> ARMS = new LinkedHashMap<>();
    private static void a(String id, String site, String name, double dmg, double speed, int cd, String ability) {
        ARMS.put(id, new Arm(id, site, dmg, speed, cd));
        SvItems.DEF.put(id, new String[]{"DIAMOND_SWORD", name, "&7Pravý klik: &f" + ability + "\n&8⏳ " + cd + " s"});
    }
    static {
        a("w_plazma", "lod", "&6&lPlazmový meč", 8, 1.6, 7, "plazmový paprsek");
        a("w_hvezda", "observator", "&e&lHvězdná hůl", 5, 1.6, 5, "samonaváděcí hvězda");
        a("w_pila", "mlyn", "&7&lPilový palcát", 9, 1.1, 9, "roztočíš pilu kolem sebe");
        a("w_trn", "strom", "&a&lTrnové kopí", 7, 1.5, 9, "liány chytí moby před tebou");
        a("w_kosa", "leviatan", "&f&lKosa leviatana", 10, 1.0, 9, "sek dokola, vrací ti srdíčka");
        a("w_led", "ledova", "&b&lLedová čepel", 8, 1.5, 9, "ledové bodce zmrazí řadu");
        a("w_priboj", "kopule", "&3&lPříbojový trojzubec", 8, 1.3, 8, "vlna odhodí všechno před tebou");
        a("w_houba", "houby", "&c&lMuchomůrkový palcát", 8, 1.1, 10, "skok a oblak výtrusů");
        a("w_uran", "krater", "&a&lOzářená sekera", 10, 1.0, 11, "ozáří okolí na 5 sekund");
        a("w_kolos", "kolos", "&2&lPěst kolosu", 11, 0.8, 10, "úder do země vyhodí moby");
        a("w_krystal", "geoda", "&d&lKrystalové kopí", 8, 1.4, 6, "vějíř krystalových střepů");
        a("w_katana", "pagoda", "&c&lKatana mistra", 7, 2.2, 6, "bleskový výpad skrz nepřátele");
        a("w_gladius", "arena", "&6&lGladiátorský meč", 8, 1.8, 20, "bojový pokřik: síla a odolnost");
        a("w_duch", "dum", "&b&lDuší dýka", 6, 2.6, 8, "zmizíš a objevíš se nepříteli za zády");
        a("w_kusadla", "obrov", "&a&lMravenčí kusadla", 7, 1.9, 7, "kousnutí: jed a omráčení");
        a("w_pero", "obrov_boss", "&f&lPero Kvokny", 7, 1.7, 8, "vichr tě vynese a odfoukne moby");
        a("w_delo", "mrnov_boss", "&b&lKapesní dělo", 5, 1.2, 4, "vystřelí dělovou kouli");
        a("w_chopes", "pyramida", "&e&lFaraonův chopeš", 9, 1.5, 11, "písečný vír přitáhne moby");
    }
    static void init() { }   // načtení třídy = zápis zbraní do seznamu předmětů
    static String forSite(String site) { for (Arm x : ARMS.values()) if (x.site.equals(site)) return x.id; return null; }

    /** poškození, rychlost a vlastní dobíjení (ukáže se přímo na předmětu v liště) */
    @SuppressWarnings("UnstableApiUsage") static void finish(ItemStack it, String id) {
        Arm x = ARMS.get(id); ItemMeta m = it.getItemMeta();
        m.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(NamespacedKey.minecraft("base_attack_damage"), x.dmg - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        m.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(NamespacedKey.minecraft("base_attack_speed"), x.speed - 4, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        m.setRarity(ItemRarity.EPIC);
        var c = m.getUseCooldown(); c.setCooldownGroup(U.key("arm_" + id)); c.setCooldownSeconds(x.cd); m.setUseCooldown(c);
        it.setItemMeta(m);
    }
    /** vzhled do ruky strážce: bez bonusů, ať má strážce sílu jen ze svých vlastností */
    static ItemStack prop(String id) { ItemStack it = new ItemStack(Material.STICK); ItemMeta m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); it.setItemMeta(m); return it; }

    static SvArms I;
    private final SquareStar pl;
    public SvArms(SquareStar pl) { this.pl = pl; I = this; Bukkit.getPluginManager().registerEvents(this, pl); }

    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer(); ItemStack it = p.getInventory().getItemInMainHand(); String id = SvItems.id(it); Arm x = id == null ? null : ARMS.get(id); if (x == null) return;
        Block b = e.getClickedBlock(); if (b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        if (!SvSurvival.is(p.getWorld()) || p.hasCooldown(it)) return;
        e.setUseItemInHand(Event.Result.DENY);
        if (!cast(p, x)) return;
        p.setCooldown(it, x.cd * 20); p.swingMainHand(); if (p.getGameMode() != GameMode.CREATIVE) it.damage(2, p);
    }

    // ---------------- pomůcky ----------------
    /** schopnosti míří jen na moby: hráče, obchodníky, ochočené a pojmenované zvířata nechají být */
    static boolean foe(Player p, Entity e) {
        return e instanceof LivingEntity l && e != p && !(e instanceof Player) && !(e instanceof ArmorStand) && !(e instanceof AbstractVillager) && !l.isInvulnerable() && !l.isDead()
                && !(e instanceof Tameable t && t.isTamed()) && !(e instanceof Animals && l.customName() != null);
    }
    static List<LivingEntity> foes(Player p, Location c, double r) { List<LivingEntity> l = new ArrayList<>(); for (Entity e : c.getWorld().getNearbyEntities(c, r, r, r)) if (foe(p, e) && e.getLocation().distance(c) <= r + 1) l.add((LivingEntity) e); return l; }
    static List<LivingEntity> cone(Player p, double r, double dot) { Vector d = p.getLocation().getDirection().setY(0).normalize(); List<LivingEntity> l = foes(p, p.getLocation(), r); l.removeIf(e -> { Vector v = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0); return v.lengthSquared() > .5 && v.normalize().dot(d) < dot; }); return l; }
    /** právě působí schopnost nebo kouzlo – anticheat nesmí brát zásah na dálku jako podvod */
    public static boolean casting;
    static void hit(Player p, LivingEntity e, double d) { e.setNoDamageTicks(0); casting = true; try { e.damage(d, p); } finally { casting = false; } }
    static void push(LivingEntity e, Vector v) { if (v.lengthSquared() < 1e-6 || !Double.isFinite(v.lengthSquared())) v = new Vector(0, .3, 0); e.setVelocity(v); }
    static Vector away(Location from, LivingEntity e, double k, double y) { Vector v = e.getLocation().toVector().subtract(from.toVector()).setY(0); if (v.lengthSquared() < .01) v = new Vector(.1, 0, .1); return v.normalize().multiply(k).setY(y); }
    static void fx(Location l, Particle t, int n, double s, double sp) { l.getWorld().spawnParticle(t, l, n, s, s, s, sp); }
    static void dust(Location l, int rgb, float size, int n, double s) { l.getWorld().spawnParticle(Particle.DUST, l, n, s, s, s, 0, new Particle.DustOptions(Color.fromRGB(rgb), size)); }
    static void ring(Location c, double r, int n, Consumer<Location> f) { for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n; f.accept(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r)); } }
    static void snd(Location l, Sound s, float v, float p) { l.getWorld().playSound(l, s, v, p); }
    void anim(int ticks, java.util.function.IntConsumer f) { new BukkitRunnable() { int t; @Override public void run() { if (t >= ticks) { cancel(); return; } f.accept(t++); } }.runTaskTimer(pl, 0, 1); }
    /** kam až se dá dojít rovně, aniž by hráč skončil ve zdi */
    static Location dash(Player p, double max) {
        Location o = p.getLocation(), last = o.clone(); Vector d = o.getDirection().setY(0); if (d.lengthSquared() < .01) return last; d.normalize().multiply(.5);
        for (double k = .5; k <= max; k += .5) { Location n = last.clone().add(d); if (p.collidesAt(n)) { n.add(0, 1, 0); if (p.collidesAt(n)) break; } last = n; }
        return last;
    }

    // ---------------- schopnosti ----------------
    private boolean cast(Player p, Arm x) {
        World w = p.getWorld(); Location o = p.getLocation(), eye = p.getEyeLocation(); Vector dir = eye.getDirection();
        switch (x.id) {
            case "w_kusadla", "w_pero", "w_delo" -> { return Opak.I.cast(p, x.id); }
            case "w_plazma" -> {
                var h = w.rayTraceBlocks(eye, dir, 22); double len = h == null ? 22 : h.getHitPosition().distance(eye.toVector()); Set<LivingEntity> got = new HashSet<>();
                snd(o, Sound.ENTITY_WARDEN_SONIC_BOOM, .5f, 1.9f); snd(o, Sound.BLOCK_BEACON_POWER_SELECT, 1, 1.8f);
                anim(8, t -> { for (double k = 1; k < len; k += .35) { Location l = eye.clone().add(dir.clone().multiply(k)).subtract(0, .25, 0); if (t % 2 == 0) dust(l, t < 3 ? 0xFFF0D0 : 0xFF7A2A, 1.3f - t * .12f, 1, .03);
                    if (t == 0) for (LivingEntity e : foes(p, l, .9)) if (got.add(e)) { hit(p, e, 11); e.setFireTicks(80); } } });
                fx(eye.clone().add(dir.clone().multiply(len)), Particle.LAVA, 14, .2, 0);
            }
            case "w_hvezda" -> {
                LivingEntity tg = null; double bd = 1e9; for (LivingEntity e : foes(p, eye.clone().add(dir.clone().multiply(10)), 12)) { double d = e.getLocation().distanceSquared(eye); if (d < bd && p.hasLineOfSight(e)) { bd = d; tg = e; } }
                LivingEntity target = tg; Location l = eye.clone().add(dir); Vector v = dir.clone().multiply(.75); snd(o, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1, 1.6f); snd(o, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .6f, 1.6f);
                new BukkitRunnable() { int t; @Override public void run() {
                    if (target != null && target.isValid()) v.add(target.getEyeLocation().toVector().subtract(l.toVector()).normalize().multiply(.22)).normalize().multiply(.95);
                    l.add(v); fx(l, Particle.END_ROD, 2, .05, .01); dust(l, 0xFFE066, 1.4f, 3, .1);
                    boolean boom = t++ > 50 || l.getBlock().getType().isSolid() || !foes(p, l, .9).isEmpty(); if (!boom) return;
                    cancel(); fx(l, Particle.FIREWORK, 40, .1, .18); w.spawnParticle(Particle.FLASH, l, 1, 0, 0, 0, 0, Color.fromRGB(0xFFF3B0)); snd(l, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1, 1.4f); for (LivingEntity e : foes(p, l, 2.6)) hit(p, e, 9);
                } }.runTaskTimer(pl, 0, 1);
            }
            case "w_pila" -> { snd(o, Sound.UI_STONECUTTER_TAKE_RESULT, 1, .7f);
                anim(30, t -> { if (!p.isOnline() || p.isDead() || p.getWorld() != w) return; Location c = p.getLocation().add(0, 1, 0); for (int k = 0; k < 2; k++) { double a = t * .75 + k * Math.PI; Location l = c.clone().add(Math.cos(a) * 2.4, 0, Math.sin(a) * 2.4); fx(l, Particle.CRIT, 4, .1, .1); dust(l, 0xC8D0D8, 1.5f, 3, .1); if (t % 3 == 0) w.spawnParticle(Particle.SWEEP_ATTACK, l, 1, 0, 0, 0, 0); }
                    if (t % 6 == 0) { snd(c, Sound.ITEM_AXE_SCRAPE, .8f, 1.4f); for (LivingEntity e : foes(p, c, 2.9)) { hit(p, e, 4); push(e, away(c, e, .25, .15)); } } }); }
            case "w_trn" -> { snd(o, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1, .6f); BlockData lf = Material.MOSS_BLOCK.createBlockData();
                for (LivingEntity e : cone(p, 8, .55)) { hit(p, e, 6); e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 70, 6)); e.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 80, 1));
                    anim(60, t -> { if (e.isDead() || t % 2 > 0) return; double a = t * .5; w.spawnParticle(Particle.BLOCK, e.getLocation().add(Math.cos(a) * .7, (t % 20) / 10.0, Math.sin(a) * .7), 2, .03, .03, .03, 0, lf); if (t % 10 == 0) fx(e.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 2, .4, 0); }); }
                for (double k = 1; k < 8; k += .5) w.spawnParticle(Particle.BLOCK, o.clone().add(dir.clone().setY(0).normalize().multiply(k)).add(0, .1, 0), 6, .4 + k * .12, .1, .4 + k * .12, 0, lf); }
            case "w_kosa" -> { snd(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, .5f); snd(o, Sound.ENTITY_WITHER_SKELETON_HURT, .7f, .7f); List<LivingEntity> l = foes(p, o, 4.2); double heal = 0;
                for (LivingEntity e : l) { hit(p, e, 9); push(e, away(o, e, .5, .3)); heal += 1.5; Location c = e.getLocation().add(0, 1, 0); anim(10, t -> { Vector v = p.getEyeLocation().subtract(0, .5, 0).toVector().subtract(c.toVector()).multiply(t / 10.0); dust(c.clone().add(v), 0xE02020, 1.2f, 2, .05); }); }
                if (heal > 0) { var mx = p.getAttribute(Attribute.MAX_HEALTH); p.setHealth(Math.min(mx == null ? 20 : mx.getValue(), p.getHealth() + Math.min(8, heal))); fx(o.clone().add(0, 2, 0), Particle.HEART, 3, .3, 0); }
                anim(7, t -> { for (int k = 0; k < 7; k++) { double a = Math.toRadians(o.getYaw()) + (t * 7 + k) * Math.PI * 2 / 49; Location q = o.clone().add(Math.cos(a) * 3.4, 1, Math.sin(a) * 3.4); dust(q, 0xF2EAD2, 1.7f, 2, .06); if (k == 0) w.spawnParticle(Particle.SWEEP_ATTACK, q, 1, 0, 0, 0, 0); } }); }
            case "w_led" -> { Vector f = dir.clone().setY(0).normalize(); Set<LivingEntity> got = new HashSet<>(); snd(o, Sound.BLOCK_GLASS_BREAK, 1, .6f); BlockData ice = Material.BLUE_ICE.createBlockData();
                anim(10, t -> { Location l = o.clone().add(f.clone().multiply(1 + t)); int up = 0; while (up++ < 2 && l.getBlock().getType().isOccluding()) l.add(0, 1, 0); if (l.getBlock().getType().isOccluding()) return; spike(l, ice, 1.1f + (t % 3) * .35f); snd(l, Sound.BLOCK_GLASS_BREAK, .6f, 1.3f); fx(l.clone().add(0, .6, 0), Particle.SNOWFLAKE, 10, .4, .03);
                    for (LivingEntity e : foes(p, l, 1.5)) if (got.add(e)) { hit(p, e, 8); e.setFreezeTicks(e.getMaxFreezeTicks() + 120); e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 4)); } }); }
            case "w_priboj" -> { Vector f = dir.clone().setY(0).normalize(), sd = new Vector(-f.getZ(), 0, f.getX()); Set<LivingEntity> got = new HashSet<>(); snd(o, Sound.ITEM_TRIDENT_RIPTIDE_2, 1, .9f);
                anim(14, t -> { Location c = o.clone().add(f.clone().multiply(1 + t * .7)); double wd = 1.2 + t * .16; for (double k = -wd; k <= wd; k += .4) { Location l = c.clone().add(sd.clone().multiply(k)); double h = 1.4 - Math.abs(k) / wd * .7; fx(l.clone().add(0, h, 0), Particle.SPLASH, 6, .15, .1); dust(l.clone().add(0, h * .6, 0), 0x36B8E8, 1.8f, 2, .15); if (t % 2 == 0) fx(l.clone().add(0, h, 0), Particle.BUBBLE_POP, 1, .1, 0); }
                    for (LivingEntity e : foes(p, c, wd)) { if (got.add(e)) hit(p, e, 7); e.setFireTicks(0); push(e, f.clone().multiply(.9).setY(.35)); } }); }
            case "w_houba" -> { p.setVelocity(dir.clone().setY(0).normalize().multiply(.5).setY(.85)); p.setFallDistance(0); snd(o, Sound.ENTITY_SLIME_JUMP, 1, .7f); snd(o, Sound.BLOCK_FUNGUS_BREAK, 1, .7f); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 40, 0, false, false));
                anim(80, t -> { if (t % 3 == 0) { fx(o.clone().add(0, .8, 0), Particle.CRIMSON_SPORE, 22, 1.8, 0); dust(o.clone().add(0, .7, 0), t % 2 == 0 ? 0xE04848 : 0xF3E2C0, 1.6f, 9, 1.6); } if (t % 16 == 0) for (LivingEntity e : foes(p, o, 3.4)) { hit(p, e, 3); e.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 1)); e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 80, 1)); } }); }
            case "w_uran" -> { snd(o, Sound.BLOCK_BEACON_ACTIVATE, 1, .6f); anim(100, t -> { if (!p.isOnline() || p.isDead() || p.getWorld() != w) return; Location c = p.getLocation().add(0, .15, 0); if (t % 2 == 0) { double r = 1.2 + (t % 20) * .17; ring(c, r, 22, l -> dust(l, 0x7CFF4F, 1.3f, 1, .02)); }
                    if (t % 20 == 0) { snd(c, Sound.BLOCK_NOTE_BLOCK_BIT, .6f, .6f); for (LivingEntity e : foes(p, c, 4.6)) { hit(p, e, 4); e.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0)); e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 40, 0)); } } }); }
            case "w_kolos" -> { snd(o, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1, .7f); snd(o, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1, .5f); fx(o.clone().add(0, .2, 0), Particle.EXPLOSION, 2, .5, 0); Set<LivingEntity> got = new HashSet<>(); BlockData g = o.clone().subtract(0, .3, 0).getBlock().getType().isSolid() ? o.clone().subtract(0, .3, 0).getBlock().getBlockData() : Material.STONE.createBlockData();
                anim(9, t -> { double r = 1 + t * .6; ring(o, r, (int) (8 + r * 4), l -> w.spawnParticle(Particle.BLOCK, l.add(0, .15, 0), 4, .1, .2, .1, .1, g)); if (t % 3 == 1) ring(o, r, 6 + t, l -> spike(l, g, .55f)); for (LivingEntity e : foes(p, o, r)) if (got.add(e)) { hit(p, e, 9); push(e, away(o, e, .35, .85)); } }); }
            case "w_krystal" -> { snd(o, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1, 1.2f); snd(o, Sound.ITEM_TRIDENT_THROW, 1, 1.4f); BlockData am = Material.AMETHYST_CLUSTER.createBlockData();
                for (int i = -2; i <= 2; i++) { Vector v = dir.clone().rotateAroundY(Math.toRadians(i * 9)).multiply(1.1); Location l = eye.clone().subtract(0, .2, 0).add(v); Set<LivingEntity> got = new HashSet<>();
                    BlockDisplay d = w.spawn(l, BlockDisplay.class, q -> { q.setBlock(am); q.setPersistent(false); q.setTeleportDuration(1); q.setBrightness(new Display.Brightness(15, 15)); q.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-.25f, -.25f, -.25f), new org.joml.Quaternionf().rotateX((float) Math.PI / 2), new org.joml.Vector3f(.5f), new org.joml.Quaternionf())); });
                    new BukkitRunnable() { int t; @Override public void run() { l.add(v); if (t++ > 16 || !d.isValid() || l.getBlock().getType().isOccluding()) { if (d.isValid()) { fx(l, Particle.END_ROD, 4, .1, .05); snd(l, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, .6f, 1.5f); d.remove(); } cancel(); return; } l.setDirection(v); d.teleport(l); dust(l, 0xC77DFF, 1.1f, 2, .06); for (LivingEntity e : foes(p, l, .8)) if (got.add(e)) hit(p, e, 6); } }.runTaskTimer(pl, 0, 1); } }
            case "w_katana" -> { Location to = dash(p, 7); if (to.distanceSquared(o) < 1) return false; Set<LivingEntity> got = new HashSet<>(); Vector v = to.toVector().subtract(o.toVector()); double len = v.length(); v.normalize();
                p.teleport(to, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS); p.setFallDistance(0); snd(to, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 1.7f); snd(to, Sound.ITEM_TRIDENT_RIPTIDE_1, .6f, 1.8f);
                for (double k = 0; k < len; k += .4) { Location l = o.clone().add(v.clone().multiply(k)).add(0, 1, 0); dust(l, 0xFFFFFF, 1.2f, 2, .05); fx(l, Particle.CHERRY_LEAVES, 1, .3, 0); if ((int) (k * 10) % 16 == 0) w.spawnParticle(Particle.SWEEP_ATTACK, l, 1, 0, 0, 0, 0); for (LivingEntity e : foes(p, l, 1.4)) got.add(e); }
                Bukkit.getScheduler().runTaskLater(pl, () -> { for (LivingEntity e : got) if (!e.isDead()) { hit(p, e, 10); fx(e.getLocation().add(0, 1, 0), Particle.CRIT, 14, .3, .2); snd(e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1, 1.2f); } }, 6); }
            case "w_gladius" -> { snd(o, Sound.EVENT_RAID_HORN, 6, 1.2f); snd(o, Sound.ENTITY_RAVAGER_ROAR, .7f, 1.3f); p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 160, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 0));
                anim(12, t -> ring(o.clone().add(0, .2 + t * .05, 0), .6 + t * .4, 26, l -> dust(l, t % 2 == 0 ? 0xFFC83A : 0xD8342A, 1.5f, 1, .02))); for (LivingEntity e : foes(p, o, 6)) { push(e, away(o, e, .7, .35)); e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 0)); } }
            case "w_duch" -> { LivingEntity tg = null; double bd = -1; for (LivingEntity e : foes(p, o, 14)) { double q = e.getEyeLocation().toVector().subtract(eye.toVector()).normalize().dot(dir); if (q > .9 && q > bd && p.hasLineOfSight(e)) { bd = q; tg = e; } }
                if (tg == null) { U.bar(p, "&7👻 Zamiř na nějakého moba (do 14 bloků)"); return false; } LivingEntity e = tg; Location b = e.getLocation(); Location to = b.clone().subtract(b.getDirection().setY(0).normalize().multiply(1.3)); to.setDirection(b.toVector().subtract(to.toVector())); if (!Double.isFinite(to.getX()) || p.collidesAt(to)) { to = b.clone(); to.setPitch(0); }
                fx(o.clone().add(0, 1, 0), Particle.SOUL, 26, .3, .04); p.teleport(to, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS); p.setFallDistance(0); p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 40, 0, false, false)); fx(to.clone().add(0, 1, 0), Particle.SOUL_FIRE_FLAME, 24, .3, .05); snd(to, Sound.PARTICLE_SOUL_ESCAPE, 2, .8f); snd(to, Sound.ENTITY_ENDERMAN_TELEPORT, .5f, 1.6f); hit(p, e, 13); }
            case "w_chopes" -> { Location c = o.clone().add(dir.clone().setY(0).normalize().multiply(5)); snd(c, Sound.ENTITY_BREEZE_INHALE, 1, .6f); BlockData sa = Material.SAND.createBlockData();
                anim(60, t -> { for (int k = 0; k < 6; k++) { double h = ((t * .12 + k * .55) % 3.3), r = .4 + h * .75, a = t * .5 + k * 1.05; Location l = c.clone().add(Math.cos(a) * r, h, Math.sin(a) * r); w.spawnParticle(Particle.BLOCK, l, 3, .08, .08, .08, 0, sa); dust(l, 0xE8C878, 1.7f, 2, .1); }
                    if (t % 4 == 0) for (LivingEntity e : foes(p, c, 5.5)) push(e, c.toVector().subtract(e.getLocation().toVector()).setY(0).multiply(.16).setY(.08)); if (t % 15 == 14) { snd(c, Sound.BLOCK_SAND_BREAK, 1, .6f); for (LivingEntity e : foes(p, c, 2.8)) { hit(p, e, 5); e.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0)); } } }); }
            default -> { return false; }
        }
        return true;
    }
    /** bodec z bloku, který vyjede ze země a zase zajede */
    void spike(Location l, BlockData d, float h) {
        Location at = l.clone(); at.setPitch(0); at.setYaw((float) (Math.random() * 360));
        BlockDisplay b = at.getWorld().spawn(at.subtract(0, .1, 0), BlockDisplay.class, x -> { x.setBlock(d); x.setPersistent(false); x.setInterpolationDuration(3); x.setTransformation(tf(.05f)); });
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (b.isValid()) { b.setInterpolationDelay(0); b.setTransformation(tf(h)); } }, 2);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (b.isValid()) { b.setInterpolationDelay(0); b.setInterpolationDuration(6); b.setTransformation(tf(.05f)); } }, 18);
        Bukkit.getScheduler().runTaskLater(pl, b::remove, 25);
    }
    private static org.bukkit.util.Transformation tf(float h) { return new org.bukkit.util.Transformation(new org.joml.Vector3f(-.22f, 0, -.22f), new org.joml.Quaternionf().rotateX(.16f), new org.joml.Vector3f(.44f, h, .44f), new org.joml.Quaternionf()); }
}
