package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.registry.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.*;

import java.util.*;

/** Ozdoby na brnění: vanilla šablony v truhlách našich staveb, 4 vlastní vzory a 5 vlastních materiálů (datapack + tools/web/trimy.py). */
public final class Trimy implements Listener {
    static final String[] OWN = {"meteorit", "dino", "mars", "koruna"};
    /** náš předmět → materiál ozdoby */
    private static final Map<String, String> MAT = Map.of("meteorit_plate", "meteorit", "titan_ingot", "titan", "uran_ingot", "uran", "jantar", "jantar", "mosaz", "mosaz");
    private static final Set<Material> VAN = Set.of(Material.AMETHYST_SHARD, Material.COPPER_INGOT, Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.IRON_INGOT, Material.LAPIS_LAZULI, Material.NETHERITE_INGOT, Material.QUARTZ, Material.REDSTONE, Material.RESIN_BRICK);
    /** co se dá najít v které stavbě */
    private static final Map<String, String[]> SITE = new HashMap<>();
    static {
        SITE.put("lod", new String[]{"FLOW", "BOLT", "ss:meteorit"}); SITE.put("observator", new String[]{"EYE", "SPIRE", "ss:mars"}); SITE.put("mlyn", new String[]{"HOST", "WAYFINDER"}); SITE.put("strom", new String[]{"WILD", "SHAPER"}); SITE.put("leviatan", new String[]{"COAST", "SNOUT", "ss:dino"});
        SITE.put("ledova", new String[]{"WARD", "SILENCE"}); SITE.put("kopule", new String[]{"TIDE", "COAST"}); SITE.put("houby", new String[]{"RAISER", "HOST"}); SITE.put("krater", new String[]{"RIB", "SNOUT", "ss:meteorit"}); SITE.put("kolos", new String[]{"SENTRY", "SHAPER", "ss:koruna"});
        SITE.put("geoda", new String[]{"SPIRE", "SILENCE", "ss:mars"}); SITE.put("pagoda", new String[]{"WAYFINDER", "RAISER"}); SITE.put("arena", new String[]{"SENTRY", "BOLT", "ss:koruna"}); SITE.put("dum", new String[]{"VEX", "EYE"}); SITE.put("pyramida", new String[]{"DUNE", "WARD", "ss:koruna"});
    }
    private static final String[] COMMON = {"SENTRY", "COAST", "WILD", "DUNE", "HOST", "RAISER", "SHAPER", "WAYFINDER"};
    Trimy(SquareStar pl) {
        Bukkit.getPluginManager().registerEvents(this, pl); if (pattern("meteorit") == null) { pl.getLogger().info("Vlastní trimy se zapnou po dalším restartu serveru (datapack se právě nahrál)."); return; }
        List<Material> armor = new ArrayList<>(Tag.ITEMS_TRIMMABLE_ARMOR.getValues()), add = new ArrayList<>(VAN); for (String id : MAT.keySet()) add.add(SvItems.item(id, 1).getType());
        for (String o : OWN) { NamespacedKey k = U.key("trim_" + o); Bukkit.removeRecipe(k); Bukkit.addRecipe(new SmithingTrimRecipe(k, new RecipeChoice.ExactChoice(SvItems.item("trim_" + o, 1)), new RecipeChoice.MaterialChoice(armor), new RecipeChoice.MaterialChoice(add), pattern(o))); }
    }
    static TrimPattern pattern(String o) { return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN).get(new NamespacedKey("squarestar", o)); }
    private static TrimMaterial material(String o) { return RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL).get(new NamespacedKey("squarestar", o)); }

    /** naše kovy, jantar a meteorit fungují jako materiál u všech vzorů; obyčejný předmět pod nimi (třeba cihla z Netheru) ne */
    @EventHandler(priority = EventPriority.HIGH) public void smith(PrepareSmithingEvent e) {
        SmithingInventory v = e.getInventory(); ItemStack t = v.getInputTemplate(), b = v.getInputEquipment(), a = v.getInputMineral(); if (t == null || b == null || a == null || !(b.getItemMeta() instanceof ArmorMeta m)) return; String id = SvItems.id(a), tid = SvItems.id(t); TrimPattern p = null;
        if (tid != null && tid.startsWith("trim_")) p = pattern(tid.substring(5)); else if (tid == null && t.getType().name().endsWith("_ARMOR_TRIM_SMITHING_TEMPLATE")) p = RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN).get(NamespacedKey.minecraft(t.getType().name().replace("_ARMOR_TRIM_SMITHING_TEMPLATE", "").toLowerCase(Locale.ROOT)));
        if (p == null || id == null && tid == null) return; TrimMaterial q = id == null ? a.getData(io.papermc.paper.datacomponent.DataComponentTypes.PROVIDES_TRIM_MATERIAL) : MAT.containsKey(id) ? material(MAT.get(id)) : null; if (q == null) { e.setResult(null); return; }
        ArmorTrim nw = new ArmorTrim(q, p); if (nw.equals(m.getTrim())) { e.setResult(null); return; } ItemStack r = b.asOne(); m.setTrim(nw); r.setItemMeta(m); e.setResult(r);
    }

    // ---------------- nálezy ----------------
    private static ItemStack get(String s) { if (s.startsWith("ss:")) return SvItems.item("trim_" + s.substring(3), 1); Material m = Material.matchMaterial(s + "_ARMOR_TRIM_SMITHING_TEMPLATE"); return m == null ? null : new ItemStack(m); }
    /** naše stavba: velká truhla skoro v půlce případů, malá občas */
    static void site(List<ItemStack> l, String t, boolean big, Random r) {
        String[] s = SITE.get(t); if (s != null && r.nextInt(100) < (big ? 45 : 14)) l.add(get(s[r.nextInt(s.length)]));
        if (big && Set.of("krater", "kolos", "arena", "pyramida").contains(t) && r.nextInt(100) < 25) l.add(new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE));   // Nether je zavřený, jinak by netherit nešel použít
    }
    /** obyčejné truhly (doly, kobky, vesnice…): malá šance, když v nich žádná šablona není */
    static void vanilla(Inventory v, String table, Random r) {
        if (!table.contains("chests/") || r.nextInt(100) >= (table.contains("village") ? 4 : 9)) return; for (ItemStack i : v.getContents()) if (is(i)) return; List<Integer> f = new ArrayList<>(); for (int i = 0; i < v.getSize(); i++) if (v.getItem(i) == null || v.getItem(i).isEmpty()) f.add(i); if (!f.isEmpty()) v.setItem(f.get(r.nextInt(f.size())), get(COMMON[r.nextInt(COMMON.length)]));
    }
    static boolean is(ItemStack i) { if (i == null || i.isEmpty()) return false; String id = SvItems.id(i); return id != null && id.startsWith("trim_") || i.getType().name().endsWith("_SMITHING_TEMPLATE"); }
    static void hint(Player p, Inventory v) { for (ItemStack i : v.getContents()) if (is(i)) { U.bar(p, "&d✨ V truhle je šablona! &7Použij ji na &fkovářském stole"); p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.4f); return; } }
}
