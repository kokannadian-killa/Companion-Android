# Companion phone actions: tool spec

Status: draft v1 (feature/actions-reminders). Owner: actions worktree. Merger: Companion Lead.
Package: `com.kokannadian.companion.actions`. Module: `:actions` (depends on `:core`).
minSdk 26, compileSdk/targetSdk 35.

## 1. Contract (from `:core`)

```kotlin
interface CompanionTool {
    val name: String                 // snake_case, unique
    val description: String          // one line, shown to the model
    val parametersJsonSchema: String // JSON Schema (draft 2020-12 subset) for argsJson
    val requiresConfirmation: Boolean get() = false
    suspend fun invoke(argsJson: String): ToolResult
}

data class ToolResult(
    val ok: Boolean,
    val message: String,              // user-facing text (confirmation / error)
    val data: String? = null,         // JSON payload of the result, never secrets
    val needsPermission: String? = null // Android permission to request, e.g. "android.permission.POST_NOTIFICATIONS"
)
```

`ToolRegistry`: `register(tool)`, `list(): List<CompanionTool>`, `get(name)`, `invoke(name, argsJson): ToolResult`
(unknown tool -> `ok=false`, `data={"error":"unknown_tool"}`). Built manually in the `Application` (no Hilt).

### 1.1 Common conventions

* **Success**: `ok=true`, `message` = short confirmation sentence for the user, `data` = JSON payload (shape per tool).
* **Needs permission**: `ok=false`, `needsPermission=<permission name>`, `message` explains why,
  `data={"error":"needs_permission","permission":"<name>"}`. The chat layer requests the runtime permission
  and, if granted, re-invokes the same call with the same args. Nothing is changed on the device when this is returned.
* **Needs confirmation** (tools with `requiresConfirmation = true`): the chat layer must show the
  confirmation text below and get an explicit "yes" before calling with `"confirmed": true` in `argsJson`.
  If a confirmation-requiring tool is invoked **without** `"confirmed": true`, it performs **no side effect** and returns
  `ok=false`, `message=<confirmation text>`, `data={"error":"confirmation_required", ...preview}`.
  This makes the tool safe even if a handler forgets to check `requiresConfirmation`.
* **Errors**: `ok=false`, `message` = user-facing explanation, `data={"error":"<code>","detail":"<dev text>"}`.
  Codes: `invalid_args`, `not_found`, `unavailable` (no app/handler on device), `needs_permission`,
  `confirmation_required`, `unknown_tool`, `internal`.
* Times: absolute times are ISO-8601 (`2026-10-25T14:30:00-06:00`, or local `2026-10-25T14:30` interpreted in the device
  zone). Relative times use integer `in_minutes` (1..525600). Exactly one of `time` / `in_minutes` is required.
* Unknown extra args are ignored; wrong types are `invalid_args`.

## 2. Tools

Legend: **Conf** = `requiresConfirmation`.

### 2.1 `set_reminder` (implemented)
Schedule a notification reminder at a time (absolute or relative), optionally repeating.

```json
{"type":"object","properties":{
  "message":{"type":"string","minLength":1,"maxLength":500,"description":"What to remind the user about"},
  "time":{"type":"string","format":"date-time","description":"ISO-8601 absolute time; local time if no offset"},
  "in_minutes":{"type":"integer","minimum":1,"maximum":525600,"description":"Relative time from now"},
  "repeat":{"type":"string","enum":["none","daily","weekly"],"default":"none"}
},"required":["message"],"oneOf":[{"required":["time"]},{"required":["in_minutes"]}]}
```

* Android API: `AlarmManager.setExactAndAllowWhileIdle` when `canScheduleExactAlarms()` (always true < 31), else
  `setAndAllowWhileIdle` (inexact, may fire a few minutes late). `BroadcastReceiver` posts a notification on channel
  `reminders`. `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `TIME_SET` / `TIMEZONE_CHANGED` reschedule from the local store.
* Permission: `POST_NOTIFICATIONS` (runtime, API 33+) -> returned as `needsPermission`. `SCHEDULE_EXACT_ALARM`
  (special access, API 31+; not runtime-requestable, so absence silently falls back to inexact and is reported in `data.exact`).
  `RECEIVE_BOOT_COMPLETED` (normal).
* Conf: no.
* Confirmation text (success message): `Okay, I'll remind you to "<message>" at <h:mm a> <today|tomorrow|EEE, MMM d>[, every day|every week].`
* Result: `{"id":"<uuid>","message":"...","trigger_at":"<ISO-8601 with offset>","trigger_at_epoch_ms":123,"repeat":"none","exact":true}`
* Errors: `invalid_args` (missing message, both/neither time fields, time in the past, unparseable time), `needs_permission`.

### 2.2 `list_reminders` (implemented)
List upcoming reminders scheduled by the companion.

```json
{"type":"object","properties":{"limit":{"type":"integer","minimum":1,"maximum":100,"default":20}}}
```
* Android API: local store only (no system API). Permission: none. Conf: no.
* Message: `You have N upcoming reminder(s): ...` / `You don't have any reminders set.`
* Result: `{"reminders":[{"id":"...","message":"...","trigger_at":"...","trigger_at_epoch_ms":123,"repeat":"none"}],"count":N}`

### 2.3 `cancel_reminder` (implemented)
Cancel a scheduled reminder by id (or by unique message match).

```json
{"type":"object","properties":{
  "id":{"type":"string","description":"Reminder id from list_reminders"},
  "match":{"type":"string","description":"Case-insensitive substring of the reminder message, must match exactly one"},
  "confirmed":{"type":"boolean","default":false,"description":"Set true only after the user explicitly confirmed"}
},"anyOf":[{"required":["id"]},{"required":["match"]}]}
```
* Android API: `AlarmManager.cancel(PendingIntent)` + store delete. Permission: none. **Conf: yes.**
* Confirmation text: `Cancel your reminder "<message>" at <time>?`
* Unconfirmed result: `ok=false`, `data={"error":"confirmation_required","reminder":{...}}`.
* Confirmed result: `ok=true`, message `Cancelled your reminder "<message>".`, `data={"cancelled":{...reminder}}`.
* Errors: `not_found`, `invalid_args` (no selector, or `match` ambiguous -> `data.candidates`).

### 2.4 `set_alarm` (planned)
Set a clock-app alarm.

```json
{"type":"object","properties":{
  "hour":{"type":"integer","minimum":0,"maximum":23},"minute":{"type":"integer","minimum":0,"maximum":59},
  "label":{"type":"string","maxLength":100},
  "days":{"type":"array","items":{"type":"string","enum":["mon","tue","wed","thu","fri","sat","sun"]}},
  "vibrate":{"type":"boolean","default":true}
},"required":["hour","minute"]}
```
* Android API: `Intent(AlarmClock.ACTION_SET_ALARM)` with `EXTRA_HOUR`, `EXTRA_MINUTES`, `EXTRA_MESSAGE`, `EXTRA_DAYS`,
  `EXTRA_VIBRATE`, `EXTRA_SKIP_UI=true`. Needs `<queries>` entry for the action (package visibility, API 30+).
* Permission: `com.android.alarm.permission.SET_ALARM` (normal, manifest only). Conf: no.
* Message: `Alarm set for <h:mm a>[ (<label>)][ on <days>].`
* Result: `{"hour":7,"minute":30,"label":"...","days":["mon"]}`. Errors: `invalid_args`, `unavailable` (no clock app).

### 2.5 `start_timer` (planned)
Start a countdown timer in the clock app.

```json
{"type":"object","properties":{
  "seconds":{"type":"integer","minimum":1,"maximum":86400},"label":{"type":"string","maxLength":100}
},"required":["seconds"]}
```
* Android API: `Intent(AlarmClock.ACTION_SET_TIMER)` with `EXTRA_LENGTH`, `EXTRA_MESSAGE`, `EXTRA_SKIP_UI=true`.
* Permission: `com.android.alarm.permission.SET_ALARM` (normal). Conf: no.
* Message: `Timer started for <duration>[ (<label>)].` Result: `{"seconds":300,"label":"..."}`. Errors: `invalid_args`, `unavailable`.

### 2.6 `add_calendar_event` (planned)
Add an event to the user's calendar.

```json
{"type":"object","properties":{
  "title":{"type":"string","minLength":1,"maxLength":200},
  "start":{"type":"string","format":"date-time"},"end":{"type":"string","format":"date-time"},
  "all_day":{"type":"boolean","default":false},"location":{"type":"string"},"description":{"type":"string"}
},"required":["title","start"]}
```
* Android API: `Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)` with `EXTRA_EVENT_BEGIN_TIME`,
  `EXTRA_EVENT_END_TIME`, `EXTRA_EVENT_ALL_DAY`, `Events.TITLE`, `Events.EVENT_LOCATION`, `Events.DESCRIPTION`.
  The calendar app's own editor is the user confirmation, so no calendar permission is needed.
  (Optional later: silent insert via `ContentResolver.insert(Events.CONTENT_URI)` needs `WRITE_CALENDAR`/`READ_CALENDAR`
  runtime permission and would flip Conf to yes.)
* Permission: none (intent mode). Conf: no (intent mode); yes (silent-insert mode).
* Message: `Opening your calendar to add "<title>" on <date, time>.` (silent mode confirmation text: `Add "<title>" to your calendar on <date, time>?`)
* Result: `{"title":"...","start":"...","end":"...","mode":"intent"}`. Errors: `invalid_args` (end before start), `unavailable`, `needs_permission` (silent mode).

### 2.7 `add_note` (planned)
Save a short note in the companion's local notes.

```json
{"type":"object","properties":{"text":{"type":"string","minLength":1,"maxLength":5000},"title":{"type":"string","maxLength":200}},"required":["text"]}
```
* Android API: app-local store (Room/file in app private storage). Permission: none. Conf: no.
* Message: `Saved a note[: "<title>"].` Result: `{"id":"...","title":"...","created_at":"..."}`. Errors: `invalid_args`.

### 2.8 `add_todo` / `list_todos` / `complete_todo` (planned)
Manage a local to-do list.

`add_todo`:
```json
{"type":"object","properties":{"text":{"type":"string","minLength":1,"maxLength":500},"due":{"type":"string","format":"date-time"}},"required":["text"]}
```
`list_todos`:
```json
{"type":"object","properties":{"include_done":{"type":"boolean","default":false},"limit":{"type":"integer","minimum":1,"maximum":100,"default":20}}}
```
`complete_todo`:
```json
{"type":"object","properties":{"id":{"type":"string"},"match":{"type":"string"}},"anyOf":[{"required":["id"]},{"required":["match"]}]}
```
* Android API: app-local store. Permission: none. Conf: no for all three (completion is reversible; a future
  `delete_todo` would be Conf yes).
* Messages: `Added "<text>" to your to-do list[, due <date>].` / `You have N open to-do(s): ...` / `Marked "<text>" as done.`
* Results: `{"id":"...","text":"...","due":null,"done":false}` / `{"todos":[...],"count":N}` / `{"id":"...","done":true}`.
* Errors: `invalid_args`, `not_found`, ambiguous `match` -> `invalid_args` with `data.candidates`.

### 2.9 `open_app` (planned)
Open an installed app by name or package.

```json
{"type":"object","properties":{"app":{"type":"string","description":"App label (e.g. 'Spotify') or package name"}},"required":["app"]}
```
* Android API: `PackageManager.queryIntentActivities(ACTION_MAIN + CATEGORY_LAUNCHER)` to resolve label -> package,
  then `getLaunchIntentForPackage`. Needs a `<queries><intent>MAIN/LAUNCHER</intent></queries>` manifest entry
  (avoid `QUERY_ALL_PACKAGES`, which Play restricts).
* Permission: none. Conf: no.
* Message: `Opening <App label>.` Result: `{"package":"com.spotify.music","label":"Spotify"}`.
* Errors: `not_found` (with `data.candidates` for near matches), `unavailable`.

### 2.10 `open_url` (planned)
Open a web link in the browser.

```json
{"type":"object","properties":{"url":{"type":"string","format":"uri","pattern":"^https?://"},"confirmed":{"type":"boolean","default":false}},"required":["url"]}
```
* Android API: `Intent(Intent.ACTION_VIEW, Uri.parse(url))` (or Custom Tabs). Only `http`/`https` schemes allowed.
* Permission: none. **Conf: yes** (model-supplied links can be wrong or unsafe).
* Confirmation text: `Open <host> in your browser? (<url>)`
* Message: `Opening <host>.` Result: `{"url":"..."}`. Errors: `invalid_args` (bad/non-http scheme), `unavailable`, `confirmation_required`.

### 2.11 `share_text` (planned)
Open the system share sheet with some text.

```json
{"type":"object","properties":{"text":{"type":"string","minLength":1,"maxLength":10000},"subject":{"type":"string","maxLength":200}},"required":["text"]}
```
* Android API: `Intent.createChooser(Intent(ACTION_SEND).setType("text/plain").putExtra(EXTRA_TEXT, ...))`.
  The user picks the target and sends it themselves, which is the confirmation.
* Permission: none. Conf: no.
* Message: `Opening the share sheet.` Result: `{"length":123}`. Errors: `invalid_args`, `unavailable`.

## 3. Manifest summary (`:actions`, merged into `:app`)

| Permission | Why | Type |
|---|---|---|
| `POST_NOTIFICATIONS` | show reminder notifications (33+) | runtime |
| `SCHEDULE_EXACT_ALARM` | on-time reminders (31+) | special access (user toggle) |
| `RECEIVE_BOOT_COMPLETED` | reschedule reminders after reboot | normal |
| `com.android.alarm.permission.SET_ALARM` | set_alarm / start_timer (planned) | normal |

`USE_EXACT_ALARM` is intentionally **not** declared: Play only allows it for apps whose core function is an
alarm clock / calendar; a companion chat app would likely be rejected. The lead can revisit.

Intent launches from non-Activity context (set_alarm, start_timer, add_calendar_event, open_app, open_url, share_text)
need an Activity or `FLAG_ACTIVITY_NEW_TASK`, and on Android 10+ background activity starts are blocked, so these
tools must be invoked while the chat UI is in the foreground.
