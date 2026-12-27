package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** Úvodní animace (kamera přeletí Mars) + výběr jazyka při prvním připojení. */
public final class Intro implements Listener {
    private final SquareStar pl;
    private final Map<UUID, BukkitRunnable> running = new HashMap<>();
    public Intro(SquareStar pl) { this.pl = pl; }

    public static final class LangHolder implements InventoryHolder {
        Inventory inv; @Override public @NotNull Inventory getInventory() { return inv; }
    }

    /** jeden záběr: klíčové body kamery (pozice + kam se kouká), délka v tikách a titulek (cs/en) */
    private record Shot(double[][] pos, double[][] look, int ticks, String cs, String en, String title, String sub) {
        Shot { ticks = (int) (ticks * 1.7); }   // pomalé, plynulé filmové záběry (celkem asi 35 s)
    }

    private List<Shot> shots() {
        double y = Lobby.Y;
        List<Shot> l = new ArrayList<>();
        // 1) kosmický příjezd k planetě
        l.add(new Shot(new double[][]{{0, y + 240, -200}, {0, y + 160, -125}, {10, y + 100, -72}, {16, y + 70, -45}},
                new double[][]{{0, y + 40, 20}, {0, y + 40, 20}, {0, y + 30, 10}, {0, y + 20, 5}}, 70,
                "Rok 2087. Lidstvo přistálo na Marsu…", "Year 2087. Humanity has landed on Mars…", "&6&lSQUARE&c&lSTAR", "&7Minihry na Marsu"));
        // 2) oblet kopule po kruhu (po cestě proletí UFO)
        double[][] op = new double[7][], ol = new double[7][];
        for (int i = 0; i < 7; i++) { double a2 = Math.toRadians(200 + i * 22); op[i] = new double[]{Math.cos(a2) * 64, y + 34 + i * 1.5, Math.sin(a2) * 64}; ol[i] = new double[]{0, y + 10, 0}; }
        l.add(new Shot(op, ol, 60, "Rudá planeta. Nízká gravitace.", "The red planet. Low gravity.", "&c&lMARS", "&7Nízká gravitace"));
        // 3) nízký přelet kaňonem
        l.add(new Shot(new double[][]{{-90, y + 9, -62}, {-58, y + 6, -50}, {-30, y + 9, -38}, {-8, y + 5, -34}},
                new double[][]{{-60, y + 6, -52}, {-32, y + 7, -40}, {-8, y + 6, -26}, {0, y + 6, -18}}, 55,
                "Tady se nezávodí o čas. Závodí se o slávu.", "Here you don't race the clock. You race for glory.", "&e&lZÁVODY", "&7Rovery &8• &7Parkour &8• &7PvP"));
        // 4) průjezd vchodem do kopule
        l.add(new Shot(new double[][]{{0.5, y + 2.4, -66}, {0.5, y + 2.4, -34}, {0.5, y + 2.6, -21}, {4.5, y + 4, -11}, {1, y + 5, -3}},
                new double[][]{{0.5, y + 3, 10}, {0.5, y + 3, 10}, {0.5, y + 3.5, 10}, {0.5, y + 4, 13}, {0.5, y + 5, 14}}, 55,
                "Vítej v kopuli SquareStar.", "Welcome to the SquareStar dome.", "&b&lKOPULE", "&718 miniher a herna"));
        // 5) jeřábový záběr okolo stromu a středu
        l.add(new Shot(new double[][]{{0.5, y + 4, -3}, {-12, y + 9, 6}, {-3, y + 14, 17}, {15, y + 11, 13}, {13, y + 4, 0}},
                new double[][]{{12, y + 5, -12}, {8, y + 6, -8}, {4, y + 5, -4}, {0, y + 4, 0}, {0.5, y + 3, 0}}, 70,
                "Vyber si hru a ukaž, co v tobě je!", "Pick a game and show what you've got!", "&a&lZAČNI HRÁT", "&7Vyber si hru"));
        // 6) průlet prstencovou branou po cestě k hradu, 7) stoupák nad lobby
        l.add(new Shot(new double[][]{{22, y + 5, 0.5}, {36, y + 7, 0.5}, {48, y + 8.5, 0.5}, {61, y + 11, 0.5}},
                new double[][]{{47, y + 8, 0.5}, {62, y + 9, 0.5}, {80, y + 11, 0.5}, {90, y + 13, 0.5}}, 40, "Hraj s kamarády.", "Play with friends.", "&d&lSPOLU", "&7Hraj s kamarády"));
        l.add(new Shot(new double[][]{{0.5, y + 2, -10}, {0.5, y + 14, -10}, {0.5, y + 34, -9}, {0.5, y + 60, -6}},
                new double[][]{{0.5, y + 8, 6}, {0.5, y + 18, 6}, {0.5, y + 30, 4}, {0.5, y + 30, 0}}, 50, "SquareStar. Tvůj Mars.", "SquareStar. Your Mars.", "&6&lSQUARE&c&lSTAR", "&7na Marsu"));
        return l;
    }

    /** je hráč právě v úvodní animaci? (hudba lobby mezitím mlčí) */
    private final Map<UUID, Long> musicUntil = new HashMap<>();
    private final Map<UUID, net.kyori.adventure.bossbar.BossBar> bars = new HashMap<>();
    /** je hráč v úvodní animaci, nebo ještě dohrává její hudba? (hudba lobby mezitím mlčí, aby se nepřekrývaly) */
    public boolean active(Player p) { return running.containsKey(p.getUniqueId()) || scenes.containsKey(p.getUniqueId()) || musicUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** hráči, kteří čekají na načtení resource packu – intro začne až potom (jinak ho přeskočí logo Mojangu / načítací obrazovka) */
    private final Set<UUID> waitPack = new HashSet<>();

    @EventHandler(priority = EventPriority.MONITOR) public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        restoreBackup(p);
        boolean pack = pl.getConfig().getBoolean("resource-pack.enabled", true) && !Ranks.bedrock(p);
        if (!pack) { Bukkit.getScheduler().runTaskLater(pl, () -> begin(p), 60); return; }
        waitPack.add(p.getUniqueId());
        // pojistka: kdyby klient nikdy neodpověděl, začni po 30 s
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (waitPack.remove(p.getUniqueId())) begin(p); }, 600);
    }

    @EventHandler public void packStatus(org.bukkit.event.player.PlayerResourcePackStatusEvent e) {
        if (!Pack.ID.equals(e.getID())) return;
        var st = e.getStatus();
        if (st == org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.ACCEPTED || st == org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DOWNLOADED) return;
        Player p = e.getPlayer();
        // pack je načtený (nebo odmítnutý) – ještě 3 s počkej, než zmizí načítací obrazovka
        if (waitPack.remove(p.getUniqueId())) Bukkit.getScheduler().runTaskLater(pl, () -> begin(p), 60);
    }

    private void begin(Player p) {
        if (!p.isOnline() || pl.games.of(p) != null) return;
        // hráč se připojil rovnou do survivalu: žádné intro – intro by mu vyčistilo inventář a teleportovalo ho pryč
        if (cz.adrrex.squarestar.survival.SvSurvival.is(p.getWorld())) return;
        if (!pl.getConfig().getBoolean("lobby.intro", true)) { afterIntro(p); return; }
        if (!Ranks.bedrock(p) && pl.film != null && pl.film.ok()) { film(p); return; }   // filmové intro na plátně z map
        if (Ranks.bedrock(p)) play(p); else titleScene(p);
    }

    public void play(Player p) {
        stop(p);
        GameMode before = p.getGameMode() == GameMode.SPECTATOR ? GameMode.ADVENTURE : p.getGameMode();
        p.setGameMode(GameMode.SPECTATOR);
        List<Shot> shots = shots();
        boolean en = Lang.en(p);
        p.stopSound(SoundCategory.RECORDS);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.6f);
        var bar = net.kyori.adventure.bossbar.BossBar.bossBar(U.c("&6&l♂ &e&lSQUARE&c&lSTAR &6&l♂"), 0f, net.kyori.adventure.bossbar.BossBar.Color.RED, net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS);
        bars.put(p.getUniqueId(), bar); p.showBossBar(bar);
        final int total = shots.stream().mapToInt(x -> x.ticks).sum();
        BukkitRunnable r = new BukkitRunnable() {
            int t = 0, shot = 0, st = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); running.remove(p.getUniqueId()); return; }
                if (shot >= shots.size()) { finish(p, before); return; }
                Shot s = shots.get(shot);
                if (st >= s.ticks) { shot++; st = 0; return; }
                if (st == 0) {
                                        if (!s.title.isEmpty()) p.showTitle(net.kyori.adventure.title.Title.title(U.c(Lang.t(p, s.title)), U.c(Lang.t(p, s.sub)), net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(400), java.time.Duration.ofMillis(2600), java.time.Duration.ofMillis(600))));
                    if (shot == 1 && pl.ufo != null) pl.ufo.fly();          // UFO přeletí nad kopulí
                    if (shot == 2) p.playSound(p, Sound.ENTITY_PHANTOM_FLAP, SoundCategory.AMBIENT, 0.6f, 0.5f);
                }
                // střih do černé mezi záběry
                if (st == s.ticks - 14 && shot < shots.size() - 1) p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS, 30, 0, false, false, false));   // měkké prolnutí přes černou
                int n = s.pos.length - 1;
                double f = st / (double) s.ticks;
                f = f * f * f * (f * (6 * f - 15) + 10);                // plynulé rozjetí i dojetí (smootherstep), kamera jede jako na dollym
                double u = f * n; int seg = Math.min(n - 1, (int) u); double lf = u - seg;
                Vector pos = spline(s.pos, seg, lf), look = spline(s.look, seg, lf);
                pos.add(new Vector(Math.sin(t * 0.045) * 0.12, Math.sin(t * 0.07) * 0.08, Math.cos(t * 0.04) * 0.12));   // jemné vznášení kamery
                Location loc = pos.toLocation(pl.mars);
                loc.setDirection(look.clone().subtract(pos));
                p.teleport(loc);
                // titulky: psací stroj
                String line = en ? s.en : s.cs;
                int chars = Math.min(line.length(), Math.max(0, (st - 14) * 2 / 3));
                if (chars > 0 && st < s.ticks - 10) U.bar(p, "&f&o" + line.substring(0, chars) + (chars < line.length() ? "&7▌" : ""));
                if (t % 20 == 0) p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.35f, 0.7f + (shot * 0.1f));
                // filmový podkres: hluboký dron, tep, nájezd (riser) před střihem a úder na začátku záběru
                if (t % 80 == 0) { p.playSound(p, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.AMBIENT, 0.7f, 0.5f); p.playSound(p, Sound.AMBIENT_BASALT_DELTAS_MOOD, SoundCategory.AMBIENT, 0.6f, 0.6f); }
                                if (st == 0) p.playSound(p, Sound.BLOCK_BELL_RESONATE, SoundCategory.AMBIENT, 0.4f, 0.5f);
                                if (t == 4) U.bar(p, en ? "&7Skip: &eShift" : "&7Přeskočit: &eShift");
                var bb = bars.get(p.getUniqueId()); if (bb != null) bb.progress(Math.min(1f, t / (float) total));
                t++; st++;
            }
        };
        running.put(p.getUniqueId(), r);
        r.runTaskTimer(pl, 0, 1);
    }

    private static Vector spline(double[][] k, int seg, double f) {
        double[] a = k[Math.max(0, seg - 1)], b = k[seg], c = k[seg + 1], d = k[Math.min(k.length - 1, seg + 2)];
        return new Vector(cr(a[0], b[0], c[0], d[0], f), cr(a[1], b[1], c[1], d[1], f), cr(a[2], b[2], c[2], d[2], f));
    }

    private static double cr(double p0, double p1, double p2, double p3, double t) {
        double t2 = t * t, t3 = t2 * t;
        return 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    private void finish(Player p, GameMode before) {
        stop(p);
        var bb = bars.remove(p.getUniqueId()); if (bb != null) p.hideBossBar(bb);
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
        if (p.getWorld() != pl.mars) return;   // během úvodu odešel jinam (survival, hra…) – nevracet ho
        p.setGameMode(before);
        p.teleport(pl.mars.getSpawnLocation().add(0.5, 0, 0.5));
        pl.lobby.giveItems(p);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1.2f);
        fireworks(p);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline() || p.getWorld() != pl.mars) return;   // po scéně: Otherside (jednou)
            p.playSound(p, Sound.MUSIC_DISC_OTHERSIDE, SoundCategory.RECORDS, 0.9f, 1f); musicUntil.put(p.getUniqueId(), System.currentTimeMillis() + 195_000L); }, 30);

        afterIntro(p);
    }
    private void fireworks(Player p) {
        Location c = p.getLocation().add(0, 4, 0);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            Bukkit.getScheduler().runTaskLater(pl, () -> {
                if (!p.isOnline()) return;
                org.bukkit.entity.Firework f = p.getWorld().spawn(c.clone().add(Math.cos(k * 2.1) * 5, 0, Math.sin(k * 2.1) * 5), org.bukkit.entity.Firework.class);
                var m = f.getFireworkMeta();
                m.addEffect(org.bukkit.FireworkEffect.builder().with(org.bukkit.FireworkEffect.Type.BALL_LARGE).withColor(Color.ORANGE, Color.RED).withFade(Color.YELLOW).flicker(true).build());
                m.setPower(0); f.setFireworkMeta(m); f.detonate();
            }, 10L * (i + 1));
        }
    }
    private void stop(Player p) { BukkitRunnable r = running.remove(p.getUniqueId()); if (r != null) try { r.cancel(); } catch (IllegalStateException ignored) {} }

    private void afterIntro(Player p) {
        if (!Lang.chosen(p)) openLang(p);
        else U.title(p, "&6&lVítej na Marsu!", "&f" + p.getName());
    }

    public void openLang(Player p) {
        LangHolder h = new LangHolder();
        h.inv = Bukkit.createInventory(h, 9, Gui.title(9, "&f&lJazyk / Language"));
        h.inv.setItem(2, U.tag(Gui.icon("flag_cz", "&f&lČeština", "&7Klikni pro češtinu"), "ss_lang", "cs"));
        h.inv.setItem(4, U.tag(U.item(org.bukkit.Material.BLUE_BANNER, 1, "&f&lSlovenčina", "&7Klikni pre slovenčinu"), "ss_lang", "sk"));
        h.inv.setItem(6, U.tag(Gui.icon("flag_en", "&f&lEnglish", "&7Click for English"), "ss_lang", "en"));
        p.openInventory(h.inv);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof LangHolder)) return;
        e.setCancelled(true);
        String l = U.tagOf(e.getCurrentItem(), "ss_lang");
        if (l == null || !(e.getWhoClicked() instanceof Player p)) return;
        Lang.set(p, l);
        p.closeInventory();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1, 1.2f);
        if (pl.games.of(p) == null) pl.lobby.giveItems(p);
        U.title(p, l.equals("en") ? "&6&lWelcome to Mars!" : "&6&lVítej na Marsu!", "&f" + p.getName());
        U.msg(p, l.equals("en") ? "&aLanguage: &fEnglish &7(change: &e/ss lang&7)" : l.equals("sk") ? "&aJazyk: &fslovenčina &7(zmena: &e/ss jazyk&7)" : "&aJazyk: &fčeština &7(změna: &e/ss jazyk&7)");
    }

    @EventHandler public void sneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && running.containsKey(e.getPlayer().getUniqueId())) {
            Player p = e.getPlayer();
            stop(p);
            finish(p, GameMode.ADVENTURE);
        }
    }

    // ================= úvodní obrazovka: filmový nálet kamery, pak 3D tlačítko „Připojit se“ =================
    private static final class Scene { BukkitRunnable task; final List<org.bukkit.entity.Entity> all = new ArrayList<>(); org.bukkit.entity.ItemDisplay btn; org.bukkit.entity.TextDisplay btnText;
        Location cam; boolean ready, hover; GameMode before; org.bukkit.inventory.ItemStack[] inv; }
    private final Map<UUID, Scene> scenes = new HashMap<>();
    public boolean inScene(Player p) { return scenes.containsKey(p.getUniqueId()); }

    private void titleScene(Player p) {
        endScene(p, false);
        Scene sc = new Scene(); sc.before = p.getGameMode() == GameMode.SPECTATOR ? GameMode.ADVENTURE : p.getGameMode();
        scenes.put(p.getUniqueId(), sc);
        boolean en = Lang.en(p); double y = Lobby.Y;
        restoreBackup(p);   // zbylá záloha z minula (restart serveru během scény) – nejdřív vrátit
        sc.inv = p.getInventory().getContents();
        p.getPersistentDataContainer().set(U.key("scene_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY, org.bukkit.inventory.ItemStack.serializeItemsAsBytes(java.util.Arrays.asList(sc.inv)));
        p.getInventory().clear();   // během scény prázdný hotbar (předměty se před intrem vrátí)
        p.setGameMode(GameMode.ADVENTURE); p.setAllowFlight(true); p.setFlying(true); p.setInvulnerable(true);
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY, PotionEffect_INF, 0, false, false, false));
        p.stopSound(SoundCategory.RECORDS); p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.AMBIENT, 0.8f, 0.5f);
        // dráha kamery: z výšky nad Marsem pomalu dolů a nakonec klidný záběr na kopuli
        double[][] path = {{90, y + 95, -170}, {55, y + 55, -120}, {22, y + 26, -78}, {4, y + 14, -52}, {0.5, y + 12, -46}};
        double[][] look = {{0, y + 10, 0}, {0, y + 10, 0}, {0, y + 9, 0}, {0.5, y + 10, 0}, {0.5, y + 11, 0}};
        final int fly = 150;
        sc.cam = new Location(pl.mars, 0.5, y + 12, -46, 0, 0); sc.cam.setDirection(new Vector(0, -1, 46).normalize());
        sc.task = new BukkitRunnable() { int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); scenes.remove(p.getUniqueId()); return; }
                if (t < fly) {
                    double f = t / (double) fly; f = f * f * f * (f * (6 * f - 15) + 10);
                    double u = f * (path.length - 1); int seg = Math.min(path.length - 2, (int) u); double lf = u - seg;
                    Vector pos = spline(path, seg, lf), lk = spline(look, seg, lf);
                    Location l = pos.toLocation(pl.mars); l.setDirection(lk.clone().subtract(pos)); p.teleport(l);
                    score(p, t, fly);
                    if (t == 20) p.showTitle(net.kyori.adventure.title.Title.title(U.c("&6&lSQUARE&c&lSTAR"), U.c(en ? "&7Minigames on Mars" : "&7Minihry na Marsu"),
                            net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(1200), java.time.Duration.ofMillis(3500), java.time.Duration.ofMillis(1200))));
                } else {
                    if (t == fly) { showButton(p, sc, en); sc.ready = true; p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f); }
                    if (t <= fly + 12) score(p, t, fly);
                    // klidně dýchající kamera; hlavou se otáčet jde, pohnout se ne
                    Location l = sc.cam.clone().add(Math.sin(t * 0.03) * 0.15, Math.sin(t * 0.045) * 0.1, 0);
                    l.setYaw(p.getLocation().getYaw()); l.setPitch(p.getLocation().getPitch()); p.teleport(l);
                    hover(p, sc);
                    if ((t - fly) % 80 == 0 && t > fly) chord(p, (t - fly) / 80 % 4, 0.22f, true);   // klidná plocha, zatímco čeká na kliknutí
                }
                t++;
            }
        };
        sc.task.runTaskTimer(pl, 0, 1);
    }
    // ---------- filmová hudba z vanilla zvuků (styl „reimagined“ intra): úder, plocha, akordy, nájezd, odhalení ----------
    private static final int[][] CHORDS = {{3, 6, 10}, {-1, 3, 6}, {-6, -2, 1}, {1, 5, 8}};   // Am – F – C – G (půltóny od F#)
    private static float pitch(int semi) { return (float) Math.pow(2, Math.max(-12, Math.min(12, semi)) / 12.0); }
    private static void note(Player p, Sound s, int semi, float vol) { p.playSound(p, s, SoundCategory.RECORDS, vol, pitch(semi)); }
    private static void chord(Player p, int i, float vol, boolean soft) {
        int[] c = CHORDS[i % CHORDS.length];
        for (int n : c) note(p, soft ? Sound.BLOCK_NOTE_BLOCK_BELL : Sound.BLOCK_NOTE_BLOCK_HARP, n, vol);
        note(p, Sound.BLOCK_NOTE_BLOCK_BASS, c[0], vol * 1.6f);
        note(p, Sound.BLOCK_NOTE_BLOCK_FLUTE, c[2], vol * 0.5f);
    }
    private void score(Player p, int t, int fly) {
        if (t == 0) { p.playSound(p, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.RECORDS, 0.35f, 0.5f); p.playSound(p, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, SoundCategory.RECORDS, 0.8f, 0.5f);
            p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.RECORDS, 0.7f, 0.5f); }   // hluboký úvodní úder
        if (t % 60 == 5) { p.playSound(p, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.RECORDS, 0.9f, 0.5f); p.playSound(p, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, SoundCategory.RECORDS, 0.5f, 0.7f); }   // dron
        if (t >= 10 && t < fly - 30 && (t - 10) % 28 == 0) chord(p, (t - 10) / 28, 0.35f + 0.1f * ((t - 10) / 28) / 4f, false);   // akordy pomalu sílí
        if (t >= 10 && t < fly - 30 && (t - 10) % 7 == 3) { int[] c = CHORDS[((t - 10) / 28) % 4]; note(p, Sound.BLOCK_NOTE_BLOCK_CHIME, c[((t - 10) / 7) % 3] + 12, 0.18f); }   // třpytivé arpeggio
        if (t == fly - 28) p.playSound(p, Sound.ITEM_TRIDENT_RIPTIDE_1, SoundCategory.RECORDS, 0.6f, 0.6f);   // průlet
        if (t >= fly - 30 && t < fly && t % 2 == 0) { float k = (t - (fly - 30)) / 30f; p.playSound(p, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.RECORDS, 0.15f + 0.5f * k, 0.5f + 1.4f * k); }   // nájezd
        if (t == fly) { p.playSound(p, Sound.BLOCK_END_PORTAL_SPAWN, SoundCategory.RECORDS, 0.55f, 1f); p.playSound(p, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.RECORDS, 0.3f, 0.6f); chord(p, 0, 0.6f, false); }   // odhalení loga
        if (t > fly && t <= fly + 12 && (t - fly) % 3 == 0) { int[] up = {3, 6, 10, 15, 18}; note(p, Sound.BLOCK_NOTE_BLOCK_BELL, up[Math.min(4, (t - fly) / 3)], 0.45f); }   // zvonivé dozvuky
    }
    private static final int PotionEffect_INF = org.bukkit.potion.PotionEffect.INFINITE_DURATION;
    private void showButton(Player p, Scene sc, boolean en) {
        Location c = sc.cam; Vector fwd = new Vector(0, 0, 1);
        Location tl = c.clone().add(fwd.clone().multiply(9)).add(0, 2.6, 0), bl = c.clone().add(fwd.clone().multiply(5.5)).add(0, 0.9, 0);   // tlačítko ve výšce očí
        var title = pl.mars.spawn(tl, org.bukkit.entity.TextDisplay.class, d -> { d.setPersistent(false); d.setVisibleByDefault(false); d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setRotation(180, 0); d.text(U.c("&6&lSQUARE&c&lSTAR\n&7" + (en ? "minigames on Mars" : "minihry na Marsu"))); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setShadowed(true);
            d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setTextOpacity((byte) 0);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(4.5f, 4.5f, 4.5f), new org.joml.Quaternionf())); });
        var btn = pl.mars.spawn(bl.clone().add(0, 0.55, 0), org.bukkit.entity.ItemDisplay.class, d -> { d.setPersistent(false); d.setVisibleByDefault(false); d.setItemStack(new org.bukkit.inventory.ItemStack(Material.NETHER_STAR));
            d.setBillboard(org.bukkit.entity.Display.Billboard.VERTICAL); d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setInterpolationDuration(4);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(0.9f, 0.9f, 0.9f), new org.joml.Quaternionf())); });
        var txt = pl.mars.spawn(bl, org.bukkit.entity.TextDisplay.class, d -> { d.setPersistent(false); d.setVisibleByDefault(false); d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setRotation(180, 0); d.text(U.c(en ? "&a&l▶ JOIN THE SERVER" : "&a&l▶ PŘIPOJIT SE")); d.setBackgroundColor(Color.fromARGB(170, 15, 10, 20));
            d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.setInterpolationDuration(4);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(1.6f, 1.6f, 1.6f), new org.joml.Quaternionf())); });
        var hint = pl.mars.spawn(bl.clone().add(0, -0.45, 0), org.bukkit.entity.TextDisplay.class, d -> { d.setPersistent(false); d.setVisibleByDefault(false); d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setRotation(180, 0); d.text(U.c(en ? "&7look at it and click" : "&7podívej se na něj a klikni")); d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(0.8f, 0.8f, 0.8f), new org.joml.Quaternionf())); });
        for (var e : List.<org.bukkit.entity.Entity>of(title, btn, txt, hint)) { p.showEntity(pl, e); sc.all.add(e); }
        sc.btn = btn; sc.btnText = txt;
        for (int k = 1; k <= 10; k++) { final int a = k; Bukkit.getScheduler().runTaskLater(pl, () -> { if (title.isValid()) title.setTextOpacity((byte) Math.min(255, a * 25)); }, k * 2L); }   // titulek se pomalu objeví
        p.teleport(sc.cam);
    }
    private void hover(Player p, Scene sc) {
        if (!sc.ready || sc.btn == null) return;
        Vector to = sc.btnText.getLocation().toVector().add(new Vector(0, 0.25, 0)).subtract(p.getEyeLocation().toVector());
        boolean h = to.angle(p.getEyeLocation().getDirection()) < 0.16;
        if (h == sc.hover) { if (h) p.spawnParticle(Particle.END_ROD, sc.btn.getLocation(), 1, 0.3, 0.3, 0.3, 0.01); return; }
        sc.hover = h;
        float k = h ? 1.25f : 1f;
        sc.btnText.setInterpolationDelay(0); sc.btnText.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(1.6f * k, 1.6f * k, 1.6f * k), new org.joml.Quaternionf()));
        sc.btnText.setBackgroundColor(h ? Color.fromARGB(220, 40, 140, 60) : Color.fromARGB(170, 15, 10, 20));
        sc.btn.setInterpolationDelay(0); sc.btn.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(0.9f * k, 0.9f * k, 0.9f * k), new org.joml.Quaternionf()));
        if (h) p.playSound(p, Sound.UI_BUTTON_CLICK, 0.5f, 1.6f);
    }
    /** konec úvodní obrazovky; start = spustit intro */
    private void endScene(Player p, boolean start) {
        Scene sc = scenes.remove(p.getUniqueId()); if (sc == null) return;
        if (sc.task != null) try { sc.task.cancel(); } catch (IllegalStateException ignored) { }
        for (var e : sc.all) e.remove();
        if (sc.inv != null) p.getInventory().setContents(sc.inv);
        p.getPersistentDataContainer().remove(U.key("scene_inv"));
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY); p.setFlying(false); p.setAllowFlight(false); p.setInvulnerable(false);
        p.setGameMode(sc.before);
        if (start) { p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f); play(p); }
    }
    // ---------------- filmové intro (AdrrexStudio -> raketa v jeskyni -> logo) ----------------
    private final Map<UUID, Object[]> films = new HashMap<>();   // {GameMode před, ItemStack[] inv, BukkitRunnable, Boolean konec}
    private void film(Player p) {
        endFilm(p, false);
        pl.film.build();
        GameMode before = p.getGameMode() == GameMode.SPECTATOR ? GameMode.ADVENTURE : p.getGameMode();
        restoreBackup(p);
        var inv = p.getInventory().getContents();
        p.getPersistentDataContainer().set(U.key("scene_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY, org.bukkit.inventory.ItemStack.serializeItemsAsBytes(java.util.Arrays.asList(inv)));
        p.getInventory().clear();
        p.teleport(pl.film.seat());
        p.setGameMode(GameMode.ADVENTURE); p.setAllowFlight(true); p.setFlying(true); p.setInvulnerable(true);
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY, PotionEffect_INF, 0, false, false, false));
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p) { p.hidePlayer(pl, o); o.hidePlayer(pl, p); }
        p.stopSound(SoundCategory.RECORDS); p.stopSound(SoundCategory.MUSIC);
        pl.film.start(p);
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline() && films.containsKey(p.getUniqueId())) { p.playSound(p, "squarestar:intro.film", SoundCategory.MASTER, 0.9f, 1f);
            p.playSound(p, Sound.MUSIC_DISC_CREATOR_MUSIC_BOX, SoundCategory.MASTER, 1f, 1f); } }, 4);   // AdrrexStudio: hrací skříňka (Creator)
        Object[] st = {before, inv, null, Boolean.FALSE};
        int every = Math.max(1, 20 / pl.film.fps());
        BukkitRunnable r = new BukkitRunnable() { int t = 0, after = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                Location seat = pl.film.seat(); if (seat.getWorld() != p.getWorld()) { p.teleport(seat); return; } if (p.getLocation().distanceSquared(seat) > 0.05) { seat.setYaw(p.getLocation().getYaw()); seat.setPitch(p.getLocation().getPitch()); p.teleport(seat); }
                if (t == 96) { p.stopSound(Sound.MUSIC_DISC_CREATOR_MUSIC_BOX); p.playSound(p, Sound.MUSIC_DISC_CREATOR, SoundCategory.MASTER, 1f, 1f); }   // jeskyně: plná Creator
                if (t++ % every != 0) return;
                if (!pl.film.step(p)) {
                    st[3] = Boolean.TRUE;
                    if (after % 10 == 0) U.title(p, "", "&e&l▶ &fKlikni pro připojení");
                    if (++after > fpsSec(25)) endFilm(p, true);   // nikdo neklikl – pusť ho dál sám
                }
            } };
        st[2] = r; films.put(p.getUniqueId(), st);
        r.runTaskTimer(pl, 1, 1);
    }
    private int fpsSec(int s) { return s * pl.film.fps(); }
    private void endFilm(Player p, boolean start) {
        Object[] st = films.remove(p.getUniqueId()); if (st == null) return;
        if (st[2] instanceof BukkitRunnable r) try { r.cancel(); } catch (IllegalStateException ignored) { }
        pl.film.stop(p);
        p.stopSound("squarestar:intro.film"); p.stopSound(Sound.MUSIC_DISC_CREATOR); p.stopSound(Sound.MUSIC_DISC_CREATOR_MUSIC_BOX);
        p.getInventory().setContents((org.bukkit.inventory.ItemStack[]) st[1]);
        p.getPersistentDataContainer().remove(U.key("scene_inv"));
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY); p.setFlying(false); p.setAllowFlight(false); p.setInvulnerable(false);
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p && !films.containsKey(o.getUniqueId())) { p.showPlayer(pl, o); o.showPlayer(pl, p); }
        p.clearTitle();
        if (start) { p.teleport(pl.mars.getSpawnLocation().add(0.5, 0, 0.5)); finish(p, (GameMode) st[0]); }
        else { p.setGameMode((GameMode) st[0]); if (p.getWorld() == pl.mars) p.teleport(pl.mars.getSpawnLocation().add(0.5, 0, 0.5)); }
    }
    private void filmClick(Player p) { Object[] st = films.get(p.getUniqueId()); if (st != null && Boolean.TRUE.equals(st[3])) { p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f); endFilm(p, true); } }
    @EventHandler public void filmSwing(org.bukkit.event.player.PlayerAnimationEvent e) { filmClick(e.getPlayer()); }
    @EventHandler public void filmUse(org.bukkit.event.player.PlayerInteractEvent e) { if (films.containsKey(e.getPlayer().getUniqueId())) { e.setCancelled(true); filmClick(e.getPlayer()); } }
    @EventHandler public void filmEnt(org.bukkit.event.player.PlayerInteractEntityEvent e) { if (films.containsKey(e.getPlayer().getUniqueId())) { e.setCancelled(true); filmClick(e.getPlayer()); } }
    @EventHandler public void filmDmg(org.bukkit.event.hanging.HangingBreakEvent e) { if (e.getEntity().getScoreboardTags().contains("ss_film")) e.setCancelled(true); }
    @EventHandler public void filmJoin(org.bukkit.event.player.PlayerJoinEvent e) {   // nově připojený nevidí hráče, co právě koukají na intro
        for (UUID id : films.keySet()) { Player o = Bukkit.getPlayer(id); if (o != null && o != e.getPlayer()) { o.hidePlayer(pl, e.getPlayer()); e.getPlayer().hidePlayer(pl, o); } }
    }

    /** záloha inventáře z úvodní scény je v datech hráče – přežije restart serveru i pád */
    public void restoreBackup(Player p) {
        byte[] b = p.getPersistentDataContainer().get(U.key("scene_inv"), org.bukkit.persistence.PersistentDataType.BYTE_ARRAY);
        if (b == null) return;
        p.getPersistentDataContainer().remove(U.key("scene_inv"));
        try { var items = org.bukkit.inventory.ItemStack.deserializeItemsFromBytes(b);
            for (var it : items) if (it != null && !it.getType().isAir() && U.tagOf(it, "ss_lobby") == null) for (var left : p.getInventory().addItem(it).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
            pl.getLogger().info("Inventar " + p.getName() + " vracen ze zalohy uvodni sceny");
        } catch (Exception ex) { pl.getLogger().warning("Zaloha inventare " + p.getName() + ": " + ex); }
    }
    /** vypnutí serveru: všem ve scéně vrátit věci hned */
    public void shutdown() { for (UUID id : new ArrayList<>(scenes.keySet())) { Player p = Bukkit.getPlayer(id); if (p != null) endScene(p, false); }
        for (UUID id : new ArrayList<>(films.keySet())) { Player p = Bukkit.getPlayer(id); if (p != null) endFilm(p, false); } }
    private void sceneClick(Player p) { Scene sc = scenes.get(p.getUniqueId()); if (sc != null && sc.ready && sc.hover) endScene(p, true); }
    @EventHandler public void sceneSwing(org.bukkit.event.player.PlayerAnimationEvent e) { sceneClick(e.getPlayer()); }
    @EventHandler public void sceneUse(org.bukkit.event.player.PlayerInteractEvent e) { if (scenes.containsKey(e.getPlayer().getUniqueId())) { e.setCancelled(true); sceneClick(e.getPlayer()); } }

    @EventHandler public void quit(PlayerQuitEvent e) {
        if (scenes.containsKey(e.getPlayer().getUniqueId())) { endScene(e.getPlayer(), false); e.getPlayer().teleport(pl.mars.getSpawnLocation()); }
        if (films.containsKey(e.getPlayer().getUniqueId())) endFilm(e.getPlayer(), false);
        bars.remove(e.getPlayer().getUniqueId()); musicUntil.remove(e.getPlayer().getUniqueId());
        if (running.containsKey(e.getPlayer().getUniqueId())) {
            stop(e.getPlayer());
            e.getPlayer().setGameMode(GameMode.ADVENTURE);
            e.getPlayer().teleport(pl.mars.getSpawnLocation());
        }
    }
}
