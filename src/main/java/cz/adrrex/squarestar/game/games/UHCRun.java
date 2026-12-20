package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.Game;
import cz.adrrex.squarestar.game.GameManager;
import cz.adrrex.squarestar.game.GameType;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * UHC Run: rychlé UHC ve skutečném (čerstvě vygenerovaném) vanilla overworldu. Rudy se samy taví a padají dvojnásobně,
 * lístky dávají jablka. Prvních 3 minuty je klid (bez PvP), pak se začne zmenšovat world border. Po hře se svět smaže.
 */
public final class UHCRun extends Game implements Listener {
    private static final int START_SIZE = 500, END_SIZE = 40;                       // průměr borderu
    private static final int GRACE = Integer.getInteger("ss.uhc.grace", 180);
    private static final int SHRINK_FROM = Integer.getInteger("ss.uhc.shrink", 600), SHRINK_FOR = Integer.getInteger("ss.uhc.shrinkfor", 720);
    private static final int LIMIT = SHRINK_FROM + SHRINK_FOR + 180;

    public UHCRun(GameManager gm, int slot) { super(gm, GameType.UHCRUN, slot); }

    @Override protected World pickWorld() { return pl.newUhcWorld(); }
    @Override public List<String> maps() { return List.of("Náhodný overworld"); }
    @Override protected GameMode mode() { return GameMode.SURVIVAL; }
    @Override protected Dmg damage() { return Dmg.NORMAL; }
    @Override protected boolean hunger() { return true; }
    @Override protected boolean canDrop() { return true; }
    @Override public Double gravity() { return 0.08; }
    @Override protected int timeLimit() { return LIMIT; }
    @Override protected int voidY() { return w.getMinHeight() - 10; }
    @Override protected int waitY() { return 300; }
    @Override protected Location specSpot() { return U.center(w, 0, 140, 0); }
    @Override public boolean owns(Location l) { return l.getWorld() == w; }

    @Override protected void buildMap(U.BlockQueue.Builder b) { /* mapu generuje Minecraft */ }
    @Override protected void afterBuild() {
        Bukkit.getPluginManager().registerEvents(this, pl);
        WorldBorder wb = w.getWorldBorder();
        // čekárna je daleko od středu (x=1000), proto je hranice zatím obří a bez zranění; zapne se až po přenosu hráčů (start())
        wb.setCenter(0, 0); wb.setSize(50000000); wb.setDamageAmount(0); wb.setDamageBuffer(1.0); wb.setWarningDistance(12);
    }
    @Override protected void onDestroy() {
        HandlerList.unregisterAll(this);
        World dead = w;
        Bukkit.getScheduler().runTaskLater(pl, () -> pl.deleteUhcWorld(dead), 200);   // až se dočistí čekárna a všichni odejdou
    }

    // ---------------- pravidla ----------------
    @Override public boolean canBreak(Player p, Block b) { return true; }
    @Override public boolean canPlace(Player p, Block b) { return b.getY() < w.getMaxHeight() - 2; }
    @Override public boolean onPvp(Player victim, Player attacker, EntityDamageByEntityEvent e) {
        if (time < GRACE) { U.msg(attacker, "&7Ještě je klid zbraní! &eZbývá " + (GRACE - time) + " s."); return false; }
        return true;
    }

    /** auto-smelt (cutclean), dvojité rudy, jablka z lístků */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void drops(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (state != State.RUNNING || !alive.contains(p) || e.getBlock().getWorld() != w) return;
        Material m = e.getBlock().getType();
        ItemStack drop = switch (m) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> new ItemStack(Material.IRON_INGOT, 2);
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> new ItemStack(Material.GOLD_INGOT, 2);
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> new ItemStack(Material.COPPER_INGOT, 3);
            case COAL_ORE, DEEPSLATE_COAL_ORE -> new ItemStack(Material.COAL, 2);
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> new ItemStack(Material.DIAMOND, rnd.nextInt(3) == 0 ? 2 : 1);
            case SAND -> new ItemStack(Material.GLASS, 1);
            case GRAVEL -> new ItemStack(Material.FLINT, 1);
            default -> Tag.LEAVES.isTagged(m) && rnd.nextInt(100) < 45 ? new ItemStack(Material.APPLE, 1) : null;
        };
        if (drop == null) return;
        e.setDropItems(false);
        w.dropItemNaturally(e.getBlock().getLocation().add(0.5, 0.5, 0.5), drop);
        if (m.name().endsWith("_ORE")) e.setExpToDrop(3);
    }

    // ---------------- průběh ----------------
    @Override protected void start() {
        int n = players.size(), i = 0;
        for (Player p : players) {
            double ang = i++ * Math.PI * 2 / Math.max(1, n) + rnd.nextDouble() * 0.3;
            int r = 90 + rnd.nextInt(110);
            int cx = (int) Math.round(Math.cos(ang) * r) >> 4, cz = (int) Math.round(Math.sin(ang) * r) >> 4;
            kit(p);
            spot(p, cx, cz, ang, 0);
        }
        w.setTime(6000);
        Bukkit.getScheduler().runTaskLater(pl, () -> {                       // hranice až když jsou všichni přenesení (přenos čeká na načtení chunků)
            if (state != State.RUNNING) return;
            WorldBorder wb = w.getWorldBorder();
            wb.setSize(START_SIZE); wb.setDamageAmount(2.0);
        }, 20 * 12);
        broadcast("&eSbírej suroviny v &aoverworldu&e – rudy se &6samy taví&e a padají dvojnásobně! &7Prvních &f" + (GRACE >= 60 ? GRACE / 60 + " min" : GRACE + " s") + "&7 je klid zbraní. Za &f" + (SHRINK_FROM >= 60 ? SHRINK_FROM / 60 + " min" : SHRINK_FROM + " s") + "&7 se začne zmenšovat hrací plocha.");
    }

    /** místo na souši hledá v chunku načteném NA POZADÍ (dřív se generovalo až 80 chunků naráz a server zamrzl) */
    private void spot(Player p, int cx, int cz, double ang, int tries) {
        w.getChunkAtAsync(cx, cz).thenAccept(c -> {
            if (state != State.RUNNING || !p.isOnline()) return;
            Location best = null;
            for (int k = 0; k < 40 && best == null; k++) {
                int x = (cx << 4) + rnd.nextInt(16), z = (cz << 4) + rnd.nextInt(16);
                int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                Material under = w.getBlockAt(x, y, z).getType();
                if (y < 62 || under == Material.WATER || under == Material.LAVA || under == Material.ICE || Tag.LEAVES.isTagged(under)) continue;
                best = U.center(w, x, y + 1, z);
            }
            if (best == null && tries < 6) { int nx = cx + (int) Math.round(Math.cos(ang + 1.3) * 2), nz = cz + (int) Math.round(Math.sin(ang + 1.3) * 2); spot(p, nx, nz, ang + 1.3, tries + 1); return; }
            if (best == null) best = U.center(w, (cx << 4) + 8, w.getHighestBlockYAt((cx << 4) + 8, (cz << 4) + 8) + 1, (cz << 4) + 8);
            best.setDirection(new Vector(-best.getX(), 0, -best.getZ()));
            // načti i okolní chunky, pak teleport kousek nad zem + chvíli pomalé padání (dřív hráč propadl, než klient dostal terén)
            final Location to = best.add(0, 0.5, 0); int bx = to.getBlockX() >> 4, bz = to.getBlockZ() >> 4;
            java.util.List<java.util.concurrent.CompletableFuture<?>> fs = new java.util.ArrayList<>();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) fs.add(w.getChunkAtAsync(bx + dx, bz + dz));
            java.util.concurrent.CompletableFuture.allOf(fs.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> {
                if (!p.isOnline()) return;
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 80, 0, false, false, false));
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.RESISTANCE, 100, 4, false, false, false));
                p.teleportAsync(to); }));
        });
    }

    private void kit(Player p) {
        var inv = p.getInventory();
        inv.clear();
        ItemStack pick = unb(Material.IRON_PICKAXE); pick.addUnsafeEnchantment(Enchantment.EFFICIENCY, 3); inv.addItem(pick);
        ItemStack axe = unb(Material.IRON_AXE); axe.addUnsafeEnchantment(Enchantment.EFFICIENCY, 3); inv.addItem(axe);
        ItemStack sh = unb(Material.IRON_SHOVEL); sh.addUnsafeEnchantment(Enchantment.EFFICIENCY, 3); inv.addItem(sh);
        inv.addItem(unb(Material.STONE_SWORD));
        inv.addItem(new ItemStack(Material.COOKED_BEEF, 16));
        inv.addItem(new ItemStack(Material.CRAFTING_TABLE, 1));
        inv.addItem(new ItemStack(Material.WATER_BUCKET, 1));
    }
    private static ItemStack unb(Material m) { ItemStack it = new ItemStack(m); ItemMeta im = it.getItemMeta(); im.setUnbreakable(true); it.setItemMeta(im); return it; }

    @Override protected void second() {
        if (time == GRACE) broadcast("&c&lKlid zbraní skončil! &7PvP je zapnuté.");
        if (time == SHRINK_FROM - 30) broadcast("&6Za 30 sekund se začne zmenšovat hrací plocha!");
        if (time == SHRINK_FROM) {
            w.getWorldBorder().setSize(END_SIZE, SHRINK_FOR);
            broadcast("&c&lBorder se zmenšuje! &7Drž se uvnitř, jinak dostaneš poškození.");
        }
    }

    @Override protected String status(Player p) {
        String ph = time < GRACE ? "&aklid &7(" + (GRACE - time) + " s)" : time < SHRINK_FROM ? "&cPvP" : "&6zmenšuje se";
        return "&7Naživu: &a" + alive.size() + " &8| " + ph + " &8| &7Border: &f" + (int) (w.getWorldBorder().getSize() / 2) + " &8| &e" + fmt(LIMIT - time);
    }
}
