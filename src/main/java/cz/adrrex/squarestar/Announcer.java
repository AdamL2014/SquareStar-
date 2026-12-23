package cz.adrrex.squarestar;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Automatické zprávy: každých pár minut server napíše tip nebo novinku – česky nebo anglicky podle jazyka hráče.
 * Vlastní zprávy jdou přidat do config.yml (announce.messages: "česky | english"). Interval: announce.minutes.
 */
public final class Announcer {
    private static final String[][] DEFAULT = {
            {"Napiš &e/hry &7a vyber si minihru – nejnovější jsou &bLyže &7a &cMars City&7!", "Type &e/hry &7and pick a minigame – the newest are &bSkiing &7and &cMars City&7!"},
            {"Na webu &bsquarestar.netlify.app &7je živá 3D mapa lobby. Přihlásíš se přes &e/web&7.", "Check the live 3D lobby map at &bsquarestar.netlify.app&7. Log in with &e/web&7."},
            {"Každý den si vyzvedni odměnu: &e/odmena", "Claim your daily reward every day: &e/odmena"},
            {"Hraješ s kamarády? Založ partu: &e/parta", "Playing with friends? Create a party: &e/parta"},
            {"Sbírej &6marsovské mince &7a kupuj si kosmetiku: &e/kosmetika", "Collect &6Mars Coins &7and buy cosmetics: &e/kosmetika"},
            {"Každý týden je &cRedstone týden&7 – postav nejlepší stroj a vyhraj!", "Every week there is a &cRedstone week&7 – build the best machine and win!"},
            {"Někdo podvádí nebo nadává? Nahlas ho: &e/report <hráč> <důvod>", "Someone cheating or being rude? Report them: &e/report <player> <reason>"},
            {"Jazyk změníš kdykoliv příkazem &e/jazyk", "You can change your language anytime with &e/jazyk"},
            {"Na Marsu je nízká gravitace – skákej opatrně! 🚀", "Mars has low gravity – jump carefully! 🚀"},
            {"Úkoly a úspěchy najdeš v &e/ukoly &7a &e/uspechy", "Find quests and achievements in &e/ukoly &7and &e/uspechy"},
    };
    private final SquareStar pl;
    private int i;

    public Announcer(SquareStar pl) {
        this.pl = pl;
        int min = Math.max(1, pl.getConfig().getInt("announce.minutes", 7));
        if (!pl.getConfig().getBoolean("announce.enabled", true)) return;
        Bukkit.getScheduler().runTaskTimer(pl, this::next, 20L * 60 * min, 20L * 60 * min);
    }

    private List<String[]> list() {
        List<String[]> l = new ArrayList<>();
        for (String s : pl.getConfig().getStringList("announce.messages")) { String[] p = s.split("\\|", 2); l.add(new String[]{p[0].trim(), p.length > 1 ? p[1].trim() : p[0].trim()}); }
        if (l.isEmpty() || pl.getConfig().getBoolean("announce.keep-default", true)) for (String[] d : DEFAULT) l.add(d);
        return l;
    }

    private void next() {
        if (Bukkit.getOnlinePlayers().isEmpty()) return;
        List<String[]> l = list();
        String[] m = l.get(i++ % l.size());
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean en = Lang.en(p);
            ChatFree.send(p, U.c((en ? "&6&l💡 TIP &8» &7" : "&6&l💡 TIP &8» &7") + (en ? m[1] : m[0])));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.4f, 1.6f);
        }
    }
}
