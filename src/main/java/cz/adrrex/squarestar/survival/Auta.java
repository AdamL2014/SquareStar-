package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * Auta do pravěkého parku: džíp a vyhlídkové auto pro 4 lidi. Ve světě je z auta uložený jen neviditelný stojan (s druhem a majitelem),
 * karoserie, kola, volant a sedačky se k němu vytvoří znovu po každém načtení. Jede se po skutečném povrchu: auto se naklání podle kol a vyjede schod.
 */
public final class Auta implements Listener {
    static Auta I; private static final String TAG = "ss_auto"; private static final NamespacedKey KIND = U.key("auto_druh"), OWN = U.key("auto_kdo"), YAW = U.key("auto_yaw");
    private static final float S = 1.6f, PX = S / 16; private static final double WB = 28.5 * PX, HW = 8.5 * PX;
    private static final class C { ArmorStand root; ItemDisplay body, wheel; final ItemDisplay[] w = new ItemDisplay[4]; final ArmorStand[] seat = new ArmorStand[4]; Interaction hit; String kind; UUID own; double x, y, z, vy, a, speed, pitch, roll, steer, spin; int t, horn, snd; boolean on, still; final Map<UUID, Block> lamp = new HashMap<>(); }
    private final SquareStar pl; private final SvSurvival sv; private final Map<UUID, C> all = new HashMap<>();
    Auta(SquareStar pl, SvSurvival sv) {
        I = this; this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, () -> { for (C c : new ArrayList<>(all.values())) tick(c); }, 40, 1);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (ArmorStand e : w.getEntitiesByClass(ArmorStand.class)) load(e); }, 45);
    }
    // ---------------- vznik a zánik ----------------
    @EventHandler public void add(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { if (e.getEntity() instanceof ArmorStand a && a.getScoreboardTags().contains(TAG)) Bukkit.getScheduler().runTask(pl, () -> load(a)); }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { C c = all.get(e.getEntity().getUniqueId()); if (c != null) hide(c); }
    private void load(ArmorStand a) {
        if (!a.isValid() || !a.getScoreboardTags().contains(TAG) || all.containsKey(a.getUniqueId())) return; var d = a.getPersistentDataContainer(); C c = new C(); c.root = a; c.kind = d.getOrDefault(KIND, PersistentDataType.STRING, "auto_dzip"); c.own = UUID.fromString(d.get(OWN, PersistentDataType.STRING)); c.a = d.getOrDefault(YAW, PersistentDataType.DOUBLE, 0.0);
        Location l = a.getLocation(); c.x = l.getX(); c.y = l.getY(); c.z = l.getZ(); all.put(a.getUniqueId(), c); c.body = part(c, c.kind + "_telo"); c.wheel = part(c, "auto_volant"); for (int i = 0; i < 4; i++) { c.w[i] = part(c, "auto_kolo"); c.seat[i] = stand(seatAt(c, i), false); c.seat[i].addScoreboardTag("ss_autosed"); }
        c.hit = l.getWorld().spawn(l, Interaction.class, i -> { i.setInteractionWidth(3.2f); i.setInteractionHeight(2.1f); i.setPersistent(false); i.setResponsive(true); i.addScoreboardTag("ss_autohit"); }); pose(c, 0);
    }
    private ItemDisplay part(C c, String m) { ItemDisplay d = c.root.getWorld().spawn(c.root.getLocation(), ItemDisplay.class, x -> { x.setItemStack(SvBlocks.model(m)); x.setPersistent(false); x.setViewRange(2.5f); x.setShadowRadius(0); x.addScoreboardTag("ss_autodil"); }); c.root.addPassenger(d); return d; }
    private static ArmorStand stand(Location l, boolean keep) { return l.getWorld().spawn(l, ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setGravity(false); s.setInvulnerable(true); s.setSilent(true); s.setBasePlate(false); s.setCanTick(false); s.setPersistent(keep); }); }
    private void hide(C c) { all.remove(c.root.getUniqueId()); for (Entity e : new Entity[]{c.body, c.wheel, c.hit}) if (e != null) e.remove(); for (int i = 0; i < 4; i++) { if (c.w[i] != null) c.w[i].remove(); if (c.seat[i] != null) { c.seat[i].eject(); c.seat[i].remove(); } } dark(c); }
    private void remove(C c) { hide(c); c.root.remove(); }
    public void shutdown() { for (C c : new ArrayList<>(all.values())) { if (c.root.getWorld().getName().equals(SvSurvival.DINO)) { Player p = Bukkit.getPlayer(c.own); remove(c); if (p != null) back(p, c); } else hide(c); } }
    private static void back(Player p, C c) { for (ItemStack x : p.getInventory().addItem(SvItems.item(c.kind, 1)).values()) p.getWorld().dropItem(p.getLocation(), x); }

    @EventHandler(priority = EventPriority.HIGH) public void put(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return; String id = SvItems.id(e.getItem()); if (!"auto_dzip".equals(id) && !"auto_vyhlidka".equals(id)) return; e.setCancelled(true); Player p = e.getPlayer(); if (e.getAction() == Action.RIGHT_CLICK_AIR) { U.bar(p, "&7Klikni na zem a auto postavíš"); return; }
        if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&cAuto jezdí jen v survivalu"); return; } Location l = e.getClickedBlock().getLocation().add(.5, 1, .5); if (sv.life.denied(p, l)) { U.bar(p, "&c🏡 Tady stavět nemůžeš"); return; } if (all.values().stream().filter(c -> c.own.equals(p.getUniqueId())).count() >= 3) { U.bar(p, "&cVenku můžeš mít nejvýš 3 auta"); return; }
        double a = Math.toRadians(p.getYaw()); for (double f = -2.1; f <= 2.1; f += .6) for (double s = -.9; s <= .9; s += .9) for (int h = 0; h < 3; h++) { Block b = l.clone().add(-Math.sin(a) * f - Math.cos(a) * s, h == 0 ? .6 : h * .9, Math.cos(a) * f - Math.sin(a) * s).getBlock(); if (h > 0 && !b.isPassable()) { U.bar(p, "&cTady je na auto málo místa"); return; } }
        if (p.getGameMode() != GameMode.CREATIVE) e.getItem().setAmount(e.getItem().getAmount() - 1); p.swingMainHand(); ArmorStand r = l.getWorld().spawn(l, ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setGravity(false); s.setInvulnerable(true); s.setSilent(true); s.setBasePlate(false); s.setCanTick(false); s.setPersistent(true); s.addScoreboardTag(TAG);
            var d = s.getPersistentDataContainer(); d.set(KIND, PersistentDataType.STRING, id); d.set(OWN, PersistentDataType.STRING, p.getUniqueId().toString()); d.set(YAW, PersistentDataType.DOUBLE, a); }); load(r);
        l.getWorld().playSound(l, Sound.BLOCK_ANVIL_PLACE, .4f, .7f); U.msg(p, "&a🚙 Auto stojí! &7Pravý klik = nasedneš, &fWSAD &7= jízda, &fCtrl &7= turbo, &fmezerník &7= klakson, &fShift + klik &7= schováš si ho zpátky");
    }
    private C of(Entity h) { for (C c : all.values()) if (c.hit == h) return c; return null; }
    @EventHandler(priority = EventPriority.HIGH) public void enter(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction h) || !h.getScoreboardTags().contains("ss_autohit")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); C c = of(h); if (c == null || p.isInsideVehicle()) return; boolean mine = c.own.equals(p.getUniqueId()) || SvLife.bypass(p);
        if (p.isSneaking()) { if (!mine) { U.bar(p, "&7Schovat auto může jen majitel"); return; } for (ArmorStand s : c.seat) if (!s.getPassengers().isEmpty()) { U.bar(p, "&7V autě ještě někdo sedí"); return; } remove(c); back(p, c); p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, .7f); return; }
        Player o = Bukkit.getPlayer(c.own); boolean drive = mine || o != null && pl.friends.are(p, o); for (int i = drive ? 0 : 1; i < 4; i++) if (c.seat[i].getPassengers().isEmpty()) { c.seat[i].addPassenger(p); p.setRotation((float) Math.toDegrees(c.a), 5); if (i == 0) { c.on = true; c.snd = 24; Zvuk.at(p.getLocation(), "park.start", SoundCategory.NEUTRAL, .9f, 1, 26, null); } U.bar(p, i == 0 ? "&fWSAD &7= jízda  &8•  &fCtrl &7= turbo  &8•  &fmezerník &7= klakson  &8•  &fShift &7= vystoupit" : "&7Jedeš jako spolujezdec  &8•  &fShift &7= vystoupit"); return; }
        U.bar(p, drive ? "&7Auto je plné" : "&7Místo vzadu je plné a řídit může jen majitel a jeho přátelé");
    }
    @EventHandler public void hitCar(EntityDamageByEntityEvent e) { if (e.getEntity() instanceof Interaction h && h.getScoreboardTags().contains("ss_autohit")) e.setCancelled(true); }
    @EventHandler public void exit(EntityDismountEvent e) {
        if (!(e.getDismounted() instanceof ArmorStand s) || !s.getScoreboardTags().contains("ss_autosed") || !(e.getEntity() instanceof Player p)) return; C c = null; for (C q : all.values()) for (ArmorStand x : q.seat) if (x == s) c = q; if (c == null) return; C f = c; Block l = c.lamp.remove(p.getUniqueId()); if (l != null) p.sendBlockChange(l.getLocation(), l.getBlockData()); if (c.seat[0] == s) { c.on = false; save(c); }
        World w = s.getWorld(); Bukkit.getScheduler().runTask(pl, () -> { if (!p.isValid() || p.isDead() || p.isInsideVehicle() || p.getWorld() != w || p.getLocation().distanceSquared(new Location(w, f.x, f.y, f.z)) > 16) return;
            for (double[] o : new double[][]{{1.8, 0}, {-1.8, 0}, {1.8, -1.5}, {-1.8, -1.5}, {0, -3.2}, {0, 3.2}}) for (double h = 0; h < 2; h += .5) { Location t = at(f, o[0], o[1]).add(0, h + .05, 0); t.setYaw(p.getYaw()); t.setPitch(p.getPitch()); if (!p.collidesAt(t) && t.getBlock().isPassable()) { p.teleport(t); p.setFallDistance(0); return; } } });
    }
    /** z výpravy si majitel auto automaticky odveze */
    @EventHandler public void left(PlayerChangedWorldEvent e) { if (e.getFrom().getName().equals(SvSurvival.DINO)) take(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { Player p = e.getPlayer(); if (p.getVehicle() != null && p.getVehicle().getScoreboardTags().contains("ss_autosed")) p.leaveVehicle(); if (p.getWorld().getName().equals(SvSurvival.DINO)) take(p); }
    private void take(Player p) { for (C c : new ArrayList<>(all.values())) if (c.own.equals(p.getUniqueId()) && c.root.getWorld().getName().equals(SvSurvival.DINO)) { remove(c); back(p, c); U.msg(p, "&7🚙 Auto z pravěku máš zpátky v inventáři."); } }
    private static void save(C c) { c.root.getPersistentDataContainer().set(YAW, PersistentDataType.DOUBLE, c.a); }

    // ---------------- jízda ----------------
    /** místo u auta: s = doprava, f = dopředu (bloky) */
    private static Location at(C c, double s, double f) { return new Location(c.root.getWorld(), c.x - Math.sin(c.a) * f - Math.cos(c.a) * s, c.y, c.z + Math.cos(c.a) * f - Math.sin(c.a) * s); }
    /** výška povrchu pod kolem; NaN = stojí tam moc vysoká překážka */
    private static double ground(World w, double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z); if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        for (int by = (int) Math.floor(y + 1.6); by > y - 4; by--) { Block b = w.getBlockAt(bx, by, bz); if (b.isPassable()) continue; double top = by; for (BoundingBox q : b.getCollisionShape().getBoundingBoxes()) if (x - bx >= q.getMinX() - .01 && x - bx <= q.getMaxX() + .01 && z - bz >= q.getMinZ() - .01 && z - bz <= q.getMaxZ() + .01) top = Math.max(top, by + q.getMaxY()); if (top == by) continue; return top > y + 1.12 ? Double.NaN : top; }
        return y - 4;
    }
    private static boolean solid(Location l) { Block b = l.getBlock(); return !b.isPassable() && !Tag.LEAVES.isTagged(b.getType()); }
    /** {vpředu, vzadu, vlevo, vpravo} nebo null = tudy auto neprojede */
    private static double[] fits(C c) {
        double[] h = new double[4]; for (int i = 0; i < 4; i++) { Location l = at(c, i % 2 == 0 ? HW : -HW, i < 2 ? WB / 2 : -WB / 2); h[i] = ground(l.getWorld(), l.getX(), c.y, l.getZ()); if (Double.isNaN(h[i])) return null; }
        double top = Math.max(c.y, Math.max(Math.max(h[0], h[1]), Math.max(h[2], h[3])) - .5); for (double f : new double[]{2.35, -2.35, 0}) for (double s : new double[]{-.95, 0, .95}) for (double y : new double[]{1.25, 1.95}) { Location l = at(c, s, f); l.setY(top + y); if (solid(l)) return null; }
        return new double[]{Math.max(h[0], h[1]), Math.max(h[2], h[3]), Math.max(h[1], h[3]), Math.max(h[0], h[2])};
    }
    private void tick(C c) {
        if (!c.root.isValid()) { hide(c); return; } Player d = !c.seat[0].getPassengers().isEmpty() && c.seat[0].getPassengers().get(0) instanceof Player q ? q : null; c.t++; if (d == null && Math.abs(c.speed) < .004 && c.still) { c.speed = 0; return; }
        boolean fw = false, bw = false, l = false, r = false, turbo = false, jump = false; if (d != null) { var in = d.getCurrentInput(); fw = in.isForward(); bw = in.isBackward(); l = in.isLeft(); r = in.isRight(); jump = in.isJump(); turbo = in.isSprint(); }
        World w = c.root.getWorld(); boolean water = new Location(w, c.x, c.y + .7, c.z).getBlock().isLiquid(), air = c.vy < -.05; double max = (turbo ? .92 : .62) * (water ? .22 : 1), was = c.speed;
        if (!air) { if (fw) c.speed += c.speed < 0 ? .045 : (max - c.speed) * (turbo ? .034 : .026); else if (bw) c.speed = c.speed > .02 ? c.speed - .05 : Math.max(-.24, c.speed - .012); else c.speed *= .965; if (d == null) c.speed *= .9; if (c.speed > max) c.speed += (max - c.speed) * .1; if (Math.abs(c.speed) < .003) c.speed = 0; if (bw && was > .45 && c.t - c.horn > 16) { c.horn = c.t; Zvuk.at(c.root.getLocation(), "park.brzda", SoundCategory.NEUTRAL, .6f, 1, 26, null); } }
        double want = (r ? 1 : 0) - (l ? 1 : 0); c.steer += (want * .56 / (1 + 1.5 * Math.abs(c.speed)) - c.steer) * .28; if (Math.abs(c.steer) < .002) c.steer = 0;
        double ox = c.x, oy = c.y, oz = c.z, oa = c.a; double[] h = fits(c); double fy = h == null ? c.y : (h[0] + h[1]) / 2;
        if (c.speed != 0) { c.a += c.speed / WB * Math.tan(c.steer); c.x -= Math.sin(c.a) * c.speed; c.z += Math.cos(c.a) * c.speed; double[] n = fits(c);
            if (n == null && h != null) { c.x = ox; c.z = oz; c.a = oa; if (Math.abs(c.speed) > .3) { w.playSound(c.root.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, .7f, .7f); w.spawnParticle(Particle.CRIT, at(c, 0, Math.signum(c.speed) * 2.5).add(0, .8, 0), 14, .5, .3, .5, .2); } c.speed *= -.25; if (Math.abs(c.speed) < .03) c.speed = 0; } else if (n != null) { h = n; fy = (n[0] + n[1]) / 2; } }
        c.spin = (c.spin + (c.speed) / (4.2 * PX)) % (Math.PI * 2);
        if (c.y > fy + .06) { c.vy = Math.max(-1.2, c.vy - .055); if (water) c.vy = Math.max(c.vy, -.08); c.y = Math.max(fy, c.y + c.vy); if (c.y == fy) { if (c.vy < -.45) { w.playSound(c.root.getLocation(), Sound.ENTITY_IRON_GOLEM_STEP, 1, .5f); w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at(c, 0, 0), 8, .8, .1, .8, .01); } c.vy = 0; } } else { c.vy = 0; c.y += (fy - c.y) * .45; if (Math.abs(fy - c.y) < .01) c.y = fy; }
        double tp = h == null || c.vy < -.05 ? c.pitch * .98 : Math.atan2(h[0] - h[1], WB), tr = h == null || c.vy < -.05 ? c.roll * .98 : Math.atan2(h[2] - h[3], HW * 2); c.pitch += (Math.max(-.6, Math.min(.6, tp)) + (was - c.speed) * -.9 - c.pitch) * .3; c.roll += (Math.max(-.45, Math.min(.45, tr)) + c.steer * c.speed * .22 - c.roll) * .3;
        boolean moved = Math.abs(ox - c.x) + Math.abs(oy - c.y) + Math.abs(oz - c.z) + Math.abs(oa - c.a) > 1e-4; c.still = !moved && Math.abs(c.pitch - tp) < .004 && Math.abs(c.roll - tr) < .004; if (c.still && c.speed == 0 && d == null) save(c);
        if (moved) { c.root.teleport(new Location(w, c.x, c.y, c.z), TeleportFlag.EntityState.RETAIN_PASSENGERS); c.hit.teleport(new Location(w, c.x, c.y, c.z)); } for (int i = 0; i < 4; i++) if (moved || c.t % 20 == 0) c.seat[i].teleport(seatAt(c, i), TeleportFlag.EntityState.RETAIN_PASSENGERS); if (moved || !c.still || c.steer != 0 || c.t % 40 == 0) pose(c, 3);
        if (d == null) return; if (jump && c.t - c.horn > 14) { c.horn = c.t; Zvuk.at(c.root.getLocation(), "park.klakson", SoundCategory.NEUTRAL, 1, 1, 60, Sound.EVENT_RAID_HORN); }
        if (--c.snd <= 0) { c.snd = 18; boolean go = Math.abs(c.speed) > .06; for (Player o : w.getPlayers()) if (o.getLocation().distanceSquared(c.root.getLocation()) < 40 * 40 && !Ranks.bedrock(o)) o.playSound(c.root, go ? "squarestar:park.jizda" : "squarestar:park.motor", SoundCategory.NEUTRAL, go ? .75f : .5f, (float) (go ? .72 + Math.abs(c.speed) * .75 : 1)); }
        if (Math.abs(c.speed) > .2 && c.t % 3 == 0 && !water && c.vy == 0) { Block g = new Location(w, c.x, c.y - .3, c.z).getBlock(); if (g.getType().isSolid()) for (double s : new double[]{HW, -HW}) w.spawnParticle(Particle.BLOCK, at(c, s, -WB / 2).add(0, .1, 0), 3, .12, .05, .12, 0, g.getBlockData()); } if (c.t % 5 == 0) w.spawnParticle(Particle.SMOKE, at(c, -.9, -2.4).add(0, .35, 0), 1, .02, .02, .02, .01);
        if (Math.abs(c.speed) > .22) ram(c, d); if (c.t % 4 == 0) { shine(c); if (c.t % 8 == 0) U.bar(d, "&b" + Math.round(Math.abs(c.speed) * 72) + " km/h" + (turbo && fw ? "  &6🔥 turbo" : "")); }
    }
    private void ram(C c, Player d) {
        double v = Math.abs(c.speed); Location n = at(c, 0, Math.signum(c.speed) * 2).add(0, .7, 0); for (Entity e : n.getWorld().getNearbyEntities(n, 1.3, 1.1, 1.3)) { if (!(e instanceof LivingEntity m) || m instanceof ArmorStand || m.isInsideVehicle() || m.isDead() || m instanceof Player p && p.getGameMode() == GameMode.SPECTATOR || m.getNoDamageTicks() > 8) continue;
            String k = Dino.kind(m); boolean big = "d_trex".equals(k) || "d_brachio".equals(k); if (SvArms.foe(d, m) && !m.getScoreboardTags().contains("ss_tame") && (m instanceof Enemy || k != null || !sv.life.denied(d, m.getLocation()))) SvArms.hit(d, m, v * 13); m.setNoDamageTicks(14); if (!big) m.setVelocity(new Vector(-Math.sin(c.a), 0, Math.cos(c.a)).multiply(c.speed * 1.5).setY(.32)); c.speed *= big ? -.3 : .8; n.getWorld().playSound(n, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, .8f, .7f); }
    }
    /** světlomety: posádka vidí před autem světlo (ve světě se nic nemění) */
    private void shine(C c) {
        World w = c.root.getWorld(); long t = w.getTime() % 24000; Location l = at(c, 0, 5.5).add(0, 1, 0); boolean dark = t > 12600 && t < 23400 || l.getBlock().getLightFromSky() < 6; Block b = l.getBlock(); if (!b.getType().isAir()) b = at(c, 0, 3).add(0, 1.2, 0).getBlock(); boolean ok = dark && b.getType().isAir();
        for (ArmorStand s : c.seat) for (Entity e : s.getPassengers()) if (e instanceof Player p) { Block o = c.lamp.get(p.getUniqueId()); if (ok && b.equals(o)) continue; if (o != null) { p.sendBlockChange(o.getLocation(), o.getBlockData()); c.lamp.remove(p.getUniqueId()); } if (ok) { p.sendBlockChange(b.getLocation(), Material.LIGHT.createBlockData()); c.lamp.put(p.getUniqueId(), b); } }
    }
    private void dark(C c) { for (var e : c.lamp.entrySet()) { Player p = Bukkit.getPlayer(e.getKey()); if (p != null && p.getWorld() == e.getValue().getWorld()) p.sendBlockChange(e.getValue().getLocation(), e.getValue().getBlockData()); } c.lamp.clear(); }

    // ---------------- vzhled ----------------
    private static Quaternionf rot(C c) { return new Quaternionf().rotateY((float) -c.a).rotateX((float) -c.pitch).rotateZ((float) c.roll); }
    /** bod modelu (pixely, předek = -z) ve světě vůči stojanu; ItemDisplay kreslí model otočený, proto minus u X a Z */
    private static Vector3f pt(Quaternionf q, double x, double y, double z) { return q.transform(new Vector3f((float) (-x * PX), (float) (y * PX), (float) (-z * PX))); }
    private static Location seatAt(C c, int i) { Vector3f v = pt(rot(c), i % 2 == 0 ? -4.1 : 4.1, 6.9, i < 2 ? 1 : 10.7); return new Location(c.root.getWorld(), c.x + v.x, c.y + v.y, c.z + v.z, (float) Math.toDegrees(c.a), 0); }
    private static void set(ItemDisplay d, Vector3f p, Quaternionf q, int dur) { if (!d.isValid()) return; d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(new Transformation(p, q, new Vector3f(S), new Quaternionf())); }
    private static void pose(C c, int dur) {
        Quaternionf q = rot(c); set(c.body, pt(q, 0, 8, 0), q, dur); set(c.wheel, pt(q, -4.1, 11, -3.4), new Quaternionf(q).rotateX(.45f).rotateZ((float) (c.steer * 3)), dur);
        for (int i = 0; i < 4; i++) { Quaternionf w = new Quaternionf(q); if (i < 2) w.rotateY((float) -c.steer); w.rotateX((float) c.spin); set(c.w[i], pt(q, i % 2 == 0 ? -8.5 : 8.5, 4.3, i < 2 ? -14.5 : 14), w, dur); }
    }
}
