package com.qqfarm.v2.infrastructure.storage

import com.qqfarm.v2.domain.PlayerFarmState

interface StateCodec {

    fun encode(state: PlayerFarmState): String

    fun decode(payload: String): PlayerFarmState
}
