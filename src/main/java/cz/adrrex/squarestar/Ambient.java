package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Atmosféra (vlastní kód, inspirace vzhledem Shine): přízemní mlha, prach v jeskyních, jiskry a kouř z pochodní,
 * jiskřičky u luceren, prskající a kouřící láva, padající listí, pyl, marťanský prach a světlušky.
 * Posílá se jen konkrétnímu hráči a vzorkuje náhodně pár bloků okolo -> skoro žádná zátěž serveru.
 */
public class Ambient {
    private static final Set<Material> TORCH = EnumSet.of(Material.TORCH, Material.WALL_TORCH, Material.CAMPFIRE, Material.COPPER_TORCH, Material.COPPER_WALL_TORCH);
    private static final Set<Material> LANTERN = EnumSet.of(Material.LANTERN, Material.SOUL_LANTERN, Material.SEA_LANTERN, Material.GLOWSTONE, Material.SHROOMLIGHT,
            Material.END_ROD, Material.JACK_O_LANTERN, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.REDSTONE_LAMP,
            Material.SOUL_TORCH, Material.SOUL_WALL_TORCH, Material.SOUL_CAMPFIRE);
    private static final Particle.DustOptions MOTE = new Particle.DustOptions(Color.fromRGB(0xFFD98A), 0.45f);
    private static final Particle.DustOptions SOUL = new Particle.DustOptions(Color.fromRGB(0x7FF3FF), 0.45f);

    public Ambient(SquareStar pl) {
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) tick(p); }, 40, 6);
    }

    private void tick(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location c = p.getLocation(); World w = c.getWorld();
        Block feet = c.getBlock();
        boolean cave = feet.getLightFromSky() < 4;
        // prach ve vzduchu (jeskyně / doly): poletující smítka okolo hráče
        if (cave) for (int i = 0; i < 3; i++)
            p.spawnParticle(i == 0 ? Particle.MYCELIUM : Particle.WHITE_ASH, c.clone().add(r.nextGaussian() * 5, 0.5 + r.nextDouble() * 3, r.nextGaussian() * 5), 1, 0, 0, 0, 0);
        int lava = 0, torch = 0, lamp = 0, leaf = 0, mist = 0, sand = 0;
        for (int i = 0; i < 140; i++) {
            int x = c.getBlockX() + r.nextInt(-16, 17), y = c.getBlockY() + r.nextInt(-6, 9), z = c.getBlockZ() + r.nextInt(-16, 17);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = w.getBlockAt(x, y, z); Material m = b.getType();
            Block up = b.getRelative(0, 1, 0);
            if (m == Material.LAVA && lava < 4 && up.getType().isAir()) {
                lava++; Location l = b.getLocation().add(r.nextDouble(), 1.0, r.nextDouble());
                switch (r.nextInt(4)) {
                    case 0 -> { p.spawnParticle(Particle.LAVA, l, 1 + r.nextInt(2), 0.1, 0, 0.1, 0); if (r.nextInt(3) == 0) p.playSound(l, Sound.BLOCK_LAVA_POP, 0.35f, 0.7f + r.nextFloat() * 0.5f); }   // prskne
                    case 1 -> p.spawnParticle(Particle.SMALL_FLAME, l, 0, r.nextGaussian() * 0.02, 0.06 + r.nextDouble() * 0.05, r.nextGaussian() * 0.02, 1);   // žhavý uhlík stoupá
                    case 2 -> p.spawnParticle(Particle.WHITE_SMOKE, l, 0, 0, 0.03, 0, 1);   // pára
                    default -> p.spawnParticle(Particle.SMOKE, l, 2, 0.2, 0.05, 0.2, 0.005);
                }
            } else if (TORCH.contains(m) && torch < 4) {
                torch++; Location l = b.getLocation().add(0.5, m == Material.CAMPFIRE ? 0.6 : 0.75, 0.5);
                if (r.nextBoolean()) p.spawnParticle(Particle.SMALL_FLAME, l, 0, r.nextGaussian() * 0.015, 0.04 + r.nextDouble() * 0.04, r.nextGaussian() * 0.015, 1);   // jiskra
                else p.spawnParticle(Particle.SMOKE, l.add(0, 0.2, 0), 0, r.nextGaussian() * 0.005, 0.03, r.nextGaussian() * 0.005, 1);   // tenký kouř
            } else if (LANTERN.contains(m) && lamp < 5) {
                lamp++; boolean soul = m.name().startsWith("SOUL");
                Location l = b.getLocation().add(0.5 + r.nextGaussian() * 1.2, 0.5 + r.nextGaussian() * 0.8, 0.5 + r.nextGaussian() * 1.2);
                if (!l.getBlock().getType().isAir()) continue;
                if (r.nextInt(3) == 0) p.spawnParticle(Particle.FIREFLY, l, 1, 0.2, 0.2, 0.2, 0);   // světluška
                else p.spawnParticle(Particle.DUST, l, 1, 0.3, 0.3, 0.3, 0, soul ? SOUL : MOTE);    // jiskřičky ve světle
            } else if (Tag.LEAVES.isTagged(m) && leaf < 3 && b.getRelative(0, -1, 0).getType().isAir()) {
                leaf++; Location l = b.getLocation().add(r.nextDouble(), -0.05, r.nextDouble());
                if (m == Material.CHERRY_LEAVES) p.spawnParticle(Particle.CHERRY_LEAVES, l, 1, 0, 0, 0, 0);
                else if (m == Material.PALE_OAK_LEAVES) p.spawnParticle(Particle.PALE_OAK_LEAVES, l, 1, 0, 0, 0, 0);
                else p.spawnParticle(Particle.TINTED_LEAVES, l, 1, 0, 0, 0, 0, Color.fromRGB(m == Material.BIRCH_LEAVES ? 0x80A755 : m == Material.SPRUCE_LEAVES ? 0x619961 : 0x59AE30));
            } else if (mist < 4 && m.isSolid() && up.getType().isAir() && up.getLightFromSky() >= 12 && y <= c.getBlockY() + 1) {
                mist++; Location l = up.getLocation().add(r.nextDouble(), 0.15, r.nextDouble());
                long time = w.getTime() % 24000; boolean misty = time > 22500 || time < 1500 || time > 12500 || w.hasStorm() || cave;
                if (!w.getName().equals("ss_mars") && (misty || r.nextInt(4) == 0)) p.spawnParticle(Particle.WHITE_SMOKE, l, 0, r.nextGaussian() * 0.01, 0.002, r.nextGaussian() * 0.01, 1);   // přízemní mlha
                if ((m == Material.RED_SAND || m == Material.SAND || m == Material.RED_SANDSTONE) && sand < 2) { sand++;   // marťanský / pouštní prach
                    p.spawnParticle(Particle.FALLING_DUST, l.clone().add(0, 1.5 + r.nextDouble() * 2, 0), 1, 0.5, 0.3, 0.5, 0, m == Material.SAND ? Material.SAND.createBlockData() : Material.RED_SAND.createBlockData()); }
                else if (!cave && (m == Material.GRASS_BLOCK) && r.nextInt(3) == 0 && time < 12000) p.spawnParticle(Particle.SPORE_BLOSSOM_AIR, l.clone().add(0, 1 + r.nextDouble() * 2, 0), 1, 0.5, 0.5, 0.5, 0);   // pyl ve slunci
            }
        }
    }
}
