package com.mrpythonist.droiddm.ui.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator.CandidateOutcome
import com.mrpythonist.droiddm.core.integration.PanelState
import com.mrpythonist.droiddm.core.integration.PanelStateResolver
import com.mrpythonist.droiddm.core.integration.SupportedMedia
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The contextual download action panel (Phase 5).
 *
 * One screen, three jobs: show what is playing and where it comes
 * from, check a link the user types or shares, and start a real
 * download only when the link was validated as a direct file. The
 * download button exists in exactly one state
 * ([PanelState.CandidateReady]); every other state shows the honest
 * reason instead. The full download screens arrive in Phase 6; this
 * panel is the working entry point, not a mock.
 */
@Composable
fun DownloadPanelScreen(
    incomingUrl: StateFlow<String?>,
    onOpenApp: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val detection by DetectionHub.snapshot.collectAsState()
    val downloadEngine =
        (context.applicationContext as DroidDMApplication).downloadEngine
    val downloadTasks by downloadEngine.tasks.collectAsState()
    val validator = remember { DownloadCandidateValidator() }
    val scope = rememberCoroutineScope()

    var urlText by remember { mutableStateOf("") }
    var candidate by remember { mutableStateOf<CandidateOutcome?>(null) }
    var checking by remember { mutableStateOf(false) }
    var outcomeMessage by remember { mutableStateOf<String?>(null) }

    // A link handed in from the overlay or a share is checked at once.
    val sharedUrl by incomingUrl.collectAsState()
    LaunchedEffect(sharedUrl) {
        val url = sharedUrl
        if (!url.isNullOrBlank()) {
            urlText = url
            candidate = null
            outcomeMessage = null
            checking = true
            candidate = validator.validate(url)
            checking = false
        }
    }

    val panelState = PanelStateResolver.resolve(detection, candidate)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.panel_title),
            style = MaterialTheme.typography.titleLarge,
        )

        // Now playing, with the source app named. Detection contributes
        // the context; it never contributes a download URL.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.panel_now_playing_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                when (val state = panelState) {
                    is PanelState.PlayingUnavailable -> {
                        Text(
                            text = if (state.artist != null) {
                                "${state.title} — ${state.artist} (${state.sourceApp})"
                            } else {
                                "${state.title} (${state.sourceApp})"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is PanelState.PlayingNoMetadata -> {
                        Text(
                            text = stringResource(
                                R.string.panel_playing_no_title,
                                state.sourceApp,
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    is PanelState.DetectionError -> {
                        Text(
                            text = state.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is PanelState.CandidateReady,
                    is PanelState.CandidateRejected,
                    is PanelState.CandidateError -> {
                        // The candidate section below carries the message;
                        // still name the source app when one is playing.
                        val app = PanelStateResolver.sourceAppOf(detection)
                        if (app != null) {
                            Text(
                                text = stringResource(R.string.panel_playing_in, app),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.panel_nothing_playing),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    is PanelState.Idle -> {
                        Text(
                            text = if (state.pausedInApp != null) {
                                stringResource(R.string.panel_paused_in, state.pausedInApp)
                            } else {
                                stringResource(R.string.panel_nothing_playing)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Manual link input + validation. The Download button is rendered
        // only for a validated direct file; every other outcome shows
        // the reason in its place.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.panel_manual_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.panel_manual_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        candidate = null
                        outcomeMessage = null
                    },
                    label = { Text(stringResource(R.string.download_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            checking = true
                            candidate = validator.validate(urlText)
                            checking = false
                        }
                    },
                    enabled = !checking && urlText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (checking) R.string.panel_checking else R.string.panel_check_link,
                        ),
                    )
                }
                when (val result = candidate) {
                    is CandidateOutcome.Ready -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = result.fileName,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(
                                R.string.panel_file_type,
                                mediaLabel(result.media),
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        result.contentLength?.let { bytes ->
                            Text(
                                text = stringResource(
                                    R.string.panel_file_size,
                                    formatBytes(bytes),
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    when (val enqueue = downloadEngine.enqueue(result.url)) {
                                        is DownloadEngine.EnqueueOutcome.Enqueued ->
                                            outcomeMessage = context.getString(
                                                R.string.panel_download_started,
                                                result.fileName,
                                            )
                                        is DownloadEngine.EnqueueOutcome.Invalid ->
                                            outcomeMessage = enqueue.reason
                                        is DownloadEngine.EnqueueOutcome.Duplicate ->
                                            outcomeMessage = context.getString(
                                                R.string.download_duplicate,
                                                enqueue.existing.fileName,
                                            )
                                        is DownloadEngine.EnqueueOutcome.AlreadyDownloaded ->
                                            outcomeMessage = context.getString(
                                                R.string.download_already_downloaded,
                                                enqueue.record.fileName,
                                            )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.panel_download))
                        }
                    }
                    is CandidateOutcome.NotDownloadable -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is CandidateOutcome.Error -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    null -> Unit
                }
                if (outcomeMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = outcomeMessage!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Active downloads, live from the engine. The full download
        // screens arrive in Phase 6; this list only proves the panel's
        // downloads land in the same task list Home shows.
        if (downloadTasks.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.panel_downloads_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    for (task in downloadTasks) {
                        Spacer(modifier = Modifier.height(12.dp))
                        PanelDownloadRow(task = task, engine = downloadEngine)
                    }
                }
            }
        }

        OutlinedButton(onClick = onOpenApp, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.panel_open_app))
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.panel_close))
        }
    }
}

private fun mediaLabel(media: SupportedMedia): String = when (media) {
    SupportedMedia.VIDEO -> "Video"
    SupportedMedia.AUDIO -> "Audio"
    SupportedMedia.DOCUMENT -> "Document"
    SupportedMedia.ARCHIVE -> "Archive"
    SupportedMedia.APP -> "App"
    SupportedMedia.IMAGE -> "Image"
    SupportedMedia.OTHER -> "File"
}

@Composable
private fun PanelDownloadRow(task: DownloadTask, engine: DownloadEngine) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = task.fileName, style = MaterialTheme.typography.bodyLarge)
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
                        formatBytes(task.totalBytes)
                task.state == DownloadState.DOWNLOADING ->
                    "$stateText · ${formatBytes(task.bytesDownloaded)}"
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
