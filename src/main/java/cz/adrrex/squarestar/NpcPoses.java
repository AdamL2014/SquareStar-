package cz.adrrex.squarestar;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Pózy NPC v lobby: kostra s lokty a koleny, inverzní kinematika (řekne se jen, kam má sáhnout ruka nebo stoupnout noha)
 * a tři vlastní pózy + pozdrav pro každou postavu. Souřadnice modelu: 16 = blok výšky textury, postava kouká do -z, pravá ruka je na +x.
 * Čistý výpočet bez Bukkitu – stejný kód kreslí i náhledy (tools/npc3d).
 */
final class NpcPoses {
    private NpcPoses() { }
    static final float SLOT = 120, BLEND = 16;                    // póza drží 6 s, do další přejde za 0,8 s
    private static final float PI = (float) Math.PI;
    private static final Vector3f HIP = new Vector3f(0, 9, 0);

    /** rozměry kostry (stejná čísla má tools/npc3d/lib.py) */
    record Bones(float ax, float ay, float el, float ha, float lx, float kn, Vector3f itr, Vector3f itl) { }
    static Bones bones(String id) {
        return switch (id) {
            case "fun" -> new Bones(10.1f, 18, 13.6f, 10.3f, 2.5f, 5.4f, new Vector3f(10.1f, 9.6f, -.7f), null);
            case "hide" -> new Bones(9.1f, 16.5f, 13, 10, 2.5f, 0, new Vector3f(9.1f, 9.5f, -1.4f), null);
            case "ai" -> new Bones(10, 15, 0, 0, 2.5f, 0, null, null);
            case "redstone" -> new Bones(7.7f, 17.2f, 13.4f, 9.6f, 2.5f, 5.2f, null, null);
            case "pvp" -> std(new Vector3f(7.1f, 9.6f, 0), null);
            case "battle" -> std(new Vector3f(9.7f, 9.6f, -3.7f), null);
            case "race" -> std(new Vector3f(7, 9.6f, -3.4f), null);
            case "survival" -> std(new Vector3f(7.15f, 9.6f, -2.45f), null);
            case "vidrift" -> std(new Vector3f(6.6f, 8, -10.1f), new Vector3f(-7, 9.2f, -6.6f));
            case "rocket" -> std(new Vector3f(7.4f, 8.4f, -6.4f), null);
            case "knight" -> std(new Vector3f(0, 17, -9), null);
            case "beggar" -> std(new Vector3f(7, 9.6f, -1.4f), new Vector3f());   // plechovka, holub
            default -> std(new Vector3f(7, 9.6f, 0), null);
        };
    }
    private static Bones std(Vector3f r, Vector3f l) { return new Bones(7, 17.5f, 13.4f, 9.6f, 2.5f, 5.2f, r, l); }

    /** z jakých dílů se postava skládá (musí odpovídat modelům npc3d_&lt;id&gt;_&lt;díl&gt;) */
    static List<String> parts(String id) {
        List<String> l = new ArrayList<>(List.of("body", "head", "armr", "arml", "forer", "forel", "legr", "legl", "shinr", "shinl", "ped", "ring"));
        if (id.equals("ai")) l.removeAll(List.of("forer", "forel", "legr", "legl", "shinr", "shinl"));
        if (id.equals("hide")) l.removeAll(List.of("shinr", "shinl"));
        if (id.equals("fun")) l.remove("body");                  // TNT je celé hlava
        if (Set.of("race", "fun", "ai").contains(id)) l.add("ex");
        if (id.equals("beggar")) { l.remove("ring"); l.add("lids"); }       // sedí ve vlastním táboře, umí zavřít oči
        Bones b = bones(id); if (b.itr != null) l.add("itr"); if (b.itl != null) l.add("itl");
        return l;
    }
    static Vector3f headPivot(String id) { return new Vector3f(0, id.equals("fun") ? 10 : 19, 0); }
    static Vector3f exPivot(String id) { return new Vector3f(0, id.equals("fun") ? 10 : id.equals("ai") ? 14 : 9, 0); }

    // ---------------- póza ----------------
    static final class Pose {
        final Map<String, Quaternionf> r = new HashMap<>(); final Map<String, Vector3f> o = new HashMap<>();
        final Map<String, float[]> at = new HashMap<>();          // předmět na pevném místě (x, y, z, váha) místo v ruce
        float hip, dy, look = 1; final Bones b;                             // hip = výška pánve (i nohy), dy = jen trup (dýchání), look = jak moc sleduje hráče (spící = 0)
        Pose(Bones b) { this.b = b; }
        Pose rot(String g, double x, double y, double z) { r.put(g, e(x, y, z)); return this; }
        Pose off(String g, double x, double y, double z) { o.put(g, new Vector3f((float) x, (float) y, (float) z)); return this; }
        Pose at(double x, double y, double z) { return at("itr", x, y, z); }
        Pose at(String g, double x, double y, double z) { at.put(g, new float[]{(float) x, (float) y, (float) z, 1}); return this; }
        Pose hip(double v) { hip = (float) v; return this; }
        /** ruka sáhne na místo; x kladné = ven od těla (platí pro obě strany), loket míří ven, dolů a dozadu */
        Pose hand(char s, double x, double y, double z) { return hand(s, x, y, z, .6, -.7, .5); }
        Pose hand(char s, double x, double y, double z, double px, double py, double pz) {
            int m = s == 'r' ? 1 : -1; Quaternionf[] q = ik(new Vector3f(m * b.ax, b.ay, 0), b.ay - b.el, b.el - b.ha, new Vector3f((float) (m * x), (float) y, (float) z), new Vector3f((float) (m * px), (float) py, (float) pz), 1);
            r.put("arm" + s, q[0]); r.put("fore" + s, q[1]); return this;
        }
        /** chodidlo stoupne na místo; koleno míří dopředu. Volat až po hip(). */
        Pose foot(char s, double x, double y, double z) {
            int m = s == 'r' ? 1 : -1; Quaternionf[] q = ik(new Vector3f(m * b.lx, 9 + hip, 0), 9 - b.kn, b.kn, new Vector3f((float) (m * x), (float) y, (float) z), new Vector3f(m * .12f, 0, -1), -1);
            r.put("leg" + s, q[0]); r.put("shin" + s, q[1]); return this;
        }
        Pose feet(double rx, double rz, double lx, double lz) { return foot('r', rx, 0, rz).foot('l', lx, 0, lz); }
    }
    static Quaternionf e(double x, double y, double z) { return new Quaternionf().rotateX((float) x).rotateY((float) y).rotateZ((float) z); }

    /** dvoukloubová kinematika: vrátí natočení horního dílu a ohyb kloubu; bend = 1 loket (dopředu), -1 koleno (dozadu) */
    private static Quaternionf[] ik(Vector3f s, float l1, float l2, Vector3f t, Vector3f pole, int bend) {
        Vector3f d = new Vector3f(t).sub(s); float len = Math.max(Math.abs(l1 - l2) + .3f, Math.min((l1 + l2) * .997f, d.length())); d.normalize();
        Vector3f k = new Vector3f(pole).sub(new Vector3f(d).mul(pole.dot(d))); if (k.lengthSquared() < 1e-4f) k.set(0, 0, 1).sub(new Vector3f(d).mul(d.z)); k.normalize();
        float cosA = clamp((l1 * l1 + len * len - l2 * l2) / (2 * l1 * len)), sinA = (float) Math.sqrt(1 - cosA * cosA), cosE = clamp((l1 * l1 + l2 * l2 - len * len) / (2 * l1 * l2));
        Vector3f u = new Vector3f(d).mul(cosA).add(new Vector3f(k).mul(sinA)), n = new Vector3f(k).cross(d).mul(bend).normalize(), y = new Vector3f(u).negate(), z = new Vector3f(n).cross(y);
        return new Quaternionf[]{new Quaternionf().setFromNormalized(new Matrix3f(n, y, z)), new Quaternionf().rotateX(bend * (PI - (float) Math.acos(cosE)))};
    }
    private static float clamp(float v) { return Math.max(-1, Math.min(1, v)); }
    static float ease(double x) { float v = (float) Math.max(0, Math.min(1, x)); return v * v * (3 - 2 * v); }
    /** 0 -> 1 mezi a..b */
    private static double ramp(double u, double a, double b) { return ease((u - a) / (b - a)); }
    private static double mix(double a, double b, double k) { return a + (b - a) * k; }

    static Pose blend(Pose a, Pose b, float k) {
        if (k <= 0) return a; if (k >= 1) return b;
        Pose p = new Pose(a.b); p.hip = a.hip + (b.hip - a.hip) * k; p.dy = a.dy + (b.dy - a.dy) * k; p.look = a.look + (b.look - a.look) * k;
        Set<String> ks = new HashSet<>(a.r.keySet()); ks.addAll(b.r.keySet()); Quaternionf id = new Quaternionf(); Vector3f no = new Vector3f();
        for (String s : ks) p.r.put(s, new Quaternionf(a.r.getOrDefault(s, id)).slerp(b.r.getOrDefault(s, id), k));
        ks = new HashSet<>(a.o.keySet()); ks.addAll(b.o.keySet());
        for (String s : ks) p.o.put(s, new Vector3f(a.o.getOrDefault(s, no)).lerp(b.o.getOrDefault(s, no), k));
        ks = new HashSet<>(a.at.keySet()); ks.addAll(b.at.keySet());
        for (String s : ks) { float[] x = a.at.get(s), y = b.at.get(s);
            p.at.put(s, x == null ? new float[]{y[0], y[1], y[2], y[3] * k} : y == null ? new float[]{x[0], x[1], x[2], x[3] * (1 - k)}
                    : new float[]{x[0] + (y[0] - x[0]) * k, x[1] + (y[1] - x[1]) * k, x[2] + (y[2] - x[2]) * k, x[3] + (y[3] - x[3]) * k}); }
        return p;
    }

    record Part(Vector3f pos, Quaternionf rot) { }
    /** póza -> umístění všech dílů v prostoru modelu; headYaw/headPitch = kam se postava dívá */
    static Map<String, Part> solve(String id, Pose p, float headYaw, float headPitch) {
        Bones b = p.b; Map<String, Part> m = new HashMap<>(); Quaternionf B = p.r.getOrDefault("body", new Quaternionf()), I = new Quaternionf();
        java.util.function.UnaryOperator<Vector3f> up = v -> B.transform(new Vector3f(v).sub(HIP)).add(HIP).add(0, p.hip + p.dy, 0);
        m.put("body", new Part(up.apply(new Vector3f(HIP).add(p.o.getOrDefault("body", new Vector3f()))), new Quaternionf(B)));
        boolean fun = id.equals("fun"); Quaternionf look = new Quaternionf().rotateY(-headYaw * p.look).rotateX((fun ? headPitch * .25f : headPitch) * p.look).mul(p.r.getOrDefault("head", I));
        // hlava drží vodorovný pohled, i když se trup naklání
        m.put("head", new Part(up.apply(headPivot(id).add(p.o.getOrDefault("head", new Vector3f()))), new Quaternionf(fun ? B : new Quaternionf().slerp(B, .3f)).mul(look)));
        Part hd = m.get("head"); m.put("lids", new Part(hd.rot.transform(new Vector3f(p.o.getOrDefault("lids", new Vector3f()))).add(hd.pos), new Quaternionf(hd.rot)));
        m.put("ex", new Part(up.apply(exPivot(id).add(p.o.getOrDefault("ex", new Vector3f()))), new Quaternionf(B).mul(p.r.getOrDefault("ex", I))));
        for (char s : new char[]{'r', 'l'}) {
            int q = s == 'r' ? 1 : -1; Vector3f sh = new Vector3f(q * b.ax, b.ay, 0).add(p.o.getOrDefault("arm" + s, new Vector3f()));
            Quaternionf a = p.r.getOrDefault("arm" + s, I), f = new Quaternionf(a).mul(p.r.getOrDefault("fore" + s, I));
            m.put("arm" + s, new Part(up.apply(sh), new Quaternionf(B).mul(a)));
            Vector3f el = a.transform(new Vector3f(0, b.el - b.ay, 0)).add(sh), ha = f.transform(new Vector3f(0, b.ha - b.el, 0)).add(el);
            m.put("fore" + s, new Part(up.apply(el), new Quaternionf(B).mul(f)));
            Vector3f h = up.apply(ha).add(p.o.getOrDefault("it" + s, new Vector3f())); float[] at = p.at.get("it" + s);
            if (at != null) h.lerp(new Vector3f(at[0], at[1], at[2]), at[3]);
            m.put("it" + s, new Part(h, new Quaternionf(p.r.getOrDefault("it" + s, I))));   // předmět má vlastní směr -> prapor zůstane svisle, popcorn se nevysype
            Vector3f hp = new Vector3f(q * b.lx, 9 + p.hip, 0); Quaternionf l = p.r.getOrDefault("leg" + s, I);
            m.put("leg" + s, new Part(hp, new Quaternionf(l)));
            m.put("shin" + s, new Part(l.transform(new Vector3f(0, b.kn - 9, 0)).add(hp), new Quaternionf(l).mul(p.r.getOrDefault("shin" + s, I))));
        }
        return m;
    }

    // ---------------- časování ----------------
    /** t = tick, g = 0..1 průběh pozdravu (-1 = nezdraví) */
    static Pose animate(String id, float t, float g) {
        Bones b = bones(id); int n = (int) Math.floor(t / SLOT); float u = t - n * SLOT;
        Pose p = pose(id, b, Math.floorMod(n, 3), u, t);
        if (u < BLEND) p = blend(pose(id, b, Math.floorMod(n - 1, 3), u + SLOT, t), p, ease(u / BLEND));
        if (id.equals("beggar") && u < BLEND) { float[] q = p.at.get("itl"); q[1] += (float) Math.sin(u / BLEND * PI) * 5; }   // holub přeletí obloučkem
        if (g >= 0) p = blend(p, pose(id, b, 3, g * 60, t), ease(g / .16f) * ease((1 - g) / .16f));
        return p;
    }

    /** n = 0..2 pózy, které se střídají, 3 = pozdrav; u = ticky od začátku pózy, t = nepřetržitý čas pro dýchání */
    static Pose pose(String id, Bones bn, int n, double u, double t) {
        Pose p = new Pose(bn); double b = Math.sin(t * .09), c = Math.sin(t * .09 + 1.1), w = Math.sin(t * .55); p.dy = (float) (b * .22);
        switch (id) {
            // ===== PvP: gladiátor =====
            case "pvp" -> { switch (n) {
                case 0 -> p.hip(-1 + b * .15).feet(3.6, 3.4, 2.6, -4.2).rot("body", -.10, -.38, 0).hand('l', 2.6, 14.6 + c * .3, -6.2).hand('r', 8.6, 12.4 + c * .3, 1.6, 1, -.4, .6).rot("itr", 1.05 + c * .05, .1, -.12);   // kryt štítem
                case 1 -> {   // rozmach a sek, pak meč namířený dopředu
                    double s = u % 60, up = ramp(s, 0, 16) - ramp(s, 18, 25), k = ramp(s, 18, 25) * (1 - ramp(s, 48, 60)); double q = Math.max(up, 0);
                    p.hip(-1.5 - k * .5).feet(3.4, 4.2, 2.8, -4.8).rot("body", -.12 - k * .16 + q * .12, -.30 + k * .55, 0).hand('l', 4.4, 13.4, -4.6)
                     .hand('r', mix(8, 5.4, k), mix(14.5 + q * 9, 13.6, k), mix(-2 + q * 1.5, -6.6, k), 1, -.2, .5).rot("itr", mix(.9 + q * 1.05, -.08, k), .25 * k, 0); }
                case 2 -> p.feet(2.6, .6, 3.4, -2.2).rot("body", b * .012, .16, .03).hand('r', 7.8, 17.2 + c * .15, -4.6, .5, -.9, .1).rot("itr", 2.35 + c * .03, -.12, 0).hand('l', 9, 10.4, -.6);   // meč na rameni
                default -> p.feet(3.6, 1, 3.6, -1).rot("body", .06, 0, 0).hand('r', 8.4, 24.6 + w * .5, -.6).rot("itr", 1.45 + w * .1, 0, 0).hand('l', 3.4, 14.4, -5.6); } }
            // ===== Bitvy: velitel s praporem =====
            case "battle" -> { switch (n) {
                case 0 -> p.feet(3.6, 0, 3.6, -1.2).rot("body", b * .012, .08, 0).hand('r', 9.4, 14.6, -4.2).at(10, 8.2, -4.4).rot("itr", 0, 0, Math.sin(t * .06) * .02).hand('l', 6.4, 11, -1.4, 1, .1, .5);   // prapor o zem, ruka v bok
                case 1 -> p.hip(-1.5 + b * .15).feet(3.2, 4.4, 2.8, -4.8).rot("body", -.16, .2, 0).hand('r', 8.4, 16.5, -3).off("itr", 0, 0, 0).rot("itr", -.5 + c * .03, 0, -.1 + Math.sin(t * .12) * .04).hand('l', 5, 18.4 + c * .3, -7.6);   // vpřed!
                case 2 -> p.hip(-3.7).foot('l', 2.8, 0, -4.4).foot('r', 2.8, 1.2, 5.8).rot("body", -.05 + b * .012, 0, 0).hand('r', 9.2, 17.6, -4).at(9.8, 8.2, -4.2).hand('l', 1.6, 15.4, -4.8).rot("head", -.16, 0, 0);   // přísaha na koleni
                default -> p.feet(2.7, 0, 2.7, 0).hand('r', 9.4, 14.6, -4.2).at(10, 8.2, -4.4).hand('l', 5.7, 24, -4.6, 1, .1, .1); } }   // salut
            // ===== Schovávaná: tajemník v sudu =====
            case "hide" -> { p.dy = 0; switch (n) {
                case 0 -> p.rot("head", 0, Math.sin(t * .06) * .3, 0).off("head", 0, b * .25, 0).hand('r', 7.2, 20.2, -4.2).rot("itr", .75, .35 + Math.sin(t * .06) * .2, 0).hand('l', 8.2, 17, -5.6);   // pátrá s lupou, druhá ruka na okraji sudu
                case 1 -> {   // schová se a pomalu vykukuje
                    double d = ramp(u, 14, 24) * (1 - .55 * ramp(u, 56, 74)) * (1 - ramp(u, 98, 112)), sh = u > 24 && u < 56 ? Math.sin(t * .9) * .025 : 0;
                    p.off("head", 0, -6.5 * d, 0).rot("body", 0, 0, sh).rot("head", 0, u > 70 ? Math.sin(t * .16) * .45 : 0, 0).hand('r', 9.4, 11 , -2.4).rot("itr", -.3, 0, 0).hand('l', 9.4, 11, -2.4); }
                case 2 -> p.rot("body", -.05, 0, 0).rot("head", 0, 0, .10 + c * .02).hand('l', 5, 19.6, -5).hand('r', 9.6, 11.4, -3).rot("itr", -.2, 0, 0);   // psst!
                default -> p.off("head", 0, 1.4 + Math.abs(w) * .4, 0).hand('r', 11.4, 21.4 + w * .6, -1.5).rot("itr", 1.2, 0, -.4).hand('l', 11.4, 21.4 - w * .6, -1.5); } }   // baf!
            // ===== Závody: závodník =====
            case "race" -> { switch (n) {
                case 0 -> {   // rozklusání
                    double f = t * .42, s = Math.sin(f), q = Math.cos(f); p.hip(-.7 + Math.abs(q) * 1.1).foot('r', 2.4, Math.max(0, q) * 3.4, -s * 4.2 + 1).foot('l', 2.4, Math.max(0, -q) * 3.4, s * 4.2 + 1);
                    p.dy = 0; p.rot("body", -.16, s * .10, 0).hand('l', 6.2, 12.6 + s * 1.6, -2.6 - s * 3).hand('r', 7.6, 13 - s * 1.2, -3 + s * 2).rot("itr", .3, 0, -.12).off("ex", 0, -Math.abs(Math.sin(t * 1.3)) * .5, 0); }
                case 1 -> {   // nízký start: připravit – pozor
                    double set = ramp(u, 44, 58), sh = u > 58 ? Math.sin(t * 1.4) * .06 : 0;
                    p.hip(mix(-3.6, -2.6, set)).foot('l', 2.8, 0, -4).foot('r', 2.8, .9, 6.2).rot("body", mix(-.55, -.78, set), 0, sh * .3).hand('l', 6, 10.4, -5.6).hand('r', 9.4, 13.4, 4.6, 1, 0, .2).rot("itr", .9, 0, -.35).rot("head", .28, 0, 0).off("ex", 0, -set * Math.abs(Math.sin(t * 1.3)), 0); }
                case 2 -> {   // vítěz: obě ruce nahoru
                    double j = Math.abs(Math.sin(u * .26)) * (u < 72 ? 1 : 0); p.hip(j * 2.2).foot('r', 3.8, j * 2.2, -.5).foot('l', 3.8, j * 2.2, -.5).rot("body", .07, 0, Math.sin(u * .13) * .04).hand('r', 9.2, 24.4, -1).rot("itr", 0, 0, -.18 + Math.sin(t * .3) * .16).hand('l', 9.2, 24.4, -1).rot("head", .14, 0, 0); }
                default -> p.feet(3.2, 0, 3.2, 0).hand('r', 9.4, 22, -3).rot("itr", 0, 0, -.2 + w * .45).hand('l', 6.4, 11, -1.4, 1, .1, .5); } }
            // ===== Zábava: TNT maskot =====
            case "fun" -> { double tilt = Math.sin(t * .1208) * .09; switch (n) {
                case 0 -> {   // poskakuje
                    double f = (t % 26) / 26, j = f < .5 ? Math.sin(f / .5 * Math.PI) : 0; p.hip(j * 4.6 - .4).foot('r', 3.2, j * 4, -.4 + j).foot('l', 3.2, j * 4, -.4 + j).rot("body", 0, 0, tilt).hand('r', 13.4, 17 + j, -2.5).hand('l', 14, 16 + j * 5, -2); }
                case 1 -> {   // „tadá!“ na jedné noze
                    p.hip(-.3).foot('r', 2, 0, 0).foot('l', 5.4, 2.2, -3.4 + b * .3).rot("body", 0, .1, -.13 + b * .02).hand('r', 15, 23 + b * .4, -2).hand('l', 16.6, 20.5 - b * .4, -2); }
                case 2 -> {   // taneček ze strany na stranu
                    double s = Math.sin(t * .24), a = Math.max(0, s), d = Math.max(0, -s); p.hip(-.6 + Math.abs(s) * .7).foot('r', 3.4, a * 2.4, -1).foot('l', 3.4, d * 2.4, -1).rot("body", 0, 0, -s * .16).off("body", 0, 0, 0).hand('r', 13.5, 18 + s * 4.5, -4).hand('l', 13.5, 18 - s * 4.5, -4); }
                default -> p.feet(3.4, 0, 3.4, 0).rot("body", 0, 0, tilt).hand('r', 13.6, 17, -2.5).hand('l', 14 + w * 1.6, 23.5, -2); }
                p.rot("itr", 0, 0, -tilt * 1.6 - .05); }
            // ===== Survival: průzkumník =====
            case "survival" -> { switch (n) {
                case 0 -> p.feet(2.7, .5, 3.4, -1.8).rot("body", b * .012, .12, .02).hand('r', 8, 16.8, -4.7, .5, -.9, .1).off("itr", 0, 0, 0).rot("itr", 1.0 + c * .02, -.1, 0).hand('l', 6.3, 11, -1.4, 1, .1, .5);   // krumpáč na rameni, ruka v bok
                case 1 -> {   // těží: nápřah a úder
                    double s = u % 40, k = ramp(s, 0, 20) - ramp(s, 22, 28), h = s >= 28 && s < 32 ? Math.sin((s - 28) / 4 * Math.PI) * .12 : 0;
                    p.hip(-1.3 - (1 - k) * .5).feet(3.6, 2.6, 3, -3.8).rot("body", mix(-.34, .10, k), mix(.28, -.2, k), 0).hand('r', mix(4.6, 7.4, k), mix(13.2, 22, k), mix(-6.4, -1.6, k)).hand('l', mix(1.6, 3.4, k), mix(12, 18.4, k), mix(-5.6, -5.6, k))
                     .rot("itr", mix(-1.05, .75, k) + h, .12, 0); }
                case 2 -> p.feet(2.6, 0, 3.2, -3.2).rot("body", -.06, .1 + Math.sin(t * .035) * .25, 0).hand('l', 5.3, 24.4, -4.2, 1, .1, .1).rot("head", .04, Math.sin(t * .035) * .3, 0).hand('r', 8.6, 11.4, -2.6).off("itr", 0, 0, 0).rot("itr", .28, 0, -.16);   // rozhlíží se do dálky
                default -> p.feet(3, 0, 3, -1).hand('r', 8, 16.8, -4.7, .5, -.9, .1).rot("itr", 1.0, -.1, 0).hand('l', 10 + w * 1.5, 23.6, -1.5); } }
            // ===== Redstone: robot (trhavé pohyby) =====
            case "redstone" -> { double st = Math.floor(t / 14), k = ease((t % 14) / 4), a0 = Math.sin((st - 1) * 2.4), a1 = Math.sin(st * 2.4), a = a0 + (a1 - a0) * k; p.dy = 0; switch (n) {
                case 0 -> { double v = Math.floorMod((long) st, 2) == 0 ? k : 1 - k;   // robotí tanec: jedna ruka nahoru, druhá dolů
                    p.feet(3.2, 0, 3.2, 0).rot("body", 0, (v - .5) * .3, 0).rot("head", 0, (.5 - v) * .5, 0).hand('r', 10.5, mix(11, 20.6, v), -3.4, 1, 0, 0).hand('l', 10.5, mix(20.6, 11, v), -3.4, 1, 0, 0); }
                case 1 -> {   // vybitá baterie: ohne se, ruce se klátí, pak restart
                    double d = ramp(u, 8, 26) * (1 - ramp(u, 84, 90)), sw = Math.sin(t * .11) * .8 * d, sh = u > 84 && u < 100 ? Math.sin(t * 2.4) * .06 : 0;
                    p.hip(-1.1 * d).feet(3, .6, 3, .6).rot("body", -.55 * d, sh, 0).rot("head", -.5 * d, sh * 2, 0).hand('r', 7.8, 9.8 + .3 * (1 - d), -5.4 * d + sw).hand('l', 7.8, 9.8 + .3 * (1 - d), -5.4 * d - sw); }
                case 2 -> p.hip(-.5).feet(4, 0, 4, 0).rot("body", .05, a * .06, 0).rot("head", 0, a * .3, 0).hand('r', 10.6 + a * .3, 21.6, -.6, 1, -.1, 0).hand('l', 10.6 - a * .3, 21.6, -.6, 1, -.1, 0);   // ukazuje sílu
                default -> p.feet(3, 0, 3, 0).hand('r', 9, 11, -4).hand('l', 10.6 + Math.signum(w) * 1.2, 22, -1.5, 1, 0, 0); } }
            // ===== VidRift: filmař =====
            case "vidrift" -> { switch (n) {
                case 0 -> { double cl = Math.max(0, Math.sin((u - 40) / 10 * Math.PI)) * (u > 40 && u < 50 ? 1 : 0);   // klapka před sebou, popcorn u těla
                    p.feet(3.2, 1.4, 3, -2).rot("body", b * .012, -.18, 0).hand('r', 5.8, 14.6 - cl * 1.4, -6.2).rot("itr", 0, .15, .06 + cl * .12).hand('l', 6.2, 12.6, -5); }
                case 1 -> { double q = Math.max(0, Math.sin(u / 40 * Math.PI * 2 - .6));   // kouká na film a hází si popcorn
                    p.feet(2.6, .5, 3.4, -1.6).rot("body", .05, .1, .02).hand('l', 4.8, 14.6 + q * 2.6, -5.8).rot("itl", -q * .25, 0, 0).rot("head", .10 + q * .14, 0, .04).hand('r', 8.8, 11, -2.4).rot("itr", .15, -.35, -.15); }
                case 2 -> p.hip(-1.2).feet(3.4, 3.4, 3, -4.2).rot("body", -.08, .28, 0).hand('r', 8.4, 23.4 + c * .3, -3).rot("itr", 0, .1, -.16 + c * .03).hand('l', 9.6, 13.4, -4.6);   // „a… akce!“
                default -> p.feet(3, 0, 3, -1).hand('r', 9.2, 21.4, -3.4).rot("itr", 0, .1, -.05 + w * .16).hand('l', 6.2, 12.6, -5); } }
            // ===== AdrrexAI: vznášející se robot =====
            case "ai" -> { p.hip(Math.sin(t * .07) * 1.5 + 1.2); p.dy = 0; double ry = t * .045, fx = Math.sin(t * .06) * .12, fz = Math.cos(t * .06) * .12, l1 = Math.sin(t * .07 - .7) * 1.1, l2 = Math.sin(t * .07 - 1.2) * 1.1; switch (n) {
                case 0 -> p.rot("body", Math.sin(t * .05) * .03, 0, Math.sin(t * .043) * .035).off("armr", 0, l1, 0).off("arml", 0, l2, 0).rot("armr", .12, 0, .1).rot("arml", .12, 0, -.1);
                case 1 -> { p.off("armr", 1, 2 + l1, 0).off("arml", -1, 2 + l2, 0).rot("body", .10, 0, 0).rot("armr", .35, 0, 1.45 + c * .08).rot("arml", .35, 0, -1.45 - c * .08).rot("head", .1, 0, 0); fx *= 2.4; fz *= 2.4; }   // náruč dokořán, prstenec se rozkýve
                case 2 -> { p.off("armr", -3.4, 2.6, -5.2).rot("armr", 2.5, 0, -.35).off("arml", 2.4, -.6, -3.6).rot("arml", 1.35, -1.25, 0).rot("body", -.05, .12, 0).rot("head", .06, .18, .16 + c * .02); }   // přemýšlí
                default -> p.off("arml", -1, 3, 0).rot("arml", .1, 0, -2.45 - w * .35).off("armr", 0, l1, 0).rot("armr", .12, 0, .2).rot("head", 0, 0, .08); }
                p.rot("ex", fx, ry, fz); }
            // ===== Kosmodrom: pilot rakety =====
            case "rocket" -> { switch (n) {
                case 0 -> { double f = u * .1;   // létá s raketkou
                    p.feet(3.2, 1, 3, -2.2).rot("body", 0, Math.cos(f) * .14, Math.cos(f) * -.03).hand('r', 7.4 + Math.cos(f) * 2.2, 18 + Math.sin(f) * 3.4, -6).rot("itr", Math.cos(f) * -.45, 0, Math.sin(f) * .5).hand('l', 6.3, 11, -1.4, 1, .1, .5).rot("head", .1, 0, 0); }
                case 1 -> { double l = ramp(u, 40, 74), sh = u > 24 && u < 74 ? Math.sin(t * 2.2) * .15 : 0;   // odpočet a start
                    p.hip(-1.8 * (1 - l) + l * .4).feet(3.6, 0, 3.6, -.6).rot("body", .10 * l, 0, 0).hand('r', 6.6 + sh, mix(14.4, 24.6, l), mix(-6, -1.5, l)).rot("itr", 0, 0, sh * .2).hand('l', mix(6, 9.6, l), mix(13, 23.6, l), mix(-5, -1, l)).rot("head", .34 * l, 0, 0); }
                case 2 -> p.feet(2.7, .4, 3.2, -2.4).rot("body", .07, -.1, .05).hand('l', 9.6, 23.4 + c * .3, -4.6).rot("head", .22, .35, 0).hand('r', 6.4, 13.4, -5.6).rot("itr", .1, 0, -.1);   // ukazuje ke hvězdám
                default -> p.feet(3, 0, 3, -1).hand('r', 6.6, 13.4, -5.6).hand('l', 10 + w * 1.5, 23.6, -1.5); } }
            // ===== Sir Adrian: rytíř =====
            case "knight" -> { switch (n) {
                case 0 -> p.feet(3.6, 0, 3.6, -.4).rot("body", b * .010, 0, 0).at(0, 17, -6.6).hand('r', 2, 17.4, -6.2, 1, -.4, .2).hand('l', 2, 16, -6.2, 1, -.4, .2);   // opřený o meč
                case 1 -> p.feet(2.6, 0, 2.6, 0).hand('r', 2.8, 15.4 + c * .15, -6.6, 1, -.6, .2).rot("itr", PI - .08, 0, 0).hand('l', 6.4, 11, 1.6, 1, .1, .5).rot("head", .05, 0, 0);   // čestný pozdrav mečem
                case 2 -> p.hip(-.9).feet(3.6, 3.2, 2.8, -4).rot("body", -.08, -.3, 0).hand('r', 8.4, 21.4 + c * .2, .4, 1, 0, .4).rot("itr", PI - .75 + c * .03, .15, 0).hand('l', 4.4, 17.4, -7.4);   // bojový střeh nad hlavou
                default -> p.feet(3, 0, 3, -.6).at(8.6, 17, -4.2).hand('r', 8.4, 17.2, -3.6).rot("body", -.34, 0, 0).rot("head", -.3, 0, 0).hand('l', 1.6, 15.2, -5); } }   // úklona
            // ===== Vesmírný bezdomovec: sedí na bedně u sudu s ohněm =====
            case "beggar" -> {
                p.hip(-2.5).foot('r', 3.2, 0, -5.6).foot('l', 3, 0, -4.4); boolean blink = t % 74 < 5; double peck = Math.max(0, Math.sin(t * .13)) > .93 ? .55 : 0;
                p.off("lids", 0, 0, blink ? 0 : .7).at("itl", -9.2, 16.9 + b * .22, -1.2).rot("itl", 0, Math.sin(t * .05) * .5, 0); switch (n) {
                case 0 -> {   // žebrá: natahuje plechovku a chrastí mincemi
                    double sh = u % 60 > 34 && u % 60 < 52 ? Math.sin(t * 1.9) * .5 : 0; p.rot("body", -.16 + b * .012, .06, 0).rot("head", .05, 0, .10 + c * .02).hand('r', 5.6, 14.4 + sh, -7.2).rot("itr", 0, 0, sh * .12).hand('l', 4.2, 11, -4.6); }
                case 1 -> {   // hřeje si ruce u ohně, drkotá zuby
                    double ru = Math.sin(t * .5) * .35, sh = Math.sin(t * 2.1) * .012; p.rot("body", -.22, -.42 + sh, 0).rot("head", -.10, -.12, sh * 2).hand('r', 5.2, 14.6 + ru, -6.8).hand('l', 1.2, 14.4 - ru, -7.6)
                     .at("itr", 1.2, 1.4, -8.4).rot("itr", 0, .4, 0).at("itl", -12, 9, -3.4).rot("itl", -peck, -.5, 0); }
                case 2 -> {   // usnul; holub mu mezitím sedí na čepici
                    double z = Math.sin(t * .055); p.dy = (float) (z * .35); p.look = 0; p.rot("body", -.20 + z * .03, 0, .05).rot("head", -.42 + z * .05, 0, .16).off("lids", 0, 0, 0).hand('r', 3.2, 11.4, -5.2).hand('l', 1.8, 11.2, -5.4)
                     .at("itr", 3.6, 1.4, -8.6).rot("itr", 0, -.3, 0).at("itl", -1.2, 28.3 + z * .4, -3.6).rot("itl", -peck * .6, .3 + Math.sin(t * .04) * .4, 0); }
                default -> p.rot("body", .04, 0, 0).rot("head", .08, 0, 0).hand('r', 5.4, 13.6, -6.4).hand('l', 10 + w * 1.6, 23.4, -2).at("itl", -12, 9, -3.4).rot("itl", 0, -.2, 0); } }
            // ===== Herna: hráč s gamepadem =====
            default -> { switch (n) {
                case 0 -> { double l = Math.sin(t * .11) * .16;   // zabraný do hry, naklání se do zatáček
                    p.hip(-.8).feet(3.6, .6, 3.2, -2).rot("body", -.10, 0, l * .8).at(l * -6, 14 + Math.abs(w) * .15, -7.6).rot("itr", .55, 0, l * 1.8).hand('r', 3 , 13.6 + l * 5, -6.6, 1, -.6, .3).hand('l', 3, 13.6 - l * 5, -6.6, 1, -.6, .3).rot("head", -.22, 0, l * .5); }
                case 1 -> { double j = Math.abs(Math.sin(u * .24)) * (u < 78 ? 1 : 0);   // vyhrál!
                    p.hip(j * 2).foot('r', 3.8, j * 2, -.4).foot('l', 3.8, j * 2, -.4).rot("body", .07, 0, 0).hand('r', 9, 24.4, -1.4).rot("itr", 1.2, 0, -.2).hand('l', 9.4, 24.2, -1).rot("head", .14, 0, 0); }
                case 2 -> p.feet(2.6, .6, 3.6, -2).rot("body", b * .012, .16, .04).hand('r', 9, 10.8, -2.4).rot("itr", -1.2, 0, 0).hand('l', 5.6, 16.6 + c * .3, -7.2).rot("head", 0, 0, .08);   // ukazuje na tebe: „hraješ?“
                default -> p.feet(3, 0, 3, -1).hand('r', 9, 10.8, -2.4).rot("itr", -1.2, 0, 0).hand('l', 10 + w * 1.5, 23.6, -1.5); } }
        }
        if (!p.r.containsKey("head")) p.rot("head", c * .025, 0, 0);
        return p;
    }
}
