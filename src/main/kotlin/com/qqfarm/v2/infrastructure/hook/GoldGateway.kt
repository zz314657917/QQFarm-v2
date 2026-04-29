package com.qqfarm.v2.infrastructure.hook

interface GoldGateway {

    val enabled: Boolean

    fun balance(uuid: String): Long

    fun withdraw(uuid: String, amount: Long): Boolean

    fun deposit(uuid: String, amount: Long): Boolean
}
