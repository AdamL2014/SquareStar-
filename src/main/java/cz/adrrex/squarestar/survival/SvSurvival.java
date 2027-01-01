package cz.adrrex.squarestar.survival;
import cz.adrrex.squarestar.Ranks;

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
    public static final String SURV = "ss_survival", MOON = "ss_moon", VENUS = "ss_venus", STATION = "ss_station", MARKET = "ss_market";
    final SquareStar pl;
    public final Machines machines;
    final Rocket rocket;
    public SvExtras extras; public Zoo zoo;
    public SvZones zones;
    public Dino dino; public Opak opak; public Park park; public Auta auta; public Brana brana;
    public SvLife life; public Rivers rivers;
    private final Random rnd = new Random();

    public SvSurvival(SquareStar pl) {
        I = this; this.pl = pl;
        SvItems.recipes(pl);
        new SvBox(pl); plans = new Plans(pl, this); new SvBlocks(pl); new SvTiny(pl); new SvArms(pl); new Zare(pl); new Zizen(pl); new Magie(pl); telefon = new Telefon(pl); studio = new Studio(pl); mobil = new Mobil(pl); new Obdobi(pl); dilna = new Dilna(pl); gram = new Gram(pl); baterka = new Baterka(pl); new Doly(pl); new Nabytek(pl); new Kolej(pl); new Trimy(pl); dino = new Dino(pl, this); opak = new Opak(pl, this); park = new Park(pl, this); auta = new Auta(pl, this); brana = new Brana(pl, this); machines = new Machines(pl); rocket = new Rocket(pl); extras = new SvExtras(pl, this); zones = new SvZones(pl, this, extras); life = new SvLife(pl, this);
        var pm = Bukkit.getPluginManager();
        pm.registerEvents(this, pl); pm.registerEvents(machines, pl); pm.registerEvents(rocket, pl);
        for (String wn : new String[]{SURV, MOON, VENUS, STATION}) try { world(wn); } catch (Exception ex) { pl.getLogger().warning("Svet " + wn + ": " + ex); }   // načíst hned, než se kdo připojí
        Bukkit.getScheduler().runTaskTimer(pl, this::saveAll, 600, 600);
        new SvRewards(pl); new SvSleep(pl); quests = new SvQuests(pl); new SvGrave(pl); new SvLoot(pl); new SvNoLobby(pl); new SvVein(pl); new SvStaff(pl); new SvAnimals(pl); temple = new SvTemple(pl); structures = new SvStructures(pl); copper = new SvCopperBoss(pl); vehicles = new Vehicles(pl, this); new SvWeapons(pl); zoo = new Zoo(pl); new BlockFx(pl); extras.back = new SvBack(pl);
        // ve survivalu se vždy dá těžit: kdo tam zůstal v adventure (po výběru, menu…), dostane survival
        Bukkit.getScheduler().runTaskTimer(pl, () -> { World sw = Bukkit.getWorld(SURV); if (sw != null) for (Player p : sw.getPlayers())
            if (p.getGameMode() == GameMode.ADVENTURE && !life.isPicking(p)) p.setGameMode(GameMode.SURVIVAL);
            for (Player p : Bukkit.getOnlinePlayers()) if (is(p.getWorld())) stripLobby(p); }, 40, 40);   // lobby věci do survivalu nepatří   // survival se načte hned po startu (a předgeneruje)
        // kyslík na Měsíci a Venuši
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) air(p); }, 40, 40);
        // padající meteority v survivalu (každých 15–25 minut)
        Bukkit.getScheduler().runTaskTimer(pl, this::meteorTick, 20L * 60, 20L * 60);
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) if (is(p.getWorld()) && !p.isDead()) backup(p); }, 20L * 60 * 5, 20L * 60 * 5);   // průběžná záloha itemů každých 5 minut
        Bukkit.getScheduler().runTaskLater(pl, this::npc, 60);
    }
    // ---------------- vstup z lobby (NPC vedle AdrrexAI) ----------------
    private static final String NPC = "sv_npc";
    private void npc() {
        if (pl.mars == null) return;
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(NPC)) e.remove();
        Location l = new Location(pl.mars, 0.5, cz.adrrex.squarestar.Lobby.Y + 1, -16.5); l.setDirection(new org.bukkit.util.Vector(0, 0, 1));
        pl.mars.spawn(l, org.bukkit.entity.Mannequin.class, m -> { cz.adrrex.squarestar.LobbyFx.npc(m, null, null, "npc");
            cz.adrrex.squarestar.LobbyFx.suit(m, Color.fromRGB(0xc0392b), Material.IRON_PICKAXE); m.getEquipment().setHelmet(new org.bukkit.inventory.ItemStack(Material.GOLDEN_HELMET)); m.addScoreboardTag(NPC); m.addScoreboardTag("ss_model:survival"); m.setPersistent(false); });
        logo3d(new Location(pl.mars, 0.5, cz.adrrex.squarestar.Lobby.Y + 5.2, -16.5));
    }
    // ---------- 3D logo SURVIVE (Adamův model z Blockbenche): každé písmeno zvlášť, poskočí jedno po druhém ----------
    private final java.util.List<org.bukkit.entity.ItemDisplay> logo = new java.util.ArrayList<>(); private org.bukkit.scheduler.BukkitTask logoTask;
    private Location logoAt; private int logoWait, logoIdle;
    private void logo3d(Location at) {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("sv_logo")) e.remove();
        logo.clear(); logoAt = at; Location l = at.clone(); l.setDirection(new org.bukkit.util.Vector(0.5 - at.getX(), 0, 0.5 - at.getZ())); l.setPitch(0);   // čelem ke spawnu
        for (int i = 0; i < 7; i++) {   // modely písmen mají společný střed, takže stačí stejné místo
            var it = new org.bukkit.inventory.ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new org.bukkit.NamespacedKey("squarestar", "survive_" + i)); it.setItemMeta(m);
            logo.add(pl.mars.spawn(l, org.bukkit.entity.ItemDisplay.class, e -> { e.setItemStack(it); e.setPersistent(false); e.addScoreboardTag("sv_logo");
                e.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.NONE); e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); e.setTransformation(tr(0, 1)); }));
        }
        if (logoTask != null) logoTask.cancel();
        logoTask = Bukkit.getScheduler().runTaskTimer(pl, this::logoTick, 10, 5);
    }
    private static org.bukkit.util.Transformation tr(float dy, float sy) {
        return new org.bukkit.util.Transformation(new org.joml.Vector3f(0, dy, 0), new org.joml.Quaternionf(), new org.joml.Vector3f(1.9f, 1.9f * sy, 1.9f), new org.joml.Quaternionf());
    }
    /** poskočí, když se na logo někdo podívá, a jinak samo každých 10 s */
    private void logoTick() {
        if (logo.isEmpty() || !logo.get(0).isValid()) return;
        logoIdle++; if (logoWait > 0) { logoWait--; return; }
        if (logoIdle >= 40) { hop(); return; }
        for (Player p : pl.mars.getPlayers()) {
            var eye = p.getEyeLocation(); var to = logoAt.toVector().subtract(eye.toVector());
            if (to.length() > 25 || to.length() < 1 || eye.getDirection().angle(to) >= Math.toRadians(9)) continue;
            hop(); p.playSound(p, Sound.BLOCK_GRASS_PLACE, 1, 1.4f); return;
        }
    }
    private void hop() {
        logoWait = 14; logoIdle = 0;
        for (int i = 0; i < logo.size(); i++) { var d = logo.get(i); int t = i * 3;
            step(d, t, 2, 0, .88f); step(d, t + 2, 5, .8f, 1.08f); step(d, t + 8, 4, 0, 1f); step(d, t + 12, 2, 0, .9f); step(d, t + 14, 3, 0, 1f); }   // přikrčí se, vyskočí, dopadne
    }
    private void step(org.bukkit.entity.ItemDisplay d, int delay, int len, float dy, float sy) {
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!d.isValid()) return; d.setInterpolationDelay(0); d.setInterpolationDuration(len); d.setTransformation(tr(dy, sy)); }, delay + 1);
    }
    @EventHandler public void npcClick(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (e.getRightClicked().getScoreboardTags().contains(NPC)) { e.setCancelled(true); enter(e.getPlayer()); }
    }
    @EventHandler public void npcHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (e.getEntity().getScoreboardTags().contains(NPC)) { e.setCancelled(true); if (e.getDamager() instanceof Player p) enter(p); }
    }
    public static boolean is(World w) { return w != null && w.getName().startsWith("ss_") && (w.getName().equals(SURV) || w.getName().equals(MOON) || w.getName().equals(VENUS) || w.getName().equals(STATION) || w.getName().equals(MARKET) || w.getName().equals(NETHER) || w.getName().equals(DINO) || w.getName().equals(LedBoss.WORLD) || Opak.is(w)); }
    public static final String DINO = "ss_dino";
    public static final String NETHER = "ss_nether";
    /** gravitace na planetách (null = normální logika serveru) */
    public static Double gravity(World w) {
        if (w == null) return null;
        return switch (w.getName()) { case MOON -> 0.016; case STATION -> 0.02; case VENUS -> 0.07; case MARKET -> 0.08; default -> null; };
    }

    // ---------------- světy ----------------
    public World world(String name) {
        World w = Bukkit.getWorld(name); if (w != null) return w;
        if (name.equals(SURV)) resetOldSurvival();
        WorldCreator c = new WorldCreator(name);
        switch (name) {
            case MOON -> c.environment(World.Environment.NORMAL).generator(new Gen.Moon());   // ne END – tam by se spustil boj s drakem
            case VENUS -> c.environment(World.Environment.NETHER).generator(new Gen.Venus());
            case STATION, MARKET -> c.environment(World.Environment.NORMAL).generator(new Gen.Void());
            case DINO -> c.environment(World.Environment.NORMAL).generator(new Gen.Dino());
            case Opak.OBROV, Opak.MRNOV -> c.environment(World.Environment.NORMAL).generator(new OpakGen(name.equals(Opak.OBROV))).generateStructures(false);
            case LedBoss.WORLD -> c.environment(World.Environment.NORMAL).generator(new LedGen()).generateStructures(false);
            case NETHER -> c.environment(World.Environment.NETHER);
            default -> { c.environment(World.Environment.NORMAL);  }   // amplified = opravdové vysoké hory, hluboká údolí a řeky v nich
        }
        w = c.createWorld();
        if (w == null) return null;
        w.setKeepSpawnInMemory(false);
        if (name.equals(SURV)) {
            w.getPopulators().add(new Gen.OrePop("titan_ore", 0.006, -50, 40));
            w.getPopulators().add(new SvExtras.Dungeon());
            w.getPopulators().add(new Gen.RockPop());   // skalnaté hory (před prameny, ať řeky tečou už přes skálu)
            w.getPopulators().add(new Gen.SpringPop(rivers = new Rivers(pl, this)));
            zones.apply(w);
            w.setDifficulty(Difficulty.NORMAL);
            w.setSpawnLocation(0, w.getHighestBlockYAt(0, 0) + 1, 0);
            final World pw = w; Bukkit.getScheduler().runTaskLater(pl, () -> pregen(pw), 100);
        } else if (name.equals(DINO)) { w.setDifficulty(Difficulty.NORMAL); w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setGameRule(GameRule.MOB_GRIEFING, false); w.setGameRule(GameRule.KEEP_INVENTORY, true); w.setGameRule(GameRule.DO_WEATHER_CYCLE, false); w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setTime(2500); w.setSpawnLocation(0, 90, 0);
        } else if (Opak.is(w)) { Opak.setup(w);
        } else if (name.equals(LedBoss.WORLD)) { LedBoss.setup(w);
        } else if (name.equals(NETHER)) { w.setDifficulty(Difficulty.NORMAL);
        } else if (name.equals(MARKET)) {
            w.setDifficulty(Difficulty.PEACEFUL); w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            w.setGameRule(GameRule.DO_MOB_SPAWNING, false); w.setTime(6000); w.setStorm(false);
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
    /** předgenerování: okolí spawnu + místa, kam vede výběr biomu (jednou pro každý nový svět) */
    private void pregen(World w) {
        java.io.File done = new java.io.File(pl.getDataFolder(), "survival_v5.pregen");
        if (done.exists()) return;
        java.util.LinkedHashSet<Long> todo = new java.util.LinkedHashSet<>();
        int R = 20;   // 20 chunků kolem spawnu (= 640 × 640 bloků)
        for (int r = 0; r <= R; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.max(Math.abs(x), Math.abs(z)) == r) todo.add(((long) x << 32) | (z & 0xffffffffL));
        for (int[] b : life.prepareBases(w)) for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) todo.add(((long) (b[0] + x) << 32) | ((b[1] + z) & 0xffffffffL));
        var it = todo.iterator(); int total = todo.size(); int[] n = {0, 0};
        pl.getLogger().info("Survival: předgeneruji " + total + " chunků…");
        Bukkit.getScheduler().runTaskTimer(pl, t -> {
            if (!pl.isEnabled()) { t.cancel(); return; }
            if (Bukkit.getServer().getTPS()[0] < 19 || Bukkit.getServer().getAverageTickTime() > 35) return;   // když server laguje, chvíli počkat
            while (n[1] < 1 && it.hasNext()) { long k = it.next(); n[1]++;
                w.getChunkAtAsync((int) (k >> 32), (int) k, true).whenComplete((c, ex) -> { n[1]--; n[0]++; if (n[0] % 500 == 0) pl.getLogger().info("Survival: " + n[0] + "/" + total + " chunků"); }); }
            if (!it.hasNext() && n[1] == 0) { t.cancel(); try { done.createNewFile(); } catch (Exception ignored) { } pl.getLogger().info("Survival: předgenerování hotové (" + total + " chunků)."); }
        }, 20, 2);
    }
    /** jednorázově: starý marsovský survival se přejmenuje (nemaže), vznikne nový normální svět */
    private void resetOldSurvival() {
        java.io.File marker = new java.io.File(pl.getDataFolder(), "survival_v5.done");
        if (marker.exists()) return;
        java.io.File dir = new java.io.File(Bukkit.getWorldContainer(), SURV);
        if (dir.exists()) {
            java.io.File to = new java.io.File(Bukkit.getWorldContainer(), SURV + "_old_" + new java.text.SimpleDateFormat("yyyyMMdd").format(new java.util.Date()));
            int i = 1; while (to.exists()) to = new java.io.File(Bukkit.getWorldContainer(), SURV + "_old_" + (i++));
            if (dir.renameTo(to)) pl.getLogger().info("Starý survival přesunut do " + to.getName());
            else { pl.getLogger().warning("Starý survival se nepodařilo přejmenovat – nový svět nevznikne čistý."); return; }
        }
        machines.all.keySet().removeIf(k -> k.startsWith(SURV));
        new java.io.File(pl.getDataFolder(), "rivers.txt").delete();
        if (life != null) life.resetAll();   // rezidence patří ke starému světu
        try { pl.getDataFolder().mkdirs(); marker.createNewFile(); } catch (Exception ignored) { }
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
        w.getBlockAt(-10, y + 1, 0).setType(Material.CHEST, false); { var bf = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); bf.setPart(org.bukkit.block.data.type.Bed.Part.FOOT); bf.setFacing(org.bukkit.block.BlockFace.SOUTH);
          var bh = (org.bukkit.block.data.type.Bed) Material.RED_BED.createBlockData(); bh.setPart(org.bukkit.block.data.type.Bed.Part.HEAD); bh.setFacing(org.bukkit.block.BlockFace.SOUTH);
          w.getBlockAt(0, y + 1, 10).setBlockData(bf, false); w.getBlockAt(0, y + 1, 11).setBlockData(bh, false); }
        w.getBlockAt(0, y + 1, -10).setType(Material.ENCHANTING_TABLE, false);
    }

    // ---------------- vstup a odchod ----------------
    /** Odemkne všechny naše recepty v receptové knížce (zelená knížka v craftingu). */
    private void unlockRecipes(Player p) {
        var keys = new java.util.ArrayList<org.bukkit.NamespacedKey>();
        var it = Bukkit.recipeIterator();
        while (it.hasNext()) if (it.next() instanceof org.bukkit.Keyed k && k.getKey().getNamespace().equalsIgnoreCase(pl.getName()) && k.getKey().getKey().startsWith("sv_")) keys.add(k.getKey());
        p.discoverRecipes(keys);
    }
    public void enter(Player p) {
        unlockRecipes(p);
        if (is(p.getWorld())) { U.msg(p, "&7Už jsi v survivalu."); return; }
        World w = world(SURV); if (w == null) { U.msg(p, "&cSurvival se nepodařilo načíst."); return; }
        if (!Ranks.bedrock(p) || life.plotOf(p.getUniqueId()) == null) { life.openMap(p); return; }   // bílá místnost s 3D menu survivalu (Bedrock s rezidencí jde rovnou)
        enterDirect(p);
    }
    /** do survivalu tam, kde hráč naposledy byl (jinak domů) */
    public void enterDirect(Player p) {
        World w = world(SURV); if (w == null) { U.msg(p, "&cSurvival se nepodařilo načíst."); return; }
        Location to = null;
        String s = p.getPersistentDataContainer().get(U.key("sv_loc"), PersistentDataType.STRING);
        if (s != null) { try { String[] a = s.split(","); World lw = world(a[0]); if (lw != null) to = new Location(lw, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5])); } catch (Exception ignored) { } }
        if (to == null) to = life.home(p);
        if (to == null) { life.openMap(p); return; }
        // chunk se načte dřív, než hráče přeneseme (jinak propadl do země), + krátké pomalé padání
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 80, 0, false, false, false));
        Location dest = to;
        dest.getWorld().getChunkAtAsync(dest).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> p.teleportAsync(safe(dest).add(0, 0.2, 0))));
    }
    /** bezpečné místo: když pod cílem není pevná zem (void, vzduch), postavíme hráče na nejvyšší blok */
    static Location safe(Location l) {
        World w = l.getWorld(); int y = l.getBlockY();
        boolean ground = false;
        if (y > w.getMinHeight() + 1) for (int k = 1; k <= 6 && !ground; k++) ground = w.getBlockAt(l.getBlockX(), y - k, l.getBlockZ()).isSolid();
        if (ground && w.getBlockAt(l).isPassable() && w.getBlockAt(l.clone().add(0, 1, 0)).isPassable()) return l.clone();
        Location s = l.clone(); s.setY(w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ(), org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1);
        if (s.getY() <= w.getMinHeight() + 1) s = w.getSpawnLocation().clone();
        return s;
    }
    /** propadl pod svět v survivalu: zachránit (domů / na spawn), bez zranění */
    @EventHandler public void voidRescue(org.bukkit.event.player.PlayerMoveEvent e) {
        Player p = e.getPlayer(); if (!is(p.getWorld()) || e.getTo().getY() > p.getWorld().getMinHeight() - 8) return;
        Location h = life.home(p); if (h == null || h.getWorld() != p.getWorld()) h = p.getWorld().getSpawnLocation();
        p.setFallDistance(0); p.setVelocity(new org.bukkit.util.Vector());
        p.teleport(safe(h)); U.bar(p, "&e⚠ Propadl jsi pod svět – vrátil jsem tě zpátky.");
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void world(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer(); boolean from = is(e.getFrom()), to = is(p.getWorld());
        if (!from && to) { if (e.getFrom() == pl.mars) pl.lobby.saveInv(p); load(p); }   // lobby věci (klíče, výhry z beden) se uloží, ať nezmizí
        else if (from && !to) { boolean saved = p.getPersistentDataContainer().has(U.key("sv_quitsaved")) && justJoined.contains(p.getUniqueId()); p.getPersistentDataContainer().remove(U.key("sv_quitsaved")); if (!saved) store(p, e.getFrom()); }
    }
    /** lobby věci (menu, kosmetika – čepice na hlavě, klíče od beden) ve survivalu nemají co dělat; klíče se uschovají a vrátí se v lobby */
    void stripLobby(Player p) {
        var pdc = p.getPersistentDataContainer();
        var keepKeys = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < p.getInventory().getSize(); i++) { var it = p.getInventory().getItem(i); if (it == null) continue;
            if (SvNoLobby.lobbyItem(it)) p.getInventory().setItem(i, null);
            else if (U.tagOf(it, "ss_key") != null) { keepKeys.add(it); p.getInventory().setItem(i, null); }
            else if (it.getType() == Material.TRIPWIRE_HOOK && it.hasItemMeta() && it.getItemMeta().hasDisplayName() && net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(it.getItemMeta().displayName()).contains("klíč")) { keepKeys.add(it); p.getInventory().setItem(i, null); } }
        if (!keepKeys.isEmpty()) { byte[] old = pdc.get(U.key("sv_keys"), PersistentDataType.BYTE_ARRAY); var all = new java.util.ArrayList<ItemStack>(keepKeys);
            try { if (old != null) all.addAll(java.util.Arrays.asList(ItemStack.deserializeItemsFromBytes(old))); } catch (Exception ignored) { }
            pdc.set(U.key("sv_keys"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(all)); }
        if (SvNoLobby.lobbyItem(p.getItemOnCursor())) p.setItemOnCursor(null);
        SvNoLobby.clean(p.getEnderChest());
    }
    private void load(Player p) {
        if (System.getProperty("ssdebug") != null) { byte[] dbg = p.getPersistentDataContainer().get(U.key("sv_inv"), PersistentDataType.BYTE_ARRAY); String c = "null"; try { if (dbg != null) c = java.util.Arrays.stream(ItemStack.deserializeItemsFromBytes(dbg)).filter(java.util.Objects::nonNull).map(i -> i.getType() + "x" + i.getAmount()).toList().toString(); } catch (Exception ex) { c = ex.toString(); } pl.getLogger().info("SVDBG load " + p.getName() + " sv_inv=" + c); }
        var pdc = p.getPersistentDataContainer();
        p.getInventory().clear(); p.getEnderChest().clear(); p.setItemOnCursor(null);
        byte[] inv = pdc.get(U.key("sv_inv"), PersistentDataType.BYTE_ARRAY);
        byte[] ec = pdc.get(U.key("sv_ec"), PersistentDataType.BYTE_ARRAY);
        try { if (inv != null) p.getInventory().setContents(ItemStack.deserializeItemsFromBytes(inv)); if (ec != null) p.getEnderChest().setContents(ItemStack.deserializeItemsFromBytes(ec)); } catch (Exception ignored) { }
        // úklid: lobby věci (menu, klíče od beden) v survivalu nemají co dělat; klíče se jen uschovají a vrátí se v lobby
        stripLobby(p);
        p.setGameMode(GameMode.SURVIVAL); if (life == null || !life.isPicking(p)) { p.setAllowFlight(false); p.setFlying(false); }
        p.setHealth(Math.max(1, Math.min(20, pdc.getOrDefault(U.key("sv_hp"), PersistentDataType.DOUBLE, 20.0))));
        p.setFoodLevel(pdc.getOrDefault(U.key("sv_food"), PersistentDataType.INTEGER, 20));
        p.setLevel(pdc.getOrDefault(U.key("sv_lvl"), PersistentDataType.INTEGER, 0)); p.setExp(pdc.getOrDefault(U.key("sv_exp"), PersistentDataType.FLOAT, 0f));
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType());
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (is(p.getWorld())) extras.kit(p); }, 5);
        if (inv == null) {   // první vstup: startovní balíček a vysvětlení
            p.getInventory().addItem(new ItemStack(Material.STONE_PICKAXE), new ItemStack(Material.BREAD, 8), new ItemStack(Material.TORCH, 16));
            U.title(p, "&a&l🌍 SURVIVAL", cz.adrrex.squarestar.Lang.en(p) ? "&7Build, mine, explore" : "&7Stavěj, těž, objevuj");
            U.msg(p, cz.adrrex.squarestar.Lang.en(p) ? "&a&lWelcome to survival! &7Your residence is protected." : "&a&lVítej v survivalu! &7Tvoje rezidence je chráněná.");
            U.msg(p, cz.adrrex.squarestar.Lang.en(p) ? "&7Menu: &e/rez &7| teleport to a friend: &e/tpsurvive <player> &7| back: &e/lobby" : "&7Menu: &e/rez &7| teleport ke kamarádovi: &e/tpsurvive <hráč> &7| zpět: &e/lobby");
        }
    }
    /** odpojil se v survivalu: uložit hned (lobby po připojení inventář přepíše dřív, než změní svět) */
    @EventHandler(priority = EventPriority.LOWEST) public void quitSave(org.bukkit.event.player.PlayerQuitEvent e) {
        Player p = e.getPlayer(); if (System.getProperty("ssdebug") != null) pl.getLogger().info("SVDBG quit " + p.getName() + " in " + p.getWorld().getName());
        if (!is(p.getWorld())) return;
        LedBoss.quit(p); HradVyber.quit(p); store(p, p.getWorld(), true); p.getPersistentDataContainer().set(U.key("sv_quitsaved"), PersistentDataType.BYTE, (byte) 1);
    }
    @EventHandler(priority = EventPriority.LOWEST) public void joinSurv(org.bukkit.event.player.PlayerJoinEvent e) {
        // chvíli po připojení: když ho lobby přesune ze survivalu, platí inventář uložený při odpojení
        Player p = e.getPlayer(); java.util.UUID u = p.getUniqueId(); justJoined.add(u);
        // připojil se ve survivalu (restart serveru, pád): inventář je survivalový -> uložit dřív, než ho lobby přepíše
        if (is(p.getWorld())) { if (p.getPersistentDataContainer().has(U.key("sv_inv"))) load(p); else store(p, p.getWorld(), true); p.getPersistentDataContainer().set(U.key("sv_quitsaved"), PersistentDataType.BYTE, (byte) 1); }
        Bukkit.getScheduler().runTaskLater(pl, () -> { justJoined.remove(u); if (p.isOnline()) p.getPersistentDataContainer().remove(U.key("sv_quitsaved")); }, 200);
    }
    /** vypnutí serveru + průběžně každou minutu: uložit všem ve survivalu */
    @EventHandler(priority = EventPriority.MONITOR) public void dbgTp(org.bukkit.event.player.PlayerTeleportEvent e) {
        if (System.getProperty("ssdebug") != null && is(e.getFrom().getWorld()) && !is(e.getTo().getWorld())) pl.getLogger().log(java.util.logging.Level.INFO, "SVDBG out " + e.getPlayer().getName() + " cause=" + e.getCause() + " to=" + e.getTo(), new Exception());
    }
    /** zálohy survival inventáře na disk (posledních 12, jen když v inventáři něco je) – /ss obnovit <hráč> [číslo] */
    private void backup(Player p) {
        try { var items = java.util.Arrays.stream(p.getInventory().getContents()).filter(i -> i != null && !i.getType().isAir()).count();
            if (items == 0) { pl.getLogger().info("Survival inventar " + p.getName() + ": prazdny (zaloha se nedela)"); return; }
            java.io.File dir = new java.io.File(pl.getDataFolder(), "inv-backup/" + p.getUniqueId()); dir.mkdirs();
            java.io.File[] old = dir.listFiles(); byte[] now = ItemStack.serializeItemsAsBytes(p.getInventory().getContents());
            if (old != null && old.length > 0) { java.util.Arrays.sort(old); if (java.util.Arrays.equals(java.nio.file.Files.readAllBytes(old[old.length - 1].toPath()), now)) return; }
            java.nio.file.Files.write(new java.io.File(dir, System.currentTimeMillis() + ".bin").toPath(), now);
            // zůstává posledních 20 záloh + jedna z každé hodiny za poslední 3 dny (ať dobrou zálohu nepřepíšou novější)
            old = dir.listFiles(); java.util.Arrays.sort(old); long hour = -1, nowMs = System.currentTimeMillis();
            for (int i = 0; i < old.length - 20; i++) { long ts = Long.parseLong(old[i].getName().replace(".bin", "")), h = ts / 3_600_000L;
                if (nowMs - ts > 3L * 24 * 3_600_000L || h == hour) old[i].delete(); else hour = h; }
        } catch (Exception ex) { pl.getLogger().warning("Zaloha inventare " + p.getName() + ": " + ex); }
    }
    /** vrátí zálohu: n = 1 nejnovější, 2 předchozí… ; vrací text pro admina */
    public String restore(Player target, int n) {
        java.io.File dir = new java.io.File(pl.getDataFolder(), "inv-backup/" + target.getUniqueId()); java.io.File[] f = dir.listFiles();
        if (f == null || f.length == 0) return "&cŽádná záloha pro " + target.getName() + ".";
        java.util.Arrays.sort(f);
        if (n == 0) { StringBuilder b = new StringBuilder("&eZálohy " + target.getName() + ":"); for (int i = f.length - 1, c = 1; i >= 0; i--, c++) b.append("\n&7").append(c).append(") &f").append(new java.text.SimpleDateFormat("d.M. HH:mm:ss").format(new java.util.Date(Long.parseLong(f[i].getName().replace(".bin", ""))))); return b.toString(); } if (n < 1 || n > f.length) return "&cZáloh je " + f.length + " (1 = nejnovější).";
        try { var items = ItemStack.deserializeItemsFromBytes(java.nio.file.Files.readAllBytes(f[f.length - n].toPath()));
            int c = 0; for (var it : items) if (it != null && !it.getType().isAir()) { c++; target.getInventory().addItem(it).values().forEach(l -> target.getWorld().dropItemNaturally(target.getLocation(), l)); }
            return "&aVráceno " + c + " stacků hráči " + target.getName() + " (záloha z " + new java.text.SimpleDateFormat("d.M. HH:mm").format(new java.util.Date(Long.parseLong(f[f.length - n].getName().replace(".bin", "")))) + ").";
        } catch (Exception ex) { return "&cChyba: " + ex.getMessage(); }
    }
    public SvQuests quests; public SvTemple temple; public SvStructures structures; public Vehicles vehicles; public SvCopperBoss copper;
    public Plans plans; public Mobil mobil; public Telefon telefon; public Studio studio; public Dilna dilna; public Gram gram; public Baterka baterka;
    /** smrt ve survivalu: záloha ještě před vypadnutím věcí (ať jdou vrátit přes /ss obnovit) */
    @EventHandler(priority = EventPriority.LOWEST) public void deathBackup(org.bukkit.event.entity.PlayerDeathEvent e) {
        Player p = e.getEntity(); if (!is(p.getWorld())) return;
        SvExtras.flushPack(p); backup(p); pl.getLogger().info("Survival: " + p.getName() + " zemrel na " + p.getLocation().getBlockX() + " " + p.getLocation().getBlockY() + " " + p.getLocation().getBlockZ() + " (zaloha ulozena)");
    }
    public void saveAll() { for (Player p : Bukkit.getOnlinePlayers()) if (is(p.getWorld())) try { store(p, p.getWorld(), true); p.saveData(); } catch (Exception ex) { pl.getLogger().warning("Survival inventar " + p.getName() + ": " + ex); } }
    private final java.util.Set<java.util.UUID> justJoined = new java.util.HashSet<>();
    private void store(Player p, World from) { store(p, from, false); }
    /** snapshotOnly = jen uložit, nic nemazat */
    private void store(Player p, World from, boolean snapshotOnly) {
        if (!snapshotOnly) HradVyber.end(p, false);
        SvExtras.flushPack(p);
        if (System.getProperty("ssdebug") != null) pl.getLogger().log(java.util.logging.Level.INFO, "SVDBG store " + p.getName() + " from " + from.getName() + " items=" + java.util.Arrays.stream(p.getInventory().getContents()).filter(java.util.Objects::nonNull).map(i -> i.getType() + "x" + i.getAmount()).toList());
        var pdc = p.getPersistentDataContainer();
        pdc.set(U.key("sv_inv"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(p.getInventory().getContents()));
        backup(p);
        pdc.set(U.key("sv_ec"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(p.getEnderChest().getContents()));
        pdc.set(U.key("sv_hp"), PersistentDataType.DOUBLE, p.getHealth()); pdc.set(U.key("sv_food"), PersistentDataType.INTEGER, p.getFoodLevel());
        pdc.set(U.key("sv_lvl"), PersistentDataType.INTEGER, p.getLevel()); pdc.set(U.key("sv_exp"), PersistentDataType.FLOAT, p.getExp());
        Location l = p.getLocation();
        // poslední místo v survivalu (pozice před odchodem – bereme ze světa, odkud odešel)
        Location last = snapshotOnly ? p.getLocation() : lastPos.getOrDefault(p.getUniqueId(), from.getSpawnLocation());
        pdc.set(U.key("sv_loc"), PersistentDataType.STRING, last.getWorld().getName() + "," + last.getX() + "," + last.getY() + "," + last.getZ() + "," + last.getYaw() + "," + last.getPitch());
        if (snapshotOnly) return;   // jen záloha (průběžně, odpojení, restart) – hráč zůstává ve survivalu, nic se mu nebere
        p.getInventory().clear(); p.getEnderChest().clear(); p.setItemOnCursor(null);
        SvExtras.resetScale(p);
        p.setGameMode(GameMode.ADVENTURE); p.setHealth(20); p.setFoodLevel(20); p.setLevel(0); p.setExp(0);
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType());
        if (l.getWorld() == pl.mars) Bukkit.getScheduler().runTask(pl, () -> { pl.lobby.restoreInv(p); pl.lobby.giveItems(p);
            byte[] kb = p.getPersistentDataContainer().get(U.key("sv_keys"), PersistentDataType.BYTE_ARRAY);
            if (kb != null) { p.getPersistentDataContainer().remove(U.key("sv_keys")); try { for (var k : ItemStack.deserializeItemsFromBytes(kb)) p.getInventory().addItem(k).values().forEach(r -> p.getWorld().dropItem(p.getLocation(), r)); } catch (Exception ignored) { } } });
    }
    private final java.util.Map<java.util.UUID, Location> lastPos = new java.util.HashMap<>();
    @EventHandler public void move(org.bukkit.event.player.PlayerMoveEvent e) { if (is(e.getTo().getWorld()) && e.hasChangedBlock()) lastPos.put(e.getPlayer().getUniqueId(), e.getTo().clone()); }
    @EventHandler(priority = EventPriority.HIGHEST) public void respawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (System.getProperty("ssdebug") != null) pl.getLogger().info("SVDBG respawn? " + p.getName() + " world=" + p.getWorld().getName());
        if (!is(p.getWorld())) return;
        Location boss = BossHudba.respawn(p); if (boss != null) { e.setRespawnLocation(boss); return; }   // padl v boji s bossem: zpátky k němu i s věcmi
        Location bed = p.getRespawnLocation();
        Location to = bed != null && is(bed.getWorld()) ? bed : life.home(p) != null ? life.home(p) : world(SURV).getSpawnLocation();
        e.setRespawnLocation(bed != null && is(bed.getWorld()) ? to : safe(to));   // nikdy ne do zdi ani do vzduchu nad voidem
        if (System.getProperty("ssdebug") != null) pl.getLogger().info("SVDBG respawn " + p.getName() + " spawn=" + to + " -> " + e.getRespawnLocation() + " block=" + e.getRespawnLocation().getBlock().getType());
    }

    // ---------------- Nether ----------------

    public boolean netherOpen() { return pl.getConfig().getBoolean("survival.nether-open", false); }
    public void nether(boolean open) {
        pl.getConfig().set("survival.nether-open", open); pl.saveConfig();
        World n = Bukkit.getWorld(NETHER); if (!open && n != null) for (Player p : n.getPlayers()) { Location h = life.home(p); p.teleport(safe(h != null ? h : world(SURV).getSpawnLocation())); U.msg(p, "&eNether se zavřel, vrátil jsem tě do survivalu."); }
    }
    /** portál nikdy nesmí hráče poslat do obyčejných světů serveru: ty do survivalu nepatří a inventář by tam byl prázdný */
    @EventHandler(priority = EventPriority.HIGHEST) public void portal(org.bukkit.event.player.PlayerPortalEvent e) {
        Player p = e.getPlayer(); String w = e.getFrom().getWorld().getName(); boolean fire = e.getCause() == org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.NETHER_PORTAL;
        if (!fire || !netherOpen() || !(w.equals(SURV) || w.equals(NETHER))) { e.setCancelled(true); if (is(e.getFrom().getWorld())) closed(p, fire); return; }
        boolean down = w.equals(SURV); World to = world(down ? NETHER : SURV); if (to == null) { e.setCancelled(true); return; }
        Location f = e.getFrom(); double k = down ? .125 : 8;
        e.setTo(new Location(to, f.getX() * k, Math.max(to.getMinHeight() + 8, Math.min(down ? 118 : 300, f.getY())), f.getZ() * k, f.getYaw(), f.getPitch())); e.setSearchRadius(down ? 16 : 128); e.setCreationRadius(16); e.setCanCreatePortal(true);
    }
    private final java.util.Map<java.util.UUID, Long> told = new java.util.HashMap<>();
    private void closed(Player p, boolean nether) {
        long now = System.currentTimeMillis(); if (now - told.getOrDefault(p.getUniqueId(), 0L) < 4000) return; told.put(p.getUniqueId(), now); boolean en = cz.adrrex.squarestar.Lang.en(p);
        U.title(p, nether ? (en ? "&c&l🔥 NETHER IS CLOSED" : "&c&l🔥 NETHER JE ZAVŘENÝ") : (en ? "&5&l🌌 THE END IS CLOSED" : "&5&l🌌 END JE ZAVŘENÝ"), en ? "&7It opens soon – stay tuned!" : "&7Otevře se brzy – sleduj novinky!"); p.playSound(p, Sound.BLOCK_IRON_DOOR_CLOSE, 1, .6f);
    }
    /** věci, mobové a vozidla portálem neprojdou (jinak by zmizely v jiném světě) */
    @EventHandler(priority = EventPriority.HIGHEST) public void portal(org.bukkit.event.entity.EntityPortalEvent e) { e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void light(org.bukkit.event.world.PortalCreateEvent e) {
        if (e.getReason() != org.bukkit.event.world.PortalCreateEvent.CreateReason.FIRE || !is(e.getWorld()) || netherOpen()) return;
        e.setCancelled(true); if (e.getEntity() instanceof Player p) closed(p, true);
    }

    // ---------------- kyslík ----------------
    private void air(Player p) {
        String w = p.getWorld().getName();
        if (!(w.equals(MOON) || w.equals(VENUS)) || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        ItemStack h = p.getInventory().getHelmet();
        var EQ = io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE;
        if (SvItems.is(h, "oxygen_helmet") && h.hasData(EQ) && h.getData(EQ).assetId() != null) { h.setData(EQ, SvItems.item("oxygen_helmet", 1).getData(EQ)); p.getInventory().setHelmet(h); }   // starší helmy: 3D model i na hlavě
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
