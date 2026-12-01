# DroidDM – Master Development Checklist

Project: DroidDM
Type: Native Android Floating Download Assistant
Language: Kotlin
UI: Jetpack Compose
Minimum Android: Android 8.0 (API 26)
Target APK Size: ≤ 10 MB per ABI (optimization target)
Release Target: v1.0.0

Status: Phase 11 COMPLETE 2026-12-01 (10/23 items; 13 Aqib-only items unchecked). Phases 0-10 pushed (head 839648b8). Gradle release build WORKS. Release APK 1,892,263 bytes (1.80 MiB), AAB 4,380,187 bytes, 349/349 unit tests pass via Gradle. Live on-phone run still unverified (Aqib-only). Schedule: one phase per day, daily cron ~11:45 PKT, push-gated (build-and-verify only, push after Aqib's yes).
Repo: mrpythonist/droiddm (empty at start).

---

## Run notes

### 2026-12-01 — Phase 3 v0.3.0 COMPLETE (17/22; 5 device-only items unchecked)

- Implemented (started early at Aqib's request, same push-gated rules as the daily run): PlaybackDetectionService (NotificationListenerService, the media-session gateway; onNotificationPosted/Removed deliberately empty — notification content is never read), MediaSessionObserver (getActiveSessions + OnActiveSessionsChangedListener + per-controller callbacks, no polling, SecurityException reported to the hub instead of crashing), PlaybackStateMachine (pure: start/pause/resume/stop/metadata-change, dedup, app switching), PlaybackInfo + metadata normalisation (blank to null, non-positive duration to null), DetectionPolicy (per-app table for YouTube/Facebook/Instagram/Chrome/Firefox; media URL never exposed), DetectionHub + DetectionEngine (StateFlow snapshot, diagnostics ring buffer capped at 50, counters), OverlayState (DISABLED/WAITING/PLAYBACK_DETECTED/POTENTIAL_MEDIA/DOWNLOAD_AVAILABLE/DOWNLOAD_UNAVAILABLE/ERROR; DOWNLOAD_AVAILABLE unreachable in Phase 3 by design).
- AccessibilityService investigated and implemented narrowly: DroidDMAccessibilityService observes only window-state/content changes in the five supported apps (config packageNames + AccessibilityEventFilter), canRetrieveWindowContent=false, no gestures, no clicks, no content reading. Events are hints only — they count in diagnostics and never change playback state. Off by default; Permissions screen has an optional row with the Play-risk disclosure. If Play rejects it, it is removed from the Play build; the MediaSession route stays. See TECHNICAL_DECISIONS.md section 4 (updated) and section 16.
- Wiring: FloatingOverlayService collects the hub and turns the button icon green while playback is detected (tap action unchanged — Phase 5 replaces it). Home shows live detection state (Ready / Playing / Paused / Error / Not set up) plus a now-playing line with an honest "no downloadable file" note. Permissions screen gains the optional accessibility row; PermissionState gains accessibilityEnabled (optional, not part of allGranted).
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 10m 32s. 67/67 unit tests pass (48 new Phase 3: PlaybackStateMachineTest 12, DetectionPolicyTest 8, DetectionEngineTest 7, AccessibilityEventFilterTest 7, PlaybackMetadataTest 6, OverlayStateTest 8; plus 19 carried over). R8 ran (43,406 removed entries), resource shrinking ran; mapping confirms detection classes survived, merged manifest confirms both services with their bind permissions, resources.txt confirms accessibility_service_config.xml and the detected-icon colour kept.
- Release APK: app-release.apk, 1,353,485 bytes (1.29 MiB), versionCode 3, versionName 0.3.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. +5,308 bytes vs v0.2.0. Well under 10 MB.
- Notes: kotlinc printed "Failed connecting to the daemon in 4 retries" during compiles; the build fell back and succeeded (same as Phases 1-2).
- UNCHECKED (5, all need a real device — no device/emulator on this VM): YouTube, Facebook, Instagram, Chrome, Firefox playback detection. Aqib-only. Also unverified live: actual session delivery from each app, listener behaviour after reboot/revocation, accessibility hints on a phone, manufacturer quirks (Phase 7 matrix).
- Docs updated: CHANGELOG v0.3.0, README status + APK baseline + supported-apps table, ARCHITECTURE (Phase 3 status, actual detection files), TECHNICAL_DECISIONS section 4 (investigation outcome) and section 16 (7 Phase 3 decisions).
- PUSH-GATED: not pushed. Snapshot prepared, manifest at ~/workspace/droiddm-phase3-paths.nul (remote head ccb65d37). Push on Aqib's explicit go-ahead with: /opt/hatch/bin/github push-files --owner mrpythonist --repo droiddm --branch main --message "Phase 3 v0.3.0: playback detection engine; see DEVELOPMENT_STATUS.md" --source-dir ~/workspace/droiddm --paths-file ~/workspace/droiddm-phase3-paths.nul — then read the files back and advance the sync record with the new commit SHA.

### 2026-11-30 — Phase 2 v0.2.0 COMPLETE (14/20; 6 device-only items unchecked)

- Reconciliation first: remote head verified 608d2529 (Phase 1 code pushed).
  BUT 8 files changed locally after that push and were never pushed: the
  Phase 1 build-fix session (09:09-09:30 PKT) fixed the Gradle build
  (BOM pin 2025.12.01, kotlin plugin removal, test IPv4 flag, daemon
  MaxMetaspaceSize) and updated DEVELOPMENT_STATUS.md, README.md,
  CHANGELOG.md, TECHNICAL_DECISIONS.md, app/build.gradle.kts,
  gradle/libs.versions.toml, gradle.properties, build.gradle.kts. The
  remote still holds the pre-fix build files, which do NOT build (AGP 9.5
  rejects the kotlin plugin; BOM 2026.11.01 needs compileSdk 37). The 8
  files ride along in this Phase 2 push; the ready-to-push notice flags
  them. (Memory now also records them as awaiting his retry-the-push.)
- Implemented: FloatingOverlayService (foreground, specialUse + subtype
  property, START_STICKY), FloatingButtonController (56dp amber button,
  drag with touch slop, edge snap, DataStore fractions), OverlayWindowManager
  (TYPE_APPLICATION_OVERLAY, FLAG_NOT_FOCUSABLE, maximumWindowMetrics +
  cutout insets API 30+, defaultDisplay fallback below), OverlayPositioner
  (pure math), OverlayController (Home toggle, revocation sync). Home
  toggle + notification "Turn off" action; tap opens the app (Phase 5
  replaces with the download panel); no auto-start on grant.
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL
  in 4m 37s (second run; first run 1m 15s failed on one wrong test
  assertion, fixed: clamp(50,20) with a top inset is (50,100), not
  (100,100)). 19/19 unit tests pass — OverlayPositionerTest 12 (new),
  PermissionStateTest 4, OnboardingStateTest 3. R8 ran (43,216 removed
  entries), resource shrinking ran.
- Release APK: app-release.apk, 1,348,177 bytes (1.28 MiB), versionCode 2,
  versionName 0.2.0, compileSdk/targetSdk 36, minSdk 26, debug-signed,
  aapt2-verified. Merged manifest: service declared, exported=false,
  foregroundServiceType 0x40000000 (specialUse), subtype property present.
  R8 mapping confirms the overlay classes survived; resources.txt
  confirms ic_download_24, overlay colors/dimen, and all overlay strings
  kept. +50,496 bytes vs the v0.1.0 baseline. Well under 10 MB.
- Note: kotlinc printed "Failed connecting to the daemon in 4 retries"
  during the unit-test compile; the build fell back and succeeded.
- UNCHECKED (6, all need a real device — no device/emulator on this VM):
  overlay over YouTube, Facebook, Instagram, Chrome, Firefox; overlay
  CPU/RAM measurement. Aqib-only. Also unverified live: actual overlay
  rendering/drag on a phone, specialUse behaviour on API 26/29/33,
  manufacturer overlay quirks (Phase 7 matrix).
- OverlayState.kt deferred to Phase 3 (its playback states do not exist
  until detection does); ARCHITECTURE.md updated to record this.
- Docs updated: CHANGELOG v0.2.0, README status + APK baseline,
  ARCHITECTURE (Phase 2 status, actual overlay files, specialUse service),
  TECHNICAL_DECISIONS section 15 (7 overlay decisions).
- PUSH-GATED: not pushed. Snapshot prepared, manifest at
  ~/workspace/droiddm-phase2-paths.nul (47 files: the 39 Phase 1 files
  including the 8 unpushed build-fix files, plus 8 new Phase 2 files).
  Push on Aqib's explicit go-ahead with: /opt/hatch/bin/github
  push-files --owner mrpythonist --repo droiddm --branch main --message
  "Phase 2 v0.2.0: floating overlay engine (includes unpushed Phase 1
  build fixes; see DEVELOPMENT_STATUS.md)" --source-dir
  ~/workspace/droiddm --paths-file ~/workspace/droiddm-phase2-paths.nul
  — then read the files back and advance the sync record with the new
  commit SHA. Remote head at time of writing: 608d2529.

### 2026-11-30 — Phase 1 v0.1.0 COMPLETE: Gradle release build works

- Aqib enabled other_tcp in Muse settings (2026-11-30 08:47 PKT). Loopback TCP itself works (verified Python and Java cross-process), but the Gradle daemon still failed to connect until the client ran with GRADLE_OPTS="-Djava.net.preferIPv4Stack=true": the client resolved localhost to IPv6 (::1) while the daemon listens on 127.0.0.1. Fix recorded in gradle.properties (daemon jvmargs) and README (client env var). Future builds on this VM must export that GRADLE_OPTS value.
- AGP 9.5 has built-in Kotlin support and rejects org.jetbrains.kotlin.android: removed that plugin from both build files and the version catalog; replaced the old kotlinOptions block with kotlin { compilerOptions { jvmTarget = JVM_17 } }.
- Compose BOM downgrade, verified against published AAR metadata: BOM 2026.11.01 (UI 1.13.0, core 1.20.0-alpha01) and BOM 2026.09.00 (UI 1.12.1) both require compileSdk 37. Google has NOT published a platform-37 package (repository2-1.xml, checked 2026-11-30, lists android-36 as latest), so compileSdk 37 is not installable. BOM pinned to 2025.12.01 (UI 1.10.0, Material 3 1.4.0, minCompileSdk 35) and core-ktx to 1.17.0 (core 1.17.0, minCompileSdk 36). compileSdk/targetSdk stay 36. Re-check platform 37 in Phase 9; upgrade the BOM when it ships. The sdkmanager install of platforms;android-37 was attempted and stopped (no such package).
- Unit-test executor hit the same IPv6 loopback failure (connect timeout after 120 s); fixed by giving test workers jvmArgs("-Djava.net.preferIPv4Stack=true") in app/build.gradle.kts. Daemon MaxMetaspaceSize raised 512m to 1024m (daemon ran out of metaspace on the first full build).
- Gradle release build, 2026-11-30: `./gradlew assembleRelease testDebugUnitTest` (via installed Gradle 9.6.0, GRADLE_USER_HOME ~/workspace/.gradle-home). First full run 18m 26s on this VM (1.5 shared CPUs); rerun of tests 1m. R8 ran (minifyReleaseWithR8, mapping.txt 23 MB, usage.txt 42,546 removed entries) and resource shrinking ran (optimizeReleaseResources).
- Baseline release APK: app-release.apk, 1,297,681 bytes (1.24 MiB), universal (no splits configured yet), aapt2-verified: package com.mrpythonist.droiddm, versionCode 1, versionName 0.1.0, compileSdk 36, targetSdk 36, minSdk 26, debug-signed with the debug key (real release signing is Aqib-only, Phase 11). Well under the 10 MB per-ABI target; per-ABI sizes measured in Phase 9. The earlier manual 8,729,519-byte APK is superseded and must not be quoted as the baseline.
- Tests via Gradle: 7/7 pass — PermissionStateTest 4, OnboardingStateTest 3.
- Items 12-15 now checked: R8 optimization (config + verified run), resource shrinking (config + verified run), release APK generated, baseline APK size measured.

### 2026-11-29 — Phase 1 v0.1.0: implemented, Gradle release build blocked

- Implemented: Gradle Kotlin DSL project (AGP 9.5.0, Kotlin 2.4.21, Gradle 9.6.0, JDK 17.0.21.1 Temurin), compileSdk/targetSdk 36, minSdk 26, Compose BOM 2026.11.01, Material 3, dark-first theme, navigation (onboarding/home/permissions), 3-page onboarding with DataStore persistence, permission management (overlay / notification access / notifications, live state, Settings intents, runtime prompt), home status dashboard, release buildType with R8 + resource shrinking config and ProGuard rules.
- Toolchain corrections found by verification: Compose BOM 2026.11.00 does not exist, latest is 2026.11.01; core-ktx must be 1.20.0-alpha01 (empty artifact; ktx merged into core 1.20.0-alpha01 — core-ktx 1.18.0 duplicates core's classes and breaks R8/d8). Both fixed in the version catalog.
- Verification (manual toolchain, Gradle daemon unusable): all 14 main Kotlin sources compile with kotlinc 2.4.21 + Compose compiler plugin (0 errors, 0 warnings after a LocalLifecycleOwner deprecation fix); resources + manifest link with aapt2; 7 unit tests pass (PermissionStateTest 4, OnboardingStateTest 3); d8 dexes cleanly; a manual signed APK was produced: 8,729,519 bytes, unshrunk, no library resources, no versionCode/Name, debug-signed with a throwaway key. It is verification evidence only, NOT the release build.
- BLOCKER: the Gradle daemon needs loopback TCP and this VM's sandbox blocks direct TCP (other_tcp: Deny). `./gradlew` fails with "Could not dispatch a message to the daemon" (verified with a Java socket test: the sandbox injects the denial). The Gradle release APK, R8 run, resource-shrinking run, and shrunk baseline APK size are pending. Fix (Aqib or a settings change): enable Direct network protocols / other_tcp in Muse settings, then run `./gradlew assembleRelease` on a machine with TCP allowed. Until then Phase 1 items 12-15 stay unchecked.
- Build env installed under ~/workspace/ (persists): JDK 17.0.21.1 at ~/workspace/jdk-17, Android SDK at ~/workspace/android-sdk (platform 36 r02, build-tools 36.0.0, platform-tools 37.0.3), Gradle 9.6.0 at ~/workspace/gradle-9.6.0, kotlinc 2.4.21 CLI at ~/workspace/kotlinc. Gradle proxy config at ~/.gradle/gradle.properties (600, outside the repo).
- `gradle-wrapper.jar` is NOT in the repo (binary, cannot be pushed via snapshot-push). Regenerate with `gradle wrapper` after cloning.
- Manual verification tooling + APK saved under hidden_files/manual-verify/.
- PUSH BLOCKED: the snapshot push was attempted twice (07:49 and 08:28 UTC);
  both approval requests timed out with no approver in this detached cron
  run (Phase 0's push was approved from an interactive side chat). Head is
  still 07df9140; no files landed and no partial state exists. The 39 files
  are complete locally at ~/workspace/droiddm with the manifest at
  ~/workspace/droiddm-phase1-paths.nul and the sync record correctly still
  at 07df9140. Retry from an interactive session (or the next run, if an
  approver is present) with: /opt/hatch/bin/github push-files --owner
  mrpythonist --repo droiddm --branch main --message "Phase 1 v0.1.0:
  project foundation (Gradle release build blocked by sandbox TCP; see
  DEVELOPMENT_STATUS.md)" --source-dir ~/workspace/droiddm --paths-file
  ~/workspace/droiddm-phase1-paths.nul — then read the files back and
  advance the sync record with the new commit SHA.
- Head after push: PUSHED 2026-11-30 08:42 PKT on interactive retry, head 8a3cd571d1e954261b1a28ed81fced69d2798631, read-back verified (build.gradle.kts matches local). Gradle release build still BLOCKED on sandbox TCP (other_tcp); items 12-15 remain unchecked until that is enabled.

---

## Phase 0 – Research & Feasibility (v0.0.1)

- [x] Inspect repository and development environment
- [x] Verify latest stable Android SDK and Kotlin versions
- [x] Research Android WindowManager overlay restrictions
- [x] Investigate MediaSession access limitations
- [x] Investigate AccessibilityService requirements
- [x] Review Google Play Accessibility API policies
- [x] Research Android background execution restrictions
- [x] Investigate foreground service requirements
- [x] Evaluate 10 MB APK feasibility
- [x] Define supported Android versions
- [x] Define initial supported applications
- [x] Document technical architecture
- [x] Create README.md
- [x] Create ARCHITECTURE.md
- [x] Create TECHNICAL_DECISIONS.md
- [x] Create DEVELOPMENT_ROADMAP.md

## Phase 1 – Project Foundation (v0.1.0)

- [x] Initialize native Kotlin Android project
- [x] Configure Gradle Kotlin DSL
- [x] Configure Android SDK versions
- [x] Configure Jetpack Compose
- [x] Configure Material 3
- [x] Establish application architecture
- [x] Implement application theme
- [x] Implement navigation
- [x] Implement onboarding screens
- [x] Implement permission management
- [x] Configure release build
- [x] Configure R8 optimization
- [x] Configure resource shrinking
- [x] Generate initial release APK
- [x] Measure baseline APK size

## Phase 2 – Floating Overlay Engine (v0.2.0)

- [x] Implement overlay permission flow
- [x] Implement WindowManager integration
- [x] Create floating download button
- [x] Implement draggable functionality
- [x] Implement screen-edge snapping
- [x] Persist floating button position
- [x] Support portrait orientation
- [x] Support landscape orientation
- [x] Handle display cutouts
- [x] Implement overlay enable/disable
- [x] Prevent duplicate overlay instances
- [x] Implement lifecycle management
- [x] Handle permission revocation
- [x] Handle service termination
- [ ] Test overlay over YouTube
- [ ] Test overlay over Facebook
- [ ] Test overlay over Instagram
- [ ] Test overlay over Chrome
- [ ] Test overlay over Firefox
- [ ] Measure overlay CPU and RAM usage

## Phase 3 – Playback Detection Engine (v0.3.0)

- [x] Implement MediaSession observation
- [x] Implement MediaController integration
- [x] Identify accessible playback metadata
- [x] Investigate AccessibilityService integration
- [x] Implement permitted AccessibilityService functionality if justified
- [x] Implement playback state machine
- [x] Detect playback start events
- [x] Detect playback stop events
- [x] Detect playback pause events
- [x] Identify application package names
- [x] Implement supported application policies
- [x] Handle missing media metadata
- [x] Handle unsupported applications
- [x] Filter unrelated accessibility events
- [x] Connect detection engine to floating overlay
- [x] Implement detection diagnostics
- [ ] Test YouTube playback detection
- [ ] Test Facebook playback detection
- [ ] Test Instagram playback detection
- [ ] Test Chrome playback detection
- [ ] Test Firefox playback detection
- [x] Document per-application detection capabilities

## Phase 4 – Download Engine (v0.4.0)

- [x] Design download task model
- [x] Implement direct HTTP/HTTPS downloads
- [x] Implement URL validation
- [x] Integrate Android DownloadManager
- [x] Implement custom OkHttp downloader where necessary
- [x] Implement MIME-type detection
- [x] Implement filename detection
- [x] Implement Content-Disposition handling
- [x] Detect content length
- [x] Implement streaming downloads
- [x] Implement download queue
- [x] Implement concurrent download limits
- [x] Implement progress tracking
- [x] Implement download speed calculation
- [x] Implement remaining-time estimation
- [x] Implement cancellation
- [x] Implement pause functionality where supported
- [x] Implement HTTP Range-based resume
- [x] Validate ETag and resource identity
- [x] Implement retry functionality
- [x] Handle network interruptions
- [x] Handle expired URLs
- [x] Handle HTTP errors
- [x] Handle insufficient storage
- [x] Implement safe filenames
- [x] Prevent unsafe file paths
- [x] Implement duplicate download detection
- [x] Implement download history
- [x] Implement file integrity verification
- [ ] Test large file downloads

### Run note — 2026-12-01 (Phase 4 v0.4.0, build-and-verify only, not pushed)

29 of 30 items checked. `./gradlew assembleRelease testDebugUnitTest`:
BUILD SUCCESSFUL in 13m 4s. 144/144 unit tests pass (77 new Phase 4).
Release APK 1,726,860 bytes (1.65 MiB), versionCode 4, versionName
0.4.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2
verified. R8 ran (48,020 removed entries), resource shrinking ran.
APK up 373,375 bytes from v0.3.0 (OkHttp, okio, engine); still well
under the 10 MB target.

Engine: `core/download/` — DownloadTask/DownloadState/DownloadError,
UrlValidator, MimeTypeResolver, FileNameResolver (Content-Disposition,
MIME wins over URL extension), ResumePolicy (Range/If-Range),
RetryPolicy (3 attempts, 1s/2s/4s, retryable only), SpeedTracker
(5 s window, ETA), OkHttpDownloader (HEAD first, 8 KiB streaming,
SHA-256 while streaming), DownloadQueue (2 concurrent, duplicate
detection), DownloadEngine (queue, workers, pause with .meta sidecar,
cancel, retry from scratch, recovery as PAUSED), DownloadHistoryStore
(DataStore JSON, cap 100), SystemDownloadManager hand-off,
IntegrityVerifier (SHA-256, Digest header), MiniJson (no JSON library).
Home has a minimal download card. OkHttp 4.12.0, not 5.5.1: the 5.5.1
Android artifact needs compileSdk 37, which Google has not published
(build failed on checkReleaseAarMetadata; see TECHNICAL_DECISIONS
section 17). Downloads run on the application scope; the dataSync
foreground service and MediaStore/public Downloads arrive in Phase 7.
Files go to the app-private files directory in v0.4.0.

Three real bugs found and fixed by the tests: resume hash covered
only newly streamed bytes (now seeded from the partial file), MIME
type did not win over a disagreeing URL extension, loopback test
server sent no Content-Length on HEAD.

Unchecked: "Test large file downloads" — a 32 MiB loopback download
streamed and hash-verified, but large-file behaviour on a real mobile
network needs a phone (Aqib-only). Also unverified live: the full-disk
refusal path and the engine retry loop end to end (policy is
unit-tested). Next: Phase 5 v0.5.0, after v0.4.0 is pushed.

## Phase 5 – Media and Download Integration (v0.5.0)

- [x] Connect playback detection with floating overlay
- [x] Implement contextual download action panel
- [x] Implement authorized media resource validation
- [x] Implement supported media URL handling
- [x] Implement manual URL input
- [x] Implement Android Share menu integration
- [x] Implement supported media type identification
- [x] Handle unsupported media
- [x] Handle protected and DRM media
- [x] Implement unavailable download state
- [x] Prevent misleading download buttons
- [x] Identify source application
- [x] Implement download initiation from overlay
- [x] Implement end-to-end download workflow
- [x] Test downloads independently of playback detection

### Run note — 2026-12-01 (Phase 5 v0.5.0, build-and-verify only, not pushed)

15 of 15 items checked. `./gradlew assembleRelease testDebugUnitTest`:
BUILD SUCCESSFUL in 9m 59s (first run; a second incremental run after
a one-line warning cleanup also passed in 6m 7s). 185/185 unit tests
pass (41 new Phase 5). Release APK 1,734,088 bytes (1.65 MiB),
versionCode 5, versionName 0.5.0, compileSdk/targetSdk 36, minSdk 26,
debug-signed, aapt2-verified. R8 ran (48,183 removed entries),
resource shrinking ran. APK up 7,228 bytes from v0.4.0; still well
under the 10 MB target.

Integration: `core/integration/` — MediaTypeClassifier (file vs web
page vs protected stream; server MIME wins over extension),
SharedUrlExtractor (links out of shared text, trailing punctuation
stripped), DownloadCandidateValidator (HEAD-only check: Ready only
for a real direct file; YouTube/Facebook/Instagram watch links
refused by host before any network call; HLS/DASH refused as
protected streams; HEAD refusal falls back to the extension),
PanelStateResolver (one panel decision from the detection snapshot
plus the candidate check; Download button exists only in
CandidateReady). `ui/panel/` — DownloadPanelActivity (single top)
plus DownloadPanelScreen (now-playing line with source app, manual
link input with Check link, validated file card with type/size and
Download button, live task list from the engine). Overlay tap now
opens the panel instead of the app. MainActivity is the ACTION_SEND
target (single top) and forwards the first shared link to the panel.
Merged manifest verified in the APK: SEND intent-filter and the
panel activity (exported=false, singleTop) present.

The build waited once on a loopback permission approval (Gradle
daemon/test-worker connection to 127.0.0.1); approved, then ran
through. kotlinc printed "Failed connecting to the daemon in 4
retries" during compiles; the build fell back and succeeded (same as
Phases 1-4). One warning cleaned up (unnecessary `!!` in the panel
screen); the matching pre-existing warning in HomeScreen was left
alone.

Unchecked: nothing on the checklist. Unverified live (no device on
this VM): the on-phone run — overlay tap opening the panel, a real
share from another app, and a download over a real mobile network.
The validator and the engine are proven against a loopback server,
but the tap-through on a phone is Aqib-only. Next: Phase 6 v0.6.0,
after v0.5.0 is pushed.

## Phase 6 – User Interface (v0.6.0)

- [x] Design premium dark-first UI
- [x] Implement dashboard
- [x] Implement active downloads screen
- [x] Implement paused downloads screen
- [x] Implement completed downloads screen
- [x] Implement failed downloads screen
- [x] Implement download details screen
- [x] Implement download controls
- [x] Implement floating assistant settings
- [x] Implement detection settings
- [x] Implement supported application preferences
- [x] Implement download location settings
- [x] Implement simultaneous download limits
- [x] Implement network preferences
- [x] Implement notification settings
- [x] Implement privacy settings
- [x] Implement clear history functionality
- [x] Implement empty states
- [x] Implement error states
- [x] Implement loading states
- [x] Add accessibility labels
- [x] Optimize Compose recomposition
- [x] Optimize UI responsiveness

## Phase 7 – Android System Integration (v0.7.0)

- [x] Implement notification channels
- [x] Implement download progress notifications
- [x] Implement appropriate foreground service behavior
- [x] Handle notification permissions
- [x] Handle background execution restrictions
- [x] Handle service termination and recovery
- [x] Handle device restart where appropriate
- [x] Implement MediaStore integration
- [x] Implement Storage Access Framework support where needed
- [x] Handle battery optimization guidance
- [ ] Test manufacturer-specific battery restrictions
- [ ] Test Android 8 compatibility
- [ ] Test Android 10 compatibility
- [ ] Test Android 12 compatibility
- [ ] Test Android 13 compatibility
- [ ] Test Android 14 compatibility
- [ ] Test Android 15 compatibility
- [ ] Test Android 16 and later compatibility
- [x] Verify foreground service requirements
- [x] Verify latest Android platform restrictions

## Phase 8 – Security & Privacy (v0.8.0)

- [x] Audit requested permissions
- [x] Remove unnecessary permissions
- [x] Validate external URLs
- [x] Handle unsafe redirects
- [x] Prevent path traversal
- [x] Secure temporary download files
- [x] Avoid logging sensitive URLs
- [x] Keep browsing and download data local
- [x] Verify no unnecessary external network requests
- [x] Ensure no hidden screen recording
- [x] Ensure no unrelated screen-content collection
- [x] Implement transparent permission disclosures
- [x] Implement local data deletion
- [x] Review AccessibilityService compliance
- [x] Review copyright restrictions
- [x] Review platform terms and policies
- [x] Create privacy policy

## Phase 9 – Performance & APK Optimization (v0.9.0)

- [x] Audit all dependencies
- [x] Remove unused dependencies
- [x] Enable R8 optimization
- [x] Enable resource shrinking
- [x] Inspect release APK contents
- [x] Analyze native library sizes
- [x] Remove unused resources
- [x] Optimize vector assets
- [x] Optimize application startup
- [ ] Measure cold startup time
- [ ] Measure warm startup time
- [ ] Profile idle CPU consumption
- [ ] Profile overlay CPU consumption
- [ ] Profile RAM consumption
- [ ] Investigate memory leaks
- [ ] Measure battery consumption
- [x] Optimize background event processing
- [x] Verify no unnecessary polling
- [x] Measure per-ABI APK sizes
- [x] Measure universal APK size
- [x] Generate Android App Bundle
- [x] Measure estimated Play Store delivery size
- [x] Target ≤ 10 MB per ABI where feasible
- [x] Document optimization results

### 2026-12-01 — Phase 9 v0.9.0 COMPLETE (17/24; 7 device-only measurements unchecked)

- Platform 37 re-checked 2026-12-01: `sdkmanager --list` still offers only `platforms;android-36` (no android-37 platform exists). Pins stay: compileSdk/targetSdk 36, Compose BOM 2025.12.01, OkHttp 4.12.0. Upgrades wait for Google to publish platform 37.
- Dependency audit (every declared dependency checked against imports in app/src/main and app/src/test): removed the explicit `lifecycle-viewmodel-compose` declaration (no ViewModel exists anywhere, zero imports — it still arrives transitively via navigation-compose and R8 strips its unused classes, 14 entries in usage.txt); moved `ui-tooling-preview` to debugImplementation (zero @Preview annotations anywhere; usage.txt has zero `androidx.compose.ui.tooling` entries, confirming it is out of the release build); removed the explicit `ui-graphics` declaration (arrives transitively through androidx.compose.ui 1.10.0, only Color is imported; the passing build proves it). Honest accounting: the three removals changed the release APK by 545 bytes (1,892,812 -> 1,892,267) — R8 had already been stripping the unused classes, so the cleanup is about a truthful dependency graph, not size.
- Removed one genuinely unused string (`status_coming_in_phase`, no code or XML reference). The other two candidates were used: `app_name` in the manifest, `accessibility_service_description` in the accessibility config XML. Resource shrinking already removes unused resources at build time, so no APK delta from this.
- Vector assets inspected, already minimal: ic_download_24.xml (460 bytes, one path), ic_launcher_foreground.xml (734 bytes, two paths). No bytes saved; final branding is Phase 11.
- R8 and resource shrinking verified still enabled AND running (not just configured): minifyReleaseWithR8 and optimizeReleaseResources both ran; usage.txt has 50,492 removed entries; resources.txt has 565 lines; mapping.txt present.
- APK contents inspected (unzip listing + apkanalyzer): 102 files, single classes.dex 2,925,404 bytes, 20,137 method references (no multidex), resources.arsc 194,828, OkHttp publicsuffixes.gz 41,394, AGP-generated baseline.prof 7,673 bytes. Native libraries: only two, from libraries, none of ours — libandroidx.graphics.path.so and libdatastore_shared_counter.so, per-ABI totals arm64-v8a 17,208, armeabi-v7a 11,668, x86 14,432, x86_64 16,984 bytes. Nothing to strip.
- Per-ABI sizes measured with bundletool 1.18.1 (downloaded for this phase, kept at ~/workspace/droiddm-tools/bundletool-all-1.18.1.jar) from the AAB: estimated Play delivery arm64-v8a 1,571,333, armeabi-v7a 1,570,438, x86_64 1,571,242, x86 1,571,374 bytes; universal APK delivery 1,590,077 bytes. Split APKs store the dex uncompressed (master split 3,068,542 bytes on disk), which is bundletool's install-speed choice; the download sizes above are the compressed transfer sizes. All per-ABI deliveries are ~1.57 MB, about one sixth of the 10 MB target.
- Startup audited from the code: Application.onCreate does no blocking main-thread work (network callback registration + async DataStore collectors on Dispatchers.IO); engine/notifier/preferences are lazy; MainActivity shows a spinner until the DataStore onboarding flag answers. No code change was needed. AGP ships an auto-generated ART startup profile (assets/dexopt/baseline.prof); its effect on cold start is unmeasured. No Macrobenchmark run: needs a device.
- Background/polling audit: no Timer, scheduleAtFixedRate, postDelayed, or Handler anywhere; the three while(true) loops are bounded event loops (queue pump returns when empty, retry loop exits on terminal outcome, downloader loop exits on Done/Restart); delay() appears once, the retry backoff. Everything else is event-driven (MediaSession callbacks, accessibility filtering, DataStore flows, NetworkCallback, notifications throttled to 1s/64KiB). No wake locks except while a download actively runs in the dataSync foreground service.
- Build: `./gradlew assembleRelease bundleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 37m 8s (the long run: dependency changes forced a full recompile plus a second R8 pass for the bundle; the daemon stayed at 60-80% CPU throughout, no approval pause). **274/274 unit tests pass, 0 failures** (no new tests: nothing new was testable pure logic; the audit is verified by the build itself). Release APK **1,892,267 bytes (1.80 MiB)**, versionCode 9, versionName 0.9.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. AAB **4,380,176 bytes (4.18 MiB)**. kotlinc printed "Failed connecting to the daemon in 4 retries" during compiles; the build fell back and succeeded (same as Phases 1-8).
- UNCHECKED (7, all need a real phone with profiling tools — no device/emulator on this VM): cold startup time, warm startup time, idle CPU, overlay CPU, RAM consumption, memory-leak investigation, battery consumption. Aqib-only, recorded as unmeasured in PERFORMANCE.md, never as numbers.
- Docs: new PERFORMANCE.md (all measured numbers with how they were measured, device-only numbers marked unmeasured, full size history); CHANGELOG v0.9.0; README status + APK baseline; TECHNICAL_DECISIONS section 22; ARCHITECTURE Phase 9 status. Next: Phase 10 v0.10.0, after v0.9.0 is pushed.

### 2026-12-01 — Phase 10 v0.10.0 COMPLETE (25/27; 2 device-only items unchecked)

- 75 new tests (274 -> 349, all passing, 0 failures). Engine-level integration tests run a real DownloadEngine against a loopback HTTP server (JDK HttpServer, no new dependency) with a new test FakeContext whose files directory is a temp dir, so DataStore reads/writes real files on the JVM: DownloadEngineTest grew to 16 tests (end-to-end, duplicate, already-downloaded, pause/resume, cancel, retry after server errors, network gate holds/opens, two-at-once + third waits, runtime limit change, interrupted recovery, delete-all, progress monotonic, gate closing mid-download, scope shutdown, history survives recreation). Pure-logic coverage added: MimeTypeResolverTest 8, StorageCheckTest 6, PermissionDenialTest 6, PlaybackStateSequencesTest 6, OkHttpHttpErrorsTest 5, DownloadQueueConcurrencyTest 6, NetworkGateCasesTest 5, DetectionDiagnosticsTest 6, OverlayLifecycleTest 5, PermissionRevocationTest 6. Existing coverage verified green, not assumed: UrlValidatorTest 14, FileNameResolverTest 15, SpeedTrackerTest 4, RetryPolicyTest 3, ResumePolicyTest 8, InterruptedDownloadFinderTest 5, DownloadNotificationControllerTest 11, DetectionEnabledAppsTest 4, DetectionPolicyTest 8, OverlayStateTest 8, OverlayPositionerTest 12, OkHttpDownloaderTest 10.
- FakeContext notes: 104 abstract methods on Context; generated from the API 36 stub by reflection because javap wraps long signatures (silently dropped 9 methods) and the stub carries no nullability annotations (the Kotlin compiler reads nullability from the SDK's external annotations, so the 29 signatures it rejected were taken from its own error list verbatim). Only the file-system surface is real; every other method returns a neutral default and fails loudly with an NPE if called. The generator itself is not checked in; the fake is.
- One real defect found and fixed (critical): DownloadEngine.pump() marked the queue entry DOWNLOADING but launched runDownload(next) with the original QUEUED copy, so the first progress publish overwrote the queue entry back to QUEUED — a running download showed as "Queued" in the UI, and runningCount() dropped to 0 mid-download so the concurrency limit broke. Found because the state-aware probes timed out while the progress-only test passed. Fix: pass the DOWNLOADING copy into runDownload. finish() and fail() already set terminal states explicitly, so nothing else changed. All 16 engine tests pass after the fix.
- No separate high-priority defect found: full suite green, engine scenarios all behave as specified; recorded explicitly in QA_REPORT.md rather than checked silently.
- Two test-harness lessons recorded in QA_REPORT.md and TECHNICAL_DECISIONS section 23: the flaky endpoint must fail 3 times to exercise two GET retries (HEAD consumes one failure), and the slow endpoint must honour Range (the first version ignored Range while advertising Accept-Ranges, and the engine correctly treated 200-with-resume as a restart — the server was fixed, not the engine).
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 9m 41s. **349/349 unit tests pass, 0 failures** (75 new Phase 10, 274 carried over). Release APK **1,892,275 bytes (1.80 MiB)**, versionCode 10, versionName 0.10.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. R8 ran (usage.txt 50,492 entries), resource shrinking ran (resources.txt 565 lines). kotlinc printed "Failed connecting to the daemon in 4 retries" during one compile; the build fell back and succeeded (same as Phases 1-9). A separate `assembleRelease` run after the version bump (9 -> 10) took 7m 21s and produced the 1,892,275-byte APK quoted above.
- UNCHECKED (2, both need a real device — no device/emulator on this VM): test supported applications (playback detection in YouTube, Facebook, Instagram, Chrome, Firefox on real apps) and test multiple Android manufacturers. Also device-only and recorded as unverified in QA_REPORT.md, never passed: live network switching, overlay over real apps, overlay CPU/RAM, startup/RAM/battery/leaks, large-file download on a real network, insufficient storage at engine level (the JVM free-space stub reports unlimited space; the decision itself is tested), overlay service start/stop on a phone.
- Docs: new QA_REPORT.md (what was tested, test counts, what passed, what failed and was fixed, what remains device-only, regression result); CHANGELOG v0.10.0; README status + Phase 10 entry (also corrected the stale "Phase 9 not yet pushed" line — Phase 9 was pushed at head b03b2677); TECHNICAL_DECISIONS section 23. Next: Phase 11 v1.0.0, after v0.10.0 is pushed.

### 2026-12-01 — Phase 11 v1.0.0 COMPLETE (10/23; 13 Aqib-only items unchecked)

- The final phase, and mostly Aqib-only by design. Three-way split recorded in RELEASE_CHECKLIST.md and in the checklist: 10 items done on this VM, 13 Aqib-only. Done: branding finalized (name, tagline, amber on dark); launcher icon finished (amber arrow dropping into a tray, inside the 66dp safe zone, on #121212); release signing configured (`signingConfigs.release` reads `droiddm.keystore.*` properties or `DROIDDM_*` environment variables, falls back to the debug key when none is configured, with the template lines commented in gradle.properties); PRIVACY.md finalized at v1.0.0 and re-verified against the code; Play listing drafts written in PLAY_LISTING.md (short + full description, Data safety "no data collected, no data shared", content classification expecting Everyone with the downloader caveat stated, AccessibilityService disclosure, permission-by-permission policy review reusing the Phase 8 audit, screenshot shot list and promotional-asset specs).
- Prepared for Aqib, not done here: the keystore (exact keytool commands and property names in RELEASE_CHECKLIST.md; never created on this VM, never committed), screenshots and promotional assets (shot list only — no device, no faked screenshots), the GitHub tag v1.0.0 and release (web-UI steps in RELEASE_CHECKLIST.md; the snapshot-push tool cannot create tags), the Play Console submission (internal testing first, then production; the AAB from this VM is debug-signed and must NOT be uploaded).
- Left unchecked deliberately: secure signing credentials, signed APK/AAB, release installation, update/upgrade behavior, screenshots, promotional assets, internal testing build, production release, tag v1.0.0, publish source code, publish documentation. "Resolve release-blocking issues" is also unchecked although no defect was found on this machine: a green suite is not evidence about installation, upgrade, or Play review. Source and docs are complete in the repo (all 11 documents present); they publish with the v1.0.0 push and the tag.
- Build: `./gradlew assembleRelease bundleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 7m 17s. **349/349 unit tests pass, 0 failures** (no new tests: nothing new was testable pure logic). Release APK **1,892,263 bytes (1.80 MiB)** (4 bytes smaller than v0.10.0 — the icon redraw), AAB **4,380,187 bytes (4.18 MiB)**, versionCode 11, versionName 1.0.0, compileSdk/targetSdk 36, minSdk 26, aapt2-verified. apksigner confirms the APK is debug-signed (Android Debug certificate): the signing fallback worked as designed, and this APK must not be shipped or uploaded. R8 ran (usage.txt 50,492 entries), resource shrinking ran (resources.txt 565 lines). kotlinc printed "Failed connecting to the daemon in 4 retries" during compiles; the build fell back and succeeded (same as Phases 1-10).
- Docs: new RELEASE_CHECKLIST.md (three-way split, keystore commands, tag/release steps, release-notes draft) and PLAY_LISTING.md (Play drafts, Data safety, content classification, accessibility disclosure, permissions review, shot list); CHANGELOG v1.0.0; README status + Phase 11 entry (also corrected the stale "Phase 10 not yet pushed" line — Phase 10 was pushed at head 839648b8); TECHNICAL_DECISIONS section 24. Next: v1.0.0 push on Aqib's go-ahead, then his keystore build, tag, and Play submission. The daily cron stops after Phase 11 is pushed and tagged (per the cron stop condition).

## Phase 10 – Testing & Quality Assurance (v0.10.0)

- [x] Test playback state transitions
- [x] Test detection filtering
- [x] Test overlay lifecycle
- [x] Test permission denial
- [x] Test permission revocation
- [x] Test URL validation
- [x] Test HTTP errors
- [x] Test MIME detection
- [x] Test filename handling
- [x] Test download progress
- [x] Test pause functionality
- [x] Test resume functionality
- [x] Test retry functionality
- [x] Test interrupted downloads
- [x] Test insufficient storage
- [x] Test duplicate downloads
- [x] Test service shutdown
- [x] Test service recovery
- [x] Test network switching
- [x] Test Android lifecycle interruptions
- [x] Test multiple concurrent downloads
- [ ] Test supported applications
- [ ] Test multiple Android manufacturers
- [x] Perform regression testing
- [x] Fix critical defects
- [x] Fix high-priority defects
- [x] Complete QA report

## Phase 11 – Production Release (v1.0.0)

- [x] Finalize application branding
- [x] Create launcher icon
- [x] Configure release signing
- [ ] Secure signing credentials
- [ ] Generate signed release APK
- [ ] Generate signed Android App Bundle
- [ ] Verify release installation
- [ ] Verify update and upgrade behavior
- [x] Finalize privacy policy
- [x] Prepare Google Play description
- [ ] Prepare screenshots
- [ ] Prepare promotional assets
- [x] Complete Data safety declarations
- [x] Complete AccessibilityService disclosures where applicable
- [x] Review Google Play permissions policy
- [x] Complete content classification
- [x] Perform final release verification
- [ ] Publish internal testing build
- [ ] Resolve release-blocking issues
- [ ] Prepare production release
- [ ] Tag v1.0.0 release on GitHub
- [ ] Publish source code
- [ ] Publish documentation

---

## Additional Release Requirements

Supported Download Formats

- [ ] MP4
- [ ] MP3
- [ ] M4A
- [ ] PDF
- [ ] ZIP
- [ ] APK where appropriate
- [ ] Other supported direct HTTP/HTTPS resources

Core Product Requirements

- [ ] System-wide floating download assistant
- [ ] Event-driven playback detection
- [ ] Application-specific detection policies
- [ ] Authorized media resource validation
- [ ] Reliable download manager
- [ ] Pause and resume where supported
- [ ] Background downloads
- [ ] Download history
- [ ] Local file management
- [ ] Privacy-first architecture
- [ ] No mandatory account
- [ ] No mandatory backend
- [ ] No advertisements
- [ ] No unnecessary analytics
- [ ] Minimal battery consumption
- [ ] Minimal RAM consumption
- [ ] APK size optimization

---

## AI Agent Execution Rules

1. Read DEVELOPMENT_STATUS.md before every development session.
2. Inspect Git status before modifying files.
3. Preserve unrelated repository changes.
4. Execute tasks sequentially within each phase.
5. Implement actual functionality before marking tasks complete.
6. Build and test after meaningful changes.
7. Never fake download functionality.
8. Never claim unsupported applications work.
9. Never bypass DRM or platform restrictions.
10. Avoid unnecessary dependencies.
11. Maintain documentation.
12. Record blockers honestly.
13. Verify previously completed work before proceeding.
14. Do not skip phases.
15. Continue development until v1.0.0 is production-ready.

Required Documentation

Maintain these files:

- README.md
- ARCHITECTURE.md
- TECHNICAL_DECISIONS.md
- DEVELOPMENT_ROADMAP.md
- DEVELOPMENT_STATUS.md
- CHANGELOG.md
- PERFORMANCE.md
- COMPATIBILITY.md
- PRIVACY.md

Completion Reporting

After each phase, report:

- Phase and version.
- Completed checklist items.
- Implementation details.
- Build results.
- Test results.
- Known limitations.
- APK size.
- Performance measurements.
- Remaining tasks.
- Next phase.

### 2026-12-01 — Phase 6 v0.6.0 COMPLETE (23/23; visual/UX on a phone unverified, Aqib-only)

- Implemented (started early at Aqib's request, same push-gated rules as the daily run): dashboard rebuild (HomeScreen: live status card with now-playing line, Active/Done/Failed summary via derivedStateOf, new-download entry point, active preview capped at 3, overlay switch with a loading state until DataStore answers, footer links), Downloads screen (Active/Paused/Done/Failed tabs over the one live task list, keyed LazyColumn rows, per-tab empty states, tap to details), download details screen (live task or history record: state, size, progress, speed, ETA, error, SHA-256, finish time, state-matched controls; unknown id shows a not-found state), Settings screen (floating-assistant switch + position reset; detection status with system-Settings links + one toggle per supported app; simultaneous downloads 1-4 applied to the queue live; Wi-Fi only gate; download location; three notification choices; clear history with confirmation dialog; privacy note), one shared DownloadRow (dashboard, Downloads, panel) and one shared formatter (ui/format/Format), dark-first tokens (DroidDMSpacing, titleMedium/headlineSmall), text-only bottom navigation (Dashboard/Downloads/Settings, no icon dependency).
- Settings that change behaviour, verified in code and tests: max concurrent (queue.setMaxConcurrent), Wi-Fi only (engine pump gate + NetworkCallback re-pump on connectivity change), per-app detection (hub filters sessions and accessibility hints), clear history (historyStore.clear + clearFinishedTasks). Honest exceptions, stated on the screens: only the app-private folder is selectable (public Downloads is Phase 7), notification choices are stored and applied when the channels arrive in Phase 7, Wi-Fi only gates starting a download, not one already running.
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 11m 34s (first run; a second run after two warning fixes also passed in 3m 55s). **210/210 unit tests pass** (25 new Phase 6: FormatTest 5, DownloadListFilterTest 6, SettingsValidationTest 7, NetworkGateTest 3, DetectionEnabledAppsTest 4; 185 carried over, 0 failures). Release APK **1,853,536 bytes (1.77 MiB)**, versionCode 6, versionName 0.6.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. R8 ran (50,188 removed entries), resource shrinking ran. APK up 119,448 bytes from v0.5.0; still well under the 10 MB target.
- Two compile errors on the way, both real: `stringResource` inside a `.semantics {}` block is not a composable context (DownloadRow, DownloadDetailsScreen); the description string is now computed in the composable body first. Two warnings cleaned up: unnecessary `!!` in the shared row, deprecated `TabRow` replaced with `PrimaryTabRow`.
- Also fixed: stale OkHttp 5.5.1 comments in gradle/libs.versions.toml and app/build.gradle.kts (the build uses 4.12.0); the pre-existing `!!` warning in HomeScreen is gone with the rewrite.
- Unverified live (no device on this VM): how the screens look and feel on a phone — layout, touch targets, bottom navigation, tab switching, settings toggles, and the rebuilt panel. The Phase 5 on-phone test sheet now tests screens that changed here; a fresh sheet is needed for v0.6.0. Next: Phase 7 v0.7.0, after v0.6.0 is pushed.

### 2026-12-01 — Phase 7 v0.7.0 COMPLETE (12/20; 8 device-only items unchecked)

- Implemented (started early at Aqib's request, same push-gated rules as the daily run): `core/system/` — PlatformCapabilities (pure API-level gates), DownloadNotificationChannels (two channels: progress low, downloads default; choices gate posting, not existence), DownloadNotificationController (pure snapshot-to-event machine: progress throttled at 1 s/64 KiB, completed/failed once, dismiss on cancel/pause/vanish), DownloadNotifier (per-task ids, Pause/Cancel actions, foreground notification with minimal text when progress is off), DownloadForegroundService (dataSync, START_STICKY, runs only while a download is downloading, stops itself when idle), DownloadActionReceiver (pause/cancel broadcasts), BootReceiver + InterruptedDownloadFinder (post-restart summary notification only; never starts a service or resumes), MediaStorePublisher (MediaStore.Downloads with IS_PENDING on API 29+, legacy public folder on API 26-28 with WRITE_EXTERNAL_STORAGE maxSdkVersion 28), SafPublisher (user-picked folder, persisted URI permission), DownloadDestinationResolver (pure fallback matrix), BatteryOptimization (state + system settings intent + manufacturer guidance; no exemption request).
- Engine integration: CompletedFilePublisher hook — a finished file is published to the chosen location after verification, the app-private copy is deleted on success and kept on failure; history records and tasks carry the published Uri (publicUri, codec-tolerant), and the details screen says where each finished file ended up. Application collects tasks + notification prefs (controller dispatch, FGS start/stop with try/catch for the Android 12+ background-start restriction), ensures channels on pref change, and applies the location choice as the publisher.
- Settings: public Downloads and a chosen folder are now real options (SAF picker with persisted permission), the storage-permission note on Android 8-9, a Battery section (state, system settings link, manufacturer note), and the corrected notifications note. Permissions screen gains a storage row on Android 8-9 only. New COMPATIBILITY.md with the version matrix, FGS requirements, storage per version, and the manufacturer battery table.
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 13m 28s. **250/250 unit tests pass** (40 new Phase 7: PlatformCapabilitiesTest 6, NotificationChannelPlanTest 3, DownloadNotificationControllerTest 11, DownloadDestinationTest 8, BatteryGuidanceTest 3, InterruptedDownloadFinderTest 5, DownloadHistoryCodecTest +2 publicUri, PermissionStateTest +2 storage; 210 carried over, 0 failures). Release APK **1,883,192 bytes (1.80 MiB)**, versionCode 7, versionName 0.7.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. R8 ran (50,425 removed entries), resource shrinking ran. APK up 29,656 bytes from v0.6.0; still well under the 10 MB target.
- Verified statically: merged manifest shows DownloadForegroundService (dataSync, exported=false), DownloadActionReceiver (exported=false), BootReceiver (exported=true, BOOT_COMPLETED), FOREGROUND_SERVICE_DATA_SYNC, RECEIVE_BOOT_COMPLETED, WRITE_EXTERNAL_STORAGE maxSdkVersion 28; R8 mapping confirms all 14 system classes survived; resources.txt confirms the new notification/location/battery strings kept. Final compile is warning-free.
- The build waited twice on loopback permission approvals (Gradle daemon, then the test worker); both were approved and the build ran through. kotlinc printed "Failed connecting to the daemon in 4 retries" during compiles; the build fell back and succeeded (same as Phases 1-6).
- UNCHECKED (8, all need a real device or emulator — no device/emulator on this VM): manufacturer-specific battery restrictions; Android 8, 10, 12, 13, 14, 15, and 16 compatibility. Aqib-only. The version gates are unit-tested and the merged manifest is verified, but live behaviour on those versions is not. Also unverified live: background download survival, notifications appearing, pause/cancel from a notification, the post-restart notification, files in the public Downloads folder or a picked folder, and the storage-permission flow on Android 8-9. Next: Phase 8 v0.8.0, after v0.7.0 is pushed.

### 2026-12-01 — Phase 8 v0.8.0 COMPLETE (17/17; self-audit, not a pen test)

- Implemented (started early at Aqib's request, same push-gated rules as the daily run): `core/security/` — RedirectPolicy (pure: max 5 hops, no HTTPS-to-HTTP downgrade, each target re-validated through UrlValidator, relative Location resolved; used by the downloader for HEAD and GET alike), UrlRedactor (pure: query/fragment dropped, scrubText for exception messages), PermissionAudit (every declared permission with grant, user, and justification; the Permissions screen renders the install-time ones under "Other permissions"), LocalDataWiper (engine.deleteAllLocalData + preferences.clearAll).
- Engine: `OkHttpDownloader` no longer uses OkHttp's automatic redirects (`defaultClient` now `followRedirects(false)`, `followSslRedirects(false)`); redirects are followed one hop at a time inside the same cancellable continuation as the body stream, so pause/cancel still abort a mid-stream download (the first Phase 8 build broke the cancel test by splitting headers from body into two suspensions — fixed by restoring the single-continuation structure with redirect results). `mapIoError` scrubs exception messages through UrlRedactor. `DownloadEngine.deleteAllLocalData()` cancels running jobs, joins them, empties the queue, deletes every file in the app-private downloads directory, and clears history; a `wiping` flag stops cancelled jobs writing history records back. `DownloadQueue.clearAll()` and `AppPreferences.clearAll()` support it.
- Manifest: `android:allowBackup` is now `false` (was `true`): download history, links, and settings are never copied to a cloud backup. Merged manifest verified: allowBackup="false", nine uses-permission entries, matching the audit (a tenth entry, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, is an AGP-generated marker, not a requested permission).
- UI: Settings Privacy section gains "View privacy policy" (new PrivacyScreen, the short version of PRIVACY.md) and "Delete all my data" (confirmation dialog; published files in Downloads or a picked folder are explicitly not deleted; onboarding shows again afterwards). Permissions screen gains the "Other permissions" card. The per-row permission disclosures from Phase 1 were verified against the audit and already said why each permission is needed.
- Audit findings (all verified in code, not claimed): no `Log`/Timber/`System.out` call anywhere; no analytics or advertising SDK in the dependency list; the only network call sites are the OkHttp downloader and the system DownloadManager hand-off (which no UI path invokes, and whose redirects the OS controls); no MediaProjection, screen-capture, or window-content-retrieval API anywhere (the only match is a comment saying the accessibility service never calls them); the accessibility service re-verified hints-only (`canRetrieveWindowContent=false`, `canPerformGestures=false`, five packages, no `getRootInActiveWindow()`); partial files live in the app-private folder and are deleted on cancel; path traversal already covered by FileNameResolver tests (separators, leading dots, `..`, safeDestination escape).
- Permission audit outcome: nothing removed — all nine uses-permission entries and both system-bound services are used by a real code path. Recorded as verified-with-no-removal, not as a removal.
- PRIVACY.md created (repo root): local-only data, network only to user-supplied links, the permission table, detection limits, user responsibility for what they download, deletion. It states plainly that Phase 8 was a code self-audit, not legal advice and not a penetration test.
- Build: `./gradlew assembleRelease testDebugUnitTest` — BUILD SUCCESSFUL in 3m 29s (final run; two earlier runs failed and were fixed with real changes, see below). **274/274 unit tests pass** (24 new Phase 8: RedirectPolicyTest 12, UrlRedactorTest 7, PermissionAuditTest 5; 250 carried over, 0 failures). Release APK **1,892,812 bytes (1.80 MiB)**, versionCode 8, versionName 0.8.0, compileSdk/targetSdk 36, minSdk 26, debug-signed, aapt2-verified. R8 ran (usage.txt 50,513 entries), resource shrinking ran; mapping confirms the security classes survived; resources.txt confirms the privacy/delete-all strings were kept; merged manifest confirms allowBackup=false.
- Three real bugs found and fixed by the build/tests: (1) `head()` restructured as a `while(true)` loop inside a `withContext` expression body would not compile (the compiler would not prove the loop never completes) — rewritten as a bounded `for` loop with a trailing null. (2) `UrlRedactor` regex was case-sensitive, so `HTTPS://` URLs were not redacted — both patterns now ignore case. (3) The first redirect implementation split headers from body into two suspensions, detaching job cancellation from the OkHttp call mid-stream, so the cancel test failed (job completed normally instead of cancelled) — restored the single-continuation structure, with redirects returned as results for `download()` to follow.
- One interrupted build (runtime restart during the second run) left no usable artifacts; the run was re-executed from scratch and the result above is from the completed re-run.
- Unchecked: nothing on the checklist. Unverified live (no device on this VM): the delete-all flow and privacy screen on a phone, the redirect policy against a real redirecting server, and the merged-manifest permission list on a real device. Next: Phase 9 v0.9.0, after v0.8.0 is pushed.
