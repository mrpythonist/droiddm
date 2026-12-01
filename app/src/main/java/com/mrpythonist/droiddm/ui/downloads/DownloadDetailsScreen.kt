package com.mrpythonist.droiddm.ui.downloads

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.system.DownloadDestinationResolver
import com.mrpythonist.droiddm.core.system.SavedLocation
import com.mrpythonist.droiddm.ui.components.EmptyState
import com.mrpythonist.droiddm.ui.format.formatBytes
import com.mrpythonist.droiddm.ui.format.formatEta
import com.mrpythonist.droiddm.ui.format.formatFinishedDateTime
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing

/**
 * The download details screen (Phase 6).
 *
 * One download, everything the engine knows about it: the file name,
 * the source link, the state, the size and progress, the speed and
 * time left while it runs, the failure reason when it failed, and the
 * SHA-256 and finish time when it completed. The controls match the
 * state — a paused download offers resume, a failed one offers retry.
 * A history record (the task already left the live list) shows the
 * same fields but no controls, because there is nothing left to
 * control. An unknown id shows a "not found" state instead of
 * crashing.
 */
@Composable
fun DownloadDetailsScreen(
    taskId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val downloadEngine =
        (context.applicationContext as DroidDMApplication).downloadEngine
    val tasks by downloadEngine.tasks.collectAsState()
    val history by downloadEngine.history.collectAsState()
    val details by remember(tasks, history, taskId) {
        derivedStateOf { DownloadListFilter.findDetails(tasks, history, taskId) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(DroidDMSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.section),
    ) {
        val found = details
        if (found == null) {
            EmptyState(
                title = stringResource(R.string.details_not_found_title),
                body = stringResource(R.string.details_not_found_body),
            )
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.details_back))
            }
            return
        }

        Text(
            text = found.fileName,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = found.url,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                DetailRow(
                    label = stringResource(R.string.details_status),
                    value = stateText(found.state, found.errorMessage),
                )
                DetailRow(
                    label = stringResource(R.string.details_size),
                    value = when {
                        found.totalBytes != null ->
                            "${formatBytes(found.bytesDownloaded)} of " +
                                formatBytes(found.totalBytes!!)
                        else -> formatBytes(found.bytesDownloaded)
                    },
                )
                val live = found as? DownloadDetails.Live
                if (live != null && live.task.state == DownloadState.DOWNLOADING) {
                    val progress = live.task.progress
                    if (progress != null) {
                        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                        val progressDescription = stringResource(
                            R.string.download_progress_description,
                            found.fileName,
                            (progress * 100).toInt(),
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    progressBarRangeInfo =
                                        androidx.compose.ui.semantics.ProgressBarRangeInfo(
                                            current = progress,
                                            range = 0f..1f,
                                        )
                                    contentDescription = progressDescription
                                },
                        )
                    }
                    live.task.speedBytesPerSec?.let { speed ->
                        DetailRow(
                            label = stringResource(R.string.details_speed),
                            value = "${formatBytes(speed)}/s",
                        )
                    }
                    live.task.etaMs?.let { eta ->
                        DetailRow(
                            label = stringResource(R.string.details_time_left),
                            value = formatEta(eta),
                        )
                    }
                }
                if (found.errorMessage != null) {
                    DetailRow(
                        label = stringResource(R.string.details_error),
                        value = found.errorMessage!!,
                    )
                }
                if (found.sha256 != null) {
                    DetailRow(
                        label = stringResource(R.string.details_sha256),
                        value = found.sha256!!,
                    )
                }
                if (found.state == DownloadState.COMPLETED) {
                    DetailRow(
                        label = stringResource(R.string.details_saved_in),
                        value = stringResource(savedLocationText(found.publicUri)),
                    )
                }
                if (found.finishedAtMs != null) {
                    DetailRow(
                        label = stringResource(R.string.details_finished),
                        value = formatFinishedDateTime(found.finishedAtMs!!),
                    )
                }
            }
        }

        if (found is DownloadDetails.Live) {
            val task = found.task
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DroidDMSpacing.row),
            ) {
                if (task.state == DownloadState.DOWNLOADING) {
                    Button(
                        onClick = { downloadEngine.pause(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_pause)) }
                    OutlinedButton(
                        onClick = { downloadEngine.cancel(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_cancel)) }
                }
                if (task.state == DownloadState.PAUSED) {
                    Button(
                        onClick = { downloadEngine.resume(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_resume)) }
                    OutlinedButton(
                        onClick = { downloadEngine.cancel(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_cancel)) }
                }
                if (task.state == DownloadState.FAILED) {
                    Button(
                        onClick = { downloadEngine.retry(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_retry)) }
                    OutlinedButton(
                        onClick = { downloadEngine.remove(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_dismiss)) }
                }
                if (task.state == DownloadState.COMPLETED ||
                    task.state == DownloadState.CANCELLED
                ) {
                    OutlinedButton(
                        onClick = { downloadEngine.remove(task.id) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.download_dismiss)) }
                }
            }
        }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.details_back))
        }
    }
}

@Composable
private fun stateText(state: DownloadState, errorMessage: String?): String =
    when (state) {
        DownloadState.QUEUED -> stringResource(R.string.download_state_queued)
        DownloadState.DOWNLOADING -> stringResource(R.string.download_state_downloading)
        DownloadState.PAUSED -> stringResource(R.string.download_state_paused)
        DownloadState.COMPLETED -> stringResource(R.string.download_state_completed)
        DownloadState.FAILED -> errorMessage ?: stringResource(R.string.download_state_failed)
        DownloadState.CANCELLED -> stringResource(R.string.download_state_cancelled)
        DownloadState.HANDED_OFF -> stringResource(R.string.download_state_handed_off)
    }

private fun savedLocationText(publicUri: String?): Int =
    when (DownloadDestinationResolver.savedLocationFor(publicUri)) {
        SavedLocation.APP_PRIVATE -> R.string.details_saved_private
        SavedLocation.PUBLIC_DOWNLOADS -> R.string.details_saved_public
        SavedLocation.CUSTOM_FOLDER -> R.string.details_saved_custom
    }

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DroidDMSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f, fill = false),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
}
