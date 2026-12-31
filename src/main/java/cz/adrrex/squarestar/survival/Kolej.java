package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.NoteBlock;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.*;

/**
 * Směrovač: kolej zapuštěná v silnici, po které jezdí auta parku sama. Je to nota-blok bez entit: nota = tvar, nástroj = vypnuto / zapnuto / zastávka.
 * Proud dostane z redstonu (páčka, blok redstonu…) nebo z točícího se stroje, který se ho dotýká, a vede ho celá trať.
 */
public final class Kolej implements Listener {
    static final String ID = "dek_kolej"; private static final int NOTE = 18, MAX = 3000;
    private static final String[] HEAD = {"zombie", "skeleton", "creeper", "dragon"};
    /** tvary podle noty 18–24: které strany spojují (0 = sever, 1 = východ, 2 = jih, 3 = západ); poslední je křižovatka */
    static final int[][] ENDS = {{0, 2}, {1, 3}, {0, 1}, {1, 2}, {2, 3}, {3, 0}, {0, 1, 2, 3}};
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final BlockFace[] ALL = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN};
    private final SquareStar pl; private final Set<Block> dirty = new HashSet<>();
    Kolej(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    /** {tvar, zapnuto, zastávka} nebo null, když to kolej není */
    static int[] at(Block b) {
        if (b.getType() != Material.NOTE_BLOCK || !(b.getBlockData() instanceof NoteBlock n) || !n.isPowered()) return null; int t = n.getNote().getId() - NOTE; if (t < 0 || t > 6) return null;
        String s = n.getAsString(); int i = s.indexOf("instrument=") + 11, h = Arrays.asList(HEAD).indexOf(s.substring(i, s.indexOf(',', i))); return h < 0 ? null : new int[]{t, h & 1, h >> 1};
    }
    private static void set(Block b, int shape, int on, int stop) { b.setBlockData(Bukkit.createBlockData("minecraft:note_block[instrument=" + HEAD[on + (shape < 2 ? stop * 2 : 0)] + ",note=" + (NOTE + shape) + ",powered=true]"), false); }
    static boolean has(int shape, int side) { for (int e : ENDS[shape]) if (e == side) return true; return false; }
    /** další kolej na dané straně (i o blok výš nebo níž) */
    static Block next(Block b, int side) { for (int dy : new int[]{0, 1, -1}) { int y = b.getY() + dy; if (!b.getWorld().isChunkLoaded(b.getX() + DX[side] >> 4, b.getZ() + DZ[side] >> 4)) return null; Block n = b.getWorld().getBlockAt(b.getX() + DX[side], y, b.getZ() + DZ[side]); if (at(n) != null) return n; } return null; }

    // ---------------- tvar ----------------
    private static void shape(Block b, Integer look) {
        int[] s = at(b); if (s == null) return; List<Integer> c = new ArrayList<>(); for (int i = 0; i < 4; i++) if (next(b, i) != null) c.add(i); int t = s[0];
        if (c.isEmpty()) { if (look != null) t = look; } else if (c.size() == 1) t = c.get(0) % 2; else if (c.size() > 2) t = 6; else for (int i = 0; i < 6; i++) if (has(i, c.get(0)) && has(i, c.get(1))) t = i;
        if (t != s[0]) set(b, t, s[1], s[2]);
    }
    private void around(Block b) { for (int i = 0; i < 4; i++) for (int dy = -1; dy <= 1; dy++) { Block n = b.getRelative(DX[i], dy, DZ[i]); if (at(n) != null) { shape(n, null); touch(n); } } }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void place(BlockPlaceEvent e) {
        String id = SvItems.id(e.getItemInHand()); Block b = e.getBlockPlaced(); if (("dek_silnice_cara".equals(id) || "dek_silnice_zluta".equals(id)) && e.getPlayer().getFacing().getModX() != 0) {   // čára vede tím směrem, kam se díváš
            Bukkit.getScheduler().runTask(pl, () -> { if (b.getType() == Material.NOTE_BLOCK) b.setBlockData(Bukkit.createBlockData("minecraft:note_block[instrument=" + (id.endsWith("cara") ? "piglin" : "custom_head") + ",note=17,powered=true]"), false); }); return; }
        if (!ID.equals(id)) return; int look = e.getPlayer().getFacing().getModX() != 0 ? 1 : 0;
        Bukkit.getScheduler().runTask(pl, () -> { if (at(b) == null) return; shape(b, look); around(b); touch(b); });
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void brk(BlockBreakEvent e) { Block b = e.getBlock(); if (at(b) != null) Bukkit.getScheduler().runTask(pl, () -> around(b)); }
    /** pravý klik prázdnou rukou na rovnou kolej = zastávka */
    @EventHandler(priority = EventPriority.HIGH) public void stop(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getItem() != null || e.getClickedBlock() == null || e.useInteractedBlock() == Event.Result.DENY) return; Block b = e.getClickedBlock(); int[] s = at(b); if (s == null) return; e.setCancelled(true); Player p = e.getPlayer();
        if (SvSurvival.I.life.denied(p, b.getLocation()) && !SvLife.bypass(p)) return; if (s[0] > 1) { U.bar(p, "&7Zastávka jde udělat jen na rovné koleji"); return; }
        set(b, s[0], s[1], 1 - s[2]); b.getWorld().playSound(b.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_ON, 1, s[2] == 0 ? 1.2f : .8f); U.bar(p, s[2] == 0 ? "&e🚏 Zastávka: auto tu na chvíli zastaví" : "&7Zastávka zrušena");
    }

    // ---------------- proud ----------------
    @EventHandler(priority = EventPriority.MONITOR) public void red(BlockRedstoneEvent e) { for (BlockFace f : ALL) { Block n = e.getBlock().getRelative(f); if (at(n) != null) touch(n); } }
    @EventHandler(priority = EventPriority.LOWEST) public void phys(BlockPhysicsEvent e) { if (e.getBlock().getType() == Material.NOTE_BLOCK && !dirty.contains(e.getBlock()) && at(e.getBlock()) != null) touch(e.getBlock()); }
    private void touch(Block b) { if (dirty.isEmpty()) Bukkit.getScheduler().runTaskLater(pl, () -> { Set<Block> todo = new HashSet<>(dirty); dirty.clear(); while (!todo.isEmpty()) { Block x = todo.iterator().next(); todo.remove(x); todo.removeAll(net(x)); } }, 2); dirty.add(b); }
    private static boolean source(Block b) { for (BlockFace f : ALL) { Block n = b.getRelative(f); if (at(n) != null) continue; if (n.getType() == Material.REDSTONE_BLOCK || Math.abs(SvBlocks.rpm(n)) >= 4) return true; } return b.isBlockPowered() || b.isBlockIndirectlyPowered(); }
    /** projde celou trať, zjistí, jestli má proud, a rozsvítí nebo zhasne ji */
    static Set<Block> net(Block b) {
        Set<Block> all = new LinkedHashSet<>(); if (at(b) == null) return all; Deque<Block> q = new ArrayDeque<>(List.of(b)); all.add(b); boolean on = false;
        while (!q.isEmpty() && all.size() < MAX) { Block c = q.poll(); if (!on && source(c)) on = true; int[] s = at(c); if (s == null) continue; for (int side : ENDS[s[0]]) { Block n = next(c, side); if (n != null && all.add(n)) q.add(n); } }
        boolean was = at(b)[1] == 1; for (Block c : all) { int[] s = at(c); if (s != null && s[1] != (on ? 1 : 0)) set(c, s[0], on ? 1 : 0, s[2]); }
        if (was != on) b.getWorld().playSound(b.getLocation(), on ? Sound.BLOCK_BEACON_ACTIVATE : Sound.BLOCK_BEACON_DEACTIVATE, .5f, 1.6f); return all;
    }
}
