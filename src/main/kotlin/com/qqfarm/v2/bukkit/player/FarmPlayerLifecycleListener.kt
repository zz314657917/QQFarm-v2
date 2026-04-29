package com.qqfarm.v2.bukkit.player

import com.qqfarm.v2.QQFarmPlugin
import com.qqfarm.v2.QQFarmRuntime
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

class FarmPlayerLifecycleListener : Listener {

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        QQFarmRuntime.service.preloadPlayer(
            uuid = event.player.uniqueId.toString(),
            name = event.player.name
        )
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        QQFarmPlugin.guiService.releaseBorrowedVisitTargetIfNeeded(event.player)
        QQFarmRuntime.service.unloadPlayer(event.player.uniqueId.toString())
    }
}
