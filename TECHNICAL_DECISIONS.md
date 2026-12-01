# DroidDM Technical Decisions

Phase 0, v0.0.1, 2026-11-29. Each decision records what was chosen, why, what was rejected, and what would change the decision. Sources were checked on 2026-11-29; re-check them before acting on them in a later phase if months have passed.

## 1. Native Kotlin, single module, Jetpack Compose

Chosen: native Android, Kotlin, one app module, Jetpack Compose with Material 3, Gradle Kotlin DSL.

Why: the product is a system utility that lives in WindowManager, MediaSession, and foreground services. Those are native APIs. A cross-platform runtime would add megabytes, startup time, and a second set of bugs for no benefit. A single module keeps the build fast and the 10 MB target reachable. Compose is the current standard UI toolkit and removes the need for a separate view system.

Rejected: Flutter, React Native, Electron, any Node runtime inside the app. All add size and startup cost and cannot use these system APIs cleanly.

## 2. Toolchain versions, verified 2026-11-29

| Item | Version | Source |
| --- | --- | --- |
| Kotlin | 2.4.21 (8 Oct 2026) | JetBrains releases page. 2.5.0 is still RC, planned Dec 2026, not used. |
| Android Gradle Plugin | 9.5.0 (Oct 2026) | Android Developers AGP 9.5.0 release notes. Supports API 37, needs Gradle 9.6.0 and JDK 17. |
| Gradle | 9.6.0 | AGP 9.5.0 compatibility table. |
| JDK | 17.0.21.1 (Temurin) | Installed and verified in Phase 1. |
| compileSdk / targetSdk | 36 | Play requires targetSdk 36 for new apps and updates since 31 Aug 2026; the extension to 1 Nov 2026 has expired. |
| minSdk | 26 (Android 8.0) | Spec requirement. TYPE_APPLICATION_OVERLAY, the only supported overlay type, starts here. |
| Build tools | 36.0.0 | AGP 9.5.0 default. |
| Compose BOM | 2025.12.01 | Phase 1 correction (2026-11-30): 2026.11.01 (UI 1.13.0) and 2026.09.00 (UI 1.12.1) both require compileSdk 37, and Google has not published a platform-37 package (repository2-1.xml, checked 2026-11-30, lists android-36 as latest). 2025.12.01 (UI 1.10.0, Material 3 1.4.0, minCompileSdk 35) is the latest BOM that builds against API 36. Re-check in Phase 9. |
| OkHttp | 5.5.1 | Current stable OkHttp line observed Nov 2026. Fallback is 4.12.0 if 5.x causes a problem in Phase 4. |
| core-ktx | 1.17.0 | Phase 1 correction (2026-11-30): matches core 1.17.0 (minCompileSdk 36). The 1.20.0-alpha01 pair needs compileSdk 37. Keep core and core-ktx in lockstep; a mismatch duplicates core's classes and breaks R8/d8. |

Phase 1 verification notes (2026-11-29, completed 2026-11-30):

- The Gradle build now runs on the build VM. Aqib enabled other_tcp
  2026-11-30; the remaining failure was IPv6 localhost resolution
  (client to ::1, daemon on 127.0.0.1), fixed with
  GRADLE_OPTS="-Djava.net.preferIPv4Stack=true" and the same flag in
  gradle.properties for the daemon. AGP 9.5 rejects the
  org.jetbrains.kotlin.android plugin (built-in Kotlin support) and the
  old kotlinOptions block; both were removed. The Gradle release build
  ran 2026-11-30: R8 + resource shrinking, baseline APK 1,297,681 bytes
  (1.24 MiB), 7/7 unit tests pass.
- Dependency resolution also corrected the BOM version (2026.11.00 does not
  exist; 2026.11.01 is latest) and core-ktx (1.20.0-alpha01, see table).
  Both were later superseded by the compileSdk-37 finding above: BOM
  2025.12.01, core-ktx 1.17.0.
- d8 (build-tools 36.0.0, R8 8.10.9) warns that it cannot parse Kotlin
  2.4.21 metadata for some stdlib classes. Warnings only; dexing succeeds.
  The Gradle build may show the same warnings until AGP ships a newer R8.

Android 17 (API 37) is stable as of June 2026, but targetSdk stays at 36 for v1.0.0. Targeting 37 is a Phase 7 compatibility check, not a Phase 1 risk.

## 3. Playback detection goes through NotificationListenerService, not raw MediaSessionManager

This is the most important Phase 0 finding.

`MediaSessionManager.getActiveSessions()` requires `MEDIA_CONTENT_CONTROL`, which is granted only to system apps, or an enabled `NotificationListenerService` whose component name is passed in. A normal third-party app cannot call it with a null listener and get other apps' sessions.

Chosen: implement a `NotificationListenerService`, ask the user to enable notification access, and call `getActiveSessions()` with that component. Register `OnActiveSessionsChangedListener` for event-driven updates.

Consequence: if the user does not grant notification access, playback detection does not work. The app must say so in onboarding and still work as a manual download manager. That is a product limitation, not a bug to work around.

Rejected: requesting `MEDIA_CONTENT_CONTROL` in the manifest and hoping for it (it will not be granted), and polling `AudioManager` or usage stats as a substitute (noisy, unreliable, and more invasive).

What detection can and cannot see: package name, playback state, title, artist, duration, when the playing app publishes them. No media URL, no file, no stream address. Detection and extraction stay separate in code and in the UI.

## 4. AccessibilityService is optional, off by default, and high risk on Google Play

Chosen: MediaSession route first. AccessibilityService is a Phase 3 investigation item only, implemented narrowly if justified, disabled by default, with its own onboarding explanation and a Play Console declaration.

Evidence: Google Play permits Accessibility API use across a wide range of apps, but only apps designed to help people with disabilities may set `isAccessibilityTool=true`. Every other app must complete a Play Console accessibility declaration, show a clear in-app disclosure explaining data access and use, and obtain affirmative user consent. The API cannot be used to work around Android security or privacy controls, to change settings without permission, or to deceive. Recent policy updates also prohibit using it to autonomously initiate, plan, and execute actions; deterministic, rule-based behaviour following a static human-defined script is the permitted shape.

DroidDM is not an accessibility tool, so it cannot claim the exemption. Its accessibility use, if any, is read-only observation of playback-related events for packages on the supported list, no clicks, no automation, no screen content collection beyond what is needed to tell whether media is playing.

Risk recorded honestly: reviewers reject accessibility use at elevated rates, and the review outcome is not fully predictable. If Play rejects it, the Play build ships without the AccessibilityService and keeps the MediaSession route. A separate direct-download build is a decision for Aqib, not something to smuggle past review.

Phase 3 investigation outcome (2026-12-01): implemented narrowly, as
the service described in section 16.2. The deciding facts: the
MediaSession route already covers every supported app that publishes a
session, and accessibility cannot expose a media URL either, so its
only value is a hint for apps with no usable session. The service is
therefore hints-only by construction (it cannot change playback state
or start a download), observes two event types in five packages,
retrieves no window content, and performs no gestures. The Permissions
screen discloses it as optional with the Play risk stated.

## 5. Overlay uses TYPE_APPLICATION_OVERLAY and SYSTEM_ALERT_WINDOW

Chosen: `WindowManager` with `TYPE_APPLICATION_OVERLAY`, granted through the `SYSTEM_ALERT_WINDOW` special permission, which the user turns on manually in Settings. The app opens the Settings screen and explains it; it cannot grant the permission itself.

Restrictions found:

- On Android 8 and later, overlays cannot draw over the status bar, the lock screen, or the input method. The button must be placed and sized with that in mind.
- Android 14 makes foreground service types mandatory. Android 15 narrows the overlay background-start exemption: an app holding `SYSTEM_ALERT_WINDOW` may start a foreground service from the background only while it has a visible overlay window. Show the overlay first, then start the service.
- Manufacturer skins (Samsung One UI, Xiaomi MIUI, Huawei EMUI) can move, hide, or revoke the permission, and battery restrictions can deactivate it. Phase 7 and Phase 10 test this and document it per manufacturer.

Rejected: old window types (`TYPE_SYSTEM_ALERT`, `TYPE_PHONE`) are deprecated since API 26 and must not be used.

## 6. Foreground services: dataSync only, only while downloading

Chosen: one foreground service, type `dataSync`, permission `FOREGROUND_SERVICE_DATA_SYNC`, started only while a download is active, with `startForeground()` called within 10 seconds and a visible progress notification.

Restrictions found: Android 14 requires the type to be declared in the manifest and passed to `startForeground()`. Android 15 caps `dataSync` services at 6 hours per 24 hour window, and blocks starting `dataSync`, `mediaPlayback`, `mediaProcessing`, and `phoneCall` services from a `BOOT_COMPLETED` receiver. Android 16 makes jobs started from a foreground service obey JobScheduler quotas; user-initiated transfers are the exempt path.

Consequences: no foreground service runs just to keep detection alive. Long downloads resume through the queue rather than holding a service open. WorkManager is used only for deferrable retry work, not for active downloads.

## 7. Downloads: DownloadManager plus a custom OkHttp downloader

Chosen: both, each for what it is good at.

- Android `DownloadManager` for ordinary direct downloads. It survives process death, handles connectivity changes, and is the least code.
- Custom OkHttp downloader for pause and resume with HTTP Range, progress, speed, and ETA. Streaming writes, fixed-size buffer, never load a whole file into memory.

Resume is validated, not assumed: Range support, ETag or Last-Modified match where the server sends one, stored size below total size. On any mismatch, restart the file.

Rejected: Retrofit (no REST API exists in this product), any download library that would add size for features DownloadManager and OkHttp already cover, and loading files into memory.

Supported formats for v1.0.0: MP4, MP3, M4A, PDF, ZIP, APK where appropriate, and other direct HTTP or HTTPS resources that pass validation.

## 8. Storage: MediaStore and SAF, no broad storage permission

Chosen: public Downloads collection through MediaStore on Android 10 and later, and the Storage Access Framework where the user picks a folder. No `READ_EXTERNAL_STORAGE` or `MANAGE_EXTERNAL_STORAGE` request.

Why: scoped storage is the platform rule from Android 10 onward, broad storage access is a Play policy risk, and a download manager has no need to see the rest of the device.

## 9. Persistence: DataStore first, Room only if justified

Chosen: DataStore Preferences for settings, overlay position, and detection preferences. A small local store for download metadata and history, built on the lightest mechanism that fits Phase 4. Room only if the queries in Phase 4 prove they need it.

Rejected: adding Room, or any database, for architectural fashion in Phase 1.

## 10. The 10 MB target is feasible but not guaranteed

Assessment: feasible, tight, and unproven until measured.

Reasons for optimism: a single module, Compose plus Material 3 plus OkHttp plus DataStore, R8 full mode, resource shrinking, and per-ABI AAB splits. Comparable minimal Compose apps land in the 3 to 6 MB range per ABI after shrinking.

Reasons for caution: Compose and Material 3 are the largest contributors. OkHttp and its Kotlin stdlib add weight. Any extra library, font, image, or locale bundle pushes the number up.

Decision: measure a baseline in Phase 1, audit in Phase 9, and publish a size breakdown if the target is missed. Never cut functionality, security, or compatibility to hit the number. The target is an optimization objective, not a reason to ship a worse app.

## 11. No account, no backend, no telemetry, no ads

Chosen: the app works fully offline except for the downloads the user requests. No registration, no mandatory account, no cloud backend, no analytics SDK, no advertising SDK.

Why: it is a utility, it needs none of those, and each one would add size, permissions, and privacy risk. This also simplifies the Play Data safety form: the only network traffic is the download itself, to a URL the user supplied.

## 12. Supported Android versions

Supported: Android 8.0 (API 26) through Android 17 (API 37). Test matrix in Phase 7 and Phase 10 covers API 26, 28, 31, 33, 34, 35, 36, and 37. Real-device coverage depends on the devices available; emulator results are recorded as emulator results, not device results.

Known version differences to handle in code: overlay types (26), scoped storage (29 and 30), background start restrictions (31), notification permission (33), foreground service types (34), dataSync cap and overlay background-start narrowing (35), job quotas and user-initiated transfer jobs (36), background audio rules (37).

## 13. Initial supported applications

| App | Playback detectable | Metadata accessible | Downloadable URL available |
| --- | --- | --- | --- |
| YouTube | Expected yes, via media session | Title and channel when published | No. Protected stream. |
| Facebook | Expected yes, via media session | Title when published | No. Protected stream. |
| Instagram | Expected yes, via media session | Title when published | No. Protected stream. |
| Chrome | Expected yes, via media session | Title and page when published | Only for direct file links the user opens. |
| Firefox | Expected yes, via media session | Title and page when published | Only for direct file links the user opens. |
| Local media players (VLC and similar) | Expected yes, via media session | Title, artist, duration when published | Only for local files, which are already on the device. No download needed. |

"Expected" means the API design says so. It is not a test result. Phase 3 tests each app on a real device and replaces every "expected" with a measured result in COMPATIBILITY.md. A successful overlay test is not a successful extraction test; they are recorded separately.

## 14. What would change these decisions

- If Google Play rejects the AccessibilityService, it is removed from the Play build. The MediaSession route stays.
- If `NotificationListenerService` proves unreliable for a major app in Phase 3 testing, that app is marked unsupported for detection and the shared-URL path is the fallback.
- If the Phase 1 baseline APK is already over 10 MB per ABI, Phase 9 prioritizes dependency and resource auditing over new features.
- If OkHttp 5.x causes a problem in Phase 4, fall back to 4.12.0 and record it.
- If targeting API 37 becomes a Play requirement before v1.0.0, the target moves in Phase 7, with a regression pass.

## 15. Phase 2 overlay decisions (2026-11-30)

### 15.1 Foreground service type `specialUse`

Chosen: the overlay service declares `foregroundServiceType="specialUse"`
with the `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` property stating
the use case, and the `FOREGROUND_SERVICE_SPECIAL_USE` permission.

Why: Android 14 requires a declared type for every foreground service,
and the overlay has no dedicated type. `mediaPlayback` would be
dishonest in Phase 2 (nothing plays yet), `dataSync` is for downloads
(Phase 4), and `specialUse` is the documented catch-all for cases no
other type covers. The subtype property is the mechanism Android 14
requires for `specialUse`.

Risk recorded: `specialUse` is an API 34 concept. Below API 29 the type
is ignored; on API 29-33 the unknown type bit is masked by the system.
Real-device behaviour on API 26, 29, and 33 is a Phase 7 compatibility
check. If Play or a device rejects it, the fallback is a plain
foreground service with no declared type, recorded at the time.

### 15.2 Classic View button, not a Compose view

Chosen: the floating button is a programmatic `ImageButton` (amber oval
`GradientDrawable`, download vector, dark icon), not a `ComposeView`.

Why: a Service has no lifecycle owner, `ViewModelStoreOwner`, or saved
state registry for Compose, and wiring those in by hand is fragile for a
one-icon button. The classic view is a dozen lines, needs no extra
dependency, and drags with a plain touch listener.

Rejected: hosting Compose in the overlay. Revisit only if the button
grows into a panel that genuinely needs Compose layout (Phase 5 will
decide; the panel is likely an Activity, not a bigger overlay).

### 15.3 Position persisted as fractions, not pixels

Chosen: DataStore stores the button position as fractions of the usable
travel range (0 = safe edge, 1 = opposite safe edge), computed by the
pure-Kotlin `OverlayPositioner`.

Why: pixels do not survive rotation or a different screen. Fractions
restore the same relative spot, and the positioner clamps whatever the
fractions produce to the current geometry, so a saved position can never
land off-screen or under a cutout.

### 15.4 START_STICKY, and the overlay outlives the app task

Chosen: `START_STICKY`, and `onTaskRemoved` deliberately does nothing:
swiping the app away does not stop the floating button.

Why: the button is the product. A floating assistant that vanishes when
the user swipes the app away is broken by design. The user turns it off
from Home or from its own notification, both of which are one tap. The
trade-off is explicit: the button persists until the user says otherwise.

### 15.5 No auto-start on permission grant; revocation stops the service

Chosen: granting overlay permission in Settings does not start the
button. The user turns it on from Home, on purpose. Conversely, if the
permission is revoked, the service stops itself on its next start and
MainActivity stops it on resume.

Why: an overlay appearing the moment a permission is granted is
surprising, and an overlay lingering after its permission is gone is
wrong. Both directions are explicit user actions.

### 15.6 Tap opens the app (for now)

Chosen: until Phase 5, tapping the button opens MainActivity. No
download is offered from the button yet.

Why: there is no detection (Phase 3) and no download engine (Phase 4),
so there is nothing honest for the tap to do. Opening the app is the
truthful placeholder, and it is labelled as one in the code.

### 15.7 One-shot DataStore reads use runBlocking in the service

Chosen: the service reads the saved position with `runBlocking` in
`onStartCommand` and writes the off-state with `runBlocking` in
`onDestroy`.

Why: a one-shot local DataStore read/write takes milliseconds, and the
button must appear at its saved spot instead of flashing at the default.
No network, no long work, and both calls are guarded with try/catch and
a documented fallback. A coroutine scope is still used for the
drag-release position writes, which happen off the critical path.

## 16. Phase 3 detection decisions (2026-12-01)

### 16.1 The notification listener reads sessions, never content

Chosen: `PlaybackDetectionService` overrides `onNotificationPosted`
and `onNotificationRemoved` as no-ops. Detection comes only from
media sessions.

Why: the listener exists as the media-session gateway, and that is the
whole of its job. Reading notification text would be a second data
collection with no product purpose, and it would make the permission
disclosure dishonest. The empty overrides are labelled in the code so
a later reader does not "fix" them into content reads.

### 16.2 The accessibility service is hints-only by construction

Chosen: `DroidDMAccessibilityService` observes only
`TYPE_WINDOW_STATE_CHANGED` and `TYPE_WINDOW_CONTENT_CHANGED`, only
for the five supported packages (enforced in the config's
`packageNames` and again in `AccessibilityEventFilter`), with
`canRetrieveWindowContent=false` and no gestures. A passing event is
recorded in diagnostics as a hint; it never changes playback state.

Why: a hint is the most the API can honestly add. Window changes
cannot prove playback, and they cannot expose a media URL, so letting
them drive state would create false "playing" indicators. Keeping the
service hints-only also keeps it inside the deterministic, rule-based
shape Play permits, with no clicks and no automation.

### 16.3 One active session, chosen by a pure rule

Chosen: when several sessions exist, the active one is the first
playing session, else the first paused session. Stopped, dead, and
error sessions are never active.

Why: Android can have several sessions at once (a paused player plus
a playing one). The overlay needs one answer, and "playing wins" is
the only rule that matches what the user hears. The rule lives in the
pure `PlaybackStateMachine.selectActive`, unit-tested, not in the
Android adapter.

### 16.4 A paused-only session appearing is not a start

Chosen: the state machine ignores a paused session that appears with
no playing session before it.

Why: a paused player in the recents list is not playback starting.
Treating it as a start would flash the button green for media nobody
is hearing. The machine only starts on playing, and only pauses from
playing.

### 16.5 Metadata is normalised at the boundary

Chosen: `PlaybackInfo.fromRaw` turns blank titles/artists into null
and non-positive durations into null, at the point sessions enter the
engine.

Why: apps publish empty strings and zero durations for live streams
and ads. Normalising once, at the boundary, means the overlay, Home,
and diagnostics never re-check the same edge cases and never show an
empty title.

### 16.6 DOWNLOAD_AVAILABLE is unreachable in Phase 3, on purpose

Chosen: `OverlayStateMachine` can return DOWNLOAD_AVAILABLE, but
`DetectionPolicy.downloadAvailability` always says unavailable in
this phase, so the overlay never reaches it.

Why: the phase exists in the machine because the architecture needs
it, and returning it now would be a lie: detection never sees a URL.
Phases 4 and 5 feed it once a real direct URL is in hand. A phase
that cannot be reached yet is honest; a download button that cannot
download is not.

### 16.7 Diagnostics live in memory only

Chosen: the detection diagnostics log (capped at 50 events) and its
counters live in `DetectionEngine` memory. Nothing is written to
disk.

Why: diagnostics exist to explain "why does the button think
something is playing" while debugging. Persisting them would create a
playback history file the user never asked for, with no product use
until Phase 6. If a diagnostics screen wants history later, it can
opt in explicitly.

## 17. Phase 4 download decisions (2026-12-01)

### OkHttp 4.12.0, not 5.5.1

OkHttp 5.5.1 was the pinned version from Phase 0, verified to exist on Maven Central on 2026-12-01. The Phase 4 build proved it unusable: its `okhttp-android` artifact requires compileSdk 37, and Google has not published platform 37 (checked again in the build failure on 2026-12-01). The fallback is therefore the version in use: **OkHttp 4.12.0**, the last 4.x release, which compiles against SDK 36 and covers everything this engine needs (Range, redirects, streaming, timeouts). The engine uses no 5.x-only API. Revisit 5.x in Phase 9, when platform 37 ships: the upgrade is a version bump, not a rewrite. The client is configured with redirects enabled only to http and https, connect/read timeouts of 30 seconds, and no retry-on-connection-failure: retries are the engine's job, with its own backoff, so a half-written stream is never silently retried by the client.

### Two download paths, as section 7 planned

- The custom OkHttp downloader is the default. It streams in 8 KiB chunks, reports progress, speed, and ETA, and supports Range resume with ETag validation.
- The system `DownloadManager` is available as a hand-off for plain direct downloads (`SystemDownloadManager`): it survives process death and handles connectivity changes, but it cannot pause/resume on demand or report a live speed, so the engine does not use it for interactive downloads. Phase 5 decides when to offer the hand-off in the UI.

### HEAD first, then GET

Every download starts with a HEAD request. It gives the content length, MIME type, ETag, and Accept-Ranges before any byte is written, which lets the engine pick the filename, check free space, and decide whether resume is possible. A HEAD that fails does not abort the download: the GET still runs, and the engine learns the same facts from its headers. This costs one extra request per download and is worth it: a download that cannot fit is refused before it writes anything.

### Resume is validated, never assumed

A partial file resumes only when the server sent `Accept-Ranges: bytes`, the stored ETag still matches (`If-Range`), and the stored size is below the total. The downloader sends `Range` plus `If-Range`; a server that answers 200 instead of 206 restarts the file from zero, and a 416 restarts it too. The partial file plus a `.meta` sidecar (URL, ETag, total, bytes, filename) survive an app kill; on the next launch the engine recovers interrupted downloads as PAUSED instead of losing them. ETag is the identity check. Last-Modified was not used: it is coarser than an ETag and servers disagree about its format.

### Concurrency limit 2

Two simultaneous downloads. One is too slow for a download manager; more than two saturates a phone connection and the storage. The limit is a constant in `DownloadQueue`, not a setting yet; Phase 6 exposes it if users ask.

### Retry: 3 attempts, exponential, only retryable failures

Network errors, 408, 429, and 5xx retry up to 3 times with 1 s, 2 s, 4 s delays (cap 30 s). 4xx other than 408/429, expired links (410), and insufficient storage do not retry: retrying them can only repeat the same failure. A retry restarts from scratch, not from the partial file, so a truncated stream can never be resumed into a corrupt file.

### Storage: app-private files directory in v0.4.0

Section 8 planned the public Downloads collection through MediaStore. Phase 4 writes to the app-private files directory instead, and MediaStore moves to Phase 7 with the download-location setting. Reasons: the app-private directory needs no storage permission, so v0.4.0 asks the user for nothing new; completed files are still shareable from the app; and the MediaStore write path plus its permission story belongs with the settings UI that chooses the location. This is a deliberate, recorded deviation, not a shortcut left unnoticed.

### History: DataStore JSON, no Room

Download history is a single append-mostly list, capped at 100 records, in a second DataStore Preferences file (`droiddm_history`), written as JSON through a small strict writer/parser (`MiniJson`) written for this purpose. No JSON library and no Room were added: the history has no queries beyond "latest first", and both libraries would add size for nothing. A corrupt history file decodes to an empty list and a corrupt single record is skipped, so a bad write can never lose the whole history. Room stays unjustified; if Phase 6 wants search or filtering by status, that decision is revisited then.

### No foreground service yet

Section 6 planned a `dataSync` foreground service while a download is active. Phase 4 does not build it: downloads run on the application coroutine scope, and the service plus its progress notification arrive in Phase 7 with the system-integration work. Consequence, stated honestly: a download started from Home pauses if the system kills the app process, and resumes from its partial file on the next launch. This is acceptable for v0.4.0 and is not hidden.

### No large-file test on the VM beyond the loopback server

A 32 MiB download was streamed through the real OkHttp downloader against a loopback server and hash-verified, which proves streaming, progress, and hashing without loading the file into memory. It does not prove behaviour on a real mobile network, a throttled connection, or a phone that runs out of storage mid-download. Those stay as real-device items.

## 18. Phase 5 integration decisions (2026-12-01)

### The panel, not the button, decides downloadability

The floating button never offers a download by itself: it opens the contextual download action panel, and the panel shows a Download button only when `PanelStateResolver` says `CandidateReady` — a link the user typed or shared that `DownloadCandidateValidator` checked as a real direct file. Detection contributes the now-playing line and the source app name, never a URL. This keeps the Phase 3 promise (no fake download buttons) while connecting detection to the engine: the overlay tap is the entry point, the panel is the decision point, the engine does the work.

### Validation is HEAD-only, then the engine checks again

The validator asks the server for headers only (HEAD) and classifies from the Content-Type and the file name. A server that refuses HEAD falls back to the extension alone; anything still unrecognised stays unchecked rather than guessed. The engine runs its own HEAD when the download starts anyway (Phase 4), so a file that changed between check and start is still handled safely there. One extra HEAD per check is the cost of never offering a download for a web page.

### Media-page hosts are refused before any network call

A link to youtube.com, youtu.be, facebook.com, fb.watch, or instagram.com is a watch/share page, never a direct file, so the validator refuses it by host with an app-specific reason and never contacts the server. The check is by host on purpose: a direct file on a CDN host (for example fbcdn.net) is not caught by it. A YouTube/Facebook/Instagram link therefore fails fast with a clear explanation instead of downloading an HTML page and calling it a file.

### Protected streams are a classification, not a download

HLS (`.m3u8`) and DASH (`.mpd`) links, and their MIME types, classify as `ProtectedStream`: a playlist is not a file, and its segments are a protected stream. The panel says so plainly. No playlist is parsed, no segment is fetched, and no DRM is touched. If a future phase ever supports a legitimate direct file that happens to share an extension, the classifier is the one place to change.

### Share goes to the panel, not to Home

`MainActivity` is the `ACTION_SEND` target and forwards the first link in the shared text to `DownloadPanelActivity` (single top, so a share while the app or panel is open reuses it). The panel auto-checks the shared link on arrival. Sharing goes straight to the panel even before onboarding is done: the panel is self-contained and the user asked for this link. The panel's "Open full app" button is the way back to Home.

### The panel reuses the engine's task list

The panel shows the same `DownloadEngine.tasks` flow Home shows, with the same pause/resume/cancel/retry controls, so a download started from the panel, from a share, or from Home is one download in one list. The row is duplicated in miniature for now; Phase 6 builds the real download screens and replaces both copies with one shared component.

## 19. Phase 6 interface decisions (2026-12-01)

### Settings that claim behaviour must change it

Every setting on the Settings screen is wired to something real, and
the two that are not yet effective say so on the screen instead of
pretending. Simultaneous downloads (1-4) are applied to the queue
live through `DownloadQueue.setMaxConcurrent`; Wi-Fi only is the
engine's network gate, checked before any download starts, with a
`NetworkCallback` re-pumping the queue when the network changes;
per-app detection is applied to `DetectionHub`, which drops that
app's sessions and accessibility hints; clear history deletes the
history records and removes finished tasks from the live list. The
exceptions: the public Downloads location is shown but disabled
("Available in Phase 7"), and the three notification choices are
stored now and applied when the channels arrive in Phase 7. A setting
that did nothing would be a fake control, and this phase does not
ship those.

### Wi-Fi only gates starting, not running

The gate is checked in `DownloadEngine.pump()` before a queued task
starts. A download already running when Wi-Fi-only is turned on, or
when Wi-Fi drops, is not stopped: stopping it mid-stream would
discard progress for a setting the user meant as "do not start new
downloads on mobile data". The next download waits. This is the
documented behaviour, stated on the Settings screen.

### Per-app detection is filtered in the hub, not the observer

`DetectionHub` holds the enabled set and filters before the state
machine sees a session, so a disabled app can neither show as
playing nor change the snapshot, and its accessibility hints are
dropped in the same place. The observer keeps reporting every live
session; the hub decides what counts. One filter point, two sources.

### Text-only bottom navigation

The bottom bar is Dashboard / Downloads / Settings with text labels
and no icons. The app has no icon set, and adding a material-icons
dependency for three glyphs would cost APK size for nothing. The
labels are the navigation, spoken and visible; nothing here needs a
picture.

### One shared download row

Home and the panel each had a private row; both now use
`ui/components/DownloadRow`. One row, one behaviour, one place where
a control changes. The same row is used on the Downloads screen and
in the details screen's history fallback. `formatBytes` and
`formatEta` were duplicated the same way and now live once in
`ui/format/Format`.

### Recomposition: derived state and keyed lists

Filtered lists and counts are `derivedStateOf` over the task list,
so they recompute only when the list changes. `LazyColumn` items are
keyed by task id, so a progress update for one download does not
rebuild the others. Progress is published at most every 250 ms or
64 KiB (Phase 4), so the list is never flooded. Two compile errors
on the way here were real: `stringResource` inside a `.semantics {}`
block is not a composable context, so the description string is
computed in the composable body first.

### `TabRow` is deprecated in Material 3 1.4.0

The Downloads screen uses `PrimaryTabRow` instead; the old `TabRow`
is deprecated in the BOM this project pins (2025.12.01, Material 3
1.4.0). The swap is mechanical and the tabs are unchanged.

## 20. Phase 7 system-integration decisions (2026-12-01)

### Two channels, and the choices gate posting, not existence

The progress channel and the downloads channel are both always
created. Deleting a channel the user may have customised in system
Settings would be rude, and the foreground service needs the
progress channel to exist whenever a download runs — even when the
user turned live progress off, because Android requires *some*
notification while a foreground service runs. The three choices
therefore gate whether a notification is posted. Turning progress
off shows a minimal "a download is running" notification instead of
live progress, and the Settings screen says so.

### The controller decides, the application posts, the service anchors

Notification logic is split three ways on purpose. The pure
`DownloadNotificationController` turns task snapshots into events
(progress, completed, failed, dismiss) and is unit-tested with a
fake clock. The application posts the events, so completion and
failure notifications are posted even when the foreground service
could not start. The service itself only anchors the process in the
foreground and keeps its own notification current. Nothing in the
controller touches Android, so its throttle (1 second or 64 KiB)
is deterministic in tests.

### The service runs only while a download is downloading

A queued task alone does not hold the service up: with the Wi-Fi
gate holding it, the service stops and the application restarts it
when the download actually starts. Holding a foreground service for
a task that is not progressing would cost battery for nothing.
`START_STICKY` is still right: after a system kill the service
comes back, re-reads the task list, and stops itself again when
there is nothing to download.

### A failed background service start is a fallback, not a crash

On Android 12+ the system throws when a foreground service is
started from the background, and there is no exemption that covers
a download started while the app is backgrounded. The application
catches the failure and the download keeps running in the app
process, exactly as it did before Phase 7. Only the background
protection is lost, and the Downloads screen still shows the
result. The same restraint applies at boot: the boot receiver
never starts a service and never resumes a download. It only tells
the user that interrupted downloads are waiting, paused.

### Publish on completion, as a copy, not a stream into the destination

A finished file is published by copying it to the chosen location
and then deleting the app-private copy. Streaming directly into a
MediaStore pending entry or a SAF document would save one I/O pass,
but it would put the network stream, the destination write, and the
resume bookkeeping in the same code path, and a failure halfway
would leave a half-written file in the user's Downloads. The copy
happens after the file is verified (size + SHA-256), so a failed
publish never loses a download: the app-private file stays, and the
history record has no public Uri. The extra I/O pass is the price
of that safety, and it is recorded here rather than hidden.

### Public Downloads has two implementations, by API level

Android 10+ uses MediaStore.Downloads with the `IS_PENDING` flag,
so the file never appears half-written. Android 8-9 has no such
collection, so the legacy public directory is used, and that needs
WRITE_EXTERNAL_STORAGE — declared with `maxSdkVersion="28"` so it
is never requested on newer Android. The resolver falls back to the
app-private folder, with a reason, when the permission is missing;
the Settings screen shows the reason and a link to Permissions.

### SAF is the custom-folder route, and the pick is the permission

A user-picked folder needs no storage permission on any API level:
the pick itself, kept as a persisted URI permission, is the
permission. The engine checks the permission is still held before
writing there; a revoked grant falls back to the app-private
folder, with a reason, instead of failing the download.

### No battery-optimization exemption request

The app does not request `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
That request is restricted by Play policy, and this app has no
background work that justifies it — downloads are user-initiated
and foreground-serviced while they run. Settings instead shows the
current state, links to the system battery settings, and notes the
manufacturers known to stop background apps. The notes are guidance
for the user, not verified per-device behaviour: the
manufacturer battery matrix is unverified on this VM.

### Version gates are pure functions of the API level

`PlatformCapabilities` takes the API level as a parameter instead
of reading `Build.VERSION.SDK_INT`, so the whole compatibility
matrix is unit-tested. The app passes the real SDK level at the one
call site. The per-version and per-manufacturer *tests* stay
unchecked: they need real devices or an emulator, which this VM
does not have.

## 21. Phase 8 security and privacy decisions (2026-12-01)

### Redirects are followed by hand, under a pure policy

OkHttp's automatic redirects follow up to 20 hops and allow an
HTTPS URL to drop to plain HTTP (`followSslRedirects` defaults to
true). The engine now builds its client with both flags off and
follows redirects itself in `OkHttpDownloader` (HEAD and GET alike),
one hop at a time under `RedirectPolicy`: at most five hops, each
target re-validated through `UrlValidator`, no HTTPS-to-HTTP
downgrade, no non-HTTP(S) scheme, relative `Location` resolved
against the URL that produced it. A refused redirect fails the
download with a user-readable reason, never silently. The system
DownloadManager hand-off is the one exception: the OS controls its
redirects, and no UI path invokes the hand-off today — recorded
here rather than pretended otherwise.

### Error messages are scrubbed, not just unlogged

The app writes no logs at all (verified: no `android.util.Log`,
Timber, or `System.out` call anywhere). That alone does not make
error text safe: OkHttp exception messages can carry the URL that
failed, signed token included. `UrlRedactor.scrubText` is the choke
point — every exception message that becomes a user-visible error
passes through it, and the query and fragment are dropped. History
records keep the full URL (needed for retry); history is local-only
data, and the privacy policy says so.

### Backup is off

`android:allowBackup` went from `true` to `false`. A privacy-first
app whose data is download history, links, and settings has no
business copying that data into a cloud backup. The cost is real
and stated: a user who reinstalls starts clean, including
onboarding. That is the correct trade for this app.

### The permission audit found nothing to remove

Nine `uses-permission` entries and two system-bound services were
audited against their code paths (`PermissionAudit.kt`, the single
source of truth, rendered on the Permissions screen and repeated in
PRIVACY.md). Every one is used; none was unnecessary, so nothing
was removed, and the item is recorded as verified-with-no-removal
rather than as a removal. The closest call is
`WRITE_EXTERNAL_STORAGE`, which exists only for Android 8-9
(`maxSdkVersion="28"`).

### Delete-all is a wipe, not a clear

"Delete all my data" cancels running jobs and waits for them to
finish before deleting anything, so a cancelled job cannot write a
history record back after the wipe; then it empties the queue,
deletes every file in the app-private downloads directory, clears
history, and clears every DataStore preference. The `wiping` flag
guards `recordHistory` as belt and braces. Published files are
deliberately not deleted: they are the user's files, outside the
app. Clearing preferences includes onboarding, so the app shows
onboarding again — exactly as if just installed.

### No screen recording, verified by absence

No `MediaProjection`, screen-capture, or window-content-retrieval
API is used anywhere in the code (the only match for those names
is a comment in the accessibility service saying it never calls
them). The accessibility service was re-verified in this phase:
`canRetrieveWindowContent=false`, `canPerformGestures=false`,
five packages only, hints only, no `getRootInActiveWindow()`. The
notification listener's notification callbacks are deliberately
empty. These are code-review verifications, stated as such — this
phase was a self-audit, never a penetration test.

### The privacy policy states facts, not promises

PRIVACY.md and the in-app privacy screen say what the code does:
local-only data, network only to user-supplied URLs, no analytics
or ads, the permission list, the accessibility limits, and the
user's responsibility for what they download. It does not claim a
security level the code cannot keep, and it says plainly that
Phase 8 was a self-audit, not legal advice and not a pen test.
Copyright and platform-terms reviews reached the same honest
place: the app downloads only direct links the user supplies, never
extracts media, never bypasses DRM, logins, or paywalls, and the
user is responsible for having the right to download a file.

## 22. Phase 9 performance and APK optimization decisions (2026-12-01)

### The dependency cleanup saved 545 bytes, and that is the honest number

Removing the explicit `lifecycle-viewmodel-compose` declaration,
moving `ui-tooling-preview` to debug-only, and dropping the explicit
`ui-graphics` declaration changed the release APK from 1,892,812 to
1,892,267 bytes. R8 had already been stripping the unused classes
(Phase 8's `usage.txt` listed 20 tooling entries removed), so the
cleanup is about the dependency graph being truthful, not about
size. Claiming a bigger win would be inventing one.

### A dependency that arrives transitively is not "removed"

`lifecycle-viewmodel-compose` still arrives through
navigation-compose (14 of its classes appear in `usage.txt` as
removed by R8). The explicit declaration is gone because no
ViewModel exists in the app, but the artifact itself is still in
the graph. The same applies to `ui-graphics`, which arrives through
`androidx.compose.ui`. Both removals were verified by the build
passing, not by assuming the graph.

### Per-ABI size comes from bundletool, not from the universal APK

The universal APK (1,892,267 bytes) carries all four ABIs' native
libraries, so it overstates what any one device downloads. The
per-ABI numbers in PERFORMANCE.md are bundletool 1.18.1 `get-size
total` against device specs for each ABI (about 1.57 MB each).
The split APKs bundletool extracts store the dex uncompressed
(master split 3,068,542 bytes on disk), which is bundletool's
install-speed choice; the download sizes are the compressed
transfer sizes and are the numbers that matter.

### Platform 37 was re-checked, not assumed still missing

`sdkmanager --list` on 2026-12-01 still offers only
`platforms;android-36`. The Compose BOM stays 2025.12.01 and
OkHttp stays 4.12.0. The upgrade path is recorded in
PERFORMANCE.md and in the version catalog comments, and it waits
for Google to publish the platform.

### Device measurements are unmeasured, not estimated

Cold/warm startup, idle/overlay CPU, RAM, battery, and leaks need
a real phone with profiling tools. PERFORMANCE.md lists them as
unmeasured and the seven checklist items stay unchecked. No number
was estimated from the VM, because a VM number would be a fiction
about a phone.

### Startup was audited, not rewritten

Nothing in `Application.onCreate()` blocks the main thread and
nothing heavy is constructed eagerly, so there was no startup
optimization to make. The AGP-generated ART profile
(`assets/dexopt/baseline.prof`, 7,673 bytes) ships in the APK;
its effect is unmeasured. A Macrobenchmark baseline-profile run
needs a device and was not attempted here.

## 23. Phase 10 testing and QA decisions (2026-12-01)

### Engine tests run on the JVM with a fake Context, not Robolectric

`DownloadEngine` needs a `Context`, and the JVM stubs throw.
Robolectric would have been a new test dependency with its own
SDK downloads; a hand-written fake is 104 abstract methods.
`FakeContext` is generated from the API 36 stub by reflection,
with only the file-system surface real (a temp dir, so DataStore
works) and every other method returning a neutral default that
fails loudly if called. Two things made this harder than it
looks: `javap` wraps long signatures, so it silently dropped 9
methods; and the stub carries no nullability annotations — the
Kotlin compiler reads nullability from the SDK's external
annotations, so the 29 signatures it rejected were taken from
the compiler's own error list, verbatim. The generator script
lives in the test source's history, not in the repo: the fake is
checked in, the one-off generator is not.

### The pump bug: the task passed to runDownload must be the DOWNLOADING copy

`pump()` updated the queue entry to DOWNLOADING but launched
`runDownload(next)` with the original QUEUED copy. Progress
publishes are copies of that task, so the first update overwrote
the queue entry back to QUEUED — the UI showed a running
download as "Queued", and `runningCount()` dropped to 0, so the
concurrency limit broke mid-download. The fix is to pass the
DOWNLOADING copy in. It was found by the Phase 10 engine tests,
not by inspection: the progress-only test passed while the
state-aware probes timed out, which is what pointed at the
state rather than the download. See QA_REPORT.md.

### A flaky test server must account for the HEAD request

The engine issues HEAD before the download loop, so a flaky
endpoint set to fail twice only fails one GET. The retry test
fails three times to exercise two GET retries (delays 1 s, 2 s).
Similarly, the slow test endpoint must honour Range: the first
version ignored Range while advertising `Accept-Ranges: bytes`,
and the engine correctly treated the 200-with-resume response as
a restart. That is the designed behaviour for a lying server,
not a bug, so the server was fixed instead of the engine.

### "Fix high-priority defects" is checked on evidence, not on absence

One critical defect was found and fixed (the pump bug). No
separate high-priority defect was found: the full suite is green
and the engine scenarios all behave as specified. The item is
checked with that stated explicitly in QA_REPORT.md, rather than
left unchecked for having nothing to fix or checked silently.

## 24. Phase 11 production release decisions (2026-12-01)

### The release is split into done / prepared / Aqib-only, not claimed whole

Phase 11 has 23 items and most of them need a keystore, a phone, a
Play account, or the GitHub web UI, none of which exists on this
machine. Checking them would be fabrication. The split is recorded
in RELEASE_CHECKLIST.md and in DEVELOPMENT_STATUS.md: 10 done here,
13 Aqib-only. "Resolve release-blocking issues" is deliberately
left unchecked even though no defect was found on this machine,
because checking it would claim a verification that only a real
phone and Play Console can give. The same reasoning as Phase 10's
"fix high-priority defects" item, applied the other way: there, a
green suite was evidence about the code; here, a green suite is not
evidence about installation, upgrade, or Play review.

### Release signing reads properties, falls back to debug, never invents a key

`signingConfigs.release` reads `droiddm.keystore.file`,
`droiddm.keystore.password`, `droiddm.key.alias`, and
`droiddm.key.password` from Gradle properties or the `DROIDDM_*`
environment variables. With no keystore configured the release
build uses the debug key, exactly as Phases 1-10 did, so the build
stays measurable here. A real signing key is never generated on
this machine: the keystore is the app's identity on Play, it cannot
be replaced later, and creating it in a shared environment would
put that identity at risk. The `keytool` commands and the property
names are documented in RELEASE_CHECKLIST.md so Aqib's build is
one command, not a research task. The commented template lines in
gradle.properties are deliberately commented: uncommenting them
with real values in the project file would commit secrets.

### Data safety says "no data collected" and means it

The Data safety draft answers "not collected" for every data type.
That is verifiable, not aspirational: the dependency list has no
analytics or advertising library, the Phase 8 audit found zero log
calls, the only network traffic is the download itself, and
everything stored is on-device. The one place the draft refuses a
clean answer is encryption in transit: a user-supplied plain
`http://` link is unencrypted by the user's choice, so the draft
does not claim all traffic is encrypted.

### Content classification expects Everyone, with the downloader caveat stated

The app hosts no content and has no user interaction, so the
questionnaire answers are all "none" and the expected rating is
Everyone. The draft states the one honest caveat: the app is a
general-purpose downloader for links the user supplies, and it does
not filter or rate what sits at the other end of a link. If Play's
questionnaire asks about that, the answer is the truthful one, not
the convenient one.

### No screenshots were produced, and none were faked

There is no device or emulator on this machine. PLAY_LISTING.md
carries a shot list and graphic specs instead of images, and the
list includes the honest-state screen (playback detected, no
downloadable file) as a feature to show, not hide. A screenshot
staged to imply a YouTube or Instagram download would misrepresent
the app and is explicitly excluded from the shot list.
