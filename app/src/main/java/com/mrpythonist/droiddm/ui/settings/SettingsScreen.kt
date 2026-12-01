package com.mrpythonist.droiddm.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mrpythonist.droiddm.BuildConfig
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.MediaAvailability
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.core.overlay.OverlayPositioner
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import com.mrpythonist.droiddm.core.security.LocalDataWiper
import com.mrpythonist.droiddm.core.settings.DownloadLocation
import com.mrpythonist.droiddm.core.settings.SettingsValidation
import com.mrpythonist.droiddm.core.system.BatteryOptimization
import com.mrpythonist.droiddm.core.system.SafPublisher
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Settings screen (Phase 6).
 *
 * Every section edits a real preference and says what it does:
 *
 * - Floating assistant: the overlay switch and the button position.
 * - Detection: notification access and accessibility status (both
 *   open the system Settings page), and one toggle per supported app.
 *   Turning an app off stops its sessions and its accessibility
 *   hints; the application applies the choice to the detection hub.
 * - Downloads: simultaneous downloads (1-4, applied to the queue
 *   live), Wi-Fi only (the engine's network gate), and the download
 *   location. Phase 7 makes the location real: the public Downloads
 *   folder (MediaStore on Android 10+, the legacy folder on
 *   Android 8-9 with the storage permission) and a folder the user
 *   picks with the Storage Access Framework. A choice that cannot
 *   be honoured falls back to the app-private folder, and the
 *   screen says why.
 * - Notifications: three choices, applied since Phase 7 through the
 *   download channels. While a download runs in the background,
 *   Android requires a notification; turning progress off shows a
 *   minimal one instead of live progress.
 * - Battery: whether the system lets DroidDM ignore battery
 *   optimizations, a link to the system battery settings, and a
 *   note for manufacturers known to stop background apps.
 * - Privacy: clear history and clear finished downloads, both real.
 *   Nothing leaves the device; there is no account and no analytics.
 *
 * Loading state: each preference is read with a null initial value,
 * so a section shows a spinner until DataStore answers instead of a
 * switch in the wrong position.
 */
@Composable
fun SettingsScreen(
    onOpenPermissions: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DroidDMApplication
    val appPreferences = app.appPreferences
    val downloadEngine = app.downloadEngine
    var permissionState by remember {
        mutableStateOf(PermissionManager.collectState(context))
    }
    var batteryIgnoring by remember {
        mutableStateOf(BatteryOptimization.isIgnoringOptimizations(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionState = PermissionManager.collectState(context)
                batteryIgnoring = BatteryOptimization.isIgnoringOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val scope = rememberCoroutineScope()
    var showClearHistory by remember { mutableStateOf(false) }
    var showDeleteAll by remember { mutableStateOf(false) }
    var clearMessage by remember { mutableStateOf<String?>(null) }

    val overlayEnabled by appPreferences.overlayEnabled.collectAsState(initial = null)
    val maxConcurrent by appPreferences.maxConcurrentDownloads.collectAsState(initial = null)
    val wifiOnly by appPreferences.wifiOnlyDownloads.collectAsState(initial = null)
    val location by appPreferences.downloadLocation.collectAsState(initial = null)
    val customFolderUri by appPreferences.customFolderUri.collectAsState(initial = null)
    var customFolderName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(customFolderUri) {
        customFolderName = customFolderUri?.let { uri ->
            withContext(Dispatchers.IO) {
                SafPublisher.folderDisplayName(context, Uri.parse(uri))
            }
        }
    }
    // The folder picker: the user's pick is the permission, kept
    // across launches with a persisted URI grant.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                } catch (_: Exception) {
                    // The folder still works until the app restarts;
                    // the engine falls back to the app-private folder
                    // when the permission is gone.
                }
                appPreferences.setCustomFolderUri(uri.toString())
                appPreferences.setDownloadLocation(DownloadLocation.CUSTOM_FOLDER)
            }
        }
    }
    val enabledApps by appPreferences.detectionEnabledApps.collectAsState(initial = null)
    val notifyComplete by appPreferences.notifyDownloadComplete.collectAsState(initial = null)
    val notifyFailed by appPreferences.notifyDownloadFailed.collectAsState(initial = null)
    val notifyProgress by appPreferences.notifyDownloadProgress.collectAsState(initial = null)

    if (showDeleteAll) {
        AlertDialog(
            onDismissRequest = { showDeleteAll = false },
            title = { Text(stringResource(R.string.settings_delete_all_title)) },
            text = { Text(stringResource(R.string.settings_delete_all_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAll = false
                        scope.launch {
                            LocalDataWiper(downloadEngine, appPreferences).wipeAll()
                            clearMessage = context.getString(R.string.settings_delete_all_done)
                        }
                    },
                ) { Text(stringResource(R.string.settings_delete_all_data)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAll = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
        )
    }

    if (showClearHistory) {
        AlertDialog(
            onDismissRequest = { showClearHistory = false },
            title = { Text(stringResource(R.string.settings_clear_history_title)) },
            text = { Text(stringResource(R.string.settings_clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        downloadEngine.clearHistory()
                        downloadEngine.clearFinishedTasks()
                        showClearHistory = false
                        clearMessage = context.getString(R.string.settings_history_cleared)
                    },
                ) { Text(stringResource(R.string.settings_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistory = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(DroidDMSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.section),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        // Floating assistant
        SectionCard(title = stringResource(R.string.settings_assistant_title)) {
            val enabled = overlayEnabled
            if (enabled == null) {
                CircularProgressIndicator()
            } else {
                SettingSwitch(
                    title = stringResource(R.string.settings_overlay_switch),
                    body = stringResource(R.string.settings_overlay_body),
                    checked = enabled,
                    onCheckedChange = { turnOn ->
                        if (turnOn && !permissionState.overlayGranted) {
                            context.startActivity(
                                PermissionManager.overlaySettingsIntent(context),
                            )
                        } else {
                            OverlayController.setEnabled(context, scope, turnOn)
                        }
                    },
                    description = stringResource(R.string.home_overlay_switch_description),
                )
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        appPreferences.setOverlayPosition(
                            OverlayPositioner.DEFAULT_X_FRACTION,
                            OverlayPositioner.DEFAULT_Y_FRACTION,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_reset_position))
            }
            Text(
                text = stringResource(R.string.settings_reset_position_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Detection
        SectionCard(title = stringResource(R.string.settings_detection_title)) {
            SettingAction(
                title = stringResource(R.string.perm_listener_title),
                body = stringResource(
                    if (permissionState.notificationListenerEnabled) {
                        R.string.settings_detection_on
                    } else {
                        R.string.settings_detection_off
                    },
                ),
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = {
                    context.startActivity(
                        PermissionManager.notificationListenerSettingsIntent(),
                    )
                },
            )
            SettingAction(
                title = stringResource(R.string.perm_accessibility_title),
                body = stringResource(
                    if (permissionState.accessibilityEnabled) {
                        R.string.settings_accessibility_on
                    } else {
                        R.string.settings_accessibility_off
                    },
                ),
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = {
                    context.startActivity(
                        PermissionManager.accessibilitySettingsIntent(),
                    )
                },
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            Text(
                text = stringResource(R.string.settings_apps_title),
                style = MaterialTheme.typography.titleMedium,
            )
            val apps = enabledApps
            if (apps == null) {
                CircularProgressIndicator()
            } else {
                for (policy in DetectionPolicy.SUPPORTED) {
                    SettingSwitch(
                        title = policy.displayName,
                        body = appAvailabilityText(policy),
                        checked = policy.packageName in apps,
                        onCheckedChange = { turnOn ->
                            scope.launch {
                                appPreferences.setDetectionAppEnabled(
                                    policy.packageName,
                                    turnOn,
                                )
                            }
                        },
                        description = stringResource(
                            R.string.settings_app_switch_description,
                            policy.displayName,
                        ),
                    )
                }
            }
        }

        // Downloads
        SectionCard(title = stringResource(R.string.settings_downloads_title)) {
            Text(
                text = stringResource(R.string.settings_concurrent_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_concurrent_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            val limit = maxConcurrent
            if (limit == null) {
                CircularProgressIndicator()
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DroidDMSpacing.row),
                ) {
                    for (choice in SettingsValidation.MIN_CONCURRENT..
                        SettingsValidation.MAX_CONCURRENT
                    ) {
                        val selected = choice == limit
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    appPreferences.setMaxConcurrentDownloads(choice)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    contentDescription = context.getString(
                                        R.string.settings_concurrent_description,
                                        choice,
                                    )
                                },
                        ) {
                            Text(
                                text = if (selected) "● $choice" else "$choice",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.m))
            val wifi = wifiOnly
            if (wifi == null) {
                CircularProgressIndicator()
            } else {
                SettingSwitch(
                    title = stringResource(R.string.settings_wifi_only),
                    body = stringResource(R.string.settings_wifi_only_body),
                    checked = wifi,
                    onCheckedChange = { turnOn ->
                        scope.launch { appPreferences.setWifiOnlyDownloads(turnOn) }
                    },
                    description = stringResource(R.string.settings_wifi_only_description),
                )
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.m))
            Text(
                text = stringResource(R.string.settings_location_title),
                style = MaterialTheme.typography.titleMedium,
            )
            val currentLocation = location
            if (currentLocation == null) {
                CircularProgressIndicator()
            } else {
                LocationOption(
                    title = stringResource(R.string.settings_location_private),
                    body = stringResource(R.string.settings_location_private_body),
                    selected = currentLocation == DownloadLocation.APP_PRIVATE,
                    enabled = true,
                    onSelect = {
                        scope.launch {
                            appPreferences.setDownloadLocation(DownloadLocation.APP_PRIVATE)
                        }
                    },
                )
                LocationOption(
                    title = stringResource(R.string.settings_location_public),
                    body = stringResource(R.string.settings_location_public_body),
                    selected = currentLocation == DownloadLocation.PUBLIC_DOWNLOADS,
                    enabled = true,
                    onSelect = {
                        scope.launch {
                            appPreferences.setDownloadLocation(DownloadLocation.PUBLIC_DOWNLOADS)
                        }
                    },
                )
                if (currentLocation == DownloadLocation.PUBLIC_DOWNLOADS &&
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    !permissionState.storageGranted
                ) {
                    Text(
                        text = stringResource(R.string.settings_location_storage_note),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onOpenPermissions) {
                        Text(stringResource(R.string.home_setup_permissions))
                    }
                }
                LocationOption(
                    title = stringResource(R.string.settings_location_custom),
                    body = stringResource(R.string.settings_location_custom_body),
                    selected = currentLocation == DownloadLocation.CUSTOM_FOLDER,
                    enabled = true,
                    onSelect = { folderPicker.launch(null) },
                )
                if (currentLocation == DownloadLocation.CUSTOM_FOLDER) {
                    Text(
                        text = if (customFolderUri == null) {
                            stringResource(R.string.settings_location_folder_none)
                        } else {
                            stringResource(
                                R.string.settings_location_folder_chosen,
                                customFolderName ?: customFolderUri!!,
                            )
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                    OutlinedButton(
                        onClick = { folderPicker.launch(null) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.settings_location_choose_folder))
                    }
                }
            }
        }

        // Notifications
        SectionCard(title = stringResource(R.string.settings_notifications_title)) {
            Text(
                text = stringResource(R.string.settings_notifications_note),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            val complete = notifyComplete
            if (complete == null) {
                CircularProgressIndicator()
            } else {
                SettingSwitch(
                    title = stringResource(R.string.settings_notify_complete),
                    body = stringResource(R.string.settings_notify_complete_body),
                    checked = complete,
                    onCheckedChange = { turnOn ->
                        scope.launch { appPreferences.setNotifyDownloadComplete(turnOn) }
                    },
                    description = stringResource(R.string.settings_notify_complete_description),
                )
            }
            val failed = notifyFailed
            if (failed == null) {
                CircularProgressIndicator()
            } else {
                SettingSwitch(
                    title = stringResource(R.string.settings_notify_failed),
                    body = stringResource(R.string.settings_notify_failed_body),
                    checked = failed,
                    onCheckedChange = { turnOn ->
                        scope.launch { appPreferences.setNotifyDownloadFailed(turnOn) }
                    },
                    description = stringResource(R.string.settings_notify_failed_description),
                )
            }
            val progress = notifyProgress
            if (progress == null) {
                CircularProgressIndicator()
            } else {
                SettingSwitch(
                    title = stringResource(R.string.settings_notify_progress),
                    body = stringResource(R.string.settings_notify_progress_body),
                    checked = progress,
                    onCheckedChange = { turnOn ->
                        scope.launch { appPreferences.setNotifyDownloadProgress(turnOn) }
                    },
                    description = stringResource(R.string.settings_notify_progress_description),
                )
            }
        }

        // Battery
        SectionCard(title = stringResource(R.string.settings_battery_title)) {
            Text(
                text = stringResource(
                    if (batteryIgnoring) {
                        R.string.settings_battery_on
                    } else {
                        R.string.settings_battery_off
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            Text(
                text = stringResource(R.string.settings_battery_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BatteryOptimization.currentManufacturerGuidance()?.let { guidance ->
                Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                Text(
                    text = guidance,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = {
                    context.startActivity(BatteryOptimization.batterySettingsIntent())
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_battery_open))
            }
        }

        // Privacy
        SectionCard(title = stringResource(R.string.settings_privacy_title)) {
            Text(
                text = stringResource(R.string.settings_privacy_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = onOpenPrivacy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_privacy_policy))
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            Button(
                onClick = { showClearHistory = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_clear_history))
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = { showDeleteAll = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_delete_all_data))
            }
            if (clearMessage != null) {
                Spacer(modifier = Modifier.height(DroidDMSpacing.s))
                Text(
                    text = clearMessage!!,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // About
        SectionCard(title = stringResource(R.string.settings_about_title)) {
            Text(
                text = stringResource(R.string.home_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = onOpenPermissions,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.home_setup_permissions))
            }
            Spacer(modifier = Modifier.height(DroidDMSpacing.s))
            OutlinedButton(
                onClick = onReplayOnboarding,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.home_how_it_works))
            }
        }
    }
}

@Composable
private fun appAvailabilityText(
    policy: com.mrpythonist.droiddm.core.detection.AppDetectionPolicy,
): String = when (policy.mediaAvailability) {
    MediaAvailability.NOT_EXPOSED ->
        "${policy.displayName} does not expose a downloadable file."
    MediaAvailability.DIRECT_FILES_ONLY ->
        "Only direct file links can be downloaded."
    MediaAvailability.UNKNOWN ->
        "Detection for this app is untested."
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(DroidDMSpacing.card)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(DroidDMSpacing.m))
            content()
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = description },
        )
    }
}

@Composable
private fun SettingAction(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun LocationOption(
    title: String,
    body: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
                enabled = enabled,
            )
            .padding(vertical = DroidDMSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
        Column(modifier = Modifier.padding(start = DroidDMSpacing.s)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
