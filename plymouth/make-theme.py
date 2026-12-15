#!/usr/bin/env python3
"""Build the Plymouth frames for one theme from the manim PNG sequences.

Input: build/manim (from render.sh), 1752x1095 frames of the boot and FX shutdown scenes.
Each frame is cropped to the 732x616 box that holds the tomato, consecutive duplicates
are dropped, and the frames are written as frame-N.png (boot) and shutdown-N.png.

    python3 make-theme.py --theme dark --out build/frames-dark

Needs Pillow. Exits non-zero if a frame has non-background pixels outside the crop,
because the crop would clip the animation.
"""
import argparse
import hashlib
import os
import sys

from PIL import Image, ImageChops

RENDER_W, RENDER_H = 1752, 1095
CROP = (510, 308, 1242, 924)                 # 732x616 box around the tomato
BG = {"light": (246, 236, 223), "dark": (26, 21, 23)}   # #f6ecdf, #1a1517
SCENES = {
    "light": ("TomatoLight", "TomatoFXShutdownLight"),
    "dark": ("TomatoDark", "TomatoFXShutdownDark"),
}


def frames(scene_dir, theme, out, prefix):
    files = sorted(f for f in os.listdir(scene_dir) if f.endswith(".png"))
    if not files:
        raise SystemExit("no frames in %s (run render.sh first)" % scene_dir)
    bg = Image.new("RGB", (RENDER_W, RENDER_H), BG[theme])
    mask = Image.new("L", (RENDER_W, RENDER_H), 255)
    mask.paste(0, CROP)
    kept, prev = [], None
    for name in files:
        im = Image.open(os.path.join(scene_dir, name)).convert("RGB")
        if im.size != (RENDER_W, RENDER_H):
            raise SystemExit("%s is %s, expected %dx%d" % (name, im.size, RENDER_W, RENDER_H))
        outside = Image.composite(im, bg, mask)
        if ImageChops.difference(outside, bg).getbbox() is not None:
            raise SystemExit("%s: %s has pixels outside the crop; widen CROP" % (scene_dir, name))
        crop = im.crop(CROP)
        h = hashlib.sha256(crop.tobytes()).hexdigest()
        if h != prev:
            kept.append(crop)
            prev = h
    for i, crop in enumerate(kept, 1):
        crop.save(os.path.join(out, "%s-%d.png" % (prefix, i)), optimize=True)
    return len(kept), len(files)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--theme", required=True, choices=sorted(BG))
    ap.add_argument("--render", default=os.path.join(os.path.dirname(os.path.abspath(__file__)),
                                                    "build", "manim", "images", "tomato"))
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    boot, shutdown = SCENES[a.theme]
    os.makedirs(a.out, exist_ok=True)
    nb, rb = frames(os.path.join(a.render, boot), a.theme, a.out, "frame")
    ns, rs = frames(os.path.join(a.render, shutdown), a.theme, a.out, "shutdown")
    print("%s: %d boot (of %d), %d shutdown (of %d) -> %s"
          % (a.theme, nb, rb, ns, rs, a.out))
    return 0


if __name__ == "__main__":
    sys.exit(main())
