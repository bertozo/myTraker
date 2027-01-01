# myTraker

Personal Android habit tracker. Kotlin, Jetpack Compose, Room. No account, no internet permission.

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
