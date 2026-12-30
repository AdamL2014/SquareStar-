package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.GameManager;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.List;

/** Duel proti botovi. Bot je postava se skinem hráče: pronásleduje, krouží, skáče do kritických úderů, střílí z luku, kryje se štítem a jí jablka. */
public final class BotDuel extends Duels implements Listener {
    public enum Level {
        LEHKY("Lehký", "Pomalý a často mine. Na trénink", .17, 26, .55, 4, 0, 0, 0, 0), STREDNI("Střední", "Krouží kolem tebe a umí luk", .22, 17, .75, 5.5, .4, 1, 9, 0),
        TEZKY("Těžký", "Rychlý, kritické údery a jablka", .265, 13, .9, 7, .8, 2, 5, .25), EXPERT("Expert", "Skoro nemine a kryje se štítem", .285, 11, .97, 7.5, 1, 3, 2, .6);
        public final String title, info; final double speed, hit, dmg, strafe, spread, block; final int pause, apples;
        Level(String t, String i, double speed, int pause, double hit, double dmg, double strafe, int apples, double spread, double block) { title = t; info = i; this.speed = speed; this.pause = pause; this.hit = hit; this.dmg = dmg; this.strafe = strafe; this.apples = apples; this.spread = spread; this.block = block; }
    }
    private final Level lv; private Mannequin bot; private BukkitTask ai; private int botWins, cool, stun, eat, apples, side = 1, turn, aim, shield, t; private boolean over;

    public BotDuel(GameManager gm, int slot, Level lv) { super(gm, slot); this.lv = lv; practice = true; Bukkit.getPluginManager().registerEvents(this, pl); ai = Bukkit.getScheduler().runTaskTimer(pl, this::think, 1, 1); }

    private Player foe() { return players.isEmpty() ? null : players.get(0); }
    private String name() { return "Bot " + lv.title; }
    @Override protected String scoreLine() { Player p = foe(); return (p == null ? "?" : p.getName() + " " + wins.getOrDefault(p, 0)) + "  ⚔  " + name() + " " + botWins; }
    @Override protected String status(Player p) { return "&6Kolo " + round + " &8| &f" + scoreLine() + (bot != null && bot.isValid() ? " &8| &c❤ " + (int) Math.ceil(bot.getHealth()) : ""); }

    @Override protected void newRound() {
        if (state != State.RUNNING || over) return; super.newRound(); Player p = foe(); if (p == null) return;
        if (bot != null) bot.remove(); cool = 10; stun = eat = shield = aim = 0; apples = lv.apples;
        bot = w.spawn(side(1), Mannequin.class, m -> {
            m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile())); m.setImmovable(false); m.setPersistent(false); m.setDescription(null); m.customName(U.c("&b🤖 " + name())); m.setCustomNameVisible(true);
            var g = m.getAttribute(Attribute.GRAVITY); var pg = p.getAttribute(Attribute.GRAVITY); if (g != null && pg != null) g.setBaseValue(pg.getBaseValue());
            var e = m.getEquipment(); boolean ax = lv == Level.EXPERT; e.setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD)); if (lv.block > 0) e.setItemInOffHand(new ItemStack(Material.SHIELD));
            e.setHelmet(new ItemStack(Material.IRON_HELMET)); e.setChestplate(new ItemStack(ax ? Material.DIAMOND_CHESTPLATE : Material.IRON_CHESTPLATE)); e.setLeggings(new ItemStack(Material.IRON_LEGGINGS)); e.setBoots(new ItemStack(Material.IRON_BOOTS)); });
        spawned.add(bot);
    }

    // ---------------- hlava bota ----------------
    private void think() {
        Player p = foe(); if (state != State.RUNNING || locked || over || p == null || bot == null || !bot.isValid() || !alive.contains(p)) return;
        t++; if (cool > 0) cool--; if (stun > 0) stun--; if (turn > 0) turn--; if (shield > 0 && --shield == 0) bot.clearActiveItem();
        Location b = bot.getLocation(); Vector to = p.getLocation().toVector().subtract(b.toVector()); double dist = Math.hypot(to.getX(), to.getZ()), dy = to.getY(); Vector dir = to.clone().setY(0); if (dir.lengthSquared() < .001) dir = new Vector(1, 0, 0); dir.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ())), pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(.5, dist))); bot.setRotation(yaw, pitch); bot.setBodyYaw(yaw);
        if (b.getY() < oy - 3) { bot.teleport(side(1)); return; }
        boolean sees = bot.hasLineOfSight(p), ground = bot.isOnGround();
        // jablko: na chvilku couvá a jí
        if (eat > 0) { if (eat % 5 == 0) w.playSound(b, Sound.ENTITY_GENERIC_EAT, .6f, 1); if (--eat == 0) { bot.setHealth(Math.min(20, bot.getHealth() + 8)); bot.getEquipment().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD)); w.spawnParticle(Particle.HEART, b.clone().add(0, 2.1, 0), 3, .3, .1, .3, 0); } }
        else if (apples > 0 && bot.getHealth() < 8 && dist > 3.4) { apples--; eat = 30; bot.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_APPLE)); }
        // luk na dálku
        if (eat == 0 && lv.spread > 0 && dist > 8 && sees) { if (aim++ == 0) bot.getEquipment().setItemInMainHand(new ItemStack(Material.BOW)); if (aim >= 28) { aim = 0; Location from = b.clone().add(0, 1.5, 0).add(dir.clone().multiply(.6)); Vector v = p.getLocation().add(0, 1.1 + (earth ? dist * dist * .0028 : 0), 0).toVector().subtract(from.toVector());
                Arrow a = w.spawnArrow(from, v, 2.4f, (float) lv.spread); a.setShooter(bot); a.setDamage(1.6); a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED); spawned.add(a); w.playSound(b, Sound.ENTITY_ARROW_SHOOT, 1, 1); } }
        else if (aim > 0) { aim = 0; bot.getEquipment().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD)); }
        // pohyb: k hráči, zblízka krouží; před sloupem uhne do strany
        if (stun == 0) {
            if (t % 25 == 0 && rnd.nextInt(3) == 0) side = -side;
            Vector s = new Vector(-dir.getZ() * side, 0, dir.getX() * side); double fwd = eat > 0 ? -.8 : dist > 2.7 ? 1 : dist < 1.6 ? -.5 : .1; Vector go = dir.clone().multiply(fwd).add(s.multiply(dist < 5 ? lv.strafe * .75 : lv.strafe * .15));
            if (go.lengthSquared() > .01) { go.normalize(); if (turn > 0 || wall(b, go)) { if (turn == 0) { turn = 9; if (rnd.nextBoolean()) side = -side; } go.rotateAroundY(side * 1.15); }
                double sp = lv.speed * (eat > 0 || aim > 0 || shield > 0 ? .45 : 1); Vector v = bot.getVelocity(); double k = ground ? 1 : .25; v.setX(v.getX() * (1 - k) + go.getX() * sp * k); v.setZ(v.getZ() * (1 - k) + go.getZ() * sp * k);
                if (ground && dist < 3.6 && dist > 1.5 && cool <= 6 && lv.strafe > .5 && earth && rnd.nextInt(5) == 0) v.setY(.42); bot.setVelocity(v); }
        }
        // štít, když hráč může udeřit a bot ještě ne
        if (shield == 0 && eat == 0 && lv.block > 0 && cool > 5 && dist < 4 && p.getAttackCooldown() > .8 && t % 6 == 0 && rnd.nextDouble() < lv.block * .5) { shield = 12; bot.startUsingItem(EquipmentSlot.OFF_HAND); }
        // úder
        if (cool == 0 && eat == 0 && dist < 3 && Math.abs(dy) < 2.4 && sees) {
            if (shield > 0) { shield = 0; bot.clearActiveItem(); } cool = lv.pause + rnd.nextInt(4); bot.swingMainHand();
            if (rnd.nextDouble() > lv.hit) { w.playSound(b, Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1, 1); return; }
            boolean crit = !ground && bot.getVelocity().getY() < 0; p.damage(lv.dmg * (crit ? 1.4 : 1), bot); w.playSound(b, crit ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_STRONG, 1, 1); if (crit) w.spawnParticle(Particle.CRIT, p.getLocation().add(0, 1.2, 0), 12, .3, .4, .3, .2);
        }
    }
    private boolean wall(Location b, Vector go) { Location a = b.clone().add(go.clone().multiply(.8)); return a.getBlock().getType().isSolid() || a.add(0, 1, 0).getBlock().getType().isSolid(); }

    // ---------------- zásahy ----------------
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void hurt(EntityDamageEvent e) {
        if (bot == null || e.getEntity() != bot) return;
        if (state != State.RUNNING || locked || e.getCause() == EntityDamageEvent.DamageCause.FALL) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent d) { Entity a = d.getDamager() instanceof Projectile q && q.getShooter() instanceof Entity s ? s : d.getDamager(); if (a != foe()) { e.setCancelled(true); return; } }
        if (e.getFinalDamage() > 0) stun = 7;
        if (e.getFinalDamage() < bot.getHealth()) return;
        e.setCancelled(true); Player p = foe(); int s = wins.merge(p, 1, Integer::sum); w.spawnParticle(Particle.POOF, bot.getLocation().add(0, 1, 0), 30, .3, .6, .3, .05); w.playSound(bot.getLocation(), Sound.ENTITY_PLAYER_DEATH, 1, 1); bot.remove(); round(p.getName(), s);
    }
    @EventHandler public void dead(EntityDeathEvent e) { if (bot != null && e.getEntity() == bot) { e.getDrops().clear(); e.setDroppedExp(0); } }
    @Override public void onDeath(Player p, Player killer) { if (locked || over || !alive.contains(p)) return; p.setHealth(1); botWins++; round(name(), botWins); }
    private void round(String who, int s) {
        locked = true; Player p = foe(); if (p == null) return; p.setInvulnerable(true); broadcast("&6" + who + " &evyhrál kolo &7(" + scoreLine() + "&7)"); U.sound(p, s > 0 && who.equals(p.getName()) ? Sound.ENTITY_PLAYER_LEVELUP : Sound.BLOCK_NOTE_BLOCK_BASS, 1.1f);
        if (s >= WIN) { over = true; boolean mine = !who.equals(name()); Bukkit.getScheduler().runTaskLater(pl, () -> { p.setInvulnerable(false); if (state == State.RUNNING) end(mine ? List.of(p) : List.of()); }, 25); }
        else Bukkit.getScheduler().runTaskLater(pl, this::newRound, 50);
    }
    @Override protected void timeUp() { Player p = foe(); over = true; end(p != null && wins.getOrDefault(p, 0) > botWins ? List.of(p) : List.of()); }
    @Override protected String nobody() { return botWins >= WIN ? name() : super.nobody(); }
    @Override protected void checkWin() { }
    @Override protected void onDestroy() { super.onDestroy(); over = true; if (ai != null) ai.cancel(); if (bot != null) bot.remove(); HandlerList.unregisterAll(this); }
}
