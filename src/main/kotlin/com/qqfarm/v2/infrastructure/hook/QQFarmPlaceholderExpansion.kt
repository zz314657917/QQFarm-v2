package com.qqfarm.v2.infrastructure.hook

import com.qqfarm.v2.QQFarmRuntime
import com.qqfarm.v2.domain.CropStage
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.entity.Player
import java.util.Locale

class QQFarmPlaceholderExpansion : PlaceholderExpansion() {

    override fun getIdentifier(): String = "qqfarm"

    override fun getAuthor(): String = "QQFarm Team, OpenAI Codex"

    override fun getVersion(): String = "2.0.0-SNAPSHOT"

    override fun persist(): Boolean = true

    override fun onPlaceholderRequest(player: Player?, params: String): String? {
        if (player == null) {
            return ""
        }
        val state = QQFarmRuntime.service.getPlayerState(player.uniqueId.toString()) ?: return ""
        return when (params.lowercase(Locale.ROOT)) {
            "gold" -> QQFarmRuntime.economy.getGold(state.uuid).toString()
            "gold_formatted" -> formatGold(QQFarmRuntime.economy.getGold(state.uuid))
            "level" -> state.level.toString()
            "exp" -> state.exp.toString()
            "exp_progress" -> QQFarmRuntime.service.expProgressPercent(state).toString()
            "lands" -> state.unlockedLandCount().toString()
            "max_lands" -> QQFarmRuntime.config.rules.maxLands.toString()
            "warehouse_used" -> state.warehouse.values.sum().toString()
            "warehouse_capacity" -> state.warehouseCapacity.toString()
            "mature_crops" -> state.lands.count { it.crop?.stageAt(System.currentTimeMillis()) == CropStage.MATURE }.toString()
            "withered_crops" -> state.lands.count { it.crop?.stageAt(System.currentTimeMillis()) == CropStage.WITHERED }.toString()
            "empty_lands" -> state.lands.count { it.unlocked && it.crop == null }.toString()
            "fertilizer_time" -> ((state.fertilizerUntil - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L).toString()
            "total_plant" -> state.stats.totalPlantings.toString()
            "total_harvest" -> state.stats.totalHarvests.toString()
            "total_sold_count" -> state.stats.totalSoldCount.toString()
            "total_sold_gold" -> state.stats.totalEarnedGold.toString()
            "total_spent_gold" -> state.stats.totalSpentGold.toString()
            else -> null
        }
    }

    private fun formatGold(amount: Long): String {
        return when {
            amount >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", amount / 1_000_000_000.0)
            amount >= 1_000_000L -> String.format(Locale.US, "%.1fM", amount / 1_000_000.0)
            amount >= 1_000L -> String.format(Locale.US, "%.1fK", amount / 1_000.0)
            else -> amount.toString()
        }
    }
}
