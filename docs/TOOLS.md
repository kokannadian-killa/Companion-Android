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
    val requiresConfirmation: Boolean get() = false
    suspend fun invoke(argsJson: String): ToolResult   // must not throw; return ok=false
}

data class ToolResult(
    val ok: Boolean,
    val message: String,                // short, human-readable; persona paraphrases it
    val data: String? = null,           // optional JSON payload (ids, resolved times...)
    val needsPermission: String? = null // Android permission the user must grant first
) // + helpers: ToolResult.success(msg, data), .failure(msg), .permissionRequired(perm, msg)

class ToolRegistry(tools: Iterable<CompanionTool> = emptyList()) {
    fun register(tool: CompanionTool)   // rejects duplicates / non-snake_case names
    fun get(name: String): CompanionTool?
    fun all(): List<CompanionTool>
    suspend fun dispatch(name: String, argsJson: String): ToolResult // unknown tool / exception → ok=false
}

object ToolNames { SET_REMINDER, SET_ALARM, START_TIMER, ADD_CALENDAR_EVENT, CREATE_NOTE, OPEN_APP; ALL }
```

### `requiresConfirmation`
When `true`, the UI (`:app`) must show the user exactly what will happen (tool + resolved arguments,
in plain language) and get an explicit "yes" **before** calling `invoke`. A "no" returns
`ToolResult.failure("User cancelled")` to the chat engine. Use it for actions that write to shared/user data
or are hard to undo (e.g. `add_calendar_event`). Defaults to `false`.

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
| `set_reminder` | `text`, `at` (ISO local) | AlarmManager exact alarm → notification; reschedule on BOOT_COMPLETED | no | POST_NOTIFICATIONS (33+), SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM |
| `set_alarm` | `hour`, `minute`, `label?` | `AlarmClock.ACTION_SET_ALARM` (with `EXTRA_SKIP_UI`) | no | com.android.alarm.permission.SET_ALARM (normal) |
| `start_timer` | `seconds`, `label?` | `AlarmClock.ACTION_SET_TIMER` | no | com.android.alarm.permission.SET_ALARM (normal) |
| `add_calendar_event` | `title`, `start`, `end?`, `location?` | `CalendarContract` insert (direct with WRITE_CALENDAR, else `ACTION_INSERT` intent) | **yes** | READ/WRITE_CALENDAR (direct insert only) |
| `create_note` | `title?`, `body` | Local on-device store (Room or JSON file) in app storage | no | none |
| `open_app` | `app_name` | PackageManager launcher query, fuzzy label match, `getLaunchIntentForPackage` | no | `<queries>` for LAUNCHER intent in manifest |

M0 status: all six exist in `:actions` (`ActionTools.all(context)`) as compiling stubs returning `ok=false`.
