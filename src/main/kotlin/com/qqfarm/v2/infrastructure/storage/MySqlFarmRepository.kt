package com.qqfarm.v2.infrastructure.storage

import com.qqfarm.v2.application.port.FarmRepository
import com.qqfarm.v2.domain.PlayerFarmState
import java.sql.Connection
import javax.sql.DataSource

class MySqlFarmRepository(
    private val connectionFactory: () -> Connection,
    private val codec: StateCodec
) : FarmRepository {

    constructor(dataSource: DataSource, codec: StateCodec) : this(
        connectionFactory = { dataSource.connection },
        codec = codec
    )

    init {
        connectionFactory().use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS qqfarm_players (
                        uuid VARCHAR(36) PRIMARY KEY,
                        player_name VARCHAR(32) NOT NULL,
                        payload TEXT NOT NULL,
                        updated_at BIGINT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }

    override fun load(uuid: String): PlayerFarmState? {
        connectionFactory().use { connection ->
            connection.prepareStatement(
                "SELECT payload FROM qqfarm_players WHERE uuid = ?"
            ).use { statement ->
                statement.setString(1, uuid)
                statement.executeQuery().use { resultSet ->
                    if (!resultSet.next()) {
                        return null
                    }
                    return codec.decode(resultSet.getString("payload"))
                }
            }
        }
    }

    override fun loadAll(): List<PlayerFarmState> {
        connectionFactory().use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT payload FROM qqfarm_players ORDER BY uuid").use { resultSet ->
                    val states = ArrayList<PlayerFarmState>()
                    while (resultSet.next()) {
                        states += codec.decode(resultSet.getString("payload"))
                    }
                    return states
                }
            }
        }
    }

    override fun save(state: PlayerFarmState) {
        connectionFactory().use { connection ->
            connection.autoCommit = false
            try {
                if (update(connection, state) == 0) {
                    insert(connection, state)
                }
                connection.commit()
            } catch (throwable: Throwable) {
                runCatching { connection.rollback() }
                throw throwable
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override fun delete(uuid: String) {
        connectionFactory().use { connection ->
            connection.prepareStatement("DELETE FROM qqfarm_players WHERE uuid = ?").use { statement ->
                statement.setString(1, uuid)
                statement.executeUpdate()
            }
        }
    }

    private fun update(connection: Connection, state: PlayerFarmState): Int {
        connection.prepareStatement(
            """
            UPDATE qqfarm_players
            SET player_name = ?, payload = ?, updated_at = ?
            WHERE uuid = ?
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, state.name)
            statement.setString(2, codec.encode(state))
            statement.setLong(3, System.currentTimeMillis())
            statement.setString(4, state.uuid)
            return statement.executeUpdate()
        }
    }

    private fun insert(connection: Connection, state: PlayerFarmState) {
        connection.prepareStatement(
            """
            INSERT INTO qqfarm_players(uuid, player_name, payload, updated_at)
            VALUES (?, ?, ?, ?)
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, state.uuid)
            statement.setString(2, state.name)
            statement.setString(3, codec.encode(state))
            statement.setLong(4, System.currentTimeMillis())
            statement.executeUpdate()
        }
    }
}
