package cz.adrrex.squarestar.survival;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.*;

/**
 * Animace živých mobů – čistá matematika bez Bukkitu (jde vyzkoušet i vykreslit mimo server).
 * Prostor modelu: 1 jednotka = 1/16 bloku, y nahoru, mob kouká do -z, +x je jeho pravá strana.
 */
final class Rig {
    private Rig() {}
    static final class Bone { String name, parent; int par = -1; float x, y, z; boolean tint; }
    /** co mob zrovna dělá */
    static final class In {
        float phase, amp, t, headYaw, headPitch;   // fáze kroku, síla kroku 0–1, čas v ticích, pohled v radiánech (dolů = +)
        float atk = -1, hurt, death, graze, turn, vy, fuse; boolean air, aggro, bow, swim, baby; int seed;
    }
    static final class Out { final Vector3f pos = new Vector3f(), scale = new Vector3f(1, 1, 1); final Quaternionf rot = new Quaternionf(); }

    static Map<String, List<Bone>> load(InputStream in) throws IOException {
        Map<String, List<Bone>> m = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in))) {
            for (String l; (l = r.readLine()) != null; ) { String[] q = l.split(" "); if (q.length < 7) continue;
                Bone b = new Bone(); b.name = q[1]; b.parent = q[2]; b.x = Float.parseFloat(q[3]); b.y = Float.parseFloat(q[4]); b.z = Float.parseFloat(q[5]); b.tint = q[6].equals("1");
                List<Bone> s = m.computeIfAbsent(q[0], k -> new ArrayList<>()); for (int i = 0; i < s.size(); i++) if (s.get(i).name.equals(b.parent)) b.par = i;
                s.add(b); }
        }
        return m;
    }
    static String kind(String sp) {
        if (sp.startsWith("d_")) return sp.startsWith("d_raptor") || sp.equals("d_trex") ? "dino2" : sp.equals("d_ptero") ? "ptero" : "dino4";
        return sp.startsWith("chicken") ? "chicken" : sp.contains("spider") ? "spider" : sp.equals("creeper") ? "creeper" : sp.equals("zombie") || sp.equals("husk") || sp.equals("skeleton") ? "biped" : "quad";
    }
    /** délka nohy – podle ní se počítá fáze kroku, aby nohy neklouzaly */
    static float stride(String sp) { return switch (kind(sp)) { case "biped" -> 3.3f; case "quad" -> sp.startsWith("pig") ? 6f : 3.4f; case "chicken" -> 8f; case "creeper" -> 6f; case "dino2" -> sp.equals("d_trex") ? 1.5f : 3.1f; case "dino4" -> sp.equals("d_brachio") ? 1.1f : 3.6f; case "ptero" -> 1; default -> 5f; }; }

    static float sin(double a) { return (float) Math.sin(a); }
    static float cos(double a) { return (float) Math.cos(a); }
    static float cl(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    static float ease(float x) { x = cl(x, 0, 1); return x * x * (3 - 2 * x); }
    static float bump(float x, float a, float b, float c, float d) { return x < a || x > d ? 0 : x < b ? ease((x - a) / (b - a)) : x < c ? 1 : 1 - ease((x - c) / (d - c)); }

    /** pracovní póza: natočení (x,y,z), posun a měřítko kosti */
    private static final class P { final Map<String, float[]> m = new HashMap<>();
        float[] g(String n) { return m.computeIfAbsent(n, k -> new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1}); }
        void r(String n, float x, float y, float z) { float[] a = g(n); a[0] += x; a[1] += y; a[2] += z; }
        void o(String n, float x, float y, float z) { float[] a = g(n); a[3] += x; a[4] += y; a[5] += z; }
        void s(String n, float x, float y, float z) { float[] a = g(n); a[6] *= x; a[7] *= y; a[8] *= z; } }

    /** out[i] = poloha pivotu kosti (jednotky modelu), natočení a měřítko */
    static void pose(String sp, List<Bone> bones, In in, Out[] out) {
        P p = new P(); String k = kind(sp);
        switch (k) { case "biped" -> biped(sp, in, p); case "quad" -> quad(sp, in, p); case "chicken" -> chicken(in, p); case "creeper" -> creeper(in, p); case "dino2" -> dino2(sp.equals("d_trex"), in, p); case "dino4" -> dino4(sp.equals("d_brachio"), in, p); case "ptero" -> ptero(in, p); default -> spider(in, p); }
        // společné: zásah = trhnutí dozadu, zatáčení = náklon, smrt = pád na bok
        float hurt = in.hurt * in.hurt; float[] root = p.g("root");
        root[0] += 0.16f * hurt; root[2] += cl(in.turn, -1, 1) * 0.10f; root[5] += 1.5f * hurt;
        float d = ease(in.death); float side = (in.seed & 1) == 0 ? 1 : -1;
        Vector3f rootPos = new Vector3f(root[3], root[4], root[5]); Quaternionf rootRot = new Quaternionf();
        if (d > 0) { float b = d >= 1 ? 0 : 0, half = k.equals("biped") || k.equals("creeper") ? 2f : k.equals("chicken") ? 3 : k.equals("spider") ? 0 : sp.equals("d_trex") ? 9 : sp.equals("d_brachio") ? 15 : sp.equals("d_trike") ? 10 : 5;
            if (k.equals("spider")) rootPos.y += 0; else if (k.equals("biped")) { rootRot.rotateX(1.5f * d * side); rootPos.y += half * d; } else { rootRot.rotateZ(1.5f * d * side); rootPos.y += half * d + b; } }
        rootRot.rotateY(root[1]).rotateX(root[0]).rotateZ(root[2]);
        Quaternionf[] wr = new Quaternionf[bones.size()]; Vector3f[] wp = new Vector3f[bones.size()];
        for (int i = 0; i < bones.size(); i++) {
            Bone b = bones.get(i); String n = b.name.equals("headb") ? "head" : b.name; float[] a = p.g(n);
            Quaternionf l = new Quaternionf().rotateY(a[1]).rotateX(a[0]).rotateZ(a[2]);
            if (b.par < 0) { wp[i] = rootRot.transform(new Vector3f(b.x + a[3], b.y + a[4], b.z + a[5])).add(rootPos); wr[i] = new Quaternionf(rootRot).mul(l); }
            else { Bone q = bones.get(b.par); wp[i] = wr[b.par].transform(new Vector3f(b.x - q.x + a[3], b.y - q.y + a[4], b.z - q.z + a[5])).add(wp[b.par]); wr[i] = new Quaternionf(wr[b.par]).mul(l); }
            out[i].pos.set(wp[i]); out[i].rot.set(wr[i]); out[i].scale.set(a[6], a[7], a[8]);
        }
    }

    // ---------------- zombie, husk, kostlivec ----------------
    private static void biped(String sp, In in, P p) {
        boolean zom = !sp.equals("skeleton"); float a = in.amp, s = sin(in.phase), c = cos(in.phase), t = in.t + in.seed * 13;
        float th = 0.75f * a, hip = 12;
        for (int i = 0; i < 2; i++) { String n = i == 0 ? "R" : "L"; float sg = i == 0 ? 1 : -1;
            float limp = zom && i == 1 ? 0.72f : 1;                                             // zombie trochu kulhá
            float ang = s * sg * th * limp, knee = Math.max(0, c * sg) * 1.05f * a * limp + 0.06f;
            p.r("leg" + n, ang + knee * 0.35f, 0, 0); p.r("shin" + n, -knee, 0, 0);
            if (c * sg <= 0) hip = Math.min(hip, 6 * cos(ang) + 6 * cos(ang - 0.06f));           // stojná noha drží výšku
        }
        if (in.air) { p.r("legR", 0.35f, 0, 0); p.r("shinR", -0.7f, 0, 0); p.r("legL", -0.15f, 0, 0); p.r("shinL", -0.45f, 0, 0); }
        else p.o("root", 0, hip - 12, 0);
        float br = sin(t * 0.09);
        p.s("body", 1 + 0.012f * br, 1, 1 + 0.03f * br);
        p.r("body", -(zom ? 0.10f : 0.04f) - 0.16f * a - (in.aggro ? 0.06f : 0), s * 0.13f * a, c * 0.05f * a + (zom ? sin(t * 0.045) * 0.035f : 0));
        p.r("head", -in.headPitch + (zom ? 0.10f : 0.04f) + 0.16f * a + sin(t * 0.09 + 1) * 0.02f, -in.headYaw - s * 0.13f * a, zom ? 0.10f * sin(t * 0.035) : 0.03f * sin(t * 0.06));
        for (int i = 0; i < 2; i++) { String n = i == 0 ? "R" : "L"; float sg = i == 0 ? 1 : -1;
            float ph = t * 0.11f + i * 1.7f;
            if (in.bow) { if (i == 0) { p.r("arm" + n, 1.50f + in.headPitch * -0.8f, 0.10f, 0); p.r("fore" + n, 0.05f, 0, 0); }
                else { p.r("arm" + n, 1.45f + in.headPitch * -0.8f, -0.55f + 0.25f * bump(in.t % 40, 5, 25, 34, 36), 0); p.r("fore" + n, 0.45f, -0.4f, 0); } }
            else if (zom && in.aggro) { p.r("arm" + n, 1.28f + 0.12f * i + sin(ph) * 0.07f - s * sg * 0.12f * a, 0, sg * 0.05f + cos(ph * 0.8f) * 0.04f); p.r("fore" + n, 0.18f + 0.12f * sin(ph * 1.3f), 0, 0); }
            else { p.r("arm" + n, -s * sg * 0.62f * a + sin(ph * 0.7f) * 0.04f + (zom ? 0.12f : 0), 0, sg * (0.07f + 0.02f * br)); p.r("fore" + n, (zom ? 0.28f : 0.12f) + 0.35f * a * Math.max(0, -s * sg) + 0.1f * a, 0, 0); }
            if (in.air) p.r("arm" + n, 0.5f, 0, sg * 0.55f);
        }
        if (in.atk >= 0) { float up = bump(in.atk, 0, 0.3f, 0.34f, 0.5f), hit = bump(in.atk, 0.36f, 0.5f, 0.58f, 1);   // nápřah a rána
            for (String n : zom ? new String[]{"R", "L"} : new String[]{"R"}) { p.r("arm" + n, 0.85f * up - 0.75f * hit, 0, 0); p.r("fore" + n, 0.5f * up - 0.15f * hit, 0, 0); }
            p.r("body", 0.18f * up - 0.30f * hit, 0, 0); p.o("root", 0, 0, 1.2f * up - 2.5f * hit); p.r("head", -0.15f * up + 0.2f * hit, 0, 0); }
        if (in.hurt > 0) { p.r("armR", 0.5f * in.hurt, 0, 0.35f * in.hurt); p.r("armL", 0.5f * in.hurt, 0, -0.35f * in.hurt); p.r("head", 0.3f * in.hurt, 0, 0); }
        if (in.death > 0) { p.r("armR", 0.6f * in.death, 0, 0.5f * in.death); p.r("armL", 0.6f * in.death, 0, -0.5f * in.death); }
    }

    // ---------------- kráva, prase, ovce ----------------
    private static void quad(String sp, In in, P p) {
        boolean pig = sp.startsWith("pig"); float a = in.amp, t = in.t + in.seed * 17; float run = ease((a - 0.75f) * 4), L = pig ? 6 : 12;
        String[] n = {"FR", "FL", "BR", "BL"}; float[] walk = {0, (float) Math.PI, (float) Math.PI * 1.15f, (float) Math.PI * 0.15f}, gal = {0, 0.45f, (float) Math.PI, (float) Math.PI + 0.45f};
        for (int i = 0; i < 4; i++) { float ph = in.phase + walk[i] * (1 - run) + gal[i] * run, s = sin(ph), c = cos(ph), hind = i > 1 ? 1 : 0;
            float knee = pig ? 0 : Math.max(0, c) * 0.95f * a + 0.04f;
            p.r("leg" + n[i], s * (pig ? 0.75f : 0.62f) * a + knee * 0.4f, 0, 0); p.r("shin" + n[i], -knee, 0, 0);
            if (pig) p.o("leg" + n[i], 0, Math.max(0, c) * 0.9f * a, 0);
            if (in.air) { p.r("leg" + n[i], hind > 0 ? -0.55f : 0.55f, 0, 0); p.r("shin" + n[i], -0.35f, 0, 0); } }
        float bob = Math.abs(sin(in.phase + 0.4)) * a * (pig ? 0.5f : 0.7f) * (1 + run), br = sin(t * 0.07);
        p.o("body", 0, bob - 0.35f * a, 0); p.r("body", sin(in.phase * (run > 0.5f ? 1 : 2)) * (0.025f + 0.07f * run) * a, 0, sin(in.phase) * 0.045f * a);
        p.s("body", 1 + 0.02f * br, 1 + 0.012f * br, 1);
        float g = ease(in.graze);                                                                      // pasení: hlava k zemi, žvýká
        p.o("head", 0, -g * (pig ? 2.5f : 7.5f), -g * (pig ? 1 : 2.5f));
        p.r("head", -in.headPitch * (1 - g) - g * (pig ? 0.55f : 0.75f) + sin(in.phase * 2 + 0.6) * 0.07f * a + g * sin(t * 0.55) * 0.07f - 0.1f * run, -in.headYaw * (1 - g * 0.8f), (1 - g) * sin(t * 0.03) * 0.05f + g * sin(t * 0.275) * 0.05f);
        float flick = bump(t % 90, 0, 3, 5, 9) - 0.7f * bump(t % 90, 6, 10, 12, 18);                    // ocas a uši občas cuknou
        p.r("tail", pig ? 0.2f : 0.22f + 0.6f * run * a, sin(t * (pig ? 0.6 : 0.12)) * (pig ? 0.35f : 0), pig ? 0 : sin(t * 0.11) * 0.22f + flick * 0.55f + sin(in.phase) * 0.2f * a);
        float ear = bump((t + 40) % 130, 0, 3, 4, 9);
        p.r("earR", 0.35f + 0.25f * a * Math.abs(sin(in.phase)), 0, 0.35f + ear * 0.5f); p.r("earL", 0.35f + 0.25f * a * Math.abs(sin(in.phase)), 0, -0.35f - ear * 0.3f);
        if (in.hurt > 0) { p.r("head", 0.35f * in.hurt, 0, 0.12f * in.hurt); p.r("tail", 0.8f * in.hurt, 0, 0); }
        if (in.death > 0) for (int i = 0; i < 4; i++) p.r("leg" + n[i], (i > 1 ? -0.35f : 0.35f) * in.death, 0, 0);
    }

    // ---------------- slepice ----------------
    private static void chicken(In in, P p) {
        float a = in.amp, t = in.t + in.seed * 11, s = sin(in.phase), c = cos(in.phase);
        p.r("legR", s * 0.9f * a, 0, 0); p.r("legL", -s * 0.9f * a, 0, 0); p.o("legR", 0, Math.max(0, c) * 0.9f * a, 0); p.o("legL", 0, Math.max(0, -c) * 0.9f * a, 0);
        p.o("body", 0, Math.abs(s) * 0.35f * a + sin(t * 0.09) * 0.08f, 0); p.r("body", -0.06f * a, s * 0.08f * a, s * 0.09f * a);
        float peck = ease(in.graze), hit = peck * Math.max(0, sin(t * 0.7)), thrust = sin(in.phase * 2) * 0.9f * a;
        p.r("body", -0.42f * peck - 0.12f * hit, 0, 0); p.o("head", 0, -peck * 1.4f - hit * 0.7f, -thrust - peck * 0.4f);                                  // typické kývání hlavou
        p.r("head", -in.headPitch * (1 - peck) - peck * 0.6f - hit * 0.4f + 0.06f * a, -in.headYaw * (1 - peck), (1 - peck) * bump(t % 110, 0, 5, 45, 50) * 0.35f);
        p.r("wattle", -0.25f * sin(in.phase * 2) * a + 0.1f * sin(t * 0.2), 0, 0);
        float flap = in.air ? 0.9f + 0.85f * sin(in.t * 1.9) : bump(t % 260, 0, 4, 22, 28) * (0.45f + 0.45f * sin(in.t * 1.6)) + 0.12f * a * Math.abs(s) + in.hurt * (0.8f + 0.6f * sin(in.t * 2.2));
        p.r("wingR", 0, 0, flap); p.r("wingL", 0, 0, -flap);
        if (in.air) { p.r("legR", 0.5f, 0, 0); p.r("legL", 0.5f, 0, 0); p.r("body", 0.18f, 0, 0); }
    }

    // ---------------- creeper ----------------
    private static void creeper(In in, P p) {
        float a = in.amp, t = in.t + in.seed * 7, s = sin(in.phase);
        p.r("legFR", s * 0.85f * a, 0, 0); p.r("legBL", s * 0.85f * a, 0, 0); p.r("legFL", -s * 0.85f * a, 0, 0); p.r("legBR", -s * 0.85f * a, 0, 0);
        float f = in.fuse, shake = f * sin(in.t * 2.6) * 0.06f, br = sin(t * 0.08), crouch = bump(f, 0, 0.35f, 0.6f, 0.95f);   // syčení: přikrčí se, nafoukne a třese
        p.o("body", 0, Math.abs(s) * 0.55f * a - crouch * 1.2f, 0); p.s("body", 1 + 0.015f * br + 0.22f * f, 1 - 0.10f * crouch + 0.01f * br, 1 + 0.03f * br + 0.35f * f);
        p.r("body", -0.13f * a, s * 0.10f * a + shake, sin(in.phase) * 0.09f * a + shake); p.o("head", 0, -crouch * 1.1f, 0); p.s("head", 1 + 0.10f * f, 1 + 0.10f * f, 1 + 0.10f * f);
        p.r("head", -in.headPitch + 0.13f * a - 0.22f * f + sin(t * 0.08 + 1) * 0.02f, -in.headYaw - s * 0.10f * a, bump(t % 150, 0, 8, 50, 60) * 0.22f * (1 - a) + shake * 2);
        for (String n : new String[]{"FR", "FL", "BR", "BL"}) if (in.air) p.r("leg" + n, n.startsWith("F") ? 0.6f : -0.6f, 0, 0);
    }

    // ---------------- pavouk ----------------
    private static void spider(In in, P p) {
        float a = in.amp, t = in.t + in.seed * 9; float[] yaw = {0.75f, 0.27f, -0.27f, -0.75f}; float d = ease(in.death), rear = in.atk < 0 ? 0 : bump(in.atk, 0, 0.35f, 0.5f, 0.8f);
        for (int i = 0; i < 4; i++) for (int side = 0; side < 2; side++) { float sg = side == 0 ? 1 : -1; String n = (side == 0 ? "R" : "L") + i;
            float ph = in.phase + ((i + side) % 2 == 0 ? 0 : (float) Math.PI) + i * 0.35f, sw = sin(ph) * 0.36f * a, up = Math.max(0, cos(ph)) * 0.42f * a;
            float tap = (1 - a) * bump((t + i * 23 + side * 61) % 170, 0, 4, 6, 11) * 0.22f;                // nohy občas přešlápnou
            float r = i == 0 ? rear : 0, fold = 0.75f * d + (in.air ? 0.3f : 0);
            p.r("l" + n, 0, sg * (yaw[i] + sw), sg * (0.14f + up + tap + r * 0.7f + fold)); p.r("k" + n, 0, 0, -sg * (1.42f + up * 0.35f + 1.1f * d - r * 0.5f)); p.s("k" + n, 1.28f, 1, 1); }
        float bob = Math.abs(sin(in.phase * 2)) * 0.5f * a + sin(t * 0.08) * 0.25f;
        p.o("body", 0, bob - 5 * d, -rear * 1.5f); p.r("body", 0.22f * rear, sin(in.phase) * 0.05f * a, 0);
        p.r("abdomen", -0.10f - 0.05f * sin(t * 0.08) - 0.15f * rear, -sin(in.phase) * 0.10f * a, 0); p.s("abdomen", 1 + 0.02f * sin(t * 0.08), 1 + 0.02f * sin(t * 0.08), 1);
        p.r("head", -in.headPitch * 0.7f + 0.03f * sin(t * 0.13), -in.headYaw * 0.8f, 0);
        if (in.hurt > 0) p.r("body", 0.15f * in.hurt, 0, 0.1f * in.hurt);
    }

    // ---------------- dinosauři na dvou nohách (raptor, T-Rex) ----------------
    private static void dino2(boolean big, In in, P p) {
        float a = in.amp, t = in.t * (big ? 0.6f : 1) + in.seed * 13, s = sin(in.phase), c = cos(in.phase), run = ease((a - 0.6f) * 2.5f), br = sin(t * 0.07);
        for (int i = 0; i < 2; i++) { String n = i == 0 ? "R" : "L"; float sg = i == 0 ? 1 : -1, sw = s * sg, up = Math.max(0, c * sg) * a;
            p.r("leg" + n, sw * (big ? 0.52f : 0.72f) * a + up * 0.45f, 0, 0); p.r("shin" + n, -up * 1.0f - 0.05f, 0, 0); p.r("foot" + n, up * 0.75f - sw * 0.35f * a - (sw < 0 ? 0.25f * a * -sw : 0), 0, 0);
            p.r("arm" + n, 0.1f + 0.20f * sin(t * 0.13 + i) + 0.25f * a * -sw, 0, sg * (0.05f + 0.03f * br)); }
        p.o("root", 0, -Math.abs(s) * (big ? 1.8f : 0.9f) * a + (big ? 0.6f : 0.4f) * a, 0);                                     // těžký krok
        p.r("body", 0.05f * br * (1 - a) - 0.10f * run, s * 0.09f * a, c * (big ? 0.06f : 0.04f) * a); p.s("body", 1 + 0.035f * br, 1 + 0.03f * br, 1); float sway = sin(t * 0.045) * (1 - Math.min(1, a * 3)); p.o("body", 0.5f * sway, 0.35f * br * (1 - a), 0); p.r("body", 0, 0.05f * sway, 0.02f * sway);   // dýchá a přenáší váhu
        float roar = in.fuse > 0 ? bump(in.fuse, 0, 0.18f, 0.8f, 1) : 0, sniff = (1 - a) * bump(t % 220, 0, 25, 80, 105);
        p.r("neck", 0.10f * br * (1 - a) - 0.32f * sniff + 0.30f * roar + 0.12f * run + (in.aggro ? -0.12f : 0), -in.headYaw * 0.45f - s * 0.07f * a, 0);
        p.r("head", -in.headPitch * 0.7f - 0.05f * br + 0.20f * sniff + 0.28f * roar + sin(in.phase * 2) * 0.05f * a + (in.aggro ? 0.10f : 0), -in.headYaw * 0.55f, sin(t * 0.04) * 0.08f * (1 - a) + roar * sin(in.t * 1.7) * 0.05f);
        float calm = 1 - Math.min(1, a * 3); if (in.aggro) calm *= 0.3f;
        if (big) { float yawn = calm * bump((t + 90) % 230, 0, 30, 60, 95); p.r("neck", 0.22f * yawn, 0, 0); p.r("jaw", -0.7f * yawn, 0, 0); p.r("tongue", 0.25f * yawn, 0, 0); p.r("body", 0, 0, 0.03f * sin(t * 0.045) * calm); }
        else { int seg = (int) Math.floor(t / 26); float cock = calm * ((seg * 7919 & 7) - 3.5f) / 3.5f, prev = calm * (((seg - 1) * 7919 & 7) - 3.5f) / 3.5f, k = ease((t - seg * 26) / 4f), v = prev + (cock - prev) * k;                 // ptačí škubání hlavou
            p.r("head", 0, 0.38f * v, -0.30f * v); float tap = calm * bump(t % 130, 60, 64, 96, 100) * Math.max(0, sin(t * 0.9)); p.r("footR", 0.25f * tap, 0, 0); float shk = calm * bump((t + 70) % 210, 0, 5, 26, 32) * sin(in.t * 1.9f); p.r("body", 0, 0, 0.10f * shk); p.r("neck", 0, 0, -0.16f * shk); p.r("tail2", 0, 0.2f * shk, 0); p.r("jaw", -0.10f * calm * bump(t % 47, 0, 2, 3, 6), 0, 0); }
        p.r("tongue", 0.05f + 0.10f * sin(t * 0.35) * (in.aggro ? 1 : 0.4f) + 0.22f * roar * (1 + 0.4f * sin(in.t * 1.4)), 0.05f * sin(t * 0.21), 0); for (int i = 0; i < 2; i++) p.r(i == 0 ? "handR" : "handL", 0.12f + 0.16f * sin(t * 0.17 + i * 1.6) + 0.4f * roar, 0, 0);
        float jaw = 0.04f + (in.aggro ? 0.16f + 0.08f * sin(t * 0.3) : 0.03f * Math.max(0, br)) + 0.75f * roar + 0.18f * sniff * Math.max(0, sin(t * 0.5));
        if (in.atk >= 0) { float w = bump(in.atk, 0, 0.28f, 0.36f, 0.48f), h = bump(in.atk, 0.34f, 0.50f, 0.62f, 1);              // zakloní se, vyrazí a sklapne čelisti
            p.r("body", 0.18f * w - 0.30f * h, 0, 0); p.r("neck", 0.40f * w - 0.55f * h, 0, 0); p.r("head", 0.15f * w + 0.35f * h, 0, 0); p.o("root", 0, 0, (big ? 3f : 2f) * w - (big ? 9f : 6f) * h); jaw += 0.85f * w - 0.2f * h; for (String n : new String[]{"R", "L"}) p.r("arm" + n, 0.5f * w + 0.7f * h, 0, 0); }
        p.r("jaw", -Math.max(0, jaw), 0, 0);
        for (int i = 1; i <= 4; i++) p.r("tail" + i, -0.05f * run + 0.07f * sin(t * 0.06 - i * 0.6) + 0.10f * roar * (i == 1 ? -1 : 0.4f), sin(t * 0.075 - i * 0.7) * 0.20f * (1 - a * 0.5f) - sin(in.phase - i * 0.5) * 0.13f * a - in.turn * 0.22f, 0);
        if (in.air) { p.r("legR", 0.5f, 0, 0); p.r("legL", 0.2f, 0, 0); p.r("shinR", -0.7f, 0, 0); p.r("shinL", -0.5f, 0, 0); p.r("tail1", 0.25f, 0, 0); }
        if (in.hurt > 0) { p.r("neck", 0.25f * in.hurt, 0.2f * in.hurt, 0); p.r("jaw", -0.35f * in.hurt, 0, 0); }
        if (in.death > 0) { p.r("legR", 0.4f * in.death, 0, 0); p.r("legL", -0.3f * in.death, 0, 0); p.r("neck", -0.3f * in.death, 0, 0); p.r("jaw", -0.4f * in.death, 0, 0); }
    }
    // ---------------- triceratops a brachiosaurus ----------------
    private static void dino4(boolean giant, In in, P p) {
        float a = in.amp, t = in.t * (giant ? 0.45f : 0.8f) + in.seed * 17, br = sin(t * 0.07), run = giant ? 0 : ease((a - 0.7f) * 3); String[] n = {"FR", "FL", "BR", "BL"}; float[] walk = {0, (float) Math.PI, (float) Math.PI * 1.25f, (float) Math.PI * 0.25f};
        for (int i = 0; i < 4; i++) { float ph = in.phase + walk[i], s = sin(ph), up = Math.max(0, cos(ph)) * a; p.r("leg" + n[i], s * (giant ? 0.30f : 0.50f) * a + up * 0.2f, 0, 0); p.r("shin" + n[i], -up * (giant ? 0.45f : 0.8f), 0, 0); }
        p.o("body", 0, Math.abs(sin(in.phase)) * (giant ? 0.8f : 0.6f) * a + (giant ? 0.5f : 0.2f) * br, 0); p.r("body", 0.02f * sin(in.phase * 2) * a, 0, sin(in.phase) * 0.04f * a); p.s("body", 1 + 0.03f * br, 1 + 0.025f * br, 1);
        float roar = in.fuse > 0 ? bump(in.fuse, 0, 0.2f, 0.8f, 1) : 0, g = ease(in.graze);
        if (giant) { float eat = bump(t % 300, 40, 90, 190, 240); for (int i = 1; i <= 3; i++) p.r("neck" + i, -0.12f + 0.08f * sin(t * 0.06 - i * 0.5) - 0.20f * eat * (i > 1 ? 1 : 0.4f) + 0.08f * roar, -in.headYaw * 0.3f + sin(t * 0.05 - i * 0.4) * 0.14f, 0); p.r("head", 0.30f + 0.25f * eat - in.headPitch * 0.4f, -in.headYaw * 0.3f, 0); p.r("jaw", -0.06f - eat * 0.16f * (1 + sin(t * 0.5)) - 0.5f * roar, 0, 0); }
        else { p.r("head", -in.headPitch * 0.7f * (1 - g) - 0.42f * g - 0.16f * run + 0.04f * br + 0.3f * roar + sin(in.phase * 2) * 0.05f * a, -in.headYaw * 0.8f, sin(t * 0.05) * 0.05f); p.r("jaw", -0.05f - g * 0.14f * (1 + sin(t * 0.6)) - 0.55f * roar, 0, 0); }
        float calm = 1 - Math.min(1, a * 3); p.r("tongue", 0.06f + 0.12f * sin(t * 0.3) * (g + 0.2f) + 0.2f * roar, 0, 0);
        if (!giant) { float shake = calm * bump((t + 50) % 190, 0, 6, 34, 42) * sin(in.t * 1.3f), paw = calm * bump((t + 160) % 190, 0, 8, 60, 70); p.r("head", 0, 0.22f * shake, 0.12f * shake); p.r("body", 0, 0, 0.03f * shake); p.r("legFR", 0.35f * paw * Math.max(0, sin(in.t * 0.35f)), 0, 0); p.r("shinFR", -0.6f * paw * Math.max(0, sin(in.t * 0.35f + 0.6f)), 0, 0); }   // oklepe se, hrabe nohou
        else { float swish = calm * bump(t % 210, 0, 12, 60, 80); for (int i = 2; i <= 4; i++) p.r("tail" + i, 0, 0.20f * swish * sin(t * 0.12 - i * 0.8), 0); }
        if (in.atk >= 0) { float w = bump(in.atk, 0, 0.28f, 0.36f, 0.48f), h = bump(in.atk, 0.34f, 0.50f, 0.62f, 1); p.r("head", -0.45f * w + 0.55f * h, 0, 0); p.r("body", -0.06f * w + 0.10f * h, 0, 0); p.o("root", 0, 0, 2.5f * w - 7f * h); }   // nabere rohy zespodu
        for (int i = 1; i <= 4; i++) p.r("tail" + i, 0.04f + 0.03f * sin(t * 0.06 - i * 0.6), sin(t * 0.08 - i * 0.7) * 0.20f - sin(in.phase - i * 0.5) * 0.08f * a - in.turn * 0.15f, 0);
        if (in.hurt > 0) p.r("head", 0.25f * in.hurt, 0, 0.12f * in.hurt);
    }
    // ---------------- pteranodon ----------------
    private static void ptero(In in, P p) {
        float t = in.t + in.seed * 9, glide = ease(cl(in.vy * -4 + 0.35f * sin(t * 0.02) + 0.3f, 0, 1)), f = t * 0.34f, fl = sin(f) * (1 - glide * 0.85f);     // střídá mávání a plachtění
        p.r("wingR", 0, 0, 0.62f * fl + 0.10f); p.r("wingL", 0, 0, -0.62f * fl - 0.10f); float w2 = (sin(f - 1.0) * 0.55f - 0.12f) * (1 - glide * 0.8f); p.r("handR", 0, 0, w2); p.r("handL", 0, 0, -w2);
        p.o("body", 0, -fl * 1.8f, 0); p.r("body", 0.06f * cos(f) * (1 - glide) - cl(in.headPitch, -0.7f, 0.7f) * 0.7f, 0, in.turn * 0.55f); p.r("neck", 0.05f * sin(t * 0.09) - in.headPitch * 0.1f, -in.headYaw * 0.25f, 0); p.r("head", 0.05f * sin(t * 0.09 + 0.8) - in.headPitch * 0.1f, -in.headYaw * 0.3f + 0.25f * bump(t % 160, 0, 10, 50, 62) * sin(t * 0.1), 0); p.r("tongue", 0.1f * sin(t * 0.4), 0, 0); p.r("tail1", 0.08f * sin(f + 2), 0, 0);
        float roar = in.fuse > 0 ? bump(in.fuse, 0, 0.2f, 0.8f, 1) : 0, at = in.atk < 0 ? 0 : bump(in.atk, 0, 0.3f, 0.5f, 0.8f); p.r("jaw", -0.05f - 0.55f * Math.max(roar, at) - (in.aggro ? 0.15f : 0), 0, 0); p.r("legR", 0.15f * sin(f + 1) - 0.6f * at, 0, 0); p.r("legL", 0.15f * sin(f + 1.4) - 0.6f * at, 0, 0);
        if (in.hurt > 0) p.r("body", 0.3f * in.hurt, 0, 0.3f * in.hurt);
    }
}
