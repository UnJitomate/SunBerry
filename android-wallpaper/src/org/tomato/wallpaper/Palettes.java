package org.tomato.wallpaper;

/** Colour bands, top (shoulder) to bottom. Ids match res/values/arrays.xml. */
final class Palettes {
    static final String DEFAULT = "tomato";

    static int[] get(String id) {
        if ("ripe".equals(id)) return RIPE;
        if ("zebra".equals(id)) return ZEBRA;
        if ("golden".equals(id)) return GOLDEN;
        if ("cherokee".equals(id)) return CHEROKEE;
        if ("ace".equals(id)) return ACE;
        if ("apple".equals(id)) return APPLE;
        return TOMATO;
    }

    /** Every colour a tomato can be (tomato.py). */
    static final int[] TOMATO = {
            0xFF1A5C1C, 0xFFBDBF10, 0xFFF9CC1D, 0xFFE63915, 0xFFC3182A, 0xFF5E2234};
    /** A ripe red tomato, green at the shoulder. */
    static final int[] RIPE = {
            0xFF2E6B1F, 0xFFF0643C, 0xFFE2462B, 0xFFCC3222, 0xFFAD2220, 0xFF74161E};
    /** Green Zebra: striped greens. */
    static final int[] ZEBRA = {
            0xFF1F4D1A, 0xFFB5CF55, 0xFF5E8C2E, 0xFFDDE48A, 0xFF739E35, 0xFF3B5E22};
    /** Golden heirlooms: yellow to deep orange. */
    static final int[] GOLDEN = {
            0xFF3E6B1E, 0xFFF8DA5B, 0xFFF5BC3C, 0xFFEF9C2C, 0xFFE27B24, 0xFFB5561C};
    /** Cherokee Purple: dusky rose to aubergine. */
    static final int[] CHEROKEE = {
            0xFF2F4F2A, 0xFFB65A5E, 0xFF93404F, 0xFF722F45, 0xFF552438, 0xFF3A1A28};

    /** Asexual pride flag: black, grey, white, purple. Black and purple
     *  take two bands each (the top and bottom bands are the smallest).
     *  The black is lifted to charcoal so the dark theme's outlines, seeds
     *  and background stay visible against it. */
    static final int[] ACE = {
            0xFF3C3C3C, 0xFF3C3C3C, 0xFFA3A3A3, 0xFFFFFFFF, 0xFF800080, 0xFF800080};
    /** The 1977-1998 rainbow Apple logo, green to blue. */
    static final int[] APPLE = {
            0xFF61BB46, 0xFFFDB827, 0xFFF5821F, 0xFFE03A3E, 0xFF963D97, 0xFF009DDC};

    private Palettes() {}
}
