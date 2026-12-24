# AGENTS.md

These instructions apply to all coding agents working in this repository.

## Project
- `kaladroid` is a native Android client (Kotlin, Jetpack Compose, Gradle) for [kala](https://github.com/mdallastella/kala), a self-hosted task manager. The server is usually checked out at `../kala`; its README.md is the reference for the domain model, quick-add syntax and filter language.
- v1 scope: reminders first, plus the list of open tasks and quick add. Other kala features (timers, reports, calendar, settings) are out of scope until asked for.

## Architecture decisions
- Sign-in is a server URL plus a kala personal access token (`kala_pat_…`). Don't add email/password login or the refresh-cookie flow.
- Offline is a read cache (Room): screens show cached data, but every change needs a connection. Don't queue writes for later; kala has no sync or conflict API.
- Reminders must be scheduled on the device from each task's `remind_at`. kala has no push service: it only emits reminders to clients holding an open event stream, which Android won't keep alive in the background.
- Background sync (`SyncWorker`) runs every 15 minutes and a single alarm is set for the next reminder. Anything that changes the cached tasks must end in `Reminders.update()`, which `TaskRepository` does through `onUpdate`. Put decisions about what to show and when in `planReminders`, which is pure and tested.
- Exact alarms use `SCHEDULE_EXACT_ALARM`, which the user grants in the settings; without it reminders fall back to inexact alarms.
- Business rules stay on the server. Send quick-add text as the raw `quick` field instead of parsing it in Kotlin (previews come from `/tasks/parse`; `QuickAddTokens.kt` only finds the word to complete), and get the open-task filter from `GET /api/v1/filters/open` instead of hardcoding statuses (users can change which ones are terminal).
- `due_date` is a calendar day (`YYYY-MM-DD`, no timezone); `remind_at` is an exact instant. Don't convert one into the other.
- Android 17 blocks local network addresses, where a self-hosted kala may be, until the user grants `ACCESS_LOCAL_NETWORK`; without it connections only time out. Make every request through `KalaApi`, which reports this case, and ask for the permission only when the address is local (`LocalNetwork`).
- Use the [`kala-api` skill](.claude/skills/kala-api/SKILL.md) before working on networking, sync or reminders.

## Dependencies
- Prefer the Kotlin stdlib and AndroidX. Add a third-party library only when they clearly fall short, and say why when you add it.

## Checks (run before considering a change done)
- Format: `./gradlew ktlintFormat`
- All checks: `./gradlew check` (ktlint, detekt, Android Lint and unit tests; add `--continue` to see every failure at once)
- Single test: `./gradlew :app:testDebugUnitTest --tests '*ThemeTest'`
- Run on the emulator: `emulator -avd kaladroid`, then `./gradlew installDebug`
- The `kaladroid` emulator may be signed in to the user's real kala server. For automated tests use a throwaway emulator device and a local kala server with its own database, and always pass `adb -s <serial>`.

## Build gotchas
- AGP 9 compiles Kotlin itself: don't apply the `org.jetbrains.kotlin.android` plugin. The `kotlin` version in `gradle/libs.versions.toml` sets both the compiler and the Compose plugin.
- detekt runs from the root project on `app/src`, because 1.23 doesn't support AGP 9's built-in Kotlin. Add new modules to `source` in the root `build.gradle.kts`, or they go unchecked.
- Room is version 3 (`androidx.room3`): type converters are `@ColumnTypeConverter`. The database is only a cache, so bump its version instead of writing migrations.
- Release builds are signed only when `keystore.properties` (gitignored, see `keystore.properties.example`) exists; otherwise, as in CI, they come out unsigned. Never create, read or commit the user's release key or its passwords.
- Gradle runs on JDK 21, pinned in `gradle/gradle-daemon-jvm.properties`, whatever `JAVA_HOME` says.

## Git
- Conventional Commits: `feat:`, `fix:`, `chore:`, `refactor:`, `test:`, `docs:`.
- Work on a branch and merge into `main` through a GitHub pull request; don't commit to `main` directly.
