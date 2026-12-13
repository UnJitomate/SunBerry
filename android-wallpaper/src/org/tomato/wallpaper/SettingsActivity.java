package org.tomato.wallpaper;

import android.os.Bundle;
import android.preference.PreferenceActivity;

/** Opened from the wallpaper picker ("Settings") or the app drawer. */
public class SettingsActivity extends PreferenceActivity {

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        addPreferencesFromResource(R.xml.settings);
    }
}
