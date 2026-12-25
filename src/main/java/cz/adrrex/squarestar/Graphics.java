package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.util.*;

/**
 * Volba grafiky: Minecraft / Realistická SquareStar. Realistická = navíc malý resource pack (mlha, tmavší tma, teplé světlo, déšť)
 * + lampa na helmě: ve tmě kolem hráče svítí světlo, které jde s ním (jen u něj, posílá se jako falešný blok).
 */
public class Graphics implements Listener, CommandExecutor {
    public static final UUID REAL_ID = UUID.fromString("5a1b2c3d-0000-4000-8000-5157a25a7a3b");
    private final SquareStar pl;
    private final Map<UUID, Location> lamp = new HashMap<>();
    private static final BlockData LIGHT;
    static { BlockData d = Material.LIGHT.createBlockData(); if (d instanceof Levelled l) l.setLevel(13); LIGHT = d; }

    public Graphics(SquareStar pl) {
        this.pl = pl;
        Bukkit.getPluginManager().registerEvents(this, pl);
        var c = pl.getCommand("grafika"); if (c != null) c.setExecutor(this);
        Bukkit.getScheduler().runTaskTimer(pl, this::lampTick, 20, 2);
    }
    public static boolean real(Player p) { return "real".equals(p.getPersistentDataContainer().get(U.key("gfx"), PersistentDataType.STRING)); }
    private String url() { return "https://raw.githubusercontent.com/AdamL2014/SquareStar-/main/download/SquareStar-Realistic.zip?v=" + pl.getPluginMeta().getVersion(); }

    private void apply(Player p) {
        if (Ranks.bedrock(p)) return;
        if (real(p)) p.sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest.resourcePackRequest()
                .packs(net.kyori.adventure.resource.ResourcePackInfo.resourcePackInfo(REAL_ID, URI.create(url()), "")).replace(false).required(false)
                .prompt(U.c("&6SquareStar: realistická grafika")).build());
        else p.removeResourcePacks(REAL_ID);
    }

    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (p.getPersistentDataContainer().has(U.key("gfx"))) { Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline()) apply(p); }, 100); return; }
        if (Ranks.bedrock(p)) return;
        // výběr se ukáže až po úvodní scéně (nejpozději za 2 minuty)
        Bukkit.getScheduler().runTaskTimer(pl, t -> { if (!p.isOnline() || p.getPersistentDataContainer().has(U.key("gfx"))) { t.cancel(); return; }
            boolean busy = pl.intro != null && pl.intro.active(p) || p.getOpenInventory().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING;
            if (!busy || p.getTicksLived() > 2400) { t.cancel(); open(p); } }, 200, 40);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { lamp.remove(e.getPlayer().getUniqueId()); }

    // ---------------- výběr ----------------
    static final class Gui implements InventoryHolder { Inventory inv; @Override public @NotNull Inventory getInventory() { return inv; } }
    public void open(Player p) {
        Gui g = new Gui(); g.inv = Bukkit.createInventory(g, 27, U.c("&8🎨 Vyber si grafiku"));
        boolean r = real(p);
        g.inv.setItem(11, item(Material.GRASS_BLOCK, (!r ? "&a✔ " : "&f") + "Minecraft", "&7Normální vzhled hry", "&7Nejvíc FPS"));
        g.inv.setItem(15, item(Material.RED_SANDSTONE, (r ? "&a✔ " : "&6") + "Realistická SquareStar", "&7Mlha, tmavé doly, teplé světlo,", "&7lampa na helmě, hustší déšť", "",
                "&b💡 Ještě hezčí grafika?", "&7Nainstaluj si &fSodium &7+ &fIris", "&7a shader (např. &fSolas&7)."));
        g.inv.setItem(22, item(Material.PAPER, "&7Změníš kdykoliv: &e/grafika", "&8Kdyby něco blbě vypadalo, přepni na Minecraft"));
        p.openInventory(g.inv);
    }
    private static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m); var mt = it.getItemMeta(); mt.displayName(U.c(name));
        List<net.kyori.adventure.text.Component> l = new ArrayList<>(); for (String s : lore) l.add(U.c(s)); mt.lore(l); it.setItemMeta(mt); return it;
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Gui) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        if (e.getRawSlot() != 11 && e.getRawSlot() != 15) return;
        boolean r = e.getRawSlot() == 15;
        p.getPersistentDataContainer().set(U.key("gfx"), PersistentDataType.STRING, r ? "real" : "mc");
        p.closeInventory(); apply(p); if (!r) clearLamp(p);
        p.playSound(p, Sound.UI_BUTTON_CLICK, 1, 1);
        U.msg(p, r ? "&6🎨 Grafika: &fRealistická SquareStar &7(změna: /grafika)" : "&a🎨 Grafika: &fMinecraft &7(změna: /grafika)");
        p.sendMessage(U.c("&b💡 Tip: &7pro ještě hezčí grafiku si do Minecraftu nainstaluj &fSodium&7, &fIris &7a shader &f(např. Solas)&7:"));
        for (String[] l : new String[][]{{"Sodium", "https://modrinth.com/mod/sodium"}, {"Iris Shaders", "https://modrinth.com/mod/iris"}, {"Solas Shader", "https://modrinth.com/shader/solas-shader"}})
            p.sendMessage(net.kyori.adventure.text.Component.text("  ▶ " + l[0], net.kyori.adventure.text.format.NamedTextColor.AQUA)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(l[1])));
    }
    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) { if (s instanceof Player p) open(p); return true; }

    // ---------------- lampa na helmě ----------------
    private void lampTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!real(p)) continue;
            Location eye = p.getEyeLocation(); var b = eye.getBlock();
            boolean dark = b.getLightFromSky() < 6 && b.getLightFromBlocks() < 10 && p.getGameMode() != org.bukkit.GameMode.SPECTATOR;
            Location old = lamp.get(p.getUniqueId());
            Location want = dark && b.getType().isAir() ? b.getLocation() : null;
            if (Objects.equals(old, want)) continue;
            if (old != null && old.getWorld() == p.getWorld()) p.sendBlockChange(old, old.getBlock().getBlockData());
            if (want != null) { p.sendBlockChange(want, LIGHT); lamp.put(p.getUniqueId(), want); } else lamp.remove(p.getUniqueId());
        }
    }
    private void clearLamp(Player p) { Location o = lamp.remove(p.getUniqueId()); if (o != null && o.getWorld() == p.getWorld()) p.sendBlockChange(o, o.getBlock().getBlockData()); }
}
