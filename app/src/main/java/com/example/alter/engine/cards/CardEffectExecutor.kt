package com.example.alter.engine.cards

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.physics.WeatherMode

object CardEffectExecutor {

    private const val MAX_SPAWNED_BODIES = 120

    data class ExecutionOutput(
        val environment: PhysicsEnvironment,
        val bodies: List<PhysicsBody>,
        val logs: List<String>
    )

    fun compileEnvironment(
        activeCards: List<RealityCard>,
        baseGravityY: Float,
        playerPosition: Vec3
    ): PhysicsEnvironment {
        var gx = 0f
        var gy = baseGravityY
        var gz = 0f
        var timeScale = 1f
        var freeze = false
        var bounce = 1f
        var friction = 1f
        var windX = 0.4f
        var windZ = 0.1f
        var magStrength = 0f
        var wellCenter: Vec3? = null
        var wellStrength = 0f
        var waterDelta = 0f
        var liquidGround = 0f
        var phaseShift = false
        var scaleMult = 1f
        var lightAbsorb = 0f
        var corruption = 0f
        var acoustic = 0f
        var dimFold = 0f
        var ecoRate = 1f
        var energyRate = 0f
        var weather = WeatherMode.CLEAR_TWILIGHT
        val labels = mutableListOf<String>()

        for (card in activeCards) {
            val p = card.params
            labels.add(card.name)

            when (card.module) {
                CardEffectModule.GRAVITY_VECTOR -> {
                    gx += p.gravityDirX * 9.81f * p.gravityMultiplier
                    gy = p.gravityDirY * kotlin.math.abs(baseGravityY) * p.gravityMultiplier
                    gz += p.gravityDirZ * 9.81f * p.gravityMultiplier
                }
                CardEffectModule.GRAVITY_WELL -> {
                    wellCenter = playerPosition + Vec3(0f, 5f, 0f)
                    wellStrength = (wellStrength + p.wellStrength).coerceIn(-6f, 6f)
                }
                CardEffectModule.TIME_DILATION -> {
                    if (p.freezeTime) freeze = true
                    timeScale = (timeScale * p.timeScale).coerceIn(0.05f, 3.2f)
                }
                CardEffectModule.RESTITUTION_BOUNCE -> {
                    bounce = (bounce * p.bounceMultiplier).coerceIn(0.1f, 2.2f)
                }
                CardEffectModule.FRICTION_SURFACE -> {
                    friction = (friction * p.frictionMultiplier).coerceIn(0.02f, 2.5f)
                }
                CardEffectModule.BUOYANCY_FLUID -> {
                    waterDelta += p.waterLevelDelta
                    liquidGround = maxOf(liquidGround, p.liquidGround)
                }
                CardEffectModule.WIND_FLOW -> {
                    windX += p.windX
                    windZ += p.windZ
                }
                CardEffectModule.MAGNETIC_FORCE -> {
                    magStrength = (magStrength + p.magneticStrength).coerceIn(-8f, 8f)
                }
                CardEffectModule.OBJECT_SCALE -> {
                    scaleMult = (scaleMult * p.scaleMultiplier).coerceIn(0.35f, 2.8f)
                }
                CardEffectModule.PHASE_SHIFT -> {
                    if (p.phaseShift) phaseShift = true
                }
                CardEffectModule.WEATHER_CLIMATE -> {
                    p.weatherMode?.let { weather = it }
                }
                CardEffectModule.CORRUPTION_SPREAD -> {
                    corruption = (corruption + p.corruptionRate).coerceIn(0f, 1f)
                    if (p.weatherMode != null) weather = p.weatherMode
                }
                CardEffectModule.ECOSYSTEM_GROWTH -> {
                    ecoRate = (ecoRate * p.ecosystemGrowthRate).coerceIn(0.2f, 4f)
                }
                CardEffectModule.ENERGY_CONVERSION -> {
                    energyRate = (energyRate + p.energyPulse).coerceIn(0f, 5f)
                }
                CardEffectModule.ACOUSTIC_IMPULSE -> {
                    acoustic = (acoustic + p.acousticImpulse).coerceIn(0f, 5f)
                }
                CardEffectModule.LIGHT_MODULATION -> {
                    lightAbsorb = (lightAbsorb + p.lightAbsorption).coerceIn(-0.5f, 0.92f)
                    if (p.weatherMode != null) weather = p.weatherMode
                }
                CardEffectModule.DIMENSION_FOLD -> {
                    dimFold = (dimFold + p.dimensionFold).coerceIn(0f, 1f)
                }
                else -> {
                    // Spawn, Duplication, Mutation, Portal, Logic handled on body state + environment flags
                    if (p.energyPulse > 0f) energyRate += p.energyPulse
                }
            }
        }

        return PhysicsEnvironment(
            gravity = Vec3(gx.coerceIn(-25f, 25f), gy.coerceIn(-28f, 25f), gz.coerceIn(-25f, 25f)),
            timeScale = timeScale,
            isTimeFrozen = freeze,
            globalBounceMultiplier = bounce,
            globalFrictionMultiplier = friction,
            wind = Vec3(windX.coerceIn(-18f, 18f), 0f, windZ.coerceIn(-18f, 18f)),
            magneticFieldStrength = magStrength,
            magneticCenter = playerPosition + Vec3(0f, 3.5f, 0f),
            gravityWellCenter = wellCenter,
            gravityWellStrength = wellStrength,
            waterLevelY = (-1.5f + waterDelta).coerceIn(-4f, 10f),
            liquidGroundFactor = liquidGround,
            phaseShiftEnabled = phaseShift,
            objectScaleMultiplier = scaleMult,
            lightAbsorption = lightAbsorb,
            corruptionIntensity = corruption,
            acousticImpulse = acoustic,
            dimensionFold = dimFold,
            ecosystemGrowthRate = ecoRate,
            energyConversionRate = energyRate,
            weatherMode = weather,
            activeCardEffects = labels
        )
    }

    fun applyImmediateCardAction(
        card: RealityCard,
        bodies: List<PhysicsBody>,
        playerPosition: Vec3,
        actorName: String
    ): ExecutionOutput {
        val nextBodies = bodies.toMutableList()
        val logs = mutableListOf<String>()
        val p = card.params

        when (card.module) {
            CardEffectModule.OBJECT_SPAWN, CardEffectModule.PORTAL_CREATION -> {
                if (nextBodies.size < MAX_SPAWNED_BODIES) {
                    val shape = p.spawnShape ?: if (card.module == CardEffectModule.PORTAL_CREATION) BodyShape.PORTAL else BodyShape.CRYSTAL
                    val mat = p.spawnMaterial ?: MaterialKind.AETHER_CRYSTAL
                    val offset = Vec3(((nextBodies.size % 5) - 2) * 2.2f, 4.5f, 4.5f)
                    nextBodies.add(
                        PhysicsBody(
                            id = "card_spawn_${card.id}_${System.nanoTime()}",
                            label = card.name,
                            shape = shape,
                            material = mat,
                            position = playerPosition + offset,
                            size = if (shape == BodyShape.PORTAL) Vec3(3.0f, 4.4f, 0.8f) else Vec3(1.6f, 2.0f, 1.6f),
                            isStatic = shape == BodyShape.PORTAL || shape == BodyShape.MONOLITH,
                            isBreakable = mat == MaterialKind.AETHER_CRYSTAL || mat == MaterialKind.ICE_GLASS,
                            glowColorHex = card.category.accentHex,
                            creatorId = actorName,
                            portalTargetWorldId = if (shape == BodyShape.PORTAL) "planet_solaris" else null
                        )
                    )
                    logs.add("Spawned ${shape.name} via ${card.name}")
                }
            }
            CardEffectModule.OBJECT_DUPLICATION -> {
                val dynamicSource = nextBodies.lastOrNull { !it.isStatic } ?: nextBodies.lastOrNull()
                val dupCount = p.duplicateCount.coerceIn(1, 3)
                if (dynamicSource != null && nextBodies.size + dupCount <= MAX_SPAWNED_BODIES) {
                    repeat(dupCount) { idx ->
                        nextBodies.add(
                            dynamicSource.copy(
                                id = "dup_${dynamicSource.id}_${System.nanoTime()}_$idx",
                                position = dynamicSource.position + Vec3((idx + 1) * 1.9f, 2.2f, 0.8f),
                                velocity = Vec3(0f, 2.5f, 0f),
                                isStatic = false,
                                isSleeping = false,
                                creatorId = actorName
                            )
                        )
                    }
                    logs.add("Duplicated ${dynamicSource.label} x$dupCount")
                }
            }
            CardEffectModule.MATERIAL_MUTATION -> {
                val targetMat = p.mutateMaterial ?: MaterialKind.FERRO_METAL
                for (i in nextBodies.indices) {
                    val b = nextBodies[i]
                    if (!b.isStatic) {
                        nextBodies[i] = b.copy(
                            material = targetMat,
                            friction = targetMat.defaultFriction,
                            restitution = targetMat.defaultRestitution,
                            magneticCharge = if (targetMat == MaterialKind.FERRO_METAL) 1.4f else b.magneticCharge,
                            glowColorHex = targetMat.colorHex,
                            isSleeping = false
                        )
                    }
                }
                logs.add("Mutated dynamic matter to ${targetMat.name}")
            }
            CardEffectModule.PHASE_SHIFT -> {
                for (i in nextBodies.indices) {
                    val b = nextBodies[i]
                    if (!b.isStatic) {
                        nextBodies[i] = b.copy(isPhasePermeable = p.phaseShift)
                    }
                }
                logs.add("Toggled phase permeability: ${p.phaseShift}")
            }
            CardEffectModule.ACOUSTIC_IMPULSE, CardEffectModule.ENERGY_CONVERSION -> {
                val impulse = maxOf(p.acousticImpulse, p.energyPulse).coerceAtLeast(1.5f)
                for (i in nextBodies.indices) {
                    val b = nextBodies[i]
                    if (!b.isStatic) {
                        val outward = (b.position - playerPosition).normalized()
                        nextBodies[i] = b.copy(
                            velocity = b.velocity + outward * (impulse * 5.2f) + Vec3(0f, 4f, 0f),
                            isSleeping = false
                        )
                    }
                }
                logs.add("Discharged radial physics pulse ($impulse)")
            }
            CardEffectModule.LOGIC_AUTOMATION -> {
                // Energizes nearby dynamic bodies into rhythmic vertical oscillation
                for (i in nextBodies.indices) {
                    val b = nextBodies[i]
                    if (!b.isStatic) {
                        nextBodies[i] = b.copy(
                            velocity = b.velocity + Vec3(0f, 6.2f, 0f),
                            glowColorHex = 0xFF818CF8,
                            isSleeping = false
                        )
                    }
                }
                logs.add("Executed automation pulse across active nodes")
            }
            else -> {
                logs.add("Activated ${card.name} (${card.module.name})")
            }
        }

        val env = compileEnvironment(listOf(card), -9.81f, playerPosition)
        return ExecutionOutput(env, nextBodies, logs)
    }
}
