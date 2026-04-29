package com.qqfarm.v2.infrastructure.hook

import org.black_ixx.playerpoints.PlayerPoints
import java.util.UUID

class PlayerPointsGateway : PointsGateway {

    private val plugin: PlayerPoints? by lazy {
        PlayerPoints.getPlugin(PlayerPoints::class.java)
    }

    override val enabled: Boolean
        get() = plugin != null

    override fun balance(uuid: String): Int {
        val parsed = parseUuid(uuid) ?: return 0
        return plugin?.api?.look(parsed) ?: 0
    }

    override fun withdraw(uuid: String, amount: Int): Boolean {
        val parsed = parseUuid(uuid) ?: return false
        return runCatching {
            plugin?.api?.take(parsed, amount)
            true
        }.getOrDefault(false)
    }

    override fun deposit(uuid: String, amount: Int): Boolean {
        val parsed = parseUuid(uuid) ?: return false
        return runCatching {
            plugin?.api?.give(parsed, amount)
            true
        }.getOrDefault(false)
    }

    private fun parseUuid(uuid: String): UUID? {
        return runCatching { UUID.fromString(uuid) }.getOrNull()
    }
}
