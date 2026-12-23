package cz.adrrex.squarestar.survival;
import org.bukkit.Tag;
import org.bukkit.Material;

import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.Random;

/** Generátory planet a rudy do survivalu. */
public final class Gen {
    private Gen() {}

    /** společný základ: terén z šumu + krátery */
    abstract static class Planet extends ChunkGenerator {
        abstract int base(); abstract double amp();
        abstract Material top(Random r); abstract Material mid(Random r); abstract Material deep(Random r);
        abstract String ore(); abstract double oreChance();
        Material liquid() { return null; } int liquidY() { return -999; }
        private SimplexOctaveGenerator noise;
        double height(WorldInfo w, int x, int z) {
            if (noise == null) { noise = new SimplexOctaveGenerator(w.getSeed(), 4); noise.setScale(1 / 90.0); }
            double h = base() + noise.noise(x, z, 0.5, 0.5, true) * amp();
            // krátery: pravidelná síť 48×48, v každé buňce jeden kráter (náhodná poloha a velikost)
            int cx = Math.floorDiv(x, 48), cz = Math.floorDiv(z, 48);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                Random r = new Random(w.getSeed() ^ ((cx + dx) * 341873128712L + (cz + dz) * 132897987541L));
                if (r.nextInt(3) == 0) continue;
                double kx = (cx + dx) * 48 + 8 + r.nextInt(32), kz = (cz + dz) * 48 + 8 + r.nextInt(32), rad = 5 + r.nextInt(13);
                double d = Math.hypot(x - kx, z - kz) / rad;
                if (d < 1) h -= (1 - d * d) * rad * 0.45;
                else if (d < 1.35) h += (1.35 - d) * rad * 0.35;   // val kolem kráteru
            }
            // místo pro přistávací rampu kolem 0,0 je rovné
            double pd = Math.hypot(x, z); if (pd < 14) h = base(); else if (pd < 24) h = base() + (h - base()) * (pd - 14) / 10;
            return h;
        }
        @Override public void generateNoise(WorldInfo w, Random rnd, int cx, int cz, ChunkData d) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z, h = (int) Math.round(height(w, wx, wz));
                d.setBlock(x, w.getMinHeight(), z, Material.BEDROCK);
                for (int y = w.getMinHeight() + 1; y <= h; y++) d.setBlock(x, y, z, y == h ? top(rnd) : y > h - 4 ? mid(rnd) : deep(rnd));
                if (liquid() != null) for (int y = h + 1; y <= liquidY(); y++) d.setBlock(x, y, z, liquid());
            }
        }
        @Override public List<BlockPopulator> getDefaultPopulators(org.bukkit.World w) { return List.of(new OrePop(ore(), oreChance(), -40, 120)); }
        @Override public boolean shouldGenerateCaves() { return false; }
        @Override public boolean shouldGenerateDecorations() { return false; }
        @Override public boolean shouldGenerateMobs() { return false; }
        @Override public boolean shouldGenerateStructures() { return false; }
    }

    /** Měsíc: šedý prach, hodně kráterů, meteoritová ruda */
    public static final class Moon extends Planet {
        int base() { return 70; } double amp() { return 6; }
        Material top(Random r) { return r.nextInt(5) == 0 ? Material.LIGHT_GRAY_CONCRETE_POWDER : Material.WHITE_CONCRETE_POWDER; }
        Material mid(Random r) { return r.nextBoolean() ? Material.ANDESITE : Material.SMOOTH_STONE; }
        Material deep(Random r) { return r.nextInt(4) == 0 ? Material.TUFF : Material.STONE; }
        String ore() { return "meteorit_ore"; } double oreChance() { return 0.012; }
        @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) { return fixed(Biome.THE_VOID); }
    }
    /** Venuše: oranžová skála, lávová jezera, uran */
    public static final class Venus extends Planet {
        int base() { return 64; } double amp() { return 14; }
        Material top(Random r) { return r.nextInt(6) == 0 ? Material.MAGMA_BLOCK : Material.ORANGE_TERRACOTTA; }
        Material mid(Random r) { return r.nextBoolean() ? Material.RED_TERRACOTTA : Material.TERRACOTTA; }
        Material deep(Random r) { return r.nextInt(3) == 0 ? Material.BASALT : Material.BLACKSTONE; }
        String ore() { return "uran_ore"; } double oreChance() { return 0.01; }
        @Override Material liquid() { return Material.LAVA; } @Override int liquidY() { return 56; }
        @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) { return fixed(Biome.BASALT_DELTAS); }
    }
    /** vesmírná stanice: prázdný vesmír (stanici staví Sv) */
    public static final class Void extends ChunkGenerator {
        @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) { return fixed(Biome.THE_VOID); }
    }
    static BiomeProvider fixed(Biome b) {
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo w, int x, int y, int z) { return b; }
            @Override public List<Biome> getBiomes(WorldInfo w) { return List.of(b); }
        };
    }

    /** rozmístí vlastní rudu do kamene */
    /** Prameny na horách: pár zdrojů vody vysoko, odkud voda steče dolů údolím (vanilla fyzika vody). */
    public static final class SpringPop extends BlockPopulator {
        private final Rivers rivers; SpringPop(Rivers rivers) { this.rivers = rivers; }
        @Override public void populate(org.bukkit.generator.WorldInfo wi, java.util.Random rnd, int cx, int cz, org.bukkit.generator.LimitedRegion lr) {
            if (rnd.nextInt(5) != 0) return;
            int x = cx * 16 + 4 + rnd.nextInt(8), z = cz * 16 + 4 + rnd.nextInt(8);
            for (int y = 318; y >= 100; y--) {
                var m = lr.getType(x, y, z);
                if (m.isAir()) continue;
                if (m == org.bukkit.Material.WATER || m == org.bukkit.Material.ICE || m == org.bukkit.Material.PACKED_ICE || m == org.bukkit.Material.LAVA) return;
                if (m == org.bukkit.Material.SNOW) { y--; }
                if (y < 110 || !lr.isInRegion(x, y + 1, z) || !lr.getType(x, y + 1, z).isAir()) return;
                lr.setType(x, y, z, org.bukkit.Material.WATER);
                stream(lr, x, y, z);   // potůček: voda stéká z pramene z kopce dolů
                final String wn = wi.getName(); final int fx = x, fy = y, fz = z;
                var plug = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(Gen.class); if (!plug.isEnabled()) return;   // svět se dogenerovává i během vypínání serveru
                org.bukkit.Bukkit.getScheduler().runTaskLater(plug, () -> {
                    var w = org.bukkit.Bukkit.getWorld(wn); if (w == null || !w.isChunkLoaded(fx >> 4, fz >> 4)) return;
                    var b = w.getBlockAt(fx, fy, fz); if (b.getType() != org.bukkit.Material.WATER) return;
                    b.setType(org.bukkit.Material.AIR, false); b.setType(org.bukkit.Material.WATER, true); rivers.spring(w, fx, fy, fz); }, 60L);
                return;
            }
        }
    }
    /** potůček z pramene: chamtivě po svahu dolů (max 40 bloků, jen uvnitř povolené oblasti), každý krok je vodní blok v terénu */
    private static void stream(org.bukkit.generator.LimitedRegion lr, int x, int y, int z) {
        java.util.Set<Long> seen = new java.util.HashSet<>(); seen.add(((long) x << 32) ^ (z & 0xffffffffL));
        int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int step = 0; step < 40; step++) {
            int bx = x, bz = z, by = Integer.MAX_VALUE;
            for (int[] o : d) { int nx = x + o[0], nz = z + o[1];
                if (!seen.add(((long) nx << 32) ^ (nz & 0xffffffffL)) ) continue;
                int sy = -1; for (int yy = y; yy >= y - 10; yy--) { if (!lr.isInRegion(nx, yy, nz)) { sy = -2; break; }
                    var m = lr.getType(nx, yy, nz); var up = lr.getType(nx, yy + 1, nz);
                    if (m == org.bukkit.Material.WATER) { return; }   // dotekli jsme existující vodu – hotovo
                    if (!m.isAir() && up.isAir()) { sy = yy; break; } }
                if (sy < 0) { if (sy == -2) return; continue; }
                if (sy < by) { by = sy; bx = nx; bz = nz; } }
            if (by == Integer.MAX_VALUE) return;
            lr.setType(bx, by, bz, org.bukkit.Material.WATER);
            x = bx; y = by; z = bz; }
    }
    /** Skalnaté hory: vysoko a na prudkých svazích není tráva, ale holá skála (kámen, andezit, tuf), nahoře sníh. */
    public static final class RockPop extends BlockPopulator {
        @Override public void populate(WorldInfo wi, Random r, int cx, int cz, LimitedRegion lr) {
            int[][] h = new int[18][18];
            for (int x = -1; x <= 16; x++) for (int z = -1; z <= 16; z++) h[x + 1][z + 1] = top(lr, cx * 16 + x, cz * 16 + z);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int y = h[x + 1][z + 1]; if (y < 0) continue;
                int slope = 0; for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int n = h[x + 1 + d[0]][z + 1 + d[1]]; if (n >= 0) slope = Math.max(slope, Math.abs(n - y)); }
                int bx = cx * 16 + x, bz = cz * 16 + z;
                double noise = Math.sin(bx * 0.21) * 2.5 + Math.cos(bz * 0.17) * 2.5 + r.nextInt(3);
                boolean high = y > 112 + noise, steep = slope >= 3 && y > 82;
                if (!high && !steep) continue;
                for (int d = 0; d < 4; d++) { Material m = lr.getType(bx, y - d, bz);
                    if (m != Material.GRASS_BLOCK && m != Material.DIRT && m != Material.PODZOL && m != Material.COARSE_DIRT && m != Material.SNOW_BLOCK && m != Material.ROOTED_DIRT) break;
                    int k = Math.floorMod((int) (bx * 7 + bz * 13 + y * 3 + noise * 5), 11);
                    lr.setType(bx, y - d, bz, k < 6 ? Material.STONE : k < 8 ? Material.ANDESITE : k < 9 ? Material.TUFF : k < 10 ? Material.STONE : Material.COBBLESTONE); }
                Material above = lr.isInRegion(bx, y + 1, bz) ? lr.getType(bx, y + 1, bz) : Material.AIR;
                if (above == Material.SHORT_GRASS || above == Material.TALL_GRASS || above == Material.FERN || Tag.FLOWERS.isTagged(above)) lr.setType(bx, y + 1, bz, Material.AIR);
                if (y > 150 + noise && slope < 3 && lr.isInRegion(bx, y + 1, bz) && lr.getType(bx, y + 1, bz).isAir()) lr.setType(bx, y + 1, bz, Material.SNOW);
            }
        }
        /** výška země bez stromů a rostlin; -1 mimo oblast */
        private static int top(LimitedRegion lr, int x, int z) {
            if (!lr.isInRegion(x, 100, z)) return -1;
            for (int y = 318; y > 60; y--) { Material m = lr.getType(x, y, z);
                if (m.isAir() || !m.isSolid() || Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m) || m == Material.SNOW) continue;
                return y; }
            return -1;
        }
    }
    public static final class OrePop extends BlockPopulator {
        final String ore; final double chance; final int minY, maxY;
        public OrePop(String ore, double chance, int minY, int maxY) { this.ore = ore; this.chance = chance; this.minY = minY; this.maxY = maxY; }
        @Override public void populate(WorldInfo w, Random r, int cx, int cz, LimitedRegion reg) {
            BlockData data = data(ore);
            int veins = (int) Math.round(chance * 400);
            for (int v = 0; v < veins; v++) {
                int x = cx * 16 + r.nextInt(16), z = cz * 16 + r.nextInt(16), y = minY + r.nextInt(Math.max(1, maxY - minY));
                for (int k = 0; k < 3 + r.nextInt(5); k++) {
                    int bx = x + r.nextInt(3) - 1, by = y + r.nextInt(3) - 1, bz = z + r.nextInt(3) - 1;
                    if (!reg.isInRegion(bx, by, bz)) continue;
                    Material m = reg.getType(bx, by, bz);
                    if (m == Material.STONE || m == Material.DEEPSLATE || m == Material.ANDESITE || m == Material.TUFF || m == Material.BLACKSTONE || m == Material.BASALT || m == Material.SMOOTH_STONE)
                        reg.setBlockData(bx, by, bz, data);
                }
            }
        }
    }
    /** survival: kráter po meteoritu s meteoritovou rudou (vzácně) */
    public static final class CraterPop extends BlockPopulator {
        @Override public void populate(WorldInfo w, Random r, int cx, int cz, LimitedRegion reg) {
            if (r.nextInt(70) != 0) return;
            int x = cx * 16 + 8, z = cz * 16 + 8;
            int y = reg.getHighestBlockYAt(x, z);
            if (y < 62 || !reg.isInRegion(x, y, z)) return;
            Material surf = reg.getType(x, y, z);
            if (surf == Material.WATER || surf.name().contains("LEAVES")) return;
            int rad = 4 + r.nextInt(3);
            BlockData ore = data("meteorit_ore");
            for (int dx = -rad - 1; dx <= rad + 1; dx++) for (int dz = -rad - 1; dz <= rad + 1; dz++) {
                double d = Math.hypot(dx, dz) / rad; if (d > 1.15) continue;
                int depth = (int) Math.round((1 - Math.min(1, d) * Math.min(1, d)) * rad * 0.7);
                for (int k = 0; k <= depth + 2; k++) {
                    int by = y - k + 1;
                    if (!reg.isInRegion(x + dx, by, z + dz)) continue;
                    if (k < depth + 1) reg.setType(x + dx, by + 1, z + dz, Material.AIR);
                    if (k == depth + 1) reg.setType(x + dx, by + 1, z + dz, d < 0.45 ? Material.MAGMA_BLOCK : r.nextInt(3) == 0 ? Material.COBBLED_DEEPSLATE : Material.BLACKSTONE);
                    if (k == depth + 2 && d < 0.6) reg.setBlockData(x + dx, by + 1, z + dz, ore);
                }
            }
            if (reg.isInRegion(x, y - (int) (rad * 0.7), z)) reg.setBlockData(x, y - (int) (rad * 0.7), z, ore);
        }
    }
    static BlockData data(String id) {
        org.bukkit.block.data.type.NoteBlock nb = (org.bukkit.block.data.type.NoteBlock) Material.NOTE_BLOCK.createBlockData();
        nb.setInstrument(org.bukkit.Instrument.BANJO); nb.setNote(new org.bukkit.Note(SvItems.BLOCK.get(id))); nb.setPowered(false);
        return nb;
    }
}
