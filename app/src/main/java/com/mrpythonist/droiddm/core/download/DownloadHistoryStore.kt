package com.mrpythonist.droiddm.core.download

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "droiddm_history",
)

/**
 * Download history persistence (Phase 4).
 *
 * History is a JSON string in its own DataStore file (separate from
 * the app preferences, so a corrupt history can never take the
 * settings down with it). Newest first, capped at
 * [DownloadHistoryCodec.MAX_RECORDS]; the codec drops the oldest
 * records when the cap is hit. Nothing here leaves the device.
 */
class DownloadHistoryStore(private val context: Context) {

    /** History records, newest first. */
    val records: Flow<List<DownloadHistoryRecord>> = context.historyDataStore.data
        .map { preferences ->
            val json = preferences[Keys.HISTORY_JSON].orEmpty()
            if (json.isBlank()) emptyList() else DownloadHistoryCodec.decode(json)
        }

    /** Adds one record at the front, keeping the cap. */
    suspend fun add(record: DownloadHistoryRecord) {
        context.historyDataStore.edit { preferences ->
            val current = preferences[Keys.HISTORY_JSON].orEmpty()
                .takeIf { it.isNotBlank() }
                ?.let { DownloadHistoryCodec.decode(it) }
                ?: emptyList()
            val updated = (listOf(record) + current)
                .take(DownloadHistoryCodec.MAX_RECORDS)
            preferences[Keys.HISTORY_JSON] = DownloadHistoryCodec.encode(updated)
        }
    }

    suspend fun clear() {
        context.historyDataStore.edit { preferences ->
            preferences.remove(Keys.HISTORY_JSON)
        }
    }

    private object Keys {
        val HISTORY_JSON = stringPreferencesKey("download_history_json")
    }
}
