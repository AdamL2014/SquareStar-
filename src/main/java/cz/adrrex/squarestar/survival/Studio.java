package cz.adrrex.squarestar.survival;

import com.destroystokyo.paper.profile.PlayerProfile;
import cz.adrrex.squarestar.*;
import cz.adrrex.squarestar.game.*;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;

/**
 * Studio náhledovek: hráč si vybere mapu minihry, dostane její soukromou kopii a staví na ni postavy, nápisy a světlo.
 * Fotí se klávesou F1 + F2 (plná kvalita se shadery) nebo foťákem v mobilu. Scény se ukládají do studio/<uuid>.yml.
 */
public final class Studio implements Listener {
    public static final String WORLD = "ss_studio"; static Studio I; private static final int MAXN = 24, SAVES = 5;
    private static final String[] TOOL = {"postava", "napis", "presun", "smazat"};
    static final class Fig { String skin = "", item = "", armor = "", pose = "stoji", name = ""; double scale = 1; boolean aim, glow; float head; Mannequin m; Entity seat; Location at; }
    static final class Nap { String text; int color; double size = 3; boolean face; TextDisplay d; Location at; }
    private static final class St { UUID who; int slot, map, time = 1; GameType type; String mapName; Location mid; List<int[]> blocks = new ArrayList<>(); Set<Long> chunks = Set.of(); final List<Fig> figs = new ArrayList<>(); final List<Nap> naps = new ArrayList<>(); final List<Location> cams = new ArrayList<>(); int cam, fx; boolean rain, ready, tools = true; Object held; }
    private final SquareStar pl; private final Map<UUID, St> on = new HashMap<>(); private final File dir; private World w; private int next = 400; private boolean busy;
    Studio(SquareStar pl) { I = this; this.pl = pl; dir = new File(pl.getDataFolder(), "studio"); Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20, 2); }
    public static boolean is(World w) { return w != null && w.getName().equals(WORLD); }
    private World world() {
        if (w != null) return w; long t0 = System.currentTimeMillis(); w = new WorldCreator(WORLD).generator(new ChunkGenerator() { @Override public Location getFixedSpawnLocation(World q, Random r) { return new Location(q, 0, 100, 0); } }).generateStructures(false).biomeProvider(new org.bukkit.generator.BiomeProvider() { @Override public org.bukkit.block.Biome getBiome(org.bukkit.generator.WorldInfo i, int x, int y, int z) { return org.bukkit.block.Biome.PLAINS; } @Override public List<org.bukkit.block.Biome> getBiomes(org.bukkit.generator.WorldInfo i) { return List.of(org.bukkit.block.Biome.PLAINS); } }).keepSpawnLoaded(net.kyori.adventure.util.TriState.FALSE).createWorld(); pl.getLogger().info("Studio: svět " + (System.currentTimeMillis() - t0) + " ms"); if (w == null) return null; w.setAutoSave(false); w.setDifficulty(Difficulty.PEACEFUL);
        for (GameRule<Boolean> g : List.of(GameRule.DO_DAYLIGHT_CYCLE, GameRule.DO_WEATHER_CYCLE, GameRule.DO_MOB_SPAWNING, GameRule.DO_FIRE_TICK, GameRule.MOB_GRIEFING, GameRule.FALL_DAMAGE, GameRule.ANNOUNCE_ADVANCEMENTS)) w.setGameRule(g, false); w.setTime(6000); return w;
    }

    // ---------------- mobil: nabídka ----------------
    void app(Player p) {
        Telefon t = Telefon.I; St s = on.get(p.getUniqueId());
        if (s == null) { if (p.getWorld() != pl.mars) { U.bar(p, "&7Studio otevřeš v lobby"); return; }
            t.list(p, "&f&lStudio", q -> { List<Telefon.Pol> l = new ArrayList<>(); l.add(new Telefon.Pol("Nová scéna", "Vyber hru", r -> t.list(r, "&f&lVyber hru", x -> games()))); YamlConfiguration y = saves(q); for (String k : y.getKeys(false)) l.add(new Telefon.Pol(y.getString(k + ".jmeno", k), "Uložená", r -> t.list(r, "&f&l" + y.getString(k + ".jmeno", k), x -> List.of(new Telefon.Pol("Otevřít", null, z -> load(z, k)), new Telefon.Pol("Smazat", null, z -> { YamlConfiguration v = saves(z); v.set(k, null); write(z, v); t.home(z); U.bar(z, "&7Scéna smazaná"); }))))); return l; }); return; }
        t.list(p, "&f&lStudio", q -> List.of(new Telefon.Pol("Čas", new String[]{"Ráno", "Poledne", "Západ", "Noc", "Půlnoc"}[s.time], r -> { s.time = (s.time + 1) % 5; sky(r, s); t.redraw(r); }), new Telefon.Pol("Déšť", null, s.rain, r -> { s.rain = !s.rain; sky(r, s); t.redraw(r); }),
                new Telefon.Pol("Efekt", FXN[s.fx], r -> { s.fx = (s.fx + 1) % FXN.length; t.redraw(r); }), new Telefon.Pol("Uložit záběr", s.cams.size() + " uložených", r -> { if (s.cams.size() >= 9) s.cams.remove(0); s.cams.add(r.getLocation()); U.bar(r, "&a📷 Záběr uložen"); t.redraw(r); }), new Telefon.Pol("Další záběr", null, r -> { if (s.cams.isEmpty()) { U.bar(r, "&7Nejdřív nějaký ulož"); return; } s.cam = (s.cam + 1) % s.cams.size(); r.setFlying(true); r.teleport(s.cams.get(s.cam)); }),
                new Telefon.Pol("Čistý záběr", "Schová vše", r -> { t.hide(r, false); clean(r, s); }), new Telefon.Pol("Uložit scénu", null, r -> { t.hide(r, false); Mobil.ask(pl, r, "&a💾 Uložit scénu", "Název", 20, n -> save(r, s, n)); }), new Telefon.Pol("Návod", null, r -> { t.hide(r, false); help(r); }), new Telefon.Pol("Odejít", "Do lobby", r -> { t.hide(r, false); pl.lobby.send(r); })));
    }
    private List<Telefon.Pol> games() { List<Telefon.Pol> l = new ArrayList<>(); for (GameType g : GameType.values()) if (g != GameType.UHCRUN) l.add(new Telefon.Pol(g.display, null, r -> { List<String> m; try { m = g.create(pl.games, 399).allMaps(); } catch (Throwable e) { U.bar(r, "&cTahle mapa ve studiu nejde"); return; } Telefon.I.list(r, "&f&lVyber mapu", x -> { List<Telefon.Pol> k = new ArrayList<>(); for (int i = 0; i < m.size(); i++) { int n = i; k.add(new Telefon.Pol(m.get(i), null, z -> build(z, g, n, null))); } return k; }); })); return l; }

    // ---------------- stavba mapy ----------------
    private void build(Player p, GameType g, int map, Consumer<St> then) {
        if (p.getWorld() != pl.mars || on.containsKey(p.getUniqueId())) return; if (busy || on.size() >= 4) { U.msg(p, "&7Studio je teď plné, zkus to za chvilku."); return; } World w = world(); if (w == null) return; Telefon.I.hide(p, false); busy = true; U.title(p, "&6&l🎬 Studio", "&7Stavím mapu…");
        St s = new St(); s.who = p.getUniqueId(); s.type = g; s.map = map; s.slot = next++; if (next > 900) next = 400;
        try {
            Game q = g.create(pl.games, s.slot); s.mapName = q.allMaps().get(Math.min(map, q.allMaps().size() - 1)); U.BlockQueue.Builder b = pl.queue.builder(w); q.dump(Math.min(map, q.allMaps().size() - 1), b); int x0 = 1 << 30, x1 = -x0, y1 = -x0, z0 = x0, z1 = -x0; double sx = 0, sz = 0;
            for (Object[] e : b.entries()) { int x = (int) e[0], y = (int) e[1], z = (int) e[2]; if (((org.bukkit.block.data.BlockData) e[3]).getMaterial().isAir()) continue; s.blocks.add(new int[]{x, y, z}); x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z); y1 = Math.max(y1, y); }
            if (s.blocks.isEmpty()) throw new IllegalStateException("prázdná mapa"); int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2; int[] near = s.blocks.get(0); double best = 1e18; for (int[] c : s.blocks) { double d = Math.hypot(c[0] - cx, c[2] - cz) * 4 - c[1]; if (d < best) { best = d; near = c; } }
            s.mid = new Location(w, near[0] + .5, near[1] + 6, near[2] + .5, 0, 35); on.put(p.getUniqueId(), s);
            // chunky se nejdřív načtou na pozadí, jinak by stavba zasekla server
            Set<Long> ch = new HashSet<>(); for (int[] c : s.blocks) ch.add(Chunk.getChunkKey(c[0] >> 4, c[2] >> 4)); List<java.util.concurrent.CompletableFuture<Chunk>> wait = new ArrayList<>(); for (long k : ch) wait.add(w.getChunkAtAsync((int) k, (int) (k >> 32), true)); long t0 = System.currentTimeMillis();
            java.util.concurrent.CompletableFuture.allOf(wait.toArray(new java.util.concurrent.CompletableFuture[0])).whenComplete((v, er) -> Bukkit.getScheduler().runTask(pl, () -> { for (long k : ch) w.addPluginChunkTicket((int) k, (int) (k >> 32), pl); s.chunks = ch; pl.getLogger().info("Studio: " + ch.size() + " chunků za " + (System.currentTimeMillis() - t0) + " ms");
            b.submit(() -> { busy = false; if (!p.isOnline() || p.getWorld() != pl.mars || on.get(p.getUniqueId()) != s) { drop(s); on.remove(s.who, s); return; } enter(p, s); if (then != null) then.accept(s); }); }));
        } catch (Throwable e) { busy = false; on.remove(p.getUniqueId()); pl.getLogger().warning("Studio " + g + ": " + e); U.msg(p, "&cTuhle mapu se nepodařilo postavit."); }
    }
    private void enter(Player p, St s) {
        pl.lobby.saveInv(p); p.getInventory().clear(); p.teleport(s.mid); p.setGameMode(GameMode.ADVENTURE); p.setAllowFlight(true); p.setFlying(true); s.ready = true; sky(p, s); tools(p); U.title(p, "&6&l🎬 " + s.type.display, "&7Mapa: " + s.mapName); help(p);
    }
    private static ItemStack tool(String id) { return U.tag(switch (id) { case "postava" -> U.item(Material.ARMOR_STAND, 1, "&a&l🧍 Postava", "&7Klikni na zem = postaví postavu", "&7Klikni na postavu = upravíš ji"); case "napis" -> U.item(Material.NAME_TAG, 1, "&e&l🅰 3D nápis", "&7Klikni a napiš text"); case "presun" -> U.item(Material.LEAD, 1, "&b&l✋ Přesunout", "&7Klikni na postavu nebo nápis,", "&7pak klikni, kam ji chceš dát"); default -> U.item(Material.BARRIER, 1, "&c&l🗑 Smazat", "&7Klikni na postavu nebo nápis"); }, "ss_lobby", "st_" + id); }
    private void tools(Player p) { p.getInventory().clear(); p.getInventory().setItem(0, U.tag(SvItems.item("mobil", 1), "ss_lobby", "phone")); for (int i = 0; i < TOOL.length; i++) p.getInventory().setItem(i + 1, tool(TOOL[i])); }
    private void help(Player p) { for (String l : new String[]{"&6&l🎬 Studio náhledovek", "&a🧍 Postava &7– klikni na zem, pak na ni a nastav pózu, skin a výbavu", "&e🅰 Nápis &7– 3D text do vzduchu", "&b✋ Přesun &7a &c🗑 Smazat &7– klikni na věc", "&b📱 Mobil → Studio &7– čas, déšť, efekty, uložení scény", "&f📸 Náhledovka: &7zmáčkni &fF1 &7(schová lištu) a pak &fF2 &7(uloží obrázek do složky screenshots)"}) U.msg(p, l); }
    private static void sky(Player p, St s) { p.setPlayerTime(new long[]{23600, 6000, 12700, 14500, 18000}[s.time], false); p.setPlayerWeather(s.rain ? WeatherType.DOWNFALL : WeatherType.CLEAR); }
    private void drop(St s) {
        for (Fig f : s.figs) kill(f); for (Nap n : s.naps) if (n.d != null) n.d.remove(); World w = world(); if (w == null) return; U.BlockQueue.Builder b = pl.queue.builder(w); for (int[] c : s.blocks) b.set(c[0], c[1], c[2], Material.AIR); Set<Long> ch = s.chunks; b.submit(() -> { for (long k : ch) w.removePluginChunkTicket((int) k, (int) (k >> 32), pl); }); s.blocks.clear();
    }
    private void leave(Player p) { St s = on.get(p.getUniqueId()); if (s == null || !s.ready) return; on.remove(p.getUniqueId()); p.resetPlayerTime(); p.resetPlayerWeather(); drop(s); }
    @EventHandler public void world(PlayerChangedWorldEvent e) { if (is(e.getFrom())) leave(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { leave(e.getPlayer()); }
    public void shutdown() { for (Player p : Bukkit.getOnlinePlayers()) if (is(p.getWorld())) { St s = on.remove(p.getUniqueId()); if (s != null) for (Fig f : s.figs) kill(f); pl.lobby.send(p); } }

    // ---------------- postavy ----------------
    static final String[] POSES = {"stoji", "skrceny", "sedi", "lezi", "plave", "leti", "miri", "blokuje"}, POSEN = {"Stojí", "Skrčený", "Sedí", "Leží", "Plave", "Letí", "Míří / jí / pije", "Kryje se štítem"};
    static final String[] ARM = {"", "LEATHER", "CHAINMAIL", "IRON", "GOLDEN", "DIAMOND", "NETHERITE", "ELYTRA"}, ARMN = {"Žádná", "Kožená", "Kroužková", "Železná", "Zlatá", "Diamantová", "Netheritová", "Elytra"};
    static final Material[] HAND = {Material.AIR, Material.DIAMOND_SWORD, Material.NETHERITE_SWORD, Material.IRON_SWORD, Material.BOW, Material.CROSSBOW, Material.DIAMOND_AXE, Material.DIAMOND_PICKAXE, Material.TRIDENT, Material.MACE, Material.SHIELD, Material.RED_BED, Material.TNT, Material.FIRE_CHARGE, Material.ENDER_PEARL, Material.GOLDEN_APPLE, Material.TOTEM_OF_UNDYING, Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.FISHING_ROD, Material.SPYGLASS, Material.TORCH, Material.CAKE};
    private void kill(Fig f) { if (f.m != null) f.m.remove(); if (f.seat != null) f.seat.remove(); f.m = null; f.seat = null; }
    private Fig put(St s, Fig f, Location at) { f.at = at; spawn(f); s.figs.add(f); return f; }
    private void spawn(Fig f) {
        kill(f); f.m = f.at.getWorld().spawn(f.at, Mannequin.class, m -> { m.setPersistent(false); m.setImmovable(true); m.setInvulnerable(true); m.setGravity(false); m.setSilent(true); m.setDescription(null); m.addScoreboardTag("ss_studiofig"); }); look(f);
    }
    private void look(Fig f) {
        Mannequin m = f.m; if (m == null) return; m.setProfile(f.skin.isEmpty() ? Mannequin.defaultProfile() : skin(f.skin)); var sc = m.getAttribute(Attribute.SCALE); if (sc != null) sc.setBaseValue(f.scale); EntityEquipment q = m.getEquipment(); Material h = Material.matchMaterial(f.item.isEmpty() ? "AIR" : f.item); 
        boolean ely = f.armor.equals("ELYTRA"); String a = ely ? "NETHERITE" : f.armor; q.setHelmet(piece(a, "HELMET")); q.setChestplate(ely ? new ItemStack(Material.ELYTRA) : piece(a, "CHESTPLATE")); q.setLeggings(piece(a, "LEGGINGS")); q.setBoots(piece(a, "BOOTS")); q.setItemInMainHand(h == null ? null : new ItemStack(h)); q.setItemInOffHand(f.pose.equals("blokuje") ? new ItemStack(Material.SHIELD) : null);
        m.setGlowing(f.glow); m.customName(f.name.isEmpty() ? null : U.c(f.name)); m.setCustomNameVisible(!f.name.isEmpty()); m.setRotation(f.at.getYaw(), f.at.getPitch()); m.setBodyYaw(f.at.getYaw() - f.head);
        if (f.seat != null && !f.pose.equals("sedi")) { m.leaveVehicle(); f.seat.remove(); f.seat = null; m.teleport(f.at); }
        Pose z = switch (f.pose) { case "skrceny" -> Pose.SNEAKING; case "lezi" -> Pose.SLEEPING; case "plave" -> Pose.SWIMMING; case "leti" -> Pose.FALL_FLYING; default -> Pose.STANDING; }; if (Mannequin.validPoses().contains(z)) m.setPose(z, true);
        if (f.pose.equals("sedi") && f.seat == null) { f.seat = f.at.getWorld().spawn(f.at.clone().add(0, .6 * f.scale - .0, 0), ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag("ss_studiofig"); d.setRotation(f.at.getYaw(), 0); }); f.seat.addPassenger(m); }
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (f.m != m || !m.isValid()) return; if (f.pose.equals("miri") && h != null && !h.isAir()) m.startUsingItem(EquipmentSlot.HAND); else if (f.pose.equals("blokuje")) m.startUsingItem(EquipmentSlot.OFF_HAND); else m.clearActiveItem(); }, 2);
    }
    private static ItemStack piece(String a, String k) { Material m = a.isEmpty() ? null : Material.matchMaterial(a + "_" + k); return m == null ? null : new ItemStack(m); }
    private static ResolvableProfile skin(String n) { Player o = Bukkit.getPlayerExact(n); if (o != null) return ResolvableProfile.resolvableProfile(o.getPlayerProfile()); return ResolvableProfile.resolvableProfile().name(n).build(); }

    static final class Uprav implements InventoryHolder { Inventory inv; Fig f; Nap n; final Map<Integer, Consumer<ClickType>> act = new HashMap<>(); @Override public Inventory getInventory() { return inv; } }
    private static void set(Uprav h, int s, ItemStack i, Consumer<ClickType> r) { h.inv.setItem(s, i); h.act.put(s, r); }
    private static int step(int i, int n, ClickType c) { return Math.floorMod(i + (c.isRightClick() ? -1 : 1), n); }
    private static int idx(Object[] a, Object v) { return Math.max(0, Arrays.asList(a).indexOf(v)); }
    private void edit(Player p, St s, Fig f) {
        Uprav h = new Uprav(); h.f = f; h.inv = Bukkit.createInventory(h, 45, U.c(Lang.t(p, "&8🧍 Upravit postavu"))); String lr = "&eLevý klik &7= další, &epravý &7= předchozí"; int po = idx(POSES, f.pose), ar = idx(ARM, f.armor), ha = Math.max(0, Arrays.asList(HAND).indexOf(Material.matchMaterial(f.item.isEmpty() ? "AIR" : f.item))); Runnable again = () -> { look(f); edit(p, s, f); };
        set(h, 10, U.item(Material.ARMOR_STAND, 1, "&a&lPóza: &f" + POSEN[po], lr), c -> { f.pose = POSES[step(po, POSES.length, c)]; if (f.pose.equals("miri") && f.item.isEmpty()) f.item = "BOW"; again.run(); });
        set(h, 11, U.item(Material.PLAYER_HEAD, 1, "&b&lSkin: &f" + (f.skin.isEmpty() ? "základní" : f.skin), "&eKlikni &7a napiš jméno hráče"), c -> { p.closeInventory(); Mobil.ask(pl, p, "&bSkin postavy", "Jméno hráče", 16, n -> { f.skin = n.replaceAll("[^A-Za-z0-9_.]", ""); again.run(); }); });
        set(h, 12, U.item(ar == 0 ? Material.LEATHER_CHESTPLATE : ar == 7 ? Material.ELYTRA : Material.matchMaterial(ARM[ar] + "_CHESTPLATE"), 1, "&9&lVýbava: &f" + ARMN[ar], lr), c -> { f.armor = ARM[step(ar, ARM.length, c)]; again.run(); });
        set(h, 13, U.item(HAND[ha].isAir() ? Material.STICK : HAND[ha], 1, "&c&lV ruce: &f" + (HAND[ha].isAir() ? "nic" : HAND[ha].name().toLowerCase(Locale.ROOT).replace('_', ' ')), lr), c -> { Material m = HAND[step(ha, HAND.length, c)]; f.item = m.isAir() ? "" : m.name(); again.run(); });
        set(h, 14, U.item(Material.SLIME_BALL, 1, "&a&lVelikost: &f" + f.scale + "×", "&eLevý &7= větší, &epravý &7= menší"), c -> { f.scale = Math.max(.25, Math.min(6, Math.round((f.scale + (c.isRightClick() ? -.25 : .25)) * 4) / 4.0)); if (f.seat != null) { f.m.leaveVehicle(); f.seat.remove(); f.seat = null; f.m.teleport(f.at); } again.run(); });
        set(h, 15, U.item(Material.NAME_TAG, 1, "&e&lJméno: &f" + (f.name.isEmpty() ? "žádné" : f.name), "&eKlikni &7a napiš (barvy přes &f&&c&7)"), c -> { p.closeInventory(); Mobil.ask(pl, p, "&eJméno nad postavou", "Prázdné = bez jména", 32, n -> { f.name = n.strip(); again.run(); }); });
        set(h, 16, U.item(f.glow ? Material.GLOWSTONE_DUST : Material.GUNPOWDER, 1, "&f&lObrys: " + (f.glow ? "&asvítí" : "&7vypnutý"), "&eKlikni a přepni"), c -> { f.glow = !f.glow; again.run(); });
        set(h, 28, U.item(Material.ARROW, 1, "&f&l⟲ Otočit doleva", "&7Shift = jen o kousek"), c -> { f.at.setYaw(f.at.getYaw() - (c.isShiftClick() ? 5 : 30)); redo(f); }); set(h, 29, U.item(Material.ARROW, 1, "&f&l⟳ Otočit doprava", "&7Shift = jen o kousek"), c -> { f.at.setYaw(f.at.getYaw() + (c.isShiftClick() ? 5 : 30)); redo(f); });
        set(h, 30, U.item(Material.ENDER_EYE, 1, "&d&lDívej se na mě", "&7Postava se otočí na tebe"), c -> { Vector v = p.getEyeLocation().toVector().subtract(f.at.toVector().add(new Vector(0, 1.62 * f.scale, 0))); Location l = f.at.clone().setDirection(v); f.at.setYaw(l.getYaw()); f.at.setPitch(l.getPitch()); f.head = 0; redo(f); });
        set(h, 31, U.item(Material.SPECTRAL_ARROW, 1, "&f&lHlava: &7nahoru / dolů", "&eLevý &7= nahoru, &epravý &7= dolů"), c -> { f.at.setPitch(Math.max(-90, Math.min(90, f.at.getPitch() + (c.isRightClick() ? 10 : -10)))); redo(f); }); set(h, 32, U.item(Material.PLAYER_HEAD, 1, "&f&lTělo pootočit", "&7Hlava kouká jinam než tělo", "&eLevý / pravý &7= směr"), c -> { f.head = Math.max(-45, Math.min(45, f.head + (c.isRightClick() ? -15 : 15))); redo(f); });
        set(h, 33, U.item(Material.TOTEM_OF_UNDYING, 1, "&a&lKopie", "&7Stejná postava vedle"), c -> { if (s.figs.size() >= MAXN) { U.bar(p, "&cVe scéně může být " + MAXN + " postav"); return; } Fig q = new Fig(); q.skin = f.skin; q.item = f.item; q.armor = f.armor; q.pose = f.pose; q.name = f.name; q.scale = f.scale; q.glow = f.glow; q.head = f.head; put(s, q, f.at.clone().add(new Vector(1.2 * f.scale, 0, 0).rotateAroundY(-Math.toRadians(f.at.getYaw())))); p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, 1.2f); });
        set(h, 34, U.item(Material.BARRIER, 1, "&c&lSmazat"), c -> { kill(f); s.figs.remove(f); p.closeInventory(); }); set(h, 40, U.item(Material.LIME_CONCRETE, 1, "&a&l✔ Hotovo"), c -> p.closeInventory()); p.openInventory(h.inv);
    }
    private void redo(Fig f) { if (f.seat != null) { f.m.leaveVehicle(); f.seat.remove(); f.seat = null; } if (f.m != null) f.m.teleport(f.at); look(f); }

    // ---------------- nápisy ----------------
    private static final int[] COL = {0xFFFFFF, 0xFFD23C, 0xFF4040, 0xFF8A1F, 0x5CFF7A, 0x40C8FF, 0xC86BFF, 0xFF6BD0, 0x15151A}; private static final String[] COLN = {"Bílá", "Zlatá", "Červená", "Oranžová", "Zelená", "Modrá", "Fialová", "Růžová", "Černá"};
    private void spawn(Nap n) { if (n.d != null) n.d.remove(); n.d = n.at.getWorld().spawn(n.at, TextDisplay.class, d -> { d.setPersistent(false); d.setLineWidth(1000); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setShadowed(true); d.setBrightness(new Display.Brightness(15, 15)); d.setViewRange(6); d.setBillboard(n.face ? Display.Billboard.CENTER : Display.Billboard.FIXED); d.text(net.kyori.adventure.text.Component.text(n.text, net.kyori.adventure.text.format.TextColor.color(COL[n.color])).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)); d.setTransformation(new Transformation(new org.joml.Vector3f(0, (float) (-.125 * n.size), 0), new org.joml.Quaternionf(), new org.joml.Vector3f((float) n.size), new org.joml.Quaternionf())); d.addScoreboardTag("ss_studiofig"); }); }
    private void edit(Player p, St s, Nap n) {
        Uprav h = new Uprav(); h.n = n; h.inv = Bukkit.createInventory(h, 27, U.c(Lang.t(p, "&8🅰 Upravit nápis"))); Runnable again = () -> { spawn(n); edit(p, s, n); };
        set(h, 10, U.item(Material.WRITABLE_BOOK, 1, "&e&lText: &f" + n.text.replace("&", "＆"), "&eKlikni a přepiš"), c -> { p.closeInventory(); Mobil.ask(pl, p, "&e3D nápis", "Text", 40, t -> { if (!t.isBlank()) n.text = t; again.run(); }); }); set(h, 11, U.item(Material.ORANGE_DYE, 1, "&f&lBarva: " + COLN[n.color], "&eKlikni = další"), c -> { n.color = step(n.color, COL.length, c); again.run(); });
        set(h, 12, U.item(Material.SLIME_BALL, 1, "&a&lVelikost: &f" + n.size + "×", "&eLevý &7= větší, &epravý &7= menší"), c -> { n.size = Math.max(1, Math.min(30, n.size + (c.isRightClick() ? -1 : 1))); again.run(); }); set(h, 13, U.item(Material.ARROW, 1, "&f&lOtočit", "&eLevý / pravý &7= směr"), c -> { n.at.setYaw(n.at.getYaw() + (c.isRightClick() ? -15 : 15)); spawn(n); }); set(h, 14, U.item(Material.ENDER_EYE, 1, "&d&lOtáčet za kamerou: " + (n.face ? "&aano" : "&7ne")), c -> { n.face = !n.face; again.run(); });
        set(h, 15, U.item(Material.FEATHER, 1, "&f&lVýš / níž", "&eLevý &7= výš, &epravý &7= níž"), c -> { n.at.add(0, c.isRightClick() ? -.5 : .5, 0); spawn(n); }); set(h, 16, U.item(Material.BARRIER, 1, "&c&lSmazat"), c -> { n.d.remove(); s.naps.remove(n); p.closeInventory(); }); p.openInventory(h.inv);
    }
    @EventHandler public void click(InventoryClickEvent e) { if (!(e.getView().getTopInventory().getHolder() instanceof Uprav h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (e.getClickedInventory() != h.inv || e.getClick() == ClickType.DOUBLE_CLICK || !on.containsKey(p.getUniqueId()) || h.f != null && h.f.m == null) return; var r = h.act.get(e.getRawSlot()); if (r != null) { p.playSound(p, Sound.UI_BUTTON_CLICK, .5f, 1.2f); r.accept(e.getClick()); } }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Uprav) e.setCancelled(true); }

    // ---------------- nástroje v ruce ----------------
    private static String held(Player p) { String t = U.tagOf(p.getInventory().getItemInMainHand(), "ss_lobby"); return t != null && t.startsWith("st_") ? t.substring(3) : null; }
    /** postava nebo nápis, na který se hráč dívá */
    private Object aim(Player p, St s) {
        Location e = p.getEyeLocation(); Vector d = e.getDirection(); Object best = null; double bd = 40; for (Fig f : s.figs) if (f.m != null) { var r = f.m.getBoundingBox().expand(.25).rayTrace(e.toVector(), d, bd); if (r != null) { double q = r.getHitPosition().distance(e.toVector()); if (q < bd) { bd = q; best = f; } } }
        for (Nap n : s.naps) { double wd = Math.max(1, n.text.length() * .16 * n.size) / 2, hh = .14 * n.size; var r = BoundingBox.of(n.at.toVector(), Math.min(wd, 6), hh + .3, Math.min(wd, 6)).rayTrace(e.toVector(), d, bd); if (r != null) { double q = r.getHitPosition().distance(e.toVector()); if (q < bd) { bd = q; best = n; } } } return best;
    }
    private static Location spot(Player p) { var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 40, FluidCollisionMode.NEVER, true); if (r == null) return null; Location l = r.getHitPosition().toLocation(p.getWorld()); if (r.getHitBlockFace() != null && r.getHitBlockFace().getModY() == 0) l.add(r.getHitBlockFace().getDirection().multiply(.4)); return l; }
    private final Map<UUID, Integer> last = new HashMap<>();
    private void act(Player p) {
        St s = on.get(p.getUniqueId()); String t = held(p); if (s == null || !s.ready || t == null) return; int now = Bukkit.getCurrentTick(); if (now - last.getOrDefault(p.getUniqueId(), -9) < 4) return; last.put(p.getUniqueId(), now); Object o = aim(p, s);
        if (s.held != null) { s.held = null; p.playSound(p, Sound.BLOCK_WOOD_PLACE, 1, 1); U.bar(p, "&a✔ Položeno"); return; }
        switch (t) {
            case "postava" -> { if (o instanceof Fig f) { edit(p, s, f); return; } Location l = spot(p); if (l == null) { U.bar(p, "&7Miř na zem"); return; } if (s.figs.size() >= MAXN) { U.bar(p, "&cVe scéně může být " + MAXN + " postav"); return; } Fig f = new Fig(); f.skin = p.getName(); l.setYaw(p.getYaw() + 180); l.setPitch(0); put(s, f, l); p.playSound(p, Sound.ENTITY_ARMOR_STAND_PLACE, 1, 1); U.bar(p, "&a🧍 Postava stojí. &7Klikni na ni a uprav ji."); }
            case "napis" -> { if (o instanceof Nap n) { edit(p, s, n); return; } if (s.naps.size() >= 12) { U.bar(p, "&cVe scéně může být 12 nápisů"); return; } Location l = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(8)); l.setYaw(p.getYaw() + 180); l.setPitch(0); Mobil.ask(pl, p, "&e3D nápis", "Text", 40, x -> { if (x.isBlank() || on.get(p.getUniqueId()) != s) return; Nap n = new Nap(); n.text = x; n.color = 1; n.at = l; spawn(n); s.naps.add(n); U.bar(p, "&a🅰 Hotovo. &7Klikni na nápis a uprav ho."); }); }
            case "presun" -> { if (o == null) { U.bar(p, "&7Miř na postavu nebo nápis"); return; } s.held = o; p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, .8f); U.bar(p, "&b✋ Držíš ji. &7Klikni, kam ji chceš dát."); }
            default -> { if (o instanceof Fig f) { kill(f); s.figs.remove(f); } else if (o instanceof Nap n) { n.d.remove(); s.naps.remove(n); } else { U.bar(p, "&7Miř na postavu nebo nápis"); return; } p.playSound(p, Sound.ENTITY_ITEM_BREAK, .7f, 1.2f); }
        }
    }
    @EventHandler(priority = EventPriority.LOW) public void use(PlayerInteractEvent e) { if (!is(e.getPlayer().getWorld()) || Telefon.I.active(e.getPlayer())) return; if (e.getAction() == Action.PHYSICAL) { e.setCancelled(true); return; } if (held(e.getPlayer()) == null) { if (e.getClickedBlock() != null && !Telefon.isPhone(e.getItem())) e.setCancelled(true); return; } e.setCancelled(true); if (e.getHand() == EquipmentSlot.HAND && e.getAction().isRightClick()) act(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOW) public void ent(PlayerInteractEntityEvent e) { if (!is(e.getPlayer().getWorld())) return; e.setCancelled(true); if (e.getHand() == EquipmentSlot.HAND) act(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOW) public void ent2(PlayerInteractAtEntityEvent e) { ent(e); }
    @EventHandler public void dmg(EntityDamageEvent e) { if (is(e.getEntity().getWorld())) e.setCancelled(true); }
    @EventHandler public void drop(PlayerDropItemEvent e) { if (is(e.getPlayer().getWorld())) e.setCancelled(true); }
    @EventHandler public void inv(InventoryClickEvent e) { if (is(e.getWhoClicked().getWorld()) && !(e.getView().getTopInventory().getHolder() instanceof Uprav) && e.getClickedInventory() == e.getWhoClicked().getInventory()) e.setCancelled(true); }
    @EventHandler public void food(FoodLevelChangeEvent e) { if (is(e.getEntity().getWorld())) e.setCancelled(true); }

    // ---------------- chod ----------------
    private static final String[] FXN = {"Žádný", "Jiskry", "Oheň", "Sníh", "Kouzla", "Kouř", "Srdíčka"}; private static final Particle[] FX = {null, Particle.ELECTRIC_SPARK, Particle.FLAME, Particle.SNOWFLAKE, Particle.ENCHANT, Particle.CAMPFIRE_COSY_SMOKE, Particle.HEART};
    private void tick() {
        for (St s : List.copyOf(on.values())) { if (!s.ready) continue; Player p = Bukkit.getPlayer(s.who); if (p == null || !is(p.getWorld())) continue; if (p.getLocation().getY() < 20 || p.getLocation().distanceSquared(s.mid) > 300 * 300) { p.teleport(s.mid); p.setFlying(true); } if (!p.getAllowFlight()) p.setAllowFlight(true);
            if (s.held instanceof Fig f) { Location l = spot(p); if (l != null) { l.setYaw(f.at.getYaw()); l.setPitch(f.at.getPitch()); f.at = l; if (f.seat != null) { f.m.leaveVehicle(); f.seat.remove(); f.seat = null; look(f); } else f.m.teleport(l); } } else if (s.held instanceof Nap n) { Location l = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(8)); l.setYaw(n.at.getYaw()); l.setPitch(0); n.at = l; n.d.teleport(l); }
            if (s.fx > 0 && Bukkit.getCurrentTick() % 4 < 2) for (Fig f : s.figs) p.spawnParticle(FX[s.fx], f.at.clone().add(0, .9 * f.scale, 0), s.fx == 6 ? 1 : 3, .6 * f.scale, .7 * f.scale, .6 * f.scale, s.fx == 6 ? 0 : .02); }
    }
    /** na 12 sekund schová mobil i nástroje, ať na obrázku nic nepřekáží */
    private void clean(Player p, St s) { p.getInventory().clear(); U.title(p, " ", " "); U.msg(p, "&f📸 Teď zmáčkni &eF1 &fa pak &eF2&f! &7Nástroje se vrátí za 12 sekund."); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline() && on.get(p.getUniqueId()) == s) tools(p); }, 240); }

    // ---------------- ukládání ----------------
    private YamlConfiguration saves(Player p) { return YamlConfiguration.loadConfiguration(new File(dir, p.getUniqueId() + ".yml")); }
    private void write(Player p, YamlConfiguration y) { dir.mkdirs(); try { y.save(new File(dir, p.getUniqueId() + ".yml")); } catch (Exception e) { pl.getLogger().warning("Studio: " + e.getMessage()); } }
    int count(Player p) { return saves(p).getKeys(false).size(); }
    /** pozice se ukládá vůči mapě, protože scéna se příště postaví jinam */
    private static String loc(St s, Location l) { return String.format(Locale.ROOT, "%.3f %.3f %.3f %.1f %.1f", l.getX() - s.slot * 1000, l.getY(), l.getZ(), l.getYaw(), l.getPitch()); }
    private Location loc(St s, String t) { String[] a = t.split(" "); return new Location(world(), Double.parseDouble(a[0]) + s.slot * 1000, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Float.parseFloat(a[3]), Float.parseFloat(a[4])); }
    private void save(Player p, St s, String name) {
        name = name.replaceAll("[&§\\p{Cntrl}]", "").strip(); if (name.isEmpty()) name = s.mapName; YamlConfiguration y = saves(p); String k = null; for (String q : y.getKeys(false)) if (name.equalsIgnoreCase(y.getString(q + ".jmeno"))) k = q; if (k == null && y.getKeys(false).size() >= SAVES) { U.msg(p, "&cMáš uložených " + SAVES + " scén. Nejdřív nějakou smaž v lobby: &f📱 Studio"); return; } if (k == null) k = "s" + Long.toString(System.currentTimeMillis(), 36); y.set(k, null);
        y.set(k + ".jmeno", name); y.set(k + ".hra", s.type.name()); y.set(k + ".mapa", s.map); y.set(k + ".cas", s.time); y.set(k + ".dest", s.rain); y.set(k + ".efekt", s.fx); y.set(k + ".zabery", s.cams.stream().map(l -> loc(s, l)).toList()); List<Map<String, Object>> f = new ArrayList<>(), n = new ArrayList<>();
        for (Fig q : s.figs) { Map<String, Object> m = new LinkedHashMap<>(); m.put("kde", loc(s, q.at)); m.put("skin", q.skin); m.put("vec", q.item); m.put("zbroj", q.armor); m.put("poza", q.pose); m.put("jmeno", q.name); m.put("velikost", q.scale); m.put("obrys", q.glow); m.put("telo", (double) q.head); f.add(m); } for (Nap q : s.naps) { Map<String, Object> m = new LinkedHashMap<>(); m.put("kde", loc(s, q.at)); m.put("text", q.text); m.put("barva", q.color); m.put("velikost", q.size); m.put("kamera", q.face); n.add(m); }
        y.set(k + ".postavy", f); y.set(k + ".napisy", n); write(p, y); U.msg(p, "&a💾 Scéna &f" + name + " &auložená. Najdeš ji v lobby: 📱 → Studio.");
    }
    private void load(Player p, String k) {
        YamlConfiguration y = saves(p); GameType g; try { g = GameType.valueOf(y.getString(k + ".hra", "")); } catch (IllegalArgumentException e) { U.msg(p, "&cTahle hra už neexistuje."); return; }
        build(p, g, y.getInt(k + ".mapa"), s -> { try { s.time = Math.floorMod(y.getInt(k + ".cas"), 5); s.rain = y.getBoolean(k + ".dest"); s.fx = Math.floorMod(y.getInt(k + ".efekt"), FX.length); for (String c : y.getStringList(k + ".zabery")) s.cams.add(loc(s, c)); if (!s.cams.isEmpty()) p.teleport(s.cams.get(0));
            for (Map<?, ?> m : y.getMapList(k + ".postavy")) { Fig f = new Fig(); f.skin = "" + m.get("skin"); f.item = "" + m.get("vec"); f.armor = "" + m.get("zbroj"); f.pose = "" + m.get("poza"); f.name = "" + m.get("jmeno"); f.scale = ((Number) m.get("velikost")).doubleValue(); f.glow = Boolean.TRUE.equals(m.get("obrys")); f.head = ((Number) m.get("telo")).floatValue(); put(s, f, loc(s, "" + m.get("kde"))); }
            for (Map<?, ?> m : y.getMapList(k + ".napisy")) { Nap n = new Nap(); n.text = "" + m.get("text"); n.color = Math.floorMod(((Number) m.get("barva")).intValue(), COL.length); n.size = ((Number) m.get("velikost")).doubleValue(); n.face = Boolean.TRUE.equals(m.get("kamera")); n.at = loc(s, "" + m.get("kde")); spawn(n); s.naps.add(n); } sky(p, s); } catch (RuntimeException e) { pl.getLogger().warning("Studio scéna: " + e); U.msg(p, "&cČást scény se nepodařilo načíst."); } });
    }
}
