package cz.adrrex.squarestar.cekarna;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Dotaz „žiješ?“ na Minecraft server (stejný, jaký posílá seznam serverů) a drobnosti kolem přepojení. */
public final class Ping {
    private Ping() { }
    /** značky v MOTD: podle nich se pozná opravdový server od náhradní odpovědi hostingu */
    public static final String MAIN = "ss-hlavni", WAIT = "ss-cekarna";

    public record Addr(String host, int port) {
        public static Addr of(String s) { s = s.trim(); int i = s.lastIndexOf(':'); try { return i > 0 ? new Addr(s.substring(0, i), Integer.parseInt(s.substring(i + 1))) : new Addr(s, 25565); } catch (NumberFormatException e) { return new Addr(s.substring(0, i), 25565); } }
        @Override public String toString() { return port == 25565 ? host : host + ":" + port; }
    }
    private static void var(OutputStream o, int v) throws IOException { while ((v & ~0x7F) != 0) { o.write(v & 0x7F | 0x80); v >>>= 7; } o.write(v); }
    private static int var(InputStream in) throws IOException { int v = 0, s = 0, b; do { b = in.read(); if (b < 0 || s > 28) throw new EOFException(); v |= (b & 0x7F) << s; s += 7; } while ((b & 0x80) != 0); return v; }
    private static void packet(OutputStream o, byte[] d) throws IOException { var(o, d.length); o.write(d); }

    /** odpověď serveru jako JSON, nebo null, když neodpovídá. Blokuje – volat mimo hlavní vlákno. */
    public static String status(Addr a) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(a.host, a.port), 4000); s.setSoTimeout(4000);
            var b = new ByteArrayOutputStream(); byte[] h = a.host.getBytes(StandardCharsets.UTF_8);
            var(b, 0); var(b, 774); var(b, h.length); b.write(h); b.write(a.port >> 8); b.write(a.port); var(b, 1);
            OutputStream o = new BufferedOutputStream(s.getOutputStream()); packet(o, b.toByteArray()); packet(o, new byte[]{0}); o.flush();
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream())); var(in); if (var(in) != 0) return null;
            int n = var(in); if (n < 0 || n > 1_000_000) return null; byte[] j = new byte[n]; in.readFully(j); return new String(j, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) { return null; }
    }
    public static boolean is(Addr a, String mark) { String s = status(a); return s != null && s.contains(mark); }

    /** povolí na tomhle serveru příchod přepojených hráčů; true = nastavení se právě změnilo a chce restart */
    public static boolean allowTransfers() throws IOException {
        Path f = Path.of("server.properties"); if (!Files.exists(f)) return false; String t = Files.readString(f);
        if (t.matches("(?s).*(?m)^accepts-transfers=true\\s*$.*")) return false;
        t = t.matches("(?s).*(?m)^accepts-transfers=.*") ? t.replaceAll("(?m)^accepts-transfers=.*$", "accepts-transfers=true") : t + (t.endsWith("\n") ? "" : "\n") + "accepts-transfers=true\n";
        Files.writeString(f, t); return true;
    }
}
