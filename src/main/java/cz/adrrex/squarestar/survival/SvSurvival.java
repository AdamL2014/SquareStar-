package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Random;

/**
 * Survival na SquareStaru: obyčejný survival + vesmírné suroviny, stroje ve stylu Create a raketa na jiné planety.
 * Má vlastní inventář (lobby věci se nemíchají se survivalem). /survival = vstup, /lobby = návrat.
 */
public final class SvSurvival implements Listener {
    public static SvSurvival I;
    public static final String SURV = "ss_survival", MOON = "ss_moon", VENUS = "ss_venus", STATION = "ss_station";
    final SquareStar pl;
    public final Machines machines;
    final Rocket rocket;
    public SvExtras extras;
    private final Random rnd = new Random();

    public SvSurvival(SquareStar pl) {
        I = this; this.pl = pl;
        SvItems.recipes(pl);
        machines = new Machines(pl); rocket = new Rocket(pl); extras = new SvExtras(pl, this);
        var pm = Bukkit.getPluginManager();
        pm.registerEvents(this, pl); pm.registerEvents(machines, pl); pm.registerEvents(rocket, pl);
        // kyslík na Měsíci a Venuši
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) air(p); }, 40, 40);
        // padající meteority v survivalu (každých 15–25 minut)
        Bukkit.getScheduler().runTaskTimer(pl, this::meteorTick, 20L * 60, 20L * 60);
        Bukkit.getScheduler().runTaskLater(pl, this::npc, 60);
    }
    // ---------------- vstup z lobby (NPC vedle AdrrexAI) ----------------
    private static final String NPC = "sv_npc";
    private void npc() {
        if (pl.mars == null) return;
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(NPC)) e.remove();
        Location l = new Location(pl.mars, -3.5, cz.adrrex.squarestar.Lobby.Y + 1, 13.5); l.setDirection(new org.bukkit.util.Vector(0, 0, -1));
        pl.mars.spawn(l, org.bukkit.entity.Mannequin.class, m -> { cz.adrrex.squarestar.LobbyFx.npc(m, "&a&l🌍 SURVIVAL", "&7Rakety • stroje • planety &8· &eklikni", "npc");
            cz.adrrex.squarestar.LobbyFx.suit(m, Color.fromRGB(0x3a7bd5), Material.IRON_PICKAXE); m.addScoreboardTag(NPC); m.setPersistent(false); });
        logo3d(new Location(pl.mars, -3.5, cz.adrrex.squarestar.Lobby.Y + 4.3, 13.5));
    }
    // ---------- 3D logo SURVIVAL z bloků: když se na něj hráč podívá, písmena se rozvlní ----------
    private final java.util.List<org.bukkit.entity.BlockDisplay> logo = new java.util.ArrayList<>();
    private final java.util.List<Integer> logoLetter = new java.util.ArrayList<>();
    private final java.util.List<org.joml.Vector3f> logoBase = new java.util.ArrayList<>();
    private final java.util.List<org.joml.Vector3f> logoSize = new java.util.ArrayList<>();
    private Location logoAt; private int logoAnim = -1, logoT;
    private static final String[] FONT = {
            // 5×7 tučné písmo (S U R V I A L)
            "S:01111,11000,11000,01110,00011,00011,11110", "U:11011,11011,11011,11011,11011,11011,01110", "R:11110,11011,11011,11110,11011,11011,11011",
            "V:11011,11011,11011,11011,11011,01110,00100", "I:11111,01110,01110,01110,01110,01110,11111", "A:01110,11011,11011,11111,11011,11011,11011", "L:11000,11000,11000,11000,11000,11000,11111"};
    private void logo3d(Location at) {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("sv_logo")) e.remove();
        logo.clear(); logoLetter.clear(); logoBase.clear(); logoSize.clear(); logoAt = at;
        String txt = "SURVIVAL"; float px = 0.26f, gap = 0.16f, depth = 0.3f;
        float total = txt.length() * (5 * px) + (txt.length() - 1) * gap;
        for (int li = 0; li < txt.length(); li++) {
            String rows = null; for (String f : FONT) if (f.charAt(0) == txt.charAt(li)) rows = f.substring(2);
            String[] r = rows.split(",");
            float x0 = total / 2 - li * (5 * px + gap);          // text čtený od spawnu (dívá se na +z) jde po -x
            for (int y = 0; y < 7; y++) { int x = 0;
                while (x < 5) { if (r[y].charAt(x) != '1') { x++; continue; }
                    int run = x; while (run < 5 && r[y].charAt(run) == '1') run++;
                    Material m = y <= 1 ? Material.LIME_CONCRETE : y <= 3 ? Material.LIME_TERRACOTTA : y <= 5 ? Material.GREEN_CONCRETE : Material.GREEN_TERRACOTTA;
                    org.joml.Vector3f pos = new org.joml.Vector3f(x0 - run * px, (6 - y) * px, -depth / 2), size = new org.joml.Vector3f((run - x) * px, px, depth);
                    final int L = li;
                    var d = pl.mars.spawn(at, org.bukkit.entity.BlockDisplay.class, e -> { e.setBlock(m.createBlockData()); e.setPersistent(false); e.addScoreboardTag("sv_logo");
                        e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); e.setInterpolationDuration(3);
                        e.setTransformation(new org.bukkit.util.Transformation(pos, new org.joml.Quaternionf(), size, new org.joml.Quaternionf())); });
                    logo.add(d); logoLetter.add(L); logoBase.add(pos); logoSize.add(size);
                    org.joml.Vector3f sp = new org.joml.Vector3f(pos.x - 0.06f, pos.y - 0.06f, pos.z + depth), ss = new org.joml.Vector3f(size.x + 0.12f, size.y + 0.12f, 0.12f);
                    var sh = pl.mars.spawn(at, org.bukkit.entity.BlockDisplay.class, e -> { e.setBlock(Material.BLACK_CONCRETE.createBlockData()); e.setPersistent(false); e.addScoreboardTag("sv_logo");
                        e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); e.setInterpolationDuration(3);
                        e.setTransformation(new org.bukkit.util.Transformation(sp, new org.joml.Quaternionf(), ss, new org.joml.Quaternionf())); });
                    logo.add(sh); logoLetter.add(L); logoBase.add(sp); logoSize.add(ss);
                    x = run; }
            }
            // tmavý obrys/stín za písmenem
        }
        Bukkit.getScheduler().runTaskTimer(pl, this::logoTick, 5, 2);
    }
    private void logoTick() {
        if (logo.isEmpty() || logoAt == null) return;
        logoT++;
        // někdo se dívá na logo? (do 25 bloků, odchylka pohledu pod 8°)
        if (logoAnim < 0 && logoT % 3 == 0) for (Player p : pl.mars.getPlayers()) {
            var eye = p.getEyeLocation(); var to = logoAt.clone().add(0, 0.7, 0).toVector().subtract(eye.toVector());
            if (to.length() > 25 || to.length() < 1) continue;
            if (eye.getDirection().angle(to) < Math.toRadians(8)) { logoAnim = 0; p.playSound(p, Sound.BLOCK_GRASS_PLACE, 1, 1.4f); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.4f, 1.8f); break; }
        }
        boolean anim = logoAnim >= 0;
        if (!anim && logoT % 10 != 0) return;
        for (int i = 0; i < logo.size(); i++) {
            var d = logo.get(i); if (!d.isValid()) continue;
            int L = logoLetter.get(i); var b = logoBase.get(i);
            float dy, spin = 0;
            if (anim) { double ph = logoAnim * 0.35 - L * 0.7; dy = (float) Math.max(0, Math.sin(ph)) * 0.55f; }
            else dy = (float) Math.sin(logoT * 0.05 + L * 0.5) * 0.06f;   // jemné vznášení
            d.setInterpolationDelay(0);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(b.x, b.y + dy, b.z), new org.joml.Quaternionf().rotateX(spin), logoSize.get(i), new org.joml.Quaternionf()));
            if (anim && L == (logoAnim / 2) % 8 && logoAnim % 2 == 0) pl.mars.spawnParticle(Particle.HAPPY_VILLAGER, logoAt.clone().add(b.x, b.y + 0.6, 0), 2, 0.2, 0.2, 0.1);
        }
        if (anim && ++logoAnim > 40) logoAnim = -1;
    }
    @EventHandler public void npcClick(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (e.getRightClicked().getScoreboardTags().contains(NPC)) { e.setCancelled(true); enter(e.getPlayer()); }
    }
    @EventHandler public void npcHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (e.getEntity().getScoreboardTags().contains(NPC)) { e.setCancelled(true); if (e.getDamager() instanceof Player p) enter(p); }
    }
    public static boolean is(World w) { return w != null && w.getName().startsWith("ss_") && (w.getName().equals(SURV) || w.getName().equals(MOON) || w.getName().equals(VENUS) || w.getName().equals(STATION)); }
    /** gravitace na planetách (null = normální logika serveru) */
    public static Double gravity(World w) {
        if (w == null) return null;
        return switch (w.getName()) { case MOON -> 0.016; case STATION -> 0.02; case VENUS -> 0.07; case SURV -> 0.08; default -> null; };
    }

    // ---------------- světy ----------------
    public World world(String name) {
        World w = Bukkit.getWorld(name); if (w != null) return w;
        WorldCreator c = new WorldCreator(name);
        switch (name) {
            case MOON -> c.environment(World.Environment.NORMAL).generator(new Gen.Moon());   // ne END – tam by se spustil boj s drakem
            case VENUS -> c.environment(World.Environment.NETHER).generator(new Gen.Venus());
            case STATION -> c.environment(World.Environment.NORMAL).generator(new Gen.Void());
            default -> c.environment(World.Environment.NORMAL);
        }
        w = c.createWorld();
        if (w == null) return null;
        w.setKeepSpawnInMemory(false);
        if (name.equals(SURV)) {
            w.getPopulators().add(new Gen.OrePop("titan_ore", 0.006, -50, 40));
            w.getPopulators().add(new Gen.CraterPop());
            w.getPopulators().add(new SvExtras.Dungeon());
            extras.ensureHub(w);
            w.setDifficulty(Difficulty.NORMAL);
        } else {
            w.setDifficulty(Difficulty.PEACEFUL);
            w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, name.equals(VENUS));
            if (!name.equals(VENUS)) w.setTime(18000);   // věčná noc = černé nebe s hvězdami (vesmír)
            w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            buildPad(w);
        }
        return w;
    }
    /** přistávací rampa na planetě (u 0,0) */
    public Location padOf(World w) {
        int y = w.getName().equals(STATION) ? 100 : w.getHighestBlockYAt(0, 0);
        Block c = w.getBlockAt(0, y, 0);
        if (!"launchpad".equals(SvItems.blockId(c))) { buildPad(w); y = w.getName().equals(STATION) ? 100 : w.getHighestBlockYAt(0, 0); }
        return new Location(w, 0, y, 0);
    }
    private void buildPad(World w) {
        int y = w.getName().equals(STATION) ? 100 : w.getHighestBlockYAt(0, 0);
        if (w.getName().equals(STATION)) station(w);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
            w.getBlockAt(x, y, z).setType(edge ? ((x + z) % 2 == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE) : Material.LIGHT_GRAY_CONCRETE, false);
            for (int k = 1; k <= 6; k++) if (w.getBlockAt(x, y + k, z).getType() != Material.AIR && !w.getName().equals(STATION)) w.getBlockAt(x, y + k, z).setType(Material.AIR, false);
        }
        SvItems.place(w.getBlockAt(0, y, 0), "launchpad");
        machines.all.put(Machines.M.key(w.getName(), 0, y, 0), new Machines.M("launchpad", w.getName(), 0, y, 0));
        w.setSpawnLocation(2, y + 1, 0);
    }
    /** vesmírná stanice: paluba, kopule a moduly ve vzduchoprázdnu */
    private void station(World w) {
        int y = 100;
        for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) {
            double d = Math.hypot(x, z); if (d > 16) continue;
            w.getBlockAt(x, y, z).setType(d > 15 ? Material.CYAN_STAINED_GLASS : (int) d % 5 == 0 ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE, false);
            w.getBlockAt(x, y - 1, z).setType(Material.GRAY_CONCRETE, false);
            if (d > 15) for (int k = 1; k <= 3; k++) w.getBlockAt(x, y + k, z).setType(Material.LIGHT_BLUE_STAINED_GLASS, false);
            if ((x * 7 + z * 3) % 11 == 0) w.getBlockAt(x, y, z).setType(Material.SEA_LANTERN, false);
        }
        int[][] mods = {{10, 0}, {-10, 0}, {0, 10}, {0, -10}};
        for (int[] m : mods) for (int a = -3; a <= 3; a++) for (int c = -3; c <= 3; c++) for (int k = 1; k <= 5; k++) {
            boolean wall = Math.abs(a) == 3 || Math.abs(c) == 3;
            Material mt = k == 5 ? Material.WHITE_CONCRETE : wall ? (k == 3 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.LIGHT_GRAY_CONCRETE) : Material.AIR;
            w.getBlockAt(m[0] + a, y + k, m[1] + c).setType(mt, false);
        }
        for (int[] m : mods) { int dx = -Integer.signum(m[0]), dz = -Integer.signum(m[1]); for (int k = 1; k <= 2; k++) w.getBlockAt(m[0] + dx * 3, y + k, m[1] + dz * 3).setType(Material.AIR, false); }
        w.getBlockAt(10, y + 1, 0).setType(Material.CRAFTING_TABLE, false); w.getBlockAt(10, y + 1, 1).setType(Material.FURNACE, false);
        w.getBlockAt(-10, y + 1, 0).setType(Material.CHEST, false); w.getBlockAt(0, y + 1, 10).setType(Material.RED_BED, false);
        w.getBlockAt(0, y + 1, -10).setType(Material.ENCHANTING_TABLE, false);
    }

    // ---------------- vstup a odchod ----------------
    public void enter(Player p) {
        if (is(p.getWorld())) { U.msg(p, "&7Už jsi v survivalu."); return; }
        World w = world(SURV); if (w == null) { U.msg(p, "&cSurvival se nepodařilo načíst."); return; }
        Location to = null;
        String s = p.getPersistentDataContainer().get(U.key("sv_loc"), PersistentDataType.STRING);
        if (s != null) { String[] a = s.split(","); World lw = world(a[0]); if (lw != null) to = new Location(lw, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5])); }
        if (to == null) to = extras.hub(w).add(0, 0, 4);
        p.teleport(to);
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void world(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer(); boolean from = is(e.getFrom()), to = is(p.getWorld());
        if (!from && to) load(p);
        else if (from && !to) store(p, e.getFrom());
    }
    private void load(Player p) {
        var pdc = p.getPersistentDataContainer();
        p.getInventory().clear(); p.getEnderChest().clear(); p.setItemOnCursor(null);
        byte[] inv = pdc.get(U.key("sv_inv"), PersistentDataType.BYTE_ARRAY);
        byte[] ec = pdc.get(U.key("sv_ec"), PersistentDataType.BYTE_ARRAY);
        try { if (inv != null) p.getInventory().setContents(ItemStack.deserializeItemsFromBytes(inv)); if (ec != null) p.getEnderChest().setContents(ItemStack.deserializeItemsFromBytes(ec)); } catch (Exception ignored) { }
        p.setGameMode(GameMode.SURVIVAL); p.setAllowFlight(false); p.setFlying(false);
        p.setHealth(Math.max(1, Math.min(20, pdc.getOrDefault(U.key("sv_hp"), PersistentDataType.DOUBLE, 20.0))));
        p.setFoodLevel(pdc.getOrDefault(U.key("sv_food"), PersistentDataType.INTEGER, 20));
        p.setLevel(pdc.getOrDefault(U.key("sv_lvl"), PersistentDataType.INTEGER, 0)); p.setExp(pdc.getOrDefault(U.key("sv_exp"), PersistentDataType.FLOAT, 0f));
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType());
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (is(p.getWorld())) extras.kit(p); }, 5);
        if (inv == null) {   // první vstup: startovní balíček a vysvětlení
            p.getInventory().addItem(new ItemStack(Material.STONE_PICKAXE), new ItemStack(Material.BREAD, 8), new ItemStack(Material.TORCH, 16));
            U.title(p, "&a&l🌍 SURVIVAL", "&7Najdi kráter po meteoritu a začni stavět");
            U.msg(p, "&a&lVítej v survivalu! &7Postup:");
            U.msg(p, "&71) Najdi &5kráter po meteoritu &7a vytěž &5meteorit &7(padají i z nebe!)");
            U.msg(p, "&72) Roztav ho v peci na &5meteoritové pláty &7→ vyrob &e☀ solární panely");
            U.msg(p, "&73) Pod Y 40 najdeš &ftitan&7. Z něj &6⚙ motor&7, &7⚒ drtič &7a &b🔩 montážní linku");
            U.msg(p, "&74) Spoj stroje &fhřídelemi &7(hromosvody) se zdrojem pohonu – kola se roztočí");
            U.msg(p, "&75) Na lince vyrob &cdíly rakety&7, postav &craketovou rampu &7a leť na &fMěsíc&7, &bstanici &7nebo &6Venuši&7!");
            U.msg(p, "&7Recepty strojů: &e/survival recepty &7| zpět do lobby: &e/lobby");
        }
    }
    private void store(Player p, World from) {
        var pdc = p.getPersistentDataContainer();
        pdc.set(U.key("sv_inv"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(p.getInventory().getContents()));
        pdc.set(U.key("sv_ec"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(p.getEnderChest().getContents()));
        pdc.set(U.key("sv_hp"), PersistentDataType.DOUBLE, p.getHealth()); pdc.set(U.key("sv_food"), PersistentDataType.INTEGER, p.getFoodLevel());
        pdc.set(U.key("sv_lvl"), PersistentDataType.INTEGER, p.getLevel()); pdc.set(U.key("sv_exp"), PersistentDataType.FLOAT, p.getExp());
        Location l = p.getLocation();
        // poslední místo v survivalu (pozice před odchodem – bereme ze světa, odkud odešel)
        Location last = lastPos.getOrDefault(p.getUniqueId(), from.getSpawnLocation());
        pdc.set(U.key("sv_loc"), PersistentDataType.STRING, last.getWorld().getName() + "," + last.getX() + "," + last.getY() + "," + last.getZ() + "," + last.getYaw() + "," + last.getPitch());
        p.getInventory().clear(); p.getEnderChest().clear(); p.setItemOnCursor(null);
        SvExtras.resetScale(p);
        p.setGameMode(GameMode.ADVENTURE); p.setHealth(20); p.setFoodLevel(20); p.setLevel(0); p.setExp(0);
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType());
        if (l.getWorld() == pl.mars) Bukkit.getScheduler().runTask(pl, () -> pl.lobby.giveItems(p));
    }
    private final java.util.Map<java.util.UUID, Location> lastPos = new java.util.HashMap<>();
    @EventHandler public void move(org.bukkit.event.player.PlayerMoveEvent e) { if (is(e.getTo().getWorld()) && e.hasChangedBlock()) lastPos.put(e.getPlayer().getUniqueId(), e.getTo().clone()); }
    @EventHandler(priority = EventPriority.HIGHEST) public void respawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!is(p.getWorld())) return;
        Location bed = p.getRespawnLocation();
        e.setRespawnLocation(bed != null && is(bed.getWorld()) ? bed : extras.hub(world(SURV)).add(0, 0, 4));
    }

    // ---------------- kyslík ----------------
    private void air(Player p) {
        String w = p.getWorld().getName();
        if (!(w.equals(MOON) || w.equals(VENUS)) || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        ItemStack h = p.getInventory().getHelmet();
        if (SvItems.is(h, "oxygen_helmet") || "oxygen_helmet".equals(U.tagOf(h, "ss_item"))) return;
        p.damage(2.0); U.bar(p, "&c🫧 Dusíš se! &7Nasaď si &bkyslíkovou helmu &7(montážní linka)");
    }

    // ---------------- meteority z nebe ----------------
    private int nextMeteor = 15 + new Random().nextInt(10), minutes;
    private void meteorTick() {
        if (++minutes < nextMeteor) return;
        minutes = 0; nextMeteor = 15 + rnd.nextInt(11);
        World w = Bukkit.getWorld(SURV); if (w == null || w.getPlayers().isEmpty()) return;
        Player t = w.getPlayers().get(rnd.nextInt(w.getPlayers().size()));
        double a = rnd.nextDouble() * Math.PI * 2, r = 40 + rnd.nextInt(50);
        int x = t.getLocation().getBlockX() + (int) (Math.cos(a) * r), z = t.getLocation().getBlockZ() + (int) (Math.sin(a) * r);
        meteor(w, x, z);
    }
    public void meteor(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z);
        Location target = new Location(w, x + 0.5, y + 1, z + 0.5), start = target.clone().add(-60, 120, -30);
        for (Player p : w.getPlayers()) { U.msg(p, "&6☄ &eMeteorit padá k souřadnicím &f" + x + " " + z + "&e! Bude v něm meteoritová ruda."); p.playSound(p, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 0.5f); }
        org.bukkit.entity.BlockDisplay rock = w.spawn(start, org.bukkit.entity.BlockDisplay.class, d -> { d.setBlock(Material.MAGMA_BLOCK.createBlockData()); d.setTeleportDuration(2); d.setPersistent(false);
            d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(-1, -1, -1), new org.joml.Quaternionf(), new org.joml.Vector3f(2, 2, 2), new org.joml.Quaternionf())); });
        new org.bukkit.scheduler.BukkitRunnable() { int t = 0;
            @Override public void run() {
                t++; double f = t / 80.0;
                Location l = start.clone().add(target.clone().subtract(start).toVector().multiply(f));
                rock.teleport(l); w.spawnParticle(Particle.FLAME, l, 20, 0.6, 0.6, 0.6, 0.05); w.spawnParticle(Particle.LARGE_SMOKE, l, 6, 0.5, 0.5, 0.5, 0.01);
                if (t >= 80) { rock.remove(); cancel(); impact(w, x, y, z); }
            }
        }.runTaskTimer(pl, 1, 1);
    }
    private void impact(World w, int x, int y, int z) {
        w.createExplosion(new Location(w, x + 0.5, y + 1, z + 0.5), 3.5f, true, true);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            int rad = 3;
            for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) { double d = Math.hypot(dx, dz); if (d > rad) continue;
                int by = w.getHighestBlockYAt(x + dx, z + dz);
                Block b = w.getBlockAt(x + dx, by, z + dz);
                if (d < 1.6) SvItems.place(b, "meteorit_ore"); else if (rnd.nextInt(3) == 0) b.setType(Material.MAGMA_BLOCK, false); else if (rnd.nextBoolean()) b.setType(Material.BLACKSTONE, false); }
            w.spawnParticle(Particle.EXPLOSION_EMITTER, new Location(w, x, y + 1, z), 2);
        }, 5);
    }
}
