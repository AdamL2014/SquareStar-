package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Otevření bedny bez truhly. Běží dvakrát: hráči jako okno přilepené ke kameře (gui), ostatním na bedně ve světě.
 * Okno: díly mají billboard CENTER a stojí v očích hráče, takže jejich posun je v souřadnicích obrazovky (x doprava, y nahoru, -z dopředu).
 * Průběh: klíč vletí do zámku a otočí se, bedna se nabije, víko se rozevře jako květ,
 * ven vyletí kolotoč odměn, zpomalí a výhra doletí hráči. Všechny díly stojí na jednom místě a hýbe se jen jejich posun, otočení a velikost.
 */
final class CrateAnim extends BukkitRunnable {
    private static final float S = 1.5f, TAU = (float) (Math.PI * 2);
    private static final int KEY = 24, N = 10;
    private final SquareStar pl; private final Player p; private final String tier; private final Location o; private ItemDisplay body, lid;
    private final ItemStack prize; private final List<ItemStack> strip; private final Runnable give, done; private final String name;
    private final float yaw, from, dist; private final int charge, spin; private final Color color;
    private final List<Display> parts = new ArrayList<>(), items = new ArrayList<>();
    private final Display[] petal = new Display[4]; private Display key, ray, glow; private final Random r = new Random();
    private final boolean gui; private final float K; private final Vector3f base; private Location last; private Display panel, head; private final List<Display> sparks = new ArrayList<>();
    private int t = -1, lastSlot; private boolean given;

    CrateAnim(boolean gui, String title, SquareStar pl, Player p, String tier, Location block, ItemDisplay body, ItemDisplay lid, float from, ItemStack prize, String name, List<ItemStack> strip, Runnable give, Runnable done) {
        this.pl = pl; this.p = p; this.tier = tier; this.body = body; this.lid = lid; this.prize = prize; this.name = name; this.strip = strip; this.give = give; this.done = done;
        this.gui = gui; this.title = title.replaceAll("[♂✦]\\s*", ""); K = gui ? .3f : 1; base = gui ? new Vector3f(0, -.24f, -1.3f) : new Vector3f();
        o = block.clone().add(0.5, S * 0.5, 0.5); last = eye();
        double dx = p.getLocation().getX() - o.getX(), dz = p.getLocation().getZ() - o.getZ(); float y = (float) Math.atan2(dx, dz);
        dist = (float) Math.max(1.4, Math.hypot(dx, dz)); this.from = from; yaw = gui ? 0 : from + (float) Math.IEEEremainder(y - from, TAU);   // otočí se k hráči kratší cestou
        charge = switch (tier) { case "legendary" -> 56; case "rare" -> 40; default -> 28; }; spin = switch (tier) { case "legendary" -> 120; case "rare" -> 96; default -> 76; };
        color = switch (tier) { case "legendary" -> Color.fromRGB(0xFFD654); case "rare" -> Color.fromRGB(0xCE82FF); default -> Color.fromRGB(0x5AE2D6); };
    }
    private final String title;
    private Location eye() { Location l = p.getEyeLocation(); l.setYaw(0); l.setPitch(0); return l; }

    // ---------- pomůcky ----------
    private Quaternionf q() { return new Quaternionf().rotateY(yaw); }
    /** místní souřadnice: x doprava, y nahoru, z k hráči */
    private Vector3f at(float x, float y, float z) { return q().transform(new Vector3f(x, y, z)); }
    private Transformation tf(Vector3f pos, Quaternionf rot, Vector3f scale) { return new Transformation(new Vector3f(pos).mul(K).add(base), rot, new Vector3f(scale).mul(K), new Quaternionf()); }
    private void set(Display d, Vector3f pos, Quaternionf rot, Vector3f scale, int dur) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(tf(pos, rot, scale));
    }
    /** okno vidí jen ten, kdo otevírá; díly ve světě zase všichni ostatní */
    private void own(Display d) { if (gui) { d.setVisibleByDefault(false); d.setBillboard(Display.Billboard.CENTER); d.setTeleportDuration(1); p.showEntity(pl, d); } else p.hideEntity(pl, d); }
    private static Vector3f v(float k) { return new Vector3f(k, k, k); }
    private ItemDisplay show(ItemStack it, Vector3f pos, Quaternionf rot, float k) {
        ItemDisplay d = pl.mars.spawn(gui ? last : o, ItemDisplay.class, e -> { own(e); e.setItemStack(it); e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setBrightness(new Display.Brightness(15, 15)); e.setPersistent(false);
            e.addScoreboardTag("ss_holo_crate"); e.addScoreboardTag("ss_crate_fx"); e.setTransformation(tf(pos, rot, v(k))); });
        parts.add(d); return d;
    }
    private static ItemStack model(String id) { ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); it.setItemMeta(m); return it; }
    private void snd(Sound s, float vol, float pitch) { if (gui) p.playSound(p, s, vol, pitch); else for (Player q : pl.mars.getPlayers()) if (q != p) q.playSound(o, s, vol * .7f, pitch); }
    private void dust(double x, double y, double z, int n, double sp, float size) { if (!gui) pl.mars.spawnParticle(Particle.DUST, o.clone().add(x, y, z), n, sp, sp, sp, 0, new Particle.DustOptions(color, size)); }
    private void crate(float lift, float ry, float rz, float k, int dur) {
        Quaternionf q = new Quaternionf().rotateY(yaw + ry).rotateZ(rz); set(body, new Vector3f(0, lift, 0), q, v(S * k), dur);
        if (t < KEY + charge) set(lid, new Vector3f(0, lift, 0), q, v(S * k), dur);
    }
    /** lístky víka: a = 0 zavřeno, 1 otevřeno */
    private void petals(float a, float lift, int dur) {
        for (int i = 0; i < 4; i++) {   // model se ve hře zobrazí otočený o 180°, proto opačná znaménka
            float sx = i == 0 || i == 3 ? 1 : -1, sz = i < 2 ? 1 : -1; Vector3f u = new Vector3f(sx, 0, sz).normalize(), h = new Vector3f(sx * .41f, 2 / 16f, sz * .41f);
            Quaternionf rot = new Quaternionf().rotateAxis(a * 2.05f, new Vector3f(0, 1, 0).cross(u, new Vector3f())); Vector3f move = new Vector3f(h).sub(rot.transform(new Vector3f(h))).add(new Vector3f(u).mul(a * .06f)).mul(S);
            set(petal[i], q().transform(move).add(0, lift, 0), q().mul(rot), v(S), dur);
        }
    }

    // ---------- časová osa ----------
    @Override public void run() {
        try { step(); } catch (RuntimeException e) { pl.getLogger().warning("Animace bedny: " + e); finish(); }
    }
    private void step() {
        t++;
        if (gui) follow();
        int open = KEY + charge, stop = open + 8 + spin, fly = stop + 44;
        if (t == 0) {
            if (gui) window(); 
            var hand = gui ? new Vector3f(2.6f, -1.6f, 1.6f) : p.getLocation().add(0, 1.1, 0).toVector().subtract(o.toVector()).toVector3f();
            key = show(model("crate_key_" + tier), hand, q().rotateX(-.6f).rotateZ(1.2f), .3f);
            if (!gui) crate(0, 0, 0, 1, 10); snd(Sound.ITEM_ARMOR_EQUIP_CHAIN, 1, 1.4f);
        }
        if (gui && t == 2) { crate(0, 0, 0, 1, 7); set(panel, new Vector3f(0, .72f, -1.5f), q(), new Vector3f(PW, PH, PW), 6); }
        if (gui && t == 5) text(head, .605f, .36f, 5);
        if (t == 1) set(key, at(0, -.32f, 1.5f), q(), v(.9f), 9);
        if (t == 11) { set(key, at(0, -.32f, .88f), q(), v(.9f), 4); snd(Sound.BLOCK_VAULT_INSERT_ITEM, 1, 1); }
        if (t == 15) { set(key, at(0, -.32f, .88f), q().rotateZ(-1.57f), v(.9f), 5); snd(Sound.BLOCK_IRON_TRAPDOOR_OPEN, .8f, 1.6f); }
        if (t == 21) { set(key, at(0, -.32f, .5f), q().rotateZ(-1.57f), v(.01f), 3); for (double[] d : new double[][]{{0, 0}}) { var a = at(0, -.32f, .7f); dust(a.x + d[0], a.y, a.z, 14, .12, 1f); } snd(Sound.BLOCK_BEACON_ACTIVATE, 1, 1.5f); }
        if (t >= KEY && t < open) charge((t - KEY) / (float) charge);
        if (t == open) burst();
        if (gui && t > open + 14 && t < stop - 4 && p.isSneaking()) { t = stop; wheel(open, stop); }   // Shift = přeskočit losování
        else if (t > open && t <= stop) wheel(open, stop);
        if (t == stop + 1) win();
        if (t > stop + 1 && t < fly && (t - stop) % 4 == 0) set(items.get(0), at(0, gui ? 1.4f : .95f, 1.0f), q().rotateY((t - stop) * .07f), v(gui ? 1.2f : 1.05f), 4);
        if (t == fly) {
            var to = gui ? new Vector3f(0, -2.2f, 2.2f) : p.getWorld() == o.getWorld() && p.getLocation().distanceSquared(o) < 400 ? p.getLocation().add(0, 1, 0).toVector().subtract(o.toVector()).toVector3f() : at(0, .3f, 0);
            set(items.get(0), to, q().rotateY(6), v(.15f), 7); set(ray, new Vector3f(0, .2f, 0), q(), new Vector3f(.01f, .2f, .01f), 8); set(glow, new Vector3f(), q(), new Vector3f(S, .01f, S), 10); petals(0, 0, 10); if (gui) { text(head, .605f, .01f, 4); set(body, new Vector3f(), q(), v(.01f), 8); for (Display d : petal) set(d, new Vector3f(), q(), v(.01f), 8); set(glow, new Vector3f(), q(), v(.01f), 8); set(panel, new Vector3f(0, .72f, -1.5f), q(), new Vector3f(PW, .02f, PW), 8); } snd(Sound.ENTITY_BREEZE_IDLE_AIR, .5f, 1.6f);
        }
        if (t == fly + 7) { give(); if (p.isOnline()) p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 1, 1); items.get(0).remove(); }
        if (t == fly + 10) snd(Sound.BLOCK_VAULT_CLOSE_SHUTTER, 1, 1);
        if (t >= fly + 12) finish();
    }

    // ---------- okno na obrazovce ----------
    private static final float PW = 4.0f, PH = 4.0f;
    private ItemDisplay ownBody, ownLid;
    /** okno drží u očí hráče, i když popojde nebo se skrčí */
    private void follow() {
        if (!p.isOnline() || p.getWorld() != o.getWorld()) { finish(); return; }
        Location e = eye(); if (last.getWorld() != e.getWorld() || last.distanceSquared(e) < 1e-4) return;
        last = e; for (Display d : parts) if (d.isValid()) d.teleport(e);
    }
    private void window() {
        panel = show(model("crate_panel_" + tier), new Vector3f(0, .72f, -1.5f), q(), 1); set(panel, new Vector3f(0, .72f, -1.5f), q(), new Vector3f(.05f, .05f, PW), 0);
        ownBody = show(model("crate_" + tier), new Vector3f(), q(), .01f); ownLid = show(model("crate_lid_" + tier), new Vector3f(), q(), .01f); body = ownBody; lid = ownLid;
        head = label(title); text(head, .605f, .01f, 0);
        for (int i = 0; i < 9; i++) sparks.add(show(model("crate_glow_" + tier), new Vector3f(), q(), .001f));
    }
    private TextDisplay label(String s) {
        TextDisplay d = pl.mars.spawn(last, TextDisplay.class, e -> { own(e); e.setPersistent(false); e.text(U.c(Lang.t(p, s))); e.setShadowed(true); e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); e.setBrightness(new Display.Brightness(15, 15)); e.addScoreboardTag("ss_holo_crate"); e.addScoreboardTag("ss_crate_fx"); });
        parts.add(d); return d;
    }
    private void text(Display d, float y, float k, int dur) { if (d == null || !d.isValid()) return; d.setInterpolationDelay(0); d.setInterpolationDuration(dur); d.setTransformation(new Transformation(new Vector3f(0, y, -1.32f), new Quaternionf(), v(k), new Quaternionf())); }
    /** jiskry v okně: při nabíjení krouží a stahují se do bedny, při výbuchu se rozletí */
    private void spark(float u) {
        for (int i = 0; i < sparks.size(); i++) { float ph = (u * 3 + i / 9f) % 1, an = t * .16f + i * TAU / 9 * 2, R = 2.1f * (1 - ph) + .5f; set(sparks.get(i), new Vector3f((float) Math.cos(an) * R, .1f + (1 - ph) * 1.1f, (float) Math.sin(an) * R * .7f), new Quaternionf().rotateY(an).rotateX(an), v(ph < .08f ? .001f : .05f + .09f * ph), ph < .08f ? 0 : 2); }
    }

    /** bedna se chvěje čím dál víc a barevné jiskry se do ní stahují */
    private void charge(float u) {
        if (t % 2 == 0) {
            float a = .015f + u * .07f, lift = tier.equals("legendary") ? .55f * u * u : .12f * u; crate(lift, (r.nextFloat() - .5f) * a * 2, (r.nextFloat() - .5f) * a * 1.6f, 1 - .05f * u, 2);
        }
        if (gui && t % 2 == 0) spark(u);
        int arms = switch (tier) { case "legendary" -> 4; case "rare" -> 3; default -> 2; };
        for (int i = 0; i < arms; i++) { double an = t * .33 + i * TAU / arms, R = 1.9 * (1 - (t * .04 % 1)) + .4; dust(Math.cos(an) * R, -.5 + (1 - R / 2.3) * 1.5, Math.sin(an) * R, 1, 0, 1.1f); }
        int gap = Math.max(3, 10 - (int) (u * 8)); if (t % gap == 0) snd(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, .7f, .7f + u * .8f); if (t % (gap + 1) == 0) snd(Sound.BLOCK_AMETHYST_BLOCK_CHIME, .8f, .7f + u * 1.2f);
    }
    private void burst() {
        float lift = tier.equals("legendary") ? .55f : .12f;
        for (int i = 0; i < 4; i++) petal[i] = show(model("crate_petal_" + tier + "_" + i), new Vector3f(0, lift, 0), q(), S);
        glow = show(model("crate_glow_" + tier), new Vector3f(0, lift, 0), q(), S); ray = show(model("crate_ray_" + tier), new Vector3f(0, .1f, 0), q(), .05f);
        Display wave = show(model("crate_wave_" + tier), new Vector3f(0, -.68f, 0), q(), .4f);
        set(lid, new Vector3f(0, lift, 0), q(), v(.001f), 0);
        for (int i = 0; i < N; i++) items.add(show(i == 0 ? prize : strip.get(i % strip.size()), new Vector3f(0, .2f, 0), q(), .01f));
        snd(Sound.BLOCK_VAULT_OPEN_SHUTTER, 1.2f, .9f); snd(Sound.ENTITY_BREEZE_WIND_BURST, .8f, 1.2f); snd(Sound.BLOCK_TRIAL_SPAWNER_OPEN_SHUTTER, 1, 1);
        if (gui) for (int i = 0; i < sparks.size(); i++) { float an = i * TAU / 9 + .3f; var d = sparks.get(i); set(d, new Vector3f(0, .5f, 0), q(), v(.16f), 0); Vector3f to = new Vector3f((float) Math.cos(an) * 3.1f, 1.1f + (float) Math.sin(an) * 1.9f, .4f);
            Bukkit.getScheduler().runTaskLater(pl, () -> set(d, to, new Quaternionf().rotateZ(3), v(.001f), 16), 2); }
        dust(0, .5, 0, 50, .5, 1.5f); if (!gui) pl.mars.spawnParticle(Particle.END_ROD, o.clone().add(0, .4, 0), tier.equals("legendary") ? 50 : 22, .1, .1, .1, .16);
        // o tick později, ať klient stihne díly vytvořit a pohyb je plynulý
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (isCancelled()) return; petals(1, 0, 7); crate(0, 0, 0, 1, 6); set(glow, new Vector3f(), q(), v(S), 6); set(ray, new Vector3f(0, .95f, 0), q(), new Vector3f(1.35f, 1.7f, 1.35f), 9); set(wave, new Vector3f(0, -.68f, 0), q(), new Vector3f(gui ? 4.2f : 6.5f, 1, gui ? 4.2f : 6.5f), 14); }, 2);
        Bukkit.getScheduler().runTaskLater(pl, () -> set(wave, new Vector3f(0, -.72f, 0), q(), new Vector3f(gui ? 4.6f : 8.5f, .01f, gui ? 4.6f : 8.5f), 4), 16);
        Bukkit.getScheduler().runTaskLater(pl, wave::remove, 20);
    }
    /** kolotoč: přední místo je u hráče, na konci v něm stojí výhra */
    private void wheel(int open, int stop) {
        int k = t - open; if (k < 3) return;
        float u = Math.min(1, (k - 3) / (float) (stop - open - 3)), e = 1 - (float) Math.pow(1 - u, 3.2), grow = Math.min(1, k / 12f), turns = spin / 22f, a = -(1 - e) * turns * TAU;
        int slot = (int) Math.floor((a + TAU / N / 2) / (TAU / N)); if (slot != lastSlot && k > 5) { lastSlot = slot; snd(Sound.BLOCK_NOTE_BLOCK_HAT, .6f, .8f + e * .9f); if (u > .55f) snd(Sound.BLOCK_NOTE_BLOCK_BELL, .35f, .8f + e * .6f); }
        if (k % 2 == 1) return;
        for (int i = 0; i < N; i++) {
            float x = a + i * TAU / N, front = (float) Math.cos(x) * .5f + .5f, R = (gui ? 2.1f : 1.3f) * grow, up = gui ? 1.62f : 1.35f;
            set(items.get(i), at((float) Math.sin(x) * R, (.2f + (up - front * .35f - .2f) * grow), (float) Math.cos(x) * R), q().rotateY(x), v((gui ? .5f + .35f * front * front * front : .34f + .42f * front * front * front) * grow), 2);
        }
        if (k % 8 == 0) crate(0, 0, (r.nextFloat() - .5f) * .03f, 1, 8);
    }
    private void win() {
        for (int i = 1; i < items.size(); i++) set(items.get(i), new Vector3f(0, .15f, 0), q(), v(.01f), 7);
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (int i = 1; i < items.size(); i++) items.get(i).remove(); }, 9);
        set(items.get(0), at(0, gui ? 1.4f : .95f, 1.0f), q(), v(gui ? 1.5f : 1.3f), 5);
        if (gui) { String nm = "&f&l" + prize.getAmount() + "× "; TextDisplay n = label(name != null ? nm + name : nm); if (name == null) n.text(U.c(nm).append(net.kyori.adventure.text.Component.translatable(prize.translationKey()).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)));
            n.setBackgroundColor(Color.fromARGB(210, 24, 14, 18)); n.setTransformation(new Transformation(new Vector3f(0, -.2f, -.93f), new Quaternionf(), v(.01f), new Quaternionf()));
            Bukkit.getScheduler().runTaskLater(pl, () -> { if (n.isValid()) { n.setInterpolationDelay(0); n.setInterpolationDuration(5); n.setTransformation(new Transformation(new Vector3f(0, -.2f, -.93f), new Quaternionf(), v(.34f), new Quaternionf())); } }, 2);
            Bukkit.getScheduler().runTaskLater(pl, n::remove, 42); snd(Sound.UI_TOAST_CHALLENGE_COMPLETE, .7f, 1.3f); snd(Sound.ENTITY_PLAYER_LEVELUP, .8f, 1.4f); return; }
        var w = at(0, 0, 1.0f); TextDisplay tx = pl.mars.spawn(o.clone().add(w.x, 1.65, w.z), TextDisplay.class, d -> { d.setBillboard(Display.Billboard.CENTER); d.setPersistent(false); d.setSeeThrough(false); d.setBrightness(new Display.Brightness(15, 15)); d.setBackgroundColor(Color.fromARGB(150, 20, 12, 16)); d.addScoreboardTag("ss_holo_crate"); d.addScoreboardTag("ss_crate_fx"); });
        p.hideEntity(pl, tx); parts.add(tx);
        if (name != null) Holo.dual(tx, "&f&l" + prize.getAmount() + "× " + name); else tx.text(net.kyori.adventure.text.Component.text(prize.getAmount() + "× ").append(net.kyori.adventure.text.Component.translatable(prize.translationKey())).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
        Bukkit.getScheduler().runTaskLater(pl, tx::remove, 42);
        snd(Sound.UI_TOAST_CHALLENGE_COMPLETE, .7f, 1.3f); snd(Sound.ENTITY_PLAYER_LEVELUP, .8f, 1.4f); dust(w.x, .95, w.z, 30, .35, 1.2f);
        if (tier.equals("legendary")) {
            pl.mars.spawnParticle(Particle.TOTEM_OF_UNDYING, o.clone().add(0, .8, 0), 70, .3, .4, .3, .45);
            pl.mars.spawn(o.clone().add(0, 3.2, 0), Firework.class, f -> { var m = f.getFireworkMeta(); m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.STAR).withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE).trail(true).flicker(true).build()); m.setPower(0); f.setFireworkMeta(m); f.setSilent(true); f.detonate(); });
        }
    }
    private void give() { if (!given) { given = true; give.run(); } }
    private void finish() {
        if (isCancelled()) return; cancel(); give(); for (Display d : parts) d.remove();
        if (!gui) set(lid, new Vector3f(), q(), v(S), 0); if (!gui) set(body, new Vector3f(), q(), v(S), 4); done.run();
    }
}
