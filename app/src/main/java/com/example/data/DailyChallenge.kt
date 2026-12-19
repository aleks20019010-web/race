package com.example.data

import com.example.game.WeatherCondition
import kotlin.math.abs

enum class DailyModifier(
    val id: String,
    val label: String,
    val description: String,
    val gravityScale: Float,
    val gripScale: Float,
    val speedScale: Float,
    val windBoost: Float,
    val fuelBurnScale: Float,
    val forcedWeather: WeatherCondition?
) {
    LOW_GRAVITY(
        id = "low_gravity",
        label = "Низкая гравитация",
        description = "Прыжки и сальто как на Луне на любой трассе",
        gravityScale = 0.56f,
        gripScale = 0.94f,
        speedScale = 1.08f,
        windBoost = 0f,
        fuelBurnScale = 0.92f,
        forcedWeather = null
    ),
    ICE_STORM(
        id = "ice_storm",
        label = "Ледяной шторм",
        description = "Метель, сильный встречный ветер и скользкая дорога",
        gravityScale = 1.0f,
        gripScale = 0.68f,
        speedScale = 1.05f,
        windBoost = -2.2f,
        fuelBurnScale = 1.0f,
        forcedWeather = WeatherCondition.BLIZZARD
    ),
    TURBO_RUSH(
        id = "turbo_rush",
        label = "Турбо-режим",
        description = "+25% к максимальной скорости и экономный расход",
        gravityScale = 1.0f,
        gripScale = 1.06f,
        speedScale = 1.25f,
        windBoost = 0f,
        fuelBurnScale = 0.85f,
        forcedWeather = null
    ),
    GALE_FORCE(
        id = "gale_force",
        label = "Шквалистый ветер",
        description = "Ветровые порывы проверяют баланс в воздухе",
        gravityScale = 0.92f,
        gripScale = 0.90f,
        speedScale = 1.10f,
        windBoost = -3.4f,
        fuelBurnScale = 1.0f,
        forcedWeather = WeatherCondition.SANDSTORM
    ),
    MEGA_TRACTION(
        id = "mega_traction",
        label = "Экстремальный зацеп",
        description = "+35% сцепления шин для штурма крутых подъёмов",
        gravityScale = 1.05f,
        gripScale = 1.35f,
        speedScale = 1.12f,
        windBoost = 0f,
        fuelBurnScale = 0.95f,
        forcedWeather = WeatherCondition.RAIN
    )
}

data class DailyChallengeSpec(
    val dayKey: String,
    val track: TrackType,
    val modifier: DailyModifier,
    val targetMeters: Long,
    val rewardCoins: Long
)

object DailyChallengeProvider {
    fun currentEpochDay(nowMillis: Long = System.currentTimeMillis()): Long =
        (nowMillis / 86_400_000L).coerceAtLeast(1L)

    fun challengeForDay(epochDay: Long = currentEpochDay()): DailyChallengeSpec {
        val tracks = TrackType.entries
        val modifiers = DailyModifier.entries
        val track = tracks[(abs(epochDay * 7L + 3L) % tracks.size).toInt()]
        val mod = modifiers[(abs(epochDay * 11L + 5L) % modifiers.size).toInt()]
        val targetMeters = 600L + ((abs(epochDay * 13L) % 4L) * 200L)
        val rewardCoins = 2200L + ((abs(epochDay * 17L) % 4L) * 450L)
        return DailyChallengeSpec(
            dayKey = "day_$epochDay",
            track = track,
            modifier = mod,
            targetMeters = targetMeters,
            rewardCoins = rewardCoins
        )
    }
}

enum class DriverRank(
    val title: String,
    val minXp: Long
) {
    ROOKIE("Новичок", 0L),
    AMATEUR("Любитель", 500L),
    RACER("Гонщик", 1_500L),
    STUNT_PRO("Экстремал", 3_500L),
    MASTER("Мастер трасс", 7_000L),
    LEGEND("Легенда холмов", 12_500L);

    companion object {
        fun forXp(xp: Long): DriverRank =
            entries.lastOrNull { xp >= it.minXp } ?: ROOKIE

        fun nextRank(xp: Long): DriverRank? =
            entries.firstOrNull { xp < it.minXp }
    }
}
