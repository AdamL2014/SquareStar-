package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Animace bloků v survivalu: položený blok „pruží“, rozbitý se zmenší a zmizí, pec nadskočí, když něco dopeče, písek se po dopadu rozplácne. */
final class BlockFx implements Listener {
    private final SquareStar pl; private int tick, used;
    BlockFx(SquareStar pl) { this.pl = pl; if (pl.getConfig().getBoolean("animace.bloky", true)) Bukkit.getPluginManager().registerEvents(this, pl); }

    /** nejvýš 8 animací za tick (kácení celého stromu, výbuchy…) */
    private boolean room() { int n = Bukkit.getCurrentTick(); if (n != tick) { tick = n; used = 0; } return used++ < 8; }
    private static boolean plain(Block b, BlockData d) { Material m = d.getMaterial(); return SvSurvival.is(b.getWorld()) && !m.isAir() && m != Material.BARRIER && !b.isLiquid(); }
    private static Display.Brightness light(Block b) {
        int bl = b.getLightFromBlocks(), sk = b.getLightFromSky();
        for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.DOWN}) { Block n = b.getRelative(f); bl = Math.max(bl, n.getLightFromBlocks()); sk = Math.max(sk, n.getLightFromSky()); }
        return new Display.Brightness(bl, sk);
    }
    private static Transformation tr(float sx, float sy, float sz, float cy, float rot) {
        Quaternionf q = new Quaternionf().rotateY(rot); Vector3f c = q.transform(new Vector3f(-0.5f * sx, -cy * sy, -0.5f * sz)).add(0, cy, 0);
        return new Transformation(c, q, new Vector3f(sx, sy, sz), new Quaternionf());
    }
    private BlockDisplay show(Block b, BlockData d, Transformation t) {
        Display.Brightness l = light(b);
        return b.getWorld().spawn(b.getLocation().add(0.5, 0, 0.5), BlockDisplay.class, x -> { x.setPersistent(false); x.addScoreboardTag("ss_blockfx"); x.setBlock(d); x.setBrightness(l); x.setViewRange(0.5f); x.setTransformation(t); });
    }
    private void to(BlockDisplay d, int delay, int dur, Transformation t) {
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (d.isValid()) { d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(t); } }, delay);
    }
    private void end(BlockDisplay d, int delay) { Bukkit.getScheduler().runTaskLater(pl, d::remove, delay); }

    /** blok se na chvilku nafoukne a vrátí (kreslí se kolem opravdového bloku, takže se nikdo nepropadne) */
    private void bounce(Block b, float side, float up) {
        BlockData d = b.getBlockData(); if (!plain(b, d) || !d.isOccluding() || !room()) return;
        BlockDisplay x = show(b, d, tr(1.002f, 1.002f, 1.002f, 0, 0));
        to(x, 1, 2, tr(1 + side, 1 + up, 1 + side, 0, 0)); to(x, 3, 3, tr(1 + side * 0.25f, 1 + up * 1.2f, 1 + side * 0.25f, 0, 0)); to(x, 6, 2, tr(1.002f, 1.002f, 1.002f, 0, 0)); end(x, 9);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void placed(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced(); Bukkit.getScheduler().runTask(pl, () -> bounce(b, 0.10f, 0.03f));
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void broken(BlockBreakEvent e) {
        Block b = e.getBlock(); BlockData d = b.getBlockData();
        if (!plain(b, d) || b.getState() instanceof org.bukkit.block.TileState || d instanceof org.bukkit.block.data.Bisected || !room()) return;
        float spin = Math.random() < 0.5 ? 0.7f : -0.7f; BlockDisplay x = show(b, d, tr(0.98f, 0.98f, 0.98f, 0.5f, 0));
        to(x, 1, 2, tr(0.72f, 0.72f, 0.72f, 0.55f, spin * 0.35f)); to(x, 3, 3, tr(0.01f, 0.01f, 0.01f, 0.6f, spin)); end(x, 6);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void landed(EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof FallingBlock) || e.getTo().isAir()) return;
        Block b = e.getBlock(); BlockData d = e.getBlockData();
        Bukkit.getScheduler().runTask(pl, () -> { if (b.getType() != d.getMaterial() || !SvSurvival.is(b.getWorld())) return; bounce(b, 0.16f, 0.01f); b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.1, 0.5), 10, 0.45, 0.05, 0.45, d); });
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void smelted(FurnaceSmeltEvent e) {
        bounce(e.getBlock(), 0.07f, 0.09f); if (SvSurvival.is(e.getBlock().getWorld())) e.getBlock().getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, e.getBlock().getLocation().add(0.5, 1.05, 0.5), 2, 0.15, 0, 0.15, 0.012);
    }
    @EventHandler(priority = EventPriority.MONITOR) public void used(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.useInteractedBlock() == org.bukkit.event.Event.Result.DENY || e.getPlayer().isSneaking() || e.getClickedBlock() == null) return;
        switch (e.getClickedBlock().getType()) { case CRAFTING_TABLE, SMITHING_TABLE, CARTOGRAPHY_TABLE, LOOM, BARREL, FURNACE, BLAST_FURNACE, SMOKER, NOTE_BLOCK -> bounce(e.getClickedBlock(), 0.05f, 0.03f); default -> {} }
    }
}
