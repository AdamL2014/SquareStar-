package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

import java.util.*;
import java.util.function.Function;

/** Hudba k bossům (smyčky navazují přesně na tick) a návrat po smrti: kdo padne v boji s bossem, oživne u něj i s věcmi. */
public final class BossHudba implements Listener {
    private static BossHudba I; private static final class Song { String key; int len, next, until; }
    /** délky smyček v tickách: 32 taktů po 40, 40 taktů po 32, 32 taktů po 36 */
    static final Map<String, Integer> LEN = Map.of("led1", 1280, "led2", 1280, "souboj", 1152); private final SquareStar pl; private final Map<UUID, Song> on = new HashMap<>();
    /** místa pro návrat: kdo z bossů si hráče „drží“, vrátí mu místo, kde ožije */
    static final List<Function<Player, Location>> BACK = new ArrayList<>(); private final Map<UUID, Location> dead = new HashMap<>();
    BossHudba(SquareStar pl) { I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20, 1); }

    private static final long T0 = System.nanoTime();
    /** tiky podle skutečných hodin – klient přehrává hudbu v reálném čase, i když server zrovna zpomalí nebo dohání */
    private static int now() { return (int) ((System.nanoTime() - T0) / 50_000_000L); }
    /** ať hraje (volá se opakovaně, dokud souboj trvá; když volání ustane, hudba do 4 s ztichne) */
    static void keep(Player p, String key) {
        if (I == null) return; Song s = I.on.get(p.getUniqueId()); int now = now(); if (s == null || !s.key.equals(key)) { if (s == null) p.stopSound(SoundCategory.RECORDS); else p.stopSound("squarestar:boss." + s.key, SoundCategory.RECORDS); s = new Song(); s.key = key; s.len = LEN.getOrDefault(key, 1280); s.next = now; I.on.put(p.getUniqueId(), s); I.play(p, s, now); } s.until = now + 80;
    }
    static void once(Player p, String key) { stop(p); p.stopSound(SoundCategory.RECORDS); p.playSound(p, "squarestar:boss." + key, SoundCategory.RECORDS, 1, 1); }
    static void stop(Player p) { if (I != null && I.on.remove(p.getUniqueId()) != null) for (String k : LEN.keySet()) p.stopSound("squarestar:boss." + k, SoundCategory.RECORDS); }
    private void play(Player p, Song s, int now) { s.next = now + s.len; p.playSound(p, "squarestar:boss." + s.key, SoundCategory.RECORDS, .9f, 1); }
    private void tick() { int now = now(); for (UUID u : new ArrayList<>(on.keySet())) { Player p = Bukkit.getPlayer(u); Song s = on.get(u); if (p == null) on.remove(u); else if (now > s.until) stop(p); else if (now >= s.next) play(p, s, now); } }

    // ---------------- smrt v souboji ----------------
    @EventHandler(priority = EventPriority.LOW) public void death(org.bukkit.event.entity.PlayerDeathEvent e) {
        Player p = e.getEntity(); if (!SvSurvival.is(p.getWorld()) || p.getKiller() != null && p.getKiller() != p) return; for (var f : BACK) { Location l = f.apply(p); if (l == null) continue; dead.put(p.getUniqueId(), l); e.setKeepInventory(true); e.getDrops().clear(); e.setKeepLevel(true); e.setDroppedExp(0); return; }
    }
    /** kde hráč po smrti u bosse ožije (null = normálně doma) */
    static Location respawn(Player p) { Location l = I == null ? null : I.dead.remove(p.getUniqueId()); if (l != null) Bukkit.getScheduler().runTaskLater(I.pl, () -> { if (!p.isOnline()) return; p.setNoDamageTicks(60); p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.RESISTANCE, 80, 4, false, false, true)); p.playSound(p, Sound.ITEM_TOTEM_USE, .5f, 1.3f); cz.adrrex.squarestar.U.title(p, "&a&l❤ Zpátky do boje!", "&7Všechny věci ti zůstaly"); }, 3); return l; }
    @EventHandler public void quit(PlayerQuitEvent e) { on.remove(e.getPlayer().getUniqueId()); }
}
