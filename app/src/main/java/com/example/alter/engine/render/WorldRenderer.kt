package com.example.alter.engine.render

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsConstraint
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.physics.WeatherMode
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.DiscoveryRecord
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.PeerPlayer
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.TrafficLightNode
import com.example.alter.engine.world.TrafficVehicle
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WorldCitizen
import com.example.alter.engine.world.WorldNote
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Rendering tier derived from [GraphicsQuality].
 *
 * Engine Selection Rationale:
 * ALTER uses **Google Filament** (`filament-android` + `filamat-android`) behind [WorldRenderer]
 * for MEDIUM / HIGH / ULTRA tiers, while preserving the lightweight Jetpack Compose Canvas
 * implementation as [RenderTier.LOW_CANVAS] fallback (for battery-saver devices and JVM tests).
 *
 * Why Google Filament over alternatives:
 * - **Filament vs. Raw OpenGL ES 3.0**: Filament provides a production-tested metallic-roughness PBR
 *   pipeline, ACES filmic tone-mapping (`ColorGrading`), HDR Bloom, screen-space ambient occlusion
 *   (`AmbientOcclusionOptions`), cascaded directional shadows, and `FogOptions` natively in Kotlin
 *   without maintaining thousands of lines of fragile custom GLSL shaders.
 * - **Filament vs. Sceneform**: Sceneform is archived/unmaintained; Filament is actively maintained
 *   by Google with first-party Jetpack / `SurfaceView` / `UiHelper` integration and runtime
 *   `MaterialBuilder` (`filamat-android`) compilation.
 * - **Filament vs. Rajawali / jPCT-AE**: Those engines lack native PBR energy conservation, ACES
 *   color grading, cascaded shadow splits, and SSAO.
 */
enum class RenderTier {
    LOW_CANVAS,
    FILAMENT_MEDIUM,
    FILAMENT_HIGH,
    FILAMENT_ULTRA
}

fun GraphicsQuality.toRenderTier(): RenderTier = when (this) {
    GraphicsQuality.LOW -> RenderTier.LOW_CANVAS
    GraphicsQuality.MEDIUM -> RenderTier.FILAMENT_MEDIUM
    GraphicsQuality.HIGH -> RenderTier.FILAMENT_HIGH
    GraphicsQuality.ULTRA -> RenderTier.FILAMENT_ULTRA
}

data class WorldRenderState(
    val worldSeed: Long,
    val terrainDeltas: List<TerrainDelta>,
    val bodies: List<PhysicsBody>,
    val constraints: List<PhysicsConstraint>,
    val trafficLights: List<TrafficLightNode>,
    val vehicles: List<TrafficVehicle>,
    val citizens: List<WorldCitizen>,
    val env: PhysicsEnvironment,
    val player: PlayerAvatarPhysics,
    val peers: List<PeerPlayer>,
    val notes: List<WorldNote>,
    val discoveries: List<DiscoveryRecord>,
    val cameraMode: CameraMode,
    val visualTheme: VisualThemeMode,
    val quality: GraphicsQuality,
    val timeOfDayHours: Float,
    val selectedBodyId: String?,
    val isGrabToolActive: Boolean,
    val lastShockwaveTimeMs: Long
)

data class WorldRenderCallbacks(
    val onCameraDrag: (Float, Float) -> Unit,
    val onSelectBody: (String?) -> Unit,
    val onFlingBody: (String, Vec3) -> Unit
)

data class AtmosphereLightingState(
    val timeOfDayHours: Float,
    val sunElevationDeg: Float,
    val sunDirectionToSky: Vec3,
    val sunLightDirectionToGround: Vec3,
    val sunColorRgb: Triple<Float, Float, Float>,
    val sunIntensityLux: Float,
    val ambientIntensityLux: Float,
    val skyZenithRgb: Triple<Float, Float, Float>,
    val skyHorizonRgb: Triple<Float, Float, Float>,
    val fogColorRgb: Triple<Float, Float, Float>,
    val fogDensity: Float,
    val fogStartDistance: Float,
    val bloomStrength: Float,
    val aoEnabled: Boolean,
    val vignetteMidPoint: Float,
    val starVisibility: Float,
    val goldenHourFactor: Float,
    val nightFactor: Float,
    val lightShaftIntensity: Float,
    val roadWetness: Float,
    val rainIntensity: Float,
    val streetLightsEnabled: Boolean,
    val headlightsEnabled: Boolean,
    val shadowCascades: Int,
    val shadowMapSize: Int
)

object AtmosphereLightingCalculator {

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun lerpRgb(
        a: Triple<Float, Float, Float>,
        b: Triple<Float, Float, Float>,
        t: Float
    ): Triple<Float, Float, Float> = Triple(
        lerp(a.first, b.first, t),
        lerp(a.second, b.second, t),
        lerp(a.third, b.third, t)
    )

    fun compute(
        timeOfDayHours: Float,
        env: PhysicsEnvironment,
        visualTheme: VisualThemeMode,
        quality: GraphicsQuality
    ): AtmosphereLightingState {
        val h = ((timeOfDayHours % 24f) + 24f) % 24f
        val effectiveHour = if (env.weatherMode == WeatherMode.ETERNAL_NIGHT) 23.0f else h

        // Sun rises around 6:00, peaks at 12:00 (~72 deg), sets around 18:00
        val solarPhase = ((effectiveHour - 6f) / 12f) * PI.toFloat()
        val sunElevationRad = sin(solarPhase) * 1.18f // ~67.6 deg max
        val sunElevationDeg = Math.toDegrees(sunElevationRad.toDouble()).toFloat()
        val sunAzimuthRad = ((effectiveHour - 6f) / 24f) * (2f * PI.toFloat())

        val sunSkyRaw = Vec3(
            x = cos(sunElevationRad) * cos(sunAzimuthRad),
            y = max(sin(sunElevationRad), -0.35f),
            z = cos(sunElevationRad) * sin(sunAzimuthRad)
        ).normalized()
        // Keep active shadow caster above horizon (switches smoothly to moonlight at night)
        val nightFactor = when {
            env.weatherMode == WeatherMode.ETERNAL_NIGHT -> 1.0f
            sunElevationDeg >= 10f -> 0f
            sunElevationDeg <= -8f -> 1f
            else -> ((10f - sunElevationDeg) / 18f).coerceIn(0f, 1f)
        }
        val goldenHourFactor = if (env.weatherMode == WeatherMode.ETERNAL_NIGHT) {
            0f
        } else {
            max(
                (1f - kotlin.math.abs(effectiveHour - 6.6f) / 1.5f).coerceIn(0f, 1f),
                (1f - kotlin.math.abs(effectiveHour - 18.0f) / 1.5f).coerceIn(0f, 1f)
            )
        }

        val activeCasterToSky = if (nightFactor > 0.55f) {
            Vec3(-0.38f, 0.72f, -0.58f).normalized()
        } else {
            Vec3(sunSkyRaw.x, max(sunSkyRaw.y, 0.16f), sunSkyRaw.z).normalized()
        }
        val activeCasterToGround = activeCasterToSky * -1f

        // Base sky colors across Noon / Golden Hour / Night
        val dayZenith = Triple(0.11f, 0.34f, 0.68f)
        val dayHorizon = Triple(0.56f, 0.77f, 0.96f)
        val goldenZenith = Triple(0.18f, 0.21f, 0.44f)
        val goldenHorizon = Triple(0.97f, 0.56f, 0.30f)
        val nightZenith = Triple(0.015f, 0.025f, 0.065f)
        val nightHorizon = Triple(0.055f, 0.085f, 0.175f)

        var zenith = lerpRgb(dayZenith, goldenZenith, goldenHourFactor)
        zenith = lerpRgb(zenith, nightZenith, nightFactor)
        var horizon = lerpRgb(dayHorizon, goldenHorizon, goldenHourFactor)
        horizon = lerpRgb(horizon, nightHorizon, nightFactor)

        // Weather overrides
        var rainIntensity = 0f
        var roadWetness = 0f
        var fogDensity = lerp(0.0028f, 0.0052f, max(goldenHourFactor, nightFactor))
        var fogStart = lerp(55f, 34f, max(goldenHourFactor, nightFactor))
        var fogColor = horizon

        when (env.weatherMode) {
            WeatherMode.ENDLESS_RAIN -> {
                rainIntensity = 1.0f
                roadWetness = 0.94f
                zenith = lerpRgb(zenith, Triple(0.14f, 0.19f, 0.27f), 0.72f)
                horizon = lerpRgb(horizon, Triple(0.30f, 0.39f, 0.48f), 0.76f)
                fogColor = horizon
                fogDensity = 0.014f
                fogStart = 18f
            }
            WeatherMode.TOXIC_FOG -> {
                zenith = Triple(0.05f, 0.18f, 0.14f)
                horizon = Triple(0.14f, 0.44f, 0.32f)
                fogColor = horizon
                fogDensity = 0.026f
                fogStart = 10f
            }
            WeatherMode.SOLAR_AURORA -> {
                zenith = Triple(0.10f, 0.08f, 0.28f)
                horizon = Triple(0.20f, 0.76f, 0.62f)
                fogColor = Triple(0.16f, 0.45f, 0.42f)
                fogDensity = 0.006f
            }
            WeatherMode.MAGNETIC_STORM -> {
                roadWetness = 0.45f
                zenith = Triple(0.12f, 0.07f, 0.24f)
                horizon = Triple(0.45f, 0.18f, 0.56f)
                fogColor = horizon
                fogDensity = 0.011f
                fogStart = 22f
            }
            WeatherMode.CORRUPTION_SPORE -> {
                zenith = Triple(0.16f, 0.03f, 0.14f)
                horizon = Triple(0.55f, 0.10f, 0.32f)
                fogColor = horizon
                fogDensity = 0.016f
                fogStart = 16f
            }
            WeatherMode.CLEAR_TWILIGHT, WeatherMode.ETERNAL_NIGHT -> Unit
        }

        if (visualTheme == VisualThemeMode.SURREAL_EXPERIMENTAL) {
            zenith = lerpRgb(zenith, Triple(0.24f, 0.05f, 0.42f), 0.55f)
            horizon = lerpRgb(horizon, Triple(0.75f, 0.18f, 0.66f), 0.45f)
        }

        val sunDayRgb = Triple(1.0f, 0.97f, 0.92f)
        val sunGoldenRgb = Triple(1.0f, 0.58f, 0.26f)
        val moonRgb = Triple(0.58f, 0.74f, 1.0f)
        var casterRgb = lerpRgb(sunDayRgb, sunGoldenRgb, goldenHourFactor)
        casterRgb = lerpRgb(casterRgb, moonRgb, nightFactor)
        if (env.weatherMode == WeatherMode.ENDLESS_RAIN) {
            casterRgb = lerpRgb(casterRgb, Triple(0.72f, 0.80f, 0.90f), 0.55f)
        }

        val lightDrop = (1f - env.lightAbsorption.coerceIn(0f, 0.85f))
        val sunLux = lerp(98_000f, 18_500f, nightFactor) * (1f - rainIntensity * 0.48f) * lightDrop
        val ambientLux = lerp(26_000f, 6_500f, nightFactor) * lightDrop

        val bloomStrength = when (quality) {
            GraphicsQuality.LOW -> 0f
            GraphicsQuality.MEDIUM -> lerp(0.14f, 0.28f, max(goldenHourFactor, nightFactor))
            GraphicsQuality.HIGH, GraphicsQuality.ULTRA -> lerp(0.20f, 0.38f, max(goldenHourFactor, nightFactor))
        } + if (env.weatherMode == WeatherMode.SOLAR_AURORA) 0.12f else 0f

        val cascades = when (quality) {
            GraphicsQuality.ULTRA, GraphicsQuality.HIGH -> 3
            GraphicsQuality.MEDIUM -> 1
            GraphicsQuality.LOW -> 1
        }
        val mapSize = if (quality == GraphicsQuality.ULTRA) 2048 else 1024

        return AtmosphereLightingState(
            timeOfDayHours = effectiveHour,
            sunElevationDeg = sunElevationDeg,
            sunDirectionToSky = activeCasterToSky,
            sunLightDirectionToGround = activeCasterToGround,
            sunColorRgb = casterRgb,
            sunIntensityLux = sunLux,
            ambientIntensityLux = ambientLux,
            skyZenithRgb = zenith,
            skyHorizonRgb = horizon,
            fogColorRgb = fogColor,
            fogDensity = fogDensity,
            fogStartDistance = fogStart,
            bloomStrength = bloomStrength.coerceIn(0f, 0.6f),
            aoEnabled = quality == GraphicsQuality.HIGH || quality == GraphicsQuality.ULTRA,
            vignetteMidPoint = lerp(0.52f, 0.44f, nightFactor),
            starVisibility = max(nightFactor, if (env.weatherMode == WeatherMode.SOLAR_AURORA) 0.7f else 0f),
            goldenHourFactor = goldenHourFactor,
            nightFactor = nightFactor,
            lightShaftIntensity = goldenHourFactor * (1f - rainIntensity * 0.7f),
            roadWetness = max(roadWetness, if (env.liquidGroundFactor > 0f) 1f else 0f),
            rainIntensity = rainIntensity,
            streetLightsEnabled = nightFactor > 0.35f || env.lightAbsorption > 0.35f,
            headlightsEnabled = nightFactor > 0.30f || rainIntensity > 0.5f,
            shadowCascades = cascades,
            shadowMapSize = mapSize
        )
    }
}

interface WorldRenderer {
    val tier: RenderTier
    val rendererName: String

    @Composable
    fun Viewport(
        state: WorldRenderState,
        callbacks: WorldRenderCallbacks,
        modifier: Modifier
    )
}
