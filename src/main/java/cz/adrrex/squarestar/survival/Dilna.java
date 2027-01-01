package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import cz.adrrex.squarestar.cekarna.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.*;

/**
 * Herní dílna v mobilu: hráč si od prázdné obrazovky postaví vlastní hru, vyzkouší ji a zveřejní. Zveřejnit jde jen hra, kterou autor sám dohrál.
 * Hry se dají přidat na plochu mobilu jako aplikace. Data: hry.yml.
 */
public final class Dilna {
    static Dilna I; private static final int MAX = 6, ICONS = 8; private static final NamespacedKey DESK = U.key("mobil_hry");
    private final SquareStar pl; private final File file; private final Map<String, Hra> all = new LinkedHashMap<>(); private boolean dirty;
    Dilna(SquareStar pl) {
        I = this; this.pl = pl; file = new File(pl.getDataFolder(), "hry.yml"); var y = YamlConfiguration.loadConfiguration(file);
        for (String k : y.getKeys(false)) try { Hra h = new Hra(); h.id = k; h.name = y.getString(k + ".jmeno", "Hra"); h.author = y.getString(k + ".autor", "?"); h.who = UUID.fromString(y.getString(k + ".kdo", "")); h.type = Math.floorMod(y.getInt(k + ".pohyb"), Hra.POHYB.length); h.speed = Math.max(1, Math.min(5, y.getInt(k + ".rychlost", 3))); h.color = y.getInt(k + ".barva") & 3; h.goal = Math.max(3, Math.min(60, y.getInt(k + ".cil", 15))); h.wrap = y.getBoolean(k + ".okraje"); h.ok = y.getBoolean(k + ".dohrana"); h.open = y.getBoolean(k + ".verejna"); h.plays = y.getInt(k + ".hrano"); h.best = y.getInt(k + ".rekord"); h.bestName = y.getString(k + ".rekordman", ""); h.likes.addAll(y.getStringList(k + ".srdicka")); h.text(y.getString(k + ".svet", "0|0")); all.put(k, h); } catch (RuntimeException e) { pl.getLogger().warning("hry.yml " + k + ": " + e); }
        Bukkit.getScheduler().runTaskTimer(pl, this::save, 600, 600);
    }
    public void save() {
        if (!dirty) return; dirty = false; var y = new YamlConfiguration(); for (Hra h : all.values()) { String k = h.id; y.set(k + ".jmeno", h.name); y.set(k + ".autor", h.author); y.set(k + ".kdo", h.who.toString()); y.set(k + ".pohyb", h.type); y.set(k + ".rychlost", h.speed); y.set(k + ".barva", h.color); y.set(k + ".cil", h.goal); y.set(k + ".okraje", h.wrap); y.set(k + ".dohrana", h.ok); y.set(k + ".verejna", h.open); y.set(k + ".hrano", h.plays); y.set(k + ".rekord", h.best); y.set(k + ".rekordman", h.bestName); y.set(k + ".srdicka", new ArrayList<>(h.likes)); y.set(k + ".svet", h.text()); }
        try { y.save(file); } catch (Exception e) { dirty = true; pl.getLogger().warning("hry.yml: " + e.getMessage()); }
    }
    private static Hra copy(Hra a) { Hra h = new Hra(); h.id = a.id; h.name = a.name; h.author = a.author; h.who = a.who; h.type = a.type; h.speed = a.speed; h.color = a.color; h.goal = a.goal; h.wrap = a.wrap; h.text(a.text()); return h; }

    // ---------------- plocha mobilu ----------------
    private List<String> desk(Player p) { String s = p.getPersistentDataContainer().getOrDefault(DESK, PersistentDataType.STRING, ""); List<String> l = new ArrayList<>(); for (String k : s.split(",")) if (all.containsKey(k) && (all.get(k).open || all.get(k).who.equals(p.getUniqueId()))) l.add(k); return l; }
    private void pin(Player p, String id, boolean on) { List<String> l = desk(p); l.remove(id); if (on) { if (l.size() >= ICONS) l.remove(0); l.add(id); } p.getPersistentDataContainer().set(DESK, PersistentDataType.STRING, String.join(",", l)); }
    /** hry, které má hráč na ploše jako aplikace */
    List<Hra> icons(Player p) { return desk(p).stream().map(all::get).toList(); }
    void launch(Player p, Hra h) { play(p, h, null); }

    // ---------------- nabídka ----------------
    private static Telefon.Pol pol(String a, String b, java.util.function.Consumer<Player> r) { return new Telefon.Pol(a, b, r); }
    void app(Player p) {
        Telefon.I.list(p, "&f&lHerní dílna", q -> List.of(pol("Nová hra", "Od nuly", this::create), pol("Moje hry", mine(q).size() + "/" + MAX, r -> Telefon.I.list(r, "&f&lMoje hry", x -> mine(x).stream().map(h -> pol(h.name, h.open ? "&aVeřejná" : h.ok ? "Dohraná" : "Rozdělaná", z -> edit(z, h))).toList())),
                pol("Hry hráčů", all.values().stream().filter(h -> h.open).count() + " her", r -> Telefon.I.list(r, "&f&lHry hráčů", x -> pub().stream().map(h -> pol(h.name, "&d♥" + h.likes.size() + " &7" + h.author, z -> page(z, h))).toList())), pol("Návod", null, this::help)));
    }
    private List<Hra> mine(Player p) { return all.values().stream().filter(h -> h.who.equals(p.getUniqueId())).toList(); }
    private List<Hra> pub() { return all.values().stream().filter(h -> h.open).sorted(Comparator.comparingInt((Hra h) -> h.likes.size() * 5 + h.plays).reversed()).toList(); }
    private void help(Player p) { Telefon.I.hide(p, false); for (String l : new String[]{"&d&l🎮 Herní dílna", "&f1. &7Nová hra = prázdná obrazovka a tvůj název", "&f2. &7Vyber &fpohyb&7: had, běží sama, chodí, skáče nebo letí", "&f3. &7Kresli: &fWASD &7pohyb, &fmezerník &7položit, &fkolečko &7další díl, &fShift &7uložit", "&f4. &7Vyzkoušej a &fdohraj ji&7. Pak ji můžeš zveřejnit všem", "&7Hra se objeví jako aplikace na ploše mobilu."}) U.msg(p, l); }
    private static String clean(String s) { return s == null ? "" : s.replaceAll("[&§<>\\p{Cntrl}]", "").replaceAll("\\s+", " ").strip(); }
    private void name(Player p, String old, java.util.function.Consumer<String> then) { Telefon.I.hide(p, false); Mobil.ask(pl, p, "&d🎮 Název hry", "Název", 18, s -> { String n = clean(s); if (n.length() < 2) { U.msg(p, "&cNázev musí mít aspoň 2 znaky."); return; } then.accept(n); }); }
    private void create(Player p) {
        if (mine(p).size() >= MAX) { U.bar(p, "&cMůžeš mít " + MAX + " her. Nejdřív nějakou smaž."); Zvuk.phone(p, "chyba"); return; }
        name(p, "", n -> { if (mine(p).size() >= MAX) return; Hra h = new Hra(); h.id = "h" + Long.toString(System.currentTimeMillis(), 36) + Integer.toString(new Random().nextInt(36), 36); h.name = n; h.author = p.getName(); h.who = p.getUniqueId(); all.put(h.id, h); pin(p, h.id, true); dirty = true; back(p, h); });
    }
    /** znovu vytáhne mobil a otevře úpravu hry */
    private void back(Player p, Hra h) { Bukkit.getScheduler().runTaskLater(pl, () -> { if (!p.isOnline() || !all.containsKey(h.id)) return; Telefon.I.open(p); Bukkit.getScheduler().runTaskLater(pl, () -> { if (!Telefon.I.active(p)) return; if (h.who.equals(p.getUniqueId())) edit(p, h); else page(p, h); }, 7); }, 4); }
    /** po změně se musí hra znovu dohrát, než půjde ven */
    private void touch(Hra h) { h.ok = false; h.open = false; h.best = 0; h.bestName = ""; dirty = true; }
    private void edit(Player p, Hra h) {
        Telefon t = Telefon.I; t.list(p, "&f&l" + h.name, q -> { List<Telefon.Pol> l = new ArrayList<>(); if (!all.containsKey(h.id)) return l; boolean had = h.type == Hra.HAD;
            l.add(pol("Kreslit svět", h.open ? "Stáhne se zpět" : null, r -> draw(r, h))); l.add(pol("Vyzkoušet", h.ok ? "&aDohraná" : "Dohraj ji", r -> play(r, h, h))); l.add(pol("Pohyb", Hra.POHYB[h.type], r -> { h.type = (h.type + 1) % Hra.POHYB.length; touch(h); t.redraw(r); }));
            l.add(pol("Rychlost", "▮".repeat(h.speed) + "▯".repeat(5 - h.speed), r -> { h.speed = h.speed % 5 + 1; touch(h); t.redraw(r); })); l.add(pol("Barva", Hra.BARVY[h.color], r -> { h.color = (h.color + 1) & 3; dirty = true; t.redraw(r); }));
            if (had) { l.add(pol("Cíl", h.goal + " jablek", r -> { h.goal = h.goal >= 50 ? 5 : h.goal + 5; touch(h); t.redraw(r); })); l.add(new Telefon.Pol("Bez okrajů", null, h.wrap, r -> { h.wrap = !h.wrap; touch(h); t.redraw(r); })); } else l.add(pol("Délka", h.len() + " políček", r -> { h.len(h.len() >= 200 ? 30 : h.len() >= 100 ? h.len() + 20 : h.len() + 10); touch(h); t.redraw(r); }));
            l.add(pol(h.open ? "Stáhnout" : "Zveřejnit", h.open ? "&aVidí ji všichni" : h.ok ? "Pro všechny" : "Nejdřív dohraj", r -> publish(r, h))); l.add(pol("Přejmenovat", null, r -> name(r, h.name, n -> { h.name = n; h.open = false; dirty = true; back(r, h); }))); l.add(new Telefon.Pol("Na ploše", null, desk(q).contains(h.id), r -> { pin(r, h.id, !desk(r).contains(h.id)); t.redraw(r); })); l.add(pol("Smazat", null, r -> t.list(r, "&cSmazat hru?", x -> List.of(pol("Ne", null, z -> t.up(z)), pol("Ano, smazat", null, z -> { all.remove(h.id); dirty = true; Zvuk.phone(z, "smazat"); t.home(z); }))))); return l; });
    }
    private void publish(Player p, Hra h) {
        if (h.open) { h.open = false; dirty = true; Telefon.I.redraw(p); return; } if (!h.ok) { U.bar(p, "&7Nejdřív svoji hru sám &fdohraj do konce"); Zvuk.phone(p, "chyba"); return; } if (pl.mod != null && pl.mod.muted(p.getUniqueId())) { U.bar(p, "&cMáš zakázané psaní, hru teď zveřejnit nejde"); return; }
        h.open = true; dirty = true; Telefon.I.redraw(p); Zvuk.phone(p, "hotovo"); pl.getLogger().info("Herní dílna: " + p.getName() + " zveřejnil hru \"" + h.name + "\""); for (Player o : Bukkit.getOnlinePlayers()) if (Telefon.usable(o.getWorld())) U.msg(o, "&d🎮 " + p.getName() + " &7vydal novou hru &f" + h.name + "&7! Zahraj si ji: 📱 → Herní dílna");
    }
    private void page(Player p, Hra h) {
        Telefon t = Telefon.I; t.list(p, "&f&l" + h.name, q -> { List<Telefon.Pol> l = new ArrayList<>(); if (!h.open || !all.containsKey(h.id)) return l; String u = q.getUniqueId().toString(); l.add(pol("Hrát", Hra.POHYB[h.type], r -> play(r, h, null))); l.add(pol(h.likes.contains(u) ? "&d♥ Líbí se mi" : "♡ Líbí se mi", h.likes.size() + " lidem", r -> { if (h.who.equals(r.getUniqueId())) { U.bar(r, "&7Svoji hru si olajkovat nemůžeš 😄"); return; } if (!h.likes.remove(u)) h.likes.add(u); dirty = true; t.redraw(r); })); l.add(pol("Rekord", h.best == 0 ? "Zatím žádný" : h.best + " &7" + h.bestName, r -> { })); l.add(pol("Autor", h.author, r -> { })); l.add(pol("Hráno", h.plays + "×", r -> { })); l.add(new Telefon.Pol("Na ploše", null, desk(q).contains(h.id), r -> { pin(r, h.id, !desk(r).contains(h.id)); t.redraw(r); }));
            if (pl.ranks.of(q).admin || q.isOp()) l.add(pol("&cSkrýt (tým)", "Stáhne hru", r -> { h.open = false; h.ok = false; dirty = true; pl.getLogger().info("Herní dílna: " + r.getName() + " skryl hru \"" + h.name + "\" (" + h.author + ")"); t.home(r); })); else l.add(pol("Nahlásit", "Týmu serveru", r -> { pl.getLogger().warning("Herní dílna: " + r.getName() + " nahlásil hru \"" + h.name + "\" (" + h.author + ")"); for (Player o : Bukkit.getOnlinePlayers()) if (o.hasPermission("squarestar.helper")) U.msg(o, "&c⚑ " + r.getName() + " nahlásil hru &f" + h.name + " &c(" + h.author + ")"); U.bar(r, "&aNahlášeno, díky!"); })); return l; });
    }

    // ---------------- hraní a kreslení ----------------
    private void draw(Player p, Hra h) { if (!pl.survival.mobil.ready(p)) return; String before = h.text(); pl.survival.mobil.launch(p, new Arkada(pl, p, p.getLocation(), .42, h, true, (s, w) -> { if (!before.equals(h.text())) touch(h); back(p, h); })); }
    /** own = autor zkouší svoji hru (dohraní ji odemkne pro zveřejnění) */
    private void play(Player p, Hra h, Hra own) {
        if (!pl.survival.mobil.ready(p)) return; if (own == null) { h.plays++; dirty = true; } String v = h.text() + h.type + h.speed + h.goal + h.wrap;
        pl.survival.mobil.launch(p, new Arkada(pl, p, p.getLocation(), .42, copy(h), false, (s, w) -> {
            if (s < 0) { if (own != null) back(p, h); return; } if (!v.equals(h.text() + h.type + h.speed + h.goal + h.wrap)) return; if (own != null) { if (w && !h.ok) { h.ok = true; dirty = true; U.msg(p, "&a✔ Dohrál jsi svoji hru! &7Teď ji můžeš v mobilu &fzveřejnit&7."); } return; }
            if (h.open && s > h.best) { h.best = s; h.bestName = p.getName(); dirty = true; U.msg(p, "&6★ Nový rekord ve hře &f" + h.name + "&6: " + s); }
        }));
    }
}
