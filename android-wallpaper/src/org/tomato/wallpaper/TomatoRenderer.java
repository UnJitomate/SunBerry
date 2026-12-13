package org.tomato.wallpaper;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

/** Draws the tomato from tomato.py: a sped-up boot (Tomato.construct, the
 *  fill-up) that hands over seamlessly to the standby loop (Tomato.standby).
 *  All maths is in manim units, mapped to the screen in setSize(). */
final class TomatoRenderer {

    // --- Themes (tomato.py THEMES) -------------------------------------
    //                                  background  empty_fill  line        seed
    private static final int[] LIGHT = {0xFFF6ECDF, 0xFFEAD8C3, 0xFFF6ECDF, 0xFFFFF4D9};
    private static final int[] DARK  = {0xFF1A1517, 0xFF2B2326, 0xFF1A1517, 0xFF140F11};


    // --- Geometry and wave parameters (Tomato.construct) --------------
    private static final double TAU = Math.PI * 2;
    private static final double R = 2.7, CY = -0.35, DIP = 0.22;
    private static final double YT = CY + R, YB = CY - R, H = YT - YB;
    private static final int N = 6;                 // colour bands
    private static final double A = 0.04 * H, GAP = H / N;
    private static final double K = TAU / 3.0, PHASE_STEP = Math.PI / 3;
    private static final double OMEGA = 2.4, RISE_SPEED = 1.9, EASE_OUT = 0.3;
    private static final double MIDDLE_BIAS = 0.15;
    private static final double CALM_TIME = 1.4, LINES_DELAY = 0.35, LINES_TIME = 0.7;
    private static final double SEEDS_TIME = 0.7, SEED_LAG = 0.15;
    private static final double CALM_AMP = 0.3, CALM_OMEGA = 0.25;
    private static final double TOP_VIS = YT - 0.25 * DIP * R - 0.3;
    private static final double ROOF = YT - DIP * R;

    /** How much faster than the original the fill-up plays (setting). */
    private double bootSpeed = 2.0;

    // --- Standby loop (Tomato.standby) ---------------------------------
    static final double LOOP_TIME = 10.0;
    private static final double SWELL = 0.35, BOB = 0.05, TRAVEL = 1;
    private static final double EXTRA = (TAU * TRAVEL - CALM_OMEGA * LOOP_TIME) / LOOP_TIME;

    // --- Drawing ---------------------------------------------------------
    private static final double LINE_WIDTH = 0.07;  // manim stroke 7
    private static final double REF_DP = 520, MAX_BOOST = 1.6;
    private static final int SAMPLES = 160;
    private static final double X_MIN = -3.15, X_MAX = 3.15;

    // Derived boot constants
    private final double levelFinal, topLead, start, riseTime, bootLen, bootEndPhase;
    private final double[] rest = new double[N];    // resting baseline of each wave

    // Timeline
    private boolean booting;
    private long bootStart, loopStart = -1;
    private double phaseOffset;

    // Pose of the current frame
    private double amp, phase, lines;
    private final double[] base = new double[N];
    private final double[] seedScale = new double[6];

    // Screen paths
    private float scale = 1, ox, oy;                // screen = (ox + s*x, oy - s*y)
    private final Path silhouette = new Path(), mask = new Path(), tmp = new Path();
    private final Path[] lineParts = new Path[Geometry.LINES.length];
    private final PathMeasure[] lineMeasures = new PathMeasure[Geometry.LINES.length];
    private final float[] lineLengths = new float[Geometry.LINES.length];
    private final Path[] seeds = new Path[Geometry.SEEDS.length];
    private final float[][] seedCenters = new float[Geometry.SEEDS.length][2];
    private final Path[] waves = new Path[N];
    private final float[] xs = new float[SAMPLES];

    // Wave colours after desaturation (tomato.py desaturate)
    private int[] palette = Palettes.TOMATO;
    private final int[] waveColors = Palettes.TOMATO.clone();
    private double saturation = 1;

    // Outline weight: "auto" thickens on physically small tomatoes
    private String lineWeight = "auto";
    private float density = 1;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    TomatoRenderer() {
        double topFinal = YT + A + 0.05;
        levelFinal = Math.min(bandEdge(1.0 / N), ROOF - 0.15 - A) + GAP;
        topLead = Math.max(0, topFinal - levelFinal);
        start = YB - A - 0.05 - topLead;
        riseTime = (levelFinal - start) / RISE_SPEED / (1 - EASE_OUT / 2);
        bootLen = riseTime + Math.max(CALM_TIME, LINES_DELAY + LINES_TIME + SEEDS_TIME);
        bootEndPhase = OMEGA * riseTime + calmPhase(bootLen - riseTime);

        rest[0] = levelFinal + topLead;             // top wave stays above the tomato
        for (int i = 1; i < N; i++) rest[i] = bandEdge((double) i / N);
        for (int i = 0; i < N; i++) waves[i] = new Path();
        for (int i = 0; i < lineParts.length; i++) {
            lineParts[i] = new Path();
            lineMeasures[i] = new PathMeasure();
        }
        for (int i = 0; i < seeds.length; i++) seeds[i] = new Path();
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    private static double bandEdge(double u) {
        return TOP_VIS - (TOP_VIS - YB) * (u - MIDDLE_BIAS * Math.sin(TAU * u) / TAU);
    }

    int background(boolean dark) { return (dark ? DARK : LIGHT)[0]; }

    int accent() { return palette[4]; }

    void setPalette(int[] p) {
        if (p == palette) return;
        palette = p;
        recolour();
    }

    void setBootSpeed(double s) {
        if (s <= 0 || s == bootSpeed) return;
        if (booting) {                              // keep the current position
            long now = System.nanoTime();
            double tb = (now - bootStart) * bootSpeed;
            bootStart = now - (long) (tb / s);
        }
        bootSpeed = s;
    }

    void setLineWeight(String w) {
        lineWeight = w == null ? "auto" : w;
        updateStroke();
    }

    /** 1 keeps the colours, 0 turns them into matching greys. */
    void setSaturation(double amount) {
        if (amount == saturation) return;
        saturation = amount;
        recolour();
    }

    private void recolour() {
        double amount = saturation;
        for (int i = 0; i < N; i++) {
            int c = palette[i];
            double r = (c >> 16 & 0xFF) / 255.0, g = (c >> 8 & 0xFF) / 255.0, b = (c & 0xFF) / 255.0;
            double grey = 0.299 * r + 0.587 * g + 0.114 * b;
            waveColors[i] = 0xFF000000
                    | ch(grey + amount * (r - grey)) << 16
                    | ch(grey + amount * (g - grey)) << 8
                    | ch(grey + amount * (b - grey));
        }
    }

    private static int ch(double v) { return (int) Math.round(clamp01(v) * 255); }

    // --- Rate functions (manim) ----------------------------------------
    private static double clamp01(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

    private static double easeOutCubic(double t) { double u = 1 - t; return 1 - u * u * u; }

    private static double easeInOutCubic(double t) {
        if (t < 0.5) return 4 * t * t * t;
        double u = -2 * t + 2;
        return 1 - u * u * u / 2;
    }

    private static double easeOutBack(double t) {
        double c1 = 1.70158, c3 = c1 + 1, u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    /** Tomato.rise_rate: constant speed, then eases to a stop. */
    private static double riseRate(double t) {
        double k = 1 / (1 - EASE_OUT / 2);
        if (t <= 1 - EASE_OUT) return k * t;
        double tau = t - (1 - EASE_OUT);
        return k * (1 - EASE_OUT) + k * (tau - tau * tau / (2 * EASE_OUT));
    }

    /** Wave phase gained s seconds into the calm-down, while omega eases
     *  (ease_out_cubic) from OMEGA to CALM_OMEGA over CALM_TIME. */
    private static double calmPhase(double s) {
        double x = clamp01(s / CALM_TIME);
        double integral = x - (1 - Math.pow(1 - x, 4)) / 4;    // of ease_out_cubic
        double p = OMEGA * x * CALM_TIME + (CALM_OMEGA - OMEGA) * CALM_TIME * integral;
        return p + CALM_OMEGA * Math.max(0, s - CALM_TIME);
    }

    // --- Timeline ----------------------------------------------------------
    /** Start the (sped-up) fill-up animation now. */
    void startBoot(long nowNanos) {
        booting = true;
        bootStart = nowNanos;
    }

    boolean isBooting() { return booting; }

    private void bootPose(double tb) {
        if (tb < riseTime) {                        // 1) quick rise
            double level = start + (levelFinal - start) * riseRate(tb / riseTime);
            amp = 1;
            phase = OMEGA * tb;
            for (int i = 0; i < N; i++) base[i] = level - i * GAP;
            base[0] += topLead;
            lines = 0;
            for (int j = 0; j < seedScale.length; j++) seedScale[j] = 0;
            return;
        }
        double s = tb - riseTime;                   // 2) calm down + settle
        double x = clamp01(s / CALM_TIME);
        amp = 1 + (CALM_AMP - 1) * easeOutCubic(x);
        phase = OMEGA * riseTime + calmPhase(s);
        base[0] = rest[0];
        double back = easeOutBack(x);
        for (int i = 1; i < N; i++) {
            double from = levelFinal - i * GAP;
            base[i] = from + (rest[i] - from) * back;
        }
        lines = easeInOutCubic(clamp01((s - LINES_DELAY) / LINES_TIME));
        // 3) seeds pop in: LaggedStart(lag_ratio=0.15) of GrowFromCenter
        double ss = s - LINES_DELAY - LINES_TIME;
        double d = SEEDS_TIME / (1 + (seedScale.length - 1) * SEED_LAG);
        for (int j = 0; j < seedScale.length; j++)
            seedScale[j] = easeOutBack(clamp01((ss - j * SEED_LAG * d) / d));
    }

    private void standbyPose(double t) {
        double u = TAU * t / LOOP_TIME;
        double swell = (1 - Math.cos(u)) / 2;
        phase = phaseOffset + CALM_OMEGA * t + EXTRA * (t - LOOP_TIME / TAU * Math.sin(u));
        amp = CALM_AMP + SWELL * swell;
        base[0] = rest[0];
        for (int i = 1; i < N; i++)
            base[i] = rest[i] + BOB * swell * Math.sin(2 * u + i * Math.PI / 3);
        lines = 1;
        for (int j = 0; j < seedScale.length; j++) seedScale[j] = 1;
    }

    private void pose(long now) {
        if (booting) {
            double tb = (now - bootStart) / 1e9 * bootSpeed;
            if (tb < bootLen) {
                bootPose(Math.max(0, tb));
                return;
            }
            // hand over to the loop exactly where the boot stopped
            booting = false;
            loopStart = bootStart + (long) (bootLen / bootSpeed * 1e9);
            phaseOffset = bootEndPhase;
        }
        if (loopStart < 0) loopStart = now;
        double t = ((now - loopStart) / 1e9) % LOOP_TIME;
        standbyPose(Math.max(0, t));
    }

    // --- Layout --------------------------------------------------------------
    /** Fit the tomato to the surface and rebuild the static paths. */
    void setSize(int w, int h, float density) {
        double tomatoW = 2 * 1.1 * R;
        scale = (float) Math.min(w * 0.72 / tomatoW, h * 0.62 / H);
        ox = w / 2f;
        oy = h / 2f + (float) (CY * scale);         // tomato centre at screen centre

        build(silhouette, Geometry.SILHOUETTE[0]);
        for (int i = 0; i < lineParts.length; i++) {
            build(lineParts[i], Geometry.LINES[i]);
            lineMeasures[i].setPath(lineParts[i], false);
            lineLengths[i] = lineMeasures[i].getLength();
        }
        RectF b = new RectF();
        for (int i = 0; i < seeds.length; i++) {
            build(seeds[i], Geometry.SEEDS[i]);
            seeds[i].computeBounds(b, true);
            seedCenters[i][0] = b.centerX();
            seedCenters[i][1] = b.centerY();
        }
        mask.reset();
        mask.addRect(-10, -10, w + 10, h + 10, Path.Direction.CW);
        mask.addPath(silhouette);
        mask.setFillType(Path.FillType.EVEN_ODD);

        this.density = density;
        updateStroke();
        for (int k = 0; k < SAMPLES; k++)
            xs[k] = (float) (X_MIN + (X_MAX - X_MIN) * k / (SAMPLES - 1));
    }

    /** Outline width. "auto": thicker when the tomato is physically small
     *  (phones), 1x at REF_DP wide up to MAX_BOOST; "thin": original weight;
     *  "bold": MAX_BOOST everywhere. */
    private void updateStroke() {
        double boost;
        if ("thin".equals(lineWeight)) boost = 1;
        else if ("bold".equals(lineWeight)) boost = MAX_BOOST;
        else {
            double tomatoDp = 2 * 1.1 * R * scale / density;
            boost = Math.max(1.0, Math.min(MAX_BOOST, Math.sqrt(REF_DP / tomatoDp)));
        }
        stroke.setStrokeWidth((float) (LINE_WIDTH * scale * boost));
    }

    private float sx(double x) { return (float) (ox + scale * x); }
    private float sy(double y) { return (float) (oy - scale * y); }

    private void build(Path p, float[] s) {
        p.reset();
        p.moveTo(sx(s[0]), sy(s[1]));
        for (int i = 2; i + 5 < s.length; i += 6)
            p.cubicTo(sx(s[i]), sy(s[i + 1]), sx(s[i + 2]), sy(s[i + 3]),
                      sx(s[i + 4]), sy(s[i + 5]));
        p.close();
    }

    // --- Drawing ---------------------------------------------------------------
    void draw(Canvas c, long now, boolean dark) {
        pose(now);
        int[] th = dark ? DARK : LIGHT;
        double a = A * amp;

        c.drawColor(th[0]);
        fill.setColor(th[1]);
        c.drawPath(silhouette, fill);               // empty interior

        float bottom = sy(YB - 0.5);
        for (int i = 0; i < N; i++) {               // lower waves on top
            double ph0 = i * PHASE_STEP;
            Path p = waves[i];
            p.rewind();
            for (int k = 0; k < SAMPLES; k++) {
                double y = base[i] + a * Math.sin(K * xs[k] - phase + ph0);
                if (k == 0) p.moveTo(sx(xs[k]), sy(y));
                else p.lineTo(sx(xs[k]), sy(y));
            }
            p.lineTo(sx(X_MAX), bottom);
            p.lineTo(sx(X_MIN), bottom);
            p.close();
            fill.setColor(waveColors[i]);
            c.drawPath(p, fill);
        }

        fill.setColor(th[0]);
        c.drawPath(mask, fill);                     // only show waves inside

        stroke.setColor(th[2]);
        stroke.setAlpha(230);                       // opacity 0.9
        if (lines >= 1) {
            for (Path p : lineParts) c.drawPath(p, stroke);
        } else if (lines > 0) {
            // Create(rind) over the whole time; Create(chambers) draws the
            // two chambers one after the other (lag_ratio 1).
            drawPartial(c, 0, lines);
            int nCh = lineParts.length - 1;
            for (int k = 0; k < nCh; k++)
                drawPartial(c, 1 + k, clamp01(lines * nCh - k));
        }

        fill.setColor(th[3]);
        for (int j = 0; j < seeds.length; j++) {
            double k = seedScale[j];
            if (k <= 0) continue;
            if (k == 1) {
                c.drawPath(seeds[j], fill);
            } else {
                int save = c.save();
                c.scale((float) k, (float) k, seedCenters[j][0], seedCenters[j][1]);
                c.drawPath(seeds[j], fill);
                c.restoreToCount(save);
            }
        }
    }

    private void drawPartial(Canvas c, int i, double f) {
        if (f <= 0) return;
        if (f >= 1) { c.drawPath(lineParts[i], stroke); return; }
        tmp.rewind();
        lineMeasures[i].getSegment(0, (float) (f * lineLengths[i]), tmp, true);
        c.drawPath(tmp, stroke);
    }
}
