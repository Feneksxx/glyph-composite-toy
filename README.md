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

## What's new in 2.2

- **New "%" sign** for the Glyph Button long press: 7×7 LEDs, two small rings joined by a clean 45° slash. With the dot font the rings are round.
- **Every battery style is exactly 9 LEDs wide and centred** (columns 8–16), in every size. The icon lost one cell (a 6-cell body plus the contact, now centred on the middle column); the large Line and the large Segments (1×3 LEDs per block) were narrowed to match.
- **A new Medium battery size** for Line and Segments: the clock stays large and the battery is three LEDs tall (Segments become 1×3 blocks), on the rows 17–19, with exactly one empty row above it and one below it, halfway between the clock and the visualizer. The Icon has only two sizes: its small battery is already three LEDs tall, so a medium one would be the same picture. The other sizes were checked too: in every style and size the empty rows above and below the battery are equal. Existing settings are kept (the old Large is still Large).
- **The Arc battery style was removed**, three styles remain: Line, Icon and Segments. Anyone who had the Arc is switched to the Line.
- **Endings land exactly on the dots.** With two or three waiting notifications every animation (ring, heart and the small ones) still shrinks into the middle dot, and the side dots then slide out of it onto LEDs 10 and 14, arriving exactly as the ending finishes. The endings are a little longer (1.6 s and 2.2 s) so the motion is easy to follow.
- **The phone and the in-app preview now play the same thing**, including the dots. The preview, with its shorter flash, walks through 1, 2 and 3 waiting notifications, one per loop, and ends in each of them just as smoothly as the real animation.
- **Long press**: the card now has just two controls, a button that shows what it does and a switch that turns it on or off (on by default). The switch for mirroring the preview to the back of the phone was removed, together with the code behind it.
- **Picking a notification style plays it on the back of the phone.** Tapping a style, the smoothing or the invert / clock-guard switches now plays the animation on the real matrix (with a 4.5 s flash), the same way the test button does. It needs Glyph Composite to be the toy selected with the Glyph Button; if it is not, the preview says so. Nothing's SDK gives a toy priority over anything an app draws, which is why the app cannot show it any other way.
- **The in-app preview no longer cuts the ending off.** It used to leave the notification scene after 4 s, half way into the return to the dot; it now plays the whole loop.
- **The small styles end more smoothly.** The ring that flies into the dot is drawn at sub-pixel positions, so the 3×3 pixels around the dot no longer go almost dark before the dot lights up.
- **The dot after a test notification fades out on time** instead of staying lit until the next minute change, and the last frame of every ending is always drawn.
- Screenshots in `docs/` were redrawn with the current renderer (new "%" sign and battery pictures).
- **The large battery while charging is off by default.** Existing installs are set to off once on update.

## What's new in 2.1

- **Smooth endings**: every notification animation now finishes by flowing into the notification dot, and the dot lights up only once the animation has reached it. The same timeline drives the phone and the in-app preview, and the preview no longer jumps when it loops.
- **Four battery styles** (Line, Icon, Segments, Arc), each in a small and a large size; the size decides whether the clock stays large or shrinks.
- **Heart** sits one LED lower, leaving the top row free for its glow.
- **Brightness sliders** moved into the card of the thing they control (clock, battery, visualizer, volume, notification dot and flash). Overall brightness and the profiles stay at the top.
- The Do Not Disturb preview now shows what really happens: no flash, only the quiet dot.
- A new notification arriving while a flash is playing keeps the shape instead of collapsing it to a point.

## What's new in 2.0

- **Five new notification animations**: Ring (Spin, Heartbeat, Chase, Fill) and Heart (a small heart above the clock that grows out of the dot, beats twice with a soft halo while a light runs round its outline, and shrinks back into the dot), with smoothing, inversion and clock protection options.
- **Glyph Button long press**: battery percentage in the big clock font for 4 seconds.
- **Clock options**: 12h/24h/system time format and a blinking colon.
- **Charging layouts**: a travelling highlight, a breathing icon outline, a slow pulse when full.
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
