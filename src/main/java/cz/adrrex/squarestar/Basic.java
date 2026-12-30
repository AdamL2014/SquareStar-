package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** Běžné serverové příkazy: msg/r, ping, pravidla, discord, afk, online, report, helpop, staff chat, vanish, gm, bc, clearchat, heal, tphere. */
public final class Basic implements CommandExecutor, TabCompleter, Listener {
    private final SquareStar pl;
    private final Map<UUID, UUID> lastMsg = new HashMap<>();
    private final Set<UUID> afk = new HashSet<>();
    public static final Set<UUID> vanished = new HashSet<>();
    private final Map<UUID, Long> reportCd = new HashMap<>();

    public Basic(SquareStar pl) { Bukkit.getScheduler().runTaskTimer(SquareStar.getPlugin(SquareStar.class), this::afkTick, 40, 20); this.pl = pl; }

    public static final String[] PLAYER_CMDS = {"msg", "r", "ping", "kino", "adrian", "odznak", "pravidla", "discord", "afk", "online", "report", "helpop", "stats", "kosmetika", "jazyk", "hry", "emoji"};
    public static final String[] STAFF_CMDS = {"sc", "vanish", "gm", "bc", "clearchat", "heal", "tphere", "sudo", "tp2", "feed", "god", "invsee", "ec", "freeze", "kick2", "speed", "admin"};
    public static final Set<UUID> frozen = new HashSet<>();

    private boolean staff(CommandSender s) { return !(s instanceof Player p) || p.isOp() || pl.ranks.of(p).admin || p.hasPermission("squarestar.helper"); }
    private boolean admin(CommandSender s) { return !(s instanceof Player p) || p.isOp() || p.hasPermission("squarestar.admin"); }
    private void staffMsg(String m) { for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) ChatFree.send(o, U.c(m)); Bukkit.getConsoleSender().sendMessage(U.c(m)); }
    private static String join(String[] a, int from) { return String.join(" ", Arrays.copyOfRange(a, from, a.length)); }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        Player p = s instanceof Player pp ? pp : null;
        String n = c.getName();
        if (Arrays.asList(STAFF_CMDS).contains(n) && !staff(s)) { ChatFree.send(s, U.tc(s, "&cTenhle příkaz je jen pro tým serveru.")); return true; }
        switch (n) {
            case "msg" -> {
                if (a.length < 2) { ChatFree.send(s, U.tc(s, "&e/msg <hráč> <zpráva>")); return true; }
                Player t = Bukkit.getPlayerExact(a[0]);
                if (t == null || (vanished.contains(t.getUniqueId()) && !staff(s))) { ChatFree.send(s, U.tc(s, "&cHráč není online.")); return true; }
                pm(s, t, join(a, 1));
            }
            case "r" -> {
                if (p == null) return true;
                Player t = lastMsg.containsKey(p.getUniqueId()) ? Bukkit.getPlayer(lastMsg.get(p.getUniqueId())) : null;
                if (t == null) { U.msg(p, "&cNemáš komu odpovědět."); return true; }
                if (a.length == 0) { U.msg(p, "&e/r <zpráva>"); return true; }
                pm(p, t, join(a, 0));
            }
            case "ping" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;
                if (t == null) return true;
                int ms = t.getPing();
                ChatFree.send(s, U.tc(s, "&7Ping " + (t == p ? "" : t.getName() + " ") + ": " + (ms < 80 ? "&a" : ms < 180 ? "&e" : "&c") + ms + " ms"));
            }
            case "pravidla" -> {
                for (String r : pl.getConfig().getStringList("rules").isEmpty() ? List.of(
                        "&6&l♂ PRAVIDLA SQUARESTAR ♂",
                        "&e1. &fBuď slušný – žádné nadávky, urážky ani spam.",
                        "&e2. &fŽádné cheaty, hacky, makra ani X-ray.",
                        "&e3. &fNezneužívej chyby (bugy) – nahlas je přes &e/report&f.",
                        "&e4. &fŽádná reklama na jiné servery.",
                        "&e5. &fNesdílej osobní údaje (adresa, telefon...).",
                        "&e6. &fPoslouchej tým serveru.",
                        "&7Porušení = varování, kick nebo ban.") : pl.getConfig().getStringList("rules"))
                    ChatFree.send(s, U.tc(s, p == null ? r : Lang.t(p, r)));
            }
            case "discord" -> {
                String d = pl.getConfig().getString("links.discord", "");
                ChatFree.send(s, U.tc(s, d.isEmpty() ? "&7Discord zatím nemáme – sleduj &bsquarestar.netlify.app" : "&9&lDiscord: &f" + d)
                        .clickEvent(d.isEmpty() ? null : net.kyori.adventure.text.event.ClickEvent.openUrl(d)));
            }
            case "afk" -> { if (p != null) setAfk(p, !afk.contains(p.getUniqueId())); }
            case "online" -> {
                List<String> names = new ArrayList<>();
                for (Player o : Bukkit.getOnlinePlayers()) if (!vanished.contains(o.getUniqueId()) || staff(s))
                    names.add(pl.ranks.of(o).color + o.getName() + (afk.contains(o.getUniqueId()) ? " &7(AFK)" : ""));
                ChatFree.send(s, U.tc(s, "&6&lOnline (" + names.size() + "): &r" + String.join("&7, ", names)));
            }
            case "report" -> {
                if (p == null || a.length < 2) { ChatFree.send(s, U.tc(s, "&e/report <hráč> <důvod>")); return true; }
                long now = System.currentTimeMillis();
                if (now - reportCd.getOrDefault(p.getUniqueId(), 0L) < 60_000) { U.msg(p, "&cDalší report můžeš poslat za minutu."); return true; }
                reportCd.put(p.getUniqueId(), now);
                staffMsg("&c&l⚑ REPORT &f" + p.getName() + " &7nahlásil &c" + a[0] + "&7: &f" + join(a, 1));
                for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) o.playSound(o.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1);
                U.msg(p, "&aDíky! Report jsme poslali týmu serveru.");
            }
            case "helpop" -> {
                if (p == null || a.length == 0) { ChatFree.send(s, U.tc(s, "&e/helpop <otázka>")); return true; }
                staffMsg("&b&l? HELPOP &f" + p.getName() + "&7: &f" + join(a, 0));
                U.msg(p, "&aZpráva odeslána týmu. Brzy ti někdo odpoví.");
            }
            case "stats" -> { if (p != null) pl.stats.show(p); }
            case "kosmetika" -> { if (p != null && pl.games.of(p) == null) pl.cosmetics.open(p); }
            case "emoji" -> ChatFree.send(s, U.c(Emojis.list()));
            case "kino", "cinema" -> { if (p != null) pl.fx.openVidrift(p); }
            case "odznak" -> { if (p != null) pl.ranks.choose(p, a); }
            case "adrian", "ukolnik" -> { if (p != null && pl.games.of(p) == null && pl.rpg != null) pl.rpg.go(p); }
            case "jazyk" -> { if (p != null) pl.intro.openLang(p); }
            case "hry" -> { if (p != null) pl.games.openMenu(p); }
            // ---------- tým ----------
            case "sc" -> {
                if (a.length == 0) { ChatFree.send(s, U.tc(s, "&e/sc <zpráva> &7– chat jen pro tým")); return true; }
                staffMsg("&d&l[TÝM] &f" + s.getName() + "&7: &d" + join(a, 0));
            }
            case "vanish" -> {
                if (p == null) return true;
                boolean on = vanished.add(p.getUniqueId());
                if (!on) vanished.remove(p.getUniqueId());
                for (Player o : Bukkit.getOnlinePlayers()) if (o != p && !staff(o)) { if (on) o.hidePlayer(pl, p); else o.showPlayer(pl, p); }
                U.msg(p, on ? "&a&lNeviditelný &7– hráči tě nevidí." : "&7Jsi zase viditelný.");
            }
            case "gm" -> {
                if (!admin(s) || p == null) { ChatFree.send(s, U.tc(s, "&cJen pro admina.")); return true; }
                GameMode m = switch (a.length == 0 ? "" : a[0]) { case "1", "c" -> GameMode.CREATIVE; case "2", "a" -> GameMode.ADVENTURE; case "3", "sp" -> GameMode.SPECTATOR; default -> GameMode.SURVIVAL; };
                p.setGameMode(m); U.msg(p, "&aRežim: &e" + m.name().toLowerCase(Locale.ROOT));
            }
            case "bc" -> {
                if (!admin(s)) { ChatFree.send(s, U.tc(s, "&cJen pro admina.")); return true; }
                if (a.length == 0) { ChatFree.send(s, U.tc(s, "&e/bc <zpráva>")); return true; }
                String m = join(a, 0);
                // oznámení přeložené do jazyka každého hráče (CZ/EN)
                Bukkit.getScheduler().runTaskAsynchronously(pl, () -> {
                    Translate.Res en = Translate.to(m, "en"), cs = Translate.to(m, "cs");
                    Bukkit.getScheduler().runTask(pl, () -> {
                        for (Player o : Bukkit.getOnlinePlayers()) {
                            boolean wantEn = Lang.en(o);
                            String txt = wantEn ? (en != null ? en.text() : m) : (cs != null ? cs.text() : m);
                            ChatFree.send(o, U.c("")); ChatFree.send(o, U.c((wantEn ? "&c&l⚑ ANNOUNCEMENT &8» &f" : "&c&l⚑ OZNÁMENÍ &8» &f") + txt)); ChatFree.send(o, U.c(""));
                            o.playSound(o.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 1.2f);
                        }
                        Bukkit.getConsoleSender().sendMessage(U.c("&c[OZNÁMENÍ] &f" + m));
                    });
                });
            }
            case "clearchat" -> {
                for (Player o : Bukkit.getOnlinePlayers()) { if (!staff(o)) for (int i = 0; i < 100; i++) ChatFree.send(o, U.c("")); }
                U.all("&7Chat vyčistil &e" + s.getName());
            }
            case "heal" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;
                if (!admin(s) || t == null) return true;
                var at = t.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                t.setHealth(at == null ? 20 : at.getValue()); t.setFoodLevel(20); t.setFireTicks(0);
                U.msg(t, "&aJsi vyléčený ❤");
            }
            // ---------- admin ----------
            case "admin" -> {
                ChatFree.send(s, U.tc(s, "&6&l⚙ Příkazy týmu"));
                for (String t : new String[]{"&e/sudo <hráč> <zpráva> &7– napíše do chatu za hráče &8| &e/sudo <hráč> /příkaz &7– spustí příkaz za hráče",
                        "&e/tp2 <hráč> [cíl] &7– teleport k hráči / hráče k cíli", "&e/tphere <hráč> &7– hráč k tobě", "&e/heal [hráč] &7– vyléčit", "&e/feed [hráč] &7– najíst",
                        "&e/god [hráč] &7– nesmrtelnost", "&e/fly &7– létání", "&e/speed <1-10> &7– rychlost chůze/létání", "&e/gm <0-3> &7– herní režim",
                        "&e/invsee <hráč> &7– inventář hráče", "&e/ec <hráč> &7– ender truhla hráče", "&e/freeze <hráč> &7– zmrazit / rozmrazit",
                        "&e/kick2 <hráč> [důvod] &7– vyhodit", "&e/mute <hráč> [10m/2h/3d] [důvod] &7– ztlumit chat", "&e/unmute <hráč>", "&e/ban <hráč> [čas] [důvod] &7– ban (admin)", "&e/unban <hráč>", "&e/warn <hráč> <důvod> &7– varování (3× = mute 1 h)", "&e/history <hráč> &7– tresty hráče", "&e/mutelist, /banlist", "&e/vanish &7– neviditelnost", "&e/bc <zpráva> &7– oznámení", "&e/sc <zpráva> &7– chat týmu", "&e/clearchat &7– vyčistit chat"})
                    ChatFree.send(s, U.tc(s, t));
            }
            case "sudo" -> {
                if (!admin(s)) { ChatFree.send(s, U.tc(s, "&cJen pro admina.")); return true; }
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null) { ChatFree.send(s, U.tc(s, "&e/sudo <hráč> <zpráva> &7nebo &e/sudo <hráč> /příkaz")); return true; }
                if (t.isOp() && s instanceof Player && !s.getName().equals(t.getName()) && !((Player) s).isOp()) { ChatFree.send(s, U.tc(s, "&cNa operátora nejde.")); return true; }
                String rest = join(a, 1);
                if (!rest.startsWith("/")) {   // obyčejný text = zpráva do chatu, vypadá přesně jako od hráče (c: zůstává kvůli zvyku)
                    t.chat(rest.startsWith("c:") ? rest.substring(2).trim() : rest);
                    Bukkit.getLogger().info("[sudo] " + s.getName() + " -> " + t.getName() + ": " + rest); return true; }
                t.performCommand(rest.substring(1));
                ChatFree.send(s, U.tc(s, "&a✔ " + t.getName() + " &7provedl: &f" + rest));
                staffMsg("&8[sudo] &7" + s.getName() + " → " + t.getName() + ": " + rest);
            }
            case "tp2" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null) { ChatFree.send(s, U.tc(s, "&e/tp2 <hráč> [cíl]")); return true; }
                if (a.length > 1) { Player to = Bukkit.getPlayerExact(a[1]); if (to == null) { ChatFree.send(s, U.tc(s, "&cCíl není online.")); return true; } t.teleport(to); ChatFree.send(s, U.tc(s, "&a" + t.getName() + " → " + to.getName())); }
                else if (p != null) { p.teleport(t); U.msg(p, "&aTeleportován k &e" + t.getName()); }
            }
            case "feed" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;
                if (t == null) return true;
                t.setFoodLevel(20); t.setSaturation(20f); U.msg(t, "&aNajedeno 🍗");
            }
            case "god" -> {
                if (!admin(s)) { ChatFree.send(s, U.tc(s, "&cJen pro admina.")); return true; }
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : p;
                if (t == null) return true;
                t.setInvulnerable(!t.isInvulnerable());
                U.msg(t, t.isInvulnerable() ? "&6Nesmrtelnost &aZAPNUTA" : "&6Nesmrtelnost &cVYPNUTA");
            }
            case "invsee", "ec" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (p == null || t == null) { ChatFree.send(s, U.tc(s, "&e/" + n + " <hráč>")); return true; }
                if (n.equals("ec")) p.openInventory(t.getEnderChest()); else InvSee.open(p, t);
            }
            case "freeze" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null) { ChatFree.send(s, U.tc(s, "&e/freeze <hráč>")); return true; }
                boolean on = frozen.add(t.getUniqueId()); if (!on) frozen.remove(t.getUniqueId());
                U.msg(t, on ? "&b❄ Byl jsi zmražen týmem serveru." : "&aUž se můžeš hýbat.");
                ChatFree.send(s, U.tc(s, (on ? "&b❄ Zmražen: &f" : "&aRozmražen: &f") + t.getName()));
            }
            case "kick2" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (t == null) { ChatFree.send(s, U.tc(s, "&e/kick2 <hráč> [důvod]")); return true; }
                String why = a.length > 1 ? join(a, 1) : "Vyhozen týmem serveru";
                t.kick(U.c("&c" + why)); staffMsg("&7" + s.getName() + " vyhodil &e" + t.getName() + " &7(" + why + ")");
            }
            case "speed" -> {
                if (p == null || a.length == 0) { ChatFree.send(s, U.tc(s, "&e/speed <1-10>")); return true; }
                float v;
                try { v = Math.max(1, Math.min(10, Integer.parseInt(a[0]))) / 10f; } catch (NumberFormatException e) { return true; }
                if (p.isFlying()) p.setFlySpeed(v); else p.setWalkSpeed(Math.min(1f, v * 2));
                U.msg(p, "&aRychlost: &e" + a[0]);
            }
            case "tphere" -> {
                Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : null;
                if (p == null || t == null) { ChatFree.send(s, U.tc(s, "&e/tphere <hráč>")); return true; }
                t.teleport(p); U.msg(p, "&a" + t.getName() + " teleportován k tobě.");
            }
        }
        return true;
    }

    @org.bukkit.event.EventHandler public void frozenMove(org.bukkit.event.player.PlayerMoveEvent e) {
        if (frozen.contains(e.getPlayer().getUniqueId()) && e.hasChangedPosition()) e.setTo(e.getFrom().setDirection(e.getTo().getDirection()));
    }

    private void pm(CommandSender from, Player to, String msg) {
        String fn = from.getName();
        ChatFree.send(from, U.tc(from, "&d&l✉ &7Ty &8→ &e" + to.getName() + "&8: &f" + msg));
        ChatFree.send(to, U.tc(to, "&d&l✉ &e" + fn + " &8→ &7Ty&8: &f" + msg));
        to.playSound(to.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.8f);
        if (from instanceof Player f) { lastMsg.put(to.getUniqueId(), f.getUniqueId()); lastMsg.put(f.getUniqueId(), to.getUniqueId()); }
        if (from instanceof Player f) cz.adrrex.squarestar.survival.Mobil.log(f, to, msg);   // historie v mobilu
        if (afk.contains(to.getUniqueId())) ChatFree.send(from, U.tc(from, "&7(" + to.getName() + " je AFK)"));
    }

    /** AFK: hráč každých 20 vteřin sám popojde krok tam a příště zase zpátky a server mu vynuluje počítadlo nečinnosti, takže ho za stání nevyhodí */
    private final Map<UUID, int[]> stride = new HashMap<>();   // {kdy další krok, směr, do kdy jde sám}
    private void afkTick() {
        int now = Bukkit.getCurrentTick(); stride.keySet().removeIf(u -> !afk.contains(u));
        for (UUID u : afk) {
            Player p = Bukkit.getPlayer(u); int[] s = stride.get(u); if (p == null || s == null) continue;
            p.resetIdleDuration(); if (now < s[0]) continue; s[0] = now + 400;
            if (!((org.bukkit.entity.Entity) p).isOnGround() || p.isInsideVehicle() || p.isSleeping() || p.isFlying() || p.isDead()) continue;
            var d = p.getLocation().getDirection().setY(0); if (d.lengthSquared() < 0.01) d = new org.bukkit.util.Vector(0, 0, 1); d.normalize().multiply(s[1]);
            if (!safe(p.getLocation().add(d.clone().multiply(0.7)))) { d.multiply(-1); s[1] = -s[1]; if (!safe(p.getLocation().add(d.clone().multiply(0.7)))) continue; }   // u kraje nebo u zdi radši na druhou stranu
            s[1] = -s[1]; s[2] = now + 30; p.setVelocity(d.multiply(0.24).setY(p.getVelocity().getY()));
        }
    }
    private static boolean safe(org.bukkit.Location l) {
        var b = l.getBlock(); var f = b.getRelative(org.bukkit.block.BlockFace.DOWN);
        return b.isPassable() && !b.isLiquid() && b.getType() != org.bukkit.Material.FIRE && b.getRelative(org.bukkit.block.BlockFace.UP).isPassable() && f.isSolid() && f.getType() != org.bukkit.Material.MAGMA_BLOCK && f.getType() != org.bukkit.Material.CACTUS && !f.getType().name().contains("CAMPFIRE");
    }
    private void setAfk(Player p, boolean on) {
        if (on == afk.contains(p.getUniqueId())) return;
        if (on) afk.add(p.getUniqueId()); else afk.remove(p.getUniqueId());
        if (on) stride.put(p.getUniqueId(), new int[]{Bukkit.getCurrentTick() + 200, 1, 0});
        U.all(on ? "&7" + p.getName() + " je teď &eAFK" : "&7" + p.getName() + " už není AFK");
    }
    @EventHandler public void move(PlayerMoveEvent e) {
        if (afk.contains(e.getPlayer().getUniqueId()) && e.hasChangedBlock() && stride.getOrDefault(e.getPlayer().getUniqueId(), new int[3])[2] < Bukkit.getCurrentTick()) setAfk(e.getPlayer(), false);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { afk.remove(e.getPlayer().getUniqueId()); vanished.remove(e.getPlayer().getUniqueId()); lastMsg.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void join(org.bukkit.event.player.PlayerJoinEvent e) {
        if (staff(e.getPlayer())) return;
        for (UUID u : vanished) { Player v = Bukkit.getPlayer(u); if (v != null) e.getPlayer().hidePlayer(pl, v); }
    }

    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        if (c.getName().equals("gm") && a.length == 1) return List.of("0", "1", "2", "3");
        if (a.length == 1 && List.of("msg", "ping", "report", "heal", "tphere").contains(c.getName()))
            return Bukkit.getOnlinePlayers().stream().filter(o -> !vanished.contains(o.getUniqueId()) || staff(s)).map(Player::getName)
                    .filter(x -> x.toLowerCase(Locale.ROOT).startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
        return List.of();
    }
}
