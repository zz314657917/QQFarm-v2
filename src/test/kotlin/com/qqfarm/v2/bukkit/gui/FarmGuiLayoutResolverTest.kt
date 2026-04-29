package com.qqfarm.v2.bukkit.gui

import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.domain.FarmRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FarmGuiLayoutResolverTest {

    private val rules = FarmRules(
        initialUnlockedLands = 2,
        maxLands = 5,
        warehouseBaseCapacity = 16,
        fertilizerMinutesPerPurchase = 5,
        fertilizerGrowthReductionPercent = 20,
        landUnlockBaseGold = 100,
        landUnlockGoldStep = 50,
        landUnlockBasePoints = 2,
        landUnlockPointsStep = 1
    )

    @Test
    fun `visible land indexes include unlocked lands and only next locked land`() {
        val state = FarmEngine(rules).createNewPlayer(uuid = "player-1", name = "Steve")

        val visible = FarmGuiLayoutResolver.visibleLandIndexes(
            state = state,
            configuredSlots = listOf(10, 11, 12, 13, 14)
        )

        assertEquals(listOf(0, 1, 2), visible)
    }

    @Test
    fun `visible land indexes grow by one after unlocking next land`() {
        val engine = FarmEngine(rules)
        val state = engine.unlockNextLand(engine.createNewPlayer(uuid = "player-1", name = "Steve"))

        val visible = FarmGuiLayoutResolver.visibleLandIndexes(
            state = state,
            configuredSlots = listOf(10, 11, 12, 13, 14)
        )

        assertEquals(listOf(0, 1, 2, 3), visible)
    }

    @Test
    fun `resolve land index by slot uses configured slot order`() {
        val state = FarmEngine(rules).createNewPlayer(uuid = "player-1", name = "Steve")

        val landIndex = FarmGuiLayoutResolver.resolveLandIndexBySlot(
            state = state,
            slot = 20,
            configuredSlots = listOf(30, 20, 10, 40, 50)
        )

        assertEquals(1, landIndex)
    }
}
