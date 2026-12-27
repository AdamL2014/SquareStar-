package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/** Bedny s klíči. Zatím BEZ placení – klíče dává admin příkazem nebo se získávají za výhry. */
public final class Crates implements Listener {
    public record Reward(String kind, String id, int amount, int weight) {}
    public record Type(String id, String name, Location loc, List<Reward> rewards) {
        int total() { return rewards.stream().mapToInt(Reward::weight).sum(); }
    }
    public static final class Holder implements InventoryHolder {
        Inventory inv; boolean anim; @Override public @NotNull Inventory getInventory() { return inv; }
    }

    private final SquareStar pl;
    public final Map<String, Type> types = new LinkedHashMap<>();
    private final Random rnd = new Random();

    public Crates(SquareStar pl) {
        this.pl = pl;
        ConfigurationSection s = pl.getConfig().getConfigurationSection("crates");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection c = s.getConfigurationSection(id);
            if (c == null) continue;
            List<Integer> xyz = c.getIntegerList("location");
            Location loc = xyz.size() == 3 ? new Location(pl.mars, xyz.get(0), xyz.get(1), xyz.get(2)) : null;
            // od 4.6.253 stojí bedny vlevo od spawnu; staré výchozí místo v configu (před/za spawnem) se přesune samo
            if (loc != null && loc.getBlockY() == 100) { int o = Math.abs(loc.getBlockZ()) == 9 && Math.abs(loc.getBlockX()) <= 4 ? Integer.signum(loc.getBlockX()) : loc.getBlockX() == 13 && loc.getBlockZ() == 0 ? 0 : loc.getBlockX() == 12 && Math.abs(loc.getBlockZ()) == 5 ? Integer.signum(loc.getBlockZ()) : 9;
                if (o != 9) { loc.setX(o == 0 ? 17 : 16); loc.setZ(o * 6); } }
            List<Reward> rw = new ArrayList<>();
            for (String line : c.getStringList("rewards")) {
                String[] a = line.split(":");
                if (a.length != 4) { pl.getLogger().warning("Spatna odmena v bedne " + id + ": " + line); continue; }
                try { rw.add(new Reward(a[0], a[1], Integer.parseInt(a[2]), Integer.parseInt(a[3]))); }
                catch (NumberFormatException ex) { pl.getLogger().warning("Spatne cislo v odmene: " + line); }
            }
            if (!rw.isEmpty()) types.put(id, new Type(id, c.getString("name", id), loc, rw));
        }
    }

    public ItemStack rewardItem(Reward r) {
        if (r.kind().equals("space")) { ItemStack it = pl.items.get(r.id(), r.amount()); if (it != null) return it; }
        if (r.kind().equals("key")) return key(r.id(), r.amount());
        Material m = Material.matchMaterial(r.id());
        return new ItemStack(m == null ? Material.STONE : m, r.amount());
    }

    public ItemStack key(String type, int amount) {
        Type t = types.get(type);
        if (t == null) return null;
        ItemStack it = U.item(Material.TRIPWIRE_HOOK, amount, t.name() + " &7- klíč", "&7Pravým klikem otevři bednu", "&7na Marsu (spawn).");
        ItemMeta m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); it.setItemMeta(m);
        return U.tag(it, "ss_key", type);
    }

    public void placeBlocks() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains("ss_holo_crate")) e.remove();
        for (Type t : types.values()) {
            if (t.loc() == null) continue;
            t.loc().getBlock().setType(Material.BARRIER);
            ItemDisplay body = model(t, "crate_", 0), lid = model(t, "crate_lid_", 0);
            bodies.put(t.id(), body); lids.put(t.id(), lid);
            TextDisplay ch = pl.mars.spawn(t.loc().clone().add(0.5, 3.3, 0.5), TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.addScoreboardTag("ss_holo_crate");
                d.setPersistent(false);
            });
            Holo.dual(ch, t.name() + "\n&7Pravý klik s klíčem\n&8Levý klik = náhled");
        }
    }

    // ---------- 3D bedna (model z resource packu) ----------
    private static final float S = 1.5f;
    private final Map<String, ItemDisplay> bodies = new HashMap<>(), lids = new HashMap<>();
    private final Set<String> opening = new HashSet<>();
    private float yaw = 0;
    private String tier(Type t) { return switch (t.id()) { case "rare", "legendary" -> t.id(); default -> "common"; }; }

    private ItemDisplay model(Type t, String prefix, float lift) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", prefix + tier(t))); it.setItemMeta(m);
        return pl.mars.spawn(t.loc().clone().add(0.5, S * 0.5, 0.5), ItemDisplay.class, d -> {
            d.setItemStack(it);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTransformation(new Transformation(new Vector3f(0, lift, 0), new Quaternionf(), new Vector3f(S, S, S), new Quaternionf()));
            d.setBrightness(new Display.Brightness(15, 15));
            d.addScoreboardTag("ss_holo_crate"); d.setPersistent(false);
        });
    }

    /** pomalé otáčení + jiskry kolem beden (voláno každých 20 ticků) */
    public void idle() {
        yaw += 0.35f;
        for (Player p : pl.mars.getPlayers()) payOut(p);
        for (Type t : types.values()) {
            if (t.loc() == null || opening.contains(t.id())) continue;
            pose(bodies.get(t.id()), 0, 0, 40); pose(lids.get(t.id()), 0, 0, 40);
            Particle p = switch (tier(t)) { case "legendary" -> Particle.WAX_OFF; case "rare" -> Particle.WITCH; default -> Particle.GLOW; };
            pl.mars.spawnParticle(p, t.loc().clone().add(0.5, 1, 0.5), 6, 0.6, 0.6, 0.6, 0);
        }
    }
    private void pose(ItemDisplay d, float lift, float tilt, int dur) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0); d.setInterpolationDuration(dur);
        d.setTransformation(new Transformation(new Vector3f(0, lift, 0), new Quaternionf().rotateY(yaw).rotateX(tilt), new Vector3f(S, S, S), new Quaternionf()));
    }

    // ---------- otevření ve světě ----------
    /** výhra se hned zapíše k hráči; kdyby odešel uprostřed animace nebo spadl server, dostane ji, až bude zase v lobby */
    private static final NamespacedKey PENDING = new NamespacedKey("squarestar", "crate_pending");
    private final Set<String> running = new HashSet<>();
    private static List<String> pending(Player p) { String v = p.getPersistentDataContainer().get(PENDING, org.bukkit.persistence.PersistentDataType.STRING); return v == null || v.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(v.split(";"))); }
    private static void pending(Player p, List<String> l) { if (l.isEmpty()) p.getPersistentDataContainer().remove(PENDING); else p.getPersistentDataContainer().set(PENDING, org.bukkit.persistence.PersistentDataType.STRING, String.join(";", l)); }
    /** vydá zapsané výhry, které už nemají běžící animaci */
    private void payOut(Player p) {
        if (!p.isOnline() || p.getWorld() != pl.mars || pl.games.of(p) != null) return;
        List<String> l = pending(p); if (l.isEmpty()) return; boolean ch = false;
        for (var it = l.iterator(); it.hasNext(); ) {
            String[] a = it.next().split(":"); if (running.contains(a[0])) continue; it.remove(); ch = true;
            ItemStack prize = rewardItem(new Reward(a[1], a[2], Integer.parseInt(a[3]), 1)); String n = plain(prize);
            for (ItemStack left : p.getInventory().addItem(prize).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
            if (a[4].equals("legendary")) U.all("&6&l♂ &e" + p.getName() + " &7vyhrál z " + types.get(a[4]).name() + "&7: &f" + n + " &6&l♂");
        }
        if (ch) pending(p, l);
    }
    /** věc do animace: klíč má vlastní 3D model */
    private ItemStack shown(Reward r) {
        ItemStack it = rewardItem(r); if (!r.kind().equals("key")) return it;
        ItemMeta m = it.getItemMeta(); m.setItemModel(new NamespacedKey("squarestar", "crate_key_" + switch (r.id()) { case "rare", "legendary" -> r.id(); default -> "common"; })); m.setEnchantmentGlintOverride(false); it.setItemMeta(m); return it;
    }
    private void open3d(Player p, Type t) {
        Reward win = roll(t); String id = Long.toString(System.nanoTime(), 36);
        List<String> l = pending(p); l.add(id + ":" + win.kind() + ":" + win.id() + ":" + win.amount() + ":" + t.id()); pending(p, l); running.add(id); opening.add(t.id());
        List<ItemStack> strip = new ArrayList<>(); for (Reward q : t.rewards()) strip.add(shown(q)); Collections.shuffle(strip, rnd);
        ItemStack prize = rewardItem(win); boolean own = prize.hasItemMeta() && prize.getItemMeta().hasDisplayName();
        holo(t, false);
        ItemDisplay body = bodies.get(t.id()), lid = lids.get(t.id()); for (ItemDisplay d : new ItemDisplay[]{body, lid}) if (d != null) p.hideEntity(pl, d);   // hráč má bednu v okně
        int[] left = {2}; Runnable done = () -> { if (--left[0] > 0) return; opening.remove(t.id()); holo(t, true); for (ItemDisplay d : new ItemDisplay[]{body, lid}) if (d != null && p.isOnline()) p.showEntity(pl, d); };
        String n = own ? plain(prize) : null;
        prize = shown(win);
        new CrateAnim(true, t.name(), pl, p, tier(t), t.loc(), body, lid, yaw, prize, n, strip, () -> { running.remove(id); payOut(p); }, done).runTaskTimer(pl, 0, 1);
        new CrateAnim(false, t.name(), pl, p, tier(t), t.loc(), body, lid, yaw, prize, n, strip, () -> { }, done).runTaskTimer(pl, 0, 1);
    }
    /** nápis nad bednou při otevírání zmizí, ať nepřekáží */
    private void holo(Type t, boolean on) {
        for (var e : pl.mars.getNearbyEntities(t.loc().clone().add(0.5, 3.3, 0.5), .3, .3, .3)) if (e instanceof TextDisplay d && e.getScoreboardTags().contains("ss_holo_crate") && !e.getScoreboardTags().contains("ss_crate_fx")) d.setViewRange(on ? 1 : 0);
    }

    private Type at(Block b) {
        for (Type t : types.values()) if (t.loc() != null && t.loc().getWorld() == b.getWorld()
                && t.loc().getBlockX() == b.getX() && t.loc().getBlockY() == b.getY() && t.loc().getBlockZ() == b.getZ()) return t;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void click(PlayerInteractEvent e) {
        if (e.getClickedBlock() == null || e.getHand() != EquipmentSlot.HAND) return;
        Type t = at(e.getClickedBlock());
        if (t == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) { preview(p, t); return; }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!t.id().equals(U.tagOf(hand, "ss_key"))) {
            U.msg(p, "&cPotřebuješ " + t.name() + " &c- klíč! &7Klíče získáš za výhry v minihrách.");
            preview(p, t);
            return;
        }
        if (opening.contains(t.id())) { U.bar(p, "&7Bednu teď někdo otevírá. Počkej chvilku."); return; }
        hand.setAmount(hand.getAmount() - 1);
        if (Ranks.bedrock(p)) open(p, t); else open3d(p, t);   // Bedrock 3D modely nevidí, tomu zůstává okno
    }

    private void preview(Player p, Type t) {
        Holder h = new Holder();
        int size = Math.min(54, ((t.rewards().size() + 8) / 9) * 9);
        h.inv = Bukkit.createInventory(h, Math.max(9, size), Gui.crate(Math.max(9, size), cz.adrrex.squarestar.Lang.t(p, t.name() + " &f- náhled")));
        for (Reward r : t.rewards()) {
            ItemStack it = rewardItem(r).clone();
            ItemMeta m = it.getItemMeta();
            List<net.kyori.adventure.text.Component> lore = m.hasLore() ? new ArrayList<>(Objects.requireNonNull(m.lore())) : new ArrayList<>();
            lore.add(U.c(String.format("&8Šance: &e%.1f %%", 100.0 * r.weight() / t.total())));
            m.lore(lore); it.setItemMeta(m);
            h.inv.addItem(it);
        }
        p.openInventory(h.inv);
    }

    private Reward roll(Type t) {
        int x = rnd.nextInt(t.total());
        for (Reward r : t.rewards()) { x -= r.weight(); if (x < 0) return r; }
        return t.rewards().get(0);
    }

    private static final Material[] SHINE = {Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.MAGENTA_STAINED_GLASS_PANE, Material.YELLOW_STAINED_GLASS_PANE, Material.LIME_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE};

    private void open(Player p, Type t) {
        Holder h = new Holder();
        h.anim = true;
        h.inv = Bukkit.createInventory(h, 27, Gui.crateOpen(Lang.t(p, t.name())));
        p.openInventory(h.inv);
        Reward win = roll(t);
        List<Reward> strip = new ArrayList<>();
        int steps = 38;
        for (int i = 0; i < steps + 9; i++) strip.add(roll(t));
        strip.set(steps - 1 + 4, win);
        int[] corners = {0, 8, 18, 26};
        new BukkitRunnable() {
            int step = 0, wait = 0, delay = 1;
            @Override public void run() {
                if (wait++ < delay) return;
                wait = 0;
                for (int s = 0; s < 9; s++) h.inv.setItem(9 + s, rewardItem(strip.get(step + s)));
                for (int k = 0; k < corners.length; k++) h.inv.setItem(corners[k], U.item(SHINE[(step + k) % SHINE.length], 1, " "));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.7f, 0.6f + step * 0.035f);
                step++;
                if (step > steps - 14) delay++;
                if (step >= steps) {
                    cancel();
                    ItemStack black = U.item(Material.BLACK_STAINED_GLASS_PANE, 1, " ");
                    for (int i = 0; i < 27; i++) if (i != 13) h.inv.setItem(i, black);
                    ItemStack shown = rewardItem(win); ItemMeta sm = shown.getItemMeta(); sm.setEnchantmentGlintOverride(true); shown.setItemMeta(sm);
                    h.inv.setItem(13, shown);
                    ItemStack prize = rewardItem(win);
                    for (ItemStack left : p.getInventory().addItem(prize).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
                    U.title(p, "&6&l♂ VÝHRA! ♂", "&f" + win.amount() + "x " + plain(prize));
                    p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1.2f);
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1.4f);
                    if (tier(t).equals("legendary")) U.all("&6&l♂ &e" + p.getName() + " &7vyhrál z " + t.name() + "&7: &f" + plain(prize) + " &6&l♂");
                    Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.getOpenInventory().getTopInventory() == h.inv) p.closeInventory(); }, 50);
                }
            }
        }.runTaskTimer(pl, 2, 1);
    }

    private static String plain(ItemStack it) {
        if (it.hasItemMeta() && it.getItemMeta().hasDisplayName())
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(Objects.requireNonNull(it.getItemMeta().displayName()));
        return it.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    @EventHandler public void inv(InventoryClickEvent e) { if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true); }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true); }
}
