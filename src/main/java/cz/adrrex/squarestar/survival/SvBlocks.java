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
    private static final NamespacedKey DATA = U.key("sv_blocks"), MIG = U.key("sv_blocks_v2");
    /** tyto bloky jsou plné kostky – zůstávají jako nota-bloky */
    static final Set<String> FULL = new HashSet<>(Set.of("meteorit_ore", "titan_ore", "uran_ore", "medovec_ruda", "drobit_ruda"));
    /** pevné bloky, na kterých může stát náš model (nábytek má i půldesku a postel) */
    static boolean host(Material m) { return m == Material.BARRIER || m == Material.PETRIFIED_OAK_SLAB || Tag.BEDS.isTagged(m); }
    /** díly, které míří tam, kam se dívá hráč; ostatní (stroje) se čelem otočí k hráči */
    private static final Set<String> FORWARD = Set.of("conveyor", "drill", "wheel", "seat", "steer", "cockpit", "propeller", "wing", "rotor", "cannon", "machinegun", "rocket_engine", "nosovka", "valec", "tryska", "ploutev", "burner", "coupler", "cable");

    static final class CB {
        final String id; BlockFace face; float rpm; boolean low; ItemDisplay disp; final List<ItemDisplay> parts = new ArrayList<>(); float spin; int step; boolean run; String mask = ""; List<BlockFace> dirs = List.of(); int col = -1, lit = -1; boolean on;
        CB(String id, BlockFace face) { this.id = id; this.face = face; }
    }
    /** pohyblivý díl stroje: model, střed otáčení (jednotky modelu), druh pohybu (x/y/z = točí se, P = lis, B = poklička, S = rameno) a rychlost v radiánech za vteřinu */
    private record Part(String model, float x, float y, float z, char move, float speed) { }
    private static final Part BACK = new Part("shaft_half", 0, 8, 0, 'H', 0);   // hřídel vzadu na stroji
    /** díly podél osy: pevná část (může chybět), točivá část, zvětšení a posun dopředu */
    private record Ax(String base, String spin, float scale, float move) { }
    private static final Map<String, Ax> AX = Map.of("ozub_male", new Ax(null, "ozub_male", 1, 0), "ozub_velke", new Ax(null, "ozub_velke", 1, 0), "vodni_kolo", new Ax(null, "vodni_kolo", 1, 0), "klika", new Ax("klika_base", "klika_d", 1, 0), "vetrnik", new Ax("vetrnik_base", "vetrnik_d", 1.75f, .72f), "vetrak", new Ax("vetrak_base", "vetrak_d", 1, 0));
    private static final Map<String, List<Part>> PARTS = Map.of(
            "drill", List.of(new Part("drill_top", 0, 8, 0, 'z', 7.5f), BACK),
            "crusher", List.of(new Part("crusher_roll", -3, 14.6f, 0, 'z', 3.4f), new Part("crusher_roll", 3, 14.6f, 0, 'z', -3.4f), BACK),
            "press", List.of(new Part("press_head", 0, 8, 0, 'P', 0), new Part("lis_pist", 0, 8, 0, 'D', 0), BACK), "mixer", List.of(new Part("mixer_whisk", 0, 8, 0, 'y', 5), new Part("metla", 0, 8, 0, 'M', 5), BACK),
            "motor", List.of(new Part("motor_wheel", 0, 6.6f, 0, 'x', 6), new Part("motor_shaft", -3.4f, 16, 0, 'z', 7), BACK),
            "boiler", List.of(new Part("boiler_lid", 0, 8, 0, 'B', 0)), "assembler", List.of(new Part("assembler_arm", 0, 8, 0, 'S', 0), BACK));
    /** pohyblivý díl nábytku: střed otáčení v pixelech, osa (x/y/z, S = vysune se dopředu) a o kolik při otevření (stupně / pixely) */
    private record NP(String model, float x, float y, float z, char axis, float open) { }
    private static final Map<String, List<NP>> NAB = Map.of(
            "nab_skrin", List.of(new NP("nab_d_skrin0", -7, 8, -6.5f, 'y', 105), new NP("nab_d_skrin1", 7, 8, -6.5f, 'y', -105)), "nab_linka", List.of(new NP("nab_d_linka0", -7, 8, -7.5f, 'y', 100), new NP("nab_d_linka1", 7, 8, -7.5f, 'y', -100)), "nab_drez", List.of(new NP("nab_d_linka0", -7, 8, -7.5f, 'y', 0), new NP("nab_d_linka1", 7, 8, -7.5f, 'y', 0)),
            "nab_lednice", List.of(new NP("nab_d_lednice0", -7, 8, -6.5f, 'y', 110), new NP("nab_d_lednice1", -7, 24, -6.5f, 'y', 85)), "nab_nocni_stolek", List.of(new NP("nab_d_suplik0", 0, 3, -6, 'S', 5), new NP("nab_d_suplik1", 0, 7, -6, 'S', 7)), "nab_knihovna", List.of(new NP("nab_d_kniha", 0, 2, 0, 'S', 5)),
            "nab_truhlar", List.of(new NP("nab_d_kladivo", 4, 16, 7, 'x', -38)), "nab_casostroj", List.of(new NP("nab_d_kolo", 0, 29, -4, 'z', 180)), "nab_kvetinac", List.of(new NP("nab_d_listy", 0, 9, 0, 'z', 4)), "nab_zachod", List.of(new NP("nab_d_vicko", 0, 7.5f, 5, 'x', -100)));
    private static final List<NP> DOOR = List.of(new NP("nab_d_dvere0", 0, 8, 0, 'X', -6), new NP("nab_d_dvere1", 0, 8, 0, 'X', 6));   // rozjedou se do stran
    private static List<NP> parts(String id) { return id.equals("nab_dvere_kod") ? DOOR : NAB.get(id); }
    private static Transformation part(CB c, NP p, float k) {
        Quaternionf q = new Quaternionf().rotateY(-yaw(c.face)); Vector3f v = new Vector3f(-p.x / 16, (p.y - 8) / 16, -p.z / 16); if (p.axis == 'S') v.z += p.open * k / 16; else if (p.axis == 'X') v.x -= p.open * k / 16; q.transform(v); float a = (float) Math.toRadians(p.open * k);
        switch (p.axis) { case 'x' -> q.rotateX(a); case 'y' -> q.rotateY(a); case 'z' -> q.rotateZ(a); default -> { } } return new Transformation(v, q, new Vector3f(1, 1, 1), new Quaternionf());
    }
    /** pohne díly nábytku: k = 0 zavřeno, 1 otevřeno (může být i víc nebo míň – kyvadlo, točící se kolo) */
    static void swing(CB c, float k, int dur) { List<NP> l = parts(c.id); if (l != null && c.parts.size() == l.size()) for (int i = 0; i < l.size(); i++) move(c.parts.get(i), part(c, l.get(i), k), dur); }
    /** nábytek, který se hýbe sám: kytka ve větru, lustr na řetězu, kolo stroje času */
    /** tiché zvuky domácnosti; volá se každých 30 ticků */
    private static void ambient(CB c, Block b, int n) {
        Location l = b.getLocation().add(.5, .6, .5);
        switch (c.id) { case "nab_hodiny" -> Zvuk.block(l, "hodiny", .35f, 9); case "nab_akvarium" -> { if (n % 3 == 0) Zvuk.block(l, "akvarium", .35f, 9); } case "nab_casostroj" -> { if (n % 2 == 0) Zvuk.block(l, "casostroj", .4f, 12); }
            case "nab_lednice" -> { if (n % 8 < 4 && n % 2 == 0) Zvuk.block(l, "lednice", .3f, 7); } case "nab_televize" -> { if (c.on && n % 5 == 0) Zvuk.block(l, "televize", .4f, 12); } case "nab_plot" -> { if (c.on && n % 2 == 0) Park.snd(l, "proud", .3f, 7); } case "nab_majak" -> { if (c.on) Park.snd(l, "sirena", .8f, 60); } case "nab_krb" -> { if (c.on) b.getWorld().playSound(l, Sound.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.BLOCKS, .8f, 1); } default -> { } }
    }
    private static final Map<CB, Block> ALIVE = new HashMap<>();
    /** načtený nábytek jednoho druhu */
    static List<Map.Entry<CB, Block>> alive(String id) { List<Map.Entry<CB, Block>> l = new ArrayList<>(); for (var e : ALIVE.entrySet()) if (e.getKey().id.equals(id) && e.getKey().disp != null && e.getKey().disp.isValid()) l.add(Map.entry(e.getKey(), e.getValue())); return l; }
    static void sway() {
        int n = Bukkit.getCurrentTick() / 30; for (var e : new ArrayList<>(ALIVE.entrySet())) { CB c = e.getKey(); Block b = e.getValue(); if (c.disp == null || !c.disp.isValid()) { ALIVE.remove(c); continue; } boolean near = false; for (Player p : b.getWorld().getPlayers()) if (p.getLocation().distanceSquared(b.getLocation()) < 28 * 28) near = true; if (!near) continue; ambient(c, b, n + (b.getX() * 7 + b.getZ() * 3 & 7));
            double w = Math.sin(n * 2.1 + b.getX()) * .7 + Math.sin(n * .9 + b.getZ()) * .5; if (c.id.equals("nab_casostroj")) swing(c, n * .5f % 4000, 30); else if (c.id.equals("nab_kvetinac")) swing(c, (float) w, 30);
            else if (c.id.equals("nab_lustr")) { Quaternionf q = new Quaternionf().rotateY(-yaw(c.face)).rotateZ((float) Math.toRadians(w * 3.4)).rotateX((float) Math.toRadians(Math.cos(n * 1.7 + b.getZ()) * 2.2)); Vector3f top = new Vector3f(0, .5f, 0); move(c.disp, new Transformation(top.sub(q.transform(new Vector3f(0, .5f, 0))), q, new Vector3f(1, 1, 1), new Quaternionf()), 30); } }
    }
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
                for (int k : new ArrayList<>(c.getValue().keySet())) { Block b = w.getBlockAt(cx << 4 | k >> 4 & 15, (k >> 8) - 2048, cz << 4 | k & 15); if (!host(b.getType())) { clear(b); continue; } CB x = at(b); if (x != null && x.id.equals(Nabytek.PART) && at(b.getRelative(x.face)) == null) { clear(b); b.setType(Material.AIR, false); } } } } }, 40, 40);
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
                if (q.length >= 3 && (SvItems.BLOCK.containsKey(q[1]) || q[1].equals(Nabytek.PART))) try { CB x = new CB(q[1], BlockFace.valueOf(q[2])); if (q.length >= 6) { x.col = Integer.parseInt(q[3]); x.on = q[4].equals("1"); x.lit = Integer.parseInt(q[5]); } c.put(Integer.parseInt(q[0]), x); } catch (IllegalArgumentException ignored) {} }
        }
        return c;
    }
    private static void store(Block b) {
        Chunk ch = b.getChunk(); Map<Integer, CB> c = chunk(b.getWorld(), ch.getX(), ch.getZ()); StringBuilder s = new StringBuilder();
        for (var e : c.entrySet()) { if (s.length() > 0) s.append(';'); s.append(e.getKey()).append(',').append(e.getValue().id).append(',').append(e.getValue().face.name()); CB x = e.getValue(); if (x.col >= 0 || x.on || x.lit >= 0) s.append(',').append(x.col).append(',').append(x.on ? 1 : 0).append(',').append(x.lit); }
        if (s.length() == 0) ch.getPersistentDataContainer().remove(DATA); else ch.getPersistentDataContainer().set(DATA, PersistentDataType.STRING, s.toString());
    }
    static CB at(Block b) {
        if (!host(b.getType()) || !on(b.getWorld())) return null;
        return chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).get(pos(b));
    }
    static BlockFace face(Block b) { CB c = at(b); return c == null ? BlockFace.NORTH : c.face; }
    /** natočení při pokládání */
    static BlockFace facing(Player p, String id) { return FORWARD.contains(id) ? p.getFacing() : p.getFacing().getOppositeFace(); }

    static void place(Block b, String id, BlockFace face) {
        clear(b);
        b.setType(Material.BARRIER, false);
        chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).put(pos(b), new CB(id, id.equals("shaft") ? axis(face) : Kin.AXIAL.contains(id) || id.equals("nasypka") ? face : flat(face)));
        store(b); show(b); land(at(b)); around(b); fallback(b, null);
        // jiný plugin / ochrana mohla položení zrušit
        Bukkit.getScheduler().runTask(pl, () -> { if (b.getType() != Material.BARRIER) clear(b); });
    }
    /** nábytek: b = hlavní blok, o = druhý blok (horní půlka skříně, hlava postele) */
    static void furniture(Block b, Block o, String id, BlockFace face, int col, char h) {
        clear(b); if (o != null) clear(o); BlockFace head = face.getOppositeFace();
        if (h == 'P') for (Block x : new Block[]{b, o}) { var d = (org.bukkit.block.data.type.Bed) Material.WHITE_BED.createBlockData(); d.setFacing(head); d.setPart(x == b ? org.bukkit.block.data.type.Bed.Part.FOOT : org.bukkit.block.data.type.Bed.Part.HEAD); x.setBlockData(d, false); }
        else { b.setType(h == 'S' ? Material.PETRIFIED_OAK_SLAB : Material.BARRIER, false); if (o != null) o.setType(Material.BARRIER, false); }
        CB c = new CB(id, face); c.col = col; chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).put(pos(b), c); store(b);
        if (o != null) { chunk(o.getWorld(), o.getX() >> 4, o.getZ() >> 4).put(pos(o), new CB(Nabytek.PART, o.getY() > b.getY() ? BlockFace.DOWN : face)); store(o); }
        show(b); land(c); around(b); fallback(b, null); if (o != null) fallback(o, null);
        Bukkit.getScheduler().runTask(pl, () -> { if (!host(b.getType())) Nabytek.remove(b, null); });
    }
    /** barva nebo zapnuto/vypnuto se změnilo */
    static void changed(Block b) { CB c = at(b); if (c == null) return; store(b); if (c.disp != null) c.disp.setItemStack(furn(b, c)); bump(c); }
    static void bump(CB c) { pose(c, new Vector3f(1.05f, .95f, 1.05f), 2); Bukkit.getScheduler().runTaskLater(pl, () -> pose(c, new Vector3f(1, 1, 1), 3), 3); }
    /** model nábytku: spojené pohovky, nohy stolu, barva látky */
    private static ItemStack furn(Block b, CB c) {
        String m = c.id; var d = io.papermc.paper.datacomponent.item.CustomModelData.customModelData(); if (c.col >= 0) d.addColor(Color.fromRGB(c.col));
        if (m.equals("nab_pohovka")) { boolean r = mate(b, c, right(c.face)), l = mate(b, c, right(c.face).getOppositeFace()); m += r && l ? "_m" : r ? "_l" : l ? "_r" : ""; }
        else if (m.equals("nab_stul")) { boolean n = mate(b, c, BlockFace.NORTH), e = mate(b, c, BlockFace.EAST), s = mate(b, c, BlockFace.SOUTH), w = mate(b, c, BlockFace.WEST); d.addFlags(List.of(n || e, s || e, s || w, n || w)); }
        else if (parts(m) != null) m += "_telo"; else if (c.on) m += "_on";
        ItemStack it = model(m); it.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA, d.build()); return it;
    }
    private static BlockFace right(BlockFace f) { return switch (f) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; }; }
    private static boolean mate(Block b, CB c, BlockFace f) { Block n = b.getRelative(f); CB o = loaded(n); return o != null && o.id.equals(c.id) && o.face == c.face; }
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
        List<ItemDisplay> l = new ArrayList<>(c.parts); if (c.disp != null && !l.contains(c.disp)) l.add(c.disp); if (AX.containsKey(c.id) && AX.get(c.id).scale != 1) l.removeAll(c.parts);   // lopatky větrníku mají svoje měřítko
        if (c.disp != null && c.id.startsWith("nab_postel")) s = new Vector3f(s).mul(1.006f);   // o chlup větší než opravdová postel uvnitř
        for (ItemDisplay d : l) if (d.isValid()) { Transformation t = d.getTransformation(); d.setInterpolationDuration(dur); d.setInterpolationDelay(0); d.setTransformation(new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(s), t.getRightRotation())); }
    }
    /** zapomene blok a jeho model (samotný blok nemění) */
    static void clear(Block b) {
        if (!on(b.getWorld())) return;
        CB c = chunk(b.getWorld(), b.getX() >> 4, b.getZ() >> 4).remove(pos(b)); if (c == null) return;
        hide(c); store(b); Bukkit.getScheduler().runTask(pl, () -> around(b));
    }
    static void turn(Block b) {
        CB c = at(b); if (c == null || c.id.equals(Nabytek.PART)) return;
        if (Kin.AXIAL.contains(c.id) || c.id.equals("nasypka")) { boolean two = c.id.startsWith("ozub_"), flat = c.id.equals("vodni_kolo") || c.id.equals("vetrnik"); BlockFace[] o = two ? new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.UP} : c.id.equals("vodni_kolo") ? new BlockFace[]{BlockFace.NORTH, BlockFace.EAST} : flat ? new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST} : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN}; int i = Arrays.asList(o).indexOf(c.face); c.face = o[(i + 1) % o.length]; store(b); show(b); around(b); return; }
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
        if (c.id.equals(Nabytek.PART)) return;
        if (Nabytek.is(c.id)) { c.disp = spawn(b, furn(b, c), new Vector3f(), new Quaternionf().rotateY(-yaw(c.face))); if (c.id.startsWith("nab_postel")) pose(c, new Vector3f(1, 1, 1), 0); if (parts(c.id) != null) for (NP p : parts(c.id)) { Transformation t = part(c, p, 0); c.parts.add(spawn(b, model(p.model), t.getTranslation(), t.getLeftRotation())); } if (c.id.equals("nab_kvetinac") || c.id.equals("nab_lustr") || c.id.equals("nab_casostroj") || c.id.equals("nab_hodiny") || c.id.equals("nab_akvarium") || c.id.equals("nab_televize") || c.id.equals("nab_krb") || c.id.equals("nab_lednice") || c.id.equals("nab_plot") || c.id.equals("nab_majak") || c.id.equals("nab_nabijecka")) ALIVE.put(c, b); return; }
        if (c.id.equals("cable")) { c.disp = spawn(b, cable(b), new Vector3f(), new Quaternionf().rotateY((float) Math.PI)); return; }
        if (c.id.equals("shaft")) { shaft(b, c); return; }
        Ax ax = AX.get(c.id); if (ax != null) { if (ax.base != null) c.disp = spawn(b, model(ax.base), new Vector3f(), rod(c.face, 0)); Transformation t = spin(b, c, ax); ItemDisplay d = spawn(b, model(ax.spin), t.getTranslation(), t.getLeftRotation()); d.setTransformation(t); if (ax.scale > 1) d.setViewRange(3); c.parts.add(d); if (c.disp == null) c.disp = d; return; }
        if (c.id.equals("nasypka")) { c.disp = spawn(b, model("nasypka"), new Vector3f(), rod(c.face, 0)); return; }
        c.disp = spawn(b, model(look(c)), new Vector3f(), new Quaternionf().rotateY(-yaw(c.face)));
        for (Part p : PARTS.getOrDefault(c.id, List.of())) { Transformation t = pose(c, p); c.parts.add(spawn(b, model(p.model), t.getTranslation(), t.getLeftRotation())); }
    }
    /** otočení kola podle hodin serveru; zuby sousedních kol do sebe zapadají */
    private static Transformation spin(Block b, CB c, Ax ax) {
        boolean odd = (b.getX() + b.getY() + b.getZ() & 1) != 0; float off = c.id.equals("ozub_male") ? odd ? .3927f : 0 : c.id.equals("ozub_velke") ? odd ? 0 : .19635f : 0; if (c.rpm != 0) c.spin = (float) ((Bukkit.getCurrentTick() % 1_728_000) / 1200.0 * c.rpm % 1 * Math.PI * 2);
        return new Transformation(c.face.getDirection().multiply(ax.move).toVector3f(), rod(c.face, c.spin + (Kin.axis(c.face).getDirection().dot(new org.bukkit.util.Vector(1, 1, 1)) < 0 ? -off : off)), new Vector3f(ax.scale), new Quaternionf());
    }
    /** model pevné části; za chodu s živou texturou */
    private static String look(CB c) { return c.id + (PARTS.containsKey(c.id) ? "_base" : "") + (c.run && LIVE.contains(c.id) ? "_on" : ""); }
    /** kde je díl právě teď (ItemDisplay kreslí model otočený o 180°, proto minus u X a Z) */
    private static Transformation pose(CB c, Part p) {
        Quaternionf q = new Quaternionf().rotateY(-yaw(c.face)); Vector3f v = new Vector3f(-p.x / 16, (p.y - 8) / 16, -p.z / 16); float a = c.spin * p.speed;
        switch (p.move) {
            case 'P' -> v.y += (c.run ? new float[]{2.4f, 2.4f, -1.1f, -1.1f}[c.step & 3] : 0) / 16;   // nahoru, počkat, dolů, počkat
            case 'M' -> v.y += (c.low ? c.run ? -12 : -2 : 0) / 16f;   // metla sjede do kádě; bez kádě je schovaná ve skříni
            case 'D' -> v.y += c.low && c.run ? new float[]{0, 0, -15.2f, -15.2f}[c.step & 3] / 16 : 0;   // píst na stolek pod lisem
            case 'B' -> v.y += c.run && (c.step & 1) == 1 ? 0.7f / 16 : 0;
            case 'S' -> { }
            default -> { }
        }
        q.transform(v);
        switch (p.move) { case 'x' -> q.rotateX(a); case 'y', 'M' -> q.rotateY(a); case 'z' -> q.rotateZ(a); case 'H' -> { return new Transformation(new Vector3f(), rod(c.face.getOppositeFace(), c.rpm == 0 ? 0 : (float) ((Bukkit.getCurrentTick() % 1_728_000) / 1200.0 * c.rpm % 1 * Math.PI * 2)), new Vector3f(1, 1, 1), new Quaternionf()); } case 'S' -> q.rotateY(c.run ? new float[]{-0.6f, -0.6f, 0.6f, 0.6f}[c.step & 3] : 0); default -> { } }
        return new Transformation(v, q, new Vector3f((p.move == 'D' || p.move == 'M') && !c.low ? .001f : 1), new Quaternionf());   // bez stolku nebo kádě není píst vidět
    }

    // ---------------- hřídel ----------------
    /** s čím je hřídel spojená; rovná = jedna tyč, zatáčka nebo křižovatka = převodovka s tyčkou do každého směru */
    private static void shaft(Block b, CB c) {
        List<BlockFace> j = new ArrayList<>(); for (BlockFace f : SIDES) if (Kin.joined(b, f)) j.add(f);
        c.mask = j.toString(); Set<BlockFace> ax = new HashSet<>(); for (BlockFace f : j) ax.add(axis(f));
        if (ax.size() < 2) { BlockFace f = ax.isEmpty() ? c.face : ax.iterator().next(); c.dirs = List.of(f); c.parts.add(spawn(b, model("shaft"), new Vector3f(), rod(f, c.spin))); return; }
        c.dirs = j; c.disp = spawn(b, model("shaft_core"), new Vector3f(), new Quaternionf());
        for (BlockFace f : j) c.parts.add(spawn(b, model("shaft_half"), new Vector3f(), rod(f, c.spin)));
    }
    private static Quaternionf rod(BlockFace f, float a) {
        Quaternionf t = switch (f) { case UP -> new Quaternionf().rotateX((float) -Math.PI / 2); case DOWN -> new Quaternionf().rotateX((float) Math.PI / 2); default -> new Quaternionf().rotateY(-yaw(f)); };
        return new Quaternionf().rotateAxis(a, Math.abs(f.getModX()), Math.abs(f.getModY()), Math.abs(f.getModZ())).mul(t);
    }
    /** kabel: ramena jen tam, kde je na co se připojit (sever, jih, západ, východ, nahoru, dolů) */
    private static ItemStack cable(Block b) {
        ItemStack it = model("cable_live"); List<Boolean> f = new ArrayList<>();
        for (BlockFace s : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST, BlockFace.UP, BlockFace.DOWN}) f.add(Kin.joined(b, s));
        it.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA, io.papermc.paper.datacomponent.item.CustomModelData.customModelData().addFlags(f).build());
        return it;
    }
    private static void around(Block b) {
        for (BlockFace s : SIDES) { Block n = b.getRelative(s); if (!n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) continue;
            CB c = at(n); if (c == null) continue;
            if ((c.id.equals("nab_pohovka") || c.id.equals("nab_stul")) && c.disp != null) c.disp.setItemStack(furn(n, c));
            if (c.id.equals("cable") && c.disp != null) c.disp.setItemStack(cable(n));
            if (c.id.equals("shaft")) { List<BlockFace> j = new ArrayList<>(); for (BlockFace f : SIDES) if (Kin.joined(n, f)) j.add(f); if (!j.toString().equals(c.mask) || c.parts.isEmpty()) show(n); } }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void gone(BlockBreakEvent e) { if (Nabytek.broken(e)) return; clear(e.getBlock()); }

    /** hřídele, které mají zrovna pohon (počítá je síť strojů jednou za vteřinu) */
    private static Map<Block, Float> live = new HashMap<>();
    static float rpm(Block b) { return live.getOrDefault(b, 0f); }
    static void power(Map<Block, Float> now) { for (Block b : live.keySet()) if (!now.containsKey(b)) { CB c = loaded(b); if (c != null) { c.run = false; c.rpm = 0; } } live = now; for (var e : now.entrySet()) { CB c = loaded(e.getKey()); if (c != null) c.rpm = e.getValue(); } }
    private static CB loaded(Block b) { return b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4) ? at(b) : null; }
    /** posune všechno, co má pohon: díly strojů, hřídele a živé textury */
    private void animate() {
        Machines ms = SvSurvival.I == null ? null : SvSurvival.I.machines; if (ms == null) return;
        for (Machines.M m : ms.all.values()) {
            if (!m.loaded()) continue; Block b = m.block(); CB c = b == null ? null : at(b); if (c == null) continue;
            boolean run = ms.running(m), was = c.run; c.run = run;
            if (run != was && c.disp != null && LIVE.contains(c.id)) c.disp.setItemStack(model(look(c)));
            List<Part> ps = PARTS.get(c.id); if (ps == null || !run && !was || c.parts.size() != ps.size()) continue;
            c.low = PARTS.get(c.id).get(0).move == 'P' || c.id.equals("mixer") ? ms.low(m) : false; if (c.id.equals("press") && c.low) run = c.run = ms.pressBusy(m);
            c.step++; if (run) c.spin += STEP / 20f * Math.max(.25f, Math.min(1.6f, Math.abs(c.rpm) / 32));
            for (int i = 0; i < ps.size(); i++) move(c.parts.get(i), pose(c, ps.get(i)), (ps.get(i).move == 'P' || ps.get(i).move == 'D') && (c.step & 3) == 2 ? 2 : STEP);
        }
        for (Block b : live.keySet()) {
            CB c = loaded(b); if (c != null && AX.containsKey(c.id) && !c.parts.isEmpty()) { c.run = true; move(c.parts.get(0), spin(b, c, AX.get(c.id)), STEP); continue; } if (c == null || !c.id.equals("shaft") || c.parts.size() != c.dirs.size()) continue;
            c.run = true; c.spin = (float) ((Bukkit.getCurrentTick() % 1_728_000) / 1200.0 * c.rpm % 1 * Math.PI * 2);   // podle hodin serveru, takže se všechny hřídele točí spolu
            for (int i = 0; i < c.parts.size(); i++) move(c.parts.get(i), new Transformation(new Vector3f(), rod(c.dirs.get(i), c.spin), new Vector3f(1, 1, 1), new Quaternionf()), STEP);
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
            Park.repair(b, m.get(k).id); if (!host(b.getType())) { clear(b); continue; }
            CB x = m.get(k); if (x.disp == null || !x.disp.isValid()) show(b);
        }
    }
    /** staré nota-blokové stroje a díly převede na nové 3D bloky (jednou pro každý chunk) */
    private static void migrate(Chunk c) {
        Machines ms = SvSurvival.I == null ? null : SvSurvival.I.machines; if (ms == null) return;
        c.getPersistentDataContainer().set(MIG, PersistentDataType.BYTE, (byte) 1);
        boolean any = false;
        for (var e : SvItems.BLOCK.entrySet()) if (e.getValue() >= 0 && !FULL.contains(e.getKey()) && c.contains(SvItems.note(e.getKey()))) { any = true; break; }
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
        Player p = e.getPlayer(); Block b = e.getBlock(); CB own = at(b), c = own != null && own.id.equals(Nabytek.PART) ? at(b.getRelative(own.face)) : own;
        if (c == null || p.getGameMode() != GameMode.SURVIVAL || Tag.BEDS.isTagged(b.getType())) return;
        if (Park.locked(p, Nabytek.master(b))) { e.setCancelled(true); return; }
        String tool = p.getInventory().getItemInMainHand().getType().name();
        int need = tool.endsWith("_PICKAXE") || tool.endsWith("_AXE") ? tool.startsWith("NETHERITE") || tool.startsWith("DIAMOND") ? 8 : 13 : Nabytek.is(c.id) ? 14 : 26;
        Object[] me = {b}; dig.put(p.getUniqueId(), me); BlockData bd = look(c.id).createBlockData(); int[] t = {0}, miss = {0};
        Bukkit.getScheduler().runTaskTimer(pl, task -> {
            miss[0] = b.equals(p.getTargetBlockExact(7)) ? 0 : miss[0] + 1;   // při lagu dorazí pohled o chvilku později než úder
            if (dig.get(p.getUniqueId()) != me || !p.isOnline() || at(b) != own || miss[0] > 4) { task.cancel(); dig.remove(p.getUniqueId(), me); pulse(c, 1f); return; }
            t[0]++;
            if (t[0] % 4 == 1) { b.getWorld().playSound(b.getLocation().add(0.5, 0.5, 0.5), bd.getSoundGroup().getHitSound(), 0.5f, 0.8f); pulse(c, 0.94f); }
            else if (t[0] % 4 == 3) pulse(c, 1f);
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.6, 0.5), 2, 0.3, 0.3, 0.3, bd);
            if (t[0] < need || miss[0] > 0) return;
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
        if (id.startsWith("nab_")) return id.contains("lednice") || id.contains("umyvadlo") || id.contains("raketa") || id.contains("kapsle") ? Material.QUARTZ_BLOCK : id.contains("krb") ? Material.STONE_BRICKS : id.contains("kreslo") || id.contains("pohovka") ? Material.ORANGE_WOOL : Material.OAK_PLANKS;
        return switch (id) { case "seat" -> Material.RED_WOOL; case "wheel" -> Material.BLACK_CONCRETE; case "cable", "boiler", "burner" -> Material.COPPER_BLOCK; case "motor", "drill", "steer", "cannon", "machinegun" -> Material.SPRUCE_PLANKS;
            case "solar" -> Material.LAPIS_BLOCK; case "cockpit" -> Material.LIGHT_BLUE_STAINED_GLASS; case "wing", "propeller", "rotor" -> Material.STRIPPED_OAK_WOOD; case "launchpad" -> Material.YELLOW_CONCRETE; case "battery" -> Material.LIME_CONCRETE; default -> Material.IRON_BLOCK; };
    }
    private static void fallback(Block b, Player only) {
        Bukkit.getScheduler().runTaskLater(pl, () -> { CB c = at(b); if (c == null) return;
            for (Player p : only == null ? b.getWorld().getPlayers() : List.of(only)) if (p.isOnline() && p.getWorld() == b.getWorld() && Ranks.bedrock(p) && !Tag.BEDS.isTagged(b.getType())) p.sendBlockChange(b.getLocation(), look(c.id).createBlockData()); }, 3);
    }
    @EventHandler public void sent(PlayerChunkLoadEvent e) {
        if (!on(e.getWorld()) || !Ranks.bedrock(e.getPlayer())) return;
        Chunk c = e.getChunk(); for (int k : chunk(e.getWorld(), c.getX(), c.getZ()).keySet()) fallback(c.getBlock(k >> 4 & 15, (k >> 8) - 2048, k & 15), e.getPlayer());
    }
    /** pro foťák v mobilu: naše 3D bloky v okolí a čím je nahradit (key bloku -> materiál) */
    static void around(Player p, Map<Long, Material> out) {
        var m = ALL.get(p.getWorld().getUID()); if (m == null) return; int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
        for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz - 3; z <= cz + 3; z++) { var c = m.get(Chunk.getChunkKey(x, z)); if (c != null) for (var e : c.entrySet()) if (!e.getValue().id.equals(Nabytek.PART)) out.put(Block.getBlockKey(x << 4 | e.getKey() >> 4 & 15, (e.getKey() >> 8) - 2048, z << 4 | e.getKey() & 15), look(e.getValue().id)); }
    }
    static void shutdown() { Nabytek.shutdown(); for (var w : ALL.values()) for (var c : w.values()) for (CB x : c.values()) hide(x); ALL.clear(); }
}
