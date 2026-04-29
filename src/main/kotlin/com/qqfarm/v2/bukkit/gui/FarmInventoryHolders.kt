package com.qqfarm.v2.bukkit.gui

import com.qqfarm.v2.application.RankingCategory
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder

abstract class BaseFarmHolder(
    val playerId: String
) : InventoryHolder {

    private lateinit var inventory: Inventory

    fun bind(inventory: Inventory): Inventory {
        this.inventory = inventory
        return inventory
    }

    override fun getInventory(): Inventory = inventory
}

class MainMenuHolder(
    playerId: String,
    val ownerId: String,
    val ownerName: String
) : BaseFarmHolder(playerId) {
    val visitMode: Boolean = playerId != ownerId
}

class ShopMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class WarehouseMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class SeedBagMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class FriendListMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class FriendRequestsMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class FarmEventsMenuHolder(playerId: String, val page: Int) : BaseFarmHolder(playerId)

class TaskMenuHolder(playerId: String) : BaseFarmHolder(playerId)

class RankMenuHolder(
    playerId: String,
    val category: RankingCategory,
    val page: Int
) : BaseFarmHolder(playerId)
