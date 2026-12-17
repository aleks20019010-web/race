package com.example.data.local

import androidx.room.withTransaction
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.PlayerProfile
import com.example.data.RaceRun
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.UpgradePart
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
                    paintHex = template.paintHex,
                    engineLevel = 1,
                    suspensionLevel = 1,
                    tiresLevel = 1,
                    fuelTankLevel = 1,
                    nitroLevel = 1,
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
                    paintHex = build.paintHex,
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
        distanceMeters: Long,
        coinsEarned: Long,
        airTimeBonus: Long,
        flipsCount: Int,
        endReason: String
    ) {
        db.withTransaction {
            val profile = dao.getProfileOnce() ?: return@withTransaction
            val safeDist = distanceMeters.coerceAtLeast(0L)
            val safeCoins = coinsEarned.coerceAtLeast(0L)

            val bestMap = parseBestMap(profile.bestDistancesCsv).toMutableMap()
            bestMap[track.id] = maxOf(bestMap[track.id] ?: 0L, safeDist)

            val updatedProfile = profile.copy(
                coins = profile.coins + safeCoins,
                totalDistanceMeters = profile.totalDistanceMeters + safeDist,
                totalCoinsEarned = profile.totalCoinsEarned + safeCoins,
                bestDistancesCsv = bestMap.entries.joinToString(",") { "${it.key}:${it.value}" }
            )
            dao.upsertProfile(updatedProfile)
            dao.insertRun(
                RaceRunEntity(
                    buildName = build.name,
                    chassisId = build.chassisId,
                    trackId = track.id,
                    distanceMeters = safeDist,
                    coinsCollected = safeCoins,
                    airTimeBonus = airTimeBonus.coerceAtLeast(0L),
                    flipsCount = flipsCount.coerceAtLeast(0),
                    endReason = endReason
                )
            )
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

private fun PlayerProfileEntity.toDomain(): PlayerProfile = PlayerProfile(
    coins = coins,
    totalDistanceMeters = totalDistanceMeters,
    totalCoinsEarned = totalCoinsEarned,
    bestDistances = parseBestMap(bestDistancesCsv),
    selectedBuildId = selectedBuildId,
    selectedTrackId = selectedTrackId,
    unlockedChassis = parseCsv(unlockedChassisCsv),
    unlockedWheels = parseCsv(unlockedWheelsCsv),
    unlockedModules = parseCsv(unlockedModulesCsv),
    unlockedTracks = parseCsv(unlockedTracksCsv)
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
    paintHex = paintHex,
    engineLevel = engineLevel,
    suspensionLevel = suspensionLevel,
    tiresLevel = tiresLevel,
    fuelTankLevel = fuelTankLevel,
    nitroLevel = nitroLevel,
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
