package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.Math;
import java.util.*;

/**
 * Obrov a Mrňov – dvě opačné dimenze. V Obrově je hráč maličký a loví ho brouci a obří slepice, v Mrňově je obr a brání se mu celá maličká armáda.
 * Brána: 8 hub do kruhu. Červené + semínko = Obrov, hnědé + balík sena = Mrňov. Zpátky: stoupnout si do kruhu a dřepnout.
 */
public final class Opak implements Listener {
    static final String OBROV = "ss_obrov", MRNOV = "ss_mrnov", TAG = "ss_opak", PART = "ss_opakdil";
    static Opak I; private final SquareStar pl; private final SvSurvival sv; private final Random rnd = new Random();
    private static final NamespacedKey SIZE = U.key("opak_size"), BACK = U.key("opak_zpet"), KIND = U.key("opak_druh"), LOOT = U.key("opak_korist"), HINT = U.key("opak_rada");
    static boolean is(World w) { return w != null && (w.getName().equals(OBROV) || w.getName().equals(MRNOV)); }
    private static boolean big(World w) { return w.getName().equals(OBROV); }

    Opak(SquareStar pl, SvSurvival sv) { BossHudba.BACK.add(p -> { for (Boss b : bosses) if (b.m.isValid() && b.m.getWorld() == p.getWorld() && b.m.getLocation().distanceSquared(p.getLocation()) < 60 * 60) return ground(b.home.clone().add(10, 0, 10)).add(0, .1, 0); return null; });
        I = this; this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl); var s = Bukkit.getScheduler();
        s.runTaskTimer(pl, this::tick, 20, 2); s.runTaskTimer(pl, this::second, 40, 20); s.runTaskTimer(pl, this::spawns, 60, 50); s.runTaskTimer(pl, this::boots, 20 * 60, 20 * 20);
    }
    static void setup(World w) {
        if (w.getGenerator() instanceof OpakGen g) g.init(w.getSeed());   // po restartu se nemusí generovat nic nového, výšku terénu ale potřebují i mobi
        w.setDifficulty(Difficulty.NORMAL); for (GameRule<Boolean> g : List.of(GameRule.DO_MOB_SPAWNING, GameRule.MOB_GRIEFING, GameRule.DO_WEATHER_CYCLE, GameRule.DO_DAYLIGHT_CYCLE, GameRule.DO_FIRE_TICK, GameRule.DO_INSOMNIA)) w.setGameRule(g, false);
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0); w.setTime(w.getName().equals(OBROV) ? 11800 : 5000); w.setStorm(false); w.setSpawnLocation(0, OpakGen.BASE + 1, 3);
    }
    public void shutdown() { for (Bug b : new ArrayList<>(bugs.values())) b.m.remove(); for (Boss b : new ArrayList<>(bosses)) end(b, false); for (Player p : Bukkit.getOnlinePlayers()) { size(p, 0); bar(p, null, 0, null); } for (Entity e : loose) e.remove(); }

    // ================= velikost hráče =================
    private static void mod(Player p, Attribute a, double v, AttributeModifier.Operation o) { var x = p.getAttribute(a); if (x == null) return; var old = x.getModifier(SIZE); if (old != null) { if (Math.abs(old.getAmount() - v) < 1e-6) return; x.removeModifier(SIZE); } if (v != 0) x.addTransientModifier(new AttributeModifier(SIZE, v, o)); }
    /** -1 = maličký, 0 = normální, 1 = obr (mezi tím plynule) */
    private static void size(Player p, double k) {
        boolean s = k < 0; double f = Math.abs(k); var ADD = AttributeModifier.Operation.ADD_NUMBER; var MUL = AttributeModifier.Operation.MULTIPLY_SCALAR_1;
        mod(p, Attribute.SCALE, s ? -.5 * f : 1.5 * f, MUL); mod(p, Attribute.STEP_HEIGHT, s ? 0 : 1.1 * f, ADD); mod(p, Attribute.SAFE_FALL_DISTANCE, s ? 12 * f : 8 * f, ADD); mod(p, Attribute.JUMP_STRENGTH, s ? .08 * f : .16 * f, ADD);
        mod(p, Attribute.ARMOR, s ? 0 : 8 * f, ADD); mod(p, Attribute.BLOCK_INTERACTION_RANGE, s ? 0 : 3 * f, ADD); mod(p, Attribute.ENTITY_INTERACTION_RANGE, s ? .5 * f : 2.5 * f, ADD); mod(p, Attribute.ATTACK_KNOCKBACK, s ? 0 : 1.2 * f, ADD); mod(p, Attribute.MOVEMENT_SPEED, s ? 0 : .25 * f, MUL);
    }
    private final Map<UUID, Integer> potion = new HashMap<>();
    private double want(Player p) { if (is(p.getWorld())) return big(p.getWorld()) ? -1 : 1; int now = Bukkit.getCurrentTick(); int t = potion.getOrDefault(p.getUniqueId(), 0); return Math.abs(t) > now && SvSurvival.is(p.getWorld()) ? Integer.signum(t) : 0; }
    private final Set<UUID> moving = new HashSet<>();
    private void grow(Player p, double a, double b, int ticks) { moving.add(p.getUniqueId()); int[] t = {0}; Bukkit.getScheduler().runTaskTimer(pl, q -> { t[0]++; if (!p.isOnline() || t[0] > ticks) { q.cancel(); moving.remove(p.getUniqueId()); return; } size(p, a + (b - a) * t[0] / ticks); }, 0, 1); }
    @EventHandler public void join(PlayerJoinEvent e) { size(e.getPlayer(), want(e.getPlayer())); }
    @EventHandler public void quit(PlayerQuitEvent e) { Player p = e.getPlayer(); bar(p, null, 0, null); heat.remove(p.getUniqueId()); potion.remove(p.getUniqueId()); }
    @EventHandler public void world(PlayerChangedWorldEvent e) { Player p = e.getPlayer(); if (!moving.contains(p.getUniqueId())) size(p, want(p)); bar(p, null, 0, null); heat.remove(p.getUniqueId()); }

    // ================= brána z hub =================
    private static int cap(Material m) { return switch (m) { case RED_MUSHROOM, RED_MUSHROOM_BLOCK, POTTED_RED_MUSHROOM -> 1; case BROWN_MUSHROOM, BROWN_MUSHROOM_BLOCK, POTTED_BROWN_MUSHROOM -> 2; default -> 0; }; }
    /** 1 = červený kruh, 2 = hnědý, 0 = nic */
    private static int ring(Block c) { int k = 0; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { if (x == 0 && z == 0) continue; int q = cap(c.getRelative(x, 0, z).getType()); if (q == 0 || k != 0 && q != k) return 0; k = q; } return k; }
    private static boolean seed(Material m) { return switch (m) { case WHEAT_SEEDS, BEETROOT_SEEDS, MELON_SEEDS, PUMPKIN_SEEDS, TORCHFLOWER_SEEDS -> true; default -> false; }; }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR) public void drop(PlayerDropItemEvent e) {
        Player p = e.getPlayer(); Item it = e.getItemDrop(); Material m = it.getItemStack().getType(); if (!SvSurvival.is(p.getWorld()) || !seed(m) && m != Material.HAY_BLOCK) return; int[] n = {0};
        Bukkit.getScheduler().runTaskTimer(pl, q -> { if (!it.isValid() || ++n[0] > 30) { q.cancel(); return; } Block b = null; int k = 0; Block at = it.getLocation().add(0, .1, 0).getBlock(); for (int y = 0; y >= -1 && k == 0; y--) for (int x = -2; x <= 2 && k == 0; x++) for (int z = -2; z <= 2 && k == 0; z++) { b = at.getRelative(x, y, z); k = ring(b); } if (k == 0 || !it.isOnGround() && it.getVelocity().lengthSquared() > .02) return; q.cancel();
            if (is(p.getWorld())) return; if (k == 1 != seed(m)) { U.msg(p, k == 1 ? "&cČervené houby chtějí něco maličkého… &7třeba semínko." : "&6Hnědé houby chtějí něco pořádně velkého… &7třeba balík sena."); p.playSound(p, Sound.BLOCK_FUNGUS_BREAK, 1, .6f); return; }
            ItemStack s = it.getItemStack(); if (s.getAmount() > 1) { s.setAmount(s.getAmount() - 1); it.setItemStack(s); } else it.remove(); open(p, b, k == 1 ? OBROV : MRNOV); }, 4, 2);
    }
    private void open(Player who, Block c, String to) {
        Location l = c.getLocation().add(.5, .2, .5); boolean small = to.equals(OBROV); List<Player> go = new ArrayList<>(); for (Player p : l.getWorld().getPlayers()) if (p.getLocation().distanceSquared(l) < 25 && p.getGameMode() != GameMode.SPECTATOR) go.add(p); if (!go.contains(who)) go.add(who);
        l.getWorld().playSound(l, Sound.BLOCK_PORTAL_TRIGGER, .6f, small ? 1.8f : .6f);
        int[] t = {0}; Bukkit.getScheduler().runTaskTimer(pl, q -> { t[0]++; double r = 1.6 + Math.sin(t[0] * .2) * .4, a = t[0] * .35; for (int i = 0; i < 4; i++) { Location x = l.clone().add(Math.cos(a + i * 1.57) * r, t[0] * .05 % 2, Math.sin(a + i * 1.57) * r); SvArms.dust(x, small ? 0xff4a3a : 0xc89a5a, 1.4f, 2, .05); x.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, x, 1); } if (t[0] % 8 == 0) l.getWorld().playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, small ? .8f + t[0] / 40f : 2f - t[0] / 40f); if (t[0] >= 50) q.cancel(); }, 0, 1);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (Player p : go) if (p.isOnline()) { grow(p, 0, small ? -1 : 1, 40); p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 110, 0, false, false, false)); } }, 10);
        Bukkit.getScheduler().runTaskLater(pl, () -> { World w = sv.world(to); if (w == null) { for (Player p : go) { size(p, 0); U.msg(p, "&cSvět se nepodařilo načíst."); } return; } for (Player p : go) if (p.isOnline() && !p.isDead()) enter(p, w); }, 54);
    }
    private void enter(Player p, World w) {
        if (!is(p.getWorld())) { Location b = p.getLocation(); p.getPersistentDataContainer().set(BACK, PersistentDataType.STRING, b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ()); }
        if (p.isInsideVehicle()) p.leaveVehicle(); Location to = new Location(w, .5 + rnd.nextInt(3) - 1, OpakGen.BASE + 1.1, 4.5, 0, 0);
        p.teleportAsync(to).thenAccept(ok -> { if (!ok) return; size(p, want(p)); boolean o = big(w); p.playSound(p, o ? Sound.ENTITY_BREEZE_SLIDE : Sound.ENTITY_RAVAGER_ROAR, .7f, o ? 1.6f : .6f);
            U.title(p, o ? "&a&lOBROV" : "&b&lMRŇOV", o ? "&7Nikdy jsi nebyl menší" : "&7Nikdy jsi nebyl větší"); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.getWorld() == w) U.msg(p, o ? "&7Pozor na mravence a na &fvelké kroky&7. Když se setmí kolem tebe, &cschovej se pod houbu!" : "&7Dívej se, kam šlapeš. Když začneš bořit město, &czavolají armádu!"); }, 60);
            Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.getWorld() == w) U.msg(p, "&7Domů: stoupni si do kruhu hub a drž &fShift&7."); }, 140); });
    }
    private void home(Player p) {
        Location to = null; String s = p.getPersistentDataContainer().get(BACK, PersistentDataType.STRING); if (s != null) { String[] a = s.split(";"); World w = sv.world(a[0]); if (w != null) to = new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3])); }
        if (to == null) to = sv.life.home(p) != null ? sv.life.home(p) : sv.world(SvSurvival.SURV).getSpawnLocation(); double k = want(p); if (p.isInsideVehicle()) p.leaveVehicle(); p.playSound(p, Sound.BLOCK_PORTAL_TRAVEL, .3f, 1.6f); moving.add(p.getUniqueId());
        p.teleportAsync(to).thenAccept(ok -> grow(p, k, 0, 30));
    }
    private final Map<UUID, Integer> crouch = new HashMap<>();

    // ================= předměty z obou světů =================
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); Block b = e.getClickedBlock();
        if (b != null && is(p.getWorld()) && (e.getAction() == Action.RIGHT_CLICK_BLOCK || e.getAction() == Action.LEFT_CLICK_BLOCK)) { int sx = OpakGen.site(b.getX()), sz = OpakGen.site(b.getZ()); boolean o = big(p.getWorld());
            if (o ? Math.hypot(b.getX() - sx, b.getZ() - sz) < 4 && b.getY() > OpakGen.BASE && b.getType().name().endsWith("_TERRACOTTA") : b.getType() == Material.BELL && b.getX() == sx && b.getZ() == sz) { e.setCancelled(true); wake(p, sx, sz); return; } }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return; ItemStack it = p.getInventory().getItemInMainHand(); String id = SvItems.id(it); if (id == null) return;
        switch (id) {
            case "medovec", "drobit" -> { e.setCancelled(true); if (!SvSurvival.is(p.getWorld()) || is(p.getWorld())) { U.bar(p, "&7Tady to nefunguje, zkus to doma v survivalu"); return; } if (p.hasCooldown(it)) return; boolean s = id.equals("medovec"); it.setAmount(it.getAmount() - 1); potion.put(p.getUniqueId(), (Bukkit.getCurrentTick() + 1200) * (s ? -1 : 1)); grow(p, 0, s ? -1 : 1, 20); p.playSound(p, Sound.ENTITY_GENERIC_DRINK, 1, s ? 1.6f : .6f); SvArms.dust(p.getLocation().add(0, 1, 0), s ? 0xffa51e : 0x3ae0d0, 1.5f, 40, .5); U.bar(p, s ? "&6Na minutu jsi maličký" : "&bNa minutu jsi obr"); }
            case "zlate_vejce", "pecet" -> { e.setCancelled(true); String o = id.equals("pecet") ? "zlate_vejce" : "pecet"; for (ItemStack q : p.getInventory().getContents()) if (SvItems.is(q, o)) { it.setAmount(it.getAmount() - 1); q.setAmount(q.getAmount() - 1); p.getInventory().addItem(SvItems.item("houbomet", 1)).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x)); p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 120, .6, 1, .6, .3); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1); U.title(p, "&d&l🍄 Houbomet", "&7Velké a malé je teď jedno"); return; } U.msg(p, id.equals("pecet") ? "&7Pečeť se chvěje. Chybí jí něco &6zlatého z Obrova&7." : "&7Vejce se chvěje. Chybí mu něco &ckrálovského z Mrňova&7."); }
            case "houbomet" -> { e.setCancelled(true); if (!SvSurvival.is(p.getWorld())) return; List<Karty.Card> l = new ArrayList<>(); if (!p.getWorld().getName().equals(OBROV)) l.add(new Karty.Card("a_pravek", "Obrov", null, "&7Všechno je obrovské", () -> jump(p, OBROV))); if (!p.getWorld().getName().equals(MRNOV)) l.add(new Karty.Card("a_pravek", "Mrňov", null, "&7Všechno je maličké", () -> jump(p, MRNOV))); if (is(p.getWorld())) l.add(new Karty.Card("a_pravek", "Domů", null, "&7Zpátky, odkud jsi přišel", () -> home(p))); Karty.open(pl, p, "&d&l🍄 Houbomet", "&7Kam to bude?", l, List.of(), null); }
            default -> { }
        }
    }
    private void jump(Player p, String to) { World w = sv.world(to); if (w == null) return; double k = want(p); if (!is(p.getWorld())) { Location b = p.getLocation(); p.getPersistentDataContainer().set(BACK, PersistentDataType.STRING, b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ()); } grow(p, k, to.equals(OBROV) ? -1 : 1, 20); p.playSound(p, Sound.BLOCK_PORTAL_TRIGGER, .5f, 1.6f); Bukkit.getScheduler().runTaskLater(pl, () -> enter(p, w), 22); }
    /** koruna na hlavě: dřep dvakrát po sobě = královská garda */
    private final Map<UUID, Long> guard = new HashMap<>(), last = new HashMap<>();
    @EventHandler public void sneak(PlayerToggleSneakEvent e) {
        Player p = e.getPlayer(); if (!e.isSneaking() || !SvSurvival.is(p.getWorld()) || !SvItems.is(p.getInventory().getHelmet(), "kral_koruna")) return; long now = System.currentTimeMillis(), was = last.getOrDefault(p.getUniqueId(), 0L); last.put(p.getUniqueId(), now); if (now - was > 400) return; long cd = guard.getOrDefault(p.getUniqueId(), 0L); if (now < cd) { U.bar(p, "&7Garda odpočívá ještě &f" + (cd - now) / 1000 + " s"); return; } guard.put(p.getUniqueId(), now + 60000);
        p.getWorld().playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 4, 1.8f); U.bar(p, "&6👑 Garda, ke mně!"); List<Mob> g = new ArrayList<>();
        for (int i = 0; i < 6; i++) { Location l = ground(p.getLocation().add(Math.cos(i) * 2, 1, Math.sin(i) * 2)); g.add(l.getWorld().spawn(l, IronGolem.class, m -> { base(m, "garda", 20, 5, .32); attr(m, Attribute.SCALE, .32); attr(m, Attribute.MOVEMENT_SPEED, .42); m.setPlayerCreated(true); })); l.getWorld().spawnParticle(Particle.CLOUD, l, 6, .2, .2, .2, .02); }
        int[] t = {0}; Bukkit.getScheduler().runTaskTimer(pl, q -> { t[0]++; if (t[0] > 30 || !p.isOnline()) { q.cancel(); for (Mob m : g) if (m.isValid()) { m.getWorld().spawnParticle(Particle.POOF, m.getLocation(), 8, .2, .2, .2, .02); m.remove(); } return; }
            for (Mob m : g) if (m.isValid()) { if (m.getWorld() != p.getWorld() || m.getLocation().distanceSquared(p.getLocation()) > 400) m.teleport(p); LivingEntity f = null; double d = 200; for (LivingEntity x : SvArms.foes(p, p.getLocation(), 14)) if (x instanceof Enemy && !g.contains(x) && x.getLocation().distanceSquared(m.getLocation()) < d) { d = x.getLocation().distanceSquared(m.getLocation()); f = x; } m.setTarget(f); if (f == null && m.getLocation().distanceSquared(p.getLocation()) > 9) m.getPathfinder().moveTo(p, 1.2); } }, 10, 20);
    }
    /** schopnosti zbraní (volá SvArms) */
    boolean cast(Player p, String id) {
        World w = p.getWorld(); Location o = p.getLocation(), eye = p.getEyeLocation(); Vector d = eye.getDirection();
        switch (id) {
            case "w_kusadla" -> { List<LivingEntity> l = SvArms.cone(p, 5, .5); if (l.isEmpty()) return false; w.playSound(o, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1, .8f); for (LivingEntity e : l) { SvArms.hit(p, e, 8); e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 6)); e.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 1)); SvArms.dust(e.getLocation().add(0, e.getHeight() / 2, 0), 0xa8ff5a, 1.5f, 20, .4); } }
            case "w_pero" -> { w.playSound(o, Sound.ENTITY_BREEZE_WIND_BURST, 1, .8f); w.playSound(o, Sound.ENTITY_CHICKEN_HURT, 1, .5f); p.setVelocity(d.clone().multiply(1.1).setY(Math.max(.9, d.getY() * 1.3))); p.setFallDistance(0); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 120, 0, false, false)); w.spawnParticle(Particle.ITEM, o.clone().add(0, .5, 0), 40, 1, .3, 1, .15, new ItemStack(Material.FEATHER)); w.spawnParticle(Particle.GUST_EMITTER_SMALL, o, 1); for (LivingEntity e : SvArms.foes(p, o, 6)) { SvArms.hit(p, e, 5); SvArms.push(e, SvArms.away(o, e, 1.5, .6)); } }
            case "w_delo" -> { w.playSound(o, Sound.ENTITY_GENERIC_EXPLODE, .8f, 1.5f); p.setVelocity(p.getVelocity().subtract(d.clone().multiply(.4))); w.spawnParticle(Particle.LARGE_SMOKE, eye.clone().add(d), 12, .2, .2, .2, .04); ball(eye.clone().add(d), d.clone().multiply(1.6), .7f, l -> { for (LivingEntity e : SvArms.foes(p, l, 4)) { SvArms.hit(p, e, 12); SvArms.push(e, SvArms.away(l, e, .9, .5)); } }, e -> SvArms.foe(p, e)); }
            default -> { return false; }
        }
        return true;
    }
    private final Set<Entity> loose = new HashSet<>();
    private static ItemStack model(String id) { return SvBlocks.model(id); }
    private ItemDisplay show(Location l, ItemStack it, float s, int lerp) { l = l.clone(); l.setYaw(0); l.setPitch(0); ItemDisplay x = l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(PART); d.setItemStack(it); d.setTeleportDuration(lerp); d.setInterpolationDuration(lerp); d.setViewRange(3); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(s), new Quaternionf())); }); loose.add(x); return x; }
    private void gone(Entity e) { loose.remove(e); e.remove(); }
    /** dělová koule: letí obloukem, vybuchne o zem nebo o cíl, bloky neničí */
    private void ball(Location from, Vector v, float s, java.util.function.Consumer<Location> boom, java.util.function.Predicate<Entity> stop) {
        ItemDisplay d = show(from, new ItemStack(Material.COAL_BLOCK), .5f * s, 1); int[] t = {0}; Location l = from.clone(); Vector q = v.clone();
        Bukkit.getScheduler().runTaskTimer(pl, k -> { t[0]++; boolean hit = false; for (int i = 0; i < 4 && !hit; i++) { l.add(q.clone().multiply(.25)); hit = l.getBlock().getType().isSolid(); if (!hit) for (Entity e : l.getWorld().getNearbyEntities(l, s, s, s)) if (stop.test(e)) { hit = true; break; } } q.setY(q.getY() - .035); d.teleport(l); l.getWorld().spawnParticle(Particle.SMOKE, l, 2, .05, .05, .05, 0); if (!hit && t[0] < 80) return; k.cancel(); gone(d); l.getWorld().spawnParticle(Particle.EXPLOSION, l, 2, .3, .3, .3, 0); l.getWorld().spawnParticle(Particle.FLAME, l, 14, .3, .3, .3, .08); l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, .8f, 1.6f - s * .5f); boom.accept(l); }, 1, 1);
    }

    // ================= obyvatelé =================
    /** mob s vlastním modelem: skutečný mob je neviditelný a veze díly modelu */
    private static final class Bug { Mob m; String k; ItemDisplay[] d; float scale; double x, z, phase, amp; int shot; double ang; }
    private final Map<UUID, Bug> bugs = new LinkedHashMap<>();
    private static void attr(LivingEntity m, Attribute a, double v) { var x = m.getAttribute(a); if (x != null) x.setBaseValue(v); }
    private static void base(Mob m, String kind, double hp, double dmg, double scale) { m.setPersistent(false); m.addScoreboardTag(TAG); m.getPersistentDataContainer().set(KIND, PersistentDataType.STRING, kind); attr(m, Attribute.MAX_HEALTH, hp); m.setHealth(hp); attr(m, Attribute.ATTACK_DAMAGE, dmg); attr(m, Attribute.SCALE, scale); m.setCanPickupItems(false); }
    private static String kind(Entity e) { return e.getPersistentDataContainer().get(KIND, PersistentDataType.STRING); }
    private void dress(Mob m, String k, float scale, String... parts) {
        boolean bed = m.getWorld().getPlayers().stream().anyMatch(Ranks::bedrock); Bug b = new Bug(); b.m = m; b.k = k; b.scale = scale; b.d = new ItemDisplay[parts.length]; b.x = m.getX(); b.z = m.getZ(); b.ang = rnd.nextDouble() * 6; b.shot = Bukkit.getCurrentTick() + 40 + rnd.nextInt(40); m.setSilent(true); if (!bed) m.setInvisible(true);
        for (int i = 0; i < parts.length; i++) { ItemDisplay d = show(m.getLocation(), model(parts[i]), 0, 3); loose.remove(d); d.setShadowRadius(i == 0 ? scale * .6f : 0); b.d[i] = d; m.addPassenger(d); } bugs.put(m.getUniqueId(), b); pose(b);
    }
    private Mob ant(Location l) { Silverfish m = l.getWorld().spawn(l, Silverfish.class, x -> { base(x, "mravenec", 14, 4, 2.6); attr(x, Attribute.MOVEMENT_SPEED, .27); attr(x, Attribute.STEP_HEIGHT, 1.1); attr(x, Attribute.FOLLOW_RANGE, 18); }); Bukkit.getMobGoals().removeAllGoals(m, com.destroystokyo.paper.entity.ai.GoalType.UNKNOWN_BEHAVIOR); dress(m, "mravenec", 1.1f, "op_mravenec_telo", "op_mravenec_noha_a", "op_mravenec_noha_b"); return m; }
    private Mob lady(Location l) { Pig m = l.getWorld().spawn(l, Pig.class, x -> { base(x, "beruska", 20, 0, 1.35); attr(x, Attribute.SAFE_FALL_DISTANCE, 999); attr(x, Attribute.STEP_HEIGHT, 1.1); }); dress(m, "beruska", 1.5f, "op_beruska_telo", "op_beruska_noha_a", "op_beruska_noha_b"); return m; }
    private Mob snail(Location l) { Pig m = l.getWorld().spawn(l, Pig.class, x -> { base(x, "snek", 40, 0, 2.2); attr(x, Attribute.MOVEMENT_SPEED, .07); attr(x, Attribute.KNOCKBACK_RESISTANCE, 1); }); dress(m, "snek", 2.1f, "op_snek_telo", "op_snek_ulita"); return m; }
    private Mob soldier(Location l) { Pillager m = l.getWorld().spawn(l, Pillager.class, x -> { base(x, "vojak", 7, 2, .42); x.setCanJoinRaid(false); x.setPatrolLeader(false); attr(x, Attribute.FOLLOW_RANGE, 30); attr(x, Attribute.MOVEMENT_SPEED, .3); x.getEquipment().setItemInMainHand(new ItemStack(Material.CROSSBOW)); x.getEquipment().setItemInMainHandDropChance(0); }); return m; }
    private Mob citizen(Location l) { Villager m = l.getWorld().spawn(l, Villager.class, x -> { base(x, "obcan", 4, 0, .4); x.setProfession(U.pick(rnd, List.of(Villager.Profession.NONE, Villager.Profession.FARMER, Villager.Profession.BUTCHER, Villager.Profession.LIBRARIAN))); x.setVillagerLevel(2); if (rnd.nextInt(4) == 0) x.setBaby(); else x.setAdult(); }); return m; }
    private Mob tank(Location l) { Zombie m = l.getWorld().spawn(l, Zombie.class, x -> { base(x, "tank", 34, 4, .6); x.setAdult(); x.setShouldBurnInDay(false); x.getEquipment().clear(); attr(x, Attribute.MOVEMENT_SPEED, .17); attr(x, Attribute.FOLLOW_RANGE, 34); attr(x, Attribute.KNOCKBACK_RESISTANCE, .7); attr(x, Attribute.STEP_HEIGHT, 1.1); }); dress(m, "tank", 1f, "op_tank_telo", "op_tank_vez"); return m; }
    private Mob plane(Location l) { Vex m = l.getWorld().spawn(l, Vex.class, x -> { base(x, "letadlo", 12, 2, 1.6); x.setAI(false); x.setGravity(false); x.getEquipment().clear(); }); dress(m, "letadlo", .9f, "op_letadlo", "op_vrtulka"); return m; }

    private static void put(ItemDisplay d, Mob m, float yaw, float pitch, float roll, Vector3f off, float s, Quaternionf own) {
        Location a = m.getLocation(), dl = d.getLocation(); Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(180 - yaw)).rotateX(pitch).rotateZ(roll); Vector3f c = new Vector3f(0, .5f, 0).add(off).mul(s); own.transform(c); q.transform(c); Vector3f t = c.add((float) (a.getX() - dl.getX()), (float) (a.getY() - dl.getY()), (float) (a.getZ() - dl.getZ()));
        Transformation o = d.getTransformation(); Quaternionf r = q.mul(own); if (o.getTranslation().distanceSquared(t) < 1e-5 && Math.abs(o.getLeftRotation().dot(r)) > .99995f && o.getScale().x == s) return; d.setInterpolationDelay(0); d.setTransformation(new Transformation(t, r, new Vector3f(s), new Quaternionf()));
    }
    private void pose(Bug b) {
        Mob m = b.m; int now = Bukkit.getCurrentTick(); double go = Math.hypot(m.getX() - b.x, m.getZ() - b.z); if (go > 3) go = 0; b.x = m.getX(); b.z = m.getZ(); b.phase += go * 3.2 / b.scale; b.amp += (Math.min(1, go * 8) - b.amp) * .4; float s = b.scale, yaw = m.getBodyYaw(), sw = (float) (Math.sin(b.phase) * b.amp), bob = (float) Math.abs(Math.cos(b.phase)) * .04f * (float) b.amp; Quaternionf id = new Quaternionf();
        switch (b.k) {
            case "mravenec" -> { put(b.d[0], m, yaw, (float) Math.sin(now * .15) * .03f, 0, new Vector3f(0, bob, 0), s, id); put(b.d[1], m, yaw, 0, 0, new Vector3f(0, Math.max(0, sw) * .1f, 0), s, new Quaternionf().rotateY(sw * .3f)); put(b.d[2], m, yaw, 0, 0, new Vector3f(0, Math.max(0, -sw) * .1f, 0), s, new Quaternionf().rotateY(-sw * .3f)); }
            case "beruska" -> { boolean fly = !m.isOnGround() && !m.getPassengers().stream().noneMatch(e -> e instanceof Player); float y = fly ? (float) Math.sin(now * 1.3) * .04f : bob; put(b.d[0], m, yaw, fly ? -.14f : 0, 0, new Vector3f(0, y, 0), s, id); put(b.d[1], m, yaw, 0, 0, new Vector3f(0, fly ? .12f : Math.max(0, sw) * .1f, fly ? 0 : sw * .08f), s, id); put(b.d[2], m, yaw, 0, 0, new Vector3f(0, fly ? .12f : Math.max(0, -sw) * .1f, fly ? 0 : -sw * .08f), s, id); }
            case "snek" -> { float q = (float) Math.sin(now * .08); put(b.d[0], m, yaw, 0, 0, new Vector3f(0, 0, 0), s * (1 + q * .02f), id); put(b.d[1], m, yaw, 0, q * .05f, new Vector3f(0, q * .02f, 0), s, id); }
            case "tank" -> { LivingEntity t = m.getTarget(); float ty = yaw; if (t != null) { Vector v = t.getLocation().toVector().subtract(m.getLocation().toVector()); ty = (float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ())); } put(b.d[0], m, yaw, (float) Math.sin(now * .9) * .01f * (1 + (float) b.amp), 0, new Vector3f(), s, id); put(b.d[1], m, ty, now < b.shot - 62 ? .1f : 0, 0, new Vector3f(), s, id); }
            case "letadlo" -> { put(b.d[0], m, m.getYaw(), (float) Math.sin(now * .1) * .08f, .35f, new Vector3f(), s, id); Location a = m.getLocation(), dl = b.d[1].getLocation(); Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(180 - m.getYaw())).rotateX((float) Math.sin(now * .1) * .08f).rotateZ(.35f); Vector3f t = q.transform(new Vector3f(0, .31f, -.53f).mul(s)); q.rotateZ(now * 1.1f); t.add(q.transform(new Vector3f(0, .5f, 0).mul(s))); t.add((float) (a.getX() - dl.getX()), (float) (a.getY() - dl.getY()), (float) (a.getZ() - dl.getZ())); b.d[1].setInterpolationDelay(0); b.d[1].setTransformation(new Transformation(t, q, new Vector3f(s), new Quaternionf())); }
            default -> { }
        }
    }
    @EventHandler public void unload(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { Bug b = bugs.remove(e.getEntity().getUniqueId()); if (b != null) for (ItemDisplay d : b.d) d.remove(); }

    private static Location ground(Location l) { l = l.clone(); int y = l.getBlockY(); for (int i = 0; i < 10; i++) { Block b = l.getWorld().getBlockAt(l.getBlockX(), y + 3 - i, l.getBlockZ()); if (!b.isPassable() && b.getRelative(0, 1, 0).isPassable()) { l.setY(b.getY() + 1); return l; } } return l; }
    /** místo kousek od hráče na zemi (ne na střeše květiny), v už načteném chunku */
    private Location near(Player p, double a, double b) { World w = p.getWorld(); OpakGen g = (OpakGen) w.getGenerator(); for (int i = 0; i < 8; i++) { double t = rnd.nextDouble() * 6.283, r = a + rnd.nextDouble() * (b - a); int x = (int) (p.getX() + Math.cos(t) * r), z = (int) (p.getZ() + Math.sin(t) * r); if (!w.isChunkLoaded(x >> 4, z >> 4) || Math.hypot(x, z) < 14) continue; int y = Math.max(g == null ? 0 : g.h(x, z), OpakGen.MIN) + 1; Block q = w.getBlockAt(x, y, z); if (q.isPassable() && !q.isLiquid() && q.getRelative(0, 1, 0).isPassable() && q.getRelative(0, -1, 0).getType().isSolid()) return q.getLocation().add(.5, 0, .5); } return null; }
    private int count(Player p, String k, double r) { int n = 0; for (Entity e : p.getNearbyEntities(r, 30, r)) if (k.equals(kind(e))) n++; return n; }
    private static boolean alive(Player p) { return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE; }
    private void spawns() {
        if (Bukkit.getServer().getTPS()[0] < 15) return;
        for (World w : Bukkit.getWorlds()) { if (!is(w)) continue; int all = 0; for (Entity e : w.getEntities()) if (kind(e) != null) all++; for (Player p : w.getPlayers()) { if (!alive(p) || all > 70) continue; boolean fight = bosses.stream().anyMatch(b -> b.m.getWorld() == w && b.m.getLocation().distanceSquared(p.getLocation()) < 2500); Location l;
            if (big(w)) { if (!fight && count(p, "mravenec", 44) < 5 && (l = near(p, 16, 30)) != null) for (int i = 0; i < 1 + rnd.nextInt(3); i++) ant(l.clone().add(rnd.nextDouble(), 0, rnd.nextDouble())); if (count(p, "beruska", 50) < 2 && rnd.nextInt(4) == 0 && (l = near(p, 12, 30)) != null) lady(l); if (count(p, "snek", 50) < 1 && rnd.nextInt(5) == 0 && (l = near(p, 14, 30)) != null) snail(l); }
            else { int lv = (int) Math.ceil(heat.getOrDefault(p.getUniqueId(), 0.0)); if (count(p, "obcan", 40) < 8 && (l = near(p, 10, 28)) != null) for (int i = 0; i < 2; i++) citizen(l); if (fight) lv = Math.max(lv, 2);
                if (lv > 0) { if (count(p, "vojak", 46) < lv * 3 && (l = near(p, 14, 24)) != null) { for (int i = 0; i < 1 + lv / 2; i++) { Mob m = soldier(l.clone().add(rnd.nextDouble() - .5, 0, rnd.nextDouble() - .5)); m.setTarget(p); } l.getWorld().playSound(l, Sound.EVENT_RAID_HORN, .8f, 2); } if (lv >= 3 && count(p, "tank", 46) < lv - 2 && (l = near(p, 18, 26)) != null) tank(l).setTarget(p); if (lv >= 4 && count(p, "letadlo", 60) < lv - 3) plane(p.getLocation().add(rnd.nextInt(30) - 15, 14, 22)); } } } }
    }

    // ================= Mrňov: poplach =================
    private final Map<UUID, Double> heat = new HashMap<>(); private final Map<UUID, BossBar> bars = new HashMap<>();
    private void bar(Player p, String t, float v, BossBar.Color c) { BossBar b = bars.get(p.getUniqueId()); if (t == null) { if (b != null) { p.hideBossBar(b); bars.remove(p.getUniqueId()); } return; } if (b == null) { b = BossBar.bossBar(U.c(t), v, c, BossBar.Overlay.PROGRESS); bars.put(p.getUniqueId(), b); p.showBossBar(b); } b.name(U.c(t)); b.progress(Math.max(0, Math.min(1, v))); b.color(c); }
    private void heat(Player p, double v) { double o = heat.getOrDefault(p.getUniqueId(), 0.0), n = Math.min(5, o + v); heat.put(p.getUniqueId(), n); if (Math.ceil(n) > Math.ceil(o)) { p.playSound(p, Sound.BLOCK_BELL_USE, 1, 1.8f); p.playSound(p, Sound.EVENT_RAID_HORN, 2, 1.9f); String[] T = {"", "Policie vyráží!", "Vojáci jsou na cestě!", "Přijíždějí tanky!", "Letadla ve vzduchu!", "CELÁ ARMÁDA!"}; U.title(p, "&c🚨", "&f" + T[(int) Math.ceil(n)]); } }
    private static boolean built(Material m) { String n = m.name(); return n.contains("CONCRETE") || n.contains("TERRACOTTA") || n.contains("GLASS") || n.contains("BRICK") || n.contains("PLANKS") || n.contains("QUARTZ") || n.contains("LANTERN") || m == Material.GLOWSTONE || n.endsWith("_CARPET") || n.contains("SANDSTONE") || n.endsWith("_WOOL"); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR) public void broke(BlockBreakEvent e) { Player p = e.getPlayer(); Block b = e.getBlock(); if (!b.getWorld().getName().equals(MRNOV) || !built(b.getType()) || !alive(p)) return; if (placed.remove(b.getLocation())) return; heat(p, .12); b.getWorld().spawnParticle(Particle.CLOUD, b.getLocation().add(.5, .5, .5), 6, .3, .3, .3, .02); }
    private final Set<Location> placed = new HashSet<>();
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR) public void put(BlockPlaceEvent e) { Block b = e.getBlock(); if (!is(b.getWorld())) return; if (placed.size() < 20000) placed.add(b.getLocation()); if (b.getState() instanceof Barrel x) { x.getPersistentDataContainer().set(LOOT, PersistentDataType.BYTE, (byte) 1); x.update(); } }
    /** sudy v obou světech se naplní až při prvním otevření */
    @EventHandler public void barrel(InventoryOpenEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Barrel b) || !is(b.getWorld())) return; var d = b.getPersistentDataContainer(); if (d.has(LOOT)) return; d.set(LOOT, PersistentDataType.BYTE, (byte) 1); b.update(); Inventory v = e.getInventory(); boolean o = big(b.getWorld()); List<ItemStack> l = new ArrayList<>(); l.add(SvItems.item(o ? "medovec" : "drobit", 2 + rnd.nextInt(4)));
        l.add(new ItemStack(o ? Material.HONEY_BOTTLE : Material.BREAD, 2 + rnd.nextInt(4))); l.add(new ItemStack(o ? Material.GOLDEN_CARROT : Material.EMERALD, 2 + rnd.nextInt(6))); if (rnd.nextInt(3) == 0) l.add(new ItemStack(Material.DIAMOND, 1 + rnd.nextInt(3))); if (rnd.nextInt(4) == 0) l.add(new ItemStack(Material.GOLDEN_APPLE)); if (o && rnd.nextInt(5) == 0) l.add(SvItems.item("w_kusadla", 1)); for (ItemStack i : l) v.setItem(rnd.nextInt(27), i);
    }

    // ================= každou vteřinu =================
    private void second() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!moving.contains(p.getUniqueId())) { double k = want(p); Integer t = potion.get(p.getUniqueId()); if (t != null && Math.abs(t) <= Bukkit.getCurrentTick()) { potion.remove(p.getUniqueId()); grow(p, Integer.signum(t), want(p), 20); p.playSound(p, Sound.BLOCK_BEACON_DEACTIVATE, .6f, 1.5f); } else size(p, k); }
            World w = p.getWorld(); if (!is(w)) continue; Block b = p.getLocation().getBlock();
            if (p.isSneaking() && Math.hypot(p.getX() - .5, p.getZ() - .5) < 2.2 && Math.abs(p.getY() - OpakGen.BASE - 1) < 2) { int c = crouch.merge(p.getUniqueId(), 1, Integer::sum); U.bar(p, "&d🍄 " + "⬤".repeat(Math.min(3, c)) + "&8" + "⬤".repeat(Math.max(0, 3 - c))); p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1 + c * .2f); if (c >= 3) { crouch.remove(p.getUniqueId()); home(p); } } else crouch.remove(p.getUniqueId());
            if (bosses.stream().anyMatch(x -> x.seen.contains(p.getUniqueId()))) { bar(p, null, 0, null); continue; }
            int sx = OpakGen.site(b.getX()), sz = OpakGen.site(b.getZ()); double d = Math.hypot(p.getX() - sx, p.getZ() - sz); String way = d < 16 ? "&eklikni na " + (big(w) ? "vejce" : "zvon") : SvExtras.dir(p.getLocation(), new Location(w, sx, 0, sz)) + " &f" + (int) d + " m";
            if (big(w)) bar(p, "&7Něco velkého  " + way, 1, BossBar.Color.YELLOW);
            else { double h = heat.getOrDefault(p.getUniqueId(), 0.0); int s = (int) Math.ceil(h); if (h > 0) { heat.put(p.getUniqueId(), Math.max(0, h - .012)); bar(p, "&c🚨 Poplach &e" + "★".repeat(s) + "&8" + "★".repeat(5 - s), (float) (h / 5), BossBar.Color.RED); } else bar(p, "&7Hrad krále  " + way, 1, BossBar.Color.BLUE); }
            if (!big(w)) for (Entity e : p.getNearbyEntities(7, 4, 7)) if ("obcan".equals(kind(e)) && e instanceof Villager v && v.hasAI()) { Vector a = SvArms.away(p.getLocation(), v, 8, 0); Location to = ground(v.getLocation().add(a)); v.getPathfinder().moveTo(to, 1.1); if (rnd.nextInt(5) == 0) { v.getWorld().playSound(v.getLocation(), Sound.ENTITY_VILLAGER_HURT, .5f, 2f); v.getWorld().spawnParticle(Particle.SPLASH, v.getEyeLocation(), 4, .1, .1, .1, 0); } }
            if (big(w) && rnd.nextInt(3) == 0) w.spawnParticle(Particle.SPORE_BLOSSOM_AIR, p.getLocation().add(0, 4, 0), 14, 9, 3, 9, 0);
        }
    }

    // ================= dupání, létání na berušce, střelba =================
    private final Map<UUID, Double> top = new HashMap<>();
    private void tick() {
        int now = Bukkit.getCurrentTick();
        for (Bug b : new ArrayList<>(bugs.values())) { if (!b.m.isValid()) continue; Mob m = b.m;
            switch (b.k) {
                case "beruska" -> { for (Entity e : m.getPassengers()) if (e instanceof Player p) ride(m, p); }
                case "tank" -> { LivingEntity t = m.getTarget(); if (t != null && now >= b.shot && m.hasLineOfSight(t) && t.getLocation().distanceSquared(m.getLocation()) < 900) { b.shot = now + 70; Location f = m.getLocation().add(0, .6, 0); Vector v = t.getLocation().add(0, t.getHeight() * .5, 0).toVector().subtract(f.toVector()); double d = v.length(); v.multiply(1 / (d / .9)); v.setY(v.getY() + .0175 * d / .9); f.add(v.clone().normalize().multiply(.9)); m.getWorld().playSound(f, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1, .7f); m.getWorld().spawnParticle(Particle.POOF, f, 5, .1, .1, .1, .03); ball(f, v, .35f, l -> hurt(l, 2.2, 4, .4, m), e -> e instanceof Player p && alive(p)); } }
                case "letadlo" -> fly(b, now);
                default -> { } }
            pose(b); }
        for (World w : Bukkit.getWorlds()) if (w.getName().equals(MRNOV)) for (Player p : w.getPlayers()) { UUID u = p.getUniqueId(); if (p.isOnGround()) { Double y = top.remove(u); if (y != null && y - p.getY() > .9 && alive(p)) stomp(p, Math.min(4, 1.6 + (y - p.getY()) * .3)); } else top.merge(u, p.getY(), Math::max); }
        for (Boss b : new ArrayList<>(bosses)) try { if (b.hen) hen(b, now); else king(b, now); } catch (RuntimeException ex) { pl.getLogger().warning("Opak boss: " + ex); end(b, false); }
    }
    private void ride(Mob m, Player p) {
        Input i = p.getCurrentInput(); m.setRotation(p.getYaw(), 0); m.setBodyYaw(p.getYaw()); m.getPathfinder().stopPathfinding(); Vector f = p.getLocation().getDirection().setY(0); if (f.lengthSquared() < .01) f = new Vector(0, 0, 1); f.normalize(); Vector v = new Vector(); if (i.isForward()) v.add(f); if (i.isBackward()) v.subtract(f.clone().multiply(.5)); Vector r = new Vector(-f.getZ(), 0, f.getX()); if (i.isRight()) v.add(r.clone().multiply(.6)); if (i.isLeft()) v.subtract(r.clone().multiply(.6)); v.multiply(m.isOnGround() ? .36 : .52);
        double y = m.getVelocity().getY(); if (i.isJump()) { y = Math.min(.42, y + .16); if (Bukkit.getCurrentTick() % 4 == 0) m.getWorld().playSound(m.getLocation(), Sound.ENTITY_BEE_LOOP, .5f, .8f); } else if (!m.isOnGround()) y = Math.max(-.14, y); m.setVelocity(v.setY(y)); m.setFallDistance(0);
    }
    private void fly(Bug b, int now) {
        Mob m = b.m; Player t = null; double bd = 3600; for (Player p : m.getWorld().getPlayers()) if (alive(p) && p.getLocation().distanceSquared(m.getLocation()) < bd) { bd = p.getLocation().distanceSquared(m.getLocation()); t = p; } if (t == null) { m.remove(); return; } b.ang += .07; double R = 10 + Math.sin(b.ang * .37) * 4; Location to = t.getLocation().add(Math.cos(b.ang) * R, 7 + Math.sin(b.ang * .6) * 2.5, Math.sin(b.ang) * R), a = m.getLocation(); Vector v = to.toVector().subtract(a.toVector()); if (v.length() > .9) v.normalize().multiply(.9); a.add(v); a.setYaw((float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ()))); a.setPitch(0); m.teleport(a, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS); if (now % 10 < 2) m.getWorld().playSound(a, Sound.ENTITY_BEE_LOOP_AGGRESSIVE, .5f, .6f);
        if (now >= b.shot) { b.shot = now + 50; Location f = a.clone().add(0, -.4, 0); Vector q = t.getLocation().toVector().subtract(f.toVector()).multiply(1 / 18.0); q.setY(q.getY() + .3); ball(f, q, .35f, l -> hurt(l, 2.4, 4, .4, m), e -> e instanceof Player p && alive(p)); }
    }
    private void hurt(Location l, double r, double dmg, double push, LivingEntity by) { for (Player p : l.getWorld().getPlayers()) if (alive(p) && p.getLocation().add(0, p.getHeight() * .4, 0).distance(l) < r + p.getHeight() * .4) { p.damage(dmg, by); Vector v = p.getLocation().toVector().subtract(l.toVector()).setY(0); if (v.lengthSquared() < .01) v = new Vector(.1, 0, 0); p.setVelocity(v.normalize().multiply(push).setY(.25 + push * .4)); } }
    /** obr dopadl: dunění, prach a kdo stál pod ním, má smůlu */
    private void stomp(Player p, double r) {
        Location l = p.getLocation(); World w = l.getWorld(); w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, .5f, .5f); w.playSound(l, Sound.ENTITY_RAVAGER_STEP, 1, .5f); BlockData g = l.clone().add(0, -.3, 0).getBlock().getBlockData(); if (!g.getMaterial().isAir()) SvArms.ring(l, r, 14, x -> w.spawnParticle(Particle.BLOCK, x.add(0, .1, 0), 5, .2, .1, .2, 0, g)); int n = 0;
        for (Entity e : w.getNearbyEntities(l, r, 1.6, r)) { String k = kind(e); if (k == null || !(e instanceof LivingEntity m) || k.startsWith("boss") || k.equals("letadlo") || k.equals("garda")) continue; SvArms.hit(p, m, k.equals("tank") ? 14 : 8); SvArms.push(m, SvArms.away(l, m, .5, .5)); n++; }
        for (Entity e : w.getNearbyEntities(l, 9, 5, 9)) if (kind(e) != null && !(e instanceof Vex) && e.isOnGround() && e.getLocation().distance(l) > r && !kind(e).startsWith("boss")) e.setVelocity(new Vector(0, .22, 0));
    }

    // ================= Obrov: obří bota =================
    private void boots() { World w = Bukkit.getWorld(OBROV); if (w == null) return; for (Player p : w.getPlayers()) if (alive(p) && rnd.nextInt(14) == 0 && Math.hypot(p.getX(), p.getZ()) > 22 && bosses.stream().noneMatch(b -> b.seen.contains(p.getUniqueId()))) { boot(p); return; } }
    void boot(Player p) {
        World w = p.getWorld(); Location c = p.getLocation(); OpakGen g = w.getGenerator() instanceof OpakGen x ? x : null; c.setY(g == null ? c.getY() : g.h(c.getBlockX(), c.getBlockZ()) + 1); c.setYaw(0); c.setPitch(0); float S = 7, yaw = rnd.nextFloat() * 6.28f; ItemDisplay d = show(c, model("op_bota"), 0, 6); d.setViewRange(8); Quaternionf q = new Quaternionf().rotateY(yaw); int[] t = {0};
        for (Player o : w.getPlayers()) if (o.getLocation().distanceSquared(c) < 2500) { o.playSound(o, Sound.ENTITY_WARDEN_NEARBY_CLOSEST, 2, .5f); U.title(o, "&4&l👣", "&cObr! Uteč ze stínu nebo se schovej"); }
        java.util.function.BiConsumer<Float, Integer> at = (y, n) -> { d.setInterpolationDelay(0); d.setInterpolationDuration(n); d.setTransformation(new Transformation(new Vector3f(0, .5f * S + y, 0), q, new Vector3f(S), new Quaternionf())); };
        Bukkit.getScheduler().runTaskTimer(pl, k -> { t[0]++; int n = t[0];
            if (n < 70) { double r = 2 + n * .1; if (n % 2 == 0) for (int i = 0; i < 26; i++) { double a = rnd.nextDouble() * 6.283, v = Math.sqrt(rnd.nextDouble()) * r; SvArms.dust(c.clone().add(Math.cos(a) * v, .15, Math.sin(a) * v), 0x101010, 2.4f, 1, 0); } if (n % 20 == 0) w.playSound(c, Sound.ENTITY_WARDEN_HEARTBEAT, 4, .6f + n / 140f); if (n == 50) at.accept(60f, 0); if (n == 60) at.accept(44f, 9); }
            else if (n == 70) at.accept(0f, 5);
            else if (n == 75) { w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 4, .5f); w.playSound(c, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 4, .5f); w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 3, 2, .2, 2, 0); BlockData gr = Material.DIRT.createBlockData(); for (double r = 3; r < 11; r += 2) SvArms.ring(c, r, 24, l -> w.spawnParticle(Particle.BLOCK, l.add(0, .3, 0), 6, .3, .3, .3, 0, gr));
                for (Player o : w.getPlayers()) { if (!alive(o)) continue; double e = Math.hypot(o.getX() - c.getX(), o.getZ() - c.getZ()); if (e > 24) continue; if (e < 7.5 && Math.abs(o.getY() - c.getY()) < 14) { boolean roof = false; for (int y = 1; y < 22; y++) { Material m = o.getEyeLocation().getBlock().getRelative(0, y, 0).getType(); if (m.isSolid()) roof = true; } if (roof) U.title(o, "&a&l✔", "&7Schoval ses včas"); else { o.damage(15); o.setVelocity(new Vector(o.getX() - c.getX(), 0, o.getZ() - c.getZ()).multiply(.16).setY(.9)); continue; } } o.setVelocity(new Vector(0, .35, 0)); }
                for (Entity e : w.getNearbyEntities(c, 8, 6, 8)) if (kind(e) != null && e instanceof LivingEntity m && !kind(e).startsWith("boss")) m.damage(40); }
            else if (n == 130) { at.accept(70f, 24); w.playSound(c, Sound.ENTITY_RAVAGER_STEP, 4, .5f); } else if (n > 156) { k.cancel(); gone(d); } }, 1, 1);
    }

    // ================= bossové =================
    private static final class Boss { boolean hen; Mob m; Location home; BossBar bar; final Set<UUID> seen = new HashSet<>(); final Map<UUID, Double> dmg = new HashMap<>(); int next, until, act, phase = 1, idle; ItemDisplay[] d; double x, z, walk; Location aim; Piglin king; boolean air; double top; }
    private final List<Boss> bosses = new ArrayList<>(); private final Map<String, Long> rest = new HashMap<>();
    private void wake(Player p, int x, int z) {
        World w = p.getWorld(); String k = w.getName() + x + "_" + z; for (Boss b : bosses) if (b.m.getWorld() == w && b.home.distanceSquared(new Location(w, x, b.home.getY(), z)) < 400) return; long now = System.currentTimeMillis(); if (rest.getOrDefault(k, 0L) > now) { U.msg(p, "&7Tady je teď klid. Zkus to za &f" + Math.max(1, (rest.get(k) - now) / 60000) + " min&7."); return; } rest.put(k, now + 20 * 60000L); summon(new Location(w, x + .5, OpakGen.BASE + 1, z + .5));
    }
    void summon(Location c) {
        World w = c.getWorld(); Boss b = new Boss(); b.hen = big(w); b.home = c; b.next = Bukkit.getCurrentTick() + 80;
        if (b.hen) { w.playSound(c, Sound.ENTITY_TURTLE_EGG_CRACK, 5, .5f); b.m = w.spawn(c.clone().add(0, 26, 0), Chicken.class, m -> { base(m, "boss_slepice", 600, 0, 11); m.setAdult(); m.setVariant(Chicken.Variant.WARM); m.setEggLayTime(Integer.MAX_VALUE); attr(m, Attribute.STEP_HEIGHT, 3); attr(m, Attribute.MOVEMENT_SPEED, .34); attr(m, Attribute.KNOCKBACK_RESISTANCE, 1); attr(m, Attribute.SAFE_FALL_DISTANCE, 999); attr(m, Attribute.FOLLOW_RANGE, 60); m.setSilent(true); }); Bukkit.getMobGoals().removeAllGoals(b.m); b.bar = BossBar.bossBar(U.c("&6&l🐔 Kvokna Veliká"), 1, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10); b.air = true; }
        else { w.playSound(c, Sound.BLOCK_BELL_RESONATE, 5, .6f); b.m = w.spawn(c, IronGolem.class, m -> { base(m, "boss_hrad", 500, 0, 1.9); m.setSilent(true); m.setInvisible(w.getPlayers().stream().noneMatch(Ranks::bedrock)); attr(m, Attribute.STEP_HEIGHT, 2.2); attr(m, Attribute.MOVEMENT_SPEED, .24); attr(m, Attribute.KNOCKBACK_RESISTANCE, 1); attr(m, Attribute.FOLLOW_RANGE, 60); }); Bukkit.getMobGoals().removeAllGoals(b.m); b.bar = BossBar.bossBar(U.c("&9&l👑 Král Drobek a jeho chodící hrad"), 1, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10); b.d = new ItemDisplay[]{show(c, model("op_hrad_telo"), 0, 3), show(c, model("op_hrad_noha"), 0, 3), show(c, model("op_hrad_noha"), 0, 3)}; for (ItemDisplay d : b.d) { loose.remove(d); d.setViewRange(5); b.m.addPassenger(d); } }
        b.m.setRemoveWhenFarAway(false); bosses.add(b); for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(c) < 4900) U.title(p, b.hen ? "&6&lKVOKNA VELIKÁ" : "&9&lKRÁL DROBEK", b.hen ? "&7Tohle bylo její vejce…" : "&7„Nikdo nebude zvonit na můj zvonek!“");
    }
    private void end(Boss b, boolean win) { bosses.remove(b); for (UUID u : b.seen) { Player p = Bukkit.getPlayer(u); if (p != null) p.hideBossBar(b.bar); } if (b.d != null) for (ItemDisplay d : b.d) d.remove(); if (b.king != null && b.king.isValid()) b.king.remove(); if (!win && b.m.isValid()) b.m.remove(); if (!win) rest.remove(b.home.getWorld().getName() + (int) Math.floor(b.home.getX()) + "_" + (int) Math.floor(b.home.getZ())); }
    /** komu patří lišta a na koho boss útočí; když nikdo nezbyde, po 15 s odejde */
    private Player target(Boss b) {
        Location c = b.m.getLocation(); Player best = null; double bd = 60 * 60; for (Player p : c.getWorld().getPlayers()) { double d = p.getLocation().distanceSquared(c); if (d < 60 * 60) { BossHudba.keep(p, "souboj"); if (b.seen.add(p.getUniqueId())) p.showBossBar(b.bar); if (alive(p) && !p.isDead() && d < bd) { bd = d; best = p; } } } b.seen.removeIf(u -> { Player p = Bukkit.getPlayer(u); if (p != null && p.getWorld() == c.getWorld() && p.getLocation().distanceSquared(c) < 75 * 75) return false; if (p != null) p.hideBossBar(b.bar); return true; });
        if (best == null) { b.idle += 2; if (b.idle > 300) end(b, false); } else b.idle = 0; return best;
    }
    private static void face(Mob m, Location t, float pitch) { Vector v = t.toVector().subtract(m.getLocation().toVector()); float y = (float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ())); m.setRotation(y, pitch); m.setBodyYaw(y); }
    private void wave(Boss b, Location c, double max, double dmg, Material dust) { World w = c.getWorld(); double[] r = {2}; Set<UUID> hit = new HashSet<>(); BlockData g = dust.createBlockData(); Bukkit.getScheduler().runTaskTimer(pl, k -> { r[0] += .9; if (r[0] > max) { k.cancel(); return; } SvArms.ring(c, r[0], (int) (r[0] * 5), l -> w.spawnParticle(Particle.BLOCK, l.add(0, .2, 0), 2, .1, .2, .1, 0, g)); for (Player p : w.getPlayers()) { double d = Math.hypot(p.getX() - c.getX(), p.getZ() - c.getZ()); if (alive(p) && Math.abs(d - r[0]) < 1.1 && p.getY() - c.getY() < .5 && p.getY() - c.getY() > -3 && hit.add(p.getUniqueId())) { p.damage(dmg, b.m); p.setVelocity(new Vector((p.getX() - c.getX()) / d, 0, (p.getZ() - c.getZ()) / d).multiply(.7).setY(.5)); } } }, 0, 1); }

    private void hen(Boss b, int now) {
        Mob m = b.m; if (!m.isValid()) { end(b, false); return; } Player t = target(b); if (!bosses.contains(b)) return; World w = m.getWorld(); b.bar.progress((float) Math.max(0, Math.min(1, m.getHealth() / 600))); Location l = m.getLocation();
        if (l.distanceSquared(b.home) > 70 * 70 || l.getY() < 40) { m.teleport(b.home.clone().add(0, 8, 0)); }
        if (b.air) { b.top = Math.max(b.top, l.getY()); if (m.isOnGround() && now > b.until) { b.air = false; w.playSound(l, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 4, .5f); w.playSound(l, Sound.ENTITY_CHICKEN_AMBIENT, 4, .4f); w.spawnParticle(Particle.EXPLOSION, l, 8, 3, .3, 3, 0); feathers(l.clone().add(0, 3, 0), 60); wave(b, l, 16, 7, Material.HAY_BLOCK); b.next = now + 40; } return; }
        if (t == null) return; boolean mad = m.getHealth() < 300; if (mad && b.phase == 1) { b.phase = 2; b.bar.color(BossBar.Color.RED); b.bar.name(U.c("&c&l🐔 Kvokna je NAŠTVANÁ")); w.playSound(l, Sound.ENTITY_CHICKEN_HURT, 4, .4f); w.playSound(l, Sound.ENTITY_RAVAGER_ROAR, 3, 1.4f); feathers(l.clone().add(0, 5, 0), 160); for (int i = 0; i < 4; i++) chick(l.clone().add(Math.cos(i * 1.57) * 4, 1, Math.sin(i * 1.57) * 4), t); }
        if (mad && now % 6 < 2) w.spawnParticle(Particle.ANGRY_VILLAGER, l.clone().add(0, 8, 0), 2, 1.5, 1, 1.5, 0);
        double d = l.distance(t.getLocation());
        if (b.act == 1) { face(m, b.aim, now > b.until - 8 ? 75 : -30); if (now % 4 < 2) SvArms.ring(b.aim, 2.4, 16, q -> SvArms.dust(q.add(0, .15, 0), 0xff3a2a, 1.4f, 1, 0)); if (now >= b.until) { b.act = 0; w.playSound(b.aim, Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, 2, .5f); w.spawnParticle(Particle.BLOCK, b.aim, 60, 1.4, .4, 1.4, 0, Material.DIRT.createBlockData()); hurt(b.aim, 2.5, 9, .9, m); b.next = now + (mad ? 14 : 26); } return; }   // klovnutí
        m.getPathfinder().moveTo(t, mad ? 1.5 : 1.15); face(m, t.getLocation(), d < 10 ? 20 : 0); if (now % 50 < 2) w.playSound(l, Sound.ENTITY_CHICKEN_AMBIENT, 3, .45f + rnd.nextFloat() * .15f); if (now % 12 < 2 && m.getVelocity().setY(0).lengthSquared() > .001) w.playSound(l, Sound.ENTITY_RAVAGER_STEP, 2, .6f);
        if (now < b.next) return; int k = d < 9 && rnd.nextInt(3) > 0 ? 0 : 1 + rnd.nextInt(4);
        switch (k) {
            case 0 -> { b.act = 1; b.aim = t.getLocation(); b.until = now + (mad ? 14 : 20); w.playSound(l, Sound.ENTITY_CHICKEN_HURT, 3, .6f); }
            case 1 -> { Vector v = t.getLocation().toVector().subtract(l.toVector()).setY(0).multiply(1 / 26.0); if (v.length() > 1.2) v.normalize().multiply(1.2); m.setVelocity(v.setY(1.5)); b.air = true; b.until = now + 12; w.playSound(l, Sound.ENTITY_ENDER_DRAGON_FLAP, 3, .7f); feathers(l, 30); }
            case 2 -> { w.playSound(l, Sound.ENTITY_CHICKEN_EGG, 4, .4f); U.bar(t, "&e🥚 Padají vejce!"); for (int i = 0; i < (mad ? 11 : 7); i++) { Location q = t.getLocation().add(i == 0 ? 0 : rnd.nextInt(15) - 7, 0, i == 0 ? 0 : rnd.nextInt(15) - 7); egg(b, q, 10 + i * 4, t); } b.next = now + 70; }
            case 3 -> { w.playSound(l, Sound.ENTITY_BREEZE_WIND_BURST, 3, .5f); w.playSound(l, Sound.ENTITY_ENDER_DRAGON_FLAP, 3, .5f); feathers(l.clone().add(0, 3, 0), 120); w.spawnParticle(Particle.GUST_EMITTER_LARGE, l.clone().add(0, 2, 0), 2); for (Player p : w.getPlayers()) if (alive(p) && p.getLocation().distance(l) < 18) { Vector v = p.getLocation().toVector().subtract(l.toVector()).setY(0); if (v.lengthSquared() > .01) p.setVelocity(v.normalize().multiply(1.5).setY(.55)); p.damage(3, m); } b.next = now + 60; }
            default -> { for (int i = 0; i < 2; i++) if (w.getNearbyEntities(l, 40, 20, 40, e -> "kure".equals(kind(e))).size() < 8) chick(l.clone().add(rnd.nextInt(7) - 3, 1, rnd.nextInt(7) - 3), t); w.playSound(l, Sound.ENTITY_CHICKEN_AMBIENT, 4, .5f); b.next = now + 50; }
        }
    }
    private void feathers(Location l, int n) { l.getWorld().spawnParticle(Particle.ITEM, l, n, 2.5, 2, 2.5, .15, new ItemStack(Material.FEATHER)); }
    private void chick(Location l, Player t) { l.getWorld().spawn(l, Chicken.class, m -> { base(m, "kure", 10, 0, 2.6); m.setBaby(); m.setAgeLock(true); attr(m, Attribute.MOVEMENT_SPEED, .42); attr(m, Attribute.STEP_HEIGHT, 1.1); Bukkit.getScheduler().runTaskTimer(pl, k -> { if (!m.isValid()) { k.cancel(); return; } Player p = t.isOnline() && t.getWorld() == m.getWorld() && alive(t) && !t.isDead() ? t : null; if (p == null || m.getTicksLived() > 1200) { m.remove(); k.cancel(); return; } m.getPathfinder().moveTo(p, 1.3); if (m.getLocation().distanceSquared(p.getLocation()) < 3) { p.damage(3, m); m.getWorld().playSound(m.getLocation(), Sound.ENTITY_CHICKEN_HURT, 1, 1.5f); m.setVelocity(SvArms.away(p.getLocation(), m, .5, .3)); } }, 10, 10); }); }
    private void egg(Boss b, Location at, int delay, Player t) {
        Location g = ground(at); ItemDisplay d = show(g, new ItemStack(Material.EGG), 0, 2); int[] n = {-delay}; World w = g.getWorld();
        Bukkit.getScheduler().runTaskTimer(pl, k -> { n[0]++; int q = n[0]; if (q < 0) return; if (q % 3 == 0) SvArms.ring(g, 1.7, 12, l -> SvArms.dust(l.add(0, .15, 0), 0xffd84a, 1.1f, 1, 0)); float y = 26 - q * .9f; d.setInterpolationDelay(0); d.setInterpolationDuration(2); d.setTransformation(new Transformation(new Vector3f(0, Math.max(0, y) + 1, 0), new Quaternionf().rotateY(q * .3f).rotateX(q * .2f), new Vector3f(3), new Quaternionf())); if (y > 0) return; k.cancel(); gone(d); w.playSound(g, Sound.ENTITY_TURTLE_EGG_BREAK, 2, .6f); w.spawnParticle(Particle.ITEM, g.clone().add(0, .5, 0), 40, .6, .3, .6, .12, new ItemStack(Material.EGG)); hurt(g, 1.9, 7, .5, b.m); if (rnd.nextInt(4) == 0 && bosses.contains(b)) chick(g, t); }, 1, 1);
    }

    private void king(Boss b, int now) {
        Mob m = b.m; World w = b.home.getWorld();
        if (b.phase == 2) { Piglin k = b.king; if (k == null || !k.isValid()) { if (bosses.contains(b)) end(b, false); return; } b.bar.progress(Math.max(0, (b.until - now) / 1200f)); Player t = null; double bd = 1e9; for (UUID u : b.seen) { Player p = Bukkit.getPlayer(u); if (p != null && p.getWorld() == w && alive(p) && p.getLocation().distanceSquared(k.getLocation()) < bd) { bd = p.getLocation().distanceSquared(k.getLocation()); t = p; } } if (t != null && now % 8 < 2) { Location to = ground(k.getLocation().add(SvArms.away(t.getLocation(), k, 9, 0)).add(rnd.nextInt(7) - 3, 0, rnd.nextInt(7) - 3)); k.getPathfinder().moveTo(to, bd < 80 ? 1.9 : 1.2); } if (now % 30 < 2) { k.getWorld().playSound(k.getLocation(), Sound.ENTITY_PIGLIN_RETREAT, 1, 2); k.getWorld().spawnParticle(Particle.SPLASH, k.getEyeLocation(), 6, .2, .1, .2, 0); } k.setGlowing(true); if (now > b.until || t == null && now % 200 < 2) { for (Player q : w.getPlayers()) U.msg(q, "&7Král Drobek utekl do kopců. &8Zkus to příště."); end(b, false); } return; }
        if (!m.isValid()) { end(b, false); return; } Player t = target(b); if (!bosses.contains(b)) return; b.bar.progress((float) Math.max(0, Math.min(1, m.getHealth() / 500))); Location l = m.getLocation(); if (l.distanceSquared(b.home) > 70 * 70 || l.getY() < 40) m.teleport(b.home);
        double go = Math.hypot(l.getX() - b.x, l.getZ() - b.z); if (go > 3) go = 0; b.x = l.getX(); b.z = l.getZ(); double was = b.walk; b.walk += go * 1.1; if (Math.floor(was / Math.PI) != Math.floor(b.walk / Math.PI)) { w.playSound(l, Sound.BLOCK_ANVIL_LAND, .8f, .5f); w.playSound(l, Sound.BLOCK_PISTON_EXTEND, 1.4f, .6f); }
        float S = 2.1f, sw = (float) Math.sin(b.walk) * (go > .01 ? 1 : .2f), yaw = m.getBodyYaw(); boolean air = b.air; Quaternionf id = new Quaternionf(); put(b.d[0], m, yaw, air ? -.12f : 0, sw * .05f, new Vector3f(0, .03f * Math.abs(sw), 0), S, id); put(b.d[1], m, yaw, 0, 0, new Vector3f(.38f, Math.max(0, sw) * .22f, -sw * .22f), S, id); put(b.d[2], m, yaw, 0, 0, new Vector3f(-.38f, Math.max(0, -sw) * .22f, sw * .22f), S, id);
        if (b.air) { if (m.isOnGround() && now > b.until) { b.air = false; w.playSound(l, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 4, .6f); w.spawnParticle(Particle.EXPLOSION, l, 6, 2, .2, 2, 0); wave(b, l, 15, 8, Material.STONE_BRICKS); b.next = now + 50; } return; }
        if (t == null) return; double d = l.distance(t.getLocation()); boolean mad = m.getHealth() < 250; face(m, t.getLocation(), 0); if (d > 8) m.getPathfinder().moveTo(t, mad ? 1.3 : 1); else m.getPathfinder().stopPathfinding(); if (now < b.next) return;
        switch (rnd.nextInt(4)) {
            case 0, 1 -> { int n = mad ? 8 : 5; for (int i = 0; i < n; i++) { int q = i; Bukkit.getScheduler().runTaskLater(pl, () -> { if (!m.isValid() || b.phase != 1) return; Vector f = m.getLocation().getDirection().setY(0).normalize(), sd = new Vector(-f.getZ(), 0, f.getX()).multiply(q % 2 == 0 ? .95 : -.95); Location s = m.getLocation().add(f.clone().multiply(1.9)).add(sd).add(0, 1.6, 0); Vector v = t.getLocation().add(rnd.nextInt(5) - 2, 1, rnd.nextInt(5) - 2).toVector().subtract(s.toVector()); double time = Math.max(8, v.length() / 1.1); v.multiply(1 / time).setY(v.getY() + .0175 * time); w.playSound(s, Sound.ENTITY_GENERIC_EXPLODE, 1, 1.7f); w.spawnParticle(Particle.LARGE_SMOKE, s, 8, .2, .2, .2, .03); ball(s, v, .8f, x -> hurt(x, 2.8, 6, .6, m), e -> e instanceof Player p && alive(p)); }, i * 5L); } b.next = now + 60 + n * 5; }   // salva z kanónů
            case 2 -> { Vector v = t.getLocation().toVector().subtract(l.toVector()).setY(0).multiply(1 / 22.0); if (v.length() > 1) v.normalize(); m.setVelocity(v.setY(1.2)); b.air = true; b.until = now + 10; w.playSound(l, Sound.BLOCK_PISTON_EXTEND, 3, .5f); w.playSound(l, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3, .5f); }
            default -> { w.playSound(l, Sound.EVENT_RAID_HORN, 6, 1.7f); for (int i = 0; i < (mad ? 5 : 3); i++) { Mob s = soldier(ground(l.clone().add(Math.cos(i * 1.3) * 3, 1, Math.sin(i * 1.3) * 3))); s.setTarget(t); } if (mad && count(t, "letadlo", 60) < 2) plane(l.clone().add(0, 8, 0)); b.next = now + 70; }
        }
    }
    /** hrad se rozpadne a z trosek uteče král */
    private void crumble(Boss b) {
        b.phase = 2; Location l = b.m.getLocation(); World w = l.getWorld(); w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 4, .6f); w.playSound(l, Sound.ENTITY_IRON_GOLEM_DEATH, 3, .6f); w.spawnParticle(Particle.EXPLOSION_EMITTER, l.clone().add(0, 2, 0), 3, 1, 1, 1, 0); for (Material x : List.of(Material.STONE_BRICKS, Material.BLUE_CONCRETE, Material.BRICKS)) w.spawnParticle(Particle.BLOCK, l.clone().add(0, 2, 0), 90, 1.6, 1.6, 1.6, 0, x.createBlockData()); for (ItemDisplay d : b.d) d.remove(); b.m.remove(); b.until = Bukkit.getCurrentTick() + 1200;
        b.king = w.spawn(l, Piglin.class, k -> { base(k, "boss_kral", 20, 0, .5); k.setImmuneToZombification(true); k.setIsAbleToHunt(false); k.setAdult(); k.getEquipment().clear(); k.getEquipment().setHelmet(SvItems.item("kral_koruna", 1)); k.getEquipment().setHelmetDropChance(0); attr(k, Attribute.MOVEMENT_SPEED, .33); attr(k, Attribute.STEP_HEIGHT, 1.1); attr(k, Attribute.SAFE_FALL_DISTANCE, 99); k.setRemoveWhenFarAway(false); k.customName(U.c("&9👑 Král Drobek")); k.setCustomNameVisible(true); }); Bukkit.getMobGoals().removeAllGoals(b.king); b.bar.name(U.c("&e&l👑 Chyť krále, než uteče!")); b.bar.color(BossBar.Color.YELLOW); for (UUID u : b.seen) { Player p = Bukkit.getPlayer(u); if (p != null) { U.title(p, "&e&lKRÁL UTÍKÁ!", "&7Chyť ho! Máš minutu"); p.playSound(p, Sound.ENTITY_PIGLIN_JEALOUS, 1, 2); } }
    }
    private void win(Boss b, Location l) {
        World w = l.getWorld(); w.playSound(l, Sound.UI_TOAST_CHALLENGE_COMPLETE, 4, 1); w.spawnParticle(Particle.TOTEM_OF_UNDYING, l.clone().add(0, 2, 0), 200, 2, 2, 2, .4); if (b.hen) feathers(l.clone().add(0, 4, 0), 300); Set<UUID> who = new HashSet<>(b.dmg.keySet());
        for (UUID u : who) { Player p = Bukkit.getPlayer(u); if (p == null || p.getWorld() != w) continue; List<ItemStack> g = b.hen ? List.of(SvItems.item("zlate_vejce", 1), SvItems.item("medovec", 6), new ItemStack(Material.DIAMOND, 5)) : List.of(SvItems.item("pecet", 1), SvItems.item("drobit", 6), new ItemStack(Material.EMERALD, 12)); for (ItemStack i : g) p.getInventory().addItem(i).values().forEach(x -> w.dropItem(p.getLocation(), x)); p.giveExp(300); pl.coins.add(p, 60, b.hen ? "Kvokna Veliká" : "Král Drobek"); U.title(p, b.hen ? "&6&lPORAŽENA!" : "&9&lCHYCEN!", b.hen ? "&7Dneska bude omeleta" : "&7„Dobře, dobře, vzdávám se!“"); }
        List<String> r = b.hen ? List.of("w_pero") : List.of("w_delo", "kral_koruna"); List<UUID> ids = new ArrayList<>(who); for (String id : r) { Player p = ids.isEmpty() ? null : Bukkit.getPlayer(ids.get(rnd.nextInt(ids.size()))); w.dropItem(p != null && p.getWorld() == w ? p.getLocation() : l, SvItems.item(id, 1)); } end(b, true); for (Entity e : w.getNearbyEntities(l, 50, 30, 50)) if (Set.of("kure", "letadlo").contains(String.valueOf(kind(e)))) e.remove();
    }
    private Boss of(Entity e) { for (Boss b : bosses) if (b.m == e || b.king == e || b.m.getUniqueId().equals(e.getUniqueId())) return b; return null; }

    // ================= zranění a kořist =================
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void damage(EntityDamageEvent e) {
        String k = kind(e.getEntity()); if (k == null || !(e.getEntity() instanceof LivingEntity m)) return; var c = e.getCause();
        if (k.startsWith("boss")) { if (c != EntityDamageEvent.DamageCause.ENTITY_ATTACK && c != EntityDamageEvent.DamageCause.PROJECTILE && c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && c != EntityDamageEvent.DamageCause.VOID && c != EntityDamageEvent.DamageCause.KILL && c != EntityDamageEvent.DamageCause.MAGIC) { e.setCancelled(true); return; }
            Boss b = of(m); if (b == null) return; if (e instanceof EntityDamageByEntityEvent x) { Player p = x.getDamager() instanceof Player q ? q : x.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player q ? q : null; if (p == null) { e.setCancelled(true); return; } b.dmg.merge(p.getUniqueId(), e.getFinalDamage(), Double::sum); m.getWorld().playSound(m.getLocation(), b.hen ? Sound.ENTITY_CHICKEN_HURT : k.equals("boss_kral") ? Sound.ENTITY_PIGLIN_HURT : Sound.BLOCK_STONE_BREAK, 2, b.hen ? .5f : k.equals("boss_kral") ? 1.9f : .8f); if (b.hen) feathers(m.getLocation().add(0, 4, 0), 8); }
            if (k.equals("boss_hrad") && e.getFinalDamage() >= m.getHealth()) { e.setCancelled(true); if (b.phase == 1) Bukkit.getScheduler().runTask(pl, () -> { if (b.phase == 1 && bosses.contains(b)) crumble(b); }); } else if (k.equals("boss_kral")) { e.setCancelled(true); if (e instanceof EntityDamageByEntityEvent) { Location l = m.getLocation(); Bukkit.getScheduler().runTask(pl, () -> { if (bosses.contains(b)) win(b, l); }); } } return; }
        if (c == EntityDamageEvent.DamageCause.FALL || c == EntityDamageEvent.DamageCause.SUFFOCATION) { e.setCancelled(true); return; } Bug b = bugs.get(m.getUniqueId()); if (b != null) { Sound s = switch (k) { case "mravenec" -> Sound.ENTITY_SPIDER_HURT; case "tank", "letadlo" -> Sound.ENTITY_IRON_GOLEM_DAMAGE; default -> Sound.ENTITY_SLIME_HURT; }; m.getWorld().playSound(m.getLocation(), s, 1, 1.5f); for (ItemDisplay d : b.d) { d.setGlowColorOverride(Color.RED); d.setGlowing(true); } Bukkit.getScheduler().runTaskLater(pl, () -> { for (ItemDisplay d : b.d) d.setGlowing(false); }, 4); }
        if (e instanceof EntityDamageByEntityEvent x && x.getDamager() instanceof Entity q && "garda".equals(k) && (q instanceof Player)) e.setCancelled(true);
    }
    /** maličký šíp obra jen šimrá, obyvatelé se neperou mezi sebou */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void small(EntityDamageByEntityEvent e) { Entity s = e.getDamager() instanceof Projectile p && p.getShooter() instanceof Entity q ? q : e.getDamager(); String k = kind(s); if (k == null) return; if (k.equals("vojak") && e.getEntity() instanceof Player) e.setDamage(1.5); else if (kind(e.getEntity()) != null && !k.equals("garda")) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void aim(EntityTargetEvent e) { String k = kind(e.getEntity()); if (k == null || e.getTarget() == null) return; if (k.equals("garda")) { if (e.getTarget() instanceof Player) e.setCancelled(true); } else if (!(e.getTarget() instanceof Player)) e.setCancelled(true); }
    @EventHandler public void death(EntityDeathEvent e) {
        String k = kind(e.getEntity()); if (k == null) return; LivingEntity m = e.getEntity(); Location l = m.getLocation(); World w = l.getWorld(); e.getDrops().clear(); e.setDroppedExp(switch (k) { case "mravenec", "tank" -> 6; case "letadlo" -> 8; case "vojak" -> 2; default -> 0; }); Player p = m.getKiller(); List<ItemStack> g = e.getDrops();
        switch (k) { case "mravenec" -> { if (rnd.nextInt(3) == 0) g.add(SvItems.item("medovec", 1)); if (rnd.nextInt(45) == 0) g.add(SvItems.item("w_kusadla", 1)); g.add(new ItemStack(Material.STRING, rnd.nextInt(2) + 1)); } case "snek" -> { g.add(new ItemStack(Material.SLIME_BALL, 3 + rnd.nextInt(4))); if (rnd.nextInt(3) == 0) g.add(new ItemStack(Material.NAUTILUS_SHELL)); } case "beruska" -> g.add(new ItemStack(Material.RED_DYE, 2)); case "vojak" -> { if (rnd.nextInt(3) == 0) g.add(new ItemStack(Material.EMERALD)); } case "tank" -> { g.add(new ItemStack(Material.IRON_INGOT, 2 + rnd.nextInt(3))); g.add(SvItems.item("drobit", 1)); w.spawnParticle(Particle.EXPLOSION, l, 3, .4, .4, .4, 0); } case "letadlo" -> { g.add(new ItemStack(Material.GUNPOWDER, 2)); g.add(SvItems.item("drobit", 1)); w.spawnParticle(Particle.EXPLOSION, l, 3, .4, .4, .4, 0); w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 1, 1.5f); } case "obcan" -> { if (p != null) heat(p, .5); w.playSound(l, Sound.ENTITY_SLIME_SQUISH, 1, 1.8f); } case "boss_slepice" -> { Boss b = of(m); if (b != null) Bukkit.getScheduler().runTask(pl, () -> { if (bosses.contains(b)) win(b, l); }); } default -> { } }
        if (p != null && k.equals("vojak")) heat(p, .05); Bug b = bugs.remove(m.getUniqueId()); if (b != null) { w.spawnParticle(Particle.POOF, l.add(0, .4, 0), 16, .5, .4, .5, .03); for (ItemDisplay d : b.d) d.remove(); m.remove(); }
    }
    /** beruška: pravý klik = nasednout; WASD, mezerník nahoru */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void sit(PlayerInteractEntityEvent e) { String k = kind(e.getRightClicked()); if (k == null) return; e.setCancelled(true); if (!k.equals("beruska") || e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); if (e.getRightClicked().getPassengers().stream().anyMatch(x -> x instanceof Player)) return; e.getRightClicked().addPassenger(p); U.bar(p, "&fWASD &7= let  &8•  &fmezerník &7= nahoru  &8•  &fShift &7= slézt"); p.playSound(p, Sound.ENTITY_BEE_LOOP, 1, .9f); }
    /** kdo poprvé sebere houbu, dostane nápovědu – zbytek si musí zjistit sám */
    @EventHandler(ignoreCancelled = true) public void pick(EntityPickupItemEvent e) { if (!(e.getEntity() instanceof Player p) || !p.getWorld().getName().equals(SvSurvival.SURV) || p.getPersistentDataContainer().has(HINT)) return; Material m = e.getItem().getItemStack().getType(); if (m != Material.RED_MUSHROOM && m != Material.BROWN_MUSHROOM) return; p.getPersistentDataContainer().set(HINT, PersistentDataType.BYTE, (byte) 1); Bukkit.getScheduler().runTaskLater(pl, () -> { p.playSound(p, Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 1, .6f); U.msg(p, "&d🍄 Houba šeptá: &7„Osm nás do kruhu, stačí v květináčích. &cČerveným&7 hoď něco maličkého, &6hnědým&7 něco obrovského…“"); }, 20); }

    public void command(CommandSender s, String what) {
        if (!(s instanceof Player p)) { s.sendMessage("Jen ve hře. Bossů: " + bosses.size() + ", brouků: " + bugs.size()); return; }
        switch (what) { case "obrov" -> jump(p, OBROV); case "mrnov" -> jump(p, MRNOV); case "domu" -> home(p); case "bota" -> { if (is(p.getWorld()) && big(p.getWorld())) boot(p); } case "boss" -> { if (is(p.getWorld())) summon(p.getLocation().add(8, 0, 0)); } case "poplach" -> heat(p, 5); case "brouci" -> { Location l = ground(p.getLocation().add(5, 1, 0)); if (is(p.getWorld())) { if (big(p.getWorld())) { ant(l); lady(l.clone().add(2, 0, 2)); snail(l.clone().add(0, 0, 4)); } else { tank(l); plane(l.clone().add(0, 6, 0)); soldier(l); citizen(l); } } } default -> ChatFree.send(s, U.c("&7/ss opak obrov | mrnov | domu | boss | bota | poplach | brouci")); }
    }
}
