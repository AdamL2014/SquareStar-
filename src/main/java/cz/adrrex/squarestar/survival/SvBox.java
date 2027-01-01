package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Gui;
import cz.adrrex.squarestar.Lang;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Velká truhla na redstone týdnu: všechny naše věci zdarma, rozdělené do čtyř záložek. Nové předměty z SvItems.DEF se v ní objeví samy. */
public final class SvBox implements Listener {
    private static final class Holder implements InventoryHolder { Inventory inv; int tab; @Override public Inventory getInventory() { return inv; } }
    private static final List<String> POWER = List.of("plan", "shaft", "cable", "solar", "motor", "boiler", "battery", "conveyor", "crusher", "press", "mixer", "assembler", "drill", "ozub_male", "ozub_velke", "klika", "vodni_kolo", "vetrnik", "vetrak", "depo", "kad", "nasypka", "bryle", "slitina", "mosaz", "launchpad", "wrench");
    private static final List<String> RIDE = List.of("seat", "cockpit", "steer", "wheel", "coupler", "magnet", "propeller", "wing", "rotor", "burner", "sail", "hull_plate", "nosovka", "valec", "tryska", "ploutev", "rocket_engine", "cannon", "machinegun", "rocket", "hull", "engine", "navigation", "heat_shield", "fuel_cell", "uran_cell");
    private static final Set<String> RAW = Set.of("copper_heart", "pebble");
    /** jen modely a efekty, žádné předměty; home by z pozemku teleportoval do survivalu */
    private static final Set<String> SKIP = Set.of("belt_arrow", "cog", "cannonball", "home");
    private static final Map<Material, Integer> FUEL = new LinkedHashMap<>();
    static { FUEL.put(Material.COAL, 64); FUEL.put(Material.WATER_BUCKET, 1); FUEL.put(Material.IRON_INGOT, 64); FUEL.put(Material.COPPER_INGOT, 64); }

    public SvBox(SquareStar pl) { Bukkit.getPluginManager().registerEvents(this, pl); }

    private static List<ItemStack> tab(int t) {
        List<ItemStack> l = new ArrayList<>();
        if (t == 0) { for (String s : POWER) l.add(SvItems.item(s, 1)); for (Material m : FUEL.keySet()) l.add(new ItemStack(m)); return l; }
        if (t == 1) { for (String s : RIDE) l.add(SvItems.item(s, 1)); return l; }
        for (String id : SvItems.DEF.keySet()) {
            if (POWER.contains(id) || RIDE.contains(id) || SKIP.contains(id) || id.startsWith("fx_")) continue;
            boolean raw = RAW.contains(id) || id.matches(".*_(raw|dust|ingot|plate|ore)");
            if (raw == (t == 2)) { ItemStack it = make(id); if (it != null) l.add(it); }
        }
        return l;
    }
    private static ItemStack make(String id) { try { return SvItems.item(id, 1); } catch (IllegalArgumentException e) { return null; } }   // hudba z lobby nemá vlastní materiál

    public static void open(Player p) { open(p, 0); }
    private static void open(Player p, int t) {
        Holder h = new Holder(); h.tab = t; h.inv = Bukkit.createInventory(h, 54, Gui.title(54, Lang.t(p, "&f&l⚙ Všechny naše věci")));
        int s = 0; for (ItemStack it : tab(t)) if (s < 45) h.inv.setItem(s++, it);
        String[] icon = {"motor", "cockpit", "meteorit_raw", "lightning_staff"}, name = {"&6&lStroje a pohon", "&b&lVozidla a rakety", "&d&lSuroviny", "&e&lZbraně a výbava"};
        for (int i = 0; i < 4; i++) { ItemStack it = SvItems.item(icon[i], 1); var m = it.getItemMeta();
            m.displayName(U.c(Lang.t(p, name[i]))); m.lore(List.of(U.c(Lang.t(p, i == t ? "&aTady právě jsi" : "&7Klikni a přepneš")))); if (i == t) m.setEnchantmentGlintOverride(true); it.setItemMeta(m); h.inv.setItem(46 + i, U.tag(it, "ss_box", "" + i)); }
        h.inv.setItem(51, U.item(Material.BOOK, 1, Lang.t(p, "&f&lJak si brát"), Lang.t(p, "&7Klik = &f1 kus"), Lang.t(p, "&7Shift + klik = &fcelý stack"), Lang.t(p, "&7Stroje spoj &fhřídelí&7 a dej do motoru uhlí")));
        p.openInventory(h.inv);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); ItemStack it = e.getCurrentItem(); if (it == null || e.getClickedInventory() != e.getInventory()) return;
        String t = U.tagOf(it, "ss_box");
        if (t != null) { p.playSound(p, Sound.UI_BUTTON_CLICK, 0.6f, 1.4f); open(p, Integer.parseInt(t)); return; }
        if (e.getSlot() >= 45 || !SvBlocks.on(p.getWorld())) return;
        String id = SvItems.id(it); ItemStack give = id != null ? SvItems.item(id, 1) : FUEL.containsKey(it.getType()) ? new ItemStack(it.getType()) : null; if (give == null) return;
        if (e.isShiftClick()) give.setAmount(give.getMaxStackSize());
        if (p.getInventory().addItem(give).isEmpty()) p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f); else U.bar(p, "&cMáš plný inventář.");
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true); }
}
