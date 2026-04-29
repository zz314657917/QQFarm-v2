package com.qqfarm.v2.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FarmEngineTest {

    private val rules = FarmRules(
        initialUnlockedLands = 2,
        maxLands = 4,
        warehouseBaseCapacity = 16,
        fertilizerMinutesPerPurchase = 5,
        fertilizerGrowthReductionPercent = 20,
        landUnlockBaseGold = 100,
        landUnlockGoldStep = 50,
        landUnlockBasePoints = 2,
        landUnlockPointsStep = 1
    )

    private val wheat = CropDefinition(
        id = "wheat",
        displayName = "Wheat",
        seedGoldPrice = 10,
        seedPointPrice = 1,
        growMinutes = 20,
        witherMinutes = 10,
        sellGold = 6,
        requiredLevel = 1,
        yieldAmount = 3
    )

    private val engine = FarmEngine(rules)

    @Test
    fun `create new player uses configured defaults`() {
        val state = engine.createNewPlayer(uuid = "player-1", name = "Steve")

        assertEquals(2, state.unlockedLandCount())
        assertEquals(2, state.emptyUnlockedLandCount())
        assertEquals(4, state.lands.size)
        assertEquals(16, state.warehouseCapacity)
        assertTrue(state.lands[0].unlocked)
        assertFalse(state.lands[2].unlocked)
    }

    @Test
    fun `planting consumes seed and schedules crop lifecycle`() {
        val state = engine.createNewPlayer(uuid = "player-1", name = "Steve")
            .withSeed("wheat", 2)

        val planted = engine.plant(
            state = state,
            landIndex = 0,
            definition = wheat,
            now = 1_000L
        )

        assertEquals(1, planted.seedBag["wheat"])
        assertEquals(1, planted.emptyUnlockedLandCount())
        assertEquals(CropStage.SPROUT, planted.lands[0].crop!!.stageAt(1_000L))
        assertEquals(1_201_000L, planted.lands[0].crop!!.readyAt)
        assertEquals(1_801_000L, planted.lands[0].crop!!.witherAt)
    }

    @Test
    fun `buy fertilizer stores remaining fertilizer time`() {
        val state = engine.createNewPlayer(uuid = "player-1", name = "Steve")

        val bought = engine.buyFertilizer(state, amount = 2, now = 60_000L)

        assertEquals(660_000L, bought.fertilizerUntil)
        assertEquals(10L, engine.remainingFertilizerMillis(bought, 60_000L) / 60_000L)
    }

    @Test
    fun `using basic fertilizer consumes stock and shortens crop`() {
        val planted = engine.plant(
            state = engine.buyFertilizer(
                engine.createNewPlayer(uuid = "player-1", name = "Steve").withSeed("wheat", 1),
                amount = 1,
                now = 60_000L
            ),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )

        val fertilized = engine.useFertilizer(planted, landIndex = 0, now = 60_000L, instant = false)

        assertEquals(0L, fertilized.fertilizerUntil)
        assertEquals(972_000L, fertilized.lands[0].crop!!.readyAt)
        assertEquals(1_572_000L, fertilized.lands[0].crop!!.witherAt)
    }

    @Test
    fun `using instant fertilizer matures crop immediately`() {
        val planted = engine.plant(
            state = engine.buyFertilizer(
                engine.createNewPlayer(uuid = "player-1", name = "Steve").withSeed("wheat", 1),
                amount = 1,
                now = 60_000L
            ),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )

        val fertilized = engine.useFertilizer(planted, landIndex = 0, now = 60_000L, instant = true)

        assertEquals(CropStage.MATURE, fertilized.lands[0].crop!!.stageAt(60_000L))
        assertEquals(0L, fertilized.fertilizerUntil)
    }

    @Test
    fun `advance growth reaches mature then withered based on timestamps`() {
        val planted = engine.plant(
            state = engine.createNewPlayer(uuid = "player-1", name = "Steve").withSeed("wheat", 1),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )

        val mature = engine.refreshGrowth(planted, definitions = mapOf("wheat" to wheat), now = 1_200_000L)
        val withered = engine.refreshGrowth(mature, definitions = mapOf("wheat" to wheat), now = 1_800_001L)

        assertEquals(CropStage.MATURE, mature.lands[0].crop!!.stageAt(1_200_000L))
        assertEquals(CropStage.WITHERED, withered.lands[0].crop!!.stageAt(1_800_001L))
    }

    @Test
    fun `harvest moves yield into warehouse and increments stats`() {
        val planted = engine.plant(
            state = engine.createNewPlayer(uuid = "player-1", name = "Steve").withSeed("wheat", 1),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )
        val mature = engine.refreshGrowth(planted, definitions = mapOf("wheat" to wheat), now = 1_200_000L)

        val harvest = engine.harvest(mature, landIndex = 0, definition = wheat, now = 1_200_000L)

        assertEquals(3, harvest.state.warehouse["wheat"])
        assertEquals(1, harvest.state.stats.totalHarvests)
        assertEquals(3, harvest.amount)
        assertEquals(null, harvest.state.lands[0].crop)
    }

    @Test
    fun `unlock next land follows configured cost steps`() {
        val state = engine.createNewPlayer(uuid = "player-1", name = "Steve")

        val firstCost = engine.nextUnlockCost(state)
        val unlocked = engine.unlockNextLand(state)
        val secondCost = engine.nextUnlockCost(unlocked)

        assertEquals(100L, firstCost.gold)
        assertEquals(2, firstCost.points)
        assertEquals(3, unlocked.unlockedLandCount())
        assertEquals(150L, secondCost.gold)
        assertEquals(3, secondCost.points)
    }

    @Test
    fun `harvest grants experience and supports multi level up`() {
        val richCrop = CropDefinition(
            id = "legend",
            displayName = "Legend",
            seedGoldPrice = 10,
            seedPointPrice = 1,
            growMinutes = 20,
            witherMinutes = 10,
            sellGold = 6,
            requiredLevel = 4,
            yieldAmount = 80
        )
        val planted = engine.plant(
            state = engine.createNewPlayer(uuid = "player-1", name = "Steve")
                .copy(exp = 90, warehouseCapacity = 500)
                .withSeed("legend", 1),
            landIndex = 0,
            definition = richCrop,
            now = 0L
        )

        val harvest = engine.harvest(planted, landIndex = 0, definition = richCrop, now = 1_200_000L)

        assertEquals(3, harvest.state.level)
        assertEquals(110, harvest.state.exp)
    }

    @Test
    fun `exp progress percent uses current level threshold`() {
        val state = engine.createNewPlayer(uuid = "player-1", name = "Steve")
            .copy(level = 3, exp = 150)

        assertEquals(50, engine.expProgressPercent(state))
        assertEquals(300, engine.requiredExpForNextLevel(3))
    }

    @Test
    fun `refresh growth clears expired fertilizer state without changing crops`() {
        val planted = engine.plant(
            state = engine.createNewPlayer(uuid = "player-1", name = "Steve")
                .copy(fertilizerUntil = 60_000L)
                .withSeed("wheat", 1),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )

        val refreshed = engine.refreshGrowth(planted, definitions = mapOf("wheat" to wheat), now = 120_000L)

        assertEquals(0L, refreshed.fertilizerUntil)
        assertEquals(planted.lands[0].crop, refreshed.lands[0].crop)
    }
}
