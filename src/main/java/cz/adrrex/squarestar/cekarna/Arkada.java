package cz.adrrex.squarestar.cekarna;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** Herní automat před hráčem: obrazovka z pixelů, menu a tři hry. Ovládá se klávesami pohybu, hráč při tom sedí. */
public final class Arkada {
    static final int W = 46, H = 24;
    /** barvy: 0 = zhasnutý pixel */
    private static final int[] PAL = {0x11192B, 0x5CFF7A, 0x2BB34C, 0xFF5D5D, 0xFFD23F, 0xE8F1FF, 0xFF8A1F, 0x4BC8FF, 0x7A86A8, 0xC86BFF};
    private enum Mode { MENU, HAD, DINO, RAKETA, KONEC }
    private static final String[] GAMES = {"HAD", "DINO BĚH", "RAKETKA"};
    private static final String[] HELP = {"W A S D = kam had leze", "MEZERNÍK = skok   S = přikrčit", "MEZERNÍK = zážeh motoru"};

    final Player p; private final Plugin pl; private final Location at; private final Random r = new Random();
    private final int[][] px = new int[H][W], shown = new int[H][W];
    private final TextDisplay[] rows = new TextDisplay[H]; private final List<Entity> all = new ArrayList<>();
    private TextDisplay title, info; private Entity seat;
    private Mode mode = Mode.MENU; private int sel, last, t, score, wait; private boolean jump, duck, jumpHeld; private String status = "";

    /** at = místo, kde hráč sedí a dívá se směrem na jih (+z) */
    public Arkada(Plugin pl, Player p, Location at) { this(pl, p, at, 1, false); }
    /** k = zvětšení celé obrazovky (mobil je malý a blízko); phone = hraje se na místě v ruce, hráč se nikam nepřenáší */
    public Arkada(Plugin pl, Player p, Location at, double k, boolean phone) { this.pl = pl; this.p = p; this.at = at.clone(); if (!phone) this.at.setYaw(0); this.at.setPitch(0); this.k = k; this.phone = phone; open(); }
    private final double k; public final boolean phone; public boolean closed() { return mode == Mode.KONEC; }
    /** bod před hráčem: x doprava od osy, y výška, z dálka; střed zvětšování je v očích */
    private Location loc(double x, double y, double z) { double a = Math.toRadians(at.getYaw()), X = x * k, Z = z * k; return at.clone().add(X * Math.cos(a) - Z * Math.sin(a), EYE + (y - EYE) * k, X * Math.sin(a) + Z * Math.cos(a)); }
    private static final double EYE = 1.62;

    // ---------------- stavba automatu ----------------
    private static final float S = .32f;                                                  // velikost písma obrazovky
    private static final double PW = 9 * .025 * S, PH = 10 * .025 * S;                    // rozměr jednoho pixelu v blocích
    private void only(Entity e) { e.setPersistent(false); e.setVisibleByDefault(false); p.showEntity(pl, e); all.add(e); }
    private void box(double x, double y, double z, double w, double h, double d, Material m, int light) {
        BlockData b = m.createBlockData(); Location l = loc(x - w / 2, y, z);
        only(at.getWorld().spawn(l, BlockDisplay.class, e -> { e.setBlock(b); e.setBrightness(new Display.Brightness(light, light)); e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) (w * k), (float) (h * k), (float) (d * k)), new Quaternionf())); }));
    }
    private TextDisplay text(double y, double z, float scale) {
        Location l = loc(0, y, z); l.setYaw(at.getYaw() + 180);
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, e -> { e.setLineWidth(4000); e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0)); e.setBrightness(new Display.Brightness(15, 15)); e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) (scale * k)), new Quaternionf())); });
        only(d); return d;
    }
    private void open() {
        double w = W * PW, h = H * PH, y0 = 1.62 - h / 2, z = 3.1;
        box(0, y0 - .55, z + .1, w + .7, h + 1.25, .5, Material.BLACK_CONCRETE, 6);         // skříň
        box(0, y0 - .06, z + .05, w + .12, h + .12, .06, Material.BLUE_TERRACOTTA, 3);       // sklo
        for (int s = -1; s <= 1; s += 2) box(s * (w / 2 + .42), y0 - .7, z - .1, .14, h + 1.6, .8, Material.ORANGE_CONCRETE, 13);
        box(0, y0 + h + .7, z - .1, w + .98, .14, .8, Material.ORANGE_CONCRETE, 13); box(0, y0 - .84, z - .3, w + .98, .16, 1, Material.ORANGE_CONCRETE, 13);
        box(-.75, y0 - .68, z - .1, .16, .14, .16, Material.RED_CONCRETE, 15); box(-.45, y0 - .68, z - .1, .16, .14, .16, Material.YELLOW_CONCRETE, 15); box(.6, y0 - .68, z - .1, .1, .34, .1, Material.LIGHT_GRAY_CONCRETE, 12); box(.6, y0 - .4, z - .13, .18, .16, .18, Material.LIME_CONCRETE, 15);
        for (int i = 0; i < H; i++) rows[i] = text(y0 + h - (i + 1) * PH, z, S);
        for (int[] a : shown) Arrays.fill(a, -1);
        title = text(y0 + h + .24, z, 1f); info = text(y0 - .45, z, .62f);
        Location l = at.clone().add(0, SIT, 0); seat = l.getWorld().spawn(l, ItemDisplay.class); only(seat);
        p.teleport(at); seat.addPassenger(p); menu();
    }
    public void close() { mode = Mode.KONEC; for (Entity e : all) e.remove(); all.clear(); if (phone && p.isOnline() && !p.isDead() && p.getWorld() == at.getWorld() && p.getLocation().distanceSquared(at) < 9) { Location l = at.clone(); l.setYaw(p.getLocation().getYaw()); l.setPitch(p.getLocation().getPitch()); p.teleport(l); } }
    private static final double SIT = .6;      // sedící hráč je o tolik níž než sedačka
    public boolean seat(Entity e) { return e == seat; }
    /** řádek pod obrazovkou (třeba „server se aktualizuje“) */
    public void status(String s) { if (!s.equals(status)) { status = s; texts(); } }

    // ---------------- ovládání ----------------
    public void input(boolean up, boolean down, boolean left, boolean right, boolean space) {
        boolean press = space && !jumpHeld; jumpHeld = space; duck = down; if (press) jump = true;
        int now = up ? 1 : down ? 2 : left ? 3 : right ? 4 : 0; boolean fresh = now != 0 && now != last; last = now;
        if (mode == Mode.MENU) {
            if (fresh && now <= 2) { sel = (sel + (now == 1 ? GAMES.length - 1 : 1)) % GAMES.length; snd("hra.vyber", Sound.UI_BUTTON_CLICK, 1.6f); drawMenu(); texts(); }
            else if (press && wait <= 0) start(Mode.values()[sel + 1]);
        } else if (mode == Mode.HAD && fresh) turn(now); 
        if (dead && press && wait <= 0) start(mode);
    }
    /** Shift = zpátky do menu */
    private boolean shiftHeld; public void release() { shiftHeld = false; }                   // držený Shift platí jen jednou
    public void back() { if (shiftHeld) return; shiftHeld = true; if (mode != Mode.MENU) menu(); else if (phone) { snd("zavrit", Sound.UI_BUTTON_CLICK, 1); close(); } }
    private static final NamespacedKey QUIET = new NamespacedKey("squarestar", "mobil_ticho");
    /** mobil má vlastní zvuky (a jdou vypnout), automat a čekárna obyčejné z Minecraftu */
    private void snd(String own, Sound s, float pitch) { if (!phone) p.playSound(p, s, .6f, pitch); else if (own != null && !p.getPersistentDataContainer().has(QUIET)) p.playSound(p, "squarestar:mobil." + own, SoundCategory.MASTER, .6f, 1); }
    private NamespacedKey best() { return new NamespacedKey("squarestar", "arkada_" + (mode == Mode.MENU ? sel : mode.ordinal() - 1)); }
    private int record() { return p.getPersistentDataContainer().getOrDefault(best(), PersistentDataType.INTEGER, 0); }

    // ---------------- smyčka ----------------
    private boolean dead;
    public void tick() {
        if (mode == Mode.KONEC || !p.isOnline()) return;
        if (p.getVehicle() != seat && phone) { close(); return; }
        if (p.getVehicle() != seat && seat.isValid()) { if (p.getWorld() != seat.getWorld() || p.getLocation().distanceSquared(seat.getLocation()) > 4) p.teleport(at); seat.addPassenger(p); }
        t++; if (wait > 0) wait--;
        if (!dead) switch (mode) { case HAD -> { if (t % Math.max(2, 5 - score / 12) == 0) had(); } case DINO -> { if (t % 2 == 0) dino(); } case RAKETA -> { if (t % 2 == 0) raketa(); } default -> { if (t % 10 == 0) drawMenu(); } }
        jump = jump && mode != Mode.MENU && !dead && t % 2 != 0;                             // stisk platí do nejbližšího kroku hry
        flush();
    }
    private void start(Mode m) {
        mode = m; dead = false; score = 0; t = 0; wait = 5; jump = false; snd("hra.start", Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f); clear();
        switch (m) { case HAD -> { snake.clear(); for (int i = 0; i < 4; i++) snake.add(new int[]{8 - i, H / 2}); dx = 1; dy = 0; turns.clear(); food(); drawHad(); } case DINO -> { y = 0; vy = 0; obs.clear(); gap = 24; speed = 1; } case RAKETA -> { y = H / 2.0; vy = 0; obs.clear(); gap = 10; } default -> { } }
        texts();
    }
    private void over() {
        dead = true; wait = 12; boolean rec = score > record(); if (!rec) snd("hra.konec", Sound.ENTITY_GENERIC_EXPLODE, 1.6f); snd(null, Sound.BLOCK_NOTE_BLOCK_BASS, .6f);
        if (rec) { p.getPersistentDataContainer().set(best(), PersistentDataType.INTEGER, score); snd("hra.rekord", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f); }
        fill(9, 7, 28, 10, 0); frame(9, 7, 28, 10, rec ? 4 : 3); word("KONEC", 13, 9, rec ? 4 : 3); texts();
    }
    private void menu() { mode = Mode.MENU; dead = false; score = 0; wait = 5; drawMenu(); texts(); }
    private void texts() {
        title.text(Component.text(mode == Mode.MENU ? "★ SQUARESTAR ARKÁDA ★" : GAMES[mode.ordinal() - 1], TextColor.color(0xFFB03A)).decorate(TextDecoration.BOLD));
        String a = mode == Mode.MENU ? "W / S = vyber   MEZERNÍK = hraj" + (phone ? "   SHIFT = zavřít" : "") : dead ? "MEZERNÍK = znovu   SHIFT = menu" : HELP[mode.ordinal() - 1] + "   SHIFT = menu";
        info.text(Component.text(mode == Mode.MENU ? "Rekord: " + record() : "Skóre: " + score + "   Rekord: " + Math.max(score, record()), TextColor.color(0x5CFF7A)).append(Component.newline()).append(Component.text(a, TextColor.color(0xC9D6EE)))
                .append(status.isEmpty() ? Component.empty() : Component.newline().append(Component.text(status, TextColor.color(0xFFD23F)))));
    }

    // ---------------- kreslení ----------------
    private void clear() { for (int[] a : px) Arrays.fill(a, 0); }
    private void set(int x, int y, int c) { if (x >= 0 && y >= 0 && x < W && y < H) px[y][x] = c; }
    private void fill(int x, int y, int w, int h, int c) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) set(x + i, y + j, c); }
    private void frame(int x, int y, int w, int h, int c) { for (int i = 0; i < w; i++) { set(x + i, y, c); set(x + i, y + h - 1, c); } for (int j = 0; j < h; j++) { set(x, y + j, c); set(x + w - 1, y + j, c); } }
    private void sprite(String[] s, int x, int y, String key, int... c) { for (int j = 0; j < s.length; j++) for (int i = 0; i < s[j].length(); i++) { int k = key.indexOf(s[j].charAt(i)); if (k >= 0) set(x + i, y + j, c[k]); } }
    /** písmena 3×5 */
    private static final Map<Character, String> F = new HashMap<>();
    static { String[] a = {"A 010101111101101", "B 110101110101110", "D 110101101101110", "E 111100110100111", "H 101101111101101", "I 111010010010111", "K 101101110101101", "N 111101101101101", "O 111101101101111", "R 110101110101101", "T 111010010010010", "C 111100100100111", " 000000000000000"}; for (String q : a) F.put(q.charAt(0), q.trim().length() > 15 ? q.substring(q.length() - 15) : "000000000000000"); }
    private void word(String w, int x, int y, int c) { for (char ch : w.toCharArray()) { String g = F.getOrDefault(ch, F.get(' ')); for (int i = 0; i < 15; i++) if (g.charAt(i) == '1') set(x + i % 3, y + i / 3, c); x += 4; } }
    private void drawMenu() {
        clear(); for (int i = 0; i < 14; i++) set((i * 17 + 5) % W, (i * 11 + 3) % H, (i + t / 10) % 4 == 0 ? 5 : 8);
        String[] w = {"HAD", "DINO", "RAKETA"};
        for (int i = 0; i < 3; i++) { int yy = 2 + i * 7; if (i == sel) { fill(3, yy - 1, 40, 7, 0); frame(3, yy - 1, 40, 7, t / 10 % 2 == 0 ? 4 : 6); } word(w[i], 7, yy, i == sel ? 5 : 8); }
        sprite(DINO, 35, 8 - (sel == 1 && t / 10 % 2 == 0 ? 1 : 0), "#o", sel == 1 ? 1 : 2, 0); fill(34, 3, 6, 1, sel == 0 ? 1 : 2); set(39, 4, sel == 0 ? 1 : 2); set(39, 5, 3); sprite(SHIP, 34, 17, "#o*", sel == 2 ? 5 : 8, 7, sel == 2 ? 6 : 8);
    }
    /** pošle jen řádky, které se změnily */
    private void flush() {
        for (int j = 0; j < H; j++) {
            if (Arrays.equals(px[j], shown[j])) continue; System.arraycopy(px[j], 0, shown[j], 0, W);
            var b = Component.text(); for (int i = 0; i < W; ) { int k = i; while (k < W && px[j][k] == px[j][i]) k++; b.append(Component.text("█".repeat(k - i), TextColor.color(PAL[px[j][i]]))); i = k; } rows[j].text(b.build());
        }
    }

    // ---------------- had ----------------
    private final Deque<int[]> snake = new ArrayDeque<>(); private final Deque<Integer> turns = new ArrayDeque<>(); private int dx, dy; private int[] apple = {0, 0};
    private void turn(int k) { if (turns.size() < 3) turns.add(k); }
    private void food() { do apple = new int[]{1 + r.nextInt(W - 2), 1 + r.nextInt(H - 2)}; while (snake.stream().anyMatch(q -> q[0] == apple[0] && q[1] == apple[1])); }
    private void had() {
        while (!turns.isEmpty()) { int k = turns.poll(), nx = k == 3 ? -1 : k == 4 ? 1 : 0, ny = k == 1 ? -1 : k == 2 ? 1 : 0; if (nx == -dx && ny == -dy || nx == dx && ny == dy) continue; dx = nx; dy = ny; break; }
        int[] h = {snake.peekFirst()[0] + dx, snake.peekFirst()[1] + dy}; boolean eat = h[0] == apple[0] && h[1] == apple[1]; if (!eat) snake.pollLast();
        if (h[0] < 1 || h[1] < 1 || h[0] > W - 2 || h[1] > H - 2 || snake.stream().anyMatch(q -> q[0] == h[0] && q[1] == h[1])) { over(); return; }
        snake.addFirst(h); if (eat) { score++; snd("hra.jidlo", Sound.ENTITY_GENERIC_EAT, 1.4f); snd(null, Sound.BLOCK_NOTE_BLOCK_BIT, 1 + Math.min(1, score * .03f)); food(); texts(); }
        drawHad();
    }
    private void drawHad() { clear(); frame(0, 0, W, H, 8); int i = 0; for (int[] q : snake) set(q[0], q[1], i++ == 0 ? 4 : i % 4 < 2 ? 1 : 2); set(apple[0], apple[1], 3); }

    // ---------------- dino ----------------
    private static final String[] DINO = {"  ###", "  #o#", "# ###", "#### ", " ### ", " # # "}, DUCK = {"      ###", "#######o#", " ########", " # #     "}, SHIP = {" *  ###  ", "** ##oo# ", " *  ###  "};
    private double y, vy, speed; private int gap; private final List<double[]> obs = new ArrayList<>();
    private void dino() {
        int gr = H - 4; speed = Math.min(2.4, 1 + score / 260.0); if (++score % 100 == 0) snd("hra.bod", Sound.BLOCK_NOTE_BLOCK_BELL, 1.6f); if (score % 5 == 0) texts();
        if (jump && y == 0) { vy = 2.05; snd("hra.skok", Sound.ENTITY_SLIME_JUMP_SMALL, 1.5f); }
        y += vy; vy -= duck ? .52 : .27; if (y <= 0) { y = 0; vy = 0; }
        if (--gap <= 0) { boolean bird = score > 220 && r.nextInt(4) == 0; obs.add(new double[]{W + 1, bird ? 1 : 0, bird ? 4 + r.nextInt(2) * 2 : 3 + r.nextInt(3)}); gap = (int) ((20 + r.nextInt(18)) / Math.sqrt(speed)) + 6; }
        clear(); for (int i = 0; i < W; i++) { set(i, gr, 8); if ((i * 7 + (int) (score * speed)) % 13 == 0) set(i, gr + 2, 8); }
        for (int i = 0; i < 3; i++) { int cx = Math.floorMod(W - score / 3 - i * 19, W + 8) - 6; fill(cx, 3 + i * 2, 5, 1, 8); fill(cx + 1, 2 + i * 2, 3, 1, 8); }
        boolean dk = duck && y == 0; String[] s = dk ? DUCK : DINO; int sy = gr - s.length - (int) Math.round(y); boolean hit = false;
        obs.removeIf(o -> (o[0] -= speed) < -5);
        for (double[] o : obs) { int ox = (int) Math.round(o[0]), oh = (int) o[2]; if (o[1] == 0) { fill(ox, gr - oh, 1, oh, 2); set(ox - 1, gr - oh + 1, 2); set(ox + 1, gr - oh + 1 + (oh > 3 ? 1 : 0), 2); } else { int by = gr - oh - 1; fill(ox, by, 4, 1, 9); set(ox + 1 + score / 4 % 2, by - 1 + score / 4 % 2 * 2, 9); set(ox - 1, by, 4); } }
        for (int j = 0; j < s.length; j++) for (int i = 0; i < s[j].length(); i++) if (s[j].charAt(i) == '#') { int X = 5 + i, Y = sy + j; if (Y >= 0 && Y < gr && (px[Y][X] == 2 || px[Y][X] == 9)) hit = true; }
        sprite(s, 5, sy, "#o", 1, 0); if (y == 0 && !dk) { boolean f = score / 3 % 2 == 0; set(6, gr - 1, f ? 1 : 0); set(8, gr - 1, f ? 0 : 1); }
        if (hit) over();
    }

    // ---------------- raketka mezi asteroidy ----------------
    private void raketa() {
        if (jump) { vy = -1.15; snd("hra.motor", Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.7f); } vy = Math.min(1.3, vy + .17); y += vy;
        if (--gap <= 0) { obs.add(new double[]{W, 3 + r.nextInt(H - 14), 0}); gap = Math.max(17, 24 - score / 6); }
        clear(); for (int i = 0; i < 16; i++) set(Math.floorMod(i * 23 - t / (2 + i % 3 * 2), W), (i * 7 + 2) % H, i % 3 == 0 ? 5 : 8);
        obs.removeIf(o -> --o[0] < -4); int sy = (int) Math.round(y); boolean hit = sy < 0 || sy > H - 3;
        for (double[] o : obs) { int ox = (int) o[0], g = (int) o[1], op = Math.max(7, 9 - score / 15); fill(ox, 0, 3, g, 6); fill(ox, g + op, 3, H, 6); fill(ox - 1, g - 1, 5, 1, 4); fill(ox - 1, g + op, 5, 1, 4); if (o[2] == 0 && ox < 7) { o[2] = 1; score++; snd("hra.bod", Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f); texts(); } }
        for (int j = 0; j < 3; j++) for (int i = 2; i < 8; i++) if (SHIP[j].charAt(i) != ' ') { int Y = sy + j; if (Y >= 0 && Y < H && (px[Y][6 + i] == 6 || px[Y][6 + i] == 4)) hit = true; }
        sprite(SHIP, 6, sy, "#o*", 5, 7, vy < 0 ? 6 : 3); if (hit) over();
    }
}
