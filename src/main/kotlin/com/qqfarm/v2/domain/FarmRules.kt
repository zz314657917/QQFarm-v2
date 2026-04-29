package com.qqfarm.v2.domain

data class FarmRules(
    val initialUnlockedLands: Int = 6,
    val maxLands: Int = 24,
    val warehouseBaseCapacity: Int = 200,
    val fertilizerMinutesPerPurchase: Int = 5,
    val fertilizerGrowthReductionPercent: Int = 20,
    val landUnlockBaseGold: Long = 100L,
    val landUnlockGoldStep: Long = 50L,
    val landUnlockBasePoints: Int = 2,
    val landUnlockPointsStep: Int = 1,
    val harvestExpFormula: String = "required-level-times-yield",
    val levelExpBase: Int = 100,
    val levelExpStep: Int = 100
)
