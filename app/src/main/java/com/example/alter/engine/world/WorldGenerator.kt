package com.example.alter.engine.world

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

object WorldGenerator {

    const val CHUNK_SIZE = 24f

    fun chunkCoordFor(x: Float, z: Float): ChunkCoord {
        return ChunkCoord(
            cx = floor(x / CHUNK_SIZE).toInt(),
            cz = floor(z / CHUNK_SIZE).toInt()
        )
    }

    fun biomeAt(worldSeed: Long, x: Float, z: Float): BiomeType {
        val distOrigin = sqrt(x * x + z * z)
        if (distOrigin < 55f) return BiomeType.CRYSTALLINE_HIGHLANDS
        val angle = kotlin.math.atan2(z.toDouble(), x.toDouble())
        val hash = ((worldSeed % 7) + 7) % 7
        return when {
            x > 65f && z > -40f -> BiomeType.AZURE_OCEAN
            x < -65f -> BiomeType.OBSIDIAN_RUINS
            z < -65f -> BiomeType.BIOLUMINESCENT_FOREST
            z > 65f -> BiomeType.SOLAR_CANYON
            abs(angle) < 0.4 + hash * 0.02 -> BiomeType.CORRUPTED_EXPANSE
            else -> BiomeType.CRYSTALLINE_HIGHLANDS
        }
    }

    fun sampleTerrainHeight(
        worldSeed: Long,
        x: Float,
        z: Float,
        deltas: List<TerrainDelta> = emptyList()
    ): Float {
        val seedPhase = (worldSeed % 1000).toFloat() * 0.013f
        val gentle = sin(x * 0.07f + seedPhase) * cos(z * 0.07f - seedPhase) * 2.2f
        val ridge = sin(x * 0.028f - z * 0.031f + seedPhase) * 3.8f
        val detail = cos(x * 0.19f + z * 0.17f) * 0.45f

        // Keep the downtown city grid [-78..78] level for streets, intersections, cars, and buildings,
        // blending smoothly into procedural hills and surrounding biomes beyond +-96m.
        val maxAxis = kotlin.math.max(abs(x), abs(z))
        val cityBlend = ((maxAxis - 150f) / 30f).coerceIn(0f, 1f)
        var base = (gentle + ridge + detail) * cityBlend

        // Ocean depression on eastern sector outside the city
        if (x > 165f) {
            base -= ((x - 165f) * 0.08f).coerceAtMost(3.5f)
        }

        for (d in deltas) {
            val dx = x - d.x
            val dz = z - d.z
            val dSq = dx * dx + dz * dz
            if (dSq < 49f) {
                val weight = 1f - (sqrt(dSq) / 7f)
                base += d.heightOffset * weight
            }
        }
        return base
    }

    fun generateChunk(
        worldSeed: Long,
        coord: ChunkCoord,
        deltas: List<TerrainDelta>
    ): WorldChunk {
        val originX = coord.cx * CHUNK_SIZE
        val originZ = coord.cz * CHUNK_SIZE
        val biome = biomeAt(worldSeed, originX + CHUNK_SIZE * 0.5f, originZ + CHUNK_SIZE * 0.5f)
        val samples = mutableListOf<Float>()
        for (gx in 0..4) {
            for (gz in 0..4) {
                val wx = originX + gx * (CHUNK_SIZE / 4f)
                val wz = originZ + gz * (CHUNK_SIZE / 4f)
                samples.add(sampleTerrainHeight(worldSeed, wx, wz, deltas))
            }
        }

        // Deterministic landmark props per chunk (kept off city roads)
        val props = mutableListOf<PhysicsBody>()
        val chunkHash = abs((coord.cx * 73856093) xor (coord.cz * 19349663) xor worldSeed.toInt())
        if (!(coord.cx == 0 && coord.cz == 0) && chunkHash % 3 != 0) {
            val px = originX + ((chunkHash % 16) + 4).toFloat()
            val pz = originZ + (((chunkHash / 17) % 16) + 4).toFloat()
            if (!CityTrafficSystem.isInsideRoadGrid(px, pz)) {
                val py = sampleTerrainHeight(worldSeed, px, pz, deltas) + 1.8f
                val shape = when (biome) {
                    BiomeType.CRYSTALLINE_HIGHLANDS -> BodyShape.CRYSTAL
                    BiomeType.OBSIDIAN_RUINS -> BodyShape.PILLAR
                    BiomeType.BIOLUMINESCENT_FOREST -> BodyShape.PRISM
                    BiomeType.AZURE_OCEAN -> BodyShape.BRIDGE
                    BiomeType.CORRUPTED_EXPANSE -> BodyShape.MONOLITH
                    BiomeType.SOLAR_CANYON -> BodyShape.RAMP
                }
                val material = when (biome) {
                    BiomeType.CRYSTALLINE_HIGHLANDS -> MaterialKind.AETHER_CRYSTAL
                    BiomeType.OBSIDIAN_RUINS -> MaterialKind.OBSIDIAN
                    BiomeType.BIOLUMINESCENT_FOREST -> MaterialKind.TIMBER
                    BiomeType.AZURE_OCEAN -> MaterialKind.ICE_GLASS
                    BiomeType.CORRUPTED_EXPANSE -> MaterialKind.CORRUPT_MATTER
                    BiomeType.SOLAR_CANYON -> MaterialKind.SOLAR_GOLD
                }
                props.add(
                    PhysicsBody(
                        id = "chunk_${coord.cx}_${coord.cz}_landmark",
                        label = "${biome.displayName} Formation",
                        shape = shape,
                        material = material,
                        position = Vec3(px, py, pz),
                        size = Vec3(1.8f, 3.4f, 1.8f),
                        isStatic = true,
                        glowColorHex = biome.accentHex
                    )
                )
            }
        }
        return WorldChunk(coord, biome, samples, props)
    }

    fun streamVisibleChunks(
        worldSeed: Long,
        playerPos: Vec3,
        deltas: List<TerrainDelta>,
        radiusChunks: Int = 2
    ): Map<ChunkCoord, WorldChunk> {
        val center = chunkCoordFor(playerPos.x, playerPos.z)
        val result = LinkedHashMap<ChunkCoord, WorldChunk>()
        for (dx in -radiusChunks..radiusChunks) {
            for (dz in -radiusChunks..radiusChunks) {
                val coord = ChunkCoord(center.cx + dx, center.cz + dz)
                result[coord] = generateChunk(worldSeed, coord, deltas)
            }
        }
        return result
    }
}
