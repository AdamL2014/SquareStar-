package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/**
 * Velká brána parku: 10 bloků široká, 9 vysoká, průjezd 6×6. Ve světě je uložený jen neviditelný stojan (majitel, směr, nápis) a pevné bariéry,
 * věže, trám a vrata se k němu vytvoří po každém načtení. Modely: tools/npc3d/brana.py (díly po 3×3 blocích).
 */
public final class Brana implements Listener {
    private static final String ID = "brana", TAG = "ss_brana"; private static final NamespacedKey OWN = U.key("brana_kdo"), DIR = U.key("brana_smer"), TXT = U.key("brana_napis"), LOCK = U.key("brana_zamek");
    private static final class G { ArmorStand root; UUID own; int dir; boolean lock, open; int away; float k; final List<Entity> all = new ArrayList<>(); final ItemDisplay[] door = new ItemDisplay[4]; final TextDisplay[] sign = new TextDisplay[2]; }
    private final SquareStar pl; private final SvSurvival sv; private final Map<UUID, G> gates = new HashMap<>();
    Brana(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, () -> { for (G g : new ArrayList<>(gates.values())) tick(g); }, 40, 5);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (ArmorStand e : w.getEntitiesByClass(ArmorStand.class)) load(e); }, 45);
    }
    // ---------------- souřadnice: x = doprava při pohledu na bránu zepředu (-5 až 4), z = hloubka (0, 1), předek je na straně hráče ----------------
    /** blok brány; směr 0–3 = kam se díval hráč (jih, západ, sever, východ) */
    private static Block at(G g, int x, int y, int z) { Vector3f v = off(g, x + .5, y + .5, z + .5); Location l = g.root.getLocation(); return l.getWorld().getBlockAt((int) Math.floor(l.getX() + v.x), (int) Math.floor(l.getY() + v.y), (int) Math.floor(l.getZ() + v.z)); }
    private static boolean gap(int x, int y) { return x >= -3 && x <= 2 && y < 6; }
    private interface Each { void go(int x, int y, int z); }
    private static void solid(Each e) { for (int x = -5; x < 5; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 2; z++) if (!gap(x, y) && (y < 8 || x < -3 || x > 2)) e.go(x, y, z); }
    /** bariéry ve vratech */
    private static void wall(G g, boolean on) { for (int x = -3; x <= 2; x++) for (int y = 0; y < 6; y++) { Block b = at(g, x, y, 0); if (on && (b.isEmpty() || b.isReplaceable())) b.setType(Material.BARRIER, false); else if (!on && b.getType() == Material.BARRIER) b.setType(Material.AIR, false); } }

    // ---------------- vznik a zánik ----------------
    @EventHandler public void add(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { if (e.getEntity() instanceof ArmorStand a && a.getScoreboardTags().contains(TAG)) Bukkit.getScheduler().runTask(pl, () -> load(a)); }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { G g = gates.remove(e.getEntity().getUniqueId()); if (g != null) Bukkit.getScheduler().runTask(pl, () -> { for (Entity x : g.all) if (x.isValid()) x.remove(); }); }
    private static Quaternionf turn(G g) { return new Quaternionf().rotateY((float) (-Math.PI / 2 * g.dir)); }
    /** posun dílu: x doprava, y nahoru od země, z dovnitř (bloky od středu brány) */
    private static Vector3f off(G g, double x, double y, double z) { return turn(g).transform(new Vector3f((float) -x, (float) y, (float) z)); }
    private void load(ArmorStand a) {
        if (!a.isValid() || !a.getScoreboardTags().contains(TAG) || gates.containsKey(a.getUniqueId())) return; var d = a.getPersistentDataContainer(); G g = new G(); g.root = a; g.own = UUID.fromString(d.getOrDefault(OWN, PersistentDataType.STRING, new UUID(0, 0).toString())); g.dir = d.getOrDefault(DIR, PersistentDataType.INTEGER, 0); g.lock = d.has(LOCK); gates.put(a.getUniqueId(), g);
        for (int s = -1; s <= 1; s += 2) { for (int i = 0; i < 3; i++) part(g, "brana_vez" + i, off(g, s * 4, i * 3 + 1.5, 1), turn(g)); part(g, "brana_tram", off(g, s * 1.5, 7.5, 1), turn(g)); for (int i = 0; i < 2; i++) g.door[(s + 1) + i] = part(g, "brana_vrata" + i, new Vector3f(), turn(g)); }
        doors(g, 0); for (int i = 0; i < 2; i++) { int q = i; Vector3f v = off(g, 0, 7.0, i == 0 ? .57 : 1.43); g.sign[i] = a.getWorld().spawn(a.getLocation().add(v.x, v.y, v.z), TextDisplay.class, t -> { t.setPersistent(false); t.setBillboard(Display.Billboard.FIXED); t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); t.setRotation(g.dir * 90 + (q == 0 ? 180 : 0), 0); t.setLineWidth(400); t.setBrightness(new Display.Brightness(13, 15)); t.addScoreboardTag("ss_branadil"); }); g.all.add(g.sign[i]); }
        write(g); for (int s = -1; s <= 1; s += 2) { Vector3f v = off(g, s * 4, 0, 1); g.all.add(a.getWorld().spawn(a.getLocation().add(v.x, 0, v.z), Interaction.class, i -> { i.setInteractionWidth(2.4f); i.setInteractionHeight(3); i.setPersistent(false); i.setResponsive(true); i.addScoreboardTag("ss_branahit"); })); }
        wall(g, true);
    }
    private ItemDisplay part(G g, String m, Vector3f v, Quaternionf q) { ItemDisplay d = g.root.getWorld().spawn(g.root.getLocation(), ItemDisplay.class, x -> { x.setItemStack(SvBlocks.model(m)); x.setPersistent(false); x.setViewRange(4); x.setShadowRadius(0); x.addScoreboardTag("ss_branadil"); x.setTransformation(new Transformation(v, new Quaternionf(q).rotateY((float) Math.PI), new Vector3f(1), new Quaternionf())); }); g.all.add(d); return d; }
    /** vrata se otáčejí kolem pantů u věží směrem dovnitř */
    private static void doors(G g, int dur) {
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 2; i++) { ItemDisplay d = g.door[(s + 1) + i]; float a = (float) (s * Math.toRadians(96) * g.k); Quaternionf q = turn(g).rotateY(a); Vector3f v = off(g, s * 3, i * 3 + 1.5, .5).add(q.transform(new Vector3f(s * 1.5f, 0, 0))); d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(new Transformation(v, new Quaternionf(q).rotateY((float) Math.PI), new Vector3f(1), new Quaternionf())); }
    }
    private static void write(G g) { String s = g.root.getPersistentDataContainer().getOrDefault(TXT, PersistentDataType.STRING, "PRAVĚKÝ PARK"); float k = (float) Math.min(5.2, 5.4 / Math.max(1, s.length() * .17)); for (TextDisplay t : g.sign) { t.text(net.kyori.adventure.text.Component.text(s, net.kyori.adventure.text.format.TextColor.color(0xFFC94A)).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)); t.setTransformation(new Transformation(new Vector3f(0, -.13f * k + .1f, 0), new Quaternionf(), new Vector3f(k), new Quaternionf())); } }
    private void hide(G g) { gates.remove(g.root.getUniqueId()); for (Entity e : g.all) e.remove(); }
    public void shutdown() { for (G g : new ArrayList<>(gates.values())) { if (g.open) wall(g, true); hide(g); } }

    @EventHandler(priority = EventPriority.HIGH) public void put(PlayerInteractEvent e) {
        if (!ID.equals(SvItems.id(e.getItem())) || e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return; e.setCancelled(true); Player p = e.getPlayer(); if (e.getAction() == Action.RIGHT_CLICK_AIR || !SvSurvival.is(p.getWorld())) { U.bar(p, "&7Klikni na zem, kde má stát střed brány"); return; }
        if (p.getWorld().getName().equals(SvSurvival.DINO)) { U.bar(p, "&cBránu postav doma v survivalu"); return; }
        Location l = e.getClickedBlock().getLocation().add(0, 1, 0); int dir = Math.floorMod(Math.round(p.getYaw() / 90), 4); G t = new G(); t.dir = dir; Location c = l.clone().add(dir == 1 || dir == 2 ? 1 : 0, 0, dir == 2 || dir == 3 ? 1 : 0);
        ArmorStand r = l.getWorld().spawn(c, ArmorStand.class, s -> { s.setInvisible(true); s.setMarker(true); s.setGravity(false); s.setInvulnerable(true); s.setSilent(true); s.setBasePlate(false); s.setCanTick(false); s.setPersistent(true); }); t.root = r; String[] no = {null};
        for (int x = -5; x < 5; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 2; z++) { Block b = at(t, x, y, z); if (no[0] != null) continue; if (b.getY() >= b.getWorld().getMaxHeight() || !b.isEmpty() && !b.isReplaceable() || b.isLiquid()) no[0] = "&cNení místo: brána je 10 bloků široká a 9 vysoká"; else if (sv.life.denied(p, b.getLocation())) no[0] = "&c🏡 Brána by zasahovala na cizí pozemek"; else if (!b.getWorld().getNearbyEntities(org.bukkit.util.BoundingBox.of(b), q -> q instanceof LivingEntity && q != r && !(q instanceof ArmorStand)).isEmpty()) no[0] = "&cUstup kousek dál, stojíš v bráně"; }
        if (no[0] != null) { r.remove(); U.bar(p, no[0]); return; }
        solid((x, y, z) -> at(t, x, y, z).setType(Material.BARRIER, false)); if (p.getGameMode() != GameMode.CREATIVE) e.getItem().setAmount(e.getItem().getAmount() - 1); p.swingMainHand(); var d = r.getPersistentDataContainer(); d.set(OWN, PersistentDataType.STRING, p.getUniqueId().toString()); d.set(DIR, PersistentDataType.INTEGER, dir);
        r.addScoreboardTag(TAG); load(r); l.getWorld().playSound(l, Sound.BLOCK_ANVIL_LAND, .8f, .5f); l.getWorld().playSound(l, Sound.BLOCK_WOOD_PLACE, 1, .5f);
        U.msg(p, "&6🦖 Brána stojí! &7Tobě a kamarádům se otevře sama. &fKlik na věž &7= zamknout, &fpojmenovaná jmenovka &7= nápis, &fShift + klik &7= rozebrat");
    }
    private boolean may(G g, Player p) { Player o = Bukkit.getPlayer(g.own); return g.own.equals(p.getUniqueId()) || SvLife.bypass(p) || o != null && pl.friends.are(p, o) || sv.life.plotAt(g.root.getLocation()) != null && !sv.life.denied(p, g.root.getLocation()); }
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEntityEvent e) {
        if (!e.getRightClicked().getScoreboardTags().contains("ss_branahit")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); G g = null; for (G q : gates.values()) if (q.all.contains(e.getRightClicked())) g = q; if (g == null) return; boolean mine = g.own.equals(p.getUniqueId()) || SvLife.bypass(p);
        if (!mine) { U.bar(p, may(g, p) ? "&7Brána se ti otevře, když přijdeš blíž" : "&c🔒 Tahle brána patří někomu jinému"); return; } ItemStack h = p.getInventory().getItemInMainHand(); var d = g.root.getPersistentDataContainer();
        if (h.getType() == Material.NAME_TAG && h.hasItemMeta() && h.getItemMeta().hasDisplayName()) { String s = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(Objects.requireNonNull(h.getItemMeta().displayName())).strip(); if (s.length() > 24) s = s.substring(0, 24); if (s.isEmpty()) return; d.set(TXT, PersistentDataType.STRING, s.toUpperCase(Locale.ROOT)); write(g); p.playSound(p, Sound.BLOCK_WOOD_PLACE, 1, .8f); U.bar(p, "&aNápis na bráně je změněný"); return; }
        if (p.isSneaking()) { G f = g; wall(f, false); solid((x, y, z) -> { Block b = at(f, x, y, z); if (b.getType() == Material.BARRIER) b.setType(Material.AIR, false); }); hide(g); g.root.remove(); for (ItemStack x : p.getInventory().addItem(SvItems.item(ID, 1)).values()) p.getWorld().dropItem(p.getLocation(), x); p.playSound(p, Sound.BLOCK_WOOD_BREAK, 1, .6f); return; }
        g.lock = !g.lock; if (g.lock) d.set(LOCK, PersistentDataType.BYTE, (byte) 1); else d.remove(LOCK); p.playSound(p, g.lock ? Sound.BLOCK_IRON_TRAPDOOR_CLOSE : Sound.BLOCK_IRON_TRAPDOOR_OPEN, 1, .7f); U.bar(p, g.lock ? "&c🔒 Brána je zamčená, neotevře se nikomu" : "&a🔓 Brána se otevírá sama tobě a kamarádům");
    }
    @EventHandler public void hit(EntityDamageByEntityEvent e) { if (e.getEntity().getScoreboardTags().contains("ss_branahit")) e.setCancelled(true); }

    // ---------------- chod ----------------
    private void tick(G g) {
        if (!g.root.isValid()) { hide(g); return; } World w = g.root.getWorld(); Location c = g.root.getLocation(); boolean seen = false, near = false;
        for (Player p : w.getPlayers()) { if (p.getGameMode() == GameMode.SPECTATOR) continue; double r = p.getLocation().distanceSquared(c); if (r < 48 * 48) seen = true; if (!g.lock && r < (p.isInsideVehicle() ? 15 * 15 : 8 * 8) && may(g, p)) near = true; }
        if (seen) for (int s = -1; s <= 1; s += 2) { Vector3f v = off(g, s * 4, 9.1, 1); Location f = c.clone().add(v.x, v.y, v.z); w.spawnParticle(Particle.FLAME, f, 3, .16, .12, .16, .012); if (Bukkit.getCurrentTick() % 20 < 5) { w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, f, 0, 0, .05, 0, 1); w.playSound(f, Sound.BLOCK_CAMPFIRE_CRACKLE, .7f, .8f); } }
        g.away = near ? 0 : g.away + 1; if (near && !g.open) move(g, true); else if (g.open && g.away > 10) { Block b = null; for (int x = -3; x <= 2 && b == null; x++) for (int z = 0; z < 4; z++) if (!w.getNearbyEntities(at(g, x, 0, z).getLocation().add(.5, 1, .5), .5, 1.2, .5, q -> q instanceof LivingEntity && !(q instanceof ArmorStand) || q.getScoreboardTags().contains("ss_autohit")).isEmpty()) b = at(g, x, 0, z); if (b == null) move(g, false); }
    }
    private void move(G g, boolean open) {
        g.open = open; g.k = open ? 1 : 0; doors(g, 26); World w = g.root.getWorld(); Location c = g.root.getLocation().add(0, 3, 0); w.playSound(c, Sound.BLOCK_WOODEN_DOOR_OPEN, 2, .5f); w.playSound(c, Sound.BLOCK_CHAIN_PLACE, 1.6f, .5f); w.playSound(c, open ? Sound.BLOCK_PISTON_EXTEND : Sound.BLOCK_PISTON_CONTRACT, 1.2f, .5f);
        if (open) Bukkit.getScheduler().runTaskLater(pl, () -> { if (g.open && g.root.isValid()) wall(g, false); }, 10); else { wall(g, true); Bukkit.getScheduler().runTaskLater(pl, () -> { if (!g.open) w.playSound(c, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, .8f, .6f); }, 24); }
    }
}
