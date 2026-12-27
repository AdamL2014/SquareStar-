package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.Bukkit;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/** Ochrana: věci z lobby (menu, kosmetika, pety, holub…) do survivalu nepatří – nesmí do truhel, na zem ani do násypek a kde se najdou, zmizí. */
public class SvNoLobby implements Listener {
    static final Set<String> TAGS = Set.of("ss_lobby", "ss_cos", "ss_menu", "ss_prof", "ss_mus", "ss_game", "ss_party", "ss_shop", "ss_lang", "ss_arc",
            "ss_evc", "ss_ev", "ss_emote", "ss_btn", "ss_rs", "ss_kart", "ss_beat", "ss_bb", "ss_adv", "ss_friend", "ss_evleave", "ss_evctl", "ss_song", "ss_inv", "ss_pvp", "ss_team", "ss_item");
    private final SquareStar pl;

    public SvNoLobby(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    public static boolean lobbyItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return false;
        for (String t : TAGS) if (U.tagOf(it, t) != null) return true;
        return false;
    }
    private static boolean surv(org.bukkit.World w) { return w != null && SvSurvival.is(w); }

    /** vyčistí celý inventář (truhla, barel, shulker…) – vrátí počet odebraných */
    static int clean(Inventory inv) {
        int n = 0; if (inv == null) return 0;
        for (int i = 0; i < inv.getSize(); i++) if (lobbyItem(inv.getItem(i))) { inv.setItem(i, null); n++; }
        return n;
    }

    @EventHandler(priority = EventPriority.LOWEST) public void open(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !surv(p.getWorld())) return;
        int n = (cz.adrrex.squarestar.Gui.menu(e.getInventory().getHolder()) ? 0 : clean(e.getInventory())) + clean(p.getEnderChest());
        if (n > 0) pl.getLogger().info("SvNoLobby: odebrano " + n + " lobby itemu z " + e.getInventory().getType() + " (" + p.getName() + ")");
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !surv(p.getWorld())) return;
        if (cz.adrrex.squarestar.Gui.menu(e.getView().getTopInventory().getHolder()) && e.getClickedInventory() == e.getView().getTopInventory()) return;   // tlačítka v našich menu (emoty, hudba…)
        ItemStack hot = e.getClick() == ClickType.NUMBER_KEY ? p.getInventory().getItem(e.getHotbarButton()) : null;
        if (lobbyItem(e.getCurrentItem()) || lobbyItem(e.getCursor()) || lobbyItem(hot)) {
            e.setCancelled(true);
            if (lobbyItem(e.getCurrentItem())) e.setCurrentItem(null);
            if (lobbyItem(e.getCursor())) p.setItemOnCursor(null);
            if (hot != null) p.getInventory().setItem(e.getHotbarButton(), null);
        }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void drag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && surv(p.getWorld()) && lobbyItem(e.getOldCursor())) { e.setCancelled(true); Bukkit.getScheduler().runTask(pl, () -> p.setItemOnCursor(null)); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void hopper(InventoryMoveItemEvent e) {
        if (lobbyItem(e.getItem()) && e.getSource().getLocation() != null && surv(e.getSource().getLocation().getWorld())) { e.setCancelled(true); clean(e.getSource()); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void spawn(ItemSpawnEvent e) {
        Item i = e.getEntity(); if (surv(i.getWorld()) && lobbyItem(i.getItemStack())) e.setCancelled(true);   // na zem nic z lobby
    }
}
