package com.qqfarm.v2.application.port

interface FarmEconomyGateway {

    fun isGoldEnabled(): Boolean

    fun isPointsEnabled(): Boolean

    fun getGold(uuid: String): Long

    fun getPoints(uuid: String): Int

    fun withdrawGold(uuid: String, amount: Long): Boolean

    fun depositGold(uuid: String, amount: Long): Boolean

    fun withdrawPoints(uuid: String, amount: Int): Boolean

    fun depositPoints(uuid: String, amount: Int): Boolean
}
