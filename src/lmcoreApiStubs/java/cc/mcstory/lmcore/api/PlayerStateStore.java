package cc.mcstory.lmcore.api;

import java.sql.Connection;
import java.util.UUID;

public interface PlayerStateStore<T> {
    String stateKey();

    T load(Connection conn, UUID playerId);

    void replace(Connection conn, UUID playerId, T snapshot);
}
