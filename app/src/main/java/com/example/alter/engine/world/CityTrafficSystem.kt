package com.example.alter.engine.world

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class SignalPhase {
    NS_GREEN, NS_YELLOW, EW_GREEN, EW_YELLOW
}

data class TrafficLightNode(
    val id: String,
    val x: Float,
    val z: Float,
    val phaseOffsetSec: Float = 0f,
    val phase: SignalPhase = SignalPhase.NS_GREEN
)

enum class VehicleKind(val displayName: String, val length: Float, val width: Float, val height: Float, val colorHex: Long) {
    SEDAN("City Sedan", 4.0f, 1.9f, 1.35f, 0xFF38BDF8),
    CYBER_TAXI("Metro Taxi", 4.1f, 1.9f, 1.4f, 0xFFFFB800),
    SPORTS_COUPE("Apex Coupe", 3.9f, 1.95f, 1.15f, 0xFFF43F5E),
    CARGO_TRUCK("Cargo Hauler", 5.2f, 2.2f, 2.2f, 0xFF94A3B8),
    POLICE_CRUISER("Patrol Cruiser", 4.1f, 1.95f, 1.4f, 0xFF6366F1)
}

enum class RoadAxis { NORTH_SOUTH, EAST_WEST }

data class TrafficVehicle(
    val id: String,
    val kind: VehicleKind,
    val axis: RoadAxis,
    val laneCoord: Float, // Fixed X (if NS) or Z (if EW)
    val direction: Float, // +1f or -1f
    val position: Vec3,
    val velocity: Vec3 = Vec3(),
    val speed: Float = 9.0f,
    val maxSpeed: Float = 11.5f,
    val yawDegrees: Float = 0f,
    val isDrivenByPlayer: Boolean = false,
    val isPursuitUnit: Boolean = false,
    val damage: Float = 0f,
    val collisionCooldownSeconds: Float = 0f
)

enum class CitizenRole(val label: String, val shirtColorHex: Long) {
    PEDESTRIAN("Citizen", 0xFF38BDF8),
    OFFICER("Traffic Officer", 0xFF6366F1),
    SCIENTIST("Physics Researcher", 0xFF00F0FF),
    BUILDER("City Engineer", 0xFFFFB800),
    COURIER("Express Courier", 0xFF10B981),
    MAYOR("District Mayor", 0xFFA855F7)
}

data class WorldCitizen(
    val id: String,
    val name: String,
    val role: CitizenRole,
    val position: Vec3,
    val velocity: Vec3 = Vec3(),
    val walkAxis: RoadAxis,
    val sidewalkCoord: Float,
    val walkDir: Float,
    val patrolMin: Float = -52f,
    val patrolMax: Float = 52f,
    val isStaticNpc: Boolean = false,
    val baseDialogue: String,
    val routineClockSeconds: Float = 0f,
    val routineOffsetSeconds: Float = (id.hashCode().ushr(1) % 38).toFloat(),
    val fearLevel: Float = 0f
) {
    fun contextualDialogue(env: PhysicsEnvironment): String {
        val active = env.activeCardEffects.joinToString().lowercase()
        return when {
            fearLevel > 0.55f -> "Hey! Watch where you're going! That was way too close."
            fearLevel > 0.22f -> "Could you slow down? These streets are dangerous enough."
            env.isTimeFrozen -> "..."
            env.gravity.y > 0f -> "Whoa!! Gravity just flipped! Grab onto a streetlight!"
            "low gravity" in active || "zero gravity" in active -> "Every step feels like walking on the moon!"
            "magnetic" in active -> "My keys and every car on the avenue are pulling toward that field!"
            "rain" in active -> "Good thing my jacket is waterproof—the street is turning into a canal."
            "corruption" in active -> "The skyline is glitching out! Who activated a Corruption card?"
            else -> baseDialogue
        }
    }
}

object CityTrafficSystem {

    val avenueCoords = listOf(-108f, -72f, -36f, 0f, 36f, 72f, 108f)
    const val ROAD_HALF_WIDTH = 4.2f
    const val ROAD_LIMIT = 148f
    private const val CYCLE_TOTAL = 17.0f // 6.5 NS_G + 2.0 NS_Y + 6.5 EW_G + 2.0 EW_Y

    fun isInsideRoadGrid(x: Float, z: Float): Boolean {
        if (abs(x) > 160f || abs(z) > 160f) return false
        val onNs = avenueCoords.any { abs(x - it) <= ROAD_HALF_WIDTH + 3.2f }
        val onEw = avenueCoords.any { abs(z - it) <= ROAD_HALF_WIDTH + 3.2f }
        return onNs || onEw
    }

    fun initialTrafficLights(): List<TrafficLightNode> {
        val list = mutableListOf<TrafficLightNode>()
        var idx = 0
        for (ax in avenueCoords) {
            for (az in avenueCoords) {
                list.add(
                    TrafficLightNode(
                        id = "tl_${ax.toInt()}_${az.toInt()}",
                        x = ax,
                        z = az,
                        phaseOffsetSec = (idx % 3) * 2.5f
                    )
                )
                idx++
            }
        }
        return list
    }

    fun initialCityBuildings(): List<PhysicsBody> {
        val centers = listOf(-90f, -54f, -18f, 18f, 54f, 90f)
        val districts = listOf("Financial District", "Old Quarter", "Harbor Exchange", "Civic Center", "Neon Mile", "University Heights")
        val blocks = buildList<PhysicsBody> {
            for ((row, z) in centers.withIndex()) {
                for ((column, x) in centers.withIndex()) {
                    val hash = ((row * 37 + column * 19 + 11) * 7919) % 997
                    val height = 9f + (hash % 23) * 1.15f
                    val material = when ((row + column) % 5) {
                        0 -> MaterialKind.TITANIUM
                        1 -> MaterialKind.OBSIDIAN
                        2 -> MaterialKind.ICE_GLASS
                        3 -> MaterialKind.SOLAR_GOLD
                        else -> MaterialKind.FERRO_METAL
                    }
                    add(PhysicsBody(
                        id = "city_block_${row}_${column}",
                        label = "${districts[(row + column) % districts.size]} Tower ${row * 6 + column + 1}",
                        shape = if (hash % 4 == 0) BodyShape.PILLAR else BodyShape.CUBE,
                        material = material,
                        position = Vec3(x, height * 0.5f, z),
                        size = Vec3(10f + (hash % 5), height, 10f + ((hash / 7) % 5)),
                        isStatic = true,
                        glowColorHex = when ((row + column) % 4) {
                            0 -> 0xFF1E293B
                            1 -> 0xFF334155
                            2 -> 0xFF0F172A
                            else -> 0xFF164E63
                        }
                    ))
                }
            }
        }
        return blocks + listOf(
            PhysicsBody("bldg_city_hall", "Aether City Hall", BodyShape.PILLAR, MaterialKind.TITANIUM, Vec3(126f, 20f, 18f), size = Vec3(16f, 40f, 16f), isStatic = true, glowColorHex = 0xFF1E293B),
            PhysicsBody("bldg_harbor_terminal", "Harbor Terminal", BodyShape.CUBE, MaterialKind.ICE_GLASS, Vec3(126f, 8f, -54f), size = Vec3(24f, 16f, 18f), isStatic = true, glowColorHex = 0xFF0E7490),
            PhysicsBody("bldg_stadium", "Aether Stadium", BodyShape.CUBE, MaterialKind.OBSIDIAN, Vec3(-126f, 7f, 54f), size = Vec3(28f, 14f, 30f), isStatic = true, glowColorHex = 0xFF312E81)
        )
    }

    fun initialVehicles(): List<TrafficVehicle> {
        val result = mutableListOf<TrafficVehicle>()
        val kinds = VehicleKind.entries
        avenueCoords.forEachIndexed { index, avenue ->
            val lane = if (index % 2 == 0) 2f else -2f
            val otherLane = -lane
            val a = kinds[index % kinds.size]
            val b = kinds[(index + 2) % kinds.size]
            result += TrafficVehicle(
                id = "city_car_ns_$index", kind = a, axis = RoadAxis.NORTH_SOUTH,
                laneCoord = avenue + lane, direction = if (index % 2 == 0) 1f else -1f,
                position = Vec3(avenue + lane, a.height * 0.5f, if (index % 2 == 0) -132f else 132f),
                maxSpeed = 9.5f + (index % 4) * 1.1f
            )
            result += TrafficVehicle(
                id = "city_car_ew_$index", kind = b, axis = RoadAxis.EAST_WEST,
                laneCoord = avenue + otherLane, direction = if (index % 2 == 0) -1f else 1f,
                position = Vec3(if (index % 2 == 0) 132f else -132f, b.height * 0.5f, avenue + otherLane),
                maxSpeed = 8.5f + (index % 5)
            )
        }
        return result
    }

    fun initialCitizens(): List<WorldCitizen> {
        val named = listOf(
            WorldCitizen("npc_reyes", "Officer Reyes", CitizenRole.OFFICER, Vec3(-6.2f, 0.9f, -6.5f), walkAxis = RoadAxis.NORTH_SOUTH, sidewalkCoord = -6.2f, walkDir = 1f, isStaticNpc = true, baseDialogue = "Keep an eye on the traffic lights at Main & Nexus. The city is much larger now."),
            WorldCitizen("npc_lin", "Dr. Lin", CitizenRole.SCIENTIST, Vec3(-12f, 0.9f, 12f), walkAxis = RoadAxis.EAST_WEST, sidewalkCoord = 12f, walkDir = 1f, isStaticNpc = true, baseDialogue = "Welcome to Aether City. Explore the districts and find the harbor."),
            WorldCitizen("npc_vance", "Mayor Vance", CitizenRole.MAYOR, Vec3(12f, 0.9f, 12f), walkAxis = RoadAxis.NORTH_SOUTH, sidewalkCoord = 12f, walkDir = -1f, isStaticNpc = true, baseDialogue = "Aether City is open to explorers. Keep the streets moving."),
            WorldCitizen("npc_maya", "Courier Maya", CitizenRole.COURIER, Vec3(6.2f, 0.9f, -24f), walkAxis = RoadAxis.NORTH_SOUTH, sidewalkCoord = 6.2f, walkDir = 1f, baseDialogue = "Running deliveries across the city."),
            WorldCitizen("npc_kai", "Citizen Kai", CitizenRole.PEDESTRIAN, Vec3(-6.2f, 0.9f, 19f), walkAxis = RoadAxis.NORTH_SOUTH, sidewalkCoord = -6.2f, walkDir = -1f, baseDialogue = "The downtown skyline keeps growing."),
            WorldCitizen("npc_mateo", "Builder Mateo", CitizenRole.BUILDER, Vec3(22f, 0.9f, -6.2f), walkAxis = RoadAxis.EAST_WEST, sidewalkCoord = -6.2f, walkDir = -1f, baseDialogue = "New districts are opening beyond downtown."),
            WorldCitizen("npc_aria", "Citizen Aria", CitizenRole.PEDESTRIAN, Vec3(-28f, 0.9f, 6.2f), walkAxis = RoadAxis.EAST_WEST, sidewalkCoord = 6.2f, walkDir = 1f, baseDialogue = "Waiting for the walk signal."),
            WorldCitizen("npc_nia", "Student Nia", CitizenRole.PEDESTRIAN, Vec3(42.2f, 0.9f, -12f), walkAxis = RoadAxis.NORTH_SOUTH, sidewalkCoord = 42.2f, walkDir = 1f, baseDialogue = "The harbor is a long walk from here.")
        )
        val crowd = buildList<WorldCitizen> {
            for (i in 0 until 28) {
                val avenue = avenueCoords[i % avenueCoords.size]
                val axis = if (i % 2 == 0) RoadAxis.NORTH_SOUTH else RoadAxis.EAST_WEST
                val sidewalk = avenue + if (i % 4 < 2) 6.2f else -6.2f
                val travel = -118f + ((i * 43) % 236)
                val pos = if (axis == RoadAxis.NORTH_SOUTH) Vec3(sidewalk, 0.9f, travel) else Vec3(travel, 0.9f, sidewalk)
                val role = when (i % 7) {
                    0 -> CitizenRole.COURIER
                    1 -> CitizenRole.BUILDER
                    2 -> CitizenRole.OFFICER
                    else -> CitizenRole.PEDESTRIAN
                }
                add(WorldCitizen(
                    id = "city_citizen_$i", name = "City Resident ${i + 1}", role = role,
                    position = pos, walkAxis = axis, sidewalkCoord = sidewalk,
                    walkDir = if (i % 3 == 0) -1f else 1f,
                    patrolMin = -132f, patrolMax = 132f,
                    baseDialogue = "Aether City has plenty of places to explore."
                ))
            }
        }
        return named + crowd
    }

    fun stepTrafficLights(lights: List<TrafficLightNode>, simTime: Float): List<TrafficLightNode> {
        return lights.map { tl ->
            val t = ((simTime + tl.phaseOffsetSec) % CYCLE_TOTAL + CYCLE_TOTAL) % CYCLE_TOTAL
            val phase = when {
                t < 6.5f -> SignalPhase.NS_GREEN
                t < 8.5f -> SignalPhase.NS_YELLOW
                t < 15.0f -> SignalPhase.EW_GREEN
                else -> SignalPhase.EW_YELLOW
            }
            tl.copy(phase = phase)
        }
    }

    fun stepVehicles(
        vehicles: List<TrafficVehicle>,
        lights: List<TrafficLightNode>,
        env: PhysicsEnvironment,
        playerPos: Vec3,
        playerYawDeg: Float,
        moveStickX: Float,
        moveStickZ: Float,
        terrainHeightAt: (Float, Float) -> Float,
        dt: Float
    ): List<TrafficVehicle> {
        if (env.isTimeFrozen) return vehicles
        val simDt = (dt * env.timeScale.coerceIn(0.05f, 3.0f)).coerceIn(0.001f, 0.05f)
        val lowGravOrFlipped = env.gravity.y > -4.5f

        return vehicles.mapIndexed { idx, car ->
            if (car.isPursuitUnit) {
                val dx = playerPos.x - car.position.x
                val dz = playerPos.z - car.position.z
                val distance = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                val desiredYaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val yawDelta = ((desiredYaw - car.yawDegrees + 540f) % 360f) - 180f
                val nextYaw = car.yawDegrees + yawDelta.coerceIn(-125f * simDt, 125f * simDt)
                val speedTarget = if (distance < 4.5f) 0f else car.maxSpeed
                val nextSpeed = if (car.speed < speedTarget) min(speedTarget, car.speed + 9f * simDt)
                    else max(speedTarget, car.speed - 13f * simDt)
                val yawRad = Math.toRadians(nextYaw.toDouble())
                val vx = sin(yawRad).toFloat() * nextSpeed
                val vz = cos(yawRad).toFloat() * nextSpeed
                val nx = (car.position.x + vx * simDt).coerceIn(-158f, 158f)
                val nz = (car.position.z + vz * simDt).coerceIn(-158f, 158f)
                val groundY = terrainHeightAt(nx, nz) + car.kind.height * 0.5f
                return@mapIndexed car.copy(
                    position = Vec3(nx, groundY, nz),
                    velocity = Vec3(vx, 0f, vz),
                    speed = nextSpeed,
                    yawDegrees = (nextYaw + 360f) % 360f
                )
            }
            if (car.isDrivenByPlayer) {
                val steerSign = if (moveStickZ < -0.08f) -1f else 1f
                val throttleFactor = (0.4f + 0.6f * abs(moveStickZ)).coerceIn(0.4f, 1f)
                val steeringHealth = (1f - car.damage.coerceIn(0f, 1f) * 0.42f).coerceAtLeast(0.55f)
                val steerDelta = moveStickX * 105f * steerSign * throttleFactor * steeringHealth * simDt
                val nextYawDeg = ((car.yawDegrees + steerDelta) % 360f + 360f) % 360f
                val yawRad = Math.toRadians(nextYawDeg.toDouble())
                val fwdX = sin(yawRad).toFloat()
                val fwdZ = cos(yawRad).toFloat()
                val driveSpeed = moveStickZ * 18.5f * (1f - car.damage.coerceIn(0f, 1f) * 0.45f)
                var vx = fwdX * driveSpeed + env.wind.x * 0.1f
                var vz = fwdZ * driveSpeed + env.wind.z * 0.1f
                var nx = (car.position.x + vx * simDt).coerceIn(-160f, 160f)
                var nz = (car.position.z + vz * simDt).coerceIn(-160f, 160f)
                // A short impact cooldown prevents one sustained overlap from counting as many crashes.
                var nextDamage = car.damage.coerceIn(0f, 1f)
                var collisionCooldown = (car.collisionCooldownSeconds - simDt).coerceAtLeast(0f)
                // Bumper response and persistent damage from meaningful impacts.
                for (j in vehicles.indices) {
                    if (j == idx) continue
                    val other = vehicles[j]
                    val dx = nx - other.position.x
                    val dz = nz - other.position.z
                    val dSq = dx * dx + dz * dz
                    if (dSq in 0.001f..11.5f) {
                        val d = kotlin.math.sqrt(dSq)
                        val push = (3.4f - d) * 0.55f
                        nx += (dx / d) * push
                        nz += (dz / d) * push
                        vx *= 0.72f
                        vz *= 0.72f
                        if (collisionCooldown <= 0f && abs(driveSpeed) > 4.5f) {
                            val impactSpeed = (abs(driveSpeed) - other.speed * 0.25f).coerceAtLeast(0f)
                            nextDamage = (nextDamage + impactSpeed / 42f).coerceAtMost(1f)
                            collisionCooldown = 0.85f
                        }
                    }
                }
                val groundY = terrainHeightAt(nx, nz) + car.kind.height * 0.5f
                val vy = if (lowGravOrFlipped) car.velocity.y + env.gravity.y * simDt else 0f
                val nextY = if (lowGravOrFlipped) (car.position.y + vy * simDt).coerceIn(groundY, 45f) else groundY
                return@mapIndexed car.copy(
                    position = Vec3(nx, nextY, nz),
                    velocity = Vec3(vx, vy, vz),
                    speed = abs(driveSpeed),
                    yawDegrees = nextYawDeg,
                    damage = nextDamage,
                    collisionCooldownSeconds = collisionCooldown
                )
            }

            // Check upcoming red/yellow traffic light in front of car
            var targetSpeed = car.maxSpeed
            val stopDist = if (env.globalFrictionMultiplier < 0.3f) 3.0f else 9.5f
            for (tl in lights) {
                val isRedForCar = when (car.axis) {
                    RoadAxis.NORTH_SOUTH -> tl.phase != SignalPhase.NS_GREEN
                    RoadAxis.EAST_WEST -> tl.phase != SignalPhase.EW_GREEN
                }
                if (!isRedForCar) continue

                val distToLight = when (car.axis) {
                    RoadAxis.NORTH_SOUTH -> if (abs(car.position.x - tl.x) < 5f) (tl.z - car.position.z) * car.direction else 999f
                    RoadAxis.EAST_WEST -> if (abs(car.position.z - tl.z) < 5f) (tl.x - car.position.x) * car.direction else 999f
                }
                if (distToLight in 4.8f..stopDist + 4.8f) {
                    targetSpeed = 0f
                    break
                }
            }

            // Yield to player or car ahead
            val toPlayer = playerPos - car.position
            if (toPlayer.lengthSq() < 26f) {
                val fwdDot = if (car.axis == RoadAxis.NORTH_SOUTH) toPlayer.z * car.direction else toPlayer.x * car.direction
                if (fwdDot > 0f) targetSpeed = 0f
            }
            for (j in vehicles.indices) {
                if (j == idx) continue
                val other = vehicles[j]
                val d = other.position - car.position
                if (d.lengthSq() < 64f) {
                    val fwdDot = if (car.axis == RoadAxis.NORTH_SOUTH) d.z * car.direction else d.x * car.direction
                    if (fwdDot > 0f && abs(if (car.axis == RoadAxis.NORTH_SOUTH) d.x else d.z) < 2.2f) {
                        targetSpeed = min(targetSpeed, 0f)
                    }
                }
            }

            val accelRate = if (targetSpeed < car.speed) 14f else 6.5f
            val nextSpeed = if (lowGravOrFlipped) car.speed * 0.97f else {
                if (car.speed < targetSpeed) min(targetSpeed, car.speed + accelRate * simDt)
                else max(targetSpeed, car.speed - accelRate * simDt)
            }

            // Apply Reality Card forces (Magnetic, Gravity, Wind, Impulses)
            var vx = if (car.axis == RoadAxis.NORTH_SOUTH) car.velocity.x * 0.9f else car.direction * nextSpeed
            var vz = if (car.axis == RoadAxis.NORTH_SOUTH) car.direction * nextSpeed else car.velocity.z * 0.9f
            if (abs(env.magneticFieldStrength) > 0.5f) {
                val toMag = (env.magneticCenter - car.position).normalized()
                vx += toMag.x * env.magneticFieldStrength * 3.5f * simDt
                vz += toMag.z * env.magneticFieldStrength * 3.5f * simDt
            }

            var nx = car.position.x + vx * simDt
            var nz = car.position.z + vz * simDt
            if (car.axis == RoadAxis.NORTH_SOUTH && abs(nx - car.laneCoord) < 1.5f && !lowGravOrFlipped) {
                nx = car.laneCoord
            } else if (car.axis == RoadAxis.EAST_WEST && abs(nz - car.laneCoord) < 1.5f && !lowGravOrFlipped) {
                nz = car.laneCoord
            }

            // Wrap seamlessly around city perimeter
            if (car.axis == RoadAxis.NORTH_SOUTH) {
                if (nz > ROAD_LIMIT) nz = -ROAD_LIMIT
                if (nz < -ROAD_LIMIT) nz = ROAD_LIMIT
            } else {
                if (nx > ROAD_LIMIT) nx = -ROAD_LIMIT
                if (nx < -ROAD_LIMIT) nx = ROAD_LIMIT
            }

            val groundY = terrainHeightAt(nx, nz) + car.kind.height * 0.5f
            var vy = car.velocity.y + env.gravity.y * simDt
            var ny = car.position.y + vy * simDt
            if (ny <= groundY && env.gravity.y <= 0f) {
                ny = groundY
                vy = if (abs(vy) > 3f && env.globalBounceMultiplier > 1.15f) abs(vy) * 0.65f else 0f
            }
            if (ny > 50f) {
                ny = 50f
                vy = 0f
            }

            val yaw = when (car.axis) {
                RoadAxis.NORTH_SOUTH -> if (car.direction > 0f) 0f else 180f
                RoadAxis.EAST_WEST -> if (car.direction > 0f) 90f else 270f
            }

            car.copy(
                position = Vec3(nx, ny, nz),
                velocity = Vec3(vx, vy, vz),
                speed = nextSpeed,
                yawDegrees = yaw
            )
        }
    }

    /**
     * Uses relative motion over the last simulation tick so a fast car cannot
     * trigger a crime merely because a pedestrian happens to be nearby.
     */
    fun didVehicleStrikeCitizen(
        previousVehicle: TrafficVehicle?,
        currentVehicle: TrafficVehicle?,
        previousCitizens: List<WorldCitizen>,
        currentCitizens: List<WorldCitizen>,
        minimumImpactSpeed: Float = 6.5f
    ): Boolean {
        if (previousVehicle == null || currentVehicle == null) return false
        if (currentVehicle.speed < minimumImpactSpeed) return false
        val previousById = previousCitizens.associateBy { it.id }
        val carStart = previousVehicle.position
        val carEnd = currentVehicle.position
        val moveX = carEnd.x - carStart.x
        val moveZ = carEnd.z - carStart.z

        return currentCitizens.any { citizenNow ->
            val citizenBefore = previousById[citizenNow.id] ?: return@any false
            val relativeStartX = carStart.x - citizenBefore.position.x
            val relativeStartZ = carStart.z - citizenBefore.position.z
            val relativeMoveX = moveX - (citizenNow.position.x - citizenBefore.position.x)
            val relativeMoveZ = moveZ - (citizenNow.position.z - citizenBefore.position.z)
            val relativeMoveLengthSq = relativeMoveX * relativeMoveX + relativeMoveZ * relativeMoveZ
            val closestT = if (relativeMoveLengthSq > 0.0001f) {
                (-(relativeStartX * relativeMoveX + relativeStartZ * relativeMoveZ) / relativeMoveLengthSq).coerceIn(0f, 1f)
            } else 0f
            val closestX = relativeStartX + relativeMoveX * closestT
            val closestZ = relativeStartZ + relativeMoveZ * closestT
            closestX * closestX + closestZ * closestZ < 2.25f
        }
    }

    fun stepCitizens(
        citizens: List<WorldCitizen>,
        lights: List<TrafficLightNode>,
        env: PhysicsEnvironment,
        playerPos: Vec3,
        playerSpeed: Float,
        terrainHeightAt: (Float, Float) -> Float,
        dt: Float
    ): List<WorldCitizen> {
        if (env.isTimeFrozen) return citizens
        val simDt = (dt * env.timeScale.coerceIn(0.05f, 3.0f)).coerceIn(0.001f, 0.05f)
        val lowGrav = env.gravity.y > -4.5f

        return citizens.map { c ->
            val dxFromThreat = c.position.x - playerPos.x
            val dzFromThreat = c.position.z - playerPos.z
            val threatDistance = kotlin.math.sqrt(dxFromThreat * dxFromThreat + dzFromThreat * dzFromThreat)
            val threatStrength = if (playerSpeed > 6.5f && threatDistance < 16f) {
                ((16f - threatDistance) / 16f).coerceIn(0f, 1f)
            } else 0f
            val fear = (c.fearLevel + threatStrength * 2.4f * simDt -
                (if (threatStrength > 0f) 0.08f else 0.62f) * simDt).coerceIn(0f, 1f)
            val panicking = fear > 0.22f && threatDistance < 25f

            var vx = c.velocity.x
            var vz = c.velocity.z
            var dir = c.walkDir

            if (panicking && !lowGrav) {
                // A fast-approaching vehicle makes nearby pedestrians flee instead of
                // continuing their scripted sidewalk loop.
                val awayX = if (threatDistance > 0.01f) dxFromThreat / threatDistance else 1f
                val awayZ = if (threatDistance > 0.01f) dzFromThreat / threatDistance else 0f
                vx = awayX * 3.7f
                vz = awayZ * 3.7f
            } else if (!c.isStaticNpc && !lowGrav) {
                val routineClock = (c.routineClockSeconds + simDt + c.routineOffsetSeconds) % 38f
                val isTakingRoutinePause = routineClock in 27f..29.5f
                val walkSpeed = when (c.role) {
                    CitizenRole.COURIER -> 2.8f
                    CitizenRole.OFFICER -> 2.25f
                    CitizenRole.PEDESTRIAN -> 2.1f
                    CitizenRole.BUILDER -> 1.8f
                    CitizenRole.SCIENTIST -> 1.7f
                    CitizenRole.MAYOR -> 1.5f
                }
                // Pause at crosswalks when the pedestrian signal is red.
                var canWalk = !isTakingRoutinePause
                for (tl in lights) {
                    val nearCrosswalk = if (c.walkAxis == RoadAxis.NORTH_SOUTH) {
                        abs(c.position.x - tl.x) < 8f && abs(c.position.z - tl.z) in 4.0f..6.5f
                    } else {
                        abs(c.position.z - tl.z) < 8f && abs(c.position.x - tl.x) in 4.0f..6.5f
                    }
                    if (nearCrosswalk) {
                        val green = if (c.walkAxis == RoadAxis.NORTH_SOUTH) tl.phase == SignalPhase.NS_GREEN else tl.phase == SignalPhase.EW_GREEN
                        if (!green) {
                            canWalk = false
                            break
                        }
                    }
                }
                if (canWalk) {
                    if (c.walkAxis == RoadAxis.NORTH_SOUTH) vz = dir * walkSpeed else vx = dir * walkSpeed
                } else {
                    vx = 0f
                    vz = 0f
                }
            } else {
                vx *= 0.82f
                vz *= 0.82f
            }

            var nx = (c.position.x + vx * simDt).coerceIn(-145f, 145f)
            var nz = (c.position.z + vz * simDt).coerceIn(-145f, 145f)
            if (!panicking && !c.isStaticNpc) {
                if (c.walkAxis == RoadAxis.NORTH_SOUTH) {
                    if (nz > c.patrolMax) { nz = c.patrolMax; dir = -1f }
                    if (nz < c.patrolMin) { nz = c.patrolMin; dir = 1f }
                } else {
                    if (nx > c.patrolMax) { nx = c.patrolMax; dir = -1f }
                    if (nx < c.patrolMin) { nx = c.patrolMin; dir = 1f }
                }
            }

            val groundY = terrainHeightAt(nx, nz) + 0.9f
            var vy = c.velocity.y + env.gravity.y * simDt
            var ny = c.position.y + vy * simDt
            if (ny <= groundY && env.gravity.y <= 0f) {
                ny = groundY
                vy = 0f
            }
            if (ny > 48f) { ny = 48f; vy = 0f }

            c.copy(
                position = Vec3(nx, ny, nz),
                velocity = Vec3(vx, vy, vz),
                walkDir = dir,
                routineClockSeconds = (c.routineClockSeconds + simDt) % 3800f,
                fearLevel = fear
            )
        }
    }
}
