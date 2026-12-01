# FlashRemind — Lightweight Android Reminder App

A super lightweight native Android reminder app built in Kotlin with zero heavy framework bloat.

## Features
- **Simple Home Screen**: Prominent **Add a Reminder** button at the top, followed by **Upcoming** reminders and **Previously Set (History)** reminders below.
- **1-Tap History Re-enable**: Turn any previously used reminder back ON with a single toggle (automatically offers next occurrence, +15 minutes, or custom date/time if the previous time has passed).
- **Rich Reminder Options**:
  - Reminder Name
  - Time & Date (with quick chips: In 10 min, Today, Tomorrow)
  - Screen Flash Color (8 high-contrast vibrant colors + live preview)
  - Custom Beep / Sound (5 zero-asset synthesized built-in beeps + device system alarm/notification ringtones + custom MP3/WAV audio file picker)
  - Vibration toggle
- **On-Top-Of-Every-App Flashing Alert**:
  - Uses `SYSTEM_ALERT_WINDOW` (`WindowManager` overlay) to flash the selected color and play the selected beep directly on top of any running app.
  - Uses `AlarmManager.setAlarmClock` + `ForegroundService` + Full-Screen Intent (`ReminderAlertActivity`) so alerts wake locked screens and survive Doze mode.
  - Survives device reboots via `BootReceiver`.
- **Ultra-Small APK Size**: Built purely with native Android SDK + `core-ktx` + `recyclerview` + R8 code/resource shrinking (no Compose, Flutter, or Room bloat).

## Build APK
```bash
./gradlew assembleRelease
```
The signed release APK is output to `app/build/outputs/apk/release/app-release.apk`.
