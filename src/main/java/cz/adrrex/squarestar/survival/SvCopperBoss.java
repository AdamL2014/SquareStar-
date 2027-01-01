package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.Barrel;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.generator.structure.Structure;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;

import java.util.*;

/**
 * Měděný titán: tajná místnost u každých Trial Chambers (i už vygenerovaných).
 * Spící měděný golem -> dotkneš se -> obří boss (1,5× Warden), blesky z hromosvodu, 20 % šance na malé naštvané golemy
 * (počet = srdíčka / 2). Med (jen v místnosti) -> 3× = ztuhne -> pak jde zabít mečem. Odměna: Měděné srdce.
 */
public final class SvCopperBoss implements Listener {
    private static final int R = 7, H = 9;
    private final SquareStar pl; private final Random r = new Random();
    private static final NamespacedKey DONE = U.key("cb_room"), BOSS = U.key("cb_boss"), MINI = U.key("cb_mini");
    static final class Room { String id; Location c; int state; LivingEntity boss; int wax; BossBar bar; long resetAt, nextBolt; List<UUID> minis = new ArrayList<>(); }
    private final Map<String, Room> rooms = new HashMap<>();

    SvCopperBoss(SquareStar pl) { BossHudba.BACK.add(p -> { Room x = roomAt(p.getLocation()); return x != null && x.state == 1 && x.boss != null ? p.getLocation() : null; }); this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); load();
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 5); }

    private void load() { var s = pl.getConfig().getConfigurationSection("copperRooms"); if (s == null) return;
        for (String k : s.getKeys(false)) { Room m = new Room(); m.id = k; m.c = new Location(Bukkit.getWorld(s.getString(k + ".w", SvSurvival.SURV)), s.getInt(k + ".x"), s.getInt(k + ".y"), s.getInt(k + ".z")); rooms.put(k, m); } }
    private void save(Room m) { String p = "copperRooms." + m.id + "."; var c = pl.getConfig();
        c.set(p + "w", m.c.getWorld().getName()); c.set(p + "x", m.c.getBlockX()); c.set(p + "y", m.c.getBlockY()); c.set(p + "z", m.c.getBlockZ()); pl.saveConfig(); }
    private Room roomAt(Location l) { for (Room m : rooms.values()) if (m.c.getWorld() == l.getWorld() && Math.abs(l.getX() - m.c.getX() - .5) <= R + 1.5 && Math.abs(l.getZ() - m.c.getZ() - .5) <= R + 1.5 && l.getY() >= m.c.getY() - 1 && l.getY() <= m.c.getY() + H + 1) return m; return null; }

    // ---------------- místnost u Trial Chambers ----------------
    @EventHandler public void chunk(ChunkLoadEvent e) {
        if (!SvSurvival.SURV.equals(e.getWorld().getName())) return;
        for (var gs : e.getChunk().getStructures(Structure.TRIAL_CHAMBERS)) {
            if (gs.getPersistentDataContainer().has(DONE)) continue;
            gs.getPersistentDataContainer().set(DONE, PersistentDataType.BYTE, (byte) 1);
            BoundingBox bb = gs.getBoundingBox(); World w = e.getWorld();
            Bukkit.getScheduler().runTaskLater(pl, () -> buildAt(w, bb), 20);
        }
    }
    private void buildAt(World w, BoundingBox bb) {
        int x = (int) bb.getMaxX() + R + 3, z = (int) bb.getCenterZ(), y = (int) bb.getMinY() + 1;
        Location c = build(w, x, y, z);
        // tunel na západ, dokud nenarazí na vzduch uvnitř chodeb
        for (int dx = x - R - 1, n = 0; n < 60; dx--, n++) {
            boolean hitAir = n > 2 && w.getBlockAt(dx, y + 1, z).getType().isAir();
            for (int dy = 0; dy < 3; dy++) for (int dz = -1; dz <= 1; dz++) { Block b = w.getBlockAt(dx, y + dy, z + dz);
                if (dy == 0 && dz == 0 && n % 4 == 0) b.setType(Material.WAXED_COPPER_GRATE, false); else if (!b.getType().isAir()) b.setType(Material.AIR, false); }
            w.getBlockAt(dx, y - 1, z).setType(Material.TUFF_BRICKS, false); w.getBlockAt(dx, y + 3, z).setType(Material.TUFF_BRICKS, false);
            if (n % 5 == 0) w.getBlockAt(dx, y + 2, z + 1).setType(Material.WAXED_COPPER_BULB, false);
            if (hitAir) break;
        }
        pl.getLogger().info("Měděný titán: místnost na " + c.getBlockX() + " " + c.getBlockY() + " " + c.getBlockZ());
    }
    public Location build(World w, int x, int y, int z) {
        Room m = new Room(); m.id = "c" + x + "_" + z; m.c = new Location(w, x, y, z);
        for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = -R - 1; dz <= R + 1; dz++) for (int dy = -1; dy <= H; dy++) {
            Block b = w.getBlockAt(x + dx, y + dy, z + dz); boolean edge = Math.abs(dx) == R + 1 || Math.abs(dz) == R + 1;
            if (dy == -1) b.setType((dx + dz) % 2 == 0 ? Material.WAXED_CUT_COPPER : Material.POLISHED_TUFF, false);
            else if (dy == H) b.setType(Math.abs(dx) % 4 == 0 && Math.abs(dz) % 4 == 0 ? Material.WAXED_COPPER_BULB : Material.TUFF_BRICKS, false);
            else if (edge) b.setType(dy == 0 || dy == H - 1 ? Material.WAXED_CHISELED_COPPER : (dy % 3 == 0 ? Material.CHISELED_TUFF_BRICKS : Material.TUFF_BRICKS), false);
            else b.setType(Material.AIR, false);
        }
        for (int[] s : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) for (int dy = 0; dy < H; dy++) w.getBlockAt(x + s[0], y + dy, z + s[1]).setType(dy == 4 ? Material.WAXED_COPPER_BULB : Material.WAXED_OXIDIZED_CUT_COPPER, false);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) w.getBlockAt(x + dx, y - 1, z + dz).setType(Material.WAXED_EXPOSED_CHISELED_COPPER, false);
        // med – jediný v okolí
        for (int[] s : new int[][]{{-R, -R}, {R, R}, {-R, R}}) { Block b = w.getBlockAt(x + s[0], y, z + s[1]); b.setType(Material.BARREL, false);
            if (b.getState() instanceof Barrel bar) { bar.customName(U.c("&6🍯 Med")); bar.update(); ((Barrel) b.getState()).getInventory().addItem(new ItemStack(Material.HONEY_BOTTLE, 4)); } }
        for (int dx = -R; dx <= R; dx += R) w.getBlockAt(x + dx, y, z - R).setType(Material.HONEY_BLOCK, false);
        // lights force update
        for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = -R - 1; dz <= R + 1; dz++) for (int dy = -1; dy <= H; dy++) { Block b = w.getBlockAt(x + dx, y + dy, z + dz);
            if (b.getType() == Material.WAXED_COPPER_BULB && b.getBlockData() instanceof org.bukkit.block.data.type.CopperBulb cb) { cb.setLit(true); b.setBlockData(cb, false); } }
        rooms.put(m.id, m); save(m); sleeper(m);
        return m.c;
    }
    private void sleeper(Room m) {
        Location c = m.c.clone().add(0.5, 0, 0.5);
        for (Entity e : c.getNearbyEntities(R, H, R)) if (e.getPersistentDataContainer().has(BOSS) || e.getPersistentDataContainer().has(MINI)) e.remove();
        m.boss = c.getWorld().spawn(c, CopperGolem.class, g -> { g.setAI(false); g.setSilent(true); g.setPersistent(true); g.setRemoveWhenFarAway(false);
            g.getPersistentDataContainer().set(BOSS, PersistentDataType.STRING, m.id); g.customName(U.c("&6⚙ Spící měděný golem &7(dotkni se)")); g.setCustomNameVisible(true);
            g.getAttribute(Attribute.SCALE).setBaseValue(1.6); g.setGlowing(false); });
        m.state = 0; m.wax = 0;
    }

    // ---------------- souboj ----------------
    /** test / admin: probudit nebo navoskovat nejbližšího titána */
    public void debug(Player p, String what) {
        Room m = null; double d = 1e18; for (Room x : rooms.values()) if (x.c.getWorld() == p.getWorld() && x.c.distanceSquared(p.getLocation()) < d) { d = x.c.distanceSquared(p.getLocation()); m = x; }
        if (m == null) return;
        if (what.equals("wake") && m.state == 0) wake(m, p);
        else if (what.equals("wax") && m.state == 1) { m.wax = 3; freeze(m); }
    }
    @EventHandler(priority = EventPriority.HIGH) public void touch(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        String id = e.getRightClicked().getPersistentDataContainer().get(BOSS, PersistentDataType.STRING); if (id == null) return;
        e.setCancelled(true); Room m = rooms.get(id); if (m == null) return; Player p = e.getPlayer();
        if (m.state == 0) { wake(m, p); return; }
        if (m.state == 1 && p.getInventory().getItemInMainHand().getType() == Material.HONEY_BOTTLE) {
            ItemStack h = p.getInventory().getItemInMainHand(); h.setAmount(h.getAmount() - 1); p.getInventory().addItem(new ItemStack(Material.GLASS_BOTTLE));
            m.wax++; LivingEntity b = m.boss;
            b.getWorld().spawnParticle(Particle.WAX_ON, b.getLocation().add(0, 2, 0), 60, 1, 1.5, 1, 0.5);
            b.getWorld().playSound(b.getLocation(), Sound.ITEM_HONEYCOMB_WAX_ON, 2f, 0.7f);
            if (m.wax >= 3) freeze(m); else U.bar(p, "&6🍯 Vosk " + m.wax + " / 3 – titán zpomaluje!");
        }
    }
    private void wake(Room m, Player p) {
        pl.getLogger().info("Titán probuzen: " + p.getName());
        m.state = 1; m.wax = 0; m.nextBolt = System.currentTimeMillis() + 3000; LivingEntity g = m.boss; World w = g.getWorld();
        w.playSound(g.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_ON, 2f, 0.5f); w.playSound(g.getLocation(), Sound.ENTITY_WARDEN_EMERGE, 2f, 1.3f);
        new org.bukkit.scheduler.BukkitRunnable() { int i = 0; @Override public void run() {
            if (!g.isValid()) { cancel(); return; }
            i++; double s = 1.6 + (4.4 - 1.6) * Math.min(1, i / 30.0); g.getAttribute(Attribute.SCALE).setBaseValue(s);
            w.spawnParticle(Particle.ELECTRIC_SPARK, g.getLocation().add(0, s * 0.6, 0), 30, s * 0.3, s * 0.4, s * 0.3, 0.2);
            if (i % 6 == 0) w.playSound(g.getLocation(), Sound.BLOCK_COPPER_GRATE_PLACE, 1.5f, 0.5f + i / 60f);
            if (i >= 30) { cancel();
                g.customName(U.c("&c&l⚡ Měděný titán"));
                g.getAttribute(Attribute.MAX_HEALTH).setBaseValue(160); g.setHealth(160);
                w.strikeLightningEffect(g.getLocation().add(0, 4.4, 0));
                m.bar = BossBar.bossBar(U.c("&c⚡ Měděný titán  &7– najdi &6med&7!"), 1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
                for (Player q : players(m)) { q.showBossBar(m.bar); q.sendTitle("§c⚡ Měděný titán", "§7Hoď na něj §6med §7(3×), pak ho dorazíš mečem", 10, 60, 15); } }
        } }.runTaskTimer(pl, 0, 2);
    }
    private List<Player> players(Room m) { List<Player> l = new ArrayList<>(); for (Player p : m.c.getWorld().getPlayers()) if (roomAt(p.getLocation()) == m && p.getGameMode() != GameMode.SPECTATOR) l.add(p); return l; }
    private void freeze(Room m) {
        pl.getLogger().info("Titán ztuhl");
        m.state = 2; LivingEntity g = m.boss;
        if (g instanceof CopperGolem cg) cg.setOxidizing(CopperGolem.Oxidizing.waxed());
        g.getWorld().playSound(g.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_OFF, 2f, 0.4f);
        g.customName(U.c("&e⚡ Měděný titán &7(ztuhlý – teď mečem!)"));
        if (m.bar != null) { m.bar.name(U.c("&e⚡ Titán ztuhl! Dorazíš ho mečem")); m.bar.color(BossBar.Color.YELLOW); }
        for (Player q : players(m)) q.sendTitle("§e🍯 Ztuhl!", "§7Teď ho dorazíš mečem", 5, 40, 10);
    }
    private void tick() {
        long now = System.currentTimeMillis();
        for (Room m : rooms.values()) {
            if (m.c.getWorld() == null || !m.c.isChunkLoaded()) continue;
            if (m.state == 3 && now > m.resetAt) sleeper(m);
            if (m.boss == null || !m.boss.isValid()) { if (m.state == 0) sleeper(m); continue; }
            if (m.state != 1 && m.state != 2) continue;
            List<Player> ps = players(m);
            if (ps.isEmpty()) { reset(m); continue; }
            LivingEntity g = m.boss;
            if (m.bar != null) { for (Player p : ps) { p.showBossBar(m.bar); BossHudba.keep(p, "souboj"); } m.bar.progress((float) Math.max(0, g.getHealth() / g.getAttribute(Attribute.MAX_HEALTH).getBaseValue())); }
            Player tg = ps.get(r.nextInt(ps.size()));
            Location face = g.getLocation(); face.setDirection(tg.getLocation().toVector().subtract(face.toVector())); g.setRotation(face.getYaw(), 0);
            if (m.state == 1) {
                g.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, g.getLocation().add(0, 4.6, 0), 4, .15, .3, .15, .1);
                long gap = m.wax == 0 ? 3000 : m.wax == 1 ? 4000 : 5200;
                if (now > m.nextBolt) { m.nextBolt = now + gap; bolt(m, tg); }
            }
            // malí golemové
            for (UUID u : new ArrayList<>(m.minis)) { Entity en = Bukkit.getEntity(u);
                if (!(en instanceof CopperGolem mg) || mg.isDead()) { m.minis.remove(u); continue; }
                Player t = nearest(ps, mg.getLocation()); if (t == null) continue;
                mg.getPathfinder().moveTo(t, 1.4);
                if (mg.isOnGround() && r.nextInt(5) == 0) mg.setVelocity(mg.getVelocity().setY(0.38));      // poskakování
                if (mg.getLocation().distanceSquared(t.getLocation()) < 2.2 && r.nextInt(3) == 0) {
                    t.damage(2, mg); mg.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, mg.getLocation().add(0, 0.9, 0), 2, .2, .1, .2, 0);
                    mg.getWorld().playSound(mg.getLocation(), Sound.ENTITY_COPPER_GOLEM_HURT, 1f, 1.8f); }
            }
        }
    }
    private Player nearest(List<Player> ps, Location l) { Player b = null; double d = 1e9; for (Player p : ps) { double x = p.getLocation().distanceSquared(l); if (x < d) { d = x; b = p; } } return b; }
    private void bolt(Room m, Player tg) {
        Location at = tg.getLocation().clone(); World w = at.getWorld(); LivingEntity g = m.boss;
        // varovný kruh
        for (int k = 0; k < 24; k++) { double a = k / 24.0 * Math.PI * 2; w.spawnParticle(Particle.DUST, at.clone().add(Math.cos(a) * 1.8, 0.15, Math.sin(a) * 1.8), 2, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(255, 200, 60), 1.4f)); }
        w.playSound(g.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.5f, 1.8f);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (m.state != 1) return;
            w.strikeLightningEffect(at);
            for (Player p : players(m)) if (p.getLocation().distanceSquared(at) < 4.5) p.damage(7, g);
            // čára z hromosvodu
            var top = g.getLocation().add(0, 4.6, 0).toVector(); var d = at.toVector().add(new org.bukkit.util.Vector(0, 1, 0)).subtract(top);
            for (double t = 0; t < 1; t += 0.04) w.spawnParticle(Particle.ELECTRIC_SPARK, top.clone().add(d.clone().multiply(t)).toLocation(w).add(r.nextGaussian() * .15, r.nextGaussian() * .15, r.nextGaussian() * .15), 1, 0, 0, 0, 0);
            if (r.nextInt(100) < 20) minis(m, tg);
        }, 22);
    }
    private void minis(Room m, Player tg) {
        int n = (int) Math.round(tg.getHealth() / 4.0);   // srdíčka / 2
        if (n <= 0) return; World w = m.c.getWorld(); pl.getLogger().info("Titán: " + n + " golemíků");
        for (Player p : players(m)) cz.adrrex.squarestar.Hud.send(p, U.c("&6⚙ Přicupitalo &f" + n + " &6naštvaných golemíků!"));
        for (int i = 0; i < n; i++) {
            Location l = m.boss.getLocation().add(r.nextGaussian() * 2, 0.2, r.nextGaussian() * 2);
            if (!l.getBlock().getType().isAir()) l = m.boss.getLocation().add(0, 0.2, 0);
            CopperGolem mg = w.spawn(l, CopperGolem.class, g -> { g.getPersistentDataContainer().set(MINI, PersistentDataType.STRING, m.id);
                g.customName(U.c("&c💢")); g.setCustomNameVisible(true); g.getAttribute(Attribute.SCALE).setBaseValue(0.6);
                g.getAttribute(Attribute.MAX_HEALTH).setBaseValue(8); g.setHealth(8); g.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.32);
                g.setVelocity(new org.bukkit.util.Vector(r.nextGaussian() * .2, 0.45, r.nextGaussian() * .2)); });
            m.minis.add(mg.getUniqueId());
            w.spawnParticle(Particle.ANGRY_VILLAGER, l.clone().add(0, 0.8, 0), 3, .2, .2, .2, 0);
        }
        w.playSound(m.boss.getLocation(), Sound.ENTITY_COPPER_GOLEM_SPAWN, 1.5f, 1.6f);
    }
    @EventHandler(priority = EventPriority.HIGH) public void hurt(EntityDamageEvent e) {
        String id = e.getEntity().getPersistentDataContainer().get(BOSS, PersistentDataType.STRING); if (id == null) return;
        Room m = rooms.get(id);
        if (m != null && m.state == 0 && e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ee && ee.getDamager() instanceof Player wp) { e.setCancelled(true); wake(m, wp); return; }
        if (m == null || m.state != 2 || e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING) { e.setCancelled(true);
            if (m != null && m.state == 1 && e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ee && ee.getDamager() instanceof Player p) U.bar(p, "&7⚡ Meč ho nebere – nejdřív na něj hoď &6med &7(3×)!"); }
    }
    @EventHandler public void death(EntityDeathEvent e) {
        var pdc = e.getEntity().getPersistentDataContainer();
        if (pdc.has(MINI)) { e.getDrops().clear(); e.getDrops().add(new ItemStack(Material.COPPER_INGOT, 1 + r.nextInt(2))); return; }
        String id = pdc.get(BOSS, PersistentDataType.STRING); if (id == null) return;
        Room m = rooms.get(id); e.getDrops().clear(); e.setDroppedExp(250); pl.getLogger().info("Titán poražen");
        e.getDrops().add(SvItems.item("copper_heart", 1)); e.getDrops().add(new ItemStack(Material.COPPER_BLOCK, 4 + r.nextInt(5))); e.getDrops().add(new ItemStack(Material.LIGHTNING_ROD, 2));
        if (m == null) return;
        for (UUID u : m.minis) { Entity en = Bukkit.getEntity(u); if (en != null) en.remove(); } m.minis.clear();
        if (m.bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(m.bar);
        for (Player p : players(m)) p.sendTitle("§6⚡ Titán poražen!", "§7Získal jsi §c❤ Měděné srdce", 10, 60, 15);
        m.state = 3; m.resetAt = System.currentTimeMillis() + 30 * 60_000L; m.boss = null;
        // doplnit med
        for (int[] s : new int[][]{{-R, -R}, {R, R}, {-R, R}}) { Block b = m.c.getWorld().getBlockAt(m.c.getBlockX() + s[0], m.c.getBlockY(), m.c.getBlockZ() + s[1]);
            if (b.getState() instanceof Barrel bar) { bar.getInventory().clear(); bar.getInventory().addItem(new ItemStack(Material.HONEY_BOTTLE, 4)); } }
    }
    private void reset(Room m) {
        for (UUID u : m.minis) { Entity en = Bukkit.getEntity(u); if (en != null) en.remove(); } m.minis.clear();
        if (m.bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(m.bar);
        if (m.boss != null) m.boss.remove(); sleeper(m);
    }
    @EventHandler(priority = EventPriority.HIGH) public void noMine(BlockBreakEvent e) { if (roomAt(e.getBlock().getLocation()) != null && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&6⚙ Měděná komnata se nedá rozbít."); } }
}
