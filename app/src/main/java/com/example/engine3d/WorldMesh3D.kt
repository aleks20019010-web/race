package com.example.engine3d

import androidx.compose.ui.graphics.Color
import com.example.data.TrackType
import com.example.game.TerrainEngine
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object WorldMesh3D {

    private const val Z_ROAD = 1.42f
    private const val Z_SHOULDER = 2.25f
    private const val Z_MEADOW_MID = -7.6f
    private const val Z_MEADOW_FAR = -15.5f

    /**
     * Exact ground elevation at any back-landscape (x, z) coordinate behind the road (z <= -Z_SHOULDER),
     * ensuring houses, trees, fences, and rocks sit solidly embedded in the terrain with zero floating.
     */
    private fun backTerrainHeightAt(terrain: TerrainEngine, x: Float, z: Float): Float {
        val roadY = terrain.heightAt(x)
        if (z >= -Z_SHOULDER) return roadY
        val distFromShoulder = (-Z_SHOULDER - z).coerceAtLeast(0f)
        return if (distFromShoulder <= 5.35f) {
            // Nearly level, gently rolling roadside meadow/yard shelf
            val t = distFromShoulder / 5.35f
            val microUndulation = sin(x * 0.11f + z * 0.4f) * 0.22f * t
            roadY + 0.08f + microUndulation + t * 0.35f
        } else {
            // Rising hillside embankment behind the meadow shelf
            val extra = distFromShoulder - 5.35f
            val hillRise = extra * 0.36f + sin(x * 0.075f) * 1.15f + cos(x * 0.032f) * 1.35f
            roadY + 0.43f + hillRise
        }
    }

    fun buildTrackChunk(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        fromX: Float,
        toX: Float,
        bestDistance: Long
    ) {
        mesh.clear()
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
        var s0 = terrain.sampleAt(x0)

        while (x0 < toX) {
            val x1 = x0 + step
            val s1 = terrain.sampleAt(x1)
            val y0 = s0.height
            val y1 = s1.height

            // 1. Center drivable road surface
            val rr = roadCenterColor.red; val rg = roadCenterColor.green; val rb = roadCenterColor.blue
            mesh.addVertex(x0, y0, Z_ROAD, s0.normalX, s0.normalY, 0f, rr, rg, rb, 0f)
            mesh.addVertex(x1, y1, Z_ROAD, s1.normalX, s1.normalY, 0f, rr, rg, rb, 0f)
            mesh.addVertex(x1, y1, -Z_ROAD, s1.normalX, s1.normalY, 0f, rr, rg, rb, 0f)
            mesh.addVertex(x0, y0, Z_ROAD, s0.normalX, s0.normalY, 0f, rr, rg, rb, 0f)
            mesh.addVertex(x1, y1, -Z_ROAD, s1.normalX, s1.normalY, 0f, rr, rg, rb, 0f)
            mesh.addVertex(x0, y0, -Z_ROAD, s0.normalX, s0.normalY, 0f, rr, rg, rb, 0f)

            // 2. Road shoulders
            val sr = shoulderColor.red; val sg = shoulderColor.green; val sb = shoulderColor.blue
            val shoulderEmissive = if (trackType == TrackType.VOLCANO) 0.22f else 0f
            mesh.addVertex(x0, y0 - 0.03f, Z_SHOULDER, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 - 0.03f, Z_SHOULDER, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, Z_ROAD, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0 - 0.03f, Z_SHOULDER, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, Z_ROAD, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0, Z_ROAD, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)

            mesh.addVertex(x0, y0, -Z_ROAD, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1, -Z_ROAD, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 + 0.06f, -Z_SHOULDER, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0, -Z_ROAD, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x1, y1 + 0.06f, -Z_SHOULDER, s1.normalX, s1.normalY, 0f, sr, sg, sb, shoulderEmissive)
            mesh.addVertex(x0, y0 + 0.06f, -Z_SHOULDER, s0.normalX, s0.normalY, 0f, sr, sg, sb, shoulderEmissive)

            // 3. Dashed center racing lane markers
            val dashPhase = ((x0 * 0.40f).toInt()) and 1
            if (dashPhase == 0) {
                mesh.addQuad(
                    x0, y0 + 0.025f, 0.16f,
                    x1, y1 + 0.025f, 0.16f,
                    x1, y1 + 0.025f, -0.16f,
                    x0, y0 + 0.025f, -0.16f,
                    stripeColor,
                    emissive = if (trackType == TrackType.VOLCANO) 0.55f else 0f
                )
            }

            // 4. Stratified foreground cliff wall (solid deep earth below road)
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

            // 5. Continuous Ground Shelf & Rolling Back Hillsides (NO void behind the road!)
            val ym0 = backTerrainHeightAt(terrain, x0, Z_MEADOW_MID)
            val ym1 = backTerrainHeightAt(terrain, x1, Z_MEADOW_MID)
            val yf0 = backTerrainHeightAt(terrain, x0, Z_MEADOW_FAR)
            val yf1 = backTerrainHeightAt(terrain, x1, Z_MEADOW_FAR)

            // Meadow / yard shelf where trees, fences, and houses stand
            mesh.addQuad(
                x0, y0 + 0.06f, -Z_SHOULDER,
                x1, y1 + 0.06f, -Z_SHOULDER,
                x1, ym1, Z_MEADOW_MID,
                x0, ym0, Z_MEADOW_MID,
                meadowColor
            )
            // Rising hillside behind meadow shelf
            mesh.addQuad(
                x0, ym0, Z_MEADOW_MID,
                x1, ym1, Z_MEADOW_MID,
                x1, yf1, Z_MEADOW_FAR,
                x0, yf0, Z_MEADOW_FAR,
                backHillColor
            )
            // Solid skirt dropping behind the far hillside edge so deep valleys never reveal gaps
            mesh.addQuad(
                x0, yf0, Z_MEADOW_FAR,
                x1, yf1, Z_MEADOW_FAR,
                x1, yf1 - 22f, Z_MEADOW_FAR - 0.5f,
                x0, yf0 - 22f, Z_MEADOW_FAR - 0.5f,
                deepRock
            )

            x0 = x1
            s0 = s1
        }

        // Roadside trees, houses, rocks & props planted directly into backTerrainHeightAt(x, z)
        val startProp = (((fromX / 8f).toInt()) * 8).coerceAtLeast(8)
        var px = startProp
        while (px <= toX.toInt()) {
            val fx = px.toFloat()
            addGroundedBiomeProps(mesh, terrain, trackType, fx, px)
            px += 8
        }

        // 500m Checkpoints + Best Record + Summit Gate (also sunk slightly into terrain)
        val firstCheckpoint = (((fromX / 500f).toInt()) * 500).coerceAtLeast(500)
        var cp = firstCheckpoint
        while (cp <= toX.toInt()) {
            val cx = cp.toFloat()
            val cy = terrain.heightAt(cx)
            val isSummit = cp.toLong() == trackType.summitDistanceMeters
            val archColor = if (isSummit) Color(0xFFFFC82C) else Color(0xFF00E5FF)
            addArchGate(mesh, cx, cy, archColor, isSummit)
            cp += 500
        }

        if (bestDistance >= 20L && bestDistance.toFloat() in fromX..toX) {
            val bx = bestDistance.toFloat()
            val by = terrain.heightAt(bx) - 0.25f
            mesh.addCylinderY(bx, by, -2.35f, 0.08f, 0.07f, 3.45f, 8, Color(0xFFE2E8F0))
            mesh.addBox(bx + 0.6f, by + 3.05f, -2.35f, 1.2f, 0.58f, 0.10f, Color(0xFFFFC82C), 0.7f)
        }
    }

    private fun addArchGate(
        mesh: MeshBuffer,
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
    }

    private fun addGroundedBiomeProps(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        x: Float,
        seed: Int
    ) {
        val scale = 0.88f + ((seed * 37) % 5) * 0.12f
        val zNear = -3.05f
        val zMid = -4.95f
        val zFar = -6.55f

        when (trackType) {
            TrackType.COUNTRYSIDE -> {
                // Continuous roadside wooden post-and-rail fence anchored on both ends
                val postY = backTerrainHeightAt(terrain, x, -2.42f)
                val nextPostY = backTerrainHeightAt(terrain, x + 8f, -2.42f)
                mesh.addBox(x, postY + 0.30f, -2.42f, 0.14f, 1.05f, 0.14f, Color(0xFFF8FAFC))
                mesh.addBeam(x, postY + 0.65f, -2.42f, x + 8f, nextPostY + 0.65f, -2.42f, 0.08f, Color(0xFFE2E8F0))
                mesh.addBeam(x, postY + 0.36f, -2.42f, x + 8f, nextPostY + 0.36f, -2.42f, 0.08f, Color(0xFFE2E8F0))

                // Houses & Barns every 32m on deep stone foundations (never float!)
                if (seed % 64 == 0) {
                    buildCountryBarnWithSilo(mesh, terrain, x, zMid - 0.6f)
                } else if (seed % 32 == 0) {
                    buildCountryHouse(mesh, terrain, x, zMid - 0.4f, seed)
                } else if (seed % 16 == 0) {
                    // Lush multi-cluster deciduous tree firmly rooted in ground
                    val ty = backTerrainHeightAt(terrain, x, zMid) - 0.30f
                    buildOakTree(mesh, x, ty, zMid, scale)
                } else {
                    val ty = backTerrainHeightAt(terrain, x, zNear) - 0.30f
                    buildPineTree(mesh, x, ty, zNear, scale * 0.92f, Color(0xFF238636), Color(0xFF38B000))
                }

                // Secondary background tree cluster along far edge of shelf
                if (seed % 24 == 0) {
                    val fy = backTerrainHeightAt(terrain, x + 3f, zFar) - 0.35f
                    buildOakTree(mesh, x + 3f, fy, zFar, scale * 1.15f)
                }
            }

            TrackType.FOREST -> {
                if (seed % 40 == 0) {
                    buildForestCabin(mesh, terrain, x, zMid - 0.5f)
                } else {
                    val ty1 = backTerrainHeightAt(terrain, x, zNear) - 0.32f
                    buildPineTree(mesh, x, ty1, zNear, scale, Color(0xFF1B4D24), Color(0xFF2E7D32))
                }
                val ty2 = backTerrainHeightAt(terrain, x + 3.5f, zFar) - 0.38f
                buildPineTree(mesh, x + 3.5f, ty2, zFar, scale * 1.25f, Color(0xFF143B1C), Color(0xFF236630))

                if (seed % 16 == 0) {
                    val rx = x + 1.8f
                    val ry = backTerrainHeightAt(terrain, rx, -2.75f) - 0.15f
                    mesh.addSphere(rx, ry + 0.28f, -2.75f, 0.58f, 0.42f, 0.50f, 4, 7, Color(0xFF64748B))
                    mesh.addCylinderZ(rx + 1.2f, ry + 0.16f, -2.70f, 0.20f, 1.15f, 8, Color(0xFF5C4033), Color(0xFF8D6E63))
                }
            }

            TrackType.CANYON -> {
                if (seed % 48 == 0) {
                    buildCanyonOutpostHouse(mesh, terrain, x, zMid - 0.4f)
                } else if (seed % 32 == 0) {
                    // Sculpted sandstone arch anchored deep into ground
                    val yL = backTerrainHeightAt(terrain, x - 1.5f, zMid - 0.6f) - 0.55f
                    val yR = backTerrainHeightAt(terrain, x + 1.5f, zMid - 0.6f) - 0.55f
                    val yMin = min(yL, yR)
                    mesh.addTaperedBox(x - 1.5f, yMin, zMid - 0.6f, 1.3f, 1.2f, 0.9f, 0.9f, 4.1f, color = Color(0xFF9E3A2B))
                    mesh.addTaperedBox(x + 1.5f, yMin, zMid - 0.6f, 1.3f, 1.2f, 0.9f, 0.9f, 4.1f, color = Color(0xFF9E3A2B))
                    mesh.addTaperedBox(x, yMin + 3.85f, zMid - 0.6f, 4.4f, 1.3f, 3.6f, 1.0f, 1.05f, color = Color(0xFFE06D3B))
                } else if (seed % 16 == 0) {
                    val cy = backTerrainHeightAt(terrain, x, zNear) - 0.30f
                    buildSaguaroCactus(mesh, x, cy, zNear, scale)
                } else {
                    val my = backTerrainHeightAt(terrain, x, zFar) - 0.45f
                    mesh.addTaperedBox(x, my, zFar, 2.2f * scale, 1.6f, 1.4f * scale, 1.1f, 2.9f * scale, color = Color(0xFFA23E48))
                    mesh.addTaperedBox(x, my + 2.9f * scale, zFar, 1.4f * scale, 1.1f, 0.95f * scale, 0.8f, 0.85f * scale, color = Color(0xFFE06D3B))
                }
            }

            TrackType.ARCTIC -> {
                if (seed % 40 == 0) {
                    buildArcticStation(mesh, terrain, x, zMid - 0.4f)
                } else if (seed % 16 == 0) {
                    // Snow-laden pine tree
                    val ty = backTerrainHeightAt(terrain, x, zMid) - 0.30f
                    buildPineTree(mesh, x, ty, zMid, scale * 1.05f, Color(0xFF1F4E5F), Color(0xFFE0F2FE))
                }
                val iy = backTerrainHeightAt(terrain, x, zNear) - 0.35f
                mesh.addConeY(x, iy, zNear, 0.72f * scale, 2.7f * scale, 5, Color(0xFF7DD3FC), 0.28f)
                mesh.addConeY(x + 0.6f, iy, zNear + 0.3f, 0.48f * scale, 1.8f * scale, 5, Color(0xFFE0F2FE), 0.22f)
            }

            TrackType.VOLCANO -> {
                if (seed % 48 == 0) {
                    buildVolcanoBunker(mesh, terrain, x, zMid - 0.4f)
                }
                val vy = backTerrainHeightAt(terrain, x, zNear) - 0.40f
                mesh.addConeY(x, vy, zNear, 1.05f * scale, 3.1f * scale, 6, Color(0xFF1F1619))
                mesh.addConeY(x + 0.75f, vy, zNear + 0.35f, 0.65f * scale, 2.0f * scale, 5, Color(0xFF2B1C21))
                mesh.addSphere(x, vy + 2.7f * scale, zNear, 0.28f, 0.34f, 0.28f, 4, 6, Color(0xFFFF5400), 0.92f)
                if (seed % 16 == 0) {
                    val ly = backTerrainHeightAt(terrain, x + 1.4f, -2.7f)
                    mesh.addBox(x + 1.4f, ly + 0.02f, -2.7f, 1.9f, 0.14f, 0.75f, Color(0xFFFF6D00), 0.95f)
                }
            }

            TrackType.MOON -> {
                if (seed % 48 == 0) {
                    buildLunarBase(mesh, terrain, x, zMid - 0.4f)
                }
                val ry = backTerrainHeightAt(terrain, x, zNear)
                mesh.addRingY(x, ry + 0.04f, zNear, 1.05f * scale, 0.24f, 12, Color(0xFF475569))
                mesh.addSphere(x + 1.3f, ry + 0.18f, -2.75f, 0.48f, 0.36f, 0.42f, 4, 7, Color(0xFF64748B))
                if (seed % 24 == 0) {
                    val ty = backTerrainHeightAt(terrain, x, zFar) - 0.35f
                    mesh.addCylinderY(x, ty, zFar, 0.18f, 0.12f, 3.0f, 6, Color(0xFF1E293B))
                    mesh.addBox(x, ty + 2.3f, zFar, 1.5f, 0.10f, 0.75f, Color(0xFF1D4ED8), 0.4f)
                    mesh.addSphere(x, ty + 3.05f, zFar, 0.24f, 0.24f, 0.24f, 5, 8, Color(0xFF00E5FF), 0.95f)
                }
            }
        }
    }

    /**
     * Computes safe deep foundation base Y across a building's footprint [x - halfW .. x + halfW]
     * so buildings NEVER hang above sloped terrain on either uphill or downhill side.
     */
    private fun foundationFloorY(terrain: TerrainEngine, x: Float, z: Float, halfW: Float): Float {
        val yL = backTerrainHeightAt(terrain, x - halfW, z)
        val yC = backTerrainHeightAt(terrain, x, z)
        val yR = backTerrainHeightAt(terrain, x + halfW, z)
        return min(yL, min(yC, yR)) - 1.15f
    }

    private fun buildCountryHouse(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float, seed: Int) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 1.8f)
        val wallHeight = (groundPeak - floorY) + 1.85f
        val wallColor = if (seed % 64 == 32) Color(0xFFFDE68A) else Color(0xFFF1F5F9)
        val roofColor = if (seed % 64 == 32) Color(0xFFB45309) else Color(0xFFC62828)

        // Stone foundation plinth embedded deep into hillside
        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.6f, (groundPeak - floorY) + 0.25f, 2.7f, Color(0xFF64748B))
        // Main house walls
        mesh.addBox(x, floorY + wallHeight - 0.95f, z, 3.3f, 1.95f, 2.4f, wallColor)
        // Pitched overhanging gable roof
        mesh.addTaperedBox(x, floorY + wallHeight, z, 3.7f, 2.75f, 0.35f, 2.75f, 1.25f, color = roofColor)
        // Brick chimney
        mesh.addBox(x + 0.85f, floorY + wallHeight + 0.85f, z - 0.35f, 0.42f, 1.1f, 0.42f, Color(0xFF991B1B))
        // Glowing warm windows & timber front door (facing +Z toward road)
        mesh.addBox(x - 0.75f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, Color(0xFFFFE082), 0.75f)
        mesh.addBox(x + 0.78f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, Color(0xFFFFE082), 0.75f)
        mesh.addBox(x, floorY + wallHeight - 1.22f, z + 1.22f, 0.52f, 1.05f, 0.10f, Color(0xFF78350F))
    }

    private fun buildCountryBarnWithSilo(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 2.3f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.8f, Color(0xFF475569))
        mesh.addBox(x, bodyBase + 1.25f, z, 3.4f, 2.5f, 2.4f, Color(0xFFB91C1C))
        mesh.addTaperedBox(x, bodyBase + 2.5f, z, 3.7f, 2.7f, 0.45f, 2.7f, 1.25f, color = Color(0xFF334155))
        // Cross-braced white barn doors
        mesh.addBox(x, bodyBase + 0.95f, z + 1.22f, 1.3f, 1.7f, 0.08f, Color(0xFFF8FAFC))
        mesh.addBox(x, bodyBase + 0.95f, z + 1.25f, 1.1f, 0.14f, 0.08f, Color(0xFFB91C1C))
        // Attached grain silo planted deep
        mesh.addCylinderY(x + 2.2f, floorY, z, 0.65f, 0.65f, (bodyBase - floorY) + 3.4f, 10, Color(0xFFE2E8F0))
        mesh.addSphere(x + 2.2f, bodyBase + 3.4f, z, 0.66f, 0.58f, 0.66f, 5, 10, Color(0xFF94A3B8))
    }

    private fun buildForestCabin(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 1.9f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.5f, (groundPeak - floorY) + 0.3f, 2.6f, Color(0xFF475569))
        mesh.addBox(x, bodyBase + 0.9f, z, 3.1f, 1.8f, 2.2f, Color(0xFF6D4C41))
        mesh.addTaperedBox(x, bodyBase + 1.8f, z, 3.6f, 2.6f, 0.25f, 2.6f, 1.55f, color = Color(0xFF1E3A2F))
        mesh.addBox(x - 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, Color(0xFFFFB74D), 0.85f)
        mesh.addBox(x + 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, Color(0xFFFFB74D), 0.85f)
        mesh.addBox(x, bodyBase + 0.65f, z + 1.12f, 0.52f, 1.1f, 0.10f, Color(0xFF3E2723))
    }

    private fun buildCanyonOutpostHouse(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 2.0f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.6f, Color(0xFF7C2D12))
        mesh.addBox(x, bodyBase + 1.0f, z, 3.4f, 2.0f, 2.3f, Color(0xFFE7B88A))
        mesh.addBox(x, bodyBase + 2.08f, z, 3.7f, 0.22f, 2.6f, Color(0xFF9A3412))
        // Shade porch awning & glowing outpost windows
        mesh.addBox(x, bodyBase + 1.45f, z + 1.45f, 3.2f, 0.10f, 0.75f, Color(0xFF78350F))
        mesh.addBox(x - 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, Color(0xFFFFCC80), 0.75f)
        mesh.addBox(x + 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, Color(0xFFFFCC80), 0.75f)
    }

    private fun buildArcticStation(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 2.0f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, Color(0xFF334155))
        mesh.addTaperedBox(x, bodyBase, z, 3.5f, 2.4f, 2.8f, 2.0f, 1.85f, color = Color(0xFFF8FAFC))
        mesh.addBox(x, bodyBase + 1.55f, z, 3.1f, 0.26f, 2.15f, Color(0xFFFF6B1A))
        mesh.addBox(x - 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, Color(0xFF00E5FF), 0.85f)
        mesh.addBox(x + 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, Color(0xFF00E5FF), 0.85f)
    }

    private fun buildVolcanoBunker(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 2.0f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, Color(0xFF1F1619))
        mesh.addTaperedBox(x, bodyBase, z, 3.6f, 2.5f, 2.8f, 2.0f, 1.75f, color = Color(0xFF334155))
        mesh.addBox(x, bodyBase + 0.95f, z + 1.16f, 1.8f, 0.24f, 0.12f, Color(0xFFFF5400), 0.92f)
    }

    private fun buildLunarBase(mesh: MeshBuffer, terrain: TerrainEngine, x: Float, z: Float) {
        val groundPeak = backTerrainHeightAt(terrain, x, z) + 0.15f
        val floorY = foundationFloorY(terrain, x, z, 2.1f)
        val bodyBase = groundPeak - 0.05f

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 4.1f, (groundPeak - floorY) + 0.3f, 2.9f, Color(0xFF334155))
        mesh.addSphere(x, bodyBase + 0.15f, z, 1.65f, 1.35f, 1.35f, 6, 12, Color(0xFFE2E8F0))
        mesh.addBox(x, bodyBase + 0.55f, z + 1.35f, 0.72f, 0.88f, 0.35f, Color(0xFF00E5FF), 0.85f)
    }

    private fun buildOakTree(mesh: MeshBuffer, x: Float, baseY: Float, z: Float, scale: Float) {
        mesh.addCylinderY(x, baseY, z, 0.24f, 0.15f, 1.95f * scale, 7, Color(0xFF6B4226))
        mesh.addSphere(x, baseY + 2.25f * scale, z, 1.20f * scale, 0.98f * scale, 1.15f * scale, 5, 8, Color(0xFF2E9F3A))
        mesh.addSphere(x - 0.45f, baseY + 2.55f * scale, z + 0.15f, 0.82f * scale, 0.75f * scale, 0.82f * scale, 5, 8, Color(0xFF38B000))
        mesh.addSphere(x + 0.50f, baseY + 2.65f * scale, z - 0.15f, 0.76f * scale, 0.72f * scale, 0.76f * scale, 5, 8, Color(0xFF4ADE80))
    }

    private fun buildPineTree(
        mesh: MeshBuffer,
        x: Float,
        baseY: Float,
        z: Float,
        scale: Float,
        lowerColor: Color,
        upperColor: Color
    ) {
        mesh.addCylinderY(x, baseY, z, 0.22f, 0.13f, 1.6f * scale, 7, Color(0xFF4A3122))
        mesh.addConeY(x, baseY + 1.15f * scale, z, 1.18f * scale, 1.95f * scale, 8, lowerColor)
        mesh.addConeY(x, baseY + 2.15f * scale, z, 0.90f * scale, 1.65f * scale, 8, lowerColor)
        mesh.addConeY(x, baseY + 3.05f * scale, z, 0.62f * scale, 1.30f * scale, 8, upperColor)
    }

    private fun buildSaguaroCactus(mesh: MeshBuffer, x: Float, baseY: Float, z: Float, scale: Float) {
        val c = Color(0xFF2E7D32)
        mesh.addCylinderY(x, baseY, z, 0.20f, 0.18f, 2.75f * scale, 8, c)
        mesh.addSphere(x, baseY + 2.75f * scale, z, 0.19f, 0.19f, 0.19f, 4, 8, c)
        mesh.addBox(x - 0.36f, baseY + 1.50f * scale, z, 0.45f, 0.20f, 0.20f, c)
        mesh.addCylinderY(x - 0.54f, baseY + 1.50f * scale, z, 0.13f, 0.12f, 0.78f * scale, 6, c)
        mesh.addBox(x + 0.36f, baseY + 1.25f * scale, z, 0.45f, 0.20f, 0.20f, c)
        mesh.addCylinderY(x + 0.54f, baseY + 1.25f * scale, z, 0.13f, 0.12f, 0.88f * scale, 6, c)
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

                // Left sunlit mountain facet + right shaded facet give real 3D peak depth
                mesh.addTriangle(mx, floor, zPos, mxMid, floor, zPos, mxMid, hPeak, zPos + 1.4f, sunlitCol, 0.08f)
                mesh.addTriangle(mx, floor, zPos, mxMid, hPeak, zPos + 1.4f, mx, h0, zPos, sunlitCol, 0.08f)

                mesh.addTriangle(mxMid, floor, zPos, mx1, floor, zPos, mx1, h1, zPos, shadedCol, 0.06f)
                mesh.addTriangle(mxMid, floor, zPos, mx1, h1, zPos, mxMid, hPeak, zPos + 1.4f, shadedCol, 0.06f)

                mx = mx1
            }
        }
    }

    fun buildSkyBackdrop(mesh: MeshBuffer, trackType: TrackType) {
        mesh.clear()
        val zSky = -56f
        val top = trackType.skyTop
        val bot = trackType.skyBottom

        mesh.addVertex(-130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)

        mesh.addVertex(-130f, -65f, zSky, 0f, 0f, 1f, bot.red, bot.green, bot.blue, 1.0f)
        mesh.addVertex(130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)
        mesh.addVertex(-130f, 65f, zSky, 0f, 0f, 1f, top.red, top.green, top.blue, 1.0f)

        when (trackType) {
            TrackType.COUNTRYSIDE, TrackType.FOREST, TrackType.CANYON -> {
                val sunColor = when (trackType) {
                    TrackType.CANYON -> Color(0xFFFFB74D)
                    TrackType.FOREST -> Color(0xFFE0F7FA)
                    else -> Color(0xFFFFF59D)
                }
                mesh.addSphere(26f, 18f, zSky + 4f, 4.4f, 4.4f, 1.2f, 6, 12, sunColor, 1.0f)
                val cloudOffsets = listOf(-32f to 16f, -8f to 21f, 14f to 15f, 42f to 20f)
                for ((cx, cy) in cloudOffsets) {
                    mesh.addSphere(cx, cy, zSky + 6f, 4.5f, 1.6f, 1.0f, 4, 8, Color(0xFFF8FAFC), 0.78f)
                    mesh.addSphere(cx + 2.5f, cy + 0.6f, zSky + 6f, 2.8f, 1.4f, 1.0f, 4, 8, Color(0xFFF8FAFC), 0.78f)
                }
            }
            TrackType.ARCTIC -> {
                mesh.addBox(-4f, 19f, zSky + 3f, 56f, 3.5f, 0.4f, Color(0xFF2EE59D), 0.95f)
                mesh.addBox(14f, 23f, zSky + 3.4f, 42f, 2.4f, 0.4f, Color(0xFF00E5FF), 0.90f)
                mesh.addSphere(-24f, 20f, zSky + 4f, 3.2f, 3.2f, 1.0f, 6, 12, Color(0xFFE0F2FE), 0.95f)
            }
            TrackType.VOLCANO -> {
                mesh.addSphere(24f, 15f, zSky + 4f, 5.2f, 5.2f, 1.2f, 6, 12, Color(0xFFFF6B1A), 1.0f)
                mesh.addSphere(-16f, 18f, zSky + 6f, 6.5f, 2.0f, 1.0f, 4, 8, Color(0xFF3E2723), 0.55f)
            }
            TrackType.MOON -> {
                mesh.addSphere(26f, 18f, zSky + 4f, 4.8f, 4.8f, 2.5f, 8, 14, Color(0xFF38BDF8), 0.92f)
                mesh.addSphere(25.2f, 18.8f, zSky + 6.4f, 2.2f, 1.6f, 0.5f, 4, 8, Color(0xFF1FE074), 0.88f)
                for (i in 0..32) {
                    val sx = ((i * 23) % 98) - 49f
                    val sy = ((i * 13) % 28) + 4f
                    mesh.addBox(sx, sy, zSky + 2f, 0.34f, 0.34f, 0.2f, Color.White, 1.0f)
                }
            }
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
