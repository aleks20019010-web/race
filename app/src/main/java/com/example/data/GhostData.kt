package com.example.data

data class GhostFrame(
    val tSec: Float,
    val x: Float,
    val y: Float,
    val angle: Float
)

data class GhostRunRecord(
    val trackId: String,
    val chassisId: String,
    val wheelId: String,
    val paintHex: String,
    val distanceMeters: Long,
    val frames: List<GhostFrame>
) {
    fun sampleAt(timeSec: Float): GhostFrame? {
        if (frames.isEmpty()) return null
        if (timeSec <= frames.first().tSec) return frames.first()
        if (timeSec >= frames.last().tSec) return frames.last()

        var lo = 0
        var hi = frames.lastIndex
        while (lo + 1 < hi) {
            val mid = (lo + hi) ushr 1
            if (frames[mid].tSec <= timeSec) lo = mid else hi = mid
        }
        val a = frames[lo]
        val b = frames[hi]
        val span = (b.tSec - a.tSec).coerceAtLeast(0.0001f)
        val t = ((timeSec - a.tSec) / span).coerceIn(0f, 1f)
        return GhostFrame(
            tSec = timeSec,
            x = a.x + (b.x - a.x) * t,
            y = a.y + (b.y - a.y) * t,
            angle = a.angle + (b.angle - a.angle) * t
        )
    }
}

data class TrackCalibrationResult(
    val calibratedBuild: CustomBuild,
    val changed: Boolean,
    val summaryText: String,
    val wheelLabel: String,
    val driveLabel: String,
    val suspensionLabel: String
)

object TrackCalibration {
    fun calibrateForTrack(
        track: TrackType,
        profile: PlayerProfile,
        currentBuild: CustomBuild
    ): TrackCalibrationResult {
        val wheelPriority: List<WheelType> = when (track) {
            TrackType.ARCTIC -> listOf(
                WheelType.ARCTIC_SPIKED,
                WheelType.MONSTER_KNOBBY,
                WheelType.ALL_TERRAIN,
                WheelType.GYRO_NEON,
                WheelType.SLICK
            )
            TrackType.COUNTRYSIDE, TrackType.FOREST -> listOf(
                WheelType.MONSTER_KNOBBY,
                WheelType.ALL_TERRAIN,
                WheelType.ARCTIC_SPIKED,
                WheelType.GYRO_NEON,
                WheelType.SLICK
            )
            TrackType.CANYON -> listOf(
                WheelType.MONSTER_KNOBBY,
                WheelType.ALL_TERRAIN,
                WheelType.GYRO_NEON,
                WheelType.ARCTIC_SPIKED,
                WheelType.SLICK
            )
            TrackType.VOLCANO -> listOf(
                WheelType.MONSTER_KNOBBY,
                WheelType.ALL_TERRAIN,
                WheelType.ARCTIC_SPIKED,
                WheelType.GYRO_NEON,
                WheelType.SLICK
            )
            TrackType.MOON -> listOf(
                WheelType.GYRO_NEON,
                WheelType.MONSTER_KNOBBY,
                WheelType.ALL_TERRAIN,
                WheelType.SLICK,
                WheelType.ARCTIC_SPIKED
            )
            else -> listOf(WheelType.ALL_TERRAIN, WheelType.GYRO_NEON, WheelType.MONSTER_KNOBBY)
        }

        val drivePriority: List<DriveMode> = when (track) {
            TrackType.MOON -> listOf(DriveMode.AWD, DriveMode.RWD)
            else -> listOf(DriveMode.AWD, DriveMode.RWD)
        }

        val suspPriority: List<SuspensionKit> = when (track) {
            TrackType.ARCTIC, TrackType.FOREST, TrackType.CANYON, TrackType.MOON -> listOf(
                SuspensionKit.LONG_TRAVEL,
                SuspensionKit.STANDARD,
                SuspensionKit.TRACK_STIFF
            )
            TrackType.VOLCANO -> listOf(
                SuspensionKit.TRACK_STIFF,
                SuspensionKit.LONG_TRAVEL,
                SuspensionKit.STANDARD
            )
            TrackType.COUNTRYSIDE -> listOf(
                SuspensionKit.LONG_TRAVEL,
                SuspensionKit.TRACK_STIFF,
                SuspensionKit.STANDARD
            )
            else -> listOf(SuspensionKit.LONG_TRAVEL, SuspensionKit.STANDARD, SuspensionKit.TRACK_STIFF)
        }

        val aeroPriority: List<AeroModule> = when (track) {
            TrackType.CANYON, TrackType.VOLCANO, TrackType.MOON -> listOf(
                AeroModule.REAR_WING,
                AeroModule.ROLL_SHIELD,
                AeroModule.NONE
            )
            TrackType.ARCTIC, TrackType.FOREST, TrackType.COUNTRYSIDE -> listOf(
                AeroModule.ROLL_SHIELD,
                AeroModule.REAR_WING,
                AeroModule.NONE
            )
            else -> listOf(AeroModule.REAR_WING, AeroModule.ROLL_SHIELD, AeroModule.NONE)
        }

        val boostPriority: List<BoostModule> = when (track) {
            TrackType.CANYON, TrackType.MOON -> listOf(
                BoostModule.NITRO_JET,
                BoostModule.TWIN_TURBO,
                BoostModule.STOCK
            )
            else -> listOf(
                BoostModule.TWIN_TURBO,
                BoostModule.NITRO_JET,
                BoostModule.STOCK
            )
        }

        val chosenWheel = wheelPriority.firstOrNull { it.id in profile.unlockedWheels || it.unlockCost == 0L }
            ?: WheelType.fromId(currentBuild.wheelId)
        val chosenDrive = drivePriority.firstOrNull { "drive:${it.id}" in profile.unlockedModules || it.unlockCost == 0L }
            ?: DriveMode.fromId(currentBuild.driveModeId)
        val chosenSusp = suspPriority.firstOrNull { "susp:${it.id}" in profile.unlockedModules || it.unlockCost == 0L }
            ?: SuspensionKit.fromId(currentBuild.suspensionKitId)
        val chosenAero = aeroPriority.firstOrNull { "aero:${it.id}" in profile.unlockedModules || it.unlockCost == 0L }
            ?: AeroModule.fromId(currentBuild.aeroId)
        val chosenBoost = boostPriority.firstOrNull { "boost:${it.id}" in profile.unlockedModules || it.unlockCost == 0L }
            ?: BoostModule.fromId(currentBuild.boostModId)

        val updated = currentBuild.copy(
            wheelId = chosenWheel.id,
            driveModeId = chosenDrive.id,
            suspensionKitId = chosenSusp.id,
            aeroId = chosenAero.id,
            boostModId = chosenBoost.id
        )
        val changed = updated != currentBuild
        val summary = "${track.displayName}: ${chosenWheel.displayName}, ${chosenDrive.displayName}, ${chosenSusp.displayName}"
        return TrackCalibrationResult(
            calibratedBuild = updated,
            changed = changed,
            summaryText = summary,
            wheelLabel = chosenWheel.displayName,
            driveLabel = chosenDrive.displayName,
            suspensionLabel = chosenSusp.displayName
        )
    }
}
