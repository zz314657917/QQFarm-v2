package com.qqfarm.v2.application.port

import com.qqfarm.v2.domain.PlayerFarmState

interface FarmRepository : AutoCloseable {

    fun load(uuid: String): PlayerFarmState?

    fun loadAll(): List<PlayerFarmState>

    fun save(state: PlayerFarmState)

    fun delete(uuid: String)

    override fun close() {
    }
}
