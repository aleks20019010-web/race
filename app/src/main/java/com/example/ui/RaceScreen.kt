package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CustomBuild
import com.example.data.DailyChallengeSpec
import com.example.data.GadgetModule
import com.example.data.RunSummaryStats
import com.example.data.TrackType
import com.example.data.WeeklyTournamentSpec
import com.example.data.local.GhostStorage
import com.example.engine3d.CameraMode
import com.example.engine3d.RaceEngineController
import com.example.engine3d.RaceGLSurfaceView
import com.example.game.RaceHudSnapshot
import com.example.game.SurfaceZoneType
import com.example.game.WeatherCondition
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.AsphaltDeep
import com.example.ui.theme.AsphaltSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.FuelEmerald
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.TurboCyan
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun RaceScreen(
    build: CustomBuild,
    trackType: TrackType,
    bestDistance: Long,
    dailyChallenge: DailyChallengeSpec? = null,
    duelMode: Boolean = false,
    weeklyTournament: WeeklyTournamentSpec? = null,
    onRaceFinished: (RunSummaryStats) -> Unit,
    onExitToGarage: () -> Unit
) {
    val context = LocalContext.current
    var runSeed by remember { mutableIntStateOf(0) }
    val ghostRecord = remember(trackType, runSeed) {
        GhostStorage.loadBestGhost(context, trackType.id)
    }
    var hud by remember(runSeed) {
        mutableStateOf(
            RaceHudSnapshot(
                summitTargetMeters = trackType.summitDistanceMeters,
                dailyTargetMeters = dailyChallenge?.targetMeters ?: 0L,
                dailyModifierLabel = dailyChallenge?.modifier?.label,
                gadgetId = build.gadgetId,
                gadgetReady = GadgetModule.fromId(build.gadgetId) == GadgetModule.THRUSTER_JUMP,
                duelMode = duelMode
            )
        )
    }
    var resultReported by remember(runSeed) { mutableStateOf(false) }

    var gasDown by remember(runSeed) { mutableStateOf(false) }
    var brakeDown by remember(runSeed) { mutableStateOf(false) }
    var nitroDown by remember(runSeed) { mutableStateOf(false) }
    var pausedUi by remember(runSeed) { mutableStateOf(false) }
    var audioMuted by remember { mutableStateOf(false) }
    var hapticsEnabled by remember { mutableStateOf(true) }
    var cameraMode by remember { mutableStateOf(CameraMode.STANDARD) }

    val controller = remember(build, trackType, dailyChallenge, duelMode, runSeed) {
        RaceEngineController(
            build = build,
            trackType = trackType,
            bestDistance = bestDistance,
            ghostRecord = ghostRecord,
            dailyChallenge = dailyChallenge,
            duelMode = duelMode,
            context = context,
            onHudUpdate = { snapshot ->
                hud = snapshot
                if (snapshot.endReason != null && !resultReported) {
                    resultReported = true
                    val completedDailyKey = if (dailyChallenge != null && snapshot.dailyGoalCompleted) {
                        dailyChallenge.dayKey
                    } else {
                        null
                    }
                    val dailyCoins = if (completedDailyKey != null) dailyChallenge!!.rewardCoins else 0L
                    val duelCoins = if (duelMode && snapshot.duelWon) 850L else 0L
                    val tournamentDone = weeklyTournament != null && snapshot.distanceMeters >= weeklyTournament.targetMeters
                    val tournamentId = if (tournamentDone) weeklyTournament?.id else null
                    val tournamentCoins = if (tournamentDone) weeklyTournament!!.rewardCoins else 0L
                    onRaceFinished(
                        RunSummaryStats(
                            distanceMeters = snapshot.distanceMeters,
                            coinsEarned = snapshot.coinsEarned,
                            airTimeBonus = snapshot.airTimeBonus,
                            flipsCount = snapshot.flipsCount,
                            cratesSmashed = snapshot.cratesSmashed,
                            wheelieSeconds = snapshot.wheelieSeconds,
                            boostsHit = snapshot.boostsHit,
                            maxCombo = snapshot.maxCombo,
                            endReason = snapshot.endReason,
                            chestsEarned = snapshot.chestsEarned,
                            dailyChallengeCompletedKey = completedDailyKey,
                            dailyChallengeRewardCoins = dailyCoins,
                            duelWon = duelMode && snapshot.duelWon,
                            duelBonusCoins = duelCoins,
                            tournamentCompletedId = tournamentId,
                            tournamentRewardCoins = tournamentCoins
                        )
                    )
                }
            }
        )
    }

    LaunchedEffect(hud.endReason, runSeed) {
        if (hud.endReason != null && hud.distanceMeters >= 15L) {
            val prevGhostDist = ghostRecord?.distanceMeters ?: 0L
            if (ghostRecord == null || hud.distanceMeters >= prevGhostDist) {
                GhostStorage.saveBestGhost(context, controller.snapshotGhostRecord())
            }
        }
    }

    LaunchedEffect(gasDown, brakeDown, nitroDown, pausedUi, audioMuted, hapticsEnabled, cameraMode, controller) {
        controller.gasPressed = gasDown
        controller.brakePressed = brakeDown
        controller.nitroPressed = nitroDown
        controller.paused = pausedUi
        controller.audioMuted = audioMuted
        controller.hapticsEnabled = hapticsEnabled
        controller.cameraMode = cameraMode
    }

    BackHandler {
        if (hud.endReason != null || pausedUi) {
            onExitToGarage()
        } else {
            pausedUi = true
            controller.paused = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(trackType.skyTop)
    ) {
        // 1. Live 3D OpenGL ES World & Custom Vehicle
        RaceGLSurfaceView(
            controller = controller,
            modifier = Modifier
                .fillMaxSize()
                .testTag("race_canvas")
        )

        // 1b. Screen-space Mud Splatters & Raindrops Lens Overlay
        ScreenWeatherAndMudOverlay(
            hud = hud,
            trackType = trackType,
            paused = pausedUi || hud.endReason != null
        )

        // 2. Landscape Safe-Area HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RaceTopHud(
                    trackType = trackType,
                    hud = hud,
                    bestDistance = bestDistance,
                    cameraMode = cameraMode,
                    audioMuted = audioMuted,
                    hapticsEnabled = hapticsEnabled,
                    onCameraClick = {
                        cameraMode = cameraMode.next()
                        controller.cameraMode = cameraMode
                    },
                    onToggleAudio = {
                        audioMuted = !audioMuted
                        controller.audioMuted = audioMuted
                    },
                    onToggleHaptics = {
                        hapticsEnabled = !hapticsEnabled
                        controller.hapticsEnabled = hapticsEnabled
                    },
                    onPauseClick = {
                        if (hud.endReason == null) {
                            pausedUi = !pausedUi
                            controller.paused = pausedUi
                        }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hud.lookaheadRelHeights.size >= 4) {
                        TerrainProfileMiniMap(
                            relHeights = hud.lookaheadRelHeights,
                            zones = hud.lookaheadZones
                        )
                    }
                    val landingDelta = hud.landingAngleDeltaDeg
                    if (landingDelta != null) {
                        val absDelta = abs(landingDelta)
                        val (hintText, hintColor) = when {
                            absDelta <= 12f -> "УГОЛ: РОВНО" to FuelEmerald
                            landingDelta > 12f -> "ПОСАДКА: НОС ↓" to TrophyGold
                            else -> "ПОСАДКА: НОС ↑" to SunsetOrange
                        }
                        Surface(
                            color = AsphaltDeep.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .border(1.dp, hintColor, RoundedCornerShape(50.dp))
                                .testTag("landing_angle_hint")
                        ) {
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.labelSmall,
                                color = hintColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (duelMode) {
                        val delta = hud.duelDeltaMeters ?: 0
                        val leading = delta >= 0
                        val duelAccent = if (leading) FuelEmerald else SunsetOrange
                        val gapStr = if (leading) "+${delta}м" else "${delta}м"
                        Surface(
                            color = AsphaltDeep.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .border(1.dp, duelAccent, RoundedCornerShape(50.dp))
                                .testTag("duel_hud_pill")
                        ) {
                            Text(
                                text = "${hud.duelRivalName ?: "ИИ"} • ${if (leading) "1/2" else "2/2"} ($gapStr)",
                                style = MaterialTheme.typography.labelSmall,
                                color = duelAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (dailyChallenge != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val done = hud.dailyGoalCompleted
                    val badgeAccent = if (done) FuelEmerald else TrophyGold
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .border(1.dp, badgeAccent.copy(alpha = 0.75f), RoundedCornerShape(50.dp))
                            .testTag("daily_race_goal_pill")
                    ) {
                        Text(
                            text = if (done) {
                                "ИСПЫТАНИЕ ДНЯ ВЫПОЛНЕНО • +${formatNumber(dailyChallenge.rewardCoins)} монет"
                            } else {
                                "${dailyChallenge.modifier.label} • Цель ${hud.distanceMeters}/${dailyChallenge.targetMeters}м"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }

                if (weeklyTournament != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val done = hud.distanceMeters >= weeklyTournament.targetMeters
                    val tourneyAccent = if (done) FuelEmerald else Color(0xFFEC4899)
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .border(1.dp, tourneyAccent.copy(alpha = 0.85f), RoundedCornerShape(50.dp))
                            .testTag("tournament_race_goal_pill")
                    ) {
                        Text(
                            text = if (done) {
                                "ТУРНИР ПРОЙДЕН • +${formatNumber(weeklyTournament.rewardCoins)} монет"
                            } else {
                                "${weeklyTournament.title} • Цель ${hud.distanceMeters}/${weeklyTournament.targetMeters}м"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tourneyAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Compact Active Power-Up Micro-Badges & Combo Chip
                val hasActivePowerUps = hud.magnetSeconds > 0 || hud.shieldSeconds > 0 || hud.doubleCoinsSeconds > 0
                val showCombo = hud.comboMultiplier > 1
                if (hasActivePowerUps || showCombo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showCombo) {
                            Surface(
                                color = AsphaltDeep.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, SunsetOrange, RoundedCornerShape(10.dp))
                                    .testTag("combo_hud_pill")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "x${hud.comboMultiplier}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TrophyGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    LinearProgressIndicator(
                                        progress = { hud.comboFraction },
                                        color = SunsetOrange,
                                        trackColor = AsphaltCard,
                                        modifier = Modifier
                                            .width(34.dp)
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                    )
                                }
                            }
                            if (hasActivePowerUps) {
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                        }
                        if (hud.magnetSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "${hud.magnetSeconds}s",
                                contentDesc = "Магнит монет",
                                accent = TrophyGold
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        if (hud.shieldSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.Shield,
                                label = "${hud.shieldSeconds}s",
                                contentDesc = "Щит от переворота",
                                accent = TurboCyan
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        if (hud.doubleCoinsSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.MonetizationOn,
                                label = "2× ${hud.doubleCoinsSeconds}s",
                                contentDesc = "Двойные монеты",
                                accent = FuelEmerald
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                AnimatedVisibility(
                    visible = hud.checkpointBanner != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically()
                ) {
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.border(1.2.dp, TrophyGold, RoundedCornerShape(50.dp))
                    ) {
                        Text(
                            text = hud.checkpointBanner.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            color = TrophyGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hud.stuntAlert != null && hud.checkpointBanner == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.76f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.border(1.dp, TurboCyan, RoundedCornerShape(50.dp))
                    ) {
                        Text(
                            text = hud.stuntAlert.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = TurboCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 3. Landscape Bottom Thumb Controls
            if (hud.endReason == null && !pausedUi) {
                RaceBottomControls(
                    hud = hud,
                    brakePressed = brakeDown,
                    gasPressed = gasDown,
                    nitroPressed = nitroDown,
                    onBrakeChanged = {
                        brakeDown = it
                        controller.brakePressed = it
                    },
                    onGasChanged = {
                        gasDown = it
                        controller.gasPressed = it
                    },
                    onNitroChanged = {
                        nitroDown = it
                        controller.nitroPressed = it
                    },
                    onTriggerGadget = {
                        controller.triggerGadget()
                    }
                )
            } else {
                Spacer(modifier = Modifier.height(1.dp))
            }
        }

        // 4. Pause Overlay
        AnimatedVisibility(
            visible = pausedUi && hud.endReason == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltDeep.copy(alpha = 0.78f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(0.70f)
                        .border(2.dp, SunsetOrange, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ПАУЗА",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${trackType.displayName} • ${formatNumber(hud.distanceMeters)}м / ${formatNumber(hud.summitTargetMeters)}м",
                            style = MaterialTheme.typography.titleMedium,
                            color = TurboCyan
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                pausedUi = false
                                controller.paused = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FuelEmerald,
                                contentColor = AsphaltDeep
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("resume_race_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ПРОДОЛЖИТЬ", style = MaterialTheme.typography.titleMedium)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    gasDown = false
                                    brakeDown = false
                                    nitroDown = false
                                    pausedUi = false
                                    runSeed++
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("restart_race_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TrophyGold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ЗАНОВО", color = TrophyGold, style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (!resultReported && hud.distanceMeters > 0L) {
                                        resultReported = true
                                        val prevGhostDist = ghostRecord?.distanceMeters ?: 0L
                                        if (hud.distanceMeters >= 15L && (ghostRecord == null || hud.distanceMeters >= prevGhostDist)) {
                                            GhostStorage.saveBestGhost(context, controller.snapshotGhostRecord())
                                        }
                                        val completedDailyKey = if (dailyChallenge != null && hud.dailyGoalCompleted) {
                                            dailyChallenge.dayKey
                                        } else {
                                            null
                                        }
                                        val dailyCoins = if (completedDailyKey != null) dailyChallenge!!.rewardCoins else 0L
                                        val duelCoins = if (duelMode && hud.duelWon) 850L else 0L
                                        val tournamentDone = weeklyTournament != null && hud.distanceMeters >= weeklyTournament.targetMeters
                                        val tournamentId = if (tournamentDone) weeklyTournament?.id else null
                                        val tournamentCoins = if (tournamentDone) weeklyTournament!!.rewardCoins else 0L
                                        onRaceFinished(
                                            RunSummaryStats(
                                                distanceMeters = hud.distanceMeters,
                                                coinsEarned = hud.coinsEarned,
                                                airTimeBonus = hud.airTimeBonus,
                                                flipsCount = hud.flipsCount,
                                                cratesSmashed = hud.cratesSmashed,
                                                wheelieSeconds = hud.wheelieSeconds,
                                                boostsHit = hud.boostsHit,
                                                maxCombo = hud.maxCombo,
                                                endReason = "retired",
                                                chestsEarned = hud.chestsEarned,
                                                dailyChallengeCompletedKey = completedDailyKey,
                                                dailyChallengeRewardCoins = dailyCoins,
                                                duelWon = duelMode && hud.duelWon,
                                                duelBonusCoins = duelCoins,
                                                tournamentCompletedId = tournamentId,
                                                tournamentRewardCoins = tournamentCoins
                                            )
                                        )
                                    }
                                    onExitToGarage()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("retire_to_garage_button")
                            ) {
                                Icon(Icons.Rounded.Warehouse, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ГАРАЖ", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // 5. End of Run Summary Overlay
        AnimatedVisibility(
            visible = hud.endReason != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val isNewRecord = hud.distanceMeters > bestDistance && hud.distanceMeters > 0L
            val headline = if (hud.endReason == "flipped") "АВАРИЯ!" else "КОНЧИЛОСЬ ТОПЛИВО!"
            val accent = if (hud.endReason == "flipped") DangerCrimson else TrophyGold

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltDeep.copy(alpha = 0.84f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AsphaltSurface),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(0.76f)
                        .border(2.dp, accent, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = headline,
                                style = MaterialTheme.typography.headlineMedium,
                                color = accent
                            )
                            if (isNewRecord) {
                                Surface(
                                    color = TrophyGold.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = "Новый рекорд",
                                            tint = TrophyGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "НОВЫЙ РЕКОРД!",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TrophyGold
                                        )
                                    }
                                }
                            }
                        }

                        if (dailyChallenge != null && hud.dailyGoalCompleted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = FuelEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.border(1.dp, FuelEmerald, RoundedCornerShape(50.dp))
                            ) {
                                Text(
                                    text = "ИСПЫТАНИЕ ДНЯ ВЫПОЛНЕНО! +${formatNumber(dailyChallenge.rewardCoins)} монет • +350 XP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = FuelEmerald,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (weeklyTournament != null && hud.distanceMeters >= weeklyTournament.targetMeters) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = Color(0xFFEC4899).copy(alpha = 0.20f),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.border(1.dp, Color(0xFFEC4899), RoundedCornerShape(50.dp))
                            ) {
                                Text(
                                    text = "ТУРНИР НЕДЕЛИ ПРОЙДЕН! +${formatNumber(weeklyTournament.rewardCoins)} монет • +${weeklyTournament.rewardXp} XP",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFF472B6),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (duelMode) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val won = hud.duelWon
                            val duelCol = if (won) FuelEmerald else SunsetOrange
                            Surface(
                                color = duelCol.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.border(1.dp, duelCol, RoundedCornerShape(50.dp))
                            ) {
                                Text(
                                    text = if (won) {
                                        "ПОБЕДА В ДУЭЛИ! +850 монет • +180 XP"
                                    } else {
                                        "ДУЭЛЬ: ${hud.duelRivalName ?: "ИИ"} финишировал впереди"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = duelCol,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SummaryStatRow("Дистанция", "${formatNumber(hud.distanceMeters)} м", TurboCyan)
                                SummaryStatRow("Собрано монет", "+${formatNumber(hud.coinsEarned)}", TrophyGold)
                                SummaryStatRow("Сундуки (500м)", "${hud.chestsEarned}", TrophyGold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                SummaryStatRow("Сальто", "${hud.flipsCount}", SunsetOrange)
                                SummaryStatRow("Бонус воздуха", "+${formatNumber(hud.airTimeBonus)}", FuelEmerald)
                                SummaryStatRow("Разбито ящиков", "${hud.cratesSmashed}", TurboCyan)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExitToGarage,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("summary_garage_button")
                            ) {
                                Icon(Icons.Rounded.Warehouse, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ГАРАЖ", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = {
                                    gasDown = false
                                    brakeDown = false
                                    nitroDown = false
                                    pausedUi = false
                                    runSeed++
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FuelEmerald,
                                    contentColor = AsphaltDeep
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("summary_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ЕЩЕ РАЗ", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerUpHudPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDesc: String,
    accent: Color
) {
    Surface(
        color = AsphaltDeep.copy(alpha = 0.78f),
        shape = RoundedCornerShape(50.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(50.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SummaryStatRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor
        )
    }
}

@Composable
private fun RaceTopHud(
    trackType: TrackType,
    hud: RaceHudSnapshot,
    bestDistance: Long,
    cameraMode: CameraMode,
    audioMuted: Boolean,
    hapticsEnabled: Boolean,
    onCameraClick: () -> Unit,
    onToggleAudio: () -> Unit,
    onToggleHaptics: () -> Unit,
    onPauseClick: () -> Unit
) {
    val summitFrac = (hud.distanceMeters.toFloat() / hud.summitTargetMeters.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Fuel Bar + Coins
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(
                    1.5.dp,
                    if (hud.isLowFuel) DangerCrimson else AsphaltBorder,
                    RoundedCornerShape(12.dp)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalGasStation,
                        contentDescription = stringResource(R.string.cd_fuel_gauge),
                        tint = if (hud.isLowFuel) DangerCrimson else FuelEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    LinearProgressIndicator(
                        progress = { hud.fuelFraction },
                        color = if (hud.isLowFuel) DangerCrimson else FuelEmerald,
                        trackColor = AsphaltCard,
                        modifier = Modifier
                            .width(86.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.dp, TrophyGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = stringResource(R.string.cd_coin_balance),
                        tint = TrophyGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatNumber(hud.coinsEarned),
                        style = MaterialTheme.typography.labelLarge,
                        color = TrophyGold
                    )
                }
            }

            if (hud.isLowFuel && hud.fuelFraction > 0f) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(color = DangerCrimson, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "LOW FUEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Center: Marathon Track Progress toward 10km-20km Summit
        Surface(
            color = AsphaltDeep.copy(alpha = 0.80f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(min = 190.dp, max = 260.dp)
                .border(1.dp, TurboCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val weatherSuffix = if (hud.weatherCondition != WeatherCondition.CLEAR) {
                        " • ${hud.weatherCondition.label}"
                    } else ""
                    Text(
                        text = "${trackType.displayName.uppercase()} • ${hud.timeOfDayLabel}$weatherSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.weatherCondition != WeatherCondition.CLEAR) TrophyGold else TurboCyan,
                        maxLines = 1
                    )
                    val ghostSuffix = hud.ghostDeltaMeters?.let { delta ->
                        val sign = if (delta >= 0) "+" else ""
                        " ($sign${delta}м)"
                    } ?: ""
                    Text(
                        text = "${formatNumber(hud.distanceMeters)}m$ghostSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            hud.ghostDeltaMeters == null -> Color.White
                            hud.ghostDeltaMeters >= 0 -> FuelEmerald
                            else -> TrophyGold
                        }
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { summitFrac },
                    color = SunsetOrange,
                    trackColor = AsphaltCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }

        // Right: Record + Pause
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.dp, TrophyGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = TrophyGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${formatNumber(bestDistance)}m",
                        style = MaterialTheme.typography.labelLarge,
                        color = TrophyGold
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                onClick = onCameraClick,
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .border(1.dp, TurboCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .testTag("camera_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = stringResource(R.string.cd_camera_mode),
                        tint = TurboCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = cameraMode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = CircleShape,
                modifier = Modifier.border(
                    1.dp,
                    if (hapticsEnabled) TurboCyan.copy(alpha = 0.55f) else AsphaltBorder,
                    CircleShape
                )
            ) {
                IconButton(
                    onClick = onToggleHaptics,
                    modifier = Modifier.testTag("haptics_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = if (hapticsEnabled) "Выключить вибрацию" else "Включить вибрацию",
                        tint = if (hapticsEnabled) TurboCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = CircleShape,
                modifier = Modifier.border(
                    1.dp,
                    if (audioMuted) AsphaltBorder else TurboCyan.copy(alpha = 0.55f),
                    CircleShape
                )
            ) {
                IconButton(
                    onClick = onToggleAudio,
                    modifier = Modifier.testTag("audio_mute_button")
                ) {
                    Icon(
                        imageVector = if (audioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (audioMuted) "Включить звук" else "Выключить звук",
                        tint = if (audioMuted) MaterialTheme.colorScheme.onSurfaceVariant else TurboCyan
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = AsphaltDeep.copy(alpha = 0.80f),
                shape = CircleShape,
                modifier = Modifier.border(1.dp, AsphaltBorder, CircleShape)
            ) {
                IconButton(
                    onClick = onPauseClick,
                    modifier = Modifier.testTag("pause_race_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.cd_pause_race),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun TerrainProfileMiniMap(
    relHeights: List<Float>,
    zones: List<SurfaceZoneType>
) {
    Surface(
        color = AsphaltDeep.copy(alpha = 0.80f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .border(1.dp, TurboCyan.copy(alpha = 0.50f), RoundedCornerShape(10.dp))
            .testTag("terrain_radar_canvas")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(126.dp)
                    .height(26.dp)
            ) {
                if (relHeights.size < 2) return@Canvas
                val minH = (relHeights.minOrNull() ?: 0f).coerceAtMost(-2.5f)
                val maxH = (relHeights.maxOrNull() ?: 0f).coerceAtLeast(3.5f)
                val span = (maxH - minH).coerceAtLeast(5f)
                val stepX = size.width / (relHeights.size - 1).toFloat()

                val path = Path()
                relHeights.forEachIndexed { idx, h ->
                    val px = idx * stepX
                    val py = size.height - ((h - minH) / span) * (size.height - 6f) - 3f
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = TurboCyan,
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )

                // Highlight upcoming special surface zones along the curve
                zones.forEachIndexed { idx, zone ->
                    if (zone != SurfaceZoneType.NORMAL && idx < relHeights.size) {
                        val zx = idx * stepX
                        val zy = size.height - ((relHeights[idx] - minH) / span) * (size.height - 6f) - 3f
                        val zColor = when (zone) {
                            SurfaceZoneType.ICE -> Color(0xFF7DD3FC)
                            SurfaceZoneType.MUD -> Color(0xFFD97706)
                            SurfaceZoneType.BOOST_PAD -> Color(0xFF1FE074)
                            else -> TrophyGold
                        }
                        drawCircle(color = zColor, radius = 3.2f, center = Offset(zx, zy))
                    }
                }
                // Player marker on the left origin
                val startY = size.height - ((relHeights.first() - minH) / span) * (size.height - 6f) - 3f
                drawCircle(color = SunsetOrange, radius = 4.2f, center = Offset(2f, startY))
            }
            Text(
                text = "+64м",
                style = MaterialTheme.typography.labelSmall,
                color = TurboCyan,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RaceBottomControls(
    hud: RaceHudSnapshot,
    brakePressed: Boolean,
    gasPressed: Boolean,
    nitroPressed: Boolean,
    onBrakeChanged: (Boolean) -> Unit,
    onGasChanged: (Boolean) -> Unit,
    onNitroChanged: (Boolean) -> Unit,
    onTriggerGadget: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: BRAKE / TILT DOWN pedal
        PedalControl(
            label = stringResource(R.string.brake_label),
            subLabel = "TILT DOWN",
            isPressed = brakePressed,
            accentColor = DangerCrimson,
            onPressedChanged = onBrakeChanged,
            modifier = Modifier
                .width(126.dp)
                .height(82.dp)
                .testTag("brake_pedal")
        )

        // Center: Speedometer, Slip/Grip Status & Nitro bar
        Surface(
            color = AsphaltDeep.copy(alpha = 0.78f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .border(
                    1.dp,
                    when {
                        hud.isSkiddingBrake -> Color(0xFF7DD3FC)
                        hud.isBoggedDown -> SunsetOrange
                        hud.wheelSlipFraction > 0.35f -> TrophyGold
                        else -> AsphaltBorder
                    },
                    RoundedCornerShape(16.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "${hud.speedKmh.toInt()} km/h",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    val slipTag = when {
                        hud.isSkiddingBrake -> "ЮЗ • СКОЛЬЗИТ"
                        hud.isBoggedDown -> "ВЯЗНЕТ"
                        hud.wheelSlipFraction > 0.35f -> "ПРОБУКСОВКА"
                        else -> null
                    }
                    if (slipTag != null) {
                        Text(
                            text = slipTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                hud.isSkiddingBrake -> Color(0xFF7DD3FC)
                                hud.isBoggedDown -> SunsetOrange
                                else -> TrophyGold
                            }
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LinearProgressIndicator(
                        progress = { hud.nitroFraction },
                        color = TurboCyan,
                        trackColor = AsphaltCard,
                        modifier = Modifier
                            .width(86.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hud.isNitroActive) "BOOSTING" else "NITRO",
                        style = MaterialTheme.typography.labelSmall,
                        color = TurboCyan
                    )
                }
            }
        }

        // Right: Side-by-side Gadget Jump (when equipped) + NITRO + GAS / TILT UP pedals
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (hud.gadgetId == GadgetModule.THRUSTER_JUMP.id) {
                Surface(
                    onClick = onTriggerGadget,
                    color = if (hud.gadgetReady) TurboCyan.copy(alpha = 0.24f) else AsphaltDeep.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .width(92.dp)
                        .height(64.dp)
                        .border(
                            1.5.dp,
                            if (hud.gadgetReady) TurboCyan else AsphaltBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .testTag("gadget_jump_button")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = "Реактивный прыжок",
                            tint = if (hud.gadgetReady) TurboCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ПРЫЖОК",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hud.gadgetReady) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        if (!hud.gadgetReady) {
                            Spacer(modifier = Modifier.height(2.dp))
                            LinearProgressIndicator(
                                progress = { 1f - hud.gadgetCooldownFraction },
                                color = TurboCyan,
                                trackColor = AsphaltCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            NitroButton(
                nitroFraction = hud.nitroFraction,
                isPressed = nitroPressed,
                onPressedChanged = onNitroChanged,
                modifier = Modifier.testTag("nitro_button")
            )

            PedalControl(
                label = stringResource(R.string.gas_label),
                subLabel = "TILT UP",
                isPressed = gasPressed,
                accentColor = FuelEmerald,
                onPressedChanged = onGasChanged,
                modifier = Modifier
                    .width(126.dp)
                    .height(82.dp)
                    .testTag("gas_pedal")
            )
        }
    }
}

@Composable
private fun PedalControl(
    label: String,
    subLabel: String,
    isPressed: Boolean,
    accentColor: Color,
    onPressedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = if (isPressed) 0.94f else 1f
    val bgColor = if (isPressed) accentColor.copy(alpha = 0.88f) else AsphaltDeep.copy(alpha = 0.82f)
    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(2.dp, accentColor, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed }
                        onPressedChanged(anyDown)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = if (isPressed) AsphaltDeep else Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPressed) AsphaltDeep.copy(alpha = 0.85f) else accentColor
            )
        }
    }
}

@Composable
private fun NitroButton(
    nitroFraction: Float,
    isPressed: Boolean,
    onPressedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ready = nitroFraction > 0.08f
    val bg = when {
        isPressed && ready -> TurboCyan
        ready -> AsphaltDeep.copy(alpha = 0.85f)
        else -> AsphaltDeep.copy(alpha = 0.55f)
    }
    Box(
        modifier = modifier
            .width(96.dp)
            .height(64.dp)
            .scale(if (isPressed && ready) 0.94f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.5.dp, if (ready) TurboCyan else AsphaltBorder, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed }
                        onPressedChanged(anyDown)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = stringResource(R.string.nitro_label),
                tint = if (isPressed && ready) AsphaltDeep else TurboCyan,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.nitro_label),
                style = MaterialTheme.typography.labelLarge,
                color = if (isPressed && ready) AsphaltDeep else Color.White
            )
        }
    }
}

private data class LensMudBlob(
    val xNorm: Float,
    var yNorm: Float,
    val radiusDp: Float,
    val isWaterSplash: Boolean,
    var life: Float,
    val maxLife: Float
)

private data class LensRaindrop(
    var xNorm: Float,
    var yNorm: Float,
    val radiusDp: Float,
    val fallSpeed: Float,
    val streakLenDp: Float
)

@Composable
private fun ScreenWeatherAndMudOverlay(
    hud: RaceHudSnapshot,
    trackType: TrackType,
    paused: Boolean
) {
    val isRaining = hud.weatherCondition == WeatherCondition.RAIN ||
        hud.weatherCondition == WeatherCondition.HURRICANE
    val alert = hud.surfaceAlert.orEmpty()
    val isInPuddle = alert.contains("ЛУЖА")
    val isInMud = alert.contains("ГРЯЗЬ") || hud.isBoggedDown

    val mudBlobs = remember { mutableStateListOf<LensMudBlob>() }
    val lensDrops = remember {
        List(26) { i ->
            LensRaindrop(
                xNorm = ((i * 37 + 13) % 100) / 100f,
                yNorm = ((i * 53 + 7) % 100) / 100f,
                radiusDp = 2.4f + (i % 4) * 1.4f,
                fallSpeed = 0.08f + (i % 5) * 0.035f,
                streakLenDp = 22f + (i % 6) * 8f
            )
        }
    }
    var frameTick by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRaining, isInMud, isInPuddle, paused) {
        if (paused) return@LaunchedEffect
        var lastNanos = 0L
        var splashCooldown = 0f
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now

                val shouldAnimate = isRaining || isInMud || isInPuddle || mudBlobs.isNotEmpty()
                if (!shouldAnimate) return@withFrameNanos

                frameTick += dt

                if (isRaining) {
                    val windShift = (hud.windSpeedKmh / 140f) * dt
                    for (drop in lensDrops) {
                        drop.yNorm += drop.fallSpeed * (0.7f + hud.weatherIntensity * 0.8f) * dt
                        drop.xNorm += windShift
                        if (drop.yNorm > 1.05f) {
                            drop.yNorm = -0.05f
                            drop.xNorm = Random.nextFloat()
                        }
                        if (drop.xNorm < -0.05f) drop.xNorm += 1.1f
                        if (drop.xNorm > 1.05f) drop.xNorm -= 1.1f
                    }
                }

                splashCooldown -= dt
                if ((isInMud || isInPuddle) && hud.speedKmh > 6f && splashCooldown <= 0f && mudBlobs.size < 24) {
                    splashCooldown = if (isInPuddle) 0.14f else 0.18f
                    val edgeLeft = Random.nextBoolean()
                    val xPos = if (edgeLeft) 0.04f + Random.nextFloat() * 0.24f else 0.72f + Random.nextFloat() * 0.24f
                    val yPos = 0.16f + Random.nextFloat() * 0.70f
                    mudBlobs.add(
                        LensMudBlob(
                            xNorm = xPos,
                            yNorm = yPos,
                            radiusDp = (10f + Random.nextFloat() * 18f),
                            isWaterSplash = isInPuddle && !isInMud,
                            life = 2.6f,
                            maxLife = 2.6f
                        )
                    )
                }

                val washMultiplier = if (isRaining) 1.55f else 1.0f
                var idx = mudBlobs.lastIndex
                while (idx >= 0) {
                    val blob = mudBlobs[idx]
                    blob.life -= dt * washMultiplier
                    blob.yNorm += dt * (if (blob.isWaterSplash) 0.06f else 0.014f)
                    if (blob.life <= 0f) {
                        mudBlobs.removeAt(idx)
                    }
                    idx--
                }
            }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_weather_mud_overlay")
    ) {
        // Trigger redraw when frameTick updates
        val tick = frameTick
        val w = size.width
        val h = size.height
        val densityScale = density

        // 1. Rain streaks & glass droplets on camera lens
        if (isRaining && tick >= 0f) {
            val isCyberRain = trackType == TrackType.NEON_CITY
            val streakColor = if (isCyberRain) Color(0xFF22D3EE) else Color(0xFFBAE6FD)
            val intensity = hud.weatherIntensity.coerceIn(0.25f, 1.0f)
            val windSlope = (hud.windSpeedKmh / 45f).coerceIn(-1.2f, 1.2f)

            lensDrops.forEachIndexed { i, drop ->
                val cx = drop.xNorm * w
                val cy = drop.yNorm * h
                // Diagonal high-speed rain streak
                val len = drop.streakLenDp * densityScale * (0.75f + intensity * 0.6f)
                drawLine(
                    color = streakColor.copy(alpha = 0.24f * intensity),
                    start = Offset(cx, cy),
                    end = Offset(cx + windSlope * len * 0.45f, cy + len),
                    strokeWidth = 1.6f * densityScale,
                    cap = StrokeCap.Round
                )
                // Glass droplet bead clinging to lens
                if (i % 2 == 0) {
                    val r = drop.radiusDp * densityScale
                    drawCircle(
                        color = Color(0xFFE0F2FE).copy(alpha = 0.26f * intensity),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f * intensity),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.0f * densityScale)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f * intensity),
                        radius = r * 0.28f,
                        center = Offset(cx - r * 0.32f, cy - r * 0.32f)
                    )
                }
            }
        }

        // 2. Mud & water splatter droplets on screen edges
        for (blob in mudBlobs) {
            val alphaFrac = (blob.life / blob.maxLife).coerceIn(0f, 1f)
            val cx = blob.xNorm * w
            val cy = blob.yNorm * h
            val r = blob.radiusDp * densityScale
            if (blob.isWaterSplash) {
                drawCircle(
                    color = Color(0xFF7DD3FC).copy(alpha = 0.34f * alphaFrac),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f * alphaFrac),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4f * densityScale)
                )
            } else {
                // Dark organic mud splatter + secondary micro droplets
                drawCircle(
                    color = Color(0xFF4A3122).copy(alpha = 0.78f * alphaFrac),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFF6B4226).copy(alpha = 0.72f * alphaFrac),
                    radius = r * 0.58f,
                    center = Offset(cx + r * 0.48f, cy - r * 0.36f)
                )
                drawCircle(
                    color = Color(0xFF3E2723).copy(alpha = 0.68f * alphaFrac),
                    radius = r * 0.34f,
                    center = Offset(cx - r * 0.62f, cy + r * 0.42f)
                )
            }
        }
    }
}
