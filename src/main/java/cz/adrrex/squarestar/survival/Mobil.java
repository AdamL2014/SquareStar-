package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import cz.adrrex.squarestar.cekarna.Arkada;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;
import org.bukkit.persistence.PersistentDataType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** Mobil v survivalu: zprávy, foťák a selfie, galerie, emoty, hry, svítilna a informace. */
public final class Mobil implements Listener {
    private static final int KEEP = 30; private static final Key FONT = Key.key("squarestar", "hud");
    private record Msg(UUID from, String text, long time) { }
    private static final Map<String, Deque<Msg>> CHAT = new HashMap<>(); private static final Map<UUID, Map<UUID, Integer>> UNREAD = new HashMap<>();
    private final SquareStar pl; private final File dir; private final YamlConfiguration maps; private final File mapFile;
    private final Map<UUID, Arkada> games = new HashMap<>(); private final Map<UUID, Block> lamp = new HashMap<>(); private final Set<UUID> lampOn = new HashSet<>(), busy = new HashSet<>(); private final Map<UUID, Long> sent = new HashMap<>();
    private final NamespacedKey gift = U.key("sv_mobil");

    public Mobil(SquareStar pl) {
        this.pl = pl; dir = new File(pl.getDataFolder(), "fotky"); dir.mkdirs(); mapFile = new File(dir, "mapy.yml"); maps = YamlConfiguration.loadConfiguration(mapFile); Bukkit.getPluginManager().registerEvents(this, pl);
        for (String id : maps.getKeys(false)) try { MapView v = Bukkit.getMap(Integer.parseInt(id)); BufferedImage m = read(new File(dir, maps.getString(id, "-"))); if (v != null && m != null) paint(v, m); } catch (RuntimeException ignored) { }
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Map.Entry<UUID, Arkada> e : List.copyOf(games.entrySet())) { e.getValue().tick(); if (e.getValue().closed()) games.remove(e.getKey()); } }, 1, 1);
        Bukkit.getScheduler().runTaskTimer(pl, this::shine, 20, 3); Bukkit.getScheduler().runTaskTimer(pl, this::gifts, 100, 60);
    }
    public void shutdown() { for (Arkada a : List.copyOf(games.values())) a.close(); games.clear(); }
    private void gifts() { for (Player p : Bukkit.getOnlinePlayers()) { if (!SvSurvival.is(p.getWorld()) || p.getGameMode() != GameMode.SURVIVAL || pl.survival.life.isPicking(p) || p.getPersistentDataContainer().has(gift) || Ranks.bedrock(p)) continue;
        p.getPersistentDataContainer().set(gift, PersistentDataType.BYTE, (byte) 1); p.getInventory().addItem(SvItems.item("mobil", 1)).values().forEach(i -> p.getWorld().dropItem(p.getLocation(), i)); U.msg(p, "&b&l📱 Dostal jsi mobil! &7Vezmi ho do ruky a klikni pravým: zprávy, foťák, hry a další."); } }

    // ---------------- otevření ----------------
    @EventHandler(priority = EventPriority.HIGH) public void use(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() == null || !SvItems.is(e.getItem(), "mobil")) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && e.getClickedBlock().getType() != Material.JUKEBOX && !e.getPlayer().isSneaking()) return;
        e.setCancelled(true); if (e.getHand() == org.bukkit.inventory.EquipmentSlot.HAND) unlock(e.getPlayer());
    }
    public void command(Player p, String[] a) {
        if (!SvSurvival.is(p.getWorld())) { U.msg(p, "&7Mobil funguje v survivalu."); return; }
        boolean has = p.getGameMode() == GameMode.CREATIVE; for (ItemStack i : p.getInventory().getContents()) if (SvItems.is(i, "mobil")) has = true;
        if (!has) { U.msg(p, "&7Nemáš u sebe mobil. Vyrobíš ho ze železných kousků, skla, redstonu a ametystu."); return; }
        if (a.length > 0 && a[0].equals("foto")) gallery(p, 0); else unlock(p);
    }
    private void unlock(Player p) { if (!Ranks.bedrock(p) && SvSurvival.is(p.getWorld()) && !games.containsKey(p.getUniqueId())) Zvuk.phone(p, "otevrit"); open(p); }
    private void open(Player p) {
        if (Ranks.bedrock(p)) { pl.emotes.openMenu(p); return; }      // okna s aplikacemi Bedrock neumí
        if (!SvSurvival.is(p.getWorld()) || games.containsKey(p.getUniqueId())) return;
        int un = UNREAD.getOrDefault(p.getUniqueId(), Map.of()).values().stream().mapToInt(i -> i).sum(), ph = photos(p.getUniqueId()).size(); long t = p.getWorld().getTime();
        Karty.phone(pl, p, "&b&l📱 Mobil", "&7" + clock(t) + "   &8|   &fSquareStar 5G   &8|   &a" + Bukkit.getOnlinePlayers().size() + " online", List.of(
                new Karty.Card("a_zpravy", "Zprávy", un > 0 ? "&c&l" + un : null, "&7Piš si s ostatními hráči", () -> contacts(p)),
                new Karty.Card("a_fotak", "Foťák", null, "&7Vyfotí, co právě vidíš", () -> shoot(p, false)),
                new Karty.Card("a_selfie", "Selfie", null, "&7Vyfotí tebe a kamarády zepředu", () -> shoot(p, true)),
                new Karty.Card("a_galerie", "Galerie", ph > 0 ? "&f" + ph : null, "&7Tvoje fotky a ty, co ti přišly\n&7Pošli je dál, nebo vytiskni na zeď", () -> gallery(p, 0)),
                new Karty.Card("a_emoty", "Emoty", null, "&7Tancuj, mávej, skákej", () -> pl.emotes.openMenu(p)),
                new Karty.Card("a_hry", "Hry", null, "&7Had, Dino běh a Raketka", () -> play(p)),
                new Karty.Card("a_svitilna", "Svítilna", lampOn.contains(p.getUniqueId()) ? "&e●" : null, "&7Svítí tam, kam se díváš\n&7Znovu klikni a zhasne", () -> torch(p)),
                new Karty.Card("a_info", "Informace", null, "&7Čas, počasí a kde právě jsi", () -> info(p))), List.of(), null);
    }
    private static String clock(long t) { long m = (t + 6000) % 24000; return "🕒 " + m / 1000 + ":" + String.format("%02d", m % 1000 * 60 / 1000); }

    // ---------------- okna ----------------
    private record B(String label, int width, BiConsumer<Player, String> click) { }
    /** okno s textem, volitelným políčkem na psaní a tlačítky */
    private void window(Player p, String title, List<Component> body, int width, boolean input, int cols, List<B> buttons) {
        List<DialogBody> b = new ArrayList<>(); for (Component c : body) b.add(DialogBody.plainMessage(c, width)); List<ActionButton> k = new ArrayList<>();
        for (B x : buttons) k.add(ActionButton.create(c(p, x.label), null, x.width, DialogAction.customClick((v, a) -> { String t = input ? v.getText("t") : null; Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline() && SvSurvival.is(p.getWorld())) { Zvuk.phone(p, x.label.contains("◀") ? "zpet" : "klik"); x.click.accept(p, t); } }); }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build())));
        ActionButton exit = ActionButton.create(c(p, "&fZavřít"), null, 100, DialogAction.customClick((v, a) -> Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline()) Zvuk.phone(p, "zavrit"); }), ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build())); List<DialogInput> in = input ? List.of(DialogInput.text("t", c(p, "&7Napiš zprávu")).width(300).maxLength(200).build()) : List.of();
        p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(c(p, title)).canCloseWithEscape(true).body(b).inputs(in).build()).type(DialogType.multiAction(k, exit, cols))));
    }
    /** velký 3D obrázek aplikace nahoře v okně (46 px = 5 řádků) */
    private static Component head(int app) { return Component.text(String.valueOf((char) (0xE160 + app))).color(NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none()).append(Component.text("\n\n\n\n\n").font(Key.key("minecraft", "default"))); }
    private static Component c(Player p, String s) { return I18n.fix(U.c(Lang.t(p, s)), p); }
    private boolean visible(Player o) { return !Basic.vanished.contains(o.getUniqueId()); }
    private List<Player> people(Player p) { List<Player> l = new ArrayList<>(); for (Player o : Bukkit.getOnlinePlayers()) if (o != p && visible(o)) l.add(o); l.sort(Comparator.comparing((Player o) -> -UNREAD.getOrDefault(p.getUniqueId(), Map.of()).getOrDefault(o.getUniqueId(), 0)).thenComparing(o -> !pl.friends.are(p, o)).thenComparing(Player::getName)); return l; }

    // ---------------- zprávy ----------------
    private static String pair(UUID a, UUID b) { return a.compareTo(b) < 0 ? a + "/" + b : b + "/" + a; }
    /** každá soukromá zpráva (i přes /msg) se uloží do historie */
    public static void log(Player f, Player to, String text) {
        Deque<Msg> d = CHAT.computeIfAbsent(pair(f.getUniqueId(), to.getUniqueId()), k -> new ArrayDeque<>()); d.addLast(new Msg(f.getUniqueId(), text, System.currentTimeMillis())); while (d.size() > KEEP) d.pollFirst();
        if (SvSurvival.is(to.getWorld())) { UNREAD.computeIfAbsent(to.getUniqueId(), k -> new HashMap<>()).merge(f.getUniqueId(), 1, Integer::sum); U.bar(to, "&b📱 Nová zpráva: &f" + f.getName()); Zvuk.phone(to, "zprava"); }
        if (SvSurvival.is(f.getWorld())) Zvuk.phone(f, "odeslat");
    }
    private void contacts(Player p) {
        List<Player> l = people(p); if (l.isEmpty()) { window(p, "&b&l💬 Zprávy", List.of(head(0), c(p, "&7Nikdo další teď není online.")), 300, false, 1, List.of(new B("&f◀ Zpět", 150, (q, t) -> open(q)))); return; }
        List<Karty.Card> k = new ArrayList<>(); for (Player o : l.subList(0, Math.min(12, l.size()))) { int n = UNREAD.getOrDefault(p.getUniqueId(), Map.of()).getOrDefault(o.getUniqueId(), 0); k.add(new Karty.Card("a_clovek", o.getName(), n > 0 ? "&c&l" + n : pl.friends.are(p, o) ? "&d♥" : null, "&7Otevřít konverzaci", () -> chat(p, o))); }
        Karty.phone(pl, p, "&b&l💬 Zprávy", l.size() > 12 ? "&7Dalším hráčům napiš přes &e/msg <jméno>" : "&7S kým si chceš psát?", k, List.of(), new Karty.Btn("&f◀ Zpět", () -> open(p)));
    }
    private void chat(Player p, Player o) {
        if (!o.isOnline() || !visible(o)) { U.msg(p, "&cHráč už není online."); return; }
        UNREAD.getOrDefault(p.getUniqueId(), new HashMap<>()).remove(o.getUniqueId()); Deque<Msg> d = CHAT.getOrDefault(pair(p.getUniqueId(), o.getUniqueId()), new ArrayDeque<>());
        TextComponent.Builder b = Component.text(); SimpleDateFormat f = new SimpleDateFormat("H:mm"); f.setTimeZone(TimeZone.getTimeZone("Europe/Prague")); int skip = Math.max(0, d.size() - 9), i = 0;
        if (d.isEmpty()) b.append(c(p, "&8Zatím žádné zprávy. Napiš první!")); for (Msg m : d) { if (i++ < skip) continue; if (i > skip + 1) b.append(Component.newline()); boolean me = m.from.equals(p.getUniqueId()); b.append(Component.text(f.format(new Date(m.time)) + "  ", NamedTextColor.DARK_GRAY)).append(Component.text(me ? Lang.en(p) ? "You: " : "Ty: " : o.getName() + ": ", me ? NamedTextColor.AQUA : NamedTextColor.YELLOW)).append(Component.text(m.text, NamedTextColor.WHITE)); }
        window(p, "&b&l💬 " + o.getName(), d.size() > 3 ? List.of(b.build()) : List.of(head(8), b.build()), 320, true, 2, List.of(new B("&a&lOdeslat", 150, (q, t) -> { if (t != null && !t.isBlank()) say(q, o, t.strip()); chat(q, o); }), new B("&d📷 Poslat fotku", 150, (q, t) -> { List<File> l = photos(q.getUniqueId()); if (l.isEmpty()) { Zvuk.phone(q, "chyba"); U.msg(q, "&7Nemáš žádnou fotku. Nejdřív něco vyfoť!"); } else { send(q, o, l.get(0)); chat(q, o); } }), new B("&f⟳ Obnovit", 150, (q, t) -> chat(q, o)), new B("&f◀ Zpět", 150, (q, t) -> contacts(q))));
    }
    private void say(Player p, Player o, String t) {
        if (pl.mod != null && pl.mod.muted(p.getUniqueId())) { U.msg(p, "&cMáš zakázané psaní."); return; } if (!o.isOnline()) { U.msg(p, "&cHráč už není online."); return; }
        p.performCommand("msg " + o.getName() + " " + t.replace('\n', ' ').replace("&", "＆").replace("§", ""));      // stejná cesta jako /msg, takže platí i stejná pravidla
    }

    // ---------------- foťák ----------------
    private void shoot(Player p, boolean selfie) {
        if (!busy.add(p.getUniqueId())) return; U.title(p, "&f", selfie ? "&b📷 Úsměv! 😄" : "&b📷 Zamiř…");
        for (int i = 0; i < 3; i++) Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) Zvuk.phone(p, "odpocet"); }, i * 12L + 6);
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            if (!p.isOnline() || !SvSurvival.is(p.getWorld())) { busy.remove(p.getUniqueId()); return; }
            Zvuk.at(p.getLocation(), "mobil.spoust", SoundCategory.PLAYERS, 1, 1, 16, Sound.ITEM_SPYGLASS_USE); p.spawnParticle(Particle.FLASH, p.getEyeLocation().add(p.getLocation().getDirection().multiply(1.5)), 1, 0, 0, 0, 0, Color.WHITE); U.bar(p, "&7📷 Vyvolávám fotku…");
            if (selfie && !Foto.room(p)) { busy.remove(p.getUniqueId()); U.msg(p, "&7Na selfie potřebuješ před sebou &fdva volné bloky&7."); return; }
            Foto.take(pl, p, selfie, m -> { busy.remove(p.getUniqueId()); if (m == null || !p.isOnline()) return; File f = store(p.getUniqueId(), p.getName(), m); if (f != null) { U.bar(p, "&a📷 Hotovo!"); Zvuk.phone(p, "hotovo"); gallery(p, 0); } });
        }, 42);
    }
    private List<File> photos(UUID u) { File[] f = new File(dir, u.toString()).listFiles((d, n) -> n.endsWith(".png")); if (f == null) return List.of(); List<File> l = new ArrayList<>(List.of(f)); l.sort(Comparator.comparing(File::getName).reversed()); return l; }
    private File store(UUID to, String author, BufferedImage m) {
        try { File d = new File(dir, to.toString()); d.mkdirs(); File f = new File(d, System.currentTimeMillis() + "_" + author.replaceAll("[^A-Za-z0-9_.]", "") + ".png"); ImageIO.write(m, "png", f); List<File> l = photos(to); for (int i = KEEP; i < l.size(); i++) if (!printed(l.get(i))) l.get(i).delete(); return f; }
        catch (IOException e) { pl.getLogger().warning("Fotka: " + e); return null; }
    }
    private static BufferedImage read(File f) { try { return f.isFile() ? ImageIO.read(f) : null; } catch (IOException e) { return null; } }
    private boolean printed(File f) { String n = f.getParentFile().getName() + "/" + f.getName(); for (String k : maps.getKeys(false)) if (n.equals(maps.getString(k))) return true; return false; }

    private void gallery(Player p, int at) {
        List<File> l = photos(p.getUniqueId()); if (l.isEmpty()) { window(p, "&d&l🖼 Galerie", List.of(head(3), c(p, "&7Zatím tu nic není. Vyfoť první fotku!")), 300, false, 2, List.of(new B("&b📷 Foťák", 120, (q, t) -> shoot(q, false)), new B("&f◀ Zpět", 120, (q, t) -> open(q)))); return; }
        int i = Math.floorMod(at, l.size()); File f = l.get(i); BufferedImage m = read(f); if (m == null) { f.delete(); gallery(p, at); return; }
        String[] a = f.getName().replace(".png", "").split("_", 2); SimpleDateFormat s = new SimpleDateFormat("d. M. H:mm"); s.setTimeZone(TimeZone.getTimeZone("Europe/Prague")); String who = a.length > 1 && !a[1].equals(p.getName().replaceAll("[^A-Za-z0-9_.]", "")) ? "   &8|   &dod " + a[1] : "";
        window(p, "&d&l🖼 Galerie &7" + (i + 1) + "/" + l.size(), List.of(picture(m), c(p, "&7" + s.format(new Date(Long.parseLong(a[0]))) + who)), 220, false, 2, List.of(
                new B("&f◀ Novější", 110, (q, t) -> gallery(q, i - 1)), new B("&fStarší ▶", 110, (q, t) -> gallery(q, i + 1)), new B("&a&l✉ Poslat", 110, (q, t) -> choose(q, f, i)), new B("&e🖨 Vytisknout", 110, (q, t) -> print(q, f)), new B("&c🗑 Smazat", 110, (q, t) -> { if (!printed(f)) { f.delete(); Zvuk.phone(q, "smazat"); } else U.msg(q, "&7Tahle fotka visí vytištěná, proto zůstane."); gallery(q, i); }), new B("&f◀ Mobil", 110, (q, t) -> open(q))));
    }
    /** fotka přímo v okně: 64×64 barevných čtverečků, 3 řady na jeden řádek textu */
    private static Component picture(BufferedImage m) {
        TextComponent.Builder out = Component.text().color(NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none()); int n = 64, h = 63;
        for (int y = 0; y < h; y += 3) { if (y > 0) out.append(Component.newline()); StringBuilder pend = new StringBuilder(); int pc = -1;
            for (int r = 0; r < 3; r++) { int x = 0; while (x < n) { int c = pix(m, x, y + r), k = x; while (k < n && pix(m, k, y + r) == c) k++; if (c != pc && !pend.isEmpty()) { out.append(Component.text(pend.toString(), TextColor.color(pc))); pend.setLength(0); } pc = c;
                for (int left = k - x, b = 5; left > 0; b--) while (left >= 1 << b) { pend.append((char) (0xE140 + r * 8 + b)).append('\uE000'); left -= 1 << b; } x = k; }
                if (r < 2) pend.append('\uE007').append('\uE006'); } out.append(Component.text(pend.toString(), TextColor.color(pc))); }
        return out.build();
    }
    private static int pix(BufferedImage m, int x, int y) { int R = 0, G = 0, B = 0; for (int i = 0; i < 4; i++) { int c = m.getRGB(x * 2 + (i & 1), y * 2 + (i >> 1)); R += c >> 16 & 255; G += c >> 8 & 255; B += c & 255; } return (R / 4 & 0xF8) << 16 | (G / 4 & 0xF8) << 8 | B / 4 & 0xF8; }

    private void choose(Player p, File f, int back) {
        List<Player> l = people(p); if (l.isEmpty()) { U.msg(p, "&7Nikdo další teď není online."); return; }
        List<Karty.Card> k = new ArrayList<>(); for (Player o : l.subList(0, Math.min(12, l.size()))) k.add(new Karty.Card("a_clovek", o.getName(), pl.friends.are(p, o) ? "&d♥" : null, "&7Poslat fotku", () -> { send(p, o, f); gallery(p, back); }));
        Karty.phone(pl, p, "&a&l✉ Komu fotku poslat?", null, k, List.of(), new Karty.Btn("&f◀ Zpět", () -> gallery(p, back)));
    }
    private void send(Player p, Player o, File f) {
        if (pl.mod != null && pl.mod.muted(p.getUniqueId())) { U.msg(p, "&cMáš zakázané psaní."); return; } long now = System.currentTimeMillis(); if (now - sent.getOrDefault(p.getUniqueId(), 0L) < 4000) { U.msg(p, "&7Chvilku počkej, fotky se posílají po jedné."); return; }
        BufferedImage m = read(f); if (m == null || !o.isOnline()) { U.msg(p, "&cFotku se nepodařilo poslat."); return; } sent.put(p.getUniqueId(), now); String n = f.getName().replace(".png", ""); store(o.getUniqueId(), p.getName(), m); log(p, o, Lang.en(o) ? "📷 photo" : "📷 fotka");
        U.msg(p, "&aFotka poslána hráči &e" + o.getName()); U.msg(o, Lang.en(o) ? "&e" + p.getName() + " &7sent you a photo!" : "&e" + p.getName() + " &7ti poslal fotku!"); if (SvSurvival.is(o.getWorld())) ChatFree.send(o, c(o, "  &d&l[ 🖼 ZOBRAZIT ]").clickEvent(ClickEvent.runCommand("/mobil foto"))); Bukkit.getScheduler().runTaskLater(pl, () -> { if (o.isOnline() && SvSurvival.is(o.getWorld())) Zvuk.phone(o, "fotka"); }, 12);
    }
    /** fotka jako mapa: dá se pověsit do rámečku */
    private void print(Player p, File f) {
        BufferedImage m = read(f); if (m == null) return; if (p.getGameMode() != GameMode.CREATIVE) { if (!p.getInventory().containsAtLeast(new ItemStack(Material.PAPER), 1)) { Zvuk.phone(p, "chyba"); U.msg(p, "&7Na tisk potřebuješ &f1× papír&7."); gallery(p, photos(p.getUniqueId()).indexOf(f)); return; } p.getInventory().removeItem(new ItemStack(Material.PAPER)); }
        MapView v = Bukkit.createMap(p.getWorld()); paint(v, m); maps.set(String.valueOf(v.getId()), f.getParentFile().getName() + "/" + f.getName()); try { maps.save(mapFile); } catch (IOException e) { pl.getLogger().warning("Fotka: " + e); }
        ItemStack i = U.item(Material.FILLED_MAP, 1, "&d🖼 Fotka", "&7Vyfotil: &f" + (f.getName().contains("_") ? f.getName().substring(f.getName().indexOf('_') + 1).replace(".png", "") : p.getName()), "&7Pověs ji do rámečku na zeď"); MapMeta mm = (MapMeta) i.getItemMeta(); mm.setMapView(v); i.setItemMeta(mm);
        p.getInventory().addItem(i).values().forEach(x -> p.getWorld().dropItem(p.getLocation(), x)); Zvuk.at(p.getLocation(), "mobil.tisk", SoundCategory.PLAYERS, 1, 1, 16, Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT); U.msg(p, "&aFotka je vytištěná. &7Dej ji do rámečku!");
    }
    private static void paint(MapView v, BufferedImage m) {
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r); v.setLocked(true); v.setTrackingPosition(false); v.setUnlimitedTracking(false);
        v.addRenderer(new MapRenderer() { boolean done; @Override public void render(MapView mv, MapCanvas c, Player p) { if (done) return; done = true; c.drawImage(0, 0, m); } });
    }

    // ---------------- hry ----------------
    private void play(Player p) {
        if (p.isInsideVehicle() || !p.isOnGround()) { Zvuk.phone(p, "chyba"); U.msg(p, "&7Na hraní se postav na pevnou zem."); return; } if (p.getPassengers().stream().anyMatch(e -> e instanceof Player)) return;
        games.put(p.getUniqueId(), new Arkada(pl, p, p.getLocation(), .42, true));
    }
    private void end(Player p) { Arkada a = games.remove(p.getUniqueId()); if (a != null) { p.leaveVehicle(); a.close(); } }
    @EventHandler public void input(PlayerInputEvent e) { Arkada a = games.get(e.getPlayer().getUniqueId()); var i = e.getInput(); if (a != null && !i.isSneak()) a.release(); if (a != null) a.input(i.isForward(), i.isBackward(), i.isLeft(), i.isRight(), i.isJump()); }
    @EventHandler public void off(EntityDismountEvent e) { if (!(e.getEntity() instanceof Player p)) return; Arkada a = games.get(p.getUniqueId()); if (a == null || a.closed() || !a.seat(e.getDismounted())) return; e.setCancelled(true); a.back(); if (a.closed()) { e.setCancelled(false); games.remove(p.getUniqueId()); } }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void hurt(EntityDamageEvent e) { if (e.getEntity() instanceof Player p && games.containsKey(p.getUniqueId())) { end(p); U.bar(p, "&c📱 Pozor, něco tě zranilo!"); } }

    // ---------------- svítilna ----------------
    private void torch(Player p) { UUID u = p.getUniqueId(); if (lampOn.remove(u)) { dark(p); U.bar(p, "&7🔦 Svítilna zhasnutá"); } else { lampOn.add(u); U.bar(p, "&e🔦 Svítilna svítí"); } Zvuk.phone(p, lampOn.contains(u) ? "svetlo_zap" : "svetlo_vyp"); }
    private void dark(Player p) { Block b = lamp.remove(p.getUniqueId()); if (b != null && p.isOnline() && b.getWorld() == p.getWorld()) p.sendBlockChange(b.getLocation(), b.getBlockData()); }
    /** světlo vidí jen hráč sám: klient dostane neviditelný svítící blok, ve světě se nic nemění */
    private void shine() {
        for (UUID u : List.copyOf(lampOn)) { Player p = Bukkit.getPlayer(u); if (p == null || !SvSurvival.is(p.getWorld())) { lampOn.remove(u); if (p != null) dark(p); lamp.remove(u); continue; }
            var h = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 9); Location l = h == null ? p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(8)) : h.getHitPosition().toLocation(p.getWorld()).subtract(p.getEyeLocation().getDirection().multiply(.4)); Block b = l.getBlock();
            if (!b.getType().isAir()) b = p.getEyeLocation().getBlock(); Block old = lamp.get(u); if (b.equals(old)) continue; if (old != null) p.sendBlockChange(old.getLocation(), old.getBlockData()); if (!b.getType().isAir()) { lamp.remove(u); continue; } BlockData d = Material.LIGHT.createBlockData(); p.sendBlockChange(b.getLocation(), d); lamp.put(u, b); }
    }

    // ---------------- informace ----------------
    private void info(Player p) {
        Location l = p.getLocation(); World w = p.getWorld(); long t = w.getTime(); int wa = Zizen.show(p); Location h = pl.survival.life.home(p); boolean night = t > 12800 && t < 23000;
        String s = "&f" + clock(t) + (night ? "  🌙 noc" : "  ☀ den") + "\n&7Den: &f" + (w.getFullTime() / 24000 + 1) + "\n&7Počasí: &f" + (w.isThundering() ? "⛈ bouřka" : w.hasStorm() ? "🌧 déšť" : "☀ jasno") + "\n&7Pozice: &f" + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ() + (h != null && h.getWorld() == w ? "\n&7Domů: &f" + (int) l.distance(h) + " bloků" : "") + (wa >= 0 ? "\n&7Voda: &b" + wa / 2 + "/10 💧" : "") + "\n&7Mince: &6" + (pl.coins == null ? 0 : pl.coins.get(p)) + "\n&7Ping: &a" + p.getPing() + " ms";
        TextComponent.Builder b = Component.text(); int i = 0; for (String r : s.split("\n")) { if (i++ > 0) b.append(Component.newline()); b.append(c(p, r)); } window(p, "&e&l🌍 Informace", List.of(head(7), b.build()), 260, false, 1, List.of(new B(Zvuk.quiet(p) ? "&7🔕 Zvuky: &cvypnuté" : "&a🔔 Zvuky: &fzapnuté", 150, (q, x) -> { Zvuk.toggle(q); info(q); }), new B("&f◀ Zpět", 150, (q, x) -> open(q))));
    }

    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) { Player p = e.getPlayer(); UUID u = p.getUniqueId(); end(p); lampOn.remove(u); lamp.remove(u); busy.remove(u); sent.remove(u); UNREAD.remove(u); }
    @EventHandler(priority = EventPriority.LOWEST) public void world(PlayerChangedWorldEvent e) { UUID u = e.getPlayer().getUniqueId(); Arkada a = games.remove(u); if (a != null) a.close(); lampOn.remove(u); lamp.remove(u); }
    @EventHandler public void death(PlayerDeathEvent e) { end(e.getPlayer()); }
}
