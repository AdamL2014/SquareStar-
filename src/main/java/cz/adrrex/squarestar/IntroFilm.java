package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;

import java.io.DataInputStream;
import java.util.*;
import java.util.zip.Inflater;

/**
 * Filmové intro (AdrrexStudio -> raketa v marťanské jeskyni -> logo SquareStar) přehrávané na plátně z map 4x2.
 * Každý hráč má vlastní přehrávání (kontextový renderer), plátno je v uzavřené tmavé místnosti vysoko nad Marsem.
 */
public class IntroFilm {
    static final int COLS = 4, ROWS = 2, RX = -4000, RZ = -4000, RY = 290;
    private final SquareStar pl;
    private final List<byte[]> frames = new ArrayList<>();
    private int w, h, fps = 10;
    private final MapView[] views = new MapView[COLS * ROWS];
    private final Map<UUID, byte[]> cur = new HashMap<>();
    private final Map<UUID, Integer> pos = new HashMap<>();
    private boolean built;

    public IntroFilm(SquareStar pl) {
        this.pl = pl;
        try (var in = new DataInputStream(new java.io.BufferedInputStream(pl.getResource("intro.bin")))) {
            byte[] mg = new byte[4]; in.readFully(mg); w = in.readUnsignedShort(); h = in.readUnsignedShort(); fps = in.readUnsignedShort(); int n = in.readUnsignedShort();
            for (int i = 0; i < n; i++) { byte[] b = new byte[in.readInt()]; in.readFully(b); frames.add(b); }
        } catch (Exception ex) { pl.getLogger().warning("Intro film nejde nacist: " + ex); }
    }
    public boolean ok() { return !frames.isEmpty() && pl.mars != null; }
    public int length() { return frames.size(); }
    public int fps() { return fps; }

    /** místo, kde hráč stojí (kouká na plátno, +z) */
    public Location seat() { return new Location(pl.mars, RX + 0.5, RY + 1, RZ + 0.5, 0, 0); }

    /** postaví tmavou místnost s plátnem z map (jednou za běh serveru) */
    public void build() {
        if (built || pl.mars == null) return; built = true;
        World wd = pl.mars;
        wd.getChunkAt(RX >> 4, RZ >> 4).setForceLoaded(true);
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 5; y++) for (int z = -3; z <= 5; z++) {
            boolean wall = x == -4 || x == 4 || y == 0 || y == 5 || z == -3 || z == 5;
            wd.getBlockAt(RX + x, RY + y, RZ + z).setType(wall ? Material.BLACK_CONCRETE : Material.AIR, false); }
        for (var e : wd.getNearbyEntities(new Location(wd, RX, RY + 2, RZ + 3), 6, 4, 4)) if (e.getScoreboardTags().contains("ss_film")) e.remove();
        for (int x = -2; x <= 1; x++) for (int y = 1; y <= 2; y++) wd.getBlockAt(RX + x, RY + y, RZ + 4).setType(Material.BLACK_CONCRETE, false);
        List<Integer> ids = pl.getConfig().getIntegerList("introfilm.maps");
        for (int i = 0; i < views.length; i++) {
            MapView v = i < ids.size() ? Bukkit.getMap(ids.get(i)) : null;
            if (v == null) v = Bukkit.createMap(wd);
            for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
            v.setScale(MapView.Scale.CLOSEST); v.setTrackingPosition(false); v.setUnlimitedTracking(false); v.setLocked(true);
            final int tile = i; v.addRenderer(new MapRenderer(true) { @Override public void render(MapView mv, MapCanvas c, Player p) { draw(tile, c, p); } });
            views[i] = v;
            int col = i % COLS, row = i / COLS;
            // obraz je zrcadlený (koukáme na zeď proti směru z) -> sloupce zprava doleva
            Location at = new Location(wd, RX + 1 - col, RY + 2 - row, RZ + 3);
            final MapView fv = v;
            wd.spawn(at, GlowItemFrame.class, f -> { f.setFacingDirection(BlockFace.NORTH, true); f.setFixed(true); f.setVisible(false); f.setInvulnerable(true);
                f.addScoreboardTag("ss_film"); ItemStack m = new ItemStack(Material.FILLED_MAP); MapMeta mm = (MapMeta) m.getItemMeta(); mm.setMapView(fv); m.setItemMeta(mm); f.setItem(m, false); });
        }
        List<Integer> nid = new ArrayList<>(); for (MapView v : views) nid.add(v.getId());
        if (!nid.equals(ids)) { pl.getConfig().set("introfilm.maps", nid); pl.saveConfig(); }
    }

    private void draw(int tile, MapCanvas c, Player p) {
        byte[] b = cur.get(p.getUniqueId());
        if (b == null) { for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) c.setPixel(x, y, (byte) 119); return; }   // černá
        int off = tile * 128 * 128;
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) c.setPixel(x, y, b[off + y * 128 + x]);
    }

    public void start(Player p) { cur.put(p.getUniqueId(), new byte[w * h]); pos.put(p.getUniqueId(), 0); }
    public void stop(Player p) { cur.remove(p.getUniqueId()); pos.remove(p.getUniqueId()); }

    /** další snímek pro hráče; vrací false, když je film u konce (poslední snímek zůstává) */
    public boolean step(Player p) {
        Integer f = pos.get(p.getUniqueId()); byte[] b = cur.get(p.getUniqueId());
        if (f == null || b == null) return false;
        if (f >= frames.size()) return false;
        try { Inflater inf = new Inflater(); inf.setInput(frames.get(f)); byte[] d = new byte[b.length]; int n = 0;
            while (n < d.length && !inf.finished()) n += inf.inflate(d, n, d.length - n); inf.end();
            for (int i = 0; i < b.length; i++) b[i] ^= d[i]; } catch (Exception ex) { pos.put(p.getUniqueId(), frames.size()); return false; }
        pos.put(p.getUniqueId(), f + 1);
        for (MapView v : views) if (v != null) p.sendMap(v);
        return true;
    }
}
