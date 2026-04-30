package cc.mcstory.lmcore.api;

public interface PlayerStateSyncService {
    <T> PlayerStateHandle<T> register(Object owner, PlayerStateStore<T> store, PlayerStateSyncOptions options);
}
