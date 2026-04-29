package com.qqfarm.v2.config

import com.qqfarm.v2.domain.DailyTaskDefinition
import com.qqfarm.v2.domain.FarmRules

data class PluginConfig(
    val storage: StorageConfig,
    val fertilizerGoldCost: Long,
    val fertilizerPointCost: Int,
    val growthRefreshTicks: Long,
    val rules: FarmRules,
    val breeder: BreederConfig,
    val friend: FriendConfig,
    val steal: StealConfig,
    val tasks: TaskConfig,
    val gui: GuiConfig
)

data class BreederConfig(
    val slots: BreederSlotConfig,
    val effects: BreederEffectsConfig,
    val events: BreederEventConfig
)

data class BreederSlotConfig(
    val defaultOpenSlots: Int = 1,
    val maxSlots: Int = 3,
    val permissionSlot2: String = "farm.slot.2",
    val permissionSlot3: String = "farm.slot.3"
)

data class BreederEffectsConfig(
    val guard: BreederEffectConfig,
    val growth: BreederEffectConfig,
    val yield: BreederEffectConfig,
    val sell: BreederEffectConfig,
    val exp: BreederEffectConfig
)

data class BreederEffectConfig(
    val patterns: List<String> = emptyList(),
    val perLevelPercent: Int = 0,
    val maxTotalPercent: Int = 0,
    val baseChance: Int = 0,
    val multiplier: Double = 1.0
)

data class BreederEventConfig(
    val maxRecent: Int = 50
)

data class FriendConfig(
    val maxFriends: Int = 50,
    val allowOfflineVisit: Boolean = true,
    val requestExpireDays: Int = 7
)

data class StealConfig(
    val dailyLimit: Int = 20,
    val ownerCooldownSeconds: Int = 300,
    val maxStealRatio: Double = 0.3,
    val singleStealMin: Int = 1,
    val singleStealMax: Int = 2
)

data class TaskConfig(
    val enabled: Boolean = true,
    val resetHour: Int = 0,
    val dailyTasks: List<DailyTaskDefinition> = emptyList()
)

data class GuiConfig(
    val main: MainMenuLayoutConfig,
    val shop: ShopMenuLayoutConfig,
    val warehouse: WarehouseMenuLayoutConfig,
    val seedBag: SeedBagMenuLayoutConfig,
    val breeder: BreederMenuLayoutConfig,
    val friendList: FriendListMenuLayoutConfig,
    val friendRequests: FriendRequestsMenuLayoutConfig,
    val farmEvents: FarmEventsMenuLayoutConfig,
    val task: TaskMenuLayoutConfig,
    val rank: RankMenuLayoutConfig
)

data class MainMenuLayoutConfig(
    val size: Int,
    val landSlots: List<Int>,
    val seedBagSlot: Int,
    val shopSlot: Int,
    val friendSlot: Int,
    val breederSlot: Int,
    val statsSlot: Int,
    val harvestAllSlot: Int,
    val warehouseSlot: Int,
    val fertilizerSlot: Int
)

data class ShopMenuLayoutConfig(
    val size: Int,
    val cropSlots: List<Int>,
    val seedBagSlot: Int,
    val backSlot: Int,
    val fertilizerSlot: Int
)

data class WarehouseMenuLayoutConfig(
    val size: Int,
    val itemSlots: List<Int>,
    val backSlot: Int
)

data class SeedBagMenuLayoutConfig(
    val size: Int,
    val itemSlots: List<Int>,
    val titleSlot: Int,
    val backSlot: Int
)

data class BreederMenuLayoutConfig(
    val size: Int,
    val slotItems: List<Int>,
    val infoSlot: Int,
    val summarySlot: Int,
    val backSlot: Int
)

data class FriendListMenuLayoutConfig(
    val size: Int,
    val friendSlots: List<Int>,
    val requestsSlot: Int,
    val backSlot: Int
)

data class FriendRequestsMenuLayoutConfig(
    val size: Int,
    val requestSlots: List<Int>,
    val backSlot: Int
)

data class FarmEventsMenuLayoutConfig(
    val size: Int,
    val eventSlots: List<Int>,
    val previousPageSlot: Int,
    val nextPageSlot: Int,
    val backSlot: Int
)

data class TaskMenuLayoutConfig(
    val size: Int,
    val taskSlots: List<Int>,
    val summarySlot: Int,
    val backSlot: Int
)

data class RankMenuLayoutConfig(
    val size: Int,
    val entrySlots: List<Int>,
    val summarySlot: Int,
    val levelSlot: Int,
    val goldSlot: Int,
    val harvestSlot: Int,
    val previousPageSlot: Int,
    val nextPageSlot: Int,
    val backSlot: Int
)

data class StorageConfig(
    val type: String,
    val yamlFolder: String,
    val mysql: MySqlConfig
)

data class MySqlConfig(
    val lmCoreProfile: String
)
