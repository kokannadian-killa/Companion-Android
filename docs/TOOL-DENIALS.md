# Tool denials: what each tool says when it can't do the job

Every on-device tool answers a denial with a `ToolResult` the persona can repeat as-is: `ok=false`, one or two plain
sentences that say what didn't happen and what to do, and `needsPermission` **only** when granting a runtime permission
would fix it (the chat then shows the permission card and retries), or, for notifications switched off in Settings, the
`android.settings.APP_NOTIFICATION_SETTINGS` action (the card's button opens this app's notification settings instead). No tool throws, and set_reminder is all or
nothing: a reminder is never saved without its alarm, or an alarm left without its reminder.

Tests: `ToolDenialsRobolectricTest` (real Android pieces, Robolectric SDK **26, 33, 34, 35**) and `ToolDenialsTest`
(fakes, incl. thrown scheduler/store errors). Notifications off in Settings, end to end through the chat on SDK 26, 30, 33
and 34: `NotificationsOffFlowTest`; onboarding: `OnboardingNotificationsOffTest`. Phone steps: TEST_APK.md Part 6 (steps 63–74), plus Part 4 (steps 49–56) for reminders without exact alarms.

**Applies on:** POST_NOTIFICATIONS is a runtime permission on API 33+ only (always granted below). Exact alarms
(SCHEDULE_EXACT_ALARM) exist on API 31+ and are denied by default for new installs on 34+. Calendar needs no
permission on any level: `add_calendar_event` hands an `ACTION_INSERT` to the calendar app, which saves it.

## Matrix

`—` = the case can't happen for that tool (it needs no permission and uses no notification or alarm).
`error` codes are in `data.error`.

**Card rows** (`needsPermission` set): the chat doesn't show the tool's message. It shows
`PersonaLines.permissionPrompt(needsPermission)` (`chat/…/persona/PersonaLines.kt:259-273`; for
`android.settings.APP_NOTIFICATION_SETTINGS` it returns `NOTIFICATIONS_OFF_PROMPT`, `:32-34`, picked at `:260`, and for
`android.settings.CHANNEL_NOTIFICATION_SETTINGS` it returns `REMINDERS_CHANNEL_OFF`, `:36-42`, picked at `:270`). The
controller puts that prompt on the card (`chat/…/ChatController.kt:687-690`, and `:462-465` for the next permission in a
chain), the card draws it (`app/…/chat/ChatScreen.kt:302`, button **Allow** or **Open settings** at `:323-324`) and voice reads
it (`app/…/chat/ChatVoiceBridge.kt:106`); no second bubble repeats it (`ChatController.kt:574-577`). The tool's message is
kept only in the history the model reads (`ChatController.kt:637`, `:946`). Tapping **Not now** on a required permission
shows `PersonaLines.permissionDenied()` (`PersonaLines.kt:276`, `ChatController.kt:440-443`): "No worries, I won't do it
without permission. You can change that in Settings anytime." Exact alarms are optional, so **Not now** there sets an
inexact reminder (`ChatController.kt:955-965`). Tool messages for these rows (tests check them):
"I need permission to show notifications so your reminder can pop up." (POST_NOTIFICATIONS,
`actions/…/tools/SetReminderTool.kt:188-192`), "Notifications are turned off for this app in Settings…" (`:195-201`),
"Reminder notifications are switched off, so I can't ping you…" (`:205-212`, `reminders_channel_disabled`; the same words as `REMINDERS_CHANNEL_OFF`, pinned by `NotificationsRetryCopyTest`), "Allow alarms & reminders so your
reminder goes off right on time." (`:212-217`).

| Tool | Case | API | Result | What the chat shows (exact text, or start of it) |
|---|---|---|---|---|
| set_reminder | Notifications permission denied up front | 33+ | ok=false, `needsPermission=POST_NOTIFICATIONS`, nothing saved | Card: "I need your okay to send you notifications, so I can actually remind you. Tap Allow on the next screen and I'll finish up." |
| set_reminder | Same, below 33 | 26–32 | ok=true (no runtime permission) | "Reminder set: …" |
| set_reminder | Revoked between Allow and run | 33+ | ok=false, `needsPermission=POST_NOTIFICATIONS`, nothing saved; the same card is re-armed, so granting it and tapping Allow again sets it | as above |
| set_reminder | Revoked mid-session | 33+ | new calls as above; earlier reminders stay armed | as above |
| set_reminder | "Don't ask again" / permanently denied | 33+ | same result every time (the tool can't tell). The app's permission requester sends the user to Settings instead of a system dialog that would no longer show | as above |
| set_reminder | Notifications off for the app in Settings (channel on or off) | all | ok=false, `notifications_disabled`, `needsPermission=android.settings.APP_NOTIFICATION_SETTINGS` (card: "Open settings"), nothing saved | Card: "Notifications are switched off for this app, so your reminder couldn't pop up and I haven't saved it. Tap Open settings and turn them on. If you're back within two minutes of tapping Allow, I'll finish up then; after that, just ask me again." |
| set_reminder | Reminders channel blocked (app's notifications on) | all (26+) | ok=false, `reminders_channel_disabled`, `needsPermission=android.settings.CHANNEL_NOTIFICATION_SETTINGS` (card: "Open settings" opens `ACTION_CHANNEL_NOTIFICATION_SETTINGS` with `EXTRA_APP_PACKAGE` + `EXTRA_CHANNEL_ID=reminders`, falling back to the app's notification settings, then app details), nothing saved. Turning Reminders on and coming back within the 2-minute approval window re-runs it once (set once, never twice) | Card: "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again." (`PersonaLines.REMINDERS_CHANNEL_OFF`, Persona's wording; the tool message says the same) |
| set_reminder | Half fixed: app notifications turned back on in Settings, Reminders channel still off | all (26+) | coming back from the app's notification settings re-runs the call **once**; it returns `reminders_channel_disabled` and the chat moves to the channel card. Still off after that: the plain denial, no further retries | Card: "Reminder notifications are switched off, so I can't ping you. Tap Open settings and turn on Reminders. If you're back within two minutes of tapping Allow, I'll set it then; after that, just ask me again." (`REMINDERS_CHANNEL_OFF`) |
| set_reminder | No Settings screen opens at all (channel page, app notification page and app details all throw `ActivityNotFoundException` / `SecurityException`) | all | ok=false, `settings_unavailable` (`CompanionPermission.SETTINGS_UNAVAILABLE_ERROR`; requester status `PermissionStatus.SETTINGS_UNAVAILABLE`), nothing saved, the approval is dropped so **no** 2-minute retry is waiting | "I couldn't open Settings on this phone, so I haven't set it. You can turn on Reminders for Companion in your phone's Settings, then ask me again." (`PersonaLines.SETTINGS_COULDNT_OPEN`) |
| set_reminder | Exact alarms off (first time) | 31+ | ok=false, `needsPermission=SCHEDULE_EXACT_ALARM` (asked once), nothing saved | Card: "I need your okay to schedule exact alarms, so your reminder fires on time. Tap Allow on the next screen and I'll finish up." |
| set_reminder | Exact alarms off (declined / later calls) | 31+ | ok=true, inexact alarm, `exact=false` | "Reminder set: … Without the Alarms & reminders permission it may be up to about an hour late, or later while the phone is asleep: turn it on for Companion in Settings to make it on time." |
| set_reminder | AlarmManager throws (SecurityException, 500-alarm limit) | all | ok=false, `internal`; reminder rolled back, no alarm | "I couldn't schedule that reminder, so I didn't save it. Please try again." |
| set_reminder (when it fires) | Permission revoked / notifications off / channel blocked by then | all | not shown; kept with `missed=true` and retried on the next re-arm (never deleted unseen) | (no chat message) |
| list_reminders | Any permission denied | all | ok=true: listing needs no permission | "You have 1 reminder: …" |
| list_reminders | Store can't be read | all | ok=false, `internal` | "I couldn't read your reminders." |
| cancel_reminder | Any permission denied | all | ok=true; store entry and both alarms removed | "Cancelled your reminder …" |
| cancel_reminder | Already gone | all | ok=false, `not_found` | "I couldn't find that reminder. It may have already gone off." |
| cancel_reminder | Store write fails | all | ok=false, `internal`; reminder and alarm both kept | "Something went wrong cancelling that reminder." |
| cancel_reminder | Alarm cancel throws | all | ok=true; the stray alarm finds no reminder and drops itself | "Cancelled your reminder …" |
| cancel_reminder (scope next) | Bad scope | all | ok=false, `invalid_args`, no card | "Should I skip just the next one or cancel them all?" |
| cancel_reminder (scope next) | Re-arming the following one throws | all | ok=false, `internal`; the old occurrence and its alarms restored | "Something went wrong cancelling that reminder." |
| cancel_reminder (scope next) | That was the last one (until / count) | all | ok=true; reminder removed | "Skipped the next one. That was the last one, so the reminder is now cancelled." |
| set_reminder / edit_reminder | Bad `repeat` (unknown freq, days on non-weekly, bad until / count, until before the first one) | all | ok=false, `invalid_args`, no card, nothing saved | e.g. "I can repeat reminders daily, on weekdays, weekly or monthly." |
| edit_reminder | Any permission denied | all | edits run; a fire-time denial is handled as for set_reminder (kept, `missed=true`) | "Changed your reminder to …" |
| edit_reminder | Unknown id / nothing to change | all | ok=false, `not_found` / `no_change`, no card | "I couldn't find that reminder. It may have already gone off." |
| edit_reminder | Re-arm throws or store write fails | all | ok=false, `internal`; the old reminder and its alarms restored (no half-state) | "I couldn't change that reminder, so it's unchanged. Please try again." |
| edit_reminder | Reminder gone between card and Allow | all | ok=false, `not_found`; nothing changed | "I couldn't find that reminder. It may have already gone off." |
| Snooze 10 min / Done (notification) | No approval card by design (user's own tap on our notification) | all | snooze re-arms the same id for now+10 min; done dismisses and clears a snooze; a failure leaves the reminder as it was | (no chat message) |
| Snooze 10 min (when it fires) | Notifications off / permission revoked by then | all | as set_reminder: kept with `missed=true`, retried on the next re-arm | (no chat message) |
| set_alarm | No clock app | all | ok=false, `unavailable` + get_app offer (curated Clock) | "I couldn't find a clock app that can set alarms." |
| set_alarm | SecurityException / other platform error | all | ok=false, `internal` | "The clock app didn't accept that alarm, so no alarm was set. You can set it in the Clock app." |
| set_alarm | Exact alarms off / notifications off | all | — (the clock app owns the alarm) | |
| start_timer | Notifications off | all | — (the clock app posts the timer notification) | |
| start_timer | No clock app | all | ok=false, `unavailable` + get_app offer | "I couldn't find a clock app that can run timers." |
| start_timer | SecurityException / other platform error | all | ok=false, `internal` | "The clock app didn't accept that timer, so no timer is running. You can start it in the Clock app." |
| add_calendar_event | Calendar permission denied | all | — (no permission used; ok=true when a calendar app opens) | "Opened your calendar with … Tap Save to keep it." |
| add_calendar_event | No calendar app | all | ok=false, `unavailable` + get_app offer (curated Calendar) | "I couldn't find a calendar app on this phone." |
| add_calendar_event | SecurityException / other platform error | all | ok=false, `internal` | "The calendar app didn't open, so nothing was added. You can add the event in your calendar app." |
| open_app | App not installed | all | ok=false + get_app offer when it's a known app | "Spotify isn't installed." |
| open_app | ActivityNotFoundException (e.g. uninstalled mid-launch) / no launch intent | all | ok=false, `unavailable` | "Spotify can't be opened from here." |
| open_app | SecurityException / other platform error | all | ok=false, `internal` | "Spotify didn't open. Try opening it from your home screen." |
| get_app | No Play Store and no browser | all | ok=false, `unavailable`, `play_store_opened=false` | "I couldn't open the Play Store on this phone." |
| get_app | SecurityException on every store link | all | same as above | same as above |
| create_note / list_notes / delete_note | Any permission denied | all | — (app-private file, no permission) | |
| create_note | Store write fails | all | ok=false, `internal` | "Something went wrong saving that note." |
| list_notes | Store read fails | all | ok=false, `internal` | "I couldn't read your notes." |
| delete_note | Already gone | all | ok=false, `not_found` | "I couldn't find that note. It may already be deleted." |
| delete_note | Store write fails | all | ok=false, `internal` | "Something went wrong deleting that note." |

## Screen text in English and French (feature/action-failure-paths)

Every denial above that isn't a plain success also carries `ToolResult.display`: a `ToolText` line that
`ToolCopy` writes in the device language (`actions_tool_*` in `actions/src/main/res/values` and `values-fr`). In
English it is the tool's message word for word; the model still gets only the English `message` / `data`, unchanged
(`ModelFacingTextGoldenTest`). Tests: `ActionFailurePathsTest` (one per path, EN + fr-CA + fr-FR) and `ToolCopyTest`
(no English left in any French line, French spacing).

| Path | `ToolText` | French |
|---|---|---|
| set_reminder: notifications permission denied | `Line(NOTIFICATIONS_PERMISSION)` | « J'ai besoin de ta permission pour afficher des notifications, sinon ton rappel ne pourra pas s'afficher. » |
| set_reminder: notifications off in Settings | `Line(NOTIFICATIONS_OFF)` | « Les notifications sont désactivées pour cette appli dans les Paramètres, … Rien n'a été enregistré. » |
| set_reminder: Reminders channel off | `Line(REMINDERS_CHANNEL_OFF)` | « Les rappels sont désactivés. Touche Ouvrir les paramètres et active Rappels. Si tu reviens d'ici deux minutes après avoir autorisé, je le crée. Sinon, redemande-moi. » (≤ 170 characters for the 264 dp prompt; « Rappels » is the French channel name, `actions_reminder_channel_name`) |
| set_reminder: exact alarms off (first ask) | `Line(EXACT_ALARMS_ASK)` | « Autorise les alarmes et rappels pour que ton rappel sonne pile à l'heure. » |
| set_reminder: AlarmManager throws | `Line(SCHEDULE_FAILED)` | « Je n'ai pas pu programmer ce rappel, donc je ne l'ai pas enregistré. Réessaie. » |
| set_reminder: time already passed (beyond the 1-minute grace) | `Line(TIME_PASSED)` | « Cette heure est déjà passée. » |
| set_alarm / start_timer: no clock app | `Line(NO_ALARM_APP)` / `Line(NO_TIMER_APP)` | « Je n'ai pas trouvé d'appli Horloge qui peut régler des alarmes. » / « … lancer des minuteries. » |
| set_alarm / start_timer: clock app refused | `Line(ALARM_NOT_ACCEPTED)` / `Line(TIMER_NOT_ACCEPTED)` | « L'appli Horloge n'a pas accepté cette alarme, … » |
| add_calendar_event: no calendar app / didn't open | `Line(NO_CALENDAR_APP)` / `Line(CALENDAR_DIDNT_OPEN)` | « Je n'ai pas trouvé d'appli de calendrier sur ce téléphone. » / « L'appli de calendrier ne s'est pas ouverte, donc rien n'a été ajouté. … » |
| open_app: not installed / no launch intent / threw | `AppFailure(NOT_INSTALLED / CANT_OPEN / DIDNT_OPEN, label)` | « L'appli Spotify n'est pas installée. » / « … ne peut pas être ouverte d'ici. » / « … ne s'est pas ouverte. Essaie de l'ouvrir depuis ton écran d'accueil. » |
| open_app: several apps match | `AppsMatch(labels)` | « J'en ai trouvé plusieurs : Notes, Notes Pro. Laquelle ? » |
| get_app: no store and no browser | `Line(STORE_UNAVAILABLE)` | « Je n'ai pas pu ouvrir le Play Store sur ce téléphone. » |
| set_reminder: success (exact / inexact) | `ReminderSet(text, at, rule?, now, zone, inexactAppName?)` | « Rappel créé : « appeler maman » demain à 08:00[, chaque jour]. » + inexact: « Sans l'autorisation Alarmes et rappels, il peut avoir jusqu'à environ une heure de retard, ou plus quand le téléphone est en veille : active-la pour Companion dans les Paramètres pour qu'il sonne à l'heure. » |
| create_note: store write fails | `Line(SAVE_NOTE_FAILED)` | « Un problème est survenu pendant l'enregistrement de cette note. » |

Not covered here: the chat bubble still writes the English `message` (through `PersonaLines.failure`); showing
`ToolCopy.result` there is a chat-side change (Persona). The card's buttons ("Allow" / "Open settings" / "Not now",
`app` module `approval_*`) have no French resources yet, so a French phone still shows "Open settings" on the card.

## Platform calls that can throw, and where they're caught

- `startActivity` (alarm, timer, calendar, get_app, open_app): `AndroidIntentLauncher` / `AndroidAppCatalog` map
  `ActivityNotFoundException` → NO_HANDLER and `SecurityException` / other `RuntimeException` → FAILED.
- `getLaunchIntentForPackage` (open_app): caught, treated as NO_HANDLER.
- `areNotificationsEnabled`, `checkSelfPermission`, `canScheduleExactAlarms`, `getNotificationChannel`:
  wrapped in `AndroidDevicePermissions`. On error: notifications and channel count as enabled (the notifier still
  re-checks when it fires), POST_NOTIFICATIONS counts as not granted (the user is asked), exact alarms count as off
  (inexact is used).
- `setExactAndAllowWhileIdle`: `SecurityException` falls back to inexact; anything else from `setAndAllowWhileIdle`
  goes up to `ReminderEngine.add`, which rolls back.
- `NotificationManagerCompat.notify`: `SecurityException` → not shown → kept as missed.

## Device-only risks (not covered by Robolectric)

- OEM clock or calendar apps that accept the intent but ignore `EXTRA_SKIP_UI` or the extras: we report success
  because the app opened, not because it saved.
- Real "don't ask again": only a device shows whether the requester's Settings fallback appears; Robolectric can't
  model `shouldShowRequestPermissionRationale` history.
- Blocking the Reminders channel in Settings on Android 8–12, and OEM skins that hide channel settings.
- AlarmManager's per-app alarm limit (500) and OEM battery savers that drop inexact alarms.
