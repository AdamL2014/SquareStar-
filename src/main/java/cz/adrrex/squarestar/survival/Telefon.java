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
    static { try (var in = Telefon.class.getResourceAsStream("/telefon.txt")) { for (String s : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) { String[] a = s.split("\\|"); G.put(a[0], new int[]{Integer.parseInt(a[1], 16), Integer.parseInt(a[2])}); } } catch (Exception e) { throw new ExceptionInInitializerError(e); } }
    static final String[] TAPETY = {"mars", "vesmir", "les", "neon", "had", "lava"}; private static final NamespacedKey TAP = U.key("mobil_tapeta");

    // ---------------- kreslení ----------------
    /** plátno: na každý řádek se skládají obrázky a texty na přesné místo */
    static final class Plat {
        final TextComponent.Builder[] b = new TextComponent.Builder[16]; final int[] cur = new int[16];
        Plat(String bg, String kryt) { for (int i = 0; i < 16; i++) { b[i] = Component.text(); img(i, 0, bg + "_" + i); if (!kryt.isEmpty()) img(i, 0, "k_" + kryt + "_" + i); } }
        void put(int r, int x, Component c, int w) { if (x != cur[r]) b[r].append(Karty.move(x - cur[r])); b[r].append(c); cur[r] = x + w; }
        void img(int r, int x, String n) { int[] g = G.get(n); if (g != null && g[1] > 0) put(r, x, Component.text(String.valueOf((char) g[0]), NamedTextColor.WHITE).font(FONT), g[1] + 1); }
        void two(int r, int x, String n) { img(r, x, n + "_0"); img(r + 1, x, n + "_1"); }
        void text(int r, int x, String s) { Component c = U.c(s); put(r, x, c, Karty.wide(c)); }
        void mid(int r, String s) { Component c = U.c(s); int w = Karty.wide(c); put(r, (W - w) / 2, c, w); }
        void right(int r, int x, String s) { Component c = U.c(s); int w = Karty.wide(c); put(r, x - w, c, w); }
        Component row(int r) { if (cur[r] != W) { b[r].append(Karty.move(W - cur[r])); cur[r] = W; } return b[r].build(); }
    }
    static String fit(String s, int w) { if (Karty.wide(U.c(s)) <= w) return s; while (s.length() > 1 && Karty.wide(U.c(s + "…")) > w) s = s.substring(0, s.length() - 1); return s.replaceAll("[&\\s]+$", "") + "…"; }
    static List<String> wrap(String s, int w) { List<String> o = new ArrayList<>(); StringBuilder l = new StringBuilder(); for (String q : s.split(" ")) { while (Karty.wide(Component.text(q)) > w) { int n = q.length(); while (n > 1 && Karty.wide(Component.text(q.substring(0, n))) > w) n--; if (!l.isEmpty()) { o.add(l.toString()); l.setLength(0); } o.add(q.substring(0, n)); q = q.substring(n); } if (!l.isEmpty() && Karty.wide(Component.text(l + " " + q)) > w) { o.add(l.toString()); l.setLength(0); } if (!l.isEmpty()) l.append(' '); l.append(q); } if (!l.isEmpty()) o.add(l.toString()); return o; }

    // ---------------- obrazovky ----------------
    abstract static class Okno { int sel; abstract int size(Player p); abstract void draw(Player p, Plat c); abstract void ok(Player p); String bg(Player p) { return "app"; } int step(Player p) { return 1; } }
    /** položka seznamu; zap = přepínač (null = není) */
    record Pol(String a, String b, Boolean zap, Consumer<Player> ok) { Pol(String a, String b, Consumer<Player> ok) { this(a, b, null, ok); } }
    final class Seznam extends Okno {
        final String t; final Function<Player, List<Pol>> f; List<Pol> l = List.of(); Seznam(String t, Function<Player, List<Pol>> f) { this.t = t; this.f = f; }
        int size(Player p) { l = f.apply(p); return l.size(); }
        void draw(Player p, Plat c) {
            size(p); sel = Math.max(0, Math.min(sel, l.size() - 1)); c.text(1, 7, fit(tr(p, t), 74)); int from = Math.max(0, Math.min(sel - 2, l.size() - 5)); if (l.isEmpty()) c.mid(7, tr(p, "&8Nic tu není"));
            for (int i = from; i < Math.min(l.size(), from + 5); i++) { Pol q = l.get(i); int r = 3 + (i - from) * 2; c.two(r, 4, i == sel ? "vyber" : "radek"); int w = q.zap == null ? 72 : 56; if (q.b == null) c.text(r, 9, fit(tr(p, "&f" + q.a), w)); else { c.text(r, 9, fit(tr(p, "&f" + q.a), w)); c.text(r + 1, 9, fit(tr(p, (i == sel ? "&f" : "&7") + q.b), w)); } if (q.zap != null) c.img(r, 68, q.zap ? "zap" : "vyp"); }
            if (l.size() > 5) c.mid(13, "&8" + (sel + 1) + "/" + l.size());
        }
        void ok(Player p) { if (sel < l.size()) l.get(sel).ok.accept(p); }
    }
    record App(String id, String name, int badge, boolean out, Consumer<Player> run) { }
    final class Plocha extends Okno {
        int size(Player p) { return apps(p).size(); } String bg(Player p) { return TAPETY[Math.floorMod(p.getPersistentDataContainer().getOrDefault(TAP, PersistentDataType.INTEGER, 0), TAPETY.length)]; }
        void draw(Player p, Plat c) {
            List<App> l = apps(p); int page = sel / 16, n = (l.size() + 15) / 16; for (int i = page * 16; i < Math.min(l.size(), page * 16 + 16); i++) { App a = l.get(i); int k = i % 16, x = 4 + k % 4 * 21, r = 1 + k / 4 * 3; c.two(r, x, (i == sel ? "s_" : "i_") + a.id); if (a.badge > 0) c.img(r, x + 13, "tecka"); }
            c.mid(13, fit(tr(p, "&f&l" + l.get(sel).name), 80)); if (n > 1) for (int i = 0; i < n; i++) c.img(14, W / 2 - n * 3 + i * 6, i == page ? "p1" : "p0");
        }
        void ok(Player p) { App a = apps(p).get(sel); if (a.out) hide(p, false); a.run.accept(p); }
    }
    /** konverzace s bublinami */
    final class Pokec extends Okno {
        final UUID who; final String name; Pokec(Player o) { who = o.getUniqueId(); name = o.getName(); } int size(Player p) { return 2; }
        void draw(Player p, Plat c) {
            Mobil m = pl.survival.mobil; m.read(p, who); c.text(1, 7, "&f&l" + fit(name, 68)); List<Object[]> r = new ArrayList<>(); for (Mobil.Msg q : m.talk(p, who)) { boolean me = q.from().equals(p.getUniqueId()); for (String s : wrap(q.text().replace("&", "＆"), 58)) r.add(new Object[]{me, s}); }
            if (r.isEmpty()) c.mid(6, tr(p, "&8Napiš první!")); int n = Math.min(9, r.size()), y = 3 + 9 - n; for (Object[] q : r.subList(r.size() - n, r.size())) { boolean me = (boolean) q[0]; Component t = Component.text((String) q[1], NamedTextColor.WHITE); int w = Karty.wide(t) + 6, x = me ? 85 - w : 5, k = x; for (int z = 64; z > 0; z /= 2) while (w - (k - x) >= z) { c.img(y, k, (me ? "b_ja_" : "b_on_") + z); k += z; } c.put(y, x + 3, t, w - 6); y++; }
            c.img(13, 4, sel == 0 ? "vyber1" : "radek1"); c.mid(13, tr(p, "&f✎ Napsat")); c.img(14, 4, sel == 1 ? "vyber1" : "radek1"); c.mid(14, tr(p, "&fPoslat fotku"));
        }
        void ok(Player p) { Player o = Bukkit.getPlayer(who); if (o == null) { U.bar(p, "&cHráč už není online"); Zvuk.phone(p, "chyba"); return; } if (sel == 1) { pl.survival.mobil.last(p, o); show(p); } else Mobil.ask(pl, p, "&b💬 " + name, "Zpráva", 200, s -> { if (!s.isBlank()) pl.survival.mobil.say(p, o, s.strip()); show(p); }); }
    }
    final class Info extends Okno {
        int size(Player p) { return 1; } void draw(Player p, Plat c) { c.text(1, 7, tr(p, "&f&lPočasí")); int y = 3; for (String s : pl.survival.mobil.facts(p)) { if (y > 13) break; c.text(y++, 7, fit(s, 78)); } } void ok(Player p) { back(p); }
    }

    // ---------------- stav ----------------
    private static final class Tel { final Deque<Okno> st = new ArrayDeque<>(); Scoreboard sb; Objective o; final Component[] shown = new Component[16]; int slot, last, act; long held; boolean anim; }
    private static final class Kam { int zoom, filter, sel; boolean selfie, busy; Tyc tyc; int slot, last, act; long held; }
    private final SquareStar pl; private final Map<UUID, Tel> open = new HashMap<>(); private final Map<UUID, Kam> cam = new HashMap<>(); private final Map<UUID, Integer> npc = new HashMap<>();
    static Telefon I;
    Telefon(SquareStar pl) { I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20, 10); }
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
        l.add(new App("dilna", "Herní dílna", 0, false, q -> Dilna.I.app(q))); l.add(new App("vylepseni", "Vylepšení", 0, false, q -> go(q, upgrades()))); if (sv && has(p, "modul_antena")) l.add(new App("radar", "Radar", 0, false, q -> go(q, radar()))); l.add(new App("uloziste", "Úložiště", 0, false, q -> go(q, storage()))); l.add(new App("parta", "Parta", 0, true, q -> pl.party.openMenu(q))); l.add(new App("hlas", "Hlasový chat", 0, true, q -> q.performCommand("hlas"))); l.add(new App("rekordy", "Statistiky", 0, true, q -> q.performCommand("stats")));
        if (sv) { l.add(new App("rezidence", "Rezidence", 0, false, q -> go(q, home()))); l.add(new App("kralovstvi", "Království", 0, true, q -> q.performCommand("kralovstvi"))); l.add(new App("pravek", "Pravěk", 0, true, q -> q.performCommand("pravek"))); } else { l.add(new App("studio", "Studio náhledovek", 0, false, q -> Studio.I.app(q))); l.add(new App("rezidence", "Survival", 0, true, q -> q.performCommand("survival"))); }
        for (var h : Dilna.I.icons(p)) l.add(new App("g" + h.color, h.name, 0, true, q -> Dilna.I.launch(q, h)));
        if (!sv && pl.xmas.active()) l.add(new App("advent", "Advent", 0, true, q -> pl.xmas.openCalendar(q))); return l;
    }
    private Okno contacts() { return new Seznam("&f&lZprávy", p -> { List<Pol> l = new ArrayList<>(); for (Player o : pl.survival.mobil.people(p)) { int n = pl.survival.mobil.unread(p, o); l.add(new Pol((n > 0 ? "&c● &f" : pl.friends.are(p, o) ? "&d♥ &f" : "") + o.getName(), n > 0 ? "&c" + n + " nové" : SvSurvival.is(o.getWorld()) ? "V survivalu" : pl.games.of(o) != null ? "Ve hře" : "V lobby", q -> go(q, person(o)))); } return l; }); }
    private Okno person(Player o) { return new Seznam("&f&l" + o.getName(), p -> { List<Pol> l = new ArrayList<>(); l.add(new Pol("Napsat", "Nová zpráva", q -> go(q, new Pokec(o)))); l.add(new Pol("Poslat fotku", "Tu poslední", q -> pl.survival.mobil.last(q, o))); if (!pl.friends.are(p, o)) l.add(new Pol("Přítel +", "Přidat", q -> q.performCommand("pritel add " + o.getName()))); l.add(new Pol("Do party", "Pozvat", q -> q.performCommand("parta invite " + o.getName()))); if (SvSurvival.is(p.getWorld()) && SvSurvival.is(o.getWorld())) l.add(new Pol("Teleport", "Musí přijmout", q -> q.performCommand("tpsurvive " + o.getName()))); return l; }); }
    private Okno home() { return new Seznam("&f&lRezidence", p -> List.of(new Pol("Domů", "Teleport", q -> { hide(q, false); q.performCommand("rez home"); }), new Pol("Informace", null, q -> q.performCommand("rez info")), new Pol("Mapa", null, q -> { hide(q, false); q.performCommand("rez mapa"); }), new Pol("Koupit chunk", "Kde stojíš", q -> q.performCommand("rez koupit")))); }
    private Okno settings() { return new Seznam("&f&lNastavení", p -> { int t = Math.floorMod(p.getPersistentDataContainer().getOrDefault(TAP, PersistentDataType.INTEGER, 0), TAPETY.length); return List.of(new Pol("Baterie", (Baterka.charging(p) ? "&aNabíjí se " : Baterka.pct(p) <= 20 ? "&c" : "&a") + Baterka.pct(p) + " %", q -> U.bar(q, "&7Mobil nabiješ &fnabíječkou&7, &fpowerbankou&7, ve spánku nebo v lobby")),
            new Pol("Tapeta", new String[]{"Mars", "Vesmír", "Minecraft", "Neon", "Had", "Láva"}[t], q -> { q.getPersistentDataContainer().set(TAP, PersistentDataType.INTEGER, (t + 1) % TAPETY.length); show(q); }), new Pol("Zvuky", null, !Zvuk.quiet(p), q -> { Zvuk.toggle(q); show(q); }), new Pol("Jazyk", Lang.en(p) ? "English" : "Čeština", q -> { q.performCommand("jazyk"); show(q); }),
            new Pol("Grafika", "Shadery", q -> { hide(q, false); q.performCommand("grafika"); }), new Pol("Odznak", "Kluk / holka", q -> { hide(q, false); q.performCommand("odznak"); }), new Pol("Ovládání", null, q -> go(q, help()))); }); }
    private Okno help() { return new Seznam("&f&lOvládání", p -> List.of(new Pol("Kolečko myši", "Vybírání", q -> { }), new Pol("Pravý klik", "Potvrdit", q -> { }), new Pol("Levý klik", "Zpět", q -> { }), new Pol("F", "Domů", q -> { }), new Pol("Q", "Schovat", q -> { }))); }
    private Okno storage() { return new Seznam("&f&lÚložiště", p -> { long[] s = pl.survival.mobil.disk(p); return List.of(new Pol("Fotky " + s[0] + "/" + Mobil.keep(p), s[1] / 1024 + " kB", q -> { hide(q, false); pl.survival.mobil.gallery(q, 0); }), new Pol("Scény " + Studio.I.count(p) + "/5", "Ze Studia", q -> { }), new Pol("Smazat staré", "Nechá 10 fotek", q -> { int n = pl.survival.mobil.tidy(q); Zvuk.phone(q, "smazat"); U.bar(q, "&7Smazáno fotek: &f" + n); show(q); })); }); }

    /** seznam z jiné části pluginu (Studio) */
    void list(Player p, String title, Function<Player, List<Pol>> f) { go(p, new Seznam(title, f)); }
    void redraw(Player p) { show(p); }
    void up(Player p) { Tel t = open.get(p.getUniqueId()); if (t != null && t.st.size() > 1) { t.st.pop(); show(p); } }
    void home(Player p) { Tel t = open.get(p.getUniqueId()); if (t == null) return; while (t.st.size() > 1) t.st.pop(); show(p); }

    // ---------------- vylepšení: kryty a moduly z truhel ----------------
    static final String[] KRYT = {"had", "zlaty", "meteorit", "dino", "neon", "lava", "led"}, KRYTN = {"Had", "Zlatý", "Meteorit", "Dinosaur", "Neon", "Láva", "Led"}, MODUL = {"antena", "cocka", "pamet", "zarovka"}, MODN = {"Anténa", "Čočka", "Paměť", "Žárovka"}, MODP = {"Radar staveb", "Zoom 10× a noc", "80 fotek", "Silná svítilna"};
    private static final NamespacedKey MAM = U.key("mobil_mam"), NOSI = U.key("mobil_kryt");
    private static Set<String> owned(Player p) { Set<String> s = new LinkedHashSet<>(List.of(p.getPersistentDataContainer().getOrDefault(MAM, PersistentDataType.STRING, "").split(","))); s.remove(""); return s; }
    static boolean has(Player p, String id) { return owned(p).contains(id); }
    static String kryt(Player p) { return p.getPersistentDataContainer().getOrDefault(NOSI, PersistentDataType.STRING, ""); }
    /** vylepšení, které hráč ještě nemá (do truhly); null = má všechno */
    static ItemStack find(Player p, Random r) { Set<String> s = owned(p); List<String> l = new ArrayList<>(); for (String k : KRYT) if (!s.contains("kryt_" + k)) l.add("kryt_" + k); for (String k : MODUL) if (!s.contains("modul_" + k)) l.add("modul_" + k); return l.isEmpty() ? null : SvItems.item(l.get(r.nextInt(l.size())), 1); }
    private static void wear(Player p, String k) { var d = p.getPersistentDataContainer(); if (k.isEmpty()) d.remove(NOSI); else d.set(NOSI, PersistentDataType.STRING, k); dress(p); }
    /** mobil v ruce vypadá podle krytu */
    static void dress(Player p) { String k = kryt(p); NamespacedKey m = new NamespacedKey("squarestar", k.isEmpty() ? "mobil" : "mobil_" + k); for (ItemStack i : p.getInventory().getContents()) if (isPhone(i) && !m.equals(i.getItemMeta().getItemModel())) { var q = i.getItemMeta(); q.setItemModel(m); i.setItemMeta(q); } }
    @EventHandler(priority = EventPriority.HIGH) public void install(PlayerInteractEvent e) {
        String id = e.getItem() == null || !e.getAction().isRightClick() ? null : SvItems.id(e.getItem()); if (id == null || !id.startsWith("kryt_") && !id.startsWith("modul_")) return; e.setCancelled(true); if (e.getHand() != EquipmentSlot.HAND) return; Player p = e.getPlayer(); Set<String> s = owned(p); if (!s.add(id)) { U.bar(p, "&7Tohle už v mobilu máš. Dej to kamarádovi!"); return; }
        e.getItem().setAmount(e.getItem().getAmount() - 1); p.getPersistentDataContainer().set(MAM, PersistentDataType.STRING, String.join(",", s)); p.playSound(p, Sound.BLOCK_SMITHING_TABLE_USE, 1, 1.4f); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, .7f, 1.5f); if (id.startsWith("kryt_")) { wear(p, id.substring(5)); U.title(p, "&b&l📱 Nový kryt!", "&7Mobil má nový vzhled"); } else U.title(p, "&b&l📱 Vylepšeno!", "&7" + MODP[Arrays.asList(MODUL).indexOf(id.substring(6))]);
    }
    private Okno upgrades() { return new Seznam("&f&lVylepšení", p -> { List<Pol> l = new ArrayList<>(); Set<String> s = owned(p); String on = kryt(p); l.add(new Pol("Bez krytu", on.isEmpty() ? "&aNasazený" : "Nasadit", q -> { wear(q, ""); show(q); })); for (int i = 0; i < KRYT.length; i++) { String k = KRYT[i]; if (s.contains("kryt_" + k)) l.add(new Pol("Kryt " + KRYTN[i], on.equals(k) ? "&aNasazený" : "Nasadit", q -> { wear(q, k); show(q); })); } for (int i = 0; i < MODUL.length; i++) if (s.contains("modul_" + MODUL[i])) l.add(new Pol(MODN[i], "&a" + MODP[i], q -> { })); int miss = KRYT.length + MODUL.length - s.size(); if (miss > 0) l.add(new Pol("Chybí ještě " + miss, "V truhlách", q -> U.bar(q, "&7Vylepšení najdeš v truhlách v survivalu. Klikni s ním pravým."))); return l; }); }
    /** radar: nejbližší stavby se šipkou podle toho, kam se hráč dívá */
    private Okno radar() { return new Seznam("&f&lRadar", p -> { List<Pol> l = new ArrayList<>(); if (!p.getWorld().getName().equals(SvSurvival.SURV)) return l; for (Object[] o : SvStructures.near(p.getLocation(), 8)) { double dx = (int) o[1] - p.getX(), dz = (int) o[2] - p.getZ(), a = Math.toDegrees(Math.atan2(-dx, dz)) - p.getYaw(); String s = "⬆⬈➡⬊⬇⬋⬅⬉"; int k = Math.floorMod((int) Math.round(a / 45), 8); l.add(new Pol((String) o[0], "&a" + s.charAt(k) + " &f" + (int) Math.hypot(dx, dz) + " m", q -> U.msg(q, "&a📡 " + o[0] + "&7: &f" + o[1] + " " + o[2]))); } return l; }); }

    // ---------------- otevření a zavření ----------------
    public void toggle(Player p) { if (cam.containsKey(p.getUniqueId())) return; if (open.containsKey(p.getUniqueId())) hide(p, true); else open(p); }
    public void open(Player p) {
        UUID u = p.getUniqueId(); if (open.containsKey(u) || cam.containsKey(u) || !usable(p.getWorld()) || p.getGameMode() == GameMode.SPECTATOR) return; Scoreboard sb = p.getScoreboard(); if (Baterka.empty(p)) { Baterka.refuse(p); return; } if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) { U.bar(p, "&7📱 Mobil se zapíná…"); return; }
        Tel t = new Tel(); t.sb = sb; t.slot = t.last = p.getInventory().getHeldItemSlot(); t.act = Bukkit.getCurrentTick(); t.st.push(new Plocha()); Objective old = sb.getObjective("tel"); if (old != null) old.unregister(); t.o = sb.registerNewObjective("tel", Criteria.DUMMY, Component.empty()); t.o.numberFormat(NumberFormat.blank()); for (int i = 1; i < 16; i++) t.o.getScore(key(i)).setScore(16 - i);
        open.put(u, t); Zvuk.phone(p, "otevrit"); slide(p, t, new int[]{12, 7, 3, 1, 0}, () -> { }); t.o.setDisplaySlot(DisplaySlot.SIDEBAR); dress(p); U.bar(p, "&fKolečko &7= výběr  &8•  &fpravý klik &7= OK  &8•  &flevý &7= zpět  &8•  &fQ &7= schovat");
    }
    private static String key(int i) { return "§" + Integer.toHexString(i) + "§r"; }
    private void slide(Player p, Tel t, int[] off, Runnable end) {
        t.anim = true; Component[] full = page(p, t); for (int i = 0; i < off.length; i++) { int k = off[i]; boolean z = i == off.length - 1; Runnable r = () -> { if (!p.isOnline()) return; Component[] c = new Component[16]; for (int y = 0; y < 16; y++) c[y] = y < k ? Karty.move(W) : full[y - k]; paint(t, c); if (z) { t.anim = false; end.run(); } }; if (i == 0) r.run(); else Bukkit.getScheduler().runTaskLater(pl, r, i); }
    }
    private static void paint(Tel t, Component[] c) { try { for (int i = 0; i < 16; i++) if (!c[i].equals(t.shown[i])) { t.shown[i] = c[i]; if (i == 0) t.o.displayName(c[0]); else t.o.getScore(key(i)).customName(c[i]); } } catch (IllegalStateException gone) { t.anim = false; } }
    private Component[] page(Player p, Tel t) {
        Okno w = t.st.peek(); int n = Math.max(1, w.size(p)); w.sel = Math.max(0, Math.min(w.sel, n - 1)); Plat c = new Plat(w.bg(p), kryt(p)); SimpleDateFormat f = new SimpleDateFormat("H:mm"); f.setTimeZone(TimeZone.getTimeZone("Europe/Prague")); c.text(0, 8, "&f" + f.format(new Date())); c.img(0, 57, "stav"); c.img(0, 75, Baterka.icon(p)); w.draw(p, c); Component[] o = new Component[16]; for (int i = 0; i < 16; i++) o[i] = c.row(i); return o;
    }
    private void show(Player p) { Tel t = open.get(p.getUniqueId()); if (t != null && !t.anim) paint(t, page(p, t)); }
    private void go(Player p, Okno w) { Tel t = open.get(p.getUniqueId()); if (t == null) return; t.st.push(w); show(p); }
    private void back(Player p) { Tel t = open.get(p.getUniqueId()); if (t == null) return; if (t.st.size() == 1) { hide(p, true); return; } t.st.pop(); Zvuk.phone(p, "zpet"); show(p); }
    void hide(Player p, boolean snd) {
        Tel t = open.remove(p.getUniqueId()); if (t == null) return; if (snd) Zvuk.phone(p, "zavrit"); Runnable end = () -> { try { t.o.unregister(); } catch (IllegalStateException ignored) { } Objective b = t.sb.getObjective("ssl"); if (b != null) b.setDisplaySlot(DisplaySlot.SIDEBAR); };
        if (snd && p.isOnline()) slide(p, t, new int[]{2, 6, 11}, end); else end.run();
    }
    private void tick() {
        for (UUID u : List.copyOf(open.keySet())) { Player p = Bukkit.getPlayer(u); if (p == null) { open.remove(u); continue; } Tel t = open.get(u); if (!usable(p.getWorld()) || p.isDead() || p.getScoreboard() != t.sb || !isPhone(p.getInventory().getItemInMainHand())) hide(p, false); else if (Bukkit.getCurrentTick() % 20 < 10) show(p); }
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
        U.bar(p, "&f" + (k.selfie ? "🤳 " : "📷 ") + "&e" + (k.selfie ? "Selfie" : ZOOM[k.zoom]) + "  &8•  &b" + tr(p, FILTR[k.filter]) + "  &8•  &fpravý &7= " + tr(p, "vyfotit") + "  &fkolečko &7= zoom  &fF &7= selfie  &fShift &7= filtr  &flevý &7= zpět");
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
        if (t != null) { d = turn(new int[]{t.slot, t.last}, t.held, e.getNewSlot()); t.last = e.getNewSlot(); t.held = System.currentTimeMillis(); if (d == 0) return; Okno w = t.st.peek(); int n = w.size(p); if (n < 2) return; w.sel = Math.floorMod(w.sel + d, n); Zvuk.phone(p, "hra.vyber"); show(p); }
        else { d = turn(new int[]{k.slot, k.last}, k.held, e.getNewSlot()); k.last = e.getNewSlot(); k.held = System.currentTimeMillis(); if (d == 0 || k.selfie) return; int z = Math.max(0, Math.min(Z.length - (has(p, "modul_cocka") ? 1 : 2), k.zoom - Integer.signum(d))); if (z != k.zoom) { k.zoom = z; fov(p, z); Zvuk.phone(p, "hra.vyber"); finder(p); } }
    }
    private boolean fresh(Player p) { int now = Bukkit.getCurrentTick(); Tel t = open.get(p.getUniqueId()); if (t != null) { if (now - t.act < 3) return false; t.act = now; return true; } Kam k = cam.get(p.getUniqueId()); if (k == null || now - k.act < 3) return false; k.act = now; return true; }
    private void ok(Player p) { if (!fresh(p)) return; Tel t = open.get(p.getUniqueId()); if (t != null) { if (t.anim) return; Zvuk.phone(p, "klik"); t.st.peek().ok(p); } else snap(p, cam.get(p.getUniqueId())); }
    private void no(Player p) { if (!fresh(p)) return; if (open.containsKey(p.getUniqueId())) back(p); else { camOff(p); open(p); } }
    /** vrací true, když klik patřil mobilu */
    boolean click(Player p, Action a) { if (!active(p)) return false; if (a.isRightClick()) ok(p); else if (a.isLeftClick()) no(p); return true; }
    @EventHandler(priority = EventPriority.LOWEST) public void use(PlayerInteractEvent e) {
        Player p = e.getPlayer(); if (e.getAction() == Action.PHYSICAL) return; if (active(p)) { e.setCancelled(true); npc.put(p.getUniqueId(), Bukkit.getCurrentTick()); if (e.getHand() == EquipmentSlot.HAND) click(p, e.getAction()); }   // tentýž klik nesmí mobil zase otevřít
    }
    @EventHandler(priority = EventPriority.LOWEST) public void ent(PlayerInteractEntityEvent e) { Player p = e.getPlayer(); if (active(p)) { e.setCancelled(true); if (e.getHand() == EquipmentSlot.HAND) ok(p); } else npc.put(p.getUniqueId(), Bukkit.getCurrentTick()); }
    @EventHandler(priority = EventPriority.LOWEST) public void ent2(PlayerInteractAtEntityEvent e) { ent(e); }
    /** klik na postavu nesmí zároveň vytáhnout mobil */
    boolean busy(Player p) { return Bukkit.getCurrentTick() - npc.getOrDefault(p.getUniqueId(), -99) < 3; }
    @EventHandler(priority = EventPriority.LOWEST) public void hit(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) { if (active(e.getPlayer())) { e.setCancelled(true); no(e.getPlayer()); } }
    @EventHandler(priority = EventPriority.LOWEST) public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer(); Tel t = open.get(p.getUniqueId()); Kam k = cam.get(p.getUniqueId()); if (t == null && k == null) return; e.setCancelled(true); if (!fresh(p)) return;
        if (k != null) { k.selfie = !k.selfie; if (k.selfie) { k.zoom = 0; fov(p, 0); k.tyc = new Tyc(pl, p); grip(p, true); } else stick(p, k); Zvuk.phone(p, "klik"); finder(p); } else if (t.st.size() == 1) hide(p, true); else { while (t.st.size() > 1) t.st.pop(); Zvuk.phone(p, "zpet"); show(p); }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void drop(PlayerDropItemEvent e) { Player p = e.getPlayer(); if (!active(p)) return; e.setCancelled(true); camOff(p); hide(p, true); }
    @EventHandler public void sneak(PlayerToggleSneakEvent e) { Kam k = cam.get(e.getPlayer().getUniqueId()); if (k == null || !e.isSneaking()) return; k.filter = (k.filter + 1) % (FILTR.length - (has(e.getPlayer(), "modul_cocka") ? 0 : 1)); Zvuk.phone(e.getPlayer(), "hra.vyber"); finder(e.getPlayer()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && active(p)) { camOff(p); hide(p, false); } }
    @EventHandler public void inv(InventoryOpenEvent e) { if (e.getPlayer() instanceof Player p) { camOff(p); hide(p, false); } }
    @EventHandler public void world(PlayerChangedWorldEvent e) { camOff(e.getPlayer()); hide(e.getPlayer(), false); }
    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { camOff(e.getPlayer()); hide(e.getPlayer(), false); npc.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void join(PlayerJoinEvent e) { fov(e.getPlayer(), 0); }
}
