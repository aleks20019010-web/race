package com.example.engine3d

import android.opengl.GLES20
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.GadgetModule
import com.example.data.SuspensionKit
import com.example.data.WheelType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

fun parsePaintColor(hex: String, fallback: Color = Color(0xFFFF6B1A)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

class Vehicle3DModel(val build: CustomBuild) {
    val chassisType = ChassisType.fromId(build.chassisId)
    val wheelType = WheelType.fromId(build.wheelId)
    val driveMode = DriveMode.fromId(build.driveModeId)
    val aeroModule = AeroModule.fromId(build.aeroId)
    val suspensionKit = SuspensionKit.fromId(build.suspensionKitId)
    val boostModule = BoostModule.fromId(build.boostModId)
    val gadgetModule = GadgetModule.fromId(build.gadgetId)

    private val paintColor = parsePaintColor(build.paintHex)
    private val paintDark = Color(
        red = (paintColor.red * 0.65f).coerceIn(0f, 1f),
        green = (paintColor.green * 0.65f).coerceIn(0f, 1f),
        blue = (paintColor.blue * 0.65f).coerceIn(0f, 1f)
    )
    private val exhaustFlameColor = parsePaintColor(build.exhaustFlameHex, Color(0xFF00E5FF))
    private val neonGlowColor = parsePaintColor(build.neonGlowHex, Color(0xFFA855F7))
    private val decalAccent = Color(0xFFF8FAFC)
    private val carbonBlack = Color(0xFF151B26)
    private val darkMetal = Color(0xFF232E42)
    private val silverMetal = Color(0xFFD6E0EE)
    private val glassTint = Color(0xFF22D3EE)

    private val chassisMesh = MeshBuffer()
    private val wheelMesh = MeshBuffer()
    private val brakeGlowMesh = MeshBuffer()
    private val strutMesh = MeshBuffer()
    private val flameMesh = MeshBuffer()
    private val underglowMesh = MeshBuffer()
    private val shadowMesh = MeshBuffer()
    private val headlightBeamMesh = MeshBuffer()
    private val antennaMesh = MeshBuffer()
    private val rotorMesh = MeshBuffer()
    private val tailRotorMesh = MeshBuffer()
    private val driverMesh = MeshBuffer()
    private val glassMesh = MeshBuffer()

    val wheelTrackZ: Float = when {
        chassisType.isSingleTrack -> 0f
        chassisType == ChassisType.BUS -> 0.94f
        chassisType == ChassisType.MONSTER -> 0.88f
        chassisType == ChassisType.LUNAR || chassisType == ChassisType.SUPERCAR -> 0.86f
        chassisType == ChassisType.BAJA ||
            chassisType == ChassisType.QUAD ||
            chassisType == ChassisType.PLANE ||
            chassisType == ChassisType.HELI -> 0.82f
        else -> 0.76f
    }

    private val bodyDepth: Float = when (chassisType) {
        ChassisType.MOTO -> 0.42f
        ChassisType.QUAD -> 0.95f
        ChassisType.BUS -> 1.34f
        ChassisType.SUPERCAR -> 1.24f
        ChassisType.MONSTER, ChassisType.LUNAR -> 1.28f
        ChassisType.BAJA -> 1.20f
        ChassisType.PLANE, ChassisType.HELI -> 1.08f
        ChassisType.RALLY, ChassisType.BUGGY -> 1.12f
    }

    init {
        buildChassisMesh()
        buildWheelMesh()
        buildBrakeGlowMesh()
        buildCoiloverStrutMesh()
        buildFlameMesh()
        buildUnderglowMesh()
        buildShadowMesh()
        buildHeadlightBeams()
        buildAntennaMesh()
        buildRotorMeshes()
        buildDriverMesh()
        buildGlassMesh()
    }

    private fun buildChassisMesh() {
        chassisMesh.clear()
        val w = chassisType.chassisWidth
        val h = chassisType.chassisHeight
        val halfW = w * 0.5f

        // Reinforced beveled underbody skid plate & frame rails
        chassisMesh.addSmoothLoftX(
            slices = listOf(
                MeshBuffer.LoftSliceX(-halfW * 0.86f, -h * 0.19f, -h * 0.04f, bodyDepth * 0.34f, bodyDepth * 0.42f, 0.05f),
                MeshBuffer.LoftSliceX(0f, -h * 0.22f, -h * 0.04f, bodyDepth * 0.38f, bodyDepth * 0.44f, 0.05f),
                MeshBuffer.LoftSliceX(halfW * 0.86f, -h * 0.19f, -h * 0.04f, bodyDepth * 0.32f, bodyDepth * 0.40f, 0.05f)
            ),
            color = carbonBlack
        )

        if (!chassisType.isSingleTrack && chassisType != ChassisType.PLANE && chassisType != ChassisType.HELI) {
            chassisMesh.addRoundedBox(halfW * 0.90f, -h * 0.06f, 0f, 0.26f, h * 0.22f, bodyDepth * 0.88f, 0.06f, silverMetal)
            chassisMesh.addRoundedBox(-halfW * 0.92f, -h * 0.03f, 0f, 0.20f, h * 0.20f, bodyDepth * 0.88f, 0.05f, darkMetal)
            for (side in floatArrayOf(-1f, 1f)) {
                chassisMesh.addRoundedBox(-halfW * 0.86f, -h * 0.17f, side * wheelTrackZ * 0.92f, 0.07f, 0.26f, 0.34f, 0.02f, carbonBlack)
            }
        }

        when (chassisType) {
            ChassisType.BUGGY -> {
                // Smooth sculpted sand-rail nose & body tub
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.44f, -h * 0.04f, h * 0.26f, bodyDepth * 0.38f, bodyDepth * 0.32f, 0.06f),
                        MeshBuffer.LoftSliceX(-w * 0.10f, -h * 0.05f, h * 0.32f, bodyDepth * 0.46f, bodyDepth * 0.40f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.22f, -h * 0.04f, h * 0.28f, bodyDepth * 0.42f, bodyDepth * 0.34f, 0.07f),
                        MeshBuffer.LoftSliceX(w * 0.46f, -h * 0.02f, h * 0.14f, bodyDepth * 0.28f, bodyDepth * 0.20f, 0.05f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.24f, 0f, 0.30f, 0.04f, 0.34f, 0.015f, decalAccent)
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderZ(w * 0.38f, h * 0.24f, side * 0.20f, 0.10f, 0.10f, 12, darkMetal, Color(0xFFFFF59D), 0.95f)
                    chassisMesh.addRoundedBox(-0.02f, h * 0.13f, side * bodyDepth * 0.43f, 0.46f, 0.17f, 0.05f, 0.02f, decalAccent)
                }
                // Curved tubular roll-cage hoops
                for (side in floatArrayOf(-1f, 1f)) {
                    val zPos = side * bodyDepth * 0.39f
                    chassisMesh.addCurvedTube(
                        listOf(
                            Triple(-w * 0.38f, h * 0.22f, zPos),
                            Triple(-w * 0.22f, h * 0.68f, zPos),
                            Triple(-w * 0.05f, h * 0.84f, zPos),
                            Triple(w * 0.18f, h * 0.78f, zPos),
                            Triple(w * 0.34f, h * 0.42f, zPos),
                            Triple(w * 0.42f, h * 0.14f, zPos)
                        ),
                        thickness = 0.08f,
                        color = darkMetal
                    )
                    chassisMesh.addBeam(-w * 0.24f, h * 0.50f, zPos, w * 0.24f, h * 0.32f, zPos, 0.055f, paintDark)
                }
                chassisMesh.addRoundedBox(w * 0.04f, h * 0.82f, 0f, w * 0.32f, 0.07f, bodyDepth * 0.82f, 0.03f, paintColor)
                chassisMesh.addLoftCylinderX(
                    listOf(
                        MeshBuffer.CylinderSliceX(-w * 0.48f, h * 0.28f, 0.18f, 0.24f),
                        MeshBuffer.CylinderSliceX(-w * 0.22f, h * 0.32f, 0.20f, 0.28f)
                    ),
                    segments = 12,
                    color = silverMetal
                )
                chassisMesh.addRoundedBox(-w * 0.34f, h * 0.48f, 0f, 0.28f, 0.10f, 0.42f, 0.04f, Color(0xFFFF3B5C))
            }

            ChassisType.MOTO -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    val zF = side * 0.13f
                    chassisMesh.addCurvedTube(
                        listOf(
                            Triple(-w * 0.36f, -h * 0.02f, zF),
                            Triple(-w * 0.12f, h * 0.30f, zF),
                            Triple(w * 0.22f, h * 0.48f, zF)
                        ),
                        thickness = 0.07f,
                        color = darkMetal
                    )
                    chassisMesh.addBeam(-w * 0.34f, h * 0.14f, zF, w * 0.20f, h * 0.12f, zF, 0.06f, silverMetal)
                    chassisMesh.addBeam(w * 0.22f, h * 0.62f, side * 0.15f, w * 0.40f, -h * 0.12f, side * 0.15f, 0.07f, silverMetal)
                }
                chassisMesh.addRoundedBox(0.02f, h * 0.08f, 0f, 0.46f, 0.34f, 0.32f, 0.06f, darkMetal)
                chassisMesh.addLoftCylinderX(
                    listOf(
                        MeshBuffer.CylinderSliceX(-w * 0.46f, h * 0.20f, 0.065f, 0.065f),
                        MeshBuffer.CylinderSliceX(-w * 0.12f, h * 0.12f, 0.055f, 0.055f)
                    ),
                    segments = 10,
                    color = silverMetal
                )
                // Sculpted moto fuel tank + contoured saddle
                chassisMesh.addLoftCylinderX(
                    listOf(
                        MeshBuffer.CylinderSliceX(-w * 0.04f, h * 0.36f, 0.12f, 0.14f),
                        MeshBuffer.CylinderSliceX(w * 0.12f, h * 0.44f, 0.17f, 0.18f),
                        MeshBuffer.CylinderSliceX(w * 0.26f, h * 0.42f, 0.12f, 0.13f)
                    ),
                    segments = 12,
                    color = paintColor
                )
                chassisMesh.addSmoothLoftX(
                    listOf(
                        MeshBuffer.LoftSliceX(-w * 0.38f, h * 0.28f, h * 0.44f, 0.12f, 0.09f, 0.04f),
                        MeshBuffer.LoftSliceX(-w * 0.18f, h * 0.26f, h * 0.40f, 0.14f, 0.11f, 0.04f),
                        MeshBuffer.LoftSliceX(0.02f, h * 0.28f, h * 0.38f, 0.13f, 0.10f, 0.04f)
                    ),
                    color = carbonBlack
                )
                // Curved front & rear mudguard arches
                addFenderArch(chassisMesh, w * 0.40f, -h * 0.04f, 0f, 0.42f, 0.22f, 0.07f, paintColor)
                addFenderArch(chassisMesh, -w * 0.40f, -h * 0.02f, 0f, 0.42f, 0.22f, 0.07f, paintColor)
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.66f, 0f, 0.08f, 0.065f, 0.72f, 0.02f, carbonBlack)
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.66f, -0.34f, 0.09f, 0.09f, 0.14f, 0.03f, paintColor)
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.66f, 0.34f, 0.09f, 0.09f, 0.14f, 0.03f, paintColor)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(w * 0.25f, h * 0.42f, h * 0.66f, 0.13f, 0.10f, 0.03f),
                        MeshBuffer.LoftSliceX(w * 0.35f, h * 0.38f, h * 0.56f, 0.11f, 0.08f, 0.03f)
                    ),
                    color = decalAccent
                )
            }

            ChassisType.QUAD -> {
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.44f, -h * 0.02f, h * 0.34f, bodyDepth * 0.34f, bodyDepth * 0.32f, 0.07f),
                        MeshBuffer.LoftSliceX(0f, -h * 0.04f, h * 0.38f, bodyDepth * 0.40f, bodyDepth * 0.36f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.42f, 0f, h * 0.32f, bodyDepth * 0.34f, bodyDepth * 0.28f, 0.07f)
                    ),
                    color = paintColor
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    addFenderArch(chassisMesh, w * 0.34f, h * 0.04f, side * wheelTrackZ * 0.88f, 0.44f, 0.28f, 0.08f, paintDark)
                    addFenderArch(chassisMesh, -w * 0.34f, h * 0.04f, side * wheelTrackZ * 0.88f, 0.44f, 0.28f, 0.08f, paintDark)
                    chassisMesh.addRoundedBox(0.02f, h * 0.20f, side * bodyDepth * 0.39f, 0.72f, 0.08f, 0.04f, 0.015f, decalAccent)
                }
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.34f, h * 0.34f, h * 0.54f, 0.19f, 0.15f, 0.05f),
                        MeshBuffer.LoftSliceX(-w * 0.08f, h * 0.34f, h * 0.52f, 0.20f, 0.16f, 0.05f),
                        MeshBuffer.LoftSliceX(w * 0.14f, h * 0.36f, h * 0.56f, 0.24f, 0.18f, 0.06f),
                        MeshBuffer.LoftSliceX(w * 0.38f, h * 0.32f, h * 0.48f, 0.20f, 0.14f, 0.06f)
                    ),
                    color = carbonBlack
                )
                chassisMesh.addRoundedBox(-w * 0.36f, h * 0.46f, 0f, 0.48f, 0.06f, bodyDepth * 0.88f, 0.02f, darkMetal)
                chassisMesh.addRoundedBox(w * 0.46f, h * 0.14f, 0f, 0.14f, 0.26f, bodyDepth * 0.78f, 0.04f, silverMetal)
                chassisMesh.addBeam(w * 0.16f, h * 0.44f, 0f, w * 0.10f, h * 0.74f, 0f, 0.06f, silverMetal)
                chassisMesh.addRoundedBox(w * 0.10f, h * 0.74f, 0f, 0.08f, 0.07f, 0.82f, 0.025f, carbonBlack)
            }

            ChassisType.BAJA -> {
                // Sculpted trophy truck body with sloped nose, flared arches & curved cabin
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.48f, -h * 0.03f, h * 0.34f, bodyDepth * 0.46f, bodyDepth * 0.44f, 0.08f),
                        MeshBuffer.LoftSliceX(-w * 0.10f, -h * 0.05f, h * 0.36f, bodyDepth * 0.49f, bodyDepth * 0.47f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.28f, -h * 0.04f, h * 0.35f, bodyDepth * 0.48f, bodyDepth * 0.44f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.48f, -h * 0.01f, h * 0.24f, bodyDepth * 0.42f, bodyDepth * 0.38f, 0.07f)
                    ),
                    color = paintColor
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    addFenderArch(chassisMesh, -w * 0.33f, h * 0.04f, side * bodyDepth * 0.50f, 0.48f, 0.22f, 0.09f, paintDark)
                    addFenderArch(chassisMesh, w * 0.34f, h * 0.04f, side * bodyDepth * 0.50f, 0.48f, 0.22f, 0.09f, paintDark)
                    chassisMesh.addRoundedBox(-0.04f, h * 0.16f, side * bodyDepth * 0.48f, w * 0.72f, 0.08f, 0.04f, 0.015f, decalAccent)
                    chassisMesh.addRoundedBox(0.08f, h * 0.18f, side * bodyDepth * 0.49f, 0.36f, 0.22f, 0.04f, 0.015f, Color(0xFFFFC82C))
                }
                // Curved trophy truck cab & wrap windshield
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.20f, h * 0.32f, h * 0.76f, bodyDepth * 0.44f, bodyDepth * 0.37f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.06f, h * 0.32f, h * 0.80f, bodyDepth * 0.44f, bodyDepth * 0.38f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.24f, h * 0.32f, h * 0.62f, bodyDepth * 0.43f, bodyDepth * 0.37f, 0.07f),
                        MeshBuffer.LoftSliceX(w * 0.30f, h * 0.32f, h * 0.38f, bodyDepth * 0.41f, bodyDepth * 0.36f, 0.05f)
                    ),
                    color = paintColor
                )
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(w * 0.14f, h * 0.38f, h * 0.72f, bodyDepth * 0.38f, bodyDepth * 0.34f, 0.05f),
                        MeshBuffer.LoftSliceX(w * 0.28f, h * 0.36f, h * 0.56f, bodyDepth * 0.38f, bodyDepth * 0.33f, 0.05f)
                    ),
                    color = glassTint,
                    emissive = 0.24f
                )
                chassisMesh.addRoundedBox(w * 0.10f, h * 0.84f, 0f, 0.14f, 0.11f, bodyDepth * 0.74f, 0.03f, darkMetal)
                chassisMesh.addRoundedBox(w * 0.14f, h * 0.84f, 0f, 0.08f, 0.08f, bodyDepth * 0.68f, 0.02f, Color(0xFFFFF59D), 0.95f)
                chassisMesh.addCylinderZ(-w * 0.30f, h * 0.44f, 0f, 0.34f, 0.26f, 16, Color(0xFF1A1F29), silverMetal)
                chassisMesh.addTorusZ(-w * 0.30f, h * 0.44f, 0f, 0.27f, 0.10f, 16, 8, Color(0xFF171C24))
                chassisMesh.addRoundedBox(halfW * 0.96f, h * 0.06f, 0f, 0.14f, 0.26f, bodyDepth * 0.74f, 0.05f, silverMetal)
            }

            ChassisType.BUS -> {
                // Aerodynamic curved-front & rounded-roof overland bus (no shoebox!)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.48f, -h * 0.06f, h * 0.74f, bodyDepth * 0.45f, bodyDepth * 0.40f, 0.10f),
                        MeshBuffer.LoftSliceX(-w * 0.36f, -h * 0.06f, h * 0.88f, bodyDepth * 0.49f, bodyDepth * 0.44f, 0.11f),
                        MeshBuffer.LoftSliceX(w * 0.26f, -h * 0.06f, h * 0.88f, bodyDepth * 0.49f, bodyDepth * 0.44f, 0.11f),
                        MeshBuffer.LoftSliceX(w * 0.42f, -h * 0.05f, h * 0.80f, bodyDepth * 0.47f, bodyDepth * 0.41f, 0.10f),
                        MeshBuffer.LoftSliceX(w * 0.50f, -h * 0.02f, h * 0.38f, bodyDepth * 0.42f, bodyDepth * 0.38f, 0.09f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(0f, h * 0.30f, 0f, w * 0.90f, 0.09f, bodyDepth * 1.00f, 0.03f, decalAccent)
                chassisMesh.addRoundedBox(-w * 0.03f, h * 0.89f, 0f, w * 0.78f, 0.07f, bodyDepth * 0.84f, 0.03f, decalAccent)
                // Sloped panoramic glass windshield
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(w * 0.38f, h * 0.40f, h * 0.74f, bodyDepth * 0.42f, bodyDepth * 0.38f, 0.05f),
                        MeshBuffer.LoftSliceX(w * 0.48f, h * 0.36f, h * 0.60f, bodyDepth * 0.41f, bodyDepth * 0.37f, 0.05f)
                    ),
                    color = glassTint,
                    emissive = 0.26f
                )
                chassisMesh.addRoundedBox(w * 0.42f, h * 0.78f, 0f, 0.11f, 0.08f, bodyDepth * 0.66f, 0.02f, Color(0xFFFFC82C), 0.90f)
                for (side in floatArrayOf(-1f, 1f)) {
                    val zWin = side * bodyDepth * 0.46f
                    for (idx in 0..3) {
                        val wx = -w * 0.30f + idx * (w * 0.20f)
                        chassisMesh.addRoundedBox(wx, h * 0.56f, zWin, w * 0.16f, h * 0.26f, 0.06f, 0.02f, glassTint, 0.26f)
                    }
                    chassisMesh.addRoundedBox(w * 0.47f, h * 0.48f, side * bodyDepth * 0.54f, 0.10f, 0.20f, 0.10f, 0.03f, carbonBlack)
                    addFenderArch(chassisMesh, -w * 0.34f, -h * 0.02f, side * bodyDepth * 0.49f, 0.52f, 0.16f, 0.08f, carbonBlack)
                    addFenderArch(chassisMesh, w * 0.34f, -h * 0.02f, side * bodyDepth * 0.49f, 0.52f, 0.16f, 0.08f, carbonBlack)
                }
                chassisMesh.addRoundedBox(-w * 0.10f, h * 0.94f, 0f, w * 0.64f, 0.07f, bodyDepth * 0.70f, 0.02f, darkMetal)
                chassisMesh.addRoundedBox(w * 0.08f, h * 0.98f, 0f, 0.68f, 0.12f, 0.62f, 0.04f, silverMetal)
                chassisMesh.addRoundedBox(-w * 0.24f, h * 0.98f, 0f, 0.62f, 0.11f, 0.58f, 0.04f, carbonBlack)
            }

            ChassisType.MONSTER -> {
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.48f, 0f, h * 0.40f, bodyDepth * 0.46f, bodyDepth * 0.44f, 0.08f),
                        MeshBuffer.LoftSliceX(-w * 0.14f, -h * 0.02f, h * 0.44f, bodyDepth * 0.49f, bodyDepth * 0.47f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.26f, -h * 0.02f, h * 0.44f, bodyDepth * 0.49f, bodyDepth * 0.46f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.48f, 0.02f, h * 0.36f, bodyDepth * 0.45f, bodyDepth * 0.42f, 0.08f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(0f, h * 0.04f, 0f, w * 0.94f, h * 0.16f, bodyDepth * 1.04f, 0.04f, carbonBlack)
                for (side in floatArrayOf(-1f, 1f)) {
                    addFenderArch(chassisMesh, -w * 0.33f, h * 0.08f, side * bodyDepth * 0.50f, 0.54f, 0.22f, 0.10f, carbonBlack)
                    addFenderArch(chassisMesh, w * 0.33f, h * 0.08f, side * bodyDepth * 0.50f, 0.54f, 0.22f, 0.10f, carbonBlack)
                    chassisMesh.addRoundedBox(0f, h * 0.26f, side * bodyDepth * 0.50f, w * 0.72f, 0.10f, 0.04f, 0.015f, Color(0xFFFFC82C))
                }
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.26f, h * 0.40f, h * 0.84f, bodyDepth * 0.44f, bodyDepth * 0.38f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.08f, h * 0.40f, h * 0.84f, bodyDepth * 0.44f, bodyDepth * 0.38f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.24f, h * 0.40f, h * 0.56f, bodyDepth * 0.43f, bodyDepth * 0.38f, 0.06f)
                    ),
                    color = paintColor
                )
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(w * 0.10f, h * 0.46f, h * 0.78f, bodyDepth * 0.38f, bodyDepth * 0.35f, 0.05f),
                        MeshBuffer.LoftSliceX(w * 0.23f, h * 0.44f, h * 0.60f, bodyDepth * 0.38f, bodyDepth * 0.35f, 0.05f)
                    ),
                    color = glassTint,
                    emissive = 0.22f
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderY(-w * 0.30f, h * 0.40f, side * bodyDepth * 0.44f, 0.065f, 0.080f, h * 0.58f, 12, silverMetal)
                }
                chassisMesh.addRoundedBox(-w * 0.02f, h * 0.87f, 0f, 0.48f, 0.08f, bodyDepth * 0.74f, 0.03f, darkMetal)
                chassisMesh.addRoundedBox(w * 0.18f, h * 0.90f, 0f, 0.10f, 0.10f, bodyDepth * 0.66f, 0.02f, Color(0xFFFFC82C), 0.90f)
                chassisMesh.addRoundedBox(halfW * 0.98f, h * 0.02f, 0f, 0.22f, 0.30f, bodyDepth * 0.88f, 0.06f, silverMetal)
            }

            ChassisType.SUPERCAR -> {
                // Smooth sculpted aero hypercar wedge (7-slice continuous curved body!)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.48f, -h * 0.05f, h * 0.30f, bodyDepth * 0.46f, bodyDepth * 0.42f, 0.07f),
                        MeshBuffer.LoftSliceX(-w * 0.28f, -h * 0.06f, h * 0.34f, bodyDepth * 0.51f, bodyDepth * 0.46f, 0.08f),
                        MeshBuffer.LoftSliceX(0f, -h * 0.06f, h * 0.30f, bodyDepth * 0.49f, bodyDepth * 0.45f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.26f, -h * 0.06f, h * 0.29f, bodyDepth * 0.51f, bodyDepth * 0.46f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.44f, -h * 0.05f, h * 0.18f, bodyDepth * 0.48f, bodyDepth * 0.41f, 0.07f),
                        MeshBuffer.LoftSliceX(w * 0.51f, -h * 0.06f, h * 0.08f, bodyDepth * 0.42f, bodyDepth * 0.36f, 0.04f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(halfW * 0.94f, -h * 0.08f, 0f, 0.34f, 0.06f, bodyDepth * 1.04f, 0.02f, carbonBlack)
                chassisMesh.addRoundedBox(-halfW * 0.88f, -h * 0.06f, 0f, 0.36f, 0.14f, bodyDepth * 1.00f, 0.04f, carbonBlack)
                for (side in floatArrayOf(-1f, 1f)) {
                    addFenderArch(chassisMesh, -w * 0.32f, 0f, side * bodyDepth * 0.48f, 0.44f, 0.22f, 0.07f, paintDark)
                    addFenderArch(chassisMesh, w * 0.32f, 0f, side * bodyDepth * 0.48f, 0.44f, 0.22f, 0.07f, paintDark)
                    chassisMesh.addRoundedBox(-w * 0.08f, h * 0.12f, side * bodyDepth * 0.49f, 0.58f, 0.16f, 0.08f, 0.03f, carbonBlack)
                    chassisMesh.addRoundedBox(w * 0.05f, h * 0.12f, side * bodyDepth * 0.52f, 0.18f, 0.11f, 0.04f, 0.015f, decalAccent)
                }
                // Teardrop glass cockpit dome (smooth loft)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.30f, h * 0.26f, h * 0.42f, bodyDepth * 0.37f, bodyDepth * 0.28f, 0.07f),
                        MeshBuffer.LoftSliceX(-w * 0.08f, h * 0.26f, h * 0.68f, bodyDepth * 0.39f, bodyDepth * 0.30f, 0.09f),
                        MeshBuffer.LoftSliceX(w * 0.12f, h * 0.26f, h * 0.58f, bodyDepth * 0.38f, bodyDepth * 0.31f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.25f, h * 0.24f, h * 0.32f, bodyDepth * 0.35f, bodyDepth * 0.28f, 0.05f)
                    ),
                    color = glassTint,
                    emissive = 0.28f
                )
                chassisMesh.addRoundedBox(-w * 0.06f, h * 0.67f, 0f, w * 0.26f, 0.07f, bodyDepth * 0.54f, 0.03f, paintColor)
                chassisMesh.addRoundedBox(w * 0.24f, h * 0.28f, -0.14f, w * 0.40f, 0.03f, 0.09f, 0.01f, decalAccent)
                chassisMesh.addRoundedBox(w * 0.24f, h * 0.28f, 0.14f, w * 0.40f, 0.03f, 0.09f, 0.01f, decalAccent)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.52f, h * 0.34f, h * 0.45f, bodyDepth * 0.45f, bodyDepth * 0.43f, 0.04f),
                        MeshBuffer.LoftSliceX(-w * 0.36f, h * 0.26f, h * 0.35f, bodyDepth * 0.46f, bodyDepth * 0.44f, 0.04f)
                    ),
                    color = carbonBlack
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderZ(-halfW * 0.97f, -h * 0.03f, side * 0.26f, 0.055f, 0.14f, 10, silverMetal, carbonBlack)
                    chassisMesh.addCylinderZ(-halfW * 0.97f, -h * 0.03f, side * 0.40f, 0.055f, 0.14f, 10, silverMetal, carbonBlack)
                }
            }

            ChassisType.RALLY -> {
                // Sculpted WRC rally hatchback silhouette
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.46f, -h * 0.04f, h * 0.32f, bodyDepth * 0.47f, bodyDepth * 0.44f, 0.08f),
                        MeshBuffer.LoftSliceX(-w * 0.06f, -h * 0.05f, h * 0.34f, bodyDepth * 0.51f, bodyDepth * 0.47f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.32f, -h * 0.04f, h * 0.30f, bodyDepth * 0.50f, bodyDepth * 0.45f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.48f, -h * 0.02f, h * 0.18f, bodyDepth * 0.45f, bodyDepth * 0.39f, 0.07f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(halfW * 0.92f, -h * 0.06f, 0f, 0.32f, 0.06f, bodyDepth * 1.06f, 0.02f, carbonBlack)
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.30f, h * 0.28f, h * 0.64f, bodyDepth * 0.42f, bodyDepth * 0.35f, 0.07f),
                        MeshBuffer.LoftSliceX(-w * 0.04f, h * 0.28f, h * 0.68f, bodyDepth * 0.43f, bodyDepth * 0.36f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.16f, h * 0.28f, h * 0.58f, bodyDepth * 0.42f, bodyDepth * 0.36f, 0.07f),
                        MeshBuffer.LoftSliceX(w * 0.28f, h * 0.28f, h * 0.34f, bodyDepth * 0.41f, bodyDepth * 0.35f, 0.05f)
                    ),
                    color = paintColor
                )
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(w * 0.08f, h * 0.32f, h * 0.62f, bodyDepth * 0.38f, bodyDepth * 0.33f, 0.04f),
                        MeshBuffer.LoftSliceX(w * 0.24f, h * 0.30f, h * 0.46f, bodyDepth * 0.38f, bodyDepth * 0.33f, 0.04f)
                    ),
                    color = glassTint,
                    emissive = 0.28f
                )
                chassisMesh.addRoundedBox(-w * 0.02f, h * 0.70f, 0f, 0.26f, 0.09f, 0.24f, 0.03f, carbonBlack)
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.31f, -0.14f, w * 0.40f, 0.03f, 0.10f, 0.01f, decalAccent)
                chassisMesh.addRoundedBox(w * 0.22f, h * 0.31f, 0.14f, w * 0.40f, 0.03f, 0.10f, 0.01f, decalAccent)
                for (side in floatArrayOf(-1f, 1f)) {
                    addFenderArch(chassisMesh, -w * 0.31f, h * 0.02f, side * bodyDepth * 0.49f, 0.45f, 0.22f, 0.08f, paintDark)
                    addFenderArch(chassisMesh, w * 0.32f, h * 0.02f, side * bodyDepth * 0.49f, 0.45f, 0.22f, 0.08f, paintDark)
                    chassisMesh.addRoundedBox(0f, h * 0.15f, side * bodyDepth * 0.49f, 0.46f, 0.20f, 0.04f, 0.015f, decalAccent)
                    chassisMesh.addRoundedBox(-0.38f, h * 0.15f, side * bodyDepth * 0.49f, 0.24f, 0.08f, 0.04f, 0.015f, Color(0xFF00E5FF))
                }
            }

            ChassisType.PLANE -> {
                // True circular/elliptical lofted biplane fuselage!
                chassisMesh.addLoftCylinderX(
                    slices = listOf(
                        MeshBuffer.CylinderSliceX(-halfW * 0.94f, h * 0.20f, 0.10f, 0.09f),
                        MeshBuffer.CylinderSliceX(-w * 0.24f, h * 0.18f, 0.22f, 0.22f),
                        MeshBuffer.CylinderSliceX(w * 0.06f, h * 0.17f, 0.28f, 0.31f),
                        MeshBuffer.CylinderSliceX(w * 0.34f, h * 0.16f, 0.26f, 0.29f),
                        MeshBuffer.CylinderSliceX(halfW * 0.90f, h * 0.15f, 0.23f, 0.25f)
                    ),
                    segments = 16,
                    color = paintColor
                )
                // Streamlined radial cowling ring + spinner cone
                chassisMesh.addLoftCylinderX(
                    slices = listOf(
                        MeshBuffer.CylinderSliceX(halfW * 0.84f, h * 0.15f, 0.25f, 0.26f),
                        MeshBuffer.CylinderSliceX(halfW * 0.98f, h * 0.15f, 0.22f, 0.23f),
                        MeshBuffer.CylinderSliceX(halfW * 1.12f, h * 0.15f, 0.04f, 0.04f)
                    ),
                    segments = 16,
                    color = darkMetal
                )
                chassisMesh.addLoftCylinderX(
                    slices = listOf(
                        MeshBuffer.CylinderSliceX(-w * 0.16f, h * 0.20f, 0.25f, 0.32f),
                        MeshBuffer.CylinderSliceX(w * 0.24f, h * 0.18f, 0.29f, 0.32f)
                    ),
                    segments = 14,
                    color = decalAccent
                )
                chassisMesh.addSphere(w * 0.08f, h * 0.44f, 0f, 0.46f, 0.24f, 0.26f, 8, 12, glassTint, 0.28f)
                val wingSpan = 2.75f
                chassisMesh.addRoundedBox(w * 0.14f, h * 0.02f, 0f, 0.76f, 0.08f, wingSpan, 0.035f, paintColor)
                chassisMesh.addRoundedBox(w * 0.18f, h * 0.86f, 0f, 0.82f, 0.08f, wingSpan * 1.06f, 0.035f, paintColor)
                chassisMesh.addRoundedBox(w * 0.18f, h * 0.88f, 0f, 0.30f, 0.05f, wingSpan * 1.06f, 0.02f, decalAccent)
                for (side in floatArrayOf(-1f, 1f)) {
                    val zStrut = side * (wingSpan * 0.36f)
                    chassisMesh.addBeam(w * 0.10f, h * 0.04f, zStrut, w * 0.16f, h * 0.86f, zStrut, 0.055f, silverMetal)
                    chassisMesh.addBeam(w * 0.24f, h * 0.04f, zStrut * 0.45f, w * 0.20f, h * 0.86f, zStrut * 0.45f, 0.05f, darkMetal)
                    val tipCol = if (side < 0f) Color(0xFFFF3B5C) else Color(0xFF1FE074)
                    chassisMesh.addSphere(w * 0.18f, h * 0.86f, side * wingSpan * 0.54f, 0.11f, 0.06f, 0.12f, 5, 8, tipCol, 0.95f)
                }
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-halfW * 0.98f, h * 0.24f, h * 0.86f, 0.05f, 0.03f, 0.02f),
                        MeshBuffer.LoftSliceX(-halfW * 0.72f, h * 0.24f, h * 0.52f, 0.06f, 0.04f, 0.02f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(-halfW * 0.84f, h * 0.28f, 0f, 0.44f, 0.06f, 1.32f, 0.025f, decalAccent)
            }

            ChassisType.HELI -> {
                // Teardrop organic helicopter cabin pod + tapered cylindrical tail boom!
                chassisMesh.addLoftCylinderX(
                    slices = listOf(
                        MeshBuffer.CylinderSliceX(-w * 0.16f, h * 0.22f, 0.18f, 0.22f),
                        MeshBuffer.CylinderSliceX(w * 0.02f, h * 0.20f, 0.34f, 0.45f),
                        MeshBuffer.CylinderSliceX(w * 0.24f, h * 0.18f, 0.33f, 0.44f),
                        MeshBuffer.CylinderSliceX(w * 0.42f, h * 0.12f, 0.20f, 0.28f)
                    ),
                    segments = 16,
                    color = paintColor
                )
                chassisMesh.addSphere(w * 0.28f, h * 0.18f, 0f, 0.36f, 0.29f, 0.38f, 7, 12, glassTint, 0.26f)
                // Twin beveled turbine nacelle + rotor mast
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.22f, h * 0.42f, h * 0.68f, bodyDepth * 0.26f, bodyDepth * 0.20f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.02f, h * 0.42f, h * 0.78f, bodyDepth * 0.32f, bodyDepth * 0.24f, 0.09f),
                        MeshBuffer.LoftSliceX(w * 0.18f, h * 0.42f, h * 0.72f, bodyDepth * 0.28f, bodyDepth * 0.22f, 0.08f)
                    ),
                    color = darkMetal
                )
                chassisMesh.addCylinderY(0f, h * 0.74f, 0f, 0.09f, 0.08f, h * 0.42f, 10, silverMetal)
                chassisMesh.addCylinderY(0f, h * 1.10f, 0f, 0.15f, 0.13f, 0.10f, 12, carbonBlack)
                // Tapered circular tail boom + swept vertical fin
                chassisMesh.addLoftCylinderX(
                    slices = listOf(
                        MeshBuffer.CylinderSliceX(-halfW * 1.02f, h * 0.36f, 0.08f, 0.07f),
                        MeshBuffer.CylinderSliceX(-w * 0.14f, h * 0.30f, 0.14f, 0.14f)
                    ),
                    segments = 12,
                    color = paintColor
                )
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-halfW * 1.06f, h * 0.34f, h * 0.76f, 0.05f, 0.03f, 0.02f),
                        MeshBuffer.LoftSliceX(-halfW * 0.88f, h * 0.32f, h * 0.50f, 0.06f, 0.04f, 0.02f)
                    ),
                    color = Color(0xFFFFC82C)
                )
                chassisMesh.addRoundedBox(-w * 0.38f, h * 0.34f, 0f, 0.28f, 0.05f, 0.92f, 0.02f, darkMetal)
            }

            ChassisType.LUNAR -> {
                chassisMesh.addSmoothLoftX(
                    slices = listOf(
                        MeshBuffer.LoftSliceX(-w * 0.46f, -h * 0.04f, h * 0.30f, bodyDepth * 0.46f, bodyDepth * 0.49f, 0.08f),
                        MeshBuffer.LoftSliceX(0f, -h * 0.04f, h * 0.32f, bodyDepth * 0.48f, bodyDepth * 0.52f, 0.08f),
                        MeshBuffer.LoftSliceX(w * 0.46f, -h * 0.04f, h * 0.28f, bodyDepth * 0.44f, bodyDepth * 0.48f, 0.08f)
                    ),
                    color = paintColor
                )
                chassisMesh.addRoundedBox(-w * 0.26f, h * 0.42f, 0f, w * 0.36f, h * 0.28f, bodyDepth * 0.82f, 0.06f, Color(0xFFFFC82C))
                chassisMesh.addCylinderZ(0f, h * 0.14f, 0f, 0.20f, bodyDepth * 1.08f, 14, Color(0xFF00E5FF), Color(0xFF00E5FF), 0.90f)
                chassisMesh.addSphere(w * 0.14f, h * 0.46f, 0f, 0.44f, 0.35f, bodyDepth * 0.39f, 8, 14, glassTint, 0.30f)
                chassisMesh.addCylinderY(-w * 0.36f, h * 0.52f, -0.24f, 0.04f, 0.03f, 0.48f, 10, silverMetal)
                chassisMesh.addSphere(-w * 0.38f, h * 1.02f, -0.24f, 0.18f, 0.10f, 0.18f, 6, 10, Color(0xFF00E5FF), 0.75f)
            }
        }

        if (driveMode.isAllWheelDrive && !chassisType.isSingleTrack) {
            chassisMesh.addRoundedBox(w * 0.33f, -h * 0.20f, 0f, 0.30f, 0.16f, bodyDepth * 0.74f, 0.04f, Color(0xFFFFC82C))
        }

        // Cockpit Seat, Steering Wheel & Smooth Driver Helmet
        val helmX = when (chassisType) {
            ChassisType.BUS -> halfW * 0.56f
            ChassisType.PLANE -> w * 0.06f
            ChassisType.HELI -> w * 0.18f
            ChassisType.SUPERCAR -> -0.06f
            else -> -0.10f
        }
        val helmY = when (chassisType) {
            ChassisType.MOTO, ChassisType.QUAD -> h * 0.74f
            ChassisType.BUS -> h * 0.54f
            ChassisType.SUPERCAR -> h * 0.54f
            ChassisType.PLANE -> h * 0.56f
            ChassisType.HELI -> h * 0.40f
            else -> h * 0.64f
        }
        if (chassisType != ChassisType.MOTO && chassisType != ChassisType.QUAD) {
            chassisMesh.addRoundedBox(helmX - 0.16f, helmY - 0.20f, 0f, 0.10f, 0.40f, 0.32f, 0.03f, carbonBlack)
        }
        chassisMesh.addSphere(helmX - 0.02f, helmY - 0.22f, 0f, 0.13f, 0.15f, 0.17f, 6, 10, darkMetal)
        if (!chassisType.isSingleTrack && chassisType != ChassisType.QUAD) {
            chassisMesh.addBeam(helmX + 0.14f, helmY - 0.22f, 0f, helmX + 0.26f, helmY - 0.12f, 0f, 0.05f, silverMetal)
            chassisMesh.addTorusZ(helmX + 0.14f, helmY - 0.12f, 0f, 0.10f, 0.02f, 12, 6, carbonBlack)
        }
        chassisMesh.addSphere(helmX, helmY, 0f, 0.18f, 0.18f, 0.16f, 8, 14, Color(0xFFF8FAFC))
        chassisMesh.addSphere(helmX + 0.08f, helmY + 0.01f, 0f, 0.12f, 0.10f, 0.14f, 6, 10, Color(0xFF00E5FF), 0.45f)

        // Bright LED Headlights & Taillights
        val lightOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-bodyDepth * 0.33f, bodyDepth * 0.33f)
        for (zLight in lightOffsets) {
            chassisMesh.addRoundedBox(halfW * 0.94f, h * 0.08f, zLight, 0.09f, 0.13f, 0.18f, 0.025f, Color(0xFFFFF59D), 0.95f)
            chassisMesh.addRoundedBox(-halfW * 0.94f, h * 0.10f, zLight, 0.09f, 0.11f, 0.18f, 0.025f, Color(0xFFFF3B5C), 0.92f)
        }

        // Aero Modules
        when (aeroModule) {
            AeroModule.NONE -> Unit
            AeroModule.REAR_WING -> {
                val wingZ = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-bodyDepth * 0.30f, bodyDepth * 0.30f)
                val wingSpanZ = if (chassisType.isSingleTrack) 0.56f else bodyDepth * 1.04f
                for (zP in wingZ) {
                    chassisMesh.addBeam(-halfW * 0.72f, h * 0.26f, zP, -halfW * 0.96f, h * 0.82f, zP, 0.065f, carbonBlack)
                }
                if (!chassisType.isSingleTrack) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        chassisMesh.addRoundedBox(-halfW * 0.98f, h * 0.84f, side * bodyDepth * 0.52f, 0.44f, 0.24f, 0.05f, 0.02f, paintColor)
                    }
                }
                chassisMesh.addRoundedBox(-halfW * 0.96f, h * 0.80f, 0f, 0.38f, 0.06f, wingSpanZ, 0.02f, carbonBlack)
                chassisMesh.addRoundedBox(-halfW * 1.04f, h * 0.88f, 0f, 0.22f, 0.05f, wingSpanZ * 0.98f, 0.015f, darkMetal)
            }
            AeroModule.ROLL_SHIELD -> {
                val cageNeon = Color(0xFF00E5FF)
                val cageZ = if (chassisType.isSingleTrack) floatArrayOf(-0.20f, 0.20f) else floatArrayOf(-bodyDepth * 0.45f, bodyDepth * 0.45f)
                val cageSpan = if (chassisType.isSingleTrack) 0.42f else bodyDepth * 0.94f
                for (zC in cageZ) {
                    chassisMesh.addCurvedTube(
                        listOf(
                            Triple(-halfW * 0.82f, h * 0.18f, zC),
                            Triple(-w * 0.42f, h * 0.78f, zC),
                            Triple(-w * 0.18f, h * 0.96f, zC),
                            Triple(w * 0.22f, h * 0.92f, zC),
                            Triple(halfW * 0.62f, h * 0.58f, zC),
                            Triple(halfW * 0.84f, h * 0.16f, zC)
                        ),
                        thickness = 0.08f,
                        color = silverMetal
                    )
                }
                chassisMesh.addRoundedBox(0f, h * 0.94f, 0f, 0.14f, 0.07f, cageSpan, 0.025f, cageNeon, 0.65f)
            }
        }

        // Boost / Exhaust Modules
        when (boostModule) {
            BoostModule.STOCK -> {
                val zEx = if (chassisType.isSingleTrack) 0.16f else -0.22f
                chassisMesh.addCylinderZ(-halfW * 0.98f, -h * 0.06f, zEx, 0.06f, 0.24f, 10, silverMetal, carbonBlack)
            }
            BoostModule.TWIN_TURBO -> {
                val turboZ = if (chassisType.isSingleTrack) floatArrayOf(-0.14f, 0.14f) else floatArrayOf(-0.26f, 0.26f)
                for (zT in turboZ) {
                    chassisMesh.addLoftCylinderX(
                        listOf(
                            MeshBuffer.CylinderSliceX(-halfW * 1.12f, -h * 0.02f, 0.06f, 0.06f),
                            MeshBuffer.CylinderSliceX(-halfW * 0.82f, -h * 0.02f, 0.075f, 0.075f)
                        ),
                        segments = 10,
                        color = silverMetal
                    )
                    chassisMesh.addCylinderZ(-halfW * 0.80f, h * 0.16f, zT * 0.7f, 0.10f, 0.10f, 12, Color(0xFFFFC82C), darkMetal)
                }
            }
            BoostModule.NITRO_JET -> {
                chassisMesh.addLoftCylinderX(
                    listOf(
                        MeshBuffer.CylinderSliceX(-halfW * 1.20f, 0.02f, 0.15f, 0.15f),
                        MeshBuffer.CylinderSliceX(-halfW * 0.84f, 0.02f, 0.18f, 0.18f)
                    ),
                    segments = 14,
                    color = carbonBlack
                )
                chassisMesh.addCylinderZ(-halfW * 1.18f, 0.02f, 0f, 0.12f, 0.10f, 14, darkMetal, Color(0xFF00E5FF), 0.95f)
            }
        }

        // Special Gadgets (Heavy Ram / Thruster Jump / Magnet Coil)
        when (gadgetModule) {
            GadgetModule.NONE -> Unit
            GadgetModule.HEAVY_RAM -> {
                val ramX = halfW * 1.04f
                val ramW = if (chassisType.isSingleTrack) 0.42f else bodyDepth * 1.02f
                chassisMesh.addRoundedBox(ramX, -h * 0.02f, 0f, 0.34f, h * 0.38f, ramW, 0.05f, Color(0xFF334155))
                chassisMesh.addRoundedBox(ramX + 0.14f, -h * 0.06f, 0f, 0.16f, h * 0.24f, ramW * 1.04f, 0.04f, silverMetal)
                val toothOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-ramW * 0.34f, 0f, ramW * 0.34f)
                for (tz in toothOffsets) {
                    chassisMesh.addRoundedBox(ramX + 0.21f, -h * 0.08f, tz, 0.12f, 0.10f, 0.10f, 0.02f, Color(0xFFFFC82C), 0.65f)
                }
            }
            GadgetModule.THRUSTER_JUMP -> {
                val thrZ = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-bodyDepth * 0.36f, bodyDepth * 0.36f)
                for (tz in thrZ) {
                    for (tx in floatArrayOf(-0.34f, 0.34f)) {
                        chassisMesh.addCylinderY(tx, -h * 0.26f, tz, 0.09f, 0.12f, 0.22f, 10, darkMetal)
                        chassisMesh.addSphere(tx, -h * 0.29f, tz, 0.08f, 0.06f, 0.08f, 4, 8, Color(0xFF00E5FF), 0.92f)
                    }
                }
            }
            GadgetModule.MAGNET_COIL -> {
                val roofY = h * 0.88f
                chassisMesh.addCylinderY(-0.08f, roofY, 0f, 0.14f, 0.14f, 0.10f, 12, carbonBlack)
                chassisMesh.addTorusZ(-0.08f, roofY + 0.14f, 0f, 0.16f, 0.045f, 14, 8, Color(0xFFEF4444))
                for (cz in floatArrayOf(-0.14f, 0.14f)) {
                    chassisMesh.addSphere(-0.08f, roofY + 0.28f, cz, 0.06f, 0.06f, 0.06f, 4, 8, Color(0xFFFFC82C), 0.95f)
                }
            }
            GadgetModule.REPAIR_DRONE, GadgetModule.LOOT_DRONE, GadgetModule.BOOST_DRONE -> {
                val roofY = h * 0.92f
                val droneColor = when (gadgetModule) {
                    GadgetModule.REPAIR_DRONE -> Color(0xFF1FE074)
                    GadgetModule.LOOT_DRONE -> Color(0xFFFFC82C)
                    else -> Color(0xFF00E5FF)
                }
                chassisMesh.addCylinderY(0f, roofY, 0f, 0.12f, 0.12f, 0.08f, 12, carbonBlack)
                chassisMesh.addSphere(0f, roofY + 0.16f, 0f, 0.14f, 0.14f, 0.14f, 6, 12, droneColor, 0.95f)
            }
        }
    }

    private fun addFenderArch(
        mesh: MeshBuffer,
        cx: Float,
        cy: Float,
        z: Float,
        archRadius: Float,
        depth: Float,
        thickness: Float,
        color: Color
    ) {
        val segs = 7
        val pts = ArrayList<Triple<Float, Float, Float>>(segs + 1)
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * PI.toFloat()
            pts.add(Triple(cx + cos(a) * archRadius, cy + sin(a) * archRadius, z))
        }
        for (i in 0 until pts.lastIndex) {
            val p0 = pts[i]; val p1 = pts[i + 1]
            val dx = p1.first - p0.first
            val dy = p1.second - p0.second
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
            val nx = -dy / len * thickness
            val ny = dx / len * thickness
            val hz = depth * 0.5f
            mesh.addQuad(
                p0.first, p0.second, z + hz,
                p1.first, p1.second, z + hz,
                p1.first + nx, p1.second + ny, z + hz,
                p0.first + nx, p0.second + ny, z + hz,
                color
            )
            mesh.addQuad(
                p0.first + nx, p0.second + ny, z + hz,
                p1.first + nx, p1.second + ny, z + hz,
                p1.first + nx, p1.second + ny, z - hz,
                p0.first + nx, p0.second + ny, z - hz,
                color
            )
            mesh.addQuad(
                p1.first, p1.second, z - hz,
                p0.first, p0.second, z - hz,
                p0.first + nx, p0.second + ny, z - hz,
                p1.first + nx, p1.second + ny, z - hz,
                color
            )
        }
    }

    private fun buildWheelMesh() {
        wheelMesh.clear()
        val r = wheelType.radiusMeters
        val baseWidth = when (wheelType) {
            WheelType.MONSTER_KNOBBY -> 0.54f
            WheelType.SLICK -> 0.38f
            else -> 0.42f
        }
        val width = if (chassisType.isSingleTrack) (baseWidth * 0.62f).coerceIn(0.24f, 0.30f) else baseWidth
        val tireColor = when (wheelType) {
            WheelType.ARCTIC_SPIKED -> Color(0xFF283446)
            else -> Color(0xFF171C24)
        }
        val sideWallColor = Color(0xFF262E3D)
        val rimColor = when (wheelType) {
            WheelType.GYRO_NEON -> Color(0xFF00E5FF)
            WheelType.SLICK -> paintColor
            else -> Color(0xFFD6E0EE)
        }
        val rimEmissive = if (wheelType == WheelType.GYRO_NEON) 0.78f else 0f

        // Rounded rubber tire shoulders (torus) + central tread belt for authentic balloon sidewall profile
        val sidewallR = (width * 0.24f).coerceIn(0.06f, 0.13f)
        wheelMesh.addCylinderZ(0f, 0f, 0f, r, width * 0.72f, 24, tireColor, sideWallColor)
        wheelMesh.addTorusZ(0f, 0f, width * 0.26f, r - sidewallR, sidewallR, 24, 8, tireColor)
        wheelMesh.addTorusZ(0f, 0f, -width * 0.26f, r - sidewallR, sidewallR, 24, 8, tireColor)

        // Recessed alloy rim + polished outer lip ring + visible brake caliper
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.58f, width + 0.02f, 18, Color(0xFF475569), rimColor, rimEmissive)
        wheelMesh.addTorusZ(0f, 0f, width * 0.48f, r * 0.55f, 0.028f, 18, 6, silverMetal, rimEmissive * 0.5f)
        wheelMesh.addTorusZ(0f, 0f, -width * 0.48f, r * 0.55f, 0.028f, 18, 6, silverMetal, rimEmissive * 0.5f)
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.42f, width + 0.03f, 16, silverMetal, Color(0xFF94A3B8))
        wheelMesh.addRoundedBox(r * 0.28f, r * 0.12f, width * 0.49f, r * 0.18f, r * 0.24f, 0.05f, 0.02f, Color(0xFFFF6B1A))
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.16f, width + 0.07f, 12, darkMetal, rimColor, rimEmissive)

        val spokes = 5
        for (i in 0 until spokes) {
            val a = (i.toFloat() / spokes) * 2f * PI.toFloat()
            val sx = cos(a) * r * 0.52f
            val sy = sin(a) * r * 0.52f
            wheelMesh.addBeam(0f, 0f, width * 0.515f, sx, sy, width * 0.515f, r * 0.12f, darkMetal)
            wheelMesh.addBeam(0f, 0f, -width * 0.515f, sx, sy, -width * 0.515f, r * 0.12f, darkMetal)
        }

        val lugs = when (wheelType) {
            WheelType.SLICK -> 10
            WheelType.MONSTER_KNOBBY -> 18
            else -> 16
        }
        for (i in 0 until lugs) {
            val a = (i.toFloat() / lugs) * 2f * PI.toFloat()
            val lx = cos(a) * (r + 0.016f)
            val ly = sin(a) * (r + 0.016f)
            if (wheelType == WheelType.ARCTIC_SPIKED) {
                wheelMesh.addSphere(lx, ly, width * 0.25f, 0.042f, 0.042f, 0.042f, 3, 5, silverMetal)
                wheelMesh.addSphere(lx, ly, -width * 0.25f, 0.042f, 0.042f, 0.042f, 3, 5, silverMetal)
            } else if (wheelType == WheelType.SLICK) {
                // High-contrast radial sidewall shoulder chevrons so spinning motion reads crisply
                wheelMesh.addRoundedBox(lx * 0.96f, ly * 0.96f, width * 0.34f, 0.055f, 0.055f, 0.06f, 0.015f, paintColor)
                wheelMesh.addRoundedBox(lx * 0.96f, ly * 0.96f, -width * 0.34f, 0.055f, 0.055f, 0.06f, 0.015f, paintColor)
            } else {
                val zShift = if (i % 2 == 0) width * 0.19f else -width * 0.19f
                val lugSz = if (wheelType == WheelType.MONSTER_KNOBBY) 0.12f else 0.085f
                wheelMesh.addRoundedBox(lx, ly, zShift, lugSz, lugSz, width * 0.44f, 0.025f, Color(0xFF0A0E14))
            }
        }
    }

    private fun buildBrakeGlowMesh() {
        brakeGlowMesh.clear()
        val r = wheelType.radiusMeters
        val baseWidth = when (wheelType) {
            WheelType.MONSTER_KNOBBY -> 0.54f
            WheelType.SLICK -> 0.38f
            else -> 0.42f
        }
        val width = if (chassisType.isSingleTrack) (baseWidth * 0.62f).coerceIn(0.24f, 0.30f) else baseWidth
        brakeGlowMesh.addTorusZ(0f, 0f, width * 0.48f, r * 0.34f, 0.045f, 16, 6, Color(0xFFFF4500), emissive = 1.0f)
        brakeGlowMesh.addTorusZ(0f, 0f, -width * 0.48f, r * 0.34f, 0.045f, 16, 6, Color(0xFFFF4500), emissive = 1.0f)
    }

    private fun buildDriverMesh() {
        driverMesh.clear()
        val suitCol = Color(0xFF1E293B)
        val helmetCol = Color(0xFFF8FAFC)
        val visorCol = Color(0xFF00E5FF)
        // Racing torso & shoulders
        driverMesh.addRoundedBox(0f, 0.16f, 0f, 0.24f, 0.34f, 0.34f, 0.06f, suitCol)
        driverMesh.addRoundedBox(0.02f, 0.24f, 0f, 0.25f, 0.08f, 0.36f, 0.02f, paintColor)
        // Arms gripping wheel/bars
        for (side in floatArrayOf(-1f, 1f)) {
            driverMesh.addBeam(0.02f, 0.28f, side * 0.16f, 0.24f, 0.26f, side * 0.12f, 0.055f, suitCol)
        }
        // Steering wheel / handlebar grip
        driverMesh.addTorusZ(0.27f, 0.26f, 0f, 0.11f, 0.025f, 12, 6, carbonBlack)
        // Racing helmet + aerodynamic visor
        driverMesh.addSphere(0.01f, 0.48f, 0f, 0.15f, 0.16f, 0.14f, 6, 10, helmetCol)
        driverMesh.addRoundedBox(0.09f, 0.48f, 0f, 0.11f, 0.08f, 0.22f, 0.03f, visorCol, emissive = 0.65f)
        driverMesh.addRoundedBox(-0.04f, 0.56f, 0f, 0.14f, 0.04f, 0.10f, 0.015f, paintColor)
    }

    private fun buildGlassMesh() {
        glassMesh.clear()
        val w = chassisType.chassisWidth
        val h = chassisType.chassisHeight
        val tint = Color(0xFF38BDF8)
        when (chassisType) {
            ChassisType.BUGGY -> {
                glassMesh.addRoundedBox(w * 0.24f, h * 0.54f, 0f, 0.08f, h * 0.34f, bodyDepth * 0.72f, 0.02f, tint, emissive = 0.25f)
            }
            ChassisType.MOTO, ChassisType.QUAD -> {
                glassMesh.addRoundedBox(w * 0.30f, h * 0.56f, 0f, 0.12f, 0.18f, 0.28f, 0.02f, tint, emissive = 0.30f)
            }
            ChassisType.PLANE -> {
                glassMesh.addSphere(w * 0.02f, h * 0.52f, 0f, 0.52f, 0.28f, 0.34f, 5, 10, tint, emissive = 0.28f)
            }
            ChassisType.HELI -> {
                glassMesh.addSphere(w * 0.22f, h * 0.44f, 0f, 0.66f, 0.44f, 0.48f, 6, 12, tint, emissive = 0.30f)
            }
            ChassisType.BUS -> {
                glassMesh.addRoundedBox(w * 0.44f, h * 0.56f, 0f, 0.14f, h * 0.34f, bodyDepth * 0.84f, 0.04f, tint, emissive = 0.25f)
            }
            else -> {
                // Glossy translucent sunstrip / canopy dome on off-road & race cabs
                glassMesh.addRoundedBox(w * 0.12f, h * 0.62f, 0f, w * 0.22f, h * 0.22f, bodyDepth * 0.74f, 0.04f, tint, emissive = 0.24f)
            }
        }
    }

    private fun buildCoiloverStrutMesh() {
        strutMesh.clear()
        val springColor = when (suspensionKit) {
            SuspensionKit.STANDARD -> Color(0xFF94A3B8)
            SuspensionKit.LONG_TRAVEL -> Color(0xFFFF6B1A)
            SuspensionKit.TRACK_STIFF -> Color(0xFF00E5FF)
        }
        strutMesh.addCylinderY(0f, 0.0f, 0f, 0.045f, 0.045f, 0.58f, 10, silverMetal)
        strutMesh.addCylinderY(0f, 0.48f, 0f, 0.075f, 0.075f, 0.52f, 10, darkMetal)
        for (c in 0..4) {
            val cy = 0.24f + c * 0.12f
            strutMesh.addRingY(0f, cy, 0f, 0.095f, 0.024f, 10, springColor)
        }
    }

    private fun buildFlameMesh() {
        flameMesh.clear()
        val startX = -chassisType.chassisWidth * 0.55f
        flameMesh.addLoftCylinderX(
            slices = listOf(
                MeshBuffer.CylinderSliceX(startX - 1.22f, 0.02f, 0.02f, 0.02f),
                MeshBuffer.CylinderSliceX(startX - 0.62f, 0.02f, 0.16f, 0.16f),
                MeshBuffer.CylinderSliceX(startX - 0.05f, 0.02f, 0.12f, 0.12f)
            ),
            segments = 10,
            color = exhaustFlameColor,
            emissive = 1.0f
        )
        val innerCore = Color(
            red = (exhaustFlameColor.red * 0.35f + 0.65f).coerceIn(0f, 1f),
            green = (exhaustFlameColor.green * 0.35f + 0.65f).coerceIn(0f, 1f),
            blue = (exhaustFlameColor.blue * 0.35f + 0.65f).coerceIn(0f, 1f)
        )
        flameMesh.addLoftCylinderX(
            slices = listOf(
                MeshBuffer.CylinderSliceX(startX - 0.72f, 0.02f, 0.01f, 0.01f),
                MeshBuffer.CylinderSliceX(startX - 0.10f, 0.02f, 0.08f, 0.08f)
            ),
            segments = 8,
            color = innerCore,
            emissive = 1.0f
        )
    }

    private fun buildUnderglowMesh() {
        underglowMesh.clear()
        val halfW = chassisType.chassisWidth * 0.44f
        val zHalf = (bodyDepth * 0.54f).coerceAtLeast(0.32f)
        val yStrip = -chassisType.chassisHeight * 0.24f
        // Side neon light tubes tucked beneath the rocker panels
        if (!chassisType.isSingleTrack) {
            underglowMesh.addRoundedBox(0f, yStrip, zHalf * 0.88f, halfW * 1.68f, 0.045f, 0.055f, 0.015f, neonGlowColor, emissive = 1.0f)
            underglowMesh.addRoundedBox(0f, yStrip, -zHalf * 0.88f, halfW * 1.68f, 0.045f, 0.055f, 0.015f, neonGlowColor, emissive = 1.0f)
        } else {
            underglowMesh.addRoundedBox(0f, yStrip, 0f, halfW * 1.45f, 0.045f, 0.09f, 0.015f, neonGlowColor, emissive = 1.0f)
        }
        // Soft downward radial ground halo plane beneath chassis
        val r = neonGlowColor.red; val g = neonGlowColor.green; val b = neonGlowColor.blue
        val yHalo = yStrip - 0.12f
        val haloW = chassisType.chassisWidth * 0.62f
        val haloZ = maxOf(0.85f, wheelTrackZ * 1.45f)
        underglowMesh.addVertex(-haloW, yHalo, -haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(haloW, yHalo, -haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(0f, yHalo, 0f, 0f, 1f, 0f, r, g, b, 0.88f)

        underglowMesh.addVertex(haloW, yHalo, -haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(haloW, yHalo, haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(0f, yHalo, 0f, 0f, 1f, 0f, r, g, b, 0.88f)

        underglowMesh.addVertex(haloW, yHalo, haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(-haloW, yHalo, haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(0f, yHalo, 0f, 0f, 1f, 0f, r, g, b, 0.88f)

        underglowMesh.addVertex(-haloW, yHalo, haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(-haloW, yHalo, -haloZ, 0f, 1f, 0f, r, g, b, 0.0f)
        underglowMesh.addVertex(0f, yHalo, 0f, 0f, 1f, 0f, r, g, b, 0.88f)
    }

    private fun buildShadowMesh() {
        shadowMesh.clear()
        val w = chassisType.chassisWidth * 1.12f
        val d = maxOf(1.15f, wheelTrackZ * 2.55f)
        shadowMesh.addSoftShadowDisc(0f, 0.01f, 0f, w * 0.5f, d * 0.5f, segments = 18)
    }

    private fun buildHeadlightBeams() {
        headlightBeamMesh.clear()
        val halfW = chassisType.chassisWidth * 0.5f
        val h = chassisType.chassisHeight
        val beamCol = Color(0xFFFFF8C5)
        val br = beamCol.red; val bg = beamCol.green; val bb = beamCol.blue
        val beamZOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-bodyDepth * 0.33f, bodyDepth * 0.33f)
        for (zC in beamZOffsets) {
            val xStart = halfW * 0.96f
            val xEnd = xStart + 6.8f
            val yStart = h * 0.08f
            val yEnd = yStart - 0.45f
            // Smoothly attenuated volumetric cone (emissive 0.85 -> 0.0 along distance)
            headlightBeamMesh.addVertex(xStart, yStart + 0.05f, zC - 0.10f, 0f, 1f, 0f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xStart, yStart + 0.05f, zC + 0.10f, 0f, 1f, 0f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xEnd, yEnd + 0.55f, zC + 0.88f, 0f, 1f, 0f, br, bg, bb, 0.0f)

            headlightBeamMesh.addVertex(xStart, yStart + 0.05f, zC - 0.10f, 0f, 1f, 0f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xEnd, yEnd + 0.55f, zC + 0.88f, 0f, 1f, 0f, br, bg, bb, 0.0f)
            headlightBeamMesh.addVertex(xEnd, yEnd + 0.55f, zC - 0.88f, 0f, 1f, 0f, br, bg, bb, 0.0f)

            headlightBeamMesh.addVertex(xStart, yStart - 0.06f, zC + 0.10f, 0f, 0f, 1f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xStart, yStart + 0.06f, zC + 0.10f, 0f, 0f, 1f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xEnd, yEnd + 0.65f, zC + 0.84f, 0f, 0f, 1f, br, bg, bb, 0.0f)

            headlightBeamMesh.addVertex(xStart, yStart - 0.06f, zC + 0.10f, 0f, 0f, 1f, br, bg, bb, 0.85f)
            headlightBeamMesh.addVertex(xEnd, yEnd + 0.65f, zC + 0.84f, 0f, 0f, 1f, br, bg, bb, 0.0f)
            headlightBeamMesh.addVertex(xEnd, yEnd - 0.75f, zC + 0.84f, 0f, 0f, 1f, br, bg, bb, 0.0f)
        }
    }

    private fun buildAntennaMesh() {
        antennaMesh.clear()
        antennaMesh.addCylinderY(0f, 0f, 0f, 0.025f, 0.012f, 0.95f, 8, carbonBlack)
        antennaMesh.addSphere(0f, 0.97f, 0f, 0.055f, 0.055f, 0.055f, 5, 8, Color(0xFFFF6B1A), 0.95f)
    }

    private fun buildRotorMeshes() {
        rotorMesh.clear()
        tailRotorMesh.clear()
        when (chassisType) {
            ChassisType.PLANE -> {
                rotorMesh.addRoundedBox(0f, 0f, 0f, 0.12f, 1.38f, 0.09f, 0.03f, darkMetal)
                rotorMesh.addRoundedBox(0f, 0.62f, 0f, 0.13f, 0.14f, 0.10f, 0.02f, Color(0xFFFFC82C), 0.65f)
                rotorMesh.addRoundedBox(0f, -0.62f, 0f, 0.13f, 0.14f, 0.10f, 0.02f, Color(0xFFFFC82C), 0.65f)
                rotorMesh.addCylinderZ(0f, 0f, 0f, 0.11f, 0.14f, 12, silverMetal, Color(0xFFFF3B5C))
            }
            ChassisType.HELI -> {
                rotorMesh.addRoundedBox(0f, 0f, 0f, 3.30f, 0.035f, 0.18f, 0.015f, carbonBlack)
                rotorMesh.addRoundedBox(0f, 0f, 0f, 0.18f, 0.035f, 3.30f, 0.015f, carbonBlack)
                rotorMesh.addRoundedBox(1.52f, 0f, 0f, 0.24f, 0.04f, 0.19f, 0.015f, Color(0xFFFFC82C), 0.70f)
                rotorMesh.addRoundedBox(-1.52f, 0f, 0f, 0.24f, 0.04f, 0.19f, 0.015f, Color(0xFFFFC82C), 0.70f)
                rotorMesh.addRoundedBox(0f, 0f, 1.52f, 0.19f, 0.04f, 0.24f, 0.015f, Color(0xFFFFC82C), 0.70f)
                rotorMesh.addRoundedBox(0f, 0f, -1.52f, 0.19f, 0.04f, 0.24f, 0.015f, Color(0xFFFFC82C), 0.70f)
                rotorMesh.addCylinderY(0f, -0.04f, 0f, 0.14f, 0.12f, 0.10f, 12, silverMetal)

                tailRotorMesh.addRoundedBox(0f, 0f, 0f, 0.08f, 0.72f, 0.05f, 0.015f, silverMetal)
                tailRotorMesh.addRoundedBox(0f, 0.30f, 0f, 0.09f, 0.10f, 0.06f, 0.015f, Color(0xFFFF3B5C), 0.70f)
                tailRotorMesh.addRoundedBox(0f, -0.30f, 0f, 0.09f, 0.10f, 0.06f, 0.015f, Color(0xFFFF3B5C), 0.70f)
            }
            else -> Unit
        }
    }

    fun draw(
        shader: ShaderProgram,
        matrix: MatrixStack,
        chassisX: Float,
        chassisY: Float,
        angleRad: Float,
        rearWheelX: Float,
        rearWheelY: Float,
        frontWheelX: Float,
        frontWheelY: Float,
        wheelRotationRad: Float,
        isNitroActive: Boolean,
        timeSec: Float,
        groundYUnderVehicle: Float? = null,
        speedMs: Float = 0f,
        headlightAlpha: Float = 0.14f,
        brakeGlow: Float = 0f,
        dirtFactor: Float = 0f,
        dirtColor: Color = Color(0xFF5C4033),
        lightDirX: Float = 0.48f,
        lightDirY: Float = 0.86f
    ) {
        val angleDeg = angleRad * (180f / PI.toFloat())
        val wheelDeg = -wheelRotationRad * (180f / PI.toFloat())

        // 0. Directional Projected Ground Shadow + Soft Contact Shadow (MAT_SHADOW)
        if (groundYUnderVehicle != null) {
            val heightAbove = (chassisY - groundYUnderVehicle).coerceIn(0.2f, 5.5f)
            val shadowAlpha = (0.60f - heightAbove * 0.085f).coerceIn(0.12f, 0.56f)
            val sunRatioX = -(lightDirX / lightDirY.coerceAtLeast(0.35f)).coerceIn(-0.85f, 0.85f)
            val dirOffsetX = sunRatioX * (heightAbove * 0.52f)
            val dirOffsetZ = -0.22f * (heightAbove * 0.45f)

            shader.setMaterialMode(ShaderProgram.MAT_SHADOW)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(shader.uAlpha, shadowAlpha)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX + dirOffsetX, groundYUnderVehicle + 0.03f, dirOffsetZ)
            val slopeDeg = atan2(frontWheelY - rearWheelY, (frontWheelX - rearWheelX).coerceAtLeast(0.4f)) * (180f / PI.toFloat())
            Matrix.rotateM(matrix.model, 0, slopeDeg, 0f, 0f, 1f)
            val stretchX = (1.0f + abs(sunRatioX) * 0.16f).coerceAtMost(1.22f)
            Matrix.scaleM(matrix.model, 0, stretchX, 1f, 1f)
            uploadAndDraw(shader, matrix, shadowMesh)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(shader.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 1. Sculpted 3D Chassis, Animated Driver, Wheels, Brake Discs & Antenna with Clearcoat + Dirt Shader
        shader.setMaterialMode(ShaderProgram.MAT_VEHICLE)
        GLES20.glUniform1f(shader.uDirtFactor, dirtFactor.coerceIn(0f, 1f))
        GLES20.glUniform3f(shader.uDirtColor, dirtColor.red, dirtColor.green, dirtColor.blue)

        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, chassisMesh)

        // 1a. Animated Racing Driver (leans dynamically with speed & impacts)
        val halfW = chassisType.chassisWidth * 0.5f
        val h = chassisType.chassisHeight
        val driverSeatX = when (chassisType) {
            ChassisType.BUGGY -> -wOffsetSeat(0.06f)
            ChassisType.MOTO, ChassisType.QUAD -> -wOffsetSeat(0.08f)
            ChassisType.BUS -> halfW * 0.62f
            ChassisType.PLANE -> -wOffsetSeat(0.04f)
            ChassisType.HELI -> halfW * 0.12f
            else -> -wOffsetSeat(0.02f)
        }
        val driverSeatY = when (chassisType) {
            ChassisType.MOTO -> h * 0.36f
            ChassisType.QUAD -> h * 0.44f
            ChassisType.BUS -> h * 0.24f
            else -> h * 0.26f
        }
        val driverLeanDeg = (-speedMs * 0.55f).coerceIn(-14f, 14f) + sin(timeSec * 9f) * 1.8f
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        Matrix.translateM(matrix.model, 0, driverSeatX, driverSeatY, 0f)
        Matrix.rotateM(matrix.model, 0, driverLeanDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, driverMesh)

        // Spinning propellers / helicopter rotors
        val rotorSpeedScale = 1f + (abs(speedMs) * 0.12f)
        when (chassisType) {
            ChassisType.PLANE -> {
                val spinDeg = (timeSec * 1450f * rotorSpeedScale) % 360f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
                Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
                Matrix.translateM(matrix.model, 0, halfW * 1.04f, h * 0.14f, 0f)
                Matrix.rotateM(matrix.model, 0, spinDeg, 1f, 0f, 0f)
                uploadAndDraw(shader, matrix, rotorMesh)
            }
            ChassisType.HELI -> {
                val mainSpinDeg = (timeSec * 1150f * rotorSpeedScale) % 360f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
                Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
                Matrix.translateM(matrix.model, 0, 0f, h * 1.15f, 0f)
                Matrix.rotateM(matrix.model, 0, mainSpinDeg, 0f, 1f, 0f)
                uploadAndDraw(shader, matrix, rotorMesh)

                val tailSpinDeg = (timeSec * 1650f * rotorSpeedScale) % 360f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
                Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
                Matrix.translateM(matrix.model, 0, -halfW * 1.02f, h * 0.46f, 0.16f)
                Matrix.rotateM(matrix.model, 0, tailSpinDeg, 0f, 0f, 1f)
                uploadAndDraw(shader, matrix, tailRotorMesh)
            }
            else -> Unit
        }

        // Dynamic flexing whip antenna mounted on off-road rear deck
        if (chassisType != ChassisType.PLANE && chassisType != ChassisType.HELI && chassisType != ChassisType.BUS && !chassisType.isSingleTrack) {
            val antLocalX = -chassisType.chassisWidth * 0.36f
            val antLocalY = chassisType.chassisHeight * 0.34f
            val antLocalZ = -0.36f
            val flexDeg = (speedMs * 2.1f).coerceIn(-12f, 44f) + sin(timeSec * 14f) * 3.5f
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
            Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
            Matrix.translateM(matrix.model, 0, antLocalX, antLocalY, antLocalZ)
            Matrix.rotateM(matrix.model, 0, flexDeg, 0f, 0f, 1f)
            uploadAndDraw(shader, matrix, antennaMesh)
        }

        // 2. Neon Underglow Kit + Animated Nitro Jet Flame
        shader.setMaterialMode(ShaderProgram.MAT_EFFECT)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        val underglowPulse = (0.70f + 0.16f * sin(timeSec * 4.5f)).coerceIn(0.4f, 0.95f)
        GLES20.glUniform1f(shader.uAlpha, underglowPulse)
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, underglowMesh)

        if (isNitroActive) {
            val pulse = 0.85f + 0.35f * sin(timeSec * 38f)
            GLES20.glUniform1f(shader.uAlpha, 0.92f)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
            Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
            Matrix.scaleM(matrix.model, 0, pulse, 0.9f + pulse * 0.15f, 1f)
            uploadAndDraw(shader, matrix, flameMesh)
        }
        GLES20.glDepthMask(true)
        GLES20.glUniform1f(shader.uAlpha, 1.0f)
        GLES20.glDisable(GLES20.GL_BLEND)
        shader.setMaterialMode(ShaderProgram.MAT_VEHICLE)

        // 3. 3D Wheels + Glowing Brake Disc Rotors when Braking
        val wheelZOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-wheelTrackZ, wheelTrackZ)
        for (zSide in wheelZOffsets) {
            drawWheelAt(shader, matrix, rearWheelX, rearWheelY, zSide, wheelDeg)
            drawWheelAt(shader, matrix, frontWheelX, frontWheelY, zSide, wheelDeg)
        }
        if (brakeGlow > 0.05f) {
            shader.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUniform1f(shader.uAlpha, (brakeGlow * 0.92f).coerceIn(0f, 1f))
            for (zSide in wheelZOffsets) {
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, rearWheelX, rearWheelY, zSide)
                uploadAndDraw(shader, matrix, brakeGlowMesh)

                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, frontWheelX, frontWheelY, zSide)
                uploadAndDraw(shader, matrix, brakeGlowMesh)
            }
            GLES20.glUniform1f(shader.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
            shader.setMaterialMode(ShaderProgram.MAT_VEHICLE)
        }

        // 4. Coilover Shock Struts
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)
        val halfWB = chassisType.wheelBase * 0.45f
        val anchorLocalY = -0.04f
        val rearAX = chassisX + (-halfWB) * cosA - anchorLocalY * sinA
        val rearAY = chassisY + (-halfWB) * sinA + anchorLocalY * cosA
        val frontAX = chassisX + (halfWB) * cosA - anchorLocalY * sinA
        val frontAY = chassisY + (halfWB) * sinA + anchorLocalY * cosA

        val strutZOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-wheelTrackZ * 0.80f, wheelTrackZ * 0.80f)
        for (zSide in strutZOffsets) {
            drawStrutBetween(shader, matrix, rearWheelX, rearWheelY, zSide, rearAX, rearAY)
            drawStrutBetween(shader, matrix, frontWheelX, frontWheelY, zSide, frontAX, frontAY)
        }

        // 4b. Translucent Specular Glass Canopy / Windshield Overlay
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uAlpha, 0.46f)
        GLES20.glUniform1f(shader.uDirtFactor, 0f)
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, glassMesh)
        GLES20.glDepthMask(true)
        GLES20.glUniform1f(shader.uAlpha, 1.0f)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 5. Volumetric 3D Headlight Beams
        if (headlightAlpha > 0.01f) {
            shader.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(shader.uAlpha, headlightAlpha)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
            Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
            uploadAndDraw(shader, matrix, headlightBeamMesh)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(shader.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        GLES20.glUniform1f(shader.uDirtFactor, 0f)
        shader.setMaterialMode(ShaderProgram.MAT_TERRAIN)
    }

    fun drawGhost(
        shader: ShaderProgram,
        matrix: MatrixStack,
        chassisX: Float,
        chassisY: Float,
        angleRad: Float,
        timeSec: Float
    ) {
        val angleDeg = angleRad * (180f / PI.toFloat())
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)
        val halfWB = chassisType.wheelBase * 0.5f
        val wheelOffsetY = -suspensionKit.travelMeters * 0.85f
        val rearWX = chassisX + (-halfWB) * cosA - wheelOffsetY * sinA
        val rearWY = chassisY + (-halfWB) * sinA + wheelOffsetY * cosA
        val frontWX = chassisX + halfWB * cosA - wheelOffsetY * sinA
        val frontWY = chassisY + halfWB * sinA + wheelOffsetY * cosA
        val wheelDeg = -(chassisX * 42f)

        shader.setMaterialMode(ShaderProgram.MAT_VEHICLE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uDirtFactor, 0f)
        GLES20.glUniform1f(shader.uAlpha, 0.34f + 0.08f * sin(timeSec * 5f))

        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, chassisMesh)

        val wheelZOffsets = if (chassisType.isSingleTrack) floatArrayOf(0f) else floatArrayOf(-wheelTrackZ, wheelTrackZ)
        for (zSide in wheelZOffsets) {
            drawWheelAt(shader, matrix, rearWX, rearWY, zSide, wheelDeg)
            drawWheelAt(shader, matrix, frontWX, frontWY, zSide, wheelDeg)
        }

        GLES20.glDepthMask(true)
        GLES20.glUniform1f(shader.uAlpha, 1.0f)
        GLES20.glDisable(GLES20.GL_BLEND)
        shader.setMaterialMode(ShaderProgram.MAT_TERRAIN)
    }

    private fun wOffsetSeat(fraction: Float): Float = chassisType.chassisWidth * fraction

    private fun drawWheelAt(
        shader: ShaderProgram,
        matrix: MatrixStack,
        wx: Float,
        wy: Float,
        wz: Float,
        rotDeg: Float
    ) {
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, wx, wy, wz)
        Matrix.rotateM(matrix.model, 0, rotDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, wheelMesh)
    }

    private fun drawStrutBetween(
        shader: ShaderProgram,
        matrix: MatrixStack,
        x0: Float,
        y0: Float,
        z: Float,
        x1: Float,
        y1: Float
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.05f)
        val deg = atan2(dy, dx) * (180f / PI.toFloat()) - 90f

        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, x0, y0, z)
        Matrix.rotateM(matrix.model, 0, deg, 0f, 0f, 1f)
        Matrix.scaleM(matrix.model, 0, 1f, len, 1f)
        uploadAndDraw(shader, matrix, strutMesh)
    }

    private fun uploadAndDraw(shader: ShaderProgram, matrix: MatrixStack, mesh: MeshBuffer) {
        val mvp = matrix.computeMvp()
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, matrix.model, 0)
        mesh.draw(shader)
    }
}
