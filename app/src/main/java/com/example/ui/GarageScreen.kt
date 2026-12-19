package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DailyChallengeSpec
import com.example.data.DriveMode
import com.example.data.DriverRank
import com.example.data.EffectColorPalette
import com.example.data.GadgetModule
import com.example.data.MissionType
import com.example.data.PaintPalette
import com.example.data.PlayerProfile
import com.example.data.RaceRun
import com.example.data.SuspensionKit
import com.example.data.TrackCalibration
import com.example.data.TrackType
import com.example.data.UiState
import com.example.data.UpgradePart
import com.example.data.WeeklyLeagueEntry
import com.example.data.WeeklyTournamentData
import com.example.data.WeeklyTournamentSpec
import com.example.data.WheelType
import com.example.data.computeVehicleStats
import com.example.engine3d.Garage3DShowcase
import com.example.engine3d.parsePaintColor
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.AsphaltDeep
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.FuelEmerald
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.TurboCyan

private enum class GarageTab(val label: String, val icon: ImageVector) {
    UPGRADES("Улучшения", Icons.Rounded.Build),
    BUILDER("Конструктор", Icons.Rounded.Construction),
    GARAGE("Мой гараж", Icons.Rounded.DirectionsCar),
    TRACKS("Трассы", Icons.Rounded.Landscape),
    MISSIONS("Задания", Icons.Rounded.EmojiEvents),
    HISTORY("Журнал", Icons.Rounded.History)
}

@Composable
fun GarageScreen(
    viewModel: GarageViewModel,
    onStartRace: (GarageDashboardData) -> Unit,
    onStartDuel: (GarageDashboardData) -> Unit = {},
    onStartDailyChallenge: (GarageDashboardData, DailyChallengeSpec) -> Unit = { _, _ -> },
    onStartTournament: (GarageDashboardData, WeeklyTournamentSpec) -> Unit = { _, _ -> }
) {
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableStateOf(GarageTab.UPGRADES) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = AsphaltDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        when (val state = dashboardState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SunsetOrange)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val data = state.data
                val autoCalibrate by viewModel.autoCalibrateOnStart.collectAsStateWithLifecycle()
                val dailyChallenge = remember(data.profile.dailyCompletedKey) { viewModel.todayDailyChallenge() }
                GarageContent(
                    data = data,
                    dailyChallenge = dailyChallenge,
                    autoCalibrate = autoCalibrate,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    viewModel = viewModel,
                    onStartRace = { viewModel.prepareAndStartRace(data, onStartRace) },
                    onStartDuel = { viewModel.prepareAndStartRace(data, onStartDuel) },
                    onStartDaily = { viewModel.prepareDailyChallengeRace(data, onStartDailyChallenge) },
                    onStartTournament = {
                        viewModel.prepareTournamentRace(
                            data = data,
                            tournament = WeeklyTournamentData.currentTournament,
                            onReady = onStartTournament
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun GarageContent(
    data: GarageDashboardData,
    dailyChallenge: DailyChallengeSpec,
    autoCalibrate: Boolean,
    selectedTab: GarageTab,
    onSelectTab: (GarageTab) -> Unit,
    viewModel: GarageViewModel,
    onStartRace: () -> Unit,
    onStartDuel: () -> Unit,
    onStartDaily: () -> Unit,
    onStartTournament: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val isLandscape = maxWidth >= 520.dp
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Pane: 3D Vehicle Turntable, Track Quick-Pick, Auto-Calib, & Race CTA
                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GarageHeaderRow(
                        profile = data.profile,
                        activeBuild = data.activeBuild
                    )

                    VehicleShowcaseCard(
                        data = data,
                        modifier = Modifier.weight(1f)
                    )

                    QuickTrackBar(
                        track = data.activeTrackType,
                        bestDistance = data.profile.bestDistanceFor(data.activeTrackType),
                        onSwitchTrack = { onSelectTab(GarageTab.TRACKS) }
                    )

                    TrackCalibrationBar(
                        data = data,
                        autoCalibrate = autoCalibrate,
                        onToggleAuto = { viewModel.setAutoCalibrateOnStart(!autoCalibrate) },
                        onCalibrateNow = { viewModel.calibrateBuildNow(data) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DailyChallengeMiniButton(
                            daily = dailyChallenge,
                            completed = data.profile.dailyCompletedKey == dailyChallenge.dayKey,
                            onClick = onStartDaily,
                            modifier = Modifier.weight(0.85f)
                        )
                        DuelRaceMiniButton(
                            onClick = onStartDuel,
                            modifier = Modifier.weight(0.75f)
                        )
                        RaceCtaButton(
                            track = data.activeTrackType,
                            onStartRace = onStartRace,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }

                val claimableMissions = MissionType.entries.count { mission ->
                    val tier = data.profile.missionTier(mission)
                    data.profile.missionValue(mission) >= mission.targetForTier(tier)
                }
                // Right Pane: Tabs + Shop / Builder / Tracks / Missions / History
                Column(
                    modifier = Modifier
                        .weight(1.18f)
                        .fillMaxHeight()
                ) {
                    GarageTabBar(
                        selectedTab = selectedTab,
                        claimableMissions = claimableMissions,
                        onSelectTab = onSelectTab
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    GarageTabBody(
                        data = data,
                        dailyChallenge = dailyChallenge,
                        selectedTab = selectedTab,
                        viewModel = viewModel,
                        onStartDaily = onStartDaily,
                        onStartTournament = onStartTournament,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            val claimableMissions = MissionType.entries.count { mission ->
                val tier = data.profile.missionTier(mission)
                data.profile.missionValue(mission) >= mission.targetForTier(tier)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GarageHeaderRow(profile = data.profile, activeBuild = data.activeBuild)
                VehicleShowcaseCard(
                    data = data,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                )
                GarageTabBar(
                    selectedTab = selectedTab,
                    claimableMissions = claimableMissions,
                    onSelectTab = onSelectTab
                )
                GarageTabBody(
                    data = data,
                    dailyChallenge = dailyChallenge,
                    selectedTab = selectedTab,
                    viewModel = viewModel,
                    onStartDaily = onStartDaily,
                    onStartTournament = onStartTournament,
                    modifier = Modifier.weight(1f)
                )
                TrackCalibrationBar(
                    data = data,
                    autoCalibrate = autoCalibrate,
                    onToggleAuto = { viewModel.setAutoCalibrateOnStart(!autoCalibrate) },
                    onCalibrateNow = { viewModel.calibrateBuildNow(data) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DailyChallengeMiniButton(
                        daily = dailyChallenge,
                        completed = data.profile.dailyCompletedKey == dailyChallenge.dayKey,
                        onClick = onStartDaily,
                        modifier = Modifier.weight(0.85f)
                    )
                    DuelRaceMiniButton(
                        onClick = onStartDuel,
                        modifier = Modifier.weight(0.75f)
                    )
                    RaceCtaButton(
                        track = data.activeTrackType,
                        onStartRace = onStartRace,
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GarageHeaderRow(
    profile: PlayerProfile,
    activeBuild: CustomBuild
) {
    val rank = DriverRank.forXp(profile.driverXp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "HILL RUSH 3D",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SunsetOrange,
                    maxLines = 1
                )
                Surface(
                    color = TurboCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, TurboCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .testTag("driver_rank_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MilitaryTech,
                            contentDescription = "Ранг гонщика",
                            tint = TurboCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = rank.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = TurboCyan,
                            maxLines = 1
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = activeBuild.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile.winStreak > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Серия побед",
                            tint = SunsetOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "x${profile.winStreak}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (profile.chestsOpened > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Сундуки",
                            tint = TrophyGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${profile.chestsOpened}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TrophyGold
                        )
                    }
                }
            }
        }

        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(50.dp),
            modifier = Modifier
                .border(1.5.dp, TrophyGold.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
                .testTag("coin_balance_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = stringResource(R.string.cd_coin_balance),
                    tint = TrophyGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatNumber(profile.coins),
                    style = MaterialTheme.typography.titleMedium,
                    color = TrophyGold
                )
            }
        }
    }
}

@Composable
private fun VehicleShowcaseCard(
    data: GarageDashboardData,
    modifier: Modifier = Modifier
) {
    val build = data.activeBuild
    val chassis = ChassisType.fromId(build.chassisId)
    val wheel = WheelType.fromId(build.wheelId)
    val track = data.activeTrackType
    val stats = remember(build) { computeVehicleStats(build) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
        modifier = modifier
            .border(1.5.dp, AsphaltBorder, RoundedCornerShape(20.dp))
            .testTag("vehicle_showcase_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Garage3DShowcase(
                build = build,
                trackType = track,
                modifier = Modifier.fillMaxSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = build.name.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${chassis.displayName} • ${wheel.displayName} • ${DriveMode.fromId(build.driveModeId).displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = AsphaltDeep.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.border(1.dp, TurboCyan.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = "Подиум трассы: ${track.displayName}",
                            tint = TurboCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = track.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TurboCyan
                        )
                    }
                }
            }

            Surface(
                color = AsphaltDeep.copy(alpha = 0.84f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniStatChip("TOP", "${stats.topSpeedKmh} km/h", TurboCyan)
                    MiniStatBar("CLIMB", stats.climbRating, SunsetOrange, Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    MiniStatBar("GRIP", stats.gripRating, FuelEmerald, Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    MiniStatChip("FUEL", "${stats.fuelSeconds}s", TrophyGold)
                }
            }
        }
    }
}

@Composable
private fun QuickTrackBar(
    track: TrackType,
    bestDistance: Long,
    onSwitchTrack: () -> Unit
) {
    val summitKm = track.summitDistanceMeters / 1000L
    val progress = (bestDistance.toFloat() / track.summitDistanceMeters.toFloat()).coerceIn(0f, 1f)
    Surface(
        color = AsphaltSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TurboCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSwitchTrack)
            .testTag("quick_track_selector")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(track.skyTop, track.groundCap))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Landscape, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${track.displayName} (${summitKm}km)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = "Рекорд ${formatNumber(bestDistance)}м",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrophyGold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = TurboCyan,
                    trackColor = AsphaltCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = "Сменить трассу",
                tint = TurboCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TrackCalibrationBar(
    data: GarageDashboardData,
    autoCalibrate: Boolean,
    onToggleAuto: () -> Unit,
    onCalibrateNow: () -> Unit
) {
    val track = data.activeTrackType
    val preview = remember(data.activeBuild, data.profile, track) {
        TrackCalibration.calibrateForTrack(track, data.profile, data.activeBuild)
    }
    val accent = when {
        !preview.changed -> FuelEmerald
        autoCalibrate -> TurboCyan
        else -> TrophyGold
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = AsphaltSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .clickable(onClick = onCalibrateNow)
                .testTag("calibrate_track_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Автокалибровка под трассу",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!preview.changed) "Настроено • ${track.displayName}" else "Калибровка • ${track.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${preview.wheelLabel} • ${preview.driveLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Surface(
            color = if (autoCalibrate) FuelEmerald.copy(alpha = 0.18f) else AsphaltSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .border(
                    1.dp,
                    if (autoCalibrate) FuelEmerald else AsphaltBorder,
                    RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onToggleAuto)
                .testTag("auto_calibrate_toggle")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (autoCalibrate) Icons.Rounded.CheckCircle else Icons.Rounded.Autorenew,
                    contentDescription = "Авто перед стартом",
                    tint = if (autoCalibrate) FuelEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (autoCalibrate) "АВТО" else "РУЧН.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (autoCalibrate) FuelEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MiniStatChip(label: String, value: String, color: Color) {
    Column(modifier = Modifier.padding(end = 6.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun MiniStatBar(label: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { fraction },
            color = color,
            trackColor = AsphaltCard,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun GarageTabBar(
    selectedTab: GarageTab,
    claimableMissions: Int,
    onSelectTab: (GarageTab) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        items(GarageTab.entries) { tab ->
            val selected = tab == selectedTab
            val showBadge = tab == GarageTab.MISSIONS && claimableMissions > 0
            Surface(
                color = if (selected) SunsetOrange else AsphaltCard,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        when {
                            selected -> SunsetOrange
                            showBadge -> TrophyGold
                            else -> AsphaltBorder
                        },
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectTab(tab) }
                    .testTag("garage_tab_${tab.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = when {
                            selected -> Color.White
                            showBadge -> TrophyGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                    if (showBadge) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = TrophyGold,
                            shape = CircleShape
                        ) {
                            Text(
                                text = claimableMissions.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = AsphaltDeep,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GarageTabBody(
    data: GarageDashboardData,
    dailyChallenge: DailyChallengeSpec,
    selectedTab: GarageTab,
    viewModel: GarageViewModel,
    onStartDaily: () -> Unit,
    onStartTournament: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (selectedTab) {
        GarageTab.UPGRADES -> UpgradeShopList(
            profile = data.profile,
            build = data.activeBuild,
            onUpgrade = { part -> viewModel.upgradePart(data.profile, data.activeBuild, part) },
            modifier = modifier
        )
        GarageTab.BUILDER -> CustomVehicleBuilder(
            profile = data.profile,
            build = data.activeBuild,
            viewModel = viewModel,
            modifier = modifier
        )
        GarageTab.GARAGE -> MyRigsList(
            builds = data.builds,
            activeBuild = data.activeBuild,
            onSelect = { viewModel.selectBuild(it) },
            onCreateNew = { name -> viewModel.createNewBuild(name, data.activeBuild) },
            onDelete = { viewModel.deleteBuild(it) },
            modifier = modifier
        )
        GarageTab.TRACKS -> TracksList(
            profile = data.profile,
            onSelectOrUnlock = { track -> viewModel.selectOrUnlockTrack(data.profile, track) },
            modifier = modifier
        )
        GarageTab.MISSIONS -> MissionsList(
            profile = data.profile,
            dailyChallenge = dailyChallenge,
            onClaim = { mission -> viewModel.claimMission(mission) },
            onStartDaily = onStartDaily,
            onStartTournament = onStartTournament,
            modifier = modifier
        )
        GarageTab.HISTORY -> RunHistoryList(
            runs = data.recentRuns,
            modifier = modifier
        )
    }
}

@Composable
private fun UpgradeShopList(
    profile: PlayerProfile,
    build: CustomBuild,
    onUpgrade: (UpgradePart) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(UpgradePart.entries) { part ->
            val level = build.levelOf(part)
            val isMax = level >= 10
            val cost = part.costForNextLevel(level)
            val canAfford = profile.coins >= cost

            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AsphaltBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = part.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = TurboCyan.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "LV $level/10",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TurboCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = part.benefitSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { level / 10f },
                            color = if (isMax) FuelEmerald else SunsetOrange,
                            trackColor = AsphaltCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = { onUpgrade(part) },
                        enabled = !isMax,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isMax -> FuelEmerald.copy(alpha = 0.25f)
                                canAfford -> SunsetOrange
                                else -> AsphaltCard
                            },
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("upgrade_${part.name.lowercase()}")
                    ) {
                        Text(
                            text = if (isMax) "МАКС" else formatNumber(cost),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isMax) FuelEmerald else if (canAfford) Color.White else TrophyGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomVehicleBuilder(
    profile: PlayerProfile,
    build: CustomBuild,
    viewModel: GarageViewModel,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item {
            BuilderSectionTitle("1. Класс шасси и транспорта")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ChassisType.entries) { chassis ->
                    val unlocked = chassis.id in profile.unlockedChassis
                    val equipped = build.chassisId == chassis.id
                    BuilderOptionCard(
                        title = chassis.displayName,
                        subtitle = chassis.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = chassis.unlockCost,
                        canAfford = profile.coins >= chassis.unlockCost,
                        onClick = { viewModel.selectOrUnlockChassis(profile, build, chassis) },
                        testTag = "builder_chassis_${chassis.id}",
                        categoryBadge = chassis.categoryLabel
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("2. Тип колес (сцепление и размер)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(WheelType.entries) { wheel ->
                    val unlocked = wheel.id in profile.unlockedWheels
                    val equipped = build.wheelId == wheel.id
                    BuilderOptionCard(
                        title = wheel.displayName,
                        subtitle = wheel.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = wheel.unlockCost,
                        canAfford = profile.coins >= wheel.unlockCost,
                        onClick = { viewModel.selectOrUnlockWheel(profile, build, wheel) },
                        testTag = "builder_wheel_${wheel.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("3. Трансмиссия")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DriveMode.entries.forEach { mode ->
                    val unlocked = mode.unlockCost == 0L || "drive:${mode.id}" in profile.unlockedModules
                    val equipped = build.driveModeId == mode.id
                    BuilderOptionCard(
                        title = mode.displayName,
                        subtitle = mode.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = mode.unlockCost,
                        canAfford = profile.coins >= mode.unlockCost,
                        onClick = { viewModel.selectOrUnlockDriveMode(profile, build, mode) },
                        modifier = Modifier.weight(1f),
                        testTag = "builder_drive_${mode.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("4. Комплект подвески")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SuspensionKit.entries) { kit ->
                    val unlocked = kit.unlockCost == 0L || "susp:${kit.id}" in profile.unlockedModules
                    val equipped = build.suspensionKitId == kit.id
                    BuilderOptionCard(
                        title = kit.displayName,
                        subtitle = kit.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = kit.unlockCost,
                        canAfford = profile.coins >= kit.unlockCost,
                        onClick = { viewModel.selectOrUnlockSuspensionKit(profile, build, kit) },
                        testTag = "builder_susp_${kit.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("5. Аэродинамика и защита")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AeroModule.entries) { aero ->
                    val unlocked = aero.unlockCost == 0L || "aero:${aero.id}" in profile.unlockedModules
                    val equipped = build.aeroId == aero.id
                    BuilderOptionCard(
                        title = aero.displayName,
                        subtitle = aero.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = aero.unlockCost,
                        canAfford = profile.coins >= aero.unlockCost,
                        onClick = { viewModel.selectOrUnlockAero(profile, build, aero) },
                        testTag = "builder_aero_${aero.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("6. Выхлоп и турбонаддув")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BoostModule.entries) { boost ->
                    val unlocked = boost.unlockCost == 0L || "boost:${boost.id}" in profile.unlockedModules
                    val equipped = build.boostModId == boost.id
                    BuilderOptionCard(
                        title = boost.displayName,
                        subtitle = boost.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = boost.unlockCost,
                        canAfford = profile.coins >= boost.unlockCost,
                        onClick = { viewModel.selectOrUnlockBoostMod(profile, build, boost) },
                        testTag = "builder_boost_${boost.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("7. Спецгаджет (таран, прыжок, магнит)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(GadgetModule.entries) { gadget ->
                    val unlocked = gadget.unlockCost == 0L || "gadget:${gadget.id}" in profile.unlockedModules
                    val equipped = build.gadgetId == gadget.id
                    BuilderOptionCard(
                        title = gadget.displayName,
                        subtitle = gadget.tagline,
                        unlocked = unlocked,
                        equipped = equipped,
                        cost = gadget.unlockCost,
                        canAfford = profile.coins >= gadget.unlockCost,
                        onClick = { viewModel.selectOrUnlockGadget(profile, build, gadget) },
                        testTag = "builder_gadget_${gadget.id}"
                    )
                }
            }
        }

        item {
            BuilderSectionTitle("8. Цвет кузова (краска)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PaintPalette.swatches.forEach { (hex, label) ->
                    val selected = build.paintHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(parsePaintColor(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) Color.White else AsphaltBorder,
                                shape = CircleShape
                            )
                            .clickable { viewModel.updatePaint(build, hex) }
                            .testTag("paint_swatch_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            BuilderSectionTitle("9. Цвет пламени выхлопа")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EffectColorPalette.swatches.forEach { (hex, label) ->
                    val selected = build.exhaustFlameHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(parsePaintColor(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) Color.White else AsphaltBorder,
                                shape = CircleShape
                            )
                            .clickable { viewModel.updateExhaustFlame(build, hex) }
                            .testTag("flame_swatch_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            BuilderSectionTitle("10. Неоновая подсветка днища")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EffectColorPalette.swatches.forEach { (hex, label) ->
                    val selected = build.neonGlowHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(parsePaintColor(hex).copy(alpha = 0.85f))
                            .border(
                                width = if (selected) 3.dp else 1.5.dp,
                                color = if (selected) Color.White else parsePaintColor(hex),
                                shape = CircleShape
                            )
                            .clickable { viewModel.updateNeonGlow(build, hex) }
                            .testTag("neon_swatch_$label"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuilderSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = TurboCyan,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun BuilderOptionCard(
    title: String,
    subtitle: String,
    unlocked: Boolean,
    equipped: Boolean,
    cost: Long,
    canAfford: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    categoryBadge: String? = null
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (equipped) AsphaltCard else AsphaltSurface
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .width(172.dp)
            .border(
                width = if (equipped) 2.dp else 1.dp,
                color = if (equipped) SunsetOrange else AsphaltBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (equipped) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Equipped",
                        tint = FuelEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (!unlocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = TrophyGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        equipped -> "УСТАНОВЛЕНО"
                        unlocked -> "ВЫБРАТЬ"
                        else -> "КУПИТЬ ${formatNumber(cost)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        equipped -> FuelEmerald
                        unlocked -> TurboCyan
                        canAfford -> TrophyGold
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                if (categoryBadge != null) {
                    Surface(
                        color = AsphaltDeep,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(1.dp, TurboCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = categoryBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = TurboCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MyRigsList(
    builds: List<CustomBuild>,
    activeBuild: CustomBuild,
    onSelect: (Long) -> Unit,
    onCreateNew: (String) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AsphaltSurface,
            title = { Text("Новый слот транспорта", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 24) newName = it },
                    label = { Text("Имя машины") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateNew(newName.ifBlank { "Машина ${builds.size + 1}" })
                        newName = ""
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange)
                ) {
                    Text("Создать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item {
            Button(
                onClick = { showCreateDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = TurboCyan, contentColor = AsphaltDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_custom_rig_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("СОЗДАТЬ НОВУЮ МАШИНУ", style = MaterialTheme.typography.labelLarge)
            }
        }

        items(builds, key = { it.id }) { item ->
            val selected = item.id == activeBuild.id
            val chassis = ChassisType.fromId(item.chassisId)
            val wheel = WheelType.fromId(item.wheelId)
            val drive = DriveMode.fromId(item.driveModeId)

            Card(
                colors = CardDefaults.cardColors(containerColor = if (selected) AsphaltCard else AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, if (selected) SunsetOrange else AsphaltBorder, RoundedCornerShape(16.dp))
                    .clickable { onSelect(item.id) }
                    .testTag("saved_rig_${item.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val rigIcon = when (chassis) {
                        ChassisType.MOTO, ChassisType.QUAD -> Icons.Rounded.TwoWheeler
                        ChassisType.BUS -> Icons.Rounded.DirectionsBus
                        ChassisType.PLANE, ChassisType.HELI -> Icons.Rounded.Flight
                        else -> Icons.Rounded.DirectionsCar
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(parsePaintColor(item.paintHex).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = rigIcon,
                            contentDescription = item.name,
                            tint = parsePaintColor(item.paintHex)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "${chassis.displayName} • ${wheel.displayName} • ${drive.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = FuelEmerald,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    if (builds.size > 1) {
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete rig",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TracksList(
    profile: PlayerProfile,
    onSelectOrUnlock: (TrackType) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(TrackType.entries) { track ->
            val unlocked = track.id in profile.unlockedTracks
            val selected = track.id == profile.selectedTrackId
            val best = profile.bestDistanceFor(track)
            val progress = (best.toFloat() / track.summitDistanceMeters.toFloat()).coerceIn(0f, 1f)

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) AsphaltCard else AsphaltSurface
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        if (selected) TurboCyan else AsphaltBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelectOrUnlock(track) }
                    .testTag("track_card_${track.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(track.skyTop, track.groundCap))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Landscape,
                            contentDescription = track.displayName,
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(track.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        if (unlocked) {
                            Text(
                                text = "Рекорд: ${formatNumber(best)}м / ${formatNumber(track.summitDistanceMeters)}м • Гравитация ${track.gravity}м/с²",
                                style = MaterialTheme.typography.labelSmall,
                                color = TurboCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                color = FuelEmerald,
                                trackColor = AsphaltCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        } else {
                            Text(
                                text = "Цель вершин: ${formatNumber(track.summitDistanceMeters)}м • Гравитация ${track.gravity}м/с²",
                                style = MaterialTheme.typography.labelSmall,
                                color = TrophyGold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    when {
                        selected -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Выбранная трасса", tint = FuelEmerald, modifier = Modifier.size(28.dp))
                        unlocked -> Surface(color = TurboCyan.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                            Text("ВЫБРАТЬ", style = MaterialTheme.typography.labelLarge, color = TurboCyan, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                        else -> Surface(color = TrophyGold.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Заблокировано", tint = TrophyGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(formatNumber(track.unlockCost), style = MaterialTheme.typography.labelLarge, color = TrophyGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionsList(
    profile: PlayerProfile,
    dailyChallenge: DailyChallengeSpec,
    onClaim: (MissionType) -> Unit,
    onStartDaily: () -> Unit,
    onStartTournament: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rank = DriverRank.forXp(profile.driverXp)
    val nextRank = DriverRank.nextRank(profile.driverXp)
    val dailyDone = profile.dailyCompletedKey == dailyChallenge.dayKey
    val tournament = WeeklyTournamentData.currentTournament
    val tournamentDone = tournament.id in profile.defeatedBosses
    val playerTournamentBest = profile.bestDistanceFor(tournament.trackType)
    val leaderboard = remember(playerTournamentBest) {
        WeeklyTournamentData.buildLeaderboard(playerTournamentBest)
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        item {
            WeeklyTournamentCard(
                tournament = tournament,
                completed = tournamentDone,
                playerBestMeters = playerTournamentBest,
                leaderboard = leaderboard,
                onStartTournament = onStartTournament
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        if (dailyDone) FuelEmerald else TrophyGold,
                        RoundedCornerShape(16.dp)
                    )
                    .testTag("daily_challenge_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = "Испытание дня",
                                tint = if (dailyDone) FuelEmerald else TrophyGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ИСПЫТАНИЕ ДНЯ • ${dailyChallenge.track.displayName.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (dailyDone) FuelEmerald else TrophyGold
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${dailyChallenge.modifier.label}: ${dailyChallenge.modifier.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Цель: ${dailyChallenge.targetMeters}м • Награда +${formatNumber(dailyChallenge.rewardCoins)} монет и +350 XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = TurboCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = onStartDaily,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dailyDone) FuelEmerald.copy(alpha = 0.25f) else TrophyGold,
                            contentColor = if (dailyDone) FuelEmerald else AsphaltDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("start_daily_card_button")
                    ) {
                        Text(
                            text = if (dailyDone) "ПРОЙДЕНО" else "СТАРТ",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TurboCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ранг: ${rank.title} (${formatNumber(profile.driverXp)} XP)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TurboCyan
                        )
                        Text(
                            text = "Серия x${profile.winStreak} • Сундуков: ${profile.chestsOpened}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TrophyGold
                        )
                    }
                    if (nextRank != null) {
                        val span = (nextRank.minXp - rank.minXp).coerceAtLeast(1L)
                        val frac = ((profile.driverXp - rank.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            color = TurboCyan,
                            trackColor = AsphaltCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "До ранга «${nextRank.title}»: ${formatNumber(nextRank.minXp - profile.driverXp)} XP (бонус серии побед до +50% монет)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(MissionType.entries) { mission ->
            val tier = profile.missionTier(mission)
            val target = mission.targetForTier(tier)
            val current = profile.missionValue(mission)
            val reward = mission.rewardForTier(tier)
            val ready = current >= target
            val progress = (current.toFloat() / target.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (ready) AsphaltCard else AsphaltSurface
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (ready) 1.8.dp else 1.dp,
                        color = if (ready) TrophyGold else AsphaltBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = mission.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = TurboCyan.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "TIER $tier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TurboCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = mission.descriptionForTier(tier),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (ready) FuelEmerald else SunsetOrange,
                            trackColor = AsphaltCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatNumber(current.coerceAtMost(target))} / ${formatNumber(target)} ${mission.unitLabelRu}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ready) FuelEmerald else TurboCyan
                            )
                            Text(
                                text = "+${formatNumber(reward)} coins",
                                style = MaterialTheme.typography.labelSmall,
                                color = TrophyGold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = { onClaim(mission) },
                        enabled = ready,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ready) TrophyGold else AsphaltCard,
                            contentColor = AsphaltDeep,
                            disabledContainerColor = AsphaltCard,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("claim_mission_${mission.id}")
                    ) {
                        Text(
                            text = if (ready) "CLAIM" else "ACTIVE",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyTournamentCard(
    tournament: WeeklyTournamentSpec,
    completed: Boolean,
    playerBestMeters: Long,
    leaderboard: List<WeeklyLeagueEntry>,
    onStartTournament: () -> Unit
) {
    val accent = if (completed) FuelEmerald else Color(0xFFEC4899)
    Card(
        colors = CardDefaults.cardColors(containerColor = AsphaltCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .testTag("weekly_tournament_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Еженедельный турнир",
                            tint = TrophyGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ТУРНИР НЕДЕЛИ • ${tournament.title.uppercase()}",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${tournament.subtitle} (${tournament.trackType.displayName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ваш рекорд: ${formatNumber(playerBestMeters)}м / ${formatNumber(tournament.targetMeters)}м • Приз: +${formatNumber(tournament.rewardCoins)} монет и +${formatNumber(tournament.rewardXp)} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = TurboCyan
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = onStartTournament,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (completed) FuelEmerald.copy(alpha = 0.25f) else accent,
                        contentColor = if (completed) FuelEmerald else Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("start_tournament_button")
                ) {
                    Text(
                        text = if (completed) "РЕКОРД" else "В ТУРНИР",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                color = AsphaltDeep.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AsphaltBorder, RoundedCornerShape(12.dp))
                    .testTag("tournament_leaderboard_card")
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = "ТАБЛИЦА ЛИГИ",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrophyGold,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    leaderboard.forEach { entry ->
                        val rowColor = when {
                            entry.isPlayer -> TurboCyan
                            entry.rank == 1 -> TrophyGold
                            else -> Color.White.copy(alpha = 0.85f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${entry.rank} ${entry.driverName} (${entry.leagueTier})",
                                style = MaterialTheme.typography.labelSmall,
                                color = rowColor,
                                fontWeight = if (entry.isPlayer) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${formatNumber(entry.distanceMeters)} м",
                                style = MaterialTheme.typography.labelSmall,
                                color = rowColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RunHistoryList(
    runs: List<RaceRun>,
    modifier: Modifier = Modifier
) {
    if (runs.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("Пока нет записей заездов", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Нажмите «В ГОНКУ», чтобы испытать свой транспорт!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(runs, key = { it.id }) { run ->
            val track = TrackType.fromId(run.trackId)
            Card(
                colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AsphaltBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${track.displayName} • ${run.buildName}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("${run.flipsCount} сальто • +${run.airTimeBonus} бонус воздуха", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${formatNumber(run.distanceMeters)}м", style = MaterialTheme.typography.titleLarge, color = TurboCyan)
                        Text("+${formatNumber(run.coinsCollected)} монет", style = MaterialTheme.typography.labelLarge, color = TrophyGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeMiniButton(
    daily: DailyChallengeSpec,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (completed) FuelEmerald else TrophyGold
    Surface(
        color = AsphaltCard,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(52.dp)
            .border(1.5.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("daily_challenge_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.CalendarToday,
                contentDescription = "Испытание дня",
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (completed) "ДЕНЬ ВЫПОЛНЕН" else "ДЕНЬ • ${daily.track.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${daily.modifier.label} (${daily.targetMeters}м)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DuelRaceMiniButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AsphaltCard,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(52.dp)
            .border(1.5.dp, SunsetOrange.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("duel_race_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Дуэль 1 на 1",
                tint = SunsetOrange,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "ДУЭЛЬ 1v1",
                    style = MaterialTheme.typography.labelMedium,
                    color = SunsetOrange,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "ИИ +850",
                    style = MaterialTheme.typography.labelSmall,
                    color = TrophyGold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RaceCtaButton(
    track: TrackType,
    onStartRace: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onStartRace,
        colors = ButtonDefaults.buttonColors(
            containerColor = FuelEmerald,
            contentColor = AsphaltDeep
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("race_now_button")
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${stringResource(R.string.race_now)} • ${track.displayName.uppercase()}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatNumber(value: Long): String {
    return "%,d".format(value)
}
