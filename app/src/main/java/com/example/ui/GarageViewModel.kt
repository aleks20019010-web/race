package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DailyChallengeProvider
import com.example.data.DailyChallengeSpec
import com.example.data.DriveMode
import com.example.data.GadgetModule
import com.example.data.MissionType
import com.example.data.PlayerProfile
import com.example.data.RaceRun
import com.example.data.RunSummaryStats
import com.example.data.SuspensionKit
import com.example.data.TrackCalibration
import com.example.data.TrackType
import com.example.data.UiState
import com.example.data.UpgradePart
import com.example.data.WeeklyTournamentSpec
import com.example.data.WheelType
import com.example.data.local.LocalGameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GarageDashboardData(
    val profile: PlayerProfile,
    val builds: List<CustomBuild>,
    val recentRuns: List<RaceRun>
) {
    val activeBuild: CustomBuild
        get() = builds.firstOrNull { it.id == profile.selectedBuildId }
            ?: builds.firstOrNull()
            ?: CustomBuild()

    val activeTrackType: TrackType
        get() = TrackType.fromId(profile.selectedTrackId)
}

class GarageViewModel(
    private val repository: LocalGameRepository
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _autoCalibrateOnStart = MutableStateFlow(true)
    val autoCalibrateOnStart: StateFlow<Boolean> = _autoCalibrateOnStart.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    val dashboardState: StateFlow<UiState<GarageDashboardData>> = combine(
        repository.observeProfile(),
        repository.observeBuilds(),
        repository.observeRecentRuns()
    ) { profile, builds, runs ->
        if (profile == null || builds.isEmpty()) {
            UiState.Loading
        } else {
            UiState.Success(
                GarageDashboardData(
                    profile = profile,
                    builds = builds,
                    recentRuns = runs
                )
            )
        }
    }.catch { error ->
        emit(UiState.Error(error.localizedMessage ?: "Failed to load local garage"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setAutoCalibrateOnStart(enabled: Boolean) {
        _autoCalibrateOnStart.value = enabled
        _actionMessage.value = if (enabled) {
            "Автокалибровка перед стартом включена"
        } else {
            "Ручная настройка перед стартом"
        }
    }

    fun calibrateBuildNow(data: GarageDashboardData) {
        val track = data.activeTrackType
        val result = TrackCalibration.calibrateForTrack(track, data.profile, data.activeBuild)
        if (!result.changed) {
            _actionMessage.value = "Машина уже оптимально настроена под ${track.displayName}"
            return
        }
        viewModelScope.launch {
            repository.updateBuildConfiguration(result.calibratedBuild)
            _actionMessage.value = "Калибровка • ${result.summaryText}"
        }
    }

    fun todayDailyChallenge(): DailyChallengeSpec = DailyChallengeProvider.challengeForDay()

    fun prepareDailyChallengeRace(
        data: GarageDashboardData,
        onReady: (GarageDashboardData, DailyChallengeSpec) -> Unit
    ) {
        val daily = todayDailyChallenge()
        if (!_autoCalibrateOnStart.value) {
            onReady(data, daily)
            return
        }
        val result = TrackCalibration.calibrateForTrack(daily.track, data.profile, data.activeBuild)
        if (!result.changed) {
            onReady(data, daily)
            return
        }
        val updatedBuilds = data.builds.map { if (it.id == result.calibratedBuild.id) result.calibratedBuild else it }
        viewModelScope.launch {
            repository.updateBuildConfiguration(result.calibratedBuild)
        }
        onReady(data.copy(builds = updatedBuilds), daily)
    }

    fun prepareTournamentRace(
        data: GarageDashboardData,
        tournament: WeeklyTournamentSpec,
        onReady: (GarageDashboardData, WeeklyTournamentSpec) -> Unit
    ) {
        if (!_autoCalibrateOnStart.value) {
            onReady(data, tournament)
            return
        }
        val result = TrackCalibration.calibrateForTrack(tournament.trackType, data.profile, data.activeBuild)
        if (!result.changed) {
            onReady(data, tournament)
            return
        }
        val updatedBuilds = data.builds.map { if (it.id == result.calibratedBuild.id) result.calibratedBuild else it }
        viewModelScope.launch {
            repository.updateBuildConfiguration(result.calibratedBuild)
        }
        onReady(data.copy(builds = updatedBuilds), tournament)
    }

    fun prepareAndStartRace(
        data: GarageDashboardData,
        onReady: (GarageDashboardData) -> Unit
    ) {
        if (!_autoCalibrateOnStart.value) {
            onReady(data)
            return
        }
        val result = TrackCalibration.calibrateForTrack(data.activeTrackType, data.profile, data.activeBuild)
        if (!result.changed) {
            onReady(data)
            return
        }
        val updatedBuilds = data.builds.map { if (it.id == result.calibratedBuild.id) result.calibratedBuild else it }
        viewModelScope.launch {
            repository.updateBuildConfiguration(result.calibratedBuild)
        }
        onReady(data.copy(builds = updatedBuilds))
    }

    fun selectBuild(buildId: Long) {
        viewModelScope.launch {
            repository.selectBuild(buildId)
        }
    }

    fun createNewBuild(name: String, template: CustomBuild) {
        viewModelScope.launch {
            repository.createNewBuild(name, template)
            _actionMessage.value = "Created new custom vehicle!"
        }
    }

    fun deleteBuild(buildId: Long) {
        viewModelScope.launch {
            val deleted = repository.deleteBuild(buildId)
            if (!deleted) {
                _actionMessage.value = "Keep at least one vehicle in your garage"
            }
        }
    }

    fun upgradePart(profile: PlayerProfile, build: CustomBuild, part: UpgradePart) {
        val currentLvl = build.levelOf(part)
        if (currentLvl >= 10) {
            _actionMessage.value = "${part.label} is already MAX!"
            return
        }
        val cost = part.costForNextLevel(currentLvl)
        if (profile.coins < cost) {
            _actionMessage.value = "Need ${cost - profile.coins} more coins for ${part.label} Lv.${currentLvl + 1}"
            return
        }
        viewModelScope.launch {
            val newLevel = repository.upgradePart(build.id, part)
            if (newLevel != null) {
                _actionMessage.value = "${part.label} upgraded to Lv.$newLevel!"
            }
        }
    }

    fun selectOrUnlockChassis(profile: PlayerProfile, build: CustomBuild, chassis: ChassisType) {
        viewModelScope.launch {
            if (chassis.id in profile.unlockedChassis) {
                repository.updateBuildConfiguration(build.copy(chassisId = chassis.id))
            } else {
                if (profile.coins < chassis.unlockCost) {
                    _actionMessage.value = "Need ${chassis.unlockCost - profile.coins} more coins for ${chassis.displayName}"
                    return@launch
                }
                if (repository.unlockChassis(chassis)) {
                    repository.updateBuildConfiguration(build.copy(chassisId = chassis.id))
                    _actionMessage.value = "${chassis.displayName} chassis unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockWheel(profile: PlayerProfile, build: CustomBuild, wheel: WheelType) {
        viewModelScope.launch {
            if (wheel.id in profile.unlockedWheels) {
                repository.updateBuildConfiguration(build.copy(wheelId = wheel.id))
            } else {
                if (profile.coins < wheel.unlockCost) {
                    _actionMessage.value = "Need ${wheel.unlockCost - profile.coins} more coins for ${wheel.displayName}"
                    return@launch
                }
                if (repository.unlockWheel(wheel)) {
                    repository.updateBuildConfiguration(build.copy(wheelId = wheel.id))
                    _actionMessage.value = "${wheel.displayName} wheels unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockDriveMode(profile: PlayerProfile, build: CustomBuild, mode: DriveMode) {
        val key = "drive:${mode.id}"
        viewModelScope.launch {
            if (key in profile.unlockedModules || mode.unlockCost == 0L) {
                repository.updateBuildConfiguration(build.copy(driveModeId = mode.id))
            } else {
                if (profile.coins < mode.unlockCost) {
                    _actionMessage.value = "Need ${mode.unlockCost - profile.coins} more coins for ${mode.displayName}"
                    return@launch
                }
                if (repository.unlockModule(key, mode.unlockCost)) {
                    repository.updateBuildConfiguration(build.copy(driveModeId = mode.id))
                    _actionMessage.value = "${mode.displayName} unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockAero(profile: PlayerProfile, build: CustomBuild, aero: AeroModule) {
        val key = "aero:${aero.id}"
        viewModelScope.launch {
            if (key in profile.unlockedModules || aero.unlockCost == 0L) {
                repository.updateBuildConfiguration(build.copy(aeroId = aero.id))
            } else {
                if (profile.coins < aero.unlockCost) {
                    _actionMessage.value = "Need ${aero.unlockCost - profile.coins} more coins for ${aero.displayName}"
                    return@launch
                }
                if (repository.unlockModule(key, aero.unlockCost)) {
                    repository.updateBuildConfiguration(build.copy(aeroId = aero.id))
                    _actionMessage.value = "${aero.displayName} unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockSuspensionKit(profile: PlayerProfile, build: CustomBuild, kit: SuspensionKit) {
        val key = "susp:${kit.id}"
        viewModelScope.launch {
            if (key in profile.unlockedModules || kit.unlockCost == 0L) {
                repository.updateBuildConfiguration(build.copy(suspensionKitId = kit.id))
            } else {
                if (profile.coins < kit.unlockCost) {
                    _actionMessage.value = "Need ${kit.unlockCost - profile.coins} more coins for ${kit.displayName}"
                    return@launch
                }
                if (repository.unlockModule(key, kit.unlockCost)) {
                    repository.updateBuildConfiguration(build.copy(suspensionKitId = kit.id))
                    _actionMessage.value = "${kit.displayName} unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockBoostMod(profile: PlayerProfile, build: CustomBuild, boost: BoostModule) {
        val key = "boost:${boost.id}"
        viewModelScope.launch {
            if (key in profile.unlockedModules || boost.unlockCost == 0L) {
                repository.updateBuildConfiguration(build.copy(boostModId = boost.id))
            } else {
                if (profile.coins < boost.unlockCost) {
                    _actionMessage.value = "Need ${boost.unlockCost - profile.coins} more coins for ${boost.displayName}"
                    return@launch
                }
                if (repository.unlockModule(key, boost.unlockCost)) {
                    repository.updateBuildConfiguration(build.copy(boostModId = boost.id))
                    _actionMessage.value = "${boost.displayName} unlocked!"
                }
            }
        }
    }

    fun selectOrUnlockGadget(profile: PlayerProfile, build: CustomBuild, gadget: GadgetModule) {
        val key = "gadget:${gadget.id}"
        viewModelScope.launch {
            if (key in profile.unlockedModules || gadget.unlockCost == 0L) {
                repository.updateBuildConfiguration(build.copy(gadgetId = gadget.id))
            } else {
                if (profile.coins < gadget.unlockCost) {
                    _actionMessage.value = "Need ${gadget.unlockCost - profile.coins} more coins for ${gadget.displayName}"
                    return@launch
                }
                if (repository.unlockModule(key, gadget.unlockCost)) {
                    repository.updateBuildConfiguration(build.copy(gadgetId = gadget.id))
                    _actionMessage.value = "${gadget.displayName} установлен!"
                }
            }
        }
    }

    fun updatePaint(build: CustomBuild, paintHex: String) {
        viewModelScope.launch {
            repository.updateBuildConfiguration(build.copy(paintHex = paintHex))
        }
    }

    fun updateExhaustFlame(build: CustomBuild, exhaustFlameHex: String) {
        viewModelScope.launch {
            repository.updateBuildConfiguration(build.copy(exhaustFlameHex = exhaustFlameHex))
            _actionMessage.value = "Цвет пламени выхлопа обновлён"
        }
    }

    fun updateNeonGlow(build: CustomBuild, neonGlowHex: String) {
        viewModelScope.launch {
            repository.updateBuildConfiguration(build.copy(neonGlowHex = neonGlowHex))
            _actionMessage.value = "Неоновая подсветка днища обновлена"
        }
    }

    fun selectOrUnlockTrack(profile: PlayerProfile, track: TrackType) {
        viewModelScope.launch {
            if (track.id !in profile.unlockedTracks && profile.coins < track.unlockCost) {
                _actionMessage.value = "Need ${track.unlockCost - profile.coins} more coins to unlock ${track.displayName}"
                return@launch
            }
            val wasLocked = track.id !in profile.unlockedTracks
            if (repository.selectOrUnlockTrack(track) && wasLocked) {
                _actionMessage.value = "${track.displayName} unlocked!"
            }
        }
    }

    fun claimMission(mission: MissionType) {
        viewModelScope.launch {
            val reward = repository.claimMissionReward(mission)
            if (reward != null) {
                _actionMessage.value = "Mission Complete! +$reward coins"
            }
        }
    }

    fun saveRaceRun(
        build: CustomBuild,
        track: TrackType,
        summary: RunSummaryStats
    ) {
        viewModelScope.launch {
            repository.recordRaceResult(
                build = build,
                track = track,
                summary = summary
            )
        }
    }
}
