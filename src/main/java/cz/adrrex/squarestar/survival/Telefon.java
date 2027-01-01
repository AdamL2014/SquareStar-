package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.format.*;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.*;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.*;
import java.util.function.*;

/**
 * Mobil jako v GTA: vyjede vpravo na obrazovce a hráč může dál chodit. Kolečko = výběr, pravý klik = OK, levý = zpět, F = domů, Q = schovat.
 * Kreslí se do tabule vpravo: 16 řádků po 9 px, šířka 90 px, písmo squarestar:telefon (tools/web/telefon.py).
 */
public final class Telefon implements Listener {
    static final int W = 90; private static final Key FONT = Key.key("squarestar", "telefon"); private static final Map<String, int[]> G = new HashMap<>();
    static { try (var in = Telefon.class.getResourceAsStream("/telefon.txt")) { for (String s : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) { String[] a = s.split("\\|"); if (a.length < 2 || a[1].isBlank()) continue; String[] q = a[1].split(";"); int[] v = new int[q.length * 3]; for (int i = 0; i < q.length; i++) { String[] z = q[i].split(","); v[i * 3] = Integer.parseInt(z[0], 16); v[i * 3 + 1] = Integer.parseInt(z[1]); v[i * 3 + 2] = Integer.parseInt(z[2]); } G.put(a[0], v); } } catch (Exception e) { throw new ExceptionInInitializerError(e); } }
    static final String[] TAPETY = {"mars", "vesmir", "les", "neon", "had", "lava", "vlna"}; private static final String[] TAPN = {"Mars", "Vesmír", "Minecraft", "Neon", "Had", "Láva", "Vlny"}; private static final NamespacedKey TAP = U.key("mobil_tapeta"), TYP = U.key("mobil_typ"), PIN = U.key("mobil_heslo");
    /** tvar telefonu: předpona obrázků, šířka a rozložení (řádek nadpisu, první řádek a počet položek seznamu) */
    record Typ(String id, String name, String pre, int w, int top, int count, int x, String bar) { boolean klas() { return id.equals("klasik"); } boolean fold() { return id.equals("fold"); } boolean flip() { return id.equals("flip"); } }
    static final Typ[] TYPY = {new Typ("fold", "Fold", "f_", 180, 1, 5, 4, ""), new Typ("flip", "Flip", "", 90, 1, 5, 4, ""), new Typ("ultra", "Ultra", "", 90, 1, 5, 4, ""), new Typ("klasik", "Klasik", "n_", 90, 2, 3, 7, "k")};
    static Typ typ(Player p) { String s = p.getPersistentDataContainer().getOrDefault(TYP, PersistentDataType.STRING, "klasik"); for (Typ t : TYPY) if (t.id.equals(s) && owns(p, s)) return t; return TYPY[3]; }
    /** Klasik má každý, ostatní se kupují (nebo najdou v truhle) */
    static boolean owns(Player p, String t) { return t.equals("klasik") || has(p, "tel_" + t); }
    private static final int[] CENA = {3500, 700, 1600, 0}; private static final String[] POPIS = {"Dva displeje", "Rozevírací véčko", "Velký displej", "Malý tlačítkový"};
    static NamespacedKey model(Player p) { String k = kryt(p); return new NamespacedKey("squarestar", "mobil" + (typ(p).id.equals("ultra") ? "" : "_" + typ(p).id) + (k.isEmpty() ? "" : "_" + k)); }
    private static int tapeta(Player p) { return Math.floorMod(p.getPersistentDataContainer().getOrDefault(TAP, PersistentDataType.INTEGER, 6), TAPETY.length); }

    // ---------------- kreslení ----------------
    /** plátno: na každý řádek se skládají obrázky a texty na přesné místo */
    static final class Plat {
        final TextComponent.Builder[] b = new TextComponent.Builder[16]; final int[] cur = new int[16]; final Typ t; String app; boolean up;   // app = ikonka v záhlaví, up = vybraná ikona je zrovna nahoře
        Plat(Typ t, String bg, String kryt) { this.t = t; for (int i = 0; i < 16; i++) { b[i] = Component.text(); if (bg.isEmpty()) continue; img(i, 0, t.pre + bg + "_" + i); if (t.flip()) img(i, 0, "prehyb_" + i); if (!kryt.isEmpty()) img(i, 0, t.pre + "k_" + kryt + "_" + i); } }
        void put(int r, int x, Component c, int w) { if (x != cur[r]) b[r].append(Karty.move(x - cur[r])); b[r].append(c); cur[r] = x + w; }
        void img(int r, int x, String n) { int[] g = G.get(n); if (g != null) for (int i = 0; i < g.length; i += 3) put(r, x + g[i + 1], Component.text(String.valueOf((char) g[i]), NamedTextColor.WHITE).font(FONT), g[i + 2] + 1); }
        void two(int r, int x, String n) { img(r, x, n + "_0"); img(r + 1, x, n + "_1"); }
        void text(int r, int x, String s) { Component c = U.raw(s); put(r, x, c, Karty.wide(c)); }
        void mid(int r, String s) { Component c = U.raw(s); int w = Karty.wide(c); put(r, (W - w) / 2, c, w); }
        void midAll(int r, String s) { Component c = U.raw(s); int w = Karty.wide(c); put(r, (t.w - w) / 2, c, w); }
        /** velké hodiny na dva řádky */
        void clock(int r, int mid, String s) { int w = 0; for (char q : s.toCharArray()) w += wide("c" + (q == ':' ? "x" : q)); int x = mid - w / 2; for (char q : s.toCharArray()) { String n = "c" + (q == ':' ? "x" : q); two(r, x, n); x += wide(n); } }
        private static int wide(String n) { int[] a = G.get(n + "_0"), b = G.get(n + "_1"); return Math.max(a[1] + a[2], b[1] + b[2]) + 2; }
        void right(int r, int x, String s) { Component c = U.raw(s); int w = Karty.wide(c); put(r, x - w, c, w); }
        /** nadpis s ikonkou aplikace */
        void head(String s) { boolean i = app != null && !t.klas() && G.containsKey("i_" + app + "_0"); if (i) two(1, t.x, "i_" + app); text(i ? 2 : t.top, t.x + (i ? 21 : 3), fit(s, t.klas() ? 70 : i ? 58 : 74)); }
        /** popisek na tmavém štítku uprostřed */
        void tag(int r, int mid, String s) { Component c = U.raw(s); int w = Karty.wide(c), k = Math.max(24, Math.min(88, (w + 15) / 8 * 8)); img(r, mid - k / 2, "st_" + k); put(r, mid - w / 2, c, w); }
        void small(int r, int x, String s) { for (char q : s.toCharArray()) { String n = "t" + (q == ':' ? "x" : q); img(r, x, n); x += G.get(n)[2] + 1; } }
        /** upozornění: barevná tečka a text */
        void note(int r, int x, String s, int w) { img(r, x, "n_" + s.charAt(0)); text(r, x + 9, fit("&f" + s.substring(1), w - 9)); }
        Component row(int r) { if (cur[r] != t.w) { b[r].append(Karty.move(t.w - cur[r])); cur[r] = t.w; } return b[r].build(); }
    }
    static String fit(String s, int w) { if (Karty.wide(U.raw(s)) <= w) return s; while (s.length() > 1 && Karty.wide(U.raw(s + "…")) > w) s = s.substring(0, s.length() - 1); return s.replaceAll("[&\\s]+$", "") + "…"; }
    static List<String> wrap(String s, int w) { List<String> o = new ArrayList<>(); StringBuilder l = new StringBuilder(); for (String q : s.split(" ")) { while (Karty.wide(Component.text(q)) > w) { int n = q.length(); while (n > 1 && Karty.wide(Component.text(q.substring(0, n))) > w) n--; if (!l.isEmpty()) { o.add(l.toString()); l.setLength(0); } o.add(q.substring(0, n)); q = q.substring(n); } if (!l.isEmpty() && Karty.wide(Component.text(l + " " + q)) > w) { o.add(l.toString()); l.setLength(0); } if (!l.isEmpty()) l.append(' '); l.append(q); } if (!l.isEmpty()) o.add(l.toString()); return o; }

    // ---------------- obrazovky ----------------
    abstract static class Okno { int sel; abstract int size(Player p); abstract void draw(Player p, Plat c); abstract void ok(Player p); String bg(Player p) { return "app"; } int step(Player p) { return 1; }
        /** kolik položek je vedle sebe (W a S skáčou o řádek) */ int cols(Typ z) { return 1; }
        /** položka pod kurzorem, -1 = nic */ int at(Player p, Typ z, int x, int y) { return size(p) == 1 ? 0 : -1; }
        /** kurzor tlačí na okraj displeje: -1 / 1 */ boolean edge(Player p, Typ z, int dx, int dy) { return false; } }
    private static int grid(int x, int y, int x0, int y0, int w, int h, int c, int r, int sw, int sh) { int i = Math.floorDiv(x - x0, w), j = Math.floorDiv(y - y0, h); return i < 0 || j < 0 || i >= c || j >= r || x - x0 - i * w >= sw || y - y0 - j * h >= sh ? -1 : j * c + i; }
    /** položka seznamu; zap = přepínač (null = není) */
    record Pol(String a, String b, Boolean zap, Consumer<Player> ok) { Pol(String a, String b, Consumer<Player> ok) { this(a, b, null, ok); } }
    final class Seznam extends Okno {
        final String t; final Function<Player, List<Pol>> f; List<Pol> l = List.of(); Seznam(String t, Function<Player, List<Pol>> f) { this.t = t; this.f = f; } int from;
        int at(Player p, Typ z, int x, int y) { int i = (y - 27) / 18; return y < 27 || i >= z.count || x < z.x || x > z.x + 82 || from + i >= l.size() ? -1 : from + i; }
        boolean edge(Player p, Typ z, int dx, int dy) { int f = Math.max(0, Math.min(from + dy, l.size() - z.count)); if (f == from) return false; from = f; sel = Math.max(from, Math.min(sel, from + z.count - 1)); return true; }
        int size(Player p) { l = f.apply(p); return l.size(); }
        void draw(Player p, Plat c) {
            Typ z = c.t; int N = z.count, x = z.x; size(p); sel = Math.max(0, Math.min(sel, l.size() - 1)); c.head(tr(p, t).replace("&l", "")); from = Math.max(0, Math.min(Math.max(sel - N + 1, Math.min(from, sel)), l.size() - N)); if (l.isEmpty()) c.mid(z.klas() ? 5 : 7, tr(p, "&8Nic tu není"));
            for (int i = from; i < Math.min(l.size(), from + N); i++) { Pol q = l.get(i); int r = 3 + (i - from) * 2, w = (q.zap == null ? 68 : 56) - (z.klas() ? 5 : 0); c.two(r, x, (i == sel ? "vyber" : "radek") + z.bar); if (q.b == null) c.text(r, x + 5, fit(tr(p, "&f" + q.a), w)); else { c.text(r, x + 5, fit(tr(p, "&f" + q.a), w)); c.text(r + 1, x + 5, fit(tr(p, (i == sel ? "&f" : "&7") + q.b), w)); } if (q.zap != null) c.img(r, z.klas() ? 66 : 68, q.zap ? "zap" : "vyp"); else if (i == sel) c.img(r, x + 74 - (z.klas() ? 6 : 0), "sip"); }
            if (l.size() > N && !z.klas()) c.mid(13, "&8" + (sel + 1) + "/" + l.size());
        }
        void ok(Player p) { if (sel < l.size()) l.get(sel).ok.accept(p); }
    }
    record App(String id, String name, int badge, boolean out, Consumer<Player> run) { }
    final class Plocha extends Okno {
        int cols(Typ z) { return z.fold() ? 8 : 4; } private static int many(Typ z) { return z.fold() ? 32 : z.klas() ? 8 : 16; }
        int at(Player p, Typ z, int x, int y) { int i; if (z.klas()) i = grid(x, y, 8, 18, 19, 27, 4, 2, 18, 18); else { int s = z.fold() && x >= 92 ? 1 : 0; i = grid(x - s * 90, y, 4, 9, 21, 27, 4, 4, 18, 18); if (i >= 0 && z.fold()) i = i / 4 * 8 + i % 4 + s * 4; } if (i < 0) return -1; i += sel / many(z) * many(z); return i < size(p) ? i : -1; }
        boolean edge(Player p, Typ z, int dx, int dy) { int N = many(z), n = (size(p) + N - 1) / N, a = sel / N + dx; if (dx == 0 || a < 0 || a >= n) return false; sel = Math.min(size(p) - 1, a * N); return true; }
        int size(Player p) { return apps(p).size(); } String bg(Player p) { return TAPETY[tapeta(p)]; }
        void draw(Player p, Plat c) {
            Typ z = c.t; int C = z.fold() ? 8 : 4, N = z.fold() ? 32 : z.klas() ? 8 : 16; List<App> l = apps(p); int page = sel / N, n = (l.size() + N - 1) / N;
            for (int i = page * N; i < Math.min(l.size(), page * N + N); i++) { App a = l.get(i); int k = i % N, x = z.klas() ? 8 + k % C * 19 : 4 + k % C * 21 + (k % C > 3 ? 6 : 0), r = (z.klas() ? 2 : 1) + k / C * 3; c.two(r, x, (i == sel ? c.up ? "u_" : "s_" : "i_") + a.id); if (a.badge > 0) c.img(r, x + 12, "tecka"); }
            c.tag(z.klas() ? 7 : 13, z.w / 2, fit(tr(p, "&f" + l.get(sel).name), 76)); if (n > 1) for (int i = 0; i < n; i++) c.img(z.klas() ? 8 : 14, z.w / 2 - n * 3 + i * 6, i == page ? "p1" : "p0");
        }
        void ok(Player p) { App a = apps(p).get(sel); Tel t = open.get(p.getUniqueId()); if (t != null) t.app = a.id; if (a.out) hide(p, false); a.run.accept(p); }
    }
    /** konverzace s bublinami */
    final class Pokec extends Okno {
        final UUID who; final String name; Pokec(Player o) { who = o.getUniqueId(); name = o.getName(); } int size(Player p) { return 2; } int at(Player p, Typ z, int x, int y) { int i = y / 9 - (z.klas() ? 7 : 13); return i == 0 || i == 1 ? i : -1; }
        void draw(Player p, Plat c) {
            Mobil m = pl.survival.mobil; boolean kl = c.t.klas(); int N = kl ? 4 : 9, b1 = kl ? 7 : 13, x0 = c.t.x; m.read(p, who); c.head("&f" + name); List<Object[]> r = new ArrayList<>(); for (Mobil.Msg q : m.talk(p, who)) { boolean me = q.from().equals(p.getUniqueId()); for (String s : wrap(q.text().replace("&", "＆"), 58)) r.add(new Object[]{me, s}); }
            if (r.isEmpty()) c.mid(6, tr(p, "&8Napiš první!")); int n = Math.min(N, r.size()), y = 3 + N - n; for (Object[] q : r.subList(r.size() - n, r.size())) { boolean me = (boolean) q[0]; Component t = Component.text((String) q[1], NamedTextColor.WHITE); int w = Karty.wide(t) + 6, x = me ? 89 - x0 - w : x0 + 1, k = x; for (int z = 64; z > 0; z /= 2) while (w - (k - x) >= z) { c.img(y, k, (me ? "b_ja_" : "b_on_") + z); k += z; } c.put(y, x + 3, t, w - 6); y++; }
            c.img(b1, x0, (sel == 0 ? "vyber1" : "radek1") + c.t.bar); c.mid(b1, tr(p, "&f✎ Napsat")); c.img(b1 + 1, x0, (sel == 1 ? "vyber1" : "radek1") + c.t.bar); c.mid(b1 + 1, tr(p, "&fPoslat fotku"));
        }
        void ok(Player p) { Player o = Bukkit.getPlayer(who); if (o == null) { U.bar(p, "&cHráč už není online"); Zvuk.phone(p, "chyba"); return; } if (sel == 1) { pl.survival.mobil.last(p, o); show(p); } else Mobil.ask(pl, p, "&b💬 " + name, "Zpráva", 200, s -> { if (!s.isBlank()) pl.survival.mobil.say(p, o, s.strip()); show(p); }); }
    }
    final class Info extends Okno {
        int size(Player p) { return 1; } void draw(Player p, Plat c) { c.head(tr(p, "&f&lPočasí").replace("&l", "")); int y = 3; for (String s : facts(p)) { if (y > (c.t.klas() ? 8 : 13)) break; c.text(y++, c.t.x + 3, fit(s, 72)); } } void ok(Player p) { back(p); }
    }

    /** zamčená obrazovka: čas, datum a co je nového; fold a flip ji ukazují ještě zavřené */
    final class Zamek extends Okno {
        int size(Player p) { return 1; } String bg(Player p) { return typ(p).flip() ? "" : TAPETY[tapeta(p)]; }
        void draw(Player p, Plat c) {
            boolean flip = typ(p).flip(); int a = flip ? 9 : c.t.klas() ? 2 : 3; if (flip) for (int i = 0; i < 16; i++) c.img(i, 0, "z1_" + i); c.clock(a, 45, time("H:mm")); c.mid(a + 2, "&f" + time("d. M.")); List<String> n = news(p); int y = flip ? 12 : a + (c.t.klas() ? 3 : 5), z = flip ? 1 : c.t.klas() ? 2 : 4;
            for (String s : n.subList(0, Math.min(z, n.size()))) { if (!flip) c.img(y, c.t.x, "radek1" + c.t.bar); c.note(y, flip ? 8 : c.t.x + 5, s, 72); y++; } if (!flip) c.mid(c.t.klas() ? 8 : 13, tr(p, mouse(p) ? "&fKlikni" : "&fKlikni pravým"));
        }
        void ok(Player p) { Tel t = open.get(p.getUniqueId()); if (t == null) return; String h = p.getPersistentDataContainer().get(PIN, PersistentDataType.STRING); Runnable r = () -> { t.st.pop(); if (h != null) t.st.push(new Heslo(h)); }; unfold(p, t, r); }
    }
    private static String time(String f) { SimpleDateFormat q = new SimpleDateFormat(f); q.setTimeZone(TimeZone.getTimeZone("Europe/Prague")); return q.format(new Date()); }
    private List<String> news(Player p) { List<String> n = new ArrayList<>(); int m = pl.survival.mobil.unread(p), g = Gram.I.fresh(p); if (m > 0) n.add("a" + m + "× zpráva"); if (g > 0) n.add("d" + g + "× nová fotka"); if (pl.progress.dailyReady(p)) n.add("eDárek čeká!"); if (Baterka.pct(p) <= 20 && !Baterka.charging(p)) n.add("cSlabá baterie"); return n; }
    /** číselná klávesnice; want = heslo k odemčení, null = nastavení nového */
    final class Heslo extends Okno {
        static final String KEYS = "123456789z0x"; final String want; String in = ""; int bad; Heslo(String w) { want = w; sel = 4; } int size(Player p) { return 12; } int cols(Typ z) { return 3; } int at(Player p, Typ z, int x, int y) { return z.klas() ? grid(x, y, 8, 100, 25, 10, 3, 4, 24, 9) : grid(x, y, 10, 54, 24, 18, 3, 4, 22, 18); } String bg(Player p) { return want == null ? "app" : TAPETY[tapeta(p)]; }
        void draw(Player p, Plat c) {
            boolean k = c.t.klas(); c.mid(k ? 3 : 2, tr(p, want == null ? "&f&lNové heslo" : bad > 0 ? "&c&lŠpatně!" : "&f&lZadej heslo")); for (int i = 0; i < 4; i++) c.img(k ? 5 : 4, 27 + i * 10, i < in.length() ? "o1" : "o0");
            if (k) { c.mid(7, "&7" + switch (KEYS.charAt(sel)) { case 'z' -> tr(p, "Zpět"); case 'x' -> tr(p, "Smazat"); default -> "" + KEYS.charAt(sel); }); for (int i = 0; i < 16; i++) c.img(i, 0, "nk" + sel + "_" + i); } else for (int i = 0; i < 12; i++) c.two(6 + i / 3 * 2, 10 + i % 3 * 24, "kl" + KEYS.charAt(i) + "_" + (i == sel ? 1 : 0));
            if (want != null && bad > 2 && !k) c.mid(14, "&7/mobil odemknout");
        }
        void ok(Player p) {
            char q = KEYS.charAt(sel); if (q == 'z') { back(p); return; } if (q == 'x') { if (!in.isEmpty()) in = in.substring(0, in.length() - 1); show(p); return; } in += q; show(p); if (in.length() < 4) return; String h = hash(p, in); Tel t = open.get(p.getUniqueId());
            if (want == null) { p.getPersistentDataContainer().set(PIN, PersistentDataType.STRING, h); U.bar(p, "&a🔒 Heslo nastaveno: &f" + in); Zvuk.phone(p, "hotovo"); back(p); } else if (h.equals(want)) { Zvuk.phone(p, "odemceno"); t.st.pop(); show(p); } else { bad++; in = ""; Zvuk.phone(p, "chyba"); show(p); }
        }
    }
    private static String hash(Player p, String s) { return Integer.toHexString((p.getUniqueId() + s + "ss").hashCode()); }
    /** zapomenuté heslo: /mobil odemknout */
    void forget(Player p) { p.getPersistentDataContainer().remove(PIN); hide(p, false); U.msg(p, "&a🔓 Heslo k mobilu je zrušené. &7Nové nastavíš v Nastavení."); }
    /** horní lišta (Shift): rychlé přepínače a co je nového */
    final class Lista extends Okno {
        static final String[] K = {"svitilna", "zvuk", "fotak", "selfie", "tapeta", "telefon", "heslo", "spawn"}, N = {"Svítilna", "Zvuky", "Foťák", "Selfie", "Tapeta", "Telefon", "Heslo", "Spawn"}; int size(Player p) { return 8; } int cols(Typ z) { return 4; } int at(Player p, Typ z, int x, int y) { return z.klas() ? grid(x, y, 8, 18, 19, 18, 4, 2, 18, 18) : grid(x, y, z.fold() ? 94 : 4, 18, 21, 27, 4, 2, 18, 18); }
        void draw(Player p, Plat c) {
            boolean kl = c.t.klas(); boolean[] on = {pl.survival.mobil.lit(p), !Zvuk.quiet(p), false, false, false, false, p.getPersistentDataContainer().has(PIN), false}; int x = c.t.fold() ? 94 : kl ? 8 : 4, s = kl ? 19 : 21, r = kl ? 2 : 2; if (c.t.fold()) side(p, c, 0); else if (!kl) c.text(1, x + 3, "&f" + time("d. M.") + "  &7" + Baterka.pct(p) + " %");
            for (int i = 0; i < 8; i++) c.two(r + i / 4 * (kl ? 2 : 3), x + i % 4 * s, "q_" + K[i] + "_" + ((on[i] ? 1 : 0) + (i == sel ? 2 : 0))); String t = sel == 4 ? TAPN[tapeta(p)] : sel == 5 ? typ(p).name : N[sel]; Component n = U.raw("&f&l" + tr(p, t)); int w = Karty.wide(n); c.put(kl ? 6 : 8, x + (kl ? 37 : 41) - w / 2, n, w);
            List<String> l = news(p); int y = kl ? 7 : 10; if (l.isEmpty()) l.add("aNic nového"); for (String q : l.subList(0, Math.min(kl ? 2 : 4, l.size()))) { c.img(y, c.t.fold() ? x + 3 : x, "radek1" + (c.t.fold() ? "k" : c.t.bar)); c.note(y++, x + (c.t.fold() ? 8 : 5), q, 76); }
        }
        void ok(Player p) {
            switch (sel) { case 0 -> { pl.survival.mobil.torch(p); show(p); } case 1 -> { Zvuk.toggle(p); show(p); } case 2, 3 -> { int s = sel; hide(p, false); camera(p); if (s == 3) selfie(p, cam.get(p.getUniqueId())); } case 4 -> { p.getPersistentDataContainer().set(TAP, PersistentDataType.INTEGER, (tapeta(p) + 1) % TAPETY.length); show(p); } case 5 -> change(p); case 6 -> lock(p); default -> { hide(p, false); p.performCommand("spawn"); } }
        }
    }
    private void lock(Player p) { if (p.getPersistentDataContainer().has(PIN)) { p.getPersistentDataContainer().remove(PIN); U.bar(p, "&7🔓 Heslo vypnuto"); show(p); } else { U.bar(p, "&7Vymysli si 4 čísla jen pro hru. Nedávej sem heslo odjinud!"); go(p, new Heslo(null)); } }
    /** přepne na další telefon */
    private void change(Player p) { if (win.containsKey(p.getUniqueId())) { go(p, shop()); return; } Tel t = open.get(p.getUniqueId()); if (t == null) return; if (t.st.peek() instanceof Lista) t.st.pop(); t.app = "telefon"; go(p, shop()); }
    private static void use(Player p, String id) { p.getPersistentDataContainer().set(TYP, PersistentDataType.STRING, id); dress(p); if (I.open.containsKey(p.getUniqueId())) pose(p, "_o", 9); }
    /** obchod s telefony: Klasik je zadarmo, ostatní za mince */
    private Okno shop() { return new Seznam("&f&lTelefony", p -> { List<Pol> l = new ArrayList<>(); for (int i : new int[]{3, 1, 2, 0}) { Typ z = TYPY[i]; boolean on = typ(p) == z, own = owns(p, z.id); l.add(new Pol(z.name, on ? "&aPoužíváš" : own ? "Přepnout" : "&6" + CENA[i] + " mincí", q -> { if (on) return; if (own) { use(q, z.id); Zvuk.phone(q, "odemceno"); show(q); } else buy(q, i); })); } return l; }); }
    private void buy(Player p, int i) { Typ z = TYPY[i]; go(p, new Seznam("&f" + z.name, x -> List.of(new Pol("Koupit", "&6" + CENA[i] + " mincí", q -> { if (owns(q, z.id)) return; if (!pl.coins.pay(q, CENA[i])) { Zvuk.phone(q, "chyba"); U.bar(q, "&cNemáš dost mincí. &7Telefon můžeš i najít v truhle v survivalu"); return; } Set<String> s = owned(q); s.add("tel_" + z.id); q.getPersistentDataContainer().set(MAM, PersistentDataType.STRING, String.join(",", s)); use(q, z.id); Zvuk.phone(q, "hotovo"); q.playSound(q, Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.4f); U.title(q, "&b&l📱 " + z.name, "&7Máš nový telefon!"); home(q); }), new Pol("Zpět", POPIS[i], q -> back(q))))); }
    private void selfie(Player p, Kam k) { if (k == null) return; k.selfie = !k.selfie; if (k.selfie) { k.zoom = 0; fov(p, 0); k.tyc = new Tyc(pl, p); grip(p, true); } else stick(p, k); Zvuk.phone(p, "klik"); finder(p); }
    /** pravá půlka rozevřeného foldu: hodiny a přehled */
    private void side(Player p, Plat c, int x) { c.clock(2, x + 45, time("H:mm")); String d = "&7" + time("d. M. yyyy"); c.text(4, x + 45 - Karty.wide(U.raw(d)) / 2, d); int y = 6; for (String s : facts(p)) if (y < 11) c.text(y++, x + 11, fit(s, 68)); y = 12; if (x > 0) for (String s : news(p).subList(0, Math.min(2, news(p).size()))) c.note(y++, x + 11, s, 76); }
    /** přehled bez obrázků, které ve hře nemají stálou šířku */
    private List<String> facts(Player p) { List<String> l = new ArrayList<>(); for (String s : pl.survival.mobil.facts(p)) l.add(s.replaceAll("[^&\\p{L}\\p{N}\\p{Punct} ]+ ?", "")); return l.subList(1, l.size()); }
    /** rozevření foldu a flipu; then = co ukázat potom */
    private void unfold(Player p, Tel t, Runnable then) {
        Typ z = typ(p); String[] f = z.fold() ? new String[]{"m1", "m2"} : z.flip() ? new String[]{"z2", "z3"} : new String[0]; if (f.length == 0) { then.run(); Zvuk.phone(p, "odemceno"); show(p); return; } t.anim = true; Zvuk.phone(p, "rozevrit"); frames(p, t, f, () -> { t.anim = false; t.closed = false; if (z.fold()) pose(p, "_o", 0); then.run(); show(p); });
    }
    private void frames(Player p, Tel t, String[] f, Runnable end) { for (int i = 0; i <= f.length; i++) { int k = i; Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline()) return; if (k == f.length) { end.run(); return; } int w = f[k].equals("m1") ? 120 : f[k].equals("m2") ? 150 : 90; Plat c = new Plat(new Typ("", "", "", w, 1, 5, 4, ""), "", ""); for (int r = 0; r < 16; r++) c.img(r, 0, f[k] + "_" + r); Component[] o = new Component[16]; for (int r = 0; r < 16; r++) o[r] = c.row(r); t.wd = w; paint(t, o); }, 1 + k * 2L); } }

    // ---------------- stav ----------------
    private static final class Tel { final Deque<Okno> st = new ArrayDeque<>(); Scoreboard sb; Objective o; final Component[] shown = new Component[16]; int slot, last, act; long held; boolean anim, closed; int wd = 90; String app; double cx = 45, cy = 50; float ly, lp, oy, op; boolean grab, pend, cur, dirty; int push, wasd; }
    private static final class Kam { int zoom, filter, sel; boolean selfie, busy; Tyc tyc; int slot, last, act; long held; }
    private final SquareStar pl; private final Map<UUID, Tel> open = new HashMap<>(); private final Map<UUID, Kam> cam = new HashMap<>(); private final Map<UUID, Integer> npc = new HashMap<>(); private final Map<UUID, Long> shut = new HashMap<>();
    static Telefon I;
    Telefon(SquareStar pl) { I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::mice, 1, 1); Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20, 10); }
    static boolean usable(World w) { return SvSurvival.is(w) || Studio.is(w) || w != null && w == SquareStar.I.mars; }
    static boolean isPhone(ItemStack i) { return SvItems.is(i, "mobil"); }
    public boolean active(Player p) { return open.containsKey(p.getUniqueId()) || cam.containsKey(p.getUniqueId()); }
    boolean shooting(Player p) { return cam.containsKey(p.getUniqueId()); }
    void off(Player p) { camOff(p); hide(p, false); }
    private static String tr(Player p, String s) { return Lang.t(p, s); }

    private List<App> apps(Player p) {
        Mobil m = pl.survival.mobil; boolean sv = SvSurvival.is(p.getWorld()); List<App> l = new ArrayList<>();
        if (Studio.is(p.getWorld())) return List.of(new App("studio", "Studio", 0, false, q -> Studio.I.app(q)), new App("fotak", "Foťák", 0, true, this::camera), new App("galerie", "Galerie", 0, true, q -> m.gallery(q, 0)), new App("zpravy", "Zprávy", m.unread(p), false, q -> go(q, contacts())), new App("nastaveni", "Nastavení", 0, false, q -> go(q, settings())), new App("spawn", "Zpět do lobby", 0, true, q -> pl.lobby.send(q)));
        l.add(new App("minihry", "Minihry", 0, true, q -> { if (sv) q.performCommand("hry"); else pl.games.openMenu(q); })); l.add(new App("zpravy", "Zprávy", m.unread(p), false, q -> go(q, contacts()))); l.add(new App("fotak", "Foťák", 0, true, this::camera)); l.add(new App("galerie", "Galerie", 0, true, q -> m.gallery(q, 0)));
        l.add(new App("gram", "SquareGram", Math.min(9, Gram.I.fresh(p)), true, Gram.I::open)); l.add(new App("pratele", "Přátelé", 0, true, q -> pl.friends.open(q))); l.add(new App("emoty", "Emoty", 0, true, q -> pl.emotes.openMenu(q))); l.add(new App("kosmetika", "Kosmetika", 0, true, q -> pl.cosmetics.open(q))); l.add(new App("obchod", "Obchod", 0, true, q -> pl.coins.open(q)));
        l.add(new App("hudba", "Hudba", 0, true, q -> q.performCommand("hudba"))); l.add(new App("hry", "Hry v mobilu", 0, true, m::play)); l.add(new App("ukoly", "Úkoly", pl.progress.dailyReady(p) ? 1 : 0, true, q -> pl.progress.open(q))); l.add(new App("novinky", "Novinky", 0, true, q -> pl.news.open(q)));
        l.add(new App("svitilna", m.lit(p) ? "Svítilna: &esvítí" : "Svítilna", 0, false, q -> { m.torch(q); show(q); })); l.add(new App("pocasi", "Počasí", 0, false, q -> go(q, new Info()))); l.add(new App("nastaveni", "Nastavení", 0, false, q -> go(q, settings()))); l.add(new App("spawn", sv ? "Zpět do lobby" : "Zpět na spawn", 0, true, q -> q.performCommand("spawn")));
        l.add(new App("dilna", "Herní dílna", 0, false, q -> Dilna.I.app(q))); l.add(new App("telefon", "Telefony", 0, false, q -> go(q, shop()))); l.add(new App("vylepseni", "Vylepšení", 0, false, q -> go(q, upgrades()))); if (sv && has(p, "modul_antena")) l.add(new App("radar", "Radar", 0, false, q -> go(q, radar()))); l.add(new App("uloziste", "Úložiště", 0, false, q -> go(q, storage()))); l.add(new App("parta", "Parta", 0, true, q -> pl.party.openMenu(q))); l.add(new App("hlas", "Hlasový chat", 0, true, q -> q.performCommand("hlas"))); l.add(new App("rekordy", "Statistiky", 0, true, q -> q.performCommand("stats")));
        if (sv) { l.add(8, new App("zakladna", "Spawn světa", 0, true, q -> pl.survival.extras.spawn(q))); l.add(9, new App("recepty", "Recepty", 0, true, q -> pl.survival.extras.openRecipes(q))); l.add(new App("rezidence", "Rezidence", 0, false, q -> go(q, home()))); l.add(new App("kralovstvi", "Království", 0, true, q -> q.performCommand("kralovstvi"))); l.add(new App("pravek", "Pravěk", 0, true, q -> q.performCommand("pravek"))); } else { l.add(new App("studio", "Studio náhledovek", 0, false, q -> Studio.I.app(q))); l.add(new App("rezidence", "Survival", 0, true, q -> q.performCommand("survival"))); }
        for (var h : Dilna.I.icons(p)) l.add(new App("g" + h.color, h.name, 0, true, q -> Dilna.I.launch(q, h)));
        if (!sv && pl.xmas.active()) l.add(new App("advent", "Advent", 0, true, q -> pl.xmas.openCalendar(q))); return l;
    }
    private Okno contacts() { return new Seznam("&f&lZprávy", p -> { List<Pol> l = new ArrayList<>(); for (Player o : pl.survival.mobil.people(p)) { int n = pl.survival.mobil.unread(p, o); l.add(new Pol((n > 0 ? "&c● &f" : pl.friends.are(p, o) ? "&d♥ &f" : "") + o.getName(), n > 0 ? "&c" + n + " nové" : SvSurvival.is(o.getWorld()) ? "V survivalu" : pl.games.of(o) != null ? "Ve hře" : "V lobby", q -> go(q, person(o)))); } return l; }); }
    private Okno person(Player o) { return new Seznam("&f&l" + o.getName(), p -> { List<Pol> l = new ArrayList<>(); l.add(new Pol("Napsat", "Nová zpráva", q -> go(q, new Pokec(o)))); l.add(new Pol("Poslat foto", "To poslední", q -> pl.survival.mobil.last(q, o))); if (!pl.friends.are(p, o)) l.add(new Pol("Přítel +", "Přidat", q -> q.performCommand("pritel add " + o.getName()))); l.add(new Pol("Do party", "Pozvat", q -> q.performCommand("parta invite " + o.getName()))); if (SvSurvival.is(p.getWorld()) && SvSurvival.is(o.getWorld())) l.add(new Pol("Teleport", "Musí přijmout", q -> q.performCommand("tpsurvive " + o.getName()))); return l; }); }
    private Okno home() { return new Seznam("&f&lRezidence", p -> List.of(new Pol("Domů", "Teleport", q -> { hide(q, false); q.performCommand("rez home"); }), new Pol("Informace", null, q -> q.performCommand("rez info")), new Pol("Mapa", null, q -> { hide(q, false); q.performCommand("rez mapa"); }), new Pol("Koupit chunk", "Kde stojíš", q -> q.performCommand("rez koupit")))); }
    private Okno settings() { return new Seznam("&f&lNastavení", p -> { int t = tapeta(p); return List.of(new Pol("Vzhled", old(p) ? "Původní" : "Nový", q -> look(q)), new Pol("Telefon", typ(p).name, q -> change(q)), new Pol("Ruka", GUIN[gui(p)], q -> { q.getPersistentDataContainer().set(RUKA, PersistentDataType.INTEGER, (gui(q) + 1) % GUI.length); pose(q, "_o", 0); show(q); }), new Pol("Ovládání", mouse(p) ? "Myš a WASD" : "Kolečko", q -> { release(q); q.getPersistentDataContainer().set(OVL, PersistentDataType.BYTE, (byte) (mouse(q) ? 1 : 0)); Tel z = open.get(q.getUniqueId()); if (z != null) grab(q, z); show(q); }), new Pol("Heslo", null, p.getPersistentDataContainer().has(PIN), q -> lock(q)), new Pol("Baterie", (Baterka.charging(p) ? "&aNabíjí se " : Baterka.pct(p) <= 20 ? "&c" : "&a") + Baterka.pct(p) + " %", q -> U.bar(q, "&7Mobil nabiješ &fnabíječkou&7, &fpowerbankou&7, ve spánku nebo v lobby")),
            new Pol("Tapeta", TAPN[t], q -> { q.getPersistentDataContainer().set(TAP, PersistentDataType.INTEGER, (t + 1) % TAPETY.length); show(q); }), new Pol("Zvuky", null, !Zvuk.quiet(p), q -> { Zvuk.toggle(q); show(q); }), new Pol("Jazyk", Lang.en(p) ? "English" : "Čeština", q -> { q.performCommand("jazyk"); show(q); }),
            new Pol("Grafika", "Shadery", q -> { hide(q, false); q.performCommand("grafika"); }), new Pol("Odznak", "Kluk / holka", q -> { hide(q, false); q.performCommand("odznak"); }), new Pol("Ovládání", null, q -> go(q, help()))); }); }
    private Okno help() { return new Seznam("&f&lOvládání", p -> mouse(p) ? List.of(new Pol("Myš", "Kurzor", q -> { }), new Pol("Levé", "Potvrdit", q -> { }), new Pol("Pravé", "Zpět", q -> { }), new Pol("WASD", "Pohyb", q -> { }), new Pol("Mezerník", "Potvrdit", q -> { }), new Pol("Shift", "Lišta", q -> { }), new Pol("Q", "Schovat", q -> { })) : List.of(new Pol("Kolečko myši", "Vybírání", q -> { }), new Pol("Pravý klik", "Potvrdit", q -> { }), new Pol("Levý klik", "Zpět", q -> { }), new Pol("F", "Domů", q -> { }), new Pol("Shift", "Horní lišta", q -> { }), new Pol("Q", "Schovat", q -> { }))); }
    private Okno storage() { return new Seznam("&f&lÚložiště", p -> { long[] s = pl.survival.mobil.disk(p); return List.of(new Pol("Fotky " + s[0] + "/" + Mobil.keep(p), s[1] / 1024 + " kB", q -> { hide(q, false); pl.survival.mobil.gallery(q, 0); }), new Pol("Scény " + Studio.I.count(p) + "/5", "Ze Studia", q -> { }), new Pol("Smazat staré", "Nechá 10 fotek", q -> { int n = pl.survival.mobil.tidy(q); Zvuk.phone(q, "smazat"); U.bar(q, "&7Smazáno fotek: &f" + n); show(q); })); }); }

    // ---------------- původní vzhled: okno s kartami, kliká se normální myší ----------------
    private static final NamespacedKey STARY = U.key("mobil_stary"); private static final int NA = 12; private static final Set<String> JEN = Set.of("Ruka", "Ovládání", "Tapeta");
    /** otevřené okno: stejný zásobník obrazovek jako displej, jen se kreslí jinak */
    private static final class Win { final Deque<Okno> st = new ArrayDeque<>(); int page; } private final Map<UUID, Win> win = new HashMap<>();
    static boolean old(Player p) { return p.getPersistentDataContainer().has(STARY); }
    void look(Player p) {
        boolean now = !old(p); hide(p, false); if (now) p.getPersistentDataContainer().set(STARY, PersistentDataType.BYTE, (byte) 1); else p.getPersistentDataContainer().remove(STARY); Zvuk.phone(p, "hotovo"); U.bar(p, now ? "&b📱 Původní vzhled mobilu" : "&b📱 Nový vzhled mobilu"); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) open(p); }, 8);
    }
    private void window(Player p) {
        if (Baterka.empty(p)) { Baterka.refuse(p); return; } UUID u = p.getUniqueId(); Win w = new Win(); w.st.push(new Plocha()); String h = p.getPersistentDataContainer().get(PIN, PersistentDataType.STRING); Zvuk.phone(p, "otevrit");
        if (h != null && System.currentTimeMillis() - shut.getOrDefault(u, 0L) > 60000) { Mobil.ask(pl, p, "&b🔒 Mobil", "Zadej heslo", 4, s -> { if (hash(p, s.strip()).equals(h)) { Zvuk.phone(p, "odemceno"); win.put(u, w); paint(p, w); } else { Zvuk.phone(p, "chyba"); U.msg(p, "&cŠpatné heslo. &7Zapomněl jsi ho? Napiš &f/mobil odemknout"); } }); return; } win.put(u, w); paint(p, w);
    }
    private static String art(String id) { return Karty.has("a_" + id) ? "a_" + id : "a_info"; }
    private void paint(Player p, Win w) {
        shut.put(p.getUniqueId(), System.currentTimeMillis()); Mobil m = pl.survival.mobil; Okno o = w.st.peek(); String bat = (Baterka.pct(p) <= 20 ? "&c" : "&a") + Baterka.pct(p) + " %";
        if (o instanceof Plocha) {
            List<Karty.Card> l = new ArrayList<>(); for (App a : apps(p)) { l.add(new Karty.Card(art(a.id), a.name.startsWith("Svítilna") ? "Svítilna" : a.name, a.id.equals("svitilna") && m.lit(p) ? "&e●" : a.badge > 0 ? "&c&l" + a.badge : null, null, () -> { if (!ready(p)) return; if (a.out) win.remove(p.getUniqueId()); a.run.accept(p); })); if (a.id.equals("fotak")) l.add(new Karty.Card("a_selfie", "Selfie", null, null, () -> { if (!ready(p) || !isPhone(p.getInventory().getItemInMainHand())) return; win.remove(p.getUniqueId()); camera(p); selfie(p, cam.get(p.getUniqueId())); })); }
            int pages = (l.size() + NA - 1) / NA, at = w.page = Math.floorMod(w.page, pages); Karty.phone(pl, p, "&b&l📱 Mobil", "&f" + time("H:mm") + "   &8|   &7SquareStar 5G   &8|   " + bat, l.subList(at * NA, Math.min(l.size(), at * NA + NA)), List.of(), pages < 2 ? null : new Karty.Btn("&fDalší aplikace &7" + (at + 1) + "/" + pages, () -> { w.page++; paint(p, w); })); return;
        }
        Mobil.B zpet = new Mobil.B("&f◀ Zpět", 150, (q, t) -> back(q));
        if (o instanceof Seznam s) {
            s.size(p); List<Mobil.B> b = new ArrayList<>(); for (Pol q : s.l) { if (s.t.contains("Nastavení") && JEN.contains(q.a)) continue; b.add(new Mobil.B((q.zap == null ? "" : q.zap ? "&a✔ " : "&c✘ ") + "&f" + tr(p, q.a) + (q.b == null ? "" : "&7 – " + tr(p, q.b)), 190, (r, t) -> { if (ready(r)) q.ok.accept(r); })); } List<Component> body = s.l.isEmpty() ? List.of(U.c(tr(p, "&7Nic tu není"))) : List.of(); b.add(zpet); m.window(p, s.t, body, 300, false, 2, b); return;
        }
        if (o instanceof Pokec c) {
            m.read(p, c.who); List<Component> body = new ArrayList<>(); List<Mobil.Msg> l = new ArrayList<>(m.talk(p, c.who)); for (Mobil.Msg q : l.subList(Math.max(0, l.size() - 10), l.size())) { boolean me = q.from().equals(p.getUniqueId()); body.add(Component.text(me ? "➤ " : c.name + ": ", me ? NamedTextColor.GREEN : NamedTextColor.AQUA).append(Component.text(q.text(), NamedTextColor.WHITE))); } if (l.isEmpty()) body.add(U.c(tr(p, "&7Napiš první!")));
            m.window(p, "&b💬 " + c.name, body, 320, true, 2, List.of(new Mobil.B("&a&l✉ Odeslat", 150, (q, t) -> { Player to = Bukkit.getPlayer(c.who); if (to == null) { U.bar(q, "&cHráč už není online"); Zvuk.phone(q, "chyba"); } else if (t != null && !t.isBlank()) m.say(q, to, t.strip()); show(q); }), new Mobil.B("&fPoslat fotku", 150, (q, t) -> { Player to = Bukkit.getPlayer(c.who); if (to != null) m.last(q, to); show(q); }), new Mobil.B("&fObnovit", 150, (q, t) -> show(q)), zpet)); return;
        }
        if (o instanceof Info) { List<Component> body = new ArrayList<>(); for (String f : facts(p)) body.add(U.c(f)); m.window(p, "&f&lPočasí", body, 260, false, 2, List.of(new Mobil.B("&fObnovit", 150, (q, t) -> show(q)), zpet)); return; }
        if (o instanceof Heslo) { Mobil.ask(pl, p, "&b🔒 Nové heslo", "4 čísla", 4, s -> { w.st.pop(); if (s.strip().matches("[0-9]{4}")) { p.getPersistentDataContainer().set(PIN, PersistentDataType.STRING, hash(p, s.strip())); U.bar(p, "&a🔒 Heslo nastaveno: &f" + s.strip()); Zvuk.phone(p, "hotovo"); } else { U.msg(p, "&cHeslo musí být přesně 4 čísla."); Zvuk.phone(p, "chyba"); } show(p); }); return; }
        w.st.pop(); show(p);
    }
    /** okno může zůstat viset otevřené, i když už mobil fungovat nemá (smrt, minihra, vybitá baterie) */
    private boolean ready(Player p) { if (!usable(p.getWorld()) || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return false; if (Baterka.empty(p)) { Baterka.refuse(p); return false; } return true; }

    /** seznam z jiné části pluginu (Studio) */
    void list(Player p, String title, Function<Player, List<Pol>> f) { go(p, new Seznam(title, f)); }
    void redraw(Player p) { show(p); }
    void up(Player p) { Win o = win.get(p.getUniqueId()); if (o != null) { if (o.st.size() > 1) o.st.pop(); paint(p, o); return; } Tel t = open.get(p.getUniqueId()); if (t != null && t.st.size() > 1) { t.st.pop(); show(p); } }
    void home(Player p) { Win o = win.get(p.getUniqueId()); if (o != null) { while (o.st.size() > 1) o.st.pop(); paint(p, o); return; } Tel t = open.get(p.getUniqueId()); if (t == null) return; while (t.st.size() > 1) t.st.pop(); show(p); }

    // ---------------- vylepšení: kryty a moduly z truhel ----------------
    static final String[] KRYT = {"had", "zlaty", "meteorit", "dino", "neon", "lava", "led"}, KRYTN = {"Had", "Zlatý", "Meteorit", "Dinosaur", "Neon", "Láva", "Led"}, MODUL = {"antena", "cocka", "pamet", "zarovka"}, MODN = {"Anténa", "Čočka", "Paměť", "Žárovka"}, MODP = {"Radar staveb", "Zoom 10× a noc", "80 fotek", "Silná svítilna"};
    private static final NamespacedKey MAM = U.key("mobil_mam"), NOSI = U.key("mobil_kryt");
    private static Set<String> owned(Player p) { Set<String> s = new LinkedHashSet<>(List.of(p.getPersistentDataContainer().getOrDefault(MAM, PersistentDataType.STRING, "").split(","))); s.remove(""); return s; }
    static boolean has(Player p, String id) { return owned(p).contains(id); }
    static String kryt(Player p) { return p.getPersistentDataContainer().getOrDefault(NOSI, PersistentDataType.STRING, ""); }
    /** vylepšení, které hráč ještě nemá (do truhly); null = má všechno */
    static ItemStack find(Player p, Random r) { Set<String> s = owned(p); List<String> l = new ArrayList<>(); for (String k : KRYT) if (!s.contains("kryt_" + k)) l.add("kryt_" + k); for (String k : MODUL) if (!s.contains("modul_" + k)) l.add("modul_" + k); for (String k : new String[]{"flip", "ultra", "fold"}) if (!s.contains("tel_" + k) && (l.isEmpty() || r.nextInt(k.equals("fold") ? 4 : 2) == 0)) l.add("tel_" + k); return l.isEmpty() ? null : SvItems.item(l.get(r.nextInt(l.size())), 1); }
    private static void wear(Player p, String k) { var d = p.getPersistentDataContainer(); if (k.isEmpty()) d.remove(NOSI); else d.set(NOSI, PersistentDataType.STRING, k); dress(p); }
    /** mobil v ruce vypadá podle krytu */
    /** ruka s mobilem v pohledu hráče: _o = zvedne k očím, _x = schová, _t = ťukne palcem; průběh kreslí hra sama podle odpočtu */
    private static void pose(Player p, String suf, int ticks) { ItemStack i = p.getInventory().getItemInMainHand(); if (!isPhone(i)) { dress(p); return; } var q = i.getItemMeta(); q.setItemModel(new NamespacedKey("squarestar", hold(p) + suf + GUI[gui(p)])); var c = q.getUseCooldown(); if (!q.hasUseCooldown() || !TUK.equals(c.getCooldownGroup())) { c.setCooldownGroup(TUK); c.setCooldownSeconds(.05f); q.setUseCooldown(c); } i.setItemMeta(q); if (ticks > 0) p.setCooldown(i, ticks); }
    private static final NamespacedKey RUKA = U.key("mobil_gui"); private static final String[] GUI = {"", "3", "2", "6"}, GUIN = {"Pro GUI 4", "Pro GUI 3", "Pro GUI 2", "Pro GUI 6"};
    private static int gui(Player p) { return Math.floorMod(p.getPersistentDataContainer().getOrDefault(RUKA, PersistentDataType.INTEGER, 0), GUI.length); }
    /** zavřený fold drží ruka jako obyčejný telefon */
    private static String hold(Player p) { Tel t = I.open.get(p.getUniqueId()); String k = kryt(p); return t != null && t.closed && typ(p).fold() ? "mobil" + (k.isEmpty() ? "" : "_" + k) : model(p).getKey(); }
    private static final NamespacedKey TUK = U.key("mobil_ruka");
    static void dress(Player p) { NamespacedKey m = model(p); for (ItemStack i : p.getInventory().getContents()) if (isPhone(i) && !m.equals(i.getItemMeta().getItemModel())) { var q = i.getItemMeta(); q.setItemModel(m); i.setItemMeta(q); } }
    @EventHandler(priority = EventPriority.HIGH) public void install(PlayerInteractEvent e) {
        String id = e.getItem() == null || !e.getAction().isRightClick() ? null : SvItems.id(e.getItem()); if (id == null || !id.startsWith("kryt_") && !id.startsWith("modul_") && !id.startsWith("tel_")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); Set<String> s = owned(p); if (!s.add(id)) { U.bar(p, "&7Tohle už v mobilu máš. Dej to kamarádovi!"); return; }
        e.getItem().setAmount(e.getItem().getAmount() - 1); p.getPersistentDataContainer().set(MAM, PersistentDataType.STRING, String.join(",", s)); p.playSound(p, Sound.BLOCK_SMITHING_TABLE_USE, 1, 1.4f); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.5f); if (id.startsWith("tel_")) { use(p, id.substring(4)); U.title(p, "&b&l📱 " + typ(p).name + "!", "&7Máš nový telefon"); } else if (id.startsWith("kryt_")) { wear(p, id.substring(5)); U.title(p, "&b&l📱 Nový kryt!", "&7Mobil má nový vzhled"); } else U.title(p, "&b&l📱 Vylepšeno!", "&7" + MODP[Arrays.asList(MODUL).indexOf(id.substring(6))]);
    }
    private Okno upgrades() { return new Seznam("&f&lVylepšení", p -> { List<Pol> l = new ArrayList<>(); Set<String> s = owned(p); String on = kryt(p); l.add(new Pol("Bez krytu", on.isEmpty() ? "&aNasazený" : "Nasadit", q -> { wear(q, ""); show(q); })); for (int i = 0; i < KRYT.length; i++) { String k = KRYT[i]; if (s.contains("kryt_" + k)) l.add(new Pol("Kryt " + KRYTN[i], on.equals(k) ? "&aNasazený" : "Nasadit", q -> { wear(q, k); show(q); })); } for (int i = 0; i < MODUL.length; i++) if (s.contains("modul_" + MODUL[i])) l.add(new Pol(MODN[i], "&a" + MODP[i], q -> { })); int miss = KRYT.length + MODUL.length - (int) s.stream().filter(x -> !x.startsWith("tel_")).count(); if (miss > 0) l.add(new Pol("Chybí ještě " + miss, "V truhlách", q -> U.bar(q, "&7Vylepšení najdeš v truhlách v survivalu. Klikni s ním pravým."))); return l; }); }
    /** radar: nejbližší stavby se šipkou podle toho, kam se hráč dívá */
    private Okno radar() { return new Seznam("&f&lRadar", p -> { List<Pol> l = new ArrayList<>(); if (!p.getWorld().getName().equals(SvSurvival.SURV)) return l; for (Object[] o : SvStructures.near(p.getLocation(), 8)) { double dx = (int) o[1] - p.getX(), dz = (int) o[2] - p.getZ(), a = Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw(); String s = "⬆⬈➡⬊⬇⬋⬅⬉"; int k = Math.floorMod((int) Math.round(a / 45), 8); l.add(new Pol((String) o[0], "&a" + s.charAt(k) + " &f" + (int) Math.hypot(dx, dz) + " m", q -> U.msg(q, "&a📡 " + o[0] + "&7: &f" + o[1] + " " + o[2]))); } return l; }); }

    // ---------------- otevření a zavření ----------------
    public void toggle(Player p) { if (cam.containsKey(p.getUniqueId())) return; if (open.containsKey(p.getUniqueId())) hide(p, true); else open(p); }
    public void open(Player p) {
        UUID u = p.getUniqueId(); if (open.containsKey(u) || cam.containsKey(u) || !usable(p.getWorld()) || p.getGameMode() == GameMode.SPECTATOR) return; if (old(p)) { window(p); return; } Scoreboard sb = p.getScoreboard(); if (Baterka.empty(p)) { Baterka.refuse(p); return; } if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) { U.bar(p, "&7📱 Mobil se zapíná…"); return; }
        Tel t = new Tel(); t.sb = sb; t.slot = t.last = p.getInventory().getHeldItemSlot(); t.act = Bukkit.getCurrentTick(); t.st.push(new Plocha()); if (System.currentTimeMillis() - shut.getOrDefault(u, 0L) > 60000) { t.st.push(new Zamek()); t.closed = true; } Objective old = sb.getObjective("tel"); if (old != null) old.unregister(); t.o = sb.registerNewObjective("tel", Criteria.DUMMY, Component.empty()); t.o.numberFormat(NumberFormat.blank()); for (int i = 1; i < 16; i++) t.o.getScore(key(i)).setScore(16 - i);
        open.put(u, t); Zvuk.phone(p, "otevrit"); slide(p, t, new int[]{12, 7, 3, 1, 0}, () -> { }); t.o.setDisplaySlot(DisplaySlot.SIDEBAR); dress(p); pose(p, "_o", 9); grab(p, t); U.bar(p, mouse(p) ? "&fMyš &7= kurzor  &8•  &flevé &7= potvrdit  &8•  &fpravé &7= zpět  &8•  &fWASD &7= pohyb  &8•  &fQ &7= schovat" : "&fKolečko &7= výběr  &8•  &fpravý klik &7= OK  &8•  &flevý &7= zpět  &8•  &fShift &7= lišta  &8•  &fQ &7= schovat");
    }
    private static String key(int i) { return "§" + Integer.toHexString(i) + "§r"; }
    private void slide(Player p, Tel t, int[] off, Runnable end) {
        t.anim = true; Component[] full = page(p, t); int wide = shape(p, t).w; for (int i = 0; i < off.length; i++) { int k = off[i]; boolean z = i == off.length - 1; Runnable r = () -> { if (!p.isOnline()) return; Component[] c = new Component[16]; for (int y = 0; y < 16; y++) c[y] = y < k ? Karty.move(wide) : full[y - k]; t.wd = wide; paint(t, c); if (z) { t.anim = false; end.run(); } }; if (i == 0) r.run(); else Bukkit.getScheduler().runTaskLater(pl, r, i); }
    }
    /** řádek má nulovou šířku a kreslí se doleva od okraje: tabule pak nemá tmavé pozadí a vpravo zbyde místo na palec */
    private static final int KRAJ = 22;
    private static void paint(Tel t, Component[] c) { try { for (int i = 0; i < 16; i++) { Component v = Component.text().append(Karty.move(-t.wd - KRAJ)).append(c[i]).append(Karty.move(KRAJ)).build(); if (v.equals(t.shown[i])) continue; t.shown[i] = v; if (i == 0) t.o.displayName(v); else t.o.getScore(key(i)).customName(v); } } catch (IllegalStateException gone) { t.anim = false; } }
    /** zavřený fold vypadá jako obyčejný telefon */
    private static Typ shape(Player p, Tel t) { Typ z = typ(p); return t.closed && z.fold() ? TYPY[2] : z; }
    private Component[] page(Player p, Tel t) {
        Okno w = t.st.peek(); int n = Math.max(1, w.size(p)); w.sel = Math.max(0, Math.min(w.sel, n - 1)); Typ z = shape(p, t); t.wd = z.w; Plat c = new Plat(z, w.bg(p), w.bg(p).isEmpty() ? "" : kryt(p));
        c.app = t.app; c.up = Bukkit.getCurrentTick() / 10 % 2 == 0;
        if (!w.bg(p).isEmpty()) { int r = z.klas() ? 1 : 0, x = z.fold() ? 145 : z.klas() ? 52 : 55; if (!(w instanceof Zamek)) c.small(r, z.klas() ? 9 : 10, time("H:mm")); c.img(r, x, "stav"); c.img(r, x + 18, Baterka.icon(p)); if (z.fold() && !(w instanceof Plocha) && !(w instanceof Lista) && !(w instanceof Heslo h && h.want != null)) side(p, c, 90); }
        w.draw(p, c); if (t.cur && t.grab) { int y = (int) t.cy, x = (int) t.cx; c.img(y / 9, x, "ku" + y % 9 + "_0"); if (y / 9 < 15) c.img(y / 9 + 1, x, "ku" + y % 9 + "_1"); } Component[] o = new Component[16]; for (int i = 0; i < 16; i++) o[i] = c.row(i); return o;
    }
    private void show(Player p) { Win o = win.get(p.getUniqueId()); if (o != null) { paint(p, o); return; } Tel t = open.get(p.getUniqueId()); if (t != null && !t.anim) paint(t, page(p, t)); }
    private void go(Player p, Okno w) { Win o = win.get(p.getUniqueId()); if (o != null) { o.st.push(w); paint(p, o); return; } Tel t = open.get(p.getUniqueId()); if (t == null) return; if (t.anim) { t.st.push(w); return; } Component[] a = page(p, t); t.st.push(w); wipe(p, t, a, false); }
    /** přechod: nová obrazovka vyjede zdola, při návratu zase sjede dolů */
    private void wipe(Player p, Tel t, Component[] a, boolean down) {
        Component[] b = page(p, t); t.anim = true; int[] s = {5, 11, 16}; for (int i = 0; i < 3; i++) { int k = down ? 16 - s[i] : s[i]; boolean z = i == 2; Runnable r = () -> { if (!p.isOnline() || open.get(p.getUniqueId()) != t) return; Component[] c = new Component[16]; for (int y = 0; y < 16; y++) { boolean top = y < 16 - k; c[y] = down ? top ? b[y] : a[y - (16 - k)] : top ? a[y] : b[y - (16 - k)]; } paint(t, c); if (z) { t.anim = false; show(p); } }; if (i == 0) r.run(); else Bukkit.getScheduler().runTaskLater(pl, r, i); }
    }
    private void back(Player p) { Win o = win.get(p.getUniqueId()); if (o != null) { if (o.st.size() > 1) o.st.pop(); paint(p, o); return; } Tel t = open.get(p.getUniqueId()); if (t == null) return; if (t.st.size() == 1 || locked(t)) { hide(p, true); return; } Component[] a = page(p, t); t.st.pop(); Zvuk.phone(p, "zpet"); wipe(p, t, a, true); }
    private static boolean locked(Tel t) { return t.st.peek() instanceof Zamek || t.st.peek() instanceof Heslo h && h.want != null; }
    void hide(Player p, boolean snd) {
        win.remove(p.getUniqueId());
        release(p); Tel t = open.remove(p.getUniqueId()); if (t == null) return; dress(p); if (snd && isPhone(p.getInventory().getItemInMainHand())) { pose(p, "_x", 6); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline() && !open.containsKey(p.getUniqueId()) && !cam.containsKey(p.getUniqueId())) dress(p); }, 7); } if (!locked(t)) shut.put(p.getUniqueId(), System.currentTimeMillis()); if (snd) Zvuk.phone(p, "zavrit"); Runnable end = () -> { try { t.o.unregister(); } catch (IllegalStateException ignored) { } Objective b = t.sb.getObjective("ssl"); if (b != null) b.setDisplaySlot(DisplaySlot.SIDEBAR); };
        if (snd && p.isOnline()) { String[] f = t.closed ? new String[0] : typ(p).fold() ? new String[]{"m2", "m1"} : typ(p).flip() ? new String[]{"z3", "z2", "z1"} : new String[0]; if (f.length > 0) { t.anim = true; frames(p, t, f, end); } else slide(p, t, new int[]{2, 6, 11}, end); } else end.run();
    }
    private void tick() {
        for (UUID u : List.copyOf(open.keySet())) { Player p = Bukkit.getPlayer(u); if (p == null) { open.remove(u); continue; } Tel t = open.get(u); if (!usable(p.getWorld()) || p.isDead() || p.getScoreboard() != t.sb || !isPhone(p.getInventory().getItemInMainHand())) hide(p, false); else if (t.st.peek() instanceof Plocha || Bukkit.getCurrentTick() % 20 < 10) show(p); }
        for (UUID u : List.copyOf(cam.keySet())) { Player p = Bukkit.getPlayer(u); if (p == null) { cam.remove(u); continue; } if (!usable(p.getWorld()) || p.isDead() || !isPhone(p.getInventory().getItemInMainHand())) camOff(p); else finder(p); }
    }
    public void shutdown() { for (Player p : Bukkit.getOnlinePlayers()) { hide(p, false); camOff(p); } }

    // ---------------- foťák ----------------
    private static final String[] ZOOM = {"1×", "1,5×", "2×", "3×", "5×", "10×"}; static final double[] Z = {1, 1.5, 2, 3, 5, 10}; private static final NamespacedKey FOV = U.key("mobil_zoom");
    static final String[] FILTR = {"Bez filtru", "Černobílý", "Noir", "Sépie", "Západ slunce", "Ledový", "Neon", "Retro", "Noční vidění"};
    private void camera(Player p) { Kam k = new Kam(); k.slot = k.last = p.getInventory().getHeldItemSlot(); k.act = Bukkit.getCurrentTick(); cam.put(p.getUniqueId(), k); Zvuk.phone(p, "klik"); fov(p, 0); finder(p); }
    /** skutečné přiblížení obrazu: hra zužuje zorné pole podle rychlosti hráče */
    private static void fov(Player p, int z) { var a = p.getAttribute(Attribute.MOVEMENT_SPEED); if (a == null) return; a.removeModifier(FOV); if (z > 0) a.addTransientModifier(new AttributeModifier(FOV, Math.max(-1, 2 / Math.min(2, Z[z]) - 2), AttributeModifier.Operation.MULTIPLY_SCALAR_1)); }
    private void finder(Player p) {
        Kam k = cam.get(p.getUniqueId()); if (k == null) return; int[] g = G.get("hledacek"); if (!k.busy) p.showTitle(Title.title(Component.empty(), Component.text(String.valueOf((char) g[0]), NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none()), Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ofMillis(100))));
        U.bar(p, "&f" + (k.selfie ? "🤳 " : "📷 ") + "&e" + (k.selfie ? "Selfie" : ZOOM[k.zoom]) + "  &8•  &b" + tr(p, FILTR[k.filter]) + "  &8•  &clevé nebo mezerník &7= zpět  &8•  &fpravé &7= vyfotit  &fF &7= selfie  &fShift &7= filtr");
    }
    private void stick(Player p, Kam k) { if (k.tyc != null) { if (p.isOnline() && pl.isEnabled()) k.tyc.close(); else k.tyc.remove(); k.tyc = null; grip(p, false); } }
    /** dokud je mobil na tyči, drží hráč v ruce jen rukojeť */
    private static void grip(Player p, boolean on) { if (!on) { dress(p); return; } ItemStack i = p.getInventory().getItemInMainHand(); if (!isPhone(i)) return; var m = i.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "selfie_rukojet")); i.setItemMeta(m); }
    private void camOff(Player p) { Kam old = cam.remove(p.getUniqueId()); if (old == null) return; stick(p, old); fov(p, 0); p.clearTitle(); U.bar(p, " "); }
    private void snap(Player p, Kam k) {
        if (k.busy) return; if (k.selfie && !Foto.room(p)) { U.msg(p, "&7Na selfie potřebuješ před sebou &fdva volné bloky&7."); Zvuk.phone(p, "chyba"); return; } k.busy = true; p.clearTitle(); p.swingMainHand(); if (k.tyc != null) k.tyc.press(); if (SvSurvival.is(p.getWorld())) Baterka.use(p, .4); Zvuk.at(p.getLocation(), "mobil.spoust", SoundCategory.PLAYERS, 1, 1, 16, Sound.ITEM_SPYGLASS_USE); p.spawnParticle(Particle.FLASH, p.getEyeLocation().add(p.getLocation().getDirection().multiply(1.5)), 1, 0, 0, 0, 0, Color.WHITE);
        Foto.take(pl, p, k.selfie, k.selfie ? 1 : 1 / Z[k.zoom], m -> { k.busy = false; if (m == null || !p.isOnline()) return; pl.survival.mobil.keep(p, filter(m, k.filter)); Zvuk.phone(p, "hotovo"); U.title(p, "&f", "&a📷 Uloženo do galerie"); });
    }
    static java.awt.image.BufferedImage filter(java.awt.image.BufferedImage m, int f) {
        if (f == 0) return m; int w = m.getWidth(), h = m.getHeight(); for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int c = m.getRGB(x, y); double r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, l = .3 * r + .59 * g + .11 * b, v = 1 - Math.min(.55, (Math.pow(x * 2.0 / w - 1, 2) + Math.pow(y * 2.0 / h - 1, 2)) * .32);
            switch (f) { case 1 -> r = g = b = l; case 2 -> r = g = b = ((l - 128) * 1.6 + 112) * v; case 3 -> { r = l * 1.12 + 18; g = l * .92 + 6; b = l * .68; } case 4 -> { r = r * 1.18 + 22; g = g * .98 + 6; b *= .78; } case 5 -> { r *= .82; g = g * 1.0 + 6; b = b * 1.18 + 20; } case 6 -> { r = l < 128 ? 40 + l * 1.4 : 220 + (l - 128) * .27; g = l * .75; b = 90 + l * .75; } case 8 -> { double n = 255 * Math.pow(l / 255, .45); r = n * .25; g = n * 1.05 * v; b = n * .35; } default -> { r = (r * .85 + l * .15) * v + 24; g = (g * .85 + l * .15) * v + 16; b = (b * .7 + l * .3) * v + 26; } }
            m.setRGB(x, y, lim(r) << 16 | lim(g) << 8 | lim(b)); } return m;
    }
    private static int lim(double v) { return (int) Math.max(0, Math.min(255, v)); }

    // ---------------- ovládání ----------------
    /** kolečko: hotbar se nepohne, jen se spočítá, o kolik políček hráč otočil */
    private static int turn(int[] s, long held, int now) { int from = System.currentTimeMillis() - held < 220 ? s[1] : s[0], d = now - from; if (d > 4) d -= 9; if (d < -4) d += 9; return d; }
    @EventHandler(priority = EventPriority.LOWEST) public void wheel(PlayerItemHeldEvent e) {
        Player p = e.getPlayer(); Tel t = open.get(p.getUniqueId()); Kam k = cam.get(p.getUniqueId()); if (t == null && k == null) return; e.setCancelled(true); int d;
        if (t != null) { d = turn(new int[]{t.slot, t.last}, t.held, e.getNewSlot()); t.last = e.getNewSlot(); t.held = System.currentTimeMillis(); if (d == 0) return; t.cur = false; Okno w = t.st.peek(); int n = w.size(p); if (n < 2) return; w.sel = Math.floorMod(w.sel + d, n); Zvuk.phone(p, "hra.vyber"); show(p); }
        else { d = turn(new int[]{k.slot, k.last}, k.held, e.getNewSlot()); k.last = e.getNewSlot(); k.held = System.currentTimeMillis(); if (d == 0 || k.selfie) return; int z = Math.max(0, Math.min(Z.length - (has(p, "modul_cocka") ? 1 : 2), k.zoom - Integer.signum(d))); if (z != k.zoom) { k.zoom = z; fov(p, z); Zvuk.phone(p, "hra.vyber"); finder(p); } }
    }
    private boolean fresh(Player p) { int now = Bukkit.getCurrentTick(); Tel t = open.get(p.getUniqueId()); if (t != null) { if (now - t.act < 3) return false; t.act = now; return true; } Kam k = cam.get(p.getUniqueId()); if (k == null || now - k.act < 3) return false; k.act = now; return true; }
    private void ok(Player p) { if (!fresh(p)) return; Tel t = open.get(p.getUniqueId()); if (t != null) { if (t.anim) return; Zvuk.phone(p, "klik"); pose(p, "_t", 5); t.st.peek().ok(p); } else snap(p, cam.get(p.getUniqueId())); }
    private void no(Player p) { if (!fresh(p)) return; if (open.containsKey(p.getUniqueId())) back(p); else { camOff(p); open(p); } }
    /** vrací true, když klik patřil mobilu */
    boolean click(Player p, Action a) { if (!active(p)) return false; if (a.isRightClick()) press(p, false); else if (a.isLeftClick()) press(p, true); return true; }
    /** s myší je levé = potvrdit a pravé = zpět, s kolečkem obráceně; foťák pořád stejně */
    private void press(Player p, boolean left) { Tel t = open.get(p.getUniqueId()); if (t != null && t.grab ? left : !left) { if (t != null && t.grab && t.cur && t.st.peek().at(p, shape(p, t), (int) t.cx, (int) t.cy) < 0) return; ok(p); } else no(p); }

    // ---------------- myš a WASD ----------------
    private static final NamespacedKey OVL = U.key("mobil_kolecko"), DRZI = U.key("mobil_rychlost"), SKOK = U.key("mobil_skok"); private static final double SENS = 2.3;
    static boolean mouse(Player p) { return p.getPersistentDataContainer().getOrDefault(OVL, PersistentDataType.BYTE, (byte) 0) == 0; }
    /** hráč stojí a otáčením hlavy jezdí kurzorem po displeji */
    private void grab(Player p, Tel t) { if (!mouse(p) || t.grab || p.isInsideVehicle()) return; t.grab = true; t.oy = t.ly = p.getYaw(); t.op = t.lp = Math.max(-60, Math.min(60, p.getPitch())); t.cur = false; p.getPersistentDataContainer().set(DRZI, PersistentDataType.FLOAT, p.getWalkSpeed()); p.setWalkSpeed(0); var a = p.getAttribute(Attribute.JUMP_STRENGTH); if (a != null) { a.removeModifier(SKOK); a.addTransientModifier(new AttributeModifier(SKOK, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1)); } }
    private void release(Player p) { Tel t = open.get(p.getUniqueId()); if (t != null) t.grab = t.cur = false; Float s = p.getPersistentDataContainer().get(DRZI, PersistentDataType.FLOAT); if (s == null) return; p.getPersistentDataContainer().remove(DRZI); p.setWalkSpeed(s <= 0 ? .2f : s); var a = p.getAttribute(Attribute.JUMP_STRENGTH); if (a != null) a.removeModifier(SKOK); }
    @EventHandler(priority = EventPriority.MONITOR) public void look(PlayerMoveEvent e) {
        Tel t = open.get(e.getPlayer().getUniqueId()); if (t == null || !t.grab) return; float y = e.getTo().getYaw(), q = e.getTo().getPitch(); if (y == t.ly && q == t.lp) return;
        if (t.pend && Math.abs(turnDeg(y, t.oy)) + Math.abs(q - t.op) < 7) { t.pend = false; t.ly = y; t.lp = q; return; }   // pohled se právě vrátil na začátek
        double dx = turnDeg(y, t.ly) * SENS, dy = (q - t.lp) * SENS; t.ly = y; t.lp = q; Typ z = shape(e.getPlayer(), t); boolean k = z.klas() && !(t.st.peek() instanceof Heslo); double x1 = k ? 82 : z.w - 4, y0 = k ? 10 : 2, y1 = k ? 79 : 138; t.cx += dx; t.cy += dy; t.push = t.cx > x1 + 1 ? 1 : t.cx < 1 ? -1 : t.cy > y1 + 1 ? 2 : t.cy < y0 - 1 ? -2 : 0; t.cx = Math.max(k ? 6 : 2, Math.min(x1, t.cx)); t.cy = Math.max(y0, Math.min(y1, t.cy)); t.cur = t.dirty = true;
    }
    private static float turnDeg(float a, float b) { float d = (a - b) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; }
    private void mice() {
        for (var e : List.copyOf(open.entrySet())) { Player p = Bukkit.getPlayer(e.getKey()); Tel t = e.getValue(); if (p == null || !t.grab) continue; int now = Bukkit.getCurrentTick(); Okno w = t.st.peek();
            if (!t.pend && Math.abs(turnDeg(t.ly, t.oy)) + Math.abs(t.lp - t.op) > 12) { t.pend = true; p.setRotation(t.oy, t.op); }
            if (t.anim) continue; if (t.wasd > 0 && ++t.wasd > 9 && t.wasd % 3 == 0) keys(p, t, p.getCurrentInput());
            if (t.push != 0 && now % 6 == 0) { int q = t.push; t.push = 0; if (w.edge(p, shape(p, t), q == 1 ? 1 : q == -1 ? -1 : 0, q == 2 ? 1 : q == -2 ? -1 : 0)) { Zvuk.phone(p, "hra.vyber"); t.dirty = true; } }
            if (!t.dirty) continue; t.dirty = false; int i = w.at(p, shape(p, t), (int) t.cx, (int) t.cy); if (i >= 0 && i != w.sel) { w.sel = i; Zvuk.phone(p, "hra.vyber"); } show(p); }
    }
    @EventHandler public void input(PlayerInputEvent e) { Player p = e.getPlayer(); if (e.getInput().isJump() && cam.containsKey(p.getUniqueId())) { no(p); return; } Tel t = open.get(p.getUniqueId()); if (t == null || !t.grab || t.anim) return; Input i = e.getInput(); t.wasd = i.isForward() || i.isBackward() || i.isLeft() || i.isRight() ? 1 : 0; if (i.isJump() && !p.getCurrentInput().isJump()) { t.cur = false; ok(p); return; } if (t.wasd == 1) keys(p, t, i); }
    private void keys(Player p, Tel t, Input i) { Okno w = t.st.peek(); int n = w.size(p), c = w.cols(shape(p, t)), d = i.isForward() ? -c : i.isBackward() ? c : i.isLeft() ? -1 : i.isRight() ? 1 : 0; if (d == 0) { t.wasd = 0; return; } if (c == 1 && (i.isLeft() || i.isRight()) && !i.isForward() && !i.isBackward()) { t.wasd = 0; if (i.isLeft()) no(p); else ok(p); return; } int s = w.sel + d; if (s < 0 || s >= n) { if (Math.abs(d) > 1 && s >= n && w.sel / c < (n - 1) / c) s = n - 1; else return; } w.sel = s; t.cur = false; Zvuk.phone(p, "hra.vyber"); show(p); }
    @EventHandler(priority = EventPriority.LOWEST) public void use(PlayerInteractEvent e) {
        Player p = e.getPlayer(); if (e.getAction() == Action.PHYSICAL) return; if (active(p)) { e.setCancelled(true); npc.put(p.getUniqueId(), Bukkit.getCurrentTick()); if (e.getHand() == EquipmentSlot.HAND) click(p, e.getAction()); }   // tentýž klik nesmí mobil zase otevřít
    }
    /** pojistka: levé kliknutí, které hra neohlásí jako klik (kousek od bloku, na postavu) */
    private final Map<UUID, Integer> sw = new HashMap<>();
    @EventHandler public void swing(org.bukkit.event.player.PlayerAnimationEvent e) { Player p = e.getPlayer(); UUID u = p.getUniqueId(); if (!active(p)) return; int now = Bukkit.getCurrentTick(); if (now - sw.getOrDefault(u, -99) > 5 && now - npc.getOrDefault(u, -99) > 3) press(p, true); sw.put(u, now); }
    @EventHandler(priority = EventPriority.LOWEST) public void ent(PlayerInteractEntityEvent e) { Player p = e.getPlayer(); if (active(p)) { e.setCancelled(true); if (e.getHand() == EquipmentSlot.HAND) press(p, false); } else npc.put(p.getUniqueId(), Bukkit.getCurrentTick()); }
    @EventHandler(priority = EventPriority.LOWEST) public void ent2(PlayerInteractAtEntityEvent e) { ent(e); }
    /** klik na postavu nesmí zároveň vytáhnout mobil */
    boolean busy(Player p) { return Bukkit.getCurrentTick() - npc.getOrDefault(p.getUniqueId(), -99) < 3; }
    @EventHandler(priority = EventPriority.LOWEST) public void hit(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) { if (active(e.getPlayer())) { e.setCancelled(true); press(e.getPlayer(), true); } }
    @EventHandler(priority = EventPriority.LOWEST) public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer(); Tel t = open.get(p.getUniqueId()); Kam k = cam.get(p.getUniqueId()); if (t == null && k == null) return; e.setCancelled(true); if (!fresh(p)) return;
        if (k != null) selfie(p, k); else if (t.st.size() == 1 || locked(t)) hide(p, true); else { while (t.st.size() > 1) t.st.pop(); Zvuk.phone(p, "zpet"); show(p); }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void drop(PlayerDropItemEvent e) { Player p = e.getPlayer(); if (!active(p)) return; e.setCancelled(true); Bukkit.getScheduler().runTask(pl, () -> { camOff(p); hide(p, true); }); }   // až hra vrátí mobil do ruky
    /** lišta sjede shora přes to, co je na displeji */
    private void pull(Player p, Tel t) {
        boolean up = t.st.peek() instanceof Lista; Component[] a = page(p, t); if (up) t.st.pop(); else t.st.push(new Lista()); Component[] b = page(p, t); Zvuk.phone(p, up ? "zpet" : "lista"); t.anim = true; int[] s = {3, 7, 11, 16};
        for (int i = 0; i < 4; i++) { int k = s[i]; Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline() || open.get(p.getUniqueId()) != t) return; Component[] c = new Component[16]; for (int y = 0; y < 16; y++) c[y] = up ? y < 16 - k ? a[y] : b[y] : y < k ? b[y] : a[y]; paint(t, c); if (k == 16) t.anim = false; }, i); }
    }
    @EventHandler public void sneak(PlayerToggleSneakEvent e) { Player p = e.getPlayer(); Tel t = open.get(p.getUniqueId()); if (t != null && e.isSneaking() && !t.anim && !locked(t)) { pull(p, t); return; } Kam k = cam.get(p.getUniqueId()); if (k == null || !e.isSneaking()) return; k.filter = (k.filter + 1) % (FILTR.length - (has(e.getPlayer(), "modul_cocka") ? 0 : 1)); Zvuk.phone(e.getPlayer(), "hra.vyber"); finder(e.getPlayer()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && active(p)) { camOff(p); hide(p, false); } }
    @EventHandler public void inv(InventoryOpenEvent e) { if (e.getPlayer() instanceof Player p) { camOff(p); hide(p, false); } }
    @EventHandler public void world(PlayerChangedWorldEvent e) { win.remove(e.getPlayer().getUniqueId()); camOff(e.getPlayer()); hide(e.getPlayer(), false); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { camOff(e.getPlayer()); hide(e.getPlayer(), false); npc.remove(e.getPlayer().getUniqueId()); win.remove(e.getPlayer().getUniqueId()); shut.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void join(PlayerJoinEvent e) { release(e.getPlayer()); dress(e.getPlayer()); fov(e.getPlayer(), 0); }
}
