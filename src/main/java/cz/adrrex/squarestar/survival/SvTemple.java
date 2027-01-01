package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Zarostlý chrám v džungli s obřím TNT. Dotkneš se TNT -> zavře se, 3 vlny po 5 mutantních creeperech
 * (nevybuchují, hází malinké TNT), pak obří creeper. Odměna: radioaktivní střelný prach a (1× za rok) atomovka.
 * Atomovka: v PvP zóně odpálíš (6× větší výbuch než TNT), jinde jen výstavka.
 */
public final class SvTemple implements Listener {
    private static final int R = 8, H = 9;           // poloměr místnosti, výška
    private final SquareStar pl; private final Random r = new Random();
    private static final NamespacedKey MUT = U.key("tmut"), MINI = U.key("tmini"), TID = U.key("temple_id"), NUKE_D = U.key("nuke_display");
    static final class Temple { String id; Location c; int state; int wave; List<UUID> mobs = new ArrayList<>(); BossBar bar; long resetAt; boolean adv; Object bomb; }
    private final Map<String, Temple> temples = new HashMap<>();

    SvTemple(SquareStar pl) { this.pl = pl; BossHudba.BACK.add(p -> { Temple t = at(p.getLocation()); if (t == null || t.state != 1) return null; Location l = t.c.clone().add(.5, 0, -R - 4.5); l.setY(l.getWorld().getHighestBlockYAt(l, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1.1); l.setYaw(0); return l; }); Bukkit.getPluginManager().registerEvents(this, pl); load();
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 20); }

    // ---------------- data ----------------
    private void load() {
        var sec = pl.getConfig().getConfigurationSection("temples"); if (sec == null) return;
        for (String k : sec.getKeys(false)) { World w = Bukkit.getWorld(sec.getString(k + ".w", SvSurvival.SURV));
            Temple t = new Temple(); t.id = k; t.c = new Location(w, sec.getInt(k + ".x"), sec.getInt(k + ".y"), sec.getInt(k + ".z")); temples.put(k, t); }
    }
    private void save(Temple t) { String p = "temples." + t.id + ".";
        pl.getConfig().set(p + "w", t.c.getWorld().getName()); pl.getConfig().set(p + "x", t.c.getBlockX()); pl.getConfig().set(p + "y", t.c.getBlockY()); pl.getConfig().set(p + "z", t.c.getBlockZ()); pl.saveConfig(); }
    private Temple at(Location l) {
        for (Temple t : temples.values()) if (t.c.getWorld() != null && t.c.getWorld().equals(l.getWorld()) && Math.abs(l.getX() - t.c.getX()) <= R + 1 && Math.abs(l.getZ() - t.c.getZ()) <= R + 1 && l.getY() >= t.c.getY() - 1 && l.getY() <= t.c.getY() + H + 1) return t;
        return null;
    }

    // ---------------- generování ----------------
    @EventHandler public void chunk(ChunkLoadEvent e) {
        if (!SvSurvival.SURV.equals(e.getWorld().getName())) return;
        if (!e.isNewChunk()) {   // i do už vygenerovaných míst – každý chunk se zkusí jen jednou
            var pdc = e.getChunk().getPersistentDataContainer(); NamespacedKey k = U.key("tpl_roll");
            if (pdc.has(k)) return; pdc.set(k, PersistentDataType.BYTE, (byte) 1);
            if (e.getChunk().getTileEntities().length > 0) return;          // žádné truhly/postele = nikdo tu nestaví
        }
        if (r.nextInt(220) != 0) return;
        World w = e.getWorld(); int x = (e.getChunk().getX() << 4) + 8, z = (e.getChunk().getZ() << 4) + 8;
        if (pl.survival != null && pl.survival.life != null) for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16)
            if (pl.survival.life.plotAt(new Location(w, x + dx, 64, z + dz)) != null) return;       // nikdy do rezidence
        if (x > SvZones.PVP_X - 40) return;
        if (!w.getBiome(x, 64, z).getKey().getKey().contains("jungle")) return;
        for (Temple t : temples.values()) if (t.c.getWorld() == w && t.c.distanceSquared(new Location(w, x, t.c.getY(), z)) < 700 * 700) return;
        Bukkit.getScheduler().runTaskLater(pl, () -> build(w, x, z), 40);
    }
    public Location build(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Temple t = new Temple(); t.id = "t" + System.currentTimeMillis(); t.c = new Location(w, x, y, z);
        Material[] wall = {Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS, Material.STONE_BRICKS, Material.MOSSY_COBBLESTONE};
        for (int dx = -R - 1; dx <= R + 1; dx++) for (int dz = -R - 1; dz <= R + 1; dz++) {
            boolean edge = Math.abs(dx) == R + 1 || Math.abs(dz) == R + 1;
            for (int dy = -1; dy <= H; dy++) { Block b = w.getBlockAt(x + dx, y + dy, z + dz);
                if (dy == -1) b.setType(r.nextInt(4) == 0 ? Material.MOSS_BLOCK : Material.MOSSY_STONE_BRICKS, false);
                else if (dy == H) b.setType(r.nextInt(5) == 0 ? Material.MOSS_BLOCK : wall[r.nextInt(3)], false);
                else if (edge) b.setType(wall[r.nextInt(wall.length)], false);
                else b.setType(dy == 0 && r.nextInt(6) == 0 ? Material.MOSS_CARPET : Material.AIR, false); }
            if (edge && r.nextInt(3) == 0) for (int k = 1; k <= 1 + r.nextInt(5); k++) { Block v = w.getBlockAt(x + dx + (dx > 0 ? 1 : dx < 0 ? -1 : 0) * (Math.abs(dx) == R + 1 ? 1 : 0), y + H - k, z + dz + (Math.abs(dz) == R + 1 ? Integer.signum(dz) : 0));
                if (v.getType().isAir()) v.setType(Material.VINE, true); }
        }
        // vchod
        for (int dy = 0; dy < 3; dy++) for (int dx = -1; dx <= 1; dx++) w.getBlockAt(x + dx, y + dy, z - R - 1).setType(Material.AIR, false);
        // sloupy a světla
        for (int[] s : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) { for (int dy = 0; dy < H; dy++) w.getBlockAt(x + s[0], y + dy, z + s[1]).setType(dy == H - 2 ? Material.SHROOMLIGHT : Material.CHISELED_STONE_BRICKS, false);
            w.getBlockAt(x + s[0], y + 0, z + s[1]).setType(Material.MOSSY_STONE_BRICK_WALL, false); }
        for (int k = 0; k < 14; k++) { Block b = w.getBlockAt(x + r.nextInt(2 * R) - R, y, z + r.nextInt(2 * R) - R); if (b.getType().isAir() && Math.abs(b.getX() - x) > 2) b.setType(r.nextBoolean() ? Material.FERN : Material.SHORT_GRASS, false); }
        temples.put(t.id, t); save(t); tnt(t);
        pl.getLogger().info("Džunglový chrám na " + x + " " + y + " " + z);
        return t.c;
    }
    private void tnt(Temple t) {
        World w = t.c.getWorld(); Location c = t.c.clone().add(0.5, 0, 0.5);
        for (Entity e : c.getNearbyEntities(3, 4, 3)) if (t.id.equals(e.getPersistentDataContainer().get(TID, PersistentDataType.STRING))) e.remove();
        bomb(t);
        w.spawn(c, Interaction.class, i -> { i.setInteractionWidth(3.1f); i.setInteractionHeight(3.1f); i.setResponsive(true);
            i.getPersistentDataContainer().set(TID, PersistentDataType.STRING, t.id); i.setPersistent(true); });
    }

    /** reaktorová bomba uprostřed chrámu (3D model s animací); starší chrámy měly zvětšené TNT, to se při načtení vymění */
    private void bomb(Temple t) {
        if (t.state == 2 || Kostra.stands(t.bomb)) return; Location c = t.c.clone().add(.5, 0, .5); for (Entity e : c.getNearbyEntities(3, 4, 3)) if (e instanceof BlockDisplay && t.id.equals(e.getPersistentDataContainer().get(TID, PersistentDataType.STRING))) e.remove();
        t.bomb = Kostra.place(c, "bomba", 2f);
    }

    // ---------------- souboj ----------------
    @EventHandler public void touch(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction i)) return;
        String id = i.getPersistentDataContainer().get(TID, PersistentDataType.STRING); if (id == null) return;
        e.setCancelled(true); Temple t = temples.get(id); if (t == null) return;
        if (t.state == 1) return;
        if (t.state == 2) { U.bar(e.getPlayer(), "&7💤 Chrám se obnoví za &f" + Math.max(1, (t.resetAt - System.currentTimeMillis()) / 60000) + " min"); return; }
        start(t);
    }
    @EventHandler public void punch(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Interaction i && i.getPersistentDataContainer().has(TID) && e.getDamager() instanceof Player) { Temple t = temples.get(i.getPersistentDataContainer().get(TID, PersistentDataType.STRING)); if (t != null && t.state == 0) start(t); }
    }
    private void start(Temple t) {
        t.state = 1; t.wave = 0; World w = t.c.getWorld(); Kostra.act(t.bomb, "rev"); w.playSound(t.c, Sound.BLOCK_BEACON_POWER_SELECT, 2f, .5f);
        for (int dy = 0; dy < 3; dy++) for (int dx = -1; dx <= 1; dx++) w.getBlockAt(t.c.getBlockX() + dx, t.c.getBlockY() + dy, t.c.getBlockZ() - R - 1).setType(Material.IRON_BARS, true);
        w.playSound(t.c, Sound.BLOCK_IRON_DOOR_CLOSE, 2f, 0.5f); w.playSound(t.c, Sound.AMBIENT_CAVE, 2f, 0.6f);
        t.bar = BossBar.bossBar(U.c("&2☢ Vlna 1 / 3"), 1f, BossBar.Color.GREEN, BossBar.Overlay.NOTCHED_6);
        for (Player p : players(t)) { p.showBossBar(t.bar); p.sendTitle("§2☢ Probudil jsi je…", "§7Přežij 3 vlny mutantních creeperů", 10, 50, 15); }
        t.adv = true; Bukkit.getScheduler().runTaskLater(pl, () -> { t.adv = false; if (t.state == 1) wave(t); }, 60);
    }
    private List<Player> players(Temple t) { List<Player> l = new ArrayList<>(); for (Player p : t.c.getWorld().getPlayers()) if (at(p.getLocation()) == t) l.add(p); return l; }
    private void wave(Temple t) {
        t.wave++; t.mobs.clear();
        if (t.wave <= 3) { t.bar.name(U.c("&2☢ Vlna " + t.wave + " / 3")); t.bar.progress(1f);
            for (int k = 0; k < 5; k++) t.mobs.add(mutant(t, false).getUniqueId()); }
        else { t.bar.name(U.c("&4&l☢ OBŘÍ MUTANT")); t.bar.color(BossBar.Color.RED); t.bar.progress(1f);
            t.mobs.add(mutant(t, true).getUniqueId());
            for (Player p : players(t)) p.sendTitle("§4☢ OBŘÍ MUTANT", "§7Hází TNT – nebuď na jednom místě", 10, 50, 15); }
        t.c.getWorld().playSound(t.c, Sound.ENTITY_WARDEN_EMERGE, 1.5f, 1.4f);
    }
    private Creeper mutant(Temple t, boolean giant) {
        World w = t.c.getWorld(); Location l = t.c.clone().add(r.nextInt(2 * R - 3) - R + 2 + 0.5, 0.1, r.nextInt(2 * R - 3) - R + 2 + 0.5);
        if (Math.abs(l.getX() - t.c.getX()) < 2.5 && Math.abs(l.getZ() - t.c.getZ()) < 2.5) l.add(4, 0, 0);
        Creeper out = w.spawn(l, Creeper.class, c -> {
            c.getPersistentDataContainer().set(MUT, PersistentDataType.STRING, t.id + (giant ? ":g" : ""));
            c.customName(U.c(giant ? "&4&l☢ Obří mutant" : "&2☢ Mutantní creeper")); c.setCustomNameVisible(true);
            c.addScoreboardTag(Kostra.TAG); c.setRemoveWhenFarAway(false); c.setMaxFuseTicks(Integer.MAX_VALUE);
            double hp = giant ? 300 : 40;
            c.getAttribute(Attribute.MAX_HEALTH).setBaseValue(hp); c.setHealth(hp);
            c.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(giant ? 0.24 : 0.3);
            c.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(giant ? 1 : 0.5);
            if (giant) c.getAttribute(Attribute.SCALE).setBaseValue(3.2);
            w.spawnParticle(Particle.SCULK_SOUL, l.clone().add(0, 1, 0), 25, 0.4, 0.8, 0.4, 0.03);
        });
        Kostra.dress(out, giant ? "obr" : "skret", giant ? 1.85f : 1.3f); if (giant) Kostra.act(out, "rev"); return out;
    }
    @EventHandler public void noBoom(ExplosionPrimeEvent e) { if (e.getEntity().getPersistentDataContainer().has(MUT)) e.setCancelled(true); }
    private void tick() {
        long now = System.currentTimeMillis();
        for (Temple t : temples.values()) {
            if (t.state == 2 && now > t.resetAt) { t.state = 0; if (t.c.getWorld() != null && t.c.isChunkLoaded()) tnt(t); }
            if (t.state != 2 && t.c.getWorld() != null && t.c.isChunkLoaded() && t.c.getWorld().getPlayers().stream().anyMatch(p -> p.getLocation().distanceSquared(t.c) < 70 * 70)) bomb(t);
            if (t.state != 1) continue;
            List<Player> ps = players(t);
            if (ps.isEmpty()) { end(t, false); continue; }
            for (Player p : ps) { if (t.bar != null) p.showBossBar(t.bar); BossHudba.keep(p, "souboj"); }
            double alive = 0, max = 0;
            for (UUID u : new ArrayList<>(t.mobs)) { Entity en = Bukkit.getEntity(u);
                if (!(en instanceof Creeper c) || c.isDead()) { t.mobs.remove(u); continue; }
                alive += c.getHealth(); max += c.getAttribute(Attribute.MAX_HEALTH).getBaseValue();
                c.setIgnited(false); c.setFuseTicks(0);
                Player tg = nearest(ps, c.getLocation()); if (tg != null) c.setTarget(tg);
                boolean g = c.getPersistentDataContainer().get(MUT, PersistentDataType.STRING).endsWith(":g");
                if (tg != null && !CHARGING.contains(c.getUniqueId())) {
                    double dist = c.getLocation().distance(tg.getLocation());
                    if (dist > (g ? 6 : 4) && dist < 16 && r.nextInt(3) == 0) charge(c, tg, g);
                    else if (dist <= (g ? 6 : 3)) slam(c, g);
                    else if (r.nextInt(g ? 2 : 4) == 0) throwMini(c, tg, g ? 3 : 1);
                }
                if (r.nextInt(6) == 0) c.getWorld().playSound(c.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 0.7f, 0.5f);
                c.getWorld().spawnParticle(Particle.DUST, c.getLocation().add(0, g ? 4 : 1.4, 0), 4, .3, .4, .3, 0, new Particle.DustOptions(Color.fromRGB(70, 255, 60), 1.2f));
            }
            if (t.bar != null) t.bar.progress((float) Math.max(0, Math.min(1, max == 0 ? 0 : alive / max)));
            if (t.mobs.isEmpty() && !t.adv) { if (t.wave >= 4) end(t, true); else { t.adv = true; Bukkit.getScheduler().runTaskLater(pl, () -> { t.adv = false; if (t.state == 1) wave(t); }, 40); } }
        }
    }
    private final Set<UUID> CHARGING = new HashSet<>();
    /** rozběhne se na hráče a na konci dupne */
    private void charge(Creeper c, Player tg, boolean g) {
        CHARGING.add(c.getUniqueId());
        c.getWorld().playSound(c.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.4f, g ? 0.6f : 1.3f);
        new org.bukkit.scheduler.BukkitRunnable() { int i = 0; @Override public void run() {
            if (!c.isValid() || !tg.isValid() || ++i > 22) { CHARGING.remove(c.getUniqueId()); cancel(); return; }
            Vector v = tg.getLocation().toVector().subtract(c.getLocation().toVector()); double d = v.length(); v.setY(0);
            if (d < (g ? 5.5 : 2.6)) { cancel(); slam(c, g); Bukkit.getScheduler().runTaskLater(pl, () -> CHARGING.remove(c.getUniqueId()), 30); return; }
            Location face = c.getLocation(); face.setDirection(v); c.setRotation(face.getYaw(), 0);
            c.setVelocity(v.normalize().multiply(g ? 0.62 : 0.78).setY(c.isOnGround() ? 0.08 : c.getVelocity().getY()));
            if (i % 2 == 0) c.getWorld().spawnParticle(Particle.BLOCK, c.getLocation(), 6, .4, .05, .4, 0, c.getLocation().add(0, -0.5, 0).getBlock().getBlockData());
            if (i % 4 == 0) c.getWorld().playSound(c.getLocation(), Sound.ENTITY_RAVAGER_STEP, 1f, g ? 0.6f : 1.2f);
        } }.runTaskTimer(pl, 0, 2);
    }
    /** postaví se, zařve, dupne – tlaková vlna */
    private void slam(Creeper c, boolean g) {
        Kostra.act(c, "uder");
        c.getWorld().playSound(c.getLocation(), Sound.ENTITY_WARDEN_ROAR, 1.2f, g ? 0.7f : 1.5f);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!c.isValid()) return;
            Location l = c.getLocation(); double rad = g ? 6 : 3.5;
            for (int k = 0; k < 32; k++) { double a = k / 32.0 * Math.PI * 2; l.getWorld().spawnParticle(Particle.DUST, l.clone().add(Math.cos(a) * rad, 0.2, Math.sin(a) * rad), 2, .1, 0, .1, 0, new Particle.DustOptions(Color.fromRGB(120, 255, 60), 1.6f)); }
            l.getWorld().spawnParticle(Particle.EXPLOSION, l, g ? 3 : 1); l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.4f);
            for (Player p : l.getWorld().getPlayers()) { double d = p.getLocation().distance(l); if (d > rad) continue;
                p.damage(g ? 9 : 5, c); p.setVelocity(p.getLocation().toVector().subtract(l.toVector()).setY(0).normalize().multiply(g ? 1.3 : 0.9).setY(0.5)); }
        }, 15);
    }
    private Player nearest(List<Player> ps, Location l) { Player b = null; double d = 1e9; for (Player p : ps) { if (p.getGameMode() == GameMode.SPECTATOR) continue; double x = p.getLocation().distanceSquared(l); if (x < d) { d = x; b = p; } } return b; }
    private void throwMini(Creeper c, Player tg, int n) { Kostra.act(c, "hod"); Bukkit.getScheduler().runTaskLater(pl, () -> { if (c.isValid() && tg.isValid() && tg.getWorld() == c.getWorld()) hurl(c, tg, n); }, n > 1 ? 13 : 10); }
    private void hurl(Creeper c, Player tg, int n) {
        for (int k = 0; k < n; k++) {
            Location from = c.getEyeLocation();
            TNTPrimed tn = c.getWorld().spawn(from, TNTPrimed.class, x -> { x.setFuseTicks(34 + r.nextInt(10)); x.setYield(1.6f); x.setSource(c);
                x.getPersistentDataContainer().set(MINI, PersistentDataType.BYTE, (byte) 1); });
            Vector v = tg.getLocation().toVector().subtract(from.toVector()); double d = v.length();
            v.normalize().multiply(Math.min(1.1, 0.25 + d * 0.07)).setY(0.35 + d * 0.02).add(new Vector(r.nextGaussian() * .08, 0, r.nextGaussian() * .08));
            tn.setVelocity(v);
            // malinké TNT
            ItemDisplay d2 = Kostra.prop(from, "minibomba_telo", 1.1f, 4); tn.addPassenger(d2); int[] spin = {0};
            Bukkit.getScheduler().runTaskTimer(pl, q -> { if (!d2.isValid() || !tn.isValid()) { d2.remove(); q.cancel(); return; } d2.setInterpolationDelay(0); d2.setInterpolationDuration(4); d2.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateY(spin[0] * .4f).rotateX(++spin[0] * 1.3f), new org.joml.Vector3f(1.1f), new org.joml.Quaternionf()));
                d2.getWorld().spawnParticle(Particle.SMOKE, d2.getLocation().add(0, .3, 0), 2, .05, .05, .05, .01); }, 1, 4);
            tn.setInvisible(true);
        }
        c.getWorld().playSound(c.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1f, 0.6f);
    }
    @EventHandler public void miniBoom(EntityExplodeEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(MINI)) return;
        e.blockList().clear(); for (Entity p : e.getEntity().getPassengers()) p.remove();
    }
    @EventHandler public void miniHurt(EntityDamageByEntityEvent e) {
        if (e.getDamager().getPersistentDataContainer().has(MINI) && e.getEntity() instanceof Creeper c && c.getPersistentDataContainer().has(MUT)) e.setCancelled(true);
        if (e.getDamager().getPersistentDataContainer().has(MINI) && e.getEntity() instanceof Player) e.setDamage(Math.min(e.getDamage(), 7));
    }
    @EventHandler public void death(EntityDeathEvent e) {
        String m = e.getEntity().getPersistentDataContainer().get(MUT, PersistentDataType.STRING); if (m == null) return;
        e.getDrops().clear(); e.setDroppedExp(m.endsWith(":g") ? 200 : 15);
        if (m.endsWith(":g")) {
            e.getDrops().add(radPowder(8 + r.nextInt(5)));
            int y = java.time.Year.now().getValue(); String k = "nuke.claimed." + y;
            if (y >= 2027 && !pl.getConfig().getBoolean(k)) { pl.getConfig().set(k, true); pl.saveConfig(); e.getDrops().add(nuke(y));
                Bukkit.broadcast(U.c("&4&l☢ &cNěkdo získal &4&lATOMOVKU " + y + "&c! Jediná letos.")); }
        } else e.getDrops().add(radPowder(1 + r.nextInt(2)));
        e.getEntity().getWorld().spawnParticle(Particle.DUST, e.getEntity().getLocation().add(0, 1, 0), 40, .5, .7, .5, 0, new Particle.DustOptions(Color.fromRGB(70, 255, 60), 1.5f));
    }
    private void end(Temple t, boolean win) {
        t.state = win ? 2 : 0; t.resetAt = System.currentTimeMillis() + 30 * 60_000L;
        World w = t.c.getWorld();
        for (UUID u : t.mobs) { Entity en = Bukkit.getEntity(u); if (en != null) en.remove(); } t.mobs.clear();
        for (int dy = 0; dy < 3; dy++) for (int dx = -1; dx <= 1; dx++) w.getBlockAt(t.c.getBlockX() + dx, t.c.getBlockY() + dy, t.c.getBlockZ() - R - 1).setType(Material.AIR, true);
        if (t.bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(t.bar);
        if (win) { Kostra.gone(t.bomb); t.bomb = null; w.spawnParticle(Particle.BLOCK, t.c.clone().add(.5, 1.5, .5), 160, 1, 1, 1, 0, Material.REDSTONE_BLOCK.createBlockData()); for (Player p : players(t)) p.sendTitle("§a☢ Chrám vyčištěn!", "§7Seber odměny", 10, 50, 15);
            for (Entity e : t.c.clone().add(0.5, 0, 0.5).getNearbyEntities(3, 4, 3)) if (t.id.equals(e.getPersistentDataContainer().get(TID, PersistentDataType.STRING))) e.remove();
            w.playSound(t.c, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f); }
    }
    @EventHandler(priority = EventPriority.HIGH) public void noMine(BlockBreakEvent e) { Temple t = at(e.getBlock().getLocation()); if (t != null && t.state == 1 && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🔒 Chrám je zavřený – nejde těžit."); } }
    @EventHandler(priority = EventPriority.HIGH) public void noBuild(BlockPlaceEvent e) { Temple t = at(e.getBlock().getLocation()); if (t != null && t.state == 1 && !SvLife.bypass(e.getPlayer()) && !isNuke(e.getItemInHand())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🔒 Chrám je zavřený."); } }

    // ---------------- předměty ----------------
    public static ItemStack radPowder(int n) {
        ItemStack it = U.item(Material.GUNPOWDER, n, "&a☢ Radioaktivní střelný prach", "&7Z mutantních creeperů v džungli", "&7Svítí a trochu hřeje…");
        var m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); m.setItemModel(new NamespacedKey("squarestar", "rad_gunpowder")); it.setItemMeta(m); return U.tag(it, "ss_tmp", "radpowder");
    }
    public static ItemStack nuke(int year) {
        ItemStack it = U.item(Material.TNT, 1, "&4&l☢ ATOMOVKA " + year, "&7Jediná za rok " + year + ".", "&cV PvP zóně: pravý klik na zem = odpálení", "&7Jinde: postav ji jako výstavku", "&8Shift + pravý klik na výstavku = vzít zpět");
        var m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); m.setMaxStackSize(1); m.setItemModel(new NamespacedKey("squarestar", "nuke")); it.setItemMeta(m); return U.tag(it, "ss_tmp", "nuke:" + year);
    }
    private static boolean isNuke(ItemStack it) { String t = U.tagOf(it, "ss_tmp"); return t != null && t.startsWith("nuke:"); }

    @EventHandler(priority = EventPriority.HIGH) public void useNuke(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || !isNuke(e.getItem()) || e.getClickedBlock() == null) return;
        e.setCancelled(true); Player p = e.getPlayer(); String tag = U.tagOf(e.getItem(), "ss_tmp");
        Location l = e.getClickedBlock().getRelative(e.getBlockFace()).getLocation().add(0.5, 0, 0.5);
        boolean pvp = SvSurvival.SURV.equals(l.getWorld().getName()) && SvLife.pvpZone(l.getX());
        e.getItem().setAmount(e.getItem().getAmount() - 1);
        if (!pvp) {   // výstavka
            ItemStack show = new ItemStack(Material.PAPER); { var sm = show.getItemMeta(); sm.setItemModel(new NamespacedKey("squarestar", "nuke")); show.setItemMeta(sm); }
            float yaw = p.getLocation().getYaw();
            l.getWorld().spawn(l.clone().add(0, 0.9, 0), ItemDisplay.class, d -> { d.setItemStack(show); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.AxisAngle4f((float) Math.toRadians(-yaw), 0, 1, 0), new org.joml.Vector3f(2.2f), new org.joml.AxisAngle4f()));
                d.setGlowing(true); d.setGlowColorOverride(Color.fromRGB(255, 40, 40)); d.getPersistentDataContainer().set(NUKE_D, PersistentDataType.STRING, tag + "|" + p.getUniqueId()); });
            l.getWorld().spawn(l.clone().add(0, 2.4, 0), TextDisplay.class, t -> { t.text(U.c("&4&l☢ " + tag.replace("nuke:", "ATOMOVKA ") + "\n&7vystavuje " + p.getName())); t.setBillboard(Display.Billboard.CENTER);
                t.getPersistentDataContainer().set(NUKE_D, PersistentDataType.STRING, tag + "|" + p.getUniqueId()); });
            l.getWorld().spawn(l, Interaction.class, i -> { i.setInteractionWidth(1.6f); i.setInteractionHeight(1.6f); i.getPersistentDataContainer().set(NUKE_D, PersistentDataType.STRING, tag + "|" + p.getUniqueId()); });
            U.bar(p, "&a☢ Atomovka vystavena. &7(odpálit jde jen v PvP zóně)"); return;
        }
        detonate(l, p);
    }
    @EventHandler public void pickNuke(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction i)) return; String v = i.getPersistentDataContainer().get(NUKE_D, PersistentDataType.STRING); if (v == null) return;
        e.setCancelled(true); Player p = e.getPlayer(); String[] a = v.split("\\|");
        if (!p.isSneaking()) { U.bar(p, "&4☢ " + a[0].replace("nuke:", "Atomovka ") + " &7– Shift + pravý klik = vzít"); return; }
        if (!p.getUniqueId().toString().equals(a[1]) && !SvLife.bypass(p)) { U.bar(p, "&cTohle není tvoje atomovka."); return; }
        for (Entity en : i.getLocation().getNearbyEntities(1.5, 3, 1.5)) if (v.equals(en.getPersistentDataContainer().get(NUKE_D, PersistentDataType.STRING))) en.remove();
        i.remove(); p.getInventory().addItem(nuke(Integer.parseInt(a[0].substring(5))));
    }
    private void detonate(Location l, Player p) {
        World w = l.getWorld();
        Bukkit.broadcast(U.c("&4&l☢ ATOMOVKA &cbyla odpálena v PvP zóně! &7(" + l.getBlockX() + " " + l.getBlockZ() + ")"));
        final int[] t = {200};
        Bukkit.getScheduler().runTaskTimer(pl, task -> {
            t[0] -= 10;
            if (t[0] > 0) { w.playSound(l, Sound.BLOCK_NOTE_BLOCK_PLING, 4f, t[0] % 20 == 0 ? 0.5f : 0.7f);
                for (Player q : w.getPlayers()) if (q.getLocation().distance(l) < 120) cz.adrrex.squarestar.Hud.send(q, U.c("&4&l☢ ODPÁLENÍ ZA " + (t[0] / 20) + " s"));
                w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 20, .4, .4, .4, 0, new Particle.DustOptions(Color.RED, 2f)); return; }
            task.cancel();
            w.createExplosion(l, 24f, true, true, p);     // 6× TNT (síla 4)
            w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 16f, 0.3f); w.playSound(l, Sound.ENTITY_WARDEN_SONIC_BOOM, 16f, 0.4f);
            // hřib
            new BukkitMushroom(w, l).runTaskTimer(pl, 1, 2);
        }, 0, 10);
    }
    private static final class BukkitMushroom extends org.bukkit.scheduler.BukkitRunnable {
        final World w; final Location l; int i = 0; BukkitMushroom(World w, Location l) { this.w = w; this.l = l; }
        @Override public void run() {
            if (++i > 120) { cancel(); return; }
            double h = Math.min(40, i * 0.8);
            w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, l.clone().add(0, h * 0.5, 0), 12, 1.5, h * 0.25, 1.5, 0.02);
            for (int k = 0; k < 24; k++) { double a = k / 24.0 * Math.PI * 2, rad = 6 + Math.min(12, i * 0.2);
                w.spawnParticle(Particle.LARGE_SMOKE, l.clone().add(Math.cos(a) * rad, h, Math.sin(a) * rad), 2, 1, 1, 1, 0.01);
                if (i < 40) w.spawnParticle(Particle.FLAME, l.clone().add(Math.cos(a) * rad * 0.6, h - 2, Math.sin(a) * rad * 0.6), 1, .5, .5, .5, 0.01); }
        }
    }
}
