# :actions: on-device phone actions (M1)

`:actions` implements the six tools in `ToolNames.ALL` against `:core`'s `CompanionTool` / `ToolResult` / `ToolRegistry`.
`:app` wires them up with `ToolRegistry(ActionTools.all(context))` (or `ActionTools.registry(context)`). `ChatController` dispatches the tools by name.
The arg names match what `:chat`'s `IntentParser` emits and docs/TOOLS.md. `ActionToolsRegistryTest` locks that contract.

## Design

- **JVM-testable.** Tools depend only on small interfaces in `platform/Platform.kt`: `DevicePermissions`, `IntentLauncher` + `IntentSpec`, `AppCatalog` and `ExactAlarmPromptMemory`.
  - The Android implementations are in `platform/AndroidPlatform.kt`. `ActionsGraph` wires them together (manual DI, one per process, also used by the receivers).
  - Unit tests use fakes plus the real `org.json`. No Robolectric.
- **Tools never throw.** Every failure is `ok=false`, with `message` as a short user-facing sentence (<140 chars, so ChatController shows it) and `data` as `{"error": code, "detail": ...}`.
  - Error codes: `invalid_args`, `needs_permission`, `notifications_disabled`, `unavailable` (no handler app), `not_installed`, `not_found`, `ambiguous`, `internal`.
- **Lenient args.** Integers may arrive as `5`, `5.0` or `"5"`. A few aliases are accepted for LLM robustness (`message`→`text`, `time`→`at`, `name`/`app`→`app_name`, `minutes`→`start_timer.seconds`×60).
- **Times.** ISO-8601 local date-times (`2026-10-29T18:00`, seconds optional) are read in the device's *current* zone (`DeviceClock`). Offset or zoned forms are also accepted, and a space instead of `T` is tolerated.

## Tools

| Tool | Args (required **bold**) | Android API | Permission | Confirm |
|---|---|---|---|---|
| `set_reminder` | **text** (≤500), `at` (ISO) *or* `in_minutes` (1..525600), `repeat` none/daily/weekly | `AlarmManager` exact alarm → `ReminderReceiver` → notification on channel `reminders` | POST_NOTIFICATIONS (33+), SCHEDULE_EXACT_ALARM (31+, optional) | no |
| `set_alarm` | **hour** 0–23, **minute** 0–59 (defaults to 0 if omitted), `label` (≤100) | `AlarmClock.ACTION_SET_ALARM`, `EXTRA_SKIP_UI=true` | `com.android.alarm.permission.SET_ALARM` (normal) | no |
| `start_timer` | **seconds** 1–86400, `label` | `AlarmClock.ACTION_SET_TIMER`, `EXTRA_LENGTH`, `EXTRA_SKIP_UI=true` | SET_ALARM (normal) | no |
| `add_calendar_event` | **title**, **start** (ISO), `end` (default start+1h, must be after start), `location`, `description` | `Intent.ACTION_INSERT` on `content://com.android.calendar/events` (pre-filled editor) | none | **yes** |
| `create_note` | **body** (≤5000), `title` | app-private `filesDir/companion_notes.json` | none | no |
| `open_app` | **app_name** | `<queries>` MAIN/LAUNCHER + `getLaunchIntentForPackage` | none | no |

### set_reminder

- **Parsing:** exactly one of `at` / `in_minutes` is allowed. An `at` that passed less than 60 s ago fires in 5 s; an older past time is rejected ("That time has already passed."). Reminders can be at most 1 year ahead.
- **Permission order:** nothing is stored until all of these pass.
  1. API 33+ without POST_NOTIFICATIONS → `needsPermission = "android.permission.POST_NOTIFICATIONS"`.
  2. Notifications switched off in Settings → `notifications_disabled` error. This is not a runtime permission, so it doesn't go through needsPermission.
  3. API 31+ with exact alarms not allowed → `needsPermission = "android.permission.SCHEDULE_EXACT_ALARM"`, **once only** (remembered in prefs `companion_actions/exact_alarm_prompted`). The UI should open `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`.
     - Every later call schedules anyway: exact if allowed, otherwise `setAndAllowWhileIdle` (inexact), and the message adds "It may be a few minutes late…".
     - The ask-once rule exists because ChatController doesn't retry after a denied permission. Declining must not make reminders impossible.
- **Engine:** the reminder is persisted (`filesDir/companion_reminders.json`, atomic write) *before* the alarm is scheduled.
  - If `ReminderReceiver` fires more than 60 s early, it re-arms instead of notifying.
  - When it fires, it shows the notification, then removes the reminder (one-shot) or advances it by a wall-clock day/week (DST-safe).
  - `RescheduleReceiver` re-registers everything on `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` and `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`. Reminders that came due while the phone was off fire 5 s later.
- **Exact-alarm access changes** (`ExactAccessWatcher`):
  - **Grant:** the system sends `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` (API 31+, manifest-declared, non-exported receiver). Every stored reminder is re-armed exact, and the ask-once flag is reset, so a later revoke explains itself again (TEST_APK 6.2).
  - **Revoke:** Android kills the app and drops its exact alarms without a broadcast. The last known access state is kept in prefs. On the next run (app start, any receiver, the next `set_reminder`) a change is detected and everything is re-armed inexact.
  - **Safety:** `AlarmReminderScheduler` checks `canScheduleExactAlarms()` before `setExactAndAllowWhileIdle`. A `SecurityException` falls back to inexact. Every PendingIntent has `FLAG_IMMUTABLE`. No exception escapes a tool: `ok=false` with `internal`.
- **Success data:** `{"id","text","at" (offset ISO),"at_epoch_ms","repeat","exact"}`.
- **Notification art:** referenced only in `reminders/NotificationIcons.kt` (`SMALL = R.drawable.ic_stat_companion`, `LARGE = R.drawable.ic_notification_large_face`). Swapping the art is a one-line change there.

### add_calendar_event

This tool opens the calendar app's new-event screen pre-filled, so it needs no calendar permission. The user still has to tap **Save**, which is why the success data says `{"opened_editor":true,"saved":false}` and the message says "Tap Save to keep it." `requiresConfirmation = true` (ChatController asks first).

### open_app

- **Matching:** fuzzy matching against launcher apps, ranked: exact label > same ignoring spaces > label prefix > whole word > package segment > word prefix > substring.
  - "the", "my" and "app" are ignored.
  - A few spoken aliases are mapped (browser→Chrome, texts→Messages, email→Gmail, …).
- **Ties** → `ambiguous`, with `data.candidates` listing the matches.
- **No match** → `not_installed`. The tool opens a **Play Store search** (`market://search?q=…&c=apps`, falling back to the https store URL) so the user can install the app themselves. If neither opens → `not_found`.

## Play policy (docs/STORE.md §1)

The merged `:actions` manifest declares only:

- `android.permission.POST_NOTIFICATIONS` (runtime, 33+)
- `android.permission.SCHEDULE_EXACT_ALARM` (special app access, user-granted, 31+; inexact fallback)
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `com.android.alarm.permission.SET_ALARM`
- `<queries>`: `ACTION_MAIN` + `CATEGORY_LAUNCHER` only

It never declares `USE_EXACT_ALARM`, `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES` or an AccessibilityService. The clock, calendar and Play Store intents need no `<queries>` because they are fired with `startActivity`, and `ActivityNotFoundException` is handled as `unavailable`. Both receivers are `exported="false"`.

## Not in M1 / follow-ups

- An onboarding permission screen (`PermissionRequester`). For now permissions are requested on demand through `PendingAction.Permission`.
- Listing and cancelling reminders: the engine supports `cancel`, but there is no tool for it.
- Notes are stored but there is no UI to view them yet.
