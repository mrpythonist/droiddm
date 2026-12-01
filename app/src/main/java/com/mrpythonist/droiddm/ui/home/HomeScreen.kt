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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.mrpythonist.droiddm.core.overlay.OverlayController
import com.mrpythonist.droiddm.core.permissions.PermissionManager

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
                    value = if (permissionState.canDetectPlayback) {
                        stringResource(R.string.status_ready)
                    } else {
                        stringResource(
                            R.string.status_coming_in_phase,
                            3,
                        )
                    },
                )
                StatusRow(
                    label = stringResource(R.string.home_downloads),
                    value = stringResource(R.string.status_coming_in_phase, 4),
                )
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

        Text(
            text = stringResource(R.string.home_no_downloads),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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
