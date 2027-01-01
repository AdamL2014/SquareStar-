package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.GameType;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class Commands implements CommandExecutor, TabCompleter {
    private final SquareStar pl;
    public Commands(SquareStar pl) { this.pl = pl; }

    @Override public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        Player p = s instanceof Player pp ? pp : null;
        switch (sub) {
            case "hry", "menu" -> { if (p != null) pl.games.openMenu(p); }
            case "znovu", "again" -> { if (p != null) pl.games.again(p); }
            case "join" -> {
                if (p == null || a.length < 2) { ChatFree.send(s, U.tc(s, "&c/ss join <" + String.join("|", names()) + ">")); return true; }
                try { pl.games.join(p, GameType.valueOf(a[1].toUpperCase(Locale.ROOT))); }
                catch (IllegalArgumentException ex) { pl.getLogger().log(java.util.logging.Level.WARNING, "join " + a[1], ex); U.msg(p, "&cNeznámá hra. Možnosti: &e" + String.join(", ", names())); }
            }
            case "leave" -> { if (p != null) pl.games.leave(p); }
            case "lobby", "spawn" -> { if (p != null && a[0].equalsIgnoreCase("spawn") && pl.survival != null && cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld())) { pl.survival.extras.spawn(p); return true; } if (p != null) { if (pl.games.of(p) != null) pl.games.leave(p); else pl.lobby.send(p); } }
            case "jazyk", "lang", "language" -> { if (p != null) pl.intro.openLang(p); }
            case "udrzba", "maintenance" -> {
                if (!s.hasPermission("squarestar.admin")) { ChatFree.send(s, U.tc(s, "&cNa tohle nemáš práva.")); return true; }
                boolean on = a.length > 1 ? a[1].equalsIgnoreCase("on") || a[1].equalsIgnoreCase("zap") : !pl.motd.maintenance();
                pl.motd.setMaintenance(on);
                ChatFree.send(s, U.tc(s, on ? "&c&lÚdržba ZAPNUTA &7- připojí se jen tým." : "&a&lÚdržba VYPNUTA &7- server je otevřený."));
            }
            case "redstone", "rs" -> {
                if (p == null) return true;
                if (a.length > 1 && (a[1].equalsIgnoreCase("hlasovat") || a[1].equalsIgnoreCase("vote"))) pl.redstone.visit(p, 0);
                else if (a.length > 2 && (a[1].equalsIgnoreCase("pridat") || a[1].equalsIgnoreCase("add"))) pl.redstone.trust(p, a[2], true);
                else if (a.length > 2 && (a[1].equalsIgnoreCase("odebrat") || a[1].equalsIgnoreCase("remove"))) pl.redstone.trust(p, a[2], false);
                else if (a.length > 1 && (a[1].equalsIgnoreCase("seznam") || a[1].equalsIgnoreCase("list"))) pl.redstone.trustList(p);
                else if (a.length > 2 && (a[1].equalsIgnoreCase("navstivit") || a[1].equalsIgnoreCase("visit"))) pl.redstone.visitPlayer(p, a[2]);
                else pl.redstone.join(p);
            }
            case "top", "stats", "statistiky" -> { if (p != null) pl.stats.show(p); }
            case "novinky", "news" -> { if (p != null) pl.news.open(p); }
            case "pratele", "friends" -> { if (p != null) pl.friends.open(p); }
            case "web", "kod", "code" -> { if (p != null && pl.webChat != null) pl.webChat.code(p);
                if (p != null) p.sendMessage(U.c("&7Web: &b" + pl.getConfig().getString("web.public-url", "https://squarestar.netlify.app"))); }
            case "update", "aktualizace" -> {
                if (!admin(s)) return true;
                ChatFree.send(s, U.tc(s, "&7Kontroluji GitHub..."));
                Bukkit.getScheduler().runTaskAsynchronously(pl, () -> pl.updater.check(s));
            }
            case "zizentest" -> { if (System.getProperty("ssdebug") != null) for (Player q : Bukkit.getOnlinePlayers()) cz.adrrex.squarestar.survival.Zizen.test(q, Double.parseDouble(a[1])); }
            case "zizen" -> { if (!admin(s)) return true; boolean on = !pl.getConfig().getBoolean("survival.thirst", true); pl.getConfig().set("survival.thirst", on); pl.saveConfig(); ChatFree.send(s, U.c(on ? "&b💧 Žízeň zapnutá." : "&7💧 Žízeň vypnutá.")); }
            case "cekarna" -> { if (admin(s)) pl.updater.lobby(s, a.length > 1 ? a[1] : null); }
            case "nether" -> { if (!admin(s) || pl.survival == null) return true; if (a.length > 1) pl.survival.nether(a[1].toLowerCase(java.util.Locale.ROOT).startsWith("ot")); ChatFree.send(s, U.c(pl.survival.netherOpen() ? "&aNether je otevřený. &7Zavřít: /ss nether zavrit" : "&eNether je zavřený. &7Otevřít: /ss nether otevrit")); }
            case "meteor" -> { if (admin(s)) pl.meteors.launch(); }
            case "qc" -> { if (!admin(s) || !(s instanceof Player qp) || pl.survival == null) return true;
                pl.survival.quests.spawn(qp.getLocation().add(qp.getLocation().getDirection().setY(0).normalize().multiply(3))); return true; }
            case "struktura", "struktury" -> { if (!admin(s)) return true; if (!(s instanceof Player sp) || pl.survival == null || pl.survival.structures == null) return true;
                for (String ln : pl.survival.structures.cmd(sp, a).split("\n")) ChatFree.send(s, U.tc(s, ln)); return true; }
            case "chram" -> { if (!admin(s)) return true; Player cp = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player sp ? sp : null); if (cp == null || pl.survival == null || pl.survival.temple == null) return true;
                org.bukkit.Location tl = pl.survival.temple.build(cp.getWorld(), cp.getLocation().getBlockX() + 14, cp.getLocation().getBlockZ());
                ChatFree.send(s, U.tc(s, "&aChrám postaven na " + tl.getBlockX() + " " + tl.getBlockY() + " " + tl.getBlockZ())); }
            case "titan" -> { if (!admin(s)) return true; Player cp = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player sp ? sp : null); if (cp == null || pl.survival == null || pl.survival.copper == null) return true;
                if (a.length > 2) { pl.survival.copper.debug(cp, a[2]); return true; }
                org.bukkit.Location tl = pl.survival.copper.build(cp.getWorld(), cp.getLocation().getBlockX() + 12, cp.getLocation().getBlockY(), cp.getLocation().getBlockZ());
                ChatFree.send(s, U.tc(s, "&aMěděná komnata na " + tl.getBlockX() + " " + tl.getBlockY() + " " + tl.getBlockZ())); }
            case "bypass" -> { if (!admin(s) || !(s instanceof Player bp)) return true;
                boolean on = !cz.adrrex.squarestar.survival.SvLife.BYPASS.remove(bp.getUniqueId()); if (on) cz.adrrex.squarestar.survival.SvLife.BYPASS.add(bp.getUniqueId());
                U.msg(bp, on ? "&e🛡 Bypass ochran ZAPNUT &7– můžeš do cizích rezidencí a hrobů. Vypni: /ss bypass" : "&a🛡 Bypass VYPNUT &7– platí pro tebe stejná pravidla jako pro ostatní."); return true; }
            case "obnovit", "restore" -> { if (!admin(s)) return true;
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null; if (t == null) { ChatFree.send(s, U.tc(s, "&e/ss obnovit <hráč> [číslo zálohy, 1 = nejnovější, 0 = seznam]")); return true; }
                ChatFree.send(s, U.tc(s, pl.survival.restore(t, a.length > 2 ? Integer.parseInt(a[2]) : 1))); return true; }
            case "mince", "coins" -> {   // admin: /ss mince <hráč> <počet> (záporné číslo ubere)
                if (!admin(s)) return true;
                Player t = a.length >= 2 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null || a.length < 3) { ChatFree.send(s, U.tc(s, "&c/ss mince <hráč> <počet>")); return true; }
                int n; try { n = Integer.parseInt(a[2]); } catch (NumberFormatException ex) { ChatFree.send(s, U.tc(s, "&cPočet musí být číslo.")); return true; }
                if (n >= 0) pl.coins.add(t, n, "od admina"); else pl.coins.set(t, pl.coins.get(t) + n);
                ChatFree.send(s, U.tc(s, "&a✔ " + t.getName() + " má teď &6" + pl.coins.get(t) + " " + Coins.ICON));
            }
            case "intro" -> { if (p != null && pl.games.of(p) == null) pl.intro.play(p); }
            case "novyrok" -> { if (!admin(s)) return true; pl.marsFx.command(s, a.length > 1 ? a[1] : ""); }
            case "opak" -> { if (!admin(s)) return true; if (pl.survival != null) pl.survival.opak.command(s, a.length > 1 ? a[1] : ""); }
            case "obdobi" -> { if (!admin(s)) return true; if (cz.adrrex.squarestar.survival.Obdobi.I != null) cz.adrrex.squarestar.survival.Obdobi.I.command(s, a.length > 1 ? a[1] : ""); }
            case "give" -> {
                if (!admin(s)) return true;
                if (a.length < 2) { ChatFree.send(s, U.tc(s, "&c/ss give <item> [hráč] [počet] &7Itemy: " + String.join(", ", pl.items.defs.keySet()))); return true; }
                Player t = a.length >= 3 ? Bukkit.getPlayerExact(a[2]) : p;
                int n = a.length >= 4 ? parse(a[3]) : 1;
                boolean sv = t != null && cz.adrrex.squarestar.survival.SvSurvival.is(t.getWorld()) && cz.adrrex.squarestar.survival.SvItems.DEF.containsKey(a[1]);
                ItemStack it = sv ? null : pl.items.get(a[1], n);   // v survivalu dát survivalovou verzi (lobby itemy se tam mažou)
                if (it == null && cz.adrrex.squarestar.survival.SvItems.DEF.containsKey(a[1])) it = cz.adrrex.squarestar.survival.SvItems.item(a[1], n);
                if (t == null || it == null) { ChatFree.send(s, U.tc(s, "&cŠpatný hráč nebo item.")); return true; }
                t.getInventory().addItem(it);
                ChatFree.send(s, U.tc(s, "&aDáno: " + a[1] + " x" + n + " -> " + t.getName()));
            }
            case "key" -> {
                if (!admin(s)) return true;
                if (a.length < 3) { ChatFree.send(s, U.tc(s, "&c/ss key <hráč> <" + String.join("|", pl.crates.types.keySet()) + "> [počet]")); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                ItemStack k = pl.crates.key(a[2], a.length >= 4 ? parse(a[3]) : 1);
                if (t == null || k == null) { ChatFree.send(s, U.tc(s, "&cŠpatný hráč nebo typ bedny.")); return true; }
                t.getInventory().addItem(k);
                ChatFree.send(s, U.tc(s, "&aKlíč dán hráči " + t.getName()));
            }
            case "lab" -> {
                if (!(s instanceof Player pp)) return true;
                var w = pl.mars; if (pp.getWorld() != w) { ChatFree.send(s, U.tc(s, "&cLaboratoř je v lobby na Marsu.")); return true; }
                pp.teleport(new org.bukkit.Location(w, Lobby.LBX + 0.5, Lobby.Y + 1, Lobby.LBZ - 24.5, 0f, 0f));   // před bránou v údolí, rovná cesta dovnitř
                ChatFree.send(s, U.tc(s, "&bLaboratoř: jdi rovně do brány v hoře."));
            }
            case "rebuildlobby", "rebuild" -> {
                if (!admin(s)) return true;
                ChatFree.send(s, U.tc(s, "&ePřestavuji Mars lobby, nápis, raketu a NPC..."));
                pl.lobby.build(() -> { pl.crates.placeBlocks(); pl.lobby.spawnHolo(); pl.fx.spawnAll(); if (pl.xmas != null) pl.xmas.refresh(); ChatFree.send(s, U.tc(s, "&aLobby přestavěna.")); });
            }
            case "fx" -> {
                if (!admin(s)) return true;
                pl.fx.spawnAll();
                ChatFree.send(s, U.tc(s, "&a3D efekty (nápis, raketa, NPC) znovu vytvořeny."));
            }
            case "lag" -> {
                double[] tps = Bukkit.getTPS();
                double mspt = Bukkit.getAverageTickTime();
                int ent = 0; for (var w : Bukkit.getWorlds()) ent += w.getEntityCount();
                long used = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576, max = Runtime.getRuntime().maxMemory() / 1048576;
                ChatFree.send(s, U.tc(s, String.format("&6TPS: &f%.1f &7(1m) &8| &6MSPT: &f%.1f ms &8| &6RAM: &f%d/%d MB", tps[0], mspt, used, max)));
                ChatFree.send(s, U.tc(s, "&6Entity: &f" + ent + " &8| &6Hry: &f" + pl.games.activeGames() + " &8| &7(20 TPS a pod 50 ms = server je OK)"));
            }
            case "rank" -> {
                if (!admin(s)) return true;
                if (a.length < 3) { ChatFree.send(s, U.tc(s, "&c/ss rank <hráč> <" + String.join("|", Arrays.stream(Ranks.Rank.values()).map(r -> r.name().toLowerCase(Locale.ROOT)).toList()) + ">")); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { ChatFree.send(s, U.tc(s, "&cHráč není online.")); return true; }
                try { Ranks.Rank fr = Ranks.Rank.byFem(a[2]), r = fr != null ? fr : Ranks.Rank.valueOf(a[2].toUpperCase(Locale.ROOT).replace("-", "").replace("_", ""));
                    // OWNER smí dávat/brát jen jiný OWNER nebo konzole (admin ne)
                    boolean owner = !(s instanceof Player sp) || pl.ranks.of(sp) == Ranks.Rank.OWNER;
                    if (!owner && (r == Ranks.Rank.OWNER || pl.ranks.of(t) == Ranks.Rank.OWNER)) { ChatFree.send(s, U.tc(s, "&cRank OWNER může dávat nebo brát jen majitel serveru.")); return true; }
                    if (!owner && (r == Ranks.Rank.ADMIN || r == Ranks.Rank.DEVELOPER) && pl.ranks.of((Player) s) != Ranks.Rank.OWNER && pl.ranks.of((Player) s) != Ranks.Rank.ADMIN) { ChatFree.send(s, U.tc(s, "&cNa tento rank nemáš práva.")); return true; }
                    if (r == Ranks.Rank.OWNER && pl.ranks.ownerTaken(t.getUniqueId())) { ChatFree.send(s, U.tc(s, "&cOWNER může být jen jeden. Nejdřív ho musí odebrat stávající majitel.")); return true; }
                    if (!owner && (r == Ranks.Rank.COOWNER || pl.ranks.of(t) == Ranks.Rank.COOWNER)) { ChatFree.send(s, U.tc(s, "&cRank CO-OWNER může dávat jen majitel.")); return true; }
                    pl.ranks.set(t, r); pl.ranks.fem(t, fr != null);   // „coowner" = mužský tvar, „coownerka" = ženský
                    ChatFree.send(s, U.tc(s, "&a" + t.getName() + " má rank " + r.color + pl.ranks.name(t))); }
                catch (IllegalArgumentException ex) { ChatFree.send(s, U.tc(s, "&cNeznámý rank.")); }
            }
            default -> {
                ChatFree.send(s, U.tc(s, "&c&l♂ SquareStar &7- příkazy"));
                for (String h : Lobby.help()) ChatFree.send(s, U.tc(s, h));
                if (s.hasPermission("squarestar.admin")) {
                    ChatFree.send(s, U.tc(s, "&c/ss give <item> [hráč] [počet] &7- vesmírné itemy"));
                    ChatFree.send(s, U.tc(s, "&c/ss key <hráč> <typ> [počet] &7- klíče k bednám"));
                    ChatFree.send(s, U.tc(s, "&c/ss rebuild &7- znovu postaví Mars lobby + 3D efekty"));
                    ChatFree.send(s, U.tc(s, "&c/ss fx &7- obnoví jen 3D nápis, raketu a NPC"));
                    ChatFree.send(s, U.tc(s, "&c/ss rank <hráč> <rank> &7- nastaví rank (owner, admin...)"));
                    ChatFree.send(s, U.tc(s, "&c/ss lag &7- výkon serveru (TPS, MSPT, RAM)"));
                    ChatFree.send(s, U.tc(s, "&c/ss update &7- zkontroluje a nainstaluje aktualizaci"));
                    ChatFree.send(s, U.tc(s, "&c/event &7- uspořádat event"));
                }
            }
        }
        return true;
    }

    private static int parse(String s) { try { return Math.max(1, Math.min(64, Integer.parseInt(s))); } catch (NumberFormatException e) { return 1; } }
    private static boolean admin(CommandSender s) {
        if (s.hasPermission("squarestar.admin")) return true;
        ChatFree.send(s, U.tc(s, "&cNa tohle nemáš práva.")); return false;
    }
    /** názvy her seřazené podle kategorií (PvP, pak stejné kategorie jako v menu) */
    private static List<String> names() {
        List<GameType> o = new ArrayList<>(GameType.PVP_MODES);
        for (var c : cz.adrrex.squarestar.game.GameManager.Cat.values()) o.addAll(c.games);
        for (GameType g : GameType.values()) if (!o.contains(g)) o.add(g);
        return o.stream().map(g -> g.name().toLowerCase(Locale.ROOT)).toList();
    }

    @Override public List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, String @NotNull [] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.addAll(List.of("hry", "znovu", "join", "leave", "lobby", "lag", "top", "novinky", "pratele", "redstone", "jazyk"));
            if (s.hasPermission("squarestar.admin")) out.addAll(List.of("give", "key", "rebuild", "fx", "rank", "update", "lab", "mince", "obdobi", "novyrok", "opak"));
        } else if (a.length == 2 && a[0].equalsIgnoreCase("join")) out.addAll(names());
        else if (a.length == 2 && a[0].equalsIgnoreCase("opak")) out.addAll(List.of("obrov", "mrnov", "domu", "boss", "bota", "poplach", "brouci"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("novyrok")) out.addAll(List.of("on", "off", "auto"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("obdobi")) out.addAll(List.of("jaro", "leto", "podzim", "zima", "auto"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("give")) { out.addAll(pl.items.defs.keySet()); out.addAll(cz.adrrex.squarestar.survival.SvItems.DEF.keySet()); }
        else if ((a.length == 3 && a[0].equalsIgnoreCase("give")) || (a.length == 2 && a[0].equalsIgnoreCase("key")))
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        else if (a.length == 3 && a[0].equalsIgnoreCase("key")) out.addAll(pl.crates.types.keySet());
        else if (a.length == 2 && a[0].equalsIgnoreCase("redstone")) out.addAll(List.of("hlasovat", "pridat", "odebrat", "navstivit", "seznam"));
        else if (a.length == 3 && a[0].equalsIgnoreCase("redstone")) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        else if (a.length == 2 && a[0].equalsIgnoreCase("rank")) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        else if (a.length == 3 && a[0].equalsIgnoreCase("rank")) for (Ranks.Rank r : Ranks.Rank.values()) { out.add(r.name().toLowerCase(Locale.ROOT)); if (r.fem() != null && r != Ranks.Rank.INSTAGRAMER) out.add(Ranks.Rank.plain(r.fem()).toLowerCase(Locale.ROOT)); }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
