package com.example.engine3d

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.TrackType
import com.example.game.SurfaceZoneType
import com.example.game.TerrainEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object WorldMesh3D {

    private const val Z_ROAD = 1.42f
    private const val Z_SHOULDER = 2.25f
    private const val Z_MEADOW_MID = -7.6f
    private const val Z_MEADOW_FAR = -15.5f

    private fun backTerrainHeightAt(terrain: TerrainEngine, x: Float, z: Float): Float {
        val roadY = terrain.solidTerrainHeightAt(x)
        if (z >= -Z_SHOULDER) return roadY
        val distFromShoulder = (-Z_SHOULDER - z).coerceAtLeast(0f)
        return if (distFromShoulder <= 5.35f) {
            val t = distFromShoulder / 5.35f
            val microUndulation = sin(x * 0.11f + z * 0.4f) * 0.22f * t
            roadY + 0.08f + microUndulation + t * 0.35f
        } else {
            val extra = distFromShoulder - 5.35f
            val hillRise = extra * 0.36f + sin(x * 0.075f) * 1.15f + cos(x * 0.032f) * 1.35f
            roadY + 0.43f + hillRise
        }
    }

    fun buildTrackChunk(
        mesh: MeshBuffer,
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
            TrackType.MOON -> Color(0xFF565E75)
        }
        val backHillColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF247A38)
            TrackType.FOREST -> Color(0xFF1B4522)
            TrackType.CANYON -> Color(0xFF9E3C2B)
            TrackType.ARCTIC -> Color(0xFF99C8E2)
            TrackType.VOLCANO -> Color(0xFF1D1316)
            TrackType.MOON -> Color(0xFF3E4559)
        }
        val roadCenterColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFFB6895B)
            TrackType.FOREST -> Color(0xFF7D5A44)
            TrackType.CANYON -> Color(0xFFD97742)
            TrackType.ARCTIC -> Color(0xFFD7EFFA)
            TrackType.VOLCANO -> Color(0xFF32272A)
            TrackType.MOON -> Color(0xFF6B738C)
        }
        val stripeColor = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFFFFE082)
            TrackType.FOREST -> Color(0xFFD7CCC8)
            TrackType.CANYON -> Color(0xFFFFCC80)
            TrackType.ARCTIC -> Color(0xFF7DD3FC)
            TrackType.VOLCANO -> Color(0xFFFF6D00)
            TrackType.MOON -> Color(0xFF94A3B8)
        }
        val soilColor = trackType.groundFill
        val strataColor = when (trackType) {
            TrackType.CANYON -> Color(0xFFC25934)
            TrackType.VOLCANO -> Color(0xFFFF5400)
            TrackType.ARCTIC -> Color(0xFF569EC4)
            else -> Color(
                red = (soilColor.red * 0.78f).coerceIn(0f, 1f),
                green = (soilColor.green * 0.78f).coerceIn(0f, 1f),
                blue = (soilColor.blue * 0.78f).coerceIn(0f, 1f)
            )
        }
        val strataEmissive = if (trackType == TrackType.VOLCANO) 0.85f else 0f
        val deepRock = Color(
            red = (soilColor.red * 0.45f).coerceIn(0f, 1f),
            green = (soilColor.green * 0.45f).coerceIn(0f, 1f),
            blue = (soilColor.blue * 0.45f).coerceIn(0f, 1f)
        )

        var x0 = fromX
        var y0 = terrain.solidTerrainHeightAt(x0)
        var s0 = terrain.sampleAt(x0)

        while (x0 < toX) {
            val x1 = x0 + step
            val y1 = terrain.solidTerrainHeightAt(x1)
            val s1 = terrain.sampleAt(x1)
            val midX = (x0 + x1) * 0.5f
            val inBridge = terrain.bridgeAt(midX) != null

            val rr = roadCenterColor.red; val rg = roadCenterColor.green; val rb = roadCenterColor.blue
            val activeRoadColorR = if (inBridge) soilColor.red * 0.65f else rr
            val activeRoadColorG = if (inBridge) soilColor.green * 0.65f else rg
            val activeRoadColorB = if (inBridge) soilColor.blue * 0.65f else rb
            val n0x = if (inBridge) 0f else s0.normalX
            val n0y = if (inBridge) 1f else s0.normalY
            val n1x = if (inBridge) 0f else s1.normalX
            val n1y = if (inBridge) 1f else s1.normalY

            mesh.addVertex(x0, y0, Z_ROAD, n0x, n0y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)
            mesh.addVertex(x1, y1, Z_ROAD, n1x, n1y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)
            mesh.addVertex(x1, y1, -Z_ROAD, n1x, n1y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)
            mesh.addVertex(x0, y0, Z_ROAD, n0x, n0y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)
            mesh.addVertex(x1, y1, -Z_ROAD, n1x, n1y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)
            mesh.addVertex(x0, y0, -Z_ROAD, n0x, n0y, 0f, activeRoadColorR, activeRoadColorG, activeRoadColorB, 0f)

            val sr = shoulderColor.red; val sg = shoulderColor.green; val sb = shoulderColor.blue
            val shoulderEmissive = if (trackType == TrackType.VOLCANO) 0.22f else 0f
            mesh.addVertex(x0, y0 - 0.03f, Z_SHOULDER, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 - 0.03f, Z_SHOULDER, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, Z_ROAD, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0 - 0.03f, Z_SHOULDER, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, Z_ROAD, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0, Z_ROAD, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)

            mesh.addVertex(x0, y0, -Z_ROAD, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, -Z_ROAD, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 + 0.06f, -Z_SHOULDER, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0, -Z_ROAD, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 + 0.06f, -Z_SHOULDER, n1x, n1y, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0 + 0.06f, -Z_SHOULDER, n0x, n0y, 0f, sr, sg, sb, shoulderEmissive)

            val dashPhase = ((x0 * 0.40f).toInt()) and 1
            if (!inBridge && dashPhase == 0) {
                mesh.addQuad(
                    x0, y0 + 0.025f, 0.16f,
                    x1, y1 + 0.025f, 0.16f,
                    x1, y1 + 0.025f, -0.16f,
                    x0, y0 + 0.025f, -0.16f,
                    stripeColor,
                    emissive = if (trackType == TrackType.VOLCANO) 0.55f else 0f
                )
            }

            mesh.addQuad(
                x0, y0 - 1.6f, Z_SHOULDER,
                x1, y1 - 1.6f, Z_SHOULDER,
                x1, y1 - 0.03f, Z_SHOULDER,
                x0, y0 - 0.03f, Z_SHOULDER,
                soilColor
            )
            mesh.addQuad(
                x0, y0 - 2.4f, Z_SHOULDER + 0.07f,
                x1, y1 - 2.4f, Z_SHOULDER + 0.07f,
                x1, y1 - 1.6f, Z_SHOULDER,
                x0, y0 - 1.6f, Z_SHOULDER,
                strataColor,
                emissive = strataEmissive
            )
            mesh.addQuad(
                x0, y0 - 26f, Z_SHOULDER + 0.28f,
                x1, y1 - 26f, Z_SHOULDER + 0.28f,
                x1, y1 - 2.4f, Z_SHOULDER + 0.07f,
                x0, y0 - 2.4f, Z_SHOULDER + 0.07f,
                deepRock
            )

            val ym0 = backTerrainHeightAt(terrain, x0, Z_MEADOW_MID)
            val ym1 = backTerrainHeightAt(terrain, x1, Z_MEADOW_MID)
            val yf0 = backTerrainHeightAt(terrain, x0, Z_MEADOW_FAR)
            val yf1 = backTerrainHeightAt(terrain, x1, Z_MEADOW_FAR)

            mesh.addQuad(
                x0, y0 + 0.06f, -Z_SHOULDER,
                x1, y1 + 0.06f, -Z_SHOULDER,
                x1, ym1, Z_MEADOW_MID,
                x0, ym0, Z_MEADOW_MID,
                meadowColor
            )
            mesh.addQuad(
                x0, ym0, Z_MEADOW_MID,
                x1, ym1, Z_MEADOW_MID,
                x1, yf1, Z_MEADOW_FAR,
                x0, yf0, Z_MEADOW_FAR,
                backHillColor
            )
            mesh.addQuad(
                x0, yf0, Z_MEADOW_FAR,
                x1, yf1, Z_MEADOW_FAR,
                x1, yf1 - 22f, Z_MEADOW_FAR - 0.5f,
                x0, yf0 - 22f, Z_MEADOW_FAR - 0.5f,
                deepRock
            )

            x0 = x1
            y0 = y1
            s0 = s1
        }

        // Suspension Bridge Towers & River/Ravine Water under Bridges
        for (bridge in terrain.bridgesInRange(fromX, toX)) {
            addBridgeTowers(mesh, shadowMesh, bridge.xStart, bridge.deckStartY, bridge.xEnd, bridge.deckEndY)
            // Stream / lava pool in chasm under the bridge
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

        // 3D Stunt Launch Ramps with glowing neon chevrons
        for (ramp in terrain.rampsInRange(fromX, toX)) {
            addStuntRamp(mesh, terrain, ramp.xStart, ramp.xEnd, ramp.liftHeight)
        }

        // Interactive Surface Zones (Ice, Mud, Boost Pads)
        for (zone in terrain.surfaceZonesInRange(fromX, toX)) {
            addSurfaceZoneOverlay(mesh, terrain, zone.xStart, zone.xEnd, zone.type)
        }

        // Glistening Lakes / Molten Lava Rivers alongside deep foreground valleys
        buildValleyLiquids(liquidMesh, terrain, trackType, fromX, toX)

        // Roadside houses, trees, shadows, foreground stones & animated anchors
        val startProp = (((fromX / 8f).toInt()) * 8).coerceAtLeast(8)
        var px = startProp
        while (px <= toX.toInt()) {
            val fx = px.toFloat()
            if (terrain.bridgeAt(fx) == null) {
                WorldProps3D.addGroundedProps(
                    mesh = mesh,
                    shadowMesh = shadowMesh,
                    animatedAnchors = animatedAnchors,
                    terrain = terrain,
                    trackType = trackType,
                    x = fx,
                    seed = px
                ) { bx, bz -> backTerrainHeightAt(terrain, bx, bz) }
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
            mesh.addCylinderY(bx, by, -2.35f, 0.08f, 0.07f, 3.45f, 8, Color(0xFFE2E8F0))
            mesh.addBox(bx + 0.6f, by + 3.05f, -2.35f, 1.2f, 0.58f, 0.10f, Color(0xFFFFC82C), 0.7f)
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
                mesh.addBox(px, py + 1.05f, zSide, 0.34f, 2.55f, 0.34f, postCol)
                mesh.addBox(px, py + 2.38f, zSide, 0.42f, 0.22f, 0.42f, capCol, 0.65f)
            }
            addDropShadow(shadowMesh, px, py + 0.03f, 0f, 0.75f, 3.2f)
        }
        // Main suspension cables spanning top of towers
        val midX = (x0 + x1) * 0.5f
        val midY = (y0 + y1) * 0.5f + 0.95f
        for (zSide in floatArrayOf(-1.55f, 1.55f)) {
            mesh.addBeam(x0, y0 + 2.25f, zSide, midX, midY, zSide, 0.06f, cableCol)
            mesh.addBeam(midX, midY, zSide, x1, y1 + 2.25f, zSide, 0.06f, cableCol)
        }
    }

    private fun addStuntRamp(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        xStart: Float,
        xEnd: Float,
        liftHeight: Float
    ) {
        val steps = 6
        val dx = (xEnd - xStart) / steps
        val deckCol = Color(0xFFEAB308)
        val sideCol = Color(0xFF334155)
        val stripeCol = Color(0xFFFF6B1A)
        for (i in 0 until steps) {
            val rx0 = xStart + i * dx
            val rx1 = rx0 + dx
            val b0 = terrain.baseHillHeightAt(rx0)
            val b1 = terrain.baseHillHeightAt(rx1)
            val t0 = i.toFloat() / steps
            val t1 = (i + 1).toFloat() / steps
            val h0 = b0 + (t0 * t0 * 0.35f + t0 * 0.65f) * liftHeight
            val h1 = b1 + (t1 * t1 * 0.35f + t1 * 0.65f) * liftHeight

            // Top ramp surface
            mesh.addQuad(
                rx0, h0 + 0.04f, 1.25f,
                rx1, h1 + 0.04f, 1.25f,
                rx1, h1 + 0.04f, -1.25f,
                rx0, h0 + 0.04f, -1.25f,
                if (i % 2 == 0) deckCol else stripeCol,
                emissive = 0.25f
            )
            // Front & back support walls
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
        // Vertical end lip
        val endBase = terrain.baseHillHeightAt(xEnd)
        val endTop = endBase + liftHeight + 0.04f
        mesh.addQuad(
            xEnd, endBase, 1.25f,
            xEnd, endBase, -1.25f,
            xEnd, endTop, -1.25f,
            xEnd, endTop, 1.25f,
            Color(0xFFFF3B5C),
            emissive = 0.45f
        )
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
            SurfaceZoneType.BOOST_PAD -> Color(0xFF00E5FF) to 0.92f
            SurfaceZoneType.NORMAL -> return
        }
        val step = 1.25f
        var x0 = xStart
        while (x0 < xEnd) {
            val x1 = (x0 + step).coerceAtMost(xEnd)
            val y0 = terrain.heightAt(x0) + 0.032f
            val y1 = terrain.heightAt(x1) + 0.032f
            mesh.addQuad(
                x0, y0, 1.22f,
                x1, y1, 1.22f,
                x1, y1, -1.22f,
                x0, y0, -1.22f,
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
            TrackType.COUNTRYSIDE -> Color(0xFF0EA5E9) to 0.12f
            TrackType.FOREST -> Color(0xFF0D9488) to 0.10f
            TrackType.ARCTIC -> Color(0xFF38BDF8) to 0.25f
            TrackType.VOLCANO -> Color(0xFFFF5400) to 0.92f
            else -> return
        }
        val step = 1.5f
        var lx = fromX
        while (lx < toX) {
            val lx1 = lx + step
            val y = terrain.heightAt((lx + lx1) * 0.5f)
            // Render sparkling water or molten lava river shelf below foreground cliff edge
            val surfaceY = y - 2.6f
            liquidMesh.addQuad(
                lx, surfaceY, Z_SHOULDER + 0.10f,
                lx1, surfaceY, Z_SHOULDER + 0.10f,
                lx1, surfaceY, Z_SHOULDER + 9.5f,
                lx, surfaceY, Z_SHOULDER + 9.5f,
                liquidColor,
                emissive = emissive
            )
            lx = lx1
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
        mesh.addTaperedBox(x, base, -2.35f, 0.46f, 0.46f, 0.28f, 0.28f, h, color = Color(0xFF1E293B))
        mesh.addTaperedBox(x, base, 2.35f, 0.46f, 0.46f, 0.28f, 0.28f, h, color = Color(0xFF1E293B))
        mesh.addBox(x, base + h + 0.28f, 0f, 0.42f, 0.62f, 5.1f, Color(0xFF0F172A))
        mesh.addBox(x, base + h + 0.28f, 0f, 0.46f, 0.26f, 4.9f, accent, 0.90f)
        mesh.addSphere(x, base + h + 0.85f, -2.35f, 0.24f, 0.24f, 0.24f, 5, 8, accent, 0.95f)
        mesh.addSphere(x, base + h + 0.85f, 2.35f, 0.24f, 0.24f, 0.24f, 5, 8, accent, 0.95f)
        if (isSummit) {
            mesh.addBox(x, base + h + 1.05f, 0f, 0.50f, 0.45f, 2.4f, Color(0xFFFF6B1A), 0.92f)
        }
        WorldProps3D.addDropShadow(shadowMesh, x - 0.45f, y + 0.03f, 0f, 0.8f, 4.8f)
    }

    fun buildParallaxMountains(
        mesh: MeshBuffer,
        trackType: TrackType,
        fromX: Float,
        toX: Float
    ) {
        mesh.clear()
        val step = 5.5f
        val layers = listOf(
            Triple(-19f, 6.2f, trackType.hillFront),
            Triple(-31f, 11.0f, trackType.hillBack),
            Triple(-44f, 16.0f, Color(
                red = (trackType.hillBack.red * 0.70f + trackType.skyBottom.red * 0.30f).coerceIn(0f, 1f),
                green = (trackType.hillBack.green * 0.70f + trackType.skyBottom.green * 0.30f).coerceIn(0f, 1f),
                blue = (trackType.hillBack.blue * 0.70f + trackType.skyBottom.blue * 0.30f).coerceIn(0f, 1f)
            ))
        )
        for ((zPos, amp, baseCol) in layers) {
            val sunlitCol = Color(
                red = (baseCol.red * 1.15f).coerceIn(0f, 1f),
                green = (baseCol.green * 1.15f).coerceIn(0f, 1f),
                blue = (baseCol.blue * 1.15f).coerceIn(0f, 1f)
            )
            val shadedCol = Color(
                red = (baseCol.red * 0.78f).coerceIn(0f, 1f),
                green = (baseCol.green * 0.78f).coerceIn(0f, 1f),
                blue = (baseCol.blue * 0.78f).coerceIn(0f, 1f)
            )
            var mx = fromX
            while (mx < toX) {
                val mx1 = mx + step
                val mxMid = (mx + mx1) * 0.5f
                fun ridgeH(x: Float): Float =
                    (1f - abs(sin(x * 0.045f + zPos))) * amp * 1.18f + cos(x * 0.017f) * amp * 0.45f + amp * 0.35f

                val h0 = ridgeH(mx)
                val hPeak = ridgeH(mxMid) + 0.95f
                val h1 = ridgeH(mx1)
                val floor = -58f

                mesh.addTriangle(mx, floor, zPos, mxMid, floor, zPos, mxMid, hPeak, zPos + 1.4f, sunlitCol, 0.08f)
                mesh.addTriangle(mx, floor, zPos, mxMid, hPeak, zPos + 1.4f, mx, h0, zPos, sunlitCol, 0.08f)
                mesh.addTriangle(mxMid, floor, zPos, mx1, floor, zPos, mx1, h1, zPos, shadedCol, 0.06f)
                mesh.addTriangle(mxMid, floor, zPos, mx1, h1, zPos, mxMid, hPeak, zPos + 1.4f, shadedCol, 0.06f)

                mx = mx1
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

        // Twinkling Stars during Night / Eclipse / Moon
        if (trackType == TrackType.MOON || nightFactor > 0.25f) {
            for (i in 0..34) {
                val sx = ((i * 23) % 98) - 49f
                val sy = ((i * 13) % 28) + 4f
                mesh.addBox(sx, sy, zSky + 2f, 0.32f, 0.32f, 0.2f, Color.White, 1.0f)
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
                    mesh.addSphere(26f, sunY, zSky + 4f, 4.4f, 4.4f, 1.2f, 6, 12, sunColor, 1.0f)
                } else {
                    // Glowing night moon
                    mesh.addSphere(22f, 19f, zSky + 4f, 3.3f, 3.3f, 1.0f, 6, 12, Color(0xFFE2E8F0), 1.0f)
                }
                val cloudCol = lerp(Color(0xFFF8FAFC), Color(0xFF334155), nightFactor)
                val cloudOffsets = listOf(-32f to 16f, -8f to 21f, 14f to 15f, 42f to 20f)
                for ((cx, cy) in cloudOffsets) {
                    mesh.addSphere(cx, cy, zSky + 6f, 4.5f, 1.6f, 1.0f, 4, 8, cloudCol, 0.78f)
                    mesh.addSphere(cx + 2.5f, cy + 0.6f, zSky + 6f, 2.8f, 1.4f, 1.0f, 4, 8, cloudCol, 0.78f)
                }
            }
            TrackType.ARCTIC -> {
                mesh.addBox(-4f, 19f, zSky + 3f, 56f, 3.5f, 0.4f, Color(0xFF2EE59D), 0.95f)
                mesh.addBox(14f, 23f, zSky + 3.4f, 42f, 2.4f, 0.4f, Color(0xFF00E5FF), 0.90f)
                mesh.addSphere(-24f, 20f, zSky + 4f, 3.2f, 3.2f, 1.0f, 6, 12, Color(0xFFE0F2FE), 0.95f)
            }
            TrackType.VOLCANO -> {
                val sunCol = lerp(Color(0xFFFF6B1A), Color(0xFF991B1B), nightFactor)
                mesh.addSphere(24f, 15f - nightFactor * 5f, zSky + 4f, 5.2f, 5.2f, 1.2f, 6, 12, sunCol, 1.0f)
                mesh.addSphere(-16f, 18f, zSky + 6f, 6.5f, 2.0f, 1.0f, 4, 8, Color(0xFF3E2723), 0.55f)
            }
            TrackType.MOON -> {
                mesh.addSphere(26f, 18f, zSky + 4f, 4.8f, 4.8f, 2.5f, 8, 14, Color(0xFF38BDF8), 0.92f)
                mesh.addSphere(25.2f, 18.8f, zSky + 6.4f, 2.2f, 1.6f, 0.5f, 4, 8, Color(0xFF1FE074), 0.88f)
            }
        }
    }

    fun buildWindmillBladesMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addCylinderZ(0f, 0f, 0f, 0.16f, 0.16f, 8, Color(0xFF334155), Color(0xFFFF6B1A))
        for (i in 0..3) {
            val a = i * 1.5708f
            val bx = cos(a) * 1.25f
            val by = sin(a) * 1.25f
            mesh.addBeam(0f, 0f, 0f, bx, by, 0f, 0.18f, Color(0xFFF8FAFC))
        }
    }

    fun buildRadarDishMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addTaperedBox(0f, 0f, 0f, 0.20f, 0.20f, 0.95f, 0.95f, 0.38f, color = Color(0xFFCBD5E1))
        mesh.addSphere(0f, 0.42f, 0f, 0.14f, 0.14f, 0.14f, 4, 6, Color(0xFF00E5FF), 0.95f)
    }

    fun buildCrateMesh(mesh: MeshBuffer, isNitroBarrel: Boolean) {
        mesh.clear()
        if (isNitroBarrel) {
            mesh.addCylinderY(0f, -0.40f, 0f, 0.36f, 0.36f, 0.86f, 10, Color(0xFF0F172A))
            mesh.addCylinderY(0f, -0.15f, 0f, 0.38f, 0.38f, 0.34f, 10, Color(0xFF00E5FF), emissive = 0.85f)
        } else {
            mesh.addBox(0f, 0f, 0f, 0.84f, 0.84f, 0.84f, Color(0xFFB45309))
            mesh.addBox(0f, 0f, 0f, 0.88f, 0.14f, 0.88f, Color(0xFF78350F))
            mesh.addBox(0f, 0.35f, 0f, 0.88f, 0.12f, 0.88f, Color(0xFF78350F))
            mesh.addBox(0f, -0.35f, 0f, 0.88f, 0.12f, 0.88f, Color(0xFF78350F))
        }
    }

    fun buildCoinMesh(mesh: MeshBuffer, color: Color) {
        mesh.clear()
        val rim = Color(
            red = (color.red * 0.82f).coerceIn(0f, 1f),
            green = (color.green * 0.82f).coerceIn(0f, 1f),
            blue = (color.blue * 0.82f).coerceIn(0f, 1f)
        )
        mesh.addCylinderZ(0f, 0f, 0f, 0.42f, 0.14f, 16, rim, color, 0.55f)
        mesh.addCylinderZ(0f, 0f, 0f, 0.26f, 0.17f, 12, color, Color.White, 0.72f)
        mesh.addBox(0f, 0f, 0f, 0.12f, 0.28f, 0.19f, color, 0.85f)
    }

    fun buildFuelCanMesh(mesh: MeshBuffer) {
        mesh.clear()
        mesh.addTaperedBox(0f, -0.38f, 0f, 0.68f, 0.44f, 0.60f, 0.40f, 0.78f, color = Color(0xFFFF3B5C), emissive = 0.35f)
        mesh.addBox(0f, 0.04f, 0f, 0.38f, 0.24f, 0.47f, Color.White, 0.4f)
        mesh.addBox(0f, 0.04f, 0f, 0.14f, 0.14f, 0.49f, Color(0xFF1FE074), 0.7f)
        mesh.addBox(0.20f, 0.46f, 0f, 0.18f, 0.18f, 0.16f, Color(0xFFFFC82C), 0.75f)
        mesh.addBox(-0.12f, 0.46f, 0f, 0.26f, 0.10f, 0.14f, Color(0xFF1E293B))
    }
}
