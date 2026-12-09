package com.example.alter.ui.world3d.filament

import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.physics.WeatherMode
import com.example.alter.engine.render.AtmosphereLightingState
import com.example.alter.engine.world.BiomeType
import com.example.alter.engine.world.CityTrafficSystem
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WorldGenerator
import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.MathUtils
import com.google.android.filament.VertexBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class MeshBuffers(
    val vertexBuffer: VertexBuffer,
    val indexBuffer: IndexBuffer,
    val indexCount: Int,
    val boundingBox: Box
) {
    fun destroy(engine: Engine) {
        runCatching { engine.destroyVertexBuffer(vertexBuffer) }
        runCatching { engine.destroyIndexBuffer(indexBuffer) }
    }
}

/**
 * Procedural 3D mesh builders for Google Filament PBR & atmospheric geometry.
 * Uses interleaved float vertex buffers (`POSITION`, `TANGENTS`, optional `COLOR`) and 32-bit indices.
 */
object FilamentMeshBuilder {

    // Interleaved layout: pos(3) + tangentQuat(4) = 7 floats (28 bytes)
    private const val SOLID_STRIDE_BYTES = 7 * 4
    // Colored layout: pos(3) + tangentQuat(4) + color(4) = 11 floats (44 bytes)
    private const val COLORED_STRIDE_BYTES = 11 * 4

    fun buildUnitBox(engine: Engine): MeshBuffers {
        val h = 0.5f
        val faces = listOf(
            // normal, vertices CCW
            Triple(Vec3(0f, 0f, 1f), listOf(Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h)), Vec3(1f, 0f, 0f)),
            Triple(Vec3(0f, 0f, -1f), listOf(Vec3(h, -h, -h), Vec3(-h, -h, -h), Vec3(-h, h, -h), Vec3(h, h, -h)), Vec3(-1f, 0f, 0f)),
            Triple(Vec3(1f, 0f, 0f), listOf(Vec3(h, -h, h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(h, h, h)), Vec3(0f, 0f, -1f)),
            Triple(Vec3(-1f, 0f, 0f), listOf(Vec3(-h, -h, -h), Vec3(-h, -h, h), Vec3(-h, h, h), Vec3(-h, h, -h)), Vec3(0f, 0f, 1f)),
            Triple(Vec3(0f, 1f, 0f), listOf(Vec3(-h, h, h), Vec3(h, h, h), Vec3(h, h, -h), Vec3(-h, h, -h)), Vec3(1f, 0f, 0f)),
            Triple(Vec3(0f, -1f, 0f), listOf(Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, -h, h), Vec3(-h, -h, h)), Vec3(1f, 0f, 0f))
        )
        val vList = ArrayList<Float>(24 * 7)
        val iList = ArrayList<Int>(36)
        val q = FloatArray(4)
        var baseV = 0
        for ((n, corners, tan) in faces) {
            val bitan = cross(n, tan).normalized()
            MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)
            for (c in corners) {
                vList.add(c.x); vList.add(c.y); vList.add(c.z)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
            }
            iList.add(baseV); iList.add(baseV + 1); iList.add(baseV + 2)
            iList.add(baseV); iList.add(baseV + 2); iList.add(baseV + 3)
            baseV += 4
        }
        return uploadSolidMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(0f, 0f, 0f, h, h, h))
    }

    fun buildUvSphere(engine: Engine, rings: Int = 10, sectors: Int = 16): MeshBuffers {
        val vList = ArrayList<Float>((rings + 1) * (sectors + 1) * 7)
        val iList = ArrayList<Int>(rings * sectors * 6)
        val q = FloatArray(4)
        val r = 0.5f
        for (ri in 0..rings) {
            val phi = PI.toFloat() * ri / rings
            val y = cos(phi)
            val sinPhi = sin(phi)
            for (si in 0..sectors) {
                val theta = 2f * PI.toFloat() * si / sectors
                val x = sinPhi * cos(theta)
                val z = sinPhi * sin(theta)
                val n = Vec3(x, y, z).normalized()
                val tan = Vec3(-sin(theta), 0f, cos(theta)).normalized()
                val bitan = cross(n, tan).normalized()
                MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)
                vList.add(x * r); vList.add(y * r); vList.add(z * r)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
            }
        }
        val stride = sectors + 1
        for (ri in 0 until rings) {
            for (si in 0 until sectors) {
                val a = ri * stride + si
                val b = a + stride
                iList.add(a); iList.add(b); iList.add(a + 1)
                iList.add(a + 1); iList.add(b); iList.add(b + 1)
            }
        }
        return uploadSolidMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(0f, 0f, 0f, r, r, r))
    }

    fun buildOctaCrystal(engine: Engine): MeshBuffers {
        val top = Vec3(0f, 0.5f, 0f)
        val bot = Vec3(0f, -0.5f, 0f)
        val ring = listOf(Vec3(0.5f, 0f, 0f), Vec3(0f, 0f, 0.5f), Vec3(-0.5f, 0f, 0f), Vec3(0f, 0f, -0.5f))
        val tris = mutableListOf<Triple<Vec3, Vec3, Vec3>>()
        for (i in 0 until 4) {
            val a = ring[i]
            val b = ring[(i + 1) % 4]
            tris.add(Triple(top, b, a))
            tris.add(Triple(bot, a, b))
        }
        return buildTriangleSoup(engine, tris, Box(0f, 0f, 0f, 0.5f, 0.5f, 0.5f))
    }

    fun buildDiscMesh(engine: Engine, segments: Int = 18): MeshBuffers {
        val vList = ArrayList<Float>((segments + 2) * 11)
        val iList = ArrayList<Int>(segments * 3)
        val q = FloatArray(4)
        MathUtils.packTangentFrame(1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, q, 0)
        // Center vertex (dark soft shadow)
        vList.add(0f); vList.add(0f); vList.add(0f)
        vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
        vList.add(0.01f); vList.add(0.01f); vList.add(0.02f); vList.add(0.46f)
        for (s in 0..segments) {
            val a = 2f * PI.toFloat() * s / segments
            vList.add(cos(a) * 0.5f); vList.add(0f); vList.add(sin(a) * 0.5f)
            vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
            vList.add(0.01f); vList.add(0.01f); vList.add(0.02f); vList.add(0.0f)
        }
        for (s in 1..segments) {
            iList.add(0); iList.add(s); iList.add(s + 1)
        }
        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(0f, 0f, 0f, 0.6f, 0.1f, 0.6f))
    }

    /**
     * Multi-ring heightmap LOD terrain mesh centered on the player.
     * Inner ring uses high-density 2.6m sampling; outer horizon ring smoothly reduces density for 30+ fps.
     */
    fun buildTerrainLodMesh(
        engine: Engine,
        worldSeed: Long,
        centerX: Float,
        centerZ: Float,
        deltas: List<TerrainDelta>,
        env: PhysicsEnvironment,
        visualTheme: VisualThemeMode
    ): MeshBuffers {
        val vList = ArrayList<Float>(12000)
        val iList = ArrayList<Int>(18000)
        val q = FloatArray(4)
        val snapX = floor(centerX / 4f) * 4f
        val snapZ = floor(centerZ / 4f) * 4f

        fun appendRing(gridHalfCells: Int, stepMeters: Float, innerSkipMeters: Float) {
            val baseVertex = vList.size / 11
            val cols = gridHalfCells * 2 + 1
            for (gz in -gridHalfCells..gridHalfCells) {
                for (gx in -gridHalfCells..gridHalfCells) {
                    val wx = snapX + gx * stepMeters
                    val wz = snapZ + gz * stepMeters
                    val h = WorldGenerator.sampleTerrainHeight(worldSeed, wx, wz, deltas)
                    val hx = WorldGenerator.sampleTerrainHeight(worldSeed, wx + 1.2f, wz, deltas)
                    val hz = WorldGenerator.sampleTerrainHeight(worldSeed, wx, wz + 1.2f, deltas)
                    val n = Vec3(h - hx, 1.2f, h - hz).normalized()
                    val tan = Vec3(1.2f, hx - h, 0f).normalized()
                    val bitan = cross(n, tan).normalized()
                    MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)

                    val (r, g, b) = sampleBiomeLinearColor(worldSeed, wx, wz, h, env.waterLevelY, visualTheme)
                    vList.add(wx); vList.add(h); vList.add(wz)
                    vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                    vList.add(r); vList.add(g); vList.add(b); vList.add(1f)
                }
            }
            for (gz in 0 until cols - 1) {
                for (gx in 0 until cols - 1) {
                    val cellCx = snapX + (gx - gridHalfCells + 0.5f) * stepMeters
                    val cellCz = snapZ + (gz - gridHalfCells + 0.5f) * stepMeters
                    if (innerSkipMeters > 0f &&
                        abs(cellCx - snapX) < innerSkipMeters &&
                        abs(cellCz - snapZ) < innerSkipMeters
                    ) continue
                    val i0 = baseVertex + gz * cols + gx
                    val i1 = i0 + 1
                    val i2 = i0 + cols
                    val i3 = i2 + 1
                    iList.add(i0); iList.add(i2); iList.add(i1)
                    iList.add(i1); iList.add(i2); iList.add(i3)
                }
            }
        }

        // High-detail inner LOD (2.8m cells out to +-39m), Medium LOD (8.4m out to +-126m), Horizon (22m out to +-264m)
        appendRing(gridHalfCells = 14, stepMeters = 2.8f, innerSkipMeters = 0f)
        appendRing(gridHalfCells = 15, stepMeters = 8.4f, innerSkipMeters = 36f)
        appendRing(gridHalfCells = 12, stepMeters = 22.0f, innerSkipMeters = 120f)

        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(snapX, 0f, snapZ, 280f, 60f, 280f))
    }

    fun buildCityRoadsMesh(engine: Engine): MeshBuffers {
        val vList = ArrayList<Float>(10000)
        val iList = ArrayList<Int>(6000)
        val q = FloatArray(4)
        MathUtils.packTangentFrame(1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, q, 0)

        fun addQuad(x0: Float, x1: Float, z0: Float, z1: Float, y: Float, r: Float, g: Float, b: Float) {
            val base = vList.size / 11
            val pts = listOf(Vec3(x0, y, z0), Vec3(x0, y, z1), Vec3(x1, y, z1), Vec3(x1, y, z0))
            for (p in pts) {
                vList.add(p.x); vList.add(p.y); vList.add(p.z)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                vList.add(r); vList.add(g); vList.add(b); vList.add(1f)
            }
            iList.add(base); iList.add(base + 1); iList.add(base + 2)
            iList.add(base); iList.add(base + 2); iList.add(base + 3)
        }

        val roadHalf = CityTrafficSystem.ROAD_HALF_WIDTH
        val sidewalkW = 2.5f
        val lim = CityTrafficSystem.ROAD_LIMIT + 4f

        for (ax in CityTrafficSystem.avenueCoords) {
            // Sidewalks
            addQuad(ax - roadHalf - sidewalkW, ax + roadHalf + sidewalkW, -lim, lim, 0.03f, 0.16f, 0.18f, 0.22f)
            // Asphalt
            addQuad(ax - roadHalf, ax + roadHalf, -lim, lim, 0.05f, 0.025f, 0.028f, 0.036f)
            // Dashed yellow centerlines
            var z = -lim + 2f
            while (z < lim - 2f) {
                if (CityTrafficSystem.avenueCoords.none { abs(z - it) < roadHalf + 2f }) {
                    addQuad(ax - 0.12f, ax + 0.12f, z, z + 3.2f, 0.065f, 0.85f, 0.62f, 0.02f)
                }
                z += 6.4f
            }
        }
        for (az in CityTrafficSystem.avenueCoords) {
            addQuad(-lim, lim, az - roadHalf - sidewalkW, az + roadHalf + sidewalkW, 0.035f, 0.16f, 0.18f, 0.22f)
            addQuad(-lim, lim, az - roadHalf, az + roadHalf, 0.055f, 0.025f, 0.028f, 0.036f)
            var x = -lim + 2f
            while (x < lim - 2f) {
                if (CityTrafficSystem.avenueCoords.none { abs(x - it) < roadHalf + 2f }) {
                    addQuad(x, x + 3.2f, az - 0.12f, az + 0.12f, 0.068f, 0.85f, 0.62f, 0.02f)
                }
                x += 6.4f
            }
        }
        // Zebra crosswalks
        for (ax in CityTrafficSystem.avenueCoords) {
            for (az in CityTrafficSystem.avenueCoords) {
                for (stripe in -2..2) {
                    val off = stripe * 1.45f
                    addQuad(ax + off - 0.3f, ax + off + 0.3f, az - roadHalf - 2.1f, az - roadHalf - 0.3f, 0.07f, 0.78f, 0.82f, 0.88f)
                    addQuad(ax + off - 0.3f, ax + off + 0.3f, az + roadHalf + 0.3f, az + roadHalf + 2.1f, 0.07f, 0.78f, 0.82f, 0.88f)
                    addQuad(ax - roadHalf - 2.1f, ax - roadHalf - 0.3f, az + off - 0.3f, az + off + 0.3f, 0.07f, 0.78f, 0.82f, 0.88f)
                    addQuad(ax + roadHalf + 0.3f, ax + roadHalf + 2.1f, az + off - 0.3f, az + off + 0.3f, 0.07f, 0.78f, 0.82f, 0.88f)
                }
            }
        }

        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(0f, 0f, 0f, lim + 2f, 1f, lim + 2f))
    }

    /**
     * Animated ocean/basin water mesh with wave crest elevation & foam encoding in vertex alpha.
     */
    fun buildWaterGridMesh(
        engine: Engine,
        worldSeed: Long,
        deltas: List<TerrainDelta>,
        env: PhysicsEnvironment,
        animTime: Float
    ): MeshBuffers {
        val waterYBase = if (env.liquidGroundFactor > 0f) 0.32f else env.waterLevelY
        val minX = if (env.liquidGroundFactor > 0f) -150f else 56f
        val maxX = 240f
        val minZ = -180f
        val maxZ = 180f
        val nx = 22
        val nz = 24
        val vList = ArrayList<Float>((nx + 1) * (nz + 1) * 11)
        val iList = ArrayList<Int>(nx * nz * 6)
        val q = FloatArray(4)

        for (iz in 0..nz) {
            val wz = minZ + (maxZ - minZ) * (iz.toFloat() / nz)
            for (ix in 0..nx) {
                val wx = minX + (maxX - minX) * (ix.toFloat() / nx)
                val wave = sin(wx * 0.14f + animTime * 2.1f) * 0.14f + cos(wz * 0.17f - animTime * 1.6f) * 0.11f
                val wy = waterYBase + wave
                val dWx = cos(wx * 0.14f + animTime * 2.1f) * 0.14f * 0.14f
                val dWz = -sin(wz * 0.17f - animTime * 1.6f) * 0.17f * 0.11f
                val n = Vec3(-dWx, 1f, -dWz).normalized()
                val tan = Vec3(1f, dWx, 0f).normalized()
                val bitan = cross(n, tan).normalized()
                MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)

                val terrainY = WorldGenerator.sampleTerrainHeight(worldSeed, wx, wz, deltas)
                val depth = (wy - terrainY).coerceAtLeast(0f)
                val shallowT = (1f - (depth / 3.5f)).coerceIn(0f, 1f)
                val foam = if (abs(wy - terrainY) < 0.45f) 1f else max(0f, wave * 2.2f - 0.12f)
                val r = 0.01f + shallowT * 0.05f
                val g = 0.12f + shallowT * 0.34f
                val b = 0.28f + shallowT * 0.38f

                vList.add(wx); vList.add(wy); vList.add(wz)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                vList.add(r); vList.add(g); vList.add(b); vList.add(foam.coerceIn(0f, 1f))
            }
        }
        val cols = nx + 1
        for (iz in 0 until nz) {
            for (ix in 0 until nx) {
                val i0 = iz * cols + ix
                val i1 = i0 + 1
                val i2 = i0 + cols
                val i3 = i2 + 1
                iList.add(i0); iList.add(i2); iList.add(i1)
                iList.add(i1); iList.add(i2); iList.add(i3)
            }
        }
        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box((minX + maxX) * 0.5f, waterYBase, 0f, 200f, 4f, 200f))
    }

    /**
     * Batched instanced-style trees and boulders placed procedurally across non-road terrain.
     */
    fun buildVegetationAndRocksMesh(
        engine: Engine,
        worldSeed: Long,
        deltas: List<TerrainDelta>,
        env: PhysicsEnvironment
    ): MeshBuffers {
        val vList = ArrayList<Float>(16000)
        val iList = ArrayList<Int>(12000)
        val q = FloatArray(4)

        fun addBoxColored(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val faces = listOf(
                Pair(Vec3(0f, 0f, 1f), listOf(Vec3(cx - hx, cy - hy, cz + hz), Vec3(cx + hx, cy - hy, cz + hz), Vec3(cx + hx, cy + hy, cz + hz), Vec3(cx - hx, cy + hy, cz + hz))),
                Pair(Vec3(0f, 0f, -1f), listOf(Vec3(cx + hx, cy - hy, cz - hz), Vec3(cx - hx, cy - hy, cz - hz), Vec3(cx - hx, cy + hy, cz - hz), Vec3(cx + hx, cy + hy, cz - hz))),
                Pair(Vec3(1f, 0f, 0f), listOf(Vec3(cx + hx, cy - hy, cz + hz), Vec3(cx + hx, cy - hy, cz - hz), Vec3(cx + hx, cy + hy, cz - hz), Vec3(cx + hx, cy + hy, cz + hz))),
                Pair(Vec3(-1f, 0f, 0f), listOf(Vec3(cx - hx, cy - hy, cz - hz), Vec3(cx - hx, cy - hy, cz + hz), Vec3(cx - hx, cy + hy, cz + hz), Vec3(cx - hx, cy + hy, cz - hz))),
                Pair(Vec3(0f, 1f, 0f), listOf(Vec3(cx - hx, cy + hy, cz + hz), Vec3(cx + hx, cy + hy, cz + hz), Vec3(cx + hx, cy + hy, cz - hz), Vec3(cx - hx, cy + hy, cz - hz)))
            )
            for ((n, corners) in faces) {
                val base = vList.size / 11
                val tan = if (abs(n.y) > 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)
                val bitan = cross(n, tan).normalized()
                MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)
                for (c in corners) {
                    vList.add(c.x); vList.add(c.y); vList.add(c.z)
                    vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                    vList.add(r); vList.add(g); vList.add(b); vList.add(1f)
                }
                iList.add(base); iList.add(base + 1); iList.add(base + 2)
                iList.add(base); iList.add(base + 2); iList.add(base + 3)
            }
        }

        // Deterministic grid of park trees & biome boulders outside roads/buildings/water
        for (gx in -110..110 step 14) {
            for (gz in -110..110 step 14) {
                val hash = abs((gx * 73856093) xor (gz * 19349663) xor worldSeed.toInt())
                if (hash % 5 > 2) continue
                val wx = gx + ((hash % 9) - 4).toFloat()
                val wz = gz + (((hash / 11) % 9) - 4).toFloat()
                if (CityTrafficSystem.isInsideRoadGrid(wx, wz)) continue
                if (abs(abs(wx) - 18f) < 9f && abs(abs(wz) - 18f) < 9f) continue
                val groundY = WorldGenerator.sampleTerrainHeight(worldSeed, wx, wz, deltas)
                if (groundY < env.waterLevelY + 0.35f) continue

                if (hash % 4 == 0) {
                    // Boulder cluster
                    val scale = 0.8f + (hash % 10) * 0.14f
                    addBoxColored(wx, groundY + scale * 0.45f, wz, scale * 1.4f, scale, scale * 1.2f, 0.22f, 0.25f, 0.29f)
                } else {
                    // Tree trunk + layered canopy
                    val trunkH = 2.6f + (hash % 3) * 0.65f
                    addBoxColored(wx, groundY + trunkH * 0.5f, wz, 0.5f, trunkH, 0.5f, 0.14f, 0.08f, 0.04f)
                    val biome = WorldGenerator.biomeAt(worldSeed, wx, wz)
                    val (lr, lg, lb) = when (biome) {
                        BiomeType.BIOLUMINESCENT_FOREST -> Triple(0.03f, 0.42f, 0.28f)
                        BiomeType.SOLAR_CANYON -> Triple(0.32f, 0.24f, 0.05f)
                        BiomeType.CORRUPTED_EXPANSE -> Triple(0.32f, 0.05f, 0.22f)
                        else -> Triple(0.05f, 0.24f, 0.09f)
                    }
                    addBoxColored(wx, groundY + trunkH + 0.9f, wz, 2.5f, 1.9f, 2.5f, lr, lg, lb)
                    addBoxColored(wx, groundY + trunkH + 2.2f, wz, 1.6f, 1.4f, 1.6f, lr * 1.25f, lg * 1.25f, lb * 1.15f)
                }
            }
        }
        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(0f, 2f, 0f, 140f, 30f, 140f))
    }

    /**
     * Dynamic sky elements (stars, clouds, sun/moon orb, golden-hour light shafts, rain/spores/shockwave).
     */
    fun buildAtmosphereAndParticlesMesh(
        engine: Engine,
        playerPos: Vec3,
        atmo: AtmosphereLightingState,
        env: PhysicsEnvironment,
        animTime: Float,
        lastShockwaveTimeMs: Long
    ): MeshBuffers {
        val vList = ArrayList<Float>(6000)
        val iList = ArrayList<Int>(2000)
        val q = FloatArray(4)
        MathUtils.packTangentFrame(1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, q, 0)

        fun addBillboard(cx: Float, cy: Float, cz: Float, hw: Float, hh: Float, r: Float, g: Float, b: Float, a: Float) {
            val base = vList.size / 11
            val pts = listOf(
                Vec3(cx - hw, cy - hh, cz),
                Vec3(cx + hw, cy - hh, cz),
                Vec3(cx + hw, cy + hh, cz),
                Vec3(cx - hw, cy + hh, cz)
            )
            for (p in pts) {
                vList.add(p.x); vList.add(p.y); vList.add(p.z)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                vList.add(r); vList.add(g); vList.add(b); vList.add(a.coerceIn(0f, 1f))
            }
            iList.add(base); iList.add(base + 1); iList.add(base + 2)
            iList.add(base); iList.add(base + 2); iList.add(base + 3)
        }

        // Sun / Moon Disc + Light Shafts
        val skyCenter = playerPos + atmo.sunDirectionToSky * 145f
        val orbCol = atmo.sunColorRgb
        addBillboard(skyCenter.x, skyCenter.y, skyCenter.z, 9f, 9f, orbCol.first * 1.8f, orbCol.second * 1.8f, orbCol.third * 1.8f, 0.92f)
        if (atmo.lightShaftIntensity > 0.08f) {
            for (s in -1..1) {
                val shaftX = skyCenter.x * 0.45f + s * 16f
                addBillboard(shaftX, playerPos.y + 24f, skyCenter.z * 0.45f, 5.5f, 34f, 1f, 0.72f, 0.34f, atmo.lightShaftIntensity * 0.18f)
            }
        }

        // Night Stars
        if (atmo.starVisibility > 0.1f) {
            for (i in 0..38) {
                val theta = (i * 1.73f + animTime * 0.01f) % (2f * PI.toFloat())
                val phi = 0.25f + (i % 7) * 0.15f
                val sx = playerPos.x + cos(theta) * cos(phi) * 155f
                val sy = playerPos.y + sin(phi) * 140f + 22f
                val sz = playerPos.z + sin(theta) * cos(phi) * 155f
                val twinkle = 0.45f + 0.55f * abs(sin(animTime * 2.1f + i))
                addBillboard(sx, sy, sz, 0.55f, 0.55f, 0.95f, 0.98f, 1f, atmo.starVisibility * twinkle)
            }
        }

        // Drifting Cloud Puffs
        for (i in 0..11) {
            val angle = i * (2f * PI.toFloat() / 12f) + animTime * 0.008f
            val dist = 68f + (i % 3) * 26f
            val cx = playerPos.x + cos(angle) * dist
            val cz = playerPos.z + sin(angle) * dist
            val cy = 48f + (i % 4) * 5f
            val shade = if (atmo.nightFactor > 0.5f) 0.18f else 0.92f
            addBillboard(cx, cy, cz, 14f, 3.4f, shade, shade * (1f - atmo.goldenHourFactor * 0.18f), shade, 0.42f)
        }

        // Rain Streaks / Magnetic or Corruption Spores
        if (atmo.rainIntensity > 0.2f) {
            for (i in 0..48) {
                val rx = playerPos.x + ((i * 37 % 44) - 22f)
                val rz = playerPos.z + ((i * 53 % 44) - 22f)
                val ry = playerPos.y + 18f - ((animTime * 24f + i * 2.3f) % 20f)
                addBillboard(rx, ry, rz, 0.06f, 0.85f, 0.58f, 0.82f, 1.0f, 0.55f)
            }
        } else if (env.weatherMode == WeatherMode.MAGNETIC_STORM || env.weatherMode == WeatherMode.CORRUPTION_SPORE) {
            val isCorrupt = env.weatherMode == WeatherMode.CORRUPTION_SPORE
            for (i in 0..28) {
                val px = playerPos.x + sin(animTime * 0.7f + i) * 18f
                val pz = playerPos.z + cos(animTime * 0.9f + i * 1.4f) * 18f
                val py = playerPos.y + 1.2f + ((i * 1.7f + animTime * 2f) % 9f)
                addBillboard(px, py, pz, 0.2f, 0.2f, if (isCorrupt) 0.95f else 0.9f, 0.2f, 0.85f, 0.72f)
            }
        }

        // Radial Kinetic Shockwave Pulse Ring
        val pulseAge = (System.currentTimeMillis() - lastShockwaveTimeMs) / 1000f
        if (pulseAge in 0f..0.75f) {
            val r = 1.5f + pulseAge * 24f
            val alpha = (1f - pulseAge / 0.75f).coerceIn(0f, 1f) * 0.75f
            for (s in 0..15) {
                val a = s * (2f * PI.toFloat() / 16f)
                addBillboard(playerPos.x + cos(a) * r, playerPos.y + 0.6f, playerPos.z + sin(a) * r, 0.75f, 0.35f, 0.1f, 0.95f, 1f, alpha)
            }
        }

        return uploadColoredMesh(engine, vList.toFloatArray(), iList.toIntArray(), Box(playerPos.x, playerPos.y + 20f, playerPos.z, 220f, 180f, 220f))
    }

    private fun sampleBiomeLinearColor(
        worldSeed: Long,
        wx: Float,
        wz: Float,
        height: Float,
        waterLevelY: Float,
        theme: VisualThemeMode
    ): Triple<Float, Float, Float> {
        val inCity = abs(wx) <= 82f && abs(wz) <= 82f
        val biome = WorldGenerator.biomeAt(worldSeed, wx, wz)
        val hex = when {
            theme == VisualThemeMode.SURREAL_EXPERIMENTAL -> 0xFF4C1D95
            height < waterLevelY + 0.55f -> 0xFFC2A878 // Shoreline sand
            theme == VisualThemeMode.REALISTIC && inCity -> 0xFF2B5B3F // Urban parkland lawns
            theme == VisualThemeMode.REALISTIC -> when (biome) {
                BiomeType.BIOLUMINESCENT_FOREST -> 0xFF1F4D3A
                BiomeType.SOLAR_CANYON -> 0xFF7A4B2A
                BiomeType.OBSIDIAN_RUINS -> 0xFF2B2F3C
                BiomeType.AZURE_OCEAN -> 0xFF1E3A5F
                BiomeType.CORRUPTED_EXPANSE -> 0xFF421C3F
                BiomeType.CRYSTALLINE_HIGHLANDS -> 0xFF2E4E3D
            }
            else -> biome.groundHex
        }
        return FilamentMaterialLibrary.hexToLinearRgb(hex)
    }

    private fun buildTriangleSoup(
        engine: Engine,
        tris: List<Triple<Vec3, Vec3, Vec3>>,
        bounds: Box
    ): MeshBuffers {
        val vList = ArrayList<Float>(tris.size * 21)
        val iList = ArrayList<Int>(tris.size * 3)
        val q = FloatArray(4)
        var idx = 0
        for ((a, b, c) in tris) {
            val e1 = b - a
            val e2 = c - a
            val n = cross(e1, e2).normalized()
            val tan = e1.normalized()
            val bitan = cross(n, tan).normalized()
            MathUtils.packTangentFrame(tan.x, tan.y, tan.z, bitan.x, bitan.y, bitan.z, n.x, n.y, n.z, q, 0)
            for (p in listOf(a, b, c)) {
                vList.add(p.x); vList.add(p.y); vList.add(p.z)
                vList.add(q[0]); vList.add(q[1]); vList.add(q[2]); vList.add(q[3])
                iList.add(idx++)
            }
        }
        return uploadSolidMesh(engine, vList.toFloatArray(), iList.toIntArray(), bounds)
    }

    private fun uploadSolidMesh(
        engine: Engine,
        vertices: FloatArray,
        indices: IntArray,
        bounds: Box
    ): MeshBuffers {
        val vCount = vertices.size / 7
        val vBuf = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(vertices).flip()
        val vb = VertexBuffer.Builder()
            .vertexCount(vCount)
            .bufferCount(1)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, SOLID_STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, SOLID_STRIDE_BYTES)
            .build(engine)
        vb.setBufferAt(engine, 0, vBuf)

        val iBuf = ByteBuffer.allocateDirect(indices.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        iBuf.put(indices).flip()
        val ib = IndexBuffer.Builder()
            .indexCount(indices.size)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        ib.setBuffer(engine, iBuf)
        return MeshBuffers(vb, ib, indices.size, bounds)
    }

    private fun uploadColoredMesh(
        engine: Engine,
        vertices: FloatArray,
        indices: IntArray,
        bounds: Box
    ): MeshBuffers {
        val vCount = max(1, vertices.size / 11)
        val safeVerts = if (vertices.isEmpty()) floatArrayOf(0f, -999f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f) else vertices
        val safeIdx = if (indices.isEmpty()) intArrayOf(0, 0, 0) else indices
        val vBuf = ByteBuffer.allocateDirect(safeVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vBuf.put(safeVerts).flip()
        val vb = VertexBuffer.Builder()
            .vertexCount(vCount)
            .bufferCount(1)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, COLORED_STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 12, COLORED_STRIDE_BYTES)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 0, VertexBuffer.AttributeType.FLOAT4, 28, COLORED_STRIDE_BYTES)
            .build(engine)
        vb.setBufferAt(engine, 0, vBuf)

        val iBuf = ByteBuffer.allocateDirect(safeIdx.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        iBuf.put(safeIdx).flip()
        val ib = IndexBuffer.Builder()
            .indexCount(safeIdx.size)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
        ib.setBuffer(engine, iBuf)
        return MeshBuffers(vb, ib, safeIdx.size, bounds)
    }

    private fun cross(a: Vec3, b: Vec3): Vec3 = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )
}
