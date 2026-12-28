package cz.adrrex.squarestar;

import cz.adrrex.squarestar.survival.SvBack;
import cz.adrrex.squarestar.survival.SvSurvival;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.scoreboard.*;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dinnerbone: hráč chodí vzhůru nohama (lobby a survival).
 * Hra otočí jen toho, koho klient zná pod jménem „Dinnerbone“. Skutečné jméno na serveru se nemění – přepisuje se
 * pouze jméno v seznamu hráčů, který dostávají ostatní, a pravá jmenovka se kreslí zvlášť.
 */
public final class Flip implements Listener {
    private static final String NAME = "Dinnerbone", HANDLER = "squarestar_flip", TEAM = "ss_flip", TAG = "ss_flipname";
    private final SquareStar pl;
    private final Set<UUID> on = ConcurrentHashMap.newKeySet();
    private final Map<UUID, TextDisplay> names = new HashMap<>();
    private Class<?> infoPacket; private Constructor<?> newPacket, newEntry, newProfile;
    private Method actions, entries, profileProps; private RecordComponent[] parts;
    private boolean ready;

    public Flip(SquareStar p) {
        pl = p;
        try {
            infoPacket = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket");
            Class<?> entry = Class.forName(infoPacket.getName() + "$Entry"), profile = Class.forName("com.mojang.authlib.GameProfile");
            parts = entry.getRecordComponents(); Class<?>[] types = new Class<?>[parts.length];
            for (int i = 0; i < parts.length; i++) { types[i] = parts[i].getType(); parts[i].getAccessor().setAccessible(true); }
            newEntry = entry.getDeclaredConstructor(types); newEntry.setAccessible(true);
            newPacket = infoPacket.getConstructor(EnumSet.class, List.class);
            actions = infoPacket.getMethod("actions"); entries = infoPacket.getMethod("entries");
            profileProps = profile.getMethod("properties"); newProfile = profile.getConstructor(UUID.class, String.class, profileProps.getReturnType());
            ready = true;
        } catch (ReflectiveOperationException e) { pl.getLogger().warning("Dinnerbone na téhle verzi serveru nejde: " + e); }
        Bukkit.getPluginManager().registerEvents(this, p);
        for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntitiesByClass(TextDisplay.class)) if (e.getScoreboardTags().contains(TAG)) e.remove();
        for (Player o : Bukkit.getOnlinePlayers()) hook(o);
        Bukkit.getScheduler().runTaskTimer(p, this::state, 40, 10);
        Bukkit.getScheduler().runTaskTimer(p, this::tags, 40, 1);
    }

    // ---------------- síť ----------------
    private static Channel channel(Player p) throws ReflectiveOperationException {
        Object h = p.getClass().getMethod("getHandle").invoke(p), c = h.getClass().getField("connection").get(h), n = c.getClass().getField("connection").get(c);
        return (Channel) n.getClass().getField("channel").get(n);
    }
    private void hook(Player viewer) {
        if (!ready) return;
        try {
            Channel ch = channel(viewer); UUID me = viewer.getUniqueId();
            ch.eventLoop().execute(() -> {
                if (ch.pipeline().get("packet_handler") == null) return;
                if (ch.pipeline().get(HANDLER) != null) ch.pipeline().remove(HANDLER);
                ch.pipeline().addBefore("packet_handler", HANDLER, new ChannelDuplexHandler() {
                    @Override public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise pr) throws Exception { super.write(ctx, on.isEmpty() || !infoPacket.isInstance(msg) ? msg : rename(msg, me), pr); }
                });
            });
        } catch (ReflectiveOperationException e) { pl.getLogger().warning("Dinnerbone: " + e); }
    }
    private void unhook(Player p) {
        if (!ready) return;
        try { Channel ch = channel(p); ch.eventLoop().execute(() -> { if (ch.pipeline().get(HANDLER) != null) ch.pipeline().remove(HANDLER); }); } catch (ReflectiveOperationException ignored) { }
    }
    /** kopie zprávy, kde se otočení hráči jmenují Dinnerbone; skin zůstává, sám sobě se nikdo nepřejmenuje */
    private Object rename(Object msg, UUID viewer) {
        try {
            List<Object> out = new ArrayList<>(); boolean any = false;
            for (Object e : (List<?>) entries.invoke(msg)) {
                Object[] v = new Object[parts.length]; for (int i = 0; i < v.length; i++) v[i] = parts[i].getAccessor().invoke(e);
                UUID id = (UUID) v[0];
                if (v[1] != null && on.contains(id) && !id.equals(viewer)) { v[1] = newProfile.newInstance(id, NAME, profileProps.invoke(v[1])); e = newEntry.newInstance(v); any = true; }
                out.add(e);
            }
            return any ? newPacket.newInstance(actions.invoke(msg), out) : msg;
        } catch (ReflectiveOperationException e) { return msg; }
    }

    // ---------------- zapínání ----------------
    private boolean wants(Player p) {
        return ready && pl.cosmetics.flipped(p) && !p.isDead() && !pl.intro.active(p)
                && (p.getWorld() == pl.mars && pl.games.of(p) == null || SvSurvival.is(p.getWorld()));
    }
    private void state() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean w = wants(p);
            if (w == on.contains(p.getUniqueId())) continue;
            if (w) on.add(p.getUniqueId()); else on.remove(p.getUniqueId());
            for (Player v : Bukkit.getOnlinePlayers()) if (v != p) { team(v); resend(v, p); }
        }
        if (!on.isEmpty()) for (Player v : Bukkit.getOnlinePlayers()) team(v);
    }
    void refresh() { state(); }
    /** klient si jméno pamatuje, dokud hráč nezmizí – proto na okamžik schovat a hned ukázat */
    private void resend(Player v, Player p) { if (!v.canSee(p)) return; v.hidePlayer(pl, p); v.showPlayer(pl, p); }
    /** falešnou jmenovku „Dinnerbone“ nikdo nevidí */
    private static void team(Player v) {
        Scoreboard sb = v.getScoreboard(); Team t = sb.getTeam(TEAM);
        if (t == null) { t = sb.registerNewTeam(TEAM); t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER); }
        if (!t.hasEntry(NAME)) t.addEntry(NAME);
    }

    // ---------------- pravá jmenovka ----------------
    private void tags() {
        if (on.isEmpty() && names.isEmpty()) return;
        names.entrySet().removeIf(e -> { Player p = Bukkit.getPlayer(e.getKey()); if (p != null && tagged(p) && e.getValue().isValid() && e.getValue().getWorld() == p.getWorld()) return false; e.getValue().remove(); return true; });
        for (UUID id : on) {
            Player p = Bukkit.getPlayer(id); if (p == null || !tagged(p)) continue;
            var sc = p.getAttribute(Attribute.SCALE); Location at = p.getLocation().add(0, (p.isSneaking() ? 1.5 : 1.8) * (sc == null ? 1 : sc.getValue()) + 0.28, 0); at.setYaw(0); at.setPitch(0);
            TextDisplay d = names.get(id);
            if (d == null) {
                d = p.getWorld().spawn(at, TextDisplay.class, x -> { x.setPersistent(false); x.addScoreboardTag(TAG); x.setBillboard(Display.Billboard.CENTER); x.setTeleportDuration(2); x.setSeeThrough(true); x.text(SvBack.tag(p)); });
                p.hideEntity(pl, d); names.put(id, d);
            } else { d.teleport(at); if (Bukkit.getCurrentTick() % 40 == 0) d.text(SvBack.tag(p)); if (d.isSeeThrough() == p.isSneaking()) d.setSeeThrough(!p.isSneaking()); }
        }
    }
    /** s batohem na zádech kreslí jmenovku už batoh */
    private boolean tagged(Player p) {
        if (!on.contains(p.getUniqueId()) || p.isInvisible() || p.getGameMode() == GameMode.SPECTATOR) return false;
        for (Entity e : p.getPassengers()) if (e instanceof TextDisplay) return false;
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST) public void join(PlayerJoinEvent e) {
        hook(e.getPlayer());
        // seznam hráčů odešel ještě před zapojením – otočené poslat znovu
        Bukkit.getScheduler().runTaskLater(pl, () -> { Player v = e.getPlayer(); if (!v.isOnline() || on.isEmpty()) return; team(v); for (UUID id : on) { Player p = Bukkit.getPlayer(id); if (p != null && p != v) resend(v, p); } }, 20);
    }
    @EventHandler public void quit(PlayerQuitEvent e) { on.remove(e.getPlayer().getUniqueId()); TextDisplay d = names.remove(e.getPlayer().getUniqueId()); if (d != null) d.remove(); }
    void stop() { for (TextDisplay d : names.values()) d.remove(); names.clear(); on.clear(); for (Player p : Bukkit.getOnlinePlayers()) unhook(p); }

    /** /otocit – zapne nebo vypne koupené otočení odkudkoliv z lobby i survivalu */
    void toggle(Player p) {
        if (!pl.cosmetics.owns(p, "flip:DINNERBONE")) { U.msg(p, "&eOtočení vzhůru nohama koupíš v lobby: &fKosmetika → Velikost &e(" + Cosmetics.price("flip:DINNERBONE") + " " + Coins.ICON + "&e)."); return; }
        boolean now = pl.cosmetics.flip(p); state();
        U.msg(p, now ? "&d🙃 Jsi vzhůru nohama! &7Vidí to ostatní hráči – sám sebe hra otočit neumí." : "&7Zase stojíš normálně.");
    }
}
