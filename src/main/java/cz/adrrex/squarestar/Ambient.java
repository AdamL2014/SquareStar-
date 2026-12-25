package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Hezčí atmosféra pro každého hráče: prskající láva a světlušky kolem světel (posílá se jen hráči, kterého se týká). */
public class Ambient {
    private static final Set<Material> LIGHTS = EnumSet.of(Material.LANTERN, Material.SOUL_LANTERN, Material.TORCH, Material.WALL_TORCH,
            Material.SOUL_TORCH, Material.SOUL_WALL_TORCH, Material.SEA_LANTERN, Material.GLOWSTONE, Material.SHROOMLIGHT, Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE, Material.END_ROD, Material.JACK_O_LANTERN, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT,
            Material.VERDANT_FROGLIGHT, Material.REDSTONE_LAMP);

    public Ambient(SquareStar pl) {
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) tick(p); }, 40, 8);
    }

    private void tick(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location c = p.getLocation(); World w = c.getWorld();
        int lava = 0, flies = 0;
        for (int i = 0; i < 90 && (lava < 3 || flies < 4); i++) {   // náhodné vzorky okolo hráče = skoro žádná zátěž
            int x = c.getBlockX() + r.nextInt(-14, 15), y = c.getBlockY() + r.nextInt(-6, 7), z = c.getBlockZ() + r.nextInt(-14, 15);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = w.getBlockAt(x, y, z); Material m = b.getType();
            if (m == Material.LAVA && lava < 3 && b.getRelative(0, 1, 0).getType().isAir()) {
                lava++; Location l = b.getLocation().add(r.nextDouble(), 1.0, r.nextDouble());
                p.spawnParticle(Particle.LAVA, l, 1 + r.nextInt(2), 0.1, 0, 0.1, 0);                 // prskající kapky
                p.spawnParticle(Particle.SMOKE, l, 2, 0.15, 0.1, 0.15, 0.01);
                if (r.nextInt(4) == 0) p.playSound(l, Sound.BLOCK_LAVA_POP, 0.35f, 0.8f + r.nextFloat() * 0.4f);
            } else if (LIGHTS.contains(m) && flies < 4) {
                flies++; Location l = b.getLocation().add(0.5 + r.nextGaussian() * 1.4, 0.5 + r.nextGaussian() * 0.9, 0.5 + r.nextGaussian() * 1.4);
                if (l.getBlock().getType().isAir()) p.spawnParticle(Particle.FIREFLY, l, 1, 0.2, 0.2, 0.2, 0);   // světlušky kolem světla
            }
        }
    }
}
