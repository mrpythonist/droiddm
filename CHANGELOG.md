# Changelog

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
