package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Slot na záda navíc: nasazený batoh je uložený u hráče (ne v inventáři), takže hrudník zůstane volný pro brnění nebo elytru.
 * Nový slot jde do obyčejného inventáře (E) přidat jen módem, proto má výstroj vlastní okno: Shift + F nebo /batoh. Na zádech je vidět 3D batoh.
 */
public final class SvBack implements Listener {
    private static final NamespacedKey KEY = U.key("sv_back");
    private final SquareStar pl; private final Map<UUID, Shown> shown = new HashMap<>();
    SvBack(SquareStar pl) {
        this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl);
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains("ss_back")) e.remove();
        Bukkit.getScheduler().runTaskTimer(pl, this::follow, 20, 1); Bukkit.getScheduler().runTaskTimer(pl, this::icons, 20, 5);
    }

    // ---------- uložení ----------
    public static ItemStack worn(Player p) { byte[] b = p.getPersistentDataContainer().get(KEY, PersistentDataType.BYTE_ARRAY); try { return b == null ? null : ItemStack.deserializeBytes(b); } catch (Exception e) { return null; } }
    static void wear(Player p, ItemStack it) { if (it == null || it.getType().isAir()) p.getPersistentDataContainer().remove(KEY); else p.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE_ARRAY, it.serializeAsBytes()); }
    static boolean has(Player p) { return p.getPersistentDataContainer().has(KEY); }
    private static void rustle(Player p, float pitch) { p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1, pitch); }

    /** nasadí batoh z ruky; co měl na zádech, dostane do ruky */
    void fromHand(Player p) {
        ItemStack it = p.getInventory().getItemInMainHand(); if (!SvItems.is(it, "backpack")) return;
        ItemStack old = worn(p); wear(p, it); p.getInventory().setItemInMainHand(old); rustle(p, 1); U.bar(p, "&a🎒 Batoh máš na zádech &7(otevřeš ho &eShift + F&7)");
    }
    /** sundá batoh do inventáře; když není místo, položí ho hráči k nohám. Věci uvnitř zůstanou v batohu. */
    static boolean takeOff(Player p) {
        ItemStack old = worn(p); if (old == null) { U.msg(p, "&7Žádný batoh na zádech nemáš."); return false; }
        wear(p, null); boolean full = false; for (ItemStack x : p.getInventory().addItem(old).values()) { full = true; Item i = p.getWorld().dropItem(p.getLocation(), x); i.setOwner(p.getUniqueId()); i.setPickupDelay(20); i.setUnlimitedLifetime(true); }
        rustle(p, .8f); U.msg(p, full ? "&eMáš plný inventář, batoh leží u tebe na zemi." : "&aBatoh jsi sundal. &7Je v inventáři."); return true;
    }
    /** /batoh sundat */
    public static void command(Player p, String[] a) {
        if (a.length == 0 || !(a[0].equalsIgnoreCase("sundat") || a[0].equalsIgnoreCase("off"))) { open(p); return; }
        if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&cBatoh jde otevřít jen v survivalu."); return; } if (p.getOpenInventory().getTopInventory().getHolder() instanceof Wear) p.closeInventory(); takeOff(p);
    }
    /** okno výbavy: brnění, druhá ruka, slot na záda navíc a pod tím rovnou obsah nasazeného batohu */
    static final class Wear implements InventoryHolder { Inventory inv; boolean pack; @Override public Inventory getInventory() { return inv; } }
    static final int BACK = 7, OFF = 8, FROM = 18, SIZE = 45; private static final int[] GEAR = {0, 1, 2, 3, 5};
    private static final EquipmentSlot[] EQ = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFF_HAND};
    private static final String[] PIC = {"slot_helma", "slot_hrud", "slot_kalhoty", "slot_boty", "slot_stit"}, NAME = {"&fHelma", "&fHrudník &7nebo &felytra", "&fKalhoty", "&fBoty", "&fDruhá ruka"};
    public static void open(Player p) {
        SvExtras.flushPack(p); if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&cBatoh jde otevřít jen v survivalu."); return; }
        Wear h = new Wear(); h.inv = Bukkit.createInventory(h, SIZE, U.c(Lang.t(p, "&8🎒 Výbava a batoh"))); gear(p, h); contents(p, h);
        p.openInventory(h.inv); rustle(p, 1);
    }
    private static ItemStack mark(Player p, String model, String name, String... lore) {
        ItemStack it = U.item(Material.PAPER, 1, name, lore); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", model)); if (name.isBlank()) m.setHideTooltip(true); it.setItemMeta(m); return U.tag(Lang.item(p, it), "ss_back", "x");
    }
    /** horní řada ukazuje vždycky skutečnou výstroj hráče (klik ji mění přímo na něm) */
    private static void gear(Player p, Wear h) {
        for (int i = 0; i < 9; i++) h.inv.setItem(i, null);
        for (int i = 0; i < GEAR.length; i++) { ItemStack it = p.getInventory().getItem(EQ[i]); set(h.inv, GEAR[i], it == null || it.getType().isAir() ? mark(p, PIC[i], NAME[i]) : it); }
        ItemStack b = worn(p); set(h.inv, BACK, b != null ? b : mark(p, "slot_zada", "&f🎒 Slot na záda", "&7Polož sem batoh.", "&7Hrudník zůstane volný na &felytru"));
        set(h.inv, OFF, b == null ? mark(p, "tile_blank", " ") : mark(p, "icon_close", "&c&l✖ Sundat batoh", "&7Klikni a batoh se vrátí do inventáře.", "&7Věci v něm zůstanou."));
        for (int i : new int[]{4, 6, 9, 10, 11, 12, 13, 14, 15, 16, 17}) set(h.inv, i, mark(p, "tile_blank", " "));
    }
    private static void set(Inventory v, int i, ItemStack it) { if (!it.equals(v.getItem(i))) v.setItem(i, it); }
    /** spodní tři řady = obsah nasazeného batohu; bez batohu jsou zamčené */
    private static void contents(Player p, Wear h) {
        ItemStack b = worn(p); h.pack = b != null; ItemStack[] c = new ItemStack[27];
        if (b != null) { byte[] d = b.getItemMeta().getPersistentDataContainer().get(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY); if (d != null) try { ItemStack[] x = ItemStack.deserializeItemsFromBytes(d); System.arraycopy(x, 0, c, 0, Math.min(27, x.length)); } catch (Exception ignored) { } }
        for (int i = 0; i < 27; i++) h.inv.setItem(FROM + i, b == null ? mark(p, "slot_zamek", "&8Nejdřív si nasaď batoh") : c[i]);
    }
    static void save(Player p, Wear h) {
        ItemStack b = worn(p); if (!h.pack || b == null) return; ItemStack[] c = new ItemStack[27];
        for (int i = 0; i < 27; i++) { ItemStack it = h.inv.getItem(FROM + i); c[i] = U.tagOf(it, "ss_back") != null ? null : it; }
        var m = b.getItemMeta(); m.getPersistentDataContainer().set(U.key("sv_pack"), PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(c)); b.setItemMeta(m); wear(p, b);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void key(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer(); if (!p.isSneaking() || !SvSurvival.is(p.getWorld()) || p.getGameMode() == GameMode.SPECTATOR) return;
        e.setCancelled(true); open(p);
    }
    private static boolean air(ItemStack it) { return it == null || it.getType().isAir(); }
    private static boolean fits(ItemStack it, EquipmentSlot s) {
        if (s == EquipmentSlot.OFF_HAND) return true; var q = it.getData(io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE); return q != null && q.slot() == s;
    }
    private static boolean bound(ItemStack it) { return !air(it) && it.containsEnchantment(org.bukkit.enchantments.Enchantment.BINDING_CURSE); }

    @EventHandler(priority = EventPriority.LOWEST) public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (U.tagOf(e.getCursor(), "ss_back") != null) { e.setCancelled(true); e.getView().setCursor(null); return; }           // obrázek slotu se nikdy nesmí dostat ven
        if (!(e.getView().getTopInventory().getHolder() instanceof Wear h)) return;
        int s = e.getRawSlot(); boolean top = s >= 0 && s < SIZE;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) { e.setCancelled(true); return; }
        if (top && s < FROM) { e.setCancelled(true); if (s == OFF || s == BACK && (e.getClick() == ClickType.DROP || e.getClick() == ClickType.CONTROL_DROP || e.getClick() == ClickType.NUMBER_KEY || e.getClick() == ClickType.SWAP_OFFHAND)) { save(p, h); if (takeOff(p)) { gear(p, h); contents(p, h); } } else if (e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT || e.isShiftClick()) { save(p, h); equip(p, h, s, e.isShiftClick()); } return; }
        if (top && !h.pack) { e.setCancelled(true); return; }
        if (!top && e.isShiftClick() && e.getClickedInventory() != null) {                                                        // Shift + klik dole: batoh na záda, brnění na sebe, ostatní do batohu
            e.setCancelled(true); ItemStack it = e.getCurrentItem(); if (air(it)) return; int slot = e.getSlot(); save(p, h);
            if (SvItems.is(it, "backpack")) { if (has(p)) return; wear(p, it.asOne()); take(p, slot, it, 1); rustle(p, 1); gear(p, h); contents(p, h); return; }
            for (int i = 0; i < 4; i++) if (fits(it, EQ[i]) && air(p.getInventory().getItem(EQ[i]))) { p.getInventory().setItem(EQ[i], it.asOne()); take(p, slot, it, 1); gear(p, h); return; }
            if (!h.pack || kit(it)) return; take(p, slot, it, store(h, it.clone())); save(p, h); return;
        }
        Bukkit.getScheduler().runTask(pl, () -> { if (p.getOpenInventory().getTopInventory() == h.inv) save(p, h); });
    }
    private static boolean kit(ItemStack it) { for (String id : new String[]{"home", "backpack", "recipes", "emotes", "music", "mobil"}) if (SvItems.is(it, id)) return true; return false; }
    private static void take(Player p, int slot, ItemStack it, int n) { p.getInventory().setItem(slot, it.getAmount() <= n ? null : it.asQuantity(it.getAmount() - n)); }
    /** uloží do batohu a vrátí, kolik kusů se vešlo */
    private static int store(Wear h, ItemStack it) {
        int all = it.getAmount(), left = all;
        for (int i = FROM; i < SIZE && left > 0; i++) { ItemStack x = h.inv.getItem(i); if (air(x) || !x.isSimilar(it)) continue; int n = Math.min(left, x.getMaxStackSize() - x.getAmount()); if (n > 0) { h.inv.setItem(i, x.asQuantity(x.getAmount() + n)); left -= n; } }
        for (int i = FROM; i < SIZE && left > 0; i++) if (air(h.inv.getItem(i))) { int n = Math.min(left, it.getMaxStackSize()); h.inv.setItem(i, it.asQuantity(n)); left -= n; }
        return all - left;
    }
    /** klik na slot výstroje: prohodí věc na kurzoru s tím, co má hráč opravdu na sobě */
    private void equip(Player p, Wear h, int s, boolean shift) {
        ItemStack cur = p.getItemOnCursor(); int g = -1; for (int i = 0; i < GEAR.length; i++) if (GEAR[i] == s) g = i;
        if (s == BACK) {
            ItemStack old = worn(p);
            if (shift) { if (old == null) return; takeOff(p); }
            else if (air(cur)) { if (old == null) { U.bar(p, "&7Vezmi batoh a polož ho sem."); return; } wear(p, null); p.setItemOnCursor(old); }
            else { if (!SvItems.is(cur, "backpack")) { U.bar(p, "&cNa záda patří jen batoh."); return; } if (cur.getAmount() > 1 && old != null) return; wear(p, cur.asOne()); p.setItemOnCursor(cur.getAmount() > 1 ? cur.asQuantity(cur.getAmount() - 1) : old); }
            rustle(p, 1); contents(p, h);
        } else if (g >= 0) {
            ItemStack old = p.getInventory().getItem(EQ[g]); if (bound(old)) return;
            if (shift) { if (air(old)) return; if (p.getInventory().firstEmpty() < 0) { U.bar(p, "&cMáš plný inventář."); return; } p.getInventory().setItem(EQ[g], null); p.getInventory().addItem(old); }
            else if (air(cur)) { if (air(old)) return; p.getInventory().setItem(EQ[g], null); p.setItemOnCursor(old); }
            else { if (!fits(cur, EQ[g])) return; boolean one = EQ[g] != EquipmentSlot.OFF_HAND; if (one && cur.getAmount() > 1 && !air(old)) return;
                p.getInventory().setItem(EQ[g], one ? cur.asOne() : cur); p.setItemOnCursor(one && cur.getAmount() > 1 ? cur.asQuantity(cur.getAmount() - 1) : old); }
        } else return;
        gear(p, h); p.updateInventory();
    }
    @EventHandler(priority = EventPriority.LOWEST) public void drag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Wear h) || !(e.getWhoClicked() instanceof Player p)) return;
        for (int s : e.getRawSlots()) if (s < FROM || s < SIZE && !h.pack) { e.setCancelled(true); return; }
        Bukkit.getScheduler().runTask(pl, () -> { if (p.getOpenInventory().getTopInventory() == h.inv) save(p, h); });
    }
    @EventHandler public void close(InventoryCloseEvent e) { if (e.getInventory().getHolder() instanceof Wear h && e.getPlayer() instanceof Player p) save(p, h); }
    /** opotřebení brnění a podobné změny se v okně ukážou samy */
    private void icons() { for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder() instanceof Wear h) gear(p, h); }

    // ---------- 3D batoh na zádech ----------
    /** batoh má na hlavě neviditelný stojan, který „jede“ na hráči: natočení živého pasažéra bere klient rovnou z těla hráče, takže se batoh při otáčení nezpozdí; jmenovka navíc, protože Minecraft ji hráči s „pasažérem“ schová */
    private record Shown(ArmorStand pack, TextDisplay name, String[] look) { void remove() { pack.remove(); name.remove(); } boolean ok(Player p) { return pack.isValid() && name.isValid() && p.equals(pack.getVehicle()) && p.equals(name.getVehicle()); } }
    private static boolean visible(Player p) { return SvSurvival.is(p.getWorld()) && has(p) && p.getGameMode() != GameMode.SPECTATOR && !p.isInvisible() && !p.isDead() && !p.isGliding() && !p.isSwimming() && !p.isSleeping() && !p.isRiptiding(); }
    private void drop(Player p) { Shown s = shown.remove(p.getUniqueId()); if (s != null) s.remove(); }
    public static net.kyori.adventure.text.Component tag(Player p) { var t = p.getScoreboard().getEntryTeam(p.getName()); var n = net.kyori.adventure.text.Component.text(p.getName()); return t == null ? n : t.prefix().append(n.color(t.hasColor() ? t.color() : null)).append(t.suffix()); }
    private void follow() {
        shown.entrySet().removeIf(e -> { Player p = Bukkit.getPlayer(e.getKey()); if (p != null && visible(p) && e.getValue().ok(p)) return false; e.getValue().remove(); return true; });
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!SvSurvival.is(p.getWorld()) || !visible(p) || p.getTicksLived() < 20) continue;
            Shown s = shown.get(p.getUniqueId()); if (s == null) { if (hold.getOrDefault(p.getUniqueId(), 0) > Bukkit.getCurrentTick()) continue; s = spawn(p); if (s == null) continue; }
            var sc = p.getAttribute(org.bukkit.attribute.Attribute.SCALE); double k = sc == null ? 1 : sc.getValue(); var own = s.pack.getAttribute(org.bukkit.attribute.Attribute.SCALE); if (own != null && own.getBaseValue() != k) own.setBaseValue(k);
            ItemStack ch = p.getInventory().getChestplate(); boolean sn = p.isSneaking(); String look = "batoh_zada_" + (air(ch) ? 0 : ch.getType() == Material.ELYTRA ? 2 : 1) + (sn ? "s" : "");   // přes elytru nebo brnění kousek dál od těla
            if (!look.equals(s.look[0])) { s.look[0] = look; s.pack.getEquipment().setHelmet(pack(look), true); }
            float yaw = p.getBodyYaw(); if (Math.abs(Location.normalizeYaw(s.pack.getLocation().getYaw() - yaw)) > 4) s.pack.setRotation(yaw, 0);
            if (Bukkit.getCurrentTick() % 40 == 0) s.name.text(tag(p)); if (s.name.isSeeThrough() == sn) s.name.setSeeThrough(!sn);
        }
    }
    private static ItemStack pack(String look) { ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", look)); it.setItemMeta(m); return it; }
    private Shown spawn(Player p) {
        Location l = p.getLocation(); l.setPitch(0); l.setYaw(p.getBodyYaw());
        ArmorStand d = l.getWorld().spawn(l, ArmorStand.class, x -> { x.setInvisible(true); x.setMarker(true); x.setGravity(false); x.setInvulnerable(true); x.setBasePlate(false); x.setSilent(true); x.setCanTick(false); x.setPersistent(false); x.addScoreboardTag("ss_back"); x.setDisabledSlots(EquipmentSlot.values()); });
        TextDisplay n = l.getWorld().spawn(l, TextDisplay.class, x -> { x.text(tag(p)); x.setPersistent(false); x.addScoreboardTag("ss_back"); x.setBillboard(Display.Billboard.CENTER); x.setSeeThrough(true); x.setShadowed(false);
            x.setTransformation(new Transformation(new Vector3f(0, 0.28f, 0), new Quaternionf(), new Vector3f(1), new Quaternionf())); });
        p.hideEntity(pl, n); Shown s = new Shown(d, n, new String[1]);                                                                            // vlastní jmenovku hráč nevidí
        if (!p.addPassenger(d) || !p.addPassenger(n)) { s.remove(); return null; }
        shown.put(p.getUniqueId(), s); return s;
    }
    /** před teleportem batoh na chvilku sundat, aby teleport nic nebrzdilo; po příchodu se hned vrátí */
    private final Map<UUID, Integer> hold = new HashMap<>();
    @EventHandler(priority = EventPriority.LOWEST) public void tp(PlayerTeleportEvent e) { drop(e.getPlayer()); hold.put(e.getPlayer().getUniqueId(), Bukkit.getCurrentTick() + 3); }
    @EventHandler public void quit(PlayerQuitEvent e) { drop(e.getPlayer()); hold.remove(e.getPlayer().getUniqueId()); }
}
