package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.*;

/**
 * Stroje ve stylu Create: pohon vyrábí solární panely (ve dne), motor (uhlí) a baterie (zásoba).
 * Pohon se šíří hřídelemi, kabely a sousedními stroji. Drtič a montážní linka běží jen s dostatkem pohonu.
 * Ozubená kola na strojích se točí, když síť má pohon.
 */
public final class Machines implements Listener {
    static final Set<String> MACHINE = Set.of("solar", "motor", "crusher", "assembler", "battery", "launchpad", "press", "mixer", "boiler", "conveyor", "drill", "klika", "vodni_kolo", "vetrnik", "vetrak", "depo", "kad", "nasypka");
    static final Map<String, Integer> NEED = Map.of("crusher", 8, "assembler", 12, "press", 10, "mixer", 8, "conveyor", 2, "drill", 6, "vetrak", 4);
    static final int SOLAR = 4, MOTOR = 16, BOILER = 48, BAT_CAP = 4000;
    static final Map<String, String[]> CRUSH = new HashMap<>();
    static {
        CRUSH.put("meteorit_raw", new String[]{"meteorit_dust", "2"}); CRUSH.put("titan_raw", new String[]{"titan_dust", "2"}); CRUSH.put("uran_raw", new String[]{"uran_dust", "2"});
        CRUSH.put("COBBLESTONE", new String[]{"GRAVEL", "1"}); CRUSH.put("GRAVEL", new String[]{"SAND", "1"}); CRUSH.put("STONE", new String[]{"COBBLESTONE", "1"});
    }
    /** recepty montážní linky: výsledek, počet, suroviny (id nebo MATERIÁL : počet) */
    /** lis: vstup -> výstup */
    static final Map<String, String> PRESS = Map.of("IRON_INGOT", "iron_plate", "COPPER_INGOT", "copper_plate", "titan_ingot", "titan_plate");
    /** recepty mixéru podle obsahu */
    /** mixér: výstup, počet, suroviny */
    static final String[][] MIX = {
            {"steel_ingot", "2", "IRON_INGOT:2", "COAL:2"},
            {"steel_ingot", "2", "IRON_INGOT:2", "CHARCOAL:2"},
            {"slitina", "3", "ANDESITE:2", "IRON_NUGGET:2"},
            {"mosaz", "2", "COPPER_INGOT:2", "GOLD_NUGGET:3"},
    };
    static final String[][] ASM = {
            {"hull", "1", "titan_ingot:6", "IRON_BLOCK:2"},
            {"engine", "1", "titan_ingot:4", "BLAZE_ROD:2", "meteorit_plate:1"},
            {"navigation", "1", "COMPASS:1", "meteorit_plate:2", "REDSTONE:4", "DIAMOND:1"},
            {"rocket", "1", "hull:2", "engine:1", "navigation:1"},
            {"fuel_cell", "2", "COAL:8", "titan_dust:2"},
            {"uran_cell", "2", "uran_ingot:2", "titan_dust:1"},
            {"oxygen_helmet", "1", "titan_ingot:3", "GLASS:2"},
            {"heat_shield", "1", "meteorit_plate:6", "OBSIDIAN:4"},
            {"wrench", "1", "IRON_INGOT:3", "meteorit_plate:1"},
            {"boiler", "1", "steel_ingot:4", "iron_plate:6", "copper_plate:2", "meteorit_plate:2"},
            {"battery", "1", "copper_plate:4", "titan_plate:2", "REDSTONE:4"},
            {"crusher", "1", "iron_plate:6", "steel_ingot:2", "meteorit_plate:2"},
    };

    static final class M {
        final String type, world; final int x, y, z;
        int fuel, energy, gen, need, job = -1, jobT, water; boolean powered, sun; BlockFace face = BlockFace.NORTH;
        final Map<String, Integer> buf = new LinkedHashMap<>();
        double rpm, prog; boolean jam, over; ItemStack item; final List<ItemDisplay> shows = new ArrayList<>(); String seen; boolean old;   // old = z doby, kdy hřídel byl hromosvod
        M(String type, String world, int x, int y, int z) { this.type = type; this.world = world; this.x = x; this.y = y; this.z = z; }
        String key() { return key(world, x, y, z); }
        static String key(String w, int x, int y, int z) { return w + "," + x + "," + y + "," + z; }
        Block block() { World w = Bukkit.getWorld(world); return w == null ? null : w.getBlockAt(x, y, z); }
        boolean loaded() { World w = Bukkit.getWorld(world); return w != null && w.isChunkLoaded(x >> 4, z >> 4); }
    }

    private final SquareStar pl;
    final Map<String, M> all = new HashMap<>();
    private final File file;
    private int tick;

    public Machines(SquareStar pl) {
        this.pl = pl;
        file = pl.dataFile("sv-machines.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String k : y.getKeys(false)) {
            var s = y.getConfigurationSection(k); if (s == null) continue;
            M m = new M(s.getString("type"), s.getString("world"), s.getInt("x"), s.getInt("y"), s.getInt("z"));
            m.fuel = s.getInt("fuel"); m.energy = s.getInt("energy"); m.water = s.getInt("water"); m.old = s.getInt("v") < 2;
            try { m.face = BlockFace.valueOf(s.getString("face", "NORTH")); } catch (IllegalArgumentException ignored) {}
            var b = s.getConfigurationSection("buf"); if (b != null) for (String id : b.getKeys(false)) m.buf.put(id, b.getInt(id));
            m.job = m.type.equals("nasypka") ? s.getInt("job") : -1; m.item = s.getItemStack("item"); all.put(m.key(), m);
        }
        Bukkit.getScheduler().runTaskTimer(pl, this::network, 20, 20);
        Bukkit.getScheduler().runTaskTimer(pl, this::save, 20L * 120, 20L * 120);
        Bukkit.getScheduler().runTaskTimer(pl, this::belts, 10, 2); Bukkit.getScheduler().runTaskTimer(pl, Kin::goggles, 15, 5);
    }
    public void save() {
        YamlConfiguration y = new YamlConfiguration(); int i = 0;
        for (M m : all.values()) { String k = "m" + i++;
            y.set(k + ".type", m.type); y.set(k + ".world", m.world); y.set(k + ".x", m.x); y.set(k + ".y", m.y); y.set(k + ".z", m.z); y.set(k + ".fuel", m.fuel); y.set(k + ".energy", m.energy); y.set(k + ".water", m.water); y.set(k + ".face", m.face.name()); if (!m.old) y.set(k + ".v", 2);
            if (m.item != null) y.set(k + ".item", m.item); if (m.type.equals("nasypka")) y.set(k + ".job", m.job);
            for (var e : m.buf.entrySet()) y.set(k + ".buf." + e.getKey(), e.getValue()); }
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("sv-machines.yml: " + ex.getMessage()); }
    }
    public void shutdown() { save(); for (M m : all.values()) Kin.clear(m); SvBlocks.shutdown(); }
    M at(Block b) { return all.get(M.key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ())); }

    // ---------------- síť pohonu ----------------
    private static boolean rod(Block b) { return b.getType().name().contains("LIGHTNING_ROD") && b.getBlockData() instanceof org.bukkit.block.data.Directional; }
    /** má stroj proč se hýbat? */
    boolean running(M m) {
        return switch (m.type) { case "motor" -> m.fuel > 0; case "boiler" -> m.fuel > 0 && m.water > 0; case "battery" -> m.energy > 0; case "solar" -> m.sun; case "klika" -> m.fuel > 0; case "vodni_kolo", "vetrnik" -> m.sun; default -> m.powered; };
    }
    private void network() {
        tick++;
        Set<String> done = new HashSet<>(); Map<Block, Float> live = new HashMap<>(); Map<Block, float[]> info = new HashMap<>();
        List<M> order = new ArrayList<>(all.values()); order.sort(Comparator.comparing(m -> !m.old));
        for (M start : order) {
            if (done.contains(start.key()) || !start.loaded()) continue;
            Block sb = start.block();
            if (sb == null || !start.type.equals(SvItems.blockId(sb))) { if (sb != null && sb.getChunk().isLoaded()) remove(start); continue; }
            if (Kin.PASSIVE.contains(start.type)) { done.add(start.key()); Kin.show(start); if (start.type.equals("nasypka")) Kin.funnel(this, start); else if (start.type.equals("kad")) scoop(start); continue; }
            // celé soustrojí: kdo je s kým spojený a kolikrát rychleji se točí než první blok
            List<M> net = new ArrayList<>(); Deque<Block> q = new ArrayDeque<>(); Map<Block, Double> rel = new LinkedHashMap<>(); boolean jam = false; q.add(sb); rel.put(sb, 1.0);
            while (!q.isEmpty() && rel.size() < 600) {
                Block b = q.poll(); M m = at(b); double k = rel.get(b); if (m != null) { net.add(m); done.add(m.key()); }
                for (Kin.Edge e : Kin.edges(b)) { Double had = rel.get(e.to()); if (had == null) { rel.put(e.to(), k * e.k()); q.add(e.to()); } else if (Math.abs(had - k * e.k()) > 1e-6) jam = true; }
                if (start.old) for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) { Block n = b.getRelative(f); if (!rel.containsKey(n) && n.getChunk().isLoaded() && rod(n)) { rel.put(n, k); q.add(n); } }
            }
            // staré hromosvody ve stavbě se jednou vymění za naše hřídele
            if (start.old) { for (Block b : rel.keySet()) if (rod(b)) SvItems.place(b, "shaft", ((org.bukkit.block.data.Directional) b.getBlockData()).getFacing()); for (M m : net) m.old = false; }
            int gen = 0; double unit = 0; int sign = 1;
            for (M m : net) { Block b = m.block(); int g = 0, dir = 1;
                switch (m.type) {
                    case "solar" -> { World w = b.getWorld(); long t = w.getTime() % 24000; boolean day = (t < 12300 || t > 23850) || w.getName().equals("ss_moon") || w.getName().equals("ss_station");   // ve vesmíru svítí slunce pořád
                        m.sun = day && b.getRelative(BlockFace.UP).getLightFromSky() >= 14; if (m.sun) g = SOLAR; }
                    case "motor" -> { if (m.fuel > 0) { m.fuel -= 20; g = MOTOR; if (tick % 3 == 0) b.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.getLocation().add(0.5, 1.4, 0.5), 1, 0.1, 0, 0.1, 0.01); } }
                    case "boiler" -> { if (m.fuel > 0 && m.water > 0) { m.fuel -= 20; m.water -= 20; g = BOILER; if (tick % 2 == 0) { b.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.getLocation().add(0.5, 1.1, 0.5), 1, 0.1, 0, 0.1, 0.02); b.getWorld().spawnParticle(Particle.CLOUD, b.getLocation().add(0.5, 1.2, 0.5), 2, 0.15, 0.05, 0.15, 0.01); } } }
                    case "klika" -> { if (m.fuel > 0) { m.fuel -= 20; g = Kin.CRANK; } }
                    case "vodni_kolo" -> { dir = Kin.water(b, m.face); m.sun = dir != 0; if (m.sun) { g = Kin.WATER; if (tick % 2 == 0) b.getWorld().spawnParticle(Particle.SPLASH, b.getLocation().add(0.5, 0.2, 0.5), 8, 0.7, 0.8, 0.7, 0); if (tick % 4 == 0) b.getWorld().playSound(b.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.4f, 0.9f); } }
                    case "vetrnik" -> { m.sun = Kin.wind(b, m.face); if (m.sun) g = Kin.WIND; }
                    case "conveyor" -> { if (m.jobT > 0) m.jobT--; }
                    default -> { }
                }
                gen += g; if (g > 0) { double u = Kin.RPM.get(m.type) / Math.abs(rel.get(b)); if (u > unit) { unit = u; sign = dir * (rel.get(b) < 0 ? -1 : 1); } } }
            List<M> bats = net.stream().filter(m -> m.type.equals("battery")).toList(); if (unit == 0) for (M bt : bats) if (bt.energy > 0) unit = Math.max(unit, Kin.RPM.get("battery") / Math.abs(rel.get(bt.block())));
            double top = 0; for (double k : rel.values()) top = Math.max(top, Math.abs(k)); if (unit * top > 256) unit = 256 / top;
            // zátěž: rychlejší stroj potřebuje víc síly
            double load = 0; for (M m : net) { m.rpm = unit * sign * rel.get(m.block()); Integer n = NEED.get(m.type); if (n != null && busy(m)) load += n * Math.abs(unit == 0 ? Kin.BASE : m.rpm) / Kin.BASE; } int need = (int) Math.ceil(load - 1e-6);
            // baterie: přebytek ukládá, nedostatek doplní
            int extra = gen - need; boolean draw = false;
            if (extra > 0) for (M bt : bats) { int put = Math.min(extra, BAT_CAP - bt.energy); bt.energy += put; extra -= put; if (extra <= 0) break; }
            else if (extra < 0) for (M bt : bats) { int take = Math.min(-extra, bt.energy); bt.energy -= take; extra += take; gen += take; draw = true; if (extra >= 0) break; }
            boolean over = !jam && gen > 0 && gen < need, ok = !jam && gen > 0 && gen >= need; int state = jam ? 3 : over ? 2 : ok ? 0 : 1; float vis = (float) Math.min(1, 96 / Math.max(1, unit * top));   // hodně rychlé kolo by se ve hře zdánlivě točilo obráceně
            for (M m : net) { boolean was = m.over || m.jam; m.gen = gen; m.need = need; m.powered = ok; m.over = over; m.jam = jam; if (!ok) m.rpm = 0;
                if ((over || jam) && tick % 2 == 0) { Block b = m.block(); b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation().add(0.5, 1, 0.5), 4, 0.3, 0.1, 0.3, 0.01); if (!was) b.getWorld().playSound(b.getLocation(), Sound.BLOCK_PISTON_CONTRACT, 0.6f, 0.5f); } }
            for (var e : rel.entrySet()) { float rpm = (float) (unit * sign * e.getValue()); info.put(e.getKey(), new float[]{rpm, gen, need, state}); if (ok) live.put(e.getKey(), rpm * vis); }
            for (M m : net) work(m);
        }
        Kin.INFO = info; SvBlocks.power(live);
    }
    /** pracuje stroj zrovna na něčem? jen tak zatěžuje soustrojí */
    private boolean busy(M m) {
        return switch (m.type) { case "crusher" -> !m.buf.isEmpty(); case "press" -> !m.buf.isEmpty() || pressing(m) != null; case "mixer" -> mixReady(m.buf) >= 0 || basin(m) != null && mixReady(basin(m).buf) >= 0; case "conveyor" -> m.jobT > 0; case "assembler" -> m.job >= 0; case "drill", "vetrak" -> true; default -> false; };
    }
    boolean pressBusy(M m) { return m.powered && busy(m); }
    /** káď pod mixérem (o dva bloky níž) */
    M basin(M m) { M k = all.get(M.key(m.world, m.x, m.y - 2, m.z)); return k != null && k.type.equals("kad") ? k : null; }
    /** co má lis pod sebou: stolek nebo pás o dva bloky níž; vrací M se stolkem nebo Item na pásu */
    private Object pressing(M m) {
        M d = all.get(M.key(m.world, m.x, m.y - 2, m.z)); if (d == null) return null; if (d.type.equals("depo")) return d.item != null && PRESS.containsKey(String.valueOf(Kin.key(d.item))) ? d : null; if (!d.type.equals("conveyor")) return null;
        Block b = d.block(); for (org.bukkit.entity.Entity e : b.getWorld().getNearbyEntities(b.getLocation().add(0.5, 1.05, 0.5), 0.5, 0.5, 0.5)) if (e instanceof org.bukkit.entity.Item i && i.isValid() && PRESS.containsKey(String.valueOf(Kin.key(i.getItemStack())))) return i; return null;
    }
    /** je pod strojem místo, kam má dojet hlava lisu nebo metla? */
    boolean low(M m) { M d = all.get(M.key(m.world, m.x, m.y - 2, m.z)); return d != null && (m.type.equals("mixer") ? d.type.equals("kad") : d.type.equals("depo") || d.type.equals("conveyor")); }
    /** věci hozené do kádě */
    private void scoop(M m) {
        Block b = m.block(); for (org.bukkit.entity.Entity e : b.getWorld().getNearbyEntities(b.getLocation().add(0.5, 1.0, 0.5), 0.5, 0.6, 0.5)) if (e instanceof org.bukkit.entity.Item i && i.isValid()) { String k = accepts(m, i.getItemStack()); if (k == null) continue; m.buf.merge(k, i.getItemStack().getAmount(), Integer::sum); i.remove(); b.getWorld().playSound(b.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.3f, 0.7f); Kin.show(m); }
    }
    /** kolikrát má stroj za tuhle vteřinu něco udělat (podle otáček) */
    private static int turns(M m, double period) { m.prog += Math.abs(m.rpm) / Kin.BASE / period; int n = (int) Math.min(8, m.prog); m.prog -= n; if (m.prog > 1) m.prog = 0; return n; }
    private void work(M m) {
        Block b = m.block();
        if (!m.powered) return;
        if (m.type.equals("drill") && turns(m, 1) > 0) {
            Block t = b.getRelative(m.face);
            if (!t.getType().isAir() && !t.isLiquid() && t.getType().getHardness() >= 0 && t.getType() != Material.BEDROCK && SvItems.blockId(t) == null) {
                b.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0.5, 0.5, 0.5), 16, 0.3, 0.3, 0.3, t.getBlockData());
                b.getWorld().playSound(t.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.5f, 0.7f);
                t.breakNaturally(new ItemStack(Material.IRON_PICKAXE));
            }
        }
        if (m.type.equals("crusher") && !m.buf.isEmpty()) for (int z = turns(m, 2); z > 0 && !m.buf.isEmpty(); z--) {
            var e = m.buf.entrySet().iterator().next(); String in = e.getKey();
            if (e.getValue() <= 1) m.buf.remove(in); else m.buf.put(in, e.getValue() - 1);
            String[] out = CRUSH.get(in); int n = Integer.parseInt(out[1]);
            ItemStack it = SvItems.DEF.containsKey(out[0]) ? SvItems.item(out[0], n) : new ItemStack(Material.valueOf(out[0]), n);
            out(m, it);
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 1, 0.5), 12, 0.25, 0.1, 0.25, Material.STONE.createBlockData());
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.6f, 0.9f);
        }
        if (m.type.equals("press") && m.buf.isEmpty()) { Object o = pressing(m); if (o != null) for (int z = turns(m, 1); z > 0 && o != null; z--, o = pressing(m)) {
            Location l; if (o instanceof M d) { String pl = PRESS.get(Kin.key(d.item)); l = d.block().getLocation().add(0.5, 0.95, 0.5); d.buf.merge(pl, 1, Integer::sum); if (d.item.getAmount() > 1) d.item.setAmount(d.item.getAmount() - 1); else { d.item = SvItems.item(pl, d.buf.remove(pl)); } Kin.show(d); }
            else { org.bukkit.entity.Item i = (org.bukkit.entity.Item) o; ItemStack st = i.getItemStack(); l = i.getLocation(); ItemStack one = SvItems.item(PRESS.get(Kin.key(st)), 1); if (st.getAmount() > 1) { st.setAmount(st.getAmount() - 1); i.setItemStack(st); b.getWorld().dropItem(l, one).setVelocity(new org.bukkit.util.Vector(0, 0.05, 0)); } else i.setItemStack(one); }
            b.getWorld().spawnParticle(Particle.CRIT, l, 10, 0.25, 0.05, 0.25, 0.1); b.getWorld().playSound(l, Sound.BLOCK_ANVIL_LAND, 0.3f, 1.4f); b.getWorld().playSound(l, Sound.BLOCK_PISTON_EXTEND, 0.4f, 0.7f); } }
        if (m.type.equals("press") && !m.buf.isEmpty()) for (int z = turns(m, 1); z > 0 && !m.buf.isEmpty(); z--) {
            var e = m.buf.entrySet().iterator().next(); String in = e.getKey();
            if (e.getValue() <= 1) m.buf.remove(in); else m.buf.put(in, e.getValue() - 1);
            out(m, SvItems.item(PRESS.get(in), 1));
            b.getWorld().spawnParticle(Particle.CRIT, b.getLocation().add(0.5, 1.05, 0.5), 8, 0.25, 0.05, 0.25, 0.1);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.35f, 1.5f);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_PISTON_CONTRACT, 0.5f, 0.8f);
        }
        if (m.type.equals("mixer") && busy(m)) for (int z = turns(m, 3); z > 0; z--) {
            M kd = basin(m); Map<String, Integer> buf = kd != null && mixReady(kd.buf) >= 0 ? kd.buf : m.buf; int r = mixReady(buf);
            if (r >= 0) {
                String[] rc = MIX[r];
                for (int k = 2; k < rc.length; k++) { String[] q = rc[k].split(":"); int left = buf.getOrDefault(q[0], 0) - Integer.parseInt(q[1]); if (left <= 0) buf.remove(q[0]); else buf.put(q[0], left); }
                if (buf != m.buf) { buf.merge(rc[0], Integer.parseInt(rc[1]), Integer::sum); Kin.show(kd); } else out(m, SvItems.item(rc[0], Integer.parseInt(rc[1])));
                b.getWorld().spawnParticle(Particle.BUBBLE_POP, b.getLocation().add(0.5, buf != m.buf ? -1.1 : 1.1, 0.5), 14, 0.25, 0.1, 0.25, 0.02);
                b.getWorld().playSound(b.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.7f, 1.2f);
            }
        }
        if (m.type.equals("assembler") && m.job >= 0) {
            m.jobT -= (int) Math.round(20 * Math.abs(m.rpm) / Kin.BASE);
            b.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, b.getLocation().add(0.5, 1.1, 0.5), 6, 0.3, 0.1, 0.3, 0.05);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.3f, 1.6f);
            if (m.jobT <= 0) {
                String[] r = ASM[m.job]; m.job = -1;
                b.getWorld().dropItem(b.getLocation().add(0.5, 1.2, 0.5), SvItems.item(r[0], Integer.parseInt(r[1])));
                b.getWorld().playSound(b.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.4f);
            }
        }
    }
    /** index receptu mixéru, na který má stroj všechno, nebo -1 */
    private static int mixReady(Map<String, Integer> buf) {
        for (int i = 0; i < MIX.length; i++) { boolean ok = true;
            for (int k = 2; k < MIX[i].length; k++) { String[] q = MIX[i][k].split(":"); if (buf.getOrDefault(q[0], 0) < Integer.parseInt(q[1])) { ok = false; break; } }
            if (ok) return i; }
        return -1;
    }
    static boolean mixUses(String key) { for (String[] r : MIX) for (int k = 2; k < r.length; k++) if (r[k].split(":")[0].equals(key)) return true; return false; }
    /** vstup, který daný stroj přijme (id předmětu nebo název materiálu), nebo null */
    static String accepts(M m, ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return null;
        String in = SvItems.id(it); if (in == null && Lobbyless.tagless(it)) in = it.getType().name();
        if (in == null) return null;
        return switch (m.type) { case "crusher" -> CRUSH.containsKey(in) ? in : null; case "press" -> PRESS.containsKey(in) ? in : null; case "mixer", "kad" -> mixUses(in) ? in : null; default -> null; };
    }
    /** výstup stroje: když vedle stojí dopravník (nemířící do stroje), spadne na něj; jinak na vršek stroje */
    private void out(M m, ItemStack it) {
        Block b = m.block();
        for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            Block n = b.getRelative(f); M c = at(n);
            if (c != null && c.type.equals("depo") && !m.type.equals("depo") && Kin.canTake(this, c, it) && c.item == null) { Kin.put(c, it); return; }
            if (c != null && c.type.equals("conveyor") && c.face != f.getOppositeFace()) {
                b.getWorld().dropItem(n.getLocation().add(0.5, 1.15, 0.5), it).setVelocity(new org.bukkit.util.Vector(0, 0.05, 0)); return; }
        }
        b.getWorld().dropItem(b.getLocation().add(0.5, 1.2, 0.5), it).setVelocity(new org.bukkit.util.Vector(0, 0.15, 0));
    }
    /** dopravníky: tlačí věci na sobě, na konci je předají stroji */
    private int beat;
    private void belts() {
        beat += 2;
        for (M m : new ArrayList<>(all.values())) {
            if (m.type.equals("vetrak") && m.powered && m.loaded() && Math.abs(m.rpm) > 0) { Kin.fan(this, m, beat); continue; }
            if (!m.type.equals("conveyor") || !m.powered || !m.loaded()) continue;
            Block b = m.block(); if (b == null) continue;
            Location c = b.getLocation().add(0.5, 1.1, 0.5);
            org.bukkit.util.Vector dir = m.face.getDirection().multiply(Math.max(0.05, Math.min(0.32, 0.13 * Math.abs(m.rpm) / Kin.BASE)));
            Block front = b.getRelative(m.face); M target = at(front); M lis = all.get(M.key(m.world, m.x, m.y + 2, m.z)); if (lis != null && (!lis.type.equals("press") || !lis.powered)) lis = null;
            for (org.bukkit.entity.Entity en : b.getWorld().getNearbyEntities(c, 0.5, 0.6, 0.5)) {
                if (en instanceof org.bukkit.entity.Item item) {
                    // pod běžícím lisem pás věc podrží, dokud ji celou nezpracuje
                    if (lis != null && PRESS.containsKey(String.valueOf(Kin.key(item.getItemStack()))) && (item.getLocation().getX() - c.getX()) * m.face.getModX() + (item.getLocation().getZ() - c.getZ()) * m.face.getModZ() > -0.05) { item.setVelocity(new org.bukkit.util.Vector(0, 0, 0)); m.jobT = 3; continue; }
                    if (target != null && target.type.equals("depo")) { double d = (item.getLocation().getX() - c.getX()) * m.face.getModX() + (item.getLocation().getZ() - c.getZ()) * m.face.getModZ(); if (d > 0.25) { if (Kin.canTake(this, target, item.getItemStack())) { ItemStack st = item.getItemStack(); int n = Kin.put(target, st); if (n >= st.getAmount()) item.remove(); else { st.setAmount(st.getAmount() - n); item.setItemStack(st); } } else item.setVelocity(new org.bukkit.util.Vector(0, 0, 0)); m.jobT = 3; continue; } }
                    else if (target != null) { String in = accepts(target, item.getItemStack());
                        double d = (item.getLocation().getX() - c.getX()) * m.face.getModX() + (item.getLocation().getZ() - c.getZ()) * m.face.getModZ();
                        if (in != null && d > 0.25) { ItemStack st = item.getItemStack(); target.buf.merge(in, st.getAmount(), Integer::sum); item.remove();
                            b.getWorld().playSound(c, Sound.ENTITY_ITEM_PICKUP, 0.3f, 0.8f); m.jobT = 3; continue; } }
                    item.setVelocity(new org.bukkit.util.Vector(dir.getX(), Math.min(item.getVelocity().getY(), 0.0), dir.getZ()).add(new org.bukkit.util.Vector(0, 0, 0)));
                    m.jobT = 3;
                } else if (en instanceof org.bukkit.entity.LivingEntity le && !(en instanceof org.bukkit.entity.ArmorStand)) {
                    le.setVelocity(le.getVelocity().add(new org.bukkit.util.Vector(dir.getX() * 0.5, 0, dir.getZ() * 0.5))); m.jobT = 3;
                }
            }
        }
    }
    void remove(M m) { all.remove(m.key()); Kin.clear(m); if (m.item != null) { Block b = m.block(); b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.9, 0.5), m.item); m.item = null; } }

    // ---------------- stavění a těžba ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void place(BlockPlaceEvent e) {
        String id = SvItems.id(e.getItemInHand());
        Block b = e.getBlockPlaced();
        if (id != null && SvItems.BLOCK.containsKey(id)) {
            if (Nabytek.is(id)) { Nabytek.place(e, id); return; }
            BlockFace face = SvBlocks.facing(e.getPlayer(), id);
            if (id.equals("shaft")) { BlockFace f = e.getBlockAgainst().getFace(b); if (f != null && f != BlockFace.SELF) face = f; }
            if (Kin.AXIAL.contains(id) || Kin.PASSIVE.contains(id)) face = Kin.face(e.getPlayer(), id, b, e.getBlockAgainst());
            SvItems.place(b, id, face);
            if (MACHINE.contains(id)) { all.put(M.key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ()), new M(id, b.getWorld().getName(), b.getX(), b.getY(), b.getZ()));
                all.get(M.key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ())).face = face; if (id.equals("nasypka")) at(b).job = 0;
                U.bar(e.getPlayer(), "&a✔ " + SvItems.DEF.get(id)[1] + (id.equals("nasypka") ? " &7– klikem přepneš, jestli bere ven, nebo sbírá dovnitř" : Kin.PASSIVE.contains(id) ? "" : " &7– propoj ho hřídelí nebo koly se zdrojem pohybu")); }
        } else if (id != null) { e.setCancelled(true); U.bar(e.getPlayer(), "&7" + SvItems.DEF.get(id)[1] + " &7je díl na výrobu – pokládat nejde");   // jinak by se předmět ztratil
        } else if (b.getType() == Material.NOTE_BLOCK) {
            // obyčejný nota-blok vždy ve výchozím stavu (ostatní stavy patří vesmírným blokům)
            org.bukkit.block.data.type.NoteBlock nb = (org.bukkit.block.data.type.NoteBlock) Material.NOTE_BLOCK.createBlockData();
            b.setBlockData(nb, false);
        }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void brk(BlockBreakEvent e) {
        String id = SvItems.blockId(e.getBlock()); if (id == null) return;
        e.setDropItems(false); if (Nabytek.is(id)) return;   // vrátí Nabytek.broken, až je jisté, že to nikdo nezrušil
        Block b = e.getBlock(); Location l = b.getLocation().add(0.5, 0.5, 0.5);
        if (e.getPlayer().getGameMode() == GameMode.CREATIVE) { M m = at(b); if (m != null) remove(m); return; }
        switch (id) {
            case "dek_jantar_ruda" -> { b.getWorld().dropItemNaturally(l, SvItems.item("jantar", 1 + (Math.random() < .35 ? 1 : 0))); e.setExpToDrop(5); }
            case "medovec_ruda", "drobit_ruda" -> { b.getWorld().dropItemNaturally(l, SvItems.item(id.startsWith("m") ? "medovec" : "drobit", 1 + (Math.random() < .4 ? 1 : 0))); e.setExpToDrop(4); }
            case "meteorit_ore" -> { b.getWorld().dropItemNaturally(l, SvItems.item("meteorit_raw", 1 + (Math.random() < 0.3 ? 1 : 0))); e.setExpToDrop(4); }
            case "titan_ore" -> { b.getWorld().dropItemNaturally(l, SvItems.item("titan_raw", 1)); e.setExpToDrop(3); }
            case "uran_ore" -> { b.getWorld().dropItemNaturally(l, SvItems.item("uran_raw", 1)); e.setExpToDrop(5); }
            default -> {
                M m = at(b);
                if (m != null) { for (var en : m.buf.entrySet()) { String k = en.getKey();
                        b.getWorld().dropItemNaturally(l, SvItems.DEF.containsKey(k) ? SvItems.item(k, en.getValue()) : new ItemStack(Material.valueOf(k), en.getValue())); }
                    remove(m); }
                b.getWorld().dropItemNaturally(l, SvItems.item(id, 1));
            }
        }
    }
    /** nota-bloky se nesmí samy měnit (jinak by se z rudy stal jiný blok) */
    @EventHandler public void physics(BlockPhysicsEvent e) { if (e.getBlock().getType() == Material.NOTE_BLOCK) e.setCancelled(true); }
    @EventHandler public void note(NotePlayEvent e) { if (SvItems.blockId(e.getBlock()) != null) e.setCancelled(true); }
    @EventHandler public void piston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (SvItems.blockId(b) != null) { e.setCancelled(true); return; } }
    @EventHandler public void pistonR(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (SvItems.blockId(b) != null) { e.setCancelled(true); return; } }
    @EventHandler public void boom(EntityExplodeEvent e) { Nabytek.boom(e.blockList()); e.blockList().removeIf(b -> at(b) != null); }
    @EventHandler public void boom2(BlockExplodeEvent e) { Nabytek.boom(e.blockList()); e.blockList().removeIf(b -> at(b) != null); }

    // ---------------- používání strojů ----------------
    @EventHandler public void fresh(org.bukkit.event.player.PlayerJoinEvent e) { SvItems.fresh(e.getPlayer().getInventory()); }
    @EventHandler public void fresh(org.bukkit.event.player.PlayerChangedWorldEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> SvItems.fresh(e.getPlayer().getInventory()), 5); }
    @EventHandler public void fresh(org.bukkit.event.inventory.InventoryOpenEvent e) { SvItems.fresh(e.getInventory()); SvItems.fresh(e.getPlayer().getInventory()); }
    @EventHandler public void fresh(org.bukkit.event.entity.EntityPickupItemEvent e) { ItemStack a = e.getItem().getItemStack(), b = SvItems.fresh(a); if (a != b) e.getItem().setItemStack(b); }
    @EventHandler(priority = EventPriority.HIGHEST) public void use(PlayerInteractEvent e) {
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock(); String id = SvItems.blockId(b);
        if (id == null || e.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) return;   // cizí pozemek
        Player p = e.getPlayer(); ItemStack hand = p.getInventory().getItemInMainHand();
        if (p.isSneaking() && !SvItems.is(hand, "wrench")) return;   // shift = postavit blok vedle
        if (Nabytek.is(id)) { Nabytek.use(e, b); return; }
        M m = at(b);
        // s blokem v ruce se staví dál (kromě stolku a kádě), stroj se neotevírá (kromě suroviny, kterou zrovna bere)
        if (hand.getType().isBlock() && !hand.getType().isAir() && (m == null || accepts(m, hand) == null && !m.type.equals("depo")) && !(m != null && hand.getType() == Material.COAL_BLOCK && (m.type.equals("motor") || m.type.equals("boiler")))) return;
        e.setCancelled(true);
        if (SvItems.is(hand, "wrench")) {
            if (p.isSneaking() && m != null) { SvBlocks.clear(b); b.setType(Material.AIR); brkDrop(b, m, id); return; }
            if (m == null || m.type.equals("conveyor") || m.type.equals("drill") || Kin.AXIAL.contains(m.type) || m.type.equals("nasypka")) {
                if (SvSurvival.I.life != null && SvSurvival.I.life.denied(p, b.getLocation())) return;
                SvBlocks.turn(b); if (m != null) m.face = SvBlocks.face(b);
                p.playSound(b.getLocation(), Sound.ITEM_SPYGLASS_USE, 1f, 0.8f); U.bar(p, "&e🔧 " + SvItems.DEF.get(id)[1] + " &7otočeno"); return; }
            if (m != null) U.msg(p, "&e🔧 " + SvItems.DEF.get(id)[1] + "&7: pohon &f" + m.gen + " &7/ potřeba &f" + m.need + (m.powered ? " &a✔ běží" : " &c✘ málo pohonu")
                    + (m.type.equals("battery") ? " &7| baterie &a" + m.energy * 100 / BAT_CAP + "%" : "") + (m.type.equals("motor") || m.type.equals("boiler") ? " &7| palivo &6" + m.fuel / 20 + " s" : "") + (m.type.equals("boiler") ? " &7| voda &b" + m.water / 20 + " s" : ""));
            return;
        }
        if (m == null) return;
        switch (m.type) {
            case "klika" -> { m.fuel = Math.min(80, m.fuel + 30); p.swingMainHand(); p.setExhaustion(p.getExhaustion() + 0.15f); b.getWorld().playSound(b.getLocation(), Sound.BLOCK_WOODEN_BUTTON_CLICK_ON, 0.5f, 0.6f); U.bar(p, "&eToč, toč! &7Drž pravé tlačítko"); }
            case "vodni_kolo" -> U.bar(p, m.sun ? "&b💧 Voda kolo roztáčí" : "&7Kolo potřebuje vodu, která teče vedle něj nebo přes něj");
            case "vetrnik" -> U.bar(p, m.sun ? "&f🌬 Fouká, větrník se točí" : "&7Větrník potřebuje oblohu a volné místo 5×5 před sebou");
            case "vetrak" -> U.bar(p, "&fVětrák &7fouká dopředu. &6Láva &7před ním = peče věci, &bvoda &7= pere je");
            case "nasypka" -> { if (SvSurvival.I.life != null && SvSurvival.I.life.denied(p, b.getLocation())) return; m.job = m.job == 1 ? 0 : 1; b.getWorld().playSound(b.getLocation(), Sound.BLOCK_COPPER_TRAPDOOR_OPEN, 0.7f, 1.2f); U.bar(p, m.job == 1 ? "&aNásypka teď sbírá věci dovnitř" : "&6Násypka teď vydává věci ven"); }
            case "depo" -> { if (hand.getType().isAir()) { if (m.item != null) { for (ItemStack x : p.getInventory().addItem(m.item).values()) p.getWorld().dropItem(p.getLocation(), x); m.item = null; for (var en : m.buf.entrySet()) for (ItemStack x : p.getInventory().addItem(Kin.make(en.getKey(), en.getValue())).values()) p.getWorld().dropItem(p.getLocation(), x); m.buf.clear(); Kin.show(m); p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1); } }
                else if (Kin.canTake(this, m, hand)) { int n = Kin.put(m, hand); hand.setAmount(hand.getAmount() - n); p.playSound(p, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 0.7f, 1); } }
            case "kad" -> { String in = accepts(m, hand); if (in != null) { m.buf.merge(in, hand.getAmount(), Integer::sum); p.getInventory().setItemInMainHand(null); p.playSound(p, Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 0.7f, 0.8f); Kin.show(m); }
                else if (hand.getType().isAir() && !m.buf.isEmpty()) { String k = null; for (String x : m.buf.keySet()) if (!mixUses(x)) k = x; if (k == null) k = m.buf.keySet().iterator().next(); int n = Math.min(64, m.buf.get(k)); if (n >= m.buf.get(k)) m.buf.remove(k); else m.buf.put(k, m.buf.get(k) - n); for (ItemStack x : p.getInventory().addItem(Kin.make(k, n)).values()) p.getWorld().dropItem(p.getLocation(), x); p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1); Kin.show(m); }
                else U.bar(p, "&7Káď: vhoď suroviny a o dva bloky výš dej &fmixér"); }
            case "motor" -> {
                int burn = hand.getType() == Material.COAL || hand.getType() == Material.CHARCOAL ? 20 * 40 : hand.getType() == Material.COAL_BLOCK ? 20 * 400 : hand.getType() == Material.BLAZE_ROD ? 20 * 60 : 0;
                if (burn == 0 || !Lobbyless.tagless(hand)) { U.bar(p, "&6⚙ Motor: &7přilož uhlí, dřevěné uhlí, blok uhlí nebo blaze rod &8(palivo " + m.fuel / 20 + " s)"); return; }
                hand.setAmount(hand.getAmount() - 1); m.fuel = Math.min(m.fuel + burn, 20 * 3600);
                U.bar(p, "&6⚙ Motor: palivo &f" + m.fuel / 20 + " s"); p.playSound(b.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.2f);
            }
            case "crusher", "press", "mixer" -> {
                String in = accepts(m, hand); String nm = SvItems.DEF.get(m.type)[1];
                if (in == null) { U.bar(p, nm + "&7: " + switch (m.type) { case "crusher" -> "vlož surový meteorit, titan, uran nebo kámen"; case "press" -> "vlož železný, měděný nebo titanový ingot"; default -> "ocel, andezitová slitina nebo mosaz (nejlíp do kádě o 2 bloky níž)"; }
                        + " &8(ve frontě: " + m.buf.values().stream().mapToInt(Integer::intValue).sum() + ")"); return; }
                m.buf.merge(in, hand.getAmount(), Integer::sum); p.getInventory().setItemInMainHand(null);
                U.bar(p, nm + " &7pracuje… " + (m.powered ? "&a(pohon OK)" : "&c(chybí pohon – připoj solární panel, motor nebo kotel)"));
            }
            case "boiler" -> {
                if (hand.getType() == Material.WATER_BUCKET) { m.water = Math.min(m.water + 20 * 600, 20 * 3600); p.getInventory().setItemInMainHand(new ItemStack(Material.BUCKET)); p.playSound(b.getLocation(), Sound.ITEM_BUCKET_EMPTY, 1, 1);
                    U.bar(p, "&6♨ Kotel: voda &b" + m.water / 20 + " s &7| palivo &6" + m.fuel / 20 + " s"); return; }
                int burn = hand.getType() == Material.COAL || hand.getType() == Material.CHARCOAL ? 20 * 60 : hand.getType() == Material.COAL_BLOCK ? 20 * 600 : hand.getType() == Material.BLAZE_ROD ? 20 * 90 : 0;
                if (burn == 0 || !Lobbyless.tagless(hand)) { U.bar(p, "&6♨ Kotel: &7kbelík vody + uhlí/blaze rod &8(palivo " + m.fuel / 20 + " s, voda " + m.water / 20 + " s)"); return; }
                hand.setAmount(hand.getAmount() - 1); m.fuel = Math.min(m.fuel + burn, 20 * 3600);
                U.bar(p, "&6♨ Kotel: palivo &f" + m.fuel / 20 + " s &7| voda &b" + m.water / 20 + " s"); p.playSound(b.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.0f);
            }
            case "conveyor" -> U.bar(p, "&e➜ Dopravník &7veze věci ve směru šipky &8(otočíš ho klíčem)");
            case "assembler" -> openAsm(p, m);
            case "battery" -> U.bar(p, "&a🔋 Baterie: &f" + m.energy * 100 / BAT_CAP + "% &7nabito");
            case "solar" -> U.bar(p, "&e☀ Solární panel: " + (m.gen > 0 ? "&avyrábí pohon" : "&7nesvítí na něj slunce"));
            case "launchpad" -> { if (SvSurvival.is(b.getWorld())) SvSurvival.I.rocket.pad(p, b); else U.bar(p, "&7🚀 Letět raketou jde jen ze survivalu"); }
            default -> {}
        }
    }
    private void brkDrop(Block b, M m, String id) {
        Location l = b.getLocation().add(0.5, 0.5, 0.5);
        for (var en : m.buf.entrySet()) { String k = en.getKey(); b.getWorld().dropItemNaturally(l, SvItems.DEF.containsKey(k) ? SvItems.item(k, en.getValue()) : new ItemStack(Material.valueOf(k), en.getValue())); }
        remove(m); b.getWorld().dropItemNaturally(l, SvItems.item(id, 1));
    }

    // ---------------- montážní linka ----------------
    static final class Asm implements InventoryHolder { Inventory inv; M m; @Override public @NotNull Inventory getInventory() { return inv; } }
    private void openAsm(Player p, M m) {
        Asm h = new Asm(); h.m = m; Inventory inv = Bukkit.createInventory(h, 27, U.c("&8🔩 Montážní linka " + (m.powered || m.gen > 0 ? "&a⚡" : "&c✘ bez pohonu"))); h.inv = inv;
        for (int i = 0; i < ASM.length; i++) {
            String[] r = ASM[i]; List<String> lore = new ArrayList<>(); lore.add("&7Potřebuješ:");
            for (int k = 2; k < r.length; k++) { String[] q = r[k].split(":"); boolean has = count(p, q[0]) >= Integer.parseInt(q[1]);
                lore.add((has ? "&a✔ " : "&c✘ ") + q[1] + "× " + (SvItems.DEF.containsKey(q[0]) ? SvItems.DEF.get(q[0])[1] : "&f" + q[0].toLowerCase().replace('_', ' '))); }
            lore.add(""); lore.add(m.job >= 0 ? "&eLinka právě vyrábí…" : "&eKlikni pro výrobu &7(spotřebuje " + NEED.get("assembler") + " pohonu)");
            ItemStack ic = SvItems.item(r[0], Integer.parseInt(r[1]));
            var meta = ic.getItemMeta(); List<net.kyori.adventure.text.Component> l = new ArrayList<>(); for (String s : lore) l.add(U.c(s)); meta.lore(l); ic.setItemMeta(meta);
            inv.setItem(i < 7 ? 10 + i : 19 + (i - 7), ic);
        }
        p.openInventory(inv);
    }
    @EventHandler public void asmClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Asm h) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        ItemStack c = e.getCurrentItem(); String out = SvItems.id(c); if (out == null || e.getClickedInventory() != e.getInventory()) return;
        int idx = -1; for (int i = 0; i < ASM.length; i++) if (ASM[i][0].equals(out)) idx = i;
        if (idx < 0) return;
        if (h.m.job >= 0) { U.bar(p, "&eLinka už něco vyrábí, počkej."); return; }
        String[] r = ASM[idx];
        for (int k = 2; k < r.length; k++) { String[] q = r[k].split(":"); if (count(p, q[0]) < Integer.parseInt(q[1])) { U.bar(p, "&cChybí ti suroviny."); p.playSound(p, Sound.ENTITY_VILLAGER_NO, 1, 1); return; } }
        for (int k = 2; k < r.length; k++) { String[] q = r[k].split(":"); take(p, q[0], Integer.parseInt(q[1])); }
        h.m.job = idx; h.m.jobT = 20 * 6;
        p.closeInventory(); U.bar(p, "&b🔩 Montážní linka vyrábí " + SvItems.DEF.get(out)[1] + " &7(6 s s pohonem)");
    }
    /** nový stroj postavený plánkem */
    void add(Block b, String id, BlockFace face) { M m = new M(id, b.getWorld().getName(), b.getX(), b.getY(), b.getZ()); m.face = SvBlocks.face(b); all.put(m.key(), m); }
    static int count(Player p, String what) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && matches(it, what)) n += it.getAmount();
        return n;
    }
    static void take(Player p, String what, int n) {
        for (ItemStack it : p.getInventory().getStorageContents()) { if (n <= 0) return; if (it == null || !matches(it, what)) continue;
            int t = Math.min(n, it.getAmount()); it.setAmount(it.getAmount() - t); n -= t; }
    }
    static boolean matches(ItemStack it, String what) {
        if (SvItems.DEF.containsKey(what)) return SvItems.is(it, what);
        return it.getType().name().equals(what) && Lobbyless.tagless(it);
    }

    // ---------------- hlídání receptů a pece ----------------
    @EventHandler public void craft(PrepareItemCraftEvent e) {
        if (!(e.getRecipe() instanceof org.bukkit.Keyed k)) return;
        String key = k.getKey().getKey();
        Map<String, Integer> need = SvItems.NEED.get(key);
        Map<String, Integer> have = new HashMap<>(); boolean foreign = false;
        for (ItemStack it : e.getInventory().getMatrix()) { if (it == null) continue; String id = SvItems.id(it); if (id != null) have.merge(id, 1, Integer::sum);
            else if (need != null && (SvItems.MARK.containsKey(it.getType()))) foreign = true; }
        if (need == null) { if (!have.isEmpty()) e.getInventory().setResult(null); return; }   // vesmírné věci nejdou do obyčejných receptů
        if (foreign || !need.equals(have)) e.getInventory().setResult(null);
    }
    @EventHandler public void smelt(FurnaceSmeltEvent e) {
        String need = SvItems.SMELT.get(e.getSource().getType());
        if (need == null) { if (SvItems.id(e.getSource()) != null) e.setCancelled(true); return; }
        if (!need.equals(SvItems.id(e.getSource()))) e.setCancelled(true);
    }

    /** pomůcka: předmět bez značek pluginu */
    static final class Lobbyless { static boolean tagless(ItemStack it) { return it == null || !it.hasItemMeta() || it.getItemMeta().getPersistentDataContainer().getKeys().isEmpty(); } }
}
