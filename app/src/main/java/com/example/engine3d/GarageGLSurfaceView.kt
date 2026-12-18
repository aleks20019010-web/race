package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.SuspensionKit
import com.example.data.TrackType
import com.example.data.WheelType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Garage3DShowcase(
    build: CustomBuild,
    trackType: TrackType,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { GarageTurntableRenderer() }
    val currentBuild by rememberUpdatedState(build)
    val currentTrack by rememberUpdatedState(trackType)

    renderer.updateTarget(currentBuild, currentTrack)

    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        update = {
            renderer.updateTarget(build, trackType)
        },
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                renderer.addOrbitDelta(dragAmount.x * 0.45f, dragAmount.y * 0.25f)
            }
        }
    )
}

private class GarageTurntableRenderer : GLSurfaceView.Renderer {
    private val matrix = MatrixStack()
    private var shader: ShaderProgram? = null

    @Volatile private var pendingBuild: CustomBuild = CustomBuild()
    @Volatile private var pendingTrack: TrackType = TrackType.COUNTRYSIDE
    @Volatile private var userYawDeg: Float = -34f
    @Volatile private var userPitchDeg: Float = 15f
    @Volatile private var lastDragNanos: Long = 0L

    private var activeBuild: CustomBuild? = null
    private var activeTrack: TrackType? = null
    private var vehicleModel: Vehicle3DModel? = null
    private val stageMesh = MeshBuffer()
    private val backdropMesh = MeshBuffer()
    private var startNanos = System.nanoTime()

    fun updateTarget(build: CustomBuild, track: TrackType) {
        pendingBuild = build
        pendingTrack = track
    }

    fun addOrbitDelta(dxDeg: Float, dyDeg: Float) {
        userYawDeg += dxDeg
        userPitchDeg = (userPitchDeg + dyDeg).coerceIn(6f, 44f)
        lastDragNanos = System.nanoTime()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        shader = ShaderProgram()
        activeBuild = null
        activeTrack = null
        startNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        matrix.setPerspective(42f, aspect, 0.3f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val targetBuild = pendingBuild
        val targetTrack = pendingTrack

        if (targetBuild != activeBuild) {
            activeBuild = targetBuild
            vehicleModel = Vehicle3DModel(targetBuild)
        }
        if (targetTrack != activeTrack) {
            activeTrack = targetTrack
            rebuildStageMesh(targetTrack)
            WorldMesh3D.buildSkyBackdrop(backdropMesh, targetTrack)
        }

        val now = System.nanoTime()
        val elapsedSec = ((now - startNanos) / 1_000_000_000f)

        if (now - lastDragNanos > 1_600_000_000L) {
            userYawDeg += 0.35f
        }

        val sky = targetTrack.skyBottom
        GLES20.glClearColor(sky.red, sky.green, sky.blue, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val prog = shader ?: return
        val model = vehicleModel ?: return
        prog.use(elapsedSec)

        val chassis = ChassisType.fromId(targetBuild.chassisId)
        val yawRad = Math.toRadians(userYawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(userPitchDeg.toDouble()).toFloat()
        val dist = when (chassis) {
            ChassisType.BUS -> 6.80f
            ChassisType.PLANE, ChassisType.HELI -> 6.10f
            else -> 5.35f
        }
        val camX = cos(pitchRad) * sin(yawRad) * dist
        val camY = 0.72f + sin(pitchRad) * dist
        val camZ = cos(pitchRad) * cos(yawRad) * dist

        matrix.setLookAt(camX, camY, camZ, 0f, 0.65f, 0f)

        GLES20.glUniform3f(prog.uLightDir, 0.52f, 0.86f, 0.58f)
        GLES20.glUniform3f(prog.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(prog.uFogColor, sky.red, sky.green, sky.blue)
        GLES20.glUniform1f(prog.uFogDensity, 0.015f)
        GLES20.glUniform3f(prog.uAmbientTop, 0.92f, 0.95f, 1.0f)
        GLES20.glUniform3f(prog.uAmbientBottom, 0.32f, 0.35f, 0.44f)

        // 1. Sky backdrop aligned behind camera view direction
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.rotateM(matrix.model, 0, userYawDeg, 0f, 1f, 0f)
        val skyMvp = matrix.computeMvp()
        GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, skyMvp, 0)
        GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
        backdropMesh.draw(prog)
        GLES20.glDepthMask(true)

        // 2. Sculpted Biome Turntable Diorama Stage
        Matrix.setIdentityM(matrix.model, 0)
        val stageMvp = matrix.computeMvp()
        GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, stageMvp, 0)
        GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
        stageMesh.draw(prog)

        // 3. 3D Custom Vehicle with contact shadow on turntable
        val wheel = WheelType.fromId(targetBuild.wheelId)
        val susp = SuspensionKit.fromId(targetBuild.suspensionKitId)

        val bob = sin(elapsedSec * 2.6f) * 0.025f
        val halfWB = chassis.wheelBase * 0.5f
        val wheelY = wheel.radiusMeters
        val chassisY = wheelY + susp.travelMeters * 0.76f + bob

        model.draw(
            shader = prog,
            matrix = matrix,
            chassisX = 0f,
            chassisY = chassisY,
            angleRad = sin(elapsedSec * 2.6f) * 0.015f,
            rearWheelX = -halfWB,
            rearWheelY = wheelY,
            frontWheelX = halfWB,
            frontWheelY = wheelY,
            wheelRotationRad = elapsedSec * 1.4f,
            isNitroActive = false,
            timeSec = elapsedSec,
            groundYUnderVehicle = 0f,
            speedMs = 0f,
            headlightAlpha = 0.16f
        )
    }

    private fun rebuildStageMesh(track: TrackType) {
        stageMesh.clear()
        val segments = 32
        val radius = 2.75f
        val innerRadius = 2.46f
        val topColor = track.groundCap
        val sideColor = track.groundFill
        val neonRing = Color(0xFF00E5FF)

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * Math.PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * Math.PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            // Dark asphalt inner pad
            stageMesh.addTriangle(
                0f, 0f, 0f,
                c1 * innerRadius, 0f, s1 * innerRadius,
                c0 * innerRadius, 0f, s0 * innerRadius,
                Color(0xFF1A2233)
            )
            // Outer biome terrain ring
            stageMesh.addQuad(
                c0 * innerRadius, 0.01f, s0 * innerRadius,
                c1 * innerRadius, 0.01f, s1 * innerRadius,
                c1 * radius, 0.01f, s1 * radius,
                c0 * radius, 0.01f, s0 * radius,
                topColor
            )
            // Glowing neon bevel rim
            stageMesh.addQuad(
                c0 * radius, 0.01f, s0 * radius,
                c1 * radius, 0.01f, s1 * radius,
                c1 * (radius + 0.07f), -0.06f, s1 * (radius + 0.07f),
                c0 * (radius + 0.07f), -0.06f, s0 * (radius + 0.07f),
                neonRing,
                emissive = 0.78f
            )
            // Stratified base skirt
            stageMesh.addQuad(
                c0 * (radius + 0.07f), -0.06f, s0 * (radius + 0.07f),
                c1 * (radius + 0.07f), -0.06f, s1 * (radius + 0.07f),
                c1 * (radius + 0.16f), -0.48f, s1 * (radius + 0.16f),
                c0 * (radius + 0.16f), -0.48f, s0 * (radius + 0.16f),
                sideColor
            )
        }

        // Solid surrounding biome ground floor underneath the turntable (prevents floating stage)
        val groundY = -0.48f
        val groundOuter = 36f
        val outerColor = Color(
            red = (sideColor.red * 0.72f).coerceIn(0f, 1f),
            green = (sideColor.green * 0.72f).coerceIn(0f, 1f),
            blue = (sideColor.blue * 0.72f).coerceIn(0f, 1f)
        )
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * Math.PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * Math.PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            stageMesh.addQuad(
                c0 * (radius + 0.16f), groundY, s0 * (radius + 0.16f),
                c1 * (radius + 0.16f), groundY, s1 * (radius + 0.16f),
                c1 * groundOuter, groundY, s1 * groundOuter,
                c0 * groundOuter, groundY, s0 * groundOuter,
                outerColor
            )
        }
        val mtSegments = 64
        for (i in 0 until mtSegments) {
            val a0 = (i.toFloat() / mtSegments) * (2f * Math.PI.toFloat())
            val a1 = ((i + 1).toFloat() / mtSegments) * (2f * Math.PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val rMt = 26f
            val h0 = 2.7f + sin(a0 * 5f) * 1.45f + cos(a0 * 3f) * 0.65f
            val h1 = 2.7f + sin(a1 * 5f) * 1.45f + cos(a1 * 3f) * 0.65f
            val peakCol = androidx.compose.ui.graphics.lerp(track.hillBack, Color.White, 0.14f)
            val baseCol = androidx.compose.ui.graphics.lerp(track.hillBack, Color(0xFF0F172A), 0.25f)
            stageMesh.addVertex(c0 * rMt, groundY, s0 * rMt, -c0, 0.25f, -s0, baseCol.red, baseCol.green, baseCol.blue, 0.10f)
            stageMesh.addVertex(c1 * rMt, groundY, s1 * rMt, -c1, 0.25f, -s1, baseCol.red, baseCol.green, baseCol.blue, 0.10f)
            stageMesh.addVertex(c1 * rMt, h1, s1 * rMt, -c1, 0.45f, -s1, peakCol.red, peakCol.green, peakCol.blue, 0.14f)

            stageMesh.addVertex(c0 * rMt, groundY, s0 * rMt, -c0, 0.25f, -s0, baseCol.red, baseCol.green, baseCol.blue, 0.10f)
            stageMesh.addVertex(c1 * rMt, h1, s1 * rMt, -c1, 0.45f, -s1, peakCol.red, peakCol.green, peakCol.blue, 0.14f)
            stageMesh.addVertex(c0 * rMt, h0, s0 * rMt, -c0, 0.45f, -s0, peakCol.red, peakCol.green, peakCol.blue, 0.14f)
        }

        // Subtle racing lane dashes on turntable deck
        for (dx in floatArrayOf(-1.5f, -0.5f, 0.5f, 1.5f)) {
            stageMesh.addRoundedBox(dx, 0.012f, 0f, 0.52f, 0.014f, 0.14f, 0.02f, Color(0xFF475569))
        }

        // Biome signature props perched solidly on the outer turntable ring
        when (track) {
            TrackType.COUNTRYSIDE -> {
                stageMesh.addCylinderY(-1.85f, -0.05f, -1.65f, 0.12f, 0.08f, 0.90f, 8, Color(0xFF6B4226))
                stageMesh.addOrganicRock(-1.85f, 1.05f, -1.65f, 0.56f, 0.46f, 0.54f, 3, 5, 8, Color(0xFF38B000))
                stageMesh.addCylinderY(1.85f, -0.02f, -1.55f, 0.06f, 0.05f, 0.56f, 7, Color.White)
            }
            TrackType.FOREST -> {
                stageMesh.addCylinderY(-1.85f, -0.05f, -1.65f, 0.11f, 0.07f, 0.95f, 8, Color(0xFF4A3122))
                stageMesh.addConeY(-1.85f, 0.5f, -1.65f, 0.55f, 1.1f, 10, Color(0xFF266E33))
                stageMesh.addOrganicRock(1.80f, 0.16f, -1.55f, 0.36f, 0.26f, 0.32f, 7, 4, 8, Color(0xFF64748B))
            }
            TrackType.CANYON -> {
                stageMesh.addOrganicRock(-1.85f, 0.42f, -1.65f, 0.48f, 0.52f, 0.42f, 11, 5, 8, Color(0xFFA23E48))
                stageMesh.addCylinderY(1.80f, -0.05f, -1.55f, 0.10f, 0.09f, 1.15f, 9, Color(0xFF2E7D32))
                stageMesh.addSphere(1.80f, 1.10f, -1.55f, 0.09f, 0.09f, 0.09f, 3, 6, Color(0xFF2E7D32))
                stageMesh.addCurvedTube(
                    listOf(
                        Triple(1.85f, 0.58f, -1.55f),
                        Triple(2.04f, 0.65f, -1.55f),
                        Triple(2.08f, 0.92f, -1.55f)
                    ),
                    0.09f,
                    Color(0xFF2E7D32)
                )
            }
            TrackType.ARCTIC -> {
                stageMesh.addConeY(-1.85f, -0.05f, -1.65f, 0.38f, 1.35f, 8, Color(0xFF7DD3FC), 0.35f)
                stageMesh.addConeY(1.85f, -0.05f, -1.55f, 0.30f, 1.00f, 8, Color(0xFFE0F2FE), 0.28f)
            }
            TrackType.VOLCANO -> {
                stageMesh.addConeY(-1.85f, -0.05f, -1.65f, 0.48f, 1.30f, 9, Color(0xFF1F1619))
                stageMesh.addSphere(-1.85f, 1.15f, -1.65f, 0.16f, 0.18f, 0.16f, 4, 7, Color(0xFFFF5400), 0.95f)
            }
            TrackType.MOON -> {
                stageMesh.addRingY(-1.85f, 0.04f, -1.65f, 0.45f, 0.12f, 14, Color(0xFF475569))
                stageMesh.addCylinderY(1.85f, -0.05f, -1.55f, 0.08f, 0.06f, 1.15f, 8, Color(0xFF1E293B))
                stageMesh.addSphere(1.85f, 1.15f, -1.55f, 0.14f, 0.14f, 0.14f, 5, 9, Color(0xFF00E5FF), 0.95f)
            }
        }
    }
}
