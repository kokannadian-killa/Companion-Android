# Flaky unit test audit

**Date:** 2026-10-30 (00:47–01:06, box time UTC-6)
**Main tested:** `c1bb4d6` (origin/main, which includes #87 `dfd6bd5` and #88)
**Result:** 3 out of 3 runs passed. Every run had 1962 passed, 0 failed and 1 skipped (1963 total). No test failed, and no test came within 20% of its timeout.

## How the tests were run

- **Command:** `scripts/verify.sh --tests-only --rerun-tasks`. `--tests-only` is new on this branch. It runs just Gradle `test`, so each module's debug and release unit tests run (app: playDebug and playRelease). Lint, format, APK and the release gates are skipped. `--rerun-tasks` makes every task run again, so nothing is reused from the cache or from an up-to-date check.
- **Settings:** all three runs went through the machine-wide lock on `/workspace/companion/.verify.lock`. They used `--no-daemon`, `--max-workers=2` and the one existing build dir, `VERIFY_BUILD_ROOT=/workspace/companion/wt-qa/.verify-build`.
- **Spacing:** the lock was released after each run.
  - Before run 2, wt-lead took the lock. Run 2 had been started only 25 s after run 1 ended, so the spacing there was the queue rather than a pause.
  - Before run 3, wt-shots-acc took the lock, after a 4-minute pause.
- **Box load:** 16 GB box, other worktrees building throughout. The 1-minute load average was 4.1–5.5 when each run ended, and 2–3 GB of disk were free beyond the 8 GB floor.

| Run | Waited on the lock | Gradle `test` | Wall time incl. wait | Passed / failed / skipped |
|---|---|---|---|---|
| 1 | 0 s | 3m 41s | 221 s | 1962 / 0 / 1 |
| 2 | 132 s (behind wt-lead) | 3m 25s | 338 s | 1962 / 0 / 1 |
| 3 | 66 s (behind wt-shots-acc) | 3m 34s | 281 s | 1962 / 0 / 1 |

The 1 skip is `LicenceNoticesTest.googleLibraryNoticesAreGeneratedForBillingBuildsOnly` (playDebug). It is skipped on purpose (`assume`): it only runs in Billing builds. `Pg13KnownIssueTest` reports known-issue cases as skipped by design, and it had none in these runs.

## How timeouts were found

Each test in the JUnit XML was matched to its source:

| Limit | Applies to | Where it comes from |
|---|---|---|
| 60 s | 645 test cases that use `runTest` | kotlinx-coroutines-test 1.9.0 default. No test passes `runTest(timeout = …)`, and nothing sets `kotlinx.coroutines.test.default_timeout`. |
| 5 s | `PiperVoiceManagerTest.sharedPartialIsKeptWhileAnotherDownloadIsQueued` | Wall-clock waits: a poll loop, `awaitQueued` and `queue.poll(5, SECONDS)`. |
| 5 s | `PiperSettingsTest` tests that call `waitFor` | 500 × `Thread.sleep(10)`, about 5 s. |
| 10 s virtual (30 s wall hang guard) | `ResumeOverlayTest` tests that call `settle`/`waitFor` | Was 5 s wall per wait. Since `feature/companion-copy` each wait takes up to 500 × `idleFor(20 ms)` of virtual time with no `Thread.sleep`. ChatSession's resume IO hops run on `Dispatchers.Main.immediate` in this test (`ChatSession.io`), so machine load no longer matters. A 30 s wall cap guards only against a hang. |
| none | the rest | Plain JUnit 4. No `@Test(timeout)`, no `Timeout` rule, no `withTimeout` in tests. |

- The 5 s limits are per wait, while JUnit reports the whole test's time. So the test duration is an upper bound on any one wait. That bound is conservative: it can over-flag a test but never miss one.
- `ActionsStartup.startupThread?.join(10_000)` in the Actions Robolectric `setUp` is a soft limit. It carries on after 10 s instead of failing.
- `SafetyFollowupsTest` uses `timeoutMs = 1_000` on the code under test, inside `runTest`'s virtual time.
- Every test case was matched: 0 unchecked.

## Flagged tests

**None in these 3 runs.** The closest any test came to its limit was 37%: `ResumeOverlayTest.hintTimesOutAndIsNotShownAgain` and `tappingMayaAsksForAFreshCardAndOpensTheChat` took 1.87 s of a 5 s per-wait bound. That figure is an upper bound, and it includes 3 s of Robolectric virtual-clock idling.

### Known intermittent (did not reproduce here)

| Test | Module | Owner | Runs 1/2/3 (debug, release) | Worst | Timeout | Likely cause | Suggested fix |
|---|---|---|---|---|---|---|---|
| `PiperVoiceManagerTest.sharedPartialIsKeptWhileAnotherDownloadIsQueued` | voice | Companion Voice | pass 0.031/0.031 s, pass 0.037/0.035 s, pass 0.032/0.043 s | 0.043 s | 5 s per wait | It failed once before, during the #87 lock demo with two verifies running at once: `timed out waiting for 2 queued steps`, from `awaitQueued(2)`. The test depends on the real `Dispatchers.IO` thread getting CPU time within a 5 s wall-clock window. *Hypothesis:* under heavy CPU contention the IO hop doesn't run within 5 s. | Inject the IO dispatcher into `PiperVoiceManager`, so the test can drive it with the same `ManualExecutor` or a `StandardTestDispatcher`. If that's too invasive, use a much larger wait bound (e.g. 30 s). It only guards against a hang and doesn't check speed. |

## Slowest tests (context, none has a timeout)

| Worst | Test | Module | Runs 1/2/3 |
|---|---|---|---|
| 3.95 s | `OverlayLaunchServiceTest.tapOpensTheChatDirectlyAndNoFallbackOnceItIsUp` (playRelease) | app | 3.21 / 2.96 / 3.95 |
| 3.67 s | `SafetyFollowupsAppTest."3 at 320dp and font scale 2 …"` (playRelease) | app | 3.03 / 3.21 / 3.67 |
| 3.06 s | `AlarmSchedulerRobolectricTest.withoutExactAccessOneInexactAlarm` (debug) | actions | 3.06 / 2.52 / 2.85 |
| 2.55 s | `ChatActivityPermissionsTest.chatActivityAttachesTheRealRequesterAndDetachesOnDestroy` (playRelease) | app | 2.55 / 2.48 / 2.23 |
| 2.30 s | `GetAppRobolectricTest.installedCheckUsesTheLauncherQuery` (debug) | actions | 2.30 / 1.82 / 1.99 |
| 1.87 s | `ResumeOverlayTest.hintTimesOutAndIsNotShownAgain` (playRelease; 5 s per-wait bound) | app | 1.87 / 1.87 / 1.87 |

The first test in each Robolectric class pays the sandbox start-up cost (about 1.5–3 s), which explains most of the time in this list. Run-to-run spread was ≤ 1 s.

## Reproduce

```bash
source /workspace/companion/env.sh
export VERIFY_BUILD_ROOT=$PWD/.verify-build
scripts/verify.sh --tests-only --rerun-tasks          # waits for the machine-wide lock
# JUnit XML: $VERIFY_BUILD_ROOT/<module>/test-results/test*UnitTest/TEST-*.xml
# One test, repeated:
./gradlew --no-daemon --max-workers=2 --init-script "$VERIFY_BUILD_ROOT/verify-init.gradle" \
  :voice:testDebugUnitTest --tests '*PiperVoiceManagerTest.sharedPartialIsKeptWhileAnotherDownloadIsQueued' --rerun-tasks
```

The Piper failure needs CPU contention. It was seen once, with two builds running at once. Don't recreate that on the shared box, because the lock exists to prevent it. Reproduce it on your own machine instead (e.g. with `stress-ng --cpu $(nproc)` running alongside the single-test command).
