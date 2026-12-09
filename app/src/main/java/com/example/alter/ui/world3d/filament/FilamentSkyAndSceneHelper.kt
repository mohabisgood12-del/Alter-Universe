package com.example.alter.ui.world3d.filament

import android.opengl.Matrix
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.render.AtmosphereLightingState
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/**
 * Manages procedural atmospheric cubemap generation (`Skybox` + `IndirectLight` IBL),
 * ACES / Bloom / SSAO / Fog / Vignette post-processing configuration, and matrix transform pooling.
 */
class FilamentSkyAndSceneHelper(
    private val engine: Engine,
    private val scene: Scene,
    private val view: View
) {
    private var skyCubemap: Texture? = null
    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null
    private var colorGrading: ColorGrading? = null

    private val scratchMatrix = FloatArray(16)
    private var lastSignature: String = ""

    fun applyAtmosphereAndPostProcessing(atmo: AtmosphereLightingState) {
        val sig = "${atmo.skyZenithRgb.hashCode()}_${atmo.skyHorizonRgb.hashCode()}_${atmo.fogDensity}_${atmo.bloomStrength}_${atmo.aoEnabled}_${atmo.vignetteMidPoint}"
        if (sig == lastSignature) return
        lastSignature = sig

        updateProceduralSkyCubemapAndIbl(atmo)

        val cg = ColorGrading.Builder()
            .toneMapper(ToneMapper.ACES())
            .contrast(1.06f)
            .saturation(if (atmo.nightFactor > 0.5f) 1.05f else 1.12f)
            .build(engine)
        colorGrading?.let { old -> runCatching { engine.destroyColorGrading(old) } }
        colorGrading = cg
        view.colorGrading = cg

        view.bloomOptions = View.BloomOptions().apply {
            enabled = atmo.bloomStrength > 0.02f
            strength = atmo.bloomStrength
            resolution = 360
            threshold = true
            highlight = 1.0f
            quality = View.QualityLevel.MEDIUM
        }

        view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
            enabled = atmo.aoEnabled
            radius = 0.55f
            power = 1.1f
            intensity = 1.15f
            quality = View.QualityLevel.MEDIUM
        }

        view.vignetteOptions = View.VignetteOptions().apply {
            enabled = true
            midPoint = atmo.vignetteMidPoint
            roundness = 0.55f
            feather = 0.55f
            color = floatArrayOf(0f, 0f, 0.02f, 1f)
        }

        view.fogOptions = View.FogOptions().apply {
            enabled = atmo.fogDensity > 0.0005f
            distance = atmo.fogStartDistance
            maximumOpacity = 0.88f
            height = 0f
            heightFalloff = 0.045f
            density = atmo.fogDensity
            color = floatArrayOf(atmo.fogColorRgb.first, atmo.fogColorRgb.second, atmo.fogColorRgb.third)
        }

        view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
            enabled = true
            minScale = 0.65f
            maxScale = 1.0f
            sharpness = 0.85f
            quality = View.QualityLevel.MEDIUM
        }
    }

    private fun updateProceduralSkyCubemapAndIbl(atmo: AtmosphereLightingState) {
        val faceSize = 16
        val bytesPerFace = faceSize * faceSize * 4
        val buf = ByteBuffer.allocateDirect(bytesPerFace * 6).order(ByteOrder.nativeOrder())
        val offsets = IntArray(6) { it * bytesPerFace }

        val zR = linearToSrgbByte(atmo.skyZenithRgb.first)
        val zG = linearToSrgbByte(atmo.skyZenithRgb.second)
        val zB = linearToSrgbByte(atmo.skyZenithRgb.third)
        val hR = linearToSrgbByte(atmo.skyHorizonRgb.first)
        val hG = linearToSrgbByte(atmo.skyHorizonRgb.second)
        val hB = linearToSrgbByte(atmo.skyHorizonRgb.third)
        val gR = (hR * 0.35f).toInt().coerceIn(0, 255)
        val gG = (hG * 0.35f).toInt().coerceIn(0, 255)
        val gB = (hB * 0.42f).toInt().coerceIn(0, 255)

        // Face order in Filament cubemap: +X, -X, +Y (top), -Y (bottom), +Z, -Z
        for (face in 0 until 6) {
            for (y in 0 until faceSize) {
                val v = 1f - (y.toFloat() / (faceSize - 1)) // top=1, bottom=0
                for (x in 0 until faceSize) {
                    val (r, g, b) = when (face) {
                        2 -> Triple(zR, zG, zB) // +Y sky zenith
                        3 -> Triple(gR, gG, gB) // -Y ground bounce
                        else -> {
                            val skyT = ((v - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            val groundT = ((0.35f - v) / 0.35f).coerceIn(0f, 1f)
                            if (v >= 0.35f) {
                                Triple(
                                    (hR + (zR - hR) * skyT).toInt(),
                                    (hG + (zG - hG) * skyT).toInt(),
                                    (hB + (zB - hB) * skyT).toInt()
                                )
                            } else {
                                Triple(
                                    (hR + (gR - hR) * groundT).toInt(),
                                    (hG + (gG - hG) * groundT).toInt(),
                                    (hB + (gB - hB) * groundT).toInt()
                                )
                            }
                        }
                    }
                    buf.put(r.coerceIn(0, 255).toByte())
                    buf.put(g.coerceIn(0, 255).toByte())
                    buf.put(b.coerceIn(0, 255).toByte())
                    buf.put(255.toByte())
                }
            }
        }
        buf.flip()

        val tex = Texture.Builder()
            .width(faceSize)
            .height(faceSize)
            .levels(1)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.RGBA8)
            .build(engine)
        val pbd = Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE)
        @Suppress("DEPRECATION") // Filament 1.66.0 cubemap face-offset API
        tex.setImage(engine, 0, pbd, offsets)

        val newSkybox = Skybox.Builder()
            .environment(tex)
            .showSun(true)
            .intensity(atmo.ambientIntensityLux * 1.15f)
            .build(engine)

        // 3-band spherical harmonics irradiance matching sky/ground colors
        val avgR = (atmo.skyZenithRgb.first + atmo.skyHorizonRgb.first * 2f) / 3f
        val avgG = (atmo.skyZenithRgb.second + atmo.skyHorizonRgb.second * 2f) / 3f
        val avgB = (atmo.skyZenithRgb.third + atmo.skyHorizonRgb.third * 2f) / 3f
        val diffR = (atmo.skyZenithRgb.first - atmo.skyHorizonRgb.first * 0.4f) * 0.25f
        val diffG = (atmo.skyZenithRgb.second - atmo.skyHorizonRgb.second * 0.4f) * 0.25f
        val diffB = (atmo.skyZenithRgb.third - atmo.skyHorizonRgb.third * 0.4f) * 0.25f
        val sh = FloatArray(27).apply {
            this[0] = avgR; this[1] = avgG; this[2] = avgB
            this[3] = diffR; this[4] = diffG; this[5] = diffB
        }

        val newIbl = IndirectLight.Builder()
            .reflections(tex)
            .irradiance(3, sh)
            .intensity(atmo.ambientIntensityLux)
            .build(engine)

        scene.skybox = newSkybox
        scene.indirectLight = newIbl

        skybox?.let { runCatching { engine.destroySkybox(it) } }
        indirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        skyCubemap?.let { runCatching { engine.destroyTexture(it) } }

        skyCubemap = tex
        skybox = newSkybox
        indirectLight = newIbl
    }

    fun setEntityTransform(entity: Int, pos: Vec3, scale: Vec3, yawDeg: Float = 0f) {
        Matrix.setIdentityM(scratchMatrix, 0)
        Matrix.translateM(scratchMatrix, 0, pos.x, pos.y, pos.z)
        if (yawDeg != 0f) {
            Matrix.rotateM(scratchMatrix, 0, yawDeg, 0f, 1f, 0f)
        }
        Matrix.scaleM(scratchMatrix, 0, scale.x, scale.y, scale.z)
        val tm = engine.transformManager
        val inst = if (tm.hasComponent(entity)) tm.getInstance(entity) else tm.create(entity)
        tm.setTransform(inst, scratchMatrix)
    }

    fun createRenderableEntity(
        mesh: MeshBuffers,
        materialInstance: MaterialInstance,
        castShadows: Boolean,
        receiveShadows: Boolean
    ): Int {
        val entity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(mesh.boundingBox)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, mesh.vertexBuffer, mesh.indexBuffer, 0, mesh.indexCount)
            .material(0, materialInstance)
            .culling(false)
            .castShadows(castShadows)
            .receiveShadows(receiveShadows)
            .build(engine, entity)
        engine.transformManager.create(entity)
        scene.addEntity(entity)
        return entity
    }

    fun destroyEntity(entity: Int) {
        if (entity == 0) return
        runCatching {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
    }

    fun destroy() {
        colorGrading?.let { runCatching { engine.destroyColorGrading(it) } }
        skybox?.let { runCatching { engine.destroySkybox(it) } }
        indirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        skyCubemap?.let { runCatching { engine.destroyTexture(it) } }
        colorGrading = null
        skybox = null
        indirectLight = null
        skyCubemap = null
    }

    private fun linearToSrgbByte(linear: Float): Int =
        (linear.coerceIn(0f, 1f).pow(1f / 2.2f) * 255f).toInt()
}
