package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Lang;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.Color;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;

/**
 * Nový survival: normální svět. Hráč si na mapě vybere biom, dostane rezidenci (jeden chunk 16x16, ohraničený),
 * může ji sdílet, banovat otravné hráče a žádat kamarády o teleport (/tpsurvive).
 */
public final class SvLife implements Listener {
    /** výběr na mapě: název cs/en, ikona, slot na mapě, biomy, ve kterých se hledá místo */
    enum Sel {
        TUNDRA("Tundra", "Tundra", Material.SNOW_BLOCK, 4, Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA),
        MOUNTAINS("Hory", "Mountains", Material.STONE, 11, Biome.WINDSWEPT_HILLS, Biome.STONY_PEAKS, Biome.JAGGED_PEAKS),
        FOREST("Les", "Forest", Material.OAK_LOG, 21, Biome.FOREST, Biome.BIRCH_FOREST, Biome.DARK_FOREST),
        JUNGLE("Džungle", "Jungle", Material.JUNGLE_LOG, 33, Biome.JUNGLE, Biome.SPARSE_JUNGLE),
        SAVANNA("Savana", "Savanna", Material.ACACIA_LOG, 29, Biome.SAVANNA, Biome.SAVANNA_PLATEAU),
        DESERT("Poušť", "Desert", Material.SAND, 38, Biome.DESERT),
        SWAMP("Bažina", "Swamp", Material.LILY_PAD, 24, Biome.SWAMP, Biome.MANGROVE_SWAMP),
        COAST("Oceán (pobřeží)", "Ocean (coast)", Material.PRISMARINE, 43, Biome.BEACH);
        final String cs, en; final Material icon; final int slot; final Biome[] biomes;
        Sel(String cs, String en, Material icon, int slot, Biome... b) { this.cs = cs; this.en = en; this.icon = icon; this.slot = slot; this.biomes = b; }
        boolean has(Biome b) { for (Biome x : biomes) if (x.equals(b)) return true; return false; }
    }
    static final class Plot {
        UUID owner; String ownerName, name, biome; int cx, cz;
        final Set<UUID> members = new HashSet<>(), banned = new HashSet<>();
        /** dokoupené chunky (kromě hlavního cx,cz) */
        final Set<Long> extra = new LinkedHashSet<>();
        boolean has(int x, int z) { return x == cx && z == cz || extra.contains(key(x, z)); }
        /** všechny chunky rezidence */
        List<int[]> chunks() { List<int[]> l = new ArrayList<>(); l.add(new int[]{cx, cz}); for (long k : extra) l.add(new int[]{(int) (k >> 32), (int) k}); return l; }
        boolean allowed(UUID u) { return owner.equals(u) || members.contains(u) || !banned.contains(u) && Kral.shares(owner, u); }
    }
    static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
    private static final class MapHolder implements InventoryHolder {
        Inventory inv; @Override public Inventory getInventory() { return inv; }
    }

    private final SquareStar pl; private final SvSurvival sv;
    private final Map<UUID, Plot> plots = new LinkedHashMap<>();
    private final Map<String, int[]> base = new HashMap<>();
    private final File file;
    private final Map<UUID, long[]> lastChunk = new HashMap<>();
    /** žádosti o teleport: cíl -> {kdo, čas} */
    private final Map<UUID, Object[]> tpReq = new HashMap<>();

    public SvLife(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; file = new File(pl.getDataFolder(), "life.yml"); load();
        Bukkit.getPluginManager().registerEvents(this, pl); kral = new Kral(pl, this); new HradVyber(pl, this);
        borderTask = Bukkit.getScheduler().runTaskTimer(pl, () -> { borderTick(); cornerTick(); }, 40, 10); Bukkit.getScheduler().runTaskTimer(pl, this::pvpTick, 60, 100);
        
    }

    /** nový svět = staré rezidence a základní chunky už neplatí */
    public void resetAll() { plots.clear(); base.clear(); picking.clear(); save(); }

    // ---------------- úložiště ----------------
    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        var ps = y.getConfigurationSection("plots");
        if (ps != null) for (String k : ps.getKeys(false)) {
            Plot p = new Plot(); p.owner = UUID.fromString(k); p.ownerName = ps.getString(k + ".ownerName", "?"); p.name = ps.getString(k + ".name", "");
            p.biome = ps.getString(k + ".biome", "FOREST"); p.cx = ps.getInt(k + ".cx"); p.cz = ps.getInt(k + ".cz");
            for (String s : ps.getStringList(k + ".members")) p.members.add(UUID.fromString(s));
            for (String s : ps.getStringList(k + ".banned")) p.banned.add(UUID.fromString(s));
            for (String s : ps.getStringList(k + ".extra")) { String[] xz = s.split(","); p.extra.add(key(Integer.parseInt(xz[0]), Integer.parseInt(xz[1]))); }
            plots.put(p.owner, p);
        }
        var bs = y.getConfigurationSection("base");
        if (bs != null) for (String k : bs.getKeys(false)) { var l = bs.getIntegerList(k); if (l.size() == 2) base.put(k, new int[]{l.get(0), l.get(1)}); }
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Plot p : plots.values()) { String k = "plots." + p.owner; y.set(k + ".ownerName", p.ownerName); y.set(k + ".name", p.name); y.set(k + ".biome", p.biome);
            y.set(k + ".cx", p.cx); y.set(k + ".cz", p.cz); y.set(k + ".members", p.members.stream().map(UUID::toString).toList()); y.set(k + ".banned", p.banned.stream().map(UUID::toString).toList());
            y.set(k + ".extra", p.extra.stream().map(c -> (int) (c >> 32) + "," + (int) (long) c).toList()); }
        for (var e : base.entrySet()) y.set("base." + e.getKey(), List.of(e.getValue()[0], e.getValue()[1]));
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("life.yml: " + ex.getMessage()); }
    }

    // ---------------- pomocné ----------------
    private static String t(Player p, String cs, String en) { return Lang.en(p) ? en : cs; }
    private static String selName(Player p, String key) { try { Sel s = Sel.valueOf(key); return t(p, s.cs, s.en); } catch (Exception e) { return key; } }
    public final Kral kral;
    /** domov hráče i když není online */
    Location homeAt(UUID u) { Plot pt = plots.get(u); World w = sv.world(SvSurvival.SURV); return pt == null || w == null ? null : homeOf(w, pt); }
    private static Color edge(Plot pt, boolean mine) { int k = Kral.color(pt.owner); return Color.fromRGB(k >= 0 ? k : mine ? 0x55FF55 : 0xFFAA00); }
    /** soused ze stejného království: mezi nimi se hranice nekreslí */
    private boolean joined(Plot pt, int x, int z) { if (pt.has(x, z)) return true; if (Kral.of(pt.owner) == null) return false; for (Plot o : plots.values()) if (o != pt && o.has(x, z)) return Kral.same(pt.owner, o.owner); return false; }
    public Plot plotOf(UUID u) { return plots.get(u); }
    // ---------------- hrad: území, které patří celému království ----------------
    /** proč tu hrad (nebo jeho další chunk) být nemůže; null = může */
    String castleBad(UUID seat, int cx, int cz) {
        Plot c = plots.get(seat); if (c != null && c.has(cx, cz)) return "Tenhle chunk už k hradu patří."; if (isPlot(cx, cz)) return "Tady už někdo bydlí."; if (c != null && !(c.has(cx + 1, cz) || c.has(cx - 1, cz) || c.has(cx, cz + 1) || c.has(cx, cz - 1))) return "Chunk musí sousedit s hradem.";
        for (Plot o : plots.values()) { if (Kral.same(o.owner, seat)) continue; for (int[] k : o.chunks()) if (Math.abs(k[0] - cx) <= 1 && Math.abs(k[1] - cz) <= 1) return "Moc blízko cizí rezidence."; } return null;
    }
    void castleAdd(UUID seat, String name, int cx, int cz) { Plot c = plots.get(seat); if (c == null) { c = new Plot(); c.owner = seat; c.ownerName = c.name = name; c.biome = "HRAD"; c.cx = cx; c.cz = cz; plots.put(seat, c); } else c.extra.add(key(cx, cz)); save(); }
    /** odebere chunk, jen když hrad zůstane v jednom kuse; false = rozpadl by se */
    boolean castleCut(UUID seat, int cx, int cz) {
        Plot c = plots.get(seat); if (c == null || !c.has(cx, cz)) return false; if (c.extra.isEmpty()) { plots.remove(seat); save(); return true; } Set<Long> left = new LinkedHashSet<>(); for (int[] k : c.chunks()) if (k[0] != cx || k[1] != cz) left.add(key(k[0], k[1]));
        Deque<Long> q = new ArrayDeque<>(); Set<Long> seen = new HashSet<>(); long first = left.iterator().next(); q.add(first); seen.add(first); while (!q.isEmpty()) { long k = q.poll(); int x = (int) (k >> 32), z = (int) k; for (long n : new long[]{key(x + 1, z), key(x - 1, z), key(x, z + 1), key(x, z - 1)}) if (left.contains(n) && seen.add(n)) q.add(n); } if (seen.size() != left.size()) return false;
        if (c.cx == cx && c.cz == cz) { c.cx = (int) (first >> 32); c.cz = (int) first; } left.remove(key(c.cx, c.cz)); c.extra.clear(); c.extra.addAll(left); save(); return true;
    }
    void castleName(UUID seat, String name) { Plot c = plots.get(seat); if (c != null) { c.ownerName = c.name = name; save(); } }
    void castleEnd(UUID seat) { if (plots.remove(seat) != null) save(); }
    void light(Player p, int cx, int cz) { showChunk(p, cx, cz); }
    /** rezidence, do které patří poloha (jen svět survivalu) */
    boolean isPlot(int cx, int cz) { return taken(plots.values(), cx, cz); }
    Plot plotAt(Location l) {
        if (l == null || l.getWorld() == null || !SvSurvival.SURV.equals(l.getWorld().getName())) return null;
        int cx = l.getBlockX() >> 4, cz = l.getBlockZ() >> 4;
        for (Plot p : plots.values()) if (p.has(cx, cz)) return p;
        return null;
    }
    boolean denied(Player p, Location l) {
        var rs = SquareStar.getPlugin(SquareStar.class).redstone; if (rs != null && l.getWorld() == rs.world) return !rs.mayEdit(p, l.getBlock());
        Plot pl = plotAt(l);
        return pl != null && !pl.allowed(p.getUniqueId());
    }
    public Location home(Player p) {
        Plot pt = plots.get(p.getUniqueId()); World w = sv.world(SvSurvival.SURV);
        if (pt == null || w == null) return null;
        return homeOf(w, pt);
    }
    private Location homeOf(World w, Plot pt) {
        int x = pt.cx * 16 + 8, z = pt.cz * 16 + 8;
        int y = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1;
        return new Location(w, x + 0.5, y, z + 0.5, 0, 0);
    }
    private static boolean taken(Collection<Plot> all, int cx, int cz) { for (Plot p : all) if (p.has(cx, cz)) return true; return false; }

    // ---------------- mapa světa ----------------
    /** 3D ostrůvky biomů: {materiál, x, y, z, šířka, výška, hloubka} */
    private static final Map<Sel, Object[][]> ISLETS = Map.ofEntries(
        Map.entry(Sel.TUNDRA, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.DIRT, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.SNOW_BLOCK, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.SPRUCE_LOG, -0.90f, 1.10f, -0.60f, 0.60f, 1.00f, 0.60f}, {Material.SPRUCE_LEAVES, -1.90f, 1.80f, -1.60f, 2.60f, 0.80f, 2.60f}, {Material.SPRUCE_LEAVES, -1.50f, 2.60f, -1.20f, 1.80f, 0.80f, 1.80f}, {Material.SPRUCE_LEAVES, -1.10f, 3.40f, -0.80f, 1.00f, 0.70f, 1.00f}, {Material.SNOW_BLOCK, -0.90f, 4.10f, -0.60f, 0.60f, 0.30f, 0.60f}, {Material.PACKED_ICE, 1.00f, 1.10f, 0.60f, 1.00f, 0.90f, 1.00f}, {Material.SNOW_BLOCK, 0.90f, 1.10f, -1.80f, 0.70f, 0.40f, 0.70f}}),
        Map.entry(Sel.MOUNTAINS, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.STONE, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.STONE, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.STONE, -2.20f, 1.10f, -2.00f, 3.80f, 1.20f, 3.60f}, {Material.ANDESITE, -1.70f, 2.30f, -1.50f, 2.80f, 1.10f, 2.60f}, {Material.STONE, -1.20f, 3.40f, -1.00f, 1.80f, 1.00f, 1.60f}, {Material.SNOW_BLOCK, -0.80f, 4.40f, -0.60f, 1.00f, 0.50f, 0.90f}, {Material.GRASS_BLOCK, 1.60f, 1.10f, -2.60f, 1.00f, 0.30f, 5.20f}}),
        Map.entry(Sel.FOREST, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.DIRT, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.GRASS_BLOCK, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.OAK_LOG, -1.30f, 1.10f, -1.10f, 0.60f, 1.60f, 0.60f}, {Material.OAK_LEAVES, -2.30f, 2.40f, -2.10f, 2.60f, 1.00f, 2.60f}, {Material.OAK_LEAVES, -1.85f, 3.40f, -1.65f, 1.69f, 0.70f, 1.69f}, {Material.BIRCH_LOG, 0.90f, 1.10f, 0.80f, 0.60f, 1.20f, 0.60f}, {Material.BIRCH_LEAVES, 0.30f, 2.00f, 0.20f, 1.80f, 1.00f, 1.80f}, {Material.BIRCH_LEAVES, 0.61f, 3.00f, 0.52f, 1.17f, 0.70f, 1.17f}, {Material.OAK_LEAVES, 1.30f, 1.10f, -2.00f, 0.80f, 0.50f, 0.80f}, {Material.RED_MUSHROOM_BLOCK, -1.90f, 1.10f, 1.50f, 0.50f, 0.50f, 0.50f}}),
        Map.entry(Sel.JUNGLE, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.DIRT, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.MOSS_BLOCK, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.JUNGLE_LOG, -0.60f, 1.10f, -0.60f, 0.60f, 2.40f, 0.60f}, {Material.JUNGLE_LEAVES, -2.00f, 3.20f, -2.00f, 3.40f, 1.00f, 3.40f}, {Material.JUNGLE_LEAVES, -1.41f, 4.20f, -1.41f, 2.21f, 0.70f, 2.21f}, {Material.MELON, 1.30f, 1.10f, 1.20f, 0.80f, 0.80f, 0.80f}, {Material.BAMBOO_BLOCK, -2.10f, 1.10f, 1.60f, 0.30f, 2.00f, 0.30f}, {Material.BAMBOO_BLOCK, -1.60f, 1.10f, 2.00f, 0.30f, 1.50f, 0.30f}, {Material.JUNGLE_LEAVES, 1.20f, 1.10f, -2.10f, 0.90f, 0.60f, 0.90f}}),
        Map.entry(Sel.SAVANNA, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.COARSE_DIRT, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.GRASS_BLOCK, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.ACACIA_LOG, -0.50f, 1.10f, -0.30f, 0.50f, 1.40f, 0.50f}, {Material.ACACIA_LOG, -0.10f, 2.30f, -0.30f, 0.50f, 0.70f, 0.50f}, {Material.ACACIA_LEAVES, -1.90f, 2.90f, -1.60f, 3.80f, 0.60f, 3.00f}, {Material.ACACIA_LEAVES, -1.20f, 3.50f, -1.00f, 2.40f, 0.40f, 1.80f}, {Material.HAY_BLOCK, 1.30f, 1.10f, 1.30f, 0.80f, 0.60f, 0.80f}, {Material.TERRACOTTA, -2.10f, 1.10f, 1.40f, 0.90f, 0.50f, 0.90f}}),
        Map.entry(Sel.DESERT, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.SANDSTONE, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.SAND, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.CACTUS, -1.90f, 1.10f, 1.10f, 0.60f, 1.80f, 0.60f}, {Material.CACTUS, 1.50f, 1.10f, 1.40f, 0.50f, 1.20f, 0.50f}, {Material.CUT_SANDSTONE, -1.10f, 1.10f, -2.10f, 2.80f, 0.80f, 2.60f}, {Material.CUT_SANDSTONE, -0.60f, 1.90f, -1.60f, 1.80f, 0.80f, 1.60f}, {Material.CUT_SANDSTONE, -0.20f, 2.70f, -1.20f, 1.00f, 0.60f, 0.80f}, {Material.GOLD_BLOCK, 0.00f, 3.30f, -1.00f, 0.60f, 0.30f, 0.40f}}),
        Map.entry(Sel.SWAMP, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.DIRT, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.MUD, -2.60f, 0.00f, -2.60f, 5.20f, 0.70f, 5.20f}, {Material.MUD, -2.60f, 0.70f, -2.60f, 5.20f, 0.40f, 5.20f}, {Material.GREEN_STAINED_GLASS, 0.00f, 0.75f, -2.60f, 2.60f, 0.40f, 5.20f}, {Material.MANGROVE_LOG, -1.60f, 1.10f, -1.10f, 0.60f, 1.50f, 0.60f}, {Material.MANGROVE_LEAVES, -2.50f, 2.30f, -2.00f, 2.40f, 1.00f, 2.40f}, {Material.MANGROVE_LEAVES, -2.08f, 3.30f, -1.58f, 1.56f, 0.70f, 1.56f}, {Material.MOSS_BLOCK, 0.60f, 1.12f, 0.90f, 0.80f, 0.05f, 0.80f}, {Material.MOSS_BLOCK, 1.50f, 1.12f, -1.00f, 0.60f, 0.05f, 0.60f}}),
        Map.entry(Sel.COAST, new Object[][]{{Material.STONE, -1.30f, -1.60f, -1.30f, 2.60f, 0.80f, 2.60f}, {Material.SANDSTONE, -2.00f, -0.80f, -2.00f, 4.00f, 0.80f, 4.00f}, {Material.SAND, -2.60f, 0.00f, -2.60f, 5.20f, 1.10f, 5.20f}, {Material.LIGHT_BLUE_STAINED_GLASS, 0.40f, 0.50f, -2.60f, 2.20f, 0.70f, 5.20f}, {Material.JUNGLE_LOG, -1.70f, 1.10f, -1.00f, 0.40f, 2.20f, 0.40f}, {Material.JUNGLE_LEAVES, -2.60f, 3.20f, -1.10f, 2.20f, 0.35f, 0.60f}, {Material.JUNGLE_LEAVES, -1.80f, 3.20f, -2.00f, 0.60f, 0.35f, 2.20f}, {Material.JUNGLE_LEAVES, -1.80f, 3.20f, -0.60f, 0.60f, 0.35f, 1.60f}, {Material.OAK_PLANKS, 0.20f, 1.10f, 0.30f, 1.40f, 0.25f, 1.60f}}));
    public void openMap(Player p) {
        boolean en = Lang.en(p);
        if (pl.holoMenu != null) {   // 3D výběr místo inventáře (Bedrock dostane původní menu)
            Plot mine0 = plots.get(p.getUniqueId());
            var tiles = new java.util.ArrayList<cz.adrrex.squarestar.HoloMenu.Tile>(); var acts = new java.util.ArrayList<java.util.function.Consumer<Player>>();
            var mods = new java.util.HashMap<Integer, Object[][]>();
            if (mine0 == null) for (Sel s : Sel.values()) { long cnt = plots.values().stream().filter(x -> x.biome.equals(s.name())).count();
                mods.put(tiles.size(), ISLETS.get(s));
                tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(s.icon, s.cs + "\n&7" + cnt + " rezidencí", s.en + "\n&7" + cnt + " residences", ""));
                acts.add(pp -> { if (plots.get(pp.getUniqueId()) != null) { roomDone(pp); U.msg(pp, t(pp, "&cUž máš rezidenci.", "&cYou already have a residence.")); goHome(pp); return; } pvpChoice(pp, s); }); }
            else {   // má rezidenci: pokračovat, domů (jako ostrůvek jejího biomu), přikoupit
                tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.COMPASS, "Pokračovat\n&7kde jsi skončil", "Continue\n&7where you left off", "")); acts.add(pp -> { roomDone(pp); sv.enterDirect(pp); });
                Sel hs; try { hs = Sel.valueOf(mine0.biome); } catch (Exception ex) { hs = Sel.FOREST; }
                mods.put(tiles.size(), ISLETS.get(hs));
                tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.RED_BED, "Domů\n&7" + (mine0.extra.size() + 1) + " chunků", "Home\n&7" + (mine0.extra.size() + 1) + " chunks", "")); acts.add(pp -> { roomDone(pp); goHome(pp); });
            }
            tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.ARROW, "Zpět", "Back", "")); acts.add(this::leaveRoom);
            if (!cz.adrrex.squarestar.Ranks.bedrock(p)) { whiteRoom(p, () -> pl.holoMenu.openChoices(p, en ? (mine0 == null ? "&6&l🗺 Choose where to live" : "&6&l🌍 Survival") + " &8| &7look and click · Shift = close" : (mine0 == null ? "&6&l🗺 Vyber, kde chceš bydlet" : "&6&l🌍 Survival") + " &8| &7podívej se a klikni · Shift = zavřít", tiles, acts, mods, () -> leaveRoom(p))); return; }
        }
        MapHolder h = new MapHolder();
        Inventory inv = Bukkit.createInventory(h, 54, Component.text(en ? "🗺 World map – choose where to live" : "🗺 Mapa světa – vyber, kde chceš bydlet"));
        h.inv = inv;
        Material[] sea = {Material.BLUE_STAINED_GLASS_PANE, Material.LIGHT_BLUE_STAINED_GLASS_PANE};
        for (int i = 0; i < 54; i++) inv.setItem(i, U.item(sea[(i * 7 + i / 9) % 2], 1, " "));
        for (Sel s : Sel.values()) {   // "kontinenty" kolem ikon
            for (int d : new int[]{-1, 1, -9, 9}) { int sl = s.slot + d; if (sl < 0 || sl > 53 || (d == -1 && s.slot % 9 == 0) || (d == 1 && s.slot % 9 == 8)) continue;
                inv.setItem(sl, U.item(s == Sel.TUNDRA ? Material.WHITE_STAINED_GLASS_PANE : s == Sel.DESERT ? Material.YELLOW_STAINED_GLASS_PANE : s == Sel.MOUNTAINS ? Material.GRAY_STAINED_GLASS_PANE : s == Sel.SWAMP ? Material.GREEN_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE, 1, " ")); }
        }
        Plot mine = plots.get(p.getUniqueId());
        for (Sel s : Sel.values()) {
            long cnt = plots.values().stream().filter(x -> x.biome.equals(s.name())).count();
            inv.setItem(s.slot, U.item(s.icon, 1, "&e&l" + (en ? s.en : s.cs),
                    en ? "&7Your residence will be here" : "&7Tady vznikne tvoje rezidence", en ? "&7(1 chunk, only yours)" : "&7(1 chunk, jen tvoje)", "&8" + cnt + (en ? " residences" : " rezidencí"),
                    mine == null ? (en ? "&aClick to choose" : "&aKlikni pro výběr") : (en ? "&cYou already have a residence" : "&cUž máš rezidenci")));
        }
        inv.setItem(45, U.item(Material.RED_BED, 1, en ? "&a&lMy residence" : "&a&lMoje rezidence", mine == null ? (en ? "&7Choose a biome first" : "&7Nejdřív vyber biom") : (en ? "&7Click to teleport home" : "&7Klikni pro teleport domů")));
        inv.setItem(53, U.item(Material.BARRIER, 1, en ? "&cClose" : "&cZavřít"));
        p.openInventory(inv);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof MapHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); if (e.getClickedInventory() != e.getInventory()) return;
        int s = e.getSlot();
        if (s == 53) { p.closeInventory(); return; }
        if (s == 45) { p.closeInventory(); goHome(p); return; }
        for (Sel sel : Sel.values()) if (sel.slot == s) { p.closeInventory(); claim(p, sel, false); return; }
    }

    // ---------------- bílá místnost pro výběr místa ----------------
    private static final int WR_X = -600, WR_Z = -600;
    private final java.util.Set<Integer> roomBuiltSet = new java.util.HashSet<>(); private final Map<UUID, Integer> roomSlot = new HashMap<>();
    /** každý hráč má vlastní místnost: místnosti jsou vedle sebe po 30 blocích */
    private static int roomX(int slot) { return WR_X - slot * 30; }
    private static boolean inRooms(Location l) { return l.getWorld() == cz.adrrex.squarestar.SquareStar.getPlugin(cz.adrrex.squarestar.SquareStar.class).mars && Math.abs(l.getZ() - WR_Z) < 12 && l.getX() < WR_X + 12 && l.getX() > WR_X - 30 * 64 - 12; }
    private void freeSlot(Player p) { roomSlot.remove(p.getUniqueId()); }
    private final Map<UUID, Location> roomBack = new HashMap<>(); private final Map<UUID, GameMode> roomMode = new HashMap<>();
    /** čistá bílá místnost (jako výběr světa): hráč stojí uprostřed, ostrůvky biomů se vznášejí před ním */
    private void whiteRoom(Player p, Runnable then) {
        World w = pl.mars; int Y = cz.adrrex.squarestar.Lobby.Y + 60;
        Integer slot0 = roomSlot.get(p.getUniqueId());
        if (slot0 == null) { int sl = 0; while (roomSlot.containsValue(sl)) sl++; slot0 = sl; roomSlot.put(p.getUniqueId(), sl); }
        final int RX = roomX(slot0);
        if (roomBuiltSet.add(slot0)) {
            for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) for (int y = 0; y <= 9; y++) {
                boolean shell = Math.abs(x) == 9 || Math.abs(z) == 9 || y == 0 || y == 9;
                var b = w.getBlockAt(RX + x, Y + y, WR_Z + z);
                if (shell) b.setType(y == 0 ? Material.WHITE_CONCRETE : y == 9 && Math.abs(x) % 4 == 2 && Math.abs(z) % 4 == 2 ? Material.PEARLESCENT_FROGLIGHT : Material.WHITE_CONCRETE, false);
                else { b.setType(Material.AIR, false); if (y == 4 && Math.abs(x) % 4 == 0 && Math.abs(z) % 4 == 0) { b.setType(Material.LIGHT, false); } } } }   // neviditelná světla: místnost je bílá bez stínů
        if (!roomBack.containsKey(p.getUniqueId())) { roomBack.put(p.getUniqueId(), p.getLocation()); roomMode.put(p.getUniqueId(), p.getGameMode()); }
        p.setGameMode(GameMode.ADVENTURE);
        Location c = new Location(w, RX + 0.5, Y + 1, WR_Z + 5.5, 180f, 0f);   // čelem k ostrůvkům (na sever)
        p.teleportAsync(c).thenRun(() -> Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) then.run(); }, 3));
        p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 1.6f);
    }
    /** v bílé místnosti se stojí na místě (hlavou se otáčet jde) */
    @EventHandler(priority = EventPriority.HIGHEST) public void roomFreeze(PlayerMoveEvent e) {
        if (cz.adrrex.squarestar.HoloMenu.DEBUG) pl.getLogger().info("freeze " + e.getPlayer().getName() + " in=" + roomBack.containsKey(e.getPlayer().getUniqueId()) + " " + e.getTo());
        if (!roomBack.containsKey(e.getPlayer().getUniqueId()) || e.getTo() == null) return;
        if (!inRooms(e.getFrom())) { roomExit(e.getPlayer()); return; }   // odešel jinam (třeba /hub): už ho nedržet
        Location f = e.getFrom(), t = e.getTo();
        if (f.getX() != t.getX() || f.getY() != t.getY() || f.getZ() != t.getZ()) { Location k = f.clone(); k.setYaw(t.getYaw()); k.setPitch(t.getPitch()); e.setTo(k); }
    }
    /** kdo se odpojil v bílé místnosti, po připojení stojí na spawnu lobby (ne zamčený v místnosti) */
    /** opustil místnost jinak než volbou (/hub, /lobby…): zrušit zámek i 3D menu */
    private void roomExit(Player p) {
        roomBack.remove(p.getUniqueId()); roomMode.remove(p.getUniqueId()); freeSlot(p);
        if (pl.holoMenu != null) try { pl.holoMenu.close(p); } catch (Exception ignored) { }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void roomTp(org.bukkit.event.player.PlayerTeleportEvent e) {
        if (roomBack.containsKey(e.getPlayer().getUniqueId()) && !inRooms(e.getTo()) && inRooms(e.getFrom())) Bukkit.getScheduler().runTask(pl, () -> { if (!inRooms(e.getPlayer().getLocation())) roomExit(e.getPlayer()); });
    }
    @EventHandler public void roomQuit(org.bukkit.event.player.PlayerQuitEvent e) { freeSlot(e.getPlayer()); roomBack.remove(e.getPlayer().getUniqueId()); GameMode gm = roomMode.remove(e.getPlayer().getUniqueId()); if (gm != null) e.getPlayer().setGameMode(gm); }
    @EventHandler public void roomJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        Player p = e.getPlayer(); Location l = p.getLocation();
        if (inRooms(l))
            Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) { p.teleport(pl.mars.getSpawnLocation().add(0.5, 0, 0.5)); } }, 5);
    }
    /** zavřel výběr bez volby: zpátky, kde byl */
    private void leaveRoom(Player p) {
        Location back = roomBack.remove(p.getUniqueId()); GameMode gm = roomMode.remove(p.getUniqueId()); freeSlot(p);
        if (back == null || !p.isOnline()) return;
        if (gm != null) p.setGameMode(gm);
        if (inRooms(p.getLocation())) p.teleportAsync(back);
    }
    /** vybral: jen vrátí herní režim (teleport zařídí volba) */
    private void roomDone(Player p) { roomBack.remove(p.getUniqueId()); freeSlot(p); GameMode gm = roomMode.remove(p.getUniqueId()); if (gm != null && p.getGameMode() == GameMode.ADVENTURE && p.getWorld() == pl.mars) p.setGameMode(gm); }

    // ---------------- vznik rezidence ----------------
    public void goHome(Player p) {
        Plot pt = plots.get(p.getUniqueId());
        if (pt == null) { openMap(p); return; }
        World w = sv.world(SvSurvival.SURV); if (w == null) { U.msg(p, t(p, "&cSurvival se nepodařilo načíst.", "&cCould not load survival.")); return; }
        Location to = homeOf(w, pt);
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 80, 0, false, false, false));
        p.teleportAsync(to);
        p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1);
    }
    // ---------------- výběr místa: hráč se vznáší nad biomem a sám zvolí chunk ----------------
    private final Map<UUID, Sel> picking = new HashMap<>();
    public boolean isPicking(Player p) { return picking.containsKey(p.getUniqueId()) || HradVyber.is(p); }
    private BukkitTaskHolder tick;
    private static final class BukkitTaskHolder { org.bukkit.scheduler.BukkitTask t; }
    /** Rychlé spirálové hledání biomu bez generování chunků (locateNearestBiome v amplified blokuje server). */
    private int[] findBiome(World w, Sel sel, boolean pvp) {
        int ox = pvp ? -1200 : 1200, oz = (sel.ordinal() - 4) * 500, step = 48, max = 6000;
        for (int r = 0; r <= max; r += step) for (int a = -r; a <= r; a += step) for (int side = 0; side < 4; side++) {
            int x = side == 0 ? ox - r : side == 1 ? ox + r : ox + a, z = side == 2 ? oz - r : side == 3 ? oz + r : oz + a;
            double lim = w.getWorldBorder().getSize() / 2 - 200;   // ne za hranici světa (tam hranice zraňuje)
            if (Math.abs(x) > lim || Math.abs(z) > lim) continue;
            if (pvpZone(x - 64) == pvp && pvpZone(x + 64) == pvp && sel.has(w.getComputedBiome(x, biomeY(sel), z)) && wholeArea(w, sel, x >> 4, z >> 4)) return new int[]{x, z};
            if (r == 0) break;
        }
        return null;
    }
    /** najde (a uloží) výchozí místa všech biomů v obou zónách – kvůli předgenerování */
    public List<int[]> prepareBases(World w) {
        List<int[]> out = new ArrayList<>();
        for (Sel sel : Sel.values()) for (boolean pvp : new boolean[]{false, true}) { String k = sel.name() + (pvp ? "_pvp" : "_safe"); int[] b = base.get(k);
            if (b == null) { int[] f = findBiome(w, sel, pvp); if (f != null) { b = new int[]{f[0] >> 4, f[1] >> 4}; base.put(k, b); } }
            if (b != null) out.add(b); }
        save(); return out;
    }
    private final Map<UUID, Boolean> pickPvp = new HashMap<>();
    private void claim(Player p, Sel sel, boolean pvp) {
        if (plots.containsKey(p.getUniqueId())) { goHome(p); return; }
        World w = sv.world(SvSurvival.SURV); if (w == null) { U.msg(p, t(p, "&cSurvival se nepodařilo načíst.", "&cCould not load survival.")); return; }
        U.msg(p, t(p, "&7Hledám biom &f" + sel.cs + "&7… (chvilku to trvá)", "&7Looking for &f" + sel.en + "&7… (takes a moment)"));
        String bk = sel.name() + (pvp ? "_pvp" : "_safe"); int[] b = base.get(bk);
        if (b != null && (Math.abs(b[0] * 16) > w.getWorldBorder().getSize() / 2 - 200 || Math.abs(b[1] * 16) > w.getWorldBorder().getSize() / 2 - 200)) b = null;   // staré místo za hranicí světa
        if (b == null) {
            long t0 = System.nanoTime(); int[] f = findBiome(w, sel, pvp); pl.getLogger().info("locate " + sel.name() + " " + ((System.nanoTime() - t0) / 1000000) + "ms -> " + (f == null ? "null" : f[0] + "," + f[1]));
            if (f == null) { U.msg(p, t(p, "&cTenhle biom se nepodařilo najít. Zkus jiný.", "&cCould not find this biome. Try another one.")); return; }
            b = new int[]{f[0] >> 4, f[1] >> 4}; base.put(bk, b); save();
        }
        int bx = b[0] * 16 + 8, bz = b[1] * 16 + 8;
        picking.put(p.getUniqueId(), sel); pickPvp.put(p.getUniqueId(), pvp);
        pl.getLogger().info("claim chunk load " + (bx >> 4) + "," + (bz >> 4)); w.getChunkAtAsync(bx >> 4, bz >> 4).whenComplete((c, ex) -> Bukkit.getScheduler().runTask(pl, () -> { pl.getLogger().info("claim chunk ready " + (ex == null) + " " + ex);
            int y = w.getHighestBlockAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 25;
            p.teleportAsync(new Location(w, bx + 0.5, y, bz + 0.5, 0, 25)).whenComplete((ok, e2) -> pl.getLogger().info("claim tp " + ok + " " + e2)).thenRun(() -> Bukkit.getScheduler().runTaskLater(pl, () -> pickMode(p), 15)); }));
    }
    /** po biomu: bydlet v PvP zóně, nebo v klidné zóně bez PvP */
    private void pvpChoice(Player p, Sel s) {
        var tiles = new java.util.ArrayList<cz.adrrex.squarestar.HoloMenu.Tile>(); var acts = new java.util.ArrayList<java.util.function.Consumer<Player>>();
        tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.SHIELD, "&aKlidná zóna\n&7bez PvP", "&aPeaceful zone\n&7no PvP", "")); acts.add(pp -> { roomDone(pp); claim(pp, s, false); });
        tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.DIAMOND_SWORD, "&cPvP zóna\n&7hráči se mohou bít", "&cPvP zone\n&7players can fight", "")); acts.add(pp -> { roomDone(pp); claim(pp, s, true); });
        tiles.add(new cz.adrrex.squarestar.HoloMenu.Tile(Material.ARROW, "Zpět", "Back", "")); acts.add(pp -> openMap(pp));
        if (!pl.holoMenu.openChoices(p, Lang.en(p) ? "&6&l⚔ " + s.en + " &8| &7PvP or peace?" : "&6&l⚔ " + s.cs + " &8| &7Chceš PvP, nebo klid?", tiles, acts, new java.util.HashMap<>(), () -> leaveRoom(p))) { roomDone(p); claim(p, s, false); }
    }
    /** PvP zóna = západní polovina survivalu (x < 0), klidná zóna = východní (x >= 0) */
    public static boolean pvpZone(double x) { return x < 0; }
    /** PvP pátek: v pátek 16:00–23:00 (český čas) se bojuje v celém survivalu, bezpečno je jen v rezidencích; den a hodiny jdou změnit v config.yml */
    private static final java.time.ZoneId PRAHA = java.time.ZoneId.of("Europe/Prague"); private static boolean pvpDay; private int pvpSaid = -1;
    static boolean pvpDay() { return pvpDay; }
    private static boolean pvpAll(double x) { return pvpZone(x) || pvpDay; }
    private void pvpTick() {
        var c = pl.getConfig(); var n = java.time.ZonedDateTime.now(PRAHA); boolean day = c.getBoolean("pvp-patek.zapnuto", true) && n.getDayOfWeek().name().equalsIgnoreCase(c.getString("pvp-patek.den", "FRIDAY")); int from = c.getInt("pvp-patek.od", 16) * 60, to = c.getInt("pvp-patek.do", 23) * 60, m = n.getHour() * 60 + n.getMinute(); boolean on = day && m >= from && m < to;
        if (day && m != pvpSaid && (from - m == 30 || from - m == 10 || from - m == 1 || to - m == 10)) { pvpSaid = m; for (Player p : Bukkit.getOnlinePlayers()) if (SvSurvival.is(p.getWorld())) { boolean start = m < from; int k = start ? from - m : to - m; U.msg(p, t(p, start ? "&c⚔ Za &f" + k + " min &czačíná &lPvP pátek&c! Bojovat se bude v celém survivalu. Bezpečno je jen v rezidenci." : "&a🛡 PvP pátek končí za &f" + k + " min&a.", start ? "&c⚔ &lPvP Friday &cstarts in &f" + k + " min&c! The whole survival becomes PvP. Only residences are safe." : "&a🛡 PvP Friday ends in &f" + k + " min&a.")); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1); } }
        if (on == pvpDay) return; pvpDay = on; for (Player p : Bukkit.getOnlinePlayers()) if (SvSurvival.is(p.getWorld())) { if (on) { U.title(p, t(p, "&c&l⚔ PvP pátek", "&c&l⚔ PvP Friday"), t(p, "&7Do " + to / 60 + ":00 se bojuje všude", "&7Fighting everywhere until " + to / 60 + ":00")); p.playSound(p, Sound.EVENT_RAID_HORN, 8, 1); } else { U.title(p, t(p, "&a&l🛡 Klid", "&a&l🛡 Peace"), t(p, "&7PvP pátek skončil", "&7PvP Friday is over")); p.playSound(p, Sound.BLOCK_BEACON_DEACTIVATE, 1, 1); } }
    }
    private static int biomeY(Sel sel) { return sel == Sel.MOUNTAINS ? 110 : 66; }
    /** celé okolí 3 chunky kolem musí být stejný biom (7×7 chunků) */
    private static boolean wholeArea(World w, Sel sel, int cx, int cz) {
        int y = biomeY(sel);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (!sel.has(w.getComputedBiome((cx + dx) * 16 + 8, y, (cz + dz) * 16 + 8))) return false;
        return true;
    }
    private ItemStack pickItem(Player p, boolean ok) {
        return U.tag(ok ? U.item(Material.EMERALD, 1, t(p, "&a&l✔ Rezidence TADY", "&a&l✔ Residence HERE"), t(p, "&7Pravý klik: postaví se na chunku pod tebou", "&7Right-click: built on the chunk below you"))
                        : U.item(Material.BARRIER, 1, t(p, "&c&l✖ Zrušit", "&c&l✖ Cancel"), t(p, "&7Zpět do lobby", "&7Back to the lobby")), "ss_life", ok ? "pick_ok" : "pick_no");
    }
    private void pickMode(Player p) {
        if (!p.isOnline() || !picking.containsKey(p.getUniqueId())) return;
        p.setAllowFlight(true); p.setFlying(true); p.setInvulnerable(true);
        p.getInventory().setItem(3, pickItem(p, true)); p.getInventory().setItem(5, pickItem(p, false)); p.getInventory().setHeldItemSlot(3);
        U.title(p, "&a&l🏡 " + t(p, "VYBER SI MÍSTO", "PICK YOUR SPOT"), t(p, "&7Leť a klikni smaragdem tam, kde chceš bydlet", "&7Fly and click the emerald where you want to live"));
        if (tick == null) { tick = new BukkitTaskHolder(); tick.t = Bukkit.getScheduler().runTaskTimer(pl, this::pickTick, 5, 5); }
    }
    private void pickEnd(Player p) {
        picking.remove(p.getUniqueId()); pickPvp.remove(p.getUniqueId());
        for (int i = 0; i < p.getInventory().getSize(); i++) { var it = p.getInventory().getItem(i); if (it != null && U.tagOf(it, "ss_life") != null) p.getInventory().setItem(i, null); }
        p.setFlying(false); p.setAllowFlight(false); p.setInvulnerable(false);
    }
    /** důvod, proč tu rezidence nejde (null = jde) */
    private String badSpot(Player p, Sel sel, int cx, int cz) {
        World w = p.getWorld();
        if (!freeChunk(cx, cz)) return t(p, "Je tu jiná rezidence (nech 1 chunk mezeru).", "Another residence is too close (keep a 1 chunk gap).");
        w.getChunkAt(cx, cz);
        Block mid = w.getHighestBlockAt(cx * 16 + 8, cz * 16 + 8, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        Boolean pz = pickPvp.get(p.getUniqueId());
        if (pz != null && pvpZone(cx * 16 + 8) != pz) return pz ? t(p, "Tady už je klidná zóna – leť na západ.", "This is the peaceful zone – fly west.") : t(p, "Tady je PvP zóna – leť na východ.", "This is the PvP zone – fly east.");
        return null;
    }
    private boolean freeChunk(int cx, int cz) {
        for (Plot o : plots.values()) for (int[] c : o.chunks()) if (Math.abs(c[0] - cx) <= 1 && Math.abs(c[1] - cz) <= 1) return false;   // mezi rezidencemi zůstane volný chunk
        return true;
    }
    private void pickTick() {
        if (picking.isEmpty() && tick != null) { tick.t.cancel(); tick = null; return; }
        for (UUID u : new ArrayList<>(picking.keySet())) { Player p = Bukkit.getPlayer(u);
            if (p == null || !SvSurvival.SURV.equals(p.getWorld().getName())) { if (p != null && !SvSurvival.is(p.getWorld())) pickEnd(p); else if (p == null) picking.remove(u); continue; }
            if (!p.getAllowFlight()) { p.setAllowFlight(true); p.setFlying(true); }   // během výběru se pořád létá
            p.setInvulnerable(true);
            int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4; World w = p.getWorld();
            String bad = badSpot(p, picking.get(u), cx, cz); boolean ok = bad == null;
            Particle.DustOptions dust = new Particle.DustOptions(ok ? Color.LIME : Color.RED, 2f);
            for (int[] e : new int[][]{{0, 0}, {16, 0}, {0, 16}, {16, 16}}) {   // čtyři sloupy v rozích chunku místo čtverce
                int x = cx * 16 + e[0], z = cz * 16 + e[1]; int y = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1;
                for (int k = 0; k < 14; k += 2) p.spawnParticle(ok ? Particle.END_ROD : Particle.DUST, x, y + k, z, 1, 0, 0, 0, 0, ok ? null : dust); }
            U.bar(p, (ok ? "&a🏡 " + t(p, "Volný chunk – klikni smaragdem", "Free chunk – click the emerald") : "&c⛔ " + bad) + " &8| &7" + biomeName(p, p.getLocation())); }
    }
    @EventHandler public void pickClick(org.bukkit.event.player.PlayerInteractEvent e) {
        Player p = e.getPlayer(); var it = e.getItem(); if (it == null) return; String tg = U.tagOf(it, "ss_life"); if (tg == null || !picking.containsKey(p.getUniqueId())) return;
        e.setCancelled(true); if (e.getAction() == org.bukkit.event.block.Action.PHYSICAL) return;
        if (tg.equals("pick_no")) { pickEnd(p); p.performCommand("lobby"); return; }
        int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4; World w = p.getWorld();
        String bad = badSpot(p, picking.get(p.getUniqueId()), cx, cz);
        if (bad != null) { U.msg(p, "&c" + bad); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 1, 1); return; }
        Sel sel = picking.get(p.getUniqueId()); pickEnd(p); create(p, sel, cx, cz);
    }
    @EventHandler public void pickDrop(org.bukkit.event.player.PlayerDropItemEvent e) { if (U.tagOf(e.getItemDrop().getItemStack(), "ss_life") != null) e.setCancelled(true); }
    @EventHandler public void pickInv(InventoryClickEvent e) { var it = e.getCurrentItem(); if (it != null && U.tagOf(it, "ss_life") != null && !(e.getInventory().getHolder() instanceof MapHolder)) e.setCancelled(true); }
    private void create(Player p, Sel sel, int cx, int cz) {
        World w = sv.world(SvSurvival.SURV);
        Plot pt = new Plot(); pt.owner = p.getUniqueId(); pt.ownerName = p.getName(); pt.name = p.getName(); pt.biome = sel.name(); pt.cx = cx; pt.cz = cz;
        plots.put(pt.owner, pt); save();
        buildPlot(w, pt);
        U.msg(p, t(p, "&a✔ Tvoje rezidence je hotová! &7Biom: &f" + sel.cs + "&7. Je tvoje a nikdo ji nezničí.", "&a✔ Your residence is ready! &7Biome: &f" + sel.en + "&7. It is yours and nobody can destroy it."));
        U.msg(p, t(p, "&7Kamarádi: &e/rez add <hráč> &7| zákaz: &e/rez ban <hráč> &7| teleport k hráči: &e/tpsurvive <hráč>", "&7Friends: &e/rez add <player> &7| ban: &e/rez ban <player> &7| teleport to a player: &e/tpsurvive <player>"));
        p.getPersistentDataContainer().remove(U.key("sv_loc"));
        goHome(p);
    }
    /** ohrazení chunku (zeď + rohové sloupy se svítilnou) a cedule */
    private void buildPlot(World w, Plot pt) {
        int x0 = pt.cx * 16, z0 = pt.cz * 16;
        Location h = homeOf(w, pt); Block sb = w.getBlockAt(h.getBlockX() + 2, h.getBlockY(), h.getBlockZ());
        sb.setType(Material.OAK_SIGN);
        if (sb.getState() instanceof Sign s) { var f = s.getSide(Side.FRONT);
            f.line(0, Component.text("Rezidence")); f.line(1, Component.text(pt.ownerName)); f.line(2, Component.text(selName(null, pt.biome))); s.update(); }
    }

    // ---------------- ochrana ----------------
    /** admini (op) obcházejí ochranu jen po zapnutí /ss bypass – jinak platí pravidla i pro ně */
    public static final java.util.Set<java.util.UUID> BYPASS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static boolean bypass(Player p) { return p.isOp() && BYPASS.contains(p.getUniqueId()); }
    private boolean block(Player p, Location l) {
        if (bypass(p) || !SvSurvival.SURV.equals(l.getWorld().getName())) return false;
        if (denied(p, l)) { U.bar(p, t(p, "&c🏡 Tohle je cizí rezidence.", "&c🏡 This is someone else's residence.")); return true; }
        return false;
    }
    /** v cizí rezidenci nejde otevírat truhly, dveře, tlačítka, páky, šlapat po deskách a polích… (jen majitel a přidaní) */
    @EventHandler(priority = EventPriority.LOW) public void use(org.bukkit.event.player.PlayerInteractEvent e) {
        Block b = e.getClickedBlock(); if (b == null) return;
        boolean act = e.getAction() == org.bukkit.event.block.Action.PHYSICAL || e.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && (b.getType().isInteractable() || b.getState() instanceof org.bukkit.block.Container);
        if (act && block(e.getPlayer(), b.getLocation())) { e.setCancelled(true); e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY); }
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void stand(org.bukkit.event.player.PlayerArmorStandManipulateEvent e) { if (block(e.getPlayer(), e.getRightClicked().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void hurtPet(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player || e.getEntity() instanceof org.bukkit.entity.Enemy) return;
        Player a = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player y ? y : null;
        if (a != null && block(a, e.getEntity().getLocation())) e.setCancelled(true);   // zvířata, rámečky, stojany v cizí rezidenci
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void brk(BlockBreakEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void place(BlockPlaceEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucket(PlayerBucketEmptyEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucketF(PlayerBucketFillEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void entity(PlayerInteractEntityEvent e) { if (block(e.getPlayer(), e.getRightClicked().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void hanging(HangingBreakByEntityEvent e) { if (e.getRemover() instanceof Player p && block(p, e.getEntity().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void ignite(BlockIgniteEvent e) { if (plotAt(e.getBlock().getLocation()) != null && (e.getPlayer() == null || denied(e.getPlayer(), e.getBlock().getLocation()))) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void burn(BlockBurnEvent e) { if (plotAt(e.getBlock().getLocation()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> plotAt(b.getLocation()) != null); }
    /** jakékoli otevření cizí truhly v rezidenci (i přes klávesy, módy, minecarty) */
    @EventHandler(priority = EventPriority.LOW) public void openInv(org.bukkit.event.inventory.InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        Location l = e.getInventory().getLocation(); if (l == null) return;
        if (block(p, l)) e.setCancelled(true);
    }
    /** násypky/minecarty nesmí tahat věci z rezidence ven */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void hopper(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        Location a = e.getSource().getLocation(), b = e.getDestination().getLocation(); if (a == null) return;
        Plot pa = plotAt(a); if (pa == null) return;
        if (b == null || plotAt(b) != pa) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void pistonE(org.bukkit.event.block.BlockPistonExtendEvent e) { if (pistonCross(e.getBlock(), e.getBlocks(), e.getDirection())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void pistonR(org.bukkit.event.block.BlockPistonRetractEvent e) { if (pistonCross(e.getBlock(), e.getBlocks(), e.getDirection())) e.setCancelled(true); }
    private boolean pistonCross(Block piston, java.util.List<Block> moved, org.bukkit.block.BlockFace f) {
        Plot home = plotAt(piston.getLocation());
        for (Block b : moved) { if (plotAt(b.getLocation()) != home || plotAt(b.getRelative(f).getLocation()) != home) return true; }
        return plotAt(piston.getRelative(f).getLocation()) != home;
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void mobGrief(org.bukkit.event.entity.EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof Player) && plotAt(e.getBlock().getLocation()) != null && !(e.getEntity() instanceof org.bukkit.entity.FallingBlock)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boomB(BlockExplodeEvent e) { e.blockList().removeIf(b -> plotAt(b.getLocation()) != null); }
    /** v rezidenci a na trhu se hráči nebijí */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void pvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        Player a = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player y ? y : null;
        if (a == null) return;
        if (plotAt(v.getLocation()) != null || plotAt(a.getLocation()) != null) e.setCancelled(true);
        else if (SvSurvival.SURV.equals(v.getWorld().getName()) && SvZones.town(v.getLocation()) && SvZones.town(a.getLocation())) return;   // u kašny ve městě se bojovat smí
        else if (SvSurvival.SURV.equals(v.getWorld().getName()) && (!pvpAll(v.getLocation().getX()) || !pvpAll(a.getLocation().getX()))) { e.setCancelled(true); U.bar(a, t(a, "&a🛡 Klidná zóna – tady se nebojuje.", "&a🛡 Peaceful zone – no fighting here.")); }
    }

    // ---------------- vstup do rezidence, banlist, hlášky ----------------
    private org.bukkit.scheduler.BukkitTask borderTask;
    /** hranice rezidence: jemné částice, když jsi uvnitř nebo těsně vedle (žádná zeď z bloků) */
    private void borderTick() {
        for (Player p : Bukkit.getOnlinePlayers()) { if (!SvSurvival.SURV.equals(p.getWorld().getName()) || picking.containsKey(p.getUniqueId())) continue;
            int pcx = p.getLocation().getBlockX() >> 4, pcz = p.getLocation().getBlockZ() >> 4;
            for (Plot pt : plots.values()) for (int[] ch : pt.chunks()) { if (Math.abs(ch[0] - pcx) > 1 || Math.abs(ch[1] - pcz) > 1) continue;
                boolean mine = pt.allowed(p.getUniqueId()); var dust = new Particle.DustOptions(edge(pt, mine), 1.4f);
                for (int i = 0; i <= 16; i += 2) for (int[] e : new int[][]{{i, 0}, {i, 16}, {0, i}, {16, i}}) {
                    if (e[1] == 0 && joined(pt, ch[0], ch[1] - 1) || e[1] == 16 && joined(pt, ch[0], ch[1] + 1) || e[0] == 0 && joined(pt, ch[0] - 1, ch[1]) || e[0] == 16 && joined(pt, ch[0] + 1, ch[1])) continue;   // vnitřní hrana mezi vlastními chunky
                    int x = ch[0] * 16 + e[0], z = ch[1] * 16 + e[1]; if (Math.abs(x - p.getLocation().getX()) > 24 || Math.abs(z - p.getLocation().getZ()) > 24) continue;
                    double y = p.getWorld().getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1.2;
                    p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust); } } }
    }
    /** rohy celé rezidence (i s přikoupenými chunky): místa, kde se hranice láme */
    private static List<int[]> corners(Plot pt) {
        Set<Long> pts = new HashSet<>(); List<int[]> out = new ArrayList<>();
        for (int[] ch : pt.chunks()) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
            int gx = ch[0] + dx, gz = ch[1] + dz; if (!pts.add(((long) gx << 32) | (gz & 0xffffffffL))) continue;
            boolean a = pt.has(gx - 1, gz - 1), b = pt.has(gx, gz - 1), c = pt.has(gx - 1, gz), d = pt.has(gx, gz);
            int n = (a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0) + (d ? 1 : 0);
            if (n == 1 || n == 3 || (n == 2 && a == d)) out.add(new int[]{gx * 16, gz * 16});
        }
        return out;
    }
    private void cornerTick() {
        for (Player p : Bukkit.getOnlinePlayers()) { if (!SvSurvival.SURV.equals(p.getWorld().getName()) || picking.containsKey(p.getUniqueId())) continue;
            Location pl0 = p.getLocation();
            for (Plot pt : plots.values()) { boolean mine = pt.allowed(p.getUniqueId());
                var dust = new Particle.DustOptions(edge(pt, mine), 2.0f);
                for (int[] c : corners(pt)) { if (Math.abs(c[0] - pl0.getX()) > 64 || Math.abs(c[1] - pl0.getZ()) > 64) continue;
                    double y = p.getWorld().getHighestBlockAt(c[0], c[1], HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1;
                    for (double h = 0; h <= 8; h += 0.5) p.spawnParticle(Particle.DUST, c[0], y + h, c[1], 1, 0, 0, 0, 0, dust);
                    p.spawnParticle(Particle.END_ROD, c[0], y + 8.3, c[1], 1, 0.05, 0.05, 0.05, 0); } } }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { if (picking.containsKey(e.getPlayer().getUniqueId())) pickEnd(e.getPlayer()); lastChunk.remove(e.getPlayer().getUniqueId()); tpReq.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void move(PlayerMoveEvent e) {
        if (e.getTo() == null || !SvSurvival.SURV.equals(e.getTo().getWorld().getName())) return;
        int cx = e.getTo().getBlockX() >> 4, cz = e.getTo().getBlockZ() >> 4;
        if (e.getFrom().getBlockX() >> 4 == cx && e.getFrom().getBlockZ() >> 4 == cz) return;
        Player p = e.getPlayer(); Plot pt = plotAt(e.getTo());
        if (pt != null && pt.banned.contains(p.getUniqueId()) && !bypass(p)) {   // zabanovaný dovnitř nesmí
            e.setTo(e.getFrom()); U.bar(p, t(p, "&c⛔ Majitel ti zakázal vstup do této rezidence.", "&c⛔ The owner banned you from this residence.")); return; }
        if (pt != null) { String kr = Kral.label(pt.owner); Plot od = plotAt(e.getFrom()); if (kr != null && pt.biome.equals("HRAD") && (od == null || !od.biome.equals("HRAD") || !Kral.same(od.owner, pt.owner))) U.title(p, kr, t(p, "&7Vstupuješ do království", "&7Entering the kingdom")); if (pt.biome.equals("HRAD")) U.bar(p, kr + " &8• " + t(p, "&6🏰 Hrad", "&6🏰 Castle") + (pt.allowed(p.getUniqueId()) ? t(p, " &7– tady stavíte společně", " &7– you all build here") : "")); else U.bar(p, t(p, "&6🏡 Rezidence &f" + pt.ownerName + " &7(" + selName(p, pt.biome) + ")", "&6🏡 Residence of &f" + pt.ownerName + " &7(" + selName(p, pt.biome) + ")") + (kr == null ? "" : t(p, " &8• &7součást ", " &8• &7part of ") + kr)); }
        else if (buyable(p, cx, cz) == null) { Plot m = plots.get(p.getUniqueId()); int pr = price(m);
            U.bar(p, t(p, "&e🏡 Tenhle chunk můžeš přikoupit za &6" + pr + " " + COIN + " &8| &e/rez koupit", "&e🏡 You can buy this chunk for &6" + pr + " " + COIN + " &8| &e/rez buy")); }
        else if (plotAt(e.getFrom()) != null) U.bar(p, t(p, "&a🌍 Divočina – biom &f" + biomeName(p, e.getTo()), "&a🌍 Wilderness – biome &f" + biomeName(p, e.getTo())));
    }
    private static final Map<String, String> CS = Map.ofEntries(Map.entry("plains", "Pláně"), Map.entry("forest", "Les"), Map.entry("desert", "Poušť"), Map.entry("beach", "Pláž"), Map.entry("ocean", "Oceán"),
            Map.entry("deep_ocean", "Hluboký oceán"), Map.entry("river", "Řeka"), Map.entry("swamp", "Bažina"), Map.entry("jungle", "Džungle"), Map.entry("savanna", "Savana"), Map.entry("taiga", "Tajga"),
            Map.entry("snowy_plains", "Zasněžené pláně"), Map.entry("badlands", "Badlands"), Map.entry("meadow", "Louka"), Map.entry("birch_forest", "Březový les"), Map.entry("dark_forest", "Temný les"));
    private static String biomeName(Player p, Location l) {
        String k = l.getWorld().getBiome(l).getKey().getKey();
        if (!Lang.en(p) && CS.containsKey(k)) return CS.get(k);
        String s = k.replace('_', ' '); return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---------------- /rezidence ----------------
    public void cmd(Player p, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase() : "help";
        Plot mine = plots.get(p.getUniqueId());
        switch (sub) {
            case "mapa", "map", "vyber" -> openMap(p);
            case "home", "domov", "dom" -> goHome(p);
            case "kralovstvi", "spojit", "kingdom" -> kral.cmd(p, a.length > 1 ? Arrays.copyOfRange(a, 1, a.length) : new String[0]);
            case "info" -> {
                Plot at = plotAt(p.getLocation()); Plot x = at != null ? at : mine;
                if (x != null && x.biome.equals("HRAD")) { U.msg(p, "&6🏰 " + t(p, "Hrad království", "Castle of the kingdom") + " &f" + x.name + " &7| " + x.chunks().size() + t(p, " chunků", " chunks")); return; }
                if (x == null) { U.msg(p, t(p, "&7Nemáš rezidenci. &e/rez mapa", "&7You have no residence. &e/rez map")); return; }
                U.msg(p, t(p, "&6🏡 Rezidence: &f" + x.name + " &7| majitel &f" + x.ownerName + " &7| biom &f" + selName(p, x.biome), "&6🏡 Residence: &f" + x.name + " &7| owner &f" + x.ownerName + " &7| biome &f" + selName(p, x.biome)));
                U.msg(p, t(p, "&7Sdílení: &f" + names(x.members) + " &7| zákaz: &f" + names(x.banned), "&7Shared with: &f" + names(x.members) + " &7| banned: &f" + names(x.banned)));
            }
            case "add", "pridat" -> who(p, mine, a, (o) -> { mine.members.add(o.getUniqueId()); mine.banned.remove(o.getUniqueId()); save();
                U.msg(p, t(p, "&a✔ &f" + o.getName() + " &amůže na tvé rezidenci stavět.", "&a✔ &f" + o.getName() + " &acan now build on your residence.")); if (o.getPlayer() != null) U.msg(o.getPlayer(), t(o.getPlayer(), "&a🏡 " + p.getName() + " s tebou sdílí rezidenci.", "&a🏡 " + p.getName() + " shared a residence with you.")); });
            case "remove", "odebrat" -> who(p, mine, a, (o) -> { mine.members.remove(o.getUniqueId()); save(); U.msg(p, t(p, "&a✔ Sdílení s &f" + o.getName() + " &azrušeno.", "&a✔ Sharing with &f" + o.getName() + " &aended.")); });
            case "ban" -> who(p, mine, a, (o) -> { if (o.getUniqueId().equals(p.getUniqueId())) return; mine.banned.add(o.getUniqueId()); mine.members.remove(o.getUniqueId()); save();
                U.msg(p, t(p, "&a✔ &f" + o.getName() + " &anemá do tvé rezidence přístup.", "&a✔ &f" + o.getName() + " &ais banned from your residence."));
                if (o.isOnline() && mine.equals(plotAt(((Player) o).getLocation()))) { Location h = home((Player) o); ((Player) o).teleportAsync(h != null ? h : sv.world(SvSurvival.SURV).getSpawnLocation()); } });
            case "unban" -> who(p, mine, a, (o) -> { mine.banned.remove(o.getUniqueId()); save(); U.msg(p, t(p, "&a✔ Zákaz pro &f" + o.getName() + " &azrušen.", "&a✔ Ban for &f" + o.getName() + " &alifted.")); });
            case "rename", "jmeno" -> { if (mine == null || a.length < 2) { U.msg(p, "&e/rez rename <název>"); return; } mine.name = a[1]; save(); U.msg(p, t(p, "&a✔ Přejmenováno.", "&a✔ Renamed.")); }
            case "tp" -> tpAsk(p, a.length > 1 ? a[1] : null);
            case "koupit", "buy", "prikoupit" -> buy(p, a.length > 1 && (a[1].equalsIgnoreCase("ano") || a[1].equalsIgnoreCase("yes")));
            case "accept", "prijmout" -> tpAnswer(p, true);
            case "deny", "odmitnout" -> tpAnswer(p, false);
            default -> {
                U.msg(p, t(p, "&e&l🏡 Rezidence:", "&e&l🏡 Residence:"));
                for (String l : Lang.en(p)
                        ? new String[]{"&e/rez map &7– choose a biome / your residence", "&e/rez home &7– teleport home", "&e/rez add|remove <player> &7– share", "&e/rez ban|unban <player> &7– ban a nuisance",
                                "&e/rez info &7– about this residence", "&e/rez buy &7– buy the chunk you stand in (next to your residence)", "&e/tpsurvive <player> &7– ask to teleport to a player", "&e/rez accept|deny &7– answer a request"}
                        : new String[]{"&e/rez mapa &7– výběr biomu / tvoje rezidence", "&e/rez domov &7– teleport domů", "&e/rez add|remove <hráč> &7– sdílení", "&e/rez ban|unban <hráč> &7– zákaz pro otravu",
                                "&e/rez info &7– informace o rezidenci", "&6/kralovstvi &7– 👑 spoj rezidence s kamarády do království", "&e/rez koupit &7– přikoupit chunk, ve kterém stojíš (vedle tvé rezidence)", "&e/tpsurvive <hráč> &7– žádost o teleport k hráči", "&e/rez accept|deny &7– odpověď na žádost"}) U.msg(p, l);
            }
        }
    }
    /** řádky survival tabule: biom, čí je místo, vlastní rezidence */
    public List<String> boardLines(Player p) {
        boolean en = Lang.en(p); List<String> l = new ArrayList<>();
        l.add("&a🌿 &f" + (en ? "Biome " : "Biom ") + "&a" + biomeName(p, p.getLocation()));
        if (SvSurvival.SURV.equals(p.getWorld().getName())) l.add(pvpDay ? (en ? "&c&l⚔ PvP Friday" : "&c&l⚔ PvP pátek &7do " + pl.getConfig().getInt("pvp-patek.do", 23) + ":00") : pvpZone(p.getLocation().getX()) ? (en ? "&c⚔ PvP zone" : "&c⚔ PvP zóna") : (en ? "&a🛡 Peaceful zone" : "&a🛡 Klidná zóna"));
        Plot at = plotAt(p.getLocation());
        if (at == null) l.add("&7🏞 " + (en ? "Wilderness" : "Divočina"));
        else if (at.biome.equals("HRAD")) l.add("&6🏰 &f" + (en ? "Castle &e" : "Hrad &e") + at.name);
        else l.add("&6🏡 &f" + (at.owner.equals(p.getUniqueId()) ? (en ? "Your residence" : "Tvoje rezidence") : (en ? "Residence " : "Rezidence ") + "&e" + at.ownerName));
        String zem = Kral.label(p.getUniqueId()); if (zem != null) { l.add(t(p, "&7Součást ", "&7Part of ") + zem); l.add(Kral.title(p.getUniqueId())); }
        Plot mine = plots.get(p.getUniqueId());
        l.add(mine == null ? "&7🏠 " + (en ? "No residence: &e/rez map" : "Bez rezidence: &e/rez mapa") : "&e🏠 &f" + (en ? "Home " : "Domov ") + "&e" + (mine.extra.size() + 1) + (en ? " chunks" : " chunků") + " &8• &7" + selName(p, mine.biome));
        return l;
    }
    // ---------------- přikoupení chunků ----------------
    static final int MAX_EXTRA = 19; /* celkem max 20 chunků */ private static final String COIN = cz.adrrex.squarestar.Coins.ICON;
    /** první přikoupený chunk 1000 mincí, každý další o 500 dražší */
    private int price(Plot m) { return m == null ? 0 : 500; }
    /** null = jde koupit, jinak důvod proč ne */
    private String buyable(Player p, int cx, int cz) {
        Plot m = plots.get(p.getUniqueId());
        if (m == null) return t(p, "Nejdřív si vyber rezidenci: /rez mapa", "Pick a residence first: /rez map");
        if (!SvSurvival.SURV.equals(p.getWorld().getName())) return t(p, "Chunky se kupují jen v survivalu.", "Chunks can only be bought in survival.");
        if (m.has(cx, cz)) return t(p, "Tenhle chunk už je tvůj.", "This chunk is already yours.");
        int max = MAX_EXTRA + Kral.land(m.owner); if (m.extra.size() >= max) return t(p, "Máš už maximum chunků (" + (max + 1) + ").", "You already have the maximum (" + (max + 1) + " chunks).");
        for (Plot o : plots.values()) if (o != m && o.has(cx, cz)) return t(p, "Tenhle chunk už patří hráči " + o.ownerName + ".", "This chunk belongs to " + o.ownerName + ".");
        if (!(m.has(cx + 1, cz) || m.has(cx - 1, cz) || m.has(cx, cz + 1) || m.has(cx, cz - 1))) return t(p, "Chunk musí sousedit s tvou rezidencí.", "The chunk must border your residence.");
        for (Plot o : plots.values()) { if (o == m || Kral.same(o.owner, m.owner)) continue; for (int[] c : o.chunks()) if (Math.abs(c[0] - cx) <= 1 && Math.abs(c[1] - cz) <= 1) return t(p, "Moc blízko cizí rezidence.", "Too close to someone else's residence."); }
        return null;
    }
    private void buy(Player p, boolean confirmed) {
        int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
        String no = buyable(p, cx, cz);
        if (no != null) { U.msg(p, "&c" + no); return; }
        Plot m = plots.get(p.getUniqueId()); int pr = price(m);
        if (!confirmed) {
            boolean en = Lang.en(p);
            p.sendMessage(U.c(en ? "&e🏡 Buy this chunk for &6" + pr + " " + COIN + "&e? " : "&e🏡 Přikoupit tenhle chunk za &6" + pr + " " + COIN + "&e? ")
                .append(U.c(en ? "&a&l[ YES, BUY ]" : "&a&l[ ANO, KOUPIT ]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/rez koupit ano"))));
            showChunk(p, cx, cz); return; }
        if (!pl.coins.pay(p, pr)) return;
        m.extra.add(key(cx, cz)); save();
        U.msg(p, t(p, "&a✔ Chunk přikoupen! Tvoje rezidence má teď &f" + (m.extra.size() + 1) + " &achunků.", "&a✔ Chunk bought! Your residence now has &f" + (m.extra.size() + 1) + " &achunks."));
        p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.2f); showChunk(p, cx, cz);
    }
    /** na chvíli ukáže okraje chunku sloupy z částic */
    private void showChunk(Player p, int cx, int cz) {
        Bukkit.getScheduler().runTaskTimer(pl, new java.util.function.Consumer<org.bukkit.scheduler.BukkitTask>() { int n;
            @Override public void accept(org.bukkit.scheduler.BukkitTask tk) { if (++n > 10 || !p.isOnline()) { tk.cancel(); return; }
                for (int[] c : new int[][]{{0, 0}, {16, 0}, {0, 16}, {16, 16}}) { int x = cx * 16 + c[0], z = cz * 16 + c[1]; int y = p.getWorld().getHighestBlockYAt(x, z) + 1;
                    for (int k = 0; k < 6; k++) p.spawnParticle(Particle.END_ROD, x, y + k, z, 1, 0, 0, 0, 0); } } }, 0, 10);
    }
    private void who(Player p, Plot mine, String[] a, java.util.function.Consumer<OfflinePlayer> f) {
        if (mine == null) { U.msg(p, t(p, "&cNemáš rezidenci. &e/rez mapa", "&cYou have no residence. &e/rez map")); return; }
        if (a.length < 2) { U.msg(p, "&e/rez " + a[0] + " <" + t(p, "hráč", "player") + ">"); return; }
        OfflinePlayer o = Bukkit.getPlayerExact(a[1]); if (o == null) o = Bukkit.getOfflinePlayerIfCached(a[1]);
        if (o == null) { U.msg(p, t(p, "&cHráč nenalezen.", "&cPlayer not found.")); return; }
        f.accept(o);
    }
    private String names(Set<UUID> s) { if (s.isEmpty()) return "-"; StringJoiner j = new StringJoiner(", "); for (UUID u : s) { String n = Bukkit.getOfflinePlayer(u).getName(); j.add(n == null ? "?" : n); } return j.toString(); }

    // ---------------- /tpsurvive ----------------
    public void tpAsk(Player p, String name) {
        if (name == null) { U.msg(p, "&e/tpsurvive <" + t(p, "hráč", "player") + ">"); return; }
        Player o = Bukkit.getPlayerExact(name);
        if (o == null || o == p) { U.msg(p, t(p, "&cHráč není online.", "&cPlayer is not online.")); return; }
        if (!SvSurvival.is(p.getWorld()) || !SvSurvival.is(o.getWorld())) { U.msg(p, t(p, "&cTeleport funguje jen mezi hráči ve survivalu.", "&cTeleporting only works between players in survival.")); return; }
        Plot pt = plotAt(o.getLocation());
        if (pt != null && pt.banned.contains(p.getUniqueId())) { U.msg(p, t(p, "&cTenhle hráč tě nechce u sebe.", "&cThat player does not want you there.")); return; }
        tpReq.put(o.getUniqueId(), new Object[]{p.getUniqueId(), System.currentTimeMillis()});
        U.msg(p, t(p, "&a✔ Žádost odeslána hráči &f" + o.getName() + "&a.", "&a✔ Request sent to &f" + o.getName() + "&a."));
        o.sendMessage(Component.text(t(o, "📨 " + p.getName() + " se k tobě chce teleportovat. ", "📨 " + p.getName() + " wants to teleport to you. "), NamedTextColor.GOLD)
                .append(Component.text(t(o, "[PŘIJMOUT] ", "[ACCEPT] "), NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/rez accept")))
                .append(Component.text(t(o, "[ODMÍTNOUT]", "[DENY]"), NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/rez deny"))));
    }
    private void tpAnswer(Player o, boolean yes) {
        Object[] r = tpReq.remove(o.getUniqueId());
        if (r == null || System.currentTimeMillis() - (long) r[1] > 60_000) { U.msg(o, t(o, "&7Žádná čekající žádost.", "&7No pending request.")); return; }
        Player p = Bukkit.getPlayer((UUID) r[0]); if (p == null) return;
        if (!yes) { U.msg(p, t(p, "&c" + o.getName() + " tě odmítl.", "&c" + o.getName() + " denied your request.")); U.msg(o, t(o, "&7Odmítnuto.", "&7Denied.")); return; }
        if (!SvSurvival.is(p.getWorld()) || !SvSurvival.is(o.getWorld())) return;
        p.teleportAsync(o.getLocation()); U.msg(p, t(p, "&a✔ Teleportuji tě k &f" + o.getName(), "&a✔ Teleporting you to &f" + o.getName())); U.msg(o, t(o, "&a✔ Přijato.", "&a✔ Accepted."));
    }
}
