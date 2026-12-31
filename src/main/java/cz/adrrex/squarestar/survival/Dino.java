package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.boss.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.util.*;

/**
 * Pravěk: stroj času pošle hráče na výpravu do světa dinosaurů. Výprava má úrovně bez konce – po každé si hráč vybere,
 * jestli vezme kořist domů, nebo půjde dál (kdo zemře, přijde o půlku). Za kořist a diamanty jsou vejce dinosaurů,
 * na kterých se dá jezdit, a vylepšení výbavy. Dinosaury kreslí Zoo + Rig (dino.txt), pod nimi je neviditelný obyčejný mob.
 */
public final class Dino implements Listener {
    static Dino I;
    private static final String WILD = "ss_dino", TAME = "ss_tame", KIND = "ss_d:", SIZE = "ss_k:";
    private static final NamespacedKey BANK = U.key("dn_bank"), OWNER = U.key("dn_owner"), LVL = U.key("dn_lvl"), RUN = U.key("dn_run"), UP = U.key("dn_up"), TOUGH = U.key("dn_tough");
    private final SquareStar pl; private final SvSurvival sv; private final Random rnd = new Random(); private final File file; private final YamlConfiguration top;
    private final Map<UUID, Ex> runs = new HashMap<>(); private final Map<UUID, LivingEntity> tame = new HashMap<>();
    private static final Map<UUID, int[]> ROAR = new HashMap<>();

    Dino(SquareStar pl, SvSurvival sv) {
        I = this; this.pl = pl; this.sv = sv; file = new File(pl.getDataFolder(), "pravek.yml"); top = YamlConfiguration.loadConfiguration(file); Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTask(pl, () -> { for (World w : Bukkit.getWorlds()) if (SvSurvival.is(w)) for (LivingEntity e : w.getLivingEntities()) added(e); });
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40, 10); Bukkit.getScheduler().runTaskTimer(pl, this::ride, 40, 1);
    }

    // ---------------- vzhled (ptá se Zoo) ----------------
    static String kind(LivingEntity m) { for (String t : m.getScoreboardTags()) if (t.startsWith(KIND)) return "d_" + t.substring(KIND.length()); return null; }
    static double size(LivingEntity m) { for (String t : m.getScoreboardTags()) if (t.startsWith(SIZE)) return Double.parseDouble(t.substring(SIZE.length())); return 1; }
    static float roar(LivingEntity m, int now) { int[] r = ROAR.get(m.getUniqueId()); return r == null || now > r[0] + r[1] ? 0 : (now - r[0]) / (float) r[1]; }
    /** hlas dinosaura: idle, roar, hurt, death, bite, step */
    static void say(LivingEntity m, String what, float vol) {
        String k = kind(m); if (k == null) return; String sp = k.startsWith("d_raptor") ? "raptor" : k.substring(2); double r = switch (what) { case "step", "bite" -> sp.equals("trex") || sp.equals("brachio") ? 36 : 22; case "hurt" -> 40; default -> sp.equals("brachio") ? 72 : sp.equals("raptor") ? 40 : 64; };
        Sound b = what.equals("step") ? null : switch (sp) { case "trex" -> Sound.ENTITY_RAVAGER_ROAR; case "trike" -> Sound.ENTITY_HOGLIN_AMBIENT; case "brachio" -> Sound.ENTITY_SNIFFER_IDLE; case "ptero" -> Sound.ENTITY_PHANTOM_AMBIENT; default -> Sound.ENTITY_FOX_SCREECH; };
        Zvuk.at(m.getLocation().add(0, m.getHeight() * .8, 0), "dino." + sp + "." + what, m.getScoreboardTags().contains(TAME) ? SoundCategory.NEUTRAL : SoundCategory.HOSTILE, vol, k.equals("d_raptor_modry") ? .86f : 1, r, b);
    }
    /** ozve se a otevře při tom tlamu */
    private static void idle(LivingEntity m, float vol) { String k = kind(m); if (k == null) return; if (!k.equals("d_trex") && !ROAR.containsKey(m.getUniqueId())) ROAR.put(m.getUniqueId(), new int[]{Bukkit.getCurrentTick(), k.equals("d_brachio") ? 64 : k.equals("d_trike") ? 16 : 18}); say(m, "idle", vol); }
    private void shout(LivingEntity m, int dur) { ROAR.put(m.getUniqueId(), new int[]{Bukkit.getCurrentTick(), dur}); say(m, "roar", 1); }

    // ---------------- divocí dinosauři ----------------
    private static void attr(LivingEntity m, Attribute a, double v) { var i = m.getAttribute(a); if (i != null) i.setBaseValue(v); }
    private LivingEntity wild(Location l, String k, int lvl) {
        boolean evil = k.startsWith("raptor") || k.equals("trex") || k.equals("ptero"); Class<? extends LivingEntity> c = switch (k) { case "trex" -> Ravager.class; case "ptero" -> Phantom.class; case "trike" -> PolarBear.class; case "brachio" -> Cow.class; default -> Husk.class; };
        double hp = switch (k) { case "trex" -> 240; case "ptero" -> 18; case "trike" -> 90; case "brachio" -> 400; case "raptor_modry" -> 34; default -> 22; } * (1 + .12 * (lvl - 1)), dmg = switch (k) { case "trex" -> 14; case "trike" -> 9; case "raptor_modry" -> 7; case "ptero" -> 5; default -> 5; } * (1 + .07 * (lvl - 1));
        LivingEntity m = l.getWorld().spawn(l, c, x -> {
            x.addScoreboardTag(WILD); x.addScoreboardTag(KIND + k); x.setInvisible(true); x.setSilent(true); x.setPersistent(false); x.setRemoveWhenFarAway(false); if (x.getEquipment() != null) x.getEquipment().clear(); x.setCanPickupItems(false);
            if (x instanceof Husk h) { h.setAdult(); h.setConversionTime(-1); } if (x instanceof Ageable a) a.setAdult(); if (x instanceof Phantom f) { f.setShouldBurnInDay(false); f.setSize(1); }
            attr(x, Attribute.MAX_HEALTH, Math.min(1000, hp)); x.setHealth(Math.min(1000, hp)); if (hp > 1000) x.getPersistentDataContainer().set(TOUGH, PersistentDataType.DOUBLE, 1000 / hp); attr(x, Attribute.ATTACK_DAMAGE, dmg); attr(x, Attribute.FOLLOW_RANGE, 64); attr(x, Attribute.STEP_HEIGHT, 1.2); attr(x, Attribute.SPAWN_REINFORCEMENTS, 0);
            switch (k) { case "trex" -> { attr(x, Attribute.SCALE, 1.55); attr(x, Attribute.MOVEMENT_SPEED, .34); attr(x, Attribute.KNOCKBACK_RESISTANCE, 1); } case "trike" -> { attr(x, Attribute.SCALE, 1.45); attr(x, Attribute.KNOCKBACK_RESISTANCE, .8); } case "brachio" -> { attr(x, Attribute.SCALE, 3); attr(x, Attribute.KNOCKBACK_RESISTANCE, 1); attr(x, Attribute.MOVEMENT_SPEED, .13); }
                case "ptero" -> attr(x, Attribute.SCALE, 1.5); default -> { attr(x, Attribute.MOVEMENT_SPEED, k.equals("raptor") ? .34 : .37); attr(x, Attribute.SCALE, .85); } } });
        if (evil && k.equals("trex")) shout(m, 44); return m;
    }
    /** místo na zemi v daném okolí, ne ve vodě */
    private Location ground(Location c, double min, double max) {
        for (int i = 0; i < 24; i++) { double a = rnd.nextDouble() * Math.PI * 2, d = min + rnd.nextDouble() * (max - min); int x = (int) Math.floor(c.getX() + Math.cos(a) * d), z = (int) Math.floor(c.getZ() + Math.sin(a) * d); World w = c.getWorld(); if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block b = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES); String n = b.getType().name(); if (b.isLiquid() || n.endsWith("_LOG") || !b.isSolid() || !b.getRelative(BlockFace.UP).isPassable() || b.getRelative(BlockFace.UP).isLiquid() || !b.getRelative(0, 2, 0).isPassable()) continue; return b.getLocation().add(.5, 1, .5); }
        return null;
    }

    // ---------------- výprava ----------------
    /** jedna výprava; může na ní být víc hráčů (první v pořadí ji vede) */
    private static final class Ex { final LinkedHashSet<UUID> team = new LinkedHashSet<>(), ready = new LinkedHashSet<>(); final Map<UUID, BossBar> bars = new HashMap<>(); int go = -1, lvl, first, have, need, t, wave, arena; String kind = ""; boolean pick, half; final List<LivingEntity> mobs = new ArrayList<>(); final List<ItemDisplay> nests = new ArrayList<>(); LivingEntity boss; Location c;
        List<Player> all() { List<Player> l = new ArrayList<>(); for (UUID u : team) { Player p = Bukkit.getPlayer(u); if (p != null && p.getWorld().getName().equals(SvSurvival.DINO)) l.add(p); } return l; }
        List<Player> alive() { List<Player> l = all(); l.removeIf(Player::isDead); return l; }
        Player near(Location a) { Player b = null; for (Player p : alive()) if (b == null || p.getLocation().distanceSquared(a) < b.getLocation().distanceSquared(a)) b = p; return b; }
        double hard() { return 1 + .55 * (Math.max(1, team.size()) - 1); } }
    private Set<Ex> trips() { return new LinkedHashSet<>(runs.values()); }
    private Location arena(World w, int i) { double a = i * 2.39996, d = 260 * Math.sqrt(i + 1); return new Location(w, Math.floor(Math.cos(a) * d) + .5, 90, Math.floor(Math.sin(a) * d) + .5); }
    private int best(Player p) { return top.getInt("top." + p.getUniqueId() + ".lvl", 0); }
    private static int price(int lvl) { return 4 + (lvl - 1) * 2; }

    private static final int MAXTEAM = 4;
    private boolean free(Player p) { return p.isOnline() && !p.isDead() && SvSurvival.is(p.getWorld()) && !p.getWorld().getName().equals(SvSurvival.DINO) && !runs.containsKey(p.getUniqueId()) && !going.contains(p.getUniqueId()) && p.getGameMode() != GameMode.SPECTATOR; }
    private void start(Player p, int lvl) { start(p, List.of(p), lvl); }
    private void start(Player lead, List<Player> who, int lvl) {
        if (!free(lead)) return; int cost = price(lvl); if (Nabytek.count(lead, "DIAMOND") < cost) { U.msg(lead, "&cNa tuhle výpravu potřebuješ &b" + cost + " diamantů&c."); lead.playSound(lead, Sound.ENTITY_VILLAGER_NO, .7f, 1); return; }
        World w = sv.world(SvSurvival.DINO); if (w == null) { U.msg(lead, "&cStroj času se nepodařilo spustit."); return; }
        Ex x = new Ex(); x.lvl = x.first = lvl; Set<Integer> used = new HashSet<>(); for (Ex o : trips()) used.add(o.arena); do x.arena = rnd.nextInt(60); while (used.contains(x.arena)); Nabytek.take(lead, "DIAMOND", cost);
        for (Player p : who) { if (!free(p)) continue; if (p.isInsideVehicle()) p.leaveVehicle(); p.closeInventory(); x.team.add(p.getUniqueId()); runs.put(p.getUniqueId(), x); settle(p, 1); p.getPersistentDataContainer().set(RUN, PersistentDataType.INTEGER, lvl);
            p.showTitle(net.kyori.adventure.title.Title.title(U.c(Lang.t(p, "&6&lPRAVĚK")), U.c(Lang.t(p, "&7před 66 miliony let…")))); p.playSound(p, Sound.BLOCK_PORTAL_TRIGGER, .6f, 1.3f); p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 70, 0, false, false, false)); p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 4, false, false, false)); }
        Location a = arena(w, x.arena); List<java.util.concurrent.CompletableFuture<?>> l = new ArrayList<>(); for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) l.add(w.getChunkAtAsync((a.getBlockX() >> 4) + dx, (a.getBlockZ() >> 4) + dz, true));
        java.util.concurrent.CompletableFuture.allOf(l.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(() -> Bukkit.getScheduler().runTaskLater(pl, () -> {
            List<Player> go = new ArrayList<>(); for (UUID u : new ArrayList<>(x.team)) { Player p = Bukkit.getPlayer(u); if (p == null || p.isDead() || runs.get(u) != x) leave(x, u); else go.add(p); } if (go.isEmpty()) return;
            hold(w, a, true); Bukkit.getScheduler().runTaskLater(pl, () -> hold(w, a, false), 300); Location g = ground(a, 0, 12); if (g == null) g = ground(a, 0, 30); if (g == null) g = ground(a, 0, 48); if (g == null) { g = a.clone(); g.setY(w.getHighestBlockYAt(a) + 1); } Location to = g; List<java.util.concurrent.CompletableFuture<Boolean>> tp = new ArrayList<>();
            for (Player p : go) { Location q = tp.isEmpty() ? null : ground(to, 1, 4); tp.add(p.teleportAsync(q == null || Math.abs(q.getY() - to.getY()) > 3 ? to : q)); }
            java.util.concurrent.CompletableFuture.allOf(tp.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> {
                for (UUID u : new ArrayList<>(x.team)) { Player p = Bukkit.getPlayer(u); if (p == null || !p.getWorld().getName().equals(SvSurvival.DINO)) leave(x, u); } if (x.team.isEmpty()) return; x.c = to;
                for (Player p : x.all()) p.playSound(p, Sound.BLOCK_PORTAL_TRAVEL, .35f, 1.4f);
                for (int i = 0; i < 2; i++) { Location b = ground(to, 26, 44); if (b != null) x.mobs.add(wild(b, i == 0 ? "brachio" : "trike", lvl)); } Location b = ground(to, 18, 34); if (b != null) x.mobs.add(wild(b, "trike", lvl)); level(x); })); }, 30));
    }

    // ---------------- pozvánka pro kamarády ----------------
    private static final class Invite { UUID lead; int lvl, t = 25; final LinkedHashSet<UUID> asked = new LinkedHashSet<>(), yes = new LinkedHashSet<>(); }
    private final Map<UUID, Invite> invites = new HashMap<>();
    /** hráči poblíž stroje času, které jde vzít s sebou */
    private List<Player> around(Player p) { List<Player> l = new ArrayList<>(); for (Player o : p.getWorld().getPlayers()) if (o != p && free(o) && !Basic.vanished.contains(o.getUniqueId()) && o.getLocation().distanceSquared(p.getLocation()) < 14 * 14) l.add(o); l.sort(Comparator.comparingDouble(o -> o.getLocation().distanceSquared(p.getLocation()))); return l.subList(0, Math.min(MAXTEAM - 1, l.size())); }
    private void crew(Player p, int lvl) {
        List<Player> l = around(p); if (l.isEmpty() || !Karty.open(pl, p, "&6&l🦖 Kdo pojede?", "&7Úroveň &f" + lvl + " &8| &b" + price(lvl) + " diamantů &7platíš jen ty", List.of(
                new Karty.Card("a_pravek", "Jedu sám", null, "&7Vyrazíš hned", () -> start(p, lvl)),
                new Karty.Card("a_clovek", "S kamarády", "&f+" + l.size(), "&7Pozve hráče kolem tebe:\n&f" + String.join(", ", l.stream().map(Player::getName).toList()) + "\n&7Dinosaurů bude víc, ale kořist dostane každý celou", () -> invite(p, lvl))), List.of(), null)) start(p, lvl);
    }
    private void invite(Player p, int lvl) {
        if (!free(p)) return; if (Nabytek.count(p, "DIAMOND") < price(lvl)) { start(p, lvl); return; } List<Player> l = around(p); if (l.isEmpty()) { U.msg(p, "&7Nikdo poblíž není. Kamarádi musí stát u Stroje času."); return; }
        Invite v = new Invite(); v.lead = p.getUniqueId(); v.lvl = lvl; invites.put(v.lead, v); U.msg(p, "&a📨 Pozvánka odeslána! &7Čekám, kdo se přidá…");
        for (Player o : l) { v.asked.add(o.getUniqueId()); o.playSound(o, Sound.EVENT_RAID_HORN, .5f, 1.4f); U.msg(o, "&6🦖 &e" + p.getName() + " &7tě zve na výpravu do pravěku! &e/pravek ano &7nebo &e/pravek ne");
            Karty.open(pl, o, "&6&l🦖 Výprava do pravěku", "&e" + p.getName() + " &7tě bere s sebou. Úroveň &f" + lvl, List.of(new Karty.Card("a_pravek", "Jdu s tebou!", null, "&7Nic tě to nestojí\n&7Věci při smrti neztratíš", () -> answer(o, true)), new Karty.Card("a_clovek", "Teď ne", null, "&7Zůstaneš tady", () -> answer(o, false))), List.of(), null); }
    }
    private void answer(Player o, boolean yes) {
        Invite v = null; for (Invite i : invites.values()) if (i.asked.contains(o.getUniqueId())) v = i; if (v == null) { U.msg(o, "&7Žádná pozvánka teď nečeká."); return; } Player p = Bukkit.getPlayer(v.lead); v.asked.remove(o.getUniqueId()); if (yes) v.yes.add(o.getUniqueId());
        if (p != null) { U.msg(p, yes ? "&a✔ &f" + o.getName() + " &ajde s tebou!" : "&c✘ &f" + o.getName() + " &7teď nemůže."); p.playSound(p, yes ? Sound.ENTITY_EXPERIENCE_ORB_PICKUP : Sound.ENTITY_VILLAGER_NO, .7f, 1.2f); } if (v.asked.isEmpty()) v.t = 0;
    }
    /** jednou za vteřinu: odpočet pozvánek */
    private void waiting() {
        for (Invite v : new ArrayList<>(invites.values())) { Player p = Bukkit.getPlayer(v.lead); if (p == null || !free(p)) { invites.remove(v.lead); continue; }
            if (v.t-- > 0) { U.bar(p, "&6🦖 Vyrážíme za &f" + (v.t + 1) + " s &8| &aPřidalo se: " + v.yes.size() + " &8| &7čekám na " + v.asked.size()); for (UUID u : v.yes) { Player o = Bukkit.getPlayer(u); if (o != null) U.bar(o, "&6🦖 Vyrážíme za &f" + (v.t + 1) + " s"); } continue; }
            invites.remove(v.lead); List<Player> l = new ArrayList<>(List.of(p)); for (UUID u : v.yes) { Player o = Bukkit.getPlayer(u); if (o != null && free(o) && o.getWorld() == p.getWorld() && o.getLocation().distanceSquared(p.getLocation()) < 40 * 40) l.add(o); }
            if (l.size() == 1) U.msg(p, "&7Nikdo se nepřidal. Na výpravu můžeš vyrazit sám."); else start(p, l, v.lvl); }
    }
    /** okolí příletu drží načtené, dokud ho nepřevezme hráč (jinak by dinosauři a hnízda neměli kde vzniknout) */
    private void hold(World w, Location a, boolean on) { for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) { int x = (a.getBlockX() >> 4) + dx, z = (a.getBlockZ() >> 4) + dz; if (on) w.addPluginChunkTicket(x, z, pl); else w.removePluginChunkTicket(x, z, pl); } }
    private void level(Ex x) {
        List<Player> ps = x.alive(); if (ps.isEmpty()) return; Player p = ps.get(0); int team = x.team.size(); double hard = x.hard(); x.ready.clear(); x.go = -1; x.pick = false; x.have = 0; x.t = 0; x.wave = 0; x.half = false; x.boss = null; x.c = p.getLocation(); int l = x.lvl; for (ItemDisplay d : x.nests) d.remove(); x.nests.clear(); for (Player q : ps) q.getPersistentDataContainer().set(RUN, PersistentDataType.INTEGER, l);
        x.kind = l % 5 == 0 ? "boss" : List.of("lov", "hnizda", "prezij").get((l % 5 - 1 + (int) (Bukkit.getCurrentTick() / 7 % 3)) % 3); String goal;
        switch (x.kind) {
            case "boss" -> { x.need = 1; Location b = ground(p.getLocation(), 18, 30); if (b == null) b = p.getLocation(); x.boss = wild(b, "trex", l); if (team > 1) tough(x.boss, hard); x.mobs.add(x.boss); goal = "&cPoraz T-Rexe!"; }
            case "hnizda" -> { x.need = 0; for (int i = 0; i < 2 + team; i++) { Location n = ground(p.getLocation(), 24, 44); if (n == null) continue; x.need++; n.getBlock().getRelative(BlockFace.DOWN).setType(Material.HAY_BLOCK);
                    x.nests.add(n.getWorld().spawn(n.clone().add(0, .45, 0), ItemDisplay.class, d -> { d.setItemStack(SvItems.item("vejce_raptor", 1)); d.setPersistent(false); d.setGlowing(true); d.setGlowColorOverride(Color.LIME); d.addScoreboardTag(WILD); d.setViewRange(2); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.1f), new Quaternionf())); }));
                    for (int k = 0; k < 1 + Math.min(2, l / 4); k++) { Location g = ground(n, 2, 6); if (g != null) x.mobs.add(wild(g, "raptor", l)); } }
                if (x.need == 0) { x.kind = "lov"; x.need = 5; goal = "&fUlov 5 dinosaurů"; } else goal = "&aNajdi " + x.need + (x.need < 5 ? " vejce" : " vajec") + " v hnízdech"; }
            case "prezij" -> { x.need = 45 + Math.min(75, l * 4); goal = "&ePřežij " + x.need + " sekund"; }
            default -> { x.need = (int) Math.round(Math.min(20, 4 + l / 2) * hard); goal = "&fUlov " + x.need + " " + (x.need < 5 ? "dinosaury" : "dinosaurů"); } }
        for (Player q : ps) { U.title(q, "&6&lÚROVEŇ " + l, goal); q.playSound(q, Sound.EVENT_RAID_HORN, .7f, 1.2f); bar(q, x); }
    }
    /** na víc hráčů má T-Rex víc životů (přes strop hry se počítá menším zraněním) */
    private static void tough(LivingEntity m, double k) { double old = m.getPersistentDataContainer().getOrDefault(TOUGH, PersistentDataType.DOUBLE, 1.0); m.getPersistentDataContainer().set(TOUGH, PersistentDataType.DOUBLE, old / k); }
    private void bar(Player p, Ex x) {
        String t = "&6&lÚroveň " + x.lvl + " &8| "; double v;
        switch (x.kind) { case "boss" -> { t += "&c🦖 T-Rex"; v = x.boss == null || x.boss.isDead() ? 0 : x.boss.getHealth() / Objects.requireNonNull(x.boss.getAttribute(Attribute.MAX_HEALTH)).getValue(); }
            case "hnizda" -> { ItemDisplay n = null; double d = 1e9; for (ItemDisplay q : x.nests) if (q.isValid() && q.getLocation().distanceSquared(p.getLocation()) < d) { d = q.getLocation().distanceSquared(p.getLocation()); n = q; } t += "&a🥚 Vejce " + x.have + "/" + x.need + (n == null ? "" : " &8| &f" + arrow(p, n.getLocation()) + " " + (int) Math.sqrt(d) + " m"); v = x.have / (double) x.need; }
            case "prezij" -> { t += "&e⏱ Přežij ještě &f" + Math.max(0, x.need - x.t / 20) + " s"; v = Math.min(1, x.t / 20.0 / x.need); } default -> { t += "&f🗡 Uloveno " + x.have + "/" + x.need; v = x.have / (double) x.need; } }
        if (x.pick) { t = "&a&lÚroveň " + x.lvl + " hotová! &7Vyber si: &e/pravek"; if (x.go > 0) t = "&a&lDalší úroveň za " + (x.go / 20 + 1) + " s &8| &7jdou dál: &f" + x.ready.size() + "/" + x.team.size(); v = 1; }
        BossBar bar = x.bars.computeIfAbsent(p.getUniqueId(), u -> { BossBar q = Bukkit.createBossBar(" ", BarColor.YELLOW, BarStyle.SEGMENTED_10); q.addPlayer(p); return q; }); if (x.team.size() > 1) t += " &8| &b👥 " + x.alive().size() + "/" + x.team.size();
        bar.setTitle(Lang.t(p, t).replace("&", "§")); bar.setProgress(Math.max(0, Math.min(1, v))); bar.setColor(x.pick ? BarColor.GREEN : x.kind.equals("boss") ? BarColor.RED : BarColor.YELLOW);
    }
    private static String arrow(Player p, Location to) { double a = Math.toDegrees(Math.atan2(-(to.getX() - p.getX()), to.getZ() - p.getZ())) - p.getYaw(); return "⬆⬈➡⬊⬇⬋⬅⬉".substring((int) (Math.floorMod(Math.round(a / 45), 8)), (int) (Math.floorMod(Math.round(a / 45), 8)) + 1); }

    private int beat;
    private void tick() {
        ROAR.values().removeIf(r -> Bukkit.getCurrentTick() > r[0] + r[1]); follow(); if ((beat ^= 1) == 0) waiting();
        for (Ex x : trips()) { if (x.c == null) continue; for (UUID u : new ArrayList<>(x.team)) { Player q = Bukkit.getPlayer(u); if (q == null || !q.getWorld().getName().equals(SvSurvival.DINO)) leave(x, u); } List<Player> ps = x.alive(); if (ps.isEmpty()) continue;
            x.mobs.removeIf(m -> !m.isValid()); if (x.pick) { if (x.go > 0 && (x.go -= 10) <= 0 || !x.ready.isEmpty() && x.ready.containsAll(x.team)) { x.lvl++; level(x); } else for (Player q : ps) bar(q, x); continue; } x.t += 10; int evil = 0;
            for (LivingEntity m : new ArrayList<>(x.mobs)) { String k = kind(m); if (k == null) continue; Player p = x.near(m.getLocation()); if (p == null) continue; if (Park.asleep(m)) { if (m instanceof Monster || m instanceof Phantom) evil++; continue; } double d = m.getLocation().distance(p.getLocation()); boolean bad = m instanceof Monster || m instanceof Phantom; if (rnd.nextInt(24) == 0) idle(m, .8f);
                if (!bad) continue; evil++; if (d > 70) { Location g = ground(p.getLocation(), 20, 30); if (g != null) m.teleport(g); continue; } if (m instanceof Mob b && p.getGameMode() == GameMode.SURVIVAL && (!(b.getTarget() instanceof Player t) || !ps.contains(t) || t.getLocation().distanceSquared(m.getLocation()) > (d + 6) * (d + 6))) b.setTarget(p);
                if (k.startsWith("d_raptor") && d > 3.5 && d < 9 && m.isOnGround() && rnd.nextInt(5) == 0) { Vector v = p.getLocation().toVector().subtract(m.getLocation().toVector()).setY(0).normalize().multiply(.75); m.setVelocity(v.setY(.42)); ROAR.put(m.getUniqueId(), new int[]{Bukkit.getCurrentTick(), 16}); say(m, "roar", .7f); }
                if (m == x.boss) boss(ps, x, d); }
            int cap = switch (x.kind) { case "boss" -> x.half ? 2 : 0; case "prezij" -> 3 + Math.min(6, x.lvl / 3); case "hnizda" -> 3 + Math.min(4, x.lvl / 4); default -> 3 + Math.min(5, x.lvl / 3); }; cap = (int) Math.round(cap * x.hard()); Player any = ps.get(rnd.nextInt(ps.size()));
            if (x.t > 60 && (x.wave -= 10) <= 0 && evil < cap + (x.kind.equals("boss") ? 1 : 0)) { x.wave = (int) (50 / x.hard()); Location g = ground(any.getLocation(), 14, 24); if (g != null) { String k = x.lvl >= 4 && rnd.nextInt(5) == 0 ? "ptero" : x.lvl >= 3 && rnd.nextInt(3) == 0 ? "raptor_modry" : "raptor"; if (k.equals("ptero")) g.add(0, 12, 0); x.mobs.add(wild(g, k, x.lvl)); } }
            for (Player p : ps) for (ItemDisplay n : new ArrayList<>(x.nests)) if (n.isValid() && n.getLocation().distanceSquared(p.getLocation()) < 7) { x.have++; n.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, n.getLocation(), 20, .4, .4, .4); n.remove(); for (Player q : ps) { q.playSound(q, Sound.ENTITY_ITEM_PICKUP, 1, .7f); U.bar(q, "&a🥚 Vejce " + x.have + "/" + x.need); } }
            for (ItemDisplay n : x.nests) if (n.isValid()) { n.setInterpolationDelay(0); n.setInterpolationDuration(10); double q = x.t * .045; n.setTransformation(new Transformation(new Vector3f(0, .12f + .10f * (float) Math.sin(q * 2), 0), new Quaternionf().rotateY((float) (q % (Math.PI * 2))).rotateZ(.14f * (float) Math.sin(q * 3)), new Vector3f(1.1f), new Quaternionf())); }
            x.nests.removeIf(n -> !n.isValid());
            boolean done = switch (x.kind) { case "boss" -> x.boss == null || x.boss.isDead() || !x.boss.isValid(); case "prezij" -> x.t / 20 >= x.need; default -> x.have >= x.need; }; if (done) finish(x); else for (Player p : ps) bar(p, x); }
        World w = Bukkit.getWorld(SvSurvival.DINO); if (w != null) for (Player p : w.getPlayers()) if (!runs.containsKey(p.getUniqueId()) && !p.isDead() && p.getGameMode() == GameMode.SURVIVAL && p.getTicksLived() > 20) home(p, .5);   // odpojil se uprostřed výpravy, nebo restart
    }
    private void boss(List<Player> ps, Ex x, double d) {
        LivingEntity m = x.boss; double hp = m.getHealth() / m.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (hp < .5 && !x.half) { x.half = true; for (Player p : ps) U.title(p, "", "&cT-Rex přivolal smečku!"); shout(m, 44); for (int i = 0; i < (int) Math.round((2 + x.lvl / 10) * x.hard()); i++) { Location g = ground(m.getLocation(), 4, 9); if (g != null) x.mobs.add(wild(g, "raptor_modry", x.lvl)); } return; }
        if (x.t % (hp < .5 ? 110 : 160) != 0 || d > 22) return; shout(m, 40); Location l = m.getLocation(); double dmg = 6 * (1 + .06 * (x.lvl - 1));   // řev → dupnutí s tlakovou vlnou (dá se přeskočit)
        for (int k = 0; k < 9; k++) { int r = k + 2; Bukkit.getScheduler().runTaskLater(pl, () -> { if (!m.isValid()) return; Location c = m.getLocation(); if (r == 2) c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, .6f); for (int a = 0; a < 24; a++) { double q = a * Math.PI / 12; c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(q) * r, .15, Math.sin(q) * r), 3, .2, .05, .2, Material.DIRT.createBlockData()); }
            for (Player p : x.alive()) { double e = p.getLocation().distance(c); if (Math.abs(e - r) < 1 && p.isOnGround()) { p.damage(dmg, m); p.setVelocity(p.getLocation().toVector().subtract(c.toVector()).setY(0).normalize().multiply(.7).setY(.55)); } } }, 22 + k * 2); }
    }
    /** vzorek ze spícího dinosaura */
    /** ochočení: spícího divokého dinosaura krmíš tím, co má rád; po posledním soustu ho máš ve vejci */
    private final Map<UUID, int[]> fed = new HashMap<>();
    private static final Set<Material> MEAT = Set.of(Material.BEEF, Material.PORKCHOP, Material.CHICKEN, Material.MUTTON, Material.RABBIT), FISH = Set.of(Material.COD, Material.SALMON, Material.TROPICAL_FISH), GREEN = Set.of(Material.WHEAT, Material.SWEET_BERRIES, Material.APPLE, Material.CARROT, Material.FERN, Material.LARGE_FERN, Material.MELON_SLICE);
    boolean lure(Player p, LivingEntity m) {
        ItemStack h = p.getInventory().getItemInMainHand(); Material t = h.getType(); if (m.getScoreboardTags().contains(TAME) || h.isEmpty() || SvItems.id(h) != null || !MEAT.contains(t) && !FISH.contains(t) && !GREEN.contains(t)) return false; String k = kind(m), g = k.startsWith("d_raptor") ? "raptor" : k.substring(2);
        if (g.equals("brachio")) { U.bar(p, "&7Brachiosaurus je na ochočení moc velký"); return true; } Set<Material> likes = g.equals("ptero") ? FISH : g.equals("trike") ? GREEN : MEAT; int need = switch (g) { case "raptor" -> 8; case "ptero" -> 14; case "trike" -> 16; default -> 32; };
        if (!likes.contains(t)) { U.bar(p, "&eTohle mu nechutná. &7Dej mu " + (likes == FISH ? "&frybu" : likes == GREEN ? "&fpšenici, jablko, mrkev nebo bobule" : "&fsyrové maso")); return true; }
        int[] f = fed.computeIfAbsent(m.getUniqueId(), u -> new int[1]); f[0]++; if (p.getGameMode() != GameMode.CREATIVE) h.setAmount(h.getAmount() - 1); p.swingMainHand(); Location l = m.getLocation().add(0, .7, 0); m.getWorld().playSound(l, Sound.ENTITY_GENERIC_EAT, 1, g.equals("trex") ? .6f : 1); m.getWorld().spawnParticle(Particle.ITEM, l, 8, .25, .2, .25, .05, new ItemStack(t));
        int bars = 10 * f[0] / need; U.bar(p, "&d❤ Důvěra &a" + "▌".repeat(bars) + "&8" + "▌".repeat(10 - bars) + " &7" + f[0] + "/" + need); if (f[0] < need) return true;
        fed.remove(m.getUniqueId()); m.getWorld().spawnParticle(Particle.HEART, l, 14, .7, .6, .7); m.getWorld().playSound(l, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.3f); give(p, SvItems.item("vejce_" + g, 1)); say(m, "idle", 1); U.title(p, "&a&lOchočeno!", "&7Dinosaurus se schoval do vejce. Doma ho vylíhni."); p.sendMessage(U.c("&a🦖 Ochočil sis dinosaura! &7Vejce máš v inventáři."));
        for (Ex x : trips()) if (x.mobs.contains(m) && x.kind.equals("lov") && !x.pick) x.have++; m.getWorld().spawnParticle(Particle.POOF, l, 30, .8, .6, .8, .03); m.remove(); return true;
    }
    void sample(Player p, LivingEntity m) {
        Ex x = runs.get(p.getUniqueId()); if (x == null || !x.mobs.contains(m)) { give(p, SvItems.item("supina", 1)); U.bar(p, "&a🧬 Vzorek odebrán: &f1× šupina"); return; } int[] b = bank(p); b[0]++; p.getPersistentDataContainer().set(BANK, PersistentDataType.INTEGER_ARRAY, b); String k = kind(m); boolean small = k.startsWith("d_raptor") || k.equals("d_ptero"); U.bar(p, "&a🧬 Vzorek odebrán: &6+1 jantar" + (small ? " &7a dinosaurus je odchycený" : ""));
        if (!small) return; m.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, m.getLocation().add(0, .5, 0), 16, .5, .4, .5); if (x.kind.equals("lov") && !x.pick) { x.have++; for (Player o : x.all()) o.playSound(o, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .7f, 1.3f); } Bukkit.getScheduler().runTaskLater(pl, () -> { if (m.isValid()) { m.getWorld().spawnParticle(Particle.POOF, m.getLocation().add(0, .4, 0), 14, .5, .3, .5, .02); m.remove(); } }, 14);
    }
    private int[] bank(Player p) { int[] b = p.getPersistentDataContainer().get(BANK, PersistentDataType.INTEGER_ARRAY); return b == null || b.length != 4 ? new int[4] : b; }
    private void finish(Ex x) {
        x.pick = true; x.ready.clear(); x.go = -1; for (LivingEntity m : new ArrayList<>(x.mobs)) if (m instanceof Monster || m instanceof Phantom) { m.getWorld().spawnParticle(Particle.POOF, m.getLocation().add(0, .8, 0), 12, .4, .5, .4, .02); m.remove(); }
        for (Player p : x.alive()) reward(p, x);
    }
    private void reward(Player p, Ex x) {
        int deep = x.lvl - x.first; double k = 1 + .15 * deep; int[] b = bank(p); int ja = (int) Math.round((1 + x.lvl / 4.0) * k), su = (int) Math.round((2 + x.lvl / 3.0) * k), zu = x.kind.equals("boss") ? 1 + x.lvl / 20 : 0, mi = (int) Math.round((10 + x.lvl * 3) * k); b[0] += ja; b[1] += su; b[2] += zu; b[3] += mi; p.getPersistentDataContainer().set(BANK, PersistentDataType.INTEGER_ARRAY, b);
        boolean rec = x.lvl > best(p) && x.first <= best(p) + 1; if (rec) { UUID u = p.getUniqueId(); top.set("top." + u + ".lvl", x.lvl); top.set("top." + u + ".name", p.getName()); try { top.save(file); } catch (Exception ignored) { } }
        p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + 10)); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1.1f); p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, .5, .8, .5, .25);
        if (zu > 0 && Math.random() < .4) { give(p, SvItems.item("trim_dino", 1)); U.msg(p, "&a🦖 T-Rex střežil &lDinosauří vzor&a na brnění!"); }
        U.title(p, "&a&lHOTOVO!", (rec ? "&6★ Nový rekord: úroveň " + x.lvl + " " : "") + "&7+" + ja + " jantar, +" + su + " šupin" + (zu > 0 ? ", +" + zu + " zub" : "")); bar(p, x); Bukkit.getScheduler().runTaskLater(pl, () -> choose(p), 35);
    }
    private static String loot(int[] b) { return "&6" + b[0] + "× jantar  &a" + b[1] + "× šupina" + (b[2] > 0 ? "  &c" + b[2] + "× zub" : "") + "  &e" + b[3] + " mincí"; }
    /** po úrovni: riskovat dál, nebo domů */
    private void choose(Player p) {
        Ex x = runs.get(p.getUniqueId()); if (x == null || !x.pick || !p.isOnline() || p.isDead()) return; int n = x.lvl + 1; int[] b = bank(p);
        boolean ok = Karty.open(pl, p, "&6&l🦖 Úroveň " + x.lvl + " hotová", "&7Tvoje kořist: " + loot(b), List.of(
                new Karty.Card(n % 5 == 0 ? "a_pravek" : "a_krmeni", n % 5 == 0 ? "Jdu na T-Rexe!" : "Pokračovat", "&fÚroveň " + n, "&7Další úroveň je těžší, ale kořist roste\n&cKdyž zemřeš, přijdeš o půlku", () -> next(p)),
                new Karty.Card("a_vejce", "Vzít kořist domů", null, "&7Dostaneš úplně všechno a vrátíš se domů", () -> { if (runs.containsKey(p.getUniqueId())) home(p, 1); })), x.team.size() > 1 ? List.of("&b👥 Je vás " + x.team.size() + ". &7Kdo jde domů, ostatním výpravu neskončí.", "&8Okno jde znovu otevřít příkazem /pravek") : List.of("&8Okno jde znovu otevřít příkazem /pravek"), null);
        if (!ok) { U.msg(p, "&aÚroveň hotová! &7Kořist: " + loot(b)); U.msg(p, "&e/pravek dal &7= další úroveň, &e/pravek domu &7= domů s kořistí"); }
    }
    /** další úroveň začne, až budou chtít všichni, nebo 20 s po prvním */
    private void next(Player p) {
        Ex x = runs.get(p.getUniqueId()); if (x == null || !x.pick || !x.ready.add(p.getUniqueId())) return; if (x.ready.containsAll(x.team)) { x.lvl++; level(x); return; }
        if (x.go < 0) x.go = 400; for (Player o : x.all()) U.msg(o, "&a✔ &f" + p.getName() + " &7jde dál &8(" + x.ready.size() + "/" + x.team.size() + ")");
    }
    /** jeden hráč opouští výpravu; když odejde poslední, výprava končí */
    private void leave(Ex x, UUID u) {
        runs.remove(u, x); x.team.remove(u); x.ready.remove(u); BossBar b = x.bars.remove(u); if (b != null) b.removeAll(); if (x.team.isEmpty()) { end(x); return; }
        String n = Bukkit.getOfflinePlayer(u).getName(); for (Player o : x.all()) U.msg(o, "&7👥 &f" + n + " &7už na výpravě není. Zbývá vás &f" + x.team.size());
    }
    private void end(Ex x) { for (UUID u : x.team) runs.remove(u, x); x.team.clear(); for (BossBar b : x.bars.values()) b.removeAll(); x.bars.clear(); for (LivingEntity m : x.mobs) m.remove(); x.mobs.clear(); for (ItemDisplay d : x.nests) d.remove(); x.nests.clear(); }
    /** vyplatí kořist (part = 1 celou, 0,5 půlku) */
    private void settle(Player p, double part) {
        p.getPersistentDataContainer().remove(RUN); int[] b = bank(p); p.getPersistentDataContainer().remove(BANK); if (b[0] + b[1] + b[2] + b[3] == 0) return; for (int i = 0; i < 4; i++) b[i] = (int) Math.ceil(b[i] * part);
        int i = 0; for (String id : new String[]{"jantar", "supina", "zub"}) { for (int n = b[i++]; n > 0; n -= 64) give(p, SvItems.item(id, Math.min(64, n))); } if (b[3] > 0 && pl.coins != null) pl.coins.add(p, b[3], "Pravěk");
        U.msg(p, (part < 1 ? "&eZ výpravy ti zbyla půlka kořisti: " : "&a🎒 Kořist z pravěku: ") + loot(b)); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, .8f, 1.2f);
    }
    private static void give(Player p, ItemStack it) { for (ItemStack x : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), x); }
    private final Set<UUID> going = new HashSet<>();
    private void home(Player p, double part) {
        Ex x = runs.get(p.getUniqueId()); if (x != null) leave(x, p.getUniqueId()); if (!going.add(p.getUniqueId())) return; if (p.isInsideVehicle()) p.leaveVehicle(); Location h = sv.life.home(p); if (h == null) h = sv.world(SvSurvival.SURV).getSpawnLocation(); Location to = h; p.playSound(p, Sound.BLOCK_PORTAL_TRIGGER, .5f, 1.6f);
        to.getWorld().getChunkAtAsync(to).thenRun(() -> Bukkit.getScheduler().runTask(pl, () -> { if (!p.isOnline()) { going.remove(p.getUniqueId()); return; } p.setFallDistance(0); p.teleportAsync(SvSurvival.safe(to)).thenAccept(ok -> Bukkit.getScheduler().runTask(pl, () -> { going.remove(p.getUniqueId()); if (ok && p.isOnline()) settle(p, part); })); }));
    }
    @EventHandler public void died(PlayerDeathEvent e) { Ex x = runs.get(e.getEntity().getUniqueId()); if (x == null) return; leave(x, e.getEntity().getUniqueId()); e.setKeepInventory(true); e.getDrops().clear(); e.setKeepLevel(true); e.setDroppedExp(0); U.msg(e.getEntity(), "&c☠ Dinosauři tě dostali na úrovni " + x.lvl + ". Věci ti zůstaly, ale půlka kořisti je pryč."); }
    @EventHandler(priority = EventPriority.MONITOR) public void respawn(PlayerRespawnEvent e) { Player p = e.getPlayer(); if (p.getPersistentDataContainer().has(RUN)) Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) settle(p, .5); }, 20); }
    @EventHandler public void quit(PlayerQuitEvent e) { Ex x = runs.get(e.getPlayer().getUniqueId()); if (x != null) leave(x, e.getPlayer().getUniqueId()); going.remove(e.getPlayer().getUniqueId()); invites.remove(e.getPlayer().getUniqueId()); for (Invite v : invites.values()) { v.asked.remove(e.getPlayer().getUniqueId()); v.yes.remove(e.getPlayer().getUniqueId()); } }
    @EventHandler public void portal(PlayerPortalEvent e) { if (e.getFrom().getWorld().getName().equals(SvSurvival.DINO)) e.setCancelled(true); }
    /** ve světě dinosaurů patří mobové jen výpravám */
    @EventHandler(ignoreCancelled = true) public void spawn(CreatureSpawnEvent e) { if (e.getLocation().getWorld().getName().equals(SvSurvival.DINO) && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM) e.setCancelled(true); }

    // ---------------- boj ----------------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void dmg(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity m)) return;
        if (e.getEntity() instanceof Player p) { int s = 0; for (ItemStack a : p.getInventory().getArmorContents()) s += up(a); if (s > 0 && e.getCause() != EntityDamageEvent.DamageCause.VOID && e.getCause() != EntityDamageEvent.DamageCause.KILL && SvSurvival.is(p.getWorld())) e.setDamage(e.getDamage() * (1 - Math.min(.5, s * .012)));
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL && p.getVehicle() != null && tame.containsKey(p.getVehicle().getUniqueId())) e.setCancelled(true); }
        Double t = m.getPersistentDataContainer().get(TOUGH, PersistentDataType.DOUBLE); if (t != null) e.setDamage(e.getDamage() * t);
        if (m.getScoreboardTags().contains(TAME)) {
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL || e.getCause() == EntityDamageEvent.DamageCause.SUFFOCATION || e.getCause() == EntityDamageEvent.DamageCause.DROWNING) { e.setCancelled(true); return; }
            if (e.getFinalDamage() >= m.getHealth() && e.getCause() != EntityDamageEvent.DamageCause.KILL) { e.setCancelled(true); Player o = owner(m); ItemStack egg = pack(m); if (o != null) { give(o, egg); U.msg(o, "&eTvůj dinosaurus byl na pokraji sil a schoval se do vejce."); } else m.getWorld().dropItem(m.getLocation(), egg); } }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void hit(EntityDamageByEntityEvent e) {
        Player p = e.getDamager() instanceof Player a ? a : e.getDamager() instanceof Projectile q && q.getShooter() instanceof Player a ? a : null; if (p == null) return;
        if (e.getEntity() instanceof Player o && o != p && runs.get(p.getUniqueId()) != null && runs.get(p.getUniqueId()) == runs.get(o.getUniqueId())) { e.setCancelled(true); return; }   // spolubojovníci se nezraní
        if (e.getEntity().getScoreboardTags().contains(TAME)) { e.setCancelled(true); return; }
        int u = up(p.getInventory().getItemInMainHand()); if (u > 0 && SvSurvival.is(p.getWorld())) e.setDamage(e.getDamage() * (1 + .06 * u));
    }
    @EventHandler(priority = EventPriority.HIGH) public void death(EntityDeathEvent e) {
        LivingEntity m = e.getEntity(); if (!m.getScoreboardTags().contains(WILD)) return; e.getDrops().clear(); String k = kind(m); boolean big = "d_trex".equals(k); e.setDroppedExp(big ? 120 : 8); say(m, "death", 1);
        if (rnd.nextInt(100) < (big ? 100 : "d_brachio".equals(k) ? 100 : 30)) e.getDrops().add(SvItems.item("supina", big ? 6 : "d_brachio".equals(k) ? 4 : 1));
        for (Ex x : trips()) if (x.mobs.contains(m)) { if (x.kind.equals("lov") && !x.pick) { x.have++; for (Player p : x.all()) p.playSound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .7f, 1.3f); } }
    }

    // ---------------- ochočení dinosauři ----------------
    private static double speed(String k) { return switch (k) { case "d_trike" -> .30; case "d_trex" -> .38; case "d_ptero" -> .62; default -> .46; }; }
    private static double bite(String k) { return switch (k) { case "d_trike" -> 9; case "d_trex" -> 16; case "d_ptero" -> 6; default -> 7; }; }
    private void added(Entity e) { if (e instanceof LivingEntity m && m.getScoreboardTags().contains(TAME)) { tame.put(m.getUniqueId(), m); if (m instanceof Mob b) Bukkit.getMobGoals().removeAllGoals(b); } }
    @EventHandler public void add(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) { added(e.getEntity()); }
    @EventHandler public void gone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent e) { fed.remove(e.getEntity().getUniqueId()); tame.remove(e.getEntity().getUniqueId()); ROAR.remove(e.getEntity().getUniqueId()); }
    private static String own(LivingEntity m) { return m.getPersistentDataContainer().get(OWNER, PersistentDataType.STRING); }
    private static Player owner(LivingEntity m) { String s = own(m); return s == null ? null : Bukkit.getPlayer(UUID.fromString(s)); }
    private static int lvl(LivingEntity m) { return m.getPersistentDataContainer().getOrDefault(LVL, PersistentDataType.INTEGER, 1); }
    private LivingEntity hatch(Location l, String k, Player p, int lvl) {
        return l.getWorld().spawn(l, Cow.class, x -> { x.addScoreboardTag(TAME); x.addScoreboardTag(KIND + k); x.setInvisible(true); x.setSilent(true); x.setAdult(); x.setAgeLock(true); x.setBreed(false); x.setRemoveWhenFarAway(false); x.setPersistent(true); x.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, p.getUniqueId().toString());
            attr(x, Attribute.SCALE, switch (k) { case "trike" -> 1.45; case "trex" -> 2.15; case "ptero" -> .62; default -> 1.02; }); attr(x, Attribute.STEP_HEIGHT, 1.3); attr(x, Attribute.MOVEMENT_SPEED, .32); attr(x, Attribute.KNOCKBACK_RESISTANCE, 1); stats(x, lvl); });
    }
    private static void stats(LivingEntity x, int lvl) { x.getPersistentDataContainer().set(LVL, PersistentDataType.INTEGER, lvl); String k = kind(x); double hp = ("d_trex".equals(k) ? 120 : "d_trike".equals(k) ? 80 : 40) * (1 + .15 * (lvl - 1)); attr(x, Attribute.MAX_HEALTH, hp); x.setHealth(hp); }
    private ItemStack pack(LivingEntity m) {
        ItemStack it = SvItems.item("vejce_" + Objects.requireNonNull(kind(m)).substring(2), 1); int l = lvl(m); var q = it.getItemMeta(); q.getPersistentDataContainer().set(LVL, PersistentDataType.INTEGER, l); if (l > 1) { var lore = new ArrayList<>(Objects.requireNonNull(q.lore())); lore.add(U.c("&bÚroveň dinosaura: &f" + l)); q.lore(lore); } it.setItemMeta(q);
        m.getWorld().spawnParticle(Particle.POOF, m.getLocation().add(0, .6, 0), 25, .6, .6, .6, .03); m.getWorld().playSound(m.getLocation(), Sound.ENTITY_CHICKEN_EGG, 1, .6f); m.eject(); m.remove(); return it;
    }
    @EventHandler(priority = EventPriority.HIGH) public void egg(PlayerInteractEvent e) {
        String id = SvItems.id(e.getItem()); if (id == null || !id.startsWith("vejce_") || e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) return; e.setCancelled(true); Player p = e.getPlayer(); if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getBlockFace() != BlockFace.UP) { U.bar(p, "&7Klikni na zem a vejce se vylíhne"); return; }
        if (!SvSurvival.is(p.getWorld())) return; Location l = e.getClickedBlock().getLocation().add(.5, 1, .5); String k = id.substring(6); int need = k.equals("trex") ? 4 : k.equals("trike") ? 3 : 2; for (int y = 0; y < need; y++) if (!l.clone().add(0, y, 0).getBlock().isPassable()) { U.bar(p, "&cTady je málo místa"); return; }
        long mine = tame.values().stream().filter(m -> p.getUniqueId().toString().equals(own(m))).count(); if (mine >= 4) { U.bar(p, "&cVenku můžeš mít nejvýš 4 dinosaury najednou"); return; }
        ItemStack h = e.getItem(); int lv = h.getItemMeta().getPersistentDataContainer().getOrDefault(LVL, PersistentDataType.INTEGER, 1); ItemStack one = h.asOne(); h.setAmount(h.getAmount() - 1); p.swingMainHand();
        ItemDisplay d = l.getWorld().spawn(l.clone().add(0, .5, 0), ItemDisplay.class, x -> { x.setItemStack(one); x.setPersistent(false); x.addScoreboardTag(WILD); });
        int[] t = {0}; Bukkit.getScheduler().runTaskTimer(pl, q -> { t[0] += 3; float a = (float) Math.sin(t[0] * 1.1) * (.06f + t[0] * .006f); if (d.isValid()) { d.setInterpolationDuration(3); d.setInterpolationDelay(0); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(a), new Vector3f(1 + t[0] * .006f), new Quaternionf())); } if (t[0] % 9 == 0) l.getWorld().playSound(l, Sound.ENTITY_TURTLE_EGG_CRACK, 1, .8f + t[0] * .01f);
            if (t[0] < 45) return; q.cancel(); d.remove(); l.getWorld().playSound(l, Sound.ENTITY_TURTLE_EGG_HATCH, 1, .7f); l.getWorld().spawnParticle(Particle.ITEM, l.clone().add(0, .6, 0), 30, .3, .3, .3, .1, one); LivingEntity m = hatch(l, k, p, lv); Bukkit.getScheduler().runTaskLater(pl, () -> { if (m.isValid()) shout(m, 36); }, 12); if (p.isOnline()) U.msg(p, "&a🦖 Vylíhl se! &7Pravý klik = nasedneš, &fShift + klik &7= zpátky do vejce, &flevý klik v sedle &7= útok"); }, 3, 3);
    }
    @EventHandler(priority = EventPriority.LOW) public void mount(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof LivingEntity m) || !m.getScoreboardTags().contains(TAME)) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer();
        if (!p.getUniqueId().toString().equals(own(m))) { U.bar(p, "&7Tenhle dinosaurus poslouchá jen svého pána"); return; }
        if (p.isSneaking()) { give(p, pack(m)); return; } if (p.isInsideVehicle()) return; m.addPassenger(p); idle(m, .7f); U.bar(p, "d_ptero".equals(kind(m)) ? "&fW &7= letíš, kam se díváš  &8•  &fmezerník &7= nahoru  &8•  &fShift &7= dolů ze sedla" : "&fWASD &7= jízda  &8•  &fmezerník &7= skok  &8•  &flevý klik &7= útok");
    }
    @EventHandler public void off(EntityDismountEvent e) { if (e.getEntity() instanceof Player p && e.getDismounted() instanceof LivingEntity m && m.getScoreboardTags().contains(TAME)) { m.setGravity(true); if (!m.isOnGround()) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 140, 0, false, false, true)); } }
    private void ride() {
        for (LivingEntity m : tame.values()) { Player p = null; for (Entity q : m.getPassengers()) if (q instanceof Player a) p = a; if (p == null || !m.isValid()) continue; String k = kind(m); if (k == null) continue;
            var in = p.getCurrentInput(); float yaw = p.getYaw(); m.setRotation(yaw, 0); m.setBodyYaw(yaw); double sp = speed(k) * (1 + .03 * (lvl(m) - 1)); Vector f = new Vector(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))), s = new Vector(f.getZ(), 0, -f.getX()); double fw = in.isForward() ? 1 : in.isBackward() ? -.4 : 0, sd = in.isLeft() ? .5 : in.isRight() ? -.5 : 0; Vector v = f.multiply(fw).add(s.multiply(sd)).multiply(sp);
            if (k.equals("d_ptero") && (!m.isOnGround() || in.isJump())) { m.setGravity(false); double y = in.isJump() ? .35 : fw > 0 ? -Math.sin(Math.toRadians(p.getPitch())) * sp : -.05; if (m.getY() > m.getWorld().getMaxHeight() - 8) y = Math.min(0, y); m.setVelocity(v.setY(y)); m.setFallDistance(0); continue; }
            m.setGravity(true); double y = m.getVelocity().getY(); if (m.isInWater()) y = in.isJump() ? .22 : .04; else if (in.isJump() && m.isOnGround()) y = k.equals("d_trex") || k.equals("d_trike") ? .52 : .66; m.setVelocity(v.setY(y)); m.setFallDistance(0); }
    }
    private void follow() {
        for (LivingEntity m : new ArrayList<>(tame.values())) { if (!m.isValid() || !(m instanceof Mob b)) continue; if (rnd.nextInt(60) == 0) idle(m, .6f); if (m.getPassengers().stream().anyMatch(q -> q instanceof Player)) continue; Player p = owner(m); if (p == null || p.getWorld() != m.getWorld()) { b.getPathfinder().stopPathfinding(); continue; }
            double d = p.getLocation().distance(m.getLocation()); if (d > 6 && d < 40 && !p.isInsideVehicle()) b.getPathfinder().moveTo(p, d > 14 ? 1.5 : 1.1); else if (d < 5) b.getPathfinder().stopPathfinding(); if (m.getHealth() < m.getAttribute(Attribute.MAX_HEALTH).getValue()) m.setHealth(Math.min(m.getAttribute(Attribute.MAX_HEALTH).getValue(), m.getHealth() + .25)); }
    }
    private final Map<UUID, Integer> bit = new HashMap<>();
    @EventHandler public void swing(PlayerAnimationEvent e) {
        Player p = e.getPlayer(); if (!(p.getVehicle() instanceof LivingEntity m) || !tame.containsKey(m.getUniqueId())) return; int now = Bukkit.getCurrentTick(); if (now - bit.getOrDefault(p.getUniqueId(), -99) < 13) return; bit.put(p.getUniqueId(), now); String k = kind(m); if (k == null) return; sv.zoo.attack(m); double r = k.equals("d_trex") ? 5.5 : 4.2, dmg = bite(k) * (1 + .1 * (lvl(m) - 1));
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (!m.isValid() || !p.isOnline()) return; Vector dir = p.getLocation().getDirection().setY(0).normalize(); Location c = m.getLocation(); SvArms.casting = true; try { for (Entity q : m.getNearbyEntities(r, 3, r)) if (q instanceof LivingEntity t && q != p && !(q instanceof Player) && !(q instanceof ArmorStand) && !q.getScoreboardTags().contains(TAME) && !(q instanceof Tameable a && a.isTamed()) && !(q instanceof Villager) && !(q instanceof WanderingTrader)) {
                Vector to = t.getLocation().toVector().subtract(c.toVector()).setY(0); if (to.lengthSquared() > .1 && to.normalize().dot(dir) < .35) continue; if (!(t instanceof Enemy) && sv.life.denied(p, t.getLocation())) continue; t.damage(dmg, p); t.setVelocity(t.getVelocity().add(dir.clone().multiply(.5).setY(.25))); } } finally { SvArms.casting = false; } }, 5);
    }

    // ---------------- vylepšení výbavy ----------------
    private static final int MAXUP = 10;
    static int up(ItemStack it) { return it == null || it.getType().isAir() || !it.hasItemMeta() ? 0 : it.getItemMeta().getPersistentDataContainer().getOrDefault(UP, PersistentDataType.INTEGER, 0); }
    private static boolean armor(ItemStack it) { String n = it.getType().name(); return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS") || n.equals("ELYTRA"); }
    private static boolean can(ItemStack it) { if (it == null || it.getType().isAir()) return false; String n = it.getType().name(), id = SvItems.id(it); if (id != null && SvArms.ARMS.containsKey(id)) return true; return armor(it) || n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR") || n.equals("BOW") || n.equals("CROSSBOW") || n.equals("TRIDENT") || n.equals("MACE"); }
    private static String cost(int n) { return "DIAMOND:" + (4 + n * n) + ",supina:" + (2 + 2 * n) + (n >= 3 ? ",jantar:" + (n - 2) : "") + (n >= 7 ? ",zub:" + (n - 6) : ""); }
    private static int have(Player p, String id) { return SvItems.DEF.containsKey(id) ? Machines.count(p, id) : Nabytek.count(p, id); }
    private static boolean pay(Player p, String cost) {
        for (String c : cost.split(",")) { String[] q = c.split(":"); if (have(p, q[0]) < Integer.parseInt(q[1])) { p.playSound(p, Sound.ENTITY_VILLAGER_NO, .7f, 1); U.msg(p, "&cChybí ti suroviny."); return false; } }
        for (String c : cost.split(",")) { String[] q = c.split(":"); if (SvItems.DEF.containsKey(q[0])) Machines.take(p, q[0], Integer.parseInt(q[1])); else Nabytek.take(p, q[0], Integer.parseInt(q[1])); } return true;
    }
    private static List<String> want(Player p, String cost) { List<String> l = new ArrayList<>(); for (String c : cost.split(",")) { String[] q = c.split(":"); int h = have(p, q[0]), n = Integer.parseInt(q[1]); l.add((h >= n ? "&a✔ " : "&c✘ ") + "&f" + n + "× " + switch (q[0]) { case "DIAMOND" -> "&bdiamant"; case "DIAMOND_BLOCK" -> "&bdiamantový blok"; default -> SvItems.DEF.get(q[0])[1]; } + " &8(máš " + h + ")"); } return l; }
    private static void mark(ItemStack it, int n) {
        var m = it.getItemMeta(); m.getPersistentDataContainer().set(UP, PersistentDataType.INTEGER, n); List<net.kyori.adventure.text.Component> l = m.hasLore() ? new ArrayList<>(m.lore()) : new ArrayList<>(); var ps = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText(); l.removeIf(c -> ps.serialize(c).startsWith("🦖 Pravěká síla"));
        l.add(U.c("&6🦖 Pravěká síla " + n + " &7(" + (armor(it) ? "−" + String.format(Locale.US, "%.1f", n * 1.2) + " % zranění" : "+" + n * 6 + " % poškození") + ")")); m.lore(l); it.setItemMeta(m);
    }

    // ---------------- menu ----------------
    static final class Pravek implements InventoryHolder { Inventory inv; final Map<Integer, Runnable> act = new HashMap<>(); @Override public Inventory getInventory() { return inv; } }
    private Pravek box(Player p, String title) { Pravek h = new Pravek(); h.inv = Bukkit.createInventory(h, 45, U.c(Lang.t(p, title))); ItemStack n = Nabytek.icon("tile_blank", " "); var m = n.getItemMeta(); m.setHideTooltip(true); n.setItemMeta(m); for (int i = 0; i < 45; i++) h.inv.setItem(i, n); set(h, 36, U.item(Material.ARROW, 1, "&e◀ Zpět"), () -> menu(p)); h.inv.setItem(44, Gui.closeButton()); return h; }
    private static void set(Pravek h, int s, ItemStack it, Runnable r) { h.inv.setItem(s, it); if (r != null) h.act.put(s, r); }
    private static ItemStack info(ItemStack it, String name, List<String> lore) { it = it.clone(); var m = it.getItemMeta(); if (name != null) m.displayName(U.c(name).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)); List<net.kyori.adventure.text.Component> l = m.hasLore() ? new ArrayList<>(m.lore()) : new ArrayList<>(); for (String s : lore) l.add(U.c(s).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)); m.lore(l); it.setItemMeta(m); return it; }
    @EventHandler public void click(InventoryClickEvent e) { if (!(e.getView().getTopInventory().getHolder() instanceof Pravek h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (e.getClick() == org.bukkit.event.inventory.ClickType.DOUBLE_CLICK || e.getClickedInventory() != h.inv) return; Runnable r = h.act.get(e.getRawSlot()); if (r != null) { p.playSound(p, Sound.UI_BUTTON_CLICK, .5f, 1.2f); r.run(); } }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Pravek) e.setCancelled(true); }

    private static boolean near(Player p) { Block o = p.getLocation().getBlock(); for (int x = -6; x <= 6; x++) for (int y = -3; y <= 3; y++) for (int z = -6; z <= 6; z++) { Block b = o.getRelative(x, y, z); if (b.getType() == Material.BARRIER && "nab_casostroj".equals(SvItems.blockId(b))) return true; } return false; }
    public void command(Player p, String[] a) {
        Ex x = runs.get(p.getUniqueId()); if (x != null && x.c != null) { if (a.length > 0 && a[0].equalsIgnoreCase("domu") && x.pick) home(p, 1); else if (a.length > 0 && a[0].equalsIgnoreCase("dal")) next(p); else if (x.pick) choose(p); else if (a.length > 0 && a[0].equalsIgnoreCase("vzdat")) home(p, .5); else U.msg(p, "&7Jsi uprostřed úrovně. &e/pravek vzdat &7= domů, ale jen s půlkou kořisti."); return; }
        if (a.length > 0 && (a[0].equalsIgnoreCase("ano") || a[0].equalsIgnoreCase("ne"))) { answer(p, a[0].equalsIgnoreCase("ano")); return; }
        if (!SvSurvival.is(p.getWorld())) { U.msg(p, "&cPravěk je jen v survivalu."); return; } menu(p);
    }
    void menu(Player p) {
        if (runs.containsKey(p.getUniqueId())) { command(p, new String[0]); return; } int b = best(p);
        boolean ok = Karty.open(pl, p, "&6&l⏳ Stroj času", b > 0 ? "&7Tvůj rekord: &6úroveň " + b : "&7Cesta do doby dinosaurů. Čím hlouběji dojdeš, tím větší kořist.", List.of(
                new Karty.Card("a_pravek", "Výprava", null, "&7Nekonečné úrovně, každá 5. je T-Rex\n&7Stojí diamanty", () -> trips(p)), new Karty.Card("a_vejce", "Vejce", null, "&7Vyrob si vejce a vylíhni\n&7dinosaura, na kterém jezdíš", () -> eggs(p)),
                new Karty.Card("a_vylepseni", "Vylepšení", null, "&7Zbraně a brnění až na +" + MAXUP + "\n&7Za šupiny a diamanty", () -> forge(p)), new Karty.Card("a_krmeni", "Krmení", null, "&7Zvyš úroveň svým dinosaurům", () -> feed(p)), new Karty.Card("a_rekordy", "Rekordy", null, "&7Kdo došel nejhlouběji", () -> records(p))), near(p) ? List.of() : List.of("&eNa výpravu potřebuješ poblíž &d⏳ Stroj času &e(vyrobíš ho na Truhlářském stole)"), null);
        if (!ok) trips(p);
    }
    private void trips(Player p) {
        Pravek h = box(p, "&8🦖 Výprava do pravěku"); int b = best(p); List<Integer> l = new ArrayList<>(List.of(1)); for (int i = Math.max(6, (b / 5 - 3) * 5 + 1); i <= b + 1 && l.size() < 5; i += 5) if (i % 5 == 1) l.add(i); int s = 22 - l.size() + 1;
        for (int i : l) { int c = price(i); List<String> lore = new ArrayList<>(List.of("&7Začneš na úrovni &f" + i, "")); lore.addAll(want(p, "DIAMOND:" + c)); lore.addAll(List.of("", "&7Úkoly: lov, hnízda, přežití a T-Rex", "&7Věci při smrti &aneztratíš&7, jen půlku kořisti", "", near(p) ? "&aKlikni a vyraz" : "&cPostav si Stroj času")); set(h, s, info(Nabytek.icon("vejce_" + (i == 1 ? "raptor" : i < 11 ? "trike" : i < 21 ? "ptero" : "trex"), "x"), "&6&lÚroveň " + i, lore), () -> { if (!near(p)) { U.msg(p, "&cPotřebuješ poblíž Stroj času. Vyrobíš ho na Truhlářském stole (Stoly)."); return; } p.closeInventory(); crew(p, i); }); s += 2; }
        h.inv.setItem(4, info(new ItemStack(Material.BOOK), "&eJak to funguje", List.of("&71. Splň úkol úrovně", "&72. Vyber si: &adalší úroveň&7, nebo &edomů s kořistí", "&73. Čím déle vydržíš, tím víc kořisti", "&74. Každých 5 úrovní se uloží nový start", "&b👥 S kamarády: ať stojí u stroje s tebou (až 4 hráči)"))); p.openInventory(h.inv);
    }
    private static final String[][] EGG = {{"raptor", "jantar:10,DIAMOND:16", "&aRychlý a skáče"}, {"trike", "jantar:24,DIAMOND_BLOCK:3", "&2Silný, nabírá na rohy"}, {"ptero", "jantar:45,DIAMOND_BLOCK:6", "&6Umí létat!"}, {"trex", "jantar:80,zub:5,DIAMOND_BLOCK:12", "&cKrál pravěku"}};
    private void eggs(Player p) {
        Pravek h = box(p, "&8🥚 Vejce dinosaurů"); int s = 19; for (String[] q : EGG) { List<String> l = new ArrayList<>(List.of(q[2], "")); l.addAll(want(p, q[1])); l.add(""); l.add("&eKlikni a vyrob"); set(h, s, info(SvItems.item("vejce_" + q[0], 1), null, l), () -> { if (!pay(p, q[1])) return; give(p, SvItems.item("vejce_" + q[0], 1)); p.playSound(p, Sound.ENTITY_CHICKEN_EGG, 1, .7f); eggs(p); }); s += 2; } p.openInventory(h.inv);
    }
    private void forge(Player p) {
        Pravek h = box(p, "&8🛠 Pravěké vylepšení"); PlayerInventory v = p.getInventory(); int[] at = {v.getHeldItemSlot(), 39, 38, 37, 36}, to = {20, 22, 23, 24, 25};
        for (int i = 0; i < 5; i++) { int slot = at[i]; ItemStack it = v.getItem(slot); if (!can(it)) { h.inv.setItem(to[i], Nabytek.icon(new String[]{"slot_stit", "slot_helma", "slot_hrud", "slot_kalhoty", "slot_boty"}[i], i == 0 ? "&7Vezmi do ruky zbraň" : "&7Nic na sobě nemáš")); continue; }
            int n = up(it); List<String> l = new ArrayList<>(List.of("", "&7Pravěká síla: &6" + n + " &7/ " + MAXUP)); if (n < MAXUP) { l.addAll(want(p, cost(n))); l.add("&eKlikni a vylepši na +" + (n + 1)); } else l.add("&a&lNejvyšší síla!"); ItemStack was = it.clone();
            set(h, to[i], info(it, null, l), () -> { ItemStack now = v.getItem(slot); if (now == null || !now.equals(was) || n >= MAXUP) { forge(p); return; } if (!pay(p, cost(n))) return; now = v.getItem(slot); mark(now, n + 1); v.setItem(slot, now); p.playSound(p, Sound.BLOCK_SMITHING_TABLE_USE, 1, 1); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, .6f, .8f + n * .1f); p.getWorld().spawnParticle(Particle.WAX_ON, p.getLocation().add(0, 1.2, 0), 20, .4, .5, .4); if (n + 1 == MAXUP) for (Player o : Bukkit.getOnlinePlayers()) U.msg(o, "&6🦖 " + p.getName() + " &emá výbavu s pravěkou silou &6+" + MAXUP + "&e!"); forge(p); }); }
        p.openInventory(h.inv);
    }
    private static final int MAXD = 20;
    private void feed(Player p) {
        Pravek h = box(p, "&8🍖 Krmení dinosaurů"); int s = 19; for (LivingEntity m : new ArrayList<>(tame.values())) { if (!p.getUniqueId().toString().equals(own(m)) || m.getWorld() != p.getWorld() || m.getLocation().distanceSquared(p.getLocation()) > 40 * 40 || s > 25) continue; int n = lvl(m); String c = "DIAMOND:" + n * 4 + ",jantar:" + Math.max(1, n / 2); List<String> l = new ArrayList<>(List.of("&7Úroveň: &b" + n + " &7/ " + MAXD, "&7Životy: &c" + (int) m.getHealth(), "")); if (n < MAXD) { l.addAll(want(p, c)); l.add(""); l.add("&eNakrmit &7(+životy, +rychlost, +útok)"); } else l.add("&a&lNejvyšší úroveň!");
            set(h, s, info(Nabytek.icon("vejce_" + kind(m).substring(2), "x"), "&a🦖 " + switch (kind(m)) { case "d_trike" -> "Triceratops"; case "d_ptero" -> "Pteranodon"; case "d_trex" -> "T-Rex"; default -> "Raptor"; }, l), () -> { if (n >= MAXD || !m.isValid() || lvl(m) != n || !pay(p, c)) return; stats(m, n + 1); shout(m, 30); m.getWorld().spawnParticle(Particle.HEART, m.getLocation().add(0, 1.6, 0), 10, .6, .5, .6); feed(p); }); s += 2; }
        if (s == 19) h.inv.setItem(22, U.item(Material.BARRIER, 1, "&7Žádný tvůj dinosaurus není poblíž", "&7Vylíhni si ho z vejce")); p.openInventory(h.inv);
    }
    private void records(Player p) {
        Pravek h = box(p, "&8🏆 Nejhlouběji v pravěku"); var c = top.getConfigurationSection("top"); List<String[]> l = new ArrayList<>(); if (c != null) for (String k : c.getKeys(false)) l.add(new String[]{c.getString(k + ".name", "?"), "" + c.getInt(k + ".lvl")}); l.sort((x, y) -> Integer.parseInt(y[1]) - Integer.parseInt(x[1]));
        int[] at = {13, 21, 23, 28, 29, 30, 31, 32, 33, 34}; for (int i = 0; i < Math.min(10, l.size()); i++) h.inv.setItem(at[i], U.item(i == 0 ? Material.GOLD_BLOCK : i == 1 ? Material.IRON_BLOCK : i == 2 ? Material.COPPER_BLOCK : Material.PAPER, 1, "&6" + (i + 1) + ". &f" + l.get(i)[0], "&7Úroveň &e" + l.get(i)[1])); if (l.isEmpty()) h.inv.setItem(22, U.item(Material.PAPER, 1, "&7Zatím nikdo. Buď první!")); p.openInventory(h.inv);
    }
    public void shutdown() { for (Ex x : trips()) end(x); World w = Bukkit.getWorld(SvSurvival.DINO); if (w != null) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(WILD)) e.remove(); }
}
