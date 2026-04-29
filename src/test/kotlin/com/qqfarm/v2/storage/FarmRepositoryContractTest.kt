package com.qqfarm.v2.storage

import com.qqfarm.v2.domain.FarmEngine
import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.domain.BreederEffectKind
import com.qqfarm.v2.domain.BreederEffectState
import com.qqfarm.v2.domain.BreederSlotState
import com.qqfarm.v2.domain.BreederState
import com.qqfarm.v2.domain.FarmEvent
import com.qqfarm.v2.domain.FarmEventType
import com.qqfarm.v2.domain.FarmRules
import com.qqfarm.v2.domain.FriendRequestState
import com.qqfarm.v2.domain.FriendState
import com.qqfarm.v2.domain.StoredItemSnapshot
import com.qqfarm.v2.domain.StealState
import com.qqfarm.v2.infrastructure.storage.GsonStateCodec
import com.qqfarm.v2.infrastructure.storage.MySqlFarmRepository
import com.qqfarm.v2.infrastructure.storage.YamlFarmRepository
import org.h2.jdbcx.JdbcDataSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class FarmRepositoryContractTest {

    @field:TempDir
    lateinit var tempDir: Path

    private val codec = GsonStateCodec()
    private val engine = FarmEngine(FarmRules(initialUnlockedLands = 2, maxLands = 4, warehouseBaseCapacity = 16))

    @Test
    fun `yaml repository round trips player state`() {
        contract(
            repo = YamlFarmRepository(baseDir = tempDir.resolve("yaml"), codec = codec)
        )
    }

    @Test
    fun `mysql repository round trips player state`() {
        val dataSource = JdbcDataSource().apply {
            setURL("jdbc:h2:mem:qqfarm;MODE=MySQL;DB_CLOSE_DELAY=-1")
            user = "sa"
            password = ""
        }
        contract(
            repo = MySqlFarmRepository(dataSource = dataSource, codec = codec)
        )
    }

    private fun contract(repo: FarmRepository) {
        repo.use { repository ->
            val state = engine.createNewPlayer(uuid = "player-1", name = "Alex")
                .withSeed("wheat", 6)
                .copy(
                    level = 3,
                    exp = 42,
                    warehouse = mapOf("wheat" to 12),
                    breederState = BreederState(
                        slots = listOf(
                            BreederSlotState(
                                item = StoredItemSnapshot(material = "DIAMOND_HOE", displayName = "守护5 丰收2", lore = listOf("生长3")),
                                effects = listOf(
                                    BreederEffectState(BreederEffectKind.GUARD, 5),
                                    BreederEffectState(BreederEffectKind.YIELD, 2),
                                    BreederEffectState(BreederEffectKind.GROWTH, 3)
                                ),
                                placedAt = 100L
                            )
                        )
                    ),
                    friendState = FriendState(
                        friends = setOf("player-2"),
                        incomingRequests = listOf(FriendRequestState(fromUuid = "player-3", toUuid = "player-1", createdAt = 200L)),
                        outgoingRequests = listOf(FriendRequestState(fromUuid = "player-1", toUuid = "player-4", createdAt = 300L))
                    ),
                    stealState = StealState(
                        dailyStealCount = 4,
                        lastResetAt = 400L,
                        ownerCooldowns = mapOf("player-2" to 500L),
                        stolenLandKeys = setOf("player-2:1")
                    ),
                    farmEvents = listOf(
                        FarmEvent(
                            type = FarmEventType.STEAL_BLOCKED_BY_BREEDER,
                            actorUuid = "player-2",
                            ownerUuid = "player-1",
                            createdAt = 600L,
                            announced = false
                        )
                    )
                )

            repository.save(state)

            val loaded = repository.load("player-1")
            assertNotNull(loaded)
            assertEquals(state.uuid, loaded!!.uuid)
            assertEquals(state.name, loaded.name)
            assertEquals(state.level, loaded.level)
            assertEquals(state.exp, loaded.exp)
            assertEquals(state.seedBag, loaded.seedBag)
            assertEquals(state.warehouse, loaded.warehouse)
            assertEquals(state.breederState, loaded.breederState)
            assertEquals(state.friendState, loaded.friendState)
            assertEquals(state.stealState, loaded.stealState)
            assertEquals(state.farmEvents, loaded.farmEvents)

            val updated = loaded.copy(name = "Alex-Updated", warehouse = mapOf("carrot" to 5))
            repository.save(updated)

            val reloaded = repository.load("player-1")
            assertEquals("Alex-Updated", reloaded!!.name)
            assertEquals(mapOf("carrot" to 5), reloaded.warehouse)
            assertEquals(listOf("player-1"), repository.loadAll().map { it.uuid })
        }
    }
}
