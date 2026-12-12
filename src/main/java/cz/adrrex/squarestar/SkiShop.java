package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

/** Vylepšení lyží za Mars Coiny: rychlost, zatáčení, odraz z rampy (každé 5 úrovní). Otevře se /lyze. */
public final class SkiShop implements Listener {
    public static final String[] KEYS = {"ski_speed", "ski_turn", "ski_jump"};
    private static final String[] NAME = {"&b⚡ Rychlost", "&a↺ Zatáčení", "&d⤴ Odraz z rampy"};
    private static final Material[] ICON = {Material.FEATHER, Material.COMPASS, Material.SLIME_BALL};
    public static final int MAX = 5;
    private static SquareStar pl;
    static final class H implements InventoryHolder { Inventory inv; @Override public @NotNull Inventory getInventory() { return inv; } }

    public SkiShop(SquareStar p) { pl = p; }

    public static int lvl(Player p, int i) { return p.getPersistentDataContainer().getOrDefault(new NamespacedKey(pl, KEYS[i]), PersistentDataType.INTEGER, 0); }
    private static int price(int l) { return 60 + l * 60; }

    public static void open(Player p) {
        H h = new H(); Inventory inv = Bukkit.createInventory(h, 27, U.c("&8⛷ Vylepšení lyží")); h.inv = inv;
        for (int i = 0; i < 3; i++) {
            int l = lvl(p, i);
            String bar = "&a" + "■".repeat(l) + "&8" + "■".repeat(MAX - l);
            inv.setItem(11 + i * 2, U.item(ICON[i], 1, NAME[i] + " &7(" + l + "/" + MAX + ")", bar,
                    l >= MAX ? "&6Maximální úroveň!" : "&7Cena: &e" + price(l) + " " + Coins.ICON, l >= MAX ? "" : "&eKlikni pro vylepšení"));
        }
        inv.setItem(22, U.item(Material.GOLD_NUGGET, 1, "&6Máš " + pl.coins.get(p) + " " + Coins.ICON, "&7Mince dostaneš za hry"));
        p.openInventory(inv);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof H) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        int s = e.getRawSlot(); if (s != 11 && s != 13 && s != 15) return;
        int i = (s - 11) / 2, l = lvl(p, i);
        if (l >= MAX) return;
        if (!pl.coins.pay(p, price(l))) { U.sound(p, Sound.ENTITY_VILLAGER_NO, 1f); p.sendMessage(U.c("&cNemáš dost mincí.")); return; }
        p.getPersistentDataContainer().set(new NamespacedKey(pl, KEYS[i]), PersistentDataType.INTEGER, l + 1);
        U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
        open(p);
    }
}
