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
    private val glossyPadMesh = MeshBuffer()
    private val showroomBeamMesh = MeshBuffer()
    private val showroomMotesMesh = MeshBuffer()
    private val weatherPreviewMesh = MeshBuffer()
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
        GLES20.glUniform1f(prog.uFogDensity, 0.014f)
        when (targetTrack) {
            TrackType.CANYON -> {
                GLES20.glUniform3f(prog.uAmbientTop, 1.0f, 0.84f, 0.68f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.44f, 0.24f, 0.20f)
            }
            TrackType.VOLCANO -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.90f, 0.58f, 0.50f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.54f, 0.20f, 0.12f)
            }
            TrackType.ARCTIC -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.84f, 0.96f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.30f, 0.46f, 0.60f)
            }
            TrackType.MOON -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.86f, 0.92f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.18f, 0.22f, 0.34f)
            }
            else -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.92f, 0.96f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.30f, 0.36f, 0.42f)
            }
        }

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

        // 2b. Glossy Reflective Showroom Turntable Floor Sheen
        if (!glossyPadMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_LIQUID)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.30f)
            Matrix.setIdentityM(matrix.model, 0)
            val padMvp = matrix.computeMvp()
            GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, padMvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
            glossyPadMesh.draw(prog)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
            prog.setMaterialMode(ShaderProgram.MAT_TERRAIN)
        }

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
            isNitroActive = sin(elapsedSec * 1.3f) > 0.25f,
            timeSec = elapsedSec,
            groundYUnderVehicle = 0f,
            speedMs = 0f,
            headlightAlpha = 0.16f,
            lightDirX = 0.52f,
            lightDirY = 0.86f
        )

        // 4. Volumetric Overhead Studio Spotlight Cones & Orbiting Dust Motes
        if (!showroomBeamMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.09f)
            Matrix.setIdentityM(matrix.model, 0)
            val beamMvp = matrix.computeMvp()
            GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, beamMvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
            showroomBeamMesh.draw(prog)

            // Orbiting ambient dust motes catching spotlight beams
            GLES20.glUniform1f(prog.uAlpha, 0.55f)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.rotateM(matrix.model, 0, elapsedSec * 11f, 0f, 1f, 0f)
            Matrix.translateM(matrix.model, 0, 0f, sin(elapsedSec * 1.2f) * 0.14f, 0f)
            val moteMvp = matrix.computeMvp()
            GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, moteMvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
            showroomMotesMesh.draw(prog)

            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
            prog.setMaterialMode(ShaderProgram.MAT_TERRAIN)
        }

        // 5. Live Track-Specific Atmospheric Weather Preview around the Garage Podium
        buildTrackWeatherPreview(targetTrack, elapsedSec)
        if (!weatherPreviewMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.72f)
            Matrix.setIdentityM(matrix.model, 0)
            val weatherMvp = matrix.computeMvp()
            GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, weatherMvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
            weatherPreviewMesh.draw(prog)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
            prog.setMaterialMode(ShaderProgram.MAT_TERRAIN)
        }
    }

    private fun buildTrackWeatherPreview(track: TrackType, elapsedSec: Float) {
        weatherPreviewMesh.clear()
        val span = 8.4f
        val count = 34
        for (i in 0 until count) {
            val sx0 = ((i * 1.93f) % span) - span * 0.5f
            val sz0 = ((i * 2.57f) % span) - span * 0.5f
            val sy0 = (i * 0.67f) % 4.4f
            when (track) {
                TrackType.ARCTIC -> {
                    val x = (((sx0 - elapsedSec * 1.1f + sin(elapsedSec * 1.6f + i) * 0.35f) + span * 0.5f) % span + span) % span - span * 0.5f
                    val y = 0.2f + (((sy0 - elapsedSec * 1.35f) % 4.2f + 4.2f) % 4.2f)
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.048f, 0.048f, 0.048f, 3, 5, Color(0xFFF8FAFC), emissive = 0.90f)
                }
                TrackType.FOREST -> {
                    val x = (((sx0 - elapsedSec * 0.95f) + span * 0.5f) % span + span) % span - span * 0.5f
                    val y = 0.1f + (((sy0 - elapsedSec * 4.8f) % 4.4f + 4.4f) % 4.4f)
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.022f, 0.22f, 0.022f, 3, 5, Color(0xFFBAE6FD), emissive = 0.72f)
                    if (i % 5 == 0) {
                        val fy = 0.7f + sin(elapsedSec * 1.8f + i) * 0.45f
                        weatherPreviewMesh.addSphere(-sx0 * 0.75f, fy, sz0 * 0.75f, 0.045f, 0.045f, 0.045f, 3, 5, Color(0xFFBEF264), emissive = 0.95f)
                    }
                }
                TrackType.CANYON -> {
                    val x = (((sx0 - elapsedSec * 3.8f) + span * 0.5f) % span + span) % span - span * 0.5f
                    val y = 0.3f + (sy0 * 0.72f) + sin(elapsedSec * 2.1f + i) * 0.18f
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.28f, 0.028f, 0.028f, 3, 5, Color(0xFFFDE68A), emissive = 0.55f)
                }
                TrackType.VOLCANO -> {
                    val x = sx0 + sin(elapsedSec * 2.0f + i) * 0.45f
                    val y = 0.15f + (((sy0 + elapsedSec * (1.25f + (i % 3) * 0.35f)) % 4.2f + 4.2f) % 4.2f)
                    val col = if (i % 2 == 0) Color(0xFFFF6D00) else Color(0xFFFFD166)
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.046f, 0.046f, 0.046f, 3, 5, col, emissive = 0.98f)
                }
                TrackType.COUNTRYSIDE -> {
                    val x = (((sx0 - elapsedSec * 0.75f) + span * 0.5f) % span + span) % span - span * 0.5f
                    val y = 0.4f + ((sy0 + sin(elapsedSec * 1.3f + i) * 0.45f + 4.0f) % 4.0f)
                    val col = if (i % 3 == 0) Color(0xFFFEF08A) else Color(0xFFFDE68A)
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.036f, 0.036f, 0.036f, 3, 5, col, emissive = 0.85f)
                }
                TrackType.MOON -> {
                    val y = 0.5f + ((sy0 + sin(elapsedSec * 0.8f + i) * 0.35f + 4.0f) % 4.0f)
                    val col = if (i % 6 == 0) Color(0xFF38BDF8) else Color(0xFFCBD5E1)
                    weatherPreviewMesh.addSphere(sx0, y, sz0, 0.035f, 0.035f, 0.035f, 3, 5, col, emissive = 0.88f)
                }
                TrackType.NEON_CITY -> {
                    val x = (((sx0 - elapsedSec * 2.1f) + span * 0.5f) % span + span) % span - span * 0.5f
                    val y = 0.25f + (((sy0 - elapsedSec * 3.9f) % 4.3f + 4.3f) % 4.3f)
                    val col = if (i % 2 == 0) Color(0xFF00FFFF) else Color(0xFFFF00FF)
                    weatherPreviewMesh.addSphere(x, y, sz0, 0.025f, 0.24f, 0.025f, 3, 5, col, emissive = 0.96f)
                }
            }
        }
    }

    private fun rebuildStageMesh(track: TrackType) {
        stageMesh.clear()
        glossyPadMesh.clear()
        showroomBeamMesh.clear()
        showroomMotesMesh.clear()
        val segments = 32
        val radius = 2.75f
        val innerRadius = 2.46f
        val topColor = track.groundCap
        val sideColor = track.groundFill
        val neonRing = when (track) {
            TrackType.COUNTRYSIDE -> Color(0xFF22C55E)
            TrackType.FOREST -> Color(0xFF10B981)
            TrackType.CANYON -> Color(0xFFF97316)
            TrackType.ARCTIC -> Color(0xFF38BDF8)
            TrackType.VOLCANO -> Color(0xFFEF4444)
            TrackType.NEON_CITY -> Color(0xFF00FFFF)
            TrackType.MOON -> Color(0xFF818CF8)
        }

        // Glossy showroom inner floor overlay & brushed trim ring
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * Math.PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * Math.PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            glossyPadMesh.addTriangle(
                0f, 0.014f, 0f,
                c1 * (innerRadius - 0.04f), 0.014f, s1 * (innerRadius - 0.04f),
                c0 * (innerRadius - 0.04f), 0.014f, s0 * (innerRadius - 0.04f),
                neonRing,
                emissive = 0.24f
            )
        }
        stageMesh.addRingY(0f, 0.018f, 0f, innerRadius - 0.04f, 0.035f, segments, Color(0xFF94A3B8))

        // Volumetric studio spotlight cones converging onto the turntable
        val warmSpot = Color(0xFFFEF3C7)
        val coolSpot = Color(0xFF7DD3FC)
        for (k in 0 until 8) {
            val a0 = (k / 8f) * (2f * Math.PI.toFloat())
            val a1 = ((k + 1) / 8f) * (2f * Math.PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            // Left-front warm key light cone
            showroomBeamMesh.addTriangle(
                1.55f, 4.4f, 1.35f,
                c0 * 1.95f, 0.02f, s0 * 1.65f,
                c1 * 1.95f, 0.02f, s1 * 1.65f,
                warmSpot,
                emissive = 0.90f
            )
            // Right-back cool rim light cone
            showroomBeamMesh.addTriangle(
                -1.75f, 4.1f, -1.25f,
                c0 * 1.85f, 0.02f, s0 * 1.55f,
                c1 * 1.85f, 0.02f, s1 * 1.55f,
                coolSpot,
                emissive = 0.85f
            )
        }

        // Floating dust motes suspended in spotlight air
        for (m in 0 until 26) {
            val angle = m * 0.78f
            val dist = 0.75f + (m % 5) * 0.42f
            val mx = cos(angle) * dist
            val mz = sin(angle) * dist
            val my = 0.45f + ((m * 0.37f) % 2.4f)
            val moteCol = if (m % 2 == 0) Color(0xFFFEF9C3) else Color(0xFFBAE6FD)
            showroomMotesMesh.addSphere(mx, my, mz, 0.024f, 0.024f, 0.024f, 3, 5, moteCol, emissive = 0.95f)
        }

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
                stageMesh.addCurvedTube(
                    listOf(
                        Triple(-7.5f, 4.2f, -11.5f),
                        Triple(0f, 5.8f, -12.0f),
                        Triple(7.5f, 4.4f, -11.2f)
                    ),
                    0.35f,
                    Color(0xFF34D399)
                )
            }
            TrackType.VOLCANO -> {
                stageMesh.addConeY(-1.85f, -0.05f, -1.65f, 0.48f, 1.30f, 9, Color(0xFF1F1619))
                stageMesh.addSphere(-1.85f, 1.15f, -1.65f, 0.16f, 0.18f, 0.16f, 4, 7, Color(0xFFFF5400), 0.95f)
                stageMesh.addRingY(0f, -0.42f, 0f, radius + 0.55f, 0.22f, 24, Color(0xFFFF5400), emissive = 0.85f)
            }
            TrackType.MOON -> {
                stageMesh.addRingY(-1.85f, 0.04f, -1.65f, 0.45f, 0.12f, 14, Color(0xFF475569))
                stageMesh.addCylinderY(1.85f, -0.05f, -1.55f, 0.08f, 0.06f, 1.15f, 8, Color(0xFF1E293B))
                stageMesh.addSphere(1.85f, 1.15f, -1.55f, 0.14f, 0.14f, 0.14f, 5, 9, Color(0xFF00E5FF), 0.95f)
                stageMesh.addSphere(-6.2f, 5.2f, -14.0f, 1.35f, 1.35f, 1.35f, 10, 14, Color(0xFF2563EB), 0.45f)
            }
            TrackType.NEON_CITY -> {
                stageMesh.addRoundedBox(-1.85f, 0.80f, -1.65f, 0.56f, 1.75f, 0.56f, 0.05f, Color(0xFF1E1B4B))
                stageMesh.addRoundedBox(-1.85f, 1.35f, -1.65f, 0.60f, 0.14f, 0.60f, 0.03f, Color(0xFF00FFFF), 0.95f)
                stageMesh.addRoundedBox(1.85f, 0.62f, -1.55f, 0.48f, 1.35f, 0.48f, 0.05f, Color(0xFF240046))
                stageMesh.addRoundedBox(1.85f, 1.05f, -1.55f, 0.52f, 0.12f, 0.52f, 0.03f, Color(0xFFFF00FF), 0.95f)
                stageMesh.addRingY(0f, -0.40f, 0f, radius + 0.58f, 0.14f, 28, Color(0xFFFF00FF), emissive = 0.90f)
                stageMesh.addSphere(0f, 4.4f, -14.0f, 2.2f, 2.2f, 0.6f, 8, 14, Color(0xFFFF007F), 0.90f)
            }
        }
    }
}
