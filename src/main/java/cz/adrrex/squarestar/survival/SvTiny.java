package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * Zmenšený hráč: těží blok po osminách (blok se zmenšuje, s posledním kouskem zmizí a teprve pak dá item)
 * a zvětší se jen tam, kde se vejde.
 */
public final class SvTiny implements Listener {
    private static final int MAX = 48;                      // rozdělaných bloků v jednom chunku
    private static final class Cut { final Block b; final BlockData data; int mask; final BlockDisplay[] ds = new BlockDisplay[8]; Cut(Block b, BlockData d, int m) { this.b = b; data = d; mask = m; } }
    private static final class Dig { Block b; double done; int swing, next; }
    private final SquareStar pl;
    private final NamespacedKey key;
    private final Map<Block, Cut> cuts = new HashMap<>();
    private final Map<UUID, Dig> digs = new HashMap<>();
    private final Set<UUID> finishing = new HashSet<>();
    private static final Map<UUID, Integer> CLICK = new HashMap<>();

    public SvTiny(SquareStar p) {
        pl = p; key = U.key("sv_tiny"); Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTask(p, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (Chunk c : w.getLoadedChunks()) load(c); });
        Bukkit.getScheduler().runTaskTimer(p, this::tick, 1, 1);
    }

    // ---------------- velikost ----------------
    /** krátká pauza mezi kliky na náramek */
    static boolean ready(Player p) {
        int now = Bukkit.getCurrentTick(); Integer last = CLICK.get(p.getUniqueId());
        if (last != null && now - last < 12) return false;
        CLICK.put(p.getUniqueId(), now); return true;
    }
    /** místo, kde se hráč v dané velikosti vejde (když je třeba, o kousek vedle), jinak null */
    public static Location fit(Player p, double scale) {
        Location l = p.getLocation(); double h = 0.3 * scale + 0.01, top = 1.8 * scale + 0.01;
        double[] st = {0, 0.15, -0.15, 0.3, -0.3, 0.5, -0.5, 0.75, -0.75};
        Location best = null; double bd = 9;
        for (double dy : new double[]{0, 0.5, 1}) {
            for (double dx : st) for (double dz : st) {
                double d = dx * dx + dz * dz + dy; if (d >= bd) continue;
                double x = l.getX() + dx, y = l.getY() + dy + 0.001, z = l.getZ() + dz;
                if (!p.wouldCollideUsing(new BoundingBox(x - h, y, z - h, x + h, y + top, z + h))) { bd = d; best = new Location(l.getWorld(), x, l.getY() + dy, z, l.getYaw(), l.getPitch()); }
            }
            if (best != null) return best;
        }
        return null;
    }
    static boolean small(Player p) { var a = p.getAttribute(Attribute.SCALE); return a != null && a.getValue() < 0.6; }

    // ---------------- těžení ----------------
    private static boolean cube(Block b) {
        Material m = b.getType();
        return m.isOccluding() && m.getHardness() > 0 && !(b.getState(false) instanceof TileState) && SvItems.blockId(b) == null;
    }
    /** první kousek: normální těžení celého bloku, ale ubyde jen osmina */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void first(BlockBreakEvent e) {
        Player p = e.getPlayer(); Block b = e.getBlock();
        Cut old = cuts.get(b);
        if (old != null) { if (b.getType() == Material.BARRIER || b.getType() == Material.PETRIFIED_OAK_SLAB) { e.setCancelled(true); return; } remove(old); }   // blok mezitím někdo přepsal
        if (finishing.contains(p.getUniqueId()) || p.getGameMode() != GameMode.SURVIVAL || !SvSurvival.is(b.getWorld()) || !small(p) || !cube(b)) return;
        int n = 0; for (Block o : cuts.keySet()) if (o.getWorld() == b.getWorld() && o.getX() >> 4 == b.getX() >> 4 && o.getZ() >> 4 == b.getZ() >> 4) n++;
        if (n >= MAX) return;
        e.setCancelled(true);
        Cut c = new Cut(b, b.getBlockData(), 255); cuts.put(b, c);
        Bukkit.getScheduler().runTask(pl, () -> {
            if (cuts.get(b) != c) return;
            if (!b.getBlockData().equals(c.data)) { cuts.remove(b); return; }
            chip(p, c, pick(p, c)); Dig d = new Dig(); d.b = b; d.swing = Bukkit.getCurrentTick(); d.next = d.swing + 4; digs.put(p.getUniqueId(), d);
            U.bar(p, "&b🐜 Jsi malý – těžíš po kouskách");
        });
    }
    @EventHandler(priority = EventPriority.LOWEST) public void hit(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_BLOCK || e.getClickedBlock() == null || !cuts.containsKey(e.getClickedBlock())) return;
        Dig d = digs.computeIfAbsent(e.getPlayer().getUniqueId(), k -> new Dig());
        if (!e.getClickedBlock().equals(d.b)) { d.b = e.getClickedBlock(); d.done = 0; }
        d.swing = Bukkit.getCurrentTick();
    }
    @EventHandler public void swing(PlayerAnimationEvent e) { Dig d = digs.get(e.getPlayer().getUniqueId()); if (d != null) d.swing = Bukkit.getCurrentTick(); }

    private void tick() {
        if (digs.isEmpty()) return;
        int now = Bukkit.getCurrentTick();
        for (UUID id : new ArrayList<>(digs.keySet())) {
            Player p = Bukkit.getPlayer(id); Dig d = digs.get(id);
            if (p == null || now - d.swing > 8 || p.getWorld() != d.b.getWorld()) { digs.remove(id); continue; }
            Block t = p.getTargetBlockExact(6);
            Cut c = t == null ? null : cuts.get(t);
            if (c == null) { digs.remove(id); continue; }                       // vedle už zase těží klient sám
            if (!t.equals(d.b)) { d.b = t; d.done = 0; }
            boolean sm = small(p), cr = p.getGameMode() == GameMode.CREATIVE;
            if (!cr && p.getGameMode() != GameMode.SURVIVAL) continue;
            ItemStack it = p.getInventory().getItemInMainHand();
            float hard = c.data.getMaterial().getHardness();
            boolean ok = !c.data.requiresCorrectToolForDrops() || c.data.isPreferredTool(it);
            double part = sm ? 0.22 : Math.max(0.2, Integer.bitCount(c.mask) / 8.0);   // jaký díl celého bloku se teď těží
            d.done += cr ? 1 : c.data.getDestroySpeed(it, true) * (p.isOnGround() || p.isInsideVehicle() ? 1 : 0.4) / hard / (ok ? 30 : 100) / part;
            if (now % 4 == 0) { Location at = t.getLocation().add(0.5, 0.5, 0.5);
                t.getWorld().playSound(at, c.data.getSoundGroup().getHitSound(), 0.3f, 0.9f);
                t.getWorld().spawnParticle(Particle.BLOCK, at, 3, 0.25, 0.25, 0.25, 0, c.data); }
            if (d.done < 1 || now < d.next) continue;                            // aspoň 4 ticky na kousek, ať je vidět, jak se blok zmenšuje
            d.done = 0; d.next = now + 4;
            if (sm && !cr) chip(p, c, pick(p, c)); else finish(p, c);
        }
    }
    /** osmina, na kterou se hráč dívá (když míří do díry, tak ta nejbližší) */
    private static int pick(Player p, Cut c) {
        Vector o = p.getEyeLocation().toVector(), dir = p.getEyeLocation().getDirection(); int best = -1, near = -1; double bd = 1e9, nd = 1e9;
        Vector base = c.b.getLocation().toVector();
        for (int i = 0; i < 8; i++) {
            if ((c.mask & 1 << i) == 0) continue;
            BoundingBox bb = box(base, i);
            var h = bb.rayTrace(o, dir, 8);
            if (h != null) { double d = h.getHitPosition().distanceSquared(o); if (d < bd) { bd = d; best = i; } }
            double d = bb.getCenter().distanceSquared(o); if (d < nd) { nd = d; near = i; }
        }
        return best >= 0 ? best : near;
    }
    private static BoundingBox box(Vector b, int i) {
        double x = b.getX() + (i & 1) * 0.5, y = b.getY() + (i >> 1 & 1) * 0.5, z = b.getZ() + (i >> 2 & 1) * 0.5;
        return new BoundingBox(x, y, z, x + 0.5, y + 0.5, z + 0.5);
    }
    private void chip(Player p, Cut c, int i) {
        if (denied(p, c)) return;
        c.mask &= ~(1 << i);
        Location at = box(c.b.getLocation().toVector(), i).getCenter().toLocation(c.b.getWorld());
        at.getWorld().spawnParticle(Particle.BLOCK, at, 14, 0.15, 0.15, 0.15, 0, c.data);
        at.getWorld().playSound(at, c.data.getSoundGroup().getBreakSound(), 0.7f, 1.5f);
        if (c.mask == 0) { finish(p, c); return; }
        shape(c); draw(c); save(c.b.getChunk());
    }
    /** smí tu hráč kopat? (pozemky a stavby se mohly změnit) */
    private boolean denied(Player p, Cut c) { return pl.survival.extras.denied(p, c.b.getLocation()); }
    /** poslední kousek: vrátí původní blok a vytěží ho normálně (drop, XP, úkoly, ochrany) */
    private void finish(Player p, Cut c) {
        remove(c); c.b.setBlockData(c.data, false); save(c.b.getChunk());
        finishing.add(p.getUniqueId());
        try { p.breakBlock(c.b); } finally { finishing.remove(p.getUniqueId()); }
    }

    // ---------------- vzhled a tvar ----------------
    /** nahoře nic → jde se po spodní půlce a naopak; jinak plná neviditelná kolize */
    private static void shape(Cut c) {
        boolean low = (c.mask & 0b00110011) != 0, up = (c.mask & 0b11001100) != 0;
        BlockData d = Bukkit.createBlockData(low && up ? "minecraft:barrier" : "minecraft:petrified_oak_slab[type=" + (low ? "bottom" : "top") + "]");
        if (!c.b.getBlockData().equals(d)) c.b.setBlockData(d, false);
    }
    private static void draw(Cut c) {
        for (int i = 0; i < 8; i++) {
            boolean on = (c.mask & 1 << i) != 0; BlockDisplay d = c.ds[i];
            if (!on) { if (d != null) d.remove(); c.ds[i] = null; continue; }
            if (d != null && d.isValid()) continue;
            Location at = c.b.getLocation(); int q = i;
            c.ds[i] = at.getWorld().spawn(at, BlockDisplay.class, x -> {
                x.setBlock(c.data); x.setPersistent(false); x.setViewRange(0.6f);
                x.setTransformation(new Transformation(new Vector3f((q & 1) * 0.5f, (q >> 1 & 1) * 0.5f, (q >> 2 & 1) * 0.5f), new Quaternionf(), new Vector3f(0.5f, 0.5f, 0.5f), new Quaternionf()));
            });
        }
        light(c);
    }
    /** uvnitř stěny by byl kousek černý – světlo bere z nejsvětlejšího souseda */
    private static void light(Cut c) {
        int s = 0, l = 0;
        for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) { Block n = c.b.getRelative(f); s = Math.max(s, n.getLightFromSky()); l = Math.max(l, n.getLightFromBlocks()); }
        Display.Brightness br = new Display.Brightness(l, s);
        for (BlockDisplay d : c.ds) if (d != null) d.setBrightness(br);
    }
    private void remove(Cut c) { cuts.remove(c.b); for (BlockDisplay d : c.ds) if (d != null) d.remove(); }

    // ---------------- uložení v chunku ----------------
    private void save(Chunk ch) {
        StringBuilder sb = new StringBuilder();
        for (Cut c : cuts.values()) if (c.mask != 255 && c.b.getWorld() == ch.getWorld() && c.b.getX() >> 4 == ch.getX() && c.b.getZ() >> 4 == ch.getZ())
            sb.append(c.b.getX()).append(';').append(c.b.getY()).append(';').append(c.b.getZ()).append(';').append(c.mask).append(';').append(c.data.getAsString()).append('\n');
        if (sb.isEmpty()) ch.getPersistentDataContainer().remove(key); else ch.getPersistentDataContainer().set(key, PersistentDataType.STRING, sb.toString());
    }
    private void load(Chunk ch) {
        String s = ch.getPersistentDataContainer().get(key, PersistentDataType.STRING); if (s == null) return;
        for (String r : s.split("\n")) try {
            String[] a = r.split(";", 5); Block b = ch.getWorld().getBlockAt(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
            if (cuts.containsKey(b) || b.getType() != Material.BARRIER && b.getType() != Material.PETRIFIED_OAK_SLAB) continue;
            Cut c = new Cut(b, Bukkit.createBlockData(a[4]), Integer.parseInt(a[3])); cuts.put(b, c); shape(c); draw(c);
        } catch (RuntimeException x) { pl.getLogger().warning("Kousek bloku: " + r + " – " + x.getMessage()); }
    }
    @EventHandler public void loaded(ChunkLoadEvent e) { if (SvSurvival.is(e.getWorld())) Bukkit.getScheduler().runTask(pl, () -> { if (e.getChunk().isLoaded()) load(e.getChunk()); }); }
    @EventHandler public void unloaded(ChunkUnloadEvent e) {
        for (Cut c : new ArrayList<>(cuts.values())) if (c.b.getWorld() == e.getWorld() && c.b.getX() >> 4 == e.getChunk().getX() && c.b.getZ() >> 4 == e.getChunk().getZ()) remove(c);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { digs.remove(e.getPlayer().getUniqueId()); CLICK.remove(e.getPlayer().getUniqueId()); }

    // ---------------- okolní svět ----------------
    @EventHandler(ignoreCancelled = true) public void boom(EntityExplodeEvent e) { e.blockList().removeIf(cuts::containsKey); }
    @EventHandler(ignoreCancelled = true) public void boom(BlockExplodeEvent e) { e.blockList().removeIf(cuts::containsKey); }
    @EventHandler(ignoreCancelled = true) public void push(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (cuts.containsKey(b)) { e.setCancelled(true); return; } }
    @EventHandler(ignoreCancelled = true) public void pull(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (cuts.containsKey(b)) { e.setCancelled(true); return; } }
}
