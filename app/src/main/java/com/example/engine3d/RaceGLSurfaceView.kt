package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CustomBuild
import com.example.data.TrackType
import com.example.game.PhysicsEngine
import com.example.game.RaceHudSnapshot
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin

class RaceEngineController(
    val build: CustomBuild,
    val trackType: TrackType,
    val bestDistance: Long,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit
) {
    @Volatile var gasPressed: Boolean = false
    @Volatile var brakePressed: Boolean = false
    @Volatile var nitroPressed: Boolean = false
    @Volatile var paused: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())
    internal val renderer = RaceGLRenderer(
        build = build,
        trackType = trackType,
        bestDistance = bestDistance,
        controller = this,
        mainHandler = mainHandler,
        onHudUpdate = onHudUpdate
    )

    fun initialSnapshot(): RaceHudSnapshot = RaceHudSnapshot(
        summitTargetMeters = trackType.summitDistanceMeters
    )
}

@Composable
fun RaceGLSurfaceView(
    controller: RaceEngineController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glView = remember(controller) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(controller.renderer)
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
        modifier = modifier
    )
}

internal class RaceGLRenderer(
    private val build: CustomBuild,
    private val trackType: TrackType,
    private val bestDistance: Long,
    private val controller: RaceEngineController,
    private val mainHandler: Handler,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val engine = PhysicsEngine(build, trackType)
    private val matrix = MatrixStack()
    private var shader: ShaderProgram? = null
    private var vehicleModel: Vehicle3DModel? = null

    private val skyMesh = MeshBuffer()
    private val mountainMesh = MeshBuffer()
    private val trackMesh = MeshBuffer()
    private val goldCoinMesh = MeshBuffer()
    private val cyanCoinMesh = MeshBuffer()
    private val fuelMesh = MeshBuffer()
    private val particleMesh = MeshBuffer()

    private var builtTrackCenterX = Float.NaN
    private var builtMtCenterX = Float.NaN
    private var lastFrameNanos = 0L
    private var startNanos = 0L
    private var lastHudPostNanos = 0L
    private var lastPostedEndReason: String? = null
    private var lastPostedPaused: Boolean = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        shader = ShaderProgram()
        vehicleModel = Vehicle3DModel(build)

        WorldMesh3D.buildSkyBackdrop(skyMesh, trackType)
        WorldMesh3D.buildCoinMesh(goldCoinMesh, Color(0xFFFFC82C))
        WorldMesh3D.buildCoinMesh(cyanCoinMesh, Color(0xFF00E5FF))
        WorldMesh3D.buildFuelCanMesh(fuelMesh)

        builtTrackCenterX = Float.NaN
        builtMtCenterX = Float.NaN
        lastFrameNanos = System.nanoTime()
        startNanos = lastFrameNanos
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        matrix.setPerspective(46f, aspect, 0.4f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
        lastFrameNanos = now
        val elapsedSec = ((now - startNanos) / 1_000_000_000f)

        // Step physics synchronized with the 3D render frame
        engine.gasPressed = controller.gasPressed
        engine.brakePressed = controller.brakePressed
        engine.nitroPressed = controller.nitroPressed
        engine.paused = controller.paused
        engine.stepFrame(dt)

        val hudSnap = engine.snapshotHud()
        val importantChange = hudSnap.endReason != lastPostedEndReason || hudSnap.isPaused != lastPostedPaused
        if (importantChange || now - lastHudPostNanos >= 28_000_000L) {
            lastHudPostNanos = now
            lastPostedEndReason = hudSnap.endReason
            lastPostedPaused = hudSnap.isPaused
            mainHandler.post { onHudUpdate(hudSnap) }
        }

        // Rebuild sliding terrain / mountain chunks only when camera advances
        if (builtTrackCenterX.isNaN() || abs(engine.camX - builtTrackCenterX) > 14f) {
            builtTrackCenterX = engine.camX
            WorldMesh3D.buildTrackChunk(
                mesh = trackMesh,
                terrain = engine.terrain,
                trackType = trackType,
                fromX = builtTrackCenterX - 32f,
                toX = builtTrackCenterX + 74f,
                bestDistance = bestDistance
            )
        }
        val mtCenter = engine.camX * 0.28f
        if (builtMtCenterX.isNaN() || abs(mtCenter - builtMtCenterX) > 36f) {
            builtMtCenterX = mtCenter
            WorldMesh3D.buildParallaxMountains(
                mesh = mountainMesh,
                trackType = trackType,
                fromX = builtMtCenterX - 95f,
                toX = builtMtCenterX + 145f
            )
        }

        val fog = trackType.skyBottom
        GLES20.glClearColor(fog.red, fog.green, fog.blue, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val prog = shader ?: return
        val vModel = vehicleModel ?: return
        prog.use()

        // Dynamic 3D chase camera with subtle look-ahead
        val shake = if (engine.crashed) sin(elapsedSec * 45f) * 0.14f else 0f
        val eyeX = engine.camX - 1.75f + shake
        val eyeY = engine.camY + 2.35f + shake
        val eyeZ = (11.2f / engine.camZoom).coerceIn(9.8f, 15.8f)
        val lookX = engine.camX + 2.9f
        val lookY = engine.camY + 0.35f

        matrix.setLookAt(eyeX, eyeY, eyeZ, lookX, lookY, 0f)

        val fogDensity = when (trackType) {
            TrackType.MOON -> 0.0038f
            TrackType.VOLCANO -> 0.0110f
            TrackType.FOREST -> 0.0098f
            else -> 0.0080f
        }
        GLES20.glUniform3f(prog.uLightDir, 0.48f, 0.86f, 0.56f)
        GLES20.glUniform3f(prog.uCameraPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(prog.uFogColor, fog.red, fog.green, fog.blue)
        GLES20.glUniform1f(prog.uFogDensity, fogDensity)
        when (trackType) {
            TrackType.CANYON -> {
                GLES20.glUniform3f(prog.uAmbientTop, 1.0f, 0.86f, 0.72f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.42f, 0.24f, 0.22f)
            }
            TrackType.VOLCANO -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.88f, 0.58f, 0.52f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.55f, 0.22f, 0.12f)
            }
            TrackType.ARCTIC -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.82f, 0.96f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.30f, 0.44f, 0.58f)
            }
            TrackType.MOON -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.88f, 0.92f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.20f, 0.24f, 0.35f)
            }
            else -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.92f, 0.96f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.30f, 0.34f, 0.40f)
            }
        }

        // 1. Sky Backdrop (depth mask disabled so mountains/track always draw in front cleanly)
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, lookX, lookY, 0f)
        uploadAndDraw(prog, skyMesh)
        GLES20.glDepthMask(true)

        // 2. Parallax 3D Mountain Ridges anchored cleanly to horizon altitude
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, engine.camX * 0.72f, engine.camY * 0.86f - 1.5f, 0f)
        uploadAndDraw(prog, mountainMesh)

        // 3. 3D Extruded Track, Cliff Wall, Props, & 500m Checkpoints
        Matrix.setIdentityM(matrix.model, 0)
        uploadAndDraw(prog, trackMesh)

        // 4. 3D Spinning Coins & Fuel Cans
        val minVisX = engine.camX - 24f
        val maxVisX = engine.camX + 54f
        val coinSpinDeg = elapsedSec * 150f
        for (coin in engine.coins) {
            if (!coin.collected && coin.x in minVisX..maxVisX) {
                val bob = sin(elapsedSec * 3.5f + coin.id) * 0.12f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, coin.x, coin.y + bob, 0f)
                Matrix.rotateM(matrix.model, 0, coinSpinDeg + coin.id * 22f, 0f, 1f, 0f)
                uploadAndDraw(prog, if (coin.value >= 100L) cyanCoinMesh else goldCoinMesh)
            }
        }
        for (fuel in engine.fuels) {
            if (!fuel.collected && fuel.x in minVisX..maxVisX) {
                val bob = sin(elapsedSec * 3f + fuel.id) * 0.14f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, fuel.x, fuel.y + bob, 0f)
                Matrix.rotateM(matrix.model, 0, sin(elapsedSec * 2f) * 14f, 0f, 1f, 0f)
                uploadAndDraw(prog, fuelMesh)
            }
        }

        // 5. Batched 3D Particles
        if (engine.particles.isNotEmpty()) {
            particleMesh.clear()
            for (p in engine.particles) {
                val lifeFrac = (p.life / p.maxLife).coerceIn(0.15f, 1f)
                val sz = p.radius * 1.6f * lifeFrac
                particleMesh.addBox(p.x, p.y, 0f, sz, sz, sz, p.color, emissive = 0.65f)
            }
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, particleMesh)
        }

        // 6. Player's Custom 3D Vehicle + Dynamic Ground Contact Shadow
        vModel.draw(
            shader = prog,
            matrix = matrix,
            chassisX = engine.x,
            chassisY = engine.y,
            angleRad = engine.angle,
            rearWheelX = engine.rearWheelX,
            rearWheelY = engine.rearWheelY,
            frontWheelX = engine.frontWheelX,
            frontWheelY = engine.frontWheelY,
            wheelRotationRad = engine.wheelRotation,
            isNitroActive = hudSnap.isNitroActive,
            timeSec = elapsedSec,
            groundYUnderVehicle = engine.terrain.heightAt(engine.x)
        )
    }

    private fun uploadAndDraw(prog: ShaderProgram, mesh: MeshBuffer) {
        if (mesh.isEmpty()) return
        val mvp = matrix.computeMvp()
        GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
        mesh.draw(prog)
    }
}
