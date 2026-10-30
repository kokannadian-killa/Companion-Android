# Overlay, approvals and expanded actions (design)

Status: **Part 1 (overlay) built in the PR "Floating Maya overlay (opt-in) + voice hook"; Part 2 (approval gate) shipped in #27/#43; Part 3 partly shipped; Part 4 deferred.** Branch `feature/overlay-and-approvals`, based on `main` @ `7c738c5`.
Owner: Android Actions. Reviewers: Lead (all of it, and the `:core` change in Part 2 first), Persona & Chat (Part 2),
Art & Branding (Part 1 poses).

This doc follows the lead's Play-safe defaults in [`docs/STORE.md` §1.1 and §1.4](STORE.md) until Ko decides otherwise:

| Default (lead, from STORE.md) | Where it shows up here |
|---|---|
| Overlay is **opt-in and OFF by default** | Part 1 §1.2 |
| Overlay runs in a `specialUse` FGS with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` | Part 1 §1.3 |
| Easy to dismiss; never covers system dialogs (or the keyboard) | Part 1 §1.5, §1.6 |
| Actions only through **intents**, only **after an approval card** | Parts 2 and 3 |
| **AccessibilityService is OUT** for now | Part 4 (deferred, needs Ko's and the lead's sign-off) |
| `open_app` uses `<queries>` for `ACTION_MAIN`/`CATEGORY_LAUNCHER`, never `QUERY_ALL_PACKAGES` | Part 3 |
| Reminders use `SCHEDULE_EXACT_ALARM` with an inexact fallback, never `USE_EXACT_ALARM` | Part 3, Part 5 |
| No `REQUEST_INSTALL_PACKAGES`; a missing app opens its Play Store page | Part 3 §3.3 |

The name used below is **Maya** (the avatar). The app's working name is still `APP_NAME = "Companion"` in
`OnboardingContent.kt`; user-facing copy below says "Maya" and will move to `strings.xml` with the rest.

## What is on main today (what this design has to fit)

- `:core` `CompanionTool` (`name`, `description`, `parametersJsonSchema`, `requiresConfirmation` **default `false`**,
  `suspend invoke(argsJson): ToolResult`), `ToolResult(ok, message, data?, needsPermission?)`, `ToolNames` (six M1 tools),
  `ToolRegistry` (`register/get/all/dispatch`; `dispatch` runs **any** tool with no approval check).
- `:chat` `ChatController` already has `PendingAction.Confirm` / `PendingAction.Permission` in `ChatUiState.pending`,
  `respondToConfirmation(accept)` and `onPermissionResult(granted)`. `runTool()` asks for confirmation only when
  `tool.requiresConfirmation` is true. **A typed "yes"/"ok"/"sure" also confirms** (`send()` → `yesNo(text)`), and any
  other typed message silently cancels the pending action. There is no timeout.
- `PersonaLines.confirmPrompt(tool, args)` builds the prompt text ("Quick check before I do that: …? Yes or no.").
- `:app` `MainActivity` still drives `SimpleChatEngine`, not `ChatController`, and has no UI for `pending`. The
  `:actions` reminders PR (another job, `feature/actions-reminders`) is expected to wire `ChatController` in; Part 2's UI
  builds on that, so it lands after it.
- `:actions` `ActionTools.all(context)` returns six stubs (only `add_calendar_event` has `requiresConfirmation = true`).
- `:avatar` `AvatarView` is a Compose sprite-strip player (384×512 frames, 6–12 fps, one strip decoded at a time,
  about 9 MB each). `AvatarState` in `:core` has `IDLE, LISTENING, THINKING, TALKING, HAPPY, CONFUSED, CELEBRATE,
  CONCERNED, SLEEPY, WAVE`. No walk/sit/stand art exists on any branch yet.
- Onboarding (`OnboardingContent.kt`) has Hello / Abilities / Privacy / Permissions pages with `PermissionExplainer`
  cards driven by `CompanionPermission` (NOTIFICATIONS, EXACT_ALARMS, CALENDAR) and a `PermissionRequester` stub.
- `:app` manifest: one activity, no services, no permissions. `:chat` manifest: `INTERNET` (model and voice downloads; LISTING.md §2 "Every network use").
- Lint (from the qa-lint PR) treats `ExportedService`, `ExportedReceiver`, `UnsafeImplicitIntentLaunch`,
  `QueryAllPackagesPermission`, `UnspecifiedRegisterReceiverFlag`, `NotificationPermission`, `ScheduleExactAlarm`,
  `ExactAlarm`, `NewApi`, `InlinedApi`, `MissingPermission` as **errors**. Everything below is written to pass those.

---

## Part 1: Floating avatar overlay

### 1.1 What the user sees
Maya, about 96 dp tall, walks slowly along the bottom of the screen above the navigation bar, stops, stands, sits
and idles. She can be dragged. Tapping her opens the chat. Double-tapping her opens a small menu: **Hide**, **Stop Maya**,
**Open chat**. Long-pressing her (450 ms) is push-to-talk only: it opens the app's push-to-talk activity
(`OverlayHooks.ACTION_PUSH_TO_TALK`, owned by Companion Voice; `OverlayHooks.voice` gets start/end/cancel for mood), and
does nothing while an approval card is pending. Dragging her onto a "×" target that appears at the bottom centre while dragging also stops her
(the familiar chat-head gesture). A low-importance ongoing notification "Maya is on your screen" carries
**Hide/Show** and **Stop** actions.

### 1.2 Opt-in, off by default (STORE.md §1.4.1)
- The overlay is **never** started automatically: not on install, not on onboarding completion, not on boot.
- Entry point: a new optional onboarding page **"Maya on your home screen"** (after Permissions, skippable, default
  answer "Not now"), plus a **Settings → "Show Maya over other apps"** switch in the app (default off).
- Explainer copy (draft): *"Want me to hang out on your home screen? I'll walk along the bottom, and you can tap me to
  chat. Android calls this 'Display over other apps'. You can hide or stop me any time from my notification or by
  double-tapping me."* Buttons: **Turn on** / **Not now**.
- **Turn on** → `Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))`. On Android 11+
  the system ignores the package URI and opens the "Display over other apps" list, so the explainer also says
  *"Find Companion in the list and switch it on."* On return (`onResume`) check `Settings.canDrawOverlays(context)`;
  only if true, and only from that user tap, start the service. If false, show "No problem, you can turn it on later"
  and leave the switch off.
- Add `CompanionPermission.OVERLAY(listOf("android.permission.SYSTEM_ALERT_WINDOW"))` so the overlay explainer reuses
  the `PermissionExplainer`/`PermissionRequester` path. This is a small `:core` enum addition (flag to lead, see Part 2's
  `:core` PR; can ride along with it).
- Android 13+: the FGS notification needs `POST_NOTIFICATIONS`. The overlay still works without it, but then the
  Hide/Stop notification is not visible, so the explainer requests notifications first if they are missing, and the
  double-tap menu and in-app switch remain the always-available off switches.

### 1.3 Foreground service (Android 14+ `specialUse`)
`OverlayService` in `:app` (package `com.kokannadian.companion.app.overlay`), `exported="false"`.

```xml
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />

<service
    android:name=".app.overlay.OverlayService"
    android:exported="false"
    android:foregroundServiceType="specialUse">
    <property
        android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
        android:value="floating_companion_overlay: User-enabled on-screen companion character. Only while the user has switched on 'Show Maya over other apps', the service keeps a small animated avatar window (TYPE_APPLICATION_OVERLAY, granted through the system 'Display over other apps' setting) visible over the home screen; tapping it opens the app's chat. No other foreground service type fits a user-visible overlay. The service is started only from a user tap, is never started at boot, shows an ongoing notification with Hide and Stop actions, pauses all drawing while the screen is off or locked, and stops as soon as the user stops it." />
</service>
```

**Subtype string:** `floating_companion_overlay`.
**Justification (for Play Console › App content › Foreground services, and the demo video):** the overlay is a
user-perceptible, user-initiated, user-stoppable UI that must keep a window attached while the app's activity is not in
the foreground. None of the defined types (`dataSync`, `mediaPlayback`, `location`, `shortService`, …) describes it
([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types): `specialUse` "covers any
valid foreground service use cases that aren't covered by the other foreground service types"; values "are reviewed when
you submit your app in the Google Play Console"). STORE.md §1.1 flags that a permanently-on overlay "pushes against"
Play's "runs only for as long as necessary" FGS rule, so the design keeps it tightly user-controlled (opt-in, Hide
removes the window and stops ticking, Stop ends the service). **Fallback if Play rejects `specialUse`** (STORE.md §1.4.1):
ship with the overlay compiled out of the Play flavor; Maya lives in the app and uses notifications.

Start/stop:
- Start only via `ContextCompat.startForegroundService()` from the in-app switch / explainer tap (app is in the
  foreground, so no background-start restriction applies). `startForeground(id, notif,
  ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` on API 34+ (`ServiceCompat.startForeground` for older).
- `onStartCommand` returns **`START_NOT_STICKY`**: if the system kills the process, Maya does not come back on her own
  (avoids Android 12+/15 background FGS-start rules, and matches "user-initiated"). The app re-offers her next launch
  if the switch is still on (open question Q4).
- No `BOOT_COMPLETED` start. No wakelocks (`WAKE_LOCK` is not requested).
- Notification channel `maya_overlay`, `IMPORTANCE_LOW` (no sound/vibration), small icon `ic_stat_companion` (already in
  `:actions` res from the notification-art PR), content tap → `MainActivity`, actions **Hide**/**Show** and **Stop**
  (explicit `PendingIntent.getService(..., FLAG_IMMUTABLE)` to the non-exported service). On Android 14+ users can swipe
  FGS notifications away; that does not stop Maya, and the double-tap menu still offers Stop.

### 1.4 Window
```kotlin
WindowManager.LayoutParams(
    WRAP_CONTENT, WRAP_CONTENT,
    TYPE_APPLICATION_OVERLAY,                       // API 26+, the only overlay type allowed for apps
    FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCH_MODAL or FLAG_LAYOUT_NO_LIMITS,
    PixelFormat.TRANSLUCENT,
).apply { gravity = Gravity.TOP or Gravity.START; x = ..; y = .. }
```
- The window is only as big as Maya (about 72×96 dp), never full-screen, so touches outside her reach the app below
  and Android 12's untrusted-touch blocking never triggers. `FLAG_NOT_FOCUSABLE` means she never takes keyboard focus.
- No `FLAG_SHOW_WHEN_LOCKED`, no `FLAG_KEEP_SCREEN_ON`, no translucent full-screen layers.
- Never covers system dialogs: `TYPE_APPLICATION_OVERLAY` windows are always below system windows (permission dialogs,
  status bar, IME, critical system alerts), and Android 12+ lets system UI hide app overlays via
  `setHideOverlayWindows`. We add on top: Maya's resting baseline sits **above** the nav bar and **above the IME** when
  it is showing (`WindowInsets` on the overlay view, `ime()` + `navigationBars()`), so she never covers the keyboard
  (STORE.md §1.4.1).
- Does not look like the OS (STORE.md §1.1, MUwS): no system-styled dialogs, buttons or toasts in the overlay; the
  double-tap menu uses the app's own lavender theme and says "Maya".

Rendering: a plain `android.view.View` (`OverlaySpriteView`, new in `:avatar`) rather than a `ComposeView`. A
`ComposeView` in a service window needs hand-made `LifecycleOwner`/`SavedStateRegistryOwner`/`ViewModelStoreOwner`
wiring and keeps a recomposer and choreographer loop alive; a custom View drawing one bitmap frame per tick is simpler
and lighter. It reuses `:avatar`'s strip table (`stripFor`/`SpriteStrip`, moved to a shared internal helper) and decodes
strips with `inSampleSize = 4` (96×128 per frame, about 0.6 MB per strip instead of about 9 MB).

### 1.5 State machine
Poses come from Art: **WALK_LEFT, WALK_RIGHT, SIT, STAND**. They are overlay-only poses, so they go in a new
`OverlayPose` enum in `:avatar` rather than in `:core` `AvatarState` (which stays the chat's mood set; no `:core` change).
Moods from the chat (`CELEBRATE`, `THINKING`, `SLEEPY`, `WAVE`) can still play in the overlay through the existing strips.

```
            tap ─────────────────────────────▶ open chat (state unchanged, overlay hides while chat is in front)
 ┌────────┐ 3–8 s random ┌────────────┐ reached target x / 4–10 s ┌───────┐ 20–40 s idle ┌─────┐
 │ STAND  │─────────────▶│ WALK_LEFT/ │──────────────────────────▶│ STAND │─────────────▶│ SIT │
 │        │◀─────────────│ WALK_RIGHT │                           └───────┘              └──┬──┘
 └────────┘  hit edge:   └────────────┘                                                     │ restingState()==SLEEPY
     ▲       turn around                                                                    ▼ (2 min / night)
     │                                                                                  SIT+SLEEPY strip
     │   finger down + moved > touchSlop                                                    │
     ├──────────────────────────── DRAGGED (STAND pose, follows finger) ◀───────────────────┘ (from any state)
     │   release: drop to baseline (250 ms ease-out), then STAND
     │   release over "×" target: Stop service
 CELEBRATE (one loop) when ChatController reports a tool ok=true, then back to previous state
```
- Walk speed about 40 dp/s; target x is random within the screen minus Maya's width; she turns around at the edges.
  Position updates go through `WindowManager.updateViewLayout` once per frame tick (no extra loop).
- **Placeholders until Art lands:** `STAND` → idle strip; `SIT` → idle strip drawn 12 % lower with no bob;
  `WALK_RIGHT` → idle strip with a 2 dp vertical bob per step; `WALK_LEFT` → `WALK_RIGHT` mirrored with a
  `Matrix.preScale(-1f, 1f)`. Art's real strips are picked up from `avatar_sprites.json` keys `walk_right`, `walk_left`
  (optional; mirror if absent), `sit`, `stand`, with no code change beyond the mapping.
- Night/idle: reuses `restingState(msSinceLastInput, hourOfDay)` from `:core` so overlay Maya gets sleepy on the same
  rules as in-app Maya.

### 1.6 Touch handling
`OnTouchListener` on `OverlaySpriteView`:
As built: `OverlayGestureClassifier` (pure Kotlin, GestureDetector semantics) feeds `OverlayGestureRouter`.
- `ACTION_DOWN`: remember raw x/y; start the 450 ms long-press timer.
- `ACTION_MOVE`: once movement exceeds `ViewConfiguration.get(ctx).scaledTouchSlop`, cancel long-press, enter DRAGGED,
  move the window with the finger (clamped to screen), show the "×" stop target near the bottom centre.
- `ACTION_UP`: no drag and no long-press → **tap**, confirmed after the double-tap timeout like `onSingleTapConfirmed`
  (plays TAP_STRIP, then → `startActivity(MainActivity, FLAG_ACTIVITY_NEW_TASK or
  FLAG_ACTIVITY_SINGLE_TOP)` through `OverlayLauncher` (see **1.6.1**). Drag ended over "×" → Stop.
  Otherwise drop to baseline.
- Double-tap (second tap within 300 ms, like `GestureDetector.onDoubleTap`) → small popup in the overlay window
  (Hide / Stop Maya / Open chat). One tap each; no confirmation.
- Long-press (450 ms within touch slop) → push-to-talk only: `OverlayHooks.voice.onLongPressStart(anchor)`, then
  `onLongPressEnd()` on release, or `onCancel()` if she is dragged, the touch is cancelled, or she is hidden, stopped,
  removed or the screen turns off while held. It never opens the menu. While an approval card is pending (ASKING) a
  long-press calls nothing at all, so speech can never approve a card.
- Every long-press, the moment it fires at 450 ms (and only while no card is pending), also starts the app's own
  push-to-talk activity, `Intent(OverlayHooks.ACTION_PUSH_TO_TALK)` with `setPackage(own package)` and
  `FLAG_ACTIVITY_NEW_TASK`, hook or not; that screen (owned by Companion Voice, a non-exported intent-filter) is where
  recording happens. If no activity resolves yet she shows the bubble "Voice chat isn't ready yet". The overlay service never records: its FGS is `specialUse` only, and
  `scripts/check-permissions.sh` fails if it gains another type or the app declares `FOREGROUND_SERVICE_MICROPHONE`.
- `ACTION_CANCEL` → treat as release.

#### 1.6.1 Opening the app from the overlay on Android 14 and 15 (`OverlayLauncher`)
All three launches from the service go through `OverlayLauncher`: the chat (single tap, menu "Open chat", and the
get_app resume hint, which opens the chat with its fresh card) and the push-to-talk screen (long-press).
- **Direct start.** `startActivity` from the touch on her visible window. The background-activity-launch (BAL) exemption
  is `SYSTEM_ALERT_WINDOW`; on Android 15 it only counts while the app has a **visible** overlay window, so with her
  hidden (or without the overlay permission) it doesn't try and goes straight to the fallback. No `ActivityOptions` on
  the direct start: the BAL modes only apply to PendingIntents.
- **Blocked.** A throw (`SecurityException`, `ActivityNotFoundException`, any `RuntimeException`) falls back at once. A
  silent block (Android only logs "Background activity launch blocked") is caught by a **3 s watchdog**: if no activity
  of this app reaches STARTED (`ProcessLifecycleOwner`) by then, it falls back. Already in front → no watchdog.
- **Fallback.** A "Tap to open the chat" / "Tap to open voice chat" notification on channel `maya_open` ("Tap to open",
  IMPORTANCE_HIGH so it shows as a heads-up), auto-cancel, gone after 60 s, cancelled as soon as any app screen starts.
  Its tap is an immutable `PendingIntent.getActivity` for the same intent; on Android 14+ the creator opts in (15 requires it) with
  `setPendingIntentCreatorBackgroundActivityStartMode(MODE_BACKGROUND_ACTIVITY_START_ALLOWED)`. **No full-screen
  intent** (Android 14 limits `USE_FULL_SCREEN_INTENT` to calls and alarms; the app doesn't declare it). With
  notifications off (or the channel blocked), a tappable "Tap to open" bubble by Maya for 8 s instead; tapping it is a
  new touch on her window, so it retries the start.
- Tests: `OverlayLauncherTest` and `OverlayLaunchServiceTest` on Robolectric SDK 33, 34 and 35. What only a device can
  show: whether an OEM build blocks the direct start anyway, the watchdog timing on a slow phone (a start slower than
  3 s posts a "Tap to open" that is then cancelled when the screen appears), and how the heads-up looks.
- The view is `importantForAccessibility = yes` with `contentDescription = "Maya. Tap to chat, double-tap for options, drag to move."`
  and custom accessibility actions for Hide/Stop, so TalkBack users can dismiss her too.

### 1.7 Lifecycle and battery
| Event | Behaviour |
|---|---|
| User turns the switch on | start FGS → post notification → add window → STAND |
| `ACTION_SCREEN_OFF`, or keyguard locked | stop the frame ticker, remove nothing (window stays attached but `GONE`), zero CPU |
| `ACTION_USER_PRESENT` (unlocked) / `ACTION_SCREEN_ON` with `!keyguardManager.isKeyguardLocked` | resume ticker |
| `MainActivity` resumed (chat in front) | overlay `GONE` and ticker paused (no double Maya); resumes on `onStop` |
| **Hide** (menu / notification) | window `GONE`, ticker stopped, notification shows **Show** + **Stop** |
| **Stop** (menu / notification / "×" / in-app switch) | remove window, `stopForeground(STOP_FOREGROUND_REMOVE)`, `stopSelf()`, persist switch = off |
| `SYSTEM_ALERT_WINDOW` revoked (`canDrawOverlays` false on next tick, or `BadTokenException` on add/update) | Stop, persist off, next app open says "I can't show on your screen anymore" |
| Config change (rotation, fold, display size) | recompute bounds and baseline, clamp x |
| Battery Saver on (`PowerManager.isPowerSaveMode`) | cap drops from 12 to 6 fps and walking stops (STAND/SIT only) |
| Process killed | stays dead (`START_NOT_STICKY`) |

- **Frame cap 12 fps** (strips are authored at 6–12 fps). One `Handler(Looper.getMainLooper()).postDelayed` ticker at
  `max(1000 / strip.fps, 1000 / 12)` ms; no `Choreographer` per-vsync callback, no extra thread.
- Screen/lock/power receivers are registered dynamically in the service with
  `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` (lint `UnspecifiedRegisterReceiverFlag`). No wakelocks,
  no alarms, no network.
- Target: < 1 % battery/hour with the screen on and Maya walking; 0 % CPU with the screen off (check in
  `adb shell dumpsys batterystats` / `top` during QA).

### 1.8 Chat link
A tiny app-scoped `MayaBus` (a `MutableStateFlow<AvatarState>` in `:app`, fed by `ChatController(onAvatarChange = …)`)
lets the overlay play CELEBRATE when a reminder is set from the chat, and WAVE when the user returns home. Optional;
build last.

---

## Part 2: Approval gate

**Shipped in #27/#43** (registry-enforced approvals, the in-app card, 2-minute expiry owned by the registry). The overlay
adds no Allow button: she shows ASKING while a card is pending and a tap opens the chat with the card.

Rule: **every tool that changes state, leaves the app, or sends the user somewhere requires an explicit tap on an
approval card before it runs. Nothing runs without a tap.** Read-only tools (e.g. a future `list_reminders`) may opt out.

### 2.1 The card
```
┌──────────────────────────────────────────────┐
│ (Maya avatar)  Maya wants to:                │
│   set a reminder for 6:00 PM                 │
│   "Call mum"                                 │
│                           [ Deny ]  [ Allow ]│
└──────────────────────────────────────────────┘
```
- Rendered by `:app` in the chat list (pinned above the input) from `ChatUiState.pending`. Text comes from the tool
  (`approvalSummary`, below) so it always states the **resolved** values (absolute time, phone number, URL host, file name).
- The Allow button uses `Modifier`/View `filterTouchesWhenObscured = true` so a tap that passes through another app's
  overlay (tapjacking) is ignored. Our own overlay is hidden while the chat is in front, so it never obscures the card.
- **Typed "yes" no longer approves** a gated tool (change to `ChatController.send()`); Maya replies "Tap Allow on the
  card so I know it's really you 😊". Voice "yes" likewise does not approve. This is what makes "nothing runs without a
  tap" true. (Open question Q2; current main allows typed yes.)

### 2.2 Where the gate sits: both, with the registry as the enforcement point
- **ChatController** decides *when* to ask (it owns the conversation and `pending` UI state) — as it does today in
  `runTool()`.
- **ToolRegistry** enforces it: `dispatch` refuses to call a tool with `requiresConfirmation = true` unless it is given a
  matching, unexpired, unused approval. So a future caller (voice, overlay, notification action, LLM tool loop) can't run
  a state-changing tool by accident. Unit tests in `:core` cover this without Android.

### 2.3 Proposed `:core` contract change — **needs the lead (separate small PR, reviewed first, per CONTRIBUTING)**
```kotlin
interface CompanionTool {
    val name: String
    val description: String
    val parametersJsonSchema: String

    /** CHANGED: default is now true. Read-only tools override to false. */
    val requiresConfirmation: Boolean get() = true

    /** NEW: plain-language "what will happen", completing "Maya wants to: …". Resolved values only. Never throws. */
    fun approvalSummary(argsJson: String): String = "use $name"

    suspend fun invoke(argsJson: String): ToolResult
}

/** NEW: one pending request for the user's tap. */
data class ApprovalRequest(
    val id: String,            // random UUID
    val toolName: String,
    val argsJson: String,      // exact args that will run; changing args = a new request
    val summary: String,       // from approvalSummary()
    val createdAtMs: Long,
    val expiresAtMs: Long,     // createdAt + APPROVAL_TIMEOUT_MS
)

/** NEW: proof of a tap. Single use. */
data class Approval internal constructor(val requestId: String, val toolName: String, val argsHash: String)

const val APPROVAL_TIMEOUT_MS = 2 * 60 * 1000L

class ToolRegistry(..., private val clock: () -> Long = System::currentTimeMillis) {
    fun requestApproval(name: String, argsJson: String): ApprovalRequest?   // null if tool unknown or not gated
    fun approve(request: ApprovalRequest): Approval?                       // null if expired; call ONLY from a UI tap
    fun deny(request: ApprovalRequest)
    suspend fun dispatch(name: String, argsJson: String, approval: Approval? = null): ToolResult
    //   gated tool + (approval == null || wrong tool || args hash differs || already used || expired)
    //   → ToolResult.failure("Needs approval") without calling invoke
}
```
- Hash = SHA-256 of the canonical args JSON, so the args the user saw are exactly the args that run.
- Breaking-change impact: every existing tool now defaults to gated (the safe direction). `ActionTools` stubs get
  explicit `approvalSummary`. `ChatControllerTest`/`ToolRegistryTest` need updating for the new `dispatch` parameter.
- Small companion additions in the same PR: `CompanionPermission.OVERLAY` (Part 1) and new `ToolNames` constants (Part 3).

### 2.4 `ChatController` changes (Persona & Chat's module; coordinate)
- `PendingAction.Confirm` gains `val request: ApprovalRequest` (prompt text = persona line + `request.summary`).
- `respondToConfirmation(accept)` → `registry.approve(request)` → `dispatch(name, args, approval)`.
- **Permission retry**: if the approved call returns `needsPermission`, the same `Approval` is kept in
  `PendingAction.Permission` and reused **once** for the retry after the grant (no second card; still the same exact
  args). It is consumed by that retry.
- **Denial**: `registry.deny()`, record `ToolResult.failure("User denied")` as the TOOL message so the LLM knows not to
  retry, Maya says `lines.cancelled()`, avatar stays IDLE (not CONCERNED — saying no is fine).
- **Timeout**: a pending request expires after **2 minutes** (or when the user sends a different message, as today).
  The card greys out ("This request expired"), the TOOL message is `failure("Approval expired")`, and Maya says "I'll
  hold off on that. Ask me again whenever." A late tap on an expired card does nothing.
- **Process death / rotation**: pending requests are in memory only and are dropped; nothing runs later by surprise.
- **One at a time**: if the LLM emits several tool calls, only the first is gated and shown; the rest are dropped
  (unchanged from today's `firstOrNull`).

---

## Part 3: Expanded actions

All of these are **intents or framework APIs** handed to another app (STORE.md §1.4.2); none uses AccessibilityService.
All are gated (`requiresConfirmation = true`). All launches resolve first, so they never crash with
`ActivityNotFoundException`, and use explicit packages where possible (lint `UnsafeImplicitIntentLaunch`). Every
launch uses `FLAG_ACTIVITY_NEW_TASK` so it works from the overlay path too.

### 3.1 Tool table
| Tool | JSON args | Intent / API | Permission | Approval text ("Maya wants to: …") |
|---|---|---|---|---|
| `set_reminder` (M1, other PR) | `text`, `at` (ISO local) | `AlarmManager.setExactAndAllowWhileIdle` if `canScheduleExactAlarms()`, **else `setAndAllowWhileIdle` (inexact)** and say "it may be a few minutes late"; notification; `BOOT_COMPLETED` reschedule | `POST_NOTIFICATIONS` (33+), `SCHEDULE_EXACT_ALARM` (user-granted), `RECEIVE_BOOT_COMPLETED`. **Never `USE_EXACT_ALARM`** (STORE.md §1.1) | set a reminder for 6:00 PM: "Call mum" |
| `set_alarm` (M1) | `hour`, `minute`, `label?` | `AlarmClock.ACTION_SET_ALARM` + `EXTRA_SKIP_UI` | `com.android.alarm.permission.SET_ALARM` (normal) | set an alarm for 7:30 AM ("Gym") |
| `start_timer` (M1) | `seconds`, `label?` | `AlarmClock.ACTION_SET_TIMER` | same | start a 10-minute timer |
| `add_calendar_event` (M1) | `title`, `start`, `end?`, `location?` | `Intent.ACTION_INSERT` `CalendarContract.Events.CONTENT_URI` (calendar app shows its own Save) | none for the intent path | open your calendar with "Dentist" filled in for 3:00 PM tomorrow at Riverside Clinic |
| `create_note` (M1) | `title?`, `body` | app-private store | none | save a note: "Buy milk" |
| `open_app` | `app_name` | `queryIntentActivities(ACTION_MAIN + CATEGORY_LAUNCHER)`, fuzzy label match, `getLaunchIntentForPackage`. Not found → `get_app` card (§3.3) | **`<queries>` for MAIN/LAUNCHER, never `QUERY_ALL_PACKAGES`** (STORE.md §1.1) | open Spotify |
| `open_url` | `url` (https/http only) | `ACTION_VIEW` + `Intent.createChooser` only if no default; `CATEGORY_BROWSABLE` | none (`<queries>` for `VIEW https`) | open example.com in your browser (shows **host**, full URL under it) |
| `share_text` | `text`, `subject?` | `ACTION_SEND` `text/plain` wrapped in `Intent.createChooser` (user picks the app and presses send there) | none | share this text: "…" (first 120 chars) |
| `navigate` | `destination` (address/place), `mode?` (`drive`\|`walk`\|`bike`\|`transit`) | `google.navigation:q=<enc>&mode=d\|w\|b` with `setPackage("com.google.android.apps.maps")` if Maps is installed; else `geo:0,0?q=<enc>` to any maps app; else Maps Play page | none (we never read location) | start directions to "Union Station" (driving) |
| `dial` | `number` | **`ACTION_DIAL` `tel:<number>`** — opens the dialer with the number filled in; the user presses Call | **none. Never `CALL_PHONE`** | open the dialer with 403-555-0100 (you press call) |
| `play_music` | `query`, `focus?` (`artist`\|`album`\|`song`\|`playlist`\|`any`) | `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` + `SearchManager.QUERY` + `EXTRA_MEDIA_FOCUS`; if nothing resolves, `open_app` on a music app or say so | none (`<queries>` for that action) | play "Taylor Swift" in your music app |
| `open_settings` | `page` enum: `wifi`, `bluetooth`, `internet_panel`, `volume_panel`, `display`, `sound`, `battery`, `location`, `notifications`, `app_details`, `date_time` | `Settings.ACTION_WIFI_SETTINGS`, `ACTION_BLUETOOTH_SETTINGS`, `Settings.Panel.ACTION_INTERNET_CONNECTIVITY` / `ACTION_VOLUME` (API 29+, else the full page), `ACTION_DISPLAY_SETTINGS`, `ACTION_SOUND_SETTINGS`, `ACTION_BATTERY_SAVER_SETTINGS`, `ACTION_LOCATION_SOURCE_SETTINGS`, `ACTION_APP_NOTIFICATION_SETTINGS` (own app), `ACTION_APPLICATION_DETAILS_SETTINGS` (own app), `ACTION_DATE_SETTINGS` | none | open your Wi-Fi settings |
| `download_file` | `url` (https only), `file_name?` | `DownloadManager.Request` → `setDestinationInExternalPublicDir(DIRECTORY_DOWNLOADS, name)` on API 29+; on 26–28 `setDestinationInExternalFilesDir` (no storage permission); `VISIBILITY_VISIBLE_NOTIFY_COMPLETED`; result `data` has the download id | `INTERNET` (already in `:chat`). No `WRITE_EXTERNAL_STORAGE`. | download "menu.pdf" from example.com to your Downloads |

"Toggle settings" means **open the page or panel**; apps cannot toggle Wi-Fi/Bluetooth directly on API 29+, and we
don't try (STORE.md §1.1, "change user settings without their permission" is banned for accessibility, and we stay
clear of it in general). Maya says "Here's the Wi-Fi switch" and the user flips it.

### 3.2 Rules that apply to every Part 3 tool
- `ToolNames` gains `OPEN_URL, SHARE_TEXT, NAVIGATE, DIAL, PLAY_MUSIC, OPEN_SETTINGS, DOWNLOAD_FILE` (in the `:core` PR).
- Args are validated in the tool (bad scheme, empty query, unknown settings page → `ok=false` with a message that tells
  the model what was wrong). URLs: `https` (and `http` for `open_url` only); no `javascript:`, `file:`, `content:`,
  `intent:`; userinfo stripped; length ≤ 2 KB.
- `download_file` refuses executables and installers by extension and by `HEAD` content type: `.apk .apks .xapk .aab
  .dex .jar .so .exe .msi .bat .sh` and `application/vnd.android.package-archive` → "I can't download apps; I can open
  its Play Store page instead." This keeps us inside Device and Network Abuse ("may not download executable code") and
  "no installs" (STORE.md §1.1). Max one active download from Maya at a time; the system notification shows progress
  and lets the user cancel. The result `message` says "Started" (not "Done"); completion is reported by the system
  notification (an optional `ACTION_DOWNLOAD_COMPLETE` receiver may have to be registered `RECEIVER_EXPORTED`, because the
  broadcast comes from the DownloadManager provider rather than our app; verify on device, see Q6).
- `ok = true` means "the other app was opened with this request", never "the call was made / message sent". Persona
  lines must say "I've opened…" not "I've called…".
- No result ever contains contents of other apps; we don't read anything back.

### 3.3 Missing app → Play Store, never install (`get_app`, implemented)
When a request needs an app that isn't installed (`open_app` finds no match, or `set_alarm` / `start_timer` /
`add_calendar_event` find no handler), the tool returns a `get_app` offer and the chat shows get_app's card:
"I need Spotify for that. Open its Play Store page? Tap Allow." (Allow / Not now, ASKING pose, never auto-approved).
1. Package from the curated `KnownApps` map (Spotify, WhatsApp, Google Maps, Gmail, YouTube, Clock, Calendar, Keep,
   Chrome, Discord, Telegram, Instagram, Netflix; case-insensitive aliases), else a valid package id the LLM supplied.
2. On Allow: `Intent(ACTION_VIEW, "market://details?id=$pkg")` + `FLAG_ACTIVITY_NEW_TASK`; if that doesn't resolve,
   `https://play.google.com/store/apps/details?id=$pkg`. No package → `market://search?q=<name>&c=apps`, then
   `https://play.google.com/store/search?q=<name>&c=apps`.
3. The user installs it themselves. The original request (tool, args, package) is kept for 30 minutes; when the app
   comes back to the foreground and the package is installed, Maya offers to finish it with a **new** approval card.
   It is never run without that fresh Allow and is cleared on deny, once offered, or on expiry. Clearing "once offered"
   only clears the entry that was shown, so a newer request remembered meanwhile is kept. See actions-spec.md.
4. **Back on the home screen** (implemented, `ResumeCoordinator`): `ProcessLifecycleOwner` `ON_START`
   (`androidx.lifecycle:lifecycle-process`), the overlay becoming visible again, or `ACTION_PACKAGE_ADDED` while she's
   up also check the entry. With no chat screen in front, Maya goes **ASKING** and says "Spotify is installed. Want me to
   finish what you asked?" in a tappable bubble (12 s). A tap on her or the bubble asks the registry for a **fresh**
   card (`requestApproval`) and opens the chat with it showing; there is no approval UI in the overlay itself. Never
   over a pending card or a streaming reply, hinted at most once per entry, and the chat and overlay share one
   coordinator so the offer isn't shown twice.
**No `REQUEST_INSTALL_PACKAGES`, no `QUERY_ALL_PACKAGES`, no silent installs, no APK downloads** (STORE.md §1.1,
§1.4.3); `<queries>` stays MAIN/LAUNCHER only, because the store intents are fired with `startActivity` and
`ActivityNotFoundException` is the fallback signal. A unit test checks the manifests for both permissions.

### 3.4 `<queries>` (Android 11+ package visibility)
```xml
<queries>
    <intent><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent>
    <intent><action android:name="android.intent.action.VIEW" /><category android:name="android.intent.category.BROWSABLE" /><data android:scheme="https" /></intent>
    <intent><action android:name="android.intent.action.VIEW" /><data android:scheme="geo" /></intent>
    <intent><action android:name="android.intent.action.VIEW" /><data android:scheme="google.navigation" /></intent>
    <intent><action android:name="android.intent.action.VIEW" /><data android:scheme="market" /></intent>
    <intent><action android:name="android.intent.action.DIAL" /><data android:scheme="tel" /></intent>
    <intent><action android:name="android.intent.action.SEND" /><data android:mimeType="text/plain" /></intent>
    <intent><action android:name="android.media.action.MEDIA_PLAY_FROM_SEARCH" /></intent>
    <intent><action android:name="android.intent.action.SET_ALARM" /></intent>
    <intent><action android:name="android.intent.action.SET_TIMER" /></intent>
    <intent><action android:name="android.intent.action.INSERT" /><data android:mimeType="vnd.android.cursor.dir/event" /></intent>
</queries>
```

---

## Part 4: AccessibilityService for cross-app automation — **DEFERRED. NOT STARTED, needs Ko's and the lead's sign-off.**

Per the lead's default (STORE.md §1.4.2: "No AccessibilityService in the Play build"), this is **out** for now. It is
written up only so the decision is on record. No code, no manifest entry, no `accessibility_service_config.xml`.

**Play policy risk: high (likely rejection for what Ko wants).** From Google's
[Use of the AccessibilityService API](https://support.google.com/googleplay/android-developer/answer/10964491) help page
and the [Permissions and APIs that Access Sensitive Information](https://support.google.com/googleplay/android-developer/answer/16558241)
policy (both read 2026-10-29):
- "Any use of the Accessibility API that enables an app to autonomously initiate, plan, and execute actions or decisions
  is strictly prohibited." Deterministic, rule-based automation ("If Trigger X occurs, perform Action Y") is still
  allowed. An on-device LLM choosing which taps to make in another app is planning, so it falls under the ban
  (STORE.md §1.1). Google re-stated this in its [Oct 30, 2025 policy announcement](https://support.google.com/googleplay/android-developer/answer/16550159).
- `isAccessibilityTool=true` is only for apps whose primary purpose is supporting people with disabilities;
  "assistants" and "automation tools" are named as not qualifying. Maya cannot use it.
- A non-tool app must: complete the Play Console Accessibility declaration (with a video of disclosure, consent, the
  decline flow and the feature), document the use in the store listing, and show a **separate** in-app prominent
  disclosure with affirmative consent (not bundled with other disclosures, not only in the privacy policy).
- The API cannot be used to change user settings without permission, work around platform security/privacy controls,
  or change the UI deceptively; and apps "must use more narrowly scoped APIs … when possible" — Part 3's intents are
  exactly that narrower route.
- "Deceptive and non-declared uses of these APIs may result in a suspension of your app and/or termination of your
  developer account." This risks Ko's whole developer account, not just this app.
- We found nothing saying per-step user approval makes LLM-planned automation compliant [UNVERIFIED] (STORE.md §1.1).

If Ko still wants it: only in a separate `direct` (non-Play) product flavor so it never appears in the Play manifest
(STORE.md §1.4); sideload users on Android 13+ must also "Allow restricted settings" before enabling it. Even then it
would be opt-in behind its own disclosure screen, every step behind the Part 2 approval card, and limited to fixed,
deterministic recipes rather than open-ended LLM control. **Ping the lead before any work starts.**

---

## Part 5: Manifest permissions summary (Play flavor, after this work + M1)

| Permission | Kind | Why | Module |
|---|---|---|---|
| `INTERNET` | normal | model download (existing); `download_file` | `:chat` (existing) |
| `RECORD_AUDIO` | runtime | push-to-talk (existing), only in the app's push-to-talk activity that a long-press opens (owned by Companion Voice), never while an approval card is pending; the overlay itself never listens or records. No `microphone` FGS type | `:voice` (existing) |
| `POST_NOTIFICATIONS` | runtime (33+) | reminders; overlay notification | `:actions` / `:app` |
| `SCHEDULE_EXACT_ALARM` | special, user-granted | exact reminders, **inexact fallback if denied** | `:actions` (M1 PR) |
| `RECEIVE_BOOT_COMPLETED` | normal | reschedule reminders (not used to start the overlay) | `:actions` (M1 PR) |
| `com.android.alarm.permission.SET_ALARM` | normal | `set_alarm`, `start_timer` | `:actions` |
| `SYSTEM_ALERT_WINDOW` | special, user-granted in Settings | overlay | `:app` |
| `FOREGROUND_SERVICE` | normal | overlay FGS | `:app` |
| `FOREGROUND_SERVICE_SPECIAL_USE` | normal + Play declaration | overlay FGS type `specialUse` | `:app` |
| `<queries>` block (§3.4) | visibility | `open_app` and intent resolution | `:actions` |

**Never in the Play manifest:** `USE_EXACT_ALARM`, `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES`, `CALL_PHONE`,
`BIND_ACCESSIBILITY_SERVICE` service, `WAKE_LOCK`, `WRITE_EXTERNAL_STORAGE`, `READ_/WRITE_CALENDAR` (the intent path
needs none; direct insert stays an M1 option for the lead). Suggest a unit/lint check in QA that fails the build if any
of these appear in the merged Play manifest.

Play Console items this creates: FGS declaration (`specialUse`, description + video), Data safety unchanged (nothing
leaves the device except user-approved downloads).

---

## Part 6: Build order

Each step is a small PR to `main`, after the M1 reminders PR (`feature/actions-reminders`) has merged, verified with
`scripts/verify.sh` (own build dir, `--max-workers=2`). This branch holds only this doc until the lead approves it.

1. **Doc review** (this PR): lead signs off on defaults, the `:core` change and the open questions.
2. **`:core` contract PR** (lead reviews first): `requiresConfirmation` default `true`, `approvalSummary`,
   `ApprovalRequest`/`Approval`, gated `ToolRegistry.dispatch`, `CompanionPermission.OVERLAY`, new `ToolNames`.
   Pure-Kotlin tests: ungated dispatch refused, wrong args refused, expired/used refused, approve→dispatch ok.
3. **Approval in chat** (with Persona & Chat): `PendingAction.Confirm(request)`, tap-only approval (typed yes no
   longer approves), timeout, denial, permission-retry reuses the approval; approval card composable in `:app` with
   `filterTouchesWhenObscured`. `ChatControllerTest` updated. **Acceptance:** no gated tool runs without a tap in any test.
4. **Part 3 intent tools** in `:actions` (one PR, or two if > 400 lines): `open_url`, `share_text`, `navigate`, `dial`,
   `play_music`, `open_settings`, Play Store fallback, `<queries>`; arg-parsing unit tests per tool.
5. **`download_file`** (separate PR): DownloadManager, executable blocklist, tests.
6. **Overlay core**: `OverlayService` (specialUse, notification, Hide/Stop), `OverlaySpriteView` with placeholder poses,
   state machine (pure-Kotlin `OverlayStateMachine` with an injected clock and random, unit-tested), touch handling,
   screen/lock/power pausing. Manual QA on Ko's phone: 0 % CPU screen-off, Stop from all four places.
7. **Overlay opt-in UX**: onboarding page + Settings switch + `ACTION_MANAGE_OVERLAY_PERMISSION` round trip.
8. **Art swap**: real WALK_LEFT/WALK_RIGHT/SIT/STAND strips from Art via `avatar_sprites.json`; `MayaBus` CELEBRATE link.
9. *(Deferred)* AccessibilityService — only with Ko's and the lead's written sign-off, direct flavor only.

---

## Open questions for the lead
1. **`:core` change**: OK to flip `requiresConfirmation` default to `true` and add `approvalSummary`, `ApprovalRequest`,
   `Approval` and an approval-checked `ToolRegistry.dispatch`? It touches every team's tests.
2. **Tap-only approval**: confirm typed/voice "yes" should *not* approve (main currently allows typed yes). And should
   low-risk launches (`open_app`, `open_settings`) also need a tap, or only state-changing ones? This design gates all of them.
3. **Approval timeout**: 2 minutes OK?
4. **Overlay after process death / reboot**: stay off until the user re-enables (`START_NOT_STICKY`, no boot start), or
   re-show on next app open if the switch is still on? This design does the latter, never in the background.
5. **Drag release**: drop back to the bottom baseline (this design), or let Maya stay where she's put?
6. **`download_file` scope**: STORE.md §1.4.3 says "downloads are data only: model weights and voice/art packs". Is a
   user-approved download of a document/image to the public Downloads folder OK under that, with the executable
   blocklist? A completion receiver probably needs to be exported for DownloadManager's broadcast — or skip it and rely on the
   system notification?
7. **Overlay code location**: `OverlayService` in `:app` and `OverlaySpriteView`/`OverlayPose` in `:avatar` (no new
   module), OK? Alternative is a new `:overlay` module (settings.gradle change).
8. **Poses**: Art's WALK_LEFT/WALK_RIGHT/SIT/STAND as an `:avatar`-only `OverlayPose` enum (no `:core` change), or does
   Art intend to add them to `AvatarState`?
9. **Play flavor split**: create `play`/`direct` product flavors now (so the overlay can be compiled out if `specialUse`
   is rejected, and any future accessibility work stays out of the Play manifest), or later at M4?

## Lead decisions (2026-10-29, signed off)

Build order: the reminders PR, then a small `:core` approvals PR (`feature/core-approvals`), then the overlay.

1. **`:core` change:** yes, as its own PR. `requiresConfirmation` defaults to true, and the PR adds `approvalSummary`, `ApprovalRequest`/`Approval` and an approval-checked `ToolRegistry.dispatch`. Every module's affected tests get updated in the same PR so main stays green.
2. **What counts as approval:** an explicit act on a visible card. That's a tap on Allow, or a typed or spoken "yes" in the chat while that specific card is on screen. The overlay is tap-only. `open_app` and `open_settings` are gated too, since every action is. Each tool has a "don't ask again for this" toggle, off by default and revocable in settings. It's never offered for downloads, calls or calendar writes.
3. **Timeout:** 2 minutes. An expired approval counts as denied, and Maya says so.
4. **After a kill or reboot:** for v1 the overlay stays off until the app is opened again. A "show Maya at startup" option comes after the Play review.
5. **Dragging:** when dropped, she snaps to the nearest edge (bottom by default) and walks along it from there.
6. **Downloads:** allowed. They go through DownloadManager into Downloads after approval, and the card shows the file name, size and source. Executables (.apk, .so, .dex, .jar) are blocked.
7. **Where the code lives:** the service goes in `:app` and uses `:avatar`'s renderer. No new module.
8. **Poses:** use the `AvatarState` names WALK_LEFT, WALK_RIGHT, SIT and STAND, which Art is adding on `feature/avatar-walk`. Placeholders stay until it merges.
9. **Build flavors:** `play` and `direct` flavors get added in the overlay PR. `play` is the default, and the overlay sits behind a flavor flag so it can be compiled out.
