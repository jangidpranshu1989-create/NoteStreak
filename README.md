NoteStreak
Your notes, habits, and exam prep — all in one offline app.
NoteStreak is a free, open-source productivity app that combines note-taking, habit/streak tracking, exam score logging, and alarms into a single clean, distraction-free tool. No accounts, no cloud sync, no ads — everything stays on your device.
✨ Features
📝 Notes
Quick, distraction-free note-taking, always accessible from the home screen.
🔥 Streaks & Habits
Track daily habits and build streaks that actually motivate you. See your best active streak front and center, and mark habits done with a single tap.
📊 Exam Tracker
Log test scores by subject and chapter, track marks obtained vs. total, and see your average score at a glance. Filter by Upcoming and Completed to stay on top of what's next.
⏰ Alarms
Set custom alarms with repeat schedules, labels, and sounds — built right in, no separate clock app needed.
📅 Home Dashboard
A daily overview: today's habit progress, a monthly calendar with activity markers, and quick access to recent notes.
📸 Screenshots
Home
Exam Tracker
Streaks
�
�
�
🔒 Privacy First
100% offline — no internet permission required for core features
No accounts — nothing to sign up for
No analytics or trackers
No ads
All your data — notes, streaks, exam scores — stays on your device
📲 Installation
Option 1: Download the APK
Go to the Releases page
Download the latest app-release.apk
On your Android device, enable "Install unknown apps" for your file manager/browser (Settings → Apps → Special app access)
Open the downloaded APK and install
Option 2: Build from source
git clone https://github.com/jangidpranshu1989-create/NoteStreak.git
cd NoteStreak
./gradlew assembleDebug
The built APK will be at app/build/outputs/apk/debug/app-debug.apk.
🛠️ Built With
Kotlin — 100% native Android
Jetpack Compose — modern declarative UI
Material 3 — design system
Room — local on-device database
🤝 Contributing
Issues and pull requests are welcome. If you find a bug or have a feature idea, open an issue — this project is actively maintained.
📄 License
This project is licensed under the MIT License — see the LICENSE file for details. You're free to use, modify, and distribute this software, including for commercial purposes.
⭐ Support the Project
If NoteStreak is useful to you, consider starring the repo — it helps others discover the project and motivates continued development.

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
.
