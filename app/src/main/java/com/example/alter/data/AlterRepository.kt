package com.example.alter.data

import android.content.Context
import com.example.alter.data.local.AlterDatabase
import com.example.alter.data.local.ModerationReportEntity
import com.example.alter.data.local.SavedCombinationEntity
import com.example.alter.data.local.UserPrefsEntity
import com.example.alter.data.local.WhatIfExperimentEntity
import com.example.alter.data.local.WorldEventEntity
import com.example.alter.data.local.WorldNoteEntity
import com.example.alter.data.local.WorldSnapshotEntity
import com.example.alter.data.local.WorldStateEntity
import com.example.alter.engine.cards.CardCombination
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.DiscoveryRecord
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.PersistedUserPrefs
import com.example.alter.engine.world.SavedWorldState
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WhatIfExperiment
import com.example.alter.engine.world.WorldEventRecord
import com.example.alter.engine.world.WorldMeta
import com.example.alter.engine.world.WorldNote
import com.example.alter.engine.world.WorldSnapshotRecord
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SnapshotPayloadDto(
    val bodies: List<PhysicsBody>,
    val activeCardIds: List<String>,
    val terrainDeltas: List<TerrainDelta>
)

data class ExperimentPayloadDto(
    val bodies: List<PhysicsBody>,
    val activeCardIds: List<String>,
    val baselineBodyCount: Int,
    val baselineGravityY: Float
)

class AlterRepository(context: Context) {

    private val dao = AlterDatabase.getInstance(context).alterDao()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val snapshotAdapter = moshi.adapter(SnapshotPayloadDto::class.java)
    private val experimentAdapter = moshi.adapter(ExperimentPayloadDto::class.java)
    private val worldMetaAdapter = moshi.adapter(WorldMeta::class.java)
    private val bodyListAdapter = moshi.adapter<List<PhysicsBody>>(
        Types.newParameterizedType(List::class.java, PhysicsBody::class.java)
    )
    private val deltaListAdapter = moshi.adapter<List<TerrainDelta>>(
        Types.newParameterizedType(List::class.java, TerrainDelta::class.java)
    )
    private val discoveryListAdapter = moshi.adapter<List<DiscoveryRecord>>(
        Types.newParameterizedType(List::class.java, DiscoveryRecord::class.java)
    )

    internal fun isBodyFinite(b: PhysicsBody): Boolean =
        b.position.isFinite() &&
            b.velocity.isFinite() &&
            b.size.isFinite() &&
            b.mass.isFinite() &&
            b.friction.isFinite() &&
            b.restitution.isFinite() &&
            b.buoyancy.isFinite() &&
            b.magneticCharge.isFinite() &&
            b.integrity.isFinite() &&
            b.scaleMultiplier.isFinite()

    internal fun sanitizeBodies(bodies: List<PhysicsBody>): List<PhysicsBody> =
        bodies.filter { isBodyFinite(it) }

    internal fun sanitizeTerrainDeltas(deltas: List<TerrainDelta>): List<TerrainDelta> =
        deltas.filter { it.heightOffset.isFinite() }

    internal fun sanitizeDiscoveries(discoveries: List<DiscoveryRecord>): List<DiscoveryRecord> =
        discoveries.filter { it.position.isFinite() }

    suspend fun loadAllWorldStates(): Map<String, SavedWorldState> {
        val entities = runCatching { dao.getAllWorldStates() }.getOrElse { emptyList() }
        val result = linkedMapOf<String, SavedWorldState>()
        for (e in entities) {
            try {
                val meta = worldMetaAdapter.fromJson(e.worldMetaJson) ?: continue
                if (!meta.isFinite()) continue
                val bodies = sanitizeBodies(bodyListAdapter.fromJson(e.bodiesJson) ?: emptyList())
                val deltas = sanitizeTerrainDeltas(deltaListAdapter.fromJson(e.terrainDeltasJson) ?: emptyList())
                val discoveries = sanitizeDiscoveries(discoveryListAdapter.fromJson(e.discoveriesJson) ?: emptyList())
                val player = PlayerAvatarPhysics(
                    position = Vec3(e.playerX, e.playerY, e.playerZ),
                    yawDegrees = e.playerYaw,
                    pitchDegrees = e.playerPitch
                )
                if (!player.isFinite()) continue
                result[e.worldId] = SavedWorldState(
                    worldMeta = meta,
                    bodies = bodies,
                    terrainDeltas = deltas,
                    activeCardIds = e.activeCardIdsCsv.split(",").filter { it.isNotBlank() },
                    player = player,
                    discoveries = discoveries,
                    updatedAtMs = e.updatedAtMs
                )
            } catch (_: Exception) {
                // Skip malformed or corrupted world JSON row cleanly
            }
        }
        return result
    }

    suspend fun saveWorldState(state: SavedWorldState): Boolean {
        if (!state.worldMeta.isFinite() || !state.player.isFinite()) return false
        return try {
            val cleanBodies = sanitizeBodies(state.bodies)
            val cleanDeltas = sanitizeTerrainDeltas(state.terrainDeltas)
            val cleanDiscoveries = sanitizeDiscoveries(state.discoveries)
            val metaJson = worldMetaAdapter.toJson(state.worldMeta)
            val bodiesJson = bodyListAdapter.toJson(cleanBodies)
            val deltasJson = deltaListAdapter.toJson(cleanDeltas)
            val discoveriesJson = discoveryListAdapter.toJson(cleanDiscoveries)

            dao.upsertWorldState(
                WorldStateEntity(
                    worldId = state.worldMeta.id,
                    worldMetaJson = metaJson,
                    bodiesJson = bodiesJson,
                    terrainDeltasJson = deltasJson,
                    activeCardIdsCsv = state.activeCardIds.joinToString(","),
                    playerX = state.player.position.x,
                    playerY = state.player.position.y,
                    playerZ = state.player.position.z,
                    playerYaw = state.player.yawDegrees,
                    playerPitch = state.player.pitchDegrees,
                    discoveriesJson = discoveriesJson,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadUserPrefs(): PersistedUserPrefs? {
        val e = runCatching { dao.getUserPrefs() }.getOrNull() ?: return null
        return PersistedUserPrefs(
            activeWorldId = e.activeWorldId,
            favoriteCardIds = e.favoritesCsv.split(",").filter { it.isNotBlank() }.toSet(),
            unlockedCardIds = e.unlockedCsv.split(",").filter { it.isNotBlank() }.toSet(),
            cameraMode = runCatching { CameraMode.valueOf(e.cameraMode) }.getOrDefault(CameraMode.THIRD_PERSON),
            visualTheme = runCatching { VisualThemeMode.valueOf(e.visualTheme) }.getOrDefault(VisualThemeMode.REALISTIC),
            graphicsQuality = runCatching { GraphicsQuality.valueOf(e.graphicsQuality) }.getOrDefault(GraphicsQuality.MEDIUM),
            privacyMode = e.privacyMode,
            ageTier = e.ageTier,
            onboardingDone = e.onboardingDone,
            timeOfDayHours = if (e.timeOfDayHours.isFinite()) e.timeOfDayHours.coerceIn(0f, 24f) else 10.5f,
            soundEnabled = e.soundEnabled,
            hapticsEnabled = e.hapticsEnabled,
            autoDayNight = e.autoDayNight
        )
    }

    suspend fun saveUserPrefs(prefs: PersistedUserPrefs): Boolean {
        if (!prefs.timeOfDayHours.isFinite()) return false
        return try {
            dao.upsertUserPrefs(
                UserPrefsEntity(
                    id = 0,
                    activeWorldId = prefs.activeWorldId,
                    favoritesCsv = prefs.favoriteCardIds.joinToString(","),
                    unlockedCsv = prefs.unlockedCardIds.joinToString(","),
                    cameraMode = prefs.cameraMode.name,
                    visualTheme = prefs.visualTheme.name,
                    graphicsQuality = prefs.graphicsQuality.name,
                    privacyMode = prefs.privacyMode,
                    ageTier = prefs.ageTier,
                    onboardingDone = prefs.onboardingDone,
                    timeOfDayHours = prefs.timeOfDayHours.coerceIn(0f, 24f),
                    soundEnabled = prefs.soundEnabled,
                    hapticsEnabled = prefs.hapticsEnabled,
                    autoDayNight = prefs.autoDayNight,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearAllLocalData() {
        runCatching { dao.clearAllLocalData() }
    }

    fun observeSnapshots(worldId: String): Flow<List<WorldSnapshotRecord>> =
        dao.observeSnapshots(worldId).map { list ->
            list.mapNotNull { e ->
                val dto = runCatching { snapshotAdapter.fromJson(e.payloadJson) }.getOrNull() ?: return@mapNotNull null
                WorldSnapshotRecord(
                    id = e.id,
                    worldId = e.worldId,
                    label = e.label,
                    bodies = sanitizeBodies(dto.bodies),
                    activeCardIds = dto.activeCardIds,
                    terrainDeltas = sanitizeTerrainDeltas(dto.terrainDeltas),
                    createdAtMs = e.createdAtMs
                )
            }
        }

    suspend fun saveSnapshot(record: WorldSnapshotRecord): Boolean {
        return try {
            val json = snapshotAdapter.toJson(
                SnapshotPayloadDto(
                    bodies = sanitizeBodies(record.bodies),
                    activeCardIds = record.activeCardIds,
                    terrainDeltas = sanitizeTerrainDeltas(record.terrainDeltas)
                )
            )
            dao.insertSnapshot(
                WorldSnapshotEntity(
                    id = record.id,
                    worldId = record.worldId,
                    label = record.label,
                    payloadJson = json,
                    createdAtMs = record.createdAtMs
                )
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun observeEvents(worldId: String): Flow<List<WorldEventRecord>> =
        dao.observeEvents(worldId).map { list ->
            list.map { e ->
                WorldEventRecord(
                    id = e.id,
                    worldId = e.worldId,
                    regionId = e.regionId,
                    actorName = e.actorName,
                    eventType = e.eventType,
                    summary = e.summary,
                    previousSnapshotId = e.previousSnapshotId,
                    timestampMs = e.timestampMs,
                    isReverted = e.isReverted
                )
            }
        }

    suspend fun saveEvent(event: WorldEventRecord) {
        dao.insertEvent(
            WorldEventEntity(
                id = event.id,
                worldId = event.worldId,
                regionId = event.regionId,
                actorName = event.actorName,
                eventType = event.eventType,
                summary = event.summary,
                previousSnapshotId = event.previousSnapshotId,
                isReverted = event.isReverted,
                timestampMs = event.timestampMs
            )
        )
    }

    fun observeExperiments(): Flow<List<WhatIfExperiment>> =
        dao.observeExperiments().map { list ->
            list.mapNotNull { e ->
                val dto = runCatching { experimentAdapter.fromJson(e.payloadJson) }.getOrNull() ?: return@mapNotNull null
                WhatIfExperiment(
                    id = e.id,
                    title = e.title,
                    hypothesis = e.hypothesis,
                    sourceWorldId = e.sourceWorldId,
                    sourceRegionId = e.sourceRegionId,
                    branchName = e.branchName,
                    visibility = e.visibility,
                    bodies = sanitizeBodies(dto.bodies),
                    activeCardIds = dto.activeCardIds,
                    baselineBodyCount = dto.baselineBodyCount,
                    baselineGravityY = if (dto.baselineGravityY.isFinite()) dto.baselineGravityY else -9.81f,
                    createdAtMs = e.createdAtMs
                )
            }
        }

    suspend fun saveExperiment(exp: WhatIfExperiment): Boolean {
        val cleanGrav = if (exp.baselineGravityY.isFinite()) exp.baselineGravityY else -9.81f
        return try {
            val json = experimentAdapter.toJson(
                ExperimentPayloadDto(
                    bodies = sanitizeBodies(exp.bodies),
                    activeCardIds = exp.activeCardIds,
                    baselineBodyCount = exp.baselineBodyCount,
                    baselineGravityY = cleanGrav
                )
            )
            dao.insertExperiment(
                WhatIfExperimentEntity(
                    id = exp.id,
                    title = exp.title,
                    hypothesis = exp.hypothesis,
                    sourceWorldId = exp.sourceWorldId,
                    sourceRegionId = exp.sourceRegionId,
                    branchName = exp.branchName,
                    visibility = exp.visibility,
                    payloadJson = json,
                    createdAtMs = exp.createdAtMs
                )
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun deleteExperiment(id: String) = dao.deleteExperiment(id)

    fun observeNotes(worldId: String): Flow<List<WorldNote>> =
        dao.observeNotes(worldId).map { list ->
            list.mapNotNull { e ->
                val pos = Vec3(e.posX, e.posY, e.posZ)
                if (!pos.isFinite()) return@mapNotNull null
                WorldNote(
                    id = e.id,
                    worldId = e.worldId,
                    targetType = e.targetType,
                    targetId = e.targetId,
                    authorName = e.authorName,
                    title = e.title,
                    body = e.body,
                    position = pos,
                    isChallenge = e.isChallenge,
                    isBookmarked = e.isBookmarked,
                    createdAtMs = e.createdAtMs
                )
            }
        }

    suspend fun saveNote(note: WorldNote): Boolean {
        if (!note.position.isFinite()) return false
        dao.insertNote(
            WorldNoteEntity(
                id = note.id,
                worldId = note.worldId,
                targetType = note.targetType,
                targetId = note.targetId,
                authorName = note.authorName,
                title = note.title,
                body = note.body,
                posX = note.position.x,
                posY = note.position.y,
                posZ = note.position.z,
                isChallenge = note.isChallenge,
                isBookmarked = note.isBookmarked,
                createdAtMs = note.createdAtMs
            )
        )
        return true
    }

    fun observeSavedCombinations(): Flow<List<CardCombination>> =
        dao.observeCombinations().map { list ->
            list.map { e ->
                CardCombination(
                    id = e.id,
                    name = e.name,
                    cardIds = e.cardIdsCsv.split(",").filter { it.isNotBlank() },
                    synergyTitle = e.synergyTitle,
                    summary = e.summary
                )
            }
        }

    suspend fun saveCombination(combo: CardCombination) {
        dao.insertCombination(
            SavedCombinationEntity(
                id = combo.id,
                name = combo.name,
                cardIdsCsv = combo.cardIds.joinToString(","),
                synergyTitle = combo.synergyTitle,
                summary = combo.summary
            )
        )
    }

    fun observeReports(): Flow<List<ModerationReportEntity>> = dao.observeReports()

    suspend fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        dao.insertReport(
            ModerationReportEntity(
                id = "rep_${System.currentTimeMillis()}",
                targetType = targetType,
                targetId = targetId,
                reason = reason,
                details = details,
                status = "open",
                createdAtMs = System.currentTimeMillis()
            )
        )
    }
}
