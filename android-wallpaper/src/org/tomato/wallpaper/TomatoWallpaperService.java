package org.tomato.wallpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.Choreographer;
import android.view.SurfaceHolder;

import android.os.BatteryManager;
import android.preference.PreferenceManager;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public class TomatoWallpaperService extends WallpaperService {

    // The idle loop runs at the "fps" setting; the fill-up at the display rate.
    private static final long VSYNC_SLACK_NS = 6_000_000L;   // wake a bit early, then align to vsync

    private static final String TAG = "TomatoWallpaper";

    /** Battery fraction 0..1 from an ACTION_BATTERY_CHANGED intent, or -1. */
    static double batteryFraction(Intent i) {
        if (i == null) return -1;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        return level < 0 || scale <= 0 ? -1 : (double) level / scale;
    }

    @Override
    public Engine onCreateEngine() {
        return new TomatoEngine();
    }

    private class TomatoEngine extends Engine implements Choreographer.FrameCallback,
            SharedPreferences.OnSharedPreferenceChangeListener {
        private final TomatoRenderer renderer = new TomatoRenderer();
        private Settings settings = Settings.load(TomatoWallpaperService.this);
        private double batteryLevel = -1;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean visible, hasSurface, receiverRegistered, batteryRegistered;
        private int lastBackground;                // last background sent to the system
        private long lastFrame;
        private Method lockHardware;               // SurfaceHolder.lockHardwareCanvas, API 26+

        private final Runnable wake = new Runnable() {
            @Override public void run() {
                if (visible && hasSurface)
                    Choreographer.getInstance().postFrameCallback(TomatoEngine.this);
            }
        };

        private long screenOffAt = -1;             // nanoTime of the last screen-off

        private final BroadcastReceiver screen = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String a = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                    screenOffAt = System.nanoTime();
                } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                    if (maybeReplayAfterScreenOff()) schedule();
                } else if (Intent.ACTION_USER_PRESENT.equals(a)) {
                    // Unlocked. If this wallpaper is on the lock screen too,
                    // it already played when the screen came on.
                    if (settings.unlockFill && !showsOnLockScreen()) {
                        renderer.startBoot(System.nanoTime());
                        schedule();
                    }
                }
            }
        };

        /** Lock screen: start the fill-up if the screen was off long enough.
         *  Called both when the wallpaper becomes visible and on SCREEN_ON
         *  (whichever comes first), so the first frame is already empty. */
        private boolean maybeReplayAfterScreenOff() {
            if (screenOffAt < 0) return false;
            long now = System.nanoTime();
            long after = settings.lockReplayNs;
            if (after < 0 || now - screenOffAt < after || !showsOnLockScreen()) {
                if (isInteractive()) screenOffAt = -1;
                return false;
            }
            screenOffAt = -1;
            renderer.startBoot(now);
            return true;
        }

        private boolean isInteractive() {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm == null || pm.isInteractive();
        }

        /** Whether this engine draws the lock screen: Engine.getWallpaperFlags()
         *  on Android 14+ (FLAG_LOCK = 2); before that the home wallpaper is
         *  also the lock screen unless a separate lock wallpaper is set. */
        private boolean showsOnLockScreen() {
            try {
                Method m = Engine.class.getMethod("getWallpaperFlags");
                int flags = (Integer) m.invoke(this);
                if (flags > 0) return (flags & 2) != 0;
            } catch (Exception ignored) {
            }
            try {
                android.app.WallpaperManager wm = android.app.WallpaperManager.getInstance(
                        TomatoWallpaperService.this);
                // getWallpaperId(FLAG_LOCK = 2), API 24
                Method id = android.app.WallpaperManager.class.getMethod("getWallpaperId", int.class);
                return (Integer) id.invoke(wm, 2) < 0;
            } catch (Exception e) {
                return true;
            }
        }

        private final BroadcastReceiver battery = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                updateBattery(intent);
            }
        };

        private void updateBattery(Intent intent) {
            double b = batteryFraction(intent);
            if (b >= 0) batteryLevel = b;
            renderer.setSaturation(settings.saturationFor(batteryLevel));
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            settings = Settings.load(TomatoWallpaperService.this);
            settings.applyTo(renderer);
            renderer.setSaturation(settings.saturationFor(batteryLevel));
            lastBackground = 0;                    // re-send colours (background may differ)
            if (visible) schedule();
        }

        /** {background, empty_fill, line, seed} from the background and
         *  theme settings (theme "system" follows the device). */
        private int[] colours() {
            return settings.colours(TomatoWallpaperService.this);
        }

        TomatoEngine() {
            try {
                lockHardware = SurfaceHolder.class.getMethod("lockHardwareCanvas");
            } catch (NoSuchMethodException e) {
                lockHardware = null;
            }
        }

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            settings.applyTo(renderer);
            PreferenceManager.getDefaultSharedPreferences(TomatoWallpaperService.this)
                    .registerOnSharedPreferenceChangeListener(this);
            renderer.startBoot(System.nanoTime());  // fill up when first shown
            if (!isPreview()) {
                IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
                f.addAction(Intent.ACTION_SCREEN_ON);
                f.addAction(Intent.ACTION_SCREEN_OFF);
                registerReceiver(screen, f);
                receiverRegistered = true;
            }
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            hasSurface = true;
            renderer.setSize(w, h, getResources().getDisplayMetrics().density);
            drawFrame(System.nanoTime());
            schedule();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            hasSurface = false;
            stop();
        }

        @Override
        public void onVisibilityChanged(boolean v) {
            visible = v;
            if (v) {
                if (!batteryRegistered) {
                    // sticky: returns the current level straight away
                    updateBattery(registerReceiver(battery,
                            new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
                    batteryRegistered = true;
                }
                maybeReplayAfterScreenOff();
                drawFrame(System.nanoTime());
                schedule();
            } else {
                stop();
                unregisterBattery();
            }
        }

        private void unregisterBattery() {
            if (batteryRegistered) {
                unregisterReceiver(battery);
                batteryRegistered = false;
            }
        }

        @Override
        public void onDestroy() {
            stop();
            PreferenceManager.getDefaultSharedPreferences(TomatoWallpaperService.this)
                    .unregisterOnSharedPreferenceChangeListener(this);
            unregisterBattery();
            if (receiverRegistered) {
                unregisterReceiver(screen);
                receiverRegistered = false;
            }
            super.onDestroy();
        }

        private void stop() {
            handler.removeCallbacks(wake);
            Choreographer.getInstance().removeFrameCallback(this);
        }

        /** Next frame: every vsync while booting, else at the fps setting. The handler
         *  sleeps until just before the frame is due, so the CPU is not woken
         *  on every vsync; the choreographer then lines it up with vsync. */
        private void schedule() {
            stop();
            if (!visible || !hasSurface) return;
            long wait = renderer.isBooting() ? 0
                    : lastFrame + 1_000_000_000L / Math.max(1, settings.fps)
                      - VSYNC_SLACK_NS - System.nanoTime();
            if (wait <= 0) Choreographer.getInstance().postFrameCallback(this);
            else handler.postDelayed(wake, wait / 1_000_000L);
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            drawFrame(frameTimeNanos);
            schedule();
        }

        private void drawFrame(long now) {
            if (!hasSurface) return;
            lastFrame = now;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = lock(holder);
                if (c != null) {
                    int[] th = colours();
                    renderer.draw(c, now, th);
                    if (lastBackground != th[0]) {
                        lastBackground = th[0];
                        notifyColors();
                    }
                }
            } finally {
                if (c != null) {
                    try {
                        holder.unlockCanvasAndPost(c);
                    } catch (IllegalStateException ignored) {
                    }
                }
            }
        }

        /** Tell the launcher/lock screen whether to use dark or light text
         *  (Engine.notifyColorsChanged, API 27+). */
        private void notifyColors() {
            try {
                Engine.class.getMethod("notifyColorsChanged").invoke(this);
            } catch (Exception ignored) {
            }
        }

        /** Overrides Engine.onComputeColors() on API 27+ (see stubs/). Built
         *  by reflection because this compiles against android-23. */
        public android.app.WallpaperColors onComputeColors() {
            try {
                int bg = colours()[0];
                boolean dark = !Backgrounds.isLight(bg);
                Method valueOf = Class.forName("android.graphics.Color").getMethod("valueOf", int.class);
                Object primary = valueOf.invoke(null, bg);
                Object secondary = valueOf.invoke(null, renderer.accent());
                Class<?> colorCls = Class.forName("android.graphics.Color");
                Class<?> wc = Class.forName("android.app.WallpaperColors");
                // HINT_SUPPORTS_DARK_TEXT = 1, HINT_SUPPORTS_DARK_THEME = 2
                int hints = dark ? 2 : 1;
                try {
                    Constructor<?> k = wc.getConstructor(colorCls, colorCls, colorCls, int.class);
                    return (android.app.WallpaperColors) k.newInstance(primary, secondary, null, hints);
                } catch (NoSuchMethodException e) {
                    Constructor<?> k = wc.getConstructor(colorCls, colorCls, colorCls);
                    return (android.app.WallpaperColors) k.newInstance(primary, secondary, null);
                }
            } catch (Exception e) {
                Log.w(TAG, "onComputeColors failed", e);
                return null;
            }
        }

        private Canvas lock(SurfaceHolder holder) {
            if (lockHardware == null) return holder.lockCanvas();
            try {
                return (Canvas) lockHardware.invoke(holder);
            } catch (java.lang.reflect.InvocationTargetException e) {
                // The surface could not be locked right now (e.g. being torn
                // down): skip this frame. Don't fall back to a software lock:
                // once locked from the CPU, a surface can't go back to the GPU.
                return null;
            } catch (Exception e) {
                lockHardware = null;               // method unusable: software from now on
                return holder.lockCanvas();
            }
        }
    }
}
