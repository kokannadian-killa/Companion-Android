# PersonaLines app_name — 2026-11-17

Owner: Persona & Chat. Branch: `feature/persona-app-name`. The three Settings
lines in `PersonaLines.kt` that hard-coded "Companion" now read
`PersonaLines.APP_NAME`, which must match `R.string.app_name`
(`app/src/main/res/values/strings.xml`). A rename is that one constant plus
the resource. Rendered English is unchanged today.

## Tests

- `PersonaLinesAppNameTest` (2/2): `APP_NAME` equals the `app_name` string in
  `strings.xml`, and the three lines still render today's English (including
  "Companion").
- Targeted `:spotlessCheck`, `PersonaLinesSafetyTest` and
  `NotificationsRetryCopyTest` also passed at 09:42 America/Regina (UTC-6)
  on 17 Nov 2026.

## Local verify

`scripts/verify.sh` on `b4178fab` (contains `origin/main` `fd2e3c9f`):
**PASS**, exit 0, finished 09:52 America/Regina UTC-6 on 17 Nov 2026.
Gradle `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug` in
4m 46s.

- **4180 passed, 0 failed, 25 skipped** (4205 total). Lint clean. Format
  clean. Release-notes lag is report-only (#364, #372).

GitHub Actions is currently failing on a billing/spending-limit check, so
local verify is the gate; CI status is recorded on the PR as it is. Not
merged.
