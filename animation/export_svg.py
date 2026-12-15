"""Export the final frame of the tomato boot animation as SVG logos.

Writes:
  tomato-logo.svg        transparent background; the lines and seeds are
                         real cut-outs, so it works on any background
  tomato-logo-light.svg  on the light theme's cream square
  tomato-logo-dark.svg   on the dark theme's near-black square
"""
import numpy as np
from manim import tempconfig
import tomato

SCALE = 100          # SVG units per manim unit
PAD = 0.25           # padding around the tomato (manim units)


def path_d(mob, ox, oy):
    """Cubic-bezier path data for a manim VMobject (y flipped for SVG)."""
    def pt(p):
        return f"{(p[0] - ox) * SCALE:.2f},{(oy - p[1]) * SCALE:.2f}"
    parts = []
    for sub in mob.get_subpaths():
        if len(sub) < 4:
            continue
        parts.append("M" + pt(sub[0]))
        for i in range(0, len(sub) - 3, 4):
            a0, h0, h1, a1 = sub[i:i + 4]
            parts.append(f"C{pt(h0)} {pt(h1)} {pt(a1)}")
        parts.append("Z")
    return "".join(parts)


def main():
    scene = tomato.TomatoLight()
    with tempconfig({"quality": "low_quality", "dry_run": True}):
        scene.render()                     # play it to the very last frame
    P = scene.parts
    sil = P["silhouette"]
    x0, y0 = sil.get_corner(np.array([-1, -1, 0]))[:2]
    x1, y1 = sil.get_corner(np.array([1, 1, 0]))[:2]
    ox, oy = x0 - PAD, y1 + PAD            # top-left of the canvas
    w, h = (x1 - x0 + 2 * PAD) * SCALE, (y1 - y0 + 2 * PAD) * SCALE
    sw = P["stroke_width"] * SCALE

    waves = "\n    ".join(
        f'<path d="{path_d(m, ox, oy)}" fill="{m.get_fill_color().to_hex()}"/>'
        for m in P["waves"])               # top wave first, bottom wave last
    lines = "\n      ".join(
        f'<path d="{path_d(m, ox, oy)}" fill="none" stroke="#000" '
        f'stroke-width="{sw:.2f}" stroke-linejoin="round"/>'
        for m in [P["rind"], *P["chambers"]])
    seeds = "\n      ".join(
        f'<path d="{path_d(m, ox, oy)}" fill="#000"/>' for m in P["seeds"])

    def svg(background=None):
        bg = (f'\n  <rect width="100%" height="100%" fill="{background}"/>'
              if background else "")
        return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w:.0f} {h:.0f}" width="{w:.0f}" height="{h:.0f}">
  <title>Tomato</title>
  <defs>
    <clipPath id="tomato">
      <path d="{path_d(sil, ox, oy)}"/>
    </clipPath>
    <mask id="cut" maskUnits="userSpaceOnUse" x="0" y="0" width="{w:.0f}" height="{h:.0f}">
      <rect width="100%" height="100%" fill="#fff"/>
      {lines}
      {seeds}
    </mask>
  </defs>{bg}
  <g clip-path="url(#tomato)" mask="url(#cut)">
    {waves}
  </g>
</svg>
'''
    themes = tomato.THEMES
    for name, bg in [("tomato-logo.svg", None),
                     ("tomato-logo-light.svg", themes["light"]["background"]),
                     ("tomato-logo-dark.svg", themes["dark"]["background"])]:
        with open(name, "w") as f:
            f.write(svg(bg))
        print("wrote", name)


if __name__ == "__main__":
    main()
