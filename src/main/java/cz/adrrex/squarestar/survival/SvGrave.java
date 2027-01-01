package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.Location;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Smrt ve survivalu: výchozí věci (batoh i s obsahem, domov…) zůstanou hráči a vrátí se po respawnu,
 * ostatní věci (i brnění) se uloží do hrobu = truhly na místě smrti, kterou otevře jen majitel.
 */
public class SvGrave implements Listener {
    private static final String[] KIT = {"home", "backpack", "recipes", "emotes", "music", "mobil"};
    private final SquareStar pl;
    private final Map<UUID, List<ItemStack>> keep = new HashMap<>();
    public SvGrave(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    private static boolean kit(ItemStack it) { if (it == null) return false; for (String id : KIT) if (SvItems.is(it, id)) return true; return false; }

    @EventHandler(priority = EventPriority.HIGH) public void death(PlayerDeathEvent e) {
        Player p = e.getEntity(); if (!SvSurvival.is(p.getWorld()) || e.getKeepInventory()) return;
        SvExtras.flushPack(p);
        List<ItemStack> kept = new ArrayList<>(), grave = new ArrayList<>();
        for (ItemStack it : e.getDrops()) { if (it == null || it.getType().isAir()) continue; if (kit(it)) kept.add(it); else grave.add(it); }
        e.getDrops().clear();
        if (!kept.isEmpty()) keep.put(p.getUniqueId(), kept);
        if (grave.isEmpty()) return;
        Location at = spot(p.getLocation());
        int over = spawnGrave(at, p, grave);
        for (int k = grave.size() - over; k < grave.size(); k++) at.getWorld().dropItemNaturally(at, grave.get(k));
        U.msg(p, "&c☠ Umřel jsi. &7Tvoje věci jsou v &fhrobu &7na &f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "&7. Batoh a výchozí věci máš u sebe.");
        pl.getLogger().info("Hrob " + p.getName() + " na " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + " (" + grave.size() + " stacku)");
    }
    // ---------------- vlastní hrob (náhrobek z displayů + velká truhla 54 slotů) ----------------
    private static final org.bukkit.NamespacedKey GID = U.key("grave_id"), GOWN = U.key("grave_owner"), GITEMS = U.key("grave_items"), GNAME = U.key("grave_name");
    static final class GraveView implements org.bukkit.inventory.InventoryHolder { org.bukkit.inventory.Inventory inv; org.bukkit.entity.Interaction box;
        @Override public @org.jetbrains.annotations.NotNull org.bukkit.inventory.Inventory getInventory() { return inv; } }
    /** postaví náhrobek, vrátí počet věcí, které se nevešly */
    private int spawnGrave(Location at, Player p, List<ItemStack> items) {
        World w = at.getWorld(); String id = UUID.randomUUID().toString();
        Location c = at.getBlock().getLocation().add(0.5, 0, 0.5); c.setYaw(Math.round(p.getLocation().getYaw() / 90f) * 90f + 180f); c.setPitch(0);
        float yaw = c.getYaw();
        // hlína (hrob)
        blk(w, c, yaw, Material.COARSE_DIRT, -0.45f, 0f, -0.15f, 0.9f, 0.18f, 1.5f, id);
        blk(w, c, yaw, Material.PODZOL, -0.4f, 0.12f, -0.1f, 0.8f, 0.1f, 1.4f, id);
        // náhrobní kámen
        blk(w, c, yaw, Material.STONE_BRICKS, -0.5f, 0f, -0.75f, 1f, 0.2f, 0.4f, id);
        blk(w, c, yaw, Material.POLISHED_ANDESITE, -0.38f, 0.2f, -0.68f, 0.76f, 1.05f, 0.22f, id);
        blk(w, c, yaw, Material.CHISELED_STONE_BRICKS, -0.3f, 1.25f, -0.66f, 0.6f, 0.22f, 0.18f, id);
        blk(w, c, yaw, Material.MOSSY_COBBLESTONE, -0.38f, 0.2f, -0.69f, 0.2f, 0.35f, 0.24f, id);
        // kříž
        blk(w, c, yaw, Material.DARK_OAK_PLANKS, -0.05f, 1.47f, -0.62f, 0.1f, 0.42f, 0.1f, id);
        blk(w, c, yaw, Material.DARK_OAK_PLANKS, -0.17f, 1.68f, -0.62f, 0.34f, 0.09f, 0.1f, id);
        // lebka a svíčka
        w.spawn(c.clone().add(rot(yaw, 0.18, 0.36)).add(0, 0.42, 0), org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(new ItemStack(Material.SKELETON_SKULL));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.AxisAngle4f((float) Math.toRadians(-yaw + 20), 0, 1, 0), new org.joml.Vector3f(0.42f), new org.joml.AxisAngle4f()));
            d.getPersistentDataContainer().set(GID, PersistentDataType.STRING, id); });
        w.spawn(c.clone().add(rot(yaw, -0.22, 0.45)).add(0, 0.3, 0), org.bukkit.entity.ItemDisplay.class, d -> { d.setItemStack(new ItemStack(Material.CANDLE));
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.AxisAngle4f(), new org.joml.Vector3f(0.45f), new org.joml.AxisAngle4f()));
            d.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); d.getPersistentDataContainer().set(GID, PersistentDataType.STRING, id); });
        // nápis
        w.spawn(c.clone().add(0, 2.15, 0), org.bukkit.entity.TextDisplay.class, t -> { t.text(U.c("&4☠ &f" + p.getName() + "\n&7" + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d. M. yyyy"))));
            t.setBillboard(org.bukkit.entity.Display.Billboard.CENTER); t.setBackgroundColor(org.bukkit.Color.fromARGB(110, 0, 0, 0)); t.setShadowed(true);
            t.getPersistentDataContainer().set(GID, PersistentDataType.STRING, id); });
        // klikací box s obsahem
        int n = Math.min(54, items.size());
        ItemStack[] arr = new ItemStack[54]; for (int k = 0; k < n; k++) arr[k] = items.get(k);
        w.spawn(c.clone().add(0, 0, 0), org.bukkit.entity.Interaction.class, it -> { it.setInteractionWidth(1.1f); it.setInteractionHeight(1.9f); it.setResponsive(true);
            var d = it.getPersistentDataContainer(); d.set(GID, PersistentDataType.STRING, id); d.set(GOWN, PersistentDataType.STRING, p.getUniqueId().toString());
            d.set(GNAME, PersistentDataType.STRING, p.getName()); d.set(GITEMS, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(arr)); });
        w.spawnParticle(org.bukkit.Particle.SOUL, c.clone().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.02);
        w.playSound(c, org.bukkit.Sound.PARTICLE_SOUL_ESCAPE, 1f, 0.8f);
        return items.size() - n;
    }
    private static org.bukkit.util.Vector rot(float yaw, double x, double z) { double a = Math.toRadians(yaw); return new org.bukkit.util.Vector(x * Math.cos(a) - z * Math.sin(a), 0, x * Math.sin(a) + z * Math.cos(a)); }
    private static void blk(World w, Location c, float yaw, Material m, float x, float y, float z, float sx, float sy, float sz, String id) {
        w.spawn(c, org.bukkit.entity.BlockDisplay.class, d -> { d.setBlock(m.createBlockData());
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(x, y, z), new org.joml.AxisAngle4f(), new org.joml.Vector3f(sx, sy, sz), new org.joml.AxisAngle4f()));
            d.setRotation(yaw, 0); d.getPersistentDataContainer().set(GID, PersistentDataType.STRING, id); d.setPersistent(true); });
    }
    @EventHandler(priority = EventPriority.HIGH) public void openGrave(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof org.bukkit.entity.Interaction box) || !box.getPersistentDataContainer().has(GITEMS)) return;
        e.setCancelled(true); Player p = e.getPlayer(); var d = box.getPersistentDataContainer();
        String own = d.get(GOWN, PersistentDataType.STRING);
        if (!p.getUniqueId().toString().equals(own) && !SvLife.bypass(p)) { U.bar(p, "&c☠ Tohle je cizí hrob."); p.playSound(p, org.bukkit.Sound.BLOCK_CHEST_LOCKED, 1f, 1f); return; }
        GraveView v = new GraveView(); v.box = box;
        v.inv = Bukkit.createInventory(v, 54, U.c("&4☠ &8Hrob – " + d.getOrDefault(GNAME, PersistentDataType.STRING, "?")));
        try { v.inv.setContents(ItemStack.deserializeItemsFromBytes(d.get(GITEMS, PersistentDataType.BYTE_ARRAY))); } catch (Exception ignored) { }
        p.openInventory(v.inv); p.playSound(box.getLocation(), org.bukkit.Sound.BLOCK_ENDER_CHEST_OPEN, 1f, 0.7f);
    }
    private static final java.util.Map<String, long[]> MINE = new java.util.HashMap<>();
    /** levý klik na hrob: majitel ho rozbije (věci vypadnou), ostatní ne */
    @EventHandler(priority = EventPriority.HIGH) public void breakGrave(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof org.bukkit.entity.Interaction box) || !box.getPersistentDataContainer().has(GITEMS)) return;
        e.setCancelled(true); Player p = e.getPlayer(); var d = box.getPersistentDataContainer();
        boolean empty = true;
        try { for (ItemStack it : ItemStack.deserializeItemsFromBytes(d.get(GITEMS, PersistentDataType.BYTE_ARRAY))) if (it != null && !it.getType().isAir()) { empty = false; break; } } catch (Exception ignored) { }
        if (!empty && !p.getUniqueId().toString().equals(d.get(GOWN, PersistentDataType.STRING)) && !SvLife.bypass(p)) {
            U.bar(p, "&c☠ Cizí hrob nejde rozbít, dokud v něm něco je."); p.playSound(p, org.bukkit.Sound.BLOCK_CHEST_LOCKED, 1f, 1f); return; }
        // těžení: několik úderů (krumpáčem rychleji), jinak se postup po chvíli vynuluje
        String gid = d.get(GID, PersistentDataType.STRING); long now = System.currentTimeMillis();
        long[] st = MINE.get(gid); if (st == null || now - st[1] > 2500) st = new long[]{0, now};
        String tool = p.getInventory().getItemInMainHand().getType().name();
        int need = tool.endsWith("_PICKAXE") ? (tool.startsWith("NETHERITE") || tool.startsWith("DIAMOND") ? 2 : 3) : 6;
        st[0]++; st[1] = now; MINE.put(gid, st);
        box.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, box.getLocation().add(0, 0.7, 0), 8, 0.25, 0.3, 0.25, Material.STONE_BRICKS.createBlockData());
        box.getWorld().playSound(box.getLocation(), org.bukkit.Sound.BLOCK_STONE_HIT, 1f, 0.8f);
        if (st[0] < need) { int k = (int) (st[0] * 10 / need); U.bar(p, "&7⛏ Těžíš hrob &f" + "▮".repeat(k) + "&8" + "▯".repeat(10 - k)); return; }
        MINE.remove(gid);
        for (var v : p.getServer().getOnlinePlayers()) if (v.getOpenInventory().getTopInventory().getHolder() instanceof GraveView gv && gv.box == box) v.closeInventory();
        try { for (ItemStack it : ItemStack.deserializeItemsFromBytes(d.get(GITEMS, PersistentDataType.BYTE_ARRAY)))
            if (it != null && !it.getType().isAir()) box.getWorld().dropItemNaturally(box.getLocation().add(0, 0.5, 0), it); } catch (Exception ignored) { }
        box.getWorld().playSound(box.getLocation(), org.bukkit.Sound.BLOCK_STONE_BREAK, 1f, 0.7f);
        box.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, box.getLocation().add(0, 0.6, 0), 30, 0.3, 0.4, 0.3, Material.STONE_BRICKS.createBlockData());
        removeGrave(box);
        U.bar(p, "&7☠ Hrob rozbit – věci vypadly na zem");
    }
    @EventHandler public void closeGrave(org.bukkit.event.inventory.InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof GraveView v) || !v.box.isValid()) return;
        ItemStack[] c = v.inv.getContents(); boolean empty = true; for (ItemStack it : c) if (it != null && !it.getType().isAir()) { empty = false; break; }
        if (empty) removeGrave(v.box);
        else v.box.getPersistentDataContainer().set(GITEMS, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(c));
        e.getPlayer().getWorld().playSound(v.box.getLocation(), org.bukkit.Sound.BLOCK_ENDER_CHEST_CLOSE, 1f, 0.7f);
    }
    private static void removeGrave(org.bukkit.entity.Interaction box) {
        String id = box.getPersistentDataContainer().get(GID, PersistentDataType.STRING);
        box.getWorld().spawnParticle(org.bukkit.Particle.SOUL, box.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.04);
        box.getWorld().playSound(box.getLocation(), org.bukkit.Sound.PARTICLE_SOUL_ESCAPE, 1f, 1.2f);
        for (var en : box.getLocation().getNearbyEntities(3, 4, 3)) if (id != null && id.equals(en.getPersistentDataContainer().get(GID, PersistentDataType.STRING))) en.remove();
        box.remove();
    }
    /** místo pro hrob: kde umřel; ve voidu / lávě / ve vzduchu nad nicotou na nejvyšší pevný blok */
    private static Location spot(Location l) {
        World w = l.getWorld(); Location s = l.getBlock().getLocation();
        if (s.getY() < w.getMinHeight() + 1 || s.getY() > w.getMaxHeight() - 3 || s.getBlock().getType() == Material.LAVA || !s.getBlock().isPassable()) {
            s.setY(Math.max(w.getMinHeight() + 1, w.getHighestBlockYAt(s, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1)); }
        return s;
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) {
        List<ItemStack> k = keep.remove(e.getPlayer().getUniqueId()); if (k == null) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(pl, () -> { for (ItemStack it : k) p.getInventory().addItem(it).values().forEach(l -> p.getWorld().dropItemNaturally(p.getLocation(), l)); }, 2);
    }
    private static UUID owner(Block b) {
        if (b.getType() != Material.CHEST || !(b.getState() instanceof Chest c)) return null;
        String s = c.getPersistentDataContainer().get(U.key("grave_owner"), PersistentDataType.STRING); return s == null ? null : UUID.fromString(s);
    }
    @EventHandler(priority = EventPriority.HIGH) public void open(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        UUID o = owner(e.getClickedBlock()); if (o == null) return;
        if (!o.equals(e.getPlayer().getUniqueId()) && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c☠ Tohle je cizí hrob."); }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void brk(BlockBreakEvent e) {
        UUID o = owner(e.getBlock()); if (o == null) return;
        if (!o.equals(e.getPlayer().getUniqueId()) && !SvLife.bypass(e.getPlayer())) { e.setCancelled(true); U.bar(e.getPlayer(), "&c☠ Cizí hrob nejde rozbít."); }
    }
    @EventHandler(priority = EventPriority.HIGH) public void openInv(org.bukkit.event.inventory.InventoryOpenEvent e) {
        Location l = e.getInventory().getLocation(); if (l == null || !(e.getPlayer() instanceof org.bukkit.entity.Player p)) return;
        UUID o = owner(l.getBlock()); if (o != null && !o.equals(p.getUniqueId()) && !SvLife.bypass(p)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void hopper(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        Location l = e.getSource().getLocation(); if (l != null && owner(l.getBlock()) != null) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void pistonG(org.bukkit.event.block.BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(b -> owner(b) != null)) e.setCancelled(true); }
    @EventHandler public void boom(EntityExplodeEvent e) { e.blockList().removeIf(b -> owner(b) != null); }
}
