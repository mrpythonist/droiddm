package com.mrpythonist.droiddm.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mrpythonist.droiddm.BuildConfig
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import com.mrpythonist.droiddm.ui.components.DownloadRow
import com.mrpythonist.droiddm.ui.components.EmptyState
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing
import kotlinx.coroutines.launch

/**
 * The dashboard (Phase 6 rebuild of the Phase 1 Home screen).
 *
 * One scrollable list, in order: live status (floating button,
 * detection, now playing), a summary of what is downloading and what
 * finished, a new-download entry point, the active downloads, the
 * floating-button switch, and the footer links. Every number is read
 * live from the engine and history; nothing here is a placeholder
 * value. The download list and details live on the Downloads screen;
 * the dashboard previews at most three active downloads and links
 * to the rest.
 *
 * Loading state: the overlay switch reads its preference with a null
 * initial value, so until DataStore answers the card shows a spinner
 * instead of a switch in the wrong position.
 */
@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: (String) -> Unit,
) {
    val context = LocalContext.current
    var permissionState by remember {
        mutableStateOf(PermissionManager.collectState(context))
    }
    val appPreferences =
        (context.applicationContext as DroidDMApplication).appPreferences
    val overlayEnabled by appPreferences.overlayEnabled.collectAsState(initial = null)
    val detection by DetectionHub.snapshot.collectAsState()
    val downloadEngine =
        (context.applicationContext as DroidDMApplication).downloadEngine
    val downloadTasks by downloadEngine.tasks.collectAsState()
    val history by downloadEngine.history.collectAsState()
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

    // Counts are derived, not re-read: the list recomputes them only
    // when the task list or history actually changes.
    val summary by remember(downloadTasks, history) {
        derivedStateOf {
            val active = downloadTasks.count { it.isActive }
            val done = history.count { it.state == DownloadState.COMPLETED } +
                downloadTasks.count { it.state == DownloadState.COMPLETED }
            val failed = history.count { it.state == DownloadState.FAILED } +
                downloadTasks.count { it.state == DownloadState.FAILED }
            Triple(active, done, failed)
        }
    }
    val activeTasks by remember(downloadTasks) {
        derivedStateOf {
            downloadTasks.filter { it.isActive }.take(3)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            DroidDMSpacing.screen,
        ),
        verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.section),
    ) {
        item {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                    Text(
                        text = stringResource(R.string.home_status_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(DroidDMSpacing.m))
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
                        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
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
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DroidDMSpacing.row),
            ) {
                SummaryCard(
                    label = stringResource(R.string.dashboard_active),
                    value = summary.first.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    label = stringResource(R.string.dashboard_done),
                    value = summary.second.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    label = stringResource(R.string.dashboard_failed),
                    value = summary.third.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                    Text(
                        text = stringResource(R.string.download_card_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
                    Text(
                        text = stringResource(R.string.download_card_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(DroidDMSpacing.m))
                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it; downloadError = null },
                        label = { Text(stringResource(R.string.download_url_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (downloadError != null) {
                        Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
                        Text(
                            text = downloadError!!,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(modifier = Modifier.height(DroidDMSpacing.s))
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
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_active_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = onOpenDownloads) {
                            Text(stringResource(R.string.dashboard_view_all))
                        }
                    }
                    if (activeTasks.isEmpty()) {
                        EmptyState(
                            title = stringResource(R.string.home_no_downloads_title),
                            body = stringResource(R.string.home_no_downloads_body),
                        )
                    } else {
                        for (task in activeTasks) {
                            DownloadRow(
                                task = task,
                                engine = downloadEngine,
                                onOpenDetails = onOpenDetails,
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(DroidDMSpacing.card),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_overlay_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(DroidDMSpacing.xs))
                        Text(
                            text = stringResource(
                                when {
                                    !permissionState.overlayGranted ->
                                        R.string.home_overlay_needs_permission
                                    overlayEnabled == true -> R.string.home_overlay_on
                                    else -> R.string.home_overlay_off
                                },
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val enabled = overlayEnabled
                    if (enabled == null) {
                        CircularProgressIndicator()
                    } else {
                        Switch(
                            checked = enabled,
                            onCheckedChange = { turnOn ->
                                if (turnOn && !permissionState.overlayGranted) {
                                    // No permission, no button: open the Settings
                                    // page. Granting there does not auto-start the
                                    // button; the user turns it on here, on purpose.
                                    context.startActivity(
                                        PermissionManager.overlaySettingsIntent(context),
                                    )
                                } else {
                                    OverlayController.setEnabled(context, scope, turnOn)
                                }
                            },
                            modifier = Modifier.semantics {
                                contentDescription = context.getString(
                                    R.string.home_overlay_switch_description,
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = onOpenPermissions,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.home_setup_permissions))
            }
        }
        item {
            OutlinedButton(
                onClick = onReplayOnboarding,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.home_how_it_works))
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.dashboard_open_settings))
            }
        }

        item {
            Text(
                text = stringResource(R.string.home_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DroidDMSpacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DroidDMSpacing.xs),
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
