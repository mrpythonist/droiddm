package com.mrpythonist.droiddm.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.ui.components.DownloadRow
import com.mrpythonist.droiddm.ui.components.EmptyState
import com.mrpythonist.droiddm.ui.theme.DroidDMSpacing

/**
 * The Downloads screen (Phase 6).
 *
 * Four tabs over one live task list: active, paused, completed,
 * failed. Each tab is its own list with its own empty state, so a
 * tab with nothing in it says what would be there instead of showing
 * a blank screen. Rows are keyed by task id, so a progress update
 * for one download does not rebuild the others. Tapping a row opens
 * its details screen.
 */
@Composable
fun DownloadsScreen(
    onOpenDetails: (String) -> Unit,
) {
    val context = LocalContext.current
    val downloadEngine =
        (context.applicationContext as DroidDMApplication).downloadEngine
    val tasks by downloadEngine.tasks.collectAsState()
    var selectedTab by remember { mutableStateOf(DownloadsTab.ACTIVE) }

    // Filtered lists are derived: they recompute only when the task
    // list changes, not on every recomposition.
    val counts by remember(tasks) {
        derivedStateOf { DownloadListFilter.counts(tasks) }
    }
    val visibleTasks by remember(tasks, selectedTab) {
        derivedStateOf { DownloadListFilter.filter(tasks, selectedTab) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
            for (tab in DownloadsTab.entries) {
                val count = counts[tab] ?: 0
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = {
                        Text(
                            stringResource(tabLabel(tab)) +
                                if (count > 0) " ($count)" else "",
                        )
                    },
                )
            }
        }
        if (visibleTasks.isEmpty()) {
            EmptyState(
                title = stringResource(tabEmptyTitle(selectedTab)),
                body = stringResource(tabEmptyBody(selectedTab)),
                modifier = Modifier.padding(top = DroidDMSpacing.xl),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(DroidDMSpacing.screen),
                verticalArrangement = Arrangement.spacedBy(DroidDMSpacing.s),
            ) {
                items(visibleTasks, key = { it.id }) { task ->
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

private fun tabLabel(tab: DownloadsTab): Int = when (tab) {
    DownloadsTab.ACTIVE -> R.string.downloads_tab_active
    DownloadsTab.PAUSED -> R.string.downloads_tab_paused
    DownloadsTab.COMPLETED -> R.string.downloads_tab_completed
    DownloadsTab.FAILED -> R.string.downloads_tab_failed
}

private fun tabEmptyTitle(tab: DownloadsTab): Int = when (tab) {
    DownloadsTab.ACTIVE -> R.string.downloads_empty_active_title
    DownloadsTab.PAUSED -> R.string.downloads_empty_paused_title
    DownloadsTab.COMPLETED -> R.string.downloads_empty_completed_title
    DownloadsTab.FAILED -> R.string.downloads_empty_failed_title
}

private fun tabEmptyBody(tab: DownloadsTab): Int = when (tab) {
    DownloadsTab.ACTIVE -> R.string.downloads_empty_active_body
    DownloadsTab.PAUSED -> R.string.downloads_empty_paused_body
    DownloadsTab.COMPLETED -> R.string.downloads_empty_completed_body
    DownloadsTab.FAILED -> R.string.downloads_empty_failed_body
}
