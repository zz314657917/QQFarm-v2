package com.qqfarm.v2.application

import com.qqfarm.v2.domain.DailyTaskDefinition

data class DailyTaskEntry(
    val definition: DailyTaskDefinition,
    val current: Int,
    val claimed: Boolean
) {
    val completed: Boolean
        get() = current >= definition.target
}

data class DailyTaskBoard(
    val tasks: List<DailyTaskEntry>,
    val completedCount: Int,
    val claimedCount: Int
)

enum class RankingCategory {
    LEVEL,
    GOLD_EARNED,
    HARVEST
}

data class RankingEntry(
    val rank: Int,
    val uuid: String,
    val name: String,
    val value: Long
)

data class RankingPage(
    val entries: List<RankingEntry>,
    val selfRank: RankingEntry?,
    val page: Int,
    val maxPage: Int,
    val totalEntries: Int
)

data class KnownPlayer(
    val uuid: String,
    val name: String
)
