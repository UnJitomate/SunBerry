from manim import *
import numpy as np


# Themes. Lines and seeds match the background, so the cross-section reads
# like it's cut out of the stripes.
THEMES = {
    "light": dict(
        background="#f6ecdf",   # warm cream
        empty_fill="#ead8c3",   # tomato interior before it fills up
        line="#f6ecdf",         # cross-section lines
        seed="#fff4d9",         # seeds
    ),
    "dark": dict(
        background="#1a1517",   # warm near-black
        empty_fill="#2b2326",
        line="#1a1517",
        seed="#140f11",
    ),
}


def tomato_outline(center, R, squash=1.1, dip=0.22, n=240):
    """A slightly wide circle with a soft dip at the top where the stem sits."""
    pts = []
    for th in np.linspace(0, TAU, n, endpoint=False):
        x = squash * R * np.cos(th)
        y = R * np.sin(th)
        # dip at the top (th = pi/2), smooth Gaussian bump
        d = (np.angle(np.exp(1j * (th - PI / 2))))
        y -= dip * R * np.exp(-(d / 0.38) ** 2)
        pts.append(center + np.array([x, y, 0]))
    shape = VMobject()
    shape.set_points_smoothly(pts + [pts[0]])
    return shape


def wedge(center, R, side, follow=0.5, inset=0.66, heart_scale=0.11,
          heart_lift=0.12, gap=0.12, squash=1.1, dip=0.22, fullness=2.3,
          lumpiness=0.55, corner=0.3, n=80):
    """One seed chamber: a half-heart blended toward the matching half of a
    smaller copy of the tomato outline.
    follow = 0 gives the plain (lumpy) half-heart, 1 gives a wedge whose
    outer edge runs parallel to the skin.
    side = -1 for the left chamber, +1 for the right one."""
    r = inset * R
    pts = []
    for t in np.linspace(0, PI, n):          # top (t=0) to bottom (t=PI)
        # lumpy half-heart
        hx = 16 * np.sin(t) ** fullness
        hy = 13 * np.cos(t) - 5 * np.cos(2 * t) - 2 * np.cos(3 * t) - np.cos(4 * t)
        ex, ey = 16 * np.sin(t), -2.5 + 14.5 * np.cos(t)
        u = np.clip((t - PI / 2) / (PI / 2), 0, 1)
        lam = lumpiness * u * u * (3 - 2 * u)
        hx = ((1 - lam) * hx + lam * ex) * heart_scale
        hy = ((1 - lam) * hy + lam * ey) * heart_scale + heart_lift
        # matching point on the inset tomato outline
        th = PI / 2 - t
        ox = squash * r * np.cos(th)
        oy = r * np.sin(th) - dip * r * np.exp(-((th - PI / 2) / 0.38) ** 2)
        x = (1 - follow) * hx + follow * ox
        y = (1 - follow) * hy + follow * oy
        pts.append(center + np.array([side * (x + gap), y, 0]))
    shape = Polygon(*pts)
    shape.round_corners(radius=corner)
    return shape


def seed(length=0.42, width=0.24, n=40):
    """Teardrop pointing along +x."""
    pts = []
    for t in np.linspace(0, TAU, n, endpoint=False):
        x = np.cos(t)
        y = np.sin(t) * np.sin(t / 2) ** 1.3
        pts.append(np.array([x * length / 2, y * width / 1.3, 0]))
    shape = VMobject()
    shape.set_points_smoothly(pts + [pts[0]])
    return shape


def desaturate(hex_color, amount):
    """amount = 1 keeps the colour, 0 turns it into a matching grey."""
    c = np.array(ManimColor(hex_color).to_rgb())
    grey = np.dot(c, [0.299, 0.587, 0.114])
    return ManimColor.from_rgb(np.clip(grey + amount * (c - grey), 0, 1))


_BOOT_END_PHASE = {}


def boot_end_phase(theme):
    """Wave position on the boot animation's last frame, measured by playing
    the boot scene silently (no output files)."""
    if theme not in _BOOT_END_PHASE:
        scene_cls = type("_BootProbe", (Tomato,), {"THEME": theme})
        with tempconfig({"dry_run": True, "write_to_movie": False,
                         "save_last_frame": False}):
            probe = scene_cls()
            probe.render()
        _BOOT_END_PHASE[theme] = probe.end_phase
    return _BOOT_END_PHASE[theme]


class Tomato(Scene):
    THEME = "light"
    MODE = "boot"                       # "boot" fills it, "shutdown" drains it,
                                        # "standby" is a seamless loop
    FX = False                          # shutdown desaturation (experiment)
    SAT_MIN = 0.4                       # FX: how grey it gets on shutdown (1 = none)
    DESAT_START = 0.35                  # FX: when it starts, as a fraction of the drain

    def construct(self):
        theme = THEMES[self.THEME]
        BACKGROUND = theme["background"]
        EMPTY_FILL = theme["empty_fill"]
        LINE = theme["line"]
        SEED = theme["seed"]
        self.camera.background_color = BACKGROUND
        fx = config.frame_x_radius

        # --- Tomato geometry --------------------------------------------
        R = 2.7
        CENTER = np.array([0, -0.35, 0])
        DIP = 0.22
        silhouette = tomato_outline(CENTER, R, dip=DIP)
        yt = CENTER[1] + R              # top of the tomato
        yb = CENTER[1] - R              # bottom of the tomato
        H = yt - yb

        # --- Wave parameters --------------------------------------------
        # Colours from the top wave (index 0) to the bottom wave.
        COLORS = [
            "#1a5c1c",  # Black Forest, slightly brightened (orig. #104910)
            "#bdbf10",  # Golden Glow
            "#f9cc1d",  # Bright Amber
            "#e63915",  # Burnt Tangerine
            "#c3182a",  # Flag Red
            "#5e2234",  # Wine Plum
        ]
        N = len(COLORS)
        A = 0.04 * H                    # wave amplitude (relative to the tomato)
        GAP = H / N
        WAVELENGTH = 3.0
        K = TAU / WAVELENGTH
        OMEGA = 2.4                     # sideways speed while rising (rad/s)
        PHASE_STEP = PI / 3
        RISE_SPEED = 1.9                # scene units per second
        TOP_FINAL = yt + A + 0.05
        N_SAMPLES = 260

        # Final layout of the colour bands. MIDDLE_BIAS > 0 makes the middle
        # bands a bit taller and the top/bottom ones a bit shorter (0 = even).
        MIDDLE_BIAS = 0.15
        CALM_TIME = 1.4                 # waves settle down once it is full
        LINES_DELAY = 0.35              # lines start drawing this long into the calm-down
        LINES_TIME = 0.7                # how long the lines take to draw
        SEEDS_TIME = 0.7                # how long the seeds take to pop in
        HOLD_TIME = 1.2                 # finished tomato stays on screen
        CALM_AMP = 0.3                  # final amplitude, as a fraction of A
        CALM_OMEGA = 0.25               # final sideways speed
        # ----------------------------------------------------------------

        # Final layout of the bands: top edge of the bands (lower it to give
        # the green more room) and where each band boundary ends up.
        top_vis = yt - 0.25 * DIP * R - 0.3

        def band_edge(u):               # 0 at the top of the tomato, 1 at the bottom
            return top_vis - (top_vis - yb) * (u - MIDDLE_BIAS * np.sin(TAU * u) / TAU)

        # The rise stops exactly when the 2nd wave reaches its final band
        # (and never lets its crest touch the tomato's roof, the bottom of
        # the dip). The other waves then only nudge a little further up into
        # place, so nothing ever moves back down.
        ROOF = yt - DIP * R             # lowest point of the tomato's top edge
        ROOF_MARGIN = 0.15
        LEVEL_FINAL = min(band_edge(1 / N), ROOF - ROOF_MARGIN - A) + GAP
        # The top wave gets a head start so its trough is above the tomato.
        TOP_LEAD = max(0.0, TOP_FINAL - LEVEL_FINAL)
        START = yb - A - 0.05 - TOP_LEAD
        EASE_OUT = 0.3                  # last part of the rise that slows down
        RISE_TIME = (LEVEL_FINAL - START) / RISE_SPEED / (1 - EASE_OUT / 2)

        def rise_rate(t):
            """Constant speed, then eases smoothly to a stop (no sudden halt)."""
            k = 1 / (1 - EASE_OUT / 2)
            if t <= 1 - EASE_OUT:
                return k * t
            tau = t - (1 - EASE_OUT)
            return k * (1 - EASE_OUT) + k * (tau - tau * tau / (2 * EASE_OUT))

        level = ValueTracker(START)
        amp = ValueTracker(1.0)          # amplitude multiplier
        omega = ValueTracker(OMEGA)
        phase = ValueTracker(0)
        phase.add_updater(lambda m, dt: m.increment_value(omega.get_value() * dt))
        shift = [ValueTracker(0) for _ in range(N)]
        shift[0].set_value(TOP_LEAD)

        xs = np.linspace(-fx - 0.2, fx + 0.2, N_SAMPLES)

        def baseline(i):
            return level.get_value() - i * GAP + shift[i].get_value()

        # FX: colour saturation (only changes on the FX shutdown)
        sat = ValueTracker(1.0)

        def wave_area(i, color):
            ph0 = i * PHASE_STEP

            def build():
                a = A * amp.get_value()
                ys = baseline(i) + a * np.sin(K * xs - phase.get_value() + ph0)
                top = [np.array([x, y, 0]) for x, y in zip(xs, ys)]
                bottom = [np.array([xs[-1], yb - 2, 0]),
                          np.array([xs[0], yb - 2, 0])]
                shape = VMobject()
                shape.set_points_as_corners(top + bottom + [top[0]])
                shape.set_fill(desaturate(color, sat.get_value()), opacity=1)
                shape.set_stroke(width=0)
                return shape
            return build

        # Empty tomato "jar" so the shape is visible before it fills
        interior = silhouette.copy().set_fill(EMPTY_FILL, 1).set_stroke(width=0)
        interior.set_z_index(-1)

        waves = []
        for i, c in enumerate(COLORS):
            w = always_redraw(wave_area(i, c))
            w.set_z_index(i)            # lower waves on higher layers
            waves.append(w)

        # Mask: a big background-coloured sheet with a tomato-shaped hole,
        # drawn over the waves so they only show inside the tomato.
        sheet = Rectangle(width=80, height=60)
        mask = Difference(sheet, silhouette)
        mask.set_fill(BACKGROUND, 1).set_stroke(width=0)
        mask.set_z_index(50)

        # Cross-section: an inner rind line, two wedges that follow the
        # outline (the seed chambers) and the seeds
        rind = silhouette.copy().scale(0.88, about_point=CENTER)
        rind.set_fill(opacity=0).set_stroke(LINE, width=7, opacity=0.9)
        WEDGE_FOLLOW = 0.5              # 0 = heart wedges, 1 = follow the outline
        WEDGE_GAP = 0.12                # half the gap between the two wedges
        WEDGE_SPLAY = 3 * DEGREES       # wedges tilt apart, opening the top
        splay_pivot = CENTER + 2 * DOWN
        chambers = VGroup()
        for side in (-1, 1):
            w = wedge(CENTER, R, side, follow=WEDGE_FOLLOW, gap=WEDGE_GAP, dip=DIP)
            w.rotate(-side * WEDGE_SPLAY, about_point=splay_pivot)
            chambers.add(w)
        chambers.set_fill(opacity=0).set_stroke(LINE, width=7, opacity=0.9)
        seeds = VGroup()
        SEED_RADIUS = 1.05              # distance of the seed arcs from the centre
        seed_pivot = CENTER + 0.05 * DOWN
        for side in (-1, 1):
            for ang in (-28, 0, 28):
                phi = (PI if side < 0 else 0) + ang * DEGREES * -side
                d = np.array([np.cos(phi), np.sin(phi), 0])
                s_ = seed(length=0.48, width=0.27).set_fill(SEED, 1).set_stroke(width=0)
                s_.rotate(phi + PI)        # tip points toward the centre
                s_.move_to(seed_pivot + SEED_RADIUS * d)
                seeds.add(s_)
        cross_section = VGroup(rind, chambers, seeds)
        cross_section.set_z_index(40)
        # handles for exporting the final frame (see export_svg.py)
        self.parts = dict(silhouette=silhouette, waves=waves, rind=rind,
                          chambers=chambers, seeds=seeds,
                          stroke_width=7 * 0.01)  # manim stroke 7 = 0.07 units

        def target(i, y):
            return y - baseline(i) + shift[i].get_value()

        if self.MODE == "standby":
            self.standby(locals())
            return

        if self.MODE == "shutdown":
            self.shutdown(locals())
            return

        self.add(phase, interior, *waves, mask)
        self.wait(0.2)

        # 1) Quick rise inside the tomato, easing to a stop
        self.play(
            level.animate(run_time=RISE_TIME, rate_func=rise_rate)
            .set_value(LEVEL_FINAL),
        )

        # 2) As soon as it is full the waves calm down and settle into their
        #    bands (with a touch of overshoot), and the lines start drawing
        #    in while that's still happening; 3) the seeds pop in right after.
        settle = [
            shift[i].animate(run_time=CALM_TIME,
                             rate_func=rate_functions.ease_out_back)
            .set_value(target(i, band_edge(i / N)))
            for i in range(1, N)        # the top wave stays above the tomato
        ]
        self.play(
            AnimationGroup(
                amp.animate(run_time=CALM_TIME, rate_func=rate_functions.ease_out_cubic)
                .set_value(CALM_AMP),
                omega.animate(run_time=CALM_TIME, rate_func=rate_functions.ease_out_cubic)
                .set_value(CALM_OMEGA),
                *settle,
                Succession(
                    Wait(LINES_DELAY),
                    AnimationGroup(
                        Create(rind, rate_func=rate_functions.ease_in_out_cubic),
                        Create(chambers, rate_func=rate_functions.ease_in_out_cubic),
                        run_time=LINES_TIME,
                    ),
                    LaggedStart(*[
                        GrowFromCenter(sd, rate_func=rate_functions.ease_out_back)
                        for sd in seeds
                    ], lag_ratio=0.15, run_time=SEEDS_TIME),
                ),
            ),
        )
        self.wait(HOLD_TIME)
        self.end_phase = phase.get_value()

    def standby(self, v):
        """Seamless loop of the finished tomato. It starts and ends exactly on
        the boot's last frame (same wave position and drift), so it can loop
        forever or follow straight on from the boot animation. Over one
        cycle the waves swell and speed up a little, then calm back down,
        while the bands bob gently out of step with each other."""
        LOOP_TIME = 10.0                # seconds per loop
        SWELL = 0.35                    # extra wave height at the peak (x A)
        BOB = 0.05                      # how far the bands bob up and down
        TRAVEL = 1                      # wavelengths the waves move per loop

        level, amp, phase, shift = v["level"], v["amp"], v["phase"], v["shift"]
        N, target, band_edge = v["N"], v["target"], v["band_edge"]
        CALM_AMP, CALM_OMEGA, OMEGA = v["CALM_AMP"], v["CALM_OMEGA"], v["OMEGA"]
        CALM_TIME, HOLD_TIME = v["CALM_TIME"], v["HOLD_TIME"]

        # Wave position on the boot's last frame, plus one frame of drift,
        # so this loop picks up exactly where the boot animation stops.
        phase0 = boot_end_phase(self.THEME) + CALM_OMEGA / config.frame_rate

        # Extra drift needed so the waves move a whole number of wavelengths
        # (2*pi of phase) per loop and the loop closes seamlessly.
        extra = (TAU * TRAVEL - CALM_OMEGA * LOOP_TIME) / LOOP_TIME

        # Finished state
        level.set_value(v["LEVEL_FINAL"])
        rest = {i: target(i, band_edge(i / N)) for i in range(1, N)}
        for i, val in rest.items():
            shift[i].set_value(val)
        phase.clear_updaters()

        clock = ValueTracker(0)

        def apply(m):
            t = clock.get_value()
            u = TAU * t / LOOP_TIME
            swell = (1 - np.cos(u)) / 2           # 0 -> 1 -> 0 over the loop
            phase.set_value(phase0 + CALM_OMEGA * t
                            + extra * (t - LOOP_TIME / TAU * np.sin(u)))
            amp.set_value(CALM_AMP + SWELL * swell)
            for i in range(1, N):
                shift[i].set_value(rest[i] + BOB * swell
                                   * np.sin(2 * u + i * PI / 3))

        driver = Mobject()
        driver.add_updater(apply)
        apply(driver)
        self.add(driver, v["interior"], *v["waves"], v["mask"],
                 v["cross_section"])
        self.play(clock.animate.set_value(LOOP_TIME),
                  run_time=LOOP_TIME, rate_func=linear)

    def shutdown(self, v):
        """Power-down version: starts on the finished tomato and plays the
        boot sequence in reverse spirit: seeds out, lines out, waves wake up
        and drain, then the empty tomato fades away."""
        level, amp, omega, shift = v["level"], v["amp"], v["omega"], v["shift"]
        N, target, band_edge = v["N"], v["target"], v["band_edge"]
        rind, chambers, seeds = v["rind"], v["chambers"], v["seeds"]
        DRAIN_SPEEDUP = 1.3             # drains this much faster than it filled
        WAKE_TIME = 0.8                 # waves pick their motion back up

        # Start on the finished tomato
        level.set_value(v["LEVEL_FINAL"])
        for i in range(1, N):
            shift[i].set_value(target(i, band_edge(i / N)))
        amp.set_value(v["CALM_AMP"])
        omega.set_value(v["CALM_OMEGA"])
        sat = v["sat"]
        sat.set_value(1.0)
        self.add(v["phase"], v["interior"], *v["waves"], v["mask"],
                 v["cross_section"])
        self.wait(0.3)

        # 1) Seeds shrink away (last one first) and the lines undraw,
        #    overlapping so it reads as one quick motion
        self.play(
            LaggedStart(
                LaggedStart(*[
                    ShrinkToCenter(sd, rate_func=rate_functions.ease_in_back)
                    for sd in reversed(seeds)
                ], lag_ratio=0.15, run_time=0.6),
                AnimationGroup(
                    Uncreate(rind, rate_func=rate_functions.ease_in_out_cubic),
                    Uncreate(chambers, rate_func=rate_functions.ease_in_out_cubic),
                    run_time=0.6,
                ),
                lag_ratio=0.6,
            ),
        )

        # 3) The waves wake up and drain out: they start slowly and reach a
        #    steady speed (the boot rise played backwards).
        rise_rate = v["rise_rate"]
        drain_time = v["RISE_TIME"] / DRAIN_SPEEDUP
        self.play(
            AnimationGroup(
                level.animate(run_time=drain_time,
                              rate_func=lambda t: 1 - rise_rate(1 - t))
                .set_value(v["START"]),
                # gentle desaturation, starting part-way into the drain
                sat.animate(
                    run_time=drain_time,
                    rate_func=lambda t: rate_functions.ease_in_out_sine(
                        np.clip((t - self.DESAT_START) / (1 - self.DESAT_START), 0, 1)),
                ).set_value(self.SAT_MIN if self.FX else 1.0),
                amp.animate(run_time=WAKE_TIME, rate_func=smooth).set_value(1.0),
                omega.animate(run_time=WAKE_TIME, rate_func=smooth)
                .set_value(v["OMEGA"]),
                *[shift[i].animate(run_time=WAKE_TIME, rate_func=smooth)
                  .set_value(0) for i in range(1, N)],
            ),
        )
        # 4) The empty tomato fades away
        self.play(FadeOut(v["interior"], scale=0.9), run_time=0.4)
        self.wait(0.2)


class TomatoLight(Tomato):
    THEME = "light"


class TomatoDark(Tomato):
    THEME = "dark"


class TomatoShutdownLight(Tomato):
    THEME = "light"
    MODE = "shutdown"


class TomatoShutdownDark(Tomato):
    THEME = "dark"
    MODE = "shutdown"


# --- Experiment: shutdown desaturation -------------------------------

class TomatoFXShutdownLight(Tomato):
    THEME, MODE, FX = "light", "shutdown", True


class TomatoFXShutdownDark(Tomato):
    THEME, MODE, FX = "dark", "shutdown", True


# --- Standby: seamless loop of the finished tomato ------------------------

class TomatoStandbyLight(Tomato):
    THEME, MODE = "light", "standby"


class TomatoStandbyDark(Tomato):
    THEME, MODE = "dark", "standby"
