package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameCatalog
import com.example.data.ScreenRoute
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlacesScreen
import com.example.ui.screens.RaceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CarRacingNepalTheme
import com.example.ui.theme.ObsidianNight
import com.example.ui.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBarsForFullscreen()
        setContent {
            CarRacingNepalTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = ObsidianNight) {
                    CarRacingNepalApp(viewModel = gameViewModel)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBarsForFullscreen()
        }
    }

    private fun hideSystemBarsForFullscreen() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.onAppPause()
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onAppResume()
        hideSystemBarsForFullscreen()
    }
}

@Composable
fun CarRacingNepalApp(viewModel: GameViewModel) {
    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()

    val selectedPlace = GameCatalog.locationById(progress.selectedPlaceId)
    val selectedCar = GameCatalog.carById(progress.selectedCarId)

    Crossfade(
        targetState = screen,
        animationSpec = tween(220),
        label = "screen_transition",
    ) { route ->
        when (route) {
            ScreenRoute.HOME -> HomeScreen(
                progress = progress,
                selectedPlace = selectedPlace,
                selectedCar = selectedCar,
                timeMode = settings.timeMode,
                onStartGame = { viewModel.navigateTo(ScreenRoute.RACE) },
                onSelectPlaceClick = { viewModel.navigateTo(ScreenRoute.PLACES) },
                onChangeCarClick = { viewModel.navigateTo(ScreenRoute.GARAGE) },
                onSettingsClick = { viewModel.navigateTo(ScreenRoute.SETTINGS) },
                onTimeToggle = { viewModel.cycleTimeMode() },
            )

            ScreenRoute.PLACES -> PlacesScreen(
                progress = progress,
                onSelectPlace = { placeId -> viewModel.selectPlace(placeId) },
                onBack = { viewModel.navigateTo(ScreenRoute.HOME) },
            )

            ScreenRoute.GARAGE -> GarageScreen(
                progress = progress,
                timeMode = settings.timeMode,
                onSelectCar = { carId -> viewModel.selectCar(carId) },
                onBack = { viewModel.navigateTo(ScreenRoute.HOME) },
            )

            ScreenRoute.SETTINGS -> SettingsScreen(
                settings = settings,
                onUpdateSettings = { transform, click -> viewModel.updateSettings(transform, click) },
                onResetProgress = { viewModel.resetProgress() },
                onBack = { viewModel.navigateTo(ScreenRoute.HOME) },
            )

            ScreenRoute.RACE -> RaceScreen(
                location = selectedPlace,
                car = selectedCar,
                settings = settings,
                progress = progress,
                hud = hud,
                onHudSnapshot = { snap -> viewModel.onHudSnapshot(snap) },
                onCoinCollected = { viewModel.onCoinCollected() },
                onCollisionHit = { count, fatal -> viewModel.onCollisionHit(count, fatal) },
                onRaceFinished = { completed, dist, coins, cols ->
                    viewModel.onRaceFinished(completed, dist, coins, cols)
                },
                onPauseChanged = { paused -> viewModel.setRacePaused(paused) },
                onRestartAudio = { viewModel.restartRaceState() },
                onHornPressed = { pressed -> viewModel.setHornPressed(pressed) },
                onCameraModeChanged = { mode -> viewModel.setCameraMode(mode) },
                onNextPlaceRace = {
                    viewModel.selectNextPlace()
                    viewModel.navigateTo(ScreenRoute.RACE)
                },
                onGoHome = { viewModel.navigateTo(ScreenRoute.HOME) },
            )
        }
    }
}
