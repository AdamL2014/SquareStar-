package cz.adrrex.squarestar;

import com.google.gson.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emoty bez cizích pluginů: postava z 12 dílů (ItemDisplay) obarvených podle skinu hráče a animace ze souboru emoty.json (stejné jako na webu).
 * Barvy pixelů jdou do modelu přes custom_model_data, takže stačí náš resource pack.
 */
final class EmoteRig {
    private static final int STEP = 2; private static final String TAG = "ss_emote";
    private record Limb(int[] px, int ou, int ov) { }
    private record Skin(BufferedImage im, boolean slim) { }
    private final SquareStar pl; private final Map<String, Limb> limbs = new HashMap<>(); private final List<String> order = new ArrayList<>(); private final Map<String, float[][]> anims = new HashMap<>();
    private final Map<String, Skin> skins = new ConcurrentHashMap<>(); private final Map<String, Long> tried = new ConcurrentHashMap<>(); private Skin spare;

    EmoteRig(SquareStar pl) {
        this.pl = pl;
        try {
            JsonObject j = json("/emoty.json"); for (var e : j.getAsJsonArray("limbs")) order.add(e.getAsString());
            for (var a : j.getAsJsonObject("anims").entrySet()) { JsonArray f = a.getValue().getAsJsonArray(); float[][] o = new float[f.size()][]; for (int i = 0; i < o.length; i++) { JsonArray v = f.get(i).getAsJsonArray(); o[i] = new float[v.size()]; for (int k = 0; k < o[i].length; k++) o[i][k] = v.get(k).getAsFloat(); } anims.put(a.getKey(), o); }
            for (var a : json("/emoty_dily.json").entrySet()) { JsonObject o = a.getValue().getAsJsonObject(); JsonArray v = o.getAsJsonArray("px"), ov = o.getAsJsonArray("ov"); int[] px = new int[v.size()]; for (int i = 0; i < px.length; i++) px[i] = v.get(i).getAsInt(); limbs.put(a.getKey(), new Limb(px, ov.get(0).getAsInt(), ov.get(1).getAsInt())); }
            try (InputStream in = EmoteRig.class.getResourceAsStream("/skafandr.png")) { spare = new Skin(ImageIO.read(in), false); }
        } catch (Exception e) { pl.getLogger().warning("Emoty se nenacetly: " + e); anims.clear(); }
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
    }
    private static JsonObject json(String n) throws IOException { try (var r = new InputStreamReader(Objects.requireNonNull(EmoteRig.class.getResourceAsStream(n)), StandardCharsets.UTF_8)) { return JsonParser.parseReader(r).getAsJsonObject(); } }
    boolean has(String id) { return anims.containsKey(id); }
    int ticks(String id) { return (anims.get(id).length - 1) * STEP; }

    /** skin se stáhne předem (na pozadí), aby byl první emote hned se správným obličejem */
    void warm(Player p) {
        String n = p.getName().toLowerCase(Locale.ROOT); if (Ranks.bedrock(p)) return;
        String url = pl.skins == null ? null : pl.skins.skinUrl(p.getName()); long now = System.currentTimeMillis();
        if (url == null || now - tried.getOrDefault(n, 0L) < 60_000) return; tried.put(n, now);
        boolean slim = p.getPlayerProfile().getTextures().getSkinModel() == org.bukkit.profile.PlayerTextures.SkinModel.SLIM;
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> {
            try { var c = java.net.URI.create(url).toURL().openConnection(); c.setConnectTimeout(6000); c.setReadTimeout(8000);
                try (InputStream in = c.getInputStream()) { BufferedImage im = ImageIO.read(in); if (im != null && im.getWidth() == 64 && im.getHeight() >= 32) skins.put(n, new Skin(im, slim && im.getHeight() == 64)); }
            } catch (Exception e) { pl.getLogger().info("Emoty: skin " + p.getName() + " se nestahl (" + e.getMessage() + ")"); }
        });
    }

    private ItemStack part(String limb, Skin s) {
        String k = s.slim && limb.contains("arm") ? limb + "_slim" : limb; Limb l = limbs.get(k); List<Color> col = new ArrayList<>(l.px.length / 2); boolean old = s.im.getHeight() == 32;
        for (int i = 0; i < l.px.length; i += 2) {
            int u = l.px[i], v = l.px[i + 1], c = 0;
            if (old && v >= 32) { u = limb.contains("arm") ? u + 8 : u - 16; v -= 32; }                                   // starý skin 64×32: levá strana = pravá
            else { int a = u + l.ou, b = v + l.ov; if (b < s.im.getHeight()) c = s.im.getRGB(a, b); }                       // druhá vrstva (čepice, bunda)
            if (c >>> 24 < 128) c = s.im.getRGB(u, v);
            col.add(Color.fromRGB(c & 0xFFFFFF));
        }
        ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "emo_" + k)); var d = m.getCustomModelDataComponent(); d.setColors(col); m.setCustomModelDataComponent(d); it.setItemMeta(m); return it;
    }

    /** jedna běžící animace */
    final class Run {
        private final Player p; private final Location at; private final List<ItemDisplay> parts = new ArrayList<>(); private final float[][] f; private final Quaternionf root;
        private Run(Player p, String id) {
            this.p = p; f = anims.get(id); at = p.getLocation(); Skin s = skins.getOrDefault(p.getName().toLowerCase(Locale.ROOT), spare); root = new Quaternionf().rotateY((float) Math.PI - (float) Math.toRadians(at.getYaw()));
            Location l = at.clone(); l.setYaw(0); l.setPitch(0);
            for (int i = 0; i < order.size(); i++) { ItemStack it = part(order.get(i), s); Transformation t = at(0, i);
                parts.add(l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag(TAG); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setInterpolationDuration(STEP); d.setTransformation(t); })); }
        }
        private Transformation at(int frame, int limb) {
            float[] v = f[Math.min(frame, f.length - 1)]; int i = limb * 7;
            Quaternionf q = new Quaternionf(root).mul(new Quaternionf(v[i + 3], v[i + 4], v[i + 5], v[i + 6]).normalize()).rotateY((float) Math.PI);   // ItemDisplay otáčí model o 180°
            return new Transformation(root.transform(new Vector3f(v[i], v[i + 1], v[i + 2]).div(16)), q, new Vector3f(1, 1, 1), new Quaternionf());
        }
        /** @return false = hráč odešel, emote končí */
        boolean tick(int t) {
            if (p.getWorld() != at.getWorld() || p.getLocation().distanceSquared(at) > 0.8 || p.isDead()) return false;
            if (t % STEP == 0) for (int i = 0; i < parts.size(); i++) { ItemDisplay d = parts.get(i); d.setInterpolationDelay(0); d.setInterpolationDuration(STEP); d.setTransformation(at(t / STEP + 1, i)); }
            return true;
        }
        void end() { parts.forEach(Entity::remove); parts.clear(); }
    }
    Run start(Player p, String id) { return new Run(p, id); }
}
