<div align="center">

<img src="docs/hero.png" width="320" alt="Glyph Composite on the Phone (3) Glyph Matrix: clock, battery, music visualizer and a notification ring">

<h1>Glyph Composite</h1>

<p><b>Clock, battery, music and notifications on one Glyph Matrix screen.</b><br>A Glyph Toy for the Nothing Phone (3).</p>

<p>
  <a href="https://github.com/Feneksxx/glyph-composite-toy/releases/latest"><img src="https://img.shields.io/badge/version-2.0-ffffff?style=flat-square&labelColor=000000" alt="Version"></a>
  <a href="#requirements"><img src="https://img.shields.io/badge/Android-14%2B-ffffff?style=flat-square&labelColor=000000&logo=android&logoColor=white" alt="Android 14+"></a>
  <a href="#requirements"><img src="https://img.shields.io/badge/Nothing-Phone%20%283%29-ffffff?style=flat-square&labelColor=000000" alt="Nothing Phone (3)"></a>
  <a href="#build-from-source"><img src="https://img.shields.io/badge/Java-17-ffffff?style=flat-square&labelColor=000000&logo=openjdk&logoColor=white" alt="Java 17"></a>
  <a href="#license"><img src="https://img.shields.io/badge/license-MIT-ffffff?style=flat-square&labelColor=000000" alt="MIT License"></a>
</p>

<p><a href="https://github.com/Feneksxx/glyph-composite-toy/releases/latest"><b>Download APK</b></a> · <a href="#features">Features</a> · <a href="#install">Install</a> · <a href="#build-from-source">Build</a> · <a href="README.ru.md">Русский</a></p>

</div>

---

Stock Glyph Toys show one thing at a time. Glyph Composite puts everything on one screen. The time stays in the centre and music plays along the bottom. Charging and notifications show up only when they matter, so the matrix stays readable at a glance and still feels alive.

> All images on this page are rendered by the app's own matrix renderer, the same code that drives the LEDs on the back of the phone.

## Features

### Clock

Three dot-matrix fonts, plus 12h/24h/system time format and an optional blinking colon.

<table>
  <tr>
    <td align="center"><img src="docs/font-dot.png" width="180" alt="Dot Matrix font"><br><sub><b>Dot Matrix</b> · out of the box</sub></td>
    <td align="center"><img src="docs/font-default.png" width="180" alt="Default font"><br><sub><b>Default</b></sub></td>
    <td align="center"><img src="docs/font-grid.png" width="180" alt="Grid Pixel font"><br><sub><b>Grid Pixel</b></sub></td>
  </tr>
</table>

### Battery and charging

The layout adapts to the power state. Off the charger you get a large clock with a thin battery bar, or a small clock with a battery icon. While charging you get a compact bar with a travelling highlight, or a full battery icon.

<table>
  <tr>
    <td align="center"><img src="docs/small-clock.png" width="180" alt="Small clock with battery icon"><br><sub>Small clock + battery icon</sub></td>
    <td align="center"><img src="docs/charging-compact.png" width="180" alt="Charging: compact bar"><br><sub>Charging: compact bar</sub></td>
    <td align="center"><img src="docs/charging-full.png" width="180" alt="Charging: battery icon"><br><sub>Charging: battery icon</sub></td>
  </tr>
</table>

### Music

A visualizer moves along the bottom edge while anything is playing. It comes in two styles with adjustable speed, and you choose whether it shows with the screen on, off or both. Changing the volume briefly shows a level bar.

<table>
  <tr>
    <td align="center"><img src="docs/visualizer-wave.png" width="180" alt="Visualizer: Wave"><br><sub>Visualizer: <b>Wave</b></sub></td>
    <td align="center"><img src="docs/visualizer-pulse.png" width="180" alt="Visualizer: Pulse"><br><sub>Visualizer: <b>Pulse</b></sub></td>
    <td align="center"><img src="docs/volume.png" width="180" alt="Volume level"><br><sub>Volume level</sub></td>
  </tr>
</table>

### Notifications

A new notification plays an animation for about 10 seconds, then settles into a quiet dot above the clock. There are **12 animations** to pick from:

<table>
  <tr>
    <td align="center"><img src="docs/notif-00.png" width="150" alt="Breathing Circle"><br><sub>Breathing Circle</sub></td>
    <td align="center"><img src="docs/notif-01.png" width="150" alt="Radial Pulse"><br><sub>Radial Pulse</sub></td>
    <td align="center"><img src="docs/notif-02.png" width="150" alt="Orbit"><br><sub>Orbit</sub></td>
    <td align="center"><img src="docs/notif-03.png" width="150" alt="Spiral"><br><sub>Spiral</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/notif-04.png" width="150" alt="Diagonal Wave"><br><sub>Diagonal Wave</sub></td>
    <td align="center"><img src="docs/notif-05.png" width="150" alt="Checkerboard"><br><sub>Checkerboard</sub></td>
    <td align="center"><img src="docs/notif-06.png" width="150" alt="Figure Eight"><br><sub>Figure Eight</sub></td>
    <td align="center"><img src="docs/notif-11.png" width="150" alt="Heart"><br><sub>Heart</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/notif-07.png" width="150" alt="Ring: Spin"><br><sub>Ring: Spin</sub></td>
    <td align="center"><img src="docs/notif-08.png" width="150" alt="Ring: Heartbeat"><br><sub>Ring: Heartbeat</sub></td>
    <td align="center"><img src="docs/notif-09.png" width="150" alt="Ring: Chase"><br><sub>Ring: Chase</sub></td>
    <td align="center"><img src="docs/notif-10.png" width="150" alt="Ring: Fill"><br><sub>Ring: Fill</sub></td>
  </tr>
</table>

The **Ring** and **Heart** animations have extra options:

- **Smoothing**: *Soft* draws a glowing line; *Crisp* uses a one-pixel line with a brightness trail.
- **Invert where it overlaps**: lit pixels go dark and dark pixels light up where the animation crosses them.
- **Keep clock readable**: the animation passes behind the digits instead of punching through them.

You also choose which apps can trigger the matrix (with search, *Enable all* and *Disable all*). Optionally, Do Not Disturb keeps the quiet dot but skips the flash.

### Glyph Button long press

<img src="docs/status.png" width="150" align="right" alt="Battery percentage and date overlay">

Pick one action for a long press on the Glyph Button:

- Show battery % and date for 4 seconds
- Dismiss the notification dot
- Toggle the visualizer
- Cycle through brightness profiles

<br clear="right">

### Brightness and the rest

- **Brightness profiles**: *Minimal*, *Nothing* and *Bright*, or fine-tune each element (clock, music, volume, battery, notifications, flash) on top of an overall level.
- **Always-on**: the toy supports AOD, so it can stay on the matrix with the screen off.
- **Live previews** in the app for every setting. You can also mirror the preview to the real matrix on the back of the phone while you adjust things.
- **English and Russian** interface, following the system language or set manually.
- **Fully offline**: the app doesn't request internet access.

## Requirements

- **Nothing Phone (3)** with Glyph Toys
- **Android 14** or newer (API 34+)

## Install

1. Download the latest APK from [**Releases**](https://github.com/Feneksxx/glyph-composite-toy/releases/latest) and install it.
2. Open **Glyph Composite** and tap **Allow notifications**. Notification access is what lets the matrix react to new notifications and music.
3. Tap **Open Glyph Toys** and add **Glyph Composite** to your active toys.
4. Press the Glyph Button to switch to it. Then adjust everything in the app; changes appear on the matrix right away.

### Permissions

| Permission | Why |
|---|---|
| `com.nothing.ketchum.permission.ENABLE` | Drive the Glyph Matrix through the Nothing SDK |
| Notification access | React to new notifications and detect playing media (granted by you in system settings) |
| `QUERY_ALL_PACKAGES` | List installed apps in the notification app picker |
| `WAKE_LOCK` | Keep the notification animation running smoothly for its ~10-second window |

## Build from source

You need Android Studio (or a JDK 17+ with the Android SDK, platform 35).

1. Clone the repository:
   ```bash
   git clone https://github.com/Feneksxx/glyph-composite-toy.git
   cd glyph-composite-toy
   ```
2. Download `glyph-matrix-sdk-1.0.aar` from Nothing's [GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit) and put it in `app/libs/`. The SDK isn't redistributed here.
3. Build:
   ```bash
   ./gradlew assembleDebug
   ```
   The APK appears in `app/build/outputs/apk/debug/`.

### Project layout

```
app/src/main/java/com/feneksxx/glyphcomposite/
├── CompositeGlyphToyService.java   Glyph Toy service: state, timing, SDK output
├── GlyphCompositeRenderer.java     25×25 frame renderer, shared by matrix and previews
├── GlyphOverlayAnimations.java     Ring and Heart notification animations
├── GlyphFontTables.java            Clock fonts and time formatting
├── Phone3LedLayout.java            Map of the 489 real LEDs on the Phone (3) matrix
├── GlyphNotificationListener.java  Notification listener with per-app filter
├── GlyphNotificationState.java     Active notifications and quiet dot state
├── GlyphSettings.java              Settings model, profiles, migrations
├── GlyphPreviewRenderer.java       Simulated scenes for the in-app previews
├── GlyphMatrixView.java            On-screen matrix preview widget
└── MainActivity.java               Settings UI
```

## What's new in 2.0

- **Five new notification animations**: Ring (Spin, Heartbeat, Chase, Fill) and Heart, with smoothing, inversion and clock protection options.
- **Glyph Button long press** with four selectable actions, including a battery % and date overlay.
- **Clock options**: 12h/24h/system time format and a blinking colon.
- **Charging layouts**: compact bar with a travelling highlight, or a full battery icon.
- **Do Not Disturb** quiet mode: the dot stays, the flash is skipped.
- **Live previews** for every setting, plus mirroring to the real matrix.
- **One renderer** for the matrix and the in-app previews, so they always match.
- **Adaptive launcher icon** with themed-icon support.
- **English by default**, with a full Russian translation.
- Leaner build: an unused AndroidX dependency is gone.

## License

Glyph Composite is released under the [MIT License](LICENSE).

The Glyph Matrix SDK (`glyph-matrix-sdk-1.0.aar`) belongs to Nothing Technology Limited. It isn't part of this repository and isn't covered by this license.

## Credits

Made by [Feneksxx](https://github.com/Feneksxx). Built on the [Nothing GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

<sub>This is an independent project. It isn't affiliated with or endorsed by Nothing Technology Limited.</sub>
