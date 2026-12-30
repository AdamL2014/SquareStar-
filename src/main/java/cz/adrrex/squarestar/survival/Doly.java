package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.*;
import org.bukkit.event.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.generator.structure.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;

import java.util.*;

/** Opuštěné doly podle krajiny nad nimi: houbový, ledový, pouštní, džunglový… Každý chunk se upraví jednou. */
public final class Doly implements Listener {
    /** prkna, plot, trám, světlo, podlaha, ozdoby na podlahu */
    private record Styl(String id, Material plank, Material fence, Material log, Material light, Material floor, Material... deco) { }
    private static final Styl
            HOUBY = new Styl("houby", Material.RED_MUSHROOM_BLOCK, Material.MANGROVE_FENCE, Material.MUSHROOM_STEM, Material.SHROOMLIGHT, Material.MYCELIUM, Material.RED_MUSHROOM, Material.BROWN_MUSHROOM),
            LED = new Styl("led", Material.PACKED_ICE, Material.SPRUCE_FENCE, Material.STRIPPED_SPRUCE_LOG, Material.SEA_LANTERN, Material.SNOW_BLOCK, Material.SNOW),
            POUST = new Styl("poust", Material.CUT_SANDSTONE, Material.BIRCH_FENCE, Material.CHISELED_SANDSTONE, Material.OCHRE_FROGLIGHT, Material.SANDSTONE, Material.DEAD_BUSH),
            DZUNGLE = new Styl("dzungle", Material.JUNGLE_PLANKS, Material.JUNGLE_FENCE, Material.STRIPPED_JUNGLE_LOG, Material.VERDANT_FROGLIGHT, Material.MOSS_BLOCK, Material.MOSS_CARPET, Material.FERN, Material.SHORT_GRASS),
            SAKURA = new Styl("sakura", Material.CHERRY_PLANKS, Material.CHERRY_FENCE, Material.STRIPPED_CHERRY_LOG, Material.PEARLESCENT_FROGLIGHT, Material.MOSS_BLOCK, Material.PINK_PETALS, Material.PINK_TULIP),
            BAZINA = new Styl("bazina", Material.MANGROVE_PLANKS, Material.MANGROVE_FENCE, Material.MUDDY_MANGROVE_ROOTS, Material.VERDANT_FROGLIGHT, Material.MUD, Material.MOSS_CARPET),
            TEMNO = new Styl("temno", Material.DARK_OAK_PLANKS, Material.DARK_OAK_FENCE, Material.DARK_OAK_LOG, Material.SHROOMLIGHT, Material.PODZOL, Material.BROWN_MUSHROOM, Material.FERN),
            TAJGA = new Styl("tajga", Material.SPRUCE_PLANKS, Material.SPRUCE_FENCE, Material.SPRUCE_LOG, Material.OCHRE_FROGLIGHT, Material.PODZOL, Material.FERN, Material.BROWN_MUSHROOM),
            SAVANA = new Styl("savana", Material.ACACIA_PLANKS, Material.ACACIA_FENCE, Material.STRIPPED_ACACIA_LOG, Material.OCHRE_FROGLIGHT, Material.COARSE_DIRT, Material.SHORT_GRASS),
            MORE = new Styl("more", Material.PRISMARINE_BRICKS, Material.WARPED_FENCE, Material.DARK_PRISMARINE, Material.SEA_LANTERN, Material.PRISMARINE),
            BLEDY = new Styl("bledy", Material.PALE_OAK_PLANKS, Material.PALE_OAK_FENCE, Material.PALE_OAK_LOG, Material.PEARLESCENT_FROGLIGHT, Material.PALE_MOSS_BLOCK, Material.PALE_MOSS_CARPET),
            BADLANDS = new Styl("badlands", Material.ORANGE_TERRACOTTA, Material.DARK_OAK_FENCE, Material.STRIPPED_DARK_OAK_LOG, Material.OCHRE_FROGLIGHT, Material.RED_SANDSTONE),
            BRIZA = new Styl("briza", Material.BIRCH_PLANKS, Material.BIRCH_FENCE, Material.BIRCH_LOG, Material.PEARLESCENT_FROGLIGHT, Material.MOSS_BLOCK, Material.SHORT_GRASS, Material.LILY_OF_THE_VALLEY),
            JESKYNE = new Styl("jeskyne", Material.OAK_PLANKS, Material.OAK_FENCE, Material.STRIPPED_OAK_LOG, Material.OCHRE_FROGLIGHT, Material.MOSS_BLOCK, Material.MOSS_CARPET);
    static Styl styl(String b) {
        if (b.contains("mushroom")) return HOUBY; if (b.contains("snowy") || b.contains("ice") || b.contains("frozen") || b.contains("jagged")) return LED;
        if (b.contains("desert") || b.contains("beach")) return POUST; if (b.contains("jungle")) return DZUNGLE; if (b.contains("cherry")) return SAKURA;
        if (b.contains("swamp")) return BAZINA; if (b.contains("pale")) return BLEDY; if (b.contains("dark_forest")) return TEMNO; if (b.contains("taiga") || b.contains("grove")) return TAJGA;
        if (b.contains("savanna")) return SAVANA; if (b.contains("ocean")) return MORE; if (b.contains("badlands")) return BADLANDS; if (b.contains("birch")) return BRIZA; return JESKYNE;
    }
    private static final Set<Material> ROCK = EnumSet.of(Material.STONE, Material.DEEPSLATE, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF, Material.DIRT, Material.GRAVEL);
    private final SquareStar pl; private final NamespacedKey done = U.key("sv_dul");
    private final ArrayDeque<long[]> queue = new ArrayDeque<>(); private final Set<Long> waiting = new HashSet<>();

    public Doly(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::next, 60, 2);
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w != null) for (Chunk c : w.getLoadedChunks()) add(c); }
    @EventHandler public void load(ChunkLoadEvent e) { if (SvSurvival.SURV.equals(e.getWorld().getName())) add(e.getChunk()); }
    private void add(Chunk c) { if (!c.getPersistentDataContainer().has(done) && waiting.add(c.getChunkKey())) queue.add(new long[]{c.getX(), c.getZ()}); }

    private void next() {
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w == null) return; long t0 = System.nanoTime();
        while (!queue.isEmpty() && System.nanoTime() - t0 < 3_000_000) {
            long[] q = queue.poll(); int cx = (int) q[0], cz = (int) q[1]; waiting.remove(Chunk.getChunkKey(cx, cz));
            if (!w.isChunkLoaded(cx, cz)) continue;
            Chunk c = w.getChunkAt(cx, cz); if (c.getPersistentDataContainer().has(done)) continue;
            c.getPersistentDataContainer().set(done, PersistentDataType.BYTE, (byte) 1);
            for (Structure s : new Structure[]{Structure.MINESHAFT, Structure.MINESHAFT_MESA}) for (GeneratedStructure g : c.getStructures(s)) theme(w, c, g);
        }
    }
    private void theme(World w, Chunk c, GeneratedStructure g) {
        BoundingBox all = g.getBoundingBox(); Styl st = styl(w.vanillaBiomeProvider().getBiome(w, (int) all.getCenterX(), 72, (int) all.getCenterZ()).getKey().getKey());
        int x0 = c.getX() << 4, z0 = c.getZ() << 4; Set<Block> seen = new HashSet<>(); int n = 0;
        for (StructurePiece pc : g.getPieces()) {
            BoundingBox b = pc.getBoundingBox();
            int ax = Math.max(x0, (int) b.getMinX()), bx = Math.min(x0 + 15, (int) Math.ceil(b.getMaxX())), az = Math.max(z0, (int) b.getMinZ()), bz = Math.min(z0 + 15, (int) Math.ceil(b.getMaxZ()));
            for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) for (int y = Math.max(w.getMinHeight() + 1, (int) b.getMinY() - 1); y <= (int) Math.ceil(b.getMaxY()); y++) {
                Block k = w.getBlockAt(x, y, z); if (!seen.add(k)) continue; Material m = k.getType(), to = null; int h = Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, 100);
                if (m == Material.OAK_PLANKS || m == Material.DARK_OAK_PLANKS) to = h < 14 && k.getRelative(BlockFace.DOWN).getType().isAir() && !k.getRelative(BlockFace.UP).getType().isAir() ? st.light : st.plank;
                else if (m == Material.OAK_FENCE || m == Material.DARK_OAK_FENCE) to = st.fence;
                else if (m == Material.OAK_LOG || m == Material.DARK_OAK_LOG) to = st.log;
                else if (ROCK.contains(m) && h < 45 && k.getRelative(BlockFace.UP).getType().isAir()) to = st.floor;
                if (to == null || to == m) continue;
                BlockData old = k.getBlockData(), d = to.createBlockData();
                if (old instanceof MultipleFacing a && d instanceof MultipleFacing f && to == st.fence) for (BlockFace q : a.getFaces()) if (f.getAllowedFaces().contains(q)) f.setFace(q, true);
                if (old instanceof Orientable a && d instanceof Orientable o) o.setAxis(a.getAxis());
                k.setBlockData(d, false); n++;
                if (to == st.floor && st.deco.length > 0 && h < 9) { Block up = k.getRelative(BlockFace.UP); BlockData dd = st.deco[h % st.deco.length].createBlockData(); if (up.canPlace(dd)) up.setBlockData(dd, false); }
            }
        }
        if (n > 0 && System.getProperty("ssdebug") != null) pl.getLogger().info("DUL " + st.id + " " + n + " bloku v " + x0 + " " + z0 + " y " + (int) all.getMinY() + "-" + (int) all.getMaxY());
    }
}
