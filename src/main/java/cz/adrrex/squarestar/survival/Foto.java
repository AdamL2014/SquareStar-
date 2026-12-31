package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Foťák: vykreslí svět z pohledu hráče do obrázku 128×128. Na hlavním vlákně se jen vezme otisk okolních chunků a postav,
 * samotné počítání paprsků běží bokem, takže server nezasekne.
 */
public final class Foto {
    private Foto() { }
    public static final int N = 256; private static final double RANGE = 72;
    private record Look(float[] box, boolean cross, int[] top, int[] side, boolean full) { }
    private static final Map<Material, Look> LOOK = new EnumMap<>(Material.class);
    static {
        int[][] tile; try (var z = new java.util.zip.GZIPInputStream(Foto.class.getResourceAsStream("/foto.bin"))) { var b = java.nio.ByteBuffer.wrap(z.readAllBytes()).asIntBuffer(); tile = new int[b.remaining() / 256][256]; for (int[] t : tile) { b.get(t); for (int i = 0; i < 256; i++) t[i] = t[i] == 0 ? -1 : t[i] & 0xFFFFFF; } } catch (Exception e) { tile = new int[0][]; SquareStar.I.getLogger().warning("Fotak: " + e); }
        try (var in = Foto.class.getResourceAsStream("/foto.txt")) {
            for (String r : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) { String[] a = r.split(" "); Material m = Material.matchMaterial(a[0]); if (m == null) continue;
                float[] b = new float[6]; int i = 0; for (String s : a[1].split(",")) b[i++] = Integer.parseInt(s, 16) / 16f; int[] t = tile[Integer.parseInt(a[3])], s = a[4].equals("=") ? t : tile[Integer.parseInt(a[4])];
                LOOK.put(m, new Look(b, a[2].equals("x"), t, s, b[0] == 0 && b[1] == 0 && b[2] == 0 && b[3] == 1 && b[4] == 1 && b[5] == 1 && !a[2].equals("x"))); }
        } catch (Exception e) { SquareStar.I.getLogger().warning("Fotak: " + e); }
    }

    // ---------------- postavy ----------------
    private static final Map<UUID, BufferedImage> SKIN = new ConcurrentHashMap<>();
    private static final class Body { Vector pos; double sin, cos, scale; URL url; UUID id; BufferedImage skin; BoundingBox bb; int c1, c2; }
    private static int color(EntityType t) {
        return switch (t) { case ZOMBIE, ZOMBIE_VILLAGER, DROWNED -> 0x4F8A46; case HUSK -> 0xA8905E; case CREEPER -> 0x5DBB4A; case SKELETON, STRAY, BOGGED -> 0xC9C9C9; case SPIDER, CAVE_SPIDER, WITHER_SKELETON -> 0x2E2824; case ENDERMAN -> 0x15131A; case PIG -> 0xEFA5A2; case COW -> 0x4A3628; case MOOSHROOM -> 0xA31D1D; case SHEEP, POLAR_BEAR, CHICKEN, GHAST -> 0xEDEDED; case VILLAGER, WANDERING_TRADER -> 0x7A5544; case IRON_GOLEM -> 0xD9D2C8; case WOLF, CAT, RABBIT -> 0xBDB3A8; case FOX -> 0xDD8033; case HORSE, DONKEY, LLAMA, CAMEL -> 0x8A5A34; case SLIME -> 0x6FBF5E; case SQUID -> 0x2B4A66; case GLOW_SQUID -> 0x2FA39A; case BEE -> 0xE8B63A; case WITCH -> 0x4A2D57; case AXOLOTL -> 0xF5B3D6; case ALLAY -> 0x5FCBFF; default -> 0x8A8378; };
    }
    private static BufferedImage skin(Body b) { if (b.url == null) return null; return SKIN.computeIfAbsent(b.id, u -> { try { var c = b.url.openConnection(); c.setConnectTimeout(2500); c.setReadTimeout(2500); try (var in = c.getInputStream()) { return ImageIO.read(in); } } catch (Exception e) { return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB); } }); }

    // ---------------- focení ----------------
    private static final class Scene { double k; ChunkSnapshot[] ch; int cx, cz, r, min, max; Vector o, f, u, s; double day, sunset; boolean flash; Map<Long, Material> furn = new HashMap<>(); int time; boolean space, venus, nether; List<Body> bodies = new ArrayList<>(); }

    /** je před hráčem dost místa, aby se na selfie vešel? */
    public static boolean room(Player p) { var h = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.7); return h == null; }
    /** selfie = kamera před hráčem, otočená na něj; hotový obrázek přijde na hlavním vlákně */
    public static void take(SquareStar pl, Player p, boolean selfie, double zoom, Consumer<BufferedImage> done) {
        World w = p.getWorld(); Location e = p.getEyeLocation(); Vector d = e.getDirection(); Scene s = new Scene(); s.k = Math.tan(Math.toRadians(36)) * zoom;
        if (selfie) { var h = w.rayTraceBlocks(e, d, 2.6); double k = h == null ? 2.3 : Math.max(.6, h.getHitPosition().distance(e.toVector()) - .3); s.o = e.toVector().add(d.clone().multiply(k)).add(new Vector(0, .15, 0)); s.f = d.clone().multiply(-1); } else { s.o = e.toVector(); s.f = d; }
        s.s = Math.abs(s.f.getY()) > .999 ? new Vector(Math.cos(Math.toRadians(e.getYaw())), 0, Math.sin(Math.toRadians(e.getYaw()))).multiply(-1) : new Vector(-s.f.getZ(), 0, s.f.getX()).normalize(); s.u = s.s.clone().crossProduct(s.f).normalize();
        s.flash = p.getEyeLocation().getBlock().getLightFromBlocks() < 9 && (p.getEyeLocation().getBlock().getLightFromSky() < 5 || w.getTime() > 13200 && w.getTime() < 22800);
        s.min = w.getMinHeight(); s.max = w.getMaxHeight(); s.r = 5; s.cx = (int) Math.floor(s.o.getX()) >> 4; s.cz = (int) Math.floor(s.o.getZ()) >> 4; int n = s.r * 2 + 1; s.ch = new ChunkSnapshot[n * n]; Vector ff = s.f.clone().setY(0);
        for (int x = -s.r; x <= s.r; x++) for (int z = -s.r; z <= s.r; z++) {
            double len = Math.hypot(x, z); if (len > s.r + .3 || !w.isChunkLoaded(s.cx + x, s.cz + z)) continue;
            if (len > 1.6 && ff.lengthSquared() > .15 && (x * ff.getX() + z * ff.getZ()) / len / ff.length() < .55) continue;      // chunky za zády nejsou potřeba
            s.ch[(x + s.r) * n + z + s.r] = w.getChunkAt(s.cx + x, s.cz + z).getChunkSnapshot(false, false, false); }
        SvBlocks.around(p, s.furn);
        s.time = (int) (w.getTime() % 24000); int t = s.time; s.day = t < 12000 ? 1 : t < 13800 ? 1 - (t - 12000) / 1800.0 : t < 22200 ? 0 : (t - 22200) / 1800.0; s.sunset = t > 11000 && t < 13800 ? 1 - Math.abs(t - 12400) / 1400.0 : t > 22000 ? 1 - Math.abs(t - 23000) / 1000.0 : 0; s.sunset = Math.max(0, s.sunset);
        s.space = w.getName().equals(SvSurvival.MOON) || w.getName().equals(SvSurvival.STATION); s.venus = w.getName().equals(SvSurvival.VENUS); s.nether = w.getName().equals(SvSurvival.NETHER); if (w.hasStorm()) s.day *= .75;
        for (Entity q : w.getNearbyEntities(new Location(w, s.o.getX(), s.o.getY(), s.o.getZ()), 40, 30, 40)) {
            if (!(q instanceof LivingEntity l) || q instanceof ArmorStand || l.isInvisible() && Dino.kind(l) == null || q == p && !selfie || q instanceof Player v && (v.getGameMode() == GameMode.SPECTATOR || !p.canSee(v))) continue;
            Body b = new Body(); b.id = q.getUniqueId(); b.pos = q.getLocation().toVector(); double yaw = Math.toRadians(l.getLocation().getYaw()); b.sin = Math.sin(yaw); b.cos = Math.cos(yaw); b.bb = q.getBoundingBox().clone().shift(b.pos.clone().multiply(-1)); b.c1 = Dino.kind(l) != null ? switch (Dino.kind(l)) { case "d_trex" -> 0x7A5230; case "d_trike" -> 0x6D7A5A; case "d_brachio" -> 0x5F7F86; case "d_ptero" -> 0x8A5A3A; case "d_raptor_modry" -> 0x3F5F8A; default -> 0x4F7A3A; } : color(q.getType()); b.c2 = 0x8A8378;
            if (q instanceof Player v) { b.url = v.getPlayerProfile().getTextures().getSkin(); b.scale = l.getHeight() / 1.8 * .9375 / 16; b.c1 = 0x3A6EA5; b.c2 = 0xC98F6B; } s.bodies.add(b);
        }
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> { BufferedImage m; try { for (Body b : s.bodies) b.skin = skin(b); m = render(s); } catch (Throwable x) { pl.getLogger().warning("Fotka: " + x); m = null; } BufferedImage r = m; Bukkit.getScheduler().runTask(pl, () -> done.accept(r)); });
    }
    private static BufferedImage render(Scene s) {
        BufferedImage m = new BufferedImage(N, N, BufferedImage.TYPE_INT_RGB); double k = s.k; double[] c = new double[3];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            double R = 0, G = 0, B = 0; for (int q = 0; q < 4; q++) { double a = ((x + .25 + (q & 1) * .5) / N * 2 - 1) * k, b = (1 - (y + .25 + (q >> 1) * .5) / N * 2) * k; double dx = s.f.getX() + s.s.getX() * a + s.u.getX() * b, dy = s.f.getY() + s.u.getY() * b + s.s.getY() * a, dz = s.f.getZ() + s.s.getZ() * a + s.u.getZ() * b, l = Math.sqrt(dx * dx + dy * dy + dz * dz); ray(s, dx / l, dy / l, dz / l, c); R += c[0]; G += c[1]; B += c[2]; }
            m.setRGB(x, y, lim(R / 4) << 16 | lim(G / 4) << 8 | lim(B / 4)); }
        return m;
    }
    private static int lim(double v) { return (int) Math.max(0, Math.min(255, v)); }
    private static ChunkSnapshot chunk(Scene s, int x, int z) { int a = (x >> 4) - s.cx + s.r, b = (z >> 4) - s.cz + s.r, n = s.r * 2 + 1; return a < 0 || b < 0 || a >= n || b >= n ? null : s.ch[a * n + b]; }

    private static void ray(Scene s, double dx, double dy, double dz, double[] out) {
        double ox = s.o.getX(), oy = s.o.getY(), oz = s.o.getZ(); int x = (int) Math.floor(ox), y = (int) Math.floor(oy), z = (int) Math.floor(oz), sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double ix = Math.abs(1 / dx), iy = Math.abs(1 / dy), iz = Math.abs(1 / dz), tx = (dx > 0 ? x + 1 - ox : ox - x) * ix, ty = (dy > 0 ? y + 1 - oy : oy - y) * iy, tz = (dz > 0 ? z + 1 - oz : oz - z) * iz, t = 0; int face = 1, col = -1; double water = 0, hit = RANGE; int px = x, py = y, pz = z; double[] uv = new double[2];
        while (t < RANGE) {
            ChunkSnapshot c = y < s.min || y >= s.max ? null : chunk(s, x, z);
            if (c != null) { Material m = c.getBlockType(x & 15, y, z & 15);
                if (m == Material.WATER) { if (water == 0) water = t + .001; }
                else if (!m.isAir()) { Material as = m == Material.NOTE_BLOCK ? Nabytek.photo(c.getBlockData(x & 15, y, z & 15)) : SvBlocks.host(m) ? s.furn.get(org.bukkit.block.Block.getBlockKey(x, y, z)) : null; Look l = LOOK.get(as == null ? m : as); if (l != null) {
                    if (l.full) { if (t > 0) { double hx = ox + dx * t - x, hy = oy + dy * t - y, hz = oz + dz * t - z; int q = face == 1 ? l.top[cell(hx, hz)] : l.side[cell(face == 0 ? hz : hx, 1 - hy)]; if (q >= 0) { col = q; hit = t; } } }
                    else if (l.cross) { double hl = Math.hypot(dx, dz); if (hl > .05) { double tt = ((x + .5 - ox) * dx + (z + .5 - oz) * dz) / (hl * hl), hy = oy + dy * tt - y, uu = ((ox + dx * tt - x - .5) * -dz + (oz + dz * tt - z - .5) * dx) / hl + .5; if (tt > 0 && hy > 0 && hy < 1 && uu > 0 && uu < 1) { int q = l.side[cell(uu, 1 - hy)]; if (q >= 0) { col = q; hit = tt; face = 1; } } } }
                    else { float y0 = l.box[1], y1 = l.box[4]; if (Tag.SLABS.isTagged(m) && c.getBlockData(x & 15, y, z & 15) instanceof Slab b) { if (b.getType() == Slab.Type.DOUBLE) { y0 = 0; y1 = 1; } else if (b.getType() == Slab.Type.TOP) { y0 = .5f; y1 = 1; } }
                        double a = 0, e = 1e9; int f = -1; double[] lo = {x + l.box[0], y + y0, z + l.box[2]}, hi = {x + l.box[3], y + y1, z + l.box[5]}, o = {ox, oy, oz}, d = {dx, dy, dz};
                        for (int i = 0; i < 3; i++) { double p = (lo[i] - o[i]) / d[i], q = (hi[i] - o[i]) / d[i]; if (p > q) { double v = p; p = q; q = v; } if (p > a) { a = p; f = i; } e = Math.min(e, q); }
                        if (a <= e && f >= 0) { double hx = ox + dx * a - x, hy = oy + dy * a - y, hz = oz + dz * a - z; int q = f == 1 ? l.top[cell(hx, hz)] : l.side[cell(f == 0 ? hz : hx, 1 - hy)]; if (q >= 0) { col = q; hit = a; face = f; } } }
                } }
                if (col >= 0) break; }
            px = x; py = y; pz = z;
            if (tx < ty && tx < tz) { t = tx; tx += ix; x += sx; face = 0; } else if (ty < tz) { t = ty; ty += iy; y += sy; face = 1; } else { t = tz; tz += iz; z += sz; face = 2; }
            if (y < s.min && dy < 0 || y >= s.max && dy > 0) break;
        }
        int ec = -1; double et = hit; for (Body b : s.bodies) { double q = body(b, ox, oy, oz, dx, dy, dz, et, uv); if (q < et) { et = q; ec = (int) uv[0]; } }
        sky(s, dx, dy, dz, out); double sr = out[0], sg = out[1], sb = out[2];
        if (ec >= 0) { double k = flash(s, light(s, (int) Math.floor(ox + dx * et), (int) Math.floor(oy + dy * et), (int) Math.floor(oz + dz * et)), et); out[0] = (ec >> 16) * k; out[1] = (ec >> 8 & 255) * k; out[2] = (ec & 255) * k; hit = et; }
        else if (col >= 0) { double k = flash(s, light(s, px, py, pz), hit) * (face == 1 ? dy < 0 ? 1 : .5 : face == 2 ? .82 : .66), fog = Math.max(0, (hit - RANGE * .6) / (RANGE * .4)); fog *= fog; out[0] = (col >> 16) * k * (1 - fog) + sr * fog; out[1] = (col >> 8 & 255) * k * (1 - fog) + sg * fog; out[2] = (col & 255) * k * (1 - fog) + sb * fog; }
        if (water > 0 && water < hit) { double q = Math.min(.92, .5 + (hit - water) * .06), k = Math.max(.12, s.day); out[0] = out[0] * (1 - q) + 44 * q * k; out[1] = out[1] * (1 - q) + 98 * q * k; out[2] = out[2] * (1 - q) + 178 * q * k; }
    }
    private static int cell(double u, double v) { int a = (int) (u * 16), b = (int) (v * 16); return Math.max(0, Math.min(15, b)) * 16 + Math.max(0, Math.min(15, a)); }
    /** blesk: když je tma, telefon si blízké okolí přisvítí */
    private static double flash(Scene s, double l, double dist) { return s.flash ? Math.max(l, Math.min(.95, 1.05 - dist / 11)) : l; }
    private static double light(Scene s, int x, int y, int z) {
        if (y >= s.max) return Math.max(.2, s.day); ChunkSnapshot c = y < s.min ? null : chunk(s, x, z); if (c == null) return .7;
        double l = Math.max(c.getBlockEmittedLight(x & 15, y, z & 15), c.getBlockSkyLight(x & 15, y, z & 15) * (.46 + .54 * (s.space ? .9 : s.day))) / 15; return s.nether ? .45 + .55 * l : .16 + .84 * l * (.55 + .45 * l);
    }
    private static void sky(Scene s, double dx, double dy, double dz, double[] o) {
        double h = Math.pow(1 - Math.max(0, dy), 3), n = 1 - s.day; int st = (int) Math.floor((Math.atan2(dz, dx) + 4) * 46) * 7919 ^ (int) Math.floor(dy * 60) * 104729; boolean star = dy > .02 && Math.floorMod(st * 31 + (st >> 7), 190) == 0;
        if (s.space) { o[0] = o[1] = o[2] = star ? 235 : 6; return; } if (s.nether) { o[0] = 70; o[1] = 16; o[2] = 14; return; } if (s.venus) { o[0] = 214 - 40 * dy; o[1] = 140 - 30 * dy; o[2] = 60; return; }
        o[0] = (105 + 90 * h) * s.day + (14 + 20 * h) * n; o[1] = (160 + 58 * h) * s.day + (20 + 26 * h) * n; o[2] = 252 * s.day + (48 + 40 * h) * n; if (star && n > .5) { o[0] = o[1] = o[2] = 225; }
        double q = s.sunset * h * (.5 + .5 * Math.abs(dx)); o[0] += (255 - o[0]) * q * .85; o[1] += (130 - o[1]) * q * .7; o[2] += (70 - o[2]) * q * .7;
        double a = (s.time / 24000.0) * Math.PI * 2, X = Math.cos(a), Y = Math.sin(a), up = dx * X + dy * Y, sd = -dx * Y + dy * X;       // slunce a měsíc jdou od východu na západ
        if (Math.abs(dz) < .055 && Math.abs(sd) < .055) { if (up > 0) { o[0] = 255; o[1] = 246; o[2] = 200; } else { o[0] = 226; o[1] = 232; o[2] = 245; } }
    }
    // hlava, tělo, ruce, nohy: x y z rozměr + začátek na skinu
    private static final double[][] PART = {{-4, 24, -4, 8, 8, 8, 0, 0}, {-4, 12, -2, 8, 12, 4, 16, 16}, {-8, 12, -2, 4, 12, 4, 40, 16}, {4, 12, -2, 4, 12, 4, 32, 48}, {-4, 0, -2, 4, 12, 4, 0, 16}, {0, 0, -2, 4, 12, 4, 16, 48}};
    private static double body(Body b, double ox, double oy, double oz, double dx, double dy, double dz, double best, double[] out) {
        double rx = ox - b.pos.getX(), ry = oy - b.pos.getY(), rz = oz - b.pos.getZ(); double q = rx * dx + ry * dy + rz * dz, d2 = rx * rx + (ry + 1) * (ry + 1) + rz * rz; if (q > 2 || d2 > 1 && d2 - q * q > 14) return best;
        double[] o = {rx * b.cos + rz * b.sin, ry, -rx * b.sin + rz * b.cos}, d = {dx * b.cos + dz * b.sin, dy, -dx * b.sin + dz * b.cos}; double k = b.scale; boolean man = b.url != null || k > 0;
        for (int n = 0; n < (man ? 6 : 2); n++) { double[] P = PART[n], lo, hi;
            if (man) { lo = new double[]{P[0] * k, P[1] * k, P[2] * k}; hi = new double[]{(P[0] + P[3]) * k, (P[1] + P[4]) * k, (P[2] + P[5]) * k}; }
            else { double w = b.bb.getWidthX() / 2, h = b.bb.getHeight(); lo = n == 0 ? new double[]{-w * .75, h * .68, -w * .2} : new double[]{-w, 0, -w * .8}; hi = n == 0 ? new double[]{w * .75, h, w * 1.15} : new double[]{w, h * .7, w * .7}; }
            double a = 0, e = 1e9; int f = -1; for (int i = 0; i < 3; i++) { double p = (lo[i] - o[i]) / d[i], r = (hi[i] - o[i]) / d[i]; if (p > r) { double v = p; p = r; r = v; } if (p > a) { a = p; f = i; } e = Math.min(e, r); }
            if (a > e || f < 0 || a >= best) continue; double[] h = {(o[0] + d[0] * a - lo[0]) / (hi[0] - lo[0]), (o[1] + d[1] * a - lo[1]) / (hi[1] - lo[1]), (o[2] + d[2] * a - lo[2]) / (hi[2] - lo[2])}; boolean pos = d[f] < 0; double sh = f == 1 ? pos ? 1 : .55 : f == 2 ? .9 : .72; int c;
            if (man && b.skin != null && b.skin.getWidth() >= 64) { double W = P[3], H = P[4], D = P[5], u, v; if (f == 1) { u = D + (pos ? 0 : W) + h[0] * W; v = (1 - h[2]) * D; } else { v = D + (1 - h[1]) * H; u = f == 2 ? pos ? D + h[0] * W : 2 * D + W + (1 - h[0]) * W : pos ? D + W + (1 - h[2]) * D : h[2] * D; }
                int U = (int) (P[6] + Math.min(u, 2 * (W + D) - .01)), V = (int) (P[7] + v); if (b.skin.getHeight() < 64 && V >= 32) { U = (n == 3 ? 40 : 0) + (int) u; V = 16 + (int) v; } c = 0xFF000000; if (n == 0) c = b.skin.getRGB(Math.min(63, U + 32), Math.min(15, V)); if (n > 0 || c >>> 24 < 128) c = b.skin.getRGB(Math.min(63, U), Math.min(b.skin.getHeight() - 1, V)); }
            else if (man) c = n == 0 ? h[1] > .68 ? 0x4A3020 : b.c2 : n == 2 || n == 3 ? b.c2 : n == 1 ? b.c1 : 0x3B3F78;
            else { c = b.c1; if (n == 0 && f == 2 && pos && h[1] > .45 && h[1] < .65 && (h[0] > .15 && h[0] < .38 || h[0] > .62 && h[0] < .85)) c = 0x101014; }
            best = a; out[0] = ((int) ((c >> 16 & 255) * sh)) << 16 | ((int) ((c >> 8 & 255) * sh)) << 8 | (int) ((c & 255) * sh); }
        return best;
    }
}
