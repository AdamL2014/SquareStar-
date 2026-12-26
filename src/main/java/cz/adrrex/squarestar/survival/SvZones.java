package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Pravidla survivalu: svět 6000×6000, PvP jen v jedné třetině (x &gt; 1000), portály mezi spawnem a tržištěm ve vzduchu,
 * ochrana parcel, hlavy po výbuchu nabitého creepera, elitní moby a boss v dungeonu.
 */
public final class SvZones implements Listener {
    public static final int PVP_X = 1000, BORDER = 6000;
    private final SquareStar pl; private final SvSurvival sv; private final SvExtras ex;
    private final Random rnd = new Random();
    private final Map<UUID, Long> cool = new HashMap<>();
    private static final Map<EntityType, String> MHF = new HashMap<>();
    private static final Map<EntityType, String> CZ = new HashMap<>();
    static {
        String[][] a = {{"PIG", "MHF_Pig"}, {"COW", "MHF_Cow"}, {"SHEEP", "MHF_Sheep"}, {"CHICKEN", "MHF_Chicken"}, {"VILLAGER", "MHF_Villager"}, {"SPIDER", "MHF_Spider"},
                {"CAVE_SPIDER", "MHF_CaveSpider"}, {"ENDERMAN", "MHF_Enderman"}, {"SLIME", "MHF_Slime"}, {"BLAZE", "MHF_Blaze"}, {"GHAST", "MHF_Ghast"}, {"IRON_GOLEM", "MHF_Golem"},
                {"SQUID", "MHF_Squid"}, {"OCELOT", "MHF_Ocelot"}, {"MAGMA_CUBE", "MHF_LavaSlime"}, {"MOOSHROOM", "MHF_MushroomCow"}, {"ZOMBIFIED_PIGLIN", "MHF_PigZombie"}};
        for (String[] x : a) try { MHF.put(EntityType.valueOf(x[0]), x[1]); } catch (IllegalArgumentException ignored) {}
        String[][] n = {{"PIG", "prasete"}, {"COW", "krávy"}, {"SHEEP", "ovce"}, {"CHICKEN", "slepice"}, {"VILLAGER", "vesničana"}, {"SPIDER", "pavouka"},
                {"CAVE_SPIDER", "jeskynního pavouka"}, {"ENDERMAN", "Endermana"}, {"SLIME", "slizu"}, {"BLAZE", "Blaze"}, {"GHAST", "Ghasta"}, {"IRON_GOLEM", "železného golema"},
                {"SQUID", "chobotnice"}, {"OCELOT", "ocelota"}, {"MAGMA_CUBE", "magmové kostky"}, {"MOOSHROOM", "houbové krávy"}, {"ZOMBIFIED_PIGLIN", "zombie piglina"}};
        for (String[] x : n) try { CZ.put(EntityType.valueOf(x[0]), x[1]); } catch (IllegalArgumentException ignored) {}
    }
    /** profily s texturou (načtené z Mojangu při startu), jinak by hlava byla jen Steve */
    private static final Map<EntityType, com.destroystokyo.paper.profile.PlayerProfile> HEADS = new java.util.concurrent.ConcurrentHashMap<>();
    /** profil s texturou; když se ji nepodařilo stáhnout, dá jen jméno – klient si skin dohledá sám */
    private static com.destroystokyo.paper.profile.PlayerProfile headProfile(EntityType t) {
        var pr = HEADS.get(t); if (pr != null) return pr;
        String o = MHF.get(t); return o == null ? null : Bukkit.createProfile(null, o);
    }
    private void loadHeads() {
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> MHF.forEach((t, o) -> {
            try { var pr = Bukkit.createProfile(o); if (pr.complete(true) && pr.hasTextures()) HEADS.put(t, pr); } catch (Throwable ignored) {}
        }));
    }

    SvZones(SquareStar pl, SvSurvival sv, SvExtras ex) { skins = new MobSkins(pl);
        this.pl = pl; this.sv = sv; this.ex = ex;
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::fx, 40, 8);
        loadHeads();
    }

    /** obří hranice světa; PvP zóna je pruh x &gt; PVP_X (třetina šířky) */
    public void apply(World w) {
        WorldBorder b = w.getWorldBorder(); b.setCenter(0, 0); b.setSize(BORDER); b.setWarningDistance(48);
    }

    // ---------------- PvP zóna ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void pvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v) || !SvSurvival.SURV.equals(v.getWorld().getName())) return;
        Player a = e.getDamager() instanceof Player p ? p : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p2 ? p2 : null;
        if (a == null || a == v) return;
        if (v.getLocation().getX() > PVP_X && a.getLocation().getX() > PVP_X) return;
        if (Math.abs(v.getLocation().getX()) <= 50 && Math.abs(v.getLocation().getZ()) <= 50 && Math.abs(a.getLocation().getX()) <= 50 && Math.abs(a.getLocation().getZ()) <= 50) return;   // PvP u fontány (spawn město)
        e.setCancelled(true);
        U.bar(a, "&a🛡 Tady je bezpečná zóna &8| &7PvP je jen za červenou hranicí &c⚔ &7(x > " + PVP_X + ")");
    }
    @EventHandler public void cross(PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        portals(e);
        if (!SvSurvival.SURV.equals(e.getTo().getWorld().getName())) return;
        boolean f = e.getFrom().getX() > PVP_X, t = e.getTo().getX() > PVP_X;
        if (f != t) { Player p = e.getPlayer(); if (t) { U.title(p, "&c&l⚔ PvP ZÓNA", "&7Tady se smí bojovat hráč proti hráči!"); p.playSound(p, Sound.ENTITY_WITHER_SPAWN, 0.4f, 1.6f); }
            else { U.title(p, "&a&l🛡 BEZPEČNÁ ZÓNA", "&7PvP je vypnuté"); p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 1.4f); } }
    }

    // ---------------- portály spawn ⇄ tržiště ----------------
    private void portals(PlayerMoveEvent e) {
        Player p = e.getPlayer(); Location to = e.getTo(); String wn = to.getWorld().getName();
        long now = System.currentTimeMillis(); if (cool.getOrDefault(p.getUniqueId(), 0L) > now) return;
        if (SvSurvival.SURV.equals(wn)) {
            int y = ex.hubY(to.getWorld());
            if (Math.abs(to.getX() - 0.5) < 1.6 && Math.abs(to.getZ() - 24.5) < 1.0 && to.getY() >= y && to.getY() < y + 5) {
                World m = sv.world(SvSurvival.MARKET); if (m == null) return;
                jump(p, new Location(m, 0.5, SvExtras.MY + 1, 6.5, 180, 0), "&d&l🛒 TRŽIŠTĚ", "&7Parcelu si koupíš přes &e/trh&7. Zpět portálem uprostřed.");
            }
        } else if (SvSurvival.MARKET.equals(wn)) {
            if (Math.abs(to.getX() - 0.5) < 1.6 && Math.abs(to.getZ() - 0.5) < 1.0 && to.getY() >= SvExtras.MY && to.getY() < SvExtras.MY + 5) {
                Location h = sv.life.home(p); if (h == null) { sv.life.openMap(p); return; }
                jump(p, h, "&a&l🌍 SURVIVAL", "&7Zpátky doma");
            }
        }
    }
    private void jump(Player p, Location to, String t, String sub) {
        cool.put(p.getUniqueId(), System.currentTimeMillis() + 3000);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.2);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, false, false));
        p.teleportAsync(to).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> { U.title(p, t, sub); p.playSound(p, Sound.BLOCK_PORTAL_TRAVEL, 0.5f, 1.4f); }));
    }

    // ---------------- ochrana parcel na tržišti ----------------
    private int plotAt(Location l) {
        for (int i = 0; i < SvExtras.STALLS; i++) { int[] c = SvExtras.stall(i);
            if (Math.abs(l.getBlockX() - c[0]) <= 3 && Math.abs(l.getBlockZ() - c[1]) <= 3 && l.getBlockY() > SvExtras.MY && l.getBlockY() <= SvExtras.MY + 18) return i; }
        return -1;
    }
    private boolean may(Player p, Block b) {
        if (p.hasPermission("squarestar.admin")) return true;
        int i = plotAt(b.getLocation()); if (i < 0) return false;
        SvExtras.Stall st = ex.stalls[i]; if (st == null || !st.owner.equals(p.getUniqueId())) return false;
        int[] c = SvExtras.stall(i); return !(b.getX() == c[0] && b.getZ() == c[1] && b.getY() == SvExtras.MY + 1);   // sud na prodej nejde zničit
    }
    private boolean market(World w) { return SvSurvival.MARKET.equals(w.getName()); }
    private void deny(Player p) { U.bar(p, "&c🛒 Stavět a ničit můžeš jen na &esvé parcele &c(pronájem: &e/trh&c)"); }
    @EventHandler(priority = EventPriority.HIGH) public void brk(BlockBreakEvent e) { if (market(e.getBlock().getWorld()) && !may(e.getPlayer(), e.getBlock())) { e.setCancelled(true); deny(e.getPlayer()); } }
    @EventHandler(priority = EventPriority.HIGH) public void plc(BlockPlaceEvent e) { if (market(e.getBlock().getWorld()) && !may(e.getPlayer(), e.getBlock())) { e.setCancelled(true); deny(e.getPlayer()); } }
    @EventHandler(priority = EventPriority.HIGH) public void bucket(PlayerBucketEmptyEvent e) { if (market(e.getBlock().getWorld()) && !may(e.getPlayer(), e.getBlock())) { e.setCancelled(true); deny(e.getPlayer()); } }
    @EventHandler(priority = EventPriority.HIGH) public void boom(EntityExplodeEvent e) { if (market(e.getLocation().getWorld())) e.blockList().clear(); }
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        Block b = e.getClickedBlock(); if (b == null || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || !market(b.getWorld())) return;
        if (b.getState() instanceof org.bukkit.block.Container && b.getType() != Material.BARREL && !may(e.getPlayer(), b)) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🔒 Cizí truhla"); }
    }

    // ---------------- efekty: hranice PvP, fontána, portály ----------------
    private void fx() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            World w = p.getWorld(); Location l = p.getLocation();
            if (SvSurvival.SURV.equals(w.getName())) {
                double dx = PVP_X - l.getX();
                if (Math.abs(dx) < 50) for (int z = -20; z <= 20; z += 4) for (int y = -4; y <= 14; y += 3)
                    p.spawnParticle(Particle.DUST, PVP_X + 0.5, l.getY() + y, l.getZ() + z, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.RED, 2.2f));
                if (Math.abs(l.getX()) < 40 && Math.abs(l.getZ()) < 40) { int y = ex.hubY(w);
                    p.spawnParticle(Particle.FALLING_WATER, 0.5, y + 8.6, 0.5, 14, 1.2, 0.1, 1.2, 0);
                    p.spawnParticle(Particle.SPLASH, 0.5, y + 6.3, 0.5, 10, 1.0, 0.1, 1.0, 0.1);
                    p.spawnParticle(Particle.SPLASH, 0.5, y + 2.2, 0.5, 14, 2.4, 0.1, 2.4, 0.1);
                    p.spawnParticle(Particle.REVERSE_PORTAL, 0.5, y + 3, 24.5, 12, 1, 1.2, 0.1, 0.05); }
            } else if (SvSurvival.MARKET.equals(w.getName()) && Math.abs(l.getX()) < 30 && Math.abs(l.getZ()) < 30)
                p.spawnParticle(Particle.REVERSE_PORTAL, 0.5, SvExtras.MY + 3, 0.5, 12, 1, 1.2, 0.1, 0.05);
        }
    }

    // ---------------- hlavy po nabitém creeperu ----------------
    @EventHandler public void creeperHeads(EntityDeathEvent e) {
        if (!(e.getEntity().getLastDamageCause() instanceof EntityDamageByEntityEvent d) || !(d.getDamager() instanceof Creeper c) || !c.isPowered()) return;
        LivingEntity v = e.getEntity(); EntityType t = v.getType();
        if (t == EntityType.ZOMBIE || t == EntityType.SKELETON || t == EntityType.WITHER_SKELETON || t == EntityType.CREEPER || t == EntityType.PIGLIN) return;   // ty padají i ve vanille
        ItemStack h = new ItemStack(Material.PLAYER_HEAD); SkullMeta m = (SkullMeta) h.getItemMeta();
        if (v instanceof Player p) { m.setPlayerProfile(p.getPlayerProfile()); m.displayName(U.c("&e☠ Hlava hráče " + p.getName())); }
        else { var pr = headProfile(t); if (pr == null) return;
            m.setPlayerProfile(pr); m.displayName(U.c("&e☠ Hlava " + CZ.getOrDefault(t, t.name().toLowerCase().replace('_', ' ')))); }
        h.setItemMeta(m); e.getDrops().add(h);
    }

    /** opraví staré hlavy „Hlava: cow“ (bez textury) na hlavy s texturou a českým názvem */
    private void fixHeads(org.bukkit.inventory.Inventory inv) {
        for (ItemStack it : inv.getContents()) {
            if (it == null || it.getType() != Material.PLAYER_HEAD || !it.hasItemMeta()) continue;
            SkullMeta m = (SkullMeta) it.getItemMeta(); if (!m.hasDisplayName()) continue;
            String dn = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(m.displayName());
            if (!dn.startsWith("☠ Hlava: ")) continue;
            String id = dn.substring(9).trim().toUpperCase().replace(' ', '_');
            EntityType t; try { t = EntityType.valueOf(id); } catch (IllegalArgumentException ex2) { continue; }
            Material vanilla = switch (t) { case CREEPER -> Material.CREEPER_HEAD; case ZOMBIE -> Material.ZOMBIE_HEAD; case SKELETON -> Material.SKELETON_SKULL;
                case WITHER_SKELETON -> Material.WITHER_SKELETON_SKULL; case PIGLIN -> Material.PIGLIN_HEAD; case ENDER_DRAGON -> Material.DRAGON_HEAD; default -> null; };
            if (vanilla != null) { it.setType(vanilla); var vm = it.getItemMeta(); vm.displayName(U.c("&e☠ Hlava " + CZ.getOrDefault(t, id.toLowerCase()))); it.setItemMeta(vm); continue; }
            var pr = headProfile(t); if (pr == null) continue;
            m.setPlayerProfile(pr); m.displayName(U.c("&e☠ Hlava " + CZ.getOrDefault(t, id.toLowerCase()))); it.setItemMeta(m);
        }
    }
    @EventHandler public void fixJoin(org.bukkit.event.player.PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> { fixHeads(e.getPlayer().getInventory()); fixHeads(e.getPlayer().getEnderChest()); }, 60); }
    @EventHandler public void fixOpen(org.bukkit.event.inventory.InventoryOpenEvent e) { fixHeads(e.getInventory()); fixHeads(e.getPlayer().getInventory()); }

    // ---------------- elitní moby a boss ----------------
    @EventHandler public void spawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL || !SvSurvival.SURV.equals(e.getLocation().getWorld().getName()) || rnd.nextInt(100) >= 9) return;
        LivingEntity m = e.getEntity();
        switch (m.getType()) {
            case ZOMBIE -> { elite(m, "&c☠ Hnijící rytíř", 50); var q = m.getEquipment(); m.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(7);
                ItemStack s = new ItemStack(Material.IRON_SWORD); s.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 2); 
                m.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false)); }
            case SKELETON -> { elite(m, "&c☠ Lovec", 40); var q = m.getEquipment(); 
                ItemStack b = new ItemStack(Material.BOW); b.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.POWER, 3); q.setItemInMainHand(b); m.setGlowing(true); }
            case SPIDER -> { elite(m, "&c☠ Tkadlec", 36); m.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false));
                m.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, PotionEffect.INFINITE_DURATION, 2, false, false)); }
            case CREEPER -> { elite(m, "&b☠ Bouřný creeper", 30); ((Creeper) m).setPowered(true); }
            default -> {}
        }
    }
    // ---------------- vlastní vzhled: brnění z resource packu + otáčivé efekty ----------------
    /** kus výstroje se vzhledem z resource packu (assets/squarestar/equipment/<asset>.json) */
    static ItemStack piece(Material mat, String asset) {
        ItemStack it = new ItemStack(mat); var meta = it.getItemMeta();
        var eq = meta.getEquippable(); eq.setModel(new org.bukkit.NamespacedKey("squarestar", asset)); meta.setEquippable(eq);
        it.setItemMeta(meta); return it;
    }
    /** celá sada na humanoida (zombie, kostlivec, wither kostlivec) */
    static void suit(LivingEntity m, String asset) {
        var q = m.getEquipment(); if (q == null) return;
        q.setHelmet(piece(Material.IRON_HELMET, asset)); q.setChestplate(piece(Material.IRON_CHESTPLATE, asset));
        q.setLeggings(piece(Material.IRON_LEGGINGS, asset)); q.setBoots(piece(Material.IRON_BOOTS, asset));
        q.setLeggingsDropChance(0); q.setBootsDropChance(0);
    }
    /** efekty se (znovu) nasadí, kdykoli se elitní mob/boss objeví ve světě (i po restartu) */
    @EventHandler public void fxAdd(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) {
        if (!(e.getEntity() instanceof LivingEntity m) || FX.containsKey(m.getUniqueId())) return;
        boolean boss = m.getScoreboardTags().contains("sv_boss");
        if (!boss && !m.getScoreboardTags().contains("sv_elite")) return;
        Bukkit.getScheduler().runTask(pl, () -> {
            if (!m.isValid() || FX.containsKey(m.getUniqueId())) return;
            skins.attach(m);
        });
    }
    final MobSkins skins;
    private static final Map<UUID, Object[]> FX = new HashMap<>();   // klíč -> {display, úhel, rychlost, měřítko, výška, mob}
    private boolean fxTask;
    /** otáčivý model nad/na mobovi; mizí s ním */
    void fx(LivingEntity m, String id, float scale, float y, float speed) {
        org.bukkit.entity.ItemDisplay d = m.getWorld().spawn(m.getLocation(), org.bukkit.entity.ItemDisplay.class, e -> {
            e.setItemStack(SvItems.item(id, 1)); e.setPersistent(false); e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); e.setInterpolationDuration(10);
            e.setTransformation(fxTr(0, scale, y)); });
        m.addPassenger(d); FX.put(m.getUniqueId(), new Object[]{d, 0f, speed, scale, y, m.getUniqueId()});
        if (!fxTask) { fxTask = true; Bukkit.getScheduler().runTaskTimer(pl, this::fxTick, 10, 10); }
    }
    /** druhý efekt na stejném mobovi (boss) */
    void fx2(LivingEntity m, String id, float scale, float y, float speed) {
        org.bukkit.entity.ItemDisplay d = m.getWorld().spawn(m.getLocation(), org.bukkit.entity.ItemDisplay.class, e -> {
            e.setItemStack(SvItems.item(id, 1)); e.setPersistent(false); e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); e.setInterpolationDuration(10);
            e.setTransformation(fxTr(0, scale, y)); });
        m.addPassenger(d); FX.put(UUID.randomUUID(), new Object[]{d, 0f, speed, scale, y, m.getUniqueId()});
    }
    private static org.bukkit.util.Transformation fxTr(float a, float scale, float y) {
        return new org.bukkit.util.Transformation(new org.joml.Vector3f(0, y, 0), new org.joml.Quaternionf().rotateY(a).rotateX(-(float) Math.PI / 2), new org.joml.Vector3f(scale, scale, scale), new org.joml.Quaternionf());
    }
    private void fxTick() {
        for (var it = FX.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next(); Object[] v = en.getValue(); var d = (org.bukkit.entity.ItemDisplay) v[0];
            var mob = Bukkit.getEntity((UUID) v[5]);
            if (mob == null || !mob.isValid() || mob.isDead() || !d.isValid()) { d.remove(); it.remove(); continue; }
            float a = (float) v[1] + (float) v[2] * (float) Math.PI; v[1] = a;
            d.setInterpolationDelay(0); d.setTransformation(fxTr(a, (float) v[3], (float) v[4]));
        }
    }
    private void elite(LivingEntity m, String name, double hp) {
        m.customName(U.c(name)); m.setCustomNameVisible(true); m.addScoreboardTag("sv_elite");
        m.getAttribute(Attribute.MAX_HEALTH).setBaseValue(hp); m.setHealth(hp);
        var q = m.getEquipment(); if (q != null) { q.setHelmetDropChance(0); q.setChestplateDropChance(0); q.setItemInMainHandDropChance(0); }
    }
    @EventHandler public void eliteDeath(EntityDeathEvent e) {
        LivingEntity v = e.getEntity(); boolean boss = v.getScoreboardTags().contains("sv_boss");
        if (!boss && !v.getScoreboardTags().contains("sv_elite")) return;
        Player k = v.getKiller(); e.getDrops().add(new ItemStack(Material.GOLD_INGOT, boss ? 8 : 2 + rnd.nextInt(3)));
        if (boss) { e.getDrops().add(new ItemStack(Material.DIAMOND, 3 + rnd.nextInt(3))); e.getDrops().add(new ItemStack(Material.NETHERITE_SCRAP, 1 + rnd.nextInt(2))); e.setDroppedExp(300); }
        else if (rnd.nextInt(5) == 0) e.getDrops().add(new ItemStack(Material.DIAMOND));
        if (k != null && pl.coins != null) { int c = boss ? 250 : 25; pl.coins.add(k, c, boss ? "boss dungeonu" : "elitní mob");
            U.msg(k, boss ? "&6&l☠ Porazil jsi &4Strážce hrobky&6! &e+" + c + " ⛃" : "&6Elitní mob poražen &e+" + c + " ⛃"); k.playSound(k, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f); }
        if (boss) Bukkit.broadcast(U.c("&6" + (k != null ? k.getName() : "Někdo") + " &7porazil &4Strážce hrobky &7v survivalu!"));
    }
}
