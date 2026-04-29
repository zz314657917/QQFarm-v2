package com.qqfarm.v2.domain

data class PlayerStats(
    val totalPlantings: Int = 0,
    val totalHarvests: Int = 0,
    val totalSoldCount: Int = 0,
    val totalSpentGold: Long = 0L,
    val totalEarnedGold: Long = 0L
)
