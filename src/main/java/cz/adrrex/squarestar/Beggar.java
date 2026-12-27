package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Vesmírný bezdomovec v lobby: sedí u sudu s ohněm a žebrá o mince. Za 5 mincí dá hráči holuba na hlavu; vlastní holub mu poletuje kolem. */
public final class Beggar implements Listener {
    private static final String TAG = "ss_beggar";
    private static final double X = -12.5, Z = -7.5;
    private final SquareStar pl;
    private Mannequin npc;
    private Location fire;
    private static final double U16 = 0.94 / 16;   // jednotka 3D modelu v blocích (jako NpcModels)
    private final Map<UUID, Long> asked = new HashMap<>();
    private final Random rnd = new Random();
    private int tick;
    private static final String[] BEG = {
            "&6Hej, kámo... nemáš pár mincí? &7Mám hlad jak černá díra.",
            "&6Pssst! Pět mincí a dostaneš mýho holuba!",
            "&6Moje raketa mi ujela... pomůžeš mi? &e(pravý klik)",
            "&6Za 5 mincí ti dám kámoše na hlavu. &7Je hodnej!",
            "&6Prosím, jen drobné na kyslík... &7*kručí mu v břiše*",
            "&6Holub říká: &eGrrr-uuu! &6To znamená 5 mincí!"};

    public Beggar(SquareStar pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskLater(pl, this::spawn, 60);
        Bukkit.getScheduler().runTaskTimer(pl, this::loop, 100, 5);
    }

    private void spawn() {
        for (var e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        double fy = Lobby.Y + 1;                                           // povrch podlahy
        Location l = new Location(pl.mars, X, fy, Z);
        l.setDirection(new org.bukkit.util.Vector(-X, 0, -Z));
        npc = pl.mars.spawn(l, Mannequin.class, m -> {
            LobbyFx.npc(m, "&6&lVesmírný bezdomovec", "&eKlikni = dej mu 5 mincí", "beggar");
            m.addScoreboardTag(TAG);
            m.addScoreboardTag("ss_model:beggar");                         // 3D postava s táborem a holubem (NpcModels)
            var eq = m.getEquipment();
            eq.setHelmet(null); eq.setChestplate(null); eq.setLeggings(null); eq.setBoots(null);
            m.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile()
                    .skinPatch(sp -> sp.body(net.kyori.adventure.key.Key.key("squarestar", "entity/bezdomovec"))).build());
        });
        // oheň v sudu po jeho pravé ruce (sud je součást 3D modelu)
        double yaw = Math.toRadians(l.getYaw()), side = 10.8 * U16, front = 4.8 * U16;
        fire = new Location(pl.mars, X - Math.cos(yaw) * side - Math.sin(yaw) * front, fy + 11.5 * U16, Z - Math.sin(yaw) * side + Math.cos(yaw) * front);
    }

    private void loop() {
        tick++;
        if (npc == null || !npc.isValid()) { if (tick % 40 == 0) spawn(); return; }
        // praská oheň, občas zavrká holub
        if (tick % 2 == 0 && fire != null) {
            boolean near = false; for (Player p : pl.mars.getPlayers()) if (p.getLocation().distanceSquared(fire) < 20 * 20) { near = true; break; }
            if (near) {
                pl.mars.spawnParticle(Particle.SMALL_FLAME, fire, 1, .07, .03, .07, .004);
                if (tick % 8 == 0) pl.mars.spawnParticle(Particle.SMOKE, fire.clone().add(0, .12, 0), 1, .05, .02, .05, .01);
                if (tick % 24 == 0) pl.mars.playSound(fire, Sound.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.AMBIENT, .35f, 1.1f);
            }
        }
        // žebrá na hráče v okolí
        if (tick % 60 == 0) {
            long now = System.currentTimeMillis();
            for (Player p : pl.mars.getPlayers()) {
                if (p.getLocation().distanceSquared(npc.getLocation()) > 36) continue;
                if (now - asked.getOrDefault(p.getUniqueId(), 0L) < 14000) continue;
                asked.put(p.getUniqueId(), now);
                boolean has = pl.cosmetics.hasPigeon(p);
                U.bar(p, has ? "&6Díky za holuba, kámo! &7Příště ti dám víc!" : BEG[rnd.nextInt(BEG.length)]);
                p.playSound(npc.getLocation(), Sound.ENTITY_VILLAGER_AMBIENT, 0.8f, 0.7f);
            }
        }
    }

    @EventHandler public void click(PlayerInteractEntityEvent e) {
        if (!e.getRightClicked().getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (pl.cosmetics.hasPigeon(p)) {
            U.msg(p, "&6Bezdomovec: &eHolub tě miluje! Už mi nic nedlužíš, kámo. &7(Holuba máš v kosmetice → čepice)");
            p.playSound(p.getLocation(), Sound.ENTITY_PARROT_AMBIENT, 1f, 1.2f);
            return;
        }
        if (!pl.coins.pay(p, 5)) { U.msg(p, "&6Bezdomovec: &eNemáš ani 5 mincí? Tak se vrať, až něco vyhraješ..."); return; }
        pl.cosmetics.giveBeggarPet(p);
        if (pl.npcModels != null) pl.npcModels.greet(npc);
        U.msg(p, "&6Bezdomovec: &eDíky, kámo! Tady máš mýho holuba. &aPet: Holub &7je na tvé hlavě!");
        U.title(p, "&e&l🕊 Holub!", "&7Nový pet na hlavě");
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2.2, 0), 8, .3, .2, .3, 0);
        p.playSound(p.getLocation(), Sound.ENTITY_PARROT_AMBIENT, 1f, 1.5f);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
    }

    @EventHandler public void hit(EntityDamageEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }
}
