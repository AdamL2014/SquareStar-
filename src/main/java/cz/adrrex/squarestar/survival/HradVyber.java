package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;

import java.util.*;

/**
 * Výběr chunků hradu stejně jako u první rezidence: hráč letí nad krajinou, sloupy v rozích ukazují chunk pod ním a smaragdem ho zabere.
 * Hotbar se mu na tu chvíli schová (i do dat hráče, takže o nic nepřijde ani při pádu serveru) a nakonec se vrátí tam, odkud vyletěl.
 */
public final class HradVyber implements Listener {
    static HradVyber I; private static final NamespacedKey INV = U.key("hrad_hotbar"); private static final String TAG = "ss_hrad"; private static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 40}; private static final int LIMIT = 5 * 60 * 20;
    private static final class V { Location back; ItemStack[] items; boolean fly, flying, ready, built; int t, last = -10, slot; }
    private final SquareStar pl; private final SvLife life; private final Map<UUID, V> all = new HashMap<>(); private final Map<UUID, Long> fight = new HashMap<>();
    HradVyber(SquareStar pl, SvLife life) { I = this; this.pl = pl; this.life = life; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::tick, 5, 5); }
    static boolean is(Player p) { return I != null && I.all.containsKey(p.getUniqueId()); }

    void start(Player p) {
        if (is(p)) return; if (!p.getWorld().getName().equals(SvSurvival.SURV)) { U.msg(p, "&cHrad se vybírá jen v survivalu. &7Jdi tam a zkus to znovu."); return; }
        if (System.currentTimeMillis() - fight.getOrDefault(p.getUniqueId(), 0L) < 15000) { U.msg(p, "&cJsi v boji, počkej chvilku."); return; } if (p.isDead() || p.isInsideVehicle() || p.isGliding() || p.getFallDistance() > 3) { U.msg(p, "&7Nejdřív si stoupni na zem."); return; }
        p.closeInventory(); V v = new V(); v.back = p.getLocation(); v.fly = p.getAllowFlight(); v.flying = p.isFlying(); PlayerInventory in = p.getInventory(); v.slot = in.getHeldItemSlot(); v.items = new ItemStack[SLOTS.length]; for (int i = 0; i < SLOTS.length; i++) { ItemStack x = in.getItem(SLOTS[i]); v.items[i] = x == null ? new ItemStack(Material.AIR) : x.clone(); }
        p.getPersistentDataContainer().set(INV, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(v.items)); for (int s : SLOTS) in.setItem(s, null); all.put(p.getUniqueId(), v); p.setInvulnerable(true); tools(p); in.setHeldItemSlot(3);
        var c = life.plotOf(Kral.seat(Kral.of(p.getUniqueId()))); World w = p.getWorld(); int x = c == null ? v.back.getBlockX() : c.cx * 16 + 8, z = c == null ? v.back.getBlockZ() : c.cz * 16 + 8;
        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(k -> Bukkit.getScheduler().runTask(pl, () -> { if (!p.isOnline() || all.get(p.getUniqueId()) != v) return; int y = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 25; p.setAllowFlight(true);
            p.teleportAsync(new Location(w, x + .5, y, z + .5, p.getYaw(), 35)).thenAccept(ok -> { if (all.get(p.getUniqueId()) != v) return; v.ready = true; p.setAllowFlight(true); p.setFlying(true); p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, .7f, 1.5f); U.title(p, "&6&l🏰 VYBER MÍSTO PRO HRAD", "&7Leť a klikni smaragdem nad chunkem, který chceš"); }); }));
    }
    private void tools(Player p) {
        boolean first = life.plotOf(Kral.seat(Kral.of(p.getUniqueId()))) == null; PlayerInventory in = p.getInventory();
        in.setItem(3, U.tag(U.item(Material.EMERALD, 1, first ? "&a&l✔ Hrad TADY" : "&a&l✔ Přidat k hradu", "&7Pravý klik: zabere chunk pod tebou"), TAG, "ok")); in.setItem(4, first ? null : U.tag(U.item(Material.REDSTONE, 1, "&c&l➖ Odebrat chunk", "&7Pravý klik: chunk pod tebou už nebude hrad"), TAG, "cut"));
        in.setItem(5, U.tag(U.item(Material.BARRIER, 1, first ? "&c&l✖ Zrušit" : "&e&l✔ Hotovo", "&7Vrátí tě tam, odkud jsi vyletěl"), TAG, "end"));
    }
    /** konec výběru: věci zpátky, létání pryč; tp = vrátit hráče na místo */
    static void end(Player p, boolean tp) {
        if (I == null) return; V v = I.all.remove(p.getUniqueId()); if (v == null) return; put(p, v.items); p.getPersistentDataContainer().remove(INV); p.getInventory().setHeldItemSlot(v.slot); p.setInvulnerable(false); p.setFallDistance(0); p.setAllowFlight(v.fly); if (v.fly) p.setFlying(v.flying); else p.setFlying(false);
        if (!tp) return; Location to = v.built ? I.life.homeAt(Kral.seat(Objects.requireNonNullElse(Kral.of(p.getUniqueId()), new Kral.Zem()))) : null; p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, false, false)); p.teleportAsync(to == null ? v.back : to); p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, .8f, 1.2f);
    }
    private static void put(Player p, ItemStack[] x) { for (int i = 0; i < SLOTS.length && i < x.length; i++) { ItemStack was = p.getInventory().getItem(SLOTS[i]); p.getInventory().setItem(SLOTS[i], x[i] == null || x[i].isEmpty() ? null : x[i]); if (was != null && !was.isEmpty() && U.tagOf(was, TAG) == null) for (ItemStack r : p.getInventory().addItem(was).values()) p.getWorld().dropItem(p.getLocation(), r); } }
/** odpojení nebo vypnutí serveru: hned vrátit věci i místo */
    static void quit(Player p) { V v = I == null ? null : I.all.get(p.getUniqueId()); if (v == null) return; end(p, false); p.teleport(v.back); }

    /** vypnutí serveru: skončit všem */
    public static void stopAll() { for (Player p : Bukkit.getOnlinePlayers()) quit(p); }

    private void tick() {
        for (UUID u : new ArrayList<>(all.keySet())) {
            Player p = Bukkit.getPlayer(u); V v = all.get(u); if (p == null) { all.remove(u); continue; } v.t += 5; if (!v.ready) { if (v.t > 600) end(p, true); continue; } Kral.Zem z = Kral.of(u);
            if (z == null || !Kral.hod(z, u).land()) { U.msg(p, "&cUž nemůžeš měnit území hradu."); end(p, true); continue; } if (v.t > LIMIT) { U.msg(p, "&7Výběr hradu po 5 minutách skončil."); end(p, true); continue; }
            if (!p.getAllowFlight()) { p.setAllowFlight(true); p.setFlying(true); } p.setInvulnerable(true); World w = p.getWorld(); int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4; if (!w.isChunkLoaded(cx, cz)) continue;
            var c = life.plotOf(Kral.seat(z)); int have = c == null ? 0 : c.chunks().size(), max = Kral.castleMax(z); boolean mine = c != null && c.has(cx, cz); String bad = mine ? null : bad(z, cx, cz, have, max);
            Particle.DustOptions d = new Particle.DustOptions(mine ? Color.fromRGB(0xFFC83D) : Color.RED, 2f); boolean free = !mine && bad == null;
            for (int[] e : new int[][]{{0, 0}, {16, 0}, {0, 16}, {16, 16}}) { int x = cx * 16 + e[0], zz = cz * 16 + e[1]; if (!w.isChunkLoaded(x >> 4, zz >> 4)) continue; int y = w.getHighestBlockAt(x, zz, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1; for (int k = 0; k < 14; k += 2) p.spawnParticle(free ? Particle.END_ROD : Particle.DUST, x, y + k, zz, 1, 0, 0, 0, 0, free ? null : d); }
            U.bar(p, (mine ? "&6🏰 Tenhle chunk už je hrad" : free ? "&a🏰 Volný chunk – klikni smaragdem" : "&c⛔ " + bad) + " &8| &7Hrad &f" + have + "/" + max);
        }
    }
    private String bad(Kral.Zem z, int cx, int cz, int have, int max) { return have >= max ? "Hrad už má všechny chunky, povyš království." : life.castleBad(Kral.seat(z), cx, cz); }
    @EventHandler(priority = EventPriority.LOWEST) public void use(PlayerInteractEvent e) {
        Player p = e.getPlayer(); V v = all.get(p.getUniqueId()); if (v == null) return; e.setCancelled(true); if (!v.ready || e.getAction() == Action.PHYSICAL || e.getItem() == null || v.t - v.last < 10) return; String k = U.tagOf(e.getItem(), TAG); if (k == null) return; v.last = v.t;
        if (k.equals("end")) { Bukkit.getScheduler().runTask(pl, () -> end(p, true)); return; } Kral.Zem z = Kral.of(p.getUniqueId()); if (z == null || !Kral.hod(z, p.getUniqueId()).land()) return; UUID st = Kral.seat(z); int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
        if (k.equals("cut")) { var c = life.plotOf(st); String no = c == null || !c.has(cx, cz) ? "Tenhle chunk není hrad." : life.castleCut(st, cx, cz) ? null : "Tenhle chunk odebrat nejde, hrad by se rozpadl na dva kusy."; if (no != null) { no(p, no); return; } p.playSound(p, Sound.BLOCK_STONE_BREAK, 1, .8f); U.msg(p, "&7Chunk už k hradu nepatří."); tools(p); return; }
        var c = life.plotOf(st); int have = c == null ? 0 : c.chunks().size(); String no = bad(z, cx, cz, have, Kral.castleMax(z)); if (no != null) { no(p, no); return; }
        life.castleAdd(st, z.name, cx, cz); life.light(p, cx, cz); p.playSound(p, Sound.BLOCK_ANVIL_USE, .7f, 1.3f); p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, -1, 0), 25, 1, .5, 1); if (have == 0) { v.built = true; Kral.I.born(z); } tools(p);
        int left = Kral.castleMax(z) - have - 1; U.msg(p, left > 0 ? "&a✔ Chunk patří hradu. &7Můžeš přidat ještě &f" + left + "&7, nebo klikni na &eHotovo&7." : "&a✔ Hrad má všechny chunky! &7Klikni na &eHotovo&7.");
    }
    private static void no(Player p, String s) { U.msg(p, "&c" + s); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 1, 1); }

    // ---------------- při výběru se nedá dělat nic jiného ----------------
    private void stop(Entity p, Cancellable e) { if (p instanceof Player q && all.containsKey(q.getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void a(BlockBreakEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void b(BlockPlaceEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void c(PlayerInteractEntityEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void d(PlayerInteractAtEntityEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void e(EntityPickupItemEvent e) { stop(e.getEntity(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void f(PlayerDropItemEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void g(PlayerSwapHandItemsEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void h(InventoryClickEvent e) { stop(e.getWhoClicked(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void i(InventoryOpenEvent e) { stop(e.getPlayer(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void k(EntityDamageByEntityEvent e) { Entity q = e.getDamager() instanceof Projectile r && r.getShooter() instanceof Entity s ? s : e.getDamager(); stop(q, e); stop(e.getEntity(), e); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void l(EntityDamageByEntityEvent e) { Entity q = e.getDamager() instanceof Projectile r && r.getShooter() instanceof Entity s ? s : e.getDamager(); if (q instanceof Player x && e.getEntity() instanceof Player y && x != y) { long t = System.currentTimeMillis(); fight.put(x.getUniqueId(), t); fight.put(y.getUniqueId(), t); } }
    @EventHandler(priority = EventPriority.LOWEST) public void m(PlayerCommandPreprocessEvent e) { if (is(e.getPlayer())) { e.setCancelled(true); U.msg(e.getPlayer(), "&7Nejdřív dokonči výběr hradu: &eklikni na Hotovo &7(bariéra)."); } }
    @EventHandler(priority = EventPriority.LOWEST) public void n(PlayerTeleportEvent e) { if (is(e.getPlayer()) && e.getTo().getWorld() != e.getFrom().getWorld()) end(e.getPlayer(), false); }
    /** smrt (třeba /kill): místo nástrojů vypadnou schované věci */
    @EventHandler(priority = EventPriority.LOWEST) public void o(PlayerDeathEvent e) { V v = all.get(e.getPlayer().getUniqueId()); if (v == null) return; e.getDrops().removeIf(x -> U.tagOf(x, TAG) != null); if (!e.getKeepInventory()) for (ItemStack x : v.items) if (!x.isEmpty()) e.getDrops().add(x); end(e.getPlayer(), false); }
    @EventHandler(priority = EventPriority.MONITOR) public void q(PlayerQuitEvent e) { fight.remove(e.getPlayer().getUniqueId()); }
    /** server spadl uprostřed výběru: schované věci se vrátí po připojení */
    @EventHandler public void join(PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> rescue(e.getPlayer()), 60); }
    @EventHandler(priority = EventPriority.MONITOR) public void world(PlayerChangedWorldEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> rescue(e.getPlayer()), 40); }
    private void rescue(Player p) {
        if (!p.isOnline() || is(p) || !SvSurvival.is(p.getWorld())) return; byte[] d = p.getPersistentDataContainer().get(INV, PersistentDataType.BYTE_ARRAY); if (d == null) return; p.getPersistentDataContainer().remove(INV); boolean had = false; for (ItemStack x : p.getInventory().getContents()) if (x != null && U.tagOf(x, TAG) != null) had = true; if (!had) return;
        for (int i = 0; i < p.getInventory().getSize(); i++) { ItemStack x = p.getInventory().getItem(i); if (x != null && U.tagOf(x, TAG) != null) p.getInventory().setItem(i, null); } put(p, ItemStack.deserializeItemsFromBytes(d)); if (p.getGameMode() == GameMode.SURVIVAL) { p.setFlying(false); p.setAllowFlight(false); } p.setInvulnerable(false); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 600, 0, false, false, false));
    }
}
