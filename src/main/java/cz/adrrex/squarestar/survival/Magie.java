package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

import static cz.adrrex.squarestar.survival.SvArms.*;

/**
 * Magie v survivalu. Hůlka: pravý klik = kouzlo, levý klik = další naučené kouzlo, Shift + pravý klik = kniha kouzel.
 * Kouzla se učí za úrovně a ametyst, stojí manu (krystaly nad srdíčky) a používáním sílí (3 stupně mistrovství).
 */
public final class Magie implements Listener {
    public static final int MAX = 20; private static final int[] MASTER = {25, 100};
    /** barva, cena many, úrovně a ametysty na naučení */
    private enum Spell {
        OHEN("Ohnivá koule", "🔥", 0xFF7A2A, 4, 0, 0, "Vybuchne a zapálí moby, bloky nezničí"),
        LED("Ledový paprsek", "❄", 0x7FD8FF, 4, 4, 6, "Zmrazí všechny v řadě"),
        LECENI("Léčivé světlo", "❤", 0x7CFF8A, 7, 6, 8, "Vyléčí tebe i kamarády kolem"),
        SKOK("Mihnutí", "✦", 0xC77DFF, 4, 8, 10, "Přeskočíš až 12 bloků dopředu"),
        VITR("Vzdušný vír", "🌪", 0xE8FFF4, 5, 8, 10, "Vynese tě vzhůru a odhodí moby"),
        BLESK("Řetězový blesk", "⚡", 0xFFE84A, 7, 12, 14, "Přeskakuje z moba na moba"),
        STIT("Magický štít", "🛡", 0x4BA3FF, 8, 14, 16, "6 sekund odráží šípy a tlumí rány"),
        VLCI("Duchovní vlci", "🐺", 0x9FFCFF, 10, 18, 20, "Dva vlci za tebe 25 sekund bojují"),
        DIRA("Černá díra", "🌀", 0x7A3BFF, 13, 25, 32, "Vtáhne moby a pak vybuchne");
        final String name, icon, info; final int rgb, mana, lvl, shards;
        Spell(String n, String i, int c, int m, int l, int s, String d) { name = n; icon = i; rgb = c; mana = m; lvl = l; shards = s; info = d; }
        String label() { return "&#" + String.format("%06X", rgb) + icon + " " + name; }
    }
    private static final Map<UUID, Double> MANA = new HashMap<>();
    private final SquareStar pl; private final NamespacedKey kMana = U.key("sv_mana"), kBook = U.key("sv_kouzla"), kSel = U.key("sv_kouzlo"), kWolf = U.key("sv_vlk");
    private final Map<UUID, Integer> ready = new HashMap<>();

    public Magie(SquareStar pl) {
        this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) { if (!SvSurvival.is(p.getWorld())) { MANA.remove(p.getUniqueId()); continue; } double m = mana(p); if (m < MAX) set(p, m + .35); } }, 40, 10);
    }
    /** krystaly many pro lištu; ukazují se jen s hůlkou v ruce */
    public static int show(Player p) { Double m = MANA.get(p.getUniqueId()); return m == null || !wand(p.getInventory().getItemInMainHand()) && !wand(p.getInventory().getItemInOffHand()) ? -1 : (int) Math.floor(m); }
    private static boolean wand(ItemStack i) { return SvItems.is(i, "hulka"); }
    private double mana(Player p) { return MANA.computeIfAbsent(p.getUniqueId(), u -> p.getPersistentDataContainer().getOrDefault(kMana, PersistentDataType.DOUBLE, (double) MAX)); }
    private void set(Player p, double v) { v = Math.max(0, Math.min(MAX, v)); MANA.put(p.getUniqueId(), v); p.getPersistentDataContainer().set(kMana, PersistentDataType.DOUBLE, v); }

    // ---------------- naučená kouzla ----------------
    private Map<Spell, Integer> book(Player p) {
        Map<Spell, Integer> m = new EnumMap<>(Spell.class); m.put(Spell.OHEN, 0);
        String s = p.getPersistentDataContainer().get(kBook, PersistentDataType.STRING); if (s != null) for (String q : s.split(",")) try { String[] a = q.split(":"); m.put(Spell.valueOf(a[0]), Integer.parseInt(a[1])); } catch (RuntimeException ignored) { }
        return m;
    }
    private void save(Player p, Map<Spell, Integer> m) { StringJoiner j = new StringJoiner(","); m.forEach((k, v) -> j.add(k + ":" + v)); p.getPersistentDataContainer().set(kBook, PersistentDataType.STRING, j.toString()); }
    private Spell sel(Player p) { try { Spell s = Spell.valueOf(p.getPersistentDataContainer().getOrDefault(kSel, PersistentDataType.STRING, "OHEN")); return book(p).containsKey(s) ? s : Spell.OHEN; } catch (RuntimeException e) { return Spell.OHEN; } }
    private void choose(Player p, Spell s) { p.getPersistentDataContainer().set(kSel, PersistentDataType.STRING, s.name()); U.bar(p, s.label() + " &8(" + s.mana + " many)"); p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.4f); }
    private static int rank(int used) { return used >= MASTER[1] ? 3 : used >= MASTER[0] ? 2 : 1; }
    private static int shards(Player p) { int n = 0; for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.getType() == Material.AMETHYST_SHARD) n += i.getAmount(); return n; }

    private void menu(Player p) {
        Map<Spell, Integer> b = book(p); boolean free = p.getGameMode() == GameMode.CREATIVE; List<Karty.Card> k = new ArrayList<>(); Spell now = sel(p); int have = shards(p);
        for (Spell s : Spell.values()) {
            Integer used = b.get(s); StringBuilder t = new StringBuilder("&7" + s.info + "\n&b💠 " + s.mana + " many"); String tag;
            if (used != null) { int r = rank(used); tag = s == now ? "&a&l✔" : "&e" + "★".repeat(r); t.append("\n&6").append("★".repeat(r)).append("&8").append("★".repeat(3 - r)).append(r < 3 ? " &7ještě " + (MASTER[r - 1] - used) + "× na další hvězdu" : " &6Mistr"); }
            else { tag = "&c🔒"; t.append("\n&7Naučit se:").append(free || p.getLevel() >= s.lvl ? "\n&a✔ &f" : "\n&c✘ &f").append(s.lvl).append(". úroveň XP").append(free || have >= s.shards ? "\n&a✔ &f" : "\n&c✘ &f").append(s.shards).append("× ametyst"); }
            k.add(new Karty.Card("m_" + s.name().toLowerCase(Locale.ROOT), s.name, tag, t.toString(), () -> { if (book(p).containsKey(s)) choose(p, s); else learn(p, s); }));
        }
        if (!Karty.open(pl, p, "&d&l✨ Kniha kouzel", "&7Mana: &b" + (int) mana(p) + "/" + MAX + "   &7Klikni na kouzlo: vybereš ho, nebo se ho naučíš.", k, List.of(), null))
            for (Spell s : Spell.values()) if (!b.containsKey(s)) { learn(p, s); return; }      // Bedrock okna s kartami neumí: nabídne se další kouzlo v pořadí
    }
    private void learn(Player p, Spell s) {
        boolean free = p.getGameMode() == GameMode.CREATIVE;
        if (!free && (p.getLevel() < s.lvl || shards(p) < s.shards)) { U.msg(p, s.label() + "&7: potřebuješ &e" + s.lvl + ". úroveň &7a &d" + s.shards + "× ametyst&7."); p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 1, .7f); return; }
        if (!free) { p.getInventory().removeItem(new ItemStack(Material.AMETHYST_SHARD, s.shards)); p.setLevel(p.getLevel() - s.lvl / 2); }     // ubere jen půlku úrovní
        Map<Spell, Integer> b = book(p); b.put(s, 0); save(p, b); choose(p, s);
        U.title(p, s.label(), "&7Nové kouzlo je tvoje!"); p.playSound(p, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1, 1); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, .6f, 1.4f);
        Location c = p.getLocation(); I.anim(26, t -> { for (int i = 0; i < 3; i++) { double a = t * .45 + i * Math.PI * 2 / 3; dust(c.clone().add(Math.cos(a) * 1.1, t * .09, Math.sin(a) * 1.1), s.rgb, 1.4f, 2, .03); } fx(c.clone().add(0, 1.2, 0), Particle.ENCHANT, 6, .7, .4); });
    }

    // ---------------- hůlka ----------------
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !wand(e.getItem())) return; Player p = e.getPlayer(); if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&7Hůlka funguje jen v survivalu"); return; }
        boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (!right) { if (e.getAction() == Action.LEFT_CLICK_AIR) { List<Spell> l = new ArrayList<>(book(p).keySet()); choose(p, l.get((l.indexOf(sel(p)) + 1) % l.size())); } return; }
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        e.setCancelled(true); if (p.isSneaking()) { menu(p); return; }
        int now = Bukkit.getCurrentTick(); if (ready.getOrDefault(p.getUniqueId(), 0) > now) return;
        Spell s = sel(p); boolean free = p.getGameMode() == GameMode.CREATIVE;
        if (!free && mana(p) < s.mana) { U.bar(p, "&b💠 Málo many &7(" + (int) mana(p) + "/" + s.mana + ")"); p.playSound(p, Sound.BLOCK_FIRE_EXTINGUISH, .4f, 1.6f); return; }
        ready.put(p.getUniqueId(), now + 14); Map<Spell, Integer> b = book(p); int used = b.get(s), r = rank(used);
        // magický kruh před hůlkou, a jakmile se dotočí, kouzlo vyletí
        p.swingMainHand(); p.playSound(p, Sound.BLOCK_BEACON_POWER_SELECT, .5f, 1.9f); World w = p.getWorld();
        I.anim(6, t -> { if (p.isOnline() && p.getWorld() == w) circle(p, s.rgb, .35 + t * .09, t * .35, r); });
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || p.isDead() || p.getWorld() != w || !wand(p.getInventory().getItemInMainHand())) return;
            if (!cast(p, s, 1 + (r - 1) * .25)) return; if (!free) set(p, mana(p) - s.mana);
            Map<Spell, Integer> n = book(p); int u = n.merge(s, 1, Integer::sum); save(p, n);
            if (u == MASTER[0] || u == MASTER[1]) { U.title(p, s.label(), "&6" + "★".repeat(rank(u)) + " &7Kouzlo je silnější!"); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.3f); }
        }, 6);
    }
    /** kruh s hvězdou uvnitř, natočený po směru pohledu */
    private static void circle(Player p, int rgb, double r, double rot, int stars) {
        Location c = p.getEyeLocation(); Vector d = c.getDirection(), side = Math.abs(d.getY()) > .95 ? new Vector(1, 0, 0) : new Vector(-d.getZ(), 0, d.getX()).normalize(), up = side.clone().crossProduct(d).normalize(); c.add(d.multiply(1.1)).subtract(0, .15, 0);
        for (int i = 0; i < 22; i++) { double a = i * Math.PI / 11 + rot; dust(c.clone().add(side.clone().multiply(Math.cos(a) * r)).add(up.clone().multiply(Math.sin(a) * r)), rgb, .55f, 1, 0); }
        int n = 3 + stars; for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n - rot, b = (i + 2) * Math.PI * 2 / n - rot; Vector A = side.clone().multiply(Math.cos(a) * r).add(up.clone().multiply(Math.sin(a) * r)), B = side.clone().multiply(Math.cos(b) * r).add(up.clone().multiply(Math.sin(b) * r)); for (double k = 0; k < 1; k += .2) dust(c.clone().add(A.clone().multiply(1 - k)).add(B.clone().multiply(k)), 0xFFFFFF, .35f, 1, 0); }
    }

    // ---------------- kouzla ----------------
    private static LivingEntity aim(Player p, double max) {
        Location eye = p.getEyeLocation(); Vector d = eye.getDirection(); LivingEntity best = null; double q = .93;
        for (LivingEntity e : foes(p, eye.clone().add(d.clone().multiply(max / 2)), max / 2 + 2)) { double k = e.getEyeLocation().toVector().subtract(eye.toVector()).normalize().dot(d); if (k > q && p.hasLineOfSight(e)) { q = k; best = e; } } return best;
    }
    private boolean cast(Player p, Spell s, double pow) {
        World w = p.getWorld(); Location o = p.getLocation(), eye = p.getEyeLocation(); Vector dir = eye.getDirection();
        switch (s) {
            case OHEN -> { Location l = eye.clone().add(dir); snd(o, Sound.ENTITY_BLAZE_SHOOT, .8f, 1.1f); Vector v = dir.clone().multiply(.9); int[] end = {0};
                I.anim(36, t -> { if (end[0] > 0) return; l.add(v); fx(l, Particle.FLAME, 7, .12, .01); dust(l, 0xFFD23A, 1.6f, 3, .1); fx(l, Particle.SMOKE, 2, .1, .01);
                    if (t < 35 && !l.getBlock().getType().isSolid() && foes(p, l, 1).isEmpty()) return; end[0] = 1;
                    fx(l, Particle.EXPLOSION, 2, .3, 0); fx(l, Particle.FLAME, 60, .4, .14); fx(l, Particle.LAVA, 14, .4, 0); snd(l, Sound.ENTITY_GENERIC_EXPLODE, .9f, 1.3f); for (LivingEntity e : foes(p, l, 3)) { hit(p, e, 8 * pow); e.setFireTicks(100); push(e, away(l, e, .4, .3)); } }); }
            case LED -> { var h = w.rayTraceBlocks(eye, dir, 18); double len = h == null ? 18 : h.getHitPosition().distance(eye.toVector()); Set<LivingEntity> got = new HashSet<>(); snd(o, Sound.ENTITY_PLAYER_HURT_FREEZE, 1, 1.5f); snd(o, Sound.BLOCK_GLASS_BREAK, .8f, 1.7f); BlockData ice = Material.BLUE_ICE.createBlockData();
                I.anim(7, t -> { for (double k = 1; k < len; k += .4) { Location l = eye.clone().add(dir.clone().multiply(k)).subtract(0, .2, 0); double a = k * 1.6 + t * .6; dust(l.clone().add(Math.cos(a) * .18, Math.sin(a) * .18, 0), t % 2 == 0 ? 0x7FD8FF : 0xFFFFFF, .9f, 1, .02); if (t == 0) for (LivingEntity e : foes(p, l, .9)) if (got.add(e)) { hit(p, e, 6 * pow); e.setFreezeTicks(e.getMaxFreezeTicks() + 160); e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (90 * pow), 5)); I.spike(e.getLocation(), ice, 1.7f); fx(e.getLocation().add(0, 1, 0), Particle.SNOWFLAKE, 20, .4, .05); } } }); }
            case LECENI -> { snd(o, Sound.BLOCK_BEACON_ACTIVATE, .8f, 1.7f); snd(o, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1, 1.4f); for (Entity e : w.getNearbyEntities(o, 6, 4, 6)) if (e instanceof Player q && !q.isDead() && q.getGameMode() != GameMode.SPECTATOR || e instanceof Tameable a && a.isTamed()) { LivingEntity q = (LivingEntity) e; var m = q.getAttribute(Attribute.MAX_HEALTH); q.setHealth(Math.min(m == null ? 20 : m.getValue(), q.getHealth() + 7 * pow)); q.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 0)); fx(q.getLocation().add(0, q.getHeight() + .3, 0), Particle.HEART, 5, .35, 0); }
                I.anim(24, t -> { double r = 1 + t * .21; ring(o, r, 30, l -> dust(l.add(0, .15, 0), t % 2 == 0 ? 0x7CFF8A : 0xF4FFD0, 1.2f, 1, .02)); if (t % 3 == 0) for (int i = 0; i < 4; i++) { double a = Math.random() * 6.28, q = Math.random() * r; fx(o.clone().add(Math.cos(a) * q, .3, Math.sin(a) * q), Particle.HAPPY_VILLAGER, 2, .1, 0); } }); }
            case SKOK -> { Location to = dash(p, 12); if (to.distanceSquared(o) < 2) { U.bar(p, "&d✦ Tady není kam skočit"); return false; } for (int i = 0; i < 40; i++) fx(o.clone().add(0, 1, 0), Particle.REVERSE_PORTAL, 1, .4, .08); p.teleport(to, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS); p.setFallDistance(0); snd(to, Sound.ENTITY_ENDERMAN_TELEPORT, .8f, 1.5f); fx(to.clone().add(0, 1, 0), Particle.PORTAL, 50, .3, .6); Vector v = to.toVector().subtract(o.toVector()); for (double k = 0; k < 1; k += .06) dust(o.clone().add(v.clone().multiply(k)).add(0, 1, 0), 0xC77DFF, 1.3f, 2, .1); }
            case VITR -> { snd(o, Sound.ENTITY_BREEZE_WIND_BURST, 1, 1); p.setVelocity(new Vector(dir.getX() * .5, 1.15 + .1 * pow, dir.getZ() * .5)); p.setFallDistance(0); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 90, 0, false, false)); for (LivingEntity e : foes(p, o, 4.5)) { hit(p, e, 3 * pow); push(e, away(o, e, 1.1, .7)); }
                I.anim(18, t -> { for (int i = 0; i < 5; i++) { double y = (t * .2 + i * .7) % 3.5, a = t * .7 + i * 1.25, r = .5 + y * .5; Location l = o.clone().add(Math.cos(a) * r, y, Math.sin(a) * r); fx(l, Particle.CLOUD, 1, .05, .01); dust(l, 0xE8FFF4, 1.4f, 1, .05); } }); }
            case BLESK -> { LivingEntity a = aim(p, 20); if (a == null) { U.bar(p, "&e⚡ Zamiř na nějakého moba"); return false; } Set<LivingEntity> got = new LinkedHashSet<>(); Location from = eye.clone().add(dir.clone().multiply(.8)).subtract(0, .2, 0); LivingEntity cur = a; int max = (int) (4 * pow) + 1;
                while (cur != null && got.size() < max) { got.add(cur); LivingEntity nx = null; double bd = 1e9; for (LivingEntity e : foes(p, cur.getLocation(), 6)) { double d = e.getLocation().distanceSquared(cur.getLocation()); if (!got.contains(e) && d < bd) { bd = d; nx = e; } } cur = nx; }
                int i = 0; for (LivingEntity e : got) { Location f = from.clone(), g = e.getLocation().add(0, e.getHeight() * .6, 0); from = g.clone(); Bukkit.getScheduler().runTaskLater(pl, () -> { if (e.isDead()) return; bolt(f, g); hit(p, e, 7 * pow); fx(g, Particle.ELECTRIC_SPARK, 20, .3, .2); snd(g, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, .7f, 1.7f); }, i++ * 3L + 1); } snd(o, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, .4f, 1.8f); }
            case STIT -> { p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, (int) (120 * pow), 1, true, false)); snd(o, Sound.BLOCK_CONDUIT_ACTIVATE, 1, 1.5f);
                I.anim((int) (120 * pow), t -> { if (!p.isOnline() || p.isDead() || p.getWorld() != w || t % 3 != 0) return; Location c = p.getLocation().add(0, 1, 0); for (int i = 0; i < 16; i++) { double y = 1 - i / 7.5, r = Math.sqrt(Math.max(0, 1 - y * y)), a = i * 2.4 + t * .08; dust(c.clone().add(Math.cos(a) * r * 1.3, y * 1.3, Math.sin(a) * r * 1.3), i % 3 == 0 ? 0xD8F0FF : 0x4BA3FF, .8f, 1, 0); }
                    for (Entity e : w.getNearbyEntities(c, 2.4, 2.4, 2.4)) if (e instanceof Projectile q && q.getShooter() != p && !q.isOnGround()) { q.setVelocity(q.getVelocity().multiply(-1)); q.setShooter(p); fx(q.getLocation(), Particle.ELECTRIC_SPARK, 8, .1, .1); snd(q.getLocation(), Sound.ITEM_SHIELD_BLOCK, .8f, 1.6f); } }); }
            case VLCI -> { snd(o, Sound.PARTICLE_SOUL_ESCAPE, 2, .7f); snd(o, Sound.ENTITY_WOLF_GROWL, 1, .8f); for (Entity e : w.getEntitiesByClass(Wolf.class)) if (p.getUniqueId().toString().equals(e.getPersistentDataContainer().get(kWolf, PersistentDataType.STRING))) e.remove();
                for (int i = -1; i <= 1; i += 2) { Vector sd = new Vector(-dir.getZ(), 0, dir.getX()); Location l = o.clone().add(sd.lengthSquared() < .01 ? new Vector(i, 0, 0) : sd.normalize().multiply(i * 1.3)); if (l.getBlock().getType().isSolid()) l = o.clone(); fx(l.clone().add(0, .5, 0), Particle.SOUL, 20, .3, .04);
                    Wolf f = w.spawn(l, Wolf.class, x -> { x.setOwner(p); x.setAdult(); x.setPersistent(false); x.setCollarColor(DyeColor.CYAN); x.customName(U.c("&b🐺 Duchovní vlk")); x.getPersistentDataContainer().set(kWolf, PersistentDataType.STRING, p.getUniqueId().toString()); x.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(6 * pow); x.getAttribute(Attribute.MAX_HEALTH).setBaseValue(30); x.setHealth(30); x.setGlowing(true); });
                    LivingEntity a = aim(p, 16); if (a == null) { double bd = 1e9; for (LivingEntity e : foes(p, o, 12)) if (e instanceof Monster && e.getLocation().distanceSquared(o) < bd) { bd = e.getLocation().distanceSquared(o); a = e; } } if (a != null) f.setTarget(a);
                    I.anim(500, t -> { if (!f.isValid()) return; if (t % 5 == 0) fx(f.getLocation().add(0, .5, 0), Particle.SOUL_FIRE_FLAME, 2, .25, .01); if (t == 499 || !p.isOnline() || p.getWorld() != w) { fx(f.getLocation().add(0, .5, 0), Particle.SOUL, 16, .3, .05); f.remove(); }
                        if (t % 20 == 0 && (f.getTarget() == null || f.getTarget().isDead())) for (LivingEntity e : foes(p, f.getLocation(), 10)) if (e instanceof Monster) { f.setTarget(e); break; } }); } }
            case DIRA -> { var h = w.rayTraceBlocks(eye, dir, 14); Location c = eye.clone().add(dir.clone().multiply(h == null ? 11 : Math.max(2, h.getHitPosition().distance(eye.toVector()) - 1.6))); snd(c, Sound.BLOCK_PORTAL_TRIGGER, .6f, 1.8f); snd(c, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1, .7f);
                BlockDisplay core = w.spawn(c, BlockDisplay.class, d -> { d.setBlock(Material.BLACK_CONCRETE.createBlockData()); d.setPersistent(false); d.setInterpolationDuration(12); d.setTransformation(size(.05f, 0)); });
                I.anim(70, t -> { if (t % 6 == 1 && core.isValid()) { core.setInterpolationDelay(0); core.setTransformation(size(Math.min(1.1f, .2f + t * .02f), t * .12f)); }
                    for (int i = 0; i < 9; i++) { double a = t * .32 + i * .7, r = 2.7 - ((t * .09 + i * .3) % 2); dust(c.clone().add(Math.cos(a) * r, Math.sin(a * .5 + i) * .25, Math.sin(a) * r), i % 3 == 0 ? 0xFFB347 : 0x7A3BFF, 1.3f, 1, .03); } fx(c, Particle.PORTAL, 6, .2, 1.2);
                    if (t % 2 == 0) for (LivingEntity e : foes(p, c, 8)) push(e, c.toVector().subtract(e.getLocation().add(0, e.getHeight() / 2, 0).toVector()).multiply(.13)); if (t % 12 == 0) for (LivingEntity e : foes(p, c, 2.6)) hit(p, e, 3 * pow);
                    if (t == 69) { core.remove(); fx(c, Particle.EXPLOSION_EMITTER, 1, 0, 0); fx(c, Particle.REVERSE_PORTAL, 120, .3, .5); snd(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, .7f); for (LivingEntity e : foes(p, c, 5)) { hit(p, e, 13 * pow); push(e, away(c, e, 1, .6)); } } }); }
        }
        return true;
    }
    private static org.bukkit.util.Transformation size(float s, float rot) { var q = new org.joml.Quaternionf().rotateY(rot).rotateX(rot * .7f); var o = new org.joml.Vector3f(-s / 2, -s / 2, -s / 2); q.transform(o); return new org.bukkit.util.Transformation(o, q, new org.joml.Vector3f(s), new org.joml.Quaternionf()); }
    private static void bolt(Location a, Location b) {
        Vector v = b.toVector().subtract(a.toVector()); int n = Math.max(3, (int) (v.length() / .8)); Location q = a.clone();
        for (int i = 1; i <= n; i++) { Location x = a.clone().add(v.clone().multiply(i / (double) n)); if (i < n) x.add(Math.random() * .7 - .35, Math.random() * .7 - .35, Math.random() * .7 - .35); Vector k = x.toVector().subtract(q.toVector()); for (double t = 0; t < 1; t += .2) dust(q.clone().add(k.clone().multiply(t)), t < .4 ? 0xFFFFFF : 0xFFE84A, .9f, 1, .01); q = x; }
    }
    /** duchovní vlci nic nepustí a nejdou ochočit ani krmit ostatními */
    @EventHandler public void wolf(EntityDeathEvent e) { if (e.getEntity().getPersistentDataContainer().has(kWolf)) { e.getDrops().clear(); e.setDroppedExp(0); } }
    @EventHandler(ignoreCancelled = true) public void breed(EntityBreedEvent e) { if (e.getMother().getPersistentDataContainer().has(kWolf) || e.getFather().getPersistentDataContainer().has(kWolf)) e.setCancelled(true); }
    @EventHandler public void quit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); MANA.remove(u); ready.remove(u); }
}
