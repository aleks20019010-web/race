package com.example.engine3d

import android.opengl.Matrix
import kotlin.math.sqrt

class MatrixStack {
    val model = FloatArray(16)
    val view = FloatArray(16)
    val projection = FloatArray(16)
    val mv = FloatArray(16)
    val mvp = FloatArray(16)
    val normalMat = FloatArray(16)

    init {
        Matrix.setIdentityM(model, 0)
        Matrix.setIdentityM(view, 0)
        Matrix.setIdentityM(projection, 0)
    }

    fun setPerspective(fovDeg: Float, aspect: Float, near: Float, far: Float) {
        Matrix.perspectiveM(projection, 0, fovDeg, aspect.coerceAtLeast(0.1f), near, far)
    }

    fun setLookAt(
        eyeX: Float, eyeY: Float, eyeZ: Float,
        centerX: Float, centerY: Float, centerZ: Float,
        upX: Float = 0f, upY: Float = 1f, upZ: Float = 0f
    ) {
        Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, centerX, centerY, centerZ, upX, upY, upZ)
    }

    fun computeMvp(): FloatArray {
        Matrix.multiplyMM(mv, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mv, 0)
        return mvp
    }
}

fun normalize3(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
    val len = sqrt(x * x + y * y + z * z).coerceAtLeast(0.00001f)
    return Triple(x / len, y / len, z / len)
}
