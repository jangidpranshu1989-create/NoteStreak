# NoteStreak v2

A clean, native Android productivity app with 5 tabs: Home, Notes, Alarms, Streaks, and Exams.
Built with Kotlin and Gradle, designed specifically for a Termux/command-line environment.

## Features
- **Home**: A dashboard with a custom calendar tracking upcoming exams/reminders, and quick actions.
- **Notes**: Rich list, subjects, favorites, and per-note ringtone reminders.
- **Alarms**: Custom recurring daily alarms on specific days with ringtone selections.
- **Streaks**: Habit tracking with visual checkmarks, 7-day strip, emojis, and longest streak counting.
- **Exams**: Test scores dashboard with an average score calculator, dynamic performance analysis, and topic tracking.
- **Crash Handler**: Captures full stack traces and shows them on next launch.
- **Dynamic Notifications**: Groups notifications by feature and assigns custom ringtone sounds via dynamically created channels.

## How to Build and Install in Termux

1. **Set your SDK Directory**:
   Create a `local.properties` file pointing to your Android SDK:
   ```bash
   echo "sdk.dir=$HOME/android-sdk" > local.properties
   ```

2. **Build the APK**:
   Run the included Gradle wrapper to compile the app.
   ```bash
   ./gradlew assembleDebug
   ```

3. **Install the App**:
   Once the build completes successfully, copy the APK to your downloads folder so Android can install it.
   ```bash
   cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/NoteStreak.apk
   termux-open ~/storage/downloads/NoteStreak.apk
   ```

Enjoy tracking your habits and exams!
