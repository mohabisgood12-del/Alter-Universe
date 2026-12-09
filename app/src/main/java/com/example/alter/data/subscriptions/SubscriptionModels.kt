package com.example.alter.data.subscriptions

enum class SubscriptionPlan(
    val code: String,
    val displayName: String,
    val playProductId: String?,
    val tierSummary: String,
    val accentHex: Long,
    val maxPrivateWorlds: Int,
    val maxSavedExperiments: Int,
    val maxCustomCards: Int,
    val maxRegionRadius: Int,
    val canCollaborateBuild: Boolean,
    val canCustomWorldRules: Boolean,
    val canAdvancedPublish: Boolean,
    val perks: List<String>
) {
    EXPLORER(
        code = "explorer",
        displayName = "Explorer",
        playProductId = null,
        tierSummary = "Complimentary Tier",
        accentHex = 0xFF94A3B8,
        maxPrivateWorlds = 1,
        maxSavedExperiments = 3,
        maxCustomCards = 0,
        maxRegionRadius = 64,
        canCollaborateBuild = false,
        canCustomWorldRules = false,
        canAdvancedPublish = false,
        perks = listOf(
            "Explore all public worlds & continents",
            "Full access to all standard Reality Cards (zero pay-to-win)",
            "Basic building, public notes & community participation",
            "Save What-If simulation branches and a personal planet"
        )
    ),
    CREATOR(
        code = "creator",
        displayName = "Creator",
        playProductId = "alter_creator_monthly",
        tierSummary = "Google Play Pass",
        accentHex = 0xFF00F0FF,
        maxPrivateWorlds = 3,
        maxSavedExperiments = 15,
        maxCustomCards = 12,
        maxRegionRadius = 96,
        canCollaborateBuild = false,
        canCustomWorldRules = false,
        canAdvancedPublish = false,
        perks = listOf(
            "Advanced creation tools & object customization",
            "Expanded What-If experiment storage & analytics",
            "Submit custom Reality Card proposals to the community",
            "Multiple personal Planet slots via Google Play verification"
        )
    ),
    ARCHITECT(
        code = "architect",
        displayName = "Architect",
        playProductId = "alter_architect_monthly",
        tierSummary = "Google Play Pro",
        accentHex = 0xFFA855F7,
        maxPrivateWorlds = 8,
        maxSavedExperiments = 40,
        maxCustomCards = 40,
        maxRegionRadius = 160,
        canCollaborateBuild = true,
        canCustomWorldRules = true,
        canAdvancedPublish = true,
        perks = listOf(
            "Collaborative multi-builder permissions & expanded regions",
            "Custom world physics rules & extended rollback history",
            "Large What-If branch library & advanced publishing controls",
            "Expanded personal Planet slots with cloud backup"
        )
    ),
    INFINITY(
        code = "infinity",
        displayName = "Infinity",
        playProductId = "alter_infinity_monthly",
        tierSummary = "Google Play Ultimate",
        accentHex = 0xFFFFB800,
        maxPrivateWorlds = 24,
        maxSavedExperiments = 120,
        maxCustomCards = 100,
        maxRegionRadius = 256,
        canCollaborateBuild = true,
        canCustomWorldRules = true,
        canAdvancedPublish = true,
        perks = listOf(
            "Maximum private planet capacity & continent-scale regions",
            "Full collaborative studio & custom region permission matrices",
            "Priority simulation & cloud snapshot storage",
            "Priority access to supported multiplayer realms"
        )
    );

    companion object {
        fun fromCode(code: String?): SubscriptionPlan =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EXPLORER
    }
}

data class BillingHistoryEntry(
    val id: String,
    val planName: String,
    val modeLabel: String,
    val status: String,
    val productId: String = ""
)

object EntitlementEnforcer {
    fun canCreatePrivateWorld(plan: SubscriptionPlan, currentPrivateCount: Int): Boolean =
        currentPrivateCount < plan.maxPrivateWorlds

    fun canSaveExperiment(plan: SubscriptionPlan, currentExperimentCount: Int): Boolean =
        currentExperimentCount < plan.maxSavedExperiments

    fun canProposeCustomCard(plan: SubscriptionPlan, currentCustomCardCount: Int): Boolean =
        currentCustomCardCount < plan.maxCustomCards
}
