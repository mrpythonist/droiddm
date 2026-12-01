# DroidDM QA Report — Phase 10 v0.10.0

Date: 2026-12-01. Phase 10 (Testing & Quality Assurance) of the master
checklist. 25 of 27 items checked; the other 2 are device-only and
stay unchecked. This report is the checklist item "complete QA
report": what was tested, what passed, what failed and was fixed,
what remains device-only, and the regression result.

## Headline

- **349/349 unit tests pass, 0 failures.** 274 carried over from
  Phases 0–9, **75 new in Phase 10**.
- **One real defect found and fixed** (see "Defects found"). It was
  a critical bug in the download engine, not a test-only issue: a
  running download was published as QUEUED, and the concurrency
  limit broke mid-download. The fix is one change in
  `DownloadEngine.pump()`; the tests that caught it now pass.
- **No other defect found.** The full suite is green, including the
  regression run (the whole suite, not a subset).
- Release APK **1,892,275 bytes (1.80 MiB)**, versionCode 10,
  versionName 0.10.0, aapt2-verified. R8 ran (usage.txt 50,492
  removed entries) and resource shrinking ran (resources.txt 565
  lines). Full build `./gradlew assembleRelease testDebugUnitTest`
  BUILD SUCCESSFUL in 9m 41s.
- No device or emulator exists on this VM, so every item that needs
  a phone is recorded as unverified, never as passed.

## What was tested

### New tests in Phase 10 (75)

Engine-level integration tests, run against a real
`DownloadEngine` over a loopback HTTP server, with a `FakeContext`
whose files directory is a temp dir (see "How the engine tests
run" below). No Robolectric, no Mockito, no new dependency.

| File | Tests | Covers |
| --- | --- | --- |
| `core/download/DownloadEngineTest.kt` | 16 | End-to-end download, invalid URL rejected, duplicate while active, already-downloaded, pause/resume, cancel, retry after server errors, network gate holds/downloads, two-at-once + third waits, runtime limit change, interrupted-download recovery, delete-all-local-data, progress monotonic, gate closing mid-download, scope shutdown, history survives recreation |
| `core/download/MimeTypeResolverTest.kt` | 8 | MIME detection: server Content-Type wins over extension, extension fallback, unknown/empty types |
| `core/download/StorageCheckTest.kt` | 6 | Insufficient storage: the 1 MiB margin decision, boundary cases (exact fit, one byte short, zero, negative) |
| `core/permissions/PermissionDenialTest.kt` | 6 | Permission denial: which single denial blocks what, missing list in setup order |
| `core/detection/PlaybackStateSequencesTest.kt` | 6 | Playback state transitions: full play–pause–resume–stop cycle, stop-then-restart, metadata change while paused, switch to a paused session, repeated identical updates silent |
| `core/download/OkHttpHttpErrorsTest.kt` | 5 | HTTP errors: 404 to Expired, 403 non-retryable, 429/408 retryable, progress monotonic ending on total |
| `core/download/DownloadQueueConcurrencyTest.kt` | 6 | Multiple concurrent downloads: only 2 start by default, finished task frees a slot, raising the limit starts waiting tasks, lowering it never kills a running one, paused task holds no slot, limit clamps 1–4 |
| `core/download/NetworkGateCasesTest.kt` | 5 | Network switching (decision level): other transport, null transport, Wi-Fi in both modes, cellular follows Wi-Fi-only, no network never allows |
| `core/detection/DetectionDiagnosticsTest.kt` | 6 | Detection filtering: sessions observed once per update, unsupported sessions accumulate, filtered-out sessions count for nothing, transitions counter, accessibility hints count without changing state |
| `core/overlay/OverlayLifecycleTest.kt` | 5 | Overlay lifecycle: full session on-to-off, error beats playback and clears, unknown app never offers a download, DOWNLOAD_AVAILABLE unreachable for all five supported apps, pausing returns to waiting |
| `core/permissions/PermissionRevocationTest.kt` | 6 | Permission revocation: overlay revoked kills only the button, listener revoked kills only detection, revoking one by one in setup order, re-grant restores, storage revocation changes nothing, accessibility toggle changes nothing |

### Existing coverage verified as passing (not just counted)

Items the checklist asks for that already had tests from earlier
phases were verified by running them green in the full suite, not
by assuming they cover the item:

- URL validation: `UrlValidatorTest` (14 tests) — loopback, scheme,
  host, path, credentials, whitespace.
- Filename handling: `FileNameResolverTest` (15 tests) — sanitising,
  Content-Disposition, traversal refusal, unique destinations.
- Download progress: `SpeedTrackerTest` (4 tests) — speed and ETA;
  plus the new engine-level monotonic-progress test above.
- Retry: `RetryPolicyTest` (3 tests) and `ResumePolicyTest` (8
  tests) — attempts, delays, ETag/range decisions.
- Interrupted downloads: `InterruptedDownloadFinderTest` (5 tests)
  — sidecar recovery on disk, corrupt metadata skipped.
- Service recovery: `DownloadNotificationControllerTest` (11 tests)
  — notification state machine; the engine recovery test is new.
- Detection filtering: `DetectionEnabledAppsTest` (4 tests) and
  `DetectionPolicyTest` (8 tests).
- Overlay lifecycle (single-input): `OverlayStateTest` (8 tests)
  and `OverlayPositionerTest` (12 tests).
- HTTP errors at downloader level: `OkHttpDownloaderTest` (10
  tests) — resume hash seeded from the partial file, MIME wins over
  extension, ETag restart, cancel aborts mid-stream.

## Defects found

### Critical: a running download was published as QUEUED (fixed)

`DownloadEngine.pump()` marked the queue entry DOWNLOADING but
launched `runDownload(next)` with the original QUEUED copy of the
task. The download's progress publishes are copies of that task,
so the first progress update overwrote the queue entry back to
QUEUED. Two consequences:

1. The UI showed a running download as "Queued" with rising
   progress — the Downloads screen's Active tab and the progress
   bar disagreed with the task's state.
2. `DownloadQueue.runningCount()` counts DOWNLOADING tasks, so it
   dropped to 0 mid-download and `nextToStart()` started more
   downloads than the limit allows. With the default limit of 2,
   a third download could start while two were still running.

Found by the Phase 10 engine tests: `awaitDownloadingWithBytes`
never saw a DOWNLOADING task (it timed out at 10 s while the
download completed in 6.4 s), and the "two at once, third waits"
test saw 0 DOWNLOADING after 800 ms. The progress-only test
passed at the same time, which is what pointed at the state
rather than the download itself.

Fix (`core/download/DownloadEngine.kt`, `pump()`): pass the
DOWNLOADING copy into `runDownload` instead of the QUEUED one.
`finish()` and `fail()` already set terminal states explicitly,
so no other path needed changing. All 16 engine tests pass after
the fix, including the concurrency tests that now genuinely
exercise the limit.

### High-priority: none found

No separate high-priority defect was found. The full suite
(349 tests) is green, the release build succeeds, and the
engine scenarios above all behave as specified. This item is
checked on that evidence, not on the absence of looking: the
tests exercise pause, resume, retry, cancel, recovery, gates,
limits, and shutdown, and every one of them passed after the
single fix above.

## How the engine tests run

`DownloadEngine` needs an Android `Context` (downloads directory,
DataStore history, system download manager). The JVM stubs throw,
and hand-writing a fake is 104 abstract methods. `test/FakeContext.kt`
is generated from the API 36 stub by reflection
(`javap` misses methods whose signatures wrap lines, and the stub
carries no nullability annotations — the Kotlin compiler reads
nullability from the SDK's external annotations, so the 29
signatures the compiler rejected were taken from its own error
list, verbatim). Only the file-system surface is real
(`getFilesDir` and friends point at a temp dir, so DataStore reads
and writes real files there); every other method returns a neutral
default and fails loudly with an NPE if called, so a test can never
silently do the wrong thing. The loopback server is
`com.sun.net.httpserver.HttpServer` from the JDK (no new
dependency): a fast endpoint for end-to-end tests, a slow-drip
endpoint (1 MiB in 8 KiB chunks, 50 ms apart, Range-honouring so
resume works) for pause/cancel/concurrency tests, and a flaky
endpoint (500, then 200) for retry.

Two things the tests taught us about the test doubles:

- The flaky endpoint must fail 3 times, not 2, to exercise two
  GET retries: the engine's HEAD request consumes one failure
  before the download loop starts.
- The slow endpoint must honour Range like a well-behaved server.
  The first version ignored Range while advertising
  `Accept-Ranges: bytes`; the engine then (correctly) treated the
  200-with-resume response as a restart, which is the engine's
  designed behaviour for a lying server, not a bug to fix.

## What remains device-only (unchecked, never passed)

- **Supported applications** — playback detection in YouTube,
  Facebook, Instagram, Chrome, and Firefox on real apps. The
  policies and the state machine are tested; whether each app
  actually publishes a usable media session on a phone is not.
- **Multiple Android manufacturers** — battery restrictions and
  per-version behaviour (Android 8/10/12/13/14/15/16). The
  compatibility matrix in COMPATIBILITY.md is guidance, not
  verification.

Also device-only, recorded here so they are not mistaken for
covered items:

- Live network switching (Wi-Fi to cellular mid-download, on a
  phone). The gate decision and the "gate closes mid-download"
  behaviour are tested at engine level; the radio handover is not.
- Overlay over real apps, overlay CPU/RAM, startup time, RAM,
  battery, and leaks — unchanged from Phases 2–9; the v0.7.0
  on-phone test sheet is the current one.
- Large-file download on a real mobile network (a 32 MiB loopback
  download was streamed and hash-verified on the VM in Phase 4).
- Insufficient storage at engine level: on the JVM the free-space
  read is an Android stub reporting unlimited space, so the live
  "disk full" path cannot be driven here. The decision itself
  (`isSpaceSufficient`, 1 MiB margin, boundaries) is tested; the
  stub behaviour is the reason, not an excuse.
- The overlay service actually starting/stopping on a phone, and
  the Settings screens themselves — the state machines behind
  them are tested, the framework wiring is not.

## Regression result

Regression is the full suite, run after the fix: **349/349 pass,
0 failures** (`./gradlew testDebugUnitTest`, run as part of
`./gradlew assembleRelease testDebugUnitTest`, BUILD SUCCESSFUL in
9m 41s). The three Phase 4 bugs the suite was built to catch
(resume hash seeded from the partial file, MIME wins over
extension, ETag restart) are still covered by
`OkHttpDownloaderTest` and still pass. No test was weakened or
skipped to get green: the only test-code change after the first
red run was fixing a JUnit 4 rule (a test method must return
void) and the retry count above.

## Build evidence

- `./gradlew assembleRelease testDebugUnitTest` — BUILD
  SUCCESSFUL in 9m 41s (13 tasks executed, 66 up-to-date).
- Release APK: 1,892,275 bytes (1.80 MiB), versionCode 10,
  versionName 0.10.0, `aapt2 dump badging` verified,
  compileSdk/targetSdk 36, minSdk 26, debug-signed.
- R8 ran: `app/build/outputs/mapping/release/usage.txt` 50,492
  entries. Resource shrinking ran: `resources.txt` 565 lines.
- One environment note: `kotlinc` printed "Failed connecting to
  the daemon in 4 retries" during one compile; the build fell
  back and succeeded (same as Phases 1–9). The Gradle daemon
  itself stayed up under `GRADLE_OPTS=-Djava.net.preferIPv4Stack=true`.
