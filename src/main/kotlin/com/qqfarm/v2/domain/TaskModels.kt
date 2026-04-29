package com.qqfarm.v2.domain

enum class DailyTaskType {
    PLANT,
    HARVEST,
    SELL,
    STEAL
}

data class TaskReward(
    val gold: Long = 0L,
    val exp: Int = 0,
    val seeds: Map<String, Int> = emptyMap()
)

data class DailyTaskDefinition(
    val id: String,
    val name: String,
    val description: List<String> = emptyList(),
    val type: DailyTaskType,
    val target: Int,
    val reward: TaskReward = TaskReward(),
    val icon: String = "PAPER"
)

data class DailyTaskProgress(
    val current: Int = 0,
    val claimed: Boolean = false
)

data class TaskState(
    val lastResetAt: Long = 0L,
    val progresses: Map<String, DailyTaskProgress> = emptyMap()
)
