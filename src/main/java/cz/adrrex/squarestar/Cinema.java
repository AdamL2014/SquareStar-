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
    public static final int X = 400, Z = 400, COLS = 6, ROWS = 3, FPS = 5, PAUSE = 6 * FPS;   // pauza mezi projekcemi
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
    private boolean inHall(Location l) {
        return l.getWorld() == pl.mars && l.getX() >= X - 11 && l.getX() <= X + 12 && l.getZ() >= Z && l.getZ() <= Z + 27 && l.getY() < y() + 14 && l.getY() > y() - 3;
    }

    /** postaví plátno z map, promítačku, bar a sedačky (volá se po postavení sálu) */
    public void setup() {
        World wd = pl.mars; int y = y();
        for (var e : wd.getNearbyEntities(new Location(wd, X, y + 5, Z + 13), 14, 12, 16)) if (e.getScoreboardTags().contains("ss_cinx")) e.remove();
        // stěna plátna: černá, kolem obrazu zlatý rám
        int cx0 = X - 3, cx1 = cx0 + COLS - 1, hTop = 7, hBot = hTop - ROWS + 1;
        for (int x = X - 9; x <= X + 9; x++) for (int hh = 2; hh <= 9; hh++) {
            boolean in = x >= cx0 && x <= cx1 && hh >= hBot && hh <= hTop, rim = x >= cx0 - 1 && x <= cx1 + 1 && hh >= hBot - 1 && hh <= hTop + 1;
            wd.getBlockAt(x, y + hh, Z + 1).setType(in ? Material.BLACK_CONCRETE : rim ? Material.GOLD_BLOCK : Material.BLACK_CONCRETE, false); }
        for (int x = X - 9; x <= X + 9; x++) wd.getBlockAt(x, y + 1, Z + 2).setType(Material.RED_WOOL, false);   // opona dole
        // mapy
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int i = r * COLS + c; MapView v = view(i);
            ItemStack map = new ItemStack(Material.FILLED_MAP); var mm = (org.bukkit.inventory.meta.MapMeta) map.getItemMeta(); mm.setMapView(v); map.setItemMeta(mm);
            Location at = new Location(wd, cx0 + c, y + hTop - r, Z + 2);
            wd.spawn(at, GlowItemFrame.class, f -> { f.setFacingDirection(org.bukkit.block.BlockFace.SOUTH, true); f.setItem(map, false); f.setVisible(false); f.setFixed(true);
                f.setInvulnerable(true); f.setPersistent(false); f.addScoreboardTag("ss_cinx"); });
        }
        // promítačka vzadu nahoře
        int pz = Z + 25; double py = y + 9.2;
        for (int x = X - 1; x <= X + 1; x++) wd.getBlockAt(x, y + 8, pz).setType(Material.DARK_OAK_SLAB, false);
        Location base = new Location(wd, X + 0.5, py - 0.7, pz + 0.5);
        disp(base, Material.GRAY_CONCRETE, -0.4f, 0f, -0.5f, 0.8f, 0.6f, 1f, 0);
        disp(base, Material.BLACK_CONCRETE, -0.15f, 0.12f, -0.75f, 0.3f, 0.3f, 0.3f, 0);
        disp(base, Material.SEA_LANTERN, -0.1f, 0.17f, -0.8f, 0.2f, 0.2f, 0.06f, 0);
        reels = new BlockDisplay[]{ disp(base.clone().add(0, 0.95, 0.25), Material.BLACK_CONCRETE, -0.35f, -0.35f, -0.04f, 0.7f, 0.7f, 0.08f, 0),
                disp(base.clone().add(0, 0.95, -0.25), Material.BLACK_CONCRETE, -0.35f, -0.35f, -0.04f, 0.7f, 0.7f, 0.08f, 0) };
        for (var rd : reels) rd.setRotation(90, 0);
        // paprsek světla k plátnu
        Vector3f from = new Vector3f(X + 0.5f, (float) py - 0.4f, pz - 0.3f), to = new Vector3f(X + 0.5f - 0.5f + COLS / 2f, y + hTop - ROWS / 2f + 1f, Z + 2.1f);
        float len = from.distance(to), pitch = (float) Math.asin((from.y - to.y) / len);
        wd.spawn(new Location(wd, from.x, from.y, from.z), BlockDisplay.class, d -> { d.setBlock(Material.WHITE_STAINED_GLASS.createBlockData()); d.setPersistent(false); d.addScoreboardTag("ss_cinx");
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(-0.175f, -0.175f, 0), new org.joml.Quaternionf().rotateX(-pitch), new Vector3f(0.35f, 0.35f, -len), new org.joml.Quaternionf())); });
        // bar s popcornem a pitím (vlevo u vchodu)
        int bz = Z + 23;
        for (int x = X - 9; x <= X - 5; x++) { wd.getBlockAt(x, y + 1, bz).setType(Material.RED_CONCRETE, false); wd.getBlockAt(x, y + 2, bz).setType(Material.WHITE_CONCRETE, false); }
        snack(new Location(wd, X - 7.5 + 1, y + 3.4, bz + 0.5), "popcorn", "ss_cin_pop");
        snack(new Location(wd, X - 7.5 - 1, y + 3.4, bz + 0.5), "cinema_drink", "ss_cin_drink");
        wd.spawn(new Location(wd, X - 6.5, y + 4.7, bz + 0.5, 180, 0), TextDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_cinx"); d.setBillboard(Display.Billboard.CENTER);
            d.text(U.c("&e&l🍿 BAR\n&7Klikni na popcorn nebo pití")); d.setBackgroundColor(Color.fromARGB(160, 40, 0, 0)); });
        wd.spawn(new Location(wd, X + 0.5, y + hTop + 2.6, Z + 2.2), TextDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_cinx"); d.setBillboard(Display.Billboard.FIXED);
            d.setRotation(180, 0); d.text(U.c("&b&lVid&d&lRift &f&lKINO &7— &ePět nocí v Dřevěnce")); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(2f, 2f, 2f), new AxisAngle4f())); });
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
        if (in.isEmpty()) { if (frame != -1) { frame = -1; java.util.Arrays.fill(cur, (byte) 0); drawn++; } return; }
        if (frame == -1 && pauseLeft == 0) pauseLeft = 2 * FPS;   // někdo přišel: za 2 s začínáme
        if (pauseLeft > 0) {
            if (--pauseLeft == 0) {
                frame = 0; java.util.Arrays.fill(cur, (byte) 0);
                for (Player p : in) { p.stopSound("squarestar:cinema.trailer"); p.playSound(new Location(pl.mars, X + 0.5, y() + 5, Z + 6), "squarestar:cinema.trailer", SoundCategory.RECORDS, 2.5f, 1f); }
            } else return;
        }
        if (frame >= frames.size()) { pauseLeft = PAUSE; frame = -1; return; }
        try { Inflater inf = new Inflater(); inf.setInput(frames.get(frame)); byte[] d = new byte[cur.length]; int n = 0; while (n < d.length && !inf.finished()) n += inf.inflate(d, n, d.length - n); inf.end();
            for (int i = 0; i < cur.length; i++) cur[i] ^= d[i]; } catch (Exception ex) { frame = frames.size(); return; }
        frame++; drawn++;
        for (MapView v : views) if (v != null) for (Player p : in) p.sendMap(v);
    }

    @EventHandler public void click(PlayerInteractEntityEvent e) {
        var t = e.getRightClicked().getScoreboardTags();
        if (t.contains("ss_cin_pop") || t.contains("ss_cin_drink")) { e.setCancelled(true); give(e.getPlayer(), t.contains("ss_cin_pop") ? "popcorn" : "cinema_drink"); }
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
