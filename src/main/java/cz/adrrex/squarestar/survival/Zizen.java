package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Žízeň v survivalu: 10 kapek nad jídlem. Ubývá pomalu, rychleji při sprintu a v horku.
 * Doplňuje se pitím (lahev, mléko, polévka, meloun…), z čutory, nebo přímo z vody: Shift + prázdná ruka + pohled na vodu.
 */
public final class Zizen implements Listener {
    public static final int MAX = 20, SIPS = 6;
    private static final Map<UUID, Double> WATER = new HashMap<>();
    private final SquareStar pl; private final NamespacedKey key = U.key("sv_water"), gift = U.key("sv_cutora"); private final Map<UUID, Integer> sip = new HashMap<>(), warned = new HashMap<>(); private int t;

    public Zizen(SquareStar pl) {
        this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::second, 40, 20);
    }
    static boolean enabled() { return SquareStar.I.getConfig().getBoolean("survival.thirst", true); }
    /** kapky pro lištu (0–20), nebo -1 = teď se neukazují (vypnuto, tvořivý režim, pod vodou jsou na tom místě bublinky) */
    public static int show(Player p) { Double w = WATER.get(p.getUniqueId()); return w == null || !enabled() || p.getRemainingAir() < p.getMaximumAir() ? -1 : (int) Math.ceil(w); }

    private boolean active(Player p) { return enabled() && SvSurvival.is(p.getWorld()) && p.getGameMode() == GameMode.SURVIVAL && !p.isDead() && !pl.survival.life.isPicking(p); }
    private double get(Player p) { return WATER.computeIfAbsent(p.getUniqueId(), u -> p.getPersistentDataContainer().getOrDefault(key, PersistentDataType.DOUBLE, (double) MAX)); }
    private void set(Player p, double v) { v = Math.max(0, Math.min(MAX, v)); WATER.put(p.getUniqueId(), v); p.getPersistentDataContainer().set(key, PersistentDataType.DOUBLE, v); }

    /** jen pro zkoušky na testovacím serveru */
    public static void test(Player p, double v) { WATER.put(p.getUniqueId(), v); }

    private void second() {
        t++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!active(p)) { WATER.remove(p.getUniqueId()); continue; }
            double w = get(p); hello(p);
            double temp = p.getLocation().getBlock().getTemperature(); boolean hot = temp >= 1.5 && !p.getWorld().hasStorm() || p.getWorld().getEnvironment() == World.Environment.NETHER || p.getFireTicks() > 0;
            double k = MAX / 1800.0 * (p.isSprinting() ? 2 : 1) * (hot ? 1.7 : 1) * (p.isInWater() ? .4 : 1);    // v klidu vydrží plná žízeň 30 minut
            double n = w - k; set(p, n); n = Math.max(0, n);
            river(p); effects(p, n);
        }
    }
    /** poprvé: čutora zdarma a krátké vysvětlení */
    private void hello(Player p) {
        var pdc = p.getPersistentDataContainer(); if (pdc.has(gift)) return; pdc.set(gift, PersistentDataType.BYTE, (byte) 1);
        ItemStack c = SvItems.item("cutora", 1); fill(c, SIPS); p.getInventory().addItem(c).values().forEach(i -> p.getWorld().dropItem(p.getLocation(), i));
        boolean en = Lang.en(p); U.msg(p, en ? "&b&l💧 New: thirst! &7Drink from the canteen you just got, from bottles, or right from a river." : "&b&l💧 Novinka: žízeň! &7Pij z čutory, kterou jsi právě dostal, z lahve, nebo rovnou z řeky.");
        U.msg(p, en ? "&7River: &ehold Shift with an empty hand and look at the water&7. Refill the canteen: &eright-click water&7." : "&7Řeka: &edrž Shift s prázdnou rukou a dívej se na vodu&7. Čutoru naplníš &epravým klikem na vodu&7.");
    }
    private void effects(Player p, double w) {
        int lvl = w <= 0 ? 3 : w <= 3 ? 2 : w <= 6 ? 1 : 0, old = warned.getOrDefault(p.getUniqueId(), 0); warned.put(p.getUniqueId(), lvl);
        if (lvl > old) { U.bar(p, lvl == 1 ? "&b💧 Máš žízeň, napij se" : lvl == 2 ? "&6💧 Velká žízeň! Zpomaluješ" : "&c💧 Umíráš žízní, rychle k vodě!"); p.playSound(p, Sound.BLOCK_POINTED_DRIPSTONE_DRIP_WATER, 1, .6f); }
        if (lvl >= 2) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 45, 0, true, false, false));
        if (lvl == 3 && t % 4 == 0 && p.getHealth() > 2) p.damage(1);     // žízeň oslabí, ale sama nezabije
    }
    private void drink(Player p, double n) { set(p, get(p) + n); warned.put(p.getUniqueId(), 0); p.playSound(p, Sound.ENTITY_GENERIC_DRINK, .8f, 1.1f); }

    // ---------------- z řeky ----------------
    private static Block water(Player p, double r) { var h = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), r, FluidCollisionMode.ALWAYS, true); Block b = h == null ? null : h.getHitBlock(); return b == null ? null : b.getType() == Material.WATER || b.getType() == Material.WATER_CAULDRON || b.getBlockData() instanceof org.bukkit.block.data.Waterlogged wl && wl.isWaterlogged() ? b : null; }
    private void river(Player p) {
        UUID u = p.getUniqueId(); Block b = p.isSneaking() && p.getInventory().getItemInMainHand().isEmpty() && get(p) < MAX - .5 ? water(p, 3) : null;
        if (b == null) { sip.remove(u); return; }
        int n = sip.merge(u, 1, Integer::sum); drink(p, 1.5); p.swingMainHand();
        Location l = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(.5)).subtract(0, .25, 0); p.getWorld().spawnParticle(Particle.SPLASH, l, 8, .1, .05, .1, 0);
        String bi = b.getBiome().getKey().getKey(); boolean salt = bi.contains("ocean") || bi.contains("beach");
        if (salt) { set(p, get(p) - 2.5); U.bar(p, "&e🌊 Mořská voda je slaná, po ní máš větší žízeň"); }
        else if (n % 4 == 0 && bi.contains("swamp")) { p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 120, 0)); U.bar(p, "&2🐸 Fuj, voda z bažiny"); }
    }

    // ---------------- čutora ----------------
    static Zizen I; { I = this; }
    /** kohoutek: naplní čutoru, lahev nebo kýbl; s prázdnou rukou se hráč napije */
    void tap(Player p, Location l) {
        ItemStack h = p.getInventory().getItemInMainHand(); l.getWorld().spawnParticle(Particle.SPLASH, l, 12, .12, .05, .12, 0);
        if (SvItems.is(h, "cutora")) { if (sips(h) < SIPS) { fill(h, SIPS); p.getInventory().setItemInMainHand(h); } U.bar(p, "&b💧 Čutora je plná"); p.getWorld().playSound(l, Sound.ITEM_BOTTLE_FILL, 1, .8f); return; }
        ItemStack out = h.getType() == Material.BUCKET ? new ItemStack(Material.WATER_BUCKET) : null;
        if (h.getType() == Material.GLASS_BOTTLE) { out = new ItemStack(Material.POTION); var m = (org.bukkit.inventory.meta.PotionMeta) out.getItemMeta(); m.setBasePotionType(org.bukkit.potion.PotionType.WATER); out.setItemMeta(m); }
        if (out != null) { h.setAmount(h.getAmount() - 1); for (ItemStack x : p.getInventory().addItem(out).values()) p.getWorld().dropItem(p.getLocation(), x); p.getWorld().playSound(l, Sound.ITEM_BUCKET_FILL, .8f, 1.2f); return; }
        if (active(p) && get(p) < MAX) { drink(p, 3); return; } p.getWorld().playSound(l, Sound.BLOCK_WATER_AMBIENT, .8f, 1.6f);
    }
    static int sips(ItemStack it) { return SIPS - it.getDataOrDefault(DataComponentTypes.DAMAGE, 0); }
    /** plnost ukazuje proužek na předmětu; prázdná čutora nejde pít */
    static void fill(ItemStack it, int n) {
        it.setData(DataComponentTypes.MAX_STACK_SIZE, 1); it.setData(DataComponentTypes.MAX_DAMAGE, SIPS); it.setData(DataComponentTypes.DAMAGE, SIPS - n);
        if (n > 0) it.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().animation(ItemUseAnimation.DRINK).consumeSeconds(1.1f).hasConsumeParticles(false).sound(org.bukkit.Registry.SOUNDS.getKey(Sound.ENTITY_GENERIC_DRINK)).build()); else it.unsetData(DataComponentTypes.CONSUMABLE);
    }
    @EventHandler(priority = EventPriority.HIGH) public void refill(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() == null || !SvItems.is(e.getItem(), "cutora")) return;
        Player p = e.getPlayer(); ItemStack it = e.getItem(); Block b = water(p, 4.5);
        if (b != null && sips(it) < SIPS) { e.setCancelled(true); String bi = b.getBiome().getKey().getKey(); if (bi.contains("ocean")) { U.bar(p, "&e🌊 Mořská voda je slaná, najdi řeku nebo jezero"); return; }
            fill(it, SIPS); p.getInventory().setItem(e.getHand(), it); p.getWorld().playSound(p.getLocation(), Sound.ITEM_BOTTLE_FILL, 1, .8f); U.bar(p, "&b💧 Čutora je plná"); }
        else if (sips(it) <= 0) U.bar(p, "&7Čutora je prázdná, klikni s ní na vodu");
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void drink(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer(); ItemStack it = e.getItem();
        if (SvItems.is(it, "cutora")) { e.setCancelled(true); EquipmentSlot h = e.getHand(); ItemStack c = p.getInventory().getItem(h); if (!SvItems.is(c, "cutora")) return; int n = sips(c); if (n <= 0) return; fill(c, n - 1); p.getInventory().setItem(h, c); if (active(p)) drink(p, 5); return; }
        if (!active(p)) return;
        double n = switch (it.getType()) {
            case POTION, MILK_BUCKET -> 8; case HONEY_BOTTLE -> 4; case MUSHROOM_STEW, RABBIT_STEW, BEETROOT_SOUP, SUSPICIOUS_STEW -> 6; case MELON_SLICE -> 3;
            case APPLE, SWEET_BERRIES, GLOW_BERRIES, GOLDEN_APPLE, ENCHANTED_GOLDEN_APPLE, CARROT, GOLDEN_CARROT -> 1.5; case ROTTEN_FLESH, DRIED_KELP, PUFFERFISH -> -2; default -> 0; };
        if (n > 0) drink(p, n); else if (n < 0) set(p, get(p) + n);
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) { Player p = e.getPlayer(); if (SvSurvival.is(p.getWorld())) { set(p, MAX); warned.remove(p.getUniqueId()); } }
    @EventHandler public void quit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); WATER.remove(u); sip.remove(u); warned.remove(u); }
}
