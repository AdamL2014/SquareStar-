package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * Mechanika strojů: otáčky, směr a zátěž. Každý zdroj má svoje otáčky a sílu, ozubená kola otáčky mění (velké na malé = 2x rychleji)
 * a obrací směr. Rychlejší stroj pracuje rychleji, ale víc zatěžuje. Když je zátěž větší než síla, všechno se zastaví.
 */
final class Kin {
    private Kin() { }
    static final double BASE = 32;                                                          // otáčky, na které jsou nastavené spotřeby strojů
    /** spojují se jen podél své osy (natočení bloku) */
    static final Set<String> AXIAL = Set.of("ozub_male", "ozub_velke", "klika", "vodni_kolo", "vetrnik", "vetrak");
    /** pracují s věcmi, ale pohon nepřenáší */
    static final Set<String> PASSIVE = Set.of("depo", "kad", "nasypka");
    static final Map<String, Integer> RPM = Map.of("klika", 32, "vodni_kolo", 8, "vetrnik", 16, "solar", 32, "motor", 32, "boiler", 32, "battery", 32);
    static final int CRANK = 10, WATER = 6, WIND = 14;
    private static final BlockFace[] ALL = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
    static BlockFace axis(BlockFace f) { return f.getModY() != 0 ? BlockFace.UP : f.getModX() != 0 ? BlockFace.EAST : BlockFace.NORTH; }

    /** vede blok pohon ve směru f? */
    static boolean carries(Block b, String id, BlockFace f) {
        if (id == null || PASSIVE.contains(id)) return false; if (AXIAL.contains(id)) { SvBlocks.CB c = SvBlocks.at(b); if (c == null || axis(c.face) != axis(f)) return false; return switch (id) { case "klika", "vetrnik", "vetrak" -> f == c.face.getOppositeFace(); default -> true; }; }
        return id.equals("cable") || id.equals("shaft") || Machines.MACHINE.contains(id);
    }
    static boolean joined(Block b, BlockFace f) { Block n = b.getRelative(f); return n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4) && carries(n, SvItems.blockId(n), f.getOppositeFace()); }
    record Edge(Block to, double k) { }
    /** sousedé v soustrojí a kolikrát rychleji se točí (záporně = opačným směrem) */
    static List<Edge> edges(Block b) {
        List<Edge> l = new ArrayList<>(); String id = SvItems.blockId(b); for (BlockFace f : ALL) if (carries(b, id, f) && joined(b, f)) l.add(new Edge(b.getRelative(f), 1));
        boolean big = "ozub_velke".equals(id); if (!big && !"ozub_male".equals(id)) return l; BlockFace a = axis(SvBlocks.at(b).face); BlockFace[] uv = a == BlockFace.UP ? new BlockFace[]{BlockFace.EAST, BlockFace.SOUTH} : a == BlockFace.EAST ? new BlockFace[]{BlockFace.UP, BlockFace.SOUTH} : new BlockFace[]{BlockFace.UP, BlockFace.EAST};
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { if (i == 0 && j == 0) continue; Block n = b.getRelative(uv[0], i).getRelative(uv[1], j); boolean side = i == 0 || j == 0; if (side && !big && cog(n, "ozub_male", a)) l.add(new Edge(n, -1)); if (!side && cog(n, big ? "ozub_male" : "ozub_velke", a)) l.add(new Edge(n, big ? -2 : -.5)); }
        if (big) for (int s = -1; s <= 1; s += 2) for (BlockFace u : uv) for (int t = -1; t <= 1; t += 2) { Block n = b.getRelative(a, s).getRelative(u, t); if (cog(n, "ozub_velke", u)) l.add(new Edge(n, s * t > 0 ? -1 : 1)); }   // dvě velká kola do pravého úhlu
        return l;
    }
    private static boolean cog(Block n, String id, BlockFace axis) { if (!n.getWorld().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4)) return false; SvBlocks.CB c = SvBlocks.at(n); return c != null && c.id.equals(id) && axis(c.face) == axis(axis); }

    // ---------------- pokládání ----------------
    static BlockFace face(Player p, String id, Block b, Block against) {
        BlockFace f = against.getFace(b); if (f == null || f == BlockFace.SELF) f = BlockFace.UP; SvBlocks.CB c = SvBlocks.at(against), me;
        return switch (id) {
            case "ozub_male", "ozub_velke" -> { if (c != null && c.id.startsWith("ozub_") && axis(c.face) != axis(f)) yield axis(c.face); if (c != null && c.id.startsWith("ozub_") && id.equals("ozub_velke") != c.id.equals("ozub_velke")) yield axis(c.face); yield axis(f); }
            case "klika" -> f; case "vetrak" -> p.getPitch() > 60 ? BlockFace.DOWN : p.getPitch() < -60 ? BlockFace.UP : p.getFacing(); case "vodni_kolo" -> f.getModY() == 0 ? axis(f) : axis(p.getFacing()); case "vetrnik" -> f.getModY() == 0 ? f : p.getFacing().getOppositeFace(); case "nasypka" -> f; default -> p.getFacing().getOppositeFace(); };
    }

    // ---------------- zdroje ----------------
    /** voda kolem kola: 0 = žádná, jinak směr otáčení */
    static int water(Block b, BlockFace face) {
        BlockFace a = axis(face), u = a == BlockFace.EAST ? BlockFace.SOUTH : BlockFace.EAST; int n = 0; double s = 0; for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { Block w = b.getRelative(u, i).getRelative(BlockFace.UP, j); if (w.getType() != Material.WATER) continue; n++; if (w.getBlockData() instanceof org.bukkit.block.data.Levelled v && v.getLevel() >= 8) s += i; }
        return n == 0 ? 0 : (s >= 0 ? 1 : -1) * (a == BlockFace.EAST ? 1 : -1);
    }
    /** větrník potřebuje před sebou volné místo 5x5 a otevřenou oblohu */
    static boolean wind(Block b, BlockFace f) { Block c = b.getRelative(f); if (c.getLightFromSky() < 12 && c.getRelative(BlockFace.UP, 3).getLightFromSky() < 12) return false; BlockFace u = f.getModX() != 0 ? BlockFace.SOUTH : BlockFace.EAST; for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (Math.abs(i) + Math.abs(j) < 4 && c.getRelative(u, i).getRelative(BlockFace.UP, j).getType().isSolid()) return false; return true; }

    // ---------------- věci na stolku, v kádi a na pásu ----------------
    static String key(ItemStack it) { if (it == null || it.getType().isAir()) return null; String s = SvItems.id(it); return s != null ? s : Machines.Lobbyless.tagless(it) ? it.getType().name() : null; }
    static ItemStack make(String key, int n) { return SvItems.DEF.containsKey(key) ? SvItems.item(key, n) : new ItemStack(Material.valueOf(key), n); }
    static ItemDisplay lay(Location l, ItemStack it, float s, float yaw) { return l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag("ss_svb"); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY(yaw).rotateX((float) -Math.PI / 2), new Vector3f(s), new Quaternionf())); }); }
    static void clear(Machines.M m) { for (ItemDisplay d : m.shows) d.remove(); m.shows.clear(); m.seen = null; }
    /** ukáže věc na stolku nebo suroviny v kádi */
    static void show(Machines.M m) {
        if (!m.loaded()) { clear(m); return; } String now = m.type.equals("depo") ? m.item == null ? "" : key(m.item) + "x" + m.item.getAmount() + m.item.hashCode() : m.buf.toString(); if (now.equals(m.seen) && (m.shows.isEmpty() || m.shows.get(0).isValid())) return; clear(m); m.seen = now; Block b = m.block(); if (b == null) return;
        if (m.type.equals("depo")) { if (m.item == null) return; int n = m.item.getAmount() > 32 ? 3 : m.item.getAmount() > 1 ? 2 : 1; for (int i = 0; i < n; i++) m.shows.add(lay(b.getLocation().add(.5 + (i - (n - 1) / 2.0) * .06, .845 + i * .035, .5), m.item, .55f, i * .5f)); return; }
        int i = 0; for (var e : m.buf.entrySet()) { if (i >= 5) break; double a = i * 1.257; int c = Math.min(3, 1 + e.getValue() / 16); for (int k = 0; k < c; k++) m.shows.add(lay(b.getLocation().add(.5 + Math.cos(a + k) * .2, .32 + k * .05 + i * .01, .5 + Math.sin(a + k) * .2), make(e.getKey(), 1), .38f, (float) (a * 2 + k))); i++; }
    }

    // ---------------- větrák ----------------
    private static final Map<String, String[]> WASH = new HashMap<>(); private static final Map<Material, ItemStack> SMELT = new HashMap<>(); private static final Map<UUID, Integer> BLOWN = new HashMap<>();
    static {
        WASH.put("GRAVEL", new String[]{"IRON_NUGGET", "2", "FLINT", "1"}); WASH.put("SAND", new String[]{"CLAY_BALL", "1"}); WASH.put("RED_SAND", new String[]{"GOLD_NUGGET", "2"}); WASH.put("SOUL_SAND", new String[]{"QUARTZ", "2"}); WASH.put("MAGMA_BLOCK", new String[]{"OBSIDIAN", "1"});
        for (Material m : Material.values()) if (!m.isLegacy() && m.name().endsWith("_CONCRETE_POWDER")) WASH.put(m.name(), new String[]{m.name().replace("_POWDER", ""), "1"});
    }
    private static ItemStack smelt(ItemStack in) {
        String id = SvItems.id(in); if (SMELT.isEmpty()) { SMELT.put(Material.AIR, null); var it = Bukkit.recipeIterator(); while (it.hasNext()) if (it.next() instanceof FurnaceRecipe r && r.getInputChoice() instanceof RecipeChoice.MaterialChoice mc) for (Material m : mc.getChoices()) SMELT.putIfAbsent(m, r.getResult()); }
        if (id != null) { if (!id.equals(SvItems.SMELT.get(in.getType()))) return null; } else if (!Machines.Lobbyless.tagless(in) || SvItems.SMELT.containsKey(in.getType())) return null; ItemStack o = SMELT.get(in.getType()); return o == null ? null : o.clone();
    }
    /** co udělá proud vzduchu s věcí: 'O' = ohřeje, 'V' = vypere */
    private static List<ItemStack> done(ItemStack it, char how, int n) {
        if (how == 'O') { ItemStack o = smelt(it); if (o == null) return null; o.setAmount(Math.min(64, o.getAmount() * n)); return List.of(o); } String k = key(it); String[] w = k == null ? null : WASH.get(k); if (w == null) return null; List<ItemStack> l = new ArrayList<>(); for (int i = 0; i < w.length; i += 2) l.add(make(w[i], Math.min(64, Integer.parseInt(w[i + 1]) * n))); return l;
    }
    static void fan(Machines ms, Machines.M m, int t) {
        Block b = m.block(); double v = Math.abs(m.rpm); int range = (int) Math.max(3, Math.min(10, 4 + v / 16)); Vector d = m.face.getDirection(); World w = b.getWorld(); char how = 0; int free = 0; Block q = b;
        for (int i = 1; i <= range; i++) { q = q.getRelative(m.face); Material x = q.getType(); if (how == 0 && (x == Material.LAVA || x == Material.FIRE || x == Material.SOUL_FIRE || x == Material.CAMPFIRE || x == Material.SOUL_CAMPFIRE || x == Material.MAGMA_BLOCK)) how = 'O'; else if (how == 0 && x == Material.WATER) how = 'V'; if (q.getType().isOccluding() && x != Material.MAGMA_BLOCK) break; free = i; }
        if (free == 0) return; Location c = b.getLocation().add(.5, .5, .5); if (t % 4 == 0) for (int i = 0; i < 2; i++) { Location l = c.clone().add(d.clone().multiply(.6 + Math.random() * free)).add((Math.random() - .5) * .6 * (1 - Math.abs(d.getX())), (Math.random() - .5) * .6 * (1 - Math.abs(d.getY())), (Math.random() - .5) * .6 * (1 - Math.abs(d.getZ()))); w.spawnParticle(how == 'O' ? Particle.FLAME : how == 'V' ? Particle.SPLASH : Particle.CLOUD, l, 0, d.getX(), d.getY(), d.getZ(), .12); }
        if (t % 40 == 0) w.playSound(c, Sound.ENTITY_BREEZE_IDLE_AIR, SoundCategory.BLOCKS, .25f, (float) Math.min(1.8, .8 + v / 128)); double push = .035 + v / 2400; int need = (int) Math.max(12, 60 * BASE / Math.max(8, v));
        BoundingBox box = BoundingBox.of(b.getRelative(m.face)).union(BoundingBox.of(b.getRelative(m.face, free))).expand(-.05); for (Entity e : w.getNearbyEntities(box)) { if (e instanceof Display || e instanceof ArmorStand || e instanceof Interaction || e instanceof Player p && (p.getGameMode() == GameMode.SPECTATOR || p.isFlying())) continue; double far = 1 - e.getLocation().distance(c) / (range + 2);
            e.setVelocity(e.getVelocity().add(d.clone().multiply(push * Math.max(.25, far)))); if (how != 0 && e instanceof Item i && i.isValid()) { int k = BLOWN.merge(i.getUniqueId(), 2, Integer::sum); if (k < need) continue; BLOWN.remove(i.getUniqueId()); ItemStack s = i.getItemStack(); int n = Math.min(16, s.getAmount()); List<ItemStack> o = done(s, how, n); if (o == null) continue; Location l = i.getLocation(); if (s.getAmount() > n) { s.setAmount(s.getAmount() - n); i.setItemStack(s); } else i.remove(); for (ItemStack z : o) w.dropItem(l, z).setVelocity(new Vector(0, .08, 0)); w.playSound(l, how == 'O' ? Sound.BLOCK_FIRE_EXTINGUISH : Sound.ENTITY_GENERIC_SPLASH, .3f, 1.5f); } }
        if (how == 0 || t % 20 != 0) return; for (int i = 1; i <= free + 1; i++) { Machines.M z = ms.at(b.getRelative(m.face, i)); if (z == null || !z.type.equals("depo") || z.item == null) continue; z.prog += 20.0 / need; if (z.prog < 1) continue; z.prog = 0; int n = Math.min(16, z.item.getAmount()); List<ItemStack> o = done(z.item, how, n); if (o == null) continue; if (z.item.getAmount() > n) z.item.setAmount(z.item.getAmount() - n); else z.item = null; for (ItemStack s : o) if (z.item == null) z.item = s; else w.dropItem(z.block().getLocation().add(.5, 1.1, .5), s); show(z); }
        if (BLOWN.size() > 500) BLOWN.clear();
    }

    // ---------------- násypka ----------------
    private static Inventory chest(Block b) { return b.getState() instanceof Container c ? c.getInventory() : null; }
    static boolean canTake(Machines ms, Machines.M to, ItemStack it) { return switch (to.type) { case "depo" -> to.item == null || to.item.isSimilar(it) && to.item.getAmount() < to.item.getMaxStackSize(); case "conveyor" -> to.block().getWorld().getNearbyEntities(to.block().getLocation().add(.5, 1.1, .5), .3, .4, .3, e -> e instanceof Item).isEmpty(); default -> Machines.accepts(to, it) != null && to.buf.values().stream().mapToInt(Integer::intValue).sum() < 128; }; }
    static int put(Machines.M to, ItemStack it) {
        if (to.type.equals("depo")) { if (to.item == null) { to.item = it.clone(); show(to); return it.getAmount(); } int n = Math.min(it.getAmount(), to.item.getMaxStackSize() - to.item.getAmount()); to.item.setAmount(to.item.getAmount() + n); show(to); return n; }
        if (to.type.equals("conveyor")) { Item i = to.block().getWorld().dropItem(to.block().getLocation().add(.5, .95, .5), it); i.setVelocity(new Vector(0, 0, 0)); i.setPickupDelay(20); return it.getAmount(); }
        String k = Machines.accepts(to, it); to.buf.merge(k, it.getAmount(), Integer::sum); if (to.type.equals("kad")) show(to); return it.getAmount();
    }
    static void funnel(Machines ms, Machines.M m) {
        Block b = m.block(), back = b.getRelative(m.face.getOppositeFace()); Inventory inv = chest(back); Machines.M src = inv == null ? ms.at(back) : null; if (inv == null && (src == null || !src.type.equals("kad") && !src.type.equals("depo"))) return;
        if (m.job == 1) {                                                                  // sbírá dovnitř
            for (Entity e : b.getWorld().getNearbyEntities(BoundingBox.of(b).expand(.3))) if (e instanceof Item i && i.isValid()) { ItemStack s = i.getItemStack(); int n = push(inv, src, s); if (n >= s.getAmount()) i.remove(); else if (n > 0) { s.setAmount(s.getAmount() - n); i.setItemStack(s); } if (n > 0) b.getWorld().playSound(b.getLocation(), Sound.ENTITY_ITEM_PICKUP, .2f, .7f); }
            for (Block x : new Block[]{b.getRelative(m.face), b.getRelative(BlockFace.DOWN)}) { Machines.M d = ms.at(x); if (d == null || d == src || !d.type.equals("depo") || d.item == null || !d.buf.isEmpty()) continue; int n = push(inv, src, d.item); if (n > 0) { if (n >= d.item.getAmount()) d.item = null; else d.item.setAmount(d.item.getAmount() - n); show(d); } } return; }
        Machines.M to = null; for (Block x : new Block[]{b.getRelative(m.face), b.getRelative(BlockFace.DOWN)}) { Machines.M d = ms.at(x); if (d != null && d != src && !d.type.equals("nasypka")) { to = d; break; } } if (to == null) return;
        if (inv != null) { for (int i = 0; i < inv.getSize(); i++) { ItemStack s = inv.getItem(i); if (s == null || !canTake(ms, to, s)) continue; ItemStack one = s.clone(); one.setAmount(Math.min(8, s.getAmount())); int n = put(to, one); s.setAmount(s.getAmount() - n); inv.setItem(i, s.getAmount() > 0 ? s : null); return; } return; }
        if (src.type.equals("depo")) { if (src.item != null && src.buf.isEmpty() && canTake(ms, to, src.item)) { ItemStack one = src.item.clone(); one.setAmount(Math.min(8, one.getAmount())); int n = put(to, one); if (n >= src.item.getAmount()) src.item = null; else src.item.setAmount(src.item.getAmount() - n); show(src); } return; }
        for (var e : new ArrayList<>(src.buf.entrySet())) { if (Machines.mixUses(e.getKey()) && !e.getKey().equals("slitina")) continue; ItemStack one = make(e.getKey(), Math.min(8, e.getValue())); if (!canTake(ms, to, one)) continue; int n = put(to, one); if (n >= e.getValue()) src.buf.remove(e.getKey()); else src.buf.put(e.getKey(), e.getValue() - n); show(src); return; }
    }
    private static int push(Inventory inv, Machines.M src, ItemStack s) {
        if (inv != null) { int left = 0; for (ItemStack r : inv.addItem(s.clone()).values()) left += r.getAmount(); return s.getAmount() - left; } if (src.type.equals("kad")) { String k = Machines.accepts(src, s); if (k == null) return 0; src.buf.merge(k, s.getAmount(), Integer::sum); show(src); return s.getAmount(); } if (src.item == null || src.item.isSimilar(s) && src.item.getAmount() < src.item.getMaxStackSize()) return put(src, s); return 0;
    }

    // ---------------- brýle inženýra ----------------
    /** síť bloku: {otáčky, síla, zátěž, stav: 0 běží, 1 stojí, 2 přetížené, 3 zaseknuté} */
    static Map<Block, float[]> INFO = new HashMap<>();
    static void goggles() {
        for (Player p : Bukkit.getOnlinePlayers()) { if (!SvBlocks.on(p.getWorld()) || !SvItems.is(p.getInventory().getHelmet(), "bryle") && !SvItems.is(p.getInventory().getItemInMainHand(), "wrench")) continue; Block b = p.getTargetBlockExact(7); String id = b == null ? null : SvItems.blockId(b); if (id == null) continue; float[] i = INFO.get(b); if (i == null) continue;
            String n = SvItems.DEF.get(id)[1]; int g = Math.round(i[1]), z = Math.round(i[2]), bars = g == 0 ? 0 : Math.min(10, Math.round(10f * z / g)); String col = i[3] >= 2 ? "&c" : bars > 7 ? "&6" : "&a";
            U.bar(p, n + " &8| " + (i[3] == 3 ? "&c⛔ Kola se perou: točí se proti sobě" : i[3] == 1 ? "&7stojí, chybí zdroj pohybu" : "&f" + (i[3] == 2 ? "0" : Math.round(Math.abs(i[0]))) + " ot/min " + (i[0] >= 0 ? "↻" : "↺") + " &8| &7zátěž " + col + z + "/" + g + " " + col + "▮".repeat(bars) + "&8" + "▮".repeat(10 - bars) + (i[3] == 2 ? " &cPŘETÍŽENO" : ""))); }
    }
}
