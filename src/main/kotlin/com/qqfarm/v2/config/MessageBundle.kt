package com.qqfarm.v2.config

import org.bukkit.ChatColor
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

class MessageBundle private constructor(
    private val yaml: YamlConfiguration
) {

    fun get(key: String, replacements: Map<String, String> = emptyMap()): String {
        val lookupKey = when {
            yaml.contains(key) -> key
            legacyKeyAliases.containsKey(key) && yaml.contains(legacyKeyAliases.getValue(key)) -> legacyKeyAliases.getValue(key)
            else -> key
        }
        var text = yaml.getString(lookupKey, key) ?: key
        text = legacyTextOverrides[text] ?: text
        replacements.forEach { (name, value) ->
            text = text.replace("{$name}", value)
        }
        return ChatColor.translateAlternateColorCodes('&', text)
    }

    fun getList(key: String, replacements: Map<String, String> = emptyMap()): List<String> {
        val lookupKey = when {
            yaml.contains(key) -> key
            legacyKeyAliases.containsKey(key) && yaml.contains(legacyKeyAliases.getValue(key)) -> legacyKeyAliases.getValue(key)
            else -> key
        }
        return yaml.getStringList(lookupKey).map { raw ->
            var text = legacyTextOverrides[raw] ?: raw
            replacements.forEach { (name, value) ->
                text = text.replace("{$name}", value)
            }
            ChatColor.translateAlternateColorCodes('&', text)
        }
    }

    fun contains(key: String): Boolean {
        return yaml.contains(key) || legacyKeyAliases.containsKey(key) && yaml.contains(legacyKeyAliases.getValue(key))
    }

    fun send(sender: CommandSender, key: String, replacements: Map<String, String> = emptyMap()) {
        sender.sendMessage(get(key, replacements))
    }

    fun sendList(sender: CommandSender, key: String, replacements: Map<String, String> = emptyMap()) {
        getList(key, replacements).forEach(sender::sendMessage)
    }

    companion object {

        private val legacyKeyAliases = mapOf(
            "error.player-only" to "player-only",
            "action.reloaded" to "reloaded",
            "action.feature-deferred" to "feature-deferred",
            "error.operation-failed" to "operation-failed"
        )

        private val legacyTextOverrides = mapOf(
            "&cThis command is only available to players." to "&c该命令只能由玩家执行。",
            "&aQQFarm v2 runtime reloaded." to "&aQQFarm v2 运行时已重载。",
            "&eThis old v1 feature is deferred to a later v2 sprint." to "&e这个旧版 v1 功能已延期到后续 v2 Sprint。",
            "&cOperation failed." to "&c操作失败。",
            "&eYou do not own any seeds yet. Right click an empty land or use /farm shop." to "&e你还没有任何种子。请右键空地，或使用 /farm shop 购买。",
            "&aBought one {crop} seed with gold." to "&a已使用金币购买 1 个{crop}种子。",
            "&aBought one {crop} seed with points." to "&a已使用点券购买 1 个{crop}种子。",
            "&aPlanted {crop}." to "&a已种下{crop}。",
            "&aHarvested {crop}." to "&a已收获{crop}。",
            "&aSold {crop}." to "&a已出售{crop}。",
            "&dFertilizer applied." to "&d已施肥。",
            "&aUnlocked the next land." to "&a已解锁下一块土地。",
            "&eCleared the withered crop." to "&e已清理枯萎作物。",
            "&7This crop is still growing." to "&7该作物仍在生长中。",
            "&cGold economy is unavailable. Install or fix Vault/economy provider." to "&c金币经济不可用。请安装或修复 Vault/经济提供者。",
            "&cPoint economy is unavailable. Install or fix PlayerPoints." to "&c点券经济不可用。请安装或修复 PlayerPoints。",
            "&cNot enough gold." to "&c金币不足。",
            "&cNot enough points." to "&c点券不足。",
            "&cNot enough stored crops." to "&c仓库中的作物数量不足。",
            "&cCrop not found." to "&c未找到该作物。",
            "&cPlayer state not found." to "&c未找到玩家状态。"
        )

        fun load(file: File): MessageBundle {
            return MessageBundle(YamlConfiguration.loadConfiguration(file))
        }
    }
}
