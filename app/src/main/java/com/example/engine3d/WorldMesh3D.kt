package com.example.engine3d

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.TrackType
import com.example.game.SurfaceZoneType
import com.example.game.TerrainEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object WorldMesh3D {

    private const val Z_ROAD = 1.42f
    private const val Z_SHOULDER = 2.25f
    private const val Z_FRONT_1 = 3.20f
    private const val Z_FRONT_2 = 4.95f
    private const val Z_FRONT_3 = 7.20f
    private const val Z_FRONT_4 = 11.40f
    private const val Z_HILL_1 = -4.8f
    private const val Z_HILL_2 = -8.6f
    private const val Z_HILL_3 = -13.0f
    private const val Z_HILL_4 = -18.2f

    private fun frontTerrainHeightAt(terrain: TerrainEngine, x: Float, z: Float): Float {
        val roadY = terrain.solidTerrainHeightAt(x)
        if (z <= Z_SHOULDER) return roadY - 0.05f
        val d = (z - Z_SHOULDER).coerceAtLeast(0f)
        val drop = when {
            d <= 0.95f -> d * 0.62f
            d <= 2.70f -> 0.59f + (d - 0.95f) * 0.56f
            d <= 4.95f -> 1.57f + (d - 2.70f) * 0.48f
            else -> 2.65f + (d - 4.95f) * 0.27f
        }
        val waveScale = (d / 2.2f).coerceIn(0f, 1f)
        val undulation = (sin(x * 0.17f + z * 0.45f) * 0.24f + cos(x * 0.37f - z * 0.28f) * 0.12f) * waveScale
        val terraceRib = sin(d * 2.1f + x * 0.09f) * 0.08f * waveScale
        return roadY - 0.05f - drop + undulation + terraceRib
    }

    private fun frontNormalAt(terrain: TerrainEngine, x: Float, z: Float): Triple<Float, Float, Float> {
        val eps = 0.55f
        val hx = (frontTerrainHeightAt(terrain, x + eps, z) - frontTerrainHeightAt(terrain, x - eps, z)) / (2f * eps)
        val hz = (frontTerrainHeightAt(terrain, x, z + eps) - frontTerrainHeightAt(terrain, x, z - eps)) / (2f * eps)
        return normalize3(-hx, 1f, -hz)
    }

    private fun backTerrainHeightAt(terrain: TerrainEngine, x: Float, z: Float): Float {
        val roadY = terrain.solidTerrainHeightAt(x)
        if (z >= -Z_SHOULDER) return roadY
        val d = (-Z_SHOULDER - z).coerceAtLeast(0f)
        val nearRise = (d * 0.10f).coerceAtMost(0.55f)
        val hillBlend = ((d - 2.4f).coerceAtLeast(0f) / 4.6f).coerceIn(0f, 1f)
        val smoothBlend = hillBlend * hillBlend * (3f - 2f * hillBlend)
        val undulation = sin(x * 0.11f + z * 0.35f) * 0.24f * (d / 6f).coerceAtMost(1f)
        val farExtra = (d - 4.8f).coerceAtLeast(0f)
        val farHills = farExtra * 0.37f +
            (sin(x * 0.068f + z * 0.08f) * 1.22f + cos(x * 0.029f) * 1.40f) * smoothBlend
        return roadY + 0.04f + nearRise + undulation + farHills
    }

    private fun backNormalAt(terrain: TerrainEngine, x: Float, z: Float): Triple<Float, Float, Float> {
        val eps = 0.65f
        val hx = (backTerrainHeightAt(terrain, x + eps, z) - backTerrainHeightAt(terrain, x - eps, z)) / (2f * eps)
        val hz = (backTerrainHeightAt(terrain, x, z + eps) - backTerrainHeightAt(terrain, x, z - eps)) / (2f * eps)
        return normalize3(-hx, 1f, -hz)
    }

    private fun emitSmoothStrip(
        mesh: MeshBuffer,
        x0: Float, x1: Float,
        zNear: Float, zFar: Float,
        yN0: Float, yN1: Float, yF0: Float, yF1: Float,
        nN0: Triple<Float, Float, Float>, nN1: Triple<Float, Float, Float>,
        nF0: Triple<Float, Float, Float>, nF1: Triple<Float, Float, Float>,
        colNear: Color, colFar: Color,
        emissive: Float = 0f
    ) {
        mesh.addVertex(x0, yN0, zNear, nN0.first, nN0.second, nN0.third, colNear.red, colNear.green, colNear.blue, emissive)
        mesh.addVertex(x1, yN1, zNear, nN1.first, nN1.second, nN1.third, colNear.red, colNear.green, colNear.blue, emissive)
        mesh.addVertex(x1, yF1, zFar, nF1.first, nF1.second, nF1.third, colFar.red, colFar.green, colFar.blue, emissive)

        mesh.addVertex(x0, yN0, zNear, nN0.first, nN0.second, nN0.third, colNear.red, colNear.green, colNear.blue, emissive)
        mesh.addVertex(x1, yF1, zFar, nF1.first, nF1.second, nF1.third, colFar.red, colFar.green, colFar.blue, emissive)
        mesh.addVertex(x0, yF0, zFar, nF0.first, nF0.second, nF0.third, colFar.red, colFar.green, colFar.blue, emissive)
    }

    fun buildTrackChunk(
        mesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        liquidMesh: MeshBuffer,
        animatedAnchors: MutableList<AnimatedPropAnchor>,
        terrain: TerrainEngine,
        trackType: TrackType,
        fromX: Float,
        toX: Float,
        bestDistance: Long
    ) {
        mesh.clear()
        foliageMesh.clear()
        shadowMesh.clear()
        liquidMesh.clear()
        animatedAnchors.clear()

        val step = 0.75f
        val shoulderColor = trackType.groundCap
        val meadowColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF2F9E44)
            TrackType.FOREST -> Color(0xFF2B6131)
            TrackType.CANYON -> Color(0xFFC85D32)
            TrackType.ARCTIC -> Color(0xFFCBE8F6)
            TrackType.VOLCANO -> Color(0xFF281B1D)
            TrackType.NEON_CITY -> Color(0xFF240046)
            TrackType.MOON -> Color(0xFF565E75)
        }
        val midHillColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF288D3E)
            TrackType.FOREST -> Color(0xFF225229)
            TrackType.CANYON -> Color(0xFFB34B2E)
            TrackType.ARCTIC -> Color(0xFFB2D9EE)
            TrackType.VOLCANO -> Color(0xFF22171A)
            TrackType.NEON_CITY -> Color(0xFF1A0036)
            TrackType.MOON -> Color(0xFF495167)
        }
        val backHillColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF217435)
            TrackType.FOREST -> Color(0xFF194120)
            TrackType.CANYON -> Color(0xFF983829)
            TrackType.ARCTIC -> Color(0xFF93C3DF)
            TrackType.VOLCANO -> Color(0xFF1A1114)
            TrackType.NEON_CITY -> Color(0xFF120026)
            TrackType.MOON -> Color(0xFF3A4154)
        }
        val roadCenterColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFFB6895B)
            TrackType.FOREST -> Color(0xFF7D5A44)
            TrackType.CANYON -> Color(0xFFD97742)
            TrackType.ARCTIC -> Color(0xFFD7EFFA)
            TrackType.VOLCANO -> Color(0xFF32272A)
            TrackType.NEON_CITY -> Color(0xFF1E1B4B)
            TrackType.MOON -> Color(0xFF6B738C)
        }
        val roadEdgeColor = lerp(roadCenterColor, shoulderColor, 0.36f)
        val stripeColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFFFFE082)
            TrackType.FOREST -> Color(0xFFD7CCC8)
            TrackType.CANYON -> Color(0xFFFFCC80)
            TrackType.ARCTIC -> Color(0xFF7DD3FC)
            TrackType.VOLCANO -> Color(0xFFFF6D00)
            TrackType.NEON_CITY -> Color(0xFF00FFFF)
            TrackType.MOON -> Color(0xFF94A3B8)
        }
        val soilColor = trackType.groundFill
        val strataColor = when (trackType) {
            TrackType.CANYON -> Color(0xFFC25934)
            TrackType.VOLCANO -> Color(0xFFFF5400)
            TrackType.ARCTIC -> Color(0xFF569EC4)
            TrackType.NEON_CITY -> Color(0xFFFF00FF)
            else -> Color(
                red = (soilColor.red * 0.78f).coerceIn(0f, 1f),
                green = (soilColor.green * 0.78f).coerceIn(0f, 1f),
                blue = (soilColor.blue * 0.78f).coerceIn(0f, 1f)
            )
        }
        val strataEmissive = if (trackType == TrackType.VOLCANO || trackType == TrackType.NEON_CITY) 0.85f else 0f
        val deepRock = Color(
            red = (soilColor.red * 0.45f).coerceIn(0f, 1f),
            green = (soilColor.green * 0.45f).coerceIn(0f, 1f),
            blue = (soilColor.blue * 0.45f).coerceIn(0f, 1f)
        )

        var x0 = fromX
        var y0 = terrain.solidTerrainHeightAt(x0)
        var s0 = terrain.sampleAt(x0)

        var yF1_0 = frontTerrainHeightAt(terrain, x0, Z_FRONT_1)
        var yF2_0 = frontTerrainHeightAt(terrain, x0, Z_FRONT_2)
        var yF3_0 = frontTerrainHeightAt(terrain, x0, Z_FRONT_3)
        var yF4_0 = frontTerrainHeightAt(terrain, x0, Z_FRONT_4)
        var nF1_0 = frontNormalAt(terrain, x0, Z_FRONT_1)
        var nF2_0 = frontNormalAt(terrain, x0, Z_FRONT_2)
        var nF3_0 = frontNormalAt(terrain, x0, Z_FRONT_3)
        var nF4_0 = frontNormalAt(terrain, x0, Z_FRONT_4)

        var yH1_0 = backTerrainHeightAt(terrain, x0, Z_HILL_1)
        var yH2_0 = backTerrainHeightAt(terrain, x0, Z_HILL_2)
        var yH3_0 = backTerrainHeightAt(terrain, x0, Z_HILL_3)
        var yH4_0 = backTerrainHeightAt(terrain, x0, Z_HILL_4)
        var nH1_0 = backNormalAt(terrain, x0, Z_HILL_1)
        var nH2_0 = backNormalAt(terrain, x0, Z_HILL_2)
        var nH3_0 = backNormalAt(terrain, x0, Z_HILL_3)
        var nH4_0 = backNormalAt(terrain, x0, Z_HILL_4)

        while (x0 < toX) {
            val x1 = x0 + step
            val y1 = terrain.solidTerrainHeightAt(x1)
            val s1 = terrain.sampleAt(x1)
            val midX = (x0 + x1) * 0.5f
            val inBridge = terrain.bridgeAt(midX) != null

            val centerCol = if (inBridge) lerp(soilColor, deepRock, 0.35f) else roadCenterColor
            val edgeCol = if (inBridge) lerp(soilColor, deepRock, 0.42f) else roadEdgeColor
            val n0x = if (inBridge) 0f else s0.normalX
            val n0y = if (inBridge) 1f else s0.normalY
            val n1x = if (inBridge) 0f else s1.normalX
            val n1y = if (inBridge) 1f else s1.normalY
            val crown0 = if (inBridge) 0f else 0.032f
            val crown1 = if (inBridge) 0f else 0.032f

            // Crowned 2-strip road surface (subtle arched profile with tilted side normals)
            val nFront0 = normalize3(n0x, n0y, 0.14f)
            val nFront1 = normalize3(n1x, n1y, 0.14f)
            val nBack0 = normalize3(n0x, n0y, -0.14f)
            val nBack1 = normalize3(n1x, n1y, -0.14f)
            val nMid0 = Triple(n0x, n0y, 0f)
            val nMid1 = Triple(n1x, n1y, 0f)

            emitSmoothStrip(
                mesh, x0, x1, Z_ROAD, 0f,
                y0, y1, y0 + crown0, y1 + crown1,
                nFront0, nFront1, nMid0, nMid1,
                edgeCol, centerCol
            )
            emitSmoothStrip(
                mesh, x0, x1, 0f, -Z_ROAD,
                y0 + crown0, y1 + crown1, y0, y1,
                nMid0, nMid1, nBack0, nBack1,
                centerCol, edgeCol
            )

            // Rounded roadside verges / shoulders
            val shoulderEmissive = if (trackType == TrackType.VOLCANO || trackType == TrackType.NEON_CITY) 0.34f else 0f
            val nShF0 = normalize3(n0x, n0y * 0.90f, 0.36f)
            val nShF1 = normalize3(n1x, n1y * 0.90f, 0.36f)
            emitSmoothStrip(
                mesh, x0, x1, Z_SHOULDER, Z_ROAD,
                y0 - 0.05f, y1 - 0.05f, y0, y1,
                nShF0, nShF1, nFront0, nFront1,
                shoulderColor, edgeCol, shoulderEmissive
            )
            val nShB0 = normalize3(n0x, n0y * 0.95f, -0.22f)
            val nShB1 = normalize3(n1x, n1y * 0.95f, -0.22f)
            emitSmoothStrip(
                mesh, x0, x1, -Z_ROAD, -Z_SHOULDER,
                y0, y1, y0 + 0.04f, y1 + 0.04f,
                nBack0, nBack1, nShB0, nShB1,
                edgeCol, shoulderColor, shoulderEmissive
            )

            // Soft center road dashes
            val dashPhase = ((x0 * 0.40f).toInt()) and 1
            if (!inBridge && dashPhase == 0) {
                mesh.addQuad(
                    x0 + 0.06f, y0 + crown0 + 0.018f, 0.14f,
                    x1 - 0.06f, y1 + crown1 + 0.018f, 0.14f,
                    x1 - 0.06f, y1 + crown1 + 0.018f, -0.14f,
                    x0 + 0.06f, y0 + crown0 + 0.018f, -0.14f,
                    stripeColor,
                    emissive = if (trackType == TrackType.VOLCANO || trackType == TrackType.NEON_CITY) 0.78f else 0f
                )
            }

            // Sculpted 4-band foreground landscape sloping down from roadside shoulder to shoreline / valley floor
            val yF1_1 = frontTerrainHeightAt(terrain, x1, Z_FRONT_1)
            val yF2_1 = frontTerrainHeightAt(terrain, x1, Z_FRONT_2)
            val yF3_1 = frontTerrainHeightAt(terrain, x1, Z_FRONT_3)
            val yF4_1 = frontTerrainHeightAt(terrain, x1, Z_FRONT_4)
            val nF1_1 = frontNormalAt(terrain, x1, Z_FRONT_1)
            val nF2_1 = frontNormalAt(terrain, x1, Z_FRONT_2)
            val nF3_1 = frontNormalAt(terrain, x1, Z_FRONT_3)
            val nF4_1 = frontNormalAt(terrain, x1, Z_FRONT_4)

            val frontSlopeColor = lerp(soilColor, meadowColor, 0.35f)
            val frontShoreColor = lerp(strataColor, soilColor, 0.45f)
            emitSmoothStrip(
                mesh, x0, x1, Z_FRONT_1, Z_SHOULDER,
                yF1_0, yF1_1, y0 - 0.05f, y1 - 0.05f,
                nF1_0, nF1_1, nShF0, nShF1,
                frontSlopeColor, shoulderColor
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_FRONT_2, Z_FRONT_1,
                yF2_0, yF2_1, yF1_0, yF1_1,
                nF2_0, nF2_1, nF1_0, nF1_1,
                frontShoreColor, frontSlopeColor, strataEmissive * 0.45f
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_FRONT_3, Z_FRONT_2,
                yF3_0, yF3_1, yF2_0, yF2_1,
                nF3_0, nF3_1, nF2_0, nF2_1,
                deepRock, frontShoreColor
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_FRONT_4, Z_FRONT_3,
                yF4_0, yF4_1, yF3_0, yF3_1,
                nF4_0, nF4_1, nF3_0, nF3_1,
                lerp(deepRock, Color(0xFF090D16), 0.35f), deepRock
            )
            mesh.addQuad(
                x0, yF4_0 - 22f, Z_FRONT_4 + 0.5f,
                x1, yF4_1 - 22f, Z_FRONT_4 + 0.5f,
                x1, yF4_1, Z_FRONT_4,
                x0, yF4_0, Z_FRONT_4,
                deepRock
            )

            // Smooth 4-band curved hillside terrain with blended vertex normals
            val yH1_1 = backTerrainHeightAt(terrain, x1, Z_HILL_1)
            val yH2_1 = backTerrainHeightAt(terrain, x1, Z_HILL_2)
            val yH3_1 = backTerrainHeightAt(terrain, x1, Z_HILL_3)
            val yH4_1 = backTerrainHeightAt(terrain, x1, Z_HILL_4)
            val nH1_1 = backNormalAt(terrain, x1, Z_HILL_1)
            val nH2_1 = backNormalAt(terrain, x1, Z_HILL_2)
            val nH3_1 = backNormalAt(terrain, x1, Z_HILL_3)
            val nH4_1 = backNormalAt(terrain, x1, Z_HILL_4)

            emitSmoothStrip(
                mesh, x0, x1, -Z_SHOULDER, Z_HILL_1,
                y0 + 0.04f, y1 + 0.04f, yH1_0, yH1_1,
                nShB0, nShB1, nH1_0, nH1_1,
                shoulderColor, meadowColor
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_HILL_1, Z_HILL_2,
                yH1_0, yH1_1, yH2_0, yH2_1,
                nH1_0, nH1_1, nH2_0, nH2_1,
                meadowColor, midHillColor
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_HILL_2, Z_HILL_3,
                yH2_0, yH2_1, yH3_0, yH3_1,
                nH2_0, nH2_1, nH3_0, nH3_1,
                midHillColor, backHillColor
            )
            emitSmoothStrip(
                mesh, x0, x1, Z_HILL_3, Z_HILL_4,
                yH3_0, yH3_1, yH4_0, yH4_1,
                nH3_0, nH3_1, nH4_0, nH4_1,
                backHillColor, lerp(backHillColor, deepRock, 0.25f)
            )
            mesh.addQuad(
                x0, yH4_0, Z_HILL_4,
                x1, yH4_1, Z_HILL_4,
                x1, yH4_1 - 22f, Z_HILL_4 - 0.6f,
                x0, yH4_0 - 22f, Z_HILL_4 - 0.6f,
                deepRock
            )

            x0 = x1
            y0 = y1
            s0 = s1
            yF1_0 = yF1_1; yF2_0 = yF2_1; yF3_0 = yF3_1; yF4_0 = yF4_1
            nF1_0 = nF1_1; nF2_0 = nF2_1; nF3_0 = nF3_1; nF4_0 = nF4_1
            yH1_0 = yH1_1; yH2_0 = yH2_1; yH3_0 = yH3_1; yH4_0 = yH4_1
            nH1_0 = nH1_1; nH2_0 = nH2_1; nH3_0 = nH3_1; nH4_0 = nH4_1
        }

        // Suspension Bridge Towers & River/Ravine Water under Bridges
        for (bridge in terrain.bridgesInRange(fromX, toX)) {
            addBridgeTowers(mesh, shadowMesh, bridge.xStart, bridge.deckStartY, bridge.xEnd, bridge.deckEndY)
            val streamColor = if (trackType == TrackType.VOLCANO) Color(0xFFFF5400) else Color(0xFF0284C7)
            val streamEmissive = if (trackType == TrackType.VOLCANO) 0.92f else 0.20f
            val streamY = (bridge.deckStartY + bridge.deckEndY) * 0.5f - 3.35f
            liquidMesh.addQuad(
                bridge.xStart + 1.5f, streamY, 2.2f,
                bridge.xEnd - 1.5f, streamY, 2.2f,
                bridge.xEnd - 1.5f, streamY, -6.5f,
                bridge.xStart + 1.5f, streamY, -6.5f,
                streamColor,
                emissive = streamEmissive
            )
        }

        // 3D Stunt Launch Ramps with smooth curved transitions
        for (ramp in terrain.rampsInRange(fromX, toX)) {
            addStuntRamp(mesh, terrain, ramp.xStart, ramp.xEnd, ramp.liftHeight)
        }

        // Interactive Surface Zones (Ice, Mud, Boost Pads)
        for (zone in terrain.surfaceZonesInRange(fromX, toX)) {
            addSurfaceZoneOverlay(mesh, terrain, zone.xStart, zone.xEnd, zone.type)
        }

        // Glistening Lakes / Molten Lava Rivers alongside deep foreground valleys + Wet Road Puddles
        buildValleyLiquids(liquidMesh, terrain, trackType, fromX, toX)
        buildRoadPuddles(liquidMesh, terrain, trackType, fromX, toX)

        // Roadside houses, trees, wind-swaying foliage, soft shadows, organic rocks & animated anchors
        val startProp = (((fromX / 8f).toInt()) * 8).coerceAtLeast(8)
        var px = startProp
        while (px <= toX.toInt()) {
            val fx = px.toFloat()
            val clearOfBridgeAndRamp = terrain.bridgeAt(fx) == null &&
                terrain.bridgeAt(fx - 3.5f) == null &&
                terrain.bridgeAt(fx + 3.5f) == null &&
                terrain.rampAt(fx) == null
            if (clearOfBridgeAndRamp) {
                WorldProps3D.addGroundedProps(
                    mesh = mesh,
                    foliageMesh = foliageMesh,
                    shadowMesh = shadowMesh,
                    animatedAnchors = animatedAnchors,
                    terrain = terrain,
                    trackType = trackType,
                    x = fx,
                    seed = px,
                    backHeightAt = { bx, bz -> backTerrainHeightAt(terrain, bx, bz) },
                    frontHeightAt = { fxPos, fzPos -> frontTerrainHeightAt(terrain, fxPos, fzPos) }
                )
            }
            px += 8
        }

        // 500m Checkpoints + Best Record + Summit Gate
        val firstCheckpoint = (((fromX / 500f).toInt()) * 500).coerceAtLeast(500)
        var cp = firstCheckpoint
        while (cp <= toX.toInt()) {
            val cx = cp.toFloat()
            val cy = terrain.heightAt(cx)
            val isSummit = cp.toLong() == trackType.summitDistanceMeters
            val archColor = if (isSummit) Color(0xFFFFC82C) else Color(0xFF00E5FF)
            addArchGate(mesh, shadowMesh, cx, cy, archColor, isSummit)
            cp += 500
        }

        if (bestDistance >= 20L && bestDistance.toFloat() in fromX..toX) {
            val bx = bestDistance.toFloat()
            val by = terrain.heightAt(bx) - 0.25f
            mesh.addCylinderY(bx, by, -2.35f, 0.08f, 0.06f, 3.45f, 10, Color(0xFFE2E8F0))
            mesh.addSphere(bx, by + 3.48f, -2.35f, 0.12f, 0.12f, 0.12f, 4, 7, Color(0xFFFFC82C), 0.7f)
            mesh.addRoundedBox(bx + 0.6f, by + 3.05f, -2.35f, 1.2f, 0.56f, 0.10f, 0.04f, Color(0xFFFFC82C), 0.7f)
        }
    }

    private fun addBridgeTowers(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float
    ) {
        val postCol = Color(0xFF78350F)
        val capCol = Color(0xFFFFC82C)
        val cableCol = Color(0xFF94A3B8)
        for ((px, py) in listOf(x0 to y0, x1 to y1)) {
            for (zSide in floatArrayOf(-1.55f, 1.55f)) {
                mesh.addCylinderY(px, py - 0.25f, zSide, 0.20f, 0.16f, 2.55f, 10, postCol)
                mesh.addRoundedBox(px, py + 2.34f, zSide, 0.42f, 0.20f, 0.42f, 0.05f, Color(0xFF334155))
                mesh.addSphere(px, py + 2.56f, zSide, 0.16f, 0.16f, 0.16f, 4, 8, capCol, 0.80f)
            }
            mesh.addRoundedBox(px, py + 2.15f, 0f, 0.22f, 0.20f, 3.25f, 0.05f, postCol)
            addDropShadow(shadowMesh, px, py + 0.03f, 0f, 0.85f, 3.4f)
        }
        // Smooth 8-segment parabolic suspension cables spanning towers
        val spanSteps = 8
        for (zSide in floatArrayOf(-1.55f, 1.55f)) {
            val pts = (0..spanSteps).map { s ->
                val t = s.toFloat() / spanSteps
                val cx = x0 + (x1 - x0) * t
                val baseCableY = (y0 + 2.25f) * (1f - t) + (y1 + 2.25f) * t
                val sag = 4f * t * (1f - t) * 1.30f
                Triple(cx, baseCableY - sag, zSide)
            }
            mesh.addCurvedTube(pts, 0.065f, cableCol)
        }
    }

    private fun addStuntRamp(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        xStart: Float,
        xEnd: Float,
        liftHeight: Float
    ) {
        val steps = 10
        val dx = (xEnd - xStart) / steps
        val deckCol = Color(0xFFEAB308)
        val sideCol = Color(0xFF334155)
        val stripeCol = Color(0xFFFF6B1A)

        fun rampSurfaceY(x: Float, t: Float): Float {
            return terrain.baseHillHeightAt(x) + (t * t * 0.42f + t * 0.58f) * liftHeight
        }

        for (i in 0 until steps) {
            val rx0 = xStart + i * dx
            val rx1 = rx0 + dx
            val b0 = terrain.baseHillHeightAt(rx0)
            val b1 = terrain.baseHillHeightAt(rx1)
            val t0 = i.toFloat() / steps
            val t1 = (i + 1).toFloat() / steps
            val h0 = rampSurfaceY(rx0, t0)
            val h1 = rampSurfaceY(rx1, t1)
            val slope = (h1 - h0) / dx.coerceAtLeast(0.05f)
            val (nx, ny, nz) = normalize3(-slope, 1f, 0f)
            val c = if (i % 2 == 0) deckCol else stripeCol

            mesh.addVertex(rx0, h0 + 0.04f, 1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)
            mesh.addVertex(rx1, h1 + 0.04f, 1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)
            mesh.addVertex(rx1, h1 + 0.04f, -1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)
            mesh.addVertex(rx0, h0 + 0.04f, 1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)
            mesh.addVertex(rx1, h1 + 0.04f, -1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)
            mesh.addVertex(rx0, h0 + 0.04f, -1.25f, nx, ny, nz, c.red, c.green, c.blue, 0.25f)

            mesh.addQuad(
                rx0, b0, 1.25f,
                rx1, b1, 1.25f,
                rx1, h1 + 0.04f, 1.25f,
                rx0, h0 + 0.04f, 1.25f,
                sideCol
            )
            mesh.addQuad(
                rx0, b0, -1.25f,
                rx0, h0 + 0.04f, -1.25f,
                rx1, h1 + 0.04f, -1.25f,
                rx1, b1, -1.25f,
                sideCol
            )
        }
        val endBase = terrain.baseHillHeightAt(xEnd)
        val endTop = endBase + liftHeight + 0.04f
        mesh.addRoundedBox(xEnd - 0.06f, (endBase + endTop) * 0.5f, 0f, 0.14f, (endTop - endBase).coerceAtLeast(0.2f), 2.54f, 0.04f, Color(0xFFFF3B5C), emissive = 0.48f)
    }

    private fun addSurfaceZoneOverlay(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        xStart: Float,
        xEnd: Float,
        type: SurfaceZoneType
    ) {
        val (col, emissive) = when (type) {
            SurfaceZoneType.ICE -> Color(0xFFBAE6FD) to 0.35f
            SurfaceZoneType.MUD -> Color(0xFF4A3122) to 0.0f
            SurfaceZoneType.SAND -> Color(0xFFE08E45) to 0.04f
            SurfaceZoneType.ASH -> Color(0xFF3F3F46) to 0.08f
            SurfaceZoneType.BOOST_PAD -> Color(0xFF00E5FF) to 0.92f
            SurfaceZoneType.NORMAL -> return
        }
        val step = 1.25f
        var x0 = xStart
        while (x0 < xEnd) {
            val x1 = (x0 + step).coerceAtMost(xEnd)
            val y0 = terrain.heightAt(x0) + 0.048f
            val y1 = terrain.heightAt(x1) + 0.048f
            mesh.addQuad(
                x0, y0, 1.18f,
                x1, y1, 1.18f,
                x1, y1, -1.18f,
                x0, y0, -1.18f,
                col,
                emissive = emissive
            )
            if (type == SurfaceZoneType.BOOST_PAD) {
                mesh.addQuad(
                    x0 + 0.2f, y0 + 0.015f, 0.42f,
                    x1 - 0.1f, y1 + 0.015f, 0.0f,
                    x1 - 0.1f, y1 + 0.015f, -0.0f,
                    x0 + 0.2f, y0 + 0.015f, -0.42f,
                    Color.White,
                    emissive = 0.95f
                )
            }
            x0 = x1
        }
    }

    private fun addDropShadow(
        shadowMesh: MeshBuffer,
        cx: Float,
        groundY: Float,
        cz: Float,
        width: Float,
        depth: Float
    ) {
        WorldProps3D.addDropShadow(shadowMesh, cx, groundY, cz, width, depth)
    }

    private fun buildValleyLiquids(
        liquidMesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        fromX: Float,
        toX: Float
    ) {
        val (liquidColor, emissive) = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF0EA5E9) to 0.14f
            TrackType.FOREST -> Color(0xFF0D9488) to 0.12f
            TrackType.ARCTIC -> Color(0xFF38BDF8) to 0.25f
            TrackType.VOLCANO -> Color(0xFFFF5400) to 0.92f
            TrackType.NEON_CITY -> Color(0xFF7C3AED) to 0.48f
            else -> return
        }
        val step = 1.5f
        var lx = fromX
        while (lx < toX) {
            val lx1 = lx + step
            val y = terrain.solidTerrainHeightAt((lx + lx1) * 0.5f)
            val surfaceY = y - 2.15f
            liquidMesh.addQuad(
                lx, surfaceY, 4.45f,
                lx1, surfaceY, 4.45f,
                lx1, surfaceY, 12.2f,
                lx, surfaceY, 12.2f,
                liquidColor,
                emissive = emissive
            )
            lx = lx1
        }
    }

    private fun buildRoadPuddles(
        liquidMesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        fromX: Float,
        toX: Float
    ) {
        val (puddleColor, emissive) = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF38BDF8) to 0.16f
            TrackType.FOREST -> Color(0xFF2DD4BF) to 0.14f
            TrackType.ARCTIC -> Color(0xFFBAE6FD) to 0.28f
            TrackType.NEON_CITY -> Color(0xFF00FFFF) to 0.42f
            else -> return
        }
        val startP = (((fromX / 18f).toInt()) * 18).coerceAtLeast(18)
        var px = startP
        while (px <= toX.toInt()) {
            val fx = px.toFloat()
            if (terrain.bridgeAt(fx) == null && terrain.surfaceZoneAt(fx) == null && ((px * 7) % 5 == 0 || (px * 3) % 7 == 0)) {
                val sample = terrain.sampleAt(fx)
                if (kotlin.math.abs(sample.normalX) < 0.22f) {
                    val segs = 3
                    val halfLen = 1.65f
                    val dx = (halfLen * 2f) / segs
                    val zCenter = if ((px % 2) == 0) 0.36f else -0.32f
                    val halfW = 0.62f
                    for (i in 0 until segs) {
                        val x0 = fx - halfLen + i * dx
                        val x1 = x0 + dx
                        val t0 = kotlin.math.sin(((i.toFloat() / segs) * PI).toFloat()).coerceAtLeast(0.45f)
                        val t1 = kotlin.math.sin((((i + 1).toFloat() / segs) * PI).toFloat()).coerceAtLeast(0.45f)
                        val y0 = terrain.solidTerrainHeightAt(x0) + 0.044f
                        val y1 = terrain.solidTerrainHeightAt(x1) + 0.044f
                        liquidMesh.addQuad(
                            x0, y0, zCenter + halfW * t0,
                            x1, y1, zCenter + halfW * t1,
                            x1, y1, zCenter - halfW * t1,
                            x0, y0, zCenter - halfW * t0,
                            puddleColor,
                            emissive = emissive
                        )
                    }
                }
            }
            px += 18
        }
    }

    private fun addArchGate(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        y: Float,
        accent: Color,
        isSummit: Boolean
    ) {
        val base = y - 0.35f
        val h = if (isSummit) 5.15f else 4.25f
        mesh.addCylinderY(x, base, -2.35f, 0.26f, 0.16f, h, 10, Color(0xFF1E293B))
        mesh.addCylinderY(x, base, 2.35f, 0.26f, 0.16f, h, 10, Color(0xFF1E293B))
        mesh.addRoundedBox(x, base + h + 0.28f, 0f, 0.44f, 0.60f, 5.15f, 0.10f, Color(0xFF0F172A))
        mesh.addRoundedBox(x, base + h + 0.28f, 0f, 0.48f, 0.24f, 4.90f, 0.06f, accent, 0.90f)
        mesh.addSphere(x, base + h + 0.85f, -2.35f, 0.24f, 0.24f, 0.24f, 5, 10, accent, 0.95f)
        mesh.addSphere(x, base + h + 0.85f, 2.35f, 0.24f, 0.24f, 0.24f, 5, 10, accent, 0.95f)
        if (isSummit) {
            mesh.addRoundedBox(x, base + h + 1.05f, 0f, 0.50f, 0.44f, 2.4f, 0.09f, Color(0xFFFF6B1A), 0.92f)
        }
        WorldProps3D.addDropShadow(shadowMesh, x - 0.45f, y + 0.04f, 0f, 1.0f, 5.0f)
    }

    fun buildParallaxMountains(
        mesh: MeshBuffer,
        trackType: TrackType,
        fromX: Float,
        toX: Float
    ) {
        mesh.clear()
        val step = 3.2f
        val layers = listOf(
            Triple(-19f, 6.2f, trackType.hillFront),
            Triple(-31f, 11.0f, trackType.hillBack),
            Triple(-44f, 16.0f, Color(
                red = (trackType.hillBack.red * 0.70f + trackType.skyBottom.red * 0.30f).coerceIn(0f, 1f),
                green = (trackType.hillBack.green * 0.70f + trackType.skyBottom.green * 0.30f).coerceIn(0f, 1f),
                blue = (trackType.hillBack.blue * 0.70f + trackType.skyBottom.blue * 0.30f).coerceIn(0f, 1f)
            ))
        )
        val hasSnowCap = trackType == TrackType.ARCTIC || trackType == TrackType.FOREST || trackType == TrackType.COUNTRYSIDE
        for ((layerIdx, layer) in layers.withIndex()) {
            val (zPos, amp, baseCol) = layer
            val sunlitCol = lerp(baseCol, Color.White, 0.16f)
            val snowCol = if (trackType == TrackType.ARCTIC) Color(0xFFE0F2FE) else Color(0xFFF1F5F9)
            val baseDarkCol = lerp(baseCol, Color(0xFF0B1120), 0.28f)

            fun ridgeH(x: Float): Float =
                amp * (0.58f +
                    0.46f * sin(x * 0.042f + zPos) +
                    0.28f * cos(x * 0.019f - zPos * 0.45f) +
                    0.14f * sin(x * 0.095f + layerIdx * 1.3f))

            fun ridgeNormal(x: Float): Triple<Float, Float, Float> {
                val eps = 0.8f
                val dh = (ridgeH(x + eps) - ridgeH(x - eps)) / (2f * eps)
                return normalize3(-dh, 0.65f, 0.72f)
            }

            fun peakColor(h: Float): Color {
                val normH = ((h - amp * 0.2f) / (amp * 1.3f)).coerceIn(0f, 1f)
                val body = lerp(baseDarkCol, sunlitCol, normH * 0.85f)
                return if (hasSnowCap && normH > 0.68f) {
                    lerp(body, snowCol, ((normH - 0.68f) / 0.32f).coerceIn(0f, 0.82f))
                } else {
                    body
                }
            }

            var mx = fromX
            var h0 = ridgeH(mx)
            var n0 = ridgeNormal(mx)
            var c0 = peakColor(h0)
            val floor = -58f
            val em = 0.07f

            while (mx < toX) {
                val mx1 = mx + step
                val h1 = ridgeH(mx1)
                val n1 = ridgeNormal(mx1)
                val c1 = peakColor(h1)

                mesh.addVertex(mx, floor, zPos, 0f, 0.2f, 0.98f, baseDarkCol.red, baseDarkCol.green, baseDarkCol.blue, em)
                mesh.addVertex(mx1, floor, zPos, 0f, 0.2f, 0.98f, baseDarkCol.red, baseDarkCol.green, baseDarkCol.blue, em)
                mesh.addVertex(mx1, h1, zPos + 0.8f, n1.first, n1.second, n1.third, c1.red, c1.green, c1.blue, em)

                mesh.addVertex(mx, floor, zPos, 0f, 0.2f, 0.98f, baseDarkCol.red, baseDarkCol.green, baseDarkCol.blue, em)
                mesh.addVertex(mx1, h1, zPos + 0.8f, n1.first, n1.second, n1.third, c1.red, c1.green, c1.blue, em)
                mesh.addVertex(mx, h0, zPos + 0.8f, n0.first, n0.second, n0.third, c0.red, c0.green, c0.blue, em)

                mx = mx1
                h0 = h1; n0 = n1; c0 = c1
            }
        }
    }

    fun buildSkyBackdrop(
        mesh: MeshBuffer,
        trackType: TrackType,
        nightFactor: Float = 0f,
        sunsetFactor: Float = 0f
    ) {
        mesh.clear()
        val zSky = -56f
        val nightTop = Color(0xFF050816)
        val nightBot = Color(0xFF0F172A)
        val sunsetTop = Color(0xFF311B4E)
        val sunsetBot = Color(0xFFFF6B35)

        val top = if (trackType == TrackType.MOON) {
            trackType.skyTop
        } else {
            val withSunset = lerp(trackType.skyTop, sunsetTop, sunsetFactor.coerceIn(0f, 1f))
            lerp(withSunset, nightTop, nightFactor.coerceIn(0f, 1f))
        }
        val bot = if (trackType == TrackType.MOON) {
            trackType.skyBottom
        } else {
            val withSunset = lerp(trackType.skyBottom, sunsetBot, sunsetFactor.coerceIn(0f, 1f))
            lerp(withSunset, nightBot, nightFactor.coerceIn(0f, 1f))
        }

        mesh.addVertex(-130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)

        mesh.addVertex(-130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)
        mesh.addVertex(-130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)

        // Smooth round stars during Night / Moon
        if (trackType == TrackType.MOON || nightFactor > 0.25f) {
            for (i in 0..34) {
                val sx = ((i * 23) % 98) - 49f
                val sy = ((i * 13) % 28) + 4f
                val r = if (i % 4 == 0) 0.24f else 0.16f
                mesh.addSphere(sx, sy, zSky + 2f, r, r, 0.12f, 3, 5, Color.White, 1.0f)
            }
        }

        when (trackType) {
            TrackType.COUNTRYSIDE, TrackType.FOREST, TrackType.CANYON -> {
                if (nightFactor < 0.7f) {
                    val sunY = 18f - sunsetFactor * 9f - nightFactor * 14f
                    val sunColor = lerp(
                        when (trackType) {
                            TrackType.CANYON -> Color(0xFFFFB74D)
                            TrackType.FOREST -> Color(0xFFE0F7FA)
                            else -> Color(0xFFFFF59D)
                        },
                        Color(0xFFFF5722),
                        sunsetFactor
                    )
                    // Outer atmospheric halo + inner solar disc
                    mesh.addSphere(26f, sunY, zSky + 3.4f, 6.2f, 6.2f, 0.8f, 6, 12, lerp(sunColor, bot, 0.55f), 0.75f)
                    mesh.addSphere(26f, sunY, zSky + 4.2f, 4.1f, 4.1f, 1.2f, 6, 14, sunColor, 1.0f)
                } else {
                    mesh.addSphere(22f, 19f, zSky + 4f, 3.3f, 3.3f, 1.0f, 6, 12, Color(0xFFE2E8F0), 1.0f)
                }
            }
            TrackType.ARCTIC -> {
                // Smooth undulating Arctic Aurora ribbons
                val segs = 14
                for (i in 0 until segs) {
                    val t0 = i.toFloat() / segs
                    val t1 = (i + 1).toFloat() / segs
                    val ax0 = -48f + t0 * 96f
                    val ax1 = -48f + t1 * 96f
                    val ay0 = 18.5f + sin(t0 * 5.2f) * 3.1f
                    val ay1 = 18.5f + sin(t1 * 5.2f) * 3.1f
                    mesh.addQuad(
                        ax0, ay0 - 2.2f, zSky + 3f,
                        ax1, ay1 - 2.2f, zSky + 3f,
                        ax1, ay1 + 2.4f, zSky + 3.4f,
                        ax0, ay0 + 2.4f, zSky + 3.4f,
                        Color(0xFF2EE59D),
                        0.92f
                    )
                    val by0 = 22.5f + cos(t0 * 4.4f) * 2.5f
                    val by1 = 22.5f + cos(t1 * 4.4f) * 2.5f
                    mesh.addQuad(
                        ax0, by0 - 1.4f, zSky + 3.6f,
                        ax1, by1 - 1.4f, zSky + 3.6f,
                        ax1, by1 + 1.6f, zSky + 4.0f,
                        ax0, by0 + 1.6f, zSky + 4.0f,
                        Color(0xFF00E5FF),
                        0.85f
                    )
                }
                mesh.addSphere(-24f, 20f, zSky + 4.5f, 3.2f, 3.2f, 1.0f, 6, 12, Color(0xFFE0F2FE), 0.95f)
            }
            TrackType.VOLCANO -> {
                val sunCol = lerp(Color(0xFFFF6B1A), Color(0xFF991B1B), nightFactor)
                mesh.addSphere(24f, 15f - nightFactor * 5f, zSky + 3.5f, 7.2f, 7.2f, 0.9f, 6, 12, Color(0xFF9A3412), 0.72f)
                mesh.addSphere(24f, 15f - nightFactor * 5f, zSky + 4.2f, 4.9f, 4.9f, 1.2f, 6, 14, sunCol, 1.0f)
            }
            TrackType.MOON -> {
                mesh.addSphere(26f, 18f, zSky + 4f, 4.8f, 4.8f, 2.5f, 8, 16, Color(0xFF38BDF8), 0.92f)
                mesh.addSphere(25.2f, 18.8f, zSky + 6.4f, 2.2f, 1.6f, 0.5f, 5, 10, Color(0xFF1FE074), 0.88f)
            }
            TrackType.NEON_CITY -> {
                // Retro synthwave horizon sun + cyber grid beams
                mesh.addSphere(18f, 15.5f, zSky + 3.4f, 9.5f, 9.5f, 1.2f, 8, 16, Color(0xFFFF007F), 0.90f)
                mesh.addSphere(18f, 17.5f, zSky + 4.4f, 6.2f, 6.2f, 1.4f, 8, 16, Color(0xFFFF9E00), 1.0f)
                for (band in 0..3) {
                    val by = 11.5f + band * 1.65f
                    mesh.addQuad(
                        8f, by - 0.25f, zSky + 5.8f,
                        28f, by - 0.25f, zSky + 5.8f,
                        28f, by + 0.25f, zSky + 5.8f,
                        8f, by + 0.25f, zSky + 5.8f,
                        bot,
                        1.0f
                    )
                }
                for (i in 0..24) {
                    val sx = ((i * 29) % 96) - 48f
                    val sy = ((i * 11) % 24) + 14f
                    val col = if (i % 2 == 0) Color(0xFF00FFFF) else Color(0xFFFF00FF)
                    mesh.addSphere(sx, sy, zSky + 2.2f, 0.22f, 0.22f, 0.14f, 3, 5, col, 1.0f)
                }
            }
        }
    }

    fun buildDriftingClouds(
        mesh: MeshBuffer,
        trackType: TrackType,
        nightFactor: Float = 0f,
        sunsetFactor: Float = 0f
    ) {
        mesh.clear()
        if (trackType == TrackType.MOON || trackType == TrackType.ARCTIC) return
        val zCloud = -48f

        fun addVolumetricCloud(cx: Float, cy: Float, z: Float, scale: Float, cloudCol: Color, shadeCol: Color) {
            mesh.addSphere(cx, cy - 0.35f * scale, z, 4.4f * scale, 1.25f * scale, 1.0f, 4, 8, shadeCol, 0.72f)
            mesh.addSphere(cx - 2.4f * scale, cy + 0.15f * scale, z + 0.2f, 2.5f * scale, 1.35f * scale, 1.0f, 4, 8, cloudCol, 0.80f)
            mesh.addSphere(cx + 0.3f * scale, cy + 0.70f * scale, z + 0.3f, 3.0f * scale, 1.70f * scale, 1.1f, 5, 9, cloudCol, 0.82f)
            mesh.addSphere(cx + 2.7f * scale, cy + 0.18f * scale, z + 0.2f, 2.4f * scale, 1.25f * scale, 1.0f, 4, 8, cloudCol, 0.80f)
        }

        val (cloudCol, cloudShade) = if (trackType == TrackType.VOLCANO) {
            Color(0xFF442C26) to Color(0xFF271815)
        } else {
            val baseLight = lerp(Color(0xFFF8FAFC), Color(0xFFFFB4A2), sunsetFactor * 0.55f)
            val baseShade = lerp(Color(0xFFCBD5E1), Color(0xFF9D4EDD), sunsetFactor * 0.42f)
            lerp(baseLight, Color(0xFF475569), nightFactor) to lerp(baseShade, Color(0xFF1E293B), nightFactor)
        }

        val cloudOffsets = listOf(
            Triple(-34f, 16f, 1.05f),
            Triple(-9f, 21f, 1.20f),
            Triple(15f, 15f, 0.90f),
            Triple(43f, 20f, 1.10f)
        )
        // Duplicate at +90f so a modulo-90f drift wraps seamlessly offscreen
        for ((cx, cy, sc) in cloudOffsets) {
            addVolumetricCloud(cx, cy, zCloud, sc, cloudCol, cloudShade)
            addVolumetricCloud(cx + 90f, cy, zCloud, sc, cloudCol, cloudShade)
        }
    }

    fun buildBirdMesh(mesh: MeshBuffer) {
        mesh.clear()
        val bodyColor = Color(0xFF0F172A)
        val wingColor = Color(0xFF1E293B)
        // Sleek tapered body
        mesh.addSphere(0f, 0f, 0f, 0.16f, 0.055f, 0.055f, 3, 6, bodyColor)
        // Left & right angled V-wings extending along Z and slightly +Y so Y-scaling flaps them cleanly
        mesh.addTriangle(
            0.05f, 0.02f, 0.02f,
            -0.06f, 0.01f, 0.02f,
            -0.10f, 0.19f, 0.34f,
            wingColor
        )
        mesh.addTriangle(
            0.05f, 0.02f, -0.02f,
            -0.10f, 0.19f, -0.34f,
            -0.06f, 0.01f, -0.02f,
            wingColor
        )
    }

    fun buildWindmillBladesMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addCylinderZ(0f, 0f, 0f, 0.16f, 0.18f, 12, Color(0xFF334155), Color(0xFFFF6B1A))
        for (i in 0..3) {
            val a = i * 1.5708f
            val ca = cos(a); val sa = sin(a)
            val pts = listOf(
                Triple(ca * 0.12f, sa * 0.12f, 0f),
                Triple(ca * 0.72f, sa * 0.72f, 0.04f),
                Triple(ca * 1.32f, sa * 1.32f, 0f)
            )
            mesh.addCurvedTube(pts, 0.16f, Color(0xFFF8FAFC))
        }
    }

    fun buildRadarDishMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addCylinderY(0f, 0f, 0f, 0.12f, 0.56f, 0.40f, 14, Color(0xFFCBD5E1))
        mesh.addSphere(0f, 0.44f, 0f, 0.14f, 0.14f, 0.14f, 5, 8, Color(0xFF00E5FF), 0.95f)
    }

    fun buildCrateMesh(mesh: MeshBuffer, isNitroBarrel: Boolean) {
        mesh.clear()
        if (isNitroBarrel) {
            mesh.addCylinderY(0f, -0.40f, 0f, 0.36f, 0.36f, 0.86f, 14, Color(0xFF0F172A))
            mesh.addRingY(0f, -0.36f, 0f, 0.36f, 0.035f, 14, Color(0xFF475569))
            mesh.addRingY(0f, 0.42f, 0f, 0.36f, 0.035f, 14, Color(0xFF475569))
            mesh.addCylinderY(0f, -0.15f, 0f, 0.38f, 0.38f, 0.34f, 14, Color(0xFF00E5FF), emissive = 0.85f)
        } else {
            mesh.addRoundedBox(0f, 0f, 0f, 0.84f, 0.84f, 0.84f, 0.09f, Color(0xFFB45309))
            mesh.addRoundedBox(0f, 0f, 0f, 0.88f, 0.14f, 0.88f, 0.04f, Color(0xFF78350F))
            mesh.addRoundedBox(0f, 0.34f, 0f, 0.88f, 0.12f, 0.88f, 0.04f, Color(0xFF78350F))
            mesh.addRoundedBox(0f, -0.34f, 0f, 0.88f, 0.12f, 0.88f, 0.04f, Color(0xFF78350F))
        }
    }

    fun buildBarricadeMesh(mesh: MeshBuffer) {
        mesh.clear()
        val legColor = Color(0xFF334155)
        val hazardOrange = Color(0xFFFF6B1A)
        val stripeWhite = Color(0xFFF8FAFC)
        // A-frame steel legs on near/far edge of road
        for (zPos in floatArrayOf(-0.62f, 0.62f)) {
            mesh.addBeam(-0.26f, -0.56f, zPos, 0f, 0.52f, zPos, 0.055f, legColor)
            mesh.addBeam(0.26f, -0.56f, zPos, 0f, 0.52f, zPos, 0.055f, legColor)
        }
        // Striped horizontal smash boards
        mesh.addRoundedBox(0f, 0.28f, 0f, 0.22f, 0.30f, 1.48f, 0.04f, hazardOrange)
        mesh.addRoundedBox(0f, 0.28f, -0.28f, 0.25f, 0.31f, 0.26f, 0.02f, stripeWhite, 0.35f)
        mesh.addRoundedBox(0f, 0.28f, 0.28f, 0.25f, 0.31f, 0.26f, 0.02f, stripeWhite, 0.35f)
        mesh.addRoundedBox(0f, -0.14f, 0f, 0.20f, 0.24f, 1.44f, 0.04f, Color(0xFFB45309))
    }

    fun buildBoulderMesh(mesh: MeshBuffer, trackType: TrackType) {
        mesh.clear()
        val primary = when (trackType) {
            TrackType.ARCTIC -> Color(0xFFBAE6FD)
            TrackType.CANYON -> Color(0xFFC25934)
            TrackType.VOLCANO -> Color(0xFF27272A)
            TrackType.NEON_CITY -> Color(0xFF1E1B4B)
            TrackType.MOON -> Color(0xFF94A3B8)
            else -> Color(0xFF64748B)
        }
        val accent = when (trackType) {
            TrackType.ARCTIC -> Color(0xFFE0F2FE)
            TrackType.VOLCANO -> Color(0xFFFF6D00)
            TrackType.NEON_CITY -> Color(0xFF00FFFF)
            else -> Color(0xFF475569)
        }
        val emissive = if (trackType == TrackType.VOLCANO || trackType == TrackType.NEON_CITY) 0.78f else if (trackType == TrackType.ARCTIC) 0.25f else 0f
        mesh.addOrganicRock(0f, -0.04f, 0f, 0.62f, 0.48f, 0.72f, 17, 4, 8, primary)
        mesh.addOrganicRock(0.20f, 0.14f, 0.18f, 0.34f, 0.30f, 0.36f, 31, 3, 6, accent, emissive = emissive)
        mesh.addOrganicRock(-0.22f, -0.16f, -0.20f, 0.32f, 0.26f, 0.34f, 43, 3, 6, primary)
    }

    fun buildTireSpringMesh(mesh: MeshBuffer) {
        mesh.clear()
        val rubber = Color(0xFF1E293B)
        val springYellow = Color(0xFFFFC82C)
        val rimCyan = Color(0xFF00E5FF)
        mesh.addCylinderY(0f, -0.28f, 0f, 0.54f, 0.54f, 0.20f, 16, rubber)
        mesh.addCylinderY(0f, -0.08f, 0f, 0.38f, 0.38f, 0.18f, 14, springYellow, emissive = 0.68f)
        mesh.addCylinderY(0f, 0.10f, 0f, 0.52f, 0.48f, 0.18f, 16, rubber)
        mesh.addRingY(0f, 0.28f, 0f, 0.46f, 0.055f, 16, rimCyan, emissive = 0.90f)
    }

    fun buildCoinMesh(mesh: MeshBuffer, color: Color) {
        mesh.clear()
        val rim = Color(
            red = (color.red * 0.82f).coerceIn(0f, 1f),
            green = (color.green * 0.82f).coerceIn(0f, 1f),
            blue = (color.blue * 0.82f).coerceIn(0f, 1f)
        )
        mesh.addCylinderZ(0f, 0f, 0f, 0.42f, 0.14f, 18, rim, color, 0.55f)
        mesh.addTorusZ(0f, 0f, 0f, 0.39f, 0.045f, 18, 6, rim, 0.65f)
        mesh.addCylinderZ(0f, 0f, 0f, 0.25f, 0.17f, 14, color, Color.White, 0.72f)
        mesh.addRoundedBox(0f, 0f, 0f, 0.12f, 0.26f, 0.19f, 0.03f, color, 0.85f)
    }

    fun buildFuelCanMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addRoundedBox(0f, 0.01f, 0f, 0.66f, 0.76f, 0.44f, 0.09f, Color(0xFFFF3B5C), emissive = 0.35f)
        mesh.addRoundedBox(0f, 0.04f, 0f, 0.38f, 0.24f, 0.47f, 0.04f, Color.White, 0.4f)
        mesh.addRoundedBox(0f, 0.04f, 0f, 0.14f, 0.14f, 0.49f, 0.02f, Color(0xFF1FE074), 0.7f)
        mesh.addCylinderY(0.18f, 0.36f, 0f, 0.08f, 0.07f, 0.18f, 10, Color(0xFFFFC82C), emissive = 0.75f)
        mesh.addRoundedBox(-0.12f, 0.44f, 0f, 0.26f, 0.10f, 0.14f, 0.03f, Color(0xFF1E293B))
    }

    fun buildPowerUpMesh(mesh: MeshBuffer, coreColor: Color) {
        mesh.clear()
        mesh.addConeY(0f, 0f, 0f, 0.36f, 0.48f, 8, coreColor, emissive = 0.85f)
        mesh.addConeY(0f, 0f, 0f, 0.36f, -0.48f, 8, coreColor, emissive = 0.65f)
        mesh.addRingY(0f, 0f, 0f, 0.56f, 0.055f, 16, Color.White, emissive = 0.92f)
    }

    fun buildShieldHaloMesh(mesh: MeshBuffer, color: Color) {
        mesh.clear()
        mesh.addRingY(0f, 0.20f, 0f, 2.05f, 0.07f, 24, color, emissive = 0.95f)
        mesh.addRingY(0f, 0.65f, 0f, 1.85f, 0.05f, 24, color, emissive = 0.85f)
    }
}
