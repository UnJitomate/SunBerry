# Sunberry

Tomato live wallpaper for Android (package `org.tomato.wallpaper`).

Android live wallpaper port of `../tomato.py`: the standby loop, plus a
sped-up fill-up (boot) animation on unlock / when the lock screen turns on.

- `src/org/tomato/wallpaper/TomatoRenderer.java`: the animation (manim maths ported).
- `src/org/tomato/wallpaper/Geometry.java`: generated from `../tomato-logo.svg`
  by `tools/gen_geometry.py` (run by `build.sh`).
- `tools/make_icon.py`: renders the launcher icon (legacy + adaptive layers)
  from `../tomato-logo.svg`; run with a Python that has pycairo and Pillow.
- `stubs/`: compile-only stand-ins for APIs newer than android-23.

## Build and install

    ./build.sh                      # -> tomato-wallpaper.apk
    adb install -r tomato-wallpaper.apk

Needs `android-sdk-platform-23` and `dalvik-exchange` (apt), plus javac,
aapt2, zipalign, apksigner. The APK is signed with
`~/.android/tomato-debug.keystore` (created on first build): keep it, since
updates must be signed with the same key.
