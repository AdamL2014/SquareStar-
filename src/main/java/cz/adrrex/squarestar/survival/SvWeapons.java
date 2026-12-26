package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import net.kyori.adventure.key.Key;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * Dioritové zbraně: prak (natahuje se – čím déle držíš, tím silněji), kladivo (úder rozhodí moby kolem),
 * granát (rozprskne se na střepy), štít. Kanón a kulomet na vozidla řeší {@link Vehicles}.
 */
public final class SvWeapons implements Listener {
    private final SquareStar pl;
    static NamespacedKey DMG, KIND;

    public SvWeapons(SquareStar pl) {
        this.pl = pl; DMG = U.key("w_dmg"); KIND = U.key("w_kind");
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    /** prak: dlouhé "používání" s animací natahování luku */
    @SuppressWarnings("UnstableApiUsage")
    static void sling(ItemStack it) {
        it.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(3600).animation(ItemUseAnimation.BOW).hasConsumeParticles(false).sound(Key.key("minecraft:intentionally_empty")).build());
    }

    @EventHandler public void release(PlayerStopUsingItemEvent e) {
        Player p = e.getPlayer(); ItemStack it = e.getItem();
        if (!SvItems.is(it, "sling")) return;
        int held = e.getTicksHeldFor(); if (held < 4) return;
        ItemStack ammo = null;
        for (ItemStack s : p.getInventory().getContents()) if (SvItems.is(s, "pebble")) { ammo = s; break; }
        if (ammo == null && p.getGameMode() != GameMode.CREATIVE) { U.bar(p, "&cNemáš &fdioritové kamínky &7(1 diorit = 4 kamínky)"); return; }
        if (ammo != null && p.getGameMode() != GameMode.CREATIVE) ammo.setAmount(ammo.getAmount() - 1);
        float pow = Math.min(1f, held / 20f);
        shoot(p, p.getEyeLocation(), p.getLocation().getDirection(), 0.8 + pow * 1.6, 1.5 + pow * 4.5, "pebble", "pebble");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8f, 1.6f - pow * 0.5f);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 0.5f, 1.8f);
    }

    /** vystřelí projektil s vlastním modelem */
    static Snowball shoot(LivingEntity who, Location from, Vector dir, double speed, double dmg, String kind, String model) {
        Snowball s = from.getWorld().spawn(from.clone().add(dir.clone().normalize().multiply(0.6)), Snowball.class, b -> {
            b.setShooter(who); b.setItem(SvItems.item(model, 1));
            b.getPersistentDataContainer().set(DMG, PersistentDataType.DOUBLE, dmg);
            b.getPersistentDataContainer().set(KIND, PersistentDataType.STRING, kind);
        });
        s.setVelocity(dir.clone().normalize().multiply(speed));
        return s;
    }

    @EventHandler(priority = EventPriority.HIGH) public void grenadeThrow(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof Snowball s) || !SvItems.is(s.getItem(), "grenade")) return;
        s.getPersistentDataContainer().set(DMG, PersistentDataType.DOUBLE, 7.0);
        s.getPersistentDataContainer().set(KIND, PersistentDataType.STRING, "grenade");
        s.setVelocity(s.getVelocity().multiply(0.85));
        s.getWorld().playSound(s.getLocation(), Sound.BLOCK_TRIPWIRE_CLICK_ON, 1f, 1.4f);
    }

    @EventHandler public void hit(ProjectileHitEvent e) {
        var pdc = e.getEntity().getPersistentDataContainer();
        if (!pdc.has(DMG)) return;
        double dmg = pdc.getOrDefault(DMG, PersistentDataType.DOUBLE, 2.0); String kind = pdc.getOrDefault(KIND, PersistentDataType.STRING, "pebble");
        Location l = e.getEntity().getLocation(); World w = l.getWorld();
        Entity shooter = e.getEntity().getShooter() instanceof Entity en ? en : null;
        var dio = Material.DIORITE.createBlockData();
        switch (kind) {
            case "grenade", "cannon" -> {
                double r = kind.equals("grenade") ? 3.5 : 2.5;
                w.spawnParticle(Particle.EXPLOSION, l, 1);
                w.spawnParticle(Particle.BLOCK, l, 60, 0.6, 0.4, 0.6, 0.4, dio);
                w.spawnParticle(Particle.ITEM, l, 25, 0.2, 0.2, 0.2, 0.35, SvItems.item("pebble", 1));
                w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, kind.equals("grenade") ? 0.9f : 1.2f, 1.3f);
                w.playSound(l, Sound.BLOCK_STONE_BREAK, 1f, 0.6f);
                for (Entity n : w.getNearbyEntities(l, r, r, r)) if (n instanceof LivingEntity le && !(n instanceof ArmorStand)) {
                    double f = 1 - Math.min(1, n.getLocation().distance(l) / r);
                    if (f <= 0) continue;
                    le.damage(dmg * (0.4 + 0.6 * f), shooter);
                    le.setVelocity(le.getLocation().toVector().subtract(l.toVector()).setY(0).normalize().multiply(0.6 * f).setY(0.35 * f + 0.1));
                }
            }
            default -> {
                w.spawnParticle(Particle.BLOCK, l, 14, 0.15, 0.15, 0.15, 0.1, dio);
                w.playSound(l, Sound.BLOCK_STONE_HIT, 1f, 1.3f);
                if (e.getHitEntity() instanceof LivingEntity le) {
                    le.damage(dmg, shooter);
                    Vector k = e.getEntity().getVelocity().setY(0); if (k.lengthSquared() > 0) le.setVelocity(k.normalize().multiply(0.5).setY(0.25));
                }
            }
        }
        e.getEntity().remove();
    }

    /** kladivo: úder rozhodí moby kolem a ze země vyletí střepy */
    @EventHandler(ignoreCancelled = true) public void hammer(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !SvItems.is(p.getInventory().getItemInMainHand(), "hammer")) return;
        if (p.getAttackCooldown() < 0.9f) return;
        Location l = e.getEntity().getLocation(); World w = l.getWorld();
        e.setDamage(e.getDamage() + 3);
        var dio = Material.DIORITE.createBlockData();
        for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; w.spawnParticle(Particle.BLOCK, l.clone().add(Math.cos(a) * 1.6, 0.1, Math.sin(a) * 1.6), 4, 0.1, 0.05, 0.1, 0.1, dio); }
        w.spawnParticle(Particle.EXPLOSION, l.clone().add(0, 0.2, 0), 1);
        w.playSound(l, Sound.ITEM_MACE_SMASH_GROUND, 1f, 0.8f);
        w.playSound(l, Sound.BLOCK_STONE_BREAK, 1f, 0.5f);
        for (Entity n : w.getNearbyEntities(l, 2.8, 1.5, 2.8)) if (n != p && n != e.getEntity() && n instanceof LivingEntity le && !(n instanceof ArmorStand) && !(n instanceof Player op && !op.getWorld().getPVP())) {
            le.damage(3, p);
            le.setVelocity(le.getLocation().toVector().subtract(l.toVector()).setY(0).normalize().multiply(0.7).setY(0.45));
        }
    }
}
