package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.*;

import java.io.File;
import java.time.Duration;
import java.util.*;

/**
 * Království: hráči spojí své rezidence do jedné země. Občané smějí stavět na všech sdílených pozemcích, mohou přikupovat chunky i vedle
 * sousedů z království (území sroste), nezraní se navzájem a z pokladny se kupují úrovně. Data: kralovstvi.yml.
 */
public final class Kral implements Listener {
    static Kral I; static final class Zem { String id, name; int color, lvl = 1, bank; UUID king; final Set<UUID> all = new LinkedHashSet<>(), closed = new HashSet<>(); final Map<UUID, Hod> rank = new HashMap<>(); boolean strict; String spawn; }
    /** hodnosti od nejvyšší; max = kolik jich může v království být, perk = co umí na hradě */
    enum Hod {
        KRAL("Král", "&6", 1, "Smí úplně všechno"), VEVODA("Vévoda", "&5", 1, "Pravá ruka krále"), ADMIRAL("Admirál", "&9", 1, "Ve vodě plave jako delfín a dýchá"), GENERAL("Generál", "&2", 1, "Na hradě má větší sílu"),
        POKLADNIK("Pokladník", "&e", 1, "Spravuje pokladnu"), STAVITEL("Stavitel", "&c", 4, "Na hradě těží a staví rychleji"), RYTIR("Rytíř", "&b", 8, "Na hradě víc vydrží"), OBCAN("Občan", "&f", 99, "Staví na hradě s ostatními");
        final String cz, c, perk; final int max; Hod(String cz, String c, int max, String perk) { this.cz = cz; this.c = c; this.max = max; this.perk = perk; } String art() { return "h_" + name().toLowerCase(Locale.ROOT); }
        boolean invite() { return this != OBCAN && this != STAVITEL && this != POKLADNIK; } boolean land() { return this == KRAL || this == VEVODA || this == ADMIRAL || this == STAVITEL; } boolean bank() { return this == KRAL || this == VEVODA || this == POKLADNIK; } boolean lead() { return this == KRAL || this == VEVODA; }
        String rights() { StringJoiner j = new StringJoiner(", "); if (invite()) j.add("zvát hráče"); if (land()) j.add("měnit území hradu"); if (bank()) j.add("povýšit království"); if (lead()) j.add("rozdávat hodnosti"); return j.length() == 0 ? "stavět na hradě" : j.toString(); }
    }
    static Hod hod(Zem z, UUID u) { return z.king.equals(u) ? Hod.KRAL : z.rank.getOrDefault(u, Hod.OBCAN); }
    /** hrad má vlastního „majitele“ odvozeného od království */
    static UUID seat(Zem z) { return UUID.nameUUIDFromBytes(("hrad:" + z.id).getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
    private static final int[] HRAD = {0, 5, 8, 12, 18};
    static String title(UUID u) { Zem z = of(u); if (z == null) return ""; Hod h = hod(z, u); return h.c + "🛡 " + h.cz; }
    /** hodnost do chatu: [Admirál] */
    public static String tag(UUID u) { Zem z = of(u); if (z == null) return null; Hod h = hod(z, u); return h == Hod.OBCAN ? null : "&8[" + h.c + h.cz + "&8] "; }
    private static final int PRICE = 1500; private static final int[] UP = {0, 5000, 15000, 40000}, SIZE = {0, 5, 10, 18, 30}, LAND = {0, 0, 4, 8, 14};
    private static final String[] RANK = {"", "Osada", "Hrad", "Království", "Říše"}, CODE = {"&c", "&6", "&e", "&a", "&b", "&9", "&d", "&f"}, CNAME = {"Červená", "Oranžová", "Žlutá", "Zelená", "Tyrkysová", "Modrá", "Růžová", "Bílá"};
    private static final int[] RGB = {0xFF4444, 0xFFA030, 0xFFE94A, 0x55FF55, 0x4FE3FF, 0x5078FF, 0xFF6BE0, 0xFFFFFF}; private static final Material[] FLAG = {Material.RED_BANNER, Material.ORANGE_BANNER, Material.YELLOW_BANNER, Material.LIME_BANNER, Material.CYAN_BANNER, Material.BLUE_BANNER, Material.PINK_BANNER, Material.WHITE_BANNER};
    private final SquareStar pl; private final SvLife life; private final File file; private final Map<String, Zem> lands = new LinkedHashMap<>(); private final Map<UUID, Zem> by = new HashMap<>(); private final Map<UUID, Object[]> inv = new HashMap<>();
    Kral(SquareStar pl, SvLife life) { I = this; this.pl = pl; this.life = life; file = new File(pl.getDataFolder(), "kralovstvi.yml"); load(); Bukkit.getPluginManager().registerEvents(this, pl); Bukkit.getScheduler().runTaskTimer(pl, this::perks, 100, 60); }

    private void load() {
        if (!file.exists()) return; var y = YamlConfiguration.loadConfiguration(file); for (String k : y.getKeys(false)) try { Zem z = new Zem(); z.id = k; z.name = y.getString(k + ".nazev", "Království"); z.color = Math.floorMod(y.getInt(k + ".barva"), 8); z.lvl = Math.max(1, Math.min(4, y.getInt(k + ".uroven", 1))); z.bank = y.getInt(k + ".pokladna"); z.king = UUID.fromString(y.getString(k + ".kral", ""));
            for (String s : y.getStringList(k + ".obcane")) z.all.add(UUID.fromString(s)); for (String s : y.getStringList(k + ".rytiri")) z.rank.put(UUID.fromString(s), Hod.RYTIR); var hs = y.getConfigurationSection(k + ".hodnosti"); if (hs != null) for (String s : hs.getKeys(false)) try { z.rank.put(UUID.fromString(s), Hod.valueOf(hs.getString(s))); } catch (IllegalArgumentException ignored) { } z.strict = y.getBoolean(k + ".hrad-prisny"); z.spawn = y.getString(k + ".hrad-prichod"); for (String s : y.getStringList(k + ".zavrene")) z.closed.add(UUID.fromString(s)); lands.put(k, z); for (UUID u : z.all) by.put(u, z); by.put(seat(z), z); } catch (Exception e) { pl.getLogger().warning("kralovstvi.yml " + k + ": " + e.getMessage()); }
    }
    private void save() {
        var y = new YamlConfiguration(); for (Zem z : lands.values()) { y.set(z.id + ".nazev", z.name); y.set(z.id + ".barva", z.color); y.set(z.id + ".uroven", z.lvl); y.set(z.id + ".pokladna", z.bank); y.set(z.id + ".kral", z.king.toString()); y.set(z.id + ".obcane", str(z.all)); for (var h : z.rank.entrySet()) y.set(z.id + ".hodnosti." + h.getKey(), h.getValue().name()); y.set(z.id + ".hrad-prisny", z.strict ? true : null); y.set(z.id + ".hrad-prichod", z.spawn); y.set(z.id + ".zavrene", str(z.closed)); }
        try { y.save(file); } catch (Exception e) { pl.getLogger().warning("kralovstvi.yml: " + e.getMessage()); }
    }
    private static List<String> str(Set<UUID> s) { return s.stream().map(UUID::toString).toList(); }

    // ---------------- co z království používá rezidence ----------------
    static Zem of(UUID u) { return I == null ? null : I.by.get(u); }
    static boolean same(UUID a, UUID b) { Zem z = of(a); return z != null && z == of(b); }
    /** smí u stavět na pozemku majitele o? (stejné království a majitel svůj pozemek sdílí) */
    static boolean shares(UUID o, UUID u) { Zem z = of(o); if (z != null && seat(z).equals(o)) return z == of(u) && (!z.strict || hod(z, u) != Hod.OBCAN); return z != null && z == of(u) && !z.closed.contains(o); }
    /** barva hranic pozemku nebo -1 */
    static int color(UUID o) { Zem z = of(o); return z == null ? -1 : RGB[z.color]; }
    static String label(UUID o) { Zem z = of(o); return z == null ? null : CODE[z.color] + "👑 " + z.name; }
    static int land(UUID o) { Zem z = of(o); return z == null ? 0 : LAND[z.lvl]; }
    /** občané jednoho království se navzájem nezraní */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void friendly(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v) || !SvSurvival.is(v.getWorld())) return; Player a = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof Projectile q && q.getShooter() instanceof Player y ? y : null; if (a == null || a == v || !same(a.getUniqueId(), v.getUniqueId())) return; e.setCancelled(true); U.bar(a, "&e👑 Patříte do stejného království");
    }

    // ---------------- příkaz ----------------
    public void cmd(Player p, String[] a) {
        String s = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : ""; Zem z = of(p.getUniqueId());
        switch (s) {
            case "ano", "prijmout" -> join(p); case "ne", "odmitnout" -> { if (inv.remove(p.getUniqueId()) != null) U.msg(p, "&7Pozvánka odmítnuta."); }
            case "hrad" -> { if (z == null) start(p); else if (a.length > 1 && a[1].equals("domu")) castleTp(p, z); else castle(p); }
            case "chat", "rekni" -> { if (z == null) { start(p); return; } String t = String.join(" ", Arrays.copyOfRange(a, 1, a.length)).replaceAll("[&§]", "").strip(); if (t.isEmpty()) { U.msg(p, "&e/kralovstvi chat <zpráva>"); return; } if (pl.mod != null && pl.mod.muted(p.getUniqueId())) { U.msg(p, "&cMáš zakázané psaní."); return; } Hod h = hod(z, p.getUniqueId()); for (UUID u : z.all) { Player o = Bukkit.getPlayer(u); if (o != null) o.sendMessage(U.c(CODE[z.color] + "👑 " + h.c + h.cz + " &f" + p.getName() + " &8» ").append(Component.text(t))); } }
            case "pozvat", "pridat" -> { if (a.length < 2) { U.msg(p, "&e/kralovstvi pozvat <hráč>"); return; } Player o = Bukkit.getPlayerExact(a[1]); if (o == null) { U.msg(p, "&cHráč není online."); return; } invite(p, o); }
            default -> { if (z == null) start(p); else menu(p); }
        }
    }
    private boolean land(Player p) { if (life.plotOf(p.getUniqueId()) != null) return true; U.msg(p, "&cNejdřív potřebuješ vlastní rezidenci: &e/rez mapa"); return false; }
    private static String clean(String s) { return s == null ? "" : s.replaceAll("[&§<>\\p{Cntrl}]", "").replaceAll("\\s+", " ").strip(); }
    private void ask(Player p, String title, String text, String label, String init, java.util.function.Consumer<String> then) {
        try {
            p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(U.c(title)).canCloseWithEscape(true).body(List.of(DialogBody.plainMessage(U.c(text), 300))).inputs(List.of(DialogInput.text("t", 220, U.c(label), true, init, 20, null))).build())
                    .type(DialogType.confirmation(ActionButton.create(U.c("&aPotvrdit"), null, 120, DialogAction.customClick((v, w) -> { String t = v.getText("t"); Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline()) then.accept(clean(t)); }); }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build())), ActionButton.create(U.c("&7Zrušit"), null, 120, null)))));
        } catch (Throwable t) { pl.getLogger().warning("Království okno: " + t); U.msg(p, "&cOkno se nepodařilo otevřít."); }
    }
    private String bad(String n, Zem me) { if (n.length() < 3) return "&cNázev musí mít aspoň 3 znaky."; for (Zem q : lands.values()) if (q != me && q.name.equalsIgnoreCase(n)) return "&cTakové království už existuje."; return null; }
    private void start(Player p) {
        Object[] q = inv.get(p.getUniqueId()); Zem w = q == null || (long) q[1] < System.currentTimeMillis() ? null : lands.get((String) q[0]); Okno h = box(p, "&8👑 Království");
        h.inv.setItem(4, U.item(Material.BOOK, 1, "&6&lCo je království", "&7Spojíš svoji rezidenci s kamarády:", "&a• &7stavíte na všech společných pozemcích", "&a• &7území spolu může &fsrůst&7 (chunky i vedle sousedů)", "&a• &7mezi sebou se &fnezraníte", "&a• &7společná pokladna a &fúrovně")); 
        set(h, 20, U.item(Material.GOLDEN_HELMET, 1, "&6&l👑 Založit království", "&7Staneš se králem", "", "&7Cena: &6" + PRICE + " " + Coins.ICON, life.plotOf(p.getUniqueId()) == null ? "&cNejdřív potřebuješ rezidenci" : "&eKlikni a vymysli název"), () -> { if (!land(p)) return; p.closeInventory(); ask(p, "&6👑 Nové království", "&7Založení stojí &6" + PRICE + " " + Coins.ICON, "Název království", "", n -> found(p, n)); });
        set(h, 24, w == null ? U.item(Material.PAPER, 1, "&7Žádná pozvánka", "&7Král tě může pozvat přes", "&e/kralovstvi pozvat " + p.getName()) : U.item(FLAG[w.color], 1, CODE[w.color] + "&lPozvánka: " + w.name, "&eKlikni a přidej se"), w == null ? null : () -> { p.closeInventory(); join(p); });
        set(h, 31, U.item(Material.MAP, 1, "&e🏆 Žebříček království", "&7Kdo má největší zemi"), () -> top(p)); p.openInventory(h.inv);
    }
    private void found(Player p, String n) {
        if (of(p.getUniqueId()) != null || !land(p)) return; String b = bad(n, null); if (b != null) { U.msg(p, b); return; } if (!pl.coins.pay(p, PRICE)) return;
        Zem z = new Zem(); z.id = UUID.randomUUID().toString().substring(0, 8); z.name = n; z.king = p.getUniqueId(); z.all.add(z.king); z.color = lands.size() % 7; lands.put(z.id, z); by.put(z.king, z); by.put(seat(z), z); save();
        for (Player o : Bukkit.getOnlinePlayers()) if (SvSurvival.is(o.getWorld())) { U.msg(o, "&6👑 " + p.getName() + " &7založil království " + CODE[z.color] + "&l" + n + "&7!"); o.playSound(o, Sound.EVENT_RAID_HORN, 3, 1.2f); } U.title(p, "&6&l👑 " + n, "&7Jsi král! Vyber místo pro hrad."); p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, .6, .9, .6, .2); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) menu(p); }, 40);
    }
    private boolean boss(Zem z, Player p) { return z != null && z.king.equals(p.getUniqueId()); }
    private boolean may(Zem z, Player p) { return z != null && z.all.contains(p.getUniqueId()) && hod(z, p.getUniqueId()).invite(); }
    private void invite(Player p, Player o) {
        Zem z = of(p.getUniqueId()); if (z == null) { U.msg(p, "&cNemáš království. &e/kralovstvi"); return; } if (!may(z, p)) { U.msg(p, "&cNa zvaní nemáš hodnost. Smí král, vévoda, admirál, generál a rytíř."); return; } if (o == p) return; if (of(o.getUniqueId()) != null) { U.msg(p, "&c" + o.getName() + " už v nějakém království je."); return; }
        if (z.all.size() >= SIZE[z.lvl]) { U.msg(p, "&cKrálovství je plné (" + SIZE[z.lvl] + "). Zvyš jeho úroveň."); return; } if (life.plotOf(o.getUniqueId()) == null) { U.msg(p, "&c" + o.getName() + " ještě nemá rezidenci."); return; }
        inv.put(o.getUniqueId(), new Object[]{z.id, System.currentTimeMillis() + 300_000}); U.msg(p, "&a✔ Pozvánka pro &f" + o.getName() + " &aodeslaná (platí 5 minut)."); o.playSound(o, Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1.2f);
        o.sendMessage(U.c("&6👑 " + p.getName() + " &7tě zve do království " + CODE[z.color] + "&l" + z.name + "&7. Spojíte pozemky a budete na nich stavět společně. ").append(U.c("&a&l[ PŘIDAT SE ] ").clickEvent(ClickEvent.runCommand("/kralovstvi ano"))).append(U.c("&c[ NE ]").clickEvent(ClickEvent.runCommand("/kralovstvi ne"))));
    }
    private void join(Player p) {
        Object[] q = inv.remove(p.getUniqueId()); Zem z = q == null || (long) q[1] < System.currentTimeMillis() ? null : lands.get((String) q[0]); if (z == null) { U.msg(p, "&7Nemáš žádnou platnou pozvánku."); return; } if (of(p.getUniqueId()) != null) { U.msg(p, "&cUž v království jsi."); return; } if (!land(p)) return; if (z.all.size() >= SIZE[z.lvl]) { U.msg(p, "&cKrálovství už je plné."); return; }
        z.all.add(p.getUniqueId()); by.put(p.getUniqueId(), z); save(); say(z, "&a👑 &f" + p.getName() + " &ase přidal do království!"); U.title(p, CODE[z.color] + "&l" + z.name, "&7Vítej v království!"); p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1.2f);
        U.msg(p, "&7Ostatní teď mohou stavět i u tebe. Nechceš? Vypni to v &e/kralovstvi &7→ &fMůj pozemek&7.");
    }
    private static void say(Zem z, String s) { for (UUID u : z.all) { Player o = Bukkit.getPlayer(u); if (o != null) U.msg(o, s); } }
    private void out(Zem z, UUID u) { z.all.remove(u); z.rank.remove(u); z.closed.remove(u); by.remove(u); save(); }
    private void end(Zem z) { say(z, "&c👑 Království " + z.name + " zaniklo. Rezidence zůstávají majitelům."); for (UUID u : z.all) by.remove(u); by.remove(seat(z)); life.castleEnd(seat(z)); lands.remove(z.id); save(); }
    private static String name(UUID u) { String n = Bukkit.getOfflinePlayer(u).getName(); return n == null ? "?" : n; }
    private int chunks(Zem z) { int n = 0; for (UUID u : z.all) { var t = life.plotOf(u); if (t != null) n += t.chunks().size(); } var c = life.plotOf(seat(z)); return n + (c == null ? 0 : c.chunks().size()); }

    // ---------------- menu ----------------
    static final class Okno implements InventoryHolder { Inventory inv; final Map<Integer, java.util.function.Consumer<ClickType>> act = new HashMap<>(); @Override public Inventory getInventory() { return inv; } }
    private Okno box(Player p, String t) { Okno h = new Okno(); h.inv = Bukkit.createInventory(h, 54, U.c(Lang.t(p, t))); ItemStack n = Nabytek.icon("tile_blank", " "); var m = n.getItemMeta(); m.setHideTooltip(true); n.setItemMeta(m); for (int i = 0; i < 54; i++) h.inv.setItem(i, n); h.inv.setItem(53, Gui.closeButton()); return h; }
    private static void set(Okno h, int s, ItemStack it, Runnable r) { h.inv.setItem(s, it); if (r != null) h.act.put(s, c -> r.run()); }
    @EventHandler public void click(InventoryClickEvent e) { if (!(e.getView().getTopInventory().getHolder() instanceof Okno h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (e.getClick() == ClickType.DOUBLE_CLICK || e.getClickedInventory() != h.inv) return; var r = h.act.get(e.getRawSlot()); if (r != null) { p.playSound(p, Sound.UI_BUTTON_CLICK, .5f, 1.2f); r.accept(e.getClick()); } }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Okno) e.setCancelled(true); }
    private void menu(Player p) {
        UUID me = p.getUniqueId(); Zem z = of(me); if (z == null) { start(p); return; } boolean king = boss(z, p); Okno h = box(p, "&8👑 " + z.name); String c = CODE[z.color];
        h.inv.setItem(4, U.item(FLAG[z.color], 1, c + "&l" + z.name, "&7Úroveň: &f" + RANK[z.lvl] + " &8(" + z.lvl + "/4)", "&7Král: &6" + name(z.king), "&7Občané: &f" + z.all.size() + " &7/ " + SIZE[z.lvl], "&7Území: &f" + chunks(z) + " chunků"));
        int s = 9; for (UUID u : z.all) { if (s > 35) break; Player on = Bukkit.getPlayer(u); var t = life.plotOf(u); ItemStack it = new ItemStack(Material.PLAYER_HEAD); var m = (SkullMeta) it.getItemMeta(); m.setOwningPlayer(Bukkit.getOfflinePlayer(u)); Hod hd = hod(z, u); m.displayName(ni(U.c(hd.c + hd.cz + " &f" + name(u))));
            List<Component> l = new ArrayList<>(List.of(ni(U.c("&7Hodnost: " + hd.c + hd.cz + (on != null ? " &a● online" : " &8● offline"))), ni(U.c("&7Pozemek: &f" + (t == null ? "žádný" : t.chunks().size() + " chunků") + (z.closed.contains(u) ? " &c🔒 nesdílí" : " &a🔓 sdílí"))), Component.empty())); if (t != null) l.add(ni(U.c("&eKlik &7= teleport na jeho rezidenci"))); if (!u.equals(me) && lead(z, p, u)) l.add(ni(U.c("&bPravý klik &7= hodnost a správa"))); m.lore(l); it.setItemMeta(m); h.inv.setItem(s, it);
            h.act.put(s, q -> { if (of(me) != z || !z.all.contains(u)) { menu(p); return; } if (q.isRightClick() && !u.equals(me) && lead(z, p, u)) ranks(p, u); else if (q == ClickType.LEFT) visit(p, u); }); s++; }
        set(h, 37, U.item(Material.GOLD_INGOT, 1, "&6&lPokladna: " + z.bank + " " + Coins.ICON, "&7Platí se z ní úrovně království", "", "&eKlik &7= vložit 100", "&eShift + klik &7= vložit 1000"), null); h.act.put(37, q -> { if (of(me) != z) return; int n = q.isShiftClick() ? 1000 : 100; if (!pl.coins.pay(p, n)) return; z.bank += n; save(); if (n >= 1000) say(z, "&6" + p.getName() + " vložil do pokladny " + n + " " + Coins.ICON); p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.2f); menu(p); });
        if (z.lvl < 4) { int cost = UP[z.lvl]; set(h, 38, U.item(Material.NETHER_STAR, 1, "&d&lPovýšit na: " + RANK[z.lvl + 1], "&7Občanů: &f" + SIZE[z.lvl] + " → &a" + SIZE[z.lvl + 1], "&7Chunků hradu: &f" + HRAD[z.lvl] + " → &a" + HRAD[z.lvl + 1], "&7Chunků navíc pro každého: &f" + LAND[z.lvl] + " → &a" + LAND[z.lvl + 1], "", (z.bank >= cost ? "&a✔ " : "&c✘ ") + "&fPokladna " + z.bank + " / " + cost + " " + Coins.ICON, hod(z, me).bank() ? "&eKlikni a povyš" : "&7Smí král, vévoda a pokladník"), () -> { if (of(me) != z || !hod(z, me).bank() || z.lvl >= 4) return; if (z.bank < cost || cost != UP[z.lvl]) { U.msg(p, "&cV pokladně není dost mincí."); return; } z.bank -= cost; z.lvl++; save(); for (UUID u : z.all) { Player o = Bukkit.getPlayer(u); if (o != null) { U.title(o, CODE[z.color] + "&l" + z.name, "&7Jsme &6" + RANK[z.lvl] + "&7!"); o.playSound(o, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1); } } menu(p); }); }
        else h.inv.setItem(38, U.item(Material.NETHER_STAR, 1, "&d&lŘíše", "&7Nejvyšší úroveň!"));
        boolean shut = z.closed.contains(me); set(h, 40, U.item(shut ? Material.IRON_DOOR : Material.OAK_DOOR, 1, "&e&lMůj pozemek: " + (shut ? "&czavřený" : "&asdílený"), shut ? "&7Občané u tebe stavět nemohou" : "&7Občané u tebe smějí stavět a otevírat truhly", "&eKlikni a přepni"), () -> { if (of(me) != z) return; if (!z.closed.remove(me)) z.closed.add(me); save(); menu(p); });
        set(h, 41, U.item(Material.WRITABLE_BOOK, 1, "&a&lPozvat hráče", may(z, p) ? "&eKlikni a napiš jméno" : "&7Na zvaní nemáš hodnost"), () -> { if (!may(z, p)) return; p.closeInventory(); ask(p, "&a👑 Pozvat do království", "&7Hráč musí být online a mít rezidenci.", "Jméno hráče", "", n -> { Player o = Bukkit.getPlayerExact(n); if (o == null) U.msg(p, "&cHráč " + n + " není online."); else invite(p, o); }); });
        if (king) { set(h, 42, U.item(FLAG[z.color], 1, "&f&lBarva: " + c + CNAME[z.color], "&7Barví hranice celého území", "&eKlikni a změň"), () -> { if (!boss(z, p)) return; z.color = (z.color + 1) % 8; save(); menu(p); }); set(h, 43, U.item(Material.NAME_TAG, 1, "&f&lPřejmenovat"), () -> { p.closeInventory(); ask(p, "&6👑 Přejmenovat", "&7Nový název království", "Název", z.name, n -> { if (!boss(z, p)) return; String b = bad(n, z); if (b != null) { U.msg(p, b); return; } z.name = n; life.castleName(seat(z), n); save(); say(z, "&6👑 Království se teď jmenuje &f" + n); }); }); }
        var cs = life.plotOf(seat(z)); set(h, 39, icon("h_hrad", "&6&l🏰 Hrad: " + (cs == null ? 0 : cs.chunks().size()) + " / " + HRAD[z.lvl] + " chunků", "&7Společné území celého království", "&7Nepočítá se do ničí rezidence", "", "&eKlikni a otevři mapu hradu"), () -> castle(p));
        set(h, 47, icon(hod(z, me).art(), hod(z, me).c + "&lJsi " + hod(z, me).cz, "&7" + hod(z, me).perk, "&7Smíš: &f" + hod(z, me).rights(), "", "&eKlikni a podívej se na všechny hodnosti"), () -> ranks(p, null));
        set(h, 49, U.item(Material.MAP, 1, "&e🏆 Žebříček království"), () -> top(p));
        set(h, 45, U.item(Material.BARRIER, 1, king ? "&cZrušit království" : "&cOdejít z království", "&7Rezidence ti zůstane"), () -> sure(p, king ? "&cOpravdu zrušit království? Hrad přijde o ochranu!" : "&cOpravdu odejít?", () -> { if (of(me) != z) return; if (boss(z, p)) end(z); else if (z.king.equals(me)) return; else { out(z, me); say(z, "&7" + p.getName() + " odešel z království."); U.msg(p, "&7Odešel jsi z království."); } p.closeInventory(); }));
        p.openInventory(h.inv);
    }
    private static ItemStack icon(String m, String n, String... l) { return Nabytek.icon(m, n, l); }
    /** smí p měnit hodnost hráče u? (král všem, vévoda jen těm pod sebou) */
    private boolean lead(Zem z, Player p, UUID u) { if (z == null || of(p.getUniqueId()) != z || !z.all.contains(u) || z.king.equals(u)) return false; Hod me = hod(z, p.getUniqueId()); return me == Hod.KRAL || me == Hod.VEVODA && hod(z, u).ordinal() > me.ordinal(); }

    // ---------------- hodnosti ----------------
    /** u = komu se hodnost vybírá, null = jen přehled */
    private void ranks(Player p, UUID u) {
        UUID me = p.getUniqueId(); Zem z = of(me); if (z == null) { start(p); return; } if (u != null && !lead(z, p, u)) { menu(p); return; } Okno h = box(p, u == null ? "&8🛡 Hodnosti království" : "&8🛡 " + name(u)); int[] at = {10, 12, 14, 16, 28, 30, 32, 34};
        for (Hod r : Hod.values()) {
            List<String> who = new ArrayList<>(); for (UUID q : z.all) if (hod(z, q) == r) who.add(name(q)); boolean has = u != null && hod(z, u) == r, full = who.size() >= r.max, top = r == Hod.KRAL || r == Hod.VEVODA && !boss(z, p); List<String> l = new ArrayList<>(List.of("&a✦ &7" + r.perk, "&7Smí: &f" + r.rights(), "&7Míst: &f" + who.size() + (r.max > 50 ? "" : " / " + r.max))); if (!who.isEmpty() && r != Hod.OBCAN) l.add("&7" + String.join(", ", who));
            if (u != null) { l.add(""); l.add(has ? "&a● Tuhle hodnost má teď" : r == Hod.KRAL ? "&8Koruna se předává tlačítkem dole" : top ? "&8Tu rozdává jen král" : full ? "&cMísto je obsazené" : "&eKlikni a dej mu ji"); }
            set(h, at[r.ordinal()], icon(r.art(), r.c + "&l" + r.cz, l.toArray(new String[0])), u == null || has || top || full ? null : () -> {
                int n = 0; for (UUID q : z.all) if (hod(z, q) == r) n++; if (!lead(z, p, u) || n >= r.max) { menu(p); return; } boolean up = r.ordinal() < hod(z, u).ordinal(); if (r == Hod.OBCAN) z.rank.remove(u); else z.rank.put(u, r); save(); say(z, r.c + "🛡 &f" + name(u) + " &7je teď " + r.c + "&l" + r.cz + "&7!"); Player o = Bukkit.getPlayer(u);
                if (o != null) { U.title(o, r.c + "&l" + r.cz, up ? "&7Byl jsi povýšen!" : "&7Máš novou hodnost"); o.playSound(o, up ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_NOTE_BLOCK_BELL, 1, 1.1f); if (up) o.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, o.getLocation().add(0, 1, 0), 40, .5, .8, .5, .2); } ranks(p, u); });
        }
        if (u != null) {
            set(h, 48, U.item(Material.RED_DYE, 1, "&c&lVyhodit z království"), () -> sure(p, "&cVyhodit " + name(u) + "?", () -> { if (lead(z, p, u)) { Player o = Bukkit.getPlayer(u); say(z, "&c👑 " + name(u) + " už není v království."); out(z, u); if (o != null) U.msg(o, "&cByl jsi vyhozen z království."); } menu(p); }));
            if (boss(z, p)) set(h, 50, icon("h_kral", "&6&lPředat korunu", "&7Králem bude on, ty budeš vévoda"), () -> sure(p, "&6Předat korunu hráči " + name(u) + "?", () -> { if (boss(z, p) && z.all.contains(u)) { z.king = u; z.rank.remove(u); z.rank.values().removeIf(x -> x == Hod.VEVODA); z.rank.put(me, Hod.VEVODA); save(); say(z, "&6👑 Novým králem je &f" + name(u) + "&6!"); } menu(p); }));
        }
        set(h, 45, U.item(Material.ARROW, 1, "&e◀ Zpět"), () -> menu(p)); p.openInventory(h.inv);
    }
    /** malé výhody hodností; kromě admirála platí jen na vlastním hradě */
    private void perks() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!SvSurvival.is(p.getWorld())) continue; Zem z = of(p.getUniqueId()); if (z == null) continue; Hod h = hod(z, p.getUniqueId()); if (h == Hod.ADMIRAL) { if (p.isInWater()) { give(p, PotionEffectType.DOLPHINS_GRACE, 0); give(p, PotionEffectType.WATER_BREATHING, 0); } continue; } if (h == Hod.OBCAN || h == Hod.POKLADNIK) continue; var at = life.plotAt(p.getLocation()); if (at == null || !at.owner.equals(seat(z))) continue;
            switch (h) { case KRAL, VEVODA -> give(p, PotionEffectType.REGENERATION, 0); case GENERAL -> give(p, PotionEffectType.STRENGTH, 0); case STAVITEL -> give(p, PotionEffectType.HASTE, 1); case RYTIR -> give(p, PotionEffectType.RESISTANCE, 0); default -> { } }
        }
    }
    private static void give(Player p, PotionEffectType t, int a) { var o = p.getPotionEffect(t); if (o == null || o.getAmplifier() <= a && o.getDuration() < 100) p.addPotionEffect(new PotionEffect(t, 120, a, true, false, true)); }

    // ---------------- hrad ----------------
    /** mapka 9×5 chunků kolem hráče: kliknutím se chunk k hradu přidá nebo odebere */
    private void castle(Player p) {
        UUID me = p.getUniqueId(); Zem z = of(me); if (z == null) { start(p); return; } UUID st = seat(z); var c = life.plotOf(st); int have = c == null ? 0 : c.chunks().size(), max = HRAD[z.lvl]; boolean may = hod(z, me).land(); Okno h = box(p, "&8🏰 Hrad " + have + "/" + max + " chunků"); boolean here = p.getWorld().getName().equals(SvSurvival.SURV); int px = p.getLocation().getBlockX() >> 4, pz = p.getLocation().getBlockZ() >> 4;
        for (int i = 0; i < 45; i++) {
            if (!here) { h.inv.setItem(i, i == 22 ? U.item(Material.BARRIER, 1, "&cMapa hradu funguje jen v survivalu", "&7Stoupni si tam, kde chceš hrad") : h.inv.getItem(i)); continue; }
            int x = px - 4 + i % 9, zz = pz - 2 + i / 9; boolean mine = c != null && c.has(x, zz), me0 = i == 22; String w = me0 ? "&e★ Tady stojíš" : "&7" + compass(i % 9 - 4, i / 9 - 2);
            if (mine) { h.inv.setItem(i, me0 ? icon("h_hrad", "&6&l🏰 Chunk hradu", w, may ? "&cShift + klik &7= odebrat" : "") : U.item(Material.valueOf(FLAG[z.color].name().replace("BANNER", "CONCRETE")), 1, "&6&l🏰 Chunk hradu", w, may ? "&cShift + klik &7= odebrat" : "")); h.act.put(i, q -> { if (!q.isShiftClick() || of(me) != z || !hod(z, me).land()) return; if (life.castleCut(st, x, zz)) { p.playSound(p, Sound.BLOCK_STONE_BREAK, 1, .8f); castle(p); } else U.msg(p, "&cTenhle chunk odebrat nejde, hrad by se rozpadl na dva kusy."); }); continue; }
            String bad = life.castleBad(st, x, zz); boolean full = have >= max; if (bad == null && !full) set(h, i, U.item(me0 ? Material.LIME_CONCRETE : Material.LIME_STAINED_GLASS_PANE, 1, have == 0 ? "&a&lPostavit hrad tady" : "&a&lPřidat k hradu", w, may ? "&eKlikni &7(zdarma, zbývá " + (max - have) + ")" : "&7Smí král, vévoda, admirál a stavitel"), () -> {
                var now = life.plotOf(st); int n = now == null ? 0 : now.chunks().size(); if (of(me) != z || !hod(z, me).land() || n >= HRAD[z.lvl] || life.castleBad(st, x, zz) != null) { castle(p); return; } life.castleAdd(st, z.name, x, zz); life.light(p, x, zz); p.playSound(p, Sound.BLOCK_ANVIL_USE, .7f, 1.3f); if (n == 0) { say(z, "&6🏰 Království má hrad! &7Postavit ho můžete všichni společně."); for (UUID u : z.all) { Player o = Bukkit.getPlayer(u); if (o != null) { U.title(o, CODE[z.color] + "&l🏰 Hrad", "&7Království " + z.name + " má svůj hrad!"); o.playSound(o, Sound.EVENT_RAID_HORN, 3, 1.2f); } } } castle(p); });
            else { boolean far = bad != null && bad.startsWith("Chunk"); h.inv.setItem(i, U.item(me0 ? Material.GRAY_CONCRETE : bad == null || far ? Material.GRAY_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE, 1, bad == null ? "&7Hrad už má všechny chunky" : (far ? "&7" : "&c") + bad, w, bad == null ? "&7Povyš království a dostaneš další" : "")); }
        }
        set(h, 45, U.item(Material.ARROW, 1, "&e◀ Zpět"), () -> menu(p)); if (c != null) set(h, 47, U.item(Material.ENDER_PEARL, 1, "&b&lTeleport na hrad"), () -> castleTp(p, z));
        if (c != null && may) set(h, 48, U.item(Material.RED_BED, 1, "&d&lNastavit příchod", "&7Sem se budou všichni teleportovat", "&7Stoupni si na místo na hradě"), () -> { if (of(me) != z || !hod(z, me).land()) return; var at = life.plotAt(p.getLocation()); if (at == null || !at.owner.equals(st)) { U.msg(p, "&cMusíš stát na hradě."); return; } Location l = p.getLocation(); z.spawn = String.format(Locale.ROOT, "%.2f;%.2f;%.2f;%.0f", l.getX(), l.getY(), l.getZ(), l.getYaw()); save(); U.msg(p, "&a✔ Příchod na hrad nastaven."); p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, 1, 1.4f); });
        if (hod(z, me).lead()) set(h, 51, U.item(z.strict ? Material.IRON_DOOR : Material.OAK_DOOR, 1, "&e&lKdo staví na hradě: " + (z.strict ? "&bjen kdo má hodnost" : "&avšichni"), z.strict ? "&7Obyčejní občané jen koukají" : "&7Staví i obyčejní občané", "&eKlikni a přepni"), () -> { if (of(me) != z || !hod(z, me).lead()) return; z.strict = !z.strict; save(); castle(p); });
        h.inv.setItem(49, icon("h_hrad", "&6&l🏰 Hrad: " + have + " / " + max + " chunků", "&aZelená &7= volné místo", "&fBarva království &7= hrad", "&cČervená &7= cizí rezidence", "&7Mapa ukazuje chunky kolem tebe, nahoře je sever")); p.openInventory(h.inv);
    }
    private static String compass(int x, int z) { String s = (z < 0 ? "sever" : z > 0 ? "jih" : "") + (x != 0 && z != 0 ? "o" : "") + (x > 0 ? "východ" : x < 0 ? "západ" : ""); return Math.max(Math.abs(x), Math.abs(z)) + "× " + s; }
    private void castleTp(Player p, Zem z) {
        if (!SvSurvival.is(p.getWorld()) || p.getWorld().getName().equals(SvSurvival.DINO)) { U.msg(p, "&cTeleport funguje jen v survivalu."); return; } if (SvLife.pvpDay()) { U.msg(p, "&cBěhem PvP pátku se na hrad neteleportuje."); return; } Location l = life.homeAt(seat(z)); if (l == null) { U.msg(p, "&7Království ještě nemá hrad. &e/kralovstvi hrad"); return; }
        if (z.spawn != null) try { String[] a = z.spawn.split(";"); Location q = new Location(l.getWorld(), Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), Float.parseFloat(a[3]), 0); var at = life.plotAt(q); if (at != null && at.owner.equals(seat(z))) l = q; } catch (RuntimeException ignored) { }
        p.closeInventory(); p.teleportAsync(l).thenRun(() -> p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1)); U.msg(p, "&a🏰 Vítej na hradě!");
    }
    private static Component ni(Component c) { return c.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false); }
    private void sure(Player p, String t, Runnable yes) { Okno h = box(p, "&8Potvrzení"); h.inv.setItem(13, U.item(Material.PAPER, 1, t)); set(h, 29, U.item(Material.LIME_CONCRETE, 1, "&a&lANO"), yes); set(h, 33, U.item(Material.RED_CONCRETE, 1, "&c&lNE"), () -> menu(p)); p.openInventory(h.inv); }
    private void visit(Player p, UUID u) {
        if (!SvSurvival.is(p.getWorld()) || p.getWorld().getName().equals(SvSurvival.DINO)) { U.msg(p, "&cTeleport funguje jen v survivalu."); return; } if (SvLife.pvpDay()) { U.msg(p, "&cBěhem PvP pátku se do království neteleportuje."); return; } Location l = life.homeAt(u); if (l == null) { U.msg(p, "&7Tenhle hráč nemá rezidenci."); return; } if (life.plotOf(u).banned.contains(p.getUniqueId())) { U.msg(p, "&cMajitel ti zakázal vstup."); return; }
        p.closeInventory(); p.teleportAsync(l).thenRun(() -> p.playSound(p, Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1)); U.msg(p, "&a✔ Jsi na rezidenci hráče &f" + name(u));
    }
    private void top(Player p) {
        Okno h = box(p, "&8🏆 Žebříček království"); List<Zem> l = new ArrayList<>(lands.values()); l.sort(Comparator.comparingInt((Zem z) -> z.lvl * 1000 + chunks(z)).reversed()); int s = 9; for (Zem z : l) { if (s > 44) break; h.inv.setItem(s, U.item(FLAG[z.color], 1, "&6" + (s - 8) + ". " + CODE[z.color] + "&l" + z.name, "&7" + RANK[z.lvl], "&7Král: &6" + name(z.king), "&7Občané: &f" + z.all.size(), "&7Území: &f" + chunks(z) + " chunků")); s++; } if (l.isEmpty()) h.inv.setItem(22, U.item(Material.PAPER, 1, "&7Zatím žádné království. Založ první!")); set(h, 45, U.item(Material.ARROW, 1, "&e◀ Zpět"), () -> cmd(p, new String[0])); p.openInventory(h.inv);
    }
}
