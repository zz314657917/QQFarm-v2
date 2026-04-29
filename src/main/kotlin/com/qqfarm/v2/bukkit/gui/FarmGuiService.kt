package com.qqfarm.v2.bukkit.gui

import com.qqfarm.v2.QQFarmRuntime
import com.qqfarm.v2.application.CurrencyType
import com.qqfarm.v2.application.FertilizerMode
import com.qqfarm.v2.application.RankingCategory
import com.qqfarm.v2.domain.CropDefinition
import com.qqfarm.v2.domain.CropStage
import com.qqfarm.v2.domain.FarmEvent
import com.qqfarm.v2.domain.LandState
import com.qqfarm.v2.domain.PlayerFarmState
import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.Material
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class FarmGuiService {

    private val selectedLandByPlayer = mutableMapOf<String, Int>()

    fun openMain(player: Player) {
        openMain(player, player.uniqueId.toString(), player.name, true)
    }

    fun openMain(player: Player, ownerId: String, ownerName: String, ownerOnline: Boolean) {
        releaseBorrowedVisitTargetIfNeeded(player, ownerId)
        runAction(player) {
            val state = if (ownerId == player.uniqueId.toString()) {
                QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
            } else {
                QQFarmRuntime.service.loadVisitTarget(
                    visitorUuid = player.uniqueId.toString(),
                    visitorName = player.name,
                    ownerUuid = ownerId,
                    ownerName = ownerName,
                    ownerOnline = ownerOnline,
                    now = System.currentTimeMillis()
                )
            }
            val holder = MainMenuHolder(player.uniqueId.toString(), state.uuid, state.name)
            val titleKey = if (holder.visitMode) "gui.title.visit" else "gui.title.main"
            val inventory = holder.bind(
                Bukkit.createInventory(
                    holder,
                    QQFarmRuntime.config.gui.main.size,
                    msg(titleKey, mapOf("player" to state.name))
                )
            )
            renderMain(inventory, state, holder.visitMode)
            player.openInventory(inventory)
        }
    }

    fun openShop(player: Player) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val state = QQFarmRuntime.service.loadOrCreate(player.uniqueId.toString(), player.name)
            val holder = ShopMenuHolder(state.uuid)
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.shop.size, msg("gui.title.shop")))
            renderShop(inventory, state)
            player.openInventory(inventory)
        }
    }

    fun openWarehouse(player: Player) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val state = QQFarmRuntime.service.loadOrCreate(player.uniqueId.toString(), player.name)
            val holder = WarehouseMenuHolder(state.uuid)
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.warehouse.size, msg("gui.title.warehouse")))
            renderWarehouse(inventory, state)
            player.openInventory(inventory)
        }
    }

    fun openSeedBag(player: Player, selectedLandIndex: Int? = null) {
        if (selectedLandIndex != null) {
            selectedLandByPlayer[player.uniqueId.toString()] = selectedLandIndex
        } else {
            selectedLandByPlayer.remove(player.uniqueId.toString())
        }
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val state = QQFarmRuntime.service.loadOrCreate(player.uniqueId.toString(), player.name)
            if (state.seedBag.isEmpty()) {
                QQFarmRuntime.messages.send(player, "no-seeds")
                openShop(player)
                return@runAction
            }
            val holder = SeedBagMenuHolder(state.uuid)
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.seedBag.size, msg("gui.title.seed-bag")))
            renderSeedBag(inventory, state)
            player.openInventory(inventory)
        }
    }

    fun openFriendList(player: Player) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val state = QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
            val holder = FriendListMenuHolder(state.uuid)
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.friendList.size, msg("gui.title.friend-list")))
            renderFriendList(inventory, state)
            player.openInventory(inventory)
        }
    }

    fun openFriendRequests(player: Player) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val state = QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
            val holder = FriendRequestsMenuHolder(state.uuid)
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.friendRequests.size, msg("gui.title.friend-requests")))
            renderFriendRequests(inventory, state)
            player.openInventory(inventory)
        }
    }

    fun openFarmEvents(player: Player, page: Int = 0) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val holder = FarmEventsMenuHolder(player.uniqueId.toString(), page.coerceAtLeast(0))
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.farmEvents.size, msg("gui.title.farm-events")))
            renderFarmEvents(inventory, player, holder.page)
            player.openInventory(inventory)
        }
    }

    fun openTaskMenu(player: Player) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val holder = TaskMenuHolder(player.uniqueId.toString())
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.task.size, msg("gui.title.task")))
            renderTaskMenu(inventory, player)
            player.openInventory(inventory)
        }
    }

    fun openRankMenu(player: Player, category: RankingCategory = RankingCategory.LEVEL, page: Int = 0) {
        releaseBorrowedVisitTargetIfNeeded(player)
        runAction(player) {
            val holder = RankMenuHolder(player.uniqueId.toString(), category, page.coerceAtLeast(0))
            val inventory = holder.bind(Bukkit.createInventory(holder, QQFarmRuntime.config.gui.rank.size, msg("gui.title.rank")))
            renderRankMenu(inventory, player, holder.category, holder.page)
            player.openInventory(inventory)
        }
    }

    fun refresh(player: Player) {
        when (player.openInventory.topInventory.holder) {
            is MainMenuHolder -> {
                val holder = player.openInventory.topInventory.holder as MainMenuHolder
                openMain(player, holder.ownerId, holder.ownerName, holder.ownerId == player.uniqueId.toString() || isOnline(holder.ownerId, holder.ownerName))
            }
            is ShopMenuHolder -> openShop(player)
            is WarehouseMenuHolder -> openWarehouse(player)
            is SeedBagMenuHolder -> openSeedBag(player, selectedLandByPlayer[player.uniqueId.toString()])
            is FriendListMenuHolder -> openFriendList(player)
            is FriendRequestsMenuHolder -> openFriendRequests(player)
            is FarmEventsMenuHolder -> openFarmEvents(player, (player.openInventory.topInventory.holder as FarmEventsMenuHolder).page)
            is TaskMenuHolder -> openTaskMenu(player)
            is RankMenuHolder -> {
                val holder = player.openInventory.topInventory.holder as RankMenuHolder
                openRankMenu(player, holder.category, holder.page)
            }
        }
    }

    fun refreshOpenMenus() {
        Bukkit.getOnlinePlayers()
            .filter { it.openInventory.topInventory.holder is BaseFarmHolder }
            .forEach(::refresh)
    }

    fun handleMainClick(
        player: Player,
        holder: MainMenuHolder,
        slot: Int,
        rightClick: Boolean,
        shiftClick: Boolean,
        middleClick: Boolean
    ) {
        val state = if (holder.visitMode) {
            QQFarmRuntime.service.loadVisitTarget(
                visitorUuid = player.uniqueId.toString(),
                visitorName = player.name,
                ownerUuid = holder.ownerId,
                ownerName = holder.ownerName,
                ownerOnline = isOnline(holder.ownerId, holder.ownerName),
                now = System.currentTimeMillis()
            )
        } else {
            QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        }
        val layout = QQFarmRuntime.config.gui.main
        if (holder.visitMode) {
            when (slot) {
                layout.friendSlot -> {
                    openMain(player)
                    return
                }
                layout.statsSlot -> {
                    sendStats(player, state)
                    return
                }
            }
            val landIndex = FarmGuiLayoutResolver.resolveLandIndexBySlot(state, slot, mainLandSlots())
            if (landIndex != null) {
                handleVisitLandClick(player, state, holder.ownerId, landIndex)
            }
            return
        }
        when (slot) {
            layout.seedBagSlot -> openSeedBag(player)
            layout.shopSlot -> openShop(player)
            layout.friendSlot -> openFriendList(player)
            layout.statsSlot -> sendStats(player, state)
            layout.harvestAllSlot -> harvestAll(player) { openMain(player) }
            layout.warehouseSlot -> openWarehouse(player)
            layout.fertilizerSlot -> buyFertilizer(player, rightClick, shiftClick) { openMain(player) }
            layout.breederSlot -> QQFarmRuntime.messages.send(player, "feature-deferred")
            else -> {
                val landIndex = FarmGuiLayoutResolver.resolveLandIndexBySlot(state, slot, mainLandSlots())
                if (landIndex != null) {
                    handleLandClick(player, state, landIndex, rightClick, middleClick, shiftClick)
                }
            }
        }
    }

    fun handleShopClick(player: Player, slot: Int, rightClick: Boolean, shiftClick: Boolean, middleClick: Boolean) {
        val layout = QQFarmRuntime.config.gui.shop
        when (slot) {
            layout.seedBagSlot -> {
                openSeedBag(player)
                return
            }
            layout.backSlot -> {
                openMain(player)
                return
            }
            layout.fertilizerSlot -> {
                buyFertilizer(player, rightClick, shiftClick) { openShop(player) }
                return
            }
        }

        val crop = cropEntries().getOrNull(shopCropSlots().indexOf(slot)) ?: return
        val currency = if (shiftClick) CurrencyType.POINTS else CurrencyType.GOLD
        runAction(player) {
            val amount = if (middleClick) {
                QQFarmRuntime.service
                    .loadOrCreate(player.uniqueId.toString(), player.name)
                    .emptyUnlockedLandCount()
            } else if (rightClick) {
                10
            } else {
                1
            }
            if (amount <= 0) {
                throw IllegalStateException("no-available-land")
            }
            val totalCost = if (currency == CurrencyType.POINTS) crop.seedPointPrice * amount else crop.seedGoldPrice * amount
            QQFarmRuntime.service.buySeeds(
                uuid = player.uniqueId.toString(),
                cropId = crop.id,
                amount = amount,
                currency = currency
            )
            QQFarmRuntime.messages.send(
                player,
                if (currency == CurrencyType.POINTS) "seed-bought-points" else "seed-bought-gold",
                mapOf("crop" to crop.displayName, "amount" to amount.toString(), "cost" to totalCost.toString())
            )
            openShop(player)
        }
    }

    fun handleWarehouseClick(player: Player, slot: Int, shiftClick: Boolean) {
        val layout = QQFarmRuntime.config.gui.warehouse
        if (slot == layout.backSlot) {
            openMain(player)
            return
        }
        val state = QQFarmRuntime.service.getPlayerState(player.uniqueId.toString()) ?: return
        val entry = state.warehouse.entries.toList().getOrNull(warehouseItemSlots().indexOf(slot)) ?: return
        runAction(player) {
            val sellAmount = if (shiftClick) entry.value else 1
            val definition = cropEntries().firstOrNull { it.id == entry.key }
            QQFarmRuntime.service.sellCrop(
                uuid = state.uuid,
                cropId = entry.key,
                amount = sellAmount
            )
            QQFarmRuntime.messages.send(
                player,
                "crop-sold",
                mapOf(
                    "crop" to cropDisplayName(entry.key),
                    "amount" to sellAmount.toString(),
                    "gold" to ((definition?.sellGold ?: 0L) * sellAmount).toString()
                )
            )
            openWarehouse(player)
        }
    }

    fun handleSeedBagClick(player: Player, slot: Int, rightClick: Boolean) {
        val layout = QQFarmRuntime.config.gui.seedBag
        if (slot == layout.backSlot) {
            openMain(player)
            return
        }
        val state = QQFarmRuntime.service.loadOrCreate(player.uniqueId.toString(), player.name)
        val seedEntry = state.seedBag.entries.sortedBy { it.key }.getOrNull(seedBagItemSlots().indexOf(slot)) ?: return
        runAction(player) {
            val selectedLand = selectedLandByPlayer[player.uniqueId.toString()]
            if (!rightClick && selectedLand != null) {
                QQFarmRuntime.service.plantCrop(
                    uuid = player.uniqueId.toString(),
                    landIndex = selectedLand,
                    cropId = seedEntry.key,
                    now = System.currentTimeMillis()
                )
                selectedLandByPlayer.remove(player.uniqueId.toString())
                QQFarmRuntime.messages.send(player, "crop-planted", mapOf("crop" to cropDisplayName(seedEntry.key)))
                openMain(player)
            } else {
                val (updated, planted) = QQFarmRuntime.service.plantFirstAvailable(
                    uuid = player.uniqueId.toString(),
                    cropId = seedEntry.key,
                    amount = if (rightClick) seedEntry.value else 1,
                    now = System.currentTimeMillis()
                )
                if (planted <= 0) {
                    throw IllegalStateException("no-available-land")
                }
                selectedLandByPlayer.remove(player.uniqueId.toString())
                QQFarmRuntime.messages.send(
                    player,
                    if (rightClick) "seed-bag-plant-all" else "crop-planted",
                    mapOf("crop" to cropDisplayName(seedEntry.key), "amount" to planted.toString())
                )
                if (rightClick && updated.seedBag[seedEntry.key] == null) {
                    openMain(player)
                } else {
                    openSeedBag(player)
                }
            }
        }
    }

    fun handleFriendListClick(player: Player, slot: Int) {
        val layout = QQFarmRuntime.config.gui.friendList
        if (slot == layout.backSlot) {
            openMain(player)
            return
        }
        if (slot == layout.requestsSlot) {
            openFriendRequests(player)
            return
        }
        val state = QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        val friendId = state.friendState.friends.sorted().getOrNull(friendListSlots().indexOf(slot)) ?: return
        val friendName = resolvePlayerName(friendId)
        runAction(player) {
            openMain(player, friendId, friendName, isOnline(friendId, friendName))
        }
    }

    fun handleFriendRequestsClick(player: Player, slot: Int) {
        val layout = QQFarmRuntime.config.gui.friendRequests
        if (slot == layout.backSlot) {
            openFriendList(player)
            return
        }
        val state = QQFarmRuntime.service.loadSocialState(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        val request = state.friendState.incomingRequests
            .sortedByDescending { it.createdAt }
            .getOrNull(friendRequestSlots().indexOf(slot)) ?: return
        runAction(player) {
            QQFarmRuntime.service.acceptFriendRequest(
                ownerUuid = player.uniqueId.toString(),
                requesterUuid = request.fromUuid,
                now = System.currentTimeMillis()
            )
            QQFarmRuntime.messages.send(player, "friend-request-accepted", mapOf("player" to resolvePlayerName(request.fromUuid)))
            openFriendRequests(player)
        }
    }

    fun handleFarmEventsClick(player: Player, holder: FarmEventsMenuHolder, slot: Int) {
        val layout = QQFarmRuntime.config.gui.farmEvents
        when (slot) {
            layout.backSlot -> openFriendList(player)
            layout.previousPageSlot -> if (holder.page > 0) openFarmEvents(player, holder.page - 1)
            layout.nextPageSlot -> {
                val events = QQFarmRuntime.service.recentEvents(player.uniqueId.toString(), player.name, System.currentTimeMillis())
                val maxPage = ((events.size - 1).coerceAtLeast(0)) / eventSlots().size.coerceAtLeast(1)
                if (holder.page < maxPage) {
                    openFarmEvents(player, holder.page + 1)
                }
            }
        }
    }

    fun handleTaskClick(player: Player, slot: Int) {
        val layout = QQFarmRuntime.config.gui.task
        if (slot == layout.backSlot) {
            openMain(player)
            return
        }
        val board = QQFarmRuntime.service.getDailyTaskBoard(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        val entry = board.tasks.getOrNull(taskSlots().indexOf(slot)) ?: return
        runAction(player) {
            QQFarmRuntime.service.claimDailyTaskReward(
                uuid = player.uniqueId.toString(),
                name = player.name,
                taskId = entry.definition.id,
                now = System.currentTimeMillis()
            )
            QQFarmRuntime.messages.send(player, "task-claimed", mapOf("task" to entry.definition.name))
            openTaskMenu(player)
        }
    }

    fun handleRankClick(player: Player, holder: RankMenuHolder, slot: Int) {
        val layout = QQFarmRuntime.config.gui.rank
        when (slot) {
            layout.backSlot -> openMain(player)
            layout.levelSlot -> openRankMenu(player, RankingCategory.LEVEL, 0)
            layout.goldSlot -> openRankMenu(player, RankingCategory.GOLD_EARNED, 0)
            layout.harvestSlot -> openRankMenu(player, RankingCategory.HARVEST, 0)
            layout.previousPageSlot -> if (holder.page > 0) {
                openRankMenu(player, holder.category, holder.page - 1)
            }
            layout.nextPageSlot -> {
                val pageSize = rankEntrySlots().size.coerceAtLeast(1)
                val maxPage = ((QQFarmRuntime.service.getRanking(holder.category, Int.MAX_VALUE).size - 1).coerceAtLeast(0)) / pageSize
                if (holder.page < maxPage) {
                    openRankMenu(player, holder.category, holder.page + 1)
                }
            }
        }
    }

    fun sendStats(player: Player) {
        runAction(player) {
            sendStats(player, QQFarmRuntime.service.loadOrCreate(player.uniqueId.toString(), player.name))
        }
    }

    fun releaseVisitTarget(player: Player, ownerId: String) {
        QQFarmRuntime.service.releaseBorrowedPlayer(player.uniqueId.toString(), ownerId)
    }

    fun releaseBorrowedVisitTargetIfNeeded(player: Player, nextOwnerId: String? = null) {
        val currentHolder = player.openInventory.topInventory.holder as? MainMenuHolder ?: return
        if (!currentHolder.visitMode) {
            return
        }
        if (nextOwnerId != null && currentHolder.ownerId == nextOwnerId) {
            return
        }
        releaseVisitTarget(player, currentHolder.ownerId)
    }

    private fun handleLandClick(
        player: Player,
        state: PlayerFarmState,
        landIndex: Int,
        rightClick: Boolean,
        middleClick: Boolean,
        shiftClick: Boolean
    ) {
        val land = state.lands[landIndex]
        if (!land.unlocked) {
            runAction(player) {
                QQFarmRuntime.service.unlockNextLand(
                    uuid = state.uuid,
                    currency = if (rightClick || shiftClick) CurrencyType.POINTS else CurrencyType.GOLD
                )
                QQFarmRuntime.messages.send(player, "land-unlocked")
                openMain(player)
            }
            return
        }
        val crop = land.crop
        if (crop == null) {
            if (rightClick) {
                openShop(player)
            } else {
                openSeedBag(player, landIndex)
            }
            return
        }
        if (middleClick) {
            runAction(player) {
                QQFarmRuntime.service.clearCrop(state.uuid, landIndex)
                QQFarmRuntime.messages.send(player, "crop-cleared")
                openMain(player)
            }
            return
        }
        when (crop.stageAt(System.currentTimeMillis())) {
            CropStage.MATURE -> runAction(player) {
                QQFarmRuntime.service.harvestCrop(state.uuid, landIndex, System.currentTimeMillis())
                val amount = cropEntries().firstOrNull { it.id == crop.cropId }?.yieldAmount ?: 0
                QQFarmRuntime.messages.send(
                    player,
                    "crop-harvested",
                    mapOf("crop" to cropDisplayName(crop.cropId), "amount" to amount.toString())
                )
                openMain(player)
            }
            CropStage.WITHERED -> runAction(player) {
                QQFarmRuntime.service.clearCrop(state.uuid, landIndex)
                QQFarmRuntime.messages.send(player, "crop-cleared")
                openMain(player)
            }
            else -> runAction(player) {
                QQFarmRuntime.service.useFertilizer(
                    uuid = state.uuid,
                    landIndex = landIndex,
                    mode = if (rightClick) FertilizerMode.INSTANT else FertilizerMode.BASIC,
                    now = System.currentTimeMillis()
                )
                QQFarmRuntime.messages.send(player, if (rightClick) "fertilizer-used-instant" else "fertilizer-used-basic")
                openMain(player)
            }
        }
    }

    private fun handleVisitLandClick(player: Player, state: PlayerFarmState, ownerId: String, landIndex: Int) {
        val land = state.lands[landIndex]
        if (!land.unlocked) {
            return
        }
        val crop = land.crop ?: return
        if (crop.stageAt(System.currentTimeMillis()) != CropStage.MATURE) {
            QQFarmRuntime.messages.send(player, "crop-not-ready")
            return
        }
        runAction(player) {
            QQFarmRuntime.service.stealCrop(
                visitorUuid = player.uniqueId.toString(),
                ownerUuid = ownerId,
                landIndex = landIndex,
                now = System.currentTimeMillis()
            )
            QQFarmRuntime.messages.send(
                player,
                "steal-success",
                mapOf(
                    "crop" to cropDisplayName(crop.cropId),
                    "amount" to calculateStealAmount(crop.cropId).toString()
                )
            )
            openMain(player, ownerId, state.name, isOnline(ownerId, state.name))
        }
    }

    private fun renderMain(inventory: Inventory, state: PlayerFarmState, visitMode: Boolean) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.main
        if (visitMode) {
            inventory.setItemIfValid(
                layout.friendSlot,
                actionItem(Material.ARROW, msg("gui.visit.back.name"), msg("gui.visit.back.lore"))
            )
            inventory.setItemIfValid(
                layout.statsSlot,
                actionItem(Material.PAPER, msg("gui.visit.stats.name"), msg("gui.visit.stats.lore", mapOf("player" to state.name)))
            )
            inventory.setItemIfValid(
                layout.shopSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
            inventory.setItemIfValid(
                layout.seedBagSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
            inventory.setItemIfValid(
                layout.harvestAllSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
            inventory.setItemIfValid(
                layout.warehouseSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
            inventory.setItemIfValid(
                layout.fertilizerSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
            inventory.setItemIfValid(
                layout.breederSlot,
                actionItem(Material.BARRIER, msg("gui.visit.readonly.name"), msg("gui.visit.readonly.lore"))
            )
        } else {
            inventory.setItemIfValid(layout.seedBagSlot, actionItem(Material.CHEST, msg("gui.main.seed-bag.name"), msg("gui.main.seed-bag.lore", mapOf("amount" to totalSeedCount(state).toString()))))
            inventory.setItemIfValid(layout.shopSlot, actionItem(Material.SEEDS, msg("gui.main.shop.name"), msg("gui.main.shop.lore")))
            inventory.setItemIfValid(
                layout.friendSlot,
                actionItem(
                    Material.BOOK,
                    msg("gui.main.friend.name"),
                    msg("gui.main.friend.lore", mapOf("amount" to state.friendState.friends.size.toString(), "requests" to state.friendState.incomingRequests.size.toString()))
                )
            )
            inventory.setItemIfValid(layout.statsSlot, actionItem(Material.PAPER, msg("gui.main.stats.name"), msg("gui.main.stats.lore")))
            inventory.setItemIfValid(
                layout.harvestAllSlot,
                actionItem(
                    Material.GOLD_HOE,
                    msg("gui.main.harvest-all.name"),
                    msg("gui.main.harvest-all.lore-ready", mapOf("amount" to matureCropCount(state).toString())),
                    msg("gui.main.harvest-all.lore-click")
                )
            )
            inventory.setItemIfValid(layout.warehouseSlot, actionItem(Material.CHEST, msg("gui.main.warehouse.name"), msg("gui.main.warehouse.lore")))
            inventory.setItemIfValid(
                layout.fertilizerSlot,
                actionItem(
                    Material.SUGAR,
                    msg("gui.main.fertilizer.name"),
                    msg("gui.main.fertilizer.lore-stock", mapOf("minutes" to fertilizerMinutes(state).toString())),
                    msg("gui.main.fertilizer.lore-package", mapOf("minutes" to QQFarmRuntime.config.rules.fertilizerMinutesPerPurchase.toString())),
                    msg("gui.main.fertilizer.lore-gold", mapOf("amount" to QQFarmRuntime.config.fertilizerGoldCost.toString())),
                    msg("gui.main.fertilizer.lore-points", mapOf("amount" to QQFarmRuntime.config.fertilizerPointCost.toString())),
                    msg("gui.main.fertilizer.click-gold-one"),
                    msg("gui.main.fertilizer.click-gold-ten"),
                    msg("gui.main.fertilizer.click-points-one"),
                    msg("gui.main.fertilizer.click-points-ten")
                )
            )
            inventory.setItemIfValid(
                layout.breederSlot,
                actionItem(Material.BARRIER, msg("gui.main.breeder.name"), msg("gui.main.breeder.lore"))
            )
        }

        val landSlots = mainLandSlots()
        FarmGuiLayoutResolver.visibleLandIndexes(state, landSlots).forEachIndexed { visibleIndex, landIndex ->
            val slot = landSlots.getOrNull(visibleIndex) ?: return@forEachIndexed
            val land = state.lands.getOrNull(landIndex) ?: return@forEachIndexed
            inventory.setItemIfValid(slot, buildLandItem(state, landIndex, land))
        }
    }

    private fun renderShop(inventory: Inventory, state: PlayerFarmState) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.shop
        inventory.setItemIfValid(layout.seedBagSlot, actionItem(Material.CHEST, msg("gui.shop.seed-bag.name"), msg("gui.shop.seed-bag.lore", mapOf("amount" to totalSeedCount(state).toString()))))
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        inventory.setItemIfValid(
            layout.fertilizerSlot,
            actionItem(
                Material.SUGAR,
                msg("gui.shop.fertilizer.name"),
                msg("gui.shop.fertilizer.stock", mapOf("minutes" to fertilizerMinutes(state).toString())),
                msg("gui.shop.fertilizer.package", mapOf("minutes" to QQFarmRuntime.config.rules.fertilizerMinutesPerPurchase.toString())),
                msg("gui.shop.fertilizer.gold", mapOf("amount" to QQFarmRuntime.config.fertilizerGoldCost.toString())),
                msg("gui.shop.fertilizer.points", mapOf("amount" to QQFarmRuntime.config.fertilizerPointCost.toString())),
                msg("gui.shop.fertilizer.click-gold-one"),
                msg("gui.shop.fertilizer.click-gold-ten"),
                msg("gui.shop.fertilizer.click-points-one"),
                msg("gui.shop.fertilizer.click-points-ten")
            )
        )
        shopCropSlots().forEachIndexed { index, slot ->
            val crop = cropEntries().getOrNull(index) ?: return@forEachIndexed
            val owned = state.seedBag[crop.id] ?: 0
            val lore = buildList {
                add(msg("gui.shop.item.gold", mapOf("amount" to crop.seedGoldPrice.toString())))
                add(msg("gui.shop.item.points", mapOf("amount" to crop.seedPointPrice.toString())))
                add(msg("gui.shop.item.owned", mapOf("amount" to owned.toString())))
                add(msg("gui.shop.item.required-level", mapOf("level" to crop.requiredLevel.toString())))
                if (state.level < crop.requiredLevel) {
                    add(msg("gui.shop.item.level-blocked", mapOf("current" to state.level.toString(), "required" to crop.requiredLevel.toString())))
                }
                val emptyLands = state.emptyUnlockedLandCount().toString()
                add(msg("gui.shop.item.click-gold-one"))
                add(msg("gui.shop.item.click-gold-ten"))
                add(msg("gui.shop.item.click-gold-empty", mapOf("amount" to emptyLands)))
                add(msg("gui.shop.item.click-points-one"))
                add(msg("gui.shop.item.click-points-ten"))
                add(msg("gui.shop.item.click-points-empty", mapOf("amount" to emptyLands)))
            }
            inventory.setItemIfValid(slot, actionItem(materialForCrop(crop.id), "&a${crop.displayName}", *lore.toTypedArray()))
        }
    }

    private fun renderWarehouse(inventory: Inventory, state: PlayerFarmState) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.warehouse
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        warehouseItemSlots().forEachIndexed { index, slot ->
            val entry = state.warehouse.entries.toList().getOrNull(index) ?: return@forEachIndexed
            inventory.setItemIfValid(
                slot,
                actionItem(
                    materialForCrop(entry.key),
                    "&e${cropDisplayName(entry.key)}",
                    msg("gui.warehouse.item.stored", mapOf("amount" to entry.value.toString())),
                    msg("gui.warehouse.item.click-one"),
                    msg("gui.warehouse.item.click-all")
                ).apply { amount = entry.value.coerceIn(1, 64) }
            )
        }
    }

    private fun renderSeedBag(inventory: Inventory, state: PlayerFarmState) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.seedBag
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        inventory.setItemIfValid(
            layout.titleSlot,
            actionItem(
                Material.CHEST,
                msg("gui.seed-bag.title.name"),
                msg("gui.seed-bag.title.lore-select"),
                msg("gui.seed-bag.title.lore-left"),
                msg("gui.seed-bag.title.lore-right")
            )
        )
        seedBagItemSlots().forEachIndexed { index, slot ->
            val entry = state.seedBag.entries.sortedBy { it.key }.getOrNull(index) ?: return@forEachIndexed
            val crop = cropEntries().firstOrNull { it.id == entry.key } ?: return@forEachIndexed
            inventory.setItemIfValid(
                slot,
                actionItem(
                    materialForCrop(entry.key),
                    "&a${crop.displayName}",
                    msg("gui.seed-bag.item.amount", mapOf("amount" to entry.value.toString())),
                    msg("gui.seed-bag.item.required-level", mapOf("level" to crop.requiredLevel.toString())),
                    msg("gui.seed-bag.item.click-one"),
                    msg("gui.seed-bag.item.click-all")
                ).apply { amount = entry.value.coerceIn(1, 64) }
            )
        }
    }

    private fun renderFriendList(inventory: Inventory, state: PlayerFarmState) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.friendList
        inventory.setItemIfValid(
            layout.requestsSlot,
            actionItem(
                Material.BOOK_AND_QUILL,
                msg("gui.friend-list.requests.name"),
                msg("gui.friend-list.requests.lore", mapOf("amount" to state.friendState.incomingRequests.size.toString()))
            )
        )
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        state.friendState.friends.sorted().forEachIndexed { index, friendId ->
            val slot = friendListSlots().getOrNull(index) ?: return@forEachIndexed
            val name = resolvePlayerName(friendId)
            inventory.setItemIfValid(
                slot,
                actionItem(
                    Material.BOOK,
                    msg("gui.friend-list.friend.name", mapOf("player" to name)),
                    msg("gui.friend-list.friend.lore-visit"),
                    msg("gui.friend-list.friend.lore-status", mapOf("status" to if (isOnline(friendId, name)) msg("gui.friend-list.status.online") else msg("gui.friend-list.status.offline")))
                )
            )
        }
    }

    private fun renderFriendRequests(inventory: Inventory, state: PlayerFarmState) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.friendRequests
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        state.friendState.incomingRequests.sortedByDescending { it.createdAt }.forEachIndexed { index, request ->
            val slot = friendRequestSlots().getOrNull(index) ?: return@forEachIndexed
            inventory.setItemIfValid(
                slot,
                actionItem(
                    Material.PAPER,
                    msg("gui.friend-requests.request.name", mapOf("player" to resolvePlayerName(request.fromUuid))),
                    msg("gui.friend-requests.request.lore-accept")
                )
            )
        }
    }

    private fun renderFarmEvents(inventory: Inventory, player: Player, page: Int) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.farmEvents
        val events = QQFarmRuntime.service.recentEvents(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        val pageSize = eventSlots().size.coerceAtLeast(1)
        val start = page * pageSize
        val pageEvents = events.drop(start).take(pageSize)
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        inventory.setItemIfValid(layout.previousPageSlot, actionItem(Material.ARROW, msg("gui.farm-events.previous.name"), msg("gui.farm-events.previous.lore")))
        inventory.setItemIfValid(layout.nextPageSlot, actionItem(Material.ARROW, msg("gui.farm-events.next.name"), msg("gui.farm-events.next.lore")))
        pageEvents.forEachIndexed { index, event ->
            val slot = eventSlots().getOrNull(index) ?: return@forEachIndexed
            inventory.setItemIfValid(
                slot,
                actionItem(
                    Material.PAPER,
                    eventTitle(event),
                    eventDescription(event)
                )
            )
        }
    }

    private fun renderTaskMenu(inventory: Inventory, player: Player) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.task
        val board = QQFarmRuntime.service.getDailyTaskBoard(player.uniqueId.toString(), player.name, System.currentTimeMillis())
        inventory.setItemIfValid(
            layout.summarySlot,
            actionItem(
                Material.BOOK,
                msg("gui.task.summary.name"),
                msg("gui.task.summary.lore-completed", mapOf("amount" to board.completedCount.toString(), "total" to board.tasks.size.toString())),
                msg("gui.task.summary.lore-claimed", mapOf("amount" to board.claimedCount.toString()))
            )
        )
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        board.tasks.forEachIndexed { index, entry ->
            val slot = taskSlots().getOrNull(index) ?: return@forEachIndexed
            val lore = mutableListOf(
                msg("gui.task.item.progress", mapOf("current" to entry.current.toString(), "target" to entry.definition.target.toString()))
            )
            lore += buildTaskRewardLore(entry.definition.reward)
            lore += when {
                entry.claimed -> msg("gui.task.item.status-claimed")
                entry.completed -> msg("gui.task.item.status-completed")
                else -> msg("gui.task.item.status-progress")
            }
            if (entry.completed && entry.claimed.not()) {
                lore += msg("gui.task.item.click-claim")
            }
            inventory.setItemIfValid(
                slot,
                actionItem(
                    materialFromName(entry.definition.icon, Material.PAPER),
                    "&a${entry.definition.name}",
                    *lore.toTypedArray()
                )
            )
        }
    }

    private fun renderRankMenu(inventory: Inventory, player: Player, category: RankingCategory, page: Int) {
        inventory.clear()
        val layout = QQFarmRuntime.config.gui.rank
        val allEntries = QQFarmRuntime.service.getRanking(category, Int.MAX_VALUE)
        val pageSize = rankEntrySlots().size.coerceAtLeast(1)
        val safePage = page.coerceAtLeast(0)
        val pageEntries = allEntries.drop(safePage * pageSize).take(pageSize)
        val selfRank = allEntries.firstOrNull { it.uuid == player.uniqueId.toString() }

        inventory.setItemIfValid(
            layout.summarySlot,
            actionItem(
                Material.BOOK,
                msg("gui.rank.summary.name"),
                msg("gui.rank.summary.lore-category", mapOf("category" to rankCategoryName(category))),
                msg(
                    "gui.rank.summary.lore-self",
                    mapOf(
                        "rank" to (selfRank?.rank?.toString() ?: "-"),
                        "value" to (selfRank?.value?.toString() ?: "0")
                    )
                ),
                msg("gui.rank.summary.lore-page", mapOf("page" to (safePage + 1).toString()))
            )
        )
        inventory.setItemIfValid(layout.backSlot, actionItem(Material.ARROW, msg("gui.common.back.name"), msg("gui.common.back.lore")))
        inventory.setItemIfValid(layout.previousPageSlot, actionItem(Material.ARROW, msg("gui.rank.nav.previous.name"), msg("gui.rank.nav.previous.lore")))
        inventory.setItemIfValid(layout.nextPageSlot, actionItem(Material.ARROW, msg("gui.rank.nav.next.name"), msg("gui.rank.nav.next.lore")))
        inventory.setItemIfValid(layout.levelSlot, actionItem(Material.EXP_BOTTLE, msg("gui.rank.category.level.name"), msg("gui.rank.category.level.lore")))
        inventory.setItemIfValid(layout.goldSlot, actionItem(Material.GOLD_INGOT, msg("gui.rank.category.gold.name"), msg("gui.rank.category.gold.lore")))
        inventory.setItemIfValid(layout.harvestSlot, actionItem(Material.WHEAT, msg("gui.rank.category.harvest.name"), msg("gui.rank.category.harvest.lore")))

        pageEntries.forEachIndexed { index, entry ->
            val slot = rankEntrySlots().getOrNull(index) ?: return@forEachIndexed
            inventory.setItemIfValid(
                slot,
                actionItem(
                    rankMaterial(entry.rank),
                    "&e#${entry.rank} &f${entry.name}",
                    msg("gui.rank.entry.lore-value", mapOf("category" to rankCategoryName(category), "value" to entry.value.toString())),
                    msg("gui.rank.entry.lore-player", mapOf("player" to entry.name)),
                    if (entry.uuid == player.uniqueId.toString()) msg("gui.rank.entry.lore-self") else msg("gui.rank.entry.lore-other")
                )
            )
        }
    }

    private fun buildLandItem(state: PlayerFarmState, index: Int, land: LandState): ItemStack {
        if (!land.unlocked) {
            val cost = com.qqfarm.v2.domain.FarmEngine(QQFarmRuntime.config.rules).nextUnlockCost(state)
            return actionItem(
                Material.BARRIER,
                msg("gui.land.locked.name", mapOf("index" to (index + 1).toString())),
                msg("gui.land.locked.lore-gold", mapOf("amount" to cost.gold.toString())),
                msg("gui.land.locked.lore-points", mapOf("amount" to cost.points.toString()))
            )
        }
        val crop = land.crop
        if (crop == null) {
            return actionItem(
                Material.SOIL,
                msg("gui.land.empty.name", mapOf("index" to (index + 1).toString())),
                msg("gui.land.empty.lore-plant"),
                msg("gui.land.empty.lore-shop")
            )
        }

        val now = System.currentTimeMillis()
        val stage = crop.stageAt(now)
        val definition = cropEntries().firstOrNull { it.id == crop.cropId }
        val growMinutes = definition?.growMinutes ?: 0
        val remainingReadyMinutes = ((crop.readyAt - now).coerceAtLeast(0L) / 60_000L)
        val remainingWitherMinutes = ((crop.witherAt - now).coerceAtLeast(0L) / 60_000L)
        val plantedTime = SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date(crop.plantedAt))

        val lore = mutableListOf(
            msg("gui.land.crop.stage", mapOf("stage" to stageDisplayName(stage))),
            msg("gui.land.crop.grow-time", mapOf("minutes" to growMinutes.toString())),
            msg("gui.land.crop.planted-at", mapOf("time" to plantedTime))
        )
        when (stage) {
            CropStage.MATURE -> lore += msg("gui.land.crop.ready-now")
            CropStage.WITHERED -> lore += msg("gui.land.crop.withered-now")
            else -> {
                lore += msg("gui.land.crop.remaining-ready", mapOf("minutes" to remainingReadyMinutes.toString()))
                lore += msg("gui.land.crop.remaining-wither", mapOf("minutes" to remainingWitherMinutes.toString()))
            }
        }
        lore += when (stage) {
            CropStage.MATURE -> msg("gui.land.crop.action-harvest")
            CropStage.WITHERED -> msg("gui.land.crop.action-clear")
            else -> msg("gui.land.crop.action-fertilize-basic")
        }
        if (stage != CropStage.MATURE && stage != CropStage.WITHERED) {
            lore += msg("gui.land.crop.action-fertilize-instant")
        }
        lore += msg("gui.land.crop.action-middle-clear")

        return actionItem(
            materialForCrop(crop.cropId),
            msg("gui.land.crop.name", mapOf("crop" to cropDisplayName(crop.cropId), "index" to (index + 1).toString())),
            *lore.toTypedArray()
        )
    }

    private fun sendStats(player: Player, state: PlayerFarmState) {
        val requiredExp = QQFarmRuntime.service.expRequiredForNextLevel(state)
        val progress = QQFarmRuntime.service.expProgressPercent(state)
        player.sendMessage(msg("stats.header"))
        player.sendMessage(msg("stats.level", mapOf("level" to state.level.toString())))
        player.sendMessage(msg("stats.exp", mapOf("exp" to state.exp.toString(), "required" to requiredExp.toString())))
        player.sendMessage(msg("stats.exp-progress", mapOf("progress" to progress.toString())))
        player.sendMessage(msg("stats.gold", mapOf("amount" to QQFarmRuntime.economy.getGold(state.uuid).toString())))
        player.sendMessage(msg("stats.points", mapOf("amount" to QQFarmRuntime.economy.getPoints(state.uuid).toString())))
        player.sendMessage(msg("stats.lands", mapOf("current" to state.unlockedLandCount().toString(), "max" to QQFarmRuntime.config.rules.maxLands.toString())))
        player.sendMessage(msg("stats.warehouse", mapOf("current" to state.warehouse.values.sum().toString(), "max" to state.warehouseCapacity.toString())))
        player.sendMessage(msg("stats.fertilizer", mapOf("minutes" to fertilizerMinutes(state).toString())))
        player.sendMessage(msg("stats.planted", mapOf("amount" to state.stats.totalPlantings.toString())))
        player.sendMessage(msg("stats.harvested", mapOf("amount" to state.stats.totalHarvests.toString())))
    }

    private fun cropEntries() = QQFarmRuntime.service.allCropDefinitions()

    private fun mainLandSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.main
        val reserved = setOf(layout.seedBagSlot, layout.shopSlot, layout.friendSlot, layout.breederSlot, layout.statsSlot, layout.harvestAllSlot, layout.warehouseSlot, layout.fertilizerSlot)
        return layout.landSlots.filterNot { it in reserved }
    }

    private fun shopCropSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.shop
        val reserved = setOf(layout.seedBagSlot, layout.backSlot, layout.fertilizerSlot)
        return layout.cropSlots.filterNot { it in reserved }
    }

    private fun warehouseItemSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.warehouse
        return layout.itemSlots.filterNot { it == layout.backSlot }
    }

    private fun seedBagItemSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.seedBag
        val reserved = setOf(layout.titleSlot, layout.backSlot)
        return layout.itemSlots.filterNot { it in reserved }
    }

    private fun friendListSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.friendList
        val reserved = setOf(layout.requestsSlot, layout.backSlot)
        return layout.friendSlots.filterNot { it in reserved }
    }

    private fun friendRequestSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.friendRequests
        return layout.requestSlots.filterNot { it == layout.backSlot }
    }

    private fun eventSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.farmEvents
        val reserved = setOf(layout.previousPageSlot, layout.nextPageSlot, layout.backSlot)
        return layout.eventSlots.filterNot { it in reserved }
    }

    private fun taskSlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.task
        val reserved = setOf(layout.summarySlot, layout.backSlot)
        return layout.taskSlots.filterNot { it in reserved }
    }

    private fun rankEntrySlots(): List<Int> {
        val layout = QQFarmRuntime.config.gui.rank
        val reserved = setOf(
            layout.summarySlot,
            layout.levelSlot,
            layout.goldSlot,
            layout.harvestSlot,
            layout.previousPageSlot,
            layout.nextPageSlot,
            layout.backSlot
        )
        return layout.entrySlots.filterNot { it in reserved }
    }

    private fun fertilizerMinutes(state: PlayerFarmState): Long {
        return QQFarmRuntime.service.remainingFertilizerMinutes(state, System.currentTimeMillis())
    }

    private fun matureCropCount(state: PlayerFarmState): Int {
        val now = System.currentTimeMillis()
        return state.lands.count { land -> land.crop?.stageAt(now) == CropStage.MATURE }
    }

    private fun totalSeedCount(state: PlayerFarmState): Int {
        return state.seedBag.values.sum()
    }

    private fun calculateStealAmount(cropId: String): Int {
        val definition = cropEntries().firstOrNull { it.id == cropId } ?: return 1
        val config = QQFarmRuntime.config.steal
        val raw = (definition.yieldAmount * config.maxStealRatio).toInt()
        val upperBound = minOf(config.singleStealMax, definition.yieldAmount).coerceAtLeast(config.singleStealMin)
        return raw.coerceIn(config.singleStealMin, upperBound)
    }

    private fun materialForCrop(cropId: String): Material {
        return when (cropId.lowercase()) {
            "wheat" -> Material.WHEAT
            "carrot" -> Material.CARROT_ITEM
            "potato" -> Material.POTATO_ITEM
            "pumpkin" -> Material.PUMPKIN_SEEDS
            else -> Material.SEEDS
        }
    }

    private fun cropDisplayName(cropId: String): String {
        return cropEntries().firstOrNull { it.id == cropId }?.displayName ?: cropId
    }

    private fun buildTaskRewardLore(reward: com.qqfarm.v2.domain.TaskReward): List<String> {
        val lore = mutableListOf<String>()
        if (reward.gold > 0L) {
            lore += msg("gui.task.item.reward-gold", mapOf("amount" to reward.gold.toString()))
        }
        if (reward.exp > 0) {
            lore += msg("gui.task.item.reward-exp", mapOf("amount" to reward.exp.toString()))
        }
        reward.seeds.forEach { (cropId, amount) ->
            lore += msg("gui.task.item.reward-seed", mapOf("crop" to cropDisplayName(cropId), "amount" to amount.toString()))
        }
        return lore.ifEmpty { listOf(msg("gui.task.item.reward-empty")) }
    }

    private fun rankCategoryName(category: RankingCategory): String {
        return when (category) {
            RankingCategory.LEVEL -> msg("gui.rank.category.level.short")
            RankingCategory.GOLD_EARNED -> msg("gui.rank.category.gold.short")
            RankingCategory.HARVEST -> msg("gui.rank.category.harvest.short")
        }
    }

    private fun rankMaterial(rank: Int): Material {
        return when (rank) {
            1 -> Material.GOLD_INGOT
            2 -> Material.IRON_INGOT
            3 -> Material.BRICK
            else -> Material.PAPER
        }
    }

    private fun materialFromName(name: String, fallback: Material): Material {
        return runCatching { Material.valueOf(name.uppercase()) }
            .getOrElse { Material.matchMaterial(name) ?: fallback }
    }

    private fun resolvePlayerName(uuidOrKey: String): String {
        val online = Bukkit.getOnlinePlayers().firstOrNull { it.uniqueId.toString() == uuidOrKey }
        if (online != null) {
            return online.name
        }
        val offline = runCatching { Bukkit.getOfflinePlayer(UUID.fromString(uuidOrKey)) }.getOrNull()
        return offline?.name ?: uuidOrKey
    }

    private fun isOnline(uuidOrKey: String, fallbackName: String): Boolean {
        if (Bukkit.getOnlinePlayers().any { it.uniqueId.toString() == uuidOrKey }) {
            return true
        }
        return Bukkit.getPlayerExact(fallbackName) != null
    }

    private fun eventTitle(event: FarmEvent): String {
        return when (event.type) {
            com.qqfarm.v2.domain.FarmEventType.FRIEND_REQUEST_RECEIVED -> msg("gui.farm-events.type.friend-request")
            com.qqfarm.v2.domain.FarmEventType.FRIEND_REQUEST_ACCEPTED -> msg("gui.farm-events.type.friend-accepted")
            com.qqfarm.v2.domain.FarmEventType.STEAL_SUCCESS -> msg("gui.farm-events.type.steal-success")
            com.qqfarm.v2.domain.FarmEventType.STEAL_BLOCKED_BY_BREEDER -> msg("gui.farm-events.type.steal-blocked")
        }
    }

    private fun eventDescription(event: FarmEvent): String {
        val actor = resolvePlayerName(event.actorUuid)
        val crop = event.cropId?.let(::cropDisplayName) ?: "-"
        val amount = event.amount?.toString() ?: "-"
        val land = event.landIndex?.plus(1)?.toString() ?: "-"
        return msg(
            "gui.farm-events.item.lore",
            mapOf("player" to actor, "crop" to crop, "amount" to amount, "land" to land)
        )
    }

    private fun stageDisplayName(stage: CropStage): String {
        return msg("gui.stage.${stage.name.lowercase()}")
    }

    private fun buyFertilizer(player: Player, rightClick: Boolean, shiftClick: Boolean, reopen: () -> Unit) {
        val amount = if (rightClick) 10 else 1
        val currency = if (shiftClick) CurrencyType.POINTS else CurrencyType.GOLD
        runAction(player) {
            val now = System.currentTimeMillis()
            val updated = QQFarmRuntime.service.buyFertilizer(
                uuid = player.uniqueId.toString(),
                currency = currency,
                amount = amount,
                now = now
            )
            QQFarmRuntime.messages.send(
                player,
                if (currency == CurrencyType.POINTS) "fertilizer-bought-points" else "fertilizer-bought-gold",
                mapOf(
                    "minutes" to (amount * QQFarmRuntime.config.rules.fertilizerMinutesPerPurchase).toString(),
                    "amount" to QQFarmRuntime.service.remainingFertilizerMinutes(updated, now).toString()
                )
            )
            reopen()
        }
    }

    private fun harvestAll(player: Player, reopen: () -> Unit) {
        runAction(player) {
            val result = QQFarmRuntime.service.harvestAllMature(player.uniqueId.toString(), System.currentTimeMillis())
            QQFarmRuntime.messages.send(
                player,
                "harvest-all-done",
                mapOf(
                    "lands" to result.harvestedLands.toString(),
                    "amount" to result.totalYield.toString()
                )
            )
            reopen()
        }
    }

    private fun msg(key: String, replacements: Map<String, String> = emptyMap()): String {
        return QQFarmRuntime.messages.get(key, replacements)
    }

    private fun actionItem(material: Material, name: String, vararg lore: String): ItemStack {
        val item = ItemStack(material)
        item.itemMeta?.let { meta ->
            meta.displayName = color(name)
            meta.lore = lore.map(::color)
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
            item.itemMeta = meta
        }
        return item
    }

    private fun color(text: String): String {
        return ChatColor.translateAlternateColorCodes('&', text)
    }

    private fun Inventory.setItemIfValid(slot: Int, item: ItemStack) {
        if (slot in 0 until size) {
            setItem(slot, item)
        }
    }

    private fun runAction(player: Player, action: () -> Unit) {
        runCatching(action).onFailure { throwable ->
            val key = throwable.message ?: "error.operation-failed"
            when {
                QQFarmRuntime.messages.contains(key) -> player.sendMessage(msg(key))
                QQFarmRuntime.messages.contains("error.$key") -> player.sendMessage(msg("error.$key"))
                else -> player.sendMessage(msg("error.operation-failed"))
            }
        }
    }
}
