package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.WheelType
import kotlin.math.PI
import kotlin.math.abs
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
    val endReason: String? = null
)

class PhysicsEngine(
    val build: CustomBuild,
    val trackType: TrackType
) {
    val chassisType: ChassisType = ChassisType.fromId(build.chassisId)
    val wheelType: WheelType = WheelType.fromId(build.wheelId)
    val driveMode: DriveMode = DriveMode.fromId(build.driveModeId)
    val aeroModule: AeroModule = AeroModule.fromId(build.aeroId)
    val suspensionKit: SuspensionKit = SuspensionKit.fromId(build.suspensionKitId)
    val boostModule: BoostModule = BoostModule.fromId(build.boostModId)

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

    // Camera smooth state
    var camX = x + 3.2f
    var camY = y + 1.2f
    var camZoom = 1f

    // World entities
    val coins = mutableListOf<CoinSpawn>()
    val fuels = mutableListOf<FuelSpawn>()
    val particles = mutableListOf<Particle>()
    val popups = mutableListOf<FloatingPopup>()

    private var generatedUntilX = 0f
    private var nextCoinId = 1
    private var nextFuelId = 1
    private var nextFuelTargetX = 88f
    private var smokeCooldown = 0f

    // Controls
    var gasPressed = false
    var brakePressed = false
    var nitroPressed = false
    var paused = false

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
            coins.addAll(newCoins)
            fuels.addAll(newFuels)
            nextCoinId += newCoins.size
            nextFuelId += newFuels.size
            nextFuelTargetX = updatedFuelTarget
            generatedUntilX = targetAhead + 80f
        }
        if (coins.size > 160) coins.removeAll { it.x < x - 45f }
        if (fuels.size > 20) fuels.removeAll { it.x < x - 45f }
    }

    private fun stepPhysics(dt: Float) {
        if (crashed) {
            crashDelayTimer += dt
            vx *= (1f - 3.5f * dt).coerceAtLeast(0f)
            vy -= trackType.gravity * dt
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
            fuelRemaining = (fuelRemaining - dt * burnMultiplier).coerceAtLeast(0f)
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

        val rearTerrain = terrain.sampleAt(rearNomX)
        val frontTerrain = terrain.sampleAt(frontNomX)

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

        var totalFx = 0f
        var totalFy = -trackType.gravity * mass
        var totalTorque = 0f

        val springK = 135f * mass * suspensionKit.springScale * suspensionFactor
        val dampingK = 15.5f * mass * suspensionKit.dampingScale * suspensionFactor
        val maxSpeedMs = (chassisType.maxSpeedKmh / 3.6f) * wheelType.speedMultiplier *
            (1f + (build.engineLevel - 1) * 0.052f)
        val grip = wheelType.gripMultiplier * tiresFactor * trackType.gripMultiplier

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
            var fTan = 0f
            if (effectiveGas && isDriveWheel) {
                val speedRatio = (vTan / maxSpeedMs).coerceIn(0f, 1.25f)
                val torqueCurve = (1f - 0.60f * speedRatio).coerceAtLeast(0.20f)
                val wheelShare = if (driveMode.isAllWheelDrive) 0.72f else 1.0f
                fTan += chassisType.basePower * mass * engineFactor * grip * torqueCurve * wheelShare
            }
            if (effectiveBrake) {
                if (vTan > 0.7f) {
                    fTan -= 22f * mass * grip
                } else {
                    fTan -= 10.5f * mass * grip
                }
            }
            fTan -= vTan * 0.35f * mass

            val ftX = fTan * sample.tangentX
            val ftY = fTan * sample.tangentY
            totalFx += ftX
            totalFy += ftY
            totalTorque += rX * ftY - rY * ftX
        }

        applyWheelForces(rearGrounded, rearPenRaw, rearAnchorRX, rearAnchorRY, rearTerrain, true)
        applyWheelForces(frontGrounded, frontPenRaw, frontAnchorRX, frontAnchorRY, frontTerrain, driveMode.isAllWheelDrive)

        if (effectiveNitro) {
            val nitroThrust = 21.5f * mass * nitroPowerFactor
            totalFx += cosA * nitroThrust
            totalFy += sinA * nitroThrust
        }

        val airborne = !rearGrounded && !frontGrounded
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
                val flipBonus = 500L
                coinsCollected += flipBonus
                popups.add(
                    FloatingPopup(
                        x = x,
                        y = y + 1.5f,
                        text = if (isBackflip) "BACKFLIP +$flipBonus" else "FRONTFLIP +$flipBonus",
                        color = Color(0xFFFFC82C),
                        life = 1.35f
                    )
                )
            }
        } else {
            if (effectiveGas && rearGrounded && !frontGrounded && !driveMode.isAllWheelDrive) {
                totalTorque += 1.05f * mass
            }
            if (wasAirborne && currentAirTime >= 0.72f) {
                val airBonus = ((currentAirTime - 0.4f) * 180f).toLong().coerceAtLeast(50L)
                airTimeBonusTotal += airBonus
                coinsCollected += airBonus
                popups.add(
                    FloatingPopup(
                        x = x,
                        y = y + 1.3f,
                        text = "BIG AIR +$airBonus",
                        color = Color(0xFF00E5FF),
                        life = 1.25f
                    )
                )
            }
            currentAirTime = 0f
            airAngleAccumulator = 0f
        }
        wasAirborne = airborne

        if (!airborne && aeroModule.downforceScale > 0f) {
            totalFy -= 0.09f * aeroModule.downforceScale * vx * abs(vx) * 0.05f
        }
        totalFx -= vx * 0.14f * mass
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

        val wheelLinearSpeed = if (rearGrounded || frontGrounded) vx else if (effectiveGas) 18f else if (effectiveBrake) -12f else vx * 0.5f
        wheelRotation += (wheelLinearSpeed / wheelR) * dt

        if (x > maxDistance) {
            maxDistance = x
            while (maxDistance >= nextCheckpointMeters) {
                coinsCollected += 300L
                fuelRemaining = (fuelRemaining + fuelSecondsTotal * 0.35f).coerceAtMost(fuelSecondsTotal)
                if (!summitAwarded && nextCheckpointMeters >= trackType.summitDistanceMeters) {
                    summitAwarded = true
                    coinsCollected += 2500L
                    checkpointBannerText = "${trackType.displayName.uppercase()} SUMMIT! +2,500"
                    spawnBurst(x, y + 1.0f, Color(0xFFFFC82C), 18)
                } else {
                    checkpointBannerText = "${nextCheckpointMeters}M CHECKPOINT! +300 & +FUEL"
                    spawnBurst(x, y + 0.8f, Color(0xFF00E5FF), 14)
                }
                checkpointBannerTimer = 2.8f
                nextCheckpointMeters += 500L
            }
        }

        val pickupRadiusSq = 1.48f * 1.48f
        for (coin in coins) {
            if (!coin.collected) {
                val dx = coin.x - x
                val dy = coin.y - y
                if (dx * dx + dy * dy <= pickupRadiusSq) {
                    coin.collected = true
                    coinsCollected += coin.value
                    spawnBurst(coin.x, coin.y, Color(0xFFFFC82C), 8)
                    if (coin.value >= 100L) {
                        popups.add(FloatingPopup(coin.x, coin.y + 0.6f, "+${coin.value}", Color(0xFFFFC82C), 0.9f))
                    }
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
                    popups.add(FloatingPopup(fuel.x, fuel.y + 0.8f, "FULL FUEL!", Color(0xFF1FE074), 1.2f))
                }
            }
        }

        // Driver helmet / Roll Shield crash detection
        val headLocalX = -0.12f
        val headLocalY = chassisType.chassisHeight * 0.86f
        val headWorldX = x + headLocalX * cosA - headLocalY * sinA
        val headWorldY = y + headLocalX * sinA + headLocalY * cosA
        val headGroundY = terrain.heightAt(headWorldX)
        val tiltThreshold = if (aeroModule.rollProtection) -0.45f else 0.25f
        if (headWorldY - 0.18f <= headGroundY && cosA < tiltThreshold) {
            if (aeroModule.rollProtection && abs(vy) < 3.6f && cosA > -0.78f) {
                // Roll cage bounces the vehicle upright slightly
                vy = 2.6f
                angularVel = if (sinA > 0f) -3.4f else 3.4f
                spawnBurst(headWorldX, headWorldY, Color(0xFF00E5FF), 8)
            } else {
                crashed = true
                crashDelayTimer = 0f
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

        smokeCooldown -= dt
        if (smokeCooldown <= 0f) {
            smokeCooldown = 0.032f
            if (effectiveNitro) {
                val exX = x - cosA * (chassisType.chassisWidth * 0.48f)
                val exY = y - sinA * (chassisType.chassisWidth * 0.48f)
                particles.add(
                    Particle(
                        x = exX,
                        y = exY,
                        vx = -cosA * 7f + vx * 0.2f,
                        vy = -sinA * 7f + ((Math.random().toFloat() - 0.5f) * 1.6f),
                        radius = 0.19f,
                        life = 0.28f,
                        maxLife = 0.28f,
                        color = Color(0xFF00E5FF)
                    )
                )
            } else if (effectiveGas) {
                val exX = x - cosA * (chassisType.chassisWidth * 0.46f)
                val exY = y - sinA * (chassisType.chassisWidth * 0.46f)
                particles.add(
                    Particle(
                        x = exX,
                        y = exY,
                        vx = -cosA * 2.8f,
                        vy = 1.2f,
                        radius = 0.12f,
                        life = 0.35f,
                        maxLife = 0.35f,
                        color = Color(0xFFD0D8E8)
                    )
                )
            }
            if (rearGrounded && abs(vx) > 2.2f && (effectiveGas || effectiveBrake)) {
                particles.add(
                    Particle(
                        x = rearWheelX,
                        y = rearWheelY - wheelR * 0.75f,
                        vx = -vx * 0.35f + (Math.random().toFloat() - 0.5f) * 2f,
                        vy = 1.5f + Math.random().toFloat() * 1.8f,
                        radius = 0.10f,
                        life = 0.32f,
                        maxLife = 0.32f,
                        color = trackType.groundCap
                    )
                )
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
        if (particles.size > 120) {
            particles.subList(0, particles.size - 120).clear()
        }
    }

    fun snapshotHud(): RaceHudSnapshot {
        val speedMs = sqrt(vx * vx + vy * vy)
        val speedKmh = (speedMs * 3.6f).coerceAtMost(199f)
        val fuelFrac = (fuelRemaining / max(1f, fuelSecondsTotal)).coerceIn(0f, 1f)
        return RaceHudSnapshot(
            distanceMeters = maxDistance.toLong().coerceAtLeast(0L),
            summitTargetMeters = trackType.summitDistanceMeters,
            coinsEarned = coinsCollected,
            airTimeBonus = airTimeBonusTotal,
            flipsCount = flipsCount,
            fuelFraction = fuelFrac,
            nitroFraction = nitroCharge.coerceIn(0f, 1f),
            speedKmh = speedKmh,
            rpmFraction = (speedKmh / 120f).coerceIn(0.08f, 1f),
            isNitroActive = nitroPressed && fuelRemaining > 0f && nitroCharge > 0.03f,
            isLowFuel = fuelFrac < 0.25f,
            isPaused = paused,
            checkpointBanner = if (checkpointBannerTimer > 0f) checkpointBannerText else null,
            stuntAlert = popups.lastOrNull()?.text,
            endReason = endReason
        )
    }
}
