#!/bin/sh
# Render the boot and shutdown scenes as PNG sequences at 1752x1095, 20 fps, for make-theme.py.
# Output: build/manim/images/tomato/<scene>/NNNN.png (build/ is not committed).
# MANIM overrides the manim command, e.g. MANIM=/path/to/venv/bin/manim.
set -eu
cd "$(dirname "$0")"
MANIM=${MANIM:-manim}
for scene in TomatoLight TomatoDark TomatoFXShutdownLight TomatoFXShutdownDark; do
  "$MANIM" render -r 1752,1095 --fps 20 --format png-sequence --zero_pad 4 --disable_caching \
    --media_dir build/manim ../animation/tomato.py "$scene"
done
