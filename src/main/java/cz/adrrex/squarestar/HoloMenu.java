package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

/** 3D holografické menu: tlačítka z Display entit se vznášejí před hráčem (vidí je jen on), najetí pohledem je zvětší, klik spustí akci. */
public class HoloMenu implements Listener, CommandExecutor {
    private static final String TAG = "ss_holo";
    public record Tile(Material icon, String cs, String en, String cmd) {}
    private static final List<Tile> TILES = List.of(
        new Tile(Material.COMPASS, "Minihry", "Minigames", "hry"), new Tile(Material.GRASS_BLOCK, "Survival", "Survival", "survival"),
        new Tile(Material.NOTE_BLOCK, "Herna", "Arcade", "herna"), new Tile(Material.WRITABLE_BOOK, "Úkoly", "Quests", "ukoly"),
        new Tile(Material.DIAMOND, "Kosmetika", "Cosmetics", "kosmetika"), new Tile(Material.JUKEBOX, "Hudba", "Music", "hudba"),
        new Tile(Material.NAME_TAG, "Profil", "Profile", "profil"));
    private static final class Session { Runnable onCancel; boolean picked; List<Tile> tiles = TILES; List<java.util.function.Consumer<Player>> acts; final Map<Integer, List<Part>> models = new HashMap<>(); float spin, face; final List<Entity> all = new ArrayList<>(); final Map<UUID, Integer> hit = new HashMap<>(); final List<ItemDisplay> icons = new ArrayList<>(); final List<TextDisplay> labels = new ArrayList<>(); Vector center; World w; int hover = -1; }
    private final SquareStar pl; private final Map<UUID, Session> sessions = new HashMap<>(); private BukkitTask task;

    public HoloMenu(SquareStar pl) { this.pl = pl; DEBUG = pl.getConfig().getBoolean("debug.menu", false); Bukkit.getPluginManager().registerEvents(this, pl); }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (s instanceof Player p) { if (sessions.containsKey(p.getUniqueId())) close(p); else open(p); } return true;
    }
    /** NPC varianta: tlačítka se vznášejí mezi hráčem a postavou, nad nimi dialogová bublina */
    private static final Map<String, List<Tile>> NPC = Map.of(
        "knight", List.of(new Tile(Material.WRITABLE_BOOK, "Úkoly", "Quests", "@adrian"), new Tile(Material.CHEST, "Odměna", "Reward", "odmena"),
            new Tile(Material.NAME_TAG, "Profil", "Profile", "profil"), new Tile(Material.COMPASS, "Minihry", "Minigames", "hry")),
        "vidrift", List.of(new Tile(Material.SPYGLASS, "VidRift", "VidRift", "@vidrift"), new Tile(Material.JUKEBOX, "Hudba", "Music", "hudba"),
            new Tile(Material.NOTE_BLOCK, "Herna", "Arcade", "herna")),
        "rocket", List.of(new Tile(Material.FIREWORK_ROCKET, "Odlet", "Launch", "@rocket"), new Tile(Material.GRASS_BLOCK, "Survival", "Survival", "survival"),
            new Tile(Material.COMPASS, "Minihry", "Minigames", "hry")),
        "pvp", List.of(new Tile(Material.DIAMOND_SWORD, "PvP režimy", "PvP modes", "@pvp"), new Tile(Material.COMPASS, "Minihry", "Minigames", "hry"),
            new Tile(Material.WRITABLE_BOOK, "Úkoly", "Quests", "ukoly")),
        "redstone", List.of(new Tile(Material.REDSTONE, "Redstone týden", "Redstone week", "@redstone"), new Tile(Material.WRITABLE_BOOK, "Úkoly", "Quests", "ukoly")));
    private static final Map<String, String[]> SAY = Map.of("knight", new String[]{"&6&lSir Adrian\n&fAhoj, hrdino! Co potřebuješ?", "&6&lSir Adrian\n&fHello, hero! What do you need?"},
        "vidrift", new String[]{"&b&lVidRift\n&fVyber si, kam dál!", "&b&lVidRift\n&fPick where to go next!"},
        "rocket", new String[]{"&b&lKosmodrom\n&fPřipraven na start?", "&b&lSpaceport\n&fReady for launch?"},
        "pvp", new String[]{"&c&lPvP aréna\n&fChceš se utkat?", "&c&lPvP arena\n&fReady to fight?"},
        "redstone", new String[]{"&c&lRedstone\n&fPostav nejlepší stroj!", "&c&lRedstone\n&fBuild the best machine!"});
    /** vlastní 3D výběr s libovolnými akcemi (např. výběr biomu); Bedrock vrací false → volající ukáže své menu v inventáři */
    public boolean openChoices(Player p, String title, List<Tile> tiles, List<java.util.function.Consumer<Player>> acts, Map<Integer, Object[][]> models) { return openChoices(p, title, tiles, acts, models, null); }
    /** onCancel: spustí se, když hráč menu zavře bez výběru (Shift, odejde…) */
    public boolean openChoices(Player p, String title, List<Tile> tiles, List<java.util.function.Consumer<Player>> acts, Map<Integer, Object[][]> models, Runnable onCancel) {
        if (Ranks.bedrock(p)) return false;
        Location eye = p.getEyeLocation(); Vector fwd = eye.getDirection().setY(0); if (fwd.lengthSquared() < 1e-6) fwd = new Vector(0, 0, 1); fwd.normalize();
        build(p, eye.clone().add(fwd.clone().multiply(tiles.size() > 8 ? 3.6 : 2.6)), fwd, tiles, title);   // velké menu dál, ať je vidět celé najednou
        var se = sessions.get(p.getUniqueId()); if (se == null) return true; se.acts = acts;
        for (int k : models.keySet()) if (k < se.labels.size()) { var lb = se.labels.get(k); lb.teleport(lb.getLocation().add(0, -0.38, 0)); }   // popisek pod ostrůvek, ať ho nezakrývá se.onCancel = onCancel; se.face = (float) Math.atan2(-fwd.getX(), -fwd.getZ());
        for (var en : models.entrySet()) { var icon = se.icons.get(en.getKey()); icon.setItemStack(null);
            List<Part> parts = new ArrayList<>();
            for (Object[] o : en.getValue()) { var bd = se.w.spawn(icon.getLocation(), BlockDisplay.class, d -> { d.setBlock(((Material) o[0]).createBlockData()); d.setPersistent(false); d.setVisibleByDefault(false); d.addScoreboardTag(TAG);
                    d.setBrightness(new Display.Brightness(15, 15)); d.setInterpolationDuration(3); });
                float[] v = new float[6]; for (int k = 0; k < 6; k++) v[k] = ((Number) o[k + 1]).floatValue();
                Part pt = new Part(bd, v, en.getKey() >= 5 ? 0.2f : 0.35f); parts.add(pt); pose(pt, se.face, 0.6f, 1f); p.showEntity(pl, bd); se.all.add(bd); }
            se.models.put(en.getKey(), parts); }
        return true;
    }
    /** kousek 3D ostrůvku: rozměry x,y,z,š,v,h v jednotkách po 0.125 bloku, střed ostrůvku je v nule */
    private record Part(BlockDisplay d, float[] v, float tilt) {}
    private static void pose(Part pt, float face, float angle, float zoom) {
        float u = 0.125f * zoom; var q = new org.joml.Quaternionf().rotateY(face).rotateX(pt.tilt).rotateY(angle);   // čelem k hráči a nakloněný k němu, ať je vidět vršek
        var off = new org.joml.Vector3f(pt.v[0] * u, (pt.v[1] - 1.4f) * u, pt.v[2] * u); q.transform(off);
        pt.d.setInterpolationDelay(0); pt.d.setTransformation(new org.bukkit.util.Transformation(off, q, new org.joml.Vector3f(pt.v[3] * u, pt.v[4] * u, pt.v[5] * u), new org.joml.Quaternionf()));
    }
    private void pick(Player p, Session se, int i) {
        se.picked = true;
        DEBUG = pl.getConfig().getBoolean("debug.menu", false);
        if (DEBUG) pl.getLogger().info("menu: " + p.getName() + " vybral " + se.tiles.get(i).cs());
        p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f); var act = se.acts != null ? se.acts.get(i) : null; String cmd = se.tiles.get(i).cmd; close(p);
        if (act != null) act.accept(p); else run(p, cmd);
    }
    public boolean hasNpc(String kind) { return NPC.containsKey(kind); }
    public void openNpc(Player p, Entity npc, String kind) {
        if (!NPC.containsKey(kind)) return;
        if (Ranks.bedrock(p)) { openChest(p, NPC.get(kind)); return; }
        Vector toNpc = npc.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0); if (toNpc.lengthSquared() < 1e-6) toNpc = new Vector(0, 0, 1); toNpc.normalize();
        Location mid = npc.getLocation().add(0, 1.3, 0).subtract(toNpc.clone().multiply(1.8)); if (mid.distanceSquared(p.getEyeLocation()) > 2.8 * 2.8) mid = p.getEyeLocation().add(toNpc.clone().multiply(2.6));
        build(p, mid, toNpc, NPC.get(kind), Lang.en(p) ? SAY.get(kind)[1] : SAY.get(kind)[0]);
        p.playSound(npc.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1.0f);
    }
    public void open(Player p) {
        if (Ranks.bedrock(p)) { openChest(p, TILES); return; }   // Bedrock: obyčejné menu v inventáři (plovoucí 3D předměty tam nejsou spolehlivé)
        Location eye = p.getEyeLocation(); Vector fwd = eye.getDirection().setY(0); if (fwd.lengthSquared() < 1e-6) fwd = new Vector(0, 0, 1); fwd.normalize();
        build(p, eye.clone().add(fwd.clone().multiply(2.6)), fwd, TILES, "&6&l♂ SQUARESTAR &8| &7" + (Lang.en(p) ? "look and click · Shift = close" : "podívej se a klikni · Shift = zavřít"));
    }
    private void build(Player p, Location mid, Vector fwd, List<Tile> tiles, String titleText) {
        mid = mid.clone().add(0, 0.6, 0);   // menu trochu výš, ať se nekouká pod sebe
        close(p); boolean en = Lang.en(p); Session se = new Session(); se.w = p.getWorld(); se.tiles = tiles;
        Vector right = new Vector(-fwd.getZ(), 0, fwd.getX());   // vektor doprava od pohledu
        se.center = mid.toVector();
        int per = tiles.size() > 8 ? 5 : 4; double gap = tiles.size() > 8 ? 1.65 : 1.32, lift = Math.max(0, (tiles.size() + per - 1) / per - 2) * 0.66 + (tiles.size() > 8 ? 0.35 : 0);   // velké menu (ostrůvky): řady dál od sebe, ať popisky nezakrývají   // 3. řada by byla pod podlahou: celé menu výš
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i); int row = i / per, col = i % per, inRow = Math.min(per, tiles.size() - row * per);
            double ox = (col - (inRow - 1) / 2.0) * 1.25, oy = 0.5 + lift - row * gap;
            Location at = mid.clone().add(right.clone().multiply(ox)).add(0, oy, 0);
            var icon = se.w.spawn(at, ItemDisplay.class, d -> { d.setItemStack(new ItemStack(t.icon)); d.setBillboard(Display.Billboard.VERTICAL); d.setPersistent(false); d.setVisibleByDefault(false); d.addScoreboardTag(TAG);
                d.setBrightness(new Display.Brightness(15, 15)); d.setViewRange(1f); d.setInterpolationDuration(4); scale(d, 0.8f); });
            var label = se.w.spawn(at.clone().add(0, -0.62, 0), TextDisplay.class, d -> { d.setBillboard(Display.Billboard.VERTICAL); d.setPersistent(false); d.setVisibleByDefault(false); d.addScoreboardTag(TAG);
                d.text(U.c("&f&l" + (en ? t.en : t.cs))); d.setBackgroundColor(Color.fromARGB(130, 10, 10, 20)); d.setBrightness(new Display.Brightness(15, 15)); d.setViewRange(1f); });
            var hit = se.w.spawn(at.clone().add(0, -0.45, 0), Interaction.class, d -> { d.setInteractionWidth(1.0f); d.setInteractionHeight(1.1f); d.setPersistent(false); d.setVisibleByDefault(false); d.addScoreboardTag(TAG); });
            for (Entity e : List.of(icon, label, hit)) { p.showEntity(pl, e); se.all.add(e); }
            se.hit.put(hit.getUniqueId(), i); se.icons.add(icon); se.labels.add(label);
        }
        var title = se.w.spawn(mid.clone().add(0, 1.55 + lift, 0), TextDisplay.class, d -> { d.setBillboard(Display.Billboard.VERTICAL); d.setPersistent(false); d.setVisibleByDefault(false); d.addScoreboardTag(TAG);
            d.text(U.c(titleText)); d.setBackgroundColor(Color.fromARGB(150, 10, 10, 20)); d.setBrightness(new Display.Brightness(15, 15)); d.setViewRange(1f); });
        p.showEntity(pl, title); se.all.add(title);
        sessions.put(p.getUniqueId(), se);
        p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.8f, 1.3f);
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 2, 2);
    }
    private static final class ChestHolder implements org.bukkit.inventory.InventoryHolder { public org.bukkit.inventory.Inventory getInventory() { return null; } }
    private void openChest(Player p, List<Tile> tiles) {
        boolean en = Lang.en(p); var inv = Bukkit.createInventory(new ChestHolder(), 18, U.c("&6&l♂ SquareStar " + (en ? "menu" : "menu")));
        int[] slots = {1, 2, 3, 4, 5, 6, 7};
        for (int i = 0; i < tiles.size(); i++) { Tile t = tiles.get(i); inv.setItem(slots[i] + 9 * (i / 7), U.item(t.icon, 1, "&e&l" + (en ? t.en : t.cs), en ? "&7Click to open" : "&7Klikni pro otevření")); }
        p.openInventory(inv); p.playSound(p, Sound.BLOCK_CHEST_OPEN, 0.6f, 1.4f);
    }
    @EventHandler public void chestClick(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof ChestHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); var it = e.getCurrentItem(); if (it == null) return;
        for (Tile t : allTiles()) if (t.icon == it.getType()) { p.closeInventory(); run(p, t.cmd); return; }
    }
    private void run(Player p, String cmd) {
        if (!cmd.startsWith("@")) { p.performCommand(cmd); return; }
        switch (cmd) { case "@rocket" -> pl.lobby.rocketDialog(p); case "@pvp" -> pl.games.openPvp(p); case "@adrian" -> pl.rpg.open(p); case "@redstone" -> pl.fx.openRedstone(p); case "@vidrift" -> pl.fx.openVidrift(p); default -> { } }
    }
    private static List<Tile> allTiles() { List<Tile> l = new ArrayList<>(TILES); NPC.values().forEach(l::addAll); return l; }
    private static void scale(Display d, float s) { d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(s, s, s), new org.joml.Quaternionf())); }
    public void close(Player p) { var se = sessions.remove(p.getUniqueId()); if (se != null) { for (Entity e : se.all) e.remove(); if (!se.picked && se.onCancel != null) se.onCancel.run(); } if (sessions.isEmpty() && task != null) { task.cancel(); task = null; } }
    private void tick() {
        for (UUID u : new ArrayList<>(sessions.keySet())) { Player p = Bukkit.getPlayer(u); var se = sessions.get(u);
            if (p == null || !p.isOnline() || p.getWorld() != se.w || p.getLocation().toVector().distanceSquared(se.center) > 100) { if (p != null) close(p); else sessions.remove(u); continue; }
            int h = aimed(p, se);
            if (se.models.containsKey(se.hover) && h != se.hover) for (Part pt : se.models.get(se.hover)) pose(pt, se.face, 0.6f, 1f);
            if (se.models.containsKey(h)) { se.spin = h == se.hover ? se.spin + 0.09f : 0.6f; for (Part pt : se.models.get(h)) pose(pt, se.face, se.spin, 1.2f); }   // ostrůvek, na který se díváš, se zvětší a točí
            if (h != se.hover) { if (se.hover >= 0) scale(se.icons.get(se.hover), 0.8f); if (h >= 0) { scale(se.icons.get(h), 1.15f); p.playSound(p, Sound.UI_BUTTON_CLICK, 0.4f, 1.6f); } se.hover = h; }
            if (h >= 0) { se.icons.get(h).setRotation(se.icons.get(h).getLocation().getYaw(), 0); p.spawnParticle(Particle.END_ROD, se.icons.get(h).getLocation().add(0, 0.2, 0), 1, 0.25, 0.25, 0.25, 0.01); }
        }
    }
    /** tlačítko, na jehož střed se hráč dívá nejpříměji (u těsně nad sebou ležících tlačítek nerozhoduje, které paprsek trefí dřív) */
    public static boolean DEBUG;
    private static int aimed(Player p, Session se) {
        Vector eye = p.getEyeLocation().toVector(), dir = p.getEyeLocation().getDirection(); int best = -1; double bestAng = 0.2;
        for (int i = 0; i < se.icons.size(); i++) { Vector to = se.icons.get(i).getLocation().toVector().subtract(eye);
            double ang = to.angle(dir); if (ang < bestAng) { bestAng = ang; best = i; } }
        if (DEBUG && p.getTicksLived() % 20 == 0) Bukkit.getLogger().info("menu aim " + p.getName() + " best=" + best + " ang=" + String.format("%.3f", bestAng) + " dir=" + dir + " eye=" + eye + " icon0=" + (se.icons.isEmpty() ? "-" : se.icons.get(0).getLocation().toVector()));
        return best;
    }
    private boolean click(Player p, Entity e) {
        var se = sessions.get(p.getUniqueId()); if (se == null || !e.getScoreboardTags().contains(TAG)) return false;
        Integer i = se.hover >= 0 ? Integer.valueOf(se.hover) : se.hit.get(e.getUniqueId()); if (i == null) return true;
        pick(p, se, i); return true;
    }
    private String kindOf(Entity en) { for (String t : en.getScoreboardTags()) if (t.startsWith("ss_npc3d:")) return t.substring(9); return null; }
    @EventHandler(priority = EventPriority.HIGHEST) public void npcRc(PlayerInteractEntityEvent e) {
        String k = kindOf(e.getRightClicked()); if (k == null || e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return; e.setCancelled(true); openNpc(e.getPlayer(), e.getRightClicked(), k); }
    @EventHandler(priority = EventPriority.HIGHEST) public void npcLc(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        String k = kindOf(e.getAttacked()); if (k == null) return; e.setCancelled(true); openNpc(e.getPlayer(), e.getAttacked(), k); }
    /** klient trefí entitu jen do 3 bloků – proto se klik bere i ze vzduchu podle toho, na co se hráč právě dívá (hover počítá server) */
    private void clickHover(Player p) {
        var se = sessions.get(p.getUniqueId()); if (se == null || se.hover < 0) return;
        pick(p, se, se.hover);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void airClick(PlayerInteractEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !sessions.containsKey(e.getPlayer().getUniqueId())) return;
        e.setCancelled(true); clickHover(e.getPlayer()); }
    @EventHandler public void swing(PlayerAnimationEvent e) { if (sessions.containsKey(e.getPlayer().getUniqueId())) clickHover(e.getPlayer()); }
    @EventHandler public void rc(PlayerInteractEntityEvent e) { if (click(e.getPlayer(), e.getRightClicked())) e.setCancelled(true); }
    @EventHandler public void lc(EntityDamageByEntityEvent e) { if (e.getDamager() instanceof Player p && click(p, e.getEntity())) e.setCancelled(true); }
    @EventHandler public void sneak(PlayerToggleSneakEvent e) { if (e.isSneaking() && sessions.containsKey(e.getPlayer().getUniqueId())) close(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { close(e.getPlayer()); }
    public void disable() { for (UUID u : new ArrayList<>(sessions.keySet())) { Player p = Bukkit.getPlayer(u); if (p != null) close(p); } }
}
