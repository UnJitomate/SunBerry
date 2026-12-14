"""Render the Sunberry launcher icon from ../tomato-logo.svg with pycairo.

Full-bleed square (launchers mask it to their own shape), tomato inside the
safe zone, a warm glow behind it and a soft shadow under it. Lines are drawn
bolder than the logo so they survive at 48 px.

  python make_icon.py <tomato-logo.svg> <res dir>
"""
import re, sys, math, xml.etree.ElementTree as ET
import cairo
from PIL import Image, ImageFilter

svg, res = sys.argv[1], sys.argv[2]
NS = "{http://www.w3.org/2000/svg}"
root = ET.parse(svg).getroot()
VW, VH = 644, 549

def subpaths(d):
    out = []
    for tok in re.findall(r"[MCZ][^MCZ]*", d):
        n = [float(v) for v in re.findall(r"-?\d+(?:\.\d+)?", tok[1:])]
        if tok[0] == "M": out.append([("M", n)])
        elif tok[0] == "C": out[-1].append(("C", n))
    return out

def trace(cr, d):
    for sp in subpaths(d):
        for op, n in sp:
            if op == "M": cr.move_to(*n)
            else: cr.curve_to(*n)
        cr.close_path()

def hexrgb(h):
    h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) / 255 for i in (0, 2, 4))

sil = root.find(f".//{NS}clipPath/{NS}path").get("d")
mask = root.find(f".//{NS}mask")
lines = [p.get("d") for p in mask.iter(f"{NS}path") if p.get("stroke")]
seeds = [p.get("d") for p in mask.iter(f"{NS}path") if p.get("fill") == "#000"]
waves = [(p.get("d"), p.get("fill")) for p in root.iter(f"{NS}path")
         if p.get("fill", "").startswith("#") and p.get("fill") != "#000"]

BG, BG2 = hexrgb("#F6ECDF"), hexrgb("#FBF3E6")
GLOW = hexrgb("#FFD27A")
LINE, SEED = hexrgb("#F6ECDF"), hexrgb("#FFF6E0")
S = 1024                      # master size
TOMATO_W = 0.64 * S           # inside the adaptive-icon safe zone
k = TOMATO_W / VW
ox, oy = (S - TOMATO_W) / 2, (S - VH * k) / 2 + 0.02 * S

def base_layer():
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, S, S)
    cr = cairo.Context(surf)
    g = cairo.LinearGradient(0, 0, 0, S)            # gentle top-light background
    g.add_color_stop_rgb(0, *BG2); g.add_color_stop_rgb(1, *BG)
    cr.set_source(g); cr.paint()
    r = cairo.RadialGradient(S / 2, S * 0.46, 0, S / 2, S * 0.46, S * 0.52)
    r.add_color_stop_rgba(0, *GLOW, 0.55); r.add_color_stop_rgba(0.55, *GLOW, 0.18)
    r.add_color_stop_rgba(1, *GLOW, 0)
    cr.set_source(r); cr.paint()                   # the "sun" behind the berry
    return surf

def tomato_layer(shadow=False):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, S, S)
    cr = cairo.Context(surf)
    cr.translate(ox, oy); cr.scale(k, k)
    if shadow:
        cr.translate(0, 18)
        trace(cr, sil); cr.set_source_rgba(0.35, 0.12, 0.08, 0.35); cr.fill()
        return surf
    trace(cr, sil); cr.clip()
    for d, fill in waves:
        trace(cr, d); cr.set_source_rgb(*hexrgb(fill)); cr.fill()
    cr.reset_clip()
    cr.set_line_join(cairo.LINE_JOIN_ROUND); cr.set_line_cap(cairo.LINE_CAP_ROUND)
    cr.set_line_width(13)
    for d in lines:
        trace(cr, d); cr.set_source_rgba(*LINE, 0.95); cr.stroke()
    for d in seeds:
        trace(cr, d); cr.set_source_rgb(*SEED); cr.fill()
    return surf

def to_pil(surf):
    w, h = surf.get_width(), surf.get_height()
    img = Image.frombuffer("RGBA", (w, h), bytes(surf.get_data()), "raw", "BGRA", 0, 1)
    return img.copy()

def render(tomato_frac, glow=True, bg=True, tomato=True):
    """tomato_frac: tomato width as a fraction of the canvas."""
    global k, ox, oy
    tw = tomato_frac * S
    k = tw / VW
    ox, oy = (S - tw) / 2, (S - VH * k) / 2 + 0.02 * S * tomato_frac / 0.64
    img = to_pil(base_layer()) if bg else Image.new("RGBA", (S, S), (0, 0, 0, 0))
    if tomato:
        sh = to_pil(tomato_layer(shadow=True)).filter(ImageFilter.GaussianBlur(S * 0.025 * tomato_frac / 0.64))
        img.alpha_composite(sh)
        img.alpha_composite(to_pil(tomato_layer()))
    return img

import os
def save(img, name, sizes):
    for folder, px in sizes:
        d = f"{res}/mipmap-{folder}"; os.makedirs(d, exist_ok=True)
        img.resize((px, px), Image.LANCZOS).save(f"{d}/{name}.png", optimize=True)

DENS = [("mdpi", 1), ("hdpi", 1.5), ("xhdpi", 2), ("xxhdpi", 3), ("xxxhdpi", 4)]
# Legacy square icon (Android < 8): 48 dp
legacy = render(0.70).convert("RGB")
legacy.save(f"{res}/../tools/icon-master.png")
save(legacy, "ic_launcher", [(f, int(48 * m)) for f, m in DENS])
# Adaptive icon layers (Android 8+): 108 dp, visible area 72 dp, launcher masks it
save(render(0.0, bg=True, tomato=False), "ic_launcher_background", [(f, int(108 * m)) for f, m in DENS])
save(render(0.48, bg=False), "ic_launcher_foreground", [(f, int(108 * m)) for f, m in DENS])
os.makedirs(f"{res}/mipmap-anydpi-v26", exist_ok=True)
with open(f"{res}/mipmap-anydpi-v26/ic_launcher.xml", "w") as f:
    f.write("""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
""")
print("ok")
