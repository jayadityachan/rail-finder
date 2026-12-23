package com.railfinder

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.railfinder.ui.RailFinderScreen
import com.railfinder.ui.RailFinderViewModel
import com.railfinder.ui.theme.RailFinderTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        setContent {
            val viewModel: RailFinderViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val view = LocalView.current
            val lifecycleOwner = LocalLifecycleOwner.current

            // Quota-safe 5-minute foreground refresh loop (pauses completely when backgrounded).
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        delay(RailFinderViewModel.AUTO_REFRESH_INTERVAL_MS)
                        viewModel.autoRefreshIfDue()
                    }
                }
            }

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !uiState.isDarkMode
                controller.isAppearanceLightNavigationBars = !uiState.isDarkMode
            }

            RailFinderTheme(
                livery = uiState.activeLivery,
                darkTheme = uiState.isDarkMode
            ) {
                RailFinderScreen(
                    uiState = uiState,
                    onSelectRoute = viewModel::selectRoute,
                    onSelectStop = viewModel::selectStop,
                    onViewModeChange = viewModel::setViewMode,
                    onToggleDarkMode = viewModel::toggleDarkMode,
                    onSelectLivery = viewModel::selectLivery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSearchTrain = viewModel::searchTrain,
                    onRefresh = viewModel::refreshCurrentTrain,
                    onDismissBanner = viewModel::dismissBanner
                )
            }
        }
    }
}
