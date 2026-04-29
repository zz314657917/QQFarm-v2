package com.qqfarm.v2.application

import cc.mcstory.lmcore.api.PlayerStateHandle
import cc.mcstory.lmcore.api.PlayerStateLoadState
import cc.mcstory.lmcore.api.PlayerStateSaveResult
import com.qqfarm.v2.application.port.FarmEconomyGateway
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.domain.CropDefinition
import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.domain.FarmRules
import com.qqfarm.v2.domain.PlayerFarmState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.LinkedHashMap
import java.util.UUID
import java.util.concurrent.CompletableFuture

class FarmApplicationServicePlayerStateTest {

    private val engine = FarmEngine(FarmRules(initialUnlockedLands = 2, maxLands = 4, warehouseBaseCapacity = 16))
    private val wheat = CropDefinition(
        id = "wheat",
        displayName = "Wheat",
        seedGoldPrice = 10,
        seedPointPrice = 1,
        growMinutes = 1,
        witherMinutes = 5,
        yieldAmount = 3,
        sellGold = 2,
        requiredLevel = 1
    )

    @Test
    fun `loadOrCreate requests player state before returning snapshot`() {
        val repo = InMemoryRepository()
        val handle = FakePlayerStateHandle()
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = NoopEconomyGateway,
            cropDefinitions = mapOf(wheat.id to wheat),
            playerStateHandle = handle
        )
        val playerId = UUID.randomUUID().toString()

        val failure = kotlin.runCatching {
            service.loadOrCreate(playerId, "Alex")
        }.exceptionOrNull()

        assertEquals("player-state-loading", failure?.message)
        assertEquals(1, handle.ensureLoadedCalls)

        handle.currentState = PlayerStateLoadState.READY
        handle.snapshots[playerId] = engine.createNewPlayer(playerId, "Alex")

        val loaded = service.loadOrCreate(playerId, "Alex")

        assertNotNull(loaded)
        assertEquals("Alex", loaded.name)
    }

    @Test
    fun `unloadPlayer flushes and releases loaded state`() {
        val repo = InMemoryRepository()
        val handle = FakePlayerStateHandle().apply {
            currentState = PlayerStateLoadState.READY
        }
        val service = FarmApplicationService(
            repository = repo,
            engine = engine,
            economyGateway = NoopEconomyGateway,
            cropDefinitions = mapOf(wheat.id to wheat),
            playerStateHandle = handle
        )
        val playerId = UUID.randomUUID().toString()
        handle.snapshots[playerId] = engine.createNewPlayer(playerId, "Alex")

        service.loadOrCreate(playerId, "Alex")
        service.unloadPlayer(playerId)

        assertEquals(1, handle.flushCalls)
        assertEquals(1, handle.releaseCalls)
        assertTrue(handle.releasedPlayerIds.contains(playerId))
    }

    private class InMemoryRepository : FarmRepository {
        private val states = LinkedHashMap<String, PlayerFarmState>()

        override fun load(uuid: String): PlayerFarmState? = states[uuid]

        override fun loadAll(): List<PlayerFarmState> = states.values.toList()

        override fun save(state: PlayerFarmState) {
            states[state.uuid] = state
        }

        override fun delete(uuid: String) {
            states.remove(uuid)
        }
    }

    private object NoopEconomyGateway : FarmEconomyGateway {
        override fun isGoldEnabled(): Boolean = true
        override fun isPointsEnabled(): Boolean = true
        override fun getGold(uuid: String): Long = 0L
        override fun getPoints(uuid: String): Int = 0
        override fun withdrawGold(uuid: String, amount: Long): Boolean = true
        override fun depositGold(uuid: String, amount: Long): Boolean = true
        override fun withdrawPoints(uuid: String, amount: Int): Boolean = true
        override fun depositPoints(uuid: String, amount: Int): Boolean = true
    }

    private class FakePlayerStateHandle : PlayerStateHandle<PlayerFarmState> {
        var currentState: PlayerStateLoadState = PlayerStateLoadState.NOT_REQUESTED
        val snapshots = LinkedHashMap<String, PlayerFarmState>()
        var ensureLoadedCalls: Int = 0
        var flushCalls: Int = 0
        var releaseCalls: Int = 0
        val releasedPlayerIds = mutableListOf<String>()

        override fun pluginKey(): String = "QQFarm"

        override fun stateKey(): String = "qqfarm-player-state"

        override fun ensureLoaded(playerId: UUID): CompletableFuture<PlayerStateLoadState> {
            ensureLoadedCalls++
            return CompletableFuture.completedFuture(currentState)
        }

        override fun loadState(playerId: UUID): PlayerStateLoadState = currentState

        override fun snapshot(playerId: UUID): PlayerFarmState? = snapshots[playerId.toString()]

        override fun setSnapshot(playerId: UUID, snapshot: PlayerFarmState?) {
            if (snapshot == null) {
                snapshots.remove(playerId.toString())
            } else {
                snapshots[playerId.toString()] = snapshot
            }
        }

        override fun save(playerId: UUID): CompletableFuture<PlayerStateSaveResult> {
            return CompletableFuture.completedFuture(PlayerStateSaveResult.SUCCESS)
        }

        override fun flush(playerId: UUID, timeoutMillis: Long): Boolean {
            flushCalls++
            return true
        }

        override fun flushAll(timeoutMillis: Long): Boolean = true

        override fun release(playerId: UUID, flushFirst: Boolean, timeoutMillis: Long): Boolean {
            releaseCalls++
            releasedPlayerIds += playerId.toString()
            return true
        }
    }
}
