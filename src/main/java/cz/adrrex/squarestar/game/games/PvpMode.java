package cz.adrrex.squarestar.game.games;

import cz.adrrex.squarestar.U;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import io.papermc.paper.datacomponent.item.blocksattacks.DamageReduction;
import io.papermc.paper.datacomponent.item.blocksattacks.ItemDamageFunction;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.Locale;

/** Módy soubojů 1v1. Oba hráči mají vždycky stejný kit. classic = boj jako v 1.8 (bez čekání mezi údery, blok mečem). */
public enum PvpMode {
    KLASIK("Klasika", Material.IRON_SWORD, 2, true, "Meč, luk a prut", "Železné brnění a zlatá jablka"),
    BOXING("Boxing", Material.DIAMOND_SWORD, 1, true, "Kdo dá dřív 100 zásahů", "Nikdo neumírá, jde o komba"),
    SUMO("Sumo", Material.SLIME_BALL, 3, true, "Vystrč soupeře z talíře", "Bez zranění, na 3 kola"),
    KOMBO("Kombo", Material.ENCHANTED_GOLDEN_APPLE, 1, true, "Údery jdou hned po sobě", "Diamantové brnění, 3 jablka"),
    LEKTVARY("Lektvary", Material.SPLASH_POTION, 1, true, "Léčíš se házením lektvarů", "Perly, rychlost a diamant"),
    UHC("UHC", Material.GOLDEN_APPLE, 1, true, "Stavíš, liješ lávu a vodu", "Životy se samy neléčí"),
    OP("OP", Material.NETHERITE_CHESTPLATE, 1, true, "Nejsilnější vybavení", "Síla, rychlost a lektvary"),
    LUK("Lukostřelba", Material.BOW, 2, true, "Jen luk a šípy", "Uhýbej a miř"),
    SEKERA("Sekera a štít", Material.DIAMOND_AXE, 2, false, "Nový způsob boje", "Sekera rozbije štít"),
    PALCAT("Palcát", Material.MACE, 2, false, "Vyskoč a dopadni soupeři na hlavu", "Větrné koule tě vystřelí nahoru");

    public final String title, l1, l2; public final Material icon; public final int wins; public final boolean classic;
    PvpMode(String t, Material i, int wins, boolean classic, String a, String b) { title = t; icon = i; this.wins = wins; this.classic = classic; l1 = a; l2 = b; }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public static PvpMode of(String s) { for (PvpMode m : values()) if (m.name().equalsIgnoreCase(s)) return m; return null; }
    public boolean noDamage() { return this == SUMO || this == BOXING; }
    public boolean build() { return this == UHC; }
    /** má smysl si přerovnat kit? */
    public boolean layout() { return this != SUMO && this != BOXING; }

    // ---------------- kity ----------------
    private static ItemStack it(Material m, int n, Object... ench) { ItemStack i = new ItemStack(m, n); ItemMeta im = i.getItemMeta(); if (m.getMaxDurability() > 0) im.setUnbreakable(true); for (int k = 0; k + 1 < ench.length; k += 2) im.addEnchant((Enchantment) ench[k], (Integer) ench[k + 1], true); i.setItemMeta(im); return i; }
    private static ItemStack pot(Material m, PotionType t, int n) { ItemStack i = new ItemStack(m, n); PotionMeta pm = (PotionMeta) i.getItemMeta(); pm.setBasePotionType(t); i.setItemMeta(pm); return i; }
    /** meč, kterým jde pravým tlačítkem blokovat jako v 1.8 (poloviční zranění ze všech stran) */
    private static ItemStack sword(Material m, Object... ench) {
        ItemStack i = it(m, 1, ench);
        i.setData(DataComponentTypes.BLOCKS_ATTACKS, BlocksAttacks.blocksAttacks().blockDelaySeconds(0).disableCooldownScale(0)
                .addDamageReduction(DamageReduction.damageReduction().horizontalBlockingAngle(180).base(0).factor(.5f).build()).itemDamage(ItemDamageFunction.itemDamageFunction().threshold(1000).base(0).factor(0).build()).build());
        return i;
    }
    private static ItemStack head(int n) { return U.tag(U.item(Material.GOLDEN_APPLE, n, "&6&lZlatá hlava", "&7Rychle vyléčí 4 srdíčka"), "ss_head", "1"); }

    /** sloty 0–35 (0–8 = lišta) */
    public ItemStack[] items() {
        ItemStack[] s = new ItemStack[36]; Enchantment sharp = Enchantment.SHARPNESS;
        switch (this) {
            case KLASIK -> { s[0] = sword(Material.IRON_SWORD); s[1] = it(Material.FISHING_ROD, 1); s[2] = it(Material.BOW, 1); s[3] = new ItemStack(Material.GOLDEN_APPLE, 3); s[9] = new ItemStack(Material.ARROW, 10); }
            case BOXING -> s[0] = it(Material.DIAMOND_SWORD, 1, sharp, 1);
            case SUMO -> { }
            case KOMBO -> { s[0] = sword(Material.DIAMOND_SWORD, sharp, 2); s[1] = new ItemStack(Material.GOLDEN_APPLE, 16); s[2] = new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 3); }
            case LEKTVARY -> { s[0] = sword(Material.DIAMOND_SWORD, sharp, 3); s[1] = new ItemStack(Material.ENDER_PEARL, 8); s[2] = pot(Material.POTION, PotionType.STRONG_SWIFTNESS, 1); s[3] = pot(Material.POTION, PotionType.LONG_FIRE_RESISTANCE, 1); s[8] = new ItemStack(Material.COOKED_BEEF, 16);
                s[17] = pot(Material.POTION, PotionType.STRONG_SWIFTNESS, 1); s[26] = pot(Material.POTION, PotionType.STRONG_SWIFTNESS, 1); for (int i = 0; i < 36; i++) if (s[i] == null) s[i] = pot(Material.SPLASH_POTION, PotionType.STRONG_HEALING, 1); }
            case UHC -> { s[0] = sword(Material.DIAMOND_SWORD, sharp, 2); s[1] = it(Material.FISHING_ROD, 1); s[2] = it(Material.BOW, 1, Enchantment.POWER, 2); s[3] = new ItemStack(Material.LAVA_BUCKET); s[4] = new ItemStack(Material.WATER_BUCKET); s[5] = new ItemStack(Material.GOLDEN_APPLE, 6); s[6] = head(3); s[7] = new ItemStack(Material.OAK_PLANKS, 64); s[8] = it(Material.DIAMOND_PICKAXE, 1, Enchantment.EFFICIENCY, 2);
                s[9] = new ItemStack(Material.ARROW, 20); s[10] = it(Material.DIAMOND_AXE, 1, Enchantment.EFFICIENCY, 2); s[30] = new ItemStack(Material.LAVA_BUCKET); s[31] = new ItemStack(Material.WATER_BUCKET); s[34] = new ItemStack(Material.COBBLESTONE, 64); }
            case OP -> { s[0] = sword(Material.DIAMOND_SWORD, sharp, 4, Enchantment.FIRE_ASPECT, 1); s[1] = it(Material.FISHING_ROD, 1); s[2] = it(Material.BOW, 1, Enchantment.POWER, 3); s[3] = new ItemStack(Material.GOLDEN_APPLE, 8); s[4] = pot(Material.SPLASH_POTION, PotionType.STRONG_HEALING, 1); s[5] = s[4].clone(); s[6] = pot(Material.SPLASH_POTION, PotionType.STRONG_REGENERATION, 1); s[7] = s[6].clone(); s[8] = pot(Material.POTION, PotionType.STRONG_SWIFTNESS, 1); s[9] = new ItemStack(Material.ARROW, 20); }
            case LUK -> { s[0] = it(Material.BOW, 1, Enchantment.INFINITY, 1, Enchantment.POWER, 1); s[9] = new ItemStack(Material.ARROW, 1); }
            case SEKERA -> { s[0] = it(Material.DIAMOND_AXE, 1); s[1] = it(Material.DIAMOND_SWORD, 1); s[2] = it(Material.CROSSBOW, 1); s[9] = new ItemStack(Material.ARROW, 6); }
            case PALCAT -> { s[0] = it(Material.MACE, 1, Enchantment.WIND_BURST, 1); s[1] = it(Material.DIAMOND_SWORD, 1); s[2] = new ItemStack(Material.WIND_CHARGE, 32); s[3] = new ItemStack(Material.GOLDEN_APPLE, 4); }
        }
        return s;
    }
    /** boty, kalhoty, hruď, helma */
    public ItemStack[] armor(boolean red) {
        Enchantment pr = Enchantment.PROTECTION;
        return switch (this) {
            case KLASIK -> set("IRON", 0); case KOMBO, LEKTVARY -> set("DIAMOND", 2); case UHC -> set("DIAMOND", 1); case OP -> set("DIAMOND", 3); case SEKERA -> set("DIAMOND", 0); case PALCAT -> set("DIAMOND", 2);
            case LUK -> new ItemStack[]{dye(Material.LEATHER_BOOTS, red), dye(Material.LEATHER_LEGGINGS, red), dye(Material.LEATHER_CHESTPLATE, red), dye(Material.LEATHER_HELMET, red)};
            case BOXING, SUMO -> new ItemStack[]{null, null, dye(Material.LEATHER_CHESTPLATE, red), null};
        };
    }
    private static ItemStack[] set(String m, int prot) { ItemStack[] a = new ItemStack[4]; int k = 0; for (String s : new String[]{"BOOTS", "LEGGINGS", "CHESTPLATE", "HELMET"}) { Material q = Material.valueOf(m + "_" + s); a[k++] = prot > 0 ? it(q, 1, Enchantment.PROTECTION, prot) : it(q, 1); } return a; }
    private static ItemStack dye(Material m, boolean red) { ItemStack i = it(m, 1); var lm = (org.bukkit.inventory.meta.LeatherArmorMeta) i.getItemMeta(); lm.setColor(Color.fromRGB(red ? 0xD23B3B : 0x3B62D2)); i.setItemMeta(lm); return i; }

    /** obleče hráče; layout = vlastní rozložení (kam který slot přijde), null = základní */
    public void give(Player p, boolean red, int[] layout) {
        PlayerInventory inv = p.getInventory(); inv.clear(); ItemStack[] s = items(); for (int i = 0; i < 36; i++) if (s[i] != null) inv.setItem(layout == null ? i : layout[i], s[i]);
        inv.setArmorContents(armor(red)); if (this == SEKERA) inv.setItemInOffHand(it(Material.SHIELD, 1)); inv.setHeldItemSlot(0);
        switch (this) { case BOXING -> eff(p, PotionEffectType.SPEED, 1); case OP -> eff(p, PotionEffectType.SPEED, 0); case KOMBO -> eff(p, PotionEffectType.SPEED, 0); default -> { } }
    }
    private static void eff(Player p, PotionEffectType t, int a) { p.addPotionEffect(new PotionEffect(t, PotionEffect.INFINITE_DURATION, a, false, false)); }
}
