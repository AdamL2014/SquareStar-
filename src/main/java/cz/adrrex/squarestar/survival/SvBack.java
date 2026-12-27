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
 * Slot je v inventáři (E) v okénku pro výsledek výroby, když se zrovna nic nevyrábí. Na zádech je vidět 3D batoh.
 */
public final class SvBack implements Listener {
    private static final NamespacedKey KEY = U.key("sv_back");
    private final SquareStar pl; private final Map<UUID, ItemDisplay> shown = new HashMap<>();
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
    public static void open(Player p) {
        SvExtras.flushPack(p); if (!SvSurvival.is(p.getWorld())) { U.bar(p, "&cBatoh jde otevřít jen v survivalu."); return; }
        ItemStack it = worn(p);
        if (it != null) { SvExtras.openPack(p, it, SvExtras.WORN); return; }
        for (int i = 0; i < 36; i++) { ItemStack x = p.getInventory().getItem(i); if (SvItems.is(x, "backpack")) { SvExtras.openPack(p, x, i); return; } }
        U.bar(p, "&cNemáš batoh.");
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void key(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer(); if (!p.isSneaking() || !SvSurvival.is(p.getWorld()) || !has(p)) return;
        e.setCancelled(true); open(p);
    }

    // ---------- slot v inventáři ----------
    private static boolean free(Player p) { return SvSurvival.is(p.getWorld()) && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) && !Ranks.bedrock(p); }
    private static ItemStack icon(Player p) {
        boolean on = has(p); ItemStack it = on ? U.item(Material.PAPER, 1, "&6🎒 Batoh na zádech", "&eKlik &7= otevřít", "&eShift + klik &7= sundat", "&8Nebo Shift + F") : U.item(Material.PAPER, 1, "&f🎒 Slot na záda", "&7Polož sem batoh.", "&7Hrudník zůstane volný na &felytru");
        var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", on ? "batoh_zada" : "slot_zada")); it.setItemMeta(m); return U.tag(it, "ss_back", on ? "on" : "off");
    }
    private static boolean empty(CraftingInventory c) { for (ItemStack it : c.getMatrix()) if (it != null && !it.getType().isAir()) return false; return true; }
    private void icons() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getType() != InventoryType.CRAFTING || !(p.getOpenInventory().getTopInventory() instanceof CraftingInventory c)) continue;
            String is = U.tagOf(c.getResult(), "ss_back");
            if (!free(p)) { if (is != null) c.setResult(null); continue; }
            if (empty(c) && !(has(p) ? "on" : "off").equals(is)) c.setResult(icon(p));
        }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (U.tagOf(e.getCursor(), "ss_back") != null) { e.setCancelled(true); e.getView().setCursor(null); return; }           // ikonka se nikdy nesmí dostat ven
        if (e.getRawSlot() != 0 || e.getView().getType() != InventoryType.CRAFTING || U.tagOf(e.getCurrentItem(), "ss_back") == null) return;
        e.setCancelled(true); if (!free(p)) return;
        ItemStack cur = e.getCursor().clone(); boolean off = e.isShiftClick() || e.isRightClick();
        Bukkit.getScheduler().runTask(pl, () -> {
            if (!p.isOnline() || p.isDead() || !free(p)) return;
            ItemStack now = p.getItemOnCursor();
            if (SvItems.is(cur, "backpack") && now.isSimilar(cur)) {                                                                  // nasadit (nebo vyměnit)
                ItemStack old = worn(p), one = now.asOne(); if (now.getAmount() > 1 && old != null) return;
                ItemStack rest = now.getAmount() > 1 ? now.asQuantity(now.getAmount() - 1) : old; wear(p, one); p.setItemOnCursor(rest); rustle(p, 1);
            } else if (!now.getType().isAir()) U.bar(p, "&cNa záda patří jen batoh.");
            else if (has(p) && off) { if (p.getInventory().firstEmpty() < 0) { U.bar(p, "&cMáš plný inventář."); return; } p.getInventory().addItem(worn(p)); wear(p, null); rustle(p, 0.8f); }
            else if (has(p)) { open(p); return; }
            else U.bar(p, "&7Vezmi batoh a polož ho sem.");
            if (p.getOpenInventory().getTopInventory() instanceof CraftingInventory c && empty(c)) c.setResult(icon(p));
            p.updateInventory();
        });
    }

    // ---------- 3D batoh na zádech ----------
    private static boolean visible(Player p) { return SvSurvival.is(p.getWorld()) && has(p) && p.getGameMode() != GameMode.SPECTATOR && !p.isInvisible() && !p.isDead() && !p.isGliding() && !p.isSwimming() && !p.isSleeping() && !p.isRiptiding(); }
    private void follow() {
        shown.entrySet().removeIf(e -> { Player p = Bukkit.getPlayer(e.getKey()); if (p != null && visible(p) && e.getValue().isValid() && e.getValue().getWorld() == p.getWorld()) return false; e.getValue().remove(); return true; });
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!SvSurvival.is(p.getWorld()) || !visible(p)) continue;
            var sc = p.getAttribute(org.bukkit.attribute.Attribute.SCALE); float s = sc == null ? 1 : (float) sc.getValue(); boolean sn = p.isSneaking();
            ItemStack ch = p.getInventory().getChestplate(); boolean wings = ch != null && ch.getType() == Material.ELYTRA, arm = ch != null && !ch.getType().isAir();
            Location l = p.getLocation(); l.setYaw(p.getBodyYaw()); l.setPitch(0); ItemDisplay d = shown.get(p.getUniqueId());
            if (d == null) { ItemStack it = new ItemStack(Material.PAPER); var m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "batoh_zada")); it.setItemMeta(m);
                d = l.getWorld().spawn(l, ItemDisplay.class, x -> { x.setItemStack(it); x.setPersistent(false); x.addScoreboardTag("ss_back"); x.setTeleportDuration(1); x.setInterpolationDuration(2); x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); }); shown.put(p.getUniqueId(), d); }
            // batoh leží na zádech; přes elytru nebo brnění kousek dál od těla
            Vector3f at = new Vector3f(0, (sn ? 0.98f : 1.12f) * s, -(wings ? 0.42f : arm ? 0.33f : 0.28f) * s - (sn ? 0.02f * s : 0));
            Transformation t = new Transformation(at, new Quaternionf().rotateX(sn ? 0.5f : 0).rotateY((float) Math.PI), new Vector3f(0.82f * s), new Quaternionf());
            if (!t.equals(d.getTransformation())) { d.setInterpolationDelay(0); d.setTransformation(t); }
            Location o = d.getLocation(); if (o.distanceSquared(l) > 1e-6 || Math.abs(o.getYaw() - l.getYaw()) > 0.5) d.teleport(l);
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { ItemDisplay d = shown.remove(e.getPlayer().getUniqueId()); if (d != null) d.remove(); }
}
