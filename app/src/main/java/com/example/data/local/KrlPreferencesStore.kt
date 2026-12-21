package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.api.CommuteApiClient
import com.example.data.model.DefaultKrlData
import com.example.data.model.FavoriteRoute
import com.example.data.model.KrlLineInfo
import com.example.data.model.KrlStation
import com.example.data.model.WidgetSnapshot
import com.example.data.model.WidgetThemeMode
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.krlDataStore: DataStore<Preferences> by preferencesDataStore(name = "jadwal_krl_prefs")

class KrlPreferencesStore(private val context: Context) {

    private val moshi = CommuteApiClient.moshi

    private val stationsListAdapter by lazy {
        moshi.adapter<List<KrlStation>>(
            Types.newParameterizedType(List::class.java, KrlStation::class.java)
        )
    }

    private val linesListAdapter by lazy {
        moshi.adapter<List<KrlLineInfo>>(
            Types.newParameterizedType(List::class.java, KrlLineInfo::class.java)
        )
    }

    private val favoritesAdapter by lazy {
        moshi.adapter<List<FavoriteRoute>>(
            Types.newParameterizedType(List::class.java, FavoriteRoute::class.java)
        )
    }

    private val snapshotAdapter by lazy {
        moshi.adapter(WidgetSnapshot::class.java)
    }

    val originIdFlow: Flow<String> = context.krlDataStore.data.map { prefs ->
        prefs[KEY_ORIGIN_ID] ?: DefaultKrlData.DEFAULT_ORIGIN_ID
    }

    val destinationIdFlow: Flow<String> = context.krlDataStore.data.map { prefs ->
        prefs[KEY_DEST_ID] ?: DefaultKrlData.DEFAULT_DEST_ID
    }

    val widgetThemeFlow: Flow<WidgetThemeMode> = context.krlDataStore.data.map { prefs ->
        WidgetThemeMode.fromKey(prefs[KEY_WIDGET_THEME])
    }

    val syncIntervalMinutesFlow: Flow<Int> = context.krlDataStore.data.map { prefs ->
        prefs[KEY_SYNC_INTERVAL] ?: 15
    }

    val favoritesFlow: Flow<List<FavoriteRoute>> = context.krlDataStore.data.map { prefs ->
        val json = prefs[KEY_FAVORITES_JSON] ?: return@map DefaultKrlData.popularFavorites.take(2)
        runCatching { favoritesAdapter.fromJson(json) }.getOrNull() ?: DefaultKrlData.popularFavorites.take(2)
    }

    val widgetSnapshotFlow: Flow<WidgetSnapshot?> = context.krlDataStore.data.map { prefs ->
        val json = prefs[KEY_WIDGET_SNAPSHOT_JSON] ?: return@map null
        runCatching { snapshotAdapter.fromJson(json) }.getOrNull()
    }

    suspend fun getRoutePair(): Pair<String, String> {
        val prefs = context.krlDataStore.data.first()
        val origin = prefs[KEY_ORIGIN_ID] ?: DefaultKrlData.DEFAULT_ORIGIN_ID
        val dest = prefs[KEY_DEST_ID] ?: DefaultKrlData.DEFAULT_DEST_ID
        return origin to dest
    }

    suspend fun setRoutePair(originId: String, destinationId: String) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_ORIGIN_ID] = originId
            prefs[KEY_DEST_ID] = destinationId
        }
    }

    suspend fun setWidgetRoutePair(appWidgetId: Int, originId: String, destinationId: String) {
        context.krlDataStore.edit { prefs ->
            prefs[stringPreferencesKey("widget_${appWidgetId}_origin")] = originId
            prefs[stringPreferencesKey("widget_${appWidgetId}_dest")] = destinationId
            // Also keep app active route synced
            prefs[KEY_ORIGIN_ID] = originId
            prefs[KEY_DEST_ID] = destinationId
        }
    }

    suspend fun getWidgetRoutePair(appWidgetId: Int): Pair<String, String> {
        val prefs = context.krlDataStore.data.first()
        val origin = prefs[stringPreferencesKey("widget_${appWidgetId}_origin")]
            ?: prefs[KEY_ORIGIN_ID]
            ?: DefaultKrlData.DEFAULT_ORIGIN_ID
        val dest = prefs[stringPreferencesKey("widget_${appWidgetId}_dest")]
            ?: prefs[KEY_DEST_ID]
            ?: DefaultKrlData.DEFAULT_DEST_ID
        return origin to dest
    }

    suspend fun getCachedStations(): List<KrlStation> {
        val json = context.krlDataStore.data.first()[KEY_STATIONS_JSON] ?: return emptyList()
        return runCatching { stationsListAdapter.fromJson(json) }.getOrNull() ?: emptyList()
    }

    suspend fun saveStations(stations: List<KrlStation>) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_STATIONS_JSON] = stationsListAdapter.toJson(stations)
        }
    }

    suspend fun getCachedLines(): Map<String, KrlLineInfo> {
        val json = context.krlDataStore.data.first()[KEY_LINES_JSON] ?: return DefaultKrlData.defaultLines
        val list = runCatching { linesListAdapter.fromJson(json) }.getOrNull().orEmpty()
        return if (list.isEmpty()) DefaultKrlData.defaultLines else list.associateBy { it.lineKey }
    }

    suspend fun saveLines(lines: List<KrlLineInfo>) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_LINES_JSON] = linesListAdapter.toJson(lines)
        }
    }

    suspend fun saveFavorites(favorites: List<FavoriteRoute>) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_FAVORITES_JSON] = favoritesAdapter.toJson(favorites)
        }
    }

    suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_WIDGET_SNAPSHOT_JSON] = snapshotAdapter.toJson(snapshot)
        }
    }

    suspend fun getWidgetSnapshot(): WidgetSnapshot? {
        val json = context.krlDataStore.data.first()[KEY_WIDGET_SNAPSHOT_JSON] ?: return null
        return runCatching { snapshotAdapter.fromJson(json) }.getOrNull()
    }

    suspend fun saveWidgetSnapshotForId(appWidgetId: Int, snapshot: WidgetSnapshot) {
        context.krlDataStore.edit { prefs ->
            val encoded = snapshotAdapter.toJson(snapshot)
            prefs[stringPreferencesKey("widget_${appWidgetId}_snapshot")] = encoded
            prefs[KEY_WIDGET_SNAPSHOT_JSON] = encoded
        }
    }

    suspend fun getWidgetSnapshotForId(appWidgetId: Int): WidgetSnapshot? {
        val prefs = context.krlDataStore.data.first()
        val json = prefs[stringPreferencesKey("widget_${appWidgetId}_snapshot")]
            ?: prefs[KEY_WIDGET_SNAPSHOT_JSON]
            ?: return null
        return runCatching { snapshotAdapter.fromJson(json) }.getOrNull()
    }

    suspend fun clearWidgetPrefs(appWidgetId: Int) {
        context.krlDataStore.edit { prefs ->
            prefs.remove(stringPreferencesKey("widget_${appWidgetId}_origin"))
            prefs.remove(stringPreferencesKey("widget_${appWidgetId}_dest"))
            prefs.remove(stringPreferencesKey("widget_${appWidgetId}_snapshot"))
        }
    }

    suspend fun setWidgetTheme(mode: WidgetThemeMode) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_WIDGET_THEME] = mode.storageKey
        }
    }

    suspend fun getWidgetTheme(): WidgetThemeMode {
        val key = context.krlDataStore.data.first()[KEY_WIDGET_THEME]
        return WidgetThemeMode.fromKey(key)
    }

    suspend fun setSyncIntervalMinutes(minutes: Int) {
        context.krlDataStore.edit { prefs ->
            prefs[KEY_SYNC_INTERVAL] = minutes
        }
    }

    companion object {
        private val KEY_ORIGIN_ID = stringPreferencesKey("active_origin_id")
        private val KEY_DEST_ID = stringPreferencesKey("active_dest_id")
        private val KEY_STATIONS_JSON = stringPreferencesKey("cached_kci_stations")
        private val KEY_LINES_JSON = stringPreferencesKey("cached_kci_lines")
        private val KEY_FAVORITES_JSON = stringPreferencesKey("favorite_routes")
        private val KEY_WIDGET_SNAPSHOT_JSON = stringPreferencesKey("widget_snapshot")
        private val KEY_WIDGET_THEME = stringPreferencesKey("widget_theme_mode")
        private val KEY_SYNC_INTERVAL = intPreferencesKey("sync_interval_minutes")
    }
}
