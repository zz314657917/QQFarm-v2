package com.qqfarm.v2.infrastructure.hook

import com.qqfarm.v2.application.port.FarmEconomyGateway

class CompositeEconomyGateway(
    private val goldGateway: GoldGateway,
    private val pointsGateway: PointsGateway
) : FarmEconomyGateway {

    override fun isGoldEnabled(): Boolean = goldGateway.enabled

    override fun isPointsEnabled(): Boolean = pointsGateway.enabled

    override fun getGold(uuid: String): Long = if (goldGateway.enabled) goldGateway.balance(uuid) else 0L

    override fun getPoints(uuid: String): Int = if (pointsGateway.enabled) pointsGateway.balance(uuid) else 0

    override fun withdrawGold(uuid: String, amount: Long): Boolean {
        return goldGateway.enabled && goldGateway.withdraw(uuid, amount)
    }

    override fun depositGold(uuid: String, amount: Long): Boolean {
        return goldGateway.enabled && goldGateway.deposit(uuid, amount)
    }

    override fun withdrawPoints(uuid: String, amount: Int): Boolean {
        return pointsGateway.enabled && pointsGateway.withdraw(uuid, amount)
    }

    override fun depositPoints(uuid: String, amount: Int): Boolean {
        return pointsGateway.enabled && pointsGateway.deposit(uuid, amount)
    }
}
