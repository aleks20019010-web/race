package com.example

import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DailyChallengeProvider
import com.example.data.DailyChallengeSpec
import com.example.data.DailyModifier
import com.example.data.DriveMode
import com.example.data.BossCampaignData
import com.example.data.DriverRank
import com.example.data.EffectColorPalette
import com.example.data.GadgetModule
import com.example.data.GhostFrame
import com.example.data.GhostRunRecord
import com.example.data.MissionType
import com.example.data.PlayerProfile
import com.example.data.SuspensionKit
import com.example.data.TrackCalibration
import com.example.data.TrackType
import com.example.data.WeeklyTournamentData
import com.example.data.WheelType
import com.example.data.computeVehicleStats
import com.example.game.CoinSpawn
import com.example.game.CrateSpawn
import com.example.game.ObstacleKind
import com.example.game.PhysicsEngine
import com.example.game.PowerUpSpawn
import com.example.game.PowerUpType
import com.example.game.TerrainEngine
import com.example.game.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsAndTerrainTest {

    @Test
    fun allSixTracksGenerateUltraLongTerrainUpTo20Km() {
        assertEquals(7, TrackType.entries.size)
        for (track in TrackType.entries) {
            assertTrue(track.summitDistanceMeters in 10_000L..20_000L)
            val terrain = TerrainEngine(track)
            val h0 = terrain.heightAt(0f)
            assertEquals(0f, h0, 0.001f)

            for (x in 0..20_000 step 250) {
                val sample = terrain.sampleAt(x.toFloat())
                assertFalse("NaN height at $x on ${track.id}", sample.height.isNaN())
                assertFalse("NaN normalY at $x on ${track.id}", sample.normalY.isNaN())
                assertTrue("Expected positive normalY at $x on ${track.id}", sample.normalY > 0f)
            }

            val (coinsEarly, fuelsEarly, nextFuel1) = terrain.generateCollectiblesChunk(0f, 300f, 1, 1, 88f)
            assertTrue(coinsEarly.isNotEmpty())
            assertTrue(fuelsEarly.size >= 2)
            assertTrue(nextFuel1 > 300f)

            val (coinsDeep, fuelsDeep, nextFuel2) = terrain.generateCollectiblesChunk(15_000f, 15_500f, 500, 120, 15_050f)
            assertTrue(coinsDeep.isNotEmpty())
            assertTrue(fuelsDeep.size >= 3)
            assertTrue(nextFuel2 > 15_500f)
        }
    }

    @Test
    fun modularCustomBuildChangesPhysicsAndStats() {
        val stockBuggy = CustomBuild(
            name = "Stock Buggy",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ALL_TERRAIN.id,
            driveModeId = DriveMode.RWD.id,
            aeroId = AeroModule.NONE.id,
            suspensionKitId = SuspensionKit.STANDARD.id,
            boostModId = BoostModule.STOCK.id
        )
        val upgradedRally = CustomBuild(
            name = "Pro Rally",
            chassisId = ChassisType.RALLY.id,
            wheelId = WheelType.SLICK.id,
            driveModeId = DriveMode.AWD.id,
            aeroId = AeroModule.REAR_WING.id,
            suspensionKitId = SuspensionKit.TRACK_STIFF.id,
            boostModId = BoostModule.TWIN_TURBO.id,
            engineLevel = 6,
            tiresLevel = 5,
            fuelTankLevel = 5
        )
        val s1 = computeVehicleStats(stockBuggy)
        val s2 = computeVehicleStats(upgradedRally)
        assertTrue(s2.topSpeedKmh > s1.topSpeedKmh)
        assertTrue(s2.climbRating > s1.climbRating)
        assertTrue(s2.fuelSeconds > s1.fuelSeconds)

        val engine = PhysicsEngine(upgradedRally, TrackType.COUNTRYSIDE)
        val initialFuel = engine.fuelRemaining
        engine.gasPressed = true
        repeat(240) { engine.stepFrame(1f / 60f) }

        val hud = engine.snapshotHud()
        assertFalse(engine.x.isNaN())
        assertFalse(engine.y.isNaN())
        assertEquals(TrackType.COUNTRYSIDE.summitDistanceMeters, hud.summitTargetMeters)
        assertTrue("Expected custom rig to advance forward, got ${hud.distanceMeters}m", hud.distanceMeters > 10L)
        assertTrue("Expected fuel consumption", engine.fuelRemaining < initialFuel)
    }

    @Test
    fun checkpointMilestoneAwardsCoinsAndBanner() {
        val rig = CustomBuild(
            name = "Lunar Pro",
            chassisId = ChassisType.RALLY.id,
            wheelId = WheelType.GYRO_NEON.id,
            driveModeId = DriveMode.AWD.id,
            boostModId = BoostModule.NITRO_JET.id,
            engineLevel = 8,
            fuelTankLevel = 8,
            nitroLevel = 8
        )
        val engine = PhysicsEngine(rig, TrackType.COUNTRYSIDE)
        // Place rig just before 500m checkpoint with forward momentum
        engine.x = 498.5f
        engine.y = engine.terrain.heightAt(498.5f) + 0.9f
        engine.vx = 18f
        engine.gasPressed = true
        repeat(60) { engine.stepFrame(1f / 60f) }

        val hud = engine.snapshotHud()
        assertTrue("Expected >= 500m reached, got ${hud.distanceMeters}m", hud.distanceMeters >= 500L)
        assertTrue("Expected >= 300 checkpoint coins, got ${hud.coinsEarned}", hud.coinsEarned >= 300L)
        assertTrue("Expected checkpoint banner", hud.checkpointBanner?.contains("500M CHECKPOINT") == true)
    }

    @Test
    fun allVehicleClassesDriveAndAircraftStayGroundTethered() {
        assertEquals(11, ChassisType.entries.size)
        for (chassis in ChassisType.entries) {
            val build = CustomBuild(
                name = chassis.displayName,
                chassisId = chassis.id,
                wheelId = WheelType.ALL_TERRAIN.id
            )
            val engine = PhysicsEngine(build, TrackType.COUNTRYSIDE)
            engine.gasPressed = true
            repeat(180) { engine.stepFrame(1f / 60f) }
            assertFalse("NaN x on ${chassis.id}", engine.x.isNaN())
            assertFalse("NaN y on ${chassis.id}", engine.y.isNaN())
            assertTrue("Expected forward movement on ${chassis.id}", engine.x > 6f)
        }

        // Verify PLANE & HELI remain ground-tethered even if launched high with full gas + nitro
        for (aircraft in listOf(ChassisType.PLANE, ChassisType.HELI)) {
            val build = CustomBuild(name = aircraft.displayName, chassisId = aircraft.id)
            val engine = PhysicsEngine(build, TrackType.COUNTRYSIDE)
            engine.x = 50f
            engine.y = engine.terrain.heightAt(50f) + 6.0f
            engine.vx = 20f
            engine.vy = 2f
            engine.gasPressed = true
            engine.nitroPressed = true

            var maxAlt = 0f
            repeat(240) {
                engine.stepFrame(1f / 60f)
                val alt = engine.y - engine.terrain.heightAt(engine.x)
                if (alt > maxAlt) maxAlt = alt
            }
            val finalAlt = engine.y - engine.terrain.heightAt(engine.x)
            assertTrue("Expected ${aircraft.id} to descend toward ground, finalAlt=$finalAlt", finalAlt < 3.2f)
            assertTrue("Expected ${aircraft.id} not to climb into sky, maxAlt=$maxAlt", maxAlt < 8.5f)
        }
    }

    @Test
    fun powerUpsMagnetShieldDoubleCoinsAnd3DDebrisWork() {
        val build = CustomBuild(
            name = "Stunt Rig",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ALL_TERRAIN.id
        )
        val engine = PhysicsEngine(build, TrackType.COUNTRYSIDE)

        // 1. Power-up terrain chunk generation
        val spawnedPowerUps = engine.terrain.generatePowerUpsChunk(0f, 600f, 1)
        assertTrue("Expected power-ups generated across 600m", spawnedPowerUps.size >= 3)

        // 2. Magnet pulls a coin up to 9m away and Double Coins multiplies value
        val baseY = engine.terrain.heightAt(engine.x) + 1.0f
        engine.y = baseY
        engine.powerUps.clear()
        engine.coins.clear()
        engine.powerUps.add(PowerUpSpawn(id = 901, x = engine.x, y = engine.y, type = PowerUpType.MAGNET))
        engine.powerUps.add(PowerUpSpawn(id = 902, x = engine.x, y = engine.y, type = PowerUpType.DOUBLE_COINS))
        val pulledCoin = CoinSpawn(id = 999, x = engine.x + 5.5f, y = engine.y, value = 25L)
        engine.coins.add(pulledCoin)

        repeat(45) { engine.stepFrame(1f / 60f) }
        assertTrue("Magnet and 2X should be active", engine.magnetTimer > 0f && engine.doubleCoinsTimer > 0f)
        assertTrue("Magnet should pull and collect nearby coin", pulledCoin.collected)
        assertEquals("Double coins should award 50", 50L, engine.coinsCollected)

        // 3. Crate smash spawns tumbling 3D debris and starts/builds stunt combo
        engine.crates.clear()
        engine.crates.add(CrateSpawn(id = 701, x = engine.x + 0.3f, y = engine.y, isNitroBarrel = false))
        engine.crates.add(CrateSpawn(id = 702, x = engine.x + 0.6f, y = engine.y, isNitroBarrel = true))
        engine.stepFrame(1f / 60f)
        val hudAfterCrates = engine.snapshotHud()
        assertEquals(2, hudAfterCrates.cratesSmashed)
        assertTrue("Expected tumbling 3D debris", engine.debris.isNotEmpty())
        assertTrue("Expected combo multiplier >= 2", hudAfterCrates.comboMultiplier >= 2)

        // 4. Flip Shield saves the driver from an upside-down crash
        engine.shieldTimer = 10f
        engine.angle = Math.PI.toFloat()
        engine.y = engine.terrain.heightAt(engine.x) - 0.1f
        engine.stepFrame(1f / 60f)
        assertFalse("Shield should prevent crash", engine.crashed)
        assertEquals("Shield should be consumed on save", 0f, engine.shieldTimer, 0.001f)
    }

    @Test
    fun missionTiersScaleTargetsAndRewards() {
        for (mission in MissionType.entries) {
            val t1Target = mission.targetForTier(1)
            val t2Target = mission.targetForTier(2)
            val t1Reward = mission.rewardForTier(1)
            val t2Reward = mission.rewardForTier(2)
            assertTrue(t2Target > t1Target)
            assertTrue(t2Reward > t1Reward)
            assertTrue(mission.descriptionForTier(1).contains(t1Target.toString()))
        }
    }

    @Test
    fun weatherAndSurfacePhysicsBehaveRealistically() {
        // 1. Ice wheelspin & brake lockup skid vs Arctic Spiked traction
        val slickBuild = CustomBuild(
            name = "Ice Slick",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.SLICK.id,
            driveModeId = DriveMode.RWD.id
        )
        val spikedBuild = CustomBuild(
            name = "Ice Spiked",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ARCTIC_SPIKED.id,
            driveModeId = DriveMode.AWD.id
        )
        val iceSlick = PhysicsEngine(slickBuild, TrackType.ARCTIC)
        val iceSpiked = PhysicsEngine(spikedBuild, TrackType.ARCTIC)

        // Position both right inside the first ICE zone (46m..64m)
        iceSlick.x = 48f
        iceSlick.y = iceSlick.terrain.heightAt(48f) + 0.55f
        iceSpiked.x = 48f
        iceSpiked.y = iceSpiked.terrain.heightAt(48f) + 0.65f
        iceSlick.gasPressed = true
        iceSpiked.gasPressed = true

        repeat(45) {
            iceSlick.stepFrame(1f / 60f)
            iceSpiked.stepFrame(1f / 60f)
        }
        assertTrue("Expected wheelspin on ice with slicks, got ${iceSlick.wheelSlipRatio}", iceSlick.wheelSlipRatio > 0.25f)
        assertTrue("Expected spiked AWD to gain more speed on ice than slicks (${iceSpiked.vx} vs ${iceSlick.vx})", iceSpiked.vx > iceSlick.vx)

        // Braking hard at speed on ice locks wheels & skids
        iceSlick.x = 52f
        iceSlick.y = iceSlick.terrain.heightAt(52f) + iceSlick.wheelType.radiusMeters + iceSlick.suspensionKit.travelMeters * 0.55f
        iceSlick.angle = 0f
        iceSlick.vy = 0f
        iceSlick.gasPressed = false
        iceSlick.brakePressed = true
        iceSlick.vx = 14f
        repeat(12) { iceSlick.stepFrame(1f / 60f) }
        assertTrue("Expected brake lockup skid on ice", iceSlick.isSkiddingBrake)
        assertTrue("Expected negative slip ratio on brake lockup, got ${iceSlick.wheelSlipRatio}", iceSlick.wheelSlipRatio < -0.15f)

        // 2. Mud sinkage & bogging vs Monster Knobby + AWD
        val mudSlick = PhysicsEngine(slickBuild, TrackType.COUNTRYSIDE)
        val mudKnobby = PhysicsEngine(
            CustomBuild(
                name = "Mud Crusher",
                chassisId = ChassisType.BUGGY.id,
                wheelId = WheelType.MONSTER_KNOBBY.id,
                driveModeId = DriveMode.AWD.id
            ),
            TrackType.COUNTRYSIDE
        )
        mudSlick.x = 48f
        mudSlick.y = mudSlick.terrain.heightAt(48f) + 0.55f
        mudSlick.vx = 4f
        mudKnobby.x = 48f
        mudKnobby.y = mudKnobby.terrain.heightAt(48f) + 0.80f
        mudKnobby.vx = 4f
        mudSlick.gasPressed = true
        mudKnobby.gasPressed = true

        repeat(60) {
            mudSlick.stepFrame(1f / 60f)
            mudKnobby.stepFrame(1f / 60f)
        }
        assertTrue("Expected slick tires to sink into mud, got ${mudSlick.mudSinkDepth}", mudSlick.mudSinkDepth > 0.05f)
        assertTrue("Expected knobby AWD to pull better through mud (${mudKnobby.vx} vs ${mudSlick.vx})", mudKnobby.vx > mudSlick.vx)

        // 3. Dynamic weather cycles produce wind and lower grip during storms
        val weatherCalm = iceSpiked.terrain.computeWeatherState(10f, 1f)
        val weatherStorm = iceSpiked.terrain.computeWeatherState(340f, 2f)
        assertTrue("Expected storm intensity > calm intensity", weatherStorm.intensity > weatherCalm.intensity)
        assertTrue("Expected storm to reduce grip multiplier", weatherStorm.gripMultiplier < weatherCalm.gripMultiplier)
    }

    @Test
    fun interactiveObstaclesGhostRivalAndAutoCalibrationWork() {
        // 1. Auto-calibration chooses best owned wheels/drive/suspension per track
        val baseBuild = CustomBuild(
            name = "Test Rig",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.SLICK.id,
            driveModeId = DriveMode.RWD.id,
            suspensionKitId = SuspensionKit.STANDARD.id
        )
        val richProfile = PlayerProfile(
            unlockedWheels = setOf(WheelType.ALL_TERRAIN.id, WheelType.ARCTIC_SPIKED.id, WheelType.MONSTER_KNOBBY.id, WheelType.SLICK.id),
            unlockedModules = setOf("drive:rwd", "drive:awd", "susp:standard", "susp:long_travel")
        )
        val arcticCalib = TrackCalibration.calibrateForTrack(TrackType.ARCTIC, richProfile, baseBuild)
        assertTrue("Expected Arctic calibration to change parts", arcticCalib.changed)
        assertEquals(WheelType.ARCTIC_SPIKED.id, arcticCalib.calibratedBuild.wheelId)
        assertEquals(DriveMode.AWD.id, arcticCalib.calibratedBuild.driveModeId)
        assertEquals(SuspensionKit.LONG_TRAVEL.id, arcticCalib.calibratedBuild.suspensionKitId)

        // 2. Ghost interpolation & delta tracking
        val ghost = GhostRunRecord(
            trackId = TrackType.COUNTRYSIDE.id,
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ALL_TERRAIN.id,
            paintHex = "#FF6B1A",
            distanceMeters = 120L,
            frames = listOf(
                GhostFrame(0f, 2f, 1f, 0f),
                GhostFrame(1f, 12f, 1f, 0.1f)
            )
        )
        val sampled = ghost.sampleAt(0.5f)!!
        assertEquals(7f, sampled.x, 0.01f)

        val engine = PhysicsEngine(arcticCalib.calibratedBuild, TrackType.COUNTRYSIDE, ghost)
        engine.stepFrame(0.25f)
        assertTrue("Expected ghost pose sampled", engine.ghostPose != null)
        assertTrue("Expected ghost frames recorded", engine.recordedGhostFrames.isNotEmpty())

        // 3. Interactive Tire Spring launches upward & Boulder/Barricade shatter into debris
        engine.crates.clear()
        engine.debris.clear()
        engine.crates.add(CrateSpawn(id = 801, x = engine.x + 0.2f, y = engine.y, kind = ObstacleKind.TIRE_SPRING))
        engine.crates.add(CrateSpawn(id = 802, x = engine.x + 0.4f, y = engine.y, kind = ObstacleKind.BOULDER))
        engine.stepFrame(1f / 60f)
        assertTrue("Expected tire spring vertical launch, got vy=${engine.vy}", engine.vy > 4.5f)
        assertTrue("Expected boulder rock debris", engine.debris.isNotEmpty())
        assertEquals(2, engine.cratesSmashedCount)

        // 4. Crossing rickety old bridge (bridge id = 1 at x = 145 + 310 = 455m) drops planks behind car
        engine.x = 462f
        engine.y = engine.terrain.heightAt(462f) + 0.7f
        engine.stepFrame(1f / 60f)
        assertTrue("Expected rickety bridge planks to collapse behind vehicle", engine.collapsedPlanks.isNotEmpty())
    }

    @Test
    fun dailyChallengeModifiersCheckpointChestsAndDriverRanksWork() {
        // 1. Deterministic daily challenge provider
        val dayA1 = DailyChallengeProvider.challengeForDay(20_100L)
        val dayA2 = DailyChallengeProvider.challengeForDay(20_100L)
        val dayB = DailyChallengeProvider.challengeForDay(20_101L)
        assertEquals(dayA1, dayA2)
        assertFalse(dayA1.dayKey == dayB.dayKey)
        assertTrue(dayA1.targetMeters in 600L..1400L)

        // 2. Daily modifier alters physics & weather + awards checkpoint chest & daily completion
        val rig = CustomBuild(
            name = "Daily Rig",
            chassisId = ChassisType.RALLY.id,
            wheelId = WheelType.ALL_TERRAIN.id,
            driveModeId = DriveMode.AWD.id,
            engineLevel = 6
        )
        val iceDaily = DailyChallengeSpec(
            dayKey = "day_test",
            track = TrackType.COUNTRYSIDE,
            modifier = DailyModifier.ICE_STORM,
            targetMeters = 520L,
            rewardCoins = 2500L
        )
        val lowGravDaily = iceDaily.copy(modifier = DailyModifier.LOW_GRAVITY)
        val normalEng = PhysicsEngine(rig, TrackType.COUNTRYSIDE, dailyChallenge = iceDaily)
        val lowGravEng = PhysicsEngine(rig, TrackType.COUNTRYSIDE, dailyChallenge = lowGravDaily)

        // Jump height comparison under Low Gravity vs Ice Storm
        normalEng.x = 40f
        normalEng.y = normalEng.terrain.heightAt(40f) + 4f
        normalEng.vy = 6f
        lowGravEng.x = 40f
        lowGravEng.y = lowGravEng.terrain.heightAt(40f) + 4f
        lowGravEng.vy = 6f
        repeat(30) {
            normalEng.stepFrame(1f / 60f)
            lowGravEng.stepFrame(1f / 60f)
        }
        assertTrue("Expected higher velocity/height under LOW_GRAVITY", lowGravEng.y > normalEng.y)
        assertEquals(WeatherCondition.BLIZZARD, normalEng.currentWeatherState.condition)

        // Crossing 500m checkpoint grants bonus chest & crossing 520m completes daily goal
        normalEng.x = 499f
        normalEng.y = normalEng.terrain.heightAt(499f) + 0.8f
        normalEng.vx = 18f
        normalEng.gasPressed = true
        repeat(120) { normalEng.stepFrame(1f / 60f) }
        val hud = normalEng.snapshotHud()
        assertTrue("Expected at least 1 checkpoint chest, got ${hud.chestsEarned}", hud.chestsEarned >= 1)
        assertTrue("Expected daily goal completed past 520m", hud.dailyGoalCompleted)

        // 3. Driver rank progression
        assertEquals(DriverRank.ROOKIE, DriverRank.forXp(0L))
        assertEquals(DriverRank.AMATEUR, DriverRank.forXp(550L))
        assertEquals(DriverRank.LEGEND, DriverRank.forXp(15_000L))
        assertEquals(DriverRank.MASTER, DriverRank.nextRank(4_000L))
    }

    @Test
    fun duelRivalGadgetsAndTerrainRadarWork() {
        // 1. Thruster Jump gadget launches upward & enters cooldown
        val jumpBuild = CustomBuild(
            name = "Jumper",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ALL_TERRAIN.id,
            gadgetId = GadgetModule.THRUSTER_JUMP.id
        )
        val jumpEngine = PhysicsEngine(jumpBuild, TrackType.COUNTRYSIDE)
        assertTrue(jumpEngine.snapshotHud().gadgetReady)
        jumpEngine.triggerGadget()
        assertTrue("Expected upward jump impulse, got vy=${jumpEngine.vy}", jumpEngine.vy > 6f)
        assertTrue("Expected cooldown active after jump", jumpEngine.gadgetCooldown > 0f)
        val jumpHud = jumpEngine.snapshotHud()
        assertFalse(jumpHud.gadgetReady)
        assertTrue(jumpHud.gadgetCooldownFraction > 0.5f)

        // 2. Heavy Ram smashes obstacles with zero slowdown & awards +60 coins
        val ramBuild = jumpBuild.copy(gadgetId = GadgetModule.HEAVY_RAM.id)
        val ramEngine = PhysicsEngine(ramBuild, TrackType.COUNTRYSIDE)
        ramEngine.vx = 15f
        ramEngine.crates.clear()
        ramEngine.crates.add(CrateSpawn(id = 950, x = ramEngine.x + 0.3f, y = ramEngine.y, kind = ObstacleKind.BOULDER))
        ramEngine.crates.add(CrateSpawn(id = 951, x = ramEngine.x + 0.4f, y = ramEngine.y, kind = ObstacleKind.BARRICADE))
        ramEngine.stepFrame(1f / 60f)
        assertTrue("Expected Heavy Ram to keep/boost speed, got vx=${ramEngine.vx}", ramEngine.vx >= 14.5f)
        assertTrue("Expected >= 120 bonus coins from 2 rammed obstacles, got ${ramEngine.coinsCollected}", ramEngine.coinsCollected >= 120L)

        // 3. Magnet Coil passively pulls coins without needing track power-up
        val magnetBuild = jumpBuild.copy(gadgetId = GadgetModule.MAGNET_COIL.id)
        val magnetEngine = PhysicsEngine(magnetBuild, TrackType.COUNTRYSIDE)
        magnetEngine.coins.clear()
        val passiveCoin = CoinSpawn(id = 952, x = magnetEngine.x + 4.5f, y = magnetEngine.y, value = 25L)
        magnetEngine.coins.add(passiveCoin)
        repeat(45) { magnetEngine.stepFrame(1f / 60f) }
        assertTrue("Expected Magnet Coil to collect coin ~4.5m away", passiveCoin.collected)
        assertEquals(25L, magnetEngine.coinsCollected)

        // 4. Duel Mode AI rival advances and awards victory past 450m ahead
        val duelEngine = PhysicsEngine(jumpBuild, TrackType.CANYON, duelMode = true)
        repeat(120) { duelEngine.stepFrame(1f / 60f) }
        assertTrue("Expected AI rival to drive forward, aiX=${duelEngine.aiX}", duelEngine.aiX > 5f)
        val duelHud = duelEngine.snapshotHud()
        assertTrue(duelHud.duelMode)
        assertNotNull(duelHud.duelRivalName)
        assertNotNull(duelHud.duelDeltaMeters)
        duelEngine.x = 460f
        duelEngine.y = duelEngine.terrain.heightAt(460f) + 0.8f
        duelEngine.aiX = 420f
        duelEngine.gasPressed = true
        duelEngine.stepFrame(1f / 60f)
        assertTrue("Expected duelWon when player is ahead past 450m", duelEngine.duelWon)

        // 5. Terrain Lookahead Mini-Profile & Airborne Landing Angle Hint
        assertEquals(17, duelHud.lookaheadRelHeights.size)
        assertEquals(17, duelHud.lookaheadZones.size)
        // Force airborne for landing angle delta check
        jumpEngine.x = 60f
        jumpEngine.y = jumpEngine.terrain.heightAt(60f) + 5.0f
        jumpEngine.stepFrame(1f / 60f)
        assertNotNull("Expected landingAngleDeltaDeg while airborne", jumpEngine.snapshotHud().landingAngleDeltaDeg)
        // Grounded vehicle should return null landing hint
        val groundedEngine = PhysicsEngine(jumpBuild, TrackType.COUNTRYSIDE)
        repeat(30) { groundedEngine.stepFrame(1f / 60f) }
        assertNull("Expected null landingAngleDeltaDeg when grounded", groundedEngine.snapshotHud().landingAngleDeltaDeg)
    }

    @Test
    fun bossCampaignDronesAndHurricaneWork() {
        // 1. Boss Campaign definition & rewards
        assertTrue(BossCampaignData.bosses.isNotEmpty())
        val firstBoss = BossCampaignData.bosses.first()
        assertEquals("boss_1", firstBoss.id)
        assertTrue(firstBoss.rewardCoins > 0L)
        assertTrue(firstBoss.targetMeters > 0L)

        // 2. Drone Helper: Loot Drone extends collection radius
        val lootBuild = CustomBuild(
            name = "Loot Rig",
            chassisId = ChassisType.BUGGY.id,
            wheelId = WheelType.ALL_TERRAIN.id,
            gadgetId = GadgetModule.LOOT_DRONE.id
        )
        val lootEngine = PhysicsEngine(lootBuild, TrackType.COUNTRYSIDE)
        lootEngine.coins.clear()
        val farCoin = CoinSpawn(id = 988, x = lootEngine.x + 10.5f, y = lootEngine.y, value = 50L)
        lootEngine.coins.add(farCoin)
        repeat(60) { lootEngine.stepFrame(1f / 60f) }
        assertTrue("Expected Loot Drone to pull coin ~10.5m away", farCoin.collected)
        assertEquals(50L, lootEngine.coinsCollected)

        // 3. Hurricane weather condition produces strong wind force and warning alert
        val hurricaneWeather = lootEngine.terrain.computeWeatherState(1000f, 10f)
        assertEquals(WeatherCondition.HURRICANE, hurricaneWeather.condition)
        assertTrue(hurricaneWeather.windForceX < -3.0f)

        // 4. Boost Drone / Perfect Landing auto-nitro
        val boostBuild = lootBuild.copy(gadgetId = GadgetModule.BOOST_DRONE.id)
        val boostEngine = PhysicsEngine(boostBuild, TrackType.COUNTRYSIDE)
        boostEngine.nitroCharge = 0.2f
        boostEngine.x = 80f
        boostEngine.y = boostEngine.terrain.heightAt(80f) + 16.0f
        boostEngine.vy = 4f
        boostEngine.vx = 14f
        boostEngine.angle = 0f
        boostEngine.angularVel = 0f
        // Simulate airtime transition to ground with flat landing angle
        repeat(90) { boostEngine.stepFrame(1f / 60f) }
        assertTrue("Expected nitro charge boost on landing, got ${boostEngine.nitroCharge}", boostEngine.nitroCharge > 0.3f)
    }

    @Test
    fun neonCityWeeklyTournamentAndBodyTuningWork() {
        // 1. Neo Cyber City biome physics & terrain
        val neonBuild = CustomBuild(
            name = "Cyber Runner",
            chassisId = ChassisType.SUPERCAR.id,
            wheelId = WheelType.GYRO_NEON.id,
            driveModeId = DriveMode.AWD.id,
            exhaustFlameHex = "#FF3B5C",
            neonGlowHex = "#00E5FF"
        )
        assertEquals("#FF3B5C", neonBuild.exhaustFlameHex)
        assertEquals("#00E5FF", neonBuild.neonGlowHex)
        assertTrue(EffectColorPalette.swatches.size >= 6)

        val neonEngine = PhysicsEngine(neonBuild, TrackType.NEON_CITY)
        neonEngine.gasPressed = true
        neonEngine.nitroPressed = true
        repeat(180) { neonEngine.stepFrame(1f / 60f) }
        assertTrue("Expected Supercar to advance on Neon City, x=${neonEngine.x}", neonEngine.x > 12f)
        assertEquals(16_000L, TrackType.NEON_CITY.summitDistanceMeters)

        // 2. Weekly Tournament specification & league leaderboard ranking
        val tourney = WeeklyTournamentData.currentTournament
        assertEquals(TrackType.NEON_CITY, tourney.trackType)
        assertTrue(tourney.rewardCoins >= 5_000L)

        val champBoard = WeeklyTournamentData.buildLeaderboard(playerBestMeters = 4100L)
        assertEquals(6, champBoard.size)
        assertTrue(champBoard.first().isPlayer)
        assertEquals(1, champBoard.first().rank)
        assertEquals("Алмаз", champBoard.first().leagueTier)

        val bronzeBoard = WeeklyTournamentData.buildLeaderboard(playerBestMeters = 1200L)
        val playerRow = bronzeBoard.first { it.isPlayer }
        assertEquals("Бронза", playerRow.leagueTier)
        assertTrue(playerRow.rank >= 5)
    }
}
