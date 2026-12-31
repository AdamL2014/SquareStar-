package cz.adrrex.squarestar;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import net.kyori.adventure.translation.Translator;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Celý server v angličtině pro hráče s anglickou hrou.
 * U.c() u českého textu vytvoří „překládací“ komponentu; Paper ji při odesílání KAŽDÉMU hráči přeloží podle jazyka jeho hry
 * (chat, titulky, action bar, bossbar, předměty, menu, hologramy, jména NPC…). Čeština zůstává pro hráče s CZ/SK hrou.
 * Překlad: 1) uložený překlad, 2) slovník Lang, 3) Google překladač na pozadí (výsledek se uloží do squarestar-data/translate-en.yml).
 */
public final class I18n implements Translator {
    private static final String PFX = "ss:";
    private static final LegacyComponentSerializer LEG = LegacyComponentSerializer.legacyAmpersand();
    private static final Pattern CZ = Pattern.compile("[ěščřžýáíéůúťďňĚŠČŘŽÝÁÍÉŮÚŤĎŇ]");
    private static final Pattern CZW = Pattern.compile("(?iu)\\b(a|je|na|se|ve|do|za|od|pro|jsi|máš|tvůj|tvoje|hra|hry|hráč|hráči|kolo|vyhrál|zbývá|obchod|kup|koupit|cena|zpět|zavřít|nastavení|jazyk|mince|kreditů|úroveň|klikni|vyber|hrát|nový|nová|nové|další|minihra|minihry|lobby|tým|týmy|vítěz|konec|start|čekání|ostatní|pravý|levý|klik|dostaneš|neměl|nemáš|jen|už|ještě|teď|kdo|co|kde|když|nebo|ale|tady|tam|své|svůj|tě|ti|si)\\b");
    private static final Map<String, String> EN = new ConcurrentHashMap<>();
    private static final Map<String, String> SK = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_SK = ConcurrentHashMap.newKeySet();
    private static File fileSk;
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    /** značky se nepřekládají (Google dělal z „VidRift“ „AtRift“) */
    private static final Set<String> BRAND = Set.of("Vid", "Rift", "VidRift", "SquareStar", "SQUARESTAR", "AdrrexAI", "Adrrex", "AdrrexStudio");
    private static boolean on;
    private static File file;
    private static SquareStar pl;
    private static volatile boolean dirty;

    public static void enable(SquareStar p) {
        pl = p;
        if (!p.getConfig().getBoolean("translate.server", true)) return;
        file = p.dataFile("translate-en.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String k : y.getKeys(false)) { String cs = y.getString(k + ".cs"), en = y.getString(k + ".en"); if (cs != null && en != null) EN.put(cs, cs.contains("Vid&d&lRift") ? en.replaceAll("\\p{L}+(?=&d&lRift)", "Vid") : en); }
        fileSk = p.dataFile("translate-sk.yml");
        YamlConfiguration ys = YamlConfiguration.loadConfiguration(fileSk);
        for (String k : ys.getKeys(false)) { String cs = ys.getString(k + ".cs"), sk = ys.getString(k + ".sk"); if (cs != null && sk != null) SK.put(cs, sk); }
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler public void join(org.bukkit.event.player.PlayerJoinEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> apply(e.getPlayer()), 5); }
            @org.bukkit.event.EventHandler public void loc(org.bukkit.event.player.PlayerLocaleChangeEvent e) { Bukkit.getScheduler().runTaskLater(pl, () -> apply(e.getPlayer()), 1); }
        }, p);
        GlobalTranslator.translator().addSource(new I18n());
        on = true;
        Bukkit.getScheduler().runTaskTimerAsynchronously(p, I18n::save, 20L * 60, 20L * 60);
        // předměty v inventáři hráče Paper sám nepřekládá -> přeložíme je podle jazyka hráče (a Čechům vrátíme barvy)
        Bukkit.getScheduler().runTaskTimer(p, () -> { for (org.bukkit.entity.Player pl : Bukkit.getOnlinePlayers()) items(pl); }, 10, 10);
        p.getLogger().info("Preklad serveru do anglictiny zapnut (" + EN.size() + " ulozenych prekladu)");
    }

    /** je v textu čeština? (diakritika nebo běžné české slovo) */
    public static boolean czech(String s) {
        if (s == null || s.length() < 2) return false;
        String plain = s.replaceAll("[&§][0-9a-fk-orx#]", "");
        return CZ.matcher(plain).find() || CZW.matcher(plain).find();
    }

    /** komponenta, kterou Paper přeloží podle jazyka příjemce */
    public static Component wrap(String s) {
        Component cz = LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
        if (!on || !czech(s)) return cz;
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(cz);
        return Component.translatable(PFX + s, plain).decoration(TextDecoration.ITALIC, false);
    }

    @Override public Key name() { return Key.key("squarestar", "i18n"); }
    @Override public MessageFormat translate(String key, Locale locale) { return null; }

    @Override public Component translate(TranslatableComponent c, Locale locale) {
        if (!c.key().startsWith(PFX)) return null;
        String cs = c.key().substring(PFX.length());
        String lang = locale == null ? "cs" : locale.getLanguage();
        String out = "cs".equals(lang) ? cs : "sk".equals(lang) ? slovak(cs) : english(cs);
        Component r = LEG.deserialize(out).decoration(TextDecoration.ITALIC, false);
        // klik a najetí myší zůstanou (dřív se při překladu ztratily a „KLIKNI SEM“ nic nedělalo)
        if (c.clickEvent() != null) r = r.clickEvent(c.clickEvent());
        if (c.hoverEvent() != null) r = r.hoverEvent(c.hoverEvent());
        if (c.insertion() != null) r = r.insertion(c.insertion());
        return c.children().isEmpty() ? r : r.append(c.children());
    }

    private static void items(org.bukkit.entity.Player p) {
        String code = Lang.code(p);
        Locale loc = code.equals("en") ? Locale.ENGLISH : code.equals("sk") ? Locale.forLanguageTag("sk") : Locale.forLanguageTag("cs");
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            org.bukkit.inventory.ItemStack it = inv.getItem(i);
            if (it == null || !it.hasItemMeta()) continue;
            var m = it.getItemMeta(); boolean ch = false, wait = false;
            if (m.hasDisplayName() && has(m.displayName())) { Component r = render(m.displayName(), loc); if (r == null) wait = true; else { m.displayName(r); ch = true; } }
            if (m.hasLore()) { java.util.List<Component> l = new java.util.ArrayList<>(); boolean lc = false;
                for (Component c : java.util.Objects.requireNonNull(m.lore())) { if (has(c)) { Component r = render(c, loc); if (r == null) { wait = true; l.add(c); } else { l.add(r); lc = true; } } else l.add(c); }
                if (lc) { m.lore(l); ch = true; } }
            if (ch && !wait) { it.setItemMeta(m); if (i < 36) join(inv, i); }
        }
    }
    /** právě sebraný předmět se kvůli textu nesložil se stejnými v inventáři – po přeložení ho k nim přidáme */
    private static void join(org.bukkit.inventory.PlayerInventory inv, int i) {
        var it = inv.getItem(i); if (it == null) return; int left = it.getAmount();
        for (int j = 0; j < 36 && left > 0; j++) { var o = j == i ? null : inv.getItem(j); if (o == null || o.getAmount() >= o.getMaxStackSize() || !o.isSimilar(it)) continue; int n = Math.min(left, o.getMaxStackSize() - o.getAmount()); inv.setItem(j, o.asQuantity(o.getAmount() + n)); left -= n; }
        if (left != it.getAmount()) inv.setItem(i, left == 0 ? null : it.asQuantity(left));
    }
    /** přeloží text podle jazyka zvoleného na serveru (ne podle jazyka hry) – tabule se tak už nepřeloží špatně */
    public static Component fix(Component c, org.bukkit.entity.Player p) {
        if (!on || c == null || !has(c)) return c;
        String code = Lang.code(p);
        Locale loc = code.equals("en") ? Locale.ENGLISH : code.equals("sk") ? Locale.forLanguageTag("sk") : Locale.forLanguageTag("cs");
        return GlobalTranslator.render(c, loc);
    }
    private static boolean has(Component c) {
        if (c instanceof TranslatableComponent t && t.key().startsWith(PFX)) return true;
        for (Component x : c.children()) if (has(x)) return true;
        return false;
    }
    /** null = anglický překlad ještě není hotový (zkusíme příště) */
    private static Component render(Component c, Locale loc) {
        if (!loc.getLanguage().equals("cs") && !ready(c, loc.getLanguage())) return null;
        return GlobalTranslator.render(c, loc);
    }
    private static boolean ready(Component c, String lang) {
        Map<String, String> m = lang.equals("sk") ? SK : EN;
        if (c instanceof TranslatableComponent t && t.key().startsWith(PFX)) { String cs = t.key().substring(PFX.length()); if (!m.containsKey(cs)) { if (lang.equals("sk")) slovak(cs); else english(cs); if (!m.containsKey(cs)) return false; } }
        for (Component x : c.children()) if (!ready(x, lang)) return false;
        return true;
    }

    /** anglická verze textu (bez čekání – chybějící překlad se doplní na pozadí, mezitím slovník/čeština) */
    public static String english(String cs) {
        String hit = EN.get(cs);
        if (hit != null) return hit;
        String dict = Lang.toEn(cs);
        if (!czech(dict)) { EN.put(cs, dict); return dict; }
        if (PENDING.add(cs)) Bukkit.getScheduler().runTaskAsynchronously(pl, () -> fetch(cs));
        return dict;
    }

    /** slovenská verze (Google na pozadí, mezitím čeština – Slováci jí rozumí) */
    public static String slovak(String cs) {
        String hit = SK.get(cs);
        if (hit != null) return hit;
        if (PENDING_SK.add(cs)) Bukkit.getScheduler().runTaskAsynchronously(pl, () -> { try { String sk = segments(cs, "sk"); if (!sk.isBlank()) { SK.put(cs, sk); dirty = true; } } catch (Exception ignored) { } finally { PENDING_SK.remove(cs); } });
        return cs;
    }
    /** volba z /jazyk má přednost: Paperu nastavíme jazyk hráče, podle kterého pak překládá úplně všechno */
    public static void apply(org.bukkit.entity.Player p) {
        String v = p.getPersistentDataContainer().get(new org.bukkit.NamespacedKey("squarestar", "lang"), org.bukkit.persistence.PersistentDataType.STRING);
        if (v == null) return;
        Locale want = v.equals("en") ? Locale.US : v.equals("sk") ? Locale.forLanguageTag("sk-SK") : Locale.forLanguageTag("cs-CZ");
        if (p.locale().getLanguage().equals(want.getLanguage())) return;
        try {
            Object h = p.getClass().getMethod("getHandle").invoke(p);
            for (Class<?> c = h.getClass(); c != null; c = c.getSuperclass()) {
                try { java.lang.reflect.Field f = c.getDeclaredField("adventure$locale"); f.setAccessible(true); f.set(h, want);
                    try { java.lang.reflect.Field g = c.getDeclaredField("language"); g.setAccessible(true); g.set(h, want.toString().toLowerCase()); } catch (NoSuchFieldException ignored) { }
                    // jazyk, podle kterého Paper překládá při odesílání paketů (atribut síťového spojení)
                    try {
                        Object conn = field(h, "connection");                 // ServerGamePacketListenerImpl
                        Object net = field(conn, "connection");               // Connection
                        Object ch = field(net, "channel");                    // netty Channel
                        Class<?> pa = Class.forName("io.papermc.paper.adventure.PaperAdventure", true, Bukkit.getServer().getClass().getClassLoader());
                        Object key = pa.getField("LOCALE_ATTRIBUTE").get(null);
                        Object attr = ch.getClass().getMethod("attr", Class.forName("io.netty.util.AttributeKey", true, ch.getClass().getClassLoader())).invoke(ch, key);
                        attr.getClass().getMethod("set", Object.class).invoke(attr, want);
                    } catch (Exception ex) { pl.getLogger().warning("Jazyk spojeni " + p.getName() + ": " + ex); }
                    if (System.getProperty("ssdebug") != null) pl.getLogger().info("Jazyk " + p.getName() + " -> " + want + " (locale() = " + p.locale() + ")");
                    break; } catch (NoSuchFieldException ignored) { }
            }
        } catch (Exception ex) { pl.getLogger().warning("Jazyk hrace " + p.getName() + " nejde nastavit: " + ex); }
    }
    private static Object field(Object o, String name) throws Exception {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try { java.lang.reflect.Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(o); } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }
    private static String segments(String cs, String tl) {
        Matcher m = Pattern.compile("((?:[&§][0-9a-fk-orx])*)([^&§]*)").matcher(cs);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            if (m.group(0).isEmpty()) { if (m.end() >= cs.length()) break; continue; }
            String codes = m.group(1), txt = m.group(2);
            b.append(codes);
            if (txt.isBlank() || BRAND.contains(txt.trim()) || !txt.matches(".*\\p{L}{2,}.*")) { b.append(txt); continue; }
            String lead = txt.replaceAll("^(\\s*).*$", "$1"), trail = txt.replaceAll("^.*?(\\s*)$", "$1");
            Translate.Res r = Translate.to(txt.trim(), tl);
            b.append(lead).append(r == null ? txt.trim() : r.text()).append(trail);
        }
        return b.toString();
    }
    /** přeloží každý barevný úsek zvlášť, ať barvy zůstanou na svém místě */
    private static void fetch(String cs) {
        try {
            Matcher m = Pattern.compile("((?:[&§][0-9a-fk-orx])*)([^&§]*)").matcher(cs);
            StringBuilder b = new StringBuilder();
            while (m.find()) {
                if (m.group(0).isEmpty()) { if (m.end() >= cs.length()) break; continue; }
                String codes = m.group(1), txt = m.group(2);
                b.append(codes);
                if (txt.isBlank() || BRAND.contains(txt.trim()) || !czech(txt) && !txt.matches(".*\\p{L}{3,}.*")) { b.append(txt); continue; }
                String lead = txt.replaceAll("^(\\s*).*$", "$1"), trail = txt.replaceAll("^.*?(\\s*)$", "$1");
                Translate.Res r = Translate.to(txt.trim(), "en");
                b.append(lead).append(r == null ? Lang.toEn(txt.trim()) : r.text()).append(trail);
            }
            String en = b.toString();
            if (!en.isBlank()) { EN.put(cs, en); dirty = true; }
        } catch (Exception ignored) {
        } finally { PENDING.remove(cs); }
    }

    public static synchronized void save() {
        if (!dirty || file == null) return;
        dirty = false;
        YamlConfiguration y = new YamlConfiguration();
        int i = 0;
        for (Map.Entry<String, String> e : EN.entrySet()) { y.set("t" + i + ".cs", e.getKey()); y.set("t" + i + ".en", e.getValue()); i++; }
        try { y.save(file); } catch (Exception ex) { pl.getLogger().warning("translate-en.yml: " + ex.getMessage()); }
        YamlConfiguration ys = new YamlConfiguration(); int j = 0;
        for (Map.Entry<String, String> e : SK.entrySet()) { ys.set("t" + j + ".cs", e.getKey()); ys.set("t" + j + ".sk", e.getValue()); j++; }
        try { if (fileSk != null) ys.save(fileSk); } catch (Exception ex) { pl.getLogger().warning("translate-sk.yml: " + ex.getMessage()); }
    }
}
