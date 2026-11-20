### verify.sh: ✅ PASS

| | |
|---|---|
| Commit | `d1196ab2` on `feature/store-notes-overflow-copy` (uncommitted changes) |
| Gradle | `assembleDebug test spotlessCheck lintDebug :app:lintPlayDebug`, exit 0, 6m 53s, --max-workers=2 |
| Unit tests | 3764 passed, 0 failed, 23 skipped (3787 total) |
| Android Lint | ✅ 0 errors, 4 warnings not in baseline (4 baselined), 7 modules |
| Permissions | ✅ 7 sensitive, all in DATA_SAFETY.md: `FOREGROUND_SERVICE,FOREGROUND_SERVICE_SPECIAL_USE,INTERNET,POST_NOTIFICATIONS,RECORD_AUDIO,SCHEDULE_EXACT_ALARM,SYSTEM_ALERT_WINDOW` |
| Public pages | ✅ site/ matches docs (privacy, safety, support + FAQ); SAFETY.md = SafetyProtocol.kt; no external loads |
| Bundled notices | ✅ Play Billing build: 7 libraries carry 142 third_party_licenses notices; 142 shipped, 0 missing |
| Step refs | ✅ 391 TEST_APK refs, all exist (190 steps, S1–S9, Parts 1–13; numbering checked); ✅ self-test: 17 of 17 cases behave as expected |
| Doc links | ✅ 810 relative doc links in 67 files, all resolve (files and #anchors); ✅ self-test: 14 of 14 cases behave as expected |
| FR copy | ✅ no banned FR phrases (5 docs/fr files, 3 values-fr strings files, 34 families, AI claims banned; 2 quoted, 0 pending); ✅ self-test: 83 of 83 cases behave as expected |
| EN copy | ✅ no banned EN phrases (5 EN docs, 24 ReleaseCopyCheckTest phrases + 20 §1.6 words, AI claims banned; 2 quoted, 0 pending); ✅ self-test: 71 of 71 cases behave as expected |
| Release notes | ⚠️ report only: full: 67 PRs merged on main from `v0.0.1-5465eeb` to `bd21419`, all have a link ref; lag: 4 of 27 PRs merged after `bd21419` on origin/main have no [#N]: link ref: #299, #298, #300, #301; ✅ self-test: 28 of 28 cases behave as expected |
| Format | ✅ clean (Spotless + ktlint) |
| Debug APK | `/workspace/companion/build-store-notes-overflow-copy/app/outputs/apk/play/debug/app-play-debug.apk` (39M; 40161692 bytes, 38.3 MiB) |

- Lint HTML reports: `/workspace/companion/build-store-notes-overflow-copy/<module>/reports/lint-results-debug.html` (app: `lint-results-playDebug.html`)

<details><summary>Release notes (scripts/check-release-notes.sh)</summary>

```
start point: `v0.0.1-5465eeb` (5465eeb, latest tag reachable from the range sha), exclusive
missing [#299]: link ref for PR #299 (a3d760b "Merge pull request #299 from kokannadian-killa/feature/qa-notes-297")
missing [#298]: link ref for PR #298 (fe9f789 "Merge pull request #298 from kokannadian-killa/feature/c7-self-exam-tighten")
missing [#300]: link ref for PR #300 (d1196ab "Merge pull request #300 from kokannadian-killa/feature/notes-cap-honest-copy")
missing [#301]: link ref for PR #301 (17dac76 "Merge pull request #301 from kokannadian-killa/feature/qa-notes-300")
RESULT: ❌ full: 67 PRs merged on main from `v0.0.1-5465eeb` to `bd21419`, all have a link ref; lag: 4 of 27 PRs merged after `bd21419` on origin/main have no [#N]: link ref: #299, #298, #300, #301
```
</details>
