package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Blesková hůl: úder do moba = modrý blesk (hráči neublíží), nabíjení 3 s. */
public final class SvStaff implements Listener {
    private static final long CD = 3000;
    private final SquareStar pl;
    private final Map<UUID, Long> last = new HashMap<>();

    SvStaff(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::idle, 20, 6); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void hit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity v) || v instanceof Player) return;
        if (!SvItems.is(p.getInventory().getItemInMainHand(), "lightning_staff")) return;
        long now = System.currentTimeMillis(), t = last.getOrDefault(p.getUniqueId(), 0L);
        if (now - t < CD) { cz.adrrex.squarestar.Hud.send(p, U.c("&7⚡ Nabíjí se… &f" + String.format("%.1f", (CD - (now - t)) / 1000.0) + " s"));
            p.playSound(p.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_OFF, 0.6f, 1.6f); return; }
        last.put(p.getUniqueId(), now);
        p.setCooldown(p.getInventory().getItemInMainHand(), 60);
        Location l = v.getLocation(); World w = l.getWorld();
        w.strikeLightningEffect(l);                       // jen efekt – nikomu neubere
        var blue = new Particle.DustOptions(Color.fromRGB(80, 200, 255), 1.8f);
        for (double y = 0; y < 14; y += 0.35) w.spawnParticle(Particle.DUST, l.getX() + (Math.random() - .5) * .6, l.getY() + y, l.getZ() + (Math.random() - .5) * .6, 2, .05, .05, .05, 0, blue);
        w.spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(0, 1, 0), 60, .6, .8, .6, .3);
        w.spawnParticle(Particle.FLASH, l.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.fromRGB(120, 220, 255));
        w.playSound(l, Sound.ITEM_TRIDENT_THUNDER, 1f, 1.3f);
        Bukkit.getScheduler().runTask(pl, () -> { if (!v.isDead()) { v.setNoDamageTicks(0); v.damage(8, p); v.setVelocity(v.getVelocity().setY(0.35)); } });
        cz.adrrex.squarestar.Hud.send(p, U.c("&b⚡ Blesk!"));
    }

    /** jiskry kolem hůlky v ruce */
    private void idle() {
        for (Player p : Bukkit.getOnlinePlayers()) if (SvItems.is(p.getInventory().getItemInMainHand(), "lightning_staff")) {
            Location h = p.getEyeLocation().add(p.getLocation().getDirection().multiply(0.6)).add(0, -0.2, 0);
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, h, 2, .25, .25, .25, .02);
        }
    }
}
