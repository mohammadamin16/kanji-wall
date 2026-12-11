# Kanji Wall

A small Android app for ONYX BOOX e-readers. It turns the Genki kanji you are studying into the device's standby (sleep) screen.

- Pick kanji by lesson (Genki lessons 3–23). Tap a kanji to turn it on or off, or long-press it to see its reading and meaning.
- Enabled kanji show up black and bold on the standby image, and disabled ones show up faded. You can also choose to show only the enabled kanji, drawn larger.
- The image goes to `/sdcard/Pictures/kanji_wall.png`, and the app tells the BOOX launcher to use it as the standby image. It updates automatically after each change.

## Build

The build uses plain Android SDK tools: no Gradle and no dependencies.

```bash
./build.sh   # -> build/kanji-wall.apk
adb install -r build/kanji-wall.apk
```

You need Android SDK build-tools 35.0.0, platform android-35 and JDK 17 (set `ANDROID_HOME` / `JAVA_HOME_17` if they are not in the default locations). The APK is signed with the local debug keystore.
