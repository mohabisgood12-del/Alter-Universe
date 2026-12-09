package com.example.alter.engine.physics

import kotlin.math.sqrt

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun div(s: Float) = if (s != 0f) Vec3(x / s, y / s, z / s) else Vec3()
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun lengthSq(): Float = x * x + y * y + z * z
    fun length(): Float = sqrt(lengthSq())
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) this / len else Vec3(0f, 1f, 0f)
    }
    fun isFinite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()
}

enum class BodyShape {
    CUBE, SPHERE, PILLAR, PRISM, RAMP, BRIDGE, MONOLITH, PORTAL, CRYSTAL
}

enum class MaterialKind(
    val defaultDensity: Float,
    val defaultFriction: Float,
    val defaultRestitution: Float,
    val colorHex: Long
) {
    OBSIDIAN(2.6f, 0.65f, 0.15f, 0xFF1E2638),
    TITANIUM(4.5f, 0.45f, 0.25f, 0xFF64748B),
    RUBBER_ELASTOMER(1.1f, 0.90f, 0.92f, 0xFFEC4899),
    AETHER_CRYSTAL(1.8f, 0.25f, 0.55f, 0xFF00F0FF),
    TIMBER(0.65f, 0.70f, 0.22f, 0xFFB45309),
    ICE_GLASS(0.92f, 0.04f, 0.35f, 0xFF7DD3FC),
    FERRO_METAL(7.8f, 0.50f, 0.30f, 0xFF94A3B8),
    CORRUPT_MATTER(1.4f, 0.55f, 0.60f, 0xFFA855F7),
    SOLAR_GOLD(5.2f, 0.40f, 0.40f, 0xFFFFB800)
}

data class PhysicsBody(
    val id: String,
    val label: String,
    val shape: BodyShape = BodyShape.CUBE,
    val material: MaterialKind = MaterialKind.TITANIUM,
    val position: Vec3 = Vec3(),
    val velocity: Vec3 = Vec3(),
    val size: Vec3 = Vec3(1.5f, 1.5f, 1.5f),
    val mass: Float = 2f,
    val friction: Float = material.defaultFriction,
    val restitution: Float = material.defaultRestitution,
    val buoyancy: Float = 1.0f / material.defaultDensity,
    val magneticCharge: Float = if (material == MaterialKind.FERRO_METAL) 1.0f else 0f,
    val isStatic: Boolean = false,
    val isBreakable: Boolean = false,
    val integrity: Float = 100f,
    val isSleeping: Boolean = false,
    val isPhasePermeable: Boolean = false,
    val scaleMultiplier: Float = 1f,
    val glowColorHex: Long = material.colorHex,
    val creatorId: String = "system",
    val regionId: String = "prime_nexus",
    val portalTargetWorldId: String? = null
)

enum class ConstraintType {
    SPRING, ROPE, HINGE, MOVING_PLATFORM
}

data class PhysicsConstraint(
    val id: String,
    val type: ConstraintType,
    val bodyAId: String,
    val bodyBId: String,
    val restLength: Float = 4f,
    val stiffness: Float = 14f,
    val damping: Float = 1.6f,
    val platformAmplitude: Vec3 = Vec3(4f, 0f, 0f),
    val platformFrequency: Float = 0.8f
)

enum class WeatherMode {
    CLEAR_TWILIGHT, ENDLESS_RAIN, MAGNETIC_STORM, TOXIC_FOG, ETERNAL_NIGHT, SOLAR_AURORA, CORRUPTION_SPORE
}

data class PhysicsEnvironment(
    val gravity: Vec3 = Vec3(0f, -9.81f, 0f),
    val timeScale: Float = 1f,
    val isTimeFrozen: Boolean = false,
    val globalBounceMultiplier: Float = 1f,
    val globalFrictionMultiplier: Float = 1f,
    val wind: Vec3 = Vec3(0.4f, 0f, 0.1f),
    val magneticFieldStrength: Float = 0f,
    val magneticCenter: Vec3 = Vec3(0f, 4f, 0f),
    val gravityWellCenter: Vec3? = null,
    val gravityWellStrength: Float = 0f,
    val waterLevelY: Float = -1.5f,
    val liquidGroundFactor: Float = 0f,
    val phaseShiftEnabled: Boolean = false,
    val objectScaleMultiplier: Float = 1f,
    val lightAbsorption: Float = 0f,
    val corruptionIntensity: Float = 0f,
    val acousticImpulse: Float = 0f,
    val dimensionFold: Float = 0f,
    val ecosystemGrowthRate: Float = 1f,
    val energyConversionRate: Float = 0f,
    val weatherMode: WeatherMode = WeatherMode.CLEAR_TWILIGHT,
    val activeCardEffects: List<String> = emptyList()
)

data class PlayerAvatarPhysics(
    val position: Vec3 = Vec3(0f, 4f, 0f),
    val velocity: Vec3 = Vec3(0f, 0f, 0f),
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = -15f,
    val isGrounded: Boolean = false,
    val moveSpeed: Float = 9.5f,
    val jumpImpulse: Float = 7.8f
) {
    fun isFinite(): Boolean =
        position.isFinite() &&
            velocity.isFinite() &&
            yawDegrees.isFinite() &&
            pitchDegrees.isFinite() &&
            moveSpeed.isFinite() &&
            jumpImpulse.isFinite()
}
