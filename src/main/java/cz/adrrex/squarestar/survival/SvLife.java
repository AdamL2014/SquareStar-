package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.Lang;
import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;

/**
 * Nový survival: normální svět. Hráč si na mapě vybere biom, dostane rezidenci (jeden chunk 16x16, ohraničený),
 * může ji sdílet, banovat otravné hráče a žádat kamarády o teleport (/tpsurvive).
 */
public final class SvLife implements Listener {
    /** výběr na mapě: název cs/en, ikona, slot na mapě, biomy, ve kterých se hledá místo */
    enum Sel {
        TUNDRA("Tundra", "Tundra", Material.SNOW_BLOCK, 4, Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA),
        MOUNTAINS("Hory", "Mountains", Material.STONE, 11, Biome.WINDSWEPT_HILLS, Biome.STONY_PEAKS, Biome.JAGGED_PEAKS),
        FOREST("Les", "Forest", Material.OAK_LOG, 21, Biome.FOREST, Biome.BIRCH_FOREST, Biome.DARK_FOREST),
        JUNGLE("Džungle", "Jungle", Material.JUNGLE_LOG, 33, Biome.JUNGLE, Biome.SPARSE_JUNGLE),
        SAVANNA("Savana", "Savanna", Material.ACACIA_LOG, 29, Biome.SAVANNA, Biome.SAVANNA_PLATEAU),
        DESERT("Poušť", "Desert", Material.SAND, 38, Biome.DESERT),
        SWAMP("Bažina", "Swamp", Material.LILY_PAD, 24, Biome.SWAMP, Biome.MANGROVE_SWAMP),
        COAST("Oceán (pobřeží)", "Ocean (coast)", Material.PRISMARINE, 43, Biome.BEACH);
        final String cs, en; final Material icon; final int slot; final Biome[] biomes;
        Sel(String cs, String en, Material icon, int slot, Biome... b) { this.cs = cs; this.en = en; this.icon = icon; this.slot = slot; this.biomes = b; }
        boolean has(Biome b) { for (Biome x : biomes) if (x.equals(b)) return true; return false; }
    }
    static final class Plot {
        UUID owner; String ownerName, name, biome; int cx, cz;
        final Set<UUID> members = new HashSet<>(), banned = new HashSet<>();
        boolean allowed(UUID u) { return owner.equals(u) || members.contains(u); }
    }
    private static final class MapHolder implements InventoryHolder {
        Inventory inv; @Override public Inventory getInventory() { return inv; }
    }

    private final SquareStar pl; private final SvSurvival sv;
    private final Map<UUID, Plot> plots = new LinkedHashMap<>();
    private final Map<String, int[]> base = new HashMap<>();
    private final File file;
    private final Map<UUID, long[]> lastChunk = new HashMap<>();
    /** žádosti o teleport: cíl -> {kdo, čas} */
    private final Map<UUID, Object[]> tpReq = new HashMap<>();

    public SvLife(SquareStar pl, SvSurvival sv) {
        this.pl = pl; this.sv = sv; file = new File(pl.getDataFolder(), "life.yml"); load();
        Bukkit.getPluginManager().registerEvents(this, pl);
    }

    // ---------------- úložiště ----------------
    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        var ps = y.getConfigurationSection("plots");
        if (ps != null) for (String k : ps.getKeys(false)) {
            Plot p = new Plot(); p.owner = UUID.fromString(k); p.ownerName = ps.getString(k + ".ownerName", "?"); p.name = ps.getString(k + ".name", "");
            p.biome = ps.getString(k + ".biome", "FOREST"); p.cx = ps.getInt(k + ".cx"); p.cz = ps.getInt(k + ".cz");
            for (String s : ps.getStringList(k + ".members")) p.members.add(UUID.fromString(s));
            for (String s : ps.getStringList(k + ".banned")) p.banned.add(UUID.fromString(s));
            plots.put(p.owner, p);
        }
        var bs = y.getConfigurationSection("base");
        if (bs != null) for (String k : bs.getKeys(false)) { var l = bs.getIntegerList(k); if (l.size() == 2) base.put(k, new int[]{l.get(0), l.get(1)}); }
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Plot p : plots.values()) { String k = "plots." + p.owner; y.set(k + ".ownerName", p.ownerName); y.set(k + ".name", p.name); y.set(k + ".biome", p.biome);
            y.set(k + ".cx", p.cx); y.set(k + ".cz", p.cz); y.set(k + ".members", p.members.stream().map(UUID::toString).toList()); y.set(k + ".banned", p.banned.stream().map(UUID::toString).toList()); }
        for (var e : base.entrySet()) y.set("base." + e.getKey(), List.of(e.getValue()[0], e.getValue()[1]));
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("life.yml: " + ex.getMessage()); }
    }

    // ---------------- pomocné ----------------
    private static String t(Player p, String cs, String en) { return Lang.en(p) ? en : cs; }
    private static String selName(Player p, String key) { try { Sel s = Sel.valueOf(key); return t(p, s.cs, s.en); } catch (Exception e) { return key; } }
    public Plot plotOf(UUID u) { return plots.get(u); }
    /** rezidence, do které patří poloha (jen svět survivalu) */
    Plot plotAt(Location l) {
        if (l == null || l.getWorld() == null || !SvSurvival.SURV.equals(l.getWorld().getName())) return null;
        int cx = l.getBlockX() >> 4, cz = l.getBlockZ() >> 4;
        for (Plot p : plots.values()) if (p.cx == cx && p.cz == cz) return p;
        return null;
    }
    boolean denied(Player p, Location l) {
        Plot pl = plotAt(l);
        return pl != null && !pl.allowed(p.getUniqueId());
    }
    public Location home(Player p) {
        Plot pt = plots.get(p.getUniqueId()); World w = sv.world(SvSurvival.SURV);
        if (pt == null || w == null) return null;
        return homeOf(w, pt);
    }
    private Location homeOf(World w, Plot pt) {
        int x = pt.cx * 16 + 8, z = pt.cz * 16 + 8;
        int y = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES).getY() + 1;
        return new Location(w, x + 0.5, y, z + 0.5, 0, 0);
    }
    private static boolean taken(Collection<Plot> all, int cx, int cz) { for (Plot p : all) if (p.cx == cx && p.cz == cz) return true; return false; }

    // ---------------- mapa světa ----------------
    public void openMap(Player p) {
        boolean en = Lang.en(p);
        MapHolder h = new MapHolder();
        Inventory inv = Bukkit.createInventory(h, 54, Component.text(en ? "🗺 World map – choose where to live" : "🗺 Mapa světa – vyber, kde chceš bydlet"));
        h.inv = inv;
        Material[] sea = {Material.BLUE_STAINED_GLASS_PANE, Material.LIGHT_BLUE_STAINED_GLASS_PANE};
        for (int i = 0; i < 54; i++) inv.setItem(i, U.item(sea[(i * 7 + i / 9) % 2], 1, " "));
        for (Sel s : Sel.values()) {   // "kontinenty" kolem ikon
            for (int d : new int[]{-1, 1, -9, 9}) { int sl = s.slot + d; if (sl < 0 || sl > 53 || (d == -1 && s.slot % 9 == 0) || (d == 1 && s.slot % 9 == 8)) continue;
                inv.setItem(sl, U.item(s == Sel.TUNDRA ? Material.WHITE_STAINED_GLASS_PANE : s == Sel.DESERT ? Material.YELLOW_STAINED_GLASS_PANE : s == Sel.MOUNTAINS ? Material.GRAY_STAINED_GLASS_PANE : s == Sel.SWAMP ? Material.GREEN_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE, 1, " ")); }
        }
        Plot mine = plots.get(p.getUniqueId());
        for (Sel s : Sel.values()) {
            long cnt = plots.values().stream().filter(x -> x.biome.equals(s.name())).count();
            inv.setItem(s.slot, U.item(s.icon, 1, "&e&l" + (en ? s.en : s.cs),
                    en ? "&7Your residence will be here" : "&7Tady vznikne tvoje rezidence", en ? "&7(1 chunk, only yours)" : "&7(1 chunk, jen tvoje)", "&8" + cnt + (en ? " residences" : " rezidencí"),
                    mine == null ? (en ? "&aClick to choose" : "&aKlikni pro výběr") : (en ? "&cYou already have a residence" : "&cUž máš rezidenci")));
        }
        inv.setItem(45, U.item(Material.RED_BED, 1, en ? "&a&lMy residence" : "&a&lMoje rezidence", mine == null ? (en ? "&7Choose a biome first" : "&7Nejdřív vyber biom") : (en ? "&7Click to teleport home" : "&7Klikni pro teleport domů")));
        inv.setItem(49, U.item(Material.EMERALD, 1, en ? "&a&lMarket" : "&a&lObchod", en ? "&7Trade items from survival (no PvP)" : "&7Vyměňuj věci ze survivalu (bez PvP)"));
        inv.setItem(53, U.item(Material.BARRIER, 1, en ? "&cClose" : "&cZavřít"));
        p.openInventory(inv);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof MapHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); if (e.getClickedInventory() != e.getInventory()) return;
        int s = e.getSlot();
        if (s == 53) { p.closeInventory(); return; }
        if (s == 49) { p.closeInventory(); goMarket(p); return; }
        if (s == 45) { p.closeInventory(); goHome(p); return; }
        for (Sel sel : Sel.values()) if (sel.slot == s) { p.closeInventory(); claim(p, sel); return; }
    }

    // ---------------- vznik rezidence ----------------
    public void goHome(Player p) {
        Plot pt = plots.get(p.getUniqueId());
        if (pt == null) { openMap(p); return; }
        World w = sv.world(SvSurvival.SURV); if (w == null) { U.msg(p, t(p, "&cSurvival se nepodařilo načíst.", "&cCould not load survival.")); return; }
        Location to = homeOf(w, pt);
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 80, 0, false, false, false));
        p.teleportAsync(to);
        p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1);
    }
    public void goMarket(Player p) {
        World m = sv.world(SvSurvival.MARKET); if (m == null) return;
        p.teleportAsync(new Location(m, 0.5, SvExtras.MY + 1, 6.5, 180, 0)); p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1);
        U.msg(p, t(p, "&d🛒 Tržiště – bez PvP. Obchod si pronajmeš přes &e/trh", "&d🛒 Market – no PvP. Rent a stall with &e/trh"));
    }
    private void claim(Player p, Sel sel) {
        if (plots.containsKey(p.getUniqueId())) { goHome(p); return; }
        World w = sv.world(SvSurvival.SURV); if (w == null) { U.msg(p, t(p, "&cSurvival se nepodařilo načíst.", "&cCould not load survival.")); return; }
        U.msg(p, t(p, "&7Hledám volné místo v biomu &f" + sel.cs + "&7… (chvilku to trvá)", "&7Looking for a free spot in &f" + sel.en + "&7… (takes a moment)"));
        int[] b = base.get(sel.name());
        if (b == null) {
            Location origin = new Location(w, Math.cos(sel.ordinal()) * 800, 64, Math.sin(sel.ordinal()) * 800);
            var res = w.locateNearestBiome(origin, 6400, 64, 64, sel.biomes);
            if (res == null) { U.msg(p, t(p, "&cTenhle biom se nepodařilo najít. Zkus jiný.", "&cCould not find this biome. Try another one.")); return; }
            b = new int[]{res.getLocation().getBlockX() >> 4, res.getLocation().getBlockZ() >> 4}; base.put(sel.name(), b);
        }
        int cx = 0, cz = 0; boolean ok = false; int tries = 0;
        outer:
        for (int r = 0; r <= 40; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
            if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
            int tx = b[0] + 2 * i, tz = b[1] + 2 * j;   // mezi rezidencemi je vždy volný chunk
            if (taken(plots.values(), tx, tz)) continue;
            int x = tx * 16 + 8, z = tz * 16 + 8; Block top = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (top.isLiquid() || top.getType() == Material.LAVA) continue;
            if (++tries < 30 && !sel.has(w.getBiome(x, top.getY(), z))) continue;   // nejdřív přesně v biomu, pak i v okolí
            cx = tx; cz = tz; ok = true; break outer;
        }
        if (!ok) { U.msg(p, t(p, "&cNenašlo se volné místo, zkus jiný biom.", "&cNo free spot found, try another biome.")); return; }
        Plot pt = new Plot(); pt.owner = p.getUniqueId(); pt.ownerName = p.getName(); pt.name = p.getName(); pt.biome = sel.name(); pt.cx = cx; pt.cz = cz;
        plots.put(pt.owner, pt); save();
        buildPlot(w, pt);
        U.msg(p, t(p, "&a✔ Tvoje rezidence je hotová! &7Biom: &f" + sel.cs + "&7. Je tvoje a nikdo ji nezničí.", "&a✔ Your residence is ready! &7Biome: &f" + sel.en + "&7. It is yours and nobody can destroy it."));
        U.msg(p, t(p, "&7Kamarádi: &e/rez add <hráč> &7| zákaz: &e/rez ban <hráč> &7| teleport k hráči: &e/tpsurvive <hráč>", "&7Friends: &e/rez add <player> &7| ban: &e/rez ban <player> &7| teleport to a player: &e/tpsurvive <player>"));
        p.getPersistentDataContainer().remove(U.key("sv_loc"));
        goHome(p);
    }
    /** ohrazení chunku (zeď + rohové sloupy se svítilnou) a cedule */
    private void buildPlot(World w, Plot pt) {
        int x0 = pt.cx * 16, z0 = pt.cz * 16;
        for (int i = 0; i < 16; i++) for (int side = 0; side < 4; side++) {
            int x = side < 2 ? x0 + i : (side == 2 ? x0 : x0 + 15), z = side < 2 ? (side == 0 ? z0 : z0 + 15) : z0 + i;
            Block g = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES); if (g.isLiquid()) continue;
            Block a = g.getRelative(0, 1, 0); if (!a.getType().isAir() && !a.isPassable()) continue;
            boolean corner = (i == 0 || i == 15) && (side < 2);
            if (corner) { for (int k = 1; k <= 3; k++) g.getRelative(0, k, 0).setType(Material.STONE_BRICK_WALL, false); g.getRelative(0, 4, 0).setType(Material.LANTERN, false); }
            else a.setType(Material.STONE_BRICK_WALL);
        }
        Location h = homeOf(w, pt); Block sb = w.getBlockAt(h.getBlockX() + 2, h.getBlockY(), h.getBlockZ());
        sb.setType(Material.OAK_SIGN);
        if (sb.getState() instanceof Sign s) { var f = s.getSide(Side.FRONT);
            f.line(0, Component.text("Rezidence")); f.line(1, Component.text(pt.ownerName)); f.line(2, Component.text(selName(null, pt.biome))); s.update(); }
    }

    // ---------------- ochrana ----------------
    private boolean block(Player p, Location l) {
        if (p.isOp() || !SvSurvival.SURV.equals(l.getWorld().getName())) return false;
        if (denied(p, l)) { U.bar(p, t(p, "&c🏡 Tohle je cizí rezidence.", "&c🏡 This is someone else's residence.")); return true; }
        return false;
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void brk(BlockBreakEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void place(BlockPlaceEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucket(PlayerBucketEmptyEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void bucketF(PlayerBucketFillEvent e) { if (block(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void entity(PlayerInteractEntityEvent e) { if (block(e.getPlayer(), e.getRightClicked().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void hanging(HangingBreakByEntityEvent e) { if (e.getRemover() instanceof Player p && block(p, e.getEntity().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void ignite(BlockIgniteEvent e) { if (plotAt(e.getBlock().getLocation()) != null && (e.getPlayer() == null || denied(e.getPlayer(), e.getBlock().getLocation()))) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void burn(BlockBurnEvent e) { if (plotAt(e.getBlock().getLocation()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> plotAt(b.getLocation()) != null); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void boomB(BlockExplodeEvent e) { e.blockList().removeIf(b -> plotAt(b.getLocation()) != null); }
    /** v rezidenci a na trhu se hráči nebijí */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void pvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        Player a = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player y ? y : null;
        if (a == null) return;
        if (plotAt(v.getLocation()) != null || SvSurvival.MARKET.equals(v.getWorld().getName())) e.setCancelled(true);
    }

    // ---------------- vstup do rezidence, banlist, hlášky ----------------
    @EventHandler public void quit(PlayerQuitEvent e) { lastChunk.remove(e.getPlayer().getUniqueId()); tpReq.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void move(PlayerMoveEvent e) {
        if (e.getTo() == null || !SvSurvival.SURV.equals(e.getTo().getWorld().getName())) return;
        int cx = e.getTo().getBlockX() >> 4, cz = e.getTo().getBlockZ() >> 4;
        if (e.getFrom().getBlockX() >> 4 == cx && e.getFrom().getBlockZ() >> 4 == cz) return;
        Player p = e.getPlayer(); Plot pt = plotAt(e.getTo());
        if (pt != null && pt.banned.contains(p.getUniqueId()) && !p.isOp()) {   // zabanovaný dovnitř nesmí
            e.setTo(e.getFrom()); U.bar(p, t(p, "&c⛔ Majitel ti zakázal vstup do této rezidence.", "&c⛔ The owner banned you from this residence.")); return; }
        if (pt != null) U.bar(p, t(p, "&6🏡 Rezidence &f" + pt.ownerName + " &7(" + selName(p, pt.biome) + ")", "&6🏡 Residence of &f" + pt.ownerName + " &7(" + selName(p, pt.biome) + ")"));
        else if (plotAt(e.getFrom()) != null) U.bar(p, t(p, "&a🌍 Divočina – biom &f" + biomeName(p, e.getTo()), "&a🌍 Wilderness – biome &f" + biomeName(p, e.getTo())));
    }
    private static final Map<String, String> CS = Map.ofEntries(Map.entry("plains", "Pláně"), Map.entry("forest", "Les"), Map.entry("desert", "Poušť"), Map.entry("beach", "Pláž"), Map.entry("ocean", "Oceán"),
            Map.entry("deep_ocean", "Hluboký oceán"), Map.entry("river", "Řeka"), Map.entry("swamp", "Bažina"), Map.entry("jungle", "Džungle"), Map.entry("savanna", "Savana"), Map.entry("taiga", "Tajga"),
            Map.entry("snowy_plains", "Zasněžené pláně"), Map.entry("badlands", "Badlands"), Map.entry("meadow", "Louka"), Map.entry("birch_forest", "Březový les"), Map.entry("dark_forest", "Temný les"));
    private static String biomeName(Player p, Location l) {
        String k = l.getWorld().getBiome(l).getKey().getKey();
        if (!Lang.en(p) && CS.containsKey(k)) return CS.get(k);
        String s = k.replace('_', ' '); return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ---------------- /rezidence ----------------
    public void cmd(Player p, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase() : "help";
        Plot mine = plots.get(p.getUniqueId());
        switch (sub) {
            case "mapa", "map", "vyber" -> openMap(p);
            case "home", "domov", "dom" -> goHome(p);
            case "info" -> {
                Plot at = plotAt(p.getLocation()); Plot x = at != null ? at : mine;
                if (x == null) { U.msg(p, t(p, "&7Nemáš rezidenci. &e/rez mapa", "&7You have no residence. &e/rez map")); return; }
                U.msg(p, t(p, "&6🏡 Rezidence: &f" + x.name + " &7| majitel &f" + x.ownerName + " &7| biom &f" + selName(p, x.biome), "&6🏡 Residence: &f" + x.name + " &7| owner &f" + x.ownerName + " &7| biome &f" + selName(p, x.biome)));
                U.msg(p, t(p, "&7Sdílení: &f" + names(x.members) + " &7| zákaz: &f" + names(x.banned), "&7Shared with: &f" + names(x.members) + " &7| banned: &f" + names(x.banned)));
            }
            case "add", "pridat" -> who(p, mine, a, (o) -> { mine.members.add(o.getUniqueId()); mine.banned.remove(o.getUniqueId()); save();
                U.msg(p, t(p, "&a✔ &f" + o.getName() + " &amůže na tvé rezidenci stavět.", "&a✔ &f" + o.getName() + " &acan now build on your residence.")); if (o.getPlayer() != null) U.msg(o.getPlayer(), t(o.getPlayer(), "&a🏡 " + p.getName() + " s tebou sdílí rezidenci.", "&a🏡 " + p.getName() + " shared a residence with you.")); });
            case "remove", "odebrat" -> who(p, mine, a, (o) -> { mine.members.remove(o.getUniqueId()); save(); U.msg(p, t(p, "&a✔ Sdílení s &f" + o.getName() + " &azrušeno.", "&a✔ Sharing with &f" + o.getName() + " &aended.")); });
            case "ban" -> who(p, mine, a, (o) -> { if (o.getUniqueId().equals(p.getUniqueId())) return; mine.banned.add(o.getUniqueId()); mine.members.remove(o.getUniqueId()); save();
                U.msg(p, t(p, "&a✔ &f" + o.getName() + " &anemá do tvé rezidence přístup.", "&a✔ &f" + o.getName() + " &ais banned from your residence."));
                if (o.isOnline() && mine.equals(plotAt(((Player) o).getLocation()))) { Location h = home((Player) o); ((Player) o).teleportAsync(h != null ? h : sv.world(SvSurvival.SURV).getSpawnLocation()); } });
            case "unban" -> who(p, mine, a, (o) -> { mine.banned.remove(o.getUniqueId()); save(); U.msg(p, t(p, "&a✔ Zákaz pro &f" + o.getName() + " &azrušen.", "&a✔ Ban for &f" + o.getName() + " &alifted.")); });
            case "rename", "jmeno" -> { if (mine == null || a.length < 2) { U.msg(p, "&e/rez rename <název>"); return; } mine.name = a[1]; save(); U.msg(p, t(p, "&a✔ Přejmenováno.", "&a✔ Renamed.")); }
            case "tp" -> tpAsk(p, a.length > 1 ? a[1] : null);
            case "accept", "prijmout" -> tpAnswer(p, true);
            case "deny", "odmitnout" -> tpAnswer(p, false);
            default -> {
                U.msg(p, t(p, "&e&l🏡 Rezidence:", "&e&l🏡 Residence:"));
                for (String l : Lang.en(p)
                        ? new String[]{"&e/rez map &7– choose a biome / your residence", "&e/rez home &7– teleport home", "&e/rez add|remove <player> &7– share", "&e/rez ban|unban <player> &7– ban a nuisance",
                                "&e/rez info &7– about this residence", "&e/tpsurvive <player> &7– ask to teleport to a player", "&e/rez accept|deny &7– answer a request"}
                        : new String[]{"&e/rez mapa &7– výběr biomu / tvoje rezidence", "&e/rez domov &7– teleport domů", "&e/rez add|remove <hráč> &7– sdílení", "&e/rez ban|unban <hráč> &7– zákaz pro otravu",
                                "&e/rez info &7– informace o rezidenci", "&e/tpsurvive <hráč> &7– žádost o teleport k hráči", "&e/rez accept|deny &7– odpověď na žádost"}) U.msg(p, l);
            }
        }
    }
    private void who(Player p, Plot mine, String[] a, java.util.function.Consumer<OfflinePlayer> f) {
        if (mine == null) { U.msg(p, t(p, "&cNemáš rezidenci. &e/rez mapa", "&cYou have no residence. &e/rez map")); return; }
        if (a.length < 2) { U.msg(p, "&e/rez " + a[0] + " <" + t(p, "hráč", "player") + ">"); return; }
        OfflinePlayer o = Bukkit.getPlayerExact(a[1]); if (o == null) o = Bukkit.getOfflinePlayerIfCached(a[1]);
        if (o == null) { U.msg(p, t(p, "&cHráč nenalezen.", "&cPlayer not found.")); return; }
        f.accept(o);
    }
    private String names(Set<UUID> s) { if (s.isEmpty()) return "-"; StringJoiner j = new StringJoiner(", "); for (UUID u : s) { String n = Bukkit.getOfflinePlayer(u).getName(); j.add(n == null ? "?" : n); } return j.toString(); }

    // ---------------- /tpsurvive ----------------
    public void tpAsk(Player p, String name) {
        if (name == null) { U.msg(p, "&e/tpsurvive <" + t(p, "hráč", "player") + ">"); return; }
        Player o = Bukkit.getPlayerExact(name);
        if (o == null || o == p) { U.msg(p, t(p, "&cHráč není online.", "&cPlayer is not online.")); return; }
        if (!SvSurvival.is(p.getWorld()) || !SvSurvival.is(o.getWorld())) { U.msg(p, t(p, "&cTeleport funguje jen mezi hráči ve survivalu.", "&cTeleporting only works between players in survival.")); return; }
        Plot pt = plotAt(o.getLocation());
        if (pt != null && pt.banned.contains(p.getUniqueId())) { U.msg(p, t(p, "&cTenhle hráč tě nechce u sebe.", "&cThat player does not want you there.")); return; }
        tpReq.put(o.getUniqueId(), new Object[]{p.getUniqueId(), System.currentTimeMillis()});
        U.msg(p, t(p, "&a✔ Žádost odeslána hráči &f" + o.getName() + "&a.", "&a✔ Request sent to &f" + o.getName() + "&a."));
        o.sendMessage(Component.text(t(o, "📨 " + p.getName() + " se k tobě chce teleportovat. ", "📨 " + p.getName() + " wants to teleport to you. "), NamedTextColor.GOLD)
                .append(Component.text(t(o, "[PŘIJMOUT] ", "[ACCEPT] "), NamedTextColor.GREEN).clickEvent(ClickEvent.runCommand("/rez accept")))
                .append(Component.text(t(o, "[ODMÍTNOUT]", "[DENY]"), NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/rez deny"))));
    }
    private void tpAnswer(Player o, boolean yes) {
        Object[] r = tpReq.remove(o.getUniqueId());
        if (r == null || System.currentTimeMillis() - (long) r[1] > 60_000) { U.msg(o, t(o, "&7Žádná čekající žádost.", "&7No pending request.")); return; }
        Player p = Bukkit.getPlayer((UUID) r[0]); if (p == null) return;
        if (!yes) { U.msg(p, t(p, "&c" + o.getName() + " tě odmítl.", "&c" + o.getName() + " denied your request.")); U.msg(o, t(o, "&7Odmítnuto.", "&7Denied.")); return; }
        if (!SvSurvival.is(p.getWorld()) || !SvSurvival.is(o.getWorld())) return;
        p.teleportAsync(o.getLocation()); U.msg(p, t(p, "&a✔ Teleportuji tě k &f" + o.getName(), "&a✔ Teleporting you to &f" + o.getName())); U.msg(o, t(o, "&a✔ Přijato.", "&a✔ Accepted."));
    }
}
