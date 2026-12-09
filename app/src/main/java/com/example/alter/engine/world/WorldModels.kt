package com.example.alter.engine.world

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.ConstraintType
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.PhysicsBody
import com.example.alter.engine.physics.PhysicsConstraint
import com.example.alter.engine.physics.Vec3

enum class CameraMode(val displayName: String) {
    THIRD_PERSON("Third-Person"),
    FIRST_PERSON("First-Person"),
    TOP_DOWN("Top-Down"),
    FREE_CAMERA("Free Camera"),
    CINEMATIC("Cinematic")
}

enum class VisualThemeMode(val displayName: String) {
    STYLIZED_3D("Stylized 3D"),
    REALISTIC("Realistic"),
    VOXEL_INSPIRED("Voxel"),
    SURREAL_EXPERIMENTAL("Surreal")
}

enum class GraphicsQuality(val displayName: String, val maxVisibleBodies: Int, val renderTerrainGridSteps: Int) {
    LOW("Low (Battery)", 28, 7),
    MEDIUM("Medium", 48, 10),
    HIGH("High", 72, 13),
    ULTRA("Ultra", 110, 16)
}

enum class BiomeType(val displayName: String, val groundHex: Long, val accentHex: Long) {
    CRYSTALLINE_HIGHLANDS("Crystalline Highlands", 0xFF16213E, 0xFF00F0FF),
    OBSIDIAN_RUINS("Obsidian Ruins", 0xFF141824, 0xFFA855F7),
    BIOLUMINESCENT_FOREST("Bioluminescent Forest", 0xFF0D2829, 0xFF10B981),
    AZURE_OCEAN("Azure Basin", 0xFF0B1F3A, 0xFF38BDF8),
    CORRUPTED_EXPANSE("Corrupted Expanse", 0xFF231130, 0xFFF43F5E),
    SOLAR_CANYON("Solar Canyon", 0xFF2B1D16, 0xFFFFB800)
}

data class WorldMeta(
    val id: String,
    val name: String,
    val isPrime: Boolean,
    val ownerName: String,
    val visibility: String,
    val seed: Long,
    val description: String,
    val baseGravityY: Float = -9.81f,
    val portalLinkedWorldId: String? = null,
    val isStarterTemplate: Boolean = false
) {
    fun isFinite(): Boolean = baseGravityY.isFinite()
}

data class SavedWorldState(
    val worldMeta: WorldMeta,
    val bodies: List<PhysicsBody>,
    val terrainDeltas: List<TerrainDelta>,
    val activeCardIds: List<String>,
    val player: com.example.alter.engine.physics.PlayerAvatarPhysics,
    val discoveries: List<DiscoveryRecord>,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class PersistedUserPrefs(
    val activeWorldId: String,
    val favoriteCardIds: Set<String>,
    val unlockedCardIds: Set<String>,
    val cameraMode: CameraMode,
    val visualTheme: VisualThemeMode,
    val graphicsQuality: GraphicsQuality,
    val privacyMode: String,
    val ageTier: String,
    val onboardingDone: Boolean,
    val timeOfDayHours: Float,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoDayNight: Boolean = true
)

data class ContinentInfo(
    val id: String,
    val name: String,
    val biome: BiomeType,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float
)

data class RegionInfo(
    val id: String,
    val worldId: String,
    val continentId: String,
    val name: String,
    val biome: BiomeType,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val ownerId: String,
    val isProtected: Boolean,
    val description: String
)

data class ChunkCoord(val cx: Int, val cz: Int)

data class TerrainDelta(
    val x: Int,
    val z: Int,
    val heightOffset: Float
)

data class WorldChunk(
    val coord: ChunkCoord,
    val biome: BiomeType,
    val heightSamples: List<Float>,
    val props: List<PhysicsBody>
)

data class WorldNote(
    val id: String,
    val worldId: String,
    val targetType: String,
    val targetId: String,
    val authorName: String,
    val title: String,
    val body: String,
    val position: Vec3,
    val isChallenge: Boolean = false,
    val isBookmarked: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class WorldEventRecord(
    val id: String,
    val worldId: String,
    val regionId: String,
    val actorName: String,
    val eventType: String,
    val summary: String,
    val previousSnapshotId: String?,
    val timestampMs: Long = System.currentTimeMillis(),
    val isReversible: Boolean = true,
    val isReverted: Boolean = false
)

data class WorldSnapshotRecord(
    val id: String,
    val worldId: String,
    val label: String,
    val bodies: List<PhysicsBody>,
    val activeCardIds: List<String>,
    val terrainDeltas: List<TerrainDelta>,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DiscoveryRecord(
    val key: String,
    val title: String,
    val regionName: String,
    val position: Vec3,
    val discovered: Boolean = false
)

data class WhatIfExperiment(
    val id: String,
    val title: String,
    val hypothesis: String,
    val sourceWorldId: String,
    val sourceRegionId: String,
    val branchName: String,
    val visibility: String,
    val bodies: List<PhysicsBody>,
    val activeCardIds: List<String>,
    val baselineBodyCount: Int,
    val baselineGravityY: Float,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class WorldProposal(
    val id: String,
    val title: String,
    val proposalType: String,
    val authorName: String,
    val regionName: String,
    val description: String,
    val votesUp: Int,
    val votesDown: Int,
    val status: String
)

data class PeerPlayer(
    val id: String,
    val username: String,
    val position: Vec3,
    val yawDegrees: Float,
    val activeCardBadge: String? = null
)

object SeedWorldData {
    val worlds = listOf(
        WorldMeta(
            id = "prime_alpha",
            name = "PRIME UNIVERSE // NEXUS",
            isPrime = true,
            ownerName = "Community Collective",
            visibility = "public",
            seed = 42019L,
            description = "The persistent shared universe spanning interconnected continents, ancient monoliths, skybridges, and player-sculpted regions.",
            baseGravityY = -9.81f,
            portalLinkedWorldId = "planet_solaris"
        ),
        WorldMeta(
            id = "planet_solaris",
            name = "Planet Solaris Drift",
            isPrime = false,
            ownerName = "Architect_Nova",
            visibility = "public",
            seed = 88311L,
            description = "Low-density crystalline planetoid with orbital launch ramps and magnetic ore spires.",
            baseGravityY = -4.2f,
            portalLinkedWorldId = "prime_alpha"
        ),
        WorldMeta(
            id = "planet_sanctum",
            name = "Private Lab Sanctum",
            isPrime = false,
            ownerName = "You (Architect)",
            visibility = "private",
            seed = 19402L,
            description = "Starter personal lab template for invite-only engineering and contraption testing.",
            baseGravityY = -9.81f,
            portalLinkedWorldId = "prime_alpha",
            isStarterTemplate = true
        )
    )

    val continents = listOf(
        ContinentInfo("cont_aetheris", "Aetheris Crest", BiomeType.CRYSTALLINE_HIGHLANDS, 0f, 0f, 180f),
        ContinentInfo("cont_vespera", "Vespera Archipelago", BiomeType.AZURE_OCEAN, 220f, 40f, 180f),
        ContinentInfo("cont_vesper_ruins", "Obsidian Vaults", BiomeType.OBSIDIAN_RUINS, -200f, 60f, 160f),
        ContinentInfo("cont_verdant", "Verdant Spire", BiomeType.BIOLUMINESCENT_FOREST, 30f, -210f, 170f),
        ContinentInfo("cont_solaris", "Solar Canyon", BiomeType.SOLAR_CANYON, -40f, 220f, 170f)
    )

    val regions = listOf(
        RegionInfo(
            id = "prime_nexus",
            worldId = "prime_alpha",
            continentId = "cont_aetheris",
            name = "Nexus Commons",
            biome = BiomeType.CRYSTALLINE_HIGHLANDS,
            centerX = 0f,
            centerZ = 0f,
            radius = 90f,
            ownerId = "system",
            isProtected = false,
            description = "Open collaborative landing basin with skybridge ruins and magnetic test towers."
        ),
        RegionInfo(
            id = "citadel_vault",
            worldId = "prime_alpha",
            continentId = "cont_vesper_ruins",
            name = "Founders Protected Citadel",
            biome = BiomeType.OBSIDIAN_RUINS,
            centerX = -110f,
            centerZ = 20f,
            radius = 55f,
            ownerId = "founders_guild",
            isProtected = true,
            description = "Protected community monument preserving flagship architectural wonders."
        ),
        RegionInfo(
            id = "azure_pier",
            worldId = "prime_alpha",
            continentId = "cont_vespera",
            name = "Azure Buoyancy Pier",
            biome = BiomeType.AZURE_OCEAN,
            centerX = 110f,
            centerZ = 15f,
            radius = 75f,
            ownerId = "community",
            isProtected = false,
            description = "Deep tidal basin designed for floating bridges and fluid experiments."
        )
    )

    val initialDiscoveries = listOf(
        DiscoveryRecord("disc_skybridge", "Broken Skybridge Anchor", "Nexus Commons", Vec3(10f, 3f, 12f)),
        DiscoveryRecord("disc_monolith", "Resonant Gravity Obelisk", "Nexus Commons", Vec3(-10.5f, 4f, -10.5f)),
        DiscoveryRecord("disc_portal", "Solaris Dimensional Gate", "Nexus Commons", Vec3(-10.5f, 3f, -14f)),
        DiscoveryRecord("disc_crystal_grove", "Aether Crystal Cluster", "Nexus Commons", Vec3(10.5f, 3f, -8f))
    )

    fun initialConstraints(): List<PhysicsConstraint> = listOf(
        PhysicsConstraint("c_spring_bridge", ConstraintType.SPRING, "obj_pendulum_anchor", "obj_pendulum_bob", restLength = 5f, stiffness = 12f, damping = 1.4f),
        PhysicsConstraint("c_moving_ferry", ConstraintType.MOVING_PLATFORM, "obj_ferry_platform", "obj_ferry_platform", platformAmplitude = Vec3(4f, 0f, 0f), platformFrequency = 0.7f)
    )

    fun initialBodies(): List<PhysicsBody> = listOf(
        PhysicsBody("obj_portal_solaris", "Solaris Portal Gate", BodyShape.PORTAL, MaterialKind.AETHER_CRYSTAL, Vec3(-10.5f, 2.5f, -14f), size = Vec3(3.2f, 4.6f, 0.8f), isStatic = true, glowColorHex = 0xFF00F0FF, portalTargetWorldId = "planet_solaris"),
        PhysicsBody("obj_skybridge_1", "Skybridge Span A", BodyShape.BRIDGE, MaterialKind.OBSIDIAN, Vec3(10f, 2.2f, 12f), size = Vec3(5.5f, 0.7f, 2.4f), isStatic = true, glowColorHex = 0xFF38BDF8),
        PhysicsBody("obj_skybridge_2", "Skybridge Pillar", BodyShape.PILLAR, MaterialKind.OBSIDIAN, Vec3(13.5f, 3.2f, 11.5f), size = Vec3(1.6f, 5.2f, 1.6f), isStatic = true),
        PhysicsBody("obj_monolith_1", "Gravity Obelisk", BodyShape.MONOLITH, MaterialKind.AETHER_CRYSTAL, Vec3(-10.5f, 3.6f, -10.5f), size = Vec3(2.0f, 7.0f, 2.0f), isStatic = true, glowColorHex = 0xFFA855F7),
        PhysicsBody("obj_pendulum_anchor", "Magnet Anchor", BodyShape.CUBE, MaterialKind.FERRO_METAL, Vec3(-8.5f, 9f, 8.5f), size = Vec3(1.2f, 1.2f, 1.2f), isStatic = true),
        PhysicsBody("obj_pendulum_bob", "Suspended Ferro Core", BodyShape.SPHERE, MaterialKind.FERRO_METAL, Vec3(-8.5f, 4f, 10.5f), size = Vec3(1.7f, 1.7f, 1.7f), mass = 3.2f, isBreakable = false, glowColorHex = 0xFFFFB800),
        PhysicsBody("obj_ferry_platform", "Orbital Ferry Deck", BodyShape.BRIDGE, MaterialKind.TITANIUM, Vec3(11f, 2.5f, -8f), size = Vec3(4.0f, 0.6f, 2.5f), isStatic = true, glowColorHex = 0xFF10B981),
        PhysicsBody("obj_cube_bounce", "Elastomer Test Cube", BodyShape.CUBE, MaterialKind.RUBBER_ELASTOMER, Vec3(8.5f, 3.5f, 6.5f), size = Vec3(1.6f, 1.6f, 1.6f), mass = 1.4f, isBreakable = false),
        PhysicsBody("obj_crystal_frag", "Resonant Crystal Prism", BodyShape.CRYSTAL, MaterialKind.AETHER_CRYSTAL, Vec3(9.5f, 3.5f, -6.5f), size = Vec3(1.5f, 2.6f, 1.5f), mass = 2.0f, isBreakable = true),
        PhysicsBody("obj_timber_crate", "Buoyant Timber Crate", BodyShape.CUBE, MaterialKind.TIMBER, Vec3(-8f, 2.5f, 10f), size = Vec3(1.8f, 1.8f, 1.8f), mass = 0.8f, isBreakable = true),
        PhysicsBody("obj_gold_sphere", "Solaris Sphere", BodyShape.SPHERE, MaterialKind.SOLAR_GOLD, Vec3(7.5f, 4.5f, 8.5f), size = Vec3(1.8f, 1.8f, 1.8f), mass = 5.0f)
    ) + CityTrafficSystem.initialCityBuildings()
}
