# DroidDM Architecture

Version: Phase 6, v0.6.0, 2026-12-01
Status: Phases 0-6 implemented. The overlay engine follows this contract;
deviations found during implementation are recorded inline below and in
TECHNICAL_DECISIONS.md sections 15, 16, 17, and 19. If a later phase finds a reason to
change it, update this file in the same phase.

## Goals

1. Reliable Android functionality first, then the overlay, then detection, then downloads.
2. Small and quiet: target 10 MB or less per ABI, minimal idle CPU, no polling, no wake locks unless a download is actively running.
3. Honest states: the overlay must never offer a download that does not exist.
4. Privacy first: no account, no backend, no telemetry, no data leaving the device except the download itself, to the URL the user asked for.

## Module layout

Single Android application module. No premature modularization.

```
app/
  DroidDMApplication.kt
  MainActivity.kt
  core/
    permissions/   permission checks and Settings intents
    storage/       MediaStore and SAF helpers, safe filenames
    settings/      DataStore preferences
    common/        result types, time and formatting helpers
  overlay/
    FloatingOverlayService.kt   (Phase 2: service lifecycle, foreground notification)
    FloatingButtonController.kt (Phase 2: button view, drag, snap, tap)
    OverlayWindowManager.kt     (Phase 2: WindowManager add/remove, screen geometry)
    OverlayPositioner.kt        (Phase 2: pure position math, unit-tested)
    OverlayController.kt        (Phase 2: UI-facing enable/disable/sync)
    OverlayState.kt             (Phase 3: overlay phase machine, with detection)
  detection/
    PlaybackDetectionService.kt (Phase 3: NotificationListenerService gateway)
    MediaSessionObserver.kt     (Phase 3: sessions + controller callbacks)
    PlaybackStateMachine.kt     (Phase 3: pure start/pause/resume/stop logic)
    PlaybackInfo.kt             (Phase 3: session data + metadata normalisation)
    DetectionPolicy.kt          (Phase 3: per-app policy table)
    DetectionHub.kt             (Phase 3: StateFlow snapshot + diagnostics)
    DroidDMAccessibilityService.kt (Phase 3: narrow, hints-only service)
    AccessibilityEventFilter.kt (Phase 3: pure event gate)
  download/        (Phase 4: download engine)
    DownloadTask.kt             task model + DownloadState + DownloadError
    UrlValidator.kt             http/https validation, normalisation
    MimeTypeResolver.kt         MIME type from header/extension, downloadability
    FileNameResolver.kt         Content-Disposition, safe + unique filenames
    ResumePolicy.kt             Range/If-Range decision, Content-Range parsing
    RetryPolicy.kt              retryable errors, exponential backoff
    SpeedTracker.kt             rolling speed + ETA
    OkHttpDownloader.kt         streaming OkHttp downloader, Range resume
    DownloadHistory.kt          history records + DataStore JSON codec
    DownloadMetadata.kt         partial-download sidecar codec
    DownloadQueue.kt            queue, 2 concurrent, duplicate detection
    DownloadEngine.kt           orchestration: queue, workers, resume, retry
    DownloadHistoryStore.kt     DataStore history persistence
    SystemDownloadManager.kt    hand-off to the system DownloadManager
    IntegrityVerifier.kt        SHA-256 verification, Digest header
    MiniJson.kt                 tiny JSON writer/parser, no JSON library
  integration/     (Phase 5: detection + download integration)
    MediaTypeClassifier.kt      file vs web page vs protected stream
    SharedUrlExtractor.kt       pull links out of shared text
    DownloadCandidateValidator.kt  HEAD-check a link before offering it
    PanelState.kt               one panel decision from snapshot + candidate
  ui/
    onboarding/
    dashboard/
    downloads/     (Phase 6: Downloads screen + details + list filter)
      DownloadsScreen.kt        Active / Paused / Done / Failed tabs
      DownloadDetailsScreen.kt  one download: state, progress, SHA-256
      DownloadListFilter.kt     pure tab filtering + details lookup
    settings/      (Phase 6: Settings screen)
      SettingsScreen.kt         assistant, detection, downloads, notifications, privacy
    panel/         (Phase 5: contextual download action panel, rebuilt Phase 6)
      DownloadPanelActivity.kt  single-top panel entry (overlay tap, share)
      DownloadPanelScreen.kt    now playing + link check + live tasks
    components/    (Phase 6: shared UI)
      DownloadRow.kt            the one download row, used everywhere
      EmptyState.kt             the one empty state
    format/        (Phase 6: shared formatters)
      Format.kt                 formatBytes, formatEta, finished times
    theme/
      Spacing.kt                (Phase 6: spacing tokens)
```

Do not create empty packages, unused interfaces, or abstraction layers with no second use. Add a file only when a phase needs it.

## How the pieces work

### Overlay

`FloatingOverlayService` owns the overlay lifecycle. `OverlayWindowManager` talks to `WindowManager` and adds a single `TYPE_APPLICATION_OVERLAY` view. `FloatingButtonController` handles drag, edge snapping, position persistence, and taps. `OverlayPositioner` is the pure position math behind the controller, unit-tested on the JVM. `OverlayController` is the UI-facing switch: Home calls it, it checks the permission, writes the preference, and starts or stops the service.

Phase 2 implementation notes (see TECHNICAL_DECISIONS.md section 15):

- The button is a classic Android view (ImageButton), not a Compose view:
  a Service has no lifecycle owner for Compose, and the button is one
  icon in a circle.
- Position is persisted as fractions of the usable travel range, not
  pixels, so rotation restores the same relative spot.
- `OverlayState.kt` is implemented in Phase 3: the phase machine
  (DISABLED / WAITING / PLAYBACK_DETECTED / POTENTIAL_MEDIA /
  DOWNLOAD_AVAILABLE / DOWNLOAD_UNAVAILABLE / ERROR). DOWNLOAD_AVAILABLE
  stays unreachable from detection alone: detection never sees a URL,
  so the phase machine still reports DOWNLOAD_UNAVAILABLE for social
  playback. Phase 5 supplies a real URL through a different path — the
  user types or shares a link, `DownloadCandidateValidator` checks it,
  and `PanelStateResolver` decides the panel. The tap opens the
  download action panel (see below).

Phase 3 implementation notes (see TECHNICAL_DECISIONS.md section 16):

- The notification listener reads sessions only; its notification
  callbacks are empty no-ops, so no notification content is ever read.
- The accessibility service is hints-only: a passing event is recorded
  in diagnostics and never changes playback state. Off by default.
- Detection diagnostics live in memory only (capped at 50 events).
- The floating button's icon turns green while playback is detected.

Phase 5 implementation notes (see TECHNICAL_DECISIONS.md section 18):

- The tap opens `DownloadPanelActivity` (single top), which shows what
  is playing with its source app, checks a typed or shared link with a
  HEAD request, and offers a download only for a validated direct file.
- `MainActivity` is the `ACTION_SEND` target and forwards the first
  link in shared text to the panel.
- The panel shows the same `DownloadEngine.tasks` list Home shows, so
  a download started anywhere is one download in one list.

Phase 6 implementation notes (see TECHNICAL_DECISIONS.md section 19):

- Home is a dashboard: live status, Active / Done / Failed summary,
  new-download entry point, active-download preview, overlay switch.
- The Downloads screen is four tabs over the one live task list, with
  a details screen per download (live task, or history record when the
  task left the list). One shared download row serves the dashboard,
  the Downloads screen, and the panel.
- Settings are real: simultaneous downloads apply to the queue live,
  Wi-Fi only gates the engine before a download starts, per-app
  detection is filtered in the hub, clear history deletes history
  records. The public Downloads location and the notification choices
  are stored but not yet effective; both screens say so.
- Bottom navigation is Dashboard / Downloads / Settings, text-only
  (no icon dependency).

Rules:

- One overlay instance at most. Starting the service twice must not create a second button.
- The overlay is a small button, not a full window, until the user taps it.
- Position is persisted in DataStore and restored on start.
- The overlay disappears when the user disables it, when the permission is revoked, and when the service stops.
- The overlay does not poll. It reacts to state changes pushed to it.

Overlay state machine:

```
DISABLED -> WAITING -> PLAYBACK_DETECTED -> POTENTIAL_MEDIA
  -> DOWNLOAD_AVAILABLE | DOWNLOAD_UNAVAILABLE | ERROR
```

Only `DOWNLOAD_AVAILABLE` shows an actionable download. `DOWNLOAD_UNAVAILABLE` shows a short, honest explanation. `PLAYBACK_DETECTED` and `POTENTIAL_MEDIA` show at most a neutral indicator, never a download button.

### Playback detection

Detection is event driven. There is no timer scanning the screen.

The primary source is the media session route, and this is the most important Phase 0 finding:

- `MediaSessionManager.getActiveSessions()` needs either `MEDIA_CONTENT_CONTROL`, which is only granted to system apps, or an enabled `NotificationListenerService`.
- DroidDM therefore uses a `NotificationListenerService` as its media session gateway. The user enables notification access in Settings. The listener passes its component name to `getActiveSessions()` and registers `OnActiveSessionsChangedListener`.
- From each `MediaController` we read only: package name, playback state, title, artist, and duration, when the playing app publishes them.
- No media URL is exposed by this API. Ever. Detection and extraction are separate, and the architecture keeps them separate.

The secondary source is `AccessibilityService`, optional and off by default. It is a fallback for apps that do not publish a usable media session. It observes window and content change events only for packages on the supported list, filters everything else out, and never reads passwords, messages, or unrelated screen content. It performs no clicks and no automation. See TECHNICAL_DECISIONS.md for why it is optional and high risk on Google Play.

Detection policy (`DetectionPolicy.kt`) classifies each supported app:

- Playback metadata accessible: yes, no, or partial.
- Playback activity detectable: yes or no.
- Media resource directly available: almost always no for YouTube, Facebook, Instagram; yes only for direct browser files.
- User-shared URL supported: yes.
- Protected media: yes for DRM or authenticated streams.

The detection service emits `PlaybackState` events. The overlay subscribes to them. Detection never starts a download on its own.

### Download engine

Two download paths, chosen by the task:

1. Android `DownloadManager` for ordinary direct downloads. It handles retries, connectivity changes, and system notifications.
2. Custom OkHttp downloader for downloads that need pause and resume with HTTP Range, progress, speed, and ETA. Streaming writes only, never load a whole file into memory.

`UrlValidator` checks a URL before any download: scheme must be http or https, no credentials, no whitespace, host must be present. Redirects are followed only to http or https (OkHttp is configured to reject other schemes). `MimeTypeResolver` decides whether a response is a downloadable type, not an HTML login or error page pretending to be a file.

`DownloadQueue` holds tasks, enforces the simultaneous download limit (2 in this phase), and de-duplicates by normalised URL while a task is active.

Resume validation, before resuming a partial file: server must support Range, resource identity must match by ETag where the server sends one, and the stored size must be less than the total size. If any check fails, restart from the beginning instead of corrupting the file. Resume is sent as `Range` plus `If-Range` (ETag); a server that ignores the range and answers 200 restarts the file.

Phase 4 deviation from the original plan: storage is the app-private files directory, not the public Downloads collection through MediaStore. MediaStore and the user-chosen download folder arrive in Phase 7 with the download-location setting. The app-private directory needs no storage permission, so v0.4.0 asks for nothing new, and completed files are still shareable from the app. Filenames are sanitized: no path separators, no traversal, no control characters, and a unique suffix on collision. Partial files use a `.partial` suffix and are only renamed on verified completion. Interrupted downloads keep their partial file plus a `.meta` sidecar, and are recovered as PAUSED on the next launch.

State is kept in a small DataStore JSON history store (100 records, corrupt entries skipped). Room was not needed: history is a single append-mostly list with no queries beyond "latest first". See TECHNICAL_DECISIONS.md section 17.

### UI

Jetpack Compose, Material 3, dark first. Screens: onboarding, dashboard, downloads (all, active, paused, completed, failed), download details, settings. Navigation is a single NavHost in the app module. ViewModels hold StateFlow state. No networking or file I/O on the main thread.

Onboarding explains, in order, what the app does, how the overlay works, what notification access observes and what it does not, why accessibility is optional, and which permissions are optional. Permissions are requested one at a time, after the explanation, never all at once on first launch.

### Notifications and foreground services

- The floating button runs in a foreground service of type `specialUse`
  (Phase 2), with the subtype property declared in the manifest. The
  service shows an ongoing notification with a "Turn off" action, calls
  `startForeground()` at once, and is `START_STICKY` so the button comes
  back after a system kill. Swiping the app away does not stop it; the
  user turns it off from Home or the notification.
- Download progress uses a notification channel for downloads. A foreground service of type `dataSync` runs only while a download is active, calls `startForeground()` within 10 seconds, and stops when the queue is empty. Phase 4 deviation: the `dataSync` service is not built yet. In v0.4.0 downloads run on the application coroutine scope while the app is in the foreground; the service and its progress notification arrive in Phase 7. A download started from Home therefore pauses if the system kills the app process, and resumes from its partial file on the next launch.
- Android 15 caps `dataSync` foreground services at 6 hours per 24 hour window. Long downloads must be able to resume through the queue instead of holding a service open forever.
- Android 15 also narrows the overlay background-start exemption: an app holding `SYSTEM_ALERT_WINDOW` may start a foreground service from the background only while it has a visible overlay window. The overlay is therefore shown before starting the service from the background, never after.
- No foreground service runs just to keep detection alive. Detection is event driven through the notification listener.

## Data flow

```
Playing app
  -> MediaSession (published by the app)
  -> NotificationListenerService + MediaSessionManager
  -> PlaybackDetectionService (state machine + policy)
  -> OverlayState
  -> FloatingOverlayService (button, or honest unavailable state)
  -> User tap
  -> DownloadValidator (is there a legitimate direct URL?)
  -> DownloadManager / HttpDownloader (streaming, Range resume)
  -> MediaStore (file) + local history
  -> Dashboard / Downloads UI + notification
```

A second, independent flow needs no detection at all:

```
User pastes or shares a URL
  -> DownloadValidator
  -> Download engine
  -> File + history
```

## Dependencies

Every dependency needs a justification. Planned, to be pinned in Phase 1:

| Dependency | Why |
| --- | --- |
| Jetpack Compose BOM, Material 3, Activity Compose, Lifecycle ViewModel Compose | UI and state. The app is Compose only. |
| DataStore Preferences | Small settings and overlay position. No database for this. |
| DataStore Preferences (second file, JSON) | Download history, 100 records. No Room: history is one append-mostly list. |
| OkHttp 4.12.0 | Custom downloads with Range resume, progress, and redirect control. 5.5.1 needs compileSdk 37, which Google has not published; revisit in Phase 9. |
| MiniJson (own code, in `core/download`) | Tiny strict JSON writer/parser for the history store. No JSON library dependency. |
| AndroidX Core KTX, Lifecycle | Standard Android plumbing. |
| JUnit, AndroidX Test | Unit and instrumentation tests. |

Not used: Retrofit, Hilt or Dagger, RxJava, Firebase, any analytics or ads SDK, any backend. Room was considered in Phase 4 and not justified: download history is one append-mostly list in a DataStore JSON file. WorkManager only for deferrable retry work, not for active downloads.

## Performance budget

- Release APK: target 10 MB or less per ABI. Measured in Phase 1 (baseline) and Phase 9 (final). If it exceeds the target, Phase 9 produces a size breakdown and optimizes the largest contributors. Functionality, security, and compatibility are not cut to hit the number.
- Cold startup: target under 500 ms on capable devices, excluding system scheduling delays. Measured, not claimed.
- Idle CPU: near zero. No polling loops, no periodic timers for detection.
- RAM: measure the overlay service and the app process separately in Phase 9.
- Battery: no wake locks except during an active download, and no background service kept alive for detection.

## Security and privacy

- No data leaves the device except the download request itself, to the URL the user supplied.
- URLs are validated before use. Redirects to non-http(s) schemes are rejected. Filenames are sanitized. Partial files are kept separate from completed files.
- No logging of full URLs, tokens, or file contents. Logs, if any, record package names and status codes only.
- No screen recording, no keystroke or password capture, no message reading, no unrelated screen content collection.
- Download history is local and clearable from Settings.

## Testing

- Unit tests for validation, filename sanitizing, state machine transitions, queue and resume logic.
- Instrumentation tests for overlay lifecycle, permission denial and revocation, and download flows against local test files.
- Manual real-device tests for overlay over YouTube, Facebook, Instagram, Chrome, Firefox, and a local media player, recorded per app in COMPATIBILITY.md: playback detectable, metadata accessible, overlay appears, legitimate URL available, download works, limitations.
- A passing overlay test is not a passing extraction test. They are recorded separately.
