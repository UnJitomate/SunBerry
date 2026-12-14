package org.tomato.wallpaper;

/** Background choices. Each gives {background, empty_fill, line, seed} like
 *  tomato.py's THEMES: the lines match the background (they read as cuts),
 *  the seeds are a shade lighter on light backgrounds and darker on dark
 *  ones. Ids match res/values/arrays.xml. */
final class Backgrounds {
    static final String DEFAULT = "theme";

    // tomato.py THEMES
    static final int[] LIGHT = {0xFFF6ECDF, 0xFFEAD8C3, 0xFFF6ECDF, 0xFFFFF4D9};
    static final int[] DARK  = {0xFF1A1517, 0xFF2B2326, 0xFF1A1517, 0xFF140F11};
    static final int[] OLED  = {0xFF000000, 0xFF161616, 0xFF000000, 0xFF000000};

    private static final int[] MIDNIGHT = derive(0xFF111A2E);
    private static final int[] FOREST   = derive(0xFF12211A);
    private static final int[] PLUM     = derive(0xFF24141F);
    private static final int[] SKY      = derive(0xFFDCE8F2);
    private static final int[] BLUSH    = derive(0xFFF6E2E0);

    /** @param dark the theme setting's answer, used by the default background */
    static int[] get(String id, boolean dark) {
        if ("oled".equals(id)) return OLED;
        if ("midnight".equals(id)) return MIDNIGHT;
        if ("forest".equals(id)) return FOREST;
        if ("plum".equals(id)) return PLUM;
        if ("sky".equals(id)) return SKY;
        if ("blush".equals(id)) return BLUSH;
        return dark ? DARK : LIGHT;
    }

    static boolean isLight(int c) {
        double r = (c >> 16 & 0xFF) / 255.0, g = (c >> 8 & 0xFF) / 255.0, b = (c & 0xFF) / 255.0;
        return 0.299 * r + 0.587 * g + 0.114 * b > 0.5;
    }

    private static int[] derive(int bg) {
        if (isLight(bg))
            return new int[] {bg, mix(bg, 0xFF000000, 0.06), bg, mix(bg, 0xFFFFFFFF, 0.55)};
        return new int[] {bg, mix(bg, 0xFFFFFFFF, 0.07), bg, mix(bg, 0xFF000000, 0.25)};
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round((a >> 16 & 0xFF) * (1 - t) + (b >> 16 & 0xFF) * t);
        int g = (int) Math.round((a >> 8 & 0xFF) * (1 - t) + (b >> 8 & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private Backgrounds() {}
}
