package com.example.alter.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsUserPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "Architect",
    val email: String = "",
    val ageTier: String = "adult",
    val privacyMode: String = "public",
    val activeWorldId: String = "prime_alpha",
    val cameraMode: String = "THIRD_PERSON",
    val visualTheme: String = "REALISTIC",
    val graphicsQuality: String = "MEDIUM",
    val timeOfDayHours: Double = 10.5,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoDayNight: Boolean = true,
    val onboardingDone: Boolean = false,
    val favoriteCardIds: List<String> = emptyList(),
    val unlockedCardIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("username", username.take(40).ifBlank { "Architect" })
        if (email.isNotBlank()) put("email", email.take(120))
        put("ageTier", if (ageTier in setOf("teen", "adult")) ageTier else "adult")
        put("privacyMode", if (privacyMode in setOf("public", "friends", "private")) privacyMode else "public")
        put("activeWorldId", activeWorldId.take(128))
        put("cameraMode", cameraMode.take(40))
        put("visualTheme", visualTheme.take(40))
        put("graphicsQuality", graphicsQuality.take(40))
        put("timeOfDayHours", timeOfDayHours.coerceIn(0.0, 24.0))
        put("soundEnabled", soundEnabled)
        put("hapticsEnabled", hapticsEnabled)
        put("autoDayNight", autoDayNight)
        put("onboardingDone", onboardingDone)
        put("favoriteCardIds", favoriteCardIds.take(200))
        put("unlockedCardIds", unlockedCardIds.take(800))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("username", username.take(40).ifBlank { "Architect" })
        if (email.isNotBlank()) put("email", email.take(120))
        put("ageTier", if (ageTier in setOf("teen", "adult")) ageTier else "adult")
        put("privacyMode", if (privacyMode in setOf("public", "friends", "private")) privacyMode else "public")
        put("activeWorldId", activeWorldId.take(128))
        put("cameraMode", cameraMode.take(40))
        put("visualTheme", visualTheme.take(40))
        put("graphicsQuality", graphicsQuality.take(40))
        put("timeOfDayHours", timeOfDayHours.coerceIn(0.0, 24.0))
        put("soundEnabled", soundEnabled)
        put("hapticsEnabled", hapticsEnabled)
        put("autoDayNight", autoDayNight)
        put("onboardingDone", onboardingDone)
        put("favoriteCardIds", favoriteCardIds.take(200))
        put("unlockedCardIds", unlockedCardIds.take(800))
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class FsPublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "Architect",
    val roleLabel: String = "World Architect",
    val bio: String = "",
    val worldsCreated: Long = 0L,
    val cardsDiscovered: Long = 0L,
    val discoverable: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "username" to username.take(40).ifBlank { "Architect" },
        "roleLabel" to roleLabel.take(48),
        "bio" to bio.take(240),
        "worldsCreated" to worldsCreated.coerceIn(0L, 1000L),
        "cardsDiscovered" to cardsDiscovered.coerceIn(0L, 800L),
        "discoverable" to discoverable,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "username" to username.take(40).ifBlank { "Architect" },
        "roleLabel" to roleLabel.take(48),
        "bio" to bio.take(240),
        "worldsCreated" to worldsCreated.coerceIn(0L, 1000L),
        "cardsDiscovered" to cardsDiscovered.coerceIn(0L, 800L),
        "discoverable" to discoverable,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FsWorldSave(
    @DocumentId val id: String = "",
    val userId: String = "",
    val worldId: String = "",
    val worldMetaJson: String = "{}",
    val bodiesJson: String = "[]",
    val terrainDeltasJson: String = "[]",
    val activeCardIds: List<String> = emptyList(),
    val playerPoseJson: String = "{}",
    val discoveriesJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsWorldDirectory(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val primeWorld: Boolean = false,
    val ownerName: String = "",
    val visibility: String = "private",
    val seed: Long = 104729L,
    val description: String = "",
    val baseGravityY: Double = -9.81,
    val portalLinkedWorldId: String? = null,
    val starterTemplate: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsPeerPresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val worldId: String = "",
    val username: String = "",
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 0.0,
    val yawDegrees: Double = 0.0,
    val activeCardBadge: String? = null,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsWorldNote(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val worldId: String = "",
    val targetType: String = "region",
    val targetId: String = "prime_nexus",
    val authorName: String = "",
    val title: String = "",
    val body: String = "",
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 0.0,
    val challenge: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsWorldChat(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val worldId: String = "",
    val senderName: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsWorldProposal(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val worldId: String = "",
    val title: String = "",
    val proposalType: String = "region_expansion",
    val authorName: String = "",
    val regionName: String = "",
    val description: String = "",
    val votesUp: Long = 0L,
    val votesDown: Long = 0L,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsUserEntitlement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planCode: String = "explorer",
    val verified: Boolean = false,
    val productId: String = "",
    val expiryTimeMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsBillingVerification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val purchaseToken: String = "",
    val orderId: String = "",
    val purchaseState: Long = 1L,
    val status: String = "pending_verification",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
