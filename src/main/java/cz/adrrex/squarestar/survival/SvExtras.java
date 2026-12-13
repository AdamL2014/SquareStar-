package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.LobbyFx;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.*;

/**
 * Survival navíc: spawn město s NPC (vlastní skiny), /spawn, batoh, rezidence, lano, glóbus, rozcestník,
 * ostrovy podle miniher (teleport přes kapitána) a dungeony v podzemí.
 */
public final class SvExtras implements Listener {
    private final SquareStar pl;
    private final SvSurvival sv;
    static final int HUB_VER = 1;
    /** ostrovy miniher: název, ikona, x, z (výška 190) */
    static final Object[][] ISLES = {
            {"&c🛏 BedWars ostrov", Material.RED_BED, 260, 0}, {"&e🏹 SkyWars ostrov", Material.BOW, 0, 260}, {"&b❄ Spleef aréna", Material.SNOW_BLOCK, -260, 0},
            {"&a🏃 Parkour věž", Material.SLIME_BLOCK, 0, -260}, {"&d🚀 Mars City stanice", Material.FIREWORK_ROCKET, 190, 190}, {"&f⛷ Lyžařský svah", Material.POWDER_SNOW_BUCKET, -190, -190}};
    static final int ISLE_Y = 190;

    public SvExtras(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv;
        loadRes();
        Bukkit.getPluginManager().registerEvents(this, pl);
        // nové předměty
        SvItems.DEF.put("backpack", new String[]{"RABBIT_HIDE", "&6🎒 Batoh", "&7Pravý klik = otevřít (27 míst)"});
        SvItems.DEF.put("rope", new String[]{"TURTLE_SCUTE", "&e🪢 Lano", "&7Pravý klik na spodek bloku = spustí lano dolů", "&7Dá se po něm šplhat"});
        SvItems.DEF.put("globe", new String[]{"HEART_OF_THE_SEA", "&b🌍 Glóbus", "&7Pravý klik = kde jsi, biom a cesta na spawn"});
        SvItems.DEF.put("signpost", new String[]{"PAPER", "&6🪧 Rozcestník", "&7Pravý klik = ukáže směr ke spawnu, domovu a rezidencím"});
        for (String id : new String[]{"backpack", "rope", "globe", "signpost"}) { String[] d = SvItems.DEF.get(id); if (d.length > 3) SvItems.DEF.put(id, new String[]{d[0], d[1], d[2] + "\n" + d[3]}); }
        recipes();
    }

    // ================= spawn město =================
    public Location hub(World w) { return new Location(w, 0.5, hubY(w) + 1, 0.5); }
    private int hubY(World w) { var k = new NamespacedKey("squarestar", "sv_hub_y"); Integer y = w.getPersistentDataContainer().get(k, PersistentDataType.INTEGER); return y == null ? w.getHighestBlockYAt(0, 0) : y; }
    public void ensureHub(World w) {
        var vk = new NamespacedKey("squarestar", "sv_hub_ver");
        if (w.getPersistentDataContainer().getOrDefault(vk, PersistentDataType.INTEGER, 0) < HUB_VER) {
            int y = Math.max(64, Math.min(110, w.getHighestBlockYAt(0, 0)));
            w.getPersistentDataContainer().set(new NamespacedKey("squarestar", "sv_hub_y"), PersistentDataType.INTEGER, y);
            buildHub(w, y); buildIsles(w);
            w.getPersistentDataContainer().set(vk, PersistentDataType.INTEGER, HUB_VER);
            w.setSpawnLocation(0, y + 1, 4);
        }
        Bukkit.getScheduler().runTaskLater(pl, () -> npcs(w), 20);
    }
    private void buildHub(World w, int y) {
        Random r = new Random(7);
        int R = 22;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.hypot(x, z); if (d > R) continue;
            for (int k = 1; k <= 25; k++) w.getBlockAt(x, y + k, z).setType(Material.AIR, false);
            for (int k = 0; k >= -4; k--) { Block b = w.getBlockAt(x, y + k, z); if (k == 0) b.setType(d > R - 1.2 ? Material.MOSSY_STONE_BRICKS : (int) d % 6 == 0 ? Material.POLISHED_ANDESITE : ((x + z) & 1) == 0 ? Material.STONE_BRICKS : Material.CRACKED_STONE_BRICKS, false);
                else if (b.getType().isAir() || b.isLiquid()) b.setType(Material.STONE, false); }
        }
        // kašna uprostřed
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { double d = Math.hypot(x, z); if (d > 3.4) continue;
            if (d > 2.4) w.getBlockAt(x, y + 1, z).setType(Material.STONE_BRICK_WALL, false); else w.getBlockAt(x, y, z).setType(Material.WATER, false); }
        for (int k = 1; k <= 3; k++) w.getBlockAt(0, y + k, 0).setType(Material.CHISELED_STONE_BRICKS, false);
        w.getBlockAt(0, y + 4, 0).setType(Material.SEA_LANTERN, false);
        // lampy kolem náměstí
        for (int a = 0; a < 8; a++) { double an = a * Math.PI / 4; int x = (int) Math.round(Math.cos(an) * 12), z = (int) Math.round(Math.sin(an) * 12);
            for (int k = 1; k <= 3; k++) w.getBlockAt(x, y + k, z).setType(Material.DARK_OAK_FENCE, false); w.getBlockAt(x, y + 4, z).setType(Material.LANTERN, false); }
        // stánky pro NPC (střechy z vlny)
        Material[] wool = {Material.RED_WOOL, Material.BLUE_WOOL, Material.YELLOW_WOOL, Material.GREEN_WOOL, Material.PURPLE_WOOL, Material.ORANGE_WOOL};
        for (int i = 0; i < 6; i++) { double an = i * Math.PI / 3 + Math.PI / 6; int cx = (int) Math.round(Math.cos(an) * 17), cz = (int) Math.round(Math.sin(an) * 17);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { if (Math.abs(x) == 2 && Math.abs(z) == 2) for (int k = 1; k <= 3; k++) w.getBlockAt(cx + x, y + k, cz + z).setType(Material.SPRUCE_FENCE, false);
                w.getBlockAt(cx + x, y + 4, cz + z).setType(((x + z) & 1) == 0 ? wool[i] : Material.WHITE_WOOL, false); }
            w.getBlockAt(cx, y + 1, cz).setType(Material.BARREL, false); }
        // lavičky a květiny
        for (int i = 0; i < 16; i++) { double an = r.nextDouble() * Math.PI * 2; int x = (int) (Math.cos(an) * (6 + r.nextInt(4))), z = (int) (Math.sin(an) * (6 + r.nextInt(4)));
            if (Math.abs(x) < 2 && Math.abs(z) < 2) continue; w.getBlockAt(x, y + 1, z).setType(r.nextBoolean() ? Material.FLOWER_POT : Material.SPRUCE_STAIRS, false); }
        // brána a vlajky
        for (int[] g : new int[][]{{0, R}, {0, -R}, {R, 0}, {-R, 0}}) for (int k = 1; k <= 5; k++) {
            w.getBlockAt(g[0] + (g[1] != 0 ? 2 : 0), y + k, g[1] + (g[0] != 0 ? 2 : 0)).setType(Material.STONE_BRICK_WALL, false);
            w.getBlockAt(g[0] - (g[1] != 0 ? 2 : 0), y + k, g[1] - (g[0] != 0 ? 2 : 0)).setType(Material.STONE_BRICK_WALL, false); }
    }
    /** NPC se skiny z resource packu */
    private static final String NPC = "sv_hub_npc";
    private static final String[][] ROLES = {
            {"guide", "&a&lPrůvodce Pepa", "&7Jak začít? &8· &eklikni"}, {"trader", "&6&lObchodnice Máňa", "&7Batohy, lana, glóbusy &8· &eklikni"},
            {"captain", "&b&lKapitán Ostrovák", "&7Výlety na ostrovy miniher &8· &eklikni"}, {"realtor", "&f&lIng. Hvězdová", "&7Rezidence a pozemky &8· &eklikni"},
            {"smith", "&7&lKovář Titan", "&7Recepty strojů a rakety &8· &eklikni"}, {"miner", "&e&lHorník Kryštof", "&7Kde najít rudy a dungeony &8· &eklikni"}};
    private void npcs(World w) {
        for (var e : w.getEntities()) if (e.getScoreboardTags().contains(NPC)) e.remove();
        int y = hubY(w);
        for (int i = 0; i < ROLES.length; i++) {
            double an = i * Math.PI / 3 + Math.PI / 6; String[] ro = ROLES[i];
            Location l = new Location(w, Math.cos(an) * 15 + 0.5, y + 1, Math.sin(an) * 15 + 0.5); l.setDirection(new org.bukkit.util.Vector(-Math.cos(an), 0, -Math.sin(an)));
            w.spawn(l, Mannequin.class, m -> {
                LobbyFx.label(m, ro[1] + "\n" + ro[2]);
                m.setImmovable(true); m.setAI(false); m.setInvulnerable(true); m.setSilent(true); m.setCollidable(false); m.setPersistent(false);
                m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile().skinPatch(sp -> sp.body(net.kyori.adventure.key.Key.key("squarestar", "entity/npc_" + ro[0]))).build());
                m.addScoreboardTag(NPC); m.addScoreboardTag("sv_role_" + ro[0]);
            });
        }
    }
    @EventHandler(priority = EventPriority.HIGH) public void npcClick(PlayerInteractEntityEvent e) {
        if (!e.getRightClicked().getScoreboardTags().contains(NPC)) return;
        e.setCancelled(true); talk(e.getPlayer(), e.getRightClicked().getScoreboardTags());
    }
    @EventHandler public void npcHit(EntityDamageByEntityEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(NPC)) return;
        e.setCancelled(true); if (e.getDamager() instanceof Player p) talk(p, e.getEntity().getScoreboardTags());
    }
    private void talk(Player p, Set<String> tags) {
        p.playSound(p, Sound.ENTITY_VILLAGER_AMBIENT, 1, 1.2f);
        if (tags.contains("sv_role_guide")) {
            U.msg(p, "&a&lPrůvodce Pepa: &f„Vítej! Tady je tvůj postup:“");
            U.msg(p, "&71) Najdi &5kráter s meteoritem &7(nebo počkej, až nějaký spadne z nebe)");
            U.msg(p, "&72) Z meteoritu udělej &esolární panely&7, pod Y 40 hledej &ftitan");
            U.msg(p, "&73) Postav &6motor&7, &7drtič &7a &bmontážní linku &7a spoj je &fhřídelemi");
            U.msg(p, "&74) Vyrob &craketu &7a leť na &fMěsíc&7, &bstanici &7nebo &6Venuši&7!");
            U.msg(p, "&7Užitečné: &e/spawn&7, &e/rezidence&7, &e/ostrovy&7, &e/survival recepty&7, &e/emote&7, &e/hudba");
        } else if (tags.contains("sv_role_trader")) shop(p);
        else if (tags.contains("sv_role_captain")) isles(p);
        else if (tags.contains("sv_role_realtor")) { U.msg(p, "&f&lIng. Hvězdová: &f„Svůj pozemek si zabereš příkazem &e/rezidence vytvor <jméno>&f.“");
            U.msg(p, "&7Zabere čtverec 32×32 kolem tebe. Nikdo cizí tam nebude moct stavět ani otevírat truhly. Max 3 rezidence.");
            U.msg(p, "&7Kamarád: &e/rezidence pridat <hráč> &7| seznam: &e/rezidence list &7| zrušit: &e/rezidence smazat <jméno>"); }
        else if (tags.contains("sv_role_smith")) p.performCommand("survival recepty");
        else if (tags.contains("sv_role_miner")) { U.msg(p, "&e&lHorník Kryštof: &f„Titan je hluboko, pod Y 40. Meteority najdeš v kráterech.“");
            U.msg(p, "&7V podzemí jsou &4dungeony &7s truhlami – bývá v nich i meteorit a titan. Na Venuši je &auran&7, na Měsíci hodně &5meteoritu&7."); }
    }

    // ================= obchod =================
    static final class Shop implements InventoryHolder { Inventory inv; @Override public @NotNull Inventory getInventory() { return inv; } }
    static final Object[][] SHOP = {{"backpack", 250}, {"rope", 40}, {"globe", 120}, {"signpost", 60}, {"oxygen_helmet", 400}, {"wrench", 80}};
    private void shop(Player p) {
        Shop h = new Shop(); Inventory inv = Bukkit.createInventory(h, 27, U.c("&8🛒 Obchodnice Máňa")); h.inv = inv;
        for (int i = 0; i < SHOP.length; i++) { ItemStack it = SvItems.item((String) SHOP[i][0], 1); var m = it.getItemMeta();
            List<net.kyori.adventure.text.Component> l = new ArrayList<>(Objects.requireNonNullElse(m.lore(), List.of())); l.add(U.c("")); l.add(U.c("&eCena: &6" + SHOP[i][1] + " " + cz.adrrex.squarestar.Coins.ICON + " &7(klikni)")); m.lore(l); it.setItemMeta(m);
            inv.setItem(10 + i, U.tag(it, "sv_shop", String.valueOf(i))); }
        p.openInventory(inv);
    }

    // ================= ostrovy miniher =================
    static final class Isles implements InventoryHolder { Inventory inv; @Override public @NotNull Inventory getInventory() { return inv; } }
    public void isles(Player p) {
        if (!SvSurvival.is(p.getWorld())) { U.msg(p, "&cOstrovy jsou v survivalu."); return; }
        Isles h = new Isles(); Inventory inv = Bukkit.createInventory(h, 27, U.c("&8🏝 Ostrovy miniher")); h.inv = inv;
        for (int i = 0; i < ISLES.length; i++) inv.setItem(10 + i, U.tag(U.item((Material) ISLES[i][1], 1, (String) ISLES[i][0], "&7Vysoko v oblacích nad survivalem", "&eKlikni = teleport"), "sv_isle", String.valueOf(i)));
        inv.setItem(22, U.tag(U.item(Material.COMPASS, 1, "&aZpět na spawn", "&7/spawn"), "sv_isle", "spawn"));
        p.openInventory(inv);
    }
    @EventHandler public void guiClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getInventory().getHolder() instanceof Isles) { e.setCancelled(true);
            String t = U.tagOf(e.getCurrentItem(), "sv_isle"); if (t == null) return; p.closeInventory();
            if (t.equals("spawn")) { spawn(p); return; }
            Object[] is = ISLES[Integer.parseInt(t)]; World w = sv.world(SvSurvival.SURV);
            p.teleport(new Location(w, (int) is[2] + 0.5, ISLE_Y + 2, (int) is[3] + 0.5)); p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1.2f);
            U.title(p, (String) is[0], "&7/spawn = zpátky"); return; }
        if (e.getInventory().getHolder() instanceof Shop) { e.setCancelled(true);
            String t = U.tagOf(e.getCurrentItem(), "sv_shop"); if (t == null) return; Object[] s = SHOP[Integer.parseInt(t)];
            if (!pl.coins.pay(p, (int) s[1])) { U.bar(p, "&cNemáš dost mincí."); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 1, 1); return; }
            p.getInventory().addItem(SvItems.item((String) s[0], 1)); p.playSound(p, Sound.ENTITY_VILLAGER_YES, 1, 1); U.bar(p, "&aKoupeno: " + SvItems.DEF.get(s[0])[1]); return; }
        if (e.getInventory().getHolder() instanceof Pack pk) {   // do batohu nejde dát jiný batoh
            ItemStack c = e.getCurrentItem(), cur = e.getCursor();
            if (SvItems.is(c, "backpack") && e.getClickedInventory() != e.getInventory() && e.isShiftClick()) e.setCancelled(true);
            if (SvItems.is(cur, "backpack") && e.getClickedInventory() == e.getInventory()) e.setCancelled(true);
            if (e.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY) e.setCancelled(true);
            if (pk.slot == e.getSlot() && e.getClickedInventory() == p.getInventory()) e.setCancelled(true);
        }
    }
    private void buildIsles(World w) {
        Random r = new Random(11);
        for (int i = 0; i < ISLES.length; i++) {
            int cx = (int) ISLES[i][2], cz = (int) ISLES[i][3], y = ISLE_Y, R = 13;
            Material top = switch (i) { case 0 -> Material.RED_TERRACOTTA; case 1 -> Material.GRASS_BLOCK; case 2 -> Material.SNOW_BLOCK; case 3 -> Material.LIME_CONCRETE; case 4 -> Material.WHITE_CONCRETE; default -> Material.SNOW_BLOCK; };
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z) / R; if (d > 1) continue;
                int dep = (int) Math.round((1 - d) * 12) + 1;
                for (int k = 0; k < dep; k++) w.getBlockAt(cx + x, y - k, cz + z).setType(k == 0 ? top : k < 3 ? Material.DIRT : r.nextInt(4) == 0 ? Material.COBBLESTONE : Material.STONE, false); }
            switch (i) {
                case 0 -> { // BedWars: postel, generátor, obchodník s vlnou
                    w.getBlockAt(cx, y + 1, cz).setBlockData(Bukkit.createBlockData("minecraft:red_bed[part=foot,facing=north]"), false);
                    w.getBlockAt(cx, y + 1, cz - 1).setBlockData(Bukkit.createBlockData("minecraft:red_bed[part=head,facing=north]"), false);
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.abs(x) == 2 || Math.abs(z) == 2) w.getBlockAt(cx + x, y + 1, cz + z - 1).setType(Material.RED_WOOL, false);
                    w.getBlockAt(cx + 6, y + 1, cz).setType(Material.IRON_BLOCK, false); w.getBlockAt(cx + 6, y + 2, cz).setType(Material.GOLD_BLOCK, false);
                    for (int k = 1; k <= 8; k++) w.getBlockAt(cx - R - k, y, cz).setType(Material.WHITE_WOOL, false); }
                case 1 -> { // SkyWars: sklíčka a truhly
                    for (int k = 0; k < 4; k++) { int x = cx + (k < 2 ? -6 : 6), z = cz + (k % 2 == 0 ? -6 : 6);
                        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) for (int h = 1; h <= 3; h++) if (Math.abs(a) == 1 || Math.abs(c) == 1 || h == 3) w.getBlockAt(x + a, y + h, z + c).setType(Material.GLASS, false);
                        w.getBlockAt(x + 2, y + 1, z).setType(Material.CHEST, false); }
                    w.getBlockAt(cx, y + 1, cz).setType(Material.ENCHANTING_TABLE, false); }
                case 2 -> { // Spleef: ohrazená sněhová plocha
                    for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) { w.getBlockAt(cx + x, y, cz + z).setType(Material.SNOW_BLOCK, false);
                        if (Math.abs(x) == 8 || Math.abs(z) == 8) { w.getBlockAt(cx + x, y + 1, cz + z).setType(Material.LIGHT_BLUE_STAINED_GLASS, false); w.getBlockAt(cx + x, y + 2, cz + z).setType(Material.LIGHT_BLUE_STAINED_GLASS, false); } }
                    for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) if ((x + z) % 3 == 0) w.getBlockAt(cx + x, y - 4, cz + z).setType(Material.LAVA, false); }
                case 3 -> { // Parkour: spirálová věž
                    for (int k = 0; k < 30; k++) { double an = k * 0.55; int x = cx + (int) Math.round(Math.cos(an) * 5), z = cz + (int) Math.round(Math.sin(an) * 5);
                        w.getBlockAt(x, y + 1 + k, z).setType(k % 5 == 4 ? Material.GOLD_BLOCK : (k & 1) == 0 ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE, false); }
                    w.getBlockAt(cx, y + 31, cz).setType(Material.BEACON, false); }
                case 4 -> { // Mars City: modul se skleněnou kopulí
                    for (int x = -5; x <= 5; x++) for (int h = 0; h <= 5; h++) for (int z = -5; z <= 5; z++) { double d = Math.sqrt(x * x + h * h + z * z);
                        if (d <= 5.4 && d > 4.5) w.getBlockAt(cx + x, y + 1 + h, cz + z).setType(h > 2 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE, false); }
                    w.getBlockAt(cx - 5, y + 1, cz).setType(Material.AIR, false); w.getBlockAt(cx - 5, y + 2, cz).setType(Material.AIR, false);
                    for (int k = 1; k <= 3; k++) w.getBlockAt(cx + 8, y + k, cz).setType(Material.CYAN_CONCRETE, false); }
                default -> { // Lyže: sjezdovka se stromky
                    for (int k = 0; k < 12; k++) for (int x = -2; x <= 2; x++) w.getBlockAt(cx + x, y + 12 - k, cz + k - 6).setType(Material.SNOW_BLOCK, false);
                    for (int k = 0; k < 5; k++) { int x = cx + (r.nextBoolean() ? 6 : -6), z = cz - 6 + k * 3; w.getBlockAt(x, y + 1, z).setType(Material.SPRUCE_LOG, false); w.getBlockAt(x, y + 2, z).setType(Material.SPRUCE_LEAVES, false); } }
            }
        }
    }

    // ================= /spawn =================
    public void spawn(Player p) {
        World w = sv.world(SvSurvival.SURV); if (w == null) return;
        ensureHub(w); p.teleport(hub(w).add(0, 0, 4)); p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1);
    }

    // ================= batoh =================
    static final class Pack implements InventoryHolder { Inventory inv; int slot; @Override public @NotNull Inventory getInventory() { return inv; } }
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player p = e.getPlayer(); ItemStack it = p.getInventory().getItemInMainHand(); String id = SvItems.id(it); if (id == null) return;
        switch (id) {
            case "backpack" -> { e.setCancelled(true);
                Pack h = new Pack(); h.slot = p.getInventory().getHeldItemSlot(); h.inv = Bukkit.createInventory(h, 27, U.c("&8🎒 Batoh"));
                byte[] data = it.getItemMeta().getPersistentDataContainer().get(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY);
                if (data != null) try { h.inv.setContents(ItemStack.deserializeItemsFromBytes(data)); } catch (Exception ignored) { }
                p.openInventory(h.inv); p.playSound(p, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1, 1); }
            case "globe" -> { e.setCancelled(true); Location l = p.getLocation(); World w = l.getWorld();
                Location hub = SvSurvival.SURV.equals(w.getName()) ? hub(w) : w.getSpawnLocation();
                U.msg(p, "&b🌍 Glóbus: &fX " + l.getBlockX() + " Y " + l.getBlockY() + " Z " + l.getBlockZ() + " &7| biom &f" + w.getBiome(l).getKey().getKey().replace('_', ' '));
                U.msg(p, "&7Spawn je &f" + (int) l.distance(hub) + " m &7směrem " + dir(l, hub) + (w.getName().equals(SvSurvival.MOON) ? " &8(jsi na Měsíci)" : ""));
                p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.2f); }
            case "signpost" -> { if (e.getAction() == Action.RIGHT_CLICK_BLOCK && p.isSneaking()) return; e.setCancelled(true);
                Location l = p.getLocation(); World w = l.getWorld();
                if (SvSurvival.SURV.equals(w.getName())) U.msg(p, "&6🪧 Spawn: " + dir(l, hub(w)) + " &f" + (int) l.distance(hub(w)) + " m");
                Location bed = p.getRespawnLocation(); if (bed != null && bed.getWorld() == w) U.msg(p, "&6🪧 Postel: " + dir(l, bed) + " &f" + (int) l.distance(bed) + " m");
                for (Res rs : res.values()) if (rs.world.equals(w.getName()) && (rs.owner.equals(p.getUniqueId()) || rs.members.contains(p.getUniqueId()))) {
                    Location c = new Location(w, rs.x + 0.5, l.getY(), rs.z + 0.5); U.msg(p, "&6🪧 " + rs.name + ": " + dir(l, c) + " &f" + (int) l.distance(c) + " m"); }
                p.playSound(p, Sound.BLOCK_WOOD_PLACE, 1, 1); }
            case "rope" -> { if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getBlockFace() != BlockFace.DOWN) { U.bar(p, "&eLano: klikni pravým na &fspodní stranu &ebloku (třeba strop nebo okraj jámy)"); return; }
                e.setCancelled(true); Block b = e.getClickedBlock().getRelative(BlockFace.DOWN); int n = 0;
                while (n < 24 && b.getType().isAir()) { b.setType(n == 0 ? Material.WEEPING_VINES_PLANT : Material.WEEPING_VINES_PLANT, false); b = b.getRelative(BlockFace.DOWN); n++; }
                if (n == 0) return;
                b.getRelative(BlockFace.UP).setType(Material.WEEPING_VINES, false);
                it.setAmount(it.getAmount() - 1); p.playSound(p, Sound.BLOCK_WOOL_PLACE, 1, 0.8f); U.bar(p, "&eLano spuštěno (" + n + " bloků)"); }
            default -> {}
        }
    }
    @EventHandler public void packClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Pack h) || !(e.getPlayer() instanceof Player p)) return;
        ItemStack it = p.getInventory().getItem(h.slot); if (!SvItems.is(it, "backpack")) return;
        var m = it.getItemMeta(); m.getPersistentDataContainer().set(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(e.getInventory().getContents())); it.setItemMeta(m);
        p.playSound(p, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1, 0.8f);
    }
    static String dir(Location from, Location to) {
        double a = Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ())) - from.getYaw();
        a = ((a % 360) + 540) % 360 - 180; String[] ar = {"⬆", "⬈", "➡", "⬊", "⬇", "⬋", "⬅", "⬉"};
        return "&e" + ar[(int) Math.round(((a + 360) % 360) / 45.0) % 8];
    }
    private void recipes() {
        add("backpack", new String[]{"LSL", "LCL", "LLL"}, 'L', Material.LEATHER, 'S', Material.STRING, 'C', Material.CHEST);
        add("rope", new String[]{"S", "S", "S"}, 'S', Material.STRING);
        add("globe", new String[]{" G ", "GMG", " S "}, 'G', Material.GLASS, 'M', Material.MAP, 'S', Material.STICK);
        add("signpost", new String[]{"PPP", " S ", " S "}, 'P', Material.OAK_PLANKS, 'S', Material.STICK);
    }
    private void add(String id, String[] shape, Object... k) {
        NamespacedKey key = new NamespacedKey(pl, "sv_" + id); Bukkit.removeRecipe(key);
        org.bukkit.inventory.ShapedRecipe r = new org.bukkit.inventory.ShapedRecipe(key, SvItems.item(id, id.equals("rope") ? 4 : 1)).shape(shape);
        for (int i = 0; i < k.length; i += 2) r.setIngredient((Character) k[i], (Material) k[i + 1]);
        Bukkit.addRecipe(r); SvItems.NEED.put("sv_" + id, Map.of());
    }

    // ================= rezidence =================
    static final class Res { String name, world; UUID owner; int x, z, r = 16; Set<UUID> members = new HashSet<>(); }
    final Map<String, Res> res = new LinkedHashMap<>();
    private File resFile;
    private void loadRes() {
        resFile = pl.dataFile("sv-rezidence.yml"); YamlConfiguration y = YamlConfiguration.loadConfiguration(resFile);
        for (String k : y.getKeys(false)) { var s = y.getConfigurationSection(k); if (s == null) continue; Res r = new Res();
            r.name = s.getString("name"); r.world = s.getString("world"); r.owner = UUID.fromString(s.getString("owner")); r.x = s.getInt("x"); r.z = s.getInt("z"); r.r = s.getInt("r", 16);
            for (String m : s.getStringList("members")) r.members.add(UUID.fromString(m)); res.put(k, r); }
    }
    private void saveRes() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : res.entrySet()) { Res r = e.getValue(); String k = e.getKey(); y.set(k + ".name", r.name); y.set(k + ".world", r.world); y.set(k + ".owner", r.owner.toString());
            y.set(k + ".x", r.x); y.set(k + ".z", r.z); y.set(k + ".r", r.r); y.set(k + ".members", r.members.stream().map(UUID::toString).toList()); }
        try { y.save(resFile); } catch (Exception ex) { pl.getLogger().warning("rezidence: " + ex.getMessage()); }
    }
    Res at(Location l) {
        for (Res r : res.values()) if (r.world.equals(l.getWorld().getName()) && Math.abs(l.getBlockX() - r.x) <= r.r && Math.abs(l.getBlockZ() - r.z) <= r.r) return r;
        return null;
    }
    private boolean denied(Player p, Location l) {
        if (!SvSurvival.is(l.getWorld()) || p.isOp()) return false;
        if (SvSurvival.SURV.equals(l.getWorld().getName()) && Math.abs(l.getBlockX()) <= 24 && Math.abs(l.getBlockZ()) <= 24) return true;   // spawn město
        Res r = at(l); return r != null && !r.owner.equals(p.getUniqueId()) && !r.members.contains(p.getUniqueId());
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void protBreak(BlockBreakEvent e) { if (denied(e.getPlayer(), e.getBlock().getLocation())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🏡 Tohle je cizí pozemek."); } }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void protPlace(BlockPlaceEvent e) { if (denied(e.getPlayer(), e.getBlock().getLocation())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🏡 Tohle je cizí pozemek."); } }
    @EventHandler(priority = EventPriority.LOW) public void protUse(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Material m = e.getClickedBlock().getType();
        boolean guarded = m.name().contains("CHEST") || m.name().contains("BARREL") || m.name().contains("SHULKER") || m.name().contains("FURNACE") || m.name().contains("DOOR") || m.name().contains("GATE") || m == Material.HOPPER || m == Material.NOTE_BLOCK;
        if (guarded && denied(e.getPlayer(), e.getClickedBlock().getLocation()) && !(SvSurvival.SURV.equals(e.getClickedBlock().getWorld().getName()) && Math.abs(e.getClickedBlock().getX()) <= 24 && Math.abs(e.getClickedBlock().getZ()) <= 24)) {
            e.setCancelled(true); U.bar(e.getPlayer(), "&c🏡 Tohle je cizí pozemek."); }
    }
    public void resCmd(Player p, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase() : "help";
        switch (sub) {
            case "vytvor", "create" -> {
                if (!SvSurvival.is(p.getWorld())) { U.msg(p, "&cRezidence jdou jen v survivalu."); return; }
                long mine = res.values().stream().filter(r -> r.owner.equals(p.getUniqueId())).count();
                if (mine >= 3) { U.msg(p, "&cMáš už 3 rezidence."); return; }
                String name = a.length > 1 ? a[1] : "domov" + (mine + 1);
                Location l = p.getLocation();
                for (Res r : res.values()) if (r.world.equals(l.getWorld().getName()) && Math.abs(r.x - l.getBlockX()) <= r.r + 16 && Math.abs(r.z - l.getBlockZ()) <= r.r + 16) { U.msg(p, "&cTady už je pozemek &f" + r.name + "&c."); return; }
                if (SvSurvival.SURV.equals(l.getWorld().getName()) && Math.abs(l.getBlockX()) <= 48 && Math.abs(l.getBlockZ()) <= 48) { U.msg(p, "&cMoc blízko spawnu."); return; }
                Res r = new Res(); r.name = name; r.world = l.getWorld().getName(); r.owner = p.getUniqueId(); r.x = l.getBlockX(); r.z = l.getBlockZ();
                res.put(p.getUniqueId() + "_" + name.toLowerCase(), r); saveRes();
                outline(p, r);
                U.title(p, "&a🏡 Rezidence " + name, "&7Čtverec 33×33 je teď tvůj"); }
            case "pridat", "add" -> { Res r = mine(p, a.length > 2 ? a[2] : null); Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (r == null || t == null) { U.msg(p, "&7Použití: &e/rezidence pridat <hráč> [rezidence]"); return; }
                r.members.add(t.getUniqueId()); saveRes(); U.msg(p, "&a" + t.getName() + " smí stavět v &f" + r.name); }
            case "odebrat", "remove" -> { Res r = mine(p, a.length > 2 ? a[2] : null); Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (r == null || t == null) return; r.members.remove(t.getUniqueId()); saveRes(); U.msg(p, "&e" + t.getName() + " už v &f" + r.name + " &enestaví."); }
            case "smazat", "delete" -> { Res r = mine(p, a.length > 1 ? a[1] : null); if (r == null) { U.msg(p, "&cTakovou rezidenci nemáš."); return; }
                res.values().remove(r); saveRes(); U.msg(p, "&eRezidence &f" + r.name + " &esmazána."); }
            case "list", "seznam" -> { U.msg(p, "&a🏡 Tvoje rezidence:");
                for (Res r : res.values()) if (r.owner.equals(p.getUniqueId())) U.msg(p, " &f" + r.name + " &7(" + r.world.replace("ss_", "") + " " + r.x + " " + r.z + ", členů " + r.members.size() + ")"); }
            case "info" -> { Res r = at(p.getLocation()); if (r == null) U.msg(p, "&7Tady žádná rezidence není."); else { U.msg(p, "&a🏡 " + r.name + " &7– majitel &f" + Bukkit.getOfflinePlayer(r.owner).getName()); outline(p, r); } }
            default -> U.msg(p, "&a🏡 Rezidence: &e/rezidence vytvor <jméno>&7, &epridat <hráč>&7, &eodebrat <hráč>&7, &esmazat <jméno>&7, &elist&7, &einfo");
        }
    }
    private Res mine(Player p, String name) {
        Res here = at(p.getLocation()); if (name == null && here != null && here.owner.equals(p.getUniqueId())) return here;
        for (Res r : res.values()) if (r.owner.equals(p.getUniqueId()) && (name == null || r.name.equalsIgnoreCase(name))) return r;
        return null;
    }
    /** ukáže hranice pozemku částicemi */
    private void outline(Player p, Res r) {
        new org.bukkit.scheduler.BukkitRunnable() { int t = 0; @Override public void run() {
            if (++t > 10 || !p.isOnline()) { cancel(); return; }
            World w = p.getWorld(); double y = p.getLocation().getY() + 1;
            for (int i = -r.r; i <= r.r; i += 2) for (int[] s : new int[][]{{i, -r.r}, {i, r.r}, {-r.r, i}, {r.r, i}})
                w.spawnParticle(Particle.HAPPY_VILLAGER, r.x + s[0] + 0.5, y, r.z + s[1] + 0.5, 1, 0, 0.3, 0, 0);
        } }.runTaskTimer(pl, 0, 10);
    }

    // ================= dungeony =================
    public static final class Dungeon extends BlockPopulator {
        @Override public void populate(WorldInfo w, Random r, int cx, int cz, LimitedRegion reg) {
            if (r.nextInt(90) != 0) return;
            int x0 = cx * 16 + 4, z0 = cz * 16 + 4, y0 = -30 + r.nextInt(60);
            for (int x = 0; x < 9; x++) for (int y = 0; y < 6; y++) for (int z = 0; z < 9; z++) {
                if (!reg.isInRegion(x0 + x, y0 + y, z0 + z)) return; }
            for (int x = 0; x < 9; x++) for (int y = 0; y < 6; y++) for (int z = 0; z < 9; z++) {
                boolean wall = x == 0 || x == 8 || z == 0 || z == 8 || y == 0 || y == 5;
                Material m = wall ? (r.nextInt(4) == 0 ? Material.MOSSY_STONE_BRICKS : r.nextInt(6) == 0 ? Material.CRACKED_STONE_BRICKS : Material.STONE_BRICKS) : Material.CAVE_AIR;
                if (wall && y == 2 && (x == 4 || z == 4)) m = Material.CAVE_AIR;   // průchody ven
                reg.setType(x0 + x, y0 + y, z0 + z, m);
            }
            reg.setType(x0 + 4, y0 + 4, z0 + 4, Material.SOUL_LANTERN);
            reg.setType(x0 + 4, y0 + 1, z0 + 4, Material.SPAWNER);
            if (reg.getBlockState(x0 + 4, y0 + 1, z0 + 4) instanceof org.bukkit.block.CreatureSpawner sp) {
                org.bukkit.entity.EntityType[] t = {org.bukkit.entity.EntityType.ZOMBIE, org.bukkit.entity.EntityType.SKELETON, org.bukkit.entity.EntityType.SPIDER};
                sp.setSpawnedType(t[r.nextInt(t.length)]); sp.update(true, false); }
            for (int[] c : new int[][]{{1, 1}, {7, 7}}) {
                reg.setType(x0 + c[0], y0 + 1, z0 + c[1], Material.CHEST);
                if (reg.getBlockState(x0 + c[0], y0 + 1, z0 + c[1]) instanceof org.bukkit.block.Chest ch) {
                    ch.setLootTable(org.bukkit.loot.LootTables.SIMPLE_DUNGEON.getLootTable(), r.nextLong()); ch.update(true, false); }
            }
            // poklad navíc: meteoritová a titanová ruda ve stěnách
            for (int k = 0; k < 3; k++) reg.setBlockData(x0 + (r.nextBoolean() ? 0 : 8), y0 + 1 + r.nextInt(3), z0 + 1 + r.nextInt(7), Gen.data(r.nextBoolean() ? "meteorit_ore" : "titan_ore"));
        }
    }
}
