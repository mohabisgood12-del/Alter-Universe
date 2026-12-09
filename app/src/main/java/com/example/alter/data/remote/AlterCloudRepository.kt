package com.example.alter.data.remote

import android.content.Context
import com.example.R
import com.example.alter.data.AlterRepository
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.world.DiscoveryRecord
import com.example.alter.engine.world.PeerPlayer
import com.example.alter.engine.world.PersistedUserPrefs
import com.example.alter.engine.world.SavedWorldState
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.WhatIfExperiment
import com.example.alter.engine.world.WorldMeta
import com.example.alter.engine.world.WorldNote
import com.example.alter.engine.world.WorldProposal
import com.example.alter.engine.world.WorldSnapshotRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AlterCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val worldMetaAdapter = moshi.adapter(WorldMeta::class.java)
    private val playerPoseAdapter = moshi.adapter(PlayerAvatarPhysics::class.java)
    private val bodyListAdapter = moshi.adapter<List<PhysicsBody>>(
        Types.newParameterizedType(List::class.java, PhysicsBody::class.java)
    )
    private val deltaListAdapter = moshi.adapter<List<TerrainDelta>>(
        Types.newParameterizedType(List::class.java, TerrainDelta::class.java)
    )
    private val discoveryListAdapter = moshi.adapter<List<DiscoveryRecord>>(
        Types.newParameterizedType(List::class.java, DiscoveryRecord::class.java)
    )

    private fun currentUidOrNull(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    private fun requireUserId(): String =
        currentUidOrNull() ?: throw IllegalStateException("Google Sign-In required for cloud synchronization.")

    private fun <T> Flow<T>.handleSnapshotErrors(uid: String, path: String): Flow<T> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val toLog = fsErr ?: (error as? Exception)
            if (toLog != null && currentUidOrNull() == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- USER PRIVATE & PUBLIC PROFILES ---

    suspend fun loadPrivateProfile(uid: String): FsUserPrivateProfile? {
        val path = "users/$uid"
        return try {
            val snap = db.collection("users").document(uid).get().await()
            if (snap.exists()) {
                snap.toObject(FsUserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun syncUserProfiles(
        uid: String,
        username: String,
        email: String,
        prefs: PersistedUserPrefs,
        worldsCreated: Int
    ): Result<Unit> {
        val privRef = db.collection("users").document(uid)
        val pubRef = db.collection("publicProfiles").document(uid)
        return try {
            val privSnap = privRef.get().await()
            val privModel = FsUserPrivateProfile(
                userId = uid,
                username = username.take(40).ifBlank { "Architect" },
                email = email.take(120),
                ageTier = prefs.ageTier,
                privacyMode = prefs.privacyMode,
                activeWorldId = prefs.activeWorldId,
                cameraMode = prefs.cameraMode.name,
                visualTheme = prefs.visualTheme.name,
                graphicsQuality = prefs.graphicsQuality.name,
                timeOfDayHours = prefs.timeOfDayHours.toDouble(),
                soundEnabled = prefs.soundEnabled,
                hapticsEnabled = prefs.hapticsEnabled,
                autoDayNight = prefs.autoDayNight,
                onboardingDone = prefs.onboardingDone,
                favoriteCardIds = prefs.favoriteCardIds.toList(),
                unlockedCardIds = prefs.unlockedCardIds.toList()
            )
            if (privSnap.exists()) {
                privRef.update(privModel.toUpdateMap()).await()
            } else {
                privRef.set(privModel.toCreateMap()).await()
            }

            val pubSnap = pubRef.get().await()
            val pubModel = FsPublicProfile(
                userId = uid,
                username = username.take(40).ifBlank { "Architect" },
                roleLabel = "Alter Architect",
                bio = "Exploring procedural physics and Reality Cards.",
                worldsCreated = worldsCreated.toLong(),
                cardsDiscovered = prefs.unlockedCardIds.size.toLong(),
                discoverable = prefs.privacyMode == "public"
            )
            if (pubSnap.exists()) {
                pubRef.update(pubModel.toUpdateMap()).await()
            } else {
                pubRef.set(pubModel.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, privRef.path)
            Result.failure(e)
        }
    }

    fun observePublicArchitects(uid: String): Flow<List<FsPublicProfile>> = flow {
        val path = "publicProfiles"
        emitAll(
            db.collection("publicProfiles")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsPublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    // --- PER-WORLD SAVES & CUSTOM PLANETS ---

    suspend fun saveWorldState(uid: String, state: SavedWorldState, localRepo: AlterRepository): Result<Unit> {
        if (!state.worldMeta.isFinite() || !state.player.isFinite()) {
            return Result.failure(IllegalArgumentException("Non-finite world coordinates skipped"))
        }
        val worldId = state.worldMeta.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("users").document(uid).collection("worldSaves").document(worldId)
        return try {
            val cleanBodies = localRepo.sanitizeBodies(state.bodies).take(160)
            val cleanDeltas = localRepo.sanitizeTerrainDeltas(state.terrainDeltas).take(500)
            val cleanDiscoveries = localRepo.sanitizeDiscoveries(state.discoveries)
            val worldMetaJson = worldMetaAdapter.toJson(state.worldMeta)
            val bodiesJson = bodyListAdapter.toJson(cleanBodies)
            val deltasJson = deltaListAdapter.toJson(cleanDeltas)
            val poseJson = playerPoseAdapter.toJson(state.player)
            val discJson = discoveryListAdapter.toJson(cleanDiscoveries)

            if (bodiesJson.length > 395_000) {
                return Result.failure(IllegalArgumentException("World save exceeds cloud document limit"))
            }

            val existingSnap = ref.get().await()
            if (existingSnap.exists()) {
                ref.update(
                    mapOf(
                        "worldMetaJson" to worldMetaJson,
                        "bodiesJson" to bodiesJson,
                        "terrainDeltasJson" to deltasJson,
                        "activeCardIds" to state.activeCardIds.take(12),
                        "playerPoseJson" to poseJson,
                        "discoveriesJson" to discJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "worldId" to worldId,
                        "worldMetaJson" to worldMetaJson,
                        "bodiesJson" to bodiesJson,
                        "terrainDeltasJson" to deltasJson,
                        "activeCardIds" to state.activeCardIds.take(12),
                        "playerPoseJson" to poseJson,
                        "discoveriesJson" to discJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun loadAllWorldStates(uid: String, localRepo: AlterRepository): Map<String, SavedWorldState> {
        val path = "users/$uid/worldSaves"
        return try {
            val snap = db.collection("users").document(uid).collection("worldSaves").get().await()
            val out = linkedMapOf<String, SavedWorldState>()
            for (doc in snap.documents) {
                val fs = doc.toObject(FsWorldSave::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: continue
                val meta = runCatching { worldMetaAdapter.fromJson(fs.worldMetaJson) }.getOrNull() ?: continue
                if (!meta.isFinite()) continue
                val bodies = localRepo.sanitizeBodies(
                    runCatching { bodyListAdapter.fromJson(fs.bodiesJson) }.getOrNull() ?: emptyList()
                )
                val deltas = localRepo.sanitizeTerrainDeltas(
                    runCatching { deltaListAdapter.fromJson(fs.terrainDeltasJson) }.getOrNull() ?: emptyList()
                )
                val discoveries = localRepo.sanitizeDiscoveries(
                    runCatching { discoveryListAdapter.fromJson(fs.discoveriesJson) }.getOrNull() ?: emptyList()
                )
                val pose = runCatching { playerPoseAdapter.fromJson(fs.playerPoseJson) }.getOrNull()
                    ?.takeIf { it.isFinite() } ?: PlayerAvatarPhysics(position = Vec3(-6.2f, 1.2f, -10.0f))
                out[meta.id] = SavedWorldState(
                    worldMeta = meta,
                    bodies = bodies,
                    terrainDeltas = deltas,
                    activeCardIds = fs.activeCardIds,
                    player = pose,
                    discoveries = discoveries,
                    updatedAtMs = fs.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
            out
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyMap()
        }
    }

    suspend fun saveWorldDirectoryEntry(uid: String, world: WorldMeta): Result<Unit> {
        if (world.isPrime || !world.isFinite()) return Result.success(Unit)
        val ref = db.collection("worlds").document(world.id)
        return try {
            val existing = ref.get().await()
            val payload = buildMap<String, Any> {
                put("ownerId", uid)
                put("name", world.name.take(64).ifBlank { "Personal Planet" })
                put("primeWorld", false)
                put("ownerName", world.ownerName.take(40).ifBlank { "Architect" })
                put("visibility", if (world.visibility == "public") "public" else "private")
                put("seed", world.seed)
                put("description", world.description.take(300))
                put("baseGravityY", world.baseGravityY.toDouble().coerceIn(-30.0, 30.0))
                world.portalLinkedWorldId?.let { put("portalLinkedWorldId", it.take(128)) }
                put("starterTemplate", world.isStarterTemplate)
                if (!existing.exists()) {
                    put("createdAt", FieldValue.serverTimestamp())
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (existing.exists()) {
                val updateMap = payload.filterKeys { it in setOf("name", "ownerName", "visibility", "description", "baseGravityY", "portalLinkedWorldId", "updatedAt") }
                ref.update(updateMap).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    fun observeOwnedAndPublicWorlds(uid: String): Flow<List<WorldMeta>> = flow {
        val path = "worlds"
        emitAll(
            db.collection("worlds")
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsWorldDirectory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { fs ->
                            WorldMeta(
                                id = fs.id,
                                name = fs.name,
                                isPrime = fs.primeWorld,
                                ownerName = fs.ownerName,
                                visibility = fs.visibility,
                                seed = fs.seed,
                                description = fs.description,
                                baseGravityY = fs.baseGravityY.toFloat(),
                                portalLinkedWorldId = fs.portalLinkedWorldId,
                                isStarterTemplate = fs.starterTemplate
                            )
                        }
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    // --- MULTIPLAYER PRESENCE, NOTES, CHAT & ATOMIC PROPOSALS ---

    suspend fun publishPeerPresence(
        uid: String,
        worldId: String,
        username: String,
        pos: Vec3,
        yawDegrees: Float,
        activeCardBadge: String?,
        online: Boolean = true
    ): Result<Unit> {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("worlds").document(safeWorldId).collection("peers").document(uid)
        return try {
            val existing = ref.get().await()
            if (existing.exists()) {
                val map = buildMap<String, Any> {
                    put("username", username.take(40).ifBlank { "Architect" })
                    put("posX", pos.x.toDouble().coerceIn(-999.0, 999.0))
                    put("posY", pos.y.toDouble().coerceIn(-199.0, 499.0))
                    put("posZ", pos.z.toDouble().coerceIn(-999.0, 999.0))
                    put("yawDegrees", (yawDegrees % 360f).toDouble())
                    if (!activeCardBadge.isNullOrBlank()) put("activeCardBadge", activeCardBadge.take(64))
                    put("online", online)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(map).await()
            } else {
                val map = buildMap<String, Any> {
                    put("userId", uid)
                    put("worldId", safeWorldId)
                    put("username", username.take(40).ifBlank { "Architect" })
                    put("posX", pos.x.toDouble().coerceIn(-999.0, 999.0))
                    put("posY", pos.y.toDouble().coerceIn(-199.0, 499.0))
                    put("posZ", pos.z.toDouble().coerceIn(-999.0, 999.0))
                    put("yawDegrees", (yawDegrees % 360f).toDouble())
                    if (!activeCardBadge.isNullOrBlank()) put("activeCardBadge", activeCardBadge.take(64))
                    put("online", online)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(map).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun markPeerOffline(uid: String, worldId: String): Result<Unit> {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("worlds").document(safeWorldId).collection("peers").document(uid)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    fun observeWorldPeers(uid: String, worldId: String): Flow<List<PeerPlayer>> = flow {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "worlds/$safeWorldId/peers"
        emitAll(
            db.collection("worlds").document(safeWorldId).collection("peers")
                .whereEqualTo("worldId", safeWorldId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsPeerPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.online && it.userId != uid }
                        .map {
                            PeerPlayer(
                                id = it.userId,
                                username = it.username,
                                position = Vec3(it.posX.toFloat(), it.posY.toFloat(), it.posZ.toFloat()),
                                yawDegrees = it.yawDegrees.toFloat(),
                                activeCardBadge = it.activeCardBadge
                            )
                        }
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    fun observeWorldNotes(uid: String, worldId: String): Flow<List<WorldNote>> = flow {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "worlds/$safeWorldId/notes"
        emitAll(
            db.collection("worlds").document(safeWorldId).collection("notes")
                .whereEqualTo("worldId", safeWorldId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsWorldNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map {
                            WorldNote(
                                id = it.id,
                                worldId = it.worldId,
                                targetType = it.targetType,
                                targetId = it.targetId,
                                authorName = it.authorName,
                                title = it.title,
                                body = it.body,
                                position = Vec3(it.posX.toFloat(), it.posY.toFloat(), it.posZ.toFloat()),
                                isChallenge = it.challenge,
                                createdAtMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                        .sortedByDescending { it.createdAtMs }
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    suspend fun saveWorldNote(uid: String, note: WorldNote): Result<Unit> {
        val safeWorldId = note.worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val noteId = note.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("worlds").document(safeWorldId).collection("notes").document(noteId)
        return try {
            ref.set(
                mapOf(
                    "authorId" to uid,
                    "worldId" to safeWorldId,
                    "targetType" to note.targetType.take(32),
                    "targetId" to note.targetId.take(128),
                    "authorName" to note.authorName.take(40).ifBlank { "Architect" },
                    "title" to note.title.trim().take(80),
                    "body" to note.body.trim().take(500),
                    "posX" to note.position.x.toDouble().coerceIn(-999.0, 999.0),
                    "posY" to note.position.y.toDouble().coerceIn(-199.0, 499.0),
                    "posZ" to note.position.z.toDouble().coerceIn(-999.0, 999.0),
                    "challenge" to note.isChallenge,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeWorldChat(uid: String, worldId: String): Flow<List<FsWorldChat>> = flow {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "worlds/$safeWorldId/chat"
        emitAll(
            db.collection("worlds").document(safeWorldId).collection("chat")
                .whereEqualTo("worldId", safeWorldId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsWorldChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    suspend fun sendWorldChat(uid: String, worldId: String, senderName: String, message: String): Result<Unit> {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("worlds").document(safeWorldId).collection("chat").document()
        return try {
            ref.set(
                mapOf(
                    "senderId" to uid,
                    "worldId" to safeWorldId,
                    "senderName" to senderName.take(40).ifBlank { "Architect" },
                    "message" to message.trim().take(280),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeWorldProposals(uid: String, worldId: String): Flow<List<WorldProposal>> = flow {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val path = "worlds/$safeWorldId/proposals"
        emitAll(
            db.collection("worlds").document(safeWorldId).collection("proposals")
                .whereEqualTo("worldId", safeWorldId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsWorldProposal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map {
                            WorldProposal(
                                id = it.id,
                                title = it.title,
                                proposalType = it.proposalType,
                                authorName = it.authorName,
                                regionName = it.regionName,
                                description = it.description,
                                votesUp = it.votesUp.toInt(),
                                votesDown = it.votesDown.toInt(),
                                status = it.status
                            )
                        }
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    suspend fun submitProposal(
        uid: String,
        worldId: String,
        authorName: String,
        regionName: String,
        title: String,
        proposalType: String,
        description: String
    ): Result<Unit> {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("worlds").document(safeWorldId).collection("proposals").document()
        val safeType = if (proposalType in setOf("region_expansion", "card_submission", "what_if_merge")) {
            proposalType
        } else {
            "region_expansion"
        }
        return try {
            ref.set(
                mapOf(
                    "authorId" to uid,
                    "worldId" to safeWorldId,
                    "title" to title.trim().take(100),
                    "proposalType" to safeType,
                    "authorName" to authorName.take(40).ifBlank { "Architect" },
                    "regionName" to regionName.take(80).ifBlank { "Nexus Commons" },
                    "description" to description.trim().take(600),
                    "votesUp" to 1L,
                    "votesDown" to 0L,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun castAtomicProposalVote(
        uid: String,
        worldId: String,
        proposal: WorldProposal,
        upvote: Boolean
    ): Result<Unit> {
        val safeWorldId = worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val propRef = db.collection("worlds").document(safeWorldId).collection("proposals").document(proposal.id)
        val voteRef = propRef.collection("votes").document(uid)
        return try {
            val batch = db.batch()
            batch.set(
                voteRef,
                mapOf(
                    "voterId" to uid,
                    "upvote" to upvote,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val updates = if (upvote) {
                mapOf("votesUp" to (proposal.votesUp + 1).toLong(), "updatedAt" to FieldValue.serverTimestamp())
            } else {
                mapOf("votesDown" to (proposal.votesDown + 1).toLong(), "updatedAt" to FieldValue.serverTimestamp())
            }
            batch.update(propRef, updates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, propRef.path)
            Result.failure(e)
        }
    }

    // --- ENTITLEMENTS, BILLING VERIFICATIONS & MODERATION REPORTS ---

    fun observeEntitlement(uid: String): Flow<FsUserEntitlement?> = flow {
        val path = "entitlements/$uid"
        emitAll(
            db.collection("entitlements").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(FsUserEntitlement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    fun observeBillingVerifications(uid: String): Flow<List<FsBillingVerification>> = flow {
        val path = "billingVerifications"
        emitAll(
            db.collection("billingVerifications")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsBillingVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    suspend fun submitBillingVerification(
        uid: String,
        productId: String,
        purchaseToken: String,
        orderId: String,
        purchaseState: Int
    ): Result<Unit> {
        val ref = db.collection("billingVerifications").document()
        return try {
            requireUserId()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "productId" to productId,
                    "purchaseToken" to purchaseToken.take(1024),
                    "orderId" to orderId.take(128).ifBlank { "pending_order" },
                    "purchaseState" to purchaseState.toLong().coerceIn(0L, 4L),
                    "status" to "pending_verification",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeMyReports(uid: String): Flow<List<FsModerationReport>> = flow {
        val path = "reports"
        emitAll(
            db.collection("reports")
                .whereEqualTo("reporterId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleSnapshotErrors(uid, path)
        )
    }

    suspend fun submitReport(
        uid: String,
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val ref = db.collection("reports").document()
        return try {
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType.trim().take(40).ifBlank { "world" },
                    "targetId" to targetId.trim().take(128).ifBlank { "unknown" },
                    "reason" to reason.trim().take(120).ifBlank { "Safety review requested" },
                    "details" to details.trim().take(500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    // --- SNAPSHOTS & WHAT-IF CLOUD BACKUPS ---

    suspend fun saveSnapshot(uid: String, record: WorldSnapshotRecord, localRepo: AlterRepository): Result<Unit> {
        val safeSnapId = record.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("users").document(uid).collection("snapshots").document(safeSnapId)
        return try {
            val payloadJson = moshi.adapter(com.example.alter.data.SnapshotPayloadDto::class.java).toJson(
                com.example.alter.data.SnapshotPayloadDto(
                    bodies = localRepo.sanitizeBodies(record.bodies).take(160),
                    activeCardIds = record.activeCardIds,
                    terrainDeltas = localRepo.sanitizeTerrainDeltas(record.terrainDeltas).take(500)
                )
            )
            if (payloadJson.length > 440_000) {
                return Result.failure(IllegalArgumentException("Snapshot exceeds cloud size limit"))
            }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "worldId" to record.worldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                    "label" to record.label.trim().take(80).ifBlank { "Checkpoint" },
                    "payloadJson" to payloadJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveWhatIfExperiment(uid: String, exp: WhatIfExperiment, localRepo: AlterRepository): Result<Unit> {
        val safeId = exp.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("users").document(uid).collection("experiments").document(safeId)
        return try {
            val payloadJson = moshi.adapter(com.example.alter.data.ExperimentPayloadDto::class.java).toJson(
                com.example.alter.data.ExperimentPayloadDto(
                    bodies = localRepo.sanitizeBodies(exp.bodies).take(160),
                    activeCardIds = exp.activeCardIds,
                    baselineBodyCount = exp.baselineBodyCount,
                    baselineGravityY = if (exp.baselineGravityY.isFinite()) exp.baselineGravityY else -9.81f
                )
            )
            if (payloadJson.length > 440_000) {
                return Result.failure(IllegalArgumentException("Experiment exceeds cloud size limit"))
            }
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "title" to exp.title.trim().take(80),
                        "hypothesis" to exp.hypothesis.trim().take(300),
                        "branchName" to exp.branchName.trim().take(80),
                        "visibility" to if (exp.visibility == "public") "public" else "private",
                        "payloadJson" to payloadJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to exp.title.trim().take(80).ifBlank { "What-If Branch" },
                        "hypothesis" to exp.hypothesis.trim().take(300),
                        "sourceWorldId" to exp.sourceWorldId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                        "sourceRegionId" to exp.sourceRegionId.take(128),
                        "branchName" to exp.branchName.trim().take(80),
                        "visibility" to if (exp.visibility == "public") "public" else "private",
                        "payloadJson" to payloadJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- GOOGLE PLAY DATA DELETION COMPLIANCE ---

    suspend fun deleteAllUserCloudData(uid: String): Result<Unit> {
        return try {
            val userDoc = db.collection("users").document(uid)
            for (sub in listOf("worldSaves", "snapshots", "experiments")) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            val ownedWorlds = db.collection("worlds").whereEqualTo("ownerId", uid).get().await()
            for (doc in ownedWorlds.documents) {
                if (doc.getBoolean("primeWorld") != true) {
                    doc.reference.delete().await()
                }
            }
            runCatching { db.collection("publicProfiles").document(uid).delete().await() }
            runCatching { userDoc.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
