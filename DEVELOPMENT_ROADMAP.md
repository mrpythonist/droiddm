# DroidDM Development Roadmap

Phase plan from v0.0.1 to v1.0.0. One phase per day, in order, no skipping. A phase is done only when its items are implemented, built, tested, and verified. See DEVELOPMENT_STATUS.md for the checklist.

## Phase 0: Research and Feasibility, v0.0.1

Status: complete, 2026-11-29.

Inspect the repo and environment, verify toolchain versions, research overlay, MediaSession, Accessibility and Play policy, background execution, and foreground service rules, evaluate the 10 MB target, define supported versions and apps, and write README.md, ARCHITECTURE.md, TECHNICAL_DECISIONS.md, and this roadmap.

Key finding: playback detection for other apps needs an enabled NotificationListenerService. Raw MediaSessionManager access is system-only. AccessibilityService is optional, off by default, and high risk on Google Play.

## Phase 1: Project Foundation, v0.1.0

Initialize the Kotlin Android project with Gradle Kotlin DSL. Configure AGP 9.5.0, Kotlin 2.4.21, compileSdk 36, targetSdk 36, minSdk 26, Jetpack Compose and Material 3. Build the app shell, theme, navigation, onboarding, and permission management. Configure the release build with R8 and resource shrinking. Generate the first release APK and measure the baseline size.

Deliverable: a buildable app that opens, onboards, and explains permissions. No overlay, detection, or downloads yet.

## Phase 2: Floating Overlay Engine, v0.2.0

WindowManager integration, overlay permission flow, draggable floating button, edge snapping, position persistence, portrait and landscape, cutout handling, enable and disable, duplicate prevention, lifecycle management, permission revocation, and service termination handling.

Acceptance: the button appears over other apps after permission is granted, can be moved, does not duplicate, disappears when disabled, and uses no continuous CPU.

Real-device overlay tests over YouTube, Facebook, Instagram, Chrome, and Firefox are Aqib-only and are recorded per app.

## Phase 3: Playback Detection Engine, v0.3.0

NotificationListenerService plus MediaSessionManager observation, MediaController integration, playback state machine, supported-app policies, missing metadata handling, unsupported-app handling, event filtering, detection diagnostics, and connecting detection to overlay visibility.

AccessibilityService is investigated here and implemented narrowly only if justified. It stays off by default.

Acceptance: active and inactive playback are distinguished where Android exposes the information, the button does not appear for unrelated activity, unavailable metadata is handled gracefully, and no app is falsely claimed as supported.

## Phase 4: Download Engine, v0.4.0

Download task model, direct HTTP and HTTPS downloads, URL validation, DownloadManager integration, custom OkHttp downloader with Range resume, MIME and filename detection, Content-Disposition handling, content length, streaming writes, queue, concurrency limits, progress, speed, ETA, cancel, pause, resume, ETag validation, retry, network interruption, expired URL, HTTP error, and insufficient storage handling, safe filenames, path traversal prevention, duplicate detection, history, and file integrity verification.

Acceptance: real test files download successfully, recover from interruptions, verify where possible, handle low storage, and never load a whole file into RAM.

## Phase 5: Media and Download Integration, v0.5.0

Connect detection to the overlay, add the contextual download action panel, authorized media resource validation, supported media URL handling, manual URL input, Share menu integration, media type identification, unsupported and protected media handling, unavailable download state, misleading-button prevention, source app identification, download initiation from the overlay, and the end-to-end workflow.

Acceptance: the supported end-to-end workflow works, no fake extraction exists, no misleading download button exists, and the download manager works independently of detection.

## Phase 6: User Interface, v0.6.0

Dark-first UI. Dashboard, downloads screens for all, active, paused, completed, and failed, download details, download controls, floating assistant settings, detection settings, supported app preferences, download location, simultaneous download limits, network preferences, notification settings, privacy settings, clear history, empty states, error states, loading states, accessibility labels, Compose recomposition optimization, and UI responsiveness.

## Phase 7: Android System Integration, v0.7.0

Notification channels, download progress notifications, foreground service behaviour, notification permission handling, background execution restrictions, service termination and recovery, device restart handling, MediaStore integration, SAF support where needed, battery optimization guidance, manufacturer-specific battery restrictions, and compatibility testing across Android 8 through 17.

## Phase 8: Security and Privacy, v0.8.0

Permission audit, unnecessary permission removal, URL validation, unsafe redirect handling, path traversal prevention, secure temporary files, no sensitive URL logging, local-only data, no unnecessary network requests, no hidden screen recording, no unrelated screen-content collection, transparent permission disclosures, local data deletion, AccessibilityService compliance review, copyright and platform terms review, and PRIVACY.md.

## Phase 9: Performance and APK Optimization, v0.9.0

Dependency audit, unused dependency removal, R8 and resource shrinking, APK content inspection, native library sizes, unused resource removal, vector asset optimization, startup optimization, cold and warm startup measurement, idle and overlay CPU profiling, RAM profiling, memory leak investigation, battery measurement, background event optimization, no-polling verification, per-ABI and universal APK sizes, AAB generation, Play Store delivery size estimate, and PERFORMANCE.md.

## Phase 10: Testing and Quality Assurance, v0.10.0

Playback state transitions, detection filtering, overlay lifecycle, permission denial and revocation, URL validation, HTTP errors, MIME detection, filename handling, download progress, pause, resume, retry, interrupted downloads, insufficient storage, duplicate downloads, service shutdown and recovery, network switching, lifecycle interruptions, concurrent downloads, supported applications, multiple manufacturers, regression testing, defect fixes, and a QA report.

## Phase 11: Production Release, v1.0.0

Branding, launcher icon, release signing, signed release APK and AAB, installation and upgrade verification, privacy policy finalization, Play description, screenshots, promotional assets, Data safety declarations, AccessibilityService disclosures where applicable, Play permissions policy review, content classification, final release verification, internal testing build, release-blocking fixes, production release preparation, v1.0.0 GitHub tag, source publication, and documentation publication.

Release signing credentials and Play submission are Aqib-only. The build can prepare everything else.

## After v1.0.0

Not in scope for this roadmap: a Play listing submission by the agent, any media extraction for protected apps, and any feature not on the master checklist. New work starts a new checklist.
