# DroidDM Privacy Policy

Version: v0.8.0, 2026-12-01. This policy describes what the DroidDM
app (version 0.8.0) actually does, as verified in its source code.
It is a statement of fact about the app, not legal advice, and it is
not a penetration test: Phase 8 of development was a self-audit of
the code, not an independent security review.

## No account, no backend, no analytics, no ads

DroidDM has no user account, no backend server, no analytics SDK,
and no advertising SDK. There is nothing to sign into and nothing
that reports usage anywhere. The app's dependency list contains no
analytics or advertising library.

## What stays on your phone

Everything the app stores is on the device, in its private storage:

- Download history: the links you downloaded, file names, sizes,
  states, and checksums.
- Partial downloads and their metadata, so an interrupted download
  can resume.
- Settings: onboarding, the floating-button position, detection
  choices, download location, notification choices.

Nothing in that list is uploaded, shared, or sold. App backup is
off (`android:allowBackup="false"`), so it is never copied to a
cloud backup either.

## What leaves your phone

Only the downloads you ask for. The app contacts the server at the
link you typed, pasted, or shared, and nothing else. It makes no
update checks, no telemetry calls, and no requests to any other
service.

A link you supply may be plain `http://`. In that case the download
itself is unencrypted, and anyone on the network path can see it.
Prefer `https://` links when the server offers them. The app never
downgrades a secure download: a redirect from `https://` to
`http://` is refused, and redirects are followed at most five hops,
each re-validated as a downloadable link.

Download links often carry signed tokens in the query string. The
app never writes a full link to a log — it writes no logs at all —
and any server error message shown to you has its links redacted
to scheme, host, and path before it is displayed or stored.

## Permissions

Every permission the app declares, and why (see
`core/security/PermissionAudit.kt` for the same list in code):

| Permission | Why |
| --- | --- |
| Internet | Downloads the files you ask for. The app makes no other network requests. |
| Access network state | Tells a broken connection from no connection, and whether the network is Wi-Fi (for the Wi-Fi-only setting). |
| Post notifications | Shows download progress and completion. Each kind can be turned off in Settings. |
| Display over other apps | Draws the floating download button over other apps. |
| Foreground service, special use | Lets the overlay button keep running while you are in another app. |
| Foreground service, data sync | Keeps a download you started running in the background. |
| Receive boot completed | After a restart, tells you downloads are waiting, paused. Nothing resumes on its own. |
| Write external storage (Android 8–9 only) | Lets finished files go to the public Downloads folder on Android 8 and 9. Android 10 and later use MediaStore and never ask for it. |
| Bind notification listener service | The system binds it only when you enable notification access. It reads media sessions, never message content. |
| Bind accessibility service | Optional and off by default. Window changes in the five supported apps only; no screen content, no gestures, no taps. |

The app requests nothing else. The audit found no unnecessary
permission; none was removed in Phase 8 because none was unused.

## What detection watches

With notification access enabled, DroidDM reads active media
sessions: which supported app is playing, and the title when that
app publishes it. Notification content itself is never read — the
listener's notification callbacks are deliberately empty.

The optional accessibility service, off by default, notices
window-state and window-content changes in YouTube, Facebook,
Instagram, Chrome, and Firefox only, and records at most a hint
that something may be playing. It cannot retrieve window content,
performs no gestures and no clicks, and reads no text, passwords,
or messages. A hint never changes playback state and never starts
a download; only a media session can prove playback.

The app does no screen recording and collects no screen content
beyond the two cases above. No `MediaProjection`, screen-capture,
or window-content-retrieval API is used anywhere in the code.

## What the app downloads

Only direct links you supply: a link you type, paste, or share
into the app. The app does not extract media from other apps, does
not download from YouTube, Facebook, or Instagram watch pages, and
never bypasses DRM, logins, encryption, authentication, or
paywalls. A download button appears only when a link has been
checked as a real, direct file; every other state shows the honest
reason instead.

Downloaded files are checked with SHA-256 while they stream, and
file names are sanitised so a hostile server header cannot write
outside the downloads folder. Partial files live in the app's
private folder, are deleted when a download is cancelled, and are
kept after a failure only so the download can resume — still inside
the app's private folder.

## Your responsibility

Only download files you have the right to download. DroidDM is a
tool for fetching direct links you supply; it does not judge
whether a link is yours to use, and it cannot protect you from
downloading something unlawful or infringing. Respect copyright,
platform terms, and the terms of the service hosting the file.

## Deleting your data

Settings has "Delete all my data". It deletes every download task
and partial file, the whole download history, and all settings,
including onboarding — the app then behaves as if just installed.
Files already saved to the public Downloads folder or to a folder
you picked are yours and are not deleted.

## Contact

DroidDM is developed by Muhammad Aqib (mrpythonist). Questions
about this policy can be raised on the project repository,
https://github.com/mrpythonist/droiddm.
