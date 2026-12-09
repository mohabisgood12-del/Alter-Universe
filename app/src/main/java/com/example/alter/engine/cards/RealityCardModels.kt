package com.example.alter.engine.cards

import com.example.alter.engine.physics.BodyShape
import com.example.alter.engine.physics.MaterialKind
import com.example.alter.engine.physics.WeatherMode

enum class CardCategory(val index: Int, val displayName: String, val accentHex: Long) {
    GRAVITY_AND_MOVEMENT(1, "Gravity & Movement", 0xFF00F0FF),
    TIME_AND_MOTION(2, "Time & Motion", 0xFF38BDF8),
    MATERIALS_AND_MATTER(3, "Materials & Matter", 0xFF94A3B8),
    WEATHER_AND_CLIMATE(4, "Weather & Climate", 0xFF60A5FA),
    ENERGY_AND_ELECTRICITY(5, "Energy & Electricity", 0xFFFFB800),
    MAGNETISM_AND_FORCES(6, "Magnetism & Forces", 0xFFF472B6),
    SPACE_AND_DIMENSIONS(7, "Space & Dimensions", 0xFFA855F7),
    BIOLOGY_AND_ECOSYSTEMS(8, "Biology & Ecosystems", 0xFF10B981),
    CORRUPTION_AND_GLITCHES(9, "Corruption & Glitches", 0xFFF43F5E),
    CONSTRUCTION_AND_DESTRUCTION(10, "Construction & Destruction", 0xFFFB923C),
    OBJECT_TRANSFORMATION(11, "Object Transformation", 0xFFE879F9),
    PORTALS_AND_TRANSPORTATION(12, "Portals & Transportation", 0xFF2DD4BF),
    SOUND_AND_LIGHT(13, "Sound & Light", 0xFFFACC15),
    LOGIC_AND_AUTOMATION(14, "Logic & Automation", 0xFF818CF8),
    EXPERIMENTAL_IMPOSSIBLE(15, "Experimental & Impossible", 0xFFC084FC)
}

enum class CardRarity(val displayName: String, val badgeHex: Long) {
    COMMON("Common", 0xFF94A3B8),
    UNCOMMON("Uncommon", 0xFF10B981),
    RARE("Rare", 0xFF38BDF8),
    EPIC("Epic", 0xFFA855F7),
    LEGENDARY("Legendary", 0xFFFFB800),
    EXPERIMENTAL("Experimental", 0xFFF43F5E)
}

enum class CardScope(val displayName: String) {
    LOCAL("Local Field"),
    REGION("Region-Wide"),
    WORLD("World-Wide"),
    OBJECT("Target Object"),
    PLAYER("Player Aura")
}

enum class StackingBehavior(val displayName: String) {
    REPLACE("Replace"),
    STACK("Additive Stack"),
    MAX("Take Maximum"),
    MULTIPLY("Multiplicative"),
    UNIQUE("Unique Instance")
}

enum class CardEffectModule {
    GRAVITY_VECTOR,
    GRAVITY_WELL,
    TIME_DILATION,
    RESTITUTION_BOUNCE,
    FRICTION_SURFACE,
    BUOYANCY_FLUID,
    WIND_FLOW,
    MAGNETIC_FORCE,
    OBJECT_SCALE,
    OBJECT_SPAWN,
    OBJECT_DUPLICATION,
    MATERIAL_MUTATION,
    PHASE_SHIFT,
    WEATHER_CLIMATE,
    CORRUPTION_SPREAD,
    ECOSYSTEM_GROWTH,
    ENERGY_CONVERSION,
    PORTAL_CREATION,
    ACOUSTIC_IMPULSE,
    LIGHT_MODULATION,
    LOGIC_AUTOMATION,
    DIMENSION_FOLD
}

data class CardEffectParams(
    val gravityMultiplier: Float = 1f,
    val gravityDirX: Float = 0f,
    val gravityDirY: Float = -1f,
    val gravityDirZ: Float = 0f,
    val wellStrength: Float = 0f,
    val timeScale: Float = 1f,
    val freezeTime: Boolean = false,
    val bounceMultiplier: Float = 1f,
    val frictionMultiplier: Float = 1f,
    val waterLevelDelta: Float = 0f,
    val liquidGround: Float = 0f,
    val windX: Float = 0f,
    val windZ: Float = 0f,
    val magneticStrength: Float = 0f,
    val scaleMultiplier: Float = 1f,
    val spawnShape: BodyShape? = null,
    val spawnMaterial: MaterialKind? = null,
    val duplicateCount: Int = 0,
    val mutateMaterial: MaterialKind? = null,
    val phaseShift: Boolean = false,
    val weatherMode: WeatherMode? = null,
    val corruptionRate: Float = 0f,
    val ecosystemGrowthRate: Float = 1f,
    val energyPulse: Float = 0f,
    val acousticImpulse: Float = 0f,
    val lightAbsorption: Float = 0f,
    val dimensionFold: Float = 0f
)

data class RealityCard(
    val id: String,
    val number: Int,
    val name: String,
    val description: String,
    val category: CardCategory,
    val rarity: CardRarity,
    val module: CardEffectModule,
    val params: CardEffectParams,
    val scope: CardScope,
    val durationSeconds: Int,
    val stacking: StackingBehavior,
    val conflictGroup: String,
    val requiresRegionPermission: Boolean = false,
    val isReversible: Boolean = true,
    val multiplayerValidated: Boolean = true,
    val previewSummary: String
)

data class CardCombination(
    val id: String,
    val name: String,
    val cardIds: List<String>,
    val synergyTitle: String,
    val summary: String,
    val isSaved: Boolean = true
)

data class CompatibilityCheckResult(
    val isCompatible: Boolean,
    val warnings: List<String>,
    val blockingConflicts: List<String>,
    val synergyPreview: String
)
