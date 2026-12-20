---
name: kala-api
description: How the kala server's REST API behaves, for the parts kaladroid uses. Use when writing or changing networking, API models, the Room cache, reminder scheduling, quick add or the open-task list, or when running a local kala server to test against.
---

# kala REST API for kaladroid

This is a summary. The server code in `../kala` is the source of truth; check it when something here is missing or doesn't match, and fix this file:

- `internal/api/routes.go`: every route and handler
- `internal/service/tasks.go`: `TaskInput` (create) and `TaskPatch` (update)
- `internal/service/digest.go`: reminders, briefing and wrap-up
- `web/src/api/types.ts`: response types, including which fields are nullable
- `README.md`: quick-add syntax and filter language

If `../kala` isn't checked out, read the files on GitHub (`mdallastella/kala`).

## Basics

- JSON under `<server URL>/api/v1`, with `Authorization: Bearer kala_pat_…`. `GET /me` is a cheap way to validate the URL and token, and returns the user's `timezone`.
- Errors are `{"error": {"code", "message", "details?"}}`. Codes: `invalid` 400, `unauthorized` 401, `forbidden` 403, `not_found` 404, `conflict` 409, `too_large` 413, `rate_limited` 429, `internal` 500. `message` is meant for display, for example for quick-add syntax errors.
- Request bodies reject unknown fields with a 400, so send only documented ones.
- In `PATCH /tasks/{id}`, an absent field means "unchanged" and `null` clears it. Only `due_date`, `remind_at` and `parent_id` accept `null`. The JSON serializer must therefore omit unset fields and still be able to send an explicit `null`.

## Endpoints for v1

| | |
|---|---|
| `GET /filters/open` | `{"query": "…"}`, the user's filter for open tasks |
| `GET /tasks?q=<filter>&limit=<n>` | array of tasks, at most 2000, no paging; `sort:priority,due` can be added to `q` |
| `GET /tasks/{id}` | one task |
| `POST /tasks` | create; `{"quick": "Call Bob #client:acme due:fri remind:thu 9:00"}` returns 201 and the task |
| `POST /tasks/parse` | `{"quick": "…"}`, a preview that fails exactly when saving would |
| `PATCH /tasks/{id}` | update; `{"closed": true}` ends the task, `false` reopens it |
| `POST /reminders/{id}/ack` | acknowledge or snooze; `{id}` is the **task** id |
| `GET /tags`, `GET /namespaces` | for quick-add completion and tag colours |
| `GET /events` | server-sent events |

## Subtasks and blocks

- Subtasks go one level deep: a task has at most one parent, and a parent can't be a subtask. A new subtask takes its parent's `project:` tag unless it names one.
- Task fields: `parent_id` (null when top-level), `parent` (`{id, title, ended}`, absent if the parent is in the trash), `blocks` and `blocked_by` (lists of `{id, title, ended}`, trashed tasks left out), `blocked` (a blocker hasn't ended), `subtasks` (`{open, total}`), `subtasks_tracked_seconds`, and `deleted_with` for tasks in the trash.
- Create: `parent_id`, `blocks`, `blocked_by`, or in quick add `parent:12`, `blocks:12,15`, `blockedby:12`. Update: `parent_id` (`null` makes it top-level), `add_blocks`, `remove_blocks`, `add_blocked_by`, `remove_blocked_by`; quick add also takes `parent:none`, `-blocks:12`, `-blockedby:12` there.
- `/tasks/parse` returns `parent_id`, `parent_clear`, `blocks`, `blocked_by`, `unblocks`, `unblocked_by`, and `refs`: the titles of those ids, keyed by the id as a string. An unknown id is a 400.
- Closing a parent doesn't close its subtasks unless `close_cascade: true` comes with `closed: true`. Trashing a parent trashes its subtasks. Blocking is information only: blocked tasks can still be closed.
- Filters: `parent:12|none`, `blocks:12`, `blockedby:12`, `blocked:yes`, `subtasks:open|any`. `parent:`, `blocks:`, `blockedby:`, `blocked:` and `subtasks:` are reserved and can't be tag namespaces.

## Reminders

- A task has one reminder: `remind_at` (RFC 3339 instant or null) and `reminded_at` (when it was acknowledged, or null). It is pending while `remind_at` is set and `reminded_at` is null.
- `q=remind:pending` finds unacknowledged reminders, future ones included; combine it with the open filter to skip ended tasks. `remind:due` finds those already due.
- Acknowledge: `POST /reminders/{id}/ack` with an empty body.
- Snooze: the same route with `{"snooze_until": "<RFC 3339>"}`, which must be in the future. It moves `remind_at` and clears `reminded_at`.
- The server repeats an unacknowledged reminder every 24 hours, but only to connected clients. The app has to reproduce this locally.
- Reminders can be changed, acknowledged or ended from the web app, the extension or MCP. After each sync, reschedule changed alarms and cancel those that are no longer pending. Alarms are also lost on reboot.

## Event stream

- `GET /events` is useful while the app is in the foreground, not as a background delivery mechanism.
- Events: `changed` with `{"kinds": ["tasks", "tags", …]}`, `reminder` with the task, and `briefing` / `wrapup` without data. Lines starting with `:` are keep-alives, sent every 25 seconds.
- `changed` doesn't say which task changed, and slow clients can miss events: refetch on `changed` and on every reconnect.
- Connecting immediately replays all due reminders, so don't notify twice for one the app already showed.

## Quick-add completion

`../kala/extension/src/lib/quickadd.ts` has the small pure helpers for `#tag`, `@project` and `!priority` completion. Port those if completion is needed; leave parsing to the server.

## Local server for testing

- In `../kala`, `make dev-api` serves the API on `:8080` with open signup and its own `kala-dev.db`. Create the token in the web app (`make dev-web`, port 5173) under **Settings → Access tokens & MCP**.
- From the Android emulator the host is `http://10.0.2.2:8080`.
- It is plain HTTP, which only debug builds allow (`app/src/debug/AndroidManifest.xml`).
- `10.0.2.2` counts as a local network address, so the app asks for the “Nearby devices” permission on Android 17.
