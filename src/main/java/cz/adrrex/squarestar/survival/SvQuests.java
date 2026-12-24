package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * QuestChallenger: tulák, který se spawnuje a chodí po survivalu. Klik = 3 questy. Kdo si quest vezme, Challenger je jeho
 * (nezmizí, moby ho napadají – musí se chránit). Za quest mince (+ předměty od lvl 3), po splnění všech 3 postoupí o level.
 * Stav je v datech hráče: qc_ent, qc_lvl, qc_set ("TYP:CÍL:POČET;…"), qc_done (bity), qc_act (index), qc_prog.
 */
public class SvQuests implements Listener {
    private static final String TAG = "sv_qc";
    private static final int MAX_LVL = 10;
    private final SquareStar pl;
    private final Random rnd = new Random();

    public SvQuests(SquareStar pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        Bukkit.getScheduler().runTaskTimer(pl, this::spawnTick, 20 * 60, 20 * 300);
        Bukkit.getScheduler().runTaskTimer(pl, this::nameTick, 40, 40);
        Bukkit.getScheduler().runTaskTimer(pl, this::aggroTick, 60, 60);
        Bukkit.getScheduler().runTaskTimer(pl, this::followTick, 20, 10);
    }

    // ---------------- data ----------------
    private static NamespacedKey k(String s) { return U.key(s); }
    private static String gs(Player p, String key) { return p.getPersistentDataContainer().get(k(key), PersistentDataType.STRING); }
    private static int gi(Player p, String key, int def) { return p.getPersistentDataContainer().getOrDefault(k(key), PersistentDataType.INTEGER, def); }
    private static void ss(Player p, String key, String v) { if (v == null) p.getPersistentDataContainer().remove(k(key)); else p.getPersistentDataContainer().set(k(key), PersistentDataType.STRING, v); }
    private static void si(Player p, String key, int v) { p.getPersistentDataContainer().set(k(key), PersistentDataType.INTEGER, v); }
    record Quest(String type, String target, int need) {
        static Quest parse(String s) { String[] a = s.split(":"); return new Quest(a[0], a[1], Integer.parseInt(a[2])); }
        String enc() { return type + ":" + target + ":" + need; }
    }
    private static List<Quest> set(Player p) { String s = gs(p, "qc_set"); List<Quest> l = new ArrayList<>(); if (s != null) for (String x : s.split(";")) if (!x.isEmpty()) l.add(Quest.parse(x)); return l; }
    private static UUID owned(Player p) { String s = gs(p, "qc_ent"); return s == null ? null : UUID.fromString(s); }
    private static UUID ownerOf(Entity e) { String s = e.getPersistentDataContainer().get(k("qc_owner"), PersistentDataType.STRING); return s == null ? null : UUID.fromString(s); }

    // ---------------- questy ----------------
    private static final String[][] KILL = {{"ZOMBIE", "zombíků"}, {"SKELETON", "kostlivců"}, {"SPIDER", "pavouků"}, {"CREEPER", "creeperů"}, {"HUSK", "mumií"}, {"DROWNED", "utopenců"}};
    private static final String[][] MINE = {{"COAL_ORE", "uhelné rudy"}, {"IRON_ORE", "železné rudy"}, {"COPPER_ORE", "měděné rudy"}, {"GOLD_ORE", "zlaté rudy"}, {"REDSTONE_ORE", "redstonové rudy"}, {"LAPIS_ORE", "lapisové rudy"}, {"DIAMOND_ORE", "diamantové rudy"}};
    private static final String[][] BRING = {{"OAK_LOG", "dubových klád"}, {"WHEAT", "pšenice"}, {"BREAD", "chlebů"}, {"COBBLESTONE", "dlažebních kostek"}, {"IRON_INGOT", "železných ingotů"}, {"GOLD_INGOT", "zlatých ingotů"}, {"LEATHER", "kůží"}, {"STRING", "provázků"}, {"BONE", "kostí"}, {"DIAMOND", "diamantů"}};
    private static String label(String[][] t, String id) { for (String[] r : t) if (r[0].equals(id)) return r[1]; return id.toLowerCase(); }
    private Quest roll(int lvl) {
        int kind = rnd.nextInt(3); double m = 1 + (lvl - 1) * 0.35;
        return switch (kind) {
            case 0 -> { String[] r = KILL[rnd.nextInt(Math.min(KILL.length, 2 + lvl))]; yield new Quest("KILL", r[0], (int) Math.ceil(5 * m)); }
            case 1 -> { int idx = rnd.nextInt(Math.min(MINE.length, 2 + lvl / 2)); String[] r = MINE[idx]; yield new Quest("MINE", r[0], Math.max(2, (int) Math.ceil((idx >= 5 ? 3 : 8) * m))); }
            default -> { int idx = rnd.nextInt(Math.min(BRING.length, 4 + lvl / 2)); String[] r = BRING[idx]; yield new Quest("BRING", r[0], Math.max(2, (int) Math.ceil((r[0].equals("DIAMOND") ? 2 : 12) * m))); }
        };
    }
    private String newSet(int lvl) { StringBuilder b = new StringBuilder(); Set<String> used = new HashSet<>();
        while (used.size() < 3) { Quest q = roll(lvl); if (used.add(q.type() + q.target())) b.append(q.enc()).append(';'); } return b.toString(); }
    private static String text(Quest q) {
        return switch (q.type()) { case "KILL" -> "Zabij " + q.need() + " " + label(KILL, q.target()); case "MINE" -> "Vytěž " + q.need() + " " + label(MINE, q.target()); default -> "Přines " + q.need() + " " + label(BRING, q.target()); };
    }
    private static Material icon(Quest q) { return switch (q.type()) { case "KILL" -> Material.IRON_SWORD; case "MINE" -> Material.IRON_PICKAXE; default -> Material.valueOf(q.target()); }; }
    private static int coins(int lvl) { return 30 + lvl * 20; }

    // ---------------- spawn a jméno ----------------
    private void spawnTick() {
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w == null) return;
        for (Player p : w.getPlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL || rnd.nextDouble() > 0.3) continue;
            if (!w.getNearbyEntities(p.getLocation(), 80, 64, 80, e -> e.getScoreboardTags().contains(TAG)).isEmpty()) continue;
            double a = rnd.nextDouble() * Math.PI * 2, d = 20 + rnd.nextDouble() * 15;
            int x = (int) (p.getLocation().getX() + Math.cos(a) * d), z = (int) (p.getLocation().getZ() + Math.sin(a) * d);
            spawn(new Location(w, x + 0.5, w.getHighestBlockYAt(x, z) + 1, z + 0.5));
        }
    }
    public WanderingTrader spawn(Location l) {
        return l.getWorld().spawn(l, WanderingTrader.class, t -> {
            t.addScoreboardTag(TAG); t.setDespawnDelay(20 * 600); t.setRecipes(new ArrayList<>());
            var hp = t.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH); if (hp != null) { hp.setBaseValue(40); t.setHealth(40); }
            t.customName(U.c("&6&l⚔ QuestChallenger")); t.setCustomNameVisible(true);
            t.setCanDrinkMilk(false); t.setCanDrinkPotion(false);   // nepije mléko ani lektvary
        });
    }
    private void nameTick() {
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w == null) return;
        for (WanderingTrader t : w.getEntitiesByClass(WanderingTrader.class)) { if (!t.getScoreboardTags().contains(TAG)) continue;
            UUID o = ownerOf(t); if (o == null) continue;
            OfflinePlayer op = Bukkit.getOfflinePlayer(o); Player p = op.getPlayer();
            int lvl = p != null ? gi(p, "qc_lvl", 1) : t.getPersistentDataContainer().getOrDefault(k("qc_lvl"), PersistentDataType.INTEGER, 1);
            t.customName(U.c("&6&l⚔ QuestChallenger &eLv." + lvl + " &7(" + op.getName() + ") &c❤" + (int) Math.ceil(t.getHealth())));
            t.setDespawnDelay(0);
        }
    }

    // ---------------- UI ----------------
    static final class Gui implements InventoryHolder { Inventory inv; WanderingTrader t; @Override public @NotNull Inventory getInventory() { return inv; } }
    @EventHandler(priority = EventPriority.HIGH) public void click(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof WanderingTrader t) || !t.getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true); Player p = e.getPlayer();
        UUID o = ownerOf(t);
        if (o != null && !o.equals(p.getUniqueId())) { U.bar(p, "&cTenhle QuestChallenger už patří &f" + Bukkit.getOfflinePlayer(o).getName() + "&c."); return; }
        UUID mine = owned(p);
        if (o == null && mine != null && !mine.equals(t.getUniqueId()) && Bukkit.getEntity(mine) != null) { U.bar(p, "&eUž máš svého QuestChallengera – nejdřív od něj odstup."); return; }
        open(p, t);
    }
    private void open(Player p, WanderingTrader t) {
        if (set(p).isEmpty() || !t.getUniqueId().toString().equals(gs(p, "qc_ent")) && ownerOf(t) == null) { ss(p, "qc_set", newSet(gi(p, "qc_lvl", 1))); si(p, "qc_done", 0); si(p, "qc_act", -1); si(p, "qc_prog", 0); }
        Gui g = new Gui(); g.t = t; g.inv = Bukkit.createInventory(g, 27, U.c("&6⚔ QuestChallenger &8– Lv." + gi(p, "qc_lvl", 1)));
        List<Quest> qs = set(p); int done = gi(p, "qc_done", 0), act = gi(p, "qc_act", -1), prog = gi(p, "qc_prog", 0), lvl = gi(p, "qc_lvl", 1);
        int[] slots = {11, 13, 15};
        for (int i = 0; i < qs.size() && i < 3; i++) { Quest q = qs.get(i); boolean d = (done & (1 << i)) != 0, a = act == i;
            int have = q.type().equals("BRING") ? count(p, Material.valueOf(q.target())) : a ? prog : 0;
            ItemStack it = new ItemStack(d ? Material.LIME_DYE : icon(q)); var m = it.getItemMeta();
            m.displayName(U.c((d ? "&a✔ " : a ? "&e▶ " : "&f") + text(q)));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            if (d) lore.add(U.c("&aSplněno"));
            else { lore.add(U.c("&7Postup: &f" + Math.min(have, q.need()) + "/" + q.need()));
                lore.add(U.c("&7Odměna: &6" + coins(lvl) + " " + cz.adrrex.squarestar.Coins.ICON + (lvl >= 3 ? " &7+ předmět" : "")));
                lore.add(U.c(a ? (have >= q.need() ? "&a&lKlikni = odevzdat" : "&eRozpracovaný quest") : act >= 0 ? "&8Nejdřív dokonči rozpracovaný quest" : "&eKlikni = přijmout")); }
            m.lore(lore); it.setItemMeta(m); g.inv.setItem(slots[i], it); }
        ItemStack info = new ItemStack(Material.EMERALD); var im = info.getItemMeta(); im.displayName(U.c("&6Level " + lvl + (lvl >= MAX_LVL ? " &7(max)" : "")));
        im.lore(List.of(U.c("&7Splň všechny 3 questy → &eLevel " + Math.min(MAX_LVL, lvl + 1)), U.c("&c❤ Chraň ho před moby! &7(" + (int) Math.ceil(t.getHealth()) + " životů)"))); info.setItemMeta(im); g.inv.setItem(4, info);
        if (ownerOf(t) != null) { boolean stay = t.getPersistentDataContainer().has(k("qc_stay"));
            ItemStack st = new ItemStack(stay ? Material.LEAD : Material.RED_BED); var sm = st.getItemMeta();
            sm.displayName(U.c(stay ? "&a▶ Pojď za mnou" : "&e■ Stůj tady")); sm.lore(List.of(U.c(stay ? "&7Teď stojí na místě" : "&7Teď chodí za tebou"))); st.setItemMeta(sm); g.inv.setItem(18, st); }
        if (ownerOf(t) != null) { ItemStack x = new ItemStack(Material.BARRIER); var xm = x.getItemMeta(); xm.displayName(U.c("&cOdstoupit")); xm.lore(List.of(U.c("&7Challenger pak odejde a quest propadne"))); x.setItemMeta(xm); g.inv.setItem(26, x); }
        p.openInventory(g.inv); p.playSound(p, Sound.ENTITY_WANDERING_TRADER_YES, 1, 1);
    }
    private static int count(Player p, Material m) { int n = 0; for (ItemStack it : p.getInventory().getContents()) if (it != null && it.getType() == m && !it.hasItemMeta()) n += it.getAmount(); return n; }
    private static void take(Player p, Material m, int n) { for (ItemStack it : p.getInventory().getContents()) { if (n <= 0) break; if (it == null || it.getType() != m || it.hasItemMeta()) continue; int t = Math.min(n, it.getAmount()); it.setAmount(it.getAmount() - t); n -= t; } }

    @EventHandler public void gui(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Gui g) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true); if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot(); WanderingTrader t = g.t; if (!t.isValid()) { p.closeInventory(); return; }
        if (slot == 18 && ownerOf(t) != null) { var pd = t.getPersistentDataContainer();
            if (pd.has(k("qc_stay"))) { pd.remove(k("qc_stay")); U.bar(p, "&a▶ QuestChallenger jde za tebou"); } else { pd.set(k("qc_stay"), PersistentDataType.BYTE, (byte) 1); t.getPathfinder().stopPathfinding(); U.bar(p, "&e■ QuestChallenger čeká tady"); }
            open(p, t); return; }
        if (slot == 26 && ownerOf(t) != null) { release(p, t, "&eOdstoupil jsi. QuestChallenger za chvíli odejde."); p.closeInventory(); return; }
        int i = slot == 11 ? 0 : slot == 13 ? 1 : slot == 15 ? 2 : -1; if (i < 0) return;
        List<Quest> qs = set(p); if (i >= qs.size()) return; Quest q = qs.get(i);
        int done = gi(p, "qc_done", 0), act = gi(p, "qc_act", -1), lvl = gi(p, "qc_lvl", 1);
        if ((done & (1 << i)) != 0) return;
        if (act < 0) {   // přijmout -> Challenger je hráčův
            si(p, "qc_act", i); si(p, "qc_prog", 0); ss(p, "qc_ent", t.getUniqueId().toString());
            t.getPersistentDataContainer().set(k("qc_owner"), PersistentDataType.STRING, p.getUniqueId().toString());
            t.getPersistentDataContainer().set(k("qc_lvl"), PersistentDataType.INTEGER, lvl);
            t.setDespawnDelay(0); t.setPersistent(true); t.setRemoveWhenFarAway(false);
            U.msg(p, "&6⚔ Quest přijat: &f" + text(q) + " &7| &cChraň svého QuestChallengera před moby!");
            p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f); open(p, t); return; }
        if (act != i) return;
        int have = q.type().equals("BRING") ? count(p, Material.valueOf(q.target())) : gi(p, "qc_prog", 0);
        if (have < q.need()) { U.bar(p, "&eJeště " + (q.need() - have) + " – " + text(q)); return; }
        if (q.type().equals("BRING")) take(p, Material.valueOf(q.target()), q.need());
        done |= 1 << i; si(p, "qc_done", done); si(p, "qc_act", -1); si(p, "qc_prog", 0);
        if (pl.coins != null) pl.coins.add(p, coins(lvl), "QuestChallenger");
        if (lvl >= 3) { ItemStack bonus = bonus(lvl); p.getInventory().addItem(bonus).values().forEach(l -> p.getWorld().dropItemNaturally(p.getLocation(), l)); U.msg(p, "&a+ " + bonus.getAmount() + "× " + bonus.getType().name().toLowerCase().replace('_', ' ')); }
        p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.2f);
        if (done == 0b111) {   // všechny 3 -> level up
            int nl = Math.min(MAX_LVL, lvl + 1); si(p, "qc_lvl", nl); t.getPersistentDataContainer().set(k("qc_lvl"), PersistentDataType.INTEGER, nl);
            ss(p, "qc_set", newSet(nl)); si(p, "qc_done", 0);
            U.title(p, "&6&l⚔ LEVEL " + nl, "&eTvůj QuestChallenger postoupil!"); t.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, t.getLocation().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.3);
        }
        open(p, t);
    }
    private ItemStack bonus(int lvl) {
        Material[][] tiers = {{Material.IRON_INGOT, Material.GOLD_INGOT, Material.EXPERIENCE_BOTTLE}, {Material.DIAMOND, Material.EMERALD, Material.GOLDEN_APPLE}, {Material.DIAMOND, Material.ENCHANTED_GOLDEN_APPLE, Material.NETHERITE_SCRAP}};
        Material[] t = tiers[lvl >= 9 ? 2 : lvl >= 6 ? 1 : 0]; Material m = t[rnd.nextInt(t.length)];
        int n = m == Material.ENCHANTED_GOLDEN_APPLE || m == Material.NETHERITE_SCRAP ? 1 : m == Material.EXPERIENCE_BOTTLE ? 8 : 1 + lvl / 3;
        return new ItemStack(m, n);
    }
    private void release(Player p, WanderingTrader t, String msg) {
        ss(p, "qc_ent", null); si(p, "qc_act", -1); si(p, "qc_prog", 0);
        if (t != null && t.isValid()) { t.getPersistentDataContainer().remove(k("qc_owner")); t.setDespawnDelay(20 * 60); t.setPersistent(false); t.customName(U.c("&6&l⚔ QuestChallenger")); }
        if (msg != null) U.msg(p, msg);
    }

    // ---------------- postup ----------------
    private void progress(Player p, String type, String target) {
        int act = gi(p, "qc_act", -1); if (act < 0) return; List<Quest> qs = set(p); if (act >= qs.size()) return;
        Quest q = qs.get(act); if (!q.type().equals(type) || !q.target().equals(target)) return;
        int pr = gi(p, "qc_prog", 0) + 1; si(p, "qc_prog", pr);
        if (pr == q.need()) { U.title(p, "&a✔ Quest splněn", "&7Vrať se ke svému QuestChallengerovi"); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1, 1.6f); }
        else if (pr < q.need()) U.bar(p, "&6⚔ " + text(q) + " &7(" + pr + "/" + q.need() + ")");
    }
    @EventHandler(priority = EventPriority.MONITOR) public void kill(EntityDeathEvent e) {
        LivingEntity m = e.getEntity();
        if (m instanceof WanderingTrader t && t.getScoreboardTags().contains(TAG)) {   // Challenger umřel -> quest propadá
            UUID o = ownerOf(t); if (o == null) return; Player p = Bukkit.getPlayer(o);
            e.getDrops().clear();
            if (p != null) { release(p, null, "&c☠ Tvůj QuestChallenger zemřel! Rozpracovaný quest propadl."); p.playSound(p, Sound.ENTITY_WANDERING_TRADER_DEATH, 1, 0.8f); }
            return; }
        Player k = m.getKiller(); if (k != null && SvSurvival.is(m.getWorld())) progress(k, "KILL", m.getType().name());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void mine(BlockBreakEvent e) {
        if (!SvSurvival.is(e.getPlayer().getWorld()) || e.getPlayer().getInventory().getItemInMainHand().containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)) return;
        String n = e.getBlock().getType().name(); progress(e.getPlayer(), "MINE", n.startsWith("DEEPSLATE_") ? n.substring(10) : n);
    }
    /** hráčův Challenger chodí za ním (blízko jde pěšky, daleko se teleportuje) */
    private void followTick() {
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w == null) return;
        for (WanderingTrader t : w.getEntitiesByClass(WanderingTrader.class)) { if (!t.getScoreboardTags().contains(TAG)) continue;
            UUID o = ownerOf(t); if (o == null) continue; Player p = Bukkit.getPlayer(o);
            if (p == null || p.getWorld() != w || p.getGameMode() == GameMode.SPECTATOR) { t.getPathfinder().stopPathfinding(); continue; }
            double d = t.getLocation().distance(p.getLocation());
            t.setCanDrinkMilk(false); t.setCanDrinkPotion(false);
            boolean stay = t.getPersistentDataContainer().has(k("qc_stay"));
            if (t.isAware() == stay) t.setAware(!stay);   // „stůj“ = vůbec se nehýbe (ani se neprochází)
            if (stay) { t.lookAt(p); continue; }   // hráč mu řekl „stůj“
            if (d > 4) t.getPathfinder().moveTo(p, d > 10 ? 1.3 : 1.0);
            else { t.getPathfinder().stopPathfinding(); t.lookAt(p); }
        }
    }
    /** moby si hráčova Challengera všímají – hráč ho musí chránit */
    private void aggroTick() {
        World w = Bukkit.getWorld(SvSurvival.SURV); if (w == null) return;
        for (WanderingTrader t : w.getEntitiesByClass(WanderingTrader.class)) { if (!t.getScoreboardTags().contains(TAG) || ownerOf(t) == null) continue;
            for (Entity e : t.getNearbyEntities(14, 6, 14)) if (e instanceof Monster m && m.getTarget() == null && !(m instanceof Creeper) && rnd.nextDouble() < 0.35) m.setTarget(t); }
    }
}
