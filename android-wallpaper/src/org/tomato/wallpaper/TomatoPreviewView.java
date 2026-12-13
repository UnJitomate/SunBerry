package org.tomato.wallpaper;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.preference.PreferenceManager;
import android.view.MotionEvent;
import android.view.View;

/** Live preview of the wallpaper with the current settings, for the
 *  settings screen. Tap it to replay the fill-up. */
final class TomatoPreviewView extends View
        implements SharedPreferences.OnSharedPreferenceChangeListener {
    private final TomatoRenderer renderer = new TomatoRenderer();
    private Settings settings;
    private double battery = -1;

    TomatoPreviewView(Context c) {
        super(c);
        reload();
        Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        battery = TomatoWallpaperService.batteryFraction(b);
        renderer.startBoot(System.nanoTime());
        setContentDescription(c.getString(R.string.preview_description));
    }

    private void reload() {
        settings = Settings.load(getContext());
        settings.applyTo(renderer);
        renderer.setSaturation(settings.saturationFor(battery));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        PreferenceManager.getDefaultSharedPreferences(getContext())
                .registerOnSharedPreferenceChangeListener(this);
        reload();
    }

    @Override protected void onDetachedFromWindow() {
        PreferenceManager.getDefaultSharedPreferences(getContext())
                .unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        reload();
        if ("boot_speed".equals(key)) renderer.startBoot(System.nanoTime());
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        renderer.setSize(w, h, getResources().getDisplayMetrics().density);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            renderer.startBoot(System.nanoTime());
            invalidate();
            performClick();
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override protected void onDraw(Canvas c) {
        renderer.draw(c, System.nanoTime(), settings.colours(getContext()));
        if (renderer.isBooting()) postInvalidateOnAnimation();
        else postInvalidateDelayed(1000L / Math.max(1, settings.fps));
    }
}
