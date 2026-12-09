package com.example.alter.engine.cards

object RealityCardCatalog {

    val allCards: List<RealityCard> by lazy {
        val combined = CardSeedsPart1.load() + CardSeedsPart2.load() + CardSeedsPart3.load()
        check(combined.size == 750) { "Expected exactly 750 Reality Cards, found ${combined.size}" }
        combined
    }

    private val byId: Map<String, RealityCard> by lazy {
        allCards.associateBy { it.id }
    }

    fun getById(id: String): RealityCard? = byId[id]

    fun search(
        query: String = "",
        category: CardCategory? = null,
        rarity: CardRarity? = null
    ): List<RealityCard> {
        val q = query.trim().lowercase()
        return allCards.filter { card ->
            (category == null || card.category == category) &&
                (rarity == null || card.rarity == rarity) &&
                (q.isEmpty() ||
                    card.name.lowercase().contains(q) ||
                    card.description.lowercase().contains(q) ||
                    card.id.lowercase().contains(q))
        }
    }

    val starterUnlockedIds: Set<String> by lazy {
        allCards.take(45).map { it.id }.toSet() +
            setOf("rc_001", "rc_002", "rc_003", "rc_005", "rc_051", "rc_052", "rc_101", "rc_102", "rc_104", "rc_151", "rc_251", "rc_301", "rc_302", "rc_401", "rc_501", "rc_551", "rc_601", "rc_750")
    }
}
