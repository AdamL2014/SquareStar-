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
    /** Pravěk: kopce, jezera, obří stromy, kapradí, kosti a jantarová ruda */
    public static final class Dino extends ChunkGenerator {
        static final int WATER = 62; private SimplexOctaveGenerator hill, spot;
        private void noise(WorldInfo w) { if (hill != null) return; var a = new SimplexOctaveGenerator(w.getSeed(), 4); a.setScale(1 / 120.0); spot = new SimplexOctaveGenerator(w.getSeed() ^ 77, 2); spot.setScale(1 / 28.0); hill = a; }
        synchronized int height(WorldInfo w, int x, int z) { noise(w); double n = hill.noise(x, z, .5, .5, true), h = 68 + n * 13; if (n > .45) h += (n - .45) * 60; return (int) Math.round(h); }
        private synchronized double spot(WorldInfo w, int x, int z) { noise(w); return spot.noise(x, z, .5, .5, true); }
        @Override public void generateNoise(WorldInfo w, Random rnd, int cx, int cz, ChunkData d) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int wx = cx * 16 + x, wz = cz * 16 + z, h = height(w, wx, wz); double s = spot(w, wx, wz); d.setBlock(x, w.getMinHeight(), z, Material.BEDROCK);
                d.setRegion(x, w.getMinHeight() + 1, z, x + 1, 0, z + 1, Material.DEEPSLATE); d.setRegion(x, 0, z, x + 1, h - 3, z + 1, Material.STONE);
                Material top = h < WATER ? s > 0 ? Material.CLAY : Material.MUD : h == WATER ? Material.MUD : h > 92 ? Material.STONE : s > .42 ? Material.PODZOL : s < -.45 ? Material.MOSS_BLOCK : s < -.30 ? Material.COARSE_DIRT : Material.GRASS_BLOCK;
                for (int y = h - 3; y <= h; y++) d.setBlock(x, y, z, y == h ? top : h > 92 ? Material.STONE : Material.DIRT);
                for (int y = h + 1; y <= WATER; y++) d.setBlock(x, y, z, Material.WATER);
            }
        }
        @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) { return fixed(Biome.JUNGLE); }
        @Override public List<BlockPopulator> getDefaultPopulators(org.bukkit.World w) { return List.of(new OrePop("dek_jantar_ruda", 0.03, 30, 88), new Forest(this)); }
        @Override public boolean shouldGenerateCaves() { return false; } @Override public boolean shouldGenerateDecorations() { return false; } @Override public boolean shouldGenerateMobs() { return false; } @Override public boolean shouldGenerateStructures() { return false; }
    }
    static final class Forest extends BlockPopulator {
        private final Dino g; Forest(Dino g) { this.g = g; }
        private static void set(LimitedRegion r, int x, int y, int z, BlockData d, boolean over) { if (r.isInRegion(x, y, z) && (over || r.getType(x, y, z).isAir())) r.setBlockData(x, y, z, d); }
        private static BlockData leaf(Material m) { var l = (org.bukkit.block.data.type.Leaves) m.createBlockData(); l.setPersistent(true); return l; }
        @Override public void populate(WorldInfo w, Random r, int cx, int cz, LimitedRegion reg) {
            int bx = cx * 16, bz = cz * 16;
            for (int i = r.nextInt(3); i > 0; i--) { int x = bx + r.nextInt(16), z = bz + r.nextInt(16), h = g.height(w, x, z); if (h <= Dino.WATER || h > 88 || Math.hypot(x, z) < 0) continue; if (r.nextInt(3) == 0) giant(reg, r, x, h, z); else cycad(reg, r, x, h, z); }
            for (int i = 0; i < 46; i++) { int x = bx + r.nextInt(16), z = bz + r.nextInt(16), h = g.height(w, x, z), y = h + 1; if (h <= Dino.WATER || h > 90 || !reg.isInRegion(x, y + 1, z) || !reg.getType(x, y, z).isAir()) continue; Material b = reg.getType(x, h, z); if (b != Material.GRASS_BLOCK && b != Material.PODZOL && b != Material.MOSS_BLOCK) continue;
                int k = r.nextInt(12); if (k < 4 && reg.getType(x, y + 1, z).isAir()) { var a = (org.bukkit.block.data.Bisected) Material.LARGE_FERN.createBlockData(); var c = (org.bukkit.block.data.Bisected) Material.LARGE_FERN.createBlockData(); c.setHalf(org.bukkit.block.data.Bisected.Half.TOP); reg.setBlockData(x, y, z, a); reg.setBlockData(x, y + 1, z, c); }
                else reg.setBlockData(x, y, z, (k < 8 ? Material.FERN : k < 10 ? Material.SHORT_GRASS : b == Material.MOSS_BLOCK ? Material.MOSS_CARPET : k == 10 ? Material.BUSH : Material.FIREFLY_BUSH).createBlockData()); }
            if (r.nextInt(40) == 0) bones(reg, r, w, bx + 8, bz + 8);
            if (r.nextInt(9) == 0) { int x = bx + 8, z = bz + 8, h = g.height(w, x, z); if (h > Dino.WATER) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int c = -1; c <= 2; c++) if (a * a + b * b + c * c * 1.6 < 5 + r.nextInt(2)) set(reg, x + a, h + c, z + b, (r.nextInt(9) == 0 ? SvItems.note("dek_jantar_ruda") : (r.nextInt(3) == 0 ? Material.MOSSY_COBBLESTONE : Material.STONE).createBlockData()), true); }
        }
        private void giant(LimitedRegion reg, Random r, int x, int h, int z) {
            int n = 13 + r.nextInt(8); BlockData log = Material.JUNGLE_LOG.createBlockData(), lf = leaf(Material.JUNGLE_LEAVES);
            for (int y = -1; y <= n; y++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) set(reg, x + a, h + y, z + b, log, true);
            for (int[] q : new int[][]{{-1, 0}, {2, 1}, {0, -1}, {1, 2}}) for (int y = 0; y <= r.nextInt(3); y++) set(reg, x + q[0], h + y, z + q[1], log, true);
            for (int[] l : new int[][]{{n - 3, 5}, {n - 2, 6}, {n - 1, 5}, {n, 4}, {n + 1, 2}}) for (int a = -l[1]; a <= l[1] + 1; a++) for (int b = -l[1]; b <= l[1] + 1; b++) { double d = Math.hypot(a - .5, b - .5); if (d < l[1] - .2 + (r.nextInt(3) == 0 ? .7 : 0) && r.nextInt(14) != 0) set(reg, x + a, h + l[0], z + b, lf, false); }
        }
        /** cykas: rovný kmen a na něm deštník převislých listů */
        private void cycad(LimitedRegion reg, Random r, int x, int h, int z) {
            int n = 4 + r.nextInt(6); BlockData log = Material.MANGROVE_LOG.createBlockData(), lf = leaf(r.nextInt(4) == 0 ? Material.FLOWERING_AZALEA_LEAVES : Material.AZALEA_LEAVES); for (int y = 0; y <= n; y++) set(reg, x, h + y, z, log, true); set(reg, x, h + n + 1, z, lf, false);
            for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) { int len = q[0] != 0 && q[1] != 0 ? 2 : 4; for (int k = 1; k <= len; k++) set(reg, x + q[0] * k, h + n + (k == 1 ? 1 : k == len ? -1 : 0), z + q[1] * k, lf, false); }
        }
        /** kostra obřího dinosaura */
        private void bones(LimitedRegion reg, Random r, WorldInfo w, int x, int z) {
            int h = g.height(w, x, z); if (h <= Dino.WATER) return; var y = (org.bukkit.block.data.Orientable) Material.BONE_BLOCK.createBlockData(); var ax = (org.bukkit.block.data.Orientable) Material.BONE_BLOCK.createBlockData(); ax.setAxis(org.bukkit.Axis.X); var az = (org.bukkit.block.data.Orientable) Material.BONE_BLOCK.createBlockData(); az.setAxis(org.bukkit.Axis.Z);
            for (int k = -7; k <= 7; k++) set(reg, x + k, h + 4 - (Math.abs(k) > 5 ? 2 : 0), z, ax, true);
            for (int k = -4; k <= 4; k += 2) for (int s : new int[]{-1, 1}) { set(reg, x + k, h + 4, z + s, az, true); for (int c = 1; c <= 3; c++) set(reg, x + k, h + c, z + 2 * s, y, true); }
            for (int a = 8; a <= 10; a++) for (int b = -1; b <= 1; b++) for (int c = 1; c <= 3; c++) if (!(a == 9 && c == 2)) set(reg, x + a, h + c, z + b, y, true);
        }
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
        if (id.startsWith("dek_")) return SvItems.note(id);
        org.bukkit.block.data.type.NoteBlock nb = (org.bukkit.block.data.type.NoteBlock) Material.NOTE_BLOCK.createBlockData();
        nb.setInstrument(org.bukkit.Instrument.BANJO); nb.setNote(new org.bukkit.Note(SvItems.BLOCK.get(id))); nb.setPowered(false);
        return nb;
    }
}
