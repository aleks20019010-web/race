package com.example.engine3d

import android.content.Context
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.RaceAudioEngine
import com.example.audio.RaceHapticsEngine
import com.example.data.ChassisType
import com.example.data.CustomBuild
import com.example.data.DailyChallengeSpec
import com.example.data.GadgetModule
import com.example.data.GhostRunRecord
import com.example.data.TrackType
import com.example.game.ObstacleKind
import com.example.game.PhysicsEngine
import com.example.game.PowerUpType
import com.example.game.RaceHudSnapshot
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class CameraMode(
    val label: String,
    val eyeZBase: Float,
    val eyeYOffset: Float,
    val lookAheadX: Float,
    val fovBase: Float
) {
    STANDARD("STD", 11.2f, 2.35f, 2.9f, 46f),
    WIDE("WIDE", 14.6f, 2.95f, 4.4f, 50f),
    CLOSE("CLOSE", 8.6f, 1.85f, 2.1f, 48f);

    fun next(): CameraMode = when (this) {
        STANDARD -> WIDE
        WIDE -> CLOSE
        CLOSE -> STANDARD
    }
}

class RaceEngineController(
    val build: CustomBuild,
    val trackType: TrackType,
    val bestDistance: Long,
    val ghostRecord: GhostRunRecord? = null,
    val dailyChallenge: DailyChallengeSpec? = null,
    val duelMode: Boolean = false,
    context: Context? = null,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit
) {
    @Volatile var gasPressed: Boolean = false
    @Volatile var brakePressed: Boolean = false
    @Volatile var nitroPressed: Boolean = false
    @Volatile var paused: Boolean = false
    @Volatile var audioMuted: Boolean = false
    @Volatile var hapticsEnabled: Boolean = true
    @Volatile var cameraMode: CameraMode = CameraMode.STANDARD

    internal val audioEngine = RaceAudioEngine(ChassisType.fromId(build.chassisId))
    internal val hapticsEngine = context?.let { RaceHapticsEngine(it) }
    private val mainHandler = Handler(Looper.getMainLooper())
    internal val renderer = RaceGLRenderer(
        build = build,
        trackType = trackType,
        bestDistance = bestDistance,
        ghostRecord = ghostRecord,
        dailyChallenge = dailyChallenge,
        duelMode = duelMode,
        controller = this,
        mainHandler = mainHandler,
        onHudUpdate = onHudUpdate
    )

    fun triggerGadget() {
        renderer.triggerGadget()
    }

    fun initialSnapshot(): RaceHudSnapshot = RaceHudSnapshot(
        summitTargetMeters = trackType.summitDistanceMeters,
        dailyTargetMeters = dailyChallenge?.targetMeters ?: 0L,
        dailyModifierLabel = dailyChallenge?.modifier?.label,
        gadgetId = build.gadgetId,
        gadgetReady = GadgetModule.fromId(build.gadgetId) == GadgetModule.THRUSTER_JUMP,
        duelMode = duelMode
    )

    fun snapshotGhostRecord(): GhostRunRecord = renderer.snapshotGhostRecord()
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
    DisposableEffect(lifecycleOwner, glView, controller) {
        controller.audioEngine.start()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glView.onResume()
                    controller.audioEngine.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    glView.onPause()
                    controller.audioEngine.paused = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
            controller.audioEngine.stop()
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
    private val ghostRecord: GhostRunRecord?,
    private val dailyChallenge: DailyChallengeSpec?,
    private val duelMode: Boolean,
    private val controller: RaceEngineController,
    private val mainHandler: Handler,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private val engine = PhysicsEngine(build, trackType, ghostRecord, dailyChallenge, duelMode)
    @Volatile private var pendingGadgetTrigger = false
    private val matrix = MatrixStack()
    private var shader: ShaderProgram? = null
    private var postProcess: PostProcessPipeline? = null
    private var vehicleModel: Vehicle3DModel? = null
    private var ghostVehicleModel: Vehicle3DModel? = null
    private var aiRivalModel: Vehicle3DModel? = null

    fun triggerGadget() {
        pendingGadgetTrigger = true
    }

    fun snapshotGhostRecord(): GhostRunRecord = engine.buildGhostRunRecord()

    private val skyMesh = MeshBuffer()
    private val cloudMesh = MeshBuffer()
    private val birdMesh = MeshBuffer()
    private val mountainMesh = MeshBuffer()
    private val trackMesh = MeshBuffer()
    private val foliageMesh = MeshBuffer()
    private val worldShadowMesh = MeshBuffer()
    private val liquidMesh = MeshBuffer()
    private val animatedAnchors = mutableListOf<AnimatedPropAnchor>()
    private val windmillBladesMesh = MeshBuffer()
    private val radarDishMesh = MeshBuffer()
    private val tireTrackMesh = MeshBuffer()
    private val weatherMesh = MeshBuffer()
    private val nitroStreakMesh = MeshBuffer()
    private val crateMesh = MeshBuffer()
    private val barrelMesh = MeshBuffer()
    private val barricadeMesh = MeshBuffer()
    private val boulderMesh = MeshBuffer()
    private val tireSpringMesh = MeshBuffer()
    private val bridgeMesh = MeshBuffer()
    private val goldCoinMesh = MeshBuffer()
    private val cyanCoinMesh = MeshBuffer()
    private val fuelMesh = MeshBuffer()
    private val magnetPowerMesh = MeshBuffer()
    private val shieldPowerMesh = MeshBuffer()
    private val doublePowerMesh = MeshBuffer()
    private val shieldAuraMesh = MeshBuffer()
    private val magnetAuraMesh = MeshBuffer()
    private val debrisWoodMesh = MeshBuffer()
    private val debrisBarkMesh = MeshBuffer()
    private val debrisDarkMesh = MeshBuffer()
    private val debrisCyanMesh = MeshBuffer()
    private val particleMesh = MeshBuffer()

    private var currentAspect = 1.77f
    private var currentFovDeg = 46f
    private var smoothEyeZ = 11.2f
    private var smoothEyeYOffset = 2.35f
    private var smoothLookAhead = 2.9f
    private var lastSkyNight = -1f
    private var lastSkySunset = -1f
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
        postProcess = PostProcessPipeline()
        vehicleModel = Vehicle3DModel(build)
        ghostVehicleModel = ghostRecord?.let { rec ->
            Vehicle3DModel(
                build.copy(
                    chassisId = rec.chassisId,
                    wheelId = rec.wheelId,
                    paintHex = "#38BDF8"
                )
            )
        }
        aiRivalModel = engine.aiRivalSpec?.let { spec ->
            Vehicle3DModel(
                CustomBuild(
                    name = spec.name,
                    chassisId = spec.chassisType.id,
                    wheelId = spec.wheelType.id,
                    driveModeId = "awd",
                    aeroId = "rear_wing",
                    boostModId = "twin_turbo",
                    paintHex = spec.paintHex
                )
            )
        }

        WorldMesh3D.buildSkyBackdrop(skyMesh, trackType, 0f, 0f)
        WorldMesh3D.buildDriftingClouds(cloudMesh, trackType, 0f, 0f)
        WorldMesh3D.buildBirdMesh(birdMesh)
        lastSkyNight = 0f
        lastSkySunset = 0f
        WorldMesh3D.buildCoinMesh(goldCoinMesh, Color(0xFFFFC82C))
        WorldMesh3D.buildCoinMesh(cyanCoinMesh, Color(0xFF00E5FF))
        WorldMesh3D.buildFuelCanMesh(fuelMesh)
        WorldMesh3D.buildPowerUpMesh(magnetPowerMesh, Color(0xFFFFC82C))
        WorldMesh3D.buildPowerUpMesh(shieldPowerMesh, Color(0xFF00E5FF))
        WorldMesh3D.buildPowerUpMesh(doublePowerMesh, Color(0xFF1FE074))
        WorldMesh3D.buildShieldHaloMesh(shieldAuraMesh, Color(0xFF00E5FF))
        WorldMesh3D.buildShieldHaloMesh(magnetAuraMesh, Color(0xFFFFC82C))
        debrisWoodMesh.clear(); debrisWoodMesh.addRoundedBox(0f, 0f, 0f, 1f, 1f, 1f, 0.22f, Color(0xFFB45309))
        debrisBarkMesh.clear(); debrisBarkMesh.addRoundedBox(0f, 0f, 0f, 1f, 1f, 1f, 0.22f, Color(0xFF78350F))
        debrisDarkMesh.clear(); debrisDarkMesh.addRoundedBox(0f, 0f, 0f, 1f, 1f, 1f, 0.22f, Color(0xFF0F172A))
        debrisCyanMesh.clear(); debrisCyanMesh.addRoundedBox(0f, 0f, 0f, 1f, 1f, 1f, 0.22f, Color(0xFF00E5FF), emissive = 0.85f)
        WorldMesh3D.buildCrateMesh(crateMesh, isNitroBarrel = false)
        WorldMesh3D.buildCrateMesh(barrelMesh, isNitroBarrel = true)
        WorldMesh3D.buildBarricadeMesh(barricadeMesh)
        WorldMesh3D.buildBoulderMesh(boulderMesh, trackType)
        WorldMesh3D.buildTireSpringMesh(tireSpringMesh)
        WorldMesh3D.buildWindmillBladesMesh(windmillBladesMesh)
        WorldMesh3D.buildRadarDishMesh(radarDishMesh)

        builtTrackCenterX = Float.NaN
        builtMtCenterX = Float.NaN
        lastFrameNanos = System.nanoTime()
        startNanos = lastFrameNanos
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        postProcess?.resize(width, height)
        currentAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        matrix.setPerspective(currentFovDeg, currentAspect, 0.4f, 180f)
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
        if (pendingGadgetTrigger) {
            pendingGadgetTrigger = false
            engine.triggerGadget()
        }
        engine.stepFrame(dt)

        val hudSnap = engine.snapshotHud()
        // Sync live engine telemetry to procedural PCM synthesizer & tactile haptics
        val audio = controller.audioEngine
        audio.rpmFraction = hudSnap.rpmFraction
        audio.throttleActive = controller.gasPressed && engine.fuelRemaining > 0f
        audio.nitroActive = hudSnap.isNitroActive
        audio.wheelSlip = hudSnap.wheelSlipFraction
        audio.paused = controller.paused || hudSnap.endReason != null
        audio.crashed = engine.crashed
        audio.muted = controller.audioMuted

        val haptics = controller.hapticsEngine
        haptics?.enabled = controller.hapticsEnabled && !controller.paused && hudSnap.endReason == null

        val (smashAud, springAud, coinAud) = engine.consumeAudioTriggers()
        if (smashAud > 0) {
            audio.triggerSmash()
            haptics?.vibrateImpact(0.72f)
        }
        if (springAud > 0) {
            audio.triggerSpring()
            haptics?.vibrateSpring()
        }
        if (coinAud > 0) audio.triggerCoin()

        val impactIntensity = engine.consumeHapticImpact()
        if (impactIntensity > 0.05f) {
            haptics?.vibrateImpact(impactIntensity)
        }
        if (hudSnap.wheelSlipFraction > 0.36f && (engine.rearGrounded || engine.frontGrounded)) {
            haptics?.vibrateSlip(hudSnap.wheelSlipFraction)
        }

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
                foliageMesh = foliageMesh,
                shadowMesh = worldShadowMesh,
                liquidMesh = liquidMesh,
                animatedAnchors = animatedAnchors,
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

        val (nightFactor, sunsetFactor, _) = engine.computeDayNightState()
        if (abs(nightFactor - lastSkyNight) > 0.03f || abs(sunsetFactor - lastSkySunset) > 0.03f) {
            lastSkyNight = nightFactor
            lastSkySunset = sunsetFactor
            WorldMesh3D.buildSkyBackdrop(skyMesh, trackType, nightFactor, sunsetFactor)
            WorldMesh3D.buildDriftingClouds(cloudMesh, trackType, nightFactor, sunsetFactor)
        }

        val fogBase = if (trackType == TrackType.MOON) {
            trackType.skyBottom
        } else {
            val sunsetFog = lerp(trackType.skyBottom, Color(0xFFFB7185), sunsetFactor * 0.72f)
            lerp(sunsetFog, Color(0xFF0B1120), nightFactor * 0.92f)
        }
        postProcess?.beginCapture()
        GLES20.glClearColor(fogBase.red, fogBase.green, fogBase.blue, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val prog = shader ?: return
        val vModel = vehicleModel ?: return
        prog.use(elapsedSec, nightFactor, abs(engine.vx))

        // Dynamic Real-Time Night Spotlight Illumination ahead of player's headlights
        val carCos = cos(engine.angle)
        val carSin = sin(engine.angle)
        val noseOffset = vModel.chassisType.chassisWidth * 0.45f
        val spotPower = (
            nightFactor * 1.15f +
                when (trackType) {
                    TrackType.ARCTIC, TrackType.MOON, TrackType.VOLCANO -> 0.50f
                    TrackType.FOREST -> 0.30f
                    else -> 0.16f
                }
            ).coerceIn(0.16f, 1.35f)
        GLES20.glUniform3f(
            prog.uHeadlightPos,
            engine.x + carCos * noseOffset,
            engine.y + carSin * noseOffset + 0.12f,
            0f
        )
        GLES20.glUniform3f(prog.uHeadlightDir, carCos, carSin - 0.10f, 0f)
        GLES20.glUniform1f(prog.uHeadlightPower, spotPower)

        // Dynamic 3D chase camera with CameraMode, Nitro FOV kick, & hard-landing impact shake
        val camMode = controller.cameraMode
        val camBlend = (dt * 6f).coerceIn(0f, 1f)
        smoothEyeZ += (camMode.eyeZBase - smoothEyeZ) * camBlend
        smoothEyeYOffset += (camMode.eyeYOffset - smoothEyeYOffset) * camBlend
        smoothLookAhead += (camMode.lookAheadX - smoothLookAhead) * camBlend

        val targetFov = camMode.fovBase + if (hudSnap.isNitroActive) 6.5f else 0f
        currentFovDeg += (targetFov - currentFovDeg) * (dt * 7f).coerceIn(0f, 1f)
        matrix.setPerspective(currentFovDeg, currentAspect, 0.4f, 180f)

        val crashShake = if (engine.crashed) sin(elapsedSec * 45f) * 0.14f else 0f
        val landShake = sin(elapsedSec * 58f) * engine.landingShake * 0.22f
        val totalShake = crashShake + landShake
        val eyeX = engine.camX - 1.75f + totalShake
        val eyeY = engine.camY + smoothEyeYOffset + totalShake
        val eyeZ = (smoothEyeZ / engine.camZoom).coerceIn(7.8f, 17.5f)
        val lookX = engine.camX + smoothLookAhead
        val lookY = engine.camY + 0.35f

        matrix.setLookAt(eyeX, eyeY, eyeZ, lookX, lookY, 0f)

        val weather = engine.currentWeatherState
        val baseFogDensity = when (trackType) {
            TrackType.MOON -> 0.0038f
            TrackType.VOLCANO -> 0.0110f
            TrackType.FOREST -> 0.0098f
            else -> 0.0080f
        }
        val fogDensity = baseFogDensity + weather.intensity * when (weather.condition) {
            com.example.game.WeatherCondition.BLIZZARD -> 0.0068f
            com.example.game.WeatherCondition.SANDSTORM -> 0.0062f
            com.example.game.WeatherCondition.RAIN -> 0.0042f
            com.example.game.WeatherCondition.EMBER_WIND -> 0.0048f
            else -> 0.001f
        }
        val lightDirX = 0.48f - sunsetFactor * 0.3f
        val lightDirY = 0.86f - nightFactor * 0.35f
        GLES20.glUniform3f(prog.uLightDir, lightDirX, lightDirY, 0.56f)
        GLES20.glUniform3f(prog.uCameraPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(prog.uFogColor, fogBase.red, fogBase.green, fogBase.blue)
        GLES20.glUniform1f(prog.uFogDensity, fogDensity)
        when (trackType) {
            TrackType.CANYON -> {
                GLES20.glUniform3f(prog.uAmbientTop, 1.0f, 0.86f - sunsetFactor * 0.16f, 0.72f - sunsetFactor * 0.25f)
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
            TrackType.NEON_CITY -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.78f, 0.65f, 1.0f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.22f, 0.12f, 0.42f)
            }
            else -> {
                GLES20.glUniform3f(prog.uAmbientTop, 0.92f + sunsetFactor * 0.08f, 0.96f - sunsetFactor * 0.20f, 1.0f - sunsetFactor * 0.35f)
                GLES20.glUniform3f(prog.uAmbientBottom, 0.30f, 0.34f, 0.40f)
            }
        }

        // 1. Sky Backdrop & Drifting Volumetric Clouds (depth mask disabled)
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, lookX, lookY, 0f)
        uploadAndDraw(prog, skyMesh)

        if (!cloudMesh.isEmpty()) {
            val cloudDrift = (elapsedSec * 0.85f) % 90f
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, lookX - cloudDrift, lookY, 0f)
            uploadAndDraw(prog, cloudMesh)
        }
        GLES20.glDepthMask(true)

        // 1b. Living Flapping Bird Flocks across the sky
        if (nightFactor < 0.7f &&
            (trackType == TrackType.COUNTRYSIDE || trackType == TrackType.FOREST || trackType == TrackType.CANYON)
        ) {
            for (i in 0 until 5) {
                val bx = lookX - 42f + (((i * 19f - elapsedSec * (3.1f + (i % 2) * 0.65f)) % 84f) + 84f) % 84f
                val by = lookY + 6.2f + (i % 3) * 1.9f + sin(elapsedSec * 1.5f + i) * 0.7f
                val bz = -15f - (i % 3) * 3.5f
                val flapScale = 0.22f + 0.88f * sin(elapsedSec * 8.5f + i * 1.35f)
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, bx, by, bz)
                Matrix.rotateM(matrix.model, 0, 180f, 0f, 1f, 0f)
                Matrix.scaleM(matrix.model, 0, 1f, flapScale, 1f)
                uploadAndDraw(prog, birdMesh)
            }
        }

        // 2. Parallax 3D Mountain Ridges anchored cleanly to horizon altitude
        Matrix.setIdentityM(matrix.model, 0)
        Matrix.translateM(matrix.model, 0, engine.camX * 0.72f, engine.camY * 0.86f - 1.5f, 0f)
        uploadAndDraw(prog, mountainMesh)

        // 3. 3D Extruded Track, Cliff Wall, Props, Checkpoints & Wind-Swaying Foliage
        prog.setMaterialMode(ShaderProgram.MAT_TERRAIN)
        Matrix.setIdentityM(matrix.model, 0)
        uploadAndDraw(prog, trackMesh)

        if (!foliageMesh.isEmpty()) {
            GLES20.glUniform1f(prog.uSwayAmp, 0.085f)
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, foliageMesh)
            GLES20.glUniform1f(prog.uSwayAmp, 0f)
        }

        val minVisX = engine.camX - 24f
        val maxVisX = engine.camX + 54f

        // 3a. Dynamic Flexing Wooden Suspension Bridges
        buildActiveBridges(minVisX - 6f, maxVisX + 6f)
        if (!bridgeMesh.isEmpty()) {
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, bridgeMesh)
        }

        // 3b. Animated Landmarks (spinning windmills & rotating lunar radar dishes)
        for (anchor in animatedAnchors) {
            if (anchor.x in minVisX..maxVisX) {
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, anchor.x, anchor.y, anchor.z)
                if (anchor.type == 0) {
                    Matrix.rotateM(matrix.model, 0, elapsedSec * 75f, 0f, 0f, 1f)
                    uploadAndDraw(prog, windmillBladesMesh)
                } else {
                    Matrix.rotateM(matrix.model, 0, elapsedSec * 45f, 0f, 1f, 0f)
                    uploadAndDraw(prog, radarDishMesh)
                }
            }
        }

        // 3c. Soft Feathered Directional Ground Shadows under Trees, Houses & Checkpoints
        if (!worldShadowMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_SHADOW)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.44f)
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, worldShadowMesh)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 3d. Shimmering Valley Lakes & Molten Lava Rivers
        if (!liquidMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_LIQUID)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUniform1f(prog.uAlpha, if (trackType == TrackType.VOLCANO) 0.96f else 0.84f)
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, liquidMesh)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 3e. Persistent 3D Tire Tracks
        if (engine.tireTracks.isNotEmpty()) {
            tireTrackMesh.clear()
            val trackCol = when (trackType) {
                TrackType.ARCTIC -> Color(0xFF64748B)
                TrackType.CANYON -> Color(0xFF451A03)
                TrackType.VOLCANO -> Color(0xFF09090B)
                else -> Color(0xFF1E293B)
            }
            val hl = 0.24f
            val hw = 0.14f
            val trackZList = if (vModel.wheelTrackZ <= 0.01f) {
                floatArrayOf(0f)
            } else {
                floatArrayOf(-vModel.wheelTrackZ, vModel.wheelTrackZ)
            }
            for (mark in engine.tireTracks) {
                if (mark.x in minVisX..maxVisX) {
                    val tx = mark.ny
                    val ty = -mark.nx
                    val yBase = mark.y + 0.03f
                    for (zSide in trackZList) {
                        tireTrackMesh.addQuad(
                            mark.x - tx * hl, yBase - ty * hl, zSide + hw,
                            mark.x + tx * hl, yBase + ty * hl, zSide + hw,
                            mark.x + tx * hl, yBase + ty * hl, zSide - hw,
                            mark.x - tx * hl, yBase - ty * hl, zSide - hw,
                            trackCol
                        )
                    }
                }
            }
            if (!tireTrackMesh.isEmpty()) {
                prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(false)
                GLES20.glUniform1f(prog.uAlpha, 0.42f)
                Matrix.setIdentityM(matrix.model, 0)
                uploadAndDraw(prog, tireTrackMesh)
                GLES20.glDepthMask(true)
                GLES20.glUniform1f(prog.uAlpha, 1.0f)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }

        prog.setMaterialMode(ShaderProgram.MAT_TERRAIN)

        // 4. 3D Spinning Coins, Fuel Cans, & Destructible Crates / Barrels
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
        for (crate in engine.crates) {
            if (!crate.smashed && crate.x in minVisX..maxVisX) {
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, crate.x, crate.y, 0f)
                val obsMesh = when (crate.kind) {
                    ObstacleKind.NITRO_BARREL -> barrelMesh
                    ObstacleKind.BARRICADE -> barricadeMesh
                    ObstacleKind.BOULDER -> boulderMesh
                    ObstacleKind.TIRE_SPRING -> tireSpringMesh
                    ObstacleKind.WOOD_CRATE -> crateMesh
                }
                uploadAndDraw(prog, obsMesh)
            }
        }
        for (pu in engine.powerUps) {
            if (!pu.collected && pu.x in minVisX..maxVisX) {
                val bob = sin(elapsedSec * 4.2f + pu.id) * 0.22f
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, pu.x, pu.y + bob, 0f)
                Matrix.rotateM(matrix.model, 0, elapsedSec * 120f, 0f, 1f, 0f)
                val mesh = when (pu.type) {
                    PowerUpType.MAGNET -> magnetPowerMesh
                    PowerUpType.SHIELD -> shieldPowerMesh
                    PowerUpType.DOUBLE_COINS -> doublePowerMesh
                }
                uploadAndDraw(prog, mesh)
            }
        }

        // 5. Batched 3D Particles + Tumbling 3D Crate/Barrel Debris
        if (engine.particles.isNotEmpty()) {
            particleMesh.clear()
            for (p in engine.particles) {
                val lifeFrac = (p.life / p.maxLife).coerceIn(0.15f, 1f)
                val r = p.radius * 0.85f * lifeFrac
                particleMesh.addSphere(p.x, p.y, 0f, r, r, r, 3, 5, p.color, emissive = 0.65f)
            }
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, particleMesh)
        }
        for (d in engine.debris) {
            val scaleFade = (d.life / d.maxLife).coerceIn(0.25f, 1f)
            Matrix.setIdentityM(matrix.model, 0)
            Matrix.translateM(matrix.model, 0, d.x, d.y, d.z)
            Matrix.rotateM(matrix.model, 0, d.rotX, 1f, 0f, 0f)
            Matrix.rotateM(matrix.model, 0, d.rotY, 0f, 1f, 0f)
            Matrix.scaleM(matrix.model, 0, d.sx * scaleFade, d.sy * scaleFade, d.sz * scaleFade)
            val dMesh = when (d.color) {
                Color(0xFF00E5FF) -> debrisCyanMesh
                Color(0xFF0F172A) -> debrisDarkMesh
                Color(0xFF78350F) -> debrisBarkMesh
                else -> debrisWoodMesh
            }
            uploadAndDraw(prog, dMesh)
        }

        // 5b. Dynamic Biome Weather Particles driven by live weather intensity & wind
        buildWeatherParticles(elapsedSec, nightFactor, weather)
        if (!weatherMesh.isEmpty()) {
            prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, (0.28f + weather.intensity * 0.56f).coerceIn(0.25f, 0.85f))
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, weatherMesh)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 5c. 3D Nitro Speed Streaks
        if (hudSnap.isNitroActive) {
            nitroStreakMesh.clear()
            for (i in 0 until 6) {
                val phase = ((elapsedSec * 4.5f + i * 0.37f) % 1f)
                val sx = engine.x + 12f - phase * 24f
                val sy = engine.y + ((i % 3) - 1) * 1.4f + sin(i * 2.1f) * 0.6f
                val sz = if (i % 2 == 0) 1.55f else -1.65f
                nitroStreakMesh.addSphere(sx, sy, sz, 1.15f, 0.032f, 0.032f, 3, 6, Color(0xFF00E5FF), emissive = 0.95f)
            }
            prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.72f)
            Matrix.setIdentityM(matrix.model, 0)
            uploadAndDraw(prog, nitroStreakMesh)
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 6. Player's Custom 3D Vehicle + Dynamic Ground Contact Shadow + Headlights + Flex Antenna
        val baseHeadlight = when (trackType) {
            TrackType.ARCTIC, TrackType.VOLCANO, TrackType.MOON, TrackType.FOREST -> 0.28f
            else -> 0.12f
        }
        val headlightIntensity = (baseHeadlight + nightFactor * 0.56f).coerceAtMost(0.84f)
        val groundH = engine.terrain.heightAt(engine.x) +
            (engine.terrain.bridgeAt(engine.x)?.let { engine.bridgeSagAt(engine.x, it) } ?: 0f)
        val dirtCol = when (trackType) {
            TrackType.COUNTRYSIDE -> Color(0xFF5C4033)
            TrackType.FOREST -> Color(0xFF3E2723)
            TrackType.CANYON -> Color(0xFFC25934)
            TrackType.ARCTIC -> Color(0xFFE0F2FE)
            TrackType.VOLCANO -> Color(0xFF27272A)
            TrackType.NEON_CITY -> Color(0xFF312E81)
            TrackType.MOON -> Color(0xFF94A3B8)
        }
        // 6a. Best-Run 3D Holographic Ghost Rival
        val gPose = engine.ghostPose
        val gModel = ghostVehicleModel
        if (gPose != null && gModel != null && gPose.x in (minVisX - 8f)..(maxVisX + 8f)) {
            gModel.drawGhost(
                shader = prog,
                matrix = matrix,
                chassisX = gPose.x,
                chassisY = gPose.y,
                angleRad = gPose.angle,
                timeSec = elapsedSec
            )
        }

        // 6b. Live AI Duel Rival Vehicle
        val aiModel = aiRivalModel
        if (duelMode && aiModel != null && engine.aiX in (minVisX - 10f)..(maxVisX + 10f)) {
            val aiCos = cos(engine.aiAngle)
            val aiSin = sin(engine.aiAngle)
            val aiHalfWB = aiModel.chassisType.wheelBase * 0.5f
            val aiOffY = -aiModel.suspensionKit.travelMeters * 0.85f
            val aiRearWX = engine.aiX + (-aiHalfWB) * aiCos - aiOffY * aiSin
            val aiRearWY = engine.aiY + (-aiHalfWB) * aiSin + aiOffY * aiCos
            val aiFrontWX = engine.aiX + aiHalfWB * aiCos - aiOffY * aiSin
            val aiFrontWY = engine.aiY + aiHalfWB * aiSin + aiOffY * aiCos
            val aiGroundH = engine.terrain.heightAt(engine.aiX)
            aiModel.draw(
                shader = prog,
                matrix = matrix,
                chassisX = engine.aiX,
                chassisY = engine.aiY,
                angleRad = engine.aiAngle,
                rearWheelX = aiRearWX,
                rearWheelY = aiRearWY,
                frontWheelX = aiFrontWX,
                frontWheelY = aiFrontWY,
                wheelRotationRad = engine.aiWheelRot,
                isNitroActive = engine.aiNitroActive,
                timeSec = elapsedSec,
                groundYUnderVehicle = aiGroundH,
                speedMs = abs(engine.aiVx),
                headlightAlpha = headlightIntensity,
                brakeGlow = 0f,
                dirtFactor = 0.25f,
                dirtColor = dirtCol,
                lightDirX = lightDirX,
                lightDirY = lightDirY
            )
        }

        val sinkY = engine.mudSinkDepth
        vModel.draw(
            shader = prog,
            matrix = matrix,
            chassisX = engine.x,
            chassisY = engine.y - sinkY * 0.65f,
            angleRad = engine.angle,
            rearWheelX = engine.rearWheelX,
            rearWheelY = engine.rearWheelY - sinkY,
            frontWheelX = engine.frontWheelX,
            frontWheelY = engine.frontWheelY - sinkY,
            wheelRotationRad = engine.wheelRotation,
            isNitroActive = hudSnap.isNitroActive,
            timeSec = elapsedSec,
            groundYUnderVehicle = groundH,
            speedMs = abs(engine.vx),
            headlightAlpha = headlightIntensity,
            brakeGlow = engine.brakeGlow,
            dirtFactor = engine.vehicleDirt,
            dirtColor = dirtCol,
            lightDirX = lightDirX,
            lightDirY = lightDirY
        )

        // 7. Active Flip Shield / Coin Magnet 3D Aura Halo around Vehicle
        if (hudSnap.shieldSeconds > 0 || hudSnap.magnetSeconds > 0) {
            prog.setMaterialMode(ShaderProgram.MAT_EFFECT)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(prog.uAlpha, 0.55f + 0.20f * sin(elapsedSec * 7f))
            if (hudSnap.shieldSeconds > 0) {
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, engine.x, engine.y, 0f)
                Matrix.rotateM(matrix.model, 0, elapsedSec * 90f, 0f, 1f, 0f)
                uploadAndDraw(prog, shieldAuraMesh)
            }
            if (hudSnap.magnetSeconds > 0) {
                Matrix.setIdentityM(matrix.model, 0)
                Matrix.translateM(matrix.model, 0, engine.x, engine.y + 0.12f, 0f)
                Matrix.rotateM(matrix.model, 0, -elapsedSec * 120f, 0f, 1f, 0f)
                uploadAndDraw(prog, magnetAuraMesh)
            }
            GLES20.glDepthMask(true)
            GLES20.glUniform1f(prog.uAlpha, 1.0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 8. Screen-space Post-Processing (HDR Bloom, Speed Motion Blur, Chromatic Shift & Vignette)
        postProcess?.endCaptureAndRender(abs(engine.vx), hudSnap.isNitroActive, nightFactor)
    }

    private fun buildActiveBridges(fromX: Float, toX: Float) {
        bridgeMesh.clear()
        val bridges = engine.terrain.bridgesInRange(fromX, toX)
        if (bridges.isEmpty()) return
        val plankColA = Color(0xFF92400E)
        val plankColB = Color(0xFF78350F)
        val ropeCol = Color(0xFF94A3B8)
        for (bridge in bridges) {
            val planks = 14
            val span = bridge.xEnd - bridge.xStart
            val step = span / planks
            val cableMidX = (bridge.xStart + bridge.xEnd) * 0.5f
            val cableMidY = (bridge.deckStartY + bridge.deckEndY) * 0.5f + 0.95f
            for (i in 0 until planks) {
                val plankKey = bridge.id * 100L + i
                if (plankKey in engine.collapsedPlanks) continue
                val px = bridge.xStart + (i + 0.5f) * step
                val sag = engine.bridgeSagAt(px, bridge)
                val py = bridge.deckYAt(px) + sag - 0.08f
                val isRickety = bridge.id % 2 == 1
                val plankCol = if (isRickety) {
                    if (i % 2 == 0) Color(0xFF713F12) else Color(0xFF57534E)
                } else {
                    if (i % 2 == 0) plankColA else plankColB
                }
                bridgeMesh.addRoundedBox(px, py, 0f, step * 0.86f, 0.16f, 2.75f, 0.04f, plankCol)
                // Vertical hanger cables connecting plank edges to main suspension cable
                if (i % 2 == 0) {
                    val cableY = if (px <= cableMidX) {
                        val t = (px - bridge.xStart) / (cableMidX - bridge.xStart).coerceAtLeast(1f)
                        (bridge.deckStartY + 2.25f) * (1f - t) + cableMidY * t
                    } else {
                        val t = (px - cableMidX) / (bridge.xEnd - cableMidX).coerceAtLeast(1f)
                        cableMidY * (1f - t) + (bridge.deckEndY + 2.25f) * t
                    }
                    for (zSide in floatArrayOf(-1.55f, 1.55f)) {
                        bridgeMesh.addBeam(px, py + 0.08f, zSide, px, cableY, zSide, 0.035f, ropeCol)
                    }
                }
            }
        }
    }

    private fun buildWeatherParticles(
        elapsedSec: Float,
        nightFactor: Float,
        weather: com.example.game.WeatherState
    ) {
        weatherMesh.clear()
        val spanX = 48f
        val spanY = 20f
        val originX = engine.camX - 20f
        val originY = engine.camY - 6f
        val count = (18 + (weather.intensity * 54f).toInt()).coerceIn(18, 72)
        val windBias = weather.windForceX

        for (i in 0 until count) {
            val seedX = (i * 13.7f) % spanX
            val seedY = (i * 7.3f) % spanY
            val pz = -4.2f + (i % 9) * 1.05f

            val (dx, dy, sx, sy, sz, pColor, emissive) = when (trackType) {
                TrackType.ARCTIC -> {
                    val ddx = elapsedSec * (windBias * 1.6f - (1.8f + (i % 3) * 0.7f)) + sin(elapsedSec * 1.8f + i) * 0.9f
                    val ddy = -elapsedSec * (3.2f + (i % 4) * 0.7f)
                    val s = if (i % 3 == 0) 0.14f else 0.09f
                    WeatherParticleSpec(ddx, ddy, s * (1f + weather.intensity * 0.5f), s, s, Color(0xFFF8FAFC), 0.78f)
                }
                TrackType.FOREST -> {
                    if (nightFactor > 0.45f && weather.intensity < 0.55f) {
                        val ddx = sin(elapsedSec * 1.3f + i * 0.9f) * 2.1f
                        val ddy = cos(elapsedSec * 1.5f + i) * 1.4f
                        WeatherParticleSpec(ddx, ddy, 0.09f, 0.09f, 0.09f, Color(0xFFBEF264), 0.95f)
                    } else {
                        val ddx = elapsedSec * (windBias * 1.8f - 2.6f)
                        val ddy = -elapsedSec * (11.5f + (i % 3) * 1.8f)
                        WeatherParticleSpec(ddx, ddy, 0.045f + abs(windBias) * 0.015f, 0.50f, 0.045f, Color(0xFFBAE6FD), 0.65f)
                    }
                }
                TrackType.VOLCANO -> {
                    if (i % 3 == 0) {
                        WeatherParticleSpec(elapsedSec * (windBias - 1.5f), -elapsedSec * 2.4f, 0.11f, 0.06f, 0.11f, Color(0xFF57534E), 0.15f)
                    } else {
                        val ddx = elapsedSec * windBias * 0.9f + sin(elapsedSec * 2.4f + i) * 1.2f
                        val ddy = elapsedSec * (2.6f + (i % 4) * 0.7f)
                        val emberCol = if (i % 2 == 0) Color(0xFFFF6D00) else Color(0xFFFFD166)
                        WeatherParticleSpec(ddx, ddy, 0.10f, 0.10f, 0.10f, emberCol, 0.98f)
                    }
                }
                TrackType.CANYON -> {
                    val ddx = elapsedSec * (windBias * 2.2f - (4.5f + (i % 4) * 1.5f))
                    val ddy = sin(elapsedSec * 1.7f + i) * 0.8f
                    WeatherParticleSpec(ddx, ddy, 0.58f, 0.055f, 0.055f, Color(0xFFFDE68A), 0.35f)
                }
                TrackType.COUNTRYSIDE -> {
                    if (weather.condition == com.example.game.WeatherCondition.RAIN) {
                        val ddx = elapsedSec * (windBias * 1.8f - 2.2f)
                        val ddy = -elapsedSec * (10.5f + (i % 3) * 1.6f)
                        WeatherParticleSpec(ddx, ddy, 0.04f, 0.45f, 0.04f, Color(0xFF93C5FD), 0.62f)
                    } else if (nightFactor > 0.38f) {
                        val ddx = sin(elapsedSec * 1.2f + i) * 2.0f
                        val ddy = cos(elapsedSec * 1.6f + i * 0.7f) * 1.2f
                        WeatherParticleSpec(ddx, ddy, 0.10f, 0.10f, 0.10f, Color(0xFFFEF08A), 0.95f)
                    } else {
                        val ddx = -elapsedSec * 1.6f
                        val ddy = -elapsedSec * 0.7f + sin(elapsedSec + i) * 0.7f
                        WeatherParticleSpec(ddx, ddy, 0.07f, 0.07f, 0.07f, Color(0xFFFEF9C3), 0.55f)
                    }
                }
                TrackType.MOON -> {
                    if (i % 9 == 0) {
                        val ddx = -elapsedSec * 14f
                        val ddy = -elapsedSec * 5.5f
                        WeatherParticleSpec(ddx, ddy, 0.78f, 0.05f, 0.05f, Color(0xFF38BDF8), 0.95f)
                    } else {
                        val ddx = -elapsedSec * 1.1f
                        val ddy = sin(elapsedSec * 0.8f + i) * 0.5f
                        WeatherParticleSpec(ddx, ddy, 0.07f, 0.07f, 0.07f, Color(0xFFCBD5E1), 0.65f)
                    }
                }
                TrackType.NEON_CITY -> {
                    val isRain = weather.condition == com.example.game.WeatherCondition.RAIN ||
                        weather.condition == com.example.game.WeatherCondition.HURRICANE
                    val ddx = elapsedSec * (windBias * 1.9f - 3.2f)
                    val ddy = -elapsedSec * (if (isRain) 12.5f else 5.5f)
                    val col = if (i % 2 == 0) Color(0xFF00FFFF) else Color(0xFFFF00FF)
                    WeatherParticleSpec(ddx, ddy, 0.045f, if (isRain) 0.58f else 0.34f, 0.045f, col, 0.96f)
                }
            }

            val wx = originX + (((seedX + dx - originX) % spanX) + spanX) % spanX
            val wy = originY + (((seedY + dy - originY) % spanY) + spanY) % spanY
            weatherMesh.addSphere(wx, wy, pz, sx * 0.55f, sy * 0.55f, sz * 0.55f, 3, 5, pColor, emissive = emissive)
        }
    }

    private data class WeatherParticleSpec(
        val dx: Float,
        val dy: Float,
        val sx: Float,
        val sy: Float,
        val sz: Float,
        val color: Color,
        val emissive: Float
    )

    private fun uploadAndDraw(prog: ShaderProgram, mesh: MeshBuffer) {
        if (mesh.isEmpty()) return
        val mvp = matrix.computeMvp()
        GLES20.glUniformMatrix4fv(prog.uMvpMatrix, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(prog.uModelMatrix, 1, false, matrix.model, 0)
        mesh.draw(prog)
    }
}
