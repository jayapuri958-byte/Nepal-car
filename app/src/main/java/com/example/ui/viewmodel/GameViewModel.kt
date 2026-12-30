package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.CameraViewMode
import com.example.data.CarSpec
import com.example.data.ControlMode
import com.example.data.GameCatalog
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.NepalLocation
import com.example.data.PlayerProgressUi
import com.example.data.RaceHudSnapshot
import com.example.data.ScreenRoute
import com.example.data.SettingsDataStore
import com.example.data.TimeOfDayMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GameDatabase.getInstance(application)
    private val repository = GameRepository(db.gameDao())
    private val settingsStore = SettingsDataStore(application)
    val soundEngine = SoundEngine()

    private val _currentScreen = MutableStateFlow(ScreenRoute.HOME)
    val currentScreen: StateFlow<ScreenRoute> = _currentScreen.asStateFlow()

    private val _hud = MutableStateFlow(RaceHudSnapshot())
    val hud: StateFlow<RaceHudSnapshot> = _hud.asStateFlow()

    val settings: StateFlow<GameSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val progress: StateFlow<PlayerProgressUi> = combine(
        repository.progressFlow,
        repository.bestTimesFlow,
    ) { entity, bestTimes ->
        PlayerProgressUi(
            totalCoins = entity?.totalCoins ?: 0,
            selectedPlaceId = entity?.selectedPlaceId ?: GameCatalog.locations.first().id,
            selectedCarId = entity?.selectedCarId ?: GameCatalog.cars.first().id,
            bestTimeSecondsByPlace = bestTimes.associate { it.placeId to it.bestSeconds },
            racesCompleted = entity?.racesCompleted ?: 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProgressUi())

    init {
        soundEngine.start()
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.updateSettings(s)
            }
        }
    }

    fun selectedLocation(): NepalLocation = GameCatalog.locationById(progress.value.selectedPlaceId)
    fun selectedCar(): CarSpec = GameCatalog.carById(progress.value.selectedCarId)

    fun navigateTo(route: ScreenRoute) {
        soundEngine.playButtonClick()
        _currentScreen.value = route
        soundEngine.setRacingState(racing = route == ScreenRoute.RACE, paused = false)
        if (route == ScreenRoute.RACE) {
            _hud.value = RaceHudSnapshot()
        }
    }

    fun cycleTimeMode() {
        soundEngine.playButtonClick()
        viewModelScope.launch {
            settingsStore.updateSettings { s ->
                val next = when (s.timeMode) {
                    TimeOfDayMode.AUTO -> TimeOfDayMode.DAY
                    TimeOfDayMode.DAY -> TimeOfDayMode.NIGHT
                    TimeOfDayMode.NIGHT -> TimeOfDayMode.AUTO
                }
                s.copy(timeMode = next)
            }
        }
    }

    fun selectPlace(placeId: String) {
        soundEngine.playButtonClick()
        val loc = GameCatalog.locationById(placeId)
        if (progress.value.level >= loc.requiredLevel) {
            viewModelScope.launch { repository.selectPlace(placeId) }
        }
    }

    fun selectCar(carId: String) {
        soundEngine.playButtonClick()
        val car = GameCatalog.carById(carId)
        if (progress.value.totalCoins >= car.unlockCoins) {
            viewModelScope.launch { repository.selectCar(carId) }
        }
    }

    fun selectNextPlace(): NepalLocation? {
        val currentIdx = GameCatalog.locations.indexOfFirst { it.id == progress.value.selectedPlaceId }
        val next = GameCatalog.locations.getOrNull(currentIdx + 1) ?: return null
        if (progress.value.level >= next.requiredLevel) {
            soundEngine.playButtonClick()
            viewModelScope.launch { repository.selectPlace(next.id) }
            return next
        }
        return null
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings, playClick: Boolean = true) {
        if (playClick) soundEngine.playButtonClick()
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun setControlMode(mode: ControlMode) {
        updateSettings(transform = { it.copy(controlMode = mode) })
    }

    fun setCameraMode(mode: CameraViewMode) {
        updateSettings(transform = { it.copy(defaultCameraMode = mode) }, playClick = true)
    }

    fun resetProgress() {
        soundEngine.playButtonClick()
        viewModelScope.launch {
            repository.resetAllProgress()
        }
    }

    fun onHudSnapshot(snapshot: RaceHudSnapshot) {
        _hud.value = snapshot
        soundEngine.updateEngineTelemetry(
            rpmNormalized = snapshot.rpmNormalized,
            reversing = snapshot.isReversing,
            throttling = snapshot.isThrottling,
            braking = snapshot.isBraking,
            speedKmh = snapshot.speedKmh,
        )
    }

    fun setHornPressed(pressed: Boolean) {
        soundEngine.setHornPressed(pressed)
    }

    fun onCoinCollected() {
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.addCoins(1)
        }
    }

    fun onCollisionHit(count: Int, fatal: Boolean) {
        soundEngine.playCollision(fatal = fatal)
        if (fatal) {
            soundEngine.setRacingState(racing = false, paused = false)
        }
    }

    fun onRaceFinished(completed: Boolean, distanceMeters: Float, coinsThisRace: Int, collisions: Int) {
        soundEngine.setRacingState(racing = false, paused = false)
        if (completed) {
            soundEngine.playVictoryFanfare()
        }
        viewModelScope.launch {
            repository.recordRaceResult(
                placeId = progress.value.selectedPlaceId,
                carId = progress.value.selectedCarId,
                distanceMeters = distanceMeters,
                coinsEarned = coinsThisRace,
                collisions = collisions,
                completed = completed,
                elapsedSeconds = _hud.value.elapsedSeconds,
            )
        }
    }

    fun setRacePaused(paused: Boolean) {
        soundEngine.playButtonClick()
        soundEngine.setRacingState(racing = _currentScreen.value == ScreenRoute.RACE && !paused, paused = paused)
    }

    fun resumeRaceAudio() {
        soundEngine.setRacingState(racing = _currentScreen.value == ScreenRoute.RACE, paused = false)
    }

    fun restartRaceState() {
        _hud.value = RaceHudSnapshot()
        soundEngine.setRacingState(racing = true, paused = false)
    }

    fun onAppPause() {
        soundEngine.pauseAll()
    }

    fun onAppResume() {
        soundEngine.resumeAll()
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }
}
