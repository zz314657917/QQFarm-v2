package com.qqfarm.v2.bukkit.gui

import com.qqfarm.v2.domain.PlayerFarmState

object FarmGuiLayoutResolver {

    fun visibleLandIndexes(state: PlayerFarmState, configuredSlots: List<Int>): List<Int> {
        if (configuredSlots.isEmpty()) {
            return emptyList()
        }
        val visible = buildList {
            state.lands.forEachIndexed { index, land ->
                if (land.unlocked) {
                    add(index)
                }
            }
            val nextLocked = state.lands.indexOfFirst { !it.unlocked }
            if (nextLocked >= 0) {
                add(nextLocked)
            }
        }
        return visible.distinct().take(configuredSlots.size)
    }

    fun resolveLandIndexBySlot(state: PlayerFarmState, slot: Int, configuredSlots: List<Int>): Int? {
        val slotPosition = configuredSlots.indexOf(slot)
        if (slotPosition < 0) {
            return null
        }
        return visibleLandIndexes(state, configuredSlots).getOrNull(slotPosition)
    }
}
