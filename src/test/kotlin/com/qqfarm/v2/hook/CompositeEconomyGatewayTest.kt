package com.qqfarm.v2.hook

import com.qqfarm.v2.application.port.FarmEconomyGateway
import com.qqfarm.v2.infrastructure.hook.CompositeEconomyGateway
import com.qqfarm.v2.infrastructure.hook.GoldGateway
import com.qqfarm.v2.infrastructure.hook.PointsGateway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompositeEconomyGatewayTest {

    @Test
    fun `gateway reports disabled states when providers are missing`() {
        val gateway = CompositeEconomyGateway(
            goldGateway = FakeGoldGateway(enabled = false, gold = 0),
            pointsGateway = FakePointsGateway(enabled = false, points = 0)
        )

        assertFalse(gateway.isGoldEnabled())
        assertFalse(gateway.isPointsEnabled())
        assertEquals(0, gateway.getGold("player-1"))
        assertEquals(0, gateway.getPoints("player-1"))
        assertFalse(gateway.withdrawGold("player-1", 1))
        assertFalse(gateway.withdrawPoints("player-1", 1))
    }

    @Test
    fun `gateway delegates to available providers`() {
        val gateway = CompositeEconomyGateway(
            goldGateway = FakeGoldGateway(enabled = true, gold = 100),
            pointsGateway = FakePointsGateway(enabled = true, points = 5)
        )

        assertTrue(gateway.withdrawGold("player-1", 20))
        assertTrue(gateway.depositGold("player-1", 5))
        assertTrue(gateway.withdrawPoints("player-1", 2))
        assertTrue(gateway.depositPoints("player-1", 1))
        assertEquals(85, gateway.getGold("player-1"))
        assertEquals(4, gateway.getPoints("player-1"))
    }

    @Test
    fun `gateway treats provider failures as failed operations`() {
        val gateway = CompositeEconomyGateway(
            goldGateway = FakeGoldGateway(enabled = true, gold = 100, failWrites = true),
            pointsGateway = FakePointsGateway(enabled = true, points = 5, failWrites = true)
        )

        assertFalse(gateway.withdrawGold("player-1", 20))
        assertFalse(gateway.depositGold("player-1", 5))
        assertFalse(gateway.withdrawPoints("player-1", 2))
        assertFalse(gateway.depositPoints("player-1", 1))
        assertEquals(100, gateway.getGold("player-1"))
        assertEquals(5, gateway.getPoints("player-1"))
    }

    private class FakeGoldGateway(
        override val enabled: Boolean,
        private var gold: Long,
        private val failWrites: Boolean = false
    ) : GoldGateway {

        override fun balance(uuid: String): Long = gold

        override fun withdraw(uuid: String, amount: Long): Boolean {
            if (!enabled || failWrites || gold < amount) {
                return false
            }
            gold -= amount
            return true
        }

        override fun deposit(uuid: String, amount: Long): Boolean {
            if (!enabled || failWrites) {
                return false
            }
            gold += amount
            return true
        }
    }

    private class FakePointsGateway(
        override val enabled: Boolean,
        private var points: Int,
        private val failWrites: Boolean = false
    ) : PointsGateway {

        override fun balance(uuid: String): Int = points

        override fun withdraw(uuid: String, amount: Int): Boolean {
            if (!enabled || failWrites || points < amount) {
                return false
            }
            points -= amount
            return true
        }

        override fun deposit(uuid: String, amount: Int): Boolean {
            if (!enabled || failWrites) {
                return false
            }
            points += amount
            return true
        }
    }
}
