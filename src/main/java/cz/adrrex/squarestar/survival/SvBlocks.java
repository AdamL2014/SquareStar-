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
        final String id; BlockFace face; ItemDisplay disp; final List<ItemDisplay> parts = new ArrayList<>(); float spin; int step; boolean run; String mask = ""; List<BlockFace> dirs = List.of();
        CB(String id, BlockFace face) { this.id = id; this.face = face; }
    }
    /** pohyblivý díl stroje: model, střed otáčení (jednotky modelu), druh pohybu (x/y/z = točí se, P = lis, B = poklička, S = rameno) a rychlost v radiánech za vteřinu */
    private record Part(String model, float x, float y, float z, char move, float speed) { }
    private static final Map<String, List<Part>> PARTS = Map.of(
            "drill", List.of(new Part("drill_top", 0, 8, 0, 'z', 7.5f)),
            "crusher", List.of(new Part("crusher_roll", -3, 14.6f, 0, 'z', 3.4f), new Part("crusher_roll", 3, 14.6f, 0, 'z', -3.4f)),
            "press", List.of(new Part("press_head", 0, 8, 0, 'P', 0)), "mixer", List.of(new Part("mixer_whisk", 0, 8, 0, 'y', 5)),
            "motor", List.of(new Part("motor_wheel", 0, 6.6f, 0, 'x', 6), new Part("motor_shaft", -3.4f, 16, 0, 'z', 7)),
            "boiler", List.of(new Part("boiler_lid", 0, 8, 0, 'B', 0)), "assembler", List.of(new Part("assembler_arm", 0, 8, 4, 'S', 0)));
    /** stroje, které mají za chodu živou texturu (jedoucí pás, plápolající oheň, blikající kontrolky) */
    private static final Set<String> LIVE = Set.of("conveyor", "motor", "boiler", "mixer", "assembler", "press", "battery", "solar");
    private static final int STEP = 5;   // po kolika tickách se posílá další kus pohybu
    /** světy, kde fungují 3D stroje: survival a pozemky redstone týdne */
    public static boolean on(World w) { return SvSurvival.is(w) || w != null && w.getName().equals("ss_redstone"); }
    private static SquareStar pl;
    private static final Map<UUID, Map<Long, Map<Integer, CB>>> ALL = new HashMap<>();

    public SvBlocks(SquareStar p) {
        pl = p; Bukkit.getPluginManager().registerEvents(this, p);
        Bukkit.getScheduler().runTask(p, () -> { for (World w : Bukkit.getWorlds()) if (on(w)) for (Chunk c : w.getLoadedChunks()) ready(c); });
        Bukkit.getScheduler().runTaskTimer(p, this::animate, 20, STEP);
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
        if (b.getType() != Material.BARRIER || !on(b.getWorld())) return null;
        return chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).get(pos(b));
    }
    static BlockFace face(Block b) { CB c = at(b); return c == null ? BlockFace.NORTH : c.face; }
    /** natočení při pokládání */
    static BlockFace facing(Player p, String id) { return FORWARD.contains(id) ? p.getFacing() : p.getFacing().getOppositeFace(); }

    static void place(Block b, String id, BlockFace face) {
        clear(b);
        b.setType(Material.BARRIER, false);
        chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).put(pos(b), new CB(id, id.equals("shaft") ? axis(face) : flat(face)));
        store(b); show(b); land(at(b)); around(b); fallback(b, null);
        // jiný plugin / ochrana mohla položení zrušit
        Bukkit.getScheduler().runTask(pl, () -> { if (b.getType() != Material.BARRIER) clear(b); });
    }
    private static BlockFace flat(BlockFace f) { return f == BlockFace.SOUTH || f == BlockFace.EAST || f == BlockFace.WEST ? f : BlockFace.NORTH; }
    /** hřídel nemá předek, jen osu */
    private static BlockFace axis(BlockFace f) { return f.getModY() != 0 ? BlockFace.UP : f.getModX() != 0 ? BlockFace.EAST : BlockFace.NORTH; }
    /** položený stroj se zmáčkne, vyskočí a usadí */
    private static void land(CB c) {
        if (c == null) return;
        pose(c, new Vector3f(1.1f, 0.72f, 1.1f), 0);
        Bukkit.getScheduler().runTaskLater(pl, () -> pose(c, new Vector3f(0.95f, 1.1f, 0.95f), 2), 2); Bukkit.getScheduler().runTaskLater(pl, () -> pose(c, new Vector3f(1, 1, 1), 2), 4);
    }
    private static void pose(CB c, Vector3f s, int dur) {
        List<ItemDisplay> l = new ArrayList<>(c.parts); if (c.disp != null) l.add(c.disp);
        for (ItemDisplay d : l) if (d.isValid()) { Transformation t = d.getTransformation(); d.setInterpolationDuration(dur); d.setInterpolationDelay(0); d.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), s, t.getRightRotation())); }
    }
    /** zapomene blok a jeho model (samotný blok nemění) */
    static void clear(Block b) {
        if (!on(b.getWorld())) return;
        CB c = chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).remove(pos(b)); if (c == null) return;
        hide(c); store(b); Bukkit.getScheduler().runTask(pl, () -> around(b));
    }
    static void turn(Block b) {
        CB c = at(b); if (c == null) return;
        if (c.id.equals("shaft")) { c.face = c.face == BlockFace.NORTH ? BlockFace.EAST : c.face == BlockFace.EAST ? BlockFace.UP : BlockFace.NORTH; store(b); show(b); return; }
        c.face = switch (c.face) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; };
        store(b); show(b);
    }

    // ---------------- modely ----------------
    static float yaw(BlockFace f) { return switch (f) { case WEST -> (float) Math.PI / 2; case NORTH -> (float) Math.PI; case EAST -> (float) Math.PI * 1.5f; default -> 0f; }; }
    static ItemStack model(String id) {
        ItemStack it = new ItemStack(Material.STICK); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); it.setItemMeta(m); return it;
    }
    private static void hide(CB c) { if (c.disp != null) c.disp.remove(); for (ItemDisplay d : c.parts) d.remove(); c.disp = null; c.parts.clear(); }
    private static ItemDisplay spawn(Block b, ItemStack it, Vector3f move, Quaternionf q) {
        return b.getWorld().spawn(b.getLocation().add(0.5, 0.5, 0.5), ItemDisplay.class, d -> {
            d.setPersistent(false); d.setItemStack(it); d.setViewRange(1.6f); d.addScoreboardTag("ss_svb");
            d.setTransformation(new Transformation(move, q, new Vector3f(1, 1, 1), new Quaternionf())); });
    }
    private static void show(Block b) {
        CB c = at(b); if (c == null) return;
        hide(c);
        if (c.id.equals("cable")) { c.disp = spawn(b, cable(b), new Vector3f(), new Quaternionf().rotateY((float) Math.PI)); return; }
        if (c.id.equals("shaft")) { shaft(b, c); return; }
        c.disp = spawn(b, model(look(c)), new Vector3f(), new Quaternionf().rotateY(-yaw(c.face)));
        for (Part p : PARTS.getOrDefault(c.id, List.of())) { Transformation t = pose(c, p); c.parts.add(spawn(b, model(p.model), t.getTranslation(), t.getLeftRotation())); }
    }
    /** model pevné části; za chodu s živou texturou */
    private static String look(CB c) { return c.id + (PARTS.containsKey(c.id) ? "_base" : "") + (c.run && LIVE.contains(c.id) ? "_on" : ""); }
    /** kde je díl právě teď (ItemDisplay kreslí model otočený o 180°, proto minus u X a Z) */
    private static Transformation pose(CB c, Part p) {
        Quaternionf q = new Quaternionf().rotateY(-yaw(c.face)); Vector3f v = new Vector3f(-p.x / 16, (p.y - 8) / 16, -p.z / 16); float a = c.spin * p.speed;
        switch (p.move) {
            case 'P' -> v.y += c.run ? new float[]{2.4f, 2.4f, -1.1f, -1.1f}[c.step & 3] / 16 : 0;   // nahoru, počkat, dolů, počkat
            case 'B' -> v.y += c.run && (c.step & 1) == 1 ? 0.7f / 16 : 0;
            case 'S' -> { }
            default -> { }
        }
        q.transform(v);
        switch (p.move) { case 'x' -> q.rotateX(a); case 'y' -> q.rotateY(a); case 'z' -> q.rotateZ(a); case 'S' -> q.rotateY(c.run ? new float[]{-0.6f, -0.6f, 0.6f, 0.6f}[c.step & 3] : 0); default -> { } }
        return new Transformation(v, q, new Vector3f(1, 1, 1), new Quaternionf());
    }

    // ---------------- hřídel ----------------
    /** s čím je hřídel spojená; rovná = jedna tyč, zatáčka nebo křižovatka = převodovka s tyčkou do každého směru */
    private static void shaft(Block b, CB c) {
        List<BlockFace> j = new ArrayList<>(); for (BlockFace f : SIDES) if (joins(b.getRelative(f))) j.add(f);
        c.mask = j.toString(); Set<BlockFace> ax = new HashSet<>(); for (BlockFace f : j) ax.add(axis(f));
        if (ax.size() < 2) { BlockFace f = ax.isEmpty() ? c.face : ax.iterator().next(); c.dirs = List.of(f); c.parts.add(spawn(b, model("shaft"), new Vector3f(), rod(f, c.spin * ROD))); return; }
        c.dirs = j; c.disp = spawn(b, model("shaft_core"), new Vector3f(), new Quaternionf());
        for (BlockFace f : j) c.parts.add(spawn(b, model("shaft_half"), new Vector3f(), rod(f, c.spin * ROD)));
    }
    private static final float ROD = 4;
    private static Quaternionf rod(BlockFace f, float a) {
        Quaternionf t = switch (f) { case UP -> new Quaternionf().rotateX((float) -Math.PI / 2); case DOWN -> new Quaternionf().rotateX((float) Math.PI / 2); default -> new Quaternionf().rotateY(-yaw(f)); };
        return new Quaternionf().rotateAxis(a, Math.abs(f.getModX()), Math.abs(f.getModY()), Math.abs(f.getModZ())).mul(t);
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
        String id = SvItems.blockId(n); return id != null && (id.equals("cable") || id.equals("shaft") || Machines.MACHINE.contains(id));
    }
    private static void around(Block b) {
        for (BlockFace s : SIDES) { Block n = b.getRelative(s); if (!n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue;
            CB c = at(n); if (c == null) continue;
            if (c.id.equals("cable") && c.disp != null) c.disp.setItemStack(cable(n));
            if (c.id.equals("shaft")) { List<BlockFace> j = new ArrayList<>(); for (BlockFace f : SIDES) if (joins(n.getRelative(f))) j.add(f); if (!j.toString().equals(c.mask) || c.parts.isEmpty()) show(n); } }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void gone(BlockBreakEvent e) { clear(e.getBlock()); }

    /** hřídele, které mají zrovna pohon (počítá je síť strojů jednou za vteřinu) */
    private static Set<Block> live = new HashSet<>();
    static void power(Set<Block> now) { for (Block b : live) if (!now.contains(b)) { CB c = loaded(b); if (c != null) c.run = false; } live = now; }
    private static CB loaded(Block b) { return b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4) ? at(b) : null; }
    /** posune všechno, co má pohon: díly strojů, hřídele a živé textury */
    private void animate() {
        Machines ms = SvSurvival.I == null ? null : SvSurvival.I.machines; if (ms == null) return;
        for (Machines.M m : ms.all.values()) {
            if (!m.loaded()) continue; Block b = m.block(); CB c = b == null ? null : at(b); if (c == null) continue;
            boolean run = ms.running(m), was = c.run; c.run = run;
            if (run != was && c.disp != null && LIVE.contains(c.id)) c.disp.setItemStack(model(look(c)));
            List<Part> ps = PARTS.get(c.id); if (ps == null || !run && !was || c.parts.size() != ps.size()) continue;
            c.step++; if (run) c.spin += STEP / 20f;
            for (int i = 0; i < ps.size(); i++) move(c.parts.get(i), pose(c, ps.get(i)), ps.get(i).move == 'P' && (c.step & 3) == 2 ? 2 : STEP);
        }
        for (Block b : live) {
            CB c = loaded(b); if (c == null || !c.id.equals("shaft") || c.parts.size() != c.dirs.size()) continue;
            c.run = true; c.spin = Bukkit.getCurrentTick() % 1_000_000 / 20f;   // podle hodin serveru, takže se všechny hřídele točí spolu
            for (int i = 0; i < c.parts.size(); i++) move(c.parts.get(i), new Transformation(new Vector3f(), rod(c.dirs.get(i), c.spin * ROD), new Vector3f(1, 1, 1), new Quaternionf()), STEP);
        }
    }
    private static void move(ItemDisplay d, Transformation t, int dur) { if (d.isValid()) { d.setInterpolationDuration(dur); d.setInterpolationDelay(0); d.setTransformation(t); } }

    // ---------------- načítání chunků ----------------
    @EventHandler public void load(ChunkLoadEvent e) {
        if (!on(e.getWorld())) return;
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
        pose(c, new Vector3f(s, s, s), 2);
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
        if (!on(e.getWorld()) || !Ranks.bedrock(e.getPlayer())) return;
        Chunk c = e.getChunk(); for (int k : chunk(e.getWorld(), c.getX(), c.getZ()).keySet()) fallback(c.getBlock(k >> 4 & 15, (k >> 8) - 2048, k & 15), e.getPlayer());
    }
    static void shutdown() { for (var w : ALL.values()) for (var c : w.values()) for (CB x : c.values()) hide(x); ALL.clear(); }
}
