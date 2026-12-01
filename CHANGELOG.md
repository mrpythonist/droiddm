# Changelog

## v1.0.0 — 2026-12-01 (Phase 11: Production Release)

The first production release. No new behaviour: this phase
finalizes what is already built and prepares everything Aqib needs
to sign, publish, and tag it.

### Finalized

- **Branding:** app name "DroidDM", tagline "Floating download
  assistant", amber `#FFB300` on dark `#121212` throughout.
- **Launcher icon:** finished adaptive icon — amber download arrow
  dropping into a tray, inside the safe zone, on the dark
  background.
- **Release signing:** `signingConfigs.release` reads the keystore
  from `droiddm.keystore.*` properties (or `DROIDDM_*` environment
  variables) and falls back to the debug key when none is
  configured, so the build stays measurable on this machine. The
  keystore itself is Aqib-only: never created here, never
  committed. Exact `keytool` commands are in RELEASE_CHECKLIST.md.
- **Privacy policy:** PRIVACY.md finalized at v1.0.0 and
  re-verified against the code.
- **Play listing drafts:** short and full description, Data safety
  answers (no data collected, no data shared), content
  classification (expected rating Everyone),
  AccessibilityService disclosure, and a permission-by-permission
  policy review, all in PLAY_LISTING.md. Screenshot shot list and
  promotional-asset specs included; no screenshots were produced
  (no device on this machine) and none were faked.
- **Release checklist:** RELEASE_CHECKLIST.md splits all 23 Phase
  11 items into done here (10), prepared for Aqib, and Aqib-only
  (13): signed APK/AAB, install and upgrade verification,
  screenshots, Play submission, and the v1.0.0 tag.

### Verification

- `./gradlew assembleRelease bundleRelease testDebugUnitTest`:
  BUILD SUCCESSFUL in 7m 17s. **349/349 unit tests pass, 0
  failures.** Release APK **1,892,263 bytes (1.80 MiB)**, AAB
  **4,380,187 bytes (4.18 MiB)**, versionCode 11, versionName
  1.0.0, compileSdk/targetSdk 36, minSdk 26, aapt2-verified.
  Verified debug-signed (apksigner shows the Android Debug
  certificate) — measurement only; the signed release is Aqib's
  build with his keystore. R8 ran (usage.txt 50,492 entries),
  resource shrinking ran (resources.txt 565 lines).

## v0.10.0 — 2026-12-01 (Phase 10: Testing & Quality Assurance)

A testing phase: the suite grew from 274 to **349 tests, all
passing**, and the testing found one real defect in the download
engine and fixed it. Nothing about what the app does changed,
except that a running download is now reported as running.

### Tested

- **75 new tests.** Engine-level integration tests run a real
  `DownloadEngine` against a loopback HTTP server, with a
  `FakeContext` whose files directory is a temp dir so DataStore
  works on the JVM: end-to-end download, duplicate and
  already-downloaded, pause/resume, cancel, retry after server
  errors, the network gate, concurrency limits, interrupted
  recovery, delete-all, progress, scope shutdown, history
  persistence. Plus pure-logic coverage for playback state
  sequences, detection filtering, overlay lifecycle, permission
  denial and revocation, MIME detection, HTTP errors, and
  insufficient-storage decisions. Full list in QA_REPORT.md.
- **Regression: 349/349 pass, 0 failures.** The three Phase 4
  bugs the suite was built to catch (resume hash, MIME wins over
  extension, ETag restart) are still covered and still pass.

### Fixed

- **A running download was published as QUEUED.** `pump()` marked
  the queue entry DOWNLOADING but launched the download with the
  original QUEUED copy, so the first progress update overwrote
  the queue entry back to QUEUED. The Downloads screen showed a
  running download as "Queued", and the concurrency limit broke
  mid-download (`runningCount()` dropped to 0). Fixed by passing
  the DOWNLOADING copy into `runDownload`. Found by the new
  engine tests, not by inspection.
- No other defect was found: no separate high-priority defect
  exists, recorded explicitly in QA_REPORT.md on the evidence of
  the green suite.

### Not tested (needs a real phone)

- Supported applications (playback detection in YouTube,
  Facebook, Instagram, Chrome, Firefox on real apps) and multiple
  Android manufacturers. Both stay unchecked in the Phase 10
  checklist. Live network switching, overlay over real apps,
  startup time, CPU, RAM, battery, and leaks remain unverified;
  the v0.7.0 on-phone test sheet is the current one.

## v0.9.0 — 2026-12-01 (Phase 9: Performance & APK Optimization)

A measurement phase: the app was audited, measured, and documented.
Nothing about what it does changed; what changed is that the size,
the dependencies, and the background behaviour are now proven with
numbers instead of assumed.

### Measured

- Universal release APK **1,892,267 bytes (1.80 MiB)**; Android App
  Bundle **4,380,176 bytes (4.18 MiB)**. Estimated Play Store
  delivery is about **1.57 MB per ABI** (arm64-v8a 1,571,333,
  armeabi-v7a 1,570,438, x86_64 1,571,242, x86 1,571,374 bytes,
  measured with bundletool 1.18.1). The 10 MB per-ABI target is met
  with room to spare. Full breakdown in PERFORMANCE.md.
- Single dex, 20,137 method references (no multidex). Native code
  is two libraries from dependencies, under 18 KB per ABI. The
  largest single asset is OkHttp's public-suffix list (41 KB).
- R8 and resource shrinking verified actually running: 50,492
  removed entries in `usage.txt`, 565 lines in `resources.txt`.

### Changed

- Dependency cleanup: the explicit `lifecycle-viewmodel-compose`
  declaration is gone (no ViewModel exists in the app), `ui-graphics`
  is gone as an explicit declaration (it arrives transitively through
  Compose UI), and `ui-tooling-preview` moved to debug-only (no
  `@Preview` exists anywhere). Honest accounting: the release APK
  shrank by 545 bytes. R8 had already been stripping the unused
  classes, so this is a truthful dependency graph, not a size win.
- One genuinely unused string removed. Platform 37 re-checked:
  Google still has not published it, so compileSdk stays 36, the
  Compose BOM stays 2025.12.01, and OkHttp stays 4.12.0.
- Startup and background work audited from the code: no blocking
  work on the main thread at launch, no timers, no polling loops,
  no wake locks except while a download actively runs.

### Not measured (needs a real phone)

- Cold and warm startup time, idle and overlay CPU, RAM, battery,
  and memory leaks. These stay unchecked in the Phase 9 checklist
  and are marked unmeasured in PERFORMANCE.md, never invented.

## v0.8.0 — 2026-12-01 (Phase 8: Security & Privacy)

A hardening phase: no new download features, but the download path
is safer and the app says plainly what it does with your data.

### Added

- Manual redirect handling (`core/security/RedirectPolicy`): the
  engine no longer lets OkHttp follow redirects on its own. At most
  five hops, no HTTPS-to-HTTP downgrade, each target re-validated
  as a downloadable link. A refused redirect fails with a readable
  reason instead of silently following somewhere unsafe.
- URL redaction (`core/security/UrlRedactor`): exception messages
  have their links stripped to scheme, host, and path before they
  are shown or stored, so signed tokens in a query string never
  leak into an error message.
- Permission audit (`core/security/PermissionAudit`): every declared
  permission with its grant, what uses it, and why. The Permissions
  screen lists the install-time permissions under "Other
  permissions". The audit found nothing unnecessary, so nothing was
  removed.
- "Delete all my data" (Settings, Privacy): cancels running
  downloads, deletes every task, partial file, history record, and
  setting. Files already saved to Downloads or a picked folder are
  yours and stay. App backup is off (`allowBackup=false`), so local
  data is never copied to a cloud backup.
- Privacy policy (`PRIVACY.md`) and an in-app privacy screen
  (Settings, Privacy), in the same words: local-only data, network
  only to links you supply, no analytics or ads, and your
  responsibility for what you download. It states plainly that
  Phase 8 was a code self-audit, not a penetration test and not
  legal advice.
- Accessibility-service, copyright, and platform-terms reviews,
  recorded in TECHNICAL_DECISIONS.md section 21. The service was
  re-verified hints-only (no content retrieval, no gestures, no
  taps); the app does no screen recording and collects no screen
  content beyond the two documented detection cases.


## v0.7.0 — 2026-12-01 (Phase 7: Android System Integration)

Downloads now survive the background. A dataSync foreground service
keeps an active download running while you use another app, with
progress, completion, and failure notifications on two new channels
(and Pause/Cancel actions in the notification). Completed files go
to the location you choose in Settings — the public Downloads folder
or a folder you pick — instead of only the app-private folder. A
restart tells you which downloads are waiting paused. Settings shows
battery-optimization state and guidance for the manufacturers known
to stop background apps.

### Added

- Download foreground service (`core/system/DownloadForegroundService`):
  type `dataSync`, started when a download starts and stopped by
  itself when nothing is downloading. `START_STICKY`, so a system
  kill brings it back to re-check the task list. Starting it from
  the background is restricted on Android 12+, so the application
  catches the failure and the download keeps running in the app
  process, as before.
- Download notifications (`core/system/`): two channels
  (`droiddm_download_progress`, low importance, and
  `droiddm_downloads`, default importance), a pure controller that
  turns task snapshots into progress/completed/failed/dismiss
  events, and a notifier that posts them. The three notification
  choices from Settings gate what is posted; turning progress off
  shows a minimal foreground notification instead of live progress,
  because Android requires one while a service runs.
- Notification actions: Pause and Cancel from the progress and
  foreground-service notifications, through `DownloadActionReceiver`.
- MediaStore publishing (`core/system/MediaStorePublisher`): finished
  files are copied to the public Downloads folder — through
  MediaStore on Android 10+ (inserted as pending, un-pended on
  completion), through the legacy public folder on Android 8–9 with
  the storage permission. A failed publish keeps the app-private
  file. The details screen says where each finished file ended up.
- SAF folder (`core/system/SafPublisher`): a folder the user picks in
  Settings, kept with a persisted URI permission; no storage
  permission needed on any version. A revoked grant falls back to
  the app-private folder, with a reason.
- Boot handling (`core/system/BootReceiver` + `InterruptedDownloadFinder`):
  after a restart, one notification says how many downloads are
  waiting paused. It never starts a service or resumes anything;
  the engine re-queues them as paused on the next launch, and
  resuming is the user's tap.
- Battery guidance (`core/system/BatteryOptimization`): Settings shows
  whether the system lets DroidDM ignore battery optimizations,
  links to the system battery settings, and notes Samsung, Xiaomi,
  Huawei, Oppo/Realme/OnePlus, Vivo, and Asus. The app does not
  request the exemption itself.
- Version gates (`core/system/PlatformCapabilities`): pure functions
  of the API level for the notification permission (33+), the
  foreground-service type (29+), the background service-start
  restriction (31+), MediaStore.Downloads (29+), and the legacy
  public folder (26–28). Unit-tested across the matrix.
- COMPATIBILITY.md: the Android version matrix, the foreground
  service requirements, storage behaviour per version, the
  manufacturer battery table, and what is verified versus what
  still needs a phone.
- Permissions screen: a storage row on Android 8–9 only, with a
  runtime prompt.

### Changed

- The download-location setting is real now: public Downloads and
  a chosen folder both work, and the Settings screen no longer
  calls them a future phase. A choice that cannot be honoured falls
  back to the app-private folder, and the screen says why.
- The notifications note in Settings now says what actually
  happens: a minimal notification is required while a download
  runs in the background.
- History records carry the published file's Uri, so the details
  screen can say where a finished file went. Old records decode
  with no Uri.
- The build waited twice on loopback permission approvals (Gradle
  daemon, then the test worker); both were approved and the build
  ran through. The kotlinc "Failed connecting to the daemon in 4
  retries" messages appeared again during compiles; the build fell
  back and succeeded, as in Phases 1–6.

### Honest limits

- The per-version tests (Android 8, 10, 12, 13, 14, 15, 16) and the
  manufacturer battery test are unchecked: they need real devices
  or an emulator, which this VM does not have. The version gates
  are unit-tested and the merged manifest is verified, but live
  behaviour on those versions is not.
- Unverified live: a download surviving while the app is
  backgrounded or swiped away, the notifications appearing, pause
  and cancel from a notification, the post-restart notification,
  files appearing in the public Downloads folder or a picked folder,
  and the storage-permission flow on Android 8–9.

## v0.6.0 — 2026-12-01 (Phase 6: User Interface)

The app now has its real screens. The dashboard shows live status, a
summary, a new-download entry point, and the active downloads. The
Downloads screen has Active / Paused / Done / Failed tabs and a
details screen per download. The Settings screen edits the floating
assistant, detection per app, simultaneous downloads, Wi-Fi only,
download location, notifications, and privacy. Every screen reads the
real engine and the real detection snapshot; every setting that claims
to change behaviour does (the two honest exceptions are recorded
below).

### Added

- Dashboard (`ui/home/HomeScreen`, rebuilt): live status card with the
  now-playing line, Active / Done / Failed summary, new-download entry
  point, active-download preview (at most three, with a link to all),
  floating-button switch, and footer links. A `LazyColumn` with
  derived counts.
- Downloads screen (`ui/downloads/`): four tabs over the one live task
  list, each with its own empty state; rows keyed by task id; tapping
  a row opens its details screen.
- Download details screen: file name, source link, state, size,
  progress, speed and time left while running, failure reason, SHA-256
  and finish time when done, and the controls that fit the state.
  A history record shows the same fields with no controls.
- Settings screen (`ui/settings/SettingsScreen`): floating-assistant
  switch and button-position reset; detection status with links to the
  system Settings pages and one toggle per supported app; simultaneous
  downloads (1-4, applied to the queue live); Wi-Fi only (the engine
  will not start a download off Wi-Fi while it is on); download
  location; three notification choices; clear-history with a
  confirmation dialog; privacy note.
- One shared download row (`ui/components/DownloadRow`) used by the
  dashboard, the Downloads screen, and the panel, replacing the two
  private copies. One shared formatter (`ui/format/Format`).
- Dark-first design tokens: spacing scale (`DroidDMSpacing`) and the
  missing medium title and small headline styles.

### Changed

- Bottom navigation (Dashboard / Downloads / Settings), text-only:
  no icon dependency was added for three glyphs.
- Per-app detection can now be turned off in Settings; the detection
  hub drops that app's sessions and accessibility hints.
- The panel is rebuilt on the shared row, spacing, and typography;
  its honest-state behaviour is unchanged.
- `TabRow` replaced with `PrimaryTabRow` (the old API is deprecated
  in Material 3 1.4.0); two `!!` warnings cleaned up.

### Honest limits

- Download location: only the app-private folder is selectable. The
  public Downloads folder is shown as arriving in Phase 7.
- Notification choices are stored now and applied when the channels
  arrive in Phase 7.
- Wi-Fi only gates starting a download; a download already running is
  not stopped by it.
- How the screens look and feel on a phone is unverified (no device
  on this VM).

## v0.5.0 — 2026-12-01 (Phase 5: Media and Download Integration)

Detection and downloads are connected. Tapping the floating button
opens a download panel that shows what is playing and where it comes
from, checks a link before offering a download, and starts a real
download only for a validated direct file. Links can be typed in or
shared from another app. A YouTube, Facebook, or Instagram link, a
web page, or a protected stream is refused with a plain explanation
instead of a download button.

### Added

- `DownloadPanelActivity` + `DownloadPanelScreen`: the contextual
  download action panel. Now-playing line with the source app, manual
  link input with a Check link step, a validated-file card (name, type,
  size) with the Download button, and the live task list from the
  engine. Single top, so a second tap or share reuses the open panel
  with the new link.
- `DownloadCandidateValidator`: HEAD-only link check. Ready only for a
  real direct file. YouTube, Facebook, and Instagram watch/share links
  are refused by host before any network call; HLS (`.m3u8`) and DASH
  (`.mpd`) are refused as protected streams; a web page is refused as
  a web page. A server that refuses HEAD falls back to the extension
  alone; anything still unrecognised stays unchecked, never guessed.
- `MediaTypeClassifier`: file vs web page vs protected stream, from
  the server MIME type and the extension. The server's MIME type wins
  over a disagreeing extension.
- `SharedUrlExtractor`: pulls links out of shared text, stripping
  sentence punctuation from the end of a pasted URL.
- `PanelStateResolver`: one panel decision from the detection snapshot
  plus the candidate check. The Download button exists only in
  `CandidateReady`; every other state shows the honest reason.
- Share menu: `MainActivity` is the `ACTION_SEND` target (single top)
  and forwards the first link in shared text to the panel.

### Changed

- Tapping the floating button opens the download panel instead of the
  app. The button icon still turns green while playback is detected;
  the colour is an indicator, never a promise of a download.
- `DetectionPolicy.downloadAvailability` is now documented as the
  detection-only answer; Phase 5 refines it in `PanelStateResolver`.

## v0.4.0 — 2026-12-01 (Phase 4: Download Engine)

DroidDM can download real files. The engine downloads direct HTTP and
HTTPS resources the user supplies, with pause, resume, retry, queueing,
progress, speed, ETA, and history. It streams to disk, never loads a
whole file into memory, and refuses unsafe names and paths.

### Added

- `DownloadTask`, `DownloadState`, and `DownloadError`: the task model.
  Errors are typed (invalid URL, HTTP error, expired, network,
  insufficient storage, integrity mismatch, unknown) and say whether a
  retry could help.
- `UrlValidator`: http/https only, no credentials, no whitespace,
  fragment stripped, scheme and host lowercased.
- `OkHttpDownloader`: streams in 8 KiB chunks, HEAD first (content
  length, MIME type, ETag, Accept-Ranges), Range resume with an
  `If-Range` ETag check, SHA-256 hashed while streaming. A changed
  ETag or a 200/416 answer restarts the file instead of corrupting it.
- `ResumePolicy`: the Range/If-Range decision and Content-Range
  parsing, unit-tested.
- `RetryPolicy`: 3 attempts, exponential 1 s / 2 s / 4 s backoff, cap
  30 s. Only network errors, 408, 429, and 5xx retry.
- `SpeedTracker`: rolling 5-second speed window and ETA, unit-tested.
- `FileNameResolver`: Content-Disposition (`filename*=` RFC 5987 first,
  then `filename=`), URL last segment, `download` fallback. Names are
  sanitised, unique on collision, and the server's Content-Type wins
  over a disagreeing URL extension. `safeDestination` refuses any name
  that would escape the downloads directory.
- `MimeTypeResolver`: extension/MIME lookups for the supported formats.
- `DownloadQueue`: 2 concurrent downloads, duplicate detection on the
  normalised URL while a task is active.
- `DownloadEngine`: queue, workers, HEAD-first start, free-space check
  before writing, pause (partial file plus `.meta` sidecar kept),
  cancel (partial deleted), retry from scratch, and recovery of
  interrupted downloads as PAUSED on the next launch.
- `DownloadHistoryStore`: history in a second DataStore Preferences
  file as JSON, capped at 100 records, corrupt entries skipped. No
  Room: history is one append-mostly list. `MiniJson` is a tiny strict
  JSON writer/parser written for this, so no JSON library was added.
- `SystemDownloadManager`: hand-off to the system DownloadManager for
  plain direct downloads, with status and failure mapping.
- `IntegrityVerifier`: SHA-256 verification and `Digest` header
  parsing (SHA-256 only; MD5 ignored).
- Home has a minimal download card: a URL field and live task rows
  with progress, speed, ETA, and Pause/Resume/Cancel/Retry/Dismiss.
  The full downloads screens arrive in Phases 5-6.
- OkHttp 4.12.0 added as a dependency. OkHttp 5.5.1 was the pinned
  version, but its Android artifact requires compileSdk 37, which
  Google has not published; 4.12.0 is the last 4.x release and covers
  everything this engine needs. See TECHNICAL_DECISIONS.md section 17.

### Verified in Phase 4

- `./gradlew assembleRelease testDebugUnitTest`: BUILD SUCCESSFUL in
  13m 4s (2026-12-01).
- 144/144 unit tests pass (77 new Phase 4 tests: UrlValidator 14,
  FileNameResolver 15, ResumePolicy 8, RetryPolicy 3, SpeedTracker 4,
  DownloadQueue 5, history/metadata/codec 12, IntegrityVerifier 4,
  MiniJson 3, SystemDownloadManager 2, OkHttpDownloader 10; plus 67
  carried over).
- OkHttpDownloader integration tests run against a real loopback HTTP
  server: full download with hash verification, resume from a partial
  file, restart on a changed ETag, 410 expiry, 500 error, truncated
  stream, and a 32 MiB streaming download hash-verified without loading
  the file into memory.
- Release APK: 1,726,860 bytes (1.65 MiB), versionCode 4, versionName
  0.4.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2
  verified. R8 ran (48,020 removed entries) and resource shrinking ran.
  Up 373,375 bytes from v0.3.0 (OkHttp, okio, and the engine); still
  well under the 10 MB target.
- Three real bugs found and fixed by the tests: the resume hash only
  covered newly streamed bytes, not the bytes already on disk; the
  server MIME type did not win over a disagreeing URL extension; and
  the loopback test server sent no Content-Length on HEAD.

### Known limitations

- Downloads run on the application coroutine scope. The `dataSync`
  foreground service and its progress notification arrive in Phase 7,
  so a download pauses if the system kills the app process, and
  resumes from its partial file on the next launch.
- Files go to the app-private files directory. The public Downloads
  folder and a user-chosen folder arrive in Phase 7 with the
  download-location setting.
- Large-file behaviour on a real mobile network, and the full-disk
  refusal path, were not exercised live: no device on this VM. The
  32 MiB loopback test proves streaming and hashing, not real-network
  behaviour. "Test large file downloads" stays unchecked for that
  reason.
- The engine retry loop uses the unit-tested RetryPolicy but was not
  exercised end to end against a flaky server through the engine.

## v0.3.0 — 2026-12-01 (Phase 3: Playback Detection Engine)

DroidDM can see what is playing. Media sessions are observed through
the notification-listener gateway, the overlay button turns green while
playback is detected, and Home shows the live now-playing state. No
download is offered from detection: no app exposes a downloadable file.

### Added

- `PlaybackDetectionService`: a `NotificationListenerService` that
  exists only as the media-session gateway. Its notification callbacks
  are deliberately empty; notification content is never read.
- `MediaSessionObserver`: `getActiveSessions()` with the listener
  component, `OnActiveSessionsChangedListener`, and a callback per
  controller. No polling. A revoked listener is reported as an error,
  not a crash.
- `PlaybackStateMachine`: pure start/pause/resume/stop/metadata-change
  logic with dedup and app switching, unit-tested.
- `DetectionPolicy`: the per-app table (YouTube, Facebook, Instagram,
  Chrome, Firefox) with metadata expectations and honest download
  availability. See README for the table.
- `DetectionHub` and `DetectionEngine`: the app-wide detection state
  as a `StateFlow`, with an in-memory diagnostics log (capped at 50
  events) and counters.
- `OverlayState`: the overlay phase machine (DISABLED / WAITING /
  PLAYBACK_DETECTED / POTENTIAL_MEDIA / DOWNLOAD_AVAILABLE /
  DOWNLOAD_UNAVAILABLE / ERROR). DOWNLOAD_AVAILABLE is unreachable in
  this phase by design.
- Narrow accessibility service (`DroidDMAccessibilityService`): off by
  default, window-state/content changes only, five supported apps only,
  no window content, no gestures, no clicks. Events are hints only and
  never change playback state. An optional Permissions row discloses it.
- Home now shows live detection state and a now-playing line with an
  honest "no downloadable file" note.

### Verified in Phase 3

- `./gradlew assembleRelease testDebugUnitTest`: BUILD SUCCESSFUL in
  10m 32s. 67/67 unit tests pass (48 new).
- Release APK 1,353,485 bytes (1.29 MiB), versionCode 3, versionName
  0.3.0. R8 ran (43,406 removed entries), resource shrinking ran; the
  merged manifest holds both new services with their bind permissions.

### Known limitations

- Per-app playback detection is unverified on a real device (YouTube,
  Facebook, Instagram, Chrome, Firefox). Those tests are Aqib-only.
- The accessibility service is in the APK and carries Play review risk;
  if Play rejects it, it is removed from the Play build.

## v0.2.0 — 2026-11-30 (Phase 2: Floating Overlay Engine)

The floating download button works: it floats over other apps, drags,
snaps to an edge, remembers its position, and turns off cleanly. Tapping
it opens the app; the download action panel arrives in Phase 5, and
playback detection arrives in Phase 3.

### Added

- `FloatingOverlayService`: foreground service hosting the overlay.
  Type `specialUse` with the subtype property declared in the manifest;
  `START_STICKY` so the button comes back after a system kill; the
  service stops itself if overlay permission is missing.
- Floating download button: 56dp amber circle with a download arrow,
  drawn with `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE` so touches
  outside the button reach the app underneath.
- Drag with the system touch slop, live clamping to the cutout-safe area,
  edge snapping on release, and position persistence in DataStore as
  fractions of the usable travel range, so rotation restores the same
  relative spot.
- Screen geometry from `maximumWindowMetrics` with display-cutout safe
  insets (API 30+), `defaultDisplay` metrics with the status-bar height
  as the top inset below API 30. Rotation re-clamps the button.
- Home toggle for the floating button. Turning it on without the overlay
  permission opens Settings; granting the permission does not auto-start
  the button. The notification offers a "Turn off" action.
- Permission revocation handling: the service stops itself on start
  without the permission, and MainActivity stops it on resume if the
  permission was revoked in Settings.
- Duplicate-instance guard: a running service ignores repeat starts, and
  the controller refuses to add a second view.
- Unit tests: `OverlayPositionerTest` (12 tests: clamping, snapping,
  cutout insets, fraction round-trips, orientation-change restore,
  degenerate geometry).

### Verified in Phase 2

- `./gradlew assembleRelease testDebugUnitTest` succeeds (4m 37s on the
  build VM). 19/19 unit tests pass (12 new + 7 from Phase 1).
- Release APK: 1,348,177 bytes (1.28 MiB), versionCode 2, versionName
  0.2.0, compileSdk 36, targetSdk 36, minSdk 26, debug-signed. R8 ran
  (43,216 removed entries) and resource shrinking ran; the overlay
  service, its `specialUse` type (0x40000000) and subtype property, and
  the `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`
  permissions are all present in the merged manifest and the built APK.
  Well under the 10 MB per-ABI target.
- Note: kotlinc printed "Failed connecting to the daemon in 4 retries"
  during the unit-test compile; the build fell back and succeeded. The
  Gradle daemon IPv4 fix still applies (see Phase 1 notes).

### Known limitations

- Overlay over YouTube, Facebook, Instagram, Chrome, and Firefox, and
  overlay CPU/RAM measurement, are real-device tests and were NOT run:
  this VM has no device or emulator. They stay unchecked in
  DEVELOPMENT_STATUS.md for Aqib.
- The tap action opens the app. The contextual download action panel
  arrives in Phase 5; no download is offered from the button yet.
- `gradle-wrapper.jar` is not in the repo (binary, cannot be pushed
  through the GitHub snapshot route). Run `gradle wrapper` once after
  cloning, or let Android Studio generate it.
- The Gradle daemon needs `GRADLE_OPTS="-Djava.net.preferIPv4Stack=true"`
  (localhost resolves to IPv6, the daemon listens on IPv4) and the
  "Direct network protocols / other_tcp" permission in Muse settings.

## v0.1.0 — 2026-11-29 (Phase 1: Project Foundation), completed 2026-11-30

First buildable app shell. No overlay, detection, or downloads yet.

### Added

- Native Kotlin Android project with Gradle Kotlin DSL, version catalog,
  and Gradle wrapper (Gradle 9.6.0, AGP 9.5.0, Kotlin 2.4.21, JDK 17).
- compileSdk 36, targetSdk 36, minSdk 26 (Android 8.0).
- Jetpack Compose with Material 3 (Compose BOM 2025.12.01, UI 1.10.0)
  and a dark-first theme. BOM 2026.11.01 needs compileSdk 37, which
  Google has not published yet; see TECHNICAL_DECISIONS.md.
- Navigation: onboarding, home, permissions.
- Three-page onboarding explaining what DroidDM does and does not do.
- Permission management: live overlay, notification-access, and
  notification-permission state, with the correct Settings screens and
  runtime prompt.
- Home status dashboard reading live system state. No placeholder values.
- DataStore preference for onboarding completion.
- Release build type with R8 (`minifyEnabled`) and resource shrinking
  (`shrinkResources`), plus ProGuard rules.
- Unit tests: `PermissionStateTest` (4 tests), `OnboardingStateTest`
  (3 tests).

### Verified in Phase 1

- All 14 main Kotlin sources compile with kotlinc 2.4.21 and the Compose
  compiler plugin; 7 unit tests pass.
- Resources and manifest link with aapt2 (build-tools 36.0.0).
- A manual toolchain build (kotlinc + aapt2 + d8, no R8) produces a
  signed APK of 8,729,519 bytes. This is NOT the Gradle release build and
  is not shippable: no library resources, no R8, no versionCode/Name,
  debug-signed with a throwaway key.
- Gradle release build, completed 2026-11-30: `./gradlew assembleRelease
  testDebugUnitTest` succeeds (first full run 18m 26s on the build VM).
  R8 + resource shrinking ran. Baseline release APK: 1,297,681 bytes
  (1.24 MiB), versionCode 1, versionName 0.1.0, debug-signed. 7/7 unit
  tests pass under Gradle. The manual 8,729,519-byte APK is superseded
  and must not be quoted as the baseline.

### Known limitations

- `gradle-wrapper.jar` is not in the repo (binary, cannot be pushed through
  the GitHub snapshot route). Run `gradle wrapper` once after cloning, or
  let Android Studio generate it.
- The Gradle daemon needs `GRADLE_OPTS="-Djava.net.preferIPv4Stack=true"`
  (localhost resolves to IPv6, the daemon listens on IPv4) and the
  "Direct network protocols / other_tcp" permission in Muse settings.
- Overlay, playback detection, and downloads arrive in Phases 2, 3, and 4.
  On-device tests are Aqib-only; nothing here was tested on a phone.

## v0.0.1 — 2026-11-29 (Phase 0: Research & Feasibility)

Research and feasibility documents only: README, ARCHITECTURE,
TECHNICAL_DECISIONS, DEVELOPMENT_ROADMAP. No code.
