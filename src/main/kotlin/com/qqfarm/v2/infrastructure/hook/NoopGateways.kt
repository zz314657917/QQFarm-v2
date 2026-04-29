package com.qqfarm.v2.infrastructure.hook

object NoopGoldGateway : GoldGateway {
    override val enabled: Boolean = false
    override fun balance(uuid: String): Long = 0L
    override fun withdraw(uuid: String, amount: Long): Boolean = false
    override fun deposit(uuid: String, amount: Long): Boolean = false
}

object NoopPointsGateway : PointsGateway {
    override val enabled: Boolean = false
    override fun balance(uuid: String): Int = 0
    override fun withdraw(uuid: String, amount: Int): Boolean = false
    override fun deposit(uuid: String, amount: Int): Boolean = false
}
