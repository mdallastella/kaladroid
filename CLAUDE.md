# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project
- `kaladroid` is a native Android client (Kotlin, Jetpack Compose, Gradle) for [kala](https://github.com/mdallastella/kala), a self-hosted task manager. The server is usually checked out at `../kala`; its README.md is the reference for the domain model, quick-add syntax and filter language.
- v1 scope: reminders first, plus the list of open tasks and quick add. Other kala features (timers, reports, calendar, settings) are out of scope until asked for.
- Not scaffolded yet. When the Gradle project is created, add the exact format, lint, test and single-test commands under Checks, and remove this line.

## Architecture decisions
- Sign-in is a server URL plus a kala personal access token (`kala_pat_…`). Don't add email/password login or the refresh-cookie flow.
- Offline is a read cache (Room): screens show cached data, but every change needs a connection. Don't queue writes for later; kala has no sync or conflict API.
- Reminders must be scheduled on the device from each task's `remind_at`. kala has no push service: it only emits reminders to clients holding an open event stream, which Android won't keep alive in the background.
- Business rules stay on the server. Send quick-add text as the raw `quick` field instead of parsing it in Kotlin, and get the open-task filter from `GET /api/v1/filters/open` instead of hardcoding statuses (users can change which ones are terminal).
- `due_date` is a calendar day (`YYYY-MM-DD`, no timezone); `remind_at` is an exact instant. Don't convert one into the other.
- Use the `kala-api` skill before working on networking, sync or reminders.

## Dependencies
- Prefer the Kotlin stdlib and AndroidX. Add a third-party library only when they clearly fall short, and say why when you add it.

## Checks (run before considering a change done)
- ktlint (formatting and style), detekt (static analysis), Android Lint and unit tests must all pass.

## Git
- Conventional Commits: `feat:`, `fix:`, `chore:`, `refactor:`, `test:`, `docs:`.
- Work on a branch and merge into `main` through a GitHub pull request; don't commit to `main` directly.
