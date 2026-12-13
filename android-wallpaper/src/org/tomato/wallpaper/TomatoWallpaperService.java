package org.tomato.wallpaper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.Choreographer;
import android.view.SurfaceHolder;

import android.os.BatteryManager;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public class TomatoWallpaperService extends WallpaperService {

    /** Frame rate of the idle loop. The fill-up animation runs at the display rate. */
    static final int LOOP_FPS = 20;
    private static final long LOOP_FRAME_NS = 1_000_000_000L / LOOP_FPS;
    private static final long VSYNC_SLACK_NS = 6_000_000L;   // wake a bit early, then align to vsync

    /** Colours stay fully saturated above this battery level, then fade
     *  linearly towards MIN_SATURATION at 0 %. */
    static final double FULL_COLOUR_BATTERY = 0.40;
    static final double MIN_SATURATION = 0.15;

    /** On the lock screen, the fill-up replays when the screen comes on after
     *  being off for at least this long. */
    static final long LOCK_REPLAY_AFTER_NS = 60_000_000_000L;

    private static final String TAG = "TomatoWallpaper";

    static double saturationFor(double battery) {
        if (battery >= FULL_COLOUR_BATTERY) return 1;
        double f = Math.max(0, battery) / FULL_COLOUR_BATTERY;
        return MIN_SATURATION + (1 - MIN_SATURATION) * f;
    }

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

    /** Follows the system light/dark setting (re-read every frame). */
    private boolean isDark() {
        int night = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    private class TomatoEngine extends Engine implements Choreographer.FrameCallback {
        private final TomatoRenderer renderer = new TomatoRenderer();
        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean visible, hasSurface, receiverRegistered, batteryRegistered;
        private boolean loggedCanvas;
        private int lastDark = -1;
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
                    if (!showsOnLockScreen()) {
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
            if (now - screenOffAt < LOCK_REPLAY_AFTER_NS || !showsOnLockScreen()) {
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
            if (b >= 0) renderer.setSaturation(saturationFor(b));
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
            renderer.startBoot(System.nanoTime());  // fill up when first shown
            Log.i(TAG, "engine created, preview=" + isPreview()
                    + " lockScreen=" + showsOnLockScreen());
            updateBattery(registerReceiver(battery, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
            batteryRegistered = true;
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
                maybeReplayAfterScreenOff();
                drawFrame(System.nanoTime());
                schedule();
            } else {
                stop();
            }
        }

        @Override
        public void onDestroy() {
            stop();
            if (batteryRegistered) {
                unregisterReceiver(battery);
                batteryRegistered = false;
            }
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

        /** Next frame: every vsync while booting, else LOOP_FPS. The handler
         *  sleeps until just before the frame is due, so the CPU is not woken
         *  on every vsync; the choreographer then lines it up with vsync. */
        private void schedule() {
            stop();
            if (!visible || !hasSurface) return;
            long wait = renderer.isBooting() ? 0
                    : lastFrame + LOOP_FRAME_NS - VSYNC_SLACK_NS - System.nanoTime();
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
                    if (!loggedCanvas) {
                        loggedCanvas = true;
                        Log.i(TAG, "hardware accelerated canvas: " + c.isHardwareAccelerated());
                    }
                    boolean dark = isDark();
                    renderer.draw(c, now, dark);
                    if (lastDark != (dark ? 1 : 0)) {
                        lastDark = dark ? 1 : 0;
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
                boolean dark = isDark();
                Method valueOf = Class.forName("android.graphics.Color").getMethod("valueOf", int.class);
                Object primary = valueOf.invoke(null, renderer.background(dark));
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
            if (lockHardware != null) {
                try {
                    return (Canvas) lockHardware.invoke(holder);
                } catch (Exception e) {
                    lockHardware = null;           // fall back to software
                }
            }
            return holder.lockCanvas();
        }
    }
}
