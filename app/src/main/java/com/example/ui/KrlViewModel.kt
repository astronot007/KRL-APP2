package com.example.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DefaultKrlData
import com.example.data.model.FavoriteRoute
import com.example.data.model.KrlLineInfo
import com.example.data.model.KrlStation
import com.example.data.model.RouteJourneyData
import com.example.data.model.WidgetThemeMode
import com.example.data.repository.KrlRepository
import com.example.widget.KrlWidget
import com.example.widget.KrlWidgetReceiver
import com.example.widget.KrlWidgetRefreshWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface JourneyUiState {
    data object Loading : JourneyUiState
    data class Success(val data: RouteJourneyData) : JourneyUiState
    data class Error(val message: String) : JourneyUiState
}

enum class PickerTarget { ORIGIN, DESTINATION }

data class KrlAppUiState(
    val stations: List<KrlStation> = emptyList(),
    val linesMap: Map<String, KrlLineInfo> = DefaultKrlData.defaultLines,
    val isLoadingStations: Boolean = false,
    val originId: String = DefaultKrlData.DEFAULT_ORIGIN_ID,
    val destinationId: String = DefaultKrlData.DEFAULT_DEST_ID,
    val journeyState: JourneyUiState = JourneyUiState.Loading,
    val isRefreshing: Boolean = false,
    val favorites: List<FavoriteRoute> = emptyList(),
    val widgetThemeMode: WidgetThemeMode = WidgetThemeMode.DARK,
    val syncIntervalMinutes: Int = 15,
    val activePicker: PickerTarget? = null,
    val selectedTab: Int = 0,
    val statusMessage: String? = null
) {
    val originStation: KrlStation?
        get() = stations.firstOrNull { it.id == originId }

    val destinationStation: KrlStation?
        get() = stations.firstOrNull { it.id == destinationId }

    val isCurrentRouteFavorite: Boolean
        get() = favorites.any { it.key == "${originId}->${destinationId}" }
}

class KrlViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = KrlRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(KrlAppUiState())
    val uiState: StateFlow<KrlAppUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val (savedOrigin, savedDest) = repository.prefs.getRoutePair()
            val savedTheme = repository.prefs.getWidgetTheme()
            val savedInterval = repository.prefs.syncIntervalMinutesFlow.first()
            val savedFavorites = repository.prefs.favoritesFlow.first()

            _uiState.update {
                it.copy(
                    originId = savedOrigin,
                    destinationId = savedDest,
                    widgetThemeMode = savedTheme,
                    syncIntervalMinutes = savedInterval,
                    favorites = savedFavorites
                )
            }

            loadStations(forceRefresh = false)
            refreshJourney(isInitial = true)

            // Refresh stations catalog in background if stale
            if (_uiState.value.stations.size < 20) {
                loadStations(forceRefresh = true)
            }
        }

        // Observe preference updates (e.g. if widget swapped origin/destination)
        viewModelScope.launch {
            repository.prefs.favoritesFlow.collect { favs ->
                _uiState.update { it.copy(favorites = favs) }
            }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun openPicker(target: PickerTarget) {
        _uiState.update { it.copy(activePicker = target) }
        if (_uiState.value.stations.isEmpty()) {
            viewModelScope.launch { loadStations(forceRefresh = true) }
        }
    }

    fun dismissPicker() {
        _uiState.update { it.copy(activePicker = null) }
    }

    fun selectStation(station: KrlStation) {
        val target = _uiState.value.activePicker ?: return
        val currentOrigin = _uiState.value.originId
        val currentDest = _uiState.value.destinationId

        val (newOrigin, newDest) = when (target) {
            PickerTarget.ORIGIN -> {
                if (station.id == currentDest) station.id to currentOrigin
                else station.id to currentDest
            }
            PickerTarget.DESTINATION -> {
                if (station.id == currentOrigin) currentDest to station.id
                else currentOrigin to station.id
            }
        }

        _uiState.update {
            it.copy(
                originId = newOrigin,
                destinationId = newDest,
                activePicker = null
            )
        }

        viewModelScope.launch {
            repository.prefs.setRoutePair(newOrigin, newDest)
            refreshJourney(isInitial = true)
        }
    }

    fun swapStations() {
        val currentOrigin = _uiState.value.originId
        val currentDest = _uiState.value.destinationId
        _uiState.update {
            it.copy(originId = currentDest, destinationId = currentOrigin)
        }
        viewModelScope.launch {
            repository.prefs.setRoutePair(currentDest, currentOrigin)
            refreshJourney(isInitial = true)
        }
    }

    fun activateFavorite(route: FavoriteRoute) {
        _uiState.update {
            it.copy(
                originId = route.originId,
                destinationId = route.destinationId,
                selectedTab = 0,
                statusMessage = "Rute widget diubah ke ${route.originName} → ${route.destinationName}"
            )
        }
        viewModelScope.launch {
            repository.prefs.setRoutePair(route.originId, route.destinationId)
            refreshJourney(isInitial = true)
        }
    }

    fun toggleCurrentFavorite() {
        val state = _uiState.value
        val journey = (state.journeyState as? JourneyUiState.Success)?.data
        val origin = state.originStation ?: journey?.origin ?: return
        val dest = state.destinationStation ?: journey?.destination ?: return
        val route = FavoriteRoute(
            originId = origin.id,
            originCode = origin.code,
            originName = origin.name,
            destinationId = dest.id,
            destinationCode = dest.code,
            destinationName = dest.name,
            lineCode = journey?.primaryLine?.lineCode ?: "B",
            lineColorHex = journey?.primaryLine?.colorHex ?: "#EE3D43"
        )
        viewModelScope.launch {
            val wasFav = state.isCurrentRouteFavorite
            val updated = repository.toggleFavorite(route)
            _uiState.update {
                it.copy(
                    favorites = updated,
                    statusMessage = if (wasFav) "Dihapus dari favorit" else "Disimpan ke rute favorit"
                )
            }
        }
    }

    fun removeFavorite(key: String) {
        viewModelScope.launch {
            val updated = repository.removeFavorite(key)
            _uiState.update { it.copy(favorites = updated) }
        }
    }

    fun setWidgetTheme(mode: WidgetThemeMode) {
        _uiState.update { it.copy(widgetThemeMode = mode) }
        viewModelScope.launch {
            repository.prefs.setWidgetTheme(mode)
            updateAllWidgets()
        }
    }

    fun setSyncInterval(minutes: Int) {
        _uiState.update { it.copy(syncIntervalMinutes = minutes) }
        viewModelScope.launch {
            repository.prefs.setSyncIntervalMinutes(minutes)
            KrlWidgetRefreshWorker.schedule(getApplication(), minutes)
            _uiState.update {
                it.copy(
                    statusMessage = if (minutes > 0) "Widget diperbarui otomatis tiap $minutes menit"
                    else "Pembaruan otomatis dimatikan (manual)"
                )
            }
        }
    }

    fun refreshJourney(isInitial: Boolean = false) {
        val origin = _uiState.value.originId
        val dest = _uiState.value.destinationId
        viewModelScope.launch {
            _uiState.update {
                if (isInitial || it.journeyState !is JourneyUiState.Success) {
                    it.copy(journeyState = JourneyUiState.Loading, isRefreshing = true)
                } else {
                    it.copy(isRefreshing = true)
                }
            }

            val result = repository.fetchRouteJourney(origin, dest)
            result.onSuccess { data ->
                _uiState.update {
                    it.copy(
                        journeyState = JourneyUiState.Success(data),
                        isRefreshing = false
                    )
                }
                updateAllWidgets(data)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        journeyState = JourneyUiState.Error(
                            err.message ?: "Tidak dapat terhubung ke data.commute.shiorilabs.id"
                        ),
                        isRefreshing = false
                    )
                }
            }
        }
    }

    fun syncWithActivePreferences() {
        viewModelScope.launch {
            val (origin, dest) = repository.prefs.getRoutePair()
            if (origin != _uiState.value.originId || dest != _uiState.value.destinationId) {
                _uiState.update { it.copy(originId = origin, destinationId = dest) }
                refreshJourney(isInitial = true)
            }
        }
    }

    fun requestPinWidget(): Boolean {
        val context = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(context, KrlWidgetReceiver::class.java)
            if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                val success = appWidgetManager.requestPinAppWidget(provider, null, null)
                if (success) {
                    _uiState.update {
                        it.copy(statusMessage = "Konfirmasi pemasangan widget di layar utama")
                    }
                }
                return success
            }
        }
        _uiState.update {
            it.copy(
                statusMessage = "Tekan lama layar utama → Widget → pilih Jadwal KRL"
            )
        }
        return false
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private suspend fun loadStations(forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoadingStations = true) }
        runCatching {
            repository.loadStationsAndLines(forceRefresh = forceRefresh)
        }.onSuccess { (stations, lines) ->
            _uiState.update {
                it.copy(
                    stations = stations,
                    linesMap = lines,
                    isLoadingStations = false
                )
            }
        }.onFailure {
            _uiState.update { it.copy(isLoadingStations = false) }
        }
    }

    private suspend fun updateAllWidgets(data: RouteJourneyData? = null) {
        runCatching {
            val context = getApplication<Application>()
            if (data != null) {
                val manager = GlanceAppWidgetManager(context)
                manager.getGlanceIds(KrlWidget::class.java).forEach { glanceId ->
                    val widgetId = manager.getAppWidgetId(glanceId)
                    repository.prefs.saveWidgetSnapshotForId(widgetId, data.widgetSnapshot)
                }
            }
            KrlWidget().updateAll(context)
        }
    }
}
