package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CustomBuild
import com.example.data.RunSummaryStats
import com.example.data.TrackType
import com.example.engine3d.CameraMode
import com.example.engine3d.RaceEngineController
import com.example.engine3d.RaceGLSurfaceView
import com.example.game.RaceHudSnapshot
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

@Composable
fun RaceScreen(
    build: CustomBuild,
    trackType: TrackType,
    bestDistance: Long,
    onRaceFinished: (RunSummaryStats) -> Unit,
    onExitToGarage: () -> Unit
) {
    var runSeed by remember { mutableIntStateOf(0) }
    var hud by remember(runSeed) {
        mutableStateOf(RaceHudSnapshot(summitTargetMeters = trackType.summitDistanceMeters))
    }
    var resultReported by remember(runSeed) { mutableStateOf(false) }

    var gasDown by remember(runSeed) { mutableStateOf(false) }
    var brakeDown by remember(runSeed) { mutableStateOf(false) }
    var nitroDown by remember(runSeed) { mutableStateOf(false) }
    var pausedUi by remember(runSeed) { mutableStateOf(false) }
    var cameraMode by remember { mutableStateOf(CameraMode.STANDARD) }

    val controller = remember(build, trackType, runSeed) {
        RaceEngineController(
            build = build,
            trackType = trackType,
            bestDistance = bestDistance,
            onHudUpdate = { snapshot ->
                hud = snapshot
                if (snapshot.endReason != null && !resultReported) {
                    resultReported = true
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
                            endReason = snapshot.endReason
                        )
                    )
                }
            }
        )
    }

    LaunchedEffect(gasDown, brakeDown, nitroDown, pausedUi, cameraMode, controller) {
        controller.gasPressed = gasDown
        controller.brakePressed = brakeDown
        controller.nitroPressed = nitroDown
        controller.paused = pausedUi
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
                    onCameraClick = {
                        cameraMode = cameraMode.next()
                        controller.cameraMode = cameraMode
                    },
                    onPauseClick = {
                        if (hud.endReason == null) {
                            pausedUi = !pausedUi
                            controller.paused = pausedUi
                        }
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Active Power-Up Timers & Live Stunt Combo Strip
                val hasActivePowerUps = hud.magnetSeconds > 0 || hud.shieldSeconds > 0 || hud.doubleCoinsSeconds > 0
                val showCombo = hud.comboMultiplier > 1 || hud.comboFraction > 0.02f
                if (hasActivePowerUps || showCombo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showCombo) {
                            Surface(
                                color = AsphaltDeep.copy(alpha = 0.84f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .border(1.5.dp, SunsetOrange, RoundedCornerShape(12.dp))
                                    .testTag("combo_hud_pill")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "COMBO x${hud.comboMultiplier}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TrophyGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    LinearProgressIndicator(
                                        progress = { hud.comboFraction },
                                        color = SunsetOrange,
                                        trackColor = AsphaltCard,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                            if (hasActivePowerUps) {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                        }
                        if (hud.magnetSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "MAGNET ${hud.magnetSeconds}s",
                                accent = TrophyGold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (hud.shieldSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.Shield,
                                label = "SHIELD ${hud.shieldSeconds}s",
                                accent = TurboCyan
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (hud.doubleCoinsSeconds > 0) {
                            PowerUpHudPill(
                                icon = Icons.Rounded.MonetizationOn,
                                label = "2X COINS ${hud.doubleCoinsSeconds}s",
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
                        color = AsphaltDeep.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.border(1.5.dp, TrophyGold, RoundedCornerShape(50.dp))
                    ) {
                        Text(
                            text = hud.checkpointBanner.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = TrophyGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hud.surfaceAlert != null && hud.checkpointBanner == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val alertText = hud.surfaceAlert.orEmpty()
                    val zoneAccent = when {
                        alertText.contains("ГОЛОЛЁД") || alertText.contains("ЛУЖА") || alertText.contains("СКОЛЬЗКО") -> Color(0xFF7DD3FC)
                        alertText.contains("ГРЯЗЬ") || alertText.contains("ПЕСОК") || alertText.contains("ПЕПЕЛ") -> SunsetOrange
                        else -> TurboCyan
                    }
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.84f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.border(1.2.dp, zoneAccent, RoundedCornerShape(50.dp))
                    ) {
                        Text(
                            text = alertText,
                            style = MaterialTheme.typography.labelLarge,
                            color = zoneAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hud.stuntAlert != null && hud.checkpointBanner == null && hud.surfaceAlert == null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = AsphaltDeep.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.border(1.dp, TurboCyan, RoundedCornerShape(50.dp))
                    ) {
                        Text(
                            text = hud.stuntAlert.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = TurboCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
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
                                                endReason = "retired"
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

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                SummaryStatRow("Дистанция", "${formatNumber(hud.distanceMeters)} м", TurboCyan)
                                SummaryStatRow("Собрано монет", "+${formatNumber(hud.coinsEarned)}", TrophyGold)
                                SummaryStatRow("Макс. комбо", "x${hud.maxCombo}", SunsetOrange)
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
    accent: Color
) {
    Surface(
        color = AsphaltDeep.copy(alpha = 0.84f),
        shape = RoundedCornerShape(50.dp),
        modifier = Modifier.border(1.2.dp, accent, RoundedCornerShape(50.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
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
    onCameraClick: () -> Unit,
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
                    Text(
                        text = "${formatNumber(hud.distanceMeters)}m / ${hud.summitTargetMeters / 1000L}km",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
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

            Spacer(modifier = Modifier.width(8.dp))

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
private fun RaceBottomControls(
    hud: RaceHudSnapshot,
    brakePressed: Boolean,
    gasPressed: Boolean,
    nitroPressed: Boolean,
    onBrakeChanged: (Boolean) -> Unit,
    onGasChanged: (Boolean) -> Unit,
    onNitroChanged: (Boolean) -> Unit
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
                        hud.wheelSlipFraction > 0.32f -> "ПРОБУКСОВКА"
                        hud.weatherCondition != WeatherCondition.CLEAR -> "${hud.weatherCondition.label} ${hud.windSpeedKmh.toInt()} км/ч"
                        else -> null
                    }
                    if (slipTag != null) {
                        Text(
                            text = slipTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                hud.isSkiddingBrake -> Color(0xFF7DD3FC)
                                hud.isBoggedDown -> SunsetOrange
                                hud.wheelSlipFraction > 0.32f -> TrophyGold
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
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

        // Right: Side-by-side NITRO + GAS / TILT UP pedals for landscape thumbs
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
