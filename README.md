# Sunberry

A live wallpaper for Android with a striped tomato, cut open to show its seed
chambers. It swells and drifts gently, and on unlock (or when the lock screen
wakes) it fills up again from empty, the way the boot animation does.

The tomato is the Sunberry logo. The animation started as a
[manim](https://www.manim.community/) scene, and this app redraws it natively
so it runs smoothly on a phone.

<p align="center">
  <img src="android-wallpaper/res/drawable-nodpi/thumb.png" width="320" alt="Sunberry, cream background">
</p>

## Features

- **Live standby loop:** a 10-second seamless loop of the finished tomato,
  with the waves swelling, drifting and bobbing.
- **Fill-up animation:** plays when the screen comes on after a while on the
  lock screen, and on unlock for home-screen-only wallpapers. Speed is adjustable.
- **Palettes:** five colour sets, from the full tomato spectrum to a retro
  rainbow.
- **Backgrounds:** cream, OLED black, midnight blue, forest, plum, sky and blush.
  Each one gets matching outline and seed colours.
- **Light and dark:** follows the system theme, or can be forced.
- **Battery-aware:** the colours fade to grey as the battery runs down.
  The threshold is adjustable.
- **Light on the battery:** 20 fps by default, drawn on the GPU, and it stops
  work entirely while the wallpaper is hidden.
- **Settings screen:** a live preview at the top, with every option below it.
  Tap the preview to replay the fill-up.

## Install

Download `Sunberry.apk` and open it on your phone. You may need to allow
installs from the app you opened it with. The app asks for no permissions.

To set it, open **Sunberry** from the app drawer and tap **Apply as wallpaper**.
Confirm with the system's **Set wallpaper** button. Some phones hide third-party
live wallpapers in the wallpaper picker, so the Apply button is the easiest route.

Requires Android 6.0 or newer. Android 14 and newer can also tell whether the
wallpaper is on the lock screen; older versions assume it is.

## Settings

| Section | Option | Choices (default in bold) |
|---|---|---|
| Look | Palette | **Tomato spectrum**, Ripe red, Green Zebra, Golden, Cherokee Purple, Asexual flag, Retro rainbow |
| | Background | **Cream / dark (follows Theme)**, OLED black, Midnight blue, Forest, Plum, Sky, Blush |
| | Theme | **Follow system**, Light, Dark (for the cream / dark background) |
| | Outline weight | **Auto** (bolder on small screens), Thin, Bold |
| Fill-up | Lock screen fill-up | Every time the screen turns on, after the screen was off 30 s, **1 min**, 5 min, or never |
| | Fill up on unlock | **On** / off (home-screen-only wallpapers) |
| | Speed | Original, 1.5×, **2×**, 3× |
| Battery | Fade colours on low battery | **On** / off |
| | Start fading | Below 20 %, 30 %, **40 %**, 50 % |
| | Frame rate | 15, **20**, 30, 60 fps |

## Build

The app builds without Gradle or Android Studio, from the command line.

You need:
- `javac` (Java 8 or newer), `aapt2`, `zipalign` and `apksigner`
- the Android 6 platform library: `android-sdk-platform-23`
  (Debian/Ubuntu: `apt install android-sdk-platform-23`)
- `dalvik-exchange` (`apt install dalvik-exchange`)
- Python 3 for generating geometry

Then:

```sh
cd android-wallpaper
./build.sh                      # writes tomato-wallpaper.apk
adb install -r tomato-wallpaper.apk
```

The first build creates a signing key at `~/.android/tomato-debug.keystore`.
**Keep it.** Android only installs updates signed with the same key, so a new
key means users have to uninstall first. Back it up, and set a real password
before sharing builds more widely (the script uses the default `android`).

## Repository layout

```
tomato.py              manim source of the boot, standby and shutdown animations
export_svg.py          exports the final frame of the animation to SVG
tomato-logo*.svg       the logo (transparent, light and dark versions)
Tomato*.mp4            rendered animations, for reference
android-wallpaper/
  build.sh             builds and signs the APK
  AndroidManifest.xml
  src/org/tomato/wallpaper/
    TomatoRenderer.java          the animation, ported from tomato.py
    TomatoWallpaperService.java  the live wallpaper service
    SettingsActivity.java        the settings screen
    Palettes.java, Backgrounds.java, Settings.java
    Geometry.java                generated from the logo (do not edit)
  tools/
    gen_geometry.py  writes Geometry.java from tomato-logo.svg
    make_icon.py     renders the launcher icon (needs pycairo and Pillow)
  res/                 icons, strings, settings and palette definitions
```

To change the logo, edit `tomato-logo.svg` and rebuild: `build.sh` regenerates
`Geometry.java`. To regenerate the launcher icon, run
`tools/make_icon.py ../tomato-logo.svg res`.

## Licence

GNU General Public License v3.0. See [LICENSE](LICENSE).
