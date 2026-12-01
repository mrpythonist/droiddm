package com.mrpythonist.droiddm.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask
import com.mrpythonist.droiddm.ui.format.formatBytes
import com.mrpythonist.droiddm.ui.format.formatEta
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing

/**
 * The one download row (Phase 6).
 *
 * Home and the panel each had a private copy; both now use this. One
 * row, one behaviour: the file name, a live status line (progress,
 * size, speed, ETA while downloading), a progress bar with a spoken
 * description for screen readers, and the controls that fit the
 * task's state. Tapping the row opens the details screen when the
 * caller supplies [onOpenDetails]; the panel passes null, so its rows
 * stay non-navigating.
 */
@Composable
fun DownloadRow(
    task: DownloadTask,
    engine: DownloadEngine,
    onOpenDetails: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onOpenDetails != null) {
                    Modifier.clickable { onOpenDetails(task.id) }
                } else {
                    Modifier
                },
            )
            .padding(vertical = DroidDMSpacing.s),
    ) {
        Text(
            text = task.fileName,
            style = MaterialTheme.typography.bodyLarge,
        )
        val progress = task.progress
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
                    "$stateText · ${progress?.let { (it * 100).toInt() } ?: 0}% · " +
                        formatBytes(task.bytesDownloaded) + " of " +
                        formatBytes(task.totalBytes) +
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
        if (progress != null && task.state == DownloadState.DOWNLOADING) {
            Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
            val progressDescription = stringResource(
                R.string.download_progress_description,
                task.fileName,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DroidDMSpacing.row),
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
