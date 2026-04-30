package cc.mcstory.lmcore.api;

import java.sql.Connection;

public interface DatabaseService {
    boolean isEnabled();

    boolean isAvailable();

    String statusMessage();

    boolean testConnection();

    Connection getConnection();
}
