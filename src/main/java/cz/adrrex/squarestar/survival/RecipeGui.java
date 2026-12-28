package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Lang;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.*;

import java.util.*;

/**
 * Kniha receptů jako menu: seznam všech našich výrobků, po kliknutí přesně ta mřížka 3×3 jako v pracovním stole
 * (nebo surovina → pec → výsledek). Kliknutím na surovinu, která se taky vyrábí, se ukáže její recept.
 */
public final class RecipeGui implements Listener {
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private final SquareStar pl;

    private static final class Holder implements InventoryHolder {
        final Map<Integer, NamespacedKey> links = new HashMap<>(); int page = -1; Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    RecipeGui(SquareStar pl, java.util.function.Consumer<Player> oldBook) {
        this.pl = pl; this.bookFn = oldBook;
        Bukkit.getPluginManager().registerEvents(this, pl);
    }
    private final java.util.function.Consumer<Player> bookFn;

    /** všechny naše recepty (výroba a tavení), seřazené podle názvu výrobku */
    private List<Recipe> all() {
        List<Recipe> l = new ArrayList<>();
        for (Iterator<Recipe> it = Bukkit.recipeIterator(); it.hasNext(); ) { Recipe r = it.next();
            if (!(r instanceof Keyed k) || !k.getKey().getNamespace().equals(pl.getName().toLowerCase(Locale.ROOT))) continue;
            String key = k.getKey().getKey(); if (!key.startsWith("sv_") || key.startsWith("sv_blast_")) continue;
            if (r instanceof ShapedRecipe || r instanceof FurnaceRecipe) l.add(r); }
        l.sort(Comparator.comparing(r -> plain(r.getResult())));
        return l;
    }
    private static String plain(ItemStack it) {
        var m = it.getItemMeta(); return m != null && m.hasDisplayName() ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(m.displayName()) : it.getType().name();
    }
    private static ItemStack pane(Material m) { return U.item(m, 1, " "); }

    public void open(Player p) { list(p, 0); }

    private void list(Player p, int page) {
        boolean en = Lang.en(p); List<Recipe> rs = all();
        int pages = Math.max(1, (rs.size() + 35) / 36); page = Math.max(0, Math.min(page, pages - 1));
        Holder h = new Holder(); h.page = page;
        h.inv = Bukkit.createInventory(h, 54, U.c(en ? "&8📖 Recipes &7– click one" : "&8📖 Recepty &7– klikni na výrobek"));
        for (int i = 0; i < 9; i++) { h.inv.setItem(i, pane(Material.ORANGE_STAINED_GLASS_PANE)); h.inv.setItem(45 + i, pane(Material.ORANGE_STAINED_GLASS_PANE)); }
        for (int i = 0; i < 36 && page * 36 + i < rs.size(); i++) { Recipe r = rs.get(page * 36 + i);
            ItemStack show = r.getResult().clone(); var m = show.getItemMeta(); List<net.kyori.adventure.text.Component> lore = m.hasLore() ? new ArrayList<>(m.lore()) : new ArrayList<>();
            lore.add(U.c("")); lore.add(U.c(r instanceof FurnaceRecipe ? (en ? "&6🔥 Smelted in a furnace" : "&6🔥 Taví se v peci") : (en ? "&a⚒ Crafting table" : "&a⚒ Pracovní stůl")));
            lore.add(U.c(en ? "&eClick to show the recipe" : "&eKlikni a ukáže se recept")); m.lore(lore); show.setItemMeta(m);
            h.inv.setItem(9 + i, show); h.links.put(9 + i, ((Keyed) r).getKey()); }
        if (page > 0) h.inv.setItem(45, U.item(Material.ARROW, 1, en ? "&e⬅ Previous page" : "&e⬅ Předchozí strana"));
        if (page < pages - 1) h.inv.setItem(53, U.item(Material.ARROW, 1, en ? "&eNext page ➡" : "&eDalší strana ➡"));
        h.inv.setItem(49, U.item(Material.WRITABLE_BOOK, 1, en ? "&6📜 Assembly line, fuel, machines" : "&6📜 Montážní linka, palivo, stroje", en ? "&7How rockets and machines are built" : "&7Jak se staví rakety a stroje"));
        p.openInventory(h.inv); p.playSound(p, Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.1f);
    }

    private void show(Player p, NamespacedKey key, int backPage) {
        Recipe r = Bukkit.getRecipe(key); if (r == null) { list(p, backPage); return; }
        boolean en = Lang.en(p); Holder h = new Holder(); h.page = -2 - backPage;
        h.inv = Bukkit.createInventory(h, 54, U.c("&8" + plain(r.getResult())));
        for (int i = 0; i < 54; i++) h.inv.setItem(i, pane(Material.GRAY_STAINED_GLASS_PANE));
        for (int s : GRID) h.inv.setItem(s, null);
        if (r instanceof ShapedRecipe sr) {
            String[] shape = sr.getShape(); var ing = sr.getChoiceMap();
            int rowOff = (3 - shape.length) / 2;
            for (int y = 0; y < shape.length; y++) { int colOff = (3 - shape[y].length()) / 2;
                for (int x = 0; x < shape[y].length(); x++) { RecipeChoice c = ing.get(shape[y].charAt(x)); if (c == null) continue;
                    int slot = GRID[(y + rowOff) * 3 + x + colOff]; ItemStack it = icon(c); h.inv.setItem(slot, it);
                    NamespacedKey sub = recipeFor(it); if (sub != null) h.links.put(slot, sub); } }
            h.inv.setItem(23, U.item(Material.CRAFTING_TABLE, 1, en ? "&a⚒ Crafting table ➡" : "&a⚒ Pracovní stůl ➡", en ? "&7Put the items in like this" : "&7Polož věci přesně takhle"));
        } else if (r instanceof FurnaceRecipe fr) {
            ItemStack in = icon(fr.getInputChoice()); h.inv.setItem(20, in); NamespacedKey sub = recipeFor(in); if (sub != null) h.links.put(20, sub);
            for (int s : GRID) if (s != 20) h.inv.setItem(s, pane(Material.GRAY_STAINED_GLASS_PANE));
            h.inv.setItem(23, U.item(Material.FURNACE, 1, en ? "&6🔥 Furnace ➡" : "&6🔥 Pec ➡", r.getResult().getType() == Material.BEEF ? (en ? "&7Also works in a smoker (2× faster)" : "&7Jde i v udírně (2× rychleji) a na ohništi") : en ? "&7Also works in a blast furnace (2× faster)" : "&7Jde i ve vysoké peci (2× rychleji)"));
        }
        h.inv.setItem(25, r.getResult().clone());
        h.inv.setItem(45, U.item(Material.ARROW, 1, en ? "&e⬅ Back to all recipes" : "&e⬅ Zpět na všechny recepty"));
        h.inv.setItem(49, U.item(Material.KNOWLEDGE_BOOK, 1, en ? "&7Tip" : "&7Tip", en ? "&7Click an ingredient that is also crafted" : "&7Klikni na surovinu, která se taky vyrábí,", en ? "&7to see its recipe" : "&7a ukáže se její recept"));
        p.openInventory(h.inv); p.playSound(p, Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.3f);
    }

    /** co ukázat za surovinu: přesný předmět, nebo vesmírnou surovinu, za kterou materiál v receptu zastupuje */
    private static ItemStack icon(RecipeChoice c) {
        if (c instanceof RecipeChoice.ExactChoice ec && !ec.getChoices().isEmpty()) return ec.getChoices().get(0).clone();
        if (c instanceof RecipeChoice.MaterialChoice mc && !mc.getChoices().isEmpty()) { Material m = mc.getChoices().get(0);
            if (m == Material.ECHO_SHARD && SvItems.DEF.containsKey("meteorit_plate")) return SvItems.item("meteorit_plate", 1);
            if (m == Material.NETHER_BRICK && SvItems.DEF.containsKey("titan_ingot")) return SvItems.item("titan_ingot", 1);
            String sm = SvItems.SMELT.get(m); if (sm != null) return SvItems.item(sm, 1);
            return new ItemStack(m); }
        return new ItemStack(Material.BARRIER);
    }
    /** recept, kterým se daná surovina vyrábí (jen naše) */
    private NamespacedKey recipeFor(ItemStack it) {
        String id = SvItems.id(it); if (id == null) return null;
        for (String k : new String[]{"sv_" + id}) { NamespacedKey nk = new NamespacedKey(pl, k); if (Bukkit.getRecipe(nk) != null) return nk; }
        for (Recipe r : all()) if (r instanceof FurnaceRecipe && id.equals(SvItems.id(r.getResult()))) return ((Keyed) r).getKey();
        return null;
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); if (e.getClickedInventory() != e.getInventory()) return;
        int s = e.getSlot();
        if (h.page >= 0) {   // seznam
            if (s == 45 && h.page > 0) { list(p, h.page - 1); return; }
            if (s == 53) { list(p, h.page + 1); return; }
            if (s == 49) { p.closeInventory(); bookFn.accept(p); return; }
            NamespacedKey k = h.links.get(s); if (k != null) show(p, k, h.page);
        } else {   // jeden recept
            int back = -2 - h.page;
            if (s == 45) { list(p, back); return; }
            NamespacedKey k = h.links.get(s); if (k != null) show(p, k, back);
        }
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true); }
}
