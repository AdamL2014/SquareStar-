package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Pohlazení jako mod PatPat: Shift + pravé tlačítko na hráče -> ruka hladí, hlava se „smáčkne“, srdíčka a zvuk; vidí to všichni kolem. Jen na hráče. */
public final class Pat implements Listener {
    private final SquareStar pl;
    private final Map<UUID, Long> cd = new HashMap<>();
    public Pat(SquareStar pl) { this.pl = pl; }

    @EventHandler public void pat(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof Player t)) return;
        Player p = e.getPlayer();
        if (!p.isSneaking() || !p.getInventory().getItemInMainHand().getType().isAir()) return;   // prázdná ruka + shift
        long now = System.currentTimeMillis();
        if (now - cd.getOrDefault(p.getUniqueId(), 0L) < 350) return;
        cd.put(p.getUniqueId(), now);
        e.setCancelled(true);
        p.swingMainHand();
        var sc = t.getAttribute(Attribute.SCALE);
        if (sc != null) {
            double base = sc.getBaseValue() > 0.5 && sc.getBaseValue() < 0.96 ? 1.0 : sc.getBaseValue();   // nezůstane zmáčknutý
            sc.setBaseValue(base * 0.9);                                                                  // „smáčknutí“ při pohlazení
            Bukkit.getScheduler().runTaskLater(pl, () -> { if (t.isOnline()) sc.setBaseValue(base); }, 4);
        }
        var head = t.getEyeLocation().add(0, 0.45, 0);
        t.getWorld().spawnParticle(Particle.HEART, head, 2, 0.25, 0.1, 0.25, 0);
        t.getWorld().playSound(head, Sound.BLOCK_WOOL_HIT, 0.7f, 1.6f);
        t.getWorld().playSound(head, Sound.ENTITY_CAT_PURR, 0.5f, 1.4f);
        t.sendActionBar(U.c("&d" + p.getName() + " &7tě pohladil &d♥"));
        p.sendActionBar(U.c("&7Hladíš &d" + t.getName() + " &d♥"));
    }
}
