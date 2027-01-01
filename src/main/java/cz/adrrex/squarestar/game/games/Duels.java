package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.*;
import cz.adrrex.squarestar.game.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/** Souboje 1v1 v několika módech (viz PvpMode): stejný kit pro oba, boj jako v 1.8, počítání zásahů a komb, body a divize. */
public class Duels extends Game implements Listener {
    protected static final int R = 17, SR = 6, HITS = 100;
    public final PvpMode mode;
    /** výkon hráče (nebo bota) v jednom souboji */
    protected static final class Perf { int hits, combo, best; double dmg; }
    protected final Map<UUID, Perf> perf = new HashMap<>();
    protected final Map<Player, Integer> wins = new HashMap<>();
    protected boolean locked = true;      // mezi koly se nebojuje
    protected int round;
    private final Map<UUID, Vector> kick = new HashMap<>(); private final Map<UUID, Integer> kickAt = new HashMap<>();
    private final Set<Long> built = new HashSet<>(); private final List<BukkitTask> tasks = new ArrayList<>(); private boolean rod; private int[] change; private final List<String> names = new ArrayList<>(); private final Map<UUID, Double> left = new HashMap<>();

    public Duels(GameManager gm, int slot) { this(gm, slot, PvpMode.KLASIK); }
    public Duels(GameManager gm, int slot, PvpMode mode) { super(gm, GameType.DUELS, slot); this.mode = mode; variant = mode.name(); Bukkit.getPluginManager().registerEvents(this, pl); }

    protected int goal() { return mode.wins; }
    protected boolean boxing() { return mode == PvpMode.BOXING; }
    public boolean plate() { return mode == PvpMode.SUMO; }
    protected Perf perf(Entity e) { return perf.computeIfAbsent(e.getUniqueId(), k -> new Perf()); }
    @Override public String label() { return "Souboj: " + mode.title; }
    @Override protected String controls() { return mode.l1; }
    @Override protected String about() { return mode.l1 + ". " + mode.l2 + "."; }
    /** v souboji 1v1 bez „první krve“ a sérií zabití */
    @Override public void creditKill(Player k, Player v) { if (pl.stats != null && !practice) pl.stats.add(k, "kills", 1); if (pl.progress != null && !practice) pl.progress.track(k, "kills", type, 1); gameKills.merge(k, 1, Integer::sum); }
    @Override protected int fullWait() { return 4; }
    @Override protected Dmg damage() { return mode.noDamage() ? Dmg.KNOCKBACK : Dmg.NORMAL; }
    @Override public boolean needsHearts() { return true; }
    @Override protected GameMode mode() { return mode.build() ? GameMode.SURVIVAL : GameMode.ADVENTURE; }
    @Override protected int voidY() { return plate() ? oy - 7 : oy - 12; }
    @Override protected int timeLimit() { return 600; }

    // ---------------- mapy ----------------
    /** {název, podlaha A, podlaha B, ozdoba, zeď, sloup, lem, okno, světlo} */
    private static final Object[][] ART = {
            {"Písečná aréna", Material.SMOOTH_SANDSTONE, Material.CUT_SANDSTONE, Material.ORANGE_TERRACOTTA, Material.SANDSTONE, Material.CHISELED_SANDSTONE, Material.CUT_RED_SANDSTONE, Material.YELLOW_STAINED_GLASS, Material.OCHRE_FROGLIGHT},
            {"Lesní aréna", Material.STONE_BRICKS, Material.MOSSY_STONE_BRICKS, Material.MOSS_BLOCK, Material.MOSSY_COBBLESTONE, Material.STRIPPED_SPRUCE_LOG, Material.SPRUCE_PLANKS, Material.GREEN_STAINED_GLASS, Material.VERDANT_FROGLIGHT},
            {"Ledová aréna", Material.SNOW_BLOCK, Material.CALCITE, Material.LIGHT_BLUE_CONCRETE, Material.POLISHED_DIORITE, Material.QUARTZ_PILLAR, Material.SMOOTH_QUARTZ, Material.LIGHT_BLUE_STAINED_GLASS, Material.SEA_LANTERN},
            {"Lávová aréna", Material.POLISHED_BLACKSTONE_BRICKS, Material.POLISHED_DEEPSLATE, Material.RED_NETHER_BRICKS, Material.NETHER_BRICKS, Material.CHISELED_POLISHED_BLACKSTONE, Material.RED_NETHER_BRICKS, Material.ORANGE_STAINED_GLASS, Material.SHROOMLIGHT},
            {"Křišťálová aréna", Material.CALCITE, Material.PURPUR_BLOCK, Material.PURPLE_CONCRETE, Material.PURPUR_BLOCK, Material.PURPUR_PILLAR, Material.SMOOTH_QUARTZ, Material.MAGENTA_STAINED_GLASS, Material.PEARLESCENT_FROGLIGHT}};
    private static final String[] PLATES = {"Zlatý talíř", "Zelený talíř", "Ledový talíř", "Lávový talíř", "Křišťálový talíř"};
    @Override public List<String> maps() { return plate() ? List.of(PLATES) : Arrays.stream(ART).map(a -> (String) a[0]).toList(); }

    @Override protected void buildMap(U.BlockQueue.Builder b) {
        Object[] q = ART[map]; Material a = (Material) q[1], c = (Material) q[2], deco = (Material) q[3], wall = (Material) q[4], pil = (Material) q[5], trim = (Material) q[6], glass = (Material) q[7], light = (Material) q[8];
        if (plate()) {
            for (int x = -SR - 1; x <= SR + 1; x++) for (int z = -SR - 1; z <= SR + 1; z++) { double d = Math.hypot(x, z); if (d > SR + .4) continue; b.set(ox + x, oy, oz + z, d > SR - .7 ? deco : d < 1.2 ? light : d > 2.5 && d < 3.5 ? deco : (x + z & 1) == 0 ? a : c); b.set(ox + x, oy - 1, oz + z, wall); if (d < SR - 1) b.set(ox + x, oy - 2, oz + z, wall); }
            return;
        }
        for (int x = -R - 2; x <= R + 2; x++) for (int z = -R - 2; z <= R + 2; z++) {
            double d = Math.hypot(x, z); if (d > R + 1.9) continue;
            double an = (Math.atan2(z, x) + Math.PI) / (2 * Math.PI) * 24, k = Math.abs(an % 1 - .5) * 2;
            if (d < R - .1) {
                double star = Math.abs((an / 3 % 1 + 1) % 1 - .5) * 2; Material m = (x + z & 1) == 0 ? a : c;
                if (d < 1.2) m = light; else if (d < 2.4 + star * 3) m = deco; else if (d > 8.6 && d < 9.6 || d > R - 1.3) m = deco; else if (d >= 9.6 && star > .86) m = trim;
                int sx = x < 0 ? -11 : 11; double sd = Math.hypot(x - sx, z); if (sd < 1.6) m = x < 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE; else if (sd < 2.5) m = trim;
                b.set(ox + x, oy, oz + z, m); b.set(ox + x, oy - 1, oz + z, wall); b.set(ox + x, oy - 2, oz + z, wall);
            } else {
                boolean in = d < R + .95, gate = Math.abs(z) <= 1, post = k > .66;
                for (int y = -2; y <= 7; y++) {
                    Material m = y <= 0 ? wall : y == 1 || y == 6 ? trim : post ? pil : y >= 2 && y <= 4 ? (in ? glass : (y == 3 ? light : wall)) : wall;
                    if (gate && y >= 1 && y <= 4) m = in ? Material.IRON_BARS : Material.BLACK_CONCRETE;
                    if (y == 7) { if (!in || !post) continue; m = light; }
                    b.set(ox + x, oy + y, oz + z, m);
                }
            }
        }
    }

    protected Location side(int idx) {
        int x = (idx == 0 ? -1 : 1) * (plate() ? 3 : 11); Location l = U.center(w, ox + x, oy + 1, oz); l.setDirection(new Vector(-x, 0, 0)); return l;
    }

    // ---------------- kola ----------------
    protected void later(long t, Runnable r) { tasks.add(Bukkit.getScheduler().runTaskLater(pl, r, t)); }
    @Override protected void start() {
        for (Player p : players) { wins.put(p, 0); names.add(p.getName()); }
        for (Player p : players) { Player f = foe(p); if (f != null) U.msg(p, priv ? "&7Soupeř: &e" + f.getName() : "&7Soupeř: &e" + f.getName() + " &8| " + PvpRank.div(PvpRank.points(pl, f, mode)) + " &7" + PvpRank.points(pl, f, mode) + " bodů"); }
        newRound();
    }
    protected Player foe(Player p) { for (Player x : players) if (x != p) return x; return null; }
    protected void prepare(Player p, int idx) {
        U.reset(p, mode()); pl.applyGravity(p); p.teleport(side(idx)); mode.give(p, idx == 0, KitEdit.layout(pl, p, mode)); p.setInvulnerable(true);
        if (mode.classic) { var s = p.getAttribute(Attribute.ATTACK_SPEED); if (s != null) s.setBaseValue(1024); } if (mode == PvpMode.KOMBO) p.setMaximumNoDamageTicks(3);
    }
    protected void newRound() {
        if (state != State.RUNNING) return;
        round++; locked = true; kick.clear(); for (Entity e : w.getNearbyEntities(loc(0, 0, 0), 40, 40, 40)) if (e instanceof Projectile || e instanceof AreaEffectCloud || e instanceof Item) e.remove();
        int i = 0; for (Player p : new ArrayList<>(players)) { if (alive.contains(p)) prepare(p, i); perf(p).combo = 0; i++; }
        int n = round == 1 ? 5 : 3;
        for (int k = n; k >= 1; k--) { int v = k; later((n - k) * 20L + 1, () -> { if (state == State.RUNNING && locked) for (Player p : players) { p.showTitle(net.kyori.adventure.title.Title.title(U.c((v > 3 ? "&e" : v > 1 ? "&6" : "&c") + "&l" + v), U.c("&7" + scoreLine()), net.kyori.adventure.title.Title.Times.times(java.time.Duration.ZERO, java.time.Duration.ofMillis(900), java.time.Duration.ofMillis(150)))); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 1, .8f + (n - v) * .15f); } }); }
        later(n * 20L + 1, () -> { if (state != State.RUNNING) return; locked = false; for (Player p : players) { p.setInvulnerable(false); U.title(p, "&a&lBOJUJ!", "&7" + Lang.t(p, mode.l1)); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 1, 2); p.playSound(p, Sound.ITEM_TRIDENT_THUNDER, .25f, 1.8f); } });
    }
    protected String scoreLine() {
        StringBuilder sb = new StringBuilder(); for (Player p : players) { if (sb.length() > 0) sb.append("  ⚔  "); sb.append(p.getName()); if (goal() > 1) sb.append(' ').append(wins.getOrDefault(p, 0)); else if (boxing()) sb.append(' ').append(perf(p).hits); } return sb.toString();
    }

    @Override public void onDeath(Player p, Player killer) {
        if (locked || !alive.contains(p)) return; Player win = killer != null && killer != p && alive.contains(killer) ? killer : foe(p); if (win == null || !alive.contains(win)) { end(List.of()); return; } won(win, p);
    }
    /** konec kola: win vyhrál nad lose */
    private void won(Player win, Player lose) {
        locked = true; left.put(win.getUniqueId(), mode.noDamage() ? 0 : win.getHealth()); int s = wins.merge(win, 1, Integer::sum); creditKill(win, lose); fall(lose.getLocation());
        for (Player x : players) x.setInvulnerable(true); lose.setHealth(mode.noDamage() ? lose.getHealth() : 1); lose.setFireTicks(0);
        if (s >= goal()) { sure = win; if (!priv && !practice && !event) change = PvpRank.result(pl, win, lose, mode); lose.getInventory().clear(); lose.setGameMode(GameMode.SPECTATOR); if (!owns(lose.getLocation()) || lose.getLocation().getY() < oy - 2) lose.teleport(loc(.5, 5, .5)); later(25, () -> { for (Player x : players) x.setInvulnerable(false); if (state == State.RUNNING) end(List.of(win)); }); return; }
        broadcast("&6" + win.getName() + " &evyhrál kolo &7(" + scoreLine() + "&7)"); win.playSound(win, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.3f); lose.playSound(lose, Sound.BLOCK_NOTE_BLOCK_BASS, 1, .7f); later(40, this::newRound);
    }
    /** efekt při poražení */
    protected void fall(Location l) { if (l.getY() < oy - 1) l = U.center(w, l.getBlockX(), oy, l.getBlockZ()); w.strikeLightningEffect(l); w.spawnParticle(Particle.POOF, l.clone().add(0, 1, 0), 30, .3, .6, .3, .06); w.spawnParticle(Particle.BLOCK, l.clone().add(0, 1, 0), 60, .3, .5, .3, Material.REDSTONE_BLOCK.createBlockData()); w.playSound(l, Sound.ENTITY_PLAYER_DEATH, 1, 1); }
    /** odchod soupeře uprostřed = prohra (jinak by šlo před porážkou utéct) */
    @Override protected void checkWin() {
        if (state != State.RUNNING || alive.size() > 1) return; if (sure != null) { end(players.contains(sure) ? List.of(sure) : List.of()); return; } Player win = alive.isEmpty() ? null : alive.iterator().next(); if (win != null && quit != null && !priv && !practice && !event && change == null) change = PvpRank.result(pl, win, quit, mode); end(win == null ? List.of() : List.of(win));
    }
    private Player quit, sure;
    @Override protected void onLeave(Player p) { if (state == State.RUNNING && alive.size() <= 1) quit = p; kick.remove(p.getUniqueId()); free(p); }
    private static void free(Player p) { p.setInvulnerable(false); p.setMaximumNoDamageTicks(20); var s = p.getAttribute(Attribute.ATTACK_SPEED); if (s != null) s.setBaseValue(4); }

    // ---------------- zásahy ----------------
    /** společné pro hráče i bota: počítá zásahy a komba a nastaví odhoz jako v 1.8; false = úder zrušit */
    protected boolean struck(LivingEntity v, LivingEntity a, EntityDamageByEntityEvent e) {
        if (locked) return false; if (mode.classic && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return false;
        boolean melee = e.getDamager() == a && !rod, fresh = v.getNoDamageTicks() <= v.getMaximumNoDamageTicks() / 2; if (!fresh) return !mode.noDamage();
        Perf pa = perf(a), pv = perf(v); if (!mode.noDamage()) pa.dmg += Math.min(v.getHealth(), e.getFinalDamage()); if (v.isInsideVehicle()) return true;
        if (!rod) { pa.hits++; pa.combo++; pv.combo = 0; pa.best = Math.max(pa.best, pa.combo); if (a instanceof Player p) { if (pa.combo >= 3) p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .25f, Math.min(2, .8f + pa.combo * .08f)); U.bar(p, hitBar(pa, pv)); } if (v instanceof Player p && boxing()) U.bar(p, hitBar(pv, pa)); }
        if (mode.classic && (melee || rod)) push(v, a, !rod && a instanceof Player p && p.isSprinting());
        if (boxing() && pa.hits >= HITS) later(1, () -> boxed(a, v)); return true;
    }
    private String hitBar(Perf me, Perf foe) { return (boxing() ? "&a" + me.hits + " &8: &c" + foe.hits + " &8| " : "&7Zásahy: &f" + me.hits + " &8| ") + (me.combo >= 2 ? "&6Kombo &e" + me.combo : "&7Kombo 0"); }
    protected void boxed(LivingEntity a, LivingEntity v) { if (!locked && a instanceof Player p && v instanceof Player q) won(p, q); }
    protected void push(LivingEntity v, LivingEntity a, boolean sprint) {
        Vector d = v.getLocation().toVector().subtract(a.getLocation().toVector()).setY(0); if (d.lengthSquared() < .0001) d = a.getLocation().getDirection().setY(0); if (d.lengthSquared() < .0001) d = new Vector(1, 0, 0);
        double h = mode == PvpMode.KOMBO ? .24 : rod ? .36 : .42 + (sprint ? .36 : 0), y = mode == PvpMode.KOMBO ? .3 : rod ? .32 : .37; if (!earth) { y *= .55; h *= .85; } Vector k = d.normalize().multiply(h).setY(y);
        if (v instanceof Player p) { kick.put(p.getUniqueId(), k); kickAt.put(p.getUniqueId(), Bukkit.getCurrentTick()); later(1, () -> { if (kick.get(p.getUniqueId()) == k && p.isOnline()) p.setVelocity(k); }); } else later(1, () -> { if (v.isValid()) v.setVelocity(k); });
    }
    @EventHandler(priority = EventPriority.HIGH) public void velocity(PlayerVelocityEvent e) { Vector k = kick.remove(e.getPlayer().getUniqueId()); if (k != null && Bukkit.getCurrentTick() - kickAt.getOrDefault(e.getPlayer().getUniqueId(), 0) <= 2) e.setVelocity(k); }
    @Override public boolean onPvp(Player v, Player a, EntityDamageByEntityEvent e) { return v == a ? !(e.getDamager() instanceof FishHook) : struck(v, a, e); }
    /** prut odhazuje jako v 1.8 */
    @EventHandler public void hook(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof FishHook h) || !(h.getShooter() instanceof Player a) || !players.contains(a) || !(e.getHitEntity() instanceof LivingEntity v) || v == a || locked || state != State.RUNNING || !mode.classic) return;
        rod = true; try { v.damage(.01, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.THROWN).withCausingEntity(a).withDirectEntity(h).build()); } finally { rod = false; } a.playSound(a, Sound.ENTITY_ARROW_HIT_PLAYER, .5f, 1.2f); Bukkit.getScheduler().runTask(pl, h::remove);
    }
    @Override public void onProjectileHit(ProjectileHitEvent e) { if (e.getEntity() instanceof AbstractArrow && e.getHitEntity() instanceof LivingEntity v && e.getEntity().getShooter() instanceof Player a && v != a && !locked) { a.playSound(a, Sound.ENTITY_ARROW_HIT_PLAYER, .7f, 1); Bukkit.getScheduler().runTask(pl, () -> { if (v.isValid() && state == State.RUNNING) U.bar(a, "&e🏹 &7Soupeři zbývá &c❤ " + String.format(Locale.ROOT, "%.1f", v.getHealth() / 2)); }); } }

    // ---------------- pravidla ----------------
    private boolean mine(Entity e) { return e instanceof Player p && players.contains(p); }
    /** léčení z jídla je pomalé jako v 1.8, v UHC žádné */
    @EventHandler(ignoreCancelled = true) public void regen(EntityRegainHealthEvent e) { if (mine(e.getEntity()) && mode.classic && state == State.RUNNING && (e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED || e.getRegainReason() == EntityRegainHealthEvent.RegainReason.REGEN)) e.setCancelled(true); }
    @Override protected void second() { if (time % 4 == 0 && mode.classic && mode != PvpMode.UHC && mode != PvpMode.LUK && !locked) for (Player p : alive) { double m = p.getAttribute(Attribute.MAX_HEALTH).getValue(); if (p.getHealth() > 0 && p.getHealth() < m) p.setHealth(Math.min(m, p.getHealth() + 1)); } }
    @EventHandler(ignoreCancelled = true) public void eat(PlayerItemConsumeEvent e) { if (mine(e.getPlayer()) && U.tagOf(e.getItem(), "ss_head") != null) { Player p = e.getPlayer(); Bukkit.getScheduler().runTask(pl, () -> { p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1)); p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0)); }); } }
    @EventHandler(ignoreCancelled = true) public void still(PlayerMoveEvent e) {
        if (!locked || state != State.RUNNING || !mine(e.getPlayer()) || !alive.contains(e.getPlayer()) || e.getPlayer().getGameMode() == GameMode.SPECTATOR || !e.getPlayer().isInvulnerable()) return; Location f = e.getFrom(), t = e.getTo();
        if (f.getX() != t.getX() || f.getZ() != t.getZ()) { Location l = f.clone(); l.setYaw(t.getYaw()); l.setPitch(t.getPitch()); l.setY(Math.min(f.getY(), t.getY())); e.setTo(l); }
    }
    @Override public void onInteract(PlayerInteractEvent e) { if (locked) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void pearl(PlayerTeleportEvent e) { if (mine(e.getPlayer()) && e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL && (locked || Math.hypot(e.getTo().getX() - ox - .5, e.getTo().getZ() - oz - .5) > R - .6 || e.getTo().getY() < oy)) { e.setCancelled(true); U.bar(e.getPlayer(), "&cPerla dopadla mimo arénu."); } }
    /** přes zeď arény se nedá (palcát a větrné koule létají vysoko) */
    @Override public void onMove(Player p, Location to) { if (plate() || locked) return; double x = to.getX() - ox - .5, z = to.getZ() - oz - .5, d = Math.hypot(x, z); if (d > R + .2) { Location l = to.clone(); l.setX(ox + .5 + x / d * (R - 1.5)); l.setZ(oz + .5 + z / d * (R - 1.5)); l.setY(Math.max(oy + 1, Math.min(to.getY(), oy + 6))); p.teleport(l); } }
    private boolean inside(Block b) { return Math.hypot(b.getX() - ox, b.getZ() - oz) < R - .6 && b.getY() > oy && b.getY() < oy + 9; }
    @Override public boolean canPlace(Player p, Block b) { if (!mode.build() || locked || !inside(b)) return false; built.add(U.pack(b.getX(), b.getY(), b.getZ())); return true; }
    @Override public boolean canBreak(Player p, Block b) { return mode.build() && !locked && (built.contains(U.pack(b.getX(), b.getY(), b.getZ())) || b.getY() > oy && inside(b)); }
    @Override public boolean allowFlow(Block to) { return mode.build() && inside(to); }

    // ---------------- tabulka a konec ----------------
    @Override protected List<String> boardLines(Player p) {
        if (state != State.RUNNING && state != State.ENDING) { List<String> l = super.boardLines(p); l.add(l.size() - 2, "&fBody: &e" + PvpRank.points(pl, p, mode) + " " + PvpRank.div(PvpRank.points(pl, p, mode))); return l; }
        List<String> l = new ArrayList<>(); Player f = foe(p); Perf me = perf(p); l.add("&fMód: &6" + mode.title); l.add(" "); l.add("&fSoupeř: &c" + foeName(p)); if (f != null) l.add("&fPing: &a" + p.getPing() + " &8/ &c" + f.getPing()); l.add("  ");
        if (goal() > 1) l.add("&fKola: &a" + wins.getOrDefault(p, 0) + " &8: &c" + foeWins(p) + " &7(na " + goal() + ")"); if (boxing()) l.add("&fZásahy: &a" + me.hits + " &8: &c" + foeHits(p) + " &7(na " + HITS + ")"); else l.add("&fZásahy: &a" + me.hits); l.add("&fNejlepší kombo: &e" + me.best); l.add("   "); l.add("&fMapa: &a" + mapName()); l.add("&fČas: &e" + fmt(time)); return l;
    }
    protected String foeName(Player p) { Player f = foe(p); return f == null ? "-" : f.getName(); }
    protected int foeWins(Player p) { Player f = foe(p); return f == null ? 0 : wins.getOrDefault(f, 0); }
    protected int foeHits(Player p) { Player f = foe(p); return f == null ? 0 : perf(f).hits; }
    @Override protected String status(Player p) { return boxing() ? hitBar(perf(p), f(p)) : (goal() > 1 ? "&6Kolo " + round + " &8| " : "") + "&f" + scoreLine() + " &8| &e" + fmt(time); }
    private Perf f(Player p) { Perf q = new Perf(); q.hits = foeHits(p); return q; }
    private String row(String n, Perf q, Double hp) { return "  &e" + n + " &8– &7zásahy &f" + q.hits + "&7, kombo &f" + q.best + (mode.noDamage() ? "" : "&7, zranění &f" + String.format(Locale.ROOT, "%.0f", q.dmg / 2) + " ❤") + (hp != null && hp > 0 ? "&7, zbylo &c" + String.format(Locale.ROOT, "%.1f", hp / 2) + " ❤" : ""); }
    protected List<String> rows() { List<String> l = new ArrayList<>(); for (Player p : players) l.add(row(p.getName(), perf(p), left.get(p.getUniqueId()))); return l; }
    protected String row(String n, Perf q) { return row(n, q, null); }
    @Override protected List<String> extraSummary(Player p, boolean win) {
        List<String> l = new ArrayList<>(rows());
        if (change != null) { int b = PvpRank.points(pl, p, mode), d = win ? change[0] : change[1], n = PvpRank.next(b); l.add("  &7Body: &f" + b + (d >= 0 ? " &a(+" + d + ")" : " &c(" + d + ")") + " &8| " + PvpRank.div(b) + (n > 0 ? " &8| &7další divize za &f" + n : "")); int s = PvpRank.get(pl, p, mode, "s"); if (win && s > 1) l.add("  &6🔥 Série výher: &e" + s + " &7(nejlepší " + PvpRank.get(pl, p, mode, "sb") + ")"); } return l;
    }
    @Override protected Component buttons(Player p) {
        Component c = U.c("  ").append(U.c(Lang.t(p, "&a&l[▶ HRÁT ZNOVU]")).clickEvent(ClickEvent.runCommand("/duel znovu"))); Player f = foe(p); if (f != null) c = c.append(U.c("  ")).append(U.c(Lang.t(p, "&6&l[⚔ ODVETA]")).clickEvent(ClickEvent.runCommand("/duel odveta " + f.getName()))); return c.append(U.c("  ")).append(U.c(Lang.t(p, "&e&l[☰ JINÝ MÓD]")).clickEvent(ClickEvent.runCommand("/duel souboje")));
    }
    @Override protected void onDestroy() { HandlerList.unregisterAll((Listener) this); for (BukkitTask t : tasks) t.cancel(); for (Player p : players) free(p); }
    @Override protected void timeUp() {
        List<Player> l = new ArrayList<>(players); if (l.size() < 2) { end(List.of()); return; } Player a = l.get(0), b = l.get(1); int c = Integer.compare(wins.getOrDefault(a, 0), wins.getOrDefault(b, 0)); if (c == 0) c = boxing() ? Integer.compare(perf(a).hits, perf(b).hits) : Double.compare(perf(a).dmg, perf(b).dmg);
        if (c == 0) { end(List.of()); return; } Player win = c > 0 ? a : b; if (!priv && !practice && !event) change = PvpRank.result(pl, win, win == a ? b : a, mode); end(List.of(win));
    }
}
