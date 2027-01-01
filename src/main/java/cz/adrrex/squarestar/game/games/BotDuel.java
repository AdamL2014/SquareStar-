package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.PvpRank;
import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.GameManager;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/** Souboj proti botovi ve všech módech. Bot má stejné brnění jako hráč, pronásleduje, krouží, střílí z luku, háže lektvary, jí jablka a v Sumu se drží dál od kraje. */
public final class BotDuel extends Duels {
    public enum Level {
        LEHKY("Lehký", "Pomalý a často mine. Na trénink", .17, 26, .55, 4, 0, 0, 14, 0), STREDNI("Střední", "Krouží kolem tebe a umí luk", .22, 17, .75, 5.5, .4, 1, 9, 0),
        TEZKY("Těžký", "Rychlý, kritické údery a jablka", .265, 13, .9, 7, .8, 2, 5, .25), EXPERT("Expert", "Skoro nemine a kryje se štítem", .285, 11, .97, 7.5, 1, 3, 2, .6);
        public final String title, info; final double speed, hit, dmg, strafe, spread, block; final int pause, apples;
        Level(String t, String i, double speed, int pause, double hit, double dmg, double strafe, int apples, double spread, double block) { title = t; info = i; this.speed = speed; this.pause = pause; this.hit = hit; this.dmg = dmg; this.strafe = strafe; this.apples = apples; this.spread = spread; this.block = block; }
    }
    private final Level lv; private Mannequin bot; private final BukkitTask ai; private final Perf me = new Perf(); private int botWins, cool, stun, eat, apples, pots, side = 1, turn, aim, shield, stuck, t; private boolean over;

    public BotDuel(GameManager gm, int slot, PvpMode m, Level lv) { super(gm, slot, m); this.lv = lv; practice = true; ai = Bukkit.getScheduler().runTaskTimer(pl, this::think, 1, 1); }

    private Player foe() { return players.isEmpty() ? null : players.get(0); }
    private String name() { return "Bot " + lv.title; }
    private boolean bow() { return mode == PvpMode.KLASIK || mode == PvpMode.UHC || mode == PvpMode.OP || mode == PvpMode.LUK; }
    private ItemStack weapon() { return new ItemStack(switch (mode) { case KLASIK -> Material.IRON_SWORD; case SUMO -> Material.AIR; case LUK -> Material.BOW; case SEKERA -> Material.DIAMOND_AXE; default -> Material.DIAMOND_SWORD; }); }
    @Override protected Perf perf(Entity e) { return e == bot ? me : super.perf(e); }
    @Override protected String scoreLine() { Player p = foe(); if (p == null) return "?"; return goal() > 1 ? p.getName() + " " + wins.getOrDefault(p, 0) + "  ⚔  " + name() + " " + botWins : boxing() ? p.getName() + " " + perf(p).hits + "  ⚔  " + name() + " " + me.hits : p.getName() + "  ⚔  " + name(); }
    @Override protected String status(Player p) { return super.status(p) + (bot != null && bot.isValid() && !mode.noDamage() ? " &8| &cBot ❤ " + (int) Math.ceil(bot.getHealth() / 2) : ""); }
    @Override protected String foeName(Player p) { return name(); }
    @Override protected int foeWins(Player p) { return botWins; }
    @Override protected int foeHits(Player p) { return me.hits; }
    @Override protected List<String> rows() { List<String> l = new ArrayList<>(super.rows()); l.add(row(name(), me)); return l; }

    @Override protected void newRound() {
        if (state != State.RUNNING || over) return; super.newRound(); Player p = foe(); if (p == null) return;
        if (bot != null) bot.remove(); cool = 10; stun = eat = shield = aim = stuck = 0; me.combo = 0; apples = mode == PvpMode.KLASIK || mode == PvpMode.UHC || mode == PvpMode.OP || mode == PvpMode.KOMBO ? lv.apples : 0; pots = mode == PvpMode.LEKTVARY ? 5 + lv.ordinal() * 5 : 0;
        bot = w.spawn(side(1), Mannequin.class, m -> {
            m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile())); m.setImmovable(false); m.setPersistent(false); m.setDescription(null); m.customName(U.c("&b🤖 " + name())); m.setCustomNameVisible(true);
            var g = m.getAttribute(Attribute.GRAVITY); var pg = p.getAttribute(Attribute.GRAVITY); if (g != null && pg != null) g.setBaseValue(pg.getBaseValue()); if (mode == PvpMode.KOMBO) m.setMaximumNoDamageTicks(3);
            var e = m.getEquipment(); e.setArmorContents(mode.armor(false)); e.setItemInMainHand(weapon()); if (mode == PvpMode.SEKERA) e.setItemInOffHand(new ItemStack(Material.SHIELD)); });
        spawned.add(bot);
    }

    // ---------------- hlava bota ----------------
    private void think() {
        Player p = foe(); if (state != State.RUNNING || locked || over || p == null || bot == null || !bot.isValid() || !alive.contains(p)) return;
        t++; if (cool > 0) cool--; if (stun > 0) stun--; if (turn > 0) turn--; if (shield > 0 && --shield == 0) bot.clearActiveItem();
        Location b = bot.getLocation(); Vector to = p.getLocation().toVector().subtract(b.toVector()); double dist = Math.hypot(to.getX(), to.getZ()), dy = to.getY(); Vector dir = to.clone().setY(0); if (dir.lengthSquared() < .001) dir = new Vector(1, 0, 0); dir.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ())), pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(.5, dist))); bot.setRotation(yaw, pitch); bot.setBodyYaw(yaw);
        Vector mid = new Vector(ox + .5 - b.getX(), 0, oz + .5 - b.getZ()); double out = mid.length();
        if (b.getY() < oy - 3) { if (plate()) lost(); else bot.teleport(side(1)); return; }
        boolean sees = bot.hasLineOfSight(p), ground = bot.isOnGround(), archer = mode == PvpMode.LUK;
        // lektvar léčení: hodí si ho pod nohy
        if (pots > 0 && bot.getHealth() < 9 && t % 12 == 0) { pots--; bot.setHealth(Math.min(20, bot.getHealth() + 8)); w.playSound(b, Sound.ENTITY_SPLASH_POTION_BREAK, 1, 1); w.spawnParticle(Particle.BLOCK, b.clone().add(0, .3, 0), 20, .5, .1, .5, Material.RED_STAINED_GLASS.createBlockData()); w.spawnParticle(Particle.HEART, b.clone().add(0, 2.1, 0), 3, .3, .1, .3, 0); bot.swingMainHand(); cool = Math.max(cool, 8); }
        // jablko: na chvilku couvá a jí
        if (eat > 0) { if (eat % 5 == 0) w.playSound(b, Sound.ENTITY_GENERIC_EAT, .6f, 1); if (--eat == 0) { bot.setHealth(Math.min(20, bot.getHealth() + 8)); bot.getEquipment().setItemInMainHand(weapon()); w.spawnParticle(Particle.HEART, b.clone().add(0, 2.1, 0), 3, .3, .1, .3, 0); } }
        else if (apples > 0 && bot.getHealth() < 8 && dist > 3.4) { apples--; eat = 30; bot.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_APPLE)); }
        // luk na dálku
        if (eat == 0 && bow() && (archer || lv != Level.LEHKY) && dist > (archer ? 1 : 8) && sees) { if (aim++ == 0) { bot.getEquipment().setItemInMainHand(new ItemStack(Material.BOW)); bot.startUsingItem(EquipmentSlot.HAND); } if (aim >= (archer ? 22 + lv.pause : 28)) { aim = 0; bot.clearActiveItem(); Location from = b.clone().add(0, 1.5, 0).add(dir.clone().multiply(.6)); Vector v = p.getLocation().add(0, 1.1 + (earth ? dist * dist * .0028 : 0), 0).toVector().subtract(from.toVector()); if (lv.ordinal() >= 2) v.add(p.getVelocity().setY(0).multiply(dist / 2.4));
                Arrow a = w.spawnArrow(from, v, 2.4f, (float) lv.spread); a.setShooter(bot); a.setDamage(1.6); a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED); spawned.add(a); w.playSound(b, Sound.ENTITY_ARROW_SHOOT, 1, 1); } }
        else if (aim > 0) { aim = 0; bot.clearActiveItem(); bot.getEquipment().setItemInMainHand(weapon()); }
        // pohyb: k hráči, zblízka krouží; před překážkou uhne do strany nebo ji přeskočí
        if (stun == 0) {
            if (t % 25 == 0 && rnd.nextInt(3) == 0) side = -side;
            Vector s = new Vector(-dir.getZ() * side, 0, dir.getX() * side); double fwd = archer ? (dist < 9 ? -.9 : dist > 15 ? 1 : .05) : eat > 0 ? -.8 : dist > 2.7 ? 1 : dist < 1.6 ? -.5 : .1; Vector go = dir.clone().multiply(fwd).add(s.multiply(archer ? .6 + lv.strafe * .4 : dist < 5 ? lv.strafe * .75 : lv.strafe * .15));
            double edge = plate() ? SR - 1 - lv.ordinal() * .5 : R - 2.5; if (out > edge && go.dot(mid) < 0) { side = -side; go = plate() && dist < 3 ? mid.clone().normalize().multiply(.6).add(dir.clone().multiply(.4)) : mid.clone().normalize().add(s.multiply(.6)); }
            if (go.lengthSquared() > .01) { go.normalize(); boolean w1 = wall(b, go); if (turn > 0 || w1) { if (w1) dig(b, go); if (w1 && ground && mode.build() && rnd.nextInt(3) == 0) bot.setVelocity(bot.getVelocity().setY(.42)); if (turn == 0) { turn = 9; if (rnd.nextBoolean()) side = -side; } if (!mode.build()) go.rotateAroundY(side * 1.15); } else stuck = 0;
                double sp = lv.speed * (mode == PvpMode.BOXING ? 1.25 : 1) * (eat > 0 || aim > 0 && !archer || shield > 0 ? .45 : archer ? .8 : 1); Vector v = bot.getVelocity(); double k = ground ? 1 : .25; v.setX(v.getX() * (1 - k) + go.getX() * sp * k); v.setZ(v.getZ() * (1 - k) + go.getZ() * sp * k);
                if (ground && dist < 3.6 && dist > 1.5 && cool <= 6 && lv.strafe > .5 && earth && !mode.noDamage() && rnd.nextInt(5) == 0) v.setY(.42); bot.setVelocity(v); }
        }
        if (archer) return;
        // štít, když hráč může udeřit a bot ještě ne
        if (shield == 0 && eat == 0 && mode == PvpMode.SEKERA && lv.block > 0 && cool > 5 && dist < 4 && p.getAttackCooldown() > .8 && t % 6 == 0 && rnd.nextDouble() < lv.block * .5) { shield = 12; bot.startUsingItem(EquipmentSlot.OFF_HAND); }
        // úder
        if (cool == 0 && eat == 0 && aim == 0 && dist < 3 && Math.abs(dy) < 2.4 && sees) {
            if (shield > 0) { shield = 0; bot.clearActiveItem(); } cool = (mode == PvpMode.KOMBO ? lv.pause / 3 + 1 : Math.max(10, lv.pause)) + rnd.nextInt(4); bot.swingMainHand();
            if (rnd.nextDouble() > lv.hit) { w.playSound(b, Sound.ENTITY_PLAYER_ATTACK_NODAMAGE, 1, 1); return; }
            boolean crit = !ground && bot.getVelocity().getY() < 0 && !mode.noDamage(); double d = mode.noDamage() ? .01 : lv.dmg * switch (mode) { case KOMBO, LEKTVARY, OP -> 1.45; case UHC, SEKERA, PALCAT -> 1.2; default -> 1; }; p.damage(d * (crit ? 1.4 : 1), bot); w.playSound(b, crit ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_STRONG, 1, 1); if (crit) w.spawnParticle(Particle.CRIT, p.getLocation().add(0, 1.2, 0), 12, .3, .4, .3, .2);
        }
    }
    private boolean wall(Location b, Vector go) { Location a = b.clone().add(go.clone().multiply(.8)); return a.getBlock().getType().isSolid() || a.add(0, 1, 0).getBlock().getType().isSolid(); }
    /** v UHC si bot prokope cestu přes bloky, které hráč postavil */
    private void dig(Location b, Vector go) { if (!mode.build() || ++stuck < 30 - lv.ordinal() * 6) return; stuck = 0; Location a = b.clone().add(go.clone().multiply(.8)); for (int y = 0; y < 2; y++) { Block q = a.clone().add(0, y, 0).getBlock(); Player p = foe(); if (q.getType().isSolid() && p != null && canBreak(p, q)) { w.playEffect(q.getLocation(), Effect.STEP_SOUND, q.getType()); q.setType(Material.AIR); bot.swingMainHand(); return; } } }

    // ---------------- zásahy ----------------
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void hurt(EntityDamageEvent e) {
        if (bot == null) return;
        if (e.getEntity() == foe() && e instanceof EntityDamageByEntityEvent d && source(d) == bot) { if (!struck(foe(), bot, d)) e.setCancelled(true); return; }
        if (e.getEntity() != bot) return; if (state != State.RUNNING || locked || e.getCause() == EntityDamageEvent.DamageCause.FALL) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent d) { if (source(d) != foe() || !struck(bot, foe(), d)) { e.setCancelled(true); return; } if (mode.noDamage()) e.setDamage(0); stun = mode == PvpMode.KOMBO ? 5 : plate() ? 18 - lv.ordinal() * 3 : 8; if (aim > 0 && mode != PvpMode.LUK) aim = 1; }
        if (e.getFinalDamage() < bot.getHealth()) return; e.setCancelled(true); lost();
    }
    private static Entity source(EntityDamageByEntityEvent d) { return d.getDamager() instanceof Projectile q && q.getShooter() instanceof Entity s ? s : d.getDamager(); }
    private void lost() { Player p = foe(); if (p == null || locked) return; int s = wins.merge(p, 1, Integer::sum); fall(bot.getLocation()); bot.remove(); round(p.getName(), s, true); }
    @Override protected void boxed(LivingEntity a, LivingEntity v) { if (locked) return; if (a == bot) { botWins++; round(name(), botWins, false); } else lost(); }
    @EventHandler public void dead(EntityDeathEvent e) { if (bot != null && e.getEntity() == bot) { e.getDrops().clear(); e.setDroppedExp(0); } }
    @Override public void onDeath(Player p, Player killer) { if (locked || over || !alive.contains(p)) return; fall(p.getLocation()); p.setHealth(mode.noDamage() ? p.getHealth() : 1); p.setFireTicks(0); botWins++; round(name(), botWins, false); }
    private void round(String who, int s, boolean mine) {
        locked = true; Player p = foe(); if (p == null) return; p.setInvulnerable(true); U.sound(p, mine ? Sound.ENTITY_PLAYER_LEVELUP : Sound.BLOCK_NOTE_BLOCK_BASS, 1.1f);
        if (s >= goal()) { over = true; if (!mine) { p.getInventory().clear(); p.setGameMode(GameMode.SPECTATOR); if (p.getLocation().getY() < oy - 2) p.teleport(loc(.5, 5, .5)); } else PvpRank.bot(pl, p, mode, lv.ordinal() + 1); later(25, () -> { p.setInvulnerable(false); if (state == State.RUNNING) end(mine ? List.of(p) : List.of()); }); }
        else { broadcast("&6" + who + " &evyhrál kolo &7(" + scoreLine() + "&7)"); later(40, this::newRound); }
    }
    @Override protected void timeUp() { Player p = foe(); over = true; end(p != null && (boxing() ? perf(p).hits > me.hits : wins.getOrDefault(p, 0) > botWins) ? List.of(p) : List.of()); }
    @Override protected String nobody() { return botWins >= goal() ? name() : super.nobody(); }
    @Override protected void checkWin() { }
    @Override protected void onDestroy() { super.onDestroy(); over = true; ai.cancel(); if (bot != null) bot.remove(); }
}
