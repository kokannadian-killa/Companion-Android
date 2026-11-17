# :actions: on-device phone actions (M1)

`:actions` implements the nine tools in `ToolNames.ALL` against `:core`'s `CompanionTool` / `ToolResult` / `ToolRegistry`.
`:app` wires them up with `ToolRegistry(ActionTools.all(context))` (or `ActionTools.registry(context)`). `ChatController` dispatches the tools by name.
The arg names match what `:chat`'s `IntentParser` emits and docs/TOOLS.md. `ActionToolsRegistryTest` locks that contract.

## Design

- **JVM-testable.** Tools depend only on small interfaces in `platform/Platform.kt`: `DevicePermissions`, `IntentLauncher` + `IntentSpec`, `AppCatalog` and `ExactAlarmPromptMemory`.
  - The Android implementations are in `platform/AndroidPlatform.kt`. `ActionsGraph` wires them together (manual DI, one per process, also used by the receivers).
  - Unit tests use fakes plus the real `org.json`. No Robolectric.
- **Tools never throw.** Every failure is `ok=false`, with `message` as a short user-facing sentence (<140 chars, so ChatController shows it) and `data` as `{"error": code, "detail": ...}`.
  - Error codes: `invalid_args`, `needs_permission`, `notifications_disabled`, `reminders_channel_disabled`, `settings_unavailable` (chat only: the notification Settings card found no Settings screen to open; see below), `unavailable` (no handler app), `not_installed`, `not_found`, `ambiguous`, `internal`.
- **Lenient args.** Integers may arrive as `5`, `5.0` or `"5"`. A few aliases are accepted for LLM robustness (`message`→`text`, `time`→`at`, `name`/`app`→`app_name`, `minutes`→`start_timer.seconds`×60).
- **Times.** ISO-8601 local date-times (`2026-10-29T18:00`, seconds optional) are read in the device's *current* zone (`DeviceClock`). Offset or zoned forms are also accepted, and a space instead of `T` is tolerated.

## Tools

Approval (see docs/TOOLS.md): **every state-changing tool needs Allow** (`requiresConfirmation = true`); the registry
refuses to run it without a matching, unexpired, single-use `Approval`. "Auto" = the user may turn on "don't ask
again" for that tool (`allowsAutoApprove`, off by default, revocable). Calendar writes and `get_app` can never be auto-approved.

| Tool | Args (required **bold**) | Android API | Permission | Allow | Auto |
|---|---|---|---|---|---|
| `set_reminder` | **text** (≤500), `at` (ISO) *or* `in_minutes` (1..525600), `repeat` (typed rule object, below) | `AlarmManager` exact alarm → `ReminderReceiver` → notification on channel `reminders` | POST_NOTIFICATIONS (33+), SCHEDULE_EXACT_ALARM (31+, optional) | **yes** | opt-in |
| `set_alarm` | **hour** 0–23, **minute** 0–59 (defaults to 0 if omitted), `label` (≤100) | `AlarmClock.ACTION_SET_ALARM`, `EXTRA_SKIP_UI=true` | `com.android.alarm.permission.SET_ALARM` (normal) | **yes** | opt-in |
| `start_timer` | **seconds** 1–86400, `label` | `AlarmClock.ACTION_SET_TIMER`, `EXTRA_LENGTH`, `EXTRA_SKIP_UI=true` | SET_ALARM (normal) | **yes** | opt-in |
| `add_calendar_event` | **title**, **start** (ISO), `end` (default start+1h, must be after start), `location`, `description` | `Intent.ACTION_INSERT` on `content://com.android.calendar/events` (pre-filled editor) | none | **yes** | never |
| `create_note` | **body** (≤5000), `title` | app-private `filesDir/companion_notes.json` | none | **yes** | opt-in |
| `open_app` | **app_name** | `<queries>` MAIN/LAUNCHER + `getLaunchIntentForPackage` | none | **yes** | opt-in |
| `list_notes` | `query` (≤100, case-insensitive substring of title/body), `limit` 1–50 (default 10), `offset` ≥ 0 (default 0; skips that many newest-first matches) | reads `companion_notes.json` | none | no (read-only) | n/a |
| `list_reminders` | none | reads `companion_reminders.json` | none | no (read-only) | n/a |
| `cancel_reminder` | `id` *or* `text` and/or `at` (ISO, matched to the minute), `scope` next/all (default all) | `AlarmManager.cancel` + remove from store (all), or re-arm the following one (next) | none | **yes** | no |
| `edit_reminder` | **id**, `text`, `at` *or* `in_minutes`, `repeat` (rule object, or `null` to stop repeating) | atomic cancel + re-arm (`ReminderEngine.replace`) | none | **yes** | no |
| `delete_note` | **id** (from `list_notes`) | remove from `companion_notes.json` | none | **yes** | never |
| `get_app` | **app_name**, `package` | `ACTION_VIEW` `market://details?id=` → `https://play.google.com/store/apps/details?id=` (or `market://search?q=…&c=apps` → https search), `FLAG_ACTIVITY_NEW_TASK` | none | **yes** | never |

### set_reminder

- **Parsing:** exactly one of `at` / `in_minutes` is allowed. An `at` that passed less than 60 s ago fires in 5 s; an older past time is rejected ("That time has already passed."). Reminders can be at most 1 year ahead.
- **Permission order:** nothing is stored until all of these pass.
  1. API 33+ without POST_NOTIFICATIONS → `needsPermission = "android.permission.POST_NOTIFICATIONS"`.
  2. Notifications switched off in Settings (any API level, 26+) → `data.error = notifications_disabled`, nothing saved, and `needsPermission = "android.settings.APP_NOTIFICATION_SETTINGS"`. That isn't a permission (no manifest entry): no dialog can fix it, so the chat card's button reads "Open settings" and opens `Settings.ACTION_APP_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE`. Coming back with them on re-runs the approved call once; still off ends it with "No worries, I won't do it without permission", and nothing is ever reported as set. The same check (`PermissionStatusHelper.notifications()`, app switch and Reminders channel) drives the onboarding Notifications step, which now also shows below 33 when they're off.
     - Only the **Reminders** channel blocked (`DevicePermissions.reminderChannelEnabled()`, importance NONE) with the app's notifications on → `data.error = reminders_channel_disabled`, nothing saved, `needsPermission = "android.settings.CHANNEL_NOTIFICATION_SETTINGS"`. The card ("Open settings") opens `Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE` and `EXTRA_CHANNEL_ID` (`CompanionPermission.REMINDERS_CHANNEL_ID`), falling back to the app's notification settings, then app details. A channel not created yet counts as enabled. The tool's message is the same text as the card, `PersonaLines.REMINDERS_CHANNEL_OFF`: "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again."
     - If none of those Settings screens opens (each throws `ActivityNotFoundException` or `SecurityException`), the chat records `data.error = settings_unavailable` (`CompanionPermission.SETTINGS_UNAVAILABLE_ERROR`; `ActivityPermissionRequester` returns `PermissionStatus.SETTINGS_UNAVAILABLE`, the card-only path calls `ChatController.onSettingsUnavailable()`), and drops the approval so no 2-minute retry is waiting (on every route). The line follows the route (`SettingsRoute`, an exhaustive `when` in `ChatController.settingsUnavailableLine`):

       | Card value | `SettingsRoute` | Line |
       |---|---|---|
       | `android.settings.APP_NOTIFICATION_SETTINGS` | `APP_NOTIFICATION_SETTINGS` | `PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS` ("…turn on notifications for Companion…") |
       | `android.settings.CHANNEL_NOTIFICATION_SETTINGS` | `CHANNEL_NOTIFICATION_SETTINGS` | `PersonaLines.SETTINGS_COULDNT_OPEN` ("…turn on Reminders for Companion…"), the only route that says Reminders |
       | `android.permission.POST_NOTIFICATIONS` (permanently denied: the requester opens the app's notification settings because the dialog won't show again) | `POST_NOTIFICATIONS_DENIED` | `PersonaLines.SETTINGS_COULDNT_OPEN_NOTIFICATIONS` |
       | `android.permission.SCHEDULE_EXACT_ALARM`, `android.permission.USE_EXACT_ALARM` | `EXACT_ALARMS` | `PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC` ("I couldn't open that Settings page on this phone, so I haven't done it. You can change it in your phone's Settings app, then ask me again.") |
       | `android.permission.READ_CALENDAR`, `android.permission.WRITE_CALENDAR` | `CALENDAR` | `PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC` |
       | any other value (guarded default) | none | `PersonaLines.SETTINGS_COULDNT_OPEN_GENERIC` |

       The notification routes and exact alarms open a Settings fallback chain; calendar doesn't (it only asks with the runtime dialog, and only if the manifest declares the calendar permissions). For exact alarms, `ActivityPermissionRequester` (API 31+, only while not allowed) opens `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` for `package:<this app>`, falling back to the app details screen (`ActivityPermissionRequester.kt:146-148`, `:224-226`). If neither screen opens, the requester ignores that and returns the real state, `DENIED`, never `SETTINGS_UNAVAILABLE`. Exact alarms are optional for set_reminder (step 3), so the call is re-dispatched once and the reminder is set inexact with the "may be up to about an hour late, or later while the phone is asleep" note. So today the requester never reports `SETTINGS_UNAVAILABLE` for exact alarms or calendar. Both are mapped anyway, so that if one ever did, it could never get the Reminders line. On the card-only path, POST_NOTIFICATIONS asks with the dialog, which answers "denied" rather than settings_unavailable. Exact alarms there use the same chain as the requester: `openExactAlarmSettings` tries `exactAlarmSettingsIntents` (the Alarms & reminders page, then app details; `app/…/chat/AndroidPermissions.kt`, called from `ChatScreen.kt`), moving on after `ActivityNotFoundException` or `SecurityException`. If neither opens, the card reports not allowed (`permissionResult(false)`, the same `DENIED`), so set_reminder is set inexact with the usual note, never `settings_unavailable`. Tests: `ExactAlarmCardFallbackTest` (Robolectric, SDK 31 and 34).
     - Half fixed (back from the app's notification settings with the app switch on but the Reminders channel still off): the call is re-dispatched once, returns `reminders_channel_disabled`, and the chat shows the channel card. It never re-dispatches again for the same request, so one request sets at most one reminder.
  3. API 31+ with exact alarms not allowed → `needsPermission = "android.permission.SCHEDULE_EXACT_ALARM"`, **once only** (remembered in prefs `companion_actions/exact_alarm_prompted`). The UI should open `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`. The permission requester falls back to app details, and a phone where neither opens gets `DENIED` (see the note under the `settings_unavailable` table in step 2).
     - Every later call schedules anyway: exact if allowed, otherwise `setAndAllowWhileIdle` (inexact), and the message adds "Without the Alarms & reminders permission it may be up to about an hour late, or later while the phone is asleep…" (Android may defer inexact alarms up to ~1 h on 12+, more in Doze). The app name in that line comes from the launcher label (`@string/app_name`).
     - **Exact alarms are optional for set_reminder** (Android 14+ denies `SCHEDULE_EXACT_ALARM` by default for new installs). When the user says no (Not now on the card, or back from Alarms & reminders with it still off), `ChatController` doesn't answer "Permission denied": it re-dispatches the call once with the same approval (`ChatController.OPTIONAL_PERMISSIONS`, set_reminder → SCHEDULE_EXACT_ALARM only). Since the one ask is spent, the retry schedules inexact and returns ok with the "may be up to about an hour late, or later while the phone is asleep" note. If exact alarms were the second permission in the chain (after notifications), the usual fresh Allow card comes first. Denied notifications still end the call. Tests: `ExactAlarmDenialFlowTest` (real tools + real ChatController, Robolectric SDK 34 and 35, allowed and denied) and `ChatControllerTest`.
     - The ask-once rule keeps declining from making reminders impossible, and stops the retry from asking again.
- **Engine:** the reminder is persisted (`filesDir/companion_reminders.json`, atomic write) *before* the alarm is scheduled.
  - **All or nothing:** if scheduling throws (AlarmManager's per-app limit, a platform SecurityException), `add()` cancels any half-armed alarm, removes the reminder again and the tool answers "I couldn't schedule that reminder, so I didn't save it." `cancel()` removes from the store first, then the alarms; a store failure changes nothing, a stray alarm left by a failed cancel finds no reminder and drops itself. `rescheduleAll()` skips (and logs) one reminder it can't re-arm instead of stopping. Full denial matrix: [TOOL-DENIALS.md](TOOL-DENIALS.md).
  - If `ReminderReceiver` fires more than 60 s early, it re-arms instead of notifying.
  - When it fires, it shows the notification, then removes the reminder (one-shot) or arms the **next occurrence only** before the receiver finishes (exact or inexact, plus the safety net). See *Recurring reminders* below.
  - **Safety net:** when the primary alarm is exact, a second, inexact alarm (`companion-reminder-backup://<id>`, own request code, FLAG_IMMUTABLE) is armed for the same time. Revoking exact-alarm access deletes exact alarms silently; the safety net still fires. Whichever fires first notifies and cancels the other; a late one finds the reminder gone or moved and only re-arms. Each occurrence is shown once. `cancel()` cancels both.
  - **Notification fails** (notifications off / permission revoked / Reminders channel blocked): the reminder is **kept** with `missed=true` and logged, not deleted. It is retried on the next re-arm (below). A repeating one still advances.
  - **Re-arm (`rescheduleAll`)** runs on **every process start** (`ActionsStartup`, a non-exported ContentProvider in :actions, so it covers Force stop + reopen), boot, app update, exact-access change, `TIME_SET` and `TIMEZONE_CHANGED`. It's idempotent (same PendingIntents are replaced). **Past-due behaviour:** anything past due (or missed) fires **once**, 5 s after the re-arm; a repeating reminder then moves to its next future occurrence (missed ones aren't replayed, no burst). If it was more than 90 min late (or flagged missed) the notification says **Missed reminder** "… (was due …)".
  - **Time zones:** one-shots keep their absolute instant (a 3 PM reminder set in Edmonton fires at 3 PM Edmonton time = 5 PM in Toronto). Repeating reminders keep their local time ("daily 8 AM" stays 8 AM in the new zone).
  - `RescheduleReceiver` re-registers everything on `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`, `TIME_SET` and `TIMEZONE_CHANGED`. Reminders that came due while the phone was off fire 5 s later.
- **Exact-alarm access changes** (`ExactAccessWatcher`):
  - **Grant:** the system sends `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` (API 31+, manifest-declared, non-exported receiver). Every stored reminder is re-armed exact, and the ask-once flag is reset, so a later revoke explains itself again (TEST_APK Part 4, steps 49–52 and 56).
  - **Revoke:** Android kills the app and drops its exact alarms without a broadcast. The last known access state is kept in prefs. On the next run (app start, any receiver, the next `set_reminder`) a change is detected and everything is re-armed inexact.
  - **Safety:** `AlarmReminderScheduler` checks `canScheduleExactAlarms()` before `setExactAndAllowWhileIdle`. A `SecurityException` falls back to inexact. Every PendingIntent has `FLAG_IMMUTABLE`. No exception escapes a tool: `ok=false` with `internal`.
- **Success data:** `{"id","text","at" (offset ISO),"at_epoch_ms","repeat" (rule object or null),"repeat_label","exact"}`.

### Recurring reminders

- **`repeat` arg** (set_reminder, edit_reminder): `{"freq":"daily"|"weekdays"|"weekly"|"monthly","interval":N (optional, default 1),"days":["MON",…] (weekly only),"until":"YYYY-MM-DD" (optional, inclusive),"count":1..1000 (optional, total including the first)}`. `interval` = every Nth day / week / month (2 = every other), 1..365 daily, 1..52 weekly, 1..12 monthly, only 1 for weekdays ("Weekday reminders can't skip weeks. …"); other values are `invalid_args` ("How often should it repeat? Use a whole number from 1 to 52 weeks."). It counts from the series anchor (the first occurrence): whole days since the anchor date, whole Monday-to-Sunday weeks since the anchor's week (then the chosen days inside each active week, so "every 2 weeks on Mon, Thu" works), calendar months since the anchor's month. Stored only when above 1; older files without it read as 1. Labels: "every 2 days", "every 2 weeks on Mon", "every 3 months on the 15th"; interval 1 text is unchanged. The model fills it; the tool parses no natural language. Omitted / `null` = one-time. Legacy strings `"none"`, `"daily"`, `"weekly"` are still accepted. Bad input is `invalid_args` with a friendly message ("I can repeat reminders daily, on weekdays, weekly or monthly.", "Days can only be picked for a weekly reminder.", "I couldn't understand the end date. Use a date like 2026-12-31.", "The number of times should be a whole number from 1 to 1000.", …). `until` before the first occurrence or more than 10 years out is rejected. Code: `tools/RepeatArg.kt`.
- **Math** (`reminders/Recurrence.kt`, pure `java.time` in the phone's zone): each occurrence is the anchor's **wall-clock time** on the matching date. DST-safe: a time in the spring gap moves forward that day only (02:30 → 03:30), a time in the fall overlap fires once at the earlier offset. Weekdays = Mon–Fri. Weekly with no `days` = the first reminder's weekday. Monthly on the 29th–31st falls back to the last day of shorter months (Feb 28/29) and returns to the 31st after. If `at` doesn't match the rule (a weekly Mon/Fri asked for on a Thursday), the first reminder is the first matching day on or after it. Note: tzdata 2026e puts Alberta on permanent UTC-6 after 2026-03-08; the math uses whatever rules the phone has, so wall-clock times are right either way.
- **Arming:** only the next occurrence (or a pending snooze, whichever is sooner) is armed, with the same exact/inexact + safety-net rules as one-time reminders. Missed occurrences count toward `count`; when `until`/`count` is used up the reminder is removed after its last notification.
- **Time zones:** a repeating reminder keeps its local time in the new zone; if the current occurrence is already past there, it moves to the following one.
- **Storage** (`companion_reminders.json`): `schema_version: 2`; each reminder has `repeat` as a rule object (omitted when one-time), `anchor` (local date-time of the first occurrence), `occurrence` (1-based index, omitted when 1), `zone`, `snooze_at_epoch_ms`. v1 files (`repeat` a string, no version) load unchanged and are rewritten as v2 on the next write (migration tests in `RecurringRemindersTest`).

### edit_reminder

By `id` (from `list_reminders`). Changes `text`, the time (`at` or `in_minutes`, not both) and/or `repeat`; `"repeat": null` stops repeating (it becomes a one-time reminder at its next time). `requiresConfirmation = true`, never auto-approved. `bindForApproval` resolves the change before the card: unknown id → `not_found`, nothing to change → `no_change`, bad args → `invalid_args`, all without a card. `in_minutes` is bound as an absolute `at`, so a late Allow doesn't shift the time. Changing the time or rule restarts the series (occurrence 1, `count` counts from there) and clears a snooze and the missed flag; a text-only edit keeps everything else. Invoke uses `ReminderEngine.replace(old, new)`: store first, then cancel the old alarms and arm the new ones; any failure restores the old reminder and its alarms (no half-state) and answers "I couldn't change that reminder, so it's unchanged. Please try again." Success data: the new reminder JSON plus `"previous"` and `"exact"`.

### Notification actions: Snooze 10 min, Done

Every reminder notification has two actions, each an explicit `PendingIntent` (FLAG_IMMUTABLE) to the non-exported `ReminderActionReceiver` (`companion-reminder-snooze://<id>`, `companion-reminder-done://<id>`):
- **Snooze 10 min:** a one-off re-show 10 minutes from now under the **same id**. A one-time reminder is re-created (or re-timed) for now+10 min. A repeating one keeps its series and gets `snooze_at_epoch_ms`; the snooze fires once (shown, then cleared) and the regular next occurrence still fires.
- **Done:** dismisses the notification and clears a pending snooze; a repeating reminder keeps its next occurrence.
- **No approval card** for these taps, by design: they are the user's own taps on our own notification, act only on the reminder that notification shows, and can only postpone or dismiss it (nothing new is created, nothing is sent). The chat tools that change reminders still all need Allow.
- **Notification art:** referenced only in `reminders/NotificationIcons.kt` (`SMALL = R.drawable.ic_stat_companion`, `LARGE = R.drawable.ic_notification_large_face`). Swapping the art is a one-line change there.

### Approval summaries

Each gated tool overrides `approvalSummary(argsJson)` with the plain-language line shown on the Allow card
("Quick check before I do that: …? Yes or no.") and used in the expiry line. Quoted user text is whitespace-collapsed
and cut to 60 chars. Unparseable args fall back to a generic line (never throws). Examples:

| Tool | Summary |
|---|---|
| `set_reminder` | `set a reminder "call mom" for 6:00 PM today` / `… in 2 minutes`, plus `, every day` |
| `set_alarm` | `set an alarm for 5:30 PM ("gym")` |
| `start_timer` | `start a 10-minute timer` (a hyphenated singular unit: `1-minute`, `90-second`, `2-hour`; `core/.../text/TimerText.kt`) |
| `add_calendar_event` | `open your calendar with "Dentist" filled in for 3:00 PM tomorrow` (never "add": the calendar app opens pre-filled and the user saves) |
| `create_note` | `save a note "Groceries"` (or the body when there is no title) |
| `open_app` | `open "Spotify"` |
| `cancel_reminder` | `cancel your reminder "call mom" at 6:00 PM today` (resolved from the store when the card is built); repeating: `cancel your repeating reminder "…", all future ones` / scope next: `skip the next one of your reminder "…" (it keeps repeating)` |
| `edit_reminder` | `change your reminder "call mom" at 6:00 PM today → "call mom" for 9:00 AM tomorrow, every day` (old → new) |
| `delete_note` | `delete your note "groceries"` (the title, else the body's first line; resolved when the card is built) |
| `get_app` | `open the Play Store page for "Spotify"` |

### list_notes / list_reminders

Read-only, `requiresConfirmation = false`. `list_notes` returns newest first: `{"notes":[{id,title,body,created_at}],"total":n,"offset":k}`. Settings › Reminders & Notes pages `list_notes` 50 at a time with `offset` (up to 40 pages / 2,000 most recent notes). Past that hard cap the screen says "Showing the 2,000 most recent notes. N older notes aren't shown." (cap is not raised; no load-more)..
`list_reminders` returns soonest first: `{"reminders":[{id,text,at,at_epoch_ms,repeat,repeat_label,snoozed_until_epoch_ms?}]}`
(`at` is the next time; `repeat` the rule object or null; `repeat_label` e.g. "every week on Mon, Fri until Dec 31, 2026").
The `message` is a short spoken summary (e.g. `You have 2 reminders: "call mom" at 6:00 PM today; "stretch" every
weekday, next at 8:00 AM tomorrow`), which ChatController uses as the reply.

### cancel_reminder

Resolves the reminder by `id` if given, else by `text` (case-insensitive substring; an exact text match wins) and/or
`at` (same minute). No match → `not_found`; several → `ambiguous` with `data.candidates`. On success it cancels the
scheduled alarm and removes the stored reminder (`ReminderEngine.cancel`), returning the reminder JSON plus
`"cancelled":true`. `scope` (`"next"` or `"all"`, default `"all"`, anything else → `invalid_args`; both need Allow):
for a repeating reminder `next` skips only the next occurrence and re-arms the one after it atomically
(`ReminderEngine.skipNext`); if that was the last one the reminder is removed. For a one-time reminder both scopes cancel it. Text/time matching runs again at invoke time, so the card names what will actually be cancelled
only if the store didn't change in between; an `id` is stable.

### delete_note

Deletes one note by `id` (as returned by `list_notes`) or by `text` (words from its title or body; several hits narrow
to an exact title / first-line match). `requiresConfirmation = true` and
`allowsAutoApprove = false`, so it always shows a card and "Don't ask again" can never skip it. `bindForApproval`
looks the note up before the card is shown: missing/blank id and text → `invalid_args`. Several matches or none are a
plain **answer**, not an error: ok=true with `{"answered":true,"deleted":false,"match":"several"|"none"}` (plus
`candidates` for several), message `A few notes match: "…"; "…". Which one?` or `I couldn't find that note. It may
already be deleted.`, with no card. On the typed path the registry's `Reject` still reports it as ok=false, so the
chat goes by `answered` and reads the message back as-is (no "couldn't do that" wrapper, no celebrate).
The approval is bound to that id, so an Allow can't be redeemed for another note (`approval_mismatch`). If the note
is gone by the time Allow is tapped (deleted from chat or the screen meanwhile), it gives the same "couldn't find"
answer and deletes nothing. On success it returns the note JSON plus `"deleted":true`; other notes (and unreadable entries) are kept.

## Reminders & Notes screen

Settings → **Reminders & Notes** (`RemindersNotesActivity`, not exported). Lists upcoming reminders (text, when,
an Exact / Inexact badge from the current exact-alarm access, and "Missed" if the last notification couldn't be
shown) and notes (title + one-line preview), each with an empty state. It refreshes when it comes to the front and
on **Refresh**. A repeating reminder shows its rule ("Repeats every weekday") and its next time. **Edit** opens a
dialog (text, next time as `YYYY-MM-DD HH:MM`, repeat: doesn't repeat / every day / weekday / week / month) and
dispatches `edit_reminder` with only the changed fields; **Skip next** (repeating only) dispatches `cancel_reminder`
with `scope:"next"`; **Cancel** / **Delete all** / note **Delete** dispatch `cancel_reminder` (`scope:"all"`) / `delete_note` through the app's one
`ToolRegistry` (`ChatSession.tools`), the same approval path as chat: the registry's `ApprovalRequest` is shown as an
Allow / Not now card on the screen; nothing changes without Allow. The screen runs no timer: it observes the
registry's `pendingRequests` / `expired`, and an unanswered card turns into "expired, nothing changed". Leaving the
screen with a card up denies it.

### add_calendar_event

This tool opens the calendar app's new-event screen pre-filled, so it needs no calendar permission. The user still has to tap **Save**, which is why the success data says `{"opened_editor":true,"saved":false}` and the message says "Tap Save to keep it." Like every state-changing tool it needs Allow, and it can never be auto-approved.

### open_app

- **Matching:** fuzzy matching against launcher apps, ranked: exact label > same ignoring spaces > label prefix > whole word > package segment > word prefix > substring.
  - "the", "my" and "app" are ignored.
  - A few spoken aliases are mapped (browser→Chrome, texts→Messages, email→Gmail, …).
- **Ties** → `ambiguous`, with `data.candidates` listing the matches.
- **No match** → `not_installed`, checked when the card is built (`bindForApproval`), so the user gets one card: get_app's
  "I need Spotify for that. Open its Play Store page?" instead of "Want me to open Spotify?". A curated app
  (`KnownApps`) that is installed but has an unusual launcher label is still opened by its package. Nothing is opened
  without get_app's own Allow.

### get_app

Offers the Play Store page for an app a request needs. It never installs anything.

- **When:** a tool result carries `data.get_app` (the offer args). `open_app` sets it for a missing app (`not_installed`);
  `set_alarm` / `start_timer` (no clock app → Clock) and `add_calendar_event` (no calendar app → Google Calendar) set it
  when the intent has no handler (`unavailable`). `ChatController` then shows the get_app card itself, so it doesn't
  depend on the model calling the tool. Any future intent tool reuses `GetAppTool.missingApp` / `GetAppArgs.noHandler`.
  The card keeps the origin of the call that needed the app: USER for the intent parser's open_app, MODEL when the
  model emitted open_app or get_app (`ChatOriginAiWrittenTest.getAppCardKeepsTheOriginOfTheCallThatNeededIt`).
- **Approval:** `requiresConfirmation`, in `NEVER_AUTO_APPROVE`, avatar ASKING while the card is up (as for every
  pending card). Copy: "I need {App} for that. Open its Play Store page? Tap Allow." with Allow / Not now.
- **Packages:** `KnownApps` maps Spotify, WhatsApp, Google Maps, Gmail, YouTube, Clock, Google Calendar, Google Keep,
  Chrome, Discord, Telegram, Instagram and Netflix, with case-insensitive aliases ("maps", "yt", "insta", "calendar",
  "alarm clock", …). The curated package wins over a passed `package`; a passed one must look like a package id.
  Anything else → Play Store search for the name.
- **On Allow:** `market://details?id=<pkg>`, falling back to `https://play.google.com/store/apps/details?id=<pkg>`; with
  no package, `market://search?q=<name>&c=apps` → `https://play.google.com/store/search?q=<name>&c=apps`. All with
  `FLAG_ACTIVITY_NEW_TASK`. Nothing resolves → `unavailable`. Success data: `app_name`, `package`, `url`, `will_offer_resume`.
- **Resume:** when the offer came from another request, the Allowed get_app remembers it (`for_tool`, `for_args`, app,
  package) in `PrefsPendingResumeStore` (`companion_get_app` prefs, one entry, newest wins, not backed up). Only
  `open_app`, `set_alarm`, `start_timer` and `add_calendar_event` can be resumed. When `MainActivity` or `ChatActivity`
  resumes and the package is installed (`getLaunchIntentForPackage`; for a search, an installed launcher app matching
  the name), Maya says "{App} is installed now. …" with a **new** card for the original request
  (`ToolRegistry.requestApproval`, which asks even if "don't ask again" is on). The entry is cleared when that card is
  shown (`AppResume.clearIfSame`: only if the stored entry is still the one shown, same tool, args and saved time, so a
  newer request remembered while it was up isn't lost), on Not now / no install within **30 minutes** (expiry), and it is never run without that fresh Allow. It is
  not offered while another card is up or a reply is streaming (kept for the next resume).
- **Where the resume is noticed** (`ResumeCoordinator` in `:app`, one per process, deduped):
  - Triggers: `MainActivity` / `ChatActivity` `onResume`; `ProcessLifecycleOwner` `ON_START` (androidx
    `lifecycle-process`: the app came to the foreground through any screen); the home-screen overlay coming back
    visible (home again, unlocked, chat closed, Show); and `ACTION_PACKAGE_ADDED` while the overlay is up (registered
    by `OverlayService` at runtime; only launcher apps are visible to us, which is all we need).
  - **A chat screen in front** → the new approval card right away, then that entry (only) is cleared.
  - **Only the overlay showing** → no card yet. Maya goes to **ASKING** and shows a tappable bubble "{App} is
    installed. Want me to finish what you asked?" for 12 s. Tapping her or the bubble asks for the fresh card
    (`ToolRegistry.requestApproval`) and opens the chat with it showing; the user picks Allow or Not now there (the
    overlay has no approval buttons; cards stay tap-only in the chat). The hint itself never runs anything.
  - Deduped: one check at a time, each entry is hinted on the overlay at most once (after it times out, the chat still
    offers the card the next time it opens), and the card clears the entry, so chat + overlay noticing together show one
    offer. Never while a card is pending or a reply is streaming; a real card coming up drops the hint.
  - The entry still goes on deny (it was cleared when its card was shown), on success, and on the 30-minute expiry.

## Play policy (docs/STORE.md §1)

The merged `:actions` manifest declares only:

- `android.permission.POST_NOTIFICATIONS` (runtime, 33+)
- `android.permission.SCHEDULE_EXACT_ALARM` (special app access, user-granted, 31+; inexact fallback)
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `com.android.alarm.permission.SET_ALARM`
- `<queries>`: `ACTION_MAIN` + `CATEGORY_LAUNCHER` only

It never declares `USE_EXACT_ALARM`, `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES` or an AccessibilityService. `get_app` only opens the Play Store page; the user installs from there. The clock, calendar and Play Store intents need no `<queries>` because they are fired with `startActivity`, and `ActivityNotFoundException` is handled as `unavailable`. Both receivers are `exported="false"`.

## Not in M1 / follow-ups

- An onboarding permission screen (`PermissionRequester`). For now permissions are requested on demand through `PendingAction.Permission`.
- In Reminders & Notes, the edit dialog sets frequency, an interval ("Every [−] 2 [+] weeks": 1–365 days, 1–52 weeks, 1–12 months; hidden for "doesn't repeat" and weekdays), weekly days, until (end date) and count (same `repeat` shape as set_reminder / the chat model). The interval takes digits only, − / + stop at the limits, and Save is off while it isn't a whole number in range. Changing the frequency keeps the number clamped to the new limit (every 30 weeks → every 12 months), or 1 if the field has no number. TalkBack hears the field as "Repeat every 2 weeks" and the 48 dp buttons as "Fewer / More weeks between reminders". The dialog's copy is in `:actions` (`RepeatIntervalCopy` for the interval, `ReminderEditCopy` for the rest; EN + FR pending native review), because `:app` `values-fr` stays crisis-only. TalkBack: the title and the "Repeat" / "On these days" labels are headings, the frequency rows are one radio group of 48 dp rows with a "Selected" / "Not selected" state, and each weekly day chip (a `FlowRow` that wraps) reads its full day name ("Monday") and state, with M3's 48 dp touch target. The rest of the Reminders & Notes screen (headings, buttons, empty states, badges, the Allow / Not now card, the "when" line and the view model's validation messages) is `RemindersScreenCopy` in `:actions`, EN + FR pending native review; the view model hands out `RemindersScreenCopy.Message` (its own `Msg` or a tool's line), never English text. TalkBack there: headings for the title and both sections, 48 dp buttons whose names start with the visible word ("Edit reminder call mom"), badges as plain text (no button role), and the card and message line as polite live regions. On this screen the tools' result lines, the card's request summary and the repeat rule are the tools' typed display text (`ToolResult.display` / `itemDisplay`, `ApprovalRequest.display`: `ToolText`, written by `ToolCopy` in `:actions`, `actions_tool_*`, EN + FR pending native review) for cancel_reminder, edit_reminder, delete_note, list_reminders' repeat rule and the list_* load errors; in English it renders exactly the tools' English. Display text is never sent to the model: tool schemas, args, `message`, `data` and `summary` stay English and byte-for-byte unchanged (`ModelFacingTextGoldenTest`). Still English on a French phone: set_reminder / create_note / clock / calendar / app tools' lines, registry refusals, `repeat` arg errors from `RepeatArg`, and everything the chat shows (it renders `message` / `summary`; a chat-side hook would be needed). The card shows old → new before Allow.
- The chat's offline `IntentParser` doesn't produce `edit_reminder`. Its `set_reminder` repeat rules cover the same intervals as `FallbackIntentParser`: every other / second / third / N days; every other / N weeks on <days>; on <days> every other week; every other <weekday>; fortnightly on <days>. Neither parser does monthly intervals. Phrases that are too vague ("every couple of days", "biweekly", "fortnightly" with no day) fall through to the model instead of becoming a one-off. Alarms and calendar events never take an interval.
