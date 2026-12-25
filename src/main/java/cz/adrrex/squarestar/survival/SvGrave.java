package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.Location;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Smrt ve survivalu: výchozí věci (batoh i s obsahem, domov…) zůstanou hráči a vrátí se po respawnu,
 * ostatní věci (i brnění) se uloží do hrobu = truhly na místě smrti, kterou otevře jen majitel.
 */
public class SvGrave implements Listener {
    private static final String[] KIT = {"home", "backpack", "recipes", "emotes", "music"};
    private final SquareStar pl;
    private final Map<UUID, List<ItemStack>> keep = new HashMap<>();
    public SvGrave(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    private static boolean kit(ItemStack it) { if (it == null) return false; for (String id : KIT) if (SvItems.is(it, id)) return true; return false; }

    @EventHandler(priority = EventPriority.HIGH) public void death(PlayerDeathEvent e) {
        Player p = e.getEntity(); if (!SvSurvival.is(p.getWorld()) || e.getKeepInventory()) return;
        SvExtras.flushPack(p);
        List<ItemStack> kept = new ArrayList<>(), grave = new ArrayList<>();
        for (ItemStack it : e.getDrops()) { if (it == null || it.getType().isAir()) continue; if (kit(it)) kept.add(it); else grave.add(it); }
        e.getDrops().clear();
        if (!kept.isEmpty()) keep.put(p.getUniqueId(), kept);
        if (grave.isEmpty()) return;
        Location at = spot(p.getLocation());
        Block b1 = at.getBlock(), b2 = b1.getRelative(1, 0, 0);
        b1.setType(Material.CHEST, false);
        List<Block> chests = new ArrayList<>(List.of(b1));
        if (grave.size() > 27) { b2.setType(Material.CHEST, false); chests.add(b2); }
        int i = 0;
        for (Block b : chests) { if (!(b.getState() instanceof Chest c)) continue;
            c.getPersistentDataContainer().set(U.key("grave_owner"), PersistentDataType.STRING, p.getUniqueId().toString());
            c.customName(U.c("&8☠ Hrob " + p.getName())); c.update();
            var inv = ((Chest) b.getState()).getBlockInventory();
            for (int s = 0; s < 27 && i < grave.size(); s++, i++) inv.setItem(s, grave.get(i)); }
        for (; i < grave.size(); i++) at.getWorld().dropItemNaturally(at, grave.get(i));   // víc než 54 stacků (nemělo by nastat)
        Block sign = b1.getRelative(0, 1, 0); if (sign.getType().isAir()) { sign.setType(Material.OAK_SIGN, false);
            if (sign.getState() instanceof Sign s) { var f = s.getSide(Side.FRONT); f.line(0, U.c("&4☠ HROB")); f.line(1, net.kyori.adventure.text.Component.text(p.getName())); f.line(2, U.c("&7jen pro majitele")); s.update(); } }
        U.msg(p, "&c☠ Umřel jsi. &7Tvoje věci jsou v &fhrobu &7na &f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "&7. Batoh a výchozí věci máš u sebe.");
        pl.getLogger().info("Hrob " + p.getName() + " na " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + " (" + grave.size() + " stacku)");
    }
    /** místo pro hrob: kde umřel; ve voidu / lávě / ve vzduchu nad nicotou na nejvyšší pevný blok */
    private static Location spot(Location l) {
        World w = l.getWorld(); Location s = l.getBlock().getLocation();
        if (s.getY() < w.getMinHeight() + 1 || s.getY() > w.getMaxHeight() - 3 || s.getBlock().getType() == Material.LAVA || !s.getBlock().isPassable()) {
            s.setY(Math.max(w.getMinHeight() + 1, w.getHighestBlockYAt(s, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1)); }
        return s;
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) {
        List<ItemStack> k = keep.remove(e.getPlayer().getUniqueId()); if (k == null) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (ItemStack it : k) p.getInventory().addItem(it).values().forEach(l -> p.getWorld().dropItemNaturally(p.getLocation(), l)); }, 2);
    }
    private static UUID owner(Block b) {
        if (b.getType() != Material.CHEST || !(b.getState() instanceof Chest c)) return null;
        String s = c.getPersistentDataContainer().get(U.key("grave_owner"), PersistentDataType.STRING); return s == null ? null : UUID.fromString(s);
    }
    @EventHandler(priority = EventPriority.HIGH) public void open(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        UUID o = owner(e.getClickedBlock()); if (o == null) return;
        if (!o.equals(e.getPlayer().getUniqueId()) && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c☠ Tohle je cizí hrob."); }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void brk(BlockBreakEvent e) {
        UUID o = owner(e.getBlock()); if (o == null) return;
        if (!o.equals(e.getPlayer().getUniqueId()) && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c☠ Cizí hrob nejde rozbít."); }
    }
    @EventHandler(priority = EventPriority.HIGH) public void openInv(org.bukkit.event.inventory.InventoryOpenEvent e) {
        Location l = e.getInventory().getLocation(); if (l == null || !(e.getPlayer() instanceof org.bukkit.entity.Player p)) return;
        UUID o = owner(l.getBlock()); if (o != null && !o.equals(p.getUniqueId()) && !SvLife.bypass(p)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void hopper(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        Location l = e.getSource().getLocation(); if (l != null && owner(l.getBlock()) != null) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void pistonG(org.bukkit.event.block.BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(b -> owner(b) != null)) e.setCancelled(true); }
    @EventHandler public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> owner(b) != null); }
}
