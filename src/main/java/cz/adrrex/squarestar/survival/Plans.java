package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Stavební plánek: hráč vybere stavbu, vidí její náhled a jedním klikem se postaví sama (kreativ zdarma, survival z dílů v inventáři).
 * Vozidla se rovnou spojí, takže stačí nasednout. Stavby jsou v resources/plany.txt, obrázky karet kreslí tools/web/karty.py.
 */
public final class Plans implements Listener {
    private record Cell(int r, int u, int f, String id, char face) { }
    private record Plan(String id, String name, String desc, String then, List<Cell> cells) { boolean vehicle() { return cells.stream().anyMatch(c -> c.id.equals("seat") || c.id.equals("cockpit")); } }
    private static final class Ghost { Plan plan; final List<ItemDisplay> d = new ArrayList<>(); Block at; BlockFace dir; boolean ok; }
    private static final Map<String, Plan> ALL = new LinkedHashMap<>();
    static {
        try (var in = Plans.class.getResourceAsStream("/plany.txt")) {
            Plan p = null;
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (l.isBlank() || l.startsWith("#")) continue;
                if (l.contains("|")) { String[] a = l.strip().split("\\|"); ALL.put(a[0], p = new Plan(a[0], a[1], a[2], a[3], new ArrayList<>())); continue; }
                String[] a = l.strip().split(" "); p.cells.add(new Cell(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]), a[3], a[4].charAt(0)));
            }
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    private final SquareStar pl; private final SvSurvival sv;
    private final Map<UUID, String> chosen = new HashMap<>();
    private final Map<UUID, Ghost> ghosts = new HashMap<>();
    private final Set<UUID> building = new HashSet<>();

    public Plans(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) aim(p); }, 40, 3);
    }

    // ---------------- výběr stavby ----------------
    /** /planek nebo rovnou /planek raketoplan */
    public void open(Player p, String[] a) { if (a.length > 0 && ALL.containsKey(a[0].toLowerCase(Locale.ROOT)) && SvBlocks.on(p.getWorld())) pick(p, ALL.get(a[0].toLowerCase(Locale.ROOT))); else menu(p); }
    public void menu(Player p) {
        if (!SvBlocks.on(p.getWorld())) { U.msg(p, "&7Plánek funguje v survivalu a na pozemku redstone týdne."); return; }
        List<Karty.Card> k = new ArrayList<>(); boolean free = p.getGameMode() == GameMode.CREATIVE;
        for (Plan a : ALL.values()) {
            StringBuilder tip = new StringBuilder("&7" + a.desc); int miss = 0;
            for (var e : need(a).entrySet()) { int have = free ? e.getValue() : Machines.count(p, e.getKey()); if (have < e.getValue()) miss++;
                tip.append(have >= e.getValue() ? "\n&a✔ &f" : "\n&c✘ &f").append(e.getValue()).append("× ").append(SvItems.DEF.get(e.getKey())[1]); if (!free) tip.append(" &8(máš ").append(have).append(")"); }
            k.add(new Karty.Card("p_" + a.id, a.name, free ? null : miss == 0 ? "&a&l✔" : null, tip.toString(), () -> pick(p, a)));
        }
        if (!Karty.open(pl, p, "&b&l📐 Co chceš postavit?", free ? "&7Vyber si a klikni na zem. Postaví se to samo a zdarma." : "&7Vyber si a klikni na zem. Díly se vezmou z inventáře.", k, List.of(), null)) {
            // Bedrock okna s kartami neumí: každé otevření přepne na další stavbu
            List<String> ids = new ArrayList<>(ALL.keySet()); pick(p, ALL.get(ids.get((ids.indexOf(chosen.get(p.getUniqueId())) + 1) % ids.size())));
        }
    }
    private void pick(Player p, Plan a) {
        chosen.put(p.getUniqueId(), a.id); drop(p);
        if (!SvItems.is(p.getInventory().getItemInMainHand(), "plan") && Machines.count(p, "plan") == 0) p.getInventory().addItem(SvItems.item("plan", 1));
        U.title(p, "&b" + a.name, "&7Koukni na zem a klikni pravým"); p.playSound(p, Sound.ITEM_BOOK_PAGE_TURN, 1f, 1.1f);
    }
    private static Map<String, Integer> need(Plan a) { Map<String, Integer> m = new LinkedHashMap<>(); for (Cell c : a.cells) m.merge(c.id, 1, Integer::sum); return m; }

    // ---------------- náhled ----------------
    private void aim(Player p) {
        String id = chosen.get(p.getUniqueId()); Ghost g = ghosts.get(p.getUniqueId());
        if (id == null || building.contains(p.getUniqueId()) || !SvBlocks.on(p.getWorld()) || !SvItems.is(p.getInventory().getItemInMainHand(), "plan")) { if (g != null) drop(p); return; }
        Block hit = p.getTargetBlockExact(12); if (hit == null) { if (g != null) drop(p); return; }
        Block at = open(hit) ? hit : hit.getRelative(BlockFace.UP); BlockFace dir = p.getFacing(); Plan a = ALL.get(id);
        boolean ok = why(p, a, at, dir) == null;
        if (g == null || g.plan != a) { drop(p); g = new Ghost(); g.plan = a; ghosts.put(p.getUniqueId(), g); }
        if (at.equals(g.at) && dir == g.dir && ok == g.ok && !g.d.isEmpty()) return;
        g.at = at; g.dir = dir; g.ok = ok; Color c = ok ? Color.fromRGB(0x55FF7A) : Color.fromRGB(0xFF4B3A);
        for (int i = 0; i < a.cells.size(); i++) {
            Cell q = a.cells.get(i); Location l = cell(at, dir, q).getLocation().add(0.5, 0.5, 0.5); Quaternionf r = new Quaternionf().rotateY(-SvBlocks.yaw(face(dir, q.face)));
            if (i >= g.d.size()) g.d.add(l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setPersistent(false); d.setVisibleByDefault(false); d.setItemStack(SvBlocks.model(q.id)); d.setGlowing(true); d.setTeleportDuration(2); d.setBrightness(new Display.Brightness(15, 15)); d.addScoreboardTag("ss_plan"); }));
            ItemDisplay d = g.d.get(i); d.teleport(l); d.setGlowColorOverride(c); d.setTransformation(new Transformation(new Vector3f(), r, new Vector3f(0.92f, 0.92f, 0.92f), new Quaternionf())); p.showEntity(pl, d);
        }
    }
    private void drop(Player p) { Ghost g = ghosts.remove(p.getUniqueId()); if (g != null) g.d.forEach(Entity::remove); }
    private static boolean open(Block b) { Material t = b.getType(); return t.isAir() || t != Material.WATER && t != Material.LAVA && b.isReplaceable(); }
    private static BlockFace right(BlockFace f) { return switch (f) { case SOUTH -> BlockFace.WEST; case WEST -> BlockFace.NORTH; case NORTH -> BlockFace.EAST; default -> BlockFace.SOUTH; }; }
    private static BlockFace face(BlockFace dir, char c) { return switch (c) { case 'B' -> dir.getOppositeFace(); case 'R' -> right(dir); case 'L' -> right(dir).getOppositeFace(); default -> dir; }; }
    private static Block cell(Block at, BlockFace dir, Cell c) { BlockFace r = right(dir); return at.getRelative(r.getModX() * c.r + dir.getModX() * c.f, c.u, r.getModZ() * c.r + dir.getModZ() * c.f); }
    /** proč to tady postavit nejde; null = jde */
    private String why(Player p, Plan a, Block at, BlockFace dir) {
        for (Cell c : a.cells) {
            Block b = cell(at, dir, c);
            if (b.getY() >= b.getWorld().getMaxHeight() || !open(b)) return "Není tu dost místa. Zkus to jinde nebo se otoč.";
            if (sv.life != null && sv.life.denied(p, b.getLocation())) return "Tady stavět nemůžeš, je to mimo tvůj pozemek.";
            if (!b.getWorld().getNearbyEntities(BoundingBox.of(b), e -> e instanceof LivingEntity && !(e instanceof ArmorStand s && s.isMarker())).isEmpty()) return "Někdo tam stojí. Ustup kousek dozadu.";
        }
        return null;
    }

    // ---------------- stavba ----------------
    @EventHandler(priority = EventPriority.LOW) public void use(PlayerInteractEvent e) {
        if (!SvItems.is(e.getItem(), "plan") || e.getAction() == Action.PHYSICAL) return;
        e.setCancelled(true); Player p = e.getPlayer(); if (e.getHand() != EquipmentSlot.HAND || building.contains(p.getUniqueId())) return;
        Ghost g = ghosts.get(p.getUniqueId());
        if (e.getAction().isLeftClick() || p.isSneaking() || chosen.get(p.getUniqueId()) == null) { menu(p); return; }
        if (g == null || g.at == null) { U.bar(p, "&b📐 Koukni na zem před sebou &8(Shift + klik = jiná stavba)"); return; }
        String no = why(p, g.plan, g.at, g.dir); if (no != null) { U.bar(p, "&c" + no); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.7f); return; }
        boolean free = p.getGameMode() == GameMode.CREATIVE; Map<String, Integer> need = need(g.plan);
        if (!free) {
            List<String> miss = new ArrayList<>(); for (var n : need.entrySet()) { int m = n.getValue() - Machines.count(p, n.getKey()); if (m > 0) miss.add("&f" + m + "× " + SvItems.DEF.get(n.getKey())[1]); }
            if (!miss.isEmpty()) { U.msg(p, "&cChybí ti díly:"); for (String s : miss) p.sendMessage(U.c("&8 • " + s)); U.msg(p, "&7Jak je vyrobit, najdeš v &e/recepty&7."); return; }
            need.forEach((k, n) -> Machines.take(p, k, n));
        }
        Plan a = g.plan; Block at = g.at; BlockFace dir = g.dir; drop(p); building.add(p.getUniqueId());
        List<Cell> order = new ArrayList<>(a.cells); order.sort(Comparator.comparingInt(Cell::u)); List<Block> done = new ArrayList<>();
        new org.bukkit.scheduler.BukkitRunnable() { int i = 0; @Override public void run() {
            if (i < order.size()) {
                Cell c = order.get(i++); Block b = cell(at, dir, c); BlockFace f = face(dir, c.face);
                if (!open(b)) { b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), SvItems.item(c.id, 1)); return; }
                SvItems.place(b, c.id, f); if (Machines.MACHINE.contains(c.id)) sv.machines.add(b, c.id, f); done.add(b);
                b.getWorld().playSound(b.getLocation(), Sound.BLOCK_COPPER_PLACE, 0.8f, 0.8f + i * 0.04f); b.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, b.getLocation().add(0.5, 0.5, 0.5), 6, 0.4, 0.4, 0.4, 0.02); return;
            }
            cancel(); building.remove(p.getUniqueId()); finish(p, a, done, free);
        } }.runTaskTimer(pl, 1, 3);
    }
    private void finish(Player p, Plan a, List<Block> done, boolean free) {
        if (done.isEmpty() || !p.isOnline()) return;
        if (a.vehicle()) Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline() && sv.vehicles.assemble(p, done, free ? 20 * 600 : 0)) tell(p, a, free); }, 12);
        else { if (free) for (Block b : done) { Machines.M m = sv.machines.at(b); if (m != null && m.type.equals("motor")) m.fuel = 20 * 600; } tell(p, a, free); }
    }
    private static void tell(Player p, Plan a, boolean free) {
        p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.3f); U.title(p, "&a✔ Hotovo", "&f" + a.name);
        U.msg(p, "&a✔ Hotovo: &f" + a.name); p.sendMessage(U.c("&8 • &f" + a.then));
        if (free) p.sendMessage(U.c("&8 • &7Palivo už je uvnitř.")); else p.sendMessage(U.c("&8 • &7Palivo: klikni na stavbu s &fuhlím&7 v ruce."));
        if (a.vehicle()) p.sendMessage(U.c("&8 • &7Rozložit zpátky: &fShift + klik s magnetem&7."));
    }

    @EventHandler public void world(PlayerChangedWorldEvent e) { drop(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { drop(e.getPlayer()); chosen.remove(e.getPlayer().getUniqueId()); }
    public void shutdown() { for (Ghost g : ghosts.values()) g.d.forEach(Entity::remove); ghosts.clear(); }
}
