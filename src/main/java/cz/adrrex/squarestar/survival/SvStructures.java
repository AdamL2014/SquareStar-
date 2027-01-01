package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import cz.adrrex.squarestar.game.MapDump;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * 10 vlastních staveb v survivalu (návrhy tools/struktury/ten.py, převod export.py -> resources/struktury/*.bin).
 * Místa se naplánují jednou podle biomů, stavba se postaví, až se k ní někdo blíží. Terén kolem se plynule dorovná.
 * Stavby jsou chráněné památky: každý hráč má v truhlách vlastní loot (SvLoot), hlídky a bossové se vracejí.
 */
public final class SvStructures implements Listener {
    enum T {
        LOD("lod", "&f&l🚀 Havarovaná loď", "&7V troskách zůstaly díly rakety", 8, "plains", "savanna", "desert", "meadow", "badlands", "snowy_plains"),
        OBSERVATOR("observator", "&b&l🔭 Hvězdná observatoř", "&7Dalekohled nahoře ukáže další stavby", 9, "forest", "meadow", "windswept", "plains", "birch", "grove", "cherry"),
        MLYN("mlyn", "&6&l⚙ Strojový mlýn", "&7Větrná křídla, ozubená kola, díly strojů", 7, "plains", "meadow", "savanna"),
        STROM("strom", "&a&l🌳 Strom světů", "&7Nahoře v domcích bydlí obchodníci", 8, "forest", "jungle", "taiga"),
        LEVIATAN("leviatan", "&e&l🦴 Kostra leviatana", "&7Pozor, táboří tu bandité", 9, "desert", "badlands"),
        LEDOVA("ledova", "&b&l❄ Ledová pevnost", "&7U trůnu čeká Ledový král", 8, "snowy", "ice_spikes", "frozen_peaks", "grove"),
        KOPULE("kopule", "&3&l🌊 Potopená kopule", "&7Dveře drží vodu venku – uvnitř je vzduch", 10, "deep_"),
        HOUBY("houby", "&c&l🍄 Houbová vesnička", "&7Klidné místo, nakup si u starosty", 7, "mushroom", "swamp", "dark_forest", "taiga", "forest"),
        KRATER("krater", "&5&l☄ Kráter meteoritu", "&7Uran a ozáření hlídači", 9, "plains", "savanna", "taiga", "desert", "badlands", "forest"),
        KOLOS("kolos", "&2&l🗿 Kamenný kolos", "&7Polož na oltář zlatý ingot…", 9, "jungle", "forest", "meadow", "swamp", "windswept", "taiga"),
        GEODA("geoda", "&d&l💎 Ametystová geoda", "&7Uvnitř září obří krystaly", 9, "plains", "meadow", "windswept", "forest", "savanna", "taiga"),
        PAGODA("pagoda", "&c&l🏯 Pagoda mistrů", "&7Klidné místo, poklad je až nahoře", 8, "cherry", "forest", "meadow", "bamboo", "birch"),
        ARENA("arena", "&6&l⚔ Aréna gladiátorů", "&7Poklad hlídá císařská lóže", 8, "savanna", "plains", "desert", "badlands", "meadow"),
        DUM("dum", "&8&l👻 Strašidelný dům", "&7Slyšíš to taky? Poklad je na půdě", 8, "dark_forest", "swamp", "forest", "taiga", "pale_garden"),
        PYRAMIDA("pyramida", "&e&l🔺 Ztracená pyramida", "&7Uvnitř spí faraon a jeho stráže", 10, "desert", "badlands", "savanna");
        final String id, title, hint; final int slope; final String[] biomes;
        T(String id, String title, String hint, int slope, String... b) { this.id = id; this.title = title; this.hint = hint; this.slope = slope; this.biomes = b; }
        boolean fits(String biome) {
            if (this == KOPULE) return biome.contains("deep_") && !biome.contains("frozen") && biome.contains("ocean");
            if (biome.contains("ocean") || biome.contains("river") || biome.contains("beach")) return false;
            if (biome.contains("snowy") && this != LEDOVA && this != LOD) return false;
            for (String s : biomes) if (biome.contains(s)) return true; return false;
        }
        static T of(String s) { for (T t : values()) if (t.id.equalsIgnoreCase(s)) return t; return null; }
    }
    /** předloha: bloky relativně ke středu; y = -1 je povrch */
    static final class Tpl { int n; byte[] x, y, z; short[] p; boolean[] g; BlockData[][] pal; List<Object[]> marks = new ArrayList<>(); double rad; int top; Map<Integer, Integer> level = new HashMap<>(), gtop = new HashMap<>(), any = new HashMap<>(); }
    static final class Site {
        String id; T t; int x, z, y; int rot; int state;   // 0 naplánováno, 1 staví se, 2 stojí, 3 místo se nehodilo
        long mobs, boss; transient ItemDisplay sails; transient float ang; transient Boss fight; transient long tried; transient double rad; transient int top;
    }
    static final class Boss { LivingEntity e; BossBar bar; int idle, tick; boolean half; Set<UUID> who = new HashSet<>(); }

    private static final boolean DBG = System.getProperty("ssdebug") != null;
    private final SquareStar pl; private final Random r = new Random();
    private final Map<T, Tpl> tpl = new EnumMap<>(T.class);
    private final List<Site> sites = new ArrayList<>();
    private static final NamespacedKey SEEN = U.key("st_seen"), MOB = U.key("st_mob"), BOSS = U.key("st_boss");
    private static final String TAG = "ss_st";
    private final File file;

    SvStructures(SquareStar pl) {
        led = new LedBoss(pl, this); BossHudba.BACK.add(p -> { for (Site s : sites) if (s.fight != null && s.fight.who.contains(p.getUniqueId()) && fighters0(s, p)) { int z = s.z - (int) s.rad - 4; return new Location(w(), s.x + .5, ground(w(), s.x, z) + 1.1, z + .5, 0, 0); } return null; });
        this.pl = pl; file = pl.dataFile("struktury.yml"); Bukkit.getPluginManager().registerEvents(this, pl); load();
        Bukkit.getScheduler().runTaskLater(pl, this::plan, 20 * 20);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 100, 20);
    }

    // ---------------- data ----------------
    private void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file); var sec = y.getConfigurationSection("sites"); if (sec == null) return;
        for (String k : sec.getKeys(false)) { Site s = new Site(); s.id = k; s.t = T.of(sec.getString(k + ".t", "")); if (s.t == null) continue;
            s.x = sec.getInt(k + ".x"); s.y = sec.getInt(k + ".y"); s.z = sec.getInt(k + ".z"); s.rot = sec.getInt(k + ".rot"); s.state = sec.getInt(k + ".state"); if (s.state == 1) s.state = 0;
            s.mobs = sec.getLong(k + ".mobs"); s.boss = sec.getLong(k + ".boss"); dims(s); sites.add(s); }
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Site s : sites) { String p = "sites." + s.id + "."; y.set(p + "t", s.t.id); y.set(p + "x", s.x); y.set(p + "y", s.y); y.set(p + "z", s.z); y.set(p + "rot", s.rot); y.set(p + "state", s.state); y.set(p + "mobs", s.mobs); y.set(p + "boss", s.boss); }
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("struktury.yml: " + ex.getMessage()); }
    }
    private void dims(Site s) { Tpl t = tpl(s.t); if (t != null) { s.rad = t.rad; s.top = t.top; } }
    private World w() { return Bukkit.getWorld(SvSurvival.SURV); }
    private Tpl tpl(T t) {
        return tpl.computeIfAbsent(t, k -> {
            try (InputStream in = pl.getResource("struktury/" + k.id + ".bin"); DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(in)))) {
                Tpl q = new Tpl(); int np = d.readUnsignedShort(), nm = d.readUnsignedShort(); q.pal = new BlockData[4][np];
                for (int i = 0; i < np; i++) { String s = str(d); BlockData bd;
                    try { bd = Bukkit.createBlockData("minecraft:" + s); } catch (Exception ex) { pl.getLogger().warning("Struktura " + k.id + ": neznamy blok " + s); bd = Material.AIR.createBlockData(); }
                    for (int o = 0; o < 4; o++) { BlockData c = bd.clone(); if (o > 0) c.rotate(o == 1 ? StructureRotation.CLOCKWISE_90 : o == 2 ? StructureRotation.CLOCKWISE_180 : StructureRotation.COUNTERCLOCKWISE_90); q.pal[o][i] = c; } }
                for (int i = 0; i < nm; i++) q.marks.add(new Object[]{str(d), (int) d.readByte(), (int) d.readByte(), (int) d.readByte()});
                int n = q.n = d.readInt(); q.x = new byte[n]; q.y = new byte[n]; q.z = new byte[n]; q.p = new short[n]; q.g = new boolean[n];
                for (int i = 0; i < n; i++) { q.x[i] = d.readByte(); q.y[i] = d.readByte(); q.z[i] = d.readByte(); q.p[i] = d.readShort(); q.g[i] = d.readByte() == 1;
                    q.rad = Math.max(q.rad, Math.hypot(q.x[i], q.z[i])); q.top = Math.max(q.top, q.y[i]);
                    q.any.merge(key(q.x[i], q.z[i]), (int) q.y[i], Math::max); if (q.g[i] && q.pal[0][q.p[i]].getMaterial().isSolid()) q.gtop.merge(key(q.x[i], q.z[i]), (int) q.y[i], Math::max);
                    if (q.g[i] && q.pal[0][q.p[i]].getMaterial().isOccluding() || q.y[i] < 0 && q.pal[0][q.p[i]].getMaterial().isOccluding()) q.level.merge(key(q.x[i], q.z[i]), Math.min(-1, q.y[i]), Math::max); }
                // vyvýšeniny (val kráteru) jsou v předloze jako půda nad -1: úroveň terénu bereme do -1, zbytek se položí jako bloky
                return q;
            } catch (Exception ex) { pl.getLogger().warning("Struktura " + k.id + ": " + ex); return null; }
        });
    }
    private static String str(DataInputStream d) throws java.io.IOException { byte[] b = new byte[d.readUnsignedShort()]; d.readFully(b); return new String(b, java.nio.charset.StandardCharsets.UTF_8); }
    private static int key(int x, int z) { return (x + 128) << 8 | (z + 128); }
    private static int rx(int x, int z, int o) { return switch (o) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; }; }
    private static int rz(int x, int z, int o) { return switch (o) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; }; }
    private List<Location> marks(Site s, String kind) {
        List<Location> l = new ArrayList<>(); Tpl t = tpl(s.t); World w = w(); if (t == null || w == null) return l;
        for (Object[] m : t.marks) if (m[0].equals(kind)) { int x = (int) m[1], z = (int) m[3]; l.add(new Location(w, s.x + rx(x, z, s.rot) + .5, s.y + (int) m[2], s.z + rz(x, z, s.rot) + .5)); }
        return l;
    }

    // ---------------- plán podle biomů ----------------
    private void plan() {
        World w = w(); if (w == null) return;
        // staré světy dostanou jen typy, které v nich ještě nejsou – hotové stavby zůstávají
        Set<T> need = EnumSet.allOf(T.class); for (Site s : sites) need.remove(s.t); if (need.isEmpty()) return;
        var prov = w.vanillaBiomeProvider(); int lim = (int) (w.getWorldBorder().getSize() / 2) - 120; lim = Math.min(lim, 2850);
        Map<T, List<int[]>> can = new EnumMap<>(T.class); for (T t : T.values()) can.put(t, new ArrayList<>());
        for (int x = -lim; x <= lim; x += 72) for (int z = -lim; z <= lim; z += 72) {
            if (Math.hypot(x, z) < 330 || Math.abs(x - SvZones.PVP_X) < 60) continue;
            String b; try { b = prov.getBiome(w, x, 64, z).getKey().getKey(); } catch (Exception ex) { continue; }
            for (T t : T.values()) if (t.fits(b)) {
                boolean all = true;   // celá stavba ve vhodném biomu
                for (int[] o : new int[][]{{26, 0}, {-26, 0}, {0, 26}, {0, -26}}) try { if (!t.fits(prov.getBiome(w, x + o[0], 64, z + o[1]).getKey().getKey())) { all = false; break; } } catch (Exception ex) { all = false; }
                if (all) can.get(t).add(new int[]{x, z}); }
        }
        for (T t : new T[]{T.LEVIATAN, T.LEDOVA, T.PYRAMIDA}) if (can.get(t).isEmpty()) for (int[] c : can.get(t == T.LEDOVA ? T.LOD : T.MLYN)) can.get(t).add(c);   // svět bez pouště / sněhu: stavba stojí na louce
        // nejdřív typy s nejméně vhodnými místy; od každého jedna blíž ke spawnu (mimo PvP) a dvě dál
        List<T> order = new ArrayList<>(need); order.sort(Comparator.comparingInt(t -> can.get(t).size()));
        for (int round = 0; round < 3; round++) for (T t : order) {
            List<int[]> l = can.get(t); if (l.isEmpty()) continue; Collections.shuffle(l, r); final int rd = round;
            if (round == 0) l.sort(Comparator.comparingDouble(a -> Math.max(0, Math.hypot(a[0], a[1]) - 700) + (a[0] > SvZones.PVP_X - 60 ? 4000 : 0)));   // do 700 bloků je pořadí náhodné (stabilní řazení po zamíchání)
            for (int[] c : l) { boolean ok = true; for (Site s : sites) { double d = Math.hypot(s.x - c[0], s.z - c[1]); if (d < (s.t == t ? 900 : 260)) { ok = false; break; } }
                if (!ok) continue; Site s = new Site(); s.id = t.id + (rd + 1); s.t = t; s.x = c[0]; s.z = c[1]; s.rot = r.nextInt(4); dims(s); sites.add(s); break; }
        }
        save(); pl.getLogger().info("Struktury: naplanovano " + sites.size() + " staveb " + order.stream().map(t -> t.id + "=" + can.get(t).size()).toList());
    }

    // ---------------- stavění ----------------
    private static final Set<Material> SOFT = EnumSet.noneOf(Material.class);
    static { for (Material m : Material.values()) { if (m.isLegacy() || !m.isBlock()) continue; String n = m.name();
        if (m.isAir() || n.endsWith("_LEAVES") || n.endsWith("_LOG") && !n.startsWith("STRIPPED") || n.endsWith("_WOOD") && !n.startsWith("STRIPPED") || n.contains("MUSHROOM") || n.equals("BAMBOO") || n.equals("CACTUS") || n.equals("SNOW") || n.equals("VINE") || n.equals("PUMPKIN") || n.equals("MELON") || n.equals("SUGAR_CANE") || n.equals("BEE_NEST") || n.equals("COCOA") || n.equals("MANGROVE_ROOTS") || n.equals("MOSS_CARPET") || n.equals("LEAF_LITTER") || n.contains("CORAL") || n.contains("KELP") || n.contains("SEAGRASS") || !m.isSolid() && m != Material.LAVA) SOFT.add(m); } }
    private static final Set<Material> NATURAL = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.PODZOL, Material.MYCELIUM, Material.ROOTED_DIRT, Material.MUD, Material.SAND, Material.RED_SAND, Material.SANDSTONE, Material.RED_SANDSTONE, Material.GRAVEL, Material.CLAY,
            Material.STONE, Material.COBBLESTONE, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF, Material.CALCITE, Material.SNOW_BLOCK, Material.POWDER_SNOW, Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE, Material.TERRACOTTA, Material.MOSS_BLOCK, Material.WATER, Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.MAGMA_BLOCK, Material.OBSIDIAN, Material.DEEPSLATE);
    /** skutečný povrch bez stromů, trávy a vody */
    private static int ground(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
        while (y > w.getMinHeight() + 5 && SOFT.contains(w.getBlockAt(x, y, z).getType())) y--;
        return y;
    }
    /** hodí se místo? vrací výšku povrchu, nebo důvod proč ne (null = ok) */
    private String check(World w, T t, Tpl q, int cx, int cz, int[] out, boolean force) {
        int R = (int) Math.ceil(q.rad); List<Integer> h = new ArrayList<>(); int wet = 0, odd = 0, n = 0; Map<Material, Integer> om = new TreeMap<>();
        for (int x = -R - 6; x <= R + 6; x += 16) for (int z = -R - 6; z <= R + 6; z += 16) {
            Chunk c = w.getChunkAt((cx + x) >> 4, (cz + z) >> 4);
            if (!force && c.getInhabitedTime() > 20L * 60 * 25) return "bydlí se tu";
            if (!force) for (var te : c.getTileEntities()) if (te.getY() > w.getHighestBlockYAt(te.getX(), te.getZ(), HeightMap.OCEAN_FLOOR) - 7) return "něco tu stojí";   // truhly hluboko v dolech nevadí
            if (pl.survival.life != null && pl.survival.life.plotAt(new Location(w, cx + x, 64, cz + z)) != null) return "rezidence";
        }
        for (int x = -R; x <= R; x += 3) for (int z = -R; z <= R; z += 3) { if (Math.hypot(x, z) > R) continue; n++;
            int g = ground(w, cx + x, cz + z); h.add(g); Material m = w.getBlockAt(cx + x, g, cz + z).getType();
            if (w.getBlockAt(cx + x, g + 1, cz + z).getType() == Material.WATER || m == Material.ICE) wet++;
            if (!NATURAL.contains(m) && !m.name().endsWith("TERRACOTTA")) { odd++; om.merge(m, 1, Integer::sum); } }
        Collections.sort(h); int lo = h.get(n / 20), hi = h.get(n - 1 - n / 20), mid = h.get(n / 2); out[0] = mid;
        if (force) return null;
        if (odd > n / 25) return "cizí bloky " + om;
        if (hi - lo > t.slope) return "kopec (" + lo + "–" + hi + ")";
        if (t == T.KOPULE) return w.getSeaLevel() - mid < 19 ? "málo vody" : null;
        if (wet > n / 14) return "voda";
        return mid < w.getSeaLevel() - 1 || mid > 200 ? "výška " + mid : null;
    }
    /** zkusí naplánované místo a okolí; první vhodné postaví */
    private void tryBuild(Site s) {
        World w = w(); Tpl q = tpl(s.t); if (w == null || q == null) return;
        s.state = 1; int[][] off = {{0, 0}, {34, 0}, {-34, 0}, {0, 34}, {0, -34}, {40, 40}, {-40, -40}, {40, -40}, {-40, 40}, {70, 0}, {-70, 0}, {0, 70}, {0, -70}};
        step(s, w, q, off, 0, new StringBuilder());
    }
    private void step(Site s, World w, Tpl q, int[][] off, int i, StringBuilder why) {
        if (i >= off.length) { boolean moved = move(s, w); s.state = moved ? 0 : 3; s.tried = 0; save(); pl.getLogger().info("Struktura " + s.id + ": u " + s.x + " " + s.z + " se nic nehodi:" + why); return; }
        int x = s.x + off[i][0], z = s.z + off[i][1];
        chunks(w, x, z, (int) q.rad + 9, () -> { long t0 = System.nanoTime(); int[] h = new int[1]; String no = check(w, s.t, q, x, z, h, false); if (DBG) pl.getLogger().info("STR check " + (System.nanoTime() - t0) / 1000000 + " ms " + s.id + " " + no);
            if (no != null) { why.append(' ').append(no).append(';'); Bukkit.getScheduler().runTaskLater(pl, () -> step(s, w, q, off, i + 1, why), 2); return; }
            place(s, w, q, x, h[0], z, null); });
    }
    /** místo se nehodilo: najde jiné ve stejném typu biomu */
    private boolean move(Site s, World w) {
        var prov = w.vanillaBiomeProvider(); int lim = (int) Math.min(w.getWorldBorder().getSize() / 2 - 120, 2850);
        for (int k = 0; k < 600; k++) { int x = r.nextInt(2 * lim) - lim, z = r.nextInt(2 * lim) - lim; if (Math.hypot(x, z) < 330 || Math.abs(x - SvZones.PVP_X) < 60) continue;
            try { String bi = prov.getBiome(w, x, 64, z).getKey().getKey(); if (!s.t.fits(bi) && !(k > 300 && (s.t == T.LEVIATAN || s.t == T.LEDOVA || s.t == T.PYRAMIDA) && T.MLYN.fits(bi))) continue; } catch (Exception ex) { continue; }
            boolean ok = true; for (Site o : sites) if (o != s && Math.hypot(o.x - x, o.z - z) < 260) ok = false; if (!ok) continue; s.x = x; s.z = z; return true; }
        return false;
    }
    private void chunks(World w, int x, int z, int R, Runnable done) {
        List<java.util.concurrent.CompletableFuture<Chunk>> f = new ArrayList<>();
        for (int cx = (x - R) >> 4; cx <= (x + R) >> 4; cx++) for (int cz = (z - R) >> 4; cz <= (z + R) >> 4; cz++) { w.addPluginChunkTicket(cx, cz, pl); f.add(w.getChunkAtAsync(cx, cz)); }
        java.util.concurrent.CompletableFuture.allOf(f.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> { try { done.run(); } finally {
            Bukkit.getScheduler().runTaskLater(pl, () -> { for (int cx = (x - R) >> 4; cx <= (x + R) >> 4; cx++) for (int cz = (z - R) >> 4; cz <= (z + R) >> 4; cz++) w.removePluginChunkTicket(cx, cz, pl); }, 20 * 30); } }));
    }
    private void place(Site s, World w, Tpl q, int cx, int surf, int cz, Runnable after) {
        long t0 = System.nanoTime(); s.x = cx; s.z = cz; s.y = surf + 1; s.state = 1; s.rad = q.rad; s.top = q.top; boolean sea = s.t == T.KOPULE; int R = (int) Math.ceil(q.rad), B = 8, o = s.rot;
        // jaký je tu povrch (tráva, písek, sníh…) – půda stavby se mu přizpůsobí
        Map<Material, Integer> cnt = new HashMap<>(); for (int x = -R; x <= R; x += 4) for (int z = -R; z <= R; z += 4) { Material m = w.getBlockAt(cx + x, ground(w, cx + x, cz + z), cz + z).getType(); if (NATURAL.contains(m) || m.name().endsWith("TERRACOTTA")) cnt.merge(m, 1, Integer::sum); }
        Material nat = cnt.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Material.GRASS_BLOCK);
        Material under = switch (nat) { case SAND -> Material.SANDSTONE; case RED_SAND -> Material.RED_SANDSTONE; case GRASS_BLOCK, PODZOL, MYCELIUM, COARSE_DIRT, MOSS_BLOCK, SNOW_BLOCK -> Material.DIRT; default -> nat; };
        int sn = 0, sa = 0; for (int x = -R; x <= R; x += 5) for (int z = -R; z <= R; z += 5) { sa++; if (w.getBlockAt(cx + x, ground(w, cx + x, cz + z) + 1, cz + z).getType() == Material.SNOW) sn++; } boolean snowy = sn * 3 > sa;
        boolean grassy = nat == Material.GRASS_BLOCK || nat == Material.PODZOL || nat == Material.MYCELIUM || nat == Material.DIRT || nat == Material.COARSE_DIRT || nat == Material.MOSS_BLOCK;
        U.BlockQueue.Builder b = pl.queue.builder(w); Map<Integer, Integer> lv = new HashMap<>();
        for (var e : q.level.entrySet()) { int x = (e.getKey() >> 8) - 128, z = (e.getKey() & 255) - 128; lv.put(key(rx(x, z, o), rz(x, z, o)), e.getValue()); }
        for (int x = -R - B; x <= R + B; x++) for (int z = -R - B; z <= R + B; z++) {
            double d = Math.hypot(x, z); if (d > R + B) continue; Integer l = lv.get(key(x, z)); int X = cx + x, Z = cz + z, g = ground(w, X, Z), top = w.getHighestBlockYAt(X, Z, HeightMap.WORLD_SURFACE), to;
            if (l != null) to = s.y + l; else { double k = Math.max(0, Math.min(1, (d - R + 1) / B)); k = k * k * (3 - 2 * k); to = (int) Math.round((s.y - 1) * (1 - k) + g * k); }
            Material tm = w.getBlockAt(X, g, Z).getType();
            for (int y = top; y > to; y--) { Material m = w.getBlockAt(X, y, Z).getType(); if (sea && y <= w.getSeaLevel() - 1) { if (m != Material.WATER) b.set(X, y, Z, Material.WATER); } else if (!m.isAir()) { if (l == null && to == g && !m.name().endsWith("_LEAVES") && !m.name().endsWith("_LOG")) continue; b.set(X, y, Z, Material.AIR); } }
            if (to > g) for (int y = g + 1; y < to; y++) b.set(X, y, Z, under);
            if (l == null && to != g) b.set(X, to, Z, NATURAL.contains(tm) && tm != Material.WATER || tm.name().endsWith("TERRACOTTA") ? tm : nat);
            if (snowy && l == null && to != g) b.set(X, to + 1, Z, Material.SNOW);
            if (to > g && w.getBlockAt(X, g, Z).getType() == Material.GRASS_BLOCK) b.set(X, g, Z, Material.DIRT);
        }
        for (int i = 0; i < q.n; i++) { BlockData bd = q.pal[o][q.p[i]]; int X = cx + rx(q.x[i], q.z[i], o), Y = s.y + q.y[i], Z = cz + rz(q.x[i], q.z[i], o);
            if (q.g[i]) { Material m = bd.getMaterial(); int kk = key(q.x[i], q.z[i]); boolean up = q.gtop.getOrDefault(kk, 99) == q.y[i];
                if (snowy && up && q.any.get(kk) == q.y[i]) b.set(X, Y + 1, Z, Material.SNOW); if (m == Material.GRASS_BLOCK && !sea) { b.set(X, Y, Z, !up ? under : nat == Material.SAND || nat == Material.RED_SAND || grassy || nat == Material.SNOW_BLOCK ? nat : Material.GRASS_BLOCK); continue; }
                if ((s.t == T.LEVIATAN || s.t == T.PYRAMIDA) && m == Material.SAND && nat != Material.SAND) { b.set(X, Y, Z, up ? nat : under); continue; }
                if ((s.t == T.LEVIATAN || s.t == T.PYRAMIDA) && m == Material.SANDSTONE) { b.set(X, Y, Z, under); continue; }
                if (m == Material.DIRT && !sea) { b.set(X, Y, Z, under); continue; }
                if (!grassy && !sea && !m.isSolid() && m != Material.DEAD_BUSH && m != Material.AIR) continue; }
            if (bd.getMaterial() == Material.CACTUS && nat != Material.SAND && nat != Material.RED_SAND) continue;
            b.set(X, Y, Z, bd); }
        if (DBG) pl.getLogger().info("STR place " + (System.nanoTime() - t0) / 1000000 + " ms, bloku " + b.entries().size());
        b.submit(() -> { s.state = 2; s.mobs = 0; finish(s, w); save(); pl.getLogger().info("Struktura " + s.id + " stoji na " + s.x + " " + s.y + " " + s.z + " (natoceni " + s.rot * 90 + ")"); if (after != null) after.run();
            if (System.getProperty("ssstr") != null) Bukkit.getScheduler().runTaskLater(pl, () -> MapDump.world(pl, w, s.x, s.z, (int) s.rad + 13, s.y - 10, s.y + s.top + 4, System.getProperty("ssstr") + "/ST_" + s.id + ".txt"), 60); });
    }
    /** truhly, obchodníci, ruda */
    private void finish(Site s, World w) {
        for (int tier = 1; tier <= 2; tier++) for (Location l : marks(s, tier == 1 ? "loot" : "loot2")) { if (!(l.getBlock().getState() instanceof Container c)) { pl.getLogger().warning("Struktura " + s.id + ": chybi truhla " + l.toVector()); continue; }
            c.getPersistentDataContainer().set(U.key("loot_table"), PersistentDataType.STRING, "ss:" + s.t.id + (tier == 2 ? "2" : "")); c.update(); }
        for (Entity e : near(s, 8)) if (e.getScoreboardTags().contains(TAG + ":" + s.id)) e.remove();
        int i = 0; for (Location l : marks(s, "trader")) trader(s, l, s.t == T.STROM ? i++ : s.t == T.PAGODA ? 6 + i++ : 3 + i++);
        for (Location l : marks(s, "trader2")) trader(s, l, s.t == T.ARENA ? 8 : 5);
        for (Location l : marks(s, "krava")) w.spawn(l, MushroomCow.class, c -> { c.addScoreboardTag(TAG + ":" + s.id); if (r.nextInt(5) == 0) c.setVariant(MushroomCow.Variant.BROWN); });
        ore(s);
    }
    private void ore(Site s) { for (Location l : marks(s, "uran")) if (l.getBlock().getType() == Material.STONE || l.getBlock().getType().isAir()) SvItems.place(l.getBlock(), r.nextInt(3) == 0 ? "uran_ore" : "meteorit_ore"); }
    private Collection<Entity> near(Site s, double more) { World w = w(); double a = s.rad + more; return w.getNearbyEntities(new Location(w, s.x, s.y + s.top / 2.0, s.z), a, s.top / 2.0 + 16, a); }

    // ---------------- obchodníci ----------------
    private void trader(Site s, Location at, int kind) {
        String[] nm = {"&a&lBylinkář Šišák", "&6&lLovec Kapradí", "&b&lKnihovnice Listová", "&c&lHoubař Klouzek", "&c&lKuchařka Bedla", "&e&lStarosta Muchomůrka", "&c&lMistr Bambus", "&d&lLampářka Sakura", "&6&lPořadatel her Maximus"};
        Villager.Profession[] pr = {Villager.Profession.CLERIC, Villager.Profession.FLETCHER, Villager.Profession.LIBRARIAN, Villager.Profession.FARMER, Villager.Profession.BUTCHER, Villager.Profession.CARTOGRAPHER, Villager.Profession.TOOLSMITH, Villager.Profession.CLERIC, Villager.Profession.WEAPONSMITH};
        at.getWorld().spawn(at, Villager.class, v -> { v.setProfession(pr[kind]); v.setVillagerType(kind < 3 ? Villager.Type.JUNGLE : kind < 6 ? Villager.Type.SWAMP : kind < 8 ? Villager.Type.TAIGA : Villager.Type.DESERT); v.setVillagerLevel(5); v.setAI(false); v.setInvulnerable(true); v.setPersistent(true); v.setRemoveWhenFarAway(false); v.setCollidable(false);
            v.customName(U.c(nm[kind])); v.setCustomNameVisible(true); v.addScoreboardTag(TAG + ":" + s.id); v.addScoreboardTag(TAG + "_npc"); v.setRotation(r.nextInt(360), 0); v.setRecipes(trades(kind)); });
    }
    private static MerchantRecipe tr(ItemStack out, int max, ItemStack... in) { MerchantRecipe m = new MerchantRecipe(out, 0, max, true, 3, 0f); for (ItemStack i : in) m.addIngredient(i); return m; }
    private static ItemStack em(int n) { return new ItemStack(Material.EMERALD, n); }
    private static ItemStack of(Material m, int n) { return new ItemStack(m, n); }
    private static ItemStack book(Enchantment e, int lv) { ItemStack it = new ItemStack(Material.ENCHANTED_BOOK); var m = (org.bukkit.inventory.meta.EnchantmentStorageMeta) it.getItemMeta(); m.addStoredEnchant(e, lv, true); it.setItemMeta(m); return it; }
    private static List<MerchantRecipe> trades(int k) {
        return new ArrayList<>(switch (k) {
            case 0 -> List.of(tr(em(1), 16, of(Material.SWEET_BERRIES, 24)), tr(of(Material.GOLDEN_CARROT, 6), 12, em(3)), tr(of(Material.HONEY_BOTTLE, 3), 12, em(2)), tr(of(Material.GOLDEN_APPLE, 1), 4, em(12)));
            case 1 -> List.of(tr(em(1), 16, of(Material.STICK, 32)), tr(of(Material.SPECTRAL_ARROW, 16), 12, em(3)), tr(SvItems.item("sling", 1), 2, em(14)), tr(SvItems.item("pebble", 32), 12, em(2)));
            case 2 -> List.of(tr(em(1), 16, of(Material.PAPER, 20)), tr(book(Enchantment.UNBREAKING, 3), 3, em(22), of(Material.BOOK, 1)), tr(book(Enchantment.EFFICIENCY, 4), 3, em(26), of(Material.BOOK, 1)), tr(book(Enchantment.FEATHER_FALLING, 4), 3, em(20), of(Material.BOOK, 1)));
            case 3 -> List.of(tr(em(1), 16, of(Material.RED_MUSHROOM, 12)), tr(em(1), 16, of(Material.BROWN_MUSHROOM, 12)), tr(of(Material.MYCELIUM, 4), 8, em(2)), tr(of(Material.SHROOMLIGHT, 4), 8, em(3)));
            case 4 -> List.of(tr(of(Material.MUSHROOM_STEW, 1), 16, em(1)), tr(of(Material.COOKED_BEEF, 10), 16, em(2)), tr(of(Material.CAKE, 1), 6, em(3)), tr(em(2), 12, of(Material.PUMPKIN, 8)));
            case 6 -> List.of(tr(em(1), 16, of(Material.BAMBOO, 32)), tr(of(Material.CHERRY_SAPLING, 3), 8, em(2)), tr(of(Material.GOLDEN_CARROT, 8), 12, em(4)), tr(book(Enchantment.SWEEPING_EDGE, 3), 3, em(20), of(Material.BOOK, 1)));
            case 7 -> List.of(tr(of(Material.LANTERN, 6), 12, em(1)), tr(of(Material.PINK_PETALS, 16), 12, em(1)), tr(book(Enchantment.SHARPNESS, 4), 3, em(26), of(Material.BOOK, 1)), tr(of(Material.EXPERIENCE_BOTTLE, 4), 12, em(5)));
            case 8 -> List.of(tr(em(1), 16, of(Material.ROTTEN_FLESH, 24)), tr(of(Material.SHIELD, 1), 4, em(3)), tr(of(Material.COOKED_BEEF, 12), 12, em(2)), tr(of(Material.GOLDEN_APPLE, 1), 4, em(12)), tr(book(Enchantment.PROTECTION, 3), 3, em(22), of(Material.BOOK, 1)));
            default -> List.of(tr(SvItems.item("fuel_cell", 1), 4, em(18)), tr(SvItems.item("steel_ingot", 4), 8, em(9)), tr(SvItems.item("titan_ingot", 1), 6, em(10)), tr(SvItems.item("wrench", 1), 2, em(8)), tr(of(Material.ENDER_PEARL, 2), 8, em(5)));
        });
    }

    // ---------------- loot (volá SvLoot pro tabulky "ss:…") ----------------
    static void fill(org.bukkit.inventory.Inventory inv, String table, Random r) {
        boolean big = table.endsWith("2"); String t = table.substring(3).replace("2", ""); List<ItemStack> l = new ArrayList<>();
        switch (t) {
            case "lod" -> { l.add(pick(r, SvItems.item("hull_plate", 2 + r.nextInt(4)), SvItems.item("steel_ingot", 3 + r.nextInt(5)), SvItems.item("titan_ingot", 2 + r.nextInt(3)))); l.add(pick(r, SvItems.item("fuel_cell", 1), SvItems.item("titan_plate", 2), SvItems.item("meteorit_plate", 1 + r.nextInt(2)), SvItems.item("engine", 1), SvItems.item("navigation", 1))); l.add(of(Material.REDSTONE, 6 + r.nextInt(12))); }
            case "observator" -> { l.add(of(Material.AMETHYST_SHARD, 4 + r.nextInt(8))); l.add(pick(r, of(Material.SPYGLASS, 1), book(Enchantment.MENDING, 1), book(Enchantment.LOOTING, 2), of(Material.EXPERIENCE_BOTTLE, 6 + r.nextInt(8)))); l.add(of(Material.GOLD_INGOT, 2 + r.nextInt(5))); l.add(of(Material.LAPIS_LAZULI, 5 + r.nextInt(12))); }
            case "mlyn" -> { l.add(pick(r, SvItems.item("wheel", 1 + r.nextInt(2)), SvItems.item("cable", 3 + r.nextInt(5)), SvItems.item("battery", 1), SvItems.item("sail", 2 + r.nextInt(3)))); l.add(SvItems.item(r.nextBoolean() ? "iron_plate" : "copper_plate", 3 + r.nextInt(5))); l.add(of(Material.BREAD, 4 + r.nextInt(6))); l.add(of(Material.COPPER_INGOT, 6 + r.nextInt(12))); }
            case "strom" -> { l.add(of(Material.GOLDEN_APPLE, 1)); l.add(of(Material.EMERALD, 3 + r.nextInt(7))); l.add(pick(r, of(Material.HONEYCOMB, 6), of(Material.OAK_SAPLING, 6), of(Material.ARROW, 24), of(Material.SADDLE, 1))); l.add(of(Material.GLOW_BERRIES, 6 + r.nextInt(8))); }
            case "leviatan" -> { l.add(of(Material.BONE_BLOCK, 4 + r.nextInt(8))); l.add(of(Material.EMERALD, 2 + r.nextInt(6))); l.add(pick(r, of(Material.CROSSBOW, 1), of(Material.IRON_INGOT, 6), of(Material.GOLD_INGOT, 6), of(Material.TNT, 3))); if (big) { l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); l.add(pick(r, of(Material.TOTEM_OF_UNDYING, 1), book(Enchantment.SHARPNESS, 4), of(Material.NETHERITE_SCRAP, 1))); } }
            case "ledova" -> { l.add(of(Material.BLUE_ICE, 6 + r.nextInt(10))); l.add(of(Material.DIAMOND, 1 + r.nextInt(3))); l.add(pick(r, book(Enchantment.FROST_WALKER, 2), book(Enchantment.PROTECTION, 3), of(Material.EXPERIENCE_BOTTLE, 10))); l.add(of(Material.GOLDEN_CARROT, 5)); }
            case "kopule" -> { l.add(of(Material.PRISMARINE_CRYSTALS, 4 + r.nextInt(8))); l.add(of(Material.GOLD_INGOT, 3 + r.nextInt(6))); l.add(pick(r, of(Material.NAUTILUS_SHELL, 2 + r.nextInt(3)), book(Enchantment.RESPIRATION, 3), book(Enchantment.DEPTH_STRIDER, 3), of(Material.SPONGE, 3))); if (big) { l.add(of(Material.HEART_OF_THE_SEA, 1)); l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); if (r.nextInt(3) == 0) l.add(of(Material.TRIDENT, 1)); } }
            case "houby" -> { l.add(of(Material.MUSHROOM_STEW, 1)); l.add(of(Material.EMERALD, 2 + r.nextInt(4))); l.add(pick(r, of(Material.SHROOMLIGHT, 4), of(Material.GOLDEN_CARROT, 4), of(Material.LEATHER, 6), of(Material.NAME_TAG, 1))); }
            case "krater" -> { l.add(SvItems.item("meteorit_dust", 3 + r.nextInt(5))); l.add(pick(r, SvItems.item("meteorit_plate", 1 + r.nextInt(2)), SvItems.item("uran_dust", 2 + r.nextInt(3)), SvTemple.radPowder(2 + r.nextInt(3)))); l.add(of(Material.AMETHYST_SHARD, 5 + r.nextInt(8))); l.add(of(Material.COOKED_BEEF, 5)); }
            case "kolos" -> { l.add(of(Material.GOLD_INGOT, 4 + r.nextInt(6))); l.add(pick(r, of(Material.EMERALD, 6), of(Material.IRON_INGOT, 8), of(Material.EXPERIENCE_BOTTLE, 8))); if (big) { l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); l.add(pick(r, book(Enchantment.UNBREAKING, 3), of(Material.GOLDEN_APPLE, 2), SvItems.item("hammer", 1))); } }
            case "geoda" -> { l.add(of(Material.AMETHYST_SHARD, 10 + r.nextInt(14))); l.add(of(Material.AMETHYST_CLUSTER, 2 + r.nextInt(4))); l.add(pick(r, of(Material.EXPERIENCE_BOTTLE, 6 + r.nextInt(6)), of(Material.LAPIS_LAZULI, 12), of(Material.QUARTZ, 12))); if (big) { l.add(of(Material.DIAMOND, 3 + r.nextInt(3))); l.add(pick(r, book(Enchantment.MENDING, 1), book(Enchantment.FORTUNE, 3), SvItems.item("titan_ingot", 3))); } }
            case "pagoda" -> { l.add(of(Material.BAMBOO, 12 + r.nextInt(12))); l.add(of(Material.EMERALD, 3 + r.nextInt(5))); l.add(pick(r, of(Material.GOLDEN_CARROT, 6), book(Enchantment.LOOTING, 2), of(Material.NAME_TAG, 1))); if (big) { l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); l.add(pick(r, book(Enchantment.SHARPNESS, 5), of(Material.ENCHANTED_GOLDEN_APPLE, 1), book(Enchantment.SWEEPING_EDGE, 3))); } }
            case "arena" -> { l.add(of(Material.IRON_INGOT, 5 + r.nextInt(8))); l.add(of(Material.COOKED_BEEF, 5 + r.nextInt(6))); l.add(pick(r, of(Material.SHIELD, 1), of(Material.IRON_CHESTPLATE, 1), of(Material.ARROW, 32), of(Material.CROSSBOW, 1))); if (big) { l.add(of(Material.GOLD_BLOCK, 1 + r.nextInt(2))); l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); l.add(pick(r, of(Material.GOLDEN_APPLE, 3), of(Material.TOTEM_OF_UNDYING, 1), book(Enchantment.PROTECTION, 4))); } }
            case "dum" -> { l.add(of(Material.COBWEB, 2 + r.nextInt(4))); l.add(of(Material.BONE, 4 + r.nextInt(8))); l.add(pick(r, of(Material.BOOK, 6), of(Material.CANDLE, 6), of(Material.ENDER_PEARL, 3), of(Material.PHANTOM_MEMBRANE, 3))); l.add(of(Material.EMERALD, 1 + r.nextInt(5))); if (big) { l.add(of(Material.DIAMOND, 2 + r.nextInt(3))); l.add(pick(r, of(Material.TOTEM_OF_UNDYING, 1), book(Enchantment.SOUL_SPEED, 3), of(Material.NETHERITE_SCRAP, 1))); } }
            case "pyramida" -> { l.add(of(Material.GOLD_INGOT, 5 + r.nextInt(8))); l.add(of(Material.LAPIS_LAZULI, 6 + r.nextInt(10))); l.add(pick(r, of(Material.GOLDEN_HELMET, 1), of(Material.SADDLE, 1), of(Material.EXPERIENCE_BOTTLE, 8))); if (big) { l.add(of(Material.GOLD_BLOCK, 2 + r.nextInt(2))); l.add(of(Material.DIAMOND, 3 + r.nextInt(3))); l.add(pick(r, of(Material.ENCHANTED_GOLDEN_APPLE, 1), book(Enchantment.UNBREAKING, 3), of(Material.NETHERITE_SCRAP, 1))); } }
            default -> { }
        }
        Trimy.site(l, t, big, r);
        String arm = SvArms.forSite(t); if (arm != null && r.nextInt(big ? 3 : 14) == 0) l.add(SvItems.item(arm, 1));   // zbraň téhle stavby
        List<Integer> free = new ArrayList<>(); for (int i = 0; i < inv.getSize(); i++) free.add(i); Collections.shuffle(free, r); int i = 0;
        for (ItemStack it : l) if (it != null) inv.setItem(free.get(i++), it);
    }
    private static ItemStack pick(Random r, ItemStack... a) { return a[r.nextInt(a.length)]; }

    // ---------------- běh: objevení, hlídky, mlýn, bossové ----------------
    private static SvStructures I; { I = this; }
    /** nejbližší stavby pro radar v mobilu: {název, x, z} */
    static List<Object[]> near(Location l, int n) { List<Site> s = new ArrayList<>(); if (I != null) for (Site q : I.sites) if (q.state != 3) s.add(q); s.sort(Comparator.comparingDouble(q -> Math.hypot(q.x - l.getX(), q.z - l.getZ()))); List<Object[]> o = new ArrayList<>(); for (Site q : s.subList(0, Math.min(n, s.size()))) o.add(new Object[]{q.t.title.replaceAll("&.|[^\\p{L}\\p{N} ]", "").strip(), q.x, q.z}); return o; }
    private Site at(Location l) { return at(l, 0); }
    private Site at(Location l, double more) {
        if (l.getWorld() == null || !SvSurvival.SURV.equals(l.getWorld().getName())) return null;
        for (Site s : sites) if (s.state >= 1 && s.state < 3 && Math.abs(l.getX() - s.x) <= s.rad + more && Math.hypot(l.getX() - s.x, l.getZ() - s.z) <= s.rad + more && l.getY() >= s.y - 10 && l.getY() <= s.y + s.top + 6 + more) return s;
        return null;
    }
    private void tick() {
        World w = w(); if (w == null) return; long now = System.currentTimeMillis(); List<Player> ps = w.getPlayers(); rage();
        for (Site s : sites) {
            double dm = 1e9; for (Player p : ps) dm = Math.min(dm, Math.hypot(p.getLocation().getX() - s.x, p.getLocation().getZ() - s.z));
            if (s.state == 0 && dm < 230 && now - s.tried > 60_000) { s.tried = now; boolean busy = false; for (Site o : sites) if (o.state == 1) busy = true; if (!busy) tryBuild(s); continue; }
            if (s.state != 2) continue;
            if (dm < 140 && s.t == T.MLYN) sails(s, w); else if (s.sails != null) { s.sails.remove(); s.sails = null; }
            if (dm > s.rad + 45) { if (s.fight != null) stop(s, false); continue; }
            for (Player p : ps) if (at(p.getLocation(), 4) == s) seen(p, s);
            if (now > s.mobs && dm < s.rad + 8) { s.mobs = now + 20 * 60_000L; guards(s, w); ore(s); save(); }
            if (s.t == T.LEDOVA && s.fight == null && now > s.boss && !led.busy(s)) for (Location l : marks(s, "boss")) for (Player p : ps) if (p.getGameMode() != GameMode.SPECTATOR && p.getLocation().distanceSquared(l) < 6.5 * 6.5) { fight(s, l); break; }
            if (s.fight != null) bossTick(s, w);
        }
    }
    private void seen(Player p, Site s) {
        String v = p.getPersistentDataContainer().getOrDefault(SEEN, PersistentDataType.STRING, ""); Set<String> all = new LinkedHashSet<>(List.of(v.split(","))); all.remove("");
        if (!all.add(s.t.id)) return;
        p.getPersistentDataContainer().set(SEEN, PersistentDataType.STRING, String.join(",", all));
        U.title(p, s.t.title, s.t.hint); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f); p.giveExp(120);
        U.msg(p, "&eObjevil jsi: " + s.t.title + " &7(" + all.size() + "/" + T.values().length + ")");
        if (all.size() == T.values().length) { for (ItemStack it : List.of(of(Material.NETHERITE_INGOT, 1), SvItems.item("titan_ingot", 8), of(Material.DIAMOND, 5))) p.getInventory().addItem(it).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x));
            Bukkit.broadcast(U.c("&6&l★ &e" + p.getName() + " &7našel všech &e10 staveb &7světa SquareStar!")); }
    }
    private static final ItemStack SAILS = new ItemStack(Material.PAPER); static { var m = SAILS.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "mlyn_kridla")); SAILS.setItemMeta(m); }
    private void sails(Site s, World w) {
        if (s.sails == null || !s.sails.isValid()) {
            List<Location> l = marks(s, "kridla"); if (l.isEmpty() || !l.get(0).isChunkLoaded()) return; Location c = l.get(0).add(0, .5, 0); c.setYaw(s.rot * 90f);
            for (Entity e : c.getNearbyEntities(2, 2, 2)) if (e.getScoreboardTags().contains(TAG + "_sail")) e.remove();
            s.sails = w.spawn(c, ItemDisplay.class, d -> { d.setItemStack(SAILS); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setPersistent(false); d.setViewRange(3f); d.setDisplayWidth(32); d.setDisplayHeight(32); d.addScoreboardTag(TAG + "_sail"); d.setTransformation(rot(s.ang)); });
            return;
        }
        s.ang += (float) (Math.PI / 9); s.sails.setInterpolationDelay(0); s.sails.setInterpolationDuration(20); s.sails.setTransformation(rot(s.ang));
        if (r.nextInt(5) == 0) w.playSound(s.sails.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 0.5f, 0.5f);
    }
    private static org.bukkit.util.Transformation rot(float a) { return new org.bukkit.util.Transformation(new Vector3f(), new Quaternionf().rotateZ(a), new Vector3f(10f, 10f, 10f), new Quaternionf()); }

    /** strážní golemové útočí na hráče (obyčejný golem by si jich nevšímal) */
    private final Set<UUID> angry = new HashSet<>();
    private void rage() { angry.removeIf(id -> { if (!(Bukkit.getEntity(id) instanceof IronGolem g) || g.isDead()) return true; Player t = null; double bd = 14 * 14; for (Player p : g.getWorld().getPlayers()) { double d = p.getLocation().distanceSquared(g.getLocation()); if (d < bd && p.getGameMode() == GameMode.SURVIVAL && !p.isDead()) { bd = d; t = p; } } if (g.getTarget() != t) g.setTarget(t); return false; }); }
    private void guards(Site s, World w) {
        if (DBG) Bukkit.getScheduler().runTaskLater(pl, () -> { int n = 0; for (Entity e : near(s, 20)) if (e.getPersistentDataContainer().has(MOB)) n++; pl.getLogger().info("STR hlidky " + s.id + " " + n); }, 60);
        for (Entity e : near(s, 20)) if (s.id.equals(e.getPersistentDataContainer().get(MOB, PersistentDataType.STRING))) e.remove();
        List<Location> posts = marks(s, "mob");
        if (posts.isEmpty() && s.t != T.KOPULE) for (int i = 0, k = 0; i < 24 && k < (s.t == T.HOUBY ? 3 : 4); i++) {   // stavby bez pevných stanovišť: hlídka obchází venku kolem
            double an = r.nextDouble() * Math.PI * 2, d = s.rad * (.62 + r.nextDouble() * .3); int x = s.x + (int) (Math.cos(an) * d), z = s.z + (int) (Math.sin(an) * d), y = ground(w, x, z) + 1;
            Block f = w.getBlockAt(x, y, z); if (Math.abs(y - s.y) > 4 || f.isLiquid() || f.getType().isSolid() || !f.getRelative(0, 1, 0).isPassable()) continue; posts.add(f.getLocation().add(.5, 0, .5)); k++; }
        String arm = SvArms.forSite(s.t.id);
        for (Location l : posts) {
            LivingEntity m = switch (s.t) {
                case LOD -> w.spawn(l, Zombie.class, z -> { suit(z, "&f☠ Ztracený člen posádky", 34, 5); z.setAdult(); z.getEquipment().setHelmet(new ItemStack(Material.GLASS)); z.getEquipment().setChestplate(leather(Color.fromRGB(0xF0F0F0))); z.getEquipment().setLeggings(leatherL(Color.fromRGB(0xD62828))); });
                case LEVIATAN -> w.spawn(l, Vindicator.class, z -> { suit(z, "&6☠ Pouštní bandita", 30, 5); z.setCanJoinRaid(false); });
                case LEDOVA -> w.spawn(l, Stray.class, z -> { suit(z, "&b☠ Ledový strážný", 30, 5); z.addScoreboardTag(Kostra.TAG); });
                case OBSERVATOR -> w.spawn(l, Stray.class, z -> { suit(z, "&9☠ Hvězdný učenec", 30, 5); Color c = Color.fromRGB(0x24346B); z.getEquipment().setHelmet(leatherH(c)); z.getEquipment().setChestplate(leather(c)); z.getEquipment().setLeggings(leatherL(c)); });
                case MLYN -> w.spawn(l, IronGolem.class, z -> { suit(z, "&7⚙ Splašený stroj", 60, 6); attr(z, Attribute.SCALE, .75); z.setPlayerCreated(false); angry.add(z.getUniqueId()); });
                case STROM -> w.spawn(l, Bogged.class, z -> { suit(z, "&a☠ Lesní strážce", 32, 5); Color c = Color.fromRGB(0x3E7A2C); z.getEquipment().setChestplate(leather(c)); z.getEquipment().setHelmet(new ItemStack(Material.FLOWERING_AZALEA)); });
                case HOUBY -> w.spawn(l, Bogged.class, z -> { suit(z, "&c☠ Houbový skřet", 24, 4); attr(z, Attribute.SCALE, .7); z.getEquipment().setHelmet(new ItemStack(Material.RED_MUSHROOM_BLOCK)); z.getEquipment().setChestplate(leather(Color.fromRGB(0xF1E3C4))); });
                case PAGODA -> w.spawn(l, WitherSkeleton.class, z -> { suit(z, "&c☠ Samuraj stínů", 40, 6); Color c = Color.fromRGB(0x8E1B22); z.getEquipment().setHelmet(new ItemStack(Material.IRON_HELMET)); z.getEquipment().setChestplate(leather(c)); z.getEquipment().setLeggings(leatherL(c)); });
                case KOLOS -> w.spawn(l, Skeleton.class, z -> { suit(z, "&2☠ Kamenný válečník", 38, 6); z.getEquipment().setHelmet(new ItemStack(Material.MOSSY_COBBLESTONE)); z.getEquipment().setChestplate(leather(Color.fromRGB(0x8B8F8A))); z.getEquipment().setLeggings(leatherL(Color.fromRGB(0x5E8A3C))); });
                case GEODA -> w.spawn(l, Skeleton.class, z -> { suit(z, "&d☠ Krystalový strážce", 32, 5); Color c = Color.fromRGB(0xB266FF); z.getEquipment().setChestplate(leather(c)); z.getEquipment().setLeggings(leatherL(c)); z.getEquipment().setHelmet(new ItemStack(Material.AMETHYST_BLOCK)); });
                case ARENA -> w.spawn(l, Zombie.class, z -> { suit(z, "&6☠ Gladiátor", 44, 7); z.setAdult(); z.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET)); z.getEquipment().setChestplate(leather(Color.fromRGB(0x9A3B1E))); z.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD)); z.getEquipment().setItemInOffHand(new ItemStack(Material.SHIELD)); z.getEquipment().setItemInMainHandDropChance(0); z.getEquipment().setItemInOffHandDropChance(0); });
                case DUM -> w.spawn(l, Zombie.class, z -> { suit(z, "&7👻 Duch domu", 26, 5); z.setAdult(); z.setInvisible(true); z.setSilent(true); z.getEquipment().setHelmet(new ItemStack(Material.CARVED_PUMPKIN)); z.getEquipment().setChestplate(leather(Color.fromRGB(0xF4F4FF))); });
                case PYRAMIDA -> w.spawn(l, Husk.class, z -> { suit(z, "&e☠ Mumie", 38, 6); z.setAdult(); z.getEquipment().setHelmet(leatherH(Color.fromRGB(0xE8DDB5))); z.getEquipment().setChestplate(leather(Color.fromRGB(0xE8DDB5))); z.getEquipment().setLeggings(leatherL(Color.fromRGB(0xE8DDB5))); });
                default -> w.spawn(l, Zombie.class, z -> { suit(z, "&a☢ Ozářený hlídač", 40, 7); z.setAdult(); z.getEquipment().setChestplate(leather(Color.fromRGB(0x7CFF4F))); z.getEquipment().setHelmet(leatherH(Color.fromRGB(0x7CFF4F))); z.setGlowing(true); });
            };
            Mob q = (Mob) m; q.addScoreboardTag(Kostra.TAG); q.setGlowing(false); String look = switch (s.t) { case LOD -> "posadka"; case LEVIATAN -> "bandita"; case LEDOVA -> "ledovak"; case OBSERVATOR -> "hvezdar"; case MLYN -> "stroj"; case STROM -> "lesni"; case HOUBY -> "skritek"; case PAGODA -> "samuraj"; case KOLOS -> "kamenak"; case GEODA -> "krystalak"; case ARENA -> "gladiator"; case DUM -> "duch"; case PYRAMIDA -> "mumie"; case KOPULE -> "potapec"; default -> "ozareny"; };
            Kostra.dress(q, look, s.t == T.HOUBY ? .95f : s.t == T.PAGODA ? 1.1f : 1.02f);
            if (!Kostra.has(q)) if (arm != null && !(m instanceof Pillager) && m.getEquipment() != null) { m.getEquipment().setItemInMainHand(SvArms.prop(arm)); m.getEquipment().setItemInMainHandDropChance(0); }   // v ruce drží zbraň své stavby
            m.getPersistentDataContainer().set(MOB, PersistentDataType.STRING, s.id); m.setPersistent(false);
        }
        for (Location l : marks(s, "voda")) { Drowned deep = w.spawn(l, Drowned.class, z -> { suit(z, "&3☠ Hlídač hlubin", 34, 6); z.setAdult(); if (r.nextInt(3) == 0) z.getEquipment().setItemInMainHand(new ItemStack(Material.TRIDENT)); z.getEquipment().setItemInMainHandDropChance(0); z.getPersistentDataContainer().set(MOB, PersistentDataType.STRING, s.id); z.addScoreboardTag(Kostra.TAG); z.setPersistent(false); }); Kostra.dress(deep, "potapec", 1.02f); }
    }
    private static void suit(LivingEntity m, String name, double hp, double dmg) {
        m.customName(U.c(name)); m.setCustomNameVisible(true); attr(m, Attribute.MAX_HEALTH, hp); m.setHealth(hp); attr(m, Attribute.ATTACK_DAMAGE, dmg); attr(m, Attribute.FOLLOW_RANGE, 24); m.setRemoveWhenFarAway(true);
        if (m.getEquipment() != null) { var q = m.getEquipment(); q.setHelmetDropChance(0); q.setChestplateDropChance(0); q.setLeggingsDropChance(0); q.setBootsDropChance(0); }
    }
    private static void attr(LivingEntity m, Attribute a, double v) { var i = m.getAttribute(a); if (i != null) i.setBaseValue(v); }
    private static ItemStack dye(Material m, Color c) { ItemStack it = new ItemStack(m); var q = (org.bukkit.inventory.meta.LeatherArmorMeta) it.getItemMeta(); q.setColor(c); it.setItemMeta(q); return it; }
    private static ItemStack leather(Color c) { return dye(Material.LEATHER_CHESTPLATE, c); } private static ItemStack leatherL(Color c) { return dye(Material.LEATHER_LEGGINGS, c); } private static ItemStack leatherH(Color c) { return dye(Material.LEATHER_HELMET, c); }
    @EventHandler public void mobDeath(EntityDeathEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(BOSS)) { bossDeath(e); return; }
        if (!e.getEntity().getPersistentDataContainer().has(MOB)) return; e.setDroppedExp(12); if (r.nextInt(2) == 0) e.getDrops().add(em(1 + r.nextInt(2)));
        String id = e.getEntity().getPersistentDataContainer().get(MOB, PersistentDataType.STRING), arm = null; for (Site s : sites) if (s.id.equals(id)) arm = SvArms.forSite(s.t.id);
        if (arm != null && e.getEntity().getKiller() != null && r.nextInt(20) == 0) { e.getDrops().add(SvItems.item(arm, 1)); e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1.3f); }
    }
    @EventHandler public void burn(EntityCombustEvent e) { if (!(e instanceof EntityCombustByEntityEvent) && !(e instanceof EntityCombustByBlockEvent) && (e.getEntity().getPersistentDataContainer().has(MOB) || e.getEntity().getPersistentDataContainer().has(BOSS))) e.setCancelled(true); }

    // ---------------- bossové ----------------
    final LedBoss led;
    private void fight(Site s, Location l) {
        if (s.t == T.LEDOVA) { List<Player> near = new ArrayList<>(); for (Player p : fighters(s)) if (p.getLocation().distanceSquared(l) < 14 * 14) near.add(p); led.start(s, l, near); return; }
        World w = l.getWorld(); boolean ice = s.t == T.LEDOVA; Boss f = new Boss(); s.fight = f;
        LivingEntity e = ice ? w.spawn(l, Stray.class, z -> { suit(z, "&b&l❄ Ledový král", 220, 9); attr(z, Attribute.SCALE, 1.9); z.addScoreboardTag(Kostra.TAG); attr(z, Attribute.MOVEMENT_SPEED, 0.27); })
                : w.spawn(l, IronGolem.class, z -> { suit(z, "&2&l🗿 Strážce kolosu", 300, 14); attr(z, Attribute.SCALE, 1.8); z.addScoreboardTag(Kostra.TAG); z.setPlayerCreated(false); attr(z, Attribute.MOVEMENT_SPEED, 0.27); });
        attr(e, Attribute.KNOCKBACK_RESISTANCE, 1); e.setRemoveWhenFarAway(false); e.setPersistent(false); e.getPersistentDataContainer().set(BOSS, PersistentDataType.STRING, s.id); f.e = e; Kostra.dress((Mob) e, ice ? "kral" : "strazce", ice ? 1.5f : 1.75f); Kostra.act(e, "rev");
        f.bar = BossBar.bossBar(U.c(ice ? "&b&l❄ LEDOVÝ KRÁL" : "&2&l🗿 STRÁŽCE KOLOSU"), 1f, ice ? BossBar.Color.BLUE : BossBar.Color.GREEN, BossBar.Overlay.NOTCHED_10);
        w.playSound(l, ice ? Sound.ENTITY_WITHER_SPAWN : Sound.ENTITY_WARDEN_EMERGE, 1.2f, ice ? 1.6f : 0.7f);
        w.spawnParticle(ice ? Particle.SNOWFLAKE : Particle.EXPLOSION, l.clone().add(0, 1.5, 0), ice ? 120 : 6, 1, 1.5, 1, 0.1);
        for (Player p : fighters(s)) U.title(p, ice ? "&b&l❄ Ledový král" : "&2&l🗿 Strážce se probudil", ice ? "&7Uhni z míst, kde se sype sníh" : "&7Když zvedne ruce, uteč od něj");
    }
    private List<Player> fighters(Site s) { List<Player> l = new ArrayList<>(); World w = w(); for (Player p : w.getPlayers()) if (p.getGameMode() != GameMode.SPECTATOR && !p.isDead() && Math.hypot(p.getLocation().getX() - s.x, p.getLocation().getZ() - s.z) < s.rad + 14 && Math.abs(p.getLocation().getY() - s.y) < 45) l.add(p); return l; }
    private static boolean fighters0(Site s, Player p) { return p.getWorld().getName().equals(SvSurvival.SURV) && Math.hypot(p.getX() - s.x, p.getZ() - s.z) < s.rad + 20; }
    private void stop(Site s, boolean win) {
        Boss f = s.fight; s.fight = null; if (f == null) return; for (Player p : Bukkit.getOnlinePlayers()) { p.hideBossBar(f.bar); if (f.who.contains(p.getUniqueId())) BossHudba.stop(p); } if (!win && f.e != null) f.e.remove();
        for (Entity e : near(s, 20)) if (e instanceof Stray && (s.id + ":m").equals(e.getPersistentDataContainer().get(MOB, PersistentDataType.STRING))) e.remove();
    }
    private void bossTick(Site s, World w) {
        Boss f = s.fight; List<Player> ps = fighters(s);
        if (f.e == null || !f.e.isValid()) { if (f.e == null || !f.e.isDead()) stop(s, false); return; }
        if (ps.isEmpty()) { if (++f.idle > 20) stop(s, false); return; } f.idle = 0; f.tick++;
        double hp = f.e.getHealth() / f.e.getAttribute(Attribute.MAX_HEALTH).getBaseValue(); f.bar.progress((float) Math.max(0, Math.min(1, hp)));
        for (Player p : ps) { p.showBossBar(f.bar); BossHudba.keep(p, "souboj"); f.who.add(p.getUniqueId()); }
        Location me = f.e.getLocation(); ps.sort(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(me))); Player tg = ps.get(0); if (tg.getGameMode() == GameMode.CREATIVE) return;
        if (f.e instanceof Mob m) m.setTarget(tg);
        List<Location> home = marks(s, "boss"); if (!home.isEmpty() && home.get(0).distance(me) > s.rad + 6) f.e.teleport(home.get(0));   // neuteče od stavby
        boolean ice = s.t == T.LEDOVA; int k = f.tick % 9;
        if (ice) {
            if (k == 3) Kostra.act(f.e, "kouzlo"); if (k == 3) for (Player p : ps) for (int i = 0; i < (hp < .5 ? 4 : 2); i++) spike(p.getLocation().add(i == 0 ? 0 : r.nextGaussian() * 2.5, 0, i == 0 ? 0 : r.nextGaussian() * 2.5), f.e);
            if (k == 7 && tg.getLocation().distance(me) < 8) wave(f.e, 6.5, 6, true);
            if (hp < .5 && !f.half) { f.half = true; Kostra.act(f.e, "rev"); for (int i = 0; i < 3; i++) { Location q = me.clone().add(r.nextInt(5) - 2, 0, r.nextInt(5) - 2); if (!q.getBlock().isPassable()) q = me; Stray help = w.spawn(q, Stray.class, z -> { suit(z, "&b☠ Ledový strážný", 24, 4); z.addScoreboardTag(Kostra.TAG); z.setPersistent(false); z.getPersistentDataContainer().set(MOB, PersistentDataType.STRING, s.id + ":m"); }); Kostra.dress(help, "ledovak", 1.02f); }
                for (Player p : ps) U.title(p, "&b❄", "&7Král volá stráž!"); }
        } else {
            if (k == 2 && tg.getLocation().distance(me) < 9) wave(f.e, 7, 9, false);
            if (k == 6 && tg.getLocation().distance(me) > 5) rock(f.e, tg);
            if (hp < .4 && !f.half) { f.half = true; Kostra.act(f.e, "rev"); attr(f.e, Attribute.MOVEMENT_SPEED, 0.34); w.playSound(me, Sound.ENTITY_RAVAGER_ROAR, 1.5f, 0.5f); for (Player p : ps) U.title(p, "&2🗿", "&7Strážce zuří – je rychlejší!"); }
        }
    }
    /** ledový rampouch: vteřinu předem se sype sníh, pak spadne */
    private void spike(Location at, LivingEntity src) {
        World w = at.getWorld(); Location c = at.clone(); int h = 0; while (h < 12 && !c.getBlock().getType().isSolid()) { c.subtract(0, 1, 0); h++; } c.setY(c.getBlockY() + 1.05);
        for (int i = 0; i < 4; i++) Bukkit.getScheduler().runTaskLater(pl, () -> { for (int k = 0; k < 14; k++) { double a = k / 14.0 * Math.PI * 2; w.spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * 1.6, .1, Math.sin(a) * 1.6), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(0x7FD8FF), 1.3f)); } w.spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 3, 0), 8, .6, 1.5, .6, 0); }, i * 6L);
        ItemDisplay d = Kostra.prop(c.clone().add(0, 7, 0), "rampouch_telo", .01f, 5); float turn = r.nextFloat() * 6;   // rampouch nahoře vyroste a pak spadne
        Bukkit.getScheduler().runTaskLater(pl, () -> { d.setInterpolationDelay(0); d.setInterpolationDuration(16); d.setTransformation(new org.bukkit.util.Transformation(new Vector3f(0, 1.2f, 0), new Quaternionf().rotateY(turn), new Vector3f(1.6f), new Quaternionf())); }, 2);
        Bukkit.getScheduler().runTaskLater(pl, () -> d.teleport(c), 22);
        Bukkit.getScheduler().runTaskLater(pl, () -> { d.remove(); w.playSound(c, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f); w.spawnParticle(Particle.BLOCK, c.clone().add(0, .6, 0), 40, .6, .6, .6, 0, Material.PACKED_ICE.createBlockData());
            for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(c) < 2.0 * 2.0) { p.damage(7, src.isValid() ? src : null); p.setFreezeTicks(Math.min(300, p.getFreezeTicks() + 160)); } }, 28);
    }
    private void wave(LivingEntity e, double rad, double dmg, boolean ice) {
        World w = e.getWorld(); Kostra.act(e, "uder"); w.playSound(e.getLocation(), ice ? Sound.ENTITY_PLAYER_HURT_FREEZE : Sound.ENTITY_IRON_GOLEM_ATTACK, 1.4f, 0.5f);
        w.spawnParticle(ice ? Particle.SNOWFLAKE : Particle.CLOUD, e.getLocation().add(0, 3, 0), 30, .5, .5, .5, .02);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!e.isValid()) return; Location l = e.getLocation(); w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, ice ? 1.7f : 0.8f);
            for (double q = 1.5; q <= rad; q += 1.6) for (int k = 0; k < 26; k++) { double a = k / 26.0 * Math.PI * 2; w.spawnParticle(ice ? Particle.SNOWFLAKE : Particle.CAMPFIRE_COSY_SMOKE, l.clone().add(Math.cos(a) * q, .25, Math.sin(a) * q), 1, 0, .1, 0, .01); }
            for (Player p : w.getPlayers()) { double d = p.getLocation().distance(l); if (d > rad || p.getGameMode() == GameMode.SPECTATOR) continue; p.damage(dmg, e); Vector v = p.getLocation().toVector().subtract(l.toVector()).setY(0); if (v.lengthSquared() < .01) v = new Vector(1, 0, 0); p.setVelocity(v.normalize().multiply(1.0).setY(.5)); if (ice) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1)); } }, 16);
    }
    private void rock(LivingEntity e, Player tg) {
        World w = e.getWorld(); Location from = e.getEyeLocation(); w.playSound(from, Sound.ENTITY_IRON_GOLEM_REPAIR, 1f, 0.5f); Kostra.act(e, "hod"); Bukkit.getScheduler().runTaskLater(pl, () -> { if (e.isValid() && tg.isValid() && tg.getWorld() == w) hurl(e, tg); }, 13);
    }
    private void hurl(LivingEntity e, Player tg) {
        World w = e.getWorld(); Location from = e.getEyeLocation();
        FallingBlock f = w.spawn(from, FallingBlock.class, x -> { x.setBlockData(Material.BARRIER.createBlockData()); x.setCancelDrop(true); x.setDropItem(false); x.setPersistent(false); }); ItemDisplay stone = Kostra.prop(from, "balvan_telo", 1.7f, 3); f.addPassenger(stone);
        Vector v = tg.getLocation().toVector().subtract(from.toVector()); double d = v.length(); f.setVelocity(v.multiply(1 / Math.max(6, d) * Math.min(1.6, .35 + d * .055)).setY(.28 + d * .012));
        new org.bukkit.scheduler.BukkitRunnable() { int i; Location last = from; @Override public void run() {
            if (f.isValid()) last = f.getLocation(); boolean hit = !f.isValid() || ++i > 80; for (Player p : w.getPlayers()) if (p.getLocation().add(0, 1, 0).distanceSquared(last) < 3.2) hit = true;
            if (!hit) { if (i % 3 == 0) { stone.setInterpolationDelay(0); stone.setInterpolationDuration(3); stone.setTransformation(new org.bukkit.util.Transformation(new Vector3f(), new Quaternionf().rotateX(i * .3f).rotateZ(i * .13f), new Vector3f(1.7f), new Quaternionf())); } return; } cancel(); stone.remove(); f.remove(); w.spawnParticle(Particle.BLOCK, last, 50, .7, .7, .7, 0, Material.MOSSY_COBBLESTONE.createBlockData()); w.playSound(last, Sound.BLOCK_STONE_BREAK, 1.5f, 0.5f);
            for (Player p : w.getPlayers()) if (p.getLocation().add(0, 1, 0).distanceSquared(last) < 7) p.damage(8, e.isValid() ? e : null); } }.runTaskTimer(pl, 1, 1);
    }
    private void bossDeath(EntityDeathEvent e) {
        String id = e.getEntity().getPersistentDataContainer().get(BOSS, PersistentDataType.STRING); e.getDrops().clear(); e.setDroppedExp(250);
        for (Site s : sites) if (s.id.equals(id) && s.fight != null) { Boss f = s.fight; prize(s, f.who); stop(s, true); save(); }
    }
    /** odměna pro všechny, kdo bojovali; boss se vrátí za hodinu */
    void prize(Site s, Set<UUID> who) {
        { boolean ice = s.t == T.LEDOVA; s.boss = System.currentTimeMillis() + 60 * 60_000L;
            for (UUID u : who) { Player p = Bukkit.getPlayer(u); if (p == null || !SvSurvival.is(p.getWorld())) continue;   // odměna pro každého, kdo bojoval
                List<ItemStack> l = ice ? List.of(of(Material.DIAMOND, 4), SvItems.item("titan_ingot", 3), pick(r, book(Enchantment.PROTECTION, 4), book(Enchantment.SHARPNESS, 5), of(Material.ENCHANTED_GOLDEN_APPLE, 1)))
                        : List.of(of(Material.NETHERITE_SCRAP, 2), of(Material.EMERALD, 16), pick(r, SvItems.item("hammer", 1), of(Material.TOTEM_OF_UNDYING, 1), book(Enchantment.UNBREAKING, 3)));
                for (ItemStack it : l) if (it != null) p.getInventory().addItem(it).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x));
                U.title(p, "&6&l★ Vítězství!", "&7Odměna je v inventáři"); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f); if (ice) p.giveExp(250); }
            save(); }
    }

    // ---------------- klikání: dalekohled, oltář ----------------
    @EventHandler(priority = EventPriority.NORMAL) public void use(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || e.getClickedBlock() == null) return; Material m = e.getClickedBlock().getType();
        if (m != Material.GOLD_BLOCK && m != Material.LODESTONE) return; Site s = at(e.getClickedBlock().getLocation()); if (s == null || s.state != 2) return; Player p = e.getPlayer(); Location c = e.getClickedBlock().getLocation().add(.5, 0, .5);
        if (m == Material.GOLD_BLOCK && s.t == T.OBSERVATOR && marks(s, "dalekohled").stream().anyMatch(l -> l.distanceSquared(c) < 1)) { e.setCancelled(true); look(p, s); }
        if (m == Material.LODESTONE && s.t == T.KOLOS) { e.setCancelled(true); long left = s.boss - System.currentTimeMillis();
            if (s.fight != null) return; if (left > 0) { U.bar(p, "&7💤 Strážce spí ještě &f" + Math.max(1, left / 60000) + " min"); return; }
            ItemStack h = p.getInventory().getItemInMainHand(); if (h.getType() != Material.GOLD_INGOT) { U.bar(p, "&6🗿 Oltář chce &ezlatý ingot &6– vezmi ho do ruky a klikni"); return; }
            h.setAmount(h.getAmount() - 1); c.getWorld().playSound(c, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 0.6f); c.getWorld().spawnParticle(Particle.FLAME, c.clone().add(0, 1.2, 0), 40, .3, .4, .3, .02); long hold = System.currentTimeMillis(); s.boss = hold + 3000;
            Bukkit.getScheduler().runTaskLater(pl, () -> { s.boss = 0; if (s.fight == null) for (Location l : marks(s, "boss")) { int y = ground(l.getWorld(), l.getBlockX(), l.getBlockZ()); l.setY(y + 1); fight(s, l); break; } }, 40); }
    }
    private void look(Player p, Site s) {
        String v = "," + p.getPersistentDataContainer().getOrDefault(SEEN, PersistentDataType.STRING, "") + ","; List<Site> l = new ArrayList<>();
        for (Site o : sites) if (o != s && o.state != 3 && !v.contains("," + o.t.id + ",")) l.add(o);
        if (l.isEmpty()) { U.msg(p, "&b🔭 Všechny stavby už znáš. Jen hvězdy…"); return; }
        l.sort(Comparator.comparingDouble(o -> Math.hypot(o.x - s.x, o.z - s.z))); U.msg(p, "&b🔭 V dálce vidíš:");
        String[] dir = {"jih", "jihozápad", "západ", "severozápad", "sever", "severovýchod", "východ", "jihovýchod"};
        Set<T> one = EnumSet.noneOf(T.class); l.removeIf(o -> !one.add(o.t));   // od každého typu jen ta nejbližší
        for (int i = 0; i < Math.min(3, l.size()); i++) { Site o = l.get(i); double a = Math.toDegrees(Math.atan2(-(o.x - s.x), o.z - s.z)); int k = (int) Math.round(((a % 360) + 360) % 360 / 45) % 8;
            U.msg(p, o.t.title + " &7– " + dir[k] + ", asi &f" + Math.round(Math.hypot(o.x - s.x, o.z - s.z) / 50) * 50 + " bloků &8(X " + o.x + "  Z " + o.z + ")"); }
        p.playSound(p, Sound.ITEM_SPYGLASS_USE, 1f, 1f);
    }

    // ---------------- památky jsou chráněné ----------------
    private boolean no(Player p, Location l) { if (at(l) == null || SvLife.bypass(p)) return false; U.bar(p, "&6🏛 Tahle stavba je památka – nejde rozbít ani zastavět"); return true; }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void brk(BlockBreakEvent e) { String id = SvItems.blockId(e.getBlock()); if (id != null && id.endsWith("_ore")) return; if (no(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void put(BlockPlaceEvent e) { if (no(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucket(PlayerBucketEmptyEvent e) { if (no(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucketF(PlayerBucketFillEvent e) { if (no(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void ignite(BlockIgniteEvent e) { if (at(e.getBlock().getLocation()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void fire(BlockBurnEvent e) { if (at(e.getBlock().getLocation()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> at(b.getLocation()) != null); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boom2(BlockExplodeEvent e) { e.blockList().removeIf(b -> at(b.getLocation()) != null); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void change(EntityChangeBlockEvent e) { if (!(e.getEntity() instanceof Player) && at(e.getBlock().getLocation()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void piston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (at(b.getLocation()) != null) { e.setCancelled(true); return; } }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void fade(BlockFadeEvent e) { if (at(e.getBlock().getLocation()) != null) e.setCancelled(true); }

    // ---------------- příkazy pro adminy ----------------
    /** /ss struktury = seznam; /ss struktura <typ> = postaví před tebou; /ss struktura tp <id> = přenese tě; /ss struktura boss = probudí bosse stavby, ve které stojíš */
    public String cmd(Player p, String[] a) {
        if (a.length > 2 && a[1].equalsIgnoreCase("tp")) { for (Site s : sites) if (s.id.equalsIgnoreCase(a[2])) { World w = w(); int d = (int) s.rad + 4; w.getChunkAtAsync((s.x) >> 4, (s.z - d) >> 4).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> p.teleport(new Location(w, s.x + .5, w.getHighestBlockYAt(s.x, s.z - d) + 1, s.z - d + .5, 0, 0)))); return "&aPřenáším k " + s.id; } return "&cTakovou stavbu neznám. &7/ss struktury"; }
        if (a.length > 1 && a[1].equalsIgnoreCase("boss")) { for (Site s : sites) if ((s.t == T.LEDOVA || s.t == T.KOLOS) && s.state == 2 && fighters(s).contains(p)) { if (s.fight != null || led.busy(s)) return "&cBoss už je vzhůru."; for (Location l : marks(s, "boss")) { if (s.t == T.KOLOS) l.setY(ground(l.getWorld(), l.getBlockX(), l.getBlockZ()) + 1); fight(s, l); return "&aBoss probuzen na " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ(); } } return "&cStoupni si do Ledové pevnosti nebo ke Kamennému kolosu."; }
        if (a.length > 1) { T t = T.of(a[1]); if (t == null) return "&cTypy: &7" + String.join(", ", Arrays.stream(T.values()).map(x -> x.id).toList()); if (!SvSurvival.SURV.equals(p.getWorld().getName())) return "&cStavět jde jen v survivalu.";
            Tpl q = tpl(t); if (q == null) return "&cChybí soubor stavby."; Site s = new Site(); s.id = t.id + "_" + Long.toString(System.currentTimeMillis() % 100000000, 36); s.t = t; s.rot = a.length > 2 ? Math.floorMod(Integer.parseInt(a[2]), 4) : r.nextInt(4);
            int x = p.getLocation().getBlockX(), z = p.getLocation().getBlockZ() + (int) q.rad + 14; World w = p.getWorld(); s.state = 1; sites.add(s); s.x = x; s.z = z;
            chunks(w, x, z, (int) q.rad + 9, () -> { int[] h = new int[1]; String no = check(w, t, q, x, z, h, true); if (no != null) { sites.remove(s); U.msg(p, "&cTady ne: " + no); return; } place(s, w, q, x, h[0], z, () -> U.msg(p, "&aStavba stojí: " + t.title)); });
            return "&7Stavím " + t.title + "&7…"; }
        StringBuilder b = new StringBuilder("&6&l🏛 Stavby v survivalu:"); for (Site s : sites) b.append("\n&e").append(s.id).append(" &7X ").append(s.x).append("  Z ").append(s.z).append(switch (s.state) { case 2 -> " &a✔ stojí"; case 3 -> " &c✖ nehodilo se místo"; case 1 -> " &6staví se"; default -> " &8čeká na hráče"; });
        return b.toString();
    }
    public void shutdown() { for (Site s : sites) { if (s.sails != null) s.sails.remove(); if (s.fight != null) stop(s, false); } if (!sites.isEmpty()) save(); }
}
