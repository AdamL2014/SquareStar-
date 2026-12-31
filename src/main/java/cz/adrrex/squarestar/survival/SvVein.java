package cz.adrrex.squarestar.survival;

import cz.adrrex.squarestar.SquareStar;
import cz.adrrex.squarestar.U;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.*;

/**
 * Tree Capitator: skrčený (Shift) se sekerou pokácíš celý strom naráz, bez Shiftu jen jeden blok.
 * Vein Miner: skrčený s krumpáčem vytěžíš celou žílu rudy.
 * Každý blok jde přes normální rozbití (ochrana rezidencí, odměny, opotřebení nástroje platí).
 */
public class SvVein implements Listener {
    private static final int MAX_LOGS = 96, MAX_ORES = 48;
    private final SquareStar pl;
    private boolean busy;

    public SvVein(SquareStar pl) { this.pl = pl; Bukkit.getPluginManager().registerEvents(this, pl); }

    private static boolean log(Material m) { return Tag.LOGS.isTagged(m) || m == Material.MUSHROOM_STEM || m == Material.CRIMSON_STEM || m == Material.WARPED_STEM; }
    private static boolean ore(Material m) { String n = m.name(); return n.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS; }
    private static Material oreKind(Material m) {   // hluboká i normální ruda se berou jako jedna žíla
        String n = m.name().replace("DEEPSLATE_", ""); try { return Material.valueOf(n); } catch (Exception e) { return m; }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void brk(BlockBreakEvent e) {
        if (busy) return;
        Player p = e.getPlayer(); Block b = e.getBlock();
        if (!SvSurvival.is(b.getWorld()) || p.getGameMode() != GameMode.SURVIVAL) return;
        ItemStack tool = p.getInventory().getItemInMainHand(); String t = tool.getType().name();
        List<Block> todo;
        if (t.endsWith("_AXE") && log(b.getType()) && p.isSneaking()) {
            todo = flood(b, x -> x.getType() == b.getType(), MAX_LOGS, true);
            if (!natural(todo)) return;   // jen opravdový strom (má listí), ne trámy domu
        } else if (t.endsWith("_PICKAXE") && ore(b.getType()) && p.isSneaking()) {
            Material k = oreKind(b.getType());
            todo = flood(b, x -> ore(x.getType()) && oreKind(x.getType()) == k, MAX_ORES, false);
        } else return;
        todo.remove(b);
        if (todo.isEmpty()) return;
        final List<Block> list = todo;
        Bukkit.getScheduler().runTask(pl, () -> {   // až po rozbití prvního bloku
            busy = true;
            int done = 0;
            try {
                for (Block x : list) {
                    ItemStack hand = p.getInventory().getItemInMainHand();
                    if (!hand.getType().name().equals(t) || broken(hand)) break;   // nástroj se skoro rozbil -> stop, ať nezmizí
                    if (x.getType().isAir()) continue;
                    if (p.breakBlock(x)) done++;
                }
            } finally { busy = false; }
            if (done > 0) { p.playSound(p, t.endsWith("_AXE") ? Sound.BLOCK_WOOD_BREAK : Sound.BLOCK_STONE_BREAK, 0.8f, 0.8f);
                U.bar(p, t.endsWith("_AXE") ? "&a🪓 Strom pokácen &7(+" + done + " kmenů)" : "&b⛏ Žíla vytěžena &7(+" + done + " rud)"); }
        });
    }

    private static boolean broken(ItemStack it) {
        if (!(it.getItemMeta() instanceof Damageable d) || it.getType().getMaxDurability() <= 0) return false;
        return it.getType().getMaxDurability() - d.getDamage() <= 2;
    }
    /** strom = u kmenů je aspoň pár listů */
    private static boolean natural(List<Block> logs) {
        int leaves = 0;
        for (Block l : logs) for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
            if (Tag.LEAVES.isTagged(l.getRelative(dx, dy, dz).getType()) || l.getRelative(dx, dy, dz).getType() == Material.NETHER_WART_BLOCK
                    || l.getRelative(dx, dy, dz).getType() == Material.WARPED_WART_BLOCK) { if (++leaves >= 4) return true; }
        return false;
    }
    private static List<Block> flood(Block start, java.util.function.Predicate<Block> ok, int max, boolean upOnly) {
        List<Block> out = new ArrayList<>(); Set<Block> seen = new HashSet<>(); Deque<Block> q = new ArrayDeque<>(); q.add(start); seen.add(start);
        while (!q.isEmpty() && out.size() < max) {
            Block c = q.poll(); out.add(c);
            for (int dx = -1; dx <= 1; dx++) for (int dy = upOnly ? 0 : -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                Block n = c.getRelative(dx, dy, dz);
                if (seen.add(n) && ok.test(n)) q.add(n);
            }
        }
        out.sort(Comparator.comparingInt(x -> x.getY()));   // odspoda nahoru
        return out;
    }
}
