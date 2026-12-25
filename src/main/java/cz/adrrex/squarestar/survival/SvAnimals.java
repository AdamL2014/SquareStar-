package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;

import java.util.Random;

/** Víc zvířat v survivalu: vyšší limity + v nově vygenerovaných chuncích občas stádo. */
public final class SvAnimals implements Listener {
    private final Random r = new Random();
    SvAnimals(SquareStar pl) { Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, () -> { World w = Bukkit.getWorld(SvSurvival.SURV); if (w != null) limits(w); }, 40, 1200); }

    static void limits(World w) {
        w.setSpawnLimit(org.bukkit.entity.SpawnCategory.ANIMAL, 28);
        w.setTicksPerSpawns(org.bukkit.entity.SpawnCategory.ANIMAL, 200);
    }

    @EventHandler public void chunk(ChunkLoadEvent e) {
        if (!e.isNewChunk() || !SvSurvival.SURV.equals(e.getWorld().getName()) || r.nextInt(100) >= 22) return;
        World w = e.getWorld(); int x = (e.getChunk().getX() << 4) + 8, z = (e.getChunk().getZ() << 4) + 8;
        Block g = w.getHighestBlockAt(x, z);
        if (g.getType() != Material.GRASS_BLOCK && g.getType() != Material.SNOW_BLOCK && g.getType() != Material.SAND) return;
        Biome b = g.getBiome(); String bn = b.getKey().getKey();
        EntityType t;
        if (bn.contains("desert")) t = EntityType.CAMEL;
        else if (bn.contains("snow") || bn.contains("frozen") || bn.contains("ice")) t = r.nextBoolean() ? EntityType.RABBIT : EntityType.POLAR_BEAR;
        else if (bn.contains("savanna")) t = r.nextBoolean() ? EntityType.HORSE : EntityType.LLAMA;
        else if (bn.contains("jungle")) t = r.nextBoolean() ? EntityType.PARROT : EntityType.OCELOT;
        else if (bn.contains("taiga")) t = r.nextBoolean() ? EntityType.WOLF : EntityType.FOX;
        else if (bn.contains("cherry")) t = r.nextBoolean() ? EntityType.PIG : EntityType.SHEEP;
        else { EntityType[] f = {EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.CHICKEN, EntityType.HORSE, EntityType.RABBIT}; t = f[r.nextInt(f.length)]; }
        int n = t == EntityType.POLAR_BEAR || t == EntityType.CAMEL ? 1 + r.nextInt(2) : 2 + r.nextInt(3);
        Location base = g.getLocation().add(0.5, 1, 0.5);
        for (int i = 0; i < n; i++) {
            Location l = base.clone().add(r.nextInt(5) - 2, 0, r.nextInt(5) - 2);
            l.setY(w.getHighestBlockYAt(l) + 1);
            if (l.getBlock().getRelative(0, -1, 0).isLiquid()) continue;
            w.spawnEntity(l, t, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CHUNK_GEN);
        }
    }
}
