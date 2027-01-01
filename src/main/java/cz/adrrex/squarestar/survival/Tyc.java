package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.*;
import org.joml.*;

import java.util.ArrayList;
import java.util.List;
import java.lang.Math;

/** Selfie tyč: z ruky se vysune ve třech dílech a na konci drží mobil otočený na hráče. Vidí ji všichni kolem. */
final class Tyc {
    private static final float[] W = {.05f, .036f, .024f}; private static final Material[] M = {Material.BLACK_CONCRETE, Material.LIGHT_GRAY_CONCRETE, Material.WHITE_CONCRETE};
    private final Player p; private final List<Display> d = new ArrayList<>(); private final BukkitTask run; private int t, hit = -99; private boolean end;
    Tyc(SquareStar pl, Player p) {
        this.p = p; Location l = base(); for (int i = 0; i < 3; i++) { Material m = M[i]; d.add(l.getWorld().spawn(l, BlockDisplay.class, e -> { set(e); e.setBlock(m.createBlockData()); e.setTransformation(rod(0, 0, 0)); })); }
        String k = Telefon.kryt(p); ItemStack it = new ItemStack(Material.PAPER); var q = it.getItemMeta(); q.setItemModel(new NamespacedKey("squarestar", k.isEmpty() ? "mobil" : "mobil_" + k)); it.setItemMeta(q); d.add(l.getWorld().spawn(l, ItemDisplay.class, e -> { set(e); e.setItemStack(it); e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setTransformation(phone(.05f, .01f, 0)); }));
        Zvuk.at(l, "mobil.tyc", SoundCategory.PLAYERS, .8f, 1, 14, Sound.ITEM_SPYGLASS_USE); run = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1);
    }
    private static void set(Display e) { e.setPersistent(false); e.setTeleportDuration(2); e.setInterpolationDuration(2); e.setBrightness(new Display.Brightness(13, 13)); }
    /** ruka s rukojetí; tyč míří na místo kousek vpravo před očima */
    private Location base() { Location e = p.getEyeLocation(); Vector f = e.getDirection(), r = new Vector(-Math.cos(Math.toRadians(e.getYaw())), 0, -Math.sin(Math.toRadians(e.getYaw()))), u = r.clone().crossProduct(f); Location h = e.clone().add(r.clone().multiply(.36)).add(u.clone().multiply(-.42)).add(f.clone().multiply(.35)); Vector to = f.clone().multiply(1.75).add(r.multiply(.34)).add(u.multiply(-.12)).add(e.toVector()).subtract(h.toVector()); return h.setDirection(to); }
    private static Transformation rod(int i, float from, float len) { float w = W[i]; return new Transformation(new Vector3f(-w / 2, -w / 2, from), new Quaternionf(), new Vector3f(w, w, Math.max(.001f, len)), new Quaternionf()); }
    private static Transformation phone(float z, float s, float tilt) { return new Transformation(new Vector3f(0, s * .38f, z), new Quaternionf().rotateY((float) Math.PI).rotateX(tilt), new Vector3f(s, s, s), new Quaternionf()); }
    private void tick() {
        t++; if (!p.isOnline() || p.getWorld() != d.get(0).getWorld()) { remove(); return; } Location l = base(); for (Display e : d) e.teleport(l); if (end && t > 9) { remove(); return; }
        if (!end && t > 16 && t - hit > 6) return; float a = end ? 1 - t / 8f : Math.min(1, t / 14f), z = 0; for (int i = 0; i < 3; i++) { float k = Math.max(0, Math.min(1, a * 3 - i)); k = 1 - (1 - k) * (1 - k); float len = .48f * k; move(d.get(i), rod(i, z, len)); z += len; }
        float s = end ? .42f * Math.max(.02f, a) : .42f * Math.min(1, .25f + t / 6f); int h = t - hit; if (h >= 0 && h <= 6) s *= 1 + .16f * (float) Math.sin(h / 6.0 * Math.PI); move(d.get(3), phone(z + .02f, s, t < 16 && !end ? (16 - t) * .07f : 0));
    }
    private static void move(Display e, Transformation x) { e.setInterpolationDelay(0); e.setTransformation(x); }
    /** stisk spouště */
    void press() { hit = t; }
    void close() { if (end) return; end = true; t = 0; Zvuk.at(p.getLocation(), "mobil.tyc", SoundCategory.PLAYERS, .6f, 1.25f, 14, null); }
    void remove() { run.cancel(); d.forEach(Entity::remove); }
}
