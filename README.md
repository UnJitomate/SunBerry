# SunBerry

A striped tomato, cut open to show its seed chambers, on more than one platform.
The same animation runs as a boot and shutdown splash on Linux, and as a live
wallpaper on Android. Each platform has its own repository.

| Project | Platform | What it is | Repository |
|---|---|---|---|
| **SunBerry-L** | Linux (Plymouth) | Boot and shutdown splash, with the manim source and raw videos | [SunBerry-L](https://github.com/UnJitomate/SunBerry-L) |
| **Sunberry-A** | Android | Live wallpaper: fills up when the screen wakes | [Sunberry-A](https://github.com/UnJitomate/Sunberry-A) |

## How they fit together

The animation is designed once, in manim (`tomato.py`, in SunBerry-L). The Linux
theme uses its renders directly. The Android app redraws the same geometry natively,
generated from the same logo. Shared parts: the logo, the light and dark palettes,
and the wave-and-seed animation.

Licence: GPL-3.0.
