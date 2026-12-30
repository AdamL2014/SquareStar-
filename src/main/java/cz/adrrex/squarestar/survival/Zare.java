package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.concurrent.ThreadLocalRandom;

/** Barevná záře kolem svítících krystalů a rud (vidí ji jen hráč poblízku) a pochodeň, která zapaluje. */
public final class Zare implements Listener {
    public Zare(SquareStar pl) {
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) if (SvSurvival.is(p.getWorld())) glow(p); }, 60, 3);
    }
    private static Particle.DustTransition dust(int a, int b, float s) { return new Particle.DustTransition(Color.fromRGB(a), Color.fromRGB(b), s); }
    private static final Particle.DustTransition AMETHYST = dust(0xC77DFF, 0x5A189A, 1.1f), SCULK = dust(0x2DE2E6, 0x03445A, 0.8f), REDSTONE = dust(0xFF4D4D, 0x5A0000, 0.8f), LICHEN = dust(0xB9FFD0, 0x2E8B6A, 0.6f);
    private static Particle.DustTransition of(Material m) {
        return switch (m) {
            case AMETHYST_CLUSTER, LARGE_AMETHYST_BUD, MEDIUM_AMETHYST_BUD, SMALL_AMETHYST_BUD, BUDDING_AMETHYST, AMETHYST_BLOCK -> AMETHYST;
            case SCULK_CATALYST, SCULK_SENSOR, CALIBRATED_SCULK_SENSOR, SCULK_SHRIEKER -> SCULK;
            case REDSTONE_BLOCK -> REDSTONE; case GLOW_LICHEN -> LICHEN; default -> null;
        };
    }
    /** pár náhodných bloků kolem hráče: levné a rovnoměrné, bez procházení celého okolí */
    private static void glow(Player p) {
        var r = ThreadLocalRandom.current(); World w = p.getWorld(); Location l = p.getLocation(); int sent = 0;
        for (int i = 0; i < 70 && sent < 4; i++) {
            int R = i % 3 == 0 ? 12 : 7, x = l.getBlockX() + r.nextInt(-R, R + 1), y = l.getBlockY() + r.nextInt(-5, 8), z = l.getBlockZ() + r.nextInt(-R, R + 1);
            if (y <= w.getMinHeight() || y >= w.getMaxHeight() - 1 || !w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = w.getBlockAt(x, y, z); var d = of(b.getType()); if (d == null) continue;
            if (b.getType().isOccluding() && !b.getRelative(0, 1, 0).getType().isAir()) continue;
            p.spawnParticle(Particle.DUST_COLOR_TRANSITION, x + r.nextDouble(-.1, 1.1), y + r.nextDouble(.2, 1.3), z + r.nextDouble(-.1, 1.1), 1, 0, 0, 0, 0, d); sent++;
        }
    }
    /** úder pochodní cíl zapálí (duší pochodeň déle); ochrany a zakázané PvP rozhodly už předtím */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void torch(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity m) || !SvSurvival.is(p.getWorld()) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        int t = switch (p.getInventory().getItemInMainHand().getType()) { case TORCH, COPPER_TORCH -> 100; case SOUL_TORCH -> 160; default -> 0; };
        if (t == 0 || m.isInWaterOrRain()) return;
        m.setFireTicks(Math.max(m.getFireTicks(), t));
        m.getWorld().spawnParticle(t > 100 ? Particle.SOUL_FIRE_FLAME : Particle.FLAME, m.getLocation().add(0, m.getHeight() / 2, 0), 16, .25, .4, .25, .03);
        m.getWorld().playSound(m.getLocation(), Sound.ITEM_FIRECHARGE_USE, .7f, 1.3f);
    }
}
