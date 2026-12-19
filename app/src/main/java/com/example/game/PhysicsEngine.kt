package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.GadgetModule
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.WheelType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var life: Float,
    var maxLife: Float,
    var color: Color
)

data class FloatingPopup(
    var x: Float,
    var y: Float,
    var text: String,
    var color: Color,
    var life: Float,
    var maxLife: Float = 1.25f
)

data class TireTrackMark(
    val x: Float,
    val y: Float,
    val nx: Float,
    val ny: Float
)

data class DebrisPiece(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var rotX: Float,
    var rotY: Float,
    val rxVel: Float,
    val ryVel: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class RaceHudSnapshot(
    val distanceMeters: Long = 0L,
    val summitTargetMeters: Long = 10_000L,
    val coinsEarned: Long = 0L,
    val airTimeBonus: Long = 0L,
    val flipsCount: Int = 0,
    val fuelFraction: Float = 1f,
    val nitroFraction: Float = 1f,
    val speedKmh: Float = 0f,
    val rpmFraction: Float = 0f,
    val isNitroActive: Boolean = false,
    val isLowFuel: Boolean = false,
    val isPaused: Boolean = false,
    val checkpointBanner: String? = null,
    val stuntAlert: String? = null,
    val surfaceAlert: String? = null,
    val timeOfDayLabel: String = "DAY",
    val comboMultiplier: Int = 1,
    val comboFraction: Float = 0f,
    val magnetSeconds: Int = 0,
    val shieldSeconds: Int = 0,
    val doubleCoinsSeconds: Int = 0,
    val cratesSmashed: Int = 0,
    val wheelieSeconds: Int = 0,
    val boostsHit: Int = 0,
    val maxCombo: Int = 1,
    val weatherCondition: WeatherCondition = WeatherCondition.CLEAR,
    val weatherIntensity: Float = 0f,
    val windSpeedKmh: Float = 0f,
    val wheelSlipFraction: Float = 0f,
    val isSkiddingBrake: Boolean = false,
    val isBoggedDown: Boolean = false,
    val ghostDeltaMeters: Int? = null,
    val endReason: String? = null,
    val chestsEarned: Int = 0,
    val dailyTargetMeters: Long = 0L,
    val dailyGoalCompleted: Boolean = false,
    val dailyModifierLabel: String? = null,
    val gadgetId: String = GadgetModule.NONE.id,
    val gadgetCooldownFraction: Float = 0f,
    val gadgetReady: Boolean = false,
    val duelMode: Boolean = false,
    val duelRivalName: String? = null,
    val duelDeltaMeters: Int? = null,
    val duelWon: Boolean = false,
    val landingAngleDeltaDeg: Float? = null,
    val lookaheadRelHeights: List<Float> = emptyList(),
    val lookaheadZones: List<SurfaceZoneType> = emptyList()
)

data class AiRivalSpec(
    val name: String,
    val chassisType: ChassisType,
    val wheelType: WheelType,
    val paintHex: String
)

class PhysicsEngine(
    val build: CustomBuild,
    val trackType: TrackType,
    val ghostRecord: com.example.data.GhostRunRecord? = null,
    val dailyChallenge: com.example.data.DailyChallengeSpec? = null,
    val duelMode: Boolean = false
) {
    val chassisType: ChassisType = ChassisType.fromId(build.chassisId)
    val wheelType: WheelType = WheelType.fromId(build.wheelId)
    val driveMode: DriveMode = DriveMode.fromId(build.driveModeId)
    val aeroModule: AeroModule = AeroModule.fromId(build.aeroId)
    val suspensionKit: SuspensionKit = SuspensionKit.fromId(build.suspensionKitId)
    val boostModule: BoostModule = BoostModule.fromId(build.boostModId)
    val gadgetModule: GadgetModule = GadgetModule.fromId(build.gadgetId)

    val terrain = TerrainEngine(trackType)

    // Derived composite physics parameters from custom build + upgrade shop levels
    private val mass = chassisType.mass
    private val engineFactor = (1f + (build.engineLevel - 1) * 0.085f) *
        boostModule.torqueMultiplier *
        driveMode.climbTorqueMultiplier
    private val suspensionFactor = 1f + (build.suspensionLevel - 1) * 0.075f
    private val tiresFactor = 1f + (build.tiresLevel - 1) * 0.09f
    private val fuelSecondsTotal = chassisType.baseFuelSeconds * (1f + (build.fuelTankLevel - 1) * 0.12f)
    private val nitroPowerFactor = (1f + (build.nitroLevel - 1) * 0.12f) * boostModule.nitroMultiplier
    private val nitroRechargeRate = 0.075f * (1f + (build.nitroLevel - 1) * 0.10f) * boostModule.nitroMultiplier
    private val customExhaustFlameColor: Color = try {
        val clean = build.exhaustFlameHex.removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> Color(0xFF00E5FF)
        }
    } catch (_: Exception) {
        Color(0xFF00E5FF)
    }

    // Chassis rigid-body state (world X right, Y up, angle CCW radians)
    var x = 2.0f
    var y = terrain.heightAt(2.0f) + wheelType.radiusMeters + suspensionKit.travelMeters + 0.12f
    var vx = 0f
    var vy = 0f
    var angle = 0f
    var angularVel = 0f

    // Visual & suspension state
    var frontWheelX = x + chassisType.wheelBase * 0.5f
    var frontWheelY = y - 0.35f
    var rearWheelX = x - chassisType.wheelBase * 0.5f
    var rearWheelY = y - 0.35f
    var frontCompression = 0f
    var rearCompression = 0f
    var wheelRotation = 0f
    var frontGrounded = false
    var rearGrounded = false

    // Gameplay resources & combos
    var maxDistance = 0f
    var fuelRemaining = fuelSecondsTotal
    var nitroCharge = 1f
    var coinsCollected = 0L
    var airTimeBonusTotal = 0L
    var flipsCount = 0
    var comboMultiplier = 1
    var comboTimer = 0f
    var maxComboReached = 1
    var cratesSmashedCount = 0
    var boostsHitCount = 0
    var wheelieSecondsTotal = 0f
    private var wheeliePulseTimer = 0f

    // Active track power-up timers
    var magnetTimer = 0f
    var shieldTimer = 0f
    var doubleCoinsTimer = 0f

    private var currentAirTime = 0f
    private var airAngleAccumulator = 0f
    private var wasAirborne = false
    private var outOfFuelStopTimer = 0f
    private var crashDelayTimer = 0f
    var crashed = false
    private var nextCheckpointMeters = 500L
    private var summitAwarded = false
    private var checkpointBannerText: String? = null
    private var checkpointBannerTimer = 0f
    var endReason: String? = null
        private set

    // Camera smooth state & impact shake
    var camX = x + 3.2f
    var camY = y + 1.2f
    var camZoom = 1f
    var landingShake = 0f

    // Visual & surface-physics telemetry (brake glow, dirt, wheelspin, mud sinkage, weather)
    var brakeGlow = 0f
    var vehicleDirt = 0f
    var wheelSlipRatio = 0f
    var mudSinkDepth = 0f
    var isBoggedDown = false
    var isSkiddingBrake = false
    var isOnPuddle = false
    var elapsedTimeSec = 0f
    var currentWeatherState: WeatherState = terrain.computeWeatherState(x, 0f)

    // World entities
    val coins = mutableListOf<CoinSpawn>()
    val fuels = mutableListOf<FuelSpawn>()
    val crates = mutableListOf<CrateSpawn>()
    val powerUps = mutableListOf<PowerUpSpawn>()
    val particles = mutableListOf<Particle>()
    val debris = mutableListOf<DebrisPiece>()
    val popups = mutableListOf<FloatingPopup>()
    val tireTracks = mutableListOf<TireTrackMark>()
    private var lastTrackRearX = Float.NEGATIVE_INFINITY
    private var lastTrackFrontX = Float.NEGATIVE_INFINITY

    private var generatedUntilX = 0f
    private var nextCoinId = 1
    private var nextFuelId = 1
    private var nextCrateId = 1
    private var nextPowerUpId = 1
    private var nextFuelTargetX = 88f
    private var smokeCooldown = 0f
    private var boostPadTimer = 0f
    private var boostPadCooldown = 0f
    var currentSurfaceZone: SurfaceZoneType = SurfaceZoneType.NORMAL
        private set

    // Ghost rival tracking & recording
    val recordedGhostFrames = mutableListOf<com.example.data.GhostFrame>()
    private var nextGhostSampleTime = 0f
    var ghostPose: com.example.data.GhostFrame? = ghostRecord?.sampleAt(0f)
        private set

    // Collapsible old-bridge planks, gadget state, AI Duel rival, & procedural triggers
    val collapsedPlanks = HashSet<Long>()
    var chestsEarned = 0
        private set
    var dailyGoalCompleted = false
        private set
    var gadgetCooldown = 0f
        private set
    private val thrusterCooldownMax = 2.4f

    val aiRivalSpec: AiRivalSpec? = if (duelMode) {
        when (trackType) {
            TrackType.COUNTRYSIDE -> AiRivalSpec("Байкер Макс", ChassisType.BAJA, WheelType.MONSTER_KNOBBY, "#38BDF8")
            TrackType.FOREST -> AiRivalSpec("Лесник Вольф", ChassisType.QUAD, WheelType.MONSTER_KNOBBY, "#A855F7")
            TrackType.CANYON -> AiRivalSpec("Барон Дюны", ChassisType.RALLY, WheelType.ALL_TERRAIN, "#FF3B5C")
            TrackType.ARCTIC -> AiRivalSpec("Йети Кай", ChassisType.MONSTER, WheelType.ARCTIC_SPIKED, "#00E5FF")
            TrackType.VOLCANO -> AiRivalSpec("Магма Рей", ChassisType.SUPERCAR, WheelType.MONSTER_KNOBBY, "#FFC82C")
            TrackType.MOON -> AiRivalSpec("Орбита X", ChassisType.LUNAR, WheelType.GYRO_NEON, "#1FE074")
            else -> AiRivalSpec("Кибер Синт", ChassisType.SUPERCAR, WheelType.GYRO_NEON, "#00FFFF")
        }
    } else null

    var aiX = 4.5f
    var aiY = terrain.heightAt(4.5f) + 0.85f
    var aiVx = 0f
    var aiAngle = 0f
    var aiWheelRot = 0f
    var aiBoostTimer = 0f
    var aiNitroActive = false
    var duelWon = false
        private set
    @Volatile var pendingSmashAudio = 0
        private set
    @Volatile var pendingSpringAudio = 0
        private set
    @Volatile var pendingCoinAudio = 0
        private set
    @Volatile var pendingImpactHaptic = 0f
        private set

    fun consumeAudioTriggers(): Triple<Int, Int, Int> {
        val s = pendingSmashAudio
        val sp = pendingSpringAudio
        val c = pendingCoinAudio
        pendingSmashAudio = 0
        pendingSpringAudio = 0
        pendingCoinAudio = 0
        return Triple(s, sp, c)
    }

    fun consumeHapticImpact(): Float {
        val impact = pendingImpactHaptic
        pendingImpactHaptic = 0f
        return impact
    }

    fun buildGhostRunRecord(): com.example.data.GhostRunRecord {
        return com.example.data.GhostRunRecord(
            trackId = trackType.id,
            chassisId = build.chassisId,
            wheelId = build.wheelId,
            paintHex = build.paintHex,
            distanceMeters = maxDistance.toLong().coerceAtLeast(0L),
            frames = recordedGhostFrames.toList()
        )
    }

    // Controls
    var gasPressed = false
    var brakePressed = false
    var nitroPressed = false
    var paused = false

    fun triggerGadget() {
        if (paused || crashed || endReason != null) return
        if (gadgetModule != GadgetModule.THRUSTER_JUMP || gadgetCooldown > 0f) return
        gadgetCooldown = thrusterCooldownMax
        vy = max(vy, 0f) + 8.4f
        vx += 1.6f
        y += 0.08f
        landingShake = max(landingShake, 0.24f)
        pendingSpringAudio++
        pendingImpactHaptic = max(pendingImpactHaptic, 0.65f)
        spawnBurst(x, y - 0.35f, Color(0xFF00E5FF), 16)
        spawnBurst(x, y - 0.40f, Color(0xFFFF6B1A), 10)
        popups.add(FloatingPopup(x, y + 1.3f, "РЕАКТИВНЫЙ ПРЫЖОК!", Color(0xFF00E5FF), 1.0f))
    }

    init {
        ensureTerrainGeneratedAhead()
    }

    fun stepFrame(frameDtSeconds: Float) {
        if (paused || endReason != null) return
        val clampedDt = frameDtSeconds.coerceIn(0.001f, 0.045f)
        val subStepDt = 1f / 120f
        var remaining = clampedDt
        while (remaining > 0.0001f) {
            val dt = min(subStepDt, remaining)
            stepPhysics(dt)
            remaining -= dt
        }
        updateParticlesAndPopups(clampedDt)
        ensureTerrainGeneratedAhead()
    }

    private fun ensureTerrainGeneratedAhead() {
        val targetAhead = x + 120f
        if (targetAhead > generatedUntilX) {
            val (newCoins, newFuels, updatedFuelTarget) = terrain.generateCollectiblesChunk(
                fromX = generatedUntilX,
                toX = targetAhead + 80f,
                nextCoinIdStart = nextCoinId,
                nextFuelIdStart = nextFuelId,
                nextFuelTargetX = nextFuelTargetX
            )
            val newCrates = terrain.generateCratesChunk(
                fromX = generatedUntilX,
                toX = targetAhead + 80f,
                nextCrateIdStart = nextCrateId
            )
            val newPowerUps = terrain.generatePowerUpsChunk(
                fromX = generatedUntilX,
                toX = targetAhead + 80f,
                nextPowerUpIdStart = nextPowerUpId
            )
            coins.addAll(newCoins)
            fuels.addAll(newFuels)
            crates.addAll(newCrates)
            powerUps.addAll(newPowerUps)
            nextCoinId += newCoins.size
            nextFuelId += newFuels.size
            nextCrateId += newCrates.size
            nextPowerUpId += newPowerUps.size
            nextFuelTargetX = updatedFuelTarget
            generatedUntilX = targetAhead + 80f
        }
        if (coins.size > 160) coins.removeAll { it.x < x - 45f }
        if (fuels.size > 20) fuels.removeAll { it.x < x - 45f }
        if (crates.size > 30) crates.removeAll { it.x < x - 45f }
        if (powerUps.size > 20) powerUps.removeAll { it.x < x - 45f }
    }

    /**
     * Dynamic suspension-bridge plank deflection underneath the vehicle's weight.
     */
    fun bridgeSagAt(px: Float, bridge: BridgeSpan): Float {
        val span = (bridge.xEnd - bridge.xStart).coerceAtLeast(1f)
        val edgeT = ((px - bridge.xStart) / span).coerceIn(0f, 1f)
        val spanFlex = sin(edgeT * PI.toFloat())
        val vehicleOnBridge = x in (bridge.xStart - 1.5f)..(bridge.xEnd + 1.5f)
        if (!vehicleOnBridge) return 0f
        val dist = abs(px - x)
        val loadWeight = (1f - dist / 5.2f).coerceIn(0f, 1f)
        return -0.40f * spanFlex * loadWeight
    }

    private fun stepPhysics(dt: Float) {
        elapsedTimeSec += dt
        val mod = dailyChallenge?.modifier
        val effectiveGravity = trackType.gravity * (mod?.gravityScale ?: 1f)
        val baseWeather = terrain.computeWeatherState(x, elapsedTimeSec)
        val weather = if (mod != null) {
            val forcedCond = mod.forcedWeather ?: baseWeather.condition
            val intensity = if (mod.forcedWeather != null) max(baseWeather.intensity, 0.78f) else baseWeather.intensity
            baseWeather.copy(
                condition = forcedCond,
                intensity = intensity,
                windForceX = baseWeather.windForceX + mod.windBoost
            )
        } else {
            baseWeather
        }
        currentWeatherState = weather
        if (elapsedTimeSec >= nextGhostSampleTime && recordedGhostFrames.size < 4000) {
            recordedGhostFrames.add(com.example.data.GhostFrame(elapsedTimeSec, x, y, angle))
            nextGhostSampleTime = elapsedTimeSec + 0.15f
        }
        ghostPose = ghostRecord?.sampleAt(elapsedTimeSec)
        if (duelMode) {
            stepAiRival(dt)
        }

        // Rickety older bridges (odd IDs) shed planks behind the car as it crosses
        val activeBridge = terrain.bridgeAt(x)
        if (activeBridge != null && activeBridge.id % 2 == 1) {
            val planks = 14
            val span = activeBridge.xEnd - activeBridge.xStart
            val step = span / planks
            for (i in 1 until planks - 1) {
                val px = activeBridge.xStart + (i + 0.5f) * step
                if (px < x - 1.35f) {
                    val key = activeBridge.id * 100L + i
                    if (collapsedPlanks.add(key)) {
                        val py = activeBridge.deckYAt(px)
                        spawnBridgePlankFall(px, py)
                    }
                }
            }
        }

        if (crashed) {
            crashDelayTimer += dt
            vx *= (1f - 3.5f * dt).coerceAtLeast(0f)
            vy -= effectiveGravity * dt
            x += vx * dt
            y += vy * dt
            val groundHere = terrain.heightAt(x) + 0.35f
            if (y < groundHere) {
                y = groundHere
                vy = 0f
            }
            if (crashDelayTimer >= 0.75f && endReason == null) {
                endReason = "flipped"
            }
            return
        }

        val hasFuel = fuelRemaining > 0f
        val effectiveGas = gasPressed && hasFuel
        val effectiveBrake = brakePressed
        val effectiveNitro = nitroPressed && hasFuel && nitroCharge > 0.03f

        if (hasFuel) {
            val burnMultiplier = when {
                effectiveNitro -> 1.45f
                effectiveGas -> 1.12f
                else -> 0.40f
            }
            fuelRemaining = (fuelRemaining - dt * burnMultiplier * (mod?.fuelBurnScale ?: 1f)).coerceAtLeast(0f)
        }

        if (effectiveNitro) {
            nitroCharge = (nitroCharge - dt * 0.40f).coerceAtLeast(0f)
        } else {
            nitroCharge = (nitroCharge + dt * nitroRechargeRate).coerceAtMost(1f)
        }

        val cosA = cos(angle)
        val sinA = sin(angle)
        val halfWB = chassisType.wheelBase * 0.5f
        val wheelR = wheelType.radiusMeters
        val restLen = suspensionKit.travelMeters
        val maxTravel = restLen + 0.14f

        val anchorLocalY = -0.06f
        val rearAnchorRX = (-halfWB) * cosA - anchorLocalY * sinA
        val rearAnchorRY = (-halfWB) * sinA + anchorLocalY * cosA
        val frontAnchorRX = (halfWB) * cosA - anchorLocalY * sinA
        val frontAnchorRY = (halfWB) * sinA + anchorLocalY * cosA

        val rearAnchorX = x + rearAnchorRX
        val rearAnchorY = y + rearAnchorRY
        val frontAnchorX = x + frontAnchorRX
        val frontAnchorY = y + frontAnchorRY

        val downX = sinA
        val downY = -cosA

        val rearNomX = rearAnchorX + downX * restLen
        val rearNomY = rearAnchorY + downY * restLen
        val frontNomX = frontAnchorX + downX * restLen
        val frontNomY = frontAnchorY + downY * restLen

        if (boostPadTimer > 0f) boostPadTimer = (boostPadTimer - dt).coerceAtLeast(0f)
        if (boostPadCooldown > 0f) boostPadCooldown = (boostPadCooldown - dt).coerceAtLeast(0f)
        if (gadgetCooldown > 0f) gadgetCooldown = (gadgetCooldown - dt).coerceAtLeast(0f)
        if (landingShake > 0f) landingShake = (landingShake - dt * 2.8f).coerceAtLeast(0f)
        if (magnetTimer > 0f) magnetTimer = (magnetTimer - dt).coerceAtLeast(0f)
        if (shieldTimer > 0f) shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        if (doubleCoinsTimer > 0f) doubleCoinsTimer = (doubleCoinsTimer - dt).coerceAtLeast(0f)
        if (comboTimer > 0f) {
            comboTimer = (comboTimer - dt).coerceAtLeast(0f)
            if (comboTimer <= 0f) comboMultiplier = 1
        }

        val rearTerrainRaw = terrain.sampleAt(rearNomX)
        val frontTerrainRaw = terrain.sampleAt(frontNomX)
        val rearBridge = terrain.bridgeAt(rearNomX)
        val frontBridge = terrain.bridgeAt(frontNomX)
        val rearSag = if (rearBridge != null) bridgeSagAt(rearNomX, rearBridge) else 0f
        val frontSag = if (frontBridge != null) bridgeSagAt(frontNomX, frontBridge) else 0f

        val rearTerrain = rearTerrainRaw.copy(height = rearTerrainRaw.height + rearSag)
        val frontTerrain = frontTerrainRaw.copy(height = frontTerrainRaw.height + frontSag)

        val rearGroundContactY = rearTerrain.height + wheelR
        val frontGroundContactY = frontTerrain.height + wheelR

        val rearPenRaw = rearGroundContactY - rearNomY
        val frontPenRaw = frontGroundContactY - frontNomY

        rearGrounded = rearPenRaw > 0f
        frontGrounded = frontPenRaw > 0f

        rearCompression = if (rearGrounded) (rearPenRaw / maxTravel).coerceIn(0f, 1f) else 0f
        frontCompression = if (frontGrounded) (frontPenRaw / maxTravel).coerceIn(0f, 1f) else 0f

        rearWheelX = rearNomX
        rearWheelY = if (rearGrounded) rearGroundContactY else rearNomY
        frontWheelX = frontNomX
        frontWheelY = if (frontGrounded) frontGroundContactY else frontNomY

        // Detect active road surface zone (Ice, Mud, Sand, Ash, or Boost Pad) & Puddles
        val anyGrounded = rearGrounded || frontGrounded
        val activeZone = if (anyGrounded) {
            terrain.surfaceZoneAt(x)?.type ?: SurfaceZoneType.NORMAL
        } else {
            SurfaceZoneType.NORMAL
        }
        val onPuddle = anyGrounded && terrain.puddleAt(x) != null
        isOnPuddle = onPuddle
        currentSurfaceZone = activeZone
        if (activeZone == SurfaceZoneType.BOOST_PAD && boostPadCooldown <= 0f) {
            boostPadTimer = 1.05f
            boostPadCooldown = 1.8f
            boostsHitCount++
            spawnBurst(x, y - 0.1f, Color(0xFF00E5FF), 10)
        }

        // Mud & soft sand wheel sinkage
        val knobbyFactor = if (wheelType == WheelType.MONSTER_KNOBBY) 0.52f else if (wheelType == WheelType.SLICK) 1.35f else 1.0f
        val targetSink = when (activeZone) {
            SurfaceZoneType.MUD -> 0.14f * knobbyFactor
            SurfaceZoneType.SAND -> 0.08f * knobbyFactor
            SurfaceZoneType.ASH -> 0.045f * knobbyFactor
            else -> 0f
        }.coerceIn(0f, 0.18f)
        mudSinkDepth += (targetSink - mudSinkDepth) * (1f - kotlin.math.exp(-7f * dt))

        var totalFx = 0f
        var totalFy = -effectiveGravity * mass
        var totalTorque = 0f

        val springK = 135f * mass * suspensionKit.springScale * suspensionFactor
        val dampingK = 15.5f * mass * suspensionKit.dampingScale * suspensionFactor
        val maxSpeedMs = (chassisType.maxSpeedKmh / 3.6f) * wheelType.speedMultiplier *
            (1f + (build.engineLevel - 1) * 0.052f) * (mod?.speedScale ?: 1f)

        val tireCompat = computeTireSurfaceCompat(activeZone, weather, onPuddle)
        val puddleGrip = when {
            onPuddle && abs(vx) > 6.5f -> 0.62f
            onPuddle -> 0.78f
            else -> 1.0f
        }
        val effectiveGripRatio = (
            wheelType.gripMultiplier *
                tiresFactor *
                trackType.gripMultiplier *
                activeZone.gripMultiplier *
                weather.gripMultiplier *
                puddleGrip *
                tireCompat *
                (mod?.gripScale ?: 1f)
            ).coerceIn(0.18f, 1.85f)
        val grip = effectiveGripRatio

        var frameSlipAccum = 0f
        var frameSlipSamples = 0
        var frameSkidBrake = false

        fun applyWheelForces(
            grounded: Boolean,
            pen: Float,
            rX: Float,
            rY: Float,
            sample: TerrainSample,
            isDriveWheel: Boolean
        ) {
            if (!grounded) return
            val clampedPen = pen.coerceIn(0f, 0.74f)
            val vAnchorX = vx - angularVel * rY
            val vAnchorY = vy + angularVel * rX
            val vNormal = vAnchorX * sample.normalX + vAnchorY * sample.normalY

            val fn = (springK * clampedPen - dampingK * vNormal).coerceAtLeast(0f)
            val fNormX = fn * sample.normalX
            val fNormY = fn * sample.normalY

            totalFx += fNormX
            totalFy += fNormY
            totalTorque += rX * fNormY - rY * fNormX

            val vTan = vAnchorX * sample.tangentX + vAnchorY * sample.tangentY
            val normalLoadScale = (fn / (mass * 4.5f)).coerceIn(0.32f, 1.55f)
            val wheelTractionLimit = chassisType.basePower * mass * engineFactor * 1.28f * effectiveGripRatio * (0.45f + 0.55f * normalLoadScale)

            var fTan = 0f
            var localSlip = 0f
            if (effectiveGas && isDriveWheel) {
                val speedRatio = (vTan / maxSpeedMs).coerceIn(0f, 1.25f)
                val torqueCurve = (1f - 0.60f * speedRatio).coerceAtLeast(0.20f)
                val wheelShare = if (driveMode.isAllWheelDrive) 0.72f else 1.0f
                val dryGripBonus = effectiveGripRatio.coerceAtLeast(1.0f)
                val requestedDrive = chassisType.basePower * mass * engineFactor * dryGripBonus * torqueCurve * wheelShare

                // Traction ceiling: if surface grip cannot hold torque, wheels spin out (пробуксовка)
                if (requestedDrive > wheelTractionLimit) {
                    val overRatio = ((requestedDrive - wheelTractionLimit) / requestedDrive).coerceIn(0f, 1f)
                    val kineticRetention = when {
                        activeZone == SurfaceZoneType.ICE && wheelType != WheelType.ARCTIC_SPIKED -> 0.64f
                        activeZone == SurfaceZoneType.MUD && wheelType != WheelType.MONSTER_KNOBBY -> 0.68f
                        else -> 0.80f
                    }
                    fTan += wheelTractionLimit * kineticRetention
                    localSlip = (0.28f + overRatio * 0.85f).coerceIn(0f, 1f)
                } else {
                    fTan += requestedDrive
                    if (activeZone == SurfaceZoneType.MUD || activeZone == SurfaceZoneType.ICE || activeZone == SurfaceZoneType.SAND) {
                        localSlip = ((requestedDrive / wheelTractionLimit) * 0.35f).coerceIn(0f, 0.45f)
                    }
                }
            }
            if (effectiveBrake) {
                val dryBrakeBonus = effectiveGripRatio.coerceAtLeast(1.0f)
                val requestedBrake = (if (vTan > 0.7f) 21f else 10.5f) * mass * dryBrakeBonus
                val brakeTractionLimit = 19.5f * mass * effectiveGripRatio * (0.45f + 0.55f * normalLoadScale)
                val lowGripBrakeSurface = activeZone == SurfaceZoneType.ICE ||
                    onPuddle ||
                    weather.condition == WeatherCondition.RAIN ||
                    weather.condition == WeatherCondition.BLIZZARD
                if (vTan > 2.0f && lowGripBrakeSurface && requestedBrake > brakeTractionLimit) {
                    // Wheels lock up and vehicle slides / skids (юзом) with reduced kinetic braking
                    fTan -= brakeTractionLimit * 0.52f
                    localSlip = -0.90f
                    frameSkidBrake = true
                } else {
                    fTan -= requestedBrake.coerceAtMost(brakeTractionLimit * 1.15f)
                }
            }
            fTan -= vTan * 0.35f * mass

            if (localSlip != 0f) {
                frameSlipAccum += localSlip
                frameSlipSamples++
            }

            val ftX = fTan * sample.tangentX
            val ftY = fTan * sample.tangentY
            totalFx += ftX
            totalFy += ftY
            totalTorque += rX * ftY - rY * ftX
        }

        applyWheelForces(rearGrounded, rearPenRaw, rearAnchorRX, rearAnchorRY, rearTerrain, true)
        applyWheelForces(frontGrounded, frontPenRaw, frontAnchorRX, frontAnchorRY, frontTerrain, driveMode.isAllWheelDrive)

        val targetSlip = if (frameSlipSamples > 0) (frameSlipAccum / frameSlipSamples).coerceIn(-1f, 1f) else 0f
        wheelSlipRatio += (targetSlip - wheelSlipRatio) * (1f - kotlin.math.exp(-12f * dt))
        isSkiddingBrake = frameSkidBrake

        if (effectiveNitro || boostPadTimer > 0f) {
            val nitroThrust = if (effectiveNitro) 21.5f * mass * nitroPowerFactor else 18.0f * mass
            totalFx += cosA * nitroThrust
            totalFy += sinA * nitroThrust
        }

        val airborne = !rearGrounded && !frontGrounded
        // Ground-tethered jump glide / rotor cushion for wheeled planes & helicopters:
        // Never exceeds 34% of gravity and fades to zero above maxLiftAltitudeMeters so vehicles stay ground-bound.
        if (airborne && chassisType.airLiftMaxRatio > 0f && (effectiveGas || effectiveNitro) && vx > 1.5f) {
            val altitudeAboveGround = (y - terrain.heightAt(x)).coerceAtLeast(0f)
            val altFade = (1f - altitudeAboveGround / chassisType.maxLiftAltitudeMeters.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
            val speedFactor = (abs(vx) / 22f).coerceIn(0.25f, 1f)
            totalFy += effectiveGravity * mass * chassisType.airLiftMaxRatio * altFade * speedFactor
        }
        // Volcanic thermal ember updrafts & weather gusts mid-air
        if (airborne && weather.condition == WeatherCondition.EMBER_WIND) {
            totalFy += 0.55f * weather.intensity * mass
        }
        if (airborne) {
            val airControlTorque = 6.8f * mass * wheelType.airAgilityMultiplier * aeroModule.airControlBoost
            if (effectiveGas) {
                totalTorque += airControlTorque
            }
            if (effectiveBrake) {
                totalTorque -= airControlTorque
            }
            currentAirTime += dt
            airAngleAccumulator += angularVel * dt
            if (abs(airAngleAccumulator) >= (2f * PI.toFloat() * 0.88f)) {
                val isBackflip = airAngleAccumulator > 0f
                airAngleAccumulator = 0f
                flipsCount++
                triggerStunt(
                    baseCoins = 500L,
                    label = if (isBackflip) "BACKFLIP" else "FRONTFLIP",
                    color = Color(0xFFFFC82C),
                    popupY = y + 1.5f
                )
            }
            wheeliePulseTimer = 0f
        } else {
            if (rearGrounded && !frontGrounded && vx > 3.5f) {
                wheelieSecondsTotal += dt
                wheeliePulseTimer += dt
                if (wheeliePulseTimer >= 0.85f) {
                    wheeliePulseTimer = 0f
                    registerSilentCombo(85L)
                }
            } else {
                wheeliePulseTimer = 0f
            }
            if (effectiveGas && rearGrounded && !frontGrounded && !driveMode.isAllWheelDrive) {
                totalTorque += 1.05f * mass
            }
            if (wasAirborne && (currentAirTime >= 0.35f || vy < -7.2f)) {
                spawnBurst(rearWheelX, rearWheelY - wheelR * 0.7f, trackType.groundCap, 6)
                spawnBurst(frontWheelX, frontWheelY - wheelR * 0.7f, trackType.groundCap, 6)
                // Metallic undercarriage sparks, camera shake, & tactile haptic bump on hard landings
                if (vy < -6.8f || currentAirTime >= 0.65f) {
                    landingShake = (abs(vy) / 14f).coerceIn(0.18f, 0.75f)
                    pendingImpactHaptic = max(pendingImpactHaptic, landingShake)
                    spawnBurst(x, y - 0.15f, Color(0xFFFFD166), 8)
                    spawnBurst(x + 0.25f, y - 0.15f, Color(0xFFFF6B1A), 6)
                }
            }
            if (wasAirborne && currentAirTime >= 0.4f) {
                val lookSample = terrain.sampleAt(x)
                val slopeRad = atan2(lookSample.slope, 1f)
                var diff = angle - slopeRad
                while (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
                while (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
                val landDeg = abs(diff * (180f / PI.toFloat()))
                if (landDeg < 20f) {
                    val isBoostDrone = gadgetModule == GadgetModule.BOOST_DRONE
                    nitroCharge = (nitroCharge + (if (isBoostDrone) 0.45f else 0.30f)).coerceAtMost(1f)
                    triggerStunt(150L, if (isBoostDrone) "БОУСТ-ДРОН • ИДЕАЛЬНО" else "ИДЕАЛЬНОЕ ПРИЗЕМЛЕНИЕ", Color(0xFF00E5FF), y + 1.4f)
                }
            }
            if (wasAirborne && currentAirTime >= 0.72f) {
                val baseAir = ((currentAirTime - 0.4f) * 180f).toLong().coerceAtLeast(50L)
                airTimeBonusTotal += baseAir * comboMultiplier * (if (doubleCoinsTimer > 0f) 2L else 1L)
                triggerStunt(baseAir, "BIG AIR", Color(0xFF00E5FF), y + 1.3f)
            }
            currentAirTime = 0f
            airAngleAccumulator = 0f
        }
        wasAirborne = airborne

        // Record persistent 3D tire tread marks on ground
        if (rearGrounded && abs(rearWheelX - lastTrackRearX) >= 0.55f) {
            lastTrackRearX = rearWheelX
            tireTracks.add(TireTrackMark(rearWheelX, rearTerrain.height, rearTerrain.normalX, rearTerrain.normalY))
        }
        if (frontGrounded && abs(frontWheelX - lastTrackFrontX) >= 0.55f) {
            lastTrackFrontX = frontWheelX
            tireTracks.add(TireTrackMark(frontWheelX, frontTerrain.height, frontTerrain.normalX, frontTerrain.normalY))
        }
        if (tireTracks.size > 140) {
            tireTracks.subList(0, tireTracks.size - 140).clear()
        }

        if (!airborne && aeroModule.downforceScale > 0f) {
            totalFy -= 0.09f * aeroModule.downforceScale * vx * abs(vx) * 0.05f
        }
        val surfaceDrag = if (anyGrounded) activeZone.dragMultiplier else 1.0f
        val mudTirePenalty = when (wheelType) {
            WheelType.MONSTER_KNOBBY -> 0.44f
            WheelType.ARCTIC_SPIKED -> 0.85f
            WheelType.SLICK -> 1.68f
            else -> 1.0f
        }
        val awdBogRelief = if (driveMode.isAllWheelDrive) 0.68f else 1.0f
        val puddleSplashDrag = if (onPuddle && abs(vx) > 4f) 1.55f * mass else 0f
        val viscousBogDrag = when {
            !anyGrounded -> 0f
            activeZone == SurfaceZoneType.MUD -> (1.15f + abs(vx) * 0.62f) * mudTirePenalty * awdBogRelief * mass
            activeZone == SurfaceZoneType.SAND -> (0.55f + abs(vx) * 0.28f) * mudTirePenalty * awdBogRelief * mass
            activeZone == SurfaceZoneType.ASH -> (0.35f + abs(vx) * 0.16f) * mass
            else -> 0f
        }
        isBoggedDown = anyGrounded && (activeZone == SurfaceZoneType.MUD || activeZone == SurfaceZoneType.SAND) &&
            abs(vx) < 4.8f && effectiveGas

        // Weather aerodynamic headwind / tailwind
        val relWindVx = vx - weather.windForceX
        val airAeroScale = if (airborne) 0.085f else 0.048f
        totalFx -= vx * 0.14f * surfaceDrag * mass
        totalFx -= viscousBogDrag * kotlin.math.sign(vx)
        totalFx -= puddleSplashDrag * kotlin.math.sign(vx)
        totalFx -= relWindVx * airAeroScale * weather.dragMultiplier * mass
        totalFx += weather.windForceX * (if (airborne) 0.45f else 0.18f) * mass
        totalFy -= vy * 0.18f * mass

        val angDamping = (if (airborne) 2.2f else 6.8f) * mass
        totalTorque -= angularVel * angDamping

        val inertia = 0.68f * mass * (chassisType.wheelBase / 2.0f)
        vx += (totalFx / mass) * dt
        vy += (totalFy / mass) * dt
        angularVel += (totalTorque / inertia) * dt
        angularVel = angularVel.coerceIn(-9.5f, 9.5f)

        x += vx * dt
        y += vy * dt
        angle += angularVel * dt

        val centerGroundY = terrain.heightAt(x) + 0.34f
        if (y < centerGroundY) {
            y = centerGroundY
            if (vy < 0f) vy = -vy * 0.12f
        }
        if (x < -1.5f) {
            x = -1.5f
            if (vx < 0f) vx = 0f
        }

        val wheelLinearSpeed = when {
            !anyGrounded -> if (effectiveGas) 18f else if (effectiveBrake) -12f else vx * 0.5f
            wheelSlipRatio > 0.05f -> vx + wheelSlipRatio * 14.5f
            wheelSlipRatio < -0.15f -> vx * (1f + wheelSlipRatio).coerceIn(0f, 1f)
            else -> vx
        }
        wheelRotation += (wheelLinearSpeed / wheelR) * dt

        if (x > maxDistance) {
            maxDistance = x
            if (dailyChallenge != null && !dailyGoalCompleted && maxDistance >= dailyChallenge.targetMeters) {
                dailyGoalCompleted = true
                popups.add(FloatingPopup(x, y + 1.8f, "ИСПЫТАНИЕ ДНЯ!", Color(0xFFFFC82C), 1.6f))
                spawnBurst(x, y + 1.2f, Color(0xFFFFC82C), 18)
            }
            while (maxDistance >= nextCheckpointMeters) {
                chestsEarned++
                val chestCoins = 450L + ((nextCheckpointMeters / 500L) % 4L) * 120L
                coinsCollected += 300L + chestCoins
                fuelRemaining = (fuelRemaining + fuelSecondsTotal * 0.35f).coerceAtMost(fuelSecondsTotal)
                nitroCharge = (nitroCharge + 0.25f).coerceAtMost(1f)
                if (!summitAwarded && nextCheckpointMeters >= trackType.summitDistanceMeters) {
                    summitAwarded = true
                    coinsCollected += 2500L
                    checkpointBannerText = "${trackType.displayName.uppercase()} SUMMIT! +${2800L + chestCoins}"
                    spawnBurst(x, y + 1.0f, Color(0xFFFFC82C), 20)
                } else {
                    checkpointBannerText = "${nextCheckpointMeters}M CHECKPOINT! +${300L + chestCoins} & СУНДУК"
                    spawnBurst(x, y + 0.8f, Color(0xFF00E5FF), 16)
                }
                checkpointBannerTimer = 2.8f
                nextCheckpointMeters += 500L
            }
        }

        val coinMult = if (doubleCoinsTimer > 0f) 2L else 1L
        val pickupRadiusSq = 1.52f * 1.52f
        val magnetRadiusSq = when {
            magnetTimer > 0f -> 9.5f * 9.5f
            gadgetModule == GadgetModule.MAGNET_COIL || gadgetModule == GadgetModule.LOOT_DRONE -> 12.0f * 12.0f
            else -> 0f
        }
        val pullSpeed = if (magnetTimer > 0f) 22f else 15f
        for (coin in coins) {
            if (!coin.collected) {
                val dx = x - coin.x
                val dy = y - coin.y
                val distSq = dx * dx + dy * dy
                if (magnetRadiusSq > 0f && distSq <= magnetRadiusSq) {
                    val dist = sqrt(distSq).coerceAtLeast(0.001f)
                    val pull = (pullSpeed * dt).coerceAtMost(dist)
                    if (dist <= pull) {
                        coin.x = x
                        coin.y = y
                    } else {
                        coin.x += (dx / dist) * pull
                        coin.y += (dy / dist) * pull
                    }
                }
                val ndx = coin.x - x
                val ndy = coin.y - y
                if (ndx * ndx + ndy * ndy <= pickupRadiusSq) {
                    coin.collected = true
                    val earned = coin.value * coinMult
                    coinsCollected += earned
                    pendingCoinAudio++
                    spawnBurst(coin.x, coin.y, Color(0xFFFFC82C), 8)
                }
            }
        }
        for (fuel in fuels) {
            if (!fuel.collected) {
                val dx = fuel.x - x
                val dy = fuel.y - y
                if (dx * dx + dy * dy <= (1.65f * 1.65f)) {
                    fuel.collected = true
                    fuelRemaining = fuelSecondsTotal
                    spawnBurst(fuel.x, fuel.y, Color(0xFF1FE074), 12)
                }
            }
        }
        for (powerUp in powerUps) {
            if (!powerUp.collected) {
                val dx = powerUp.x - x
                val dy = powerUp.y - y
                if (dx * dx + dy * dy <= (1.75f * 1.75f)) {
                    powerUp.collected = true
                    boostsHitCount++
                    when (powerUp.type) {
                        PowerUpType.MAGNET -> {
                            magnetTimer = powerUp.type.durationSeconds
                            spawnBurst(powerUp.x, powerUp.y, Color(0xFFFFC82C), 14)
                        }
                        PowerUpType.SHIELD -> {
                            shieldTimer = powerUp.type.durationSeconds
                            spawnBurst(powerUp.x, powerUp.y, Color(0xFF00E5FF), 14)
                        }
                        PowerUpType.DOUBLE_COINS -> {
                            doubleCoinsTimer = powerUp.type.durationSeconds
                            spawnBurst(powerUp.x, powerUp.y, Color(0xFF1FE074), 14)
                        }
                    }
                }
            }
        }
        val hasRam = gadgetModule == GadgetModule.HEAVY_RAM
        val crateHitHalfX = (chassisType.chassisWidth * 0.52f).coerceAtLeast(1.38f) + (if (hasRam) 0.30f else 0f)
        val crateHitHalfY = (chassisType.chassisHeight * 0.92f).coerceAtLeast(1.18f)
        for (crate in crates) {
            if (!crate.smashed) {
                val dx = crate.x - x
                val dy = crate.y - y
                if (abs(dx) < crateHitHalfX && abs(dy) < crateHitHalfY) {
                    crate.smashed = true
                    cratesSmashedCount++
                    if (hasRam && crate.kind != ObstacleKind.TIRE_SPRING) {
                        coinsCollected += 60L
                    }
                    when (crate.kind) {
                        ObstacleKind.NITRO_BARREL -> {
                            vx *= if (hasRam) 1.02f else 0.95f
                            landingShake = max(landingShake, 0.28f)
                            boostsHitCount++
                            nitroCharge = (nitroCharge + 0.35f).coerceAtMost(1f)
                            pendingSmashAudio++
                            spawnBurst(crate.x, crate.y, Color(0xFF00E5FF), 14)
                            spawnCrateDebris(crate.x, crate.y, isNitroBarrel = true)
                            registerSilentCombo(100L)
                        }
                        ObstacleKind.BARRICADE -> {
                            vx *= if (hasRam) 1.02f else if (effectiveNitro) 0.97f else 0.89f
                            landingShake = max(landingShake, 0.36f)
                            pendingSmashAudio++
                            spawnBurst(crate.x, crate.y, if (hasRam) Color(0xFFFFD166) else Color(0xFFFF6B1A), 16)
                            spawnCrateDebris(crate.x, crate.y, isNitroBarrel = false)
                            registerSilentCombo(if (hasRam) 140L else 80L)
                        }
                        ObstacleKind.BOULDER -> {
                            vx *= if (hasRam) 1.01f else if (effectiveNitro) 0.94f else 0.85f
                            if (!hasRam) vy = max(vy, 2.2f)
                            landingShake = max(landingShake, 0.44f)
                            pendingSmashAudio++
                            spawnBurst(crate.x, crate.y, if (hasRam) Color(0xFFFFD166) else trackType.groundCap, 16)
                            spawnRockDebris(crate.x, crate.y)
                            registerSilentCombo(if (hasRam) 180L else 120L)
                        }
                        ObstacleKind.TIRE_SPRING -> {
                            vy = max(vy, 8.6f)
                            vx = max(vx + 3.2f, 9.5f)
                            landingShake = max(landingShake, 0.25f)
                            boostsHitCount++
                            pendingSpringAudio++
                            spawnBurst(crate.x, crate.y, Color(0xFFFFC82C), 14)
                            registerSilentCombo(90L)
                        }
                        ObstacleKind.WOOD_CRATE -> {
                            vx *= if (hasRam) 1.02f else 0.93f
                            landingShake = max(landingShake, 0.28f)
                            pendingSmashAudio++
                            spawnBurst(crate.x, crate.y, if (hasRam) Color(0xFFFFD166) else Color(0xFFD97706), 14)
                            spawnCrateDebris(crate.x, crate.y, isNitroBarrel = false)
                            registerSilentCombo(if (hasRam) 110L else 50L)
                        }
                    }
                }
            }
        }

        // Driver helmet / Flip Shield / Roll Shield crash detection
        val headLocalX = if (chassisType == ChassisType.BUS) 0f else -0.12f
        val headLocalY = if (chassisType == ChassisType.BUS) {
            chassisType.chassisHeight * 0.92f
        } else {
            chassisType.chassisHeight * 0.86f
        }
        val headWorldX = x + headLocalX * cosA - headLocalY * sinA
        val headWorldY = y + headLocalX * sinA + headLocalY * cosA
        val headGroundY = terrain.heightAt(headWorldX)
        val tiltThreshold = if (aeroModule.rollProtection) -0.45f else 0.25f
        if (headWorldY - 0.18f <= headGroundY && cosA < tiltThreshold) {
            if (shieldTimer > 0f) {
                shieldTimer = 0f
                y = max(y, headGroundY + 0.95f)
                vy = 5.4f
                angularVel = if (sinA > 0f) -5.5f else 5.5f
                landingShake = 0.45f
                pendingImpactHaptic = 0.95f
                spawnBurst(headWorldX, headWorldY, Color(0xFF00E5FF), 18)
                popups.add(FloatingPopup(x, y + 1.4f, "SHIELD SAVED!", Color(0xFF00E5FF), 1.4f))
            } else if (aeroModule.rollProtection && abs(vy) < 3.6f && cosA > -0.78f) {
                // Roll cage bounces the vehicle upright slightly
                vy = 2.6f
                angularVel = if (sinA > 0f) -3.4f else 3.4f
                pendingImpactHaptic = max(pendingImpactHaptic, 0.45f)
                spawnBurst(headWorldX, headWorldY, Color(0xFF00E5FF), 8)
            } else {
                crashed = true
                crashDelayTimer = 0f
                pendingImpactHaptic = 1.0f
                spawnBurst(headWorldX, headWorldY, Color(0xFFFF3B5C), 16)
                popups.add(FloatingPopup(x, y + 1.4f, "DRIVER DOWN!", Color(0xFFFF3B5C), 1.4f))
            }
        }

        if (!hasFuel && abs(vx) < 0.45f && abs(vy) < 0.45f && !airborne) {
            outOfFuelStopTimer += dt
            if (outOfFuelStopTimer >= 1.15f && endReason == null) {
                endReason = "out_of_fuel"
            }
        } else {
            outOfFuelStopTimer = 0f
        }

        val isHardBraking = effectiveBrake && abs(vx) > 2.2f
        if (isHardBraking) {
            brakeGlow = (brakeGlow + dt * 2.4f).coerceAtMost(1f)
        } else {
            brakeGlow = (brakeGlow - dt * 1.15f).coerceAtLeast(0f)
        }
        if ((rearGrounded || frontGrounded) && (abs(vx) > 2.0f || abs(wheelSlipRatio) > 0.25f)) {
            val dirtGainRate = when {
                activeZone == SurfaceZoneType.MUD -> 0.16f + abs(wheelSlipRatio) * 0.10f
                activeZone == SurfaceZoneType.SAND -> 0.09f + abs(wheelSlipRatio) * 0.06f
                activeZone == SurfaceZoneType.ASH -> 0.07f
                activeZone == SurfaceZoneType.ICE -> 0.03f
                onPuddle -> -0.08f // water puddle washes some mud off!
                weather.condition == WeatherCondition.SANDSTORM -> 0.045f * weather.intensity
                weather.condition == WeatherCondition.RAIN -> -0.025f * weather.intensity
                trackType == TrackType.CANYON || trackType == TrackType.VOLCANO -> 0.025f
                else -> 0.015f
            }
            vehicleDirt = (vehicleDirt + dirtGainRate * dt * (abs(vx) / 14f + abs(wheelSlipRatio)).coerceIn(0.4f, 1.8f)).coerceIn(0f, 0.88f)
        }

        smokeCooldown -= dt
        if (smokeCooldown <= 0f) {
            smokeCooldown = 0.032f
            val exX = x - cosA * (chassisType.chassisWidth * 0.48f)
            val exY = y - sinA * (chassisType.chassisWidth * 0.48f)
            if (effectiveNitro) {
                particles.add(
                    Particle(
                        x = exX,
                        y = exY,
                        vx = -cosA * 7.5f + vx * 0.2f,
                        vy = -sinA * 7.5f + ((Math.random().toFloat() - 0.5f) * 1.6f),
                        radius = 0.21f,
                        life = 0.30f,
                        maxLife = 0.30f,
                        color = customExhaustFlameColor
                    )
                )
            } else if (effectiveGas) {
                val isBackfire = Math.random() < 0.14 && abs(vx) > 9f
                particles.add(
                    Particle(
                        x = exX,
                        y = exY,
                        vx = -cosA * (if (isBackfire) 5.5f else 2.8f),
                        vy = if (isBackfire) 0.4f else 1.25f,
                        radius = if (isBackfire) 0.16f else 0.13f,
                        life = if (isBackfire) 0.18f else 0.38f,
                        maxLife = if (isBackfire) 0.18f else 0.38f,
                        color = if (isBackfire) Color(0xFFFF6B1A) else Color(0xFFCBD5E1)
                    )
                )
            } else if (isHardBraking && Math.random() < 0.65) {
                repeat(2) {
                    particles.add(
                        Particle(
                            x = if (frontGrounded) frontWheelX else rearWheelX,
                            y = (if (frontGrounded) frontWheelY else rearWheelY) - wheelR * 0.5f,
                            vx = -vx * 0.30f + (Math.random().toFloat() - 0.5f) * 3.8f,
                            vy = 1.8f + Math.random().toFloat() * 2.8f,
                            radius = 0.085f,
                            life = 0.26f,
                            maxLife = 0.26f,
                            color = if (Math.random() < 0.5) Color(0xFFFFF59D) else Color(0xFFFF9E00)
                        )
                    )
                }
            }
            val spinningSpray = abs(wheelSlipRatio) > 0.22f
            val onWaterPuddle = onPuddle && abs(vx) > 2.5f
            if ((rearGrounded || frontGrounded) && ((abs(vx) > 2.0f && (effectiveGas || effectiveBrake)) || spinningSpray || onWaterPuddle)) {
                val isSkidSmoke = isSkiddingBrake || (effectiveBrake && abs(vx) > 4.5f) || (effectiveGas && activeZone != SurfaceZoneType.NORMAL)
                val sprayColor = when {
                    onWaterPuddle -> if (Math.random() < 0.45) Color(0xFFE0F2FE) else Color(0xFF38BDF8)
                    activeZone == SurfaceZoneType.ICE || trackType == TrackType.ARCTIC -> if (Math.random() < 0.5) Color(0xFFF8FAFC) else Color(0xFFBAE6FD)
                    activeZone == SurfaceZoneType.MUD -> Color(0xFF5C4033)
                    activeZone == SurfaceZoneType.SAND -> Color(0xFFE06D3B)
                    activeZone == SurfaceZoneType.ASH -> Color(0xFF57534E)
                    isSkidSmoke -> Color(0xFFCBD5E1)
                    else -> trackType.groundCap
                }
                val wheelSrcX = if (rearGrounded) rearWheelX else frontWheelX
                val wheelSrcY = (if (rearGrounded) rearWheelY else frontWheelY) - wheelR * 0.72f
                val sprayCount = when {
                    onWaterPuddle -> 4
                    spinningSpray || activeZone == SurfaceZoneType.ICE -> 3
                    else -> 1
                }
                repeat(sprayCount) { i ->
                    val waterLift = if (onWaterPuddle) (1.2f + (i % 3) * 0.85f) else 0f
                    particles.add(
                        Particle(
                            x = wheelSrcX + (if (onWaterPuddle && i % 2 == 1) 0.35f else 0f),
                            y = wheelSrcY,
                            vx = -vx * (if (onWaterPuddle) 0.18f else 0.35f) - abs(wheelSlipRatio) * 4.5f + (Math.random().toFloat() - 0.5f) * 3.0f,
                            vy = 2.0f + waterLift + abs(wheelSlipRatio) * 2.8f + Math.random().toFloat() * 2.2f,
                            radius = if (onWaterPuddle) 0.15f else if (spinningSpray || isSkidSmoke) 0.17f else 0.10f,
                            life = if (onWaterPuddle) 0.42f else if (isSkidSmoke) 0.44f else 0.32f,
                            maxLife = if (onWaterPuddle) 0.42f else if (isSkidSmoke) 0.44f else 0.32f,
                            color = sprayColor
                        )
                    )
                }
                // High-speed gravel / wheelspin sparks
                if (spinningSpray && activeZone != SurfaceZoneType.MUD && !onWaterPuddle && Math.random() < 0.45) {
                    particles.add(
                        Particle(
                            x = wheelSrcX,
                            y = wheelSrcY + 0.08f,
                            vx = -vx * 0.25f + (Math.random().toFloat() - 0.5f) * 4.2f,
                            vy = 2.4f + Math.random().toFloat() * 2.4f,
                            radius = 0.075f,
                            life = 0.20f,
                            maxLife = 0.20f,
                            color = Color(0xFFFFD166)
                        )
                    )
                }
            }
        }

        val targetCamX = x + 3.4f + (vx * 0.16f).coerceIn(-1.2f, 4.5f)
        val targetCamY = y + 1.15f + (vy * 0.08f).coerceIn(-1.0f, 2.5f)
        val speedNorm = (sqrt(vx * vx + vy * vy) / 30f).coerceIn(0f, 1f)
        val targetZoom = (1.0f - speedNorm * 0.18f).coerceIn(0.76f, 1.0f)

        val camLerp = (1f - kotlin.math.exp(-6.5f * dt))
        camX += (targetCamX - camX) * camLerp
        camY += (targetCamY - camY) * camLerp
        camZoom += (targetZoom - camZoom) * (1f - kotlin.math.exp(-3.0f * dt))
    }

    private fun stepAiRival(dt: Float) {
        val spec = aiRivalSpec ?: return
        val sample = terrain.sampleAt(aiX)
        val zone = terrain.surfaceZoneAt(aiX)?.type ?: SurfaceZoneType.NORMAL
        if (zone == SurfaceZoneType.BOOST_PAD && aiBoostTimer <= 0f) {
            aiBoostTimer = 1.25f
        }
        if (aiBoostTimer > 0f) {
            aiBoostTimer = (aiBoostTimer - dt).coerceAtLeast(0f)
        }
        aiNitroActive = aiBoostTimer > 0f

        val basePace = 14.5f + trackType.ordinal * 0.85f + (elapsedTimeSec * 0.04f).coerceAtMost(3.0f)
        val gap = x - aiX
        val rubberBand = when {
            gap > 14f -> ((gap - 14f) * 0.20f).coerceIn(0f, 5.5f)
            gap < -18f -> -2.2f
            else -> 0f
        }
        val slopePenalty = (sample.slope * 5.2f).coerceIn(-3.0f, 4.5f)
        val surfaceFactor = when (zone) {
            SurfaceZoneType.MUD -> 0.78f
            SurfaceZoneType.ICE -> 0.86f
            SurfaceZoneType.BOOST_PAD -> 1.28f
            else -> if (aiNitroActive) 1.22f else 1.0f
        }
        val launchFactor = (elapsedTimeSec / 1.1f).coerceIn(0.25f, 1f)
        val targetSpeed = ((basePace + rubberBand - slopePenalty) * surfaceFactor * launchFactor).coerceIn(6.5f, 24.5f)

        aiVx += (targetSpeed - aiVx) * (2.6f * dt).coerceAtMost(1f)
        aiX += aiVx * dt

        val groundY = terrain.heightAt(aiX) + spec.wheelType.radiusMeters + 0.34f
        val targetAngle = atan2(sample.slope, 1f).coerceIn(-0.65f, 0.65f)
        aiAngle += (targetAngle - aiAngle) * (8f * dt).coerceAtMost(1f)
        aiY += (groundY - aiY) * (14f * dt).coerceAtMost(1f)
        aiWheelRot += (aiVx / spec.wheelType.radiusMeters) * dt

        if (!duelWon && maxDistance >= 450f && x > aiX) {
            duelWon = true
            popups.add(FloatingPopup(x, y + 1.6f, "ПОБЕДА В ДУЭЛИ! +850", Color(0xFFFFC82C), 1.6f))
            spawnBurst(x, y + 1.1f, Color(0xFFFFC82C), 18)
        }
    }

    private fun registerSilentCombo(baseCoins: Long) {
        comboMultiplier = if (comboTimer > 0f) (comboMultiplier + 1).coerceAtMost(5) else 1
        comboTimer = 4.2f
        if (comboMultiplier > maxComboReached) maxComboReached = comboMultiplier
        val doubleMult = if (doubleCoinsTimer > 0f) 2L else 1L
        coinsCollected += baseCoins * comboMultiplier * doubleMult
    }

    private fun triggerStunt(baseCoins: Long, label: String, color: Color, popupY: Float) {
        comboMultiplier = if (comboTimer > 0f) (comboMultiplier + 1).coerceAtMost(5) else 1
        comboTimer = 4.2f
        if (comboMultiplier > maxComboReached) maxComboReached = comboMultiplier
        val doubleMult = if (doubleCoinsTimer > 0f) 2L else 1L
        val bonus = baseCoins * comboMultiplier * doubleMult
        coinsCollected += bonus
        val suffix = buildString {
            if (comboMultiplier > 1) append(" x$comboMultiplier")
            if (doubleMult > 1L) append(" (2X)")
        }
        popups.add(FloatingPopup(x, popupY, "$label +$bonus$suffix", color, 0.95f))
    }

    private fun spawnCrateDebris(bx: Float, by: Float, isNitroBarrel: Boolean) {
        val primary = if (isNitroBarrel) Color(0xFF0F172A) else Color(0xFFB45309)
        val secondary = if (isNitroBarrel) Color(0xFF00E5FF) else Color(0xFF78350F)
        repeat(8) { i ->
            val dir = if (i % 2 == 0) 1f else -1f
            val spdX = vx * 0.45f + dir * (2.5f + (i % 4) * 1.4f)
            val spdY = 3.2f + (i % 3) * 1.8f
            val spdZ = ((i % 5) - 2) * 1.45f
            debris.add(
                DebrisPiece(
                    x = bx + ((i % 3) - 1) * 0.22f,
                    y = by + (i % 2) * 0.25f,
                    z = ((i % 3) - 1) * 0.18f,
                    vx = spdX,
                    vy = spdY,
                    vz = spdZ,
                    rotX = i * 35f,
                    rotY = i * 50f,
                    rxVel = 240f + i * 55f,
                    ryVel = 190f + i * 45f,
                    sx = if (isNitroBarrel) 0.26f else 0.42f,
                    sy = if (isNitroBarrel) 0.22f else 0.14f,
                    sz = if (isNitroBarrel) 0.26f else 0.22f,
                    color = if (i % 3 == 0) secondary else primary,
                    life = 1.45f,
                    maxLife = 1.45f
                )
            )
        }
        if (debris.size > 48) {
            debris.subList(0, debris.size - 48).clear()
        }
    }

    private fun spawnRockDebris(bx: Float, by: Float) {
        val rockMain = if (trackType == TrackType.ARCTIC) Color(0xFF00E5FF) else Color(0xFF0F172A)
        val rockSub = Color(0xFF78350F)
        repeat(8) { i ->
            val dir = if (i % 2 == 0) 1f else -1f
            debris.add(
                DebrisPiece(
                    x = bx + ((i % 3) - 1) * 0.24f,
                    y = by + (i % 2) * 0.22f,
                    z = ((i % 3) - 1) * 0.22f,
                    vx = vx * 0.35f + dir * (2.2f + (i % 4) * 1.2f),
                    vy = 3.8f + (i % 3) * 1.6f,
                    vz = ((i % 5) - 2) * 1.35f,
                    rotX = i * 40f,
                    rotY = i * 60f,
                    rxVel = 220f + i * 45f,
                    ryVel = 180f + i * 40f,
                    sx = 0.28f,
                    sy = 0.24f,
                    sz = 0.28f,
                    color = if (i % 3 == 0) rockMain else rockSub,
                    life = 1.45f,
                    maxLife = 1.45f
                )
            )
        }
        if (debris.size > 48) {
            debris.subList(0, debris.size - 48).clear()
        }
    }

    private fun spawnBridgePlankFall(px: Float, py: Float) {
        repeat(3) { i ->
            debris.add(
                DebrisPiece(
                    x = px + (i - 1) * 0.14f,
                    y = py - 0.10f,
                    z = (i - 1) * 0.65f,
                    vx = -0.8f + (i - 1) * 0.5f,
                    vy = -1.6f - i * 0.6f,
                    vz = (i - 1) * 0.35f,
                    rotX = i * 25f,
                    rotY = 0f,
                    rxVel = 120f + i * 45f,
                    ryVel = 60f,
                    sx = 0.42f,
                    sy = 0.14f,
                    sz = 0.22f,
                    color = Color(0xFF78350F),
                    life = 1.25f,
                    maxLife = 1.25f
                )
            )
        }
        if (debris.size > 48) {
            debris.subList(0, debris.size - 48).clear()
        }
    }

    private fun spawnBurst(bx: Float, by: Float, color: Color, count: Int) {
        repeat(count) { i ->
            val a = (i.toFloat() / count.toFloat()) * 2f * PI.toFloat()
            val spd = 2.5f + Math.random().toFloat() * 3.5f
            particles.add(
                Particle(
                    x = bx,
                    y = by,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd + 1.5f,
                    radius = 0.11f,
                    life = 0.42f,
                    maxLife = 0.42f,
                    color = color
                )
            )
        }
    }

    private fun updateParticlesAndPopups(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy -= trackType.gravity * 0.45f * dt
            }
        }
        val dIter = debris.iterator()
        while (dIter.hasNext()) {
            val d = dIter.next()
            d.life -= dt
            if (d.life <= 0f) {
                dIter.remove()
            } else {
                d.x += d.vx * dt
                d.y += d.vy * dt
                d.z += d.vz * dt
                d.vy -= trackType.gravity * dt
                d.rotX += d.rxVel * dt
                d.rotY += d.ryVel * dt
                val floorY = terrain.heightAt(d.x) + d.sy * 0.5f
                if (d.y < floorY) {
                    d.y = floorY
                    d.vy = abs(d.vy) * 0.42f
                    d.vx *= 0.72f
                    d.vz *= 0.72f
                }
            }
        }
        val popIter = popups.iterator()
        while (popIter.hasNext()) {
            val pop = popIter.next()
            pop.life -= dt
            if (pop.life <= 0f) {
                popIter.remove()
            } else {
                pop.y += 1.4f * dt
            }
        }
        if (checkpointBannerTimer > 0f) {
            checkpointBannerTimer = (checkpointBannerTimer - dt).coerceAtLeast(0f)
        }
        if (particles.size > 165) {
            particles.subList(0, particles.size - 165).clear()
        }
    }

    fun computeDayNightState(): Triple<Float, Float, String> {
        if (trackType == TrackType.MOON) {
            val cycle = ((x.coerceAtLeast(0f) % 2400f) / 2400f)
            val eclipse = if (cycle in 0.55f..0.85f) {
                sin(((cycle - 0.55f) / 0.30f) * PI.toFloat()).coerceIn(0f, 1f)
            } else 0f
            return Triple(eclipse * 0.85f, 0f, if (eclipse > 0.35f) "ECLIPSE" else "ORBIT")
        }
        val cycle = ((x.coerceAtLeast(0f) % 2400f) / 2400f)
        val nightFactor = when {
            cycle < 0.38f -> 0f
            cycle < 0.55f -> ((cycle - 0.38f) / 0.17f).coerceIn(0f, 1f)
            cycle < 0.86f -> 1f
            else -> (1f - (cycle - 0.86f) / 0.14f).coerceIn(0f, 1f)
        }
        val sunsetFactor = when {
            cycle in 0.33f..0.60f -> sin(((cycle - 0.33f) / 0.27f) * PI.toFloat()).coerceIn(0f, 1f)
            cycle >= 0.84f -> sin(((cycle - 0.84f) / 0.16f) * PI.toFloat()).coerceIn(0f, 1f) * 0.75f
            else -> 0f
        }
        val label = when {
            nightFactor > 0.62f -> "NIGHT"
            sunsetFactor > 0.38f && cycle < 0.70f -> "SUNSET"
            sunsetFactor > 0.35f -> "DAWN"
            else -> "DAY"
        }
        return Triple(nightFactor, sunsetFactor, label)
    }

    private fun computeTireSurfaceCompat(
        zone: SurfaceZoneType,
        weather: WeatherState,
        onPuddle: Boolean
    ): Float {
        val zoneFactor = when (zone) {
            SurfaceZoneType.ICE -> when (wheelType) {
                WheelType.ARCTIC_SPIKED -> 1.78f
                WheelType.MONSTER_KNOBBY -> 1.14f
                WheelType.GYRO_NEON -> 1.04f
                WheelType.SLICK -> 0.58f
                WheelType.ALL_TERRAIN -> 0.95f
            }
            SurfaceZoneType.MUD -> when (wheelType) {
                WheelType.MONSTER_KNOBBY -> 1.65f
                WheelType.ARCTIC_SPIKED -> 1.15f
                WheelType.ALL_TERRAIN -> 1.02f
                WheelType.GYRO_NEON -> 0.92f
                WheelType.SLICK -> 0.54f
            }
            SurfaceZoneType.SAND, SurfaceZoneType.ASH -> when (wheelType) {
                WheelType.MONSTER_KNOBBY -> 1.42f
                WheelType.ALL_TERRAIN -> 1.12f
                WheelType.ARCTIC_SPIKED -> 1.05f
                WheelType.GYRO_NEON -> 0.95f
                WheelType.SLICK -> 0.68f
            }
            SurfaceZoneType.BOOST_PAD -> if (wheelType == WheelType.SLICK) 1.12f else 1.0f
            SurfaceZoneType.NORMAL -> 1.0f
        }
        val wetFactor = if (onPuddle || weather.condition == WeatherCondition.RAIN) {
            when (wheelType) {
                WheelType.ALL_TERRAIN -> 1.08f
                WheelType.SLICK -> 0.74f
                else -> 1.0f
            }
        } else 1.0f
        return zoneFactor * wetFactor
    }

    fun snapshotHud(): RaceHudSnapshot {
        val speedMs = sqrt(vx * vx + vy * vy)
        val speedKmh = (speedMs * 3.6f).coerceAtMost(199f)
        val fuelFrac = (fuelRemaining / max(1f, fuelSecondsTotal)).coerceIn(0f, 1f)
        val (_, _, todLabel) = computeDayNightState()
        val slipAbs = abs(wheelSlipRatio).coerceIn(0f, 1f)
        val rpmBoost = if (wheelSlipRatio > 0.1f) wheelSlipRatio * 0.55f else 0f
        val alertText = when {
            isOnPuddle && speedMs > 5f -> "ЛУЖА • СНОС!"
            currentSurfaceZone == SurfaceZoneType.ICE && isSkiddingBrake -> "ГОЛОЛЁД • ЮЗ!"
            currentSurfaceZone == SurfaceZoneType.ICE && wheelSlipRatio > 0.25f -> "ГОЛОЛЁД • БУКСУЕТ!"
            currentSurfaceZone == SurfaceZoneType.MUD && isBoggedDown -> "ГРЯЗЬ • ВЯЗНЕТ!"
            currentSurfaceZone == SurfaceZoneType.MUD && wheelSlipRatio > 0.25f -> "ГРЯЗЬ • ПРОБУКСОВКА!"
            currentSurfaceZone != SurfaceZoneType.NORMAL -> currentSurfaceZone.label
            isSkiddingBrake -> "СКОЛЬЗКО • ЮЗ!"
            else -> null
        }
        val airborne = !rearGrounded && !frontGrounded
        val landingDeltaDeg = if (airborne) {
            val lookSample = terrain.sampleAt(x + (vx * 0.25f).coerceIn(0f, 6f))
            val slopeRad = atan2(lookSample.slope, 1f)
            var diff = angle - slopeRad
            while (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
            while (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
            diff * (180f / PI.toFloat())
        } else {
            null
        }
        val baseH = terrain.heightAt(x)
        val lookHeights = ArrayList<Float>(17)
        val lookZones = ArrayList<SurfaceZoneType>(17)
        for (i in 0..16) {
            val lx = x + i * 4f
            lookHeights.add(terrain.heightAt(lx) - baseH)
            lookZones.add(terrain.surfaceZoneAt(lx)?.type ?: SurfaceZoneType.NORMAL)
        }
        val effectiveDuelWon = duelWon || (duelMode && maxDistance >= 200f && x > aiX)
        return RaceHudSnapshot(
            distanceMeters = maxDistance.toLong().coerceAtLeast(0L),
            summitTargetMeters = trackType.summitDistanceMeters,
            coinsEarned = coinsCollected,
            airTimeBonus = airTimeBonusTotal,
            flipsCount = flipsCount,
            fuelFraction = fuelFrac,
            nitroFraction = nitroCharge.coerceIn(0f, 1f),
            speedKmh = speedKmh,
            rpmFraction = ((speedKmh / 120f) + rpmBoost).coerceIn(0.08f, 1f),
            isNitroActive = (nitroPressed && fuelRemaining > 0f && nitroCharge > 0.03f) || boostPadTimer > 0f,
            isLowFuel = fuelFrac < 0.25f,
            isPaused = paused,
            checkpointBanner = if (checkpointBannerTimer > 0f) checkpointBannerText else null,
            stuntAlert = popups.lastOrNull()?.text,
            surfaceAlert = alertText,
            timeOfDayLabel = todLabel,
            comboMultiplier = comboMultiplier,
            comboFraction = (comboTimer / 4.2f).coerceIn(0f, 1f),
            magnetSeconds = if (magnetTimer > 0f) kotlin.math.ceil(magnetTimer).toInt() else 0,
            shieldSeconds = if (shieldTimer > 0f) kotlin.math.ceil(shieldTimer).toInt() else 0,
            doubleCoinsSeconds = if (doubleCoinsTimer > 0f) kotlin.math.ceil(doubleCoinsTimer).toInt() else 0,
            cratesSmashed = cratesSmashedCount,
            wheelieSeconds = wheelieSecondsTotal.toInt(),
            boostsHit = boostsHitCount,
            maxCombo = maxComboReached,
            weatherCondition = currentWeatherState.condition,
            weatherIntensity = currentWeatherState.intensity,
            windSpeedKmh = currentWeatherState.windForceX * 3.6f,
            wheelSlipFraction = slipAbs,
            isSkiddingBrake = isSkiddingBrake,
            isBoggedDown = isBoggedDown,
            ghostDeltaMeters = ghostPose?.let { (x - it.x).toInt() },
            endReason = endReason,
            chestsEarned = chestsEarned,
            dailyTargetMeters = dailyChallenge?.targetMeters ?: 0L,
            dailyGoalCompleted = dailyGoalCompleted,
            dailyModifierLabel = dailyChallenge?.modifier?.label,
            gadgetId = gadgetModule.id,
            gadgetCooldownFraction = (gadgetCooldown / thrusterCooldownMax).coerceIn(0f, 1f),
            gadgetReady = gadgetModule == GadgetModule.THRUSTER_JUMP && gadgetCooldown <= 0f,
            duelMode = duelMode,
            duelRivalName = aiRivalSpec?.name,
            duelDeltaMeters = if (duelMode) (x - aiX).toInt() else null,
            duelWon = effectiveDuelWon,
            landingAngleDeltaDeg = landingDeltaDeg,
            lookaheadRelHeights = lookHeights,
            lookaheadZones = lookZones
        )
    }
}
