package com.example.alter.engine.physics

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class PhysicsStepResult(
    val bodies: List<PhysicsBody>,
    val player: PlayerAvatarPhysics,
    val fractureCount: Int = 0
)

object PhysicsEngine {

    private const val SLEEP_VELOCITY_EPSILON = 0.03f
    private const val MAX_SPEED = 48f

    fun step(
        bodies: List<PhysicsBody>,
        constraints: List<PhysicsConstraint>,
        env: PhysicsEnvironment,
        player: PlayerAvatarPhysics,
        moveInputX: Float,
        moveInputZ: Float,
        jumpRequested: Boolean,
        elapsedSeconds: Float,
        terrainHeightAt: (Float, Float) -> Float,
        dtRaw: Float
    ): PhysicsStepResult {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val simDt = if (env.isTimeFrozen) 0f else dt * env.timeScale.coerceIn(0.05f, 3.5f)
        val mutableBodies = bodies.toMutableList()
        var fractures = 0

        // 1. Update Moving Platform constraints & Springs / Ropes
        if (simDt > 0f) {
            val indexById = mutableBodies.withIndex().associate { it.value.id to it.index }
            for (c in constraints) {
                val idxA = indexById[c.bodyAId] ?: continue
                val bodyA = mutableBodies[idxA]
                if (c.type == ConstraintType.MOVING_PLATFORM) {
                    val phase = sin(elapsedSeconds * c.platformFrequency)
                    val targetVel = c.platformAmplitude * (phase * c.platformFrequency)
                    mutableBodies[idxA] = bodyA.copy(
                        position = bodyA.position + targetVel * simDt,
                        velocity = targetVel,
                        isSleeping = false
                    )
                    continue
                }
                val idxB = indexById[c.bodyBId] ?: continue
                val bodyB = mutableBodies[idxB]
                val delta = bodyB.position - bodyA.position
                val dist = max(delta.length(), 0.001f)
                val dir = delta / dist

                when (c.type) {
                    ConstraintType.SPRING -> {
                        val stretch = dist - c.restLength
                        val relVel = (bodyB.velocity - bodyA.velocity).dot(dir)
                        val forceMag = stretch * c.stiffness + relVel * c.damping
                        val force = dir * forceMag
                        if (!bodyA.isStatic) {
                            mutableBodies[idxA] = bodyA.copy(
                                velocity = bodyA.velocity + (force / bodyA.mass) * simDt,
                                isSleeping = false
                            )
                        }
                        if (!bodyB.isStatic) {
                            mutableBodies[idxB] = bodyB.copy(
                                velocity = bodyB.velocity - (force / bodyB.mass) * simDt,
                                isSleeping = false
                            )
                        }
                    }
                    ConstraintType.ROPE -> {
                        if (dist > c.restLength) {
                            val correction = dir * ((dist - c.restLength) * 0.5f)
                            if (!bodyA.isStatic && !bodyB.isStatic) {
                                mutableBodies[idxA] = bodyA.copy(position = bodyA.position + correction, isSleeping = false)
                                mutableBodies[idxB] = bodyB.copy(position = bodyB.position - correction, isSleeping = false)
                            } else if (!bodyB.isStatic) {
                                mutableBodies[idxB] = bodyB.copy(position = bodyB.position - correction * 2f, isSleeping = false)
                            } else if (!bodyA.isStatic) {
                                mutableBodies[idxA] = bodyA.copy(position = bodyA.position + correction * 2f, isSleeping = false)
                            }
                        }
                    }
                    ConstraintType.HINGE -> {
                        val relVel = (bodyB.velocity - bodyA.velocity).dot(dir)
                        val pull = dir * ((dist - c.restLength) * c.stiffness * 1.4f + relVel * c.damping)
                        if (!bodyB.isStatic) {
                            mutableBodies[idxB] = bodyB.copy(
                                velocity = bodyB.velocity - (pull / bodyB.mass) * simDt,
                                isSleeping = false
                            )
                        }
                    }
                    ConstraintType.MOVING_PLATFORM -> Unit
                }
            }
        }

        // 2. Integrate dynamic bodies
        if (simDt > 0f) {
            for (i in mutableBodies.indices) {
                val b = mutableBodies[i]
                if (b.isStatic) continue

                var accel = env.gravity

                // Gravity well attraction
                val well = env.gravityWellCenter
                if (well != null && env.gravityWellStrength != 0f) {
                    val toWell = well - b.position
                    val dSq = max(toWell.lengthSq(), 4f)
                    accel += toWell.normalized() * (env.gravityWellStrength * 18f / dSq)
                }

                // Magnetic forces
                if (env.magneticFieldStrength != 0f && b.magneticCharge != 0f) {
                    val toMag = env.magneticCenter - b.position
                    val dSq = max(toMag.lengthSq(), 3f)
                    accel += toMag.normalized() * (env.magneticFieldStrength * b.magneticCharge * 22f / dSq)
                }

                // Wind drag
                val windAccel = env.wind * (1f / max(b.mass, 0.4f))
                accel += windAccel

                // Fluid buoyancy (water or liquid ground)
                val halfH = (b.size.y * b.scaleMultiplier * env.objectScaleMultiplier) * 0.5f
                val effectiveWaterY = if (env.liquidGroundFactor > 0f) {
                    max(env.waterLevelY, terrainHeightAt(b.position.x, b.position.z) + 0.35f)
                } else {
                    env.waterLevelY
                }
                if (b.position.y - halfH < effectiveWaterY) {
                    val submergedRatio = ((effectiveWaterY - (b.position.y - halfH)) / max(halfH * 2f, 0.2f)).coerceIn(0f, 1.4f)
                    val buoyantUp = -env.gravity.y * b.buoyancy * submergedRatio * 1.35f
                    accel += Vec3(0f, buoyantUp, 0f)
                }

                // Acoustic shockwave impulse
                if (env.acousticImpulse > 0.1f) {
                    val outward = (b.position - player.position).normalized()
                    accel += outward * (env.acousticImpulse * 4.5f)
                }

                // Energy conversion harmonic lift for crystalline/solar matter
                if (env.energyConversionRate > 0.05f &&
                    (b.material == MaterialKind.AETHER_CRYSTAL || b.material == MaterialKind.SOLAR_GOLD)
                ) {
                    val pulseLift = (1.6f + sin(elapsedSeconds * 4.2f + i) * 1.4f) * env.energyConversionRate
                    accel += Vec3(0f, pulseLift, 0f)
                }

                // Corruption distortion pulse
                if (env.corruptionIntensity > 0.05f) {
                    val jitterX = sin(elapsedSeconds * 17f + i * 1.7f) * env.corruptionIntensity * 5.5f
                    val jitterZ = sin(elapsedSeconds * 13f + i * 2.3f) * env.corruptionIntensity * 5.5f
                    accel += Vec3(jitterX, env.corruptionIntensity * 1.8f, jitterZ)
                }

                var newVel = b.velocity + accel * simDt
                // Fluid damping when submerged
                if (b.position.y - halfH < effectiveWaterY) {
                    newVel *= (1f - 2.2f * simDt).coerceIn(0.6f, 1f)
                }
                val speed = newVel.length()
                if (speed > MAX_SPEED) {
                    newVel = newVel.normalized() * MAX_SPEED
                }

                var newPos = b.position + newVel * simDt

                // Dimension fold spatial boundary wrap (+/- 72m)
                if (env.dimensionFold > 0.05f) {
                    val foldBound = (72f - env.dimensionFold * 18f).coerceIn(42f, 72f)
                    if (newPos.x > foldBound) newPos = newPos.copy(x = -foldBound + 1f)
                    else if (newPos.x < -foldBound) newPos = newPos.copy(x = foldBound - 1f)
                    if (newPos.z > foldBound) newPos = newPos.copy(z = -foldBound + 1f)
                    else if (newPos.z < -foldBound) newPos = newPos.copy(z = foldBound - 1f)
                }

                val groundY = terrainHeightAt(newPos.x, newPos.z)
                val canPhaseThrough = env.phaseShiftEnabled && b.isPhasePermeable

                if (!canPhaseThrough && newPos.y - halfH < groundY) {
                    val impactSpeed = abs(newVel.y)
                    newPos = newPos.copy(y = groundY + halfH)
                    val bounce = (b.restitution * env.globalBounceMultiplier).coerceIn(0f, 1.12f)
                    val frictionDrag = (1f - (b.friction * env.globalFrictionMultiplier * 0.22f)).coerceIn(0.65f, 0.995f)
                    newVel = Vec3(
                        x = newVel.x * frictionDrag,
                        y = if (abs(newVel.y) > 0.45f) abs(newVel.y) * bounce else 0f,
                        z = newVel.z * frictionDrag
                    )
                    if (b.isBreakable && impactSpeed > 11f) {
                        val damage = (impactSpeed - 10f) * 8f
                        val nextIntegrity = b.integrity - damage
                        if (nextIntegrity <= 0f) {
                            fractures++
                            mutableBodies[i] = b.copy(
                                position = newPos,
                                velocity = newVel + Vec3(0f, 2f, 0f),
                                size = b.size * 0.65f,
                                integrity = 45f,
                                isBreakable = false
                            )
                            continue
                        }
                    }
                }

                // Keep bodies inside reasonable vertical bounds when gravity is flipped
                if (newPos.y > 75f) {
                    newPos = newPos.copy(y = 75f)
                    newVel = newVel.copy(y = -abs(newVel.y) * 0.5f)
                } else if (newPos.y < -30f) {
                    newPos = newPos.copy(y = -30f)
                    newVel = newVel.copy(y = abs(newVel.y) * 0.5f)
                }

                // Organic ecosystem growth & corruption integrity drift
                val nextScale = if (abs(env.ecosystemGrowthRate - 1f) > 0.05f && b.material == MaterialKind.TIMBER) {
                    (b.scaleMultiplier + (env.ecosystemGrowthRate - 1f) * 0.14f * simDt).coerceIn(0.6f, 2.2f)
                } else {
                    b.scaleMultiplier
                }
                val nextIntegrity = if (env.corruptionIntensity > 0.15f && b.material != MaterialKind.CORRUPT_MATTER) {
                    (b.integrity - env.corruptionIntensity * 6f * simDt).coerceIn(15f, 100f)
                } else if (env.ecosystemGrowthRate > 1.1f && b.material == MaterialKind.TIMBER) {
                    (b.integrity + 3f * simDt).coerceIn(15f, 100f)
                } else {
                    b.integrity
                }

                if (!newPos.isFinite()) newPos = b.position
                if (!newVel.isFinite()) newVel = Vec3()

                val wakeByField = env.energyConversionRate > 0.1f || env.corruptionIntensity > 0.1f || env.acousticImpulse > 0.1f
                val sleeping = !wakeByField &&
                    newVel.lengthSq() < SLEEP_VELOCITY_EPSILON * SLEEP_VELOCITY_EPSILON &&
                    abs(newPos.y - halfH - groundY) < 0.08f
                mutableBodies[i] = b.copy(
                    position = newPos,
                    velocity = if (sleeping) Vec3() else newVel,
                    scaleMultiplier = nextScale,
                    integrity = nextIntegrity,
                    isSleeping = sleeping
                )
            }

            // 3. Pairwise rigid-body collision response (bounded for mobile frame rate)
            val count = min(mutableBodies.size, 80)
            for (i in 0 until count) {
                for (j in i + 1 until count) {
                    val a = mutableBodies[i]
                    val b = mutableBodies[j]
                    if ((a.isStatic && b.isStatic) || (a.isSleeping && b.isSleeping)) continue
                    if (env.phaseShiftEnabled && (a.isPhasePermeable || b.isPhasePermeable)) continue

                    val radA = max(a.size.x, a.size.z) * 0.48f * a.scaleMultiplier * env.objectScaleMultiplier
                    val radB = max(b.size.x, b.size.z) * 0.48f * b.scaleMultiplier * env.objectScaleMultiplier
                    val diff = b.position - a.position
                    val minDist = radA + radB
                    val distSq = diff.lengthSq()
                    if (distSq < minDist * minDist && distSq > 1e-5f) {
                        val dist = kotlin.math.sqrt(distSq)
                        val normal = diff / dist
                        val overlap = minDist - dist
                        val invMassA = if (a.isStatic) 0f else 1f / max(a.mass, 0.2f)
                        val invMassB = if (b.isStatic) 0f else 1f / max(b.mass, 0.2f)
                        val totalInvMass = invMassA + invMassB
                        if (totalInvMass <= 0f) continue

                        val posCorr = normal * (overlap / totalInvMass)
                        val relVel = (b.velocity - a.velocity).dot(normal)
                        val e = ((a.restitution + b.restitution) * 0.5f * env.globalBounceMultiplier).coerceIn(0f, 1.08f)
                        val jImpulse = if (relVel < 0f) -(1f + e) * relVel / totalInvMass else 0f

                        if (!a.isStatic) {
                            mutableBodies[i] = a.copy(
                                position = a.position - posCorr * invMassA,
                                velocity = a.velocity - normal * (jImpulse * invMassA),
                                isSleeping = false
                            )
                        }
                        if (!b.isStatic) {
                            mutableBodies[j] = b.copy(
                                position = b.position + posCorr * invMassB,
                                velocity = b.velocity + normal * (jImpulse * invMassB),
                                isSleeping = false
                            )
                        }
                    }
                }
            }
        }

        // 4. Player avatar movement & solid AABB interaction with physical bodies
        val yawRad = Math.toRadians(player.yawDegrees.toDouble())
        val forwardX = kotlin.math.sin(yawRad).toFloat()
        val forwardZ = kotlin.math.cos(yawRad).toFloat()
        val rightX = forwardZ
        val rightZ = -forwardX

        val wishX = forwardX * moveInputZ + rightX * moveInputX
        val wishZ = forwardZ * moveInputZ + rightZ * moveInputX
        val speedScale = if (env.gravity.y > 0f) 0.7f else 1f
        var pVel = Vec3(
            x = wishX * player.moveSpeed * speedScale,
            y = player.velocity.y + env.gravity.y * dt,
            z = wishZ * player.moveSpeed * speedScale
        )
        if (jumpRequested && player.isGrounded) {
            val jumpDir = if (env.gravity.y > 0f) -1f else 1f
            pVel = pVel.copy(y = player.jumpImpulse * jumpDir)
        }

        val playerRadius = 0.45f
        val playerEyeOffset = 1.15f
        val playerHeadOffset = 0.95f
        val maxStepUp = 0.65f
        val prevFeetY = player.position.y - playerEyeOffset

        var pPos = player.position + pVel * dt
        var grounded = false
        var standingBody: PhysicsBody? = null

        // Resolve solid body collisions (walls, tops, step-up ledges, moving platforms)
        for (b in mutableBodies) {
            if (b.shape == BodyShape.PORTAL) continue
            if (env.phaseShiftEnabled && b.isPhasePermeable) continue
            if (!b.position.isFinite() || !b.size.isFinite()) continue

            val scale = b.scaleMultiplier.coerceIn(0.2f, 5f) * env.objectScaleMultiplier.coerceIn(0.2f, 5f)
            val hx = max(b.size.x * 0.5f * scale, 0.25f)
            val hy = max(b.size.y * 0.5f * scale, 0.2f)
            val hz = max(b.size.z * 0.5f * scale, 0.25f)
            val topY = b.position.y + hy
            val botY = b.position.y - hy

            val dx = pPos.x - b.position.x
            val dz = pPos.z - b.position.z
            if (abs(dx) >= hx + playerRadius || abs(dz) >= hz + playerRadius) continue

            val feetY = pPos.y - playerEyeOffset
            val headY = pPos.y + playerHeadOffset

            if (env.gravity.y <= 0f && prevFeetY >= topY - 0.35f && feetY <= topY + 0.08f && pVel.y <= 0f) {
                // Land / stand on body top
                pPos = pPos.copy(y = topY + playerEyeOffset)
                pVel = pVel.copy(y = 0f)
                grounded = true
                standingBody = b
            } else if (env.gravity.y <= 0f && feetY < topY && (topY - feetY) <= maxStepUp && headY > botY) {
                // Step up low ledge cleanly
                pPos = pPos.copy(y = topY + playerEyeOffset)
                pVel = pVel.copy(y = max(0f, pVel.y))
                grounded = true
                standingBody = b
            } else if (headY > botY && player.position.y + playerHeadOffset <= botY + 0.22f && pVel.y > 0f) {
                // Bump head under ceiling/platform
                pPos = pPos.copy(y = botY - playerHeadOffset)
                pVel = pVel.copy(y = 0f)
            } else if (feetY < topY - 0.06f && headY > botY + 0.06f) {
                // Horizontal wall block: push out along minimum penetration axis
                val penX = (hx + playerRadius) - abs(dx)
                val penZ = (hz + playerRadius) - abs(dz)
                if (penX < penZ) {
                    val pushX = if (dx >= 0f) (b.position.x + hx + playerRadius) else (b.position.x - hx - playerRadius)
                    pPos = pPos.copy(x = pushX)
                    pVel = pVel.copy(x = 0f)
                } else {
                    val pushZ = if (dz >= 0f) (b.position.z + hz + playerRadius) else (b.position.z - hz - playerRadius)
                    pPos = pPos.copy(z = pushZ)
                    pVel = pVel.copy(z = 0f)
                }
            }
        }

        // Carry player horizontally with moving platforms they are standing on
        if (standingBody != null && simDt > 0f && standingBody.velocity.lengthSq() > 1e-6f) {
            pPos = pPos + Vec3(standingBody.velocity.x * simDt, 0f, standingBody.velocity.z * simDt)
        }

        val groundAtPlayer = terrainHeightAt(pPos.x, pPos.z)
        if (pPos.y <= groundAtPlayer + playerEyeOffset && env.gravity.y <= 0f) {
            pPos = pPos.copy(y = groundAtPlayer + playerEyeOffset)
            pVel = pVel.copy(y = 0f)
            grounded = true
        } else if (pPos.y >= 42f && env.gravity.y > 0f) {
            pPos = pPos.copy(y = 42f)
            pVel = pVel.copy(y = 0f)
            grounded = true
        }

        // Player pushes dynamic bodies on horizontal contact (without dislodging bodies stood upon)
        val finalFeetY = pPos.y - playerEyeOffset
        for (i in mutableBodies.indices) {
            val b = mutableBodies[i]
            if (b.isStatic || b.id == standingBody?.id) continue
            val hy = b.size.y * 0.5f * b.scaleMultiplier * env.objectScaleMultiplier
            if (finalFeetY >= b.position.y + hy - 0.1f) continue
            val delta = b.position - pPos
            val pushRadius = max(b.size.x, b.size.z) * 0.55f + 0.9f
            if (delta.lengthSq() < pushRadius * pushRadius) {
                val pushDir = Vec3(delta.x, 0.25f, delta.z).normalized()
                mutableBodies[i] = b.copy(
                    velocity = b.velocity + pushDir * 4.2f,
                    isSleeping = false
                )
            }
        }

        return PhysicsStepResult(
            bodies = mutableBodies,
            player = player.copy(
                position = pPos,
                velocity = pVel,
                isGrounded = grounded
            ),
            fractureCount = fractures
        )
    }

    fun detectPortalContact(playerPos: Vec3, bodies: List<PhysicsBody>): PhysicsBody? {
        for (b in bodies) {
            if (b.shape != BodyShape.PORTAL || b.portalTargetWorldId.isNullOrBlank()) continue
            val dx = playerPos.x - b.position.x
            val dy = playerPos.y - b.position.y
            val dz = playerPos.z - b.position.z
            if (dx * dx + dz * dz <= 2.6f * 2.6f && abs(dy) <= 3.4f) {
                return b
            }
        }
        return null
    }

    fun enforceBodyCap(
        bodies: List<PhysicsBody>,
        constraints: List<PhysicsConstraint> = emptyList(),
        maxBodies: Int = 160
    ): List<PhysicsBody> {
        if (bodies.size <= maxBodies) return bodies
        val protectedIds = constraints.flatMap { listOf(it.bodyAId, it.bodyBId) }.toSet()
        val result = bodies.toMutableList()
        // First trim oldest loose dynamic bodies
        var i = 0
        while (result.size > maxBodies && i < result.size) {
            val b = result[i]
            if (!b.isStatic && b.shape != BodyShape.PORTAL && b.id !in protectedIds) {
                result.removeAt(i)
            } else {
                i++
            }
        }
        // Fallback: if still over cap (e.g. >160 static blocks), trim oldest non-portal non-system items
        i = 0
        while (result.size > maxBodies && i < result.size) {
            val b = result[i]
            if (b.shape != BodyShape.PORTAL && b.id !in protectedIds && b.creatorId != "system") {
                result.removeAt(i)
            } else {
                i++
            }
        }
        return result
    }
}
