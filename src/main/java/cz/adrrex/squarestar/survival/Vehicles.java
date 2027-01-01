package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Vozidla ve stylu Create: postavíš libovolný tvar z bloků, přidáš kola, pohon (motor / solár / baterie),
 * signálovač (zatáčení) a sedačku. Magnetem (pravý klik) se stavba spojí do jednoho vozidla,
 * Shift + pravý klik magnetem ho zase rozloží zpět na bloky.
 */
public final class Vehicles implements Listener {
    static final int MAX = 64;
    static final Set<Material> NATURAL = EnumSet.noneOf(Material.class);
    static {
        for (String n : new String[]{"GRASS_BLOCK", "DIRT", "COARSE_DIRT", "PODZOL", "MYCELIUM", "ROOTED_DIRT", "MUD", "SAND", "RED_SAND", "GRAVEL", "STONE", "DEEPSLATE",
                "GRANITE", "DIORITE", "ANDESITE", "TUFF", "CALCITE", "NETHERRACK", "END_STONE", "BEDROCK", "SNOW", "SNOW_BLOCK", "ICE", "PACKED_ICE", "BLUE_ICE", "CLAY",
                "DIRT_PATH", "FARMLAND", "SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN", "WATER", "LAVA", "BUBBLE_COLUMN", "MOSS_BLOCK", "SOUL_SAND", "SOUL_SOIL", "BASALT", "BLACKSTONE"})
            try { NATURAL.add(Material.valueOf(n)); } catch (IllegalArgumentException ignored) {}
    }

    /** jeden díl vozidla */
    static final class Part {
        final BlockData data; final String id; final Vector3f off; BlockFace face = BlockFace.NORTH; ItemDisplay top;   // off = roh bloku vůči středu vozidla (ve směru a0)
        Display disp; int recoil;
        Part(BlockData d, String id, Vector3f o) { data = d; this.id = id; off = o; }
    }
    static final class V {
        final UUID owner; World w; double x, y, z, vy; float a0, a, speed, spin, prop, propV, bit;
        final List<Part> parts = new ArrayList<>();
        int motors, solars, batteries, wheels, fuel, energy, drills, guns, ammo, pebbles, cool, burst, props, wings, rotors, burners, sails, rockets, jets; boolean steer; V leader; float dist;
        Vector3f seat; ItemDisplay root; ArmorStand seatE; Interaction hit;
        float w2, h, pitch, roll; int tick;
        V(UUID o, World w) { owner = o; this.w = w; }
        Quaternionf flat() { return new Quaternionf().rotateY(-(a - a0)); }
        /** letadlo se ve vzduchu naklání: pitch = čumák nahoru, roll = do zatáčky */
        Quaternionf rot() { float s = (float) Math.sin(a0), c = (float) Math.cos(a0); return flat().rotateAxis(pitch, -c, 0, -s).rotateAxis(roll, -s, 0, c); }
        boolean space() { return rockets > 0 || jets >= 3; }
    }

    private final SquareStar pl; private final SvSurvival sv;
    final List<V> all = new ArrayList<>();
    private final NamespacedKey KEY;

    public Vehicles(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; KEY = U.key("vehicle");
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1);
        // po restartu uklidit zapomenuté části vozidel
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getPersistentDataContainer().has(KEY)) e.remove(); }, 40);
    }

    // ---------------- spojení magnetem ----------------
    @EventHandler(priority = EventPriority.HIGH)
    public void click(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        if (!SvItems.is(e.getItem(), "magnet")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.isSneaking()) { U.bar(p, "&7Shift + klik magnetem na &fhotové vozidlo&7 ho rozloží"); return; }
        assemble(p, e.getClickedBlock());
    }

    private void assemble(Player p, Block start) {
        if (!SvBlocks.on(start.getWorld())) { U.bar(p, "&cTady vozidla stavět nejdou"); return; }
        List<Block> blocks = new ArrayList<>(); Set<Block> seen = new HashSet<>(); Deque<Block> q = new ArrayDeque<>();
        if (!ok(start)) { U.bar(p, "&cKlikni magnetem na blok své stavby"); return; }
        q.add(start); seen.add(start);
        while (!q.isEmpty()) {
            Block b = q.poll(); blocks.add(b);
            if (blocks.size() > MAX) { U.bar(p, "&cVozidlo je moc velké (max " + MAX + " bloků) – nedotýká se země nebo jiné stavby?"); return; }
            boolean wheel = "wheel".equals(SvItems.blockId(b));
            for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                if (wheel && f == BlockFace.DOWN) continue;         // pod kolem je cesta, ne vozidlo
                Block n = b.getRelative(f);
                if (seen.add(n) && ok(n)) q.add(n);
            }
        }
        assemble(p, blocks, 0);
    }
    /** spojí tyhle bloky do vozidla; fuel = palivo navíc (kreativ) */
    boolean assemble(Player p, List<Block> blocks, int fuel) {
        Block start = blocks.get(0);
        int seats = 0, wheels = 0, motors = 0, solars = 0, bats = 0; boolean steer = false;
        for (Block b : blocks) {
            if (sv.life != null && sv.life.denied(p, b.getLocation()) && !p.hasPermission("squarestar.admin")) { U.bar(p, "&cČást stavby je v cizí rezidenci"); return false; }
            String id = SvItems.blockId(b);
            if (id == null) continue;
            switch (id) { case "seat", "cockpit" -> seats++; case "wheel" -> wheels++; case "motor" -> motors++; case "solar" -> solars++; case "battery" -> bats++; case "steer" -> steer = true; default -> {} }
        }
        boolean coupler = blocks.stream().anyMatch(b -> "coupler".equals(SvItems.blockId(b)));
        if (seats == 0 && !coupler) { U.bar(p, "&cChybí &f💺 sedačka&c – bez ní vozidlo nemá kdo řídit (vagon potřebuje &f🔗 spojovač&c)"); return false; }
        // střed vozidla
        double cx = 0, cz = 0; int minY = Integer.MAX_VALUE;
        for (Block b : blocks) { cx += b.getX() + 0.5; cz += b.getZ() + 0.5; minY = Math.min(minY, b.getY()); }
        cx /= blocks.size(); cz /= blocks.size();
        V v = new V(p.getUniqueId(), start.getWorld());
        v.x = cx; v.y = minY; v.z = cz;
        // předek vozidla = kam míří sedačka / kokpit; vagon bez sedačky podle hráče
        float yaw = (float) Math.toRadians(Math.round(p.getLocation().getYaw() / 90f) * 90f);
        for (Block b : blocks) { String s = SvItems.blockId(b); if ("seat".equals(s) || "cockpit".equals(s)) { yaw = SvBlocks.yaw(SvBlocks.face(b)); break; } }
        v.a0 = v.a = yaw;
        v.wheels = wheels; v.motors = motors; v.solars = solars; v.batteries = bats; v.steer = steer;
        float maxX = 0, maxY = 0;
        for (Block b : blocks) {
            String id = SvItems.blockId(b);
            Machines.M m = sv.machines.at(b);
            if (m != null) { v.fuel += m.fuel; v.energy += m.energy; sv.machines.remove(m); }
            Vector3f off = new Vector3f((float) (b.getX() - cx), b.getY() - minY, (float) (b.getZ() - cz));
            Part pt = new Part(b.getBlockData(), id, off); pt.face = SvBlocks.face(b);
            if (id != null) switch (id) { case "drill" -> v.drills++; case "propeller" -> v.props++; case "wing" -> v.wings++; case "rotor" -> v.rotors++;
                case "burner" -> v.burners++; case "sail" -> v.sails++; case "rocket_engine" -> v.rockets++; case "tryska" -> v.jets++; case "cannon", "machinegun" -> v.guns++; default -> {} }
            if (("seat".equals(id) || "cockpit".equals(id)) && v.seat == null) v.seat = new Vector3f(off).add(0.5f, 0.45f, 0.5f);
            maxX = Math.max(maxX, Math.max(Math.abs(off.x), Math.abs(off.z)) + 1); maxY = Math.max(maxY, off.y + 1);
            v.parts.add(pt);
        }
        // spojovač vedle spojovače jiného vozidla = připojit jako vagon
        for (Block b : blocks) if ("coupler".equals(SvItems.blockId(b))) for (V o : all) if (o.w == v.w && o.leader != v)
            for (Part op : o.parts) if ("coupler".equals(op.id)) { Vector3f c = o.rot().transform(new Vector3f(op.off).add(0.5f, 0.5f, 0.5f));
                if (new Vector(o.x + c.x, o.y + c.y, o.z + c.z).distance(b.getLocation().toVector().add(new Vector(0.5, 0.5, 0.5))) < 1.6 && v.leader == null) {
                    v.leader = o; v.dist = (float) Math.hypot(o.x - v.x, o.z - v.z); } }
        if (v.seat == null) v.seat = new Vector3f(0, 1, 0);
        for (Block b : blocks) { SvBlocks.clear(b); b.setType(Material.AIR, false); }
        v.w2 = maxX * 2; v.h = maxY; v.fuel += fuel;
        spawn(v); all.add(v);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.6f);
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, start.getLocation().add(0.5, 0.5, 0.5), 30, 1, 0.5, 1, 0.1);
        String miss = wheels == 0 && v.props + v.rotors + v.burners + v.rockets + v.jets == 0 ? " &c(bez kol nepojede)" : motors + solars + bats + v.burners + v.rockets + v.jets == 0 ? " &c(chybí pohon: motor / solár / baterie)" : !steer && v.burners + v.rockets + v.jets == 0 ? " &e(bez signálovače nezatočí)" : "";
        if (v.leader != null) { U.bar(p, "&a✔ Vagon připojen &7(" + blocks.size() + " bloků) – pojede za vozidlem"); return true; }
        U.bar(p, "&a✔ Vozidlo spojeno &7(" + blocks.size() + " bloků) – klikni na něj a nasedni" + miss); return true;
    }
    private static boolean rs(World w) { return w.getName().equals("ss_redstone"); }
    private boolean ok(Block b) {
        Material t = b.getType();
        if (t == Material.BARRIER && SvItems.blockId(b) == null || Nabytek.is(SvItems.blockId(b))) return false;
        if (rs(b.getWorld()) && b.getY() <= 64) return false;   // podlaha pozemku
        if (t.isAir() || NATURAL.contains(t) || b.isLiquid()) return false;
        if (b.getState() instanceof org.bukkit.block.TileState && SvItems.blockId(b) == null) return false;   // truhly apod. ne
        return !t.name().contains("LEAVES") && !t.name().endsWith("_ORE");
    }

    // ---------------- entity vozidla ----------------
    private void spawn(V v) {
        Location base = new Location(v.w, v.x, v.y, v.z);
        v.root = v.w.spawn(base, ItemDisplay.class, d -> { d.setPersistent(false); d.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); d.setTeleportDuration(2); });
        for (Part pt : v.parts) {
            Display d;
            pt.top = null;
            if (pt.id != null && !SvBlocks.FULL.contains(pt.id)) {
                boolean two = pt.id.equals("propeller") || pt.id.equals("rotor") || pt.id.equals("drill");
                d = v.w.spawn(base, ItemDisplay.class, i -> i.setItemStack(SvBlocks.model(two ? pt.id + "_base" : pt.id)));
                if (two) { pt.top = v.w.spawn(base, ItemDisplay.class, i -> { i.setItemStack(SvBlocks.model(pt.id + "_top")); i.setPersistent(false); i.setInterpolationDuration(2); i.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); }); v.root.addPassenger(pt.top); }
            }
            else d = v.w.spawn(base, BlockDisplay.class, bd -> bd.setBlock(pt.data));
            d.setPersistent(false); d.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            d.setInterpolationDuration(2);
            pt.disp = d; v.root.addPassenger(d);
        }
        v.seatE = v.w.spawn(seatLoc(v), ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setSmall(true); s.setGravity(false); s.setPersistent(false);
            s.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); });
        v.hit = v.w.spawn(base, Interaction.class, i -> { i.setInteractionWidth(Math.max(1.2f, v.w2)); i.setInteractionHeight(Math.max(1f, v.h)); i.setPersistent(false); i.setResponsive(true);
            i.getPersistentDataContainer().set(KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); });
        pose(v);
    }
    private Location seatLoc(V v) {
        Vector3f s = v.rot().transform(new Vector3f(v.seat));
        return new Location(v.w, v.x + s.x, v.y + s.y - 0.5, v.z + s.z, (float) Math.toDegrees(v.a), 0);
    }
    /** natočení dílů + otáčení kol */
    private void pose(V v) {
        Quaternionf r = v.rot();
        for (Part pt : v.parts) {
            Transformation t;
            if (pt.disp instanceof ItemDisplay) {
                Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.5f, 0.5f));
                Quaternionf q = new Quaternionf(r).rotateY(-("wheel".equals(pt.id) ? v.a0 : SvBlocks.yaw(pt.face)));
                if ("wheel".equals(pt.id)) q.rotateX(v.spin);
                if (pt.recoil > 0) { c.add(q.transform(new Vector3f(0, 0, -0.06f * pt.recoil))); pt.recoil--; }
                t = new Transformation(c, q, new Vector3f(1, 1, 1), new Quaternionf());
                if (pt.top != null) { Quaternionf q2 = new Quaternionf(q); if ("rotor".equals(pt.id)) q2.rotateY(v.prop); else q2.rotateZ("drill".equals(pt.id) ? v.bit : v.prop);
                    pt.top.setInterpolationDelay(0); pt.top.setTransformation(new Transformation(new Vector3f(c), q2, new Vector3f(1, 1, 1), new Quaternionf())); }
            } else { Vector3f o = new Vector3f(pt.off);
                Vector3f tr = r.transform(o); if (pt.recoil > 0) { Vector3f back = new Vector3f((float) Math.sin(v.a), 0, (float) -Math.cos(v.a)).mul(0.12f * pt.recoil); tr.add(back); pt.recoil--; }
                t = new Transformation(tr, new Quaternionf(r), new Vector3f(1, 1, 1), new Quaternionf()); }
            pt.disp.setInterpolationDelay(0); pt.disp.setTransformation(t);
        }
    }

    // ---------------- jízda ----------------
    private void tick() {
        for (V v : new ArrayList<>(all)) {
            if (v.root == null || !v.root.isValid()) { all.remove(v); continue; }
            v.tick++;
            if (v.leader != null) {
                if (!all.contains(v.leader)) { v.leader = null; }
                else { follow(v); continue; }
            }
            Player d = v.seatE.getPassengers().isEmpty() ? null : v.seatE.getPassengers().get(0) instanceof Player pp ? pp : null;
            boolean fw = false, bw = false, lt = false, rt = false, up = false, dn = false;
            if (d != null) { var in = d.getCurrentInput(); fw = in.isForward(); bw = in.isBackward(); lt = in.isLeft(); rt = in.isRight(); up = in.isJump(); dn = in.isSprint(); }
            // nabíjení baterie ze soláru
            long tm = v.w.getTime() % 24000; boolean day = tm < 12300 || tm > 23850 || !v.w.getName().equals(SvSurvival.SURV);
            if (day && v.solars > 0 && v.batteries > 0 && v.tick % 5 == 0) v.energy = Math.min(v.batteries * Machines.BAT_CAP, v.energy + v.solars);
            // výkon
            int power = 0; String src = null;
            if (v.motors > 0 && v.fuel > 0) { power += 16 * v.motors; src = "motor"; }
            if (v.solars > 0 && day) { power += 4 * v.solars; if (src == null) src = "solar"; }
            if (power == 0 && v.energy > 0) { power = 10 * Math.max(1, v.batteries); src = "battery"; }
            if (up && rs(v.w) && v.y > 190) { up = false; if (v.tick % 40 == 0) U.bar(d, "&7🚀 Výš to na pozemku nejde. Na Měsíc letí raketa ze survivalu."); }
            boolean ground = supported(v);
            boolean fuelOk = v.fuel > 0;
            float mass = v.parts.size();
            boolean water = inWater(v);
            // --- zdroje tahu ---
            boolean heli = v.rotors > 0 && power > 0, balloon = v.burners > 0 && v.sails >= 4, rocket = v.rockets > 0 && fuelOk, jet = v.jets > 0 && fuelOk;
            float traction = v.wheels == 0 ? 0 : Math.min(1f, 0.25f + v.wheels * 4f / mass);      // málo kol na těžké auto = prokluzuje
            float thrustGround = power == 0 ? 0 : power * 0.0016f / (0.4f + mass * 0.06f) * traction;
            float thrustAir = (power == 0 ? 0 : (v.props * 0.012f + (heli ? 0.006f : 0)) * Math.min(1f, power / 16f) / (0.5f + mass * 0.03f)) + (jet ? Math.min(.05f, v.jets * .02f / (.6f + mass * .03f)) : 0);
            float thrust = ground ? Math.max(thrustGround, v.props > 0 && power > 0 || jet ? thrustAir : 0) : thrustAir + (balloon ? 0.002f : 0);
            float vmax = jet ? ground ? v.wheels > 0 ? .9f : .3f : Math.min(1.35f, .6f + v.jets * .25f) : ground ? (v.props > 0 && power > 0 ? 0.75f : Math.min(0.6f, 0.15f + power * 0.01f) * traction) : Math.min(1.1f, 0.25f + v.props * 0.12f + (heli ? 0.35f : 0) + (balloon ? 0.15f : 0));
            if (water) { vmax *= 0.4f; thrust *= 0.5f; }
            // --- jízda / brzda / setrvačnost ---
            if (fw && thrust > 0) v.speed = Math.min(vmax, v.speed + thrust);
            else if (bw) { if (v.speed > 0.02f) v.speed = Math.max(0, v.speed - (ground ? 0.045f : 0.015f)); else if (thrust > 0) v.speed = Math.max(-vmax * 0.4f, v.speed - thrust * 0.6f); }
            float drag = water ? 0.9f : ground ? (v.wheels > 0 ? 0.985f : 0.8f) : 0.993f;
            if (!fw || thrust == 0) v.speed *= drag;
            v.speed *= 1 - v.speed * v.speed * 0.02f;                                                   // odpor vzduchu roste s rychlostí
            if (Math.abs(v.speed) < 0.004f && !fw && !bw) v.speed = 0;
            if (v.speed != 0 && (fw || bw)) {
                if ("motor".equals(src)) { v.fuel = Math.max(0, v.fuel - v.motors); if (v.tick % 4 == 0) v.w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, v.x, v.y + v.h + 0.2, v.z, 1, 0.1, 0, 0.1, 0.01); }
                else if ("battery".equals(src) && v.tick % 2 == 0) v.energy = Math.max(0, v.energy - 1);
            }
            // --- zatáčení: pomalu = ostře, rychle = široký oblouk ---
            boolean turned = false;
            float as = Math.abs(v.speed);
            boolean canTurn = v.steer || !ground && (v.props > 0 || heli || jet);
            if (canTurn && (lt || rt) && (as > 0.01f || (heli || jet) && !ground)) {
                float rate = (float) Math.toRadians(5) * Math.min(1f, Math.max(as, (heli || jet) && !ground ? 0.15f : 0) / 0.15f) * (1 - 0.55f * Math.min(1f, as / 0.8f));
                float da = rate * (lt ? -1 : 1) * (v.speed < 0 ? -1 : 1);
                if (!collides(v, v.x, v.y, v.z, v.a + da)) { v.a += da; turned = true; if (ground && as > 0.4f) v.speed *= 0.985f; }
            }
            // --- vrtule a rotory: roztočí se s pohonem, pomalu dobíhají ---
            boolean spinning = d != null && power > 0 && (v.props > 0 || v.rotors > 0);
            v.propV += spinning ? Math.min(0.08f, 0.9f - v.propV) : -Math.min(v.propV, 0.015f);
            if (v.propV > 0) { v.prop += v.propV; if (v.tick % 4 == 0 && v.propV > 0.5f) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BEE_LOOP, 0.4f, 0.5f + v.propV * 0.4f); }
            // --- svislý pohyb ---
            if (water) { v.vy += 0.05; v.vy *= 0.7; }
            else if (!ground || up || v.vy > 0) {
                double g = 0.04;
                double lift = 0;
                if (v.wings > 0 && !jet) lift += Math.min(0.06, v.wings * as * as * 0.11 / (0.5 + mass * 0.04));          // vztlak křídel ~ rychlost²
                if (heli) lift += up ? 0.07 : dn ? 0.01 : g + (-v.vy) * 0.3;                                          // rotor drží výšku
                if (balloon) { double hot = fuelOk && up ? 1 : 0; lift += Math.min(1, v.sails * 3.0 / mass) * (hot > 0 ? 0.048 : 0.036) + (dn ? -0.01 : 0); }
                if (jet && d != null) lift += up ? 0.075 : dn ? 0.01 : g + (-v.vy) * 0.25;                            // trysky drží výšku
                if (rocket && up) lift += v.rockets * 0.12 / (1 + mass * 0.05);
                if (v.wings > 0 && v.props > 0 && power > 0 && !ground) { if (up) { lift += 0.015 * as; v.speed *= 0.997f; } else if (dn) { lift -= 0.03; v.speed = Math.min(vmax * 1.3f, v.speed + 0.006f); } }
                v.vy += lift - g;
                v.vy = Math.max(-1.6, Math.min(0.9, v.vy)) * 0.98;
                if (rocket && up) { v.fuel = Math.max(0, v.fuel - 4 * v.rockets); v.w.spawnParticle(Particle.FLAME, v.x, v.y - 0.3, v.z, 12, 0.3, 0.1, 0.3, 0.05); v.w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, v.x, v.y - 0.5, v.z, 2, 0.4, 0.1, 0.4, 0.01);
                    if (v.tick % 4 == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BLAZE_SHOOT, 0.7f, 0.5f); }
                if (balloon && up && fuelOk) { if (v.tick % 3 == 0) { v.fuel = Math.max(0, v.fuel - v.burners); v.w.spawnParticle(Particle.FLAME, v.x, v.y + 1, v.z, 4, 0.2, 0.2, 0.2, 0.01); v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ITEM_FIRECHARGE_USE, 0.3f, 0.6f); } }
                if (balloon && !ground) { v.x += Math.sin(v.w.getFullTime() / 400.0) * 0.01; v.z += Math.cos(v.w.getFullTime() / 530.0) * 0.01; }   // vítr
                if (heli && v.tick % 5 == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BREEZE_IDLE_AIR, 0.5f, 0.6f);
            }
            if (jet && d != null && (!ground || fw || up)) flames(v, fw || up);
            if (v.space() && fuelOk && !rs(v.w) && v.y > Math.min(300, v.w.getMaxHeight() - 20)) { travel(v, d); continue; }
            // --- pohyb vpřed: schod (půlblok / blok), vrták, náraz ---
            double nx = v.x - Math.sin(v.a) * v.speed, nz = v.z + Math.cos(v.a) * v.speed;
            if (v.speed != 0) {
                if (!collides(v, nx, v.y, nz, v.a)) { v.x = nx; v.z = nz; }
                else if (v.drills > 0 && v.speed > 0) { v.speed = Math.min(v.speed, 0.05f); if (v.tick % 6 == 0) drill(v, d); }
                else if (ground && v.wheels > 0 && !collides(v, nx, v.y + 0.55, nz, v.a)) { v.x = nx; v.z = nz; v.y += 0.55; v.speed *= 0.9f; }
                else if (ground && v.wheels > 0 && !collides(v, nx, v.y + 1.05, nz, v.a)) { v.x = nx; v.z = nz; v.y += 1.05; v.speed *= 0.75f; }
                else { crash(v, d, as); v.speed = 0; }
            }
            hitEntities(v, as);
            // --- svislá kolize, dopad ---
            double ny = v.y + v.vy;
            if (v.vy != 0) {
                if (!collides(v, v.x, ny, v.z, v.a)) v.y = ny;
                else { if (v.vy < -0.7) crash(v, d, (float) -v.vy * 0.8f); if (v.vy < 0) v.y = Math.ceil(ny - 0.001); v.vy = 0; }
            }
            if (supported(v) && v.vy <= 0) { v.vy = 0; double fy = Math.floor(v.y * 2 + 0.001) / 2; if (!collides(v, v.x, fy, v.z, v.a)) v.y = fy; }
            if (collides(v, v.x, v.y, v.z, v.a)) v.y += 0.5;
            if (v.y < v.w.getMinHeight() - 5) { breakApart(v, null); continue; }
            boolean boring = v.drills > 0 && d != null && fw && power > 0;
            if (boring) v.bit += 0.7f;
            // kola
            if (v.speed != 0) { v.spin += v.speed * 2.2f; if (v.tick % 6 == 0 && v.wheels > 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.BLOCK_GRINDSTONE_USE, 0.15f, 0.6f + Math.abs(v.speed)); }
            Location base = new Location(v.w, v.x, v.y, v.z);
            v.root.teleport(base, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            v.seatE.teleport(seatLoc(v), TeleportFlag.EntityState.RETAIN_PASSENGERS);
            v.hit.teleport(base);
            if (v.cool > 0) v.cool--;
            if (v.burst > 0 && v.tick % 2 == 0) { v.burst--; fire(v, d, "machinegun"); }
            boolean rec = v.parts.stream().anyMatch(x -> x.recoil > 0);
            boolean tilt = false; if (v.jets + v.props > 0 || heli) { float tp = supported(v) ? 0 : heli ? -.18f * Math.min(1, v.speed / .4f) : (float) Math.max(-.6, Math.min(.6, v.vy * (.5 + as))), tr = supported(v) || !turned ? 0 : (rt ? .38f : -.38f) * Math.min(1, .3f + as); tilt = Math.abs(tp - v.pitch) + Math.abs(tr - v.roll) > .002f; v.pitch += (tp - v.pitch) * .12f; v.roll += (tr - v.roll) * .12f; if (!tilt && tp == 0 && tr == 0) v.pitch = v.roll = 0; }
            if (v.speed != 0 || turned || v.propV > 0 || rec || boring || tilt) pose(v);
            if (d != null && v.tick % 10 == 0) {
                String fuel = v.motors + v.burners + v.rockets + v.jets > 0 ? "&6⚙ palivo &f" + v.fuel / 20 + " s  " : "";
                String bat = v.batteries > 0 ? "&a🔋 &f" + v.energy + "/" + v.batteries * Machines.BAT_CAP + "  " : "";
                String sol = v.solars > 0 ? (day ? "&e☀ svítí  " : "&8☀ tma  ") : "";
                String warn = v.wheels == 0 && v.props + v.rotors + v.burners + v.rockets + v.jets == 0 ? "&cbez kol!" : power == 0 && v.burners + v.rockets + v.jets == 0 ? "&cžádný pohon!" : v.burners + v.rockets + v.jets > 0 && v.fuel == 0 ? "&cdošlo palivo!" : "";
                U.bar(d, fuel + bat + sol + "&b" + Math.round(Math.abs(v.speed) * 20 * 3.6) + " km/h " + (v.space() && !rs(v.w) ? "&7výška &f" + (int) v.y + "&7/300 " : "") + warn);
            }
        }
    }
    /** trysky: palivo, plamen a zvuk; full = plný plyn */
    private void flames(V v, boolean full) {
        if (v.tick % (full ? 2 : 6) == 0) v.fuel = Math.max(0, v.fuel - v.jets); Quaternionf r = v.rot();
        for (Part pt : v.parts) if ("tryska".equals(pt.id)) { Vector3f c = r.transform(new Vector3f(pt.off).add(.5f, .5f, .5f)); float y = SvBlocks.yaw(pt.face); Vector3f b = r.transform(new Vector3f((float) Math.sin(y), 0, (float) -Math.cos(y))); Location l = new Location(v.w, v.x + c.x + b.x * .75, v.y + c.y + b.y * .75, v.z + c.z + b.z * .75);
            for (int i = 0; i < (full ? 4 : 1); i++) v.w.spawnParticle(i == 0 ? Particle.FLAME : Particle.SMALL_FLAME, l.clone().add((Math.random() - .5) * .3, (Math.random() - .5) * .3, (Math.random() - .5) * .3), 0, b.x, b.y, b.z, full ? .35 : .12); if (full && v.tick % 3 == 0) v.w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l, 0, b.x, b.y, b.z, .08); }
        if (v.tick % (full ? 5 : 10) == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BREEZE_INHALE, SoundCategory.NEUTRAL, full ? .9f : .35f, full ? .55f : .7f); if (full && v.tick % 7 == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BLAZE_SHOOT, SoundCategory.NEUTRAL, .35f, .5f);
    }
    /** raketa vyletěla z atmosféry → přistání na jiné planetě */
    private void travel(V v, Player d) {
        String to = v.w.getName().equals(SvSurvival.SURV) ? (Math.max(v.rockets, v.jets - 2) >= 3 ? SvSurvival.VENUS : SvSurvival.MOON) : SvSurvival.SURV;
        World tw; try { tw = sv.world(to); } catch (Exception e) { tw = null; }
        if (tw == null) { v.vy = 0; return; }
        Location pad = to.equals(SvSurvival.SURV) ? tw.getSpawnLocation() : SvSurvival.I.padOf(tw);
        List<Entity> riders = new ArrayList<>(v.seatE.getPassengers());
        for (Part pt : v.parts) { pt.disp.remove(); if (pt.top != null) pt.top.remove(); } v.root.remove(); v.seatE.eject(); v.seatE.remove(); v.hit.remove();
        v.w = tw; v.x = pad.getX() + 0.5; v.z = pad.getZ() + 0.5; v.y = pad.getY() + 60; v.vy = -0.4; v.speed = 0;
        spawn(v);
        for (Entity r : riders) { r.teleport(seatLoc(v)); Bukkit.getScheduler().runTaskLater(pl, () -> v.seatE.addPassenger(r), 2); }
        if (d != null) U.title(d, "&c🚀 " + (to.equals(SvSurvival.MOON) ? "Měsíc" : to.equals(SvSurvival.VENUS) ? "Venuše" : "Země"), "&7Přistávej: drž &fmezerník&7 pro brzdění");
    }

    private boolean inWater(V v) { return v.w.getBlockAt((int) Math.floor(v.x), (int) Math.floor(v.y + 0.3), (int) Math.floor(v.z)).getType() == Material.WATER; }
    /** náraz: zvuk, částice, zranění řidiče při velké rychlosti */
    private void crash(V v, Player d, float sp) {
        if (sp < 0.3f) return;
        Location l = new Location(v.w, v.x - Math.sin(v.a) * v.w2 / 2, v.y + 0.5, v.z + Math.cos(v.a) * v.w2 / 2);
        v.w.playSound(l, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1f, 0.6f);
        v.w.spawnParticle(Particle.CRIT, l, 20, 0.4, 0.4, 0.4, 0.2);
        if (sp > 0.45f) { v.w.spawnParticle(Particle.EXPLOSION, l, 1); for (Entity r : v.seatE.getPassengers()) if (r instanceof LivingEntity le) le.damage((sp - 0.4f) * 14); }
    }
    /** srážka s moby a hráči: odhodí je a zraní */
    private void hitEntities(V v, float sp) {
        if (sp < 0.2f || v.tick % 2 != 0) return;
        double fx = -Math.sin(v.a), fz = Math.cos(v.a), r = v.w2 / 2 + 0.6;
        Location c = new Location(v.w, v.x + fx * 0.5, v.y + 0.5, v.z + fz * 0.5);
        for (Entity e : v.w.getNearbyEntities(c, r, v.h / 2 + 0.5, r)) {
            if (!(e instanceof LivingEntity le) || e instanceof ArmorStand || v.seatE.getPassengers().contains(e)) continue;
            Vector to = e.getLocation().toVector().subtract(new Vector(v.x, e.getLocation().getY(), v.z));
            if (to.dot(new Vector(fx, 0, fz)) * Math.signum(v.speed) < 0.2) continue;         // jen to, co je před vozidlem
            le.damage(sp * 12); le.setVelocity(new Vector(fx, 0.35, fz).multiply(sp * 2.2 * Math.signum(v.speed)));
            v.speed *= 0.85f;
        }
    }

    /** levý klik řidiče = palba */
    @EventHandler public void swing(org.bukkit.event.player.PlayerAnimationEvent e) {
        Player p = e.getPlayer();
        for (V v : all) if (v.guns > 0 && v.seatE.getPassengers().contains(p)) {
            boolean can = v.parts.stream().anyMatch(x -> "cannon".equals(x.id)), mg = v.parts.stream().anyMatch(x -> "machinegun".equals(x.id));
            if (can && v.cool == 0) { if (v.ammo > 0 || p.getGameMode() == GameMode.CREATIVE) { fire(v, p, "cannon"); v.cool = 30; } else U.bar(p, "&cKanón nemá koule &7– pravý klik na vozidlo s dioritem"); }
            if (mg && v.burst == 0) v.burst = 5;
            return;
        }
    }
    private void fire(V v, Player p, String type) {
        Quaternionf r = v.rot(); double up = p == null ? 0 : -Math.sin(Math.toRadians(p.getLocation().getPitch()));
        boolean mgPower = v.motors > 0 && v.fuel > 0 || v.solars > 0 || v.energy > 0;
        for (Part pt : v.parts) if (type.equals(pt.id)) {
            double ya = SvBlocks.yaw(pt.face) + v.a - v.a0; Vector dir = new Vector(-Math.sin(ya), up, Math.cos(ya));   // střílí tam, kam míří hlaveň
            Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.6f, 0.5f));
            Location from = new Location(v.w, v.x + c.x, v.y + c.y, v.z + c.z).add(dir.clone().setY(0).normalize().multiply(0.9));
            if (type.equals("cannon")) {
                if (v.ammo <= 0 && (p == null || p.getGameMode() != GameMode.CREATIVE)) return; v.ammo = Math.max(0, v.ammo - 1);
                SvWeapons.shoot(p, from, dir, 2.2, 14, "cannon", "cannonball");
                v.w.playSound(from, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.6f); v.w.playSound(from, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f);
                v.w.spawnParticle(Particle.EXPLOSION, from, 1); v.w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, from, 8, 0.2, 0.2, 0.2, 0.03);
                pt.recoil = 4;
            } else {
                if (!mgPower) { if (p != null) U.bar(p, "&cKulomet potřebuje pohon"); v.burst = 0; return; }
                if (v.pebbles <= 0 && (p == null || p.getGameMode() != GameMode.CREATIVE)) { if (p != null) U.bar(p, "&cKulomet nemá kamínky"); v.burst = 0; return; }
                v.pebbles = Math.max(0, v.pebbles - 1);
                Vector sp = dir.clone().add(new Vector((Math.random() - 0.5) * 0.06, (Math.random() - 0.5) * 0.06, (Math.random() - 0.5) * 0.06));
                SvWeapons.shoot(p, from, sp, 2.6, 3, "pebble", "pebble");
                v.w.playSound(from, Sound.BLOCK_DISPENSER_LAUNCH, 0.8f, 1.8f); v.w.spawnParticle(Particle.SMOKE, from, 2, 0.05, 0.05, 0.05, 0.01);
                pt.recoil = 2;
            }
        }
    }

    /** vagon jede za svým vozidlem */
    private void follow(V v) {
        V l = v.leader;
        double dx = l.x - v.x, dz = l.z - v.z, dd = Math.hypot(dx, dz);
        boolean moved = false;
        if (dd > v.dist + 0.01) { v.x = l.x - dx / dd * v.dist; v.z = l.z - dz / dd * v.dist; moved = true; }
        if (dd > 0.2) { float na = (float) Math.atan2(-dx, dz); float diff = (float) Math.atan2(Math.sin(na - v.a), Math.cos(na - v.a));
            if (moved && Math.abs(diff) > 0.001f) v.a += diff; }
        v.y = l.y; v.spin += moved ? Math.abs(l.speed) * 2.2f : 0;
        Location base = new Location(v.w, v.x, v.y, v.z);
        v.root.teleport(base, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        v.seatE.teleport(seatLoc(v), TeleportFlag.EntityState.RETAIN_PASSENGERS);
        v.hit.teleport(base);
        if (moved) pose(v);
    }
    /** vrták na vozidle: vytěží bloky před sebou */
    private void drill(V v, Player d) {
        Quaternionf r = v.rot(); Player owner = Bukkit.getPlayer(v.owner);
        double fx = -Math.sin(v.a), fz = Math.cos(v.a);
        for (Part pt : v.parts) if ("drill".equals(pt.id)) {
            Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.5f, 0.5f));
            Block t = v.w.getBlockAt((int) Math.floor(v.x + c.x + fx), (int) Math.floor(v.y + c.y), (int) Math.floor(v.z + c.z + fz));
            if (t.getType().isAir() || t.isLiquid() || t.getType().getHardness() < 0 || SvItems.blockId(t) != null) continue;
            if (owner != null && sv.life != null && sv.life.denied(owner, t.getLocation())) continue;
            v.w.spawnParticle(Particle.BLOCK, t.getLocation().add(0.5, 0.5, 0.5), 16, 0.3, 0.3, 0.3, t.getBlockData());
            v.w.playSound(t.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.6f, 0.7f);
            t.breakNaturally(new ItemStack(Material.IRON_PICKAXE));
        }
    }
    /** srazí se vozidlo na této pozici s něčím pevným? */
    private boolean collides(V v, double x, double y, double z, float a) {
        Quaternionf r = new Quaternionf().rotateY(-(a - v.a0));
        for (Part pt : v.parts) {
            Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.5f, 0.5f));
            for (float dx : new float[]{-0.3f, 0.3f}) for (float dz : new float[]{-0.3f, 0.3f}) {
                Block b = v.w.getBlockAt((int) Math.floor(x + c.x + dx), (int) Math.floor(y + c.y), (int) Math.floor(z + c.z + dz));
                if (b.getType().isSolid() || b.isLiquid() && b.getType() == Material.LAVA) return true;
            }
        }
        return false;
    }
    private boolean supported(V v) {
        Quaternionf r = v.flat();
        for (Part pt : v.parts) {
            Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.5f, 0.5f));
            if (v.w.getBlockAt((int) Math.floor(v.x + c.x), (int) Math.floor(v.y + c.y - 0.55), (int) Math.floor(v.z + c.z)).getType().isSolid()) return true;
        }
        return false;
    }

    // ---------------- klikání na vozidlo ----------------
    @EventHandler public void use(PlayerInteractAtEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction i) || e.getHand() != EquipmentSlot.HAND) return;
        V v = all.stream().filter(x -> x.hit == i).findFirst().orElse(null); if (v == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer(); ItemStack hand = p.getInventory().getItemInMainHand();
        if (SvItems.is(hand, "magnet") && p.isSneaking()) {
            if (!p.getUniqueId().equals(v.owner) && !p.hasPermission("squarestar.admin")) { U.bar(p, "&cTohle vozidlo není tvoje"); return; }
            breakApart(v, p); return;
        }
        if (v.guns > 0 && (hand.getType() == Material.DIORITE || hand.getType() == Material.POLISHED_DIORITE || SvItems.is(hand, "pebble"))) {
            int n = p.isSneaking() ? hand.getAmount() : 1;
            if (SvItems.is(hand, "pebble")) v.pebbles += n * 4; else { v.ammo += n; v.pebbles += n * 4; }
            hand.setAmount(hand.getAmount() - n); p.playSound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1f, 0.8f);
            U.bar(p, "&f💥 koule: &e" + v.ammo + "  &f🔫 kamínky: &e" + v.pebbles); return;
        }
        int burn = SvItems.id(hand) != null && !SvItems.is(hand, "fuel_cell") ? 0 : hand.getType() == Material.COAL || hand.getType() == Material.CHARCOAL ? 20 * 40 : hand.getType() == Material.COAL_BLOCK ? 20 * 400 : hand.getType() == Material.BLAZE_ROD ? 20 * 60 : 0;
        if (hand.getType().name().equals("PAPER")) burn = 0;
        if (SvItems.is(hand, "fuel_cell")) burn = 20 * 120;
        if (burn > 0 && v.motors + v.burners + v.rockets + v.jets > 0) {
            hand.setAmount(hand.getAmount() - 1); v.fuel += burn;
            p.playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.2f); U.bar(p, "&6⚙ Palivo: &f" + v.fuel / 20 + " s"); return;
        }
        if (v.seatE.getPassengers().isEmpty()) { v.seatE.addPassenger(p); U.bar(p, v.rockets > 0 ? "&aMezerník &7start  •  &aShift &7vystoupit" : v.burners + v.rotors + v.wings + v.jets > 0 ? "&aW/S &7let  •  &aMezerník &7nahoru  •  &aA/D &7zatáčení  •  &aShift &7vystoupit" : "&aW/S &7jízda  •  &aA/D &7zatáčení  •  &aShift &7vystoupit"); }
    }
    @EventHandler public void dismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        for (V v : all) if (e.getDismounted() == v.seatE) { v.speed = 0; Bukkit.getScheduler().runTask(pl, () -> p.teleport(p.getLocation().add(0, 0.6, 0))); }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { for (V v : all) v.seatE.removePassenger(e.getPlayer()); park(e.getPlayer()); }
    @EventHandler public void leave(org.bukkit.event.player.PlayerChangedWorldEvent e) { if (rs(e.getFrom())) park(e.getPlayer()); }
    /** hráč odchází z redstone týdne: jeho vozidla zůstanou na pozemku jako bloky */
    private void park(Player p) { for (V v : new ArrayList<>(all)) if (rs(v.w) && v.owner.equals(p.getUniqueId())) breakApart(v, p); }
    @EventHandler public void unload(ChunkUnloadEvent e) {
        for (V v : new ArrayList<>(all)) if (v.w == e.getWorld() && ((int) Math.floor(v.x) >> 4) == e.getChunk().getX() && ((int) Math.floor(v.z) >> 4) == e.getChunk().getZ()) breakApart(v, null);
    }

    // ---------------- rozložení zpět na bloky ----------------
    void breakApart(V v, Player p) {
        if (p == null && rs(v.w)) p = Bukkit.getPlayer(v.owner);
        all.remove(v);
        for (V o : all) if (o.leader == v) o.leader = null;
        float k = Math.round((v.a - v.a0) / (float) (Math.PI / 2)) * (float) (Math.PI / 2);
        Quaternionf r = new Quaternionf().rotateY(-k);
        int fuelLeft = v.fuel, energyLeft = v.energy;
        List<Object[]> drops = new ArrayList<>();
        for (Part pt : v.parts) {
            Vector3f c = r.transform(new Vector3f(pt.off).add(0.5f, 0.5f, 0.5f));
            Block b = v.w.getBlockAt((int) Math.floor(v.x + c.x), (int) Math.round(v.y + c.y - 0.5), (int) Math.floor(v.z + c.z));
            boolean free = b.getType().isAir() || b.isLiquid() || b.getType().name().endsWith("GRASS") || b.getType() == Material.SNOW;
            if (free && (p == null || sv.life == null || !sv.life.denied(p, b.getLocation()))) {
                BlockData bd = pt.data.clone();
                if (bd instanceof org.bukkit.block.data.Directional dir && k != 0) try { dir.setFacing(rotate(dir.getFacing(), k)); } catch (Exception ignored) {}
                BlockFace face = rotate(pt.face, k);
                if (pt.id != null) SvItems.place(b, pt.id, face); else b.setBlockData(bd, false);
                if (pt.id != null && Machines.MACHINE.contains(pt.id)) {
                    Machines.M m = new Machines.M(pt.id, b.getWorld().getName(), b.getX(), b.getY(), b.getZ()); m.face = face;
                    if (pt.id.equals("motor")) { m.fuel = fuelLeft; fuelLeft = 0; }
                    if (pt.id.equals("battery")) { int put = Math.min(Machines.BAT_CAP, energyLeft); m.energy = put; energyLeft -= put; }
                    sv.machines.all.put(m.key(), m);
                }
            } else drops.add(new Object[]{pt, b.getLocation().add(0.5, 0.5, 0.5)});
        }
        if (!rs(v.w)) for (Object[] o : drops) { Part pt = (Part) o[0]; Location l = (Location) o[1];
            ItemStack it = pt.id != null ? SvItems.item(pt.id, 1) : new ItemStack(pt.data.getPlacementMaterial());
            if (it.getType() != Material.AIR) v.w.dropItemNaturally(l, it); }
        for (Part pt : v.parts) { if (pt.disp != null) pt.disp.remove(); if (pt.top != null) pt.top.remove(); }
        v.root.remove(); v.seatE.eject(); v.seatE.remove(); v.hit.remove();
        if (p != null) { p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5f, 1.4f); U.bar(p, "&e✔ Vozidlo rozloženo na bloky"); }
    }
    private static BlockFace rotate(BlockFace f, float k) {
        int steps = Math.floorMod(Math.round(k / (float) (Math.PI / 2)), 4);
        BlockFace[] ring = {BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH, BlockFace.EAST};
        for (int i = 0; i < 4; i++) if (ring[i] == f) return ring[(i + steps) % 4];
        return f;
    }
    public void shutdown() { for (V v : new ArrayList<>(all)) breakApart(v, null); }
}
