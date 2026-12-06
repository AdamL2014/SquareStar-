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
        if (m == Material.LADDER || m == Material.VINE || n.endsWith("_WALL_SIGN") || n.endsWith("_WALL_HANGING_SIGN")) return "w" + face(d);
        if (n.endsWith("_STAIRS") && d instanceof org.bukkit.block.data.type.Stairs st) return "s" + face(d) + (st.getHalf() == org.bukkit.block.data.Bisected.Half.TOP ? "t" : "b");
        if (n.endsWith("_TRAPDOOR") && d instanceof org.bukkit.block.data.type.TrapDoor td) return td.isOpen() ? "w" + face(d) : td.getHalf() == org.bukkit.block.data.Bisected.Half.TOP ? "tt" : "tb";
        if (n.endsWith("CANDLE") || n.equals("LEVER") || n.endsWith("_BUTTON") || n.endsWith("AMETHYST_CLUSTER") || n.endsWith("AMETHYST_BUD")) return "x";
        if (m == Material.SNOW) return "l";
        if (n.equals("DAYLIGHT_DETECTOR")) return "sb";
        // všechno nepevné (květiny, tráva, pochodně, lucerny, krystaly, sazenice…) = zkřížené čtverce jako ve hře
        if (!m.isSolid() && m != Material.WATER && m != Material.LAVA) return "x";
        return "c";
    }
    private static String face(BlockData d) {
        if (d instanceof org.bukkit.block.data.Directional dr) return switch (dr.getFacing()) { case NORTH -> "n"; case SOUTH -> "s"; case EAST -> "e"; case WEST -> "w"; default -> "n"; };
        if (d instanceof org.bukkit.block.data.MultipleFacing mf) { for (var f : mf.getFaces()) return switch (f) { case NORTH -> "s"; case SOUTH -> "n"; case EAST -> "w"; case WEST -> "e"; default -> "n"; }; }
        return "n";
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
        JsonArray models = new JsonArray(), npcs = new JsonArray(), texts = new JsonArray();
        var fx = SquareStar.I.fx;
        java.util.Set<Entity> rocket = fx != null ? fx.rocketParts() : java.util.Set.of(), logo = fx != null ? fx.logoParts() : java.util.Set.of();
        for (Entity e : w.getEntities()) {
            Location el = e.getLocation();
            if (Math.abs(el.getX()) > R + 10 || Math.abs(el.getZ()) > R + 10) continue;
            // NPC (Mannequin): pozice, otočení a barvy brnění (kombinéza)
            if (e instanceof org.bukkit.entity.Mannequin mq) {
                JsonObject o = new JsonObject();
                o.addProperty("x", r3(el.getX())); o.addProperty("y", r3(el.getY())); o.addProperty("z", r3(el.getZ())); o.addProperty("yaw", r3(el.getYaw()));
                var eq = mq.getEquipment(); JsonArray arm = new JsonArray();
                for (ItemStack it : new ItemStack[]{eq.getHelmet(), eq.getChestplate(), eq.getLeggings(), eq.getBoots()}) {
                    if (it != null && it.getItemMeta() instanceof org.bukkit.inventory.meta.LeatherArmorMeta lm) arm.add(String.format("#%06x", lm.getColor().asRGB() & 0xffffff));
                    else arm.add(it == null || it.getType().isAir() ? "" : it.getType().name().toLowerCase(Locale.ROOT));
                }
                o.add("armor", arm);
                npcs.add(o);
                continue;
            }
            // nápisy (hologramy, jmenovky NPC, obří logo)
            if (e instanceof org.bukkit.entity.TextDisplay td) {
                if (Holo.isEnCopy(td) || td.getScoreboardTags().contains("ss_hidden")) continue;
                JsonObject o = new JsonObject();
                o.add("cs", seg(td.text()));
                var en = Holo.enOf(td); if (en != null) o.add("en", seg(en));
                o.addProperty("x", r3(el.getX())); o.addProperty("y", r3(el.getY())); o.addProperty("z", r3(el.getZ())); o.addProperty("yaw", r3(el.getYaw()));
                o.addProperty("bb", td.getBillboard() != Display.Billboard.FIXED ? 1 : 0);
                o.addProperty("sh", td.isShadowed() ? 1 : 0);
                o.addProperty("bg", td.isDefaultBackground() ? 0x40000000 : td.getBackgroundColor() == null ? 0 : td.getBackgroundColor().asARGB());
                o.addProperty("lw", td.getLineWidth());
                if (logo.contains(td)) o.addProperty("logo", 1);
                Transformation t = td.getTransformation();
                JsonArray tr = new JsonArray();
                for (float v : new float[]{t.getTranslation().x, t.getTranslation().y, t.getTranslation().z, t.getLeftRotation().x, t.getLeftRotation().y, t.getLeftRotation().z, t.getLeftRotation().w,
                        t.getScale().x, t.getScale().y, t.getScale().z, t.getRightRotation().x, t.getRightRotation().y, t.getRightRotation().z, t.getRightRotation().w}) tr.add(r3(v));
                o.add("t", tr);
                if (e.getVehicle() != null) { Location v = e.getVehicle().getLocation(); o.addProperty("x", r3(v.getX())); o.addProperty("y", r3(v.getY() + e.getVehicle().getHeight() + 0.25)); o.addProperty("z", r3(v.getZ())); }
                texts.add(o);
                if (texts.size() > 400) break;
                continue;
            }
            Location l = e.getLocation();
            if (Math.abs(l.getX()) > R || Math.abs(l.getZ()) > R || l.getY() < y0 || l.getY() > y1 + 20) continue;
            if (!(e instanceof Display d)) continue;
            if (e.getScoreboardTags().contains(Ufo.TAG)) continue;   // UFO jen občas prolétá – na webu má vlastní animaci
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
            if (rocket.contains(e)) o.addProperty("rocket", 1);   // na webu letí po stejné dráze jako ve hře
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
        root.add("npcs", npcs);
        root.add("texts", texts);
        // dráha rakety: x = cx + cos(t)·rx, y = cy + sin(2t)·amp, z = cz + sin(t)·rz; t roste o speed každé 0,1 s
        JsonObject ro = new JsonObject();
        ro.addProperty("cx", 0.5); ro.addProperty("cy", floorY + 30); ro.addProperty("cz", 44.5); ro.addProperty("rx", 52); ro.addProperty("rz", 18); ro.addProperty("amp", 5);
        ro.addProperty("speed", SquareStar.I.getConfig().getDouble("lobby.fx.rocket-speed", 0.03)); ro.addProperty("t", fx != null ? fx.rocketOrbit() : 0);
        root.add("rocket", ro);
        return root.toString().getBytes(StandardCharsets.UTF_8);
    }
    /** text hologramu -> úseky {t, c, b} (barva a tučnost), ať web vykreslí stejné barvy */
    static JsonArray seg(net.kyori.adventure.text.Component c) { JsonArray a = new JsonArray(); flat(c, null, false, a); return a; }
    private static void flat(net.kyori.adventure.text.Component c, net.kyori.adventure.text.format.TextColor col, boolean bold, JsonArray out) {
        if (c.color() != null) col = c.color();
        var bd = c.decoration(net.kyori.adventure.text.format.TextDecoration.BOLD);
        if (bd != net.kyori.adventure.text.format.TextDecoration.State.NOT_SET) bold = bd == net.kyori.adventure.text.format.TextDecoration.State.TRUE;
        if (c instanceof net.kyori.adventure.text.TextComponent t && !t.content().isEmpty()) {
            JsonObject o = new JsonObject(); o.addProperty("t", t.content()); o.addProperty("c", col == null ? "#ffffff" : col.asHexString()); if (bold) o.addProperty("b", 1); out.add(o);
        }
        for (var ch : c.children()) flat(ch, col, bold, out);
    }
    private static double r3(double v) { return Math.round(v * 1000) / 1000.0; }
}
