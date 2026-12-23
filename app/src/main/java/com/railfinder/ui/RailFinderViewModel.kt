package com.railfinder.ui

import androidx.lifecycle.ViewModel
import com.railfinder.data.MockTrainRepository
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RouteViewMode {
    LIVE_TRACK,
    TABLE
}

data class RailFinderUiState(
    val routes: List<TrainRoute> = MockTrainRepository.getAllRoutes(),
    val selectedRouteIndex: Int = 0,
    val selectedStopIndex: Int = MockTrainRepository.vandeBharat22301.currentStopIndex,
    val viewMode: RouteViewMode = RouteViewMode.LIVE_TRACK,
    val isDarkMode: Boolean = false,
    val activeLiveryOverride: TrainLivery? = null
) {
    val activeRoute: TrainRoute
        get() = routes[selectedRouteIndex.coerceIn(routes.indices)]

    val activeLivery: TrainLivery
        get() = activeLiveryOverride ?: activeRoute.livery
}

class RailFinderViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RailFinderUiState())
    val uiState: StateFlow<RailFinderUiState> = _uiState.asStateFlow()

    fun selectRoute(index: Int) {
        _uiState.update { state ->
            val safeIndex = index.coerceIn(state.routes.indices)
            state.copy(
                selectedRouteIndex = safeIndex,
                selectedStopIndex = state.routes[safeIndex].currentStopIndex,
                activeLiveryOverride = null
            )
        }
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
}
