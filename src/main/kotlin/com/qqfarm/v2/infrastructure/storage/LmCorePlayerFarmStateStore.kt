package com.qqfarm.v2.infrastructure.storage

import cc.mcstory.lmcore.api.PlayerStateStore
import com.qqfarm.v2.domain.PlayerFarmState
import java.sql.Connection
import java.sql.PreparedStatement
import java.util.UUID

class LmCorePlayerFarmStateStore(
    private val codec: StateCodec
) : PlayerStateStore<PlayerFarmState> {

    override fun stateKey(): String = STATE_KEY

    override fun load(conn: Connection, playerId: UUID): PlayerFarmState? {
        ensureSchema(conn)
        conn.prepareStatement("SELECT payload FROM qqfarm_players WHERE uuid = ?").use { statement ->
            statement.setString(1, playerId.toString())
            statement.executeQuery().use { resultSet ->
                if (!resultSet.next()) {
                    return null
                }
                return codec.decode(resultSet.getString("payload"))
            }
        }
    }

    override fun replace(conn: Connection, playerId: UUID, snapshot: PlayerFarmState?) {
        ensureSchema(conn)
        conn.prepareStatement("DELETE FROM qqfarm_players WHERE uuid = ?").use { statement ->
            statement.setString(1, playerId.toString())
            statement.executeUpdate()
        }
        if (snapshot == null) {
            return
        }
        conn.prepareStatement(
            """
            INSERT INTO qqfarm_players(uuid, player_name, payload, updated_at)
            VALUES (?, ?, ?, ?)
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, playerId.toString())
            statement.setString(2, snapshot.name)
            statement.setString(3, codec.encode(snapshot))
            statement.setLong(4, System.currentTimeMillis())
            statement.executeUpdate()
        }
    }

    private fun ensureSchema(conn: Connection) {
        conn.createStatement().use { statement ->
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

    companion object {
        const val STATE_KEY: String = "qqfarm-player-state"
    }
}
