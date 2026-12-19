package com.example.game

import com.example.data.TrackType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class SurfaceZoneType(
    val label: String,
    val gripMultiplier: Float,
    val dragMultiplier: Float
) {
    NORMAL("", 1.0f, 1.0f),
    ICE("ГОЛОЛЁД", 0.34f, 0.65f),
    MUD("ГРЯЗЬ", 0.52f, 3.10f),
    SAND("ПЕСОК", 0.64f, 2.05f),
    ASH("ПЕПЕЛ", 0.70f, 1.65f),
    BOOST_PAD("BOOST PAD", 1.15f, 0.85f)
}

enum class WeatherCondition(
    val label: String,
    val gripMultiplier: Float,
    val dragMultiplier: Float
) {
    CLEAR("ЯСНО", 1.0f, 1.0f),
    RAIN("ДОЖДЬ", 0.80f, 1.14f),
    BLIZZARD("МЕТЕЛЬ", 0.72f, 1.26f),
    SANDSTORM("ПЫЛЬНАЯ БУРЯ", 0.84f, 1.22f),
    EMBER_WIND("ПЕПЕЛЬНЫЙ ВЕТЕР", 0.87f, 1.16f),
    SOLAR_GUST("СОЛН. ВЕТЕР", 0.96f, 1.04f),
    HURRICANE("УРАГАННЫЙ ВЕТЕР", 0.65f, 1.48f)
}

data class WeatherState(
    val condition: WeatherCondition,
    val intensity: Float,
    val windForceX: Float,
    val gripMultiplier: Float,
    val dragMultiplier: Float
)

data class SurfaceZone(
    val xStart: Float,
    val xEnd: Float,
    val type: SurfaceZoneType
)

data class BridgeSpan(
    val id: Int,
    val xStart: Float,
    val xEnd: Float,
    val deckStartY: Float,
    val deckEndY: Float
) {
    fun deckYAt(x: Float): Float {
        val t = ((x - xStart) / (xEnd - xStart).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val arch = sin(t * PI.toFloat()) * 0.28f
        return deckStartY + (deckEndY - deckStartY) * t + arch
    }
}

data class StuntRamp(
    val xStart: Float,
    val xEnd: Float,
    val liftHeight: Float
) {
    fun liftAt(x: Float): Float {
        if (x < xStart || x > xEnd) return 0f
        val t = ((x - xStart) / (xEnd - xStart).coerceAtLeast(0.5f)).coerceIn(0f, 1f)
        return (t * t * 0.35f + t * 0.65f) * liftHeight
    }
}

enum class ObstacleKind {
    WOOD_CRATE,
    NITRO_BARREL,
    BARRICADE,
    BOULDER,
    TIRE_SPRING
}

data class CrateSpawn(
    val id: Int,
    val x: Float,
    val y: Float,
    val isNitroBarrel: Boolean = false,
    val kind: ObstacleKind = if (isNitroBarrel) ObstacleKind.NITRO_BARREL else ObstacleKind.WOOD_CRATE,
    var smashed: Boolean = false
)

data class TerrainSample(
    val height: Float,
    val slope: Float,
    val tangentX: Float,
    val tangentY: Float,
    val normalX: Float,
    val normalY: Float
)

enum class PowerUpType(val label: String, val durationSeconds: Float) {
    MAGNET("MAGNET", 9.0f),
    SHIELD("SHIELD", 16.0f),
    DOUBLE_COINS("2X COINS", 10.0f)
}

data class PowerUpSpawn(
    val id: Int,
    val x: Float,
    val y: Float,
    val type: PowerUpType,
    var collected: Boolean = false
)

data class CoinSpawn(
    val id: Int,
    var x: Float,
    var y: Float,
    val value: Long,
    var collected: Boolean = false
)

data class FuelSpawn(
    val id: Int,
    val x: Float,
    val y: Float,
    var collected: Boolean = false
)

class TerrainEngine(private val track: TrackType) {

    companion object {
        const val BRIDGE_PERIOD = 310f
        const val BRIDGE_OFFSET = 145f
        const val BRIDGE_LENGTH = 15f

        const val RAMP_PERIOD = 185f
        const val RAMP_OFFSET = 72f
        const val RAMP_LENGTH = 6.0f

        const val ZONE_PERIOD = 115f
        const val ZONE_OFFSET = 46f
        const val ZONE_LENGTH = 18f
    }

    /**
     * Base continuous procedural hill curve before bridges/ramps.
     */
    fun baseHillHeightAt(x: Float): Float {
        if (x <= 0f) {
            return if (x < -4f) (-4f - x) * 1.4f else 0f
        }
        val introBlend = (x / 18f).coerceIn(0f, 1f)
        val difficulty = 1f + (x / 1400f).coerceAtMost(1.85f)
        val macroMountain = sin(x * 0.0085f) * 14f + sin(x * 0.0031f) * 22f

        val raw = when (track) {
            TrackType.COUNTRYSIDE -> {
                val h1 = sin(x * 0.14f) * 2.1f
                val h2 = sin(x * 0.33f + 0.8f) * 0.95f
                val h3 = cos(x * 0.065f) * 2.6f - 2.6f
                val h4 = sin(x * 0.72f) * 0.28f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.35f
            }
            TrackType.FOREST -> {
                val h1 = sin(x * 0.15f + 0.3f) * 2.4f
                val h2 = cos(x * 0.37f) * 1.05f
                val h3 = sin(x * 0.058f) * 3.1f
                val h4 = sin(x * 0.82f) * 0.32f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.45f
            }
            TrackType.CANYON -> {
                val h1 = sin(x * 0.17f + 0.4f) * 2.65f
                val h2 = sin(x * 0.41f) * 1.25f
                val h3 = sin(x * 0.075f) * 3.1f
                val h4 = cos(x * 0.88f) * 0.36f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.55f
            }
            TrackType.ARCTIC -> {
                val h1 = sin(x * 0.12f) * 2.8f
                val h2 = cos(x * 0.28f + 1.1f) * 1.15f
                val h3 = sin(x * 0.055f) * 3.4f
                val h4 = sin(x * 0.65f) * 0.24f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.55f
            }
            TrackType.VOLCANO -> {
                val h1 = sin(x * 0.19f + 0.7f) * 2.95f
                val h2 = cos(x * 0.44f) * 1.35f
                val h3 = sin(x * 0.068f) * 3.6f
                val h4 = sin(x * 0.92f) * 0.40f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.65f
            }
            TrackType.MOON -> {
                val h1 = sin(x * 0.13f + 0.5f) * 3.1f
                val h2 = sin(x * 0.36f) * 1.45f
                val h3 = cos(x * 0.08f) * 2.4f - 2.4f
                val h4 = sin(x * 0.76f) * 0.34f
                (h1 + h2 + h3 + h4) * difficulty + macroMountain * 0.50f
            }
            else -> {
                val h1 = sin(x * 0.15f) * 2.5f
                val h2 = cos(x * 0.38f) * 1.2f
                val h3 = sin(x * 0.07f) * 2.8f
                (h1 + h2 + h3) * difficulty + macroMountain * 0.45f
            }
        }
        return raw * introBlend
    }

    fun bridgeAt(x: Float): BridgeSpan? {
        if (x < BRIDGE_OFFSET) return null
        val idx = ((x - BRIDGE_OFFSET) / BRIDGE_PERIOD).toInt()
        val bx0 = BRIDGE_OFFSET + idx * BRIDGE_PERIOD
        val bx1 = bx0 + BRIDGE_LENGTH
        if (x in bx0..bx1) {
            return BridgeSpan(
                id = idx,
                xStart = bx0,
                xEnd = bx1,
                deckStartY = baseHillHeightAt(bx0),
                deckEndY = baseHillHeightAt(bx1)
            )
        }
        return null
    }

    fun bridgesInRange(fromX: Float, toX: Float): List<BridgeSpan> {
        val result = mutableListOf<BridgeSpan>()
        val firstIdx = (((fromX - BRIDGE_OFFSET) / BRIDGE_PERIOD).toInt() - 1).coerceAtLeast(0)
        val lastIdx = ((toX - BRIDGE_OFFSET) / BRIDGE_PERIOD).toInt() + 1
        for (idx in firstIdx..lastIdx) {
            val bx0 = BRIDGE_OFFSET + idx * BRIDGE_PERIOD
            val bx1 = bx0 + BRIDGE_LENGTH
            if (bx1 >= fromX && bx0 <= toX) {
                result.add(
                    BridgeSpan(
                        id = idx,
                        xStart = bx0,
                        xEnd = bx1,
                        deckStartY = baseHillHeightAt(bx0),
                        deckEndY = baseHillHeightAt(bx1)
                    )
                )
            }
        }
        return result
    }

    fun rampAt(x: Float): StuntRamp? {
        if (x < RAMP_OFFSET) return null
        val idx = ((x - RAMP_OFFSET) / RAMP_PERIOD).toInt()
        val rx0 = RAMP_OFFSET + idx * RAMP_PERIOD
        val rx1 = rx0 + RAMP_LENGTH
        if (x in rx0..rx1 && bridgeAt(rx0) == null && bridgeAt(rx1) == null) {
            val lift = if (track == TrackType.MOON) 1.95f else 1.55f
            return StuntRamp(rx0, rx1, lift)
        }
        return null
    }

    fun rampsInRange(fromX: Float, toX: Float): List<StuntRamp> {
        val result = mutableListOf<StuntRamp>()
        val firstIdx = (((fromX - RAMP_OFFSET) / RAMP_PERIOD).toInt() - 1).coerceAtLeast(0)
        val lastIdx = ((toX - RAMP_OFFSET) / RAMP_PERIOD).toInt() + 1
        for (idx in firstIdx..lastIdx) {
            val rx0 = RAMP_OFFSET + idx * RAMP_PERIOD
            val rx1 = rx0 + RAMP_LENGTH
            if (rx1 >= fromX && rx0 <= toX && bridgeAt(rx0) == null && bridgeAt(rx1) == null) {
                val lift = if (track == TrackType.MOON) 1.95f else 1.55f
                result.add(StuntRamp(rx0, rx1, lift))
            }
        }
        return result
    }

    fun surfaceZoneAt(x: Float): SurfaceZone? {
        if (x < ZONE_OFFSET) return null
        val idx = ((x - ZONE_OFFSET) / ZONE_PERIOD).toInt()
        val zx0 = ZONE_OFFSET + idx * ZONE_PERIOD
        val len = if (idx % 3 == 2) 6.5f else ZONE_LENGTH
        val zx1 = zx0 + len
        if (x in zx0..zx1 && bridgeAt(x) == null) {
            val type = when {
                idx % 3 == 2 -> SurfaceZoneType.BOOST_PAD
                track == TrackType.ARCTIC -> SurfaceZoneType.ICE
                track == TrackType.FOREST || track == TrackType.COUNTRYSIDE -> SurfaceZoneType.MUD
                track == TrackType.CANYON -> SurfaceZoneType.SAND
                track == TrackType.VOLCANO -> if (idx % 2 == 0) SurfaceZoneType.BOOST_PAD else SurfaceZoneType.ASH
                track == TrackType.MOON -> SurfaceZoneType.BOOST_PAD
                else -> SurfaceZoneType.NORMAL
            }
            if (type != SurfaceZoneType.NORMAL) {
                return SurfaceZone(zx0, zx1, type)
            }
        }
        return null
    }

    /**
     * Matches road puddles rendered by WorldMesh3D so physics hydroplaning aligns visually.
     */
    fun puddleAt(x: Float): Float? {
        if (x < 10f) return null
        if (track != TrackType.COUNTRYSIDE && track != TrackType.FOREST && track != TrackType.ARCTIC) return null
        val idx = kotlin.math.round(x / 18f).toInt().coerceAtLeast(1)
        val px = idx * 18
        if (kotlin.math.abs(x - px) > 1.70f) return null
        val fx = px.toFloat()
        if (bridgeAt(fx) != null || surfaceZoneAt(fx) != null) return null
        if (!((px * 7) % 5 == 0 || (px * 3) % 7 == 0)) return null
        val sample = sampleAt(fx)
        return if (kotlin.math.abs(sample.normalX) < 0.22f) fx else null
    }

    fun computeWeatherState(x: Float, timeSec: Float): WeatherState {
        val biomeStorm = when (track) {
            TrackType.COUNTRYSIDE, TrackType.FOREST -> WeatherCondition.RAIN
            TrackType.ARCTIC -> WeatherCondition.BLIZZARD
            TrackType.CANYON -> WeatherCondition.SANDSTORM
            TrackType.VOLCANO -> WeatherCondition.EMBER_WIND
            TrackType.MOON -> WeatherCondition.SOLAR_GUST
            else -> WeatherCondition.SOLAR_GUST
        }
        // First ~80m stay relatively calm, then cycle smoothly across 640m weather fronts
        val cyclePos = ((x.coerceAtLeast(0f) + 40f) % 640f) / 640f
        val baseIntensity = when {
            x < 40f -> 0.12f
            cyclePos < 0.30f -> 0.15f
            cyclePos < 0.45f -> 0.15f + ((cyclePos - 0.30f) / 0.15f) * 0.80f
            cyclePos < 0.82f -> 0.95f
            else -> 0.95f - ((cyclePos - 0.82f) / 0.18f) * 0.80f
        }.coerceIn(0f, 1f)

        val activeCond = when {
            (x >= 3500f && (x.toInt() / 1000) % 2 == 1) || baseIntensity >= 0.88f -> WeatherCondition.HURRICANE
            baseIntensity >= 0.36f -> biomeStorm
            else -> WeatherCondition.CLEAR
        }
        val gustOsc = sin(timeSec * 0.85f + x * 0.015f)
        val windMag = when (activeCond) {
            WeatherCondition.CLEAR -> 0.2f * gustOsc
            WeatherCondition.RAIN -> (-1.6f + 0.9f * gustOsc) * baseIntensity
            WeatherCondition.BLIZZARD -> (-3.4f + 1.2f * gustOsc) * baseIntensity
            WeatherCondition.SANDSTORM -> (-2.9f + 1.8f * gustOsc) * baseIntensity
            WeatherCondition.EMBER_WIND -> (-2.2f + 1.4f * gustOsc) * baseIntensity
            WeatherCondition.SOLAR_GUST -> (-0.8f + 0.6f * gustOsc) * baseIntensity
            WeatherCondition.HURRICANE -> (-6.5f + 2.8f * gustOsc) * baseIntensity
        }
        val grip = 1f - (1f - activeCond.gripMultiplier) * baseIntensity
        val drag = 1f + (activeCond.dragMultiplier - 1f) * baseIntensity
        return WeatherState(
            condition = activeCond,
            intensity = baseIntensity,
            windForceX = windMag,
            gripMultiplier = grip,
            dragMultiplier = drag
        )
    }

    fun surfaceZonesInRange(fromX: Float, toX: Float): List<SurfaceZone> {
        val result = mutableListOf<SurfaceZone>()
        val firstIdx = (((fromX - ZONE_OFFSET) / ZONE_PERIOD).toInt() - 1).coerceAtLeast(0)
        val lastIdx = ((toX - ZONE_OFFSET) / ZONE_PERIOD).toInt() + 1
        for (idx in firstIdx..lastIdx) {
            val zx0 = ZONE_OFFSET + idx * ZONE_PERIOD
            val len = if (idx % 3 == 2) 6.5f else ZONE_LENGTH
            val zx1 = zx0 + len
            if (zx1 >= fromX && zx0 <= toX) {
                val zone = surfaceZoneAt(zx0 + 0.5f)
                if (zone != null) result.add(zone)
            }
        }
        return result
    }

    /**
     * Effective driving surface altitude (integrates bridges & stunt ramps).
     */
    fun heightAt(x: Float): Float {
        val bridge = bridgeAt(x)
        if (bridge != null) {
            return bridge.deckYAt(x)
        }
        val base = baseHillHeightAt(x)
        val ramp = rampAt(x)
        return if (ramp != null) base + ramp.liftAt(x) else base
    }

    /**
     * Solid ground terrain altitude underneath bridges (carves a chasm/ravine beneath bridge spans).
     */
    fun solidTerrainHeightAt(x: Float): Float {
        val bridge = bridgeAt(x)
        if (bridge != null) {
            val t = ((x - bridge.xStart) / (bridge.xEnd - bridge.xStart).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val chasmDip = sin(t * PI.toFloat()) * 4.2f
            return bridge.deckYAt(x) - chasmDip
        }
        return baseHillHeightAt(x)
    }

    fun sampleAt(x: Float): TerrainSample {
        val h = heightAt(x)
        val onRamp = rampAt(x) != null
        val slope = if (onRamp) {
            val hPrev = heightAt(x - 0.16f)
            (h - hPrev) / 0.16f
        } else {
            val eps = 0.08f
            val hPrev = heightAt(x - eps)
            val hNext = heightAt(x + eps)
            (hNext - hPrev) / (2f * eps)
        }
        val len = sqrt(1f + slope * slope).coerceAtLeast(0.0001f)
        val tx = 1f / len
        val ty = slope / len
        val nx = -ty
        val ny = tx
        return TerrainSample(h, slope, tx, ty, nx, ny)
    }

    fun generateCollectiblesChunk(
        fromX: Float,
        toX: Float,
        nextCoinIdStart: Int,
        nextFuelIdStart: Int,
        nextFuelTargetX: Float
    ): Triple<List<CoinSpawn>, List<FuelSpawn>, Float> {
        val coins = mutableListOf<CoinSpawn>()
        val fuels = mutableListOf<FuelSpawn>()
        var coinId = nextCoinIdStart
        var fuelId = nextFuelIdStart
        var fuelTarget = nextFuelTargetX

        val firstClusterX = (((fromX / 24f).toInt() + 1) * 24f).coerceAtLeast(18f)
        var cx = firstClusterX
        while (cx < toX) {
            val clusterIndex = (cx / 24f).toInt()
            val arcLift = if (clusterIndex % 3 == 0) 1.65f else 0.75f
            val coinVal = when {
                clusterIndex % 10 == 0 -> 250L
                clusterIndex % 5 == 0 -> 100L
                clusterIndex % 2 == 0 -> 25L
                else -> 10L
            }
            val count = 5
            for (i in 0 until count) {
                val xPos = cx + i * 1.45f
                val t = i.toFloat() / (count - 1).toFloat()
                val arc = sin(t * PI.toFloat()) * arcLift
                val yPos = heightAt(xPos) + 0.72f + arc
                coins.add(CoinSpawn(id = coinId++, x = xPos, y = yPos, value = coinVal))
            }
            cx += 24f
        }

        // Fuel cans scale smoothly across 10km-20km marathons
        while (fuelTarget < toX) {
            val fy = heightAt(fuelTarget) + 0.75f
            fuels.add(FuelSpawn(id = fuelId++, x = fuelTarget, y = fy))
            val spacing = (88f + (fuelId * 3.5f)).coerceAtMost(128f)
            fuelTarget += spacing
        }

        return Triple(coins, fuels, fuelTarget)
    }

    fun generateCratesChunk(
        fromX: Float,
        toX: Float,
        nextCrateIdStart: Int
    ): List<CrateSpawn> {
        val crates = mutableListOf<CrateSpawn>()
        var id = nextCrateIdStart
        val period = 54f
        val firstX = (((fromX / period).toInt() + 1) * period).coerceAtLeast(34f)
        var x = firstX
        while (x < toX) {
            if (bridgeAt(x) == null && rampAt(x) == null) {
                val kind = when (id % 6) {
                    0 -> ObstacleKind.NITRO_BARREL
                    2 -> ObstacleKind.BARRICADE
                    4 -> ObstacleKind.BOULDER
                    5 -> ObstacleKind.TIRE_SPRING
                    else -> ObstacleKind.WOOD_CRATE
                }
                val isNitro = kind == ObstacleKind.NITRO_BARREL
                val yOffset = when (kind) {
                    ObstacleKind.BARRICADE -> 0.56f
                    ObstacleKind.BOULDER -> 0.48f
                    ObstacleKind.TIRE_SPRING -> 0.28f
                    else -> 0.42f
                }
                crates.add(
                    CrateSpawn(
                        id = id++,
                        x = x,
                        y = heightAt(x) + yOffset,
                        isNitroBarrel = isNitro,
                        kind = kind
                    )
                )
            }
            x += period
        }
        return crates
    }

    fun generatePowerUpsChunk(
        fromX: Float,
        toX: Float,
        nextPowerUpIdStart: Int
    ): List<PowerUpSpawn> {
        val list = mutableListOf<PowerUpSpawn>()
        var id = nextPowerUpIdStart
        val period = 140f
        val firstX = (((fromX / period).toInt() + 1) * period).coerceAtLeast(108f)
        var x = firstX
        val types = PowerUpType.entries
        while (x < toX) {
            if (bridgeAt(x) == null) {
                val type = types[(id - 1) % types.size]
                list.add(
                    PowerUpSpawn(
                        id = id++,
                        x = x,
                        y = heightAt(x) + 1.35f,
                        type = type
                    )
                )
            }
            x += period
        }
        return list
    }
}
