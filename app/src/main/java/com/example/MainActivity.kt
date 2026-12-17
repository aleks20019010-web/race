package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.HillRushDatabase
import com.example.data.local.LocalGameRepository
import com.example.ui.GarageDashboardData
import com.example.ui.GarageScreen
import com.example.ui.GarageViewModel
import com.example.ui.RaceScreen
import com.example.ui.theme.HillRushTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HillRushTheme {
                HillRushLocalApp()
            }
        }
    }
}

private sealed interface AppScreen {
    data object Garage : AppScreen
    data class Race(val snapshot: GarageDashboardData) : AppScreen
}

@Composable
fun HillRushLocalApp() {
    val garageViewModel: GarageViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = HillRushDatabase.getInstance(app)
                GarageViewModel(LocalGameRepository(db))
            }
        }
    )

    var activeScreen by remember { mutableStateOf<AppScreen>(AppScreen.Garage) }

    when (val screen = activeScreen) {
        is AppScreen.Garage -> {
            GarageScreen(
                viewModel = garageViewModel,
                onStartRace = { dashboardData ->
                    activeScreen = AppScreen.Race(dashboardData)
                }
            )
        }
        is AppScreen.Race -> {
            val snap = screen.snapshot
            val track = snap.activeTrackType
            val build = snap.activeBuild
            RaceScreen(
                build = build,
                trackType = track,
                bestDistance = snap.profile.bestDistanceFor(track),
                onRaceFinished = { distanceMeters, coinsEarned, airTimeBonus, flipsCount, endReason ->
                    garageViewModel.saveRaceRun(
                        build = build,
                        track = track,
                        distanceMeters = distanceMeters,
                        coinsEarned = coinsEarned,
                        airTimeBonus = airTimeBonus,
                        flipsCount = flipsCount,
                        endReason = endReason
                    )
                },
                onExitToGarage = {
                    activeScreen = AppScreen.Garage
                }
            )
        }
    }
}
