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
        final BlockData data; final String id; final Vector3f off;   // off = roh bloku vůči středu vozidla (ve směru a0)
        Display disp;
        Part(BlockData d, String id, Vector3f o) { data = d; this.id = id; off = o; }
    }
    static final class V {
        final UUID owner; World w; double x, y, z, vy; float a0, a, speed, spin;
        final List<Part> parts = new ArrayList<>();
        int motors, solars, batteries, wheels, fuel, energy, drills, props, wings, rotors, burners, sails, rockets; boolean steer; V leader; float dist;
        Vector3f seat; ItemDisplay root; ArmorStand seatE; Interaction hit;
        float w2, h; int tick;
        V(UUID o, World w) { owner = o; this.w = w; }
        Quaternionf rot() { return new Quaternionf().rotateY(-(a - a0)); }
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
        if (!sv.is(start.getWorld())) { U.bar(p, "&cTady vozidla stavět nejdou"); return; }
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
        int seats = 0, wheels = 0, motors = 0, solars = 0, bats = 0; boolean steer = false;
        for (Block b : blocks) {
            if (sv.life != null && sv.life.denied(p, b.getLocation()) && !p.hasPermission("squarestar.admin")) { U.bar(p, "&cČást stavby je v cizí rezidenci"); return; }
            String id = SvItems.blockId(b);
            if (id == null) continue;
            switch (id) { case "seat", "cockpit" -> seats++; case "wheel" -> wheels++; case "motor" -> motors++; case "solar" -> solars++; case "battery" -> bats++; case "steer" -> steer = true; default -> {} }
        }
        boolean coupler = blocks.stream().anyMatch(b -> "coupler".equals(SvItems.blockId(b)));
        if (seats == 0 && !coupler) { U.bar(p, "&cChybí &f💺 sedačka&c – bez ní vozidlo nemá kdo řídit (vagon potřebuje &f🔗 spojovač&c)"); return; }
        // střed vozidla
        double cx = 0, cz = 0; int minY = Integer.MAX_VALUE;
        for (Block b : blocks) { cx += b.getX() + 0.5; cz += b.getZ() + 0.5; minY = Math.min(minY, b.getY()); }
        cx /= blocks.size(); cz /= blocks.size();
        V v = new V(p.getUniqueId(), start.getWorld());
        v.x = cx; v.y = minY; v.z = cz;
        float yaw = Math.round(p.getLocation().getYaw() / 90f) * 90f;
        v.a0 = v.a = (float) Math.toRadians(yaw);
        v.wheels = wheels; v.motors = motors; v.solars = solars; v.batteries = bats; v.steer = steer;
        float maxX = 0, maxY = 0;
        for (Block b : blocks) {
            String id = SvItems.blockId(b);
            Machines.M m = sv.machines.at(b);
            if (m != null) { v.fuel += m.fuel; v.energy += m.energy; sv.machines.remove(m); }
            Vector3f off = new Vector3f((float) (b.getX() - cx), b.getY() - minY, (float) (b.getZ() - cz));
            Part pt = new Part(b.getBlockData(), id, off);
            if (id != null) switch (id) { case "drill" -> v.drills++; case "propeller" -> v.props++; case "wing" -> v.wings++; case "rotor" -> v.rotors++;
                case "burner" -> v.burners++; case "sail" -> v.sails++; case "rocket_engine" -> v.rockets++; default -> {} }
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
        for (Block b : blocks) b.setType(Material.AIR, false);
        v.w2 = maxX * 2; v.h = maxY;
        spawn(v); all.add(v);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.6f);
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, start.getLocation().add(0.5, 0.5, 0.5), 30, 1, 0.5, 1, 0.1);
        String miss = wheels == 0 && v.props + v.rotors + v.burners + v.rockets == 0 ? " &c(bez kol nepojede)" : motors + solars + bats == 0 ? " &c(chybí pohon: motor / solár / baterie)" : !steer ? " &e(bez signálovače nezatočí)" : "";
        if (v.leader != null) { U.bar(p, "&a✔ Vagon připojen &7(" + blocks.size() + " bloků) – pojede za vozidlem"); return; }
        U.bar(p, "&a✔ Vozidlo spojeno &7(" + blocks.size() + " bloků) – klikni na něj a nasedni" + miss);
    }
    private boolean ok(Block b) {
        Material t = b.getType();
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
            if ("wheel".equals(pt.id)) d = v.w.spawn(base, ItemDisplay.class, i -> i.setItemStack(model("wheel")));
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
    private static ItemStack model(String id) {
        ItemStack it = new ItemStack(Material.STICK); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); it.setItemMeta(m); return it;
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
                Quaternionf q = new Quaternionf(r).rotateY(-v.a0).rotateX(v.spin);
                t = new Transformation(c, q, new Vector3f(1, 1, 1), new Quaternionf());
            } else t = new Transformation(r.transform(new Vector3f(pt.off)), new Quaternionf(r), new Vector3f(1, 1, 1), new Quaternionf());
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
            boolean ground = supported(v);
            boolean fuelOk = v.fuel > 0;
            // létání
            boolean heli = v.rotors > 0 && power > 0, balloon = v.burners > 0 && v.sails >= 4 && fuelOk, rocket = v.rockets > 0 && fuelOk;
            boolean plane = v.props > 0 && v.wings > 0 && power > 0 && Math.abs(v.speed) > 0.3f;
            boolean flying = (heli || balloon || rocket || plane) && (!ground || up);
            float max = power == 0 && !balloon ? 0 : (v.wheels > 0 && ground) ? Math.min(0.55f, 0.12f + power * 0.012f) : !ground && (v.props > 0 || heli || balloon) ? Math.min(0.9f, 0.2f + power * 0.015f + v.props * 0.05f) : 0;
            if (v.props > 0 && power > 0 && ground) max = Math.max(max, Math.min(0.7f, 0.2f + v.props * 0.08f));   // rozjezd letadla po zemi
            float target = fw ? max : bw ? -max * 0.5f : 0;
            v.speed += Math.max(-0.03f, Math.min(0.03f, target - v.speed));
            if (Math.abs(v.speed) < 0.005f && target == 0) v.speed = 0;
            if (v.speed != 0) {
                if ("motor".equals(src)) { v.fuel = Math.max(0, v.fuel - v.motors); if (v.tick % 4 == 0) v.w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, v.x, v.y + v.h + 0.2, v.z, 1, 0.1, 0, 0.1, 0.01); }
                else if ("battery".equals(src) && v.tick % 2 == 0) v.energy = Math.max(0, v.energy - 1);
            }
            boolean turned = false;
            if (v.steer && (lt || rt) && Math.abs(v.speed) > 0.01f) {
                float da = (float) Math.toRadians(3.5) * (lt ? -1 : 1) * Math.signum(v.speed);
                if (!collides(v, v.x, v.y, v.z, v.a + da)) { v.a += da; turned = true; }
            }
            // pohyb vpřed + schod
            double nx = v.x - Math.sin(v.a) * v.speed, nz = v.z + Math.cos(v.a) * v.speed;
            if (v.speed != 0) {
                if (!collides(v, nx, v.y, nz, v.a)) { v.x = nx; v.z = nz; }
                else if (v.drills > 0 && v.speed > 0) { v.speed = Math.min(v.speed, 0.05f); if (v.tick % 6 == 0) drill(v, d); }
                else if (!collides(v, nx, v.y + 1.05, nz, v.a)) { v.x = nx; v.z = nz; v.y += 1.05; }
                else v.speed = 0;
            }
            // výška (vrtulník / balón / raketa / letadlo)
            if (flying) {
                double tv = 0;
                if (up) tv = rocket ? 0.6 : heli ? 0.18 : balloon ? 0.07 : plane ? 0.2 : 0;
                else if (dn) tv = -0.18;
                else if (plane && !heli && !balloon && !rocket) tv = -0.02;
                v.vy += Math.max(-0.05, Math.min(0.05, tv - v.vy));
                if (rocket && up) { v.fuel = Math.max(0, v.fuel - 4 * v.rockets); v.w.spawnParticle(Particle.FLAME, v.x, v.y - 0.3, v.z, 12, 0.3, 0.1, 0.3, 0.05); v.w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, v.x, v.y - 0.5, v.z, 2, 0.4, 0.1, 0.4, 0.01);
                    if (v.tick % 4 == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BLAZE_SHOOT, 0.7f, 0.5f); }
                if (balloon && (up || !ground)) { if (v.tick % 3 == 0) v.fuel = Math.max(0, v.fuel - v.burners); if (up && v.tick % 3 == 0) { v.w.spawnParticle(Particle.FLAME, v.x, v.y + 1, v.z, 4, 0.2, 0.2, 0.2, 0.01); v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ITEM_FIRECHARGE_USE, 0.3f, 0.6f); } }
                if (heli && v.tick % 5 == 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.ENTITY_BREEZE_IDLE_AIR, 0.5f, 0.6f);
                double ny = v.y + v.vy;
                if (!collides(v, v.x, ny, v.z, v.a)) v.y = ny; else v.vy = 0;
                if (rocket && v.y > Math.min(300, v.w.getMaxHeight() - 20)) { travel(v, d); continue; }
            }
            // gravitace
            else if (!supported(v)) { v.vy = Math.max(-1.5, v.vy - 0.08); double ny = v.y + v.vy;
                if (collides(v, v.x, ny, v.z, v.a)) { v.y = Math.floor(v.y + v.vy) + 1; v.vy = 0; } else v.y = ny; }
            else { v.vy = 0; v.y = Math.floor(v.y + 0.001); if (collides(v, v.x, v.y, v.z, v.a)) v.y += 1; }
            if (v.y < v.w.getMinHeight() - 5) { breakApart(v, null); continue; }
            // kola
            if (v.speed != 0) { v.spin += v.speed * 2.2f; if (v.tick % 6 == 0 && v.wheels > 0) v.w.playSound(new Location(v.w, v.x, v.y, v.z), Sound.BLOCK_GRINDSTONE_USE, 0.15f, 0.6f + Math.abs(v.speed)); }
            Location base = new Location(v.w, v.x, v.y, v.z);
            v.root.teleport(base, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            v.seatE.teleport(seatLoc(v), TeleportFlag.EntityState.RETAIN_PASSENGERS);
            v.hit.teleport(base);
            if (v.speed != 0 || turned) pose(v);
            if (d != null && v.tick % 10 == 0) {
                String fuel = v.motors + v.burners + v.rockets > 0 ? "&6⚙ palivo &f" + v.fuel / 20 + " s  " : "";
                String bat = v.batteries > 0 ? "&a🔋 &f" + v.energy + "/" + v.batteries * Machines.BAT_CAP + "  " : "";
                String sol = v.solars > 0 ? (day ? "&e☀ svítí  " : "&8☀ tma  ") : "";
                String warn = v.wheels == 0 ? "&cbez kol!" : power == 0 ? "&cžádný pohon!" : "";
                U.bar(d, fuel + bat + sol + "&b" + Math.round(Math.abs(v.speed) * 20 * 3.6) + " km/h " + warn);
            }
        }
    }
    /** raketa vyletěla z atmosféry → přistání na jiné planetě */
    private void travel(V v, Player d) {
        String to = v.w.getName().equals(SvSurvival.SURV) ? (v.rockets >= 3 ? SvSurvival.VENUS : SvSurvival.MOON) : SvSurvival.SURV;
        World tw; try { tw = sv.world(to); } catch (Exception e) { tw = null; }
        if (tw == null) { v.vy = 0; return; }
        Location pad = to.equals(SvSurvival.SURV) ? tw.getSpawnLocation() : SvSurvival.I.padOf(tw);
        List<Entity> riders = new ArrayList<>(v.seatE.getPassengers());
        for (Part pt : v.parts) pt.disp.remove(); v.root.remove(); v.seatE.eject(); v.seatE.remove(); v.hit.remove();
        v.w = tw; v.x = pad.getX() + 0.5; v.z = pad.getZ() + 0.5; v.y = pad.getY() + 60; v.vy = -0.4; v.speed = 0;
        spawn(v);
        for (Entity r : riders) { r.teleport(seatLoc(v)); Bukkit.getScheduler().runTaskLater(pl, () -> v.seatE.addPassenger(r), 2); }
        if (d != null) U.title(d, "&c🚀 " + (to.equals(SvSurvival.MOON) ? "Měsíc" : to.equals(SvSurvival.VENUS) ? "Venuše" : "Země"), "&7Přistávej: drž &fmezerník&7 pro brzdění");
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
        Quaternionf r = v.rot();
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
        int burn = SvItems.id(hand) != null && !SvItems.is(hand, "fuel_cell") ? 0 : hand.getType() == Material.COAL || hand.getType() == Material.CHARCOAL ? 20 * 40 : hand.getType() == Material.COAL_BLOCK ? 20 * 400 : hand.getType() == Material.BLAZE_ROD ? 20 * 60 : 0;
        if (hand.getType().name().equals("PAPER")) burn = 0;
        if (SvItems.is(hand, "fuel_cell")) burn = 20 * 120;
        if (burn > 0 && v.motors + v.burners + v.rockets > 0) {
            hand.setAmount(hand.getAmount() - 1); v.fuel += burn;
            p.playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.2f); U.bar(p, "&6⚙ Palivo: &f" + v.fuel / 20 + " s"); return;
        }
        if (v.seatE.getPassengers().isEmpty()) { v.seatE.addPassenger(p); U.bar(p, "&aW/S &7jízda  •  &aA/D &7zatáčení  •  &aShift &7vystoupit"); }
    }
    @EventHandler public void dismount(EntityDismountEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        for (V v : all) if (e.getDismounted() == v.seatE) { v.speed = 0; Bukkit.getScheduler().runTask(pl, () -> p.teleport(p.getLocation().add(0, 0.6, 0))); }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { for (V v : all) v.seatE.removePassenger(e.getPlayer()); }
    @EventHandler public void unload(ChunkUnloadEvent e) {
        for (V v : new ArrayList<>(all)) if (v.w == e.getWorld() && ((int) Math.floor(v.x) >> 4) == e.getChunk().getX() && ((int) Math.floor(v.z) >> 4) == e.getChunk().getZ()) breakApart(v, null);
    }

    // ---------------- rozložení zpět na bloky ----------------
    void breakApart(V v, Player p) {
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
                b.setBlockData(bd, false);
                if (pt.id != null && Machines.MACHINE.contains(pt.id)) {
                    Machines.M m = new Machines.M(pt.id, b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
                    if (pt.id.equals("motor")) { m.fuel = fuelLeft; fuelLeft = 0; }
                    if (pt.id.equals("battery")) { int put = Math.min(Machines.BAT_CAP, energyLeft); m.energy = put; energyLeft -= put; }
                    sv.machines.all.put(m.key(), m);
                }
            } else drops.add(new Object[]{pt, b.getLocation().add(0.5, 0.5, 0.5)});
        }
        for (Object[] o : drops) { Part pt = (Part) o[0]; Location l = (Location) o[1];
            ItemStack it = pt.id != null ? SvItems.item(pt.id, 1) : new ItemStack(pt.data.getPlacementMaterial());
            if (it.getType() != Material.AIR) v.w.dropItemNaturally(l, it); }
        for (Part pt : v.parts) if (pt.disp != null) pt.disp.remove();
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
