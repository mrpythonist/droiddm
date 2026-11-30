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
| Compose BOM | 2026.11.01 | Phase 1 correction: Phase 0 listed 2026.11.00, which does not exist. 2026.11.01 is the latest BOM per Google Maven metadata, verified 2026-11-29. |
| OkHttp | 5.5.1 | Current stable OkHttp line observed Nov 2026. Fallback is 4.12.0 if 5.x causes a problem in Phase 4. |
| core-ktx | 1.20.0-alpha01 | Phase 1 correction: the ktx extensions moved into core itself, so this artifact is empty (0 classes). It must match core 1.20.0-alpha01, which Compose UI 1.14.0-alpha01 pulls in; core-ktx 1.18.0 duplicates core's classes and breaks R8/d8. |

Phase 1 verification notes (2026-11-29):

- The Gradle build itself could not run in the build VM: the Gradle daemon
  needs loopback TCP and the sandbox blocks direct TCP (`other_tcp: Deny`).
  The toolchain was verified instead by resolving every dependency from
  Google Maven / Maven Central (128 artifacts, max-version conflict
  resolution, same rule Gradle uses), compiling all sources with kotlinc
  2.4.21 + the Compose compiler plugin, linking resources with aapt2, and
  dexing with d8. All 7 unit tests pass. The Gradle release build, R8 run,
  and shrunk baseline APK size are still pending and need direct TCP
  enabled for the build machine.
- Dependency resolution also corrected the BOM version (2026.11.00 does not
  exist; 2026.11.01 is latest) and core-ktx (1.20.0-alpha01, see table).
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
