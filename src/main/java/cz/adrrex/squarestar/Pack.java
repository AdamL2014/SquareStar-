package cz.adrrex.squarestar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Resource pack posílá plugin sám (jen hráčům z Javy). Bedrock ho dostat nemůže – kdyby byl
 * v server.properties povinný, Bedrock hráče by to vyhodilo. SHA-1 si plugin spočítá sám při startu.
 */
public final class Pack implements Listener {
    private final SquareStar pl;
    private volatile byte[] hash;
    public static final UUID ID = UUID.fromString("5a1b2c3d-0000-4000-8000-5157a25a7a2a");
    public Pack(SquareStar pl) { this.pl = pl; refresh(); }

    private static final String DEFAULT = "https://raw.githubusercontent.com/AdamL2014/SquareStar-/main/download/SquareStar-ResourcePack.zip";
    /** výchozí adresa dostane ?v=<verze pluginu>: GitHub CDN drží starý soubor pár minut, takže po updatu by hráči dostali starý pack (bez nových modelů) */
    public String url() {
        String u = pl.getConfig().getString("resource-pack.url", DEFAULT);
        if (!u.equals(DEFAULT)) return u;
        String c = commit; return c != null ? pinned(c, "SquareStar-ResourcePack.zip") : u + "?v=" + pl.getPluginMeta().getVersion();
    }
    /**
     * Adresa na přesný commit: soubor se pod ní nikdy nezmění. Dřív server spočítal SHA-1 ze staré kopie v mezipaměti GitHubu
     * a hráči pak stáhli novou -> hra pack odmítla (čtverečky místo log a ikon).
     */
    private volatile String commit;
    private static String pinned(String c, String file) { return "https://raw.githubusercontent.com/AdamL2014/SquareStar-/" + c + "/download/" + file; }
    private static String latestCommit() {
        try { var http = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
            var r = http.send(java.net.http.HttpRequest.newBuilder(URI.create("https://api.github.com/repos/AdamL2014/SquareStar-/commits/main"))
                    .header("Accept", "application/vnd.github.sha").timeout(java.time.Duration.ofSeconds(15)).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
            String b = r.body().trim(); return r.statusCode() == 200 && b.matches("[0-9a-f]{40}") ? b : null;
        } catch (Exception e) { return null; }
    }

    /** stáhne pack a spočítá SHA-1 (na pozadí, neblokuje server) */
    public void refresh() {
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> {
            commit = latestCommit();
            pl.getLogger().info("Resource pack z commitu " + (commit == null ? "? (GitHub API nedostupne, pouzivam ?v=verze)" : commit.substring(0, 7)));
            try { hash = sha1(url()); pl.getLogger().info("Resource pack nacten, sha1=" + hex(hash)); }
            catch (Exception e) { pl.getLogger().warning("Resource pack se nepodarilo stahnout (" + e.getMessage() + ") - posilam bez kontroly sha1."); }
        });
    }

    private static byte[] sha1(String url) throws Exception {
        try (InputStream in = URI.create(url).toURL().openStream()) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            return md.digest();
        }
    }
    private static String hex(byte[] b) { StringBuilder sb = new StringBuilder(); for (byte x : b) sb.append(String.format("%02x", x)); return sb.toString(); }

    public void send(Player p) {
        if (!pl.getConfig().getBoolean("resource-pack.enabled", true) || Ranks.bedrock(p)) return;
        // replace(true) odebere i starý balíček, který schovával srdíčka
        try {
            var main = net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(ID, URI.create(url()), hash == null ? "" : hex(hash));
            p.sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest.resourcePackRequest()
                    .packs(main).replace(true)
                    .required(pl.getConfig().getBoolean("resource-pack.required", true))
                    .prompt(Component.text("SquareStar potřebuje resource pack (ranky, 3D modely, Země)")).build());
        } catch (Exception ex) {
            pl.getLogger().warning("Resource packy nejdou poslat spolu (" + ex.getMessage() + "), posilam jen hlavni.");
            p.setResourcePack(ID, url(), hash, Component.text("SquareStar potřebuje resource pack (ranky, 3D modely, Země)"), pl.getConfig().getBoolean("resource-pack.required", true));
        }
    }

    @EventHandler public void join(PlayerJoinEvent e) { retried.remove(e.getPlayer().getUniqueId()); send(e.getPlayer()); }
    private final java.util.Set<UUID> retried = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** pack se nestáhl / nesedí kontrolní součet: jednou zkusit záložní zdroj (jsDelivr) bez kontroly součtu */
    @EventHandler public void failed(org.bukkit.event.player.PlayerResourcePackStatusEvent e) {
        var st = e.getStatus(); Player p = e.getPlayer();
        if (!ID.equals(e.getID()) || (st != org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD && st != org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.INVALID_URL
                && st != org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.FAILED_RELOAD) || !retried.add(p.getUniqueId())) return;
        String c = commit; String alt = "https://cdn.jsdelivr.net/gh/AdamL2014/SquareStar-@" + (c != null ? c : "main") + "/download/SquareStar-ResourcePack.zip";
        pl.getLogger().warning("Resource pack se " + p.getName() + " nestahl (" + st + "), zkousim zalozni zdroj.");
        org.bukkit.Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline()) return;
            p.sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest.resourcePackRequest()
                    .packs(net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(ID, URI.create(alt), "")).replace(false)
                    .required(false).prompt(Component.text("SquareStar: zkouším stáhnout resource pack znovu")).build()); }, 20);
    }
}
