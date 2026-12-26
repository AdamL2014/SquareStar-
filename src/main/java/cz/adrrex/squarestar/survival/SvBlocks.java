package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Ranks;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Stroje a díly vozidel jako opravdové 3D bloky.
 * Místo nota-bloku (neprůhledný = díry v okolních blocích a tma) je v místě bariéra a na ní ItemDisplay s modelem.
 * Druh a natočení bloku je uložené přímo v chunku; display se při každém načtení chunku vytvoří znovu.
 */
public final class SvBlocks implements Listener {
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN};
    private static final NamespacedKey DATA = U.key("sv_blocks"), MIG = U.key("sv_blocks_v");
    /** tyto bloky jsou plné kostky – zůstávají jako nota-bloky */
    static final Set<String> FULL = Set.of("meteorit_ore", "titan_ore", "uran_ore", "sail", "hull_plate");
    /** díly, které míří tam, kam se dívá hráč; ostatní (stroje) se čelem otočí k hráči */
    private static final Set<String> FORWARD = Set.of("conveyor", "drill", "wheel", "seat", "steer", "cockpit", "propeller", "wing", "rotor", "cannon", "machinegun", "rocket_engine", "burner", "coupler", "cable");

    static final class CB {
        final String id; BlockFace face; ItemDisplay disp, top; float spin;
        CB(String id, BlockFace face) { this.id = id; this.face = face; }
    }
    private static SquareStar pl;
    private static final Map<UUID, Map<Long, Map<Integer, CB>>> ALL = new HashMap<>();

    public SvBlocks(SquareStar p) {
        pl = p; Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTask(p, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (Chunk c : w.getLoadedChunks()) ready(c); });
        Bukkit.getScheduler().runTaskTimer(p, this::spin, 20, 4);
        // blok zmizel jinak než těžbou (/fill, WorldEdit…) → uklidit i jeho model
        Bukkit.getScheduler().runTaskTimer(p, () -> { for (World w : Bukkit.getWorlds()) { var m = ALL.get(w.getUID()); if (m == null) continue;
            for (var c : new ArrayList<>(m.entrySet())) { int cx = (int) (long) c.getKey(), cz = (int) (c.getKey() >> 32); if (c.getValue().isEmpty() || !w.isChunkLoaded(cx, cz)) continue;
                for (int k : new ArrayList<>(c.getValue().keySet())) { Block b = w.getBlockAt(cx << 4 | k >> 4 & 15, (k >> 8) - 2048, cz << 4 | k & 15); if (b.getType() != Material.BARRIER) clear(b); } } } }, 40, 40);
    }

    // ---------------- data ----------------
    private static int pos(Block b) { return (b.getY() + 2048) << 8 | (b.getX() & 15) << 4 | b.getZ() & 15; }
    private static Map<Integer, CB> chunk(World w, int cx, int cz) {
        Map<Long, Map<Integer, CB>> m = ALL.computeIfAbsent(w.getUID(), k -> new HashMap<>());
        long key = Chunk.getChunkKey(cx, cz); Map<Integer, CB> c = m.get(key);
        if (c == null) {
            c = new HashMap<>(); m.put(key, c);
            String s = w.getChunkAt(cx, cz).getPersistentDataContainer().get(DATA, PersistentDataType.STRING);
            if (s != null) for (String e : s.split(";")) { String[] q = e.split(",");
                if (q.length == 3 && SvItems.BLOCK.containsKey(q[1])) try { c.put(Integer.parseInt(q[0]), new CB(q[1], BlockFace.valueOf(q[2]))); } catch (IllegalArgumentException ignored) {} }
        }
        return c;
    }
    private static void store(Block b) {
        Chunk ch = b.getChunk(); Map<Integer, CB> c = chunk(b.getWorld(), ch.getX(), ch.getZ()); StringBuilder s = new StringBuilder();
        for (var e : c.entrySet()) { if (s.length() > 0) s.append(';'); s.append(e.getKey()).append(',').append(e.getValue().id).append(',').append(e.getValue().face.name()); }
        if (s.length() == 0) ch.getPersistentDataContainer().remove(DATA); else ch.getPersistentDataContainer().set(DATA, PersistentDataType.STRING, s.toString());
    }
    static CB at(Block b) {
        if (b.getType() != Material.BARRIER || !SvSurvival.is(b.getWorld())) return null;
        return chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).get(pos(b));
    }
    static BlockFace face(Block b) { CB c = at(b); return c == null ? BlockFace.NORTH : c.face; }
    /** natočení při pokládání */
    static BlockFace facing(Player p, String id) { return FORWARD.contains(id) ? p.getFacing() : p.getFacing().getOppositeFace(); }

    static void place(Block b, String id, BlockFace face) {
        clear(b);
        b.setType(Material.BARRIER, false);
        chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).put(pos(b), new CB(id, flat(face)));
        store(b); show(b); around(b); fallback(b, null);
        // jiný plugin / ochrana mohla položení zrušit
        Bukkit.getScheduler().runTask(pl, () -> { if (b.getType() != Material.BARRIER) clear(b); });
    }
    private static BlockFace flat(BlockFace f) { return f == BlockFace.SOUTH || f == BlockFace.EAST || f == BlockFace.WEST ? f : BlockFace.NORTH; }
    /** zapomene blok a jeho model (samotný blok nemění) */
    static void clear(Block b) {
        if (!SvSurvival.is(b.getWorld())) return;
        CB c = chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).remove(pos(b)); if (c == null) return;
        hide(c); store(b); Bukkit.getScheduler().runTask(pl, () -> around(b));
    }
    static void turn(Block b) {
        CB c = at(b); if (c == null) return;
        c.face = switch (c.face) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; };
        store(b); show(b);
    }

    // ---------------- modely ----------------
    static float yaw(BlockFace f) { return switch (f) { case WEST -> (float) Math.PI / 2; case NORTH -> (float) Math.PI; case EAST -> (float) Math.PI * 1.5f; default -> 0f; }; }
    static ItemStack model(String id) {
        ItemStack it = new ItemStack(Material.STICK); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); it.setItemMeta(m); return it;
    }
    private static void hide(CB c) { if (c.disp != null) c.disp.remove(); if (c.top != null) c.top.remove(); c.disp = c.top = null; }
    private static ItemDisplay spawn(Block b, ItemStack it, Quaternionf q) {
        return b.getWorld().spawn(b.getLocation().add(0.5, 0.5, 0.5), ItemDisplay.class, d -> {
            d.setPersistent(false); d.setItemStack(it); d.setViewRange(1.6f); d.addScoreboardTag("ss_svb");
            d.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(1, 1, 1), new Quaternionf())); });
    }
    private static void show(Block b) {
        CB c = at(b); if (c == null) return;
        hide(c);
        Quaternionf q = new Quaternionf().rotateY(-yaw(c.face));
        if (c.id.equals("cable")) { c.disp = spawn(b, cable(b), new Quaternionf().rotateY((float) Math.PI)); return; }
        if (c.id.equals("drill")) { c.disp = spawn(b, model("drill_base"), q); c.top = spawn(b, model("drill_top"), new Quaternionf(q)); return; }
        c.disp = spawn(b, model(c.id), q);
    }
    /** kabel: ramena jen tam, kde je na co se připojit (sever, jih, západ, východ, nahoru, dolů) */
    private static ItemStack cable(Block b) {
        ItemStack it = model("cable_live"); List<Boolean> f = new ArrayList<>();
        for (BlockFace s : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST, BlockFace.UP, BlockFace.DOWN}) f.add(joins(b.getRelative(s)));
        it.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA, io.papermc.paper.datacomponent.item.CustomModelData.customModelData().addFlags(f).build());
        return it;
    }
    private static boolean joins(Block n) {
        if (!n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) return false;
        if (n.getType().name().contains("LIGHTNING_ROD")) return true;
        String id = SvItems.blockId(n); return id != null && (id.equals("cable") || Machines.MACHINE.contains(id));
    }
    private static void around(Block b) {
        for (BlockFace s : SIDES) { Block n = b.getRelative(s); if (!n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue;
            CB c = at(n); if (c != null && c.id.equals("cable") && c.disp != null) c.disp.setItemStack(cable(n)); }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void rod(BlockPlaceEvent e) { rods(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void rod(BlockBreakEvent e) { clear(e.getBlock()); rods(e.getBlock()); }
    private void rods(Block b) { if (SvSurvival.is(b.getWorld()) && b.getType().name().contains("LIGHTNING_ROD")) Bukkit.getScheduler().runTask(pl, () -> around(b)); }

    /** vrták s pohonem se točí */
    private void spin() {
        Machines ms = SvSurvival.I == null ? null : SvSurvival.I.machines; if (ms == null) return;
        for (Machines.M m : ms.all.values()) {
            if (!m.type.equals("drill") || !m.powered || !m.loaded()) continue;
            Block b = m.block(); CB c = b == null ? null : at(b); if (c == null || c.top == null) continue;
            c.spin = (c.spin + 1.5f) % ((float) Math.PI * 2);
            c.top.setInterpolationDuration(4); c.top.setInterpolationDelay(0);
            c.top.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(-yaw(c.face)).rotateZ(c.spin), new Vector3f(1, 1, 1), new Quaternionf()));
        }
    }

    // ---------------- načítání chunků ----------------
    @EventHandler public void load(ChunkLoadEvent e) {
        if (!SvSurvival.is(e.getWorld())) return;
        Chunk c = e.getChunk();
        if (e.isNewChunk()) { c.getPersistentDataContainer().set(MIG, PersistentDataType.BYTE, (byte) 1); return; }
        Bukkit.getScheduler().runTask(pl, () -> { if (c.isLoaded()) ready(c); });
    }
    @EventHandler public void unload(ChunkUnloadEvent e) {
        var m = ALL.get(e.getWorld().getUID()); if (m == null) return;
        var c = m.remove(e.getChunk().getChunkKey()); if (c != null) for (CB x : c.values()) hide(x);
    }
    private static void ready(Chunk c) {
        World w = c.getWorld();
        if (!c.getPersistentDataContainer().has(MIG)) migrate(c);
        Map<Integer, CB> m = chunk(w, c.getX(), c.getZ());
        for (int k : new ArrayList<>(m.keySet())) {
            Block b = c.getBlock(k >> 4 & 15, (k >> 8) - 2048, k & 15);
            if (b.getType() != Material.BARRIER) { clear(b); continue; }
            CB x = m.get(k); if (x.disp == null || !x.disp.isValid()) show(b);
        }
    }
    /** staré nota-blokové stroje a díly převede na nové 3D bloky (jednou pro každý chunk) */
    private static void migrate(Chunk c) {
        Machines ms = SvSurvival.I == null ? null : SvSurvival.I.machines; if (ms == null) return;
        c.getPersistentDataContainer().set(MIG, PersistentDataType.BYTE, (byte) 1);
        boolean any = false;
        for (var e : SvItems.BLOCK.entrySet()) if (!FULL.contains(e.getKey()) && c.contains(SvItems.note(e.getKey()))) { any = true; break; }
        if (!any) return;
        World w = c.getWorld(); ChunkSnapshot s = c.getChunkSnapshot(false, false, false); int n = 0;
        for (int y = w.getMinHeight(); y < w.getMaxHeight(); y++) {
            if ((y & 15) == 0 && s.isSectionEmpty((y - w.getMinHeight()) >> 4)) { y += 15; continue; }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                if (s.getBlockType(x, y, z) != Material.NOTE_BLOCK) continue;
                Block b = c.getBlock(x, y, z); String id = SvItems.blockId(b);
                if (id == null || FULL.contains(id)) continue;
                Machines.M m = ms.at(b); place(b, id, m == null ? BlockFace.NORTH : m.face); n++;
            }
        }
        if (n > 0) pl.getLogger().info("3D bloky: převedeno " + n + " starých strojů/dílů v chunku " + c.getX() + "," + c.getZ());
    }

    // ---------------- těžba (bariéru hra sama rozbít neumí) ----------------
    private final Map<UUID, Object[]> dig = new HashMap<>();
    @EventHandler(ignoreCancelled = true) public void start(BlockDamageEvent e) {
        Player p = e.getPlayer(); Block b = e.getBlock(); CB c = at(b);
        if (c == null || p.getGameMode() != GameMode.SURVIVAL) return;
        String tool = p.getInventory().getItemInMainHand().getType().name();
        int need = tool.endsWith("_PICKAXE") || tool.endsWith("_AXE") ? tool.startsWith("NETHERITE") || tool.startsWith("DIAMOND") ? 8 : 13 : 26;
        Object[] me = {b}; dig.put(p.getUniqueId(), me); BlockData bd = look(c.id).createBlockData(); int[] t = {0};
        Bukkit.getScheduler().runTaskTimer(pl, task -> {
            if (dig.get(p.getUniqueId()) != me || !p.isOnline() || at(b) != c || !b.equals(p.getTargetBlockExact(7))) { task.cancel(); dig.remove(p.getUniqueId(), me); pulse(c, 1f); return; }
            t[0]++;
            if (t[0] % 4 == 1) { b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), bd.getSoundGroup().getHitSound(), 0.5f, 0.8f); pulse(c, 0.94f); }
            else if (t[0] % 4 == 3) pulse(c, 1f);
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.6, 0.5), 2, 0.3, 0.3, 0.3, bd);
            if (t[0] < need) return;
            task.cancel(); dig.remove(p.getUniqueId(), me);
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 30, 0.3, 0.3, 0.3, bd);
            b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), bd.getSoundGroup().getBreakSound(), 1f, 0.8f);
            if (!p.breakBlock(b)) pulse(c, 1f);
        }, 1, 1);
    }
    @EventHandler public void stop(BlockDamageAbortEvent e) { dig.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void quit(PlayerQuitEvent e) { dig.remove(e.getPlayer().getUniqueId()); }
    private static void pulse(CB c, float s) {
        for (ItemDisplay d : new ItemDisplay[]{c.disp, c.top}) if (d != null && d.isValid()) { Transformation t = d.getTransformation(); d.setInterpolationDuration(2); d.setInterpolationDelay(0);
            d.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(s, s, s), t.getRightRotation())); }
    }
    /** materiál pro částice, zvuk a pro hráče na Bedrocku (ti ItemDisplay nevidí) */
    private static Material look(String id) {
        return switch (id) { case "seat" -> Material.RED_WOOL; case "wheel" -> Material.BLACK_CONCRETE; case "cable", "boiler", "burner" -> Material.COPPER_BLOCK; case "motor", "drill", "steer", "cannon", "machinegun" -> Material.SPRUCE_PLANKS;
            case "solar" -> Material.LAPIS_BLOCK; case "cockpit" -> Material.LIGHT_BLUE_STAINED_GLASS; case "wing", "propeller", "rotor" -> Material.STRIPPED_OAK_WOOD; case "launchpad" -> Material.YELLOW_CONCRETE; case "battery" -> Material.LIME_CONCRETE; default -> Material.IRON_BLOCK; };
    }
    private static void fallback(Block b, Player only) {
        Bukkit.getScheduler().runTaskLater(pl, () -> { CB c = at(b); if (c == null) return;
            for (Player p : only == null ? b.getWorld().getPlayers() : List.of(only)) if (p.isOnline() && p.getWorld() == b.getWorld() && Ranks.bedrock(p)) p.sendBlockChange(b.getLocation(), look(c.id).createBlockData()); }, 3);
    }
    @EventHandler public void sent(PlayerChunkLoadEvent e) {
        if (!SvSurvival.is(e.getWorld()) || !Ranks.bedrock(e.getPlayer())) return;
        Chunk c = e.getChunk(); for (int k : chunk(e.getWorld(), c.getX(), c.getZ()).keySet()) fallback(c.getBlock(k >> 4 & 15, (k >> 8) - 2048, k & 15), e.getPlayer());
    }
    static void shutdown() { for (var w : ALL.values()) for (var c : w.values()) for (CB x : c.values()) hide(x); ALL.clear(); }
}
