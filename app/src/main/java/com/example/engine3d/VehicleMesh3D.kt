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
    private val carbonBlack = Color(0xFF151B26)
    private val darkMetal = Color(0xFF232E42)
    private val silverMetal = Color(0xFFD6E0EE)
    private val glassTint = Color(0xFF22D3EE)

    private val chassisMesh = MeshBuffer()
    private val wheelMesh = MeshBuffer()
    private val strutMesh = MeshBuffer()
    private val flameMesh = MeshBuffer()
    private val shadowMesh = MeshBuffer()

    private val wheelTrackZ: Float = when (chassisType) {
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
        // Angled front aluminum bash plate
        chassisMesh.addTaperedBox(
            cx = halfW * 0.88f, bottomY = -h * 0.18f, cz = 0f,
            bottomSx = 0.22f, bottomSz = bodyDepth * 0.80f,
            topSx = 0.28f, topSz = bodyDepth * 0.88f,
            height = h * 0.22f, topOffsetX = 0.10f, color = silverMetal
        )
        // Rear bumper bar
        chassisMesh.addBox(-halfW * 0.92f, -h * 0.04f, 0f, 0.16f, h * 0.18f, bodyDepth * 0.88f, darkMetal)

        when (chassisType) {
            ChassisType.BUGGY -> {
                // Sculpted wedge lower tub + tapered nose
                chassisMesh.addTaperedBox(
                    cx = -w * 0.04f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.78f, bottomSz = bodyDepth * 0.92f,
                    topSx = w * 0.68f, topSz = bodyDepth * 0.82f,
                    height = h * 0.34f, topOffsetX = -w * 0.03f, color = paintColor
                )
                // Sloped desert buggy nose cone
                chassisMesh.addTaperedBox(
                    cx = w * 0.30f, bottomY = -h * 0.02f, cz = 0f,
                    bottomSx = w * 0.36f, bottomSz = bodyDepth * 0.78f,
                    topSx = w * 0.28f, topSz = bodyDepth * 0.56f,
                    height = h * 0.24f, topOffsetX = -0.08f, color = paintDark
                )
                // Racing number plate & twin round rally pod lamps on nose
                chassisMesh.addBox(w * 0.22f, h * 0.22f, 0f, 0.26f, 0.04f, 0.34f, Color.White)
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderZ(w * 0.38f, h * 0.24f, side * 0.20f, 0.10f, 0.10f, 10, darkMetal, Color(0xFFFFF59D), 0.95f)
                }
                // Exposed tubular roll cage with cross braces & roof visor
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
                // Exposed V-twin engine block + chrome exhaust headers
                chassisMesh.addBox(-w * 0.34f, h * 0.30f, 0f, 0.42f, 0.32f, 0.56f, silverMetal)
                chassisMesh.addBox(-w * 0.34f, h * 0.48f, 0f, 0.28f, 0.10f, 0.44f, Color(0xFFFF3B5C))
            }

            ChassisType.BAJA -> {
                // Widebody trophy truck lower shell + side vents
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.94f, bottomSz = bodyDepth * 0.98f,
                    topSx = w * 0.90f, topSz = bodyDepth * 0.94f,
                    height = h * 0.38f, color = paintColor
                )
                // Flared front & rear fender arches
                for (fx in floatArrayOf(-w * 0.32f, w * 0.34f)) {
                    chassisMesh.addTaperedBox(
                        cx = fx, bottomY = h * 0.20f, cz = 0f,
                        bottomSx = 0.68f, bottomSz = bodyDepth * 1.12f,
                        topSx = 0.52f, topSz = bodyDepth * 1.04f,
                        height = 0.18f, color = paintDark
                    )
                }
                // Sloped Trophy cab + angled windshield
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
                // Roof 5-pod LED lightbar
                chassisMesh.addBox(w * 0.10f, h * 0.82f, 0f, 0.14f, 0.11f, bodyDepth * 0.76f, darkMetal)
                chassisMesh.addBox(w * 0.14f, h * 0.82f, 0f, 0.08f, 0.08f, bodyDepth * 0.70f, Color(0xFFFFF59D), 0.95f)
                // Full-size angled spare tire + bypass shock rack in rear bed
                chassisMesh.addCylinderZ(-w * 0.30f, h * 0.44f, 0f, 0.34f, 0.26f, 14, Color(0xFF1A1F29), silverMetal)
                // Front steel bullbar
                chassisMesh.addBox(halfW * 0.96f, h * 0.06f, 0f, 0.12f, 0.26f, bodyDepth * 0.74f, silverMetal)
            }

            ChassisType.MONSTER -> {
                // High-clearance armored SUV truck + rugged wheel flares
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = 0f, cz = 0f,
                    bottomSx = w * 0.94f, bottomSz = bodyDepth * 1.02f,
                    topSx = w * 0.92f, topSz = bodyDepth * 0.96f,
                    height = h * 0.44f, color = paintColor
                )
                // Heavy armored lower body cladding
                chassisMesh.addBox(0f, h * 0.04f, 0f, w * 0.96f, h * 0.16f, bodyDepth * 1.06f, carbonBlack)
                // Sculpted cabin greenhouse
                chassisMesh.addTaperedBox(
                    cx = -w * 0.03f, bottomY = h * 0.42f, cz = 0f,
                    bottomSx = w * 0.56f, bottomSz = bodyDepth * 0.90f,
                    topSx = w * 0.44f, topSz = bodyDepth * 0.80f,
                    height = h * 0.42f, topOffsetX = -0.02f, color = paintColor
                )
                // Front & side tinted armored glass
                chassisMesh.addTaperedBox(
                    cx = w * 0.20f, bottomY = h * 0.44f, cz = 0f,
                    bottomSx = 0.14f, bottomSz = bodyDepth * 0.80f,
                    topSx = 0.10f, topSz = bodyDepth * 0.72f,
                    height = h * 0.34f, topOffsetX = -0.06f, color = glassTint, emissive = 0.20f
                )
                // Vertical twin chrome exhaust stacks behind cab
                for (side in floatArrayOf(-1f, 1f)) {
                    chassisMesh.addCylinderY(-w * 0.30f, h * 0.40f, side * bodyDepth * 0.44f, 0.065f, 0.075f, h * 0.58f, 10, silverMetal)
                }
                // Roof rack + amber spotlamps
                chassisMesh.addBox(-w * 0.02f, h * 0.87f, 0f, 0.48f, 0.08f, bodyDepth * 0.76f, darkMetal)
                chassisMesh.addBox(w * 0.18f, h * 0.90f, 0f, 0.10f, 0.10f, bodyDepth * 0.68f, Color(0xFFFFC82C), 0.90f)
                // Heavy front winch bumper
                chassisMesh.addBox(halfW * 0.98f, h * 0.02f, 0f, 0.22f, 0.30f, bodyDepth * 0.88f, silverMetal)
            }

            ChassisType.RALLY -> {
                // Widebody tarmac/gravel aero coupe + front carbon splitter + rear diffuser
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.96f, bottomSz = bodyDepth * 1.04f,
                    topSx = w * 0.92f, topSz = bodyDepth * 0.94f,
                    height = h * 0.34f, color = paintColor
                )
                // Low front splitter & aggressive hood slope
                chassisMesh.addBox(halfW * 0.92f, -h * 0.06f, 0f, 0.32f, 0.06f, bodyDepth * 1.08f, carbonBlack)
                chassisMesh.addTaperedBox(
                    cx = w * 0.32f, bottomY = h * 0.12f, cz = 0f,
                    bottomSx = w * 0.34f, bottomSz = bodyDepth * 0.92f,
                    topSx = w * 0.26f, topSz = bodyDepth * 0.82f,
                    height = h * 0.18f, topOffsetX = -0.06f, color = paintColor
                )
                // Sleek coupe greenhouse + wrap-around windshield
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
                // Roof intake scoop + dual white racing stripes
                chassisMesh.addTaperedBox(
                    cx = -w * 0.02f, bottomY = h * 0.66f, cz = 0f,
                    bottomSx = 0.26f, bottomSz = 0.26f,
                    topSx = 0.20f, topSz = 0.22f,
                    height = 0.10f, color = carbonBlack
                )
                chassisMesh.addBox(w * 0.22f, h * 0.31f, -0.14f, w * 0.42f, 0.03f, 0.10f, Color.White)
                chassisMesh.addBox(w * 0.22f, h * 0.31f, 0.14f, w * 0.42f, 0.03f, 0.10f, Color.White)
            }

            ChassisType.LUNAR -> {
                // Multi-faceted lunar rover hull + gold thermal foil + cyan gyro core + glass dome
                chassisMesh.addTaperedBox(
                    cx = 0f, bottomY = -h * 0.04f, cz = 0f,
                    bottomSx = w * 0.90f, bottomSz = bodyDepth * 0.98f,
                    topSx = w * 0.96f, topSz = bodyDepth * 1.04f,
                    height = h * 0.34f, color = paintColor
                )
                // Gold Kapton thermal blanket aft module
                chassisMesh.addTaperedBox(
                    cx = -w * 0.26f, bottomY = h * 0.28f, cz = 0f,
                    bottomSx = w * 0.38f, bottomSz = bodyDepth * 0.88f,
                    topSx = w * 0.32f, topSz = bodyDepth * 0.78f,
                    height = h * 0.28f, color = Color(0xFFFFC82C)
                )
                // Glowing cyan fusion core + side RCS thrusters
                chassisMesh.addCylinderZ(0f, h * 0.14f, 0f, 0.20f, bodyDepth * 1.08f, 12, Color(0xFF00E5FF), Color(0xFF00E5FF), 0.90f)
                // Curved astronaut glass cockpit dome
                chassisMesh.addSphere(w * 0.14f, h * 0.46f, 0f, 0.42f, 0.34f, bodyDepth * 0.38f, 7, 12, glassTint, 0.30f)
                // Rotating radar dish mast
                chassisMesh.addCylinderY(-w * 0.36f, h * 0.52f, -0.24f, 0.04f, 0.03f, 0.48f, 8, silverMetal)
                chassisMesh.addSphere(-w * 0.38f, h * 1.02f, -0.24f, 0.18f, 0.10f, 0.18f, 5, 8, Color(0xFF00E5FF), 0.75f)
            }
        }

        // 4x4 AWD gold front diff & transfer housing
        if (driveMode.isAllWheelDrive) {
            chassisMesh.addBox(w * 0.33f, -h * 0.20f, 0f, 0.30f, 0.16f, bodyDepth * 0.74f, Color(0xFFFFC82C))
        }

        // Cockpit Seat, Steering Wheel & Sculpted Driver Helmet
        val helmX = -0.10f
        val helmY = h * 0.64f
        // Racing bucket seat
        chassisMesh.addBox(helmX - 0.16f, helmY - 0.20f, 0f, 0.10f, 0.44f, 0.34f, carbonBlack)
        // Driver racing suit shoulders
        chassisMesh.addTaperedBox(
            cx = helmX - 0.02f, bottomY = helmY - 0.32f, cz = 0f,
            bottomSx = 0.26f, bottomSz = 0.36f,
            topSx = 0.20f, topSz = 0.30f,
            height = 0.22f, color = darkMetal
        )
        // Steering wheel
        chassisMesh.addBeam(helmX + 0.16f, helmY - 0.24f, 0f, helmX + 0.28f, helmY - 0.14f, 0f, 0.05f, silverMetal)
        chassisMesh.addCylinderZ(helmX + 0.16f, helmY - 0.14f, 0f, 0.12f, 0.04f, 10, carbonBlack, darkMetal)
        // Smooth rounded helmet + glossy cyan visor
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
                    // Sculpted wing endplates
                    chassisMesh.addTaperedBox(
                        cx = -halfW * 0.98f, bottomY = h * 0.72f, cz = side * bodyDepth * 0.52f,
                        bottomSx = 0.48f, bottomSz = 0.05f,
                        topSx = 0.38f, topSz = 0.05f,
                        height = 0.24f, topOffsetX = -0.04f, color = paintColor
                    )
                }
                // Dual-element GT wing blades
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

        // Outer smooth tire carcass + inner sidewall step
        wheelMesh.addCylinderZ(0f, 0f, 0f, r, width, 20, tireColor, sideWallColor)
        // Alloy rim barrel + metallic disc face
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.58f, width + 0.02f, 14, Color(0xFF475569), rimColor, rimEmissive)
        // Visible brake rotor & orange caliper inside rim
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.42f, width + 0.03f, 12, silverMetal, Color(0xFF94A3B8))
        wheelMesh.addBox(r * 0.28f, r * 0.12f, width * 0.49f, r * 0.18f, r * 0.24f, 0.05f, Color(0xFFFF6B1A))
        // Center hubcap + lug ring
        wheelMesh.addCylinderZ(0f, 0f, 0f, r * 0.16f, width + 0.07f, 8, darkMetal, rimColor, rimEmissive)

        // 5 sculpted spokes on both outer and inner faces
        val spokes = 5
        for (i in 0 until spokes) {
            val a = (i.toFloat() / spokes) * 2f * PI.toFloat()
            val sx = cos(a) * r * 0.52f
            val sy = sin(a) * r * 0.52f
            wheelMesh.addBeam(0f, 0f, width * 0.515f, sx, sy, width * 0.515f, r * 0.13f, darkMetal)
            wheelMesh.addBeam(0f, 0f, -width * 0.515f, sx, sy, -width * 0.515f, r * 0.13f, darkMetal)
        }

        // Deep 3D tread lugs / ice studs around tire circumference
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
        // Lower chrome piston shaft (0..0.55) + upper anodized shock body (0.45..1.0)
        strutMesh.addCylinderY(0f, 0.0f, 0f, 0.045f, 0.045f, 0.58f, 8, silverMetal)
        strutMesh.addCylinderY(0f, 0.48f, 0f, 0.075f, 0.075f, 0.52f, 8, darkMetal)
        // Stacked coil spring rings along strut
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
        val w = chassisType.chassisWidth * 0.92f
        val d = wheelTrackZ * 2.2f
        val c = Color(0xFF05070C)
        shadowMesh.addQuad(
            -w * 0.5f, 0.01f, d * 0.5f,
            w * 0.5f, 0.01f, d * 0.5f,
            w * 0.5f, 0.01f, -d * 0.5f,
            -w * 0.5f, 0.01f, -d * 0.5f,
            c
        )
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
        groundYUnderVehicle: Float? = null
    ) {
        val angleDeg = angleRad * (180f / PI.toFloat())
        val wheelDeg = -wheelRotationRad * (180f / PI.toFloat())

        // 0. Soft Ground Contact Shadow
        if (groundYUnderVehicle != null) {
            val heightAbove = (chassisY - groundYUnderVehicle).coerceIn(0.2f, 5.5f)
            val shadowAlpha = (0.46f - heightAbove * 0.07f).coerceIn(0.10f, 0.44f)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUniform1f(shader.uAlpha, shadowAlpha)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, chassisX, groundYUnderVehicle + 0.02f, 0f)
            val slopeDeg = atan2(frontWheelY - rearWheelY, (frontWheelX - rearWheelX).coerceAtLeast(0.4f)) * (180f / PI.toFloat())
            Matrix.rotateM(matrix.model, 0, slopeDeg, 0f, 0f, 1f)
            uploadAndDraw(shader, matrix, shadowMesh)
            GLES20.glUniform1f(shader.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 1. Sculpted 3D Chassis Body
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, chassisX, chassisY, 0f)
        Matrix.rotateM(matrix.model, 0, angleDeg, 0f, 0f, 1f)
        uploadAndDraw(shader, matrix, chassisMesh)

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
