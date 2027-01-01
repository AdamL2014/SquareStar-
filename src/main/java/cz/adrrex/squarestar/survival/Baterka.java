package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Baterka v mobilu: ubývá, když svítí displej, foťák, hra nebo svítilna. Nabíjí se u nabíječky, v posteli, powerbankou a v lobby zadarmo. */
public final class Baterka implements Listener {
    static Baterka I; private static final NamespacedKey KEY = U.key("mobil_baterka"); private static final double RANGE = 4.5; private static final boolean TEST = System.getProperty("ssdebug") != null;
    private final SquareStar pl; private final Map<UUID, Double> val = new HashMap<>(); private final Set<UUID> plug = new HashSet<>();
    Baterka(SquareStar pl) { I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::second, 40, 20); }
    static double get(Player p) { return I.val.computeIfAbsent(p.getUniqueId(), u -> p.getPersistentDataContainer().getOrDefault(KEY, PersistentDataType.DOUBLE, 100.0)); }
    static int pct(Player p) { double b = get(p); return b <= 0 ? 0 : Math.max(1, (int) Math.round(b)); }
    static boolean charging(Player p) { return I.plug.contains(p.getUniqueId()); }
    static boolean empty(Player p) { return get(p) <= 0 && !charging(p); }
    /** obrázek ve stavovém řádku */
    static String icon(Player p) { int b = pct(p); return charging(p) && b < 100 ? "batn" + Math.min(5, (b + 10) / 20) : "bat" + (b <= 20 ? b <= 8 ? 0 : 1 : Math.min(5, (b + 10) / 20)); }
    static void use(Player p, double d) { I.set(p, get(p) - d); }
    private void set(Player p, double d) { val.put(p.getUniqueId(), Math.max(0, Math.min(100, d))); }
    private void save(Player p) { Double d = val.get(p.getUniqueId()); if (d != null) p.getPersistentDataContainer().set(KEY, PersistentDataType.DOUBLE, d); }
    /** nejbližší nabíječka v dosahu */
    private static Location dock(Player p) { Location best = null; double b = RANGE * RANGE; for (var e : SvBlocks.alive("nab_nabijecka")) { if (e.getValue().getWorld() != p.getWorld()) continue; Location l = e.getValue().getLocation().add(.5, .5, .5); double d = l.distanceSquared(p.getLocation().add(0, 1, 0)); if (d < b) { b = d; best = l; } } return best; }
    private static boolean phone(Player p) { for (ItemStack i : p.getInventory().getContents()) if (Telefon.isPhone(i)) return true; return false; }

    private int n;
    private void second() {
        n++; for (Player p : Bukkit.getOnlinePlayers()) {
            if (!Telefon.usable(p.getWorld()) || !phone(p)) { plug.remove(p.getUniqueId()); continue; } Mobil m = pl.survival.mobil; double b = get(p), d = 0; boolean sv = SvSurvival.is(p.getWorld());
            if (sv && p.getGameMode() != GameMode.CREATIVE) { if (Telefon.I.active(p)) d += Telefon.I.shooting(p) ? .055 : .035; if (m.playing(p)) d += .05; if (m.lit(p)) d += .03; }
            if (TEST) d *= 60; double c = 0; Location dock = null; if (!sv) c = 4; else if (p.isSleeping()) c = 6; else if (b < 100 && (dock = dock(p)) != null) c = 1.2;
            boolean was = plug.contains(p.getUniqueId()), now = c > 0 && (b < 100 || was && b - d + c >= 100 && b < 100); if (now) plug.add(p.getUniqueId()); else plug.remove(p.getUniqueId());
            if (now && !was && sv) { Zvuk.phone(p, "nabijim"); U.bar(p, "&a🔌 Mobil se nabíjí  &f" + pct(p) + " %"); }
            if (dock != null) { Location a = dock.clone().add(0, .25, 0), z = p.getLocation().add(0, 1, 0); for (int i = 0; i < 5; i++) p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, a.clone().add(z.clone().subtract(a).toVector().multiply(i / 4.0)), 1, .03, .03, .03, 0); if (!Telefon.I.active(p)) U.bar(p, "&a🔌 Nabíjení  &f" + pct(p) + " %"); }
            double v = Math.max(0, Math.min(100, b - d + c)); if (v == b) continue; set(p, v); if (now && v >= 100) { plug.remove(p.getUniqueId()); if (sv) { Zvuk.phone(p, "hotovo"); U.bar(p, "&a🔋 Mobil je nabitý na 100 %"); } }
            if (d > c) for (int k : new int[]{20, 10, 5}) if (b > k && v <= k) { Zvuk.phone(p, "slaba"); U.bar(p, "&c🪫 Slabá baterie: &f" + k + " %  &7Nabij mobil u nabíječky nebo ve spánku"); }
            if (v <= 0 && b > 0) dead(p);
        }
        if (n % 60 == 0) for (Player p : Bukkit.getOnlinePlayers()) save(p);
    }
    private void dead(Player p) { Zvuk.phone(p, "vybito"); Telefon.I.off(p); pl.survival.mobil.off(p); U.title(p, "&c&l🪫", "&7Mobil se vybil"); }
    /** nejde zapnout: blikne prázdná baterka */
    static void refuse(Player p) { Zvuk.phone(p, "vybito"); U.title(p, "&c&l🪫", "&7Vybito! Nabij ho &fnabíječkou&7, &fpowerbankou &7nebo se vyspi"); }

    @EventHandler(priority = EventPriority.HIGH) public void bank(PlayerInteractEvent e) {
        if (!e.getAction().isRightClick() || !SvItems.is(e.getItem(), "powerbanka")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); if (!phone(p)) { U.bar(p, "&7Nemáš u sebe mobil"); return; } if (get(p) > 95) { U.bar(p, "&7Mobil je skoro plný, powerbanku si nech"); return; }
        e.getItem().setAmount(e.getItem().getAmount() - 1); set(p, get(p) + 60); Zvuk.phone(p, "nabijim"); p.spawnParticle(Particle.ELECTRIC_SPARK, p.getEyeLocation().add(p.getLocation().getDirection()), 14, .2, .2, .2, .05); U.bar(p, "&a🔋 Nabito na &f" + pct(p) + " %");
    }
    @EventHandler public void quit(PlayerQuitEvent e) { save(e.getPlayer()); val.remove(e.getPlayer().getUniqueId()); plug.remove(e.getPlayer().getUniqueId()); }
    public void shutdown() { for (Player p : Bukkit.getOnlinePlayers()) save(p); }
}
