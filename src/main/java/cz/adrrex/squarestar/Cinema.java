package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.*;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

/** Kino VidRift: trailer promítaný na plátno z map (6×3 mapy, 5 snímků/s), zvuk z resource packu, promítačka, sedačky, popcorn a pití. */
public class Cinema implements Listener {
    public static final int X = 400, Z = 400, COLS = 6, ROWS = 3, FPS = 5, PAUSE = 15 * FPS;   // pauza mezi projekcemi
    private final SquareStar pl;
    private final List<byte[]> frames = new ArrayList<>();
    private int w, h;
    private byte[] cur;
    private int frame = -1, pauseLeft, drawn = -2;
    private final MapView[] views = new MapView[COLS * ROWS];
    private final int[] tileDrawn = new int[COLS * ROWS];
    private BlockDisplay[] reels = new BlockDisplay[0];

    public Cinema(SquareStar pl) {
        this.pl = pl;
        try (var in = new DataInputStream(new java.io.BufferedInputStream(pl.getResource("cinema.bin")))) {
            byte[] mg = new byte[4]; in.readFully(mg);
            w = in.readUnsignedShort(); h = in.readUnsignedShort(); in.readUnsignedShort(); int n = in.readUnsignedShort();
            for (int i = 0; i < n; i++) { byte[] b = new byte[in.readInt()]; in.readFully(b); frames.add(b); }
        } catch (Exception ex) { pl.getLogger().warning("Kino: video nejde nacist: " + ex); }
        cur = new byte[Math.max(1, w * h)];
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 20 / FPS);
    }

    private static int y() { return Lobby.Y; }
    /** foyer a poslední řada jsou o 6 výš než plátno: vejdeš nahoře a scházíš uličkou dolů */
    private static final int UP = 6, X0 = X - 11, X1 = X + 10, ZF = Z + 41, ROOF = 14, HTOP = 9;
    private boolean inHall(Location l) {
        return l.getWorld() == pl.mars && l.getX() >= X0 && l.getX() <= X1 + 1 && l.getZ() >= Z && l.getZ() <= Z + 26 && l.getY() < y() + ROOF + 1 && l.getY() > y() - 3;
    }
    public Location entry() { return new Location(pl.mars, X, y() + UP + 1, ZF - 3.5, 180, 4); }
    private final List<org.bukkit.block.Block> lamps = new ArrayList<>();
    private final List<BlockDisplay> curtain = new ArrayList<>(); private final List<Float> curtainX = new ArrayList<>();
    private boolean lit = true, open;

    private static void b(World w, int x, int h, int z, Material m) { w.getBlockAt(x, y() + h, z).setType(m, false); }
    private static void stair(World w, int x, int h, int z, Material m, org.bukkit.block.BlockFace f, boolean top) {
        var d = (org.bukkit.block.data.type.Stairs) m.createBlockData(); d.setFacing(f); if (top) d.setHalf(org.bukkit.block.data.Bisected.Half.TOP); w.getBlockAt(x, y() + h, z).setBlockData(d, false); }
    private void lamp(World w, int x, int h, int z) { var d = (org.bukkit.block.data.Lightable) Material.REDSTONE_LAMP.createBlockData(); d.setLit(true); w.getBlockAt(x, y() + h, z).setBlockData(d, false); }

    /** postaví sál a foyer; jen jednou, pozná se podle značky pod podlahou */
    public void build() {
        World w = pl.mars; var mark = w.getBlockAt(X, y() - 3, Z);
        if (mark.getType() != Material.LODESTONE) {
            for (int x = X0 - 1; x <= X1 + 1; x++) for (int z = Z - 1; z <= ZF + 1; z++) for (int h = -1; h <= ROOF + 1; h++) b(w, x, h, z, Material.AIR);
            hall(w); foyer(w); mark.setType(Material.LODESTONE, false);
        }
    }
    private void hall(World w) {
        final Material wood = Material.DARK_OAK_PLANKS, wall = Material.RED_WOOL, dark = Material.BLACK_CONCRETE;
        for (int x = X0; x <= X1; x++) for (int z = Z; z <= Z + 26; z++) {
            int row = Math.min(UP, Math.max(0, (z - Z - 9) / 2)), fl = z < Z + 9 ? 0 : row; boolean side = x == X0 || x == X1, end = z == Z || z == Z + 26;
            for (int h = 0; h <= ROOF; h++) {
                Material m = h == ROOF ? dark : side || end ? dark : h < fl ? dark : h == fl ? (x == X - 1 || x == X ? Material.RED_WOOL : Material.BLACK_WOOL) : Material.AIR;
                if ((side || z == Z + 26) && h > fl && h < ROOF) { int k = h - fl; m = k <= 2 ? wood : k == 3 ? Material.STRIPPED_DARK_OAK_WOOD : h >= ROOF - 1 ? wood : (side ? z - Z : x - X0) % 4 == 2 ? Material.STRIPPED_DARK_OAK_WOOD : wall; }
                b(w, x, h, z, m);
            }
        }
        // římsa pod stropem a teplé světlo mezi panely
        for (int z = Z + 3; z <= Z + 25; z++) { stair(w, X0 + 1, ROOF - 1, z, Material.DARK_OAK_STAIRS, org.bukkit.block.BlockFace.WEST, true); stair(w, X1 - 1, ROOF - 1, z, Material.DARK_OAK_STAIRS, org.bukkit.block.BlockFace.EAST, true); }
        for (int z = Z + 6; z <= Z + 22; z += 4) { int fl = z < Z + 9 ? 0 : Math.min(UP, (z - Z - 9) / 2); lamp(w, X0, fl + 5, z); lamp(w, X1, fl + 5, z); }
        for (int z = Z + 8; z <= Z + 20; z += 6) for (int x : new int[]{X - 6, X - 1, X, X + 5}) lamp(w, x, ROOF, z);
        // řady: opěradlo dozadu, takže sedíš čelem k plátnu; mezi dvojicemi stolek
        for (int r = 0; r < 7; r++) { int z = Z + 10 + 2 * r;
            for (int x = X0 + 2; x <= X1 - 2; x++) { if (x >= X - 1 && x <= X) continue; int k = x < X ? X - 2 - x : x - X - 1;
                if (k % 3 == 2) b(w, x, r + 1, z, Material.POLISHED_BLACKSTONE_SLAB); else stair(w, x, r + 1, z, Material.RED_NETHER_BRICK_STAIRS, org.bukkit.block.BlockFace.SOUTH, false); }
            if (r > 0) for (int x = X - 1; x <= X; x++) stair(w, x, r, z - 1, Material.POLISHED_BLACKSTONE_BRICK_STAIRS, org.bukkit.block.BlockFace.SOUTH, false); }
        // jeviště, stěna plátna a portál
        for (int x = X0 + 1; x <= X1 - 1; x++) { int k = x < X ? X - 1 - x : x - X; b(w, x, 1, Z + 2, wood); b(w, x, 1, Z + 3, wood); b(w, x, 1, Z + 1, wood); stair(w, x, 1, Z + 4, Material.DARK_OAK_STAIRS, org.bukkit.block.BlockFace.NORTH, false);
            for (int h = 2; h < ROOF; h++) b(w, x, h, Z + 1, dark);
            if (x >= X - 5 && x <= X + 4) for (int h = 2; h <= 5; h++) b(w, x, h, Z + 2, h == 5 ? Material.GOLD_BLOCK : k % 3 == 2 ? Material.STRIPPED_DARK_OAK_WOOD : wood);
            if (x < X - 5 || x > X + 4) for (int h = 2; h < ROOF; h++) b(w, x, h, (k & 1) == 0 ? Z + 2 : Z + 3, (k & 1) == 0 ? Material.RED_CONCRETE : Material.RED_WOOL);
            for (int h = HTOP + 2 + (k % 4 == 0 ? 0 : 1); h < ROOF; h++) b(w, x, h, Z + 3, h == ROOF - 1 ? Material.GOLD_BLOCK : (k & 1) == 0 ? Material.RED_CONCRETE : Material.RED_WOOL); }
        // promítací kabina nad dveřmi
        for (int x = X - 3; x <= X + 2; x++) for (int z = Z + 24; z <= Z + 25; z++) for (int h = 10; h < ROOF; h++) b(w, x, h, z, z == Z + 24 && h == 11 && x >= X - 1 && x <= X ? Material.AIR : z == Z + 24 && h == 11 ? Material.GRAY_STAINED_GLASS : wood);
        for (int x = X - 1; x <= X; x++) b(w, x, 11, Z + 25, Material.AIR);
        // dveře do foyer
        for (int x = X - 1; x <= X; x++) b(w, x, UP, Z + 26, Material.RED_WOOL);
        for (int x = X - 2; x <= X + 1; x++) for (int h = UP + 1; h <= UP + 3; h++) b(w, x, h, Z + 26, x == X - 2 || x == X + 1 ? Material.STRIPPED_DARK_OAK_WOOD : Material.AIR);
        for (int x : new int[]{X - 6, X + 5}) w.getBlockAt(x, y() + 3, Z + 6).setBlockData(light(5), false);
        for (int x : new int[]{X - 6, X + 5}) w.getBlockAt(x, y() + 9, Z + 17).setBlockData(light(4), false);
    }
    private static org.bukkit.block.data.BlockData light(int l) { var d = (org.bukkit.block.data.Levelled) Material.LIGHT.createBlockData(); d.setLevel(l); return d; }
    private void foyer(World w) {
        final Material wood = Material.DARK_OAK_PLANKS; int F = UP, T = UP + 6;
        for (int x = X0; x <= X1; x++) for (int z = Z + 27; z <= ZF; z++) { boolean side = x == X0 || x == X1, end = z == ZF;
            for (int h = F - 1; h <= T; h++) { int k = h - F; int step = side ? z - Z : x - X0;
                b(w, x, h, z, k < 0 ? Material.BLACK_CONCRETE : k == 0 ? (side || end ? Material.BLACK_CONCRETE : (x == X - 1 || x == X) ? Material.RED_WOOL : ((x + z) & 1) == 0 ? Material.POLISHED_BLACKSTONE : Material.SMOOTH_QUARTZ)
                        : h == T ? wood : side || end ? (k == 1 ? wood : k == 5 ? Material.STRIPPED_DARK_OAK_WOOD : step % 5 == 0 ? Material.STRIPPED_DARK_OAK_WOOD : Material.RED_TERRACOTTA) : Material.AIR); } }
        for (int x = X0; x <= X1; x++) if (x < X - 2 || x > X + 1) for (int h = F + 1; h < T; h++) b(w, x, h, Z + 26, h == F + 1 ? wood : h == T - 1 ? Material.STRIPPED_DARK_OAK_WOOD : Material.RED_TERRACOTTA);
        for (int z = Z + 29; z < ZF; z += 4) for (int x : new int[]{X - 7, X - 2, X + 1, X + 6}) b(w, x, T, z, Material.OCHRE_FROGLIGHT);
        // hlavní dveře ven
        for (int x = X - 2; x <= X + 1; x++) for (int h = F + 1; h <= F + 3; h++) b(w, x, h, ZF, x == X - 2 || x == X + 1 ? Material.STRIPPED_DARK_OAK_WOOD : Material.LIGHT_BLUE_STAINED_GLASS);
        for (int x = X - 1; x <= X; x++) b(w, x, F + 4, ZF, Material.SEA_LANTERN);
        // bar vlevo: pult, regály s pitím, mrazák, popcornovač
        int cx = X0 + 4;
        for (int z = Z + 30; z <= Z + 37; z++) { b(w, cx, F + 1, z, (z & 1) == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE); b(w, cx, F + 2, z, Material.POLISHED_BLACKSTONE_SLAB);
            b(w, X0 + 1, F + 1, z, Material.BARREL); if (z % 3 != 0) { stair(w, X0 + 1, F + 3, z, Material.DARK_OAK_STAIRS, org.bukkit.block.BlockFace.WEST, true); b(w, X0 + 1, F + 4, z, z % 3 == 1 ? Material.RED_CANDLE : Material.LIGHT_BLUE_CANDLE); } }
        for (int x = X0 + 1; x < cx; x++) { b(w, x, F + 1, Z + 30, (x & 1) == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE); b(w, x, F + 2, Z + 30, Material.POLISHED_BLACKSTONE_SLAB); }
        b(w, cx, F + 2, Z + 35, Material.GLASS); b(w, cx, F + 3, Z + 35, Material.RED_CONCRETE);
        // vpravo lavice pod plakáty a zeleň v rozích
        for (int z : new int[]{Z + 31, Z + 35, Z + 39}) stair(w, X1 - 1, F + 1, z, Material.DARK_OAK_STAIRS, org.bukkit.block.BlockFace.EAST, false);
        for (int[] q : new int[][]{{X1 - 1, Z + 28}, {X0 + 1, ZF - 1}}) { b(w, q[0], F + 1, q[1], Material.POLISHED_BLACKSTONE); b(w, q[0], F + 2, q[1], Material.FLOWERING_AZALEA); }
    }

    /** plátno z map, opona, projektor, plakáty a bar (entity se po načtení kusu světa dělají znovu) */
    public void setup() {
        World wd = pl.mars; int y = y();
        for (var e : wd.getNearbyEntities(new Location(wd, X, y + 7, Z + 21), 14, 13, 23)) if (e.getScoreboardTags().contains("ss_cinx")) e.remove();
        lamps.clear(); curtain.clear(); curtainX.clear(); open = false; lit = true;
        for (int x = X0; x <= X1; x++) for (int z = Z; z <= Z + 25; z++) for (int h = 1; h <= ROOF; h++) { var bl = wd.getBlockAt(x, y + h, z); if (bl.getType() == Material.REDSTONE_LAMP) lamps.add(bl); }
        lights(true);
        int cx0 = X - COLS / 2;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int i = r * COLS + c; MapView v = view(i);
            ItemStack map = new ItemStack(Material.FILLED_MAP); var mm = (org.bukkit.inventory.meta.MapMeta) map.getItemMeta(); mm.setMapView(v); map.setItemMeta(mm);
            Location at = new Location(wd, cx0 + c, y + HTOP - r, Z + 2);
            wd.spawn(at, GlowItemFrame.class, f -> { f.setFacingDirection(org.bukkit.block.BlockFace.SOUTH, true); f.setItem(map, false); f.setVisible(false); f.setFixed(true);
                f.setInvulnerable(true); f.setPersistent(false); f.addScoreboardTag("ss_cinx"); });
        }
        // zlatý rámeček kolem obrazu
        float w2 = COLS / 2f, bot = HTOP + 1 - ROWS; Location c0 = new Location(wd, X, y, Z + 2);
        for (float[] q : new float[][]{{-w2 - .15f, bot - .15f, COLS + .3f, .15f}, {-w2 - .15f, HTOP + 1, COLS + .3f, .15f}, {-w2 - .15f, bot, .15f, ROWS}, {w2, bot, .15f, ROWS}}) disp(c0, Material.GOLD_BLOCK, q[0], q[1], 0, q[2], q[3], .12f, 0);
        // opona: 12 záhybů, při filmu odjede do stran
        for (int i = 0; i < 12; i++) { float x = -5.1f + i * .85f; boolean f = (i & 1) == 0; curtain.add(disp(c0, f ? Material.RED_CONCRETE : Material.RED_WOOL, x, 6, f ? .35f : .5f, .87f, HTOP - 3.6f, .16f, 0)); curtainX.add(x); }
        // hvězdy na stropě a světýlka u schodů svítí i potmě
        var rnd = new java.util.Random(7); Location sky = new Location(wd, X, y + ROOF, Z + 13);
        for (int i = 0; i < 46; i++) { float s = .05f + rnd.nextFloat() * .07f; glow(disp(sky, i % 5 == 0 ? Material.ORANGE_CONCRETE : Material.WHITE_CONCRETE, -9.5f + rnd.nextFloat() * 19, -.02f, -8 + rnd.nextFloat() * 18, s, .03f, s, 0)); }
        for (int r = 0; r < 7; r++) for (int sd = -1; sd <= 1; sd += 2) glow(disp(new Location(wd, X, y + r + 1, Z + 10.2 + 2 * r), Material.OCHRE_FROGLIGHT, sd < 0 ? -1.04f : 1f, .1f, 0, .04f, .06f, .5f, 0));
        // projektor v kabině
        Location base = new Location(wd, X, y + 11.0, Z + 25);
        disp(base, Material.GRAY_CONCRETE, -.4f, .1f, -.5f, .8f, .55f, 1.1f, 0); disp(base, Material.BLACK_CONCRETE, -.18f, .2f, -.85f, .36f, .36f, .36f, 0);
        glow(disp(base, Material.WHITE_CONCRETE, -.12f, .26f, -.88f, .24f, .24f, .04f, 0));
        reels = new BlockDisplay[]{ disp(base.clone().add(.45, .55, .3), Material.BLACK_CONCRETE, -.28f, -.28f, -.04f, .56f, .56f, .08f, 0), disp(base.clone().add(-.45, .55, .3), Material.BLACK_CONCRETE, -.28f, -.28f, -.04f, .56f, .56f, .08f, 0) };
        // bar
        double cy = y + UP + 2.5, cx = X0 + 4.5;
        for (int k = 0; k < 2; k++) { snack(new Location(wd, cx, cy + .4, Z + 33.5 + k), "popcorn", "ss_cin_pop"); snack(new Location(wd, cx, cy + .4, Z + 31.5 + k), "cinema_drink", "ss_cin_drink"); }
        disp(new Location(wd, X0 + 4, y + UP + 2, Z + 35), Material.HONEYCOMB_BLOCK, .06f, .02f, .06f, .88f, .45f, .88f, 0);
        text(new Location(wd, X0 + 1.02, y + UP + 5.05, Z + 34, -90, 0), "&f&lPOPCORN  &7•  &b&lKOLA", 1.5f);
        text(new Location(wd, X, y + UP + 4.35, Z + 27.02, 0, 0), "&6&lSÁL", 2.2f);
        text(new Location(wd, X, y + UP + 4.05, Z + 23.98, 180, 0), "&a&lVÝCHOD", 1.2f);
        text(new Location(wd, X, y + UP + 4.45, ZF - .02, 180, 0), "&a&lVÝCHOD", 1.6f);
        // plakáty: Dřevěnka, VidRift s QR kódem, SquareStar
        String[] po = {"drevenka", "vidrift", "squarestar"};
        for (int i = 0; i < 3; i++) { Location at = new Location(wd, X1 - .04, y + UP + 3.45, Z + 31.5 + 4 * i, 90, 0); ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "poster_" + po[i])); it.setItemMeta(m);
            wd.spawn(at, ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag("ss_cinx"); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setBrightness(new Display.Brightness(13, 13));
                d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(2f, 3f, 1f), new AxisAngle4f())); }); }
        wd.spawn(new Location(wd, X1 - .3, y + UP + 2, Z + 35.5), Interaction.class, i -> { i.setInteractionWidth(1.8f); i.setInteractionHeight(3f); i.setPersistent(false); i.addScoreboardTag("ss_cinx"); i.addScoreboardTag("ss_cin_poster"); });
    }
    private void text(Location l, String s, float k) {
        l.getWorld().spawn(l, TextDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_cinx"); d.setBillboard(Display.Billboard.FIXED); d.text(U.c(s)); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(k, k, k), new AxisAngle4f())); });
    }
    private static void glow(BlockDisplay d) { d.setBrightness(new Display.Brightness(15, 15)); }
    private void lights(boolean on) {
        lit = on;
        for (var l : lamps) if (l.getBlockData() instanceof org.bukkit.block.data.Lightable d && l.getType() == Material.REDSTONE_LAMP) { d.setLit(on); l.setBlockData(d, false); }
    }
    private void curtain(boolean o) {
        if (open == o) return; open = o;
        for (int i = 0; i < curtain.size(); i++) { var d = curtain.get(i); if (!d.isValid()) continue; var t = d.getTransformation(); float x = curtainX.get(i), sx = o ? .34f : .87f;
            if (o) x = i < 6 ? -5.1f + i * .32f : 5.1f - (12 - i) * .32f;
            d.setInterpolationDelay(0); d.setInterpolationDuration(45); d.setTransformation(new Transformation(new Vector3f(x, t.getTranslation().y, t.getTranslation().z), t.getLeftRotation(), new Vector3f(sx, t.getScale().y, t.getScale().z), t.getRightRotation())); }
    }

    private BlockDisplay disp(Location at, Material m, float tx, float ty, float tz, float sx, float sy, float sz, float yaw) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> { d.setBlock(m.createBlockData()); d.setPersistent(false); d.addScoreboardTag("ss_cinx");
            d.setTransformation(new Transformation(new Vector3f(tx, ty, tz), new AxisAngle4f(), new Vector3f(sx, sy, sz), new AxisAngle4f())); });
    }
    private void snack(Location at, String model, String tag) {
        at.getWorld().spawn(at, ItemDisplay.class, d -> { d.setItemStack(item(model)); d.setPersistent(false); d.addScoreboardTag("ss_cinx");
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.8f, 0.8f, 0.8f), new AxisAngle4f())); });
        at.getWorld().spawn(at.clone().add(0, -0.5, 0), Interaction.class, i -> { i.setInteractionWidth(1f); i.setInteractionHeight(1f); i.setPersistent(false); i.addScoreboardTag("ss_cinx"); i.addScoreboardTag(tag); });
    }

    public static ItemStack item(String model) {
        boolean pop = model.equals("popcorn");
        ItemStack it = new ItemStack(pop ? Material.BREAD : Material.HONEY_BOTTLE);
        var m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("squarestar", model));
        m.displayName(U.c(pop ? "&6&l🍿 Popcorn" : "&b&l🥤 Kola"));
        m.lore(List.of(U.c(pop ? "&7Křupavý, slaný, z kina VidRift" : "&7Ledová, s brčkem")));
        var f = m.getFood(); f.setCanAlwaysEat(true); f.setNutrition(pop ? 3 : 2); f.setSaturation(1f); m.setFood(f);
        it.setItemMeta(m);
        return it;
    }

    private MapView view(int i) {
        var ids = pl.getConfig().getIntegerList("cinema.maps");
        MapView v = null;
        if (i < ids.size()) v = Bukkit.getMap(ids.get(i));
        if (v == null) {
            v = Bukkit.createMap(pl.mars);
            var l = new ArrayList<>(ids); while (l.size() <= i) l.add(-1); l.set(i, v.getId());
            pl.getConfig().set("cinema.maps", l); pl.saveConfig();
        }
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setScale(MapView.Scale.CLOSEST); v.setTrackingPosition(false); v.setUnlimitedTracking(false); v.setLocked(true);
        final int idx = i;
        v.addRenderer(new MapRenderer(false) {
            @SuppressWarnings("deprecation")
            @Override public void render(MapView mv, MapCanvas cv, Player p) {
                int ox = (idx % COLS) * 128, oy = (idx / COLS) * 128;
                for (int yy = 0; yy < 128; yy++) for (int xx = 0; xx < 128; xx++) {
                    int sx = ox + xx, sy = oy + yy;
                    cv.setPixel(xx, yy, sx < w && sy < h ? cur[sy * w + sx] : 0);
                }
            }
        });
        views[i] = v;
        return v;
    }

    private void tick() {
        if (frames.isEmpty() || pl.mars == null) return;
        List<Player> in = new ArrayList<>();
        for (Player p : pl.mars.getPlayers()) if (inHall(p.getLocation())) in.add(p);
        for (var r : reels) if (r != null && r.isValid() && !in.isEmpty()) { var t = r.getTransformation(); r.setTransformation(new Transformation(t.getTranslation(),
                new org.joml.Quaternionf().rotateZ((float) (System.currentTimeMillis() % 4000 / 4000.0 * Math.PI * 2)), t.getScale(), t.getRightRotation())); }
        if (in.isEmpty()) { pauseLeft = 0; if (frame != -1) { frame = -1; java.util.Arrays.fill(cur, (byte) 0); drawn++; } if (!lit) lights(true); curtain(false); return; }
        if (frame == -1 && pauseLeft == 0) pauseLeft = 12 * FPS;   // někdo přišel: má 12 s, aby si sedl
        if (pauseLeft > 0) {
            if (pauseLeft % FPS == 0 && pauseLeft > FPS) for (Player p : in) p.sendActionBar(U.tc(p, "&7Film začne za &e" + pauseLeft / FPS + " s&7. Sedni si kliknutím na sedačku."));
            if (pauseLeft == 3 * FPS) { lights(false); for (Player p : in) p.playSound(p, Sound.BLOCK_LEVER_CLICK, 1f, .6f); }
            if (pauseLeft == 2 * FPS) { curtain(true); for (Player p : in) p.playSound(new Location(pl.mars, X, y() + 5, Z + 3), Sound.BLOCK_WOOL_BREAK, 1.5f, .5f); }
            if (--pauseLeft == 0) {
                frame = 0; java.util.Arrays.fill(cur, (byte) 0);
                for (Player p : in) { p.stopSound("squarestar:cinema.trailer"); p.playSound(new Location(pl.mars, X, y() + 6, Z + 8), "squarestar:cinema.trailer", SoundCategory.MASTER, 2.5f, 1f); }
            } else return;
        }
        if (frame >= frames.size()) { pauseLeft = PAUSE; frame = -1; java.util.Arrays.fill(cur, (byte) 0); lights(true); curtain(false); for (MapView v : views) if (v != null) for (Player p : in) p.sendMap(v); return; }
        try { Inflater inf = new Inflater(); inf.setInput(frames.get(frame)); byte[] d = new byte[cur.length]; int n = 0; while (n < d.length && !inf.finished()) n += inf.inflate(d, n, d.length - n); inf.end();
            for (int i = 0; i < cur.length; i++) cur[i] ^= d[i]; } catch (Exception ex) { frame = frames.size(); return; }
        frame++; drawn++;
        for (MapView v : views) if (v != null) for (Player p : in) p.sendMap(v);
    }

    @EventHandler public void click(PlayerInteractEntityEvent e) {
        var t = e.getRightClicked().getScoreboardTags();
        if (t.contains("ss_cin_pop") || t.contains("ss_cin_drink")) { e.setCancelled(true); give(e.getPlayer(), t.contains("ss_cin_pop") ? "popcorn" : "cinema_drink"); }
        else if (t.contains("ss_cin_poster")) { e.setCancelled(true); pl.fx.cinemaOpen(e.getPlayer()); }
        else if (e.getRightClicked() instanceof GlowItemFrame && t.contains("ss_cinx")) e.setCancelled(true);
    }
    @EventHandler public void hit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        var t = e.getEntity().getScoreboardTags();
        if (!t.contains("ss_cinx")) return;
        e.setCancelled(true);
        if (e.getDamager() instanceof Player p && (t.contains("ss_cin_pop") || t.contains("ss_cin_drink"))) give(p, t.contains("ss_cin_pop") ? "popcorn" : "cinema_drink");
    }
    private void give(Player p, String model) {
        int have = 0; for (ItemStack i : p.getInventory().getContents()) if (i != null && i.hasItemMeta() && new NamespacedKey("squarestar", model).equals(i.getItemMeta().getItemModel())) have += i.getAmount();
        if (have >= 3) { p.sendActionBar(U.c("&7Už toho máš dost 🙂")); return; }
        p.getInventory().addItem(item(model));
        p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
        p.sendActionBar(U.c(model.equals("popcorn") ? "&6🍿 Dobrou chuť!" : "&b🥤 Na zdraví!"));
    }

    // sedačky: pravé kliknutí na schod v sále = sedneš si
    @EventHandler public void sit(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        var b = e.getClickedBlock();
        if (b.getType() != Material.RED_NETHER_BRICK_STAIRS || !inHall(b.getLocation()) || e.getPlayer().isInsideVehicle()) return;
        e.setCancelled(true);
        Location at = b.getLocation().add(0.5, 0.3, 0.5); at.setYaw(180);
        ArmorStand s = b.getWorld().spawn(at, ArmorStand.class, a -> { a.setInvisible(true); a.setMarker(true); a.setGravity(false); a.setSmall(true); a.setPersistent(false); a.addScoreboardTag("ss_seat"); });
        s.addPassenger(e.getPlayer());
    }
    @EventHandler public void stand(org.bukkit.event.entity.EntityDismountEvent e) {
        if (e.getDismounted().getScoreboardTags().contains("ss_seat")) { Entity s = e.getDismounted(); Bukkit.getScheduler().runTask(pl, () -> { s.remove();
            if (e.getEntity() instanceof Player p) p.teleport(p.getLocation().add(0, 0.6, 0)); }); }
    }
}
