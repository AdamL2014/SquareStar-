package cz.adrrex.squarestar.cekarna;

import java.util.*;

/** Hra, kterou si hráč postavil od nuly: prázdný svět z políček, vlastní pravidlo pohybu, rychlost, barva a cíl. */
public final class Hra {
    /** jak se postavička hýbe; svět z políček je pro všechny kromě hada společný, takže jde pohyb kdykoliv změnit */
    public static final int HAD = 0, BEH = 1, CHUZE = 2, PLOSINA = 3, LET = 4;
    public static final String[] POHYB = {"Had", "Běží sama", "Chodí všude", "Chodí a skáče", "Letí"}, POPIS = {"Jí a roste", "Mezerník = skok", "WASD", "A, D a mezerník", "Mezerník = nahoru"};
    public static final int HW = 46, HH = 24, SH = 9;
    public static final int NIC = 0, BLOK = 1, OSTEN = 2, MINCE = 3, PRUZINA = 4, JAMA = 5, CIL = 6, PRISERA = 7;
    public static final String[] DIL = {"Guma", "Blok", "Osten", "Mince", "Pružina", "Jáma", "Cíl", "Příšera"}, BARVY = {"Zelená", "Modrá", "Fialová", "Oranžová"};
    public String id, name, author; public UUID who; public int type = BEH, speed = 3, color, goal = 15; public boolean wrap, ok, open;
    /** pole hada 46×24 (1 = zeď) a svět z políček [řádek od země][sloupec] */
    public int[][] had = new int[HH][HW], map = new int[SH][40]; public int plays, best; public String bestName = ""; public final Set<String> likes = new LinkedHashSet<>();
    public int len() { return map[0].length; }
    public void len(int n) { for (int y = 0; y < map.length; y++) map[y] = Arrays.copyOf(map[y], n); }
    public boolean hasGoal() { for (int[] r : map) for (int c : r) if (c == CIL) return true; return false; }
    /** kde had začíná, tam zeď být nesmí */
    public static boolean start(int x, int y) { return y >= 11 && y <= 13 && x >= 3 && x <= 14; }
    private static String out(int[][] m) { StringBuilder b = new StringBuilder(); for (int[] r : m) { if (!b.isEmpty()) b.append('/'); for (int c : r) b.append((char) ('0' + c)); } return b.toString(); }
    private static int[][] in(String s, int h, int w, int max) { String[] r = s.split("/"); int[][] m = new int[h][w]; for (int y = 0; y < Math.min(h, r.length); y++) for (int x = 0; x < Math.min(w, r[y].length()); x++) { int c = r[y].charAt(x) - '0'; m[y][x] = c < 0 || c > max ? 0 : c; } return m; }
    public String text() { return out(map) + "|" + out(had); }
    public void text(String s) { String[] a = s.split("\\|"); map = in(a[0], SH, Math.max(30, Math.min(200, a[0].split("/")[0].length())), 7); if (a.length > 1) had = in(a[1], HH, HW, 1); }
}
