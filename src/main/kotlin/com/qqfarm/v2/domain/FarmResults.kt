package com.qqfarm.v2.domain

data class UnlockCost(
    val gold: Long,
    val points: Int
)

data class HarvestResult(
    val state: PlayerFarmState,
    val amount: Int
)
