package cz.adrrex.squarestar.survival;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** Vlastní 3D modely elitních mobů a bosse: mob je neviditelný, místo něj se ukazují díly z resource packu, nohy a ruce se při chůzi hýbou. */
public class MobSkins implements org.bukkit.event.Listener {
    record Part(String mob, String name, Vector3f c, Vector3f pivot, int swing, Vector3f bp, Quaternionf br) {}
    private static final Map<String, List<Part>> SKINS = new HashMap<>();
    private static void P(String mob, String n, float cx, float cy, float cz, float px, float py, float pz, int sw) {
        SKINS.computeIfAbsent(mob, k -> new ArrayList<>()).add(new Part(mob, n, new Vector3f(cx, cy, cz), new Vector3f(px, py, pz), sw, null, null));
    }
    /** díl s výchozím natočením (ruce, nástroje): rotace kolem bodu (bx,by,bz), pořadí Y·X·Z */
    private static void P2(String mob, String n, float cx, float cy, float cz, float px, float py, float pz, int sw, float bx, float by, float bz, float rx, float ry, float rz) {
        SKINS.computeIfAbsent(mob, k -> new ArrayList<>()).add(new Part(mob, n, new Vector3f(cx, cy, cz), new Vector3f(px, py, pz), sw, new Vector3f(bx, by, bz), new Quaternionf().rotateY(ry).rotateX(rx).rotateZ(rz)));
    }
    public static MobSkins INSTANCE;
    static {
        P("knight","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("knight","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("knight","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("knight","armL",-6.00f,18.00f,0.00f,-6.00f,24.00f,0.00f,3);
        P("knight","armR",6.00f,18.00f,0.00f,6.00f,24.00f,0.00f,4);
        P("knight","head",0.00f,28.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("knight","plume",0.00f,33.50f,0.50f,0.00f,24.00f,0.00f,5);
        P("knight","cape",0.00f,14.00f,2.50f,0.00f,14.00f,2.50f,0);
        P("knight","blade",6.00f,10.50f,-8.00f,6.00f,24.00f,0.00f,4);
        P("knight","guard",6.00f,10.50f,-2.50f,6.00f,24.00f,0.00f,4);
        P("knight","hilt",6.00f,10.50f,-0.50f,6.00f,24.00f,0.00f,4);
        P("hunter","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("hunter","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("hunter","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("hunter","armL",-5.00f,18.00f,0.00f,-5.00f,24.00f,0.00f,3);
        P("hunter","armR",5.00f,18.00f,0.00f,5.00f,24.00f,0.00f,4);
        P("hunter","head",0.00f,29.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("hunter","cape",0.00f,15.00f,2.50f,0.00f,15.00f,2.50f,0);
        P("hunter","quiver",0.50f,21.00f,4.50f,0.50f,21.00f,4.50f,0);
        P("hunter","arr",0.50f,27.50f,4.50f,0.50f,27.50f,4.50f,0);
        P("weaver","head",0.00f,8.00f,-8.00f,0.00f,4.00f,-8.00f,5);
        P("weaver","thorax",0.00f,9.00f,-1.00f,0.00f,9.00f,-1.00f,0);
        P("weaver","abdomen",0.00f,9.00f,10.00f,0.00f,9.00f,10.00f,0);
        P("weaver","l0",-13.00f,5.00f,-8.00f,-6.00f,5.00f,-8.00f,6);
        P("weaver","l0d",-21.00f,3.00f,-8.00f,-6.00f,5.00f,-8.00f,6);
        P("weaver","r0",13.00f,5.00f,-8.00f,6.00f,5.00f,-8.00f,7);
        P("weaver","r0d",21.00f,3.00f,-8.00f,6.00f,5.00f,-8.00f,7);
        P("weaver","l1",-13.00f,5.00f,-4.00f,-6.00f,5.00f,-4.00f,7);
        P("weaver","l1d",-21.00f,3.00f,-4.00f,-6.00f,5.00f,-4.00f,7);
        P("weaver","r1",13.00f,5.00f,-4.00f,6.00f,5.00f,-4.00f,6);
        P("weaver","r1d",21.00f,3.00f,-4.00f,6.00f,5.00f,-4.00f,6);
        P("weaver","l2",-13.00f,5.00f,0.00f,-6.00f,5.00f,0.00f,6);
        P("weaver","l2d",-21.00f,3.00f,0.00f,-6.00f,5.00f,0.00f,6);
        P("weaver","r2",13.00f,5.00f,0.00f,6.00f,5.00f,0.00f,7);
        P("weaver","r2d",21.00f,3.00f,0.00f,6.00f,5.00f,0.00f,7);
        P("weaver","l3",-13.00f,5.00f,4.00f,-6.00f,5.00f,4.00f,7);
        P("weaver","l3d",-21.00f,3.00f,4.00f,-6.00f,5.00f,4.00f,7);
        P("weaver","r3",13.00f,5.00f,4.00f,6.00f,5.00f,4.00f,6);
        P("weaver","r3d",21.00f,3.00f,4.00f,6.00f,5.00f,4.00f,6);
        P("weaver","web",0.00f,9.00f,20.00f,0.00f,9.00f,20.00f,0);
        P("storm","legFL",-2.00f,3.00f,-4.00f,-2.00f,6.00f,-4.00f,1);
        P("storm","legFR",2.00f,3.00f,-4.00f,2.00f,6.00f,-4.00f,2);
        P("storm","legBL",-2.00f,3.00f,4.00f,-2.00f,6.00f,4.00f,2);
        P("storm","legBR",2.00f,3.00f,4.00f,2.00f,6.00f,4.00f,1);
        P("storm","body",0.00f,12.00f,0.00f,0.00f,12.00f,0.00f,0);
        P("storm","head",0.00f,22.00f,0.00f,0.00f,18.00f,0.00f,5);
        P("storm","s1",-2.50f,27.50f,-0.50f,0.00f,18.00f,0.00f,5);
        P("storm","s2",2.50f,28.00f,1.50f,0.00f,18.00f,0.00f,5);
        P("storm","s3",0.50f,28.00f,-2.50f,0.00f,18.00f,0.00f,5);
        P("guardian","legL",-2.00f,8.00f,0.00f,-2.00f,16.00f,0.00f,1);
        P("guardian","legR",2.00f,8.00f,0.00f,2.00f,16.00f,0.00f,2);
        P("guardian","skirt",0.00f,15.00f,0.00f,0.00f,15.00f,0.00f,0);
        P("guardian","body",0.00f,24.00f,0.00f,0.00f,24.00f,0.00f,0);
        P("guardian","armL",-6.50f,24.00f,0.00f,-6.50f,31.00f,0.00f,3);
        P("guardian","armR",6.50f,24.00f,0.00f,6.50f,31.00f,0.00f,4);
        P("guardian","head",0.00f,34.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesL",-5.00f,31.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesR",5.00f,31.00f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","nemesT",0.00f,37.50f,0.00f,0.00f,30.00f,0.00f,5);
        P("guardian","staff",9.25f,20.00f,-4.25f,6.50f,31.00f,0.00f,4);
        P("guardian","gem",9.25f,42.00f,-4.25f,6.50f,31.00f,0.00f,4);
        P("questc","legL",-2.00f,6.00f,0.00f,-2.00f,12.00f,0.00f,1);
        P("questc","legR",2.00f,6.00f,0.00f,2.00f,12.00f,0.00f,2);
        P("questc","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("questc","coatL",0.00f,9.00f,0.00f,0.00f,9.00f,0.00f,0);
        P("questc","armL",-6.00f,18.00f,0.00f,-6.00f,24.00f,0.00f,3);
        P("questc","armR",6.00f,18.00f,0.00f,6.00f,24.00f,0.00f,4);
        P("questc","head",0.00f,28.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","brim",0.00f,31.50f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","crown",0.00f,34.00f,0.00f,0.00f,24.00f,0.00f,5);
        P("questc","pack",0.00f,18.00f,4.50f,0.00f,18.00f,4.50f,0);
        P("questc","roll",0.00f,24.25f,4.50f,0.00f,24.25f,4.50f,0);
        P("questc","scroll",6.00f,11.50f,-4.00f,6.00f,24.00f,0.00f,4);
        P("questc","mark",0.00f,42.00f,0.00f,0.00f,44.00f,0.00f,8);
        P("questc","markdot",0.00f,38.25f,0.00f,0.00f,39.00f,0.00f,8);
        P("miner","legL",-2.00f,6.00f,0.00f,-2.00f,6.00f,0.00f,0);
        P("miner","legR",2.00f,6.00f,0.00f,2.00f,6.00f,0.00f,0);
        P("miner","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P2("miner","armL",-6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,13,-6.00f,24.00f,0.00f,1.150f,-0.420f,0.000f);
        P2("miner","armR",6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,10,6.00f,24.00f,0.00f,1.150f,0.420f,0.000f);
        P("miner","head",0.00f,28.00f,0.00f,0.00f,28.00f,0.00f,0);
        P("miner","helmet",0.00f,31.50f,0.00f,0.00f,31.50f,0.00f,0);
        P("miner","brim",0.00f,30.50f,0.00f,0.00f,30.50f,0.00f,0);
        P("miner","lamp",0.00f,31.50f,-5.30f,0.00f,31.50f,-5.30f,0);
        P2("miner","handle",0.00f,23.51f,-10.04f,0.00f,24.00f,0.00f,10,0.00f,19.51f,-10.04f,0.550f,0.000f,0.250f);
        P2("miner","pHead",0.00f,33.41f,-10.04f,0.00f,24.00f,0.00f,10,0.00f,19.51f,-10.04f,0.550f,0.000f,0.250f);
        P2("miner","pTipL",-5.40f,32.21f,-10.04f,0.00f,24.00f,0.00f,10,0.00f,19.51f,-10.04f,0.550f,0.000f,0.250f);
        P2("miner","pTipR",5.40f,32.21f,-10.04f,0.00f,24.00f,0.00f,10,0.00f,19.51f,-10.04f,0.550f,0.000f,0.250f);
        P("digger","legL",-2.00f,6.00f,0.00f,-2.00f,6.00f,0.00f,0);
        P("digger","legR",2.00f,6.00f,0.00f,2.00f,6.00f,0.00f,0);
        P("digger","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P2("digger","armL",-6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,11,-6.00f,24.00f,0.00f,1.150f,-0.420f,0.000f);
        P2("digger","armR",6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,11,6.00f,24.00f,0.00f,1.150f,0.420f,0.000f);
        P("digger","head",0.00f,28.00f,0.00f,0.00f,28.00f,0.00f,0);
        P("digger","helmet",0.00f,31.50f,0.00f,0.00f,31.50f,0.00f,0);
        P("digger","brim",0.00f,30.50f,0.00f,0.00f,30.50f,0.00f,0);
        P("digger","lamp",0.00f,31.50f,-5.30f,0.00f,31.50f,-5.30f,0);
        P2("digger","handle",0.00f,17.51f,-10.04f,0.00f,24.00f,0.00f,11,0.00f,19.51f,-10.04f,-0.550f,0.000f,0.150f);
        P2("digger","grip",0.00f,27.61f,-10.04f,0.00f,24.00f,0.00f,11,0.00f,19.51f,-10.04f,-0.550f,0.000f,0.150f);
        P2("digger","bladeNeck",0.00f,7.31f,-10.04f,0.00f,24.00f,0.00f,11,0.00f,19.51f,-10.04f,-0.550f,0.000f,0.150f);
        P2("digger","blade",0.00f,3.26f,-10.04f,0.00f,24.00f,0.00f,11,0.00f,19.51f,-10.04f,-0.550f,0.000f,0.150f);
        P("tech","legL",-2.00f,6.00f,0.00f,-2.00f,6.00f,0.00f,0);
        P("tech","legR",2.00f,6.00f,0.00f,2.00f,6.00f,0.00f,0);
        P("tech","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P2("tech","armL",-6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,12,-6.00f,24.00f,0.00f,1.350f,-0.350f,0.000f);
        P2("tech","armR",6.00f,18.00f,0.00f,0.00f,24.00f,0.00f,12,6.00f,24.00f,0.00f,1.350f,0.350f,0.000f);
        P("tech","head",0.00f,28.00f,0.00f,0.00f,28.00f,0.00f,0);
        P("tech","helmet",0.00f,31.50f,0.00f,0.00f,31.50f,0.00f,0);
        P("tech","brim",0.00f,30.50f,0.00f,0.00f,30.50f,0.00f,0);
        P("tech","lamp",0.00f,31.50f,-5.30f,0.00f,31.50f,-5.30f,0);
        P2("tech","grip",0.00f,19.51f,-10.04f,0.00f,24.00f,0.00f,12,0.00f,19.51f,-10.04f,0.250f,0.000f,0.000f);
        P2("tech","shaft",0.00f,19.51f,-18.54f,0.00f,24.00f,0.00f,12,0.00f,19.51f,-10.04f,0.250f,0.000f,0.000f);
        P2("tech","flute",0.00f,19.51f,-19.04f,0.00f,24.00f,0.00f,12,0.00f,19.51f,-10.04f,0.250f,0.000f,0.000f);
        P2("tech","tip",0.00f,19.51f,-27.04f,0.00f,24.00f,0.00f,12,0.00f,19.51f,-10.04f,0.250f,0.000f,0.000f);
        P("golem","legL",-3.50f,8.00f,0.00f,-3.50f,16.00f,0.00f,1);
        P("golem","legR",3.50f,8.00f,0.00f,3.50f,16.00f,0.00f,2);
        P("golem","waist",0.00f,18.50f,0.00f,0.00f,18.50f,0.00f,0);
        P("golem","body",0.00f,27.00f,0.00f,0.00f,27.00f,0.00f,0);
        P("golem","armL",-12.00f,24.00f,-15.00f,-12.00f,24.00f,-15.00f,0);
        P("golem","armR",12.00f,16.00f,0.00f,12.00f,31.00f,0.00f,4);
        P("golem","bicepL",-12.00f,24.00f,-6.00f,-12.00f,24.00f,-6.00f,0);
        P("golem","bicepR",12.00f,22.00f,0.00f,12.00f,31.00f,0.00f,4);
        P("golem","shoulderL",-12.00f,29.50f,0.00f,-12.00f,29.50f,0.00f,0);
        P("golem","shoulderR",12.00f,29.50f,0.00f,12.00f,31.00f,0.00f,4);
        P("golem","forearmL",-12.00f,24.00f,-23.50f,-12.00f,24.00f,-23.50f,0);
        P("golem","forearmR",12.00f,8.50f,0.00f,12.00f,31.00f,0.00f,4);
        P("golem","head",0.00f,36.00f,-3.50f,0.00f,31.00f,-3.50f,5);
        P("golem","nose",0.00f,34.00f,-8.50f,0.00f,31.00f,-3.50f,5);
        P("golem","fist",-12.20f,24.00f,-31.00f,-12.20f,24.00f,-31.00f,0);
        P("golem","stem",-12.20f,28.50f,-31.60f,-12.20f,28.50f,-31.60f,0);
        P("golem","leaf",-13.10f,28.30f,-31.50f,-13.10f,28.30f,-31.50f,0);
        P("golem","petalF",-12.20f,33.70f,-32.40f,-12.20f,33.70f,-32.40f,0);
        P("golem","petalB",-12.20f,33.70f,-30.60f,-12.20f,33.70f,-30.60f,0);
        P("golem","petalL",-14.00f,33.70f,-31.20f,-14.00f,33.70f,-31.20f,0);
        P("golem","petalR",-11.20f,33.70f,-31.20f,-11.20f,33.70f,-31.20f,0);
        P("golem","petalT",-12.20f,35.20f,-31.40f,-12.20f,35.20f,-31.40f,0);
        P("golem","center",-12.20f,35.35f,-31.40f,-12.20f,35.35f,-31.40f,0);
        P("golem","pollen",-12.20f,35.65f,-31.40f,-12.20f,35.65f,-31.40f,0);
        P("guard","legL",-2.00f,6.00f,0.00f,-2.00f,6.00f,0.00f,0);
        P("guard","legR",2.00f,6.00f,0.00f,2.00f,6.00f,0.00f,0);
        P("guard","body",0.00f,18.00f,0.00f,0.00f,18.00f,0.00f,0);
        P("guard","armL",-6.00f,18.00f,0.00f,-6.00f,24.00f,0.00f,15);
        P("guard","head",0.00f,28.00f,0.00f,0.00f,24.00f,0.00f,17);
        P("guard","cap",0.00f,31.50f,0.00f,0.00f,24.00f,0.00f,16);
        P("guard","visor",0.00f,30.40f,-6.10f,0.00f,24.00f,0.00f,16);
        P("guard","capbtn",0.00f,33.25f,0.00f,0.00f,24.00f,0.00f,16);
        P("guard","wire",4.05f,24.00f,1.15f,0.00f,24.00f,0.00f,17);
        P("guard","radio",-4.80f,15.00f,0.00f,-4.80f,15.00f,0.00f,0);
        P("guard","ant",-4.90f,17.50f,0.00f,-4.90f,17.50f,0.00f,0);
        P2("guard","upperR",6.00f,21.00f,0.00f,6.00f,21.00f,0.00f,0,6.00f,24.00f,0.00f,0.350f,0.000f,0.000f);
        P("guard","elbow",6.00f,18.36f,-2.06f,6.00f,18.36f,-2.06f,0);
        P2("guard","foreR",6.00f,15.36f,-2.06f,6.00f,18.36f,-2.06f,14,6.00f,18.36f,-2.06f,2.350f,0.000f,0.000f);
        P("guard","lensL",-2.15f,28.25f,-4.35f,0.00f,24.00f,0.00f,17);
        P("guard","lensR",2.15f,28.25f,-4.35f,0.00f,24.00f,0.00f,17);
        P("guard","bridge",0.00f,28.65f,-4.40f,0.00f,24.00f,0.00f,17);
        P("guard","rimT",0.00f,29.28f,-4.40f,0.00f,24.00f,0.00f,17);
        P("guard","armGL",-4.17f,28.65f,-2.10f,0.00f,24.00f,0.00f,17);
        P("guard","armGR",4.17f,28.65f,-2.10f,0.00f,24.00f,0.00f,17);
        P2("guard","grip",6.00f,22.58f,-6.33f,6.00f,18.36f,-2.06f,14,6.00f,22.58f,-6.33f,0.550f,0.000f,-0.550f);
        P2("guard","guardB",6.00f,25.38f,-6.33f,6.00f,18.36f,-2.06f,14,6.00f,22.58f,-6.33f,0.550f,0.000f,-0.550f);
        P2("guard","shaft",6.00f,31.58f,-6.33f,6.00f,18.36f,-2.06f,14,6.00f,22.58f,-6.33f,0.550f,0.000f,-0.550f);
        P2("guard","tip",6.00f,38.08f,-6.33f,6.00f,18.36f,-2.06f,14,6.00f,22.58f,-6.33f,0.550f,0.000f,-0.550f);
        P2("guard","side",8.40f,24.58f,-6.33f,6.00f,18.36f,-2.06f,14,6.00f,22.58f,-6.33f,0.550f,0.000f,-0.550f);
        P("mutant","legFL",-9.00f,9.00f,-8.00f,-9.00f,18.00f,-8.00f,21);
        P("mutant","legFR",9.00f,9.00f,-8.00f,9.00f,18.00f,-8.00f,23);
        P("mutant","legBL",-9.00f,9.00f,8.00f,-9.00f,18.00f,8.00f,20);
        P("mutant","legBR",9.00f,9.00f,8.00f,9.00f,18.00f,8.00f,22);
        P("mutant","body",0.00f,19.00f,0.00f,0.00f,19.00f,0.00f,0);
        P("mutant","core",0.00f,19.00f,-7.10f,0.00f,19.00f,-7.10f,0);
        P("mutant","tank",0.00f,27.50f,5.50f,0.00f,27.50f,5.50f,0);
        P("mutant","sp1",-5.00f,27.00f,-2.00f,-5.00f,27.00f,-2.00f,0);
        P("mutant","sp2",5.00f,28.00f,-1.00f,5.00f,28.00f,-1.00f,0);
        P("mutant","sp3",0.00f,33.50f,5.00f,0.00f,33.50f,5.00f,0);
        P("mutant","sp4",-5.00f,26.00f,5.00f,-5.00f,26.00f,5.00f,0);
        P("mutant","neck1",0.00f,28.00f,-3.00f,0.00f,28.00f,-3.00f,0);
        P("mutant","neck2",0.00f,33.00f,-6.00f,0.00f,28.00f,-9.00f,24);
        P("mutant","head",0.00f,35.50f,-15.00f,0.00f,28.00f,-9.00f,24);
        P("mutant","horn",0.00f,42.00f,-15.00f,0.00f,28.00f,-9.00f,24);
        P("mutant","mouth",0.00f,30.30f,-15.50f,0.00f,28.00f,-9.00f,24);
        P("mutant","jaw",0.00f,27.75f,-15.50f,0.00f,29.50f,-10.00f,25);
        P("mutant","tU1",-3.90f,30.40f,-20.20f,0.00f,28.00f,-9.00f,24);
        P("mutant","tU2",-1.00f,30.40f,-20.20f,0.00f,28.00f,-9.00f,24);
        P("mutant","tU3",2.00f,30.40f,-20.20f,0.00f,28.00f,-9.00f,24);
        P("mutant","tU4",4.20f,30.40f,-20.20f,0.00f,28.00f,-9.00f,24);
        P("mutant","tL1",-2.60f,30.10f,-20.00f,0.00f,29.50f,-10.00f,25);
        P("mutant","tL2",0.60f,30.10f,-20.00f,0.00f,29.50f,-10.00f,25);
        P("mutant","tL3",3.20f,30.10f,-20.00f,0.00f,29.50f,-10.00f,25);
    }
    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return 0.5f - 0.5f * (float) Math.cos(Math.PI * x); }
    /** mutant: chůze čtyřnožce s opřenými nohami (pořadí LZ, LP, PZ, PP), vrací {úhel, zdvih} */
    private static float[] gait(float p) { final float L = 18, S = 3.2f, D = 0.72f; float u, lift = 0;
        if (p < D) u = 1 - 2 * p / D; else { float q = (p - D) / (1 - D); u = -1 + 2 * (0.5f - 0.5f * (float) Math.cos(Math.PI * q)); lift = (float) Math.sin(Math.PI * q) * 2.2f; }
        return new float[]{(float) Math.asin(Math.max(-1, Math.min(1, u * S / L))), lift}; }
    /** sekuriťák si jednou za ~30 s upraví čepici (0..1..0 během 2 s) */
    private static float capAdj(Live l, float t) { long c = ((long) t + l.mob.getEntityId() * 37L) % 600; if (c >= 40) return 0f; return (float) Math.sin(c / 40.0 * Math.PI); }
    private static final class Live { int fxTick = -1; org.bukkit.Location last; final LivingEntity mob; final List<ItemDisplay> d = new ArrayList<>(); final List<Part> parts; float phase; Live(LivingEntity m, List<Part> p) { mob = m; parts = p; } }
    private final Map<UUID, Live> live = new HashMap<>();
    private final Plugin pl;
    public MobSkins(Plugin pl) { this.pl = pl; INSTANCE = this; Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1, 1); Bukkit.getPluginManager().registerEvents(this, pl); }

    /** který model k mobovi patří (null = žádný) */
    public static String skinOf(LivingEntity m) {
        Set<String> t = m.getScoreboardTags();
        if (t.contains("sv_boss")) return "guardian";
        if (t.contains("sv_qc")) return "questc";
        for (String x : t) if (x.startsWith("ss_skin:")) return x.substring(8);
        if (!t.contains("sv_elite")) return null;
        return switch (m.getType()) { case ZOMBIE -> "knight"; case SKELETON -> "hunter"; case SPIDER -> "weaver"; case CREEPER -> "storm"; default -> null; };
    }
    public void attach(LivingEntity m) {
        String s = skinOf(m); if (s == null || live.containsKey(m.getUniqueId())) return;
        List<Part> ps = SKINS.get(s); if (ps == null) return;
        m.setInvisible(true);
        var eq = m.getEquipment();   // brnění a zbraně by visely ve vzduchu – vzhled dělá model
        if (eq != null) { eq.setArmorContents(new ItemStack[4]); if (m.getType() != EntityType.SKELETON) eq.setItemInMainHand(null); }
        Live l = new Live(m, ps);
        for (Part p : ps) {
            ItemStack it = new ItemStack(org.bukkit.Material.PAPER); var meta = it.getItemMeta(); meta.setItemModel(new NamespacedKey("squarestar", "mob_" + p.mob() + "_" + p.name().toLowerCase(java.util.Locale.ROOT))); it.setItemMeta(meta);
            var sl = m.getLocation(); sl.setYaw(0); sl.setPitch(0);
            ItemDisplay d = m.getWorld().spawn(sl, ItemDisplay.class, e -> { e.setItemStack(it); e.setPersistent(false); e.setTeleportDuration(2); e.setInterpolationDuration(2);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); e.setViewRange(1.2f); e.addScoreboardTag("sv_skinpart");
                if (p.name().equals("lamp")) e.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); });   // lampa na helmě svítí
            l.d.add(d);
        }
        live.put(m.getUniqueId(), l);
        pose(l, true);
    }
    private void tick() {
        for (var it = live.values().iterator(); it.hasNext(); ) { Live l = it.next();
            if (!l.mob.isValid() || l.mob.isDead()) { for (var d : l.d) d.remove(); it.remove(); continue; }
            boolean seen = false; for (var p : l.mob.getWorld().getPlayers()) if (p.getLocation().distanceSquared(l.mob.getLocation()) < 64 * 64) { seen = true; break; }
            if (seen) pose(l, false); }
    }
    private final Map<UUID, Long> attack = new HashMap<>();
    /** spustí útočnou animaci (mutant: postaví se, zařve, dupne – 30 ticků) */
    public static void trigger(LivingEntity m) { if (INSTANCE != null) INSTANCE.attack.put(m.getUniqueId(), (long) Bukkit.getCurrentTick()); }
    /** mob se načetl do světa (spawn, načtení chunku, restart) -> nasadit model */
    @org.bukkit.event.EventHandler public void added(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent e) {
        if (e.getEntity() instanceof LivingEntity m && skinOf(m) != null) Bukkit.getScheduler().runTask(pl, () -> { if (m.isValid()) attach(m); });
    }
    /** mob zaútočil -> máchnutí rukou */
    @org.bukkit.event.EventHandler public void hit(org.bukkit.event.entity.EntityDamageByEntityEvent e) { if (live.containsKey(e.getDamager().getUniqueId())) attack.put(e.getDamager().getUniqueId(), (long) Bukkit.getCurrentTick()); }
    private void pose(Live l, boolean first) {
        var v = l.mob.getVelocity(); double mv = l.last != null && l.last.getWorld() == l.mob.getWorld() ? Math.hypot(l.mob.getLocation().getX() - l.last.getX(), l.mob.getLocation().getZ() - l.last.getZ()) : 0;
        l.last = l.mob.getLocation(); double sp = Math.min(1, Math.max(Math.hypot(v.getX(), v.getZ()), mv) * 8);   // i NPC posouvané teleportem (golemové)
        l.phase += (float) (0.12 + sp * 0.6);
        float amp = (float) (sp * 1.05), sw = (float) Math.sin(l.phase) * amp;   // výrazný švih jako v trailerech
        float body = (float) Math.toRadians(l.mob instanceof org.bukkit.entity.Mob mb && !mb.hasAI() || l.mob instanceof org.bukkit.entity.Mannequin ? l.mob.getLocation().getYaw() : l.mob.getBodyYaw()), th = (float) Math.PI - body;   // model kouká do -z, Minecraft yaw 0 = +z   // NPC bez AI: tělo podle natočení   // model zobrazený jako předmět je otočený o 180°
        var loc = l.mob.getLocation(); float headYaw = (float) Math.toRadians(loc.getYaw()) - body, headPitch = (float) Math.toRadians(loc.getPitch());
        while (headYaw > Math.PI) headYaw -= (float) (2 * Math.PI); while (headYaw < -Math.PI) headYaw += (float) (2 * Math.PI);
        headYaw = Math.max(-1.2f, Math.min(1.2f, headYaw));
        loc.setYaw(0); loc.setPitch(0);
        float t = Bukkit.getCurrentTick();
        float breath = (float) Math.sin(t * 0.08) * 0.35f + (float) Math.abs(Math.sin(l.phase)) * amp * 0.9f;   // dýchání + poskakování při chůzi
        if (sp < 0.1) headYaw += (float) Math.sin(t * 0.025 + l.mob.getEntityId()) * 0.45f;           // když stojí, rozhlíží se
        boolean wave = false;   // QuestChallenger zamává, když přijde hráč
        if (l.mob instanceof org.bukkit.entity.WanderingTrader && sp < 0.1) for (var e : l.mob.getNearbyEntities(5, 3, 5)) if (e instanceof org.bukkit.entity.Player) { wave = true; break; }
        Long at = attack.get(l.mob.getUniqueId()); float atk = at == null ? 0 : Math.max(0, 1 - (t - at) / 7f);   // máchnutí po útoku
        float scale = 2f * (float) (l.mob.getAttribute(org.bukkit.attribute.Attribute.SCALE) != null ? l.mob.getAttribute(org.bukkit.attribute.Attribute.SCALE).getValue() : 1);
        if (l.mob instanceof org.bukkit.entity.Creeper c && c.getFuseTicks() > 0) { float f = c.getFuseTicks() / (float) Math.max(1, c.getMaxFuseTicks()); scale = scale * (1 + 0.18f * f) + (float) Math.sin(t * 1.3) * 0.04f * f; }
        boolean mut = !l.parts.isEmpty() && l.parts.get(0).mob().equals("mutant"); float gt = (float) ((l.phase / (2 * Math.PI) * 0.5) % 1), drop = 0;
        if (mut && sp > 0.08) { float hip = 18; for (float o : new float[]{0, .25f, .5f, .75f}) { float[] g = gait((gt + o) % 1); if (g[1] == 0) hip = Math.min(hip, 18 * (float) Math.cos(g[0])); } drop = hip - 18; }
        float ma = at == null ? 1 : (t - at) / 30f; boolean matk = mut && ma >= 0 && ma < 1;
        float rear = !matk ? 0 : ma < .4f ? ease(ma / .4f) : ma < .55f ? 1 - ease((ma - .4f) / .15f) : 0;
        float slam = !matk ? 0 : ma > .45f && ma < .55f ? ease((ma - .45f) / .1f) : ma >= .55f ? 1 - ease((ma - .55f) / .3f) : 0;
        float roar = !matk ? 0 : ma < .35f ? ease(ma / .35f) : ma < .6f ? 1 : 1 - ease((ma - .6f) / .3f);
        float jaw = 0.55f * roar + 0.05f + 0.05f * ((float) Math.sin(t * 0.08) + 1) + (sp < 0.08 && (t % 200) > 170 ? 0.25f * (float) Math.sin(((t % 200) - 170) / 30f * Math.PI) : 0) + (sp > 0.08 ? 0.1f * (float) Math.abs(Math.sin(l.phase)) : 0);
        for (int i = 0; i < l.parts.size(); i++) { Part p = l.parts.get(i); ItemDisplay d = l.d.get(i); if (!d.isValid()) continue;
            Quaternionf local = new Quaternionf(); float lift = 0;
            switch (p.swing()) {
                case 1 -> local.rotateX(sw);
                case 2 -> local.rotateX(-sw);
                case 3 -> local.rotateX(-sw * 0.7f + (float) Math.sin(t * 0.08) * 0.04f);
                case 4 -> { if (wave) local.rotateX(-2.7f).rotateZ((float) Math.sin(t * 0.45) * 0.45f); else local.rotateX(sw * 0.7f - atk * 1.6f + (float) Math.sin(t * 0.08) * 0.04f); }
                case 8 -> local.rotateY(t * 0.06f);
                case 10 -> local.rotateX(minerAngle(l, t));
                case 13 -> { float w = wipe(l, t);   // levá ruka: normálně drží krumpáč, při otírání jde k čelu
                    if (w <= 0) local.rotateX(minerAngle(l, t));
                    else local.rotateX(minerAngle(l, t) * (1 - w) - 1.05f * w).rotateY(-0.55f * w).rotateZ((float) Math.sin(t * 0.6) * 0.18f * w); }
                case 11 -> { float c = (float) Math.sin((t + l.mob.getEntityId() * 5) * 0.16);   // kopáč: nabrat a hodit lopatou
                    local.rotateX(c * 0.45f).rotateY((float) Math.max(0, -c) * 0.5f); }
                case 12 -> local.rotateX((float) Math.sin(t * 2.7) * 0.03f).rotateY((float) Math.cos(t * 3.1) * 0.03f);   // technik: vrták se třese
                case 14 -> local.rotateX((float) Math.max(0, Math.sin(t * 0.21)) * (t % 160 < 50 ? 0.22f : 0.03f));   // sekuriťák: ťukání obuškem o rameno
                case 15 -> { float c = capAdj(l, t); local.rotateX(-2.3f * c).rotateZ(0.35f * c).rotateY((float) Math.sin(t * 0.5) * 0.25f * c); }   // levá ruka k čepici
                case 16 -> { float c = capAdj(l, t); local.rotateY(-headYaw + (float) Math.sin(t * 0.5) * 0.28f * c).rotateX(-headPitch); }   // čepice: točí s ní doleva-doprava
                case 17 -> { float c = capAdj(l, t); local.rotateY(-headYaw).rotateX(-headPitch - 0.15f * c); }   // hlava se při úpravě skloní
                case 5 -> local.rotateY(-headYaw).rotateX(-headPitch);
                case 20, 21, 22, 23 -> { if (sp > 0.08 && !matk) { float[] g = gait((gt + (p.swing() - 20) * 0.25f) % 1); local.rotateX(g[0]); lift = g[1]; }
                    if (matk && (p.swing() == 21 || p.swing() == 23)) local.rotateX(0.9f * rear - 0.3f * slam); }
                case 24 -> local.rotateY(-headYaw).rotateX(-headPitch + 0.05f * (float) Math.sin(t * 0.08) + 0.35f * slam - 0.25f * rear);
                case 25 -> local.rotateY(-headYaw).rotateX(-headPitch + 0.05f * (float) Math.sin(t * 0.08) + 0.35f * slam - 0.25f * rear - jaw);
                case 6 -> local.rotateY(sw * 0.5f).rotateZ((float) Math.max(0, Math.sin(l.phase)) * amp * 0.3f);
                case 7 -> local.rotateY(-sw * 0.5f).rotateZ((float) Math.max(0, -Math.sin(l.phase)) * amp * 0.3f);
                default -> { }
            }
            Vector3f base = new Vector3f(p.c()); Quaternionf br = new Quaternionf();
            if (p.br() != null) { base.sub(p.bp()); p.br().transform(base); base.add(p.bp()); br.set(p.br()); }
            Vector3f off = base.sub(p.pivot()); local.transform(off); off.add(p.pivot());
            if (matk && p.swing() != 20 && p.swing() != 22) {   // celé tělo se zvedne kolem zadních nohou
                Quaternionf rp = new Quaternionf().rotateX(0.5f * rear); Vector3f piv = new Vector3f(0, 9, 8);
                off.sub(piv); rp.transform(off); off.add(piv); off.y -= 1.5f * slam; local = new Quaternionf(rp).mul(local); }
            if (mut) { if (p.swing() >= 20 && p.swing() <= 23) off.y += drop + lift; else off.y += drop + (float) Math.sin(t * 0.08) * 0.35f; }
            else if (p.swing() != 1 && p.swing() != 2 && p.swing() != 6 && p.swing() != 7) off.y += breath;
            if (p.swing() == 8) off.y += (float) Math.sin(t * 0.1) * 1.2f;   // vykřičník se vznáší   // nohy stojí, tělo dýchá
            off.mul(scale / 2f / 16f);
            Quaternionf q = new Quaternionf().rotateY(th).mul(local).mul(br).rotateY((float) Math.PI);   // ItemDisplay každý díl otočí o 180° kolem jeho středu -> vyrušit
            new Quaternionf().rotateY(th).transform(off);
            if (!first && d.getLocation().distanceSquared(loc) > 1e-6) { var dl = loc.clone(); dl.setYaw(0); dl.setPitch(0); d.teleport(dl); }   // natočení dělá jen transformace (jinak by se otočil dvakrát)
            if (!first) { var o = d.getTransformation();   // beze změny nic neposílat
                if (o.getTranslation().distanceSquared(off) < 1.2e-5f && Math.abs(o.getLeftRotation().dot(q)) > 0.99995f && Math.abs(o.getScale().x - scale) < 0.004f) continue; }
            d.setInterpolationDelay(0); d.setInterpolationDuration(2);
            d.setTransformation(new org.bukkit.util.Transformation(off, q, new Vector3f(scale, scale, scale), new Quaternionf()));
        }
    }
    /** horník: napřáhnout -> seknout -> zaseknutý krumpáč (cukání) -> vytrhnout ze skály. Cyklus 40 ticků. */
    /** 0 = kope, 0..1 = otírá si pot (po dvou úderech: celý cyklus 120 ticků, posledních 40 otírání) */
    private static float wipe(Live l, float t) {
        float cyc = (t + l.mob.getEntityId() * 7) % 120; if (cyc < 80) return 0;
        float w = (cyc - 80) / 40f; return w < 0.2f ? smooth(w / 0.2f) : w > 0.8f ? smooth((1 - w) / 0.2f) : 1;
    }
    private float minerAngle(Live l, float t) {
        float w = wipe(l, t);
        if (w > 0) return 0.35f * w;   // při otírání krumpáč sklopí dolů a opře se
        float c = ((t + l.mob.getEntityId() * 7) % 40) / 40f;
        float a;
        if (c < 0.30f) a = -1.0f * smooth(c / 0.30f);                                   // pomalé napřažení
        else if (c < 0.36f) a = -1.0f + 1.75f * ((c - 0.30f) / 0.06f);                    // rychlý úder
        else if (c < 0.72f) a = 0.75f + (float) Math.sin((c - 0.36f) / 0.36f * Math.PI * 4) * 0.07f;   // zaseknutý, cuká
        else if (c < 0.80f) a = 0.75f - 1.15f * smooth((c - 0.72f) / 0.08f);             // vytrhnout
        else a = -0.4f + 0.4f * smooth((c - 0.80f) / 0.20f);                              // zpátky do klidu
        int tick = (int) ((t + l.mob.getEntityId() * 7) % 40);
        if ((tick == 14 || tick == 30) && w <= 0 && l.fxTick != (int) t) { l.fxTick = (int) t;                          // úder a vytržení: kamínky + zvuk
            var loc = l.mob.getLocation(); double yr = Math.toRadians(loc.getYaw());
            var h = loc.clone().add(-Math.sin(yr) * 1.0, 1.1, Math.cos(yr) * 1.0);
            h.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, h, tick == 14 ? 10 : 18, 0.15, 0.15, 0.15, org.bukkit.Material.RED_SANDSTONE.createBlockData());
            h.getWorld().playSound(h, tick == 14 ? org.bukkit.Sound.BLOCK_STONE_HIT : org.bukkit.Sound.BLOCK_STONE_BREAK, 0.6f, tick == 14 ? 0.8f : 1.3f);
        }
        return a;
    }
    private static float smooth(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    public void clearAll() { for (Live l : live.values()) for (var d : l.d) d.remove(); live.clear(); }
}
