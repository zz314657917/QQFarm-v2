package com.qqfarm.v2.infrastructure.hook

interface PointsGateway {

    val enabled: Boolean

    fun balance(uuid: String): Int

    fun withdraw(uuid: String, amount: Int): Boolean

    fun deposit(uuid: String, amount: Int): Boolean
}
