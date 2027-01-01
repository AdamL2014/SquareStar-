package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.*;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerChangedWorldEvent;

import java.lang.reflect.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Roční období: barva listí a trávy se mění přímo v biomech (server je posílá hráčům při připojení), k tomu padá listí, květy nebo sníh a v létě svítí světlušky.
 * Období se střídají po pár skutečných dnech (config rocni-obdobi.dny), /ss obdobi ho přepne ručně.
 */
public final class Obdobi implements Listener {
    public static Obdobi I; static final int ZIMA = 0, JARO = 1, LETO = 2, PODZIM = 3; private static final String[] ID = {"zima", "jaro", "leto", "podzim"}, NAME = {"&b❄ Zima", "&d🌸 Jaro", "&a☀ Léto", "&6🍂 Podzim"};
    private static final ZoneId ZONE = ZoneId.of("Europe/Prague"); private static final long START = LocalDate.of(2027, 1, 1).toEpochDay();
    private final SquareStar pl; private int now = -1; private final Map<Object, Object> vanilla = new HashMap<>();
    public Obdobi(SquareStar pl) {
        I = this; this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); apply(season()); Bukkit.getScheduler().runTaskTimer(pl, () -> { int s = season(); if (s != now) change(s); }, 1200, 1200); Bukkit.getScheduler().runTaskTimer(pl, this::leaves, 100, 6);
    }
    private int len() { return Math.max(1, pl.getConfig().getInt("rocni-obdobi.dny", 3)); }
    private int season() { int f = Arrays.asList(ID).indexOf(pl.getConfig().getString("rocni-obdobi.pevne", "")); return f >= 0 ? f : (int) Math.floorMod(Math.floorDiv(LocalDate.now(ZONE).toEpochDay() - START, (long) len()), 4L); }
    /** text do mobilu: období a kolik dní zbývá */
    String text() { if (!pl.getConfig().getString("rocni-obdobi.pevne", "").isEmpty()) return NAME[now]; int d = len() - (int) Math.floorMod(LocalDate.now(ZONE).toEpochDay() - START, (long) len()); return NAME[now] + " &7" + d + (d == 1 ? " den" : d < 5 ? " dny" : " dní"); }
    private void change(int s) { apply(s); for (Player p : Bukkit.getOnlinePlayers()) if (SvSurvival.is(p.getWorld())) { U.title(p, NAME[s], "&7Začalo nové roční období"); U.msg(p, NAME[s] + " &7je tady! Nové barvy listí a trávy uvidíš, až se znovu připojíš."); } }
    public boolean command(org.bukkit.command.CommandSender s, String a) { String k = a.toLowerCase(Locale.ROOT).replace("léto", "leto"); if (!k.equals("auto") && !Arrays.asList(ID).contains(k)) { s.sendMessage(U.c("&7/ss obdobi &fjaro|leto|podzim|zima|auto")); return true; } pl.getConfig().set("rocni-obdobi.pevne", k.equals("auto") ? "" : k); pl.saveConfig(); int n = season(); if (n != now) change(n); s.sendMessage(U.c("&aRoční období: " + text())); return true; }

    // ---------------- barvy biomů ----------------
    private static int mix(int a, int b, double t) { int o = 0; for (int i = 16; i >= 0; i -= 8) { int x = a >> i & 255, y = b >> i & 255; o |= (int) (x + (y - x) * t) << i; } return o; }
    /** {listí, tráva} nebo null = zůstane jako ve hře; stálezelené, suché a podzemní biomy se skoro nemění */
    private static int[] color(String b, int s) {
        if (s == LETO || b.matches(".*(jungle|desert|badlands|mangrove|nether|crimson|warped|soul|basalt|end_.*|the_end|the_void|lush|deep_dark|dripstone|mushroom|pale).*")) return null; if (b.contains("savanna")) return s == PODZIM ? new int[]{0xB58A3A, 0xB8A04C} : null;
        int h = Math.floorMod(b.hashCode(), 3); boolean cold = b.matches(".*(taiga|snowy|frozen|grove|windswept|stony|peaks|slopes).*") && !b.contains("cherry");
        return switch (s) {
            case PODZIM -> { int f = b.contains("birch") ? 0xE8B93C : b.contains("dark_forest") ? 0xA8401C : b.contains("swamp") ? 0x8A6A2C : b.contains("cherry") || b.contains("flower") ? 0xD4622A : b.equals("forest") ? 0xDB7A22 : new int[]{0xD9862A, 0xC9602A, 0xE0A530}[h]; yield new int[]{cold ? mix(f, 0x8A9A5A, .35) : f, cold ? 0xA3A064 : 0xB39F52}; }
            case JARO -> new int[]{b.contains("birch") ? 0xA4DE5C : b.contains("swamp") ? 0x86A846 : cold ? 0x7FBF6E : 0x86DB4A, cold ? 0x8CC47C : 0x84D152};
            default -> new int[]{cold ? 0xF0FAFF : b.contains("swamp") ? 0xB4C4BE : 0xE6F3F8, cold ? 0xF2FBFF : 0xDDEFEA};
        };
    }
    private static Object field(Object o, Class<?> c, String n) throws ReflectiveOperationException { Field f = c.getDeclaredField(n); f.setAccessible(true); return f.get(o); }
    @SuppressWarnings({"unchecked", "rawtypes"}) private void apply(int s) {
        now = s; try {
            Class<?> cr = Class.forName("org.bukkit.craftbukkit.CraftRegistry"), rk = Class.forName("net.minecraft.resources.ResourceKey"), bi = Class.forName("net.minecraft.world.level.biome.Biome"), fx = Class.forName("net.minecraft.world.level.biome.BiomeSpecialEffects"), ri = Class.forName("net.minecraft.core.RegistrationInfo");
            Object reg = cr.getMethod("getMinecraftRegistry", rk).invoke(null, Class.forName("net.minecraft.core.registries.Registries").getField("BIOME").get(null)); Map infos = (Map) field(reg, Class.forName("net.minecraft.core.MappedRegistry"), "registrationInfos");
            Field ef = bi.getDeclaredField("specialEffects"); ef.setAccessible(true); Constructor<?> mk = fx.getDeclaredConstructors()[0], mi = ri.getDeclaredConstructors()[0]; mk.setAccessible(true); int n = 0;
            for (Map.Entry e : (Set<Map.Entry>) reg.getClass().getMethod("entrySet").invoke(reg)) {
                String id = e.getKey().toString().replaceAll(".*[:/ ]([a-z_0-9]+)]$", "$1"); Object b = e.getValue(), v = vanilla.computeIfAbsent(b, k -> { try { return ef.get(k); } catch (IllegalAccessException x) { throw new IllegalStateException(x); } }); int[] c = color(id, s);
                if (c == null) { ef.set(b, v); } else { Optional<?> dry = (Optional<?>) field(v, fx, "dryFoliageColorOverride"); ef.set(b, mk.newInstance(field(v, fx, "waterColor"), Optional.of(c[0]), dry, Optional.of(c[1]), field(v, fx, "grassColorModifier"))); n++; }
                // klient zná biomy ze své hry a nečekal by změnu: bez značky „známý balíček“ mu je server pošle celé
                Object in = infos.get(e.getKey()); if (in != null && ((Optional<?>) field(in, ri, "knownPackInfo")).isPresent()) infos.put(e.getKey(), mi.newInstance(Optional.empty(), field(in, ri, "lifecycle")));
            }
            pl.getLogger().info("Roční období: " + ID[s] + " (" + n + " biomů)");
        } catch (ReflectiveOperationException | RuntimeException e) { pl.getLogger().warning("Roční období – barvy nejdou změnit: " + e); }
    }

    // ---------------- listí, květy, sníh a světlušky ----------------
    private static final Color[] FALL = {Color.fromRGB(0xE08A2A), Color.fromRGB(0xC9502A), Color.fromRGB(0xE8C040), Color.fromRGB(0x9A4A24)}, PINK = {Color.fromRGB(0xFFC4DC), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xF79AC0)};
    private void leaves() {
        var r = ThreadLocalRandom.current(); for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getWorld().getName().equals(SvSurvival.SURV) || now == LETO && p.getWorld().isDayTime() || p.getEyeLocation().getBlock().getLightFromSky() < 5) continue; Location l = p.getLocation(); if (color(l.getBlock().getBiome().getKey().getKey(), now == LETO ? JARO : now) == null) continue;
            if (now == ZIMA) { if (!p.getWorld().hasStorm()) for (int i = 0; i < 5; i++) p.spawnParticle(Particle.SNOWFLAKE, l.clone().add(r.nextDouble(-12, 12), r.nextDouble(3, 9), r.nextDouble(-12, 12)), 0, r.nextDouble(-.04, .04), -.12, r.nextDouble(-.04, .04), 1); continue; }
            if (now == LETO) { if (r.nextInt(3) == 0) p.spawnParticle(Particle.FIREFLY, l.clone().add(r.nextDouble(-10, 10), r.nextDouble(.4, 3), r.nextDouble(-10, 10)), 1, .2, .2, .2, 0); continue; }
            Color[] c = now == PODZIM ? FALL : PINK; int out = 0; for (int i = 0; i < 26 && out < 3; i++) { Block b = l.getBlock().getRelative(r.nextInt(-13, 14), r.nextInt(0, 12), r.nextInt(-13, 14)); if (!Tag.LEAVES.isTagged(b.getType()) || b.getType() == Material.SPRUCE_LEAVES || !b.getRelative(0, -1, 0).getType().isAir()) continue; out++; p.spawnParticle(Particle.TINTED_LEAVES, b.getLocation().add(r.nextDouble(), -.05, r.nextDouble()), 1, 0, 0, 0, 0, c[r.nextInt(c.length)]); }
            if (now == PODZIM && out > 0 && r.nextInt(40) == 0) p.playSound(l.clone().add(r.nextDouble(-5, 5), 2, r.nextDouble(-5, 5)), Sound.BLOCK_AZALEA_LEAVES_STEP, SoundCategory.AMBIENT, .5f, r.nextFloat(.7f, 1.1f));
        }
    }
    private final Set<UUID> told = new HashSet<>();
    @EventHandler public void enter(PlayerChangedWorldEvent e) { Player p = e.getPlayer(); if (p.getWorld().getName().equals(SvSurvival.SURV) && told.add(p.getUniqueId())) Bukkit.getScheduler().runTaskLater(pl, () -> { if (p.isOnline() && SvSurvival.is(p.getWorld())) U.bar(p, text()); }, 80); }
}
