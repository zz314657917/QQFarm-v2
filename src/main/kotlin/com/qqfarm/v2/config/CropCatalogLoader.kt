package com.qqfarm.v2.config

import com.qqfarm.v2.domain.CropDefinition
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

object CropCatalogLoader {

    fun load(file: File): Map<String, CropDefinition> {
        val yaml = YamlConfiguration.loadConfiguration(file)
        return yaml.getKeys(false).associateWith { id ->
            val section = yaml.getConfigurationSection(id) ?: error("Missing crop section: $id")
            CropDefinition(
                id = id,
                displayName = localizeDisplayName(id, section.getString("display-name", id) ?: id),
                seedGoldPrice = section.getLong("seed-gold-price", 10L),
                seedPointPrice = section.getInt("seed-point-price", 1),
                growMinutes = section.getInt("grow-minutes", 20),
                witherMinutes = section.getInt("wither-minutes", 10),
                sellGold = section.getLong("sell-gold", 5L),
                requiredLevel = section.getInt("required-level", 1),
                yieldAmount = section.getInt("yield-amount", 3)
            )
        }
    }

    private fun localizeDisplayName(id: String, raw: String): String {
        return when {
            id.equals("wheat", ignoreCase = true) && (raw.equals("wheat", ignoreCase = true) || raw.equals(id, ignoreCase = true)) -> "小麦"
            id.equals("carrot", ignoreCase = true) && (raw.equals("carrot", ignoreCase = true) || raw.equals(id, ignoreCase = true)) -> "胡萝卜"
            id.equals("potato", ignoreCase = true) && (raw.equals("potato", ignoreCase = true) || raw.equals(id, ignoreCase = true)) -> "土豆"
            id.equals("pumpkin", ignoreCase = true) && (raw.equals("pumpkin", ignoreCase = true) || raw.equals(id, ignoreCase = true)) -> "南瓜"
            else -> raw
        }
    }
}
