package com.example.data.local

import androidx.room.withTransaction
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.GadgetModule
import com.example.data.MissionType
import com.example.data.PlayerProfile
import com.example.data.RaceRun
import com.example.data.RunSummaryStats
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.UpgradePart
import com.example.data.WeeklyTournamentData
import com.example.data.WheelType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalGameRepository(
    private val db: HillRushDatabase
) {
    private val dao = db.gameDao()

    fun observeProfile(): Flow<PlayerProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    fun observeBuilds(): Flow<List<CustomBuild>> =
        dao.observeBuilds().map { list -> list.map { it.toDomain() } }

    fun observeRecentRuns(): Flow<List<RaceRun>> =
        dao.observeRecentRuns().map { list -> list.map { it.toDomain() } }

    suspend fun ensureInitialized() {
        db.withTransaction {
            val existingBuilds = dao.getBuildsOnce()
            val firstBuildId = if (existingBuilds.isEmpty()) {
                dao.insertBuild(
                    CustomBuildEntity(
                        name = "Trail Buggy",
                        chassisId = ChassisType.BUGGY.id,
                        wheelId = WheelType.ALL_TERRAIN.id,
                        driveModeId = DriveMode.RWD.id,
                        aeroId = AeroModule.NONE.id,
                        suspensionKitId = SuspensionKit.STANDARD.id,
                        boostModId = BoostModule.STOCK.id,
                        gadgetId = GadgetModule.NONE.id,
                        paintHex = ChassisType.BUGGY.defaultPaintHex
                    )
                )
            } else {
                existingBuilds.first().id
            }

            if (dao.getProfileOnce() == null) {
                dao.upsertProfile(
                    PlayerProfileEntity(
                        id = 1,
                        coins = 3500L,
                        selectedBuildId = firstBuildId
                    )
                )
            }
        }
    }

    suspend fun selectBuild(buildId: Long) {
        db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction
            dao.upsertProfile(profile.copy(selectedBuildId = buildId))
        }
    }

    suspend fun createNewBuild(name: String, template: CustomBuild): Long {
        return db.withTransaction {
            val sanitized = name.trim().take(24).ifEmpty { "Custom Rig" }
            val newId = dao.insertBuild(
                CustomBuildEntity(
                    name = sanitized,
                    chassisId = template.chassisId,
                    wheelId = template.wheelId,
                    driveModeId = template.driveModeId,
                    aeroId = template.aeroId,
                    suspensionKitId = template.suspensionKitId,
                    boostModId = template.boostModId,
                    gadgetId = template.gadgetId,
                    paintHex = template.paintHex,
                    engineLevel = 1,
                    suspensionLevel = 1,
                    tiresLevel = 1,
                    fuelTankLevel = 1,
                    nitroLevel = 1,
                    exhaustFlameHex = template.exhaustFlameHex,
                    neonGlowHex = template.neonGlowHex,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            val profile = dao.getProfileOnce()
            if (profile != null) {
                dao.upsertProfile(profile.copy(selectedBuildId = newId))
            }
            newId
        }
    }

    suspend fun deleteBuild(buildId: Long): Boolean {
        return db.withTransaction {
            val builds = dao.getBuildsOnce()
            if (builds.size <= 1) return@withTransaction false
            dao.deleteBuildById(buildId)
            val remaining = dao.getBuildsOnce()
            val profile = dao.getProfileOnce()
            if (profile != null && profile.selectedBuildId == buildId && remaining.isNotEmpty()) {
                dao.upsertProfile(profile.copy(selectedBuildId = remaining.first().id))
            }
            true
        }
    }

    suspend fun updateBuildConfiguration(build: CustomBuild) {
        db.withTransaction {
            val existing = dao.getBuildById(build.id) ?: return@withTransaction
            dao.updateBuild(
                existing.copy(
                    name = build.name.trim().take(24).ifEmpty { existing.name },
                    chassisId = build.chassisId,
                    wheelId = build.wheelId,
                    driveModeId = build.driveModeId,
                    aeroId = build.aeroId,
                    suspensionKitId = build.suspensionKitId,
                    boostModId = build.boostModId,
                    gadgetId = build.gadgetId,
                    paintHex = build.paintHex,
                    exhaustFlameHex = build.exhaustFlameHex,
                    neonGlowHex = build.neonGlowHex,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun unlockChassis(chassis: ChassisType): Boolean {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction false
            val set = parseCsv(profile.unlockedChassisCsv).toMutableSet()
            if (chassis.id in set) return@withTransaction true
            if (profile.coins < chassis.unlockCost) return@withTransaction false
            set.add(chassis.id)
            dao.upsertProfile(
                profile.copy(
                    coins = profile.coins - chassis.unlockCost,
                    unlockedChassisCsv = set.joinToString(",")
                )
            )
            true
        }
    }

    suspend fun unlockWheel(wheel: WheelType): Boolean {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction false
            val set = parseCsv(profile.unlockedWheelsCsv).toMutableSet()
            if (wheel.id in set) return@withTransaction true
            if (profile.coins < wheel.unlockCost) return@withTransaction false
            set.add(wheel.id)
            dao.upsertProfile(
                profile.copy(
                    coins = profile.coins - wheel.unlockCost,
                    unlockedWheelsCsv = set.joinToString(",")
                )
            )
            true
        }
    }

    suspend fun unlockModule(moduleKey: String, cost: Long): Boolean {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction false
            val set = parseCsv(profile.unlockedModulesCsv).toMutableSet()
            if (moduleKey in set) return@withTransaction true
            if (profile.coins < cost) return@withTransaction false
            set.add(moduleKey)
            dao.upsertProfile(
                profile.copy(
                    coins = profile.coins - cost,
                    unlockedModulesCsv = set.joinToString(",")
                )
            )
            true
        }
    }

    suspend fun selectOrUnlockTrack(track: TrackType): Boolean {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction false
            val set = parseCsv(profile.unlockedTracksCsv).toMutableSet()
            if (track.id in set) {
                dao.upsertProfile(profile.copy(selectedTrackId = track.id))
                return@withTransaction true
            }
            if (profile.coins < track.unlockCost) return@withTransaction false
            set.add(track.id)
            dao.upsertProfile(
                profile.copy(
                    coins = profile.coins - track.unlockCost,
                    unlockedTracksCsv = set.joinToString(","),
                    selectedTrackId = track.id
                )
            )
            true
        }
    }

    suspend fun upgradePart(buildId: Long, part: UpgradePart): Int? {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction null
            val build = dao.getBuildById(buildId) ?: return@withTransaction null
            val currentLvl = build.toDomain().levelOf(part)
            if (currentLvl >= 10) return@withTransaction null
            val cost = part.costForNextLevel(currentLvl)
            if (profile.coins < cost) return@withTransaction null
            val nextLvl = currentLvl + 1

            dao.upsertProfile(profile.copy(coins = profile.coins - cost))
            val updatedBuild = when (part) {
                UpgradePart.ENGINE -> build.copy(engineLevel = nextLvl)
                UpgradePart.TIRES -> build.copy(tiresLevel = nextLvl)
                UpgradePart.SUSPENSION -> build.copy(suspensionLevel = nextLvl)
                UpgradePart.FUEL_TANK -> build.copy(fuelTankLevel = nextLvl)
                UpgradePart.NITRO -> build.copy(nitroLevel = nextLvl)
            }.copy(updatedAtMillis = System.currentTimeMillis())
            dao.updateBuild(updatedBuild)
            nextLvl
        }
    }

    suspend fun recordRaceResult(
        build: CustomBuild,
        track: TrackType,
        summary: RunSummaryStats
    ) {
        db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction
            val safeDist = summary.distanceMeters.coerceAtLeast(0L)
            val baseCoins = summary.coinsEarned.coerceAtLeast(0L)

            // Win streak updates cleanly: reaching >= 500m or daily challenge advances streak (max 5); early crash (<250m) resets it
            val dailyKey = summary.dailyChallengeCompletedKey
            val dailyFirstClaim = !dailyKey.isNullOrEmpty() && dailyKey != profile.dailyCompletedKey
            val dailyBonus = if (dailyFirstClaim) summary.dailyChallengeRewardCoins.coerceAtLeast(0L) else 0L

            val duelBonus = if (summary.duelWon) summary.duelBonusCoins.coerceAtLeast(0L) else 0L
            val bossSet = parseCsv(profile.defeatedBossesCsv).toMutableSet()
            val tournamentId = summary.tournamentCompletedId
            val tournamentFirstClaim = !tournamentId.isNullOrEmpty() && bossSet.add(tournamentId)
            val tournamentBonus = if (tournamentFirstClaim) summary.tournamentRewardCoins.coerceAtLeast(0L) else 0L
            val tournamentXp = if (tournamentFirstClaim) WeeklyTournamentData.currentTournament.rewardXp else 0L

            val succeededRun = safeDist >= 500L || dailyKey != null || summary.duelWon || tournamentId != null
            val nextStreak = when {
                succeededRun -> (profile.winStreak + 1).coerceAtMost(5)
                safeDist < 250L && summary.endReason == "flipped" -> 0
                else -> profile.winStreak
            }
            val streakBonusPct = (profile.winStreak.coerceIn(0, 5) * 10L)
            val streakBonusCoins = (baseCoins * streakBonusPct) / 100L
            val totalCreditedCoins = baseCoins + streakBonusCoins + dailyBonus + duelBonus + tournamentBonus

            val gainedXp = (safeDist / 8L) +
                (summary.flipsCount.coerceAtLeast(0) * 35L) +
                (summary.cratesSmashed.coerceAtLeast(0) * 15L) +
                (summary.chestsEarned.coerceAtLeast(0) * 120L) +
                (if (dailyFirstClaim) 350L else 0L) +
                (if (summary.duelWon) 180L else 0L) +
                tournamentXp

            val bestMap = parseBestMap(profile.bestDistancesCsv).toMutableMap()
            bestMap[track.id] = maxOf(bestMap[track.id] ?: 0L, safeDist)

            val progressMap = parseBestMap(profile.missionProgressCsv).toMutableMap()
            progressMap[MissionType.DISTANCE.id] = maxOf(progressMap[MissionType.DISTANCE.id] ?: 0L, safeDist)
            progressMap[MissionType.FLIPS.id] = (progressMap[MissionType.FLIPS.id] ?: 0L) + summary.flipsCount.coerceAtLeast(0)
            progressMap[MissionType.CRATES.id] = (progressMap[MissionType.CRATES.id] ?: 0L) + summary.cratesSmashed.coerceAtLeast(0)
            progressMap[MissionType.WHEELIES.id] = (progressMap[MissionType.WHEELIES.id] ?: 0L) + summary.wheelieSeconds.coerceAtLeast(0)
            progressMap[MissionType.BOOSTS.id] = (progressMap[MissionType.BOOSTS.id] ?: 0L) + summary.boostsHit.coerceAtLeast(0)
            progressMap[MissionType.COINS.id] = (progressMap[MissionType.COINS.id] ?: 0L) + totalCreditedCoins

            val updatedProfile = profile.copy(
                coins = profile.coins + totalCreditedCoins,
                totalDistanceMeters = profile.totalDistanceMeters + safeDist,
                totalCoinsEarned = profile.totalCoinsEarned + totalCreditedCoins,
                driverXp = profile.driverXp + gainedXp,
                winStreak = nextStreak,
                chestsOpened = profile.chestsOpened + summary.chestsEarned.coerceAtLeast(0),
                dailyCompletedKey = if (dailyFirstClaim) dailyKey!! else profile.dailyCompletedKey,
                bestDistancesCsv = bestMap.entries.joinToString(",") { "${it.key}:${it.value}" },
                missionProgressCsv = progressMap.entries.joinToString(",") { "${it.key}:${it.value}" },
                defeatedBossesCsv = bossSet.joinToString(",")
            )
            dao.upsertProfile(updatedProfile)
            dao.insertRun(
                RaceRunEntity(
                    buildName = build.name,
                    chassisId = build.chassisId,
                    trackId = track.id,
                    distanceMeters = safeDist,
                    coinsCollected = totalCreditedCoins,
                    airTimeBonus = summary.airTimeBonus.coerceAtLeast(0L),
                    flipsCount = summary.flipsCount.coerceAtLeast(0),
                    endReason = summary.endReason
                )
            )
        }
    }

    suspend fun claimMissionReward(mission: MissionType): Long? {
        return db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction null
            val tierMap = parseIntMap(profile.missionTiersCsv).toMutableMap()
            val progressMap = parseBestMap(profile.missionProgressCsv).toMutableMap()
            val tier = (tierMap[mission.id] ?: 1).coerceAtLeast(1)
            val target = mission.targetForTier(tier)
            val current = progressMap[mission.id] ?: 0L
            if (current < target) return@withTransaction null

            val reward = mission.rewardForTier(tier)
            tierMap[mission.id] = tier + 1
            if (mission != MissionType.DISTANCE) {
                progressMap[mission.id] = (current - target).coerceAtLeast(0L)
            }
            dao.upsertProfile(
                profile.copy(
                    coins = profile.coins + reward,
                    totalCoinsEarned = profile.totalCoinsEarned + reward,
                    missionTiersCsv = tierMap.entries.joinToString(",") { "${it.key}:${it.value}" },
                    missionProgressCsv = progressMap.entries.joinToString(",") { "${it.key}:${it.value}" }
                )
            )
            reward
        }
    }
    suspend fun recordBossVictory(bossId: String, rewardCoins: Long, rewardXp: Long) {
        db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction
            val bossSet = parseCsv(profile.defeatedBossesCsv).toMutableSet()
            if (bossSet.add(bossId)) {
                dao.upsertProfile(
                    profile.copy(
                        coins = profile.coins + rewardCoins,
                        totalCoinsEarned = profile.totalCoinsEarned + rewardCoins,
                        driverXp = profile.driverXp + rewardXp,
                        defeatedBossesCsv = bossSet.joinToString(",")
                    )
                )
            }
        }
    }
}

private fun parseCsv(csv: String): Set<String> =
    csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

private fun parseBestMap(csv: String): Map<String, Long> =
    csv.split(',')
        .mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val key = parts[0].trim()
                val value = parts[1].trim().toLongOrNull()
                if (key.isNotEmpty() && value != null) key to value else null
            } else {
                null
            }
        }
        .toMap()

private fun parseIntMap(csv: String): Map<String, Int> =
    csv.split(',')
        .mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val key = parts[0].trim()
                val value = parts[1].trim().toIntOrNull()
                if (key.isNotEmpty() && value != null) key to value else null
            } else {
                null
            }
        }
        .toMap()

private fun PlayerProfileEntity.toDomain(): PlayerProfile = PlayerProfile(
    coins = coins,
    totalDistanceMeters = totalDistanceMeters,
    totalCoinsEarned = totalCoinsEarned,
    driverXp = driverXp,
    winStreak = winStreak,
    chestsOpened = chestsOpened,
    dailyCompletedKey = dailyCompletedKey,
    bestDistances = parseBestMap(bestDistancesCsv),
    selectedBuildId = selectedBuildId,
    selectedTrackId = selectedTrackId,
    unlockedChassis = parseCsv(unlockedChassisCsv),
    unlockedWheels = parseCsv(unlockedWheelsCsv),
    unlockedModules = parseCsv(unlockedModulesCsv),
    unlockedTracks = parseCsv(unlockedTracksCsv),
    missionTiers = parseIntMap(missionTiersCsv),
    missionProgress = parseBestMap(missionProgressCsv),
    defeatedBosses = parseCsv(defeatedBossesCsv)
)

private fun CustomBuildEntity.toDomain(): CustomBuild = CustomBuild(
    id = id,
    name = name,
    chassisId = chassisId,
    wheelId = wheelId,
    driveModeId = driveModeId,
    aeroId = aeroId,
    suspensionKitId = suspensionKitId,
    boostModId = boostModId,
    gadgetId = gadgetId,
    paintHex = paintHex,
    engineLevel = engineLevel,
    suspensionLevel = suspensionLevel,
    tiresLevel = tiresLevel,
    fuelTankLevel = fuelTankLevel,
    nitroLevel = nitroLevel,
    exhaustFlameHex = exhaustFlameHex,
    neonGlowHex = neonGlowHex,
    updatedAtMillis = updatedAtMillis
)

private fun RaceRunEntity.toDomain(): RaceRun = RaceRun(
    id = id,
    buildName = buildName,
    chassisId = chassisId,
    trackId = trackId,
    distanceMeters = distanceMeters,
    coinsCollected = coinsCollected,
    airTimeBonus = airTimeBonus,
    flipsCount = flipsCount,
    endReason = endReason,
    createdAtMillis = createdAtMillis
)
