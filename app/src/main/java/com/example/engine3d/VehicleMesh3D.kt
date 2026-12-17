package com.example.engine3d

import android.opengl.GLES20
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.example.data.AeroModule
import com.example.data.BoostModule
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DriveMode
import com.example.data.SuspensionKit
import com.example.data.WheelType
import kotlin.math.PI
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

    private val paintColor = parsePaintColor(build.paintHex)
    private val paintDark = Color(
        red = (paintColor.red * 0.65f).coerceIn(0f, 1f),
        green = (paintColor.green * 0.65f).coerceIn(0f, 1f),
        blue = (paintColor.blue * 0.65f).coerceIn(0f, 1f)
    )
    private val decalAccent = Color(0xFFF8FAFC)
    private val carbonBlack = Color(0xFF151B26)
    private val darkMetal = Color(0xFF232E42)
    private val silverMetal = Color(0xFFD6E0EE)
    private val glassTint = Color(0xFF22D3EE)

    private val chassisMesh = MeshBuffer()
    private val wheelMesh = MeshBuffer()
    private val strutMesh = MeshBuffer()
    private val flameMesh = MeshBuffer()
    private val shadowMesh = MeshBuffer()
    private val headlightBeamMesh = MeshBuffer()
    private val antennaMesh = MeshBuffer()

    val wheelTrackZ: Float = when (chassisType) {
        ChassisType.MONSTER -> 0.88f
        ChassisType.LUNAR -> 0.86f
        ChassisType.BAJA -> 0.80f
        else -> 0.76f
    }

    init {
        buildChassisMesh()
        buildWheelMesh()
        buildCoiloverStrutMesh()
        buildFlameMesh()
        buildShadowMesh()
        buildHeadlightBeams()
        buildAntennaMesh()
    }

    private fun buildChassisMesh() {
        chassisMesh.clear()
        val w = chassisType.chassisWidth
        val h = chassisType.chassisHeight
        val halfW = w * 0.5f
        val bodyDepth = when (chassisType) {
            ChassisType.MONSTER, ChassisType.LUNAR -> 1.28f
            ChassisType.BAJA -> 1.20f
            else -> 1.12f
        }

        // Reinforced underbody skid plate, frame rails & front/rear steel bumpers
        chassisMesh.addTaperedBox(
            cx = 0f, bottomY = -h * 0.22f, cz = 0f,
            bottomSx = w * 0.82f, bottomSz = bodyDepth * 0.74f,
            topSx = w * 0.90f, topSz = bodyDepth * 0.86f,
            height = h * 0.18f, color = carbonBlack
        )
        chassisMesh.addTaperedBox(
            cx = halfW * 0.88f, bottomY = -h * 0.18f, cz = 0f,
            bottomSx = 0.22f, bottomSz = bodyDepth * 0.80f,
            topSx = 0.28f, topSz = bodyDepth * 0.88f,
            height = h * 0.22f, topOffsetX = 0.10f, color = silverMetal
        )
        chassisMesh.addBox(-halfW * 0.92f, -h * 0.04f, 0f, 0.16f, h * 0.18f, bodyDepth * 0.88f, darkMetal)

        // Rear rubber mudflaps on both sides
        for (side in floatArrayOf(-1f, 1f)) {
            chassisMesh.addBox(-halfW * 0.86f, -h * 0.18f, side * wheelTrackZ * 0.92f, 0.06f, 0.26f, 0.34f, carbonBlack)
        }

        when (chassisType) {
            ChassisType.BUGGY -> {
                chassisMesh.addTaperedBox(
                    cx = -w * 0.04f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.78f, bottomSz = bodyDepth * 0.92f,
                    topSx = w * 0.68f, topSz = bodyDepth * 0.82f,
                    height = h * 0.34f, topOffsetX = -w * 0.03f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = w * 0.30f, bottomY = -h * 0.02f, cz = 0f,
                    bottomSx = w * 0.36f, bottomSz = bodyDepth * 0.78f,
                    topSx = w * 0.28f, topSz = bodyDepth * 0.56f,
                    height = h * 0.24f, topOffsetX = -0.08f, color = paintDark
                )
                // White hood decal + side racing numbers
                chassisMesh.addBox(w * 0.22f, h * 0.22f, 0f, 0.28f, 0.04f, 0.36f, decalAccent)
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderZ(w * 0.38f, h * 0.24f, side * 0.20f, 0.10f, 0.10f, 10, darkMetal, Color(0xFFFFF59D), 0.95f)
                    chassisMesh.addBox(-0.02f, h * 0.12f, side * bodyDepth * 0.45f, 0.44f, 0.18f, 0.04f, decalAccent)
                }
                for (side in floatArrayOf(-1f, 1f)) {
                    val zPos = side * bodyDepth * 0.42f
                    chassisMesh.addBeam(-w * 0.36f, h * 0.22f, zPos, -w * 0.12f, h * 0.82f, zPos, 0.085f, darkMetal)
                    chassisMesh.addBeam(-w * 0.12f, h * 0.82f, zPos, w * 0.18f, h * 0.78f, zPos, 0.085f, darkMetal)
                    chassisMesh.addBeam(w * 0.18f, h * 0.78f, zPos, w * 0.38f, h * 0.16f, zPos, 0.085f, darkMetal)
                    chassisMesh.addBeam(-w * 0.26f, h * 0.52f, zPos, w * 0.24f, h * 0.32f, zPos, 0.06f, paintDark)
                }
                chassisMesh.addTaperedBox(
                    cx = w * 0.03f, bottomY = h * 0.76f, cz = 0f,
                    bottomSx = w * 0.30f, bottomSz = bodyDepth * 0.88f,
                    topSx = w * 0.26f, topSz = bodyDepth * 0.82f,
                    height = 0.08f, color = paintColor
                )
                chassisMesh.addBox(-w * 0.34f, h * 0.30f, 0f, 0.42f, 0.32f, 0.56f, silverMetal)
                chassisMesh.addBox(-w * 0.34f, h * 0.48f, 0f, 0.28f, 0.10f, 0.44f, Color(0xFFFF3B5C))
            }

            ChassisType.BAJA -> {
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.94f, bottomSz = bodyDepth * 0.98f,
                    topSx = w * 0.90f, topSz = bodyDepth * 0.94f,
                    height = h * 0.38f, color = paintColor
                )
                // Side racing vinyl stripe & door number square
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addBox(-0.04f, h * 0.16f, side * bodyDepth * 0.48f, w * 0.78f, 0.08f, 0.04f, decalAccent)
                    chassisMesh.addBox(0.08f, h * 0.18f, side * bodyDepth * 0.49f, 0.36f, 0.22f, 0.04f, Color(0xFFFFC82C))
                }
                for (fx in floatArrayOf(-w * 0.32f, w * 0.34f)) {
                    chassisMesh.addTaperedBox(
                        cx = fx, bottomY = h * 0.20f, cz = 0f,
                        bottomSx = 0.68f, bottomSz = bodyDepth * 1.12f,
                        topSx = 0.52f, topSz = bodyDepth * 1.04f,
                        height = 0.18f, color = paintDark
                    )
                }
                chassisMesh.addTaperedBox(
                    cx = w * 0.05f, bottomY = h * 0.34f, cz = 0f,
                    bottomSx = w * 0.48f, bottomSz = bodyDepth * 0.90f,
                    topSx = w * 0.36f, topSz = bodyDepth * 0.80f,
                    height = h * 0.44f, topOffsetX = -0.04f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = w * 0.24f, bottomY = h * 0.36f, cz = 0f,
                    bottomSx = 0.14f, bottomSz = bodyDepth * 0.80f,
                    topSx = 0.10f, topSz = bodyDepth * 0.72f,
                    height = h * 0.34f, topOffsetX = -0.07f, color = glassTint, emissive = 0.22f
                )
                chassisMesh.addBox(w * 0.10f, h * 0.82f, 0f, 0.14f, 0.11f, bodyDepth * 0.76f, darkMetal)
                chassisMesh.addBox(w * 0.14f, h * 0.82f, 0f, 0.08f, 0.08f, bodyDepth * 0.70f, Color(0xFFFFF59D), 0.95f)
                chassisMesh.addCylinderZ(-w * 0.30f, h * 0.44f, 0f, 0.34f, 0.26f, 14, Color(0xFF1A1F29), silverMetal)
                chassisMesh.addBox(halfW * 0.96f, h * 0.06f, 0f, 0.12f, 0.26f, bodyDepth * 0.74f, silverMetal)
            }

            ChassisType.MONSTER -> {
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = 0f, cz = 0f,
                    bottomSx = w * 0.94f, bottomSz = bodyDepth * 1.02f,
                    topSx = w * 0.92f, topSz = bodyDepth * 0.96f,
                    height = h * 0.44f, color = paintColor
                )
                chassisMesh.addBox(0f, h * 0.04f, 0f, w * 0.96f, h * 0.16f, bodyDepth * 1.06f, carbonBlack)
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addBox(0f, h * 0.26f, side * bodyDepth * 0.50f, w * 0.74f, 0.10f, 0.04f, Color(0xFFFFC82C))
                }
                chassisMesh.addTaperedBox(
                    cx = -w * 0.03f, bottomY = h * 0.42f, cz = 0f,
                    bottomSx = w * 0.56f, bottomSz = bodyDepth * 0.90f,
                    topSx = w * 0.44f, topSz = bodyDepth * 0.80f,
                    height = h * 0.42f, topOffsetX = -0.02f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = w * 0.20f, bottomY = h * 0.44f, cz = 0f,
                    bottomSx = 0.14f, bottomSz = bodyDepth * 0.80f,
                    topSx = 0.10f, topSz = bodyDepth * 0.72f,
                    height = h * 0.34f, topOffsetX = -0.06f, color = glassTint, emissive = 0.20f
                )
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderY(-w * 0.30f, h * 0.40f, side * bodyDepth * 0.44f, 0.065f, 0.075f, h * 0.58f, 10, silverMetal)
                }
                chassisMesh.addBox(-w * 0.02f, h * 0.87f, 0f, 0.48f, 0.08f, bodyDepth * 0.76f, darkMetal)
                chassisMesh.addBox(w * 0.18f, h * 0.90f, 0f, 0.10f, 0.10f, bodyDepth * 0.68f, Color(0xFFFFC82C), 0.90f)
                chassisMesh.addBox(halfW * 0.98f, h * 0.02f, 0f, 0.22f, 0.30f, bodyDepth * 0.88f, silverMetal)
            }

            ChassisType.RALLY -> {
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.96f, bottomSz = bodyDepth * 1.04f,
                    topSx = w * 0.92f, topSz = bodyDepth * 0.94f,
                    height = h * 0.34f, color = paintColor
                )
                chassisMesh.addBox(halfW * 0.92f, -h * 0.06f, 0f, 0.32f, 0.06f, bodyDepth * 1.08f, carbonBlack)
                chassisMesh.addTaperedBox(
                    cx = w * 0.32f, bottomY = h * 0.12f, cz = 0f,
                    bottomSx = w * 0.34f, bottomSz = bodyDepth * 0.92f,
                    topSx = w * 0.26f, topSz = bodyDepth * 0.82f,
                    height = h * 0.18f, topOffsetX = -0.06f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = -w * 0.04f, bottomY = h * 0.28f, cz = 0f,
                    bottomSx = w * 0.50f, bottomSz = bodyDepth * 0.86f,
                    topSx = w * 0.34f, topSz = bodyDepth * 0.72f,
                    height = h * 0.38f, topOffsetX = -0.04f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = w * 0.15f, bottomY = h * 0.30f, cz = 0f,
                    bottomSx = 0.16f, bottomSz = bodyDepth * 0.76f,
                    topSx = 0.10f, topSz = bodyDepth * 0.66f,
                    height = h * 0.30f, topOffsetX = -0.07f, color = glassTint, emissive = 0.28f
                )
                chassisMesh.addTaperedBox(
                    cx = -w * 0.02f, bottomY = h * 0.66f, cz = 0f,
                    bottomSx = 0.26f, bottomSz = 0.26f,
                    topSx = 0.20f, topSz = 0.22f,
                    height = 0.10f, color = carbonBlack
                )
                // Twin top rally stripes + side racing number decals
                chassisMesh.addBox(w * 0.22f, h * 0.31f, -0.14f, w * 0.42f, 0.03f, 0.10f, decalAccent)
                chassisMesh.addBox(w * 0.22f, h * 0.31f, 0.14f, w * 0.42f, 0.03f, 0.10f, decalAccent)
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addBox(0f, h * 0.15f, side * bodyDepth * 0.49f, 0.46f, 0.20f, 0.04f, decalAccent)
                    chassisMesh.addBox(-0.38f, h * 0.15f, side * bodyDepth * 0.49f, 0.24f, 0.08f, 0.04f, Color(0xFF00E5FF))
                }
            }

            ChassisType.LUNAR -> {
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.90f, bottomSz = bodyDepth * 0.98f,
                    topSx = w * 0.96f, topSz = bodyDepth * 1.04f,
                    height = h * 0.34f, color = paintColor
                )
                chassisMesh.addTaperedBox(
                    cx = -w * 0.26f, bottomY = h * 0.28f, cz = 0f,
                    bottomSx = w * 0.38f, bottomSz = bodyDepth * 0.88f,
                    topSx = w * 0.32f, topSz = bodyDepth * 0.78f,
                    height = h * 0.28f, color = Color(0xFFFFC82C)
                )
                chassisMesh.addCylinderZ(0f, h * 0.14f, 0f, 0.20f, bodyDepth * 1.08f, 12, Color(0xFF00E5FF), Color(0xFF00E5FF), 0.90f)
                chassisMesh.addSphere(w * 0.14f, h * 0.46f, 0f, 0.42f, 0.34f, bodyDepth * 0.38f, 7, 12, glassTint, 0.30f)
                chassisMesh.addCylinderY(-w * 0.36f, h * 0.52f, -0.24f, 0.04f, 0.03f, 0.48f, 8, silverMetal)
                chassisMesh.addSphere(-w * 0.38f, h * 1.02f, -0.24f, 0.18f, 0.10f, 0.18f, 5, 8, Color(0xFF00E5FF), 0.75f)
            }
        }

        if (driveMode.isAllWheelDrive) {
            chassisMesh.addBox(w * 0.33f, -h * 0.20f, 0f, 0.30f, 0.16f, bodyDepth * 0.74f, Color(0xFFFFC82C))
        }

        // Cockpit Seat, Steering Wheel & Driver Helmet
        val helmX = -0.10f
        val helmY = h * 0.64f
        chassisMesh.addBox(helmX - 0.16f, helmY - 0.20f, 0f, 0.10f, 0.44f, 0.34f, carbonBlack)
        chassisMesh.addTaperedBox(
            cx = helmX - 0.02f, bottomY = helmY - 0.32f, cz = 0f,
            bottomSx = 0.26f, bottomSz = 0.36f,
            topSx = 0.20f, topSz = 0.30f,
            height = 0.22f, color = darkMetal
        )
        chassisMesh.addBeam(helmX + 0.16f, helmY - 0.24f, 0f, helmX + 0.28f, helmY - 0.14f, 0f, 0.05f, silverMetal)
        chassisMesh.addCylinderZ(helmX + 0.16f, helmY - 0.14f, 0f, 0.12f, 0.04f, 10, carbonBlack, darkMetal)
        chassisMesh.addSphere(helmX, helmY, 0f, 0.19f, 0.19f, 0.17f, 7, 12, Color(0xFFF8FAFC))
        chassisMesh.addSphere(helmX + 0.09f, helmY + 0.01f, 0f, 0.13f, 0.10f, 0.15f, 5, 10, Color(0xFF00E5FF), 0.45f)

        // Bright LED Headlights & Taillights
        for (side in floatArrayOf(-1f, 1f)) {
            val zLight = side * bodyDepth * 0.33f
            chassisMesh.addBox(halfW * 0.94f, h * 0.08f, zLight, 0.09f, 0.13f, 0.20f, Color(0xFFFFF59D), 0.95f)
            chassisMesh.addBox(-halfW * 0.94f, h * 0.10f, zLight, 0.09f, 0.11f, 0.20f, Color(0xFFFF3B5C), 0.92f)
        }

        // Aero Modules
        when (aeroModule) {
            AeroModule.NONE -> Unit
            AeroModule.REAR_WING -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    val zP = side * bodyDepth * 0.30f
                    chassisMesh.addBeam(-halfW * 0.72f, h * 0.26f, zP, -halfW * 0.96f, h * 0.82f, zP, 0.065f, carbonBlack)
                    chassisMesh.addTaperedBox(
                        cx = -halfW * 0.98f, bottomY = h * 0.72f, cz = side * bodyDepth * 0.52f,
                        bottomSx = 0.48f, bottomSz = 0.05f,
                        topSx = 0.38f, topSz = 0.05f,
                        height = 0.24f, topOffsetX = -0.04f, color = paintColor
                    )
                }
                chassisMesh.addBox(-halfW * 0.96f, h * 0.80f, 0f, 0.38f, 0.05f, bodyDepth * 1.04f, carbonBlack)
                chassisMesh.addBox(-halfW * 1.04f, h * 0.88f, 0f, 0.22f, 0.04f, bodyDepth * 1.02f, darkMetal)
            }
            AeroModule.ROLL_SHIELD -> {
                val cageNeon = Color(0xFF00E5FF)
                for (side in floatArrayOf(-1f, 1f)) {
                    val zC = side * bodyDepth * 0.45f
                    chassisMesh.addBeam(-halfW * 0.82f, h * 0.18f, zC, -w * 0.22f, h * 0.96f, zC, 0.085f, silverMetal)
                    chassisMesh.addBeam(-w * 0.22f, h * 0.96f, zC, w * 0.24f, h * 0.92f, zC, 0.085f, silverMetal)
                    chassisMesh.addBeam(w * 0.24f, h * 0.92f, zC, halfW * 0.84f, h * 0.16f, zC, 0.085f, silverMetal)
                }
                chassisMesh.addBox(0f, h * 0.94f, 0f, 0.14f, 0.07f, bodyDepth * 0.94f, cageNeon, 0.65f)
            }
        }

        // Boost / Exhaust Modules
        when (boostModule) {
            BoostModule.STOCK -> {
                chassisMesh.addCylinderZ(-halfW * 0.98f, -h * 0.06f, -0.22f, 0.06f, 0.28f, 8, silverMetal, carbonBlack)
            }
            BoostModule.TWIN_TURBO -> {
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addBox(-halfW * 1.00f, -h * 0.02f, side * 0.26f, 0.34f, 0.13f, 0.13f, silverMetal)
                    chassisMesh.addCylinderZ(-halfW * 0.80f, h * 0.16f, side * 0.16f, 0.11f, 0.12f, 10, Color(0xFFFFC82C), darkMetal)
                }
            }
            BoostModule.NITRO_JET -> {
                chassisMesh.addTaperedBox(
                    cx = -halfW * 1.02f, bottomY = -0.11f, cz = 0f,
                    bottomSx = 0.42f, bottomSz = 0.36f,
                    topSx = 0.40f, topSz = 0.34f,
                    height = 0.26f, color = carbonBlack
                )
                chassisMesh.addCylinderZ(-halfW * 1.18f, 0.02f, 0f, 0.12f, 0.10f, 12, darkMetal, Color(0xFF00E5FF), 0.95f)
            }
        }
    }

    private fun buildWheelMesh() {
        wheelMesh.clear()
        val r = wheelType.radiusMeters
        val width = when (wheelType) {
            WheelType.MONSTER_KNOBBY -> 0.54f
            WheelType.SLICK -> 0.38f
            else -> 0.42f
        }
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

        wheelMesh.addCylinderZ(0f, 0f, 0f, r, width, 20, tireColor, sideWallColor)
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.58f, width + 0.02f, 14, Color(0xFF475569), rimColor, rimEmissive)
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.42f, width + 0.03f, 12, silverMetal, Color(0xFF94A3B8))
        wheelMesh.addBox(r * 0.28f, r * 0.12f, width * 0.49f, r * 0.18f, r * 0.24f, 0.05f, Color(0xFFFF6B1A))
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.16f, width + 0.07f, 8, darkMetal, rimColor, rimEmissive)

        val spokes = 5
        for (i in 0 until spokes) {
            val a = (i.toFloat() / spokes) * 2f * PI.toFloat()
            val sx = cos(a) * r * 0.52f
            val sy = sin(a) * r * 0.52f
            wheelMesh.addBeam(0f, 0f, width * 0.515f, sx, sy, width * 0.515f, r * 0.13f, darkMetal)
            wheelMesh.addBeam(0f, 0f, -width * 0.515f, sx, sy, -width * 0.515f, r * 0.13f, darkMetal)
        }

        val lugs = when (wheelType) {
            WheelType.SLICK -> 0
            WheelType.MONSTER_KNOBBY -> 14
            else -> 12
        }
        for (i in 0 until lugs) {
            val a = (i.toFloat() / lugs) * 2f * PI.toFloat()
            val lx = cos(a) * r
            val ly = sin(a) * r
            if (wheelType == WheelType.ARCTIC_SPIKED) {
                wheelMesh.addBox(lx, ly, width * 0.25f, 0.08f, 0.08f, 0.08f, silverMetal)
                wheelMesh.addBox(lx, ly, -width * 0.25f, 0.08f, 0.08f, 0.08f, silverMetal)
            } else {
                val zShift = if (i % 2 == 0) width * 0.20f else -width * 0.20f
                val lugSz = if (wheelType == WheelType.MONSTER_KNOBBY) 0.13f else 0.095f
                wheelMesh.addBox(lx, ly, zShift, lugSz, lugSz, width * 0.52f, Color(0xFF0D1118))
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
        strutMesh.addCylinderY(0f, 0.0f, 0f, 0.045f, 0.045f, 0.58f, 8, silverMetal)
        strutMesh.addCylinderY(0f, 0.48f, 0f, 0.075f, 0.075f, 0.52f, 8, darkMetal)
        for (c in 0..4) {
            val cy = 0.24f + c * 0.12f
            strutMesh.addRingY(0f, cy, 0f, 0.095f, 0.024f, 8, springColor)
        }
    }

    private fun buildFlameMesh() {
        flameMesh.clear()
        val startX = -chassisType.chassisWidth * 0.55f
        flameMesh.addTaperedBox(
            cx = startX - 0.52f, bottomY = -0.10f, cz = 0f,
            bottomSx = 0.98f, bottomSz = 0.28f,
            topSx = 0.98f, topSz = 0.28f,
            height = 0.24f, color = Color(0xFF00E5FF), emissive = 1.0f
        )
        flameMesh.addBox(startX - 0.30f, 0.02f, 0f, 0.55f, 0.13f, 0.14f, Color.White, 1.0f)
    }

    private fun buildShadowMesh() {
        shadowMesh.clear()
        val w = chassisType.chassisWidth * 0.96f
        val d = wheelTrackZ * 2.25f
        val c = Color(0xFF04060B)
        shadowMesh.addQuad(
            -w * 0.5f, 0.01f, d * 0.5f,
            w * 0.5f, 0.01f, d * 0.5f,
            w * 0.5f, 0.01f, -d * 0.5f,
            -w * 0.5f, 0.01f, -d * 0.5f,
            c
        )
    }

    private fun buildHeadlightBeams() {
        headlightBeamMesh.clear()
        val halfW = chassisType.chassisWidth * 0.5f
        val h = chassisType.chassisHeight
        val bodyDepth = when (chassisType) {
            ChassisType.MONSTER, ChassisType.LUNAR -> 1.28f
            ChassisType.BAJA -> 1.20f
            else -> 1.12f
        }
        val beamCol = Color(0xFFFFF8C5)
        for (side in floatArrayOf(-1f, 1f)) {
            val zC = side * bodyDepth * 0.33f
            val xStart = halfW * 0.96f
            val xEnd = xStart + 6.4f
            val yStart = h * 0.08f
            val yEnd = yStart - 0.45f
            // Horizontal & angled volumetric cone facets
            headlightBeamMesh.addQuad(
                xStart, yStart + 0.05f, zC - 0.10f,
                xStart, yStart + 0.05f, zC + 0.10f,
                xEnd, yEnd + 0.55f, zC + 0.82f,
                xEnd, yEnd + 0.55f, zC - 0.82f,
                beamCol, emissive = 1.0f
            )
            headlightBeamMesh.addQuad(
                xStart, yStart - 0.06f, zC + 0.10f,
                xStart, yStart + 0.06f, zC + 0.10f,
                xEnd, yEnd + 0.65f, zC + 0.78f,
                xEnd, yEnd - 0.75f, zC + 0.78f,
                beamCol, emissive = 1.0f
            )
        }
    }

    private fun buildAntennaMesh() {
        antennaMesh.clear()
        // Origin at base of whip antenna; stretches 0.95m along +Y
        antennaMesh.addCylinderY(0f, 0f, 0f, 0.025f, 0.012f, 0.95f, 6, carbonBlack)
        antennaMesh.addSphere(0f, 0.97f, 0f, 0.055f, 0.055f, 0.055f, 4, 6, Color(0xFFFF6B1A), 0.95f)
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
        headlightAlpha: Float = 0.14f
    ) {
        val angleDeg = angleRad * (180f / PI.toFloat())
        val wheelDeg = -wheelRotationRad * (180f / PI.toFloat())

        // 0. Soft Ground Contact Shadow
        if (groundYUnderVehicle != null) {
            val heightAbove = (chassisY - groundYUnderVehicle).coerceIn(0.2f, 5.5f)
            val shadowAlpha = (0.46f - heightAbove * 0.07f).coerceIn(0.10f, 0.44f)
            shader.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUniform1f(shader.uAlpha, shadowAlpha)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, groundYUnderVehicle + 0.03f, 0f)
            val slopeDeg = atan2(frontWheelY - rearWheelY, (frontWheelX - rearWheelX).coerceAtLeast(0.4f)) * (180f / PI.toFloat())
            Matrix.rotateM(matrix.model, 0, slopeDeg, 0f, 0f, 1f)
            uploadAndDraw(shader, matrix, shadowMesh)
            GLES20.glUniform1f(shader.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 1. Sculpted 3D Chassis, Wheels, Struts & Flexing Antenna with Clearcoat Shader
        shader.setMaterialMode(ShaderProgram.MAT_VEHICLE)

        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, chassisMesh)

        // Dynamic flexing whip antenna mounted on rear deck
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

        // 2. Animated Nitro Jet Flame
        if (isNitroActive) {
            val pulse = 0.85f + 0.35f * sin(timeSec * 38f)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
            Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
            Matrix.scaleM(matrix.model, 0, pulse, 0.9f + pulse * 0.15f, 1f)
            uploadAndDraw(shader, matrix, flameMesh)
        }

        // 3. Four 3D Wheels
        for (zSide in floatArrayOf(-wheelTrackZ, wheelTrackZ)) {
            drawWheelAt(shader, matrix, rearWheelX, rearWheelY, zSide, wheelDeg)
            drawWheelAt(shader, matrix, frontWheelX, frontWheelY, zSide, wheelDeg)
        }

        // 4. Four Coilover Shock Struts
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)
        val halfWB = chassisType.wheelBase * 0.45f
        val anchorLocalY = -0.04f
        val rearAX = chassisX + (-halfWB) * cosA - anchorLocalY * sinA
        val rearAY = chassisY + (-halfWB) * sinA + anchorLocalY * cosA
        val frontAX = chassisX + (halfWB) * cosA - anchorLocalY * sinA
        val frontAY = chassisY + (halfWB) * sinA + anchorLocalY * cosA

        for (zSide in floatArrayOf(-wheelTrackZ * 0.80f, wheelTrackZ * 0.80f)) {
            drawStrutBetween(shader, matrix, rearWheelX, rearWheelY, zSide, rearAX, rearAY)
            drawStrutBetween(shader, matrix, frontWheelX, frontWheelY, zSide, frontAX, frontAY)
        }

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

        shader.setMaterialMode(ShaderProgram.MAT_TERRAIN)
    }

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
