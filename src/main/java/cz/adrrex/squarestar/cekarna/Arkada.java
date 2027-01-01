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
    private enum Mode { MENU, HAD, DINO, RAKETA, KONEC, VLASTNI, EDITOR }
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
    /** hra od hráče: edit = kreslení mapy; end dostane výsledek (−1 = jen zavřeno nebo uloženo) */
    public interface End { void done(int score, boolean won); }
    public Arkada(Plugin pl, Player p, Location at, double k, Hra h, boolean edit, End end) { this.pl = pl; this.p = p; this.at = at.clone(); this.at.setPitch(0); this.k = k; this.phone = true; this.h = h; this.edit = edit; this.end = end; open(); }
    private Hra h; private boolean edit; private End end;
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
        kU = up; kD = down; kL = left; kR = right;
        int now = up ? 1 : down ? 2 : left ? 3 : right ? 4 : 0; boolean fresh = now != 0 && now != last; last = now;
        if (mode == Mode.MENU) {
            if (fresh && now <= 2) { sel = (sel + (now == 1 ? GAMES.length - 1 : 1)) % GAMES.length; snd("hra.vyber", Sound.UI_BUTTON_CLICK, 1.6f); drawMenu(); texts(); }
            else if (press && wait <= 0) start(Mode.values()[sel + 1]);
        } else if ((mode == Mode.HAD || mode == Mode.VLASTNI && h.type == Hra.HAD) && fresh) turn(now);
        else if (mode == Mode.EDITOR) { if (now != 0 && fresh) { move(now); rep = 7; } if (press) paint(true); }
        if (dead && press && wait <= 0) start(mode);
    }
    /** Shift = zpátky do menu */
    private boolean shiftHeld; public void release() { shiftHeld = false; }                   // držený Shift platí jen jednou
    public void back() { if (shiftHeld) return; shiftHeld = true; if (h != null) { close(); end.done(-1, false); } else if (mode != Mode.MENU) menu(); else if (phone) { snd("zavrit", Sound.UI_BUTTON_CLICK, 1); close(); } }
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
        if (!dead) switch (mode) { case HAD -> { if (t % Math.max(2, 5 - score / 12) == 0) had(); } case DINO -> { if (t % 2 == 0) dino(); } case RAKETA -> { if (t % 2 == 0) raketa(); } case VLASTNI -> { if (h.type == Hra.HAD) { if (t % (7 - h.speed) == 0) had(); } else if (h.type == Hra.CHUZE || h.type == Hra.PLOSINA) walk(); else if (t % 2 == 0) skok(); } case EDITOR -> edit(); default -> { if (t % 10 == 0) drawMenu(); } }
        jump = jump && mode != Mode.MENU && !dead && t % 2 != 0;                             // stisk platí do nejbližšího kroku hry
        flush();
    }
    private void start(Mode m) {
        mode = m; dead = false; score = 0; t = 0; wait = 5; jump = false; snd("hra.start", Sound.BLOCK_NOTE_BLOCK_PLING, 1.6f); clear();
        switch (m) { case HAD -> { snake.clear(); for (int i = 0; i < 4; i++) snake.add(new int[]{8 - i, H / 2}); dx = 1; dy = 0; turns.clear(); food(); drawHad(); } case DINO -> { y = 0; vy = 0; obs.clear(); gap = 24; speed = 1; } case RAKETA -> { y = H / 2.0; vy = 0; obs.clear(); gap = 10; } case VLASTNI -> { if (h.type == Hra.HAD) { snake.clear(); for (int i = 0; i < 4; i++) snake.add(new int[]{8 - i, 12}); dx = 1; dy = 0; turns.clear(); food(); drawHad(); } else { pos = 0; ux = 4; fy = 0; vy = h.type == Hra.LET ? 1.5 : 0; ground = h.type != Hra.LET; coins = 0; part = 0; got.clear(); tries++; if (h.type == Hra.LET) fy = 8; goal = h.hasGoal(); foes(); drawSkok(); } } case EDITOR -> { } default -> { } }
        texts();
    }
    private void over() { if (h != null) { finish(false); return; } overOld(); }
    /** konec hry od hráče */
    private void finish(boolean won) {
        dead = true; wait = won ? 20 : 8; snd(won ? "hra.rekord" : "hra.konec", won ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_GENERIC_EXPLODE, 1.3f);
        if (won) { fill(9, 7, 28, 10, 0); frame(9, 7, 28, 10, 4); word("HOTOVO", 12, 9, 4); } else { fill(9, 7, 28, 10, 0); frame(9, 7, 28, 10, 3); word("KONEC", 13, 9, 3); } end.done(h.type == Hra.HAD ? score : won ? 100 + coins : score, won); texts();
    }
    private void overOld() {
        dead = true; wait = 12; boolean rec = score > record(); if (!rec) snd("hra.konec", Sound.ENTITY_GENERIC_EXPLODE, 1.6f); snd(null, Sound.BLOCK_NOTE_BLOCK_BASS, .6f);
        if (rec) { p.getPersistentDataContainer().set(best(), PersistentDataType.INTEGER, score); snd("hra.rekord", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f); }
        fill(9, 7, 28, 10, 0); frame(9, 7, 28, 10, rec ? 4 : 3); word("KONEC", 13, 9, rec ? 4 : 3); texts();
    }
    private void menu() { if (h != null) { if (edit) { mode = Mode.EDITOR; cx = 2; cy = h.type == Hra.HAD ? 2 : 0; drawEdit(); texts(); } else start(Mode.VLASTNI); return; } mode = Mode.MENU; dead = false; score = 0; wait = 5; drawMenu(); texts(); }
    private void texts() {
        if (h != null) {
            title.text(Component.text((edit ? "✎ " : "") + h.name, TextColor.color(0xFFB03A)).decorate(TextDecoration.BOLD)); boolean had = h.type == Hra.HAD;
            String a = edit ? had ? "WASD = pohyb   MEZERNÍK = zeď / guma   SHIFT = uložit" : "WASD = pohyb   MEZERNÍK = položit   KOLEČKO = díl   SHIFT = uložit" : dead ? "MEZERNÍK = znovu   SHIFT = zavřít" : Hra.POPIS[h.type].replace("Jí a roste", "WASD = kam had leze") + "   SHIFT = zavřít";
            String b = edit ? had ? "Jablka padají náhodně" : "Díl: " + Hra.DIL[brush] + "   " + (cx + 1) + "/" + h.len() : had ? "Jablka: " + score + " / " + h.goal : score + " %   Mince: " + coins + "   Pokus: " + tries;
            info.text(Component.text(b, TextColor.color(0x5CFF7A)).append(Component.newline()).append(Component.text(a, TextColor.color(0xC9D6EE)))); return;
        }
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
    static { String[] a = {"A 010101111101101", "B 110101110101110", "D 110101101101110", "E 111100110100111", "H 101101111101101", "I 111010010010111", "K 101101110101101", "N 111101101101101", "O 111101101101111", "R 110101110101101", "T 111010010010010", "C 111100100100111", "V 101101101101010", " 000000000000000"}; for (String q : a) F.put(q.charAt(0), q.trim().length() > 15 ? q.substring(q.length() - 15) : "000000000000000"); }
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
    private void food() { do apple = new int[]{1 + r.nextInt(W - 2), 1 + r.nextInt(H - 2)}; while (h != null && (h.had[apple[1]][apple[0]] == 1 || shut(apple[0], apple[1])) || snake.stream().anyMatch(q -> q[0] == apple[0] && q[1] == apple[1])); }
    private void had() {
        while (!turns.isEmpty()) { int k = turns.poll(), nx = k == 3 ? -1 : k == 4 ? 1 : 0, ny = k == 1 ? -1 : k == 2 ? 1 : 0; if (nx == -dx && ny == -dy || nx == dx && ny == dy) continue; dx = nx; dy = ny; break; }
        int[] h = {snake.peekFirst()[0] + dx, snake.peekFirst()[1] + dy}; if (this.h != null && this.h.wrap) { h[0] = Math.floorMod(h[0] - 1, W - 2) + 1; h[1] = Math.floorMod(h[1] - 1, H - 2) + 1; } boolean eat = h[0] == apple[0] && h[1] == apple[1]; if (!eat) snake.pollLast();
        if (h[0] < 1 || h[1] < 1 || h[0] > W - 2 || h[1] > H - 2 || this.h != null && this.h.had[h[1]][h[0]] == 1 || snake.stream().anyMatch(q -> q[0] == h[0] && q[1] == h[1])) { over(); return; }
        snake.addFirst(h); if (eat) { score++; snd("hra.jidlo", Sound.ENTITY_GENERIC_EAT, 1.4f); snd(null, Sound.BLOCK_NOTE_BLOCK_BIT, 1 + Math.min(1, score * .03f)); if (this.h != null && score >= this.h.goal) { drawHad(); finish(true); return; } food(); texts(); }
        drawHad();
    }
    /** políčko úplně obklopené zdmi: jablko by nešlo sebrat */
    private boolean shut(int x, int y) { int n = 0; for (int[] q : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int a = x + q[0], b = y + q[1]; if (a < 1 || b < 1 || a > W - 2 || b > H - 2 || h.had[b][a] == 1) n++; } return n >= 3; }
    private static final int[][] THEME = {{1, 2}, {7, 8}, {9, 8}, {6, 4}};
    private void drawHad() { clear(); int[] c = h == null ? THEME[0] : THEME[h.color & 3]; if (h == null || !h.wrap) frame(0, 0, W, H, 8); if (h != null) for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (h.had[y][x] == 1) set(x, y, 8); int i = 0; for (int[] q : snake) set(q[0], q[1], i++ == 0 ? h != null && h.color == 3 ? 5 : 4 : i % 4 < 2 ? c[0] : c[1]); set(apple[0], apple[1], 3); }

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

    // ---------------- skokan (hra od hráče): kostka běží sama, políčko = 2×2 pixely ----------------
    private static final int PX = 10, GR = H - 3; private double fy; private int pos, coins, tries; private boolean ground; private final Set<Integer> got = new HashSet<>();
    private boolean kU, kD, kL, kR;
    private int tile(int px, int h) { if (h < 0 || px < 0) return 0; int x = px / 2, y = h / 2; return y >= Hra.SH || x >= this.h.len() ? 0 : this.h.map[y][x]; }
    private boolean solid(int px, int h) { return tile(px, h) == Hra.BLOK; }
    private boolean pit(int px) { return px >= 0 && px / 2 < h.len() && h.map[0][px / 2] == Hra.JAMA; }
    /** jeden pixel vpřed; oblouk skoku závisí na dráze, takže je při každé rychlosti stejný */
    private void step() {
        pos++; int x = pos + PX, f = (int) Math.round(fy); if (solid(x + 1, f) || solid(x + 1, f + 1)) { if (solid(x + 1, f) && !solid(x + 1, f + 1) && !solid(x + 1, f + 2) && vy <= 0 && fy > f - .5 && !ground) { fy = f + 1; vy = 0; ground = true; } else { die(); return; } }
        if (h.type == Hra.LET) { if (jump || jumpHeld) { vy = Math.min(1.1, vy + .34); jump = false; } else vy = Math.max(-1.1, vy - .22); double n = Math.max(0, Math.min(Hra.SH * 2 - 2, fy + vy)); int a = (int) Math.round(n); if (solid(x, a) || solid(x + 1, a) || solid(x, a + 1) || solid(x + 1, a + 1)) { die(); return; } if (n == 0 && pit(x) && pit(x + 1)) { die(); return; } if (n == 0 || n == Hra.SH * 2 - 2) vy = 0; fy = n; ground = true; } else if (ground && (jump || jumpHeld)) { vy = 2; ground = false; jump = false; snd("hra.skok", Sound.ENTITY_SLIME_JUMP_SMALL, 1.5f); }
        if (h.type == Hra.LET) { }
        else if (!ground) {
            double n = fy + vy; vy -= .4; int to = (int) Math.round(n); if (n > fy) { if (solid(x, to + 1) || solid(x + 1, to + 1)) { vy = -.2; n = fy; } }
            else for (int q = (int) Math.round(fy) - 1; q >= to - 0; q--) { boolean floor = q < 0 && !(pit(x) && pit(x + 1)); if (floor || solid(x, q) || solid(x + 1, q)) { n = q + 1; vy = 0; ground = true; break; } }
            fy = n; if (fy < -3) { die(); return; }
        } else { int q = (int) Math.round(fy) - 1; boolean floor = q < 0 ? !(pit(x) && pit(x + 1)) : solid(x, q) || solid(x + 1, q); if (!floor) { ground = false; vy = -.2; } }
        if (touch(x)) return;
        int s = Math.min(100, pos * 100 / (h.len() * 2)); if (s != score) { score = s; if (s % 5 == 0) texts(); } if (!goal && pos >= h.len() * 2 || pos >= h.len() * 2 + W) { drawSkok(); if (goal) { die(); return; } score = 100; finish(true); }
    }
    /** políčka a příšery, kterých se postavička dotýká; true = konec */
    private boolean touch(int x) {
        int f = (int) Math.round(fy); for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) { int c = tile(x + i, f + j), key = (x + i) / 2 * 16 + (f + j) / 2; if (c == Hra.OSTEN && ((f + j) % 2 == 0 || (x + i) % 2 == 0)) { die(); return true; } if (c == Hra.CIL) { drawSkok(); score = 100; finish(true); return true; } if (c == Hra.MINCE && got.add(key)) { coins++; snd("hra.bod", Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f); texts(); } if (c == Hra.PRUZINA && vy <= 0 && h.type != Hra.CHUZE && h.type != Hra.LET) { vy = 2.9; ground = false; snd("hra.motor", Sound.ENTITY_SLIME_JUMP, 1.4f); } }
        for (int[] q : foe) { int X = foeX(q); if (Math.abs(X - x) < 2 && Math.abs(q[1] * 2 - f) < 2) { die(); return true; } } return false;
    }
    /** příšery chodí sem a tam, dokud nenarazí na blok nebo jámu: {sloupec, řádek, kam až vlevo, kam až vpravo (pixely)} */
    private final List<int[]> foe = new ArrayList<>();
    private void foes() { foe.clear(); for (int y = 0; y < Hra.SH; y++) for (int x = 0; x < h.len(); x++) if (h.map[y][x] == Hra.PRISERA) { int l = x, q = x; while (l > 6 && x - l < 4 && free(l - 1, y)) l--; while (q < h.len() - 1 && q - x < 4 && free(q + 1, y)) q++; foe.add(new int[]{x, y, l * 2, q * 2}); } }
    private boolean free(int x, int y) { int c = h.map[y][x]; return c != Hra.BLOK && c != Hra.JAMA && c != Hra.OSTEN && (h.type == Hra.CHUZE || h.type == Hra.LET || (y == 0 ? h.map[0][x] != Hra.JAMA : h.map[y - 1][x] == Hra.BLOK)); }
    private int foeX(int[] q) { int w = q[3] - q[2]; if (w == 0) return q[0] * 2; int k = (t / 3 + (q[0] * 2 - q[2])) % (2 * w); return q[2] + (k < w ? k : 2 * w - k); }

    // ---------------- volný pohyb: chůze shora nebo plošinovka ----------------
    private double ux;
    private boolean wall(int x, int f) { return x < 0 || x + 1 >= h.len() * 2 || f < 0 || f + 1 >= Hra.SH * 2 || solid(x, f) || solid(x + 1, f) || solid(x, f + 1) || solid(x + 1, f + 1); }
    private void walk() {
        double v = .25 + h.speed * .12, ax = (kR ? v : 0) - (kL ? v : 0); int f = (int) Math.round(fy); boolean top = h.type == Hra.CHUZE;
        if (ax != 0) { int nx = (int) Math.round(ux + ax); if (!wall(nx, top ? f : Math.min(Hra.SH * 2 - 2, Math.max(0, f)))) ux += ax; }
        int x = (int) Math.round(ux);
        if (top) { double ay = (kU ? v : 0) - (kD ? v : 0); if (ay != 0 && !wall(x, (int) Math.round(fy + ay))) fy += ay; f = (int) Math.round(fy); if (f < 2 && pit(x) && pit(x + 1)) { die(); return; } }
        else {
            if (ground && (jump || jumpHeld)) { vy = 1.05; ground = false; jump = false; snd("hra.skok", Sound.ENTITY_SLIME_JUMP_SMALL, 1.5f); } if (vy > 1.6) vy = 1.5;
            if (!ground) { double n = Math.min(Hra.SH * 2 - 2, fy + vy); vy = Math.max(-1, vy - .1); int to = (int) Math.round(n); if (n >= fy) { if (solid(x, to + 1) || solid(x + 1, to + 1)) { n = fy; vy = -.05; } } else for (int q = f - 1; q >= to - 1; q--) { boolean fl = q < 0 && !(pit(x) && pit(x + 1)); if (q >= to && (fl || solid(x, q) || solid(x + 1, q)) || q == to - 1 && n <= q + 1 && (fl || solid(x, q) || solid(x + 1, q))) { n = q + 1; vy = 0; ground = true; break; } } fy = n; if (fy < -3) { die(); return; } }
            else { int q = f - 1; if (q < 0 ? pit(x) && pit(x + 1) : !solid(x, q) && !solid(x + 1, q)) { ground = false; vy = -.05; } }
        }
        if (touch(x)) return; int s = Math.min(99, x * 100 / (h.len() * 2 - 2)); if (s != score) { score = s; if (s % 5 == 0) texts(); } if (!goal && x >= h.len() * 2 - 3) { drawSkok(); score = 100; finish(true); return; } drawSkok();
    }
    private boolean goal;
    /** co je vidět: posun obrazu a místo postavičky */
    private int cam() { return h.type == Hra.CHUZE || h.type == Hra.PLOSINA ? Math.max(0, Math.min(h.len() * 2 - W, (int) Math.round(ux) - W / 2)) : pos; }
    private void die() { drawSkok();  finish(false); }
    private double part;
    private void skok() { part += .6 + h.speed * .3; while (part >= 1 && !dead) { part--; step(); } if (!dead) drawSkok(); }
    private void drawSkok() {
        clear(); int from = cam(); int[] c = THEME[h.color & 3]; for (int i = 0; i < 12; i++) set(Math.floorMod(i * 13 - from / 4, W), (i * 5 + 1) % 9, 8); for (int i = 0; i < W; i++) { int x = from + i; if (pit(x) || x >= h.len() * 2 && (h.type == Hra.CHUZE || h.type == Hra.PLOSINA)) continue; set(i, GR, c[0]); set(i, GR + 1, (x / 4) % 2 == 0 ? c[1] : 0); set(i, GR + 2, (x / 4) % 2 == 0 ? 0 : c[1]); }
        tiles(from, -1); for (int[] q : foe) { int X = foeX(q) - from, Y = GR - 2 - q[1] * 2; fill(X, Y, 2, 2, 3); set(X + (t / 6) % 2, Y, 5); } int f = (int) Math.round(fy), top = GR - 2 - f, X = (h.type == Hra.CHUZE || h.type == Hra.PLOSINA ? (int) Math.round(ux) : pos + PX) - from; fill(X, top, 2, 2, 5); set(X + (from / 3 + t / 8) % 2, top, 4); int e = h.len() * 2 - from; if (!goal && e < W) for (int y = 2; y < GR; y++) { set(e, y, y % 2 == 0 ? 5 : 8); set(e + 1, y, y % 2 == 0 ? 8 : 5); }
        fill(4, 0, 38, 1, 8); fill(4, 0, score * 38 / 100, 1, 1);
    }
    /** nakreslí políčka od pixelu from */
    private void tiles(int from, int dummy) {
        int[] c = THEME[h.color & 3]; for (int y = 0; y < Hra.SH; y++) for (int x = Math.max(0, from / 2 - 1); x < Math.min(h.len(), (from + W) / 2 + 1); x++) { int k = h.map[y][x]; if (k == 0 || k == Hra.JAMA || k == Hra.PRISERA && mode != Mode.EDITOR) continue; int X = x * 2 - from, Y = GR - 2 - y * 2; if (k == Hra.MINCE && mode != Mode.EDITOR && got.contains(x * 16 + y)) continue;
            switch (k) { case Hra.BLOK -> { fill(X, Y, 2, 2, c[0]); set(X + 1, Y + 1, c[1]); } case Hra.OSTEN -> { set(X, Y, 3); set(X, Y + 1, 3); set(X + 1, Y + 1, 3); } case Hra.MINCE -> { set(X, Y, 4); set(X + 1, Y + 1, 4); } case Hra.PRISERA -> { fill(X, Y, 2, 2, 3); set(X, Y, 5); } case Hra.CIL -> { set(X, Y, 5); set(X + 1, Y, 1); set(X, Y + 1, 1); set(X + 1, Y + 1, 5); } default -> { set(X, Y + 1, 9); set(X + 1, Y + 1, 9); set(X + (t / 6) % 2, Y, 4); } } }
    }

    // ---------------- kreslení mapy ----------------
    private int cx, cy, brush = Hra.BLOK, rep; private boolean blink;
    private void move(int d) { boolean had = h.type == Hra.HAD; int w = had ? W - 2 : h.len() - 1, x0 = had ? 1 : 0; cx = Math.max(x0, Math.min(w, cx + (d == 3 ? -1 : d == 4 ? 1 : 0))); int dy = d == 1 ? 1 : d == 2 ? -1 : 0; cy = had ? Math.max(1, Math.min(H - 2, cy - dy)) : Math.max(0, Math.min(Hra.SH - 1, cy + dy)); if (jumpHeld) paint(false); blink = true; drawEdit(); texts(); }
    private int pen = 1;
    private void paint(boolean first) {
        if (h.type == Hra.HAD) { if (first) pen = h.had[cy][cx] == 1 ? 0 : 1; if (Hra.start(cx, cy)) { snd("chyba", Sound.BLOCK_NOTE_BLOCK_BASS, .7f); return; } h.had[cy][cx] = pen; }
        else { if (first) pen = h.map[cy][cx] == brush ? 0 : brush; if (cx < 6 || pen == Hra.JAMA && cy > 0) { snd("chyba", Sound.BLOCK_NOTE_BLOCK_BASS, .7f); return; } h.map[cy][cx] = pen; }
        snd("klik", Sound.UI_BUTTON_CLICK, 1.6f); drawEdit();
    }
    /** kolečko myši: další díl */
    public void wheel(int d) { if (mode != Mode.EDITOR || h.type == Hra.HAD) return; brush = Math.floorMod(brush + d, Hra.DIL.length); snd("hra.vyber", Sound.UI_BUTTON_CLICK, 1.6f); drawEdit(); texts(); }
    private void edit() { int d = kU ? 1 : kD ? 2 : kL ? 3 : kR ? 4 : 0; if (d != 0 && --rep <= 0) { rep = 2; move(d); } if (t % 6 == 0) { blink = !blink; drawEdit(); } }
    private void drawEdit() {
        clear(); if (h.type == Hra.HAD) { frame(0, 0, W, H, h.wrap ? 2 : 8); for (int y = 1; y < H - 1; y++) for (int x = 1; x < W - 1; x++) if (h.had[y][x] == 1) set(x, y, 8); for (int i = 0; i < 4; i++) set(8 - i, 12, i == 0 ? 4 : 1); if (blink) set(cx, cy, 5); return; }
        int from = Math.max(0, Math.min(h.len() * 2 - W + 2, cx * 2 - W / 2)); int[] c = THEME[h.color & 3]; for (int i = 0; i < W; i++) { int x = from + i; if (x < h.len() * 2 && !pit(x)) { set(i, GR, c[0]); if (x / 2 % 5 == 0) set(i, GR + 1, c[1]); } } tiles(from, -1); int e = h.len() * 2 - from; if (e < W) fill(e, 2, 1, GR - 2, 5); if (from < 12) for (int i = 0; i < 12 - from; i += 2) set(i, 2, 8);
        int X = cx * 2 - from, Y = GR - 2 - cy * 2; if (blink) { int z = brush == 0 ? 5 : new int[]{5, c[0], 3, 4, 9, 6, 1, 3}[brush]; fill(X, Y, 2, 2, z); } set(X - 1, Y - 1, 5); set(X + 2, Y - 1, 5); set(X - 1, Y + 2, 5); set(X + 2, Y + 2, 5);
    }
}
