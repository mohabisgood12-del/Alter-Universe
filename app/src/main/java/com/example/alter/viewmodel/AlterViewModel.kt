package com.example.alter.viewmodel

import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.alter.data.AlterRepository
import com.example.alter.data.local.ModerationReportEntity
import com.example.alter.data.remote.AiCreationKind
import com.example.alter.data.remote.AlterCloudRepository
import com.example.alter.data.remote.ByoAiStudioClient
import com.example.alter.data.remote.MultiplayerConnectionState
import com.example.alter.data.remote.MultiplayerWebSocketClient
import com.example.alter.data.remote.ValidatedAiBlueprint
import com.example.alter.data.security.SecureVaultManager
import com.example.alter.data.subscriptions.AlterBillingManager
import com.example.alter.data.subscriptions.BillingHistoryEntry
import com.example.alter.data.subscriptions.EntitlementEnforcer
import com.example.alter.data.subscriptions.PlayBillingUiState
import com.example.alter.data.subscriptions.SubscriptionPlan
import com.example.alter.engine.audio.SoundAndHapticsEngine
import com.example.alter.engine.cards.CardCategory
import com.example.alter.engine.cards.CardCombination
import com.example.alter.engine.cards.CardCombinationEngine
import com.example.alter.engine.cards.CardEffectExecutor
import com.example.alter.engine.cards.CardRarity
import com.example.alter.engine.cards.RealityCard
import com.example.alter.engine.cards.RealityCardCatalog
import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsConstraint
import com.example.alter.engine.physics.PhysicsEngine
import com.example.alter.engine.physics.PhysicsEnvironment
import com.example.alter.engine.physics.PlayerAvatarPhysics
import com.example.alter.engine.physics.Vec3
import com.example.alter.engine.world.CameraMode
import com.example.alter.engine.world.ChunkCoord
import com.example.alter.engine.world.CityTrafficSystem
import com.example.alter.engine.world.DiscoveryRecord
import com.example.alter.engine.world.GraphicsQuality
import com.example.alter.engine.world.PeerPlayer
import com.example.alter.engine.world.PersistedUserPrefs
import com.example.alter.engine.world.RegionInfo
import com.example.alter.engine.world.SavedWorldState
import com.example.alter.engine.world.SeedWorldData
import com.example.alter.engine.world.TerrainDelta
import com.example.alter.engine.world.TrafficLightNode
import com.example.alter.engine.world.TrafficVehicle
import com.example.alter.engine.world.VisualThemeMode
import com.example.alter.engine.world.WhatIfExperiment
import com.example.alter.engine.world.WorldChunk
import com.example.alter.engine.world.WorldCitizen
import com.example.alter.engine.world.WorldEventRecord
import com.example.alter.engine.world.WorldGenerator
import com.example.alter.engine.world.WorldMeta
import com.example.alter.engine.world.WorldNote
import com.example.alter.engine.world.WorldProposal
import com.example.alter.engine.world.WorldSnapshotRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SocialProfile(
    val id: String,
    val username: String,
    val roleLabel: String,
    val bio: String,
    val worldsCreated: Int,
    val cardsDiscovered: Int,
    val isFriend: Boolean,
    val isFollowing: Boolean
)

data class ChatEntry(
    val id: String,
    val sender: String,
    val message: String,
    val timestampMs: Long
)

data class NpcDialogue(
    val npcName: String,
    val roleLabel: String,
    val line: String
)

data class CityJobState(
    val id: String,
    val title: String,
    val destinationName: String,
    val destination: Vec3,
    val reward: Int
)

data class AlterUiState(
    val currentScreen: AppDestination = AppDestination.MAIN_MENU,
    val isSignedIn: Boolean = false,
    val userId: String = "",
    val username: String = "Architect",
    val userEmail: String = "",
    val authStatusMessage: String = "",
    val ageTier: String = "adult",
    val privacyMode: String = "public",
    val worlds: List<WorldMeta> = SeedWorldData.worlds,
    val activeWorld: WorldMeta = SeedWorldData.worlds.first(),
    val regions: List<RegionInfo> = SeedWorldData.regions,
    val activeRegion: RegionInfo = SeedWorldData.regions.first(),
    val cameraMode: CameraMode = CameraMode.THIRD_PERSON,
    val visualTheme: VisualThemeMode = VisualThemeMode.REALISTIC,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val physicsEnv: PhysicsEnvironment = PhysicsEnvironment(),
    val bodies: List<PhysicsBody> = SeedWorldData.initialBodies(),
    val constraints: List<PhysicsConstraint> = SeedWorldData.initialConstraints(),
    val terrainDeltas: List<TerrainDelta> = emptyList(),
    val streamedChunks: Map<ChunkCoord, WorldChunk> = emptyMap(),
    val player: PlayerAvatarPhysics = PlayerAvatarPhysics(
        position = Vec3(-6.2f, 1.2f, -10.0f),
        yawDegrees = 28f,
        pitchDegrees = -10f
    ),
    val trafficLights: List<TrafficLightNode> = CityTrafficSystem.initialTrafficLights(),
    val vehicles: List<TrafficVehicle> = CityTrafficSystem.initialVehicles(),
    val citizens: List<WorldCitizen> = CityTrafficSystem.initialCitizens(),
    val drivenVehicleId: String? = null,
    val cashBalance: Int = 2500,
    val activeCityJob: CityJobState? = null,
    val completedCityJobs: Set<String> = emptySet(),
    val wantedLevel: Int = 0,
    val wantedHeat: Float = 0f,
    val activeNpcDialogue: NpcDialogue? = null,
    val activeCards: List<RealityCard> = emptyList(),
    val unlockedCardIds: Set<String> = RealityCardCatalog.starterUnlockedIds,
    val favoriteCardIds: Set<String> = setOf("rc_001", "rc_002", "rc_101", "rc_051"),
    val savedCombinations: List<CardCombination> = emptyList(),
    val snapshots: List<WorldSnapshotRecord> = emptyList(),
    val worldEvents: List<WorldEventRecord> = emptyList(),
    val notes: List<WorldNote> = emptyList(),
    val discoveries: List<DiscoveryRecord> = SeedWorldData.initialDiscoveries,
    val nearbyNotes: List<WorldNote> = emptyList(),
    val experiments: List<WhatIfExperiment> = emptyList(),
    val activeWhatIfExperiment: WhatIfExperiment? = null,
    val officialWorldBackup: WorldSnapshotRecord? = null,
    val proposals: List<WorldProposal> = listOf(
        WorldProposal("prop_1", "Expand Verdant Crystal Archipelago", "region_expansion", "Architect Nova", "Azure Buoyancy Pier", "Adds floating islands with spring bridges and discovery beacons.", 28, 2, "pending"),
        WorldProposal("prop_2", "Community Card: Harmonic Pendulum", "card_submission", "Dr. Resonance", "Nexus Commons", "Synchronizes nearby spring constraints into a balanced harmonic wave.", 41, 4, "pending")
    ),
    val socialProfiles: List<SocialProfile> = emptyList(),
    val partyCode: String = "ALT-NOVA",
    val chatMessages: List<ChatEntry> = emptyList(),
    val activePlan: SubscriptionPlan = SubscriptionPlan.EXPLORER,
    val verifiedEntitlementActive: Boolean = false,
    val billingHistory: List<BillingHistoryEntry> = emptyList(),
    val playBillingState: PlayBillingUiState = PlayBillingUiState(),
    val aiConnectionInfo: SecureVaultManager.AiConnectionInfo = SecureVaultManager.AiConnectionInfo("OpenAI", "gpt-4o-mini", "", false),
    val aiGenerating: Boolean = false,
    val latestAiBlueprint: ValidatedAiBlueprint? = null,
    val aiStatusMessage: String = "",
    val backendConfig: SecureVaultManager.BackendConfig = SecureVaultManager.BackendConfig("", "", ""),
    val multiplayerState: MultiplayerConnectionState = MultiplayerConnectionState.OFFLINE_LOCAL,
    val multiplayerLog: String = "Cloud realm standby",
    val peerPlayers: List<PeerPlayer> = emptyList(),
    val reports: List<ModerationReportEntity> = emptyList(),
    val editorGridSnap: Boolean = true,
    val selectedBuildShape: BodyShape = BodyShape.CUBE,
    val selectedBuildMaterial: MaterialKind = MaterialKind.AETHER_CRYSTAL,
    val copiedBodyTemplate: PhysicsBody? = null,
    val hudBannerMessage: String = "Welcome to Alter. Explore living streets, vehicles, citizens, Reality Cards, and shared realms.",
    val showCardQuickDrawer: Boolean = false,
    val showRadialQuickMenu: Boolean = false,
    val selectedCardFilterCategory: CardCategory? = null,
    val selectedCardFilterRarity: CardRarity? = null,
    val cardSearchQuery: String = "",
    val selectedBodyId: String? = null,
    val isGrabToolActive: Boolean = false,
    val lastShockwaveTimeMs: Long = 0L,
    val onboardingDone: Boolean = false,
    val timeOfDayHours: Float = 10.5f,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoDayNight: Boolean = true
)

enum class AppDestination(val title: String) {
    MAIN_MENU("Main Menu"),
    PLAY_WORLD("Alter Universe"),
    WORLD_SELECT("Worlds & Planets"),
    CARD_INVENTORY("Reality Cards"),
    WORLD_MAP("World Map"),
    BUILDING_EDITOR("World Builder"),
    WHAT_IF_LAB("What-If Lab"),
    NOTES_DISCOVERIES("Notes & Discoveries"),
    SOCIAL_HUB("Social & Proposals"),
    PLAYER_PROFILE("Profile"),
    CREATOR_STUDIO("BYO AI Studio"),
    API_SETTINGS("Studio Credentials"),
    SUBSCRIPTIONS("Plans & Billing"),
    MODERATION("Safety & Reports"),
    SETTINGS("Settings")
}

class AlterViewModel @JvmOverloads constructor(
    application: Application,
    private val boundUserId: String? = null,
    private val boundEmail: String = "",
    private val boundUsername: String = "",
    private val cloudRepo: AlterCloudRepository? = if (boundUserId != null) AlterCloudRepository(application) else null
) : AndroidViewModel(application) {

    private val repo = AlterRepository(application)
    private val vault = SecureVaultManager(application)
    private val wsClient = MultiplayerWebSocketClient(viewModelScope)
    private val sfx = SoundAndHapticsEngine(application)
    private val cityProgressPrefs = application.getSharedPreferences("alter_city_progress", 0)
    private val billingManager = AlterBillingManager(application) { productId, token, orderId, purchaseState ->
        submitPlayBillingVerification(productId, token, orderId, purchaseState)
    }

    private val _uiState = MutableStateFlow(
        AlterUiState(
            isSignedIn = !boundUserId.isNullOrBlank(),
            userId = boundUserId.orEmpty(),
            userEmail = boundEmail,
            username = boundUsername.ifBlank { boundEmail.substringBefore("@").ifBlank { "Architect" } },
            cashBalance = cityProgressPrefs.getInt("cash_balance", 2500).coerceAtLeast(0),
            completedCityJobs = cityProgressPrefs.getString("completed_jobs", "")
                .orEmpty().split(",").filter { it.isNotBlank() }.toSet()
        )
    )
    val uiState: StateFlow<AlterUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<List<PhysicsBody>>()
    private val redoStack = ArrayDeque<List<PhysicsBody>>()
    private val savedWorldStates = mutableMapOf<String, SavedWorldState>()
    private val friendIds = mutableSetOf<String>()
    private val followingIds = mutableSetOf<String>()

    private var moveStickX = 0f
    private var moveStickZ = 0f
    private var pendingJump = false
    private var simulationLoopJob: Job? = null
    private var worldObserverJob: Job? = null
    private var cloudSessionJob: Job? = null
    private var cloudWorldObserverJob: Job? = null

    private var lastNetworkSyncMs = 0L
    private var lastCloudPeerSyncMs = 0L
    private var lastNoteSpamMs = 0L
    private var lastAutosaveMs = System.currentTimeMillis()
    private var lastPortalTravelMs = 0L
    private var lastCrimeAtMs = 0L

    init {
        loadPersistedState()
        observeWorldStreams("prime_alpha")
        if (!boundUserId.isNullOrBlank() && cloudRepo != null) {
            startCloudSessionObservers(boundUserId)
        }
        billingManager.connectAndQuery()
        viewModelScope.launch {
            billingManager.state.collectLatest { billingState ->
                _uiState.value = _uiState.value.copy(playBillingState = billingState)
            }
        }
        startSimulationLoop()
    }

    override fun onCleared() {
        super.onCleared()
        sfx.release()
        billingManager.release()
        wsClient.disconnect()
    }

    private fun loadPersistedState() {
        viewModelScope.launch {
            val aiInfo = vault.getAiConnectionInfo()
            val cfg = vault.getBackendConfig(
                BuildConfig.SUPABASE_URL.takeUnless { it == "UNCONFIGURED" }.orEmpty(),
                BuildConfig.SUPABASE_ANON_KEY.takeUnless { it == "UNCONFIGURED" }.orEmpty(),
                BuildConfig.MULTIPLAYER_WS_URL.takeUnless { it == "UNCONFIGURED" }.orEmpty()
            )
            val persistedWorlds = repo.loadAllWorldStates().toMutableMap()
            val prefs = repo.loadUserPrefs()

            val uid = boundUserId
            var finalPrefs = prefs
            if (!uid.isNullOrBlank() && cloudRepo != null) {
                val remoteProfile = cloudRepo.loadPrivateProfile(uid)
                if (remoteProfile != null && finalPrefs == null) {
                    finalPrefs = PersistedUserPrefs(
                        activeWorldId = remoteProfile.activeWorldId,
                        favoriteCardIds = remoteProfile.favoriteCardIds.toSet(),
                        unlockedCardIds = remoteProfile.unlockedCardIds.toSet(),
                        cameraMode = runCatching { CameraMode.valueOf(remoteProfile.cameraMode) }.getOrDefault(CameraMode.THIRD_PERSON),
                        visualTheme = runCatching { VisualThemeMode.valueOf(remoteProfile.visualTheme) }.getOrDefault(VisualThemeMode.REALISTIC),
                        graphicsQuality = runCatching { GraphicsQuality.valueOf(remoteProfile.graphicsQuality) }.getOrDefault(GraphicsQuality.MEDIUM),
                        privacyMode = remoteProfile.privacyMode,
                        ageTier = remoteProfile.ageTier,
                        onboardingDone = remoteProfile.onboardingDone,
                        timeOfDayHours = remoteProfile.timeOfDayHours.toFloat().coerceIn(0f, 24f),
                        soundEnabled = remoteProfile.soundEnabled,
                        hapticsEnabled = remoteProfile.hapticsEnabled,
                        autoDayNight = remoteProfile.autoDayNight
                    )
                }
                val cloudWorlds = cloudRepo.loadAllWorldStates(uid, repo)
                cloudWorlds.forEach { (id, cloudState) ->
                    val localState = persistedWorlds[id]
                    if (localState == null || cloudState.updatedAtMs > localState.updatedAtMs) {
                        persistedWorlds[id] = cloudState
                        repo.saveWorldState(cloudState)
                    }
                }
            }

            persistedWorlds.forEach { (id, state) ->
                if (!savedWorldStates.containsKey(id)) {
                    savedWorldStates[id] = state
                }
            }

            val current = _uiState.value
            val mergedWorlds = (SeedWorldData.worlds + persistedWorlds.values.map { it.worldMeta } + current.worlds)
                .distinctBy { it.id }

            val targetActiveWorld = finalPrefs?.activeWorldId?.let { id ->
                mergedWorlds.firstOrNull { it.id == id }
            } ?: current.activeWorld

            val restoredWorld = savedWorldStates[targetActiveWorld.id]
            val restoredCards = restoredWorld?.activeCardIds
                ?.mapNotNull { RealityCardCatalog.getById(it) }
                ?: current.activeCards
            val restoredBodies = restoredWorld?.bodies ?: current.bodies
            val restoredDeltas = restoredWorld?.terrainDeltas ?: current.terrainDeltas
            val restoredPlayer = restoredWorld?.player ?: current.player
            val restoredDiscoveries = restoredWorld?.discoveries?.takeIf { it.isNotEmpty() } ?: current.discoveries
            val compiledEnv = CardEffectExecutor.compileEnvironment(
                restoredCards,
                targetActiveWorld.baseGravityY,
                restoredPlayer.position
            )

            val resolvedName = boundUsername.ifBlank {
                boundEmail.substringBefore("@").ifBlank { current.username }
            }

            _uiState.value = current.copy(
                aiConnectionInfo = aiInfo,
                backendConfig = cfg,
                userEmail = boundEmail.ifBlank { current.userEmail },
                username = resolvedName,
                isSignedIn = !uid.isNullOrBlank(),
                worlds = mergedWorlds,
                activeWorld = targetActiveWorld,
                bodies = restoredBodies,
                terrainDeltas = restoredDeltas,
                activeCards = restoredCards,
                player = restoredPlayer,
                discoveries = restoredDiscoveries,
                physicsEnv = compiledEnv,
                favoriteCardIds = finalPrefs?.favoriteCardIds ?: current.favoriteCardIds,
                unlockedCardIds = finalPrefs?.unlockedCardIds?.takeIf { it.isNotEmpty() } ?: current.unlockedCardIds,
                cameraMode = finalPrefs?.cameraMode ?: current.cameraMode,
                visualTheme = finalPrefs?.visualTheme ?: current.visualTheme,
                graphicsQuality = finalPrefs?.graphicsQuality ?: current.graphicsQuality,
                privacyMode = finalPrefs?.privacyMode ?: current.privacyMode,
                ageTier = finalPrefs?.ageTier ?: current.ageTier,
                onboardingDone = finalPrefs?.onboardingDone ?: current.onboardingDone,
                timeOfDayHours = finalPrefs?.timeOfDayHours ?: current.timeOfDayHours,
                soundEnabled = finalPrefs?.soundEnabled ?: current.soundEnabled,
                hapticsEnabled = finalPrefs?.hapticsEnabled ?: current.hapticsEnabled,
                autoDayNight = finalPrefs?.autoDayNight ?: current.autoDayNight
            )
            sfx.soundEnabled = _uiState.value.soundEnabled
            sfx.hapticsEnabled = _uiState.value.hapticsEnabled

            if (targetActiveWorld.id != "prime_alpha") {
                observeWorldStreams(targetActiveWorld.id)
            }
            if (!uid.isNullOrBlank() && cloudRepo != null) {
                observeCloudWorldStreams(uid, targetActiveWorld.id)
                val prefsNow = buildUserPrefs(_uiState.value)
                val privateCount = _uiState.value.worlds.count { !it.isPrime && !it.isStarterTemplate }
                cloudRepo.syncUserProfiles(uid, _uiState.value.username, _uiState.value.userEmail, prefsNow, privateCount)
            }
        }

        viewModelScope.launch {
            repo.observeExperiments().collectLatest { exps ->
                _uiState.value = _uiState.value.copy(experiments = exps)
            }
        }
        viewModelScope.launch {
            repo.observeSavedCombinations().collectLatest { combos ->
                _uiState.value = _uiState.value.copy(savedCombinations = combos)
            }
        }
        viewModelScope.launch {
            repo.observeReports().collectLatest { reps ->
                if (cloudRepo == null) {
                    _uiState.value = _uiState.value.copy(reports = reps)
                }
            }
        }
        viewModelScope.launch {
            wsClient.connectionState.collectLatest { st ->
                _uiState.value = _uiState.value.copy(multiplayerState = st)
            }
        }
        viewModelScope.launch {
            wsClient.serverLog.collectLatest { log ->
                _uiState.value = _uiState.value.copy(multiplayerLog = log)
            }
        }
        viewModelScope.launch {
            wsClient.peers.collectLatest { peerMap ->
                if (cloudRepo == null) {
                    _uiState.value = _uiState.value.copy(peerPlayers = peerMap.values.toList())
                }
            }
        }

        viewModelScope.launch {
            wsClient.worldMutations.collect { mutation ->
                when (mutation.kind) {
                    "card_activate" -> {
                        applyRemoteRealityCard(mutation.cardId, mutation.actorName)
                        val remaining = (mutation.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                        if (remaining > 0L) viewModelScope.launch {
                            delay(remaining)
                            removeRemoteRealityCard(mutation.cardId, mutation.actorName)
                        }
                    }
                    "card_deactivate" -> removeRemoteRealityCard(mutation.cardId, mutation.actorName)
                }
            }
        }
    }

    private fun startCloudSessionObservers(uid: String) {
        val cloud = cloudRepo ?: return
        cloudSessionJob?.cancel()
        cloudSessionJob = viewModelScope.launch {
            launch {
                cloud.observeEntitlement(uid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        Log.w("AlterVM", "Entitlement stream warning: ${err.message}")
                    }
                    .collectLatest { ent ->
                        val notExpired = ent != null && (ent.expiryTimeMs == 0L || ent.expiryTimeMs > System.currentTimeMillis())
                        val plan = if (ent != null && ent.verified && notExpired) {
                            SubscriptionPlan.fromCode(ent.planCode)
                        } else {
                            SubscriptionPlan.EXPLORER
                        }
                        _uiState.value = _uiState.value.copy(
                            activePlan = plan,
                            verifiedEntitlementActive = ent?.verified == true && notExpired
                        )
                    }
            }
            launch {
                cloud.observeBillingVerifications(uid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { entries ->
                        val history = entries.map { item ->
                            val planName = SubscriptionPlan.entries
                                .firstOrNull { it.playProductId == item.productId }?.displayName ?: "Subscription"
                            BillingHistoryEntry(
                                id = item.id,
                                planName = planName,
                                modeLabel = "Google Play Billing",
                                status = item.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                productId = item.productId
                            )
                        }
                        _uiState.value = _uiState.value.copy(billingHistory = history)
                    }
            }
            launch {
                cloud.observeOwnedAndPublicWorlds(uid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { cloudWorlds ->
                        val merged = (SeedWorldData.worlds + cloudWorlds + _uiState.value.worlds).distinctBy { it.id }
                        _uiState.value = _uiState.value.copy(worlds = merged)
                    }
            }
            launch {
                cloud.observePublicArchitects(uid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { docs ->
                        val profiles = docs.filter { it.userId != uid }.map { fs ->
                            SocialProfile(
                                id = fs.userId,
                                username = fs.username,
                                roleLabel = fs.roleLabel.ifBlank { "Architect" },
                                bio = fs.bio,
                                worldsCreated = fs.worldsCreated.toInt(),
                                cardsDiscovered = fs.cardsDiscovered.toInt(),
                                isFriend = fs.userId in friendIds,
                                isFollowing = fs.userId in followingIds
                            )
                        }
                        _uiState.value = _uiState.value.copy(socialProfiles = profiles)
                    }
            }
            launch {
                cloud.observeMyReports(uid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { cloudReps ->
                        val mapped = cloudReps.map { fs ->
                            ModerationReportEntity(
                                id = fs.id,
                                targetType = fs.targetType,
                                targetId = fs.targetId,
                                reason = fs.reason,
                                details = fs.details,
                                status = fs.status,
                                createdAtMs = fs.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                        _uiState.value = _uiState.value.copy(reports = mapped)
                    }
            }
        }
    }

    private fun observeCloudWorldStreams(uid: String, worldId: String) {
        val cloud = cloudRepo ?: return
        cloudWorldObserverJob?.cancel()
        cloudWorldObserverJob = viewModelScope.launch {
            launch {
                cloud.observeWorldPeers(uid, worldId)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { remotePeers ->
                        _uiState.value = _uiState.value.copy(
                            peerPlayers = remotePeers,
                            multiplayerState = MultiplayerConnectionState.CONNECTED,
                            multiplayerLog = "Cloud realm connected"
                        )
                    }
            }
            launch {
                cloud.observeWorldNotes(uid, worldId)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { remoteNotes ->
                        val merged = if (remoteNotes.isEmpty()) defaultStarterNotes(worldId) else remoteNotes
                        _uiState.value = _uiState.value.copy(notes = merged)
                    }
            }
            launch {
                cloud.observeWorldChat(uid, worldId)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { msgs ->
                        val mapped = msgs.map {
                            ChatEntry(
                                id = it.id,
                                sender = it.senderName,
                                message = it.message,
                                timestampMs = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                        _uiState.value = _uiState.value.copy(chatMessages = mapped)
                    }
            }
            launch {
                cloud.observeWorldProposals(uid, worldId)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                    }
                    .collectLatest { remoteProposals ->
                        if (remoteProposals.isNotEmpty()) {
                            _uiState.value = _uiState.value.copy(proposals = remoteProposals)
                        }
                    }
            }
        }
    }

    private fun observeWorldStreams(worldId: String) {
        worldObserverJob?.cancel()
        worldObserverJob = viewModelScope.launch {
            launch {
                repo.observeSnapshots(worldId).collectLatest { snaps ->
                    _uiState.value = _uiState.value.copy(snapshots = snaps)
                }
            }
            launch {
                repo.observeEvents(worldId).collectLatest { evs ->
                    _uiState.value = _uiState.value.copy(worldEvents = evs)
                }
            }
            launch {
                if (cloudRepo == null) {
                    repo.observeNotes(worldId).collectLatest { notes ->
                        val merged = if (notes.isEmpty()) defaultStarterNotes(worldId) else notes
                        _uiState.value = _uiState.value.copy(notes = merged)
                    }
                }
            }
        }
    }

    private fun defaultStarterNotes(worldId: String): List<WorldNote> = listOf(
        WorldNote(
            id = "note_seed_1",
            worldId = worldId,
            targetType = "region",
            targetId = "prime_nexus",
            authorName = "Architect Nova",
            title = "Skybridge Construction Log",
            body = "Started the obsidian span toward the eastern archipelago. Try activating Low Gravity before leaping across.",
            position = Vec3(8f, 3f, 10f),
            isChallenge = false
        ),
        WorldNote(
            id = "note_seed_2",
            worldId = worldId,
            targetType = "building",
            targetId = "obj_monolith_1",
            authorName = "Dr. Resonance",
            title = "Challenge: Orbit the Monolith",
            body = "Combine Magnetic Storm and Material Mutation to pull all ferro cores into an orbit around this obelisk.",
            position = Vec3(-12f, 3f, -10f),
            isChallenge = true
        )
    )

    private fun startSimulationLoop() {
        simulationLoopJob?.cancel()
        simulationLoopJob = viewModelScope.launch {
            var elapsed = 0f
            var cachedChunkCenter: ChunkCoord? = null
            var cachedChunkSeed: Long? = null
            var cachedChunkDeltas: List<TerrainDelta>? = null
            var cachedChunkRadius = -1
            var cachedChunks: Map<ChunkCoord, WorldChunk> = emptyMap()

            while (isActive) {
                val st = _uiState.value
                val isWorldActive = st.currentScreen == AppDestination.PLAY_WORLD ||
                    st.currentScreen == AppDestination.BUILDING_EDITOR ||
                    st.currentScreen == AppDestination.WHAT_IF_LAB

                if (!isWorldActive) {
                    delay(250L)
                    continue
                }

                val dt = 0.033f
                elapsed += dt

                if (isWorldActive) {
                    val worldSeed = st.activeWorld.seed
                    val deltas = st.terrainDeltas
                    val chunkCenter = WorldGenerator.chunkCoordFor(st.player.position.x, st.player.position.z)
                    val chunkRadius = if (st.graphicsQuality == GraphicsQuality.LOW) 1 else 2
                    val chunks = if (
                        chunkCenter != cachedChunkCenter ||
                        worldSeed != cachedChunkSeed ||
                        deltas != cachedChunkDeltas ||
                        chunkRadius != cachedChunkRadius
                    ) {
                        WorldGenerator.streamVisibleChunks(
                            worldSeed = worldSeed,
                            playerPos = st.player.position,
                            deltas = deltas,
                            radiusChunks = chunkRadius
                        ).also {
                            cachedChunkCenter = chunkCenter
                            cachedChunkSeed = worldSeed
                            cachedChunkDeltas = deltas
                            cachedChunkRadius = chunkRadius
                            cachedChunks = it
                        }
                    } else {
                        cachedChunks
                    }
                    val env = CardEffectExecutor.compileEnvironment(
                        activeCards = st.activeCards,
                        baseGravityY = st.activeWorld.baseGravityY,
                        playerPosition = st.player.position
                    )
                    val terrainAt: (Float, Float) -> Float = { x, z ->
                        WorldGenerator.sampleTerrainHeight(worldSeed, x, z, deltas)
                    }
                    val isDriving = st.drivenVehicleId != null
                    val stepResult = PhysicsEngine.step(
                        bodies = st.bodies,
                        constraints = st.constraints,
                        env = env,
                        player = st.player,
                        moveInputX = if (isDriving) 0f else moveStickX,
                        moveInputZ = if (isDriving) 0f else moveStickZ,
                        jumpRequested = if (isDriving) false else pendingJump,
                        elapsedSeconds = elapsed,
                        terrainHeightAt = terrainAt,
                        dtRaw = dt
                    )
                    pendingJump = false

                    val nextLights = if (env.isTimeFrozen) st.trafficLights else CityTrafficSystem.stepTrafficLights(st.trafficLights, elapsed)
                    val nextVehicles = CityTrafficSystem.stepVehicles(
                        vehicles = st.vehicles,
                        lights = nextLights,
                        env = env,
                        playerPos = stepResult.player.position,
                        playerYawDeg = stepResult.player.yawDegrees,
                        moveStickX = moveStickX,
                        moveStickZ = moveStickZ,
                        terrainHeightAt = terrainAt,
                        dt = dt
                    )
                    val drivenVehicleForNpcResponse = nextVehicles.firstOrNull { it.isDrivenByPlayer }
                    val playerSpeedForNpcResponse = drivenVehicleForNpcResponse?.speed
                        ?: stepResult.player.velocity.length()
                    val nextCitizens = CityTrafficSystem.stepCitizens(
                        citizens = st.citizens,
                        lights = nextLights,
                        env = env,
                        playerPos = stepResult.player.position,
                        playerSpeed = playerSpeedForNpcResponse,
                        terrainHeightAt = terrainAt,
                        dt = dt
                    )

                    val nowForCrime = System.currentTimeMillis()
                    val previousDrivenCar = st.drivenVehicleId?.let { id -> st.vehicles.firstOrNull { it.id == id } }
                    val drivenCarForCrime = nextVehicles.firstOrNull { it.isDrivenByPlayer }
                    val causedTrafficCrime = CityTrafficSystem.didVehicleStrikeCitizen(
                        previousVehicle = previousDrivenCar,
                        currentVehicle = drivenCarForCrime,
                        previousCitizens = st.citizens,
                        currentCitizens = nextCitizens
                    ) && nowForCrime - lastCrimeAtMs > 2500L
                    var nextWantedHeat = st.wantedHeat
                    if (causedTrafficCrime) {
                        lastCrimeAtMs = nowForCrime
                        nextWantedHeat = (nextWantedHeat + 28f).coerceAtMost(100f)
                    } else if (nextWantedHeat > 0f && nowForCrime - lastCrimeAtMs > 9000L) {
                        nextWantedHeat = (nextWantedHeat - dt * 1.25f).coerceAtLeast(0f)
                    }
                    val nextWantedLevel = when {
                        nextWantedHeat >= 80f -> 4
                        nextWantedHeat >= 55f -> 3
                        nextWantedHeat >= 30f -> 2
                        nextWantedHeat > 0f -> 1
                        else -> 0
                    }
                    val wantedTargetPosition = drivenCarForCrime?.position ?: stepResult.player.position
                    val wantedTargetYaw = drivenCarForCrime?.yawDegrees ?: stepResult.player.yawDegrees
                    val activePursuitCars = nextVehicles.filter { it.isPursuitUnit }.take(nextWantedLevel.coerceAtMost(3))
                    val pursuitCarsToAdd = (activePursuitCars.size until nextWantedLevel.coerceAtMost(3)).map { index ->
                        val behindAngle = Math.toRadians((wantedTargetYaw + 180f).toDouble())
                        val spawnX = (wantedTargetPosition.x + kotlin.math.sin(behindAngle).toFloat() * (24f + index * 9f)).coerceIn(-150f, 150f)
                        val spawnZ = (wantedTargetPosition.z + kotlin.math.cos(behindAngle).toFloat() * (24f + index * 9f)).coerceIn(-150f, 150f)
                        TrafficVehicle(
                            id = "police_pursuit_$index",
                            kind = com.example.alter.engine.world.VehicleKind.POLICE_CRUISER,
                            axis = com.example.alter.engine.world.RoadAxis.NORTH_SOUTH,
                            laneCoord = spawnX,
                            direction = 1f,
                            position = Vec3(spawnX, terrainAt(spawnX, spawnZ) + 0.7f, spawnZ),
                            speed = 0f,
                            maxSpeed = 15f + nextWantedLevel * 1.4f,
                            isPursuitUnit = true
                        )
                    }
                    val nextWantedVehicles = nextVehicles.filterNot { it.isPursuitUnit } + activePursuitCars + pursuitCarsToAdd

                    val syncedPlayer = st.drivenVehicleId?.let { vid ->
                        val car = nextVehicles.firstOrNull { it.id == vid }
                        if (car != null) {
                            stepResult.player.copy(
                                position = car.position + Vec3(0f, 1.35f, 0f),
                                velocity = car.velocity,
                                yawDegrees = if (kotlin.math.abs(moveStickX) > 0.08f) car.yawDegrees else stepResult.player.yawDegrees
                            )
                        } else stepResult.player
                    } ?: stepResult.player

                    if (stepResult.fractureCount > 0) {
                        sfx.playFractureImpact()
                    }

                    val pPos = syncedPlayer.position
                    val updatedDiscoveries = st.discoveries.map { d ->
                        if (!d.discovered && (d.position - pPos).length() < 9f) d.copy(discovered = true) else d
                    }
                    val nearby = st.notes.filter { (it.position - pPos).length() < 16f }
                    val nearestRegion = st.regions.minByOrNull { r ->
                        val dx = r.centerX - pPos.x
                        val dz = r.centerZ - pPos.z
                        dx * dx + dz * dz
                    } ?: st.activeRegion

                    val cappedBodies = if (stepResult.bodies.size > 160) {
                        PhysicsEngine.enforceBodyCap(stepResult.bodies, st.constraints, 160)
                    } else {
                        stepResult.bodies
                    }

                    val nextTimeOfDay = if (st.autoDayNight && !env.isTimeFrozen) {
                        (st.timeOfDayHours + dt * 0.035f) % 24f
                    } else {
                        st.timeOfDayHours
                    }

                    _uiState.value = _uiState.value.copy(
                        physicsEnv = env,
                        bodies = cappedBodies,
                        player = syncedPlayer,
                        trafficLights = nextLights,
                        vehicles = nextWantedVehicles,
                        citizens = nextCitizens,
                        wantedHeat = nextWantedHeat,
                        wantedLevel = nextWantedLevel,
                        streamedChunks = chunks,
                        discoveries = updatedDiscoveries,
                        nearbyNotes = nearby,
                        activeRegion = nearestRegion,
                        timeOfDayHours = nextTimeOfDay
                    )

                    val activeJob = _uiState.value.activeCityJob
                    if (activeJob != null && (pPos - activeJob.destination).length() < 12f) {
                        val newBalance = _uiState.value.cashBalance + activeJob.reward
                        val completedJobs = _uiState.value.completedCityJobs + activeJob.id
                        _uiState.value = _uiState.value.copy(
                            activeCityJob = null,
                            cashBalance = newBalance,
                            completedCityJobs = completedJobs,
                            hudBannerMessage = "JOB COMPLETE: ${activeJob.title}. +${activeJob.reward} • Balance: $newBalance"
                        )
                        cityProgressPrefs.edit()
                            .putInt("cash_balance", newBalance)
                            .putString("completed_jobs", completedJobs.sorted().joinToString(","))
                            .apply()
                    }

                    val now = System.currentTimeMillis()
                    if (!isDriving && st.currentScreen == AppDestination.PLAY_WORLD && now - lastPortalTravelMs > 4500L) {
                        val hitPortal = PhysicsEngine.detectPortalContact(pPos, cappedBodies)
                        if (hitPortal != null) {
                            val targetWorld = _uiState.value.worlds.firstOrNull { it.id == hitPortal.portalTargetWorldId }
                            if (targetWorld != null && targetWorld.id != _uiState.value.activeWorld.id) {
                                lastPortalTravelMs = now
                                switchWorld(targetWorld, fromPortal = true)
                            }
                        }
                    }

                    if (now - lastAutosaveMs >= 6000L) {
                        lastAutosaveMs = now
                        persistActiveStateAsync()
                    }
                    if (now - lastCloudPeerSyncMs >= 1200L && boundUserId != null && cloudRepo != null) {
                        lastCloudPeerSyncMs = now
                        val badge = st.activeCards.firstOrNull()?.name
                        cloudRepo.publishPeerPresence(
                            uid = boundUserId,
                            worldId = st.activeWorld.id,
                            username = st.username,
                            pos = pPos,
                            yawDegrees = syncedPlayer.yawDegrees,
                            activeCardBadge = badge,
                            online = true
                        )
                    }
                    if (now - lastNetworkSyncMs > 120L && st.multiplayerState == MultiplayerConnectionState.CONNECTED && st.backendConfig.multiplayerWsUrl.isNotBlank()) {
                        lastNetworkSyncMs = now
                        wsClient.sendPlayerMove(pPos, syncedPlayer.yawDegrees)
                    }
                }
                delay(33L)
            }
        }
    }

    private fun captureOfficialWorldState(st: AlterUiState): SavedWorldState {
        val backup = st.officialWorldBackup
        return if (st.activeWhatIfExperiment != null && backup != null) {
            SavedWorldState(
                worldMeta = st.activeWorld,
                bodies = backup.bodies,
                terrainDeltas = backup.terrainDeltas,
                activeCardIds = backup.activeCardIds,
                player = st.player,
                discoveries = st.discoveries
            )
        } else {
            SavedWorldState(
                worldMeta = st.activeWorld,
                bodies = st.bodies,
                terrainDeltas = st.terrainDeltas,
                activeCardIds = st.activeCards.map { it.id },
                player = st.player,
                discoveries = st.discoveries
            )
        }
    }

    private fun buildUserPrefs(st: AlterUiState): PersistedUserPrefs = PersistedUserPrefs(
        activeWorldId = st.activeWorld.id,
        favoriteCardIds = st.favoriteCardIds,
        unlockedCardIds = st.unlockedCardIds,
        cameraMode = st.cameraMode,
        visualTheme = st.visualTheme,
        graphicsQuality = st.graphicsQuality,
        privacyMode = st.privacyMode,
        ageTier = st.ageTier,
        onboardingDone = st.onboardingDone,
        timeOfDayHours = st.timeOfDayHours,
        soundEnabled = st.soundEnabled,
        hapticsEnabled = st.hapticsEnabled,
        autoDayNight = st.autoDayNight
    )

    private fun persistActiveStateAsync() {
        val st = _uiState.value
        val snapshot = captureOfficialWorldState(st)
        savedWorldStates[snapshot.worldMeta.id] = snapshot
        val prefs = buildUserPrefs(st)
        viewModelScope.launch {
            repo.saveWorldState(snapshot)
            repo.saveUserPrefs(prefs)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWorldState(boundUserId, snapshot, repo)
                val privateCount = st.worlds.count { !it.isPrime && !it.isStarterTemplate }
                cloudRepo.syncUserProfiles(boundUserId, st.username, st.userEmail, prefs, privateCount)
            }
        }
    }

    fun saveStateOnBackground() {
        lastAutosaveMs = System.currentTimeMillis()
        persistActiveStateAsync()
    }

    suspend fun cleanupBeforeSignOut() {
        persistActiveStateAsync()
        cloudSessionJob?.cancel()
        cloudWorldObserverJob?.cancel()
        if (boundUserId != null && cloudRepo != null) {
            cloudRepo.markPeerOffline(boundUserId, _uiState.value.activeWorld.id)
        }
        wsClient.disconnect()
    }

    fun navigate(dest: AppDestination) {
        _uiState.value = _uiState.value.copy(
            currentScreen = dest,
            showRadialQuickMenu = false
        )
    }

    fun toggleRadialQuickMenu(show: Boolean? = null) {
        _uiState.value = _uiState.value.copy(
            showRadialQuickMenu = show ?: !_uiState.value.showRadialQuickMenu
        )
    }

    fun setMovementStick(x: Float, z: Float) {
        moveStickX = x.coerceIn(-1f, 1f)
        moveStickZ = z.coerceIn(-1f, 1f)
    }

    fun triggerJump() {
        val st = _uiState.value
        if (st.player.isGrounded && st.drivenVehicleId == null) {
            sfx.playJump()
        }
        pendingJump = true
    }

    fun selectBody(bodyId: String?) {
        if (bodyId != null && bodyId.startsWith("vehicle:")) {
            driveVehicleById(bodyId.removePrefix("vehicle:"))
            return
        }
        if (bodyId != null && bodyId.startsWith("citizen:")) {
            talkToNearbyNpc(bodyId.removePrefix("citizen:"))
            return
        }
        val body = bodyId?.let { id -> _uiState.value.bodies.firstOrNull { it.id == id } }
        _uiState.value = _uiState.value.copy(
            selectedBodyId = bodyId,
            hudBannerMessage = if (body != null) {
                "Selected ${body.label} • ${body.material.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}"
            } else {
                _uiState.value.hudBannerMessage
            }
        )
        if (body?.portalTargetWorldId != null) {
            val now = System.currentTimeMillis()
            if (now - lastPortalTravelMs < 2000L) {
                _uiState.value = _uiState.value.copy(hudBannerMessage = "Portal stabilizing — wait a moment...")
                return
            }
            val target = _uiState.value.worlds.firstOrNull { it.id == body.portalTargetWorldId }
            if (target != null && target.id != _uiState.value.activeWorld.id) {
                lastPortalTravelMs = now
                switchWorld(target, fromPortal = true)
            }
        }
    }

    fun toggleDriveNearbyVehicle() {
        val st = _uiState.value
        val activeId = st.drivenVehicleId
        if (activeId != null) {
            val car = st.vehicles.firstOrNull { it.id == activeId }
            val nextVehicles = st.vehicles.map { if (it.id == activeId) it.copy(isDrivenByPlayer = false) else it }
            val exitPos = (car?.position ?: st.player.position) + Vec3(2.4f, 0.3f, 0f)
            _uiState.value = st.copy(
                drivenVehicleId = null,
                vehicles = nextVehicles,
                player = st.player.copy(position = exitPos, velocity = Vec3()),
                hudBannerMessage = "Exited ${car?.kind?.displayName ?: "vehicle"}."
            )
            return
        }
        val pPos = st.player.position
        val nearest = st.vehicles.minByOrNull { (it.position - pPos).lengthSq() } ?: return
        if ((nearest.position - pPos).length() > 11.5f) {
            _uiState.value = st.copy(hudBannerMessage = "Walk closer to a vehicle to drive.")
            return
        }
        driveVehicleById(nearest.id)
    }

    fun repairDrivenVehicle() {
        val st = _uiState.value
        val vehicleId = st.drivenVehicleId
        if (vehicleId == null) {
            _uiState.value = st.copy(hudBannerMessage = "Enter a vehicle before requesting repairs.")
            return
        }
        val car = st.vehicles.firstOrNull { it.id == vehicleId } ?: return
        if (car.damage <= 0.01f) {
            _uiState.value = st.copy(hudBannerMessage = "This vehicle is already in good condition.")
            return
        }
        val repairCost = 250
        if (st.cashBalance < repairCost) {
            _uiState.value = st.copy(hudBannerMessage = "Repairs cost $repairCost. Earn more cash first.")
            return
        }
        val repairedVehicles = st.vehicles.map { vehicle ->
            if (vehicle.id == vehicleId) vehicle.copy(damage = 0f, collisionCooldownSeconds = 0f) else vehicle
        }
        val nextBalance = st.cashBalance - repairCost
        _uiState.value = st.copy(
            vehicles = repairedVehicles,
            cashBalance = nextBalance,
            hudBannerMessage = "Vehicle repaired. -$repairCost • Balance: $nextBalance"
        )
        cityProgressPrefs.edit().putInt("cash_balance", nextBalance).apply()
    }

    private fun driveVehicleById(vehicleId: String) {
        val st = _uiState.value
        val car = st.vehicles.firstOrNull { it.id == vehicleId } ?: return
        if (st.drivenVehicleId == vehicleId) {
            toggleDriveNearbyVehicle()
            return
        }
        if ((car.position - st.player.position).length() > 14f) {
            _uiState.value = st.copy(hudBannerMessage = "${car.kind.displayName} is too far away — move closer to enter.")
            return
        }
        val nextVehicles = st.vehicles.map { it.copy(isDrivenByPlayer = it.id == vehicleId) }
        sfx.playVehicleIgnition()
        _uiState.value = st.copy(
            drivenVehicleId = vehicleId,
            vehicles = nextVehicles,
            player = st.player.copy(position = car.position + Vec3(0f, 1.35f, 0f), yawDegrees = car.yawDegrees),
            hudBannerMessage = "Driving ${car.kind.displayName}. Steer and throttle with the movement pad."
        )
    }

    fun startCityDeliveryJob() {
        val st = _uiState.value
        if (st.activeCityJob != null) {
            _uiState.value = st.copy(hudBannerMessage = "Finish your current job before accepting another.")
            return
        }
        val jobs = listOf(
            CityJobState("harbor_delivery", "Harbor Delivery", "Harbor Terminal", Vec3(126f, 1f, -54f), 350),
            CityJobState("stadium_supply", "Stadium Supply Run", "Aether Stadium", Vec3(-126f, 1f, 54f), 450),
            CityJobState("university_express", "University Express", "University Heights", Vec3(90f, 1f, 90f), 300),
            CityJobState("city_hall_documents", "Civic Documents", "Aether City Hall", Vec3(126f, 1f, 18f), 400),
            CityJobState("old_quarter_parcel", "Old Quarter Parcel", "Old Quarter", Vec3(-90f, 1f, -90f), 325),
            CityJobState("neon_mile_pickup", "Night Shift Pickup", "Neon Mile", Vec3(54f, 1f, 54f), 375)
        )
        val next = jobs.firstOrNull { it.id !in st.completedCityJobs } ?: jobs.first()
        _uiState.value = st.copy(
            activeCityJob = next,
            hudBannerMessage = "JOB STARTED: ${next.title}. Reach ${next.destinationName} to collect ${next.reward}."
        )
    }

    fun talkToNearbyNpc(citizenId: String? = null) {
        val st = _uiState.value
        val target = if (citizenId != null) {
            st.citizens.firstOrNull { it.id == citizenId }
        } else {
            st.citizens.minByOrNull { (it.position - st.player.position).lengthSq() }
        } ?: return
        if ((target.position - st.player.position).length() > 14f) {
            _uiState.value = st.copy(hudBannerMessage = "Move closer to ${target.name} to converse.")
            return
        }
        val line = target.contextualDialogue(st.physicsEnv)
        _uiState.value = st.copy(
            activeNpcDialogue = NpcDialogue(target.name, target.role.label, line),
            hudBannerMessage = "${target.name}: \"$line\""
        )
    }

    fun dismissNpcDialogue() {
        _uiState.value = _uiState.value.copy(activeNpcDialogue = null)
    }

    fun toggleGrabTool() {
        val next = !_uiState.value.isGrabToolActive
        _uiState.value = _uiState.value.copy(
            isGrabToolActive = next,
            hudBannerMessage = if (next) "Gravity Beam active: drag any object to fling it." else "Camera Orbit mode active."
        )
    }

    fun applyImpulseToBody(bodyId: String, impulse: Vec3) {
        val nextBodies = _uiState.value.bodies.map { b ->
            if (b.id == bodyId && !b.isStatic) {
                b.copy(velocity = b.velocity + impulse, isSleeping = false)
            } else b
        }
        _uiState.value = _uiState.value.copy(bodies = nextBodies)
    }

    fun triggerRadialPulseBlast() {
        val st = _uiState.value
        val origin = st.player.position
        val nextBodies = st.bodies.map { b ->
            if (b.isStatic) b
            else {
                val delta = b.position - origin
                val dist = delta.length().coerceAtLeast(1.2f)
                if (dist < 28f) {
                    val push = delta.normalized() * (18f / (0.6f + dist * 0.14f)) + Vec3(0f, 7.5f, 0f)
                    b.copy(velocity = b.velocity + push, isSleeping = false)
                } else b
            }
        }
        val nextVehicles = st.vehicles.map { v ->
            val delta = v.position - origin
            val dist = delta.length().coerceAtLeast(1.5f)
            if (dist < 28f && !v.isDrivenByPlayer) {
                val push = delta.normalized() * (14f / (0.8f + dist * 0.15f)) + Vec3(0f, 6.5f, 0f)
                v.copy(velocity = v.velocity + push)
            } else v
        }
        val nextCitizens = st.citizens.map { c ->
            val delta = c.position - origin
            val dist = delta.length().coerceAtLeast(1.5f)
            if (dist < 22f) {
                val push = delta.normalized() * (8f / (0.8f + dist * 0.2f)) + Vec3(0f, 5.2f, 0f)
                c.copy(velocity = c.velocity + push)
            } else c
        }
        sfx.playPulseShockwave()
        _uiState.value = st.copy(
            bodies = nextBodies,
            vehicles = nextVehicles,
            citizens = nextCitizens,
            lastShockwaveTimeMs = System.currentTimeMillis(),
            hudBannerMessage = "Kinetic pulse discharged."
        )
    }

    fun deselectBody() {
        _uiState.value = _uiState.value.copy(selectedBodyId = null)
    }

    fun impulseSelectedBodyUp() {
        val st = _uiState.value
        val id = st.selectedBodyId ?: return
        val target = st.bodies.firstOrNull { it.id == id } ?: return
        if (target.isStatic) {
            _uiState.value = st.copy(hudBannerMessage = "${target.label} is anchored — unfreeze it first.")
            return
        }
        sfx.playJump()
        applyImpulseToBody(id, Vec3(0f, 14f, 0f))
        _uiState.value = _uiState.value.copy(hudBannerMessage = "Launched ${target.label} skyward.")
    }

    fun toggleSelectedBodyStatic() {
        val st = _uiState.value
        val id = st.selectedBodyId ?: return
        val target = st.bodies.firstOrNull { it.id == id } ?: return
        if (target.creatorId == "system" || target.shape == BodyShape.PORTAL) {
            _uiState.value = st.copy(hudBannerMessage = "${target.label} is a protected landmark.")
            return
        }
        pushUndo(st.bodies)
        val nextStatic = !target.isStatic
        val nextBodies = st.bodies.map { b ->
            if (b.id == id) b.copy(isStatic = nextStatic, velocity = Vec3(), isSleeping = nextStatic) else b
        }
        sfx.playBuildPlace()
        _uiState.value = st.copy(
            bodies = nextBodies,
            hudBannerMessage = if (nextStatic) "Anchored ${target.label} in place" else "Released ${target.label} into active physics"
        )
        persistActiveStateAsync()
    }

    fun deleteSelectedBody() {
        val st = _uiState.value
        val id = st.selectedBodyId ?: return
        val target = st.bodies.firstOrNull { it.id == id } ?: return
        if (target.creatorId == "system" || target.shape == BodyShape.PORTAL) {
            _uiState.value = st.copy(hudBannerMessage = "${target.label} is a core landmark.")
            return
        }
        pushUndo(st.bodies)
        sfx.playFractureImpact()
        _uiState.value = st.copy(
            bodies = st.bodies.filterNot { it.id == id },
            selectedBodyId = null,
            hudBannerMessage = "Removed ${target.label}"
        )
        persistActiveStateAsync()
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float) {
        val p = _uiState.value.player
        _uiState.value = _uiState.value.copy(
            player = p.copy(
                yawDegrees = (p.yawDegrees + deltaYaw) % 360f,
                pitchDegrees = (p.pitchDegrees + deltaPitch).coerceIn(-65f, 45f)
            )
        )
    }

    fun cycleCameraMode() {
        val modes = CameraMode.entries
        val next = modes[(_uiState.value.cameraMode.ordinal + 1) % modes.size]
        _uiState.value = _uiState.value.copy(
            cameraMode = next,
            hudBannerMessage = "Perspective: ${next.displayName}"
        )
    }

    fun setCameraMode(mode: CameraMode) {
        _uiState.value = _uiState.value.copy(cameraMode = mode)
        persistActiveStateAsync()
    }

    fun setVisualTheme(theme: VisualThemeMode) {
        _uiState.value = _uiState.value.copy(
            visualTheme = theme,
            hudBannerMessage = "Visual style: ${theme.displayName}"
        )
        persistActiveStateAsync()
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        _uiState.value = _uiState.value.copy(graphicsQuality = quality)
        persistActiveStateAsync()
    }

    fun setTimeOfDay(hours: Float) {
        val clamped = if (hours.isFinite()) hours.coerceIn(0f, 24f) else 10.5f
        _uiState.value = _uiState.value.copy(timeOfDayHours = clamped)
        persistActiveStateAsync()
    }

    fun setSoundEnabled(enabled: Boolean) {
        sfx.soundEnabled = enabled
        _uiState.value = _uiState.value.copy(soundEnabled = enabled)
        if (enabled) sfx.playBuildPlace()
        persistActiveStateAsync()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        sfx.hapticsEnabled = enabled
        _uiState.value = _uiState.value.copy(hapticsEnabled = enabled)
        if (enabled) sfx.playBuildPlace()
        persistActiveStateAsync()
    }

    fun setAutoDayNight(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoDayNight = enabled)
        persistActiveStateAsync()
    }

    fun completeOnboarding() {
        _uiState.value = _uiState.value.copy(onboardingDone = true)
        persistActiveStateAsync()
    }

    fun toggleCardQuickDrawer(show: Boolean? = null) {
        _uiState.value = _uiState.value.copy(showCardQuickDrawer = show ?: !_uiState.value.showCardQuickDrawer)
    }

    fun updateCardFilters(
        query: String? = null,
        category: CardCategory? = null,
        rarity: CardRarity? = null,
        clearCategory: Boolean = false,
        clearRarity: Boolean = false
    ) {
        _uiState.value = _uiState.value.copy(
            cardSearchQuery = query ?: _uiState.value.cardSearchQuery,
            selectedCardFilterCategory = if (clearCategory) null else (category ?: _uiState.value.selectedCardFilterCategory),
            selectedCardFilterRarity = if (clearRarity) null else (rarity ?: _uiState.value.selectedCardFilterRarity)
        )
    }

    fun toggleFavoriteCard(cardId: String) {
        val cur = _uiState.value.favoriteCardIds
        _uiState.value = _uiState.value.copy(
            favoriteCardIds = if (cardId in cur) cur - cardId else cur + cardId
        )
        persistActiveStateAsync()
    }

    fun activateRealityCard(card: RealityCard) {
        val st = _uiState.value
        if (st.activeRegion.isProtected && st.activeWhatIfExperiment == null && st.activeRegion.ownerId != st.username) {
            _uiState.value = st.copy(hudBannerMessage = "Protected region (${st.activeRegion.name}): Enter What-If Lab to alter rules here.")
            return
        }

        val check = CardCombinationEngine.checkCompatibility(card, st.activeCards)
        if (!check.isCompatible) {
            _uiState.value = st.copy(hudBannerMessage = "Cannot equip ${card.name} alongside conflicting active rules.")
            return
        }

        val filteredActive = st.activeCards.filterNot {
            it.conflictGroup == card.conflictGroup && card.stacking.name == "REPLACE"
        }
        val nextActive = filteredActive + card
        val execOut = CardEffectExecutor.applyImmediateCardAction(card, st.bodies, st.player.position, st.username)
        val cappedBodies = PhysicsEngine.enforceBodyCap(execOut.bodies, st.constraints, 160)
        val compiledEnv = CardEffectExecutor.compileEnvironment(nextActive, st.activeWorld.baseGravityY, st.player.position)

        sfx.playCardActivate(isSynergy = nextActive.size >= 2)
        _uiState.value = st.copy(
            activeCards = nextActive,
            bodies = cappedBodies,
            physicsEnv = compiledEnv,
            unlockedCardIds = st.unlockedCardIds + card.id,
            hudBannerMessage = "Activated ${card.name}"
        )
        persistActiveStateAsync()

        if (st.activeWhatIfExperiment == null) {
            recordWorldEvent("CARD_ACTIVATED", "Activated ${card.name} (${card.category.displayName})")
            wsClient.sendWorldMutation("card_activate", card.id, card.scope.name.lowercase(), card.durationSeconds)
            viewModelScope.launch {
                delay(card.durationSeconds.coerceAtLeast(1) * 1000L)
                deactivateRealityCard(card.id)
            }
        }
    }

    private fun applyRemoteRealityCard(cardId: String, actorName: String) {
        val card = RealityCardCatalog.getById(cardId) ?: return
        val st = _uiState.value
        if (st.activeCards.any { it.id == cardId }) return
        val check = CardCombinationEngine.checkCompatibility(card, st.activeCards)
        if (!check.isCompatible) {
            _uiState.value = st.copy(hudBannerMessage = "$actorName altered reality with ${card.name}, but it conflicts with your active laws.")
            return
        }
        val filtered = st.activeCards.filterNot {
            it.conflictGroup == card.conflictGroup && card.stacking.name == "REPLACE"
        }
        val nextCards = filtered + card
        val output = CardEffectExecutor.applyImmediateCardAction(card, st.bodies, st.player.position, actorName)
        val nextBodies = PhysicsEngine.enforceBodyCap(output.bodies, st.constraints, 160)
        val environment = CardEffectExecutor.compileEnvironment(nextCards, st.activeWorld.baseGravityY, st.player.position)
        _uiState.value = st.copy(
            activeCards = nextCards,
            bodies = nextBodies,
            physicsEnv = environment,
            hudBannerMessage = "REALITY ALTERED BY $actorName • ${card.name}"
        )
        sfx.playCardActivate(isSynergy = nextCards.size >= 2)
        persistActiveStateAsync()
    }

    private fun removeRemoteRealityCard(cardId: String, actorName: String) {
        val st = _uiState.value
        if (st.activeCards.none { it.id == cardId }) return
        val nextCards = st.activeCards.filterNot { it.id == cardId }
        val environment = CardEffectExecutor.compileEnvironment(nextCards, st.activeWorld.baseGravityY, st.player.position)
        _uiState.value = st.copy(
            activeCards = nextCards,
            physicsEnv = environment,
            hudBannerMessage = "$actorName restored a world law."
        )
        persistActiveStateAsync()
    }

    fun deactivateRealityCard(cardId: String) {
        val st = _uiState.value
        val removed = st.activeCards.firstOrNull { it.id == cardId } ?: return
        val next = st.activeCards.filterNot { it.id == cardId }
        val env = CardEffectExecutor.compileEnvironment(next, st.activeWorld.baseGravityY, st.player.position)
        _uiState.value = st.copy(
            activeCards = next,
            physicsEnv = env,
            hudBannerMessage = "Deactivated ${removed.name}"
        )
        if (st.activeWhatIfExperiment == null) {
            wsClient.sendWorldMutation("card_deactivate", cardId, removed.scope.name.lowercase(), 1)
            recordWorldEvent("CARD_DEACTIVATED", "Deactivated ${removed.name}")
        }
        persistActiveStateAsync()
    }

    fun clearAllActiveCards() {
        val st = _uiState.value
        val env = CardEffectExecutor.compileEnvironment(emptyList(), st.activeWorld.baseGravityY, st.player.position)
        _uiState.value = st.copy(
            activeCards = emptyList(),
            physicsEnv = env,
            hudBannerMessage = "Restored baseline world laws"
        )
        if (st.activeWhatIfExperiment == null) {
            st.activeCards.forEach { card ->
                wsClient.sendWorldMutation("card_deactivate", card.id, card.scope.name.lowercase(), 1)
                recordWorldEvent("CARD_DEACTIVATED", "Restored baseline by deactivating ${card.name}")
            }
        }
        persistActiveStateAsync()
    }

    fun combineAndSaveCards(cards: List<RealityCard>, name: String): String {
        val combo = CardCombinationEngine.combineCards(cards, name)
            ?: return "Select multiple compatible cards to fuse a deck synergy."
        viewModelScope.launch { repo.saveCombination(combo) }
        _uiState.value = _uiState.value.copy(hudBannerMessage = "Saved combination: ${combo.name}")
        return "Saved combination '${combo.name}': ${combo.summary}"
    }

    fun activateSavedCombination(combo: CardCombination) {
        clearAllActiveCards()
        combo.cardIds.mapNotNull { RealityCardCatalog.getById(it) }.forEach { activateRealityCard(it) }
    }

    // --- BUILDING & WORLD EXPANSION EDITOR ---

    fun selectBuildBrush(shape: BodyShape? = null, material: MaterialKind? = null, toggleGrid: Boolean? = null) {
        _uiState.value = _uiState.value.copy(
            selectedBuildShape = shape ?: _uiState.value.selectedBuildShape,
            selectedBuildMaterial = material ?: _uiState.value.selectedBuildMaterial,
            editorGridSnap = toggleGrid ?: _uiState.value.editorGridSnap
        )
    }

    fun placeStructureInWorld(isStatic: Boolean = false) {
        val st = _uiState.value
        if (st.activeRegion.isProtected && st.activeWhatIfExperiment == null && st.activeRegion.ownerId != st.username) {
            _uiState.value = st.copy(hudBannerMessage = "Protected region: only region stewards can build here.")
            return
        }
        val yawRad = Math.toRadians(st.player.yawDegrees.toDouble())
        var tx = st.player.position.x + kotlin.math.sin(yawRad).toFloat() * 4.5f
        var tz = st.player.position.z + kotlin.math.cos(yawRad).toFloat() * 4.5f
        if (st.editorGridSnap) {
            tx = (tx / 2f).roundToInt() * 2f
            tz = (tz / 2f).roundToInt() * 2f
        }
        val ty = WorldGenerator.sampleTerrainHeight(st.activeWorld.seed, tx, tz, st.terrainDeltas) + 1.4f
        val newBody = st.copiedBodyTemplate?.copy(
            id = "build_${System.nanoTime()}",
            position = Vec3(tx, ty, tz),
            velocity = Vec3(),
            isStatic = isStatic,
            creatorId = st.username
        ) ?: PhysicsBody(
            id = "build_${System.nanoTime()}",
            label = "${st.selectedBuildMaterial.name.lowercase()} ${st.selectedBuildShape.name.lowercase()}",
            shape = st.selectedBuildShape,
            material = st.selectedBuildMaterial,
            position = Vec3(tx, ty, tz),
            size = when (st.selectedBuildShape) {
                BodyShape.BRIDGE -> Vec3(4.5f, 0.6f, 2.2f)
                BodyShape.PILLAR -> Vec3(1.2f, 4.0f, 1.2f)
                BodyShape.PORTAL -> Vec3(3.0f, 4.4f, 0.8f)
                else -> Vec3(1.6f, 1.6f, 1.6f)
            },
            isStatic = isStatic,
            isBreakable = st.selectedBuildMaterial == MaterialKind.ICE_GLASS || st.selectedBuildMaterial == MaterialKind.AETHER_CRYSTAL,
            glowColorHex = st.selectedBuildMaterial.colorHex,
            creatorId = st.username,
            regionId = st.activeRegion.id,
            portalTargetWorldId = if (st.selectedBuildShape == BodyShape.PORTAL) "planet_solaris" else null
        )

        pushUndo(st.bodies)
        sfx.playBuildPlace()
        val cappedBodies = PhysicsEngine.enforceBodyCap(st.bodies + newBody, st.constraints, 160)
        _uiState.value = st.copy(
            bodies = cappedBodies,
            hudBannerMessage = "Built ${newBody.label} in ${st.activeRegion.name}"
        )
        if (st.activeWhatIfExperiment == null) {
            recordWorldEvent("STRUCTURE_BUILT", "Placed ${newBody.label}")
            wsClient.sendWorldMutation("build", newBody.label)
            persistActiveStateAsync()
        }
    }

    fun copyLastBuiltObject() {
        val last = _uiState.value.bodies.lastOrNull() ?: return
        _uiState.value = _uiState.value.copy(
            copiedBodyTemplate = last,
            hudBannerMessage = "Copied ${last.label} to builder palette"
        )
    }

    fun sculptTerrainAtPlayer(deltaHeight: Float) {
        val st = _uiState.value
        if (st.activeRegion.isProtected && st.activeWhatIfExperiment == null) {
            _uiState.value = st.copy(hudBannerMessage = "Terrain sculpting blocked in protected region.")
            return
        }
        val d = TerrainDelta(st.player.position.x.roundToInt(), st.player.position.z.roundToInt(), deltaHeight)
        _uiState.value = st.copy(
            terrainDeltas = st.terrainDeltas + d,
            hudBannerMessage = if (deltaHeight > 0f) "Raised terrain elevation" else "Lowered terrain elevation"
        )
        if (st.activeWhatIfExperiment == null) {
            recordWorldEvent("TERRAIN_SCULPT", if (deltaHeight > 0f) "Raised terrain crest" else "Carved terrain basin")
        }
    }

    private fun pushUndo(bodies: List<PhysicsBody>) {
        if (undoStack.size >= 25) undoStack.removeFirst()
        undoStack.addLast(bodies)
        redoStack.clear()
    }

    fun undoBuild() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.bodies)
        _uiState.value = _uiState.value.copy(bodies = prev, hudBannerMessage = "Undid build change")
    }

    fun redoBuild() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.bodies)
        _uiState.value = _uiState.value.copy(bodies = next, hudBannerMessage = "Redid build change")
    }

    // --- SNAPSHOTS, ROLLBACK & WORLD SWITCHING ---

    fun saveWorldSnapshot(label: String) {
        val st = _uiState.value
        val snap = WorldSnapshotRecord(
            id = "snap_${System.currentTimeMillis()}",
            worldId = st.activeWorld.id,
            label = label.ifBlank { "World Checkpoint" },
            bodies = st.bodies,
            activeCardIds = st.activeCards.map { it.id },
            terrainDeltas = st.terrainDeltas
        )
        viewModelScope.launch {
            repo.saveSnapshot(snap)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveSnapshot(boundUserId, snap, repo)
            }
        }
        recordWorldEvent("SNAPSHOT_SAVED", "Saved world snapshot: ${snap.label}", snap.id)
        _uiState.value = st.copy(hudBannerMessage = "Saved snapshot '${snap.label}'")
    }

    fun rollbackToSnapshot(snapshot: WorldSnapshotRecord) {
        val cards = snapshot.activeCardIds.mapNotNull { RealityCardCatalog.getById(it) }
        val env = CardEffectExecutor.compileEnvironment(cards, _uiState.value.activeWorld.baseGravityY, _uiState.value.player.position)
        _uiState.value = _uiState.value.copy(
            bodies = snapshot.bodies,
            activeCards = cards,
            terrainDeltas = snapshot.terrainDeltas,
            physicsEnv = env,
            hudBannerMessage = "Recovered world to '${snapshot.label}'"
        )
        recordWorldEvent("ROLLBACK", "Rolled back world to ${snapshot.label}", snapshot.id)
    }

    private fun recordWorldEvent(type: String, summary: String, snapshotId: String? = null) {
        val st = _uiState.value
        val ev = WorldEventRecord(
            id = "ev_${System.nanoTime()}",
            worldId = st.activeWorld.id,
            regionId = st.activeRegion.id,
            actorName = st.username,
            eventType = type,
            summary = summary,
            previousSnapshotId = snapshotId
        )
        viewModelScope.launch { repo.saveEvent(ev) }
    }

    private fun defaultWorldStateFor(world: WorldMeta): SavedWorldState {
        if (world.id == "prime_alpha") {
            return SavedWorldState(
                worldMeta = world,
                bodies = SeedWorldData.initialBodies(),
                terrainDeltas = emptyList(),
                activeCardIds = emptyList(),
                player = PlayerAvatarPhysics(position = Vec3(-6.2f, 1.2f, -10.0f), yawDegrees = 28f, pitchDegrees = -10f),
                discoveries = SeedWorldData.initialDiscoveries
            )
        }
        val returnWorldId = world.portalLinkedWorldId ?: "prime_alpha"
        val starterBodies = listOf(
            PhysicsBody(
                id = "portal_return_${world.id}",
                label = "Return Portal Gate",
                shape = BodyShape.PORTAL,
                material = MaterialKind.AETHER_CRYSTAL,
                position = Vec3(-10.5f, 2.5f, -14f),
                size = Vec3(3.2f, 4.6f, 0.8f),
                isStatic = true,
                glowColorHex = 0xFF00F0FF,
                portalTargetWorldId = returnWorldId
            ),
            PhysicsBody(
                id = "planet_beacon_${world.id}",
                label = "${world.name} Beacon",
                shape = BodyShape.MONOLITH,
                material = MaterialKind.SOLAR_GOLD,
                position = Vec3(8f, 3.2f, 6f),
                size = Vec3(1.8f, 6.0f, 1.8f),
                isStatic = true,
                glowColorHex = 0xFFFFB800
            ),
            PhysicsBody(
                id = "planet_cube_${world.id}",
                label = "Orbital Test Cube",
                shape = BodyShape.CUBE,
                material = MaterialKind.RUBBER_ELASTOMER,
                position = Vec3(4.5f, 3.0f, 4.5f),
                size = Vec3(1.6f, 1.6f, 1.6f),
                mass = 1.4f
            )
        )
        return SavedWorldState(
            worldMeta = world,
            bodies = starterBodies,
            terrainDeltas = emptyList(),
            activeCardIds = emptyList(),
            player = PlayerAvatarPhysics(position = Vec3(-4.0f, 1.4f, -7.5f), yawDegrees = 24f, pitchDegrees = -10f),
            discoveries = emptyList()
        )
    }

    fun switchWorld(world: WorldMeta, fromPortal: Boolean = false) {
        val st = _uiState.value
        val previousSnapshot = captureOfficialWorldState(st)
        savedWorldStates[previousSnapshot.worldMeta.id] = previousSnapshot
        viewModelScope.launch {
            repo.saveWorldState(previousSnapshot)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWorldState(boundUserId, previousSnapshot, repo)
                if (previousSnapshot.worldMeta.id != world.id) {
                    cloudRepo.markPeerOffline(boundUserId, previousSnapshot.worldMeta.id)
                }
            }
        }

        if (world.id == st.activeWorld.id && st.activeWhatIfExperiment == null) {
            _uiState.value = st.copy(hudBannerMessage = "Resumed ${world.name}")
            persistActiveStateAsync()
            return
        }

        observeWorldStreams(world.id)
        if (boundUserId != null && cloudRepo != null) {
            observeCloudWorldStreams(boundUserId, world.id)
        }
        val restored = savedWorldStates[world.id] ?: defaultWorldStateFor(world)
        val restoredCards = restored.activeCardIds.mapNotNull { RealityCardCatalog.getById(it) }
        var spawnPlayer = restored.player
        if (fromPortal && PhysicsEngine.detectPortalContact(spawnPlayer.position, restored.bodies) != null) {
            spawnPlayer = spawnPlayer.copy(position = Vec3(-4.0f, 1.4f, -7.5f), velocity = Vec3())
        }
        val env = CardEffectExecutor.compileEnvironment(restoredCards, world.baseGravityY, spawnPlayer.position)

        if (fromPortal) {
            sfx.playPortalTravel()
        }
        _uiState.value = st.copy(
            activeWorld = world,
            activeWhatIfExperiment = null,
            officialWorldBackup = null,
            drivenVehicleId = null,
            activeNpcDialogue = null,
            selectedBodyId = null,
            bodies = PhysicsEngine.enforceBodyCap(restored.bodies, st.constraints, 160),
            terrainDeltas = restored.terrainDeltas,
            activeCards = restoredCards,
            physicsEnv = env,
            discoveries = restored.discoveries,
            trafficLights = if (world.isPrime) st.trafficLights else emptyList(),
            vehicles = if (world.isPrime) st.vehicles else emptyList(),
            citizens = if (world.isPrime) st.citizens else emptyList(),
            player = spawnPlayer,
            hudBannerMessage = if (fromPortal) "Portal transit to ${world.name}" else "Entered ${world.name}"
        )
        persistActiveStateAsync()

        if (st.backendConfig.multiplayerWsUrl.isNotBlank() && st.isSignedIn) {
            viewModelScope.launch {
                val token = vault.getSessionToken()
                wsClient.connect(_uiState.value.backendConfig.multiplayerWsUrl, token, world.id, _uiState.value.username)
            }
        }
    }

    fun createPrivatePlanet(name: String, gravityY: Float): String {
        val st = _uiState.value
        val currentPrivateCount = st.worlds.count { !it.isPrime && !it.isStarterTemplate && it.visibility == "private" }
        if (!EntitlementEnforcer.canCreatePrivateWorld(st.activePlan, currentPrivateCount)) {
            return "Personal planet slot used for ${st.activePlan.displayName}. Upgrade your Google Play plan to unlock more worlds."
        }
        val cleanName = name.trim().ifEmpty { "Personal Sanctuary" }
        val newWorld = WorldMeta(
            id = "planet_${System.currentTimeMillis()}",
            name = cleanName,
            isPrime = false,
            ownerName = st.username,
            visibility = "private",
            seed = (System.currentTimeMillis() % 900000L) + 10000L,
            description = "Personal planet created by ${st.username}",
            baseGravityY = gravityY.coerceIn(-20f, -1f),
            portalLinkedWorldId = "prime_alpha",
            isStarterTemplate = false
        )
        val initialPlanetState = defaultWorldStateFor(newWorld)
        savedWorldStates[newWorld.id] = initialPlanetState
        viewModelScope.launch {
            repo.saveWorldState(initialPlanetState)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWorldDirectoryEntry(boundUserId, newWorld)
                cloudRepo.saveWorldState(boundUserId, initialPlanetState, repo)
            }
        }
        _uiState.value = st.copy(worlds = st.worlds + newWorld)
        switchWorld(newWorld)
        return "Created $cleanName!"
    }

    // --- WHAT-IF EXPERIMENTATION LAB ---

    fun launchWhatIfClone(title: String, hypothesis: String): String {
        val st = _uiState.value
        if (!EntitlementEnforcer.canSaveExperiment(st.activePlan, st.experiments.size)) {
            return "Saved What-If capacity reached on ${st.activePlan.displayName}."
        }
        val backup = WorldSnapshotRecord(
            id = "official_backup_${System.currentTimeMillis()}",
            worldId = st.activeWorld.id,
            label = "Official Pre-Experiment State",
            bodies = st.bodies,
            activeCardIds = st.activeCards.map { it.id },
            terrainDeltas = st.terrainDeltas
        )
        val exp = WhatIfExperiment(
            id = "exp_${System.currentTimeMillis()}",
            title = title.trim().ifEmpty { "What-If Simulation Branch" },
            hypothesis = hypothesis.trim().ifEmpty { "Testing altered physical constants in isolation." },
            sourceWorldId = st.activeWorld.id,
            sourceRegionId = st.activeRegion.id,
            branchName = "branch-${System.currentTimeMillis()}",
            visibility = "private",
            bodies = st.bodies,
            activeCardIds = st.activeCards.map { it.id },
            baselineBodyCount = st.bodies.size,
            baselineGravityY = st.physicsEnv.gravity.y
        )
        viewModelScope.launch {
            repo.saveExperiment(exp)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWhatIfExperiment(boundUserId, exp, repo)
            }
        }
        _uiState.value = st.copy(
            activeWhatIfExperiment = exp,
            officialWorldBackup = backup,
            currentScreen = AppDestination.PLAY_WORLD,
            hudBannerMessage = "What-If Isolation active: '${exp.title}' will not alter shared worlds."
        )
        return "Cloned ${st.activeRegion.name} into isolated What-If simulation."
    }

    fun loadExistingWhatIf(exp: WhatIfExperiment) {
        val st = _uiState.value
        val backup = st.officialWorldBackup ?: WorldSnapshotRecord(
            id = "official_backup_${System.currentTimeMillis()}",
            worldId = st.activeWorld.id,
            label = "Official Pre-Experiment State",
            bodies = st.bodies,
            activeCardIds = st.activeCards.map { it.id },
            terrainDeltas = st.terrainDeltas
        )
        val cards = exp.activeCardIds.mapNotNull { RealityCardCatalog.getById(it) }
        val env = CardEffectExecutor.compileEnvironment(cards, st.activeWorld.baseGravityY, st.player.position)
        _uiState.value = st.copy(
            activeWhatIfExperiment = exp,
            officialWorldBackup = backup,
            bodies = exp.bodies,
            activeCards = cards,
            physicsEnv = env,
            currentScreen = AppDestination.PLAY_WORLD,
            hudBannerMessage = "Loaded What-If branch '${exp.title}'"
        )
    }

    fun saveActiveWhatIfBranch(isPublic: Boolean) {
        val st = _uiState.value
        val exp = st.activeWhatIfExperiment ?: return
        val updated = exp.copy(
            bodies = st.bodies,
            activeCardIds = st.activeCards.map { it.id },
            visibility = if (isPublic) "public" else "private"
        )
        viewModelScope.launch {
            repo.saveExperiment(updated)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWhatIfExperiment(boundUserId, updated, repo)
            }
        }
        _uiState.value = st.copy(
            activeWhatIfExperiment = updated,
            hudBannerMessage = "Saved What-If branch (${updated.visibility}) cleanly."
        )
    }

    fun exitWhatIfDiscardAndRestoreOfficial() {
        val st = _uiState.value
        val backup = st.officialWorldBackup
        if (backup != null) {
            val cards = backup.activeCardIds.mapNotNull { RealityCardCatalog.getById(it) }
            val env = CardEffectExecutor.compileEnvironment(cards, st.activeWorld.baseGravityY, st.player.position)
            _uiState.value = st.copy(
                activeWhatIfExperiment = null,
                officialWorldBackup = null,
                bodies = backup.bodies,
                activeCards = cards,
                terrainDeltas = backup.terrainDeltas,
                physicsEnv = env,
                hudBannerMessage = "Exited What-If Lab — official shared world restored intact."
            )
        } else {
            _uiState.value = st.copy(activeWhatIfExperiment = null)
        }
    }

    fun submitProposal(title: String, type: String, description: String) {
        val st = _uiState.value
        val cleanTitle = title.trim().ifEmpty { "Community Region Expansion" }
        val cleanDesc = description.trim().ifEmpty { "Submitted from verified What-If simulation." }
        if (boundUserId != null && cloudRepo != null) {
            viewModelScope.launch {
                val res = cloudRepo.submitProposal(
                    uid = boundUserId,
                    worldId = st.activeWorld.id,
                    authorName = st.username,
                    regionName = st.activeRegion.name,
                    title = cleanTitle,
                    proposalType = type,
                    description = cleanDesc
                )
                _uiState.value = _uiState.value.copy(
                    hudBannerMessage = if (res.isSuccess) {
                        "Submitted proposal '$cleanTitle' for community voting."
                    } else {
                        "Proposal could not be published right now."
                    }
                )
            }
        } else {
            val prop = WorldProposal(
                id = "prop_${System.currentTimeMillis()}",
                title = cleanTitle,
                proposalType = type,
                authorName = st.username,
                regionName = st.activeRegion.name,
                description = cleanDesc,
                votesUp = 1,
                votesDown = 0,
                status = "pending"
            )
            _uiState.value = st.copy(
                proposals = listOf(prop) + st.proposals,
                hudBannerMessage = "Submitted proposal '${prop.title}'."
            )
        }
    }

    fun voteOnProposal(proposalId: String, up: Boolean) {
        val st = _uiState.value
        val target = st.proposals.firstOrNull { it.id == proposalId } ?: return
        if (boundUserId != null && cloudRepo != null) {
            viewModelScope.launch {
                val res = cloudRepo.castAtomicProposalVote(boundUserId, st.activeWorld.id, target, up)
                if (res.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        hudBannerMessage = "Your vote has already been recorded for this proposal."
                    )
                }
            }
        } else {
            val updated = st.proposals.map { p ->
                if (p.id == proposalId) {
                    if (up) p.copy(votesUp = p.votesUp + 1) else p.copy(votesDown = p.votesDown + 1)
                } else p
            }
            _uiState.value = st.copy(proposals = updated)
        }
    }

    // --- NOTES & DISCOVERIES ---

    fun leaveWorldNote(title: String, body: String, targetType: String, isChallenge: Boolean): String {
        val now = System.currentTimeMillis()
        if (now - lastNoteSpamMs < 4000L) {
            return "Please wait briefly before posting another note."
        }
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length < 3 || cleanBody.length < 5) {
            return "Enter a note title and a short description first."
        }
        lastNoteSpamMs = now
        val st = _uiState.value
        val note = WorldNote(
            id = "note_$now",
            worldId = st.activeWorld.id,
            targetType = targetType,
            targetId = st.activeRegion.id,
            authorName = st.username,
            title = cleanTitle.take(64),
            body = cleanBody.take(500),
            position = st.player.position,
            isChallenge = isChallenge
        )
        viewModelScope.launch {
            repo.saveNote(note)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.saveWorldNote(boundUserId, note)
            }
        }
        recordWorldEvent("NOTE_LEFT", "Pinned '${note.title}' in ${st.activeRegion.name}")
        return "Published note in ${st.activeRegion.name} for fellow explorers."
    }

    fun toggleNoteBookmark(noteId: String) {
        val st = _uiState.value
        val target = st.notes.firstOrNull { it.id == noteId } ?: return
        viewModelScope.launch { repo.saveNote(target.copy(isBookmarked = !target.isBookmarked)) }
    }

    // --- ADVANCED WEBSOCKET BRIDGE, BYO AI & GOOGLE PLAY BILLING ---

    fun saveBackendSettings(supabaseUrl: String, anonKey: String, wsUrl: String) {
        viewModelScope.launch {
            vault.saveBackendConfig(supabaseUrl, anonKey, wsUrl)
            val cfg = vault.getBackendConfig(
                BuildConfig.SUPABASE_URL.takeUnless { it == "UNCONFIGURED" }.orEmpty(),
                BuildConfig.SUPABASE_ANON_KEY.takeUnless { it == "UNCONFIGURED" }.orEmpty(),
                BuildConfig.MULTIPLAYER_WS_URL.takeUnless { it == "UNCONFIGURED" }.orEmpty()
            )
            _uiState.value = _uiState.value.copy(backendConfig = cfg)
            if (cfg.multiplayerWsUrl.isNotBlank() && _uiState.value.isSignedIn) {
                wsClient.connect(cfg.multiplayerWsUrl, vault.getSessionToken(), _uiState.value.activeWorld.id, _uiState.value.username)
            }
        }
    }

    fun saveAiCredentials(provider: String, model: String, apiKey: String) {
        viewModelScope.launch {
            vault.saveAiCredential(provider, model, apiKey)
            val info = vault.getAiConnectionInfo()
            _uiState.value = _uiState.value.copy(
                aiConnectionInfo = info,
                aiStatusMessage = "Credential encrypted on-device for ${info.provider}."
            )
        }
    }

    fun disconnectAiCredentials() {
        viewModelScope.launch {
            vault.clearAiCredential()
            val info = vault.getAiConnectionInfo()
            _uiState.value = _uiState.value.copy(
                aiConnectionInfo = info,
                latestAiBlueprint = null,
                aiStatusMessage = "Disconnected and cleared saved credential."
            )
        }
    }

    fun runByoAiGeneration(kind: AiCreationKind, prompt: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(aiGenerating = true, aiStatusMessage = "Generating blueprint via your connected provider...")
            val info = vault.getAiConnectionInfo()
            val key = vault.getDecryptedAiKey()
            val result = ByoAiStudioClient.generateBlueprint(info.provider, info.model, key, kind, prompt)
            result.onSuccess { bp ->
                _uiState.value = _uiState.value.copy(
                    aiGenerating = false,
                    latestAiBlueprint = bp,
                    aiStatusMessage = "Validated blueprint '${bp.title}' ready to materialize."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    aiGenerating = false,
                    aiStatusMessage = err.message ?: "AI generation could not be completed."
                )
            }
        }
    }

    fun instantiateAiBlueprintInWorld(bp: ValidatedAiBlueprint) {
        val st = _uiState.value
        val pos = st.player.position + Vec3(0f, 3.5f, 4.5f)
        val body = PhysicsBody(
            id = "ai_${System.nanoTime()}",
            label = bp.title,
            shape = bp.suggestedShape,
            material = bp.suggestedMaterial,
            position = pos,
            size = Vec3(2.0f, 2.4f, 2.0f),
            restitution = bp.bounceHint.coerceIn(0.1f, 1.1f),
            glowColorHex = bp.suggestedMaterial.colorHex,
            creatorId = st.username
        )
        val cappedBodies = PhysicsEngine.enforceBodyCap(st.bodies + body, st.constraints, 160)
        _uiState.value = st.copy(
            bodies = cappedBodies,
            currentScreen = AppDestination.PLAY_WORLD,
            hudBannerMessage = "Materialized blueprint '${bp.title}' in world"
        )
        persistActiveStateAsync()
    }

    fun purchaseSubscriptionPlan(activity: Activity?, plan: SubscriptionPlan) {
        if (plan == SubscriptionPlan.EXPLORER) {
            _uiState.value = _uiState.value.copy(
                hudBannerMessage = "Active plan: ${SubscriptionPlan.EXPLORER.displayName} (${SubscriptionPlan.EXPLORER.tierSummary})"
            )
            return
        }
        val msg = billingManager.launchSubscriptionPurchase(activity, plan)
        _uiState.value = _uiState.value.copy(hudBannerMessage = msg)
    }

    fun restorePlayPurchases() {
        billingManager.restorePurchases()
        _uiState.value = _uiState.value.copy(hudBannerMessage = "Checking Google Play Store for active subscriptions...")
    }

    fun switchSubscriptionPlan(plan: SubscriptionPlan) {
        if (plan != SubscriptionPlan.EXPLORER) {
            _uiState.value = _uiState.value.copy(
                hudBannerMessage = "Select Subscribe via Google Play to submit server verification for ${plan.displayName}."
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            activePlan = SubscriptionPlan.EXPLORER,
            hudBannerMessage = "Active plan: ${SubscriptionPlan.EXPLORER.displayName}"
        )
    }

    private fun submitPlayBillingVerification(
        productId: String,
        purchaseToken: String,
        orderId: String,
        purchaseState: Int
    ) {
        val uid = boundUserId ?: return
        val cloud = cloudRepo ?: return
        viewModelScope.launch {
            val res = cloud.submitBillingVerification(uid, productId, purchaseToken, orderId, purchaseState)
            _uiState.value = _uiState.value.copy(
                hudBannerMessage = if (res.isSuccess) {
                    "Purchase receipt submitted for server-side verification."
                } else {
                    "Could not submit Play receipt right now."
                }
            )
        }
    }

    fun deleteAllLocalData() {
        wsClient.disconnect()
        savedWorldStates.clear()
        undoStack.clear()
        redoStack.clear()
        lastAutosaveMs = System.currentTimeMillis()
        sfx.soundEnabled = true
        sfx.hapticsEnabled = true
        val starterWorld = SeedWorldData.worlds.first()
        observeWorldStreams(starterWorld.id)
        _uiState.value = AlterUiState(
            currentScreen = AppDestination.MAIN_MENU,
            isSignedIn = boundUserId != null,
            userId = boundUserId.orEmpty(),
            userEmail = boundEmail,
            username = boundUsername.ifBlank { "Architect" },
            worlds = SeedWorldData.worlds,
            activeWorld = starterWorld,
            onboardingDone = false,
            hudBannerMessage = "All worlds, cards, and user data cleared."
        )
        viewModelScope.launch(Dispatchers.IO) {
            repo.clearAllLocalData()
            vault.clearAll()
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.deleteAllUserCloudData(boundUserId)
            }
        }
    }

    fun toggleFriend(profileId: String) {
        if (profileId in friendIds) friendIds.remove(profileId) else friendIds.add(profileId)
        _uiState.value = _uiState.value.copy(
            socialProfiles = _uiState.value.socialProfiles.map {
                if (it.id == profileId) it.copy(isFriend = profileId in friendIds) else it
            }
        )
    }

    fun toggleFollow(profileId: String) {
        if (profileId in followingIds) followingIds.remove(profileId) else followingIds.add(profileId)
        _uiState.value = _uiState.value.copy(
            socialProfiles = _uiState.value.socialProfiles.map {
                if (it.id == profileId) it.copy(isFollowing = profileId in followingIds) else it
            }
        )
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim().take(280)
        if (clean.isEmpty()) return
        val st = _uiState.value
        if (boundUserId != null && cloudRepo != null) {
            viewModelScope.launch {
                cloudRepo.sendWorldChat(boundUserId, st.activeWorld.id, st.username, clean)
            }
        } else {
            val entry = ChatEntry("chat_${System.currentTimeMillis()}", st.username, clean, System.currentTimeMillis())
            _uiState.value = st.copy(chatMessages = st.chatMessages + entry)
        }
    }

    fun submitModerationReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repo.submitReport(targetType, targetId, reason, details)
            if (boundUserId != null && cloudRepo != null) {
                cloudRepo.submitReport(boundUserId, targetType, targetId, reason, details)
            }
        }
        _uiState.value = _uiState.value.copy(hudBannerMessage = "Safety report submitted for moderation review.")
    }

    fun updatePrivacySettings(ageTier: String, privacyMode: String) {
        _uiState.value = _uiState.value.copy(ageTier = ageTier, privacyMode = privacyMode)
        persistActiveStateAsync()
    }
}
