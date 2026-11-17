# PersonaLines app_name — 2026-11-17

Owner: Persona & Chat. Branch: `feature/persona-app-name`. The three Settings
lines in `PersonaLines.kt` that hard-coded "Companion" now read
`PersonaLines.APP_NAME`, which must match `R.string.app_name`
(`app/src/main/res/values/strings.xml`). A rename is that one constant plus
the resource. Rendered English is unchanged today.

## Tests

- `PersonaLinesAppNameTest`: `APP_NAME` equals the `app_name` string in
  `strings.xml`, and the three lines still render today's English (including
  "Companion").

Targeted tests on this branch (`:spotlessCheck`, `PersonaLinesAppNameTest`,
`PersonaLinesSafetyTest`, `NotificationsRetryCopyTest`) passed on 17 Nov 2026
at 09:42 America/Regina (UTC-6). Full `scripts/verify.sh` results will be
recorded here once they finish. Not merged.
