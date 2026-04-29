package com.qqfarm.v2.bukkit.gui

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.Bukkit
import com.qqfarm.v2.QQFarmPlugin
import taboolib.platform.BukkitPlugin

class FarmInventoryListener(
    private val guiService: FarmGuiService
) : Listener {

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        when (val holder = event.view.topInventory.holder) {
            is MainMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleMainClick(
                    player = player,
                    holder = holder,
                    slot = event.rawSlot,
                    rightClick = event.isRightClick,
                    shiftClick = event.isShiftClick,
                    middleClick = event.click == ClickType.MIDDLE || event.click.name.contains("MIDDLE")
                )
            }
            is ShopMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleShopClick(
                    player = player,
                    slot = event.rawSlot,
                    rightClick = event.isRightClick,
                    shiftClick = event.isShiftClick,
                    middleClick = event.click == ClickType.MIDDLE || event.click.name.contains("MIDDLE")
                )
            }
            is WarehouseMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleWarehouseClick(player, event.rawSlot, event.isShiftClick)
            }
            is SeedBagMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleSeedBagClick(player, event.rawSlot, event.isRightClick)
            }
            is FriendListMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleFriendListClick(player, event.rawSlot)
            }
            is FriendRequestsMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleFriendRequestsClick(player, event.rawSlot)
            }
            is FarmEventsMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleFarmEventsClick(player, holder, event.rawSlot)
            }
            is TaskMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleTaskClick(player, event.rawSlot)
            }
            is RankMenuHolder -> {
                if (event.rawSlot >= event.view.topInventory.size) return
                event.isCancelled = true
                guiService.handleRankClick(player, holder, event.rawSlot)
            }
        }
    }

    @EventHandler
    fun onDrag(event: InventoryDragEvent) {
        if (event.view.topInventory.holder is BaseFarmHolder) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        val holder = event.inventory.holder as? MainMenuHolder ?: return
        if (!holder.visitMode) {
            return
        }
        Bukkit.getScheduler().runTask(BukkitPlugin.getInstance()) {
            val current = player.openInventory.topInventory.holder as? MainMenuHolder
            if (current?.ownerId == holder.ownerId) {
                return@runTask
            }
            guiService.releaseVisitTarget(player, holder.ownerId)
        }
    }
}
