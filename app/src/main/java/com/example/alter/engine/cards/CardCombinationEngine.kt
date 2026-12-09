package com.example.alter.engine.cards

object CardCombinationEngine {

    const val MAX_ACTIVE_CARDS = 6

    fun checkCompatibility(
        candidate: RealityCard,
        currentlyActive: List<RealityCard>
    ): CompatibilityCheckResult {
        if (currentlyActive.any { it.id == candidate.id }) {
            return CompatibilityCheckResult(
                isCompatible = false,
                warnings = emptyList(),
                blockingConflicts = listOf("${candidate.name} is already active in this slot."),
                synergyPreview = "Duplicate card ignored."
            )
        }

        val warnings = mutableListOf<String>()
        val conflicts = mutableListOf<String>()

        if (currentlyActive.size >= MAX_ACTIVE_CARDS) {
            conflicts.add("Performance limit reached ($MAX_ACTIVE_CARDS active cards max). Deactivate one first.")
        }

        val sameGroup = currentlyActive.filter { it.conflictGroup == candidate.conflictGroup && candidate.stacking == StackingBehavior.REPLACE }
        if (sameGroup.isNotEmpty()) {
            warnings.add("Replaces ${sameGroup.joinToString { it.name }} (${candidate.conflictGroup}).")
        }

        // Specific physical contradiction rules
        val hasTimeFreeze = currentlyActive.any { it.params.freezeTime }
        if (hasTimeFreeze && candidate.module == CardEffectModule.OBJECT_DUPLICATION) {
            warnings.add("Synergy: Duplicating suspended bodies creates frozen mid-air arrays!")
        }
        if (hasTimeFreeze && candidate.params.timeScale > 1.2f && !candidate.params.freezeTime) {
            conflicts.add("Cannot accelerate time while Time Freeze is locking simulation frames.")
        }
        if (candidate.params.freezeTime && currentlyActive.any { it.params.timeScale > 1.2f }) {
            conflicts.add("Deactivate time acceleration before engaging Time Freeze.")
        }

        val synergy = buildSynergyDescription(currentlyActive + candidate)
        return CompatibilityCheckResult(
            isCompatible = conflicts.isEmpty(),
            warnings = warnings,
            blockingConflicts = conflicts,
            synergyPreview = synergy
        )
    }

    fun combineCards(
        cards: List<RealityCard>,
        customName: String
    ): CardCombination? {
        if (cards.size < 2 || cards.size > 4) return null
        val sorted = cards.sortedBy { it.category.index }
        val name = customName.trim().ifEmpty { sorted.joinToString(" + ") { it.name } }
        return CardCombination(
            id = "combo_${sorted.joinToString("_") { it.id }}",
            name = name,
            cardIds = sorted.map { it.id },
            synergyTitle = "${sorted.first().category.displayName} x ${sorted.last().category.displayName}",
            summary = buildSynergyDescription(sorted)
        )
    }

    fun validateCustomCardProposal(
        name: String,
        description: String,
        gravityMult: Float,
        bounceMult: Float
    ): Result<Unit> {
        if (name.trim().length !in 3..42) {
            return Result.failure(IllegalArgumentException("Card name must be 3–42 characters."))
        }
        if (description.trim().length < 12) {
            return Result.failure(IllegalArgumentException("Description must explain the physical mechanic (12+ chars)."))
        }
        if (gravityMult !in -3.5f..3.5f || bounceMult !in 0.05f..2.2f) {
            return Result.failure(IllegalArgumentException("Parameters exceed safe multiplayer physics limits."))
        }
        return Result.success(Unit)
    }

    private fun buildSynergyDescription(cards: List<RealityCard>): String {
        val names = cards.map { it.name.lowercase() }
        return when {
            names.any { "low gravity" in it } && names.any { "infinite bounce" in it } ->
                "Orbital Trampoline: Bodies rebound indefinitely across low-gravity arcs."
            names.any { "magnetic storm" in it } && names.any { "metal" in it || "ferro" in it } ->
                "Ferro Vortex: Mutated metallic bodies orbit the magnetic field core."
            names.any { "time freeze" in it } && names.any { "duplication" in it } ->
                "Chrono-Cloning: Cloned structures remain suspended until time resumes."
            names.any { "corruption" in it } && names.any { "gravity flip" in it } ->
                "Inverted Glitch: Corrupted blocks ascend skyward while fracturing."
            names.any { "endless rain" in it } && names.any { "liquid ground" in it } ->
                "Tidal Surge: Rising fluid terrain buoys timber and crystal structures."
            else -> cards.joinToString(" -> ") { it.previewSummary }
        }
    }
}
