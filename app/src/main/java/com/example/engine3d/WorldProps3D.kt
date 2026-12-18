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
        val zNear = -3.05f
        val zMid = -4.95f
        val zFar = -6.55f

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
                    buildCountryBarnWithSilo(mesh, shadowMesh, animatedAnchors, x, zMid - 0.6f, backHeightAt)
                } else if (seed % 32 == 0) {
                    buildCountryHouse(mesh, shadowMesh, x, zMid - 0.4f, seed, backHeightAt)
                } else if (seed % 16 == 0) {
                    val ty = backHeightAt(x, zMid) - 0.30f
                    buildOakTree(mesh, foliageMesh, x, ty, zMid, scale, seed)
                    addDropShadow(shadowMesh, x - 0.55f, ty + 0.36f, zMid + 0.35f, 2.5f * scale, 2.0f * scale)
                } else {
                    val ty = backHeightAt(x, zNear) - 0.30f
                    buildPineTree(mesh, foliageMesh, x, ty, zNear, scale * 0.92f, Color(0xFF238636), Color(0xFF38B000))
                    addDropShadow(shadowMesh, x - 0.45f, ty + 0.36f, zNear + 0.25f, 2.0f * scale, 1.6f * scale)
                }

                if (seed % 24 == 0) {
                    val fy = backHeightAt(x + 3f, zFar) - 0.35f
                    buildOakTree(mesh, foliageMesh, x + 3f, fy, zFar, scale * 1.15f, seed + 5)
                    addDropShadow(shadowMesh, x + 2.4f, fy + 0.40f, zFar + 0.35f, 2.7f * scale, 2.2f * scale)
                }
            }

            TrackType.FOREST -> {
                if (seed % 40 == 0) {
                    buildForestCabin(mesh, shadowMesh, x, zMid - 0.5f, backHeightAt)
                } else {
                    val ty1 = backHeightAt(x, zNear) - 0.32f
                    buildPineTree(mesh, foliageMesh, x, ty1, zNear, scale, Color(0xFF1B4D24), Color(0xFF2E7D32))
                    addDropShadow(shadowMesh, x - 0.5f, ty1 + 0.37f, zNear + 0.25f, 2.1f * scale, 1.8f * scale)
                }
                val ty2 = backHeightAt(x + 3.5f, zFar) - 0.38f
                buildPineTree(mesh, foliageMesh, x + 3.5f, ty2, zFar, scale * 1.25f, Color(0xFF143B1C), Color(0xFF236630))
                addDropShadow(shadowMesh, x + 3.0f, ty2 + 0.44f, zFar + 0.3f, 2.4f * scale, 2.0f * scale)

                if (seed % 16 == 0) {
                    val rx = x + 1.8f
                    val ry = backHeightAt(rx, -2.75f) - 0.15f
                    mesh.addOrganicRock(rx, ry + 0.28f, -2.75f, 0.58f, 0.42f, 0.50f, seed, 4, 8, Color(0xFF64748B))
                    mesh.addCylinderZ(rx + 1.2f, ry + 0.16f, -2.70f, 0.20f, 1.15f, 10, Color(0xFF5C4033), Color(0xFF8D6E63))
                }
            }

            TrackType.CANYON -> {
                if (seed % 48 == 0) {
                    buildCanyonOutpostHouse(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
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
                    buildArcticStation(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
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
                    buildVolcanoBunker(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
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
                    buildLunarBase(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
                }
                val ry = backHeightAt(x, zNear)
                mesh.addRingY(x, ry + 0.04f, zNear, 1.05f * scale, 0.24f, 14, Color(0xFF475569))
                mesh.addOrganicRock(x + 1.3f, ry + 0.18f, -2.75f, 0.48f, 0.36f, 0.42f, seed, 4, 7, Color(0xFF64748B))
                if (seed % 24 == 0) {
                    val ty = backHeightAt(x, zFar) - 0.35f
                    mesh.addCylinderY(x, ty, zFar, 0.18f, 0.12f, 3.0f, 9, Color(0xFF1E293B))
                    mesh.addRoundedBox(x, ty + 2.1f, zFar, 1.5f, 0.10f, 0.75f, 0.03f, Color(0xFF1D4ED8), 0.4f)
                    animatedAnchors.add(AnimatedPropAnchor(x, ty + 3.05f, zFar, type = 1))
                    addDropShadow(shadowMesh, x - 0.35f, ty + 0.41f, zFar + 0.2f, 1.5f, 1.2f)
                }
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

    private fun foundationFloorY(
        x: Float,
        z: Float,
        halfW: Float,
        backHeightAt: (Float, Float) -> Float
    ): Float {
        val yL = backHeightAt(x - halfW, z)
        val yC = backHeightAt(x, z)
        val yR = backHeightAt(x + halfW, z)
        return min(yL, min(yC, yR)) - 1.15f
    }

    private fun buildCountryHouse(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        seed: Int,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 1.8f, backHeightAt)
        val wallHeight = (groundPeak - floorY) + 1.85f
        val wallColor = if (seed % 64 == 32) Color(0xFFFDE68A) else Color(0xFFF1F5F9)
        val roofColor = if (seed % 64 == 32) Color(0xFFB45309) else Color(0xFFC62828)

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.6f, (groundPeak - floorY) + 0.25f, 2.7f, 0.08f, Color(0xFF64748B))
        mesh.addRoundedBox(x, floorY + wallHeight - 0.95f, z, 3.3f, 1.95f, 2.4f, 0.08f, wallColor)
        mesh.addTaperedBox(x, floorY + wallHeight, z, 3.75f, 2.80f, 0.42f, 2.70f, 1.25f, color = roofColor)
        mesh.addRoundedBox(x + 0.85f, floorY + wallHeight + 0.85f, z - 0.35f, 0.42f, 1.1f, 0.42f, 0.05f, Color(0xFF991B1B))
        mesh.addRoundedBox(x - 0.75f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, 0.03f, Color(0xFFFFE082), 0.75f)
        mesh.addRoundedBox(x + 0.78f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, 0.03f, Color(0xFFFFE082), 0.75f)
        mesh.addRoundedBox(x, floorY + wallHeight - 1.22f, z + 1.22f, 0.52f, 1.05f, 0.10f, 0.04f, Color(0xFF78350F))

        addDropShadow(shadowMesh, x - 0.6f, groundPeak - 0.06f, z + 0.45f, 4.3f, 3.2f)
    }

    private fun buildCountryBarnWithSilo(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        animatedAnchors: MutableList<AnimatedPropAnchor>,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 2.3f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.8f, 0.08f, Color(0xFF475569))
        mesh.addRoundedBox(x, bodyBase + 1.25f, z, 3.4f, 2.5f, 2.4f, 0.08f, Color(0xFFB91C1C))
        mesh.addTaperedBox(x, bodyBase + 2.5f, z, 3.75f, 2.75f, 0.45f, 2.70f, 1.25f, color = Color(0xFF334155))
        mesh.addRoundedBox(x, bodyBase + 0.95f, z + 1.22f, 1.3f, 1.7f, 0.08f, 0.04f, Color(0xFFF8FAFC))
        mesh.addRoundedBox(x, bodyBase + 0.95f, z + 1.25f, 1.1f, 0.14f, 0.08f, 0.02f, Color(0xFFB91C1C))
        mesh.addCylinderY(x + 2.2f, floorY, z, 0.65f, 0.65f, (bodyBase - floorY) + 3.4f, 14, Color(0xFFE2E8F0))
        mesh.addSphere(x + 2.2f, bodyBase + 3.4f, z, 0.66f, 0.58f, 0.66f, 6, 12, Color(0xFF94A3B8))

        val wx = x - 2.6f
        val wy = backHeightAt(wx, z) - 0.35f
        mesh.addCylinderY(wx, wy, z, 0.36f, 0.16f, 4.4f, 10, Color(0xFFCBD5E1))
        animatedAnchors.add(AnimatedPropAnchor(wx, wy + 4.3f, z + 0.24f, type = 0))

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.06f, z + 0.45f, 5.4f, 3.4f)
    }

    private fun buildForestCabin(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 1.9f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.5f, (groundPeak - floorY) + 0.3f, 2.6f, 0.08f, Color(0xFF475569))
        mesh.addRoundedBox(x, bodyBase + 0.9f, z, 3.1f, 1.8f, 2.2f, 0.08f, Color(0xFF6D4C41))
        mesh.addTaperedBox(x, bodyBase + 1.8f, z, 3.65f, 2.65f, 0.28f, 2.60f, 1.55f, color = Color(0xFF1E3A2F))
        mesh.addRoundedBox(x - 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, 0.03f, Color(0xFFFFB74D), 0.85f)
        mesh.addRoundedBox(x + 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, 0.03f, Color(0xFFFFB74D), 0.85f)
        mesh.addRoundedBox(x, bodyBase + 0.65f, z + 1.12f, 0.52f, 1.1f, 0.10f, 0.04f, Color(0xFF3E2723))

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.06f, z + 0.4f, 4.1f, 3.0f)
    }

    private fun buildCanyonOutpostHouse(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 2.0f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.6f, 0.09f, Color(0xFF7C2D12))
        mesh.addRoundedBox(x, bodyBase + 1.0f, z, 3.4f, 2.0f, 2.3f, 0.10f, Color(0xFFE7B88A))
        mesh.addRoundedBox(x, bodyBase + 2.08f, z, 3.7f, 0.22f, 2.6f, 0.06f, Color(0xFF9A3412))
        mesh.addRoundedBox(x, bodyBase + 1.45f, z + 1.45f, 3.2f, 0.10f, 0.75f, 0.04f, Color(0xFF78350F))
        mesh.addRoundedBox(x - 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, 0.03f, Color(0xFFFFCC80), 0.75f)
        mesh.addRoundedBox(x + 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, 0.03f, Color(0xFFFFCC80), 0.75f)

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.06f, z + 0.45f, 4.3f, 3.1f)
    }

    private fun buildArcticStation(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 2.0f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, 0.10f, Color(0xFF334155))
        mesh.addSmoothLoftX(
            listOf(
                MeshBuffer.LoftSliceX(x - 1.75f, bodyBase, bodyBase + 1.55f, 1.18f, 0.95f, 0.18f),
                MeshBuffer.LoftSliceX(x - 1.25f, bodyBase, bodyBase + 1.88f, 1.22f, 1.02f, 0.22f),
                MeshBuffer.LoftSliceX(x + 1.25f, bodyBase, bodyBase + 1.88f, 1.22f, 1.02f, 0.22f),
                MeshBuffer.LoftSliceX(x + 1.75f, bodyBase, bodyBase + 1.55f, 1.18f, 0.95f, 0.18f)
            ),
            Color(0xFFF8FAFC)
        )
        mesh.addRoundedBox(x, bodyBase + 1.55f, z, 3.15f, 0.26f, 2.15f, 0.06f, Color(0xFFFF6B1A))
        mesh.addRoundedBox(x - 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, 0.04f, Color(0xFF00E5FF), 0.85f)
        mesh.addRoundedBox(x + 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, 0.04f, Color(0xFF00E5FF), 0.85f)

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.06f, z + 0.4f, 4.4f, 3.1f)
    }

    private fun buildVolcanoBunker(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 2.0f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, 0.10f, Color(0xFF1F1619))
        mesh.addSmoothLoftX(
            listOf(
                MeshBuffer.LoftSliceX(x - 1.80f, bodyBase, bodyBase + 1.45f, 1.24f, 0.98f, 0.16f),
                MeshBuffer.LoftSliceX(x - 1.25f, bodyBase, bodyBase + 1.78f, 1.26f, 1.02f, 0.18f),
                MeshBuffer.LoftSliceX(x + 1.25f, bodyBase, bodyBase + 1.78f, 1.26f, 1.02f, 0.18f),
                MeshBuffer.LoftSliceX(x + 1.80f, bodyBase, bodyBase + 1.45f, 1.24f, 0.98f, 0.16f)
            ),
            Color(0xFF334155)
        )
        mesh.addRoundedBox(x, bodyBase + 0.95f, z + 1.16f, 1.8f, 0.24f, 0.12f, 0.04f, Color(0xFFFF5400), 0.92f)
        addDropShadow(shadowMesh, x - 0.4f, groundPeak - 0.06f, z + 0.4f, 4.3f, 3.0f)
    }

    private fun buildLunarBase(
        mesh: MeshBuffer,
        shadowMesh: MeshBuffer,
        x: Float,
        z: Float,
        backHeightAt: (Float, Float) -> Float
    ) {
        val groundPeak = backHeightAt(x, z) + 0.15f
        val floorY = foundationFloorY(x, z, 2.1f, backHeightAt)
        val bodyBase = groundPeak - 0.05f

        mesh.addRoundedBox(x, (floorY + groundPeak) * 0.5f, z, 4.1f, (groundPeak - floorY) + 0.3f, 2.9f, 0.12f, Color(0xFF334155))
        mesh.addSphere(x, bodyBase + 0.15f, z, 1.65f, 1.35f, 1.35f, 7, 14, Color(0xFFE2E8F0))
        mesh.addTorusZ(x, bodyBase + 0.55f, z + 1.32f, 0.42f, 0.12f, 14, 6, Color(0xFF475569))
        mesh.addSphere(x, bodyBase + 0.55f, z + 1.32f, 0.30f, 0.34f, 0.18f, 4, 8, Color(0xFF00E5FF), 0.85f)
        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.06f, z + 0.4f, 4.6f, 3.2f)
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
