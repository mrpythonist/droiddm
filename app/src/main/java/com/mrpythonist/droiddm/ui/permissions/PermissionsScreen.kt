package com.mrpythonist.droiddm.ui.permissions

import android.Manifest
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import com.mrpythonist.droiddm.core.security.PermissionAudit

/**
 * Permission management. Each row shows the live system state and offers
 * the one correct way to change it: a runtime prompt for notifications,
 * a Settings page for overlay and notification access.
 *
 * State is re-read on every resume, because the user grants these in
 * Settings and returns to this screen.
 */
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var permissionState by remember {
        mutableStateOf(PermissionManager.collectState(context))
    }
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
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionState = PermissionManager.collectState(context)
    }
    val storageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionState = PermissionManager.collectState(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.permissions_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.permissions_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionRow(
            title = stringResource(R.string.perm_overlay_title),
            body = stringResource(R.string.perm_overlay_body),
            granted = permissionState.overlayGranted,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { context.startActivity(PermissionManager.overlaySettingsIntent(context)) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_listener_title),
            body = stringResource(R.string.perm_listener_body),
            granted = permissionState.notificationListenerEnabled,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { context.startActivity(PermissionManager.notificationListenerSettingsIntent()) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_notifications_title),
            body = stringResource(R.string.perm_notifications_body),
            granted = permissionState.notificationsGranted,
            actionLabel = stringResource(R.string.perm_allow),
            onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
        )
        PermissionRow(
            title = stringResource(R.string.perm_accessibility_title),
            body = stringResource(R.string.perm_accessibility_body),
            granted = permissionState.accessibilityEnabled,
            actionLabel = stringResource(R.string.perm_open_settings),
            onAction = { context.startActivity(PermissionManager.accessibilitySettingsIntent()) },
        )
        // Storage exists only on Android 8-9: the public Downloads
        // folder needs it there, and Android 10+ does not have the
        // permission at all (MediaStore is used instead).
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            PermissionRow(
                title = stringResource(R.string.perm_storage_title),
                body = stringResource(R.string.perm_storage_body),
                granted = permissionState.storageGranted,
                actionLabel = stringResource(R.string.perm_allow),
                onAction = {
                    storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                },
            )
        }

        // Other permissions (Phase 8 audit): granted at install, no
        // action needed, but the user still sees each one with its
        // justification. The list comes from PermissionAudit, the
        // single source of truth for the audit.
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.perm_other_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.perm_other_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (entry in PermissionAudit.backgroundEntries(Build.VERSION.SDK_INT)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = entry.permission.substringAfterLast('.'),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = entry.why,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.perm_back))
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    body: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = stringResource(
                        if (granted) R.string.perm_granted else R.string.perm_not_granted,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!granted) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
