package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.concurrent.ThreadLocalRandom;

/** Vlastní zvuky z resource packu (vyrábí je tools/zvuky/zvuky.py). Bedrock je nemá, proto dostane podobný zvuk z Minecraftu. */
public final class Zvuk {
    public static final NamespacedKey QUIET = U.key("mobil_ticho");
    private Zvuk() { }
    /** zvuk ve světě: slyší ho všichni v dosahu */
    static void at(Location l, String name, SoundCategory cat, float vol, float pitch, double range, Sound bedrock) {
        float pi = pitch * (.95f + ThreadLocalRandom.current().nextFloat() * .10f); double r = range * Math.max(1, vol); 
        for (Player p : l.getWorld().getPlayers()) { if (p.getLocation().distanceSquared(l) > r * r) continue; if (Ranks.bedrock(p)) { if (bedrock != null) p.playSound(l, bedrock, cat, vol, pi); } else p.playSound(l, "squarestar:" + name, cat, vol, pi); }
    }
    static void block(Location l, String name, float vol, double range) { at(l, "nabytek." + name, SoundCategory.BLOCKS, vol, 1, range, null); }
    public static boolean quiet(Player p) { return p.getPersistentDataContainer().has(QUIET); }
    /** zvuk mobilu slyší jen jeho majitel (a jde v mobilu vypnout) */
    public static void phone(Player p, String name) { if (!quiet(p)) p.playSound(p, Ranks.bedrock(p) ? "minecraft:ui.button.click" : "squarestar:mobil." + name, SoundCategory.MASTER, .7f, 1); }
    static void toggle(Player p) { var d = p.getPersistentDataContainer(); if (quiet(p)) { d.remove(QUIET); phone(p, "zprava"); } else d.set(QUIET, PersistentDataType.BYTE, (byte) 1); }
}
