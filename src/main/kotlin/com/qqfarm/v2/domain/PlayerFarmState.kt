package com.qqfarm.v2.domain

data class PlayerFarmState(
    val uuid: String,
    val name: String,
    val level: Int = 1,
    val exp: Int = 0,
    val warehouseCapacity: Int,
    val fertilizerUntil: Long = 0L,
    val seedBag: Map<String, Int> = emptyMap(),
    val warehouse: Map<String, Int> = emptyMap(),
    val stats: PlayerStats = PlayerStats(),
    val lands: List<LandState>,
    val breederState: BreederState = BreederState(),
    val friendState: FriendState = FriendState(),
    val stealState: StealState = StealState(),
    val taskState: TaskState = TaskState(),
    val farmEvents: List<FarmEvent> = emptyList()
) {

    fun unlockedLandCount(): Int = lands.count { it.unlocked }

    fun emptyUnlockedLandCount(): Int = lands.count { it.unlocked && it.crop == null }

    fun withSeed(cropId: String, amount: Int): PlayerFarmState {
        val next = seedBag.toMutableMap()
        next[cropId] = (next[cropId] ?: 0) + amount
        return copy(seedBag = next)
    }
}
