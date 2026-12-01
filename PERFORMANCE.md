# DroidDM Performance

Version: Phase 9, v0.9.0, 2026-12-01.

Every number below was measured on this machine from the release
build (`./gradlew assembleRelease bundleRelease testDebugUnitTest`,
Gradle 9.6.0, 2026-12-01, BUILD SUCCESSFUL in 37m 8s). Numbers a
phone can only produce are listed as **unmeasured**, never invented.
The APK is debug-signed with the debug key (real release signing is
Aqib-only, Phase 11); signing does not change the sizes below by
more than a few hundred bytes.

## Size: the headline numbers

| Artifact | Size | How measured |
|---|---|---|
| Universal release APK | **1,892,267 bytes (1.80 MiB)** | `assembleRelease` output, aapt2-verified, versionCode 9, versionName 0.9.0 |
| Android App Bundle (AAB) | **4,380,176 bytes (4.18 MiB)** | `bundleRelease` output |
| Estimated Play delivery, universal APK | **1,590,077 bytes (1.52 MiB)** | bundletool 1.18.1 `get-size total` on the universal APK set |
| Estimated Play delivery, arm64-v8a | **1,571,333 bytes (1.50 MiB)** | bundletool `get-size total` with an arm64-v8a device spec |
| Estimated Play delivery, armeabi-v7a | **1,570,438 bytes (1.50 MiB)** | bundletool `get-size total` with an armeabi-v7a device spec |
| Estimated Play delivery, x86_64 | **1,571,242 bytes (1.50 MiB)** | bundletool `get-size total` with an x86_64 device spec |
| Estimated Play delivery, x86 | **1,571,374 bytes (1.50 MiB)** | bundletool `get-size total` with an x86 device spec |

The 10 MB per-ABI target is met with room to spare: every per-ABI
delivery is about 1.57 MB, roughly one sixth of the target. The
universal APK (1.80 MiB) is larger than any per-ABI delivery because
it carries all four ABIs' native libraries; a Play install only ever
receives one ABI.

The split APKs bundletool extracts are stored with the dex
uncompressed (master split 3,068,542 bytes on disk), which is
bundletool's install-speed choice, not a size problem: the download
sizes above are the compressed transfer sizes.

## What is inside the universal APK

Uncompressed contents, 102 files, 3,352,720 bytes total:

| Entry | Uncompressed bytes | Note |
|---|---|---|
| `classes.dex` (single dex) | 2,925,404 | 20,137 method references, well under the 64K dex limit; no multidex |
| `resources.arsc` | 194,828 | Compiled resources after shrinking |
| `okhttp3/internal/publicsuffix/publicsuffixes.gz` | 41,394 | OkHttp's public-suffix list; the largest single asset |
| `kotlin/kotlin.kotlin_builtins` | 31,531 | Kotlin stdlib metadata |
| `AndroidManifest.xml` | 11,596 | Compiled manifest |
| `assets/dexopt/baseline.prof` | 7,673 | AGP-generated ART startup profile (see Startup) |
| Native libraries, all 4 ABIs | ~62,000 total | Two libraries, see below |
| Everything else (META-INF licences, kotlin builtins, drawables) | ~40,000 | No single entry over 11 KB |

## Native libraries

The app has no native code of its own. The only `.so` files come
from libraries, and they are tiny:

| Library | arm64-v8a | armeabi-v7a | x86 | x86_64 |
|---|---|---|---|---|
| `libandroidx.graphics.path.so` (Compose graphics) | 10,096 | 7,252 | 9,284 | 10,760 |
| `libdatastore_shared_counter.so` (DataStore) | 7,112 | 4,416 | 5,148 | 6,224 |
| **Per-ABI total** | **17,208** | **11,668** | **14,432** | **16,984** |

Native code is under 18 KB per ABI, about 1% of the APK. There is
nothing to strip here: no ABI can be dropped (Play serves the right
one per device), and neither library has a smaller build.

## R8 and resource shrinking: verified running, not just enabled

Both have been on since Phase 1. Phase 9 verified they actually run
on this build, from the build log and the mapping outputs:

- `minifyReleaseWithR8` and `optimizeReleaseResources` both ran in
  the v0.9.0 build.
- `mapping/release/usage.txt`: **50,492 removed entries** (classes,
  methods, and fields R8 proved unreachable and deleted).
- `mapping/release/resources.txt`: 565 lines of kept/removed
  resource decisions.
- `mapping.txt` (36 MB) and `seeds.txt` are present; the mapping is
  kept locally for crash-symbolication and is never shipped.

## Dependencies: the audit

Every declared dependency was checked against the imports in
`app/src/main` (and `app/src/test`). Result, Phase 9:

| Dependency | Verdict |
|---|---|
| Compose BOM 2025.12.01 (UI 1.10.0, Material 3 1.4.0), core-ktx 1.17.0, lifecycle-runtime-compose 2.9.4, activity-compose 1.10.1, navigation-compose 2.9.4, datastore-preferences 1.1.4 | Kept: all imported and used |
| OkHttp 4.12.0 | Kept: the custom downloader. 5.5.1 needs compileSdk 37 (see below) |
| foundation (pager) | Kept: onboarding uses HorizontalPager |
| ui-graphics | Explicit declaration **removed**: it arrives transitively through `androidx.compose.ui` (ui 1.10.0 declares it) and only `Color` is imported. The build passing proves the removal is safe |
| ui-tooling-preview | **Moved to `debugImplementation`**: zero `@Preview` annotations exist anywhere in the app, so the artifact had no business in the release build. Confirmed gone: `usage.txt` has zero `androidx.compose.ui.tooling` entries (the remaining `tooling` matches are `androidx.compose.runtime.tooling`, part of the Compose runtime itself) |
| lifecycle-viewmodel-compose | Explicit declaration **removed**: no ViewModel exists anywhere in the app (zero imports). It still arrives transitively through navigation-compose, and R8 removes its unused classes (14 entries in `usage.txt`) |

Honest accounting: these three removals changed the release APK by
**545 bytes** (1,892,812 → 1,892,267). R8 had already been stripping
the unused classes, so the source-level cleanup is about the
dependency graph being truthful, not about size. No dependency was
removed that changes what the app can do.

## Platform 37 re-check

Re-checked 2026-12-01 in this phase: `sdkmanager --list` still
offers only `platforms;android-36` (no `platforms;android-37`
package exists). So the pins stay: compileSdk/targetSdk 36, Compose
BOM 2025.12.01, OkHttp 4.12.0. The BOM and OkHttp upgrades wait for
Google to publish platform 37.

## Startup

Audit result, from reading the code (no device to time it on):

- `DroidDMApplication.onCreate()` does no blocking work on the main
  thread: it registers the network callback and launches coroutine
  collectors (settings, notification prefs, download location,
  notification controller). Everything that reads disk (DataStore)
  runs on `Dispatchers.IO`.
- The `DownloadEngine`, `DownloadNotifier`, and preferences are all
  `lazy`: nothing is constructed until first use.
- `MainActivity.onCreate()` calls `setContent` immediately and shows
  a spinner until the DataStore onboarding flag answers, so first
  frame does not wait on disk.
- AGP generates an ART startup profile
  (`assets/dexopt/baseline.prof`, 7,673 bytes) from the R8 mapping
  and ships it in the APK; its effect on cold start is unmeasured
  (needs a device).
- No baseline-profile benchmark run was done: that needs a device
  and Macrobenchmark, which this VM cannot run.

**Cold startup time: unmeasured** (needs a real phone).
**Warm startup time: unmeasured** (needs a real phone).

## Background work and polling

Audit result, from grepping the whole main source set for
`Timer`, `scheduleAtFixedRate`, `postDelayed`, `Handler`, and
`while (true)` / `delay(`:

- No timers, no scheduled executors, no `Handler.postDelayed`,
  no polling loops anywhere.
- The three `while (true)` loops are all bounded event loops, not
  polls: the download queue pump returns the moment the queue is
  empty, the retry loop exits on the first terminal outcome, and
  the downloader loop exits on Done/Restart. All three block on
  I/O or channel work between iterations.
- `delay()` appears exactly once: the retry backoff between
  attempts (1s/2s/4s, capped).
- Everything else is event-driven: MediaSession callbacks,
  accessibility-event filtering, DataStore `Flow` collectors, a
  `ConnectivityManager.NetworkCallback`, and notification updates
  throttled to at most one per second / 64 KiB of progress.
- No wake locks are held except while a download is actively
  running in the dataSync foreground service (Phase 7).

## CPU, RAM, battery, leaks

**Unmeasured.** Idle CPU, overlay CPU, RAM consumption, battery
consumption, and memory-leak investigation all need a real phone
with profiling tools. This VM has no Android device or emulator,
so no numbers are claimed here. These are the seven unchecked
Phase 9 items; they are Aqib-only, on a phone, with the v0.9.0
build installed.

## Vector assets

Both vectors were inspected:

- `ic_download_24.xml` (460 bytes): one path, the Material
  "file download" arrow. Already minimal.
- `ic_launcher_foreground.xml` (734 bytes): two paths, a download
  arrow in the brand amber. Already minimal; final branding lands
  in Phase 11.

No bytes were saved: there was nothing redundant to remove. The
launcher icon is a placeholder until Phase 11.

## Size history

| Version | Universal APK | Per-ABI delivery | Tests |
|---|---|---|---|
| v0.1.0 | 1,297,681 | — | 7/7 |
| v0.2.0 | 1,348,177 | — | 19/19 |
| v0.3.0 | 1,353,485 | — | 67/67 |
| v0.4.0 | 1,726,860 | — | 144/144 |
| v0.5.0 | 1,734,088 | — | 185/185 |
| v0.6.0 | 1,853,536 | — | 210/210 |
| v0.7.0 | 1,883,192 | — | 250/250 |
| v0.8.0 | 1,892,812 | — | 274/274 |
| v0.9.0 | **1,892,267** | **~1,571,000 each ABI** | **274/274** |

The APK grew 595 KB from v0.1.0 to v0.9.0 while gaining the overlay,
detection, download engine, UI, system integration, and security
layers. The largest single jump was v0.3.0 → v0.4.0 (+373 KB:
OkHttp, okio, and the download engine). The Phase 9 dependency
cleanup saved 545 bytes. The 10 MB target was never at risk.
