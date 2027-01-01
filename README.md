# myTraker

A private habit tracker for Android. Log a habit in one tap, then see your whole year at a glance.

- **No account and no internet permission.** Your data stays on your phone.
- **Three kinds of habit:** things you count, time you spend, and things you quit.
- **A colored square for every day.** The stronger the color, the closer you were to your goal.

| Today | Your year | One habit |
|:---:|:---:|:---:|
| <img src="docs/screenshots/today.png" width="250" alt="Today screen with daily habits, progress and streaks"> | <img src="docs/screenshots/year.png" width="250" alt="Year report with one colored grid per habit"> | <img src="docs/screenshots/habit.png" width="250" alt="Habit page with streaks, totals and a month calendar"> |

*All screenshots show made-up data from the demo build.*

## What it does

### Track your day

Each card fills up as you get closer to your goal, and the border of its button lights up one piece
at a time. The flame counts your streak. Tap a card to enter an exact amount, or pick an earlier day
at the top to fill in something you forgot.

Goals can be daily ("8 cups per day") or weekly ("3 times per week", "15 km per week").

### See your progress

Reports show every habit by week, month or year, with the share of your goal you reached. Each habit
also has its own page, with current and best streaks, totals, an editable calendar and a bar chart
of recent days or weeks.

| Month report | Habit charts | Quitting |
|:---:|:---:|:---:|
| <img src="docs/screenshots/month.png" width="250" alt="Month report with a calendar per habit"> | <img src="docs/screenshots/habit-charts.png" width="250" alt="Year grid and a bar chart of the last 30 days with the goal line"> | <img src="docs/screenshots/quit.png" width="250" alt="Time since quitting, longest run and slips"> |

### Quit something

For habits you want to drop, a live timer shows how long it has been and the next milestone. If you
slip, restart the timer. Your longest run is kept.

### Get started quickly

A short setup helps you pick a theme, habits, goals, reminders and a backup folder. There are 25
suggested habits, and you can create your own. The app has light and dark themes.

| Quick start | Light theme | Light theme reports |
|:---:|:---:|:---:|
| <img src="docs/screenshots/quick-start.png" width="250" alt="Quick start step for choosing habits"> | <img src="docs/screenshots/today-light.png" width="250" alt="Today screen in the light theme"> | <img src="docs/screenshots/year-light.png" width="250" alt="Year report in the light theme"> |

### Reminders and backups

- **Reminders:** one notification a day for each habit you choose, with a button to log it right there.
- **Automatic backup:** a file a day in a folder you pick. The 7 most recent are kept.
- **Manual backup:** save a file whenever you like, and restore it later or on another phone.

## Install

Download the APK from the [latest release](https://github.com/bertozo/myTraker/releases/latest) and
open it on a phone with Android 8.0 or newer. Android asks you to allow installs from your browser
or file manager the first time. There is no store version.

Built with Kotlin, Jetpack Compose and Room. The charts are drawn directly on a Compose canvas,
without a chart library.

## Build

```sh
export JAVA_HOME=$(mise where java@21)
./gradlew testDebugUnitTest          # statistics, backup format, reminders
./gradlew assembleRelease            # app/build/outputs/apk/release/app-release.apk
~/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/release/app-release.apk
```

`./gradlew connectedDebugAndroidTest` runs the database tests on a connected device. The debug
build installs beside the real app (`com.mytraker.app.debug`), so its data is separate.

The release APK is signed with `~/.android/debug.keystore`. Keep a copy of that file: without it,
a new build cannot update the installed app.

## Layout

- `domain/Stats.kt` – streaks, completion, heatmap values (pure functions, unit tested)
- `data/` – Room tables, repository, settings
- `backup/` – JSON backup file and the daily automatic backup
- `reminders/` – alarms and notifications
- `ui/` – screens; `QuickStart.kt` is the first-run setup; `Charts.kt` draws the heatmap, bars and segmented button

## Demo data

The debug build is "myTraker Demo", a separate app. To fill it with six months of made-up history ending today:

```sh
python3 tools/demo_data.py app/src/debug/assets/demo.json
./gradlew installDebug
adb shell am broadcast -n com.mytraker.app.debug/com.mytraker.app.DemoDataReceiver
```

This replaces everything in the demo app and never touches the real one. Remove it with
`adb uninstall com.mytraker.app.debug`.

## License

[MIT](LICENSE)
