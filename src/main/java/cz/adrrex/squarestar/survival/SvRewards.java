package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Survival: odměny (XP serveru + mince) za těžbu, lov a čas ve hře; výchozí věci (batoh, domov…) nejdou dát do truhly. */
public class SvRewards implements Listener {
    private static final String[] KIT = {"home", "backpack", "recipes", "emotes", "music", "mobil"};
    private final SquareStar pl;
    private final Map<UUID, int[]> pending = new HashMap<>();   // [xp, mince] – sečte se a ukáže jednou za chvíli

    public SvRewards(SquareStar pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::flush, 40, 40);
        // za každých 10 minut hraní survivalu
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) if (SvSurvival.is(p.getWorld())) give(p, 10, 5); }, 12000, 12000);
    }

    private void give(Player p, int xp, int coins) { int[] a = pending.computeIfAbsent(p.getUniqueId(), k -> new int[2]); a[0] += xp; a[1] += coins; }
    private void flush() {
        for (var en : pending.entrySet()) { Player p = Bukkit.getPlayer(en.getKey()); int[] a = en.getValue(); if (p == null || (a[0] == 0 && a[1] == 0)) continue;
            if (a[0] > 0 && pl.levels != null) pl.levels.add(p, a[0], "survival", true);
            if (a[1] > 0 && pl.coins != null) pl.coins.add(p, a[1], "survival", true);
            U.bar(p, "&b+" + a[0] + " XP" + (a[1] > 0 ? " &6+" + a[1] + " " + cz.adrrex.squarestar.Coins.ICON : ""));
            a[0] = 0; a[1] = 0; }
    }

    // ---- těžba (jen rudy, ne se Silk Touch – jinak by šlo rudu pokládat a těžit pořád dokola) ----
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void mine(BlockBreakEvent e) {
        Player p = e.getPlayer(); if (!SvSurvival.is(p.getWorld()) || p.getGameMode() != org.bukkit.GameMode.SURVIVAL) return;
        ItemStack tool = p.getInventory().getItemInMainHand(); if (tool.containsEnchantment(Enchantment.SILK_TOUCH)) return;
        String n = e.getBlock().getType().name();
        int[] r = n.contains("ANCIENT_DEBRIS") ? new int[]{10, 5} : n.contains("DIAMOND_ORE") || n.contains("EMERALD_ORE") ? new int[]{8, 3}
                : n.contains("GOLD_ORE") || n.contains("REDSTONE_ORE") || n.contains("LAPIS_ORE") ? new int[]{3, 0}
                : n.contains("IRON_ORE") || n.contains("COPPER_ORE") || n.equals("NETHER_QUARTZ_ORE") ? new int[]{2, 0} : n.contains("COAL_ORE") ? new int[]{1, 0} : null;
        if (r != null) give(p, r[0], r[1]);
    }

    // ---- lov ----
    @EventHandler(priority = EventPriority.MONITOR) public void kill(EntityDeathEvent e) {
        LivingEntity m = e.getEntity(); Player p = m.getKiller(); if (p == null || !SvSurvival.is(m.getWorld()) || !(m instanceof Enemy)) return;
        var t = m.getScoreboardTags();
        if (t.contains("sv_boss")) give(p, 100, 50); else if (t.contains("sv_elite")) give(p, 15, 5); else give(p, 2, 0);
    }

    // ---- výchozí věci nejdou do truhel ----
    private static boolean kit(ItemStack it) { if (it == null || it.getType() == Material.AIR) return false; for (String id : KIT) if (SvItems.is(it, id)) return true; return false; }
    private static boolean container(InventoryType t) { return t != InventoryType.CRAFTING && t != InventoryType.PLAYER && t != InventoryType.CREATIVE; }
    @EventHandler(ignoreCancelled = true) public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !container(e.getView().getTopInventory().getType())) return;
        ItemStack hot = e.getHotbarButton() >= 0 ? p.getInventory().getItem(e.getHotbarButton()) : null;
        boolean intoTop = e.getClickedInventory() == e.getView().getTopInventory();
        if ((e.isShiftClick() && !intoTop && kit(e.getCurrentItem())) || (intoTop && (kit(e.getCursor()) || kit(hot))) || e.getAction().name().equals("COLLECT_TO_CURSOR") && kit(e.getCursor())) {
            e.setCancelled(true); U.bar(p, "&cTuhle věc nejde dát do truhly – patří k tobě.");
        }
    }
    @EventHandler(ignoreCancelled = true) public void drag(InventoryDragEvent e) {
        if (!container(e.getView().getTopInventory().getType()) || !kit(e.getOldCursor())) return;
        int top = e.getView().getTopInventory().getSize();
        for (int s : e.getRawSlots()) if (s < top) { e.setCancelled(true); return; }
    }
}
