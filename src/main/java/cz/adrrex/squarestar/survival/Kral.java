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

import java.io.File;
import java.time.Duration;
import java.util.*;

/**
 * Království: hráči spojí své rezidence do jedné země. Občané smějí stavět na všech sdílených pozemcích, mohou přikupovat chunky i vedle
 * sousedů z království (území sroste), nezraní se navzájem a z pokladny se kupují úrovně. Data: kralovstvi.yml.
 */
public final class Kral implements Listener {
    static Kral I; static final class Zem { String id, name; int color, lvl = 1, bank; UUID king; final Set<UUID> all = new LinkedHashSet<>(), knights = new HashSet<>(), closed = new HashSet<>(); }
    private static final int PRICE = 1500; private static final int[] UP = {0, 5000, 15000, 40000}, SIZE = {0, 5, 10, 18, 30}, LAND = {0, 0, 4, 8, 14};
    private static final String[] RANK = {"", "Osada", "Hrad", "Království", "Říše"}, CODE = {"&c", "&6", "&e", "&a", "&b", "&9", "&d", "&f"}, CNAME = {"Červená", "Oranžová", "Žlutá", "Zelená", "Tyrkysová", "Modrá", "Růžová", "Bílá"};
    private static final int[] RGB = {0xFF4444, 0xFFA030, 0xFFE94A, 0x55FF55, 0x4FE3FF, 0x5078FF, 0xFF6BE0, 0xFFFFFF}; private static final Material[] FLAG = {Material.RED_BANNER, Material.ORANGE_BANNER, Material.YELLOW_BANNER, Material.LIME_BANNER, Material.CYAN_BANNER, Material.BLUE_BANNER, Material.PINK_BANNER, Material.WHITE_BANNER};
    private final SquareStar pl; private final SvLife life; private final File file; private final Map<String, Zem> lands = new LinkedHashMap<>(); private final Map<UUID, Zem> by = new HashMap<>(); private final Map<UUID, Object[]> inv = new HashMap<>();
    Kral(SquareStar pl, SvLife life) { I = this; this.pl = pl; this.life = life; file = new File(pl.getDataFolder(), "kralovstvi.yml"); load(); Bukkit.getPluginManager().registerEvents(this, pl); }

    private void load() {
        if (!file.exists()) return; var y = YamlConfiguration.loadConfiguration(file); for (String k : y.getKeys(false)) try { Zem z = new Zem(); z.id = k; z.name = y.getString(k + ".nazev", "Království"); z.color = Math.floorMod(y.getInt(k + ".barva"), 8); z.lvl = Math.max(1, Math.min(4, y.getInt(k + ".uroven", 1))); z.bank = y.getInt(k + ".pokladna"); z.king = UUID.fromString(y.getString(k + ".kral", ""));
            for (String s : y.getStringList(k + ".obcane")) z.all.add(UUID.fromString(s)); for (String s : y.getStringList(k + ".rytiri")) z.knights.add(UUID.fromString(s)); for (String s : y.getStringList(k + ".zavrene")) z.closed.add(UUID.fromString(s)); lands.put(k, z); for (UUID u : z.all) by.put(u, z); } catch (Exception e) { pl.getLogger().warning("kralovstvi.yml " + k + ": " + e.getMessage()); }
    }
    private void save() {
        var y = new YamlConfiguration(); for (Zem z : lands.values()) { y.set(z.id + ".nazev", z.name); y.set(z.id + ".barva", z.color); y.set(z.id + ".uroven", z.lvl); y.set(z.id + ".pokladna", z.bank); y.set(z.id + ".kral", z.king.toString()); y.set(z.id + ".obcane", str(z.all)); y.set(z.id + ".rytiri", str(z.knights)); y.set(z.id + ".zavrene", str(z.closed)); }
        try { y.save(file); } catch (Exception e) { pl.getLogger().warning("kralovstvi.yml: " + e.getMessage()); }
    }
    private static List<String> str(Set<UUID> s) { return s.stream().map(UUID::toString).toList(); }

    // ---------------- co z království používá rezidence ----------------
    static Zem of(UUID u) { return I == null ? null : I.by.get(u); }
    static boolean same(UUID a, UUID b) { Zem z = of(a); return z != null && z == of(b); }
    /** smí u stavět na pozemku majitele o? (stejné království a majitel svůj pozemek sdílí) */
    static boolean shares(UUID o, UUID u) { Zem z = of(o); return z != null && z == of(u) && !z.closed.contains(o); }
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
        Zem z = new Zem(); z.id = UUID.randomUUID().toString().substring(0, 8); z.name = n; z.king = p.getUniqueId(); z.all.add(z.king); z.color = lands.size() % 7; lands.put(z.id, z); by.put(z.king, z); save();
        for (Player o : Bukkit.getOnlinePlayers()) if (SvSurvival.is(o.getWorld())) { U.msg(o, "&6👑 " + p.getName() + " &7založil království " + CODE[z.color] + "&l" + n + "&7!"); o.playSound(o, Sound.EVENT_RAID_HORN, 3, 1.2f); } U.title(p, "&6&l👑 " + n, "&7Jsi král! Pozvi kamarády."); p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, .6, .9, .6, .2); Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) menu(p); }, 40);
    }
    private boolean boss(Zem z, Player p) { return z != null && z.king.equals(p.getUniqueId()); }
    private boolean may(Zem z, Player p) { return boss(z, p) || z != null && z.knights.contains(p.getUniqueId()); }
    private void invite(Player p, Player o) {
        Zem z = of(p.getUniqueId()); if (z == null) { U.msg(p, "&cNemáš království. &e/kralovstvi"); return; } if (!may(z, p)) { U.msg(p, "&cZvát smí jen král a rytíři."); return; } if (o == p) return; if (of(o.getUniqueId()) != null) { U.msg(p, "&c" + o.getName() + " už v nějakém království je."); return; }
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
    private void out(Zem z, UUID u) { z.all.remove(u); z.knights.remove(u); z.closed.remove(u); by.remove(u); save(); }
    private void end(Zem z) { say(z, "&c👑 Království " + z.name + " zaniklo. Rezidence zůstávají majitelům."); for (UUID u : z.all) by.remove(u); lands.remove(z.id); save(); }
    private static String name(UUID u) { String n = Bukkit.getOfflinePlayer(u).getName(); return n == null ? "?" : n; }
    private int chunks(Zem z) { int n = 0; for (UUID u : z.all) { var t = life.plotOf(u); if (t != null) n += t.chunks().size(); } return n; }

    // ---------------- menu ----------------
    static final class Okno implements InventoryHolder { Inventory inv; final Map<Integer, java.util.function.Consumer<ClickType>> act = new HashMap<>(); @Override public Inventory getInventory() { return inv; } }
    private Okno box(Player p, String t) { Okno h = new Okno(); h.inv = Bukkit.createInventory(h, 54, U.c(Lang.t(p, t))); ItemStack n = Nabytek.icon("tile_blank", " "); var m = n.getItemMeta(); m.setHideTooltip(true); n.setItemMeta(m); for (int i = 0; i < 54; i++) h.inv.setItem(i, n); h.inv.setItem(53, Gui.closeButton()); return h; }
    private static void set(Okno h, int s, ItemStack it, Runnable r) { h.inv.setItem(s, it); if (r != null) h.act.put(s, c -> r.run()); }
    @EventHandler public void click(InventoryClickEvent e) { if (!(e.getView().getTopInventory().getHolder() instanceof Okno h) || !(e.getWhoClicked() instanceof Player p)) return; e.setCancelled(true); if (e.getClick() == ClickType.DOUBLE_CLICK || e.getClickedInventory() != h.inv) return; var r = h.act.get(e.getRawSlot()); if (r != null) { p.playSound(p, Sound.UI_BUTTON_CLICK, .5f, 1.2f); r.accept(e.getClick()); } }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof Okno) e.setCancelled(true); }
    private void menu(Player p) {
        UUID me = p.getUniqueId(); Zem z = of(me); if (z == null) { start(p); return; } boolean king = boss(z, p); Okno h = box(p, "&8👑 " + z.name); String c = CODE[z.color];
        h.inv.setItem(4, U.item(FLAG[z.color], 1, c + "&l" + z.name, "&7Úroveň: &f" + RANK[z.lvl] + " &8(" + z.lvl + "/4)", "&7Král: &6" + name(z.king), "&7Občané: &f" + z.all.size() + " &7/ " + SIZE[z.lvl], "&7Území: &f" + chunks(z) + " chunků"));
        int s = 9; for (UUID u : z.all) { if (s > 35) break; Player on = Bukkit.getPlayer(u); var t = life.plotOf(u); ItemStack it = new ItemStack(Material.PLAYER_HEAD); var m = (SkullMeta) it.getItemMeta(); m.setOwningPlayer(Bukkit.getOfflinePlayer(u)); boolean k = z.king.equals(u), r = z.knights.contains(u); m.displayName(ni(U.c((k ? "&6👑 " : r ? "&b⚔ " : "&f") + name(u))));
            List<Component> l = new ArrayList<>(List.of(ni(U.c("&7" + (k ? "Král" : r ? "Rytíř &8(smí zvát)" : "Občan") + (on != null ? " &a● online" : " &8● offline"))), ni(U.c("&7Pozemek: &f" + (t == null ? "žádný" : t.chunks().size() + " chunků") + (z.closed.contains(u) ? " &c🔒 nesdílí" : " &a🔓 sdílí"))), Component.empty())); if (t != null) l.add(ni(U.c("&eKlik &7= teleport na jeho rezidenci"))); if (king && !k) { l.add(ni(U.c("&bPravý klik &7= " + (r ? "odebrat rytíře" : "povýšit na rytíře")))); l.add(ni(U.c("&cShift + pravý &7= vyhodit"))); l.add(ni(U.c("&6Shift + levý &7= předat korunu"))); } m.lore(l); it.setItemMeta(m); h.inv.setItem(s, it);
            h.act.put(s, q -> { if (of(me) != z || !z.all.contains(u)) { menu(p); return; } if (boss(z, p) && !u.equals(me) && q == ClickType.SHIFT_RIGHT) { sure(p, "&cVyhodit " + name(u) + "?", () -> { if (boss(z, p) && z.all.contains(u) && !z.king.equals(u)) { say(z, "&c👑 " + name(u) + " už není v království."); out(z, u); } menu(p); }); return; }
                if (boss(z, p) && !u.equals(me) && q == ClickType.SHIFT_LEFT) { sure(p, "&6Předat korunu hráči " + name(u) + "?", () -> { if (boss(z, p) && z.all.contains(u)) { z.king = u; z.knights.remove(u); z.knights.add(me); save(); say(z, "&6👑 Novým králem je &f" + name(u) + "&6!"); } menu(p); }); return; }
                if (boss(z, p) && !u.equals(me) && q == ClickType.RIGHT) { if (!z.knights.remove(u)) { z.knights.add(u); say(z, "&b⚔ " + name(u) + " je teď rytíř království!"); } save(); menu(p); return; } if (q == ClickType.LEFT) visit(p, u); }); s++; }
        set(h, 37, U.item(Material.GOLD_INGOT, 1, "&6&lPokladna: " + z.bank + " " + Coins.ICON, "&7Platí se z ní úrovně království", "", "&eKlik &7= vložit 100", "&eShift + klik &7= vložit 1000"), null); h.act.put(37, q -> { if (of(me) != z) return; int n = q.isShiftClick() ? 1000 : 100; if (!pl.coins.pay(p, n)) return; z.bank += n; save(); if (n >= 1000) say(z, "&6" + p.getName() + " vložil do pokladny " + n + " " + Coins.ICON); p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1, 1.2f); menu(p); });
        if (z.lvl < 4) { int cost = UP[z.lvl]; set(h, 38, U.item(Material.NETHER_STAR, 1, "&d&lPovýšit na: " + RANK[z.lvl + 1], "&7Občanů: &f" + SIZE[z.lvl] + " → &a" + SIZE[z.lvl + 1], "&7Chunků navíc pro každého: &f" + LAND[z.lvl] + " → &a" + LAND[z.lvl + 1], "", (z.bank >= cost ? "&a✔ " : "&c✘ ") + "&fPokladna " + z.bank + " / " + cost + " " + Coins.ICON, king ? "&eKlikni a povyš" : "&7Povýšit může jen král"), () -> { if (!boss(z, p) || z.lvl >= 4) return; if (z.bank < cost || cost != UP[z.lvl]) { U.msg(p, "&cV pokladně není dost mincí."); return; } z.bank -= cost; z.lvl++; save(); for (UUID u : z.all) { Player o = Bukkit.getPlayer(u); if (o != null) { U.title(o, CODE[z.color] + "&l" + z.name, "&7Jsme &6" + RANK[z.lvl] + "&7!"); o.playSound(o, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1); } } menu(p); }); }
        else h.inv.setItem(38, U.item(Material.NETHER_STAR, 1, "&d&lŘíše", "&7Nejvyšší úroveň!"));
        boolean shut = z.closed.contains(me); set(h, 40, U.item(shut ? Material.IRON_DOOR : Material.OAK_DOOR, 1, "&e&lMůj pozemek: " + (shut ? "&czavřený" : "&asdílený"), shut ? "&7Občané u tebe stavět nemohou" : "&7Občané u tebe smějí stavět a otevírat truhly", "&eKlikni a přepni"), () -> { if (of(me) != z) return; if (!z.closed.remove(me)) z.closed.add(me); save(); menu(p); });
        set(h, 41, U.item(Material.WRITABLE_BOOK, 1, "&a&lPozvat hráče", may(z, p) ? "&eKlikni a napiš jméno" : "&7Zvát smí jen král a rytíři"), () -> { if (!may(z, p)) return; p.closeInventory(); ask(p, "&a👑 Pozvat do království", "&7Hráč musí být online a mít rezidenci.", "Jméno hráče", "", n -> { Player o = Bukkit.getPlayerExact(n); if (o == null) U.msg(p, "&cHráč " + n + " není online."); else invite(p, o); }); });
        if (king) { set(h, 42, U.item(FLAG[z.color], 1, "&f&lBarva: " + c + CNAME[z.color], "&7Barví hranice celého území", "&eKlikni a změň"), () -> { if (!boss(z, p)) return; z.color = (z.color + 1) % 8; save(); menu(p); }); set(h, 43, U.item(Material.NAME_TAG, 1, "&f&lPřejmenovat"), () -> { p.closeInventory(); ask(p, "&6👑 Přejmenovat", "&7Nový název království", "Název", z.name, n -> { if (!boss(z, p)) return; String b = bad(n, z); if (b != null) { U.msg(p, b); return; } z.name = n; save(); say(z, "&6👑 Království se teď jmenuje &f" + n); }); }); }
        set(h, 49, U.item(Material.MAP, 1, "&e🏆 Žebříček království"), () -> top(p));
        set(h, 45, U.item(Material.BARRIER, 1, king ? "&cZrušit království" : "&cOdejít z království", "&7Rezidence ti zůstane"), () -> sure(p, king ? "&cOpravdu zrušit království?" : "&cOpravdu odejít?", () -> { if (of(me) != z) return; if (boss(z, p)) end(z); else { out(z, me); say(z, "&7" + p.getName() + " odešel z království."); U.msg(p, "&7Odešel jsi z království."); } p.closeInventory(); }));
        p.openInventory(h.inv);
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
