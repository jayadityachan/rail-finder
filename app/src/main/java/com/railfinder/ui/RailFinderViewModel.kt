package com.railfinder.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.railfinder.BuildConfig
import com.railfinder.data.LiveTrainRepository
import com.railfinder.data.LiveTrainResult
import com.railfinder.data.MockTrainRepository
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RouteViewMode {
    LIVE_TRACK,
    TABLE
}

data class RailFinderUiState(
    val routes: List<TrainRoute> = MockTrainRepository.getAllRoutes(),
    val selectedRouteIndex: Int = 0,
    val liveRoute: TrainRoute? = null,
    val trackedTrainNumber: String = MockTrainRepository.vandeBharat22301.trainNumber,
    val selectedStopIndex: Int = MockTrainRepository.vandeBharat22301.currentStopIndex,
    val viewMode: RouteViewMode = RouteViewMode.LIVE_TRACK,
    val isDarkMode: Boolean = false,
    val activeLiveryOverride: TrainLivery? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isUsingLiveData: Boolean = false,
    val isOfflineFallback: Boolean = false,
    val freshnessLabel: String? = "Offline sample",
    val statusBanner: String? = null,
    val isBannerError: Boolean = false,
    val searchQuery: String = "",
    val searchError: String? = null,
    val lastFetchEpochMs: Long = 0L
) {
    val activeRoute: TrainRoute
        get() = liveRoute ?: routes[selectedRouteIndex.coerceIn(routes.indices)]

    val activeLivery: TrainLivery
        get() = activeLiveryOverride ?: activeRoute.livery
}

class RailFinderViewModel : ViewModel() {

    private val repository: LiveTrainRepository = LiveTrainRepository()
    private var fetchJob: Job? = null

    private val _uiState = MutableStateFlow(RailFinderUiState())
    val uiState: StateFlow<RailFinderUiState> = _uiState.asStateFlow()

    init {
        val initialTrain = _uiState.value.trackedTrainNumber
        if (BuildConfig.RAILCORE_API_KEY.isNotBlank()) {
            fetchTrain(initialTrain, isManualRefresh = false, isAutoRefresh = false)
        } else {
            _uiState.update {
                it.copy(
                    isOfflineFallback = true,
                    freshnessLabel = "Offline sample",
                    statusBanner = "Offline demo mode — add RAILCORE_API_KEY for live data",
                    isBannerError = false
                )
            }
        }
    }

    fun selectRoute(index: Int) {
        val currentState = _uiState.value
        val safeIndex = index.coerceIn(currentState.routes.indices)
        val picked = currentState.routes[safeIndex]

        fetchJob?.cancel()
        _uiState.update { state ->
            state.copy(
                selectedRouteIndex = safeIndex,
                liveRoute = null,
                trackedTrainNumber = picked.trainNumber,
                selectedStopIndex = picked.currentStopIndex,
                activeLiveryOverride = null,
                isUsingLiveData = false,
                isOfflineFallback = true,
                isLoading = false,
                isRefreshing = false,
                freshnessLabel = "Offline sample",
                statusBanner = null,
                isBannerError = false,
                searchError = null
            )
        }

        if (BuildConfig.RAILCORE_API_KEY.isNotBlank() && !picked.trainNumber.contains("-")) {
            fetchTrain(picked.trainNumber, isManualRefresh = false, isAutoRefresh = false)
        }
    }

    fun updateSearchQuery(query: String) {
        val sanitized = query
            .uppercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() || it == '-' }
            .take(8)
        _uiState.update {
            it.copy(
                searchQuery = sanitized,
                searchError = null
            )
        }
    }

    fun searchTrain(rawQuery: String = _uiState.value.searchQuery): Boolean {
        val query = rawQuery.trim().uppercase(Locale.ROOT)
        if (query.isEmpty()) {
            _uiState.update { it.copy(searchError = "Enter a train number (e.g. 22301)") }
            return false
        }

        val matchingMock = MockTrainRepository.getRouteByNumber(query)
        val isValidLiveFormat = TRAIN_SEARCH_REGEX.matches(query)
        if (!isValidLiveFormat && matchingMock == null) {
            _uiState.update {
                it.copy(searchError = "Use 4–6 letters/digits (e.g. 22301, 12951, 12002)")
            }
            return false
        }

        _uiState.update {
            it.copy(
                searchQuery = query,
                searchError = null,
                trackedTrainNumber = query,
                activeLiveryOverride = null
            )
        }
        fetchTrain(query, isManualRefresh = false, isAutoRefresh = false)
        return true
    }

    fun refreshCurrentTrain() {
        val state = _uiState.value
        if (state.isRefreshing || state.isLoading) return
        fetchTrain(
            trainNumber = state.trackedTrainNumber,
            isManualRefresh = true,
            isAutoRefresh = false
        )
    }

    /**
     * Quota-safe 5-minute foreground refresh check invoked from a lifecycle-aware loop.
     * Skips requests when no API key is configured, when viewing the heritage mock-only
     * route, or when the last fetch completed less than 5 minutes ago.
     */
    fun autoRefreshIfDue() {
        if (BuildConfig.RAILCORE_API_KEY.isBlank()) return
        val state = _uiState.value
        if (state.isRefreshing || state.isLoading) return
        if (state.trackedTrainNumber.contains("-")) return

        val elapsedMs = System.currentTimeMillis() - state.lastFetchEpochMs
        if (elapsedMs < AUTO_REFRESH_INTERVAL_MS) return

        fetchTrain(
            trainNumber = state.trackedTrainNumber,
            isManualRefresh = false,
            isAutoRefresh = true
        )
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null, isBannerError = false) }
    }

    fun selectLivery(livery: TrainLivery) {
        _uiState.update { it.copy(activeLiveryOverride = livery) }
    }

    fun selectStop(stopIndex: Int) {
        _uiState.update { state ->
            val max = state.activeRoute.stops.lastIndex.coerceAtLeast(0)
            state.copy(selectedStopIndex = stopIndex.coerceIn(0, max))
        }
    }

    fun setViewMode(mode: RouteViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun toggleDarkMode() {
        _uiState.update { it.copy(isDarkMode = !it.isDarkMode) }
    }

    private fun fetchTrain(
        trainNumber: String,
        isManualRefresh: Boolean,
        isAutoRefresh: Boolean
    ) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = !isManualRefresh && !isAutoRefresh,
                    isRefreshing = isManualRefresh || isAutoRefresh,
                    searchError = null
                )
            }

            when (val result = repository.fetchLiveTrain(trainNumber)) {
                is LiveTrainResult.Live -> {
                    val mockIdx = _uiState.value.routes.indexOfFirst {
                        it.trainNumber.equals(result.route.trainNumber, ignoreCase = true)
                    }
                    _uiState.update { state ->
                        state.copy(
                            liveRoute = result.route,
                            selectedRouteIndex = if (mockIdx >= 0) mockIdx else state.selectedRouteIndex,
                            trackedTrainNumber = result.route.trainNumber,
                            selectedStopIndex = result.route.currentStopIndex,
                            isLoading = false,
                            isRefreshing = false,
                            isUsingLiveData = true,
                            isOfflineFallback = false,
                            freshnessLabel = result.freshnessText,
                            statusBanner = null,
                            isBannerError = false,
                            lastFetchEpochMs = result.retrievedAtEpochMs
                        )
                    }
                }

                is LiveTrainResult.OfflineFallback -> {
                    val mockIdx = _uiState.value.routes.indexOfFirst {
                        it.trainNumber.equals(result.route.trainNumber, ignoreCase = true)
                    }
                    _uiState.update { state ->
                        val keepCurrentLive = isAutoRefresh &&
                            state.isUsingLiveData &&
                            state.liveRoute?.trainNumber.equals(trainNumber, ignoreCase = true)
                        state.copy(
                            liveRoute = if (keepCurrentLive) state.liveRoute else result.route,
                            selectedRouteIndex = if (mockIdx >= 0) mockIdx else state.selectedRouteIndex,
                            selectedStopIndex = if (keepCurrentLive) state.selectedStopIndex else result.route.currentStopIndex,
                            isLoading = false,
                            isRefreshing = false,
                            isUsingLiveData = keepCurrentLive,
                            isOfflineFallback = !keepCurrentLive,
                            freshnessLabel = if (keepCurrentLive) state.freshnessLabel else "Offline sample",
                            statusBanner = result.reason,
                            isBannerError = !result.isApiKeyMissing,
                            lastFetchEpochMs = System.currentTimeMillis()
                        )
                    }
                }

                is LiveTrainResult.Error -> {
                    val fallback = result.fallbackRoute
                    val fallbackIdx = fallback?.let { fb ->
                        _uiState.value.routes.indexOfFirst {
                            it.trainNumber.equals(fb.trainNumber, ignoreCase = true)
                        }
                    } ?: -1
                    _uiState.update { state ->
                        val keepCurrentLive = (isManualRefresh || isAutoRefresh) &&
                            state.isUsingLiveData &&
                            state.liveRoute?.trainNumber.equals(trainNumber, ignoreCase = true)
                        val shouldSwapFallback = fallback != null && !keepCurrentLive
                        state.copy(
                            liveRoute = if (shouldSwapFallback) fallback else state.liveRoute,
                            selectedRouteIndex = if (shouldSwapFallback && fallbackIdx >= 0) {
                                fallbackIdx
                            } else {
                                state.selectedRouteIndex
                            },
                            selectedStopIndex = if (shouldSwapFallback) {
                                fallback?.currentStopIndex ?: state.selectedStopIndex
                            } else {
                                state.selectedStopIndex
                            },
                            isLoading = false,
                            isRefreshing = false,
                            isUsingLiveData = if (shouldSwapFallback) false else state.isUsingLiveData,
                            isOfflineFallback = if (shouldSwapFallback) true else state.isOfflineFallback,
                            freshnessLabel = if (shouldSwapFallback) "Offline sample" else state.freshnessLabel,
                            statusBanner = result.message,
                            isBannerError = true,
                            lastFetchEpochMs = System.currentTimeMillis()
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val AUTO_REFRESH_INTERVAL_MS: Long = 5L * 60L * 1000L
        private val TRAIN_SEARCH_REGEX = Regex("^[A-Z0-9]{4,6}$")
    }
}
