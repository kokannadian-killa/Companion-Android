# Flaky unit test audit

**Date:** 2026-10-30 (00:47–01:06, box time UTC-6). **Updated** 2026-10-30 02:30 (UTC-6): `ResumeOverlayTest` failure added under [Seen failing](#seen-failing).
**Main tested:** `c1bb4d6` (origin/main, which includes #87 `dfd6bd5` and #88) for the 3-run audit. The update is against `main` @ `d24c5b0` (#105).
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
| 10 s virtual (30 s wall hang guard) | `ResumeOverlayTest` tests that call `settle`/`waitFor` | Was 5 s wall per wait (`idleFor(20 ms)` + `Thread.sleep(10)` until a 5 s `System.currentTimeMillis()` deadline). Since `feature/resume-overlay-flake` each wait takes up to 500 × `idleFor(20 ms)` of virtual time with no `Thread.sleep`. ChatSession's resume IO hops run on `Dispatchers.Main.immediate` in these tests (`ChatSession.io`), so machine load no longer matters. The one real-IO test waits on conditions with no virtual time passing. A 30 s wall cap guards only against a hang. |
| none | the rest | Plain JUnit 4. No `@Test(timeout)`, no `Timeout` rule, no `withTimeout` in tests. |

- The 5 s limits are per wait, while JUnit reports the whole test's time. So the test duration is an upper bound on any one wait. That bound is conservative: it can over-flag a test but never miss one.
- `ActionsStartup.startupThread?.join(10_000)` in the Actions Robolectric `setUp` is a soft limit. It carries on after 10 s instead of failing.
- `SafetyFollowupsTest` uses `timeoutMs = 1_000` on the code under test, inside `runTest`'s virtual time.
- Every test case was matched: 0 unchecked.

## Flagged tests

**None in these 3 runs.** The closest any test came to its limit was 37%: `ResumeOverlayTest.hintTimesOutAndIsNotShownAgain` and `tappingMayaAsksForAFreshCardAndOpensTheChat` took 1.87 s of a 5 s per-wait bound. That figure is an upper bound, and it includes 3 s of Robolectric virtual-clock idling.

### Seen failing

| Test | Module | Owner | Runs (debug, release) | Worst | Timeout | Likely cause | Suggested fix |
|---|---|---|---|---|---|---|---|
| `ResumeOverlayTest.tappingMayaAsksForAFreshCardAndOpensTheChat` | app | Companion Android Actions | #105 full verify `3599de0`: pass/pass. #105 full verify `8307b0e`: pass/pass. #105 `verify --fast` `e99cfde`: **FAIL**/pass. Rerun of `--fast` on `e99cfde`: pass 1.859 s / pass 1.873 s | FAIL at the 5 s wall-clock wait (suite 20.8 s for 10 tests) | 5 s per wait | See [the analysis below](#resumeoverlaytest-tappingmaya-analysis). | **Fixed (`feature/resume-overlay-flake`):** `ChatSession.io` is injectable, and the test sets `Dispatchers.Main.immediate`. `settle` = up to 500 × `idleFor(20 ms)` with no `Thread.sleep` and a 30 s wall hang guard. All the other `ResumeOverlayTest` tests use it, including the new `settleUsesVirtualTimeAndStaysUnderTheHintTimeout`. `realIoDispatcherHopShowsTheHintAndClearsTheEntry` keeps the real `Dispatchers.IO` hop covered. Each wait that depends on IO polls its condition with `idle()` only, so no virtual time passes and the hint timeout or expiry can't fire, under the same 30 s wall cap. Only the prompt stream gets virtual time. |

#### ResumeOverlayTest tappingMaya analysis

**What failed.** `AssertionError: entry cleared once the card is shown`, from `waitFor` (ResumeOverlayTest.kt:105) called at :167. Before that, the earlier waits for `hint` and `card` had passed, and so had the card assertions.
- **Variant and time:** playDebug, in the #105 `verify --fast` on `e99cfde`. The JUnit suite timestamp is 2026-10-30 08:12:09 UTC (02:12 UTC-6).
- **Box load:** 1-minute load average 11.1 and 5-minute 17.5 at 02:13:50, with other worktrees building.
- **Code:** `e99cfde` is docs-only on top of `8307b0e`, so the code was identical in the two full runs and the rerun, all of which passed.

**The wait.** `waitFor(what, cond)` = `settle(cond)` + `assertTrue`. `settle(until)` loops until `System.currentTimeMillis()` reaches now + **5 000 ms** of wall time. Each pass does `shadowOf(mainLooper).idleFor(20 ms)` (20 ms of virtual time), checks the condition, then `Thread.sleep(10)`. After the deadline it does one `idle()` and returns. The condition here is `pending.get() == null`: the `PrefsPendingResumeStore` entry has been removed.

**What has to happen after the card is visible.**
1. **Stream the card text on the main looper.** `ChatController.offerResume` → `runTurn("")` sets the card first (`setPending`, which is why `card` passes). It then streams the prompt with one `delay(streamChunkDelayMs = 25)` per word. That runs on `Dispatchers.Main.immediate`, which is the paused Robolectric main looper, so it moves only as fast as `settle` advances virtual time: 20 ms per loop pass.
2. **Clear the entry on a real thread.** `runTurn` then calls `busy(false)` and returns, and `ResumeCoordinator.card()` calls `clear(offer)`. ChatSession's `clear` is `withContext(Dispatchers.IO) { clearResumeOffer(it) }`: a hop to a **real** `Dispatchers.IO` thread that does `clearIfSame` and a SharedPreferences `remove`. (`ready()` made the same IO hop earlier.)

So the condition needs both enough loop passes, each advancing 20 ms of virtual time, and the OS to schedule a real IO thread, all within 5 s of wall time. Under heavy CPU contention each pass gets slower: Robolectric idling, the 10 ms sleep, and the GC from 2 Gradle workers plus other builds. The IO thread may also wait for a core. *Hypothesis* (not reproduced): the deadline passed before the stream finished or the IO clear ran. It's the same class of flake as Piper below: a real `Dispatchers.IO` hop bounded by wall time.

**Suggested fix** (test seam plus a virtual-time wait; no product behaviour change):
1. **Make the IO hop deterministic.** Give `ChatSession` an injectable IO dispatcher, e.g. `@VisibleForTesting internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO`, used by `resume`'s `ready` and `clear`. `ResumeOverlayTest.setUp` sets it to `Dispatchers.Main.immediate` and `tearDown` restores it. The whole get_app resume chain then runs on the paused main looper, which also removes the stuck-`checking` case that `resetForTests()` works around.
2. **Bound `settle` by virtual time, not wall time.** For example, `repeat(500) { shadowOf(mainLooper).idleFor(Duration.ofMillis(20)); if (until()) return }`, which is 10 s of virtual time and needs no `Thread.sleep`. Keep a generous wall-clock cap (e.g. 30 s) only as a hang guard.
3. **Don't use `runToEndOfTasks()` / `ShadowLooper.runUiThreadTasksIncludingDelayedTasks()` here.** They would also fire every delayed task on the main looper. That includes the overlay's 12 s `RESUME_HINT_MS` bubble timeout (`showBubble`) and the ToolRegistry's 2-minute approval expiry (a `delay` in the Main-dispatcher session scope, `expiryScope = scope`), so the card would expire before the assertion.

**Stopgap** if the seam has to wait: raise `settle`'s wall cap from 5 s to 30 s. It only guards against a hang.

**Reproduce on your own machine, not the shared box:**

```bash
stress-ng --cpu "$(nproc)" --timeout 15m &     # CPU contention
for i in $(seq 1 20); do
  ./gradlew --no-daemon --max-workers=2 :app:testPlayDebugUnitTest \
    --tests '*ResumeOverlayTest.tappingMayaAsksForAFreshCardAndOpensTheChat' --rerun-tasks || break
done
kill %1
```

`:app:testPlayDebugUnitTest` is the app's debug unit-test task (flavor `play`, see docs/CONTRIBUTING.md). Use `:app:testPlayReleaseUnitTest` for the release variant. With fix 1 and fix 2 in place, the loop should pass under the same load.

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
