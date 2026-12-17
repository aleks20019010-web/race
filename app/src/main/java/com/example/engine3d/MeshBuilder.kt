package com.example.engine3d

import android.opengl.GLES20
import androidx.compose.ui.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout:
 * [x, y, z, nx, ny, nz, r, g, b, emissive] -> 10 floats (40 bytes) per vertex.
 */
class MeshBuffer {
    private var data = FloatArray(1024 * 10)
    private var floatCount = 0
    private var vertexCount = 0

    private var nativeBuffer: FloatBuffer? = null
    private var dirty = true

    fun clear() {
        floatCount = 0
        vertexCount = 0
        dirty = true
    }

    fun isEmpty(): Boolean = vertexCount == 0

    private fun ensureCapacity(extraFloats: Int) {
        val needed = floatCount + extraFloats
        if (needed > data.size) {
            var newCap = data.size * 2
            while (newCap < needed) newCap *= 2
            data = data.copyOf(newCap)
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        ensureCapacity(10)
        val i = floatCount
        data[i] = x
        data[i + 1] = y
        data[i + 2] = z
        data[i + 3] = nx
        data[i + 4] = ny
        data[i + 5] = nz
        data[i + 6] = r
        data[i + 7] = g
        data[i + 8] = b
        data[i + 9] = emissive
        floatCount += 10
        vertexCount++
        dirty = true
    }

    fun addTriangle(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        color: Color,
        emissive: Float = 0f
    ) {
        val ux = bx - ax
        val uy = by - ay
        val uz = bz - az
        val vx = cx - ax
        val vy = cy - ay
        val vz = cz - az
        val (nx, ny, nz) = normalize3(
            uy * vz - uz * vy,
            uz * vx - ux * vz,
            ux * vy - uy * vx
        )
        val r = color.red
        val g = color.green
        val b = color.blue
        addVertex(ax, ay, az, nx, ny, nz, r, g, b, emissive)
        addVertex(bx, by, bz, nx, ny, nz, r, g, b, emissive)
        addVertex(cx, cy, cz, nx, ny, nz, r, g, b, emissive)
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        color: Color,
        emissive: Float = 0f
    ) {
        addTriangle(ax, ay, az, bx, by, bz, cx, cy, cz, color, emissive)
        addTriangle(ax, ay, az, cx, cy, cz, dx, dy, dz, color, emissive)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Color,
        emissive: Float = 0f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color, emissive)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, color, emissive)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, color, emissive)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color, emissive)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, color, emissive)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color, emissive)
    }

    /**
     * Sculpted tapered box (ideal for angled hoods, cabins, fenders, spoilers, rock mesas).
     */
    fun addTaperedBox(
        cx: Float, bottomY: Float, cz: Float,
        bottomSx: Float, bottomSz: Float,
        topSx: Float, topSz: Float,
        height: Float,
        topOffsetX: Float = 0f,
        color: Color,
        emissive: Float = 0f
    ) {
        val y0 = bottomY
        val y1 = bottomY + height
        val bx0 = cx - bottomSx * 0.5f; val bx1 = cx + bottomSx * 0.5f
        val bz0 = cz - bottomSz * 0.5f; val bz1 = cz + bottomSz * 0.5f
        val tx0 = cx + topOffsetX - topSx * 0.5f; val tx1 = cx + topOffsetX + topSx * 0.5f
        val tz0 = cz - topSz * 0.5f; val tz1 = cz + topSz * 0.5f

        addQuad(bx0, y0, bz1, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz1, color, emissive)
        addQuad(bx1, y0, bz0, bx0, y0, bz0, tx0, y1, tz0, tx1, y1, tz0, color, emissive)
        addQuad(tx0, y1, tz1, tx1, y1, tz1, tx1, y1, tz0, tx0, y1, tz0, color, emissive)
        addQuad(bx0, y0, bz0, bx1, y0, bz0, bx1, y0, bz1, bx0, y0, bz1, color, emissive)
        addQuad(bx1, y0, bz1, bx1, y0, bz0, tx1, y1, tz0, tx1, y1, tz1, color, emissive)
        addQuad(bx0, y0, bz0, bx0, y0, bz1, tx0, y1, tz1, tx0, y1, tz0, color, emissive)
    }

    /**
     * Cylinder along Z axis with smooth curved normals (ideal for 3D wheels, discs & coins).
     */
    fun addCylinderZ(
        cx: Float, cy: Float, cz: Float,
        radius: Float,
        depth: Float,
        segments: Int,
        sideColor: Color,
        capColor: Color,
        emissive: Float = 0f
    ) {
        val hz = depth * 0.5f
        val zFront = cz + hz
        val zBack = cz - hz
        val sr = sideColor.red; val sg = sideColor.green; val sb = sideColor.blue

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val nx0 = cos(a0); val ny0 = sin(a0)
            val nx1 = cos(a1); val ny1 = sin(a1)
            val x0 = cx + nx0 * radius; val y0 = cy + ny0 * radius
            val x1 = cx + nx1 * radius; val y1 = cy + ny1 * radius

            // Smooth shaded cylinder wall
            addVertex(x0, y0, zBack, nx0, ny0, 0f, sr, sg, sb, emissive)
            addVertex(x0, y0, zFront, nx0, ny0, 0f, sr, sg, sb, emissive)
            addVertex(x1, y1, zFront, nx1, ny1, 0f, sr, sg, sb, emissive)

            addVertex(x0, y0, zBack, nx0, ny0, 0f, sr, sg, sb, emissive)
            addVertex(x1, y1, zFront, nx1, ny1, 0f, sr, sg, sb, emissive)
            addVertex(x1, y1, zBack, nx1, ny1, 0f, sr, sg, sb, emissive)

            // Front & back caps
            addTriangle(cx, cy, zFront, x0, y0, zFront, x1, y1, zFront, capColor, emissive)
            addTriangle(cx, cy, zBack, x1, y1, zBack, x0, y0, zBack, capColor, emissive)
        }
    }

    /**
     * Vertical Cylinder along Y axis (exhaust stacks, tree trunks, coilovers, columns, fuel tanks).
     */
    fun addCylinderY(
        cx: Float, bottomY: Float, cz: Float,
        radiusBottom: Float,
        radiusTop: Float,
        height: Float,
        segments: Int,
        sideColor: Color,
        capColor: Color = sideColor,
        emissive: Float = 0f
    ) {
        val topY = bottomY + height
        val sr = sideColor.red; val sg = sideColor.green; val sb = sideColor.blue
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop

            addVertex(bx1, bottomY, bz1, c1, 0.1f, s1, sr, sg, sb, emissive)
            addVertex(bx0, bottomY, bz0, c0, 0.1f, s0, sr, sg, sb, emissive)
            addVertex(tx0, topY, tz0, c0, 0.1f, s0, sr, sg, sb, emissive)

            addVertex(bx1, bottomY, bz1, c1, 0.1f, s1, sr, sg, sb, emissive)
            addVertex(tx0, topY, tz0, c0, 0.1f, s0, sr, sg, sb, emissive)
            addVertex(tx1, topY, tz1, c1, 0.1f, s1, sr, sg, sb, emissive)

            addTriangle(cx, topY, cz, tx1, topY, tz1, tx0, topY, tz0, capColor, emissive)
        }
    }

    /**
     * Smooth 3D ellipsoid/sphere (helmets, domes, boulders, leafy canopies, clouds, celestial globes).
     */
    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int,
        slices: Int,
        color: Color,
        emissive: Float = 0f
    ) {
        val r = color.red; val g = color.green; val b = color.blue
        for (i in 0 until stacks) {
            val phi0 = (-0.5f + i.toFloat() / stacks) * PI.toFloat()
            val phi1 = (-0.5f + (i + 1).toFloat() / stacks) * PI.toFloat()
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)

            for (j in 0 until slices) {
                val th0 = (j.toFloat() / slices) * 2f * PI.toFloat()
                val th1 = ((j + 1).toFloat() / slices) * 2f * PI.toFloat()
                val ct0 = cos(th0); val st0 = sin(th0)
                val ct1 = cos(th1); val st1 = sin(th1)

                val nx00 = cp0 * ct0; val ny00 = sp0; val nz00 = cp0 * st0
                val nx10 = cp0 * ct1; val ny10 = sp0; val nz10 = cp0 * st1
                val nx11 = cp1 * ct1; val ny11 = sp1; val nz11 = cp1 * st1
                val nx01 = cp1 * ct0; val ny01 = sp1; val nz01 = cp1 * st0

                val x00 = cx + nx00 * rx; val y00 = cy + ny00 * ry; val z00 = cz + nz00 * rz
                val x10 = cx + nx10 * rx; val y10 = cy + ny10 * ry; val z10 = cz + nz10 * rz
                val x11 = cx + nx11 * rx; val y11 = cy + ny11 * ry; val z11 = cz + nz11 * rz
                val x01 = cx + nx01 * rx; val y01 = cy + ny01 * ry; val z01 = cz + nz01 * rz

                addVertex(x00, y00, z00, nx00, ny00, nz00, r, g, b, emissive)
                addVertex(x10, y10, z10, nx10, ny10, nz10, r, g, b, emissive)
                addVertex(x11, y11, z11, nx11, ny11, nz11, r, g, b, emissive)

                addVertex(x00, y00, z00, nx00, ny00, nz00, r, g, b, emissive)
                addVertex(x11, y11, z11, nx11, ny11, nz11, r, g, b, emissive)
                addVertex(x01, y01, z01, nx01, ny01, nz01, r, g, b, emissive)
            }
        }
    }

    /**
     * Torus ring in X-Z plane (craters, turntable neon halo rings).
     */
    fun addRingY(
        cx: Float, cy: Float, cz: Float,
        majorRadius: Float,
        minorRadius: Float,
        segments: Int,
        color: Color,
        emissive: Float = 0f
    ) {
        val sides = 6
        val r = color.red; val g = color.green; val b = color.blue
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val ca0 = cos(a0); val sa0 = sin(a0)
            val ca1 = cos(a1); val sa1 = sin(a1)
            for (j in 0 until sides) {
                val b0 = (j.toFloat() / sides) * 2f * PI.toFloat()
                val b1 = ((j + 1).toFloat() / sides) * 2f * PI.toFloat()
                val cb0 = cos(b0); val sb0 = sin(b0)
                val cb1 = cos(b1); val sb1 = sin(b1)

                fun pt(ca: Float, sa: Float, cb: Float, sb: Float): FloatArray {
                    val rr = majorRadius + cb * minorRadius
                    return floatArrayOf(cx + ca * rr, cy + sb * minorRadius, cz + sa * rr, ca * cb, sb, sa * cb)
                }
                val p00 = pt(ca0, sa0, cb0, sb0)
                val p10 = pt(ca1, sa1, cb0, sb0)
                val p11 = pt(ca1, sa1, cb1, sb1)
                val p01 = pt(ca0, sa0, cb1, sb1)

                addVertex(p00[0], p00[1], p00[2], p00[3], p00[4], p00[5], r, g, b, emissive)
                addVertex(p10[0], p10[1], p10[2], p10[3], p10[4], p10[5], r, g, b, emissive)
                addVertex(p11[0], p11[1], p11[2], p11[3], p11[4], p11[5], r, g, b, emissive)

                addVertex(p00[0], p00[1], p00[2], p00[3], p00[4], p00[5], r, g, b, emissive)
                addVertex(p11[0], p11[1], p11[2], p11[3], p11[4], p11[5], r, g, b, emissive)
                addVertex(p01[0], p01[1], p01[2], p01[3], p01[4], p01[5], r, g, b, emissive)
            }
        }
    }

    /**
     * Cone / Pyramid along +Y axis (trees, spikes, fuel beacons).
     */
    fun addConeY(
        cx: Float, baseY: Float, cz: Float,
        radius: Float,
        height: Float,
        segments: Int,
        color: Color,
        emissive: Float = 0f
    ) {
        val tipY = baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val x0 = cx + cos(a0) * radius
            val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val z1 = cz + sin(a1) * radius
            addTriangle(x1, baseY, z1, x0, baseY, z0, cx, tipY, cz, color, emissive)
        }
    }

    fun addBeam(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        thickness: Float,
        color: Color,
        emissive: Float = 0f
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val px = -dy / len * (thickness * 0.5f)
        val py = dx / len * (thickness * 0.5f)
        val hz = thickness * 0.5f

        addQuad(x0 - px, y0 - py, z0 + hz, x1 - px, y1 - py, z1 + hz, x1 + px, y1 + py, z1 + hz, x0 + px, y0 + py, z0 + hz, color, emissive)
        addQuad(x1 - px, y1 - py, z1 - hz, x0 - px, y0 - py, z0 - hz, x0 + px, y0 + py, z0 - hz, x1 + px, y1 + py, z1 - hz, color, emissive)
        addQuad(x0 + px, y0 + py, z0 + hz, x1 + px, y1 + py, z1 + hz, x1 + px, y1 + py, z1 - hz, x0 + px, y0 + py, z0 - hz, color, emissive)
        addQuad(x0 - px, y0 - py, z0 - hz, x1 - px, y1 - py, z1 - hz, x1 - px, y1 - py, z1 + hz, x0 - px, y0 - py, z0 + hz, color, emissive)
    }

    fun draw(shader: ShaderProgram) {
        if (vertexCount == 0) return
        if (dirty || nativeBuffer == null || nativeBuffer!!.capacity() < floatCount) {
            if (nativeBuffer == null || nativeBuffer!!.capacity() < floatCount) {
                val cap = (floatCount * 1.25f).toInt().coerceAtLeast(1024)
                nativeBuffer = ByteBuffer.allocateDirect(cap * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
            }
            val buf = nativeBuffer!!
            buf.clear()
            buf.put(data, 0, floatCount)
            buf.position(0)
            dirty = false
        }

        val buf = nativeBuffer!!
        val stride = 10 * 4

        buf.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(9)
        GLES20.glEnableVertexAttribArray(shader.aEmissive)
        GLES20.glVertexAttribPointer(shader.aEmissive, 1, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}
