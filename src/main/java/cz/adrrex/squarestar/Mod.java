package cz.adrrex.squarestar;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Moderace: /mute, /unmute, /ban, /unban, /warn, /warns, /history, /kick2 (Basic).
 * Čas: 10m, 2h, 3d, 1w nebo bez času = navždy. Data v squarestar-data/mod.yml (přežijí restart).
 * Pomocník (helper) smí mute/warn/kick, ban jen admin.
 */
public final class Mod implements CommandExecutor, TabCompleter, Listener {
    public static final String[] CMDS = {"mute", "unmute", "ban", "unban", "warn", "warns", "history", "mutelist", "banlist"};
    private static final Set<String> BLOCKED_WHEN_MUTED = Set.of("msg", "r", "tell", "w", "me", "pc", "sc", "helpop", "report", "squarestar:msg", "squarestar:r", "minecraft:msg", "minecraft:tell", "minecraft:me", "minecraft:w");
    private final SquareStar pl;
    private final File file;
    private final YamlConfiguration y;

    public Mod(SquareStar pl) {
        this.pl = pl;
        file = pl.dataFile("mod.yml");
        y = YamlConfiguration.loadConfiguration(file);
    }
    private synchronized void save() { try { y.save(file); } catch (Exception e) { pl.getLogger().warning("mod.yml: " + e.getMessage()); } }

    private boolean staff(CommandSender s) { return !(s instanceof Player p) || p.isOp() || pl.ranks.of(p).admin || p.hasPermission("squarestar.helper"); }
    private boolean admin(CommandSender s) { return !(s instanceof Player p) || p.isOp() || p.hasPermission("squarestar.admin"); }

    /** "10m" -> ms; null = navždy; -1 = to není čas */
    static Long dur(String s) {
        if (s == null) return null;
        var m = java.util.regex.Pattern.compile("(\\d+)([smhdw])").matcher(s.toLowerCase(Locale.ROOT));
        if (!m.matches()) return -1L;
        long n = Long.parseLong(m.group(1));
        return n * switch (m.group(2)) { case "s" -> 1000L; case "m" -> 60_000L; case "h" -> 3_600_000L; case "d" -> 86_400_000L; default -> 604_800_000L; };
    }
    static String left(long until) {
        if (until <= 0) return "navždy";
        long s = Math.max(0, (until - System.currentTimeMillis()) / 1000);
        if (s >= 86400) return (s / 86400) + " d " + (s % 86400 / 3600) + " h";
        if (s >= 3600) return (s / 3600) + " h " + (s % 3600 / 60) + " min";
        if (s >= 60) return (s / 60) + " min";
        return s + " s";
    }
    private static String join(String[] a, int from) { return from >= a.length ? "" : String.join(" ", Arrays.copyOfRange(a, from, a.length)); }
    @SuppressWarnings("deprecation") private static OfflinePlayer target(String name) { Player o = Bukkit.getPlayerExact(name); return o != null ? o : Bukkit.getOfflinePlayer(name); }
    private void staffMsg(String m) { for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) ChatFree.send(o, U.c(m)); Bukkit.getConsoleSender().sendMessage(U.c(m)); }
    private void log(String id, String what) {
        List<String> h = new ArrayList<>(y.getStringList("history." + id));
        h.add(new SimpleDateFormat("d.M. HH:mm").format(new Date()) + " " + what);
        while (h.size() > 30) h.remove(0);
        y.set("history." + id, h);
    }

    // ---------- veřejné dotazy (chat, web) ----------
    public boolean muted(UUID id) {
        if (!y.contains("mutes." + id)) return false;
        long until = y.getLong("mutes." + id + ".until");
        if (until > 0 && until < System.currentTimeMillis()) { y.set("mutes." + id, null); save(); return false; }
        return true;
    }
    public String muteInfo(UUID id) { Player p = Bukkit.getPlayer(id); return muteText(p != null && Lang.en(p), left(y.getLong("mutes." + id + ".until")), y.getString("mutes." + id + ".reason", "-")); }
    /** celá zpráva o ztlumení v JEDNOM jazyce hráče (český důvod se u angličtiny přeloží, pokud je to známá fráze) */
    static String muteText(boolean en, String len, String reason) {
        if (!en) return "&cMáš ztlumený chat (" + len + "). &7Důvod: &f" + reason;
        String r = reason.toLowerCase(Locale.ROOT).replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u").replace("ů", "u").replace("ý", "y").replace("č", "c").replace("ď", "d").replace("ě", "e").replace("ň", "n").replace("ř", "r").replace("š", "s").replace("ť", "t").replace("ž", "z");
        String reasonEn = r.contains("nehodn") || r.contains("chovani") ? "Inappropriate behavior in chat" : r.contains("spam") ? "Spam" : r.contains("nadav") || r.contains("vulg") || r.contains("urazk") ? "Insults / vulgar language" : r.contains("reklam") ? "Advertising" : r.contains("varovani") ? "Repeated warnings" : r.contains("caps") ? "Excessive caps" : reason;
        return "&cYou are muted (" + len.replace("navždy", "permanently") + "). &7Reason: &f" + reasonEn;
    }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        String n = c.getName();
        if (!staff(s)) { ChatFree.send(s, U.tc(s, "&cTenhle příkaz je jen pro tým serveru.")); return true; }
        if ((n.equals("ban") || n.equals("unban")) && !admin(s)) { ChatFree.send(s, U.tc(s, "&cBan může dát jen admin.")); return true; }
        switch (n) {
            case "mute", "ban" -> {
                if (a.length == 0) { ChatFree.send(s, U.tc(s, "&e/" + n + " <hráč> [10m/2h/3d/1w] [důvod]")); return true; }
                OfflinePlayer t = target(a[0]);
                if (t.isOp() && s instanceof Player sp && !sp.isOp()) { ChatFree.send(s, U.tc(s, "&cNa operátora nejde.")); return true; }
                Long d = a.length > 1 ? dur(a[1]) : null;
                boolean hasTime = d != null && d > 0;
                String reason = join(a, hasTime ? 2 : 1); if (reason.isBlank()) reason = n.equals("ban") ? "Porušení pravidel" : "Nevhodné chování v chatu";
                long until = hasTime ? System.currentTimeMillis() + d : 0;
                String key = n.equals("ban") ? "bans." + t.getUniqueId() : "mutes." + t.getUniqueId();
                y.set(key + ".until", until); y.set(key + ".reason", reason); y.set(key + ".by", s.getName()); y.set(key + ".name", a[0]);
                log(t.getUniqueId().toString(), (n.equals("ban") ? "BAN " : "MUTE ") + left(until) + " – " + reason + " (" + s.getName() + ")");
                save();
                String len = left(until);
                if (n.equals("ban")) {
                    if (t instanceof Player p) p.kick(U.c("&c&lBan na SquareStaru\n\n&7Důvod: &f" + reason + "\n&7Délka: &f" + len));
                    U.all("&c⛔ " + a[0] + " &7dostal ban &8(" + len + ")&7: &f" + reason);
                } else {
                    if (t instanceof Player p) ChatFree.send(p, U.c(U.PREFIX + muteText(Lang.en(p), len, reason).replace("Máš ztlumený chat", "Byl jsi ztlumen").replace("You are muted", "You have been muted")));
                    staffMsg("&7" + s.getName() + " ztlumil &e" + a[0] + " &8(" + len + ")&7: " + reason);
                }
                ChatFree.send(s, U.tc(s, "&a✔ Hotovo."));
            }
            case "unmute", "unban" -> {
                if (a.length == 0) { ChatFree.send(s, U.tc(s, "&e/" + n + " <hráč>")); return true; }
                OfflinePlayer t = target(a[0]);
                String key = (n.equals("unban") ? "bans." : "mutes.") + t.getUniqueId();
                if (!y.contains(key)) { ChatFree.send(s, U.tc(s, "&7" + a[0] + (n.equals("unban") ? " nemá ban." : " není ztlumený."))); return true; }
                y.set(key, null); log(t.getUniqueId().toString(), n.toUpperCase(Locale.ROOT) + " (" + s.getName() + ")"); save();
                if (t instanceof Player p && n.equals("unmute")) U.msg(p, "&aUž můžeš zase psát do chatu.");
                staffMsg("&7" + s.getName() + (n.equals("unban") ? " zrušil ban: &e" : " odtlumil: &e") + a[0]);
            }
            case "warn" -> {
                if (a.length < 2) { ChatFree.send(s, U.tc(s, "&e/warn <hráč> <důvod>")); return true; }
                OfflinePlayer t = target(a[0]); String reason = join(a, 1), id = t.getUniqueId().toString();
                int count = y.getInt("warns." + id, 0) + 1; y.set("warns." + id, count);
                log(id, "WARN – " + reason + " (" + s.getName() + ")"); save();
                if (t instanceof Player p) { U.title(p, "&c⚠ Varování", "&f" + reason); U.msg(p, "&c⚠ Varování č. " + count + ": &f" + reason); }
                staffMsg("&7" + s.getName() + " varoval &e" + a[0] + " &8(" + count + ". varování)&7: " + reason);
                // 3. varování = automaticky mute na 1 hodinu
                if (count % 3 == 0) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "squarestar:mute " + a[0] + " 1h 3 varování");
            }
            case "warns", "history" -> {
                if (a.length == 0) { ChatFree.send(s, U.tc(s, "&e/" + n + " <hráč>")); return true; }
                OfflinePlayer t = target(a[0]); String id = t.getUniqueId().toString();
                ChatFree.send(s, U.tc(s, "&6&l" + a[0] + " &7– varování: &e" + y.getInt("warns." + id, 0) + (muted(t.getUniqueId()) ? " &8| &c🔇 ztlumen" : "") + (y.contains("bans." + id) ? " &8| &c⛔ ban" : "")));
                for (String h : y.getStringList("history." + id)) ChatFree.send(s, U.tc(s, "&8• &7" + h));
            }
            case "mutelist", "banlist" -> {
                String sec = n.equals("banlist") ? "bans" : "mutes";
                var cs = y.getConfigurationSection(sec);
                if (cs == null || cs.getKeys(false).isEmpty()) { ChatFree.send(s, U.tc(s, "&7Seznam je prázdný.")); return true; }
                for (String k : cs.getKeys(false)) ChatFree.send(s, U.tc(s, "&e" + cs.getString(k + ".name", k) + " &8– &7" + left(cs.getLong(k + ".until")) + " &8– &f" + cs.getString(k + ".reason", "")));
            }
        }
        return true;
    }

    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        if (a.length == 1) { List<String> r = new ArrayList<>(); for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase(Locale.ROOT).startsWith(a[0].toLowerCase(Locale.ROOT))) r.add(p.getName()); return r; }
        if (a.length == 2 && (c.getName().equals("mute") || c.getName().equals("ban"))) return List.of("10m", "1h", "1d", "7d");
        return List.of();
    }

    // ---------- vynucení ----------
    @EventHandler(priority = EventPriority.LOWEST) public void chat(AsyncChatEvent e) {
        if (muted(e.getPlayer().getUniqueId())) { e.setCancelled(true); ChatFree.send(e.getPlayer(), U.c(muteInfo(e.getPlayer().getUniqueId()))); }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void cmd(PlayerCommandPreprocessEvent e) {
        String c = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        if (BLOCKED_WHEN_MUTED.contains(c) && muted(e.getPlayer().getUniqueId())) { e.setCancelled(true); ChatFree.send(e.getPlayer(), U.c(muteInfo(e.getPlayer().getUniqueId()))); }
    }
    @EventHandler public void login(AsyncPlayerPreLoginEvent e) {
        String key = "bans." + e.getUniqueId();
        if (!y.contains(key)) return;
        long until = y.getLong(key + ".until");
        if (until > 0 && until < System.currentTimeMillis()) { y.set(key, null); save(); return; }
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, U.c("&c&lBan na SquareStaru\n\n&7Důvod: &f" + y.getString(key + ".reason", "-") + "\n&7Zbývá: &f" + left(until)));
    }
}
