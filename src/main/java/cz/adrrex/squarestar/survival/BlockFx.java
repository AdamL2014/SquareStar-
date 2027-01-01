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

/** Animace bloků: položený blok se zmáčkne a vyskočí (všude, i v minihrách); v survivalu navíc rozbitý se zmenší a zmizí, pec nadskočí, když něco dopeče, písek se po dopadu rozplácne. */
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
    // ---------- pokládání (všechny světy i minihry) ----------
    /** pokládaný blok se zmáčkne, vyskočí a usadí; opravdový blok je zatím u hráčů s Javou schovaný, na serveru stojí pořád */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void placed(BlockPlaceEvent e) {
        if (e.getBlock().getWorld().getName().equals("ss_arenas")) return;   // v rychlých minihrách by bariéra z animace překážela
        Block b = e.getBlockPlaced(); float yaw = e.getPlayer().getLocation().getYaw();
        Bukkit.getScheduler().runTask(pl, () -> pop(b, yaw));
    }
    private static boolean poppable(Block b, BlockData d) {
        Material m = d.getMaterial(); String n = m.name();
        if (m.isAir() || b.isLiquid() || m == Material.PETRIFIED_OAK_SLAB || m == Material.BARRIER || m == Material.LIGHT || m == Material.STRUCTURE_VOID || m.hasGravity() && !b.getRelative(BlockFace.DOWN).isSolid()) return false;
        // tyhle si klient pamatuje i s obsahem (text, vzor, hlava), schovat je nejde
        var st = b.getState(false); if (st instanceof org.bukkit.block.TileState && !(st instanceof org.bukkit.block.Container && !(st instanceof org.bukkit.block.ShulkerBox) || st instanceof org.bukkit.block.EnderChest || n.equals("JUKEBOX") || n.equals("ENCHANTING_TABLE"))) return false;
        // květiny a tráva stojí v Minecraftu náhodně posunuté, model by poskočil do strany
        return !(Tag.FLOWERS.isTagged(m) || n.contains("GRASS") && !n.equals("GRASS_BLOCK") || n.contains("FERN") || n.contains("ROOTS") || n.contains("SPROUTS") || n.contains("BAMBOO") && !m.isOccluding() || n.contains("DRIPSTONE") || n.contains("PROPAGULE") || n.contains("FUNGUS") || n.contains("VINE") || n.contains("SEAGRASS") || n.contains("KELP") || n.contains("FIRE"));
    }
    /** k = kolikátý blok od země (horní půlka dveří), lean = náklon směrem od hráče */
    private static Transformation pose(float side, float up, int k, float yaw, float lean) {
        Quaternionf q = new Quaternionf().rotateAxis(lean, (float) Math.cos(Math.toRadians(yaw)), 0, (float) Math.sin(Math.toRadians(yaw)));
        return new Transformation(q.transform(new Vector3f(-0.5f * side, k * up, -0.5f * side)), q, new Vector3f(side, up, side), new Quaternionf());
    }
    private void pop(Block b, float yaw) {
        BlockData d = b.getBlockData(); if (!poppable(b, d) || !room()) return;
        java.util.List<Block> bl = new java.util.ArrayList<>(java.util.List.of(b));
        if (d instanceof org.bukkit.block.data.Bisected h && !(d instanceof org.bukkit.block.data.type.Stairs) && !(d instanceof org.bukkit.block.data.type.TrapDoor) && h.getHalf() == org.bukkit.block.data.Bisected.Half.BOTTOM && b.getRelative(BlockFace.UP).getType() == d.getMaterial()) bl.add(b.getRelative(BlockFace.UP));
        boolean tall = bl.size() > 1, full = cube(b);
        java.util.List<BlockData> was = bl.stream().map(Block::getBlockData).toList(); java.util.List<BlockDisplay> ds = new java.util.ArrayList<>();
        for (int k = 0; k < bl.size(); k++) { int kk = k; Display.Brightness l = light(bl.get(k)); BlockData bd = was.get(k);
            ds.add(b.getWorld().spawn(b.getLocation().add(0.5, 0, 0.5), BlockDisplay.class, x -> { x.setPersistent(false); x.addScoreboardTag("ss_blockfx"); x.setBlock(bd); x.setBrightness(l); x.setViewRange(0.5f); x.setTransformation(pose(1.002f, 1.002f, kk, yaw, 0)); })); }
        java.util.List<org.bukkit.entity.Player> hid = new java.util.ArrayList<>();
        // o tick později, až model u hráčů stojí, aby blok ani na chvilku nezmizel
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!same(bl, was)) { ds.forEach(BlockDisplay::remove); return; }
            for (org.bukkit.entity.Player p : b.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(b.getLocation()) > 28 * 28 || cz.adrrex.squarestar.Ranks.bedrock(p)) continue;
                // necelé bloky (schody, dveře) se schovají za vzduch – ne tomu, kdo na nich stojí nebo se jich dotýká
                if (!full && !b.isPassable() && p.getBoundingBox().expand(0.6).overlaps(new org.bukkit.util.BoundingBox(b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1.5, b.getZ() + 1))) continue;
                hid.add(p); for (int k = 0; k < bl.size(); k++) p.sendBlockChange(bl.get(k).getLocation(), (full ? Material.BARRIER : was.get(k) instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged() ? Material.WATER : Material.AIR).createBlockData());
            }
        }, 1);
        float lean = tall ? 0.16f : 0.05f;
        for (int k = 0; k < ds.size(); k++) { BlockDisplay x = ds.get(k);
            to(x, 1, 2, pose(tall ? 1.06f : 1.15f, tall ? 0.86f : 0.70f, k, yaw, -lean)); to(x, 3, 2, pose(0.93f, tall ? 1.05f : 1.13f, k, yaw, lean * 0.5f)); to(x, 5, 2, pose(1.002f, 1.002f, k, yaw, 0)); }
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.08, 0.5), 8, 0.42, 0.03, 0.42, 0.02, d);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (var p : hid) if (p.isOnline() && p.getWorld() == b.getWorld()) for (Block c : bl) p.sendBlockChange(c.getLocation(), c.getBlockData()); }, 8);
        Bukkit.getScheduler().runTaskLater(pl, () -> ds.forEach(BlockDisplay::remove), 9);
        // rozbitý dřív, než se usadil
        for (int t = 2; t < 8; t += 2) Bukkit.getScheduler().runTaskLater(pl, () -> { if (!same(bl, was)) ds.forEach(BlockDisplay::remove); }, t);
    }
    /** plná krychle – může ji zastoupit neviditelná bariéra; schody a desky ne, ta by hráče odstrčila */
    private static boolean cube(Block b) { var c = b.getCollisionShape().getBoundingBoxes(); return c.size() == 1 && c.iterator().next().getVolume() > 0.999; }
    /** stejný druh bloku (napojení plotu nebo otevření dveří nevadí) */
    private static boolean same(java.util.List<Block> bl, java.util.List<BlockData> was) { for (int i = 0; i < bl.size(); i++) if (bl.get(i).getType() != was.get(i).getMaterial()) return false; return true; }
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
