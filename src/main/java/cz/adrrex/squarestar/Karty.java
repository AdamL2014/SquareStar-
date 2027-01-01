package cz.adrrex.squarestar;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** Okna s klikacími obrázkovými kartami. Karta je jeden znak písma karty.json (kreslí tools/web/karty.py) vysoký 7 řádků; název a počet hráčů se píšou přes ni. */
public final class Karty {
    private static final int W = 102, GAP = 4, ROWS = 7;
    private static final Key FONT = Key.key("squarestar", "karty");
    private static final Map<String, Character> ART = new HashMap<>();
    static {
        try (var in = Karty.class.getResourceAsStream("/karty.txt")) {
            char c = 0xE100; for (String n : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) ART.put(n.strip(), c++);
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    private Karty() { }
    /** pro mobil: šířka textu a posun kurzoru v pixelech */
    public static int wide(Component c) { return Hud.width(c); }
    public static Component move(int n) { return Hud.shift(n); }

    /** art = název obrázku, name = text na pruhu, badge = text vpravo nahoře (nebo null), tip = popis po najetí myší */
    public record Card(String art, String name, String badge, String tip, Runnable click) { }
    public static boolean has(String art) { return ART.containsKey(art); }
    /** tlačítko dole; click null = jen zavře okno */
    public record Btn(String label, Runnable click) { }

    /** otevře okno; false = nejde (Bedrock nebo chyba) a volající má použít náhradní menu */
    private static final Set<UUID> PHONE = new HashSet<>();                              // čí okno právě patří mobilu (má vlastní zvuky)
    /** okno mobilu: stejné karty, jen zvuky mobilu */
    public static boolean phone(SquareStar pl, Player p, String title, String intro, List<Card> cards, List<String> notes, Btn left) { PHONE.add(p.getUniqueId()); try { return open(pl, p, title, intro, cards, notes, left); } finally { PHONE.remove(p.getUniqueId()); } }
    private static void click(Player p, boolean ph, String name, float vol, float pitch) { if (ph) cz.adrrex.squarestar.survival.Zvuk.phone(p, name); else p.playSound(p, Sound.UI_BUTTON_CLICK, vol, pitch); }
    public static boolean open(SquareStar pl, Player p, String title, String intro, List<Card> cards, List<String> notes, Btn left) {
        boolean ph = PHONE.contains(p.getUniqueId());
        if (Ranks.bedrock(p)) return false;
        try {
            List<DialogBody> body = new ArrayList<>();
            if (intro != null) body.add(DialogBody.plainMessage(text(p, intro), 360));
            body.add(DialogBody.plainMessage(grid(pl, p, cards), 460));
            if (!notes.isEmpty()) { Component t = Component.empty(); for (int i = 0; i < notes.size(); i++) t = (i == 0 ? t : t.append(Component.newline())).append(text(p, notes.get(i))); body.add(DialogBody.plainMessage(t, 420)); }
            ActionButton close = ActionButton.create(text(p, "&fZavřít"), null, 120, ph ? DialogAction.customClick((v, a) -> run(pl, p, () -> click(p, true, "zavrit", 1, 1)), once()) : null);
            DialogType type = left == null ? DialogType.notice(close) : DialogType.confirmation(ActionButton.create(text(p, left.label), null, 150, DialogAction.customClick((v, a) -> run(pl, p, () -> { if (ph) click(p, true, "zpet", 1, 1); left.click.run(); }), once())), close);
            Dialog d = Dialog.create(f -> f.empty().base(DialogBase.builder(text(p, title)).canCloseWithEscape(true).body(body).build()).type(type));
            p.showDialog(d); if (!ph) click(p, false, "", 0.6f, 1.4f); return true;
        } catch (Throwable t) { pl.getLogger().warning("Okno s kartami: " + t); return false; }
    }
    private static ClickCallback.Options once() { return ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build(); }
    private static void run(SquareStar pl, Player p, Runnable r) { Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline()) r.run(); }); }
    /** rovnou přeložený text, aby šel změřit */
    private static Component text(Player p, String s) { return I18n.fix(U.c(Lang.t(p, s)), p); }

    private static Component grid(SquareStar pl, Player p, List<Card> cards) {
        boolean ph = PHONE.contains(p.getUniqueId());
        int n = cards.size(), cols = n > 6 ? 4 : n == 4 ? 2 : Math.min(3, n);
        List<ClickEvent> click = new ArrayList<>(); List<Component> name = new ArrayList<>(), tip = new ArrayList<>(), badge = new ArrayList<>();
        for (Card c : cards) {
            click.add(ClickEvent.callback(a -> run(pl, p, () -> { click(p, ph, "klik", 0.7f, 1.2f); c.click.run(); }), once()));
            name.add(fit(text(p, "&f" + c.name))); badge.add(c.badge == null ? null : text(p, c.badge));
            Component t = text(p, "&f&l" + c.name); if (c.tip != null) for (String l : c.tip.split("\n")) t = Component.text().append(t).append(Component.newline()).append(text(p, l)).build();
            tip.add(t);
        }
        TextComponent.Builder out = Component.text();
        for (int r = 0; r < n; r += cols) for (int line = 0; line < ROWS; line++) {
            if (r + line > 0) out.append(Component.newline());
            for (int i = r; i < Math.min(n, r + cols); i++) {
                if (i > r) out.append(Hud.shift(GAP));
                TextComponent.Builder b = Component.text().clickEvent(click.get(i)).hoverEvent(HoverEvent.showText(tip.get(i)));
                if (line == 0) b.append(Component.text(String.valueOf(ART.get(cards.get(i).art)), NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none())).append(Hud.shift(-1));
                else if (line == 1 && badge.get(i) != null) { int w = Hud.width(badge.get(i)); b.append(Hud.shift(W - 5 - w)).append(badge.get(i)).append(Hud.shift(5)); }
                else if (line == ROWS - 1) { int w = Hud.width(name.get(i)), l = (W - w) / 2; b.append(Hud.shift(l)).append(name.get(i)).append(Hud.shift(W - w - l)); }
                else b.append(Hud.shift(W));
                out.append(b.build());
            }
        }
        return out.build();
    }
    /** moc dlouhý název zkrátí, aby nepřetekl přes okraj karty */
    private static Component fit(Component c) {
        if (Hud.width(c) <= W - 6) return c;
        String s = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c);
        while (s.length() > 1 && Hud.width(Component.text(s + "…")) > W - 6) s = s.substring(0, s.length() - 1).stripTrailing();
        return Component.text(s + "…", NamedTextColor.WHITE);
    }
}
