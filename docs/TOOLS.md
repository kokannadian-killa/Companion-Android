# Tool layer (chat → on-device action)

The chat engine never touches Android APIs directly. It sees a list of **tools** defined by a small
contract in `:core` (`com.kokannadian.companion.core.tools`). Feature modules (mainly `:actions`)
implement tools; `:app` registers them in a `ToolRegistry` and hands it to the chat engine.

```
user text ─▶ ChatEngine (:chat) ─▶ LlmBackend ─▶ ToolCall(name, argsJson)
                                         │
                       ToolRegistry.dispatch(name, argsJson) (:core)
                                         │
                       CompanionTool.invoke(argsJson) (:actions) ─▶ Android APIs
                                         │
                                     ToolResult ─▶ persona confirms to the user
```

## Contract (`:core`)

```kotlin
interface CompanionTool {
    val name: String                    // snake_case, e.g. "set_reminder"
    val description: String             // when the model should use it
    val parametersJsonSchema: String    // JSON Schema (type "object") for argsJson
    val requiresConfirmation: Boolean get() = true      // safe default: needs Allow
    val allowsAutoApprove: Boolean get() = false        // may the user pick "don't ask again"?
    fun approvalSummary(argsJson: String): String = "use $name" // plain-language Allow-card line
    suspend fun invoke(argsJson: String): ToolResult   // must not throw; return ok=false
}

data class ToolResult(
    val ok: Boolean,
    val message: String,                // short, human-readable; persona paraphrases it
    val data: String? = null,           // optional JSON payload (ids, resolved times...)
    val needsPermission: String? = null, // Android permission the user must grant first
    val approvalRequest: ApprovalRequest? = null, // set when dispatch is waiting for Allow
) // + helpers: ToolResult.success(msg, data), .failure(msg), .permissionRequired(perm, msg)

class ToolRegistry(
    tools: Iterable<CompanionTool> = emptyList(),
    clock: () -> Long = System::currentTimeMillis,
    autoApprove: AutoApproveStore = InMemoryAutoApproveStore(),
) {
    fun register(tool: CompanionTool)   // rejects duplicates / non-snake_case names
    fun get(name: String): CompanionTool?
    fun all(): List<CompanionTool>
    suspend fun dispatch(name: String, argsJson: String, approval: Approval? = null): ToolResult
    fun approve(requestId: String): Approval?   // only call from an explicit user act on the visible card
    fun deny(requestId: String): Boolean
    fun canAutoApprove(name: String): Boolean
    fun setAutoApprove(name: String, enabled: Boolean): Boolean // false if not allowed for that tool
    fun requestApproval(name: String, argsJson: String): ToolResult // always a new card, even with auto-approve on
}

data class ApprovalRequest(id, tool, argsJson, summary, createdAtMillis, expiresAtMillis /* +2 min, monotonic clock */)

object ToolNames {
    SET_REMINDER, SET_ALARM, START_TIMER, ADD_CALENDAR_EVENT, CREATE_NOTE, OPEN_APP,
    LIST_NOTES, LIST_REMINDERS, CANCEL_REMINDER, GET_APP; ALL
    NEVER_AUTO_APPROVE = { add_calendar_event, dial, download_file, get_app }
}
```

### `requiresConfirmation` and the approval gate (enforced in `ToolRegistry`)
Defaults to **`true`**. Only purely read-only tools may override it to `false`. For a gated tool,
`dispatch(name, args)` without an approval does **not** run the tool: it returns `ok=false`,
`data={"error":"needs_approval","request_id","summary"}` and `approvalRequest` (exact args, `approvalSummary`,
2-minute expiry). The UI shows the summary on a card; only an explicit Allow (tap, or typed/spoken "yes" while that
card is shown) calls `approve(request.id)` and re-dispatches with the returned `Approval`. The card's buttons are
**Allow** / **Not now** (`@string/approval_allow` / `@string/approval_not_now`); Not now is the deny path.
In the chat the companion's ask ("Want me to start a 10-minute timer? Tap Allow.") is shown **only on the card**, not
also as a chat bubble (`ChatController` `Draft.onCard`); it is still kept in the model's history, and voice still
speaks it once (`ChatVoiceBridge`, `PushToTalkSession`). A reply that differs from the card text stays a bubble.

- An `Approval` is single-use and bound to the request id **and** the exact `argsJson` string; other args or another
  tool → `approval_mismatch` (the request is burned). Only the registry can mint one.
- After 2 minutes the request counts as denied: `approval_expired`, and the message is a line Maya can say.
  - The 2 minutes run on a **monotonic** clock (`MonotonicClock` on the JVM, `SystemClock.elapsedRealtime` in the app,
    passed to both `ToolRegistry` and `ChatController`), so changing the phone's time can't stretch or cut it.
  - **The registry owns expiry.** `ToolRegistry(expiryScope = …)` runs the timer for each pending request on its
    monotonic clock and drops it from `pendingRequests` at `expiresAtMillis`; hosts don't run timers. Hosts only
    observe: `ChatController` collects `pendingRequests` so the card disappears and Maya says it expired with no tap,
    and the home-screen overlay collects it to show ASKING.
- "No" / dismissing the card → `deny(request.id)`.
- If an approved call returns `needsPermission`, the same request is re-armed **once** so the UI can retry after the
  permission grant without asking again. The retry needs the **identical** args and must happen inside the **original**
  2-minute window (no fresh window); otherwise the user gets a new card.
- Tools may bind the approval to a resolved target (`bindForApproval`): `cancel_reminder` resolves its query to one
  reminder id before the card is shown, so the card names that reminder and only that id can be cancelled. No match or
  several matches → answered without a card.
  `delete_note` does the same for one note, by `id` or by `text` from its title or body (K6: "delete my note about
  groceries" typed in the chat); several matches or none are a plain answer (`"answered":true`, nothing deleted) with no card, read back as-is. `edit_reminder` binds the resolved change (absolute time, only the
  changed fields) and its card shows old → new; unknown id or nothing to change → answered without a card.
- "Don't ask again": per tool, off by default, revocable (`setAutoApprove`). Kept **in memory only** for now (`InMemoryAutoApproveStore`): it resets when the app restarts. Only tools with
  `allowsAutoApprove = true` qualify, and never `ToolNames.NEVER_AUTO_APPROVE` (downloads, dialing calls, calendar
  writes, get_app), whatever the store says.
- `requestApproval(name, args)` always creates a card, even for a tool with "don't ask again" on. get_app's resume
  uses it so a request interrupted by a missing app never runs without a fresh Allow.
- Every gated tool should override `approvalSummary` with what will happen, in plain words, naming the user's own
  text/time (see docs/actions-spec.md). It must not throw.

### `needsPermission`
When a tool cannot run because an Android runtime permission (or special access) is missing, it returns
`ToolResult.permissionRequired("android.permission.POST_NOTIFICATIONS", "I need notification permission to remind you.")`
(`ok = false`). The UI requests that permission (or opens the relevant settings screen for special access such as
`android.permission.SCHEDULE_EXACT_ALARM`) and, if granted, re-dispatches the same call once. Tools must check
permissions themselves and never crash with a `SecurityException`.

### Rules for tool authors
- `invoke` is idempotent where possible, runs off the main thread (use `withContext(Dispatchers.IO)` as needed), and never throws.
- Parse `argsJson` defensively (`org.json` is available in Android modules); invalid args → `ok=false` with a message that tells the model what was wrong.
- Times are ISO-8601 **local** date-times (`2026-10-25T17:00`) interpreted in the device time zone; the result `data` echoes the resolved absolute time.
- Never report success unless the action really happened.
- Each tool gets unit tests for argument parsing and its failure paths.

## Planned tools

| name | args (JSON) | Android mechanism | confirm? | permissions |
|---|---|---|---|---|
| `set_reminder` | `text`, `at` / `in_minutes`, `repeat?` (`{"freq":"daily"\|"weekdays"\|"weekly"\|"monthly","interval"?,"days"?,"until"?,"count"?}`) | AlarmManager alarm for the next occurrence only (exact if allowed, else inexact: may be up to about an hour late, or later while the phone is asleep) + an inexact safety-net alarm → notification with Snooze 10 min / Done; re-armed on every process start, boot, update, time/zone change | **yes** | POST_NOTIFICATIONS (33+), SCHEDULE_EXACT_ALARM (31+, optional). **Never** USE_EXACT_ALARM |
| `set_alarm` | `hour`, `minute`, `label?` | `AlarmClock.ACTION_SET_ALARM` (with `EXTRA_SKIP_UI`) | **yes** | com.android.alarm.permission.SET_ALARM (normal) |
| `start_timer` | `seconds`, `label?` | `AlarmClock.ACTION_SET_TIMER` | **yes** | com.android.alarm.permission.SET_ALARM (normal) |
| `add_calendar_event` | `title`, `start`, `end?`, `location?` | `ACTION_INSERT` intent only: the calendar app opens prefilled and the user saves it there | **yes** | none (no calendar permission is declared) |
| `create_note` | `title?`, `body` | Local on-device store (Room or JSON file) in app storage | **yes** | none |
| `open_app` | `app_name` | PackageManager launcher query, fuzzy label match, `getLaunchIntentForPackage` | **yes** | `<queries>` for LAUNCHER intent in manifest |
| `get_app` | `app_name`, `package?` | `ACTION_VIEW` on the Play Store page (`market://` → https), or a Play search; offered when another tool needs a missing app, with a resume card once it's installed | **yes**, never auto | none. Never `REQUEST_INSTALL_PACKAGES` / `QUERY_ALL_PACKAGES` |

All of these are implemented in `:actions` (`ActionTools.all(context)`), plus `list_notes`, `list_reminders`
(read-only; shows each repeat rule and next time), `cancel_reminder` (needs Allow; `scope` `"next"` skips one
occurrence of a repeating reminder, `"all"` (default) cancels it), `edit_reminder` (by id: `text`, `at` / `in_minutes`,
`repeat` or `repeat: null` to stop repeating; needs Allow, the card shows old → new; atomic cancel + re-arm) and
`delete_note` (by id or by `text`, needs Allow, never auto-approved; the card names the note). The notification's Snooze 10 min
and Done buttons need no card: they are the user's own taps on our own notification (see docs/actions-spec.md). The Settings → Reminders & Notes screen uses the same tools and the same approval cards. See
docs/actions-spec.md.
