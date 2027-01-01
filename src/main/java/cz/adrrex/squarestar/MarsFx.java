package cz.adrrex.squarestar;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.*;

import java.lang.Math;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Život v lobby na Marsu: láva vyskakuje z jezírek a sopky, po zemi se plazí mlha a na Nový rok svítí nápis s ohňostrojem. */
public final class MarsFx {
    private static final String TAG = "ss_marsfx"; private static final double G = .032; private static final int R = 64, MAX = 48;
    private final SquareStar pl; private final World w; private int t;
    public MarsFx(SquareStar pl) {
        this.pl = pl; w = pl.mars; for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        for (int x = -R >> 4; x <= R >> 4; x++) for (int z = -R >> 4; z <= 112 >> 4; z++) todo.add(new int[]{x, z});
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 100, 1);
    }
    private static ItemStack model(String id) { ItemStack i = new ItemStack(Material.PAPER); var m = i.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", id)); i.setItemMeta(m); return i; }
    private static double rnd(double a, double b) { return ThreadLocalRandom.current().nextDouble(a, b); }
    private static int rnd(int n) { return ThreadLocalRandom.current().nextInt(n); }
    private void tick() {
        t++; if (t % 2 == 0 && !todo.isEmpty()) scan(); boolean live = !w.getPlayers().isEmpty(); blobs();
        if (live && t % 11 == 0) pop(); if (t % 20 == 0) fog(live); if (t % 200 == 1 && newYear() != (wish.size() > 0)) { if (newYear()) sign(); else { wish.forEach(Entity::remove); wish.clear(); } }
        if (!wish.isEmpty()) { if (live && t % 3 == 0) wave(t * .09); if (live) sky(); }
    }

    // ---------------- láva ----------------
    private record Blob(ItemDisplay d, Vector3d p, Vector3d v, double floor, float s, float spin) { }
    private final List<int[]> todo = new ArrayList<>(), lava = new ArrayList<>(); private final List<Blob> blobs = new ArrayList<>(); private static final ItemStack DROP = model("lava_kapka");
    /** jednou po startu najde hladiny lávy (každé 2 ticky jeden chunk) */
    private void scan() {
        int[] c = todo.remove(0); if (!w.isChunkGenerated(c[0], c[1])) return; w.getChunkAtAsync(c[0], c[1]).thenAccept(k -> { ChunkSnapshot s = k.getChunkSnapshot(false, false, false);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = Lobby.Y - 12; y < Lobby.Y + 60; y++) if (s.getBlockType(x, y, z) == Material.LAVA && s.getBlockType(x, y + 1, z).isAir()) lava.add(new int[]{c[0] * 16 + x, y, c[1] * 16 + z}); });
    }
    private void pop() {
        if (lava.isEmpty() || blobs.size() > MAX) return; int[] a = null; for (int i = 0; i < 24 && a == null; i++) { int[] q = lava.get(rnd(lava.size())); for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(new Location(w, q[0], q[1], q[2])) < 70 * 70) { a = q; break; } } if (a == null) return;
        boolean big = rnd(9) == 0; int n = big ? 10 : 2 + rnd(3); Location l = new Location(w, a[0] + .5, a[1] + .95, a[2] + .5); w.spawnParticle(Particle.LAVA, l, big ? 14 : 4, .3, .05, .3, 0, null, true); w.spawnParticle(Particle.FLAME, l, big ? 18 : 4, .2, .1, .2, big ? .09 : .04, null, true); w.playSound(l, Sound.BLOCK_LAVA_POP, SoundCategory.AMBIENT, 1, (float) rnd(.6, 1.1)); if (big) { w.spawnParticle(Particle.LARGE_SMOKE, l, 8, .3, .5, .3, .02, null, true); w.playSound(l, Sound.ITEM_BUCKET_EMPTY_LAVA, SoundCategory.AMBIENT, 1, .6f); w.playSound(l, Sound.ENTITY_BLAZE_SHOOT, SoundCategory.AMBIENT, .4f, .5f); }
        for (int i = 0; i < n; i++) {
            int[] b = near(a); double up = big ? rnd(.34, .56) : rnd(.2, .36), time = 2 * up / G, tx = b[0] + rnd(.25, .75), tz = b[2] + rnd(.25, .75); float s = (float) (big ? rnd(.28, .6) : rnd(.18, .38)); Location at = l.clone().add(rnd(-.2, .2), 0, rnd(-.2, .2));   // kapka vždy spadne zpátky do lávy
            ItemDisplay d = w.spawn(at, ItemDisplay.class, e -> { e.setItemStack(DROP); e.setPersistent(false); e.addScoreboardTag(TAG); e.setBrightness(new Display.Brightness(15, 15)); e.setTeleportDuration(1); e.setInterpolationDuration(1); e.setViewRange(1.6f); e.setTransformation(shape(s, 0, up)); });
            blobs.add(new Blob(d, new Vector3d(at.getX(), at.getY(), at.getZ()), new Vector3d((tx - at.getX()) / time, up, (tz - at.getZ()) / time), a[1] + .8, s, (float) rnd(-.25, .25)));
        }
    }
    /** jiné místo té samé hladiny nejvýš 2 bloky daleko */
    private int[] near(int[] a) { int[] o = a; int n = 0; for (int[] q : lava) if (q[1] == a[1] && Math.abs(q[0] - a[0]) <= 2 && Math.abs(q[2] - a[2]) <= 2 && rnd(++n) == 0) o = q; return o; }
    private static Transformation shape(float s, float spin, double vy) { float k = (float) Math.min(.5, Math.abs(vy) * 1.1); return new Transformation(new Vector3f(), new Quaternionf().rotateY(spin), new Vector3f(s * (1 - k * .5f), s * (1 + k), s * (1 - k * .5f)), new Quaternionf()); }
    private void blobs() {
        for (var it = blobs.iterator(); it.hasNext(); ) { Blob b = it.next(); b.p.add(b.v); b.v.y -= G; Location l = new Location(w, b.p.x, b.p.y, b.p.z);
            if (!b.d.isValid() || b.v.y < 0 && b.p.y <= b.floor) { b.d.remove(); it.remove(); w.spawnParticle(Particle.LAVA, l.add(0, .2, 0), 2, .1, 0, .1, 0, null, true); if (rnd(3) == 0) w.playSound(l, Sound.BLOCK_LAVA_POP, SoundCategory.AMBIENT, .5f, (float) rnd(.9, 1.4)); continue; }
            b.d.teleport(l); b.d.setInterpolationDelay(0); b.d.setTransformation(shape(b.s, b.spin * t, b.v.y)); if (t % 3 == 0) w.spawnParticle(rnd(2) == 0 ? Particle.SMALL_FLAME : Particle.FALLING_LAVA, l, 1, .05, .05, .05, 0);
        }
    }

    // ---------------- mlha ----------------
    private static final class Puff { ItemDisplay d; double a, r, y; float s; int life, age; }
    private final List<Puff> fog = new ArrayList<>(); private static final ItemStack[] MIST = {model("mlha_1"), model("mlha_2"), model("mlha_3")}; private static final int PUFFS = 34;
    /** chuchvalce se pomalu plazí kolem kopule, na začátku narostou a na konci se rozplynou */
    private void fog(boolean live) {
        if (!live) { if (!fog.isEmpty()) { fog.forEach(f -> f.d.remove()); fog.clear(); } return; } if (fog.size() < PUFFS) for (int i = 0; i < (fog.isEmpty() ? 16 : 2); i++) puff();
        for (var it = fog.iterator(); it.hasNext(); ) { Puff f = it.next(); if (++f.age > f.life || !f.d.isValid()) { f.d.remove(); it.remove(); continue; } f.a += .012 * (34 / f.r); double x = Math.cos(f.a) * f.r, z = Math.sin(f.a) * f.r; double y = ground(x, z); if (!Double.isNaN(y)) f.y += (y - f.y) * .25; f.d.teleport(new Location(w, x, f.y, z)); size(f, 22); }
    }
    private static void size(Puff f, int time) { float k = (float) Math.sin(Math.PI * Math.min(1, Math.max(0, f.age / (double) f.life))); k = (float) Math.sqrt(k); f.d.setInterpolationDelay(0); f.d.setInterpolationDuration(time); f.d.setTransformation(new Transformation(new Vector3f(0, f.s * .17f * k, 0), new Quaternionf(), new Vector3f(f.s * k, f.s * .42f * k, f.s * k), new Quaternionf())); }
    private double ground(double x, double z) { int bx = (int) Math.floor(x), bz = (int) Math.floor(z); if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN; for (int y = Lobby.Y + 6; y > Lobby.Y - 8; y--) if (w.getBlockAt(bx, y, bz).getType().isSolid()) return y + 1; return Double.NaN; }
    private void puff() {
        Puff f = new Puff(); f.a = rnd(0, Math.PI * 2); f.r = rnd(Lobby.D + 4, 53); double x = Math.cos(f.a) * f.r, z = Math.sin(f.a) * f.r; f.y = ground(x, z); if (Double.isNaN(f.y)) return; f.s = (float) rnd(7, 13); f.life = 18 + rnd(24); ItemStack m = MIST[rnd(3)];
        f.d = w.spawn(new Location(w, x, f.y, z), ItemDisplay.class, e -> { e.setItemStack(m); e.setPersistent(false); e.addScoreboardTag(TAG); e.setBillboard(Display.Billboard.VERTICAL); e.setBrightness(new Display.Brightness(11, 11)); e.setTeleportDuration(21); e.setViewRange(1.8f); e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.01f, .01f, .01f), new Quaternionf())); }); fog.add(f);
    }

    // ---------------- Nový rok ----------------
    private static final ZoneId ZONE = ZoneId.of("Europe/Prague"); private final List<TextDisplay> wish = new ArrayList<>(); private static final int DEPTH = 3; private static final String[] COL = {"#FFF6B0", "#FFE25A", "#FFC83A", "#FFE25A"};
    /** 31. prosince až 7. ledna; config lobby.novy-rok: auto / on / off */
    private boolean newYear() { String m = String.valueOf(pl.getConfig().get("lobby.novy-rok", "auto")); if (m.equals("on") || m.equals("true")) return true; if (m.equals("off") || m.equals("false")) return false; LocalDate d = LocalDate.now(ZONE); return d.getMonthValue() == 12 && d.getDayOfMonth() == 31 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 7; }
    private static int year() { LocalDate d = LocalDate.now(ZONE); return d.getMonthValue() > 6 ? d.getYear() + 1 : d.getYear(); }
    public boolean command(org.bukkit.command.CommandSender s, String a) { if (!List.of("on", "off", "auto").contains(a)) { s.sendMessage(U.c("&7/ss novyrok &fon|off|auto")); return true; } pl.getConfig().set("lobby.novy-rok", a); pl.saveConfig(); t = 200; s.sendMessage(U.c("&aNovoroční nápis a ohňostroj: &f" + a)); return true; }
    private static final float SIZE = 11; private static final double DROPY = 7.6; private String text = "";
    private Location base() { return new Location(w, .5, Lobby.Y + 27 - DROPY, 44.5, 180, 0); }
    private void sign() {
        text = "ŠŤASTNÝ NOVÝ ROK " + year(); Location l = base();
        for (int i = 0; i < text.length(); i++) { if (text.charAt(i) == ' ') continue; String c = String.valueOf(text.charAt(i)); for (int k = DEPTH; k >= 0; k--) { boolean top = k == 0; String col = top ? COL[i % 4] : k == DEPTH ? "#3A2406" : "#A8741A"; wish.add(w.spawn(l, TextDisplay.class, e -> { e.text(Component.text(c).decorate(TextDecoration.BOLD).color(TextColor.fromHexString(col))); e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); e.setBrightness(new Display.Brightness(15, 15)); e.setViewRange(8); e.setPersistent(false); e.addScoreboardTag(TAG); })); } }
        wave(0);
    }
    /** písmena se vlní a po zlatých přebíhá bílý lesk */
    private void wave(double ph) {
        float s = SIZE, lw = 7 * s / 40; int n = text.length(), j = 0; int shine = (int) (t / 3 % (n + 22));
        for (int i = 0; i < n; i++) { if (text.charAt(i) == ' ') continue; double q = ph + i * .45; for (int k = DEPTH; k >= 0; k--) { TextDisplay d = wish.get(j++); d.setInterpolationDelay(0); d.setInterpolationDuration(3); d.setTransformation(new Transformation(new Vector3f((i - (n - 1) / 2f) * lw, (float) Math.sin(q) * s * .05f - k * s * .005f, -k * s * .014f), new Quaternionf().rotateZ((float) Math.sin(q + 1.2) * .1f), new Vector3f(s, s, s), new Quaternionf())); if (k == 0 && (shine == i || shine == i + 2)) d.text(Component.text(String.valueOf(text.charAt(i))).decorate(TextDecoration.BOLD).color(TextColor.fromHexString(shine == i ? "#FFFFFF" : COL[i % 4]))); } }
    }
    private static final Color[] FIRE = {Color.fromRGB(0xFFD23A), Color.fromRGB(0xFF4A3A), Color.fromRGB(0x4AC8FF), Color.fromRGB(0x5CFF7A), Color.fromRGB(0xFF6AD8), Color.fromRGB(0xB07AFF), Color.fromRGB(0xFF8A2A), Color.WHITE};
    private static final FireworkEffect.Type[] KIND = {FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.BURST, FireworkEffect.Type.STAR, FireworkEffect.Type.BALL};
    private int next;
    /** ohňostroj za nápisem: pořád po jedné dvou raketách, jednou za minutu velké finále a letopočet z jisker */
    private void sky() {
        int k = t % 1200; if (k >= 960 && k < 1060) { if (k % 7 == 0) rocket((k - 1010) / 50.0 * 34, 52, true); return; } if (k == 1090 || k == 1100 || k == 1112) { digits(k == 1090); return; }
        if (k > 1060 && k < 1160 || --next > 0) return; next = 34 + rnd(40); for (int i = 0; i < 1 + rnd(2); i++) rocket(rnd(-36, 36), rnd(48, 66), false);
    }
    private void rocket(double x, double z, boolean big) {
        w.spawn(new Location(w, x, Lobby.Y + 14, z), Firework.class, f -> { var m = f.getFireworkMeta(); Color a = FIRE[rnd(FIRE.length)], b = FIRE[rnd(FIRE.length)]; m.addEffect(FireworkEffect.builder().with(KIND[rnd(KIND.length)]).withColor(a, b).withFade(FIRE[rnd(FIRE.length)]).flicker(rnd(2) == 0).trail(big || rnd(2) == 0).build()); if (big) m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL).withColor(Color.WHITE).flicker(true).build()); m.setPower(1); f.setFireworkMeta(m); f.setPersistent(false); f.addScoreboardTag(TAG); f.setTicksToDetonate(20 + rnd(12)); });
    }
    private static final String[] DIG = {"01110100011001110101110011000101110", "00100011000010000100001000010001110", "01110100010000100010001000100011111", "11111000100010000010000011000101110", "00010001100101010010111110001000010", "11111100001111000001000011000101110", "00110010001000011110100011000101110", "11111000010001000100010000100001000", "01110100011000101110100011000101110", "01110100011000101111000010001001100"};
    private void digits(boolean first) {
        String y = String.valueOf(year()); double cx = .5, cy = Lobby.Y + 38, z = 47; for (int i = 0; i < y.length(); i++) { String g = DIG[y.charAt(i) - '0']; for (int p = 0; p < 35; p++) if (g.charAt(p) == '1') for (int q = 0; q < 2; q++) w.spawnParticle(Particle.END_ROD, new Location(w, cx - ((i * 6 + p % 5) - 11) * 1.1 + rnd(-.2, .2), cy + (6 - p / 5) * 1.1 + rnd(-.2, .2), z), 1, 0, 0, 0, 0, null, true); }
        if (first) { Location l = new Location(w, .5, Lobby.Y + 30, 30); w.playSound(l, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, SoundCategory.AMBIENT, 4, .8f); w.playSound(l, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundCategory.AMBIENT, 4, 1); }
    }
}
