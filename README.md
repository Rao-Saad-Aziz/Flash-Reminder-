# FlashRemind - Lightweight Android Reminder App

A super lightweight native Android reminder app built in Kotlin with zero heavy framework bloat.

## What's new in 1.1.0
- **Safe-area first UI**: every screen now respects the status bar, navigation bar and camera cutout. Nothing hides behind the notch or the notification bar.
- **Distinctive "flash" design language**: dark navy/indigo hero header, cyan glow accents, a live "Next up" countdown spotlight card, pulsing status dot, gradient action button and redesigned reminder cards.
- **Redesigned editor**: live alert preview card, numbered form sections, quick time chips and a sticky save bar that lifts above the keyboard.
- **Redesigned full-screen alert**: richer dark card, safe insets on all sides, and the same on-top flashing behaviour.
- **Live refresh**: countdown chips and the next-up card tick every second while the app is open.
- **New tests**: countdown/time-ago formatting is covered by unit tests.

## Features
- **Home Screen**: greeting and date, active/history counters, a "Next up" spotlight with a live countdown, a prominent add button, and Upcoming/History sections.
- **1-Tap History Re-enable**: turn any previously used reminder back ON with a single toggle (automatically offers next occurrence, +15 minutes, or custom date/time if the previous time has passed).
- **Rich Reminder Options**:
  - Reminder Name
  - Time & Date (quick chips: In 10 min, Today, Tomorrow)
  - Screen Flash Color (8 high-contrast colors with a live preview)
  - Custom Beep / Sound (5 zero-asset synthesized built-in beeps + device alarm/notification ringtones + custom MP3/WAV picker)
  - Vibration toggle
- **On-Top-Of-Every-App Flashing Alert**:
  - Uses `SYSTEM_ALERT_WINDOW` (`WindowManager` overlay) to flash the selected color and play the selected beep on top of any running app.
  - Uses `AlarmManager.setAlarmClock` + `ForegroundService` + Full-Screen Intent (`ReminderAlertActivity`) so alerts wake locked screens and survive Doze mode.
  - Survives device reboots via `BootReceiver`.
- **Ultra-Small APK**: native Android SDK + `core-ktx` + `recyclerview` + R8 shrinking (no Compose, Flutter or Room bloat).

## Install
Download `FlashRemind-1.1.0.apk` from the repository root and install it on an Android 5.0+ device (Android 6.0+ recommended). Allow "Display over other apps", notifications, and exact alarms when prompted so reminders can flash on top of any app.

## Build
```bash
./gradlew assembleRelease
```
The signed release APK is written to `app/build/outputs/apk/release/app-release.apk`.

Run the unit tests with:
```bash
./gradlew test
```
