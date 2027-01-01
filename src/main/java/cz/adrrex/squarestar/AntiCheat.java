package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SquareStar ochrana:
 *  - Anti-bot: limit připojení z jedné IP, max účtů na IP, ochrana proti záplavě nových hráčů, ověření „klikni na zelený blok“ při 1. připojení.
 *  - Anti-X-ray: zapne vestavěný anti-xray Paperu (rudy schované za kamenem, dokud k nim nejsi blízko).
 *  - Anti-fly: hráč, který visí ve vzduchu bez povolení, je vrácen na zem; po opakování vyhozen.
 *  - Anti-reach / anti-autoclicker: útok na moc velkou vzdálenost nebo nelidsky rychlé klikání se zruší.
 * Admin s /ss bypass je vyjmut. Hlášení jdou adminům do chatu a do konzole.
 */
public class AntiCheat implements Listener {
    private final SquareStar pl;
    private final Map<String, Deque<Long>> ipJoins = new ConcurrentHashMap<>();
    private final Deque<Long> newJoins = new ArrayDeque<>();
    private final Map<UUID, Integer> air = new HashMap<>(), flags = new HashMap<>();
    private final Map<UUID, Location> ground = new HashMap<>(), lastPos = new HashMap<>();
    private final Map<UUID, Deque<Long>> clicks = new HashMap<>();
    private final Set<UUID> verifying = ConcurrentHashMap.newKeySet(), timers = ConcurrentHashMap.newKeySet();
    private final NamespacedKey VERIFIED;
    static final int MAX_PER_IP = 3, IP_JOINS_PER_MIN = 6, FLOOD_NEW_PER_10S = 8;

    public AntiCheat(SquareStar pl) {
        this.pl = pl; VERIFIED = new NamespacedKey(pl, "verified");
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::flyTick, 20, 1);
        enableAntiXray();
    }

    private static boolean exempt(Player p) { return cz.adrrex.squarestar.survival.SvLife.bypass(p); }
    private void alert(String msg) {
        pl.getLogger().warning("[AntiCheat] " + net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(U.c(msg)));
        for (Player a : Bukkit.getOnlinePlayers()) if (a.isOp()) a.sendMessage(U.c("&c[🛡 AntiCheat] &7" + msg));
    }

    // ---------------- Anti-X-ray (Paper) ----------------
    private void enableAntiXray() {
        try {
            Path f = Bukkit.getWorldContainer().toPath().resolve("config/paper-world-defaults.yml");
            if (!Files.exists(f)) return;
            String s = Files.readString(f);
            String a = "anti-xray:\n    enabled: false";
            if (s.contains(a)) { Files.writeString(f, s.replace(a, "anti-xray:\n    enabled: true")); pl.getLogger().info("Anti-X-ray zapnut v paper-world-defaults.yml – projeví se po dalším restartu."); }
        } catch (Exception e) { pl.getLogger().warning("Anti-X-ray: nelze upravit config: " + e.getMessage()); }
    }

    // ---------------- Anti-bot ----------------
    @EventHandler(priority = EventPriority.HIGH) public void pre(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        String ip = e.getAddress().getHostAddress(); long now = System.currentTimeMillis();
        Deque<Long> d = ipJoins.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (d) { while (!d.isEmpty() && now - d.peekFirst() > 60_000) d.pollFirst(); d.addLast(now);
            if (d.size() > IP_JOINS_PER_MIN) { e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, U.c("&c&lMoc připojení\n\n&7Zkus to znovu za minutu.")); return; } }
        long same = Bukkit.getOnlinePlayers().stream().filter(p -> p.getAddress() != null && ip.equals(p.getAddress().getAddress().getHostAddress())).count();
        if (same >= MAX_PER_IP) { e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, U.c("&c&lMoc účtů z jedné sítě\n\n&7Z jedné IP mohou hrát max " + MAX_PER_IP + " hráči.")); return; }
        if (!Bukkit.getOfflinePlayer(e.getUniqueId()).hasPlayedBefore()) synchronized (newJoins) {
            while (!newJoins.isEmpty() && now - newJoins.peekFirst() > 10_000) newJoins.pollFirst();
            newJoins.addLast(now);
            if (newJoins.size() > FLOOD_NEW_PER_10S) { e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, U.c("&c&lServer je chráněn proti botům\n\n&7Připojuje se moc nových hráčů naráz.\n&7Zkus to za 30 sekund.")); alert("Záplava nových připojení – možný bot útok (" + e.getName() + ")"); }
        }
    }

    static final class Verify implements InventoryHolder { Inventory inv; int slot; public Inventory getInventory() { return inv; } }

    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (p.getPersistentDataContainer().has(VERIFIED, PersistentDataType.BYTE) || p.isOp()) return;
        verifying.add(p.getUniqueId());
        tryOpen(p, 0);
    }
    private void tryOpen(Player p, int tries) {
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || !verifying.contains(p.getUniqueId())) return;
            var top = p.getOpenInventory().getTopInventory().getHolder();
            if (!(top instanceof Verify) && p.getOpenInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING && tries < 600) { tryOpen(p, tries + 1); return; }
            Verify v = new Verify(); v.slot = 10 + new Random().nextInt(7);
            v.inv = Bukkit.createInventory(v, 27, U.c("&8🛡 Ověření: klikni na zelený blok"));
            ItemStack red = U.item(Material.RED_STAINED_GLASS_PANE, 1, "&cTady ne");
            for (int i = 0; i < 27; i++) v.inv.setItem(i, red);
            v.inv.setItem(v.slot, U.item(Material.LIME_CONCRETE, 1, "&a&l✔ Jsem hráč", "&7Klikni sem"));
            p.openInventory(v.inv);
            if (timers.add(p.getUniqueId()))   // 90 s na kliknutí – počítá se až od zobrazení ověření
                Bukkit.getScheduler().runTaskLater(pl, () -> { timers.remove(p.getUniqueId()); if (p.isOnline() && verifying.contains(p.getUniqueId())) p.kick(U.c("&c&lOvěření vypršelo\n\n&7Při připojení klikni na &azelený blok&7.")); }, 20 * 90);
        }, tries == 0 ? 60 : 40);
    }
    @EventHandler(priority = EventPriority.LOWEST) public void vClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Verify v) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        if (e.getRawSlot() == v.slot) {
            verifying.remove(p.getUniqueId()); p.getPersistentDataContainer().set(VERIFIED, PersistentDataType.BYTE, (byte) 1);
            p.closeInventory(); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f); U.bar(p, "&a🛡 Ověřeno – vítej na SquareStaru!");
        } else if (e.getRawSlot() >= 0 && e.getRawSlot() < 27) p.kick(U.c("&c&lOvěření selhalo\n\n&7Připoj se znovu a klikni na &azelený blok&7."));
    }
    @EventHandler public void vClose(org.bukkit.event.inventory.InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Verify && e.getPlayer() instanceof Player p && verifying.contains(p.getUniqueId())) tryOpen(p, 1);
    }
    @EventHandler(ignoreCancelled = true) public void vMove(PlayerMoveEvent e) {   // dokud není ověřený, nehne se
        if (verifying.contains(e.getPlayer().getUniqueId()) && e.getFrom().distanceSquared(e.getTo()) > 0.0001 && e.getFrom().getWorld() == e.getTo().getWorld()) {
            Location to = e.getFrom().clone(); to.setYaw(e.getTo().getYaw()); to.setPitch(e.getTo().getPitch()); e.setTo(to); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void vChat(io.papermc.paper.event.player.AsyncChatEvent e) {
        if (verifying.contains(e.getPlayer().getUniqueId())) { e.setCancelled(true); U.bar(e.getPlayer(), "&eNejdřív klikni na zelený blok (ověření)."); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void vCmd(PlayerCommandPreprocessEvent e) {
        if (verifying.contains(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); verifying.remove(u); air.remove(u); flags.remove(u); ground.remove(u); lastPos.remove(u); clicks.remove(u); }

    // ---------------- Anti-fly ----------------
    private void flyTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID u = p.getUniqueId();
            GameMode gm = p.getGameMode();
            if (gm != GameMode.SURVIVAL && gm != GameMode.ADVENTURE || p.getAllowFlight() || p.isFlying() || p.isGliding() || p.isRiptiding() || p.isInsideVehicle()
                    || p.hasPotionEffect(PotionEffectType.LEVITATION) || p.hasPotionEffect(PotionEffectType.SLOW_FALLING) || p.isDead() || exempt(p)
                    || p.getScoreboardTags().contains("ss_nofly_check")) { air.remove(u); continue; }
            Location l = p.getLocation(); Block feet = l.getBlock();
            boolean supported = feet.isLiquid() || feet.getRelative(0, -1, 0).isLiquid() || p.isClimbing() || p.isInPowderedSnow()
                    || feet.getType() == Material.COBWEB || feet.getType() == Material.SCAFFOLDING || feet.getType() == Material.BUBBLE_COLUMN || nearSolid(l, Math.max(.35, p.getWidth() / 2 + .05));
            if (supported) { lastPos.put(u, l.clone()); air.remove(u); ground.put(u, l.clone()); continue; }
            Location last = lastPos.put(u, l.clone()); double dy = last != null && last.getWorld() == l.getWorld() ? l.getY() - last.getY() : 1;
            if (Math.abs(dy) > 0.06) { air.put(u, Math.max(0, air.getOrDefault(u, 0) - 2)); continue; }   // padá/skáče normálně
            int t = air.merge(u, 1, Integer::sum);
            if (t >= 40) {   // 2 s visí ve vzduchu bez opory = létá
                air.remove(u);
                int f = flags.merge(u, 1, Integer::sum);
                Location back = ground.getOrDefault(u, l.getWorld().getHighestBlockAt(l).getLocation().add(0.5, 1, 0.5));
                p.teleport(back); p.setFallDistance(0);
                alert(p.getName() + " visí ve vzduchu (možný fly hack) – vrácen na zem (" + f + "/3)");
                if (f >= 3) { flags.remove(u); p.kick(U.c("&c&lFly hack\n\n&7Létání bez povolení není dovoleno.")); }
            }
        }
    }
    /** pod nohama (do 1,5 bloku) nebo hned vedle je blok s kolizí (i hlava, koberec, květináč, svíčka…) – stojí/šplhá/drží se hrany */
    private static boolean nearSolid(Location l, double r) {
        for (double dx = -r; dx <= r + .01; dx += r / 2) for (double dz = -r; dz <= r + .01; dz += r / 2)
            for (double dy = -1.5; dy <= 0.1; dy += 0.5) { Block b = l.clone().add(dx, dy, dz).getBlock(); if (b.getType().isSolid() || !b.isPassable() || !b.getCollisionShape().getBoundingBoxes().isEmpty()) return true; }
        return false;
    }

    // ---------------- Anti-reach + anti-autoclicker ----------------
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void hit(EntityDamageByEntityEvent e) {
        if (cz.adrrex.squarestar.survival.SvArms.casting || !(e.getDamager() instanceof Player p) || exempt(p) || p.getGameMode() == GameMode.CREATIVE) return;
        double reach = 3.0; var at = p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE); if (at != null) reach = at.getValue();
        var box = e.getEntity().getBoundingBox(); var eye = p.getEyeLocation().toVector();   // k nejbližšímu místu na těle, jinak by obří bossové byli vždycky „moc daleko“
        double dist = eye.distance(new org.bukkit.util.Vector(Math.max(box.getMinX(), Math.min(box.getMaxX(), eye.getX())), Math.max(box.getMinY(), Math.min(box.getMaxY(), eye.getY())), Math.max(box.getMinZ(), Math.min(box.getMaxZ(), eye.getZ()))));
        if (dist > reach + 1.2) { e.setCancelled(true); alert(p.getName() + " útočí na vzdálenost " + String.format(Locale.ROOT, "%.1f", dist) + " bloků (reach)"); return; }
        Deque<Long> c = clicks.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>()); long now = System.currentTimeMillis();
        while (!c.isEmpty() && now - c.peekFirst() > 1000) c.pollFirst(); c.addLast(now);
        if (c.size() > 20) { e.setCancelled(true); if (c.size() == 21) alert(p.getName() + " útočí víc než 20× za sekundu (autoclicker/killaura)"); }
    }
}
