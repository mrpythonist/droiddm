# Changelog

## v0.1.0 — 2026-11-29 (Phase 1: Project Foundation)

First buildable app shell. No overlay, detection, or downloads yet.

### Added

- Native Kotlin Android project with Gradle Kotlin DSL, version catalog,
  and Gradle wrapper (Gradle 9.6.0, AGP 9.5.0, Kotlin 2.4.21, JDK 17).
- compileSdk 36, targetSdk 36, minSdk 26 (Android 8.0).
- Jetpack Compose with Material 3 (Compose BOM 2026.11.01) and a dark-first
  theme.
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

### Known limitations

- The Gradle build itself could not run in this environment: the Gradle
  daemon needs loopback TCP, which the sandbox blocks (`other_tcp: Deny`).
  The Gradle release APK and the R8-shrunk baseline size are therefore
  still pending. They need the "Direct network protocols / other_tcp"
  permission enabled in Muse settings, then a plain `./gradlew
  assembleRelease` on a machine with TCP allowed.
- `gradle-wrapper.jar` is not in the repo (binary, cannot be pushed through
  the GitHub snapshot route). Run `gradle wrapper` once after cloning, or
  let Android Studio generate it.
- Overlay, playback detection, and downloads arrive in Phases 2, 3, and 4.
  On-device tests are Aqib-only; nothing here was tested on a phone.

## v0.0.1 — 2026-11-29 (Phase 0: Research & Feasibility)

Research and feasibility documents only: README, ARCHITECTURE,
TECHNICAL_DECISIONS, DEVELOPMENT_ROADMAP. No code.
