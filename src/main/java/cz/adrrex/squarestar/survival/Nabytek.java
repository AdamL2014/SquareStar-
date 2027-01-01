package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Nábytek a dekorační bloky.
 * Nábytek kreslí SvBlocks (ItemDisplay); pod ním je pevný blok: bariéra, neviditelná půldeska (židle, pohovky) nebo opravdová postel, kterou model celou zakryje – spí se tedy normálně.
 * Dekorační bloky (dřevo, quartz, mramor, základna) jsou nota-bloky powered=true, seznam je v bloky.txt (tools/web/bloky.py).
 */
public final class Nabytek implements Listener {
    /** host: B = bariéra, S = půldeska, P = postel; store = počet slotů; sit = výška sedáku */
    record F(String id, String name, String lore, String cat, char host, boolean tall, boolean tint, int store, double sit, String act, String cost) { }
    record Dek(String id, String name, String cat, int note, String head, String base) { }
    static final Map<String, F> ALL = new LinkedHashMap<>(); static final Map<String, Dek> DEK = new LinkedHashMap<>(); private static final Map<String, String> STATE = new HashMap<>();
    static final String PART = "nab_cast";
    private static SquareStar pl;

    private static void f(String id, String name, String lore, String cat, char host, boolean tall, boolean tint, int store, double sit, String act, String cost) { ALL.put("nab_" + id, new F("nab_" + id, name, lore, cat, host, tall, tint, store, sit, act, cost)); }
    static {
        String dye = "&7Obarvíš ho &fbarvivem &7(pravý klik)";
        f("zidle", "&6🪑 Židle", "&7Pravý klik = sedneš si\n" + dye, "sezeni", 'S', false, true, 0, .5, "", "#PLANKS:3,#WOOL:1");
        f("kreslo", "&6🛋 Křeslo", "&7Pravý klik = sedneš si\n" + dye, "sezeni", 'S', false, true, 0, .45, "", "#PLANKS:2,#WOOL:4");
        f("pohovka", "&6🛋 Pohovka", "&7Víc pohovek vedle sebe se &fspojí\n" + dye, "sezeni", 'S', false, true, 0, .45, "", "#PLANKS:2,#WOOL:3");
        f("barovka", "&6🪑 Barová židle", "&7Pravý klik = sedneš si\n" + dye, "sezeni", 'B', false, true, 0, .82, "", "IRON_INGOT:2,#WOOL:1");
        f("zidle_herni", "&e🚀 Velitelské křeslo", "&7Pravý klik = sedneš si\n" + dye, "sezeni", 'S', false, true, 0, .5, "", "IRON_INGOT:4,#WOOL:3,COPPER_INGOT:2,REDSTONE:2");
        f("stul", "&6Stůl", "&7Víc stolů vedle sebe se &fspojí", "stoly", 'B', false, false, 0, 0, "", "#PLANKS:4");
        f("stolek", "&6Nízký stolek", "&7Se svíčkou a knížkou", "stoly", 'S', false, false, 0, 0, "", "#PLANKS:3,BOOK:1");
        f("psaci_stul", "&c🖥 Redstonový počítač", "&7Na obrazovce pořád něco běží", "stoly", 'B', false, false, 0, 0, "", "#PLANKS:4,IRON_INGOT:4,REDSTONE:4,GLASS_PANE:2");
        f("casostroj", "&d&l⏳ Stroj času", "&7Pravý klik = výprava do &6pravěku\n&7Dva bloky vysoký", "stoly", 'B', true, false, 0, 0, "pravek", "DIAMOND_BLOCK:4,COPPER_BLOCK:4,AMETHYST_SHARD:8,CLOCK:1,REDSTONE_BLOCK:2");
        f("truhlar", "&e🔨 Truhlářský stůl", "&7Pravý klik = vyrobíš nábytek a ozdobné bloky", "stoly", 'B', false, false, 0, 0, "dilna", "#PLANKS:6,IRON_INGOT:2");
        f("nocni_stolek", "&6Noční stolek", "&7Zásuvky na 9 věcí", "uloziste", 'B', false, false, 9, 0, "", "#PLANKS:5,GOLD_NUGGET:2");
        f("skrin", "&6🚪 Skříň", "&7Dva bloky vysoká, vejde se 54 věcí", "uloziste", 'B', true, false, 54, 0, "", "#PLANKS:12,CHEST:2");
        f("knihovna", "&6📚 Knihovna", "&7Police na 27 věcí", "uloziste", 'B', false, false, 27, 0, "", "#PLANKS:6,BOOK:3");
        f("lednice", "&b🧊 Lednice", "&7Dva bloky vysoká, vejde se 27 věcí", "uloziste", 'B', true, false, 27, 0, "", "IRON_INGOT:6,CHEST:1,SNOWBALL:4");
        f("lampa", "&e💡 Stojací lampa", "&7Pravý klik = rozsvítit / zhasnout", "svetla", 'B', true, false, 0, 0, "svetlo:15", "TORCH:2,#WOOL:1,COPPER_INGOT:2");
        f("lampicka", "&e💡 Lampička", "&7Pravý klik = rozsvítit / zhasnout\n" + dye, "svetla", 'B', false, true, 0, 0, "svetlo:13", "TORCH:1,#WOOL:1,CLAY_BALL:2");
        f("lustr", "&e💡 Lustr", "&7Dej ho pod strop\n&7Pravý klik = rozsvítit / zhasnout", "svetla", 'B', false, false, 0, 0, "svetlo:15", "TORCH:4,GOLD_INGOT:1");
        f("krb", "&6🔥 Krb", "&7Pravý klik = zapálit / uhasit", "svetla", 'B', false, false, 0, 0, "ohen:14", "COBBLESTONE:8,#PLANKS:2,COAL:2");
        f("nabijecka", "&a🔌 Bezdrátová nabíječka", "&7Nabíjí mobil všem do &f4 bloků", "dekorace", 'B', false, false, 0, 0, "", "IRON_INGOT:2,COPPER_INGOT:3,REDSTONE:4,GLASS_PANE:1");
        f("televize", "&6📺 Stará televize", "&7Pravý klik = zapnout / vypnout", "dekorace", 'B', false, false, 0, 0, "svetlo:7", "IRON_INGOT:4,REDSTONE:4,GLASS_PANE:3,#PLANKS:2");
        f("akvarium", "&b🐠 Akvárium", "&7Rybičky v něm opravdu plavou", "dekorace", 'B', false, false, 0, 0, "", "GLASS:4,WATER_BUCKET:1,SAND:1");
        f("kvetinac", "&a🪴 Velká kytka", "&7Hodí se do každého rohu", "dekorace", 'B', false, false, 0, 0, "", "FLOWER_POT:1,#LEAVES:3");
        f("hodiny", "&6🕰 Kyvadlové hodiny", "&7Dva bloky vysoké\n&7Pravý klik = kolik je hodin", "dekorace", 'B', true, false, 0, 0, "cas", "#PLANKS:6,CLOCK:1");
        f("dvere_kod", "&b🔢 Dveře na kód", "&7Dva bloky vysoké, otevřou se jen na &f4místný kód\n&7Víc dveří vedle sebe = &fširoký vchod\n&7Tři špatné pokusy spustí maják", "park", 'B', true, false, 0, 0, "kod", "IRON_INGOT:8,REDSTONE:4,STONE_BUTTON:4,GLASS_PANE:2");
        f("plot", "&e⚡ Elektrický plot", "&7Dva bloky vysoký, zadrží i &fT-Rexe\n&7Pravý klik = zapnout / vypnout proud", "park", 'B', true, false, 0, 0, "proud", "IRON_INGOT:3,COPPER_INGOT:2,REDSTONE:1");
        f("majak", "&c🚨 Výstražný maják", "&7Pravý klik = siréna a červené světlo\n&7Spustí se i po třech špatných kódech", "park", 'B', false, false, 0, 0, "svetlo:12", "IRON_INGOT:3,REDSTONE:3,GLASS:1,NOTE_BLOCK:1");
        f("lihen", "&6🥚 Líheň", "&7Vyhřívaná vejce jako v laboratoři\n&7Pravý klik = rozsvítit / zhasnout", "park", 'B', false, false, 0, 0, "svetlo:11", "IRON_INGOT:4,GLASS:3,HAY_BLOCK:1,REDSTONE:2");
        f("linka", "&fKuchyňská linka", "&7Skříňka na 27 věcí", "kuchyn", 'B', false, false, 27, 0, "", "#PLANKS:4,STONE:3,CHEST:1");
        f("drez", "&fDřez", "&7Naplní &fčutoru, lahev i kýbl\n&7Prázdná ruka = napiješ se", "kuchyn", 'B', false, false, 0, 0, "voda", "#PLANKS:3,STONE:2,IRON_INGOT:2,WATER_BUCKET:1");
        f("sporak", "&fSporák", "&7Pravý klik = pec", "kuchyn", 'B', false, false, 0, 0, "pec", "IRON_INGOT:4,FURNACE:1");
        f("umyvadlo", "&fUmyvadlo", "&7Naplní &fčutoru, lahev i kýbl\n&7Prázdná ruka = napiješ se", "kuchyn", 'B', false, false, 0, 0, "voda", "QUARTZ_BLOCK|POLISHED_DIORITE:2,IRON_INGOT:1,WATER_BUCKET:1");
        f("zachod", "&fZáchod", "&7Pravý klik = sedneš si 🚽", "kuchyn", 'S', false, false, 0, .45, "", "#PLANKS:5,IRON_INGOT:1");
        f("postel_moderni", "&6🛏 Postel s čalouněním", "&7Spí se v ní normálně\n" + dye, "postele", 'P', false, true, 0, 0, "", "#PLANKS:4,#WOOL:5");
        f("postel_drevena", "&6🛏 Dřevěná postel", "&7Spí se v ní normálně\n" + dye, "postele", 'P', false, true, 0, 0, "", "#PLANKS:8,#WOOL:4");
        f("postel_kralovska", "&e👑 Královská postel", "&7Postel s nebesy\n" + dye, "postele", 'P', false, true, 0, 0, "", "#PLANKS:4,#WOOL:8,GOLD_INGOT:4");
        f("postel_raketa", "&c🚀 Postel raketa", "&7Usni a leť ke hvězdám\n" + dye, "postele", 'P', false, true, 0, 0, "", "IRON_INGOT:4,#WOOL:5,RED_DYE:1");
        f("postel_kapsle", "&b🛸 Spací kapsle", "&7Jako na vesmírné stanici\n" + dye, "postele", 'P', false, true, 0, 0, "", "IRON_INGOT:6,#WOOL:4,GLASS:2");
    }
    /** věci, které nejsou bloky, ale vyrábějí se taky na Truhlářském stole: druh, cena, kolik kusů */
    private static final Map<String, String[]> EXTRA = new LinkedHashMap<>();
    static {
        EXTRA.put("uspavacka", new String[]{"park", "IRON_INGOT:6,#PLANKS:3,SPYGLASS:1,REDSTONE:2", "1"}); EXTRA.put("sipka_uspavaci", new String[]{"park", "IRON_NUGGET:4,FEATHER:2,GLASS_BOTTLE:1,FERMENTED_SPIDER_EYE:1", "8"});
        EXTRA.put("brana", new String[]{"park", "STONE_BRICKS:64,DARK_OAK_LOG:32,#PLANKS:48,IRON_INGOT:24,BONE_BLOCK:4,CAMPFIRE:2", "1"});
        EXTRA.put("auto_sport", new String[]{"park", "IRON_BLOCK:7,COAL_BLOCK:3,GLASS_PANE:4,LEATHER:4,REDSTONE_BLOCK:4,RED_DYE:4", "1"});
        EXTRA.put("auto_pickup", new String[]{"park", "IRON_BLOCK:7,COAL_BLOCK:3,GLASS_PANE:4,LEATHER:4,REDSTONE_BLOCK:2,CHEST:2,BLUE_DYE:4", "1"});
        EXTRA.put("auto_bugina", new String[]{"park", "IRON_BLOCK:5,COAL_BLOCK:4,LEATHER:4,REDSTONE_BLOCK:3,ORANGE_DYE:4", "1"});
        EXTRA.put("auto_policie", new String[]{"park", "IRON_BLOCK:7,COAL_BLOCK:3,GLASS_PANE:6,LEATHER:6,REDSTONE_BLOCK:3,NOTE_BLOCK:1,LAPIS_BLOCK:1", "1"});
        EXTRA.put("auto_taxi", new String[]{"park", "IRON_BLOCK:7,COAL_BLOCK:3,GLASS_PANE:6,LEATHER:6,REDSTONE_BLOCK:2,YELLOW_DYE:6", "1"});
        EXTRA.put("auto_formule", new String[]{"park", "IRON_BLOCK:9,COAL_BLOCK:5,LEATHER:2,REDSTONE_BLOCK:6,DIAMOND:8,LIME_DYE:4", "1"});
        EXTRA.put("auto_dzip", new String[]{"park", "IRON_BLOCK:6,COAL_BLOCK:3,GLASS_PANE:4,LEATHER:8,REDSTONE_BLOCK:2", "1"}); EXTRA.put("auto_vyhlidka", new String[]{"park", "IRON_BLOCK:8,COAL_BLOCK:3,GLASS:12,LEATHER:8,REDSTONE_BLOCK:2,GREEN_DYE:4", "1"});
    }
    /** zapíše nábytek a bloky mezi předměty survivalu (volá SvItems) */
    static void register() {
        for (F f : ALL.values()) { SvItems.BLOCK.put(f.id, -1); SvItems.DEF.put(f.id, new String[]{"TRIAL_SPAWNER", f.name, f.lore}); }
        try (var in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(Nabytek.class.getResourceAsStream("/bloky.txt")), StandardCharsets.UTF_8))) {
            for (String l; (l = in.readLine()) != null; ) { String[] a = l.split("\\|"); if (a.length < 6) continue; Dek d = new Dek("dek_" + a[0], a[1], List.of("drevo", "ruda", "park").contains(a[2]) ? a[2] : "kamen", Integer.parseInt(a[3]), a[4], a[5]);
                DEK.put(d.id, d); STATE.put(d.head + d.note, d.id); SvItems.BLOCK.put(d.id, -1); SvBlocks.FULL.add(d.id); SvItems.DEF.put(d.id, d.id.equals(Kolej.ID) ? new String[]{"NOTE_BLOCK", "&a&l⚡ Směrovač", "&7Kolej pro auta: zapusť ji do silnice", "&7Potřebuje &fproud &7(redstone nebo točící se stroj)", "&7Auta parku po ní jezdí &fsama", "&7Prázdná ruka + pravý klik = &e🚏 zastávka"} : new String[]{"NOTE_BLOCK", "&f" + d.name, "&7Ozdobný blok"}); }
            for (int t = 18; t < 25; t++) for (String h : new String[]{"zombie", "skeleton", "creeper", "dragon"}) STATE.put(h + t, Kolej.ID); STATE.put("piglin17", "dek_silnice_cara"); STATE.put("custom_head17", "dek_silnice_zluta");
        } catch (Exception e) { Bukkit.getLogger().warning("bloky.txt: " + e); }
    }
    static org.bukkit.block.data.type.NoteBlock state(Dek d) { return (org.bukkit.block.data.type.NoteBlock) Bukkit.createBlockData("minecraft:note_block[instrument=" + d.head + ",note=" + d.note + ",powered=true]"); }
    static String dek(org.bukkit.block.data.type.NoteBlock nb) {
        if (!nb.isPowered()) return null; String s = nb.getAsString(); int i = s.indexOf("instrument=") + 11; return STATE.get(s.substring(i, s.indexOf(',', i)) + nb.getNote().getId());
    }
    /** čemu se ozdobný blok nejvíc podobá (na fotkách z mobilu) */
    static Material photo(org.bukkit.block.data.BlockData b) { String id = b instanceof org.bukkit.block.data.type.NoteBlock n ? dek(n) : null; return id == null ? null : Material.valueOf(DEK.get(id).base); }
    public static boolean is(String id) { return id != null && id.startsWith("nab_"); }
    /** v čem se blok vyrobí a kolik kusů z jednoho */
    private static String cost(Dek d) { if (d.id.equals(Kolej.ID)) return "IRON_INGOT:2"; return switch (d.base) { case "QUARTZ_BLOCK" -> "QUARTZ_BLOCK|POLISHED_DIORITE"; case "POLISHED_BLACKSTONE" -> "POLISHED_BLACKSTONE|POLISHED_DEEPSLATE"; case "CALCITE" -> "CALCITE|POLISHED_ANDESITE"; default -> d.base; } + ":1"; }
    private static int out(Dek d) { if (d.id.equals(Kolej.ID)) return 4; if (d.id.startsWith("dek_silnice")) return 2; return d.base.equals("IRON_BLOCK") ? 16 : 1; }

    Nabytek(SquareStar p) {
        pl = p; Bukkit.getPluginManager().registerEvents(this, p); Bukkit.getScheduler().runTaskTimer(p, SvBlocks::sway, 60, 30);
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains("ss_sed")) e.remove();
        for (Dek d : DEK.values()) { if (d.cat.equals("ruda") || d.id.equals(Kolej.ID)) continue; NamespacedKey k = new NamespacedKey(p, "rez_" + d.id); Bukkit.removeRecipe(k); List<Material> l = new ArrayList<>(); for (String s : cost(d).split(":")[0].split("\\|")) l.add(Material.valueOf(s)); Bukkit.addRecipe(new StonecuttingRecipe(k, SvItems.item(d.id, out(d)), new RecipeChoice.MaterialChoice(l))); }
    }

    // ---------------- pokládání ----------------
    private static boolean denied(Player p, Block b) {
        if (b.getWorld().getName().equals("ss_redstone")) return !pl.redstone.mayEdit(p, b);
        if (SvLife.bypass(p) || SvSurvival.I == null) return false; return SvSurvival.I.life.denied(p, b.getLocation()) || SvSurvival.I.extras.denied(p, b.getLocation());
    }
    static void place(BlockPlaceEvent e, String id) {
        F f = ALL.get(id); Player p = e.getPlayer(); Block b = e.getBlockPlaced(), o = null; BlockFace face = p.getFacing().getOppositeFace(); if (!SvBlocks.on(b.getWorld())) { e.setCancelled(true); return; }
        if (f.tall || f.host == 'P') {
            o = f.tall ? b.getRelative(BlockFace.UP) : b.getRelative(p.getFacing());
            if (o.getY() >= b.getWorld().getMaxHeight() || !o.isEmpty() && !o.isReplaceable() || o.isLiquid() || denied(p, o)) { e.setCancelled(true); U.bar(p, f.tall ? "&cNení místo – potřebuje 2 bloky na výšku" : "&cNení místo – postel potřebuje 2 bloky na délku"); return; }
            if (f.tall && !b.getWorld().getNearbyEntities(org.bukkit.util.BoundingBox.of(o), x -> x instanceof LivingEntity && !(x instanceof ArmorStand a && a.isMarker())).isEmpty()) { e.setCancelled(true); return; }
        }
        String c = U.tagOf(e.getItemInHand(), "ss_col"); int col = c == null ? -1 : Integer.parseInt(c);
        if (id.equals("nab_stul")) face = BlockFace.NORTH;
        SvBlocks.furniture(b, o, id, face, col, f.host);
        b.getWorld().playSound(b.getLocation().add(.5, .5, .5), Sound.BLOCK_WOOD_PLACE, 1, .8f);
        if (f.act.equals("kod")) Park.placed(p, b);
        if (f.act.startsWith("svetlo") || f.act.startsWith("ohen")) U.bar(p, "&e💡 " + f.name + " &7– pravým klikem zapneš");
    }
    /** hlavní blok nábytku (z horní půlky skříně i z hlavy postele) */
    static Block master(Block b) { SvBlocks.CB c = SvBlocks.at(b); return c == null ? null : c.id.equals(PART) ? b.getRelative(c.face) : b; }
    /** zboření: vrátí nábytek i s barvou a věci, které v něm byly */
    static boolean broken(BlockBreakEvent e) {
        Block b = master(e.getBlock()); SvBlocks.CB c = b == null ? null : SvBlocks.at(b); if (c == null || !is(c.id) || c.id.equals(PART)) return false;
        if (Park.locked(e.getPlayer(), b)) { e.setCancelled(true); return true; } Park.forget(b);
        Location l = b.getLocation().add(.5, .5, .5); List<ItemStack> in = empty(b);
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) in.add(item(c)); for (ItemStack it : in) if (it != null && !it.getType().isAir()) b.getWorld().dropItemNaturally(l, it);
        stand(b); remove(b, e.getBlock()); return true;
    }
    private static ItemStack item(SvBlocks.CB c) { return paint(SvItems.item(c.id, 1), c.col); }
    private static ItemStack paint(ItemStack it, int col) { if (col < 0) return it; it = U.tag(it, "ss_col", "" + col); it.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA, io.papermc.paper.datacomponent.item.CustomModelData.customModelData().addColor(Color.fromRGB(col)).build()); return it; }
    /** odstraní oba díly; keep = blok, který právě rozbíjí hra sama */
    static void remove(Block b, Block keep) {
        SvBlocks.CB c = SvBlocks.at(b); if (c == null) return; F f = ALL.get(c.id); light(b, c, false); Block o = f == null ? null : f.tall ? b.getRelative(BlockFace.UP) : f.host == 'P' ? b.getRelative(c.face.getOppositeFace()) : null;
        SvBlocks.clear(b); for (Block x : o == null ? new Block[]{b} : new Block[]{o, b}) { SvBlocks.clear(x); if (!x.equals(keep) && SvBlocks.host(x.getType())) x.setType(Material.AIR, false); }
    }

    // ---------------- používání ----------------
    static void use(PlayerInteractEvent e, Block at) {
        Block b = master(at); SvBlocks.CB c = b == null ? null : SvBlocks.at(b); F f = c == null ? null : ALL.get(c.id); if (f == null) return; Player p = e.getPlayer(); ItemStack hand = p.getInventory().getItemInMainHand();
        boolean mine = !denied(p, b);
        if (SvItems.is(hand, "wrench")) { e.setCancelled(true); if (!mine) { no(p); return; } if (f.host == 'P' || c.id.equals("nab_stul")) { U.bar(p, "&7Tohle otočit nejde, zbourej to a polož znovu"); return; } stand(b); SvBlocks.turn(b); p.playSound(b.getLocation(), Sound.ITEM_SPYGLASS_USE, 1, .8f); return; }
        if (f.tint && hand.getType().name().endsWith("_DYE") && SvItems.id(hand) == null) {
            e.setCancelled(true); if (!mine) { no(p); return; } int col; try { col = DyeColor.valueOf(hand.getType().name().replace("_DYE", "")).getColor().asRGB(); } catch (IllegalArgumentException x) { return; } if (c.col == col) return;
            c.col = col; SvBlocks.changed(b); if (p.getGameMode() != GameMode.CREATIVE) hand.setAmount(hand.getAmount() - 1); p.swingMainHand();
            b.getWorld().playSound(b.getLocation(), Sound.ITEM_DYE_USE, 1, 1); b.getWorld().spawnParticle(Particle.DUST, b.getLocation().add(.5, .8, .5), 14, .4, .25, .4, new Particle.DustOptions(Color.fromRGB(col), 1.2f)); return;
        }
        if (f.host == 'P') return;                                                     // opravdová postel se postará sama
        if (f.sit > 0) { e.setCancelled(true); sit(p, b, c, f); return; }
        if (f.store > 0) { e.setCancelled(true); if (!mine) { no(p); return; } store(p, b, c, f); return; }
        if (f.act.isEmpty()) { if (!hand.getType().isBlock() || hand.getType().isAir()) e.setCancelled(true); return; }
        e.setCancelled(true); String[] a = f.act.split(":");
        switch (a[0]) {
            case "kod" -> Park.I.door(p, b, mine);
            case "proud" -> { if (!mine) { no(p); return; } toggle(b, c); p.swingMainHand(); b.getWorld().playSound(b.getLocation(), Sound.BLOCK_LEVER_CLICK, 1, c.on ? .7f : .5f); if (c.on) Park.snd(b.getLocation().add(.5, 1, .5), "vyboj", .5f, 16); for (Block x : line(b, c)) { SvBlocks.CB q = SvBlocks.at(x); if (q.on != c.on) toggle(x, q); } U.bar(p, c.on ? "&e⚡ Plot je pod proudem" : "&7Proud je vypnutý"); }
            case "svetlo", "ohen" -> { if (!mine) { no(p); return; } c.on = !c.on; light(b, c, c.on); SvBlocks.changed(b); p.swingMainHand(); b.getWorld().playSound(b.getLocation(), a[0].equals("ohen") ? c.on ? Sound.ITEM_FLINTANDSTEEL_USE : Sound.BLOCK_FIRE_EXTINGUISH : c.on ? Sound.BLOCK_COPPER_BULB_TURN_ON : Sound.BLOCK_COPPER_BULB_TURN_OFF, .8f, 1.1f); }
            case "cas" -> { long t = (b.getWorld().getTime() + 6000) % 24000; U.bar(p, String.format("&6🕰 Je &f%d:%02d", t / 1000, t % 1000 * 60 / 1000)); Zvuk.block(b.getLocation().add(.5, 1, .5), "gong", .8f, 26); }
            case "voda" -> { if (pl.survival != null && Zizen.I != null) { stream(b, c); Zizen.I.tap(p, b.getLocation().add(.5, 1, .5)); } }
            case "pec" -> { if (mine) furnace(p, b); else no(p); }
            case "pravek" -> { if (Dino.I != null) Dino.I.menu(p); }
            case "dilna" -> open(p, "sezeni", 0);
            default -> { }
        }
    }
    static void toggle(Block b, SvBlocks.CB c) { c.on = !c.on; light(b, c, c.on); SvBlocks.changed(b); }
    /** celý souvislý plot (zapíná se najednou) */
    private static List<Block> line(Block b, SvBlocks.CB c) {
        Set<Block> seen = new LinkedHashSet<>(List.of(b)); Deque<Block> q = new ArrayDeque<>(List.of(b)); while (!q.isEmpty() && seen.size() < 200) { Block x = q.poll(); for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -2; dy <= 2; dy++) { Block n = x.getRelative(dx, dy, dz); if (!b.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue; SvBlocks.CB k = SvBlocks.at(n); if (k != null && k.id.equals(c.id) && seen.add(n)) q.add(n); } } return new ArrayList<>(seen);
    }
    /** proud vody z kohoutku */
    private static void stream(Block b, SvBlocks.CB c) {
        float z = c.id.equals("nab_drez") ? 2 : 1.5f, y = c.id.equals("nab_drez") ? 19 : 17; Vector3f v = new Vector3f(.5f / 16, (y - 8) / 16, -z / 16); org.joml.Quaternionf q = new org.joml.Quaternionf().rotateY(-SvBlocks.yaw(c.face)); q.transform(v);
        ItemDisplay d = b.getWorld().spawn(b.getLocation().add(.5, .5, .5), ItemDisplay.class, x -> { x.setItemStack(SvBlocks.model("nab_d_proud")); x.setPersistent(false); x.addScoreboardTag("ss_sed"); x.setTransformation(new org.bukkit.util.Transformation(v, q, new Vector3f(1, .02f, 1), new org.joml.Quaternionf())); });
        Bukkit.getScheduler().runTaskLater(pl, () -> { d.setInterpolationDelay(0); d.setInterpolationDuration(3); d.setTransformation(new org.bukkit.util.Transformation(v, q, new Vector3f(1, .75f, 1), new org.joml.Quaternionf())); }, 2); Bukkit.getScheduler().runTaskLater(pl, () -> { d.setInterpolationDelay(0); d.setInterpolationDuration(3); d.setTransformation(new org.bukkit.util.Transformation(new Vector3f(v).add(0, -.25f, 0), q, new Vector3f(.4f, .02f, .4f), new org.joml.Quaternionf())); }, 20); Bukkit.getScheduler().runTaskLater(pl, d::remove, 24);
    }
    /** kladivo na nejbližším truhlářském stole dvakrát bouchne */
    private static void hammer(Player p) {
        Block o = p.getLocation().getBlock(); for (int x = -5; x <= 5; x++) for (int y = -3; y <= 3; y++) for (int z = -5; z <= 5; z++) { Block b = o.getRelative(x, y, z); if (b.getType() != Material.BARRIER || !"nab_truhlar".equals(SvItems.blockId(b))) continue; SvBlocks.CB c = SvBlocks.at(b);
            for (int k = 0; k < 2; k++) { Bukkit.getScheduler().runTaskLater(pl, () -> SvBlocks.swing(c, 1, 3), k * 7); Bukkit.getScheduler().runTaskLater(pl, () -> { SvBlocks.swing(c, 0, 2); b.getWorld().spawnParticle(Particle.CRIT, b.getLocation().add(.5, 1.15, .4), 6, .15, .05, .15, .05); b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ANVIL_PLACE, .12f, 1.8f); }, k * 7 + 4); } return; }
    }
    @EventHandler(ignoreCancelled = true) public void bed(org.bukkit.event.player.PlayerBedEnterEvent e) { Block m = master(e.getBed()); SvBlocks.CB c = m == null ? null : SvBlocks.at(m); if (c != null && e.getBedEnterResult() == org.bukkit.event.player.PlayerBedEnterEvent.BedEnterResult.OK) SvBlocks.bump(c); }
    private static void no(Player p) { U.bar(p, "&c🏡 Tohle patří někomu jinému."); }
    /** neviditelné světlo do nejbližšího volného místa */
    private static void light(Block b, SvBlocks.CB c, boolean on) {
        BlockFace[] D = {BlockFace.UP, BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.DOWN}; F f = ALL.get(c.id); if (f == null || !f.act.contains(":")) return; Block from = f.tall ? b.getRelative(BlockFace.UP) : b;
        if (c.lit >= 0) { Block x = from.getRelative(D[c.lit]); if (x.getType() == Material.LIGHT) x.setType(((Light) x.getBlockData()).isWaterlogged() ? Material.WATER : Material.AIR); c.lit = -1; }
        if (!on) return;
        for (int i = 0; i < 6; i++) { Block x = from.getRelative(D[i]); if (x.getType() != Material.AIR && x.getType() != Material.CAVE_AIR) continue; Light l = (Light) Material.LIGHT.createBlockData(); l.setLevel(Integer.parseInt(f.act.split(":")[1])); x.setBlockData(l, false); c.lit = i; break; }
    }

    // ---------------- sezení ----------------
    private static final Map<Block, ArmorStand> SEAT = new HashMap<>();
    private static void sit(Player p, Block b, SvBlocks.CB c, F f) {
        ArmorStand old = SEAT.get(b); if (old != null && old.isValid() && !old.getPassengers().isEmpty()) { U.bar(p, "&7Tady už někdo sedí."); return; } if (old != null) old.remove();
        if (p.isInsideVehicle() || p.isSleeping()) return; if (p.getLocation().distanceSquared(b.getLocation().add(.5, 0, .5)) > 16) return;
        if (!b.getRelative(BlockFace.UP).isPassable()) { U.bar(p, "&7Nad sedačkou není místo."); return; }
        Location l = b.getLocation().add(.5, f.sit, .5); Vector d = c.face.getDirection(); l.setDirection(d); l.add(d.multiply(.06));
        ArmorStand s = b.getWorld().spawn(l, ArmorStand.class, x -> { x.setInvisible(true); x.setMarker(true); x.setGravity(false); x.setInvulnerable(true); x.setBasePlate(false); x.setSilent(true); x.setCanTick(false); x.setPersistent(false); x.addScoreboardTag("ss_sed"); });
        if (!s.addPassenger(p)) { s.remove(); return; } p.setRotation(l.getYaw(), 0); SEAT.put(b, s); SvBlocks.bump(c); SvBlocks.swing(c, 1, 5); p.playSound(l, c.id.equals("nab_zachod") ? Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE : Sound.BLOCK_WOOL_HIT, .8f, .9f); U.bar(p, "&7Vstaneš klávesou &fShift");
    }
    private static void stand(Block b) { ArmorStand s = SEAT.remove(b); if (s != null) s.remove(); }
    @EventHandler public void up(EntityDismountEvent e) {
        if (!(e.getDismounted() instanceof ArmorStand s) || !s.getScoreboardTags().contains("ss_sed")) return; SEAT.values().remove(s); SvBlocks.CB sc = SvBlocks.at(s.getLocation().getBlock()); if (sc != null) { SvBlocks.swing(sc, 0, 6); SvBlocks.bump(sc); } Entity p = e.getEntity(); Location seat = s.getLocation(), look = p.getLocation(); boolean dead = p.isDead();
        Bukkit.getScheduler().runTask(pl, () -> { s.remove(); if (dead || !p.isValid() || p.isInsideVehicle() || p.getWorld() != seat.getWorld() || p.getLocation().distanceSquared(seat) > 9) return;
            for (double k : new double[]{.95, 0}) { Location t = seat.getBlock().getLocation().add(.5, k > 0 ? 0 : 1, .5).add(seat.getDirection().multiply(k)); Block a = t.getBlock(); if (!a.isPassable() || !a.getRelative(BlockFace.UP).isPassable() || k > 0 && a.getRelative(BlockFace.DOWN).isPassable()) continue; if (k == 0) t.setY(seat.getBlockY() + (seat.getBlock().getType() == Material.BARRIER ? 1 : .5)); t.setYaw(look.getYaw()); t.setPitch(look.getPitch()); p.teleport(t); return; } });
    }
    @EventHandler public void quit(PlayerQuitEvent e) { if (e.getPlayer().getVehicle() instanceof ArmorStand s && s.getScoreboardTags().contains("ss_sed")) e.getPlayer().leaveVehicle(); }

    // ---------------- skříně, lednice, linka ----------------
    static final class Skrinka implements InventoryHolder { Inventory inv; Block b; @Override public Inventory getInventory() { return inv; } }
    private static final Map<Block, Skrinka> OPEN = new HashMap<>();
    private static NamespacedKey key(Block b) { return U.key("nab_i_" + (b.getX() & 15) + "_" + (b.getY() + 2048) + "_" + (b.getZ() & 15)); }
    private static void store(Player p, Block b, SvBlocks.CB c, F f) {
        Skrinka h = OPEN.get(b);
        if (h == null) { h = new Skrinka(); h.b = b; h.inv = Bukkit.createInventory(h, f.store, U.c("&8" + ChatColor.stripColor(f.name.replaceAll("&.", "")))); byte[] d = b.getChunk().getPersistentDataContainer().get(key(b), PersistentDataType.BYTE_ARRAY);
            if (d != null) { ItemStack[] x = ItemStack.deserializeItemsFromBytes(d); for (int i = 0; i < Math.min(f.store, x.length); i++) h.inv.setItem(i, x[i]); } OPEN.put(b, h); }
        p.openInventory(h.inv); if (h.inv.getViewers().size() <= 1) { SvBlocks.swing(c, 1.12f, 5); Bukkit.getScheduler().runTaskLater(pl, () -> SvBlocks.swing(c, 1, 3), 5); } b.getWorld().playSound(b.getLocation(), c.id.equals("nab_lednice") ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_BARREL_OPEN, .6f, 1.1f);
    }
    private static void save(Skrinka h) {
        if (OPEN.get(h.b) != h) return; var d = h.b.getChunk().getPersistentDataContainer(); if (h.inv.isEmpty()) d.remove(key(h.b)); else d.set(key(h.b), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(h.inv.getContents()));
    }
    /** vyndá všechno ven (při zboření) */
    private static List<ItemStack> empty(Block b) {
        List<ItemStack> l = new ArrayList<>(); Skrinka h = OPEN.remove(b); var d = b.getChunk().getPersistentDataContainer(); byte[] x = d.get(key(b), PersistentDataType.BYTE_ARRAY); d.remove(key(b));
        if (h != null) { for (ItemStack it : h.inv.getContents()) l.add(it); h.inv.clear(); for (HumanEntity v : new ArrayList<>(h.inv.getViewers())) v.closeInventory(); } else if (x != null) l.addAll(Arrays.asList(ItemStack.deserializeItemsFromBytes(x)));
        l.removeIf(Objects::isNull); return l;
    }
    private static void later(InventoryView v) { if (v.getTopInventory().getHolder() instanceof Skrinka h) Bukkit.getScheduler().runTask(pl, () -> save(h)); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void put(InventoryClickEvent e) { later(e.getView()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void put(InventoryDragEvent e) { later(e.getView()); }
    @EventHandler public void shut(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Skrinka h) || OPEN.get(h.b) != h) return; save(h); h.b.getWorld().playSound(h.b.getLocation(), Sound.BLOCK_BARREL_CLOSE, .6f, 1.1f);
        Bukkit.getScheduler().runTask(pl, () -> { if (!h.inv.getViewers().isEmpty()) return; OPEN.remove(h.b, h); SvBlocks.CB c = SvBlocks.at(h.b); if (c != null) { SvBlocks.swing(c, 0, 5); Bukkit.getScheduler().runTaskLater(pl, () -> SvBlocks.swing(c, .06f, 2), 5); Bukkit.getScheduler().runTaskLater(pl, () -> SvBlocks.swing(c, 0, 2), 7); } });
    }
    static void shutdown() { for (Skrinka h : new ArrayList<>(OPEN.values())) { save(h); for (HumanEntity v : new ArrayList<>(h.inv.getViewers())) v.closeInventory(); } OPEN.clear(); for (ArmorStand s : SEAT.values()) s.remove(); SEAT.clear(); }

    // ---------------- sporák ----------------
    /** co jde na sporáku usmažit: vezme věc z ruky, za chvilku ji vrátí upečenou */
    private static final Set<Block> COOK = new HashSet<>();
    private static void furnace(Player p, Block b) {
        ItemStack h = p.getInventory().getItemInMainHand(); ItemStack out = null;
        if (!h.getType().isAir() && SvItems.id(h) == null) for (Iterator<Recipe> i = Bukkit.recipeIterator(); i.hasNext(); ) if (i.next() instanceof SmokingRecipe r && r.getInputChoice().test(h)) { out = r.getResult().clone(); break; }
        if (out == null) { U.bar(p, "&6🍳 Vezmi do ruky syrové jídlo a klikni na sporák"); return; } if (!COOK.add(b)) { U.bar(p, "&7Na sporáku se už něco smaží."); return; }
        int n = Math.min(8, h.getAmount()); ItemStack raw = h.asQuantity(n), done = out.asQuantity(n); h.setAmount(h.getAmount() - n); p.swingMainHand(); Location l = b.getLocation().add(.5, 1.06, .5);
        ItemDisplay d = b.getWorld().spawn(l, ItemDisplay.class, x -> { x.setPersistent(false); x.setItemStack(raw.asOne()); x.addScoreboardTag("ss_sed"); x.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf().rotateX((float) Math.PI / 2), new org.joml.Vector3f(.45f), new org.joml.Quaternionf())); });
        int time = 60 + n * 10, t[] = {0}; Bukkit.getScheduler().runTaskTimer(pl, k -> {
            t[0] += 5; boolean gone = !is(SvItems.blockId(b)); if (t[0] % 20 == 0) b.getWorld().playSound(l, Sound.BLOCK_CAMPFIRE_CRACKLE, .8f, 1.3f); b.getWorld().spawnParticle(Particle.SMOKE, l, 2, .1, .05, .1, .01); if (d.isValid() && t[0] == time / 2 / 5 * 5) d.setItemStack(done.asOne());
            if (t[0] < time && !gone && pl.isEnabled()) return; k.cancel(); COOK.remove(b); d.remove(); Item it = b.getWorld().dropItem(l, gone ? raw : done); it.setVelocity(new Vector(0, .15, 0)); it.setPickupDelay(5); b.getWorld().playSound(l, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .5f, 1.4f); }, 5, 5);
    }

    // ---------------- truhlářská dílna ----------------
    static final class Dilna implements InventoryHolder { Inventory inv; String cat; int page; final Map<Integer, String> slot = new HashMap<>(); @Override public Inventory getInventory() { return inv; } }
    private static final String[][] CAT = {{"sezeni", "&6&lSezení", "nab_pohovka"}, {"stoly", "&6&lStoly", "nab_stul"}, {"uloziste", "&6&lSkříně a police", "nab_skrin"}, {"svetla", "&e&lSvětla", "nab_lampicka_on"}, {"dekorace", "&b&lDekorace", "nab_televize_on"},
            {"kuchyn", "&f&lKuchyň a koupelna", "nab_drez"}, {"postele", "&d&lPostele", "nab_postel_raketa"}, {"drevo", "&6&lDřevěné bloky", "dek_oak_parkety"}, {"kamen", "&f&lQuartz, mramor a základna", "dek_quartz_zlato"}};
    private static List<String> list(String cat) { List<String> l = new ArrayList<>(); for (F f : ALL.values()) if (f.cat.equals(cat)) l.add(f.id); for (Dek d : DEK.values()) if (d.cat.equals(cat)) l.add(d.id); for (var e : EXTRA.entrySet()) if (e.getValue()[0].equals(cat)) l.add(e.getKey()); return l; }
    private static boolean near(Player p) { Block o = p.getLocation().getBlock(); for (int x = -5; x <= 5; x++) for (int y = -3; y <= 3; y++) for (int z = -5; z <= 5; z++) { Block b = o.getRelative(x, y, z); if (b.getType() == Material.BARRIER && "nab_truhlar".equals(SvItems.blockId(b))) return true; } return false; }
    static ItemStack icon(String model, String name, String... lore) { ItemStack it = U.item(Material.PAPER, 1, name, lore); ItemMeta m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", model)); it.setItemMeta(m); return it; }
    public static void open(Player p, String cat, int page) {
        if (!SvBlocks.on(p.getWorld())) { U.msg(p, "&cNábytek jde vyrábět jen v survivalu a na redstone týdnu."); return; }
        Dilna h = new Dilna(); h.cat = cat; List<String> l = list(cat); int pages = Math.max(1, (l.size() + 35) / 36); h.page = Math.floorMod(page, pages); h.inv = Bukkit.createInventory(h, 54, U.c(Lang.t(p, "&8🔨 Truhlářská dílna"))); fill(p, h, l, pages);
        p.openInventory(h.inv); p.playSound(p, Sound.UI_BUTTON_CLICK, .5f, 1.3f);
    }
    private static void fill(Player p, Dilna h, List<String> l, int pages) {
        boolean near = near(p); h.slot.clear(); ItemStack none = icon("tile_blank", " "); var nm = none.getItemMeta(); nm.setHideTooltip(true); none.setItemMeta(nm); for (int i = 0; i < 54; i++) h.inv.setItem(i, none);
        for (int i = 0; i < CAT.length; i++) { boolean me = CAT[i][0].equals(h.cat); ItemStack it = icon(CAT[i][2], CAT[i][1], me ? "&a▶ Právě otevřeno" : "&eKlikni a otevři"); if (me) { var m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); it.setItemMeta(m); } h.inv.setItem(i, it); }
        int n = Math.min(36, l.size() - h.page * 36), rows = (n + 8) / 9;
        for (int i = 0; i < n; i++) { String id = l.get(h.page * 36 + i); int row = i / 9, in = Math.min(9, n - row * 9), s = 9 + (rows < 3 ? 9 : 0) + row * 9 + (in < 9 && rows == 1 ? (9 - in) / 2 : 0) + i % 9; h.inv.setItem(s, offer(p, id, near)); h.slot.put(s, id); }
        if (pages > 1) { h.inv.setItem(45, U.item(Material.ARROW, 1, "&e⬅ Předchozí strana")); h.inv.setItem(52, U.item(Material.ARROW, 1, "&eDalší strana ➡", "&7" + (h.page + 1) + " / " + pages)); }
        h.inv.setItem(49, near ? U.item(Material.WRITABLE_BOOK, 1, "&aKlik &7= vyrobíš 1×", "&aShift + klik &7= vyrobíš 8×", "", "&7Ozdobné bloky vyrobíš i na &fřezačce kamene") : icon("nab_truhlar", "&e🔨 Postav si Truhlářský stůl", "&72× železo nahoře, prkna pod tím", "&7a vedle něj můžeš vyrábět"));
        { boolean me = h.cat.equals("park"); ItemStack it = icon("nab_majak_on", "&c&l🦖 Pravěký park", me ? "&a▶ Právě otevřeno" : "&eDveře na kód, elektrický plot, uspávačka a auta"); if (me) { var m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); it.setItemMeta(m); } h.inv.setItem(47, it); }
        h.inv.setItem(53, Gui.closeButton());
    }
    private static String need(String id) { if (EXTRA.containsKey(id)) return EXTRA.get(id)[1]; F f = ALL.get(id); return f != null ? f.cost : cost(DEK.get(id)); }
    private static int made(String id) { if (EXTRA.containsKey(id)) return Integer.parseInt(EXTRA.get(id)[2]); Dek d = DEK.get(id); return d == null ? 1 : out(d); }
    private static ItemStack offer(Player p, String id, boolean near) {
        ItemStack it = SvItems.item(id, made(id)); ItemMeta m = it.getItemMeta(); List<net.kyori.adventure.text.Component> l = m.hasLore() ? new ArrayList<>(m.lore()) : new ArrayList<>(); l.add(U.c("")); boolean all = true;
        for (String c : need(id).split(",")) { String[] q = c.split(":"); int have = count(p, q[0]), n = Integer.parseInt(q[1]); boolean ok = have >= n; all &= ok; net.kyori.adventure.text.Component name = q[0].startsWith("#") ? U.c("&f" + switch (q[0]) { case "#PLANKS" -> "jakákoliv prkna"; case "#WOOL" -> "jakákoliv vlna"; default -> "jakékoliv listí"; }) : net.kyori.adventure.text.Component.translatable(Material.valueOf(q[0].split("\\|")[0]).translationKey(), net.kyori.adventure.text.format.NamedTextColor.WHITE);
            var line = U.c((ok ? "&a✔ " : "&c✘ ") + "&f" + n + "× ").append(name); if (q[0].contains("|")) line = line.append(U.c("&7 nebo ")).append(net.kyori.adventure.text.Component.translatable(Material.valueOf(q[0].split("\\|")[1]).translationKey(), net.kyori.adventure.text.format.NamedTextColor.WHITE)); l.add(line.append(U.c("&8 (máš " + have + ")")).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)); }
        l.add(U.c("")); l.add(U.c(!near ? "&cPotřebuješ poblíž Truhlářský stůl" : all ? "&aKlikni a vyrob" : "&cChybí ti suroviny")); m.lore(l); it.setItemMeta(m); return it;
    }
    private static boolean fits(ItemStack it, String w) {
        if (it == null || SvItems.id(it) != null || !Machines.Lobbyless.tagless(it)) return false; Material m = it.getType();
        return switch (w) { case "#PLANKS" -> Tag.PLANKS.isTagged(m); case "#WOOL" -> Tag.WOOL.isTagged(m); case "#LEAVES" -> Tag.LEAVES.isTagged(m); default -> Arrays.asList(w.split("\\|")).contains(m.name()); };
    }
    static int count(Player p, String w) { int n = 0; for (ItemStack it : p.getInventory().getStorageContents()) if (fits(it, w)) n += it.getAmount(); return n; }
    static void take(Player p, String w, int n) {
        for (int i = 0; i < 36 && n > 0; i++) { ItemStack it = p.getInventory().getItem(i); if (!fits(it, w)) continue; int t = Math.min(n, it.getAmount()); n -= t; if (w.equals("WATER_BUCKET")) { p.getInventory().setItem(i, new ItemStack(Material.BUCKET)); continue; } p.getInventory().setItem(i, it.getAmount() == t ? null : it.asQuantity(it.getAmount() - t)); }
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Dilna h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); int s = e.getRawSlot(); if (s < 0 || s >= 53) return;
        if (e.getClick() == ClickType.DOUBLE_CLICK) return;
        if (s < 9) { open(p, CAT[s][0], 0); return; } if (s == 47) { open(p, "park", 0); return; } List<String> l = list(h.cat); if (l.size() > 36 && (s == 45 || s == 52)) { open(p, h.cat, h.page + (s == 45 ? -1 : 1)); return; }
        String id = h.slot.get(s); if (id == null) return; if (!near(p)) { U.msg(p, "&cPostav si poblíž &eTruhlářský stůl&c. Recept je v knize receptů."); p.playSound(p, Sound.ENTITY_VILLAGER_NO, .7f, 1); return; }
        int made = 0; loop: for (int i = 0; i < (e.isShiftClick() ? 8 : 1); i++) { String[] cs = need(id).split(","); for (String c : cs) { String[] q = c.split(":"); if (count(p, q[0]) < Integer.parseInt(q[1])) break loop; } for (String c : cs) { String[] q = c.split(":"); take(p, q[0], Integer.parseInt(q[1])); } made++; }
        if (made == 0) { p.playSound(p, Sound.ENTITY_VILLAGER_NO, .7f, 1); return; }
        for (ItemStack x : p.getInventory().addItem(SvItems.item(id, made * made(id))).values()) p.getWorld().dropItem(p.getLocation(), x);
        hammer(p); p.playSound(p, Sound.UI_STONECUTTER_TAKE_RESULT, .8f, 1.1f); fill(p, h, l, Math.max(1, (l.size() + 35) / 36));
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Dilna) e.setCancelled(true); }
    /** výbuch: ozdobný blok vypadne jako on sám, nábytek vydrží */
    static void boom(List<Block> l) {
        l.removeIf(b -> { String id = SvItems.blockId(b); if (is(id)) return true; if (id == null || !id.startsWith("dek_")) return false; b.setType(Material.AIR); b.getWorld().dropItemNaturally(b.getLocation().add(.5, .5, .5), SvItems.item(id, 1)); return true; });
    }
}
