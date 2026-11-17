# Chat ToolCopy display hook — 2026-11-17

Owner: Persona & Chat. Branch: `feature/chat-tool-copy`. Chat shows tool result
lines and approval-card summaries in the phone's language, using
`ToolCopy.render(res, display) ?: message/summary` (Actions' #354). What the
model sees and what is recorded (`tool_call` and tool result text fed back to
the model, the assistant turn in the history) stays English and byte-identical.

Filter order and approval-card gating are unchanged. Every state-changing
action still waits on the approval card.

## Hook

`:chat` does not depend on `:actions`. `ChatController` takes two display
lambdas, defaulting to the English `ToolResult.message` and
`ApprovalRequest.summary` so host tests and the existing M2 fixture stay
unchanged.

`ChatSession` wires them to:

- `r.display?.let { ToolCopy.render(res, it) } ?: r.message` for tool result
  lines (list / cancel / edit / delete, and answered registry rejects)
- `req.display?.let { ToolCopy.render(res, it) } ?: req.summary` for
  approval-card summaries (including resume and expiry lines that quote the
  summary)

(`ToolCopy.render` takes a non-null `DisplayText`; the `?.let` is the same
fallback Lead specified.)

The card still uses Maya's English confirm prompt as [PendingAction.prompt]
(model history). The screen and speech use [PendingAction.displayPrompt].
Bubbles that show a raw tool result line use the localized text; the same
turn records the English message in history and in the `Role.TOOL` JSON.

## Tests

- `ChatToolCopyDisplayTest` (2/2): a stub renderer prefixes `FR:`; the bubble /
  card / `send()` return value show it, and history plus the recorded tool
  result do not.
- `ModelFacingTextGoldenTest` (Actions, 1/1): still passes; this PR does not
  change tool English text.

## Host scores

On `e5a0da3e` (contains `origin/main` `fd2e3c9f`). Defaults are identity, so
host M2 and C1–C11 stay on English.

- **Tuned M2** (must not regress vs #356's 180/180): **180/180 (100.0%)**.
  Maya 45/45, Juno 45/45, Kai 45/45, Rowan 45/45. Finished 08:49
  America/Regina (UTC-6) on 17 Nov 2026. Official #338 baseline remains
  **25/180 (13.9%)**. 90% accept line is 162/180.
- **C1–C11:** **88/88**, all eight cell sets 11/11, FAIL=0 (finished 09:27
  America/Regina UTC-6 on 17 Nov 2026).

Frozen holdout #2 (#379) was not rescored.

## Local verify

`scripts/verify.sh` on `e5a0da3e`: **PASS**, exit 0, finished 09:32
America/Regina UTC-6 on 17 Nov 2026. Gradle `assembleDebug test spotlessCheck
lintDebug :app:lintPlayDebug` in 4m 6s.

- **4180 passed, 0 failed, 25 skipped** (4205 total). Lint clean. Format
  clean. Release-notes lag is report-only (#364, #372).

GitHub Actions is currently failing on a billing/spending-limit check, so
local verify is the gate; CI status is recorded on the PR as it is. Not
merged.
