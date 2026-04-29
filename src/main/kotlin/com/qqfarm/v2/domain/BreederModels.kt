package com.qqfarm.v2.domain

data class StoredItemSnapshot(
    val material: String,
    val amount: Int = 1,
    val durability: Int = 0,
    val displayName: String? = null,
    val lore: List<String> = emptyList()
)

enum class BreederEffectKind {
    GUARD,
    GROWTH,
    YIELD,
    SELL,
    EXP
}

data class BreederEffectState(
    val kind: BreederEffectKind,
    val level: Int
)

data class BreederSlotState(
    val item: StoredItemSnapshot? = null,
    val effects: List<BreederEffectState> = emptyList(),
    val placedAt: Long = 0L
)

data class BreederState(
    val slots: List<BreederSlotState> = List(3) { BreederSlotState() }
)

data class BreederSummary(
    val maxSlots: Int,
    val usedSlots: Int,
    val guardChancePercent: Int,
    val growthBonusPercent: Int,
    val yieldBonusPercent: Int,
    val sellBonusPercent: Int,
    val expBonusPercent: Int
)

enum class FarmEventType {
    STEAL_SUCCESS,
    STEAL_BLOCKED_BY_BREEDER,
    FRIEND_REQUEST_RECEIVED,
    FRIEND_REQUEST_ACCEPTED
}

data class FarmEvent(
    val type: FarmEventType,
    val actorUuid: String,
    val ownerUuid: String,
    val createdAt: Long,
    val targetUuid: String? = null,
    val landIndex: Int? = null,
    val cropId: String? = null,
    val amount: Int? = null,
    val announced: Boolean = true
)

data class FriendRequestState(
    val fromUuid: String,
    val toUuid: String,
    val createdAt: Long
)

data class FriendState(
    val friends: Set<String> = emptySet(),
    val incomingRequests: List<FriendRequestState> = emptyList(),
    val outgoingRequests: List<FriendRequestState> = emptyList()
)

data class StealState(
    val dailyStealCount: Int = 0,
    val lastResetAt: Long = 0L,
    val ownerCooldowns: Map<String, Long> = emptyMap(),
    val stolenLandKeys: Set<String> = emptySet()
)
