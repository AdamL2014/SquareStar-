package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBedEnterEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Přeskočení noci: kdo si lehne, spustí hlasování v chatu. Za 20 s: víc ANO než NE (spáč = ANO) → den. Když všichni ANO, hned. */
public class SvSleep implements Listener, CommandExecutor {
    private final SquareStar pl;
    private final Set<UUID> yes = new HashSet<>(), no = new HashSet<>();
    private boolean running;
    private org.bukkit.scheduler.BukkitTask timer;

    public SvSleep(SquareStar pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        var c = pl.getCommand("noc"); if (c != null) c.setExecutor(this);
    }
    private World world() { return Bukkit.getWorld(SvSurvival.SURV); }
    private static boolean night(World w) { long t = w.getTime(); return t >= 12542 && t <= 23460 || w.isThundering(); }

    @EventHandler public void bed(PlayerBedEnterEvent e) {
        Player p = e.getPlayer(); World w = world();
        if (w == null || p.getWorld() != w || e.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK || !night(w)) return;
        if (!running) start(p); else vote(p, true);
    }

    private void start(Player by) {
        running = true; yes.clear(); no.clear(); yes.add(by.getUniqueId());
        for (Player p : world().getPlayers()) {
            if (p == by) { U.msg(p, "&e🌙 Spustil jsi hlasování o přeskočení noci."); continue; }
            Component m = U.c("&e🌙 &f" + by.getName() + " &ejde spát. &fChceš přeskočit noc? ")
                    .append(U.c("&a&l[ANO]").clickEvent(ClickEvent.runCommand("/noc ano")).hoverEvent(HoverEvent.showText(U.c("&aPřeskočit noc"))))
                    .append(Component.text(" "))
                    .append(U.c("&c&l[NE]").clickEvent(ClickEvent.runCommand("/noc ne")).hoverEvent(HoverEvent.showText(U.c("&cNechat noc"))));
            p.sendMessage(m);
        }
        check();
        timer = Bukkit.getScheduler().runTaskLater(pl, this::finish, 20 * 20);
    }
    private void vote(Player p, boolean y) {
        if (!running) { U.msg(p, "&7Teď se o noci nehlasuje."); return; }
        if (y) { no.remove(p.getUniqueId()); yes.add(p.getUniqueId()); } else { yes.remove(p.getUniqueId()); no.add(p.getUniqueId()); }
        U.msg(p, y ? "&a✔ Hlasoval jsi pro přeskočení noci." : "&c✖ Hlasoval jsi proti.");
        check();
    }
    /** všichni ve survivalu řekli ANO -> hned */
    private void check() {
        World w = world(); if (w == null) return;
        long all = w.getPlayers().size();
        if (all > 0 && yes.size() >= all) finish();
    }
    private void finish() {
        if (!running) return; running = false; if (timer != null) timer.cancel();
        World w = world(); if (w == null) return;
        boolean ok = yes.size() > no.size();
        if (ok && night(w)) { w.setTime(0); w.setStorm(false); w.setThundering(false);
            for (Player p : w.getPlayers()) { U.msg(p, "&e☀ Noc byla přeskočena! &7(" + yes.size() + " ANO / " + no.size() + " NE)"); p.playSound(p, org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f); } }
        else for (Player p : w.getPlayers()) U.msg(p, "&7🌙 Noc se nepřeskočí &8(" + yes.size() + " ANO / " + no.size() + " NE)");
        yes.clear(); no.clear();
    }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!(s instanceof Player p)) return true;
        if (world() == null || p.getWorld() != world()) { U.msg(p, "&7Hlasovat o noci jde jen ve survivalu."); return true; }
        vote(p, a.length == 0 || !a[0].equalsIgnoreCase("ne"));
        return true;
    }
}
