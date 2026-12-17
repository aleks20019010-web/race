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
        shadowMesh: MeshBuffer,
        animatedAnchors: MutableList<AnimatedPropAnchor>,
        terrain: TerrainEngine,
        trackType: TrackType,
        x: Float,
        seed: Int,
        backHeightAt: (Float, Float) -> Float
    ) {
        val scale = 0.88f + ((seed * 37) % 5) * 0.12f
        val zNear = -3.05f
        val zMid = -4.95f
        val zFar = -6.55f

        // Foreground roadside polish along front edge (low profile, never blocks vehicle)
        addForegroundEdgeDetail(mesh, terrain, trackType, x, seed)

        when (trackType) {
            TrackType.COUNTRYSIDE -> {
                val postY = backHeightAt(x, -2.42f)
                val nextPostY = backHeightAt(x + 8f, -2.42f)
                mesh.addBox(x, postY + 0.30f, -2.42f, 0.14f, 1.05f, 0.14f, Color(0xFFF8FAFC))
                mesh.addBeam(x, postY + 0.65f, -2.42f, x + 8f, nextPostY + 0.65f, -2.42f, 0.08f, Color(0xFFE2E8F0))
                mesh.addBeam(x, postY + 0.36f, -2.42f, x + 8f, nextPostY + 0.36f, -2.42f, 0.08f, Color(0xFFE2E8F0))

                if (seed % 64 == 0) {
                    buildCountryBarnWithSilo(mesh, shadowMesh, animatedAnchors, x, zMid - 0.6f, backHeightAt)
                } else if (seed % 32 == 0) {
                    buildCountryHouse(mesh, shadowMesh, x, zMid - 0.4f, seed, backHeightAt)
                } else if (seed % 16 == 0) {
                    val ty = backHeightAt(x, zMid) - 0.30f
                    buildOakTree(mesh, x, ty, zMid, scale)
                    addDropShadow(shadowMesh, x - 0.55f, ty + 0.34f, zMid + 0.35f, 2.3f * scale, 1.9f * scale)
                } else {
                    val ty = backHeightAt(x, zNear) - 0.30f
                    buildPineTree(mesh, x, ty, zNear, scale * 0.92f, Color(0xFF238636), Color(0xFF38B000))
                    addDropShadow(shadowMesh, x - 0.45f, ty + 0.34f, zNear + 0.25f, 1.8f * scale, 1.5f * scale)
                }

                if (seed % 24 == 0) {
                    val fy = backHeightAt(x + 3f, zFar) - 0.35f
                    buildOakTree(mesh, x + 3f, fy, zFar, scale * 1.15f)
                    addDropShadow(shadowMesh, x + 2.4f, fy + 0.38f, zFar + 0.35f, 2.5f * scale, 2.1f * scale)
                }
            }

            TrackType.FOREST -> {
                if (seed % 40 == 0) {
                    buildForestCabin(mesh, shadowMesh, x, zMid - 0.5f, backHeightAt)
                } else {
                    val ty1 = backHeightAt(x, zNear) - 0.32f
                    buildPineTree(mesh, x, ty1, zNear, scale, Color(0xFF1B4D24), Color(0xFF2E7D32))
                    addDropShadow(shadowMesh, x - 0.5f, ty1 + 0.35f, zNear + 0.25f, 2.0f * scale, 1.7f * scale)
                }
                val ty2 = backHeightAt(x + 3.5f, zFar) - 0.38f
                buildPineTree(mesh, x + 3.5f, ty2, zFar, scale * 1.25f, Color(0xFF143B1C), Color(0xFF236630))
                addDropShadow(shadowMesh, x + 3.0f, ty2 + 0.42f, zFar + 0.3f, 2.2f * scale, 1.9f * scale)

                if (seed % 16 == 0) {
                    val rx = x + 1.8f
                    val ry = backHeightAt(rx, -2.75f) - 0.15f
                    mesh.addSphere(rx, ry + 0.28f, -2.75f, 0.58f, 0.42f, 0.50f, 4, 7, Color(0xFF64748B))
                    mesh.addCylinderZ(rx + 1.2f, ry + 0.16f, -2.70f, 0.20f, 1.15f, 8, Color(0xFF5C4033), Color(0xFF8D6E63))
                }
            }

            TrackType.CANYON -> {
                if (seed % 48 == 0) {
                    buildCanyonOutpostHouse(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
                } else if (seed % 32 == 0) {
                    val yL = backHeightAt(x - 1.5f, zMid - 0.6f) - 0.55f
                    val yR = backHeightAt(x + 1.5f, zMid - 0.6f) - 0.55f
                    val yMin = min(yL, yR)
                    mesh.addTaperedBox(x - 1.5f, yMin, zMid - 0.6f, 1.3f, 1.2f, 0.9f, 0.9f, 4.1f, color = Color(0xFF9E3A2B))
                    mesh.addTaperedBox(x + 1.5f, yMin, zMid - 0.6f, 1.3f, 1.2f, 0.9f, 0.9f, 4.1f, color = Color(0xFF9E3A2B))
                    mesh.addTaperedBox(x, yMin + 3.85f, zMid - 0.6f, 4.4f, 1.3f, 3.6f, 1.0f, 1.05f, color = Color(0xFFE06D3B))
                    addDropShadow(shadowMesh, x - 0.6f, yMin + 0.58f, zMid - 0.2f, 4.4f, 1.8f)
                } else if (seed % 16 == 0) {
                    val cy = backHeightAt(x, zNear) - 0.30f
                    buildSaguaroCactus(mesh, x, cy, zNear, scale)
                    addDropShadow(shadowMesh, x - 0.35f, cy + 0.34f, zNear + 0.2f, 1.3f, 0.9f)
                } else {
                    val my = backHeightAt(x, zFar) - 0.45f
                    mesh.addTaperedBox(x, my, zFar, 2.2f * scale, 1.6f, 1.4f * scale, 1.1f, 2.9f * scale, color = Color(0xFFA23E48))
                    mesh.addTaperedBox(x, my + 2.9f * scale, zFar, 1.4f * scale, 1.1f, 0.95f * scale, 0.8f, 0.85f * scale, color = Color(0xFFE06D3B))
                }
            }

            TrackType.ARCTIC -> {
                if (seed % 40 == 0) {
                    buildArcticStation(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
                } else if (seed % 16 == 0) {
                    val ty = backHeightAt(x, zMid) - 0.30f
                    buildPineTree(mesh, x, ty, zMid, scale * 1.05f, Color(0xFF1F4E5F), Color(0xFFE0F2FE))
                    addDropShadow(shadowMesh, x - 0.45f, ty + 0.34f, zMid + 0.25f, 1.9f * scale, 1.5f * scale)
                }
                val iy = backHeightAt(x, zNear) - 0.35f
                mesh.addConeY(x, iy, zNear, 0.72f * scale, 2.7f * scale, 5, Color(0xFF7DD3FC), 0.28f)
                mesh.addConeY(x + 0.6f, iy, zNear + 0.3f, 0.48f * scale, 1.8f * scale, 5, Color(0xFFE0F2FE), 0.22f)
                addDropShadow(shadowMesh, x - 0.3f, iy + 0.38f, zNear + 0.2f, 1.6f * scale, 1.2f * scale)
            }

            TrackType.VOLCANO -> {
                if (seed % 48 == 0) {
                    buildVolcanoBunker(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
                }
                val vy = backHeightAt(x, zNear) - 0.40f
                mesh.addConeY(x, vy, zNear, 1.05f * scale, 3.1f * scale, 6, Color(0xFF1F1619))
                mesh.addConeY(x + 0.75f, vy, zNear + 0.35f, 0.65f * scale, 2.0f * scale, 5, Color(0xFF2B1C21))
                mesh.addSphere(x, vy + 2.7f * scale, zNear, 0.28f, 0.34f, 0.28f, 4, 6, Color(0xFFFF5400), 0.92f)
                if (seed % 16 == 0) {
                    val ly = backHeightAt(x + 1.4f, -2.7f)
                    mesh.addBox(x + 1.4f, ly + 0.02f, -2.7f, 1.9f, 0.14f, 0.75f, Color(0xFFFF6D00), 0.95f)
                }
            }

            TrackType.MOON -> {
                if (seed % 48 == 0) {
                    buildLunarBase(mesh, shadowMesh, x, zMid - 0.4f, backHeightAt)
                }
                val ry = backHeightAt(x, zNear)
                mesh.addRingY(x, ry + 0.04f, zNear, 1.05f * scale, 0.24f, 12, Color(0xFF475569))
                mesh.addSphere(x + 1.3f, ry + 0.18f, -2.75f, 0.48f, 0.36f, 0.42f, 4, 7, Color(0xFF64748B))
                if (seed % 24 == 0) {
                    val ty = backHeightAt(x, zFar) - 0.35f
                    mesh.addCylinderY(x, ty, zFar, 0.18f, 0.12f, 3.0f, 6, Color(0xFF1E293B))
                    mesh.addBox(x, ty + 2.1f, zFar, 1.5f, 0.10f, 0.75f, Color(0xFF1D4ED8), 0.4f)
                    animatedAnchors.add(AnimatedPropAnchor(x, ty + 3.05f, zFar, type = 1))
                    addDropShadow(shadowMesh, x - 0.35f, ty + 0.39f, zFar + 0.2f, 1.4f, 1.1f)
                }
            }
        }
    }

    private fun addForegroundEdgeDetail(
        mesh: MeshBuffer,
        terrain: TerrainEngine,
        trackType: TrackType,
        x: Float,
        seed: Int
    ) {
        val fx = x + 3.5f
        val fy = terrain.heightAt(fx) - 0.08f
        val zFront = 2.02f
        when (trackType) {
            TrackType.COUNTRYSIDE -> {
                // Grass tufts & wildflowers along front verge
                mesh.addSphere(fx, fy + 0.10f, zFront, 0.34f, 0.18f, 0.22f, 3, 6, Color(0xFF4ADE80))
                if (seed % 16 == 0) {
                    mesh.addSphere(fx + 0.18f, fy + 0.22f, zFront, 0.10f, 0.10f, 0.10f, 3, 5, Color(0xFFFFC82C))
                }
            }
            TrackType.FOREST -> {
                mesh.addSphere(fx, fy + 0.08f, zFront, 0.36f, 0.18f, 0.24f, 3, 6, Color(0xFF475569))
                mesh.addSphere(fx + 0.25f, fy + 0.12f, zFront, 0.22f, 0.14f, 0.18f, 3, 5, Color(0xFF2E7D32))
            }
            TrackType.CANYON -> {
                mesh.addBox(fx, fy + 0.06f, zFront, 0.42f, 0.16f, 0.24f, Color(0xFF9E3A2B))
            }
            TrackType.ARCTIC -> {
                mesh.addConeY(fx, fy, zFront, 0.20f, 0.32f, 4, Color(0xFFBAE6FD), 0.22f)
            }
            TrackType.VOLCANO -> {
                mesh.addBox(fx, fy + 0.05f, zFront, 0.38f, 0.14f, 0.22f, Color(0xFFFF5400), 0.75f)
            }
            TrackType.MOON -> {
                mesh.addSphere(fx, fy + 0.06f, zFront, 0.30f, 0.16f, 0.20f, 3, 5, Color(0xFF64748B))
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
        val hw = width * 0.5f
        val hd = depth * 0.5f
        val c = Color(0xFF060910)
        shadowMesh.addQuad(
            cx - hw, groundY, cz + hd,
            cx + hw, groundY, cz + hd,
            cx + hw, groundY, cz - hd,
            cx - hw, groundY, cz - hd,
            c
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.6f, (groundPeak - floorY) + 0.25f, 2.7f, Color(0xFF64748B))
        mesh.addBox(x, floorY + wallHeight - 0.95f, z, 3.3f, 1.95f, 2.4f, wallColor)
        mesh.addTaperedBox(x, floorY + wallHeight, z, 3.7f, 2.75f, 0.35f, 2.75f, 1.25f, color = roofColor)
        mesh.addBox(x + 0.85f, floorY + wallHeight + 0.85f, z - 0.35f, 0.42f, 1.1f, 0.42f, Color(0xFF991B1B))
        mesh.addBox(x - 0.75f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, Color(0xFFFFE082), 0.75f)
        mesh.addBox(x + 0.78f, floorY + wallHeight - 0.85f, z + 1.22f, 0.58f, 0.62f, 0.08f, Color(0xFFFFE082), 0.75f)
        mesh.addBox(x, floorY + wallHeight - 1.22f, z + 1.22f, 0.52f, 1.05f, 0.10f, Color(0xFF78350F))

        addDropShadow(shadowMesh, x - 0.6f, groundPeak - 0.10f, z + 0.45f, 4.1f, 3.1f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.8f, Color(0xFF475569))
        mesh.addBox(x, bodyBase + 1.25f, z, 3.4f, 2.5f, 2.4f, Color(0xFFB91C1C))
        mesh.addTaperedBox(x, bodyBase + 2.5f, z, 3.7f, 2.7f, 0.45f, 2.7f, 1.25f, color = Color(0xFF334155))
        mesh.addBox(x, bodyBase + 0.95f, z + 1.22f, 1.3f, 1.7f, 0.08f, Color(0xFFF8FAFC))
        mesh.addBox(x, bodyBase + 0.95f, z + 1.25f, 1.1f, 0.14f, 0.08f, Color(0xFFB91C1C))
        mesh.addCylinderY(x + 2.2f, floorY, z, 0.65f, 0.65f, (bodyBase - floorY) + 3.4f, 10, Color(0xFFE2E8F0))
        mesh.addSphere(x + 2.2f, bodyBase + 3.4f, z, 0.66f, 0.58f, 0.66f, 5, 10, Color(0xFF94A3B8))

        // Tall spinning farm windmill next to the barn
        val wx = x - 2.6f
        val wy = backHeightAt(wx, z) - 0.35f
        mesh.addTaperedBox(wx, wy, z, 0.72f, 0.72f, 0.28f, 0.28f, 4.4f, color = Color(0xFFCBD5E1))
        animatedAnchors.add(AnimatedPropAnchor(wx, wy + 4.3f, z + 0.24f, type = 0))

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.10f, z + 0.45f, 5.2f, 3.3f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.5f, (groundPeak - floorY) + 0.3f, 2.6f, Color(0xFF475569))
        mesh.addBox(x, bodyBase + 0.9f, z, 3.1f, 1.8f, 2.2f, Color(0xFF6D4C41))
        mesh.addTaperedBox(x, bodyBase + 1.8f, z, 3.6f, 2.6f, 0.25f, 2.6f, 1.55f, color = Color(0xFF1E3A2F))
        mesh.addBox(x - 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, Color(0xFFFFB74D), 0.85f)
        mesh.addBox(x + 0.65f, bodyBase + 0.95f, z + 1.12f, 0.55f, 0.55f, 0.08f, Color(0xFFFFB74D), 0.85f)
        mesh.addBox(x, bodyBase + 0.65f, z + 1.12f, 0.52f, 1.1f, 0.10f, Color(0xFF3E2723))

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.10f, z + 0.4f, 3.9f, 2.9f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.8f, (groundPeak - floorY) + 0.3f, 2.6f, Color(0xFF7C2D12))
        mesh.addBox(x, bodyBase + 1.0f, z, 3.4f, 2.0f, 2.3f, Color(0xFFE7B88A))
        mesh.addBox(x, bodyBase + 2.08f, z, 3.7f, 0.22f, 2.6f, Color(0xFF9A3412))
        mesh.addBox(x, bodyBase + 1.45f, z + 1.45f, 3.2f, 0.10f, 0.75f, Color(0xFF78350F))
        mesh.addBox(x - 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, Color(0xFFFFCC80), 0.75f)
        mesh.addBox(x + 0.8f, bodyBase + 0.95f, z + 1.17f, 0.60f, 0.55f, 0.08f, Color(0xFFFFCC80), 0.75f)

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.10f, z + 0.45f, 4.1f, 3.0f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, Color(0xFF334155))
        mesh.addTaperedBox(x, bodyBase, z, 3.5f, 2.4f, 2.8f, 2.0f, 1.85f, color = Color(0xFFF8FAFC))
        mesh.addBox(x, bodyBase + 1.55f, z, 3.1f, 0.26f, 2.15f, Color(0xFFFF6B1A))
        mesh.addBox(x - 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, Color(0xFF00E5FF), 0.85f)
        mesh.addBox(x + 0.75f, bodyBase + 0.95f, z + 1.12f, 0.62f, 0.45f, 0.10f, Color(0xFF00E5FF), 0.85f)

        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.10f, z + 0.4f, 4.2f, 3.0f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 3.9f, (groundPeak - floorY) + 0.3f, 2.7f, Color(0xFF1F1619))
        mesh.addTaperedBox(x, bodyBase, z, 3.6f, 2.5f, 2.8f, 2.0f, 1.75f, color = Color(0xFF334155))
        mesh.addBox(x, bodyBase + 0.95f, z + 1.16f, 1.8f, 0.24f, 0.12f, Color(0xFFFF5400), 0.92f)
        addDropShadow(shadowMesh, x - 0.4f, groundPeak - 0.10f, z + 0.4f, 4.1f, 2.9f)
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

        mesh.addBox(x, (floorY + groundPeak) * 0.5f, z, 4.1f, (groundPeak - floorY) + 0.3f, 2.9f, Color(0xFF334155))
        mesh.addSphere(x, bodyBase + 0.15f, z, 1.65f, 1.35f, 1.35f, 6, 12, Color(0xFFE2E8F0))
        mesh.addBox(x, bodyBase + 0.55f, z + 1.35f, 0.72f, 0.88f, 0.35f, Color(0xFF00E5FF), 0.85f)
        addDropShadow(shadowMesh, x - 0.5f, groundPeak - 0.10f, z + 0.4f, 4.4f, 3.1f)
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
}
