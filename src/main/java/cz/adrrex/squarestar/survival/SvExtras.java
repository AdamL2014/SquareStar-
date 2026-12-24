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
    static final int HUB_VER = 4;
    static final int MY = 100, MARKET_VER = 1;
    /** ostrovy miniher: název, ikona, x, z (výška 190) */
    static final Object[][] ISLES = {
            {"&c🛏 BedWars ostrov", Material.RED_BED, 66, 0}, {"&e🏹 SkyWars ostrov", Material.BOW, 33, 57}, {"&b❄ Spleef aréna", Material.SNOW_BLOCK, -33, 57},
            {"&a🏃 Parkour věž", Material.SLIME_BLOCK, -66, 0}, {"&d🚀 Mars City stanice", Material.FIREWORK_ROCKET, -33, -57}, {"&f⛷ Lyžařský svah", Material.POWDER_SNOW_BUCKET, 33, -57}};
    /** ostrovy plují kolem spawnu, 38 bloků nad náměstím */
    int isleY(World w) { return hubY(w) + 38; }
    static final int[][] OLD_ISLES = {{260, 0}, {0, 260}, {-260, 0}, {0, -260}, {190, 190}, {-190, -190}};

    private RecipeGui recipeGui;
    public SvExtras(SquareStar pl, SvSurvival sv) {
        recipeGui = new RecipeGui(pl, this::recipeBook);   // kniha receptů jako mřížka z pracovního stolu
        this.pl = pl; this.sv = sv;
        loadRes();
        loadStalls();
        Bukkit.getPluginManager().registerEvents(this, pl);
        // nové předměty
        SvItems.DEF.put("backpack", new String[]{"RABBIT_HIDE", "&6🎒 Batoh", "&7Pravý klik = otevřít (27 míst)"});
        SvItems.DEF.put("rope", new String[]{"TURTLE_SCUTE", "&e🪢 Lano", "&7Pravý klik na spodek bloku = spustí lano dolů", "&7Dá se po něm šplhat"});
        SvItems.DEF.put("globe", new String[]{"HEART_OF_THE_SEA", "&b🌍 Glóbus", "&7Pravý klik = kde jsi, biom a cesta na spawn"});
        SvItems.DEF.put("signpost", new String[]{"PAPER", "&6🪧 Rozcestník", "&7Pravý klik = ukáže směr ke spawnu, domovu a rezidencím"});
        SvItems.DEF.put("home", new String[]{"RECOVERY_COMPASS", "&a🏠 Zpět na spawn", "&7Pravý klik = teleport na spawn survivalu"});
        SvItems.DEF.put("emotes", new String[]{"AMETHYST_SHARD", "&d💃 Emoty", "&7Pravý klik = menu emotů"});
        SvItems.DEF.put("music", new String[]{"NOTE_BLOCK_X", "&e🎵 Hudba", "&7Pravý klik = vyber si hudbu"});
        SvItems.DEF.put("recipes", new String[]{"BOOK", "&6📖 Kniha receptů", "&7Pravý klik = jak se co vyrábí"});
        SvItems.DEF.put("bracelet_small", new String[]{"IRON_NUGGET", "&b💠 Náramek zmenšení", "&7Pravý klik = zmenšíš se (a zase zpátky)", "&7Vlezeš do malých děr!"});
        SvItems.DEF.put("bracelet_big", new String[]{"GOLD_NUGGET", "&6💠 Náramek obra", "&7Pravý klik = zvětšíš se (a zase zpátky)", "&7Dosáhneš dál a skočíš výš"});
        SvItems.DEF.get("music")[0] = "MUSIC_DISC_CAT";
        for (String id : new String[]{"bracelet_small", "bracelet_big"}) { String[] d = SvItems.DEF.get(id); SvItems.DEF.put(id, new String[]{d[0], d[1], d[2] + "\n" + d[3]}); }
        for (String id : new String[]{"backpack", "rope", "globe", "signpost"}) { String[] d = SvItems.DEF.get(id); if (d.length > 3) SvItems.DEF.put(id, new String[]{d[0], d[1], d[2] + "\n" + d[3]}); }
        recipes();
    }

    // ================= spawn město =================
    public Location hub(World w) { return SvSurvival.SURV.equals(w.getName()) ? w.getSpawnLocation().add(0.5, 0, 0.5) : new Location(w, 0.5, hubY(w) + 1, 0.5); }
    int hubY(World w) { var k = new NamespacedKey("squarestar", "sv_hub_y"); Integer y = w.getPersistentDataContainer().get(k, PersistentDataType.INTEGER); return y == null ? w.getHighestBlockYAt(0, 0) : y; }
    public void ensureHub(World w) {
        var vk = new NamespacedKey("squarestar", "sv_hub_ver");
        if (w.getPersistentDataContainer().getOrDefault(vk, PersistentDataType.INTEGER, 0) < HUB_VER) {
            int y = Math.max(64, Math.min(110, w.getHighestBlockYAt(0, 0)));
            w.getPersistentDataContainer().set(new NamespacedKey("squarestar", "sv_hub_y"), PersistentDataType.INTEGER, y);
            if (w.getPersistentDataContainer().getOrDefault(vk, PersistentDataType.INTEGER, 0) == 1)   // staré ostrovy daleko od spawnu pryč
                for (int[] o : OLD_ISLES) for (int x = -15; x <= 15; x++) for (int z = -15; z <= 15; z++) for (int k = -16; k <= 34; k++) w.getBlockAt(o[0] + x, 190 + k, o[1] + z).setType(Material.AIR, false);
            buildHub(w, y);   // ostrovy miniher jsou v lobby, ne v survivalu
            w.getPersistentDataContainer().set(vk, PersistentDataType.INTEGER, HUB_VER);
            w.setSpawnLocation(0, y + 1, 4);
        }
        Bukkit.getScheduler().runTaskLater(pl, () -> { npcs(w); World mk = sv.world(SvSurvival.MARKET); if (mk != null) stallLabels(mk); }, 20);
    }
    private void buildHub(World w, int y) {
        Random r = new Random(7);
        int R = 48;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.hypot(x, z); if (d > R) continue;
            for (int k = 1; k <= 30; k++) w.getBlockAt(x, y + k, z).setType(Material.AIR, false);
            for (int k = 0; k >= -4; k--) { Block b = w.getBlockAt(x, y + k, z); if (k == 0) b.setType(d > R - 1.2 ? Material.MOSSY_STONE_BRICKS : (int) d % 6 == 0 ? Material.POLISHED_ANDESITE : ((x + z) & 1) == 0 ? Material.STONE_BRICKS : Material.CRACKED_STONE_BRICKS, false);
                else if (b.getType().isAir() || b.isLiquid()) b.setType(Material.STONE, false); }
        }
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
        // cesty ke čtyřem domkům, stromy, záhonky
        for (int t = 4; t <= R; t++) for (int wd = -1; wd <= 1; wd++) for (int[] dd : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            w.getBlockAt(dd[0] * t + dd[1] * wd, y, dd[1] * t + dd[0] * wd).setType(wd == 0 ? Material.DIRT_PATH : Material.POLISHED_ANDESITE, false);
        for (int[] h : new int[][]{{24, 14}, {-24, 14}, {24, -14}, {-24, -14}}) house(w, h[0], y, h[1], r);
        for (int i = 0; i < 10; i++) { double an = i * Math.PI / 5 + 0.3; int x = (int) Math.round(Math.cos(an) * 30), z = (int) Math.round(Math.sin(an) * 30);
            if (Math.abs(x) <= 2 || Math.abs(z) <= 2) continue; tree(w, x, y, z, r); }
        Material[] fl = {Material.POPPY, Material.DANDELION, Material.CORNFLOWER, Material.ALLIUM, Material.OXEYE_DAISY, Material.AZURE_BLUET};
        for (int i = 0; i < 70; i++) { double an = r.nextDouble() * Math.PI * 2, d = 20 + r.nextDouble() * 12; int x = (int) (Math.cos(an) * d), z = (int) (Math.sin(an) * d);
            if (Math.abs(x) <= 2 || Math.abs(z) <= 2 || !w.getBlockAt(x, y + 1, z).getType().isAir()) continue;
            w.getBlockAt(x, y, z).setType(Material.GRASS_BLOCK, false); w.getBlockAt(x, y + 1, z).setType(fl[r.nextInt(fl.length)], false); }
        // hodinová věž za kašnou
        for (int k = 1; k <= 16; k++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.abs(x) == 2 || Math.abs(z) == 2)
            w.getBlockAt(x, y + k, -9 + z).setType(k % 5 == 0 ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS, false);
        for (int k = 0; k <= 4; k++) for (int x = -3 + k; x <= 3 - k; x++) for (int z = -3 + k; z <= 3 - k; z++) w.getBlockAt(x, y + 17 + k, -9 + z).setType(Material.DEEPSLATE_TILES, false);
        w.getBlockAt(0, y + 13, -6).setType(Material.CLOCK.isBlock() ? Material.STONE : Material.GOLD_BLOCK, false); w.getBlockAt(0, y + 12, -7).setType(Material.BELL, false);
        for (int k = 1; k <= 2; k++) w.getBlockAt(0, y + k, -7).setType(Material.AIR, false);
        buildFountain(w, y);
        portal(w, 0, y, 24, "&d&l🛒 TRŽIŠTĚ\n&7stánky ve vzduchu");
        // brána a vlajky
        for (int[] g : new int[][]{{0, R}, {0, -R}, {R, 0}, {-R, 0}}) for (int k = 1; k <= 5; k++) {
            w.getBlockAt(g[0] + (g[1] != 0 ? 2 : 0), y + k, g[1] + (g[0] != 0 ? 2 : 0)).setType(Material.STONE_BRICK_WALL, false);
            w.getBlockAt(g[0] - (g[1] != 0 ? 2 : 0), y + k, g[1] - (g[0] != 0 ? 2 : 0)).setType(Material.STONE_BRICK_WALL, false); }
    }
    private void house(World w, int cx, int y, int cz, Random r) {
        Material[] wall = {Material.OAK_PLANKS, Material.SPRUCE_PLANKS, Material.BIRCH_PLANKS};
        Material wm = wall[r.nextInt(wall.length)];
        for (int k = 1; k <= 4; k++) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3; if (!edge) continue;
            boolean corner = Math.abs(x) == 3 && Math.abs(z) == 3;
            w.getBlockAt(cx + x, y + k, cz + z).setType(corner ? Material.STRIPPED_OAK_LOG : k == 2 && (x == 0 || z == 0) ? Material.GLASS_PANE : wm, false); }
        for (int k = 0; k <= 3; k++) for (int x = -4 + k; x <= 4 - k; x++) for (int z = -4; z <= 4; z++) w.getBlockAt(cx + x, y + 5 + k, cz + z).setType(k == 3 ? Material.DARK_OAK_PLANKS : Material.DEEPSLATE_TILES, false);
        int dz = cz > 0 ? -3 : 3; w.getBlockAt(cx, y + 1, cz + dz).setType(Material.AIR, false); w.getBlockAt(cx, y + 2, cz + dz).setType(Material.AIR, false);
        w.getBlockAt(cx, y + 4, cz + dz + (dz > 0 ? 1 : -1)).setType(Material.LANTERN, false);
        w.getBlockAt(cx + 2, y + 1, cz).setType(Material.CRAFTING_TABLE, false); w.getBlockAt(cx - 2, y + 1, cz).setType(Material.CHEST, false); w.getBlockAt(cx, y + 4, cz).setType(Material.LANTERN, false);
    }
    private void tree(World w, int x, int y, int z, Random r) {
        int h = 4 + r.nextInt(2); for (int k = 1; k <= h; k++) w.getBlockAt(x, y + k, z).setType(Material.OAK_LOG, false);
        for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) for (int k = h - 1; k <= h + 1; k++) if (Math.abs(a) + Math.abs(c) + Math.max(0, k - h) * 2 <= 3 && w.getBlockAt(x + a, y + k, z + c).getType().isAir())
            w.getBlockAt(x + a, y + k, z + c).setType(r.nextInt(6) == 0 ? Material.FLOWERING_AZALEA_LEAVES : Material.OAK_LEAVES, false);
        w.getBlockAt(x, y, z).setType(Material.GRASS_BLOCK, false);
    }
    /** stoupneš na azurový pad = teleport na ostrov; na ostrově pad zpátky na spawn */
    @EventHandler public void pad(org.bukkit.event.player.PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        World w = e.getTo().getWorld(); if (!SvSurvival.SURV.equals(w.getName())) return;
        Block under = e.getTo().clone().add(0, -1, 0).getBlock();
        if (under.getType() != Material.SEA_LANTERN || under.getRelative(BlockFace.NORTH).getType() != Material.CYAN_GLAZED_TERRACOTTA) return;
        Player p = e.getPlayer(); int y = hubY(w);
        if (under.getY() == y) { double an = Math.atan2(under.getZ(), under.getX()); Object[] best = ISLES[0]; double bd = 9;
            for (Object[] is : ISLES) { double d = Math.abs(Math.atan2((int) is[3], (int) is[2]) - an); if (d < bd) { bd = d; best = is; } }
            Object[] t = best; p.teleport(new Location(w, (int) t[2] + 0.5, isleY(w) + 2, (int) t[3] + 0.5, p.getLocation().getYaw(), 0)); U.title(p, (String) t[0], "&7azurový pad = zpět na spawn"); }
        else spawn(p);
        p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1.3f); w.spawnParticle(Particle.PORTAL, p.getLocation(), 40, 0.5, 1, 0.5, 0.5);
    }
    // ================= tržiště (pronajímatelné obchody) =================
    static final int STALLS = 16;
    static int[] stall(int i) { double an = (i + 0.5) * Math.PI * 2 / STALLS; return new int[]{(int) Math.round(Math.cos(an) * 26), (int) Math.round(Math.sin(an) * 26)}; }
    static final class Stall { UUID owner; String name = "Obchod"; int price = 10; }
    final Stall[] stalls = new Stall[STALLS];
    private final Map<UUID, Integer> earnings = new HashMap<>();
    private File stallFile;
    private void loadStalls() {
        stallFile = pl.dataFile("sv-trh.yml"); YamlConfiguration y = YamlConfiguration.loadConfiguration(stallFile);
        for (int i = 0; i < STALLS; i++) { var c = y.getConfigurationSection("s" + i); if (c == null) continue; Stall st = new Stall();
            st.owner = UUID.fromString(c.getString("owner")); st.name = c.getString("name", "Obchod"); st.price = c.getInt("price", 10); stalls[i] = st; }
        var e = y.getConfigurationSection("earn"); if (e != null) for (String k : e.getKeys(false)) earnings.put(UUID.fromString(k), e.getInt(k));
    }
    private void saveStalls() {
        YamlConfiguration y = new YamlConfiguration();
        for (int i = 0; i < STALLS; i++) { Stall st = stalls[i]; if (st == null) continue; y.set("s" + i + ".owner", st.owner.toString()); y.set("s" + i + ".name", st.name); y.set("s" + i + ".price", st.price); }
        for (var e : earnings.entrySet()) y.set("earn." + e.getKey(), e.getValue());
        try { y.save(stallFile); } catch (Exception ex) { pl.getLogger().warning("trh: " + ex.getMessage()); }
        World w = Bukkit.getWorld(SvSurvival.MARKET); if (w != null) stallLabels(w);
    }
    private int stallAt(Block b) {
        if (b == null || !SvSurvival.MARKET.equals(b.getWorld().getName()) || b.getType() != Material.BARREL) return -1;
        if (b.getY() != MY + 1) return -1;
        for (int i = 0; i < STALLS; i++) { int[] c = stall(i); if (b.getX() == c[0] && b.getZ() == c[1]) return i; }
        return -1;
    }
    void stallLabels(World w) {
        for (var e : w.getEntities()) if (e.getScoreboardTags().contains("sv_stall")) e.remove();
        int y = MY;
        for (int i = 0; i < STALLS; i++) { int[] c = stall(i); Stall st = stalls[i];
            String t = st == null ? "&a&l🛒 VOLNÝ OBCHOD\n&7Pronájem: &e/trh &7(" + RENT + " ⛃)" : "&6&l🛒 " + st.name + "\n&7" + Bukkit.getOfflinePlayer(st.owner).getName() + " &8· &e" + st.price + " ⛃/kus";
            w.spawn(new Location(w, c[0] + 0.5, y + 2.6, c[1] + 0.5), org.bukkit.entity.TextDisplay.class, d -> { d.text(U.c(t)); d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
                d.setPersistent(false); d.addScoreboardTag("sv_stall"); d.setBackgroundColor(Color.fromARGB(140, 20, 12, 6)); }); }
    }
    static final int RENT = 500;
    static final class Market implements InventoryHolder { Inventory inv; int stall = -1; @Override public @NotNull Inventory getInventory() { return inv; } }
    public void trh(Player p, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase() : "";
        int mine = -1; for (int i = 0; i < STALLS; i++) if (stalls[i] != null && stalls[i].owner.equals(p.getUniqueId())) mine = i;
        switch (sub) {
            case "cena", "price" -> { if (mine < 0 || a.length < 2) { U.msg(p, "&7Použití: &e/trh cena <mince za kus>"); return; }
                try { stalls[mine].price = Math.max(1, Math.min(100000, Integer.parseInt(a[1]))); saveStalls(); U.msg(p, "&aCena nastavena na &e" + stalls[mine].price + " ⛃ &aza kus."); } catch (NumberFormatException ex) { U.msg(p, "&cZadej číslo."); } }
            case "nazev", "name" -> { if (mine < 0 || a.length < 2) { U.msg(p, "&7Použití: &e/trh nazev <název obchodu>"); return; }
                stalls[mine].name = String.join(" ", Arrays.copyOfRange(a, 1, a.length)).replace("&", "").substring(0, Math.min(24, String.join(" ", Arrays.copyOfRange(a, 1, a.length)).length())); saveStalls(); U.msg(p, "&aObchod se teď jmenuje &f" + stalls[mine].name); }
            case "zrusit", "cancel" -> { if (mine < 0) { U.msg(p, "&cNemáš obchod."); return; } stalls[mine] = null; saveStalls(); U.msg(p, "&eObchod uvolněn. Věci v sudu tam zůstaly – vyber si je hned!"); }
            case "vydelek", "earnings" -> { int n = earnings.getOrDefault(p.getUniqueId(), 0); if (n <= 0) { U.msg(p, "&7Zatím nic nevyděláno."); return; } earnings.remove(p.getUniqueId()); saveStalls(); pl.coins.add(p, n, "trh"); U.msg(p, "&a+" + n + " ⛃ z tvého obchodu!"); }
            default -> {
                Market h = new Market(); h.inv = Bukkit.createInventory(h, 36, U.c("&8🛒 Tržiště – pronájem obchodu")); 
                for (int i = 0; i < STALLS; i++) { Stall st = stalls[i];
                    ItemStack it = st == null ? U.item(Material.LIME_WOOL, 1, "&a🛒 Stánek " + (i + 1) + " &7– volný", "&7Pronájem napořád: &e" + RENT + " ⛃", "&eKlikni a je tvůj")
                            : U.item(Material.RED_WOOL, 1, "&c🛒 Stánek " + (i + 1) + " &7– " + st.name, "&7Majitel: &f" + Bukkit.getOfflinePlayer(st.owner).getName(), "&7Cena: &e" + st.price + " ⛃/kus");
                    h.inv.setItem(9 + i, U.tag(it, "sv_stall", String.valueOf(i))); }
                h.inv.setItem(31, U.item(Material.BOOK, 1, "&6Jak to funguje", "&7Do sudu ve stánku dej věci na prodej.", "&e/trh cena <mince> &7– cena za kus", "&e/trh nazev <název> &7– jméno obchodu", "&e/trh vydelek &7– vyber si mince", "&e/trh zrusit &7– vrátit stánek"));
                p.openInventory(h.inv);
            }
        }
    }
    @EventHandler public void marketClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Market h) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        if (h.stall < 0) {   // pronájem
            String t = U.tagOf(e.getCurrentItem(), "sv_stall"); if (t == null) return; int i = Integer.parseInt(t);
            for (Stall st : stalls) if (st != null && st.owner.equals(p.getUniqueId())) { U.bar(p, "&cUž máš jeden obchod."); return; }
            if (stalls[i] != null) { U.bar(p, "&cTenhle stánek je obsazený."); return; }
            if (!pl.coins.pay(p, RENT)) { U.bar(p, "&cNa pronájem potřebuješ " + RENT + " ⛃."); return; }
            Stall st = new Stall(); st.owner = p.getUniqueId(); st.name = p.getName() + "ův obchod"; stalls[i] = st; saveStalls(); p.closeInventory();
            U.title(p, "&a🛒 Máš obchod!", "&7Stánek " + (i + 1) + " – portál na tržiště je u fontány"); return;
        }
        // nákup ze stánku
        if (e.getClickedInventory() != e.getInventory() || e.getCurrentItem() == null) return;
        Stall st = stalls[h.stall]; if (st == null) return;
        Block bar = barrel(p.getWorld(), h.stall); if (!(bar.getState() instanceof org.bukkit.block.Barrel b)) return;
        ItemStack want = b.getInventory().getItem(e.getSlot()); if (want == null) return;
        int n = e.isShiftClick() ? want.getAmount() : 1, cost = n * st.price;
        if (!pl.coins.pay(p, cost)) { U.bar(p, "&cNemáš " + cost + " ⛃."); return; }
        ItemStack got = want.clone(); got.setAmount(n); want.setAmount(want.getAmount() - n); b.getInventory().setItem(e.getSlot(), want.getAmount() > 0 ? want : null);
        p.getInventory().addItem(got).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x));
        Player o = Bukkit.getPlayer(st.owner);
        if (o != null) { pl.coins.add(o, cost, "trh"); U.msg(o, "&a🛒 " + p.getName() + " koupil " + n + "× u tebe (+" + cost + " ⛃)"); } else { earnings.merge(st.owner, cost, Integer::sum); saveStalls(); }
        p.playSound(p, Sound.ENTITY_VILLAGER_YES, 1, 1.2f); openStall(p, h.stall);
    }
    private Block barrel(World w, int i) { int[] c = stall(i); World m = Bukkit.getWorld(SvSurvival.MARKET); return m.getBlockAt(c[0], MY + 1, c[1]); }
    private void openStall(Player p, int i) {
        Block bar = barrel(p.getWorld(), i); if (!(bar.getState() instanceof org.bukkit.block.Barrel b)) return;
        Stall st = stalls[i]; Market h = new Market(); h.stall = i;
        h.inv = Bukkit.createInventory(h, 27, U.c("&8🛒 " + st.name + " &7– " + st.price + " ⛃/kus"));
        for (int k = 0; k < 27; k++) { ItemStack it = b.getInventory().getItem(k); if (it != null) h.inv.setItem(k, it.clone()); }
        p.openInventory(h.inv);
    }
    @EventHandler(priority = EventPriority.LOWEST) public void stallUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        int i = stallAt(e.getClickedBlock()); if (i < 0) return;
        Player p = e.getPlayer(); Stall st = stalls[i];
        if (st == null) { e.setCancelled(true); U.msg(p, "&aTenhle stánek je volný! &7Pronajmi si ho přes &e/trh &7za " + RENT + " ⛃."); return; }
        if (st.owner.equals(p.getUniqueId())) return;   // majitel otevře sud normálně
        e.setCancelled(true); openStall(p, i);
    }
    @EventHandler public void joinEarn(org.bukkit.event.player.PlayerJoinEvent e) {
        Integer n = earnings.get(e.getPlayer().getUniqueId());
        if (n != null && n > 0) Bukkit.getScheduler().runTaskLater(pl, () -> U.msg(e.getPlayer(), "&a🛒 Tvůj obchod vydělal &e" + n + " ⛃&a! Vyzvedni si je: &e/trh vydelek"), 60);
    }

    /** NPC se skiny z resource packu */
    private static final String NPC = "sv_hub_npc";
    private static final String[][] ROLES = {
            {"guide", "&a&lPrůvodce Pepa", "&7Jak začít? &8· &eklikni"}, {"trader", "&6&lObchodnice Máňa", "&7Batohy, lana, glóbusy &8· &eklikni"},
            {"captain", "&b&lKapitán Ostrovák", "&7Kde jsou ostrovy miniher? &8· &eklikni"}, {"realtor", "&f&lIng. Hvězdová", "&7Rezidence a pozemky &8· &eklikni"},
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
    static final Object[][] SHOP = {{"backpack", 250}, {"rope", 40}, {"globe", 120}, {"signpost", 60}, {"oxygen_helmet", 400}, {"wrench", 80}, {"bracelet_small", 350}, {"bracelet_big", 350}};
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
        if (true) { U.msg(p, "&bOstrovy miniher jsou kolem lobby &7– přejdi po mostě k ostrovu a vlez do portálu. &e/lobby"); return; }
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
            p.teleport(new Location(w, (int) is[2] + 0.5, isleY(w) + 2, (int) is[3] + 0.5)); p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1.2f);
            U.title(p, (String) is[0], "&7/spawn = zpátky"); return; }
        if (e.getInventory().getHolder() instanceof Shop) { e.setCancelled(true);
            String t = U.tagOf(e.getCurrentItem(), "sv_shop"); if (t == null) return; Object[] s = SHOP[Integer.parseInt(t)];
            if (!pl.coins.pay(p, (int) s[1])) { U.bar(p, "&cNemáš dost mincí."); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 1, 1); return; }
            p.getInventory().addItem(SvItems.item((String) s[0], 1)); p.playSound(p, Sound.ENTITY_VILLAGER_YES, 1, 1); U.bar(p, "&aKoupeno: " + SvItems.DEF.get(s[0])[1]); return; }
        if (e.getInventory().getHolder() instanceof Pack pk) {   // do batohu nejde dát jiný batoh
            ItemStack c = e.getCurrentItem(), cur = e.getCursor();
            if (SvItems.is(c, "backpack") && e.getClickedInventory() != e.getInventory() && e.isShiftClick()) e.setCancelled(true);
            if (SvItems.is(cur, "backpack") && e.getClickedInventory() == e.getInventory()) e.setCancelled(true);
            if (e.getClickedInventory() == e.getView().getBottomInventory() && e.getSlot() == pk.slot) e.setCancelled(true);   // otevřený batoh nejde přesunout
            if (e.getHotbarButton() == pk.slot) e.setCancelled(true);
            if (e.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY) e.setCancelled(true);
            if (pk.slot == e.getSlot() && e.getClickedInventory() == p.getInventory()) e.setCancelled(true);
        }
    }
    private void buildIsles(World w) {
        Random r = new Random(11);
        for (int i = 0; i < ISLES.length; i++) {
            int cx = (int) ISLES[i][2], cz = (int) ISLES[i][3], y = isleY(w), R = 13;
            Material top = switch (i) { case 0 -> Material.RED_TERRACOTTA; case 1 -> Material.GRASS_BLOCK; case 2 -> Material.SNOW_BLOCK; case 3 -> Material.LIME_CONCRETE; case 4 -> Material.WHITE_CONCRETE; default -> Material.SNOW_BLOCK; };
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) { double d = Math.hypot(x, z) / R; if (d > 1) continue;
                int dep = (int) Math.round((1 - d) * 12) + 1;
                for (int k = 0; k < dep; k++) w.getBlockAt(cx + x, y - k, cz + z).setType(k == 0 ? top : k < 3 ? Material.DIRT : r.nextInt(4) == 0 ? Material.COBBLESTONE : Material.STONE, false); }
            for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) w.getBlockAt(cx + a, y, cz + R - 3 + c).setType(a == 0 && c == 0 ? Material.SEA_LANTERN : Material.CYAN_GLAZED_TERRACOTTA, false);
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
        sv.life.goHome(p);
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
            case "home" -> { e.setCancelled(true); spawn(p); }
            case "emotes" -> { e.setCancelled(true); p.performCommand("emote"); }
            case "music" -> { e.setCancelled(true); p.performCommand("hudba"); }
            case "recipes" -> { e.setCancelled(true); recipeGui.open(p); }
            case "bracelet_small", "bracelet_big" -> { e.setCancelled(true);
                var at = p.getAttribute(org.bukkit.attribute.Attribute.SCALE); if (at == null) return;
                double want = id.equals("bracelet_small") ? 0.35 : 1.8;
                boolean on = Math.abs(at.getBaseValue() - want) > 0.01;
                at.setBaseValue(on ? want : 1.0);
                var reach = p.getAttribute(org.bukkit.attribute.Attribute.BLOCK_INTERACTION_RANGE); if (reach != null) reach.setBaseValue(on && want > 1 ? 7 : 4.5);
                p.playSound(p, on ? Sound.BLOCK_AMETHYST_BLOCK_RESONATE : Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1, on && want < 1 ? 1.8f : 0.6f);
                p.getWorld().spawnParticle(Particle.WITCH, p.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.05);
                U.bar(p, on ? (want < 1 ? "&b💠 Jsi malý!" : "&6💠 Jsi obr!") : "&7Normální velikost"); }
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
        savePack(p, h); p.playSound(p, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1, 0.8f);
    }
    /** zapíše obsah otevřeného batohu do předmětu (volá se při každé změně, ne až při zavření) */
    static void savePack(Player p, Pack h) {
        ItemStack it = p.getInventory().getItem(h.slot);
        if (!SvItems.is(it, "backpack")) { for (int i = 0; i < p.getInventory().getSize(); i++) if (SvItems.is(p.getInventory().getItem(i), "backpack")) { h.slot = i; it = p.getInventory().getItem(i); break; } }
        if (!SvItems.is(it, "backpack")) return;
        var m = it.getItemMeta(); m.getPersistentDataContainer().set(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(h.inv.getContents())); it.setItemMeta(m);
    }
    /** pokud má hráč otevřený batoh, hned ho uložit (před zálohou inventáře, odpojením, aktualizací) */
    public static void flushPack(Player p) { if (p.getOpenInventory().getTopInventory().getHolder() instanceof Pack h) savePack(p, h); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void packChange(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Pack h) || !(e.getWhoClicked() instanceof Player p)) return;
        Bukkit.getScheduler().runTask(pl, () -> { if (p.getOpenInventory().getTopInventory() == h.inv) savePack(p, h); });
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void packDrag(org.bukkit.event.inventory.InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Pack h) || !(e.getWhoClicked() instanceof Player p)) return;
        Bukkit.getScheduler().runTask(pl, () -> { if (p.getOpenInventory().getTopInventory() == h.inv) savePack(p, h); });
    }
    /** kniha: jak se vyrábí vesmírné věci (otevře se jako opravdová kniha) */
    public void recipeBook(Player p) {
        ItemStack b = new ItemStack(Material.WRITTEN_BOOK); var m = (org.bukkit.inventory.meta.BookMeta) b.getItemMeta();
        m.setTitle("Recepty"); m.setAuthor("SquareStar");
        String[] pages = {
                "§2§lSURVIVAL\n§8kniha receptů\n\n§0Pec: surovina nebo prach → ingot/plát.\n\n§0Drtič: 1 surovina → §l2 prachy§r§0 (2× víc kovu!)",
                "§6§l☀ Solární panel\n§0SSS\nMDM\nIII\n\n§7S sklo, M meteoritový plát, D denní senzor, I železo",
                "§6§l⚙ Motor\n§0ITI\nIPI\nIRI\n\n§7T titanový ingot, P pec, R redstone\n\n§6§l🔋 Baterie\n§0TRT / TCT / TRT\n§7C měděný blok",
                "§6§l⚒ Drtič\n§0IPI\nMSM\nIII\n§7P píst, S kameník\n\n§6§l🔩 Montážní linka\n§0TCT\nRMR\nTTT\n§7C ponk, R redstone blok",
                "§6§l🚀 Raketová rampa\n§0YTY\nTTT\n§7Y žlutý beton\n\n§6§l⚡ Hřídel\n§0= hromosvod (měď)\n§7Spojuje stroje",
                "§c§lMontážní linka\n§0Trup: 6 titan + 2 železné bloky\nMotor: 4 titan, 2 blaze rod, plát\nNavigace: kompas, 2 pláty, 4 redstone, diamant\nRaketa: 2 trupy, motor, navigace",
                "§c§lPalivo a výbava\n§0Palivo: 8 uhlí + 2 titan. prach\nUranové palivo: 2 uran + titan. prach\nKyslíková helma: 3 titan + 2 sklo\nTepelný štít: 6 plátů + 4 obsidián",
                "§9§lVěci\n§0Batoh: kůže, provázek, truhla\nLano: 3 provázky\nGlóbus: sklo, mapa, klacek\nRozcestník: 3 prkna, 2 klacky\n\n§7Náramky koupíš u Obchodnice."};
        for (String pg : pages) m.addPages(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(pg));
        b.setItemMeta(m); p.openBook(b);
    }
    /** startovní vybavení survivalu (hotbar) – doplní, co chybí */
    public void kit(Player p) {
        String[] ids = {"home", "backpack", "recipes", "emotes", "music"};
        for (String id : ids) { boolean has = false; for (ItemStack it : p.getInventory().getContents()) if (SvItems.is(it, id)) has = true;
            if (has) continue;
            if (id.equals("backpack")) { for (ItemStack it : p.getEnderChest().getContents()) if (SvItems.is(it, id)) has = true; if (has) continue; }
            p.getInventory().addItem(SvItems.item(id, 1)); }
    }
    /** při odchodu ze survivalu normální velikost */
    public static void resetScale(Player p) {
        var at = p.getAttribute(org.bukkit.attribute.Attribute.SCALE); if (at != null) at.setBaseValue(1.0);
        var reach = p.getAttribute(org.bukkit.attribute.Attribute.BLOCK_INTERACTION_RANGE); if (reach != null) reach.setBaseValue(4.5);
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
        add("signpost", new String[]{"PSP", " S ", " S "}, 'P', Material.OAK_PLANKS, 'S', Material.STICK);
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
        return SvSurvival.SURV.equals(l.getWorld().getName()) && !p.isOp() && sv.life.denied(p, l);   // rezidence řeší SvLife
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void protBreak(BlockBreakEvent e) { if (denied(e.getPlayer(), e.getBlock().getLocation())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🏡 Tohle je cizí pozemek."); } }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void protPlace(BlockPlaceEvent e) { if (denied(e.getPlayer(), e.getBlock().getLocation())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🏡 Tohle je cizí pozemek."); } }
    @EventHandler(priority = EventPriority.LOW) public void protUse(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Material m = e.getClickedBlock().getType();
        boolean guarded = m.name().contains("CHEST") || m.name().contains("BARREL") || m.name().contains("SHULKER") || m.name().contains("FURNACE") || m.name().contains("DOOR") || m.name().contains("GATE") || m == Material.HOPPER || m == Material.NOTE_BLOCK;
        if (guarded && denied(e.getPlayer(), e.getClickedBlock().getLocation())) {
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
                if (SvSurvival.SURV.equals(l.getWorld().getName()) && Math.abs(l.getBlockX()) <= 70 && Math.abs(l.getBlockZ()) <= 70) { U.msg(p, "&cMoc blízko spawnu."); return; }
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


    // ================= velká fontána, portál a tržiště ve vzduchu =================
    private void buildFountain(World w, int y) {
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double d = Math.hypot(x, z); if (d > 6.6) continue;
            for (int k = 1; k <= 12; k++) w.getBlockAt(x, y + k, z).setType(Material.AIR, false);
            Block f = w.getBlockAt(x, y, z), b = w.getBlockAt(x, y - 1, z);
            if (d > 6.0) { f.setType(Material.QUARTZ_BLOCK, false); w.getBlockAt(x, y + 1, z).setType(Material.QUARTZ_SLAB, false); }
            else { b.setType(d > 4.5 && d < 5.4 ? Material.SEA_LANTERN : Material.PRISMARINE_BRICKS, false); f.setType(Material.WATER, false); }
            if (d <= 3.8) { f.setType(Material.QUARTZ_BLOCK, false); b.setType(Material.PRISMARINE_BRICKS, false);
                if (d > 3.0) { w.getBlockAt(x, y + 1, z).setType(Material.QUARTZ_BLOCK, false); w.getBlockAt(x, y + 2, z).setType(Material.QUARTZ_SLAB, false); }
                else w.getBlockAt(x, y + 1, z).setType(Material.WATER, false); }
            if (d <= 1.2) for (int k = 1; k <= 3; k++) w.getBlockAt(x, y + k, z).setType(Material.CHISELED_QUARTZ_BLOCK, false);
            if (d <= 2.2) { w.getBlockAt(x, y + 4, z).setType(Material.QUARTZ_BLOCK, false);
                if (d > 1.5) w.getBlockAt(x, y + 5, z).setType(Material.QUARTZ_BLOCK, false); else if (d > 0.5) w.getBlockAt(x, y + 5, z).setType(Material.WATER, false); }
        }
        for (int k = 5; k <= 7; k++) w.getBlockAt(0, y + k, 0).setType(Material.CHISELED_QUARTZ_BLOCK, false);
        w.getBlockAt(0, y + 8, 0).setType(Material.SEA_LANTERN, false); w.getBlockAt(0, y + 9, 0).setType(Material.LIGHTNING_ROD, false);
        for (int a = 0; a < 8; a++) { double an = a * Math.PI / 4 + Math.PI / 8; int x = (int) Math.round(Math.cos(an) * 8.2), z = (int) Math.round(Math.sin(an) * 8.2);
            for (int k = 1; k <= 3; k++) w.getBlockAt(x, y + k, z).setType(Material.QUARTZ_PILLAR, false); w.getBlockAt(x, y + 4, z).setType(Material.SEA_LANTERN, false); }
    }
    /** obloukový portál (rám z crying obsidiánu), vstup se hlídá v SvZones */
    void portal(World w, int cx, int y, int cz, String label) {
        for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 5; k++) {
            boolean frame = Math.abs(dx) == 2 || k == 5;
            Block b = w.getBlockAt(cx + dx, y + k, cz);
            b.setType(frame ? ((dx + k) % 2 == 0 ? Material.CRYING_OBSIDIAN : Material.OBSIDIAN) : Material.AIR, false); }
        for (int dx = -2; dx <= 2; dx++) w.getBlockAt(cx + dx, y, cz).setType(Material.POLISHED_BLACKSTONE, false);
        w.getBlockAt(cx - 3, y + 1, cz).setType(Material.SEA_LANTERN, false); w.getBlockAt(cx + 3, y + 1, cz).setType(Material.SEA_LANTERN, false);
        for (var e : w.getNearbyEntities(new Location(w, cx + 0.5, y + 7, cz + 0.5), 1, 1, 1)) if (e.getScoreboardTags().contains("sv_portal")) e.remove();
        w.spawn(new Location(w, cx + 0.5, y + 7, cz + 0.5), org.bukkit.entity.TextDisplay.class, d -> { d.text(U.c(label)); d.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
            d.addScoreboardTag("sv_portal"); d.setBackgroundColor(Color.fromARGB(140, 10, 0, 20)); d.setShadowed(true); });
    }
    /** tržiště: kruhová plošina ve vzduchu (void svět), 16 parcel, bariéra kolem, portál zpět */
    public void buildMarket(World w) {
        var vk = new NamespacedKey("squarestar", "sv_market_ver");
        if (w.getPersistentDataContainer().getOrDefault(vk, PersistentDataType.INTEGER, 0) >= MARKET_VER) return;
        int R = 40;
        Material[] col = {Material.RED_CONCRETE, Material.ORANGE_CONCRETE, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE, Material.GREEN_CONCRETE, Material.CYAN_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.BLUE_CONCRETE,
                Material.PURPLE_CONCRETE, Material.MAGENTA_CONCRETE, Material.PINK_CONCRETE, Material.BROWN_CONCRETE, Material.RED_CONCRETE, Material.ORANGE_CONCRETE, Material.LIME_CONCRETE, Material.BLUE_CONCRETE};
        for (int x = -R - 3; x <= R + 3; x++) for (int z = -R - 3; z <= R + 3; z++) {
            double d = Math.hypot(x, z);
            if (d <= R) {
                Material m = d > R - 1.2 ? Material.SEA_LANTERN : d <= 13 ? (((x + z) & 1) == 0 ? Material.QUARTZ_BLOCK : Material.POLISHED_DIORITE)
                        : (Math.abs(x) <= 1 || Math.abs(z) <= 1 || Math.abs(Math.abs(x) - Math.abs(z)) <= 1) ? Material.STONE_BRICKS : ((x + z) & 1) == 0 ? Material.SMOOTH_STONE : Material.STONE;
                w.getBlockAt(x, MY, z).setType(m, false); w.getBlockAt(x, MY - 1, z).setType(Material.STONE, false);
            } else if (d > R + 0.5 && d <= R + 2.5) for (int k = MY - 3; k <= MY + 70; k++) w.getBlockAt(x, k, z).setType(Material.BARRIER, false);
        }
        for (int i = 0; i < STALLS; i++) { int[] c = stall(i);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                w.getBlockAt(c[0] + x, MY, c[1] + z).setType(Math.abs(x) == 3 || Math.abs(z) == 3 ? col[i] : Material.WHITE_CONCRETE, false);
                if (Math.abs(x) == 3 && Math.abs(z) == 3) { w.getBlockAt(c[0] + x, MY + 1, c[1] + z).setType(Material.SPRUCE_FENCE, false); w.getBlockAt(c[0] + x, MY + 2, c[1] + z).setType(Material.SPRUCE_FENCE, false); w.getBlockAt(c[0] + x, MY + 3, c[1] + z).setType(Material.LANTERN, false); } }
            w.getBlockAt(c[0], MY + 1, c[1]).setType(Material.BARREL, false); }
        for (int a = 0; a < 8; a++) { double an = a * Math.PI / 4 + Math.PI / 8; int x = (int) Math.round(Math.cos(an) * 11), z = (int) Math.round(Math.sin(an) * 11);
            for (int k = 1; k <= 4; k++) w.getBlockAt(x, MY + k, z).setType(Material.QUARTZ_PILLAR, false); w.getBlockAt(x, MY + 5, z).setType(Material.SEA_LANTERN, false); }
        portal(w, 0, MY, 0, "&a&l🌍 ZPĚT DO SURVIVALU\n&7portál");
        w.setSpawnLocation(0, MY + 1, 6);
        w.getPersistentDataContainer().set(vk, PersistentDataType.INTEGER, MARKET_VER);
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
            if (r.nextInt(3) == 0) { World ww = Bukkit.getWorld(w.getUID()); if (ww != null)
                reg.spawn(new Location(ww, x0 + 4.5, y0 + 1, z0 + 6.5), org.bukkit.entity.WitherSkeleton.class, ws -> {
                    ws.customName(U.c("&4&l☠ Strážce hrobky")); ws.setCustomNameVisible(true); ws.addScoreboardTag("sv_boss"); ws.setPersistent(true); ws.setRemoveWhenFarAway(false);
                    ws.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(120); ws.setHealth(120);
                    var eq = ws.getEquipment(); ws.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE).setBaseValue(12);
                    eq.setHelmetDropChance(0); eq.setChestplateDropChance(0); eq.setItemInMainHandDropChance(0); }); }
            // poklad navíc: meteoritová a titanová ruda ve stěnách
            for (int k = 0; k < 3; k++) reg.setBlockData(x0 + (r.nextBoolean() ? 0 : 8), y0 + 1 + r.nextInt(3), z0 + 1 + r.nextInt(7), Gen.data(r.nextBoolean() ? "meteorit_ore" : "titan_ore"));
        }
    }
}
