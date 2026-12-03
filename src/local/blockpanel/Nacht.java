package local.blockpanel;
/** Zeiten in Minuten seit Mitternacht. */
final class Nacht {
    static boolean dunkel(int jetzt, int von, int bis) {
        if (von == bis) return false;
        return von < bis ? jetzt >= von && jetzt < bis : jetzt >= von || jetzt < bis;
    }
    static String text(int m) { return String.format(java.util.Locale.GERMANY, "%02d:%02d", m / 60, m % 60); }
    /** Versatz gegen Einbrennen, wechselt alle 3 Minuten. */
    static int[] versatz(long ms) {
        int[][] v = {{0, 0}, {6, 0}, {6, 6}, {0, 6}, {-6, 6}, {-6, 0}, {-6, -6}, {0, -6}, {6, -6}};
        return v[(int) (ms / 180000 % v.length)];
    }
}
