package com.example

import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.MissionType
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.WheelType
import com.example.data.computeVehicleStats
import com.example.game.CoinSpawn
import com.example.game.CrateSpawn
import com.example.game.PhysicsEngine
import com.example.game.PowerUpSpawn
import com.example.game.PowerUpType
import com.example.game.TerrainEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsAndTerrainTest {

    @Test
    fun allSixTracksGenerateUltraLongTerrainUpTo20Km() {
        assertEquals(6, TrackType.entries.size)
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
}
