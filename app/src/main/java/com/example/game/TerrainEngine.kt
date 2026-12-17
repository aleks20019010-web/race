package com.example.game

import com.example.data.TrackType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class TerrainSample(
    val height: Float,
    val slope: Float,
    val tangentX: Float,
    val tangentY: Float,
    val normalX: Float,
    val normalY: Float
)

data class CoinSpawn(
    val id: Int,
    val x: Float,
    val y: Float,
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

    /**
     * Generates ultra-long (10km-20km+ endless) multi-stage procedural terrain per track.
     * Difficulty and hill amplitude escalate progressively across thousands of meters.
     */
    fun heightAt(x: Float): Float {
        if (x <= 0f) {
            return if (x < -4f) (-4f - x) * 1.4f else 0f
        }
        val introBlend = (x / 18f).coerceIn(0f, 1f)
        // Smooth multi-kilometer difficulty curve up to 15,000m+
        val difficulty = 1f + (x / 1400f).coerceAtMost(1.85f)
        // Long-range macro mountain elevation wave (gives real multi-km climbs & descents)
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
        }
        return raw * introBlend
    }

    fun sampleAt(x: Float): TerrainSample {
        val h = heightAt(x)
        val eps = 0.08f
        val hPrev = heightAt(x - eps)
        val hNext = heightAt(x + eps)
        val slope = (hNext - hPrev) / (2f * eps)
        val len = sqrt(1f + slope * slope).coerceAtLeast(0.0001f)
        val tx = 1f / len
        val ty = slope / len
        val nx = -ty
        val ny = tx
        return TerrainSample(h, slope, tx, ty, nx, ny)
    }

    /**
     * Generates collectible coin arcs and fuel cans up to [toX] across ultra-long runs.
     */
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

        // Fuel cans scale smoothly across 10km-20km marathons (max spacing 130m so runs stay exciting!)
        while (fuelTarget < toX) {
            val fy = heightAt(fuelTarget) + 0.75f
            fuels.add(FuelSpawn(id = fuelId++, x = fuelTarget, y = fy))
            val spacing = (88f + (fuelId * 3.5f)).coerceAtMost(128f)
            fuelTarget += spacing
        }

        return Triple(coins, fuels, fuelTarget)
    }
}
