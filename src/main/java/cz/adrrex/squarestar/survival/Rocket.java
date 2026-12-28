package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** Raketa: postav ji na montážní lince, stoupni si na rampu, vyber planetu a leť (start, let, přistání). */
public final class Rocket implements Listener {
    /** cíle: id světa, název, palivo, potřeba tepelného štítu */
    static final String[][] DEST = {
            {"ss_survival", "&a🌍 Země", "fuel_cell", "0"},
            {"ss_moon", "&f🌕 Měsíc", "fuel_cell", "0"},
            {"ss_station", "&b🛰 Vesmírná stanice", "fuel_cell", "0"},
            {"ss_venus", "&6🔥 Venuše", "uran_cell", "1"},
    };
    private final SquareStar pl;
    private final Set<UUID> flying = new HashSet<>();
    Rocket(SquareStar pl) { this.pl = pl; }

    static final class Gui implements InventoryHolder { Inventory inv; Block pad; @Override public @NotNull Inventory getInventory() { return inv; } }

    void pad(Player p, Block pad) {
        if (flying.contains(p.getUniqueId())) return;
        if (Machines.count(p, "rocket") < 1) { U.msg(p, "&cNemáš raketu. &7Vyrob ji na &bmontážní lince&7: 2× trup, motor a navigace. Nebo si jinou postav &bstavebním plánkem&7: /planek"); return; }
        if (!p.getWorld().getName().equals("ss_survival")) savePadIfEarth(p, pad);
        else p.getPersistentDataContainer().set(U.key("sv_pad"), PersistentDataType.STRING, pad.getX() + "," + pad.getY() + "," + pad.getZ());
        Gui g = new Gui(); g.pad = pad; Inventory inv = Bukkit.createInventory(g, 27, U.c("&8🚀 Kam poletíš?")); g.inv = inv;
        Material[] icon = {Material.GRASS_BLOCK, Material.WHITE_CONCRETE_POWDER, Material.BEACON, Material.MAGMA_BLOCK};
        for (int i = 0; i < DEST.length; i++) {
            String[] d = DEST[i]; boolean here = p.getWorld().getName().equals(d[0]);
            List<String> lore = new ArrayList<>();
            lore.add("&7Palivo: " + SvItems.DEF.get(d[2])[1] + " &7(" + (Machines.count(p, d[2]) > 0 ? "&amáš" : "&cnemáš") + "&7)");
            if (d[3].equals("1")) lore.add("&7Tepelný štít: " + (shield(p) ? "&anamontovaný" : Machines.count(p, "heat_shield") > 0 ? "&enamontuje se při startu" : "&cchybí"));
            if (!d[0].equals("ss_survival")) lore.add(d[0].equals("ss_station") ? "&7Kyslík: &auvnitř stanice je vzduch" : "&7Kyslík: &cvezmi si kyslíkovou helmu!");
            lore.add(""); lore.add(here ? "&8Tady už jsi" : "&eKlikni a startuj!");
            ItemStack it = U.item(icon[i], 1, d[1], lore.toArray(new String[0]));
            inv.setItem(10 + i * 2, U.tag(it, "sv_dest", String.valueOf(i)));
        }
        p.openInventory(inv);
    }
    private void savePadIfEarth(Player p, Block pad) { }
    private boolean shield(Player p) { return p.getPersistentDataContainer().has(U.key("sv_shield")); }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Gui g) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        String t = U.tagOf(e.getCurrentItem(), "sv_dest"); if (t == null) return;
        String[] d = DEST[Integer.parseInt(t)];
        if (p.getWorld().getName().equals(d[0])) return;
        if (Machines.count(p, d[2]) < 1) { U.bar(p, "&cChybí ti palivo: " + SvItems.DEF.get(d[2])[1]); return; }
        if (d[3].equals("1") && !shield(p)) {
            if (Machines.count(p, "heat_shield") < 1) { U.bar(p, "&cNa Venuši potřebuješ tepelný štít!"); return; }
            Machines.take(p, "heat_shield", 1); p.getPersistentDataContainer().set(U.key("sv_shield"), PersistentDataType.BYTE, (byte) 1);
            U.msg(p, "&6🔥 Tepelný štít namontován – na Venuši teď můžeš létat napořád.");
        }
        Machines.take(p, d[2], 1);
        p.closeInventory();
        launch(p, g.pad, d);
    }

    // ---------------- start, let a přistání ----------------
    private List<BlockDisplay> model(Location base) {
        List<BlockDisplay> l = new ArrayList<>();
        float[][] parts = {{-0.6f, 0.4f, -0.6f, 1.2f, 4.2f, 1.2f}, {-0.45f, 4.6f, -0.45f, 0.9f, 0.9f, 0.9f}, {-0.25f, 5.5f, -0.25f, 0.5f, 0.6f, 0.5f}, {-0.07f, 6.1f, -0.07f, 0.14f, 0.7f, 0.14f},
                {-1.1f, 0.4f, -0.08f, 2.2f, 1.4f, 0.16f}, {-0.08f, 0.4f, -1.1f, 0.16f, 1.4f, 2.2f}, {-0.35f, 3.0f, -0.62f, 0.7f, 0.7f, 0.05f}, {-0.45f, 0f, -0.45f, 0.9f, 0.4f, 0.9f}};
        Material[] mats = {Material.WHITE_CONCRETE, Material.RED_CONCRETE, Material.RED_CONCRETE, Material.LIGHTNING_ROD, Material.RED_CONCRETE, Material.RED_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS, Material.GRAY_CONCRETE};
        for (int i = 0; i < parts.length; i++) { float[] q = parts[i]; Material m = mats[i];
            l.add(base.getWorld().spawn(base, BlockDisplay.class, e -> { e.setBlock(m.createBlockData()); e.setTeleportDuration(2); e.setPersistent(false); e.setBrightness(new Display.Brightness(15, 15));
                e.setTransformation(new Transformation(new Vector3f(q[0], q[1], q[2]), new Quaternionf(), new Vector3f(q[3], q[4], q[5]), new Quaternionf())); })); }
        return l;
    }
    private ArmorStand seat(Location l) {
        return l.getWorld().spawn(l, ArmorStand.class, a -> { a.setInvisible(true); a.setGravity(false); a.setInvulnerable(true); a.setPersistent(false); a.setSmall(true); a.setMarker(true); a.addScoreboardTag("sv_rocket_seat"); });
    }
    private void launch(Player p, Block pad, String[] d) {
        flying.add(p.getUniqueId());
        Location base = pad.getLocation().add(0.5, 1, 0.5);
        List<BlockDisplay> rk = model(base);
        ArmorStand st = seat(base.clone().add(0, 2.2, 0)); st.addPassenger(p);
        boolean[] gone = {false};
        new org.bukkit.scheduler.BukkitRunnable() { int t = 0; double h = 0, v = 0;
            @Override public void run() {
                if (!p.isOnline()) { cleanup(rk, st); flying.remove(p.getUniqueId()); cancel(); return; }
                t++;
                if (t <= 60) {   // odpočet
                    if (t % 20 == 1) { int n = 3 - t / 20; p.showTitle(net.kyori.adventure.title.Title.title(U.c("&c&l" + n), U.c("&7Start za…"))); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BIT, 1, 0.8f + n * 0.2f); }
                    base.getWorld().spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, base, 3, 0.6, 0.1, 0.6, 0.02);
                    return;
                }
                if (t == 61) { p.showTitle(net.kyori.adventure.title.Title.title(U.c("&6&l🚀 START!"), U.c("&7Letíš: " + d[1]))); p.playSound(p, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f); p.playSound(p, Sound.ITEM_TRIDENT_RIPTIDE_3, 1, 0.5f); }
                v = Math.min(1.6, v + 0.03); h += v;
                Location l = base.clone().add(0, h, 0);
                for (BlockDisplay b : rk) b.teleport(l);
                st.teleport(l.clone().add(0, 2.2, 0), TeleportFlag.EntityState.RETAIN_PASSENGERS);
                base.getWorld().spawnParticle(Particle.FLAME, l, 25, 0.25, 0.1, 0.25, 0.08);
                base.getWorld().spawnParticle(Particle.LARGE_SMOKE, l, 8, 0.4, 0.2, 0.4, 0.02);
                if (t % 4 == 0) p.playSound(p, Sound.ENTITY_BLAZE_SHOOT, 0.4f, 0.5f);
                if (t == 130) p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0, false, false));
                if (t >= 150 && !gone[0]) { gone[0] = true; cleanup(rk, st); cancel(); arrive(p, d); }
            }
        }.runTaskTimer(pl, 1, 1);
    }
    private void cleanup(List<BlockDisplay> rk, ArmorStand st) { for (BlockDisplay b : rk) b.remove(); st.eject(); st.remove(); }
    private void arrive(Player p, String[] d) {
        World w = SvSurvival.I.world(d[0]);
        Location pad;
        if (d[0].equals("ss_survival")) {
            String s = p.getPersistentDataContainer().get(U.key("sv_pad"), PersistentDataType.STRING);
            if (s != null) { String[] a = s.split(","); pad = new Location(w, Integer.parseInt(a[0]) + 0.5, Integer.parseInt(a[1]) + 1, Integer.parseInt(a[2]) + 0.5); }
            else pad = w.getSpawnLocation().add(0.5, 0, 0.5);
        } else pad = SvSurvival.I.padOf(w).add(0.5, 1, 0.5);
        Location top = pad.clone().add(0, 70, 0);
        p.teleport(top);
        List<BlockDisplay> rk = model(top); ArmorStand st = seat(top.clone().add(0, 2.2, 0)); st.addPassenger(p);
        p.showTitle(net.kyori.adventure.title.Title.title(U.c(d[1]), U.c("&7Přistáváme…")));
        new org.bukkit.scheduler.BukkitRunnable() { int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cleanup(rk, st); flying.remove(p.getUniqueId()); cancel(); return; }
                t++;
                double h = 70 * Math.pow(1 - Math.min(1, t / 90.0), 2);
                Location l = pad.clone().add(0, h, 0);
                for (BlockDisplay b : rk) b.teleport(l);
                st.teleport(l.clone().add(0, 2.2, 0), TeleportFlag.EntityState.RETAIN_PASSENGERS);
                pad.getWorld().spawnParticle(Particle.FLAME, l, 10, 0.25, 0.05, 0.25, 0.04);
                if (t >= 95) {
                    cleanup(rk, st); flying.remove(p.getUniqueId());
                    p.teleport(pad.clone().add(1.5, 0, 0)); p.setFallDistance(0);
                    p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, 1, 1.4f);
                    U.title(p, d[1], d[0].equals("ss_moon") || d[0].equals("ss_venus") ? "&cNezapomeň na kyslíkovou helmu!" : "&aBezpečně přistáno");
                    cancel();
                }
            }
        }.runTaskTimer(pl, 1, 1);
    }
    /** během letu se z rakety nevystupuje */
    @EventHandler public void dismount(EntityDismountEvent e) { if (e.getDismounted().getScoreboardTags().contains("sv_rocket_seat") && e.getEntity() instanceof Player p && flying.contains(p.getUniqueId())) e.setCancelled(true); }
}
