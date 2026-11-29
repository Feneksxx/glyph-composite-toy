<div align="center">

<img src="docs/hero.png" width="320" alt="Glyph Composite on the Phone (3) Glyph Matrix: clock, battery, music visualizer and a notification ring">

<h1>Glyph Composite</h1>

<p><b>Clock, battery, music and notifications on one Glyph Matrix screen.</b><br>A Glyph Toy for the Nothing Phone (3).</p>

<p>
  <a href="https://github.com/Feneksxx/glyph-composite-toy/releases/latest"><img src="https://img.shields.io/badge/version-v2-ffffff?style=flat-square&labelColor=000000" alt="Version"></a>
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

Pick one of three battery styles (**Line**, **Icon**, **Segments**) and a size. With a **small** battery (thin) or a **medium** one (three LEDs tall) the clock stays large; Line and Segments have all three sizes, the Icon has two (small and large), because its small battery is already three LEDs tall; with a **large** battery the clock shrinks to make room. In every style and size the battery sits exactly halfway between the clock and the visualizer, with the same number of empty rows above and below it. Every style works with charging (a highlight runs over the filled part, the icon's outline breathes, a full battery pulses slowly), with the visualizer and with every notification animation. Every style, in every size, is exactly 9 LEDs wide and centred on the matrix, so switching style or size never moves its edges. You can also switch to the large battery only while charging (off by default).

<table>
  <tr>
    <td align="center"><img src="docs/small-clock.png" width="180" alt="Small clock with battery icon"><br><sub>Small clock + battery icon</sub></td>
    <td align="center"><img src="docs/charging-compact.png" width="180" alt="Charging: compact bar"><br><sub>Charging: compact bar</sub></td>
    <td align="center"><img src="docs/charging-full.png" width="180" alt="Charging: battery icon"><br><sub>Charging: battery icon</sub></td>
  </tr>
</table>

### Music

A visualizer moves along the bottom edge while anything is playing. It comes in two styles with adjustable speed, and you choose whether it shows with the screen on, off or both. Changing the volume briefly shows a level bar. In the app's preview the bar appears only while you change the volume (with the phone's buttons or the volume brightness slider), not all the time.

<table>
  <tr>
    <td align="center"><img src="docs/visualizer-wave.png" width="180" alt="Visualizer: Wave"><br><sub>Visualizer: <b>Wave</b></sub></td>
    <td align="center"><img src="docs/visualizer-pulse.png" width="180" alt="Visualizer: Pulse"><br><sub>Visualizer: <b>Pulse</b></sub></td>
    <td align="center"><img src="docs/volume.png" width="180" alt="Volume level"><br><sub>Volume level</sub></td>
  </tr>
</table>

### Notifications

A new notification plays an animation for about 10 seconds, then settles into a quiet dot above the clock. With several unread notifications the quiet dot becomes two or three dots in a row. Every animation ends by flowing into the dot, and the side dots then slide out of it onto their own LEDs. There are **12 animations** to pick from:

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
- **Keep clock readable**: the animation passes behind the digits instead of punching through them. The Heart is a small shape above the clock and never touches the time or the battery.

You also choose which apps can trigger the matrix (with search, *Enable all* and *Disable all*). Optionally, Do Not Disturb keeps the quiet dot but skips the flash.

### Glyph Button long press

<img src="docs/status.png" width="150" align="right" alt="Battery percentage overlay">

A long press on the Glyph Button shows the battery percentage for 4 seconds, in the big clock font you picked (default, grid or dot), with a clean 7×7 "%" sign (round rings in the dot font) and a thin level line underneath. It fades in and out. There are no other long-press actions, and one switch in the app turns this one on or off (on by default).

<br clear="right">

### Brightness and the rest

- **Brightness profiles**: *Minimal*, *Nothing* and *Bright*, or fine-tune each element (clock, music, volume, battery, notifications, flash) on top of an overall level.
- **Always-on**: the toy supports AOD, so it can stay on the matrix with the screen off.
- **Live previews** in the app for every setting. The preview ignores the overall brightness level, so it stays easy to see while you adjust.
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
├── GlyphFontTables.java            Clock fonts, "%" glyphs and time formatting
├── GlyphBatteryStyles.java         Battery pictures: three styles, up to three sizes, all 9 LEDs wide
├── Phone3LedLayout.java            Map of the 489 real LEDs on the Phone (3) matrix
├── GlyphNotificationListener.java  Notification listener with per-app filter
├── GlyphNotificationState.java     Active notifications and quiet dot state
├── GlyphSettings.java              Settings model, profiles, migrations
├── GlyphPreviewRenderer.java       Simulated scenes for the in-app previews
├── GlyphMatrixView.java            On-screen matrix preview widget
└── MainActivity.java               Settings UI
```

## What's new in 2.0

- **Notification animations:** Ring (Spin, Heartbeat, Chase and Fill) and Heart, with smoothing, inversion and clock protection controls.
- **Smoother notification endings:** animations flow into the notification dot; the phone and in-app preview use the same timing for one, two or three waiting notifications.
- **Notification controls:** choose apps, test the animation, use a quiet dot in Do Not Disturb, and preview style changes on the Glyph Matrix when this toy is selected.
- **Battery display:** Line, Icon and Segments styles, centred layouts, and small, medium or large sizes where supported. Arc was removed; existing Arc selections switch to Line.
- **Charging animations:** a moving highlight while charging and a gentle pulse when full. Compact charging mode is enabled by default.
- **Clock options:** three pixel fonts, 12/24-hour or system format, optional blinking colon, and battery percentage on Glyph Button long press.
- **Brightness controls:** overall and per-component brightness sliders.
- **Updated app experience:** English and Russian interface, adaptive themed icon, and matching live previews for the phone and app.
- Screenshots in `docs/` show the current renderer.
## License

Glyph Composite is released under the [MIT License](LICENSE).

The Glyph Matrix SDK (`glyph-matrix-sdk-1.0.aar`) belongs to Nothing Technology Limited. It isn't part of this repository and isn't covered by this license.

## Credits

Made by [Feneksxx](https://github.com/Feneksxx). Built on the [Nothing GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

<sub>This is an independent project. It isn't affiliated with or endorsed by Nothing Technology Limited.</sub>
