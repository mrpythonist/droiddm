# DroidDM

DroidDM is a lightweight Android download assistant. It shows a small floating download button when supported media is playing in another app, and it downloads direct files through its own download manager.

It is a system utility, not a media app. It has no account, no backend, no ads, and no analytics.

## What it does

- Shows a floating download button over other apps, when you turn it on and grant the overlay permission.
- Detects playback that Android exposes through media sessions, and shows the title and app when that information is available.
- Downloads direct HTTP and HTTPS files: MP4, MP3, M4A, PDF, ZIP, APK, and other direct resources.
- Manages downloads with pause, resume, retry, cancel, queueing, progress, speed, and history.
- Accepts a URL you paste or share to it, when no downloadable link is exposed by the playing app.

## What it does not do

This matters more than the feature list.

DroidDM does not download videos from YouTube, Facebook, or Instagram. Android does not expose a downloadable media URL for those apps, and their streams are protected. DroidDM does not bypass DRM, encryption, authentication, paywalls, or platform download restrictions.

When playback is detected but no legitimate downloadable resource is available, the floating button says so instead of offering a fake download. That is deliberate.

DroidDM does not record your screen, read private messages, collect browsing history, or send your data anywhere. Download history stays on the device and can be cleared.

## Requirements

- Android 8.0 (API 26) or later.
- Overlay permission ("Display over other apps"), granted by you in Settings.
- Notification access, if you want playback detection. This is how Android lets a third-party app read active media sessions. Without it, DroidDM can still download URLs you paste or share, but it cannot detect playback in other apps.
- Storage: completed files go where you choose in Settings — the public Downloads folder (MediaStore on Android 10+, the legacy folder on Android 8–9 with the storage permission) or a folder you pick. The app-private folder is the default and needs no permission.

## Permissions, in plain language

| Permission | Why it is needed |
| --- | --- |
| Display over other apps | To draw the floating button over other apps. |
| Notification access | To read active media sessions: app name, playback state, title and duration when the playing app publishes them. No message content is read. |
| Notifications (Android 13+) | To show download progress and completion. |
| Internet | To download the files you ask for. |
| Foreground service (data sync) | To keep an active download running while you use another app. |
| Storage (Android 8–9 only) | To save finished files to the public Downloads folder on Android 8 and 9. Android 10 and later use MediaStore and do not need it. |
| Accessibility (optional, off by default) | Only as a fallback for playback detection where the media session route is not enough. See TECHNICAL_DECISIONS.md. It is not required for downloads. |

## Status

Phase 8, Security & Privacy (v0.8.0), is implemented, built, and pushed (head 146f6586). DroidDM detects what is playing through media sessions, shows it live on Home, turns the floating button's icon green while playback is detected, downloads direct files, and keeps a download running in the background with a dataSync foreground service and progress notifications. Completed files go to the location you choose in Settings. Phase 8 hardened the download path: redirects are followed by hand under a strict policy, error messages are scrubbed of links, every permission is audited with its justification, app backup is off, and Settings has "Delete all my data" plus a privacy policy. Phase 9, Performance & APK Optimization (v0.9.0), is implemented, built, and pushed (head b03b2677): the dependency graph was audited and cleaned, the APK and AAB were measured (universal APK 1,892,267 bytes, AAB 4,380,176 bytes, about 1.57 MB per ABI on Play), and the results are documented in PERFORMANCE.md. Startup time, CPU, RAM, battery, and leaks still need a real phone and are marked unmeasured there. Phase 10, Testing & QA (v0.10.0), is implemented and built (not yet pushed): the suite grew from 274 to 349 tests, all passing, including engine-level integration tests against a loopback server, and the testing found and fixed one real defect — a running download was published as QUEUED, which also broke the concurrency limit mid-download. The full report is in QA_REPORT.md. See DEVELOPMENT_STATUS.md for the full checklist, and DEVELOPMENT_ROADMAP.md for the phase plan.

Current phase work:

- Phase 0 v0.0.1: research and documentation. Done.
- Phase 1 v0.1.0: project foundation. Done. Gradle release APK built and
  measured (see Build below).
- Phase 2 v0.2.0: floating overlay engine. Done, except the real-device
  tests (overlay over YouTube, Facebook, Instagram, Chrome, Firefox, and
  CPU/RAM measurement), which need a phone.
- Phase 3 v0.3.0: playback detection engine. Done, except the real-device
  tests (playback detection in YouTube, Facebook, Instagram, Chrome,
  Firefox), which need a phone.
- Phase 4 v0.4.0: download engine. Done, except the real-network
  large-file test, which needs a phone. The engine downloads real
  direct files with pause, resume, retry, queueing, progress, speed,
  ETA, and history; 144/144 unit tests pass, release APK 1,726,860
  bytes (1.65 MiB).
- Phase 5 v0.5.0: media and download integration. Done. Tapping the
  floating button opens a download panel that shows what is playing
  and checks a typed or shared link before offering a download; a
  download button appears only for a validated direct file. 185/185
  unit tests pass, release APK 1,734,088 bytes (1.65 MiB). The live
  on-phone run (overlay tap, real share, real-network download) is
  unverified and needs a phone.
- Phase 6 v0.6.0: user interface. Done. The dashboard, the Downloads
  screen (Active / Paused / Done / Failed tabs plus a details screen
  per download), and the Settings screen (floating assistant,
  detection per app, simultaneous downloads, Wi-Fi only, download
  location, notifications, privacy) are built on the real engine and
  the real detection snapshot. 210/210 unit tests pass, release APK
  1,853,536 bytes (1.77 MiB). How it looks and feels on a phone is
  unverified and needs a phone.
- Phase 7 v0.7.0: Android system integration. Pushed (head 1825c6eb).
  A dataSync foreground service keeps downloads running in the
  background, with progress, completion, and failure notifications
  (and Pause/Cancel actions) on two new channels; completed files go
  to the public Downloads folder or a folder you pick; a restart
  tells you which downloads are waiting paused; Settings shows
  battery-optimization state and guidance. 250/250 unit tests pass,
  release APK 1,883,192 bytes (1.80 MiB). The per-version and
  per-manufacturer tests need real devices and stay unchecked.
- Phase 8 v0.8.0: security and privacy. Pushed (head 146f6586).
  Redirects are followed by hand (at most five hops, no HTTPS to
  HTTP downgrade, each target re-validated); error messages are
  scrubbed of links; every permission is audited and disclosed;
  app backup is off; Settings has "Delete all my data" and a
  privacy policy (PRIVACY.md). 274/274 unit tests pass, release APK
  1,892,812 bytes (1.80 MiB). This was a code self-audit, not a
  penetration test.
- Phase 9 v0.9.0: performance and APK optimization. Pushed (head
  b03b2677). Dependencies audited and cleaned (545 bytes saved; R8 had
  already stripped the unused classes), universal APK 1,892,267
  bytes (1.80 MiB), AAB 4,380,176 bytes (4.18 MiB), about 1.57 MB
  per ABI on Play, well under the 10 MB target. 274/274 unit tests
  pass. Startup time, CPU, RAM, battery, and leaks are unmeasured
  and need a phone; see PERFORMANCE.md.
- Phase 10 v0.10.0: testing and QA. Pushed (head 839648b8). The
  suite grew from 274 to 349 tests, all passing, including
  engine-level integration tests against a loopback server (pause,
  resume, retry, recovery, gates, concurrency, shutdown). The
  testing found and fixed one real defect: a running download was
  published as QUEUED, which also broke the concurrency limit
  mid-download. Release APK 1,892,275 bytes (1.80 MiB). Full
  report in QA_REPORT.md. Supported apps and manufacturers still
  need real devices and stay unchecked.
- Phase 11 v1.0.0: production release. Built, not yet pushed. The
  final phase: branding and launcher icon finalized, release
  signing configured (keystore is Aqib-only), privacy policy
  finalized at v1.0.0, Play listing drafts written (description,
  Data safety, content classification, accessibility disclosure,
  permissions review), and the release checklist in
  RELEASE_CHECKLIST.md splits the rest honestly: signed APK/AAB,
  install and upgrade verification, screenshots, Play submission,
  and the v1.0.0 tag are all Aqib-only. Source and docs are
  complete in the repo; they publish with the push and the tag.

## Supported apps (detection)

Playback detection reads media sessions, so it can see what is playing
and its title when the app publishes it. It never sees a downloadable
file: no app below exposes one, so a download is never offered from
detection alone. The fallback is sharing or pasting a direct link.

| App | Playback detectable | Metadata | Downloadable from detection |
| --- | --- | --- | --- |
| YouTube | Yes | Usually | No |
| Facebook | Yes | Sometimes | No |
| Instagram | Yes | Sometimes | No |
| Chrome | Yes | Usually | No (direct file links only, Phase 4) |
| Firefox | Yes | Usually | No (direct file links only, Phase 4) |

Per-app detection still needs real-device testing; the table above is
what the code expects, not what a phone has confirmed.

## Build

Prerequisites: JDK 17 and the Android SDK (platform 36, build-tools 36.0.0).
Set `sdk.dir` in `local.properties` (never committed), then:

```sh
chmod +x gradlew   # the snapshot push cannot carry the executable bit
export GRADLE_OPTS="-Djava.net.preferIPv4Stack=true"  # daemon fix, see below
./gradlew assembleRelease   # R8 + resource shrinking, version 0.3.0
./gradlew testDebugUnitTest # unit tests
```

The release build is currently signed with the debug key so a baseline APK
can be measured. Real release signing is Aqib-only and lands in Phase 11.

Verified toolchain (Phase 1, completed 2026-11-30):

- Kotlin 2.4.21, Android Gradle Plugin 9.5.0, Gradle 9.6.0, JDK 17.0.21.1
  (Temurin). AGP 9.5 has built-in Kotlin support: the
  `org.jetbrains.kotlin.android` plugin is rejected and must not be added.
- compileSdk 36, targetSdk 36, minSdk 26
- Jetpack Compose BOM **2025.12.01** (UI 1.10.0, Material 3 1.4.0,
  core-ktx 1.17.0). BOM 2026.11.01 and 2026.09.00 both require
  compileSdk 37, and Google has not published a platform-37 package yet
  (checked 2026-11-30), so 2025.12.01 is the latest BOM that builds
  against API 36. Upgrade in Phase 9 when platform 37 ships.
- OkHttp 4.12.0 for custom downloads (Phase 4), Android DownloadManager for
  ordinary downloads. OkHttp 5.5.1 is unusable: its Android artifact needs
  compileSdk 37, which Google has not published.

Baseline release APK (Gradle, R8 + resource shrinking, 2026-12-01):
**1,853,536 bytes (1.77 MiB)**, versionCode 6, versionName 0.6.0,
210/210 unit tests pass. Well under the 10 MB per-ABI target. (Phase 5
baseline was 1,734,088 bytes at v0.5.0; the UI screens, settings, and
the shared download row added 119,448 bytes.)

Environment note: the Gradle daemon needs loopback TCP, and the client
resolves `localhost` to IPv6 (::1) while the daemon listens on 127.0.0.1,
so without `GRADLE_OPTS="-Djava.net.preferIPv4Stack=true"` the build
fails with "A new daemon was started but could not be connected to".
(In Muse: Settings -> Permissions -> Direct network protocols ->
other_tcp must also be enabled for the build machine.) The unit-test
executor needs the same IPv4 flag; it is set in app/build.gradle.kts.

## Documentation

- ARCHITECTURE.md: how the app is structured and how the pieces talk to each other.
- TECHNICAL_DECISIONS.md: the decisions made in Phase 0, with the evidence behind them and what was rejected.
- DEVELOPMENT_ROADMAP.md: the phase plan from v0.0.1 to v1.0.0.
- DEVELOPMENT_STATUS.md: the master checklist, updated after every phase.
- PRIVACY.md, PERFORMANCE.md, COMPATIBILITY.md: added in later phases (see the roadmap).

## Privacy

No account. No cloud backend. No telemetry. No analytics. No ads. Local download history only, with clear history. See PRIVACY.md when it lands in Phase 8, and TECHNICAL_DECISIONS.md now for the privacy decisions already made.

## License

To be decided before v1.0.0. Do not assume a license from this file alone.
