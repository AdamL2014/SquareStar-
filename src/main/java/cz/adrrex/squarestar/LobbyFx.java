package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.GameType;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** 3D efekty v lobby: obří létající nápis, obíhající raketa, NPC pro minihry, točící se bedny a dvojskok. */
public final class LobbyFx implements Listener {
    private final SquareStar pl;
    private record Pixel(Display d, int letter, Vector3f base, Vector3f scale) {}
    private final List<Pixel> title = new ArrayList<>();
    private final List<Display> rocket = new ArrayList<>();
    private final List<ItemDisplay> spinners = new ArrayList<>();
    private ItemDisplay earth, clouds, moon; private double moonAng;
    /** Měsíc obíhá Zemi (střed Země 0.5, Y+85, 30.5), mírně nakloněná dráha */
    private Location moonPos(double a) { double R = 72; return new Location(pl.mars, 0.5 + Math.cos(a) * R, Lobby.Y + 58 + Math.sin(a) * 6, 30.5 + Math.sin(a) * R); }
    private float earthSpin, cloudSpin;
    private final Map<String, Mannequin> npcs = new LinkedHashMap<>();
    private double phase, orbit;
    private float spin;
    private int tick;
    private Location titleCenter;
    private static final String TAG = "ss_fx";

    // 5x7 pixelové písmo
    private static final Map<Character, String[]> FONT = new HashMap<>();
    static {
        String[] d = {
                "A 01110 10001 10001 11111 10001 10001 10001", "B 11110 10001 10001 11110 10001 10001 11110", "C 01111 10000 10000 10000 10000 10000 01111",
                "D 11110 10001 10001 10001 10001 10001 11110", "E 11111 10000 10000 11110 10000 10000 11111", "F 11111 10000 10000 11110 10000 10000 10000",
                "G 01111 10000 10000 10011 10001 10001 01111", "H 10001 10001 10001 11111 10001 10001 10001", "I 11111 00100 00100 00100 00100 00100 11111",
                "J 00111 00010 00010 00010 00010 10010 01100", "K 10001 10010 10100 11000 10100 10010 10001", "L 10000 10000 10000 10000 10000 10000 11111",
                "M 10001 11011 10101 10101 10001 10001 10001", "N 10001 11001 10101 10011 10001 10001 10001", "O 01110 10001 10001 10001 10001 10001 01110",
                "P 11110 10001 10001 11110 10000 10000 10000", "Q 01110 10001 10001 10001 10101 10010 01101", "R 11110 10001 10001 11110 10100 10010 10001",
                "S 01111 10000 10000 01110 00001 00001 11110", "T 11111 00100 00100 00100 00100 00100 00100", "U 10001 10001 10001 10001 10001 10001 01110",
                "V 10001 10001 10001 10001 10001 01010 00100", "W 10001 10001 10001 10101 10101 10101 01010", "X 10001 10001 01010 00100 01010 10001 10001",
                "Y 10001 10001 01010 00100 00100 00100 00100", "Z 11111 00001 00010 00100 01000 10000 11111", "0 01110 10011 10101 10101 11001 10001 01110",
                "1 00100 01100 00100 00100 00100 00100 01110", "2 01110 10001 00001 00110 01000 10000 11111", "3 11110 00001 00001 01110 00001 00001 11110",
                "4 00010 00110 01010 10010 11111 00010 00010", "5 11111 10000 11110 00001 00001 10001 01110", "6 01110 10000 10000 11110 10001 10001 01110",
                "7 11111 00001 00010 00100 01000 01000 01000", "8 01110 10001 10001 01110 10001 10001 01110", "9 01110 10001 10001 01111 00001 00001 01110",
                "! 00100 00100 00100 00100 00100 00000 00100", "- 00000 00000 00000 11111 00000 00000 00000", "  00000 00000 00000 00000 00000 00000 00000"};
        for (String s : d) FONT.put(s.charAt(0), s.substring(2).split(" "));
    }

    public LobbyFx(SquareStar pl) { this.pl = pl; }

    public void spawnAll() {
        for (Entity e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        onlineTxt = null; title.clear(); rocket.clear(); trail.clear(); spinners.clear(); npcs.clear();
        if (pl.getConfig().getBoolean("lobby.fx.title", true)) spawnTitle();
        if (pl.getConfig().getBoolean("lobby.fx.rocket", true)) spawnRocket();
        spawnNpcs();
        if (pl.getConfig().getBoolean("lobby.vidrift-npc", true)) spawnVidrift();
        spawnRedstoneNpc();
        spawnSpinners(); spawnZones();
        if (pl.getConfig().getBoolean("lobby.fx.earth", true)) spawnEarth();
    }

    // ---------------- obří 3D nápis ----------------
    private final List<TextDisplay> logo = new ArrayList<>(); private float logoScale;
    private TextDisplay onlineTxt; private int shownOnline = -1;
    private void spawnTitle() {
        if ("model".equalsIgnoreCase(pl.getConfig().getString("lobby.fx.title-style", "model"))) { spawnTitle3d(); return; }
        if (!"blocks".equalsIgnoreCase(pl.getConfig().getString("lobby.fx.title-style", "model"))) { spawnLogo(); return; }
        String text = pl.getConfig().getString("lobby.title", "SQUARESTAR").toUpperCase(Locale.ROOT);
        float s = (float) pl.getConfig().getDouble("lobby.fx.title-scale", 1.4);
        int cols = text.length() * 6 - 1;
        titleCenter = new Location(pl.mars, 0.5, Lobby.Y + 26, 44.5);
        Material[] grad = {Material.YELLOW_CONCRETE, Material.ORANGE_CONCRETE, Material.ORANGE_CONCRETE, Material.RED_CONCRETE, Material.RED_CONCRETE, Material.RED_TERRACOTTA, Material.RED_TERRACOTTA};
        for (int li = 0; li < text.length(); li++) {
            String[] g = FONT.getOrDefault(text.charAt(li), FONT.get(' '));
            for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++) {
                if (g[r].charAt(c) != '1') continue;
                int col = li * 6 + c;
                // čteno od spawnu (hráč kouká na +Z, takže sloupce jdou do -X)
                float x = (cols / 2f - col - 1) * s, y = (6 - r) * s;
                add(li, new Vector3f(x, y, 0), new Vector3f(s, s, s * 1.2f), grad[r].createBlockData());
                add(li, new Vector3f(x - 0.12f * s, y - 0.18f * s, s * 0.6f), new Vector3f(s * 1.08f, s * 1.08f, s * 0.9f), Material.BLACK_CONCRETE.createBlockData());
            }
        }
    }

    /** nápis SQUARESTAR z bloků (jeden 3D model z resource packu) stojí na dřevěném krovu nad pódiem */
    private void spawnTitle3d() {
        titleCenter = new Location(pl.mars, 0.5, Lobby.Y + 12.9, 21.6, 180, 0);
        var it = new ItemStack(Material.PAPER); var im = it.getItemMeta(); im.setItemModel(new org.bukkit.NamespacedKey("squarestar", "lobby_title")); it.setItemMeta(im);
        pl.mars.spawn(titleCenter, ItemDisplay.class, e -> { e.setItemStack(it); e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setBrightness(new Display.Brightness(15, 15)); e.setViewRange(4f); e.setDisplayWidth(30); e.setDisplayHeight(8);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(8.4f, 8.4f, 8.4f), new Quaternionf())); e.addScoreboardTag(TAG); e.setPersistent(false); });
        shownOnline = -1;
        onlineTxt = pl.mars.spawn(new Location(pl.mars, 0.5, Lobby.Y + 9.35, 19.9, 180, 0), TextDisplay.class, e -> { e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); e.setShadowed(true); e.setBrightness(new Display.Brightness(15, 15)); e.setViewRange(3f);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(2.4f, 2.4f, 2.4f), new Quaternionf())); e.addScoreboardTag(TAG); e.setPersistent(false); });
        updateOnline();
    }

    /** 3D nápis Minecraft fontem: každé písmeno zvlášť (vlní se), za ním tmavší vrstvy = hloubka */
    private static final int DEPTH = 5;
    private static final String[] GRAD = {"#FFF25A", "#FFD83A", "#FFBE2A", "#FFA020", "#FF8418", "#FF6814", "#FF4C12", "#F23410", "#E0200E", "#CC100C"};
    private void spawnLogo() {
        logo.clear();
        logoScale = (float) pl.getConfig().getDouble("lobby.fx.logo-size", 28);
        String text = pl.getConfig().getString("lobby.title", "SQUARESTAR").toUpperCase(Locale.ROOT);
        titleCenter = new Location(pl.mars, 0.5, Lobby.Y + 24, 44.5, 180, 0);
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            for (int k = DEPTH; k >= 0; k--) {
                final int layer = k;
                String col = k == 0 ? GRAD[i * GRAD.length / text.length()] : (k == DEPTH ? "#3A0A06" : "#8A2A10");
                logo.add(pl.mars.spawn(titleCenter, TextDisplay.class, e -> {
                    e.text(net.kyori.adventure.text.Component.text(ch).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)
                            .color(net.kyori.adventure.text.format.TextColor.fromHexString(col)));
                    e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    e.setShadowed(layer == 0);
                    e.setBrightness(new Display.Brightness(15, 15));
                    e.setViewRange(8f);
                    e.setTeleportDuration(0);
                    e.addScoreboardTag(TAG); e.setPersistent(false);
                }));
            }
        }
        logoWave(0);
        spawnOnline();
    }

    /** živý počet hráčů přímo pod obřím nápisem (obnovuje se každou sekundu) */
    private void spawnOnline() {
        float s = logoScale, k = (float) pl.getConfig().getDouble("lobby.fx.online-size", 0.3);
        float off = (float) pl.getConfig().getDouble("lobby.fx.online-offset", -3.5) * s / 28f;
        shownOnline = -1;
        onlineTxt = pl.mars.spawn(titleCenter, TextDisplay.class, e -> {
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(true);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(8f);
            e.setTeleportDuration(0);
            e.setTransformation(new Transformation(new Vector3f(0, off, 0), new Quaternionf(), new Vector3f(s * k, s * k, s * k), new Quaternionf()));
            e.addScoreboardTag(TAG); e.setPersistent(false);
        });
        updateOnline();
    }
    private void updateOnline() {
        if (onlineTxt == null || !onlineTxt.isValid()) return;
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) if (!Basic.vanished.contains(p.getUniqueId())) n++;
        if (n == shownOnline) return;
        shownOnline = n;
        onlineTxt.text(net.kyori.adventure.text.Component.text("● ", net.kyori.adventure.text.format.NamedTextColor.GREEN)
                .append(net.kyori.adventure.text.Component.text(n, net.kyori.adventure.text.format.NamedTextColor.WHITE))
                .append(net.kyori.adventure.text.Component.text(" ONLINE", net.kyori.adventure.text.format.NamedTextColor.GOLD))
                .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
    }
    /** písmena se vlní nahoru-dolů a lehce naklápějí, jako vlna */
    private void logoWave(double t) {
        if (logo.isEmpty()) return;
        float s = logoScale, w = 7 * s / 40f; // šířka tučného písmena v Minecraft fontu
        int per = DEPTH + 1, n = logo.size() / per;
        for (int idx = 0; idx < logo.size(); idx++) {
            TextDisplay d = logo.get(idx);
            if (!d.isValid()) continue;
            int i = idx / per, layer = DEPTH - idx % per;
            double ph = t + i * 0.55;
            float x = (i - (n - 1) / 2f) * w, y = (float) Math.sin(ph) * s * 0.06f;
            d.setInterpolationDelay(0); d.setInterpolationDuration(5);
            d.setTransformation(new Transformation(new Vector3f(x, y - layer * s * 0.004f, -layer * s * 0.012f),
                    new Quaternionf().rotateZ((float) Math.sin(ph + 1.2) * 0.12f), new Vector3f(s, s, s), new Quaternionf()));
        }
    }

    private void add(int letter, Vector3f base, Vector3f scale, BlockData data) {
        BlockDisplay d = pl.mars.spawn(titleCenter, BlockDisplay.class, e -> {
            e.setBlock(data);
            e.setTransformation(new Transformation(base, new AxisAngle4f(), scale, new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(4f);
            e.addScoreboardTag(TAG);
            e.setPersistent(false);
        });
        title.add(new Pixel(d, letter, base, scale));
    }

    // ---------------- 3D Země (model z resource packu, točí se) ----------------
    private void spawnEarth() {
        float s = (float) pl.getConfig().getDouble("lobby.fx.earth-size", 90);
        Location at = new Location(pl.mars, 0.5, Lobby.Y + 85, 30.5);
        earth = earthPart(at, "earth", s);
        clouds = earthPart(at, "earth_clouds", s * 1.06f);
        moon = earthPart(moonPos(0), "moon", s * 0.12f); moon.setTeleportDuration(20);
    }

    private ItemDisplay earthPart(Location at, String model, float s) {
        ItemStack it = new ItemStack(Material.HEART_OF_THE_SEA);
        var meta = it.getItemMeta();
        meta.setItemModel(new NamespacedKey("squarestar", model));
        it.setItemMeta(meta);
        return pl.mars.spawn(at, ItemDisplay.class, e -> {
            e.setItemStack(it);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ((float) Math.toRadians(23)), new Vector3f(s, s, s), new Quaternionf()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(8f);
            e.setDisplayWidth(0); e.setDisplayHeight(0); // 0 = bez ořezu, obří model nezmizí
            e.addScoreboardTag(TAG);
            e.setPersistent(false);
        });
    }

    /** pro 3D mapu na webu: díly rakety (animuje se na webu po stejné dráze) a písmena loga */
    public java.util.Set<Entity> rocketParts() { return new java.util.HashSet<>(rocket); }
    public double rocketOrbit() { return orbit; }
    public java.util.Set<Entity> logoParts() { return new java.util.HashSet<>(logo); }

    private void rotate(ItemDisplay d, float angle, float s) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(40);
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ((float) Math.toRadians(23)).rotateY(angle), new Vector3f(s, s, s), new Quaternionf()));
    }

    // ---------------- raketa ----------------
    private void spawnRocket() {
        Location c = new Location(pl.mars, 0.5, Lobby.Y + 30, 44.5);
        // detailní 3D model rakety z resource packu (osmiboký trup, okénka, ploutve, motor)
        ItemStack it = new ItemStack(Material.PAPER);
        var meta = it.getItemMeta(); meta.setItemModel(new NamespacedKey("squarestar", "rocket_big")); it.setItemMeta(meta);
        rocket.add(pl.mars.spawn(c, ItemDisplay.class, e -> {
            e.setItemStack(it);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            // model stojí svisle (+Y) -> otočit, aby špička mířila dopředu (+Z)
            e.setTransformation(new Transformation(new Vector3f(0, 0, -1.0f), new Quaternionf().rotateX((float) Math.toRadians(90)), new Vector3f(4f, 4f, 4f), new Quaternionf()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(3); e.setViewRange(8f);
            e.addScoreboardTag(TAG); e.setPersistent(false);
        }));
        // plameny otočené dozadu (oheň jinak míří nahoru)
        flame(c, Material.FIRE, -0.45f, -0.45f, -2.1f, 0.9f, 0.9f, 1.4f);
        flame(c, Material.FIRE, -0.3f, -0.3f, -2.4f, 0.6f, 0.6f, 1.9f);
        flame(c, Material.SOUL_FIRE, 0.48f, -0.2f, -2.0f, 0.36f, 0.4f, 0.9f);
        flame(c, Material.SOUL_FIRE, -0.84f, -0.2f, -2.0f, 0.36f, 0.4f, 0.9f);
    }

    /** blok ohně položený naležato: plameny míří do -Z (za raketu) */
    private void flame(Location c, Material m, float x, float y, float z, float w, float h, float len) {
        BlockDisplay d = pl.mars.spawn(c, BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(x * 2, y * 2, z * 2), new Quaternionf().rotateX((float) Math.toRadians(-90)), new Vector3f(w * 2, len * 2, h * 2), new Quaternionf()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(3); e.setViewRange(4f);
            e.addScoreboardTag(TAG); e.setPersistent(false);
        });
        rocket.add(d);
    }

    private void part(Location c, Material m, float x, float y, float z, float sx, float sy, float sz) {
        BlockDisplay d = pl.mars.spawn(c, BlockDisplay.class, e -> {
            e.setBlock(m.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(x * 2, y * 2, z * 2), new AxisAngle4f(), new Vector3f(sx * 2, sy * 2, sz * 2), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTeleportDuration(3);
            e.setViewRange(4f);
            e.addScoreboardTag(TAG);
            e.setPersistent(false);
        });
        rocket.add(d);
    }

    // ---- svítící ohnivá stopa za raketou (vidět z dálky, plynule mizí) ----
    private final List<BlockDisplay> trail = new ArrayList<>();
    private int trailIdx = 0;
    private static final Material[] TRAIL = {Material.SHROOMLIGHT, Material.ORANGE_CONCRETE, Material.ORANGE_STAINED_GLASS, Material.RED_STAINED_GLASS};
    private void trail(Location at) {
        if (trail.isEmpty()) for (int i = 0; i < 24; i++) {
            final int k = i;
            trail.add(pl.mars.spawn(at, BlockDisplay.class, e -> {
                e.setBlock(TRAIL[k % TRAIL.length].createBlockData());
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(8f);
                e.addScoreboardTag(TAG); e.setPersistent(false);
            }));
        }
        BlockDisplay d = trail.get(trailIdx++ % trail.size());
        if (!d.isValid()) return;
        float s = 1.8f;
        d.teleport(at);
        d.setInterpolationDelay(0); d.setInterpolationDuration(0);
        d.setTransformation(new Transformation(new Vector3f(-s / 2, -s / 2, -s / 2), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0); d.setInterpolationDuration(40);
            d.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f((float) Math.random() * 6, 1, 1, 0), new Vector3f(0.05f, 0.05f, 0.05f), new AxisAngle4f()));
        }, 2);
    }

    private Location orbitPos(double t) {
        double rx = 52, rz = 18;
        return new Location(pl.mars, 0.5 + Math.cos(t) * rx, Lobby.Y + 30 + Math.sin(t * 2) * 5, 44.5 + Math.sin(t) * rz);
    }

    // ---------------- NPC ----------------
    public static void npc(Mannequin m, String name, String desc, String look) {
        if (name != null) label(m, name + "\n" + desc); else m.setCustomNameVisible(false);
        m.setImmovable(true);
        m.setAI(false);
        m.setInvulnerable(true);
        m.setSilent(true);
        m.setCollidable(false);
        m.setPersistent(false);
        Color col = switch (look) { case "npc_shop" -> Color.ORANGE; case "ai" -> Color.AQUA; default -> Color.WHITE; };
        suit(m, col, null);
    }

    /** jmenovka nad NPC ve dvou jazycích (každý hráč vidí svou) */
    public static void label(Mannequin m, String text) {
        m.setCustomNameVisible(false);
        m.setDescription(null);
        Bukkit.getScheduler().runTask(SquareStar.I, () -> {
            if (!m.isValid()) return;
            TextDisplay d = m.getWorld().spawn(m.getLocation().add(0, 2.1, 0), TextDisplay.class, x -> {
                x.setBillboard(Display.Billboard.CENTER);
                x.setPersistent(false);
                x.addScoreboardTag("ss_npc_label");
                x.setTransformation(new Transformation(new Vector3f(0, 0.25f, 0), new AxisAngle4f(), new Vector3f(1, 1, 1), new AxisAngle4f()));
            });
            m.addPassenger(d);
            Holo.dual(d, text, m);
        });
    }

    /** Vlastní skin NPC z resource packu (assets/squarestar/textures/entity/npc_skin.png). */
    private static boolean skin(Mannequin m) {
        if (!SquareStar.I.getConfig().getBoolean("lobby.npc-skin-from-pack", false)) return false;
        m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile()
                .skinPatch(sp -> sp.body(net.kyori.adventure.key.Key.key("squarestar", "entity/npc_skin"))).build());
        return true;
    }

    public static void suit(Mannequin m, Color col, Material hand) {
        skin(m); // skin astronauta + brnění navrch
        var eq = m.getEquipment();
        eq.setHelmet(dye(Material.LEATHER_HELMET, Color.WHITE));
        eq.setChestplate(dye(Material.LEATHER_CHESTPLATE, col));
        eq.setLeggings(dye(Material.LEATHER_LEGGINGS, col));
        eq.setBoots(dye(Material.LEATHER_BOOTS, Color.fromRGB(0x333333)));
        if (hand != null) eq.setItemInMainHand(new ItemStack(hand));
    }

    private static ItemStack dye(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        LeatherArmorMeta lm = (LeatherArmorMeta) it.getItemMeta();
        lm.setColor(c);
        it.setItemMeta(lm);
        return it;
    }

    private static final Color[] COLORS = {Color.fromRGB(0xFF9F1C), Color.fromRGB(0x9ADCFF), Color.fromRGB(0xE63946), Color.fromRGB(0x8D99AE), Color.fromRGB(0xD62828),
            Color.fromRGB(0x6A040F), Color.fromRGB(0x2A9D8F), Color.fromRGB(0xFFD60A), Color.fromRGB(0x3A86FF), Color.fromRGB(0x8AC926), Color.fromRGB(0xFF006E)};

    /** odstraní zlaté podstavce starých NPC (dřív byly dál od spawnu) a vrátí tam podlahu */
    static void clearOldPedestals() {
        var w = org.bukkit.Bukkit.getWorld("ss_mars");
        if (w == null) return;
        for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d < 8.5 || d > 16) continue;
            var b = w.getBlockAt(x, Lobby.Y, z);
            if (b.getType() != Material.GOLD_BLOCK) continue;
            Material m = Material.POLISHED_BLACKSTONE_BRICKS;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                Material nb = w.getBlockAt(x + o[0], Lobby.Y, z + o[1]).getType();
                if (nb != Material.GOLD_BLOCK && nb != Material.AIR) { m = nb; break; }
            }
            b.setType(m, false);
        }
    }

    /** pod postavou obyčejná podlaha (dřív tu byl zlatý/ruditový/terakotový blok) */
    static void floor(Location l) {
        var b = l.getWorld().getBlockAt(l.getBlockX(), Lobby.Y, l.getBlockZ());
        if (b.getType() == Material.GOLD_BLOCK || b.getType() == Material.PURPLE_GLAZED_TERRACOTTA || b.getType() == Material.REDSTONE_BLOCK) b.setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
    }
    private void spawnNpcs() {
        // jedno NPC na kategorii (stejné kategorie jako v menu miniher) + PvP
        java.util.List<String> keys = new java.util.ArrayList<>();
        keys.add("PVP");
        for (var c : cz.adrrex.squarestar.game.GameManager.Cat.values()) keys.add(c.name());
        int n = keys.size();
        clearOldPedestals();
        for (int i = 0; i < n; i++) {
            // vepředu dva a dva kolem cesty (uprostřed je volný průchod), na levém konci herna
            double[] deg = LobbyDesign.FRONT; double a = Math.toRadians(deg[Math.min(i, deg.length - 1)]);
            double r = LobbyDesign.RAD;
            double x = Math.cos(a) * r, z = Math.sin(a) * r;
            Location l = new Location(pl.mars, Math.floor(x + 0.5) + 0.5, Lobby.Y + 2, Math.floor(z + 0.5) + 0.5);   // pódium je o blok výš
            l.setDirection(new Vector(-x, 0, -z));
            String key = keys.get(i);
            boolean pvp = key.equals("PVP");
            var cat = pvp ? null : cz.adrrex.squarestar.game.GameManager.Cat.valueOf(key);
            Mannequin m = pl.mars.spawn(l, Mannequin.class, e -> {
                npc(e, pvp ? "&c&l⚔ PvP" : cat.title, pvp ? "&eVyber si režim" : "&eVyber si hru", "game");
                suit(e, pvp ? Color.fromRGB(0xE63946) : COLORS[(keys.indexOf(key) * 3) % COLORS.length], pvp ? Material.DIAMOND_SWORD : cat.icon);
                e.addScoreboardTag(TAG);
                e.addScoreboardTag(pvp ? "ss_npc_pvp" : "ss_npc_cat:" + key); if (pvp) e.addScoreboardTag("ss_npc3d:pvp");
                e.addScoreboardTag("ss_model:" + (pvp ? "pvp" : key.toLowerCase(Locale.ROOT)));
            });
            npcs.put(key, m);
            floor(l);   // místo zlatého bloku má postava vlastní 3D podstavec
        }
    }

    // ---------------- nápisy stran na bránách ----------------
    private void spawnZones() {
        for (Lobby.Zone q : Lobby.ZONES) {
            double ux = Math.round(Math.cos(Math.toRadians(q.deg()))), uz = Math.round(Math.sin(Math.toRadians(q.deg())));
            float yaw = (float) Math.toDegrees(Math.atan2(ux, -uz));   // čelem ke spawnu
            if (!q.board()) sign(q.cs(), new Location(pl.mars, 0.5 + ux * (uz > 0 ? 21.44 : 23.44), Lobby.Y + 6.45, 0.5 + uz * (uz > 0 ? 21.44 : 23.44), yaw, 0), 5f, new AxisAngle4f());
        }
    }
    private void sign(String cs, Location l, float s, AxisAngle4f rot) {
        TextDisplay t = pl.mars.spawn(l, TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.FIXED); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setShadowed(true); d.setBrightness(new Display.Brightness(15, 15)); d.setViewRange(2f);
            d.setTransformation(new Transformation(new Vector3f(), rot, new Vector3f(s, s, s), new AxisAngle4f())); d.addScoreboardTag(TAG); d.setPersistent(false);
        });
        Holo.dual(t, cs);
    }

    // ---------------- točící se ikony nad bednami ----------------
    private void spawnSpinners() {
        Material[] icons = {Material.EMERALD, Material.DIAMOND, Material.NETHER_STAR};
        int i = 0;
        for (Crates.Type t : pl.crates.types.values()) {
            if (t.loc() == null) continue;
            Material icon = icons[Math.min(i++, icons.length - 1)];
            ItemDisplay d = pl.mars.spawn(t.loc().clone().add(0.5, 2.5, 0.5), ItemDisplay.class, e -> {
                e.setItemStack(new ItemStack(icon));
                e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.9f, 0.9f, 0.9f), new AxisAngle4f()));
                e.setBrightness(new Display.Brightness(15, 15));
                e.addScoreboardTag(TAG);
                e.setPersistent(false);
            });
            spinners.add(d);
        }
    }

    // ---------------- animace ----------------
    public void start() {
        Bukkit.getScheduler().runTaskTimer(pl, () -> {
            if (pl.mars.getPlayers().isEmpty()) return;
            tick++;
            if (!rocket.isEmpty()) {
                orbit += pl.getConfig().getDouble("lobby.fx.rocket-speed", 0.03);
                Location p = orbitPos(orbit), next = orbitPos(orbit + 0.01);
                p.setDirection(next.toVector().subtract(p.toVector()));
                for (Display d : rocket) if (d.isValid()) d.teleport(p);
                Vector dir = p.getDirection();
                Location tail = p.clone().add(dir.clone().multiply(-8));
                Vector push = dir.clone().multiply(-0.35);
                // force = true -> částice vidět i z dálky (až ~512 bloků)
                for (int i = 0; i < 6; i++) pl.mars.spawnParticle(Particle.FLAME, tail, 0, push.getX() + (Math.random() - 0.5) * 0.15, push.getY() + (Math.random() - 0.5) * 0.15, push.getZ() + (Math.random() - 0.5) * 0.15, 1, null, true);
                pl.mars.spawnParticle(Particle.SOUL_FIRE_FLAME, tail, 3, 0.25, 0.25, 0.25, 0.03, null, true);
                pl.mars.spawnParticle(Particle.LARGE_SMOKE, tail.clone().add(dir.clone().multiply(-2)), 2, 0.3, 0.3, 0.3, 0.01, null, true);
                trail(tail);
                if (tick % 4 == 0) pl.mars.spawnParticle(Particle.LAVA, tail, 1, 0.2, 0.2, 0.2, 0, null, true);
            }
            if (tick % 3 == 0 && vidrift != null && vidrift.isValid()) {
                Player near = null; double best = 144;
                for (Player p : pl.mars.getPlayers()) { double d = p.getLocation().distanceSquared(vidrift.getLocation()); if (d < best) { best = d; near = p; } }
                if (near != null) vidrift.lookAt(near.getEyeLocation().getX(), near.getEyeLocation().getY(), near.getEyeLocation().getZ(), io.papermc.paper.entity.LookAnchor.EYES);
            }
            if (tick % 3 == 0) for (Mannequin m : npcs.values()) {
                if (!m.isValid()) continue;
                Player near = null; double best = 100;
                for (Player p : pl.mars.getPlayers()) { double d = p.getLocation().distanceSquared(m.getLocation()); if (d < best) { best = d; near = p; } }
                if (near != null) m.lookAt(near.getEyeLocation().getX(), near.getEyeLocation().getY(), near.getEyeLocation().getZ(), io.papermc.paper.entity.LookAnchor.EYES);
                else m.setRotation((float) Math.toDegrees(Math.atan2(m.getLocation().getX(), -m.getLocation().getZ())), 0);
            }
            if (tick % 2 == 0) logoWave(tick * 0.12);
            if (tick % 20 == 0) updateOnline();
            ambient();
            if (tick % 10 == 0 && !title.isEmpty()) {
                phase += 0.55;
                for (Pixel px : title) {
                    if (!px.d().isValid()) continue;
                    float off = (float) Math.sin(phase + px.letter() * 0.55) * 1.1f;
                    px.d().setInterpolationDelay(0);
                    px.d().setInterpolationDuration(20);
                    px.d().setTransformation(new Transformation(new Vector3f(px.base().x, px.base().y + off, px.base().z), new AxisAngle4f(), px.scale(), new AxisAngle4f()));
                }
            }
            if (tick % 20 == 0 && !npcs.isEmpty()) {
                // NPC občas zamávají a kolem jiskří hvězdy
                Mannequin m = new ArrayList<>(npcs.values()).get((int) (Math.random() * npcs.size()));
                if (m.isValid()) { m.swingMainHand(); pl.mars.spawnParticle(Particle.HAPPY_VILLAGER, m.getLocation().add(0, 2.1, 0), 3, 0.3, 0.2, 0.3); }
            }
            if (tick % 5 == 0) {
                for (int i = 0; i < 6; i++) {
                    double ang = Math.random() * Math.PI * 2, r = 10 + Math.random() * 60;
                    pl.mars.spawnParticle(Particle.ELECTRIC_SPARK, Math.cos(ang) * r, Lobby.Y + 22 + Math.random() * 45, Math.sin(ang) * r + 20, 1, 0, 0, 0, 0);
                }
                for (ItemDisplay d : spinners) if (d.isValid()) pl.mars.spawnParticle(Particle.ENCHANT, d.getLocation(), 3, 0.3, 0.3, 0.3, 0.4);
            }
            if (tick % 20 == 0) {
                float es = (float) pl.getConfig().getDouble("lobby.fx.earth-size", 90);
                pl.crates.idle();
                earthSpin += (float) Math.toRadians(8); cloudSpin += (float) Math.toRadians(11);
                rotate(earth, earthSpin, es); rotate(clouds, cloudSpin, es * 1.06f);
                if (moon != null && moon.isValid()) { moonAng += Math.toRadians(1.5); moon.teleport(moonPos(moonAng)); rotate(moon, (float) moonAng, es * 0.12f); }
                spin += (float) Math.toRadians(120);
                for (ItemDisplay d : spinners) {
                    if (!d.isValid()) continue;
                    d.setInterpolationDelay(0);
                    d.setInterpolationDuration(40);
                    d.setTransformation(new Transformation(new Vector3f(0, (float) Math.sin(spin) * 0.25f, 0), new Quaternionf().rotateY(spin), new Vector3f(0.9f, 0.9f, 0.9f), new Quaternionf()));
                }
                for (var e : npcs.entrySet()) {
                    if (!e.getValue().isValid()) continue;
                    boolean pvpN = e.getKey().equals("PVP");
                    var cat = pvpN ? null : cz.adrrex.squarestar.game.GameManager.Cat.valueOf(e.getKey());
                    int n = pvpN ? pl.games.playingPvp() : cat.games.stream().mapToInt(pl.games::playing).sum();
                    for (var x : e.getValue().getPassengers()) if (x instanceof TextDisplay lbl)
                        Holo.setText(lbl, (pvpN ? "&c&l⚔ PvP" : cat.title) + "\n" + (n > 0 ? "&a" + n + " hraje" : "&7nikdo nehraje") + " &8| &eKlikni");
                }
            }
        }, 40, 2);
    }

    // ---------------- atmosféra lobby: prach, padající hvězdy, polární záře nad kopulí, světlušky ----------------
    private final java.util.Random fxr = new java.util.Random();
    private void ambient() {
        var w = pl.mars;
        if (w.getPlayers().isEmpty()) return;
        // marsovský prach ve větru
        for (int i = 0; i < 3; i++) {
            double a = fxr.nextDouble() * Math.PI * 2, d = Lobby.D + 1 + fxr.nextDouble() * 24;
            w.spawnParticle(Particle.DUST, new Location(w, Math.cos(a) * d, Lobby.Y + 1.5 + fxr.nextDouble() * 4, Math.sin(a) * d), 1, 0.5, 0.2, 0.5, 0, new Particle.DustOptions(Color.fromRGB(205, 110, 60), 1.4f));
        }
        // polární záře – rotující prstenec nad kopulí
        double base = tick * 0.05;
        for (int i = 0; i < 4; i++) {
            double a = base + i * Math.PI / 2;
            Color c = Color.fromRGB(java.awt.Color.HSBtoRGB((float) ((tick * 0.004 + i * 0.25) % 1), 0.7f, 1f) & 0xFFFFFF);
            w.spawnParticle(Particle.DUST, new Location(w, Math.cos(a) * 31, Lobby.Y + 27 + Math.sin(a * 3) * 1.5, Math.sin(a) * 31), 2, 0.3, 0.3, 0.3, 0, new Particle.DustOptions(c, 2.2f));
        }
        // světlušky uvnitř kopule
        if (tick % 2 == 0) w.spawnParticle(Particle.GLOW, new Location(w, fxr.nextGaussian() * 7, Lobby.Y + 1.5 + fxr.nextDouble() * 5, fxr.nextGaussian() * 7), 1, 0, 0, 0, 0);
        // jiskry nad hvězdou uprostřed
        if (tick % 4 == 0) w.spawnParticle(Particle.WAX_OFF, new Location(w, 0.5, Lobby.Y + 1.2, 0.5), 2, 0.8, 0.1, 0.8, 0);
        // padající hvězda přes oblohu (každé ~4 s)
        if (tick % 40 == 0) {
            double sx = fxr.nextInt(120) - 60, sz = fxr.nextInt(120) - 60, y = Lobby.Y + 60 + fxr.nextInt(25);
            double vx = (fxr.nextBoolean() ? 1 : -1) * (1.5 + fxr.nextDouble()), vz = fxr.nextDouble() - 0.5;
            for (int k = 0; k < 18; k++) w.spawnParticle(Particle.END_ROD, new Location(w, sx + vx * k, y - k * 0.6, sz + vz * k), 1, 0, 0, 0, 0, null, true);
            w.spawnParticle(Particle.FIREWORK, new Location(w, sx + vx * 18, y - 10.8, sz + vz * 18), 6, 0.3, 0.3, 0.3, 0.05, null, true);
        }
        // krystalové věže jemně září
        if (tick % 6 == 0) for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + Math.PI / 4;
            w.spawnParticle(Particle.WITCH, new Location(w, Math.cos(a) * 36 + 0.5, Lobby.Y + 9, Math.sin(a) * 36 + 0.5), 2, 0.6, 2, 0.6, 0);
        }
    }

    // ---------------- VidRift postava: „podívej se na film" ----------------
    private Mannequin vidrift;
    private void spawnVidrift() {
        Location l = new Location(pl.mars, -15.5, Lobby.Y + 1, 4.5);   // strana OBJEVUJ (vpravo)
        l.setDirection(new Vector(16, 0, -4));
        vidrift = pl.mars.spawn(l, Mannequin.class, e -> {
            label(e, "&b&lVid&d&lRift\n&fPodívej se na film! &8| &eKlikni");
            e.setImmovable(true);
            e.setAI(false);
            e.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile()
                    .skinPatch(sp -> sp.body(net.kyori.adventure.key.Key.key("squarestar", "entity/vidrift_skin"))).build());
            e.getEquipment().setItemInMainHand(new ItemStack(Material.SPYGLASS));
            e.addScoreboardTag(TAG);
            e.addScoreboardTag("ss_npc_vidrift"); e.addScoreboardTag("ss_npc3d:vidrift"); e.addScoreboardTag("ss_model:vidrift");
        });
        // cedule VidRift ZA postavou (dál od středu, aby nic nepřekrývala)
        Vector back = l.getDirection().clone().multiply(-1).setY(0).normalize();
        Location sg = l.clone().add(back.getX() * 1.6, 3.0, back.getZ() * 1.6);
        TextDisplay vh = pl.mars.spawn(sg, TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(220, 7, 6, 13));
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.6f, 1.6f, 1.6f), new AxisAngle4f()));
            d.setBrightness(new Display.Brightness(15, 15));
            d.addScoreboardTag(TAG); d.setPersistent(false);
        });
        Holo.dual(vh, "&b&lVid&d&lRift\n&f▶ Podívej se na film ◀\n&7filmy &8• &7kanály &8• &7hry");
        floor(l);
    }
    // ---------------- Redstone týden NPC (vlevo vpředu, zrcadlově k VidRiftu) ----------------
    private void spawnRedstoneNpc() {
        Location l = new Location(pl.mars, -11.5, Lobby.Y + 1, -11.5);
        l.setDirection(new Vector(12, 0, 12));
        pl.mars.spawn(l, Mannequin.class, e -> {
            label(e, "&c&l⚡ Redstone týden\n&7Téma: &e" + pl.redstone.theme() + " &8| &eKlikni");
            e.setImmovable(true);
            e.setAI(false);
            skin(e);
            e.getEquipment().setItemInMainHand(new ItemStack(Material.REDSTONE_TORCH));
            e.getEquipment().setHelmet(new ItemStack(Material.REDSTONE_LAMP));
            e.addScoreboardTag(TAG);
            e.addScoreboardTag("ss_npc_redstone"); e.addScoreboardTag("ss_npc3d:redstone"); e.addScoreboardTag("ss_model:redstone");
        });
        floor(l);
    }
    public void openRedstone(Player p) { if (RedstoneWeek.voting()) pl.redstone.visit(p, 0); else pl.redstone.join(p); }

    public void openVidrift(Player p) {
        String url = pl.getConfig().getString("ranks.vidrift-url", "https://vidriftvideo.netlify.app");
        boolean en = Lang.en(p);
        ChatFree.send(p, U.c("&8» &b&lVid&d&lRift &7" + (en ? "Czech video platform: movies, channels and games." : "česká video platforma: filmy, kanály a hry.")));
        ChatFree.send(p, U.c(en ? "&e&l▶ CLICK HERE &7to open VidRift" : "&e&l▶ KLIKNI SEM &7a otevři VidRift")
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(url))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c("&b" + url))));
        U.title(p, "&b&lVid&d&lRift", en ? "&7Welcome to the cinema!" : "&7Vítej v kině!");
        ChatFree.send(p, U.c(en ? "&7Cinema: click the screen to open a video." : "&7Kino: klikni na plátno a otevřeš video."));
        cinemaGo(p);
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
        if (vidrift != null && vidrift.isValid()) { vidrift.swingMainHand(); pl.mars.spawnParticle(Particle.NOTE, vidrift.getLocation().add(0, 2.3, 0), 5, 0.4, 0.2, 0.4, 1); }
    }

    // ---------------- KINO VidRift: sál mimo lobby, na plátně se střídají videa z VidRiftu ----------------
    private static final int CIN_X = 400, CIN_Z = 400;
    private TextDisplay cinScreen; private int cinIdx;
    private java.util.List<String[]> cinVideos() {
        var out = new java.util.ArrayList<String[]>();
        for (String l : pl.getConfig().getStringList("cinema.videos")) { String[] a = l.split("\\|", 2); if (a.length == 2) out.add(new String[]{a[0].trim(), a[1].trim()}); }
        if (out.isEmpty()) out.add(new String[]{"Video od Adrrexe", "https://vidriftvideo.netlify.app/#/v/bb59ce54-8f45-44f0-b7ae-e85088654cd3"});
        return out;
    }
    private void buildCinema() {
        World w = pl.mars; int y = Lobby.Y, x0 = CIN_X - 11, x1 = CIN_X + 11, z0 = CIN_Z, z1 = CIN_Z + 26;
        if (w.getBlockAt(CIN_X, y, z1 - 2).getType() == Material.BLACK_CONCRETE) { startCinemaScreen(); return; }   // už postaveno
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int h = 0; h <= 11; h++) {
            boolean wall = x == x0 || x == x1 || z == z0 || z == z1, roof = h == 11, floor = h == 0;
            Material m = floor ? ((x + z & 1) == 0 ? Material.BLACK_CONCRETE : Material.GRAY_CONCRETE) : roof ? Material.BLACK_CONCRETE : wall ? (h % 4 == 0 ? Material.PURPLE_CONCRETE : Material.BLACK_CONCRETE) : Material.AIR;
            w.getBlockAt(x, y + h, z).setType(m, false); }
        for (int x = x0 + 3; x <= x1 - 3; x += 4) for (int z = z0 + 4; z <= z1 - 3; z += 6) w.getBlockAt(x, y + 11, z).setType(Material.SEA_LANTERN, false);
        for (int z = z0 + 2; z <= z1 - 1; z++) { w.getBlockAt(CIN_X, y + 1, z).setType(Material.RED_CARPET, false); }
        for (int r = 0; r < 7; r++) { int z = z0 + 9 + r * 2, base = y + r;
            for (int x = x0 + 1; x <= x1 - 1; x++) { for (int h = y + 1; h <= base; h++) w.getBlockAt(x, h, z).setType(Material.BLACK_CONCRETE, false); w.getBlockAt(x, base, z + 1).setType(Material.BLACK_CONCRETE, false);
                if (Math.abs(x - CIN_X) >= 2) { var d = (org.bukkit.block.data.type.Stairs) Material.RED_NETHER_BRICK_STAIRS.createBlockData(); d.setFacing(org.bukkit.block.BlockFace.NORTH);
                    w.getBlockAt(x, base + 1, z + 1).setBlockData(d, false); w.getBlockAt(x, base + 1, z).setType(Material.AIR, false); } else w.getBlockAt(x, base + 1, z).setType(Material.RED_CARPET, false); } }
        for (int x = CIN_X - 9; x <= CIN_X + 9; x++) for (int h = 2; h <= 9; h++) w.getBlockAt(x, y + h, z0 + 1).setType(x == CIN_X - 9 || x == CIN_X + 9 || h == 2 || h == 9 ? Material.QUARTZ_BLOCK : Material.SMOOTH_QUARTZ, false);
        for (int x = CIN_X - 2; x <= CIN_X + 2; x++) for (int h = 1; h <= 2; h++) w.getBlockAt(x, y + h, z1 - 1).setType(Material.AIR, false);
        for (int x = CIN_X - 2; x <= CIN_X + 2; x++) w.getBlockAt(x, y + 3, z1 - 1).setType(Material.LIGHT_BLUE_CONCRETE, false);
        w.getBlockAt(CIN_X - 3, y + 1, z1 - 1).setType(Material.SEA_LANTERN, false); w.getBlockAt(CIN_X + 3, y + 1, z1 - 1).setType(Material.SEA_LANTERN, false);
        w.getBlockAt(CIN_X, y, z1 - 2).setType(Material.BLACK_CONCRETE, false);
        w.getBlockAt(x0, y + 5, z0 + 12).setType(Material.AIR, false);
        for (var e : w.getEntities()) if (e.getScoreboardTags().contains("ss_cin")) e.remove();
        startCinemaScreen();
    }
    private void startCinemaScreen() {
        World w = pl.mars; int y = Lobby.Y;
        if (cinScreen != null && cinScreen.isValid()) return;
        for (var e : w.getNearbyEntities(new Location(w, CIN_X, y + 5, CIN_Z + 13), 14, 12, 16)) if (e.getScoreboardTags().contains("ss_cin")) e.remove();
        cinScreen = w.spawn(new Location(w, CIN_X + 0.5, y + 3.2, CIN_Z + 1.9, 0, 0), TextDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_cin"); d.setBillboard(Display.Billboard.FIXED);
            d.setBackgroundColor(Color.fromARGB(255, 8, 8, 24)); d.setBrightness(new Display.Brightness(15, 15)); d.setLineWidth(400); d.setViewRange(0f);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) Math.PI, 0, 1, 0), new Vector3f(6f, 6f, 6f), new AxisAngle4f())); });
        w.spawn(new Location(w, CIN_X + 0.5, y + 2, CIN_Z + 2.2), org.bukkit.entity.Interaction.class, i -> { i.setInteractionWidth(18f); i.setInteractionHeight(7f); i.setPersistent(false); i.addScoreboardTag("ss_cin"); i.addScoreboardTag("ss_cin_screen"); });
        w.spawn(new Location(w, CIN_X + 0.5, y + 1, CIN_Z + 25.5), org.bukkit.entity.Interaction.class, i -> { i.setInteractionWidth(5f); i.setInteractionHeight(3f); i.setPersistent(false); i.addScoreboardTag("ss_cin"); i.addScoreboardTag("ss_cin_exit"); });
        w.spawn(new Location(w, CIN_X + 0.5, y + 4.2, CIN_Z + 25.4, 180, 0), TextDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_cin"); d.setBillboard(Display.Billboard.CENTER); d.text(U.c("&a&l⬅ VÝCHOD &7(klikni)")); });
        Bukkit.getScheduler().runTaskTimer(pl, t -> { if (cinScreen == null || !cinScreen.isValid()) { t.cancel(); return; }
            var v = cinVideos(); String[] cur = v.get(cinIdx++ % v.size());
            if (false) cinScreen.text(U.c("\n&b&lVid&d&lRift &7— &fKINO\n\n&e&l▶ " + cur[0] + "\n\n&7Klikni na plátno a otevřeš video\n&8" + (cinIdx % v.size() + 1) + "/" + v.size() + "\n"));
        }, 10, 120);
        if (pl.cinema != null) pl.cinema.setup();
    }
    private void cinemaGo(Player p) {
        buildCinema();
        p.teleportAsync(new Location(pl.mars, CIN_X + 0.5, Lobby.Y + 1, CIN_Z + 23.5, 0, 0));
    }
    private void cinemaOpen(Player p) {
        var v = cinVideos(); String[] cur = v.get(Math.floorMod(cinIdx - 1, v.size()));
        ChatFree.send(p, U.c("&8» &b&lVid&d&lRift &7— &f" + cur[0]));
        ChatFree.send(p, U.c(Lang.en(p) ? "&e&l▶ CLICK HERE &7to watch the video" : "&e&l▶ KLIKNI SEM &7a přehraj video").clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(cur[1]))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c("&b" + cur[1]))));
        p.playSound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
    }
    @EventHandler public void cinemaClick(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        var t = e.getRightClicked().getScoreboardTags();
        if (t.contains("ss_cin_screen")) { e.setCancelled(true); cinemaOpen(e.getPlayer()); }
        else if (t.contains("ss_cin_exit")) { e.setCancelled(true); e.getPlayer().teleportAsync(new Location(pl.mars, 0.5, Lobby.Y + 1, 0.5)); }
    }
    @EventHandler public void cinemaHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        var t = e.getEntity().getScoreboardTags(); if (!(e.getDamager() instanceof Player p)) return;
        if (t.contains("ss_cin_screen")) { e.setCancelled(true); cinemaOpen(p); } else if (t.contains("ss_cin_exit")) { e.setCancelled(true); p.teleportAsync(new Location(pl.mars, 0.5, Lobby.Y + 1, 0.5)); }
    }

    // ---------------- interakce ----------------
    private cz.adrrex.squarestar.game.GameManager.Cat npcCat(Entity e) {
        for (String t : e.getScoreboardTags()) if (t.startsWith("ss_npc_cat:")) return cz.adrrex.squarestar.game.GameManager.Cat.valueOf(t.substring(11));
        return null;
    }

    private GameType npcGame(Entity e) {
        for (String t : e.getScoreboardTags()) if (t.startsWith("ss_npc_game:")) return GameType.valueOf(t.substring(12));
        return null;
    }

    @EventHandler public void clickNpc(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getRightClicked().getScoreboardTags().stream().anyMatch(t -> t.startsWith("ss_npc3d:"))) return;
        if (e.getRightClicked().getScoreboardTags().contains("ss_npc_vidrift")) { e.setCancelled(true); openVidrift(e.getPlayer()); return; }
        if (e.getRightClicked().getScoreboardTags().contains("ss_npc_redstone")) { e.setCancelled(true); openRedstone(e.getPlayer()); return; }
        if (e.getRightClicked().getScoreboardTags().contains("ss_npc_pvp")) { e.setCancelled(true); pl.games.openPvp(e.getPlayer()); return; }
        var cc = npcCat(e.getRightClicked());
        if (cc != null) { e.setCancelled(true); pl.games.openCat(e.getPlayer(), cc); return; }
        GameType g = npcGame(e.getRightClicked());
        if (g == null) return;
        e.setCancelled(true);
        pl.games.join(e.getPlayer(), g);
    }

    @EventHandler public void hitNpc(EntityDamageByEntityEvent e) {
        if (e.getEntity().getScoreboardTags().stream().anyMatch(t -> t.startsWith("ss_npc3d:"))) return;
        if (e.getEntity().getScoreboardTags().contains("ss_npc_vidrift")) { e.setCancelled(true); if (e.getDamager() instanceof Player p) openVidrift(p); return; }
        if (e.getEntity().getScoreboardTags().contains("ss_npc_redstone")) { e.setCancelled(true); if (e.getDamager() instanceof Player p) openRedstone(p); return; }
        if (e.getEntity().getScoreboardTags().contains("ss_npc_pvp")) { e.setCancelled(true); if (e.getDamager() instanceof Player p) pl.games.openPvp(p); return; }
        var cc = npcCat(e.getEntity());
        if (cc != null) { e.setCancelled(true); if (e.getDamager() instanceof Player p) pl.games.openCat(p, cc); return; }
        GameType g = npcGame(e.getEntity());
        if (g == null) return;
        e.setCancelled(true);
        if (e.getDamager() instanceof Player p) pl.games.join(p, g);
    }

    // ---------------- dvojskok ----------------
    private boolean canDouble(Player p) {
        return p.getWorld() == pl.mars && pl.games.of(p) == null && !pl.fly.on(p) && (p.getGameMode() == GameMode.ADVENTURE || p.getGameMode() == GameMode.SURVIVAL)
                && pl.getConfig().getBoolean("lobby.double-jump", true);
    }

    @SuppressWarnings("deprecation")
    @EventHandler public void ground(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!p.getAllowFlight() && p.isOnGround() && canDouble(p)) p.setAllowFlight(true);
    }

    @EventHandler public void doubleJump(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        if (!canDouble(p) || !e.isFlying()) return;
        e.setCancelled(true);
        p.setAllowFlight(false);
        p.setFlying(false);
        p.setVelocity(p.getLocation().getDirection().multiply(1.1).setY(0.85));
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 15, 0.3, 0.05, 0.3, 0.05);
        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 8, 0.2, 0.05, 0.2, 0.02);
        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 1.4f);
    }
}
