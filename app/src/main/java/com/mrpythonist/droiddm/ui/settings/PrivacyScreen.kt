package com.mrpythonist.droiddm.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing

/**
 * The in-app privacy policy (Phase 8).
 *
 * The short version of PRIVACY.md, in the same words the repository
 * policy uses: what stays on the phone, what leaves it, what
 * detection watches, and how to delete everything. Nothing here
 * promises anything the code does not do; the full policy states
 * the same facts with the audit behind them.
 */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(DroidDMSpacing.m),
        verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.s),
    ) {
        Text(
            text = stringResource(R.string.privacy_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.privacy_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrivacySection(
            title = stringResource(R.string.privacy_data_title),
            body = stringResource(R.string.privacy_data_body),
        )
        PrivacySection(
            title = stringResource(R.string.privacy_network_title),
            body = stringResource(R.string.privacy_network_body),
        )
        PrivacySection(
            title = stringResource(R.string.privacy_detection_title),
            body = stringResource(R.string.privacy_detection_body),
        )
        PrivacySection(
            title = stringResource(R.string.privacy_rights_title),
            body = stringResource(R.string.privacy_rights_body),
        )
        PrivacySection(
            title = stringResource(R.string.privacy_delete_title),
            body = stringResource(R.string.privacy_delete_body),
        )
        Spacer(modifier = Modifier.height(DroidDMSpacing.s))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.perm_back))
        }
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
