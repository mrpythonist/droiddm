# DroidDM Google Play Listing — Drafts

Version: Phase 11, v1.0.0, 2026-12-01.

Everything in this file is a draft prepared for Aqib to paste into
Google Play Console. Nothing here has been submitted. Where Play
asks a question this draft answers, the answer is justified from
the code, with the file named. Do not change an answer to make the
listing sound better; if the code changes, change the answer.

## App name, short description, full description

App name: **DroidDM**

Short description (80 characters, Play limit):

> Floating download button for direct files. No account, no ads.

Full description (draft, under the 4,000-character Play limit):

> DroidDM is a lightweight Android download assistant. It shows a
> small floating download button over other apps while media is
> playing, and it downloads direct files through its own download
> manager.
>
> What it does:
> - Shows a floating download button over other apps, when you turn
>   it on and grant the overlay permission.
> - Detects playback that Android exposes through media sessions,
>   and shows the title and app when that information is available.
> - Downloads direct HTTP and HTTPS files: MP4, MP3, M4A, PDF, ZIP,
>   APK, and other direct resources.
> - Manages downloads with pause, resume, retry, cancel, queueing,
>   progress, speed, and history.
> - Accepts a URL you paste or share to it, when no downloadable
>   link is exposed by the playing app.
>
> What it does not do:
> - DroidDM does not download videos from YouTube, Facebook, or
>   Instagram. Android does not expose a downloadable media URL for
>   those apps, and their streams are protected. DroidDM does not
>   bypass DRM, encryption, authentication, paywalls, or platform
>   download restrictions.
> - When playback is detected but no legitimate downloadable
>   resource is available, the floating button says so instead of
>   offering a fake download.
> - DroidDM has no account, no backend, no ads, and no analytics.
>   Download history stays on the device and can be cleared in
>   Settings, along with every other piece of data the app holds.
>
> Requirements: Android 8.0 or later. Overlay permission for the
> floating button. Notification access if you want playback
> detection. Completed files go where you choose in Settings: the
> public Downloads folder or a folder you pick.

## Data safety declaration (draft answers)

Play's Data safety form asks what the app collects, shares, and how
it handles data. The honest answers for DroidDM, verified from the
code:

- **Does the app collect or share any user data? No.**
  - No account, no backend, no analytics SDK, no advertising SDK.
    Dependency list: `app/build.gradle.kts` (Compose, DataStore,
    OkHttp only). Phase 8 audit verified zero `Log`/`Timber`/
    `System.out` calls and no analytics/advertising library.
  - Everything stored is on-device in private storage: download
    history, partial downloads and metadata, settings. See
    PRIVACY.md.
  - The only network traffic is the download itself, to the server
    at the link the user supplied. No update checks, no telemetry,
    no requests to any other service.
- **Data types:** none collected, none shared. Every data-type row
  in the form is answered "not collected".
- **Data deletion:** the app has "Delete all my data" in Settings
  (Phase 8), which deletes tasks, partial files, history, and all
  settings. Files already saved to public Downloads or a picked
  folder are the user's and are not deleted.
- **Encryption in transit:** downloads use the scheme of the link
  the user supplied. `https://` links are encrypted; a plain
  `http://` link is unencrypted by the user's choice, and the app
  never downgrades `https://` to `http://` (redirect policy,
  Phase 8). Answer the form's encryption question as "yes, data is
  encrypted in transit" only for the traffic the app itself
  initiates over HTTPS; the form has no row for user-supplied HTTP
  links, so do not claim all traffic is encrypted.
- **Independent security review:** none. Phase 8 was a code
  self-audit, not a pen test. Do not claim a review.

## Content classification (draft answers)

Play's content rating questionnaire. Draft answers, from what the
app does:

- **Violence:** none. The app has no content of its own.
- **Sexual content:** none.
- **Language:** none. The app's own strings are plain UI text.
- **Controlled substances, gambling:** none.
- **User-generated content / user interaction:** the app downloads
  files from links the user supplies. It has no chat, no feed, no
  user profiles, and no way for users to interact with each other.
  It does not moderate content because it hosts none.
- **Ads:** none.
- **In-app purchases:** none. The app is free with no purchases.
- Expected rating: **Everyone**. If the questionnaire offers a
  "user can access the internet / download files" question, answer
  it truthfully: the app is a general-purpose downloader for links
  the user supplies, and it does not filter or rate the files at
  the other end of a link.

## AccessibilityService disclosure (draft)

The accessibility service is optional, off by default, and nothing
in the app needs it. This text is the disclosure to use in Play
Console and in the app's own Permissions screen (the screen already
carries a shorter version with the Play-risk warning, Phase 3):

> DroidDM includes an optional accessibility service that is off
> by default. When you turn it on, it notices window-state and
> window-content changes in YouTube, Facebook, Instagram, Chrome,
> and Firefox only, and records at most a hint that something may
> be playing. It cannot read window content
> (`canRetrieveWindowContent="false"`), cannot perform gestures
> (`canPerformGestures="false"`), cannot tap or click anything,
> and cannot read notifications, messages, or any other app's
> content. Only a media session can prove playback; the
> accessibility hint alone never triggers a download offer. The
> service is a fallback hint source for playback detection, not an
> accessibility tool, and DroidDM works without it.
>
> Play policy restricts accessibility services to accessibility
> purposes. This service is narrow, off by default, and disclosed
> here and in the app. If Play rejects it, the service is removed
> from the Play build; the app loses nothing except a fallback
> hint, because media-session detection is the primary path.

Config reference: `app/src/main/res/xml/accessibility_service_config.xml`,
service: `core/detection/DroidDMAccessibilityService.kt`.

## Permissions policy review

Every permission the app declares, justified against the code path
that uses it. Reuses the Phase 8 permission audit
(`core/security/PermissionAudit.kt`); re-verified for v1.0.0, no
permission added or removed since.

| Permission | Why, and the code path |
| --- | --- |
| INTERNET | The downloader (`core/download/OkHttpDownloader.kt`) fetches the file at the link the user supplied. No other network call exists. |
| ACCESS_NETWORK_STATE | The engine distinguishes a broken connection from no connection and checks Wi-Fi for the Wi-Fi-only setting (`core/download/DownloadEngine.kt`). Normal permission, no runtime grant. |
| POST_NOTIFICATIONS | Download progress and completion notifications (`core/system/DownloadNotifier.kt`). Runtime permission on API 33+; each kind can be turned off in Settings. |
| SYSTEM_ALERT_WINDOW | Draws the floating button over other apps (`core/overlay/FloatingOverlayService.kt`). Special permission, granted by the user in Settings, never at runtime. |
| FOREGROUND_SERVICE | Required base permission for both foreground services. |
| FOREGROUND_SERVICE_SPECIAL_USE | The overlay service has no dedicated type, so it runs as `specialUse` with the use case stated (`core/overlay/FloatingOverlayService.kt`). |
| FOREGROUND_SERVICE_DATA_SYNC | The download service keeps an active download running in the background (`core/system/DownloadForegroundService.kt`). Runs only while a task is DOWNLOADING, stops itself when idle. |
| RECEIVE_BOOT_COMPLETED | After a restart, posts a summary that downloads are waiting, paused (`core/system/BootReceiver.kt`). Nothing resumes on its own. |
| WRITE_EXTERNAL_STORAGE (maxSdkVersion 28) | Public Downloads on Android 8–9 only (`core/system/MediaStorePublisher.kt`). Android 10+ uses MediaStore and never asks for it. |
| BIND_NOTIFICATION_LISTENER_SERVICE | System-bound. The listener reads media sessions only; its notification callbacks are deliberately empty (`core/detection/PlaybackDetectionService.kt`). |
| BIND_ACCESSIBILITY_SERVICE | System-bound. Optional, off by default, hints only (see disclosure above). |

No permission in this table is a "sensitive" Play permission beyond
the two special-access ones (overlay, notification access), both of
which are core to what the app is: a floating button that reacts to
playback. Neither is requested at runtime; both are granted by the
user in system Settings, and the app works without them (manual
download manager only).

## Screenshots — shot list (Aqib-only)

No device or emulator exists on this machine, so no screenshots
were produced. Take these on a real phone, in this order, with the
release APK installed:

1. **Home, set up:** floating button on, playback detected, now-playing line visible.
2. **Home, not set up:** the permissions setup state, so the listing is honest about first run.
3. **Download panel:** a validated direct file with type and size, download button visible.
4. **Downloads tab:** an active download with progress, and a finished one.
5. **Download details:** file name, state, size, progress, speed, ETA, SHA-256.
6. **Settings:** download location set to public Downloads, Wi-Fi-only on.
7. **Honest state:** playback detected in an app with no downloadable file, showing the "no downloadable file" message. This is a feature of the app, not a flaw; include it.

Play needs at least 2 screenshots (phone), up to 8. Use the phone's
own screenshot function; do not crop out the status bar in a way
that hides the app. Do not stage a screenshot with a YouTube or
Instagram video and imply it can be downloaded: the shot list above
uses direct files only.

## Promotional assets — instructions (Aqib-only)

- **Feature graphic (1024 x 500):** dark background `#121212`, the
  amber download arrow from the launcher icon on the left, the word
  "DroidDM" and the line "Floating download button for direct
  files." No other text. Make it in any image editor; the icon
  vector is `app/src/main/res/drawable/ic_launcher_foreground.xml`
  (amber `#FFB300` on dark `#121212`).
- **App icon (512 x 512):** export the adaptive icon: dark `#121212`
  background, amber arrow-and-tray glyph centred in the safe zone.
  Android Studio's Image Asset Studio can export it from the
  existing adaptive icon, or export the vector at 512 px.
- **Promo video:** not required for launch. Do not record one
  showing a YouTube/Facebook/Instagram video being downloaded;
  that would misrepresent the app.
