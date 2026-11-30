# DroidDM – Master Development Checklist

Project: DroidDM
Type: Native Android Floating Download Assistant
Language: Kotlin
UI: Jetpack Compose
Minimum Android: Android 8.0 (API 26)
Target APK Size: ≤ 10 MB per ABI (optimization target)
Release Target: v1.0.0

Status: Phase 0 complete 2026-11-29. Phase 1 implemented 2026-11-29, Gradle release build BLOCKED (see run note below). Phases 2-11 unchecked. Schedule: one phase per day, daily cron ~11:45 PKT.
Repo: mrpythonist/droiddm (empty at start).

---

## Run notes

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
- [ ] Configure R8 optimization
- [ ] Configure resource shrinking
- [ ] Generate initial release APK
- [ ] Measure baseline APK size

## Phase 2 – Floating Overlay Engine (v0.2.0)

- [ ] Implement overlay permission flow
- [ ] Implement WindowManager integration
- [ ] Create floating download button
- [ ] Implement draggable functionality
- [ ] Implement screen-edge snapping
- [ ] Persist floating button position
- [ ] Support portrait orientation
- [ ] Support landscape orientation
- [ ] Handle display cutouts
- [ ] Implement overlay enable/disable
- [ ] Prevent duplicate overlay instances
- [ ] Implement lifecycle management
- [ ] Handle permission revocation
- [ ] Handle service termination
- [ ] Test overlay over YouTube
- [ ] Test overlay over Facebook
- [ ] Test overlay over Instagram
- [ ] Test overlay over Chrome
- [ ] Test overlay over Firefox
- [ ] Measure overlay CPU and RAM usage

## Phase 3 – Playback Detection Engine (v0.3.0)

- [ ] Implement MediaSession observation
- [ ] Implement MediaController integration
- [ ] Identify accessible playback metadata
- [ ] Investigate AccessibilityService integration
- [ ] Implement permitted AccessibilityService functionality if justified
- [ ] Implement playback state machine
- [ ] Detect playback start events
- [ ] Detect playback stop events
- [ ] Detect playback pause events
- [ ] Identify application package names
- [ ] Implement supported application policies
- [ ] Handle missing media metadata
- [ ] Handle unsupported applications
- [ ] Filter unrelated accessibility events
- [ ] Connect detection engine to floating overlay
- [ ] Implement detection diagnostics
- [ ] Test YouTube playback detection
- [ ] Test Facebook playback detection
- [ ] Test Instagram playback detection
- [ ] Test Chrome playback detection
- [ ] Test Firefox playback detection
- [ ] Document per-application detection capabilities

## Phase 4 – Download Engine (v0.4.0)

- [ ] Design download task model
- [ ] Implement direct HTTP/HTTPS downloads
- [ ] Implement URL validation
- [ ] Integrate Android DownloadManager
- [ ] Implement custom OkHttp downloader where necessary
- [ ] Implement MIME-type detection
- [ ] Implement filename detection
- [ ] Implement Content-Disposition handling
- [ ] Detect content length
- [ ] Implement streaming downloads
- [ ] Implement download queue
- [ ] Implement concurrent download limits
- [ ] Implement progress tracking
- [ ] Implement download speed calculation
- [ ] Implement remaining-time estimation
- [ ] Implement cancellation
- [ ] Implement pause functionality where supported
- [ ] Implement HTTP Range-based resume
- [ ] Validate ETag and resource identity
- [ ] Implement retry functionality
- [ ] Handle network interruptions
- [ ] Handle expired URLs
- [ ] Handle HTTP errors
- [ ] Handle insufficient storage
- [ ] Implement safe filenames
- [ ] Prevent unsafe file paths
- [ ] Implement duplicate download detection
- [ ] Implement download history
- [ ] Implement file integrity verification
- [ ] Test large file downloads

## Phase 5 – Media and Download Integration (v0.5.0)

- [ ] Connect playback detection with floating overlay
- [ ] Implement contextual download action panel
- [ ] Implement authorized media resource validation
- [ ] Implement supported media URL handling
- [ ] Implement manual URL input
- [ ] Implement Android Share menu integration
- [ ] Implement supported media type identification
- [ ] Handle unsupported media
- [ ] Handle protected and DRM media
- [ ] Implement unavailable download state
- [ ] Prevent misleading download buttons
- [ ] Identify source application
- [ ] Implement download initiation from overlay
- [ ] Implement end-to-end download workflow
- [ ] Test downloads independently of playback detection

## Phase 6 – User Interface (v0.6.0)

- [ ] Design premium dark-first UI
- [ ] Implement dashboard
- [ ] Implement active downloads screen
- [ ] Implement paused downloads screen
- [ ] Implement completed downloads screen
- [ ] Implement failed downloads screen
- [ ] Implement download details screen
- [ ] Implement download controls
- [ ] Implement floating assistant settings
- [ ] Implement detection settings
- [ ] Implement supported application preferences
- [ ] Implement download location settings
- [ ] Implement simultaneous download limits
- [ ] Implement network preferences
- [ ] Implement notification settings
- [ ] Implement privacy settings
- [ ] Implement clear history functionality
- [ ] Implement empty states
- [ ] Implement error states
- [ ] Implement loading states
- [ ] Add accessibility labels
- [ ] Optimize Compose recomposition
- [ ] Optimize UI responsiveness

## Phase 7 – Android System Integration (v0.7.0)

- [ ] Implement notification channels
- [ ] Implement download progress notifications
- [ ] Implement appropriate foreground service behavior
- [ ] Handle notification permissions
- [ ] Handle background execution restrictions
- [ ] Handle service termination and recovery
- [ ] Handle device restart where appropriate
- [ ] Implement MediaStore integration
- [ ] Implement Storage Access Framework support where needed
- [ ] Handle battery optimization guidance
- [ ] Test manufacturer-specific battery restrictions
- [ ] Test Android 8 compatibility
- [ ] Test Android 10 compatibility
- [ ] Test Android 12 compatibility
- [ ] Test Android 13 compatibility
- [ ] Test Android 14 compatibility
- [ ] Test Android 15 compatibility
- [ ] Test Android 16 and later compatibility
- [ ] Verify foreground service requirements
- [ ] Verify latest Android platform restrictions

## Phase 8 – Security & Privacy (v0.8.0)

- [ ] Audit requested permissions
- [ ] Remove unnecessary permissions
- [ ] Validate external URLs
- [ ] Handle unsafe redirects
- [ ] Prevent path traversal
- [ ] Secure temporary download files
- [ ] Avoid logging sensitive URLs
- [ ] Keep browsing and download data local
- [ ] Verify no unnecessary external network requests
- [ ] Ensure no hidden screen recording
- [ ] Ensure no unrelated screen-content collection
- [ ] Implement transparent permission disclosures
- [ ] Implement local data deletion
- [ ] Review AccessibilityService compliance
- [ ] Review copyright restrictions
- [ ] Review platform terms and policies
- [ ] Create privacy policy

## Phase 9 – Performance & APK Optimization (v0.9.0)

- [ ] Audit all dependencies
- [ ] Remove unused dependencies
- [ ] Enable R8 optimization
- [ ] Enable resource shrinking
- [ ] Inspect release APK contents
- [ ] Analyze native library sizes
- [ ] Remove unused resources
- [ ] Optimize vector assets
- [ ] Optimize application startup
- [ ] Measure cold startup time
- [ ] Measure warm startup time
- [ ] Profile idle CPU consumption
- [ ] Profile overlay CPU consumption
- [ ] Profile RAM consumption
- [ ] Investigate memory leaks
- [ ] Measure battery consumption
- [ ] Optimize background event processing
- [ ] Verify no unnecessary polling
- [ ] Measure per-ABI APK sizes
- [ ] Measure universal APK size
- [ ] Generate Android App Bundle
- [ ] Measure estimated Play Store delivery size
- [ ] Target ≤ 10 MB per ABI where feasible
- [ ] Document optimization results

## Phase 10 – Testing & Quality Assurance (v0.10.0)

- [ ] Test playback state transitions
- [ ] Test detection filtering
- [ ] Test overlay lifecycle
- [ ] Test permission denial
- [ ] Test permission revocation
- [ ] Test URL validation
- [ ] Test HTTP errors
- [ ] Test MIME detection
- [ ] Test filename handling
- [ ] Test download progress
- [ ] Test pause functionality
- [ ] Test resume functionality
- [ ] Test retry functionality
- [ ] Test interrupted downloads
- [ ] Test insufficient storage
- [ ] Test duplicate downloads
- [ ] Test service shutdown
- [ ] Test service recovery
- [ ] Test network switching
- [ ] Test Android lifecycle interruptions
- [ ] Test multiple concurrent downloads
- [ ] Test supported applications
- [ ] Test multiple Android manufacturers
- [ ] Perform regression testing
- [ ] Fix critical defects
- [ ] Fix high-priority defects
- [ ] Complete QA report

## Phase 11 – Production Release (v1.0.0)

- [ ] Finalize application branding
- [ ] Create launcher icon
- [ ] Configure release signing
- [ ] Secure signing credentials
- [ ] Generate signed release APK
- [ ] Generate signed Android App Bundle
- [ ] Verify release installation
- [ ] Verify update and upgrade behavior
- [ ] Finalize privacy policy
- [ ] Prepare Google Play description
- [ ] Prepare screenshots
- [ ] Prepare promotional assets
- [ ] Complete Data safety declarations
- [ ] Complete AccessibilityService disclosures where applicable
- [ ] Review Google Play permissions policy
- [ ] Complete content classification
- [ ] Perform final release verification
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
