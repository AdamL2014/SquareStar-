package cz.adrrex.squarestar;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * 3D postavy NPC v lobby. Každá má kostru (tělo, hlava, ruce s lokty, nohy s koleny, předmět v ruce) z modelů {@code npc3d_<id>_<část>}
 * a střídá vlastní pózy ({@link NpcPoses}). Mannequin zůstává jen jako neviditelná klikací postava – všechny klikací obsluhy fungují beze změny.
 * NPC dostane model přes scoreboard tag {@code ss_model:<id>}.
 */
public final class NpcModels {
    static final String TAG = "ss_n3d";
    private static final int STEP = 3;                     // každé 3 ticky nová póza, klient mezi nimi plynule interpoluje
    private static final float UNIT = 0.94f / 16f, SCALE = 2 * 0.94f, LIFT = 1.6f;   // LIFT = výška podstavce

    /** výška modelu (kvůli cedulce) */
    private static final Map<String, Float> HEIGHT = Map.ofEntries(Map.entry("pvp", 35f), Map.entry("battle", 33f), Map.entry("hide", 29f), Map.entry("race", 34f), Map.entry("fun", 40f),
            Map.entry("survival", 34f), Map.entry("redstone", 39f), Map.entry("vidrift", 33f), Map.entry("ai", 40f), Map.entry("rocket", 36f), Map.entry("knight", 37f), Map.entry("arcade", 34f), Map.entry("beggar", 36f));

    private static final class Rig {
        final Mannequin npc; final String id; final float baseYaw; final int seed;
        final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); final Map<String, NpcPoses.Part> sent = new HashMap<>();
        final ItemStack[] look = new ItemStack[5]; Mannequin bedrock; ArmorStand seat;
        float yaw, headYaw, headPitch; int greet = -1000, away = 100; boolean labelled, placed;
        Rig(Mannequin n, String i) { npc = n; id = i; baseYaw = yaw = n.getLocation().getYaw(); seed = n.getEntityId() * 37; }
    }
    private final SquareStar pl; private final Map<UUID, Rig> rigs = new HashMap<>();

    public NpcModels(SquareStar pl) {
        this.pl = pl;
        for (Entity e : pl.mars.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        Bukkit.getScheduler().runTaskTimer(pl, this::scan, 45, 10);
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 45, STEP);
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
            if (r.bedrock != null) r.bedrock.remove(); if (r.seat != null) r.seat.remove();
            it.remove(); }
    }
    private void attach(Mannequin m, String id) {
        if (!HEIGHT.containsKey(id)) return;
        Rig r = new Rig(m, id);
        var eq = m.getEquipment();
        r.look[0] = eq.getHelmet(); r.look[1] = eq.getChestplate(); r.look[2] = eq.getLeggings(); r.look[3] = eq.getBoots(); r.look[4] = eq.getItemInMainHand();
        eq.clear(); m.setInvisible(true); m.setGlowing(false);
        Location l = m.getLocation(); l.setYaw(0); l.setPitch(0);
        for (String g : NpcPoses.parts(id)) {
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
            if (r.id.equals("beggar") && r.seat == null) {                               // na Bedrocku sedí aspoň obyčejná postava
                r.seat = pl.mars.spawn(r.npc.getLocation().subtract(0, 0.05, 0), ArmorStand.class, a -> { a.setPersistent(false); a.addScoreboardTag(TAG); a.setInvisible(true); a.setMarker(true); a.setGravity(false); a.setSilent(true); });
                r.seat.addPassenger(r.bedrock); }
            p.showEntity(pl, r.bedrock); }
    }

    // ---------------- animace ----------------
    /** postava hned zamává (třeba jako poděkování) */
    public void greet(Entity npc) { Rig r = rigs.get(npc.getUniqueId()); if (r != null) r.greet = Bukkit.getCurrentTick(); }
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

    private void pose(Rig r, int tick, Player look) {
        float t = tick + r.seed % 200, wantY = 0, wantP = 0;
        Location l = r.npc.getLocation();
        if (look != null) { var e = look.getEyeLocation(); double dx = e.getX() - l.getX(), dz = e.getZ() - l.getZ(), dy = e.getY() - (l.getY() + 24 * UNIT);
            wantY = wrap((float) Math.atan2(-dx, dz) - (float) Math.toRadians(r.baseYaw)); wantP = (float) Math.max(-0.45, Math.min(0.45, Math.atan2(dy, Math.hypot(dx, dz)))); }
        else wantY = (float) (Math.sin(t * 0.017) * 0.45 + Math.sin(t * 0.0071) * 0.2);   // nikdo u něj není -> rozhlíží se
        // tělo se natočí jen trochu, zbytek dotočí hlava
        float by = Math.max(-0.7f, Math.min(0.7f, wantY * 0.45f)); r.yaw += (by - r.yaw) * 0.12f; if (r.id.equals("beggar")) r.yaw = 0;   // sedí na bedně -> otáčí jen hlavou
        float hy = Math.max(-1.0f, Math.min(1.0f, wantY - r.yaw)); r.headYaw += (hy - r.headYaw) * 0.25f; r.headPitch += (wantP - r.headPitch) * 0.25f;
        float g = (tick - r.greet) / 60f; if (g < 0 || g > 1) g = -1;                        // 0..1 průběh pozdravu
        Map<String, NpcPoses.Part> parts = NpcPoses.solve(r.id, NpcPoses.animate(r.id, t, g), r.headYaw, r.headPitch);

        float base = (float) Math.PI - (float) Math.toRadians(r.baseYaw);
        Quaternionf root = new Quaternionf().rotateY(base - r.yaw), flip = new Quaternionf().rotateY((float) Math.PI);   // ItemDisplay otáčí model o 180° -> vyrušit
        for (var en : r.parts.entrySet()) {
            String k = en.getKey(); ItemDisplay d = en.getValue(); if (!d.isValid()) continue;
            Vector3f pos; Quaternionf rot;
            if (k.equals("ped")) { if (r.placed) continue; pos = new Vector3f(); rot = new Quaternionf().rotateY(base); }     // podstavec se nehýbe -> pošle se jen jednou
            else if (k.equals("ring")) { if (r.placed && tick / STEP % 4 != 0) continue; pos = new Vector3f(); rot = new Quaternionf().rotateY(base + t * 0.02f); }
            else { var q = parts.get(k); pos = root.transform(new Vector3f(q.pos()).add(0, LIFT, 0)); rot = new Quaternionf(root).mul(q.rot()); }
            pos.mul(UNIT); rot.mul(flip);
            NpcPoses.Part old = r.sent.get(k);                                          // díl, který se skoro nehnul, se neposílá (šetří síť)
            if (old != null && old.pos().distanceSquared(pos) < 1.6e-5f && Math.abs(old.rot().dot(rot)) > 0.999985f) continue;
            r.sent.put(k, new NpcPoses.Part(pos, rot));
            d.setInterpolationDelay(0); d.setInterpolationDuration(k.equals("ring") ? STEP * 4 : STEP);
            d.setTransformation(new Transformation(pos, rot, new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
        }
        r.placed = true;
    }
}
