# Chat failure copy — 2026-11-17

Owner: Persona & Chat. Branch: `feature/chat-failure-copy`, stacked on #381
(`feature/chat-tool-copy`, `5214ce04`). Tool-failure bubbles in chat use the
same resources-backed copy as the Reminders and Notes screens
(`ToolCopy.result(res, r)`), instead of the English `PersonaLines.failure(...)`
line. What the model sees, and what is recorded as the assistant turn and the
`Role.TOOL` JSON, stays English and unchanged.

Filter order, approval-card gating, persona templates, AgeGate, flirt gating
and crisis/safety copy are unchanged. Host M2 and C1–C11 were not rerun:
nothing model-facing changed.

## Behaviour

`:chat` still does not depend on `:actions`. `ChatController` already had
`toolResultDisplay` from #381. The three tool-failure paths (the end of a
permission chain, a fresh approval card that cannot be issued, and
`fromResult`'s generic failure, including after Allow) now go through a
`failureDraft` helper:

- History and the model keep the English `PersonaLines.failure` line.
- The bubble and speech use `toolResultDisplay(r)`.

`ChatSession` wires that hook to `ToolCopy.result(app.resources, r)` (and the
approval-card hook to `ToolCopy.summary`), which is the same fallback as
#381: `ToolCopy.render(res, r.display) ?: r.message`. When there is no
localisable display text, the bubble is the tool's English message.

## Tests

Targeted `testDebugUnitTest` under the shared lock, own build dir
`/workspace/companion/build-chat-failure-copy`, `--max-workers=2`. Finished
11:36 America/Regina (UTC-6) on 17 Nov 2026.

- `ChatToolCopyDisplayTest` (5/5): existing success and approval-card cases,
  plus a localized failure bubble, an English default-hook failure, and a
  failure after Allow. History stays the English persona line; the recorded
  tool message stays English.
- `ChatControllerTest` (72/72): `allowThenFailureNeverSaysItHappened` now
  pins the bubble to the tool message and the history to the persona wrap.
- `ChatFailureCopyDisplayTest` (4/4, Robolectric, real `values` / `values-fr`
  resources): a French locale shows the FR `ToolCopy` string in the bubble
  (including after Allow); an English locale shows the English ToolCopy
  string (parity with the tool message); a missing display falls back to the
  English tool message. History and the tool record stay English in every
  case.
- `ModelFacingTextGoldenTest` (1/1): untouched and passing.

## Local verify

`scripts/verify.sh` with `VERIFY_BUILD_ROOT=/workspace/companion/build-chat-failure-copy-verify`
on this worktree (uncommitted at the time of the run, same tree as this
commit): **PASS**, exit 0, finished 11:45 America/Regina (UTC-6) on 17 Nov
2026. Gradle `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug`
in 5m 0s, `--max-workers=2`.

- **4194 passed, 0 failed, 25 skipped** (4219 total). Lint clean. Format
  clean. Release-notes lag is report-only (#364, #372), same as #381.

GitHub Actions is currently failing on a billing/spending-limit check, so
local verify is the gate; CI status is recorded on the PR as it is. Not
merged.
