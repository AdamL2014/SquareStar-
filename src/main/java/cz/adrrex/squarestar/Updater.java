package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

/**
 * Automatická aktualizace: každých X minut se podívá na GitHub (download/version.txt).
 * Když je tam novější verze, stáhne SquareStar.jar do plugins/update/ (Paper ho při startu sám vymění),
 * odpočítá, vykopne hráče se zprávou a vypne server. MineKeep ho pak znovu zapne (nebo ho zapni ručně).
 */
public final class Updater implements org.bukkit.event.Listener {
    private static final String BASE = "https://raw.githubusercontent.com/AdamL2014/SquareStar-/main/download/";
    private final SquareStar pl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private boolean busy, restarting;

    public Updater(SquareStar pl) {
        this.pl = pl;
        verifyPrevious();
        Bukkit.getScheduler().runTaskAsynchronously(pl, this::ensureVoicechat);
        if (!pl.getConfig().getBoolean("auto-update.enabled", true)) return;
        pl.getServer().getPluginManager().registerEvents(this, pl);
        long every = Math.max(5, pl.getConfig().getLong("auto-update.check-seconds", 10)) * 20L;   // kontrola každých 10 s
        Bukkit.getScheduler().runTaskTimerAsynchronously(pl, () -> check(null), 200, every);
    }

    /**
     * Aktualizace stahuje jen SquareStar.jar – voicechat (Simple Voice Chat) a jeho nastavení se sem doplní samy:
     * chybí-li jar, stáhne se z GitHubu do plugins/ (načte se po dalším restartu); port -1 (na MineKeepu nefunguje) se přepne na 2083.
     */
    private void ensureVoicechat() {
        if (!pl.getConfig().getBoolean("voicechat.auto-install", true)) return;
        try {
            File plugins = pl.getDataFolder().getParentFile();
            File[] has = plugins.listFiles((d, n) -> n.toLowerCase(java.util.Locale.ROOT).startsWith("voicechat") && n.endsWith(".jar"));
            boolean installed = false;
            if (has == null || has.length == 0) {
                File tmp = new File(plugins, "voicechat-bukkit.jar.part");
                var r = http.send(HttpRequest.newBuilder(URI.create(BASE + "voicechat-bukkit.jar?t=" + System.currentTimeMillis())).timeout(Duration.ofMinutes(3)).build(), HttpResponse.BodyHandlers.ofFile(tmp.toPath()));
                if (r.statusCode() == 200 && tmp.length() > 100_000) { Files.move(tmp.toPath(), new File(plugins, "voicechat-bukkit-2.6.25.jar").toPath(), StandardCopyOption.REPLACE_EXISTING); installed = true; }
                else { tmp.delete(); pl.getLogger().warning("Voicechat se nepodarilo stahnout (HTTP " + r.statusCode() + ")"); }
            }
            File props = new File(plugins, "voicechat/voicechat-server.properties");
            int port = pl.getConfig().getInt("voicechat.port", 2083);
            if (!props.exists()) {
                props.getParentFile().mkdirs();
                var r = http.send(HttpRequest.newBuilder(URI.create(BASE + "voicechat-server.properties?t=" + System.currentTimeMillis())).timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 200) Files.writeString(props.toPath(), r.body().replaceAll("(?m)^port=.*$", "port=" + port));
            } else {
                String t = Files.readString(props.toPath());
                if (t.matches("(?s).*(?m)^port=-1\\s*$.*")) { Files.writeString(props.toPath(), t.replaceAll("(?m)^port=-1\\s*$", "port=" + port)); installed = true;
                    pl.getLogger().info("Voicechat: port -1 prepnut na " + port + " (MineKeep nepousti UDP na herním portu)"); }
            }
            if (installed) {
                pl.getLogger().info("Voicechat pripraven – zacne fungovat po dalsim restartu serveru.");
                Bukkit.getScheduler().runTask(pl, () -> { for (var p : Bukkit.getOnlinePlayers()) if (p.isOp()) U.msg(p, "&e🎤 Voicechat je nainstalovaný – &frestartuj server&e, ať se načte."); });
                voiceRestartNote = true;
            }
        } catch (Exception e) { pl.getLogger().warning("Voicechat se nepodarilo pripravit: " + e.getMessage()); }
    }
    /** /ss cekarna <adresa|vypnout> */
    void lobby(org.bukkit.command.CommandSender s, String addr) {
        if (addr == null) { String now = pl.getConfig().getString("update-lobby", ""); ChatFree.send(s, U.c(now.isBlank() ? "&7Čekárna není nastavená. &e/ss cekarna <adresa druhého serveru>" : "&7Čekárna: &e" + now)); return; }
        if (addr.equalsIgnoreCase("vypnout")) { pl.getConfig().set("update-lobby", ""); pl.saveConfig(); ChatFree.send(s, U.c("&aČekárna vypnutá.")); return; }
        var a = cz.adrrex.squarestar.cekarna.Ping.Addr.of(addr); pl.getConfig().set("update-lobby", a.toString()); pl.saveConfig(); String note = "";
        try { if (cz.adrrex.squarestar.cekarna.Ping.allowTransfers()) note = "\n&eJeště jednou restartuj server, ať sem čekárna smí hráče vracet."; } catch (Exception ex) { note = "\n&cserver.properties: " + ex.getMessage(); }
        String n = note; Bukkit.getScheduler().runTaskAsynchronously(pl, () -> { boolean ok = cz.adrrex.squarestar.cekarna.Ping.is(a, cz.adrrex.squarestar.cekarna.Ping.WAIT);
            for (String l : ((ok ? "&a✔ Čekárna " + a + " odpovídá a je zapojená." : "&6⚠ Uloženo, ale čekárna " + a + " teď neodpovídá (běží?).") + n).split("\n")) ChatFree.send(s, U.c(l)); });
    }
    volatile boolean voiceRestartNote;
    @org.bukkit.event.EventHandler public void opJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        if (voiceRestartNote && e.getPlayer().isOp()) Bukkit.getScheduler().runTaskLater(pl, () -> U.msg(e.getPlayer(), "&e🎤 Voicechat je nainstalovaný – &frestartuj server&e, ať se načte."), 60);
    }
    /** po restartu: sedí běžící verze s tou, na kterou jsme aktualizovali? když ne, zapamatuj si to, ať se server nezačne donekonečna restartovat */
    private void verifyPrevious() {
        File m = pl.dataFile("update-expected.txt");
        if (!m.exists()) return;
        try {
            String exp = Files.readString(m.toPath()).trim(), now = pl.getPluginMeta().getVersion();
            Files.deleteIfExists(m.toPath());
            if (exp.equals(now)) { pl.getLogger().info("Aktualizace na " + exp + " proběhla v pořádku."); return; }
            pl.getLogger().warning("Aktualizace na " + exp + " se NEPOVEDLA – běží pořád " + now + " (jar v plugins/update/ se nevyměnil). Další pokus o " + exp + " se přeskočí; nahraj SquareStar.jar do plugins/ ručně.");
            Files.writeString(pl.dataFile("update-failed.txt").toPath(), exp);
        } catch (Exception ex) { pl.getLogger().warning("Kontrola po aktualizaci selhala: " + ex.getMessage()); }
    }
    private String failedVersion() {
        try { File f = pl.dataFile("update-failed.txt"); return f.exists() ? Files.readString(f.toPath()).trim() : ""; } catch (Exception e) { return ""; }
    }
    /** verze zapsaná v plugin.yml uvnitř staženého jaru */
    static String jarVersion(File jar) throws Exception {
        try (var z = new java.util.zip.ZipFile(jar)) {
            var e = z.getEntry("paper-plugin.yml"); if (e == null) e = z.getEntry("plugin.yml");
            if (e == null) return "";
            try (var in = z.getInputStream(e)) {
                for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R"))
                    if (l.startsWith("version:")) return l.substring(8).trim().replace("'", "").replace("\"", "");
            }
        }
        return "";
    }

    static int[] parse(String v) {
        String[] s = v.trim().split("[.\\-]");
        int[] r = new int[3];
        for (int i = 0; i < 3 && i < s.length; i++) try { r[i] = Integer.parseInt(s[i].replaceAll("\\D", "")); } catch (NumberFormatException ignored) { }
        return r;
    }
    static boolean newer(String remote, String local) {
        int[] a = parse(remote), b = parse(local);
        for (int i = 0; i < 3; i++) if (a[i] != b[i]) return a[i] > b[i];
        return false;
    }

    /** who = kdo kontrolu spustil (může být null) – běží asynchronně */
    public void check(org.bukkit.command.CommandSender who) {
        if (busy) return;
        String local = pl.getPluginMeta().getVersion();
        try {
            String remote = http.send(HttpRequest.newBuilder(URI.create(BASE + "version.txt?t=" + System.currentTimeMillis())).timeout(Duration.ofSeconds(15)).build(),
                    HttpResponse.BodyHandlers.ofString()).body().trim();
            if (!remote.matches("\\d+(\\.\\d+){0,2}") || !newer(remote, local)) {
                if (who != null) ChatFree.send(who, U.c("&aServer má nejnovější verzi &e" + local + " &7(GitHub: " + remote + ")"));
                return;
            }
            if (remote.equals(failedVersion())) {
                if (who != null) ChatFree.send(who, U.c("&cAktualizace na " + remote + " se minule nepovedla (jar se nevyměnil). Nahraj SquareStar.jar do plugins/ ručně a smaž squarestar-data/update-failed.txt."));
                return;
            }
            busy = true;
            File dir = Bukkit.getUpdateFolderFile();
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("nelze vytvorit " + dir);
            File tmp = new File(dir, "SquareStar.jar.part");
            HttpResponse<java.nio.file.Path> r = http.send(HttpRequest.newBuilder(URI.create(BASE + "SquareStar.jar?t=" + System.currentTimeMillis())).timeout(Duration.ofMinutes(3)).build(),
                    HttpResponse.BodyHandlers.ofFile(tmp.toPath()));
            if (r.statusCode() != 200 || tmp.length() < 50_000) { Files.deleteIfExists(tmp.toPath()); busy = false; throw new IllegalStateException("stazeni selhalo (HTTP " + r.statusCode() + ")"); }
            String inJar = jarVersion(tmp);
            if (!remote.equals(inJar)) { Files.deleteIfExists(tmp.toPath()); busy = false; throw new IllegalStateException("stažený jar je verze '" + inJar + "', GitHub hlásí " + remote + " (zkusím později)"); }
            Files.writeString(pl.dataFile("update-expected.txt").toPath(), remote);
            // jméno musí sedět s jarem v plugins/
            String jar = new File(pl.getClass().getProtectionDomain().getCodeSource().getLocation().toURI()).getName();
            Files.move(tmp.toPath(), new File(dir, jar).toPath(), StandardCopyOption.REPLACE_EXISTING);
            pl.getLogger().info("Stazena nova verze " + remote + " -> restart.");
            Bukkit.getScheduler().runTask(pl, () -> countdown(remote));
        } catch (Exception ex) {
            busy = false;
            pl.getLogger().warning("Kontrola aktualizace selhala: " + ex.getMessage());
            if (who != null) ChatFree.send(who, U.c("&cKontrola aktualizace selhala: &7" + ex.getMessage()));
        }
    }

    /** hráčům se hned ukáže kick se zprávou, po pár sekundách (výchozí 3) se server vypne a hosting ho zapne s novým jarem */
    private void countdown(String v) {
        restarting = true;
        if (pl.stats != null) pl.stats.save();
        // NEJDŘÍV uložit věci všech hráčů (survival inventář, úvodní scéna), teprve pak odpojit a aktualizovat
        if (pl.intro != null) try { pl.intro.shutdown(); } catch (Exception ignored) { }
        if (pl.survival != null) try { pl.survival.saveAll(); } catch (Exception ex) { pl.getLogger().warning("Ukladani pred aktualizaci: " + ex); }
        Bukkit.savePlayers();
        pl.getLogger().info("Aktualizace: veci hracu ulozeny, odpojuji a restartuji.");
        String lobby = pl.getConfig().getString("update-lobby", "");
        if (lobby.isBlank()) { kickAll(v); return; }
        // čekárna: nejdřív ověřit, že opravdu běží, jinak by hráči skončili na chybové obrazovce
        var a = cz.adrrex.squarestar.cekarna.Ping.Addr.of(lobby);
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> { boolean ok = cz.adrrex.squarestar.cekarna.Ping.is(a, cz.adrrex.squarestar.cekarna.Ping.WAIT);
            Bukkit.getScheduler().runTask(pl, () -> {
                if (ok) { pl.getLogger().info("Aktualizace: hrace posilam do cekarny " + a); for (Player p : Bukkit.getOnlinePlayers()) if (!Ranks.bedrock(p)) p.transfer(a.host(), a.port()); }
                else pl.getLogger().warning("Aktualizace: cekarna " + a + " neodpovida, hrace odpojuji.");
                // počkat, až všichni opravdu odejdou (pomalejší připojení potřebuje víc času), teprve pak vypnout
                int[] n = {0}; Bukkit.getScheduler().runTaskTimer(pl, t -> { if (!ok || ++n[0] > 16 || Bukkit.getOnlinePlayers().stream().allMatch(Ranks::bedrock)) { t.cancel(); kickAll(v); } }, 10, 10);
            }); });
    }
    private void kickAll(String v) {
        for (Player p : Bukkit.getOnlinePlayers())
            p.kick(U.c(Lang.t(p, "&6&lSQUARE&c&lSTAR\n\n&d⟳ Server se aktualizuje na verzi &e" + v + "\n&7Restartuje se – připoj se znovu za minutku!")));
        long delay = Math.max(1, pl.getConfig().getLong("auto-update.shutdown-delay-seconds", 3)) * 20L;
        Bukkit.getScheduler().runTaskLater(pl, Bukkit::shutdown, delay);
    }

    @org.bukkit.event.EventHandler
    public void preLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent e) {
        if (restarting) e.disallow(org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.KICK_OTHER, U.c("&d⟳ Server se právě aktualizuje.\n&7Připoj se znovu za minutku!"));
    }
}
