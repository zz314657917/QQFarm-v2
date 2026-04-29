package com.qqfarm.v2.infrastructure.hook

import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import java.util.UUID

class VaultGoldGateway : GoldGateway {

    private val economy: Economy? by lazy {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            null
        } else {
            Bukkit.getServicesManager().getRegistration(Economy::class.java)?.provider
        }
    }

    override val enabled: Boolean
        get() = economy != null

    override fun balance(uuid: String): Long {
        val player = offlinePlayer(uuid) ?: return 0L
        return economy?.getBalance(player)?.toLong() ?: 0L
    }

    override fun withdraw(uuid: String, amount: Long): Boolean {
        val player = offlinePlayer(uuid) ?: return false
        val response = economy?.withdrawPlayer(player, amount.toDouble()) ?: return false
        return response.transactionSuccess()
    }

    override fun deposit(uuid: String, amount: Long): Boolean {
        val player = offlinePlayer(uuid) ?: return false
        val response = economy?.depositPlayer(player, amount.toDouble()) ?: return false
        return response.transactionSuccess()
    }

    private fun offlinePlayer(uuid: String): OfflinePlayer? {
        return runCatching { Bukkit.getOfflinePlayer(UUID.fromString(uuid)) }.getOrNull()
    }
}
