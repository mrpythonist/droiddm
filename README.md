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
- Storage is handled through MediaStore and the Storage Access Framework. DroidDM does not ask for broad storage access.

## Permissions, in plain language

| Permission | Why it is needed |
| --- | --- |
| Display over other apps | To draw the floating button over other apps. |
| Notification access | To read active media sessions: app name, playback state, title and duration when the playing app publishes them. No message content is read. |
| Notifications (Android 13+) | To show download progress and completion. |
| Internet | To download the files you ask for. |
| Foreground service (data sync) | To keep an active download running while you use another app. |
| Accessibility (optional, off by default) | Only as a fallback for playback detection where the media session route is not enough. See TECHNICAL_DECISIONS.md. It is not required for downloads. |

## Status

Phase 1, Project Foundation (v0.1.0), is implemented. The app shell builds
and its unit tests pass, but the Gradle release build is blocked in the
build VM (see Build below). See DEVELOPMENT_STATUS.md for the full
checklist, and DEVELOPMENT_ROADMAP.md for the phase plan.

Current phase work:

- Phase 0 v0.0.1: research and documentation. Done.
- Phase 1 v0.1.0: project foundation. Implemented; Gradle release APK
  pending the environment fix below.
- Phase 2 v0.2.0: floating overlay engine. Next.

## Build

Prerequisites: JDK 17 and the Android SDK (platform 36, build-tools 36.0.0).
Set `sdk.dir` in `local.properties` (never committed), then:

```sh
chmod +x gradlew   # the snapshot push cannot carry the executable bit
./gradlew assembleRelease   # R8 + resource shrinking, version 0.1.0
./gradlew testDebugUnitTest # unit tests
```

The release build is currently signed with the debug key so a baseline APK
can be measured. Real release signing is Aqib-only and lands in Phase 11.

Verified toolchain (Phase 1, 2026-11-29):

- Kotlin 2.4.21, Android Gradle Plugin 9.5.0, Gradle 9.6.0, JDK 17.0.21.1
  (Temurin)
- compileSdk 36, targetSdk 36, minSdk 26
- Jetpack Compose BOM **2026.11.01** (Phase 0 listed 2026.11.00; that version
  does not exist), Material 3
- OkHttp 5.5.1 for custom downloads (Phase 4), Android DownloadManager for
  ordinary downloads

Environment note: the Gradle daemon needs loopback TCP. In sandboxes where
direct TCP is blocked, `./gradlew` fails with "Could not dispatch a message
to the daemon". Enable direct TCP for the build machine (in Muse: Settings
-> Permissions -> Direct network protocols -> other_tcp), then retry the
build. The code itself was verified in Phase 1 with the toolchain directly
(kotlinc + aapt2 + d8); see CHANGELOG.md for the manual-verification
results and limits.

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
