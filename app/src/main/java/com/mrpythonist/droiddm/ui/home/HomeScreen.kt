package com.mrpythonist.droiddm.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mrpythonist.droiddm.BuildConfig
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import kotlinx.coroutines.launch

/**
 * Home is a status dashboard, not a download list yet. Every status shown
 * is read live from the system; nothing here is a placeholder value.
 * The download list arrives with the download engine (Phase 4) and the
 * full dashboard in Phase 6.
 */
@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    var permissionState by remember {
        mutableStateOf(PermissionManager.collectState(context))
    }
    val appPreferences =
        (context.applicationContext as DroidDMApplication).appPreferences
    val overlayEnabled by appPreferences.overlayEnabled.collectAsState(initial = false)
    val detection by DetectionHub.snapshot.collectAsState()
    val downloadEngine =
        (context.applicationContext as DroidDMApplication).downloadEngine
    val downloadTasks by downloadEngine.tasks.collectAsState()
    var downloadUrl by remember { mutableStateOf("") }
    var downloadError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionState = PermissionManager.collectState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.home_status_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                StatusRow(
                    label = stringResource(R.string.home_floating_button),
                    value = if (permissionState.canShowFloatingButton) {
                        stringResource(R.string.status_ready)
                    } else {
                        stringResource(R.string.status_not_set_up)
                    },
                )
                StatusRow(
                    label = stringResource(R.string.home_playback_detection),
                    value = when {
                        !permissionState.canDetectPlayback ->
                            stringResource(R.string.status_not_set_up)
                        detection.error != null ->
                            stringResource(R.string.home_detection_error)
                        detection.status == PlaybackStatus.PLAYING ->
                            stringResource(R.string.status_playing)
                        detection.status == PlaybackStatus.PAUSED ->
                            stringResource(R.string.status_paused)
                        else -> stringResource(R.string.status_ready)
                    },
                )
                StatusRow(
                    label = stringResource(R.string.home_downloads),
                    value = when {
                        downloadTasks.any { it.state == DownloadState.DOWNLOADING } ->
                            stringResource(R.string.download_state_downloading)
                        downloadTasks.any { it.state == DownloadState.QUEUED } ->
                            stringResource(R.string.download_state_queued)
                        downloadTasks.any { it.state == DownloadState.COMPLETED } ->
                            stringResource(R.string.download_state_completed)
                        else -> stringResource(R.string.status_ready)
                    },
                )
                // Live now-playing line (Phase 3). Honest about downloads:
                // detection never exposes a media URL, so the note says
                // what is (not) downloadable instead of offering a button.
                if (detection.status == PlaybackStatus.PLAYING && detection.info != null) {
                    val info = detection.info!!
                    val appName = DetectionPolicy.displayNameFor(info.packageName)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (info.title != null) {
                            stringResource(
                                R.string.home_now_playing,
                                if (info.artist != null) {
                                    "${info.title} — ${info.artist} ($appName)"
                                } else {
                                    "${info.title} ($appName)"
                                },
                            )
                        } else {
                            stringResource(R.string.home_playing_no_title, appName)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = DetectionPolicy.downloadAvailability(detection.policy).second,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_overlay_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            when {
                                !permissionState.overlayGranted ->
                                    R.string.home_overlay_needs_permission
                                overlayEnabled -> R.string.home_overlay_on
                                else -> R.string.home_overlay_off
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = overlayEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !permissionState.overlayGranted) {
                            // No permission, no button: open the Settings
                            // page. Granting there does not auto-start the
                            // button; the user turns it on here, on purpose.
                            context.startActivity(
                                PermissionManager.overlaySettingsIntent(context),
                            )
                        } else {
                            OverlayController.setEnabled(context, scope, enabled)
                        }
                    },
                )
            }
        }

        // Minimal download entry point (Phase 4). Paste a direct
        // http(s) link; the engine validates it, queues it, and streams
        // it to the app's downloads folder. The full download screens
        // arrive in Phase 6; this card is the working entry point.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.download_card_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.download_card_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it; downloadError = null },
                    label = { Text(stringResource(R.string.download_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (downloadError != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = downloadError!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            when (val result = downloadEngine.enqueue(downloadUrl)) {
                                is DownloadEngine.EnqueueOutcome.Enqueued -> {
                                    downloadUrl = ""
                                    downloadError = null
                                }
                                is DownloadEngine.EnqueueOutcome.Invalid ->
                                    downloadError = result.reason
                                is DownloadEngine.EnqueueOutcome.Duplicate ->
                                    downloadError = context.getString(
                                        R.string.download_duplicate,
                                        result.existing.fileName,
                                    )
                                is DownloadEngine.EnqueueOutcome.AlreadyDownloaded ->
                                    downloadError = context.getString(
                                        R.string.download_already_downloaded,
                                        result.record.fileName,
                                    )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.download_start))
                }
                if (downloadTasks.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.home_no_downloads),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                for (task in downloadTasks) {
                    Spacer(modifier = Modifier.height(12.dp))
                    DownloadRow(task = task, engine = downloadEngine)
                }
            }
        }

        Button(
            onClick = onOpenPermissions,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.home_setup_permissions))
        }
        OutlinedButton(
            onClick = onReplayOnboarding,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.home_how_it_works))
        }

        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.home_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DownloadRow(task: DownloadTask, engine: DownloadEngine) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = task.fileName,
            style = MaterialTheme.typography.bodyLarge,
        )
        val stateText = when (task.state) {
            DownloadState.QUEUED -> stringResource(R.string.download_state_queued)
            DownloadState.DOWNLOADING -> stringResource(R.string.download_state_downloading)
            DownloadState.PAUSED -> stringResource(R.string.download_state_paused)
            DownloadState.COMPLETED -> stringResource(R.string.download_state_completed)
            DownloadState.FAILED -> task.error?.message
                ?: stringResource(R.string.download_state_failed)
            DownloadState.CANCELLED -> stringResource(R.string.download_state_cancelled)
            DownloadState.HANDED_OFF -> stringResource(R.string.download_state_handed_off)
        }
        Text(
            text = when {
                task.state == DownloadState.DOWNLOADING && task.totalBytes != null ->
                    "$stateText · ${task.progress?.let { (it * 100).toInt() } ?: 0}% · " +
                        formatBytes(task.bytesDownloaded) + " of " +
                        formatBytes(task.totalBytes!!) +
                        (task.speedBytesPerSec?.let { " · ${formatBytes(it)}/s" } ?: "") +
                        (task.etaMs?.let { " · ${formatEta(it)} left" } ?: "")
                task.state == DownloadState.DOWNLOADING ->
                    "$stateText · ${formatBytes(task.bytesDownloaded)}" +
                        (task.speedBytesPerSec?.let { " · ${formatBytes(it)}/s" } ?: "")
                task.state == DownloadState.COMPLETED ->
                    "$stateText · ${formatBytes(task.bytesDownloaded)}"
                else -> stateText
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (task.progress != null && task.state == DownloadState.DOWNLOADING) {
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { task.progress!! },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (task.state == DownloadState.DOWNLOADING) {
                TextButton(onClick = { engine.pause(task.id) }) {
                    Text(stringResource(R.string.download_pause))
                }
                TextButton(onClick = { engine.cancel(task.id) }) {
                    Text(stringResource(R.string.download_cancel))
                }
            }
            if (task.state == DownloadState.PAUSED) {
                TextButton(onClick = { engine.resume(task.id) }) {
                    Text(stringResource(R.string.download_resume))
                }
                TextButton(onClick = { engine.cancel(task.id) }) {
                    Text(stringResource(R.string.download_cancel))
                }
            }
            if (task.state == DownloadState.FAILED) {
                TextButton(onClick = { engine.retry(task.id) }) {
                    Text(stringResource(R.string.download_retry))
                }
                TextButton(onClick = { engine.remove(task.id) }) {
                    Text(stringResource(R.string.download_dismiss))
                }
            }
            if (task.state == DownloadState.COMPLETED || task.state == DownloadState.CANCELLED) {
                TextButton(onClick = { engine.remove(task.id) }) {
                    Text(stringResource(R.string.download_dismiss))
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun formatEta(etaMs: Long): String {
    val seconds = etaMs / 1000
    return when {
        seconds < 60 -> "$seconds s"
        seconds < 3600 -> "${seconds / 60} min ${seconds % 60} s"
        else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
