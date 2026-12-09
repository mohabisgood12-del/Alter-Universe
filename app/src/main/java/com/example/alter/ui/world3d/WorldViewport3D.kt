package com.example.alter.ui.world3d

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsConstraint
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.physics.WeatherMode
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.CityTrafficSystem
import com.example.alter.engine.world.DiscoveryRecord
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.PeerPlayer
import com.example.alter.engine.world.RoadAxis
import com.example.alter.engine.world.SignalPhase
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.TrafficLightNode
import com.example.alter.engine.world.TrafficVehicle
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WorldCitizen
import com.example.alter.engine.world.WorldGenerator
import com.example.alter.engine.world.WorldNote
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class ProjectedPt(val x: Float, val y: Float, val depth: Float, val worldPos: Vec3)
private data class BodyHitbox(val bodyId: String, val cx: Float, val cy: Float, val radius: Float, val depth: Float)

private data class ShadedQuad(
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val depth: Float,
    val fill: Color,
    val stroke: Color?
)

@Composable
fun WorldViewport3D(
    worldSeed: Long,
    terrainDeltas: List<TerrainDelta>,
    bodies: List<PhysicsBody>,
    constraints: List<PhysicsConstraint>,
    trafficLights: List<TrafficLightNode>,
    vehicles: List<TrafficVehicle>,
    citizens: List<WorldCitizen>,
    env: PhysicsEnvironment,
    player: PlayerAvatarPhysics,
    peers: List<PeerPlayer>,
    notes: List<WorldNote>,
    discoveries: List<DiscoveryRecord>,
    cameraMode: CameraMode,
    visualTheme: VisualThemeMode,
    quality: GraphicsQuality,
    selectedBodyId: String?,
    isGrabToolActive: Boolean,
    lastShockwaveTimeMs: Long,
    onCameraDrag: (Float, Float) -> Unit,
    onSelectBody: (String?) -> Unit,
    onFlingBody: (String, Vec3) -> Unit,
    modifier: Modifier = Modifier,
    timeOfDayHours: Float = 10.5f
) {
    var animTime by remember { mutableFloatStateOf(0f) }
    val hitboxes = remember { mutableListOf<BodyHitbox>() }
    var grabbedBodyId by remember { mutableStateOf<String?>(null) }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val pillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            animTime = (animTime + 0.033f) % 628f
            delay(33L)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(cameraMode, isGrabToolActive) {
                detectTapGestures { tapOffset ->
                    val hit = hitboxes
                        .filter { hb ->
                            val dx = tapOffset.x - hb.cx
                            val dy = tapOffset.y - hb.cy
                            dx * dx + dy * dy <= (hb.radius * 1.5f) * (hb.radius * 1.5f)
                        }
                        .minByOrNull { it.depth }
                    onSelectBody(hit?.bodyId)
                }
            }
            .pointerInput(cameraMode, isGrabToolActive, player.yawDegrees) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (isGrabToolActive) {
                            val hit = hitboxes
                                .filter { hb ->
                                    val dx = startOffset.x - hb.cx
                                    val dy = startOffset.y - hb.cy
                                    dx * dx + dy * dy <= (hb.radius * 1.6f) * (hb.radius * 1.6f)
                                }
                                .minByOrNull { it.depth }
                            grabbedBodyId = hit?.bodyId?.takeUnless { it.startsWith("vehicle:") || it.startsWith("citizen:") }
                            if (hit != null) onSelectBody(hit.bodyId)
                        }
                    },
                    onDragEnd = { grabbedBodyId = null },
                    onDragCancel = { grabbedBodyId = null }
                ) { change, dragAmount ->
                    change.consume()
                    val activeGrab = grabbedBodyId
                    if (isGrabToolActive && activeGrab != null) {
                        val yawRad = Math.toRadians(player.yawDegrees.toDouble())
                        val rightX = cos(yawRad).toFloat()
                        val rightZ = -sin(yawRad).toFloat()
                        val impulse = Vec3(
                            x = rightX * dragAmount.x * 0.14f,
                            y = (-dragAmount.y * 0.16f).coerceIn(-6f, 8f),
                            z = rightZ * dragAmount.x * 0.14f
                        )
                        onFlingBody(activeGrab, impulse)
                    } else {
                        onCameraDrag(dragAmount.x * 0.28f, dragAmount.y * 0.18f)
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // 1. Atmospheric Skybox (Daylight, Golden Hour & Night Sky + Weather)
        drawRichSkybox(visualTheme, env, timeOfDayHours, player.yawDegrees, animTime, w, h)

        // 2. Camera Transform
        val yawRad = Math.toRadians(
            (if (cameraMode == CameraMode.CINEMATIC) {
                player.yawDegrees + animTime * 14f
            } else {
                player.yawDegrees
            }).toDouble()
        )
        val pitchRad = Math.toRadians(
            when (cameraMode) {
                CameraMode.TOP_DOWN -> -76.0
                CameraMode.FIRST_PERSON -> player.pitchDegrees.toDouble()
                CameraMode.FREE_CAMERA -> (player.pitchDegrees - 10f).toDouble()
                CameraMode.CINEMATIC -> -18.0
                CameraMode.THIRD_PERSON -> (player.pitchDegrees - 14f).toDouble()
            }
        )

        val camDist = when (cameraMode) {
            CameraMode.FIRST_PERSON -> 0.1f
            CameraMode.THIRD_PERSON -> 13.5f
            CameraMode.TOP_DOWN -> 26f
            CameraMode.FREE_CAMERA -> 20f
            CameraMode.CINEMATIC -> 17f
        }
        val camHeight = when (cameraMode) {
            CameraMode.FIRST_PERSON -> 1.7f
            CameraMode.TOP_DOWN -> 24f
            CameraMode.FREE_CAMERA -> 8.5f
            CameraMode.CINEMATIC -> 6.2f
            CameraMode.THIRD_PERSON -> 4.4f
        }

        val camPos = Vec3(
            x = player.position.x - sin(yawRad).toFloat() * camDist,
            y = player.position.y + camHeight,
            z = player.position.z - cos(yawRad).toFloat() * camDist
        )

        val cosY = cos(yawRad).toFloat()
        val sinY = sin(yawRad).toFloat()
        val cosP = cos(pitchRad).toFloat()
        val sinP = sin(pitchRad).toFloat()
        val fovScale = min(w, h) * (1.02f + env.dimensionFold * 0.35f)

        fun project(worldPt: Vec3): ProjectedPt? {
            val dx = worldPt.x - camPos.x
            val dy = worldPt.y - camPos.y
            val dz = worldPt.z - camPos.z
            val rx = dx * cosY - dz * sinY
            val rz1 = dx * sinY + dz * cosY
            val ry = dy * cosP - rz1 * sinP
            val rz = dy * sinP + rz1 * cosP
            if (rz <= 0.55f) return null
            val sx = w * 0.5f + (rx / rz) * fovScale
            val sy = h * 0.48f - (ry / rz) * fovScale
            return ProjectedPt(sx, sy, rz, worldPt)
        }

        // 3. Lit, Filled-Polygon 3D Terrain Mesh + Urban Parkland/Sidewalk Shading
        val steps = quality.renderTerrainGridSteps
        val cellSize = 4.2f
        val halfSpan = (steps / 2) * cellSize
        val baseX = (player.position.x / cellSize).toInt() * cellSize
        val baseZ = (player.position.z / cellSize).toInt() * cellSize
        val sunDir = Vec3(0.45f, 0.82f, 0.35f).normalized()

        val terrainQuads = ArrayList<ShadedQuad>(steps * steps)
        for (ix in 0 until steps) {
            for (iz in 0 until steps) {
                val wx0 = baseX - halfSpan + ix * cellSize
                val wz0 = baseZ - halfSpan + iz * cellSize
                val wx1 = wx0 + cellSize
                val wz1 = wz0 + cellSize

                fun sampleStyled(x: Float, z: Float): Float {
                    val raw = WorldGenerator.sampleTerrainHeight(worldSeed, x, z, terrainDeltas)
                    return if (visualTheme == VisualThemeMode.VOXEL_INSPIRED) floor(raw * 1.2f) / 1.2f else raw
                }

                val h00 = sampleStyled(wx0, wz0)
                val h10 = sampleStyled(wx1, wz0)
                val h11 = sampleStyled(wx1, wz1)
                val h01 = sampleStyled(wx0, wz1)

                val p00 = project(Vec3(wx0, h00, wz0)) ?: continue
                val p10 = project(Vec3(wx1, h10, wz0)) ?: continue
                val p11 = project(Vec3(wx1, h11, wz1)) ?: continue
                val p01 = project(Vec3(wx0, h01, wz1)) ?: continue

                val avgDepth = (p00.depth + p10.depth + p11.depth + p01.depth) * 0.25f
                if (avgDepth > 76f) continue

                val v1 = Vec3(cellSize, h10 - h00, 0f)
                val v2 = Vec3(0f, h01 - h00, cellSize)
                val normal = Vec3(
                    v1.y * v2.z - v1.z * v2.y,
                    v1.z * v2.x - v1.x * v2.z,
                    v1.x * v2.y - v1.y * v2.x
                ).normalized()
                val shade = (abs(normal.dot(sunDir)) * 0.65f + 0.35f).coerceIn(0.25f, 1.0f)
                val avgH = (h00 + h10 + h11 + h01) * 0.25f
                val fog = (1f - (avgDepth / 76f)).coerceIn(0.15f, 1f)

                val cxMid = (wx0 + wx1) * 0.5f
                val czMid = (wz0 + wz1) * 0.5f
                val biome = WorldGenerator.biomeAt(worldSeed, cxMid, czMid)
                val inCityDistrict = abs(cxMid) <= 82f && abs(czMid) <= 82f
                val baseFill = when {
                    visualTheme == VisualThemeMode.SURREAL_EXPERIMENTAL -> Color(0xFF4C1D95)
                    visualTheme == VisualThemeMode.REALISTIC && inCityDistrict -> Color(0xFF2B5B3F) // City lawns & parks
                    visualTheme == VisualThemeMode.REALISTIC -> Color(0xFF243447)
                    else -> Color(biome.groundHex)
                }
                val litColor = Color(
                    red = (baseFill.red * shade + (if (avgH > 1.5f) 0.06f else 0f)).coerceIn(0f, 1f),
                    green = (baseFill.green * shade + (if (avgH > 1.5f) 0.08f else 0f)).coerceIn(0f, 1f),
                    blue = (baseFill.blue * shade + 0.05f).coerceIn(0f, 1f),
                    alpha = 0.96f * fog
                )
                val edgeColor = when (visualTheme) {
                    VisualThemeMode.VOXEL_INSPIRED -> Color(biome.accentHex).copy(alpha = 0.42f * fog)
                    VisualThemeMode.SURREAL_EXPERIMENTAL -> Color(0xFFE879F9).copy(alpha = 0.34f * fog)
                    VisualThemeMode.REALISTIC -> Color.White.copy(alpha = 0.04f * fog)
                    VisualThemeMode.STYLIZED_3D -> Color(biome.accentHex).copy(alpha = 0.18f * fog)
                }

                terrainQuads.add(
                    ShadedQuad(
                        Offset(p00.x, p00.y),
                        Offset(p10.x, p10.y),
                        Offset(p11.x, p11.y),
                        Offset(p01.x, p01.y),
                        avgDepth,
                        litColor,
                        edgeColor
                    )
                )
            }
        }
        terrainQuads.sortByDescending { it.depth }
        for (q in terrainQuads) {
            val path = Path().apply {
                moveTo(q.p0.x, q.p0.y)
                lineTo(q.p1.x, q.p1.y)
                lineTo(q.p2.x, q.p2.y)
                lineTo(q.p3.x, q.p3.y)
                close()
            }
            drawPath(path, q.fill)
            q.stroke?.let { drawPath(path, it, style = Stroke(width = 1.0f)) }
        }

        // 3B. Paved Asphalt Roads, Sidewalks, Centerlines & Zebra Crosswalks
        drawCityRoadsAndCrosswalks(player.position, ::project)

        // 4. Shimmering Water / Liquid Ground Plane (outer ocean or Liquid Ground card)
        val waterY = if (env.liquidGroundFactor > 0f) 0.32f + sin(animTime * 2.5f) * 0.08f else env.waterLevelY
        val waterSteps = 4
        val wTile = 11f
        for (wx in -waterSteps until waterSteps) {
            for (wz in -waterSteps until waterSteps) {
                val x0 = baseX + wx * wTile
                val z0 = baseZ + wz * wTile
                val p0 = project(Vec3(x0, waterY, z0)) ?: continue
                val p1 = project(Vec3(x0 + wTile, waterY, z0)) ?: continue
                val p2 = project(Vec3(x0 + wTile, waterY, z0 + wTile)) ?: continue
                val p3 = project(Vec3(x0, waterY, z0 + wTile)) ?: continue
                val shimmer = 0.16f + 0.08f * sin(animTime * 2f + wx + wz)
                val waterFill = if (env.liquidGroundFactor > 0f) Color(0xFF00F0FF).copy(alpha = shimmer + 0.12f) else Color(0xFF0284C7).copy(alpha = shimmer)
                val wp = Path().apply {
                    moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
                }
                drawPath(wp, waterFill)
            }
        }

        // 5. Constraints (Springs, Ropes, Hinges)
        val bodyById = bodies.associateBy { it.id }
        for (c in constraints) {
            val a = bodyById[c.bodyAId] ?: continue
            val b = bodyById[c.bodyBId] ?: continue
            val pa = project(a.position) ?: continue
            val pb = project(b.position) ?: continue
            drawLine(Color(0xFFFFB800).copy(alpha = 0.85f), Offset(pa.x, pa.y), Offset(pb.x, pb.y), strokeWidth = 3.5f)
            drawLine(Color.White.copy(alpha = 0.5f), Offset(pa.x, pa.y), Offset(pb.x, pb.y), strokeWidth = 1.2f)
        }

        // 6. Magnetic Field Arcs & Gravity Well Vortex
        if (abs(env.magneticFieldStrength) > 0.2f) {
            project(env.magneticCenter)?.let { mc ->
                for (b in bodies) {
                    if (b.magneticCharge != 0f) {
                        val bp = project(b.position) ?: continue
                        drawLine(Color(0xFFF472B6).copy(alpha = 0.65f), Offset(mc.x, mc.y), Offset(bp.x, bp.y), strokeWidth = 2.4f)
                    }
                }
                drawCircle(Color(0xFFF472B6).copy(alpha = 0.35f), radius = 26f + 6f * sin(animTime * 5f), center = Offset(mc.x, mc.y), style = Stroke(2.5f))
            }
        }
        env.gravityWellCenter?.let { wc ->
            project(wc)?.let { wp ->
                for (r in 1..3) {
                    val rad = ((r * 18f) + (animTime * 22f)) % 56f
                    drawCircle(Color(0xFFA855F7).copy(alpha = 0.55f), radius = rad, center = Offset(wp.x, wp.y), style = Stroke(2.2f))
                }
            }
        }

        // 7. True 8-Vertex 3D Projected Bodies & City Buildings + Shadows + Hitboxes
        hitboxes.clear()
        val sortedBodies = bodies
            .take(quality.maxVisibleBodies)
            .mapNotNull { body -> project(body.position)?.let { body to it } }
            .sortedByDescending { it.second.depth }

        for ((body, centerProj) in sortedBodies) {
            if (centerProj.depth > 95f) continue
            val scale = body.scaleMultiplier * env.objectScaleMultiplier
            val hx = body.size.x * scale * 0.5f
            val hy = body.size.y * scale * 0.5f
            val hz = body.size.z * scale * 0.5f

            val groundY = WorldGenerator.sampleTerrainHeight(worldSeed, body.position.x, body.position.z, terrainDeltas)
            project(Vec3(body.position.x, groundY + 0.08f, body.position.z))?.let { sp ->
                val heightAbove = max(0f, body.position.y - groundY)
                val shadowR = ((hx / sp.depth) * fovScale * (1f / (1f + heightAbove * 0.12f))).coerceIn(4f, 64f)
                drawOval(
                    color = Color.Black.copy(alpha = 0.36f),
                    topLeft = Offset(sp.x - shadowR, sp.y - shadowR * 0.45f),
                    size = Size(shadowR * 2f, shadowR * 0.9f)
                )
            }

            val alpha = if (body.isPhasePermeable && env.phaseShiftEnabled) 0.42f else 0.96f
            val baseCol = Color(body.glowColorHex).copy(alpha = alpha)
            val isSelected = body.id == selectedBodyId
            val isBuilding = body.id.startsWith("bldg_")

            val approxRadius = (((max(hx, hy) * 1.4f) / centerProj.depth) * fovScale).coerceIn(14f, 110f)
            hitboxes.add(BodyHitbox(body.id, centerProj.x, centerProj.y, approxRadius, centerProj.depth))

            when (body.shape) {
                BodyShape.SPHERE -> {
                    val r = ((hx / centerProj.depth) * fovScale * 1.15f).coerceIn(5f, 90f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f * alpha), baseCol, Color(0xFF060913)),
                            center = Offset(centerProj.x - r * 0.3f, centerProj.y - r * 0.3f),
                            radius = r * 1.45f
                        ),
                        radius = r,
                        center = Offset(centerProj.x, centerProj.y)
                    )
                    drawCircle(Color.White.copy(alpha = 0.35f), radius = r, center = Offset(centerProj.x, centerProj.y), style = Stroke(1.5f))
                }
                BodyShape.PORTAL -> {
                    val rx = ((hx / centerProj.depth) * fovScale).coerceIn(10f, 95f)
                    val ry = ((hy / centerProj.depth) * fovScale).coerceIn(16f, 130f)
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFFFFFF), Color(0xFF00F0FF), Color(0xFFA855F7).copy(alpha = 0.6f), Color.Transparent)
                        ),
                        topLeft = Offset(centerProj.x - rx, centerProj.y - ry),
                        size = Size(rx * 2f, ry * 2f)
                    )
                    drawOval(
                        color = Color(0xFF00F0FF),
                        topLeft = Offset(centerProj.x - rx, centerProj.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 4f)
                    )
                    val angleOff = animTime * 90f
                    drawArc(
                        color = Color.White,
                        startAngle = angleOff,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(centerProj.x - rx * 1.12f, centerProj.y - ry * 1.12f),
                        size = Size(rx * 2.24f, ry * 2.24f),
                        style = Stroke(width = 2.5f)
                    )
                }
                BodyShape.CRYSTAL, BodyShape.PRISM -> {
                    val top = project(body.position + Vec3(0f, hy * 1.25f, 0f))
                    val bot = project(body.position - Vec3(0f, hy * 1.25f, 0f))
                    val l = project(body.position + Vec3(-hx, 0f, 0f))
                    val r = project(body.position + Vec3(hx, 0f, 0f))
                    val f = project(body.position + Vec3(0f, 0f, hz))
                    if (top != null && bot != null && l != null && r != null && f != null) {
                        val leftFacet = Path().apply { moveTo(top.x, top.y); lineTo(l.x, l.y); lineTo(f.x, f.y); close() }
                        val rightFacet = Path().apply { moveTo(top.x, top.y); lineTo(f.x, f.y); lineTo(r.x, r.y); close() }
                        val botLeft = Path().apply { moveTo(bot.x, bot.y); lineTo(f.x, f.y); lineTo(l.x, l.y); close() }
                        val botRight = Path().apply { moveTo(bot.x, bot.y); lineTo(r.x, r.y); lineTo(f.x, f.y); close() }
                        drawPath(leftFacet, baseCol.copy(alpha = alpha * 0.95f))
                        drawPath(rightFacet, baseCol.copy(alpha = alpha * 0.72f))
                        drawPath(botLeft, baseCol.copy(alpha = alpha * 0.52f))
                        drawPath(botRight, baseCol.copy(alpha = alpha * 0.40f))
                        drawPath(leftFacet, Color.White.copy(alpha = 0.6f), style = Stroke(1.4f))
                        drawPath(rightFacet, Color.White.copy(alpha = 0.6f), style = Stroke(1.4f))
                    }
                }
                else -> {
                    val p = body.position
                    val v = arrayOf(
                        project(p + Vec3(-hx, -hy, -hz)),
                        project(p + Vec3(hx, -hy, -hz)),
                        project(p + Vec3(hx, hy, -hz)),
                        project(p + Vec3(-hx, hy, -hz)),
                        project(p + Vec3(-hx, -hy, hz)),
                        project(p + Vec3(hx, -hy, hz)),
                        project(p + Vec3(hx, hy, hz)),
                        project(p + Vec3(-hx, hy, hz))
                    )
                    if (v.all { it != null }) {
                        val pts = v.map { it!! }
                        val faces = listOf(
                            intArrayOf(0, 1, 2, 3) to 0.55f,
                            intArrayOf(4, 5, 6, 7) to 0.85f,
                            intArrayOf(0, 3, 7, 4) to 0.65f,
                            intArrayOf(1, 5, 6, 2) to 0.72f,
                            intArrayOf(3, 2, 6, 7) to 1.00f
                        ).map { (idx, light) ->
                            val avgD = idx.map { pts[it].depth }.average().toFloat()
                            Triple(idx, light, avgD)
                        }.sortedByDescending { it.third }

                        for ((idx, light, _) in faces) {
                            val facePath = Path().apply {
                                moveTo(pts[idx[0]].x, pts[idx[0]].y)
                                lineTo(pts[idx[1]].x, pts[idx[1]].y)
                                lineTo(pts[idx[2]].x, pts[idx[2]].y)
                                lineTo(pts[idx[3]].x, pts[idx[3]].y)
                                close()
                            }
                            val shaded = Color(
                                red = (baseCol.red * light).coerceIn(0f, 1f),
                                green = (baseCol.green * light).coerceIn(0f, 1f),
                                blue = (baseCol.blue * light).coerceIn(0f, 1f),
                                alpha = alpha
                            )
                            drawPath(facePath, shaded)
                            // Architectural window bands for city buildings
                            if (isBuilding && idx[0] != 3) {
                                for (row in 1..4) {
                                    val t = row / 5f
                                    val lx = pts[idx[3]].x + (pts[idx[0]].x - pts[idx[3]].x) * t
                                    val ly = pts[idx[3]].y + (pts[idx[0]].y - pts[idx[3]].y) * t
                                    val rx = pts[idx[2]].x + (pts[idx[1]].x - pts[idx[2]].x) * t
                                    val ry = pts[idx[2]].y + (pts[idx[1]].y - pts[idx[2]].y) * t
                                    drawLine(
                                        color = Color(0xFFBAE6FD).copy(alpha = 0.42f),
                                        start = Offset(lx + (rx - lx) * 0.14f, ly + (ry - ly) * 0.14f),
                                        end = Offset(rx - (rx - lx) * 0.14f, ry - (ry - ly) * 0.14f),
                                        strokeWidth = 2.6f
                                    )
                                }
                            }
                            drawPath(
                                facePath,
                                if (isSelected) Color(0xFF00F0FF) else Color.White.copy(alpha = if (isBuilding) 0.18f else 0.28f),
                                style = Stroke(if (isSelected) 2.8f else 1.1f)
                            )
                        }
                    }
                }
            }

            if (isSelected) {
                drawCircle(
                    color = Color(0xFF00F0FF),
                    radius = approxRadius * 1.15f,
                    center = Offset(centerProj.x, centerProj.y),
                    style = Stroke(width = 2.6f)
                )
            }
        }

        // 8. 3D Traffic Lights with Live Red / Amber / Green Signals
        for (tl in trafficLights) {
            val basePt = project(Vec3(tl.x + 4.8f, 0f, tl.z + 4.8f)) ?: continue
            if (basePt.depth > 85f) continue
            val topPt = project(Vec3(tl.x + 4.8f, 5.2f, tl.z + 4.8f)) ?: continue
            val armPt = project(Vec3(tl.x + 1.2f, 5.0f, tl.z + 4.8f)) ?: continue

            // Pole and mast arm
            drawLine(Color(0xFF334155), Offset(basePt.x, basePt.y), Offset(topPt.x, topPt.y), strokeWidth = 5f)
            drawLine(Color(0xFF475569), Offset(topPt.x, topPt.y), Offset(armPt.x, armPt.y), strokeWidth = 4f)

            // Signal light bulbs (showing NS phase and EW phase indicator)
            val nsColor = when (tl.phase) {
                SignalPhase.NS_GREEN -> Color(0xFF22C55E)
                SignalPhase.NS_YELLOW -> Color(0xFFFACC15)
                else -> Color(0xFFEF4444)
            }
            val ewColor = when (tl.phase) {
                SignalPhase.EW_GREEN -> Color(0xFF22C55E)
                SignalPhase.EW_YELLOW -> Color(0xFFFACC15)
                else -> Color(0xFFEF4444)
            }
            val bulbRadius = (165f / armPt.depth).coerceIn(3.5f, 11f)
            // Housing plate
            drawRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(armPt.x - bulbRadius * 2.2f, armPt.y - bulbRadius * 1.6f),
                size = Size(bulbRadius * 4.4f, bulbRadius * 3.2f)
            )
            // Glow halo + solid LEDs
            drawCircle(nsColor.copy(alpha = 0.35f), radius = bulbRadius * 1.9f, center = Offset(armPt.x - bulbRadius * 0.9f, armPt.y))
            drawCircle(nsColor, radius = bulbRadius, center = Offset(armPt.x - bulbRadius * 0.9f, armPt.y))
            drawCircle(ewColor.copy(alpha = 0.35f), radius = bulbRadius * 1.9f, center = Offset(armPt.x + bulbRadius * 0.9f, armPt.y))
            drawCircle(ewColor, radius = bulbRadius, center = Offset(armPt.x + bulbRadius * 0.9f, armPt.y))
        }

        // 9. Moving & Drivable 3D Vehicles
        val sortedVehicles = vehicles
            .mapNotNull { car -> project(car.position)?.let { car to it } }
            .sortedByDescending { it.second.depth }

        for ((car, cp) in sortedVehicles) {
            if (cp.depth > 90f) continue
            val isNs = car.axis == RoadAxis.NORTH_SOUTH && !car.isDrivenByPlayer
            val halfW = (if (isNs) car.kind.width else car.kind.length) * 0.5f
            val halfL = (if (isNs) car.kind.length else car.kind.width) * 0.5f
            val halfH = car.kind.height * 0.5f

            val yaw = Math.toRadians(car.yawDegrees.toDouble())
            val fwd = Vec3(sin(yaw).toFloat(), 0f, cos(yaw).toFloat())
            val right = Vec3(cos(yaw).toFloat(), 0f, -sin(yaw).toFloat())
            val hw = car.kind.width * 0.5f
            val hl = car.kind.length * 0.5f

            fun carCorner(rx: Float, ry: Float, fz: Float): ProjectedPt? =
                project(car.position + right * rx + Vec3(0f, ry, 0f) + fwd * fz)

            // Ground shadow
            project(Vec3(car.position.x, 0.08f, car.position.z))?.let { sp ->
                val sr = ((max(halfW, halfL) / sp.depth) * fovScale).coerceIn(6f, 60f)
                drawOval(Color.Black.copy(alpha = 0.45f), Offset(sp.x - sr, sp.y - sr * 0.5f), Size(sr * 2f, sr))
            }

            // Oriented 3D Car Body
            val cPts = arrayOf(
                carCorner(-hw, -halfH, -hl),
                carCorner(hw, -halfH, -hl),
                carCorner(hw, halfH * 0.45f, -hl),
                carCorner(-hw, halfH * 0.45f, -hl),
                carCorner(-hw, -halfH, hl),
                carCorner(hw, -halfH, hl),
                carCorner(hw, halfH * 0.45f, hl),
                carCorner(-hw, halfH * 0.45f, hl)
            )
            val carColor = Color(car.kind.colorHex)
            if (cPts.all { it != null }) {
                val pts = cPts.map { it!! }
                val faces = listOf(
                    intArrayOf(0, 1, 2, 3) to 0.58f,
                    intArrayOf(4, 5, 6, 7) to 0.82f,
                    intArrayOf(0, 3, 7, 4) to 0.68f,
                    intArrayOf(1, 5, 6, 2) to 0.74f,
                    intArrayOf(3, 2, 6, 7) to 0.96f
                )
                for ((idx, light) in faces) {
                    val fp = Path().apply {
                        moveTo(pts[idx[0]].x, pts[idx[0]].y)
                        lineTo(pts[idx[1]].x, pts[idx[1]].y)
                        lineTo(pts[idx[2]].x, pts[idx[2]].y)
                        lineTo(pts[idx[3]].x, pts[idx[3]].y)
                        close()
                    }
                    drawPath(fp, Color(carColor.red * light, carColor.green * light, carColor.blue * light, 0.98f))
                    drawPath(fp, Color.White.copy(alpha = 0.22f), style = Stroke(1f))
                }
            }

            // Upper glass cabin roof
            val cabPts = arrayOf(
                carCorner(-hw * 0.82f, halfH * 0.4f, -hl * 0.45f),
                carCorner(hw * 0.82f, halfH * 0.4f, -hl * 0.45f),
                carCorner(hw * 0.78f, halfH * 1.1f, -hl * 0.3f),
                carCorner(-hw * 0.78f, halfH * 1.1f, -hl * 0.3f),
                carCorner(-hw * 0.82f, halfH * 0.4f, hl * 0.35f),
                carCorner(hw * 0.82f, halfH * 0.4f, hl * 0.35f),
                carCorner(hw * 0.78f, halfH * 1.1f, hl * 0.25f),
                carCorner(-hw * 0.78f, halfH * 1.1f, hl * 0.25f)
            )
            if (cabPts.all { it != null }) {
                val pts = cabPts.map { it!! }
                val roof = Path().apply {
                    moveTo(pts[3].x, pts[3].y); lineTo(pts[2].x, pts[2].y); lineTo(pts[6].x, pts[6].y); lineTo(pts[7].x, pts[7].y); close()
                }
                val windshield = Path().apply {
                    moveTo(pts[4].x, pts[4].y); lineTo(pts[5].x, pts[5].y); lineTo(pts[6].x, pts[6].y); lineTo(pts[7].x, pts[7].y); close()
                }
                drawPath(windshield, Color(0xFF0F172A).copy(alpha = 0.92f))
                drawPath(roof, carColor.copy(alpha = 0.95f))
            }

            // Front headlights & Rear brake/tail lights
            val lightR = (95f / cp.depth).coerceIn(2f, 6.5f)
            carCorner(-hw * 0.65f, 0f, hl)?.let { hlL -> drawCircle(Color(0xFFFEF08A), radius = lightR, center = Offset(hlL.x, hlL.y)) }
            carCorner(hw * 0.65f, 0f, hl)?.let { hlR -> drawCircle(Color(0xFFFEF08A), radius = lightR, center = Offset(hlR.x, hlR.y)) }
            val brakeAlpha = if (car.speed < 0.6f) 0.98f else 0.55f
            carCorner(-hw * 0.65f, 0.05f, -hl)?.let { tlL -> drawCircle(Color(0xFFEF4444).copy(alpha = brakeAlpha), radius = lightR, center = Offset(tlL.x, tlL.y)) }
            carCorner(hw * 0.65f, 0.05f, -hl)?.let { tlR -> drawCircle(Color(0xFFEF4444).copy(alpha = brakeAlpha), radius = lightR, center = Offset(tlR.x, tlR.y)) }

            val hitR = ((max(hw, hl) / cp.depth) * fovScale * 1.15f).coerceIn(16f, 95f)
            hitboxes.add(BodyHitbox("vehicle:${car.id}", cp.x, cp.y, hitR, cp.depth))

            if (car.isDrivenByPlayer) {
                drawCircle(Color(0xFF00F0FF), radius = hitR * 1.1f, center = Offset(cp.x, cp.y), style = Stroke(3f))
            }
        }

        // 10. Tractor Beam from Player to Selected Grabbed Object
        if (isGrabToolActive && selectedBodyId != null) {
            val target = bodies.firstOrNull { it.id == selectedBodyId }
            val tp = target?.let { project(it.position) }
            val pp = project(player.position + Vec3(0f, 0.8f, 0f))
            if (tp != null && pp != null) {
                drawLine(Color(0xFF00F0FF), Offset(pp.x, pp.y), Offset(tp.x, tp.y), strokeWidth = 4.5f)
                drawLine(Color.White, Offset(pp.x, pp.y), Offset(tp.x, tp.y), strokeWidth = 1.6f)
            }
        }

        // 11. Discovery Beacons & Note Markers
        for (d in discoveries) {
            val pd = project(d.position + Vec3(0f, 2.5f + sin(animTime * 2f) * 0.3f, 0f)) ?: continue
            val col = if (d.discovered) Color(0xFF10B981) else Color(0xFFFFB800)
            drawCircle(col.copy(alpha = 0.25f), radius = 16f, center = Offset(pd.x, pd.y))
            drawCircle(col, radius = 6f, center = Offset(pd.x, pd.y))
        }
        for (n in notes) {
            val pn = project(n.position + Vec3(0f, 2.1f, 0f)) ?: continue
            val col = if (n.isChallenge) Color(0xFFF43F5E) else Color(0xFF00F0FF)
            drawCircle(col.copy(alpha = 0.2f), radius = 14f, center = Offset(pn.x, pn.y))
            drawCircle(col, radius = 6f, center = Offset(pn.x, pn.y), style = Stroke(width = 2.4f))
        }

        // 12. Articulated People / Citizens & NPCs with Nameplates
        val sortedCitizens = citizens
            .mapNotNull { c -> project(c.position)?.let { c to it } }
            .sortedByDescending { it.second.depth }

        for ((c, cp) in sortedCitizens) {
            if (cp.depth > 65f) continue
            val isWalking = c.velocity.lengthSq() > 0.2f
            val stride = if (isWalking) sin(animTime * 8f + cp.x) * 0.22f else 0f
            drawPersonFigure(
                worldPos = c.position,
                shirtColor = Color(c.role.shirtColorHex),
                stride = stride,
                isStaticNpc = c.isStaticNpc,
                ringColor = if (c.isStaticNpc) Color(0xFFFFB800) else null,
                fovScale = fovScale,
                project = ::project
            )
            hitboxes.add(BodyHitbox("citizen:${c.id}", cp.x, cp.y, (380f / cp.depth).coerceIn(18f, 64f), cp.depth))

            if (cp.depth < 30f && (c.isStaticNpc || cp.depth < 18f)) {
                val headTop = project(c.position + Vec3(0f, 1.35f, 0f)) ?: cp
                val tagText = if (c.isStaticNpc) "NPC • ${c.name}" else c.name
                drawFloatingNameplate(tagText, headTop.x, headTop.y - 16f, if (c.isStaticNpc) Color(0xFFFFB800) else Color(0xFFE2E8F0), labelPaint, pillPaint)
            }
        }

        // 13. Real Connected Multiplayer Players (WebSocket PeerPlayers)
        for (peer in peers) {
            val pp = project(peer.position + Vec3(0f, 1.0f, 0f)) ?: continue
            drawPersonFigure(
                worldPos = peer.position + Vec3(0f, 0.9f, 0f),
                shirtColor = Color(0xFF10B981),
                stride = 0f,
                isStaticNpc = false,
                ringColor = Color(0xFF10B981),
                fovScale = fovScale,
                project = ::project
            )
            val headTop = project(peer.position + Vec3(0f, 2.3f, 0f)) ?: pp
            drawFloatingNameplate("PLAYER • ${peer.username}", headTop.x, headTop.y - 18f, Color(0xFF10B981), labelPaint, pillPaint)
        }

        // 14. Player Explorer Avatar
        if (cameraMode != CameraMode.FIRST_PERSON) {
            project(player.position)?.let { pp ->
                val isMoving = player.velocity.x * player.velocity.x + player.velocity.z * player.velocity.z > 0.4f
                val stride = if (isMoving) sin(animTime * 9f) * 0.24f else 0f
                drawPersonFigure(
                    worldPos = player.position,
                    shirtColor = Color(0xFF00F0FF),
                    stride = stride,
                    isStaticNpc = false,
                    ringColor = Color(0xFF00F0FF),
                    fovScale = fovScale,
                    project = ::project
                )
            }
        }

        // 15. Shockwave Pulse Ring Animation
        val pulseAge = (System.currentTimeMillis() - lastShockwaveTimeMs) / 1000f
        if (pulseAge in 0f..0.75f) {
            project(player.position)?.let { pp ->
                val ringR = pulseAge * 420f
                drawCircle(
                    color = Color(0xFF00F0FF).copy(alpha = (1f - pulseAge / 0.75f).coerceIn(0f, 1f)),
                    radius = ringR,
                    center = Offset(pp.x, pp.y),
                    style = Stroke(width = 5f)
                )
            }
        }

        // 16. Weather & Particle Overlay
        drawWeatherParticles(env, animTime, w, h)
    }
}

private fun DrawScope.drawCityRoadsAndCrosswalks(
    playerPos: Vec3,
    project: (Vec3) -> ProjectedPt?
) {
    val roadHalf = CityTrafficSystem.ROAD_HALF_WIDTH
    val sidewalkWidth = 2.4f
    val asphalt = Color(0xFF1E222A)
    val sidewalkCol = Color(0xFF64748B).copy(alpha = 0.85f)
    val yellowLine = Color(0xFFFACC15).copy(alpha = 0.88f)
    val whiteStripe = Color(0xFFF8FAFC).copy(alpha = 0.85f)

    // Render segmented road strips near player so perspective quads never clip awkwardly
    val segStep = 7.5f
    val minX = ((playerPos.x - 58f) / segStep).toInt() * segStep
    val maxX = playerPos.x + 58f
    val minZ = ((playerPos.z - 58f) / segStep).toInt() * segStep
    val maxZ = playerPos.z + 58f

    // Sidewalks + Asphalt along N-S Avenues
    for (ax in CityTrafficSystem.avenueCoords) {
        if (abs(ax - playerPos.x) > 65f) continue
        var z = max(-CityTrafficSystem.ROAD_LIMIT, minZ)
        while (z < min(CityTrafficSystem.ROAD_LIMIT, maxZ)) {
            val z2 = min(CityTrafficSystem.ROAD_LIMIT, z + segStep)
            // Sidewalk Left & Right
            drawGroundQuad(ax - roadHalf - sidewalkWidth, ax - roadHalf, z, z2, 0.05f, sidewalkCol, project)
            drawGroundQuad(ax + roadHalf, ax + roadHalf + sidewalkWidth, z, z2, 0.05f, sidewalkCol, project)
            // Asphalt
            drawGroundQuad(ax - roadHalf, ax + roadHalf, z, z2, 0.03f, asphalt, project)
            // Yellow Centerline
            val c0 = project(Vec3(ax, 0.045f, z + 0.6f))
            val c1 = project(Vec3(ax, 0.045f, z2 - 0.6f))
            if (c0 != null && c1 != null) {
                drawLine(yellowLine, Offset(c0.x, c0.y), Offset(c1.x, c1.y), strokeWidth = 2.4f)
            }
            z = z2
        }
    }

    // Sidewalks + Asphalt along E-W Avenues
    for (az in CityTrafficSystem.avenueCoords) {
        if (abs(az - playerPos.z) > 65f) continue
        var x = max(-CityTrafficSystem.ROAD_LIMIT, minX)
        while (x < min(CityTrafficSystem.ROAD_LIMIT, maxX)) {
            val x2 = min(CityTrafficSystem.ROAD_LIMIT, x + segStep)
            drawGroundQuad(x, x2, az - roadHalf - sidewalkWidth, az - roadHalf, 0.05f, sidewalkCol, project)
            drawGroundQuad(x, x2, az + roadHalf, az + roadHalf + sidewalkWidth, 0.05f, sidewalkCol, project)
            drawGroundQuad(x, x2, az - roadHalf, az + roadHalf, 0.035f, asphalt, project)
            val c0 = project(Vec3(x + 0.6f, 0.045f, az))
            val c1 = project(Vec3(x2 - 0.6f, 0.045f, az))
            if (c0 != null && c1 != null) {
                drawLine(yellowLine, Offset(c0.x, c0.y), Offset(c1.x, c1.y), strokeWidth = 2.4f)
            }
            x = x2
        }
    }

    // Crisp White Zebra Crosswalks at visible intersections
    for (ax in CityTrafficSystem.avenueCoords) {
        for (az in CityTrafficSystem.avenueCoords) {
            if (abs(ax - playerPos.x) > 55f || abs(az - playerPos.z) > 55f) continue
            for (stripe in -2..2) {
                val offset = stripe * 1.4f
                val s1a = project(Vec3(ax + offset, 0.055f, az - roadHalf - 0.3f))
                val s1b = project(Vec3(ax + offset, 0.055f, az - roadHalf - 1.9f))
                if (s1a != null && s1b != null) drawLine(whiteStripe, Offset(s1a.x, s1a.y), Offset(s1b.x, s1b.y), strokeWidth = 4f)

                val s2a = project(Vec3(ax + offset, 0.055f, az + roadHalf + 0.3f))
                val s2b = project(Vec3(ax + offset, 0.055f, az + roadHalf + 1.9f))
                if (s2a != null && s2b != null) drawLine(whiteStripe, Offset(s2a.x, s2a.y), Offset(s2b.x, s2b.y), strokeWidth = 4f)

                val s3a = project(Vec3(ax - roadHalf - 0.3f, 0.055f, az + offset))
                val s3b = project(Vec3(ax - roadHalf - 1.9f, 0.055f, az + offset))
                if (s3a != null && s3b != null) drawLine(whiteStripe, Offset(s3a.x, s3a.y), Offset(s3b.x, s3b.y), strokeWidth = 4f)

                val s4a = project(Vec3(ax + roadHalf + 0.3f, 0.055f, az + offset))
                val s4b = project(Vec3(ax + roadHalf + 1.9f, 0.055f, az + offset))
                if (s4a != null && s4b != null) drawLine(whiteStripe, Offset(s4a.x, s4a.y), Offset(s4b.x, s4b.y), strokeWidth = 4f)
            }
        }
    }
}

private fun DrawScope.drawGroundQuad(
    x0: Float,
    x1: Float,
    z0: Float,
    z1: Float,
    y: Float,
    color: Color,
    project: (Vec3) -> ProjectedPt?
) {
    val p0 = project(Vec3(x0, y, z0)) ?: return
    val p1 = project(Vec3(x1, y, z0)) ?: return
    val p2 = project(Vec3(x1, y, z1)) ?: return
    val p3 = project(Vec3(x0, y, z1)) ?: return
    val path = Path().apply {
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawPersonFigure(
    worldPos: Vec3,
    shirtColor: Color,
    stride: Float,
    isStaticNpc: Boolean,
    ringColor: Color?,
    fovScale: Float,
    project: (Vec3) -> ProjectedPt?
) {
    val feetBase = project(Vec3(worldPos.x, worldPos.y - 0.9f, worldPos.z)) ?: return
    val hip = project(Vec3(worldPos.x, worldPos.y - 0.15f, worldPos.z)) ?: return
    val chest = project(Vec3(worldPos.x, worldPos.y + 0.45f, worldPos.z)) ?: return
    val head = project(Vec3(worldPos.x, worldPos.y + 0.85f, worldPos.z)) ?: return

    // Shadow / Player Ring
    drawOval(Color.Black.copy(alpha = 0.42f), Offset(feetBase.x - 12f, feetBase.y - 5f), Size(24f, 10f))
    if (ringColor != null) {
        drawOval(ringColor.copy(alpha = 0.72f), Offset(feetBase.x - 16f, feetBase.y - 7f), Size(32f, 14f), style = Stroke(2.2f))
    }

    val bodyStroke = ((0.38f / chest.depth) * fovScale).coerceIn(4f, 18f)
    val headR = ((0.22f / head.depth) * fovScale).coerceIn(3.5f, 15f)
    val legSwingPx = stride * (260f / feetBase.depth).coerceIn(2f, 18f)

    // Legs
    drawLine(Color(0xFF1E293B), Offset(hip.x - bodyStroke * 0.28f, hip.y), Offset(feetBase.x - bodyStroke * 0.35f + legSwingPx, feetBase.y), strokeWidth = bodyStroke * 0.42f)
    drawLine(Color(0xFF1E293B), Offset(hip.x + bodyStroke * 0.28f, hip.y), Offset(feetBase.x + bodyStroke * 0.35f - legSwingPx, feetBase.y), strokeWidth = bodyStroke * 0.42f)

    // Torso
    drawLine(shirtColor, Offset(hip.x, hip.y), Offset(chest.x, chest.y), strokeWidth = bodyStroke * 1.1f)
    // Head
    drawCircle(Color(0xFFFDE68A), radius = headR, center = Offset(head.x, head.y))
    drawCircle(Color(0xFF0F172A), radius = headR, center = Offset(head.x, head.y), style = Stroke(1.3f))

    if (isStaticNpc) {
        drawCircle(Color(0xFFFFB800), radius = max(3f, headR * 0.45f), center = Offset(head.x, head.y - headR * 1.9f))
    }
}

private fun DrawScope.drawFloatingNameplate(
    text: String,
    cx: Float,
    cy: Float,
    accent: Color,
    textPaint: Paint,
    bgPaint: Paint
) {
    val width = textPaint.measureText(text) + 22f
    bgPaint.color = Color(0xCC070B14).toArgb()
    drawContext.canvas.nativeCanvas.drawRoundRect(
        cx - width * 0.5f,
        cy - 26f,
        cx + width * 0.5f,
        cy + 8f,
        12f,
        12f,
        bgPaint
    )
    textPaint.color = accent.toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, cx, cy - 1f, textPaint)
}

private fun DrawScope.drawRichSkybox(
    theme: VisualThemeMode,
    env: PhysicsEnvironment,
    timeOfDayHours: Float,
    yawDeg: Float,
    animTime: Float,
    w: Float,
    h: Float
) {
    val atmo = com.example.alter.engine.render.AtmosphereLightingCalculator.compute(
        timeOfDayHours = timeOfDayHours,
        env = env,
        visualTheme = theme,
        quality = GraphicsQuality.LOW
    )
    val isNightSky = atmo.nightFactor > 0.45f
    val topColor = Color(
        red = kotlin.math.sqrt(atmo.skyZenithRgb.first).coerceIn(0f, 1f),
        green = kotlin.math.sqrt(atmo.skyZenithRgb.second).coerceIn(0f, 1f),
        blue = kotlin.math.sqrt(atmo.skyZenithRgb.third).coerceIn(0f, 1f)
    )
    val horizonColor = Color(
        red = kotlin.math.sqrt(atmo.skyHorizonRgb.first).coerceIn(0f, 1f),
        green = kotlin.math.sqrt(atmo.skyHorizonRgb.second).coerceIn(0f, 1f),
        blue = kotlin.math.sqrt(atmo.skyHorizonRgb.third).coerceIn(0f, 1f)
    )
    drawRect(Brush.verticalGradient(listOf(topColor, horizonColor, Color(0xFF0D1726))), size = size)

    val yawShift = (yawDeg / 360f) * w
    if (!isNightSky) {
        val sunX = ((w * 0.72f - yawShift * 0.4f).mod(w) + w) % w
        val sunY = h * (0.28f - (atmo.sunElevationDeg / 90f) * 0.16f).coerceIn(0.08f, 0.38f)
        val sunOuter = if (atmo.goldenHourFactor > 0.3f) Color(0xFFFF8A3D) else Color(0xFFFDE047)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFFFBEB), sunOuter.copy(alpha = 0.55f), Color.Transparent)),
            radius = min(w, h) * 0.16f,
            center = Offset(sunX, sunY)
        )
    } else {
        for (i in 0..42) {
            val sx = (((i * 193) - yawShift).mod(w) + w) % w
            val sy = ((i * 73) % (h * 0.45f).toInt()).toFloat()
            val twinkle = (0.35f + 0.55f * abs(sin(animTime * 1.8f + i))) * atmo.starVisibility.coerceIn(0.2f, 1f)
            drawCircle(Color.White.copy(alpha = twinkle), radius = if (i % 5 == 0) 2.2f else 1.2f, center = Offset(sx, sy))
        }
        val moonX = ((w * 0.75f - yawShift * 0.4f).mod(w) + w) % w
        val moonY = h * 0.16f
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFF00F0FF).copy(alpha = 0.32f), Color(0xFFA855F7).copy(alpha = 0.12f), Color.Transparent)),
            radius = min(w, h) * 0.19f,
            center = Offset(moonX, moonY)
        )
    }

    // Distant City Skyline + Mountain Silhouette along Horizon
    val horizonY = h * 0.45f
    val skylinePath = Path().apply {
        moveTo(0f, horizonY + 80f)
        val segs = 18
        for (i in 0 until segs) {
            val x0 = (i.toFloat() / segs) * w
            val x1 = ((i + 1).toFloat() / segs) * w
            val buildingH = 18f + ((i * 37 + 13) % 46).toFloat()
            lineTo(x0, horizonY - buildingH)
            lineTo(x1, horizonY - buildingH)
        }
        lineTo(w, horizonY + 80f)
        close()
    }
    drawPath(skylinePath, if (!isNightSky) Color(0xFF283C5A).copy(alpha = 0.65f) else Color(0xFF0B1224).copy(alpha = 0.85f))

    if (env.lightAbsorption > 0.05f) {
        drawRect(Color.Black.copy(alpha = env.lightAbsorption.coerceIn(0f, 0.78f)), size = size)
    }
}

private fun DrawScope.drawWeatherParticles(env: PhysicsEnvironment, animTime: Float, w: Float, h: Float) {
    val safeW = w.coerceAtLeast(1f)
    val safeH = h.coerceAtLeast(1f)
    when (env.weatherMode) {
        WeatherMode.ENDLESS_RAIN -> {
            val fall = animTime * 480f
            val intW = safeW.toInt().coerceAtLeast(1)
            for (i in 0..32) {
                val x = ((i * 97) % intW).toFloat()
                val y = (i * 131f + fall) % safeH
                drawLine(Color(0xFF38BDF8).copy(alpha = 0.45f), Offset(x, y), Offset(x - 10f, y + 28f), 1.6f)
            }
        }
        WeatherMode.MAGNETIC_STORM, WeatherMode.CORRUPTION_SPORE -> {
            val col = if (env.weatherMode == WeatherMode.MAGNETIC_STORM) Color(0xFFF472B6) else Color(0xFFF43F5E)
            for (i in 0..22) {
                val x = (i * 149f + animTime * 40f) % safeW
                val y = (i * 89f + sin(animTime + i) * 30f + safeH) % safeH
                drawCircle(col.copy(alpha = 0.45f), radius = 3.5f, center = Offset(x, y))
            }
        }
        else -> Unit
    }
}
