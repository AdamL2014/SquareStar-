package cz.adrrex.squarestar;

import org.bukkit.Bukkit;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Web bez otevřeného portu: plugin si spustí bezplatný Cloudflare Quick Tunnel (cloudflared, bez účtu)
 * na svůj web (localhost:web.port) a dostane https adresu …trycloudflare.com.
 * Aktuální adresu zveřejní přes ntfy.sh (téma web.tunnel-topic) – web na GitHubu si ji odtamtud přečte.
 */
public final class Tunnel {
    private static final Pattern URL = Pattern.compile("https://[a-z0-9-]+\\.trycloudflare\\.com");
    private final SquareStar pl;
    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(20)).build();
    private volatile Process proc;
    private volatile boolean stop;
    public volatile String url;

    public Tunnel(SquareStar pl) { this.pl = pl; }

    public void start() {
        if (!pl.getConfig().getBoolean("web.enabled", true) || !pl.getConfig().getBoolean("web.tunnel", true)) return;
        Thread t = new Thread(this::loop, "SquareStar-Tunnel"); t.setDaemon(true); t.start();
        // adresu zveřejňuj znovu každých 6 hodin (ntfy ji drží 12 h)
        Bukkit.getScheduler().runTaskTimerAsynchronously(pl, () -> { if (url != null) publish(url); }, 20L * 3600 * 6, 20L * 3600 * 6);
    }

    private void loop() {
        int fails = 0;
        while (!stop) {
            try {
                long started = System.currentTimeMillis();
                File bin = binary();
                int port = pl.getConfig().getInt("web.port", 8123);
                proc = new ProcessBuilder(bin.getAbsolutePath(), "tunnel", "--no-autoupdate", "--protocol", "http2", "--url", "http://127.0.0.1:" + port)
                        .redirectErrorStream(true).directory(bin.getParentFile()).start();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        Matcher m = URL.matcher(line);
                        if (m.find() && !m.group().equals(url)) {
                            url = m.group();
                            pl.getLogger().info("Web je venku: " + url + "  (GitHub web si adresu najde sám)");
                            publish(url);
                        }
                    }
                }
                proc.waitFor();
                if (System.currentTimeMillis() - started > 300_000) fails = 0;   // běžel dlouho = v pořádku
            } catch (Exception e) {
                pl.getLogger().warning("Tunel webu: " + e.getMessage());
            }
            url = null;
            if (stop) return;
            try { Thread.sleep(Math.min(600_000, 60_000L * (1 + fails++))); } /* Cloudflare omezuje počet nových tunelů */ catch (InterruptedException ie) { return; }
        }
    }

    /** stáhne cloudflared (oficiální vydání z GitHubu) do plugins/SquareStar/ */
    private File binary() throws Exception {
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("linux")) throw new IllegalStateException("tunel umí jen Linux (server MineKeep)");
        String file = arch.contains("aarch64") || arch.contains("arm64") ? "cloudflared-linux-arm64" : "cloudflared-linux-amd64";
        File bin = new File(pl.getDataFolder(), "cloudflared");
        if (bin.exists() && bin.length() > 5_000_000) return bin;
        pl.getLogger().info("Stahuji cloudflared pro web (" + file + ")…");
        File tmp = new File(pl.getDataFolder(), "cloudflared.part");
        HttpResponse<java.nio.file.Path> r = http.send(HttpRequest.newBuilder(URI.create("https://github.com/cloudflare/cloudflared/releases/latest/download/" + file)).timeout(Duration.ofMinutes(5)).build(), HttpResponse.BodyHandlers.ofFile(tmp.toPath()));
        if (r.statusCode() != 200 || tmp.length() < 5_000_000) { Files.deleteIfExists(tmp.toPath()); throw new IllegalStateException("stažení cloudflared selhalo (HTTP " + r.statusCode() + ")"); }
        Files.move(tmp.toPath(), bin.toPath(), StandardCopyOption.REPLACE_EXISTING);
        if (!bin.setExecutable(true)) throw new IllegalStateException("cloudflared nejde spustit (chmod)");
        return bin;
    }

    private void publish(String u) {
        String topic = pl.getConfig().getString("web.tunnel-topic", "squarestar-mars-web-adrrex");
        try {
            http.send(HttpRequest.newBuilder(URI.create("https://ntfy.sh/" + topic)).timeout(Duration.ofSeconds(20))
                    .POST(HttpRequest.BodyPublishers.ofString(u)).build(), HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) { pl.getLogger().warning("Adresu webu se nepodařilo zveřejnit: " + e.getMessage()); }
    }

    public void stop() { stop = true; if (proc != null) proc.destroy(); }
}
