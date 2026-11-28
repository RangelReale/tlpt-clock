# TLPT Clock

An Android poker clock (Kotlin, Jetpack Compose, Material 3) that counts down blind levels, rings
an alarm at the end of each level, and has a separate think timer. `README.md` is for people who
use the app; keep build details here.

The `personal-rules` plugin supplies the general rules (worktrees, commits, merging by stage,
releases, changelog) and the Android build rules. This file holds only what is specific to this
repository.

## Commands

- `./gradlew testDebugUnitTest lintDebug assembleDebug`: test, lint and build, as CI does. Run it
  before calling a change done.
- Gradle needs the Android SDK: set `ANDROID_HOME`, or `sdk.dir` in `local.properties` (which is
  gitignored, so a new worktree does not have it).
- `./gradlew assembleRelease -PappVersion=X.Y.Z`: a release build; it is signed only when
  `RELEASE_KEYSTORE_FILE` and the other `RELEASE_*` variables are set.

## Layout

- `app/src/main/java/.../clock/`: the clock as plain Kotlin (`ClockState`), its controller and the
  view model. Logic goes here so JVM tests cover it.
- `app/src/main/java/.../alarm/`: the level-end alarm, its service, receiver and system alarm.
- `app/src/main/java/.../ui/`: the Compose screens and theme.
- `app/src/test/`: JUnit and Robolectric tests. `ClockScreenTest` also writes layout pictures to
  `app/build/screenshots`; look at them after a layout change (CI uploads them too).

## Rules

- Check every layout at the screen sizes `ClockScreenTest` draws, down to 320 dp portrait and
  640x360 landscape: the main screen must fit without cut-off labels.
- User-visible text lives in `res/values/strings.xml`.
- The version comes from the tag (`-PappVersion`); never edit `versionName` or `versionCode`.
- The length dialog's text field never goes idle under Robolectric; test it on an emulator.
