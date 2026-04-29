package com.qqfarm.v2.domain

data class CropDefinition(
    val id: String,
    val displayName: String,
    val seedGoldPrice: Long,
    val seedPointPrice: Int,
    val growMinutes: Int,
    val witherMinutes: Int,
    val sellGold: Long,
    val requiredLevel: Int,
    val yieldAmount: Int
)
