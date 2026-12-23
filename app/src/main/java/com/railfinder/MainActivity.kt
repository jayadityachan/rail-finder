package com.railfinder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.railfinder.ui.RailFinderScreen
import com.railfinder.ui.RailFinderViewModel
import com.railfinder.ui.theme.RailFinderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RailFinderViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            RailFinderTheme(
                livery = uiState.activeRoute.livery,
                darkTheme = uiState.isDarkMode
            ) {
                RailFinderScreen(
                    uiState = uiState,
                    onSelectRoute = viewModel::selectRoute,
                    onSelectStop = viewModel::selectStop,
                    onViewModeChange = viewModel::setViewMode,
                    onToggleDarkMode = viewModel::toggleDarkMode
                )
            }
        }
    }
}
