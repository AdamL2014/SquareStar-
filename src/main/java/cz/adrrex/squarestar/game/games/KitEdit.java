package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** Přerovnání kitu: hráč si věci přeskládá, jak je zvyklý, a uloží se mu to ke každému módu zvlášť. */
public final class KitEdit implements Listener {
    public static final class KitHold implements InventoryHolder { final PvpMode m; boolean dead; Inventory inv; KitHold(PvpMode m) { this.m = m; } @Override public @NotNull Inventory getInventory() { return inv; } }
    private final SquareStar pl; public KitEdit(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }
    private static final Map<UUID, Map<PvpMode, int[]>> MEM = new HashMap<>();

    /** kam patří který slot základního kitu; null = základní rozložení */
    public static int[] layout(SquareStar pl, Player p, PvpMode m) {
        Map<PvpMode, int[]> q = MEM.computeIfAbsent(p.getUniqueId(), u -> new EnumMap<>(PvpMode.class)); if (q.containsKey(m)) return q.get(m); int[] r = null;
        String s = pl.stats == null ? null : pl.stats.raw().getString(p.getUniqueId() + ".kit." + m.id()); if (s != null && !s.isEmpty()) { String[] a = s.split(","); if (a.length == 36) try { r = new int[36]; Set<Integer> seen = new HashSet<>(); for (int i = 0; i < 36; i++) { r[i] = Integer.parseInt(a[i]); if (r[i] < 0 || r[i] > 35 || !seen.add(r[i])) { r = null; break; } } } catch (NumberFormatException e) { r = null; } }
        q.put(m, r); return r;
    }
    private static int gui(int slot) { return slot < 9 ? 27 + slot : slot - 9; }   // lišta je dole jako v inventáři
    private static int real(int gui) { return gui >= 27 ? gui - 27 : gui + 9; }

    public void open(Player p, PvpMode m) {
        KitHold h = new KitHold(m); h.inv = Bukkit.createInventory(h, 45, Gui.title(45, Lang.t(p, "&f&lKit: " + m.title))); fill(p, h, layout(pl, p, m));
        h.inv.setItem(36, U.tag(U.item(Material.BARRIER, 1, "&c&lVrátit původní"), "ss_ke", "reset")); h.inv.setItem(40, U.tag(U.item(Material.LIME_CONCRETE, 1, "&a&l✔ Uložit", "&7Spodní řada = tvoje lišta 1–9", "&7Přetahuj věci myší"), "ss_ke", "save")); h.inv.setItem(44, U.tag(U.item(Material.ARROW, 1, "&7Zrušit"), "ss_ke", "close"));
        p.openInventory(h.inv);
    }
    private void fill(Player p, KitHold h, int[] lay) { ItemStack[] s = h.m.items(); for (int i = 0; i < 36; i++) h.inv.setItem(i, null); for (int i = 0; i < 36; i++) if (s[i] != null) h.inv.setItem(gui(lay == null ? i : lay[i]), U.tag(s[i], "ss_ki", "" + i)); }

    @EventHandler(priority = EventPriority.HIGH) public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof KitHold h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (h.dead || e.getClickedInventory() != h.inv) return;
        String t = U.tagOf(e.getCurrentItem(), "ss_ke"); if (t != null) { switch (t) { case "save" -> { save(p, h); } case "reset" -> { p.setItemOnCursor(null); fill(p, h, null); p.playSound(p, Sound.UI_BUTTON_CLICK, .7f, .8f); } default -> Bukkit.getScheduler().runTask(pl, () -> p.closeInventory()); } return; }
        if (e.getSlot() >= 36) return; ItemStack cur = e.getCurrentItem(), hand = e.getCursor();
        if (e.getClick() == ClickType.NUMBER_KEY) { int g = 27 + e.getHotbarButton(); ItemStack o = h.inv.getItem(g); h.inv.setItem(g, cur); h.inv.setItem(e.getSlot(), o); }
        else if (e.getClick().isShiftClick()) { int from = e.getSlot() >= 27 ? 0 : 27, to = e.getSlot() >= 27 ? 27 : 36; for (int i = from; i < to; i++) if (h.inv.getItem(i) == null) { h.inv.setItem(i, cur); h.inv.setItem(e.getSlot(), null); break; } }
        else if (e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT) { ItemStack a = cur == null ? null : cur.clone(), b = hand.getType().isAir() ? null : hand.clone(); h.inv.setItem(e.getSlot(), b); p.setItemOnCursor(a); } else return;
        p.playSound(p, Sound.ITEM_ARMOR_EQUIP_GENERIC, .5f, 1.4f);
    }
    @EventHandler(priority = EventPriority.HIGH) public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof KitHold) e.setCancelled(true); }
    /** věci z okna nesmí zůstat hráči v ruce */
    @EventHandler(priority = EventPriority.LOWEST) public void close(InventoryCloseEvent e) { if (e.getInventory().getHolder() instanceof KitHold h) { h.dead = true; if (U.tagOf(e.getPlayer().getItemOnCursor(), "ss_ki") != null) e.getPlayer().setItemOnCursor(null); h.inv.clear(); } }

    private void save(Player p, KitHold h) {
        if (U.tagOf(p.getItemOnCursor(), "ss_ki") != null) { int f = -1; for (int i = 27; i < 36 && f < 0; i++) if (h.inv.getItem(i) == null) f = i; for (int i = 0; i < 27 && f < 0; i++) if (h.inv.getItem(i) == null) f = i; if (f >= 0) h.inv.setItem(f, p.getItemOnCursor().clone()); p.setItemOnCursor(null); }
        int[] r = new int[36]; Arrays.fill(r, -1); boolean[] used = new boolean[36]; for (int g = 0; g < 36; g++) { String t = U.tagOf(h.inv.getItem(g), "ss_ki"); if (t != null) { int i = Integer.parseInt(t); r[i] = real(g); used[real(g)] = true; } }
        for (int i = 0; i < 36; i++) if (r[i] < 0) { int s = !used[i] ? i : 0; while (used[s]) s++; r[i] = s; used[s] = true; }
        MEM.computeIfAbsent(p.getUniqueId(), u -> new EnumMap<>(PvpMode.class)).put(h.m, r); if (pl.stats != null) pl.stats.setStr(p, "kit." + h.m.id(), String.join(",", Arrays.stream(r).mapToObj(String::valueOf).toList()));
        p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.5f); U.msg(p, "&aKit pro &e" + h.m.title + " &aje uložený. &7Takhle ho dostaneš v každém souboji."); Bukkit.getScheduler().runTask(pl, () -> p.closeInventory());
    }
}
