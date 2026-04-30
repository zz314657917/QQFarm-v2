package cc.mcstory.lmcore.api;

public final class PlayerStateSyncOptions {
    public final String stateKey;
    public final boolean loadOnJoin;
    public final boolean flushOnQuit;
    public final long timeoutMillis;

    public PlayerStateSyncOptions(String stateKey, boolean loadOnJoin, boolean flushOnQuit, long timeoutMillis) {
        this.stateKey = stateKey;
        this.loadOnJoin = loadOnJoin;
        this.flushOnQuit = flushOnQuit;
        this.timeoutMillis = timeoutMillis;
    }
}
