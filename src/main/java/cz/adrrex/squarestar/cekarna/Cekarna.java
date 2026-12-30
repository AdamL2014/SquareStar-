package cz.adrrex.squarestar.cekarna;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Samostatný malý server „čekárna“: když se SquareStar aktualizuje, hráči sem přejdou, zahrají si na automatu
 * a jakmile hlavní server zase běží, plugin je sám pošle zpátky.
 */
public final class Cekarna extends JavaPlugin implements Listener {
    private final Map<UUID, Arkada> games = new HashMap<>(); private final Map<UUID, Long> came = new HashMap<>(); private final BitSet cabins = new BitSet(); private final Map<UUID, Integer> cabin = new HashMap<>();
    private World w; private Ping.Addr main; private volatile boolean up; private volatile long downAt; private int back = -1;

    @Override public void onEnable() {
        getConfig().addDefault("hlavni-server", "squarestar.minekeep.gg"); getConfig().options().copyDefaults(true); saveConfig();
        main = Ping.Addr.of(getConfig().getString("hlavni-server", "squarestar.minekeep.gg"));
        try { if (Ping.allowTransfers()) getLogger().warning(">>> Prepojovani zapnuto. RESTARTUJ jeste jednou tenhle server, pak je cekarna hotova. <<<"); } catch (Exception e) { getLogger().warning("server.properties: " + e); }
        w = new WorldCreator("cekarna").generator(new ChunkGenerator() { }).generateStructures(false).createWorld();
        w.setTime(18000); w.setDifficulty(Difficulty.PEACEFUL); w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setGameRule(GameRule.DO_WEATHER_CYCLE, false); w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setStorm(false);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, () -> { for (Arkada a : List.copyOf(games.values())) a.tick(); }, 1, 1);
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> { boolean ok = Ping.is(main, Ping.MAIN); if (!ok) downAt = System.currentTimeMillis(); up = ok; }, 20, 40);
        getServer().getScheduler().runTaskTimer(this, this::second, 20, 20);
        getLogger().info("Cekarna bezi. Hraci se budou vracet na " + main);
    }
    @Override public void onDisable() { for (Arkada a : games.values()) a.close(); }

    /** vrátit hráče: hlavní server běží a od příchodu hráče už byl vypnutý (nebo hráč čeká přes minutu a půl) */
    private void second() {
        long now = System.currentTimeMillis(); List<Player> go = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Arkada a = games.get(p.getUniqueId()); long c = came.getOrDefault(p.getUniqueId(), now), s = (now - c) / 1000; boolean ready = up && (downAt > c || s > 90);
            if (a != null) a.status(ready ? "✔ SquareStar běží – za chvilku letíš zpátky!" : "⟳ SquareStar se aktualizuje " + s / 60 + ":" + String.format("%02d", s % 60) + " – vrátím tě sám"); if (ready) go.add(p);
        }
        if (go.isEmpty()) { back = -1; return; } if (back < 0) back = 6;
        if (--back > 0) { for (Player p : go) { p.sendActionBar(Component.text("Zpátky na SquareStar za " + back + " s", NamedTextColor.GREEN)); if (back <= 3) p.playSound(p, Sound.BLOCK_NOTE_BLOCK_PLING, .7f, 1.2f); } return; }
        back = -1; int i = 0; for (Player p : go) getServer().getScheduler().runTaskLater(this, () -> { if (p.isOnline()) p.transfer(main.host(), main.port()); }, i++ * 6L);
    }

    @EventHandler public void spawn(org.spigotmc.event.player.PlayerSpawnLocationEvent e) { e.setSpawnLocation(new Location(w, .5, 100, -40, 0, 0)); }
    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer(); e.joinMessage(null); came.put(p.getUniqueId(), System.currentTimeMillis()); p.setGameMode(GameMode.ADVENTURE); p.setAllowFlight(true); p.setFlying(true); p.getInventory().clear();
        int k = cabins.nextClearBit(0); cabins.set(k); cabin.put(p.getUniqueId(), k); Location at = new Location(w, k * 48 + .5, 100, .5); deck(at);
        getServer().getScheduler().runTaskLater(this, () -> { if (!p.isOnline()) return; games.put(p.getUniqueId(), new Arkada(this, p, at));
            p.showTitle(Title.title(Component.text("🎮 ČEKÁRNA", NamedTextColor.GOLD), Component.text("Zahraj si, než se server aktualizuje", NamedTextColor.GRAY))); }, 15);
    }
    /** malá paluba kolem automatu */
    private void deck(Location c) {
        int X = c.getBlockX(), Y = c.getBlockY() - 1, Z = c.getBlockZ();
        for (int x = -4; x <= 4; x++) for (int z = -3; z <= 5; z++) { if (Math.abs(x) == 4 && (z == -3 || z == 5)) continue; boolean rim = Math.abs(x) == 4 || z == -3 || z == 5;
            w.getBlockAt(X + x, Y, Z + z).setType(rim ? Material.POLISHED_BLACKSTONE : (x + z & 1) == 0 ? Material.SMOOTH_STONE : Material.POLISHED_ANDESITE, false); if (rim && (x + z) % 4 == 0) w.getBlockAt(X + x, Y, Z + z).setType(Material.OCHRE_FROGLIGHT, false); }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); e.quitMessage(null); Arkada a = games.remove(u); if (a != null) a.close(); Integer k = cabin.remove(u); if (k != null) cabins.clear(k); came.remove(u); }
    @EventHandler public void input(PlayerInputEvent e) { Arkada a = games.get(e.getPlayer().getUniqueId()); var i = e.getInput(); if (a != null && !i.isSneak()) a.release(); if (a != null) a.input(i.isForward(), i.isBackward(), i.isLeft(), i.isRight(), i.isJump()); }
    @EventHandler public void dismount(EntityDismountEvent e) { if (e.getEntity() instanceof Player p && games.get(p.getUniqueId()) instanceof Arkada a && a.seat(e.getDismounted()) && p.isOnline()) { e.setCancelled(true); a.back(); } }
    @EventHandler public void hurt(EntityDamageEvent e) { e.setCancelled(true); }
    @EventHandler public void food(FoodLevelChangeEvent e) { e.setCancelled(true); }
    @EventHandler public void brk(BlockBreakEvent e) { if (!e.getPlayer().isOp()) e.setCancelled(true); }
    @EventHandler public void put(BlockPlaceEvent e) { if (!e.getPlayer().isOp()) e.setCancelled(true); }
    @EventHandler public void ping(PaperServerListPingEvent e) { e.motd(Component.text("★ SquareStar – čekárna ★", NamedTextColor.GOLD).insertion(Ping.WAIT)); }
}
