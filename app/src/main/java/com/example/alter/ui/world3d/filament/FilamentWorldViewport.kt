package com.example.alter.ui.world3d.filament

import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.render.AtmosphereLightingCalculator
import com.example.alter.engine.render.AtmosphereLightingState
import com.example.alter.engine.render.RenderTier
import com.example.alter.engine.render.WorldRenderCallbacks
import com.example.alter.engine.render.WorldRenderState
import com.example.alter.engine.render.WorldRenderer
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.RoadAxis
import com.example.alter.engine.world.SignalPhase
import com.example.alter.engine.world.WorldGenerator
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.filamat.MaterialBuilder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Safely detects whether native Google Filament `.so` libraries can load in the current runtime.
 * Returns `false` inside Robolectric JVM unit tests without throwing [UnsatisfiedLinkError].
 */
object FilamentNativeSupport {
    val isAvailable: Boolean by lazy {
        runCatching {
            Filament.init()
            MaterialBuilder.init()
            true
        }.getOrDefault(false)
    }
}

class FilamentWorldRenderer(
    override val tier: RenderTier
) : WorldRenderer {
    override val rendererName: String = "Google Filament PBR (${tier.name})"

    @Composable
    override fun Viewport(
        state: WorldRenderState,
        callbacks: WorldRenderCallbacks,
        modifier: Modifier
    ) {
        FilamentWorldViewport(state = state, callbacks = callbacks, modifier = modifier)
    }
}

private data class PooledRenderable(
    val entity: Int,
    val matInstance: MaterialInstance
)

@Composable
fun FilamentWorldViewport(
    state: WorldRenderState,
    callbacks: WorldRenderCallbacks,
    modifier: Modifier = Modifier
) {
    val latestState by rememberUpdatedState(state)
    val latestCallbacks by rememberUpdatedState(callbacks)
    var grabbedBodyId by remember { mutableStateOf<String?>(null) }
    var initFailed by remember { mutableStateOf(false) }

    val controllerHolder = remember { arrayOfNulls<FilamentSceneController>(1) }

    if (initFailed) {
        com.example.alter.ui.world3d.CanvasWorldRenderer.Viewport(
            state = state,
            callbacks = callbacks,
            modifier = modifier
        )
        return
    }

    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(state.cameraMode, state.isGrabToolActive) {
                detectTapGestures { tapOffset ->
                    val hit = controllerHolder[0]?.pickNearestTarget(
                        tapOffset.x,
                        tapOffset.y,
                        size.width.toFloat(),
                        size.height.toFloat(),
                        latestState
                    )
                    latestCallbacks.onSelectBody(hit)
                }
            }
            .pointerInput(state.cameraMode, state.isGrabToolActive, state.player.yawDegrees) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (latestState.isGrabToolActive) {
                            val hit = controllerHolder[0]?.pickNearestTarget(
                                startOffset.x,
                                startOffset.y,
                                size.width.toFloat(),
                                size.height.toFloat(),
                                latestState
                            )
                            grabbedBodyId = hit?.takeUnless { it.startsWith("vehicle:") || it.startsWith("citizen:") }
                            if (hit != null) latestCallbacks.onSelectBody(hit)
                        }
                    },
                    onDragEnd = { grabbedBodyId = null },
                    onDragCancel = { grabbedBodyId = null }
                ) { change, dragAmount ->
                    change.consume()
                    val activeGrab = grabbedBodyId
                    if (latestState.isGrabToolActive && activeGrab != null) {
                        val yawRad = Math.toRadians(latestState.player.yawDegrees.toDouble())
                        val rightX = cos(yawRad).toFloat()
                        val rightZ = -sin(yawRad).toFloat()
                        val impulse = Vec3(
                            x = rightX * dragAmount.x * 0.14f,
                            y = (-dragAmount.y * 0.16f).coerceIn(-6f, 8f),
                            z = rightZ * dragAmount.x * 0.14f
                        )
                        latestCallbacks.onFlingBody(activeGrab, impulse)
                    } else {
                        latestCallbacks.onCameraDrag(dragAmount.x * 0.28f, dragAmount.y * 0.18f)
                    }
                }
            },
        factory = { context ->
            SurfaceView(context).also { sv ->
                runCatching {
                    val ctrl = FilamentSceneController(sv) { latestState }
                    controllerHolder[0] = ctrl
                    ctrl.attach()
                }.onFailure {
                    initFailed = true
                }
            }
        },
        update = { /* Frame loop reads latestState continuously at vsync */ }
    )

    DisposableEffect(Unit) {
        onDispose {
            controllerHolder[0]?.destroy()
            controllerHolder[0] = null
        }
    }
}

private class FilamentSceneController(
    private val surfaceView: SurfaceView,
    private val stateProvider: () -> WorldRenderState
) : Choreographer.FrameCallback {

    private val engine: Engine = Engine.Builder().backend(Engine.Backend.OPENGL).build()
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val displayHelper = DisplayHelper(surfaceView.context)
    private var swapChain: SwapChain? = null

    private val materials = FilamentMaterialLibrary(engine)
    private val helper = FilamentSkyAndSceneHelper(engine, scene, view)

    private val unitBox = FilamentMeshBuilder.buildUnitBox(engine)
    private val unitSphere = FilamentMeshBuilder.buildUvSphere(engine)
    private val unitCrystal = FilamentMeshBuilder.buildOctaCrystal(engine)
    private val unitShadowDisc = FilamentMeshBuilder.buildDiscMesh(engine)

    private var roadsMesh: MeshBuffers? = null
    private var roadsEntity: Int = 0

    private var terrainMesh: MeshBuffers? = null
    private var terrainEntity: Int = 0
    private var lastTerrainPos = Vec3(9999f, 0f, 9999f)
    private var lastTerrainSeed = -1L
    private var lastDeltaCount = -1

    private var vegMesh: MeshBuffers? = null
    private var vegEntity: Int = 0
    private var lastVegSeed = -1L

    private var waterMesh: MeshBuffers? = null
    private var waterEntity: Int = 0
    private var lastWaterUpdateNs = 0L

    private var atmoMesh: MeshBuffers? = null
    private var atmoEntity: Int = 0
    private var lastAtmoUpdateNs = 0L

    private var sunLightEntity: Int = 0
    private var sunSig: String = ""
    private val streetLightEntities = mutableListOf<Int>()
    private var headlightEntity: Int = 0

    private val boxPool = mutableListOf<PooledRenderable>()
    private val spherePool = mutableListOf<PooledRenderable>()
    private val crystalPool = mutableListOf<PooledRenderable>()
    private val emissivePool = mutableListOf<PooledRenderable>()
    private val shadowPool = mutableListOf<Int>()

    private var camPos = Vec3(0f, 6f, -12f)
    private var camTarget = Vec3(0f, 2f, 0f)
    private var animTime = 0f
    private var lastFrameNs = 0L
    private var lastRenderNs = 0L
    private val targetFrameIntervalNs = 25_000_000L // 40 FPS ceiling to protect the UI thread.
    private var disposed = false

    init {
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        // Keep the mobile path predictable; heavy post-processing caused frame-time spikes.
        view.isPostProcessingEnabled = false

        // Build static city roads & intersection crosswalks once
        roadsMesh = FilamentMeshBuilder.buildCityRoadsMesh(engine)
        roadsEntity = helper.createRenderableEntity(roadsMesh!!, materials.roadInstance, castShadows = false, receiveShadows = true)

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
                surfaceView.display?.let { display ->
                    displayHelper.attach(renderer, display)
                }
            }

            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swapChain?.let {
                    engine.destroySwapChain(it)
                    engine.flushAndWait()
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / max(1, height).toDouble()
                camera.setProjection(56.0, aspect, 0.25, 360.0, Camera.Fov.VERTICAL)
            }
        }
    }

    fun attach() {
        uiHelper.attachTo(surfaceView)
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (disposed) return
        Choreographer.getInstance().postFrameCallback(this)
        if (!uiHelper.isReadyToRender) return
        val sc = swapChain ?: return
        if (lastRenderNs != 0L && frameTimeNanos - lastRenderNs < targetFrameIntervalNs) return
        lastRenderNs = frameTimeNanos

        val dt = if (lastFrameNs == 0L) 0.025f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameTimeNanos
        animTime = (animTime + dt) % 628f

        val st = stateProvider()
        val atmo = AtmosphereLightingCalculator.compute(st.timeOfDayHours, st.env, st.visualTheme, st.quality)

        helper.applyAtmosphereAndPostProcessing(atmo)
        materials.terrainInstance.setParameter("roughnessBase", 0.88f)
        materials.terrainInstance.setParameter("wetness", atmo.roadWetness)
        materials.roadInstance.setParameter("wetness", atmo.roadWetness)
        materials.waterInstance.setParameter("alphaScale", 0.92f)

        updateLighting(st, atmo)
        updateCamera(st)
        updateTerrainWaterAndSkyMeshes(st, atmo, frameTimeNanos)
        syncDynamicSceneEntities(st, atmo)

        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    private fun updateCamera(st: WorldRenderState) {
        val yawDeg = if (st.cameraMode == CameraMode.CINEMATIC) st.player.yawDegrees + animTime * 14f else st.player.yawDegrees
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val camDist = when (st.cameraMode) {
            CameraMode.FIRST_PERSON -> 0.15f
            CameraMode.THIRD_PERSON -> 11.5f
            CameraMode.TOP_DOWN -> 24f
            CameraMode.FREE_CAMERA -> 18f
            CameraMode.CINEMATIC -> 15.5f
        }
        val camHeight = when (st.cameraMode) {
            CameraMode.FIRST_PERSON -> 1.75f
            CameraMode.TOP_DOWN -> 26f
            CameraMode.FREE_CAMERA -> 8.2f
            CameraMode.CINEMATIC -> 5.8f
            CameraMode.THIRD_PERSON -> 4.3f
        }
        val fwdX = sin(yawRad).toFloat()
        val fwdZ = cos(yawRad).toFloat()
        camPos = Vec3(
            x = st.player.position.x - fwdX * camDist,
            y = st.player.position.y + camHeight,
            z = st.player.position.z - fwdZ * camDist
        )
        camTarget = when (st.cameraMode) {
            CameraMode.FIRST_PERSON -> st.player.position + Vec3(fwdX * 8f, 1.6f + sin(Math.toRadians(st.player.pitchDegrees.toDouble())).toFloat() * 4f, fwdZ * 8f)
            CameraMode.TOP_DOWN -> st.player.position + Vec3(fwdX * 1.5f, 0f, fwdZ * 1.5f)
            else -> st.player.position + Vec3(0f, 1.4f, 0f)
        }
        camera.lookAt(
            camPos.x.toDouble(), camPos.y.toDouble(), camPos.z.toDouble(),
            camTarget.x.toDouble(), camTarget.y.toDouble(), camTarget.z.toDouble(),
            0.0, 1.0, 0.0
        )
    }

    private fun updateLighting(st: WorldRenderState, atmo: AtmosphereLightingState) {
        val sig = "${atmo.shadowCascades}_${atmo.shadowMapSize}_${atmo.streetLightsEnabled}_${atmo.headlightsEnabled}_${atmo.sunColorRgb}_${atmo.sunIntensityLux}_${atmo.sunLightDirectionToGround}"
        if (sunLightEntity == 0 || sig != sunSig) {
            sunSig = sig
            if (sunLightEntity != 0) helper.destroyEntity(sunLightEntity)
            sunLightEntity = EntityManager.get().create()
            val shadowOpts = LightManager.ShadowOptions().apply {
                mapSize = min(atmo.shadowMapSize, 1024)
                shadowCascades = 1
                maxShadowDistance = 72f
                screenSpaceContactShadows = false
                constantBias = 0.0012f
                normalBias = 0.002f
            }
            val dir = atmo.sunLightDirectionToGround
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(atmo.sunColorRgb.first, atmo.sunColorRgb.second, atmo.sunColorRgb.third)
                .intensity(atmo.sunIntensityLux)
                .direction(dir.x, dir.y, dir.z)
                .castShadows(true)
                .shadowOptions(shadowOpts)
                .build(engine, sunLightEntity)
            scene.addEntity(sunLightEntity)

            // Night street lamps at city avenues
            streetLightEntities.forEach { helper.destroyEntity(it) }
            streetLightEntities.clear()
            if (atmo.streetLightsEnabled) {
                val lampCoords = listOf(Vec3(-36f, 5.8f, 0f), Vec3(0f, 5.8f, 0f), Vec3(36f, 5.8f, 0f), Vec3(0f, 5.8f, -36f), Vec3(0f, 5.8f, 36f))
                for (lp in lampCoords) {
                    val le = EntityManager.get().create()
                    LightManager.Builder(LightManager.Type.POINT)
                        .color(1.0f, 0.78f, 0.42f)
                        .intensity(18_000f)
                        .falloff(28f)
                        .position(lp.x, lp.y, lp.z)
                        .castShadows(false)
                        .build(engine, le)
                    scene.addEntity(le)
                    streetLightEntities.add(le)
                }
            }
        }

        // Dynamic car headlights beam when driving at night or rain
        val drivenCar = st.vehicles.firstOrNull { it.isDrivenByPlayer }
        if (atmo.headlightsEnabled && drivenCar != null) {
            if (headlightEntity == 0) {
                headlightEntity = EntityManager.get().create()
                LightManager.Builder(LightManager.Type.SPOT)
                    .color(1.0f, 0.96f, 0.82f)
                    .intensity(32_000f)
                    .falloff(38f)
                    .spotLightCone(0.35f, 0.72f)
                    .position(drivenCar.position.x, drivenCar.position.y + 0.5f, drivenCar.position.z)
                    .direction(0f, -0.15f, 1f)
                    .build(engine, headlightEntity)
                scene.addEntity(headlightEntity)
            }
            val yr = Math.toRadians(drivenCar.yawDegrees.toDouble())
            val fx = sin(yr).toFloat()
            val fz = cos(yr).toFloat()
            val lm = engine.lightManager
            val li = lm.getInstance(headlightEntity)
            lm.setPosition(li, drivenCar.position.x + fx * 2.1f, drivenCar.position.y + 0.6f, drivenCar.position.z + fz * 2.1f)
            lm.setDirection(li, fx, -0.12f, fz)
        } else if (headlightEntity != 0) {
            helper.destroyEntity(headlightEntity)
            headlightEntity = 0
        }
    }

    private fun updateTerrainWaterAndSkyMeshes(st: WorldRenderState, atmo: AtmosphereLightingState, nowNs: Long) {
        val distMoved = (Vec3(st.player.position.x, 0f, st.player.position.z) - lastTerrainPos).length()
        if (terrainEntity == 0 || distMoved > 8f || st.worldSeed != lastTerrainSeed || st.terrainDeltas.size != lastDeltaCount) {
            if (terrainEntity != 0) helper.destroyEntity(terrainEntity)
            terrainMesh?.destroy(engine)
            terrainMesh = FilamentMeshBuilder.buildTerrainLodMesh(
                engine, st.worldSeed, st.player.position.x, st.player.position.z, st.terrainDeltas, st.env, st.visualTheme
            )
            terrainEntity = helper.createRenderableEntity(terrainMesh!!, materials.terrainInstance, castShadows = false, receiveShadows = true)
            lastTerrainPos = Vec3(st.player.position.x, 0f, st.player.position.z)
            lastTerrainSeed = st.worldSeed
            lastDeltaCount = st.terrainDeltas.size
        }

        if (vegEntity == 0 || st.worldSeed != lastVegSeed) {
            if (vegEntity != 0) helper.destroyEntity(vegEntity)
            vegMesh?.destroy(engine)
            vegMesh = FilamentMeshBuilder.buildVegetationAndRocksMesh(engine, st.worldSeed, st.terrainDeltas, st.env)
            vegEntity = helper.createRenderableEntity(vegMesh!!, materials.vegetationInstance, castShadows = true, receiveShadows = true)
            lastVegSeed = st.worldSeed
        }

        if (waterEntity == 0 || (nowNs - lastWaterUpdateNs) > 250_000_000L) {
            if (waterEntity != 0) helper.destroyEntity(waterEntity)
            waterMesh?.destroy(engine)
            waterMesh = FilamentMeshBuilder.buildWaterGridMesh(engine, st.worldSeed, st.terrainDeltas, st.env, animTime)
            waterEntity = helper.createRenderableEntity(waterMesh!!, materials.waterInstance, castShadows = false, receiveShadows = true)
            lastWaterUpdateNs = nowNs
        }

        if (atmoEntity == 0 || (nowNs - lastAtmoUpdateNs) > 160_000_000L) {
            if (atmoEntity != 0) helper.destroyEntity(atmoEntity)
            atmoMesh?.destroy(engine)
            atmoMesh = FilamentMeshBuilder.buildAtmosphereAndParticlesMesh(engine, st.player.position, atmo, st.env, animTime, st.lastShockwaveTimeMs)
            atmoEntity = helper.createRenderableEntity(atmoMesh!!, materials.unlitAlphaInstance, castShadows = false, receiveShadows = false)
            lastAtmoUpdateNs = nowNs
        }
    }

    private fun syncDynamicSceneEntities(st: WorldRenderState, atmo: AtmosphereLightingState) {
        var boxIdx = 0
        var sphIdx = 0
        var cryIdx = 0
        var emsIdx = 0
        var shdIdx = 0

        fun nextBox(): PooledRenderable {
            while (boxPool.size <= boxIdx) {
                val mi = materials.newBodyInstance()
                boxPool.add(PooledRenderable(helper.createRenderableEntity(unitBox, mi, true, true), mi))
            }
            return boxPool[boxIdx++]
        }

        fun nextSphere(): PooledRenderable {
            while (spherePool.size <= sphIdx) {
                val mi = materials.newBodyInstance()
                spherePool.add(PooledRenderable(helper.createRenderableEntity(unitSphere, mi, true, true), mi))
            }
            return spherePool[sphIdx++]
        }

        fun nextCrystal(): PooledRenderable {
            while (crystalPool.size <= cryIdx) {
                val mi = materials.newBodyInstance()
                crystalPool.add(PooledRenderable(helper.createRenderableEntity(unitCrystal, mi, true, true), mi))
            }
            return crystalPool[cryIdx++]
        }

        fun nextEmissive(): PooledRenderable {
            while (emissivePool.size <= emsIdx) {
                val mi = materials.newEmissiveInstance()
                emissivePool.add(PooledRenderable(helper.createRenderableEntity(unitSphere, mi, false, false), mi))
            }
            return emissivePool[emsIdx++]
        }

        fun addContactShadow(x: Float, z: Float, groundY: Float, radius: Float) {
            while (shadowPool.size <= shdIdx) {
                shadowPool.add(helper.createRenderableEntity(unitShadowDisc, materials.unlitAlphaInstance, false, false))
            }
            helper.setEntityTransform(shadowPool[shdIdx++], Vec3(x, groundY + 0.08f, z), Vec3(radius * 2f, 1f, radius * 2f))
        }

        // 1. Physics Bodies + Buildings + Portals
        for (body in st.bodies.take(st.quality.maxVisibleBodies)) {
            val scale = body.size * (body.scaleMultiplier * st.env.objectScaleMultiplier)
            val isSel = body.id == st.selectedBodyId
            val item = when (body.shape) {
                BodyShape.SPHERE -> nextSphere()
                BodyShape.CRYSTAL, BodyShape.PRISM -> nextCrystal()
                else -> nextBox()
            }
            materials.applyBodyPbr(item.matInstance, body, isSel)
            helper.setEntityTransform(item.entity, body.position, scale)

            if (!body.id.startsWith("bldg_")) {
                val gy = WorldGenerator.sampleTerrainHeight(st.worldSeed, body.position.x, body.position.z, st.terrainDeltas)
                addContactShadow(body.position.x, body.position.z, gy, max(scale.x, scale.z) * 0.65f)
            }
        }

        // 2. Traffic Lights + Street Lamp Poles + Emissive Bulbs
        for (tl in st.trafficLights) {
            val pole = nextBox()
            materials.applySolidPbr(pole.matInstance, 0xFF334155, metallic = 0.75f, roughness = 0.35f)
            helper.setEntityTransform(pole.entity, Vec3(tl.x + 4.8f, 2.6f, tl.z + 4.8f), Vec3(0.28f, 5.2f, 0.28f))

            val arm = nextBox()
            materials.applySolidPbr(arm.matInstance, 0xFF475569, metallic = 0.75f, roughness = 0.35f)
            helper.setEntityTransform(arm.entity, Vec3(tl.x + 2.9f, 5.05f, tl.z + 4.8f), Vec3(3.8f, 0.22f, 0.22f))

            val nsBulb = nextEmissive()
            val nsCol = when (tl.phase) {
                SignalPhase.NS_GREEN -> Triple(0.1f, 2.2f, 0.35f)
                SignalPhase.NS_YELLOW -> Triple(2.4f, 1.8f, 0.1f)
                else -> Triple(2.4f, 0.15f, 0.15f)
            }
            nsBulb.matInstance.setParameter("color", nsCol.first, nsCol.second, nsCol.third, 1f)
            helper.setEntityTransform(nsBulb.entity, Vec3(tl.x + 1.2f, 4.9f, tl.z + 4.8f), Vec3(0.55f, 0.55f, 0.55f))

            val ewBulb = nextEmissive()
            val ewCol = when (tl.phase) {
                SignalPhase.EW_GREEN -> Triple(0.1f, 2.2f, 0.35f)
                SignalPhase.EW_YELLOW -> Triple(2.4f, 1.8f, 0.1f)
                else -> Triple(2.4f, 0.15f, 0.15f)
            }
            ewBulb.matInstance.setParameter("color", ewCol.first, ewCol.second, ewCol.third, 1f)
            helper.setEntityTransform(ewBulb.entity, Vec3(tl.x + 2.0f, 4.9f, tl.z + 4.8f), Vec3(0.55f, 0.55f, 0.55f))

            if (atmo.streetLightsEnabled) {
                val lampGlow = nextEmissive()
                lampGlow.matInstance.setParameter("color", 2.2f, 1.6f, 0.75f, 1f)
                helper.setEntityTransform(lampGlow.entity, Vec3(tl.x + 4.8f, 5.45f, tl.z + 4.8f), Vec3(0.62f, 0.42f, 0.62f))
            }
        }

        // 3. Living Vehicles + Headlights + Taillights + Contact Shadows
        for (car in st.vehicles) {
            val isNs = car.axis == RoadAxis.NORTH_SOUTH && !car.isDrivenByPlayer
            val bodyHull = nextBox()
            materials.applySolidPbr(bodyHull.matInstance, car.kind.colorHex, metallic = 0.72f, roughness = 0.22f, clearCoat = 0.9f)
            helper.setEntityTransform(
                bodyHull.entity,
                car.position - Vec3(0f, car.kind.height * 0.12f, 0f),
                Vec3(car.kind.width, car.kind.height * 0.55f, car.kind.length),
                yawDeg = car.yawDegrees
            )

            val cabin = nextBox()
            materials.applySolidPbr(cabin.matInstance, 0xFF0F172A, metallic = 0.15f, roughness = 0.08f, clearCoat = 0.95f)
            helper.setEntityTransform(
                cabin.entity,
                car.position + Vec3(0f, car.kind.height * 0.32f, 0f),
                Vec3(car.kind.width * 0.82f, car.kind.height * 0.42f, car.kind.length * 0.52f),
                yawDeg = car.yawDegrees
            )

            val yr = Math.toRadians(car.yawDegrees.toDouble())
            val fx = sin(yr).toFloat()
            val fz = cos(yr).toFloat()
            val rx = cos(yr).toFloat()
            val rz = -sin(yr).toFloat()
            val hlGlow = if (atmo.headlightsEnabled || car.isDrivenByPlayer) 2.8f else 0.75f
            for (side in listOf(-1f, 1f)) {
                val hl = nextEmissive()
                hl.matInstance.setParameter("color", hlGlow, hlGlow * 0.95f, hlGlow * 0.75f, 1f)
                val hx = car.position.x + fx * (car.kind.length * 0.5f) + rx * (side * car.kind.width * 0.34f)
                val hz = car.position.z + fz * (car.kind.length * 0.5f) + rz * (side * car.kind.width * 0.34f)
                helper.setEntityTransform(hl.entity, Vec3(hx, car.position.y - 0.1f, hz), Vec3(0.26f, 0.22f, 0.22f))

                val tl = nextEmissive()
                val brakeBoost = if (car.speed < 0.6f) 2.5f else 0.9f
                tl.matInstance.setParameter("color", brakeBoost, 0.08f, 0.08f, 1f)
                val tx = car.position.x - fx * (car.kind.length * 0.5f) + rx * (side * car.kind.width * 0.34f)
                val tz = car.position.z - fz * (car.kind.length * 0.5f) + rz * (side * car.kind.width * 0.34f)
                helper.setEntityTransform(tl.entity, Vec3(tx, car.position.y - 0.05f, tz), Vec3(0.24f, 0.2f, 0.2f))
            }

            addContactShadow(car.position.x, car.position.z, 0.03f, max(car.kind.width, car.kind.length) * (if (isNs) 0.55f else 0.55f))
        }

        // 4. Citizens, Peer Players & Player Avatar
        for (c in st.citizens) {
            val torso = nextBox()
            materials.applySolidPbr(torso.matInstance, c.role.shirtColorHex, metallic = 0.05f, roughness = 0.65f, emissiveBoost = if (c.isStaticNpc) 0.25f else 0f)
            helper.setEntityTransform(torso.entity, c.position + Vec3(0f, 0.05f, 0f), Vec3(0.55f, 1.05f, 0.38f))
            val head = nextSphere()
            materials.applySolidPbr(head.matInstance, 0xFFFDE68A, metallic = 0.0f, roughness = 0.55f)
            helper.setEntityTransform(head.entity, c.position + Vec3(0f, 0.78f, 0f), Vec3(0.42f, 0.42f, 0.42f))
            addContactShadow(c.position.x, c.position.z, 0.03f, 0.55f)
        }
        for (peer in st.peers) {
            val torso = nextBox()
            materials.applySolidPbr(torso.matInstance, 0xFF10B981, metallic = 0.1f, roughness = 0.45f, emissiveBoost = 0.35f)
            helper.setEntityTransform(torso.entity, peer.position + Vec3(0f, 0.9f, 0f), Vec3(0.6f, 1.1f, 0.42f))
            val head = nextSphere()
            materials.applySolidPbr(head.matInstance, 0xFFFDE68A, metallic = 0f, roughness = 0.5f)
            helper.setEntityTransform(head.entity, peer.position + Vec3(0f, 1.65f, 0f), Vec3(0.44f, 0.44f, 0.44f))
        }
        if (st.cameraMode != CameraMode.FIRST_PERSON) {
            val torso = nextBox()
            materials.applySolidPbr(torso.matInstance, 0xFF00F0FF, metallic = 0.25f, roughness = 0.32f, emissiveBoost = 0.35f)
            helper.setEntityTransform(torso.entity, st.player.position + Vec3(0f, 0.05f, 0f), Vec3(0.58f, 1.08f, 0.4f), st.player.yawDegrees)
            val head = nextSphere()
            materials.applySolidPbr(head.matInstance, 0xFFFDE68A, metallic = 0f, roughness = 0.5f)
            helper.setEntityTransform(head.entity, st.player.position + Vec3(0f, 0.8f, 0f), Vec3(0.44f, 0.44f, 0.44f))
            val pGy = WorldGenerator.sampleTerrainHeight(st.worldSeed, st.player.position.x, st.player.position.z, st.terrainDeltas)
            addContactShadow(st.player.position.x, st.player.position.z, pGy, 0.62f)
        }

        // 5. Discovery & Note Beacons
        for (d in st.discoveries) {
            val b = nextEmissive()
            if (d.discovered) b.matInstance.setParameter("color", 0.2f, 2.2f, 1.1f, 1f)
            else b.matInstance.setParameter("color", 2.4f, 1.6f, 0.2f, 1f)
            helper.setEntityTransform(b.entity, d.position + Vec3(0f, 2.4f + sin(animTime * 2f) * 0.3f, 0f), Vec3(0.55f, 0.55f, 0.55f))
        }

        // Hide unused pooled entities far below world horizon
        val park = Vec3(0f, -999f, 0f)
        val tiny = Vec3(0.01f, 0.01f, 0.01f)
        for (i in boxIdx until boxPool.size) helper.setEntityTransform(boxPool[i].entity, park, tiny)
        for (i in sphIdx until spherePool.size) helper.setEntityTransform(spherePool[i].entity, park, tiny)
        for (i in cryIdx until crystalPool.size) helper.setEntityTransform(crystalPool[i].entity, park, tiny)
        for (i in emsIdx until emissivePool.size) helper.setEntityTransform(emissivePool[i].entity, park, tiny)
        for (i in shdIdx until shadowPool.size) helper.setEntityTransform(shadowPool[i], park, tiny)
    }

    fun pickNearestTarget(tapX: Float, tapY: Float, viewW: Float, viewH: Float, st: WorldRenderState): String? {
        if (viewW <= 1f || viewH <= 1f) return null
        val yawRad = Math.toRadians((if (st.cameraMode == CameraMode.CINEMATIC) st.player.yawDegrees + animTime * 14f else st.player.yawDegrees).toDouble())
        val cosY = cos(yawRad).toFloat(); val sinY = sin(yawRad).toFloat()
        val fwd = (camTarget - camPos).normalized()
        val right = Vec3(fwd.z, 0f, -fwd.x).normalized()
        val up = Vec3(
            right.y * fwd.z - right.z * fwd.y,
            right.z * fwd.x - right.x * fwd.z,
            right.x * fwd.y - right.y * fwd.x
        ).normalized()
        val fovTan = kotlin.math.tan(Math.toRadians(28.0)).toFloat()
        val aspect = viewW / viewH
        val nx = (tapX / viewW) * 2f - 1f
        val ny = 1f - (tapY / viewH) * 2f
        val rayDir = (fwd + right * (nx * fovTan * aspect) + up * (ny * fovTan)).normalized()

        var bestId: String? = null
        var bestDist = 90f

        fun checkCandidate(id: String, pos: Vec3, radius: Float) {
            val to = pos - camPos
            val t = to.dot(rayDir)
            if (t <= 0.4f || t >= bestDist) return
            val closest = camPos + rayDir * t
            val dSq = (pos - closest).lengthSq()
            if (dSq <= radius * radius) {
                bestDist = t
                bestId = id
            }
        }

        for (b in st.bodies.take(st.quality.maxVisibleBodies)) {
            val r = max(b.size.x, max(b.size.y, b.size.z)) * 0.72f
            checkCandidate(b.id, b.position, r)
        }
        for (car in st.vehicles) checkCandidate("vehicle:${car.id}", car.position, 2.4f)
        for (c in st.citizens) checkCandidate("citizen:${c.id}", c.position, 1.3f)
        return bestId
    }

    fun destroy() {
        if (disposed) return
        disposed = true
        Choreographer.getInstance().removeFrameCallback(this)
        uiHelper.detach()
        displayHelper.detach()
        if (sunLightEntity != 0) helper.destroyEntity(sunLightEntity)
        if (headlightEntity != 0) helper.destroyEntity(headlightEntity)
        streetLightEntities.forEach { helper.destroyEntity(it) }
        listOf(roadsEntity, terrainEntity, vegEntity, waterEntity, atmoEntity).forEach { helper.destroyEntity(it) }
        boxPool.forEach { helper.destroyEntity(it.entity) }
        spherePool.forEach { helper.destroyEntity(it.entity) }
        crystalPool.forEach { helper.destroyEntity(it.entity) }
        emissivePool.forEach { helper.destroyEntity(it.entity) }
        shadowPool.forEach { helper.destroyEntity(it) }
        listOf(unitBox, unitSphere, unitCrystal, unitShadowDisc, roadsMesh, terrainMesh, vegMesh, waterMesh, atmoMesh).forEach {
            it?.destroy(engine)
        }
        helper.destroy()
        materials.destroyAll()
        swapChain?.let { runCatching { engine.destroySwapChain(it) } }
        runCatching { engine.destroyRenderer(renderer) }
        runCatching { engine.destroyView(view) }
        runCatching { engine.destroyScene(scene) }
        runCatching { engine.destroyCameraComponent(cameraEntity); EntityManager.get().destroy(cameraEntity) }
        runCatching { engine.destroy() }
    }
}
