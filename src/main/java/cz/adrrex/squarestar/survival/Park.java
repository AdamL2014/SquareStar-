package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.joml.*;

import java.lang.Math;
import java.util.*;

/** Pravěký park: dveře na kód, elektrický plot, výstražný maják a uspávací puška. (Auta jsou v Auta.java, modely v tools/npc3d/nabytek.py.) */
public final class Park implements Listener {
    static Park I; private static final String DOOR = "nab_dvere_kod", NAP = "ss_spi", SAMPLE = "ss_vzorek";
    private final SquareStar pl; private final SvSurvival sv;
    Park(SquareStar pl, SvSurvival sv) {
        I = this; this.pl = pl; this.sv = sv; Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::doors, 40, 5); Bukkit.getScheduler().runTaskTimer(pl, this::fence, 43, 5); Bukkit.getScheduler().runTaskTimer(pl, this::sleepers, 41, 2);
        Bukkit.getScheduler().runTask(pl, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (LivingEntity e : w.getLivingEntities()) fresh(e); });
    }
    static void snd(Location l, String n, float vol, double range) { Zvuk.at(l, "park." + n, SoundCategory.BLOCKS, vol, 1, range, Sound.UI_BUTTON_CLICK); }

    // ---------------- dveře na kód ----------------
    private static NamespacedKey key(Block b) { return U.key("kod_" + (b.getX() & 15) + "_" + (b.getY() + 2048) + "_" + (b.getZ() & 15)); }
    /** {majitel, kód} nebo null, když kód ještě nikdo nenastavil */
    private static String[] lock(Block b) { String s = b.getChunk().getPersistentDataContainer().get(key(b), PersistentDataType.STRING); return s == null ? null : s.split("\\|"); }
    private static void lock(Block b, UUID own, String code) { b.getChunk().getPersistentDataContainer().set(key(b), PersistentDataType.STRING, own + "|" + code); }
    static void forget(Block b) { b.getChunk().getPersistentDataContainer().remove(key(b)); }
    /** cizí dveře s kódem nejde rozbít */
    static boolean locked(Player p, Block master) {
        SvBlocks.CB c = master == null ? null : SvBlocks.at(master); if (c == null || !c.id.equals(DOOR)) return false; String[] l = lock(master); if (l == null || l[0].equals(p.getUniqueId().toString()) || SvLife.bypass(p)) return false;
        U.bar(p, "&c🔒 Tyhle dveře patří někomu jinému"); return true;
    }
    static void placed(Player p, Block b) { U.bar(p, "&e🔢 Klikni na dveře pravým a nastav kód"); }

    static final class Pad implements InventoryHolder { Inventory inv; Block b; String in = ""; boolean set; @Override public Inventory getInventory() { return inv; } }
    private static final int[] KEYS = {40, 12, 13, 14, 21, 22, 23, 30, 31, 32}, LEDS = {2, 3, 5, 6};
    private final Map<UUID, long[]> wrong = new HashMap<>();   // {pokusy, do kdy je klávesnice zamčená}
    void door(Player p, Block b, boolean mine) {
        long[] w = wrong.get(p.getUniqueId()); if (w != null && w[1] > System.currentTimeMillis()) { snd(b.getLocation(), "ne", .8f, 14); U.bar(p, "&c🔒 Moc špatných pokusů. Počkej " + ((w[1] - System.currentTimeMillis()) / 1000 + 1) + " s"); return; }
        String[] l = lock(b); if (l == null && !mine) { U.bar(p, "&7Dveře ještě nemají kód a nastavit ho může jen majitel pozemku."); return; } pad(p, b, l == null);
    }
    private void pad(Player p, Block b, boolean set) {
        Pad h = new Pad(); h.b = b; h.set = set; h.inv = Bukkit.createInventory(h, 45, U.c(Lang.t(p, set ? "&8🔢 Nastav nový kód (4 čísla)" : "&8🔒 Zadej kód"))); ItemStack n = Nabytek.icon("tile_blank", " "); var m = n.getItemMeta(); m.setHideTooltip(true); n.setItemMeta(m); for (int i = 0; i < 45; i++) h.inv.setItem(i, n);
        for (int d = 0; d < 10; d++) h.inv.setItem(KEYS[d], Nabytek.icon("klavesa_" + d, "&f&l" + d)); h.inv.setItem(39, Nabytek.icon("klavesa_c", "&cSmazat")); String[] l = lock(b); boolean own = l != null && (l[0].equals(p.getUniqueId().toString()) || SvLife.bypass(p));
        h.inv.setItem(41, own && !set ? Nabytek.icon("klavesa_ok", "&aZměnit kód", "&7Jsi majitel těchhle dveří", "&7Teď platí: &f" + l[1]) : n); leds(h, 1); p.openInventory(h.inv); snd(b.getLocation(), "klavesa", .6f, 10);
    }
    private static void leds(Pad h, int col) { for (int i = 0; i < 4; i++) h.inv.setItem(LEDS[i], Nabytek.icon("zamek_" + (i < h.in.length() || col == 2 ? col : 0), h.set && i < h.in.length() ? "&f" + h.in.charAt(i) : "&7•")); }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Pad) e.setCancelled(true); }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Pad h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (e.getClickedInventory() != h.inv) return; int s = e.getRawSlot(); Location l = h.b.getLocation().add(.5, 1, .5); SvBlocks.CB c = SvBlocks.at(h.b);
        if (c == null || !c.id.equals(DOOR)) { p.closeInventory(); return; } if (h.in.length() == 4) return; if (s == 39) { h.in = ""; leds(h, 1); snd(l, "klavesa", .6f, 10); return; }
        String[] k = lock(h.b); if (s == 41 && !h.set && k != null && (k[0].equals(p.getUniqueId().toString()) || SvLife.bypass(p))) { pad(p, h.b, true); return; }
        for (int d = 0; d < 10; d++) if (KEYS[d] == s) { h.in += d; leds(h, 1); snd(l, "klavesa", .7f, 10); if (h.in.length() == 4) Bukkit.getScheduler().runTaskLater(pl, () -> enter(p, h, l), 6); return; }
    }
    private void enter(Player p, Pad h, Location l) {
        if (!p.isOnline() || SvBlocks.at(h.b) == null) return;
        if (h.set) { String[] o = lock(h.b); for (Block b : row(h.b)) { String[] x = lock(b); if (x == null || o != null && x[0].equals(o[0])) lock(b, o == null ? p.getUniqueId() : UUID.fromString(o[0]), h.in); } p.closeInventory(); snd(l, "ano", 1, 14); U.msg(p, "&a🔒 Kód je nastavený: &f&l" + h.in + " &7Řekni ho jen tomu, komu věříš."); return; }
        String[] k = lock(h.b); if (k != null && k[1].equals(h.in)) { wrong.remove(p.getUniqueId()); p.closeInventory(); snd(l, "ano", 1, 14); U.bar(p, "&a🔓 Přístup povolen"); Bukkit.getScheduler().runTaskLater(pl, () -> open(h.b), 6); return; }
        leds(h, 2); snd(l, "ne", 1, 16); long[] w = wrong.computeIfAbsent(p.getUniqueId(), u -> new long[2]); if (++w[0] % 3 == 0) { w[1] = System.currentTimeMillis() + 10_000; p.closeInventory(); U.bar(p, "&c🚨 Třikrát špatně! Klávesnice je na 10 s zamčená"); alarm(h.b); return; }
        Bukkit.getScheduler().runTaskLater(pl, () -> { h.in = ""; leds(h, 1); }, 12);
    }
    /** dveře vedle sebe se otevřou společně (vznikne široký vchod) */
    private static List<Block> row(Block b) {
        List<Block> l = new ArrayList<>(List.of(b)); SvBlocks.CB c = SvBlocks.at(b); if (c == null) return l; BlockFace r = c.face == BlockFace.NORTH || c.face == BlockFace.SOUTH ? BlockFace.EAST : BlockFace.SOUTH;
        for (BlockFace f : new BlockFace[]{r, r.getOppositeFace()}) for (Block x = b.getRelative(f); l.size() < 6; x = x.getRelative(f)) { SvBlocks.CB d = SvBlocks.at(x); if (d == null || !d.id.equals(DOOR) || d.face != c.face && d.face != c.face.getOppositeFace()) break; l.add(x); } return l;
    }
    private static final class Open { SvBlocks.CB c; int t; }
    private final Map<Block, Open> open = new HashMap<>();
    private void open(Block b) {
        String[] me = lock(b); boolean any = false; for (Block x : row(b)) { SvBlocks.CB c = SvBlocks.at(x); String[] o = lock(x); if (c == null || open.containsKey(x) || x != b && o != null && me != null && !o[1].equals(me[1])) continue; Open q = new Open(); q.c = c; open.put(x, q); any = true; SvBlocks.swing(c, 1, 11);
            Bukkit.getScheduler().runTaskLater(pl, () -> { if (open.get(x) == q) { hole(x); hole(x.getRelative(BlockFace.UP)); } }, 8); }
        if (any) snd(b.getLocation().add(.5, 1, .5), "dvere", 1, 24);
    }
    private static void hole(Block b) { if (b.getType() != Material.BARRIER) return; var l = (org.bukkit.block.data.type.Light) Material.LIGHT.createBlockData(); l.setLevel(0); b.setBlockData(l, false); }
    private void doors() {
        Set<Block> busy = new HashSet<>(); for (Block b : open.keySet()) if (!b.getWorld().getNearbyEntities(BoundingBox.of(b).expand(.2, 0, .2).expand(BlockFace.UP, 1), e -> e instanceof LivingEntity && !(e instanceof ArmorStand a && a.isMarker())).isEmpty()) for (Block x : open.keySet()) if (x.getWorld() == b.getWorld() && x.getY() == b.getY() && x.getLocation().distanceSquared(b.getLocation()) < 37) busy.add(x);
        boolean snd = false; for (var e : new ArrayList<>(open.entrySet())) { Open q = e.getValue(); q.t += 5; if (busy.contains(e.getKey())) { q.t = Math.max(q.t - 5, Math.min(q.t, 60)); continue; } if (q.t < 80) continue; close(e.getKey()); if (!snd) { snd(e.getKey().getLocation().add(.5, 1, .5), "zavrit", 1, 24); snd = true; } }
    }
    private void close(Block b) { Open q = open.remove(b); if (q == null) return; for (Block x : new Block[]{b, b.getRelative(BlockFace.UP)}) if (x.getType() == Material.LIGHT || x.getType().isAir() || x.getType() == Material.WATER) x.setType(Material.BARRIER, false); SvBlocks.swing(q.c, 0, 9); }
    /** po pádu serveru mohly dveře zůstat otevřené */
    static boolean repair(Block b, String id) { if (b.getType() != Material.LIGHT || !id.equals(DOOR) && !id.equals(Nabytek.PART)) return false; if (id.equals(DOOR)) { b.setType(Material.BARRIER, false); if (b.getRelative(BlockFace.UP).getType() == Material.LIGHT) b.getRelative(BlockFace.UP).setType(Material.BARRIER, false); return true; } b.setType(Material.BARRIER, false); return true; }
    private boolean gap(Block b) { return open.containsKey(b) || open.containsKey(b.getRelative(BlockFace.DOWN)); }
    @EventHandler(priority = EventPriority.LOW) public void place(BlockPlaceEvent e) { if (gap(e.getBlockPlaced())) e.setCancelled(true); }
    @EventHandler public void bucket(PlayerBucketEmptyEvent e) { if (gap(e.getBlock())) e.setCancelled(true); }
    @EventHandler public void flow(BlockFromToEvent e) { if (!open.isEmpty() && gap(e.getToBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void unload(org.bukkit.event.world.ChunkUnloadEvent e) { for (Block b : new ArrayList<>(open.keySet())) if (b.getWorld() == e.getWorld() && b.getX() >> 4 == e.getChunk().getX() && b.getZ() >> 4 == e.getChunk().getZ()) close(b); }
    /** tři špatné kódy rozhoukají majáky v okolí */
    private void alarm(Block b) {
        for (var e : SvBlocks.alive("nab_majak")) if (e.getValue().getWorld() == b.getWorld() && e.getValue().getLocation().distanceSquared(b.getLocation()) < 24 * 24 && !e.getKey().on) { Nabytek.toggle(e.getValue(), e.getKey()); Bukkit.getScheduler().runTaskLater(pl, () -> { if (e.getKey().on && SvBlocks.at(e.getValue()) == e.getKey()) Nabytek.toggle(e.getValue(), e.getKey()); }, 200); }
    }

    // ---------------- elektrický plot ----------------
    private void fence() {
        for (var e : SvBlocks.alive("nab_plot")) { if (!e.getKey().on) continue; Block b = e.getValue(); if (!b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) continue; Location c = b.getLocation().add(.5, 1, .5);
            for (Entity q : b.getWorld().getNearbyEntities(BoundingBox.of(b).expand(.32, 0, .32).expand(BlockFace.UP, 1))) { if (!(q instanceof LivingEntity m) || m instanceof ArmorStand || m.isDead() || m.isInsideVehicle() || m instanceof Player p && p.getGameMode() != GameMode.SURVIVAL || m.getNoDamageTicks() > 8) continue;
                boolean pet = m instanceof Tameable t && t.isTamed() || m.getScoreboardTags().contains("ss_tame"); if (!pet) m.damage(m instanceof Player ? 3 : 4); m.setNoDamageTicks(16); Vector v = m.getLocation().toVector().subtract(c.toVector()).setY(0); if (v.lengthSquared() < .01) v = new Vector(.1, 0, .1); m.setVelocity(v.normalize().multiply(.75).setY(.28));
                Location at = m.getLocation().add(0, m.getHeight() / 2, 0); at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 26, .3, .5, .3, .12); at.getWorld().spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.fromRGB(0xBFEFFF)); snd(c, "vyboj", 1, 22); if (m instanceof Player p) U.bar(p, "&e⚡ Pozor, plot je pod proudem!"); } }
    }

    // ---------------- uspávací puška ----------------
    private static final class Sleep { int start, end; }
    private static final Map<UUID, Sleep> NAPS = new HashMap<>(); private final Map<UUID, int[]> dose = new HashMap<>(); private final Map<UUID, Integer> awake = new HashMap<>();
    /** jak hluboko mob spí: 0 = vzhůru, 1 = leží */
    static float nap(LivingEntity m, int now) { Sleep s = NAPS.isEmpty() ? null : NAPS.get(m.getUniqueId()); return s == null ? 0 : Math.min(1, Math.min((now - s.start) / 14f, Math.max(0, s.end - now) / 12f)); }
    static boolean asleep(Entity m) { return NAPS.containsKey(m.getUniqueId()); }
    private static int need(LivingEntity m) { String k = Dino.kind(m); return k == null ? m.getHealth() > 60 ? 2 : 1 : switch (k) { case "d_trex" -> 4; case "d_brachio" -> 5; case "d_trike" -> 2; default -> 1; }; }
    @EventHandler(priority = EventPriority.HIGH) public void shoot(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || !SvItems.is(e.getItem(), "uspavacka")) return; Player p = e.getPlayer(); Block cb = e.getClickedBlock(); if (cb != null && cb.getType().isInteractable() && !p.isSneaking()) return; e.setUseItemInHand(Event.Result.DENY);
        if (!SvSurvival.is(p.getWorld()) || p.hasCooldown(e.getItem())) return;
        if (p.getGameMode() != GameMode.CREATIVE) { if (Machines.count(p, "sipka_uspavaci") < 1) { snd(p.getLocation(), "nabit", .7f, 10); U.bar(p, "&cNemáš uspávací šipky &7(vyrobíš je na Truhlářském stole)"); p.setCooldown(e.getItem(), 10); return; } Machines.take(p, "sipka_uspavaci", 1); }
        p.setCooldown(e.getItem(), 28); Location o = p.getEyeLocation(); Vector v = o.getDirection().multiply(3.2); snd(o, "strela", 1, 30); o.getWorld().spawnParticle(Particle.CLOUD, o.clone().add(o.getDirection().multiply(1.3)).subtract(0, .2, 0), 5, .04, .04, .04, .02); p.setRotation(p.getYaw(), Math.max(-90, p.getPitch() - 1.6f)); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) snd(p.getLocation(), "nabit", .5f, 10); }, 12);
        Location l = o.clone().add(o.getDirection().multiply(.6)).subtract(0, .15, 0); ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, x -> { x.setItemStack(SvBlocks.model("sipka_uspavaci")); x.setPersistent(false); x.setTeleportDuration(1); x.addScoreboardTag("ss_sed"); x.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.7f), new Quaternionf())); });
        int[] t = {0}; Bukkit.getScheduler().runTaskTimer(pl, k -> { if (++t[0] > 40 || !d.isValid()) { d.remove(); k.cancel(); return; }
            RayTraceResult h = l.getWorld().rayTrace(l, v, v.length(), FluidCollisionMode.NEVER, true, .3, q -> q instanceof LivingEntity && !(q instanceof ArmorStand) && !(q instanceof Player) && q != p.getVehicle());
            if (h == null) { l.add(v); v.setY(v.getY() - .035); l.setDirection(v); d.teleport(l); return; } k.cancel(); Location at = h.getHitPosition().toLocation(l.getWorld()); at.setDirection(v); d.teleport(at); snd(at, "zasah", 1, 20);
            if (h.getHitEntity() instanceof LivingEntity m) { d.remove(); hit(p, m, at); } else Bukkit.getScheduler().runTaskLater(pl, d::remove, 60); }, 0, 1);
    }
    /** při Shiftu s puškou se přiblíží pohled jako v puškohledu */
    @EventHandler public void aim(PlayerToggleSneakEvent e) { Player p = e.getPlayer(); if (e.isSneaking() && SvItems.is(p.getInventory().getItemInMainHand(), "uspavacka") && SvSurvival.is(p.getWorld())) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 5, false, false, false)); else if (!e.isSneaking()) { var s = p.getPotionEffect(PotionEffectType.SLOWNESS); if (s != null && s.getAmplifier() == 5 && !s.hasIcon()) p.removePotionEffect(PotionEffectType.SLOWNESS); } }
    private void hit(Player p, LivingEntity m, Location at) {
        at.getWorld().spawnParticle(Particle.DUST, at, 12, .15, .15, .15, 0, new Particle.DustOptions(Color.fromRGB(0x7CFF6A), 1.1f)); int now = Bukkit.getCurrentTick(); String k = Dino.kind(m);
        if (!SvArms.foe(p, m) || m.getScoreboardTags().contains("ss_tame") || !(m instanceof Mob) || m instanceof Boss || m instanceof Warden || k == null && m.getHealth() > 160) { U.bar(p, "&7Na tohle uspávačka nefunguje"); return; }
        if (!(m instanceof Enemy) && k == null && sv.life.denied(p, m.getLocation())) { U.bar(p, "&c🏡 Tohle zvíře patří na cizí pozemek"); return; } if (asleep(m)) { U.bar(p, "&7💤 Už spí"); return; } if (awake.getOrDefault(m.getUniqueId(), 0) > now) { U.bar(p, "&eTeď je moc rozzuřený, uspávačka na něj chvíli nezabírá"); return; }
        int need = need(m); int[] d = dose.computeIfAbsent(m.getUniqueId(), u -> new int[2]); if (now - d[1] > 600) d[0] = 0; d[0]++; d[1] = now;
        if (d[0] < need) { m.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 120, d[0] - 1, false, false)); U.bar(p, "&a💉 Zásah &f" + d[0] + "/" + need + " &7– ještě " + (need - d[0]) + "×"); if (k != null) Dino.say(m, "hurt", .8f); return; }
        dose.remove(m.getUniqueId()); sleep(m, k == null ? 400 : switch (k) { case "d_trex" -> 180; case "d_brachio", "d_trike" -> 320; default -> 400; }); U.bar(p, k != null && !k.equals("d_trex") ? "&a💤 Spí! &7Pravý klik = vzorek, &fjídlo v ruce &7= ochočíš ho" : "&a💤 Spí! &7Krm ho a ochočíš si ho");
    }
    private void sleep(LivingEntity m, int ticks) { Sleep s = new Sleep(); s.start = Bukkit.getCurrentTick(); s.end = s.start + ticks; NAPS.put(m.getUniqueId(), s); m.addScoreboardTag(NAP); if (m instanceof Mob b) { b.setTarget(null); b.getPathfinder().stopPathfinding(); b.setAware(false); } m.setVelocity(new Vector(0, 0, 0)); zzz(m); }
    private void wake(LivingEntity m) { NAPS.remove(m.getUniqueId()); fresh(m); awake.put(m.getUniqueId(), Bukkit.getCurrentTick() + ("d_trex".equals(Dino.kind(m)) ? 500 : 60)); }
    /** po restartu nebo načtení chunku nesmí mob zůstat navždy uspaný */
    private static void fresh(Entity e) { if (e instanceof Mob b && b.getScoreboardTags().contains(NAP) && !asleep(b)) { b.removeScoreboardTag(NAP); b.setAware(true); } }
    @EventHandler public void add(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { fresh(e.getEntity()); }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { NAPS.remove(e.getEntity().getUniqueId()); dose.remove(e.getEntity().getUniqueId()); awake.remove(e.getEntity().getUniqueId()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { Sleep s = NAPS.get(e.getEntity().getUniqueId()); if (s != null && Bukkit.getCurrentTick() - s.start > 10 && e.getFinalDamage() > 0 && e.getEntity() instanceof LivingEntity m) wake(m); }
    @EventHandler(ignoreCancelled = true) public void target(EntityTargetEvent e) { if (e.getTarget() != null && asleep(e.getEntity())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void bite(EntityDamageByEntityEvent e) { if (asleep(e.getDamager())) e.setCancelled(true); }
    private void sleepers() {
        int now = Bukkit.getCurrentTick(); for (var e : new ArrayList<>(NAPS.entrySet())) { Entity q = Bukkit.getEntity(e.getKey()); Sleep s = e.getValue(); if (!(q instanceof LivingEntity m) || !m.isValid()) { NAPS.remove(e.getKey()); continue; } if (now >= s.end) { wake(m); continue; }
            if (m instanceof Phantom && !m.isOnGround()) m.setVelocity(new Vector(0, -.35, 0)); int t = (now - s.start) / 2; if (t % 18 == 9) zzz(m); if (t % 27 == 12) { if (Dino.kind(m) != null) Zvuk.at(m.getLocation(), "dino.spanek", SoundCategory.NEUTRAL, .8f, "d_trex".equals(Dino.kind(m)) ? .75f : 1.1f, 22, null); } }
    }
    private void zzz(LivingEntity m) {
        double r = Math.random() * .5 - .25; TextDisplay d = m.getWorld().spawn(m.getLocation().add(r, Math.min(2.6, m.getHeight() * .6 + .3), -r), TextDisplay.class, x -> { x.text(U.c("&b&lZ")); x.setBillboard(Display.Billboard.CENTER); x.setPersistent(false); x.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); x.addScoreboardTag("ss_sed"); x.setInterpolationDuration(28); x.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.4f), new Quaternionf())); });
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!d.isValid()) return; d.setInterpolationDelay(0); d.setTextOpacity((byte) 40); d.setTransformation(new Transformation(new Vector3f(.25f, 1.1f, 0), new Quaternionf().rotateZ(.35f), new Vector3f(1.3f), new Quaternionf())); }, 2); Bukkit.getScheduler().runTaskLater(pl, d::remove, 31);
    }
    /** vzorek ze spícího divokého dinosaura: jantar do kořisti a při lovu se počítá jako odchycený */
    @EventHandler(priority = EventPriority.LOW) public void sample(PlayerInteractEntityEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getRightClicked() instanceof LivingEntity q && asleep(q) && Dino.kind(q) != null && Dino.I != null && Dino.I.lure(e.getPlayer(), q)) { e.setCancelled(true); return; }
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof LivingEntity m) || !asleep(m) || Dino.kind(m) == null || m.getScoreboardTags().contains(SAMPLE) || Dino.I == null) return; e.setCancelled(true); m.addScoreboardTag(SAMPLE); Dino.I.sample(e.getPlayer(), m); snd(m.getLocation(), "zasah", 1, 16);
    }
    public void shutdown() { for (Block b : new ArrayList<>(open.keySet())) close(b); for (UUID u : new ArrayList<>(NAPS.keySet())) if (Bukkit.getEntity(u) instanceof LivingEntity m) wake(m); }
}
