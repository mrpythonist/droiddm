# DroidDM Release Checklist — v1.0.0

Version: Phase 11, v1.0.0, 2026-12-01.

This is the release-readiness record. Every Phase 11 checklist item
is in one of three groups, and the group is stated, not implied.

## Group A — done on this machine (checked in DEVELOPMENT_STATUS.md)

| Item | Evidence |
| --- | --- |
| Finalize application branding | App name "DroidDM", tagline "Floating download assistant", amber `#FFB300` on dark `#121212` throughout; strings in `app/src/main/res/values/strings.xml`; README and Play description use the same wording. |
| Create launcher icon | Finished adaptive icon: `ic_launcher_foreground.xml` (amber arrow dropping into a tray, inside the 66dp safe zone) on `#121212` background (`colors.xml`), wired through `mipmap-anydpi-v26/ic_launcher.xml`. Builds; verified in the release APK. |
| Configure release signing | `signingConfigs.release` in `app/build.gradle.kts` reads the keystore from `droiddm.keystore.file` / `droiddm.keystore.password` / `droiddm.key.alias` / `droiddm.key.password` (gradle properties or `DROIDDM_*` environment variables). With no keystore configured the build falls back to the debug key for measurement only. Template lines are commented in `gradle.properties`. |
| Finalize privacy policy | PRIVACY.md updated to v1.0.0. Re-verified against the code: local-only data, permissions table, detection limits, no analytics/ads, delete-all. It states plainly that Phase 8 was a self-audit, not legal advice and not a pen test. |
| Prepare Google Play description | Short and full description drafts in PLAY_LISTING.md, honest about what the app cannot do. |
| Complete Data safety declarations | Draft answers in PLAY_LISTING.md: no data collected, no data shared, every data-type row "not collected", deletion via Settings. Submission to Play Console is Aqib-only. |
| Complete AccessibilityService disclosures | Disclosure text in PLAY_LISTING.md and already on the in-app Permissions screen (Phase 3): optional, off by default, hints only, no content retrieval, no gestures, Play risk stated. |
| Review Google Play permissions policy | Permission-by-permission review in PLAY_LISTING.md, reusing the Phase 8 audit (`core/security/PermissionAudit.kt`), re-verified for v1.0.0: no permission added or removed since. |
| Complete content classification | Draft answers in PLAY_LISTING.md: no violence, sexual content, language, substances, gambling, ads, or purchases; no user interaction; expected rating Everyone. |
| Perform final release verification | `./gradlew assembleRelease bundleRelease testDebugUnitTest` green on this machine (see "Final verification" below). Everything VM-checkable was checked; everything else is listed under Group C. |

## Group B — prepared for Aqib (drafted here, he executes)

- **Release signing keystore.** Exact commands, run on his own machine in a terminal with a JDK installed (any JDK 17+; `keytool` ships with it). Do this once; the keystore is the app's identity on Play and cannot be replaced later.
  ```
  keytool -genkeypair -v -keystore ~/droiddm-release.keystore \
    -alias droiddm -keyalg RSA -keysize 2048 -validity 10000
  ```
  Answer the prompts with his own details. Keep the two passwords
  (keystore and key) somewhere safe, for example a password manager;
  losing them means the app can never be updated on Play under the
  same signing key. Then add the four properties to
  `~/.gradle/gradle.properties` (not the project one, so they never
  reach the repo):
  ```
  droiddm.keystore.file=/home/<user>/droiddm-release.keystore
  droiddm.keystore.password=<keystore password>
  droiddm.key.alias=droiddm
  droiddm.key.password=<key password>
  ```
  Then `./gradlew assembleRelease bundleRelease` signs with it.
  Verify with `apksigner verify --print-certs
  app/build/outputs/apk/release/app-release.apk` and confirm the
  certificate is his, not the debug key.
- **Screenshots and promotional assets.** Shot list and graphic
  specs in PLAY_LISTING.md. Take them on a real phone with the
  release APK installed; do not stage a YouTube/Instagram download.
- **GitHub tag v1.0.0 and release.** The snapshot-push tool cannot
  create tags, and GitHub API writes beyond snapshot pushes are
  403 for this app, so this is a web-UI step. After the v1.0.0 push
  lands on main: github.com/mrpythonist/droiddm → Releases →
  "Draft a new release" → tag `v1.0.0`, target main, title
  `v1.0.0 — Production Release`, body: the v1.0.0 CHANGELOG entry
  (below). Attach the signed release APK from his own machine if he
  wants a downloadable asset on the release; do not attach the
  debug-signed one from this VM.
- **Play Console submission.** Create the app in Play Console,
  paste the drafts from PLAY_LISTING.md (description, Data safety,
  content classification, accessibility disclosure), upload the
  signed AAB, fill in the store listing with the screenshots and
  feature graphic, then Internal testing track first, then
  production. The AAB from this VM is debug-signed and must NOT be
  uploaded; only the AAB he builds with his keystore goes to Play.

## Group C — Aqib-only, not deliverable here (unchecked)

| Item | Why it stays unchecked |
| --- | --- |
| Secure signing credentials | The keystore and its passwords must exist only on his machine. Creating a real signing key on this VM would put his release identity in a shared environment; it was not done. |
| Generate signed release APK | Needs his keystore. This VM produces a debug-signed release APK only; the signing config is ready and waiting for it. |
| Generate signed Android App Bundle | Same as above. The unsigned-equivalent AAB was built and measured (see below); the signed one is his build. |
| Verify release installation | Needs the signed APK on a real phone. |
| Verify update and upgrade behavior | Needs installing v1.0.0 over an earlier installed version on a real phone. |
| Prepare screenshots | No device or emulator on this VM. Shot list prepared in PLAY_LISTING.md. |
| Prepare promotional assets | Same; specs prepared in PLAY_LISTING.md. |
| Publish internal testing build | Play Console upload; his account, his signed AAB. |
| Resolve release-blocking issues | None found on this VM. The full suite is green, the release build succeeds, and no defect was found in this phase. The item is left unchecked deliberately: checking it for having nothing to fix would claim a verification that only a real phone and Play Console can give. |
| Prepare production release | The Play submission itself; his account. |
| Tag v1.0.0 release on GitHub | Web-UI step, instructions in Group B. |
| Publish source code | The source is complete and public in `mrpythonist/droiddm` through v0.10.0 (head 839648b8); the v1.0.0 push is waiting for his go-ahead, and the tag is the remaining step. Completes when the push lands and the tag is created. |
| Publish documentation | All 11 documents are complete in the repo (README, ARCHITECTURE, TECHNICAL_DECISIONS, DEVELOPMENT_ROADMAP, DEVELOPMENT_STATUS, CHANGELOG, PERFORMANCE, COMPATIBILITY, PRIVACY, QA_REPORT, plus PLAY_LISTING.md and this file). Completes with the v1.0.0 push, same as source. |

## Final verification (this machine)

`./gradlew assembleRelease bundleRelease testDebugUnitTest` —
BUILD SUCCESSFUL in 7m 17s, 2026-12-01. **349/349 unit tests
pass, 0 failures** (no new tests: nothing new was testable pure
logic; the signing config and icon are verified by the build
itself). Release APK **1,892,263 bytes (1.80 MiB)** — 4 bytes
smaller than v0.10.0 (the icon redraw), AAB **4,380,187 bytes
(4.18 MiB)**. aapt2-verified: package `com.mrpythonist.droiddm`,
versionCode 11, versionName 1.0.0, label "DroidDM". apksigner
confirms the APK is debug-signed (Android Debug certificate) —
the release-signing fallback worked as designed, and this APK
must NOT be shipped or uploaded anywhere. R8 ran (usage.txt
50,492 entries), resource shrinking ran (resources.txt 565
lines). kotlinc printed "Failed connecting to the daemon in 4
retries" during compiles; the build fell back and succeeded (same
as Phases 1–10).

## Release notes draft (v1.0.0, for the GitHub release)

> DroidDM 1.0.0 — the first production release.
>
> A lightweight Android floating download assistant. A floating
> button appears over other apps while media is playing; it
> downloads direct files (MP4, MP3, M4A, PDF, ZIP, APK, and other
> direct HTTP/HTTPS resources) with pause, resume, retry, queueing,
> progress, and history. Completed files go to public Downloads or
> a folder you pick. No account, no backend, no ads, no analytics.
>
> Honest limits, stated plainly: DroidDM does not download videos
> from YouTube, Facebook, or Instagram — Android does not expose a
> downloadable media URL for those apps — and it never bypasses
> DRM, encryption, authentication, paywalls, or platform download
> restrictions. When nothing downloadable is available, it says so.
>
> v1.0.0: 349 unit tests passing, release APK 1.80 MiB, per-ABI Play
> delivery about 1.57 MB. Full history in CHANGELOG.md.
