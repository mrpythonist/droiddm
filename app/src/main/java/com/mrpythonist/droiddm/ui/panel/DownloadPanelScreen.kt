package com.mrpythonist.droiddm.ui.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator.CandidateOutcome
import com.mrpythonist.droiddm.core.integration.PanelState
import com.mrpythonist.droiddm.core.integration.PanelStateResolver
import com.mrpythonist.droiddm.core.integration.SupportedMedia
import com.mrpythonist.droiddm.ui.components.DownloadRow
import com.mrpythonist.droiddm.ui.format.formatBytes
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The contextual download action panel (Phase 5, rebuilt in Phase 6).
 *
 * One screen, three jobs: show what is playing and where it comes
 * from, check a link the user types or shares, and start a real
 * download only when the link was validated as a direct file. The
 * download button exists in exactly one state
 * ([PanelState.CandidateReady]); every other state shows the honest
 * reason instead. Phase 6 rebuilds the panel on the shared
 * [DownloadRow] and the shared spacing and typography, so it looks
 * like the rest of the app; the honest-state behaviour is unchanged.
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
            .padding(DroidDMSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.section),
    ) {
        Text(
            text = stringResource(R.string.panel_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        // Now playing, with the source app named. Detection contributes
        // the context; it never contributes a download URL.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                Text(
                    text = stringResource(R.string.panel_now_playing_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(DroidDMSpacing.s))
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
                        Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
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
            Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                Text(
                    text = stringResource(R.string.panel_manual_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
                Text(
                    text = stringResource(R.string.panel_manual_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(DroidDMSpacing.m))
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
                Spacer(modifier = Modifier.height(DroidDMSpacing.s))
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
                        Spacer(modifier = Modifier.height(DroidDMSpacing.m))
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
                        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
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
                        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is CandidateOutcome.Error -> {
                        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    null -> Unit
                }
                if (outcomeMessage != null) {
                    Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                    Text(
                        text = outcomeMessage!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Active downloads, live from the engine. Phase 6 shows them
        // with the shared row, the same row the dashboard and the
        // Downloads screen use, so a download started from the panel,
        // from a share, or from Home is one download in one list.
        if (downloadTasks.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                    Text(
                        text = stringResource(R.string.panel_downloads_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    for (task in downloadTasks) {
                        DownloadRow(task = task, engine = downloadEngine)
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
