package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * 3D postavy NPC v lobby. Každá má kostru (tělo, hlava, ruce, nohy, doplněk) z modelů {@code npc3d_<id>_<část>}
 * a vlastní animaci. Mannequin zůstává jen jako neviditelná klikací postava – všechny klikací obsluhy fungují beze změny.
 * NPC dostane model přes scoreboard tag {@code ss_model:<id>}.
 */
public final class NpcModels {
    static final String TAG = "ss_n3d";
    private static final int STEP = 3;                     // každé 3 ticky nová póza, klient mezi nimi plynule interpoluje
    private static final float UNIT = 0.94f / 16f, SCALE = 2 * 0.94f, LIFT = 1.6f;   // LIFT = výška podstavce
    private static final Vector3f HIP = new Vector3f(0, 9, 0);

    /** výška modelu (kvůli cedulce) */
    private static final Map<String, Float> HEIGHT = Map.ofEntries(Map.entry("pvp", 35f), Map.entry("battle", 33f), Map.entry("hide", 29f), Map.entry("race", 34f), Map.entry("fun", 40f),
            Map.entry("survival", 34f), Map.entry("redstone", 39f), Map.entry("vidrift", 33f), Map.entry("ai", 40f), Map.entry("rocket", 36f), Map.entry("knight", 37f));
    private static final String[] GROUPS = {"body", "head", "armr", "arml", "legr", "legl", "ex", "ped", "ring"};

    private static final class Rig {
        final Mannequin npc; final String id; final float baseYaw; final int seed;
        final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); final Map<String, Vector3f> pivots;
        final ItemStack[] look = new ItemStack[5]; Mannequin bedrock;
        float yaw, headYaw, headPitch; int greet = -1000, away = 100; boolean labelled;
        Rig(Mannequin n, String i) { npc = n; id = i; baseYaw = yaw = n.getLocation().getYaw(); seed = n.getEntityId() * 37; pivots = pivots(i); }
    }
    /** póza: rotace dílů (rad) a posuny (v jednotkách modelu) */
    private static final class Pose { final Map<String, float[]> r = new HashMap<>(), o = new HashMap<>(); float dy;
        void rot(String g, double x, double y, double z) { r.put(g, new float[]{(float) x, (float) y, (float) z}); }
        void off(String g, double x, double y, double z) { o.put(g, new float[]{(float) x, (float) y, (float) z}); } }

    private final SquareStar pl; private final Map<UUID, Rig> rigs = new HashMap<>();

    public NpcModels(SquareStar pl) {
        this.pl = pl;
        for (Entity e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        Bukkit.getScheduler().runTaskTimer(pl, this::scan, 45, 10);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 45, STEP);
    }

    static Map<String, Vector3f> pivots(String id) {
        Map<String, Vector3f> m = new HashMap<>();
        m.put("body", new Vector3f(0, 9, 0)); m.put("head", new Vector3f(0, id.equals("fun") ? 9 : 19, 0));
        float ax = id.equals("fun") ? 9.6f : id.equals("ai") ? 10 : 6.5f, ay = id.equals("fun") ? 18 : id.equals("ai") ? 15 : 17.5f;
        m.put("armr", new Vector3f(ax, ay, 0)); m.put("arml", new Vector3f(-ax, ay, 0));
        m.put("legr", new Vector3f(2.5f, 9, 0)); m.put("legl", new Vector3f(-2.5f, 9, 0));
        m.put("ex", new Vector3f(0, id.equals("fun") ? 10 : id.equals("ai") ? 14 : 9, 0));
        m.put("ped", new Vector3f(0, 0, 0)); m.put("ring", new Vector3f(0, 0, 0));
        return m;
    }

    // ---------------- nasazení ----------------
    private void scan() {
        for (Mannequin m : pl.mars.getEntitiesByClass(Mannequin.class)) {
            if (rigs.containsKey(m.getUniqueId())) continue;
            for (String t : m.getScoreboardTags()) if (t.startsWith("ss_model:")) { attach(m, t.substring(9)); break; }
        }
        for (var it = rigs.values().iterator(); it.hasNext(); ) { Rig r = it.next();
            if (r.npc.isValid()) { label(r); bedrock(r); continue; }
            for (ItemDisplay d : r.parts.values()) d.remove();
            if (r.bedrock != null) r.bedrock.remove();
            it.remove(); }
    }
    private void attach(Mannequin m, String id) {
        if (!HEIGHT.containsKey(id)) return;
        Rig r = new Rig(m, id);
        var eq = m.getEquipment();
        r.look[0] = eq.getHelmet(); r.look[1] = eq.getChestplate(); r.look[2] = eq.getLeggings(); r.look[3] = eq.getBoots(); r.look[4] = eq.getItemInMainHand();
        eq.clear(); m.setInvisible(true); m.setGlowing(false);
        Location l = m.getLocation(); l.setYaw(0); l.setPitch(0);
        for (String g : GROUPS) {
            if (g.startsWith("leg") && id.equals("ai")) continue;                      // robot se vznáší
            if (g.equals("body") && id.equals("fun")) continue;                         // TNT je celé hlava
            if (g.equals("ex") && !Set.of("race", "fun", "ai", "knight").contains(id)) continue;
            ItemStack it = new ItemStack(Material.PAPER); var meta = it.getItemMeta(); meta.setItemModel(new NamespacedKey("squarestar", "npc3d_" + id + "_" + g)); it.setItemMeta(meta);
            r.parts.put(g, l.getWorld().spawn(l, ItemDisplay.class, d -> { d.setItemStack(it); d.setPersistent(false); d.addScoreboardTag(TAG);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setViewRange(1.6f); d.setInterpolationDuration(STEP);
                d.setBrightness(new Display.Brightness(13, 15)); }));                    // v kopuli je šero – postavy ať jsou vždy čitelné
        }
        rigs.put(m.getUniqueId(), r);
        pose(r, Bukkit.getCurrentTick(), null);
    }
    /** cedulku posune nad hlavu modelu */
    private void label(Rig r) {
        if (r.labelled) return;
        float up = (HEIGHT.get(r.id) + LIFT) * UNIT - 1.8f + 0.22f; boolean any = false;
        for (Entity e : r.npc.getPassengers()) if (e instanceof TextDisplay d) { any = true; var t = d.getTransformation();
            d.setTransformation(new Transformation(new Vector3f(0, up, 0), t.getLeftRotation(), t.getScale(), t.getRightRotation())); }
        if (any) r.labelled = true;
    }
    /** Bedrock 3D modely z Java packu nevidí -> dostane původní postavu v obleku */
    private void bedrock(Rig r) {
        for (Player p : pl.mars.getPlayers()) { if (!Ranks.bedrock(p)) continue;
            if (r.bedrock == null || !r.bedrock.isValid()) r.bedrock = pl.mars.spawn(r.npc.getLocation(), Mannequin.class, m -> {
                m.setVisibleByDefault(false); m.setPersistent(false); m.setInvulnerable(true); m.setSilent(true); m.setCollidable(false); m.setImmovable(true); m.setAI(false); m.setCustomNameVisible(false); m.setDescription(null);
                m.setProfile(r.npc.getProfile()); var q = m.getEquipment(); q.setHelmet(r.look[0]); q.setChestplate(r.look[1]); q.setLeggings(r.look[2]); q.setBoots(r.look[3]); q.setItemInMainHand(r.look[4]);
                for (String t : r.npc.getScoreboardTags()) if (!t.startsWith("ss_model:")) m.addScoreboardTag(t);
                m.addScoreboardTag(TAG); });
            p.showEntity(pl, r.bedrock); }
    }

    // ---------------- animace ----------------
    private void tick() {
        if (pl.mars.getPlayers().isEmpty()) return;
        int t = Bukkit.getCurrentTick();
        for (Rig r : rigs.values()) {
            if (!r.npc.isValid()) continue;
            Location l = r.npc.getLocation(); Player near = null; double best = 40 * 40;
            for (Player p : pl.mars.getPlayers()) { if (p.getGameMode() == GameMode.SPECTATOR) continue; double d = p.getLocation().distanceSquared(l); if (d < best) { best = d; near = p; } }
            if (near == null) continue;                                                // nikdo poblízku -> nic neposíláme
            if (best < 5 * 5) { if (r.away > 60 / STEP) r.greet = t; r.away = 0; } else r.away++;   // přišel hráč -> pozdraví
            pose(r, t, best < 12 * 12 ? near : null);
        }
    }
    private static float wrap(float a) { a %= (float) (2 * Math.PI); return a > Math.PI ? a - (float) (2 * Math.PI) : a < -Math.PI ? a + (float) (2 * Math.PI) : a; }
    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    private void pose(Rig r, int tick, Player look) {
        float t = tick + r.seed % 200, wantY = 0, wantP = 0;
        Location l = r.npc.getLocation();
        if (look != null) { var e = look.getEyeLocation(); double dx = e.getX() - l.getX(), dz = e.getZ() - l.getZ(), dy = e.getY() - (l.getY() + 24 * UNIT);
            wantY = wrap((float) Math.atan2(-dx, dz) - (float) Math.toRadians(r.baseYaw)); wantP = (float) Math.max(-0.45, Math.min(0.45, Math.atan2(dy, Math.hypot(dx, dz)))); }
        else wantY = (float) (Math.sin(t * 0.017) * 0.45 + Math.sin(t * 0.0071) * 0.2);   // nikdo u něj není -> rozhlíží se
        // tělo se natočí jen trochu, zbytek dotočí hlava
        float by = Math.max(-0.7f, Math.min(0.7f, wantY * 0.45f)); r.yaw += (by - r.yaw) * 0.12f;
        float hy = Math.max(-1.0f, Math.min(1.0f, wantY - r.yaw)); r.headYaw += (hy - r.headYaw) * 0.25f; r.headPitch += (wantP - r.headPitch) * 0.25f;
        float g = (tick - r.greet) / 46f; if (g < 0 || g > 1) g = -1;                        // 0..1 průběh pozdravu
        Pose p = animate(r.id, t, g);
        float[] h = p.r.getOrDefault("head", new float[3]);
        p.rot("head", h[0] + r.headPitch * (r.id.equals("fun") ? 0.25f : 1), h[1] - r.headYaw, h[2]);

        float th = (float) Math.PI - (float) Math.toRadians(r.baseYaw) - r.yaw;
        Quaternionf root = new Quaternionf().rotateY(th), flip = new Quaternionf().rotateY((float) Math.PI);   // ItemDisplay otáčí model o 180° -> vyrušit
        Quaternionf pedestal = new Quaternionf().rotateY((float) Math.PI - (float) Math.toRadians(r.baseYaw));
        Quaternionf body = q(p.r.get("body"));
        for (var en : r.parts.entrySet()) {
            String k = en.getKey(); ItemDisplay d = en.getValue(); if (!d.isValid()) continue;
            Quaternionf local = q(p.r.get(k)); Vector3f pos = new Vector3f(r.pivots.get(k)); float[] o = p.o.get(k); if (o != null) pos.add(o[0], o[1], o[2]);
            Quaternionf rot;
            if (k.equals("ped") || k.equals("ring")) { rot = k.equals("ring") ? new Quaternionf(pedestal).rotateY(t * 0.02f) : new Quaternionf(pedestal); }
            else if (k.startsWith("leg")) { rot = new Quaternionf(root).mul(local); pos.y += LIFT; root.transform(pos); }
            else { pos.sub(HIP); body.transform(pos); pos.add(HIP); pos.y += p.dy + LIFT; root.transform(pos); rot = new Quaternionf(root).mul(body); if (!k.equals("body")) rot.mul(local); }
            pos.mul(UNIT); rot.mul(flip);
            d.setInterpolationDelay(0); d.setInterpolationDuration(STEP);
            d.setTransformation(new Transformation(pos, rot, new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
        }
    }
    private static Quaternionf q(float[] a) { return a == null ? new Quaternionf() : new Quaternionf().rotateX(a[0]).rotateY(a[1]).rotateZ(a[2]); }

    /** vlastní klidová animace každé postavy; g = 0..1 pozdrav příchozímu hráči, -1 = nezdraví */
    static Pose animate(String id, float t, float g) {
        Pose p = new Pose(); double b = Math.sin(t * 0.09), b2 = Math.sin(t * 0.09 + 1.1);
        float w = g < 0 ? 0 : ease(g / 0.18f) * ease((1 - g) / 0.18f); double wave = Math.sin(t * 0.55) * 0.35;
        p.dy = (float) (b * 0.28); p.rot("body", b * 0.012, 0, 0); p.rot("head", b2 * 0.025, 0, 0);
        p.rot("armr", 0.05 + b2 * 0.04, 0, 0.06 + b * 0.02); p.rot("arml", 0.05 - b2 * 0.04, 0, -0.06 - b * 0.02);
        switch (id) {
            case "pvp" -> {   // prošvihne meč, pak bojový postoj; pozdrav = meč nad hlavu
                float c = (t % 170) / 170f, sw = c > 0.72f ? (c - 0.72f) / 0.28f : -1; double a = 0.35 + b2 * 0.05, y = 0;
                if (sw >= 0) { a = sw < .35f ? 0.35 + 1.9 * ease(sw / .35f) : sw < .5f ? 2.25 - 2.1 * ease((sw - .35f) / .15f) : 0.15 + 0.2 * ease((sw - .5f) / .5f); y = sw < .35f ? 0 : sw < .5f ? 0.35 * ease((sw - .35f) / .15f) : 0.35 * (1 - ease((sw - .5f) / .5f)); }
                p.rot("body", 0.04 + b * 0.012, -0.12 + y * 0.8, 0); p.rot("armr", a * (1 - w) + 2.7 * w, 0, 0.12 * (1 - w)); p.rot("arml", 0.35 + b * 0.03, -0.25, 0);
                p.rot("legr", -0.14, 0, 0.04); p.rot("legl", 0.16, 0, -0.04); }
            case "battle" -> {   // hrdě stojí, prapor se lehce kývá; pozdrav = zasalutuje
                p.rot("armr", 0.06, 0, 0.05 + Math.sin(t * 0.06) * 0.045); p.rot("arml", 0.05 + 2.25 * w, 0, -0.06 - 0.5 * w); }
            case "hide" -> {   // schová se do sudu, po chvíli vykoukne a rozhlédne se
                float c = (t % 220) / 220f, up = c < .12f ? ease(c / .12f) : c < .72f ? 1 : c < .80f ? 1 - ease((c - .72f) / .08f) : 0; if (w > 0) up = Math.max(up, w);
                p.off("head", 0, -6 * (1 - up) + (up > .9 ? b * 0.3 : 0), 0); p.rot("head", 0, up * Math.sin(t * 0.07) * 0.35, 0);
                double sh = up < .05 ? Math.sin(t * 0.9) * 0.02 : 0; p.rot("body", 0, 0, sh); p.dy = 0;
                p.rot("armr", (0.25 + b * 0.05) * up + 1.0 * w, 0, 0.05 + 0.2 * w); p.rot("arml", 0.1, 0, -0.05 - (2.0 + wave) * w); }
            case "race" -> {   // rozklusává se na místě; pozdrav = mávne vlajkou
                double f = t * 0.42, s = Math.sin(f); p.dy = (float) (Math.abs(Math.cos(f)) * 1.3); p.rot("body", -0.10, s * 0.06, 0);
                p.rot("legr", s * 0.62, 0, 0); p.rot("legl", -s * 0.62, 0, 0); p.off("legr", 0, Math.max(0, s) * 1.6, 0); p.off("legl", 0, Math.max(0, -s) * 1.6, 0);
                p.rot("arml", s * 0.75, 0, -0.08); p.rot("armr", 0.55 + 0.12 * -s, 0, 0.12 + Math.sin(t * 0.5) * 0.55 * w); p.rot("head", 0.08, 0, 0); p.off("ex", 0, -Math.abs(Math.sin(t * 1.3)) * 0.5, 0); }
            case "fun" -> {   // skáče a mává balónkem
                double f = (t % 26) / 26.0, j = f < .5 ? Math.sin(f / .5 * Math.PI) : 0; double tilt = Math.sin(t * 0.1208) * 0.09;
                p.dy = (float) (j * 5); p.rot("body", 0, 0, tilt); p.off("legr", 0, j * 4.4, 0); p.off("legl", 0, j * 4.4, 0); p.rot("legr", 0, 0, j * 0.18); p.rot("legl", 0, 0, -j * 0.18);
                p.rot("head", 0, 0, 0); p.rot("armr", 0.1, 0, 0.12 + j * 0.25); p.rot("arml", 0.1, 0, -0.15 - j * 0.9 * (1 - w) - (2.1 + wave) * w); p.off("ex", 0, 0, 0); }
            case "survival" -> {   // krumpáč na rameni, občas si ho nadhodí; pozdrav = zamává
                float c = (t % 150) / 150f; double toss = c > .8f ? Math.sin((c - .8f) / .2f * Math.PI) : 0;
                p.rot("armr", 0.5 + toss * 0.45, 0, 0.12); p.rot("arml", 0.05, 0, -0.06 - (2.2 + wave) * w); p.rot("body", b * 0.012, 0, Math.sin(t * 0.045) * 0.02); }
            case "redstone" -> {   // trhavé robotí pohyby v krocích
                double st = Math.floor(t / 14) , k = ease((float) ((t % 14) / 4)); double a0 = Math.sin((st - 1) * 2.4), a1 = Math.sin(st * 2.4), a = a0 + (a1 - a0) * k;
                p.rot("head", 0, a * 0.28, 0); p.rot("body", 0, -a * 0.07, 0); p.rot("armr", 0.35 + a * 0.4, 0, 0.06); p.rot("arml", (0.35 - a * 0.4) * (1 - w), 0, -0.06 - (2.15 + Math.signum(wave) * 0.25) * w); p.dy = (float) (Math.abs(a1 - a0) * Math.sin(k * Math.PI) * 0.5); }
            case "vidrift" -> {   // cvakne klapkou, hodí si popcorn
                float c = (t % 160) / 160f; double cl = c > .85f ? Math.sin((c - .85f) / .15f * Math.PI) : 0; double eat = c > .3f && c < .6f ? Math.sin((c - .3f) / .3f * Math.PI) : 0;
                p.rot("armr", 0.28 + cl * 0.5 + 0.4 * w, -0.05, 0.02 + 0.15 * w * Math.sin(t * 0.5)); p.rot("arml", 0.3 + eat * 0.75, 0.25 * eat, 0); p.rot("head", eat * -0.12, 0, Math.sin(t * 0.12) * 0.05); p.rot("body", b * 0.012, 0, Math.sin(t * 0.12) * 0.03); }
            case "ai" -> {   // vznáší se, prstenec se točí, ruce plavou
                p.dy = (float) (Math.sin(t * 0.07) * 1.5) + 1.2f; p.rot("body", Math.sin(t * 0.05) * 0.03, 0, Math.sin(t * 0.043) * 0.035); p.rot("ex", Math.sin(t * 0.06) * 0.12, t * 0.045, Math.cos(t * 0.06) * 0.12);
                p.off("armr", 0, Math.sin(t * 0.07 - 0.7) * 1.1, 0); p.off("arml", 0, Math.sin(t * 0.07 - 1.2) * 1.1, 0); p.rot("armr", 0.12, 0, 0.1); p.rot("arml", 0.12, 0, -0.1 - (2.1 + wave) * w); p.rot("head", 0, 0, Math.sin(t * 0.05) * 0.05); }
            case "rocket" -> {   // létá s raketkou v ruce
                double f = t * 0.08; p.rot("armr", 0.75 + Math.sin(f) * 0.38, Math.cos(f) * 0.2, 0.08); p.rot("arml", 0.05, 0, -0.06 - (2.2 + wave) * w); p.rot("body", b * 0.012, Math.cos(f) * 0.06, 0); }
            case "knight" -> {   // opřený o meč; pozdrav = ukloní se
                p.rot("armr", 1.15 + b * 0.02, -0.62, 0); p.rot("arml", 1.15 + b * 0.02, 0.62, 0); p.rot("head", b2 * 0.03 - 0.35 * w, 0, 0); p.rot("body", -0.06 * w, 0, 0); p.rot("ex", 0, 0, 0); }
            default -> { }
        }
        return p;
    }
}
