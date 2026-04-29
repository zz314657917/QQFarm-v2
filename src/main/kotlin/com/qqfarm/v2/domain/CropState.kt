package com.qqfarm.v2.domain

data class CropState(
    val cropId: String,
    val plantedAt: Long,
    val readyAt: Long,
    val witherAt: Long
) {

    fun stageAt(now: Long): CropStage {
        if (now >= witherAt) {
            return CropStage.WITHERED
        }
        if (now >= readyAt) {
            return CropStage.MATURE
        }
        val total = (readyAt - plantedAt).coerceAtLeast(1L)
        val progress = (now - plantedAt).coerceAtLeast(0L).toDouble() / total.toDouble()
        return when {
            progress < 0.34 -> CropStage.SPROUT
            progress < 0.67 -> CropStage.SEEDLING
            else -> CropStage.FLOWERING
        }
    }
}
