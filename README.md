# nexoworko

A voice-first gym log for Android. Say "bench press 80 kilos 8 reps" and the set is saved. Everything else is done with buttons big enough for sweaty hands.

## What it does

- **Voice logging** with the giant mic button or the volume-up key. Handles several sets, several exercises, warm-ups, pounds, "same again", "undo", "next exercise", "rest 90 seconds" and "finish workout".
- **Voice language** is selectable. English and Norwegian work without AI; Swedish, Danish, German, Spanish and French need an AI key.
- **Button mode** with large steppers, plate calculator and warm-up toggle.
- **Records** trigger a full-screen celebration with sound and vibration.
- **Progress**: difference from the last session, weekly averages, estimated one-rep max, fasted compared with not fasted.
- **Calendar, search and browsing** by muscle group, category or equipment. About 150 built-in exercises, plus your own.
- **Rest timer, training-day reminders** and a nudge after a long break.
- **Quote of the day** from Letterkenny and Shoresy on the start screen. Tap it for another one.
- **Backup**: automatic file after every workout, plus export and import.

## When something fails

1. The built-in parser reads plain phrases without AI.
2. Gemini reads what the parser cannot, trying up to three models.
3. A second provider (Groq, OpenRouter or OpenAI) takes over if Gemini fails.
4. If nobody answers, a phrase with numbers is stored with the workout and tried again later.

Speech recognition falls back to Android's offline mode when there is no network. That needs the language downloaded in the phone's speech settings. The buttons always work.

## Install

Copy `nexoworko-<version>.apk` to the phone, open it, and allow installs from that source. Requires Android 9 or newer.

AI is optional: copy a key from Google AI Studio (or the backup provider), then tap **Paste Gemini key** in Settings. Keys are encrypted on the phone and left out of Android's cloud backup.

## Privacy

Workouts are stored on the phone. They leave it through backups you turn on or export and through Android's own app backup. When AI is used, the phrase and a short recent log are sent to that provider. Android's speech service handles the audio.

## Build

Needs JDK 21 in `~\Android\jdk-21` and the Android SDK in `~\Android\Sdk`. In PowerShell:

```powershell
.\build.ps1 testDebugUnitTest lintDebug assembleRelease
```

The APK ends up in `app\build\outputs\apk\release\`. Release builds are signed with `nexoworko-signing.jks` and `keystore.properties`, which are not in git. **Keep a copy of both**: without them, new versions cannot be installed over the old one.

Debug builds accept a phrase from adb, which is handy because emulators have no real microphone:

```powershell
adb shell "am start -n com.nexoworko.app.debug/com.nexoworko.app.MainActivity --es say 'bench press 80 for 8'"
```

## Code map

| Path (`app/src/main/java/com/nexoworko/app/`) | Contents |
|---|---|
| `data/` | Exercise catalog, database, statistics, settings |
| `voice/` | Phrase parser, Norwegian translation, speech in and out, sound effects |
| `ai/` | AI client with failover and model ranking |
| `notify/` | Rest timer and reminders |
| `ui/` | View model and screens |
