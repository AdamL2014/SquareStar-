package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Minimapa do ruky (mapa v Minecraftu): pozadí se vykreslí jednou z bloků herní plochy,
 * pak se každý tick kreslí jen šipky hráčů a cíle (např. cíl jobu).
 * follow = true -> mapa jede s hráčem (Mars City, lyže), jinak ukazuje celou trať (rover).
 */
public final class MiniMap {
    /** značka na mapě (cíl, checkpoint) – x, z ve světě */
    public record Mark(double x, double z, MapCursor.Type type) {}

    private final World w;
    private final int x0, z0, x1, z1;
    private final double scale;
    private final boolean follow;
    private final BufferedImage bg;
    private final Supplier<Collection<Player>> players;
    private final Function<Player, List<Mark>> marks;

    /** pozadí: barva z nejvyššího bloku (map color jako ve vanilla mapě), stínování podle výšky */
    public MiniMap(World w, int x0, int z0, int x1, int z1, double scale, boolean follow, int minY, int maxY,
                   Supplier<Collection<Player>> players, Function<Player, List<Mark>> marks) {
        this.w = w; this.x0 = x0; this.z0 = z0; this.x1 = x1; this.z1 = z1; this.scale = scale; this.follow = follow;
        this.players = players; this.marks = marks;
        int W = (int) Math.ceil((x1 - x0) / scale), H = (int) Math.ceil((z1 - z0) / scale);
        bg = new BufferedImage(Math.max(1, W), Math.max(1, H), BufferedImage.TYPE_INT_RGB);
        int[] prev = new int[W];
        for (int pz = 0; pz < H; pz++) for (int px = 0; px < W; px++) {
            int bx = (int) Math.floor(x0 + px * scale), bz = (int) Math.floor(z0 + pz * scale);
            int y = top(bx, bz, minY, maxY);
            Color c;
            if (y == Integer.MIN_VALUE) c = new Color(18, 10, 14);
            else {
                Block b = w.getBlockAt(bx, y, bz);
                org.bukkit.Color mc = b.getBlockData().getMapColor();
                double k = pz == 0 ? 1 : y > prev[px] ? 1.12 : y < prev[px] ? 0.82 : 1;
                c = new Color(cl(mc.getRed() * k), cl(mc.getGreen() * k), cl(mc.getBlue() * k));
            }
            prev[px] = y;
            bg.setRGB(px, pz, c.getRGB());
        }
    }
    private static int cl(double v) { return (int) Math.max(0, Math.min(255, v)); }
    private int top(int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) { Material m = w.getBlockAt(x, y, z).getType(); if (!m.isAir() && m != Material.BARRIER && m != Material.LIGHT) return y; }
        return Integer.MIN_VALUE;
    }

    /** vytvoří mapu pro hráče (každý má vlastní pohled) */
    public ItemStack item(String name) {
        MapView v = Bukkit.createMap(w);
        v.getRenderers().forEach(v::removeRenderer);
        v.setTrackingPosition(false); v.setUnlimitedTracking(false); v.setLocked(true);
        v.addRenderer(new MapRenderer(true) {
            int t;
            @Override public void render(MapView view, MapCanvas canvas, Player viewer) {
                if (t++ % 2 != 0) return;
                double cx, cz;
                if (follow) { cx = viewer.getLocation().getX(); cz = viewer.getLocation().getZ(); }
                else { cx = (x0 + x1) / 2.0; cz = (z0 + z1) / 2.0; }
                double s = follow ? scale : Math.max((x1 - x0), (z1 - z0)) / 128.0;
                for (int py = 0; py < 128; py++) for (int px = 0; px < 128; px++) {
                    double wx = cx + (px - 64) * s, wz = cz + (py - 64) * s;
                    int ix = (int) ((wx - x0) / scale), iz = (int) ((wz - z0) / scale);
                    Color c = ix >= 0 && iz >= 0 && ix < bg.getWidth() && iz < bg.getHeight() ? new Color(bg.getRGB(ix, iz)) : new Color(18, 10, 14);
                    canvas.setPixelColor(px, py, c);
                }
                MapCursorCollection cur = new MapCursorCollection();
                for (Mark m : marks == null ? List.<Mark>of() : marks.apply(viewer)) {
                    byte[] xy = xy(m.x(), m.z(), cx, cz, s);
                    cur.addCursor(new MapCursor(xy[0], xy[1], (byte) 0, m.type(), true));
                }
                for (Player p : players.get()) {
                    if (!p.isOnline() || p.getWorld() != w) continue;
                    byte[] xy = xy(p.getLocation().getX(), p.getLocation().getZ(), cx, cz, s);
                    byte dir = (byte) (Math.round(((p.getLocation().getYaw() % 360 + 360) % 360) / 22.5) & 15);
                    cur.addCursor(new MapCursor(xy[0], xy[1], dir, p == viewer ? MapCursor.Type.PLAYER : MapCursor.Type.BLUE_MARKER, true));
                }
                canvas.setCursors(cur);
            }
        });
        ItemStack it = new ItemStack(Material.FILLED_MAP);
        MapMeta mm = (MapMeta) it.getItemMeta();
        mm.setMapView(v);
        mm.displayName(U.c(name));
        it.setItemMeta(mm);
        return it;
    }
    private static byte[] xy(double wx, double wz, double cx, double cz, double s) {
        int x = (int) Math.round((wx - cx) / s * 2), y = (int) Math.round((wz - cz) / s * 2);
        return new byte[]{(byte) Math.max(-127, Math.min(127, x)), (byte) Math.max(-127, Math.min(127, y))};
    }
}
