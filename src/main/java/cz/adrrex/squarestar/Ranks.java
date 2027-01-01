package cz.adrrex.squarestar;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Ranky s pixel-art odznaky (resource pack font). Bez packu se ukáže barevný text. */
public final class Ranks implements Listener {
    public enum Rank {
        // POZOR: nové ranky přidávat jen NA KONEC (pořadí = obrázek v resource packu); řazení v tabu určuje „sort"
        OWNER("&4&l", true, 0), ADMIN("&c&l", true, 1), MODERATOR("&e&l", false, 3), HELPER("&a&l", false, 4), BUILDER("&6&l", false, 5),
        YOUTUBER("&c&l", false, 7), STREAMER("&5&l", false, 12), VIDRIFTER("&b&l", false, 13), LEGENDA("&d&l", false, 14), MVP("&b&l", false, 15), VIP("&a&l", false, 16), HRAC("&7", false, 17),
        TIKTOKER("&d&l", false, 8), DEVELOPER("&2&l", true, 2), PARTNER("&6&l", false, 6),
        KICK("&a&l", false, 10), TWITCH("&5&l", false, 9), INSTAGRAMER("&d&l", false, 11),
        INSTAGRAMERKA("&d&l", false, 11), WHATSAPPER("&2&l", false, 11), COOWNER("&6&l", true, 0);
        public final String color; public final boolean admin; public final int sort;
        Rank(String c, boolean a, int s) { color = c; admin = a; sort = s; }
        public char glyph() { return (char) (0xE000 + ordinal()); }
        /** ženský tvar; null = rank má jen jeden tvar (Legenda, MVP, VIP, Instagramerka) */
        public String fem() { return switch (this) {
            case OWNER -> "OWNERKA"; case COOWNER -> "CO-OWNERKA"; case ADMIN -> "ADMINKA"; case MODERATOR -> "MODERÁTORKA"; case HELPER -> "HELPERKA"; case BUILDER -> "BUILDERKA"; case DEVELOPER -> "DEVELOPERKA";
            case YOUTUBER -> "YOUTUBERKA"; case STREAMER -> "STREAMERKA"; case TWITCH -> "TWITCHERKA"; case KICK -> "KICKERKA"; case TIKTOKER -> "TIKTOKERKA"; case INSTAGRAMER -> "INSTAGRAMERKA"; case WHATSAPPER -> "WHATSAPPERKA";
            case VIDRIFTER -> "VIDRIFTERKA"; case PARTNER -> "PARTNERKA"; case HRAC -> "HRÁČKA"; default -> null; }; }
        public char glyph(boolean f) { return this == INSTAGRAMER && f ? INSTAGRAMERKA.glyph() : f && fem() != null ? (char) (0xE3A0 + ordinal()) : glyph(); }
        static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT); }
        /** rank podle ženského názvu (youtuberka, moderatorka…), nebo null */
        public static Rank byFem(String n) { for (Rank r : values()) if (r.fem() != null && plain(r.fem()).equals(plain(n))) return r; return null; }
    }

    private static final Key FONT = Key.key("squarestar", "ranks");
    private final SquareStar pl;
    private final File file;
    private final YamlConfiguration data;
    private final Set<UUID> declined = Collections.synchronizedSet(new HashSet<>());
    private final Set<UUID> packed = Collections.synchronizedSet(new HashSet<>());
    private final Map<UUID, PermissionAttachment> perms = new HashMap<>();

    public Ranks(SquareStar pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, () -> { tabTick++; for (Player p : Bukkit.getOnlinePlayers()) { tab(p); if (tabTick % 300 == 0) apply(p); } }, 10, 10);
        // ranky leží MIMO složku pluginu (hlavní složka serveru), aby přežily update/smazání plugins/SquareStar
        file = new File(Bukkit.getWorldContainer(), "squarestar-ranks.yml");
        File old = new File(pl.getDataFolder(), "ranks.yml");
        if (!file.exists() && old.exists()) old.renameTo(file);
        data = YamlConfiguration.loadConfiguration(file);
        for (Team t : new ArrayList<>(Bukkit.getScoreboardManager().getMainScoreboard().getTeams())) if (t.getName().matches("ss_s\\d\\d([bj]|_.*)")) t.unregister();   // staré společné týmy
    }

    private static final org.bukkit.NamespacedKey PDC = new org.bukkit.NamespacedKey("squarestar", "rank");

    public Rank of(Player p) {
        String r = data.getString("players." + p.getUniqueId());
        // záloha přímo v datech hráče (přežije i smazání souboru s ranky)
        if (r == null) r = p.getPersistentDataContainer().get(PDC, org.bukkit.persistence.PersistentDataType.STRING);
        if (r == null) return Rank.HRAC;
        if (r.equals("INSTAGRAM")) return Rank.INSTAGRAMER;   // starý název
        try { return Rank.valueOf(r); } catch (IllegalArgumentException e) { return Rank.HRAC; }
    }

    /** kolik hráčů má uložený rank OWNER (smí být jen jeden) */
    public boolean ownerTaken(UUID except) {
        var sec = data.getConfigurationSection("players"); if (sec == null) return false;
        for (String k : sec.getKeys(false)) if ("OWNER".equals(sec.getString(k)) && !k.equals(String.valueOf(except))) return true;
        return false;
    }
    /** úroveň ranku I–III (tvůrci a partneři, podle počtu sledujících); 1 = bez značky */
    public int tier(UUID id) { return Math.max(1, Math.min(3, data.getInt("tier." + id, 1))); }
    public void tier(Player p, int t) { data.set("tier." + p.getUniqueId(), t <= 1 ? null : t); try { data.save(file); } catch (IOException e) { pl.getLogger().warning("Nelze ulozit ranks.yml: " + e.getMessage()); } apply(p); }
    /** uložený rank i pro hráče, který zrovna není na serveru */
    public Rank saved(UUID id) { try { return Rank.valueOf(data.getString("players." + id, "HRAC")); } catch (IllegalArgumentException e) { return Rank.HRAC; } }
    /** chce hráčka ženský tvar odznaku? */
    public boolean fem(UUID id) { return data.getBoolean("fem." + id); }
    public void fem(Player p, boolean f) {
        if (!f && of(p) == Rank.INSTAGRAMERKA) { int t = tier(p.getUniqueId()); set(p, Rank.INSTAGRAMER); data.set("tier." + p.getUniqueId(), t > 1 ? t : null); }
        data.set("fem." + p.getUniqueId(), f ? true : null); try { data.save(file); } catch (IOException e) { pl.getLogger().warning("Nelze ulozit ranks.yml: " + e.getMessage()); } apply(p);
    }
    /** název ranku hráče ve správném tvaru */
    public String name(Player p) { Rank r = of(p); return fem(p.getUniqueId()) && r.fem() != null ? r.fem() : r.name(); }
    /** /odznak [žena|muž]: tvar odznaku si vybírá každý sám */
    public void choose(Player p, String[] a) {
        Rank r = of(p); String w = a.length == 0 ? "" : Rank.plain(a[0]);
        if (w.equals("ZENA") || w.equals("FEMALE") || w.equals("MUZ") || w.equals("MALE")) { fem(p, w.equals("ZENA") || w.equals("FEMALE")); U.msg(p, "&aNový tvar odznaku: &f" + name(p)); return; }
        if (r.fem() == null && r != Rank.INSTAGRAMERKA) { U.msg(p, "&7Tvůj rank má jen jeden tvar odznaku."); return; }
        ChatFree.send(p, U.tc(p, "&7Vyber si tvar odznaku:"));
        for (boolean f : new boolean[]{false, true}) { Rank q = r == Rank.INSTAGRAMERKA ? Rank.INSTAGRAMER : r; Component c = declined.contains(p.getUniqueId()) ? U.c("&e[" + (f ? q.fem() : q.name()) + "]") : glyphBadge(q, 1, f);
            ChatFree.send(p, Component.text(" ").append(c).append(U.tc(p, "&e&l◀ KLIKNI")).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/odznak " + (f ? "zena" : "muz")))); }
    }
    public void set(Player p, Rank r) {
        Rank before = of(p); if (before != r) data.set("tier." + p.getUniqueId(), null);
        // OWNER = operátor (všechna práva); kdo o OWNER přijde, přijde i o OP
        if (r == Rank.OWNER) p.setOp(true);
        else if (before == Rank.OWNER) p.setOp(false);
        data.set("players." + p.getUniqueId(), r == Rank.HRAC ? null : r.name());
        data.set("names." + p.getUniqueId(), p.getName());
        if (r == Rank.HRAC) p.getPersistentDataContainer().remove(PDC);
        else p.getPersistentDataContainer().set(PDC, org.bukkit.persistence.PersistentDataType.STRING, r.name());
        try { data.save(file); } catch (IOException e) { pl.getLogger().warning("Nelze ulozit ranks.yml: " + e.getMessage()); }
        apply(p);
    }

    private Component textBadge(Rank r, boolean f) {
        if (r == Rank.HRAC) return Component.empty();
        if (r == Rank.VIDRIFTER) return link(U.c("&8[&b&lVID&d&lRIFTER" + (f ? "KA" : "") + "&8]")).append(Component.text(" "));
        if (f && r.fem() != null) return U.c("&8[" + r.color + r.fem() + "&8] ");
        if (r == Rank.TIKTOKER) return U.c("&8[&b&lTIK&d&lTOKER&8] ");
        if (r == Rank.INSTAGRAMER || r == Rank.INSTAGRAMERKA) return U.c("&8[&5&lINSTA&d&lGRAM" + (r == Rank.INSTAGRAMERKA ? "ERKA" : "ER") + "&8] ");
        if (r == Rank.COOWNER) return U.c("&8[&6&lCO-OWNER&8] ");
        return U.c("&8[" + r.color + r.name() + "&8] ");
    }
    /** odznak ranku pro tabuli: obrázek, kdo odmítl resource pack, dostane text */
    public boolean hasPack(Player p) { return !declined.contains(p.getUniqueId()); }
    public Component badge(Player p) {
        Rank r = of(p);
        return declined.contains(p.getUniqueId()) ? U.c(r.color + name(p) + (tier(p.getUniqueId()) > 1 ? " " + "I".repeat(tier(p.getUniqueId())) : "")) : glyphBadge(r, tier(p.getUniqueId()), fem(p.getUniqueId()));
    }
    /** odznak hráče s úrovní a správným tvarem: obrázek (g), nebo text */
    private Component badgeOf(Player p, Rank r, boolean g) { UUID id = p.getUniqueId(); return g ? glyphBadge(r, tier(id), fem(id)) : textBadge(r, fem(id)); }
    private Component glyphBadge(Rank r, int tier, boolean f) {
        Component g = Component.text(r.glyph(f) + (tier > 1 ? String.valueOf((char) (0xE0F0 + tier)) : "")).font(FONT).color(NamedTextColor.WHITE);
        // obal bez fontu: vše, co se připojí za odznak, musí mít normální písmo (jinak čtverečky)
        return Component.text().append(r == Rank.VIDRIFTER ? link(g) : g).append(Component.text(" ")).build();
    }
    /** VidRifter odznak je klikací odkaz na VidRift */
    private Component link(Component c) {
        String url = pl.getConfig().getString("ranks.vidrift-url", "https://vidriftvideo.netlify.app");
        return c.clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(url))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c("&b&lVid&d&lRift\n&7Česká video platforma &8/ &7Czech video platform\n&eKlik / Click: &f" + url)));
    }
    private static String nameColor(Rank r) { return r == Rank.HRAC ? "&7" : r.color.replace("&l", ""); }

    private boolean glyphsEverywhere() { return pl.getConfig().getBoolean("ranks.badges-in-tab", true); }

    private int tabTick = 0;
    /** barevná vlna přes text (animace záhlaví) */
    private static Component wave(String text, int tick, boolean bold) {
        Component c = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            float h = ((i * 0.035f) + tick * 0.02f) % 1f;
            int rgb = java.awt.Color.HSBtoRGB(0.02f + 0.12f * (0.5f + 0.5f * (float) Math.sin(h * Math.PI * 2)), 0.75f, 1f) & 0xFFFFFF;
            Component ch = Component.text(String.valueOf(text.charAt(i)), net.kyori.adventure.text.format.TextColor.color(rgb));
            c = c.append(bold ? ch.decorate(net.kyori.adventure.text.format.TextDecoration.BOLD) : ch);
        }
        return c;
    }

    private static final String[][] TIPS = {
        {"Na Marsu skáčeš výš – využij nízkou gravitaci!", "Jump higher on Mars - use the low gravity!"},
        {"Zkus /emote hi a zamávej ostatním.", "Try /emote hi and wave to everyone."},
        {"V herně si zahraj automaty o mince.", "Play the arcade machines to earn coins."},
        {"Hudbu si pustíš přes hudební přehrávač v lobby.", "Play music with the jukebox in the lobby."},
        {"Po každé hře dostaneš XP a mince.", "You get XP and coins after every game."},
        {"Zpět do lobby se vrátíš příkazem /spawn.", "Return to the lobby with /spawn."}
    };

    /** celková doba hraní na serveru, např. „12 h 5 min“ nebo „35 min“ */
    @SuppressWarnings("deprecation")
    public static String playtime(Player p, boolean shortForm) {
        long min = p.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 1200L;   // ticky -> minuty
        long h = min / 60, m = min % 60;
        if (shortForm) return h > 0 ? h + "h " + m + "m" : m + "m";
        return h > 0 ? h + " h " + m + " min" : m + " min";
    }

    /** lišta XP k dalšímu levelu */
    private static String bar(int cur, int max, int len) {
        int f = max <= 0 ? 0 : Math.min(len, cur * len / max);
        return "&a" + "█".repeat(f) + "&8" + "█".repeat(len - f);
    }

    /** nejhezčí tab: logo, animovaný nadpis, osobní statistiky, tipy a info o serveru */
    public void tab(Player p) {
        boolean en = Lang.en(p);
        int on = Bukkit.getOnlinePlayers().size();
        int max = Bukkit.getMaxPlayers();
        int ping = p.getPing();
        String pc = ping < 60 ? "&a" : ping < 130 ? "&e" : "&c";
        double tps = Math.min(20.0, Bukkit.getTPS()[0]);
        String tc = tps >= 19 ? "&a" : tps >= 16 ? "&e" : "&c";
        int xp = pl.levels.xp(p), lvl = Levels.levelOf(xp), spent = 0;
        for (int i = 1; i < lvl; i++) spent += Levels.need(i);
        int cur = xp - spent, need = Levels.need(lvl);
        Rank r = of(p);
        String game = pl.games.of(p) == null ? "Lobby" : pl.games.of(p).type.display;
        String[] tip = TIPS[(tabTick / 60) % TIPS.length];

        Component logo = Component.text(String.valueOf((char) 0xE100)).font(FONT).color(NamedTextColor.WHITE);
        String line = "&8&m                                          ";
        Component header = Component.text("\n")
                .append(!declined.contains(p.getUniqueId()) ? logo : wave("♂ SQUARESTAR ♂", tabTick, true))
                .append(U.c("\n" + (en ? "&7Minigames on Mars &8• &blow gravity" : "&7Minihry na Marsu &8• &bnízká gravitace") + "\n" + line + "\n"))
                .append(U.c("&7" + (en ? "Rank" : "Hodnost") + ": " + r.color + name(p) + "  &8│  &7" + (en ? "Level" : "Úroveň") + ": &e" + lvl + "  &8│  &6" + Coins.ICON + " &e" + pl.coins.get(p) + "\n"))
                .append(U.c("&7" + (en ? "Played" : "Odehráno") + ": &b" + playtime(p, false) + "\n"))
                .append(U.c("&8[" + bar(cur, need, 20) + "&8] &7" + cur + "&8/&7" + need + " XP\n"));
        Component footer = U.c("\n" + line + "\n&7" + (en ? "Online" : "Online") + ": &a" + on + "&8/&7" + max
                + " &8│ &7Ping: " + pc + ping + " ms &8│ &7TPS: " + tc + String.format(java.util.Locale.ROOT, "%.1f", tps)
                + "\n&7" + (en ? "Playing" : "Hraješ") + ": &6" + game + "\n"
                + "&8» &e" + (en ? tip[1] : tip[0]) + " &8«\n")
                .append(wave("squarestar.netlify.app", tabTick, false)).append(Component.text("\n"));
        p.sendPlayerListHeaderAndFooter(header, footer);
    }

    // ---------------- práva podle ranku (bez LuckPerms) ----------------
    /** výchozí práva; jdou upravit v config.yml -> rank-permissions */
    private static final Map<Rank, List<String>> DEF = new EnumMap<>(Rank.class);
    static {
        List<String> helper = List.of("minecraft.command.kick", "minecraft.command.teleport", "minecraft.command.tp", "minecraft.command.list", "squarestar.helper");
        List<String> mod = new ArrayList<>(helper);
        mod.addAll(List.of("minecraft.command.ban", "minecraft.command.ban-ip", "minecraft.command.pardon", "minecraft.command.pardon-ip", "minecraft.command.banlist",
                "minecraft.command.spectate", "minecraft.command.gamemode", "minecraft.command.clear", "grim.alerts", "grim.alerts.enable-on-join", "grim.verbose", "grim.spectate", "squarestar.moderator"));
        List<String> builder = List.of("minecraft.command.gamemode", "minecraft.command.teleport", "minecraft.command.tp", "minecraft.command.give", "minecraft.command.time",
                "minecraft.command.weather", "minecraft.command.fill", "minecraft.command.setblock", "minecraft.command.clone", "squarestar.builder");
        List<String> admin = new ArrayList<>(mod);
        admin.addAll(builder);
        admin.addAll(List.of("squarestar.admin", "minecraft.command.whitelist", "minecraft.command.op", "minecraft.command.deop", "minecraft.command.effect",
                "minecraft.command.kill", "minecraft.command.say", "minecraft.command.difficulty", "minecraft.command.gamerule", "grim.*", "grim.exempt.false"));
        DEF.put(Rank.OWNER, admin); DEF.put(Rank.COOWNER, admin); DEF.put(Rank.ADMIN, admin); DEF.put(Rank.DEVELOPER, admin); DEF.put(Rank.MODERATOR, mod); DEF.put(Rank.HELPER, helper); DEF.put(Rank.BUILDER, builder);
    }
    /** je hráč (podle UUID) v týmu? – funguje i před připojením */
    public boolean staffByUuid(UUID id) {
        String r = data.getString("players." + id);
        return r != null && (r.equals("OWNER") || r.equals("COOWNER") || r.equals("ADMIN") || r.equals("DEVELOPER"));
    }

    public void applyPerms(Player p) {
        var old = perms.remove(p.getUniqueId());
        if (old != null) try { p.removeAttachment(old); } catch (IllegalArgumentException ignored) {}
        Rank r = of(p);
        List<String> list = pl.getConfig().isList("rank-permissions." + r.name().toLowerCase()) ? pl.getConfig().getStringList("rank-permissions." + r.name().toLowerCase()) : DEF.getOrDefault(r, List.of());
        if (list.isEmpty()) { p.updateCommands(); return; }
        var at = p.addAttachment(pl);
        for (String perm : list) { if (perm.startsWith("-")) at.setPermission(perm.substring(1), false); else at.setPermission(perm, true); }
        perms.put(p.getUniqueId(), at);
        p.updateCommands();
    }

    /** hráč z Bedrocku (Geyser/Floodgate) – nemá Java resource pack, dostane textové ranky */
    public static boolean bedrock(Player p) {
        try {
            Class<?> c = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = c.getMethod("getInstance").invoke(null);
            return (boolean) c.getMethod("isFloodgatePlayer", UUID.class).invoke(api, p.getUniqueId());
        } catch (Throwable t) { return p.getUniqueId().getMostSignificantBits() == 0; }
    }

    /** odkud hráč hraje: Java (PC) nebo Bedrock (mobil, konzole, Windows) */
    public static String platform(Player p) { return bedrock(p) ? " &8[&b☗ Bedrock&8]" : " &8[&a☕ Java&8]"; }

    /** týmy s jmenovkou jednoho hráče */
    public static final java.util.regex.Pattern OWN = java.util.regex.Pattern.compile("ss_s\\d\\d_[0-9a-f]{32}");
    private static void dropTeam(Player p) { String id = p.getUniqueId().toString().replace("-", ""); for (Team t : new ArrayList<>(Bukkit.getScoreboardManager().getMainScoreboard().getTeams())) if (OWN.matcher(t.getName()).matches() && t.getName().endsWith(id)) t.unregister(); }
    public void apply(Player p) {
        applyPerms(p);
        if (bedrock(p)) declined.add(p.getUniqueId());
        Rank r = of(p);
        boolean g = glyphsEverywhere();
        p.playerListName(Country.flag(p, g).append(badgeOf(p, r, g)).append(U.c(nameColor(r) + p.getName() + " " + pl.levels.tag(p).trim() + platform(p) + " &8⏱ &7" + playtime(p, true))));
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        // každý hráč má vlastní tým: společný tým podle ranku přepisoval odznak všem, kdo mají stejné pořadí (Owner a Co-owner, ženský tvar, úroveň)
        String tn = String.format("ss_s%02d_", r.sort) + p.getUniqueId().toString().replace("-", ""); Team was = sb.getEntryTeam(p.getName()); boolean hidden = was != null && was.getName().equals("ss_hidden");
        for (Team o : new ArrayList<>(sb.getTeams())) if (OWN.matcher(o.getName()).matches() && !o.getName().equals(tn) && (o == was || o.getName().endsWith(tn.substring(7)))) o.unregister();
        Team t = sb.getTeam(tn);
        if (t == null) t = sb.registerNewTeam(tn);
        // vždy přepsat (starý tým z dřívější verze by držel textový prefix)
        t.prefix(badgeOf(p, r, g));
        t.color(r == Rank.HRAC ? NamedTextColor.GRAY : NamedTextColor.WHITE);
        t.suffix(U.c(platform(p)));
        t.setCanSeeFriendlyInvisibles(false);   // neviditelný spoluhráč (emote) se nesmí zobrazit jako průhledný duch
        if (!t.hasEntry(p.getName()) && !hidden) t.addEntry(p.getName());   // schované jméno ve hře nesmí obnovení ranku odkrýt
    }

    @EventHandler public void join(PlayerJoinEvent e) {
        Team hid = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("ss_hidden"); if (hid != null) hid.removeEntry(e.getPlayer().getName());
        apply(e.getPlayer());
        Rank r = of(e.getPlayer());
        if (r != Rank.HRAC) e.joinMessage(U.c(r.color + name(e.getPlayer()) + " " + nameColor(r) + e.getPlayer().getName() + " &7přiletěl na Mars!"));
    }

    @EventHandler public void quit(PlayerQuitEvent e) { dropTeam(e.getPlayer()); packed.remove(e.getPlayer().getUniqueId()); declined.remove(e.getPlayer().getUniqueId()); perms.remove(e.getPlayer().getUniqueId()); }

    @EventHandler public void pack(PlayerResourcePackStatusEvent e) {
        if (!e.getID().equals(Pack.ID)) return;   // druhý (lobby HUD) pack sem nepatří
        if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) { packed.add(e.getPlayer().getUniqueId()); declined.remove(e.getPlayer().getUniqueId()); }
        else if (e.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED || e.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD || e.getStatus() == PlayerResourcePackStatusEvent.Status.DISCARDED) { packed.remove(e.getPlayer().getUniqueId()); declined.add(e.getPlayer().getUniqueId()); }
    }

    @EventHandler(priority = EventPriority.HIGH) public void chat(AsyncChatEvent e) {
        Rank r = of(e.getPlayer());
        String name = e.getPlayer().getName();
        String hod = cz.adrrex.squarestar.survival.Kral.tag(e.getPlayer().getUniqueId()), lvl = pl.levels.tag(e.getPlayer()) + (hod == null ? "" : hod);   // hodnost v království
        // automatický překlad: každý vidí zprávu ve svém jazyce (originál po najetí myší)
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(e.message());
        Translate.Res toEn = null, toCs = null;
        if (pl.getConfig().getBoolean("translate.chat", true) && Translate.worth(plain)) { toEn = Translate.to(plain, "en"); if (toEn != null && !toEn.src().startsWith("cs")) toCs = Translate.to(plain, "cs"); }
        final Translate.Res fEn = toEn, fCs = toCs;
        e.renderer((source, displayName, message0, viewer) -> {
            Component message = message0;
            if (viewer instanceof Player vp) {
                boolean wantEn = Lang.en(vp);
                Translate.Res tr = wantEn ? fEn : fCs;
                String src = fEn != null ? fEn.src() : "?";
                if (tr != null && !src.startsWith(wantEn ? "en" : "cs") && !tr.text().equalsIgnoreCase(plain))
                    message = Component.text(tr.text()).hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c((wantEn ? "&7Original: &f" : "&7Originál: &f") + plain.replace("&", "&&") + "\n&8" + (wantEn ? "translated automatically" : "přeloženo automaticky"))))
                            .append(U.c(" &8🌐"));
            }
            // pack je povinný (require-resource-pack) -> obrázek ranku ukazuj vždy; jen kdo pack odmítl, vidí text
            boolean glyph = !(viewer instanceof Player v) || !declined.contains(v.getUniqueId());
            Component head = pl.skins.head(source);
            Component plat = U.c(bedrock(source) ? "&b☗" : "&a☕").hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(U.c(bedrock(source) ? "&bHraje na Bedrocku" : "&aHraje na Javě")));
            return Component.text().append(Country.flag(source, glyph)).append(badgeOf(source, r, glyph)).build().append(plat).append(Component.text(" ")).append(head).append(Component.text(" ")).append(U.c(lvl + nameColor(r) + name + "&8: &f")).append(Emojis.apply(message, glyph && !(viewer instanceof Player vv && bedrock(vv))));
        });
    }
}
