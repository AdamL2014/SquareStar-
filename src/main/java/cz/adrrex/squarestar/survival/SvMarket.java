package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;

/**
 * Fyzické tržiště v survivalu: mřížka pozemků 32×32 (2×2 chunky) s cestami. Pozemek si pronajmeš
 * (500 ⛃ / 30 dní, nebo bez nájmu s provizí 10 % z prodeje) a postavíš si obchod sám.
 * Prodej: truhla/sud + cedulka "sell" a cena za kus. Kupující si věc vezme a při odchodu z pozemku se mu strhnou mince.
 */
public final class SvMarket implements Listener {
    static final int PLOT = 32, ROAD = 6, CELL = PLOT + ROAD, RENT = 500, COMMISSION = 10;
    static final long MONTH = 30L * 24 * 3600 * 1000;

    static final class Plot { int i; UUID owner; boolean commission; long until; final Set<UUID> members = new HashSet<>(); }
    static final class Debt { Location chest; ItemStack key; int count; int price; int plot; }

    private final SquareStar pl; private final SvSurvival sv;
    private final File file;
    String world; int x0, z0, y, n; boolean built;
    final List<Plot> plots = new ArrayList<>();
    final Map<UUID, Integer> earnings = new HashMap<>();
    private final Map<UUID, List<Debt>> debts = new HashMap<>();
    private final Map<UUID, Map<String, Object[]>> snap = new HashMap<>();   // otevřená prodejní truhla → stav před

    public SvMarket(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; file = new File(pl.getDataFolder(), "market.yml");
        load(); Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::expire, 20 * 60, 20 * 60);
    }

    // ---------------- data ----------------
    private void load() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        world = c.getString("world", SvSurvival.SURV); x0 = c.getInt("x0"); z0 = c.getInt("z0"); y = c.getInt("y"); n = c.getInt("n"); built = c.getBoolean("built");
        for (int i = 0; i < n * n; i++) { Plot p = new Plot(); p.i = i; var s = c.getConfigurationSection("p" + i);
            if (s != null && s.getString("owner") != null) { p.owner = UUID.fromString(s.getString("owner")); p.commission = s.getBoolean("commission"); p.until = s.getLong("until");
                for (String m : s.getStringList("members")) p.members.add(UUID.fromString(m)); }
            plots.add(p); }
        var e = c.getConfigurationSection("earn"); if (e != null) for (String k : e.getKeys(false)) earnings.put(UUID.fromString(k), e.getInt(k));
    }
    void save() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("world", world); c.set("x0", x0); c.set("z0", z0); c.set("y", y); c.set("n", n); c.set("built", built);
        for (Plot p : plots) if (p.owner != null) { c.set("p" + p.i + ".owner", p.owner.toString()); c.set("p" + p.i + ".commission", p.commission); c.set("p" + p.i + ".until", p.until);
            c.set("p" + p.i + ".members", p.members.stream().map(UUID::toString).toList()); }
        for (var e : earnings.entrySet()) c.set("earn." + e.getKey(), e.getValue());
        try { c.save(file); } catch (Exception ex) { pl.getLogger().warning("market.yml: " + ex.getMessage()); }
    }

    // ---------------- geometrie ----------------
    boolean inMarket(Location l) {
        if (!built || l.getWorld() == null || !l.getWorld().getName().equals(world)) return false;
        int dx = l.getBlockX() - x0, dz = l.getBlockZ() - z0, size = n * CELL + ROAD;
        return dx >= 0 && dz >= 0 && dx < size && dz < size;
    }
    /** pozemek na této pozici, nebo null (cesta / mimo tržiště) */
    Plot plotAt(Location l) {
        if (!inMarket(l)) return null;
        int dx = l.getBlockX() - x0 - ROAD, dz = l.getBlockZ() - z0 - ROAD;
        if (dx < 0 || dz < 0) return null;
        int gx = dx / CELL, gz = dz / CELL; if (gx >= n || gz >= n || dx % CELL >= PLOT || dz % CELL >= PLOT) return null;
        return plots.get(gz * n + gx);
    }
    int[] corner(int i) { return new int[]{x0 + ROAD + (i % n) * CELL, z0 + ROAD + (i / n) * CELL}; }
    private boolean may(Player p, Plot pt) { return SvLife.bypass(p) || pt != null && pt.owner != null && (pt.owner.equals(p.getUniqueId()) || pt.members.contains(p.getUniqueId())); }

    // ---------------- stavba tržiště (admin) ----------------
    public void build(Player admin, int size) {
        if (built) { U.msg(admin, "&cTržiště už stojí na &f" + x0 + " " + y + " " + z0 + "&c. Smazat: &e/ss trh zbourat"); return; }
        Location l = admin.getLocation(); World w = l.getWorld();
        if (!w.getName().equals(SvSurvival.SURV)) { U.msg(admin, "&cStav tržiště v survival světě."); return; }
        int total = size * CELL + ROAD, bx = l.getBlockX(), bz = l.getBlockZ();
        if (sv.life != null) for (int dx = 0; dx <= total; dx += 8) for (int dz = 0; dz <= total; dz += 8)
            if (sv.life.plotAt(new Location(w, bx + dx, 64, bz + dz)) != null) { U.msg(admin, "&cV místě je něčí rezidence – vyber jiné místo."); return; }
        world = w.getName(); x0 = bx; z0 = bz; y = l.getBlockY(); n = size; plots.clear();
        for (int i = 0; i < n * n; i++) { Plot p = new Plot(); p.i = i; plots.add(p); }
        U.msg(admin, "&e⏳ Stavím tržiště " + total + "×" + total + " bloků (" + n * n + " pozemků)… chvíli to potrvá.");
        new org.bukkit.scheduler.BukkitRunnable() { int x = 0;
            @Override public void run() {
                for (int k = 0; k < 2 && x < total; k++, x++) for (int z = 0; z < total; z++) column(w, bx + x, bz + z, x, z);
                if (x >= total) { cancel(); built = true; save(); decorate(w); U.msg(admin, "&a✔ Tržiště hotové! &7Pozemky: &f" + n * n + " &7• hráči: &e/trh"); }
            }
        }.runTaskTimer(pl, 1, 1);
    }
    private void column(World w, int x, int z, int lx, int lz) {
        boolean road = lx % CELL < ROAD || lz % CELL < ROAD;
        for (int yy = y; yy < y + 40; yy++) { Block b = w.getBlockAt(x, yy, z); if (!b.getType().isAir()) b.setType(Material.AIR, false); }
        w.getBlockAt(x, y - 1, z).setType(road ? ((lx + lz) % 7 == 0 ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS) : Material.GRASS_BLOCK, false);
        for (int yy = y - 2; yy > y - 20; yy--) { Block b = w.getBlockAt(x, yy, z); if (b.getType().isSolid()) break; b.setType(yy > y - 4 ? Material.DIRT : Material.STONE, false); }
    }
    private void decorate(World w) {
        for (int gx = 0; gx <= n; gx++) for (int gz = 0; gz <= n; gz++) {      // lampy na křižovatkách
            int x = x0 + gx * CELL + ROAD / 2, z = z0 + gz * CELL + ROAD / 2;
            w.getBlockAt(x, y, z).setType(Material.ANDESITE_WALL); w.getBlockAt(x, y + 1, z).setType(Material.ANDESITE_WALL);
            w.getBlockAt(x, y + 2, z).setType(Material.ANDESITE_WALL); w.getBlockAt(x, y + 3, z).setType(Material.LANTERN);
        }
        for (Plot p : plots) sign(w, p);
    }
    /** cedule u vstupu na pozemek */
    void sign(World w, Plot p) {
        int[] c = corner(p.i); Block b = w.getBlockAt(c[0] - 1, y, c[1] + PLOT / 2);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof org.bukkit.block.data.Rotatable r) { r.setRotation(BlockFace.WEST); b.setBlockData(r, false); }
        if (b.getState() instanceof Sign s) {
            var f = s.getSide(Side.FRONT); f.line(0, U.c("&6&lPozemek " + (p.i + 1)));
            if (p.owner == null) { f.line(1, U.c("&a✔ VOLNÝ")); f.line(2, U.c("&7" + RENT + " ⛃/měsíc")); f.line(3, U.c("&8/trh pronajmout")); }
            else { f.line(1, U.c("&f" + Bukkit.getOfflinePlayer(p.owner).getName())); f.line(2, U.c(p.commission ? "&7provize " + COMMISSION + " %" : "&7nájem")); f.line(3, U.c("")); }
            s.setWaxed(true); s.update(true, false);
        }
    }

    // ---------------- /trh ----------------
    public void cmd(Player p, String[] a) {
        if (!built) { U.msg(p, "&7🛒 Tržiště se teprve staví. Zkus to později."); return; }
        String sub = a.length > 0 ? a[0].toLowerCase() : "";
        Plot here = plotAt(p.getLocation());
        Plot mine = plots.stream().filter(x -> p.getUniqueId().equals(x.owner)).findFirst().orElse(null);
        switch (sub) {
            case "pronajmout", "rent" -> {
                if (here == null) { U.msg(p, "&cPostav se na volný pozemek na tržišti."); return; }
                if (here.owner != null) { U.msg(p, "&cTenhle pozemek už má &f" + Bukkit.getOfflinePlayer(here.owner).getName()); return; }
                if (mine != null) { U.msg(p, "&cUž máš pozemek č. " + (mine.i + 1) + ". &7Uvolni ho: &e/trh zrusit"); return; }
                boolean prov = a.length > 1 && a[1].toLowerCase().startsWith("prov");
                if (a.length < 2) { U.msg(p, "&6🛒 Vyber si, jak platit:\n&e/trh pronajmout mesic &7– " + RENT + " ⛃ na 30 dní, prodeje celé tvoje\n&e/trh pronajmout provize &7– bez nájmu, server si vezme " + COMMISSION + " % z každého prodeje"); return; }
                if (!prov && !pl.coins.pay(p, RENT)) return;
                here.owner = p.getUniqueId(); here.commission = prov; here.until = prov ? 0 : System.currentTimeMillis() + MONTH; here.members.clear(); save(); sign(p.getWorld(), here);
                U.msg(p, "&a✔ Pozemek č. " + (here.i + 1) + " je tvůj! &7Postav si obchod. Prodej: truhla + cedulka &fsell &7a cena za kus na 2. řádku.");
            }
            case "prodlouzit", "extend" -> { if (mine == null || mine.commission) { U.msg(p, "&cNemáš pozemek s nájmem."); return; }
                if (!pl.coins.pay(p, RENT)) return; mine.until = Math.max(mine.until, System.currentTimeMillis()) + MONTH; save(); U.msg(p, "&a✔ Nájem prodloužen o 30 dní."); }
            case "zrusit", "cancel" -> { if (mine == null) { U.msg(p, "&cNemáš pozemek."); return; } release(mine); U.msg(p, "&ePozemek uvolněn."); }
            case "pridat", "add" -> { if (mine == null || a.length < 2) { U.msg(p, "&7Použití: &e/trh pridat <hráč>"); return; } Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { U.msg(p, "&cHráč není online."); return; } mine.members.add(t.getUniqueId()); save(); U.msg(p, "&a" + t.getName() + " může stavět na tvém pozemku."); }
            case "odebrat", "remove" -> { if (mine == null || a.length < 2) { U.msg(p, "&7Použití: &e/trh odebrat <hráč>"); return; }
                mine.members.removeIf(u -> a[1].equalsIgnoreCase(Bukkit.getOfflinePlayer(u).getName())); save(); U.msg(p, "&e" + a[1] + " odebrán."); }
            case "vydelek", "earnings" -> payout(p, true);
            default -> {
                if (here != null) { U.msg(p, "&6🛒 Pozemek č. " + (here.i + 1) + (here.owner == null ? " &a– volný &7(&e/trh pronajmout&7)" : " &7– &f" + Bukkit.getOfflinePlayer(here.owner).getName())); }
                if (mine != null) U.msg(p, "&7Tvůj pozemek: &fč. " + (mine.i + 1) + " &7• " + (mine.commission ? "provize " + COMMISSION + " %" : "nájem do &f" + new java.text.SimpleDateFormat("d.M.").format(new Date(mine.until))) + " &7• &e/trh vydelek");
                if (!inMarket(p.getLocation())) {
                    Location c = new Location(Bukkit.getWorld(world), x0 + (n * CELL + ROAD) / 2.0, y, z0 - 2);
                    if (!p.getWorld().getName().equals(world)) { U.msg(p, "&7🛒 Tržiště je v &fsurvival světě &7na &f" + c.getBlockX() + " " + y + " " + c.getBlockZ()); return; }
                    p.setCompassTarget(c);
                    U.msg(p, "&6🛒 Tržiště: &f" + c.getBlockX() + " " + y + " " + c.getBlockZ() + " &7(" + (int) p.getLocation().distance(c) + " bloků, směr " + dir(p.getLocation(), c) + "&7) – kompas ukazuje cestu");
                }
            }
        }
    }
    private static String dir(Location f, Location t) {
        double a = Math.toDegrees(Math.atan2(-(t.getX() - f.getX()), t.getZ() - f.getZ())); a = (a + 360) % 360;
        String[] d = {"jih", "jihozápad", "západ", "severozápad", "sever", "severovýchod", "východ", "jihovýchod"};
        return "&f" + d[(int) Math.round(a / 45) % 8];
    }
    private void release(Plot p) { p.owner = null; p.members.clear(); p.until = 0; save(); World w = Bukkit.getWorld(world); if (w != null) sign(w, p); }
    private void expire() {
        long now = System.currentTimeMillis();
        for (Plot p : plots) if (p.owner != null && !p.commission && p.until > 0) {
            if (now > p.until) { Player o = Bukkit.getPlayer(p.owner); if (o != null) U.msg(o, "&c🛒 Nájem pozemku č. " + (p.i + 1) + " vypršel – pozemek je zase volný."); release(p); }
            else if (p.until - now < 24 * 3600 * 1000L && now % (3600 * 1000L) < 60_000) { Player o = Bukkit.getPlayer(p.owner); if (o != null) U.msg(o, "&e🛒 Nájem pozemku vyprší do 24 h – &f/trh prodlouzit"); }
        }
    }
    private void payout(Player p, boolean tell) {
        int v = earnings.getOrDefault(p.getUniqueId(), 0);
        if (v <= 0) { if (tell) U.msg(p, "&7Zatím nic nevyděláno."); return; }
        earnings.remove(p.getUniqueId()); save(); pl.coins.add(p, v, "trh"); U.msg(p, "&a🛒 +" + v + " ⛃ z tvého obchodu!");
    }
    @EventHandler public void join(PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> { payout(e.getPlayer(), false); evict(e.getPlayer()); oldStall(e.getPlayer()); }, 60); }
    @EventHandler public void world(PlayerChangedWorldEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> evict(e.getPlayer()), 5); }
    /** věci ze sudu ve starém stánku vrátí majiteli do inventáře (co se nevejde, padne k nohám) */
    private void oldStall(Player p) {
        if (sv.extras == null || !p.isOnline()) return;
        World m = Bukkit.getWorld(SvSurvival.MARKET); if (m == null) return;
        for (int i = 0; i < SvExtras.STALLS; i++) {
            var st = sv.extras.stalls[i]; if (st == null || !p.getUniqueId().equals(st.owner)) continue;
            Block b = sv.extras.barrel(m, i); int n = 0;
            if (b.getState() instanceof Container c) { for (ItemStack it : c.getInventory().getContents()) if (it != null && !it.getType().isAir()) { n += it.getAmount();
                for (ItemStack over : p.getInventory().addItem(it.clone()).values()) p.getWorld().dropItemNaturally(p.getLocation(), over); } c.getInventory().clear(); }
            sv.extras.stalls[i] = null; sv.extras.saveStalls();
            pl.coins.add(p, SvExtras.RENT, "trh");
            U.msg(p, "&e🛒 Tvůj stánek ze starého tržiště je zrušený: &fvrátil jsem ti " + n + " věcí z jeho sudu &e+ peníze za pronájem (" + SvExtras.RENT + " ⛃).");
        }
    }
    /** staré tržiště (zvláštní svět) je zrušené – kdo v něm je, jde zpátky do survivalu */
    private void evict(Player p) {
        if (!p.isOnline() || !p.getWorld().getName().equals(SvSurvival.MARKET) || SvLife.bypass(p)) return;
        Location h = sv.life != null ? sv.life.home(p) : null;
        if (h == null) h = Bukkit.getWorld(SvSurvival.SURV) != null ? Bukkit.getWorld(SvSurvival.SURV).getSpawnLocation() : null;
        if (h == null) return;
        p.teleportAsync(h);
        U.msg(p, "&e🛒 Staré tržiště je zrušené. &7Nové je přímo v survivalu – cestu ukáže &f/trh");
    }

    // ---------------- ochrana ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void brk(BlockBreakEvent e) { guard(e.getPlayer(), e.getBlock(), e); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void plc(BlockPlaceEvent e) { guard(e.getPlayer(), e.getBlock(), e); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void bucket(PlayerBucketEmptyEvent e) { guard(e.getPlayer(), e.getBlock(), e); }
    private void guard(Player p, Block b, org.bukkit.event.Cancellable e) {
        if (!inMarket(b.getLocation())) return;
        Plot pt = plotAt(b.getLocation());
        if (!may(p, pt)) { e.setCancelled(true); U.bar(p, pt == null ? "&c🛒 Cesty na tržišti nejdou měnit" : "&c🛒 Tohle není tvůj pozemek"); }
    }
    @EventHandler public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> inMarket(b.getLocation())); }
    @EventHandler(priority = EventPriority.HIGH) public void pvp(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player && inMarket(e.getEntity().getLocation()) && (e.getDamager() instanceof Player || e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void hopper(InventoryMoveItemEvent e) {
        Location l = e.getSource().getLocation(); if (l != null && inMarket(l) && priceOf(e.getSource()) != null) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH) public void openOther(PlayerInteractEvent e) {
        Block b = e.getClickedBlock(); if (b == null || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || !inMarket(b.getLocation())) return;
        if (!(b.getState() instanceof Container c)) return;
        Plot pt = plotAt(b.getLocation());
        if (!may(e.getPlayer(), pt) && priceOf(c.getInventory()) == null) { e.setCancelled(true); U.bar(e.getPlayer(), "&c🛒 Tahle truhla není na prodej"); }
    }

    // ---------------- cedulka "sell" ----------------
    @EventHandler(priority = EventPriority.HIGH) public void signMake(SignChangeEvent e) {
        String l0 = plain(e.line(0)); if (!l0.replaceAll("[\\[\\]]", "").trim().equalsIgnoreCase("sell")) return;
        Player p = e.getPlayer(); Plot pt = plotAt(e.getBlock().getLocation());
        if (pt == null || !may(p, pt)) { U.msg(p, "&cProdávat můžeš jen na svém pozemku na tržišti."); e.line(0, U.c("&8sell")); return; }
        int price; try { price = Integer.parseInt(plain(e.line(1)).replaceAll("[^0-9]", "")); } catch (Exception ex) { price = 0; }
        if (price <= 0) { U.msg(p, "&cNa 2. řádek napiš cenu za kus, např. &f50"); return; }
        e.line(0, U.c("&2&l[SELL]")); e.line(1, U.c("&6" + price + " ⛃/ks")); if (plain(e.line(2)).isBlank()) e.line(2, U.c("&7vezmi si a odejdi"));
        U.msg(p, "&a✔ Prodejní cedulka hotová – věci v truhle u ní stojí &e" + price + " ⛃ &aza kus.");
    }
    private static String plain(net.kyori.adventure.text.Component c) { return c == null ? "" : PlainTextComponentSerializer.plainText().serialize(c); }
    /** cena za kus pro truhlu/sud (cedulka [SELL] na ní nebo nad ní), nebo null */
    Integer priceOf(Inventory inv) {
        InventoryHolder h = inv.getHolder();
        List<Block> blocks = new ArrayList<>();
        if (h instanceof DoubleChest dc) { if (dc.getLeftSide() instanceof Container l) blocks.add(l.getBlock()); if (dc.getRightSide() instanceof Container r) blocks.add(r.getBlock()); }
        else if (h instanceof Container c) blocks.add(c.getBlock());
        for (Block b : blocks) for (BlockFace f : new BlockFace[]{BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block s = b.getRelative(f); if (!(s.getState() instanceof Sign sg)) continue;
            if (f != BlockFace.UP && !(s.getBlockData() instanceof WallSign ws && ws.getFacing() == f)) continue;
            String l0 = plain(sg.getSide(Side.FRONT).line(0)); if (!l0.equals("[SELL]")) continue;
            try { int v = Integer.parseInt(plain(sg.getSide(Side.FRONT).line(1)).replaceAll("[^0-9]", "")); if (v > 0) return v; } catch (Exception ignored) { }
        }
        return null;
    }

    // ---------------- nákup: vezmi si a odejdi ----------------
    private static String key(ItemStack it) { ItemStack k = it.clone(); k.setAmount(1); return Base64.getEncoder().encodeToString(k.serializeAsBytes()); }
    private static Map<String, Object[]> count(Inventory inv) {
        Map<String, Object[]> m = new HashMap<>();
        for (ItemStack it : inv.getContents()) if (it != null && !it.getType().isAir()) { String k = key(it); Object[] o = m.computeIfAbsent(k, x -> new Object[]{it.asOne(), 0}); o[1] = (int) o[1] + it.getAmount(); }
        return m;
    }
    @EventHandler public void open(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || e.getInventory().getLocation() == null || !inMarket(e.getInventory().getLocation())) return;
        Plot pt = plotAt(e.getInventory().getLocation()); if (pt == null || pt.owner == null || may(p, pt) && !SvLife.bypass(p)) return;
        if (priceOf(e.getInventory()) == null) return;
        snap.put(p.getUniqueId(), count(e.getInventory()));
    }
    /** kupující smí do truhly vracet jen to, co si z ní vzal */
    @EventHandler(priority = EventPriority.HIGH) public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !snap.containsKey(p.getUniqueId())) return;
        Inventory top = e.getView().getTopInventory();
        boolean intoTop = e.getClickedInventory() == top && (e.getCursor() != null && !e.getCursor().getType().isAir()) || e.isShiftClick() && e.getClickedInventory() != top
                || e.getAction() == InventoryAction.HOTBAR_SWAP && e.getClickedInventory() == top;
        if (!intoTop) return;
        ItemStack it = e.isShiftClick() ? e.getCurrentItem() : e.getAction() == InventoryAction.HOTBAR_SWAP ? p.getInventory().getItem(e.getHotbarButton()) : e.getCursor();
        if (it == null || it.getType().isAir()) return;
        String k = key(it);
        if (!snap.get(p.getUniqueId()).containsKey(k) && debts.getOrDefault(p.getUniqueId(), List.of()).stream().noneMatch(d -> key(d.key).equals(k))) { e.setCancelled(true); U.bar(p, "&c🛒 Do cizí prodejní truhly můžeš vracet jen to, co sis z ní vzal"); }
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p && snap.containsKey(p.getUniqueId()) && e.getRawSlots().stream().anyMatch(s -> s < e.getView().getTopInventory().getSize())) e.setCancelled(true); }
    @EventHandler public void close(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        Map<String, Object[]> before = snap.remove(p.getUniqueId()); if (before == null) return;
        Inventory inv = e.getInventory(); Integer price = priceOf(inv); Location loc = inv.getLocation(); Plot pt = plotAt(loc);
        if (price == null || pt == null) return;
        Map<String, Object[]> after = count(inv);
        Set<String> keys = new HashSet<>(before.keySet()); keys.addAll(after.keySet());
        List<Debt> list = debts.computeIfAbsent(p.getUniqueId(), x -> new ArrayList<>());
        for (String k : keys) {
            int b = before.containsKey(k) ? (int) before.get(k)[1] : 0, a = after.containsKey(k) ? (int) after.get(k)[1] : 0, taken = b - a;
            if (taken == 0) continue;
            Debt d = list.stream().filter(x -> x.chest.equals(loc) && key(x.key).equals(k)).findFirst().orElse(null);
            if (d == null) { if (taken < 0) continue; d = new Debt(); d.chest = loc; d.key = (ItemStack) (before.containsKey(k) ? before.get(k)[0] : after.get(k)[0]); d.price = price; d.plot = pt.i; list.add(d); }
            d.count = Math.max(0, d.count + taken);
        }
        list.removeIf(d -> d.count <= 0);
        int total = list.stream().mapToInt(d -> d.count * d.price).sum();
        if (total > 0) U.bar(p, "&6🛒 Košík: &e" + total + " ⛃ &7– zaplatíš, až odejdeš z pozemku");
        else debts.remove(p.getUniqueId());
    }
    @EventHandler(ignoreCancelled = true) public void move(PlayerMoveEvent e) {
        if (e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        List<Debt> list = debts.get(e.getPlayer().getUniqueId()); if (list == null || list.isEmpty()) return;
        Plot from = plotAt(e.getFrom()), to = plotAt(e.getTo());
        if (from == null || from == to) return;
        if (!settle(e.getPlayer(), from.i)) { e.setCancelled(true); }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void tp(PlayerTeleportEvent e) {
        List<Debt> list = debts.get(e.getPlayer().getUniqueId()); if (list == null || list.isEmpty()) return;
        Plot from = plotAt(e.getFrom()); if (from == null || plotAt(e.getTo()) == from) return;
        if (!settle(e.getPlayer(), from.i)) e.setCancelled(true);
    }
    /** zaplatí nákupy z pozemku; false = nemá dost peněz */
    private boolean settle(Player p, int plotIdx) {
        List<Debt> list = debts.get(p.getUniqueId()); if (list == null) return true;
        List<Debt> mine = list.stream().filter(d -> d.plot == plotIdx).toList(); if (mine.isEmpty()) return true;
        int total = mine.stream().mapToInt(d -> d.count * d.price).sum();
        if (pl.coins.get(p) < total) {
            U.title(p, "&c🛒 Nemáš na to", "&7Košík &e" + total + " ⛃ &7– máš &e" + pl.coins.get(p) + " ⛃ &7• vrať něco do truhly");
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f); return false;
        }
        pl.coins.set(p, pl.coins.get(p) - total);
        Plot pt = plots.get(plotIdx);
        int gain = pt.commission ? total - total * COMMISSION / 100 : total;
        if (pt.owner != null) { Player o = Bukkit.getPlayer(pt.owner);
            if (o != null) { pl.coins.add(o, gain, "trh", true); U.msg(o, "&a🛒 " + p.getName() + " u tebe nakoupil za &e" + total + " ⛃" + (pt.commission ? " &7(provize " + COMMISSION + " %, dostáváš &e" + gain + " ⛃&7)" : "")); }
            else { earnings.merge(pt.owner, gain, Integer::sum); save(); } }
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        U.bar(p, "&a🛒 Zaplaceno &e" + total + " ⛃ &a– díky za nákup!");
        list.removeAll(mine); if (list.isEmpty()) debts.remove(p.getUniqueId());
        return true;
    }
    /** odpojení / smrt s nezaplaceným zbožím: vrátí ho do truhly */
    private void giveBack(Player p, List<ItemStack> drops) {
        List<Debt> list = debts.remove(p.getUniqueId()); if (list == null) return;
        for (Debt d : list) {
            int left = d.count;
            List<ItemStack> src = drops != null ? drops : Arrays.asList(p.getInventory().getContents());
            for (ItemStack it : src) { if (left <= 0) break; if (it == null || !it.isSimilar(d.key)) continue; int t = Math.min(left, it.getAmount()); it.setAmount(it.getAmount() - t); left -= t; }
            int back = d.count - left;
            if (back > 0 && d.chest.getBlock().getState() instanceof Container c) {
                ItemStack r = d.key.clone(); r.setAmount(back);
                for (ItemStack over : c.getInventory().addItem(r).values()) d.chest.getWorld().dropItemNaturally(d.chest.clone().add(0.5, 1, 0.5), over);
            }
        }
        if (drops != null) drops.removeIf(it -> it == null || it.getAmount() <= 0);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { snap.remove(e.getPlayer().getUniqueId()); giveBack(e.getPlayer(), null); }
    @EventHandler(priority = EventPriority.LOW) public void death(PlayerDeathEvent e) { giveBack(e.getPlayer(), e.getDrops()); }
}
