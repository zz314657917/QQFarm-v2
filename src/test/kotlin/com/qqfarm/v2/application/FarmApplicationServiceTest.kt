package com.qqfarm.v2.application

import com.qqfarm.v2.application.port.FarmEconomyGateway
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.config.FriendConfig
import com.qqfarm.v2.config.StealConfig
import com.qqfarm.v2.config.TaskConfig
import com.qqfarm.v2.domain.CropDefinition
import com.qqfarm.v2.domain.CropState
import com.qqfarm.v2.domain.DailyTaskDefinition
import com.qqfarm.v2.domain.DailyTaskType
import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.domain.FarmEventType
import com.qqfarm.v2.domain.FarmRules
import com.qqfarm.v2.domain.FriendState
import com.qqfarm.v2.domain.PlayerFarmState
import com.qqfarm.v2.domain.PlayerStats
import com.qqfarm.v2.domain.TaskReward
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FarmApplicationServiceTest {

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

    private val taskConfig = TaskConfig(
        enabled = true,
        resetHour = 0,
        dailyTasks = listOf(
            DailyTaskDefinition(
                id = "plant-once",
                name = "Plant once",
                type = DailyTaskType.PLANT,
                target = 1,
                reward = TaskReward(gold = 30, exp = 20, seeds = mapOf("wheat" to 2)),
                icon = "WHEAT"
            ),
            DailyTaskDefinition(
                id = "harvest-once",
                name = "Harvest once",
                type = DailyTaskType.HARVEST,
                target = 1,
                reward = TaskReward(exp = 10),
                icon = "CHEST"
            ),
            DailyTaskDefinition(
                id = "sell-two",
                name = "Sell two",
                type = DailyTaskType.SELL,
                target = 2,
                reward = TaskReward(gold = 12),
                icon = "EMERALD"
            ),
            DailyTaskDefinition(
                id = "steal-once",
                name = "Steal once",
                type = DailyTaskType.STEAL,
                target = 1,
                reward = TaskReward(seeds = mapOf("wheat" to 1)),
                icon = "GOLD_INGOT"
            )
        )
    )

    @Test
    fun `buy seed with gold charges vault side and persists seed bag`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 100, points = 0)
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        service.loadOrCreate(uuid = "player-1", name = "Alex")
        val updated = service.buySeeds(uuid = "player-1", cropId = "wheat", amount = 2, currency = CurrencyType.GOLD)

        assertEquals(2, updated.seedBag["wheat"])
        assertEquals(80, economy.gold)
        assertEquals(20L, updated.stats.totalSpentGold)
    }

    @Test
    fun `buy seed with points fails when hook is unavailable`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 100, points = 0, pointsEnabled = false)
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        service.loadOrCreate(uuid = "player-1", name = "Alex")
        val outcome = service.tryBuySeeds(uuid = "player-1", cropId = "wheat", amount = 1, currency = CurrencyType.POINTS)

        assertFalse(outcome.success)
        assertEquals("points-disabled", outcome.reason)
    }

    @Test
    fun `sell warehouse crop deposits gold and updates stats`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 0, points = 0)
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        repo.save(
            FarmEngine(rules).createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(warehouse = mapOf("wheat" to 5))
        )

        val updated = service.sellCrop(uuid = "player-1", cropId = "wheat", amount = 4)

        assertEquals(1, updated.warehouse["wheat"])
        assertEquals(24, economy.gold)
        assertEquals(24L, updated.stats.totalEarnedGold)
    }

    @Test
    fun `buy fertilizer with points adds stock to player state`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 0, points = 10)
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex"))

        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val updated = service.buyFertilizer(uuid = "player-1", currency = CurrencyType.POINTS, amount = 2, now = 60_000L)

        assertEquals(8, economy.points)
        assertEquals(10L, service.remainingFertilizerMinutes(updated, 60_000L))
    }

    @Test
    fun `give fertilizer minutes stacks onto remaining stock`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(fertilizerUntil = 10 * 60_000L)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val updated = service.giveFertilizerMinutes(uuid = "player-1", minutes = 15L, now = 2 * 60_000L)

        assertEquals(23L, service.remainingFertilizerMinutes(updated, 2 * 60_000L))
    }

    @Test
    fun `take fertilizer minutes clamps remaining stock at zero`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(fertilizerUntil = 12 * 60_000L)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val updated = service.takeFertilizerMinutes(uuid = "player-1", minutes = 20L, now = 2 * 60_000L)

        assertEquals(0L, service.remainingFertilizerMinutes(updated, 2 * 60_000L))
    }

    @Test
    fun `set fertilizer minutes overwrites remaining stock and allows zero`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(fertilizerUntil = 12 * 60_000L)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val reset = service.setFertilizerMinutes(uuid = "player-1", minutes = 0L, now = 2 * 60_000L)
        val updated = service.setFertilizerMinutes(uuid = "player-1", minutes = 7L, now = 2 * 60_000L)

        assertEquals(0L, service.remainingFertilizerMinutes(reset, 2 * 60_000L))
        assertEquals(7L, service.remainingFertilizerMinutes(updated, 2 * 60_000L))
    }

    @Test
    fun `use fertilizer consumes stock and updates crop`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 0, points = 10)
        val engine = FarmEngine(rules)
        val planted = engine.plant(
            state = engine.buyFertilizer(
                engine.createNewPlayer(uuid = "player-1", name = "Alex").withSeed("wheat", 1),
                amount = 1,
                now = 60_000L
            ),
            landIndex = 0,
            definition = wheat,
            now = 0L
        )
        repo.save(planted)

        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val updated = service.useFertilizer(
            uuid = "player-1",
            landIndex = 0,
            mode = FertilizerMode.BASIC,
            now = 60_000L
        )

        assertEquals(0L, updated.fertilizerUntil)
        assertEquals(972_000L, updated.lands[0].crop!!.readyAt)
    }

    @Test
    fun `unlock next land charges configured gold cost`() {
        val repo = InMemoryRepository()
        val economy = FakeEconomyGateway(gold = 500, points = 0)
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        service.loadOrCreate(uuid = "player-1", name = "Alex")
        val updated = service.unlockNextLand(uuid = "player-1", currency = CurrencyType.GOLD)

        assertEquals(3, updated.unlockedLandCount())
        assertEquals(400, economy.gold)
    }

    @Test
    fun `plant and harvest update persisted farm state`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex").withSeed("wheat", 1))

        val planted = service.plantCrop(uuid = "player-1", landIndex = 0, cropId = "wheat", now = 0L)
        val harvested = service.harvestCrop(uuid = "player-1", landIndex = 0, now = 1_200_000L)

        assertEquals("wheat", planted.lands[0].crop!!.cropId)
        assertEquals(3, harvested.warehouse["wheat"])
        assertEquals(1, harvested.stats.totalHarvests)
    }

    @Test
    fun `harvest all mature collects every mature land into warehouse`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                lands = listOf(
                    engine.createNewPlayer("temp", "temp").lands[0].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10L, 2_400_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[1].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10_000L, 20_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[2].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10L, 1_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[3].copy(unlocked = false, crop = null)
                )
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val result = service.harvestAllMature(uuid = "player-1", now = 100L)

        assertEquals(2, result.harvestedLands)
        assertEquals(6, result.totalYield)
        assertEquals(6, result.state.warehouse["wheat"])
        assertEquals(2, result.state.stats.totalHarvests)
        assertEquals(null, result.state.lands[0].crop)
        assertEquals("wheat", result.state.lands[1].crop?.cropId)
        assertEquals(null, result.state.lands[2].crop)
    }

    @Test
    fun `harvest all mature fails when no crop is ready`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                lands = listOf(
                    engine.createNewPlayer("temp", "temp").lands[0].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10_000L, 20_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[1].copy(unlocked = true, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[2].copy(unlocked = false, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[3].copy(unlocked = false, crop = null)
                )
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val error = kotlin.runCatching {
            service.harvestAllMature(uuid = "player-1", now = 100L)
        }.exceptionOrNull()

        assertEquals("no-mature-crops", error?.message)
    }

    @Test
    fun `buy seed fails when player level is below crop requirement`() {
        val repo = InMemoryRepository()
        val advancedCrop = wheat.copy(id = "pumpkin", requiredLevel = 3)
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = FakeEconomyGateway(gold = 100, points = 0),
            cropDefinitions = mapOf("pumpkin" to advancedCrop)
        )

        service.loadOrCreate(uuid = "player-1", name = "Alex")
        val result = service.tryBuySeeds(uuid = "player-1", cropId = "pumpkin", amount = 1, currency = CurrencyType.GOLD)

        assertFalse(result.success)
        assertEquals("error.level-insufficient-buy", result.reason)
    }

    @Test
    fun `plant crop fails when player level is below crop requirement even with owned seeds`() {
        val repo = InMemoryRepository()
        val advancedCrop = wheat.copy(id = "pumpkin", requiredLevel = 3)
        repo.save(
            FarmEngine(rules).createNewPlayer(uuid = "player-1", name = "Alex")
                .withSeed("pumpkin", 1)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = FarmEngine(rules),
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("pumpkin" to advancedCrop)
        )

        val error = kotlin.runCatching {
            service.plantCrop(uuid = "player-1", landIndex = 0, cropId = "pumpkin", now = 0L)
        }.exceptionOrNull()

        assertEquals("error.level-insufficient-plant", error?.message)
    }

    @Test
    fun `harvest grants exp and level progression`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(exp = 98)
                .withSeed("wheat", 1)
        )

        service.plantCrop(uuid = "player-1", landIndex = 0, cropId = "wheat", now = 0L)
        val harvested = service.harvestCrop(uuid = "player-1", landIndex = 0, now = 1_200_000L)

        assertEquals(2, harvested.level)
        assertEquals(1, harvested.exp)
    }

    @Test
    fun `refresh player normalizes expired fertilizer and persists state`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(fertilizerUntil = 1L)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val refreshed = service.refreshPlayer(uuid = "player-1", name = "Alex", now = 2L)

        assertEquals(0L, refreshed.fertilizerUntil)
        assertEquals(0L, repo.load("player-1")!!.fertilizerUntil)
    }

    @Test
    fun `plant first available uses seed bag across multiple lands`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(
                    lands = listOf(
                        engine.createNewPlayer("temp", "temp").lands[0].copy(unlocked = true, crop = null),
                        engine.createNewPlayer("temp", "temp").lands[1].copy(unlocked = true, crop = null),
                        engine.createNewPlayer("temp", "temp").lands[2].copy(unlocked = true, crop = null),
                        engine.createNewPlayer("temp", "temp").lands[3].copy(unlocked = false, crop = null)
                    )
                )
                .withSeed("wheat", 3)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val (updated, planted) = service.plantFirstAvailable("player-1", "wheat", 3, 0L)

        assertEquals(3, planted)
        assertEquals(3, updated.lands.count { it.crop?.cropId == "wheat" })
        assertFalse(updated.seedBag.containsKey("wheat"))
    }

    @Test
    fun `send friend request stores request on both players and target event`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex"))
        repo.save(engine.createNewPlayer(uuid = "player-2", name = "Steve"))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            friendConfig = FriendConfig(maxFriends = 10, allowOfflineVisit = true, requestExpireDays = 7),
            stealConfig = StealConfig()
        )

        service.sendFriendRequest(
            fromUuid = "player-1",
            fromName = "Alex",
            targetUuid = "player-2",
            targetName = "Steve",
            now = 1_000L
        )

        val sender = repo.load("player-1")!!
        val target = repo.load("player-2")!!
        assertEquals(listOf("player-2"), sender.friendState.outgoingRequests.map { it.toUuid })
        assertEquals(listOf("player-1"), target.friendState.incomingRequests.map { it.fromUuid })
        assertEquals(FarmEventType.FRIEND_REQUEST_RECEIVED, target.farmEvents.single().type)
    }

    @Test
    fun `accept friend request creates friendship on both sides and clears pending request`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                friendState = FriendState(
                    incomingRequests = listOf(com.qqfarm.v2.domain.FriendRequestState(fromUuid = "player-2", toUuid = "player-1", createdAt = 100L))
                )
            )
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-2", name = "Steve").copy(
                friendState = FriendState(
                    outgoingRequests = listOf(com.qqfarm.v2.domain.FriendRequestState(fromUuid = "player-2", toUuid = "player-1", createdAt = 100L))
                )
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            friendConfig = FriendConfig(maxFriends = 10, allowOfflineVisit = true, requestExpireDays = 7),
            stealConfig = StealConfig()
        )

        service.acceptFriendRequest(
            ownerUuid = "player-1",
            requesterUuid = "player-2",
            now = 2_000L
        )

        val owner = repo.load("player-1")!!
        val requester = repo.load("player-2")!!
        assertEquals(setOf("player-2"), owner.friendState.friends)
        assertEquals(setOf("player-1"), requester.friendState.friends)
        assertTrue(owner.friendState.incomingRequests.isEmpty())
        assertTrue(requester.friendState.outgoingRequests.isEmpty())
        assertEquals(FarmEventType.FRIEND_REQUEST_ACCEPTED, owner.farmEvents.first().type)
        assertEquals(FarmEventType.FRIEND_REQUEST_ACCEPTED, requester.farmEvents.first().type)
    }

    @Test
    fun `steal crop transfers yield to visitor warehouse and clears owner land without harvest stats`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                friendState = FriendState(friends = setOf("player-2"))
            )
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-2", name = "Steve").copy(
                friendState = FriendState(friends = setOf("player-1")),
                lands = listOf(
                    engine.createNewPlayer("temp", "temp").lands[0].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10L, 2_400_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[1].copy(unlocked = true, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[2].copy(unlocked = false, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[3].copy(unlocked = false, crop = null)
                )
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            friendConfig = FriendConfig(maxFriends = 10, allowOfflineVisit = true, requestExpireDays = 7),
            stealConfig = StealConfig(
                dailyLimit = 20,
                ownerCooldownSeconds = 300,
                maxStealRatio = 1.0,
                singleStealMin = 1,
                singleStealMax = 3
            )
        )

        val visitor = service.stealCrop(
            visitorUuid = "player-1",
            ownerUuid = "player-2",
            landIndex = 0,
            now = 500L
        )

        val owner = repo.load("player-2")!!
        assertEquals(3, visitor.warehouse["wheat"])
        assertEquals(0, visitor.stats.totalHarvests)
        assertNull(owner.lands[0].crop)
        assertEquals(FarmEventType.STEAL_SUCCESS, owner.farmEvents.single().type)
    }

    @Test
    fun `daily task progress follows real actions and reward can only be claimed once`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        val economy = FakeEconomyGateway(gold = 0, points = 0)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .copy(friendState = FriendState(friends = setOf("player-2")))
                .withSeed("wheat", 1)
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-2", name = "Steve").copy(
                friendState = FriendState(friends = setOf("player-1")),
                lands = listOf(
                    engine.createNewPlayer("temp", "temp").lands[0].copy(
                        unlocked = true,
                        crop = CropState("wheat", 0L, 10L, 2_400_000L)
                    ),
                    engine.createNewPlayer("temp", "temp").lands[1].copy(unlocked = true, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[2].copy(unlocked = false, crop = null),
                    engine.createNewPlayer("temp", "temp").lands[3].copy(unlocked = false, crop = null)
                )
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat),
            friendConfig = FriendConfig(maxFriends = 10, allowOfflineVisit = true, requestExpireDays = 7),
            stealConfig = StealConfig(
                dailyLimit = 20,
                ownerCooldownSeconds = 300,
                maxStealRatio = 1.0,
                singleStealMin = 1,
                singleStealMax = 3
            ),
            taskConfig = taskConfig
        )

        service.plantCrop(uuid = "player-1", landIndex = 0, cropId = "wheat", now = 0L)
        service.harvestCrop(uuid = "player-1", landIndex = 0, now = 1_200_000L)
        service.sellCrop(uuid = "player-1", cropId = "wheat", amount = 2, now = 1_200_000L)
        service.stealCrop(
            visitorUuid = "player-1",
            ownerUuid = "player-2",
            landIndex = 0,
            now = 1_200_001L
        )

        val board = service.getDailyTaskBoard(uuid = "player-1", name = "Alex", now = 1_200_001L)

        assertEquals(4, board.tasks.size)
        assertEquals(4, board.completedCount)
        assertEquals(0, board.claimedCount)
        assertTask(board, "plant-once", current = 1, completed = true, claimed = false)
        assertTask(board, "harvest-once", current = 1, completed = true, claimed = false)
        assertTask(board, "sell-two", current = 2, completed = true, claimed = false)
        assertTask(board, "steal-once", current = 1, completed = true, claimed = false)

        val claimed = service.claimDailyTaskReward(
            uuid = "player-1",
            name = "Alex",
            taskId = "plant-once",
            now = 1_200_001L
        )
        val claimedBoard = service.getDailyTaskBoard(uuid = "player-1", name = "Alex", now = 1_200_001L)
        val error = kotlin.runCatching {
            service.claimDailyTaskReward(
                uuid = "player-1",
                name = "Alex",
                taskId = "plant-once",
                now = 1_200_001L
            )
        }.exceptionOrNull()

        assertEquals(42, economy.gold)
        assertEquals(23, claimed.exp)
        assertEquals(2, claimed.seedBag["wheat"])
        assertTask(claimedBoard, "plant-once", current = 1, completed = true, claimed = true)
        assertEquals(1, claimedBoard.claimedCount)
        assertEquals("task-already-claimed", error?.message)
    }

    @Test
    fun `daily task state resets after local day rollover`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .withSeed("wheat", 1)
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            taskConfig = taskConfig
        )
        val dayOne = 12L * 60L * 60L * 1000L
        val dayTwo = dayOne + 24L * 60L * 60L * 1000L

        service.plantCrop(uuid = "player-1", landIndex = 0, cropId = "wheat", now = dayOne)
        service.claimDailyTaskReward(uuid = "player-1", name = "Alex", taskId = "plant-once", now = dayOne)

        val resetBoard = service.getDailyTaskBoard(uuid = "player-1", name = "Alex", now = dayTwo)

        assertTask(resetBoard, "plant-once", current = 0, completed = false, claimed = false)
        assertEquals(0, resetBoard.claimedCount)
        assertEquals(dayTwo, repo.load("player-1")!!.taskState.lastResetAt)
    }

    @Test
    fun `ranking sorts by configured category and keeps stable tie order`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Bob").copy(
                level = 5,
                stats = PlayerStats(totalHarvests = 10, totalEarnedGold = 50)
            )
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-2", name = "Alex").copy(
                level = 5,
                stats = PlayerStats(totalHarvests = 8, totalEarnedGold = 100)
            )
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-3", name = "Steve").copy(
                level = 3,
                stats = PlayerStats(totalHarvests = 5, totalEarnedGold = 100)
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        val levelRank = service.getRanking(RankingCategory.LEVEL)
        val goldRank = service.getRanking(RankingCategory.GOLD_EARNED)
        val harvestRank = service.getRanking(RankingCategory.HARVEST)

        assertEquals(listOf("Alex", "Bob", "Steve"), levelRank.map { it.name })
        assertEquals(listOf("Alex", "Steve", "Bob"), goldRank.map { it.name })
        assertEquals(listOf("Bob", "Alex", "Steve"), harvestRank.map { it.name })
        assertEquals(listOf(1, 2, 3), harvestRank.map { it.rank })

        val goldPage = service.getRankingPage(RankingCategory.GOLD_EARNED, page = 0, pageSize = 2, selfUuid = "player-1")
        assertEquals(listOf("Alex", "Steve"), goldPage.entries.map { it.name })
        assertEquals(3, goldPage.selfRank?.rank)
        assertEquals(1, goldPage.maxPage)
    }

    @Test
    fun `ranking reuses cached snapshot until service mutates state`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                warehouse = mapOf("wheat" to 2),
                stats = PlayerStats(totalEarnedGold = 10)
            )
        )
        val economy = FakeEconomyGateway(gold = 0, points = 0)
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = economy,
            cropDefinitions = mapOf("wheat" to wheat)
        )

        assertEquals(listOf("Alex"), service.getRanking(RankingCategory.GOLD_EARNED).map { it.name })
        assertEquals(listOf("Alex"), service.getRanking(RankingCategory.GOLD_EARNED).map { it.name })
        assertEquals(1, repo.loadAllCount)

        service.sellCrop(uuid = "player-1", cropId = "wheat", amount = 1)
        assertEquals(listOf(16L), service.getRanking(RankingCategory.GOLD_EARNED).map { it.value })
        assertEquals(2, repo.loadAllCount)
    }

    @Test
    fun `ranking refresh failure keeps last successful snapshot`() {
        val repo = FlakyLoadAllRepository(failAfterLoadAllCount = 1)
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(level = 3))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            rankingCacheMillis = 1L
        )

        assertEquals(listOf("Alex"), service.getRanking(RankingCategory.LEVEL).map { it.name })
        Thread.sleep(5L)
        assertEquals(listOf("Alex"), service.getRanking(RankingCategory.LEVEL).map { it.name })
        assertEquals(2, repo.loadAllCount)
    }

    @Test
    fun `known player index resolves names case insensitively without repeated full scans`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex"))
        repo.save(engine.createNewPlayer(uuid = "player-2", name = "Steve"))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        service.refreshKnownPlayerIndex()

        assertEquals("player-1", service.findKnownPlayerByName("alex")?.uuid)
        assertEquals("Steve", service.findKnownPlayerByName("STEVE")?.name)
        assertEquals(null, service.findKnownPlayerByName("Missing"))
        assertEquals(1, repo.loadAllCount)
    }

    @Test
    fun `known player lookup does not scan repository synchronously`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex"))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        assertNull(service.findKnownPlayerByName("alex"))
        assertEquals(0, repo.loadAllCount)
    }

    @Test
    fun `ranking page reads cached snapshot without triggering repository scan`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(level = 3))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        assertEquals(emptyList<String>(), service.getRankingPage(RankingCategory.LEVEL, page = 0, pageSize = 5).entries.map { it.name })
        assertEquals(0, repo.loadAllCount)

        service.refreshRankingSnapshot(RankingCategory.LEVEL)

        assertEquals(listOf("Alex"), service.getRankingPage(RankingCategory.LEVEL, page = 0, pageSize = 5).entries.map { it.name })
        assertEquals(1, repo.loadAllCount)
    }

    @Test
    fun `ranking refresh snapshots loads repository once for every category`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(level = 3))
        repo.save(engine.createNewPlayer(uuid = "player-2", name = "Bob").copy(level = 5))
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )

        service.refreshRankingSnapshots()

        assertEquals(1, repo.loadAllCount)
        assertEquals(listOf("Bob", "Alex"), service.getRankingPage(RankingCategory.LEVEL, page = 0, pageSize = 5).entries.map { it.name })
    }

    @Test
    fun `ranking page keeps last snapshot after mutation until background refresh`() {
        val repo = CountingRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                warehouse = mapOf("wheat" to 2),
                stats = PlayerStats(totalEarnedGold = 10)
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat)
        )
        service.refreshRankingSnapshot(RankingCategory.GOLD_EARNED)

        service.sellCrop(uuid = "player-1", cropId = "wheat", amount = 1)

        val stalePage = service.getRankingPage(RankingCategory.GOLD_EARNED, page = 0, pageSize = 5)
        assertEquals(listOf("Alex"), stalePage.entries.map { it.name })
        assertEquals(listOf(10L), stalePage.entries.map { it.value })
        assertEquals(1, repo.loadAllCount)

        service.refreshRankingSnapshot(RankingCategory.GOLD_EARNED)

        assertEquals(listOf(16L), service.getRankingPage(RankingCategory.GOLD_EARNED, page = 0, pageSize = 5).entries.map { it.value })
        assertEquals(2, repo.loadAllCount)
    }

    @Test
    fun `load visit target rejects offline friend when config forbids offline visit`() {
        val repo = InMemoryRepository()
        val engine = FarmEngine(rules)
        repo.save(
            engine.createNewPlayer(uuid = "player-1", name = "Alex").copy(
                friendState = FriendState(friends = setOf("player-2"))
            )
        )
        repo.save(
            engine.createNewPlayer(uuid = "player-2", name = "Steve").copy(
                friendState = FriendState(friends = setOf("player-1"))
            )
        )
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = FakeEconomyGateway(gold = 0, points = 0),
            cropDefinitions = mapOf("wheat" to wheat),
            friendConfig = FriendConfig(maxFriends = 10, allowOfflineVisit = false, requestExpireDays = 7),
            stealConfig = StealConfig()
        )

        val error = kotlin.runCatching {
            service.loadVisitTarget(
                visitorUuid = "player-1",
                visitorName = "Alex",
                ownerUuid = "player-2",
                ownerName = "Steve",
                ownerOnline = false,
                now = 3_000L
            )
        }.exceptionOrNull()

        assertEquals("friend-offline-visit-disabled", error?.message)
    }

    private fun assertTask(
        board: DailyTaskBoard,
        taskId: String,
        current: Int,
        completed: Boolean,
        claimed: Boolean
    ) {
        val entry = board.tasks.first { it.definition.id == taskId }
        assertEquals(current, entry.current)
        assertEquals(completed, entry.completed)
        assertEquals(claimed, entry.claimed)
    }

    private class InMemoryRepository : FarmRepository {
        private val states = LinkedHashMap<String, PlayerFarmState>()

        override fun load(uuid: String): PlayerFarmState? = states[uuid]

        override fun loadAll(): List<PlayerFarmState> = states.values.toList()

        override fun save(state: PlayerFarmState) {
            states[state.uuid] = state
        }

        override fun delete(uuid: String) {
            states.remove(uuid)
        }
    }

    private class CountingRepository : FarmRepository {
        private val states = LinkedHashMap<String, PlayerFarmState>()
        var loadAllCount = 0
            private set

        override fun load(uuid: String): PlayerFarmState? = states[uuid]

        override fun loadAll(): List<PlayerFarmState> {
            loadAllCount++
            return states.values.toList()
        }

        override fun save(state: PlayerFarmState) {
            states[state.uuid] = state
        }

        override fun delete(uuid: String) {
            states.remove(uuid)
        }
    }

    private class FlakyLoadAllRepository(
        private val failAfterLoadAllCount: Int
    ) : FarmRepository {
        private val states = LinkedHashMap<String, PlayerFarmState>()
        var loadAllCount = 0
            private set

        override fun load(uuid: String): PlayerFarmState? = states[uuid]

        override fun loadAll(): List<PlayerFarmState> {
            loadAllCount++
            check(loadAllCount <= failAfterLoadAllCount) { "load-all-failed" }
            return states.values.toList()
        }

        override fun save(state: PlayerFarmState) {
            states[state.uuid] = state
        }

        override fun delete(uuid: String) {
            states.remove(uuid)
        }
    }

    private class FakeEconomyGateway(
        var gold: Long,
        var points: Int,
        private val goldEnabled: Boolean = true,
        private val pointsEnabled: Boolean = true
    ) : FarmEconomyGateway {

        override fun isGoldEnabled(): Boolean = goldEnabled

        override fun isPointsEnabled(): Boolean = pointsEnabled

        override fun getGold(uuid: String): Long = gold

        override fun getPoints(uuid: String): Int = points

        override fun withdrawGold(uuid: String, amount: Long): Boolean {
            if (!goldEnabled || gold < amount) {
                return false
            }
            gold -= amount
            return true
        }

        override fun depositGold(uuid: String, amount: Long): Boolean {
            if (!goldEnabled) {
                return false
            }
            gold += amount
            return true
        }

        override fun withdrawPoints(uuid: String, amount: Int): Boolean {
            if (!pointsEnabled || points < amount) {
                return false
            }
            points -= amount
            return true
        }

        override fun depositPoints(uuid: String, amount: Int): Boolean {
            if (!pointsEnabled) {
                return false
            }
            points += amount
            return true
        }
    }
}
