package cc.mcstory.lmcore.api;

public final class LmCoreApi {
    private LmCoreApi() {
    }

    public static DatabaseService database(String profileName) {
        throw new IllegalStateException("LmCore API stub is compile-only.");
    }

    public static <T> T get(Class<T> serviceType) {
        return null;
    }
}
