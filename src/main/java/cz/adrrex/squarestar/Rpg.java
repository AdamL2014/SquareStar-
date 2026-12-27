package cz.adrrex.squarestar;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** RPG: Sir Adrian před hradní bránou zadává opakovatelné úkoly na bosse a elitní moby ze survivalu. */
public final class Rpg implements Listener {
    record Q(String id, String name, String desc, int target, int coins, Material item, int amount) {}
    static final Q[] QS = {
            new Q("boss", "☠ Čistič hrobek", "Poraz Strážce hrobky v dungeonu survivalu", 1, 300, Material.DIAMOND, 2),
            new Q("elite", "⚔ Lovec elit", "Zabij 10 elitních mobů (červená jména)", 10, 200, Material.GOLD_INGOT, 8),
            new Q("mobs", "🗡 Dobyvatel", "Zabij 40 nepřátel v survivalu", 40, 100, Material.IRON_INGOT, 10)};
    private final SquareStar pl;
    public Rpg(SquareStar pl) { this.pl = pl; }

    private NamespacedKey key(String s) { return new NamespacedKey("squarestar", "rpg_" + s); }
    private int get(Player p, String s) { return p.getPersistentDataContainer().getOrDefault(key(s), PersistentDataType.INTEGER, 0); }
    private void set(Player p, String s, int v) { p.getPersistentDataContainer().set(key(s), PersistentDataType.INTEGER, v); }
    private int progress(Player p, Q q) { return get(p, q.id) - get(p, "c_" + q.id) * q.target; }

    /** /adrian: postaví hráče před něj */
    public void go(Player p) { p.teleportAsync(new Location(pl.mars, Lobby.CSX - 25.5, Lobby.Y + 1, 2.5, -90, 0)); U.msg(p, "&6⚔ Sir Adrian &7stojí před tebou. Klikni na něj a vezmi si úkol."); }
    public void spawnNpc(Location l) {
        for (var e : l.getWorld().getEntities()) if (e.getScoreboardTags().contains("ss_kn")) e.remove();
        l.setDirection(new org.bukkit.util.Vector(-1, 0, 0));   // čelem k cestě od kopule
        l.getWorld().spawn(l, Mannequin.class, m -> { LobbyFx.npc(m, "&6&l⚔ Sir Adrian", "&7úkoly a odměny", "game");
            LobbyFx.suit(m, Color.fromRGB(0x9AA0A6), Material.IRON_SWORD); m.addScoreboardTag("ss_kn"); m.addScoreboardTag("ss_npc3d:knight"); m.addScoreboardTag("ss_model:knight"); });
    }

    @EventHandler public void click(PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || !e.getRightClicked().getScoreboardTags().contains("ss_kn") || e.getRightClicked().getScoreboardTags().contains("ss_npc3d:knight")) return;
        e.setCancelled(true); open(e.getPlayer());
    }
    @EventHandler public void hit(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        if (e.getAttacked().getScoreboardTags().contains("ss_kn") && !e.getAttacked().getScoreboardTags().contains("ss_npc3d:knight")) { e.setCancelled(true); open(e.getPlayer()); }
    }

    /** počítání zabití ve survivalu */
    @EventHandler public void kill(EntityDeathEvent e) {
        Player k = e.getEntity().getKiller(); if (k == null || !cz.adrrex.squarestar.survival.SvSurvival.SURV.equals(e.getEntity().getWorld().getName())) return;
        var tags = e.getEntity().getScoreboardTags();
        if (tags.contains("sv_boss")) add(k, "boss"); else if (tags.contains("sv_elite")) add(k, "elite");
        if (e.getEntity() instanceof Monster) add(k, "mobs");
    }
    private void add(Player p, String id) {
        Q q = null; for (Q x : QS) if (x.id.equals(id)) q = x; if (q == null) return;
        int before = progress(p, q); set(p, id, get(p, id) + 1);
        if (before < q.target && progress(p, q) >= q.target) { U.msg(p, "&6&l⚔ Úkol splněn: &e" + q.name + " &7– vyzvedni odměnu u &6Sira Adriana &7na hradě!"); p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f); }
    }

    private void claim(Player p, Q q) {
        if (progress(p, q) < q.target) { U.msg(p, "&cÚkol ještě není splněn (&e" + progress(p, q) + "&c/" + q.target + ")."); return; }
        set(p, "c_" + q.id, get(p, "c_" + q.id) + 1);
        if (pl.coins != null) pl.coins.add(p, q.coins, "úkol: " + q.name);
        var left = p.getInventory().addItem(new ItemStack(q.item, q.amount)); left.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
        p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        U.title(p, "&6&l⚔ ODMĚNA", "&e+" + q.coins + " ⛃ &7a &f" + q.amount + "× " + q.item.name().toLowerCase().replace('_', ' '));
    }

    private void open(Player p) {
        try {
            var once = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build();
            List<ActionButton> bs = new ArrayList<>(); List<DialogBody> body = new ArrayList<>();
            body.add(DialogBody.plainMessage(U.c("&7Vítej, hrdino. Nebezpečí číhá v dungeonech survivalu – splň úkoly a dostaneš odměnu."), 300));
            for (Q q : QS) { int pr = Math.min(q.target, progress(p, q)); boolean done = pr >= q.target;
                body.add(DialogBody.plainMessage(U.c((done ? "&a✔ " : "&e▸ ") + "&f" + q.name + " &8(" + pr + "/" + q.target + ")\n&7" + q.desc + " &8| &e" + q.coins + " ⛃ + " + q.amount + "× " + q.item.name().toLowerCase().replace('_', ' ')), 300));
                bs.add(ActionButton.create(U.c(done ? "&a&l✔ Vyzvednout: " + q.name : "&7" + q.name + " &8(" + pr + "/" + q.target + ")"), U.c("&7" + q.desc), 220,
                        DialogAction.customClick((v, a) -> Bukkit.getScheduler().runTask(pl, () -> { claim(p, q); open(p); }), once))); }
            p.showDialog(Dialog.create(f -> f.empty().base(DialogBase.builder(U.c("&6&l⚔ Sir Adrian")).canCloseWithEscape(true).body(body).build())
                    .type(DialogType.multiAction(bs, ActionButton.create(U.c("&7Zavřít"), null, 120, null), 1))));
        } catch (Throwable t) {
            StringBuilder sb = new StringBuilder("&6⚔ Sir Adrian: ");
            for (Q q : QS) sb.append("&e").append(q.name).append(" &7").append(progress(p, q)).append('/').append(q.target).append("  ");
            U.msg(p, sb.toString());
            for (Q q : QS) if (progress(p, q) >= q.target) claim(p, q);
        }
    }
}
