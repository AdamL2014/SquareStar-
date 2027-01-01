package cz.adrrex.squarestar.survival;

import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.generator.*;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.Random;

/** Ledová aréna: kráter na vrcholu hor, v něm kruhová síň pod širým nebem s dvanácti ledovými sloupy a trůnem na severu. Arény jsou po 512 blocích vedle sebe. */
final class LedGen extends ChunkGenerator {
    static final int Y = 64, STEP = 512; static final double R = 22.5;   // podlaha má vršek v Y, hráč stojí v Y+1
    private SimplexOctaveGenerator n;
    @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) { return Gen.fixed(Biome.SNOWY_PLAINS); }
    @Override public void generateSurface(WorldInfo w, Random rnd, int cx, int cz, ChunkData c) {
        if (Math.abs(cz) > 6) return; if (n == null) { n = new SimplexOctaveGenerator(7, 4); n.setScale(.035); }
        for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) { int wx = cx * 16 + i, z = cz * 16 + k, x = Math.floorMod(wx + STEP / 2, STEP) - STEP / 2; column(c, i, k, x, z); }
    }
    private static Material mix(int h, Material... m) { return m[Math.floorMod(h, m.length)]; }
    private void column(ChunkData c, int i, int k, int x, int z) {
        double r = Math.hypot(x, z), a = Math.atan2(z, x); if (r > 84) return; int h = Math.floorMod(x * 73856093 ^ z * 19349663, 97);
        if (r < 27) {
            for (int y = 40; y < Y; y++) c.setBlock(i, y, k, y > Y - 3 ? Material.PACKED_ICE : Material.STONE); Material top;
            // podlaha: sněhová vločka o šesti ramenech, kolem ní kamenný prstenec
            double arm = Math.IEEEremainder(a - Math.PI / 2, Math.PI / 3), off = Math.abs(Math.sin(arm)) * r, along = Math.cos(arm) * r; boolean flake = r < 17.5 && (off < .8 || Math.abs(off - Math.abs(along - 6)) < .75 && along > 6 && off < 3.4 || Math.abs(off - Math.abs(along - 11)) < .75 && along > 11 && off < 3.8);
            if (r > 20.3) top = mix(h, Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE, Material.DEEPSLATE_TILES, Material.CRACKED_DEEPSLATE_TILES); else if (r > 19) top = Material.LIGHT_BLUE_CONCRETE; else if (r < 2.2) top = Material.SEA_LANTERN; else if (flake) top = off < .8 && Math.abs(along % 6 - 5.5) < .6 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_CONCRETE; else top = mix(h, Material.SNOW_BLOCK, Material.WHITE_CONCRETE, Material.SNOW_BLOCK, Material.CALCITE, Material.SNOW_BLOCK);
            c.setBlock(i, Y, k, top);
            if (r > R && r <= 27) { int w = r < 24 ? 1 : r < 25.5 ? 2 : 3; for (int y = 1; y <= w; y++) c.setBlock(i, Y + y, k, mix(h + y, Material.SNOW_BLOCK, Material.PACKED_ICE, Material.DEEPSLATE_BRICKS)); }
            double seg = Math.IEEEremainder(a - Math.PI / 12, Math.PI / 6), px = Math.cos(seg) * r - 24.6, pz = Math.sin(seg) * r; int id = Math.floorMod((int) Math.round((a - Math.PI / 12) / (Math.PI / 6)), 12);   // sloupy
            double d = Math.hypot(px, pz); int ph = 15 + (id * 7) % 6; if (d < 2.3) for (int y = 1; y <= ph; y++) { double w = 2.25 * (1 - Math.pow(y / (double) ph, 1.7)) + .35 + (y < 3 ? .3 : 0); if (d < w) c.setBlock(i, Y + y, k, y == ph ? Material.SEA_LANTERN : y < 3 ? Material.DEEPSLATE_BRICKS : mix(h + y * 3, Material.BLUE_ICE, Material.PACKED_ICE, Material.PACKED_ICE, Material.BLUE_ICE, Material.LIGHT_BLUE_STAINED_GLASS)); }
            double s2 = Math.IEEEremainder(a, Math.PI / 6), qx = Math.cos(s2) * r - 24, qz = Math.sin(s2) * r; if (Math.hypot(qx, qz) < .72) { c.setBlock(i, Y + 2, k, Material.CHISELED_DEEPSLATE); c.setBlock(i, Y + 3, k, Material.SOUL_SOIL); c.setBlock(i, Y + 4, k, Material.SOUL_FIRE); }   // ohně mezi sloupy
            throne(c, i, k, x, z, h); return;
        }
        // hory kolem: od hradby prudce nahoru, za hřebenem zase dolů
        double t = Math.min(1, (r - 27) / 24), up = t * t * (3 - 2 * t), fall = Math.max(0, (r - 60) / 24), nn = n.noise(x, z, .5, .5, true), jag = Math.abs(n.noise(x * 2.3 + 900, z * 2.3, .5, .5, true)); int top = (int) Math.round(Y + 4 + up * (30 + 16 * nn - 14 * jag) - fall * fall * 44);
        for (int y = Math.max(34, top - 26); y <= top; y++) c.setBlock(i, y, k, y > top - 2 && jag < .5 ? Material.SNOW_BLOCK : mix(h + y, Material.STONE, Material.PACKED_ICE, Material.STONE, Material.ANDESITE, Material.PACKED_ICE));
        if (h % 41 == 0 && r > 31 && r < 56) for (int y = 1; y <= 3 + h % 6; y++) c.setBlock(i, top + y, k, Material.BLUE_ICE);
    }
    private static void throne(ChunkData c, int i, int k, int x, int z, int h) {
        double d = Math.hypot(x, z + 19.5); if (z > -13) return; if (d < 6.4) c.setBlock(i, Y + 1, k, mix(h, Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE)); if (d < 5) c.setBlock(i, Y + 2, k, d > 4.1 ? Material.LIGHT_BLUE_CONCRETE : mix(h, Material.SNOW_BLOCK, Material.CALCITE));
        int ax = Math.abs(x); if (z == -20 && ax <= 1) c.setBlock(i, Y + 3, k, Material.PACKED_ICE); if (z <= -19 && z >= -20 && ax == 2) { c.setBlock(i, Y + 3, k, Material.BLUE_ICE); c.setBlock(i, Y + 4, k, Material.PACKED_ICE); }
        if (z == -21 || z == -22) { int top = z == -21 ? 9 - ax * 2 : 15 - (ax * 5) / 2 - (ax % 2) * 2; if (ax <= 4) for (int y = 3; y <= 2 + Math.max(0, top); y++) c.setBlock(i, Y + y, k, y == 2 + top ? Material.SEA_LANTERN : mix(h + y, Material.BLUE_ICE, Material.PACKED_ICE, Material.BLUE_ICE)); }
    }
}
