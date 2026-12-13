package org.tomato.wallpaper;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.preference.PreferenceManager;

/** User settings (res/xml/settings.xml), read into one immutable snapshot. */
final class Settings {
    final String palette;
    final String theme;              // system | light | dark (default background)
    final String background;         // see Backgrounds
    final int fps;                   // idle loop frame rate
    final double bootSpeed;          // fill-up speed vs the original
    final long lockReplayNs;         // < 0: never; 0: every time the screen turns on
    final boolean unlockFill;        // home screen: fill up on unlock
    final boolean batteryFade;
    final double batteryThreshold;   // full colour at or above this (0..1)
    final String lineWeight;         // auto | thin | bold

    static final double MIN_SATURATION = 0.15;

    private Settings(SharedPreferences p) {
        palette = p.getString("palette", Palettes.DEFAULT);
        theme = p.getString("theme", "system");
        background = p.getString("background", Backgrounds.DEFAULT);
        fps = parseInt(p.getString("fps", "20"), 20);
        bootSpeed = parseDouble(p.getString("boot_speed", "2"), 2);
        long replay = parseInt(p.getString("lock_replay", "60"), 60);
        lockReplayNs = replay < 0 ? -1 : replay * 1_000_000_000L;
        unlockFill = p.getBoolean("unlock_fill", true);
        batteryFade = p.getBoolean("battery_fade", true);
        batteryThreshold = parseInt(p.getString("battery_threshold", "40"), 40) / 100.0;
        lineWeight = p.getString("line_weight", "auto");
    }

    static Settings load(Context c) {
        return new Settings(PreferenceManager.getDefaultSharedPreferences(c));
    }

    boolean isDark(Context c) {
        if ("light".equals(theme)) return false;
        if ("dark".equals(theme)) return true;
        int night = c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    /** {background, empty_fill, line, seed} for the current settings. */
    int[] colours(Context c) {
        return Backgrounds.get(background, isDark(c));
    }

    /** Colours stay fully saturated at or above the threshold, then fade
     *  linearly towards MIN_SATURATION at 0 %. battery < 0 means unknown. */
    double saturationFor(double battery) {
        if (!batteryFade || battery < 0 || battery >= batteryThreshold) return 1;
        double f = battery / batteryThreshold;
        return MIN_SATURATION + (1 - MIN_SATURATION) * f;
    }

    void applyTo(TomatoRenderer r) {
        r.setPalette(Palettes.get(palette));
        r.setBootSpeed(bootSpeed);
        r.setLineWeight(lineWeight);
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }

    private static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s); } catch (Exception e) { return def; }
    }
}
