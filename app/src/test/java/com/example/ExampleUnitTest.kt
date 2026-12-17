package com.example

import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.WheelType
import com.example.data.computeVehicleStats
import com.example.game.PhysicsEngine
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
}
