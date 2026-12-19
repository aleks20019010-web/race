package com.example.engine3d

import androidx.compose.ui.graphics.Color
import com.example.data.TrackType
import com.example.game.TerrainEngine
import kotlin.math.min

data class AnimatedPropAnchor(
    val x: Float,
    val y: Float,
    val z: Float,
    val type: Int // 0 = Windmill blades, 1 = Lunar radar dish
)

object WorldProps3D {

    fun addGroundedProps(
        mesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        animatedAnchors: MutableList<AnimatedPropAnchor>,
        terrain: TerrainEngine,
        trackType: TrackType,
        x: Float,
        seed: Int,
        backHeightAt: (Float, Float) -> Float,
        frontHeightAt: (Float, Float) -> Float
    ) {
        val scale = 0.88f + ((seed * 37) % 5) * 0.12f
        val zNear = -3.15f
        val zMid = -5.05f
        val zFar = -6.75f
        val zHouse = -7.45f

        addForegroundEdgeDetail(mesh, foliageMesh, shadowMesh, terrain, trackType, x, seed, frontHeightAt)
        addForegroundEdgeDetail(mesh, foliageMesh, shadowMesh, terrain, trackType, x + 4.0f, seed + 17, frontHeightAt)

        when (trackType) {
            TrackType.COUNTRYSIDE -> {
                val postY = backHeightAt(x, -2.42f)
                val nextPostY = backHeightAt(x + 8f, -2.42f)
                mesh.addCylinderY(x, postY - 0.18f, -2.42f, 0.08f, 0.07f, 1.02f, 7, Color(0xFFF8FAFC))
                mesh.addBeam(x, postY + 0.65f, -2.42f, x + 8f, nextPostY + 0.65f, -2.42f, 0.075f, Color(0xFFE2E8F0))
                mesh.addBeam(x, postY + 0.36f, -2.42f, x + 8f, nextPostY + 0.36f, -2.42f, 0.075f, Color(0xFFE2E8F0))

                if (seed % 64 == 0) {
                    buildCountryBarnWithSilo(mesh, shadowMesh, animatedAnchors, x, zHouse - 0.25f, backHeightAt)
                } else if (seed % 32 == 0) {
                    buildCountryHouse(mesh, foliageMesh, shadowMesh, x, zHouse, seed, backHeightAt)
                } else if (seed % 16 == 0) {
                    val ty = backHeightAt(x, zMid) - 0.30f
                    buildOakTree(mesh, foliageMesh, x, ty, zMid, scale, seed)
                    addDropShadow(shadowMesh, x - 0.55f, ty + 0.36f, zMid + 0.35f, 2.5f * scale, 2.0f * scale)
                } else {
                    val ty = backHeightAt(x, zNear) - 0.30f
                    buildPineTree(mesh, foliageMesh, x, ty, zNear, scale * 0.92f, Color(0xFF238636), Color(0xFF38B000))
                    addDropShadow(shadowMesh, x - 0.45f, ty + 0.36f, zNear + 0.25f, 2.0f * scale, 1.6f * scale)
                }

                if (seed % 24 == 0 && seed % 32 != 0) {
                    val fy = backHeightAt(x + 3f, zFar) - 0.35f
                    buildOakTree(mesh, foliageMesh, x + 3f, fy, zFar, scale * 1.15f, seed + 5)
                    addDropShadow(shadowMesh, x + 2.4f, fy + 0.40f, zFar + 0.35f, 2.7f * scale, 2.2f * scale)
                }
            }

            TrackType.FOREST -> {
                if (seed % 40 == 0) {
                    buildForestCabin(mesh, foliageMesh, shadowMesh, x, zHouse, backHeightAt)
                } else {
                    val ty1 = backHeightAt(x, zNear) - 0.32f
                    buildPineTree(mesh, foliageMesh, x, ty1, zNear, scale, Color(0xFF1B4D24), Color(0xFF2E7D32))
                    addDropShadow(shadowMesh, x - 0.5f, ty1 + 0.37f, zNear + 0.25f, 2.1f * scale, 1.8f * scale)
                }
                if (seed % 40 != 0) {
                    val ty2 = backHeightAt(x + 3.5f, zFar) - 0.38f
                    buildPineTree(mesh, foliageMesh, x + 3.5f, ty2, zFar, scale * 1.25f, Color(0xFF143B1C), Color(0xFF236630))
                    addDropShadow(shadowMesh, x + 3.0f, ty2 + 0.44f, zFar + 0.3f, 2.4f * scale, 2.0f * scale)
                }

                if (seed % 16 == 0) {
                    val rx = x + 1.8f
                    val ry = backHeightAt(rx, -2.75f) - 0.15f
                    mesh.addOrganicRock(rx, ry + 0.28f, -2.75f, 0.58f, 0.42f, 0.50f, seed, 4, 8, Color(0xFF64748B))
                    mesh.addCylinderZ(rx + 1.2f, ry + 0.16f, -2.70f, 0.20f, 1.15f, 10, Color(0xFF5C4033), Color(0xFF8D6E63))
                }
            }

            TrackType.CANYON -> {
                if (seed % 48 == 0) {
                    buildCanyonOutpostHouse(mesh, shadowMesh, x, zHouse, backHeightAt)
                } else if (seed % 32 == 0) {
                    val yL = backHeightAt(x - 1.5f, zMid - 0.6f) - 0.55f
                    val yR = backHeightAt(x + 1.5f, zMid - 0.6f) - 0.55f
                    val yMin = min(yL, yR)
                    mesh.addOrganicRock(x - 1.45f, yMin + 1.9f, zMid - 0.6f, 0.85f, 2.0f, 0.80f, seed + 1, 5, 8, Color(0xFF9E3A2B))
                    mesh.addOrganicRock(x + 1.45f, yMin + 1.9f, zMid - 0.6f, 0.85f, 2.0f, 0.80f, seed + 2, 5, 8, Color(0xFF9E3A2B))
                    mesh.addOrganicRock(x, yMin + 4.1f, zMid - 0.6f, 2.25f, 0.65f, 0.85f, seed + 3, 5, 9, Color(0xFFE06D3B))
                    addDropShadow(shadowMesh, x - 0.6f, yMin + 0.60f, zMid - 0.2f, 4.6f, 2.0f)
                } else if (seed % 16 == 0) {
                    val cy = backHeightAt(x, zNear) - 0.30f
                    buildSaguaroCactus(mesh, x, cy, zNear, scale)
                    addDropShadow(shadowMesh, x - 0.35f, cy + 0.36f, zNear + 0.2f, 1.4f, 1.0f)
                } else {
                    val my = backHeightAt(x, zFar) - 0.45f
                    mesh.addOrganicRock(x, my + 1.3f * scale, zFar, 1.35f * scale, 1.6f * scale, 1.0f, seed, 5, 8, Color(0xFFA23E48))
                    mesh.addOrganicRock(x, my + 2.8f * scale, zFar, 0.88f * scale, 0.60f * scale, 0.72f, seed + 7, 4, 7, Color(0xFFE06D3B))
                }
            }

            TrackType.ARCTIC -> {
                if (seed % 40 == 0) {
                    buildArcticStation(mesh, shadowMesh, x, zHouse, backHeightAt)
                } else if (seed % 16 == 0) {
                    val ty = backHeightAt(x, zMid) - 0.30f
                    buildPineTree(mesh, foliageMesh, x, ty, zMid, scale * 1.05f, Color(0xFF1F4E5F), Color(0xFFE0F2FE))
                    addDropShadow(shadowMesh, x - 0.45f, ty + 0.36f, zMid + 0.25f, 2.0f * scale, 1.6f * scale)
                }
                val iy = backHeightAt(x, zNear) - 0.35f
                mesh.addConeY(x, iy, zNear, 0.72f * scale, 2.7f * scale, 8, Color(0xFF7DD3FC), 0.28f)
                mesh.addConeY(x + 0.6f, iy, zNear + 0.3f, 0.48f * scale, 1.8f * scale, 8, Color(0xFFE0F2FE), 0.22f)
                addDropShadow(shadowMesh, x - 0.3f, iy + 0.40f, zNear + 0.2f, 1.7f * scale, 1.3f * scale)
            }

            TrackType.VOLCANO -> {
                if (seed % 48 == 0) {
                    buildVolcanoBunker(mesh, shadowMesh, x, zHouse, backHeightAt)
                }
                val vy = backHeightAt(x, zNear) - 0.40f
                mesh.addConeY(x, vy, zNear, 1.05f * scale, 3.1f * scale, 9, Color(0xFF1F1619))
                mesh.addConeY(x + 0.75f, vy, zNear + 0.35f, 0.65f * scale, 2.0f * scale, 8, Color(0xFF2B1C21))
                mesh.addSphere(x, vy + 2.7f * scale, zNear, 0.28f, 0.34f, 0.28f, 4, 7, Color(0xFFFF5400), 0.92f)
                if (seed % 16 == 0) {
                    val ly = backHeightAt(x + 1.4f, -2.7f)
                    mesh.addOrganicRock(x + 1.4f, ly + 0.04f, -2.7f, 0.95f, 0.14f, 0.45f, seed, 3, 7, Color(0xFFFF6D00), 0.95f)
                }
            }

            TrackType.MOON -> {
                if (seed % 48 == 0) {
                    buildLunarBase(mesh, shadowMesh, x, zHouse, backHeightAt)
                }
                val ry = backHeightAt(x, zNear)
                mesh.addRingY(x, ry + 0.04f, zNear, 1.05f * scale, 0.24f, 14, Color(0xFF475569))
                mesh.addOrganicRock(x + 1.3f, ry + 0.18f, -2.75f, 0.48f, 0.36f, 0.42f, seed, 4, 7, Color(0xFF64748B))
                if (seed % 24 == 0 && seed % 48 != 0) {
                    val ty = backHeightAt(x, zFar) - 0.35f
                    mesh.addCylinderY(x, ty, zFar, 0.18f, 0.12f, 3.0f, 9, Color(0xFF1E293B))
                    mesh.addRoundedBox(x, ty + 2.1f, zFar, 1.5f, 0.10f, 0.75f, 0.03f, Color(0xFF1D4ED8), 0.4f)
                    animatedAnchors.add(AnimatedPropAnchor(x, ty + 3.05f, zFar, type = 1))
                    addDropShadow(shadowMesh, x - 0.35f, ty + 0.41f, zFar + 0.2f, 1.5f, 1.2f)
                }
            }

            TrackType.NEON_CITY -> {
                // Futuristic neon guardrails & light pylons along road edge
                val postY = backHeightAt(x, -2.42f)
                val nextPostY = backHeightAt(x + 8f, -2.42f)
                mesh.addCylinderY(x, postY - 0.16f, -2.42f, 0.08f, 0.07f, 1.10f, 8, Color(0xFF1E1B4B))
                mesh.addBeam(x, postY + 0.68f, -2.42f, x + 8f, nextPostY + 0.68f, -2.42f, 0.055f, Color(0xFF00FFFF), emissive = 0.90f)

                val ty = backHeightAt(x, zFar) - 0.45f
                val towerH = (4.2f + (seed % 4) * 1.45f) * scale
                val towerBody = Color(0xFF140B33)
                val towerGlow = if (seed % 16 == 0) Color(0xFFFF00FF) else Color(0xFF00FFFF)
                mesh.addRoundedBox(x, ty + towerH * 0.5f, zFar, 2.05f, towerH, 1.85f, 0.08f, towerBody)
                mesh.addRoundedBox(x, ty + towerH * 0.72f, zFar + 0.92f, 1.72f, 0.24f, 0.08f, 0.02f, towerGlow, 0.95f)
                mesh.addRoundedBox(x, ty + towerH * 0.42f, zFar + 0.92f, 1.72f, 0.20f, 0.08f, 0.02f, Color(0xFF7C3AED), 0.88f)
                mesh.addCylinderY(x, ty + towerH, zFar, 0.08f, 0.03f, 1.4f, 8, Color(0xFF94A3B8))
                mesh.addSphere(x, ty + towerH + 1.45f, zFar, 0.16f, 0.16f, 0.16f, 4, 8, towerGlow, 1.0f)
                if (seed % 24 == 0) {
                    val ny = backHeightAt(x + 2.5f, zNear) - 0.20f
                    mesh.addRoundedBox(x + 2.5f, ny + 1.35f, zNear, 0.26f, 2.7f, 0.26f, 0.04f, Color(0xFF1E1B4B))
                    mesh.addRoundedBox(x + 2.5f, ny + 2.3f, zNear + 0.14f, 1.35f, 0.65f, 0.08f, 0.03f, Color(0xFFFF007F), 0.92f)
                }
                addDropShadow(shadowMesh, x - 0.4f, ty + 0.45f, zFar + 0.4f, 2.6f, 2.2f)
            }
        }
    }

    private fun addForegroundEdgeDetail(
        mesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        x: Float,
        seed: Int,
        frontHeightAt: (Float, Float) -> Float
    ) {
        if (terrain.bridgeAt(x) != null) return
        val fx = x + 1.4f + ((seed * 13) % 5) * 0.35f
        val roadEdgeZ = 2.15f
        val slopeZ = 3.15f + ((seed * 7) % 4) * 0.28f
        val shoreZ = 4.65f + ((seed * 11) % 5) * 0.32f
        val roadEdgeY = frontHeightAt(fx, roadEdgeZ)
        val slopeY = frontHeightAt(fx + 0.8f, slopeZ)
        val shoreY = frontHeightAt(fx - 0.5f, shoreZ)
        val rockScale = 0.80f + ((seed * 19) % 5) * 0.14f

        when (trackType) {
            TrackType.COUNTRYSIDE -> {
                // Roadside wooden marker post with reflector (kept low so it never obscures the car)
                if (seed % 16 == 0) {
                    mesh.addCylinderY(x, roadEdgeY - 0.08f, 2.08f, 0.065f, 0.055f, 0.42f, 7, Color(0xFFF8FAFC))
                    mesh.addRoundedBox(x, roadEdgeY + 0.26f, 2.08f, 0.09f, 0.09f, 0.09f, 0.02f, Color(0xFFFF6B1A), 0.7f)
                }
                // Lush swaying grass & wildflower tufts along foreground verge and embankment
                foliageMesh.addOrganicRock(fx, roadEdgeY + 0.05f, roadEdgeZ, 0.34f, 0.16f, 0.24f, seed, 3, 6, Color(0xFF38B000))
                foliageMesh.addOrganicRock(fx + 0.28f, slopeY + 0.06f, slopeZ, 0.48f * rockScale, 0.24f * rockScale, 0.36f * rockScale, seed + 5, 4, 7, Color(0xFF2F9E44))
                if (seed % 8 == 0) {
                    foliageMesh.addSphere(fx + 0.14f, roadEdgeY + 0.15f, roadEdgeZ + 0.06f, 0.09f, 0.09f, 0.09f, 3, 5, Color(0xFFFFC82C))
                    foliageMesh.addSphere(fx - 0.12f, slopeY + 0.16f, slopeZ, 0.10f, 0.10f, 0.10f, 3, 5, Color(0xFFF8FAFC))
                }
                // Shoreline cobblestone boulder on lower slope
                mesh.addOrganicRock(fx - 0.4f, shoreY + 0.12f, shoreZ, 0.56f * rockScale, 0.32f * rockScale, 0.45f * rockScale, seed + 9, 4, 7, Color(0xFF64748B))
                addDropShadow(shadowMesh, fx - 0.5f, shoreY + 0.06f, shoreZ + 0.18f, 1.05f * rockScale, 0.85f * rockScale)
            }
            TrackType.FOREST -> {
                // Mossy boulders, fallen pine logs, and swaying forest ferns across foreground slope
                foliageMesh.addOrganicRock(fx, roadEdgeY + 0.05f, roadEdgeZ, 0.32f, 0.16f, 0.22f, seed, 3, 6, Color(0xFF2E7D32))
                mesh.addOrganicRock(fx + 0.5f, slopeY + 0.10f, slopeZ, 0.52f * rockScale, 0.32f * rockScale, 0.42f * rockScale, seed + 3, 4, 7, Color(0xFF475569))
                foliageMesh.addOrganicRock(fx + 0.52f, slopeY + 0.24f, slopeZ, 0.34f * rockScale, 0.14f * rockScale, 0.30f * rockScale, seed + 4, 3, 6, Color(0xFF238636))
                if (seed % 16 == 0) {
                    mesh.addCylinderZ(fx - 0.6f, shoreY + 0.14f, shoreZ, 0.16f, 1.05f, 8, Color(0xFF5C4033), Color(0xFF795548))
                } else {
                    foliageMesh.addOrganicRock(fx - 0.4f, shoreY + 0.08f, shoreZ, 0.46f * rockScale, 0.24f * rockScale, 0.38f * rockScale, seed + 11, 4, 6, Color(0xFF1B4D24))
                }
                addDropShadow(shadowMesh, fx + 0.4f, slopeY + 0.05f, slopeZ + 0.15f, 1.0f * rockScale, 0.8f * rockScale)
            }
            TrackType.CANYON -> {
                // Layered desert sandstone outcrops, gravel clusters, and foreground desert scrub
                mesh.addOrganicRock(fx, roadEdgeY + 0.04f, roadEdgeZ, 0.30f, 0.15f, 0.22f, seed, 3, 6, Color(0xFF9E3A2B))
                mesh.addOrganicRock(fx + 0.6f, slopeY + 0.16f, slopeZ, 0.68f * rockScale, 0.36f * rockScale, 0.48f * rockScale, seed + 2, 4, 7, Color(0xFFC25934))
                mesh.addOrganicRock(fx - 0.5f, shoreY + 0.20f, shoreZ + 0.4f, 0.82f * rockScale, 0.42f * rockScale, 0.56f * rockScale, seed + 8, 4, 8, Color(0xFFA23E48))
                if (seed % 16 == 0) {
                    // Low canyon scrub / barrel cactus below road plane
                    mesh.addSphere(fx + 0.2f, slopeY + 0.22f, slopeZ + 0.3f, 0.20f, 0.26f, 0.20f, 4, 7, Color(0xFF2E7D32))
                }
                addDropShadow(shadowMesh, fx + 0.5f, slopeY + 0.06f, slopeZ + 0.18f, 1.25f * rockScale, 0.90f * rockScale)
            }
            TrackType.ARCTIC -> {
                // Frosty snowdrifts, glacial rocks, and jagged translucent ice crystals
                mesh.addConeY(fx, roadEdgeY - 0.04f, roadEdgeZ, 0.18f, 0.30f, 7, Color(0xFFBAE6FD), 0.24f)
                mesh.addOrganicRock(fx + 0.6f, slopeY + 0.10f, slopeZ, 0.58f * rockScale, 0.26f * rockScale, 0.44f * rockScale, seed + 5, 4, 7, Color(0xFFE0F2FE))
                mesh.addConeY(fx - 0.4f, shoreY - 0.05f, shoreZ, 0.34f * rockScale, 0.72f * rockScale, 7, Color(0xFF7DD3FC), 0.30f)
                mesh.addConeY(fx - 0.15f, shoreY - 0.05f, shoreZ + 0.22f, 0.24f * rockScale, 0.52f * rockScale, 6, Color(0xFFE0F2FE), 0.24f)
                addDropShadow(shadowMesh, fx - 0.4f, shoreY + 0.04f, shoreZ + 0.18f, 0.95f * rockScale, 0.75f * rockScale)
            }
            TrackType.VOLCANO -> {
                // Basalt boulders and glowing foreground magma fissures along the slope
                mesh.addOrganicRock(fx, roadEdgeY + 0.04f, roadEdgeZ, 0.28f, 0.14f, 0.20f, seed, 3, 6, Color(0xFF271B1E))
                mesh.addOrganicRock(fx + 0.5f, slopeY + 0.12f, slopeZ, 0.56f * rockScale, 0.30f * rockScale, 0.42f * rockScale, seed + 4, 4, 7, Color(0xFF1F1619))
                mesh.addOrganicRock(fx - 0.3f, shoreY + 0.06f, shoreZ, 0.44f * rockScale, 0.14f * rockScale, 0.32f * rockScale, seed + 6, 3, 6, Color(0xFFFF5400), 0.85f)
            }
            TrackType.MOON -> {
                // Lunar regolith boulders and foreground impact craters
                mesh.addOrganicRock(fx, roadEdgeY + 0.05f, roadEdgeZ, 0.32f, 0.16f, 0.22f, seed, 3, 6, Color(0xFF64748B))
                mesh.addOrganicRock(fx + 0.6f, slopeY + 0.14f, slopeZ, 0.54f * rockScale, 0.30f * rockScale, 0.44f * rockScale, seed + 3, 4, 7, Color(0xFF475569))
                mesh.addRingY(fx - 0.5f, shoreY + 0.06f, shoreZ + 0.3f, 0.75f * rockScale, 0.16f, 12, Color(0xFF64748B))
                addDropShadow(shadowMesh, fx + 0.5f, slopeY + 0.05f, slopeZ + 0.16f, 1.0f * rockScale, 0.80f * rockScale)
            }
            TrackType.NEON_CITY -> {
                // Glowing neon roadside bollards & cyber energy crystals along foreground slope
                if (seed % 16 == 0) {
                    mesh.addCylinderY(x, roadEdgeY - 0.08f, 2.08f, 0.07f, 0.06f, 0.44f, 8, Color(0xFF1E1B4B))
                    mesh.addSphere(x, roadEdgeY + 0.38f, 2.08f, 0.09f, 0.09f, 0.09f, 4, 7, Color(0xFF00FFFF), 0.95f)
                }
                mesh.addConeY(fx + 0.4f, slopeY - 0.04f, slopeZ, 0.22f * rockScale, 0.52f * rockScale, 6, Color(0xFFFF00FF), 0.88f)
                mesh.addRoundedBox(fx - 0.4f, shoreY + 0.14f, shoreZ, 0.64f * rockScale, 0.32f * rockScale, 0.46f * rockScale, 0.04f, Color(0xFF1E1B4B))
                mesh.addRoundedBox(fx - 0.4f, shoreY + 0.30f, shoreZ, 0.56f * rockScale, 0.08f, 0.38f * rockScale, 0.02f, Color(0xFF00FFFF), 0.90f)
            }
        }
    }

    fun addDropShadow(
        shadowMesh: MeshBuffer,
        cx: Float,
        groundY: Float,
        cz: Float,
        width: Float,
        depth: Float
    ) {
        shadowMesh.addSoftShadowDisc(
            cx = cx,
            groundY = groundY,
            cz = cz,
            rx = width * 0.54f,
            rz = depth * 0.54f,
            segments = 14,
            color = Color(0xFF04070D)
        )
    }

    private fun terraceMetrics(
        x: Float,
        z: Float,
        halfW: Float,
        halfD: Float,
        backHeightAt: (Float, Float) -> Float
    ): Pair<Float, Float> {
        val frontEdgeY = min(
            backHeightAt(x - halfW, z + halfD),
            backHeightAt(x + halfW, z + halfD)
        )
        val centerY = backHeightAt(x, z)
        val deckY = maxOf(centerY + 0.12f, frontEdgeY + 0.30f)
        val floorY = min(frontEdgeY, centerY) - 1.65f
        return deckY to floorY
    }

    private fun buildCountryHouse(
        mesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        seed: Int,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.2f, 1.8f, backHeightAt)
        val wallColor = if (seed % 64 == 32) Color(0xFFFEF3C7) else Color(0xFFF8FAFC)
        val trimColor = Color(0xFFE2E8F0)
        val roofColor = if (seed % 64 == 32) Color(0xFFB45309) else Color(0xFFB91C1C)
        val shutterColor = if (seed % 64 == 32) Color(0xFF1E3A2F) else Color(0xFF1E293B)
        val woodColor = Color(0xFF78350F)
        val stonePlinth = Color(0xFF64748B)

        // Stone retaining terrace plinth anchored deep into hillside
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.15f, 4.35f, (deckY - floorY) + 0.08f, 3.55f, 0.08f, stonePlinth)
        mesh.addRoundedBox(x, deckY + 0.05f, z + 0.15f, 4.50f, 0.14f, 3.70f, 0.04f, Color(0xFF94A3B8))

        // Main two-story cottage body + decorative corner timber trims
        val bodyY = deckY + 1.12f
        mesh.addRoundedBox(x, bodyY, z - 0.10f, 3.45f, 2.05f, 2.45f, 0.07f, wallColor)
        for (cx in floatArrayOf(-1.66f, 1.66f)) {
            mesh.addRoundedBox(x + cx, bodyY, z + 1.10f, 0.14f, 2.05f, 0.14f, 0.03f, trimColor)
        }

        // Front timber porch deck, steps, columns & canopy overhang
        mesh.addRoundedBox(x, deckY + 0.16f, z + 1.48f, 3.10f, 0.16f, 0.85f, 0.03f, woodColor)
        mesh.addRoundedBox(x, deckY + 0.06f, z + 1.98f, 1.15f, 0.12f, 0.34f, 0.02f, Color(0xFF94A3B8))
        for (px in floatArrayOf(-1.35f, -0.52f, 0.52f, 1.35f)) {
            mesh.addCylinderY(x + px, deckY + 0.22f, z + 1.78f, 0.065f, 0.055f, 1.25f, 8, trimColor)
        }
        mesh.addTaperedBox(x, deckY + 1.45f, z + 1.48f, 3.32f, 0.96f, 0.10f, 3.10f, 0.42f, color = roofColor)

        // Steep pitched main roof with overhanging fascia trim & attic dormer
        mesh.addTaperedBox(x, deckY + 2.18f, z - 0.10f, 3.95f, 2.95f, 0.22f, 3.60f, 0.35f, color = trimColor)
        mesh.addTaperedBox(x, deckY + 2.34f, z - 0.10f, 3.85f, 2.85f, 0.28f, 2.75f, 1.35f, color = roofColor)
        // Dormer window in roof
        mesh.addRoundedBox(x, deckY + 2.66f, z + 0.65f, 0.92f, 0.66f, 0.78f, 0.04f, wallColor)
        mesh.addTaperedBox(x, deckY + 3.00f, z + 0.65f, 1.08f, 0.90f, 0.18f, 0.85f, 0.42f, color = roofColor)
        mesh.addRoundedBox(x, deckY + 2.66f, z + 1.05f, 0.46f, 0.42f, 0.06f, 0.02f, Color(0xFFFFE082), 0.75f)

        // Brick chimney + cap
        mesh.addRoundedBox(x + 1.05f, deckY + 2.95f, z - 0.55f, 0.48f, 1.45f, 0.48f, 0.04f, Color(0xFF991B1B))
        mesh.addRoundedBox(x + 1.05f, deckY + 3.70f, z - 0.55f, 0.58f, 0.12f, 0.58f, 0.03f, Color(0xFFCBD5E1))

        // Recessed framed windows with shutters + central front door + porch lantern
        for (wx in floatArrayOf(-0.98f, 0.98f)) {
            mesh.addRoundedBox(x + wx, deckY + 1.18f, z + 1.13f, 0.68f, 0.70f, 0.08f, 0.02f, trimColor)
            mesh.addRoundedBox(x + wx, deckY + 1.18f, z + 1.16f, 0.52f, 0.54f, 0.06f, 0.02f, Color(0xFFFFE082), 0.78f)
            mesh.addRoundedBox(x + wx - 0.42f, deckY + 1.18f, z + 1.14f, 0.18f, 0.68f, 0.06f, 0.02f, shutterColor)
            mesh.addRoundedBox(x + wx + 0.42f, deckY + 1.18f, z + 1.14f, 0.18f, 0.68f, 0.06f, 0.02f, shutterColor)
        }
        mesh.addRoundedBox(x, deckY + 0.78f, z + 1.14f, 0.58f, 1.16f, 0.09f, 0.03f, woodColor)
        mesh.addSphere(x + 0.38f, deckY + 1.05f, z + 1.24f, 0.08f, 0.10f, 0.08f, 4, 6, Color(0xFFFFC82C), 0.95f)

        // Yard shrubs along terrace edge
        foliageMesh.addOrganicRock(x - 1.75f, deckY + 0.25f, z + 1.65f, 0.38f, 0.26f, 0.34f, seed + 3, 3, 6, Color(0xFF2E9F3A))
        foliageMesh.addOrganicRock(x + 1.75f, deckY + 0.25f, z + 1.65f, 0.38f, 0.26f, 0.34f, seed + 7, 3, 6, Color(0xFF38B000))

        addDropShadow(shadowMesh, x - 0.5f, deckY + 0.08f, z + 0.35f, 4.8f, 3.8f)
    }

    private fun buildCountryBarnWithSilo(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        animatedAnchors: MutableList<AnimatedPropAnchor>,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.9f, 1.85f, backHeightAt)
        val barnRed = Color(0xFFB91C1C)
        val trimWhite = Color(0xFFF8FAFC)
        val roofSlate = Color(0xFF334155)

        // Stone retaining terrace
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 5.8f, (deckY - floorY) + 0.10f, 3.7f, 0.09f, Color(0xFF475569))
        mesh.addRoundedBox(x, deckY + 0.06f, z + 0.1f, 6.0f, 0.14f, 3.85f, 0.04f, Color(0xFF64748B))

        // Main timber barn + white corner boards
        mesh.addRoundedBox(x - 0.3f, deckY + 1.32f, z, 3.65f, 2.55f, 2.55f, 0.08f, barnRed)
        for (cx in floatArrayOf(-2.06f, 1.46f)) {
            mesh.addRoundedBox(x + cx, deckY + 1.32f, z + 1.24f, 0.15f, 2.55f, 0.15f, 0.03f, trimWhite)
        }

        // Two-stage gambrel barn roof + rooftop cupola vent
        mesh.addTaperedBox(x - 0.3f, deckY + 2.62f, z, 4.05f, 2.85f, 0.52f, 3.25f, 0.85f, color = roofSlate)
        mesh.addTaperedBox(x - 0.3f, deckY + 3.45f, z, 3.25f, 2.15f, 0.45f, 2.25f, 0.72f, color = roofSlate)
        mesh.addRoundedBox(x - 0.3f, deckY + 4.18f, z, 0.72f, 0.58f, 0.72f, 0.04f, trimWhite)
        mesh.addTaperedBox(x - 0.3f, deckY + 4.52f, z, 0.88f, 0.88f, 0.16f, 0.12f, 0.45f, color = barnRed)

        // Cross-braced double barn doors + upper hayloft door
        mesh.addRoundedBox(x - 0.3f, deckY + 0.92f, z + 1.29f, 1.48f, 1.72f, 0.10f, 0.04f, trimWhite)
        mesh.addRoundedBox(x - 0.3f, deckY + 0.92f, z + 1.33f, 1.32f, 0.14f, 0.06f, 0.02f, barnRed)
        mesh.addBeam(x - 0.98f, deckY + 0.18f, z + 1.34f, x + 0.38f, deckY + 1.66f, z + 1.34f, 0.065f, barnRed)
        mesh.addBeam(x + 0.38f, deckY + 0.18f, z + 1.34f, x - 0.98f, deckY + 1.66f, z + 1.34f, 0.065f, barnRed)
        mesh.addRoundedBox(x - 0.3f, deckY + 2.22f, z + 1.29f, 0.72f, 0.62f, 0.08f, 0.03f, trimWhite)
        mesh.addRoundedBox(x - 0.3f, deckY + 2.22f, z + 1.32f, 0.56f, 0.48f, 0.06f, 0.02f, Color(0xFFFFE082), 0.70f)

        // Ribbed metallic grain silo with steel rings & dome cap
        val sx = x + 2.15f
        mesh.addCylinderY(sx, deckY, z - 0.15f, 0.72f, 0.72f, 3.85f, 16, Color(0xFFE2E8F0))
        for (ry in floatArrayOf(1.1f, 2.2f, 3.3f)) {
            mesh.addRingY(sx, deckY + ry, z - 0.15f, 0.74f, 0.045f, 16, Color(0xFF64748B))
        }
        mesh.addSphere(sx, deckY + 3.85f, z - 0.15f, 0.73f, 0.64f, 0.73f, 7, 14, Color(0xFF94A3B8))

        // Animated farm windmill tower beside barn
        val wx = x - 2.95f
        mesh.addCylinderY(wx, deckY, z - 0.2f, 0.36f, 0.16f, 4.4f, 10, Color(0xFFCBD5E1))
        animatedAnchors.add(AnimatedPropAnchor(wx, deckY + 4.3f, z + 0.06f, type = 0))

        addDropShadow(shadowMesh, x - 0.3f, deckY + 0.08f, z + 0.35f, 6.2f, 3.9f)
    }

    private fun buildForestCabin(
        mesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.15f, 1.75f, backHeightAt)
        val logDark = Color(0xFF5D4037)
        val logWarm = Color(0xFF795548)
        val roofPine = Color(0xFF1E3A2F)

        // Stone terrace foundation
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 4.2f, (deckY - floorY) + 0.10f, 3.4f, 0.09f, Color(0xFF475569))
        mesh.addRoundedBox(x, deckY + 0.06f, z + 0.1f, 4.35f, 0.14f, 3.55f, 0.04f, Color(0xFF64748B))

        // Stacked timber log walls (5 visible log tiers)
        mesh.addRoundedBox(x, deckY + 1.00f, z - 0.10f, 3.25f, 1.85f, 2.25f, 0.07f, logDark)
        for (tier in 0..4) {
            val ly = deckY + 0.28f + tier * 0.36f
            val col = if (tier % 2 == 0) logWarm else logDark
            mesh.addRoundedBox(x, ly, z + 1.02f, 3.58f, 0.28f, 0.28f, 0.10f, col)
            mesh.addRoundedBox(x, ly, z - 1.22f, 3.58f, 0.28f, 0.28f, 0.10f, col)
        }

        // Front log porch deck, steps & posts
        mesh.addRoundedBox(x, deckY + 0.16f, z + 1.38f, 2.95f, 0.16f, 0.78f, 0.03f, logWarm)
        mesh.addRoundedBox(x, deckY + 0.06f, z + 1.84f, 1.05f, 0.12f, 0.30f, 0.02f, Color(0xFF64748B))
        for (px in floatArrayOf(-1.28f, 1.28f)) {
            mesh.addCylinderY(x + px, deckY + 0.20f, z + 1.66f, 0.08f, 0.07f, 1.48f, 8, logWarm)
        }

        // Pitched timber roof overhanging the porch + moss/snow trim
        mesh.addTaperedBox(x, deckY + 1.98f, z + 0.12f, 3.95f, 3.15f, 0.28f, 3.55f, 1.58f, color = roofPine)
        mesh.addTaperedBox(x, deckY + 2.10f, z + 0.12f, 3.75f, 2.95f, 0.18f, 3.15f, 1.45f, color = Color(0xFF234D3A))

        // Tall exterior stone fireplace chimney on left side
        mesh.addRoundedBox(x - 1.82f, deckY + 1.80f, z - 0.15f, 0.62f, 3.50f, 0.78f, 0.06f, Color(0xFF64748B))
        mesh.addRoundedBox(x - 1.82f, deckY + 3.60f, z - 0.15f, 0.74f, 0.14f, 0.90f, 0.04f, Color(0xFF94A3B8))

        // Glowing multi-pane cabin windows + timber door + warm lantern
        for (wx in floatArrayOf(-0.82f, 0.82f)) {
            mesh.addRoundedBox(x + wx, deckY + 1.08f, z + 1.07f, 0.62f, 0.62f, 0.08f, 0.02f, Color(0xFF3E2723))
            mesh.addRoundedBox(x + wx, deckY + 1.08f, z + 1.10f, 0.48f, 0.48f, 0.06f, 0.02f, Color(0xFFFFB74D), 0.88f)
        }
        mesh.addRoundedBox(x, deckY + 0.72f, z + 1.08f, 0.56f, 1.12f, 0.09f, 0.03f, Color(0xFF3E2723))
        mesh.addSphere(x + 0.36f, deckY + 1.04f, z + 1.18f, 0.08f, 0.10f, 0.08f, 4, 6, Color(0xFFFFC82C), 0.95f)
        foliageMesh.addOrganicRock(x + 1.65f, deckY + 0.24f, z + 1.55f, 0.36f, 0.24f, 0.32f, 19, 3, 6, Color(0xFF2E7D32))

        addDropShadow(shadowMesh, x - 0.4f, deckY + 0.08f, z + 0.35f, 4.6f, 3.6f)
    }

    private fun buildCanyonOutpostHouse(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.25f, 1.75f, backHeightAt)
        val adobeWall = Color(0xFFE7B88A)
        val adobeTrim = Color(0xFF9A3412)
        val timberBeam = Color(0xFF5C3D2E)

        // Sandstone terrace retaining wall
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 4.45f, (deckY - floorY) + 0.10f, 3.45f, 0.10f, Color(0xFF7C2D12))
        mesh.addRoundedBox(x, deckY + 0.06f, z + 0.1f, 4.60f, 0.14f, 3.60f, 0.05f, Color(0xFFB45309))

        // Main two-tier pueblo adobe body
        mesh.addRoundedBox(x, deckY + 1.05f, z - 0.05f, 3.60f, 2.05f, 2.40f, 0.12f, adobeWall)
        mesh.addRoundedBox(x - 0.65f, deckY + 2.38f, z - 0.25f, 1.95f, 0.85f, 1.75f, 0.10f, adobeWall)
        mesh.addRoundedBox(x - 0.65f, deckY + 2.86f, z - 0.25f, 2.15f, 0.16f, 1.95f, 0.05f, adobeTrim)
        mesh.addRoundedBox(x, deckY + 2.10f, z - 0.05f, 3.82f, 0.18f, 2.62f, 0.06f, adobeTrim)

        // Projecting desert cedar vigas (roof log ends)
        for (vx in floatArrayOf(-1.35f, -0.70f, 0.0f, 0.70f, 1.35f)) {
            mesh.addCylinderZ(x + vx, deckY + 1.95f, z - 0.05f, 0.075f, 2.82f, 7, timberBeam, Color(0xFF9A6B4A))
        }

        // Covered wooden veranda awning + 3 timber posts + steps
        mesh.addRoundedBox(x, deckY + 0.14f, z + 1.40f, 3.20f, 0.14f, 0.75f, 0.03f, Color(0xFFD97706))
        mesh.addRoundedBox(x, deckY + 1.50f, z + 1.40f, 3.40f, 0.11f, 0.85f, 0.03f, timberBeam)
        for (px in floatArrayOf(-1.40f, 0.0f, 1.40f)) {
            mesh.addCylinderY(x + px, deckY + 0.18f, z + 1.72f, 0.07f, 0.06f, 1.34f, 7, timberBeam)
        }

        // Framed desert windows + recessed wooden door + clay pot cactus on porch
        for (wx in floatArrayOf(-0.92f, 0.92f)) {
            mesh.addRoundedBox(x + wx, deckY + 1.05f, z + 1.16f, 0.66f, 0.60f, 0.08f, 0.03f, timberBeam)
            mesh.addRoundedBox(x + wx, deckY + 1.05f, z + 1.19f, 0.50f, 0.44f, 0.06f, 0.02f, Color(0xFFFFCC80), 0.78f)
        }
        mesh.addRoundedBox(x, deckY + 0.72f, z + 1.17f, 0.56f, 1.12f, 0.09f, 0.04f, timberBeam)
        mesh.addCylinderY(x + 1.55f, deckY + 0.22f, z + 1.48f, 0.14f, 0.18f, 0.24f, 8, Color(0xFFB45309))
        mesh.addSphere(x + 1.55f, deckY + 0.56f, z + 1.48f, 0.14f, 0.18f, 0.14f, 4, 7, Color(0xFF2E7D32))

        addDropShadow(shadowMesh, x - 0.5f, deckY + 0.08f, z + 0.35f, 4.8f, 3.6f)
    }

    private fun buildArcticStation(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.25f, 1.75f, backHeightAt)
        val steelDark = Color(0xFF334155)
        val arcticOrange = Color(0xFFFF6B1A)
        val podWhite = Color(0xFFF8FAFC)

        // Reinforced glacial deck plinth
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 4.45f, (deckY - floorY) + 0.10f, 3.45f, 0.10f, steelDark)
        mesh.addRoundedBox(x, deckY + 0.06f, z + 0.1f, 4.65f, 0.14f, 3.60f, 0.05f, Color(0xFF64748B))

        // Heavy steel support stilts elevating habitat module above snowdrifts
        for (sx in floatArrayOf(-1.45f, 1.45f)) {
            for (sz in floatArrayOf(-0.85f, 0.85f)) {
                mesh.addCylinderY(x + sx, deckY + 0.10f, z + sz, 0.12f, 0.10f, 0.55f, 8, steelDark)
            }
        }

        // Aerodynamic insulated polar habitat hull + high-vis orange band
        val hullBase = deckY + 0.52f
        mesh.addSmoothLoftX(
            listOf(
                MeshBuffer.LoftSliceX(x - 1.95f, hullBase, hullBase + 1.50f, 1.18f, 0.94f, 0.20f),
                MeshBuffer.LoftSliceX(x - 1.35f, hullBase, hullBase + 1.88f, 1.25f, 1.04f, 0.24f),
                MeshBuffer.LoftSliceX(x + 1.35f, hullBase, hullBase + 1.88f, 1.25f, 1.04f, 0.24f),
                MeshBuffer.LoftSliceX(x + 1.95f, hullBase, hullBase + 1.50f, 1.18f, 0.94f, 0.20f)
            ),
            podWhite
        )
        mesh.addRoundedBox(x, hullBase + 1.52f, z, 3.40f, 0.24f, 2.22f, 0.06f, arcticOrange)
        // Panoramic command viewports + airlock door
        mesh.addRoundedBox(x - 0.82f, hullBase + 0.96f, z + 1.16f, 0.72f, 0.48f, 0.10f, 0.04f, Color(0xFF00E5FF), 0.88f)
        mesh.addRoundedBox(x + 0.82f, hullBase + 0.96f, z + 1.16f, 0.72f, 0.48f, 0.10f, 0.04f, Color(0xFF00E5FF), 0.88f)
        mesh.addRoundedBox(x, hullBase + 0.65f, z + 1.16f, 0.54f, 0.98f, 0.10f, 0.04f, steelDark)

        // Rooftop weather radar mast & warning beacon
        mesh.addCylinderY(x + 1.1f, hullBase + 1.85f, z - 0.2f, 0.07f, 0.05f, 1.15f, 8, steelDark)
        mesh.addSphere(x + 1.1f, hullBase + 3.05f, z - 0.2f, 0.14f, 0.14f, 0.14f, 4, 8, arcticOrange, 0.95f)
        mesh.addRoundedBox(x - 0.8f, hullBase + 1.96f, z, 1.4f, 0.14f, 1.2f, 0.04f, steelDark)

        addDropShadow(shadowMesh, x - 0.4f, deckY + 0.08f, z + 0.35f, 4.8f, 3.6f)
    }

    private fun buildVolcanoBunker(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.25f, 1.75f, backHeightAt)
        val basalt = Color(0xFF1F1619)
        val armorSteel = Color(0xFF334155)
        val magma = Color(0xFFFF5400)

        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 4.4f, (deckY - floorY) + 0.10f, 3.4f, 0.10f, basalt)
        mesh.addSmoothLoftX(
            listOf(
                MeshBuffer.LoftSliceX(x - 1.90f, deckY, deckY + 1.48f, 1.24f, 0.96f, 0.16f),
                MeshBuffer.LoftSliceX(x - 1.25f, deckY, deckY + 1.84f, 1.28f, 1.04f, 0.18f),
                MeshBuffer.LoftSliceX(x + 1.25f, deckY, deckY + 1.84f, 1.28f, 1.04f, 0.18f),
                MeshBuffer.LoftSliceX(x + 1.90f, deckY, deckY + 1.48f, 1.24f, 0.96f, 0.16f)
            ),
            armorSteel
        )
        // Armored blast ribs + glowing thermal slit + twin exhaust stacks
        for (rx in floatArrayOf(-1.05f, 0f, 1.05f)) {
            mesh.addRoundedBox(x + rx, deckY + 0.95f, z, 0.24f, 1.92f, 2.60f, 0.04f, basalt)
        }
        mesh.addRoundedBox(x, deckY + 0.95f, z + 1.20f, 1.95f, 0.24f, 0.14f, 0.04f, magma, 0.92f)
        mesh.addCylinderY(x - 0.85f, deckY + 1.75f, z - 0.4f, 0.14f, 0.12f, 0.95f, 8, basalt)
        mesh.addCylinderY(x + 0.85f, deckY + 1.75f, z - 0.4f, 0.14f, 0.12f, 0.95f, 8, basalt)
        mesh.addSphere(x, deckY + 2.02f, z, 0.14f, 0.14f, 0.14f, 4, 8, magma, 0.95f)

        addDropShadow(shadowMesh, x - 0.4f, deckY + 0.08f, z + 0.35f, 4.7f, 3.5f)
    }

    private fun buildLunarBase(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val (deckY, floorY) = terraceMetrics(x, z, 2.4f, 1.85f, backHeightAt)
        val padSteel = Color(0xFF334155)
        val domeWhite = Color(0xFFE2E8F0)
        val cyanGlow = Color(0xFF00E5FF)

        // Pressurized crater pad foundation
        mesh.addRoundedBox(x, (floorY + deckY) * 0.5f, z + 0.1f, 4.8f, (deckY - floorY) + 0.12f, 3.6f, 0.12f, padSteel)
        mesh.addRoundedBox(x, deckY + 0.06f, z + 0.1f, 5.0f, 0.14f, 3.75f, 0.05f, Color(0xFF64748B))

        // Main geodesic dome + structural ring ribs
        mesh.addSphere(x, deckY + 0.16f, z - 0.1f, 1.72f, 1.42f, 1.42f, 8, 16, domeWhite)
        mesh.addRingY(x, deckY + 0.52f, z - 0.1f, 1.66f, 0.055f, 18, Color(0xFF94A3B8))
        mesh.addRingY(x, deckY + 1.05f, z - 0.1f, 1.30f, 0.05f, 16, Color(0xFF94A3B8))

        // Forward airlock module with glowing circular hatch
        mesh.addRoundedBox(x, deckY + 0.56f, z + 1.25f, 0.96f, 0.92f, 0.85f, 0.08f, padSteel)
        mesh.addTorusZ(x, deckY + 0.58f, z + 1.66f, 0.36f, 0.09f, 14, 6, Color(0xFF94A3B8))
        mesh.addSphere(x, deckY + 0.58f, z + 1.66f, 0.25f, 0.27f, 0.14f, 4, 8, cyanGlow, 0.88f)

        // Side solar array wing & comms mast
        mesh.addRoundedBox(x + 2.05f, deckY + 0.85f, z - 0.15f, 1.15f, 0.08f, 1.25f, 0.02f, Color(0xFF1D4ED8), 0.35f)
        mesh.addCylinderY(x - 1.55f, deckY + 0.10f, z - 0.35f, 0.08f, 0.06f, 2.35f, 8, padSteel)
        mesh.addSphere(x - 1.55f, deckY + 2.48f, z - 0.35f, 0.13f, 0.13f, 0.13f, 4, 8, cyanGlow, 0.95f)

        addDropShadow(shadowMesh, x - 0.4f, deckY + 0.08f, z + 0.35f, 5.2f, 3.8f)
    }

    private fun buildOakTree(trunkMesh: MeshBuffer, foliageMesh: MeshBuffer, x: Float, baseY: Float, z: Float, scale: Float, seed: Int) {
        trunkMesh.addCylinderY(x, baseY, z, 0.25f, 0.14f, 1.95f * scale, 9, Color(0xFF6B4226))
        foliageMesh.addOrganicRock(x, baseY + 2.25f * scale, z, 1.20f * scale, 0.96f * scale, 1.15f * scale, seed, 5, 8, Color(0xFF2E9F3A))
        foliageMesh.addOrganicRock(x - 0.45f, baseY + 2.55f * scale, z + 0.15f, 0.82f * scale, 0.72f * scale, 0.82f * scale, seed + 11, 5, 8, Color(0xFF38B000))
        foliageMesh.addOrganicRock(x + 0.50f, baseY + 2.65f * scale, z - 0.15f, 0.76f * scale, 0.70f * scale, 0.76f * scale, seed + 23, 5, 8, Color(0xFF4ADE80))
    }

    private fun buildPineTree(
        trunkMesh: MeshBuffer,
        foliageMesh: MeshBuffer,
        x: Float,
        baseY: Float,
        z: Float,
        scale: Float,
        lowerColor: Color,
        upperColor: Color
    ) {
        trunkMesh.addCylinderY(x, baseY, z, 0.22f, 0.12f, 1.6f * scale, 9, Color(0xFF4A3122))
        foliageMesh.addConeY(x, baseY + 1.15f * scale, z, 1.18f * scale, 1.95f * scale, 10, lowerColor)
        foliageMesh.addConeY(x, baseY + 2.15f * scale, z, 0.90f * scale, 1.65f * scale, 10, lowerColor)
        foliageMesh.addConeY(x, baseY + 3.05f * scale, z, 0.62f * scale, 1.30f * scale, 10, upperColor)
    }

    private fun buildSaguaroCactus(mesh: MeshBuffer, x: Float, baseY: Float, z: Float, scale: Float) {
        val c = Color(0xFF2E7D32)
        mesh.addCylinderY(x, baseY, z, 0.20f, 0.18f, 2.75f * scale, 10, c)
        mesh.addSphere(x, baseY + 2.75f * scale, z, 0.18f, 0.18f, 0.18f, 4, 8, c)
        mesh.addCurvedTube(
            listOf(
                Triple(x - 0.12f, baseY + 1.35f * scale, z),
                Triple(x - 0.44f, baseY + 1.44f * scale, z),
                Triple(x - 0.56f, baseY + 1.64f * scale, z),
                Triple(x - 0.56f, baseY + 2.28f * scale, z)
            ),
            0.18f,
            c
        )
        mesh.addSphere(x - 0.56f, baseY + 2.28f * scale, z, 0.11f, 0.11f, 0.11f, 3, 6, c)
        mesh.addCurvedTube(
            listOf(
                Triple(x + 0.12f, baseY + 1.12f * scale, z),
                Triple(x + 0.44f, baseY + 1.22f * scale, z),
                Triple(x + 0.56f, baseY + 1.42f * scale, z),
                Triple(x + 0.56f, baseY + 2.12f * scale, z)
            ),
            0.18f,
            c
        )
        mesh.addSphere(x + 0.56f, baseY + 2.12f * scale, z, 0.11f, 0.11f, 0.11f, 3, 6, c)
    }
}
