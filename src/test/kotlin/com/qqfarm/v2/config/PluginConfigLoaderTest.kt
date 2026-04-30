package com.qqfarm.v2.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class PluginConfigLoaderTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `load reads gui layout overrides from gui folder`() {
        val configFile = tempDir.resolve("config.yml")
        configFile.writeText(
            """
            storage:
              type: yaml
              yaml-folder: playerdata
              mysql:
                lmcore-profile: "QQFarm"
            shop:
              fertilizer:
                gold-cost: 50
                point-cost: 1
            scheduler:
              growth-refresh-ticks: 100
            game:
              initial-unlocked-lands: 2
              max-lands: 24
              warehouse-base-capacity: 200
              fertilizer:
                minutes-per-purchase: 5
                growth-reduction-percent: 20
              progression:
                harvest-exp-formula: required-level-times-yield
                level-exp-base: 100
                level-exp-step: 100
              land-unlock:
                base-gold: 100
                gold-step: 50
                base-points: 2
                points-step: 1
            """.trimIndent()
        )
        val guiDir = tempDir.resolve("gui")
        guiDir.toFile().mkdirs()
        val breederFile = tempDir.resolve("breeder.yml")
        breederFile.writeText(
            """
            slots:
              default-open: 1
              max-slots: 3
              permission-slot-2: farm.slot.2
              permission-slot-3: farm.slot.3
            effects:
              guard:
                patterns: ["守护(\\d+)"]
                base-chance: 30
                multiplier: 0.7
                max-total: 95
              growth:
                patterns: ["生长(\\d+)"]
                per-level: 3
                max-total: 30
              yield:
                patterns: ["丰收(\\d+)"]
                per-level: 5
                max-total: 50
              sell:
                patterns: ["财运(\\d+)"]
                per-level: 5
                max-total: 50
              exp:
                patterns: ["历练(\\d+)"]
                per-level: 5
                max-total: 100
            events:
              max-recent: 50
            """.trimIndent()
        )
        val friendFile = tempDir.resolve("friend.yml")
        friendFile.writeText(
            """
            max-friends: 50
            allow-offline-visit: true
            request-expire-days: 7
            """.trimIndent()
        )
        val stealFile = tempDir.resolve("steal.yml")
        stealFile.writeText(
            """
            daily-limit: 20
            owner-cooldown-seconds: 300
            max-steal-ratio: 0.3
            single-steal-min: 1
            single-steal-max: 2
            """.trimIndent()
        )
        val tasksFile = tempDir.resolve("tasks.yml")
        tasksFile.writeText(
            """
            daily-tasks:
              enabled: true
              reset-hour: 3
              tasks:
                plant-task:
                  name: "Plant Task"
                  description:
                    - "Plant crops"
                  type: "PLANT"
                  target: 5
                  reward:
                    gold: 20
                    exp: 8
                    seeds:
                      wheat: 2
                  icon: "WHEAT"
            """.trimIndent()
        )
        guiDir.resolve("main.yml").writeText(
            """
            size: 45
            land-slots: [1, 2, 3, 4]
            seed-bag-slot: 36
            shop-slot: 37
            friend-slot: 38
            breeder-slot: 39
            stats-slot: 40
            harvest-all-slot: 41
            warehouse-slot: 43
            fertilizer-slot: 44
            """.trimIndent()
        )
        guiDir.resolve("shop.yml").writeText(
            """
            size: 45
            crop-slots: [10, 11, 12]
            seed-bag-slot: 0
            back-slot: 40
            fertilizer-slot: 44
            """.trimIndent()
        )
        guiDir.resolve("warehouse.yml").writeText(
            """
            size: 54
            item-slots: [0, 1, 2]
            back-slot: 49
            """.trimIndent()
        )
        guiDir.resolve("seed-bag.yml").writeText(
            """
            size: 45
            item-slots: [19, 20, 21]
            title-slot: 4
            back-slot: 40
            """.trimIndent()
        )
        guiDir.resolve("breeder.yml").writeText(
            """
            size: 54
            slot-items: [20, 22, 24]
            info-slot: 4
            summary-slot: 13
            back-slot: 49
            """.trimIndent()
        )
        guiDir.resolve("friend-list.yml").writeText(
            """
            size: 54
            friend-slots: [10, 11, 12]
            requests-slot: 45
            back-slot: 49
            """.trimIndent()
        )
        guiDir.resolve("friend-requests.yml").writeText(
            """
            size: 54
            request-slots: [10, 11, 12]
            back-slot: 49
            """.trimIndent()
        )
        guiDir.resolve("farm-events.yml").writeText(
            """
            size: 54
            event-slots: [10, 11, 12]
            previous-page-slot: 45
            next-page-slot: 53
            back-slot: 49
            """.trimIndent()
        )
        guiDir.resolve("task.yml").writeText(
            """
            size: 45
            task-slots: [10, 11, 12]
            summary-slot: 4
            back-slot: 40
            """.trimIndent()
        )
        guiDir.resolve("rank.yml").writeText(
            """
            size: 54
            entry-slots: [19, 20, 21]
            summary-slot: 4
            level-slot: 0
            gold-slot: 1
            harvest-slot: 2
            previous-page-slot: 45
            next-page-slot: 53
            back-slot: 49
            """.trimIndent()
        )

        val config = PluginConfigLoader.load(
            configFile.toFile(),
            guiDir.toFile(),
            breederFile.toFile(),
            friendFile.toFile(),
            stealFile.toFile(),
            tasksFile.toFile()
        )

        assertEquals(45, config.gui.main.size)
        assertEquals("QQFarm", config.storage.mysql.lmCoreProfile)
        assertEquals(listOf(1, 2, 3, 4), config.gui.main.landSlots)
        assertEquals(38, config.gui.main.friendSlot)
        assertEquals(39, config.gui.main.breederSlot)
        assertEquals(41, config.gui.main.harvestAllSlot)
        assertEquals(44, config.gui.main.fertilizerSlot)
        assertEquals(listOf(10, 11, 12), config.gui.shop.cropSlots)
        assertEquals(listOf(0, 1, 2), config.gui.warehouse.itemSlots)
        assertEquals(40, config.gui.seedBag.backSlot)
        assertEquals(3, config.breeder.slots.maxSlots)
        assertEquals(30, config.breeder.effects.growth.maxTotalPercent)
        assertEquals(50, config.friend.maxFriends)
        assertEquals(true, config.friend.allowOfflineVisit)
        assertEquals(20, config.steal.dailyLimit)
        assertEquals(300, config.steal.ownerCooldownSeconds)
        assertEquals(49, config.gui.breeder.backSlot)
        assertEquals(45, config.gui.friendList.requestsSlot)
        assertEquals(53, config.gui.farmEvents.nextPageSlot)
        assertEquals(true, config.tasks.enabled)
        assertEquals(3, config.tasks.resetHour)
        assertEquals(1, config.tasks.dailyTasks.size)
        assertEquals("plant-task", config.tasks.dailyTasks.single().id)
        assertEquals(20L, config.tasks.dailyTasks.single().reward.gold)
        assertEquals(2, config.tasks.dailyTasks.single().reward.seeds["wheat"])
        assertEquals(listOf(10, 11, 12), config.gui.task.taskSlots)
        assertEquals(40, config.gui.task.backSlot)
        assertEquals(listOf(19, 20, 21), config.gui.rank.entrySlots)
        assertEquals(2, config.gui.rank.harvestSlot)
    }

    @Test
    fun `load coerces unsafe numeric config values`() {
        val configFile = tempDir.resolve("config.yml")
        configFile.writeText(
            """
            storage:
              type: yaml
              yaml-folder: playerdata
            shop:
              fertilizer:
                gold-cost: -50
                point-cost: -1
            scheduler:
              growth-refresh-ticks: 0
            game:
              initial-unlocked-lands: 8
              max-lands: 3
              warehouse-base-capacity: 0
              fertilizer:
                minutes-per-purchase: 0
                growth-reduction-percent: 150
              progression:
                level-exp-base: 0
                level-exp-step: -5
              land-unlock:
                base-gold: -100
                gold-step: -50
                base-points: -2
                points-step: -1
            """.trimIndent()
        )

        val config = PluginConfigLoader.load(configFile.toFile())

        assertEquals(0L, config.fertilizerGoldCost)
        assertEquals(0, config.fertilizerPointCost)
        assertEquals(1L, config.growthRefreshTicks)
        assertEquals(8, config.rules.initialUnlockedLands)
        assertEquals(8, config.rules.maxLands)
        assertEquals(1, config.rules.warehouseBaseCapacity)
        assertEquals(1, config.rules.fertilizerMinutesPerPurchase)
        assertEquals(100, config.rules.fertilizerGrowthReductionPercent)
        assertEquals(1, config.rules.levelExpBase)
        assertEquals(0, config.rules.levelExpStep)
        assertEquals(0L, config.rules.landUnlockBaseGold)
        assertEquals(0L, config.rules.landUnlockGoldStep)
        assertEquals(0, config.rules.landUnlockBasePoints)
        assertEquals(0, config.rules.landUnlockPointsStep)
    }
}
