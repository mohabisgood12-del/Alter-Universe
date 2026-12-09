package com.example.alter.ui.world3d.filament

import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.google.android.filament.Engine
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.filamat.MaterialBuilder

/**
 * Runtime-compiled Filament PBR & atmospheric shader library using `filamat-android`.
 * Compiles portable GLSL ES shaders for `TargetApi.OPENGL` / `Platform.MOBILE` on initialization
 * and safely destroys all native [Material] and [MaterialInstance] objects on disposal.
 */
class FilamentMaterialLibrary(private val engine: Engine) {

    data class PbrParams(
        val metallic: Float,
        val roughness: Float,
        val reflectance: Float,
        val clearCoat: Float = 0f,
        val emissiveScale: Float = 0f
    )

    val terrainMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_terrain_triplanar_pbr")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "roughnessBase")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "wetness")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vcol = getColor();
                    vec3 wp = getWorldPosition();
                    vec3 wn = normalize(getWorldGeometricNormalVector());

                    // Triplanar procedural micro-grain across X, Y, Z projections
                    float gx = sin(wp.y * 2.4 + wp.z * 0.9) * 0.5 + 0.5;
                    float gy = sin(wp.x * 1.1) * cos(wp.z * 1.1) * 0.5 + 0.5;
                    float gz = sin(wp.x * 0.9 + wp.y * 2.4) * 0.5 + 0.5;
                    vec3 triW = abs(wn);
                    triW = triW / max(triW.x + triW.y + triW.z, 0.0001);
                    float grain = gx * triW.x + gy * triW.y + gz * triW.z;

                    // Slope-based cliff rock blending
                    float slope = 1.0 - clamp(abs(wn.y), 0.0, 1.0);
                    vec3 cliffCol = vec3(0.24, 0.27, 0.33) * (0.85 + 0.25 * grain);
                    vec3 topCol = vcol.rgb * (0.90 + 0.16 * grain);
                    vec3 albedo = mix(topCol, cliffCol, smoothstep(0.22, 0.58, slope));

                    float wet = clamp(materialParams.wetness, 0.0, 1.0);
                    material.baseColor = vec4(albedo * mix(1.0, 0.68, wet * 0.55), 1.0);
                    material.metallic = 0.02;
                    material.roughness = mix(materialParams.roughnessBase, 0.16, wet);
                    material.reflectance = mix(0.35, 0.85, wet);
                }
                """.trimIndent()
            )
    )

    val roadMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_wet_road_pbr")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "wetness")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vcol = getColor();
                    vec3 wp = getWorldPosition();
                    float puddle = smoothstep(0.15, 0.75, sin(wp.x * 0.27) * cos(wp.z * 0.23) * 0.5 + 0.5);
                    float wet = clamp(materialParams.wetness, 0.0, 1.0) * (0.55 + 0.45 * puddle);
                    material.baseColor = vec4(vcol.rgb * mix(1.0, 0.58, wet), 1.0);
                    material.metallic = 0.04;
                    material.roughness = mix(0.84, 0.10, wet);
                    material.reflectance = mix(0.42, 0.92, wet);
                    material.clearCoat = wet * 0.92;
                    material.clearCoatRoughness = 0.08;
                }
                """.trimIndent()
            )
    )

    val bodyMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_object_pbr")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT3, "baseColor")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "metallic")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "roughness")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "reflectance")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "clearCoat")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT4, "emissive")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = vec4(materialParams.baseColor, 1.0);
                    material.metallic = clamp(materialParams.metallic, 0.0, 1.0);
                    material.roughness = clamp(materialParams.roughness, 0.04, 1.0);
                    material.reflectance = clamp(materialParams.reflectance, 0.0, 1.0);
                    material.clearCoat = clamp(materialParams.clearCoat, 0.0, 1.0);
                    material.emissive = materialParams.emissive;
                }
                """.trimIndent()
            )
    )

    val vertexLitMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_vertex_lit_pbr")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "roughness")
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "metallic")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vcol = getColor();
                    material.baseColor = vec4(vcol.rgb, 1.0);
                    material.roughness = clamp(materialParams.roughness, 0.05, 1.0);
                    material.metallic = clamp(materialParams.metallic, 0.0, 1.0);
                    material.reflectance = 0.45;
                }
                """.trimIndent()
            )
    )

    val waterMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_water_pbr")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.LIT)
            .blending(MaterialBuilder.BlendingMode.TRANSPARENT)
            .culling(MaterialBuilder.CullingMode.NONE)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT, "alphaScale")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vcol = getColor();
                    float foam = clamp(vcol.a, 0.0, 1.0);
                    float viewDot = clamp(abs(dot(getWorldGeometricNormalVector(), getWorldViewVector())), 0.0, 1.0);
                    float invDot = max(1.0 - viewDot, 0.0);
                    float fresnel = invDot * invDot * invDot;
                    float alpha = clamp(mix(0.68, 0.94, fresnel) * materialParams.alphaScale + foam * 0.25, 0.28, 0.96);
                    vec3 col = mix(vcol.rgb, vec3(0.92, 0.98, 1.0), foam * 0.85 + fresnel * 0.22);
                    material.baseColor = vec4(col * alpha, alpha);
                    material.metallic = 0.05;
                    material.roughness = mix(0.06, 0.42, foam);
                    material.reflectance = 0.92;
                    material.clearCoat = 0.85;
                    material.clearCoatRoughness = 0.05;
                }
                """.trimIndent()
            )
    )

    val emissiveMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_emissive_unlit")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.UNLIT)
            .uniformParameter(MaterialBuilder.UniformType.FLOAT4, "color")
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = materialParams.color;
                }
                """.trimIndent()
            )
    )

    val unlitAlphaMaterial: Material = buildMaterial(
        MaterialBuilder()
            .name("alter_unlit_vertex_alpha")
            .platform(MaterialBuilder.Platform.MOBILE)
            .targetApi(MaterialBuilder.TargetApi.OPENGL)
            .shading(MaterialBuilder.Shading.UNLIT)
            .blending(MaterialBuilder.BlendingMode.TRANSPARENT)
            .culling(MaterialBuilder.CullingMode.NONE)
            .depthWrite(false)
            .require(MaterialBuilder.VertexAttribute.COLOR)
            .material(
                """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    vec4 vcol = getColor();
                    material.baseColor = vec4(vcol.rgb * vcol.a, vcol.a);
                }
                """.trimIndent()
            )
    )

    val terrainInstance: MaterialInstance = terrainMaterial.createInstance()
    val roadInstance: MaterialInstance = roadMaterial.createInstance()
    val waterInstance: MaterialInstance = waterMaterial.createInstance()
    val vegetationInstance: MaterialInstance = vertexLitMaterial.createInstance().apply {
        setParameter("roughness", 0.78f)
        setParameter("metallic", 0.0f)
    }
    val unlitAlphaInstance: MaterialInstance = unlitAlphaMaterial.createInstance()

    private val createdInstances = mutableListOf<MaterialInstance>()

    fun pbrFor(kind: MaterialKind): PbrParams = when (kind) {
        MaterialKind.OBSIDIAN -> PbrParams(metallic = 0.08f, roughness = 0.22f, reflectance = 0.72f, clearCoat = 0.35f)
        MaterialKind.TITANIUM -> PbrParams(metallic = 0.88f, roughness = 0.26f, reflectance = 0.82f)
        MaterialKind.RUBBER_ELASTOMER -> PbrParams(metallic = 0.0f, roughness = 0.78f, reflectance = 0.32f)
        MaterialKind.AETHER_CRYSTAL -> PbrParams(metallic = 0.12f, roughness = 0.12f, reflectance = 0.90f, clearCoat = 0.95f, emissiveScale = 0.55f)
        MaterialKind.TIMBER -> PbrParams(metallic = 0.0f, roughness = 0.74f, reflectance = 0.36f)
        MaterialKind.ICE_GLASS -> PbrParams(metallic = 0.05f, roughness = 0.08f, reflectance = 0.94f, clearCoat = 0.92f)
        MaterialKind.FERRO_METAL -> PbrParams(metallic = 0.94f, roughness = 0.32f, reflectance = 0.76f)
        MaterialKind.CORRUPT_MATTER -> PbrParams(metallic = 0.35f, roughness = 0.42f, reflectance = 0.65f, emissiveScale = 0.45f)
        MaterialKind.SOLAR_GOLD -> PbrParams(metallic = 0.96f, roughness = 0.18f, reflectance = 0.90f, emissiveScale = 0.25f)
    }

    fun newBodyInstance(): MaterialInstance =
        bodyMaterial.createInstance().also { createdInstances.add(it) }

    fun newEmissiveInstance(): MaterialInstance =
        emissiveMaterial.createInstance().also { createdInstances.add(it) }

    fun applyBodyPbr(instance: MaterialInstance, body: PhysicsBody, isSelected: Boolean) {
        val (r, g, b) = hexToLinearRgb(body.glowColorHex)
        val p = pbrFor(body.material)
        instance.setParameter("baseColor", r, g, b)
        instance.setParameter("metallic", p.metallic)
        instance.setParameter("roughness", p.roughness)
        instance.setParameter("reflectance", p.reflectance)
        instance.setParameter("clearCoat", p.clearCoat)
        val glowBoost = if (isSelected) 0.95f else p.emissiveScale
        instance.setParameter("emissive", r * glowBoost, g * glowBoost, b * glowBoost, 0f)
    }

    fun applySolidPbr(
        instance: MaterialInstance,
        colorHex: Long,
        metallic: Float = 0.25f,
        roughness: Float = 0.45f,
        clearCoat: Float = 0f,
        emissiveBoost: Float = 0f
    ) {
        val (r, g, b) = hexToLinearRgb(colorHex)
        instance.setParameter("baseColor", r, g, b)
        instance.setParameter("metallic", metallic)
        instance.setParameter("roughness", roughness)
        instance.setParameter("reflectance", 0.55f)
        instance.setParameter("clearCoat", clearCoat)
        instance.setParameter("emissive", r * emissiveBoost, g * emissiveBoost, b * emissiveBoost, 0f)
    }

    fun destroyAll() {
        createdInstances.forEach { runCatching { engine.destroyMaterialInstance(it) } }
        createdInstances.clear()
        listOf(terrainInstance, roadInstance, waterInstance, vegetationInstance, unlitAlphaInstance).forEach {
            runCatching { engine.destroyMaterialInstance(it) }
        }
        listOf(
            terrainMaterial,
            roadMaterial,
            bodyMaterial,
            vertexLitMaterial,
            waterMaterial,
            emissiveMaterial,
            unlitAlphaMaterial
        ).forEach {
            runCatching { engine.destroyMaterial(it) }
        }
    }

    private fun buildMaterial(builder: MaterialBuilder): Material {
        val pkg = builder.build()
        check(pkg.isValid) { "Filament material compilation failed" }
        val buf = pkg.buffer
        return Material.Builder().payload(buf, buf.remaining()).build(engine)
    }

    companion object {
        fun hexToLinearRgb(argb: Long): Triple<Float, Float, Float> {
            val sr = ((argb shr 16) and 0xFF) / 255f
            val sg = ((argb shr 8) and 0xFF) / 255f
            val sb = (argb and 0xFF) / 255f
            return Triple(sr * sr, sg * sg, sb * sb)
        }
    }
}
