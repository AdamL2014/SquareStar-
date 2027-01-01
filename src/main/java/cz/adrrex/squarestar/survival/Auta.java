package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * Auta do pravěkého parku: džíp a vyhlídkové auto pro 4 lidi. Ve světě je z auta uložený jen neviditelný stojan (s druhem a majitelem),
 * karoserie, kola, volant a sedačky se k němu vytvoří znovu po každém načtení. Jede se po skutečném povrchu: auto se naklání podle kol a vyjede schod.
 */
public final class Auta implements Listener {
    static Auta I; private static final String TAG = "ss_auto"; private static final NamespacedKey KIND = U.key("auto_druh"), OWN = U.key("auto_kdo"), YAW = U.key("auto_yaw");
    private static final float S = 1.6f, PX = S / 16; private static final double WB = 28.5 * PX;
    /** druh auta: měřítko kol, rozchod (pixely), sedadla {doprava, nahoru, dozadu}, rychlost, turbo, zrychlení, výška zvuku motoru, ovládání, korba */
    private record Typ(double wheel, double wide, double[][] seats, double max, double turbo, double acc, double pitch, double grip, boolean box) { }
    private static double[][] four(double y) { return new double[][]{{-4.1, y, 1}, {4.1, y, 1}, {-4.1, y, 10.7}, {4.1, y, 10.7}}; }
    static final Map<String, Typ> TYP = new LinkedHashMap<>();
    static {
        TYP.put("auto_dzip", new Typ(1, 8.5, four(6.9), .62, .92, .026, 1, 1, false)); TYP.put("auto_vyhlidka", new Typ(1, 8.5, four(6.9), .58, .82, .024, .95, 1, false));
        TYP.put("auto_sport", new Typ(1, 8.5, new double[][]{{-4.1, 5.2, 2}, {4.1, 5.2, 2}}, .86, 1.3, .036, 1.35, 1.25, false)); TYP.put("auto_pickup", new Typ(1, 8.5, new double[][]{{-4.1, 6.9, 1}, {4.1, 6.9, 1}}, .56, .84, .022, .85, .95, true));
        TYP.put("auto_bugina", new Typ(1.25, 9.25, new double[][]{{-3.7, 6.5, 2}, {3.7, 6.5, 2}}, .72, 1.05, .04, 1.2, 1.35, false)); TYP.put("auto_policie", new Typ(1, 8.5, four(6.2), .78, 1.15, .032, 1.1, 1.1, false));
        TYP.put("auto_taxi", new Typ(1, 8.5, four(6.2), .64, .95, .027, 1, 1.05, false)); TYP.put("auto_formule", new Typ(1, 9, new double[][]{{0, 3.7, 1}}, 1, 1.5, .034, 1.7, 1.15, false));
    }
    private static final NamespacedKey BOX = U.key("auto_korba");
    private static final class Korba implements InventoryHolder { Inventory inv; C c; @Override public Inventory getInventory() { return inv; } }
    private static final class C { ArmorStand root; ItemDisplay body, wheel; final ItemDisplay[] w = new ItemDisplay[4]; ArmorStand[] seat; Interaction hit; String kind; Typ k; Korba box; boolean siren; Trat rail; int free; UUID own; double x, y, z, vy, a, speed, pitch, roll, steer, spin; int t, horn, snd; boolean on, still; final Map<UUID, Block> lamp = new HashMap<>(); }
    private final SquareStar pl; private final SvSurvival sv; private final Map<UUID, C> all = new HashMap<>();
    Auta(SquareStar pl, SvSurvival sv) {
        I = this; this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, () -> { for (C c : new ArrayList<>(all.values())) tick(c); }, 40, 1);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (ArmorStand e : w.getEntitiesByClass(ArmorStand.class)) load(e); }, 45);
        kniha = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file()); Bukkit.getScheduler().runTaskTimer(pl, this::sweep, 100, 100); Bukkit.getScheduler().runTaskTimer(pl, () -> store(true), 200, 200);
    }
    // ---------------- vznik a zánik ----------------
    @EventHandler public void add(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { if (e.getEntity() instanceof ArmorStand a && a.getScoreboardTags().contains(TAG)) Bukkit.getScheduler().runTask(pl, () -> load(a)); }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { C c = all.get(e.getEntity().getUniqueId()); if (c != null) hide(c); }
    // ---------------- pojistka proti zdvojení ----------------
    /** Každé auto má číslo a v knize (auta.yml) poslední známé místo. Když server spadne, může na starém místě zůstat uložená kopie – podle knihy se pozná a smaže. */
    private static final NamespacedKey ID = U.key("auto_id"); private static final Set<String> DILY = Set.of("ss_autodil", "ss_autosed", "ss_autohit");
    private org.bukkit.configuration.file.YamlConfiguration kniha; private boolean dirty; private final Set<UUID> check = new HashSet<>();
    private java.io.File file() { return new java.io.File(pl.getDataFolder(), "auta.yml"); }
    private static String id(Entity a) { var d = a.getPersistentDataContainer(); String s = d.get(ID, PersistentDataType.STRING); if (s == null) d.set(ID, PersistentDataType.STRING, s = a.getUniqueId().toString()); return s; }
    private void note(C c) { if (check.contains(c.root.getUniqueId())) return; String v = c.root.getWorld().getName() + " " + ((int) Math.floor(c.x) >> 4) + " " + ((int) Math.floor(c.z) >> 4); if (!v.equals(kniha.getString(id(c.root)))) { kniha.set(id(c.root), v); dirty = true; } }
    private void store(boolean async) {
        if (!dirty) return; dirty = false; String t = kniha.saveToString(); Runnable r = () -> { synchronized (DILY) { try { java.nio.file.Files.writeString(file().toPath(), t); } catch (java.io.IOException e) { pl.getLogger().warning("auta.yml: " + e); } } };
        if (async) Bukkit.getScheduler().runTaskAsynchronously(pl, r); else r.run();
    }
    private static boolean part(Entity e) { for (String t : e.getScoreboardTags()) if (DILY.contains(t)) return true; return false; }
    private boolean known(Entity e) { for (C c : all.values()) { if (e == c.body || e == c.wheel || e == c.hit) return true; for (Entity q : c.w) if (q == e) return true; for (Entity q : c.seat) if (q == e) return true; } return false; }
    /** smaže díly, které k žádnému živému autu nepatří (zbyly po uspání kusu světa), a druhé kopie stejného auta */
    private void sweep() {
        for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) { for (Class<? extends Entity> k : List.of(ItemDisplay.class, ArmorStand.class, Interaction.class)) for (Entity e : w.getEntitiesByClass(k)) if (part(e) && !known(e)) { e.eject(); e.remove(); } }
        for (C c : new ArrayList<>(all.values())) if (c.root.isValid()) note(c);
    }
    /** true = tohle je jen stará kopie auta, které už stojí jinde */
    private boolean copy(ArmorStand a) {
        String id = id(a); for (C c : new ArrayList<>(all.values())) if (c.root != a && c.root.isValid() && id(c.root).equals(id)) { if (!check.contains(c.root.getUniqueId())) return true; drop(c); return false; }
        String v = kniha.getString(id); if (v == null) return false; String[] p = v.split(" "); World w = Bukkit.getWorld(p[0]); int x = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]); Location l = a.getLocation(); if (w == null || w == l.getWorld() && x == l.getBlockX() >> 4 && z == l.getBlockZ() >> 4) return false;
        // kniha říká jiné místo: podívej se tam, a teprve když tam auto opravdu je, tahle kopie zmizí
        check.add(a.getUniqueId()); w.getChunkAtAsync(x, z).thenAccept(ch -> { ch.addPluginChunkTicket(pl); Bukkit.getScheduler().runTaskLater(pl, () -> { boolean there = false; for (Entity e : ch.getEntities()) if (e != a && e.getScoreboardTags().contains(TAG) && id(e).equals(id)) there = true; C c = all.get(a.getUniqueId()); check.remove(a.getUniqueId()); if (there && a.isValid()) { if (c != null && c.root == a) drop(c); else a.remove(); } ch.removePluginChunkTicket(pl); }, 40); });
        return false;
    }
    private void drop(C c) { pl.getLogger().info("Smazana stara kopie auta " + id(c.root)); check.remove(c.root.getUniqueId()); hide(c); c.root.remove(); }
    private void load(ArmorStand a) {
        if (!a.isValid() || !a.getScoreboardTags().contains(TAG) || all.containsKey(a.getUniqueId())) return; var d = a.getPersistentDataContainer(); C c = new C(); c.root = a; c.kind = d.getOrDefault(KIND, PersistentDataType.STRING, "auto_dzip"); c.k = TYP.getOrDefault(c.kind, TYP.get("auto_dzip")); c.seat = new ArmorStand[c.k.seats.length]; if (copy(a)) { a.remove(); return; } for (Entity e : a.getPassengers()) if (part(e)) e.remove(); for (Entity e : a.getNearbyEntities(6, 4, 6)) if (part(e) && !known(e)) { e.eject(); e.remove(); }
        c.own = UUID.fromString(d.get(OWN, PersistentDataType.STRING)); c.a = d.getOrDefault(YAW, PersistentDataType.DOUBLE, 0.0);
        Location l = a.getLocation(); c.x = l.getX(); c.y = l.getY(); c.z = l.getZ(); all.put(a.getUniqueId(), c); c.body = part(c, c.kind + "_telo"); c.wheel = part(c, "auto_volant"); for (int i = 0; i < 4; i++) c.w[i] = part(c, "auto_kolo"); for (int i = 0; i < c.seat.length; i++) { c.seat[i] = stand(seatAt(c, i), false); c.seat[i].addScoreboardTag("ss_autosed"); }
        c.hit = l.getWorld().spawn(l, Interaction.class, i -> { i.setInteractionWidth(3.2f); i.setInteractionHeight(2.1f); i.setPersistent(false); i.setResponsive(true); i.addScoreboardTag("ss_autohit"); }); pose(c, 0);
    }
    private ItemDisplay part(C c, String m) { ItemDisplay d = c.root.getWorld().spawn(c.root.getLocation(), ItemDisplay.class, x -> { x.setItemStack(SvBlocks.model(m)); x.setPersistent(false); x.setViewRange(2.5f); x.setShadowRadius(0); x.addScoreboardTag("ss_autodil"); }); c.root.addPassenger(d); return d; }
    private static ArmorStand stand(Location l, boolean keep) { return l.getWorld().spawn(l, ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setGravity(false); s.setInvulnerable(true); s.setSilent(true); s.setBasePlate(false); s.setCanTick(false); s.setPersistent(keep); }); }
    private void hide(C c) { all.remove(c.root.getUniqueId()); for (Entity e : new Entity[]{c.body, c.wheel, c.hit}) if (e != null) e.remove(); if (c.box != null) { save(c.box); for (HumanEntity h : new ArrayList<>(c.box.inv.getViewers())) h.closeInventory(); } for (ItemDisplay w : c.w) if (w != null) w.remove(); for (int i = 0; i < c.seat.length; i++) { if (c.seat[i] != null) { c.seat[i].eject(); c.seat[i].remove(); } } dark(c); }
    private void remove(C c) { kniha.set(id(c.root), null); dirty = true; hide(c); c.root.remove(); }
    public void shutdown() { for (C c : new ArrayList<>(all.values())) { if (c.root.getWorld().getName().equals(SvSurvival.DINO)) { Player p = Bukkit.getPlayer(c.own); remove(c); if (p != null) back(p, c); } else { note(c); hide(c); } } store(false); }
    private void back(Player p, C c) { if (c.box != null) { for (ItemStack x : c.box.inv.getContents()) if (x != null) for (ItemStack y : p.getInventory().addItem(x).values()) p.getWorld().dropItem(p.getLocation(), y); c.box.inv.clear(); } for (ItemStack x : p.getInventory().addItem(SvItems.item(c.kind, 1)).values()) p.getWorld().dropItem(p.getLocation(), x); }

    @EventHandler(priority = EventPriority.HIGH) public void put(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return; String id = SvItems.id(e.getItem()); if (id == null || !TYP.containsKey(id)) return; e.setCancelled(true); Player p = e.getPlayer(); if (e.getAction() == Action.RIGHT_CLICK_AIR) { U.bar(p, "&7Klikni na zem a auto postavíš"); return; }
        if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&cAuto jezdí jen v survivalu"); return; } Location l = e.getClickedBlock().getLocation().add(.5, 1, .5); if (sv.life.denied(p, l)) { U.bar(p, "&c🏡 Tady stavět nemůžeš"); return; } if (all.values().stream().filter(c -> c.own.equals(p.getUniqueId())).count() >= 3) { U.bar(p, "&cVenku můžeš mít nejvýš 3 auta"); return; }
        double a = Math.toRadians(p.getYaw()); for (double f = -2.1; f <= 2.1; f += .6) for (double s = -.9; s <= .9; s += .9) for (int h = 0; h < 3; h++) { Block b = l.clone().add(-Math.sin(a) * f - Math.cos(a) * s, h == 0 ? .6 : h * .9, Math.cos(a) * f - Math.sin(a) * s).getBlock(); if (h > 0 && !b.isPassable()) { U.bar(p, "&cTady je na auto málo místa"); return; } }
        if (p.getGameMode() != GameMode.CREATIVE) e.getItem().setAmount(e.getItem().getAmount() - 1); p.swingMainHand(); ArmorStand r = l.getWorld().spawn(l, ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setGravity(false); s.setInvulnerable(true); s.setSilent(true); s.setBasePlate(false); s.setCanTick(false); s.setPersistent(true); s.addScoreboardTag(TAG);
            var d = s.getPersistentDataContainer(); d.set(KIND, PersistentDataType.STRING, id); d.set(OWN, PersistentDataType.STRING, p.getUniqueId().toString()); d.set(YAW, PersistentDataType.DOUBLE, a); }); load(r);
        l.getWorld().playSound(l, Sound.BLOCK_ANVIL_PLACE, .4f, .7f); U.msg(p, "&a🚙 Auto stojí! &7Pravý klik = nasedneš, &fWSAD &7= jízda, &fCtrl &7= turbo, &fmezerník &7= klakson, &fShift + klik &7= schováš si ho zpátky");
    }
    // ---------------- korba ----------------
    private static Korba box(C c) {
        if (c.box != null) return c.box; Korba b = new Korba(); b.c = c; b.inv = Bukkit.createInventory(b, 27, U.c("&8🛻 Korba pickupu")); byte[] d = c.root.getPersistentDataContainer().get(BOX, PersistentDataType.BYTE_ARRAY);
        if (d != null) try { b.inv.setContents(ItemStack.deserializeItemsFromBytes(d)); } catch (Exception e) { Bukkit.getLogger().warning("Korba: " + e); } return c.box = b;
    }
    private static void save(Korba b) { if (b.c.root.isValid()) b.c.root.getPersistentDataContainer().set(BOX, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(b.inv.getContents())); }
    private void open(Player p, C c) { p.openInventory(box(c).inv); c.root.getWorld().playSound(c.root.getLocation(), Sound.BLOCK_BARREL_OPEN, .8f, .8f); }
    private void later(Inventory v) { if (v.getHolder(false) instanceof Korba b) Bukkit.getScheduler().runTask(pl, () -> save(b)); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void boxClick(org.bukkit.event.inventory.InventoryClickEvent e) { later(e.getView().getTopInventory()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void boxDrag(org.bukkit.event.inventory.InventoryDragEvent e) { later(e.getView().getTopInventory()); }
    @EventHandler public void boxClose(org.bukkit.event.inventory.InventoryCloseEvent e) { if (e.getInventory().getHolder(false) instanceof Korba b) { save(b); e.getPlayer().getWorld().playSound(e.getPlayer().getLocation(), Sound.BLOCK_BARREL_CLOSE, .8f, .8f); } }
    private C of(Entity h) { for (C c : all.values()) if (c.hit == h) return c; return null; }
    @EventHandler(priority = EventPriority.HIGH) public void enter(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Interaction h) || !h.getScoreboardTags().contains("ss_autohit")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); C c = of(h); if (c == null || p.isInsideVehicle()) return; boolean mine = c.own.equals(p.getUniqueId()) || SvLife.bypass(p);
        if (p.isSneaking()) { if (!mine) { U.bar(p, "&7Schovat auto může jen majitel"); return; } for (ArmorStand s : c.seat) if (!s.getPassengers().isEmpty()) { U.bar(p, "&7V autě ještě někdo sedí"); return; } if (c.k.box && !box(c).inv.isEmpty()) { U.bar(p, "&eNejdřív vyprázdni korbu &7(klikni na auto zezadu)"); return; } remove(c); back(p, c); p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, .7f); return; }
        if (c.k.box) { double dx = p.getX() - c.x, dz = p.getZ() - c.z, f = -Math.sin(c.a) * dx + Math.cos(c.a) * dz; if (f < -1.1) { Player o = Bukkit.getPlayer(c.own); if (mine || o != null && pl.friends.are(p, o)) open(p, c); else U.bar(p, "&7Do korby může jen majitel a jeho přátelé"); return; } }
        Player o = Bukkit.getPlayer(c.own); boolean drive = mine || o != null && pl.friends.are(p, o); for (int i = drive ? 0 : 1; i < c.seat.length; i++) if (c.seat[i].getPassengers().isEmpty()) { c.seat[i].addPassenger(p); p.setRotation((float) Math.toDegrees(c.a), 5); if (i == 0) { c.on = true; c.snd = 24; Zvuk.at(p.getLocation(), "park.start", SoundCategory.NEUTRAL, .9f, 1, 26, null); } U.bar(p, i == 0 ? "&fWSAD &7= jízda  &8•  &fCtrl &7= turbo  &8•  &fmezerník &7= klakson  &8•  &fShift &7= vystoupit" : "&7Jedeš jako spolujezdec  &8•  &fShift &7= vystoupit"); return; }
        U.bar(p, drive ? "&7Auto je plné" : "&7Místo vzadu je plné a řídit může jen majitel a jeho přátelé");
    }
    @EventHandler public void hitCar(EntityDamageByEntityEvent e) { if (e.getEntity() instanceof Interaction h && h.getScoreboardTags().contains("ss_autohit")) e.setCancelled(true); }
    @EventHandler public void exit(EntityDismountEvent e) {
        if (!(e.getDismounted() instanceof ArmorStand s) || !s.getScoreboardTags().contains("ss_autosed") || !(e.getEntity() instanceof Player p)) return; C c = null; for (C q : all.values()) for (ArmorStand x : q.seat) if (x == s) c = q; if (c == null) return; C f = c; Block l = c.lamp.remove(p.getUniqueId()); if (l != null) p.sendBlockChange(l.getLocation(), l.getBlockData()); if (c.seat[0] == s) { c.on = false; save(c); }
        World w = s.getWorld(); Bukkit.getScheduler().runTask(pl, () -> { if (!p.isValid() || p.isDead() || p.isInsideVehicle() || p.getWorld() != w || p.getLocation().distanceSquared(new Location(w, f.x, f.y, f.z)) > 16) return;
            for (double[] o : new double[][]{{1.8, 0}, {-1.8, 0}, {1.8, -1.5}, {-1.8, -1.5}, {0, -3.2}, {0, 3.2}}) for (double h = 0; h < 2; h += .5) { Location t = at(f, o[0], o[1]).add(0, h + .05, 0); t.setYaw(p.getYaw()); t.setPitch(p.getPitch()); if (!p.collidesAt(t) && t.getBlock().isPassable()) { p.teleport(t); p.setFallDistance(0); return; } } });
    }
    /** z výpravy si majitel auto automaticky odveze */
    @EventHandler public void left(PlayerChangedWorldEvent e) { if (e.getFrom().getName().equals(SvSurvival.DINO)) take(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { Player p = e.getPlayer(); if (p.getVehicle() != null && p.getVehicle().getScoreboardTags().contains("ss_autosed")) p.leaveVehicle(); if (p.getWorld().getName().equals(SvSurvival.DINO)) take(p); }
    private void take(Player p) { for (C c : new ArrayList<>(all.values())) if (c.own.equals(p.getUniqueId()) && c.root.getWorld().getName().equals(SvSurvival.DINO)) { remove(c); back(p, c); U.msg(p, "&7🚙 Auto z pravěku máš zpátky v inventáři."); } }
    private static void save(C c) { c.root.getPersistentDataContainer().set(YAW, PersistentDataType.DOUBLE, c.a); }

    // ---------------- jízda ----------------
    /** místo u auta: s = doprava, f = dopředu (bloky) */
    private static Location at(C c, double s, double f) { return new Location(c.root.getWorld(), c.x - Math.sin(c.a) * f - Math.cos(c.a) * s, c.y, c.z + Math.cos(c.a) * f - Math.sin(c.a) * s); }
    private static double hw(C c) { return c.k.wide * PX; }
    /** výška povrchu pod kolem; NaN = stojí tam moc vysoká překážka */
    private static double ground(World w, double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z); if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        for (int by = (int) Math.floor(y + 1.6); by > y - 4; by--) { Block b = w.getBlockAt(bx, by, bz); if (b.isPassable()) continue; double top = by; for (BoundingBox q : b.getCollisionShape().getBoundingBoxes()) if (x - bx >= q.getMinX() - .01 && x - bx <= q.getMaxX() + .01 && z - bz >= q.getMinZ() - .01 && z - bz <= q.getMaxZ() + .01) top = Math.max(top, by + q.getMaxY()); if (top == by) continue; return top > y + 1.12 ? Double.NaN : top; }
        return y - 4;
    }
    private static boolean solid(Location l) { Block b = l.getBlock(); return !b.isPassable() && !Tag.LEAVES.isTagged(b.getType()); }
    /** {vpředu, vzadu, vlevo, vpravo} nebo null = tudy auto neprojede */
    private static double[] fits(C c) {
        double[] h = new double[4]; for (int i = 0; i < 4; i++) { Location l = at(c, i % 2 == 0 ? hw(c) : -hw(c), i < 2 ? WB / 2 : -WB / 2); h[i] = ground(l.getWorld(), l.getX(), c.y, l.getZ()); if (Double.isNaN(h[i])) return null; }
        double top = Math.max(c.y, Math.max(Math.max(h[0], h[1]), Math.max(h[2], h[3])) - .5); for (double f : new double[]{2.35, -2.35, 0}) for (double s : new double[]{-.95, 0, .95}) for (double y : new double[]{1.25, 1.95}) { Location l = at(c, s, f); l.setY(top + y); if (y > 1.5 && c.k.seats[0][1] < 5.5 && f != 0) continue; if (solid(l)) return null; }
        return new double[]{Math.max(h[0], h[1]), Math.max(h[2], h[3]), Math.max(h[1], h[3]), Math.max(h[0], h[2])};
    }
    // ---------------- směrovač: auto jede samo po koleji ----------------
    /** kde na koleji je přední náprava, odkud jede zadní a kolik ještě stojí na zastávce */
    private static final class Trat { Block b; int in, out, wait, turn; double t, ex, ez, sx, sz; Block done; final ArrayDeque<double[]> path = new ArrayDeque<>(); }
    private static double[] on(Block b, int in, int out, double t) { double x0 = .5 + .5 * Kolej.DX[in], z0 = .5 + .5 * Kolej.DZ[in], x1 = .5 + .5 * Kolej.DX[out], z1 = .5 + .5 * Kolej.DZ[out], u = 1 - t; return new double[]{b.getX() + u * u * x0 + u * t + t * t * x1, b.getZ() + u * u * z0 + u * t + t * t * z1}; }
    private static Block under(C c, double f) { Location l = at(c, 0, f); for (int i = 1; i >= -2; i--) { Block b = l.getWorld().getBlockAt(l.getBlockX(), (int) Math.floor(c.y + .1) - 1 + i, l.getBlockZ()); if (Kolej.at(b) != null) return b; } return null; }
    private static boolean crew(C c) { for (ArmorStand s : c.seat) if (!s.getPassengers().isEmpty()) return true; return false; }
    /** true = auto teď vede kolej */
    private boolean guided(C c, Player d) {
        if (!c.kind.equals("auto_dzip") && !c.kind.equals("auto_vyhlidka") || !crew(c)) { c.rail = null; return false; }
        if (c.rail == null) {
            if (c.t % 5 != 0 || c.vy != 0) return false; Block b = under(c, WB / 2); if (b == null) b = under(c, 0); if (b == null) { c.free = 0; return false; } if (c.free > 0) return false;
            int[] s = Kolej.at(b); if (s[1] == 0) { if (c.t % 40 == 0) { Kolej.net(b); if (d != null) U.bar(d, "&7⚡ Směrovač nemá proud. Připoj k němu redstone nebo točící se stroj."); } return false; }
            double fx = -Math.sin(c.a), fz = Math.cos(c.a); int out = -1; double best = .5; for (int e : Kolej.ENDS[s[0]]) { double q = fx * Kolej.DX[e] + fz * Kolej.DZ[e]; if (q > best) { best = q; out = e; } } if (out < 0) return false;
            Trat r = new Trat(); r.b = b; r.out = out; r.in = other(s[0], out); Location f = at(c, 0, WB / 2); double px = f.getX() - b.getX(), pz = f.getZ() - b.getZ(); r.t = Math.max(0, Math.min(1, Kolej.DX[out] != 0 ? (Kolej.DX[out] > 0 ? px : 1 - px) : (Kolej.DZ[out] > 0 ? pz : 1 - pz)));
            double[] q = on(b, r.in, r.out, r.t); r.ex = f.getX() - q[0]; r.ez = f.getZ() - q[1]; if (Math.hypot(r.ex, r.ez) > 2.2) return false; for (int i = 20; i >= 0; i--) { Location l = at(c, 0, WB / 2 - i * WB / 18); r.path.addLast(new double[]{l.getX(), l.getZ()}); } c.rail = r;
            c.root.getWorld().playSound(c.root.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, .6f, 1.7f); if (d != null) U.bar(d, "&a⚡ Auto řídí směrovač &8• &fS &7= brzda &8• &fpodrž A nebo D &7= převezmeš řízení"); return true;
        }
        if (d != null) { var in = d.getCurrentInput(); boolean cross = Kolej.ENDS[Kolej.at(c.rail.b) == null ? 0 : Kolej.at(c.rail.b)[0]].length > 2; c.rail.turn = in.isLeft() ? 3 : in.isRight() ? 1 : 0; c.free = !cross && (in.isLeft() || in.isRight()) && !in.isForward() ? c.free + 1 : 0; if (c.free > 24) { c.rail = null; U.bar(d, "&e🖐 Řídíš sám &7(zpátky na kolej = sjeď z ní a znovu najeď)"); return false; } }
        return true;
    }
    private static int other(int shape, int side) { if (shape == 6) return (side + 2) % 4; for (int e : Kolej.ENDS[shape]) if (e != side) return e; return (side + 2) % 4; }
    /** rychlost na koleji: rozjezd, brzdění před zatáčkou, zastávkou a koncem trati */
    private void cruise(C c, Player d) {
        Trat r = c.rail; int[] s = Kolej.at(r.b); if (s == null) { c.rail = null; return; } double max = .3; Block b = r.b; int in = r.in, out = r.out; double dist = 1 - r.t; if (s[1] == 0) max = 0;
        for (int i = 0; i < 6 && max > 0; i++) { int[] q = Kolej.at(b); if (q == null) break; if (q[0] > 1 && q[0] < 6 && i < 3) max = Math.min(max, .17); if (q[2] == 1 && !b.equals(r.done)) { if (i == 0 && r.t > .5) { r.done = b; r.wait = 120; c.root.getWorld().playSound(c.root.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, .8f, 1.2f); } else max = Math.min(max, .05 + .05 * (dist + i)); }
            Block n = Kolej.next(b, out); int[] ns = n == null ? null : Kolej.at(n); if (ns == null || !Kolej.has(ns[0], (out + 2) % 4)) { max = Math.min(max, Math.max(0, (dist + i - .4) * .07)); break; } in = (out + 2) % 4; b = n; out = other(ns[0], in); }
        if (d != null && d.getCurrentInput().isBackward()) max = 0; if (r.wait > 0) { r.wait--; max = 0; } c.speed += Math.max(-.03, Math.min(.007, max - c.speed)); if (c.speed < .004 && max < .004) c.speed = 0; c.steer *= .8; if (c.t % 60 == 0) Kolej.net(r.b);
    }
    private static Trat copy(Trat r) { Trat q = new Trat(); q.b = r.b; q.in = r.in; q.out = r.out; q.t = r.t; q.ex = r.ex; q.ez = r.ez; q.wait = r.wait; q.turn = r.turn; q.done = r.done; q.path.addAll(r.path); return q; }
    private void along(C c) {
        Trat r = c.rail; r.t += c.speed / (r.in % 2 == r.out % 2 ? 1 : .81); while (r.t >= 1) { Block n = Kolej.next(r.b, r.out); int[] s = n == null ? null : Kolej.at(n); int in = (r.out + 2) % 4; if (s == null || !Kolej.has(s[0], in)) { r.t = 1; c.speed = 0; break; }
            r.t -= 1; int out = other(s[0], in); if (s[0] == 6) { int w = (r.out + r.turn) % 4; boolean ok = Kolej.next(n, w) != null; if (!ok) for (int k : new int[]{0, 1, 3}) if (Kolej.next(n, (r.out + k) % 4) != null) { w = (r.out + k) % 4; break; } out = w; } r.b = n; r.in = in; r.out = out; if (!n.equals(r.done) && s[2] == 0 && r.wait == 0) r.done = null; }
        r.ex *= .93; r.ez *= .93; double[] f = on(r.b, r.in, r.out, r.t); f[0] += r.ex; f[1] += r.ez; double[] l = r.path.peekLast(); if (l == null || Math.hypot(l[0] - f[0], l[1] - f[1]) > .04) r.path.addLast(f); double[] back = r.path.peekFirst();
        for (var it = r.path.descendingIterator(); it.hasNext(); ) { double[] q = it.next(); if (Math.hypot(q[0] - f[0], q[1] - f[1]) >= WB) { back = q; break; } } while (r.path.size() > 160) r.path.pollFirst();
        double dx = f[0] - back[0], dz = f[1] - back[1], a = Math.atan2(-dx, dz), da = Math.IEEEremainder(a - c.a, Math.PI * 2); c.a += da; c.steer += (Math.max(-.5, Math.min(.5, da * 9)) - c.steer) * .2; double L = Math.hypot(dx, dz); if (L < .01) return; c.x = f[0] - dx / L * WB / 2; c.z = f[1] - dz / L * WB / 2;
    }
    private void tick(C c) {
        if (!c.root.isValid()) { hide(c); return; } Player d = !c.seat[0].getPassengers().isEmpty() && c.seat[0].getPassengers().get(0) instanceof Player q ? q : null; c.t++; boolean rail = guided(c, d); if (rail) { cruise(c, d); rail = c.rail != null; } if (!rail && d == null && Math.abs(c.speed) < .004 && c.still) { c.speed = 0; return; }
        boolean fw = false, bw = false, l = false, r = false, turbo = false, jump = false; if (d != null && !rail) { var in = d.getCurrentInput(); fw = in.isForward(); bw = in.isBackward(); l = in.isLeft(); r = in.isRight(); jump = in.isJump(); turbo = in.isSprint(); }
        World w = c.root.getWorld(); boolean water = new Location(w, c.x, c.y + .7, c.z).getBlock().isLiquid(), air = c.vy < -.05; double max = (turbo ? c.k.turbo : c.k.max) * (water ? .22 : 1), was = c.speed;
        if (!air && !rail) { if (fw) c.speed += c.speed < 0 ? .045 : (max - c.speed) * c.k.acc * (turbo ? 1.3 : 1); else if (bw) c.speed = c.speed > .02 ? c.speed - .05 : Math.max(-.24, c.speed - .012); else c.speed *= .965; if (d == null) c.speed *= .9; if (c.speed > max) c.speed += (max - c.speed) * .1; if (Math.abs(c.speed) < .003) c.speed = 0; if (bw && was > .45 && c.t - c.horn > 16) { c.horn = c.t; Zvuk.at(c.root.getLocation(), "park.brzda", SoundCategory.NEUTRAL, .6f, 1, 26, null); } }
        double want = (r ? 1 : 0) - (l ? 1 : 0); if (!rail) c.steer += (want * .56 * c.k.grip / (1 + 1.5 * Math.abs(c.speed)) - c.steer) * .28; if (Math.abs(c.steer) < .002) c.steer = 0;
        double ox = c.x, oy = c.y, oz = c.z, oa = c.a; double[] h = fits(c); double fy = h == null ? c.y : (h[0] + h[1]) / 2;
        if (c.speed != 0) { Trat keep = rail ? copy(c.rail) : null; if (rail) along(c); else { c.a += c.speed / WB * Math.tan(c.steer); c.x -= Math.sin(c.a) * c.speed; c.z += Math.cos(c.a) * c.speed; } double[] n = fits(c);
            if (n == null && h != null) { c.x = ox; c.z = oz; c.a = oa; if (rail) { c.rail = keep; c.rail.wait = 20; c.speed = 0; } if (Math.abs(c.speed) > .3) { w.playSound(c.root.getLocation(), Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, .7f, .7f); w.spawnParticle(Particle.CRIT, at(c, 0, Math.signum(c.speed) * 2.5).add(0, .8, 0), 14, .5, .3, .5, .2); } c.speed *= -.25; if (Math.abs(c.speed) < .03) c.speed = 0; } else if (n != null) { h = n; fy = (n[0] + n[1]) / 2; } }
        c.spin = (c.spin + (c.speed) / (4.2 * PX * c.k.wheel)) % (Math.PI * 2);
        if (c.y > fy + .06) { c.vy = Math.max(-1.2, c.vy - .055); if (water) c.vy = Math.max(c.vy, -.08); c.y = Math.max(fy, c.y + c.vy); if (c.y == fy) { if (c.vy < -.45) { w.playSound(c.root.getLocation(), Sound.ENTITY_IRON_GOLEM_STEP, 1, .5f); w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at(c, 0, 0), 8, .8, .1, .8, .01); } c.vy = 0; } } else { c.vy = 0; c.y += (fy - c.y) * .45; if (Math.abs(fy - c.y) < .01) c.y = fy; }
        double tp = h == null || c.vy < -.05 ? c.pitch * .98 : Math.atan2(h[0] - h[1], WB), tr = h == null || c.vy < -.05 ? c.roll * .98 : Math.atan2(h[2] - h[3], hw(c) * 2); c.pitch += (Math.max(-.6, Math.min(.6, tp)) + (was - c.speed) * -.9 - c.pitch) * .3; c.roll += (Math.max(-.45, Math.min(.45, tr)) + c.steer * c.speed * .22 - c.roll) * .3;
        boolean moved = Math.abs(ox - c.x) + Math.abs(oy - c.y) + Math.abs(oz - c.z) + Math.abs(oa - c.a) > 1e-4; c.still = !moved && Math.abs(c.pitch - tp) < .004 && Math.abs(c.roll - tr) < .004; if (c.still && c.speed == 0 && d == null) save(c);
        if (moved) { c.root.teleport(new Location(w, c.x, c.y, c.z), TeleportFlag.EntityState.RETAIN_PASSENGERS); c.hit.teleport(new Location(w, c.x, c.y, c.z)); } for (int i = 0; i < c.seat.length; i++) if (moved || c.t % 20 == 0) c.seat[i].teleport(seatAt(c, i), TeleportFlag.EntityState.RETAIN_PASSENGERS); if (moved || !c.still || c.steer != 0 || c.t % 40 == 0) pose(c, 3);
        if (c.siren && c.t % 4 == 0) siren(c, d); if (rail && c.t % 8 == 0) for (ArmorStand q : c.seat) for (Entity e : q.getPassengers()) if (e instanceof Player p && c.free == 0) U.bar(p, c.rail.wait > 20 ? "&e🚏 Zastávka &7– za " + (c.rail.wait / 20 + 1) + " s jedeme dál" : Kolej.at(c.rail.b) != null && Kolej.at(c.rail.b)[1] == 0 ? "&c⚡ Směrovač nemá proud &8• &7podrž &fA&7/&fD &7= řídíš sám" : "&a⚡ Vede tě směrovač  &b" + Math.round(c.speed * 72) + " km/h" + (q == c.seat[0] ? "  &8• &7podrž &fA&7/&fD &7= řídíš sám" : ""));
        if (d == null) return; if (rail) { if (c.t % 4 == 0) shine(c); return; } if (jump && c.kind.equals("auto_policie")) { if (c.t - c.horn > 14) { c.horn = c.t; c.siren = !c.siren; U.bar(d, c.siren ? "&9🚨 Siréna zapnutá" : "&7Siréna vypnutá"); } } else if (jump && c.t - c.horn > 14) { c.horn = c.t; Zvuk.at(c.root.getLocation(), "park.klakson", SoundCategory.NEUTRAL, 1, 1, 60, Sound.EVENT_RAID_HORN); }
        if (--c.snd <= 0) { c.snd = 18; boolean go = Math.abs(c.speed) > .06; for (Player o : w.getPlayers()) if (o.getLocation().distanceSquared(c.root.getLocation()) < 40 * 40 && !Ranks.bedrock(o)) o.playSound(c.root, go ? "squarestar:park.jizda" : "squarestar:park.motor", SoundCategory.NEUTRAL, go ? .75f : .5f, (float) Math.min(2, c.k.pitch * (go ? .72 + Math.abs(c.speed) * .55 : 1))); }
        if (Math.abs(c.speed) > .2 && c.t % 3 == 0 && !water && c.vy == 0) { Block g = new Location(w, c.x, c.y - .3, c.z).getBlock(); if (g.getType().isSolid()) for (double s : new double[]{hw(c), -hw(c)}) w.spawnParticle(Particle.BLOCK, at(c, s, -WB / 2).add(0, .1, 0), 3, .12, .05, .12, 0, g.getBlockData()); } if (c.t % 5 == 0) w.spawnParticle(Particle.SMOKE, at(c, -.9, -2.4).add(0, .35, 0), 1, .02, .02, .02, .01);
        if (Math.abs(c.speed) > .22) ram(c, d); if (c.t % 4 == 0) { shine(c); if (c.t % 8 == 0) U.bar(d, "&b" + Math.round(Math.abs(c.speed) * 72) + " km/h" + (turbo && fw ? "  &6🔥 turbo" : "")); }
    }
    /** majáky a siréna policejního auta */
    private void siren(C c, Player d) {
        if (d == null) { c.siren = false; return; } boolean l = c.t % 16 < 8; Location q = at(c, l ? .45 : -.45, .1).add(0, 2.35, 0); q.getWorld().spawnParticle(Particle.DUST, q, 6, .1, .05, .1, 0, new Particle.DustOptions(l ? Color.fromRGB(0xFF3030) : Color.fromRGB(0x3070FF), 1.5f));
        if (c.t % 40 == 0) for (Player o : q.getWorld().getPlayers()) if (o.getLocation().distanceSquared(q) < 45 * 45 && !Ranks.bedrock(o)) o.playSound(c.root, "squarestar:park.sirena", SoundCategory.NEUTRAL, .7f, 1.25f);
    }
    private void ram(C c, Player d) {
        double v = Math.abs(c.speed); Location n = at(c, 0, Math.signum(c.speed) * 2).add(0, .7, 0); for (Entity e : n.getWorld().getNearbyEntities(n, 1.3, 1.1, 1.3)) { if (!(e instanceof LivingEntity m) || m instanceof ArmorStand || m.isInsideVehicle() || m.isDead() || m instanceof Player p && p.getGameMode() == GameMode.SPECTATOR || m.getNoDamageTicks() > 8) continue;
            String k = Dino.kind(m); boolean big = "d_trex".equals(k) || "d_brachio".equals(k); if (SvArms.foe(d, m) && !m.getScoreboardTags().contains("ss_tame") && (m instanceof Enemy || k != null || !sv.life.denied(d, m.getLocation()))) SvArms.hit(d, m, v * 13); m.setNoDamageTicks(14); if (!big) m.setVelocity(new Vector(-Math.sin(c.a), 0, Math.cos(c.a)).multiply(c.speed * 1.5).setY(.32)); c.speed *= big ? -.3 : .8; n.getWorld().playSound(n, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, .8f, .7f); }
    }
    /** světlomety: posádka vidí před autem světlo (ve světě se nic nemění) */
    private void shine(C c) {
        World w = c.root.getWorld(); long t = w.getTime() % 24000; Location l = at(c, 0, 5.5).add(0, 1, 0); boolean dark = t > 12600 && t < 23400 || l.getBlock().getLightFromSky() < 6; Block b = l.getBlock(); if (!b.getType().isAir()) b = at(c, 0, 3).add(0, 1.2, 0).getBlock(); boolean ok = dark && b.getType().isAir();
        for (ArmorStand s : c.seat) for (Entity e : s.getPassengers()) if (e instanceof Player p) { Block o = c.lamp.get(p.getUniqueId()); if (ok && b.equals(o)) continue; if (o != null) { p.sendBlockChange(o.getLocation(), o.getBlockData()); c.lamp.remove(p.getUniqueId()); } if (ok) { p.sendBlockChange(b.getLocation(), Material.LIGHT.createBlockData()); c.lamp.put(p.getUniqueId(), b); } }
    }
    private void dark(C c) { for (var e : c.lamp.entrySet()) { Player p = Bukkit.getPlayer(e.getKey()); if (p != null && p.getWorld() == e.getValue().getWorld()) p.sendBlockChange(e.getValue().getLocation(), e.getValue().getBlockData()); } c.lamp.clear(); }

    // ---------------- vzhled ----------------
    private static Quaternionf rot(C c) { return new Quaternionf().rotateY((float) -c.a).rotateX((float) -c.pitch).rotateZ((float) c.roll); }
    /** bod modelu (pixely, předek = -z) ve světě vůči stojanu; ItemDisplay kreslí model otočený, proto minus u X a Z */
    private static Vector3f pt(Quaternionf q, double x, double y, double z) { return q.transform(new Vector3f((float) (-x * PX), (float) (y * PX), (float) (-z * PX))); }
    private static Location seatAt(C c, int i) { double[] m = c.k.seats[i]; Vector3f v = pt(rot(c), m[0], m[1], m[2]); return new Location(c.root.getWorld(), c.x + v.x, c.y + v.y, c.z + v.z, (float) Math.toDegrees(c.a), 0); }
    private static void set(ItemDisplay d, Vector3f p, Quaternionf q, int dur) { set(d, p, q, dur, 1); }
    private static void set(ItemDisplay d, Vector3f p, Quaternionf q, int dur, double k) { if (!d.isValid()) return; d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(new Transformation(p, q, new Vector3f((float) (S * k)), new Quaternionf())); }
    private static void pose(C c, int dur) {
        Quaternionf q = rot(c); set(c.body, pt(q, 0, 8, 0), q, dur); double[] m = c.k.seats[0]; set(c.wheel, pt(q, m[0], m[1] + 4.1, m[2] - 4.4), new Quaternionf(q).rotateX(.45f).rotateZ((float) (c.steer * 3)), dur, m[0] == 0 ? .8 : 1);
        for (int i = 0; i < 4; i++) { Quaternionf w = new Quaternionf(q); if (i < 2) w.rotateY((float) -c.steer); w.rotateX((float) c.spin); set(c.w[i], pt(q, i % 2 == 0 ? -c.k.wide : c.k.wide, 4.3 * c.k.wheel, i < 2 ? -14.5 : 14), w, dur, c.k.wheel); }
    }
}
