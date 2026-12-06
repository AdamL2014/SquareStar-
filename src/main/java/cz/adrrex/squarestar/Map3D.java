package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/**
 * Vlastní 3D mapa lobby pro web: exportuje viditelné bloky (jen ty, co mají aspoň jednu odkrytou stěnu)
 * a 3D modely z resource packu (ItemDisplay/BlockDisplay). Web to vykreslí ve WebGL se shadery.
 * Formát: JSON {r, y0, palette:[{n, s, c}], blocks: base64(gzip(x,y,z,pal po 2+1+2+2 bajtech)), models:[...]}
 */
public final class Map3D {
    public static final int R = 72, DOWN = 14, UP = 70;
    private Map3D() {}

    /** tvar bloku pro web: c = kostka, sb/st = spodní/horní deska, f = plochý (koberec), x = rostlina (kříž), t = tenký (sklo, plot, mříž), l = vrstva sněhu */
    static String shape(BlockData d) {
        Material m = d.getMaterial(); String n = m.name();
        if (d instanceof Slab s) return s.getType() == Slab.Type.BOTTOM ? "sb" : s.getType() == Slab.Type.TOP ? "st" : "c";
        if (n.endsWith("_CARPET") || n.endsWith("_PRESSURE_PLATE") || n.equals("RAIL") || n.endsWith("_RAIL") || n.equals("LILY_PAD") || n.equals("REDSTONE_WIRE")) return "f";
        if (n.endsWith("_PANE") || n.endsWith("_FENCE") || n.endsWith("_WALL") || n.equals("IRON_BARS") || n.endsWith("CHAIN") || n.endsWith("_BARS") || n.endsWith("ROD")) return "t";
        if (n.endsWith("TORCH") || n.endsWith("LANTERN") || n.endsWith("_SAPLING") || n.endsWith("FLOWER") || n.equals("SHORT_GRASS") || n.equals("TALL_GRASS") || n.equals("FERN") || n.endsWith("_TULIP") || n.endsWith("MUSHROOM") || n.equals("DEAD_BUSH") || n.endsWith("_ROOTS") || n.endsWith("FUNGUS") || n.equals("SUGAR_CANE") || n.endsWith("_BUTTON") || n.endsWith("_SIGN") || n.endsWith("BANNER") || n.endsWith("CANDLE") || n.equals("LEVER")) return "x";
        if (m == Material.SNOW) return "l";
        return "c";
    }
    static boolean occludes(Block b) {
        Material m = b.getType();
        if (m.isAir() || !m.isOccluding()) return false;
        return shape(b.getBlockData()).equals("c");
    }

    /** složí export lobby (hlavní vlákno) */
    public static byte[] export(World w, int floorY) throws Exception {
        int y0 = floorY - DOWN, y1 = floorY + UP;
        Map<String, Integer> pal = new LinkedHashMap<>();
        JsonArray palette = new JsonArray();
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        int count = 0;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            if (x * x + z * z > (R + 1) * (R + 1)) continue;
            for (int y = y0; y <= y1; y++) {
                Block b = w.getBlockAt(x, y, z);
                Material m = b.getType();
                if (m.isAir() || m == Material.BARRIER || m == Material.LIGHT || m == Material.STRUCTURE_VOID) continue;
                // jen bloky, které jsou aspoň z jedné strany vidět
                if (occludes(b) && occludes(b.getRelative(1, 0, 0)) && occludes(b.getRelative(-1, 0, 0)) && occludes(b.getRelative(0, 1, 0))
                        && occludes(b.getRelative(0, -1, 0)) && occludes(b.getRelative(0, 0, 1)) && occludes(b.getRelative(0, 0, -1))) continue;
                String sh = shape(b.getBlockData());
                String key = m.getKey().getKey() + "|" + sh;
                Integer pi = pal.get(key);
                if (pi == null) {
                    pi = pal.size(); pal.put(key, pi);
                    JsonObject o = new JsonObject();
                    o.addProperty("n", m.getKey().getKey()); o.addProperty("s", sh);
                    org.bukkit.Color c = b.getBlockData().getMapColor();
                    o.addProperty("c", String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()));
                    if (!m.isOccluding()) o.addProperty("t", 1);   // průhledný / neplný
                    if (m.name().contains("GLASS") || m == Material.ICE || m == Material.WATER) o.addProperty("a", 1);
                    int light = m.createBlockData().getLightEmission();
                    if (light > 0) o.addProperty("e", light);
                    palette.add(o);
                }
                int px = x + R, pz = z + R, py = y - y0;
                raw.write(px & 255); raw.write(px >> 8); raw.write(py); raw.write(pz & 255); raw.write(pz >> 8); raw.write(pi & 255); raw.write(pi >> 8);
                count++;
            }
        }
        // 3D modely z resource packu a blokové displeje (rakety, NPC, dekorace…)
        JsonArray models = new JsonArray();
        for (Entity e : w.getEntities()) {
            Location l = e.getLocation();
            if (Math.abs(l.getX()) > R || Math.abs(l.getZ()) > R || l.getY() < y0 || l.getY() > y1 + 20) continue;
            if (!(e instanceof Display d)) continue;
            JsonObject o = new JsonObject();
            if (e instanceof ItemDisplay id) {
                ItemStack it = id.getItemStack();
                if (it == null || it.getType().isAir()) continue;
                var meta = it.getItemMeta();
                String model = meta != null && meta.hasItemModel() ? meta.getItemModel().toString() : "minecraft:" + it.getType().getKey().getKey();
                o.addProperty("k", "i"); o.addProperty("m", model);
            } else if (e instanceof BlockDisplay bd) {
                o.addProperty("k", "b"); o.addProperty("m", bd.getBlock().getMaterial().getKey().getKey());
            } else continue;
            o.addProperty("x", r3(l.getX())); o.addProperty("y", r3(l.getY())); o.addProperty("z", r3(l.getZ()));
            o.addProperty("yaw", r3(l.getYaw())); o.addProperty("bb", d.getBillboard() != Display.Billboard.FIXED ? 1 : 0);
            Transformation t = d.getTransformation();
            JsonArray tr = new JsonArray();
            tr.add(r3(t.getTranslation().x)); tr.add(r3(t.getTranslation().y)); tr.add(r3(t.getTranslation().z));
            tr.add(r3(t.getLeftRotation().x)); tr.add(r3(t.getLeftRotation().y)); tr.add(r3(t.getLeftRotation().z)); tr.add(r3(t.getLeftRotation().w));
            tr.add(r3(t.getScale().x)); tr.add(r3(t.getScale().y)); tr.add(r3(t.getScale().z));
            tr.add(r3(t.getRightRotation().x)); tr.add(r3(t.getRightRotation().y)); tr.add(r3(t.getRightRotation().z)); tr.add(r3(t.getRightRotation().w));
            o.add("t", tr);
            models.add(o);
            if (models.size() > 600) break;
        }
        ByteArrayOutputStream gz = new ByteArrayOutputStream();
        try (GZIPOutputStream g = new GZIPOutputStream(gz)) { g.write(raw.toByteArray()); }
        JsonObject root = new JsonObject();
        root.addProperty("name", "SquareStar");
        root.addProperty("r", R); root.addProperty("y0", y0); root.addProperty("floor", floorY); root.addProperty("count", count);
        root.add("palette", palette);
        root.addProperty("blocks", Base64.getEncoder().encodeToString(gz.toByteArray()));
        root.add("models", models);
        return root.toString().getBytes(StandardCharsets.UTF_8);
    }
    private static double r3(double v) { return Math.round(v * 1000) / 1000.0; }
}
