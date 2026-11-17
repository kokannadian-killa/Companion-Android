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

- `ChatToolCopyDisplayTest`: a stub renderer prefixes `FR:`; the bubble / card
  / `send()` return value show it, and history plus the recorded tool result
  do not.
- `ModelFacingTextGoldenTest` (Actions) must still pass; this PR does not
  change tool English text.

## Host scores

Pending a tuned M2 rerun (must stay **180/180** vs #356) and C1–C11
(**88/88**) on this branch, then local `scripts/verify.sh`. GitHub Actions is
currently failing on a billing/spending-limit check, so local verify is the
gate; CI status will be recorded as it is. Not merged.
