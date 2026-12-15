# Sunberry (Android)

Live wallpaper for Android: a striped tomato, cut open to show its seed chambers. It swells and drifts, and fills up from empty when the screen wakes.

Part of the SunBerry project. The animation source and the raw videos are on the [`SunBerry-L`](https://github.com/UnJitomate/SunBerry/tree/SunBerry-L) branch.

## Build and install

```sh
cd android-wallpaper
./build.sh                      # writes tomato-wallpaper.apk
adb install -r tomato-wallpaper.apk
```

Needs `javac` (8+), `aapt2`, `zipalign`, `apksigner`, `dalvik-exchange`, Python 3 and `android-sdk-platform-23`. The first build creates `~/.android/tomato-debug.keystore`. Keep it: updates only install over builds signed with the same key.

Open **Sunberry** on the phone and tap **Apply as wallpaper**.

## Layout

```
android-wallpaper/   app source and build.sh
tomato-logo.svg      the logo; Geometry.java is generated from it
```

Licence: GPL-3.0, see [LICENSE](LICENSE).
