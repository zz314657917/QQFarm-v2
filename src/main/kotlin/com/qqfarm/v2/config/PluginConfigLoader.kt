package com.qqfarm.v2.config

import com.qqfarm.v2.domain.DailyTaskDefinition
import com.qqfarm.v2.domain.DailyTaskType
import com.qqfarm.v2.domain.FarmRules
import com.qqfarm.v2.domain.TaskReward
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

object PluginConfigLoader {

    private val defaultMainLandSlots = listOf(
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39
    )
    private val defaultShopCropSlots = listOf(10, 12, 14, 16, 28, 30, 32, 34)
    private val defaultSeedBagItemSlots = listOf(
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34
    )
    private val defaultWarehouseItemSlots = (0..44).toList()
    private val defaultTaskSlots = listOf(19, 20, 21, 22, 23, 24, 25)
    private val defaultRankEntrySlots = listOf(
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34
    )

    fun load(
        file: File,
        guiFolder: File = file.parentFile.resolve("gui"),
        breederFile: File = file.parentFile.resolve("breeder.yml"),
        friendFile: File = file.parentFile.resolve("friend.yml"),
        stealFile: File = file.parentFile.resolve("steal.yml"),
        tasksFile: File = file.parentFile.resolve("tasks.yml")
    ): PluginConfig {
        val yaml = YamlConfiguration.loadConfiguration(file)
        val breederYaml = loadYaml(breederFile)
        val friendYaml = loadYaml(friendFile)
        val stealYaml = loadYaml(stealFile)
        val tasksYaml = loadYaml(tasksFile)
        val mainGuiYaml = loadYaml(guiFolder.resolve("main.yml"))
        val shopGuiYaml = loadYaml(guiFolder.resolve("shop.yml"))
        val warehouseGuiYaml = loadYaml(guiFolder.resolve("warehouse.yml"))
        val seedBagGuiYaml = loadYaml(guiFolder.resolve("seed-bag.yml"))
        val breederGuiYaml = loadYaml(guiFolder.resolve("breeder.yml"))
        val friendListGuiYaml = loadYaml(guiFolder.resolve("friend-list.yml"))
        val friendRequestsGuiYaml = loadYaml(guiFolder.resolve("friend-requests.yml"))
        val farmEventsGuiYaml = loadYaml(guiFolder.resolve("farm-events.yml"))
        val taskGuiYaml = loadYaml(guiFolder.resolve("task.yml"))
        val rankGuiYaml = loadYaml(guiFolder.resolve("rank.yml"))
        return PluginConfig(
            storage = StorageConfig(
                type = yaml.getString("storage.type", "yaml") ?: "yaml",
                yamlFolder = yaml.getString("storage.yaml-folder", "playerdata") ?: "playerdata",
                mysql = MySqlConfig(
                    lmCoreProfile = yaml.getString("storage.mysql.lmcore-profile", "QQFarm") ?: "QQFarm"
                )
            ),
            fertilizerGoldCost = yaml.getLong("shop.fertilizer.gold-cost", 50L).coerceAtLeast(0L),
            fertilizerPointCost = yaml.getInt("shop.fertilizer.point-cost", 1).coerceAtLeast(0),
            growthRefreshTicks = yaml.getLong("scheduler.growth-refresh-ticks", 100L).coerceAtLeast(1L),
            rules = FarmRules(
                initialUnlockedLands = yaml.getInt("game.initial-unlocked-lands", 2).coerceAtLeast(1),
                maxLands = yaml.getInt("game.max-lands", 24)
                    .coerceAtLeast(yaml.getInt("game.initial-unlocked-lands", 2).coerceAtLeast(1)),
                warehouseBaseCapacity = yaml.getInt("game.warehouse-base-capacity", 200).coerceAtLeast(1),
                fertilizerMinutesPerPurchase = yaml.getInt("game.fertilizer.minutes-per-purchase", 5).coerceAtLeast(1),
                fertilizerGrowthReductionPercent = yaml.getInt("game.fertilizer.growth-reduction-percent", 20).coerceIn(0, 100),
                landUnlockBaseGold = yaml.getLong("game.land-unlock.base-gold", 100L).coerceAtLeast(0L),
                landUnlockGoldStep = yaml.getLong("game.land-unlock.gold-step", 50L).coerceAtLeast(0L),
                landUnlockBasePoints = yaml.getInt("game.land-unlock.base-points", 2).coerceAtLeast(0),
                landUnlockPointsStep = yaml.getInt("game.land-unlock.points-step", 1).coerceAtLeast(0),
                harvestExpFormula = yaml.getString(
                    "game.progression.harvest-exp-formula",
                    "required-level-times-yield"
                ) ?: "required-level-times-yield",
                levelExpBase = yaml.getInt("game.progression.level-exp-base", 100).coerceAtLeast(1),
                levelExpStep = yaml.getInt("game.progression.level-exp-step", 100).coerceAtLeast(0)
            ),
            breeder = BreederConfig(
                slots = BreederSlotConfig(
                    defaultOpenSlots = breederYaml.getInt("slots.default-open", 1),
                    maxSlots = breederYaml.getInt("slots.max-slots", 3),
                    permissionSlot2 = breederYaml.getString("slots.permission-slot-2", "farm.slot.2") ?: "farm.slot.2",
                    permissionSlot3 = breederYaml.getString("slots.permission-slot-3", "farm.slot.3") ?: "farm.slot.3"
                ),
                effects = BreederEffectsConfig(
                    guard = loadBreederEffectConfig(breederYaml, "effects.guard", perLevelDefault = 0, maxDefault = 95, baseChanceDefault = 30, multiplierDefault = 0.7),
                    growth = loadBreederEffectConfig(breederYaml, "effects.growth", perLevelDefault = 3, maxDefault = 30),
                    yield = loadBreederEffectConfig(breederYaml, "effects.yield", perLevelDefault = 5, maxDefault = 50),
                    sell = loadBreederEffectConfig(breederYaml, "effects.sell", perLevelDefault = 5, maxDefault = 50),
                    exp = loadBreederEffectConfig(breederYaml, "effects.exp", perLevelDefault = 5, maxDefault = 100)
                ),
                events = BreederEventConfig(
                    maxRecent = breederYaml.getInt("events.max-recent", 50)
                )
            ),
            friend = FriendConfig(
                maxFriends = friendYaml.getInt("max-friends", 50),
                allowOfflineVisit = friendYaml.getBoolean("allow-offline-visit", true),
                requestExpireDays = friendYaml.getInt("request-expire-days", 7)
            ),
            steal = StealConfig(
                dailyLimit = stealYaml.getInt("daily-limit", 20),
                ownerCooldownSeconds = stealYaml.getInt("owner-cooldown-seconds", 300),
                maxStealRatio = stealYaml.getDouble("max-steal-ratio", 0.3),
                singleStealMin = stealYaml.getInt("single-steal-min", 1),
                singleStealMax = stealYaml.getInt("single-steal-max", 2)
            ),
            tasks = TaskConfig(
                enabled = tasksYaml.getBoolean("daily-tasks.enabled", true),
                resetHour = tasksYaml.getInt("daily-tasks.reset-hour", 0).coerceIn(0, 23),
                dailyTasks = loadDailyTasks(tasksYaml)
            ),
            gui = GuiConfig(
                main = MainMenuLayoutConfig(
                    size = normalizeInventorySize(mainGuiYaml.getInt("size", 54)),
                    landSlots = mainGuiYaml.getIntegerList("land-slots").ifEmpty { defaultMainLandSlots },
                    seedBagSlot = mainGuiYaml.getInt("seed-bag-slot", 45),
                    shopSlot = mainGuiYaml.getInt("shop-slot", 46),
                    friendSlot = mainGuiYaml.getInt("friend-slot", 47),
                    breederSlot = mainGuiYaml.getInt("breeder-slot", 48),
                    statsSlot = mainGuiYaml.getInt("stats-slot", 49),
                    harvestAllSlot = mainGuiYaml.getInt("harvest-all-slot", 51),
                    warehouseSlot = mainGuiYaml.getInt("warehouse-slot", 52),
                    fertilizerSlot = mainGuiYaml.getInt("fertilizer-slot", 53)
                ),
                shop = ShopMenuLayoutConfig(
                    size = normalizeInventorySize(shopGuiYaml.getInt("size", 54)),
                    cropSlots = shopGuiYaml.getIntegerList("crop-slots").ifEmpty { defaultShopCropSlots },
                    seedBagSlot = shopGuiYaml.getInt("seed-bag-slot", 45),
                    backSlot = shopGuiYaml.getInt("back-slot", 49),
                    fertilizerSlot = shopGuiYaml.getInt("fertilizer-slot", 53)
                ),
                warehouse = WarehouseMenuLayoutConfig(
                    size = normalizeInventorySize(warehouseGuiYaml.getInt("size", 54)),
                    itemSlots = warehouseGuiYaml.getIntegerList("item-slots").ifEmpty { defaultWarehouseItemSlots },
                    backSlot = warehouseGuiYaml.getInt("back-slot", 49)
                ),
                seedBag = SeedBagMenuLayoutConfig(
                    size = normalizeInventorySize(seedBagGuiYaml.getInt("size", 54)),
                    itemSlots = seedBagGuiYaml.getIntegerList("item-slots").ifEmpty { defaultSeedBagItemSlots },
                    titleSlot = seedBagGuiYaml.getInt("title-slot", 4),
                    backSlot = seedBagGuiYaml.getInt("back-slot", 49)
                ),
                breeder = BreederMenuLayoutConfig(
                    size = normalizeInventorySize(breederGuiYaml.getInt("size", 54)),
                    slotItems = breederGuiYaml.getIntegerList("slot-items").ifEmpty { listOf(20, 22, 24) },
                    infoSlot = breederGuiYaml.getInt("info-slot", 4),
                    summarySlot = breederGuiYaml.getInt("summary-slot", 13),
                    backSlot = breederGuiYaml.getInt("back-slot", 49)
                ),
                friendList = FriendListMenuLayoutConfig(
                    size = normalizeInventorySize(friendListGuiYaml.getInt("size", 54)),
                    friendSlots = friendListGuiYaml.getIntegerList("friend-slots").ifEmpty { (10..34).toList() },
                    requestsSlot = friendListGuiYaml.getInt("requests-slot", 45),
                    backSlot = friendListGuiYaml.getInt("back-slot", 49)
                ),
                friendRequests = FriendRequestsMenuLayoutConfig(
                    size = normalizeInventorySize(friendRequestsGuiYaml.getInt("size", 54)),
                    requestSlots = friendRequestsGuiYaml.getIntegerList("request-slots").ifEmpty { (10..34).toList() },
                    backSlot = friendRequestsGuiYaml.getInt("back-slot", 49)
                ),
                farmEvents = FarmEventsMenuLayoutConfig(
                    size = normalizeInventorySize(farmEventsGuiYaml.getInt("size", 54)),
                    eventSlots = farmEventsGuiYaml.getIntegerList("event-slots").ifEmpty { (10..34).toList() },
                    previousPageSlot = farmEventsGuiYaml.getInt("previous-page-slot", 45),
                    nextPageSlot = farmEventsGuiYaml.getInt("next-page-slot", 53),
                    backSlot = farmEventsGuiYaml.getInt("back-slot", 49)
                ),
                task = TaskMenuLayoutConfig(
                    size = normalizeInventorySize(taskGuiYaml.getInt("size", 45)),
                    taskSlots = taskGuiYaml.getIntegerList("task-slots").ifEmpty { defaultTaskSlots },
                    summarySlot = taskGuiYaml.getInt("summary-slot", 4),
                    backSlot = taskGuiYaml.getInt("back-slot", 40)
                ),
                rank = RankMenuLayoutConfig(
                    size = normalizeInventorySize(rankGuiYaml.getInt("size", 54)),
                    entrySlots = rankGuiYaml.getIntegerList("entry-slots").ifEmpty { defaultRankEntrySlots },
                    summarySlot = rankGuiYaml.getInt("summary-slot", 4),
                    levelSlot = rankGuiYaml.getInt("level-slot", 0),
                    goldSlot = rankGuiYaml.getInt("gold-slot", 1),
                    harvestSlot = rankGuiYaml.getInt("harvest-slot", 2),
                    previousPageSlot = rankGuiYaml.getInt("previous-page-slot", 45),
                    nextPageSlot = rankGuiYaml.getInt("next-page-slot", 53),
                    backSlot = rankGuiYaml.getInt("back-slot", 49)
                )
            )
        )
    }

    private fun loadDailyTasks(yaml: YamlConfiguration): List<DailyTaskDefinition> {
        val root = yaml.getConfigurationSection("daily-tasks.tasks") ?: return emptyList()
        return root.getKeys(false).mapNotNull { key ->
            val path = "daily-tasks.tasks.$key"
            val type = yaml.getString("$path.type")?.uppercase()?.let {
                runCatching { DailyTaskType.valueOf(it) }.getOrNull()
            } ?: return@mapNotNull null
            DailyTaskDefinition(
                id = yaml.getString("$path.id", key) ?: key,
                name = yaml.getString("$path.name", key) ?: key,
                description = yaml.getStringList("$path.description"),
                type = type,
                target = yaml.getInt("$path.target", 1).coerceAtLeast(1),
                reward = TaskReward(
                    gold = yaml.getLong("$path.reward.gold", 0L),
                    exp = yaml.getInt("$path.reward.exp", 0),
                    seeds = loadSeedReward(yaml, "$path.reward.seeds")
                ),
                icon = yaml.getString("$path.icon", "PAPER") ?: "PAPER"
            )
        }
    }

    private fun loadSeedReward(yaml: YamlConfiguration, path: String): Map<String, Int> {
        val section = yaml.getConfigurationSection(path) ?: return emptyMap()
        return section.getKeys(false)
            .associateWith { key -> yaml.getInt("$path.$key", 0) }
            .filterValues { amount -> amount > 0 }
    }

    private fun loadBreederEffectConfig(
        yaml: YamlConfiguration,
        path: String,
        perLevelDefault: Int,
        maxDefault: Int,
        baseChanceDefault: Int = 0,
        multiplierDefault: Double = 1.0
    ): BreederEffectConfig {
        return BreederEffectConfig(
            patterns = yaml.getStringList("$path.patterns"),
            perLevelPercent = yaml.getInt("$path.per-level", perLevelDefault),
            maxTotalPercent = yaml.getInt("$path.max-total", maxDefault),
            baseChance = yaml.getInt("$path.base-chance", baseChanceDefault),
            multiplier = yaml.getDouble("$path.multiplier", multiplierDefault)
        )
    }

    private fun loadYaml(file: File): YamlConfiguration {
        return if (file.exists()) {
            YamlConfiguration.loadConfiguration(file)
        } else {
            YamlConfiguration()
        }
    }

    private fun normalizeInventorySize(raw: Int): Int {
        return raw.coerceIn(9, 54).let { size ->
            if (size % 9 == 0) size else ((size / 9) + 1) * 9
        }.coerceAtMost(54)
    }
}
