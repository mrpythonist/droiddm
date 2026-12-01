# DroidDM Compatibility

Version: Phase 7, v0.7.0, 2026-12-01

What DroidDM does on each Android version, and what is verified
versus what still needs a real device. Nothing in this file is
claimed from a phone run unless it says so: this VM has no Android
device or emulator, so the per-version and per-manufacturer rows
are code paths plus documentation, verified by unit tests and by
reading the merged manifest — not by running on those versions.

## Android version matrix

| Android | API | Foreground service | Notifications | Public Downloads | Notes |
| --- | --- | --- | --- | --- | --- |
| 8.0–8.1 | 26–27 | Type not required; `dataSync` ignored | Always allowed | Legacy public folder, needs WRITE_EXTERNAL_STORAGE | Minimum supported version |
| 9 | 28 | Type not required; `dataSync` ignored | Always allowed | Legacy public folder, needs WRITE_EXTERNAL_STORAGE | |
| 10 | 29 | Type required; `dataSync` declared | Always allowed | MediaStore.Downloads, no permission needed | |
| 11 | 30 | Type required; `dataSync` declared | Always allowed | MediaStore.Downloads | |
| 12 | 31 | Type required; background FGS start restricted | Always allowed | MediaStore.Downloads | Starting the download service from the background throws; the app catches it and downloads in its own process |
| 12L | 32 | As API 31 | Always allowed | MediaStore.Downloads | |
| 13 | 33 | As API 31 | POST_NOTIFICATIONS is a runtime permission | MediaStore.Downloads | Without the grant, download notifications are skipped silently; the foreground-service notification is exempt |
| 14 | 34 | As API 31; `specialUse` overlay service needs its subtype property (declared) | Runtime permission | MediaStore.Downloads | |
| 15 | 35 | As API 31; `dataSync` services capped at 6 hours per 24-hour window | Runtime permission | MediaStore.Downloads | Long downloads resume through the queue instead of holding the service open |
| 16 | 36 | As API 31 | Runtime permission | MediaStore.Downloads | Target SDK; latest platform package Google has published |

## Foreground service requirements (verified statically)

- The download service declares `foregroundServiceType="dataSync"`
  and the `FOREGROUND_SERVICE_DATA_SYNC` permission is declared.
  Verified in the merged manifest (aapt2) after the Phase 7 build.
- The overlay service declares `foregroundServiceType="specialUse"`
  with the `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` property (Android 14
  requirement). Verified in the merged manifest since Phase 2.
- Both services call `startForeground()` at once in
  `onStartCommand`, before doing any other work.
- The download service runs only while a download is downloading.
  A queued task alone does not hold it up. It is `START_STICKY`:
  after a system kill it comes back, re-reads the task list, and
  stops itself again when there is nothing to download.
- Live behaviour on API 29, 31, 33, and 34+ (service survival,
  background-start restriction, the 6-hour `dataSync` cap) is
  unverified: it needs a phone running those versions.

## Notification permission

- Android 13+ (API 33): POST_NOTIFICATIONS is a runtime permission,
  requested from the Permissions screen. Without it, download
  notifications are skipped silently — the system would drop them
  anyway, and posting must never crash. The foreground-service
  notification is exempt from the permission.
- Android 8–12: notifications are always allowed.

## Storage

- Android 10+ (API 29): completed files go to the public Downloads
  folder through MediaStore, inserted as pending and un-pended on
  completion, so a file never appears half-written. No storage
  permission is needed.
- Android 8–9 (API 26–28): the MediaStore.Downloads collection does
  not exist. Files are copied to the legacy public Downloads
  directory, which needs WRITE_EXTERNAL_STORAGE (declared with
  `maxSdkVersion="28"`, requested from the Permissions screen).
  Without the grant, files stay in the app-private folder and the
  Settings screen says why.
- A folder the user picks with the Storage Access Framework needs no
  storage permission on any version: the pick itself, kept as a
  persisted URI permission, is the permission. If the grant is
  revoked, files stay app-private and Settings says why.

## Battery and manufacturers

Android and several manufacturers stop background work to save
battery. DroidDM does not request the battery-optimization
exemption itself — that request is restricted by Play policy, and
this app has no background work that justifies it. Settings shows
the current state, links to the system battery settings, and notes
the manufacturers below.

| Manufacturer | Behaviour (guidance, not verified) | What the user can do |
| --- | --- | --- |
| Samsung | Can pause background apps | Settings > Battery: allow DroidDM to run in the background |
| Xiaomi / Redmi / Poco | MIUI can stop background apps | Settings > Apps: allow autostart, remove battery restrictions |
| Huawei / Honor | Can close background apps aggressively | Settings > Apps: manage manually, allow background running |
| Oppo / Realme / OnePlus | Can freeze background apps | Settings > Battery: allow background running |
| Vivo | Can stop background apps | Settings > Battery: allow high background power use |
| Asus | Can stop background apps | Settings > Battery: set DroidDM to not be optimised |
| Google / Motorola / others | No manufacturer-specific note | Standard battery settings apply |

None of these rows is verified on a real device: the matrix is
guidance written from the manufacturers' documented behaviour, and
each vendor changes these screens between releases. The
manufacturer battery test stays unchecked until a phone from one
of these vendors is available.

## Per-app detection matrix

Playback detection per app is recorded in the README (supported
applications) and in `DetectionPolicy.kt`. The per-app device tests
(YouTube, Facebook, Instagram, Chrome, Firefox playback detection
and overlay) are Aqib-only and stay unchecked until run on a phone.

## What was verified on this VM (Phase 7)

- Unit tests for the version gates, the notification channel plan,
  the notification controller, the destination resolver, the
  battery guidance, the interrupted-download finder, and the
  history codec (including the new public-Uri field).
- The merged manifest in the release APK: both foreground services
  with their types, the two receivers, the three foreground-service
  permissions, `RECEIVE_BOOT_COMPLETED`, and
  `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"`.
- R8 kept the new system classes (mapping checked); the new
  strings and the SAF/media store code survived resource shrinking.

## What is NOT verified (needs a phone)

- A download surviving while the app is backgrounded or swiped away.
- The progress, completion, and failure notifications appearing.
- Pause/Cancel from a notification.
- The "downloads paused after restart" notification after a reboot.
- Files appearing in the public Downloads folder, or in a picked
  folder, on any Android version.
- The storage-permission flow on Android 8–9.
- Battery behaviour on any manufacturer's firmware.
- Overlay, detection, and download behaviour on Android 8, 10, 12,
  13, 14, 15, and 16.
