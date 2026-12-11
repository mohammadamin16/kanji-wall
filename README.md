# Kanji Wall

A small Android app for ONYX BOOX e-readers. It turns the Genki kanji you are studying into the device's standby (sleep) screen.

- Pick kanji by lesson (Genki lessons 3–23). Tap a kanji to turn it on or off, or long-press it to open a fullscreen page with the reading and meaning.
- Enabled kanji show up black and bold on the standby image, and disabled ones show up faded. You can also choose to show only the enabled kanji, drawn larger.
- The image goes to `/sdcard/Pictures/kanji_wall.png`, and the app tells the BOOX launcher to use it as the standby image. It updates automatically after each change.

<p align="center">
  <img src="docs/app.png" width="32%" alt="Kanji picker grouped by Genki lesson; enabled kanji in bold boxes, disabled ones grayed out">
  <img src="docs/kanji.png" width="32%" alt="Fullscreen page for 天 with meaning, readings and an On wall toggle">
  <img src="docs/standby.png" width="32%" alt="BOOX standby screen showing all Genki kanji, enabled ones bold and the rest faded">
</p>
<p align="center"><sub>Picker · fullscreen kanji (long-press) · standby screen</sub></p>

## Fullscreen kanji page

Long-press any kanji to open it fullscreen in textbook-style Mincho type on a practice square. The page shows its meaning and its on/kun readings, and has an **On wall** toggle. Use Prev/Next, a left/right swipe or the page keys to move through all 317 kanji.

## Build

The build uses plain Android SDK tools: no Gradle and no dependencies.

```bash
./build.sh   # -> build/kanji-wall.apk
adb install -r build/kanji-wall.apk
```

You need Android SDK build-tools 35.0.0, platform android-35 and JDK 17 (set `ANDROID_HOME` / `JAVA_HOME_17` if they are not in the default locations). The APK is signed with the local debug keystore.
