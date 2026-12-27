package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** /invsee: náhled na inventář, brnění, druhou ruku i obsah batohu. Úprava živého inventáře přes tlačítko. */
public class InvSee implements Listener {
    static final class View implements InventoryHolder { Inventory inv; UUID target; boolean pack; public Inventory getInventory() { return inv; } }

    public InvSee(SquareStar pl) { Bukkit.getPluginManager().registerEvents(this, pl); }

    public static void open(Player admin, Player t) {
        cz.adrrex.squarestar.survival.SvExtras.flushPack(t);   // aktuální obsah batohu
        View h = new View(); h.target = t.getUniqueId();
        h.inv = Bukkit.createInventory(h, 54, U.c("&8Inventář: " + t.getName()));
        var c = t.getInventory().getStorageContents();
        for (int i = 9; i < 36; i++) h.inv.setItem(i - 9, c[i]);          // hlavní inventář
        for (int i = 0; i < 9; i++) h.inv.setItem(27 + i, c[i]);          // hotbar
        ItemStack pane = U.item(Material.GRAY_STAINED_GLASS_PANE, 1, " ");
        for (int i = 36; i < 45; i++) h.inv.setItem(i, pane);
        var a = t.getInventory();
        h.inv.setItem(45, label(a.getHelmet(), "&7Helma (prázdné)"));
        h.inv.setItem(46, label(a.getChestplate(), "&7Brnění (prázdné)"));
        h.inv.setItem(47, label(a.getLeggings(), "&7Kalhoty (prázdné)"));
        h.inv.setItem(48, label(a.getBoots(), "&7Boty (prázdné)"));
        h.inv.setItem(49, label(a.getItemInOffHand(), "&7Druhá ruka (prázdné)"));
        h.inv.setItem(51, U.tag(U.item(Material.BUNDLE, 1, "&6&lBatoh", "&eKlikni pro obsah batohu"), "ss_inv", "pack"));
        h.inv.setItem(53, U.tag(U.item(Material.WRITABLE_BOOK, 1, "&a&lUpravit inventář", "&7Otevře živý inventář hráče"), "ss_inv", "edit"));
        admin.openInventory(h.inv);
    }

    private static ItemStack label(ItemStack it, String empty) {
        return it == null || it.getType().isAir() ? U.item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, 1, empty) : it.clone();
    }

    private static void openPack(Player admin, Player t) {
        View h = new View(); h.target = t.getUniqueId(); h.pack = true;
        h.inv = Bukkit.createInventory(h, 36, U.c("&8Batoh: " + t.getName()));
        ItemStack[] items = null; boolean has = false;
        List<ItemStack> all = new ArrayList<>(); all.add(cz.adrrex.squarestar.survival.SvBack.worn(t)); all.addAll(Arrays.asList(t.getInventory().getContents()));   // nejdřív batoh na zádech
        for (ItemStack it : all) {
            if (it == null || !it.hasItemMeta()) continue;
            var d = it.getItemMeta().getPersistentDataContainer().get(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY);
            if (d != null) { items = ItemStack.deserializeItemsFromBytes(d); has = true; break; }
        }
        if (items != null) for (int i = 0; i < Math.min(27, items.length); i++) h.inv.setItem(i, items[i]);
        if (!has) h.inv.setItem(13, U.item(Material.BARRIER, 1, "&cHráč nemá batoh s věcmi"));
        h.inv.setItem(31, U.tag(U.item(Material.ARROW, 1, "&7◀ Zpět"), "ss_inv", "back"));
        admin.openInventory(h.inv);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof View h)) return;
        e.setCancelled(true);   // jen náhled
        if (!(e.getWhoClicked() instanceof Player p) || e.getCurrentItem() == null) return;
        Player t = Bukkit.getPlayer(h.target); if (t == null) { p.closeInventory(); return; }
        String a = U.tagOf(e.getCurrentItem(), "ss_inv"); if (a == null) return;
        switch (a) {
            case "pack" -> openPack(p, t);
            case "back" -> open(p, t);
            case "edit" -> p.openInventory(t.getInventory());
        }
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof View) e.setCancelled(true); }
}
