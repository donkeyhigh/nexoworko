# nexoworko

A voice-first gym log for Android. Say "bench press 80 kilos 8 reps" and the set is saved. Everything else is done with buttons big enough for sweaty hands.

## What it does

- **Log what is done** on the start screen, without starting a workout: tap **LOG IT** and say what you did, or **Add by hand** to find an exercise, tap a favorite or one you do most, or write a sentence. It is saved at once under **This session**, with **Undo** for a few seconds.
- **The top of the start screen** is one big **LOG IT** button beside **FAST**, **SETTINGS**, **MAXIMIZE ALL**, **MUTE VOICE** and **MUTE ALL**. The session list widgets have the same top. During a fast the FAST button shows how long it has lasted: hours and minutes, such as `05:37`, and from 24 hours on days, hours and minutes, such as `01:02:15`. It moves on with the phone's clock, so it can be up to a minute ahead of the exact time.
- **For either hand**: **LOG IT** is on the right. Turn on **LOG IT on the left** in Settings to move it, on the start screen and in the widgets that come with the app. Widgets you have built yourself stay as you made them.
- **The app opens where you need it**: on the running workout when there is one, otherwise on Train, without a splash screen. On Train, **CONTINUE WORKOUT** leads back to the workout.
- **One card per exercise**, with a line for each set and every kind of number in its own colour. Tap a card to open or close it, or all of them with the one button at the top, which says **MINIMIZE ALL** or **MAXIMIZE ALL**. Tap a set to correct it, **SAME** to log the last one once more, **ADD SET** to log one with other numbers, or the pencil for everything about the exercise. Date, clock times and fasting are in the session details. The arrow at the bottom leads to workouts, fasting, plans and the rest.
- **Remove a mistake**: every set in the list has a cross on the left, in the app and in the session list widgets. One tap removes the set, and **UNDO** (on the widget **Put back**) brings it back.
- **Set types**: tap **F** (To failure), **DDS** (Drop Down Set) or **MYO** (MYO rep) on each set, or say it: "leg press 140 kilos 8 reps to failure". Nothing selected is a standard set. During a workout they are checked for the next sets of that exercise.
- **Sessions**: the list stays open for three hours after the last set. Then it is archived by itself, and the next set starts a new list. **Older sessions** shows the earlier ones, and the arrows on the widget leaf through them.
- **Any time**: "yesterday at 6 pm I did bench press 80 kilos 8 reps", "two hours ago", "this morning" or "on Monday". Without a time of day it goes with what you did that day, or at 17:00.
- **Workouts make themselves**: sets less than three hours apart belong together, and a longer break starts a new workout, so a day can have several. Each one shows its clock times in the calendar. Workouts started from two different plans are kept apart.
- **Log or add** on every exercise: fill in sets, reps and weight, then **Already completed** (now, or a day and time you set) or **Add to** today's list, a fixed day of the week or a plan. What is done counts in the log, records and statistics whether it was planned or not.
- **Log it again**: copy an earlier workout to now or another day.
- **Learns your words**: say "12 sets of barbells, 15 kg each" and it asks which exercise that was, then remembers it. See or change it under **My commands**. Seven sets or more without reps are taken as reps.
- **The month in the calendar**: workouts, weekly averages, new records and what you did most. With enough workouts to compare, **Needs attention** shows what you dropped or got weaker in.
- **Voice logging** with the giant mic button or the volume-up key. Handles several sets, several exercises, warm-ups, pounds, "same again", "undo", "next exercise", "rest 90 seconds" and "finish workout".
- **Your own commands**: let "bp" mean "bench press", so "bp 80 8" logs a set, or let "water break" start a two minute rest. Pick from 15 actions, teach the app by saying it, and try it before you save. Under Settings, **Voice**, **My commands**.
- **Teach this**: when the app does not understand you, one tap turns the words into a command. Sets that were waiting are logged.
- **What can I say?**: a searchable list of everything the app understands. Say "help" or find it in Settings.
- **Hands-free**: when the rest is over the microphone opens by itself and keeps listening, for up to three minutes, until the set is logged. Speech it does not understand is ignored and never sent to the AI. Can be turned off in Settings.
- **US English** is what the app listens for, speaks and writes.
- **Who talks back**: a plain woman or man, or a character: a mellow **surfer dude** or **surfer dudette**, a flirty **girlfriend**, or **Brutal honesty 18+**, a grump with strong language and crude jokes, which the app asks about before it is turned on. That one uses what really happened in your log. The strong language never reaches notifications, widgets, shared pictures, reports or plans. The characters comment on sets, records, the end of the rest and the finished workout, and AI answers get the same tone, except about pain, health and body weight, where a plain voice takes over. The characters and the coach come with the app as sound files, made by AI from written descriptions (see `tools/voices`), so they sound the same without network or key. The plain ones are voices installed on the phone with their own pitch and pace, and **Another voice** goes through the ones that suit. None is a copy of a real person.
- **AI voice** (Settings, off until you turn it on) reads with Google's livelier voices and needs a Gemini key. The spoken words are sent to Google and count against your quota, or cost money on a paid key. Each sentence is fetched once and kept on the phone, up to 100 MB; what has not been used for the longest time goes first. Without network or quota, or when Google is slow, the phone's own voice takes over for what is missing. Remarks that are on the phone already are then said first. A free key only gets a few new sentences a day.
- **Favorites**: tap the star on an exercise, in the lists or on its page, or say "favorite leg press". Favorites come first in the exercise list, in **Add by hand**, in the pickers and among the shortcuts of the widgets, and **FAVORITES** in the exercise list shows only them.
- **MUTE VOICE** stops the talking and keeps the sounds for records. **MUTE ALL** stops every sound, and the end of the rest only vibrates. Both are at the top of the start screen or a session list widget, or under Settings. Everything the voice would say is still written, attitude included.
- **Sound effects** are only for records and reached goals. The end of the rest and other reminders vibrate.
- **Button mode** with large steppers, plate calculator and warm-up toggle.
- **Just talk**: say "I'm about to eat a bunch of ice cream", "I can't be bothered to train" or "the scale won't move". The chosen voice answers in a few words, in its own style, with one small thing to do right now and no lecture. With an AI key it answers exactly what you said and you can talk back; without one it has answers of its own. Pain, illness and signs of an eating disorder or despair get a plain, caring answer.
- **Coach**: ask "help me set up a workout routine for a beginner" or "my back hurts, what should I do". It answers with advice or a plan for the whole week, with a goal for every day, and lets you choose between exercises by tap or voice. Exercises that load a reported injury are swapped or left out. It asks what you want to reach, how often you can train and what you have before it makes a plan, and nothing goes into your week until you say yes. The answers come from an AI and are not medical advice. Needs an AI key. It has a dark, dry voice of its own, whoever else talks in the app. Ask it how the app works too, such as "how do I fix a set that went wrong"; common questions like that are answered without a key. Tell it about a complete set, such as "I did squat 100 kilos 5 reps", and it is logged on the spot, with **UNDO**; that works without a key.
- **Examples of what to say** change on the coach button, and on **LOG IT** while it listens. They stand still when animations are turned off on the phone.
- **My week**: today's goal on the start screen, one tap to start the day's workout, and every exercise can be changed.
- **Body goals**: write down weight, waist and other measurements, now and wanted. Pick an effort (low, medium, high, intense) to see about how long it takes, or an end date to see what it takes per day, week and month. Goals that are too fast or below a healthy weight are turned down. The app makes the week plan from the goal, with or without AI. Find it under Progress or say "body goals". The times are rough estimates.
- **Records** trigger a full-screen celebration with sound and vibration.
- **Goals**: say "my goal is 100 kilos in bench press", or tap **Set a goal** on the exercise. One goal per exercise, with what is left on the workout screen and under Progress, and a celebration when you reach it. "How far to my goal" reads it, "remove my goal" deletes it.
- **Share the workout**: makes a picture with the day's lifts, records and reached goals, and hands it to the app you pick. Body weight, injuries and notes are never in it.
- **Long answers** from the AI open over the exercise card, so all of the text can be read. Tap to close.
- **Weight advice**: "Ready for 82.5 kg" after two or more sets of ten, and a lighter day when three sessions in a row brought nothing new.
- **Progress**: difference from the last session, weekly averages, estimated one-rep max, fasted compared with not fasted. Weight, sets and workouts over 8 weeks, 6 months, a year or all time, sets per muscle for the same time, and a list of every record.
- **Plans and week**: start any plan with the play button under **MY PLANS** on the start screen. Make your own plans or copy a built-in one, and change the name, order and exercises. The week plan can be made by hand or by the coach: add, swap, move and reorder exercises, name the days and let two days trade places.
- **Training log**: a day, a week or a month at a time, with sets, weight, time and a comparison with the period before. Add a workout you forgot, change its day, length and name, add sets afterwards, or move them to the right exercise.
- **Calendar, search and browsing** by muscle group, category or equipment. Almost 190 built-in exercises, plus your own, which can be changed or deleted later. Their sets can move to another exercise.
- **Calendar plan and sync**: the calendar shows what to do each day until the goal. Turn on **Show in the phone's calendar** to copy workouts and plan to a calendar named nexoworko on the phone. It goes one way, touches no other calendars, and is removed when you turn it off.
- **How to do it**: tap an exercise to see how it is done, with a small animation, steps, what to avoid, and easier and harder versions of the home exercises. During a workout, tap **?** on the exercise card or say "how do I do a push-up".
- **At home**: more than 40 exercises without equipment, for when you have no gym. Find them under Exercises, **At home**. A built-in plan has the same name.
- **My list**: pick an exercise during a workout or open one under Exercises, fill in sets, reps and weight, and add it to a list you tick off as you go. **Already done** logs it at once during a workout. The check mark next to **?** logs the sets that are missing; tap it again to take them back. Sets you log by voice or buttons count too, and what you did not get to waits for next time.
- **Write instead of talking**: tap the keyboard during a workout, or write to the coach. If something was heard wrong, **Correct that** puts the words in the field, and the corrected version replaces what was logged.
- **Asks for what is missing**: say "10 reps with weights" and it asks how heavy they were. Answer by voice, write it, type it on a number pad, or tap a suggestion such as the weight from last time. The same goes for a missing exercise, reps or time.
- **Follow up**: "no, I meant 12", "not 80 but 85" or "that was squats" corrects the last set, and "same with 5 kilos more" logs the next one. The AI gets the last things said, so it knows what you refer to.
- **Fasting**: start and stop a fast from the start screen, a widget or by saying "start fasting". Choose now or an earlier time, and move the start while the fast is still running. The log shows a day, a week or a month at a time, with the hours of each day, fast days, total time and averages; tap a fast to change its start or end, or add one you forgot. Set a goal from 8 to 24 hours: the clock shows what is left, a notification tells you when you are there, and the calendar shows which fasts reached it. Workouts begun during a fast are marked as fasted. Each workout says whether it was fasted, and is corrected when you move a fast to before its first set.
- **My equipment**: tick the machines, benches and weights you have, and for dumbbells, kettlebells and plates how heavy they are and how many. The exercise lists, built-in plans, week plan and coach then use only that, weights step between the ones you own, and body goals that need muscle growth get a longer estimate when the equipment is light. Turn it off with one tap when you are at a gym. Find it under Exercises or say "my equipment". Under **Usual weights** you pick what you normally use on dumbbells, bars, machines and so on; those are suggested first when you add an exercise or leave out the weight.
- **Supersets**: say "superset with barbell row" or tap the link on the exercise card. The app moves between the two and rests after both.
- **Rest timer** after every set, also for sets you log from the start screen or a widget without starting a workout. The countdown is under **LOG IT** and on the session list widgets, with **+30** and **SKIP**. Cardio, warm-ups and sets logged for an earlier time start no rest, and several sets in one sentence start one. Turn it off for sets outside a workout in Settings, **Workout**, **Rest after every set**.
- **Rest per exercise**: tap the countdown, or say "always rest 3 minutes".
- **Last time**: every open card on the start screen shows what you did the session before, such as "Last time: 80 kg · 8, 8, 7".
- **Injuries**: say "my left shoulder hurts" and the app shows which of your exercises to swap or go light on, with gentler ones to do instead (you are asked whether you want help to get better or just want to avoid it, and a question goes straight to the coach), and warns you until you say "my shoulder is better". Works for any body part, or tap **Injuries** under Exercises. General rules of thumb, not medical advice. Write down how much it hurts from 0 to 10, or say "my left knee hurts 6 out of 10", and see on a graph whether it gets better. Healed injuries stay as history.
- **Pain notes** on a single exercise, shown the next time you do it.
- **Body weight and measurements**: say "I weigh 82.5 kilos", or add a number for today or an earlier day. Every measurement has a graph, a history to correct, and the change over the last week, month and year.
- **Backgrounds**: twelve gym pictures behind the app under light frost, a new one every hour.
- **Units**: kilos and kilometers by default, or pounds and feet/miles. Pick each in Settings; old workouts are only shown differently, never changed.
- **Weekly report** on Sunday at 18:00: kilos, records and muscles you did not train.
- **Monthly report**: training, fasting and weight in one month, with a calendar and a comparison with the month before or the same month last year. A month that is not over is compared with as many days. Share it as a picture; body weight is only in it when you turn that on. A notification with last month comes on the 1st at 10:00. Find it under Progress or say "monthly report".
- **Lock screen**: the running workout shows the rest countdown with large SAME, +30, SKIP and UNDO buttons, without unlocking. Turn on **Stay on the lock screen** in Settings to keep the workout and Train on top while you train. Everything else, such as settings, body weight and history, asks you to unlock first. The screen stays on during a workout, until nothing has happened for ten minutes.
- **Rest timer, training-day reminders** and a nudge after a long break.
- **Notifications**: a switch for each kind in Settings (rest is over, running workout, training days, after a break, fasting goal, weekly and monthly report), and one that silences them all.
- **Quote of the day** from Letterkenny and Shoresy on the start screen. Tap it for another one.
- **Session list widgets**: the list of the start screen on the home screen. Scroll through it, fold one exercise or all of them, check F, DDS and MYO, log the last set once more or add another, and tap a set or a pencil to change it in a small window. There are two: **Session list** with only the list, and **List + Quick log** with your favorites at the end of the list. Talking, repeating and picking an exercise all happen on top of the home screen, without opening the app. **Older sessions** shows the earlier ones right in the widget. A taller widget shows more of the list; the buttons keep their size. After logging, **Undo** on the widget says what it takes back, and removes only that. It goes away after about ten minutes.
- **Voice log widget**: one big voice button with the list of the session below it. Tap it and say "leg press 140 kg 3 reps 2 sets"; a small window on top of the home screen shows what was heard, asks for what is missing, and lets you correct it. It goes into the same log as everything else, with calendar, records and statistics. The arrows show earlier sessions, and a tap on an exercise opens the session in the app.
- **Widgets**: Session list, List + Quick log, Voice log, Talk, Start workout, Quick log (LOG IT, SAME and two exercise shortcuts), Progress, Quote of the day, Dashboard, and Fasting with a running timer. All can be resized, and the content adapts. Add them from Settings or by holding an empty spot on the home screen. Log what is done and List + Log what is done became one with the Quick log ones; those already on a home screen keep working.
- **Build your own widgets**: drag things from Train, Calendar, Exercises and Progress onto a grid, move them and resize each one. The voice button, the session log, Coach, Undo and the three set types are building blocks too. A widget never gets two buttons that do the same. Start from a template or a blank grid. Save as many setups as you like, edit them later, or copy one and change it.
- **Strava** (Settings, off until you connect): **SEND TO STRAVA** on a workout, new or old, makes a strength workout there with its exercises, sets, reps and weights. **Send by itself** does it when a workout is over, and is off until you turn it on. Without network it is sent later, and the workout shows how it went. **Show Strava in the calendar** shows your runs, rides and the rest on their day. Needs your own key, see [Strava](#strava-optional).
- **Settings** in six pages: Voice, Workout, Notifications, AI, Strava and Data. Sound, widgets and updates are on the first one.
- **Backup**: automatic file after every workout and everything you log, plus export and import. Includes your favorites, goals, own commands, equipment, list, fasts, widget setups, week plan, body goals, measurements, body weight, injuries with their history, pain notes and rests.

## When something fails

1. The built-in parser reads plain phrases without AI.
2. Gemini reads what the parser cannot, trying up to three models.
3. A second provider (Groq, OpenRouter or OpenAI) takes over if Gemini fails.
4. If nobody answers, a phrase with numbers is stored with the workout and tried again later.

Speech recognition falls back to Android's offline mode when there is no network. That needs the language downloaded in the phone's speech settings. The buttons always work.

## Install

Download the APK from [Releases](https://github.com/donkeyhigh/nexoworko/releases/latest) on the phone, open it, and allow installs from that source. Requires Android 9 or newer.

Later versions install from inside the app: the app checks at every start and asks whether to update. A blue **Update** button stays on the start screen, and Settings has **Check for update**. Version 1.0.0 lacks this, so replace it by hand once.

### Get a Gemini key (optional)

1. Open Settings in the app, then **AI**, and tap **Get key**, or go to [aistudio.google.com/apikey](https://aistudio.google.com/apikey).
2. Sign in with a Google account and accept the terms.
3. Tap **Create API key**, or use the one Google has made for you, and copy the whole key.
4. Go back to the app. It picks the key up by itself; otherwise tap **Paste Gemini key**.

Keys made since May 28, 2026 are a new type ("auth keys") and usually start with `AQ.`. Older keys usually start with `AIza` and still work if they are restricted to the Gemini API; Google rejects the ones marked *Unrestricted* in AI Studio. A new key can be rejected for about a minute after it is made, so the app keeps trying for a while.

The backup provider's key is pasted the same way. Keys are encrypted on the phone and left out of Android's cloud backup.

### Strava (optional)

Strava asks for a subscription from everybody who makes a key, and does not allow sharing one. Each user makes their own.

1. Open Settings in the app, then **Strava**, and tap **MAKE A KEY**, or go to [strava.com/settings/api](https://www.strava.com/settings/api).
2. Make an app. Any name and website will do, but **Authorization Callback Domain** has to be `localhost`.
3. Copy **Client ID** and **Client Secret** into the app, tap **CONNECT** and let it upload activities.
4. For runs and rides in the calendar, turn on **Show Strava in the calendar** and say yes once more.

Good to know:

- Changes made after sending do not follow. Delete the workout on Strava, then tap **SEND AGAIN**.
- Warm-ups are left out. Dumbbells are sent with the weight of one, as they are logged, so Strava's total can be lower than the one here.
- Failure, drop sets and MYO reps have no place on Strava, so they are written in the description. So are exercises Strava has no name for.
- This was built from Strava's documentation and tested against a stand-in, not against Strava itself. Problems: [open an issue](https://github.com/donkeyhigh/nexoworko/issues).

What happens to the data:

- Sent, when you ask for it: day, time, name, exercises, sets, reps, weights, times and distances. Never body weight, injuries, fasting or notes.
- Fetched, when you turn it on: name, kind, time, distance, heart rate and device of your activities, except those set to Only You. They are shown to you alone and kept in memory for about an hour. They are never written to the phone, never in backups, statistics or pictures, and never sent to the coach or any AI.
- Kept: your key and Strava's access, encrypted and left out of cloud backup, and the number Strava gave each workout you sent.
- **DISCONNECT** deletes all of that from the phone and says so, and ends the access. You can also end it on Strava under My Apps.
- Strava can see how its service is used through the app, and may use that as its own terms say.

## Privacy

The app asks GitHub for new versions when it starts and up to twice a day while open; nothing about you is sent. Workouts are stored on the phone. They leave it when you send them to [Strava](#strava-optional), through pictures you share, backups you turn on or export and through Android's own app backup. When AI is used, the phrase, a short recent log and the last things said in the workout are sent to that provider. The coach also sends your week plan, what hurts and how much, and, when it is in use, your equipment list, and body goals only when you tap **Plan it with the coach** or write them yourself. With calendar sync on, other apps with access to your calendar can read your workouts and plan; body measurements are left out. Android's speech service handles the audio.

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

`--es strava 'http://10.0.2.2:8099'` makes a debug build talk to a pretend Strava on the computer instead.

## Release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, then build as above.
2. Name the APK `nexoworko-<version>.apk` and publish it with the tag `v<version>`. The app compares that tag with its own version:

```powershell
gh release create v1.2.0 nexoworko-1.2.0.apk --title "nexoworko 1.2.0" --notes "What changed"
```

## Code map

| Path (`app/src/main/java/com/nexoworko/app/`) | Contents |
|---|---|
| `data/` | Exercise catalog, technique texts (`HowTo.kt`), animated figures (`Moves.kt` at home, `GearMoves.kt` with equipment), database, statistics, settings |
| `voice/` | Phrase parser, speech in and out, the recorded voices (`Recordings.kt`), sound effects |
| `ai/` | AI client with failover and model ranking |
| `strava/` | Sends workouts to Strava, fetches what to show in the calendar |
| `calendar/` | Copies workouts and plan to the phone's calendar |
| `notify/` | Rest timer and reminders |
| `update/` | In-app update from GitHub Releases |
| `widget/` | Home screen widgets, their setup screen, the voice window (`VoiceActivity`), and the session lists (`SessionList`, with `TapActivity` for the taps and `SetActivity` for the dialogs) |
| `ui/` | View model and screens |
