package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.*;

/** SquareGram: hráči vystavují fotky z mobilu, dávají srdíčka a píšou komentáře. Data: fotky/_gram a gram.yml. */
public final class Gram {
    static Gram I; private static final int MINE = 20, ALL = 300, COM = 20; private static final NamespacedKey SEEN = U.key("gram_videno");
    private static final class Post { String id, name, text; UUID who; long time; final Set<String> likes = new LinkedHashSet<>(); final List<String> com = new ArrayList<>(); }
    private final SquareStar pl; private final File dir, file; private final LinkedList<Post> posts = new LinkedList<>(); private final Map<UUID, Long> last = new HashMap<>(); private boolean dirty;   // nejnovější první
    Gram(SquareStar pl) {
        I = this; this.pl = pl; dir = new File(pl.getDataFolder(), "fotky/_gram"); dir.mkdirs(); file = new File(pl.getDataFolder(), "gram.yml"); var y = YamlConfiguration.loadConfiguration(file);
        for (String k : y.getKeys(false)) try { Post q = new Post(); q.id = k; q.name = y.getString(k + ".autor", "?"); q.who = UUID.fromString(y.getString(k + ".kdo", "")); q.text = y.getString(k + ".text", ""); q.time = y.getLong(k + ".cas"); q.likes.addAll(y.getStringList(k + ".srdicka")); q.com.addAll(y.getStringList(k + ".komentare")); if (img(q).isFile()) posts.add(q); } catch (RuntimeException e) { pl.getLogger().warning("gram.yml " + k + ": " + e); }
        posts.sort(Comparator.comparingLong((Post q) -> q.time).reversed()); Bukkit.getScheduler().runTaskTimer(pl, this::save, 600, 600);
    }
    public void save() { if (!dirty) return; dirty = false; var y = new YamlConfiguration(); for (Post q : posts) { y.set(q.id + ".autor", q.name); y.set(q.id + ".kdo", q.who.toString()); y.set(q.id + ".text", q.text); y.set(q.id + ".cas", q.time); y.set(q.id + ".srdicka", new ArrayList<>(q.likes)); y.set(q.id + ".komentare", q.com); } try { y.save(file); } catch (Exception e) { dirty = true; pl.getLogger().warning("gram.yml: " + e.getMessage()); } }
    private File img(Post q) { return new File(dir, q.id + ".png"); }
    static String clean(String s, int max) { String t = s == null ? "" : s.replaceAll("[&§<>\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip(); return t.length() > max ? t.substring(0, max) : t; }
    private boolean silent(Player p) { if (pl.mod == null || !pl.mod.muted(p.getUniqueId())) return false; U.msg(p, "&cMáš zakázané psaní."); return true; }
    private boolean wait(Player p, long ms) { long n = System.currentTimeMillis(); if (n - last.getOrDefault(p.getUniqueId(), 0L) < ms) { U.msg(p, "&7Chvilku počkej a zkus to znovu."); return true; } last.put(p.getUniqueId(), n); return false; }
    int fresh(Player p) { long s = p.getPersistentDataContainer().getOrDefault(SEEN, PersistentDataType.LONG, 0L); int n = 0; for (Post q : posts) { if (q.time <= s) break; if (!q.who.equals(p.getUniqueId())) n++; } return n; }
    private static String ago(long t) { long m = (System.currentTimeMillis() - t) / 60000; return m < 1 ? "právě teď" : m < 60 ? "před " + m + " min" : m < 1440 ? "před " + m / 60 + " h" : "před " + m / 1440 + " d"; }
    private static Component line(String head, Component t) { return Component.object(ObjectContents.playerHead().name(head).hat(true).build()).append(Component.text(" ")).append(t); }

    void open(Player p) { feed(p, null, 0); p.getPersistentDataContainer().set(SEEN, PersistentDataType.LONG, System.currentTimeMillis()); }
    /** who = jen fotky jednoho hráče */
    private void feed(Player p, UUID who, int at) {
        Mobil m = pl.survival.mobil; List<Post> l = who == null ? posts : posts.stream().filter(q -> q.who.equals(who)).toList(); Mobil.B add = new Mobil.B("&a&l➕ Přidat fotku", 110, (q, t) -> m.gallery(q, 0)), back = new Mobil.B("&f◀ Mobil", 110, (q, t) -> m.open(q));
        if (l.isEmpty()) { m.window(p, "&d&l📸 SquareGram", List.of(U.c("&7Zatím tu není žádná fotka."), U.c("&7Vyfoť něco a vystav to &fprvní&7!")), 260, false, 2, List.of(add, who == null ? back : new Mobil.B("&f◀ Všechny", 110, (q, t) -> feed(q, null, 0)))); return; }
        int i = Math.floorMod(at, l.size()); Post q0 = l.get(i); var im = Mobil.read(img(q0)); if (im == null) { posts.remove(q0); dirty = true; feed(p, who, at); return; } String me = p.getUniqueId().toString(); boolean mine = q0.who.equals(p.getUniqueId()), on = q0.likes.contains(me), admin = pl.ranks.of(p).admin || p.isOp();
        List<Component> b = new ArrayList<>(); b.add(line(q0.name, U.c("&f&l" + q0.name + "  &8" + ago(q0.time)))); b.add(Mobil.picture(im)); b.add(U.c((on ? "&c❤ " : "&f♡ ") + "&f" + q0.likes.size() + "   &b💬 &f" + q0.com.size() + (q0.text.isEmpty() ? "" : "\n&f" + q0.text))); for (String s : q0.com.subList(Math.max(0, q0.com.size() - 4), q0.com.size())) { String[] a = s.split("\\|", 2); if (a.length == 2) b.add(line(a[0], U.c("&7" + a[0] + ": &f" + a[1]))); }
        List<Mobil.B> k = new ArrayList<>(); k.add(new Mobil.B(on ? "&c❤ Líbí se ti" : "&d♡ Líbí se mi", 110, (q, t) -> { like(q, q0); feed(q, who, l.indexOf(q0)); })); k.add(new Mobil.B("&b💬 Komentovat", 110, (q, t) -> { comment(q, q0, t); feed(q, who, l.indexOf(q0)); }));
        k.add(new Mobil.B("&f◀ Novější", 110, (q, t) -> feed(q, who, i - 1))); k.add(new Mobil.B("&fStarší ▶", 110, (q, t) -> feed(q, who, i + 1))); k.add(who == null ? new Mobil.B("&e👤 " + q0.name, 110, (q, t) -> feed(q, q0.who, 0)) : new Mobil.B("&f◀ Všechny", 110, (q, t) -> feed(q, null, 0))); k.add(add);
        k.add(mine || admin ? new Mobil.B("&c🗑 Smazat", 110, (q, t) -> { if (posts.remove(q0)) { img(q0).delete(); dirty = true; Zvuk.phone(q, "smazat"); if (!mine) pl.getLogger().info("SquareGram: " + q.getName() + " smazal fotku hráče " + q0.name); } feed(q, who, i); }) : new Mobil.B("&7⚑ Nahlásit", 110, (q, t) -> { if (wait(q, 10000)) return; pl.getLogger().warning("SquareGram: " + q.getName() + " nahlásil fotku " + q0.id + " (" + q0.name + ")"); for (Player o : Bukkit.getOnlinePlayers()) if (o.hasPermission("squarestar.helper")) U.msg(o, "&c⚑ " + q.getName() + " nahlásil fotku hráče &f" + q0.name); U.msg(q, "&aNahlášeno, díky!"); })); k.add(back);
        m.window(p, "&d&l📸 SquareGram &7" + (i + 1) + "/" + l.size(), b, 230, true, 2, k);
    }
    private void like(Player p, Post q) { String u = p.getUniqueId().toString(); if (q.likes.remove(u)) { dirty = true; return; } q.likes.add(u); dirty = true; Zvuk.phone(p, "srdce"); p.spawnParticle(Particle.HEART, p.getEyeLocation().add(p.getLocation().getDirection().multiply(1.6)), 3, .3, .2, .3, 0); tell(p, q, "&c❤ &f" + p.getName() + " &7dal srdíčko tvojí fotce"); }
    private void comment(Player p, Post q, String t) { String s = clean(t, 80); if (s.isEmpty()) { U.msg(p, "&7Nejdřív napiš komentář do políčka."); return; } if (silent(p) || wait(p, 4000)) return; q.com.add(p.getName() + "|" + s); while (q.com.size() > COM) q.com.remove(0); dirty = true; Zvuk.phone(p, "odeslat"); pl.getLogger().info("SquareGram komentář: " + p.getName() + " → " + q.name + ": " + s); tell(p, q, "&b💬 &f" + p.getName() + "&7: " + s); }
    private void tell(Player p, Post q, String s) { Player o = Bukkit.getPlayer(q.who); if (o == null || o == p || !Telefon.usable(o.getWorld())) return; U.msg(o, s); Zvuk.phone(o, "zprava"); }
    /** vystavit fotku z galerie (jen vlastní) */
    void post(Player p, File f) {
        if (silent(p)) return; long n = posts.stream().filter(q -> q.who.equals(p.getUniqueId())).count(); if (n >= MINE) { U.msg(p, "&7Můžeš mít vystavených &f" + MINE + " &7fotek. Nejdřív nějakou smaž."); return; }
        Mobil.ask(pl, p, "&d📸 Vystavit na SquareGram", "Popisek (nemusí být)", 80, s -> { if (wait(p, 30000)) return; Post q = new Post(); q.id = "f" + Long.toString(System.currentTimeMillis(), 36) + new Random().nextInt(100); q.name = p.getName(); q.who = p.getUniqueId(); q.time = System.currentTimeMillis(); q.text = clean(s, 80);
            try { java.nio.file.Files.copy(f.toPath(), img(q).toPath()); } catch (java.io.IOException e) { U.msg(p, "&cFotku se nepodařilo vystavit."); return; } posts.addFirst(q); while (posts.size() > ALL) img(posts.removeLast()).delete(); dirty = true; Zvuk.phone(p, "hotovo"); pl.getLogger().info("SquareGram: " + p.getName() + " vystavil fotku " + q.id + ": " + q.text);
            for (Player o : Bukkit.getOnlinePlayers()) if (o != p && pl.friends.are(p, o) && Telefon.usable(o.getWorld())) { U.bar(o, "&d📸 " + p.getName() + " &7vystavil novou fotku"); Zvuk.phone(o, "fotka"); } feed(p, null, 0); });
    }
}
