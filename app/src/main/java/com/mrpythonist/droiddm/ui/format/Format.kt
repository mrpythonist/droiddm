package com.mrpythonist.droiddm.ui.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * One place for every human-readable number the UI shows (Phase 6).
 *
 * Home and the panel each had a private copy of `formatBytes`; this
 * replaces both, so a size is formatted the same way on every screen.
 * Pure functions, unit-tested.
 */
fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

fun formatEta(etaMs: Long): String {
    val seconds = etaMs / 1000
    return when {
        seconds < 60 -> "$seconds s"
        seconds < 3600 -> "${seconds / 60} min ${seconds % 60} s"
        else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
    }
}

/** "12:04" style time for a finished download, in the device timezone. */
fun formatFinishedTime(finishedAtMs: Long): String =
    DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(finishedAtMs))

/** "1 Dec, 12:04" style date and time for the details screen. */
fun formatFinishedDateTime(finishedAtMs: Long): String =
    DateTimeFormatter.ofPattern("d MMM, HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(finishedAtMs))
