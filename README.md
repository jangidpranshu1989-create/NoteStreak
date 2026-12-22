# NoteStreak

**Your notes, habits and exam prep in one offline-first Android app.**

NoteStreak combines note-taking, habit streaks, an exam score tracker, alarms and an AI study assistant in one clean app. You don't need an account. Everything except the optional AI chat stays on your device.

## Features

- **Notes:** a rich note editor with Markdown and maths rendering (`MarkdownMathView`), plus a freehand **canvas** for drawings and diagrams
- **Voice notes:** record audio in a foreground service
- **Streaks and habits:** track daily habits, see your best active streak and mark habits done in one tap
- **Exam tracker:** log scores by subject and chapter, compare marks with the total, see your average, and filter by upcoming or completed
- **Alarms:** custom alarms with repeat schedules, labels and your own sounds. They survive reboots and use exact alarms.
- **Calendar dashboard:** today's progress and a monthly calendar with activity markers
- **AI chat:** ask study questions through Groq. It uses ML Kit text recognition to read text from the screen or images.
- **Home-screen widget**
- A crash handler with friendly error reporting

## Download

Get the latest APK from [Releases](https://github.com/jangidpranshu1989-create/NoteStreak/releases/latest), then allow "Install unknown apps" for your browser or file manager and open the APK.

## Build from source

Requirements: JDK 17 and Android SDK 34.

```bash
git clone https://github.com/jangidpranshu1989-create/NoteStreak.git
cd NoteStreak
echo 'GROQ_API_KEY="your-groq-key"' >> local.properties   # optional, for AI chat
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release builds read the `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` Gradle properties.

## Tech stack

Kotlin, Android Views with ViewBinding, Material Components, Fragments and RecyclerView, ViewModel and LiveData, a local database (`AppDatabase`), OkHttp and Gson, and ML Kit text recognition.

## Project structure

```
app/src/main/java/com/notestreak/
├── *Activity.kt     Note, canvas, exam, alarm and streak editors and details
├── fragments/       Notes, Streaks, Calendar, Alarms, AI chat, Settings
├── adapters/        RecyclerView adapters
├── canvas/          Drawing canvas
├── models/          Data models
├── AlarmReceiver.kt, BootReceiver.kt, VoiceRecordService.kt, WidgetProvider.kt
└── GroqApiClient.kt
```

## Privacy

- No account and no analytics
- Notes, streaks, exams and alarms are stored only on your device
- Internet is used only for the optional AI chat, which sends your question to Groq

## Contributing

Issues and pull requests are welcome. Open an issue for bugs or feature ideas.
