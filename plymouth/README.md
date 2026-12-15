# Plymouth theme

Boot uses the 132-frame boot animation; shutdown and reboot use the FX shutdown scene
(90 frames light, 89 dark). The script picks the set with `Plymouth.GetMode()`.

## Build

```sh
./render.sh                                  # manim PNG sequences into build/manim
python3 make-theme.py --theme light --out build/frames-light
python3 make-theme.py --theme dark  --out build/frames-dark
```

`MANIM=/path/to/manim ./render.sh` if manim is not on PATH. Needs Pillow for `make-theme.py`.

## Install (tablet)

Copy this folder, with `build/frames-*` as `frames-*`, to the tablet. Then as root:

```sh
./install.sh
```

It backs up the current theme first. Revert with the `cp -a` line it prints.

## Check on the device

- Shutdown and reboot show the splash (`plymouth-poweroff`, `plymouth-reboot` are pulled in by `poweroff.target`).
- The shutdown animation finishes before power-off (about 1.8 s of playback after about 0.8 s of decoding).
- Plymouth gets DRM master on msm KMS after GDM releases it.
