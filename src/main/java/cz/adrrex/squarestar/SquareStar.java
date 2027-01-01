package cz.adrrex.squarestar;

import cz.adrrex.squarestar.game.GameManager;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

public final class SquareStar extends JavaPlugin {
    public HoloMenu holoMenu;
    public static SquareStar I;
    public World mars, arenas;
    public U.BlockQueue queue;
    public GameManager games;
    public SpaceItems items;
    public Crates crates;
    public Intro intro;
    public Ufo ufo;
    public Arcade arcade;
    public Skins skins;
    public WebChat webChat;
    public Tunnel tunnel;
    public Mod mod;
    public Levels levels;
    public RedstoneWeek redstone;
    public Motd motd;
    public Pack pack;
    public Lobby lobby;
    public cz.adrrex.squarestar.survival.SvSurvival survival;
    public Ranks ranks;
    public LobbyFx fx;
    public Cinema cinema;
    public LabProps labProps;
    public IntroFilm film;
    public Cosmetics cosmetics;
    public Stats stats;
    public Friends friends;
    public News news;
    public Fly fly;
    public Updater updater;
    public EventManager events;
    public Beggar beggar;
    public NpcModels npcModels;
    public Ai ai;
    public Meteors meteors;
    public Coins coins;
    public Rpg rpg;
    public Discord discord;
    public Progress progress;
    public Party party;
    public Emotes emotes;
    public Web web; public Voice voice;
    public Christmas xmas;

    /** před načtením světů: datapack s tlačítkem SquareStar v menu pauzy (ESC) – soubory z pluginu se zkopírují do world/datapacks */
    @Override public void onLoad() {
        try {
            java.util.Properties pr = new java.util.Properties();
            try (var in = new java.io.FileInputStream(new java.io.File(getServer().getWorldContainer(), "server.properties"))) { pr.load(in); } catch (Exception ignored) { }
            java.io.File dp = new java.io.File(new java.io.File(getServer().getWorldContainer(), pr.getProperty("level-name", "world")), "datapacks/squarestar_menu");
            for (String f : new String[]{"pack.mcmeta", "data/minecraft/tags/dialog/pause_screen_additions.json", "data/squarestar/dialog/pause.json",
                    "data/minecraft/tags/item/trim_materials.json", "data/squarestar/trim_pattern/meteorit.json", "data/squarestar/trim_pattern/dino.json", "data/squarestar/trim_pattern/mars.json", "data/squarestar/trim_pattern/koruna.json", "data/squarestar/trim_material/meteorit.json", "data/squarestar/trim_material/titan.json", "data/squarestar/trim_material/uran.json", "data/squarestar/trim_material/jantar.json", "data/squarestar/trim_material/mosaz.json",
                    "data/minecraft/worldgen/structure_set/villages.json", "data/minecraft/worldgen/structure_set/desert_pyramids.json", "data/minecraft/worldgen/structure_set/igloos.json",
                    "data/minecraft/worldgen/structure_set/jungle_temples.json", "data/minecraft/worldgen/structure_set/swamp_huts.json", "data/minecraft/worldgen/structure_set/shipwrecks.json",
                    "data/minecraft/worldgen/structure_set/trail_ruins.json", "data/minecraft/worldgen/structure_set/trial_chambers.json"}) {
                try (var in = getResource("datapack/" + f)) { if (in == null) continue; java.io.File out = new java.io.File(dp, f); out.getParentFile().mkdirs();
                    java.nio.file.Files.copy(in, out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); } }
        } catch (Exception e) { getLogger().warning("Datapack menu pauzy: " + e.getMessage()); }
    }

    @Override public void onEnable() {
        I = this;
        cleanupUhcWorlds();
        saveDefaultConfig();
        I18n.enable(this);
        Gui.enabled = getConfig().getBoolean("gui.custom", true);
        queue = new U.BlockQueue(getConfig().getInt("blocks-per-tick", 6000));
        queue.runTaskTimer(this, 1, 1);
        mars = makeWorld("ss_mars", 18000);
        // herní svět se při každém startu smaže = vždy čisté mapy (žádné zbytky staveb)
        if (Bukkit.getWorld("ss_arenas") == null) U.deleteDir(new java.io.File(Bukkit.getWorldContainer(), "ss_arenas"));
        arenas = makeWorld("ss_arenas", 18000);
        items = new SpaceItems(this);
        crates = new Crates(this);
        games = new GameManager(this);
        if (System.getProperty("ssdump") != null) Bukkit.getScheduler().runTaskLater(this, () -> cz.adrrex.squarestar.game.MapDump.run(this, games, System.getProperty("ssdump")), 100);
        labProps = new LabProps(this);
        film = new IntroFilm(this);
        lobby = new Lobby(this);
        new Ambient(this);
        new AntiCheat(this);
        // lokátor hráčů (waypointy) vypnout: klient 1.21.11 na jejich paketech padá (NullPointerException ve waypoint)
        java.util.function.Consumer<org.bukkit.World> noLocator = w -> { try { w.setGameRule(org.bukkit.GameRule.LOCATOR_BAR, false); } catch (Throwable ignored) { } };
        Bukkit.getScheduler().runTask(this, () -> Bukkit.getWorlds().forEach(noLocator));
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler public void load(org.bukkit.event.world.WorldLoadEvent e) { noLocator.accept(e.getWorld()); } }, this);
        new InvSee(this);
        ranks = new Ranks(this);
        redstone = new RedstoneWeek(this);
        skins = new Skins(this); Bukkit.getPluginManager().registerEvents(skins, this);
        cinema = new Cinema(this);
        new Graphics(this);
        fx = new LobbyFx(this); marsFx = new MarsFx(this);
        npcModels = new NpcModels(this);
        cosmetics = new Cosmetics(this);
        new Footprints(this);
        var pm = getServer().getPluginManager();
        pm.registerEvents(items, this);
        pm.registerEvents(crates, this);
        pm.registerEvents(games, this);
        pm.registerEvents(lobby, this);
        pm.registerEvents(ranks, this);
        pm.registerEvents(fx, this);
        pm.registerEvents(cosmetics, this);
        levels = new Levels(this);
        pm.registerEvents(redstone, this);
        intro = new Intro(this);
        pm.registerEvents(intro, this);
        pm.registerEvents(new Gui(), this);
        pm.registerEvents(new IpLimit(this), this);
        pack = new Pack(this);
        pm.registerEvents(pack, this);
        motd = new Motd(this);
        pm.registerEvents(motd, this);
        stats = new Stats(this);
        coins = new Coins(this); pm.registerEvents(coins, this);
        xmas = new Christmas(this); pm.registerEvents(xmas, this);
        bind("mince", coins, null);
        bind("advent", xmas, null);
        friends = new Friends(this); pm.registerEvents(friends, this);
        news = new News(this); pm.registerEvents(news, this);
        fly = new Fly(this);
        events = new EventManager(this); pm.registerEvents(events, this);
        beggar = new Beggar(this); pm.registerEvents(beggar, this);
        progress = new Progress(this); pm.registerEvents(progress, this); bind("profil", progress, null); bind("odmena", progress, null); bind("ukoly", progress, null); bind("uspechy", progress, null);
        pm.registerEvents(new ChatFree(), this); ChatFree.start(this);
        party = new Party(this); pm.registerEvents(party, this); bind("parta", party, party); bind("pc", party, null);
        pm.registerEvents(new LobbyBoard(this), this);
        mod = new Mod(this); pm.registerEvents(mod, this); for (String n : Mod.CMDS) bind(n, mod, mod);
        webChat = new WebChat(this); Bukkit.getPluginManager().registerEvents(webChat, this);
        voice = new Voice(this);
        nabor = new Nabor(this);   // před webem, ten si od něj bere adresu /api/nabor
        web = new Web(this);
        tunnel = new Tunnel(this); tunnel.start();
        new Announcer(this);
        getServer().getPluginManager().registerEvents(new Country(this), this);
        getServer().getPluginManager().registerEvents(new Pat(this), this);
        new Hud(this);   // lišta nad sloty: coiny, level, online
        rpg = new Rpg(this); getServer().getPluginManager().registerEvents(rpg, this);
        discord = new Discord(this);
        survival = new cz.adrrex.squarestar.survival.SvSurvival(this);
        flip = new Flip(this);
        bind("survival", (snd, cmd, lbl, args) -> {
            if (!(snd instanceof Player p)) return true;
            if (args.length > 0 && args[0].toLowerCase().startsWith("rec")) {
                for (String l : new String[]{"&e&l☀ Recepty survivalu &7(ponk):",
                        "&e☀ Solární panel &7= 3 sklo, 2 meteoritové pláty, denní senzor, 3 železo",
                        "&6⚙ Motor &7= 6 železo, titanový ingot, pec, redstone",
                        "&7⚒ Drtič &7= 5 železo, píst, 2 meteoritové pláty, kameník",
                        "&b🔩 Montážní linka &7= 5 titan, ponk, 2 redstone bloky, meteoritový plát",
                        "&a🔋 Baterie &7= 4 titan, 2 redstone bloky, měděný blok",
                        "&c🚀 Raketová rampa &7= 4 titan, 2 žlutý beton",
                        "&f⚙ Hřídel &7= 2 měď, 1 železo pod sebe &8(8 kusů, vede pohon mezi stroji)",
                        "&7🗜 Lis &7= 3 železo, 2 titan, píst, 3 meteorit &8(ingot → plech)",
                        "&3🌀 Mixér &7= 4 železo, 2 titan, kotlík, 3 meteorit &8(2 železo + 2 uhlí → ocel)",
                        "&e➜ Dopravník &7= 3 kůže, 2 železo, meteorit &8(veze věci do stroje na konci)",
                        "&6♨ Kotel &7= vyrobíš na montážní lince &8(48 pohonu, palivo + kbelík vody)",
                        "&7Díly rakety, palivo a kyslíkovou helmu vyrobíš na &bmontážní lince&7."}) U.msg(p, l);
                return true; }
            if (args.length > 0 && args[0].equalsIgnoreCase("meteor") && p.isOp() && survival.is(p.getWorld())) { survival.meteor(p.getWorld(), p.getLocation().getBlockX() + 20, p.getLocation().getBlockZ()); return true; }
            if (args.length > 0 && args[0].equalsIgnoreCase("give") && p.isOp()) { for (String id : cz.adrrex.squarestar.survival.SvItems.DEF.keySet()) p.getInventory().addItem(cz.adrrex.squarestar.survival.SvItems.item(id, id.endsWith("_ore") ? 8 : 4)); return true; }
            survival.enter(p); return true; }, null);
        bind("rezidence", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) survival.life.cmd(p, args); return true; }, null);
        bind("kralovstvi", (snd, cmd, lbl, args) -> { if (snd instanceof Player p && survival != null) survival.life.kral.cmd(p, args); return true; }, null);
        bind("batoh", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) cz.adrrex.squarestar.survival.SvBack.command(p, args); return true; }, null);
        bind("tpsurvive", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) survival.life.tpAsk(p, args.length > 0 ? args[0] : null); return true; }, null);
        bind("ostrovy", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) lobby.islesMenu(p); return true; }, null);
        duel = new Duel(this); bind("duel", duel, duel);
        bind("pravek", (snd, cmd, lbl, args) -> { if (snd instanceof Player p && survival != null && survival.dino != null) survival.dino.command(p, args); return true; }, null);
        bind("nabytek", (snd, cmd, lbl, args) -> { if (snd instanceof Player p && survival != null) cz.adrrex.squarestar.survival.Nabytek.open(p, "sezeni", 0); return true; }, null);
        bind("mobil", (snd, cmd, lbl, args) -> { if (snd instanceof Player p && survival != null) survival.mobil.command(p, args); return true; }, null);
        bind("otocit", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) flip.toggle(p); return true; }, null);
        bind("planek", (snd, cmd, lbl, args) -> { if (snd instanceof Player p) { if (RedstoneWeek.voting() && redstone != null && p.getWorld() == redstone.world) U.msg(p, "&7Dnes se hlasuje, stavět půjde zase v pondělí."); else survival.plans.open(p, args); } return true; }, null);
        bind("stroje", (snd, cmd, lbl, args) -> {
            if (!(snd instanceof Player p)) return true;
            if (redstone == null || p.getWorld() != redstone.world) { U.msg(p, "&cStroje si zdarma vezmeš jen na svém pozemku v redstone týdnu. V survivalu si je vyrob."); return true; }
            if (RedstoneWeek.voting()) { U.msg(p, "&7Dnes se hlasuje, stavět půjde zase v pondělí."); return true; }
            cz.adrrex.squarestar.survival.SvBox.open(p); return true; }, null);
        pm.registerEvents(new SkiShop(this), this);
        bind("lyze", (snd, cmd, lbl, args) -> { if (snd instanceof org.bukkit.entity.Player p) SkiShop.open(p); return true; }, null);
        bind("hlas", (snd, cmd, lbl, args) -> { if (snd instanceof org.bukkit.entity.Player p) voice.link(p); return true; }, null);
        bind("web", (snd, cmd, lbl, args) -> {   // /web = kód pro přihlášení na webu
            if (snd instanceof org.bukkit.entity.Player p) { webChat.code(p); p.sendMessage(U.c(Lang.t(p, "&7Web: &b" + getConfig().getString("web.public-url", "https://squarestar.netlify.app")))); }
            return true; }, null);
        pm.registerEvents(nabor, this); bind("nabor", nabor, nabor);
        ai = new Ai(this); pm.registerEvents(ai, this); bind("ai", ai, ai);
        updater = new Updater(this);
        bind("pritel", friends, friends);
        bind("event", events, events);
        bind("fly", fly, null);
        pm.registerEvents(new CmdGuard(this), this);
        pm.registerEvents(new Protect(this), this);
        org.bukkit.command.CommandExecutor toLobby = (s, c, l, a) -> { if (s instanceof Player p) { if (games.of(p) != null) games.leave(p); else lobby.send(p); } return true; };
        bind("spawn", (s2, c2, l2, a2) -> { if (s2 instanceof Player p && survival != null && cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld())) { survival.extras.spawn(p); return true; } return toLobby.onCommand(s2, c2, l2, a2); }, null);
        Basic basic = new Basic(this); pm.registerEvents(basic, this);
        for (String n : Basic.PLAYER_CMDS) bind(n, basic, basic);
        for (String n : Basic.STAFF_CMDS) bind(n, basic, basic);
        Music music = new Music(this); pm.registerEvents(music, this); pm.registerEvents(new Fun(), this);
        bind("hudba", music, null);
        ufo = new Ufo(this); bind("ufo", ufo, null);
        arcade = new Arcade(this); pm.registerEvents(arcade, this); bind("herna", arcade, null);
        meteors = new Meteors(this);
        Holo.start(this);
        bind("novinky", (s, c, l, a) -> { if (s instanceof Player p) news.open(p); return true; }, null);
        Emotes em = new Emotes(this); emotes = em;
        var mc = getCommand("udrzba");
        if (mc != null) mc.setExecutor((s, c, l, a) -> {
            if (!s.hasPermission("squarestar.admin")) { ChatFree.send(s, U.tc(s, "&cNa tohle nemáš práva.")); return true; }
            boolean on = a.length > 0 ? a[0].equalsIgnoreCase("on") || a[0].equalsIgnoreCase("zap") : !motd.maintenance();
            motd.setMaintenance(on);
            U.all(on ? "&c&l⚠ ÚDRŽBA ZAPNUTA &7- na serveru zůstává jen tým." : "&a&l✔ Údržba skončila &7- server je zase otevřený!");
            return true;
        });
        holoMenu = new HoloMenu(this); var hmc = getCommand("menu"); if (hmc != null) hmc.setExecutor(holoMenu);
        var ec = getCommand("emote"); if (ec != null) { ec.setExecutor(em); ec.setTabCompleter(em); }
        Commands cmd = new Commands(this);
        var pc = getCommand("ss");
        if (pc != null) { pc.setExecutor(cmd); pc.setTabCompleter(cmd); }
        lobby.ensureBuilt();
        fx.start();
        Bukkit.getScheduler().runTaskLater(this, stats::spawnBoards, 60);
        for (Player p : Bukkit.getOnlinePlayers()) ranks.apply(p);
        // gravitace + efekty vesmírného oblečení každých 10 ticků
        Bukkit.getScheduler().runTaskTimer(this, () -> { for (Player p : Bukkit.getOnlinePlayers()) applyGravity(p); }, 20, 10);
        getLogger().info("SquareStar zapnut! Mars ceka. Gravitace: " + getConfig().getDouble("gravity.value"));
    }

    /** soubor s daty mimo složku pluginu (přežije přepsání/smazání plugins/SquareStar při updatu); starý soubor se jednou zkopíruje */
    public java.io.File dataFile(String name) {
        java.io.File dir = new java.io.File(Bukkit.getWorldContainer(), "squarestar-data");
        dir.mkdirs();
        java.io.File f = new java.io.File(dir, name), old = new java.io.File(getDataFolder(), name);
        if (!f.exists() && old.exists()) {
            try { java.nio.file.Files.copy(old.toPath(), f.toPath()); getLogger().info("Data presunuta: " + name + " -> squarestar-data/"); }
            catch (java.io.IOException e) { getLogger().warning("Presun dat selhal (" + name + "): " + e.getMessage()); return old; }
        }
        return f;
    }

    public Flip flip; public Duel duel;
    @Override public void onDisable() {
        if (flip != null) try { flip.stop(); } catch (Exception ignored) { }
        if (intro != null) try { intro.shutdown(); } catch (Exception ignored) { }
        if (survival != null) try { cz.adrrex.squarestar.survival.HradVyber.stopAll(); cz.adrrex.squarestar.survival.LedBoss.stopAll(); cz.adrrex.squarestar.survival.Kostra.stopAll(); survival.saveAll(); } catch (Exception ignored) { }
        if (survival != null && survival.opak != null) survival.opak.shutdown(); if (survival != null && survival.telefon != null) survival.telefon.shutdown(); if (survival != null && survival.gram != null) survival.gram.save(); if (survival != null && survival.baterka != null) survival.baterka.shutdown(); if (survival != null && survival.dilna != null) survival.dilna.save(); if (survival != null && survival.studio != null) survival.studio.shutdown(); if (survival != null && survival.mobil != null) survival.mobil.shutdown(); if (survival != null && survival.brana != null) survival.brana.shutdown(); if (survival != null && survival.auta != null) survival.auta.shutdown(); if (survival != null && survival.park != null) survival.park.shutdown(); if (survival != null && survival.dino != null) survival.dino.shutdown(); if (tunnel != null) tunnel.stop(); if (web != null) web.stop(); if (discord != null) discord.shutdown(); if (skins != null) skins.shutdown(); if (games != null) games.stopAll(); if (stats != null) stats.save(); I18n.save(); if (survival != null) { if (survival.zoo != null) survival.zoo.shutdown(); if (survival.vehicles != null) survival.vehicles.shutdown(); if (survival.structures != null) survival.structures.shutdown(); survival.machines.shutdown(); } }

    private void bind(String name, org.bukkit.command.CommandExecutor ex, org.bukkit.command.TabCompleter tc) {
        var c = getCommand(name);
        if (c == null) { getLogger().warning("Prikaz chybi v plugin.yml: " + name); return; }
        c.setExecutor(ex); if (tc != null) c.setTabCompleter(tc);
    }

    public Nabor nabor;
    public final java.util.Map<cz.adrrex.squarestar.game.GameType, World> gameWorlds = new java.util.EnumMap<>(cz.adrrex.squarestar.game.GameType.class);
    public World world(cz.adrrex.squarestar.game.GameType t) { return gameWorlds.getOrDefault(t, arenas); }
    public boolean isArena(World w) { return w == arenas || gameWorlds.containsValue(w) || uhcWorlds.contains(w); }

    /** UHC Run hraje v čerstvě vygenerovaném vanilla overworldu (po hře se smaže) */
    public final java.util.Set<World> uhcWorlds = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public World newUhcWorld() {
        java.util.Random rnd = new java.util.Random();
        World w = null; long t0 = System.currentTimeMillis();
        for (int attempt = 0; attempt < 2; attempt++) {                     // seed s málo souší (samý oceán) zahodíme
            if (w != null) { uhcWorlds.remove(w); java.io.File d = w.getWorldFolder(); Bukkit.unloadWorld(w, false); deleteDir(d); }
            w = new WorldCreator("ss_uhc_" + (System.currentTimeMillis() % 10000000) + "_" + attempt).environment(World.Environment.NORMAL).seed(rnd.nextLong()).createWorld();
            if (w == null) throw new IllegalStateException("Nelze vytvorit UHC svet");
            w.setKeepSpawnInMemory(false);
            getLogger().info("UHC svet vytvoren za " + (System.currentTimeMillis() - t0) + " ms");
            break;                                                          // souš hledá až start() (levné); kontrola seedu zdržovala server
        }
        w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        w.setTime(6000); w.setStorm(false);
        w.setDifficulty(Difficulty.NORMAL);
        w.setAutoSave(false);
        uhcWorlds.add(w);
        return w;
    }
    public void deleteUhcWorld(World w) {
        uhcWorlds.remove(w);
        java.io.File dir = w.getWorldFolder();
        if (!Bukkit.unloadWorld(w, false)) { getLogger().warning("UHC svet " + w.getName() + " nejde odnacist"); return; }
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> deleteDir(dir));
    }
    static void deleteDir(java.io.File f) {
        java.io.File[] c = f.listFiles();
        if (c != null) for (java.io.File x : c) deleteDir(x);
        f.delete();
    }
    /** zbytky UHC světů po pádu serveru */
    private void cleanupUhcWorlds() {
        java.io.File[] fs = Bukkit.getWorldContainer().listFiles();
        if (fs != null) for (java.io.File f : fs) if (f.isDirectory() && f.getName().startsWith("ss_uhc_")) deleteDir(f);
    }

    public MarsFx marsFx;
    private World makeWorld(String name, long time) {
        World w = Bukkit.getWorld(name);
        if (w == null) {
            w = new WorldCreator(name).generator(new ChunkGenerator() {}).generateStructures(false).createWorld();
        }
        if (w == null) throw new IllegalStateException("Nelze vytvorit svet " + name);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_FIRE_TICK, false);
        w.setGameRule(GameRule.MOB_GRIEFING, false);
        w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        w.setGameRule(GameRule.FALL_DAMAGE, false);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        w.setTime(time);
        w.setStorm(false);
        w.setDifficulty(Difficulty.NORMAL);
        w.setAutoSave(!name.equals("ss_arenas"));
        return w;
    }

    public boolean isSpaceWorld(World w) {
        if (w == mars || isArena(w) || w.getName().equals("ss_event")) return true;
        List<String> extra = getConfig().getStringList("gravity.extra-worlds");
        return extra.contains(w.getName());
    }

    public void applyGravity(Player p) {
        Double sg = cz.adrrex.squarestar.survival.SvSurvival.gravity(p.getWorld());
        if (sg != null) { set(p, Attribute.GRAVITY, sg); set(p, Attribute.SAFE_FALL_DISTANCE, sg < 0.05 ? 10 : 3); set(p, Attribute.JUMP_STRENGTH, 0.41999998688697815); return; }
        boolean space = isSpaceWorld(p.getWorld()) && getConfig().getBoolean("gravity.enabled", true);
        double g = space ? getConfig().getDouble("gravity.value", 0.03) : 0.08;
        if (space && games != null) { var gm = games.of(p); if (gm != null && gm.eventGravity != null) g = gm.eventGravity; else if (gm != null && gm.gravity() != null) g = gm.gravity(); }
        if (space && events != null && events.inCustom(p)) g = events.gravity();
        double fall = space ? getConfig().getDouble("gravity.safe-fall-distance", 12) : 3;
        ItemStack boots = p.getInventory().getBoots();
        double jump = 0.41999998688697815;
        if (space && "gravity_boots".equals(U.tagOf(boots, "ss_item"))) jump = 0.75;
        set(p, Attribute.GRAVITY, g);
        set(p, Attribute.SAFE_FALL_DISTANCE, fall);
        set(p, Attribute.JUMP_STRENGTH, jump);
        if ("oxygen_helmet".equals(U.tagOf(p.getInventory().getHelmet(), "ss_item"))) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 60, 0, false, false));
            p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 400, 0, false, false));
        }
    }

    private static void set(Player p, Attribute a, double v) {
        AttributeInstance i = p.getAttribute(a);
        if (i != null && i.getBaseValue() != v) i.setBaseValue(v);
    }
}
