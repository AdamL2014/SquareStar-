package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.Lootable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

/**
 * Jako mód Lootr: vygenerované truhly (vesnice, doly, chrámy, lodě…) mají pro každého hráče vlastní loot.
 * Truhla si pamatuje svou loot tabulku, každý hráč dostane vlastní okno s vlastním lootem (uložený v truhle podle UUID).
 * Lootovou truhlu nejde rozbít (jen admin), aby si ji nikdo nevzal všem.
 */
public class SvLoot implements Listener {
    private final SquareStar pl;
    private final Random rnd = new Random();
    public SvLoot(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    static final class View implements InventoryHolder { Inventory inv; PersistentDataContainer store; Runnable save; java.util.UUID who; @Override public @NotNull Inventory getInventory() { return inv; } }
    private static NamespacedKey table() { return U.key("loot_table"); }
    private static NamespacedKey of(java.util.UUID u) { return U.key("loot_" + u.toString().replace("-", "")); }

    /** loot tabulku přesuneme do vlastních dat (vanilla by ji při prvním otevření smazala a naplnila truhlu jen jednou) */
    private static String claimTable(Lootable l, PersistentDataContainer pdc) {
        String t = pdc.get(table(), PersistentDataType.STRING);
        if (t == null && l.getLootTable() != null) { t = l.getLootTable().getKey().toString(); pdc.set(table(), PersistentDataType.STRING, t); }
        if (t != null && l.getLootTable() != null) l.setLootTable(null);
        return t;
    }

    @EventHandler(priority = EventPriority.HIGH) public void open(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || e.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) return;
        Player p = e.getPlayer(); if (!SvSurvival.is(p.getWorld()) || p.isSneaking() && !p.getInventory().getItemInMainHand().getType().isAir()) return;
        Block b = e.getClickedBlock(); if (!(b.getState() instanceof Container c) || !(c instanceof Lootable lt)) return;
        PersistentDataContainer pdc = c.getPersistentDataContainer();
        String t = claimTable(lt, pdc); if (t == null) return;
        c.update();
        e.setCancelled(true);
        String title = c.getInventory().getType() == org.bukkit.event.inventory.InventoryType.BARREL ? "Sud" : "Truhla";
        show(p, t, () -> ((Container) b.getState()).getPersistentDataContainer(), pdc2 -> { var st = (Container) b.getState(); copy(pdc2, st.getPersistentDataContainer()); st.update(); }, b.getLocation(), title);
    }
    @EventHandler(priority = EventPriority.HIGH) public void cart(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof StorageMinecart m) || !SvSurvival.is(m.getWorld())) return;
        String t = claimTable(m, m.getPersistentDataContainer()); if (t == null) return;
        e.setCancelled(true);
        show(e.getPlayer(), t, m::getPersistentDataContainer, pdc2 -> { }, m.getLocation(), "Vozík s truhlou");
    }
    private static void copy(PersistentDataContainer from, PersistentDataContainer to) { from.copyTo(to, true); }

    private void show(Player p, String table, java.util.function.Supplier<PersistentDataContainer> get, java.util.function.Consumer<PersistentDataContainer> put, Location at, String title) {
        PersistentDataContainer pdc = get.get();
        View v = new View(); v.who = p.getUniqueId(); v.inv = Bukkit.createInventory(v, 27, U.c("&6✦ " + title + " &8(tvůj loot)"));
        byte[] mine = pdc.get(of(p.getUniqueId()), PersistentDataType.BYTE_ARRAY);
        if (mine != null) { try { v.inv.setContents(ItemStack.deserializeItemsFromBytes(mine)); } catch (Exception ignored) { } }
        else {   // první otevření tímhle hráčem: vlastní loot
            LootTable lt = table.startsWith("ss:") ? null : Bukkit.getLootTable(NamespacedKey.fromString(table));
            if (table.startsWith("ss:")) SvStructures.fill(v.inv, table, rnd);
            if (lt != null) lt.fillInventory(v.inv, rnd, new LootContext.Builder(at).lootedEntity(p).killer(p).luck(0).build()); if (lt != null) Trimy.vanilla(v.inv, table, rnd);
            if (rnd.nextInt(100) < (table.endsWith("2") ? 30 : table.startsWith("ss:") ? 12 : table.contains("village") ? 3 : 7)) { ItemStack up = Telefon.find(p, rnd); int s = v.inv.firstEmpty(); if (up != null && s >= 0) { v.inv.setItem(s, up); U.msg(p, "&b📱 V truhle je vylepšení mobilu! &7Vezmi ho do ruky a klikni pravým."); } }
            Trimy.hint(p, v.inv);
            p.playSound(at, Sound.BLOCK_CHEST_LOCKED, 0.5f, 1.6f);
        }
        v.save = () -> { PersistentDataContainer d = get.get(); d.set(of(p.getUniqueId()), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(v.inv.getContents())); put.accept(d); };
        v.save.run();
        p.openInventory(v.inv); p.playSound(at, Sound.BLOCK_CHEST_OPEN, 0.8f, 1f);
    }
    @EventHandler public void close(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof View v) { v.save.run(); if (e.getPlayer() instanceof Player p) p.playSound(p, Sound.BLOCK_CHEST_CLOSE, 0.8f, 1f); }
    }
    /** násypka pod lootovou truhlou by vanilla loot vygenerovala jen pro jednoho – zakázáno */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void hopper(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        if (e.getSource().getHolder(false) instanceof Container c && c instanceof Lootable l && (l.getLootTable() != null || c.getPersistentDataContainer().has(table()))) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void boom(org.bukkit.event.entity.EntityExplodeEvent e) {
        e.blockList().removeIf(b -> b.getState(false) instanceof Container c && c instanceof Lootable l && (l.getLootTable() != null || c.getPersistentDataContainer().has(table())));
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void brk(BlockBreakEvent e) {
        if (!(e.getBlock().getState() instanceof Container c) || !(c.getPersistentDataContainer().has(table()) || c instanceof Lootable l0 && l0.getLootTable() != null)) return;
        if (e.getPlayer().isOp() && e.getPlayer().isSneaking()) return;
        e.setCancelled(true); U.bar(e.getPlayer(), "&6✦ Lootová truhla – každý má svůj loot, nejde rozbít.");
    }
}
